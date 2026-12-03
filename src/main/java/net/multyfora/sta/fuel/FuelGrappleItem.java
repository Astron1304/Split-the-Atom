package net.multyfora.sta.fuel;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock.PistonState;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonHeadBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public class FuelGrappleItem extends BlockItem {

    public FuelGrappleItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (AllBlocks.PULLEY_MAGNET.has(state) || state.getBlock() instanceof MechanicalPistonHeadBlock
                && state.getValue(BlockStateProperties.FACING) == Direction.DOWN) {
            return mount(context, pos);
        }
        if (MechanicalPistonBlock.isPiston(state) && state.getValue(BlockStateProperties.FACING) == Direction.DOWN
                && state.getValue(MechanicalPistonBlock.STATE) == PistonState.RETRACTED
                && context.getClickedFace() == Direction.DOWN && level.getBlockState(pos.below()).canBeReplaced()) {
            InteractionResult result = mount(context, pos.below());
            if (result.consumesAction() && !level.isClientSide) {
                level.setBlock(pos, state.setValue(MechanicalPistonBlock.STATE, PistonState.EXTENDED), 3 | 16);
            }
            return result;
        }
        return super.useOn(context);
    }

    private InteractionResult mount(UseOnContext context, BlockPos at) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player != null && !player.mayUseItemAt(at, context.getClickedFace(), context.getItemInHand())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            BlockState grapple = getBlock().defaultBlockState();
            level.setBlock(at, grapple, Block.UPDATE_ALL);
            SoundType sound = grapple.getSoundType(level, at, player);
            level.playSound(null, at, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
                    sound.getPitch() * 0.8F);
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
