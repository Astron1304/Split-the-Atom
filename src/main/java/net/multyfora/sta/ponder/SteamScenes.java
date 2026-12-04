package net.multyfora.sta.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.condenser.CondenserBlock;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.pump.IndustrialPumpBlockEntity;
import net.multyfora.sta.tower.CoolingTowerBasinBlock;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbinePartBlock;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

final class SteamScenes {

    private SteamScenes() {
    }

    static void tank(CreateSceneBuilder scene, BlockPos controller, float water, float steam) {
        scene.world().modifyBlockEntity(controller, ReinforcedTankBlockEntity.class, be -> {
            var inventory = be.vesselInventory();
            if (inventory == null) {
                return;
            }
            inventory.clearSteam();
            inventory.setFluid(water <= 0 ? FluidStack.EMPTY
                    : new FluidStack(Fluids.WATER, Math.round(inventory.getCapacity() * water)));
            if (steam > 0) {
                inventory.fillSteam(Math.round(inventory.getCapacity() * steam), IFluidHandler.FluidAction.EXECUTE);
            }
        });
    }

    static void createTank(CreateSceneBuilder scene, BlockPos controller, int amount) {
        scene.world().modifyBlockEntity(controller, FluidTankBlockEntity.class, be -> be.getTankInventory()
                .setFluid(amount <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, amount)));
    }

    static void burners(CreateSceneBuilder scene, Selection burners, BlazeBurnerBlock.HeatLevel level) {
        scene.world().modifyBlocks(burners, s -> s.setValue(BlazeBurnerBlock.HEAT_LEVEL, level), false);
    }

    static void boiler(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("reinforced_tank_boiler", "Raising Steam in a Reinforced Tank");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(2, 2, 2);
        Selection tank = util.select().fromTo(2, 2, 2, 3, 4, 3);
        Selection burners = util.select().fromTo(2, 1, 2, 3, 1, 3);
        Selection feed = util.select().fromTo(0, 3, 2, 1, 4, 2);
        Selection pumpKinetics = util.select().fromTo(1, 3, 2, 1, 4, 2);
        Selection steamPipe = util.select().fromTo(2, 5, 2, 2, 6, 2);
        Vec3 side = util.vector().blockSurface(util.grid().at(2, 3, 2), Direction.NORTH);
        Vec3 window = util.vector().blockSurface(util.grid().at(2, 3, 2), Direction.WEST);

        burners(scene, burners, BlazeBurnerBlock.HeatLevel.SMOULDERING);
        scene.idle(10);
        scene.world().showSection(burners, Direction.UP);
        scene.idle(10);
        scene.world().showSection(tank, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A Reinforced Tank is a fluid tank built to hold pressure")
                .key().at(side).show();
        PonderFx.line(scene, "Like a Fluid Tank it joins its neighbours into one vessel, up to 5 blocks wide. "
                        + "Placing one on top of a wide tank fills the whole layer")
                .at(util.vector().topOf(util.grid().at(3, 4, 3))).show();
        PonderFx.line(scene, "Steam Engines attach as they would to a Fluid Tank, but its pressurised steam is meant "
                        + "for Split the Atom's turbines")
                .at(side).show();
        PonderFx.line(scene, "Burners make it a simple steam source before you have a reactor. Fed by heat pipes it "
                        + "becomes a Steam Generator")
                .at(side).show();

        scene.world().showSection(feed, Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(pumpKinetics, 64);
        PonderFx.flow(scene, PonderFx.COLD, 0.4F, 70, util.vector().centerOf(util.grid().at(0, 3, 2)),
                util.vector().centerOf(util.grid().at(2, 3, 2)));
        for (int i = 1; i <= 6; i++) {
            tank(scene, controller, 0.1F * i, 0);
            scene.idle(6);
        }
        PonderFx.line(scene, "Pump water into it")
                .at(util.vector().topOf(util.grid().at(1, 3, 2))).show();

        burners(scene, burners, BlazeBurnerBlock.HeatLevel.KINDLED);
        scene.idle(10);
        PonderFx.line(scene, "Heat it from below with Blaze Burners. Every heated block under the tank adds to the boil")
                .key().at(util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.NORTH)).show();
        scene.effects().emitParticles(window.add(0, -0.4, 0.5), scene.effects().particleEmitterWithinBlockSpace(
                ParticleTypes.BUBBLE_COLUMN_UP, new Vec3(0, 0.05, 0)), 0.5F, 200);
        int boil = PonderFx.line(scene, "The water boils into steam, which gathers above it and drives the pressure up")
                .at(util.vector().blockSurface(util.grid().at(2, 4, 2), Direction.NORTH)).showNoWait();
        for (int i = 1; i <= 4; i++) {
            tank(scene, controller, 0.6F - 0.03F * i, 0.05F * i);
            scene.idle(10);
        }
        scene.idle(boil - 30);

        PonderFx.line(scene, "The tank's pressure rises until its water boils at the burners' heat. Lit burners hold "
                        + "it near 200 kPa")
                .key().at(side).show();

        burners(scene, burners, BlazeBurnerBlock.HeatLevel.SEETHING);
        scene.overlay().showOutline(PonderPalette.GREEN, "burners", burners, 120);
        scene.idle(10);
        PonderFx.line(scene, "Superheated burners, fed Blaze Cakes, can push it to about 1 MPa and drive twice the power "
                        + "through a turbine")
                .color(PonderPalette.GREEN).at(util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.NORTH))
                .show();

        scene.world().showSection(steamPipe, Direction.DOWN);
        scene.idle(15);
        PonderFx.steam(scene, util.vector().topOf(util.grid().at(2, 6, 2)), new Vec3(0, 0.15, 0), 1.0F, 220);
        PonderFx.line(scene, "Steam needs no pump: it flows out through pipes on its own pressure. Water always "
                        + "needs one")
                .key().at(util.vector().topOf(util.grid().at(2, 6, 2))).show();
        PonderFx.line(scene, "An open pipe end vents the steam into the air, where it is lost")
                .color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(2, 6, 2))).show();

        burners(scene, burners, BlazeBurnerBlock.HeatLevel.SMOULDERING);
        tank(scene, controller, 0.62F, 0.05F);
        PonderFx.line(scene, "If the tank cools, its steam condenses back into water and the pressure falls")
                .at(side).show();

        PonderFx.steam(scene, util.vector().blockSurface(util.grid().at(3, 3, 2), Direction.NORTH),
                new Vec3(0, 0.02, -0.2), 1.5F, 40);
        PonderFx.steam(scene, util.vector().blockSurface(util.grid().at(2, 4, 3), Direction.WEST),
                new Vec3(-0.2, 0.02, 0), 1.5F, 40);
        PonderFx.line(scene, "A Reinforced Tank holds up to 15 MPa. Above 13.5 MPa it jets steam from its seams; past 15 it "
                        + "bursts, with a blast that hurts anyone nearby")
                .key().color(PonderPalette.RED).at(side).show();

        scene.overlay().showControls(side, Pointing.DOWN, 100).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Engineer's Goggles show the pressure, the temperature and the boiling point")
                .color(PonderPalette.BLUE).at(side).show();
        scene.markAsFinished();
    }

    static void pipes(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("reinforced_fluid_pipe", "Carrying Steam Safely");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(3, 2, 3);
        Selection boiler = util.select().fromTo(3, 1, 3, 3, 3, 3);
        Selection run = util.select().fromTo(3, 3, 0, 3, 3, 2);
        BlockPos middle = util.grid().at(3, 3, 1);
        BlockPos end = util.grid().at(3, 3, 0);
        BlockState stock = AllBlocks.FLUID_PIPE.getDefaultState()
                .setValue(PipeBlock.NORTH, true).setValue(PipeBlock.SOUTH, true);

        scene.world().modifyBlock(util.grid().at(3, 1, 3), s -> s.setValue(BlazeBurnerBlock.HEAT_LEVEL,
                BlazeBurnerBlock.HeatLevel.SEETHING), false);
        scene.idle(10);
        scene.world().showSection(boiler, Direction.DOWN);
        tank(scene, controller, 0.5F, 0.3F);
        scene.idle(20);
        PonderFx.line(scene, "This Reinforced Tank holds about 1 MPa of steam, ten times the pressure of the air")
                .key().at(util.vector().blockSurface(controller, Direction.WEST)).show();

        scene.world().setBlocks(run, stock, false);
        scene.world().showSection(run, Direction.SOUTH);
        scene.idle(20);
        int burst = PonderFx.line(scene, "Ordinary Fluid Pipes only hold 400 kPa. Joined to anything above that, every "
                        + "ordinary pipe in the run bursts")
                .color(PonderPalette.RED).at(util.vector().topOf(middle)).showNoWait();
        scene.idle(60);
        for (BlockPos pos : new BlockPos[] { util.grid().at(3, 3, 2), middle, end }) {
            scene.world().destroyBlock(pos);
            scene.effects().emitParticles(util.vector().centerOf(pos), scene.effects().simpleParticleEmitter(
                    ParticleTypes.EXPLOSION, Vec3.ZERO), 1, 1);
            scene.effects().emitParticles(util.vector().centerOf(pos), scene.effects().particleEmitterWithinBlockSpace(
                    ParticleTypes.CLOUD, new Vec3(0, 0.08, 0)), 4, 6);
            scene.idle(3);
        }
        PonderFx.steam(scene, util.vector().blockSurface(controller.above(), Direction.NORTH),
                new Vec3(0, 0.05, -0.2), 1.5F, 50);
        scene.idle(Math.max(10, burst - 50));

        scene.world().restoreBlocks(run);
        scene.world().showSection(run, Direction.SOUTH);
        scene.idle(20);
        PonderFx.line(scene, "Reinforced Fluid Pipes hold up to 15 MPa. Use them wherever steam or pressurised "
                        + "water goes")
                .key().color(PonderPalette.GREEN).at(util.vector().topOf(middle)).show();

        PonderFx.steam(scene, util.vector().blockSurface(end, Direction.NORTH), new Vec3(0, 0.02, -0.25), 2.4F, 140);
        PonderFx.line(scene, "They connect like Fluid Pipes. An open end vents, and the jet grows with the pressure "
                        + "behind it")
                .at(util.vector().blockSurface(end, Direction.NORTH)).show();

        scene.overlay().showControls(util.vector().blockSurface(middle, Direction.WEST), Pointing.LEFT, 40)
                .withItem(AllBlocks.INDUSTRIAL_IRON_BLOCK.asStack())
                .rightClick();
        scene.idle(7);
        scene.world().setBlock(middle, SplittheAtom.ENCASED_REINFORCED_FLUID_PIPE.get().defaultBlockState()
                .setValue(PipeBlock.NORTH, true).setValue(PipeBlock.SOUTH, true), true);
        scene.idle(10);
        PonderFx.line(scene, "Right-click with a Block of Industrial Iron to encase a pipe. A Wrench takes the "
                        + "casing off again")
                .key().at(util.vector().blockSurface(middle, Direction.WEST)).show();

        scene.overlay().showControls(util.vector().topOf(middle), Pointing.DOWN, 90)
                .withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles on a pipe show the pressure and temperature inside")
                .color(PonderPalette.BLUE).at(util.vector().topOf(middle)).show();
        scene.markAsFinished();
    }

    static void turbineAssembly(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("turbine_assembly", "Building a Steam Turbine");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection blading = util.select().fromTo(2, 5, 4, 9, 5, 4);
        Selection supports = util.select().fromTo(3, 1, 4, 3, 2, 4).add(util.select().position(7, 1, 4));
        Selection everything = util.select().fromTo(0, 1, 0, 11, 9, 8);
        Selection rest = everything.copy().substract(blading).substract(supports);
        BlockPos chest = util.grid().at(1, 5, 4);
        BlockPos hood = util.grid().at(10, 5, 4);
        BlockPos inlet = util.grid().at(1, 8, 4);
        BlockPos exhaust = util.grid().at(10, 1, 4);
        Selection vanes = util.select().position(2, 5, 4).add(util.select().position(4, 5, 4))
                .add(util.select().position(6, 5, 4)).add(util.select().position(8, 5, 4));

        scene.world().modifyBlocks(blading, s -> s.hasProperty(TurbinePartBlock.ASSEMBLED)
                ? s.setValue(TurbinePartBlock.ASSEMBLED, false) : s, false);
        scene.idle(10);
        scene.world().showSection(supports, Direction.UP);
        scene.idle(10);
        scene.rotateCameraY(35);
        for (int x = 2; x <= 9; x++) {
            scene.world().showSection(util.select().position(x, 5, 4), Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(10);
        PonderFx.line(scene, "A turbine starts as a line of blading. Every block faces the way the steam will flow, "
                        + "and parts placed against the line take its direction")
                .key().at(util.vector().topOf(util.grid().at(5, 5, 4))).show();
        PonderFx.line(scene, "Blading is Guide Vanes and Turbine Stages in turn: each set of vanes, then the stage "
                        + "it feeds")
                .outline(vanes).color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(4, 5, 4))).show();

        PonderFx.line(scene, "High Pressure stages come first, where the steam is densest...")
                .outline(util.select().fromTo(2, 5, 4, 5, 5, 4)).color(PonderPalette.RED)
                .at(util.vector().topOf(util.grid().at(3, 5, 4))).show();
        PonderFx.line(scene, "...then the bigger Low Pressure stages, where it has expanded")
                .outline(util.select().fromTo(6, 5, 4, 9, 5, 4)).color(PonderPalette.BLUE)
                .at(util.vector().topOf(util.grid().at(8, 5, 4))).show();

        scene.overlay().showOutline(PonderPalette.GREEN, "vanes", vanes, 100);
        PonderFx.line(scene, "A stage without matching vanes right in front of it gives only 30%% of its power")
                .key().color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(2, 5, 4))).show();

        scene.rotateCameraY(-35);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(5, 5, 4)), Pointing.DOWN, 40)
                .withItem(new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get()))
                .rightClick();
        scene.idle(10);
        scene.world().restoreBlocks(blading);
        scene.world().showSection(rest, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "Right-click any of the blading with Steel Casing to encase the whole line, one Steel Casing "
                        + "per blading block. The casing needs clear space around the line")
                .key().at(util.vector().topOf(util.grid().at(5, 7, 4))).show();

        PonderFx.line(scene, "Encasing adds a Steam Chest at the front, with the steam inlet on top...")
                .outline(util.select().position(chest).add(util.select().position(inlet))).color(PonderPalette.INPUT)
                .at(util.vector().topOf(inlet)).show();
        scene.rotateCameraY(-40);
        scene.idle(20);
        PonderFx.line(scene, "...and an Exhaust Hood at the back, with the exhaust underneath")
                .outline(util.select().position(hood).add(util.select().position(exhaust))).color(PonderPalette.OUTPUT)
                .at(util.vector().blockSurface(exhaust, Direction.WEST)).show();

        PonderFx.line(scene, "The shaft comes out of the hood's far end. That is where the power is taken off")
                .at(util.vector().blockSurface(hood, Direction.UP)).show();
        scene.rotateCameraY(40);
        scene.idle(20);

        PonderFx.line(scene, "Up to 16 blading blocks. Reactor steam suits High then Low Pressure; a burner boiler, "
                        + "Low Pressure alone")
                .key().at(util.vector().topOf(util.grid().at(5, 8, 4))).show();
        PonderFx.line(scene, "Turbines with High Pressure stages are built for reactor steam, about 7 MPa. Low Pressure alone "
                        + "suits about 1 MPa")
                .at(util.vector().topOf(util.grid().at(5, 8, 4))).show();
        PonderFx.line(scene, "High Pressure stages may never follow Low Pressure ones")
                .color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(5, 8, 4))).show();
        PonderFx.line(scene, "Breaking any part takes the whole casing off and gives the Steel Casing back")
                .at(util.vector().topOf(util.grid().at(7, 8, 4))).show();
        scene.markAsFinished();
    }

    static void turbineOperation(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("turbine_operation", "Running a Steam Turbine");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(0, 2, 3);
        Selection boiler = util.select().fromTo(0, 1, 3, 1, 4, 4);
        Selection burners = util.select().fromTo(0, 1, 3, 1, 1, 4);
        Selection steamLine = util.select().fromTo(1, 5, 4, 1, 11, 4).add(util.select().fromTo(2, 11, 4, 4, 11, 4));
        Selection turbine = util.select().fromTo(4, 3, 1, 9, 10, 7).add(util.select().position(9, 2, 4));
        Selection supports = util.select().fromTo(5, 1, 3, 5, 2, 3).add(util.select().fromTo(5, 1, 5, 5, 2, 5));
        Selection output = util.select().fromTo(10, 6, 4, 12, 6, 4);
        Selection generatorLeg = util.select().fromTo(12, 1, 4, 12, 5, 4);
        Selection condenser = util.select().fromTo(8, 1, 4, 10, 1, 4);
        Selection condensate = util.select().fromTo(1, 1, 1, 9, 1, 1).add(util.select().fromTo(9, 1, 2, 9, 2, 3))
                .add(util.select().fromTo(1, 1, 2, 1, 2, 2));
        Selection cooling = util.select().fromTo(6, 1, 3, 7, 1, 4).add(util.select().fromTo(11, 1, 4, 11, 1, 6));
        Selection spinning = turbine.copy().add(output);
        BlockPos inlet = util.grid().at(4, 10, 4);
        BlockPos exhaust = util.grid().at(9, 2, 4);

        scene.world().modifyBlocks(burners, s -> s.setValue(BlazeBurnerBlock.HEAT_LEVEL,
                BlazeBurnerBlock.HeatLevel.SEETHING), false);
        scene.idle(10);
        scene.world().showSection(boiler, Direction.DOWN);
        tank(scene, controller, 0.55F, 0.3F);
        scene.idle(10);
        scene.world().showSection(supports, Direction.UP);
        scene.idle(5);
        scene.world().showSection(turbine, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A turbine turns steam pressure into Rotational Force. This one has Low Pressure stages "
                        + "only, which suits a 1 MPa boiler")
                .key().at(util.vector().topOf(util.grid().at(6, 9, 4))).show();

        scene.world().showSection(steamLine, Direction.DOWN);
        scene.idle(15);
        PonderFx.flow(scene, StaParticles.STEAM.get(), 0.4F, 1400, util.vector().centerOf(util.grid().at(1, 5, 4)),
                util.vector().centerOf(util.grid().at(1, 11, 4)), util.vector().centerOf(inlet.above()));
        PonderFx.line(scene, "Pipe steam into the inlet on top. No pump needed: the turbine draws steam from the vessel "
                        + "at the other end of the pipe, up to 64 pipes away")
                .key().at(util.vector().topOf(inlet)).show();

        scene.rotateCameraY(-60);
        scene.idle(20);
        scene.world().showSection(condenser, Direction.UP);
        scene.idle(15);
        PonderFx.line(scene, "Spent steam leaves through the exhaust under the hood, into a Condenser or a tank")
                .key().at(util.vector().blockSurface(exhaust, Direction.WEST)).show();
        PonderFx.line(scene, "An open exhaust just vents into the air and loses about half the power. A blocked one "
                        + "fills the hood and stops the turbine")
                .color(PonderPalette.RED).at(util.vector().blockSurface(exhaust, Direction.WEST)).show();
        scene.rotateCameraY(60);
        scene.idle(20);

        scene.rotateCameraY(45);
        scene.idle(20);
        scene.world().showSection(output, Direction.WEST);
        scene.world().showSection(generatorLeg, Direction.UP);
        scene.idle(10);
        PonderFx.flow(scene, StaParticles.STEAM.get(), 0.6F, 400, util.vector().centerOf(util.grid().at(4, 6, 4)),
                util.vector().centerOf(util.grid().at(9, 6, 4)));
        scene.world().setKineticSpeed(spinning, 32);
        scene.effects().rotationSpeedIndicator(util.grid().at(10, 6, 4));
        PonderFx.line(scene, "Steam flowing through the stages spins the shaft. Here it drives an Electric Generator")
                .key().at(util.vector().topOf(util.grid().at(11, 6, 4))).show();
        scene.world().setKineticSpeed(spinning, 64);
        scene.effects().rotationSpeedIndicator(util.grid().at(10, 6, 4));
        scene.idle(30);
        scene.world().setKineticSpeed(spinning, 128);
        scene.effects().rotationSpeedIndicator(util.grid().at(10, 6, 4));
        PonderFx.line(scene, "It spins up over several seconds to 128 RPM. Turbines with three or more stages of a kind "
                        + "turn at 96 RPM. Short of steam, it runs slower")
                .at(util.vector().topOf(util.grid().at(10, 6, 4))).show();

        PonderFx.line(scene, "At its design pressure it takes about 50 mB of steam a tick per stage, counting its HP or "
                        + "LP stages, whichever are more")
                .key().at(util.vector().topOf(util.grid().at(6, 9, 4))).show();
        PonderFx.line(scene, "It never takes more than a fifth over its rated flow. For more steam, add another turbine")
                .at(util.vector().topOf(util.grid().at(6, 9, 4))).show();
        PonderFx.line(scene, "Its spin direction follows the steam. Turbines sharing one shaft must face the same way")
                .color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(10, 6, 4))).show();
        scene.rotateCameraY(-45);
        scene.idle(20);

        scene.world().showSection(condensate, Direction.DOWN);
        scene.world().showSection(cooling, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(9, 1, 2, 9, 2, 2), 64);
        scene.world().setKineticSpeed(util.select().fromTo(7, 1, 3, 7, 1, 4), 64);
        PonderFx.flow(scene, PonderFx.COLD, 0.4F, 260, util.vector().centerOf(util.grid().at(9, 1, 3)),
                util.vector().centerOf(util.grid().at(9, 1, 1)), util.vector().centerOf(util.grid().at(1, 1, 1)),
                util.vector().centerOf(util.grid().at(1, 2, 2)));
        PonderFx.flow(scene, PonderFx.COOLING, 0.4F, 260, util.vector().centerOf(util.grid().at(6, 1, 4)),
                util.vector().centerOf(util.grid().at(8, 1, 4)));
        scene.idle(15);
        PonderFx.line(scene, "Close the cycle: pump cooling water through the Condenser, and pump the condensed water "
                        + "back into the boiler")
                .key().at(util.vector().topOf(util.grid().at(5, 1, 1))).show();

        scene.overlay().showControls(util.vector().topOf(util.grid().at(6, 9, 4)), Pointing.DOWN, 140)
                .withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles show the steam flow and power, or what is wrong")
                .color(PonderPalette.BLUE).at(util.vector().topOf(util.grid().at(6, 9, 4))).show();
        scene.markAsFinished();
    }

    static void condenserStructure(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("condenser_structure", "Building a Condenser");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection box = util.select().fromTo(1, 1, 1, 3, 2, 2);
        Selection first = util.select().position(1, 1, 1);
        Selection partial = util.select().fromTo(2, 1, 1, 3, 1, 1).add(util.select().position(1, 2, 1));
        Selection rest = util.select().fromTo(1, 1, 2, 3, 2, 2).add(util.select().fromTo(2, 2, 1, 3, 2, 1));
        Selection westEnd = util.select().fromTo(1, 1, 1, 1, 2, 2);
        Selection eastEnd = util.select().fromTo(3, 1, 1, 3, 2, 2);
        Selection shell = util.select().fromTo(2, 1, 1, 2, 2, 2);
        Vec3 firstFront = util.vector().blockSurface(util.grid().at(1, 1, 1), Direction.NORTH);
        Vec3 top = util.vector().topOf(util.grid().at(2, 2, 1));

        scene.world().modifyBlocks(box, s -> s.getBlock().defaultBlockState(), false);
        scene.world().modifyBlock(util.grid().at(1, 1, 1), s -> s.setValue(CondenserBlock.MANWAY, true), false);
        scene.idle(10);
        scene.world().showSection(first, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "One Condenser block on its own is already a working condenser")
                .key().at(firstFront).show();

        scene.world().modifyBlock(util.grid().at(1, 1, 1), s -> s.setValue(CondenserBlock.MANWAY, false), false);
        scene.world().showSection(partial, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "Blocks that touch but don't fill a solid box do nothing at all")
                .key().color(PonderPalette.RED).outline(util.select().fromTo(1, 1, 1, 3, 2, 1))
                .at(util.vector().topOf(util.grid().at(1, 2, 1))).show();

        scene.world().showSection(rest, Direction.DOWN);
        scene.idle(15);
        scene.world().restoreBlocks(box);
        scene.idle(10);
        PonderFx.line(scene, "Fill out the box and they join into one big Condenser, up to 6 blocks a side")
                .key().color(PonderPalette.GREEN).outline(box).at(top).show();

        scene.overlay().showOutline(PonderPalette.BLUE, "east", eastEnd, 150);
        PonderFx.line(scene, "The two ends of its longest side are the waterboxes. Cooling water goes in and out "
                        + "only there")
                .key().color(PonderPalette.BLUE).outline(westEnd)
                .at(util.vector().blockSurface(util.grid().at(1, 1, 1), Direction.WEST)).show();
        PonderFx.line(scene, "The top, the bottom and the long sides are the shell. Steam goes in and condensed "
                        + "water comes out there")
                .key().outline(shell).color(PonderPalette.WHITE).at(top).show();

        PonderFx.line(scene, "Each block condenses 10 mB of steam a tick, so a bigger condenser handles more steam")
                .key().color(PonderPalette.GREEN).at(top).show();
        PonderFx.line(scene, "Too small, and it runs hot and the turbine loses power. Five blocks for each turbine "
                        + "stage is enough")
                .color(PonderPalette.GREEN).at(top).show();

        scene.overlay().showControls(top, Pointing.DOWN, 40).withItem(new ItemStack(Items.BLUE_DYE)).rightClick();
        scene.idle(10);
        scene.world().modifyBlocks(box, s -> s.setValue(CondenserBlock.COLOR, DyeColor.BLUE), false);
        PonderFx.line(scene, "A dye repaints the painted ends of the whole condenser")
                .at(top).show();
        scene.markAsFinished();
    }

    static void condenser(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("condenser", "Running a Condenser");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection body = util.select().fromTo(2, 1, 3, 4, 2, 4);
        Selection steamIn = util.select().fromTo(3, 3, 3, 3, 4, 3);
        Selection condensate = util.select().fromTo(3, 1, 0, 3, 2, 2);
        Selection coolingIn = util.select().fromTo(0, 1, 3, 1, 2, 3);
        Selection coolingOut = util.select().fromTo(5, 1, 4, 6, 1, 4);
        Selection waterboxes = util.select().fromTo(2, 1, 3, 2, 2, 4).add(util.select().fromTo(4, 1, 3, 4, 2, 4));
        Vec3 front = util.vector().blockSurface(util.grid().at(3, 2, 3), Direction.NORTH);
        Vec3 steamTop = util.vector().topOf(util.grid().at(3, 4, 3));
        Vec3 coolingPump = util.vector().topOf(util.grid().at(0, 1, 3));
        Vec3 hotwellPump = util.vector().topOf(util.grid().at(3, 1, 0));
        Vec3 steamOut = util.vector().centerOf(util.grid().at(3, 4, 3)).add(0, 0.6, 0);
        Selection coolingPumpKinetics = util.select().fromTo(1, 1, 3, 1, 2, 3);
        Selection hotwellPumpKinetics = util.select().fromTo(3, 1, 1, 3, 2, 1);

        scene.idle(10);
        scene.world().showSection(body, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A Condenser turns the turbine's exhaust steam back into water. Three pipes connect to it")
                .key().at(front).show();

        scene.world().showSection(steamIn, Direction.DOWN);
        scene.idle(15);
        PonderFx.flow(scene, StaParticles.STEAM.get(), 0.4F, 1400, util.vector().centerOf(util.grid().at(3, 4, 3))
                .add(0, 0.6, 0), util.vector().centerOf(util.grid().at(3, 2, 3)));
        PonderFx.line(scene, "1. Exhaust steam comes in through the shell. It flows on its own, no pump needed")
                .key().color(PonderPalette.WHITE).at(steamTop).show();

        scene.overlay().showOutline(PonderPalette.BLUE, "waterboxes", waterboxes, 100);
        scene.world().showSection(coolingIn, Direction.EAST);
        scene.world().showSection(coolingOut, Direction.WEST);
        scene.world().setKineticSpeed(coolingPumpKinetics, 64);
        scene.idle(10);
        PonderFx.Line coolingLine = PonderFx.line(scene, "2. Cooling water is pumped in at one waterbox and leaves "
                + "warm from the other, carrying the heat away");
        PonderFx.Line apartLine = PonderFx.line(scene, "It runs in its own pipes and never mixes with the steam");
        coolingFlow(scene, util, coolingLine.duration() + apartLine.duration() + 20);
        PonderFx.line(scene, "2. Cooling water is pumped in at one waterbox and leaves warm from the other, "
                        + "carrying the heat away")
                .key().color(PonderPalette.BLUE).at(coolingPump).show();
        PonderFx.line(scene, "It runs in its own pipes and never mixes with the steam")
                .at(coolingPump).show();
        scene.world().setKineticSpeed(coolingPumpKinetics, 0);
        scene.idle(10);
        PonderFx.steam(scene, steamOut, new Vec3(0, 0.12, 0), 1.5F, 90);
        PonderFx.line(scene, "Stop the cooling water and nothing condenses: the steam backs up into the turbine")
                .color(PonderPalette.RED).at(steamOut).show();
        scene.world().setKineticSpeed(coolingPumpKinetics, 64);
        coolingFlow(scene, util, 900);
        scene.idle(10);

        scene.world().showSection(condensate, Direction.SOUTH);
        scene.world().setKineticSpeed(hotwellPumpKinetics, 64);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.FEED, 0.5F, 800, util.vector().centerOf(util.grid().at(3, 1, 3)),
                util.vector().centerOf(util.grid().at(3, 1, 0)));
        PonderFx.line(scene, "3. The condensed water gathers in the hotwell at the bottom. Pump it out through the "
                        + "shell, back to the Steam Generator")
                .key().color(PonderPalette.GREEN).at(hotwellPump).show();
        scene.world().setKineticSpeed(hotwellPumpKinetics, 0);
        scene.idle(10);
        PonderFx.steam(scene, steamOut, new Vec3(0, 0.12, 0), 1.5F, 90);
        PonderFx.line(scene, "Stop pumping and the hotwell fills up, steam backs up and the turbine stalls")
                .color(PonderPalette.RED).outline(util.select().fromTo(2, 1, 3, 4, 1, 4)).at(hotwellPump).show();
        scene.world().setKineticSpeed(hotwellPumpKinetics, 64);
        scene.idle(10);

        PonderFx.line(scene, "Colder cooling water means a deeper vacuum and more turbine power. Draw it from a pond, "
                        + "or from Cooling Tower basins")
                .key().color(PonderPalette.GREEN).at(coolingPump).show();

        Vec3 westFace = util.vector().blockSurface(util.grid().at(2, 2, 3), Direction.WEST);
        scene.overlay().showControls(westFace, Pointing.LEFT, 100).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles show the steam condensed, the hotwell level and the cooling water's "
                        + "temperatures")
                .color(PonderPalette.BLUE).at(westFace).show();
        scene.markAsFinished();
    }

    private static void coolingFlow(CreateSceneBuilder scene, SceneBuildingUtil util, int ticks) {
        PonderFx.pipeFlow(scene, PonderFx.COLD, 0.5F, ticks, util.vector().centerOf(util.grid().at(0, 1, 3)),
                util.vector().centerOf(util.grid().at(2, 1, 3)));
        PonderFx.pipeFlow(scene, PonderFx.HOT, 0.5F, ticks, util.vector().centerOf(util.grid().at(4, 1, 4)),
                util.vector().centerOf(util.grid().at(6, 1, 4)));
    }

    private static void rain(CreateSceneBuilder scene, SceneBuildingUtil util, int x0, int z0, int x1, int z1, int y,
            int ticks) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                scene.effects().emitParticles(util.vector().blockSurface(util.grid().at(x, y, z), Direction.DOWN),
                        scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.FALLING_WATER, Vec3.ZERO),
                        2.5F, ticks);
            }
        }
    }

    static void coolingTower(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cooling_tower", "Sprays and Basins");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection basins = util.select().fromTo(3, 1, 3, 4, 1, 4);
        Selection sprays = util.select().fromTo(3, 5, 3, 4, 5, 4);
        Selection fall = util.select().fromTo(3, 2, 3, 4, 4, 4);
        Selection riser = util.select().fromTo(0, 1, 3, 2, 5, 3);
        Selection outlet = util.select().fromTo(2, 1, 0, 3, 1, 2);
        Selection makeUp = util.select().fromTo(5, 1, 4, 6, 2, 4);
        Vec3 sprayFront = util.vector().blockSurface(util.grid().at(3, 5, 3), Direction.NORTH);
        Vec3 basinFront = util.vector().blockSurface(util.grid().at(3, 1, 3), Direction.NORTH);

        scene.world().modifyBlocks(basins, s -> s.getBlock().defaultBlockState(), false);
        scene.idle(10);
        scene.world().showSection(util.select().position(3, 1, 3), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(4, 1, 3), Direction.DOWN);
        scene.idle(6);
        scene.world().showSection(util.select().position(3, 1, 4), Direction.DOWN);
        scene.idle(6);
        scene.world().showSection(util.select().position(4, 1, 4), Direction.DOWN);
        scene.idle(10);
        scene.world().restoreBlocks(basins);
        scene.idle(10);
        PonderFx.line(scene, "Cooling Tower Basins catch the water. Basins side by side join into one pool, here 2x2")
                .key().at(basinFront).show();

        scene.world().showSection(sprays, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showOutline(PonderPalette.GREEN, "fall", fall, 400);
        PonderFx.line(scene, "Cooling Tower Sprays go above them, one over each basin block, with nothing solid "
                        + "in between")
                .key().at(sprayFront).show();

        scene.world().showSection(riser, Direction.EAST);
        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 3, 1, 2, 3), 64);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.HOT, 0.4F, 1600, util.vector().centerOf(util.grid().at(0, 1, 3)),
                util.vector().centerOf(util.grid().at(1, 1, 3)), util.vector().centerOf(util.grid().at(1, 5, 3)),
                util.vector().centerOf(util.grid().at(3, 5, 3)));
        rain(scene, util, 3, 3, 4, 4, 5, 1600);
        scene.idle(20);
        scene.world().modifyBlocks(basins, s -> s.setValue(CoolingTowerBasinBlock.FILLED, true), false);
        PonderFx.line(scene, "Pump the warm cooling water from the Condenser up into the sprays")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(1, 5, 3))).show();

        PonderFx.line(scene, "The water cools as it falls. The longer the fall, up to 8 blocks, the colder it lands")
                .at(util.vector().blockSurface(util.grid().at(3, 3, 3), Direction.NORTH)).show();
        PonderFx.line(scene, "Sprays side by side share one feed pipe, 100 mB a tick each, up to 64 sprays")
                .at(util.vector().topOf(util.grid().at(4, 5, 3))).show();

        scene.world().showSection(outlet, Direction.SOUTH);
        scene.world().setKineticSpeed(util.select().fromTo(2, 1, 1, 3, 1, 1), 64);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.COLD, 0.4F, 1000, util.vector().centerOf(util.grid().at(3, 1, 3)),
                util.vector().centerOf(util.grid().at(3, 1, 0)));
        PonderFx.line(scene, "Pump the cooled water from the basin back to the Condenser")
                .key().color(PonderPalette.BLUE).at(util.vector().topOf(util.grid().at(3, 1, 0))).show();

        scene.world().showSection(makeUp, Direction.WEST);
        scene.world().setKineticSpeed(util.select().fromTo(5, 1, 4, 5, 2, 4), 64);
        createTank(scene, util.grid().at(6, 1, 4), 8000);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.COLD, 0.3F, 600, util.vector().centerOf(util.grid().at(6, 1, 4)),
                util.vector().centerOf(util.grid().at(4, 1, 4)));
        PonderFx.line(scene, "A little water evaporates. Keep topping the basins up with fresh water, here from a "
                        + "Fluid Tank")
                .key().at(util.vector().topOf(util.grid().at(6, 1, 4))).show();

        PonderFx.line(scene, "This works in the open, but a shell built around it cools far better. The next "
                        + "scene shows how")
                .color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(4, 5, 4))).show();

        scene.overlay().showControls(sprayFront, Pointing.LEFT, 100).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles on a spray show the water temperatures and the tower's draft")
                .color(PonderPalette.BLUE).at(sprayFront).show();
        scene.markAsFinished();
    }

    static void coolingTowerShell(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cooling_tower_shell", "Building a Cooling Tower Shell");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection basins = util.select().fromTo(2, 1, 2, 3, 1, 3);
        Selection core = util.select().fromTo(2, 1, 2, 3, 1, 3).add(util.select().fromTo(2, 6, 2, 3, 6, 3))
                .add(util.select().fromTo(4, 6, 2, 6, 6, 2)).add(util.select().fromTo(2, 1, 4, 2, 1, 6));
        Selection roof = util.select().fromTo(1, 12, 1, 4, 12, 4);
        Selection front = util.select().fromTo(0, 1, 0, 5, 12, 0).add(util.select().fromTo(0, 1, 1, 0, 12, 5));
        Selection gap = util.select().fromTo(2, 1, 0, 3, 2, 0);
        Selection wallPipes = util.select().position(5, 6, 2).add(util.select().position(2, 1, 5));
        Vec3 sprayTop = util.vector().topOf(util.grid().at(3, 6, 3));
        Vec3 plumeBase = util.vector().of(3.0, 7.0, 3.0);

        scene.idle(10);
        scene.world().showSection(core, Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlocks(basins, s -> s.setValue(CoolingTowerBasinBlock.FILLED, true), false);
        rain(scene, util, 2, 2, 3, 3, 6, 2400);
        PonderFx.cloud(scene, plumeBase, new Vec3(0.08, 0.01, 0.05), 1.0F, 110);
        PonderFx.line(scene, "Out in the open, the vapour off the sprays just drifts away, and the tower cools "
                        + "poorly")
                .key().at(sprayTop).show();

        int[][] tiers = {{1, 4}, {5, 8}, {9, 12}};
        for (int i = 0; i < tiers.length; i++) {
            int y0 = tiers[i][0];
            int y1 = tiers[i][1];
            Selection tier = util.select().fromTo(0, y0, 0, 5, y1, 5)
                    .substract(util.select().fromTo(1, y0, 1, 4, y1, 4)).substract(wallPipes);
            scene.world().showSection(tier, Direction.DOWN);
            scene.idle(12);
        }
        PonderFx.cloud(scene, util.vector().of(3.0, 12.6, 3.0), new Vec3(0, 0.12, 0), 1.5F, 300);
        PonderFx.line(scene, "Build a shell around it, in any shape you like. It channels the vapour upward, and "
                        + "that draft cools the water much better")
                .key().color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(4, 11, 4))).show();
        PonderFx.line(scene, "Taller is better: the draft keeps growing up to about 80 blocks, but even a short "
                        + "shell helps a lot")
                .color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(4, 11, 4))).show();

        scene.world().hideSection(gap, Direction.NORTH);
        scene.idle(15);
        PonderFx.cloud(scene, util.vector().of(3.0, 2.0, 0.3), new Vec3(0, 0.02, -0.12), 1.5F, 150);
        PonderFx.cloud(scene, util.vector().of(3.0, 12.6, 3.0), new Vec3(0, 0.04, 0), 0.4F, 150);
        PonderFx.line(scene, "Keep the shell closed below the sprays. A gap there leaks vapour sideways and the draft "
                        + "drops")
                .key().color(PonderPalette.RED).outline(gap)
                .at(util.vector().blockSurface(util.grid().at(3, 2, 0), Direction.NORTH)).show();
        scene.world().showSection(gap, Direction.SOUTH);
        scene.idle(15);

        scene.world().hideSection(front, Direction.UP);
        scene.idle(15);
        PonderFx.pipeFlow(scene, PonderFx.HOT, 0.4F, 1400, util.vector().centerOf(util.grid().at(6, 6, 2)),
                util.vector().centerOf(util.grid().at(4, 6, 2)));
        PonderFx.pipeFlow(scene, PonderFx.COLD, 0.4F, 1400, util.vector().centerOf(util.grid().at(2, 1, 3)),
                util.vector().centerOf(util.grid().at(2, 1, 6)));
        PonderFx.cloud(scene, plumeBase, new Vec3(0, 0.12, 0), 1.2F, 300);
        PonderFx.line(scene, "(The front walls are now cut away so you can see inside)")
                .at(util.vector().topOf(util.grid().at(1, 1, 1))).show();

        PonderFx.line(scene, "Only pipes may pass through the shell. A pump or motor set into the wall counts "
                        + "as a hole")
                .key().outline(wallPipes).at(util.vector().centerOf(util.grid().at(5, 6, 2))).show();

        scene.world().showSection(roof, Direction.DOWN);
        scene.idle(15);
        PonderFx.cloud(scene, plumeBase, new Vec3(0, 0.05, 0), 0.8F, 110);
        PonderFx.cloud(scene, util.vector().of(3.0, 11.3, 3.0), new Vec3(0.1, -0.02, 0.1), 1.2F, 120);
        PonderFx.line(scene, "Leave the top open. A solid roof chokes the tower")
                .key().color(PonderPalette.RED).outline(roof).at(util.vector().topOf(util.grid().at(3, 12, 3)))
                .show();
        BlockState grate = Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.NORTH, true)
                .setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.SOUTH, true)
                .setValue(BlockStateProperties.WEST, true);
        scene.world().setBlocks(roof, grate, true);
        scene.idle(10);
        PonderFx.cloud(scene, plumeBase, new Vec3(0, 0.12, 0), 1.2F, 400);
        PonderFx.cloud(scene, util.vector().of(3.0, 12.6, 3.0), new Vec3(0, 0.12, 0), 1.5F, 200);
        PonderFx.line(scene, "Iron Bars, fences and glass panes let vapour through, so a grate on top is fine")
                .color(PonderPalette.GREEN).outline(roof).at(util.vector().topOf(util.grid().at(3, 12, 3))).show();
        scene.world().hideSection(roof, Direction.UP);
        scene.idle(15);

        scene.overlay().showControls(sprayTop, Pointing.DOWN, 120).withItem(AllItems.GOGGLES.asStack());
        PonderFx.cloud(scene, util.vector().of(3.0, 12.6, 3.0), new Vec3(0, 0.12, 0), 1.5F, 200);
        PonderFx.line(scene, "Goggles on a spray show the draft. \"Choked\" means a roof, \"Steam spills sideways\" "
                        + "means a gap")
                .color(PonderPalette.BLUE).at(sprayTop).show();
        scene.markAsFinished();
    }

    static void coolingCircuit(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cooling_tower_circuit", "Connecting a Condenser to a Cooling Tower");
        PonderFx.plate(scene);
        scene.setSceneOffsetY(-1.0F);
        scene.showBasePlate();

        Selection condenser = util.select().fromTo(1, 1, 1, 3, 1, 1);
        Selection turbineSide = util.select().fromTo(2, 2, 1, 2, 3, 1).add(util.select().fromTo(1, 1, 0, 2, 1, 0));
        Selection basins = util.select().fromTo(5, 1, 4, 6, 1, 5);
        Selection sprays = util.select().fromTo(5, 4, 4, 6, 4, 5);
        Selection warmLeg = util.select().fromTo(4, 1, 1, 4, 2, 1).add(util.select().fromTo(5, 1, 1, 5, 4, 1))
                .add(util.select().fromTo(5, 4, 2, 5, 4, 3));
        Selection coldLeg = util.select().fromTo(4, 1, 4, 4, 2, 4).add(util.select().fromTo(0, 1, 4, 3, 1, 4))
                .add(util.select().fromTo(0, 1, 1, 0, 1, 3));
        Vec3 steamTop = util.vector().topOf(util.grid().at(2, 3, 1));

        scene.idle(10);
        scene.world().showSection(condenser, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(turbineSide, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(1, 1, 0, 2, 1, 0), 64);
        scene.idle(10);
        PonderFx.steam(scene, steamTop.add(0, 0.3, 0), new Vec3(0, -0.04, 0), 0.4F, 1200);
        PonderFx.pipeFlow(scene, PonderFx.FEED, 0.4F, 1200, util.vector().centerOf(util.grid().at(2, 1, 1)),
                util.vector().centerOf(util.grid().at(2, 1, 0)));
        PonderFx.line(scene, "The steam pipe on top and the hotwell pump below belong to the turbine's water")
                .key().outline(turbineSide).color(PonderPalette.WHITE).at(steamTop).show();

        scene.world().showSection(basins, Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "The cooling water is a second, separate loop between the waterboxes and a Cooling "
                        + "Tower. Never connect the two")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(5, 1, 4))).show();

        scene.world().showSection(warmLeg, Direction.DOWN);
        scene.world().showSection(sprays, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(4, 1, 1, 4, 2, 1), 64);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.HOT, 0.4F, 1200, util.vector().centerOf(util.grid().at(3, 1, 1)),
                util.vector().centerOf(util.grid().at(5, 1, 1)), util.vector().centerOf(util.grid().at(5, 4, 1)),
                util.vector().centerOf(util.grid().at(5, 4, 4)));
        PonderFx.line(scene, "A pump draws the warm water out of one waterbox and up to the sprays")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(5, 4, 2))).show();

        rain(scene, util, 5, 4, 6, 5, 4, 1000);
        scene.idle(15);
        scene.world().modifyBlocks(basins, s -> s.setValue(CoolingTowerBasinBlock.FILLED, true), false);
        PonderFx.line(scene, "It cools as it falls into the basins")
                .at(util.vector().blockSurface(util.grid().at(5, 2, 4), Direction.NORTH)).show();

        scene.world().showSection(coldLeg, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(4, 1, 4, 4, 2, 4), 64);
        scene.idle(10);
        PonderFx.pipeFlow(scene, PonderFx.COLD, 0.4F, 900, util.vector().centerOf(util.grid().at(5, 1, 4)),
                util.vector().centerOf(util.grid().at(0, 1, 4)), util.vector().centerOf(util.grid().at(0, 1, 1)),
                util.vector().centerOf(util.grid().at(1, 1, 1)));
        PonderFx.line(scene, "A second pump sends the cooled water back into the other waterbox")
                .key().color(PonderPalette.BLUE).at(util.vector().topOf(util.grid().at(1, 1, 4))).show();
        PonderFx.line(scene, "Both legs need a pump, since water only moves where a pump drives it. Keep the basins "
                        + "topped up too")
                .at(util.vector().topOf(util.grid().at(1, 1, 4))).show();
        scene.markAsFinished();
    }

    static void industrialPump(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("industrial_pump", "Using the Industrial Pump");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos pump = util.grid().at(3, 1, 2);
        BlockPos left = util.grid().at(0, 1, 2);
        BlockPos right = util.grid().at(6, 1, 2);
        Selection kinetics = util.select().fromTo(3, 1, 2, 3, 2, 2);
        Vec3 top = util.vector().topOf(pump);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 6, 3, 4), Direction.DOWN);
        scene.idle(20);
        scene.world().setKineticSpeed(kinetics, 64);
        PonderFx.flow(scene, PonderFx.COLD, 0.5F, 200, util.vector().centerOf(util.grid().at(1, 1, 2)),
                util.vector().centerOf(util.grid().at(5, 1, 2)));
        int intro = PonderFx.line(scene, "The Industrial Pump is a Mechanical Pump that moves fluid four times as fast, over the same "
                        + "reach")
                .key().at(util.vector().blockSurface(pump, Direction.WEST)).showNoWait();
        for (int i = 1; i <= 8; i++) {
            createTank(scene, left, 16000 - 2000 * i);
            createTank(scene, right, 2000 * i);
            scene.idle(12);
        }
        scene.idle(Math.max(10, intro - 86));

        scene.overlay().showControls(top, Pointing.DOWN, 40).withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.idle(7);
        scene.world().modifyBlock(pump, s -> s.setValue(BlockStateProperties.FACING, Direction.WEST), true);
        scene.world().setKineticSpeed(kinetics, 64);
        PonderFx.flow(scene, PonderFx.COLD, 0.5F, 100, util.vector().centerOf(util.grid().at(5, 1, 2)),
                util.vector().centerOf(util.grid().at(1, 1, 2)));
        PonderFx.line(scene, "It pushes the way its arrow points. A Wrench turns it around")
                .key().at(top).show();

        PonderFx.line(scene, "In a reactor's primary loop it is no faster: any pump there moves 4 mB a tick per RPM")
                .at(top).show();

        scene.world().modifyBlock(pump, s -> s.setValue(BlockStateProperties.FACING, Direction.EAST), false);
        scene.world().setKineticSpeed(kinetics, 64);
        scene.idle(10);
        Vec3 filter = util.vector().of(3.18, 1.97, 2.5);
        scene.overlay().showControls(filter, Pointing.DOWN, 60).rightClick();
        scene.idle(10);
        PonderFx.line(scene, "It also has a fluid filter. Hold right-click on its filter slot to open a wheel of "
                        + "fluids, then pick the only one it may move")
                .key().at(filter).show();
        scene.world().modifyBlockEntity(pump, IndustrialPumpBlockEntity.class,
                be -> be.setFilterFluid(BuiltInRegistries.FLUID.getKey(Fluids.WATER)));
        scene.overlay().showControls(filter, Pointing.DOWN, 60).withItem(new ItemStack(Items.WATER_BUCKET));
        scene.idle(20);
        PonderFx.line(scene, "A filtered pump keeps steam out of water lines and water out of steam lines. Both water "
                        + "circuits are plain water: keep their pipes apart")
                .at(filter).show();
        scene.markAsFinished();
    }
}
