package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class TurbinePieces {

    public static final PartialModel HP_ROTOR = partial("block/turbine/hp_rotor");
    public static final PartialModel HP_STATOR = partial("block/turbine/hp_stator");
    public static final PartialModel LP_ROTOR = partial("block/turbine/lp_rotor");
    public static final PartialModel LP_STATOR = partial("block/turbine/lp_stator");
    public static final PartialModel HP_SHELL = partial("block/turbine/hp_shell");
    public static final PartialModel HP_SHELL_PLAIN = partial("block/turbine/hp_shell_plain");
    public static final PartialModel LP_SHELL = partial("block/turbine/lp_shell");
    public static final PartialModel LP_SHELL_PLAIN = partial("block/turbine/lp_shell_plain");
    public static final PartialModel HP_CHEST_END = partial("block/turbine/hp_chest_end");
    public static final PartialModel LP_CHEST_END = partial("block/turbine/lp_chest_end");
    public static final PartialModel HP_HOOD_END = partial("block/turbine/hp_hood_end");
    public static final PartialModel LP_HOOD_END = partial("block/turbine/lp_hood_end");
    public static final PartialModel STEP_RING = partial("block/turbine/step_ring");

    public static final List<PartialModel> OWN_MODELS = List.of(HP_ROTOR, HP_STATOR, LP_ROTOR, LP_STATOR, HP_SHELL,
            HP_SHELL_PLAIN, LP_SHELL, LP_SHELL_PLAIN, HP_CHEST_END, LP_CHEST_END, HP_HOOD_END, LP_HOOD_END, STEP_RING);

    @FunctionalInterface
    public interface Placement {
        void apply(TransformStack<?> stack);

        Placement NONE = stack -> {
        };
    }

    public record Piece(PartialModel model, boolean spins, Placement placement) {
    }

    private static Piece fixed(PartialModel model) {
        return new Piece(model, false, Placement.NONE);
    }

    private static final Piece HP_ROTOR_PIECE = new Piece(HP_ROTOR, true, Placement.NONE);
    private static final Piece LP_ROTOR_PIECE = new Piece(LP_ROTOR, true, Placement.NONE);
    private static final Piece HP_STATOR_PIECE = fixed(HP_STATOR);
    private static final Piece LP_STATOR_PIECE = fixed(LP_STATOR);
    private static final Piece HP_SHELL_PIECE = fixed(HP_SHELL);
    private static final Piece HP_SHELL_PLAIN_PIECE = fixed(HP_SHELL_PLAIN);
    private static final Piece LP_SHELL_PIECE = fixed(LP_SHELL);
    private static final Piece LP_SHELL_PLAIN_PIECE = fixed(LP_SHELL_PLAIN);
    private static final Piece STEP_RING_PIECE = fixed(STEP_RING);
    private static final Piece SHAFT_PIECE = new Piece(AllPartialModels.SHAFT, true,
            stack -> stack.center().rotateXDegrees(90.0F).uncenter());

    private TurbinePieces() {
    }

    private static PartialModel partial(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", path));
    }

    public static List<Piece> of(BlockGetter level, BlockPos pos, BlockState state) {
        TurbinePart part = ((TurbinePartBlock) state.getBlock()).part();
        boolean assembled = state.getValue(TurbinePartBlock.ASSEMBLED);
        Direction flow = state.getValue(TurbinePartBlock.FACING);
        boolean wide = radiusAt(level, pos, flow) > TurbinePart.HP_ROTOR.bladeRadius();
        boolean steppedOut = assembled && part.blading()
                && radiusAt(level, pos.relative(flow.getOpposite()), flow) < part.bladeRadius();
        List<Piece> pieces = new ArrayList<>();
        switch (part) {
            case STEAM_CHEST -> {
                pieces.add(wide ? LP_SHELL_PLAIN_PIECE : HP_SHELL_PLAIN_PIECE);
                pieces.add(fixed(wide ? LP_CHEST_END : HP_CHEST_END));
            }
            case HP_VANES, LP_VANES -> {
                pieces.add(SHAFT_PIECE);
                pieces.add(wide ? LP_STATOR_PIECE : HP_STATOR_PIECE);
            }
            case HP_ROTOR, LP_ROTOR -> {
                pieces.add(SHAFT_PIECE);
                pieces.add(wide ? LP_ROTOR_PIECE : HP_ROTOR_PIECE);
            }
            case EXHAUST_HOOD -> {
                pieces.add(SHAFT_PIECE);
                pieces.add(wide ? LP_SHELL_PLAIN_PIECE : HP_SHELL_PLAIN_PIECE);
                pieces.add(fixed(wide ? LP_HOOD_END : HP_HOOD_END));
            }
        }
        if (assembled && part.blading()) {
            pieces.add(wide ? LP_SHELL_PIECE : HP_SHELL_PIECE);
            if (steppedOut) {
                pieces.add(STEP_RING_PIECE);
            }
        }
        return pieces;
    }

    private static int radiusAt(BlockGetter level, BlockPos pos, Direction flow) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TurbinePartBlock block)) {
            return TurbinePart.HP_ROTOR.bladeRadius();
        }
        TurbinePart part = block.part();
        if (part.blading()) {
            return part.bladeRadius();
        }
        BlockState beside = level.getBlockState(part == TurbinePart.STEAM_CHEST ? pos.relative(flow)
                : pos.relative(flow.getOpposite()));
        return beside.getBlock() instanceof TurbinePartBlock next && next.part().blading()
                ? next.part().bladeRadius() : TurbinePart.HP_ROTOR.bladeRadius();
    }

    public static Quaternionf facing(Direction flow) {
        float degrees = switch (flow) {
            case WEST -> 90.0F;
            case SOUTH -> 180.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
        return Axis.YP.rotationDegrees(degrees);
    }
}
