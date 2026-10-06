package net.multyfora.sta.turbine;

import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public class SmallTurbineBlockEntity extends GeneratingKineticBlockEntity {

    private static final String KEY_SPEED = "GeneratedSpeed";
    private static final String KEY_STEAM_RATE = "SteamRate";

    private float generatedSpeed;
    private float steamRate;
    private float spinSign = 1.0F;
    private int steamInWindow;
    private int scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
    private int knownStages;

    public SmallTurbineBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.SMALL_TURBINE_ENTITY.get(), pos, state);
    }

    public SmallTurbineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        knownStages = state.getValue(SmallTurbineBlock.STAGES);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.SMALL_TURBINE_ENTITY.get(),
                (be, context) -> new TurbineSteamHandler(be, context));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof SmallTurbineBlock)) {
            return;
        }
        int stages = state.getValue(SmallTurbineBlock.STAGES);
        if (stages != knownStages) {
            knownStages = stages;
            updateGeneratedRotation();
        }
        if (--scanCooldown > 0) {
            return;
        }
        scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
        int received = steamInWindow;
        steamInWindow = 0;
        if (received <= 0 && level instanceof ServerLevel server) {
            received = drawFromSteamDrive(server);
        }
        steamRate = received / (float) HeatTuning.TURBINE_SCAN_INTERVAL;

        float target = speedFor(steamRate);
        if (Math.abs(target - generatedSpeed) < 0.5F) {
            return;
        }
        generatedSpeed = target;
        updateGeneratedRotation();
    }

    private float speedFor(float rate) {
        if (rate <= 0.0F) {
            return 0.0F;
        }
        double rpm = Mth.clamp(rate * HeatTuning.TURBINE_RPM_PER_MBT, HeatTuning.TURBINE_MIN_RPM,
                HeatTuning.TURBINE_MAX_RPM);
        return (float) (rpm * spinSign);
    }

    private int acceptSteam(FluidStack stack, Direction side) {
        if (stack.isEmpty() || !stack.is(StaFluids.STEAM.get())) {
            return 0;
        }
        if (side != null && side.getAxis() != rotationAxis()) {
            return 0;
        }
        steamInWindow += stack.getAmount();
        if (side != null) {
            spinSign = spinSignFor(side);
        }
        return stack.getAmount();
    }

    private Direction.Axis rotationAxis() {
        return getBlockState().getValue(SmallTurbineBlock.AXIS);
    }

    private float spinSignFor(Direction side) {
        if (side.getAxis() != rotationAxis()) {
            return 1.0F;
        }
        return side.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -1.0F : 1.0F;
    }

    private int drawFromSteamDrive(ServerLevel level) {
        SteamDrive drive = findSteamDrive(level);
        if (drive == null) {
            return 0;
        }
        ReinforcedFluidTank contents = drive.vessel().vesselInventory();
        if (contents == null) {
            return 0;
        }
        int wanted = (int) Math.ceil(Math.abs(drive.speed()) / HeatTuning.TURBINE_RPM_PER_MBT
                * HeatTuning.TURBINE_SCAN_INTERVAL);
        if (wanted <= 0) {
            return 0;
        }
        int drawn = contents.drainSteam(wanted, FluidAction.EXECUTE).getAmount();
        if (drawn <= 0) {
            return 0;
        }
        spinSign = drive.sign();
        return drawn;
    }

    @Nullable
    private SteamDrive findSteamDrive(ServerLevel level) {
        for (Direction side : Direction.values()) {
            SteamDrive drive = walkForSteamDrive(level, side);
            if (drive != null) {
                return drive;
            }
        }
        return null;
    }

    @Nullable
    private SteamDrive walkForSteamDrive(ServerLevel level, Direction from) {
        if (from.getAxis() != rotationAxis()) {
            return null;
        }
        BlockPos current = worldPosition.relative(from);
        for (int step = 0; step < HeatTuning.TURBINE_DRIVE_RANGE; step++) {
            if (!level.isLoaded(current)) {
                return null;
            }
            BlockState state = level.getBlockState(current);

            if (isPump(state)) {
                Direction facing = state.getValue(BlockStateProperties.FACING);
                if (facing != from.getOpposite()) {
                    return null;
                }
                if (!(level.getBlockEntity(current) instanceof KineticBlockEntity kinetic)) {
                    return null;
                }
                float speed = Math.abs(kinetic.getSpeed());
                if (speed <= 0.0F) {
                    return null;
                }
                ReinforcedTankBlockEntity vessel = findVesselBehind(level, current, facing);
                if (vessel == null) {
                    return null;
                }
                if (step >= ReinforcedTankBlockEntity.plumeReach(vessel.getPressure())) {
                    return null;
                }
                return new SteamDrive(speed, spinSignFor(from), vessel);
            }

            if (FluidPropagator.getPipe(level, current) == null && !state.isAir()
                    && !(state.getBlock() instanceof SmallTurbineBlock)) {
                return null;
            }
            current = current.relative(from);
        }
        return null;
    }

    private static boolean isPump(BlockState state) {
        return state.getBlock() instanceof PumpBlock || state.getBlock() instanceof IndustrialPumpBlock;
    }

    @Nullable
    private ReinforcedTankBlockEntity findVesselBehind(ServerLevel level, BlockPos pumpPos, Direction facing) {
        BlockPos behind = pumpPos.relative(facing.getOpposite());
        if (level.getBlockEntity(behind) instanceof ReinforcedTankBlockEntity tank) {
            return tank.vessel();
        }
        if (PipePressure.carriesFluid(level, behind)) {
            List<ReinforcedTankBlockEntity> vessels =
                    PipePressure.vesselsInRun(level, behind, HeatTuning.PIPE_SCAN_BUDGET);
            if (!vessels.isEmpty()) {
                return vessels.get(0);
            }
        }
        return null;
    }

    private record SteamDrive(float speed, float sign, ReinforcedTankBlockEntity vessel) {
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    public float calculateAddedStressCapacity() {
        float capacity = Math.abs(generatedSpeed) > 0.0F
                ? (float) (HeatTuning.TURBINE_STRESS_PER_STAGE
                        * getBlockState().getValue(SmallTurbineBlock.STAGES))
                : 0.0F;
        lastCapacityProvided = capacity;
        return capacity;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.translatable("goggles.sta.turbine_stages",
                getBlockState().getValue(SmallTurbineBlock.STAGES)).withStyle(ChatFormatting.DARK_GRAY));
        if (steamRate > 0.0F) {
            tooltip.add(Component.translatable("goggles.sta.turbine_steam",
                    String.format(Locale.ROOT, "%.1f", steamRate)).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        double inflate = getBlockState().is(SplittheAtom.BIG_TURBINE.get()) ? 4.0D : 2.0D;
        return new AABB(worldPosition).inflate(inflate);
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putFloat(KEY_SPEED, generatedSpeed);
        compound.putFloat(KEY_STEAM_RATE, steamRate);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.contains(KEY_SPEED, Tag.TAG_FLOAT) ? compound.getFloat(KEY_SPEED) : 0.0F;
        steamRate = compound.contains(KEY_STEAM_RATE, Tag.TAG_FLOAT) ? compound.getFloat(KEY_STEAM_RATE) : 0.0F;
        steamInWindow = 0;
        scanCooldown = 0;
    }

    private static final class TurbineSteamHandler implements IFluidHandler {

        private final SmallTurbineBlockEntity turbine;
        private final Direction side;

        private TurbineSteamHandler(SmallTurbineBlockEntity turbine, Direction side) {
            this.turbine = turbine;
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(StaFluids.STEAM.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(StaFluids.STEAM.get())) {
                return 0;
            }
            if (action.simulate()) {
                return resource.getAmount();
            }
            return turbine.acceptSteam(resource, side);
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
}
