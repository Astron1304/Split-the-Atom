package net.multyfora.sta.tower;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.arguments.DoubleArgumentType;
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
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

public final class SteamEmitterCommands {

    private static final int MAX_FILL = 4096;
    private static final int DEFAULT_RADIUS = 32;

    private SteamEmitterCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> steamNode() {
        return Commands.literal("steam")
                .then(Commands.literal("add")
                        .executes(context -> add(context, here(context), 1.0D))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> add(context, pos(context, "pos"), 1.0D))
                                .then(strength().executes(context -> add(context, pos(context, "pos"),
                                        DoubleArgumentType.getDouble(context, "strength"))))))
                .then(Commands.literal("fill")
                        .then(Commands.argument("from", BlockPosArgument.blockPos())
                                .then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .executes(context -> fill(context, 1.0D))
                                        .then(strength().executes(context -> fill(context,
                                                DoubleArgumentType.getDouble(context, "strength")))))))
                .then(Commands.literal("remove")
                        .executes(context -> remove(context, here(context)))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> remove(context, pos(context, "pos")))))
                .then(Commands.literal("clear")
                        .executes(context -> clear(context, DEFAULT_RADIUS))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 512))
                                .executes(context -> clear(context,
                                        IntegerArgumentType.getInteger(context, "radius")))))
                .build();
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> strength() {
        return Commands.argument("strength", DoubleArgumentType.doubleArg(
                SteamEmitterBlockEntity.MIN_STRENGTH, SteamEmitterBlockEntity.MAX_STRENGTH));
    }

    private static BlockPos here(CommandContext<CommandSourceStack> context) {
        return BlockPos.containing(context.getSource().getPosition());
    }

    private static BlockPos pos(CommandContext<CommandSourceStack> context, String name)
            throws CommandSyntaxException {
        return BlockPosArgument.getLoadedBlockPos(context, name);
    }

    private static boolean place(ServerLevel level, BlockPos pos, double strength) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(SplittheAtom.STEAM_EMITTER.get())) {
            if (!state.isAir() && !state.canBeReplaced()) {
                return false;
            }
            level.setBlock(pos, SplittheAtom.STEAM_EMITTER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(pos) instanceof SteamEmitterBlockEntity emitter) {
            emitter.setStrength(strength);
            return true;
        }
        return false;
    }

    private static int add(CommandContext<CommandSourceStack> context, BlockPos pos, double strength) {
        CommandSourceStack source = context.getSource();
        if (!place(source.getLevel(), pos, strength)) {
            source.sendFailure(Component.translatable("commands.sta.steam.occupied",
                    pos.getX(), pos.getY(), pos.getZ()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.sta.steam.added",
                pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }

    private static int fill(CommandContext<CommandSourceStack> context, double strength)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        BlockPos from = pos(context, "from");
        BlockPos to = pos(context, "to");
        long volume = (long) (Math.abs(from.getX() - to.getX()) + 1) * (Math.abs(from.getY() - to.getY()) + 1)
                * (Math.abs(from.getZ() - to.getZ()) + 1);
        if (volume > MAX_FILL) {
            source.sendFailure(Component.translatable("commands.sta.steam.too_many", volume, MAX_FILL));
            return 0;
        }
        ServerLevel level = source.getLevel();
        int placed = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (place(level, pos.immutable(), strength)) {
                placed++;
            }
        }
        int count = placed;
        source.sendSuccess(() -> Component.translatable("commands.sta.steam.filled", count), true);
        return placed;
    }

    private static int remove(CommandContext<CommandSourceStack> context, BlockPos pos) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        if (!level.getBlockState(pos).is(SplittheAtom.STEAM_EMITTER.get())) {
            source.sendFailure(Component.translatable("commands.sta.steam.none_at",
                    pos.getX(), pos.getY(), pos.getZ()));
            return 0;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        source.sendSuccess(() -> Component.translatable("commands.sta.steam.removed",
                pos.getX(), pos.getY(), pos.getZ()), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context, int radius) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        Vec3 centre = source.getPosition();
        double reach = (double) radius * radius;
        List<BlockPos> found = new ArrayList<>();
        ChunkPos low = new ChunkPos(BlockPos.containing(centre.x - radius, 0, centre.z - radius));
        ChunkPos high = new ChunkPos(BlockPos.containing(centre.x + radius, 0, centre.z + radius));
        for (int cx = low.x; cx <= high.x; cx++) {
            for (int cz = low.z; cz <= high.z; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof SteamEmitterBlockEntity
                            && entity.getBlockPos().getCenter().distanceToSqr(centre) <= reach) {
                        found.add(entity.getBlockPos());
                    }
                }
            }
        }
        for (BlockPos pos : found) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        int count = found.size();
        source.sendSuccess(() -> Component.translatable("commands.sta.steam.cleared", count, radius), true);
        return count;
    }
}
