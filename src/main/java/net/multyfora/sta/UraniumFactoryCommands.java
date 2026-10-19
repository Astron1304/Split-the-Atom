package net.multyfora.sta;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.centrifuge.UraniumFactoryDemo;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class UraniumFactoryCommands {

    private UraniumFactoryCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> factoryNode() {
        return Commands.literal("factory")
                .executes(context -> build(context, UraniumFactoryDemo.DEFAULT_STAGES))
                .then(Commands.argument("stages",
                                IntegerArgumentType.integer(UraniumFactoryDemo.MIN_STAGES, UraniumFactoryDemo.MAX_STAGES))
                        .executes(context -> build(context, IntegerArgumentType.getInteger(context, "stages"))))
                .build();
    }

    private static int build(CommandContext<CommandSourceStack> context, int stages) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.factory.players_only"));
            return 0;
        }
        UraniumFactoryDemo.build(player.serverLevel(), player, stages);
        return 1;
    }
}
