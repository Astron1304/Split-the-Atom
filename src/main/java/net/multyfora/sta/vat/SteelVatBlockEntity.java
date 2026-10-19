package net.multyfora.sta.vat;

import java.util.List;
import java.util.Objects;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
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
    private static final String KEY_WIDTH = "Width";
    private static final String KEY_HEIGHT = "Height";
    private static final String KEY_TANK = "Tank";

    private final SmartFluidTank tank;
    private BlockPos controller;
    private int width;
    private int height;

    public SteelVatBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.STEEL_VAT_ENTITY.get(), pos, state);
    }

    public SteelVatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        tank = new SmartFluidTank(0, this::onFluidStackChanged);
        setLazyTickRate(20);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.STEEL_VAT_ENTITY.get(),
                (be, context) -> be.getFluidHandler());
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
        BlockPos nextController = shape == null ? null : shape.origin();
        boolean leading = worldPosition.equals(nextController);
        int nextWidth = leading ? shape.width() : 0;
        int nextHeight = leading ? shape.height() : 0;

        int capacity = leading ? shape.interiorBlocks() * FluidTankBlockEntity.getCapacityMultiplier() : 0;
        boolean changed = !Objects.equals(controller, nextController) || width != nextWidth
                || height != nextHeight || tank.getCapacity() != capacity || (!leading && !tank.isEmpty());
        if (!changed) {
            return;
        }

        controller = nextController;
        width = nextWidth;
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

    public IFluidHandler getFluidHandler() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? null : vat.tank;
    }

    public SmartFluidTank getTank() {
        return tank;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        if (!isController()) {
            return super.createRenderBoundingBox();
        }
        return super.createRenderBoundingBox().expandTowards(width - 1, height - 1, width - 1);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null) {
            return false;
        }
        containedFluidTooltip(tooltip, isPlayerSneaking, vat.tank);
        tooltip.add(Component.translatable("goggles.sta.vat_size", vat.width, vat.width, vat.height)
                .withStyle(ChatFormatting.DARK_GRAY));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (controller != null) {
            tag.put(KEY_CONTROLLER, NbtUtils.writeBlockPos(controller));
        }
        if (isController()) {
            tag.putInt(KEY_WIDTH, width);
            tag.putInt(KEY_HEIGHT, height);
        }
        tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        controller = NbtUtils.readBlockPos(tag, KEY_CONTROLLER).orElse(null);
        boolean leading = isController();
        width = leading ? tag.getInt(KEY_WIDTH) : 0;
        height = leading ? tag.getInt(KEY_HEIGHT) : 0;
        tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        tank.setCapacity(leading
                ? (width - 2) * (width - 2) * (height - 1) * FluidTankBlockEntity.getCapacityMultiplier()
                : 0);
        invalidateRenderBoundingBox();
    }
}
