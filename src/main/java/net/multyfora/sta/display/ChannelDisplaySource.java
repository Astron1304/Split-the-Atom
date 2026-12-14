package net.multyfora.sta.display;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;

import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.InstrumentBlockEntity;
import net.multyfora.sta.instrument.SystemReading;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class ChannelDisplaySource extends SystemSource {

    public enum Style {
        VALUE(null, false),
        PERCENT(null, false),
        BAR(Bar.BLOCKS, false),
        BAR_VALUE(Bar.BLOCKS, true),
        SHADED(Bar.SHADED, true),
        FINE(Bar.FINE, false),
        TICKS(Bar.TICKS, true),
        PIPS(Bar.PIPS, false),
        SQUARES(Bar.SQUARES, false),
        SEGMENTS(Bar.SEGMENTS, true),
        NEEDLE(Bar.NEEDLE, false),
        NEEDLE_VALUE(Bar.NEEDLE, true);

        private final Bar bar;
        private final boolean value;

        Style(Bar bar, boolean value) {
            this.bar = bar;
            this.value = value;
        }
    }

    @Override
    protected List<List<Part>> lines(DisplayLinkContext context, Target target) {
        SystemReading reading = reading(context);
        if (reading == null) {
            return List.of(noSignal(target));
        }
        CompoundTag config = context.sourceConfig();
        Channel channel = channel(context, reading);
        if (channel == null) {
            return List.of();
        }
        Style style = Readout.pick(Style.values(), config.getInt("Style"));
        int colour = colour(Readout.pick(Colour.values(), config.getInt("Colour")), reading, channel);
        boolean named = config.getInt("Name") == 0;
        int nameChars = named ? Math.min(channel.shortLabel().getString().length() + 1, target.columns() / 2) : 0;
        List<Part> out = new ArrayList<>();
        if (nameChars > 0) {
            out.add(new Part(channel.shortLabel().copy().append(" "), Kind.TEXT, nameChars, false));
        }
        int chars = Math.max(1, target.columns() - nameChars);
        float fraction = reading.fraction(channel);
        if (style.bar != null) {
            out.addAll(bar(target, style.bar, fraction, chars, colour, style.value ? value(reading, channel) : null));
        } else {
            MutableComponent text = style == Style.PERCENT ? Component.literal(Readout.percent(fraction))
                    : value(reading, channel);
            out.add(new Part(Readout.tint(text, colour), Kind.NUMBER, chars, false));
        }
        return List.of(out);
    }

    @Nullable
    private static Channel channel(DisplayLinkContext context, SystemReading reading) {
        List<Channel> channels = reading.kind().channels();
        if (channels.isEmpty()) {
            return null;
        }
        int picked = context.sourceConfig().getInt("Channel");
        if (picked > 0 && picked <= channels.size()) {
            return channels.get(picked - 1);
        }
        InstrumentBlockEntity instrument = instrument(context);
        Channel shown = instrument == null ? null : instrument.channel(reading);
        return shown != null ? shown : channels.get(0);
    }

    @Override
    protected String getTranslationKey() {
        return "system_channel";
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
            boolean isFirstLine) {
        if (isFirstLine) {
            List<Component> channels = new ArrayList<>();
            channels.add(Component.translatable(instrument(context) != null ? "sta.display_source.channel.shown"
                    : "sta.display_source.channel.first"));
            SystemReading reading = reading(context);
            if (reading != null) {
                reading.kind().channels().forEach(channel -> channels.add(channel.label()));
            }
            selection(builder, 0, 100, "Channel", "channel", channels);
            selection(builder, 104, 33, "Name", "name", Readout.options("name", "show", "hide"));
            return;
        }
        selection(builder, 0, 78, "Style", "style", Readout.options("style", Style.values()));
        selection(builder, 82, 55, "Colour", "colour", Readout.options("colour", Colour.values()));
    }
}
