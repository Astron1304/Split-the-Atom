package net.multyfora.sta.turbine;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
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
}
