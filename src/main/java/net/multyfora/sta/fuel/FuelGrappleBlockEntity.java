package net.multyfora.sta.fuel;

import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class FuelGrappleBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final float OPEN_STEP = 0.125F;

    private float open;
    private float openLast = -1.0F;

    public FuelGrappleBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.FUEL_GRAPPLE_ENTITY.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || !level.isClientSide) {
            return;
        }
        float target = target();
        if (openLast < 0.0F) {
            open = target;
        }
        openLast = open;
        open += Math.max(-OPEN_STEP, Math.min(OPEN_STEP, target - open));
    }

    float open(float partialTick) {
        if (openLast < 0.0F) {
            return target();
        }
        return openLast + (open - openLast) * partialTick;
    }

    private float target() {
        return getBlockState().getValue(FuelGrappleBlock.LATCHED) ? 0.0F : 1.0F;
    }

    void setDown(ServerLevel level) {
        BlockState state = getBlockState();
        boolean onFuel = level.getBlockState(worldPosition.below()).getBlock() instanceof FuelRodBlock;
        if (!state.getValue(FuelGrappleBlock.LATCHED)) {
            if (onFuel) {
                FuelGrappleBlock.latch(level, worldPosition, state, true);
            }
        } else if (!onFuel || FuelGrappleBlock.resting(level, worldPosition)) {
            FuelGrappleBlock.latch(level, worldPosition, state, false);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        StaGoggles.header(tooltip, "fuel_grapple");
        boolean latched = getBlockState().getValue(FuelGrappleBlock.LATCHED);
        StaGoggles.note(tooltip, latched ? ChatFormatting.GOLD : ChatFormatting.GRAY,
                latched ? "grapple_latched" : "grapple_free");
        return true;
    }
}
