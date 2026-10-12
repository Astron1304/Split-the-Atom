package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

import net.minecraft.world.phys.shapes.VoxelShape;

public class SmallTurbineBlock extends RotatedPillarKineticBlock implements IBE<SmallTurbineBlockEntity> {

    public static final MapCodec<SmallTurbineBlock> CODEC = simpleCodec(SmallTurbineBlock::new);
    public static final int MIN_STAGES = 1;
    public static final int MAX_STAGES = 4;
    public static final IntegerProperty STAGES = IntegerProperty.create("stages", MIN_STAGES, MAX_STAGES);

    public SmallTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STAGES, MIN_STAGES));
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
        builder.add(STAGES);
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof SmallTurbineBlockEntity turbine && !level.isClientSide) {
            turbine.cycleGovernor();
            level.playSound(player, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F,
                    turbine.getGovernor() >= 1.0D ? 1.4F : 1.0F);
            player.displayClientMessage(Component.translatable("goggles.sta.turbine_governor",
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
