package net.multyfora.sta.cable;

import java.util.function.Supplier;

import com.simibubi.create.content.decoration.encasing.EncasedBlock;
import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.HitResult;

import net.neoforged.neoforge.registries.DeferredBlock;

public class EncasedCableBlock extends Block implements IWrenchable, EncasedBlock {

    public static final BooleanProperty INSULATED = BooleanProperty.create("insulated");

    private final Supplier<? extends Block> casing;

    public EncasedCableBlock(Supplier<? extends Block> casing, Properties properties) {
        super(properties);
        this.casing = casing;
        registerDefaultState(CableShape.cleared(defaultBlockState()).setValue(INSULATED, false));
    }

    public static EncasedCableBlock forCasing(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (DeferredBlock<EncasedCableBlock> block : SplittheAtom.ENCASED_CABLES) {
            if (block.get().getCasing().asItem() == stack.getItem()) {
                return block.get();
            }
        }
        return null;
    }

    @Override
    public Block getCasing() {
        return casing.get();
    }

    private static BlockState bare(BlockState state) {
        Block cable = state.getValue(INSULATED) ? SplittheAtom.INSULATED_CABLE.get() : SplittheAtom.CABLE.get();
        return CableShape.copySides(state, cable.defaultBlockState());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CableShape.SIDES.values().forEach(builder::add);
        builder.add(INSULATED);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return CableShape.updated(state, direction, neighbour);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        CableNet.changed();
        super.onPlace(state, level, pos, oldState, moved);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        CableNet.changed();
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, context.getClickedPos(), Block.getId(state));
        level.setBlock(context.getClickedPos(), bare(state), 3);
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        return new ItemStack(bare(state).getBlock());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return CableShape.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return CableShape.mirror(state, mirror);
    }
}
