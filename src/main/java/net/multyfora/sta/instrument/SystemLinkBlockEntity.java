package net.multyfora.sta.instrument;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class SystemLinkBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    public static final int INTERVAL = 10;

    public static final String KEY_READING = "Reading";

    private final SystemProbe.Memory memory = new SystemProbe.Memory();
    private SystemReading reading;
    private int cooldown;
    private long receivedAt = Long.MIN_VALUE;

    public SystemLinkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public BlockPos target() {
        return worldPosition.relative(getBlockState().getValue(SystemLinkBlock.FACING).getOpposite());
    }

    @Nullable
    public SystemReading reading() {
        return reading;
    }

    public long receivedAt() {
        return receivedAt;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = INTERVAL;
        SystemReading next = level.isLoaded(target()) ? SystemProbe.probe(level, target(), worldPosition, memory) : null;
        boolean changed = next == null ? reading != null : !next.sameAs(reading);
        reading = next;
        if (changed) {
            sendData();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket && reading != null) {
            tag.put(KEY_READING, reading.write());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket || tag.contains(KEY_READING, Tag.TAG_COMPOUND)) {
            reading = tag.contains(KEY_READING, Tag.TAG_COMPOUND) ? SystemReading.read(tag.getCompound(KEY_READING))
                    : null;
            if (level != null) {
                receivedAt = level.getGameTime();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        StaGoggles.header(tooltip, "system_link");
        if (reading == null) {
            StaGoggles.note(tooltip, ChatFormatting.RED, "system_link_no_system");
            return true;
        }
        StaGoggles.stat(tooltip, "system_link_system", reading.kind().title().copy().withStyle(ChatFormatting.AQUA));
        Alarm worst = reading.worst();
        if (worst != null) {
            ChatFormatting color = switch (worst.lamp()) {
                case RED -> ChatFormatting.RED;
                case AMBER -> ChatFormatting.GOLD;
                case GREEN -> ChatFormatting.GREEN;
            };
            StaGoggles.note(tooltip, color, "system_link_status", worst.label());
        }
        return true;
    }
}
