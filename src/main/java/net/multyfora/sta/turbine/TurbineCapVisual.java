package net.multyfora.sta.turbine;

import java.util.function.Consumer;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.foundation.render.AllInstanceTypes;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.multyfora.sta.SplittheAtom;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@OnlyIn(Dist.CLIENT)
public class TurbineCapVisual extends KineticBlockEntityVisual<TurbineCasingCapBlockEntity>
        implements SimpleTickableVisual {

    @Nullable
    private final RotatingInstance shaft;

    public TurbineCapVisual(VisualizationContext context, TurbineCasingCapBlockEntity blockEntity,
            float partialTick) {
        super(context, blockEntity, partialTick);
        if (blockState.getValue(TurbineCasingCapBlock.ROLE) == TurbineCasingCapBlock.Role.EXHAUST) {
            shaft = instancerProvider()
                    .instancer(AllInstanceTypes.ROTATING, Models.partial(AllPartialModels.SHAFT))
                    .createInstance()
                    .rotateToFace(Direction.UP, rotationAxis())
                    .setup(blockEntity)
                    .setPosition(getVisualPosition());
            shaft.setChanged();
        } else {
            shaft = null;
        }
    }

    @Override
    public void update(float partialTick) {
        if (shaft != null) {
            shaft.setup(blockEntity).setChanged();
        }
    }

    @Override
    public void tick(Context context) {
        if (shaft != null) {
            applyOverstressEffect(blockEntity, shaft);
        }
    }

    @Override
    public void updateLight(float partialTick) {
        if (shaft != null) {
            relight(shaft);
        }
    }

    @Override
    protected void _delete() {
        if (shaft != null) {
            shaft.delete();
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        if (shaft != null) {
            consumer.accept(shaft);
        }
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        SimpleBlockEntityVisualizer.builder(SplittheAtom.TURBINE_CASING_CAP_ENTITY.get())
                .factory(TurbineCapVisual::new)
                .skipVanillaRender(blockEntity -> true)
                .apply();
    }

    public static class Renderer extends ShaftRenderer<TurbineCasingCapBlockEntity> {

        public Renderer(BlockEntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void renderSafe(TurbineCasingCapBlockEntity be, float partialTicks, PoseStack ms,
                MultiBufferSource buffer, int light, int overlay) {
            if (be.role() == TurbineCasingCapBlock.Role.EXHAUST) {
                super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
            }
        }
    }
}
