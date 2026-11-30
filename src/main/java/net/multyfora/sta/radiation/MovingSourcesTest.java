package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class MovingSourcesTest {

    private static final String TEMPLATE = "empty16x32x16";
    private static final int WASTE = 512;

    private static void drum(GameTestHelper helper, BlockPos rel) {
        helper.setBlock(rel, SplittheAtom.NUCLEAR_WASTE_DRUM.get());
        ((WasteDrumBlockEntity) helper.getBlockEntity(rel)).setWaste(WASTE);
    }

    private static boolean sourceNear(List<SourceCache.Point> points, Vec3 at) {
        return points.stream().anyMatch(p -> p.pos().distanceTo(at) < 0.75D && p.emission().total() > 0.0D);
    }

    @GameTest(template = TEMPLATE, batch = "radiation_contraption", timeoutTicks = 400)
    public static void aContraptionCarriesItsSourcesAndItsCargoShields(GameTestHelper helper) {
        BlockPos piston = new BlockPos(7, 4, 7);
        for (int i = 1; i <= 3; i++) {
            helper.setBlock(piston.below(i), AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                    .setValue(BlockStateProperties.FACING, Direction.UP));
        }
        helper.setBlock(piston, AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.UP)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        helper.setBlock(piston.above(), SplittheAtom.FUEL_ROD.get());
        helper.setBlock(piston.above(2), Blocks.IRON_BLOCK);
        helper.setBlock(piston.above(3), Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(piston.above(3)))
                .setItem(0, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 16));
        BlockPos motor = piston.east();
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.WEST));
        helper.runAfterDelay(2L, () -> {
            if (helper.getBlockEntity(motor) instanceof CreativeMotorBlockEntity creative) {
                creative.generatedSpeed.setValue(8);
            }
        });
        ServerLevel level = helper.getLevel();
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(16.0D, 32.0D, 16.0D);
        long[] since = {-1L};
        helper.onEachTick(() -> {
            List<AbstractContraptionEntity> moving = level.getEntitiesOfClass(AbstractContraptionEntity.class, area);
            if (moving.isEmpty()) {
                return;
            }
            if (since[0] < 0L) {
                since[0] = level.getGameTime();
            }
            if (level.getGameTime() - since[0] < 45L) {
                return;
            }
            AbstractContraptionEntity entity = moving.get(0);
            BlockPos rod = null;
            BlockPos chest = null;
            for (Map.Entry<BlockPos, StructureBlockInfo> block : entity.getContraption().getBlocks().entrySet()) {
                if (block.getValue().state().is(SplittheAtom.FUEL_ROD.get())) {
                    rod = block.getKey();
                } else if (block.getValue().state().is(Blocks.CHEST)) {
                    chest = block.getKey();
                }
            }
            helper.assertTrue(rod != null && chest != null, "the rod and the chest should ride the contraption");
            Vec3 rodAt = entity.toGlobalVector(Vec3.atCenterOf(rod), 1.0F);
            Vec3 chestAt = entity.toGlobalVector(Vec3.atCenterOf(chest), 1.0F);
            List<SourceCache.Point> points = RadiationExposure.gather(level, rodAt, 8, 64);
            String found = " found " + points.stream().map(SourceCache.Point::pos).toList();
            helper.assertTrue(sourceNear(points, rodAt), "the rod should emit where it rides, " + rodAt + found);
            helper.assertTrue(sourceNear(points, chestAt), "the waste in the chest should too, " + chestAt + found);
            List<MovingFrame> frames = Shielding.frames(level, new AABB(rodAt, rodAt).inflate(8.0D));
            double shielded = Shielding.rayDepth(level, rodAt, rodAt.add(0.0D, 3.0D, 0.0D), frames);
            double open = Shielding.rayDepth(level, rodAt, rodAt.add(3.0D, 0.0D, 0.0D), frames);
            helper.assertTrue(shielded > 0.5D, "the iron riding above should shield, depth " + shielded);
            helper.assertTrue(open < 0.1D, "nothing rides beside the rod, depth " + open);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "radiation_sable")
    public static void aDrumOnAShipEmitsWhereTheShipIs(GameTestHelper helper) {
        if (!SableCompat.loaded()) {
            helper.succeed();
            return;
        }
        BlockPos rel = new BlockPos(7, 10, 7);
        drum(helper, rel);
        helper.setBlock(rel.above(), Blocks.IRON_BLOCK);
        ServerLevel level = helper.getLevel();
        BlockPos drumAt = helper.absolutePos(rel);
        BlockPos ironAt = helper.absolutePos(rel.above());
        List<BlockPos> blocks = new ArrayList<>(List.of(drumAt, ironAt));
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, drumAt, blocks,
                new BoundingBox3i(drumAt, ironAt));
        helper.assertTrue(ship != null, "the ship should assemble");
        BlockPos plotDrum = ship.getPlot().getCenterBlock();
        helper.runAfterDelay(2L, () -> {
            helper.assertTrue(level.getBlockState(plotDrum).is(SplittheAtom.NUCLEAR_WASTE_DRUM.get()),
                    "the drum should be aboard at " + plotDrum);
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atCenterOf(plotDrum));
            List<SourceCache.Point> points = RadiationExposure.gather(level, at, 8, 64);
            helper.assertTrue(sourceNear(points, at), "the drum should emit at the ship, " + at + ", found "
                    + points.stream().map(SourceCache.Point::pos).toList());
            Vec3 top = ship.logicalPose().transformPosition(Vec3.atCenterOf(plotDrum.above(3)));
            Vec3 side = ship.logicalPose().transformPosition(Vec3.atCenterOf(plotDrum.east(3)));
            List<MovingFrame> frames = Shielding.frames(level, new AABB(at, at).inflate(8.0D));
            double shielded = Shielding.rayDepth(level, at, top, frames);
            double open = Shielding.rayDepth(level, at, side, frames);
            helper.assertTrue(shielded > 0.5D, "the iron aboard should shield, depth " + shielded);
            helper.assertTrue(open < 0.1D, "nothing is aboard beside the drum, depth " + open);
            helper.succeed();
        });
    }
}
