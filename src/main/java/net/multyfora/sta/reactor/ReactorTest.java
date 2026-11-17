package net.multyfora.sta.reactor;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.nuke.NukeEffects;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReactorTest {

    private static final BlockPos CENTER = new BlockPos(7, 2, 7);

    @GameTest(template = "empty16x32x16")
    public static void rodsInsideKeepTheVatFormed(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.setBlock(CENTER.offset(1, 1, 0), SplittheAtom.CONTROL_ROD.get());

        helper.runAfterDelay(25L, () -> {
            helper.assertTrue(controller(helper).isController(), "fuel and control rods inside should not unform it");
            helper.setBlock(CENTER.offset(-1, 1, 0), SplittheAtom.STEEL_VAT.get());
            helper.runAfterDelay(25L, () -> {
                helper.assertTrue(!controller(helper).isController(), "anything else inside still should");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void bucketsFillAndEmptyTheVat(GameTestHelper helper) {
        build(helper, 1, 4);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos wall = CENTER.offset(1, 3, 1);

        helper.runAfterDelay(5L, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            helper.useBlock(wall, player);
            helper.assertTrue(controller(helper).getTank().getFluidAmount() == 1000,
                    "a water bucket on any wall should pour into the vat, it holds "
                            + controller(helper).getTank().getFluidAmount());
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "and hand back the empty bucket");

            helper.useBlock(wall, player);
            helper.assertTrue(controller(helper).getTank().isEmpty(), "an empty bucket should scoop it back out");
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET)
                    || player.getInventory().contains(new ItemStack(Items.WATER_BUCKET)), "as a water bucket");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void portsShowTheirHoles(GameTestHelper helper) {
        build(helper, 1, 4);
        helper.runAfterDelay(5L, () -> {
            var input = helper.getBlockState(CENTER.offset(-2, 2, 0));
            var output = helper.getBlockState(CENTER.offset(0, 1, 2));
            helper.assertTrue(input.getValue(SteelVatBlock.PORT) == SteelVatStructure.Port.INPUT
                    && input.getValue(SteelVatBlock.FACING) == Direction.WEST, "the west input should face west");
            helper.assertTrue(output.getValue(SteelVatBlock.PORT) == SteelVatStructure.Port.OUTPUT
                    && output.getValue(SteelVatBlock.FACING) == Direction.SOUTH, "the south output should face south");
            helper.assertTrue(helper.getBlockState(CENTER.offset(-2, 3, 0)).getValue(SteelVatBlock.PORT)
                    == SteelVatStructure.Port.NONE, "a plain wall shows no hole");

            helper.setBlock(CENTER.offset(1, 2, 1), Blocks.AIR);
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(helper.getBlockState(CENTER.offset(-2, 2, 0)).getValue(SteelVatBlock.PORT)
                        == SteelVatStructure.Port.NONE, "a broken vat closes its ports");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void submergedFuelHeatsTheWater(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.runAfterDelay(5L, () -> {
            controller(helper).getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            helper.runAfterDelay(100L, () -> {
                SteelVatBlockEntity vat = controller(helper);
                helper.assertTrue(vat.getCore().active(), "three covered rods should be running");
                helper.assertTrue(vat.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                        "and warming the water, which reads " + celsius(vat.getTemperature()));
                defuel(helper);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void dryFuelDoesNothing(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.runAfterDelay(60L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(!vat.getCore().active(), "without water to slow the neutrons the rods stay quiet");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void onlyTheCoveredPartRuns(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.runAfterDelay(5L, () -> {
            controller(helper).getTank().fill(new FluidStack(Fluids.WATER, full() / 3), FluidAction.EXECUTE);
            helper.runAfterDelay(30L, () -> {
                double power = controller(helper).getCore().power();
                helper.assertTrue(Math.abs(power - ReactorTuning.ROD_POWER) < 1.0D,
                        "a third full covers exactly the bottom rod, expected " + ReactorTuning.ROD_POWER
                                + " got " + power);
                defuel(helper);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void controlRodsThrottleTheCore(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 1);
        helper.setBlock(CENTER.offset(1, 1, 0), SplittheAtom.CONTROL_ROD.get());
        helper.runAfterDelay(5L, () -> {
            controller(helper).getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            helper.runAfterDelay(30L, () -> {
                double power = controller(helper).getCore().power();
                double expected = ReactorTuning.ROD_POWER * (1.0D - ReactorTuning.CONTROL_ABSORPTION_SIDE);
                helper.assertTrue(Math.abs(power - expected) < 1.0D,
                        "one control rod beside it should take half, expected " + expected + " got " + power);

                helper.setBlock(CENTER.offset(-1, 1, 0), SplittheAtom.CONTROL_ROD.get());
                helper.runAfterDelay(30L, () -> {
                    helper.assertTrue(!controller(helper).getCore().active(),
                            "two either side should shut it down, it still makes "
                                    + controller(helper).getCore().power());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void aCoreWithNothingToStopItRunsAwayUntilARodGoesIn(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.runAfterDelay(5L, () -> {
            controller(helper).fillWithWater(1.0F);
            helper.runAfterDelay(80L, () -> {
                SteelVatBlockEntity vat = controller(helper);
                helper.assertTrue(vat.getExcursion() > 0, "with every control rod out the core should run away");
                helper.setBlock(CENTER.offset(1, 1, 0), SplittheAtom.CONTROL_ROD.get());
                helper.runAfterDelay(30L, () -> {
                    helper.assertTrue(controller(helper).getExcursion() == 0,
                            "a control rod beside the fuel should stop it, still at "
                                    + controller(helper).getExcursion());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 1200)
    public static void aRunawayCoreMeltsDownIntoANuclearBlast(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        int before = NukeEffects.active().size();
        helper.runAfterDelay(5L, () -> controller(helper).fillWithWater(1.0F));
        helper.succeedWhen(() -> {
            helper.assertTrue(NukeEffects.active().size() > before, "still running away");
            float power = NukeEffects.active().stream().reduce((a, b) -> b).orElseThrow().power();
            NukeEffects.clearAll(helper.getLevel().getServer());
            float expected = ReactorTuning.meltdownYield(3.0D * ReactorTuning.ROD_POWER);
            helper.assertTrue(Math.abs(power - expected) < 0.05F * expected,
                    "the yield should follow the core's power, expected " + expected + " got " + power);
            helper.assertBlockNotPresent(SplittheAtom.FUEL_ROD.get(), CENTER.offset(0, 1, 0));
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void fillSetsTheWaterToAFraction(GameTestHelper helper) {
        build(helper, 1, 4);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.LAVA, 2000), FluidAction.EXECUTE);
            int half = vat.fillWithWater(0.5F);
            helper.assertTrue(half == Math.round(full() * 0.5F) && vat.getTank().getFluid().is(Fluids.WATER),
                    "half should swap the lava for " + Math.round(full() * 0.5F) + " mB of water, it holds " + half
                            + " of " + vat.getTank().getFluid().getHoverName().getString());
            int quarter = ((SteelVatBlockEntity) helper.getBlockEntity(CENTER.offset(2, 2, 0))).fillWithWater(0.25F);
            helper.assertTrue(quarter == Math.round(full() * 0.25F),
                    "a wall block should drain it to a quarter, it holds " + quarter);
            helper.assertTrue(vat.fillWithWater(1.0F) == full() && vat.fillWithWater(0.0F) == 0,
                    "full and empty should hit the ends exactly");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void glowCanBeForcedOffWhileTheCoreRuns(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 3);
        helper.runAfterDelay(5L, () -> {
            controller(helper).fillWithWater(1.0F);
            helper.runAfterDelay(30L, () -> {
                SteelVatBlockEntity vat = controller(helper);
                helper.assertTrue(vat.getGlow().active(), "a running core glows on its own");
                vat.setGlowMode(SteelVatBlockEntity.GlowMode.OFF);
                helper.runAfterDelay(30L, () -> {
                    helper.assertTrue(!vat.getGlow().active() && vat.getCore().active(),
                            "forced off, the glow goes out but the core keeps running");
                    helper.assertTrue(vat.setGlowMode(SteelVatBlockEntity.GlowMode.AUTO).active(),
                            "back on auto it follows the core again");
                    defuel(helper);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void glowCanBeForcedOnOverAShutDownCore(GameTestHelper helper) {
        build(helper, 1, 4);
        fuelColumn(helper, 0, 0, 1);
        helper.setBlock(CENTER.offset(1, 1, 0), SplittheAtom.CONTROL_ROD.get());
        helper.setBlock(CENTER.offset(-1, 1, 0), SplittheAtom.CONTROL_ROD.get());
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(!vat.setGlowMode(SteelVatBlockEntity.GlowMode.ON).active(),
                    "with no water over the fuel there is nothing to light");
            vat.fillWithWater(1.0F);
            helper.runAfterDelay(30L, () -> {
                helper.assertTrue(!vat.getCore().active(), "the control rods keep the core shut down");
                helper.assertTrue(vat.getGlow().active(), "but the forced glow lights once the fuel is under water");
                vat.setGlowMode(SteelVatBlockEntity.GlowMode.AUTO);
                helper.assertTrue(!vat.getGlow().active(), "and goes out again on auto");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void overheatedWaterBoilsOff(GameTestHelper helper) {
        build(helper, 1, 4);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, 10000), FluidAction.EXECUTE);
            vat.setTemperature(420.0D);
            helper.runAfterDelay(30L, () -> {
                double boiling = WaterPhysics.boilingPointKelvin(HeatTuning.AMBIENT_PRESSURE);
                helper.assertTrue(vat.getTemperature() <= boiling + 0.5D,
                        "an open vat can't hold water past boiling, it reads " + celsius(vat.getTemperature()));
                helper.assertTrue(vat.getTank().getFluidAmount() < 10000,
                        "the extra heat should have gone into boiling some off");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void aSteamGeneratorDrawsTheCoreDown(GameTestHelper helper) {
        build(helper, 1, 4);
        BlockPos pipe = CENTER.offset(0, 1, 3);
        BlockPos vessel = pipe.south();
        helper.setBlock(pipe, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(vessel, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(vessel.above(), SplittheAtom.REINFORCED_TANK.get());
        ReactorPlantTest.coldLeg(helper, CENTER);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            vat.setTemperature(360.0D);
            ReinforcedTankBlockEntity tank = (ReinforcedTankBlockEntity) helper.getBlockEntity(vessel);
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
            tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

            helper.runAfterDelay(200L, () -> {
                double passive = HeatTuning.AMBIENT_TEMPERATURE + (360.0D - HeatTuning.AMBIENT_TEMPERATURE)
                        * Math.pow(1.0D - ReactorTuning.HEAT_LOSS_PER_TICK, 200);
                helper.assertTrue(tank.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 5.0D,
                        "the vessel on the vat's heat pipe should be warmed, it reads "
                                + celsius(tank.getTemperature()));
                double lost = (passive - vat.getTemperature()) * vat.getTank().getFluidAmount();
                double gained = (tank.getTemperature() - HeatTuning.AMBIENT_TEMPERATURE)
                        * tank.vesselInventory().getFluidAmount();
                helper.assertTrue(lost > 0.5D * gained,
                        "and that heat should come out of the vat, which reads " + celsius(vat.getTemperature())
                                + " against " + celsius(passive) + " from losses alone");
                helper.succeed();
            });
        });
    }

    private static int full() {
        return 15 * FluidTankBlockEntity.getCapacityMultiplier();
    }

    private static String celsius(double kelvin) {
        return String.format(Locale.ROOT, "%.2f C", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static void fuelColumn(GameTestHelper helper, int dx, int dz, int rods) {
        for (int y = 1; y <= rods; y++) {
            helper.setBlock(CENTER.offset(dx, y, dz), SplittheAtom.FUEL_ROD.get());
        }
    }

    private static void defuel(GameTestHelper helper) {
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(CENTER.offset(0, y, 0), Blocks.AIR);
        }
    }

    private static SteelVatBlockEntity controller(GameTestHelper helper) {
        return helper.getBlockEntity(CENTER) instanceof SteelVatBlockEntity vat ? vat : null;
    }

    private static void build(GameTestHelper helper, int radius, int height) {
        for (int y = 0; y < height; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    boolean part = y == 0 ? SteelVatStructure.inFootprint(dx, dz, radius)
                            : SteelVatStructure.isWall(dx, dz, radius);
                    if (part) {
                        helper.setBlock(CENTER.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
    }
}
