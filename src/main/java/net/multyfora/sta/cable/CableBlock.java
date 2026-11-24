package net.multyfora.sta.cable;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.ProperWaterloggedBlock;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CableBlock extends Block implements ProperWaterloggedBlock, IWrenchable {

    private static final VoxelShape[] SHAPES = shapes();

    private final boolean insulated;

    public CableBlock(boolean insulated, Properties properties) {
        super(properties);
        this.insulated = insulated;
        registerDefaultState(CableShape.cleared(defaultBlockState()).setValue(WATERLOGGED, false));
    }

    public boolean insulated() {
        return insulated;
    }

    private static VoxelShape[] shapes() {
        VoxelShape[] shapes = new VoxelShape[64];
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = Shapes.empty();
            int count = Integer.bitCount(mask);
            boolean straight = count == 2 && (mask == 0b000011 || mask == 0b001100 || mask == 0b110000);
            if (!straight) {
                shape = box(4.0D, 4.0D, 4.0D, 12.0D, 12.0D, 12.0D);
            }
            for (Direction side : Direction.values()) {
                if ((mask & (1 << side.get3DDataValue())) == 0) {
                    continue;
                }
                double x0 = side.getStepX() < 0 ? 0.0D : side.getStepX() > 0 ? 8.0D : 5.0D;
                double y0 = side.getStepY() < 0 ? 0.0D : side.getStepY() > 0 ? 8.0D : 5.0D;
                double z0 = side.getStepZ() < 0 ? 0.0D : side.getStepZ() > 0 ? 8.0D : 5.0D;
                double x1 = side.getStepX() < 0 ? 8.0D : side.getStepX() > 0 ? 16.0D : 11.0D;
                double y1 = side.getStepY() < 0 ? 8.0D : side.getStepY() > 0 ? 16.0D : 11.0D;
                double z1 = side.getStepZ() < 0 ? 8.0D : side.getStepZ() > 0 ? 16.0D : 11.0D;
                shape = Shapes.or(shape, box(x0, y0, z0, x1, y1, z1));
            }
            shapes[mask] = shape.optimize();
        }
        return shapes;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CableShape.SIDES.values().forEach(builder::add);
        builder.add(WATERLOGGED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (CableShape.connected(state, side)) {
                mask |= 1 << side.get3DDataValue();
            }
        }
        return SHAPES[mask];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withWater(CableShape.placed(context, defaultBlockState()), context);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        updateWater(level, state, pos);
        return CableShape.updated(state, direction, neighbour);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return fluidState(state);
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
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!insulated && level instanceof ServerLevel server) {
            CableShock.touch(server, pos, state, entity);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() || !player.mayBuild()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!insulated && stack.is(Items.KELP)) {
            if (level.isClientSide()) {
                return ItemInteractionResult.SUCCESS;
            }
            BlockState wrapped = CableShape.copySides(state,
                    SplittheAtom.INSULATED_CABLE.get().defaultBlockState());
            level.setBlock(pos, wrapped, 3);
            level.playSound(null, pos, SoundType.WET_GRASS.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
            return ItemInteractionResult.SUCCESS;
        }
        EncasedCableBlock encased = EncasedCableBlock.forCasing(stack);
        if (encased != null) {
            if (level.isClientSide()) {
                return ItemInteractionResult.SUCCESS;
            }
            BlockState cased = CableShape.copySides(state, encased.defaultBlockState())
                    .setValue(EncasedCableBlock.INSULATED, insulated);
            level.setBlock(pos, cased, 3);
            SoundType sound = cased.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
                    sound.getPitch() * 0.8F);
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide()) {
            CableShape.relay(level, context.getClickedPos(), context.getClickedFace());
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return CableShape.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return CableShape.mirror(state, mirror);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
