package net.multyfora.sta.tank;

import java.util.List;
import java.util.Locale;

import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

@SuppressWarnings("unchecked")
public class ReinforcedTankBlockEntity extends FluidTankBlockEntity {

    private static final String KEY_PRESSURE = "Pressure";
    private static final String KEY_TEMPERATURE = "Temperature";
    private static final String KEY_HEATER = "Heater";
    private static final String KEY_BOIL_TICKS = "BoilTicks";
    private static final String KEY_COOLING = "Cooling";

    private double pressure = HeatTuning.AMBIENT_PRESSURE;
    private double temperature = HeatTuning.AMBIENT_TEMPERATURE;
    private int steamCooldown;
    private int heatScanCooldown = HeatTuning.TANK_HEAT_SCAN_INTERVAL;
    private int heaterStrength = BoilerHeater.NO_HEAT;
    private int boilTicks;
    private int boilDrainCooldown;
    private boolean cooling;
    private double syncedTemperature = Double.NaN;

    public ReinforcedTankBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.REINFORCED_TANK_ENTITY.get(), pos, state);
    }

    public ReinforcedTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SplittheAtom.REINFORCED_TANK_ENTITY.get(),
                (be, context) -> be.fluidCapability != null ? be.fluidCapability : be.getTankInventory());
    }

    @Override
    public void updateBoilerState() {
        boiler.clear();
        scanHeaters();
    }

    private void scanHeaters() {
        if (getLevel() == null) {
            return;
        }
        int best = BoilerHeater.NO_HEAT;
        int width = getWidth();
        BlockPos under = worldPosition.below();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos pos = under.offset(x, 0, z);
                best = Math.max(best,
                        Math.round(BoilerHeater.findHeat(getLevel(), pos, getLevel().getBlockState(pos))));
            }
        }
        ReinforcedTankBlockEntity vessel = vessel();
        if (best != vessel.heaterStrength) {
            vessel.heaterStrength = best;
            vessel.touch();
        }
    }

    public double getHeaterTarget() {
        return heaterTargetFor(vessel().heaterStrength);
    }

    public static double heaterTargetFor(int strength) {
        if (strength >= 2) {
            return HeatTuning.TANK_SUPERHEATED_TEMPERATURE;
        }
        if (strength == 1) {
            return HeatTuning.TANK_HEATED_TEMPERATURE;
        }
        if (strength == BoilerHeater.PASSIVE_HEAT) {
            return HeatTuning.TANK_PASSIVE_TEMPERATURE;
        }
        return 0.0D;
    }

    public boolean isHeated() {
        return getHeaterTarget() > 0.0D;
    }

    private void updateTemperature() {
        double target = getHeaterTarget();
        if (cooling) {
            target = HeatTuning.AMBIENT_TEMPERATURE;
        } else if (target <= 0.0D) {
            return;
        }

        double rate = cooling ? HeatTuning.TANK_COOLING_RATE : HeatTuning.TANK_HEATING_RATE;
        double gap = target - temperature;
        if (Math.abs(gap) < 1.0E-4D) {
            cooling = false;
            return;
        }
        temperature = Mth.clamp(temperature + Math.copySign(Math.min(Math.abs(gap), rate), gap),
                0.0D, HeatTuning.MAX_TEMPERATURE);
    }

    private void tickBoiling(ServerLevel level) {
        FluidTank tank = getTankInventory();
        double boilingPoint = getBoilingPoint();
        if (isEmpty() || temperature < boilingPoint) {
            boilTicks = 0;
            boilDrainCooldown = 0;
            return;
        }

        temperature = boilingPoint;
        boilTicks++;

        if (boilTicks <= HeatTuning.TANK_BOIL_ONSET_TICKS) {
            return;
        }

        if (++boilDrainCooldown >= HeatTuning.TANK_BOIL_DRAIN_INTERVAL) {
            boilDrainCooldown = 0;
            int chunk = Math.max(1, tank.getCapacity() * HeatTuning.TANK_BOIL_DRAIN_INTERVAL
                    / HeatTuning.BOIL_DURATION_TICKS);
            tank.drain(chunk, FluidAction.EXECUTE);
        }

        if (boilTicks >= HeatTuning.BOIL_DURATION_TICKS) {
            boilTicks = 0;
            boilDrainCooldown = 0;
            tank.drain(tank.getFluidAmount(), FluidAction.EXECUTE);
            cooling = true;
        }

        if (++steamCooldown < HeatTuning.TANK_STEAM_INTERVAL) {
            return;
        }
        steamCooldown = 0;
        puffSteam(level);
    }

    private void puffSteam(ServerLevel level) {
        int width = getWidth();
        double x = worldPosition.getX() + level.random.nextDouble() * width;
        double z = worldPosition.getZ() + level.random.nextDouble() * width;
        double y = worldPosition.getY() + getHeight();
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 1, 0.25D, 0.05D, 0.25D, 0.02D);
    }

    private void syncIfTemperatureMoved() {
        double rounded = Math.round(temperature / HeatTuning.TANK_SYNC_EPSILON) * HeatTuning.TANK_SYNC_EPSILON;
        if (Math.abs(rounded - syncedTemperature) < 1.0E-9D) {
            return;
        }
        syncedTemperature = rounded;
        notifyUpdate();
    }

    private ReinforcedTankBlockEntity vessel() {
        FluidTankBlockEntity controller = getControllerBE();
        return controller instanceof ReinforcedTankBlockEntity tank ? tank : this;
    }

    public double getPressure() {
        return vessel().pressure;
    }

    public void setPressure(double pressure) {
        ReinforcedTankBlockEntity vessel = vessel();
        vessel.pressure = Mth.clamp(pressure, HeatTuning.TANK_MIN_PRESSURE, HeatTuning.TANK_MAX_PRESSURE);
        vessel.touch();
    }

    public double getTemperature() {
        return vessel().temperature;
    }

    public void setTemperature(double temperature) {
        ReinforcedTankBlockEntity vessel = vessel();
        vessel.temperature = Mth.clamp(temperature, 0.0D, HeatTuning.MAX_TEMPERATURE);
        vessel.touch();
    }

    public double getBoilingPoint() {
        return WaterPhysics.boilingPointKelvin(getPressure());
    }

    public FluidTank getVesselTank() {
        return vessel().getTankInventory();
    }

    public boolean isBoiling() {
        return !isEmpty() && getTemperature() >= getBoilingPoint();
    }

    public boolean isEmpty() {
        return getVesselTank().getFluidAmount() <= 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(getLevel() instanceof ServerLevel level) || !isController()) {
            return;
        }

        if (--heatScanCooldown <= 0) {
            heatScanCooldown = HeatTuning.TANK_HEAT_SCAN_INTERVAL;
            scanHeaters();
        }

        updateTemperature();
        tickBoiling(level);
        syncIfTemperatureMoved();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        double boilingPoint = getBoilingPoint();
        double contents = getTemperature();
        ChatFormatting state = isBoiling() ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY;
        tooltip.add(Component.translatable("goggles.sta.tank_pressure", number(getPressure())).withStyle(state));
        tooltip.add(Component.translatable("goggles.sta.tank_temperature", number(contents),
                number(contents - WaterPhysics.ZERO_CELSIUS)).withStyle(state));
        tooltip.add(Component.translatable("goggles.sta.tank_boiling", number(boilingPoint),
                number(boilingPoint - WaterPhysics.ZERO_CELSIUS)).withStyle(state));
        return true;
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        ReinforcedTankBlockEntity vessel = vessel();
        compound.putDouble(KEY_PRESSURE, vessel.pressure);
        compound.putDouble(KEY_TEMPERATURE, vessel.temperature);
        compound.putInt(KEY_HEATER, vessel.heaterStrength);
        if (isController()) {
            compound.putInt(KEY_BOIL_TICKS, boilTicks);
            compound.putBoolean(KEY_COOLING, cooling);
        }
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        pressure = compound.contains(KEY_PRESSURE, Tag.TAG_DOUBLE)
                ? Mth.clamp(compound.getDouble(KEY_PRESSURE), HeatTuning.TANK_MIN_PRESSURE,
                        HeatTuning.TANK_MAX_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        temperature = compound.contains(KEY_TEMPERATURE, Tag.TAG_DOUBLE)
                ? Mth.clamp(compound.getDouble(KEY_TEMPERATURE), 0.0D, HeatTuning.MAX_TEMPERATURE)
                : HeatTuning.AMBIENT_TEMPERATURE;
        heaterStrength = compound.contains(KEY_HEATER, Tag.TAG_ANY_NUMERIC)
                ? compound.getInt(KEY_HEATER)
                : BoilerHeater.NO_HEAT;
        if (isController()) {
            boilTicks = compound.getInt(KEY_BOIL_TICKS);
            cooling = compound.getBoolean(KEY_COOLING);
        }
        boilDrainCooldown = 0;
        heatScanCooldown = 0;
        syncedTemperature = Double.NaN;
    }

    private void touch() {
        if (getLevel() == null) {
            return;
        }
        setChanged();
        notifyUpdate();
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
