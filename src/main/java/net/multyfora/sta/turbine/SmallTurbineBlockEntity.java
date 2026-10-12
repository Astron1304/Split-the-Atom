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
import net.multyfora.sta.heat.SteamCycle;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.particle.StaParticles;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    private static final String KEY_INLET_PRESSURE = "InletPressure";
    private static final String KEY_INLET_TEMPERATURE = "InletTemperature";
    private static final String KEY_CONDENSER_PRESSURE = "CondenserPressure";
    private static final String KEY_CONDENSER_TEMPERATURE = "CondenserTemperature";
    private static final String KEY_CONDENSER_FOUND = "CondenserFound";
    private static final String KEY_EXHAUST_QUALITY = "ExhaustQuality";
    private static final String KEY_EXHAUST = "ExhaustSteam";
    private static final String KEY_EXHAUST_PRESSURE = "ExhaustPressure";
    private static final String KEY_POWER = "ShaftPower";
    private static final String KEY_EFFICIENCY = "CycleEfficiency";
    private static final String KEY_GOVERNOR = "Governor";
    private static final String KEY_BYPASS_RATE = "BypassRate";
    private static final String KEY_TRIPPED = "Tripped";
    private static final String KEY_TRIP_CAUSE = "TripCause";
    private static final String KEY_TRIP_TICKS = "TripTicks";

    private static final int INLET_TANK = 0;
    private static final int EXHAUST_TANK = 1;
    private static final int TRIP_NONE = 0;
    private static final int TRIP_INLET = 1;
    private static final int TRIP_EXHAUST = 2;

    private float generatedSpeed;
    private float steamRate;
    private float bypassRate;
    private float spinSign = 1.0F;
    private int steamInWindow;
    private int scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
    private int knownStages;

    private double inletPressure = HeatTuning.AMBIENT_PRESSURE;
    private double inletTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private double condenserPressure = HeatTuning.AMBIENT_PRESSURE;
    private double condenserTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private boolean condenserFound;
    private int exhaustSteam;
    private double exhaustPressure = HeatTuning.AMBIENT_PRESSURE;
    private double exhaustOutPressure = HeatTuning.AMBIENT_PRESSURE;
    private double exhaustOutTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private double exhaustQuality = 1.0D;
    private int fedAmount;
    private double fedPressure = HeatTuning.AMBIENT_PRESSURE;
    private double fedTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private Direction fedFrom;
    private double powerKw;
    private double efficiency;
    private double governor = 1.0D;
    private boolean tripped;
    private int tripCause;
    private int tripTicks;
    private int ventCooldown;
    private double lastSyncedPower = -1.0D;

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
        tickTrip();
        tickExhaust();
        if (--scanCooldown > 0) {
            return;
        }
        scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
        scan((ServerLevel) level);
    }

    private void tickTrip() {
        if (!tripped) {
            return;
        }
        if (tripTicks > 0) {
            tripTicks--;
        }
        if (tripTicks <= 0 && canReset()) {
            tripped = false;
            tripCause = TRIP_NONE;
            sendData();
        }
    }

    private boolean canReset() {
        return inletPressure <= HeatTuning.TURBINE_MAX_INLET_PRESSURE
                && exhaustPressure <= HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT
                        * HeatTuning.TANK_CONDENSER_RESET_FRACTION;
    }

    private void tickExhaust() {
        if (level == null || level.isClientSide) {
            return;
        }
        ServerLevel server = (ServerLevel) level;
        exhaustPressure = HeatTuning.AMBIENT_PRESSURE + (double) exhaustSteam
                / HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT * HeatTuning.TURBINE_EXHAUST_PRESSURE_SPAN;
        if (exhaustSteam <= 0) {
            return;
        }

        int offered = Math.min(exhaustSteam, HeatTuning.TURBINE_EXHAUST_RATE_MBT_PER_TICK);
        int remaining = offered;
        boolean plumbed = false;
        for (Direction side : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            if (side.getAxis() == rotationAxis()) {
                continue;
            }
            BlockPos neighbour = worldPosition.relative(side);
            if (!server.isLoaded(neighbour)) {
                continue;
            }
            if (server.getBlockEntity(neighbour) instanceof SmallTurbineBlockEntity other && other != this) {
                int accepted = other.receiveExhaust(remaining, exhaustOutPressure, exhaustOutTemperature,
                        side.getOpposite());
                if (accepted > 0) {
                    plumbed = true;
                    remaining -= accepted;
                }
                continue;
            }
            IFluidHandler handler = server.getCapability(Capabilities.FluidHandler.BLOCK, neighbour,
                    side.getOpposite());
            if (handler == null) {
                continue;
            }
            plumbed = true;
            int accepted = handler.fill(new FluidStack(StaFluids.STEAM.get(), remaining), FluidAction.EXECUTE);
            remaining -= Math.max(0, accepted);
        }

        if (plumbed) {
            exhaustSteam -= Math.max(0, offered - remaining);
            return;
        }

        if (++ventCooldown >= HeatTuning.TURBINE_EXHAUST_PARTICLE_INTERVAL) {
            ventCooldown = 0;
            puffExhaust(server);
        }
        exhaustSteam = 0;
    }

    private void puffExhaust(ServerLevel server) {
        for (Direction side : Direction.values()) {
            if (side.getAxis() == rotationAxis()) {
                continue;
            }
            BlockPos pos = worldPosition.relative(side);
            double x = pos.getX() + 0.5D + side.getStepX() * 0.35D;
            double y = pos.getY() + 0.5D + side.getStepY() * 0.35D;
            double z = pos.getZ() + 0.5D + side.getStepZ() * 0.35D;
            server.sendParticles(StaParticles.STEAM.get(), x, y, z, 1, 0.06D, 0.06D, 0.06D, 0.01D);
        }
    }

    private void scan(ServerLevel server) {
        int received = steamInWindow;
        steamInWindow = 0;
        boolean fed = fedAmount > 0;
        if (fed) {
            received += fedAmount;
            inletPressure = Math.max(HeatTuning.TANK_MIN_PRESSURE, fedPressure);
            inletTemperature = Math.max(fedTemperature, WaterPhysics.boilingPointKelvin(inletPressure));
            fedAmount = 0;
        }

        SteamDrive drive = null;
        if (!tripped && !fed && received <= 0) {
            drive = findSteamDrive(server);
            if (drive != null) {
                received = drawFromSteamDrive(drive);
            }
        }

        if (!fed) {
            refreshSource(server, drive, received > 0);
        }
        refreshCondenser(server);

        int usable = received;
        if (received > 0) {
            int admission = (int) Math.floor(ratedFlowMbtPerTick() * effectiveGovernor()
                    * HeatTuning.TURBINE_SCAN_INTERVAL);
            usable = Math.min(received, Math.max(0, admission));
            exhaustSteam = Math.min(HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT, exhaustSteam + received);
        }
        steamRate = usable / (float) HeatTuning.TURBINE_SCAN_INTERVAL;
        bypassRate = received > 0 ? (received - usable) / (float) HeatTuning.TURBINE_SCAN_INTERVAL : 0.0F;

        if (usable > 0 && !tripped) {
            SteamCycle.Expansion expansion = expansionFor(feedsTurbine());
            exhaustOutPressure = expansion.exitKPa();
            exhaustOutTemperature = expansion.exitKelvin();
            exhaustQuality = expansion.exitQuality();
            double qualityFactor = qualityFactor(expansion.exitQuality());
            double backpressureFactor = backpressureFactor();
            double actualWork = expansion.workKjPerKg() * HeatTuning.TURBINE_ISENTROPIC_EFFICIENCY;
            powerKw = SteamCycle.shaftPowerKw(SteamCycle.massFlowKgPerSecond(steamRate), actualWork,
                    HeatTuning.TURBINE_MECHANICAL_EFFICIENCY * HeatTuning.TURBINE_GENERATOR_EFFICIENCY)
                    * qualityFactor * backpressureFactor;
            double feedwaterEnthalpy = SteamCycle.saturatedLiquidEnthalpy(condenserTemperature);
            efficiency = Math.min(HeatTuning.TURBINE_EFFICIENCY_MAX,
                    SteamCycle.cycleEfficiency(expansion, feedwaterEnthalpy)
                            * HeatTuning.TURBINE_ISENTROPIC_EFFICIENCY
                            * HeatTuning.TURBINE_MECHANICAL_EFFICIENCY
                            * HeatTuning.TURBINE_GENERATOR_EFFICIENCY * qualityFactor * backpressureFactor);
        } else {
            powerKw = 0.0D;
            efficiency = 0.0D;
            exhaustQuality = 1.0D;
        }

        if (checkTrips()) {
            return;
        }

        float target = speedFor(steamRate);
        boolean speedChanged = Math.abs(target - generatedSpeed) >= 0.5F;
        if (speedChanged) {
            generatedSpeed = target;
            updateGeneratedRotation();
        } else if (hasNetwork() && Math.abs(generatedSpeed) > 0.0F) {
            float capacity = calculateAddedStressCapacity();
            if (Math.abs(capacity - lastCapacityProvided) > 0.5F) {
                notifyStressCapacityChange(capacity);
            }
        }
        if (speedChanged || Math.abs(powerKw - lastSyncedPower) > 1.0D) {
            lastSyncedPower = powerKw;
            sendData();
        }
    }

    private double ratedFlowMbtPerTick() {
        return ratedRpm() / HeatTuning.TURBINE_RPM_PER_MBT * flowBoost(inletPressure);
    }

    private static double flowBoost(double pressure) {
        return Math.max(1.0D,
                Math.sqrt(Math.max(pressure, HeatTuning.AMBIENT_PRESSURE) / HeatTuning.AMBIENT_PRESSURE));
    }

    private double ratedRpm() {
        return isBigTurbine() ? HeatTuning.TURBINE_RATED_RPM_BIG : HeatTuning.TURBINE_RATED_RPM_SMALL;
    }

    private static double qualityFactor(double quality) {
        if (quality >= HeatTuning.TURBINE_QUALITY_FULL) {
            return 1.0D;
        }
        return Mth.clamp((quality - HeatTuning.TURBINE_MIN_QUALITY)
                / (HeatTuning.TURBINE_QUALITY_FULL - HeatTuning.TURBINE_MIN_QUALITY), 0.5D, 1.0D);
    }

    private double backpressureFactor() {
        double span = HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT - HeatTuning.AMBIENT_PRESSURE;
        return Mth.clamp((HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT - exhaustPressure) / span, 0.15D, 1.0D);
    }

    private boolean checkTrips() {
        if (tripped) {
            return true;
        }
        if (inletPressure > HeatTuning.TURBINE_MAX_INLET_PRESSURE) {
            trip(TRIP_INLET);
            return true;
        }
        if (exhaustPressure > HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT) {
            trip(TRIP_EXHAUST);
            return true;
        }
        return false;
    }

    private void trip(int cause) {
        if (tripped) {
            return;
        }
        tripped = true;
        tripCause = cause;
        tripTicks = HeatTuning.TURBINE_TRIP_TICKS;
        generatedSpeed = 0.0F;
        powerKw = 0.0D;
        efficiency = 0.0D;
        updateGeneratedRotation();
        sendData();
        alarm();
    }

    private void alarm() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.5F);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D, 12, 0.3D, 0.3D, 0.3D, 0.02D);
        Component message = Component.translatable(tripCause == TRIP_INLET
                ? "goggles.sta.turbine_tripped_inlet"
                : "goggles.sta.turbine_tripped_exhaust").withStyle(ChatFormatting.RED);
        for (ServerPlayer player : server.getPlayers(p -> p.blockPosition().distSqr(worldPosition) < 32.0D * 32.0D)) {
            player.displayClientMessage(message, true);
        }
    }

    private SteamCycle.Expansion expansionFor(boolean feedingTurbine) {
        double ratio = Math.pow(HeatTuning.TURBINE_STAGE_PRESSURE_RATIO, effectiveStages());
        double natural = inletPressure / ratio;
        double sink = condenserFound ? condenserPressure : exhaustPressure;
        double outletPressure;
        if (isBigTurbine()) {
            outletPressure = feedingTurbine ? natural : Math.max(sink, natural);
        } else {
            outletPressure = Math.max(natural, HeatTuning.TURBINE_SMALL_EXIT_FLOOR);
            if (!feedingTurbine) {
                outletPressure = Math.max(outletPressure, sink);
            }
        }
        return SteamCycle.expand(inletTemperature, inletPressure, outletPressure);
    }

    private boolean feedsTurbine() {
        if (level == null) {
            return false;
        }
        for (Direction side : Direction.values()) {
            if (side.getAxis() == rotationAxis() || side == fedFrom) {
                continue;
            }
            if (level.getBlockEntity(worldPosition.relative(side)) instanceof SmallTurbineBlockEntity) {
                return true;
            }
        }
        return false;
    }

    public int receiveExhaust(int amount, double pressure, double temperature, Direction fromSide) {
        if (tripped || amount <= 0) {
            return 0;
        }
        int headroom = HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT - exhaustSteam - steamInWindow - fedAmount;
        int accepted = Math.min(amount, Math.max(0, headroom));
        if (accepted <= 0) {
            return 0;
        }
        fedAmount += accepted;
        fedPressure = Math.max(HeatTuning.TANK_MIN_PRESSURE, pressure);
        fedTemperature = temperature;
        fedFrom = fromSide;
        return accepted;
    }

    private void refreshSource(ServerLevel server, @Nullable SteamDrive drive, boolean hasSteam) {
        if (drive != null) {
            ReinforcedTankBlockEntity vessel = drive.vessel();
            inletPressure = Math.max(HeatTuning.TANK_MIN_PRESSURE, vessel.getPressure());
            inletTemperature = Math.max(vessel.getTemperature(), WaterPhysics.boilingPointKelvin(inletPressure));
            return;
        }
        for (Direction side : Direction.values()) {
            if (side.getAxis() != rotationAxis()) {
                continue;
            }
            BlockPos neighbour = worldPosition.relative(side);
            if (!server.isLoaded(neighbour)) {
                continue;
            }
            if (server.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                applySource(tank.getPressure(), tank.getTemperature());
                return;
            }
            if (PipePressure.carriesFluid(server, neighbour)) {
                PipePressure.Reading reading =
                        PipePressure.nearest(server, neighbour, HeatTuning.TURBINE_PRESSURE_SCAN_BUDGET);
                if (reading.foundVessel()) {
                    applySource(reading.pressure(), reading.temperature());
                    return;
                }
            }
        }
        if (!hasSteam) {
            inletPressure += (HeatTuning.AMBIENT_PRESSURE - inletPressure) * 0.2D;
            if (Math.abs(inletPressure - HeatTuning.AMBIENT_PRESSURE) < 0.5D) {
                inletPressure = HeatTuning.AMBIENT_PRESSURE;
                inletTemperature = HeatTuning.AMBIENT_TEMPERATURE;
            }
            return;
        }
        inletPressure = HeatTuning.AMBIENT_PRESSURE;
        inletTemperature = WaterPhysics.boilingPointKelvin(inletPressure)
                + HeatTuning.TURBINE_PUSHED_STEAM_SUPERHEAT;
    }

    private void applySource(double pressure, double temperature) {
        inletPressure = Math.max(HeatTuning.TANK_MIN_PRESSURE, pressure);
        inletTemperature = Math.max(temperature, WaterPhysics.boilingPointKelvin(inletPressure));
    }

    private void refreshCondenser(ServerLevel server) {
        double lowestPressure = Double.MAX_VALUE;
        double coolestTemperature = Double.MAX_VALUE;
        boolean found = false;
        for (Direction side : Direction.values()) {
            if (side.getAxis() == rotationAxis()) {
                continue;
            }
            BlockPos neighbour = worldPosition.relative(side);
            if (!server.isLoaded(neighbour)) {
                continue;
            }
            if (server.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                lowestPressure = Math.min(lowestPressure, tank.getPressure());
                coolestTemperature = Math.min(coolestTemperature, tank.getTemperature());
                found = true;
                continue;
            }
            if (PipePressure.carriesFluid(server, neighbour)) {
                PipePressure.Reading reading =
                        PipePressure.nearest(server, neighbour, HeatTuning.TURBINE_PRESSURE_SCAN_BUDGET);
                if (reading.foundVessel()) {
                    lowestPressure = Math.min(lowestPressure, reading.pressure());
                    coolestTemperature = Math.min(coolestTemperature, reading.temperature());
                    found = true;
                }
            }
        }
        condenserFound = found;
        condenserPressure = found
                ? Mth.clamp(lowestPressure, HeatTuning.TANK_MIN_PRESSURE, HeatTuning.TANK_MAX_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        condenserTemperature = found ? coolestTemperature : HeatTuning.AMBIENT_TEMPERATURE;
    }

    private float speedFor(float rate) {
        if (rate <= 0.0F || tripped) {
            return 0.0F;
        }
        double rpm = Mth.clamp(rate * HeatTuning.TURBINE_RPM_PER_MBT, HeatTuning.TURBINE_MIN_RPM,
                HeatTuning.TURBINE_MAX_RPM);
        return (float) (Math.min(rpm, governorRpm()) * spinSign);
    }

    public double governorRpm() {
        return ratedRpm() * effectiveGovernor();
    }

    public double effectiveGovernor() {
        if (level != null && level.hasNeighborSignal(worldPosition)) {
            return Mth.clamp(level.getBestNeighborSignal(worldPosition) / 15.0D, 0.0D, 1.0D);
        }
        return Mth.clamp(governor, 0.0D, 1.0D);
    }

    public void cycleGovernor() {
        governor -= HeatTuning.TURBINE_GOVERNOR_STEP;
        if (governor < -1.0E-6D) {
            governor = 1.0D;
        } else {
            governor = Math.max(0.0D, governor);
        }
        setChanged();
        sendData();
    }

    private int acceptSteam(FluidStack stack, Direction side) {
        int accepted = acceptance(stack, side);
        if (accepted <= 0) {
            return 0;
        }
        steamInWindow += accepted;
        if (side != null) {
            spinSign = spinSignFor(side);
        }
        return accepted;
    }

    private int acceptance(FluidStack stack, Direction side) {
        if (tripped || stack.isEmpty() || !stack.is(StaFluids.STEAM.get())) {
            return 0;
        }
        if (side != null && side.getAxis() != rotationAxis()) {
            return 0;
        }
        int headroom = HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT - exhaustSteam - steamInWindow;
        return Math.min(stack.getAmount(), Math.max(0, headroom));
    }

    private FluidStack exhaustStack() {
        return exhaustSteam <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), exhaustSteam);
    }

    private FluidStack drainExhaust(int maxDrain, FluidAction action) {
        int drained = Math.min(maxDrain, exhaustSteam);
        if (drained <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack stack = new FluidStack(StaFluids.STEAM.get(), drained);
        if (action.execute()) {
            exhaustSteam -= drained;
            setChanged();
        }
        return stack;
    }

    private Direction.Axis rotationAxis() {
        return getBlockState().getValue(SmallTurbineBlock.AXIS);
    }

    private boolean isBigTurbine() {
        return getBlockState().is(SplittheAtom.BIG_TURBINE.get());
    }

    private int stageCount() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof SmallTurbineBlock ? state.getValue(SmallTurbineBlock.STAGES) : 1;
    }

    private double effectiveStages() {
        if (!isBigTurbine()) {
            return stageCount();
        }
        double knee = HeatTuning.TURBINE_LP_KNEE_PRESSURE;
        double span = Math.max(1.0D, knee - HeatTuning.TANK_MIN_PRESSURE);
        double low = Mth.clamp((knee - inletPressure) / span, 0.0D, 1.0D);
        return 1.0D + (HeatTuning.TURBINE_BIG_STAGE_EQUIVALENT - 1.0D) * low;
    }

    private float spinSignFor(Direction side) {
        if (side.getAxis() != rotationAxis()) {
            return 1.0F;
        }
        return side.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -1.0F : 1.0F;
    }

    private int drawFromSteamDrive(SteamDrive drive) {
        ReinforcedFluidTank contents = drive.vessel().vesselInventory();
        if (contents == null) {
            return 0;
        }
        int wanted = (int) Math.ceil(Math.abs(drive.speed()) / HeatTuning.TURBINE_RPM_PER_MBT
                * HeatTuning.TURBINE_SCAN_INTERVAL);
        int admission = (int) Math.floor(ratedFlowMbtPerTick() * effectiveGovernor()
                * HeatTuning.TURBINE_SCAN_INTERVAL);
        int headroom = HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT - exhaustSteam - steamInWindow;
        wanted = Math.min(wanted, Math.max(0, Math.min(admission, headroom)));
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
            return PipePressure.nearestVessel(level, behind, HeatTuning.PIPE_SCAN_BUDGET);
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
        float capacity = Math.abs(generatedSpeed) > 0.0F && !tripped
                ? (float) (HeatTuning.TURBINE_STRESS_PER_STAGE * effectiveStages() * powerFactor())
                : 0.0F;
        lastCapacityProvided = capacity;
        return capacity;
    }

    private double powerFactor() {
        if (powerKw <= 0.0D) {
            return HeatTuning.TURBINE_POWER_FACTOR_MIN;
        }
        return Mth.clamp(powerKw / HeatTuning.TURBINE_REFERENCE_POWER_KW,
                HeatTuning.TURBINE_POWER_FACTOR_MIN, HeatTuning.TURBINE_POWER_FACTOR_MAX);
    }

    public float getSteamRate() {
        return steamRate;
    }

    public float getBypassRate() {
        return bypassRate;
    }

    public double getExhaustQuality() {
        return exhaustQuality;
    }

    public double getInletPressure() {
        return inletPressure;
    }

    public double getInletTemperature() {
        return inletTemperature;
    }

    public double getCondenserPressure() {
        return condenserPressure;
    }

    public int getExhaustSteam() {
        return exhaustSteam;
    }

    public double getExhaustPressure() {
        return exhaustPressure;
    }

    public double getPowerKw() {
        return powerKw;
    }

    public double getEfficiency() {
        return efficiency;
    }

    public double getGovernor() {
        return governor;
    }

    public boolean isTripped() {
        return tripped;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.translatable("goggles.sta.turbine_stages", stageCount())
                .withStyle(ChatFormatting.DARK_GRAY));
        if (isBigTurbine()) {
            tooltip.add(Component.translatable("goggles.sta.turbine_big_stage",
                    number(effectiveStages())).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("goggles.sta.turbine_inlet", number(inletPressure),
                number(inletTemperature), number(inletTemperature - WaterPhysics.ZERO_CELSIUS))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("goggles.sta.turbine_steam", number(steamRate))
                .withStyle(ChatFormatting.AQUA));
        if (bypassRate > 0.05F) {
            tooltip.add(Component.translatable("goggles.sta.turbine_bypass", number(bypassRate))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("goggles.sta.turbine_power", number(powerKw))
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("goggles.sta.turbine_efficiency", number(efficiency * 100.0D))
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("goggles.sta.turbine_exhaust", number(exhaustPressure),
                number(condenserPressure)).withStyle(ChatFormatting.DARK_GRAY));
        if (steamRate > 0.0F) {
            tooltip.add(Component.translatable(exhaustQuality < HeatTuning.TURBINE_MIN_QUALITY
                    ? "goggles.sta.turbine_quality_wet"
                    : "goggles.sta.turbine_quality", number(exhaustQuality * 100.0D))
                    .withStyle(exhaustQuality < HeatTuning.TURBINE_MIN_QUALITY
                            ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
        }
        if (condenserFound) {
            tooltip.add(Component.translatable("goggles.sta.turbine_feedwater", number(condenserTemperature),
                    number(condenserTemperature - WaterPhysics.ZERO_CELSIUS)).withStyle(ChatFormatting.AQUA));
        } else if (steamRate > 0.0F) {
            tooltip.add(Component.translatable("goggles.sta.turbine_no_condenser").withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("goggles.sta.turbine_governor", Math.round(effectiveGovernor() * 100.0D),
                number(governorRpm())).withStyle(ChatFormatting.GRAY));
        if (tripped) {
            String key = tripCause == TRIP_INLET ? "goggles.sta.turbine_tripped_inlet"
                    : tripCause == TRIP_EXHAUST ? "goggles.sta.turbine_tripped_exhaust"
                            : "goggles.sta.turbine_tripped";
            tooltip.add(Component.translatable(key).withStyle(ChatFormatting.RED));
        }
        return true;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        double inflate = isBigTurbine() ? 4.0D : 2.0D;
        return new AABB(worldPosition).inflate(inflate);
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putFloat(KEY_SPEED, generatedSpeed);
        compound.putFloat(KEY_STEAM_RATE, steamRate);
        compound.putDouble(KEY_INLET_PRESSURE, inletPressure);
        compound.putDouble(KEY_INLET_TEMPERATURE, inletTemperature);
        compound.putDouble(KEY_CONDENSER_PRESSURE, condenserPressure);
        compound.putDouble(KEY_CONDENSER_TEMPERATURE, condenserTemperature);
        compound.putBoolean(KEY_CONDENSER_FOUND, condenserFound);
        compound.putDouble(KEY_EXHAUST_QUALITY, exhaustQuality);
        compound.putInt(KEY_EXHAUST, exhaustSteam);
        compound.putDouble(KEY_EXHAUST_PRESSURE, exhaustPressure);
        compound.putDouble(KEY_POWER, powerKw);
        compound.putDouble(KEY_EFFICIENCY, efficiency);
        compound.putDouble(KEY_GOVERNOR, governor);
        compound.putFloat(KEY_BYPASS_RATE, bypassRate);
        compound.putBoolean(KEY_TRIPPED, tripped);
        compound.putInt(KEY_TRIP_CAUSE, tripCause);
        compound.putInt(KEY_TRIP_TICKS, tripTicks);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.contains(KEY_SPEED, Tag.TAG_FLOAT) ? compound.getFloat(KEY_SPEED) : 0.0F;
        steamRate = compound.contains(KEY_STEAM_RATE, Tag.TAG_FLOAT) ? compound.getFloat(KEY_STEAM_RATE) : 0.0F;
        inletPressure = compound.contains(KEY_INLET_PRESSURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_INLET_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        inletTemperature = compound.contains(KEY_INLET_TEMPERATURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_INLET_TEMPERATURE)
                : HeatTuning.AMBIENT_TEMPERATURE;
        condenserPressure = compound.contains(KEY_CONDENSER_PRESSURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_CONDENSER_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        condenserTemperature = compound.contains(KEY_CONDENSER_TEMPERATURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_CONDENSER_TEMPERATURE)
                : HeatTuning.AMBIENT_TEMPERATURE;
        condenserFound = compound.contains(KEY_CONDENSER_FOUND, Tag.TAG_BYTE)
                && compound.getBoolean(KEY_CONDENSER_FOUND);
        exhaustQuality = compound.contains(KEY_EXHAUST_QUALITY, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_EXHAUST_QUALITY)
                : 1.0D;
        exhaustSteam = compound.contains(KEY_EXHAUST, Tag.TAG_INT) ? compound.getInt(KEY_EXHAUST) : 0;
        exhaustPressure = compound.contains(KEY_EXHAUST_PRESSURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_EXHAUST_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        powerKw = compound.contains(KEY_POWER, Tag.TAG_DOUBLE) ? compound.getDouble(KEY_POWER) : 0.0D;
        efficiency = compound.contains(KEY_EFFICIENCY, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_EFFICIENCY)
                : 0.0D;
        governor = compound.contains(KEY_GOVERNOR, Tag.TAG_DOUBLE)
                ? Mth.clamp(compound.getDouble(KEY_GOVERNOR), 0.0D, 1.0D)
                : 1.0D;
        bypassRate = compound.contains(KEY_BYPASS_RATE, Tag.TAG_FLOAT)
                ? compound.getFloat(KEY_BYPASS_RATE)
                : 0.0F;
        tripped = compound.contains(KEY_TRIPPED, Tag.TAG_BYTE) && compound.getBoolean(KEY_TRIPPED);
        tripCause = compound.contains(KEY_TRIP_CAUSE, Tag.TAG_INT) ? compound.getInt(KEY_TRIP_CAUSE) : TRIP_NONE;
        tripTicks = compound.contains(KEY_TRIP_TICKS, Tag.TAG_INT) ? compound.getInt(KEY_TRIP_TICKS) : 0;
        steamInWindow = 0;
        scanCooldown = 0;
        lastSyncedPower = -1.0D;
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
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
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == EXHAUST_TANK ? turbine.exhaustStack() : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == EXHAUST_TANK ? HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(StaFluids.STEAM.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (action.simulate()) {
                return turbine.acceptance(resource, side);
            }
            return turbine.acceptSteam(resource, side);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(StaFluids.STEAM.get())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (side != null && side.getAxis() == turbine.rotationAxis()) {
                return FluidStack.EMPTY;
            }
            return turbine.drainExhaust(maxDrain, action);
        }
    }
}
