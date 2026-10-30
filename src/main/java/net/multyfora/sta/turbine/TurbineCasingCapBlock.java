package net.multyfora.sta.turbine;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public class TurbineCasingCapBlock extends DirectionalKineticBlock implements IBE<TurbineCasingCapBlockEntity> {

    public static final MapCodec<TurbineCasingCapBlock> CODEC = simpleCodec(TurbineCasingCapBlock::new);
    public static final EnumProperty<TurbineCasing> SIZE = EnumProperty.create("size", TurbineCasing.class,
            casing -> casing != TurbineCasing.NONE);
    public static final EnumProperty<Role> ROLE = EnumProperty.create("role", Role.class);

    public enum Role implements StringRepresentable {
        INLET, EXHAUST;

        public Role opposite() {
            return this == INLET ? EXHAUST : INLET;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public TurbineCasingCapBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(SIZE, TurbineCasing.SMALL)
                .setValue(ROLE, Role.INLET));
    }

    public TurbineCasingCapBlock() {
        this(Properties.ofFullCopy(Blocks.IRON_BLOCK)
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SIZE, ROLE);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return state.getValue(ROLE) == Role.EXHAUST && face.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState oldState, BlockState newState) {
        return super.areStatesKineticallyEquivalent(oldState, newState)
                && oldState.getValue(ROLE) == newState.getValue(ROLE);
    }

    public static BlockPos portPos(BlockPos pos, BlockState state) {
        if (state.getValue(ROLE) == Role.INLET) {
            return pos;
        }
        return pos.relative(belowShaft(state.getValue(FACING)));
    }

    static Direction belowShaft(Direction facing) {
        return switch (facing) {
            case UP -> Direction.NORTH;
            case DOWN -> Direction.SOUTH;
            default -> Direction.DOWN;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction facing = endFacing(level, pos, context.getClickedFace());
        if (facing == null) {
            return null;
        }
        TurbineCasing size = casingBehind(level, pos, facing);
        if (!TurbineCasingStructure.canOccupy(level, pos, facing.getAxis(), size)) {
            return null;
        }
        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(SIZE, size)
                .setValue(ROLE, roleFor(level, pos, facing));
    }

    @Nullable
    static Direction endFacing(BlockGetter level, BlockPos pos, Direction preferred) {
        if (isEncasedEnd(level, pos, preferred)) {
            return preferred;
        }
        for (Direction direction : Direction.values()) {
            if (isEncasedEnd(level, pos, direction)) {
                return direction;
            }
        }
        return null;
    }

    static boolean isEncasedEnd(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState behind = level.getBlockState(pos.relative(facing.getOpposite()));
        return behind.getBlock() instanceof SmallTurbineBlock
                && behind.getValue(SmallTurbineBlock.AXIS) == facing.getAxis()
                && behind.getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE;
    }

    private static TurbineCasing casingBehind(BlockGetter level, BlockPos pos, Direction facing) {
        return level.getBlockState(pos.relative(facing.getOpposite())).getValue(SmallTurbineBlock.CASING);
    }

    private Role roleFor(Level level, BlockPos pos, Direction facing) {
        TurbineLine line = TurbineLine.trace(level, pos, defaultBlockState().setValue(FACING, facing));
        if (line.far() != null) {
            return level.getBlockState(line.far()).getValue(ROLE).opposite();
        }
        if (line.sections().isEmpty()) {
            return Role.INLET;
        }
        TurbineCasing here = level.getBlockState(line.sections().getFirst()).getValue(SmallTurbineBlock.CASING);
        TurbineCasing there = level.getBlockState(line.sections().getLast()).getValue(SmallTurbineBlock.CASING);
        return here.ordinal() > there.ordinal() ? Role.EXHAUST : Role.INLET;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        if (!oldState.is(this)) {
            TurbineCasingStructure.sync(level, pos, state.getValue(FACING).getAxis(), TurbineCasing.NONE,
                    state.getValue(SIZE));
            TurbineCasingStructure.refreshConnections(level, portPos(pos, state));
            return;
        }
        if (oldState.getValue(ROLE) != state.getValue(ROLE)) {
            TurbineCasingStructure.refreshConnections(level, portPos(pos, oldState));
            TurbineCasingStructure.refreshConnections(level, portPos(pos, state));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            TurbineCasingStructure.clear(level, pos, state.getValue(FACING).getAxis(), state.getValue(SIZE));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        Direction facing = state.getValue(FACING);
        if (level.isClientSide || !neighborPos.equals(pos.relative(facing.getOpposite()))) {
            return;
        }
        if (!isEncasedEnd(level, pos, facing)) {
            popOff(level, pos, null);
            return;
        }
        TurbineCasing size = casingBehind(level, pos, facing);
        TurbineCasing current = state.getValue(SIZE);
        if (size != current) {
            level.setBlock(pos, state.setValue(SIZE, size), Block.UPDATE_ALL);
            TurbineCasingStructure.sync(level, pos, facing.getAxis(), current, size);
        }
    }

    public static void popOff(Level level, BlockPos pos, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TurbineCasingCapBlock cap)) {
            return;
        }
        if (player == null) {
            level.destroyBlock(pos, true);
            return;
        }
        if (!player.isCreative()) {
            player.getInventory().placeItemBackInInventory(new ItemStack(cap));
        }
        level.destroyBlock(pos, false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            TurbineCasingCapBlockEntity inlet = TurbineCasingCapBlockEntity.inletOf(level, pos, state);
            if (inlet == null) {
                return InteractionResult.PASS;
            }
            inlet.cycleValve(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.isClientSide) {
            TurbineLine line = TurbineLine.trace(level, pos, state);
            Role next = state.getValue(ROLE).opposite();
            setRole(level, pos, next);
            if (line.far() != null) {
                setRole(level, line.far(), next.opposite());
            }
            IWrenchable.playRotateSound(level, pos);
        }
        return InteractionResult.SUCCESS;
    }

    private static void setRole(Level level, BlockPos pos, Role role) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TurbineCasingCapBlock && state.getValue(ROLE) != role) {
            KineticBlockEntity.switchToBlockState(level, pos, state.setValue(ROLE, role));
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TurbineCasingCapBlockEntity cap ? cap.comparatorSignal() : 0;
    }

    @Override
    public Class<TurbineCasingCapBlockEntity> getBlockEntityClass() {
        return TurbineCasingCapBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TurbineCasingCapBlockEntity> getBlockEntityType() {
        return SplittheAtom.TURBINE_CASING_CAP_ENTITY.get();
    }
}
