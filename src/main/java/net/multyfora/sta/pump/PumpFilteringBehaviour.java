package net.multyfora.sta.pump;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

import net.neoforged.neoforge.fluids.FluidStack;

public class PumpFilteringBehaviour extends FilteringBehaviour {

    private final IndustrialPumpBlockEntity pump;

    public PumpFilteringBehaviour(IndustrialPumpBlockEntity be, ValueBoxTransform slot) {
        super(be, slot);
        pump = be;
    }

    @Override
    public boolean test(FluidStack stack) {
        if (!isActive())
            return true;
        ResourceLocation selected = pump.getFilterFluid();
        if (selected == null)
            return true;
        return selected.equals(BuiltInRegistries.FLUID.getKey(stack.getFluid()));
    }

    @Override
    public void onShortInteract(Player player, InteractionHand hand, Direction side, BlockHitResult hitResult) {
    }

    @Override
    public MutableComponent getTip() {
        return Component.translatable("gui.sta.pump_filter.hold_to_set");
    }
}
