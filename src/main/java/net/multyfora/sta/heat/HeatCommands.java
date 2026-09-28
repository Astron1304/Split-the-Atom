package net.multyfora.sta.heat;

import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class HeatCommands {
    private HeatCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sta")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("heat")
                        .then(Commands.argument("kelvin", DoubleArgumentType.doubleArg(-1_000_000.0D, 1_000_000.0D))
                                .executes(context -> heat(context, DoubleArgumentType.getDouble(context, "kelvin")))))
                .then(Commands.literal("goggles")
                        .executes(context -> setGoggles(context, null))
                        .then(Commands.literal("on").executes(context -> setGoggles(context, Boolean.TRUE)))
                        .then(Commands.literal("off").executes(context -> setGoggles(context, Boolean.FALSE)))));
    }
    private static int setGoggles(CommandContext<CommandSourceStack> context, Boolean enabled) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.goggles.players_only"));
            return 0;
        }

        boolean now = WaterHeatNetwork.setOverlayEnabled(player,
                enabled == null ? !WaterHeatNetwork.isOverlayEnabled(player) : enabled);
        Component message = now
                ? Component.translatable("commands.sta.goggles.enabled")
                : Component.translatable("commands.sta.goggles.disabled");
        context.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int heat(CommandContext<CommandSourceStack> context, double kelvin) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.heat.players_only"));
            return 0;
        }

        BlockPos target = LookTarget.findFluid(player);
        if (target == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.heat.no_target"));
            return 0;
        }

        ServerLevel level = player.serverLevel();
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.heat.searching"), false);

        WaterHeat.heat(level, target, kelvin, result -> {
            if (player.isRemoved()) {
                return;
            }
            switch (result) {
                case WaterHeat.HeatResult.Heated heated -> {
                    WaterBody body = heated.body();
                    if (heated.applied() <= 0.0D) {
                        player.sendSystemMessage(Component.translatable("commands.sta.heat.unchanged",
                                kelvin(body.getTemperature()), kelvin(body.getTemperatureCelsius()), body.getBlockCount()));
                    } else {
                        player.sendSystemMessage(Component.translatable("commands.sta.heat.heated",
                                kelvin(body.getTemperature()), kelvin(body.getTemperatureCelsius()), body.getBlockCount()));
                    }
                }
                case WaterHeat.HeatResult.Unheatable unheatable -> player.sendSystemMessage(
                        Component.translatable("commands.sta.heat.unheatable", unheatable.limit()));
                case WaterHeat.HeatResult.NoFluid noFluid -> player.sendSystemMessage(
                        Component.translatable("commands.sta.heat.no_fluid", noFluid.pos().toShortString()));
                case WaterHeat.HeatResult.Deferred deferred -> player.sendSystemMessage(
                        Component.translatable("commands.sta.heat.deferred", deferred.pos().toShortString()));
                case WaterHeat.HeatResult.Inspected ignored -> {
                }
            }
        });
        return 1;
    }

    private static String kelvin(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
