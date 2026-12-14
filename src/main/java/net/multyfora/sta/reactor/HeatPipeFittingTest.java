package net.multyfora.sta.reactor;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class HeatPipeFittingTest {

    @GameTest(template = "empty3x3x4", timeoutTicks = 40)
    public static void heatPipesTakeBracketsAndCopperCasing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 3; x++) {
            helper.setBlock(new BlockPos(x, 1, 1), SplittheAtom.REACTOR_HEAT_PIPE.get());
        }
        BlockPos middle = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos end = helper.absolutePos(new BlockPos(2, 1, 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(ReactorHeatPipeBlock.straight(level.getBlockState(middle)), "the middle pipe is straight");
            use(level, player, middle, AllBlocks.METAL_BRACKET.asStack());
            helper.assertTrue(bracketed(level, middle), "a bracket goes on a straight heat pipe");

            use(level, player, end, AllBlocks.COPPER_CASING.asStack());
            helper.assertTrue(level.getBlockState(end).is(SplittheAtom.ENCASED_HEAT_PIPE.get()),
                    "copper casing encases a heat pipe");
            helper.assertTrue(level.getBlockState(end).getValue(ReactorHeatPipeBlock.SIDES.get(Direction.WEST))
                    == ReactorHeatPipeBlock.Side.PIPE, "the encased pipe keeps its run");
            helper.assertTrue(HeatPipeNetwork.isHeatPipe(level, end), "and still counts as heat pipe");
            helper.assertTrue(bracketed(level, middle), "the neighbour's bracket stays on");

            use(level, player, end, AllItems.WRENCH.asStack());
            helper.assertTrue(level.getBlockState(end).is(SplittheAtom.REACTOR_HEAT_PIPE.get()),
                    "a wrench takes the casing off");
            helper.assertTrue(ReactorHeatPipeBlock.straight(level.getBlockState(middle)), "the run is still straight");

            helper.setBlock(new BlockPos(1, 2, 1), SplittheAtom.REACTOR_HEAT_PIPE.get());
            helper.runAfterDelay(3, () -> {
                helper.assertFalse(bracketed(level, middle), "a bracket comes off when the pipe turns into a tee");
                helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(1.5D),
                        item -> item.getItem().is(AllBlocks.METAL_BRACKET.asItem())).size() == 1,
                        "and drops");
                helper.succeed();
            });
        });
    }

    private static void use(ServerLevel level, Player player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        ItemInteractionResult result = level.getBlockState(pos).useItemOn(stack, level, player,
                InteractionHand.MAIN_HAND, hit);
        if (!result.consumesAction()) {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
    }

    private static boolean bracketed(ServerLevel level, BlockPos pos) {
        BracketedBlockEntityBehaviour behaviour = BlockEntityBehaviour.get(level, pos,
                BracketedBlockEntityBehaviour.TYPE);
        return behaviour != null && behaviour.isBracketPresent();
    }
}
