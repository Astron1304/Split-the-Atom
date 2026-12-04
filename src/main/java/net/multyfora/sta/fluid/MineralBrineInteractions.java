package net.multyfora.sta.fluid;

import com.simibubi.create.api.event.PipeCollisionEvent;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry.InteractionInformation;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class MineralBrineInteractions {

    public static void register() {
        FluidInteractionRegistry.addInteraction(NeoForgeMod.LAVA_TYPE.value(), new InteractionInformation(
                StaFluids.MINERAL_BRINE_TYPE.get(),
                fluidState -> fluidState.isSource() ? Blocks.OBSIDIAN.defaultBlockState() : pegmatite()));
    }

    @SubscribeEvent
    public static void onPipeFlowCollision(PipeCollisionEvent.Flow event) {
        Fluid f1 = event.getFirstFluid();
        Fluid f2 = event.getSecondFluid();
        if (f1 == Fluids.LAVA && isBrine(f2) || f2 == Fluids.LAVA && isBrine(f1)) {
            event.setState(pegmatite());
        }
    }

    @SubscribeEvent
    public static void onPipeSpillCollision(PipeCollisionEvent.Spill event) {
        Fluid pf = event.getPipeFluid();
        Fluid wf = event.getWorldFluid();
        if (pf == Fluids.LAVA && isBrine(wf) || wf == Fluids.FLOWING_LAVA && isBrine(pf)) {
            event.setState(pegmatite());
        }
    }

    private static boolean isBrine(Fluid fluid) {
        return fluid.isSame(StaFluids.MINERAL_BRINE.get());
    }

    private static BlockState pegmatite() {
        return SplittheAtom.PEGMATITE.get().defaultBlockState();
    }

    private MineralBrineInteractions() {
    }
}
