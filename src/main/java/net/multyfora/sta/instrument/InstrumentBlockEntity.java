package net.multyfora.sta.instrument;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class InstrumentBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    public static final String ALARMS = "alarms";
    public static final int HISTORY = 80;
    public static final int SAMPLE_TICKS = 10;

    private static final String KEY_TARGET = "TargetOffset";
    private static final String KEY_SELECTION = "Selection";

    private BlockPos targetOffset;
    private String selection = "";
    private int cooldown;
    private int comparator;

    private float needle;
    private float needleLast;
    private final float[] history = new float[HISTORY];
    private int historyCount;
    private int historyHead;
    private Channel historyChannel;
    private int sampleCooldown;

    public InstrumentBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public InstrumentType type() {
        return getBlockState().getBlock() instanceof InstrumentBlock block ? block.type() : InstrumentType.SCREEN;
    }

    public boolean linked() {
        return targetOffset != null;
    }

    @Nullable
    public SystemLinkBlockEntity link() {
        if (targetOffset == null || level == null) {
            return null;
        }
        BlockPos at = worldPosition.offset(targetOffset);
        if (!level.isLoaded(at)) {
            return null;
        }
        return level.getBlockEntity(at) instanceof SystemLinkBlockEntity link ? link : null;
    }

    @Nullable
    public SystemReading reading() {
        SystemLinkBlockEntity link = link();
        SystemReading reading = link == null ? null : link.reading();
        return type() == InstrumentType.LID_MONITOR ? LidPermit.of(reading) : reading;
    }

    public String selection() {
        return selection;
    }

    public void linkTo(BlockPos link, String shown) {
        targetOffset = link.subtract(worldPosition);
        selection = shown;
        setChanged();
        sendData();
    }

    @Nullable
    public Channel channel(SystemReading reading) {
        List<Channel> channels = reading.kind().channels();
        for (Channel channel : channels) {
            if (channel.id().equals(selection)) {
                return channel;
            }
        }
        if (type() == InstrumentType.SCREEN) {
            return null;
        }
        return channels.isEmpty() ? null : channels.get(0);
    }

    public boolean showsAlarms() {
        return ALARMS.equals(selection);
    }

    @Nullable
    public Alarm lampAlarm(SystemReading reading) {
        for (Alarm alarm : reading.kind().alarms()) {
            if (alarm.id().equals(selection)) {
                return alarm;
            }
        }
        return null;
    }

    public boolean lampActive(SystemReading reading) {
        Alarm alarm = lampAlarm(reading);
        return alarm == null ? reading.anyFault() : reading.active(alarm);
    }

    public Alarm.Lamp lampColour(SystemReading reading) {
        Alarm alarm = lampAlarm(reading);
        if (alarm != null) {
            return alarm.lamp();
        }
        Alarm worst = reading.worst();
        return worst != null && worst.lamp().fault() ? worst.lamp() : Alarm.Lamp.RED;
    }

    public int bank(SystemReading reading) {
        int banks = Math.max(1, (reading.kind().alarms().size() + InstrumentType.TILES - 1) / InstrumentType.TILES);
        try {
            return Math.floorMod(Integer.parseInt(selection), banks);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public List<Alarm> tiles(SystemReading reading) {
        List<Alarm> alarms = reading.kind().alarms();
        int from = bank(reading) * InstrumentType.TILES;
        return alarms.subList(Math.min(from, alarms.size()), Math.min(from + InstrumentType.TILES, alarms.size()));
    }

    private List<String> options(SystemReading reading) {
        List<String> options = new ArrayList<>();
        switch (type()) {
            case SCREEN -> {
                options.add("");
                options.add(ALARMS);
                reading.kind().channels().forEach(c -> options.add(c.id()));
            }
            case GAUGE, METER -> reading.kind().channels().forEach(c -> options.add(c.id()));
            case LAMP -> {
                options.add("");
                reading.kind().alarms().forEach(a -> options.add(a.id()));
            }
            case LID_MONITOR -> options.add("0");
            case ANNUNCIATOR -> {
                int banks = (reading.kind().alarms().size() + InstrumentType.TILES - 1) / InstrumentType.TILES;
                for (int i = 0; i < Math.max(1, banks); i++) {
                    options.add(Integer.toString(i));
                }
            }
        }
        return options;
    }

    public void cycle(Player player, int step) {
        SystemReading reading = reading();
        if (reading == null) {
            player.displayClientMessage(Component.translatable(linked() ? "sta.instrument.no_signal"
                    : "sta.instrument.unlinked").withStyle(ChatFormatting.RED), true);
            return;
        }
        List<String> options = options(reading);
        int at = Math.max(0, options.indexOf(currentOption(reading)));
        selection = options.get(Math.floorMod(at + step, options.size()));
        historyCount = 0;
        setChanged();
        sendData();
        player.displayClientMessage(Component.translatable("sta.instrument.showing", describe(reading))
                .withStyle(ChatFormatting.GOLD), true);
    }

    private String currentOption(SystemReading reading) {
        return switch (type()) {
            case GAUGE, METER -> {
                Channel channel = channel(reading);
                yield channel == null ? "" : channel.id();
            }
            case LAMP -> {
                Alarm alarm = lampAlarm(reading);
                yield alarm == null ? "" : alarm.id();
            }
            case ANNUNCIATOR, LID_MONITOR -> Integer.toString(bank(reading));
            case SCREEN -> showsAlarms() || channel(reading) != null ? selection : "";
        };
    }

    public Component describe(SystemReading reading) {
        return switch (type()) {
            case SCREEN -> {
                Channel channel = channel(reading);
                yield showsAlarms() ? Component.translatable("sta.instrument.mode.alarms")
                        : channel == null ? Component.translatable("sta.instrument.mode.overview") : channel.label();
            }
            case GAUGE, METER -> {
                Channel channel = channel(reading);
                yield channel == null ? Component.empty() : channel.label();
            }
            case LAMP -> {
                Alarm alarm = lampAlarm(reading);
                yield alarm == null ? Component.translatable("sta.instrument.mode.any_fault") : alarm.label();
            }
            case ANNUNCIATOR -> Component.translatable("sta.instrument.mode.bank", bank(reading) + 1);
            case LID_MONITOR -> Component.translatable("sta.instrument.mode.lid");
        };
    }

    public int comparatorLevel() {
        return comparator;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            clientTick();
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = SystemLinkBlockEntity.INTERVAL;
        SystemReading reading = reading();
        InstrumentType type = type();
        if (type.emitsLight()) {
            boolean lit = reading != null && switch (type) {
                case LAMP -> lampActive(reading);
                case LID_MONITOR -> reading.active(Alarm.LID_SAFE);
                default -> tiles(reading).stream().anyMatch(a -> a.lamp().fault() && reading.active(a));
            };
            BlockState state = getBlockState();
            if (state.getValue(InstrumentBlock.LIT) != lit) {
                level.setBlock(worldPosition, state.setValue(InstrumentBlock.LIT, lit), 3);
                level.updateNeighborsAt(worldPosition.relative(state.getValue(InstrumentBlock.FACING).getOpposite()),
                        state.getBlock());
            }
        }
        if (type.analog()) {
            Channel channel = reading == null ? null : channel(reading);
            int next = channel == null ? 0 : Math.round(reading.fraction(channel) * 15.0F);
            if (next != comparator) {
                comparator = next;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private void clientTick() {
        SystemReading reading = reading();
        Channel channel = reading == null ? null : channel(reading);
        float target = channel == null ? 0.0F : reading.fraction(channel);
        needleLast = needle;
        needle += (target - needle) * 0.18F;
        if (channel != historyChannel) {
            historyChannel = channel;
            historyCount = 0;
            sampleCooldown = 0;
        }
        if (channel != null && --sampleCooldown <= 0) {
            sampleCooldown = SAMPLE_TICKS;
            history[historyHead] = reading.value(channel);
            historyHead = (historyHead + 1) % HISTORY;
            historyCount = Math.min(HISTORY, historyCount + 1);
        }
    }

    public float needle(float partialTick) {
        return needleLast + (needle - needleLast) * partialTick;
    }

    public int historyCount() {
        return historyCount;
    }

    public float history(int ago) {
        return history[Math.floorMod(historyHead - 1 - ago, HISTORY)];
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (targetOffset != null) {
            tag.put(KEY_TARGET, NbtUtils.writeBlockPos(targetOffset));
        }
        tag.putString(KEY_SELECTION, selection);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        targetOffset = NbtUtils.readBlockPos(tag, KEY_TARGET).orElse(null);
        selection = tag.getString(KEY_SELECTION).toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        StaGoggles.header(tooltip, "instrument");
        SystemReading reading = reading();
        if (reading == null) {
            StaGoggles.note(tooltip, ChatFormatting.RED, linked() ? "instrument_no_signal" : "instrument_unlinked");
            return true;
        }
        StaGoggles.stat(tooltip, "system_link_system", reading.kind().title().copy().withStyle(ChatFormatting.AQUA));
        Channel channel = channel(reading);
        if (channel != null && type() != InstrumentType.LAMP && type() != InstrumentType.ANNUNCIATOR
                && type() != InstrumentType.LID_MONITOR) {
            StaGoggles.stat(tooltip, "instrument_reading",
                    channel.label().copy().append(": " + reading.format(channel)).withStyle(ChatFormatting.GOLD));
        } else {
            StaGoggles.stat(tooltip, "instrument_shows", describe(reading).copy().withStyle(ChatFormatting.GOLD));
        }
        return true;
    }
}
