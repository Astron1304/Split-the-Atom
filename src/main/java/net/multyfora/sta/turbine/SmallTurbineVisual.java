package net.multyfora.sta.turbine;

import java.util.function.Consumer;

import org.joml.FrustumIntersection;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.multyfora.sta.SplittheAtom;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@OnlyIn(Dist.CLIENT)
public class SmallTurbineVisual extends KineticBlockEntityVisual<SmallTurbineBlockEntity>
        implements SimpleTickableVisual {

    public static final PartialModel BLADES = partial("turbine_blades");
    public static final PartialModel BLADE_SLOT = partial("turbine_blade_slot");
    public static final PartialModel TURBINE_SHAFT = partial("turbine_shaft");

    private static final int COPIES_PER_STAGE = 4;
    private static final float COPY_PHASE_DEGREES = 22.5F;
    private static final float STAGE_SPACING_PIXELS = 4.0F;
    private static final float PIXELS_PER_BLOCK = 16.0F;
    private static final float CULL_RADIUS = 3.0F;

    private final RotatingInstance[] bladeSlots;
    private final RotatingInstance createShaft;
    private final RotatingInstance turbineShaft;
    private final RotatingInstance[] blades;

    public SmallTurbineVisual(VisualizationContext context, SmallTurbineBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);
        Direction.Axis axis = rotationAxis();

        createShaft = createInstance(AllPartialModels.SHAFT, Direction.UP, axis, 0.0F, 0.0F);
        turbineShaft = createInstance(TURBINE_SHAFT, Direction.SOUTH, axis, 0.0F, 0.0F);

        int stageCount = blockState.getValue(SmallTurbineBlock.STAGES);
        bladeSlots = new RotatingInstance[stageCount];
        blades = new RotatingInstance[stageCount * COPIES_PER_STAGE];
        for (int stage = 0; stage < stageCount; stage++) {
            float offset = stage * STAGE_SPACING_PIXELS / PIXELS_PER_BLOCK;
            bladeSlots[stage] = createBladeSlot(axis, offset);
            for (int copy = 0; copy < COPIES_PER_STAGE; copy++) {
                blades[stage * COPIES_PER_STAGE + copy] = createBlade(axis, copy, offset);
            }
        }
    }

    private static PartialModel partial(String path) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/" + path));
    }

    private RotatingInstance createInstance(PartialModel model, Direction from, Direction.Axis axis,
            float phaseDegrees, float offset) {
        RotatingInstance instance = instancerProvider()
                .instancer(AllInstanceTypes.ROTATING, Models.partial(model))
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

    private RotatingInstance createBladeSlot(Direction.Axis axis, float offset) {
        RotatingInstance slot = createInstance(BLADE_SLOT, Direction.SOUTH, axis, 0.0F, offset);
        slot.setRotationalSpeed(0.0F);
        slot.setRotationOffset(0.0F);
        slot.setChanged();
        return slot;
    }

    private RotatingInstance createBlade(Direction.Axis axis, int copy, float offset) {
        return createInstance(BLADES, Direction.SOUTH, axis, copy * COPY_PHASE_DEGREES, offset);
    }

    @Override
    public void update(float partialTick) {
        createShaft.setup(blockEntity);
        createShaft.setChanged();

        turbineShaft.setup(blockEntity);
        turbineShaft.setChanged();

        for (RotatingInstance slot : bladeSlots) {
            slot.setup(blockEntity);
            slot.setRotationalSpeed(0.0F);
            slot.setRotationOffset(0.0F);
            slot.setChanged();
        }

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
        for (RotatingInstance slot : bladeSlots) {
            slot.delete();
        }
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
        RotatingInstance[] instances = new RotatingInstance[bladeSlots.length + blades.length + 2];
        instances[0] = createShaft;
        instances[1] = turbineShaft;
        System.arraycopy(bladeSlots, 0, instances, 2, bladeSlots.length);
        System.arraycopy(blades, 0, instances, 2 + bladeSlots.length, blades.length);
        return instances;
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        SimpleBlockEntityVisualizer.builder(SplittheAtom.SMALL_TURBINE_ENTITY.get())
                .factory((context, blockEntity, partialTick) ->
                        blockEntity.getBlockState().is(SplittheAtom.BIG_TURBINE.get())
                                ? new BigTurbineVisual(context, blockEntity, partialTick)
                                : new SmallTurbineVisual(context, blockEntity, partialTick))
                .skipVanillaRender(blockEntity -> true)
                .apply();
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(BLADES.modelLocation()));
        event.register(ModelResourceLocation.standalone(BLADE_SLOT.modelLocation()));
        event.register(ModelResourceLocation.standalone(TURBINE_SHAFT.modelLocation()));
    }
}
