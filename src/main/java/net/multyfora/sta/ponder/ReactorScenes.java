package net.multyfora.sta.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.reactor.ControlRodGuideBlock;
import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

final class ReactorScenes {

    private ReactorScenes() {
    }

    static void water(CreateSceneBuilder scene, BlockPos controller, float fill) {
        scene.world().modifyBlockEntity(controller, SteelVatBlockEntity.class, be -> be.getTank().setFluid(
                fill <= 0 ? FluidStack.EMPTY
                        : new FluidStack(Fluids.WATER, Math.round(be.getTank().getCapacity() * fill))));
    }

    static void fillGradually(CreateSceneBuilder scene, BlockPos controller, float from, float to, int steps,
            int ticksPerStep) {
        for (int i = 1; i <= steps; i++) {
            water(scene, controller, from + (to - from) * i / steps);
            scene.idle(ticksPerStep);
        }
    }

    static void structure(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("steel_vat_structure", "Building a Reactor Vessel");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection ports = util.select().fromTo(4, 2, 1, 4, 3, 1).add(util.select().fromTo(1, 2, 4, 1, 3, 4))
                .add(util.select().fromTo(7, 2, 4, 7, 3, 4)).add(util.select().fromTo(4, 2, 7, 4, 3, 7));
        scene.world().modifyBlocks(ports, s -> s.setValue(SteelVatBlock.PORT, SteelVatStructure.Port.NONE)
                .setValue(SteelVatBlock.FACING, Direction.NORTH), false);

        Selection inside = util.select().position(4, 2, 4);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (SteelVatStructure.isInterior(dx, dz, 2)) {
                    inside = inside.add(util.select().position(4 + dx, 2, 4 + dz));
                }
            }
        }
        Vec3 northFloor = util.vector().blockSurface(util.grid().at(4, 1, 1), Direction.NORTH);
        Vec3 northWall = util.vector().blockSurface(util.grid().at(4, 4, 1), Direction.NORTH);

        scene.idle(10);
        scene.world().showSection(util.select().layer(1), Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "The Steel Vat is the reactor's vessel. It is built in layers, starting with a solid floor")
                .key().at(northFloor).show();
        scene.overlay().showOutline(PonderPalette.WHITE, "footprint", util.select().layer(1), 100);
        PonderFx.line(scene, "Its outline is a square with the corners cut off, "
                        + "anywhere from a diamond to no cut at all")
                .at(util.vector().topOf(util.grid().at(2, 1, 2))).show();

        scene.world().showSection(util.select().layer(2), Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "The walls leave a diamond-shaped space inside. Its radius, 1 to 5, sets the size. "
                        + "This vessel has radius 2, so 13 columns for fuel")
                .key().outline(inside).color(PonderPalette.GREEN)
                .at(util.vector().topOf(util.grid().at(4, 2, 4))).show();
        PonderFx.line(scene, "A wider vessel fits more fuel columns, and more fuel makes more heat")
                .at(util.vector().topOf(util.grid().at(4, 2, 4))).show();

        Vec3 wallTop = util.vector().topOf(util.grid().at(3, 2, 1));
        scene.overlay().showControls(wallTop, Pointing.DOWN, 40)
                .withItem(new ItemStack(SplittheAtom.STEEL_VAT_ITEM.get()))
                .rightClick();
        scene.idle(10);
        scene.world().showSection(util.select().layer(3), Direction.DOWN);
        scene.idle(10);
        PonderFx.line(scene, "Place a Steel Vat on top of a wall to lay the whole ring at once. Sneak to place just one")
                .key().at(wallTop.add(0, 1, 0)).show();
        scene.world().showSection(util.select().layer(4), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().layer(5), Direction.DOWN);
        scene.idle(20);

        PonderFx.line(scene, "Floor and walls stand 4 to 32 blocks tall. A taller vessel holds more fuel and water")
                .at(northWall).show();
        PonderFx.line(scene, "The inside must stay clear: only Fuel Rods and Control Rods may stand in it. "
                        + "Its water is pumped in or poured from a bucket, never placed inside")
                .color(PonderPalette.RED).outline(inside.copy().add(util.select().fromTo(4, 3, 4, 4, 5, 4)))
                .at(util.vector().topOf(util.grid().at(4, 5, 4))).show();

        Selection windows = util.select().fromTo(2, 4, 2, 2, 5, 2).add(util.select().fromTo(3, 4, 1, 3, 5, 1))
                .add(util.select().fromTo(5, 4, 1, 5, 5, 1)).add(util.select().fromTo(1, 4, 3, 1, 5, 3));
        scene.world().setBlocks(windows, SplittheAtom.REACTOR_GLASS_CASING.get().defaultBlockState(), true);
        scene.idle(15);
        PonderFx.line(scene, "Reactor Glass Casing can stand in for any Steel Vat, so you can watch the core")
                .key().at(util.vector().blockSurface(util.grid().at(3, 5, 1), Direction.NORTH)).show();

        scene.world().showSection(util.select().layer(6), Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A complete lid seals the vessel. Only a sealed vessel can be held under pressure")
                .key().at(util.vector().topOf(util.grid().at(4, 6, 2))).show();

        scene.world().hideSection(util.select().layer(6), Direction.UP);
        scene.idle(25);
        PonderFx.line(scene, "Without a lid it is an open pool. It still runs, but its water boils at 100°C, "
                        + "too cool to raise useful steam")
                .at(util.vector().topOf(util.grid().at(4, 5, 2))).show();
        scene.world().showSection(util.select().layer(6), Direction.DOWN);
        scene.idle(15);

        scene.world().restoreBlocks(ports);
        scene.effects().indicateSuccess(util.grid().at(4, 2, 1));
        scene.effects().indicateSuccess(util.grid().at(1, 2, 4));
        scene.idle(15);
        PonderFx.line(scene, "Once it is complete, a pair of nozzles appears in the middle of each flat side")
                .key().outline(ports).at(util.vector().blockSurface(util.grid().at(4, 3, 1), Direction.NORTH)).show();
        PonderFx.line(scene, "The red outlet sits halfway up the walls. Hot water only ever leaves through it")
                .color(PonderPalette.RED).outline(util.select().position(4, 2, 1).add(util.select().position(1, 2, 4))).at(util.vector().blockSurface(util.grid().at(4, 2, 1), Direction.NORTH))
                .show();
        PonderFx.line(scene, "The blue inlet sits just above. Water only ever comes in through it")
                .color(PonderPalette.BLUE).outline(util.select().position(4, 3, 1).add(util.select().position(1, 3, 4))).at(util.vector().blockSurface(util.grid().at(4, 3, 1), Direction.NORTH))
                .show();

        scene.overlay().showControls(northWall, Pointing.DOWN, 90).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Engineer's Goggles show the vessel's water, temperature, pressure "
                        + "and how fast the core is heating it")
                .key().color(PonderPalette.BLUE).at(northWall).show();
        scene.markAsFinished();
    }

    static void core(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("reactor_core", "Running a Reactor Core");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(6, 1, 4);
        Selection rods = util.select().fromTo(4, 2, 2, 8, 4, 6).substract(util.select().position(controller));
        Selection vessel = util.select().fromTo(3, 1, 1, 9, 5, 7).substract(rods);
        Selection feed = util.select().fromTo(0, 1, 4, 2, 3, 5);
        Selection pumpKinetics = util.select().fromTo(2, 3, 4, 2, 3, 5);
        Selection centreRod = util.select().fromTo(6, 2, 4, 6, 4, 4);
        Selection cross = util.select().fromTo(5, 2, 4, 7, 4, 4).add(util.select().fromTo(6, 2, 3, 6, 4, 5))
                .substract(centreRod);
        Vec3 core = util.vector().centerOf(util.grid().at(6, 3, 4));
        Vec3 surface = util.vector().of(6.5, 5.6, 4.5);
        Vec3 glass = util.vector().blockSurface(util.grid().at(5, 3, 2), Direction.NORTH);

        scene.idle(10);
        scene.world().showSection(vessel, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "This open test vessel shows how fuel behaves. A real reactor is sealed and pressurised, "
                        + "as the next scenes show")
                .key().at(glass).show();

        scene.world().showSection(centreRod, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "Fuel Rods stand inside the vessel, stacked as tall as you like")
                .key().at(util.vector().topOf(util.grid().at(6, 4, 4))).show();

        scene.world().showSection(cross, Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "Rods boost one another. Each fuel rod around a rod, beside it or on its corner, "
                        + "adds 25%% to its heat")
                .key().outline(cross).color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(6, 4, 4)))
                .show();

        scene.world().showSection(rods, Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "So a packed core makes far more heat than the same rods spread out")
                .at(util.vector().topOf(util.grid().at(5, 4, 4))).show();
        PonderFx.line(scene, "Enrichment matters too: a rod at 6%% U-235 makes twice the heat of one at 3%%")
                .at(util.vector().topOf(util.grid().at(7, 4, 4))).show();

        PonderFx.line(scene, "But a dry rod makes nothing. Fuel only works under water, "
                        + "in step with how deeply it is covered")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(7, 4, 5))).show();

        BlockPos tamer = util.grid().at(5, 4, 3);
        scene.overlay().showControls(util.vector().topOf(tamer), Pointing.DOWN, 40)
                .withItem(new ItemStack(SplittheAtom.CONTROL_ROD.get()));
        scene.idle(10);
        scene.world().setBlock(tamer, SplittheAtom.CONTROL_ROD.get().defaultBlockState(), true);
        scene.idle(15);
        PonderFx.line(scene, "Before it gets wet, put at least one Control Rod beside the fuel. A core with no "
                        + "control rod touching any fuel runs away and explodes about 45 seconds after it starts")
                .key().color(PonderPalette.RED).outline(util.select().position(tamer))
                .at(util.vector().blockSurface(tamer, Direction.WEST)).longer(20).show();

        scene.world().showSection(feed, Direction.EAST);
        scene.idle(15);
        scene.world().setKineticSpeed(pumpKinetics, 64);
        PonderFx.flow(scene, PonderFx.COLD, 0.4F, 90, util.vector().centerOf(util.grid().at(0, 3, 4)),
                util.vector().centerOf(util.grid().at(3, 3, 4)));
        int pump = PonderFx.line(scene, "Pump water in through a blue inlet")
                .key().at(util.vector().topOf(util.grid().at(1, 3, 4))).showNoWait();
        scene.idle(20);
        fillGradually(scene, controller, 0, 0.45F, 6, 5);
        PonderFx.glow(scene, surface.add(0, -0.6, 0), 0.9, 0.25F, 40);
        fillGradually(scene, controller, 0.45F, 0.9F, 6, 5);
        scene.idle(Math.max(10, pump - 80));
        PonderFx.glow(scene, surface, 1.1, 0.8F, 520);
        PonderFx.line(scene, "With the rods covered, the core makes heat and lights the water with a blue Cherenkov glow")
                .at(glass).show();

        PonderFx.line(scene, "One reactor-grade Fuel Rod block, its heat raised as steam and run through a turbine, "
                        + "is worth roughly 250,000 SU")
                .key().color(PonderPalette.GREEN).at(core).show();

        for (int i = 0; i < 6; i++) {
            PonderFx.steam(scene, surface.add((i % 3 - 1) * 0.8, 0, (i / 3 - 0.5) * 1.2), new Vec3(0, 0.08, 0),
                    0.3F, 160);
        }
        int boil = PonderFx.line(scene, "An open vessel boils at 100°C and loses its water as steam. "
                        + "Keep pumping water in, or the core runs dry and stops")
                .key().color(PonderPalette.RED).at(surface).showNoWait();
        scene.world().setKineticSpeed(pumpKinetics, 0);
        fillGradually(scene, controller, 0.9F, 0.4F, 10, 8);
        scene.world().setKineticSpeed(pumpKinetics, 64);
        fillGradually(scene, controller, 0.4F, 0.9F, 6, 5);
        scene.idle(Math.max(10, boil - 110));

        PonderFx.line(scene, "In a sealed vessel the core holds itself steady: its heat falls from full at 290°C "
                        + "to none at 325°C")
                .key().at(core).show();
        PonderFx.line(scene, "So a sealed, pressurised core settles at whatever heat its steam generators take away")
                .at(core).show();
        PonderFx.line(scene, "If its heat isn't taken away, it simply throttles itself at 325°C. That only works "
                        + "while a Control Rod still reaches the fuel")
                .color(PonderPalette.GREEN).at(core).show();

        PonderFx.line(scene, "A running core is deadly. Sealed, the vessel holds it in; open or broken, it reaches "
                        + "48 blocks")
                .key().color(PonderPalette.RED).at(glass).show();
        PonderFx.line(scene, "Breaking any block of a finished vessel spills all its water at once. The core goes dry "
                        + "and its radiation escapes")
                .color(PonderPalette.RED).at(glass).show();
        PonderFx.line(scene, "Next: Control Rods to tune the heat, and a primary loop to carry it away")
                .at(core).show();
        scene.markAsFinished();
    }

    static void controlRods(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("control_rods", "Controlling the Core");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(4, 1, 4);
        BlockPos guide = util.grid().at(4, 6, 4);
        BlockPos pulley = util.grid().at(4, 11, 4);
        BlockPos gearshift = util.grid().at(4, 11, 6);
        Selection vessel = util.select().fromTo(1, 1, 1, 7, 5, 7);
        Selection lid = util.select().layer(6).substract(util.select().position(guide));
        Selection rods = util.select().fromTo(4, 7, 4, 4, 10, 4);
        Selection drive = util.select().fromTo(4, 11, 4, 4, 11, 6);
        Selection fixed = util.select().fromTo(3, 3, 4, 3, 5, 4);
        Vec3 core = util.vector().centerOf(util.grid().at(4, 4, 4));
        Vec3 glass = util.vector().blockSurface(util.grid().at(3, 4, 2), Direction.NORTH);
        Vec3 readout = util.vector().blockSurface(util.grid().at(2, 4, 3), Direction.WEST);
        Selection interior = util.select().position(4, 2, 4);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (SteelVatStructure.isInterior(dx, dz, 2)) {
                    interior = interior.add(util.select().fromTo(4 + dx, 2, 4 + dz, 4 + dx, 5, 4 + dz));
                }
            }
        }
        Selection cutaway = util.select().fromTo(1, 2, 1, 3, 5, 7).add(util.select().fromTo(1, 2, 1, 7, 5, 3))
                .substract(interior);

        scene.idle(10);
        scene.world().showSection(vessel, Direction.DOWN);
        water(scene, controller, 0.35F);
        scene.idle(10);
        PonderFx.glow(scene, core.add(0, -1, 0), 1.0, 0.5F, 200);

        PonderFx.line(scene, "Control Rods soak up the neutrons that keep fuel burning, so they slow the core down")
                .key().at(glass).show();

        scene.world().setBlocks(fixed, SplittheAtom.CONTROL_ROD.get().defaultBlockState(), true);
        scene.idle(10);
        scene.world().hideSection(cutaway, Direction.WEST);
        water(scene, controller, 0);
        scene.idle(15);
        PonderFx.line(scene, "The simplest way: place them straight into the core, in place of fuel")
                .at(util.vector().topOf(util.grid().at(3, 5, 4))).show();

        Selection sides = util.select().position(2, 3, 4).add(util.select().position(3, 3, 3))
                .add(util.select().position(3, 3, 5));
        Selection corners = util.select().position(4, 3, 3).add(util.select().position(4, 3, 5));
        scene.overlay().showOutline(PonderPalette.RED, "sides", sides, 130);
        PonderFx.line(scene, "A control rod right beside a fuel rod halves its heat...")
                .color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(3, 5, 3))).show();
        scene.overlay().showOutline(PonderPalette.OUTPUT, "corners", corners, 120);
        PonderFx.line(scene, "...one on its corner takes a quarter. Two beside it shut that fuel rod off completely")
                .color(PonderPalette.OUTPUT).at(util.vector().topOf(util.grid().at(4, 5, 3))).show();
        scene.world().restoreBlocks(fixed);
        scene.world().showSection(cutaway, Direction.EAST);
        scene.idle(15);
        water(scene, controller, 1);
        scene.idle(10);
        scene.world().showSection(lid, Direction.DOWN);
        scene.idle(10);
        PonderFx.glow(scene, core, 1.0, 0.6F, 220);

        scene.world().showSection(util.select().position(guide), Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "To move them while the reactor runs, put a Control Rod Guide in the lid. "
                        + "Rods slide through it without breaking the seal")
                .key().at(util.vector().topOf(guide)).show();

        ElementLink<WorldSectionElement> column = scene.world().showIndependentSection(rods, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(drive, Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "Hang a column of Control Rods above it, as tall as the fuel, from a Rope Pulley or a "
                        + "Sticky Mechanical Piston")
                .at(util.vector().blockSurface(util.grid().at(4, 9, 4), Direction.WEST)).show();

        scene.world().setKineticSpeed(drive, 32);
        scene.world().movePulley(pulley, 4, 60);
        scene.world().moveSection(column, util.vector().of(0, -4, 0), 60);
        scene.idle(60);
        scene.world().setKineticSpeed(drive, 0);
        scene.world().modifyBlock(guide, s -> s.setValue(ControlRodGuideBlock.ROD, true), false);
        scene.idle(10);
        PonderFx.glow(scene, core, 1.0, 0.08F, 140);
        PonderFx.line(scene, "Core heat: low").color(PonderPalette.BLUE).at(readout).longer(40).showNoWait();
        PonderFx.line(scene, "Lowered into the core, they cut its heat right down")
                .key().at(glass).show();

        scene.world().setKineticSpeed(drive, -32);
        scene.world().modifyBlock(guide, s -> s.setValue(ControlRodGuideBlock.ROD, false), false);
        scene.world().movePulley(pulley, -2, 40);
        scene.world().moveSection(column, util.vector().of(0, 2, 0), 40);
        scene.idle(40);
        scene.world().setKineticSpeed(drive, 0);
        PonderFx.glow(scene, core, 1.0, 0.25F, 160);
        PonderFx.line(scene, "Core heat: part").color(PonderPalette.OUTPUT).at(readout).longer(50).showNoWait();
        PonderFx.line(scene, "Pull them partway out for part power: only the length level with the fuel counts")
                .key().at(util.vector().blockSurface(util.grid().at(4, 7, 4), Direction.WEST)).show();

        scene.world().setKineticSpeed(drive, -32);
        scene.world().movePulley(pulley, -2, 40);
        scene.world().moveSection(column, util.vector().of(0, 2, 0), 40);
        scene.idle(40);
        PonderFx.glow(scene, core, 1.0, 0.6F, 400);
        PonderFx.line(scene, "Core heat: full").color(PonderPalette.RED).at(readout).showNoWait();
        PonderFx.line(scene, "Raise them fully and the core is back to full power")
                .at(glass).show();
        PonderFx.line(scene, "But keep another Control Rod beside the fuel. If none touches it, the core runs away "
                        + "and explodes about 45 seconds later")
                .key().color(PonderPalette.RED).at(glass).show();

        scene.world().setBlock(gearshift, AllBlocks.GEARSHIFT.getDefaultState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z), true);
        scene.world().setBlock(gearshift.above(), Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.FLOOR), false);
        scene.world().showSection(util.select().position(gearshift.above()), Direction.DOWN);
        scene.world().setKineticSpeed(drive, -32);
        scene.idle(20);
        PonderFx.line(scene, "For an emergency stop, run the drive through a Gearshift so it keeps pulling the rods up")
                .key().color(PonderPalette.GREEN).at(util.vector().blockSurface(gearshift, Direction.WEST)).show();
        scene.world().modifyBlock(gearshift.above(), s -> s.setValue(LeverBlock.POWERED, true), false);
        scene.effects().indicateRedstone(gearshift.above());
        scene.world().setKineticSpeed(drive, 32);
        scene.world().movePulley(pulley, 4, 50);
        scene.world().moveSection(column, util.vector().of(0, -4, 0), 50);
        scene.idle(50);
        scene.world().modifyBlock(guide, s -> s.setValue(ControlRodGuideBlock.ROD, true), false);
        PonderFx.glow(scene, core, 1.0, 0.08F, 140);
        PonderFx.line(scene, "Core heat: low").color(PonderPalette.BLUE).at(readout).longer(30).showNoWait();
        PonderFx.line(scene, "Power the Gearshift and it reverses: the rods drop into the core at once")
                .color(PonderPalette.GREEN).at(util.vector().blockSurface(gearshift, Direction.WEST)).show();
        PonderFx.line(scene, "Wire it to whatever should shut the reactor down, like a lever or a sensor")
                .at(util.vector().blockSurface(gearshift, Direction.WEST)).show();
        scene.markAsFinished();
    }

    static void loopBuild(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("primary_loop", "Building the Primary Loop");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(4, 1, 4);
        Selection vessel = util.select().fromTo(2, 1, 2, 6, 5, 6);
        Selection generator = util.select().fromTo(8, 1, 3, 9, 3, 4);
        Selection hotLeg = util.select().fromTo(4, 2, 1, 8, 2, 1).add(util.select().position(8, 2, 2))
                .add(util.select().position(6, 1, 1));
        Selection pumpKinetics = util.select().fromTo(6, 1, 1, 6, 2, 1);
        Selection coldLeg = util.select().position(7, 3, 4);
        BlockPos pump = util.grid().at(6, 2, 1);

        scene.idle(10);
        scene.world().showSection(vessel, Direction.DOWN);
        water(scene, controller, 0.9F);
        scene.idle(20);
        PonderFx.glow(scene, util.vector().centerOf(util.grid().at(4, 3, 4)), 0.6, 0.3F, 2000);
        PonderFx.line(scene, "A reactor's heat is carried away by its primary loop: water that circulates through "
                        + "Reactor Heat Pipes")
                .key().at(util.vector().blockSurface(util.grid().at(3, 3, 2), Direction.NORTH)).show();

        scene.world().showSection(generator, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "At the other end stands a Reinforced Tank. Once heat pipes touch it, it works as a Steam "
                        + "Generator")
                .outline(generator).at(util.vector().blockSurface(util.grid().at(8, 2, 3), Direction.NORTH)).show();

        scene.world().showSection(hotLeg, Direction.SOUTH);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.RED, "outlet", util.select().position(4, 2, 2), 80);
        PonderFx.line(scene, "Run a hot leg from a red outlet to the tank...")
                .key().color(PonderPalette.RED).outline(hotLeg)
                .at(util.vector().topOf(util.grid().at(7, 2, 1))).show();

        scene.rotateCameraY(180);
        scene.idle(25);
        scene.world().showSection(coldLeg, Direction.WEST);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.BLUE, "inlet", util.select().position(6, 3, 4), 80);
        PonderFx.line(scene, "...and a cold leg from the tank back to a blue inlet")
                .color(PonderPalette.BLUE).outline(coldLeg)
                .at(util.vector().blockSurface(util.grid().at(7, 3, 4), Direction.SOUTH)).show();
        scene.rotateCameraY(-180);
        scene.idle(25);

        PonderFx.line(scene, "Keep the two legs apart. Heat pipes that touch join into one run, and a run that reaches "
                        + "both an outlet and an inlet carries no heat")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(8, 2, 2))).show();

        scene.world().setKineticSpeed(pumpKinetics, 64);
        scene.effects().rotationSpeedIndicator(util.grid().at(6, 1, 1));
        scene.idle(10);
        PonderFx.line(scene, "Water only moves when a pump drives it. Any pump, Mechanical or Industrial, moves "
                        + "4 mB a tick per RPM here")
                .key().at(util.vector().topOf(pump)).show();

        PonderFx.Line point = PonderFx.line(scene, "One pump is enough, in either leg. Point it along the loop: "
                        + "from the vessel, to the tank and back")
                .color(PonderPalette.GREEN).at(util.vector().topOf(pump));
        flows(scene, util, point.duration() + 10);
        point.show();

        scene.overlay().showControls(util.vector().topOf(pump), Pointing.DOWN, 40)
                .withItem(AllItems.WRENCH.asStack()).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(pump, s -> s.setValue(BlockStateProperties.FACING, Direction.WEST), false);
        scene.effects().indicateRedstone(pump);
        scene.idle(10);
        PonderFx.line(scene, "A pump pointing backwards stops that steam generator's loop")
                .key().color(PonderPalette.RED).at(util.vector().topOf(pump)).show();
        scene.world().modifyBlock(pump, s -> s.setValue(BlockStateProperties.FACING, Direction.EAST), false);
        scene.effects().indicateSuccess(pump);
        scene.idle(10);
        PonderFx.line(scene, "Use Reinforced Fluid Pipes or Heat Pipes on the loop. Ordinary Fluid Pipes joined to a "
                        + "pressurised loop burst")
                .color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(5, 2, 1))).show();

        PonderFx.Line several = PonderFx.line(scene, "One vessel can feed several steam generators, each with its own "
                        + "hot and cold leg")
                .at(util.vector().blockSurface(util.grid().at(3, 3, 2), Direction.NORTH));
        flows(scene, util, several.duration() + 10);
        several.show();
        scene.markAsFinished();
    }

    private static void flows(CreateSceneBuilder scene, SceneBuildingUtil util, int ticks) {
        PonderFx.flow(scene, PonderFx.HOT, 0.5F, ticks, util.vector().centerOf(util.grid().at(4, 2, 1)),
                util.vector().centerOf(util.grid().at(8, 2, 1)), util.vector().centerOf(util.grid().at(8, 2, 2)));
        PonderFx.flow(scene, PonderFx.COLD, 0.5F, ticks, util.vector().centerOf(util.grid().at(8, 3, 4)),
                util.vector().centerOf(util.grid().at(6, 3, 4)));
    }

    static void loopRun(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("primary_loop_running", "Running the Primary Loop");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(4, 1, 4);
        Selection pressuriser = util.select().fromTo(5, 3, 1, 5, 4, 1).add(util.select().position(5, 4, 0));
        Selection feedwater = util.select().fromTo(10, 1, 4, 11, 2, 4);
        Selection steamLine = util.select().fromTo(9, 4, 3, 9, 5, 3);
        Selection plant = util.select().fromTo(2, 1, 0, 11, 5, 6).substract(pressuriser).substract(steamLine)
                .substract(feedwater);

        scene.world().setKineticSpeed(util.select().fromTo(6, 1, 1, 6, 2, 1), 64);
        scene.idle(10);
        scene.world().showSection(plant, Direction.DOWN);
        water(scene, controller, 0.9F);
        scene.idle(20);
        PonderFx.glow(scene, util.vector().centerOf(util.grid().at(4, 3, 4)), 0.6, 0.4F, 1500);
        flows(scene, util, 1200);

        int fill = PonderFx.line(scene, "When the pump starts, the loop fills itself from the vessel. "
                        + "Keep the vessel's water above its red outlet")
                .key().at(util.vector().blockSurface(util.grid().at(4, 2, 2), Direction.NORTH)).showNoWait();
        scene.idle(20);
        fillGradually(scene, controller, 0.9F, 0.75F, 6, 8);
        scene.idle(Math.max(10, fill - 58));
        PonderFx.line(scene, "Filling takes 125 mB for each pipe and pump, and 25 mB for each tank block")
                .at(util.vector().topOf(util.grid().at(7, 2, 1))).show();

        PonderFx.line(scene, "Once the loop is full, the hot water runs through a bundle of tubes inside the tank "
                        + "and boils the tank's own water")
                .key().at(util.vector().blockSurface(util.grid().at(8, 2, 3), Direction.NORTH)).show();
        PonderFx.line(scene, "The faster the pump turns, the more hot water reaches the tank, and the more heat it "
                        + "can carry away")
                .at(util.vector().topOf(util.grid().at(6, 2, 1))).show();

        scene.world().showSection(feedwater, Direction.WEST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(10, 1, 4, 10, 2, 4), 32);
        PonderFx.flow(scene, PonderFx.COLD, 0.4F, 300, util.vector().centerOf(util.grid().at(11, 2, 4)),
                util.vector().centerOf(util.grid().at(9, 2, 4)));
        PonderFx.line(scene, "The tank's own water is a separate circuit, the feedwater. Pump plain water into it, "
                        + "usually from a Condenser")
                .key().color(PonderPalette.BLUE).at(util.vector().topOf(util.grid().at(10, 2, 4))).show();

        scene.world().showSection(steamLine, Direction.DOWN);
        scene.idle(10);
        PonderFx.steam(scene, util.vector().topOf(util.grid().at(9, 5, 3)), new Vec3(0, 0.12, 0), 0.6F, 700);
        PonderFx.line(scene, "Steam gathers at the top. Take it off with Reinforced Fluid Pipes to drive a turbine")
                .key().at(util.vector().topOf(util.grid().at(9, 5, 3))).show();

        scene.world().showSection(pressuriser, Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "To get really hot water and strong steam, the loop also needs a Pressuriser. "
                        + "Look it up next")
                .at(util.vector().blockSurface(util.grid().at(5, 4, 1), Direction.NORTH)).show();

        Vec3 tankFace = util.vector().blockSurface(util.grid().at(8, 3, 3), Direction.NORTH);
        scene.overlay().showControls(tankFace, Pointing.LEFT, 160).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles on the tank show the loop's state, and if it isn't flowing, why")
                .key().color(PonderPalette.BLUE).at(tankFace).show();
        scene.markAsFinished();
    }

    static void pressuriser(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("pressuriser", "Pressurising the Reactor");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(4, 1, 4);
        Selection pressuriser = util.select().fromTo(5, 3, 1, 5, 4, 1);
        Selection shaft = util.select().position(5, 4, 0);
        Selection kinetic = util.select().fromTo(5, 4, 0, 5, 4, 1);
        Selection everything = util.select().fromTo(2, 1, 0, 11, 6, 6).substract(pressuriser).substract(shaft);
        BlockPos lower = util.grid().at(5, 3, 1);
        BlockPos upper = util.grid().at(5, 4, 1);
        BlockPos drive = util.grid().at(5, 4, 0);
        Vec3 face = util.vector().blockSurface(upper, Direction.WEST);
        Vec3 vesselFace = util.vector().blockSurface(util.grid().at(3, 3, 2), Direction.NORTH);
        Vec3 lid = util.vector().topOf(util.grid().at(4, 5, 4));

        scene.world().setKineticSpeed(util.select().fromTo(6, 1, 1, 6, 2, 1), 64);
        scene.world().setKineticSpeed(util.select().fromTo(10, 1, 4, 10, 2, 4), 32);
        scene.idle(10);
        scene.world().showSection(everything, Direction.DOWN);
        water(scene, controller, 0.85F);
        scene.idle(20);
        PonderFx.glow(scene, util.vector().centerOf(util.grid().at(4, 3, 4)), 0.6, 0.4F, 1500);
        flows(scene, util, 1500);

        PonderFx.line(scene, "Pressure is measured in kPa. Air is about 100 kPa, and 1 MPa is 1000 kPa")
                .key().at(vesselFace).show();
        PonderFx.line(scene, "At normal pressure water boils at 100°C, far too cool to raise good steam in the generator")
                .at(vesselFace).show();

        scene.world().showSection(pressuriser, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A Pressuriser holds the whole sealed vessel and its loop under pressure, so the water gets "
                        + "far hotter without boiling")
                .key().at(face).show();
        scene.overlay().showOutline(PonderPalette.WHITE, "port", util.select().position(lower)
                .add(util.select().position(5, 2, 1)), 100);
        PonderFx.line(scene, "It is two blocks tall. Its only pipe connection is underneath, so stand it on the hot leg")
                .at(util.vector().blockSurface(lower, Direction.WEST)).show();

        scene.world().showSection(shaft, Direction.SOUTH);
        scene.idle(10);
        scene.world().setKineticSpeed(kinetic, 128);
        scene.effects().rotationSpeedIndicator(drive);
        scene.idle(10);
        PonderFx.line(scene, "Drive its upper half with a shaft. The faster it turns, the higher the pressure: "
                        + "128 RPM holds about 10 MPa")
                .key().at(util.vector().blockSurface(drive, Direction.NORTH)).show();
        scene.world().setKineticSpeed(kinetic, 256);
        scene.effects().rotationSpeedIndicator(drive);
        PonderFx.line(scene, "256 RPM holds the full 20 MPa, past the 15 MPa that tanks and reinforced pipes can take. "
                        + "Pressure builds up over about twelve seconds, and it costs 8 SU per RPM")
                .at(util.vector().blockSurface(drive, Direction.NORTH)).show();

        PonderFx.line(scene, "At 15 MPa water boils at about 342°C, above the 325°C where the core throttles itself, "
                        + "so the core can never boil dry")
                .key().color(PonderPalette.GREEN).at(lid).show();
        PonderFx.line(scene, "So keep it above about 155 RPM. Below that the water can boil before the core "
                        + "throttles itself")
                .color(PonderPalette.RED).at(util.vector().blockSurface(drive, Direction.NORTH)).show();

        scene.world().setKineticSpeed(kinetic, 32);
        scene.effects().rotationSpeedIndicator(drive);
        scene.idle(5);
        PonderFx.steam(scene, util.vector().topOf(upper), new Vec3(0, 0.18, 0), 1.2F, 70);
        PonderFx.line(scene, "Slow it down and it vents steam from its relief valve until the pressure falls to match")
                .key().at(util.vector().topOf(upper)).show();

        scene.world().setKineticSpeed(kinetic, 0);
        PonderFx.steam(scene, lid.add(0, 0.2, 0), new Vec3(0, 0.12, 0), 2.0F, 160);
        PonderFx.steam(scene, util.vector().topOf(upper), new Vec3(0, 0.18, 0), 1.5F, 100);
        int dry = PonderFx.line(scene, "Stop it while the core is hot and the pressure drains away. The hot water "
                        + "flashes to steam and the vessel boils itself dry")
                .key().color(PonderPalette.RED).at(lid).showNoWait();
        fillGradually(scene, controller, 0.85F, 0.35F, 10, 10);
        scene.idle(Math.max(10, dry - 90));
        scene.world().setKineticSpeed(kinetic, 256);
        water(scene, controller, 0.85F);

        scene.overlay().showControls(face, Pointing.LEFT, 90).withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Goggles show the pressure it is holding")
                .color(PonderPalette.BLUE).at(face).show();
        PonderFx.line(scene, "Next: the Steam Generator's steam goes to a turbine")
                .at(util.vector().blockSurface(util.grid().at(8, 3, 3), Direction.NORTH)).show();
        scene.markAsFinished();
    }
}
