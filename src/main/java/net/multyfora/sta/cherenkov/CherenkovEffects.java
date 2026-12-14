package net.multyfora.sta.cherenkov;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

import javax.annotation.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class CherenkovEffects {

    public static final float DEFAULT_SCALE = 1.0F;
    public static final float MIN_SCALE = 0.25F;
    public static final float MAX_SCALE = 8.0F;
    public static final int DEFAULT_DURATION_SECONDS = 30;
    public static final int MIN_DURATION_SECONDS = 1;
    public static final int MAX_DURATION_SECONDS = 600;
    public static final int MAX_ACTIVE = 32;

    public record Effect(int id, ResourceKey<Level> dimension, Vec3 pos, float scale, long startTick,
            int durationTicks, @Nullable BlockPos vessel) {

        public long endTick() {
            return startTick + durationTicks;
        }

        public CherenkovStartPayload toPayload() {
            return new CherenkovStartPayload(id, dimension, pos.x, pos.y, pos.z, scale, startTick, durationTicks,
                    Optional.ofNullable(vessel));
        }
    }

    private static final Map<Integer, Effect> ACTIVE = new LinkedHashMap<>();
    private static int nextId = 1;

    private CherenkovEffects() {
    }

    public static OptionalInt start(ServerLevel level, Vec3 pos, float scale, int durationTicks) {
        if (ACTIVE.size() >= MAX_ACTIVE) {
            return OptionalInt.empty();
        }
        pos = SableCompat.toPlot(level, pos);
        SteelVatBlockEntity vat = findVessel(level, pos);
        if (Float.isNaN(scale)) {
            scale = vat == null ? DEFAULT_SCALE : (2 * vat.getRadius() + 1) / 3.4F;
        }
        int id = nextId++;
        Effect effect = new Effect(id, level.dimension(), pos,
                Mth.clamp(scale, MIN_SCALE, MAX_SCALE),
                level.getGameTime(),
                Mth.clamp(durationTicks, MIN_DURATION_SECONDS * 20, MAX_DURATION_SECONDS * 20),
                vat == null ? null : vat.getBlockPos().immutable());
        ACTIVE.put(id, effect);
        PacketDistributor.sendToPlayersInDimension(level, effect.toPayload());
        return OptionalInt.of(id);
    }

    @Nullable
    public static SteelVatBlockEntity findVessel(ServerLevel level, Vec3 pos) {
        BlockPos.MutableBlockPos cursor = BlockPos.containing(pos).mutable();
        for (int i = 0; i <= SteelVatStructure.MAX_HEIGHT && level.isLoaded(cursor); i++, cursor.move(0, -1, 0)) {
            if (!(level.getBlockEntity(cursor) instanceof SteelVatBlockEntity part)) {
                if (!level.getBlockState(cursor).isAir()) {
                    return null;
                }
                continue;
            }
            SteelVatBlockEntity vat = part.getControllerBE();
            if (vat == null) {
                return null;
            }
            BlockPos center = vat.getBlockPos();
            boolean inside = SteelVatStructure.isInterior(Mth.floor(pos.x) - center.getX(),
                    Mth.floor(pos.z) - center.getZ(), vat.getRadius(), vat.getBevel())
                    && pos.y > center.getY() + 1 && pos.y <= center.getY() + vat.getHeight();
            return inside ? vat : null;
        }
        return null;
    }

    public static boolean stop(MinecraftServer server, int id) {
        Effect effect = ACTIVE.remove(id);
        if (effect == null) {
            return false;
        }
        broadcastStop(server, effect);
        return true;
    }

    public static int stopAll(MinecraftServer server) {
        int stopped = ACTIVE.size();
        ACTIVE.clear();
        PacketDistributor.sendToAllPlayers(new CherenkovStopPayload(CherenkovStopPayload.ALL));
        return stopped;
    }

    public static Collection<Effect> active() {
        return Collections.unmodifiableCollection(ACTIVE.values());
    }

    private static void broadcastStop(MinecraftServer server, Effect effect) {
        ServerLevel level = server.getLevel(effect.dimension());
        if (level != null) {
            PacketDistributor.sendToPlayersInDimension(level, new CherenkovStopPayload(effect.id()));
        }
    }

    private static void syncTo(ServerPlayer player) {
        ResourceKey<Level> dimension = player.level().dimension();
        for (Effect effect : ACTIVE.values()) {
            if (effect.dimension() == dimension) {
                PacketDistributor.sendToPlayer(player, effect.toPayload());
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<Effect> expired = null;
        for (Iterator<Effect> it = ACTIVE.values().iterator(); it.hasNext(); ) {
            Effect effect = it.next();
            ServerLevel level = server.getLevel(effect.dimension());
            if (level == null || level.getGameTime() >= effect.endTick()) {
                it.remove();
                if (expired == null) {
                    expired = new ArrayList<>();
                }
                expired.add(effect);
            }
        }
        if (expired != null) {
            for (Effect effect : expired) {
                broadcastStop(server, effect);
            }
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

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ACTIVE.values().removeIf(effect -> effect.dimension() == level.dimension());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        nextId = 1;
    }
}
