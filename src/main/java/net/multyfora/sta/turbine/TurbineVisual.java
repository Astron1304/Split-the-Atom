package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.joml.Quaternionf;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.FlatLit;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import net.minecraft.core.Direction;

public class TurbineVisual<T extends KineticBlockEntity> extends KineticBlockEntityVisual<T> implements SimpleTickableVisual {

    private final List<RotatingInstance> spinning = new ArrayList<>();
    private final List<TransformedInstance> fixed = new ArrayList<>();
    private final RotatingInstance[] spinningArray;

    public TurbineVisual(VisualizationContext context, T blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);
        Direction flow = blockState.getValue(TurbinePartBlock.FACING);
        Quaternionf facing = TurbinePieces.facing(flow);
        for (TurbinePieces.Piece piece : TurbinePieces.of(level, pos, blockState)) {
            Model model = Models.partial(piece.model(), piece, TurbineVisual::place);
            if (piece.spins()) {
                RotatingInstance instance = instancerProvider().instancer(AllInstanceTypes.ROTATING, model)
                        .createInstance();
                instance.rotation.set(facing);
                instance.setup(blockEntity).setPosition(getVisualPosition()).setChanged();
                spinning.add(instance);
            } else {
                TransformedInstance instance = instancerProvider().instancer(InstanceTypes.TRANSFORMED, model)
                        .createInstance();
                instance.translate(getVisualPosition()).center().rotate(facing).uncenter().setChanged();
                fixed.add(instance);
            }
        }
        spinningArray = spinning.toArray(RotatingInstance[]::new);
    }

    private static void place(TurbinePieces.Piece piece, com.mojang.blaze3d.vertex.PoseStack poseStack) {
        piece.placement().apply(TransformStack.of(poseStack));
    }

    @Override
    public void update(float partialTick) {
        for (RotatingInstance instance : spinning) {
            instance.setup(blockEntity).setChanged();
        }
    }

    @Override
    public void tick(Context context) {
        applyOverstressEffect(blockEntity, spinningArray);
    }

    @Override
    public void updateLight(float partialTick) {
        List<FlatLit> all = new ArrayList<>(spinning);
        all.addAll(fixed);
        relight(all);
    }

    @Override
    protected void _delete() {
        spinning.forEach(Instance::delete);
        fixed.forEach(Instance::delete);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        spinning.forEach(consumer);
        fixed.forEach(consumer);
    }
}
