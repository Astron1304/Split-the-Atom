package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaNbt;
import net.multyfora.sta.fluid.StaFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class TurbinePortBlockEntity extends BlockEntity implements TurbineComponent {

    private static final String KEY_CONTROLLER = "Controller";

    @Nullable
    private BlockPos controller;
    private final IFluidHandler handler = new PortHandler();
    private int checkCooldown;

    public TurbinePortBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.TURBINE_PORT_ENTITY.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.TURBINE_PORT_ENTITY.get(),
                (port, side) -> side == null || side == port.role().opening() ? port.handler : null);
    }

    public TurbinePortBlock.Role role() {
        return getBlockState().getBlock() instanceof TurbinePortBlock port ? port.role() : TurbinePortBlock.Role.INLET;
    }

    @Nullable
    private TurbineSteamChestBlockEntity chest() {
        if (controller == null || level == null || !level.isLoaded(controller)) {
            return null;
        }
        return level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest && chest.isAssembled()
                ? chest : null;
    }

    public static <T extends BlockEntity> BlockEntityTicker<T> ticker() {
        return (level, pos, state, be) -> {
            if (!level.isClientSide() && be instanceof TurbinePortBlockEntity port) {
                port.tick();
            }
        };
    }

    private void tick() {
        if (--checkCooldown > 0) {
            return;
        }
        checkCooldown = TurbineTuning.STRUCTURE_CHECK_INTERVAL;
        if (controller == null || level.isLoaded(controller) && chest() == null) {
            controller = null;
            level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void joinTurbine(BlockPos controller) {
        this.controller = controller;
        setChanged();
    }

    @Override
    public void leaveTurbine() {
        controller = null;
        setChanged();
    }

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return controller;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (controller != null) {
            StaNbt.putRelative(tag, KEY_CONTROLLER, worldPosition, controller);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        controller = StaNbt.getRelative(tag, KEY_CONTROLLER, worldPosition);
    }

    private class PortHandler implements IFluidHandler {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            TurbineSteamChestBlockEntity chest = chest();
            if (chest == null) {
                return FluidStack.EMPTY;
            }
            int held = role() == TurbinePortBlock.Role.INLET ? chest.steam().chest() : chest.steam().hood();
            return held <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), held);
        }

        @Override
        public int getTankCapacity(int tank) {
            TurbineSteamChestBlockEntity chest = chest();
            if (chest == null || chest.size() == null) {
                return 0;
            }
            return role() == TurbinePortBlock.Role.INLET ? chest.size().chestCapacity() : chest.size().hoodCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(StaFluids.STEAM.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            TurbineSteamChestBlockEntity chest = chest();
            if (chest == null || role() != TurbinePortBlock.Role.INLET || !resource.is(StaFluids.STEAM.get())) {
                return 0;
            }
            return chest.fillFromInlet(resource.getAmount(), action.execute());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!resource.is(StaFluids.STEAM.get())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            TurbineSteamChestBlockEntity chest = chest();
            if (chest == null || role() != TurbinePortBlock.Role.EXHAUST) {
                return FluidStack.EMPTY;
            }
            int taken = chest.drainFromExhaust(maxDrain, action.execute());
            return taken <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), taken);
        }
    }
}
