package net.multyfora.sta.display;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.content.trains.display.FlapDisplayBlockEntity;
import com.simibubi.create.content.trains.display.FlapDisplayLayout;
import com.simibubi.create.content.trains.display.FlapDisplaySection;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public abstract class PartsSource extends DisplaySource {

    public enum Kind {
        TEXT("alphabet", false),
        NUMBER("numeric", false),
        BAR("pixel", true);

        private final String cycle;
        private final boolean wide;

        Kind(String cycle, boolean wide) {
            this.cycle = cycle;
            this.wide = wide;
        }
    }

    public record Part(MutableComponent text, Kind kind, int chars, boolean right) {
    }

    public record Target(int rows, int columns, boolean flap, boolean sign) {

        public int glyphs(int chars) {
            if (flap) {
                return Math.max(1, (int) (chars * FlapDisplaySection.MONOSPACE / FlapDisplaySection.WIDE_MONOSPACE));
            }
            return Math.max(1, sign ? chars * 6 / 9 : chars);
        }
    }

    protected abstract List<List<Part>> lines(DisplayLinkContext context, Target target);

    @Override
    public int getPassiveRefreshTicks() {
        return 20;
    }

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        List<List<Part>> lines = lines(context, target(context, stats.maxRows(), stats.maxColumns()));
        if (lines.isEmpty()) {
            return EMPTY;
        }
        List<MutableComponent> out = new ArrayList<>();
        for (List<Part> line : lines) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < line.size(); i++) {
                if (i > 0 && !endsWithSpace(line.get(i - 1))) {
                    joined.append(" ");
                }
                joined.append(line.get(i).text());
            }
            out.add(joined);
        }
        return out;
    }

    @Override
    public List<List<MutableComponent>> provideFlapDisplayText(DisplayLinkContext context, DisplayTargetStats stats) {
        List<List<Part>> lines = lines(context, target(context, stats.maxRows(), stats.maxColumns()));
        if (lines.isEmpty()) {
            return List.of(List.of(EMPTY_LINE));
        }
        return lines.stream().map(line -> line.stream().map(Part::text).toList()).toList();
    }

    @Override
    public void loadFlapDisplayLayout(DisplayLinkContext context, FlapDisplayBlockEntity flapDisplay,
            FlapDisplayLayout layout, int lineIndex) {
        int columns = flapDisplay.getMaxCharCount();
        List<List<Part>> lines = lines(context, new Target(flapDisplay.ySize * 2, columns, true, false));
        if (lineIndex >= lines.size() || lines.get(lineIndex).isEmpty()) {
            if (!layout.isLayout("Default")) {
                layout.loadDefault(columns);
            }
            return;
        }
        List<Part> line = lines.get(lineIndex);
        StringBuilder key = new StringBuilder("sta");
        for (Part part : line) {
            key.append('_').append(part.kind().ordinal()).append(part.right() ? 'r' : 'l').append(part.chars());
        }
        if (layout.isLayout(key.toString())) {
            return;
        }
        List<FlapDisplaySection> sections = new ArrayList<>();
        for (Part part : line) {
            FlapDisplaySection section = new FlapDisplaySection(part.chars() * FlapDisplaySection.MONOSPACE,
                    part.kind().cycle, false, false);
            if (part.kind().wide) {
                section.wideFlaps();
            }
            if (part.right()) {
                section.rightAligned();
            }
            sections.add(section);
        }
        layout.configure(key.toString(), sections);
    }

    protected static Target target(DisplayLinkContext context, int rows, int columns) {
        BlockEntity be = context.getTargetBlockEntity();
        return new Target(Math.max(1, rows), Math.max(1, columns), be instanceof FlapDisplayBlockEntity,
                be instanceof SignBlockEntity);
    }

    protected static List<Part> labelled(DisplayLinkContext context, Target target, Body body) {
        String label = context.sourceConfig().getString("Label");
        int labelChars = label.isEmpty() ? 0 : Math.min(label.length() + 1, target.columns() - 1);
        List<Part> parts = body.build(Math.max(1, target.columns() - labelChars));
        if (parts.isEmpty() || labelChars <= 0) {
            return parts;
        }
        List<Part> out = new ArrayList<>();
        out.add(new Part(Component.literal(label + " "), Kind.TEXT, labelChars, false));
        out.addAll(parts);
        return out;
    }

    public interface Body {
        List<Part> build(int chars);
    }

    protected static List<Part> text(MutableComponent text, Kind kind, int chars) {
        return List.of(new Part(text, kind, chars, false));
    }

    protected static List<Part> bar(Target target, Bar bar, float fraction, int chars, int colour,
            MutableComponent value) {
        int valueChars = value == null ? 0 : Math.min(Math.max(5, (value.getString().length() + 3) / 3 * 3), chars - 2);
        if (valueChars <= 0) {
            return List.of(new Part(Readout.tint(Component.literal(bar.draw(fraction, target.glyphs(chars))), colour),
                    Kind.BAR, chars, false));
        }
        int barChars = chars - valueChars;
        return List.of(
                new Part(Readout.tint(Component.literal(bar.draw(fraction, target.glyphs(barChars))), colour),
                        Kind.BAR, barChars, false),
                new Part(Readout.tint(value, colour), Kind.NUMBER, valueChars, true));
    }

    private static boolean endsWithSpace(Part part) {
        String s = part.text().getString();
        return !s.isEmpty() && s.charAt(s.length() - 1) == ' ';
    }

    @OnlyIn(Dist.CLIENT)
    protected static void selection(ModularGuiLineBuilder builder, int x, int width, String key, String title,
            List<Component> options) {
        builder.addSelectionScrollInput(x, width, (si, l) ->
                si.forOptions(options).titled(Component.translatable("sta.display_source." + title).copy()), key);
    }
}
