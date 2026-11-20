package net.multyfora.sta.vat;

import java.util.List;
import java.util.Objects;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.StaGoggles;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.cherenkov.CherenkovClient;
import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.TankHeat;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.nuke.NukeEffects;
import net.multyfora.sta.siren.NukeWarnings;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.reactor.HeatPipeNetwork;
import net.multyfora.sta.reactor.ReactorCore;
import net.multyfora.sta.reactor.ReactorTuning;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public class SteelVatBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final double WITNESS_RADIUS = 48.0D;
    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_RADIUS = "Radius";
    private static final String KEY_BEVEL = "Bevel";
    private static final String KEY_HEIGHT = "Height";
    private static final String KEY_TANK = "Tank";
    private static final String KEY_TEMPERATURE = "Temperature";
    private static final String KEY_IGNITED = "Ignited";
    private static final String KEY_PRESSURE = "Pressure";
    private static final String KEY_CLOSED = "Closed";
    private static final String KEY_LOOP_WATER = "LoopWater";
    private static final String KEY_LOOP_VOLUME = "LoopVolume";
    private static final String KEY_LOOP_FLOWING = "LoopFlowing";
    private static final String KEY_LOOP_FLOW = "LoopFlow";
    private static final String KEY_COLD_LEG = "ColdLeg";
    private static final String KEY_GLOW_MODE = "GlowMode";
    private static final String KEY_GLOW = "Glow";
    private static final String KEY_EXCURSION = "Excursion";
    private static final String KEY_EXCURSION_PEAK = "ExcursionPeak";
    private static final float ALARM_VOLUME = 6.0F;

    public enum GlowMode {
        AUTO, ON, OFF
    }

    private final SmartFluidTank tank;
    private final IFluidHandler inputPort;
    private final IFluidHandler outputPort;
    private BlockPos controller;
    private int radius;
    private int bevel;
    private int height;
    private boolean closed;

    private double temperature = HeatTuning.AMBIENT_TEMPERATURE;
    private double syncedTemperature = HeatTuning.AMBIENT_TEMPERATURE;
    private double pressure = HeatTuning.AMBIENT_PRESSURE;
    private double syncedPressure = HeatTuning.AMBIENT_PRESSURE;
    private long chargedAt = Long.MIN_VALUE;
    private List<HeatPipeNetwork.Loop> steamGenerators = List.of();
    private int loopWater;
    private int loopVolume;
    private int loopFlowing;
    private double loopFlow;
    private double coldLegKelvin = HeatTuning.AMBIENT_TEMPERATURE;
    private int knownAmount;
    private ReactorCore.Snapshot core = ReactorCore.Snapshot.IDLE;
    private ReactorCore.Snapshot glow = ReactorCore.Snapshot.IDLE;
    private GlowMode glowMode = GlowMode.AUTO;
    private long ignitedAt = Long.MIN_VALUE;
    private int scanCooldown;
    private int boilCooldown;
    private int excursion;
    private double excursionPeak;

    public SteelVatBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.STEEL_VAT_ENTITY.get(), pos, state);
    }

    public SteelVatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        tank = new SmartFluidTank(0, this::onFluidStackChanged);
        inputPort = new PortHandler(true);
        outputPort = new PortHandler(false);
        setLazyTickRate(20);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.STEEL_VAT_ENTITY.get(),
                (be, context) -> be.getPortHandler());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel server && isController()) {
            tickReactor(server);
        }
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide) {
            return;
        }
        if (isController() || (controller == null && isFloorCorner())) {
            SteelVatStructure.rebuild(level, worldPosition);
        }
        if (isController() && (Math.abs(temperature - syncedTemperature) >= HeatTuning.TANK_SYNC_EPSILON
                || Math.abs(pressure - syncedPressure) >= 1.0D)) {
            notifyUpdate();
        }
    }

    private boolean isFloorCorner() {
        for (Direction direction : new Direction[] { Direction.WEST, Direction.NORTH, Direction.DOWN }) {
            BlockPos neighbour = worldPosition.relative(direction);
            if (!level.isLoaded(neighbour) || SteelVatStructure.isVat(level, neighbour)) {
                return false;
            }
        }
        return true;
    }

    void assign(SteelVatStructure.Shape shape) {
        BlockPos nextController = shape == null ? null : shape.center();
        boolean leading = worldPosition.equals(nextController);
        int nextRadius = shape == null ? 0 : shape.radius();
        int nextBevel = shape == null ? 0 : shape.bevel();
        int nextHeight = shape == null ? 0 : shape.height();
        boolean nextClosed = shape != null && shape.closed();
        showPort(shape);

        int capacity = leading ? shape.interiorBlocks() * FluidTankBlockEntity.getCapacityMultiplier() : 0;
        boolean changed = !Objects.equals(controller, nextController) || radius != nextRadius
                || bevel != nextBevel || height != nextHeight || closed != nextClosed || tank.getCapacity() != capacity
                || (!leading && !tank.isEmpty());
        if (!changed) {
            return;
        }

        controller = nextController;
        radius = nextRadius;
        bevel = nextBevel;
        height = nextHeight;
        closed = nextClosed;
        tank.setCapacity(capacity);
        if (!leading) {
            tank.setFluid(FluidStack.EMPTY);
            temperature = HeatTuning.AMBIENT_TEMPERATURE;
            core = ReactorCore.Snapshot.IDLE;
            glow = ReactorCore.Snapshot.IDLE;
            glowMode = GlowMode.AUTO;
            pressure = HeatTuning.AMBIENT_PRESSURE;
            excursion = 0;
            excursionPeak = 0.0D;
        }
        int overflow = tank.getFluidAmount() - capacity;
        if (overflow > 0) {
            tank.drain(overflow, FluidAction.EXECUTE);
        }
        invalidateRenderBoundingBox();
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
        }
        notifyUpdate();
    }

    private void showPort(SteelVatStructure.Shape shape) {
        if (level == null) {
            return;
        }
        SteelVatStructure.Port port = shape == null ? SteelVatStructure.Port.NONE : shape.portAt(worldPosition);
        BlockState state = getBlockState();
        if (!state.hasProperty(SteelVatBlock.PORT)) {
            return;
        }
        BlockState shown = state.setValue(SteelVatBlock.PORT, port);
        if (port != SteelVatStructure.Port.NONE) {
            shown = shown.setValue(SteelVatBlock.FACING, shape.portFacing(worldPosition));
        }
        if (shown != state) {
            level.setBlock(worldPosition, shown, Block.UPDATE_ALL);
        }
    }

    private void onFluidStackChanged(FluidStack stack) {
        int amount = tank.getFluidAmount();
        int added = amount - knownAmount;
        knownAmount = amount;
        if (amount <= 0) {
            temperature = HeatTuning.AMBIENT_TEMPERATURE;
        } else if (added > 0 && isController()) {
            temperature = TankHeat.mix(temperature, heatCapacity(amount - added), heatCapacity(added),
                    HeatTuning.AMBIENT_TEMPERATURE);
        }
        if (level != null && !level.isClientSide) {
            notifyUpdate();
        }
    }

    private void tickReactor(ServerLevel level) {
        if (--scanCooldown <= 0) {
            scanCooldown = ReactorTuning.SCAN_INTERVAL;
            ReactorCore.Snapshot next = ReactorCore.scan(level, getShape(), surfaceY());
            if (advanceExcursion(level, next)) {
                return;
            }
            circulate(level);
            ReactorCore.Snapshot shown = glowFor(level,
                    excursion > 0 ? next.scaled(ReactorTuning.runaway(excursion)) : next);
            if (!next.equals(core) || !shown.equals(glow)) {
                if (!glow.active() && shown.active()) {
                    ignitedAt = level.getGameTime();
                    StaAdvancements.awardNear(level, Vec3.atCenterOf(worldPosition), WITNESS_RADIUS,
                            StaAdvancements.REACTOR_LIT);
                }
                core = next;
                glow = shown;
                notifyUpdate();
            }
        }

        if (excursion > 0) {
            warnOfMeltdown(level);
        }
        holdPressure(level);
        double capacity = heatCapacity(tank.getFluidAmount());
        if (capacity <= 0.0D) {
            return;
        }
        temperature += heatOutput() / capacity;
        temperature -= (temperature - HeatTuning.AMBIENT_TEMPERATURE) * ReactorTuning.HEAT_LOSS_PER_TICK;
        temperature = Mth.clamp(temperature, HeatTuning.AMBIENT_TEMPERATURE, HeatTuning.MAX_TEMPERATURE);
        feedSteamGenerators(level, capacity);

        if (++boilCooldown >= ReactorTuning.BOIL_INTERVAL) {
            boilCooldown = 0;
            boilOff(level, capacity);
        }
    }

    private boolean advanceExcursion(ServerLevel level, ReactorCore.Snapshot next) {
        if (!(next.active() || excursion > 0) || !ReactorCore.unrestrained(level, getShape())) {
            if (excursion > 0) {
                excursion = 0;
                excursionPeak = 0.0D;
                StaAdvancements.awardNear(level, Vec3.atCenterOf(worldPosition), WITNESS_RADIUS,
                        StaAdvancements.EXCURSION_SAVED);
                setChanged();
                notifyUpdate();
            }
            return false;
        }
        if (excursion == 0) {
            StaAdvancements.awardNear(level, Vec3.atCenterOf(worldPosition), WITNESS_RADIUS, StaAdvancements.EXCURSION);
        }
        excursion = Math.min(excursion + ReactorTuning.SCAN_INTERVAL, ReactorTuning.MELTDOWN_TICKS);
        excursionPeak = Math.max(excursionPeak, next.power());
        setChanged();
        return excursion >= ReactorTuning.MELTDOWN_TICKS && meltDown(level);
    }

    private void warnOfMeltdown(ServerLevel level) {
        double progress = excursion / (double) ReactorTuning.MELTDOWN_TICKS;
        long now = level.getGameTime();
        if (now % 10 == 0) {
            NukeWarnings.report(level, Vec3.atCenterOf(worldPosition), ReactorTuning.meltdownYield(excursionPeak),
                    NukeWarnings.HOLD_TICKS);
        }
        int interval = progress > 0.85D ? 4 : progress > 0.6D ? 10 : 20;
        if (now % interval == 0) {
            level.playSound(null, worldPosition, StaSounds.BOMB_BEEP.get(), SoundSource.BLOCKS, ALARM_VOLUME,
                    0.7F + 0.6F * (float) progress);
        }
        if (progress > 0.3D && now % 60 == 0) {
            level.playSound(null, worldPosition, StaSounds.REACTOR_STARTUP_RUMBLE.get(), SoundSource.BLOCKS,
                    ALARM_VOLUME, 0.6F + 0.3F * (float) progress);
        }
        SteelVatStructure.Shape shape = getShape();
        double top = worldPosition.getY() + shape.layers();
        int puffs = 1 + (int) (progress * progress * 8.0D);
        for (int i = 0; i < puffs; i++) {
            int dx = level.random.nextInt(2 * radius + 1) - radius;
            int reach = Math.min(radius, 2 * radius - bevel - Math.abs(dx));
            int dz = level.random.nextInt(2 * reach + 1) - reach;
            double x = worldPosition.getX() + dx + level.random.nextDouble();
            double z = worldPosition.getZ() + dz + level.random.nextDouble();
            level.sendParticles(StaParticles.STEAM.get(), x, top, z, 1, 0.3D, 0.2D, 0.3D, 0.05D + 0.2D * progress);
            if (progress > 0.6D && level.random.nextInt(3) == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, x, top, z, 1, 0.2D, 0.1D, 0.2D, 0.04D);
            }
            if (progress > 0.85D && level.random.nextInt(4) == 0) {
                level.sendParticles(ParticleTypes.LAVA, x, top, z, 1, 0.2D, 0.0D, 0.2D, 0.0D);
            }
        }
    }

    private boolean meltDown(ServerLevel level) {
        SteelVatStructure.Shape shape = getShape();
        Vec3 burst = Vec3.atCenterOf(worldPosition).add(0.0D, shape.height() / 2.0D, 0.0D);
        if (NukeEffects.detonate(level, burst, ReactorTuning.meltdownYield(excursionPeak), true) == null) {
            return false;
        }
        StaAdvancements.awardNear(level, burst, WITNESS_RADIUS * 4.0D, StaAdvancements.MELTDOWN);
        excursion = 0;
        excursionPeak = 0.0D;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int y = 1; y < shape.height(); y++) {
                    cursor.set(worldPosition.getX() + dx, worldPosition.getY() + y, worldPosition.getZ() + dz);
                    if (level.getBlockState(cursor).getBlock() instanceof FuelRodBlock) {
                        level.removeBlock(cursor, false);
                    }
                }
            }
        }
        return true;
    }

    public int getExcursion() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? 0 : vat.excursion;
    }

    private void circulate(ServerLevel level) {
        HeatPipeNetwork.PrimaryLoop loop = HeatPipeNetwork.primaryLoop(level, getShape(), worldPosition);
        int before = loopWater;
        int volumeBefore = loopVolume;
        int flowingBefore = loopFlowing;
        double pumped = 0.0D;
        for (HeatPipeNetwork.Loop generator : loop.generators()) {
            pumped = Math.max(pumped, generator.flow());
        }
        loopVolume = loop.volume();
        loopWater = Math.min(loopWater, loopVolume);
        if (loopWater < loopVolume && pumped > 0.0D && nozzleCovered()) {
            int wanted = (int) Math.min(loopVolume - loopWater, pumped * ReactorTuning.SCAN_INTERVAL);
            loopWater += tank.drain(wanted, FluidAction.EXECUTE).getAmount();
        }
        boolean full = loopVolume > 0 && loopWater >= loopVolume;
        List<HeatPipeNetwork.Loop> fed = new java.util.ArrayList<>();
        long now = level.getGameTime();
        for (HeatPipeNetwork.Loop generator : loop.generators()) {
            HeatPipeNetwork.LoopStatus status = generator.status();
            if (status == HeatPipeNetwork.LoopStatus.FLOWING) {
                if (full) {
                    fed.add(generator);
                } else {
                    status = HeatPipeNetwork.LoopStatus.FILLING;
                }
            }
            if (level.getBlockEntity(generator.generator()) instanceof ReinforcedTankBlockEntity vessel) {
                vessel.notePrimaryLoop(status, now);
            }
        }
        steamGenerators = List.copyOf(fed);
        loopFlowing = fed.size();
        if (before != loopWater || volumeBefore != loopVolume || flowingBefore != loopFlowing) {
            setChanged();
            notifyUpdate();
        }
    }

    public int getLoopWater() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? 0 : vat.loopWater;
    }

    public double getLoopFlow() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? 0.0D : vat.loopFlow;
    }

    public double getColdLegTemperature() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? HeatTuning.AMBIENT_TEMPERATURE : vat.coldLegKelvin;
    }

    public int getLoopVolume() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? 0 : vat.loopVolume;
    }

    private boolean nozzleCovered() {
        SteelVatStructure.Shape shape = getShape();
        return holdsWater()
                && shape.surfaceY(fill()) >= shape.center().getY() + shape.outputLayer() + 1.0D;
    }

    private double heatOutput() {
        if (excursion > 0) {
            return core.power() * ReactorTuning.runaway(excursion);
        }
        return core.power() * ReactorTuning.reactivity(temperature);
    }

    private void feedSteamGenerators(ServerLevel level, double capacity) {
        double returned = 0.0D;
        double flowing = 0.0D;
        for (HeatPipeNetwork.Loop loop : steamGenerators) {
            BlockPos pos = loop.generator();
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank)) {
                continue;
            }
            ReinforcedTankBlockEntity vessel = tank.vessel();
            double vesselCapacity = vessel.getHeatCapacity();
            double gap = temperature - vessel.getTemperature();
            double carried = loop.flow() * HeatTuning.TANK_LIQUID_SPECIFIC_HEAT;
            flowing += loop.flow();
            if (vesselCapacity <= 0.0D || gap <= 0.0D || carried <= 0.0D) {
                returned += loop.flow() * temperature;
                continue;
            }
            double area = ReactorTuning.STEAM_GENERATOR_CONDUCTANCE * vessel.getTotalTankSize();
            double effectiveness = 1.0D - Math.exp(-area / carried);
            double conductance = Math.min(carried * effectiveness,
                    capacity * vesselCapacity / (capacity + vesselCapacity));
            double rise = vessel.exchangeHeatFrom(conductance, temperature);
            double heat = rise * vesselCapacity;
            returned += loop.flow() * (temperature - heat / carried);
            temperature = Math.max(HeatTuning.AMBIENT_TEMPERATURE, temperature - heat / capacity);
        }
        loopFlow = flowing;
        coldLegKelvin = flowing > 0.0D ? returned / flowing : temperature;
    }

    private double surfaceY() {
        return holdsWater() ? getShape().surfaceY(fill()) : Double.NEGATIVE_INFINITY;
    }

    private ReactorCore.Snapshot glowFor(Level level, ReactorCore.Snapshot live) {
        return switch (glowMode) {
            case AUTO -> live;
            case OFF -> ReactorCore.Snapshot.IDLE;
            case ON -> live.active() ? live : ReactorCore.showcase(level, getShape(), surfaceY());
        };
    }

    public ReactorCore.Snapshot setGlowMode(GlowMode mode) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat != this) {
            return vat == null ? ReactorCore.Snapshot.IDLE : vat.setGlowMode(mode);
        }
        glowMode = mode;
        ReactorCore.Snapshot shown = glowFor(level, core);
        if (shown.active() && (mode == GlowMode.ON || !glow.active())) {
            ignitedAt = level.getGameTime();
        }
        glow = shown;
        notifyUpdate();
        return glow;
    }

    public ReactorCore.Snapshot getGlow() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? ReactorCore.Snapshot.IDLE : vat.glow;
    }

    public GlowMode getGlowMode() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? GlowMode.AUTO : vat.glowMode;
    }

    public int fillWithWater(float fraction) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat != this) {
            return vat == null ? 0 : vat.fillWithWater(fraction);
        }
        int target = Math.round(Mth.clamp(fraction, 0.0F, 1.0F) * tank.getCapacity());
        if (!holdsWater() && !tank.isEmpty()) {
            tank.setFluid(FluidStack.EMPTY);
        }
        if (target <= 0) {
            tank.setFluid(FluidStack.EMPTY);
        } else if (target > tank.getFluidAmount()) {
            tank.fill(new FluidStack(Fluids.WATER, target - tank.getFluidAmount()), FluidAction.EXECUTE);
        } else if (target < tank.getFluidAmount()) {
            tank.drain(tank.getFluidAmount() - target, FluidAction.EXECUTE);
        }
        scanCooldown = 0;
        return tank.getFluidAmount();
    }

    private void holdPressure(ServerLevel level) {
        if (pressure <= HeatTuning.AMBIENT_PRESSURE
                || (closed && level.getGameTime() - chargedAt <= ReactorTuning.PRESSURE_HOLD_TICKS)) {
            return;
        }
        pressure -= (pressure - HeatTuning.AMBIENT_PRESSURE) * ReactorTuning.PRESSURE_BLEED_PER_TICK;
        if (pressure - HeatTuning.AMBIENT_PRESSURE < 0.5D) {
            pressure = HeatTuning.AMBIENT_PRESSURE;
        }
    }

    public void charge(double kPa) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null || vat.level == null || !vat.closed) {
            return;
        }
        vat.chargedAt = vat.level.getGameTime();
        double next = Mth.clamp(kPa, HeatTuning.AMBIENT_PRESSURE, HeatTuning.PRESSURISER_MAX_PRESSURE);
        if (next > vat.pressure) {
            vat.pressure = next;
        }
    }

    public void relieve(double kPa) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null || vat.pressure <= kPa) {
            return;
        }
        vat.pressure = Math.max(kPa, HeatTuning.AMBIENT_PRESSURE);
    }

    private void boilOff(ServerLevel level, double capacity) {
        double boilingPoint = getBoilingPoint();
        if (!holdsWater() || temperature <= boilingPoint) {
            return;
        }
        int vaporised = Math.min(tank.getFluidAmount(), TankHeat.affordableVaporisation(temperature, capacity,
                HeatTuning.TANK_LATENT_HEAT, boilingPoint));
        if (vaporised <= 0) {
            return;
        }
        double after = TankHeat.spendLatent(temperature, capacity, vaporised, HeatTuning.TANK_LATENT_HEAT,
                boilingPoint);
        tank.drain(vaporised, FluidAction.EXECUTE);
        temperature = tank.isEmpty() ? HeatTuning.AMBIENT_TEMPERATURE : after;

        SteelVatStructure.Shape shape = getShape();
        double surface = shape.surfaceY(fill());
        for (int i = 0; i < ReactorTuning.BOIL_PARTICLES; i++) {
            int dx = level.random.nextInt(2 * radius + 1) - radius;
            int reach = Math.min(radius, 2 * radius - bevel - Math.abs(dx));
            int dz = level.random.nextInt(2 * reach + 1) - reach;
            level.sendParticles(StaParticles.STEAM.get(), worldPosition.getX() + dx + level.random.nextDouble(),
                    surface, worldPosition.getZ() + dz + level.random.nextDouble(), 1, 0.2D, 0.25D, 0.2D, 0.02D);
        }
    }

    private static double heatCapacity(int amount) {
        return TankHeat.capacity(amount, 0, HeatTuning.TANK_LIQUID_SPECIFIC_HEAT, HeatTuning.TANK_STEAM_SPECIFIC_HEAT);
    }

    private boolean holdsWater() {
        return !tank.isEmpty() && tank.getFluid().is(FluidTags.WATER);
    }

    public float fill() {
        return tank.getCapacity() <= 0 ? 0.0F : Math.min(1.0F, tank.getFluidAmount() / (float) tank.getCapacity());
    }

    public double getTemperature() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? HeatTuning.AMBIENT_TEMPERATURE : vat.temperature;
    }

    public void setTemperature(double kelvin) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat != null) {
            vat.temperature = Mth.clamp(kelvin, HeatTuning.AMBIENT_TEMPERATURE, HeatTuning.MAX_TEMPERATURE);
            vat.notifyUpdate();
        }
    }

    public double getBoilingPoint() {
        return WaterPhysics.boilingPointKelvin(getPressure());
    }

    public double getPressure() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? HeatTuning.AMBIENT_PRESSURE : vat.pressure;
    }

    public ReactorCore.Snapshot getCore() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null ? ReactorCore.Snapshot.IDLE : vat.core;
    }

    public double getHeatingRate() {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null || !vat.core.active()) {
            return 0.0D;
        }
        return vat.heatOutput() / heatCapacity(vat.tank.getFluidAmount()) * 20.0D;
    }

    public double getCoolantLevel() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat == null || !vat.holdsWater() ? 0.0D : vat.fill();
    }

    public boolean isSealed() {
        SteelVatBlockEntity vat = getControllerBE();
        return vat != null && vat.closed;
    }

    public boolean isFormed() {
        return controller != null;
    }

    public boolean isController() {
        return worldPosition.equals(controller);
    }

    public SteelVatBlockEntity getControllerBE() {
        if (controller == null || level == null) {
            return null;
        }
        if (isController()) {
            return this;
        }
        if (!level.isLoaded(controller)) {
            return null;
        }
        SteelVatBlockEntity vat = SteelVatStructure.vatAt(level, controller);
        return vat != null && vat.isController() ? vat : null;
    }

    public SteelVatStructure.Shape getShape() {
        return controller == null ? null : new SteelVatStructure.Shape(controller, radius, bevel, height, closed);
    }

    public SteelVatStructure.Port getPort() {
        SteelVatStructure.Shape shape = getShape();
        return shape == null ? SteelVatStructure.Port.NONE : shape.portAt(worldPosition);
    }

    private IFluidHandler getPortHandler() {
        return switch (getPort()) {
            case INPUT -> inputPort;
            case OUTPUT -> outputPort;
            case NONE -> null;
        };
    }

    public SmartFluidTank getTank() {
        return tank;
    }

    public int getRadius() {
        return radius;
    }

    public int getBevel() {
        return bevel;
    }

    public int getHeight() {
        return height;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        if (!isController()) {
            return super.createRenderBoundingBox();
        }
        int reach = radius + 1;
        return super.createRenderBoundingBox().inflate(reach, 0, reach).expandTowards(0, getShape().layers() - 1, 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        SteelVatBlockEntity vat = getControllerBE();
        if (vat == null) {
            return false;
        }
        StaGoggles.header(tooltip, "reactor_vat");
        StaGoggles.stat(tooltip, "temperature", ChatFormatting.AQUA, "temperature_boils_at",
                StaGoggles.celsius(vat.temperature), StaGoggles.celsius(getBoilingPoint()));
        StaGoggles.stat(tooltip, "pressure", StaGoggles.pressureColor(vat.pressure, HeatTuning.TANK_MAX_PRESSURE),
                "pressure_of", StaGoggles.whole(vat.pressure), StaGoggles.whole(HeatTuning.PRESSURISER_MAX_PRESSURE));
        if (vat.core.active()) {
            StaGoggles.stat(tooltip, "core", ChatFormatting.GOLD, "core_heating",
                    StaGoggles.number(vat.heatOutput() / heatCapacity(vat.tank.getFluidAmount()) * 20.0D));
            double reactivity = ReactorTuning.reactivity(vat.temperature);
            if (reactivity < 1.0D && vat.excursion == 0) {
                StaGoggles.note(tooltip, ChatFormatting.YELLOW, "core_throttled",
                        StaGoggles.whole(reactivity * 100.0D));
            }
        } else {
            StaGoggles.stat(tooltip, "core", ChatFormatting.GRAY, "core_idle");
        }
        if (vat.excursion > 0) {
            StaGoggles.note(tooltip, ChatFormatting.RED, "core_runaway",
                    StaGoggles.whole((ReactorTuning.MELTDOWN_TICKS - vat.excursion) / 20.0D));
        }
        if (!vat.closed) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "vat_open");
        }
        if (vat.loopVolume > 0) {
            boolean full = vat.loopWater >= vat.loopVolume;
            StaGoggles.stat(tooltip, "primary_loop", full ? ChatFormatting.GOLD : ChatFormatting.YELLOW,
                    full ? "primary_loop_flowing" : "primary_loop_filling", vat.loopFlowing,
                    StaGoggles.whole(vat.loopWater), StaGoggles.whole(vat.loopVolume));
            if (vat.loopFlow > 0.0D) {
                StaGoggles.stat(tooltip, "primary_flow", ChatFormatting.AQUA, "primary_flow_legs",
                        StaGoggles.whole(vat.loopFlow), StaGoggles.celsius(vat.temperature),
                        StaGoggles.celsius(vat.coldLegKelvin));
            } else {
                StaGoggles.note(tooltip, ChatFormatting.RED, "primary_loop_no_pump");
            }
        }
        if (vat.holdsWater() && vat.temperature >= getBoilingPoint() - 0.05D) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "boiling");
        }
        containedFluidTooltip(tooltip, isPlayerSneaking, vat.tank);
        return true;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && level.isClientSide) {
            CherenkovClient.dropReactor(worldPosition);
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (controller != null) {
            tag.put(KEY_CONTROLLER, NbtUtils.writeBlockPos(controller));
            tag.putInt(KEY_RADIUS, radius);
            tag.putInt(KEY_BEVEL, bevel);
            tag.putInt(KEY_HEIGHT, height);
            tag.putBoolean(KEY_CLOSED, closed);
        }
        tag.put(KEY_TANK, tank.writeToNBT(registries, new CompoundTag()));
        if (isController()) {
            tag.putDouble(KEY_TEMPERATURE, temperature);
            tag.putDouble(KEY_PRESSURE, pressure);
            tag.putInt(KEY_LOOP_WATER, loopWater);
            tag.putString(KEY_GLOW_MODE, glowMode.name());
            if (excursion > 0) {
                tag.putInt(KEY_EXCURSION, excursion);
                tag.putDouble(KEY_EXCURSION_PEAK, excursionPeak);
            }
            if (clientPacket) {
                tag.putInt(KEY_LOOP_VOLUME, loopVolume);
                tag.putInt(KEY_LOOP_FLOWING, loopFlowing);
                tag.putDouble(KEY_LOOP_FLOW, loopFlow);
                tag.putDouble(KEY_COLD_LEG, coldLegKelvin);
            }
            syncedPressure = pressure;
            syncedTemperature = temperature;
            if (clientPacket) {
                core.write(tag);
                if (glowMode != GlowMode.AUTO) {
                    CompoundTag shown = new CompoundTag();
                    glow.write(shown);
                    tag.put(KEY_GLOW, shown);
                }
                if (glow.active() && ignitedAt != Long.MIN_VALUE) {
                    tag.putLong(KEY_IGNITED, ignitedAt);
                }
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        SteelVatStructure.Shape before = getShape();
        controller = NbtUtils.readBlockPos(tag, KEY_CONTROLLER).orElse(null);
        radius = controller == null ? 0 : tag.getInt(KEY_RADIUS);
        bevel = controller == null ? 0 : tag.contains(KEY_BEVEL) ? tag.getInt(KEY_BEVEL) : radius;
        height = controller == null ? 0 : tag.getInt(KEY_HEIGHT);
        closed = controller != null && tag.getBoolean(KEY_CLOSED);
        tank.readFromNBT(registries, tag.getCompound(KEY_TANK));
        knownAmount = tank.getFluidAmount();
        SteelVatStructure.Shape shape = getShape();
        tank.setCapacity(isController() ? shape.interiorBlocks() * FluidTankBlockEntity.getCapacityMultiplier() : 0);
        temperature = tag.contains(KEY_TEMPERATURE) ? tag.getDouble(KEY_TEMPERATURE) : HeatTuning.AMBIENT_TEMPERATURE;
        syncedTemperature = temperature;
        pressure = tag.contains(KEY_PRESSURE) ? Mth.clamp(tag.getDouble(KEY_PRESSURE), HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.PRESSURISER_MAX_PRESSURE) : HeatTuning.AMBIENT_PRESSURE;
        loopWater = Math.max(0, tag.getInt(KEY_LOOP_WATER));
        glowMode = readGlowMode(tag.getString(KEY_GLOW_MODE));
        excursion = isController() ? Mth.clamp(tag.getInt(KEY_EXCURSION), 0, ReactorTuning.MELTDOWN_TICKS) : 0;
        excursionPeak = isController() ? tag.getDouble(KEY_EXCURSION_PEAK) : 0.0D;
        if (clientPacket) {
            loopVolume = tag.getInt(KEY_LOOP_VOLUME);
            loopFlowing = tag.getInt(KEY_LOOP_FLOWING);
            loopFlow = tag.getDouble(KEY_LOOP_FLOW);
            coldLegKelvin = tag.contains(KEY_COLD_LEG) ? tag.getDouble(KEY_COLD_LEG) : HeatTuning.AMBIENT_TEMPERATURE;
        }
        invalidateRenderBoundingBox();

        if (clientPacket) {
            core = ReactorCore.Snapshot.read(tag);
            glow = tag.contains(KEY_GLOW) ? ReactorCore.Snapshot.read(tag.getCompound(KEY_GLOW)) : core;
            ignitedAt = tag.contains(KEY_IGNITED) ? tag.getLong(KEY_IGNITED) : Long.MIN_VALUE;
            if (level != null && level.isClientSide) {
                if (isController() && glow.active()) {
                    CherenkovClient.trackReactor(worldPosition, shape, glow, ignitedAt);
                } else {
                    CherenkovClient.idleReactor(worldPosition);
                }
            }
        }
        if (clientPacket && level != null && !Objects.equals(before, shape)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 8);
        }
    }

    private static GlowMode readGlowMode(String name) {
        for (GlowMode mode : GlowMode.values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return GlowMode.AUTO;
    }

    private class PortHandler implements IFluidHandler {

        private final boolean input;

        PortHandler(boolean input) {
            this.input = input;
        }

        private IFluidHandler vatTank() {
            SteelVatBlockEntity vat = getControllerBE();
            return vat == null ? null : vat.tank;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler handler = vatTank();
            return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler handler = vatTank();
            return handler == null ? 0 : handler.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler handler = vatTank();
            return input && handler != null && handler.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler handler = vatTank();
            return input && handler != null ? handler.fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler handler = vatTank();
            return !input && handler != null ? handler.drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler handler = vatTank();
            return !input && handler != null ? handler.drain(maxDrain, action) : FluidStack.EMPTY;
        }
    }
}
