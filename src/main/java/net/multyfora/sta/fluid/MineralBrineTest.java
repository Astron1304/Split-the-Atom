package net.multyfora.sta.fluid;

import com.simibubi.create.content.fluids.FluidReactions;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class MineralBrineTest {

    @GameTest(template = "empty3x3x4")
    public static void flowingLavaBesideBrineSetsPegmatite(GameTestHelper helper) {
        floor(helper);
        BlockPos brine = new BlockPos(0, 2, 1);
        BlockPos lava = new BlockPos(1, 2, 1);
        helper.setBlock(brine, StaFluids.MINERAL_BRINE_BLOCK.get().defaultBlockState());
        helper.setBlock(lava, Fluids.FLOWING_LAVA.getFlowing(4, false).createLegacyBlock());
        helper.succeedWhen(() -> helper.assertBlockPresent(SplittheAtom.PEGMATITE.get(), lava));
    }

    @GameTest(template = "empty3x3x4")
    public static void lavaSourceBesideBrineSetsObsidian(GameTestHelper helper) {
        floor(helper);
        BlockPos brine = new BlockPos(0, 2, 1);
        BlockPos lava = new BlockPos(1, 2, 1);
        helper.setBlock(brine, StaFluids.MINERAL_BRINE_BLOCK.get().defaultBlockState());
        helper.setBlock(lava, Blocks.LAVA.defaultBlockState());
        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.OBSIDIAN, lava));
    }

    @GameTest(template = "empty3x3x4")
    public static void lavaMeetingBrineInAPipeSetsPegmatite(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        FluidReactions.handlePipeFlowCollision(helper.getLevel(), pos,
                new FluidStack(Fluids.LAVA, 1000), new FluidStack(StaFluids.MINERAL_BRINE.get(), 1000));
        helper.assertTrue(helper.getLevel().getBlockState(pos).is(SplittheAtom.PEGMATITE.get()),
                "lava meeting brine in a pipe should leave pegmatite");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void pipeSpillsBetweenLavaAndBrineSetPegmatite(GameTestHelper helper) {
        BlockPos first = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos second = helper.absolutePos(new BlockPos(2, 2, 1));
        FluidReactions.handlePipeSpillCollision(helper.getLevel(), first, Fluids.LAVA,
                StaFluids.MINERAL_BRINE.get().defaultFluidState());
        FluidReactions.handlePipeSpillCollision(helper.getLevel(), second, StaFluids.MINERAL_BRINE.get(),
                Fluids.FLOWING_LAVA.getFlowing(4, false));
        helper.assertTrue(helper.getLevel().getBlockState(first).is(SplittheAtom.PEGMATITE.get()),
                "a lava pipe spilling into brine should leave pegmatite");
        helper.assertTrue(helper.getLevel().getBlockState(second).is(SplittheAtom.PEGMATITE.get()),
                "a brine pipe spilling into flowing lava should leave pegmatite");
        helper.succeed();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
                helper.setBlock(new BlockPos(x, 2, z), z == 1 ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState());
            }
        }
    }
}
