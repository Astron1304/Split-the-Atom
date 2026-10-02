package net.multyfora.sta;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class SteamDemoCommands {

    private SteamDemoCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> steamdemoNode() {
        return Commands.literal("steamdemo")
                .executes(context -> set(context, !SteamDemo.isEnabled()))
                .then(Commands.literal("on")
                        .executes(context -> set(context, true)))
                .then(Commands.literal("off")
                        .executes(context -> set(context, false)))
                .then(Commands.literal("pressure")
                        .then(Commands.argument("kpa",
                                DoubleArgumentType.doubleArg(0.0D, HeatTuning.TANK_MAX_PRESSURE))
                                .executes(SteamDemoCommands::pressure)))
                .build();
    }

    private static int set(CommandContext<CommandSourceStack> context, boolean requested) {
        boolean now = SteamDemo.setEnabled(requested);
        context.getSource().sendSuccess(
                () -> Component.translatable(
                        now ? "commands.sta.steamdemo.enabled" : "commands.sta.steamdemo.disabled"),
                false);
        return 1;
    }

    private static int pressure(CommandContext<CommandSourceStack> context) {
        double requested = DoubleArgumentType.getDouble(context, "kpa");
        SteamDemo.setPressureSetting(requested);
        double now = SteamDemo.getPressureSetting();
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.steamdemo.pressure",
                        Component.literal(String.format("%,.0f", now))),
                false);
        return 1;
    }
}
