package net.multyfora.sta.turbine;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaNbt;
import net.multyfora.sta.StaSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class TurbineGeneratorBlockEntity extends GeneratingKineticBlockEntity implements TurbineComponent {

    private static final String KEY_ROTOR = "Rotor";
    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_SIZE = "Size";
    private static final String KEY_GENERATED = "Generated";

    private final TurbineRotor rotor = new TurbineRotor();
    @Nullable
    private BlockPos controller;
    @Nullable
    private TurbineSize size;
    private float generatedSpeed;
    private float offeredCapacity;
    private double reportedKw;
    private long reportedAt = Long.MIN_VALUE;
    private int kineticCooldown;
    private int speedCooldown;
    private int soundCooldown;

    public TurbineGeneratorBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.TURBINE_GENERATOR_ENTITY.get(), pos, state);
    }

    public TurbineGeneratorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public TurbineRotor rotor() {
        return rotor;
    }

    public static int rotationSense(Direction flow) {
        return -flow.getAxisDirection().getStep();
    }

    public void reportShaftPower(double kilowatts) {
        reportedKw = Math.max(0.0D, kilowatts);
        reportedAt = level == null ? 0L : level.getGameTime();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            tickSound();
            return;
        }

        boolean fed = size != null && level.getGameTime() - reportedAt <= TurbineTuning.POWER_REPORT_TIMEOUT;
        TurbineSize rated = size == null ? TurbineSize.COMPACT : size;
        rotor.tick(rated, fed ? reportedKw : 0.0D);
        if (size == null && rotor.rpm() <= 0.0D) {
            rotor.stop();
        }

        if (--kineticCooldown > 0) {
            return;
        }
        kineticCooldown = TurbineTuning.KINETIC_UPDATE_INTERVAL;
        speedCooldown -= TurbineTuning.KINETIC_UPDATE_INTERVAL;
        float speed = rotor.networkRpm() * rotationSense(getBlockState().getValue(TurbinePartBlock.FACING));
        if (speed != generatedSpeed && speedCooldown <= 0) {
            speedCooldown = TurbineTuning.SPEED_UPDATE_INTERVAL;
            generatedSpeed = speed;
            offeredCapacity = capacityFor(speed);
            updateGeneratedRotation();
        } else if (generatedSpeed != 0.0F && hasNetwork() && capacityChanged()) {
            offeredCapacity = capacityFor(generatedSpeed);
            KineticNetwork network = getOrCreateNetwork();
            network.updateCapacityFor(this, calculateAddedStressCapacity());
            network.updateStress();
        }
        setChanged();
    }

    private boolean capacityChanged() {
        float next = capacityFor(generatedSpeed);
        float base = Math.max(1.0F, offeredCapacity);
        return Math.abs(next - offeredCapacity) / base > TurbineTuning.CAPACITY_UPDATE_FRACTION
                || next == 0.0F && offeredCapacity != 0.0F;
    }

    private float capacityFor(float speed) {
        if (speed == 0.0F) {
            return 0.0F;
        }
        return (float) (rotor.stressUnits() / Math.abs(speed));
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = offeredCapacity;
        return offeredCapacity;
    }

    private void tickSound() {
        float speed = Math.abs(getSpeed());
        if (speed <= 0.0F || --soundCooldown > 0) {
            return;
        }
        soundCooldown = TurbineTuning.RUN_SOUND_INTERVAL;
        float load = Math.min(1.0F, speed / 128.0F);
        level.playLocalSound(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D,
                StaSounds.TURBINE_RUN.get(), SoundSource.BLOCKS, 0.25F + 0.5F * load, 0.6F + 0.6F * load, false);
    }

    @Override
    public void joinTurbine(BlockPos controller) {
        this.controller = controller;
        if (level != null && level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest) {
            size = chest.size();
        }
        setChanged();
    }

    @Override
    public void leaveTurbine() {
        controller = null;
        size = null;
        reportedKw = 0.0D;
        setChanged();
    }

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return controller;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = controller != null && level != null
                && level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest
                && chest.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return super.addToGoggleTooltip(tooltip, isPlayerSneaking) || added;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put(KEY_ROTOR, rotor.write());
        tag.putFloat(KEY_GENERATED, generatedSpeed);
        if (controller != null) {
            StaNbt.putRelative(tag, KEY_CONTROLLER, worldPosition, controller);
        }
        if (size != null) {
            tag.put(KEY_SIZE, size.write());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        rotor.read(tag.getCompound(KEY_ROTOR));
        generatedSpeed = tag.getFloat(KEY_GENERATED);
        controller = StaNbt.getRelative(tag, KEY_CONTROLLER, worldPosition);
        size = tag.contains(KEY_SIZE) ? TurbineSize.read(tag.getCompound(KEY_SIZE)) : null;
        offeredCapacity = capacityFor(generatedSpeed);
    }
}
