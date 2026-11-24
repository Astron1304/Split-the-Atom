package net.multyfora.sta.reactor.corium;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class CoriumBlock extends Block implements EntityBlock {

    public static final BooleanProperty MOLTEN = BooleanProperty.create("molten");
    public static final BooleanProperty HOT = BlockStateProperties.LIT;

    public CoriumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MOLTEN, false).setValue(HOT, false));
    }

    public static int light(BlockState state) {
        return state.getValue(MOLTEN) ? 15 : state.getValue(HOT) ? 9 : 2;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MOLTEN, HOT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoriumBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide || type != SplittheAtom.CORIUM_ENTITY.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<CoriumBlockEntity>) (tickLevel, pos, tickState, corium) ->
                corium.tick((ServerLevel) tickLevel);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(HOT) ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    public static BlockState molten(Block block) {
        return block.defaultBlockState().setValue(MOLTEN, true).setValue(HOT, true);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(HOT) && entity instanceof LivingEntity living && !living.fireImmune()) {
            living.hurt(level.damageSources().hotFloor(), state.getValue(MOLTEN) ? 4.0F : 1.5F);
            if (state.getValue(MOLTEN)) {
                living.igniteForSeconds(4.0F);
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(HOT)) {
            return;
        }
        double x = pos.getX() + random.nextDouble();
        double z = pos.getZ() + random.nextDouble();
        if (state.getValue(MOLTEN) && random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.LAVA, x, pos.getY() + 1.0D, z, 0.0D, 0.0D, 0.0D);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 1.05D, z, 0.0D, 0.03D, 0.0D);
        }
    }
}
