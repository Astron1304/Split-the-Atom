package net.multyfora.sta.pipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.NotNull;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes.ComponentPartials;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.model.BakedModelWrapperWithData;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.lang.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelData.Builder;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Client-side model wrapper for {@link ReinforcedFluidPipeBlock}. Mirrors Create's
 * {@code PipeAttachmentModel}, but draws the reinforced pipe's own partial models instead of
 * Create's, so every piece of the pipe uses the sta textures.
 */
public class ReinforcedPipeModel extends BakedModelWrapperWithData {

    private static final ModelProperty<PipeData> PIPE_PROPERTY = new ModelProperty<>();

    public static final PartialModel CASING = partial("casing");
    private static final Map<ComponentPartials, Map<Direction, PartialModel>> PIPE_ATTACHMENTS = new EnumMap<>(
            ComponentPartials.class);
    private static final List<PartialModel> ALL_PARTIALS = new ArrayList<>();

    static {
        ALL_PARTIALS.add(CASING);
        for (ComponentPartials type : ComponentPartials.values()) {
            Map<Direction, PartialModel> byDirection = new EnumMap<>(Direction.class);
            for (Direction direction : Iterate.directions) {
                PartialModel model = partial("fluid_pipe/" + Lang.asId(type.name()) + "/"
                        + Lang.asId(direction.getSerializedName()));
                byDirection.put(direction, model);
                ALL_PARTIALS.add(model);
            }
            PIPE_ATTACHMENTS.put(type, byDirection);
        }
    }

    private static PartialModel partial(String path) {
        PartialModel model = PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/" + path));
        return model;
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (PartialModel model : ALL_PARTIALS) {
            event.register(ModelResourceLocation.standalone(model.modelLocation()));
        }
    }

    private final boolean ao;

    public static ReinforcedPipeModel withAO(BakedModel template) {
        return new ReinforcedPipeModel(template, true);
    }

    public static ReinforcedPipeModel withoutAO(BakedModel template) {
        return new ReinforcedPipeModel(template, false);
    }

    public ReinforcedPipeModel(BakedModel originalModel, boolean ao) {
        super(originalModel);
        this.ao = ao;
    }

    @Override
    protected ModelData.Builder gatherModelData(Builder builder, BlockAndTintGetter world, BlockPos pos, BlockState state,
            ModelData blockEntityData) {
        PipeData data = new PipeData();
        FluidTransportBehaviour transport = BlockEntityBehaviour.get(world, pos, FluidTransportBehaviour.TYPE);
        BracketedBlockEntityBehaviour bracket = BlockEntityBehaviour.get(world, pos,
                BracketedBlockEntityBehaviour.TYPE);

        if (transport != null)
            for (Direction d : Iterate.directions)
                data.putAttachment(d, transport.getRenderedRimAttachment(world, pos, state, d));
        if (bracket != null)
            data.putBracket(bracket.getBracket());

        data.setEncased(FluidPipeBlock.shouldDrawCasing(world, pos, state));
        return builder.with(PIPE_PROPERTY, data);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand, @NotNull ModelData data) {
        List<ChunkRenderTypeSet> set = new ArrayList<>();

        set.add(super.getRenderTypes(state, rand, data));
        set.add(CASING.get().getRenderTypes(state, rand, data));

        if (data.has(PIPE_PROPERTY)) {
            PipeData pipeData = data.get(PIPE_PROPERTY);
            for (Direction d : Iterate.directions) {
                AttachmentTypes type = pipeData.getAttachment(d);
                for (ComponentPartials partial : type.partials) {
                    set.add(PIPE_ATTACHMENTS.get(partial).get(d).get().getRenderTypes(state, rand, data));
                }
            }
        }

        return ChunkRenderTypeSet.union(set);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        if (data.has(PIPE_PROPERTY)) {
            PipeData pipeData = data.get(PIPE_PROPERTY);
            quads = new ArrayList<>(quads);
            addQuads(quads, state, side, rand, data, pipeData, renderType);
        }
        return quads;
    }

    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
        return ao ? TriState.TRUE : TriState.FALSE;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return ao;
    }

    private void addQuads(List<BakedQuad> quads, BlockState state, Direction side, RandomSource rand, ModelData data,
            PipeData pipeData, RenderType renderType) {
        BakedModel bracket = pipeData.getBracket();
        if (bracket != null)
            quads.addAll(bracket.getQuads(state, side, rand, data, renderType));
        for (Direction d : Iterate.directions) {
            AttachmentTypes type = pipeData.getAttachment(d);
            for (ComponentPartials partial : type.partials) {
                quads.addAll(PIPE_ATTACHMENTS.get(partial).get(d).get()
                        .getQuads(state, side, rand, data, renderType));
            }
        }
        if (pipeData.isEncased())
            quads.addAll(CASING.get().getQuads(state, side, rand, data, renderType));
    }

    private static class PipeData {
        private final AttachmentTypes[] attachments;
        private boolean encased;
        private BakedModel bracket;

        public PipeData() {
            attachments = new AttachmentTypes[6];
            Arrays.fill(attachments, AttachmentTypes.NONE);
        }

        public void putBracket(BlockState state) {
            if (state != null) {
                this.bracket = Minecraft.getInstance()
                        .getBlockRenderer()
                        .getBlockModel(state);
            }
        }

        public BakedModel getBracket() {
            return bracket;
        }

        public void putAttachment(Direction face, AttachmentTypes rim) {
            attachments[face.get3DDataValue()] = rim;
        }

        public AttachmentTypes getAttachment(Direction face) {
            return attachments[face.get3DDataValue()];
        }

        public void setEncased(boolean encased) {
            this.encased = encased;
        }

        public boolean isEncased() {
            return encased;
        }
    }
}
