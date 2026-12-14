package net.multyfora.sta.display;

import java.util.List;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import com.simibubi.create.foundation.utility.CreateLang;
import com.google.common.collect.ImmutableList;

import net.multyfora.sta.accumulator.AccumulatorBlockEntity;
import net.multyfora.sta.instrument.Unit;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public class AccumulatorDisplaySource extends PartsSource {

    private static final String KEY_ENERGY = "StaEnergy";
    private static final String KEY_TICK = "StaTick";
    private static final String KEY_FLOW = "StaFlow";

    public enum Style {
        PERCENT(null, false),
        PRECISE(null, false),
        STORED(null, false),
        STORED_OF(null, false),
        FLOW(null, false),
        TIME(null, false),
        STATUS(null, false),
        TREND(null, false),
        BAR(Bar.BLOCKS, false),
        BAR_PERCENT(Bar.BLOCKS, true),
        SHADED(Bar.SHADED, true),
        FINE(Bar.FINE, false),
        TICKS(Bar.TICKS, true),
        PIPS(Bar.PIPS, false),
        SQUARES(Bar.SQUARES, false),
        SEGMENTS(Bar.SEGMENTS, true),
        BATTERY(Bar.BATTERY, true);

        private final Bar bar;
        private final boolean value;

        Style(Bar bar, boolean value) {
            this.bar = bar;
            this.value = value;
        }
    }

    public enum Colour {
        PLAIN,
        LEVEL,
        FLOW
    }

    private record State(long energy, long capacity, double flow) {

        float fraction() {
            return capacity <= 0 ? 0.0F : (float) ((double) energy / capacity);
        }

        boolean full() {
            return energy >= capacity;
        }

        boolean empty() {
            return energy <= 0;
        }

        boolean charging() {
            return flow > 0.5D && !full();
        }

        boolean discharging() {
            return flow < -0.5D && !empty();
        }
    }

    @Override
    public void transferData(DisplayLinkContext context, DisplayTarget activeTarget, int line) {
        AccumulatorBlockEntity head = head(context);
        CompoundTag config = context.sourceConfig();
        if (head != null) {
            long now = context.level().getGameTime();
            long energy = head.energy();
            if (config.contains(KEY_TICK)) {
                long dt = now - config.getLong(KEY_TICK);
                if (dt > 0) {
                    config.putDouble(KEY_FLOW, (energy - config.getLong(KEY_ENERGY)) / (double) dt);
                }
            }
            if (!config.contains(KEY_TICK) || now != config.getLong(KEY_TICK)) {
                config.putLong(KEY_TICK, now);
                config.putLong(KEY_ENERGY, energy);
            }
        }
        super.transferData(context, activeTarget, line);
    }

    @Override
    protected List<List<Part>> lines(DisplayLinkContext context, Target target) {
        AccumulatorBlockEntity head = head(context);
        if (head == null) {
            return List.of();
        }
        State state = new State(head.energy(), head.capacity(), context.sourceConfig().getDouble(KEY_FLOW));
        Style style = Readout.pick(Style.values(), context.sourceConfig().getInt("Style"));
        int colour = colour(Readout.pick(Colour.values(), context.sourceConfig().getInt("Colour")), state);
        return List.of(labelled(context, target, chars -> body(style, state, colour, target, chars)));
    }

    private static List<Part> body(Style style, State state, int colour, Target target, int chars) {
        float fraction = state.fraction();
        if (style.bar != null) {
            return bar(target, style.bar, fraction, chars, colour,
                    style.value ? Component.literal(Readout.percent(fraction)) : null);
        }
        return switch (style) {
            case PERCENT -> number(Readout.percent(fraction), colour, chars);
            case PRECISE -> number(Readout.precise(fraction), colour, chars);
            case STORED -> number(Unit.FE.format(state.energy()), colour, chars);
            case STORED_OF -> number(Unit.FE.scale(state.energy()) + "/" + Unit.FE.format(state.capacity()),
                    colour, chars);
            case FLOW -> number((state.flow() > 0.5D ? "+" : "") + Unit.FE_PER_TICK.format((float) state.flow()),
                    colour, chars);
            case TIME -> text(Readout.tint(time(state), colour), Kind.TEXT, chars);
            case STATUS -> text(Readout.tint(status(state), colour), Kind.TEXT, chars);
            case TREND -> number((state.charging() ? "▲ " : state.discharging() ? "▼ " : "■ ")
                    + Readout.percent(fraction), colour, chars);
            default -> List.of();
        };
    }

    private static List<Part> number(String value, int colour, int chars) {
        return text(Readout.tint(Component.literal(value), colour), Kind.NUMBER, chars);
    }

    private static MutableComponent status(State state) {
        if (state.full()) {
            return Component.translatable("sta.alarm.full");
        }
        if (state.empty()) {
            return Component.translatable("sta.alarm.empty");
        }
        if (state.charging()) {
            return Component.translatable("sta.alarm.charging");
        }
        if (state.discharging()) {
            return Component.translatable("sta.alarm.discharging");
        }
        return Component.translatable("sta.display_source.idle");
    }

    private static MutableComponent time(State state) {
        if (state.charging()) {
            return Component.translatable("sta.display_source.full_in",
                    Readout.duration((state.capacity() - state.energy()) / state.flow()));
        }
        if (state.discharging()) {
            return Component.translatable("sta.display_source.empty_in",
                    Readout.duration(state.energy() / -state.flow()));
        }
        return status(state);
    }

    private static int colour(Colour mode, State state) {
        return switch (mode) {
            case PLAIN -> Readout.NONE;
            case LEVEL -> Readout.level(state.fraction());
            case FLOW -> state.charging() ? Readout.GREEN : state.discharging() ? Readout.AMBER
                    : state.empty() ? Readout.RED : Readout.NONE;
        };
    }

    private static AccumulatorBlockEntity head(DisplayLinkContext context) {
        return context.getSourceBlockEntity() instanceof AccumulatorBlockEntity be ? be.getControllerBE() : null;
    }

    @Override
    protected String getTranslationKey() {
        return "accumulator_charge";
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
            boolean isFirstLine) {
        if (isFirstLine) {
            builder.addTextInput(0, 137, (e, t) -> {
                e.setValue("");
                t.withTooltip(ImmutableList.of(CreateLang.translateDirect("display_source.label")
                        .withStyle(s -> s.withColor(0x5391E1)),
                        CreateLang.translateDirect("gui.schedule.lmb_edit")
                                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)));
            }, "Label");
            return;
        }
        selection(builder, 0, 78, "Style", "style", Readout.options("style", Style.values()));
        selection(builder, 82, 55, "Colour", "colour", Readout.options("colour", Colour.values()));
    }
}
