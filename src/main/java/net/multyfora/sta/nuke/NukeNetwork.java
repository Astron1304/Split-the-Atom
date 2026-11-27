package net.multyfora.sta.nuke;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class NukeNetwork {

    private NukeNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");

        registrar.playToClient(NukeStartPayload.TYPE, NukeStartPayload.STREAM_CODEC,
                (payload, context) -> NukeClient.handleStart(payload));
        registrar.playToClient(NukeClearPayload.TYPE, NukeClearPayload.STREAM_CODEC,
                (payload, context) -> NukeClient.handleClear());
        registrar.playToClient(EmpPayload.TYPE, EmpPayload.STREAM_CODEC,
                (payload, context) -> Emp.handleClient(payload));
    }
}
