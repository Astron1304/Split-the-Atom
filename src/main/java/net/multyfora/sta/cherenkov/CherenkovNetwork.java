package net.multyfora.sta.cherenkov;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class CherenkovNetwork {

    private CherenkovNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");

        registrar.playToClient(CherenkovStartPayload.TYPE, CherenkovStartPayload.STREAM_CODEC,
                (payload, context) -> CherenkovClient.handleStart(payload));
        registrar.playToClient(CherenkovStopPayload.TYPE, CherenkovStopPayload.STREAM_CODEC,
                (payload, context) -> CherenkovClient.handleStop(payload));
    }
}
