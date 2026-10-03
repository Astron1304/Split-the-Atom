package net.multyfora.sta.pump;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public class PumpFilterNetwork {

    private static final double REACH = 8.0D;

    private PumpFilterNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(PumpFilterSelectPayload.TYPE, PumpFilterSelectPayload.STREAM_CODEC,
                PumpFilterNetwork::handleSelect);
    }

    private static void handleSelect(PumpFilterSelectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            if (payload.pos().distSqr(player.blockPosition()) > REACH * REACH)
                return;
            ServerLevel level = player.serverLevel();
            if (!(level.getBlockEntity(payload.pos()) instanceof IndustrialPumpBlockEntity pump))
                return;

            ResourceLocation fluid = payload.fluid();
            if (fluid != null) {
                Fluid candidate = BuiltInRegistries.FLUID.getOptional(fluid).orElse(null);
                if (candidate == null || candidate == Fluids.EMPTY)
                    fluid = null;
            }
            pump.setFilterFluid(fluid);
        });
    }
}
