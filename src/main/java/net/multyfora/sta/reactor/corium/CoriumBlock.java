package net.multyfora.sta.reactor.corium;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.particle.ReactorSmokeOptions;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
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
        boolean molten = state.getValue(MOLTEN);
        BlockPos above = pos.above();
        boolean open = !level.getBlockState(above).isSolidRender(level, above)
                && !(level.getBlockState(above).getBlock() instanceof CoriumBlock);
        double x = pos.getX() + random.nextDouble();
        double z = pos.getZ() + random.nextDouble();
        double top = pos.getY() + 1.02D;
        if (open) {
            if (molten) {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.LAVA, x, top, z, 0.0D, 0.0D, 0.0D);
                }
                if (random.nextInt(2) == 0) {
                    level.addAlwaysVisibleParticle(StaParticles.EMBER.get(), x, top, z,
                            (random.nextDouble() - 0.5D) * 0.08D, 0.12D + random.nextDouble() * 0.2D,
                            (random.nextDouble() - 0.5D) * 0.08D);
                }
                if (random.nextInt(4) == 0) {
                    level.addAlwaysVisibleParticle(new ReactorSmokeOptions(0.35F, 0.8F, 1.0F), x, top, z,
                            0.0D, 0.02D, 0.0D);
                }
                if (random.nextInt(10) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x, top, z, 0.0D, 0.02D, 0.0D);
                }
                if (random.nextInt(14) == 0) {
                    level.playLocalSound(pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS,
                            0.5F + random.nextFloat() * 0.4F, 0.7F + random.nextFloat() * 0.3F, false);
                }
                if (random.nextInt(40) == 0) {
                    level.playLocalSound(pos, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS,
                            0.4F + random.nextFloat() * 0.3F, 0.6F + random.nextFloat() * 0.2F, false);
                }
            } else {
                if (random.nextInt(5) == 0) {
                    level.addAlwaysVisibleParticle(new ReactorSmokeOptions(0.25F, 0.4F, 0.7F), x, top, z,
                            0.0D, 0.01D, 0.0D);
                }
                if (random.nextInt(16) == 0) {
                    level.addParticle(StaParticles.EMBER.get(), x, top, z, 0.0D, 0.06D, 0.0D);
                }
            }
        }
        BlockPos below = pos.below();
        if (molten && random.nextInt(5) == 0 && level.getBlockState(below).isAir()) {
            level.addParticle(ParticleTypes.DRIPPING_LAVA, pos.getX() + 0.15D + random.nextDouble() * 0.7D,
                    pos.getY() - 0.05D, pos.getZ() + 0.15D + random.nextDouble() * 0.7D, 0.0D, 0.0D, 0.0D);
        }
        for (Direction direction : Direction.values()) {
            BlockPos side = pos.relative(direction);
            if (random.nextInt(molten ? 2 : 5) != 0 || !level.getFluidState(side).is(FluidTags.WATER)) {
                continue;
            }
            double sx = pos.getX() + 0.5D + direction.getStepX() * 0.55D + (random.nextDouble() - 0.5D) * 0.8D;
            double sy = pos.getY() + 0.5D + direction.getStepY() * 0.55D + (random.nextDouble() - 0.5D) * 0.8D;
            double sz = pos.getZ() + 0.5D + direction.getStepZ() * 0.55D + (random.nextDouble() - 0.5D) * 0.8D;
            level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, sx, sy, sz, 0.0D, 0.1D, 0.0D);
            if (level.getBlockState(side.above()).isAir()) {
                level.addParticle(StaParticles.STEAM.get(), sx, side.getY() + 1.0D, sz, 0.0D, 0.08D, 0.0D);
            }
            if (random.nextInt(20) == 0) {
                level.playLocalSound(side, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.35F,
                        1.4F + random.nextFloat() * 0.5F, false);
            }
        }
    }
}
