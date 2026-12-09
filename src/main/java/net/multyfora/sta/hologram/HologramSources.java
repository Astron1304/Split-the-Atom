package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes.ComponentPartials;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.condenser.CondenserStructure;
import net.multyfora.sta.pipe.ReinforcedPipeModel;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;

final class HologramSources {

    private static final Vec3 ABOVE = new Vec3(0.0D, 0.72D, 0.0D);
    private static final BiFunction<ComponentPartials, Direction, PartialModel> REINFORCED =
            ReinforcedPipeModel::attachment;
    private static final BiFunction<ComponentPartials, Direction, PartialModel> CREATE =
            (type, direction) -> AllPartialModels.PIPE_ATTACHMENTS.get(type).get(direction);
    private static final float SHAFT_SPIN = (float) Math.PI * 0.6F;

    private HologramSources() {
    }

    static void turbine(Level level, TurbineSteamChestBlockEntity chest, List<Hologram> out) {
        TurbineLayout layout = chest.layout();
        if (layout == null) {
            return;
        }
        String id = "turbine@" + chest.getBlockPos().asLong() + ":";
        Direction flow = layout.flow();
        BlockState steamPipe = pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), Direction.Axis.Y);

        BlockPos inlet = layout.inletPort().above();
        out.add(hologram(level, id + "inlet", inlet, HologramLine.STEAM_IN, Direction.UP, steamPipe, ABOVE, 0.0F,
                opensOnto(level, inlet, Direction.DOWN)));

        BlockPos exhaust = layout.exhaustPort().below();
        out.add(hologram(level, id + "exhaust", exhaust, HologramLine.EXHAUST, Direction.DOWN, steamPipe,
                Vec3.ZERO, 0.0F,
                opensOnto(level, exhaust, Direction.UP)));

        BlockPos shaft = layout.shaftOutput();
        BlockState there = level.getBlockState(shaft);
        boolean coupled = there.getBlock() instanceof IRotate rotate
                && rotate.hasShaftTowards(level, shaft, there, flow.getOpposite());
        BlockState shaftGhost = AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, flow.getAxis());
        float sense = -flow.getAxisDirection().getStep();
        out.add(hologram(level, id + "shaft", shaft, HologramLine.SHAFT, flow, shaftGhost, ABOVE,
                sense * SHAFT_SPIN, coupled));
    }

    static void condenser(Level level, CondenserBlockEntity head, Vec3 eye, List<Hologram> out) {
        CondenserStructure.Shape shape = head.getShape();
        if (shape == null || !head.isController()) {
            return;
        }
        Direction.Axis lengthAxis = shape.axis();
        Direction.Axis acrossAxis = lengthAxis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Direction along = Direction.get(Direction.AxisDirection.POSITIVE, lengthAxis);
        Direction across = Direction.get(Direction.AxisDirection.POSITIVE, acrossAxis);
        int length = lengthAxis == Direction.Axis.X ? shape.sizeX() : shape.sizeZ();
        int width = lengthAxis == Direction.Axis.X ? shape.sizeZ() : shape.sizeX();
        int height = shape.sizeY();
        BlockPos min = shape.min();

        int nearEnd = 0;
        int farEnd = 0;
        int shell = 0;
        boolean shellLow = false;
        for (int x = 0; x < shape.sizeX(); x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < shape.sizeZ(); z++) {
                    BlockPos cell = min.offset(x, y, z);
                    for (Direction side : Direction.values()) {
                        BlockPos outer = cell.relative(side);
                        if (shape.contains(outer) || !opensOnto(level, outer, side.getOpposite())) {
                            continue;
                        }
                        if (side.getAxis() == lengthAxis) {
                            if (side == along) {
                                farEnd++;
                            } else {
                                nearEnd++;
                            }
                        } else {
                            shell++;
                            shellLow = side == Direction.DOWN || height > 1 && y == 0;
                        }
                    }
                }
            }
        }
        boolean coolingPaired = nearEnd + farEnd >= 2;
        boolean steamDone = shell >= 2 || shell == 1 && !shellLow;
        boolean condensateDone = shell >= 2 || shell == 1 && shellLow;

        String id = "condenser@" + min.asLong() + ":";
        int middle = (length - 1) / 2;
        int centre = (width - 1) / 2;
        BlockState steamPipe = pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), Direction.Axis.Y);
        BlockState waterPipe = pipe(AllBlocks.FLUID_PIPE.get(), lengthAxis);

        BlockPos steam = cellAt(min, along, across, middle, centre, height);
        out.add(hologram(level, id + "steam", steam, HologramLine.STEAM_IN, Direction.UP, steamPipe, ABOVE, 0.0F,
                steamDone));

        BlockPos coolingIn = cellAt(min, along, across, -1, centre, 0);
        out.add(hologram(level, id + "cooling_in", coolingIn, HologramLine.COOLING_IN, along.getOpposite(),
                waterPipe, ABOVE, 0.0F, coolingPaired || nearEnd > 0));

        BlockPos coolingOut = cellAt(min, along, across, length, centre, height - 1);
        out.add(hologram(level, id + "cooling_out", coolingOut, HologramLine.COOLING_OUT, along, waterPipe, ABOVE,
                0.0F, coolingPaired || farEnd > 0));

        double middleAcross = (acrossAxis == Direction.Axis.X ? min.getX() : min.getZ()) + width / 2.0D;
        boolean positiveSide = (acrossAxis == Direction.Axis.X ? eye.x : eye.z) >= middleAcross;
        Direction facing = positiveSide ? across : across.getOpposite();
        int clear = length >= 3 ? middle + 1 : middle;
        BlockPos condensate = cellAt(min, along, across, clear, positiveSide ? width : -1, 0);
        out.add(hologram(level, id + "condensate_" + facing.getName(), condensate, HologramLine.CONDENSATE, facing,
                pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), acrossAxis), ABOVE, 0.0F, condensateDone));
    }

    private static BlockPos cellAt(BlockPos min, Direction along, Direction across, int a, int c, int up) {
        return min.relative(along, a).relative(across, c).above(up);
    }

    private static Hologram hologram(Level level, String id, BlockPos pos, HologramLine line, Direction outward,
            BlockState ghost, Vec3 label, float spin, boolean done) {
        BlockState there = level.getBlockState(pos);
        boolean blocked = !there.isAir() && !there.canBeReplaced();
        BiFunction<ComponentPartials, Direction, PartialModel> partials = !line.carriesFluid() ? null
                : ghost.is(SplittheAtom.REINFORCED_FLUID_PIPE.get()) ? REINFORCED : CREATE;
        List<Hologram.Part> parts = new ArrayList<>();
        if (partials != null) {
            for (ComponentPartials type : AttachmentTypes.DRAIN.partials) {
                parts.add(Hologram.Part.plain(partials.apply(type, outward.getOpposite())));
            }
            for (ComponentPartials type : AttachmentTypes.RIM.partials) {
                parts.add(Hologram.Part.plain(partials.apply(type, outward)));
            }
        }
        Direction flow = line.intoMachine() ? outward.getOpposite() : outward;
        AABB box = new AABB(pos);
        return new Hologram(id, pos, box,
                HologramFrame.box(blocked ? box.inflate(1.0D / 32.0D) : box.deflate(1.0D / 64.0D), blocked),
                line.color(), line.title(), ghost.getBlock().getName(),
                blocked ? null : ghost, List.copyOf(parts), flow, line.carriesFluid() && !blocked, label, spin,
                blocked, done);
    }

    static boolean opensOnto(Level level, BlockPos at, Direction toward) {
        if (!level.isLoaded(at)) {
            return false;
        }
        FluidTransportBehaviour pipe = FluidPropagator.getPipe(level, at);
        if (pipe != null) {
            return pipe.canHaveFlowToward(level.getBlockState(at), toward);
        }
        return level.getCapability(Capabilities.FluidHandler.BLOCK, at, toward) != null;
    }

    private static BlockState pipe(Block block, Direction.Axis axis) {
        BlockState state = block.defaultBlockState();
        for (Direction direction : Direction.values()) {
            BooleanProperty open = PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
            if (state.hasProperty(open)) {
                state = state.setValue(open, direction.getAxis() == axis);
            }
        }
        return state;
    }
}
