package net.multyfora.sta.pipe;

import java.util.Locale;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class PipeCommands {

    private static final double REACH = 64.0D;

    private PipeCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> pipeNode() {
        return Commands.literal("pipe")
                .then(Commands.literal("info")
                        .executes(PipeCommands::info))
                .then(Commands.literal("temperature")
                        .then(Commands.argument("kelvin", DoubleArgumentType.doubleArg(0.0D, 100_000.0D))
                                .executes(context -> setTemperature(context,
                                        DoubleArgumentType.getDouble(context, "kelvin")))))
                .build();
    }

    private static int setTemperature(CommandContext<CommandSourceStack> context, double kelvin) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        BlockPos pos = lookedAt(player);
        if (pos == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.pipe.no_pipe"));
            return 0;
        }

        var level = player.serverLevel();
        int heated = 0;
        for (BlockPos runPos : PipePressure.run(level, pos, HeatTuning.PIPE_SCAN_BUDGET)) {
            if (level.getBlockEntity(runPos) instanceof ReinforcedFluidPipeBlockEntity pipe) {
                pipe.setTemperature(kelvin);
                heated++;
            }
        }
        int count = heated;

        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.pipe.temperature_set", number(kelvin), count), false);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        BlockPos pos = lookedAt(player);
        if (pos == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.pipe.no_pipe"));
            return 0;
        }

        BlockState state = player.serverLevel().getBlockState(pos);
        var level = player.serverLevel();
        double rating = PipePressure.ratingFor(state);
        double pressure;
        double temperature;
        if (level.getBlockEntity(pos) instanceof ReinforcedFluidPipeBlockEntity pipe) {
            pressure = pipe.getPressure();
            temperature = pipe.getTemperature();
        } else {
            PipePressure.Reading reading = PipePressure.scan(level, pos, HeatTuning.PIPE_SCAN_BUDGET);
            pressure = reading.pressure();
            temperature = reading.temperature();
        }

        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.pipe.info",
                number(pressure), number(temperature),
                number(temperature - WaterPhysics.ZERO_CELSIUS), number(rating),
                number(HeatTuning.PIPE_MAX_PRESSURE))
                .withStyle(pressure > rating ? ChatFormatting.GOLD : ChatFormatting.GRAY), false);
        return 1;
    }

    private static BlockPos lookedAt(ServerPlayer player) {
        if (!(player.pick(REACH, 0.0F, true) instanceof BlockHitResult hit)) {
            return null;
        }
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        var level = player.serverLevel();
        if (PipePressure.carriesFluid(level, pos)) {
            return pos;
        }
        BlockPos front = pos.relative(hit.getDirection());
        return PipePressure.carriesFluid(level, front) ? front : null;
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
