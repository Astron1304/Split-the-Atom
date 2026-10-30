package net.multyfora.sta.centrifuge;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class BasicCentrifugeBlock extends KineticBlock implements IBE<BasicCentrifugeBlockEntity>, ICogWheel {

    public static final MapCodec<BasicCentrifugeBlock> CODEC = simpleCodec(BasicCentrifugeBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BasicCentrifugeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    public static Vec3 orient(Vec3 local, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(-local.z, local.y, local.x);
            case SOUTH -> new Vec3(-local.x, local.y, -local.z);
            case WEST -> new Vec3(local.z, local.y, -local.x);
            default -> local;
        };
    }

    public static Vec3 orientPoint(Vec3 local, Direction facing) {
        Vec3 centre = new Vec3(0.5D, 0.0D, 0.5D);
        return orient(local.subtract(centre), facing).add(centre);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Class<BasicCentrifugeBlockEntity> getBlockEntityClass() {
        return BasicCentrifugeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BasicCentrifugeBlockEntity> getBlockEntityType() {
        return SplittheAtom.BASIC_CENTRIFUGE_ENTITY.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!state.getValue(OPEN) || BasicCentrifugeBlockEntity.inputSlotFor(stack) < 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return onBlockEntityUseItemOn(level, pos, centrifuge -> {
            if (!level.isClientSide) {
                ItemStack remainder = centrifuge.insertByHand(stack.copy());
                if (remainder.getCount() == stack.getCount()) {
                    return ItemInteractionResult.FAIL;
                }
                player.setItemInHand(hand, remainder);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 0.8F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (state.getValue(OPEN) && player.getMainHandItem().isEmpty()) {
            InteractionResult taken = onBlockEntityUse(level, pos, centrifuge -> {
                if (!centrifuge.hasOutput()) {
                    return InteractionResult.PASS;
                }
                if (!level.isClientSide) {
                    player.getInventory().placeItemBackInInventory(centrifuge.takeOutput());
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 1.0F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            });
            if (taken.consumesAction()) {
                return taken;
            }
        }
        state = state.cycle(OPEN);
        level.setBlock(pos, state, UPDATE_ALL);
        SoundEvent sound = state.getValue(OPEN) ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE;
        level.playSound(player, pos, sound, SoundSource.BLOCKS, 0.6F,
                1.0F + level.random.nextFloat() * 0.1F);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
