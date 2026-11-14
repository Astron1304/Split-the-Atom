package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TurbinePortBlock extends Block implements IBE<TurbinePortBlockEntity>, IWrenchable,
        IProxyHoveringInformation {

    public enum Role {
        INLET(Direction.UP),
        EXHAUST(Direction.DOWN);

        private final Direction opening;

        Role(Direction opening) {
            this.opening = opening;
        }

        public Direction opening() {
            return opening;
        }
    }

    private static final VoxelShape INLET_SHAPE = Shapes.or(box(0, 0, 0, 16, 2, 16), box(3, 2, 3, 13, 10, 13),
            box(13, 3, 6, 16, 8, 10), box(3, 10, 3, 13, 16, 13));
    private static final VoxelShape EXHAUST_SHAPE = Shapes.or(box(0, 14, 0, 16, 16, 16), box(1, 6, 1, 15, 14, 15),
            box(3, 0, 3, 13, 6, 13));

    private final Role role;

    public TurbinePortBlock(Role role, Properties properties) {
        super(properties);
        this.role = role;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new TurbinePortBlock(role, properties));
    }

    public Role role() {
        return role;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return role == Role.INLET ? INLET_SHAPE : EXHAUST_SHAPE;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        return SplittheAtom.STEEL_CASING_ITEM.toStack();
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos controller = level.getBlockEntity(pos) instanceof TurbinePortBlockEntity port ? port.controllerPos() : null;
        return controller == null ? pos : controller;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TurbinePortBlockEntity port) {
            BlockPos controller = port.controllerPos();
            port.leaveTurbine();
            TurbineStructure.breakUp(level, controller);
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide() ? null : TurbinePortBlockEntity.ticker();
    }

    @Override
    public Class<TurbinePortBlockEntity> getBlockEntityClass() {
        return TurbinePortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TurbinePortBlockEntity> getBlockEntityType() {
        return SplittheAtom.TURBINE_PORT_ENTITY.get();
    }
}
