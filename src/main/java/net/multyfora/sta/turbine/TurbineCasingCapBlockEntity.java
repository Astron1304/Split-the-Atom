package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineCasingCapBlock.Role;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public class TurbineCasingCapBlockEntity extends KineticBlockEntity {

    private static final String KEY_VALVE = "Valve";
    private static final String KEY_REDSTONE = "Redstone";
    private static final String KEY_CHEST = "ChestSteam";
    private static final String KEY_ADMISSION = "Admission";
    private static final String KEY_STATUS = "LineStatus";
    private static final String KEY_SECTIONS = "Sections";
    private static final String KEY_DRIVEN = "Driven";
    private static final String KEY_SUPPLY_FOUND = "SupplyFound";
    private static final String KEY_SUPPLY_PRESSURE = "SupplyPressure";
    private static final String KEY_SUPPLY_TEMPERATURE = "SupplyTemperature";
    private static final String KEY_BACK_PRESSURE = "BackPressure";
    private static final String KEY_FLOW = "Flow";
    private static final String KEY_POWER = "Power";
    private static final String KEY_EXIT_QUALITY = "ExitQuality";
    private static final String KEY_ROTOR = "Rotor";
    private static final String KEY_TRIPPED = "Tripped";
    private static final String KEY_TRIP_CAUSE = "TripCause";
    private static final String KEY_TRIP_TICKS = "TripTicks";
    private static final String KEY_HOOD = "HoodSteam";
    private static final String KEY_SINK = "Sink";
    private static final String KEY_SINK_PRESSURE = "SinkPressure";
    private static final String KEY_HOOD_POWER = "HoodPower";
    private static final String KEY_HOOD_FLOW = "HoodFlow";

    public static final int TRIP_NONE = 0;
    public static final int TRIP_INLET = 1;
    public static final int TRIP_EXHAUST = 2;

    public enum Sink {
        VESSEL("turbine_sink_vessel"),
        HANDLER("turbine_sink_handler"),
        ATMOSPHERE("turbine_sink_atmosphere"),
        BLOCKED("turbine_sink_blocked");

        private final String key;

        Sink(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }
    }

    private int scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
    private int lastComparatorSignal = -1;

    private double valve = 1.0D;
    private int redstone = -1;
    private int chestSteam;
    private double admission = HeatTuning.TURBINE_RATED_RPM_SMALL / HeatTuning.TURBINE_RPM_PER_MBT;
    private TurbineLine.Status status = TurbineLine.Status.NO_TURBINE;
    private int sections;
    private List<BlockPos> driven = new ArrayList<>();
    private boolean supplyFound;
    private double supplyPressure = HeatTuning.AMBIENT_PRESSURE;
    private double supplyTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private double backPressure = HeatTuning.AMBIENT_PRESSURE;
    private float flowRate;
    private double powerKw;
    private double exitQuality = 1.0D;
    private float rotorRpm;
    private boolean tripped;
    private int tripCause = TRIP_NONE;
    private int tripTicks;

    private int hoodSteam;
    private Sink sink = Sink.ATMOSPHERE;
    private double sinkPressure = HeatTuning.AMBIENT_PRESSURE;
    @Nullable
    private ReinforcedTankBlockEntity sinkVessel;
    @Nullable
    private IFluidHandler sinkHandler;
    private double hoodPowerKw;
    private float hoodFlowRate;
    private int hoodFedTicks;

    private final SteamChest chest = new SteamChest(this);
    private final ExhaustHood hood = new ExhaustHood(this);

    public TurbineCasingCapBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.TURBINE_CASING_CAP_ENTITY.get(), pos, state);
    }

    public TurbineCasingCapBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.TURBINE_CASING_CAP_ENTITY.get(),
                (be, side) -> be.portHandler(be.getBlockPos(), side));
    }

    @Nullable
    public IFluidHandler portHandler(BlockPos pos, @Nullable Direction side) {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof TurbineCasingCapBlock)) {
            return null;
        }
        if ((side != null && side != facing()) || !pos.equals(TurbineCasingCapBlock.portPos(worldPosition, state))) {
            return null;
        }
        return role() == Role.INLET ? chest : hood;
    }

    public Role role() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof TurbineCasingCapBlock ? state.getValue(TurbineCasingCapBlock.ROLE)
                : Role.INLET;
    }

    private Direction facing() {
        return getBlockState().getValue(TurbineCasingCapBlock.FACING);
    }

    @Nullable
    public static TurbineCasingCapBlockEntity inletOf(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(TurbineCasingCapBlock.ROLE) == Role.INLET) {
            return level.getBlockEntity(pos) instanceof TurbineCasingCapBlockEntity cap ? cap : null;
        }
        TurbineLine line = TurbineLine.trace(level, pos, state);
        return line.far() != null && level.getBlockEntity(line.far()) instanceof TurbineCasingCapBlockEntity cap
                && cap.role() == Role.INLET ? cap : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        ServerLevel server = (ServerLevel) level;
        boolean inlet = role() == Role.INLET;
        if (inlet) {
            tickTrip();
        } else {
            if (!driven.isEmpty()) {
                release(server, List.of());
                shutDown();
            }
            if (hoodFedTicks > 0 && --hoodFedTicks == 0) {
                hoodPowerKw = 0.0D;
                hoodFlowRate = 0.0F;
            }
        }
        if (--scanCooldown > 0) {
            return;
        }
        scanCooldown = HeatTuning.TURBINE_SCAN_INTERVAL;
        if (inlet) {
            scanLine(server);
        } else {
            refreshSink(server);
            discharge(server);
        }
        updateComparators(server);
        sendData();
    }

    private void scanLine(ServerLevel server) {
        TurbineLine line = TurbineLine.trace(server, worldPosition, getBlockState());
        if (line.status() == TurbineLine.Status.UNLOADED) {
            return;
        }
        status = line.status();
        sections = line.sections().size();
        List<SmallTurbineBlockEntity> members = line.sealed() ? members(server, line) : List.of();
        TurbineCasingCapBlockEntity exhaust = line.far() != null
                && server.getBlockEntity(line.far()) instanceof TurbineCasingCapBlockEntity cap ? cap : null;
        if (members.isEmpty() || exhaust == null) {
            shutDown();
            release(server, List.of());
            return;
        }

        readRedstone(server);
        SmallTurbineBlockEntity head = members.getFirst();
        ReinforcedTankBlockEntity supply = refreshSupply(server);
        exhaust.refreshSink(server);
        backPressure = exhaust.getHoodPressure();
        checkTrips();

        int pushed = chestSteam;
        chestSteam = 0;
        int admitted = pushed;
        double swallow = supply != null
                ? swallowingCapacity(head.ratedFlowAt(HeatTuning.TURBINE_LINE_DESIGN_PRESSURE), supplyPressure,
                        supplyTemperature, backPressure)
                : head.ratedFlowAt(HeatTuning.AMBIENT_PRESSURE);
        admission = tripped ? 0.0D : effectiveValve() * swallow;
        ReinforcedFluidTank contents = supply != null ? supply.vesselInventory() : null;
        int draw = (int) Math.floor(admission * HeatTuning.TURBINE_SCAN_INTERVAL) - pushed;
        if (!tripped && contents != null && draw > 0) {
            admitted += contents.drainSteam(draw, FluidAction.EXECUTE).getAmount();
        }
        flowRate = tripped ? 0.0F : admitted / (float) HeatTuning.TURBINE_SCAN_INTERVAL;

        double vapour = flowRate;
        double pressure = supplyPressure;
        double kelvin = supplyTemperature;
        double power = 0.0D;
        exitQuality = 1.0D;
        for (int i = 0; i < members.size(); i++) {
            SmallTurbineBlockEntity.LineStage stage = members.get(i).runLineStage(worldPosition, i, members.size(),
                    vapour, pressure, kelvin, backPressure, i == members.size() - 1, tripped);
            power += stage.powerKw();
            pressure = stage.exitKPa();
            kelvin = stage.exitKelvin();
            vapour *= stage.quality();
            exitQuality = stage.quality();
        }
        powerKw = power;
        exhaust.receiveExhaust(server, admitted, powerKw, flowRate);
        spinRotor(server, members);
    }

    public static double swallowingCapacity(double designFlow, double inletKPa, double inletKelvin, double backKPa) {
        if (inletKPa <= backKPa || inletKPa <= 0.0D) {
            return 0.0D;
        }
        double design = HeatTuning.TURBINE_LINE_DESIGN_PRESSURE;
        double designKelvin = WaterPhysics.boilingPointKelvin(design);
        double ratio = backKPa / inletKPa;
        return designFlow * (inletKPa / design) * Math.sqrt(designKelvin / Math.max(1.0D, inletKelvin))
                * Math.sqrt(1.0D - ratio * ratio);
    }

    private void spinRotor(ServerLevel server, List<SmallTurbineBlockEntity> members) {
        double rated = 0.0D;
        double idle = 0.0D;
        for (SmallTurbineBlockEntity member : members) {
            rated = Math.max(rated, member.ratedRpm());
            idle += member.idleStressPerRpm();
        }
        double target = tripped || flowRate <= 0.0F ? 0.0D
                : Math.round(Mth.clamp(flowRate * HeatTuning.TURBINE_RPM_PER_MBT, HeatTuning.TURBINE_MIN_RPM, rated));
        if (tripped) {
            rotorRpm = 0.0F;
        } else if (rotorRpm < target) {
            rotorRpm = (float) Math.min(target, rotorRpm + HeatTuning.TURBINE_LINE_RPM_RAMP);
        } else {
            rotorRpm = (float) Math.max(target, rotorRpm - HeatTuning.TURBINE_LINE_RPM_RAMP);
        }

        float sign = facing().getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -1.0F : 1.0F;
        double stressPerRpm = rotorRpm > 0.0F
                ? Math.max(idle, powerKw * HeatTuning.TURBINE_SU_PER_KW / rotorRpm)
                : 0.0D;
        for (int i = members.size() - 1; i > 0; i--) {
            members.get(i).driveFromLine(0.0F, 0.0D);
        }
        members.getFirst().driveFromLine(rotorRpm * sign, stressPerRpm);

        List<BlockPos> positions = new ArrayList<>();
        for (SmallTurbineBlockEntity member : members) {
            positions.add(member.getBlockPos());
        }
        release(server, positions);
    }

    private void updateComparators(ServerLevel server) {
        int signal = comparatorSignal();
        if (signal == lastComparatorSignal) {
            return;
        }
        lastComparatorSignal = signal;
        BlockState state = getBlockState();
        server.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        for (BlockPos cell : TurbineCasingStructure.footprint(worldPosition, facing().getAxis(),
                state.getValue(TurbineCasingCapBlock.SIZE))) {
            server.updateNeighbourForOutputSignal(cell, server.getBlockState(cell).getBlock());
        }
    }

    private List<SmallTurbineBlockEntity> members(ServerLevel server, TurbineLine line) {
        List<SmallTurbineBlockEntity> members = new ArrayList<>();
        for (BlockPos pos : line.sections()) {
            if (!(server.getBlockEntity(pos) instanceof SmallTurbineBlockEntity turbine)) {
                return List.of();
            }
            members.add(turbine);
        }
        return members;
    }

    private void release(ServerLevel server, List<BlockPos> keep) {
        for (BlockPos pos : driven) {
            if (!keep.contains(pos) && server.isLoaded(pos)
                    && server.getBlockEntity(pos) instanceof SmallTurbineBlockEntity turbine
                    && turbine.isDrivenBy(worldPosition)) {
                turbine.releaseFromLine();
            }
        }
        driven = new ArrayList<>(keep);
    }

    private void shutDown() {
        flowRate = 0.0F;
        powerKw = 0.0D;
        rotorRpm = 0.0F;
        exitQuality = 1.0D;
        chestSteam = 0;
    }

    @Nullable
    private ReinforcedTankBlockEntity refreshSupply(ServerLevel server) {
        BlockPos mouth = worldPosition.relative(facing());
        ReinforcedTankBlockEntity vessel = null;
        if (server.isLoaded(mouth)) {
            if (server.getBlockEntity(mouth) instanceof ReinforcedTankBlockEntity tank) {
                vessel = tank.vessel();
            } else if (PipePressure.carriesFluid(server, mouth)) {
                vessel = PipePressure.nearestVessel(server, mouth, HeatTuning.TURBINE_PRESSURE_SCAN_BUDGET, false);
            }
        }
        supplyFound = vessel != null;
        if (vessel != null) {
            supplyPressure = Math.max(HeatTuning.TANK_MIN_PRESSURE, vessel.getPressure());
            supplyTemperature = Math.max(vessel.getTemperature(), WaterPhysics.boilingPointKelvin(supplyPressure));
        } else {
            supplyPressure = HeatTuning.AMBIENT_PRESSURE;
            supplyTemperature = WaterPhysics.boilingPointKelvin(supplyPressure)
                    + HeatTuning.TURBINE_PUSHED_STEAM_SUPERHEAT;
        }
        return vessel;
    }

    private void readRedstone(ServerLevel server) {
        BlockState state = getBlockState();
        List<BlockPos> cells = new ArrayList<>(TurbineCasingStructure.footprint(worldPosition, facing().getAxis(),
                state.getValue(TurbineCasingCapBlock.SIZE)));
        cells.add(worldPosition);
        int best = -1;
        for (BlockPos cell : cells) {
            if (server.hasNeighborSignal(cell)) {
                best = Math.max(best, server.getBestNeighborSignal(cell));
            }
        }
        redstone = best;
    }

    public double effectiveValve() {
        return redstone >= 0 ? Mth.clamp(redstone / 15.0D, 0.0D, 1.0D) : Mth.clamp(valve, 0.0D, 1.0D);
    }

    public void cycleValve(Player player) {
        valve -= HeatTuning.TURBINE_GOVERNOR_STEP;
        if (valve < -1.0E-6D) {
            valve = 1.0D;
        } else {
            valve = Math.max(0.0D, valve);
        }
        setChanged();
        sendData();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F,
                    valve >= 1.0D ? 1.4F : 1.0F);
        }
        player.displayClientMessage(Component.translatable(
                redstone >= 0 ? "sta.turbine.valve_redstone" : "sta.turbine.valve_set",
                Math.round(effectiveValve() * 100.0D)), true);
    }

    private int fillChest(FluidStack stack, FluidAction action) {
        if (role() != Role.INLET || status != TurbineLine.Status.SEALED || tripped || stack.isEmpty()
                || !stack.is(StaFluids.STEAM.get())) {
            return 0;
        }
        int room = (int) Math.ceil(admission * HeatTuning.TURBINE_SCAN_INTERVAL) - chestSteam;
        int accepted = Math.min(stack.getAmount(), Math.max(0, room));
        if (accepted > 0 && action.execute()) {
            chestSteam += accepted;
            setChanged();
        }
        return accepted;
    }

    private void tickTrip() {
        if (!tripped) {
            return;
        }
        if (tripTicks > 0) {
            tripTicks--;
        }
        if (tripTicks <= 0 && supplyPressure <= HeatTuning.TURBINE_MAX_INLET_PRESSURE
                && backPressure <= HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT * HeatTuning.TANK_CONDENSER_RESET_FRACTION) {
            tripped = false;
            tripCause = TRIP_NONE;
            sendData();
        }
    }

    private void checkTrips() {
        if (tripped) {
            return;
        }
        if (supplyPressure > HeatTuning.TURBINE_MAX_INLET_PRESSURE) {
            trip(TRIP_INLET);
        } else if (backPressure > HeatTuning.TURBINE_EXHAUST_PRESSURE_LIMIT) {
            trip(TRIP_EXHAUST);
        }
    }

    private void trip(int cause) {
        tripped = true;
        tripCause = cause;
        tripTicks = HeatTuning.TURBINE_TRIP_TICKS;
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.5F);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D, 12, 0.3D, 0.3D, 0.3D, 0.02D);
        Component message = Component.translatable(cause == TRIP_INLET
                ? "sta.goggles.turbine_tripped_inlet"
                : "sta.goggles.turbine_tripped_exhaust").withStyle(ChatFormatting.RED);
        for (ServerPlayer player : server.getPlayers(p -> p.blockPosition().distSqr(worldPosition) < 32.0D * 32.0D)) {
            player.displayClientMessage(message, true);
        }
    }

    public double getHoodPressure() {
        return sinkPressure + hoodSteam / (double) HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT
                * HeatTuning.TURBINE_EXHAUST_PRESSURE_SPAN;
    }

    void refreshSink(ServerLevel server) {
        sinkVessel = null;
        sinkHandler = null;
        Direction facing = facing();
        BlockPos mouth = TurbineCasingCapBlock.portPos(worldPosition, getBlockState()).relative(facing);
        if (!server.isLoaded(mouth)) {
            sink = Sink.BLOCKED;
        } else if (server.getBlockEntity(mouth) instanceof ReinforcedTankBlockEntity tank) {
            sinkVessel = tank.vessel();
            sink = Sink.VESSEL;
        } else if (PipePressure.carriesFluid(server, mouth)) {
            sinkVessel = PipePressure.nearestVessel(server, mouth, HeatTuning.TURBINE_PRESSURE_SCAN_BUDGET, false);
            sink = sinkVessel != null ? Sink.VESSEL : Sink.BLOCKED;
        } else {
            sinkHandler = server.getCapability(Capabilities.FluidHandler.BLOCK, mouth, facing.getOpposite());
            if (sinkHandler != null) {
                sink = Sink.HANDLER;
            } else {
                sink = server.getBlockState(mouth).canBeReplaced() ? Sink.ATMOSPHERE : Sink.BLOCKED;
            }
        }
        sinkPressure = sinkVessel != null
                ? Mth.clamp(sinkVessel.getPressure(), HeatTuning.TANK_MIN_PRESSURE, HeatTuning.TANK_MAX_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
    }

    void receiveExhaust(ServerLevel server, int amount, double kw, float rate) {
        hoodPowerKw = kw;
        hoodFlowRate = rate;
        hoodFedTicks = HeatTuning.TURBINE_LINE_LINK_TICKS;
        if (amount > 0) {
            hoodSteam += amount;
            int over = hoodSteam - HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT;
            if (over > 0) {
                hoodSteam -= over;
                relieve(server);
            }
            setChanged();
        }
        discharge(server);
        sendData();
    }

    private void discharge(ServerLevel server) {
        if (hoodSteam <= 0) {
            return;
        }
        ReinforcedFluidTank contents = sinkVessel != null ? sinkVessel.vesselInventory() : null;
        int moved = switch (sink) {
            case VESSEL -> contents != null
                    ? contents.fill(new FluidStack(StaFluids.STEAM.get(), hoodSteam), FluidAction.EXECUTE)
                    : 0;
            case HANDLER -> sinkHandler != null
                    ? sinkHandler.fill(new FluidStack(StaFluids.STEAM.get(), hoodSteam), FluidAction.EXECUTE)
                    : 0;
            case ATMOSPHERE -> {
                vent(server);
                yield hoodSteam;
            }
            case BLOCKED -> 0;
        };
        hoodSteam -= Mth.clamp(moved, 0, hoodSteam);
        setChanged();
    }

    private void vent(ServerLevel server) {
        Direction facing = facing();
        BlockPos port = TurbineCasingCapBlock.portPos(worldPosition, getBlockState());
        double x = port.getX() + 0.5D + facing.getStepX() * 0.6D;
        double y = port.getY() + 0.5D + facing.getStepY() * 0.6D;
        double z = port.getZ() + 0.5D + facing.getStepZ() * 0.6D;
        int puffs = Mth.clamp(hoodSteam / 40, 1, 8);
        for (int i = 0; i < puffs; i++) {
            double speed = 0.15D + server.random.nextDouble() * 0.15D;
            server.sendParticles(StaParticles.STEAM.get(), x, y, z, 0,
                    facing.getStepX() * speed + (server.random.nextDouble() - 0.5D) * 0.05D,
                    facing.getStepY() * speed + 0.03D,
                    facing.getStepZ() * speed + (server.random.nextDouble() - 0.5D) * 0.05D, 1.0D);
        }
    }

    private void relieve(ServerLevel server) {
        server.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.6F);
        server.sendParticles(StaParticles.STEAM.get(), worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D, 16, 0.6D, 0.6D, 0.6D, 0.05D);
    }

    public int getHoodSteam() {
        return hoodSteam;
    }

    public Sink getSink() {
        return sink;
    }

    public TurbineLine.Status getStatus() {
        return status;
    }

    public float getFlowRate() {
        return flowRate;
    }

    public double getPowerKw() {
        return powerKw;
    }

    public double getStress() {
        return powerKw * HeatTuning.TURBINE_SU_PER_KW;
    }

    public float getRotorRpm() {
        return rotorRpm;
    }

    public double getSupplyPressure() {
        return supplyPressure;
    }

    public double getBackPressure() {
        return backPressure;
    }

    public boolean isTripped() {
        return tripped;
    }

    public int getTripCause() {
        return tripCause;
    }

    int comparatorSignal() {
        double rpm = role() == Role.INLET ? rotorRpm : Math.abs(getSpeed());
        return (int) Math.round(Mth.clamp(rpm / HeatTuning.TURBINE_MAX_RPM, 0.0D, 1.0D) * 15.0D);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (role() == Role.INLET) {
            inletTooltip(tooltip, isPlayerSneaking);
        } else {
            exhaustTooltip(tooltip, isPlayerSneaking);
        }
        return true;
    }

    private void inletTooltip(List<Component> tooltip, boolean sneaking) {
        StaGoggles.header(tooltip, "turbine_inlet_cap");
        if (status != TurbineLine.Status.SEALED) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, status.key());
            return;
        }
        if (tripped) {
            StaGoggles.note(tooltip, ChatFormatting.RED, tripCause == TRIP_INLET ? "turbine_tripped_inlet"
                    : tripCause == TRIP_EXHAUST ? "turbine_tripped_exhaust" : "turbine_tripped");
        } else if (flowRate <= 0.0F) {
            StaGoggles.note(tooltip, ChatFormatting.GRAY,
                    supplyFound ? "turbine_line_no_flow" : "turbine_line_no_supply");
        } else {
            StaGoggles.stat(tooltip, "steam", ChatFormatting.AQUA, "rate", StaGoggles.number(flowRate));
            StaGoggles.stat(tooltip, "output", ChatFormatting.GOLD, "turbine_line_output",
                    StaGoggles.number(powerKw), StaGoggles.whole(getStress()));
        }
        StaGoggles.stat(tooltip, "valve", ChatFormatting.AQUA,
                redstone >= 0 ? "turbine_valve_redstone" : "turbine_valve", StaGoggles.percent(effectiveValve()));
        if (flowRate > 0.0F && exitQuality < HeatTuning.TURBINE_MIN_QUALITY) {
            StaGoggles.note(tooltip, ChatFormatting.RED, "turbine_wet", StaGoggles.percent(exitQuality));
        }
        if (!sneaking) {
            StaGoggles.note(tooltip, ChatFormatting.DARK_GRAY, "sneak_for_details");
            return;
        }
        if (supplyFound) {
            StaGoggles.stat(tooltip, "supply", ChatFormatting.AQUA, "pressure_at",
                    StaGoggles.whole(supplyPressure), StaGoggles.celsius(supplyTemperature));
        }
        StaGoggles.stat(tooltip, "exhaust", ChatFormatting.AQUA, "turbine_back_pressure",
                StaGoggles.number(backPressure));
        StaGoggles.stat(tooltip, "rotor", ChatFormatting.AQUA, "turbine_rotor", StaGoggles.whole(rotorRpm),
                sections);
    }

    private void exhaustTooltip(List<Component> tooltip, boolean sneaking) {
        StaGoggles.header(tooltip, "turbine_exhaust_cap");
        if (hoodPowerKw > 0.0D) {
            StaGoggles.stat(tooltip, "output", ChatFormatting.GOLD, "turbine_line_output",
                    StaGoggles.number(hoodPowerKw), StaGoggles.whole(hoodPowerKw * HeatTuning.TURBINE_SU_PER_KW));
        }
        if (sink == Sink.VESSEL) {
            StaGoggles.stat(tooltip, "condenser", ChatFormatting.AQUA, "turbine_sink_vessel",
                    StaGoggles.number(sinkPressure));
        } else {
            StaGoggles.note(tooltip, sink == Sink.BLOCKED ? ChatFormatting.RED
                    : sink == Sink.ATMOSPHERE ? ChatFormatting.GOLD : ChatFormatting.GRAY, sink.key());
        }
        StaGoggles.stat(tooltip, "exhaust", ChatFormatting.AQUA, "turbine_back_pressure",
                StaGoggles.number(getHoodPressure()));
        if (sneaking && hoodFlowRate > 0.0F) {
            StaGoggles.stat(tooltip, "steam", ChatFormatting.AQUA, "rate", StaGoggles.number(hoodFlowRate));
        }
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putDouble(KEY_VALVE, valve);
        compound.putInt(KEY_REDSTONE, redstone);
        compound.putInt(KEY_CHEST, chestSteam);
        compound.putDouble(KEY_ADMISSION, admission);
        compound.putString(KEY_STATUS, status.name());
        compound.putInt(KEY_SECTIONS, sections);
        if (!clientPacket) {
            compound.putLongArray(KEY_DRIVEN, driven.stream().mapToLong(BlockPos::asLong).toArray());
        }
        compound.putBoolean(KEY_SUPPLY_FOUND, supplyFound);
        compound.putDouble(KEY_SUPPLY_PRESSURE, supplyPressure);
        compound.putDouble(KEY_SUPPLY_TEMPERATURE, supplyTemperature);
        compound.putDouble(KEY_BACK_PRESSURE, backPressure);
        compound.putFloat(KEY_FLOW, flowRate);
        compound.putDouble(KEY_POWER, powerKw);
        compound.putDouble(KEY_EXIT_QUALITY, exitQuality);
        compound.putFloat(KEY_ROTOR, rotorRpm);
        compound.putBoolean(KEY_TRIPPED, tripped);
        compound.putInt(KEY_TRIP_CAUSE, tripCause);
        compound.putInt(KEY_TRIP_TICKS, tripTicks);
        compound.putInt(KEY_HOOD, hoodSteam);
        compound.putString(KEY_SINK, sink.name());
        compound.putDouble(KEY_SINK_PRESSURE, sinkPressure);
        compound.putDouble(KEY_HOOD_POWER, hoodPowerKw);
        compound.putFloat(KEY_HOOD_FLOW, hoodFlowRate);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        valve = compound.contains(KEY_VALVE, Tag.TAG_DOUBLE) ? Mth.clamp(compound.getDouble(KEY_VALVE), 0.0D, 1.0D)
                : 1.0D;
        redstone = compound.contains(KEY_REDSTONE, Tag.TAG_INT) ? compound.getInt(KEY_REDSTONE) : -1;
        chestSteam = compound.getInt(KEY_CHEST);
        admission = compound.contains(KEY_ADMISSION, Tag.TAG_DOUBLE) ? compound.getDouble(KEY_ADMISSION)
                : HeatTuning.TURBINE_RATED_RPM_SMALL / HeatTuning.TURBINE_RPM_PER_MBT;
        status = parse(TurbineLine.Status.class, compound.getString(KEY_STATUS), TurbineLine.Status.NO_TURBINE);
        sections = compound.getInt(KEY_SECTIONS);
        if (!clientPacket) {
            driven = new ArrayList<>();
            for (long packed : compound.getLongArray(KEY_DRIVEN)) {
                driven.add(BlockPos.of(packed));
            }
        }
        supplyFound = compound.getBoolean(KEY_SUPPLY_FOUND);
        supplyPressure = compound.contains(KEY_SUPPLY_PRESSURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_SUPPLY_PRESSURE) : HeatTuning.AMBIENT_PRESSURE;
        supplyTemperature = compound.contains(KEY_SUPPLY_TEMPERATURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_SUPPLY_TEMPERATURE) : HeatTuning.AMBIENT_TEMPERATURE;
        backPressure = compound.contains(KEY_BACK_PRESSURE, Tag.TAG_DOUBLE)
                ? compound.getDouble(KEY_BACK_PRESSURE) : HeatTuning.AMBIENT_PRESSURE;
        flowRate = compound.getFloat(KEY_FLOW);
        powerKw = compound.getDouble(KEY_POWER);
        exitQuality = compound.contains(KEY_EXIT_QUALITY, Tag.TAG_DOUBLE) ? compound.getDouble(KEY_EXIT_QUALITY)
                : 1.0D;
        rotorRpm = compound.getFloat(KEY_ROTOR);
        tripped = compound.getBoolean(KEY_TRIPPED);
        tripCause = compound.getInt(KEY_TRIP_CAUSE);
        tripTicks = compound.getInt(KEY_TRIP_TICKS);
        hoodSteam = compound.getInt(KEY_HOOD);
        sink = parse(Sink.class, compound.getString(KEY_SINK), Sink.ATMOSPHERE);
        sinkPressure = compound.contains(KEY_SINK_PRESSURE, Tag.TAG_DOUBLE) ? compound.getDouble(KEY_SINK_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        hoodPowerKw = compound.getDouble(KEY_HOOD_POWER);
        hoodFlowRate = compound.getFloat(KEY_HOOD_FLOW);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        try {
            return name.isEmpty() ? fallback : Enum.valueOf(type, name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static final class SteamChest implements IFluidHandler {

        private final TurbineCasingCapBlockEntity cap;

        private SteamChest(TurbineCasingCapBlockEntity cap) {
            this.cap = cap;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return cap.chestSteam <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), cap.chestSteam);
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) Math.ceil(cap.admission * HeatTuning.TURBINE_SCAN_INTERVAL);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(StaFluids.STEAM.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return cap.fillChest(resource, action);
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

    private static final class ExhaustHood implements IFluidHandler {

        private final TurbineCasingCapBlockEntity cap;

        private ExhaustHood(TurbineCasingCapBlockEntity cap) {
            this.cap = cap;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return cap.hoodSteam <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), cap.hoodSteam);
        }

        @Override
        public int getTankCapacity(int tank) {
            return HeatTuning.TURBINE_EXHAUST_CAPACITY_MBT;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(StaFluids.STEAM.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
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
            int drained = Math.min(maxDrain, cap.hoodSteam);
            if (drained <= 0) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                cap.hoodSteam -= drained;
                cap.setChanged();
            }
            return new FluidStack(StaFluids.STEAM.get(), drained);
        }
    }
}
