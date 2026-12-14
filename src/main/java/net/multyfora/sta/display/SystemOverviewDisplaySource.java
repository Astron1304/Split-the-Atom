package net.multyfora.sta.display;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;

import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.SystemReading;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class SystemOverviewDisplaySource extends SystemSource {

    public enum Layout {
        READINGS,
        BARS,
        BARS_VALUES,
        HEADED
    }

    @Override
    protected List<List<Part>> lines(DisplayLinkContext context, Target target) {
        SystemReading reading = reading(context);
        if (reading == null) {
            return List.of(noSignal(target));
        }
        Layout layout = Readout.pick(Layout.values(), context.sourceConfig().getInt("Layout"));
        Colour colouring = Readout.pick(Colour.values(), context.sourceConfig().getInt("Colour"));
        List<Channel> channels = reading.kind().channels();
        List<List<Part>> out = new ArrayList<>();
        if (layout == Layout.HEADED) {
            out.add(header(reading, target));
        }
        int labelChars = 0;
        for (Channel channel : channels) {
            labelChars = Math.max(labelChars, channel.shortLabel().getString().length() + 1);
        }
        labelChars = Math.min(labelChars, Math.max(1, target.columns() / 2));
        int rest = Math.max(1, target.columns() - labelChars);
        for (Channel channel : channels) {
            if (out.size() >= target.rows()) {
                break;
            }
            int colour = colour(colouring, reading, channel);
            List<Part> line = new ArrayList<>();
            line.add(new Part(channel.shortLabel().copy().append(" "), Kind.TEXT, labelChars, false));
            switch (layout) {
                case BARS -> line.addAll(bar(target, Bar.BLOCKS, reading.fraction(channel), rest, colour, null));
                case BARS_VALUES -> line.addAll(bar(target, Bar.SHADED, reading.fraction(channel), rest, colour,
                        value(reading, channel)));
                default -> line.add(new Part(Readout.tint(value(reading, channel), colour), Kind.NUMBER, rest, true));
            }
            out.add(line);
        }
        return out;
    }

    private static List<Part> header(SystemReading reading, Target target) {
        MutableComponent title = reading.kind().title().copy();
        int titleChars = Math.min(title.getString().length() + 1, target.columns());
        int rest = target.columns() - titleChars;
        Alarm worst = reading.worst();
        if (worst == null || rest < 2) {
            return List.of(new Part(title, Kind.TEXT, target.columns(), false));
        }
        return List.of(new Part(title.append(" "), Kind.TEXT, titleChars, false),
                new Part(worst.label().copy().withColor(worst.lamp().color()), Kind.TEXT, rest, true));
    }

    @Override
    protected String getTranslationKey() {
        return "system_overview";
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
            boolean isFirstLine) {
        if (isFirstLine) {
            selection(builder, 0, 137, "Layout", "layout", Readout.options("layout", Layout.values()));
            return;
        }
        selection(builder, 0, 78, "Colour", "colour", Readout.options("colour", Colour.values()));
    }
}
