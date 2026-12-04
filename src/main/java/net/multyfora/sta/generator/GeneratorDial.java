package net.multyfora.sta.generator;

import com.google.common.collect.ImmutableList;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

public class GeneratorDial extends ScrollValueBehaviour {

    public static final int MAX = GeneratorTuning.MAX_MOTOR_RPM;
    public static final int DEFAULT = alternatorValue(MAX);

    private static final String CLOCKWISE = "⟳";
    private static final String ANTICLOCKWISE = "⟲";
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "icons");
    private static final String ALTERNATOR = "\uE000";
    private static final int ALTERNATOR_ROW = 2;

    public GeneratorDial(Component label, SmartBlockEntity be, ValueBoxTransform slot) {
        super(label, be, slot);
        between(-MAX, 2 * MAX);
        value = DEFAULT;
        withFormatter(GeneratorDial::shortText);
    }

    public static int alternatorValue(int resistance) {
        return MAX + Math.max(1, Math.min(MAX, resistance));
    }

    public static boolean isAlternator(int value) {
        return value == 0 || value > MAX;
    }

    public static double resistance(int value) {
        return value > MAX ? (value - MAX) / (double) MAX : 1.0D;
    }

    public static int speed(int value) {
        return isAlternator(value) ? 0 : value;
    }

    private static int percent(int value) {
        return (int) Math.round(resistance(value) * 100.0D);
    }

    private static String shortText(int value) {
        return isAlternator(value) ? percent(value) + "%" : String.valueOf(Math.abs(value));
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        ImmutableList<Component> rows = ImmutableList.of(
                Component.literal(CLOCKWISE).withStyle(ChatFormatting.BOLD),
                Component.literal(ANTICLOCKWISE).withStyle(ChatFormatting.BOLD),
                alternatorIcon());
        return new ValueSettingsBoard(label, MAX, 32, rows, new ValueSettingsFormatter(this::formatSettings));
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlHeld) {
        int chosen = Math.max(1, settings.value());
        if (!settings.equals(getValueSettings())) {
            playFeedbackSound(this);
        }
        setValue(switch (settings.row()) {
            case 0 -> -chosen;
            case 1 -> chosen;
            default -> alternatorValue(chosen);
        });
    }

    @Override
    public ValueSettings getValueSettings() {
        if (isAlternator(value)) {
            return new ValueSettings(ALTERNATOR_ROW, value == 0 ? MAX : value - MAX);
        }
        return new ValueSettings(value < 0 ? 0 : 1, Math.abs(value));
    }

    private static MutableComponent alternatorIcon() {
        return Component.literal(ALTERNATOR).withStyle(style -> style.withFont(ICONS));
    }

    public MutableComponent formatSettings(ValueSettings settings) {
        int chosen = Math.max(1, Math.abs(settings.value()));
        if (settings.row() == ALTERNATOR_ROW) {
            return CreateLang.number(Math.round(chosen * 100.0D / MAX)).text("%").add(alternatorIcon()).component();
        }
        return CreateLang.number(chosen)
                .add(CreateLang.text(settings.row() == 0 ? CLOCKWISE : ANTICLOCKWISE).style(ChatFormatting.BOLD))
                .component();
    }

    @Override
    public String getClipboardKey() {
        return "GeneratorDial";
    }
}
