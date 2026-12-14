package net.multyfora.sta.display;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;

import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.SystemReading;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class AlarmDisplaySource extends SystemSource {

    public enum Show {
        ACTIVE,
        FAULTS,
        WORST,
        PANEL
    }

    @Override
    protected List<List<Part>> lines(DisplayLinkContext context, Target target) {
        SystemReading reading = reading(context);
        if (reading == null) {
            return List.of(noSignal(target));
        }
        Show show = Readout.pick(Show.values(), context.sourceConfig().getInt("Show"));
        boolean lamps = context.sourceConfig().getInt("Colour") == 0;
        List<Alarm> alarms = alarms(context, reading);
        List<List<Part>> out = new ArrayList<>();
        if (show == Show.WORST) {
            Alarm worst = null;
            for (Alarm alarm : alarms) {
                if (reading.active(alarm) && (worst == null || alarm.lamp().ordinal() < worst.lamp().ordinal())) {
                    worst = alarm;
                }
            }
            out.add(worst == null ? clear(target, lamps) : line(worst, true, lamps, target, ""));
            return out;
        }
        for (Alarm alarm : alarms) {
            if (out.size() >= target.rows()) {
                break;
            }
            boolean active = reading.active(alarm);
            switch (show) {
                case ACTIVE -> {
                    if (active) {
                        out.add(line(alarm, true, lamps, target, ""));
                    }
                }
                case FAULTS -> {
                    if (active && alarm.lamp().fault()) {
                        out.add(line(alarm, true, lamps, target, ""));
                    }
                }
                default -> out.add(line(alarm, active, lamps, target, active ? "● " : "○ "));
            }
        }
        if (out.isEmpty()) {
            out.add(clear(target, lamps));
        }
        return out;
    }

    private static List<Part> line(Alarm alarm, boolean active, boolean lamps, Target target, String mark) {
        MutableComponent text = Component.literal(mark).append(alarm.label());
        int colour = !lamps ? Readout.NONE : active ? alarm.lamp().color() : Readout.GREY;
        return text(Readout.tint(text, colour), Kind.TEXT, target.columns());
    }

    private static List<Part> clear(Target target, boolean lamps) {
        return text(Readout.tint(Component.translatable("sta.display_source.all_clear"),
                lamps ? Readout.GREEN : Readout.NONE), Kind.TEXT, target.columns());
    }

    @Override
    protected String getTranslationKey() {
        return "system_alarms";
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
            boolean isFirstLine) {
        if (isFirstLine) {
            selection(builder, 0, 137, "Show", "show", Readout.options("show", Show.values()));
            return;
        }
        selection(builder, 0, 78, "Colour", "colour", Readout.options("alarm_colour", "lamp", "plain"));
    }
}
