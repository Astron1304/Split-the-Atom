package net.multyfora.sta.pressuriser;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.pipe.ReinforcedFluidPipeBlockEntity;
import net.multyfora.sta.reactor.HeatPipeNetwork;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class PressuriserBlockEntity extends BlockEntity {

    private static final String KEY_PRESSURE = "Pressure";
    private static final String KEY_COOLDOWN = "Cooldown";

    private int cooldown = HeatTuning.PRESSURISER_INTERVAL;
    private double pressure = HeatTuning.AMBIENT_PRESSURE;

    public PressuriserBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.PRESSURISER_ENTITY.get(), pos, state);
    }

    public double getPressure() {
        return pressure;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = HeatTuning.PRESSURISER_INTERVAL;

        List<BlockPos> runs = touchingPipes();
        List<BlockPos> heatPipes = touchingHeatPipes();
        double before = pressure;
        if (runs.isEmpty() && heatPipes.isEmpty()) {
            pressure = HeatTuning.AMBIENT_PRESSURE;
        } else {
            pressure = Math.min(pressure + HeatTuning.PRESSURISER_GAIN, HeatTuning.PRESSURISER_MAX_PRESSURE);
            for (BlockPos neighbour : runs) {
                chargeRun(level, neighbour);
            }
            for (BlockPos vatPos : HeatPipeNetwork.trace(level, heatPipes).vats()) {
                if (level.getBlockEntity(vatPos) instanceof SteelVatBlockEntity vat) {
                    vat.charge(pressure);
                }
            }
            if (pressure > HeatTuning.PIPE_MAX_PRESSURE) {
                for (BlockPos neighbour : runs) {
                    burstOverRatedRun(level, neighbour);
                }
            }
        }
        if (pressure != before) {
            setChanged();
        }
    }

    private List<BlockPos> touchingPipes() {
        List<BlockPos> found = new ArrayList<>(Direction.values().length);
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(direction);
            if (PipePressure.carriesFluid(level, neighbour)) {
                found.add(neighbour.immutable());
            }
        }
        return found;
    }

    private List<BlockPos> touchingHeatPipes() {
        List<BlockPos> found = new ArrayList<>(Direction.values().length);
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(direction);
            if (HeatPipeNetwork.isHeatPipe(level, neighbour)) {
                found.add(neighbour.immutable());
            }
        }
        return found;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble(KEY_PRESSURE, pressure);
        tag.putInt(KEY_COOLDOWN, cooldown);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pressure = tag.contains(KEY_PRESSURE, Tag.TAG_DOUBLE)
                ? Mth.clamp(tag.getDouble(KEY_PRESSURE), HeatTuning.AMBIENT_PRESSURE,
                        HeatTuning.PRESSURISER_MAX_PRESSURE)
                : HeatTuning.AMBIENT_PRESSURE;
        cooldown = tag.contains(KEY_COOLDOWN, Tag.TAG_INT) ? tag.getInt(KEY_COOLDOWN)
                : HeatTuning.PRESSURISER_INTERVAL;
    }

    private void chargeRun(Level level, BlockPos origin) {
        for (BlockPos pipePos : PipePressure.run(level, origin, HeatTuning.PIPE_SCAN_BUDGET)) {
            if (level.getBlockEntity(pipePos) instanceof ReinforcedFluidPipeBlockEntity pipe) {
                if (pressure > pipe.getPressure()) {
                    pipe.setPressure(pressure);
                }
            }
        }
        for (ReinforcedTankBlockEntity vessel : PipePressure.vesselsInRun(level, origin,
                HeatTuning.PIPE_SCAN_BUDGET)) {
            if (pressure > vessel.getPressure()) {
                vessel.setPressure(pressure);
            }
        }
    }

    private void burstOverRatedRun(Level level, BlockPos origin) {
        for (BlockPos pipePos : PipePressure.run(level, origin, HeatTuning.PIPE_SCAN_BUDGET)) {
            BlockState state = level.getBlockState(pipePos);
            if (pressure > PipePressure.ratingFor(state)) {
                PipePressure.burst(level, pipePos, HeatTuning.PIPE_SCAN_BUDGET);
                return;
            }
        }
    }
}