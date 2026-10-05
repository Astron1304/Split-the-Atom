package net.multyfora.sta.turbine;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class SmallTurbineTest {

    @GameTest(template = "empty3x3x4")
    public static void placingTheTurbineItemAddsAStage(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.SMALL_TURBINE_ITEM.get(), 2));

        helper.useBlock(relative, player);

        BlockState state = helper.getBlockState(relative);
        helper.assertTrue(state.is(SplittheAtom.SMALL_TURBINE.get()), "the turbine should still be standing");
        helper.assertTrue(state.getValue(SmallTurbineBlock.STAGES) == 2,
                "placing the turbine item on a turbine should add a stage, reading "
                        + state.getValue(SmallTurbineBlock.STAGES));
        helper.assertTrue(player.getMainHandItem().getCount() == 1,
                "the placed turbine item should have been consumed, reading "
                        + player.getMainHandItem().getCount());
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void aFullTurbineTakesNoMoreStages(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.STAGES, SmallTurbineBlock.MAX_STAGES));

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.SMALL_TURBINE_ITEM.get(), 2));

        helper.useBlock(relative, player);

        helper.assertTrue(helper.getBlockState(relative).getValue(SmallTurbineBlock.STAGES)
                == SmallTurbineBlock.MAX_STAGES, "a full turbine should not take another stage");
        helper.succeed();
    }
}
