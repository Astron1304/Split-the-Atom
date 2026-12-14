package net.multyfora.sta.model;

import java.util.function.Predicate;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public record CachedPredicate(StateDefinition<Block, BlockState> definition, Predicate<BlockState> predicate) {
}
