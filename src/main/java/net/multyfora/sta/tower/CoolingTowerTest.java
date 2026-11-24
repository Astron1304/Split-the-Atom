package net.multyfora.sta.tower;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class CoolingTowerTest {

    private static final BlockPos FOOT = new BlockPos(6, 2, 6);
    private static final int FALL = 4;

    private static BlockPos nozzle(int dx, int dz) {
        return FOOT.offset(dx, FALL + 1, dz);
    }

    private static void column(GameTestHelper helper, int dx, int dz) {
        helper.setBlock(FOOT.offset(dx, 0, dz), SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.setBlock(nozzle(dx, dz), SplittheAtom.COOLING_TOWER_SPRAY.get());
    }

    private static CoolingTowerBlockEntity at(GameTestHelper helper, BlockPos relative) {
        return helper.getBlockEntity(relative) instanceof CoolingTowerBlockEntity part ? part : null;
    }

    private static IFluidHandler handler(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(relative),
                Direction.UP);
    }

    private static FluidStack water(int amount) {
        return new FluidStack(Fluids.WATER, amount);
    }

    @GameTest(template = "empty16x32x16")
    public static void sprayedWaterRainsIntoTheBasin(GameTestHelper helper) {
        column(helper, 0, 0);
        helper.runAfterDelay(3L, () -> {
            IFluidHandler spray = handler(helper, nozzle(0, 0));
            helper.assertTrue(spray.fill(new FluidStack(StaFluids.STEAM.get(), 50), FluidAction.EXECUTE) == 0,
                    "a spray takes only water");
            int taken = spray.fill(water(80), FluidAction.EXECUTE);
            helper.assertTrue(taken == 80, "it sprays what is pumped into it, took " + taken);
            helper.assertTrue(spray.fill(water(80), FluidAction.EXECUTE) == CoolingTowerTuning.SPRAY_RATE - 80,
                    "up to its rate each tick");
            CoolingTowerBlockEntity basin = at(helper, FOOT);
            helper.assertTrue(basin.getWater() >= CoolingTowerTuning.SPRAY_RATE - 2,
                    "and the water lands in the basin below, it holds " + basin.getWater());
            helper.assertTrue(at(helper, nozzle(0, 0)).fallBelow() == FALL, "after a fall of " + FALL + " blocks");
            FluidStack drawn = handler(helper, FOOT).drain(50, FluidAction.EXECUTE);
            helper.assertTrue(drawn.is(Fluids.WATER) && drawn.getAmount() == 50, "to be pumped out of the basin");
            helper.succeed();
        });
    }

    private static void shell(GameTestHelper helper, int top, boolean roofed) {
        for (int y = 0; y <= top; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0 || (roofed && y == top)) {
                        helper.setBlock(FOOT.offset(dx, y, dz), Blocks.LIGHT_GRAY_CONCRETE);
                    }
                }
            }
        }
    }

    private static final int YARD = 41;
    private static final int YARD_TALL = 64;
    private static final int GROUND = 8;
    private static final int MIDDLE = YARD / 2;

    private static int cell(int x, int y, int z) {
        return (y * YARD + z) * YARD + x;
    }

    private static DraftField steamOver(int shellTop, boolean roofed, boolean holed) {
        byte[] solid = new byte[YARD * YARD_TALL * YARD];
        for (int y = 0; y <= GROUND; y++) {
            for (int z = 0; z < YARD; z++) {
                for (int x = 0; x < YARD; x++) {
                    solid[cell(x, y, z)] = 1;
                }
            }
        }
        int spray = GROUND + 1 + FALL;
        for (int y = GROUND + 1; y <= shellTop; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    boolean hole = holed && y > spray + 1 && y < spray + 6 && (dx == 0 || dz == 0);
                    if ((wall && !hole) || (roofed && y == shellTop)) {
                        solid[cell(MIDDLE + dx, y, MIDDLE + dz)] = 1;
                    }
                }
            }
        }
        int[] sources = new int[9];
        for (int i = 0; i < 9; i++) {
            sources[i] = cell(MIDDLE - 1 + i % 3, spray, MIDDLE - 1 + i / 3);
        }
        return DraftField.solve(0, 0, 0, YARD, YARD_TALL, YARD, solid, sources, null);
    }

    @GameTest(template = "empty16x32x16")
    public static void aShellSendsTheSteamUp(GameTestHelper helper) {
        DraftField open = steamOver(0, false, false);
        DraftField low = steamOver(GROUND + 16, false, false);
        DraftField tall = steamOver(GROUND + 46, false, false);
        helper.assertTrue(!open.choked() && open.upShare() < 0.5D && CoolingTowerBlockEntity.draftOf(open.rise())
                < CoolingTowerTuning.DRAFT_POOR, "in the open the steam spreads every way and draws poorly, it "
                        + "climbs " + open.rise() + " with " + open.upShare() + " going up");
        helper.assertTrue(low.upShare() > open.upShare() && low.rise() > open.rise() + 5.0D,
                "walls leave it nowhere to go but up, it climbs " + low.rise() + " after " + open.rise());
        helper.assertTrue(tall.rise() > low.rise() + 20.0D, "and a taller shell carries it higher, " + tall.rise()
                + " after " + low.rise());
        double warm = HeatTuning.AMBIENT_TEMPERATURE + 20.0D;
        double poorly = CoolingTowerBlockEntity.cooled(warm, FALL, CoolingTowerBlockEntity.draftOf(open.rise()));
        double better = CoolingTowerBlockEntity.cooled(warm, FALL, CoolingTowerBlockEntity.draftOf(low.rise()));
        double best = CoolingTowerBlockEntity.cooled(warm, FALL, CoolingTowerBlockEntity.draftOf(tall.rise()));
        helper.assertTrue(best < better - 0.5D && better < poorly - 0.5D, "the better the draught the cooler the "
                + "water lands: " + poorly + ", " + better + ", " + best);
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void aLeakyOrRoofedShellDrawsWorse(GameTestHelper helper) {
        DraftField tight = steamOver(GROUND + 46, false, false);
        DraftField leaky = steamOver(GROUND + 46, false, true);
        DraftField roofed = steamOver(GROUND + 46, true, false);
        helper.assertTrue(leaky.rise() < tight.rise() - 5.0D && leaky.upShare() < tight.upShare(),
                "steam escaping through holes in the shell is draught lost, it climbs " + leaky.rise() + " after "
                        + tight.rise());
        helper.assertTrue(roofed.choked() && roofed.rise() == 0.0D, "and under a roof it has no way out at all");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600, skyAccess = true)
    public static void theGameFollowsTheSteamOfABuiltTower(GameTestHelper helper) {
        column(helper, 0, 0);
        for (int y = 0; y <= 27; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        helper.setBlock(FOOT.offset(dx, y, dz), Blocks.LIGHT_GRAY_CONCRETE);
                    }
                }
            }
        }
        helper.startSequence().thenWaitUntil(() -> {
            CoolingTowerBlockEntity spray = at(helper, nozzle(0, 0));
            helper.assertTrue(spray != null && spray.isDraftMeasured() && !spray.isChoked()
                    && spray.getSteamRise() > 18.0D, "a spray in a shell should find its steam going up the shell, "
                            + "it climbs " + (spray == null ? 0.0D : spray.getSteamRise()));
        }).thenExecute(() -> helper.setBlock(FOOT.offset(0, 27, 0), Blocks.LIGHT_GRAY_CONCRETE))
                .thenWaitUntil(() -> helper.assertTrue(at(helper, nozzle(0, 0)).isChoked(),
                        "roofed over, the steam has no way out"))
                .thenExecute(() -> {
                    helper.assertTrue(handler(helper, nozzle(0, 0)).fill(water(60), FluidAction.EXECUTE) == 60,
                            "a choked tower still sprays");
                    helper.assertTrue(at(helper, FOOT).getWater() >= 59, "and fills its basin");
                }).thenSucceed();
    }

    @GameTest(template = "empty16x32x16")
    public static void aSprayNeedsABasinInItsFall(GameTestHelper helper) {
        helper.setBlock(nozzle(0, 0), SplittheAtom.COOLING_TOWER_SPRAY.get());
        helper.runAfterDelay(3L, () -> {
            helper.assertTrue(handler(helper, nozzle(0, 0)).fill(water(60), FluidAction.EXECUTE) == 0,
                    "with no basin under it a spray takes nothing");
            helper.setBlock(FOOT, SplittheAtom.COOLING_TOWER_BASIN.get());
            helper.setBlock(FOOT.above(2), Blocks.STONE);
            helper.runAfterDelay(3L, () -> {
                helper.assertTrue(handler(helper, nozzle(0, 0)).fill(water(60), FluidAction.EXECUTE) == 0,
                        "nor with a block in the way of the water");
                helper.setBlock(FOOT.above(2), Blocks.AIR);
                helper.runAfterDelay(3L, () -> {
                    helper.assertTrue(handler(helper, nozzle(0, 0)).fill(water(60), FluidAction.EXECUTE) == 60,
                            "a clear fall to a basin sets it going");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void spraysSideBySideShareTheirWater(GameTestHelper helper) {
        for (int dx = 0; dx < 3; dx++) {
            column(helper, dx, 0);
        }
        helper.runAfterDelay(3L, () -> {
            int pushed = 2 * CoolingTowerTuning.SPRAY_RATE + 50;
            int taken = handler(helper, nozzle(0, 0)).fill(water(pushed), FluidAction.EXECUTE);
            helper.assertTrue(taken == pushed, "water pumped into one spray spreads along the header, took " + taken);
            helper.assertTrue(at(helper, nozzle(2, 0)).header().size() == 3, "all three are one header");
            helper.assertTrue(handler(helper, nozzle(1, 0)).fill(water(1000), FluidAction.EXECUTE)
                    == CoolingTowerTuning.SPRAY_RATE - 50, "which sprays no more than its nozzles can");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void aBasinsCornersFollowItsDiagonalNeighbour(GameTestHelper helper) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                helper.setBlock(FOOT.offset(dx, 0, dz), SplittheAtom.COOLING_TOWER_BASIN.get());
            }
        }
        helper.assertTrue(!helper.getBlockState(FOOT).getValue(CoolingTowerBasinBlock.SOUTH_EAST),
                "a basin in a full square has no inner corner post");
        helper.setBlock(FOOT.offset(1, 0, 1), Blocks.AIR);
        helper.assertTrue(helper.getBlockState(FOOT).getValue(CoolingTowerBasinBlock.SOUTH_EAST),
                "breaking the diagonal basin puts the corner post back");
        helper.setBlock(FOOT.offset(1, 0, 1), SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.assertTrue(!helper.getBlockState(FOOT).getValue(CoolingTowerBasinBlock.SOUTH_EAST),
                "and replacing it takes the post away again");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void basinsSideBySideAreOnePool(GameTestHelper helper) {
        for (int dx = 0; dx < 3; dx++) {
            helper.setBlock(FOOT.offset(dx, 0, 0), SplittheAtom.COOLING_TOWER_BASIN.get());
        }
        helper.runAfterDelay(3L, () -> {
            BlockState middle = helper.getBlockState(FOOT.offset(1, 0, 0));
            helper.assertTrue(middle.getValue(CoolingTowerBasinBlock.joined(Direction.EAST))
                    && middle.getValue(CoolingTowerBasinBlock.joined(Direction.WEST))
                    && !middle.getValue(CoolingTowerBasinBlock.joined(Direction.NORTH)),
                    "basins drop their walls towards each other, the middle one reads " + middle);
            helper.assertTrue(!middle.getValue(CoolingTowerBasinBlock.FILLED), "and start dry");
            handler(helper, FOOT).fill(water(3000), FluidAction.EXECUTE);
            helper.runAfterDelay(100L, () -> {
                for (int dx = 0; dx < 3; dx++) {
                    int held = at(helper, FOOT.offset(dx, 0, 0)).getWater();
                    helper.assertTrue(Math.abs(held - 1000) <= 20, "water poured in one end levels out, basin " + dx
                            + " holds " + held);
                    helper.assertTrue(helper.getBlockState(FOOT.offset(dx, 0, 0)).getValue(
                            CoolingTowerBasinBlock.FILLED), "and shows in every basin");
                }
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void anInsideCornerOfThePoolGetsAPost(GameTestHelper helper) {
        helper.setBlock(FOOT, SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.setBlock(FOOT.offset(1, 0, 0), SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.setBlock(FOOT.offset(0, 0, 1), SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.runAfterDelay(3L, () -> {
            BlockState corner = helper.getBlockState(FOOT);
            helper.assertTrue(corner.getValue(CoolingTowerBasinBlock.SOUTH_EAST)
                    && !corner.getValue(CoolingTowerBasinBlock.NORTH_WEST),
                    "an L of basins closes its inside corner, the corner one reads " + corner);
            helper.setBlock(FOOT.offset(1, 0, 1), SplittheAtom.COOLING_TOWER_BASIN.get());
            helper.runAfterDelay(3L, () -> {
                BlockState filled = helper.getBlockState(FOOT);
                helper.assertTrue(!filled.getValue(CoolingTowerBasinBlock.SOUTH_EAST),
                        "and opens it again once the square is complete, it reads " + filled);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void theLongerTheFallTheCoolerTheWater(GameTestHelper helper) {
        double warm = HeatTuning.AMBIENT_TEMPERATURE + 20.0D;
        double low = CoolingTowerBlockEntity.cooled(warm, 1, 1.0D);
        double high = CoolingTowerBlockEntity.cooled(warm, CoolingTowerTuning.MAX_FALL, 1.0D);
        helper.assertTrue(CoolingTowerBlockEntity.cooled(warm, 0, 1.0D) == warm, "with no fall the water lands as warm");
        helper.assertTrue(low < warm && high < low, "a longer fall cools it further, " + low + " then " + high);
        helper.assertTrue(high > CoolingTowerTuning.WET_BULB && high < HeatTuning.AMBIENT_TEMPERATURE,
                "down past the air's own temperature but never below its wet bulb, " + high);
        helper.succeed();
    }
}
