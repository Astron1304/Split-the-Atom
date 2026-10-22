package net.multyfora.sta.vat;

import java.util.List;
import java.util.Objects;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public class SteelVatBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_RADIUS = "Radius";
    private static final String KEY_HEIGHT = "Height";
    private static final String KEY_TANK = "Tank";

    private final SmartFluidTank tank;
    private final IFluidHandler inputPort;
    private final IFluidHandler outputPort;
    private BlockPos controller;
    private int radius;
    private int height;

    public SteelVatBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.STEEL_VAT_ENTITY.get(), pos, state);
    }

    public SteelVatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        tank = new SmartFluidTank(0, this::onFluidStackChanged);
        inputPort = new PortHandler(true);
        outputPort = new PortHandler(false);
        setLazyTickRate(20);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.STEEL_VAT_ENTITY.get(),
                (be, context) -> be.getPortHandler());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (isController() || (controller == null && isFloorCorner())) {
            SteelVatStructure.rebuild(level, worldPosition);
        }
    }

    private boolean isFloorCorner() {
        for (Direction direction : new Direction[] { Direction.WEST, Direction.NORTH, Direction.DOWN }) {
            BlockPos neighbour = worldPosition.relative(direction);
            if (!level.isLoaded(neighbour) || SteelVatStructure.isVat(level, neighbour)) {
                return false;
            }
        }
        return true;
    }

    void assign(SteelVatStructure.Shape shape) {
        BlockPos nextController = shape == null ? null : shape.center();
        boolean leading = worldPosition.equals(nextController);
        int nextRadius = shape == null ? 0 : shape.radius();
        int nextHeight = shape == null ? 0 : shape.height();

        int capacity = leading ? shape.interiorBlocks() * FluidTankBlockEntity.getCapacityMultiplier() : 0;
        boolean changed = !Objects.equals(controller, nextController) || radius != nextRadius
                || height != nextHeight || tank.getCapacity() != capacity || (!leading && !tank.isEmpty());
        if (!changed) {
            return;
        }

        controller = nextController;
        radius = nextRadius;
        height = nextHeight;
        tank.setCapacity(capacity);
        if (!leading) {
            tank.setFluid(FluidStack.EMPTY);
        }
        int overflow = tank.getFluidAmount() - capacity;
        if (overflow > 0) {
            tank.drain(overflow, FluidAction.EXECUTE);
        }
        invalidateRenderBoundingBox();
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
        }
        notifyUpdate();
    }

    private void onFluidStackChanged(FluidStack stack) {
        if (level != null && !level.isClientSide) {
            notifyUpdate();
        }
    }

    public boolean isFormed() {
        return controller != null;
    }

    public boolean isController() {
        return worldPosition.equals(controller);
    }

    public SteelVatBlockEntity getControllerBE() {
        if (controller == null || level == null) {
            return null;
        }
        if (isController()) {
            return this;
        }
        if (!level.isLoaded(controller)) {
            return null;
        }
        SteelVatBlockEntity vat = SteelVatStructure.vatAt(level, controller);
        return vat != null && vat.isController() ? vat : null;
    }

    public SteelVatStructure.Shape getShape() {
        return controller == null ? null : new SteelVatStructure.Shape(controller, radius, height);
    }

    public SteelVatStructure.Port getPort() {
        SteelVatStructure.Shape shape = getShape();
        return shape == null ? SteelVatStructure.Port.NONE : shape.portAt(worldPosition);
    }

    private IFluidHandler getPortHandler() {
        return switch (getPort()) {
            case INPUT -> inputPort;
            case OUTPUT -> outputPort;
            case NONE -> null;
        };
    }

    public SmartFluidTank getTank() {
        return tank;
    }

    public int getRadius() {
        return radius;
    }

    public int getHeight() {
        return height;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        if (!isController()) {
            return super.createRenderBoundingBox();
        }
        int reach = radius + 1;
        return super.createRenderBoundingBox().inflate(reach, 0, reach).expandTowards(0, height - 1, 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null) {
            return false;
        }
        return containedFluidTooltip(tooltip, isPlayerSneaking, vat.tank);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (controller != null) {
            tag.put(KEY_CONTROLLER, NbtUtils.writeBlockPos(controller));
        }
        if (controller != null) {
            tag.putInt(KEY_RADIUS, radius);
            tag.putInt(KEY_HEIGHT, height);
        }
        tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        SteelVatStructure.Shape before = getShape();
        controller = NbtUtils.readBlockPos(tag, KEY_CONTROLLER).orElse(null);
        radius = controller == null ? 0 : tag.getInt(KEY_RADIUS);
        height = controller == null ? 0 : tag.getInt(KEY_HEIGHT);
        tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        SteelVatStructure.Shape shape = getShape();
        tank.setCapacity(isController() ? shape.interiorBlocks() * FluidTankBlockEntity.getCapacityMultiplier() : 0);
        invalidateRenderBoundingBox();

        if (clientPacket && level != null && !Objects.equals(before, shape)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
    }

    private class PortHandler implements IFluidHandler {

        private final boolean input;

        PortHandler(boolean input) {
            this.input = input;
        }

        private IFluidHandler vatTank() {
            SteelVatBlockEntity vat = getControllerBE();
            return vat == null ? null : vat.tank;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler handler = vatTank();
            return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler handler = vatTank();
            return handler == null ? 0 : handler.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler handler = vatTank();
            return input && handler != null && handler.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler handler = vatTank();
            return input && handler != null ? handler.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler handler = vatTank();
            return !input && handler != null ? handler.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler handler = vatTank();
            return !input && handler != null ? handler.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }
}
