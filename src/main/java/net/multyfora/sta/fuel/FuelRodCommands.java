package net.multyfora.sta.fuel;

import java.util.Locale;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

public final class FuelRodCommands {

    private static final int MAX_HEIGHT = 16;
    private static final int GRADIENT_STEPS = 10;

    private FuelRodCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> fuelRodNode() {
        return Commands.literal("fuelrod")
                .then(Commands.literal("gradient")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> gradient(context, 1))
                                .then(height().executes(context -> gradient(context,
                                        IntegerArgumentType.getInteger(context, "height"))))))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .then(Commands.argument("depleted", FloatArgumentType.floatArg(0.0F, 100.0F))
                                .executes(context -> place(context, 1))
                                .then(height().executes(context -> place(context,
                                        IntegerArgumentType.getInteger(context, "height"))))))
                .build();
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> height() {
        return Commands.argument("height", IntegerArgumentType.integer(1, MAX_HEIGHT));
    }

    private static int place(CommandContext<CommandSourceStack> context, int height) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        float percent = FloatArgumentType.getFloat(context, "depleted");
        column(context.getSource().getLevel(), pos, height, percent / 100.0F);
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.fuelrod.placed",
                height, String.format(Locale.ROOT, "%.1f", percent)), true);
        return height;
    }

    private static int gradient(CommandContext<CommandSourceStack> context, int height) throws CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        ServerLevel level = context.getSource().getLevel();
        for (int i = 0; i <= GRADIENT_STEPS; i++) {
            column(level, pos.east(i), height, i / (float) GRADIENT_STEPS);
        }
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.fuelrod.gradient",
                GRADIENT_STEPS + 1), true);
        return GRADIENT_STEPS + 1;
    }

    private static void column(ServerLevel level, BlockPos base, int height, float burnup) {
        for (int y = 0; y < height; y++) {
            BlockPos pos = base.above(y);
            level.setBlockAndUpdate(pos, SplittheAtom.FUEL_ROD.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof FuelRodBlockEntity rod) {
                rod.setBurnup(burnup);
            }
        }
    }
}
