package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class TurbineCasingStructuralBlock extends Block
        implements EntityBlock, IWrenchable, IProxyHoveringInformation {

    public static final MapCodec<TurbineCasingStructuralBlock> CODEC = simpleCodec(TurbineCasingStructuralBlock::new);

    private static boolean removing;

    public TurbineCasingStructuralBlock(Properties properties) {
        super(properties);
    }

    public TurbineCasingStructuralBlock() {
        this(Properties.ofFullCopy(Blocks.IRON_BLOCK)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TurbineCasingStructuralBlockEntity(pos, state);
    }

    public static void remove(Level level, BlockPos pos) {
        removing = true;
        try {
            level.removeBlock(pos, false);
        } finally {
            removing = false;
        }
    }

    @Nullable
    private static BlockPos master(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TurbineCasingStructuralBlockEntity structure
                ? structure.getMaster()
                : null;
    }

    private static boolean stillValid(Level level, BlockPos pos) {
        BlockPos master = master(level, pos);
        return master != null && isMaster(level.getBlockState(master));
    }

    private static boolean isMaster(BlockState state) {
        if (state.getBlock() instanceof TurbineCasingCapBlock) {
            return true;
        }
        return state.getBlock() instanceof SmallTurbineBlock
                && state.getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE;
    }

    private static BlockHitResult atMaster(BlockHitResult hitResult, BlockPos master) {
        return new BlockHitResult(hitResult.getLocation(), hitResult.getDirection(), master, hitResult.isInside());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!stillValid(level, pos)) {
            if (!level.isClientSide) {
                remove(level, pos);
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        BlockPos master = master(level, pos);
        return level.getBlockState(master).useItemOn(stack, level, player, hand, atMaster(hitResult, master));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!stillValid(level, pos)) {
            if (!level.isClientSide) {
                remove(level, pos);
            }
            return InteractionResult.PASS;
        }
        BlockPos master = master(level, pos);
        return level.getBlockState(master).useWithoutItem(level, player, atMaster(hitResult, master));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos master = master(level, context.getClickedPos());
        if (master == null || !(level.getBlockState(master).getBlock() instanceof TurbineCasingCapBlock cap)) {
            return InteractionResult.PASS;
        }
        return cap.onWrenched(level.getBlockState(master), atMaster(context, master));
    }

    private static UseOnContext atMaster(UseOnContext context, BlockPos master) {
        return new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), master, context.isInside()));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!stillValid(level, pos)) {
            if (!level.isClientSide) {
                remove(level, pos);
            }
            return InteractionResult.SUCCESS;
        }
        BlockPos master = master(level, pos);
        BlockState masterState = level.getBlockState(master);
        return ((IWrenchable) masterState.getBlock()).onSneakWrenched(masterState, atMaster(context, master));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            removeFromMaster(level, pos, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!removing && !state.is(newState.getBlock()) && !level.isClientSide) {
            removeFromMaster(level, pos, null);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void removeFromMaster(Level level, BlockPos pos, @Nullable Player player) {
        BlockPos master = master(level, pos);
        if (master == null) {
            return;
        }
        BlockState masterState = level.getBlockState(master);
        if (masterState.getBlock() instanceof TurbineCasingCapBlock) {
            TurbineCasingCapBlock.popOff(level, master, player);
            return;
        }
        if (!isMaster(masterState)) {
            return;
        }
        SmallTurbineBlock.stripLine(level, master, masterState, player);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockPos master = master(level, pos);
        return master != null && level.getBlockEntity(master) instanceof TurbineCasingCapBlockEntity cap
                ? cap.comparatorSignal()
                : 0;
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos master = master(level, pos);
        return master != null ? master : pos;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        BlockPos master = master(level, pos);
        if (master != null && isMaster(level.getBlockState(master))) {
            return level.getBlockState(master).getBlock().asItem().getDefaultInstance();
        }
        return ItemStack.EMPTY;
    }
}
