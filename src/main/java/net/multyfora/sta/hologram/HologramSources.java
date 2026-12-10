package net.multyfora.sta.hologram;

import java.util.function.BiFunction;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes.ComponentPartials;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.ruminate.Hint;
import net.multyfora.ruminate.Hints;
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
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;

final class HologramSources {

    private static final BiFunction<ComponentPartials, Direction, PartialModel> REINFORCED =
            ReinforcedPipeModel::attachment;
    private static final BiFunction<ComponentPartials, Direction, PartialModel> CREATE =
            (type, direction) -> AllPartialModels.PIPE_ATTACHMENTS.get(type).get(direction);
    private static final float SHAFT_SPIN = (float) Math.PI * 0.6F;

    private HologramSources() {
    }

    static void turbine(TurbineSteamChestBlockEntity chest, Hints hints) {
        TurbineLayout layout = chest.layout();
        if (!chest.isAssembled() || layout == null) {
            return;
        }
        Level level = hints.level();
        Direction flow = layout.flow();
        BlockState steamPipe = pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), Direction.Axis.Y);

        BlockPos inlet = layout.inletPort().above();
        hints.add(hint("inlet", inlet, HologramLine.STEAM_IN, Direction.UP, steamPipe)
                .done(opensOnto(level, inlet, Direction.DOWN)));

        BlockPos exhaust = layout.exhaustPort().below();
        hints.add(hint("exhaust", exhaust, HologramLine.EXHAUST, Direction.DOWN, steamPipe)
                .labelBeside()
                .done(opensOnto(level, exhaust, Direction.UP)));

        BlockPos shaft = layout.shaftOutput();
        BlockState there = level.getBlockState(shaft);
        boolean coupled = there.getBlock() instanceof IRotate rotate
                && rotate.hasShaftTowards(level, shaft, there, flow.getOpposite());
        BlockState shaftGhost = AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, flow.getAxis());
        float sense = -flow.getAxisDirection().getStep();
        hints.add(hint("shaft", shaft, HologramLine.SHAFT, flow, shaftGhost)
                .spin(flow.getAxis(), sense * SHAFT_SPIN)
                .done(coupled));
    }

    static void condenser(CondenserBlockEntity head, Hints hints) {
        CondenserStructure.Shape shape = head.getShape();
        if (shape == null || !head.isController() || !head.isFormed()) {
            return;
        }
        Level level = hints.level();
        Vec3 eye = hints.eye();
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

        int middle = (length - 1) / 2;
        int centre = (width - 1) / 2;
        BlockState steamPipe = pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), Direction.Axis.Y);
        BlockState waterPipe = pipe(AllBlocks.FLUID_PIPE.get(), lengthAxis);

        BlockPos steam = cellAt(min, along, across, middle, centre, height);
        hints.add(hint("steam", steam, HologramLine.STEAM_IN, Direction.UP, steamPipe).done(steamDone));

        BlockPos coolingIn = cellAt(min, along, across, -1, centre, 0);
        hints.add(hint("cooling_in", coolingIn, HologramLine.COOLING_IN, along.getOpposite(), waterPipe)
                .done(coolingPaired || nearEnd > 0));

        BlockPos coolingOut = cellAt(min, along, across, length, centre, height - 1);
        hints.add(hint("cooling_out", coolingOut, HologramLine.COOLING_OUT, along, waterPipe)
                .done(coolingPaired || farEnd > 0));

        double middleAcross = (acrossAxis == Direction.Axis.X ? min.getX() : min.getZ()) + width / 2.0D;
        boolean positiveSide = (acrossAxis == Direction.Axis.X ? eye.x : eye.z) >= middleAcross;
        Direction facing = positiveSide ? across : across.getOpposite();
        int clear = length >= 3 ? middle + 1 : middle;
        BlockPos condensate = cellAt(min, along, across, clear, positiveSide ? width : -1, 0);
        hints.add(hint("condensate_" + facing.getName(), condensate, HologramLine.CONDENSATE, facing,
                pipe(SplittheAtom.REINFORCED_FLUID_PIPE.get(), acrossAxis)).done(condensateDone));
    }

    private static BlockPos cellAt(BlockPos min, Direction along, Direction across, int a, int c, int up) {
        return min.relative(along, a).relative(across, c).above(up);
    }

    private static Hint.Builder hint(String id, BlockPos pos, HologramLine line, Direction outward,
            BlockState ghost) {
        Hint.Builder hint = Hint.place(pos, ghost)
                .id(id)
                .color(line.color())
                .label(line.title(), ghost.getBlock().getName());
        if (!line.carriesFluid()) {
            return hint;
        }
        BiFunction<ComponentPartials, Direction, PartialModel> partials =
                ghost.is(SplittheAtom.REINFORCED_FLUID_PIPE.get()) ? REINFORCED : CREATE;
        for (ComponentPartials type : AttachmentTypes.DRAIN.partials) {
            hint.part(partials.apply(type, outward.getOpposite())::get);
        }
        for (ComponentPartials type : AttachmentTypes.RIM.partials) {
            hint.part(partials.apply(type, outward)::get);
        }
        return hint.arrows(line.intoMachine() ? outward.getOpposite() : outward);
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
