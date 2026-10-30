package net.multyfora.sta.worldgen;

import com.mojang.serialization.Codec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

public class DepositFeature extends Feature<DepositConfiguration> {

    private static final int MAX_REACH = 7;

    public DepositFeature(Codec<DepositConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<DepositConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        DepositConfiguration config = context.config();
        BlockPos origin = context.origin();
        int size = config.size().sample(random);

        List<BlockPos> frontier = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        frontier.add(origin);
        seen.add(origin);
        int placed = 0;
        while (placed < size && !frontier.isEmpty()) {
            int pick = random.nextInt(frontier.size());
            BlockPos pos = frontier.get(pick);
            frontier.set(pick, frontier.get(frontier.size() - 1));
            frontier.remove(frontier.size() - 1);

            BlockState ore = oreFor(level.getBlockState(pos), random, config);
            if (ore == null) {
                continue;
            }
            level.setBlock(pos, ore, Block.UPDATE_CLIENTS);
            placed++;
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (withinReach(origin, next) && seen.add(next)) {
                    frontier.add(next);
                }
            }
        }
        return placed > 0;
    }

    private static BlockState oreFor(BlockState state, RandomSource random, DepositConfiguration config) {
        for (OreConfiguration.TargetBlockState target : config.targets()) {
            if (target.target.test(state, random)) {
                return target.state;
            }
        }
        return null;
    }

    private static boolean withinReach(BlockPos origin, BlockPos pos) {
        return Math.abs(pos.getX() - origin.getX()) <= MAX_REACH
                && Math.abs(pos.getY() - origin.getY()) <= MAX_REACH
                && Math.abs(pos.getZ() - origin.getZ()) <= MAX_REACH;
    }
}
