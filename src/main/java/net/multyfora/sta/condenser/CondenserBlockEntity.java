package net.multyfora.sta.condenser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class CondenserBlockEntity extends SmartBlockEntity {

    public static final int MIN_WIDTH = 2;
    public static final int MAX_WIDTH = 4;
    public static final int MIN_HEIGHT = 3;
    public static final int MAX_HEIGHT = 6;
    public static final int MB_PER_BLOCK = 1000;

    private static final int SEARCH_RADIUS_HORIZONTAL = MAX_WIDTH - 1;
    private static final int SEARCH_RADIUS_VERTICAL = MAX_HEIGHT - 1;
    private static final int MAX_BLOCKS = MAX_WIDTH * MAX_HEIGHT * MAX_WIDTH;

    private static final String KEY_LAST_KNOWN_POS = "LastKnownPos";
    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_MIN_CORNER = "MinCorner";
    private static final String KEY_WIDTH = "Width";
    private static final String KEY_HEIGHT = "Height";
    private static final String KEY_LENGTH = "Length";
    private static final String KEY_TANK = "Tank";

    private final FluidTank tank = new FluidTank(MB_PER_BLOCK);
    private final IFluidHandler inputHandler = new CondenserInputHandler();
    private final IFluidHandler outputHandler = new CondenserOutputHandler();

    private BlockPos controller;
    private BlockPos lastKnownPos;
    private BlockPos minCorner;
    private boolean updateConnectivity;
    private int width;
    private int height;
    private int length;

    public CondenserBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.CONDENSER_ENTITY.get(), pos, state);
    }

    public CondenserBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.CONDENSER_ENTITY.get(),
                (be, side) -> {
                    if (side == null) {
                        return null;
                    }
                    CondenserBlockEntity controller = be.getControllerBE();
                    if (controller == null || !controller.isFormed()
                            || !controller.contains(be.getBlockPos())) {
                        return null;
                    }
                    if (controller.isInputPort(be.getBlockPos(), side)) {
                        return controller.inputHandler;
                    }
                    if (controller.isOutputPort(be.getBlockPos(), side)) {
                        return controller.outputHandler;
                    }
                    return null;
                });
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (lastKnownPos == null) {
            lastKnownPos = worldPosition;
        } else if (!lastKnownPos.equals(worldPosition)) {
            onPositionChanged();
            return;
        }
        if (!isController() && level.isLoaded(controller)) {
            CondenserBlockEntity controllerBE = getControllerBE();
            if (controllerBE == null || !controllerBE.contains(worldPosition)) {
                updateConnectivity = true;
            }
        }
        if (updateConnectivity) {
            updateConnectivity();
        }
    }

    public void queueConnectivityUpdate() {
        updateConnectivity = true;
    }

    public void onPartRemoved(boolean movedByPiston) {
        if (level == null || level.isClientSide || movedByPiston) {
            return;
        }
        if (tank.getFluidAmount() > 0) {
            FluidStack fluid = tank.drain(tank.getFluidAmount(), FluidAction.EXECUTE);
            handOverFluid(fluid);
            if (!fluid.isEmpty()) {
                forEachPart(part -> fillPart(part, fluid));
            }
        }
        if (isFormed()) {
            forEachPart(part -> part.updateConnectivity = true);
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(side);
            if (level.isLoaded(neighbour)
                    && level.getBlockEntity(neighbour) instanceof CondenserBlockEntity part) {
                part.updateConnectivity = true;
            }
        }
    }

    private void handOverFluid(FluidStack fluid) {
        if (fluid.isEmpty()) {
            return;
        }
        for (Direction side : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(side);
            if (!level.isLoaded(neighbour)
                    || !(level.getBlockEntity(neighbour) instanceof CondenserBlockEntity part)) {
                continue;
            }
            fillPart(part, fluid);
            if (fluid.isEmpty()) {
                return;
            }
        }
    }

    private void fillPart(CondenserBlockEntity part, FluidStack fluid) {
        if (fluid.isEmpty()) {
            return;
        }
        int accepted = part.tank.fill(fluid, FluidAction.EXECUTE);
        fluid.shrink(accepted);
        if (accepted > 0) {
            part.setChanged();
        }
    }

    private void onPositionChanged() {
        controller = null;
        minCorner = null;
        width = 0;
        height = 0;
        length = 0;
        updateConnectivity = true;
        lastKnownPos = worldPosition;
    }

    private void updateConnectivity() {
        updateConnectivity = false;
        if (level == null || level.isClientSide) {
            return;
        }
        if (controller != null && !level.isLoaded(controller)) {
            return;
        }
        CondenserBlockEntity controllerBE = getControllerBE();
        if (controllerBE != null && controllerBE != this) {
            if (controllerBE.contains(worldPosition)) {
                controllerBE.updateConnectivity = true;
            } else {
                controller = null;
                minCorner = null;
                formMulti();
            }
            return;
        }
        formMulti();
    }

    private void formMulti() {
        Search search = searchParts();
        List<CondenserBlockEntity> parts = search.parts();
        if (!search.valid() || parts.isEmpty()) {
            release(parts);
            return;
        }

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (CondenserBlockEntity part : parts) {
            BlockPos pos = part.worldPosition;
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        Axis axis = getBlockState().getValue(CondenserBlock.FACING).getAxis();
        int widthExtent = axis == Axis.X ? maxZ - minZ + 1 : maxX - minX + 1;
        int lengthExtent = axis == Axis.X ? maxX - minX + 1 : maxZ - minZ + 1;
        int heightExtent = maxY - minY + 1;

        if (widthExtent < MIN_WIDTH || widthExtent > MAX_WIDTH
                || heightExtent < MIN_HEIGHT || heightExtent > MAX_HEIGHT
                || lengthExtent != widthExtent
                || parts.size() != widthExtent * heightExtent * lengthExtent) {
            release(parts);
            return;
        }

        CondenserBlockEntity controller = chooseController(parts, axis);
        BlockPos corner = new BlockPos(minX, minY, minZ);
        for (CondenserBlockEntity part : parts) {
            part.minCorner = corner;
            part.width = widthExtent;
            part.height = heightExtent;
            part.length = lengthExtent;
            part.controller = part == controller ? null : controller.worldPosition;
            part.tank.setCapacity(MB_PER_BLOCK);
            part.updateConnectivity = false;
            part.invalidateCapabilities();
            part.setChanged();
        }
    }

    private void release(List<CondenserBlockEntity> parts) {
        for (CondenserBlockEntity part : parts) {
            part.controller = null;
            part.minCorner = null;
            part.width = 0;
            part.height = 0;
            part.length = 0;
            part.tank.setCapacity(MB_PER_BLOCK);
            part.updateConnectivity = false;
            part.invalidateCapabilities();
            part.setChanged();
        }
    }

    private record Search(List<CondenserBlockEntity> parts, boolean valid) {
    }

    private Search searchParts() {
        Axis axis = getBlockState().getValue(CondenserBlock.FACING).getAxis();
        List<CondenserBlockEntity> parts = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(worldPosition);
        boolean valid = true;

        while (!frontier.isEmpty()) {
            BlockPos pos = frontier.poll();
            if (!visited.add(pos)) {
                continue;
            }
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!(level.getBlockState(pos).getBlock() instanceof CondenserBlock)) {
                continue;
            }
            if (parts.size() >= MAX_BLOCKS
                    || Math.abs(pos.getX() - worldPosition.getX()) > SEARCH_RADIUS_HORIZONTAL
                    || Math.abs(pos.getZ() - worldPosition.getZ()) > SEARCH_RADIUS_HORIZONTAL
                    || Math.abs(pos.getY() - worldPosition.getY()) > SEARCH_RADIUS_VERTICAL) {
                valid = false;
                break;
            }
            if (!(level.getBlockEntity(pos) instanceof CondenserBlockEntity part)
                    || part.getBlockState().getValue(CondenserBlock.FACING).getAxis() != axis) {
                valid = false;
                continue;
            }
            parts.add(part);
            for (Direction side : Direction.values()) {
                frontier.add(pos.relative(side));
            }
        }
        return new Search(parts, valid);
    }

    private static CondenserBlockEntity chooseController(List<CondenserBlockEntity> parts, Axis axis) {
        CondenserBlockEntity best = parts.get(0);
        for (CondenserBlockEntity part : parts) {
            if (isEarlier(part, best, axis)) {
                best = part;
            }
        }
        return best;
    }

    private static boolean isEarlier(CondenserBlockEntity part, CondenserBlockEntity best, Axis axis) {
        int main = coordinate(part.worldPosition, axis);
        int bestMain = coordinate(best.worldPosition, axis);
        if (main != bestMain) {
            return main < bestMain;
        }
        int y = part.worldPosition.getY();
        int bestY = best.worldPosition.getY();
        if (y != bestY) {
            return y < bestY;
        }
        return coordinate(part.worldPosition, axis == Axis.X ? Axis.Z : Axis.X)
                < coordinate(best.worldPosition, axis == Axis.X ? Axis.Z : Axis.X);
    }

    public boolean isFormed() {
        return minCorner != null
                && width >= MIN_WIDTH && width <= MAX_WIDTH
                && height >= MIN_HEIGHT && height <= MAX_HEIGHT
                && length >= MIN_WIDTH && length <= MAX_WIDTH
                && length == width;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getLength() {
        return length;
    }

    public int getStoredWater() {
        return totalWater();
    }

    public int getBufferCapacity() {
        return isFormed() ? width * height * length * MB_PER_BLOCK : MB_PER_BLOCK;
    }

    private boolean owns(CondenserBlockEntity part) {
        return part == this || (part.controller != null && part.controller.equals(worldPosition));
    }

    private int totalWater() {
        if (!isFormed() || level == null) {
            return tank.getFluidAmount();
        }
        int total = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    BlockPos pos = minCorner.offset(x, y, z);
                    if (level.isLoaded(pos)
                            && level.getBlockEntity(pos) instanceof CondenserBlockEntity part
                            && owns(part)) {
                        total += part.tank.getFluidAmount();
                    }
                }
            }
        }
        return total;
    }

    private int room() {
        if (!isFormed() || level == null) {
            return Math.max(0, tank.getCapacity() - tank.getFluidAmount());
        }
        int room = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    BlockPos pos = minCorner.offset(x, y, z);
                    if (level.isLoaded(pos)
                            && level.getBlockEntity(pos) instanceof CondenserBlockEntity part
                            && owns(part)) {
                        room += Math.max(0, part.tank.getCapacity() - part.tank.getFluidAmount());
                    }
                }
            }
        }
        return room;
    }

    private int fillAcross(int amount) {
        if (!isFormed() || level == null) {
            int filled = tank.fill(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE);
            if (filled > 0) {
                setChanged();
            }
            return filled;
        }
        int remaining = amount;
        for (int y = 0; y < height && remaining > 0; y++) {
            for (int x = 0; x < width && remaining > 0; x++) {
                for (int z = 0; z < width && remaining > 0; z++) {
                    BlockPos pos = minCorner.offset(x, y, z);
                    if (level.isLoaded(pos)
                            && level.getBlockEntity(pos) instanceof CondenserBlockEntity part
                            && owns(part)) {
                        int filled = part.tank.fill(new FluidStack(Fluids.WATER, remaining),
                                FluidAction.EXECUTE);
                        if (filled > 0) {
                            part.setChanged();
                        }
                        remaining -= filled;
                    }
                }
            }
        }
        return amount - remaining;
    }

    private int drainAcross(int maxDrain) {
        if (!isFormed() || level == null) {
            int drained = tank.drain(maxDrain, FluidAction.EXECUTE).getAmount();
            if (drained > 0) {
                setChanged();
            }
            return drained;
        }
        int remaining = maxDrain;
        for (int y = 0; y < height && remaining > 0; y++) {
            for (int x = 0; x < width && remaining > 0; x++) {
                for (int z = 0; z < width && remaining > 0; z++) {
                    BlockPos pos = minCorner.offset(x, y, z);
                    if (level.isLoaded(pos)
                            && level.getBlockEntity(pos) instanceof CondenserBlockEntity part
                            && owns(part)) {
                        int drained = part.tank.drain(remaining, FluidAction.EXECUTE).getAmount();
                        if (drained > 0) {
                            part.setChanged();
                        }
                        remaining -= drained;
                    }
                }
            }
        }
        return maxDrain - remaining;
    }

    private boolean isInputPort(BlockPos pos, Direction side) {
        Direction facing = getBlockState().getValue(CondenserBlock.FACING);
        if (side != facing) {
            return false;
        }
        Axis axis = facing.getAxis();
        return coordinate(pos, axis) == endCoordinate(axis, facing.getAxisDirection() == Direction.AxisDirection.POSITIVE);
    }

    private boolean isOutputPort(BlockPos pos, Direction side) {
        Direction facing = getBlockState().getValue(CondenserBlock.FACING);
        if (side != facing.getOpposite()) {
            return false;
        }
        Axis axis = facing.getAxis();
        return coordinate(pos, axis) == endCoordinate(axis, facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE);
    }

    private int endCoordinate(Axis axis, boolean positiveEnd) {
        int min = coordinate(minCorner, axis);
        return positiveEnd ? min + length - 1 : min;
    }

    private static int coordinate(BlockPos pos, Axis axis) {
        return axis == Axis.X ? pos.getX() : pos.getZ();
    }

    public boolean isController() {
        return controller == null;
    }

    public boolean contains(BlockPos pos) {
        if (minCorner == null || width <= 0 || height <= 0) {
            return false;
        }
        return pos.getX() >= minCorner.getX() && pos.getX() < minCorner.getX() + width
                && pos.getY() >= minCorner.getY() && pos.getY() < minCorner.getY() + height
                && pos.getZ() >= minCorner.getZ() && pos.getZ() < minCorner.getZ() + width;
    }

    @Nullable
    public CondenserBlockEntity getControllerBE() {
        if (isController()) {
            return this;
        }
        if (level == null || controller == null || !level.isLoaded(controller)) {
            return null;
        }
        return level.getBlockEntity(controller) instanceof CondenserBlockEntity controllerBE ? controllerBE : null;
    }

    private void forEachPart(Consumer<CondenserBlockEntity> action) {
        if (minCorner == null || length <= 0 || level == null) {
            return;
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    BlockPos pos = minCorner.offset(x, y, z);
                    if (pos.equals(worldPosition) || !level.isLoaded(pos)) {
                        continue;
                    }
                    if (level.getBlockEntity(pos) instanceof CondenserBlockEntity part) {
                        action.accept(part);
                    }
                }
            }
        }
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);

        updateConnectivity = !clientPacket || compound.contains("Uninitialized");
        lastKnownPos = compound.contains(KEY_LAST_KNOWN_POS)
                ? NbtUtils.readBlockPos(compound, KEY_LAST_KNOWN_POS).orElse(null)
                : null;
        controller = compound.contains(KEY_CONTROLLER)
                ? NbtUtils.readBlockPos(compound, KEY_CONTROLLER).orElse(null)
                : null;
        minCorner = compound.contains(KEY_MIN_CORNER)
                ? NbtUtils.readBlockPos(compound, KEY_MIN_CORNER).orElse(null)
                : null;
        width = Mth.clamp(compound.getInt(KEY_WIDTH), 0, MAX_WIDTH);
        height = Mth.clamp(compound.getInt(KEY_HEIGHT), 0, MAX_HEIGHT);
        length = Mth.clamp(compound.getInt(KEY_LENGTH), 0, MAX_WIDTH);
        if (!clientPacket) {
            tank.setCapacity(MB_PER_BLOCK);
            tank.readFromNBT(registries, compound.getCompound(KEY_TANK));
            if (tank.getFluidAmount() > MB_PER_BLOCK) {
                tank.drain(tank.getFluidAmount() - MB_PER_BLOCK, FluidAction.EXECUTE);
            }
        }
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        if (updateConnectivity) {
            compound.putBoolean("Uninitialized", true);
        }
        if (lastKnownPos != null) {
            compound.put(KEY_LAST_KNOWN_POS, NbtUtils.writeBlockPos(lastKnownPos));
        }
        if (!isController() && controller != null) {
            compound.put(KEY_CONTROLLER, NbtUtils.writeBlockPos(controller));
        }
        if (minCorner != null) {
            compound.put(KEY_MIN_CORNER, NbtUtils.writeBlockPos(minCorner));
            compound.putInt(KEY_WIDTH, width);
            compound.putInt(KEY_HEIGHT, height);
            compound.putInt(KEY_LENGTH, length);
        }
        super.write(compound, registries, clientPacket);
        if (!clientPacket) {
            compound.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
        }
    }

    private static boolean isWater(FluidStack stack) {
        return stack.is(Fluids.WATER) || stack.is(Fluids.FLOWING_WATER);
    }

    private boolean accepts(FluidStack stack) {
        return !stack.isEmpty() && (stack.is(StaFluids.STEAM.get()) || isWater(stack));
    }

    private final class CondenserInputHandler implements IFluidHandler {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tankIndex) {
            int amount = totalWater();
            return amount <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, amount);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            return getBufferCapacity();
        }

        @Override
        public boolean isFluidValid(int tankIndex, FluidStack stack) {
            return accepts(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!accepts(resource) || !isFormed()) {
                return 0;
            }
            int accepted = Math.min(resource.getAmount(), room());
            if (accepted <= 0) {
                return 0;
            }
            if (action.execute()) {
                accepted = fillAcross(accepted);
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private final class CondenserOutputHandler implements IFluidHandler {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tankIndex) {
            int amount = totalWater();
            return amount <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, amount);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            return getBufferCapacity();
        }

        @Override
        public boolean isFluidValid(int tankIndex, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isWater(resource)) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!isFormed()) {
                return FluidStack.EMPTY;
            }
            int candidate = Math.min(maxDrain, totalWater());
            if (candidate <= 0) {
                return FluidStack.EMPTY;
            }
            int drained = action.execute() ? drainAcross(candidate) : candidate;
            return drained <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, drained);
        }
    }
}
