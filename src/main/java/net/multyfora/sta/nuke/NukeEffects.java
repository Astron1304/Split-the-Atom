package net.multyfora.sta.nuke;

import java.util.ArrayList;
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

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.SubscribeEvent;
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
    private static final double LETHAL_DAMAGE = 220.0D;

    public static final class Detonation {
        final int id;
        final ResourceKey<Level> dimension;
        final Vec3 pos;
        final float power;
        final double groundY;
        long startTick;
        final int lifetimeTicks;
        @Nullable
        final NukeDestruction destruction;
        final Set<UUID> struck = new HashSet<>();
        boolean flashed;

        Detonation(int id, ServerLevel level, Vec3 pos, float power, double groundY, boolean destroyBlocks) {
            this.id = id;
            this.dimension = level.dimension();
            this.pos = pos;
            this.power = power;
            this.groundY = groundY;
            this.startTick = level.getGameTime();
            this.lifetimeTicks = (int) Math.ceil(visibleSeconds(power) * 20.0D);
            this.destruction = destroyBlocks ? new NukeDestruction(level, pos, power, groundY, id) : null;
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

        NukeStartPayload toPayload() {
            return new NukeStartPayload(id, dimension, pos.x, pos.y, pos.z, power, groundY, startTick);
        }
    }

    private static final Map<Integer, Detonation> ACTIVE = new LinkedHashMap<>();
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
        Detonation detonation = new Detonation(nextId++, level, pos, power, findGround(level, pos), destroyBlocks);
        ACTIVE.put(detonation.id, detonation);
        PacketDistributor.sendToPlayersInDimension(level, detonation.toPayload());
        return detonation;
    }

    static double findGround(ServerLevel level, Vec3 pos) {
        BlockPos.MutableBlockPos cursor = BlockPos.containing(pos).mutable();
        int floor = Math.max(level.getMinBuildHeight(), cursor.getY() - 512);
        for (; cursor.getY() >= floor; cursor.move(0, -1, 0)) {
            if (!level.isLoaded(cursor)) {
                break;
            }
            BlockState state = level.getBlockState(cursor);
            if (state.blocksMotion() || !state.getFluidState().isEmpty()) {
                return cursor.getY() + 1.0D;
            }
        }
        return pos.y - 4096.0D;
    }

    public static int clearAll(MinecraftServer server) {
        int count = ACTIVE.size();
        ACTIVE.clear();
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
            PacketDistributor.sendToPlayersInDimension(level, detonation.toPayload());
        }
        return ACTIVE.size();
    }

    public static Collection<Detonation> active() {
        return ACTIVE.values();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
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
            if (detonation.destruction != null && !detonation.destruction.finished()) {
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
        }
    }

    private static boolean canSee(ServerLevel level, Vec3 from, Vec3 to, Entity entity) {
        if (from.distanceToSqr(to) < 4.0D) {
            return true;
        }
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static void strikeEntities(ServerLevel level, Detonation detonation, double front) {
        double radius = Math.min(front, reach(detonation));
        List<Entity> reached = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, new AABB(detonation.pos, detonation.pos).inflate(radius),
                entity -> !entity.isSpectator() && !(entity instanceof FallingBlockEntity))) {
            if (entity.position().distanceTo(detonation.pos) <= radius && !detonation.struck.contains(entity.getUUID())) {
                reached.add(entity);
            }
        }
        for (Entity entity : reached) {
            detonation.struck.add(entity.getUUID());
            Vec3 offset = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D).subtract(detonation.pos);
            double distance = Math.max(offset.length(), 0.5D);
            double pressure = NukeScale.overpressure(detonation.power, distance);
            if (entity instanceof Player player && player.getAbilities().invulnerable) {
                pressure *= 0.6D;
            } else if (entity instanceof LivingEntity) {
                entity.hurt(level.damageSources().explosion(null, null), (float) (LETHAL_DAMAGE * pressure));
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
                PacketDistributor.sendToPlayer(player, detonation.toPayload());
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ACTIVE.values().removeIf(detonation -> detonation.dimension == level.dimension());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        nextId = 1;
    }
}
