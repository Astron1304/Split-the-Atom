package net.multyfora.sta.heat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public class WaterHeatNetwork {

    private static final String OVERLAY_KEY = "staGoggleOverlay";

    private WaterHeatNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");

        registrar.playToServer(WaterBodyQuery.TYPE, WaterBodyQuery.STREAM_CODEC, WaterHeatNetwork::handleQuery);

        registrar.playToClient(WaterBodyInfo.TYPE, WaterBodyInfo.STREAM_CODEC,
                (info, context) -> WaterHeatClient.handle(info));
        registrar.playToClient(GoggleOverlayState.TYPE, GoggleOverlayState.STREAM_CODEC,
                (state, context) -> WaterHeatClient.setOverlayEnabled(state.enabled()));
    }

    public static boolean isOverlayEnabled(ServerPlayer player) {
        return player.getPersistentData().getBoolean(OVERLAY_KEY);
    }

    public static boolean setOverlayEnabled(ServerPlayer player, boolean enabled) {
        player.getPersistentData().putBoolean(OVERLAY_KEY, enabled);
        player.connection.send(new GoggleOverlayState(enabled));
        return enabled;
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.connection.send(new GoggleOverlayState(isOverlayEnabled(player)));
        }
    }

    private static final double QUERY_REACH = 64.0D;

    private static void handleQuery(WaterBodyQuery query, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (query.pos().distSqr(player.blockPosition()) > QUERY_REACH * QUERY_REACH) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!level.isLoaded(query.pos())) {
                return;
            }

            WaterHeat.revalidate(level, query.pos(), result -> {
                WaterBodyInfo reply;
                if (result instanceof WaterHeat.HeatResult.Inspected inspected) {
                    reply = WaterBodyInfo.of(query.pos(), inspected.body());
                } else if (result instanceof WaterHeat.HeatResult.Heated heated) {
                    reply = WaterBodyInfo.of(query.pos(), heated.body());
                } else if (result instanceof WaterHeat.HeatResult.Unheatable) {
                    reply = new WaterBodyInfo(query.pos().immutable(), HeatTuning.AMBIENT_TEMPERATURE,
                            HeatTuning.MAX_HEATABLE_BLOCKS, true, 0.0D);
                } else {
                    reply = WaterBodyInfo.none(query.pos());
                }
                player.connection.send(reply);
            });
        });
    }
}
