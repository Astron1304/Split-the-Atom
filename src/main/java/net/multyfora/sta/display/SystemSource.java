package net.multyfora.sta.display;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;

import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.InstrumentBlockEntity;
import net.multyfora.sta.instrument.SystemLinkBlockEntity;
import net.multyfora.sta.instrument.SystemReading;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

public abstract class SystemSource extends PartsSource {

    public enum Colour {
        PLAIN,
        ALARM,
        LEVEL,
        HEAT
    }

    @Nullable
    protected static SystemReading reading(@Nullable BlockEntity be) {
        if (be instanceof SystemLinkBlockEntity link) {
            return link.reading();
        }
        if (be instanceof InstrumentBlockEntity instrument) {
            return instrument.reading();
        }
        return null;
    }

    @Nullable
    protected static SystemReading reading(DisplayLinkContext context) {
        return reading(context.getSourceBlockEntity());
    }

    @Nullable
    protected static InstrumentBlockEntity instrument(DisplayLinkContext context) {
        return context.getSourceBlockEntity() instanceof InstrumentBlockEntity instrument ? instrument : null;
    }

    protected static List<Part> noSignal(Target target) {
        return text(Readout.tint(Component.translatable("sta.display_source.no_signal"), Readout.RED), Kind.TEXT,
                target.columns());
    }

    protected static List<Alarm> alarms(DisplayLinkContext context, SystemReading reading) {
        InstrumentBlockEntity instrument = instrument(context);
        if (instrument != null) {
            switch (instrument.type()) {
                case LAMP -> {
                    Alarm alarm = instrument.lampAlarm(reading);
                    if (alarm != null) {
                        return List.of(alarm);
                    }
                }
                case ANNUNCIATOR, LID_MONITOR -> {
                    return instrument.tiles(reading);
                }
                default -> {
                }
            }
        }
        return reading.kind().alarms();
    }

    protected static int colour(Colour mode, SystemReading reading, Channel channel) {
        return switch (mode) {
            case PLAIN -> Readout.NONE;
            case ALARM -> {
                Alarm worst = reading.worst();
                yield worst == null ? Readout.NONE : worst.lamp().color();
            }
            case LEVEL -> Readout.level(reading.fraction(channel));
            case HEAT -> Readout.heat(reading.fraction(channel));
        };
    }

    protected static MutableComponent value(SystemReading reading, Channel channel) {
        return Component.literal(reading.format(channel));
    }
}
