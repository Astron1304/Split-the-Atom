package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

import net.minecraft.world.phys.shapes.VoxelShape;

public class SmallTurbineBlock extends RotatedPillarKineticBlock implements IBE<SmallTurbineBlockEntity> {

    public static final MapCodec<SmallTurbineBlock> CODEC = simpleCodec(SmallTurbineBlock::new);
    public static final int MIN_STAGES = 1;
    public static final int MAX_STAGES = 4;
    public static final IntegerProperty STAGES = IntegerProperty.create("stages", MIN_STAGES, MAX_STAGES);
    public static final EnumProperty<TurbineCasing> CASING = EnumProperty.create("casing", TurbineCasing.class);

    public SmallTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(STAGES, MIN_STAGES)
                .setValue(CASING, TurbineCasing.NONE));
    }

    public SmallTurbineBlock() {
        this(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGES, CASING);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AllShapes.SIX_VOXEL_POLE.get(state.getValue(AXIS));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        return AllShapes.SIX_VOXEL_POLE.get(state.getValue(AXIS));
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (!context.isSecondaryUseActive()
                && context.getItemInHand().is(asItem())
                && state.getValue(STAGES) < MAX_STAGES) {
            return true;
        }
        return super.canBeReplaced(state, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        if (existing.is(this)) {
            int stages = existing.getValue(STAGES);
            return existing.setValue(STAGES, Math.min(MAX_STAGES, stages + 1));
        }
        return super.getStateForPlacement(context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stack.is(SplittheAtom.STEEL_CASING_ITEM.get())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }
        return encaseLine(level, pos, state, player, stack);
    }

    public static ItemInteractionResult encaseLine(Level level, BlockPos origin, BlockState originState,
            Player player, ItemStack stack) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        List<BlockPos> encasable = new ArrayList<>();
        for (BlockPos linePos : turbineLine(level, origin, originState)) {
            if (level.getBlockState(linePos).getValue(CASING) == TurbineCasing.NONE) {
                encasable.add(linePos);
            }
        }
        int count = encasable.size();
        if (!player.isCreative()) {
            count = Math.min(count, stack.getCount());
        }
        if (count == 0) {
            return ItemInteractionResult.SUCCESS;
        }
        for (int i = 0; i < count; i++) {
            BlockPos linePos = encasable.get(i);
            setCasing(level, linePos, casingFor(level, linePos, level.getBlockState(linePos)));
        }
        if (!player.isCreative()) {
            stack.shrink(count);
        }
        playEncaseSound(level, origin);
        return ItemInteractionResult.SUCCESS;
    }

    public static void encaseLine(Level level, BlockPos origin) {
        BlockState originState = level.getBlockState(origin);
        if (!(originState.getBlock() instanceof SmallTurbineBlock)) {
            return;
        }
        for (BlockPos linePos : turbineLine(level, origin, originState)) {
            setCasing(level, linePos, casingFor(level, linePos, level.getBlockState(linePos)));
        }
    }

    public static void stripLine(Level level, BlockPos origin, BlockState originState, @Nullable Player player) {
        int removed = 0;
        for (BlockPos linePos : turbineLine(level, origin, originState)) {
            BlockState lineState = level.getBlockState(linePos);
            if (!(lineState.getBlock() instanceof SmallTurbineBlock)
                    || lineState.getValue(CASING) == TurbineCasing.NONE) {
                continue;
            }
            setCasing(level, linePos, TurbineCasing.NONE);
            removed++;
        }
        if (removed == 0) {
            return;
        }
        ItemStack casings = new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), removed);
        if (player != null && !player.isCreative()) {
            player.getInventory().placeItemBackInInventory(casings);
        } else if (player == null) {
            Block.popResource(level, origin, casings);
        }
        IWrenchable.playRemoveSound(level, origin);
    }

    private static void setCasing(Level level, BlockPos pos, TurbineCasing target) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof SmallTurbineBlock)) {
            return;
        }
        TurbineCasing current = state.getValue(CASING);
        if (current == target) {
            return;
        }
        level.setBlock(pos, state.setValue(CASING, target), Block.UPDATE_ALL);
        TurbineCasingStructure.sync(level, pos, state.getValue(AXIS), current, target);
    }

    @Override
    public BlockState updateAfterWrenched(BlockState newState, UseOnContext context) {
        BlockState updated = super.updateAfterWrenched(newState, context);
        if (updated.getValue(CASING) != TurbineCasing.NONE) {
            updated = updated.setValue(CASING,
                    casingFor(context.getLevel(), context.getClickedPos(), updated));
        }
        return updated;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean rotates = getRotatedBlockState(state, context.getClickedFace()).canSurvive(level, pos);
        if (rotates && !level.isClientSide && state.getValue(CASING) != TurbineCasing.NONE) {
            TurbineCasingStructure.clear(level, pos, state.getValue(AXIS), state.getValue(CASING));
        }
        InteractionResult result = super.onWrenched(state, context);
        if (rotates && !level.isClientSide) {
            BlockState rotated = level.getBlockState(pos);
            if (rotated.getBlock() == this && rotated.getValue(CASING) != TurbineCasing.NONE) {
                TurbineCasingStructure.sync(level, pos, rotated.getValue(AXIS), TurbineCasing.NONE,
                        rotated.getValue(CASING));
            }
        }
        return result;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(CASING) == TurbineCasing.NONE) {
            return super.onSneakWrenched(state, context);
        }
        if (context.getLevel().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        stripLine(context.getLevel(), context.getClickedPos(), state, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide || state.getValue(CASING) == TurbineCasing.NONE) {
            return;
        }
        setCasing(level, pos, casingFor(level, pos, state));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && state.getValue(CASING) != TurbineCasing.NONE) {
            TurbineCasingStructure.clear(level, pos, state.getValue(AXIS), state.getValue(CASING));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static TurbineCasing casingFor(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof BigTurbineBlock) {
            return TurbineCasing.BIG;
        }
        Direction.Axis axis = state.getValue(AXIS);
        for (Direction direction : axisDirections(axis)) {
            BlockState neighbor = level.getBlockState(pos.relative(direction));
            if (neighbor.getBlock() instanceof BigTurbineBlock && neighbor.getValue(AXIS) == axis) {
                return TurbineCasing.MEDIUM;
            }
        }
        return TurbineCasing.SMALL;
    }

    private static List<BlockPos> turbineLine(BlockGetter level, BlockPos origin, BlockState originState) {
        Direction.Axis axis = originState.getValue(AXIS);
        List<BlockPos> line = new ArrayList<>();
        line.add(origin);
        for (Direction direction : axisDirections(axis)) {
            BlockPos.MutableBlockPos cursor = origin.mutable().move(direction);
            while (isSameShaft(level, cursor, axis)) {
                line.add(cursor.immutable());
                cursor.move(direction);
            }
        }
        return line;
    }

    private static boolean isSameShaft(BlockGetter level, BlockPos pos, Direction.Axis axis) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof SmallTurbineBlock && state.getValue(AXIS) == axis;
    }

    private static Direction[] axisDirections(Direction.Axis axis) {
        return new Direction[] {
                Direction.get(Direction.AxisDirection.POSITIVE, axis),
                Direction.get(Direction.AxisDirection.NEGATIVE, axis)
        };
    }

    private static void playEncaseSound(Level level, BlockPos pos) {
        SoundType soundType = level.getBlockState(pos).getSoundType(level, pos, null);
        level.playSound(null, pos, soundType.getPlaceSound(), SoundSource.BLOCKS,
                (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof SmallTurbineBlockEntity turbine && !level.isClientSide) {
            TurbineCasingCapBlockEntity inlet = turbine.lineInletCap();
            if (inlet != null) {
                inlet.cycleValve(player);
                return InteractionResult.SUCCESS;
            }
            turbine.cycleGovernor();
            level.playSound(player, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F,
                    turbine.getGovernor() >= 1.0D ? 1.4F : 1.0F);
            player.displayClientMessage(Component.translatable("sta.turbine.governor_set",
                    Math.round(turbine.effectiveGovernor() * 100.0D),
                    String.format(Locale.ROOT, "%.0f", turbine.governorRpm())), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SmallTurbineBlockEntity turbine
                ? (int) Math.round(turbine.effectiveGovernor() * 15.0D)
                : 0;
    }

    @Override
    public Class<SmallTurbineBlockEntity> getBlockEntityClass() {
        return SmallTurbineBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SmallTurbineBlockEntity> getBlockEntityType() {
        return SplittheAtom.SMALL_TURBINE_ENTITY.get();
    }
}
