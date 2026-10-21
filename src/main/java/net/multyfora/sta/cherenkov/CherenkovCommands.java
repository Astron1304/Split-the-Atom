package net.multyfora.sta.cherenkov;

import java.util.OptionalInt;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class CherenkovCommands {

    private CherenkovCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> cherenkovNode() {
        return Commands.literal("cherenkov")
                .then(Commands.literal("start")
                        .executes(context -> start(context, context.getSource().getPosition(),
                                Float.NaN, CherenkovEffects.DEFAULT_DURATION_SECONDS))
                        .then(Commands.argument("pos", Vec3Argument.vec3())
                                .executes(context -> start(context, Vec3Argument.getVec3(context, "pos"),
                                        Float.NaN, CherenkovEffects.DEFAULT_DURATION_SECONDS))
                                .then(Commands.literal("auto")
                                        .executes(context -> start(context, Vec3Argument.getVec3(context, "pos"),
                                                Float.NaN, CherenkovEffects.DEFAULT_DURATION_SECONDS))
                                        .then(Commands.argument("duration", IntegerArgumentType.integer(
                                                        CherenkovEffects.MIN_DURATION_SECONDS,
                                                        CherenkovEffects.MAX_DURATION_SECONDS))
                                                .executes(context -> start(context,
                                                        Vec3Argument.getVec3(context, "pos"), Float.NaN,
                                                        IntegerArgumentType.getInteger(context, "duration")))))
                                .then(Commands.argument("scale", FloatArgumentType.floatArg(
                                                CherenkovEffects.MIN_SCALE, CherenkovEffects.MAX_SCALE))
                                        .executes(context -> start(context, Vec3Argument.getVec3(context, "pos"),
                                                FloatArgumentType.getFloat(context, "scale"),
                                                CherenkovEffects.DEFAULT_DURATION_SECONDS))
                                        .then(Commands.argument("duration", IntegerArgumentType.integer(
                                                        CherenkovEffects.MIN_DURATION_SECONDS,
                                                        CherenkovEffects.MAX_DURATION_SECONDS))
                                                .executes(context -> start(context,
                                                        Vec3Argument.getVec3(context, "pos"),
                                                        FloatArgumentType.getFloat(context, "scale"),
                                                        IntegerArgumentType.getInteger(context, "duration")))))))
                .then(Commands.literal("stop")
                        .then(Commands.literal("all")
                                .executes(CherenkovCommands::stopAll))
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(context -> stop(context, IntegerArgumentType.getInteger(context, "id")))))
                .then(Commands.literal("list")
                        .executes(CherenkovCommands::list))
                .build();
    }

    private static int start(CommandContext<CommandSourceStack> context, Vec3 pos, float scale, int seconds) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        OptionalInt id = CherenkovEffects.start(level, pos, scale, seconds * 20);
        if (id.isEmpty()) {
            source.sendFailure(Component.translatable("commands.sta.cherenkov.too_many", CherenkovEffects.MAX_ACTIVE));
            return 0;
        }
        CherenkovEffects.Effect effect = CherenkovEffects.active().stream()
                .filter(e -> e.id() == id.getAsInt()).findFirst().orElseThrow();
        String key = effect.vessel() == null ? "commands.sta.cherenkov.started" : "commands.sta.cherenkov.started_vessel";
        source.sendSuccess(() -> Component.translatable(key, id.getAsInt(),
                format(pos.x), format(pos.y), format(pos.z), format(effect.scale()), seconds), true);
        return id.getAsInt();
    }

    private static int stop(CommandContext<CommandSourceStack> context, int id) {
        CommandSourceStack source = context.getSource();
        if (!CherenkovEffects.stop(source.getServer(), id)) {
            source.sendFailure(Component.translatable("commands.sta.cherenkov.not_found", id));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.sta.cherenkov.stopped", id), true);
        return 1;
    }

    private static int stopAll(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int stopped = CherenkovEffects.stopAll(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.sta.cherenkov.stopped_all", stopped), true);
        return stopped;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (CherenkovEffects.active().isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.sta.cherenkov.list_empty"), false);
            return 0;
        }
        for (CherenkovEffects.Effect effect : CherenkovEffects.active()) {
            ServerLevel level = source.getServer().getLevel(effect.dimension());
            long left = level == null ? 0L : Math.max(0L, effect.endTick() - level.getGameTime()) / 20L;
            source.sendSuccess(() -> Component.translatable("commands.sta.cherenkov.list_entry", effect.id(),
                    effect.dimension().location().toString(), format(effect.pos().x), format(effect.pos().y),
                    format(effect.pos().z), format(effect.scale()), left), false);
        }
        return CherenkovEffects.active().size();
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
