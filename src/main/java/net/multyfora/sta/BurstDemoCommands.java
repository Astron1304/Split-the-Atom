package net.multyfora.sta;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class BurstDemoCommands {

    private BurstDemoCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> burstdemoNode() {
        return Commands.literal("burstdemo")
                .executes(context -> set(context, !BurstDemo.isEnabled()))
                .then(Commands.literal("on")
                        .executes(context -> set(context, true)))
                .then(Commands.literal("off")
                        .executes(context -> set(context, false)))
                .build();
    }

    private static int set(CommandContext<CommandSourceStack> context, boolean requested) {
        boolean now = BurstDemo.setEnabled(requested);
        context.getSource().sendSuccess(
                () -> Component.translatable(
                        now ? "commands.sta.burstdemo.enabled" : "commands.sta.burstdemo.disabled"),
                false);
        return 1;
    }
}
