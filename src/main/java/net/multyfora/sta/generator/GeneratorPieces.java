package net.multyfora.sta.generator;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class GeneratorPieces {

    @FunctionalInterface
    public interface Placement {
        void apply(TransformStack<?> stack);
    }

    public record Piece(PartialModel model, boolean spins, Placement placement) {
    }

    private static final Placement AS_BUILT = stack -> {
    };
    private static final Placement TURNED = stack -> stack.center().rotateYDegrees(180.0F).uncenter();
    private static final Placement ALONG = stack -> stack.center().rotateXDegrees(90.0F).uncenter();

    private static final Piece SHAFT = new Piece(AllPartialModels.SHAFT, true, ALONG);

    private record Set(List<Piece> single, List<Piece> front, List<Piece> middle, List<Piece> back) {
    }

    public static final List<PartialModel> OWN_MODELS = new ArrayList<>();
    private static final Map<GeneratorCore, Set> SETS = new EnumMap<>(GeneratorCore.class);

    static {
        for (GeneratorCore core : GeneratorCore.values()) {
            if (core == GeneratorCore.NONE) {
                continue;
            }
            String name = core.getSerializedName();
            PartialModel body = partial(name + "_body");
            PartialModel end = partial(name + "_end");
            PartialModel single = partial(name + "_single");
            PartialModel rotor = partial(name + "_rotor");
            PartialModel rotorEnd = partial(name + "_rotor_end");
            PartialModel rotorSingle = partial(name + "_rotor_single");
            SETS.put(core, new Set(
                    List.of(new Piece(single, false, AS_BUILT), new Piece(rotorSingle, true, AS_BUILT), SHAFT),
                    List.of(new Piece(end, false, AS_BUILT), new Piece(rotorEnd, true, AS_BUILT), SHAFT),
                    List.of(new Piece(body, false, AS_BUILT), new Piece(rotor, true, AS_BUILT)),
                    List.of(new Piece(end, false, TURNED), new Piece(rotorEnd, true, TURNED), SHAFT)));
        }
    }

    private GeneratorPieces() {
    }

    private static PartialModel partial(String name) {
        PartialModel model = PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/generator/" + name));
        OWN_MODELS.add(model);
        return model;
    }

    public static List<Piece> of(BlockState state) {
        Set set = SETS.get(state.getValue(GeneratorBlock.CORE));
        if (set == null) {
            return List.of();
        }
        return switch (state.getValue(GeneratorBlock.SEGMENT)) {
            case SINGLE -> set.single();
            case FRONT -> set.front();
            case MIDDLE -> set.middle();
            case BACK -> set.back();
        };
    }

    public static Quaternionf facing(Direction.Axis axis) {
        return Axis.YP.rotationDegrees(axis == Direction.Axis.X ? 90.0F : 0.0F);
    }

    public static List<BlockPos> lightSamples(BlockPos pos, BlockState state) {
        int reach = state.getValue(GeneratorBlock.CORE).width() / 2 + 1;
        Direction.Axis axis = state.getValue(GeneratorBlock.HORIZONTAL_AXIS);
        List<BlockPos> samples = new ArrayList<>();
        samples.add(pos);
        for (Direction side : Direction.values()) {
            samples.add(pos.relative(side, side.getAxis() == axis ? 1 : reach));
        }
        return samples;
    }

    public static int light(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        int block = 0;
        int sky = 0;
        for (BlockPos sample : lightSamples(pos, state)) {
            int packed = LevelRenderer.getLightColor(level, sample);
            block = Math.max(block, LightTexture.block(packed));
            sky = Math.max(sky, LightTexture.sky(packed));
        }
        return LightTexture.pack(block, sky);
    }
}
