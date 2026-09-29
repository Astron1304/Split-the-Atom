package net.multyfora.sta.tank;

import com.simibubi.create.api.boiler.BoilerHeater;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReinforcedTankConnectionTest {

    @GameTest(template = "empty3x3x4")
    public static void tanksMergeVertically(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        BlockPos base = helper.absolutePos(relative);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.above(), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        var state = helper.getLevel().getBlockState(base);
        var beType = SplittheAtom.REINFORCED_TANK_ENTITY.get();
        helper.assertTrue(state.is(SplittheAtom.REINFORCED_TANK.get()),
                "diagnostics: state=" + state + " expected sta:reinforced_tank");

        ReinforcedTankBlockEntity lower = tankAt(helper, base);
        ReinforcedTankBlockEntity upper = tankAt(helper, base.above());
        helper.assertTrue(lower != null, "bottom tank block entity exists");
        helper.assertTrue(upper != null, "top tank block entity exists");

        helper.assertTrue(lower.isController(),
                "the bottom tank should be the controller of the assembly");
        helper.assertTrue(upper.getControllerBE() == lower,
                "the top tank should point at the same controller as the bottom one");
        helper.assertTrue(lower.getHeight() == 2,
                "the merged tank should be 2 blocks tall, got " + lower.getHeight());

        lower.setPressure(1000.0D);
        upper.setTemperature(473.15D);
        helper.assertTrue(upper.getPressure() == 1000.0D,
                "pressure set on the controller should be visible from the top tank");
        helper.assertTrue(Math.abs(upper.getTemperature() - 473.15D) < 1.0E-6D,
                "temperature set on the controller should be visible from the top tank");

        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void tankCoolsAfterBoilingAway(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        helper.assertTrue(tank.isController(), "a lone tank is its own controller");

        int capacity = tank.getVesselTank().getCapacity();
        tank.getVesselTank().fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(420.0D);

        helper.assertTrue(!tank.isEmpty(), "the tank holds water");
        helper.assertTrue(tank.isBoiling(),
                "420 K is above the " + tank.getBoilingPoint() + " K boiling point at atmospheric pressure");

        helper.runAfterDelay(HeatTuning.BOIL_DURATION_TICKS + 5L, () -> {
            helper.assertTrue(tank.getVesselTank().getFluidAmount() == 0,
                    "the whole tank should have boiled away, still holding "
                            + tank.getVesselTank().getFluidAmount() + " mB");
            double now = tank.getTemperature();
            helper.assertTrue(now > HeatTuning.AMBIENT_TEMPERATURE,
                    "the residual heat should not vanish in a single tick, got " + celsius(now));
            helper.assertTrue(now < tank.getBoilingPoint(),
                    "the reading should have started falling off the boiling point, got " + celsius(now));
        });

        helper.runAfterDelay(HeatTuning.BOIL_DURATION_TICKS + 300L, () -> {
            helper.assertTrue(near(tank.getTemperature(), HeatTuning.AMBIENT_TEMPERATURE),
                    "with nothing heating it the tank should end up back at ambient, got "
                            + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void fillLevelDoesNotChangeTemperature(GameTestHelper helper) {
        BlockPos full = new BlockPos(0, 2, 1);
        BlockPos dribble = new BlockPos(2, 2, 1);
        helper.setBlock(full, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(dribble, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity fullTank = tankAt(helper, helper.absolutePos(full));
        ReinforcedTankBlockEntity dribbleTank = tankAt(helper, helper.absolutePos(dribble));
        helper.assertTrue(fullTank != null && dribbleTank != null, "both tanks exist");

        fullTank.getVesselTank().fill(new FluidStack(Fluids.WATER, fullTank.getVesselTank().getCapacity()),
                FluidAction.EXECUTE);
        dribbleTank.getVesselTank().fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE);
        fullTank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        dribbleTank.setPressure(HeatTuning.TANK_MAX_PRESSURE);

        helper.runAfterDelay(5L, () -> {
            helper.setBlock(full.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            helper.setBlock(dribble.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        });

        helper.runAfterDelay(800L, () -> {
            helper.assertTrue(near(fullTank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "a full tank should hold 50 C, got " + celsius(fullTank.getTemperature()));
            helper.assertTrue(near(dribbleTank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "a tank holding 1 mB should hold the same 50 C as a full one, got "
                            + celsius(dribbleTank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void passiveHeaterHoldsFifty(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        tank.getVesselTank().fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

        helper.runAfterDelay(60L, () -> {
            helper.assertTrue(!tank.isHeated(), "nothing under the tank yet");
            helper.assertTrue(tank.getTemperature() == HeatTuning.AMBIENT_TEMPERATURE,
                    "with no heater the temperature should not move, got " + celsius(tank.getTemperature()));
            helper.setBlock(relative.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        });

        helper.runAfterDelay(800L, () -> {
            BlockPos under = helper.absolutePos(relative.below());
            helper.assertTrue(BoilerHeater.findHeat(helper.getLevel(), under,
                            helper.getLevel().getBlockState(under)) == BoilerHeater.PASSIVE_HEAT,
                    "magma should register as a passive boiler heater");
            helper.assertTrue(tank.isHeated(), "the tank should see the magma below it");
            helper.assertTrue(near(tank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "passive heat should hold 50 C, got " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void heatMagnitudeMapsToTemperature(GameTestHelper helper) {
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.NO_HEAT) == 0.0D,
                "no heat source should not hold the tank at anything");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.PASSIVE_HEAT)
                == HeatTuning.TANK_PASSIVE_TEMPERATURE, "passive heat should hold 50 C");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(1) == HeatTuning.TANK_HEATED_TEMPERATURE,
                "a lit burner should hold 120 C");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(2)
                == HeatTuning.TANK_SUPERHEATED_TEMPERATURE, "a seething burner should hold 180 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.PASSIVE_HEAT) - 273.15D,
                50.0D), "passive target should be 50 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(1) - 273.15D, 120.0D),
                "heated target should be 120 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(2) - 273.15D, 180.0D),
                "superheated target should be 180 C");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void nonControllerBlockCarriesVesselState(GameTestHelper helper) {
        BlockPos lower = new BlockPos(1, 1, 1);
        helper.setBlock(lower, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(lower.above(), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity controller = tankAt(helper, helper.absolutePos(lower));
        ReinforcedTankBlockEntity top = tankAt(helper, helper.absolutePos(lower.above()));
        helper.assertTrue(controller != null && top != null, "both tanks exist");
        helper.assertTrue(!top.isController(), "the top tank should not be the controller");

        controller.setPressure(1234.5D);
        controller.setTemperature(456.0D);

        CompoundTag tag = top.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(tag.contains("Pressure", Tag.TAG_DOUBLE),
                "the top tank's tag should carry a pressure, got " + tag);
        helper.assertTrue(Math.abs(tag.getDouble("Pressure") - 1234.5D) < 1.0E-6D,
                "the top tank's tag should carry the controller's pressure, got "
                        + tag.getDouble("Pressure"));
        helper.assertTrue(Math.abs(tag.getDouble("Temperature") - 456.0D) < 1.0E-6D,
                "the top tank's tag should carry the controller's temperature, got "
                        + tag.getDouble("Temperature"));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void creativeTabHoldsTheTank(GameTestHelper helper) {
        CreativeModeTab tab = SplittheAtom.MAIN_TAB.get();
        helper.assertTrue(tab.getType() == CreativeModeTab.Type.CATEGORY, "the mod gets its own tab");
        helper.assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab) != null,
                "the tab should be registered");

        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(),
                true, helper.getLevel().registryAccess()));
        helper.assertTrue(tab.hasAnyItems(), "the tab should not be empty or it stays hidden");
        helper.assertTrue(tab.getIconItem().is(SplittheAtom.REINFORCED_TANK_ITEM.get()),
                "the tab icon should be the reinforced tank");
        helper.succeed();
    }

    private static boolean near(double actual, double expected) {
        return Math.abs(actual - expected) < 1.0D;
    }

    private static String celsius(double kelvin) {
        return String.format(java.util.Locale.ROOT, "%.2f", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos pos) {
        BlockEntity be = helper.getLevel().getBlockEntity(pos);
        return be instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }
}
