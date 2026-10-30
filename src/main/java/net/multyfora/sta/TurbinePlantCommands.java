package net.multyfora.sta;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TurbinePlantCommands {

    private TurbinePlantCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> plantNode() {
        return Commands.literal("plant")
                .then(Commands.literal("starter")
                        .executes(context -> build(context, TurbinePlantDemo.Settings.starter())))
                .then(Commands.literal("endgame")
                        .executes(context -> build(context, TurbinePlantDemo.Settings.endgame())))
                .then(Commands.literal("cascade")
                        .executes(context -> build(context, TurbinePlantDemo.Settings.cascadeRig())))
                .then(Commands.literal("sealed")
                        .executes(context -> sealed(context, 3))
                        .then(Commands.argument("columns", IntegerArgumentType.integer(1, 9))
                                .executes(context -> sealed(context,
                                        IntegerArgumentType.getInteger(context, "columns")))))
                .then(Commands.literal("custom")
                        .then(Commands.argument("columns", IntegerArgumentType.integer(1, 9))
                                .then(Commands.argument("pump_rpm", IntegerArgumentType.integer(1, 256))
                                        .then(Commands.argument("big", BoolArgumentType.bool())
                                                .then(Commands.argument("stages",
                                                                IntegerArgumentType.integer(1, 4))
                                                        .executes(TurbinePlantCommands::custom))))))
                .then(Commands.literal("report")
                        .executes(TurbinePlantCommands::report))
                .build();
    }

    private static int build(CommandContext<CommandSourceStack> context, TurbinePlantDemo.Settings settings) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        TurbinePlantDemo.build(player.serverLevel(), player, settings);
        return 1;
    }

    private static int sealed(CommandContext<CommandSourceStack> context, int columns) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        TurbinePlantDemo.buildSealed(player.serverLevel(), player, columns);
        return 1;
    }

    private static int custom(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        TurbinePlantDemo.Settings settings = new TurbinePlantDemo.Settings(
                IntegerArgumentType.getInteger(context, "columns"),
                IntegerArgumentType.getInteger(context, "pump_rpm"),
                BoolArgumentType.getBool(context, "big"),
                IntegerArgumentType.getInteger(context, "stages"),
                false);
        TurbinePlantDemo.build(player.serverLevel(), player, settings);
        return 1;
    }

    private static int report(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        TurbinePlantDemo.reportNow(player.serverLevel(), player);
        return 1;
    }
}
