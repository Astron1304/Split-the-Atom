package net.multyfora.sta.burns;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import net.multyfora.sta.SplittheAtom;

import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SteamBurns {

    public static final ResourceKey<DamageType> STEAM_BURNS = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "steam_burns"));

    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT,
            SplittheAtom.MODID);

    public static final DeferredHolder<MobEffect, SkinBurnsEffect> SKIN_BURNS = EFFECTS.register("skin_burns",
            SkinBurnsEffect::new);

    public record Zone(Vec3 start, Vec3 axis, double length, double rootRadius, double endRadius, long expires,
            int life, float damage, boolean fades) {

        public float damageAt(long now) {
            if (!fades || life <= 0) {
                return damage;
            }
            return damage * Math.max(0.0F, (float) (expires - now) / life);
        }

        public double radiusAt(double along) {
            return length <= 0.0D ? rootRadius : rootRadius + (endRadius - rootRadius) * along / length;
        }

        public boolean contains(Vec3 point, double slack) {
            double along = Math.max(0.0D, Math.min(length, point.subtract(start).dot(axis)));
            Vec3 nearest = start.add(axis.scale(along));
            double reach = radiusAt(along) + slack;
            return point.distanceToSqr(nearest) <= reach * reach;
        }

        public AABB bounds() {
            double grow = Math.max(rootRadius, endRadius) + BurnTuning.BODY_SLACK + 1.0D;
            return new AABB(start, start.add(axis.scale(length))).inflate(grow);
        }
    }

    private static final Map<ServerLevel, List<Zone>> ZONES = new WeakHashMap<>();
    private static final Map<LivingEntity, int[]> EXPOSURE = new WeakHashMap<>();

    private SteamBurns() {
    }

    public static void register(IEventBus modEventBus) {
        EFFECTS.register(modEventBus);
    }

    public static DamageSource damage(Level level) {
        Holder<DamageType> type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(STEAM_BURNS);
        return new DamageSource(type);
    }

    public static void jet(ServerLevel level, double x, double y, double z, Direction face, double reach,
            double size, double intensity) {
        float damage = BurnTuning.JET_DAMAGE_MIN
                + (BurnTuning.JET_DAMAGE_MAX - BurnTuning.JET_DAMAGE_MIN) * (float) Mth.clamp(intensity, 0.0D, 1.0D);
        jet(level, x, y, z, face, reach, size, damage);
    }

    public static void puff(ServerLevel level, double x, double y, double z) {
        jet(level, x, y, z, Direction.UP, BurnTuning.PUFF_REACH, BurnTuning.PUFF_SIZE, BurnTuning.PUFF_DAMAGE);
    }

    public static void cloud(ServerLevel level, Vec3 at, double radius) {
        Vec3 centre = SableCompat.toWorld(level, at);
        double reach = radius + BurnTuning.CLOUD_EXTRA_RADIUS;
        Zone zone = new Zone(centre, new Vec3(0.0D, 1.0D, 0.0D), 0.0D, reach, reach,
                level.getGameTime() + BurnTuning.CLOUD_LINGER, BurnTuning.CLOUD_LINGER, BurnTuning.CLOUD_DAMAGE, true);
        add(level, zone);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, zone.bounds())) {
            if (!burnable(entity)) {
                continue;
            }
            double distance = entity.getBoundingBox().getCenter().distanceTo(centre);
            double share = 1.0D - distance / (reach + BurnTuning.BODY_SLACK);
            if (share <= 0.0D) {
                continue;
            }
            entity.hurt(damage(level), (float) (BurnTuning.BLAST_DAMAGE * share));
            scald(entity, BurnTuning.BLAST_EXPOSURE);
        }
    }

    private static void jet(ServerLevel level, double x, double y, double z, Direction face, double reach,
            double size, float damage) {
        Vec3 start = new Vec3(x, y, z);
        Vec3 axis = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        double length = clip(level, start, axis, reach);
        axis = SableCompat.toWorldNormal(level, start, axis);
        start = SableCompat.toWorld(level, start);
        double root = BurnTuning.JET_ROOT_RADIUS + BurnTuning.JET_RADIUS_PER_SIZE * size;
        add(level, new Zone(start, axis, length, root, root + length * BurnTuning.JET_SPREAD,
                level.getGameTime() + BurnTuning.JET_LINGER, BurnTuning.JET_LINGER, damage, false));
    }

    public static boolean inSteam(ServerLevel level, LivingEntity entity) {
        List<Zone> zones = ZONES.get(level);
        if (zones == null) {
            return false;
        }
        long now = level.getGameTime();
        for (Zone zone : zones) {
            if (zone.expires() >= now && touches(zone, entity)) {
                return true;
            }
        }
        return false;
    }

    public static int exposure(LivingEntity entity) {
        int[] held = EXPOSURE.get(entity);
        return held == null ? 0 : held[0];
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        if (now % BurnTuning.SCAN_INTERVAL != 0) {
            return;
        }
        Map<LivingEntity, Float> scalded = new HashMap<>();
        List<Zone> zones = ZONES.get(level);
        if (zones != null) {
            zones.removeIf(zone -> zone.expires() < now);
            for (Zone zone : zones) {
                for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, zone.bounds())) {
                    if (burnable(entity) && touches(zone, entity)) {
                        scalded.merge(entity, zone.damageAt(now), Math::max);
                    }
                }
            }
            if (zones.isEmpty()) {
                ZONES.remove(level);
            }
        }
        for (Map.Entry<LivingEntity, Float> entry : scalded.entrySet()) {
            LivingEntity entity = entry.getKey();
            if (entry.getValue() > 0.0F) {
                entity.hurt(damage(level), entry.getValue());
            }
            scald(entity, BurnTuning.SCAN_INTERVAL);
        }
        recover(level, scalded.keySet());
    }

    public static void clear(ServerLevel level) {
        ZONES.remove(level);
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            clear(level);
        }
    }

    private static void add(ServerLevel level, Zone zone) {
        ZONES.computeIfAbsent(level, key -> new ArrayList<>()).add(zone);
    }

    private static double clip(ServerLevel level, Vec3 start, Vec3 axis, double reach) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (double along = 0.25D; along < reach; along += 0.25D) {
            Vec3 point = start.add(axis.scale(along));
            cursor.set(point.x, point.y, point.z);
            if (!level.isLoaded(cursor) || level.getBlockState(cursor).isCollisionShapeFullBlock(level, cursor)) {
                return along;
            }
        }
        return reach;
    }

    private static boolean touches(Zone zone, LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        return zone.contains(box.getCenter(), BurnTuning.BODY_SLACK)
                || zone.contains(entity.getEyePosition(), BurnTuning.BODY_SLACK)
                || zone.contains(new Vec3(box.getCenter().x, box.minY + 0.1D, box.getCenter().z),
                        BurnTuning.BODY_SLACK);
    }

    private static boolean burnable(LivingEntity entity) {
        if (!entity.isAlive() || entity.isSpectator()) {
            return false;
        }
        return !(entity instanceof Player player) || !player.isCreative();
    }

    private static void scald(LivingEntity entity, int ticks) {
        if (!entity.isAlive()) {
            return;
        }
        int[] held = EXPOSURE.computeIfAbsent(entity, key -> new int[1]);
        held[0] += ticks;
        MobEffectInstance current = entity.getEffect(SKIN_BURNS);
        int amplifier = BurnTuning.amplifier(held[0]);
        int duration = BurnTuning.duration(held[0]);
        if (current != null) {
            amplifier = Math.max(amplifier, current.getAmplifier());
            duration = Math.max(duration, current.getDuration());
        }
        entity.addEffect(new MobEffectInstance(SKIN_BURNS, duration, amplifier));
    }

    private static void recover(ServerLevel level, Set<LivingEntity> scalded) {
        Iterator<Map.Entry<LivingEntity, int[]>> entries = EXPOSURE.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<LivingEntity, int[]> entry = entries.next();
            LivingEntity entity = entry.getKey();
            if (entity.level() != level || scalded.contains(entity)) {
                continue;
            }
            int[] held = entry.getValue();
            held[0] -= BurnTuning.RECOVERY_PER_SCAN;
            if (held[0] <= 0 || !entity.isAlive() || !entity.hasEffect(SKIN_BURNS)) {
                entries.remove();
            }
        }
    }
}
