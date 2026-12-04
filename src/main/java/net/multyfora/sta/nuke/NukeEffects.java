package net.multyfora.sta.nuke;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.radiation.Fallout;
import net.multyfora.sta.siren.NukeWarnings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.multyfora.sta.compat.sable.SableCompat;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class NukeEffects {

    public static final int MAX_ACTIVE = 8;
    private static final double THERMAL_PULSE_SECONDS = 0.15D;
    private static final double LETHAL_DAMAGE = 5000.0D;
    public static final ResourceKey<DamageType> NUCLEAR_BLAST = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "nuclear_blast"));

    public static final class Detonation {
        final int id;
        final ResourceKey<Level> dimension;
        final Vec3 pos;
        final float power;
        final double groundY;
        final double solidY;
        long startTick;
        final int lifetimeTicks;
        @Nullable
        final NukeDestruction destruction;
        final Set<UUID> struck = new HashSet<>();
        boolean flashed;

        Detonation(int id, ServerLevel level, Vec3 pos, float power, double groundY, double solidY,
                boolean destroyBlocks) {
            this.id = id;
            this.dimension = level.dimension();
            this.pos = pos;
            this.power = power;
            this.groundY = groundY;
            this.solidY = solidY;
            this.startTick = level.getGameTime();
            this.lifetimeTicks = (int) Math.ceil(visibleSeconds(power) * 20.0D);
            this.destruction = destroyBlocks ? new NukeDestruction(level, pos, power, solidY, id) : null;
        }

        public int id() {
            return id;
        }

        public Vec3 pos() {
            return pos;
        }

        public float power() {
            return power;
        }

        public ResourceKey<Level> dimension() {
            return dimension;
        }

        public boolean destroysBlocks() {
            return destruction != null;
        }

        NukeStartPayload toPayload(long now) {
            return new NukeStartPayload(id, dimension, pos.x, pos.y, pos.z, power, groundY, solidY, startTick, now);
        }
    }

    public record Burst(Vec3 pos, float power) {
    }

    private static final int RECENT_KEPT = 64;
    private static final Deque<Burst> RECENT = new ArrayDeque<>();
    private static final Map<Integer, Detonation> ACTIVE = new LinkedHashMap<>();
    private static final List<NukeDestruction> LINGERING = new ArrayList<>();
    private static int nextId = 1;

    private NukeEffects() {
    }

    public static double visibleSeconds(double power) {
        return 155.0D * NukeScale.cloudTimeScale(power);
    }

    @Nullable
    public static Detonation detonate(ServerLevel level, Vec3 pos, float power, boolean destroyBlocks) {
        if (ACTIVE.size() >= MAX_ACTIVE) {
            return null;
        }
        power = Mth.clamp(power, NukeScale.MIN_POWER, NukeScale.MAX_POWER);
        Detonation detonation = new Detonation(nextId++, level, pos, power, findGround(level, pos, true),
                findGround(level, pos, false), destroyBlocks);
        ACTIVE.put(detonation.id, detonation);
        RECENT.addLast(new Burst(pos, power));
        if (RECENT.size() > RECENT_KEPT) {
            RECENT.removeFirst();
        }
        Fallout.prompt(level, pos, power);
        Fallout.depositBurst(level, pos, power, detonation.groundY);
        NukeWarnings.report(level, pos, power, NukeWarnings.AFTERMATH_TICKS);
        PacketDistributor.sendToPlayersInDimension(level, detonation.toPayload(level.getGameTime()));
        Emp.blast(level, pos, power);
        return detonation;
    }

    static double findGround(ServerLevel level, Vec3 pos, boolean fluids) {
        BlockPos.MutableBlockPos cursor = BlockPos.containing(pos).mutable();
        level.getChunk(cursor.getX() >> 4, cursor.getZ() >> 4);
        if (fluids && !(level.getFluidState(cursor).isEmpty() && level.getFluidState(cursor.above()).isEmpty())) {
            int ceiling = Math.min(level.getMaxBuildHeight() - 1, cursor.getY() + 512);
            while (cursor.getY() < ceiling && !level.getFluidState(cursor.above()).isEmpty()) {
                cursor.move(0, 1, 0);
            }
            return cursor.getY() + 1.0D;
        }
        int floor = Math.max(level.getMinBuildHeight(), cursor.getY() - 512);
        for (; cursor.getY() >= floor; cursor.move(0, -1, 0)) {
            if (!level.isLoaded(cursor)) {
                break;
            }
            BlockState state = level.getBlockState(cursor);
            if (state.blocksMotion() || fluids && !state.getFluidState().isEmpty()) {
                return cursor.getY() + 1.0D;
            }
        }
        return pos.y - 4096.0D;
    }

    public static int clearAll(MinecraftServer server) {
        int count = ACTIVE.size();
        ACTIVE.clear();
        LINGERING.clear();
        Emp.clearBlasts(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(player, new NukeClearPayload());
        }
        return count;
    }

    public static int setAge(MinecraftServer server, double seconds) {
        for (Detonation detonation : ACTIVE.values()) {
            ServerLevel level = server.getLevel(detonation.dimension);
            if (level == null) {
                continue;
            }
            detonation.startTick = level.getGameTime() - Math.round(seconds * 20.0D);
            detonation.flashed |= seconds >= THERMAL_PULSE_SECONDS;
            PacketDistributor.sendToPlayersInDimension(level, detonation.toPayload(level.getGameTime()));
        }
        return ACTIVE.size();
    }

    public static boolean shatters(BlockState state, BlockPos pos, double distance, float power, double jitter) {
        return NukeDestruction.shatters(state, pos, distance, power, jitter);
    }

    public static List<Burst> recentBursts() {
        return List.copyOf(RECENT);
    }

    public static Collection<Detonation> active() {
        return ACTIVE.values();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        LINGERING.removeIf(destruction -> {
            destruction.tick(Double.POSITIVE_INFINITY);
            return destruction.done();
        });
        if (ACTIVE.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Iterator<Detonation> it = ACTIVE.values().iterator(); it.hasNext(); ) {
            Detonation detonation = it.next();
            ServerLevel level = server.getLevel(detonation.dimension);
            if (level == null) {
                it.remove();
                continue;
            }
            long age = level.getGameTime() - detonation.startTick;
            if (age > detonation.lifetimeTicks) {
                it.remove();
                if (detonation.destruction != null && !detonation.destruction.done()) {
                    LINGERING.add(detonation.destruction);
                }
                continue;
            }
            double seconds = age / 20.0D;
            if (!detonation.flashed && seconds >= THERMAL_PULSE_SECONDS) {
                detonation.flashed = true;
                thermalFlash(level, detonation);
            }
            double front = NukeScale.shockRadius(detonation.power, seconds);
            if (front < reach(detonation) + 8.0D) {
                strikeEntities(level, detonation, front);
            }
            if (detonation.destruction != null && !detonation.destruction.done()) {
                detonation.destruction.tick(front);
            }
        }
    }

    private static double reach(Detonation detonation) {
        return NukeScale.GLASS * NukeScale.scale(detonation.power);
    }

    private static void thermalFlash(ServerLevel level, Detonation detonation) {
        double radius = NukeScale.THERMAL * NukeScale.scale(detonation.power);
        for (Entity entity : level.getEntities((Entity) null, new AABB(detonation.pos, detonation.pos).inflate(radius),
                entity -> entity instanceof LivingEntity)) {
            Vec3 eye = entity.getEyePosition();
            double distance = eye.distanceTo(detonation.pos);
            if (distance > radius || !canSee(level, detonation.pos, eye, entity)) {
                continue;
            }
            float heat = (float) (1.0D - distance / radius);
            entity.igniteForSeconds(4.0F + 14.0F * heat);
            entity.hurt(level.damageSources().inFire(), 2.0F + 18.0F * heat * heat);
            if (entity instanceof Player player && player.isAlive()) {
                StaAdvancements.award(player, StaAdvancements.NUKE_FLASH);
            }
        }
    }

    private static boolean canSee(ServerLevel level, Vec3 from, Vec3 to, Entity entity) {
        if (from.distanceToSqr(to) < 4.0D) {
            return true;
        }
        if (!loadedAlong(level, from, to)) {
            return true;
        }
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static boolean loadedAlong(ServerLevel level, Vec3 from, Vec3 to) {
        double x0 = from.x / 16.0D;
        double z0 = from.z / 16.0D;
        double dx = to.x / 16.0D - x0;
        double dz = to.z / 16.0D - z0;
        int cx = Mth.floor(x0);
        int cz = Mth.floor(z0);
        int endX = Mth.floor(to.x / 16.0D);
        int endZ = Mth.floor(to.z / 16.0D);
        int stepX = dx > 0.0D ? 1 : -1;
        int stepZ = dz > 0.0D ? 1 : -1;
        double deltaX = dx == 0.0D ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dx);
        double deltaZ = dz == 0.0D ? Double.POSITIVE_INFINITY : Math.abs(1.0D / dz);
        double nextX = dx == 0.0D ? Double.POSITIVE_INFINITY : (dx > 0.0D ? cx + 1 - x0 : x0 - cx) * deltaX;
        double nextZ = dz == 0.0D ? Double.POSITIVE_INFINITY : (dz > 0.0D ? cz + 1 - z0 : z0 - cz) * deltaZ;
        for (int i = 0; i < 1024; i++) {
            if (!level.hasChunk(cx, cz)) {
                return false;
            }
            if (cx == endX && cz == endZ) {
                return true;
            }
            if (nextX < nextZ) {
                cx += stepX;
                nextX += deltaX;
            } else {
                cz += stepZ;
                nextZ += deltaZ;
            }
        }
        return true;
    }

    private static boolean irradiateDisc(ItemEntity item) {
        ItemStack stack = item.getItem();
        if (!stack.has(DataComponents.JUKEBOX_PLAYABLE) || stack.is(SplittheAtom.MUSIC_DISC_GEIGER.get())) {
            return false;
        }
        item.setItem(new ItemStack(SplittheAtom.MUSIC_DISC_GEIGER.get(), stack.getCount()));
        item.setInvulnerable(true);
        item.setUnlimitedLifetime();
        item.clearFire();
        item.setDeltaMovement(item.getDeltaMovement().add(0.0D, 0.2D, 0.0D));
        item.hurtMarked = true;
        return true;
    }

    private static DamageSource blast(ServerLevel level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(NUCLEAR_BLAST));
    }

    private static void strikeEntities(ServerLevel level, Detonation detonation, double front) {
        double radius = Math.min(front, reach(detonation));
        SableCompat.push(level, detonation.pos, detonation.power, radius, detonation.struck);
        List<Entity> reached = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, new AABB(detonation.pos, detonation.pos).inflate(radius),
                entity -> !entity.isSpectator() && !(entity instanceof FallingBlockEntity)
                        && !(entity instanceof PartEntity<?>))) {
            if (entity.position().distanceTo(detonation.pos) <= radius && !detonation.struck.contains(entity.getUUID())) {
                reached.add(entity);
            }
        }
        for (Entity entity : reached) {
            detonation.struck.add(entity.getUUID());
            Vec3 offset = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D).subtract(detonation.pos);
            double distance = Math.max(offset.length(), 0.5D);
            double pressure = NukeScale.overpressure(detonation.power, distance);
            if (entity instanceof ItemEntity item && irradiateDisc(item)) {
                continue;
            }
            if (entity instanceof Player player && player.getAbilities().invulnerable) {
                pressure *= 0.6D;
            } else if (entity instanceof EnderDragon dragon) {
                dragon.hurt(dragon.head, blast(level), (float) (LETHAL_DAMAGE * pressure));
            } else if (entity instanceof LivingEntity) {
                entity.hurt(blast(level), (float) (LETHAL_DAMAGE * pressure));
                if (entity instanceof Player player && player.isAlive()) {
                    StaAdvancements.award(player, StaAdvancements.NUKE_SURVIVED);
                }
            } else if (distance < NukeScale.FIREBALL * NukeScale.scale(detonation.power)) {
                entity.discard();
                continue;
            }
            Vec3 direction = offset.scale(1.0D / distance);
            double push = Math.min(3.2D, 5.0D * pressure);
            entity.push(direction.x * push, Math.max(direction.y, 0.0D) * push * 0.6D + push * 0.25D,
                    direction.z * push);
            entity.hurtMarked = true;
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTo(player);
        }
    }

    private static void syncTo(ServerPlayer player) {
        ResourceKey<Level> dimension = player.level().dimension();
        for (Detonation detonation : ACTIVE.values()) {
            if (detonation.dimension == dimension) {
                PacketDistributor.sendToPlayer(player, detonation.toPayload(player.serverLevel().getGameTime()));
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ACTIVE.values().removeIf(detonation -> detonation.dimension == level.dimension());
            LINGERING.removeIf(destruction -> destruction.level() == level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        LINGERING.clear();
        nextId = 1;
        NukeWarnings.clear();
    }
}
