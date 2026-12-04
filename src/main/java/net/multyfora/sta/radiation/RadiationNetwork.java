package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.client.ClientRadiation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class RadiationNetwork {

    public static final int EVENT_VOMIT = 1;
    public static final int EVENT_BLEED = 2;
    public static final int EVENT_COLLAPSE = 3;
    public static final int EVENT_PROMPT = 4;

    private RadiationNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(RadiationStatusPayload.TYPE, RadiationStatusPayload.STREAM_CODEC,
                (payload, context) -> ClientRadiation.handleStatus(payload));
        registrar.playToClient(RadiationEventPayload.TYPE, RadiationEventPayload.STREAM_CODEC,
                (payload, context) -> ClientRadiation.handleEvent(payload));
        registrar.playToClient(FalloutSyncPayload.TYPE, FalloutSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientRadiation.handleFallout(payload));
        registrar.playToClient(MedicalReportPayload.TYPE, MedicalReportPayload.STREAM_CODEC,
                (payload, context) -> ClientRadiation.handleReport(payload));
    }

    public static void event(ServerPlayer player, int event) {
        if (player.connection != null) {
            PacketDistributor.sendToPlayer(player, new RadiationEventPayload(event));
        }
    }

    public static void status(ServerPlayer player, PlayerRadiation data, boolean exempt) {
        if (player.connection == null) {
            return;
        }
        Physiology body = data.body;
        int collapse = (int) Math.max(0L, data.collapseUntil - player.level().getGameTime());
        PacketDistributor.sendToPlayer(player, new RadiationStatusPayload((float) data.ambientRate,
                (float) data.doseRate, (float) data.lifetime,
                (float) data.recentDose(PlayerRadiation.HISTORY_HOURS), (float) data.external,
                (float) (data.internal + data.radioiodine), (float) data.nauseaFelt(),
                (float) RadiationSymptoms.fatigue(data), (float) body.fever(), (float) body.bleeding(),
                (float) body.gutDistress(), (float) body.vascular, (float) body.failure, body.skinLevel(),
                data.phase.ordinal(), collapse, ProtectiveGear.sealedPieces(player), exempt));
        data.dirty = false;
    }

    public static void fallout(ServerPlayer player) {
        if (player.connection != null) {
            PacketDistributor.sendToPlayer(player, FalloutSyncPayload.of(FalloutSavedData.get(player.serverLevel())));
        }
    }

    public static void fallout(ServerLevel level) {
        PacketDistributor.sendToPlayersInDimension(level, FalloutSyncPayload.of(FalloutSavedData.get(level)));
    }

    public static void report(ServerPlayer player, PlayerRadiation data) {
        if (player.connection != null) {
            PacketDistributor.sendToPlayer(player,
                    MedicalReportPayload.of(data, player.getGameProfile().getName()));
        }
    }
}
