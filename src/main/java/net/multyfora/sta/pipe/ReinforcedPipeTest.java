package net.multyfora.sta.pipe;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.pump.IndustrialPumpBlockEntity;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.encasing.EncasingRegistry;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.fluids.pipes.valve.FluidValveBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReinforcedPipeTest {

    @GameTest(template = "empty3x3x4")
    public static void reinforcedPipeIsARealCreatePipe(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        BlockState state = helper.getLevel().getBlockState(helper.absolutePos(relative));
        helper.assertTrue(state.is(SplittheAtom.REINFORCED_FLUID_PIPE.get()),
                "diagnostics: state=" + state + " expected sta:reinforced_fluid_pipe");
        helper.assertTrue(state.getBlock() instanceof FluidPipeBlock,
                "the reinforced pipe should still be a Create fluid pipe");
        helper.assertTrue(FluidPipeBlock.isPipe(state),
                "Create should recognise the reinforced pipe as a pipe it can connect to");
        helper.assertTrue(PipePressure.isReinforced(state), "and as one of ours");
        helper.assertTrue(PipePressure.isPipe(state), "so it is covered by the stock pipe helpers too");

        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(relative))
                        instanceof ReinforcedFluidPipeBlockEntity,
                "the reinforced pipe should bring its own block entity");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void industrialIronEncasesTheReinforcedPipe(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        BlockPos pos = helper.absolutePos(relative);
        helper.setBlock(relative, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        EncasedReinforcedPipeBlock encased = SplittheAtom.ENCASED_REINFORCED_FLUID_PIPE.get();
        helper.assertTrue(EncasingRegistry.getVariants(SplittheAtom.REINFORCED_FLUID_PIPE.get()).contains(encased)
                && encased.getCasing() == AllBlocks.INDUSTRIAL_IRON_BLOCK.get(),
                "industrial iron is the casing of the reinforced pipe");

        BlockState bare = helper.getLevel().getBlockState(pos);
        ((ReinforcedFluidPipeBlockEntity) helper.getLevel().getBlockEntity(pos)).setPressure(900.0D);
        ItemStack casing = AllBlocks.INDUSTRIAL_IRON_BLOCK.asStack();
        encased.handleEncasing(bare, helper.getLevel(), pos, casing, null, InteractionHand.MAIN_HAND, null);

        BlockState state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(state.is(encased), "the pipe is encased, it reads " + state);
        for (Direction direction : Direction.values()) {
            helper.assertTrue(state.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(direction))
                    == bare.getValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(direction)),
                    "and keeps its openings, " + direction);
        }
        helper.assertTrue(PipePressure.isReinforced(state) && !PipePressure.isPipe(state)
                && PipePressure.ratingFor(state) == HeatTuning.TANK_MAX_PRESSURE,
                "it keeps the full pressure rating and never bursts");
        helper.assertTrue(FluidPropagator.getPipe(helper.getLevel(), pos) != null, "it still carries fluid");
        helper.assertTrue(helper.getLevel().getBlockEntity(pos) instanceof ReinforcedFluidPipeBlockEntity pipe
                && pipe.getPressure() == 900.0D, "and keeps its pressure reading");

        encased.onWrenched(state, new UseOnContext(helper.getLevel(), null, InteractionHand.MAIN_HAND,
                ItemStack.EMPTY, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        BlockState wrenched = helper.getLevel().getBlockState(pos);
        helper.assertTrue(wrenched.is(SplittheAtom.REINFORCED_FLUID_PIPE.get()),
                "a wrench takes the casing off again, it reads " + wrenched);
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void ratingsDifferBetweenPipeKinds(GameTestHelper helper) {
        BlockState reinforced = SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState();
        BlockState stock = AllBlocks.FLUID_PIPE.get().defaultBlockState();

        helper.assertTrue(PipePressure.ratingFor(reinforced) == HeatTuning.TANK_MAX_PRESSURE,
                "the reinforced pipe should take the full tank pressure");
        helper.assertTrue(PipePressure.ratingFor(stock) == HeatTuning.PIPE_MAX_PRESSURE,
                "a stock Create pipe should be limited");
        helper.assertTrue(PipePressure.ratingFor(reinforced) > PipePressure.ratingFor(stock),
                "the reinforced pipe should outrank the stock pipe");
        helper.assertTrue(!PipePressure.isReinforced(stock), "a stock Create pipe is not one of ours");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void stockPipesBurstAtHighPressure(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 2, 1);
        helper.setBlock(tank, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(tank.below(), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(tank.below().below(), AllBlocks.FLUID_PIPE.get().defaultBlockState());

        BlockPos first = helper.absolutePos(tank.below());
        BlockPos second = helper.absolutePos(tank.below().below());
        helper.assertTrue(PipePressure.isPipe(helper.getLevel().getBlockState(first)),
                "the stock pipe should be in place to start with");

        ReinforcedTankBlockEntity be = tankAt(helper, helper.absolutePos(tank));
        helper.assertTrue(be != null, "tank block entity exists");

        be.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        helper.assertTrue(PipePressure.isOverPressure(helper.getLevel(), helper.absolutePos(tank),
                HeatTuning.TANK_MAX_PRESSURE), "max pressure should be over a stock pipe's rating");

        helper.runAfterDelay(HeatTuning.PIPE_BURST_INTERVAL + 40L, () -> {
            helper.assertTrue(!helper.getLevel().getBlockState(first).is(AllBlocks.FLUID_PIPE.get()),
                    "the stock pipe next to the tank should have burst");
            helper.assertTrue(!helper.getLevel().getBlockState(second).is(AllBlocks.FLUID_PIPE.get()),
                    "and the run hanging off it should have gone with it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void lowPressureLeavesStockPipesAlone(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 2, 1);
        helper.setBlock(tank, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(tank.below(), AllBlocks.FLUID_PIPE.get().defaultBlockState());

        BlockPos pipe = helper.absolutePos(tank.below());
        ReinforcedTankBlockEntity be = tankAt(helper, helper.absolutePos(tank));
        helper.assertTrue(be != null, "tank block entity exists");
        be.setPressure(HeatTuning.AMBIENT_PRESSURE);

        helper.runAfterDelay(HeatTuning.PIPE_BURST_INTERVAL * 3L, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(pipe).is(AllBlocks.FLUID_PIPE.get()),
                    "an unpressurised tank should leave a stock pipe alone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void reinforcedPipesSurviveTheSamePressure(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 2, 1);
        helper.setBlock(tank, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(tank.below(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(tank.below().below(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        BlockPos first = helper.absolutePos(tank.below());
        BlockPos second = helper.absolutePos(tank.below().below());

        ReinforcedTankBlockEntity be = tankAt(helper, helper.absolutePos(tank));
        helper.assertTrue(be != null, "tank block entity exists");
        be.setPressure(HeatTuning.TANK_MAX_PRESSURE);

        helper.runAfterDelay(HeatTuning.PIPE_BURST_INTERVAL * 3L, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(first)
                            .is(SplittheAtom.REINFORCED_FLUID_PIPE.get()),
                    "the reinforced pipe should survive a pressure that pops a stock pipe");
            helper.assertTrue(helper.getLevel().getBlockState(second)
                            .is(SplittheAtom.REINFORCED_FLUID_PIPE.get()),
                    "and so should the rest of the run");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aPipeRunTakesThePressureOfTheVesselItServes(GameTestHelper helper) {
        BlockPos tank = new BlockPos(1, 3, 1);
        helper.setBlock(tank, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(tank.below(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(tank.below().below(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(tank.below().below().below(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        ReinforcedTankBlockEntity be = tankAt(helper, helper.absolutePos(tank));
        helper.assertTrue(be != null, "tank block entity exists");
        be.setPressure(2500.0D);
        be.setTemperature(HeatTuning.TANK_HEATED_TEMPERATURE);

        helper.runAfterDelay(HeatTuning.PIPE_SCAN_INTERVAL + 40L, () -> {
            BlockPos adjacent = helper.absolutePos(tank.below());
            BlockPos far = helper.absolutePos(tank.below().below().below());

            PipePressure.Reading direct = PipePressure.at(helper.getLevel(), adjacent);
            helper.assertTrue(Math.abs(direct.pressure() - 2500.0D) < 1.0D,
                    "a pipe touching the tank should read its pressure, got " + direct.pressure());

            BlockEntity blockEntity = helper.getLevel().getBlockEntity(far);
            helper.assertTrue(blockEntity instanceof ReinforcedFluidPipeBlockEntity,
                    "the far end of the run should have a pipe block entity, got " + blockEntity);

            ReinforcedFluidPipeBlockEntity pipe = (ReinforcedFluidPipeBlockEntity) blockEntity;
            helper.assertTrue(Math.abs(pipe.getPressure() - 2500.0D) < 1.0D,
                    "pressure should propagate down the whole run, got " + pipe.getPressure());
            helper.assertTrue(pipe.getPressure() > HeatTuning.PIPE_MAX_PRESSURE,
                    "so every pipe in the run is over a stock pipe's rating");
            helper.assertTrue(pipe.isOverPressure(), "so the far pipe knows it is over pressure");
            helper.assertTrue(Math.abs(pipe.getTemperature() - HeatTuning.TANK_HEATED_TEMPERATURE) < 1.0D,
                    "the run should carry the vessel temperature, got " + pipe.getTemperature());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void steamMovesThroughAPipeRunIntoAnotherTank(GameTestHelper helper) {
        BlockPos source = new BlockPos(0, 1, 1);
        BlockPos sink = new BlockPos(2, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(sink, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(new BlockPos(1, 1, 1), AllBlocks.FLUID_PIPE.get().defaultBlockState());

        ReinforcedTankBlockEntity from = tankAt(helper, helper.absolutePos(source));
        ReinforcedTankBlockEntity to = tankAt(helper, helper.absolutePos(sink));
        helper.assertTrue(from != null && to != null, "both tanks exist");
        ReinforcedFluidTank out = from.vesselInventory();
        ReinforcedFluidTank into = to.vesselInventory();

        driveFrom(helper, new BlockPos(1, 1, 1), Direction.WEST, Direction.EAST);

        out.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        out.vaporise(4000);
        from.setPressure(HeatTuning.AMBIENT_PRESSURE);
        from.setTemperature(400.0D);
        to.setPressure(HeatTuning.AMBIENT_PRESSURE);
        to.setTemperature(400.0D);
        helper.assertTrue(out.getFluidAmount() == 0 && out.getSteamAmount() == 4000,
                "the source starts as pure steam");
        helper.assertTrue(into.getTotalAmount() == 0, "the sink starts empty");

        helper.runAfterDelay(400L, () -> {
            helper.assertTrue(into.getSteamAmount() > 0,
                    "steam should have travelled down the pipe, the sink holds " + into.getSteamAmount());
            helper.assertTrue(into.getSteam().is(StaFluids.STEAM.get()),
                    "and it should have arrived as steam, got " + into.getSteam());
            helper.assertTrue(out.getSteamAmount() < 4000,
                    "the source should have given some up, still holds " + out.getSteamAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void waterMovesThroughAPipeRunIntoAnotherTank(GameTestHelper helper) {
        BlockPos source = new BlockPos(0, 1, 1);
        BlockPos sink = new BlockPos(2, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(sink, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(new BlockPos(1, 1, 1), AllBlocks.FLUID_PIPE.get().defaultBlockState());

        ReinforcedTankBlockEntity from = tankAt(helper, helper.absolutePos(source));
        ReinforcedTankBlockEntity to = tankAt(helper, helper.absolutePos(sink));
        helper.assertTrue(from != null && to != null, "both tanks exist");

        driveFrom(helper, new BlockPos(1, 1, 1), Direction.WEST, Direction.EAST);

        from.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        helper.assertTrue(to.vesselInventory().getTotalAmount() == 0, "the sink starts empty");

        helper.runAfterDelay(400L, () -> {
            helper.assertTrue(to.vesselInventory().getFluidAmount() > 0,
                    "water should travel down the pipe, the sink holds "
                            + to.vesselInventory().getFluidAmount());
            helper.assertTrue(to.vesselInventory().getFluid().is(Fluids.WATER),
                    "and it should arrive as water");
            helper.succeed();
        });
    }


    private static void driveFrom(GameTestHelper helper, BlockPos pipe, Direction feeding, Direction feedingAway) {
        helper.onEachTick(() -> {
            FluidTransportBehaviour behaviour = BlockEntityBehaviour.get(helper.getLevel(),
                    helper.absolutePos(pipe), FluidTransportBehaviour.TYPE);
            if (behaviour == null) {
                return;
            }
            behaviour.addPressure(feeding, true, 64.0F);
            behaviour.addPressure(feedingAway, false, 64.0F);
        });
    }



    private static void spinningPump(GameTestHelper helper, BlockPos pos, Direction facing, float speed) {
        helper.setBlock(pos, AllBlocks.MECHANICAL_PUMP.get().defaultBlockState()
                .setValue(PumpBlock.FACING, facing));
        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof KineticBlockEntity kinetic) {
                kinetic.setSpeed(speed);
            }
        });
    }

    private static ReinforcedFluidTank steamIn(GameTestHelper helper, BlockPos source) {
        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(source));
        helper.assertTrue(tank != null, "the tank exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        inventory.vaporise(4000);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(400.0D);
        helper.assertTrue(inventory.getSteamAmount() == 4000, "the tank starts full of steam");
        return inventory;
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aBarePipeDoesNotVent(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(source.above(), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == 4000,
                    "a pipe with nothing driving it should vent nothing, holds "
                            + inventory.getSteamAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aSpinningOutwardPumpVents(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, 8.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() < 4000,
                    "a pump pointed at the opening and turning should drive the vapour out, "
                            + inventory.getSteamAmount() + " mB left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aPumpFacingTheTankDoesNotVent(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.DOWN, 8.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == 4000,
                    "a pump pointed back at the vessel is pushing the wrong way, "
                            + inventory.getSteamAmount() + " mB left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void aPumpSidewaysToTheTankIsNotPlumbedIn(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.EAST, 32.0F);
        BlockPos pump = helper.absolutePos(source.above());
        BlockPos tank = helper.absolutePos(source);
        helper.runAfterDelay(2L, () -> {
            List<SteamVents.Mouth> mouths = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), pump, Direction.UP, true, mouths);
            helper.assertTrue(mouths.isEmpty(), "a pump touching the tank with its side vents nothing, found " + mouths);
            helper.assertTrue(!PipePressure.joins(helper.getLevel(), tank, Direction.UP),
                    "and the vessel does not reach through its side");
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), pump.east(), 16) == null,
                    "so a pipe run behind it finds no vessel");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void aPumpFacingTheTankHoldsBackPressurisedSteam(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 0, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(source.above(), AllBlocks.MECHANICAL_PUMP.get().defaultBlockState()
                .setValue(PumpBlock.FACING, Direction.DOWN));
        helper.setBlock(source.above(2), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        BlockPos pump = helper.absolutePos(source.above());
        helper.runAfterDelay(2L, () -> {
            List<SteamVents.Mouth> mouths = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), pump, Direction.UP, true, mouths);
            helper.assertTrue(mouths.isEmpty(), "a pump facing the tank is a check valve, found " + mouths);
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), pump.above(), 16, false) == null,
                    "so the pipe past it reaches no vessel");
            helper.assertTrue(!PipePressure.scan(helper.getLevel(), pump.above(), 16).foundVessel(),
                    "and reads no vessel pressure");
            helper.setBlock(source.above(), AllBlocks.MECHANICAL_PUMP.get().defaultBlockState()
                    .setValue(PumpBlock.FACING, Direction.UP));
            List<SteamVents.Mouth> forward = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), pump, Direction.UP, true, forward);
            helper.assertTrue(!forward.isEmpty(), "turned outward it lets the steam through");
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), pump.above(), 16, false) != null,
                    "and the pipe past it reaches the vessel");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void anIndustrialPumpFilteredForAnotherFluidHoldsBackSteam(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 0, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(source.above(), SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));
        helper.setBlock(source.above(2), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        BlockPos pump = helper.absolutePos(source.above());
        helper.runAfterDelay(2L, () -> {
            IndustrialPumpBlockEntity industrial = (IndustrialPumpBlockEntity) helper.getLevel().getBlockEntity(pump);
            industrial.setFilterFluid(Fluids.WATER.builtInRegistryHolder().key().location());
            List<SteamVents.Mouth> mouths = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), pump, Direction.UP, true, mouths);
            helper.assertTrue(mouths.isEmpty(), "a water-filtered pump lets no steam out, found " + mouths);
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), pump.above(), 16, false) == null,
                    "so the pipe past it reaches no vessel");
            helper.assertTrue(!PipePressure.scan(helper.getLevel(), pump.above(), 16).foundVessel(),
                    "and reads no vessel pressure");
            industrial.setFilterFluid(StaFluids.STEAM.getId());
            List<SteamVents.Mouth> forward = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), pump, Direction.UP, true, forward);
            helper.assertTrue(!forward.isEmpty(), "filtered for steam it lets the steam through");
            industrial.setFilterFluid(null);
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), pump.above(), 16, false) != null,
                    "and with no filter the pipe past it reaches the vessel");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void aClosedValveStopsSteamVenting(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 0, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(source.above(), AllBlocks.FLUID_VALVE.get().defaultBlockState()
                .setValue(FluidValveBlock.FACING, Direction.UP).setValue(FluidValveBlock.ENABLED, false));
        helper.setBlock(source.above(2), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        BlockPos valve = helper.absolutePos(source.above());
        helper.runAfterDelay(2L, () -> {
            List<SteamVents.Mouth> mouths = new ArrayList<>();
            SteamVents.walk(helper.getLevel(), valve, Direction.UP, true, mouths);
            helper.assertTrue(mouths.isEmpty(), "a shut valve holds the steam back, found " + mouths);
            helper.assertTrue(PipePressure.nearestVessel(helper.getLevel(), valve.above(), 16, false) == null,
                    "and pressure readings stop at it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aStoppedPumpDoesNotVent(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, 0.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == 4000,
                    "an unpowered pump drives nothing, " + inventory.getSteamAmount() + " mB left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aFasterPumpVentsFaster(GameTestHelper helper) {
        BlockPos slowSource = new BlockPos(0, 1, 1);
        BlockPos fastSource = new BlockPos(2, 1, 1);
        helper.setBlock(slowSource, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(fastSource, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, slowSource.above(), Direction.UP, 16.0F);
        spinningPump(helper, fastSource.above(), Direction.UP, 64.0F);
        ReinforcedFluidTank slow = steamIn(helper, slowSource);
        ReinforcedFluidTank fast = steamIn(helper, fastSource);

        helper.runAfterDelay(80L, () -> {
            helper.assertTrue(fast.getSteamAmount() > 0 && slow.getSteamAmount() > 0,
                    "neither should be empty yet, fast " + fast.getSteamAmount() + " slow "
                            + slow.getSteamAmount());
            helper.assertTrue(fast.getSteamAmount() < slow.getSteamAmount(),
                    "a quicker shaft should drive more out, fast tank holds " + fast.getSteamAmount()
                            + " mB against the slow one's " + slow.getSteamAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aThirtyTwoRpmPumpVentsAThousandPerFiveSeconds(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, 32.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(100L, () -> {
            int gone = 4000 - inventory.getSteamAmount();
            helper.assertTrue(near(gone, 1000, 60),
                    "a shaft at the reference speed should drive about a thousand mB out over five seconds, "
                            + gone + " mB went");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void ventingCreepsOutRatherThanArrivingInLumps(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, (float) (HeatTuning.PUMP_REFERENCE_SPEED / 3.0D));
        ReinforcedFluidTank inventory = steamIn(helper, source);

        int[] firstRun = new int[1];
        helper.runAfterDelay(200L, () -> firstRun[0] = 4000 - inventory.getSteamAmount());
        helper.runAfterDelay(400L, () -> {
            int first = firstRun[0];
            int second = 4000 - inventory.getSteamAmount() - first;
            helper.assertTrue(second > 0, "it should still be venting, " + second + " mB went in the second run");
            helper.assertTrue(near(second, first, 40),
                    "the same speed over the same span should move the same amount, " + first
                            + " mB then " + second + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void plumbingTappedOffTheTopOfAColumnStillVents(GameTestHelper helper) {
        BlockPos lower = new BlockPos(1, 1, 1);
        BlockPos upper = new BlockPos(1, 2, 1);
        helper.setBlock(lower, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(upper, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, upper.above(), Direction.UP, 8.0F);

        ReinforcedTankBlockEntity controller = tankAt(helper, helper.absolutePos(lower));
        helper.assertTrue(controller != null, "the bottom tank should exist");
        helper.assertTrue(controller.isController(), "the bottom tank should be the controller");
        helper.assertTrue(controller.getHeight() == 2, "the column should be two tall");

        ReinforcedFluidTank out = steamIn(helper, lower);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(out.getSteamAmount() < 4000,
                    "a run tapped off the top of a column should vent it, " + out.getSteamAmount()
                            + " mB left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void twoPumpsOnOneVesselVentTwiceAsFast(GameTestHelper helper) {
        BlockPos source = new BlockPos(0, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, 32.0F);
        spinningPump(helper, source.east(), Direction.EAST, 32.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(100L, () -> {
            int gone = 4000 - inventory.getSteamAmount();
            helper.assertTrue(near(gone, 2000, 120),
                    "two reference-speed pumps should drive about two thousand mB out over five seconds, "
                            + gone + " mB went");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aPumpPushingBackThroughAPipeDoesNotVent(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(source.above(), AllBlocks.FLUID_PIPE.get().defaultBlockState());
        spinningPump(helper, source.above(2), Direction.DOWN, 32.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == 4000,
                    "a pump pushing back into the vessel should not vent, " + inventory.getSteamAmount()
                            + " mB left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void ventingLowersTankPressure(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, 1, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        spinningPump(helper, source.above(), Direction.UP, 32.0F);
        ReinforcedFluidTank inventory = steamIn(helper, source);

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(source));
        helper.assertTrue(tank != null, "the tank exists");
        double high = 2000.0D;
        tank.setPressure(high);
        tank.setTemperature(WaterPhysics.boilingPointKelvin(high) + 20.0D);

        helper.runAfterDelay(100L, () -> {
            helper.assertTrue(inventory.getSteamAmount() < 4000,
                    "steam should have left the vessel, still holding " + inventory.getSteamAmount());
            helper.assertTrue(tank.getPressure() < high,
                    "pressure should fall as the steam leaves, reading " + tank.getPressure());
            helper.succeed();
        });
    }

    private static boolean near(double value, double expected, double tolerance) {
        return Math.abs(value - expected) <= tolerance;
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }
}
