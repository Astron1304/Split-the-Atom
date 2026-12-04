package net.multyfora.sta.nuke;

import java.util.Locale;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

public final class NukeCommands {

    public static final float DEFAULT_POWER = 15.0F;

    private NukeCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> nukeNode() {
        return Commands.literal("nuke")
                .then(Commands.literal("clear")
                        .executes(NukeCommands::clear))
                .then(Commands.literal("age")
                        .then(Commands.argument("seconds", FloatArgumentType.floatArg(0.0F))
                                .executes(NukeCommands::age)))
                .then(Commands.argument("pos", Vec3Argument.vec3())
                        .executes(context -> detonate(context, DEFAULT_POWER, false))
                        .then(Commands.argument("power", FloatArgumentType.floatArg(NukeScale.MIN_POWER,
                                        NukeScale.MAX_POWER))
                                .executes(context -> detonate(context,
                                        FloatArgumentType.getFloat(context, "power"), false))
                                .then(Commands.argument("destroyBlocks", BoolArgumentType.bool())
                                        .executes(context -> detonate(context,
                                                FloatArgumentType.getFloat(context, "power"),
                                                BoolArgumentType.getBool(context, "destroyBlocks"))))))
                .build();
    }

    private static int detonate(CommandContext<CommandSourceStack> context, float power, boolean destroyBlocks) {
        CommandSourceStack source = context.getSource();
        Vec3 pos = Vec3Argument.getVec3(context, "pos");
        NukeEffects.Detonation detonation = NukeEffects.detonate(source.getLevel(), pos, power, destroyBlocks);
        if (detonation == null) {
            source.sendFailure(Component.translatable("commands.sta.nuke.too_many", NukeEffects.MAX_ACTIVE));
            return 0;
        }
        String key = destroyBlocks ? "commands.sta.nuke.detonated_destructive" : "commands.sta.nuke.detonated";
        source.sendSuccess(() -> Component.translatable(key, format(detonation.power()),
                format(pos.x), format(pos.y), format(pos.z)), true);
        return detonation.id();
    }

    private static int clear(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int cleared = NukeEffects.clearAll(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.sta.nuke.cleared", cleared), true);
        return cleared;
    }

    private static int age(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        float seconds = FloatArgumentType.getFloat(context, "seconds");
        int count = NukeEffects.setAge(source.getServer(), seconds);
        source.sendSuccess(() -> Component.literal("Set " + count + " detonation(s) to " + format(seconds) + " s"), true);
        return count;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
