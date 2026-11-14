package net.multyfora.sta.tower;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class CoolingTowerDemo {

    private static final int DEFAULT_HEIGHT = 64;
    private static final int SPRAY_Y = 6;
    private static final int FLOW = 80;
    private static final double WARMTH = 14.0D;

    private record Tower(ServerLevel level, List<BlockPos> sprays, List<BlockPos> basins) {
    }

    public record Shell(List<BlockPos> sprays, List<BlockPos> basins) {
    }

    private static final List<Tower> TOWERS = new ArrayList<>();

    private CoolingTowerDemo() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("coolingtower")
                .executes(context -> build(context, DEFAULT_HEIGHT))
                .then(Commands.literal("stop").executes(CoolingTowerDemo::stop))
                .then(Commands.argument("height", IntegerArgumentType.integer(12, 120))
                        .executes(context -> build(context, IntegerArgumentType.getInteger(context, "height"))));
    }

    private static int build(CommandContext<CommandSourceStack> context, int height) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        ServerLevel level = player.serverLevel();
        int reach = Mth.ceil(baseRadius(height)) + 6;
        buildAt(level, player.blockPosition().relative(player.getDirection(), reach), height);
        player.sendSystemMessage(Component.translatable("commands.sta.coolingtower.built", height)
                .withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> context) {
        TOWERS.clear();
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.coolingtower.stopped"), false);
        return 1;
    }

    public static double baseRadius(int height) {
        return Mth.clamp(height / 7.0D, 5.0D, 13.0D);
    }

    public static void buildAt(ServerLevel level, BlockPos origin, int height) {
        Shell built = raise(level, origin, height, SPRAY_Y);
        TOWERS.removeIf(tower -> tower.level() == level
                && tower.sprays().stream().anyMatch(built.sprays()::contains));
        TOWERS.add(new Tower(level, built.sprays(), built.basins()));
    }

    public static Shell raise(ServerLevel level, BlockPos origin, int height, int sprayY) {
        double base = baseRadius(height);
        double throat = base * 0.62D;
        double waist = height * 0.75D;
        double flare = waist / Math.sqrt(base * base / (throat * throat) - 1.0D);
        int reach = Mth.ceil(base) + 3;
        BlockState shell = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        List<BlockPos> sprays = new ArrayList<>();
        List<BlockPos> basins = new ArrayList<>();
        for (int y = -1; y <= height; y++) {
            double lean = (Math.max(0, y) - waist) / flare;
            double radius = throat * Math.sqrt(1.0D + lean * lean);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (distance >= radius + 1.5D) {
                        continue;
                    }
                    BlockPos pos = origin.offset(dx, y, dz);
                    BlockState state = air;
                    if (y < 0 || distance >= radius) {
                        state = shell;
                    } else if (y == 0) {
                        state = SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState();
                        basins.add(pos);
                    } else if (y == sprayY && distance < radius - 1.0D) {
                        state = SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState();
                        sprays.add(pos);
                    }
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                }
            }
        }
        for (BlockPos pos : basins) {
            level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos),
                    Block.UPDATE_ALL);
        }
        return new Shell(sprays, basins);
    }

    public static void tick(ServerLevel level) {
        for (Tower tower : TOWERS) {
            if (tower.level() != level) {
                continue;
            }
            for (BlockPos pos : tower.sprays()) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CoolingTowerBlockEntity spray) {
                    spray.sprayWarm(FLOW, HeatTuning.AMBIENT_TEMPERATURE + WARMTH);
                }
            }
            for (BlockPos pos : tower.basins()) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CoolingTowerBlockEntity basin) {
                    basin.drawDown(CoolingTowerTuning.BASIN_CAPACITY / 2);
                }
            }
        }
    }

    public static void clear(ServerLevel level) {
        TOWERS.removeIf(tower -> tower.level() == level);
    }
}
