package net.multyfora.sta.turbine;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.SteamCycle;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.pump.IndustrialPumpBlockEntity;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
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

    @GameTest(template = "empty3x3x4")
    public static void aBigTurbineTakesNoMoreStages(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.BIG_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.STAGES, BigTurbineBlock.MAX_STAGES));

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.BIG_TURBINE_ITEM.get(), 2));

        helper.useBlock(relative, player);

        helper.assertTrue(helper.getBlockState(relative).getValue(SmallTurbineBlock.STAGES)
                == BigTurbineBlock.MAX_STAGES, "a big turbine should not take another stage");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void theTurbineIsSolidForPlayers(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());

        BlockState state = helper.getBlockState(relative);
        helper.assertTrue(!state.getCollisionShape(helper.getLevel(), helper.absolutePos(relative)).isEmpty(),
                "the turbine should collide with players");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void theBigTurbineCannotBeStacked(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.BIG_TURBINE.get().defaultBlockState());

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.BIG_TURBINE_ITEM.get(), 2));

        helper.useBlock(relative, player);

        BlockState state = helper.getBlockState(relative);
        helper.assertTrue(state.is(SplittheAtom.BIG_TURBINE.get()), "the big turbine should still be standing");
        helper.assertTrue(state.getValue(SmallTurbineBlock.STAGES) == BigTurbineBlock.MAX_STAGES,
                "the big turbine should not stack another stage, reading "
                        + state.getValue(SmallTurbineBlock.STAGES));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void steamMakesTheBigTurbineSpin(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.BIG_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity,
                "the big turbine should share the turbine block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, null);
        helper.assertTrue(handler != null, "the big turbine should accept a fluid connection");

        int filled = handler.fill(new FluidStack(StaFluids.STEAM.get(), 800), FluidAction.EXECUTE);
        helper.assertTrue(filled == 800, "the big turbine should take steam, took " + filled);

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 5, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                    "steam should set the big turbine turning, reading " + turbine.getGeneratedSpeed());
            helper.assertTrue(turbine.calculateAddedStressCapacity() > 0.0F,
                    "the big turbine should provide stress capacity, reading "
                            + turbine.calculateAddedStressCapacity());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void pressurisedSteamMakesTheTurbineSpin(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity, "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, null);
        helper.assertTrue(handler != null, "the turbine should accept a fluid connection");

        int filled = handler.fill(new FluidStack(StaFluids.STEAM.get(), 800), FluidAction.EXECUTE);
        helper.assertTrue(filled == 800, "the turbine should take steam, took " + filled);

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 5, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                    "steam arriving should set the turbine turning, reading " + turbine.getGeneratedSpeed());
            helper.assertTrue(turbine.getSpeed() != 0.0F,
                    "the turbine should hand that rotation to its network, reading " + turbine.getSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void waterDoesNotTurnTheTurbine(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity, "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, null);
        helper.assertTrue(handler != null, "the turbine should accept a fluid connection");

        int filled = handler.fill(new FluidStack(Fluids.WATER, 800), FluidAction.EXECUTE);
        helper.assertTrue(filled == 0, "the turbine should refuse water, took " + filled);

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 5, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() == 0.0F,
                    "water should not turn the turbine, reading " + turbine.getGeneratedSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void theTurbineOnlyTakesSteamAlongItsShaft(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        IFluidHandler alongShaft = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute,
                Direction.UP);
        helper.assertTrue(alongShaft != null, "the turbine should expose its handler on the shaft end");
        FluidStack request = new FluidStack(StaFluids.STEAM.get(), 200);
        helper.assertTrue(alongShaft.fill(request, FluidAction.SIMULATE) == 200,
                "steam pushed down the shaft should simulate as taken");
        helper.assertTrue(alongShaft.fill(request, FluidAction.EXECUTE) == 200,
                "and the executed fill should match the simulation");

        IFluidHandler acrossShaft = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute,
                Direction.NORTH);
        helper.assertTrue(acrossShaft != null, "the turbine should still answer beside the shaft");
        helper.assertTrue(acrossShaft.fill(request, FluidAction.SIMULATE) == 0,
                "steam pushed at the turbine's side should not simulate as taken");
        helper.assertTrue(acrossShaft.fill(request, FluidAction.EXECUTE) == 0,
                "and should not be taken, keeping the simulation honest");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aPumpDrivesSteamThroughAPipeIntoTheTurbine(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos pipePos = new BlockPos(1, 2, 1);
        BlockPos turbinePos = new BlockPos(1, 3, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(pipePos, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));

        BlockEntity tankBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        helper.assertTrue(tankBlockEntity instanceof ReinforcedTankBlockEntity,
                "the vessel should have a block entity");
        ReinforcedTankBlockEntity vessel = (ReinforcedTankBlockEntity) tankBlockEntity;
        ReinforcedFluidTank contents = vessel.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        vessel.setTemperature(400.0D);
        helper.assertTrue(contents.getSteamAmount() == 4000, "the vessel should start full of steam");

        BlockEntity turbineBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(turbinePos));
        helper.assertTrue(turbineBlockEntity instanceof SmallTurbineBlockEntity,
                "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) turbineBlockEntity;

        boolean[] drewSteam = { false };
        helper.onEachTick(() -> {
            if (!(helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump)) {
                return;
            }
            pump.setSpeed(32.0F);
            FluidTransportBehaviour pipe = BlockEntityBehaviour.get(helper.getLevel(),
                    helper.absolutePos(pipePos), FluidTransportBehaviour.TYPE);
            if (pipe != null && !pipe.hasAnyPressure()) {
                pump.updatePressureChange();
            }
            if (contents.getSteamAmount() < 4000) {
                drewSteam[0] = true;
            }
            if (contents.getSteamAmount() < 2000) {
                contents.fillSteam(4000, FluidAction.EXECUTE);
            }
        });

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(drewSteam[0], "the pump should have drawn steam out of the vessel");
            helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                    "the steam from the pump should turn the turbine, reading " + turbine.getGeneratedSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aPumpBlowingItsPlumeAtTheTurbineTurnsIt(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos turbinePos = new BlockPos(1, 3, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));

        BlockEntity tankBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        helper.assertTrue(tankBlockEntity instanceof ReinforcedTankBlockEntity,
                "the vessel should have a block entity");
        ReinforcedTankBlockEntity vessel = (ReinforcedTankBlockEntity) tankBlockEntity;
        ReinforcedFluidTank contents = vessel.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        vessel.setTemperature(400.0D);

        BlockEntity turbineBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(turbinePos));
        helper.assertTrue(turbineBlockEntity instanceof SmallTurbineBlockEntity,
                "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) turbineBlockEntity;

        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(32.0F);
            }
            if (contents.getSteamAmount() < 2000) {
                contents.fillSteam(4000, FluidAction.EXECUTE);
            }
        });

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                    "the steam plume blown at the turbine should turn it, reading "
                            + turbine.getGeneratedSpeed());
            helper.assertTrue(turbine.calculateAddedStressCapacity() > 0.0F,
                    "a turning turbine should provide stress capacity, reading "
                            + turbine.calculateAddedStressCapacity());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aPlumeTurnsEveryTurbineAlongIt(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos firstPos = new BlockPos(1, 2, 1);
        BlockPos secondPos = new BlockPos(1, 3, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(firstPos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(secondPos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));

        BlockEntity tankBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        helper.assertTrue(tankBlockEntity instanceof ReinforcedTankBlockEntity,
                "the vessel should have a block entity");
        ReinforcedTankBlockEntity vessel = (ReinforcedTankBlockEntity) tankBlockEntity;
        ReinforcedFluidTank contents = vessel.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        vessel.setTemperature(400.0D);

        BlockEntity firstBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(firstPos));
        BlockEntity secondBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(secondPos));
        helper.assertTrue(firstBlockEntity instanceof SmallTurbineBlockEntity
                        && secondBlockEntity instanceof SmallTurbineBlockEntity,
                "both turbines should have block entities");
        SmallTurbineBlockEntity first = (SmallTurbineBlockEntity) firstBlockEntity;
        SmallTurbineBlockEntity second = (SmallTurbineBlockEntity) secondBlockEntity;

        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(32.0F);
            }
            if (contents.getSteamAmount() < 2000) {
                contents.fillSteam(4000, FluidAction.EXECUTE);
            }
        });

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(first.getGeneratedSpeed() != 0.0F,
                    "the nearest turbine should turn, reading " + first.getGeneratedSpeed());
            helper.assertTrue(second.getGeneratedSpeed() != 0.0F,
                    "the turbine behind it should turn as well, reading " + second.getGeneratedSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void addingAStageRaisesTheProvidedStress(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity, "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, null);
        helper.assertTrue(handler != null, "the turbine should accept a fluid connection");
        helper.onEachTick(() -> handler.fill(new FluidStack(StaFluids.STEAM.get(), 800), FluidAction.EXECUTE));

        helper.runAfterDelay(30L, () -> {
            float before = turbine.getOrCreateNetwork().calculateCapacity();
            helper.assertTrue(before > 0.0F, "the spinning turbine should supply stress, reading " + before);

            helper.setBlock(relative, helper.getBlockState(relative)
                    .setValue(SmallTurbineBlock.STAGES, 2));
            helper.runAfterDelay(20L, () -> {
                float after = turbine.getOrCreateNetwork().calculateCapacity();
                helper.assertTrue(after > before + 0.5F,
                        "adding a stage should raise the supplied stress, " + before + " -> " + after);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aTurbineFacingAcrossThePlumeDoesNotTurn(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos turbinePos = new BlockPos(1, 2, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, Direction.Axis.X));
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));

        BlockEntity tankBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        helper.assertTrue(tankBlockEntity instanceof ReinforcedTankBlockEntity,
                "the vessel should have a block entity");
        ReinforcedTankBlockEntity vessel = (ReinforcedTankBlockEntity) tankBlockEntity;
        ReinforcedFluidTank contents = vessel.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        vessel.setTemperature(400.0D);

        BlockEntity turbineBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(turbinePos));
        helper.assertTrue(turbineBlockEntity instanceof SmallTurbineBlockEntity,
                "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) turbineBlockEntity;

        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(32.0F);
            }
        });

        helper.runAfterDelay(150L, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() == 0.0F,
                    "a turbine facing across the plume should not turn, reading "
                            + turbine.getGeneratedSpeed());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void governorValvesTheTurbine(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        BlockPos absolute = helper.absolutePos(relative);

        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity, "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, Direction.UP);
        helper.assertTrue(handler != null, "the turbine should take steam on its shaft");
        helper.onEachTick(() -> handler.fill(new FluidStack(StaFluids.STEAM.get(), 800), FluidAction.EXECUTE));

        helper.runAfterDelay(30L, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() > 0.0F,
                    "the turbine should be at speed, reading " + turbine.getGeneratedSpeed());
            turbine.cycleGovernor();
            helper.assertTrue(Math.abs(turbine.getGovernor() - 0.75D) < 1.0E-6D,
                    "one click should step the governor down, reading " + turbine.getGovernor());

            helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 5L, () -> {
                helper.assertTrue(Math.abs(turbine.getGeneratedSpeed() - 48.0F) < 1.0F,
                        "a 75% governor should hold the small turbine at 48 rpm, reading "
                                + turbine.getGeneratedSpeed());

                turbine.cycleGovernor();
                turbine.cycleGovernor();
                turbine.cycleGovernor();
                helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 5L, () -> {
                    helper.assertTrue(turbine.getGovernor() == 0.0D, "four steps should close the governor");
                    helper.assertTrue(turbine.getGeneratedSpeed() == 0.0F,
                            "a closed governor should stop the turbine, reading " + turbine.getGeneratedSpeed());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void exhaustChargesACondenserTank(GameTestHelper helper) {
        BlockPos turbinePos = new BlockPos(1, 2, 1);
        BlockPos condenserPos = new BlockPos(2, 2, 1);
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        BlockPos absolute = helper.absolutePos(turbinePos);
        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, Direction.UP);
        helper.assertTrue(handler != null, "the turbine should take steam on its shaft");
        helper.onEachTick(() -> handler.fill(new FluidStack(StaFluids.STEAM.get(), 16), FluidAction.EXECUTE));

        BlockEntity condenserEntity = helper.getLevel().getBlockEntity(helper.absolutePos(condenserPos));
        helper.assertTrue(condenserEntity instanceof ReinforcedTankBlockEntity,
                "the condenser should have a block entity");
        ReinforcedTankBlockEntity condenser = (ReinforcedTankBlockEntity) condenserEntity;

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(condenser.vesselInventory().getTotalAmount() > 0,
                    "the turbine exhaust should have reached the condenser, it holds "
                            + condenser.vesselInventory().getTotalAmount() + " mB");
            helper.assertTrue(condenser.vesselInventory().hasLiquid(),
                    "and the cold tank should have condensed some of it back to water, holds "
                            + condenser.vesselInventory().getFluidAmount() + " mB of liquid");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void turbineTripsOnOverpressureAndRecovers(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos turbinePos = new BlockPos(1, 3, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));

        BlockEntity tankBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        helper.assertTrue(tankBlockEntity instanceof ReinforcedTankBlockEntity, "the vessel should exist");
        ReinforcedTankBlockEntity vessel = (ReinforcedTankBlockEntity) tankBlockEntity;
        ReinforcedFluidTank contents = vessel.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        vessel.setPressure(14000.0D);
        vessel.setTemperature(500.0D);

        BlockEntity turbineBlockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(turbinePos));
        helper.assertTrue(turbineBlockEntity instanceof SmallTurbineBlockEntity, "the turbine should exist");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) turbineBlockEntity;

        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(32.0F);
            }
        });

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 10L, () -> {
            helper.assertTrue(turbine.isTripped(),
                    "steam past the turbine's rating should trip it, inlet reads "
                            + turbine.getInletPressure() + " kPa");
            helper.assertTrue(turbine.getGeneratedSpeed() == 0.0F, "and a tripped turbine should be stopped");

            vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
            helper.runAfterDelay(HeatTuning.TURBINE_TRIP_TICKS + HeatTuning.TURBINE_SCAN_INTERVAL + 20L, () -> {
                helper.assertTrue(!turbine.isTripped(),
                        "the trip should clear once the pressure is back down");
                helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                        "and the turbine should run again, reading " + turbine.getGeneratedSpeed());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aSmallThenBigCascadeMakesTheMostStress(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos smallPos = new BlockPos(1, 3, 1);
        BlockPos bigPos = new BlockPos(2, 3, 1);
        BlockPos condenserPos = new BlockPos(2, 3, 0);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(smallPos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.STAGES, 4));
        helper.setBlock(bigPos, SplittheAtom.BIG_TURBINE.get().defaultBlockState());
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));
        helper.setBlock(new BlockPos(1, 2, 1), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        BlockEntity tankEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        BlockEntity smallEntity = helper.getLevel().getBlockEntity(helper.absolutePos(smallPos));
        BlockEntity bigEntity = helper.getLevel().getBlockEntity(helper.absolutePos(bigPos));
        helper.assertTrue(tankEntity instanceof ReinforcedTankBlockEntity, "the boiler should exist");
        helper.assertTrue(smallEntity instanceof SmallTurbineBlockEntity, "the small turbine should exist");
        helper.assertTrue(bigEntity instanceof SmallTurbineBlockEntity, "the big turbine should exist");
        ReinforcedTankBlockEntity boiler = (ReinforcedTankBlockEntity) tankEntity;
        SmallTurbineBlockEntity small = (SmallTurbineBlockEntity) smallEntity;
        SmallTurbineBlockEntity big = (SmallTurbineBlockEntity) bigEntity;

        ReinforcedFluidTank contents = boiler.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        contents.vaporise(4000);
        boiler.setPressure(1000.0D);
        boiler.setTemperature(453.15D);

        helper.onEachTick(() -> {
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(36.0F);
            }
            boiler.setPressure(1000.0D);
            if (contents.getSteamAmount() < 2000) {
                contents.fillSteam(4000, FluidAction.EXECUTE);
            }
        });

        helper.runAfterDelay(200L, () -> {
            float smallCapacity = small.calculateAddedStressCapacity();
            float bigCapacity = big.calculateAddedStressCapacity();
            helper.assertTrue(small.getGeneratedSpeed() != 0.0F && big.getGeneratedSpeed() != 0.0F,
                    "both turbines should turn, small " + small.getGeneratedSpeed() + ", big "
                            + big.getGeneratedSpeed());
            helper.assertTrue(smallCapacity > 60.0F,
                    "the high-pressure small turbine should make stress, reading " + smallCapacity + " SU");
            helper.assertTrue(bigCapacity > 30.0F,
                    "and the low-pressure big turbine should add more, reading " + bigCapacity + " SU");
            helper.assertTrue(smallCapacity + bigCapacity > 100.0F,
                    "the cascade should beat either machine alone, reading "
                            + (smallCapacity + bigCapacity) + " SU");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void theBigTurbinePacksFourStagesIntoOne(GameTestHelper helper) {
        BlockPos turbinePos = new BlockPos(1, 2, 1);
        BlockPos condenserPos = new BlockPos(2, 2, 1);
        helper.setBlock(turbinePos, SplittheAtom.BIG_TURBINE.get().defaultBlockState());
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        BlockPos absolute = helper.absolutePos(turbinePos);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity,
                "the big turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute,
                Direction.UP);
        helper.assertTrue(handler != null, "the big turbine should take steam on its shaft");
        helper.onEachTick(() -> handler.fill(new FluidStack(StaFluids.STEAM.get(), 8), FluidAction.EXECUTE));

        helper.runAfterDelay(200L, () -> {
            helper.assertTrue(turbine.getGeneratedSpeed() == 16.0F,
                    "8 mB/t should turn the big turbine at 16 rpm, reading " + turbine.getGeneratedSpeed());
            helper.assertTrue(turbine.calculateAddedStressCapacity() > 30.0F,
                    "one physical stage should still expand like four, reading "
                            + turbine.calculateAddedStressCapacity() + " SU");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void aCondensedLoopSustainsRatedFlow(GameTestHelper helper) {
        BlockPos turbinePos = new BlockPos(1, 2, 1);
        BlockPos condenserPos = new BlockPos(2, 2, 1);
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        BlockPos absolute = helper.absolutePos(turbinePos);
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(absolute);
        helper.assertTrue(blockEntity instanceof SmallTurbineBlockEntity, "the turbine should have a block entity");
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) blockEntity;

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, absolute, Direction.UP);
        helper.assertTrue(handler != null, "the turbine should take steam on its shaft");
        helper.onEachTick(() -> handler.fill(new FluidStack(StaFluids.STEAM.get(), 8), FluidAction.EXECUTE));

        BlockEntity condenserEntity = helper.getLevel().getBlockEntity(helper.absolutePos(condenserPos));
        helper.assertTrue(condenserEntity instanceof ReinforcedTankBlockEntity,
                "the condenser should have a block entity");
        ReinforcedTankBlockEntity condenser = (ReinforcedTankBlockEntity) condenserEntity;

        helper.runAfterDelay(600L, () -> {
            helper.assertTrue(!turbine.isTripped(),
                    "a cooled condenser should keep the exhaust clear, exhaust reads "
                            + turbine.getExhaustPressure() + " kPa");
            helper.assertTrue(turbine.getGeneratedSpeed() != 0.0F,
                    "the loop should keep the turbine turning, reading " + turbine.getGeneratedSpeed());
            helper.assertTrue(condenser.vesselInventory().hasLiquid(),
                    "the exhaust should have condensed back to water, holds "
                            + condenser.vesselInventory().getFluidAmount() + " mB");
            helper.assertTrue(condenser.getPressure() < HeatTuning.AMBIENT_PRESSURE,
                    "and the condenser should sit under a vacuum, reading " + condenser.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void theLoopKeepsItsWater(GameTestHelper helper) {
        BlockPos tankPos = new BlockPos(1, 0, 1);
        BlockPos pumpPos = new BlockPos(1, 1, 1);
        BlockPos turbinePos = new BlockPos(1, 3, 1);
        BlockPos condenserPos = new BlockPos(2, 3, 1);

        helper.setBlock(tankPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState());
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));
        helper.setBlock(new BlockPos(1, 2, 1), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        BlockEntity tankEntity = helper.getLevel().getBlockEntity(helper.absolutePos(tankPos));
        BlockEntity condenserEntity = helper.getLevel().getBlockEntity(helper.absolutePos(condenserPos));
        BlockEntity turbineEntity = helper.getLevel().getBlockEntity(helper.absolutePos(turbinePos));
        helper.assertTrue(tankEntity instanceof ReinforcedTankBlockEntity, "the boiler should exist");
        helper.assertTrue(condenserEntity instanceof ReinforcedTankBlockEntity, "the condenser should exist");
        helper.assertTrue(turbineEntity instanceof SmallTurbineBlockEntity, "the turbine should exist");
        ReinforcedTankBlockEntity boiler = (ReinforcedTankBlockEntity) tankEntity;
        ReinforcedTankBlockEntity condenser = (ReinforcedTankBlockEntity) condenserEntity;
        SmallTurbineBlockEntity turbine = (SmallTurbineBlockEntity) turbineEntity;

        boiler.vesselInventory().fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
        boiler.setPressure(HeatTuning.AMBIENT_PRESSURE);
        boiler.setTemperature(420.0D);
        condenser.setPressure(HeatTuning.AMBIENT_PRESSURE);
        condenser.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

        int[] age = { 0 };
        helper.onEachTick(() -> {
            age[0]++;
            if (helper.getLevel().getBlockEntity(helper.absolutePos(pumpPos)) instanceof IndustrialPumpBlockEntity pump) {
                pump.setSpeed(age[0] < 40 ? 0.0F : 32.0F);
            }
        });

        helper.runAfterDelay(600L, () -> {
            double total = boiler.vesselInventory().waterEquivalent()
                    + condenser.vesselInventory().waterEquivalent()
                    + turbine.getExhaustSteam();
            helper.assertTrue(Math.abs(total - 100.0D) < 6.0D,
                    "the loop should conserve the water it was charged with, accounted " + total + " mB (boiler w="
                            + boiler.vesselInventory().getFluidAmount() + " s="
                            + boiler.vesselInventory().getSteamAmount() + " | condenser w="
                            + condenser.vesselInventory().getFluidAmount() + " s="
                            + condenser.vesselInventory().getSteamAmount() + " | turbine exhaust="
                            + turbine.getExhaustSteam() + " inlet=" + turbine.getInletPressure() + ")");
            helper.assertTrue(condenser.vesselInventory().getTotalAmount() > 0,
                    "the exhaust should have reached the condenser");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void steamCycleMathIsSane(GameTestHelper helper) {
        SteamCycle.Expansion ambient = SteamCycle.expand(453.15D, 1000.0D, HeatTuning.AMBIENT_PRESSURE);
        SteamCycle.Expansion vacuum = SteamCycle.expand(453.15D, 1000.0D, 10.0D);
        helper.assertTrue(vacuum.workKjPerKg() > ambient.workKjPerKg(),
                "a condenser vacuum should buy more work, " + vacuum.workKjPerKg() + " against "
                        + ambient.workKjPerKg());
        helper.assertTrue(vacuum.exitQuality() < 1.0D,
                "deep expansion should end wet, quality " + vacuum.exitQuality());
        helper.assertTrue(vacuum.exitQuality() > 0.0D,
                "but never below no vapour at all, quality " + vacuum.exitQuality());

        SteamCycle.Expansion superheated = SteamCycle.expand(600.0D, 2000.0D, 1000.0D);
        helper.assertTrue(superheated.exitQuality() >= 0.999D,
                "shallow expansion of hot steam should stay dry, quality " + superheated.exitQuality());
        helper.assertTrue(superheated.workKjPerKg() > 0.0D, "and still make work");

        helper.assertTrue(SteamCycle.expand(400.0D, 100.0D, 100.0D).workKjPerKg() == 0.0D,
                "no pressure drop should mean no work");
        helper.assertTrue(Math.abs(SteamCycle.massFlowKgPerSecond(10.0D) - 0.2D) < 1.0E-6D,
                "ten mB a tick should be 0.2 kg a second");
        helper.succeed();
    }
}
