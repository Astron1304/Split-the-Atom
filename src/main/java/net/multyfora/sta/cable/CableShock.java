package net.multyfora.sta.cable;

import java.util.Map;
import java.util.WeakHashMap;

import net.multyfora.sta.compat.sable.SableCompat;
import net.minecraft.world.entity.player.Player;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CableShock {

    public static final ResourceKey<DamageType> ELECTROCUTION = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "electrocution"));

    private static final Map<Entity, Long> NEXT_TOUCH = new WeakHashMap<>();

    private CableShock() {
    }

    public static DamageSource damage(Level level) {
        Holder<DamageType> type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ELECTROCUTION);
        return new DamageSource(type);
    }

    public static void touch(ServerLevel level, BlockPos pos, BlockState state, Entity entity) {
        if (!(entity instanceof LivingEntity living) || !ready(level, living)) {
            return;
        }
        Vec3 contact = contact(level, pos, state, living);
        if (contact == null) {
            return;
        }
        strike(level, living, contact, power(level, pos, state));
    }

    public static boolean ready(ServerLevel level, LivingEntity living) {
        if (!living.isAlive() || living.isSpectator()) {
            return false;
        }
        long now = level.getGameTime();
        Long next = NEXT_TOUCH.get(living);
        return next == null || now >= next || next - now > CableTuning.SHOCK_COOLDOWN;
    }

    public static void strike(ServerLevel level, LivingEntity living, Vec3 contact, float power) {
        long now = level.getGameTime();
        if (power < 0.0F) {
            NEXT_TOUCH.put(living, now + CableTuning.IDLE_COOLDOWN);
            return;
        }
        NEXT_TOUCH.put(living, now + CableTuning.SHOCK_COOLDOWN);
        float damage = Math.min(CableTuning.SHOCK_MAX_DAMAGE, CableTuning.SHOCK_BASE_DAMAGE
                + CableTuning.SHOCK_DAMAGE_PER_DECADE * (float) Math.log10(1.0D + power));
        if (living.hurt(damage(level), damage)) {
            if (living instanceof Player player && player.isAlive()) {
                StaAdvancements.award(player, StaAdvancements.SHOCKED);
            }
            double dx = contact.x - living.getX();
            double dz = contact.z - living.getZ();
            if (dx * dx + dz * dz < 1.0E-4D) {
                dx = level.random.nextDouble() - 0.5D;
                dz = level.random.nextDouble() - 0.5D;
            }
            living.knockback(CableTuning.SHOCK_KNOCKBACK, dx, dz);
            living.hurtMarked = true;
        }
        sparks(level, contact, living);
    }

    private static Vec3 contact(ServerLevel level, BlockPos pos, BlockState state, LivingEntity living) {
        AABB world = living.getBoundingBox();
        Vec3 centre = SableCompat.toLocal(level, Vec3.atCenterOf(pos), world.getCenter());
        AABB body = world.move(centre.subtract(world.getCenter()));
        Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AABB part : state.getShape(level, pos).toAabbs()) {
            AABB box = part.move(pos);
            if (!box.inflate(CableTuning.TOUCH_REACH).intersects(body)) {
                continue;
            }
            Vec3 point = new Vec3(Mth.clamp(centre.x, box.minX, box.maxX), Mth.clamp(centre.y, box.minY, box.maxY),
                    Mth.clamp(centre.z, box.minZ, box.maxZ));
            double distance = point.distanceToSqr(centre);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = point;
            }
        }
        return best == null ? null : SableCompat.toWorld(level, best);
    }

    public static float power(Level level, BlockPos pos, BlockState state) {
        float power = CableTuning.SHOCK_NEEDS_POWER ? -1.0F : 0.0F;
        for (Direction side : Direction.values()) {
            if (!CableShape.connected(state, side)) {
                continue;
            }
            CableNet.End end = CableNet.walk(level, pos, side);
            CableEndpointBlockEntity source = CableNet.endpoint(level, end);
            if (source != null && source.energises(end.face(), 0)) {
                power = Math.max(power, source.rate());
            }
        }
        return power;
    }

    private static void sparks(ServerLevel level, Vec3 contact, LivingEntity living) {
        RandomSource random = level.random;
        AABB body = living.getBoundingBox();
        for (int i = 0; i < 3; i++) {
            Vec3 target = new Vec3(Mth.lerp(0.15D + random.nextDouble() * 0.7D, body.minX, body.maxX),
                    Mth.lerp(0.1D + random.nextDouble() * 0.8D, body.minY, body.maxY),
                    Mth.lerp(0.15D + random.nextDouble() * 0.7D, body.minZ, body.maxZ));
            arc(level, contact, target.subtract(contact));
        }
        for (int i = 0; i < 3; i++) {
            Vec3 stray = new Vec3(random.nextDouble() - 0.5D, random.nextDouble() - 0.2D, random.nextDouble() - 0.5D)
                    .normalize().scale(0.5D + random.nextDouble() * 0.7D);
            arc(level, contact, stray);
        }
        Vec3 away = body.getCenter().subtract(contact);
        away = away.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 1.0D, 0.0D) : away.normalize();
        for (int i = 0; i < 18; i++) {
            double speed = 0.12D + random.nextDouble() * 0.2D;
            double vx = away.x * 0.08D + (random.nextDouble() - 0.5D) * speed * 2.0D;
            double vy = 0.1D + random.nextDouble() * speed;
            double vz = away.z * 0.08D + (random.nextDouble() - 0.5D) * speed * 2.0D;
            level.sendParticles(StaParticles.ELECTRIC_SPARK.get(), contact.x, contact.y, contact.z, 0, vx, vy, vz,
                    1.0D);
        }
        level.playSound(null, contact.x, contact.y, contact.z, StaSounds.CABLE_ZAP.get(), SoundSource.BLOCKS, 0.9F,
                0.85F + random.nextFloat() * 0.35F);
    }

    private static void arc(ServerLevel level, Vec3 from, Vec3 reach) {
        level.sendParticles(StaParticles.ELECTRIC_ARC.get(), from.x, from.y, from.z, 0, reach.x, reach.y, reach.z,
                1.0D);
    }
}
