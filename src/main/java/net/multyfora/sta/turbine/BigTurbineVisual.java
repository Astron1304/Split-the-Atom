package net.multyfora.sta.turbine;

import java.util.function.Consumer;

import org.joml.FrustumIntersection;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import net.multyfora.sta.SplittheAtom;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ModelEvent;

@OnlyIn(Dist.CLIENT)
public class BigTurbineVisual extends KineticBlockEntityVisual<SmallTurbineBlockEntity>
        implements SimpleTickableVisual {

    public static final PartialModel BLADE = partial("big_turbine_blade");
    public static final PartialModel TURBINE_SHAFT = partial("big_turbine_shaft");

    private static final int BLADES_PER_STAGE = 16;
    private static final float BLADE_PHASE_DEGREES = 360.0F / BLADES_PER_STAGE;
    private static final float BLADE_LIFT_BLOCKS = 1.79F;
    private static final float BLADE_LENGTH_SCALE = 0.8F;
    private static final float STAGE_SPACING_PIXELS = 10.0F;
    private static final float PIXELS_PER_BLOCK = 50.0F;
    private static final float SHAFT_CENTER_OFFSET_BLOCKS = 3.5F / PIXELS_PER_BLOCK;
    private static final float CULL_RADIUS = 4.5F;

    private enum BladeLift {
        KEY
    }

    private final RotatingInstance createShaft;
    private final RotatingInstance turbineShaft;
    private final RotatingInstance[] blades;

    public BigTurbineVisual(VisualizationContext context, SmallTurbineBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);
        Direction.Axis axis = rotationAxis();

        createShaft = createInstance(AllPartialModels.SHAFT, Direction.UP, axis, 0.0F, 0.0F);
        turbineShaft = createInstance(TURBINE_SHAFT, Direction.SOUTH, axis, 0.0F, SHAFT_CENTER_OFFSET_BLOCKS);

        int stageCount = blockState.getValue(SmallTurbineBlock.STAGES);
        blades = new RotatingInstance[stageCount * BLADES_PER_STAGE];
        for (int stage = 0; stage < stageCount; stage++) {
            float offset = stage * STAGE_SPACING_PIXELS / PIXELS_PER_BLOCK;
            for (int copy = 0; copy < BLADES_PER_STAGE; copy++) {
                blades[stage * BLADES_PER_STAGE + copy] = createBlade(axis, copy, offset);
            }
        }
    }

    private static PartialModel partial(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/" + path));
    }

    private static void liftBlade(BladeLift key, PoseStack stack) {
        stack.translate(0.0F, BLADE_LIFT_BLOCKS, 0.0F);
        stack.scale(1.0F, BLADE_LENGTH_SCALE, 1.0F);
    }

    private RotatingInstance createInstance(PartialModel model, Direction from, Direction.Axis axis,
            float phaseDegrees, float offset) {
        return createInstance(Models.partial(model), from, axis, phaseDegrees, offset);
    }

    private RotatingInstance createInstance(Model model, Direction from, Direction.Axis axis,
            float phaseDegrees, float offset) {
        RotatingInstance instance = instancerProvider()
                .instancer(AllInstanceTypes.ROTATING, model)
                .createInstance()
                .rotateToFace(from, axis)
                .setup(blockEntity)
                .setPosition(getVisualPosition());
        if (phaseDegrees != 0.0F) {
            instance.rotation.rotateZ(phaseDegrees * Mth.DEG_TO_RAD);
        }
        if (offset != 0.0F) {
            Direction along = Direction.get(Direction.AxisDirection.POSITIVE, axis);
            instance.nudge(along.getStepX() * offset, along.getStepY() * offset, along.getStepZ() * offset);
        }
        instance.setChanged();
        return instance;
    }

    private RotatingInstance createBlade(Direction.Axis axis, int copy, float offset) {
        return createInstance(Models.partial(BLADE, BladeLift.KEY, BigTurbineVisual::liftBlade),
                Direction.SOUTH, axis, copy * BLADE_PHASE_DEGREES, offset);
    }

    @Override
    public void update(float partialTick) {
        createShaft.setup(blockEntity);
        createShaft.setChanged();

        turbineShaft.setup(blockEntity);
        turbineShaft.setChanged();

        for (RotatingInstance blade : blades) {
            blade.setup(blockEntity);
            blade.setChanged();
        }
    }

    @Override
    public void tick(Context context) {
        applyOverstressEffect(blockEntity, allInstances());
    }

    @Override
    public void updateLight(float partialTick) {
        relight(allInstances());
    }

    @Override
    public boolean isVisible(FrustumIntersection frustum) {
        float x = visualPos.getX() + 0.5F;
        float y = visualPos.getY() + 0.5F;
        float z = visualPos.getZ() + 0.5F;
        return frustum.testSphere(x, y, z, CULL_RADIUS);
    }

    @Override
    protected void _delete() {
        createShaft.delete();
        turbineShaft.delete();
        for (RotatingInstance blade : blades) {
            blade.delete();
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        for (RotatingInstance instance : allInstances()) {
            consumer.accept(instance);
        }
    }

    private RotatingInstance[] allInstances() {
        RotatingInstance[] instances = new RotatingInstance[blades.length + 2];
        instances[0] = createShaft;
        instances[1] = turbineShaft;
        System.arraycopy(blades, 0, instances, 2, blades.length);
        return instances;
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(BLADE.modelLocation()));
        event.register(ModelResourceLocation.standalone(TURBINE_SHAFT.modelLocation()));
    }
}
