package net.multyfora.sta.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.centrifuge.BasicCentrifugeBlock;
import net.multyfora.sta.centrifuge.BasicCentrifugeBlockEntity;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class CentrifugeScenes {

    private CentrifugeScenes() {
    }

    static void basics(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("basic_centrifuge", "Making Uranium Hexafluoride");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos centrifuge = util.grid().at(2, 1, 2);
        Selection drive = util.select().position(2, 0, 2).add(util.select().position(3, 0, 3));
        Selection machine = util.select().position(centrifuge);
        Selection kinetics = drive.copy().add(machine);
        Selection hopper = util.select().fromTo(3, 1, 2, 3, 2, 2);
        Selection funnel = util.select().position(1, 1, 2);
        Vec3 lid = util.vector().topOf(centrifuge);
        Vec3 side = util.vector().blockSurface(centrifuge, Direction.NORTH);

        scene.idle(10);
        scene.world().showSection(machine, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "The Basic Centrifuge turns Yellowcake into Uranium Hexafluoride, and enriches it")
                .key().at(side).show();

        scene.world().showSection(drive, Direction.UP);
        scene.idle(10);
        scene.world().setKineticSpeed(kinetics, 64);
        scene.effects().rotationSpeedIndicator(centrifuge.below());
        PonderFx.line(scene, "It takes Rotational Force from a shaft or cogwheel underneath, at 6 SU of stress per RPM")
                .key().at(util.vector().blockSurface(centrifuge, Direction.DOWN)).show();
        PonderFx.line(scene, "It needs at least 32 RPM to spin up")
                .color(PonderPalette.RED).at(util.vector().blockSurface(centrifuge.below(), Direction.WEST)).show();

        scene.overlay().showControls(lid, Pointing.DOWN, 40).rightClick();
        scene.idle(7);
        scene.world().modifyBlock(centrifuge, s -> s.setValue(BasicCentrifugeBlock.OPEN, true), false);
        scene.idle(20);
        PonderFx.line(scene, "Right-click it to open or close the lid")
                .key().at(lid).show();

        scene.overlay().showControls(lid, Pointing.DOWN, 30)
                .withItem(new ItemStack(SplittheAtom.YELLOWCAKE.get()))
                .rightClick();
        scene.idle(7);
        fill(scene, util, centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get(), 4), ItemStack.EMPTY);
        scene.idle(30);
        scene.overlay().showControls(lid, Pointing.DOWN, 30)
                .withItem(new ItemStack(SplittheAtom.FLUORIDE.get()))
                .rightClick();
        scene.idle(7);
        fill(scene, util, centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get(), 4),
                new ItemStack(SplittheAtom.FLUORIDE.get(), 4));
        scene.idle(20);
        PonderFx.line(scene, "While it is open, right-click with Yellowcake and Fluoride to load them")
                .key().at(lid).show();

        scene.overlay().showControls(lid, Pointing.DOWN, 40).rightClick();
        scene.idle(7);
        scene.world().modifyBlock(centrifuge, s -> s.setValue(BasicCentrifugeBlock.OPEN, false), false);
        scene.world().setKineticSpeed(kinetics, 64);
        scene.idle(20);
        PonderFx.line(scene, "Close the lid again: it only spins with the lid sealed")
                .key().at(lid).show();

        int run = PonderFx.line(scene, "Each run turns one Yellowcake and one Fluoride into Uranium Hexafluoride at "
                        + "1.08%% U-235. U-235 is the part of uranium that burns")
                .at(side).showNoWait();
        scene.idle(run / 2);
        ItemStack hexafluoride = PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 1, 1.08F);
        fill(scene, util, centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get(), 3),
                new ItemStack(SplittheAtom.FLUORIDE.get(), 3), ItemStack.EMPTY, hexafluoride,
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 9));
        scene.idle(run / 2 + 10);

        PonderFx.line(scene, "...and leaves 3 to 15 Nuclear Waste behind every time")
                .color(PonderPalette.RED).at(side).show();
        PonderFx.line(scene, "At 256 RPM a run takes just over a second. At 32 RPM it takes ten")
                .at(side).show();

        scene.overlay().showControls(lid, Pointing.DOWN, 40).rightClick();
        scene.idle(7);
        scene.world().modifyBlock(centrifuge, s -> s.setValue(BasicCentrifugeBlock.OPEN, true), false);
        scene.idle(20);
        scene.overlay().showControls(lid, Pointing.DOWN, 30).rightClick();
        scene.idle(7);
        fill(scene, util, centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get(), 3),
                new ItemStack(SplittheAtom.FLUORIDE.get(), 3), ItemStack.EMPTY, ItemStack.EMPTY,
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 9));
        scene.idle(30);
        PonderFx.line(scene, "With the lid open, an empty hand takes out the hexafluoride first, then the waste")
                .key().at(lid).show();

        scene.world().modifyBlock(centrifuge, s -> s.setValue(BasicCentrifugeBlock.OPEN, false), false);
        scene.world().setKineticSpeed(kinetics, 64);
        scene.idle(10);
        scene.world().showSection(hopper, Direction.WEST);
        scene.idle(10);
        scene.world().showSection(funnel, Direction.EAST);
        scene.idle(20);
        PonderFx.line(scene, "Hoppers, Chutes and Funnels can load it too: each item goes into its own slot")
                .key().at(util.vector().blockSurface(util.grid().at(3, 1, 2), Direction.NORTH)).show();

        for (int i = 0; i < 3; i++) {
            scene.world().createItemEntity(util.vector().centerOf(util.grid().at(1, 1, 2)).add(-0.3, -0.25, 0),
                    util.vector().of(-0.08, 0.1, 0), i == 2
                            ? new ItemStack(SplittheAtom.NUCLEAR_WASTE.get())
                            : PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 1.08F));
            scene.idle(25);
        }
        PonderFx.line(scene, "Only finished hexafluoride and waste can be pulled back out")
                .at(util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.WEST)).show();
        PonderFx.line(scene, "When the waste or product slot is full the centrifuge stops, so keep both emptied").color(PonderPalette.RED)
                .at(util.vector().topOf(centrifuge)).show();

        scene.overlay().showControls(lid.add(0, 0.2, 0), Pointing.DOWN, 80)
                .withItem(AllItems.GOGGLES.asStack());
        PonderFx.line(scene, "Engineer's Goggles show what is inside, how far the run has got, or why it has stopped")
                .color(PonderPalette.BLUE).at(lid).show();
        PonderFx.line(scene, "One run only reaches 1.08%%. The next scene shows how to enrich it to reactor grade")
                .at(side).show();
        scene.markAsFinished();
    }

    static void enrichment(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("uranium_enrichment", "Enriching Uranium in a Cascade");
        PonderFx.plate(scene);
        Selection cogs = util.select().fromTo(1, 0, 2, 5, 0, 2);
        scene.world().showSection(util.select().layer(0).substract(cogs), Direction.UP);

        BlockPos first = util.grid().at(1, 1, 2);
        BlockPos second = util.grid().at(3, 1, 2);
        BlockPos third = util.grid().at(5, 1, 2);
        BlockPos[] stages = { first, second, third };
        float[] grades = { 1.08F, 1.61F, 2.39F, 3.54F };

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 0, 2, 2, 0, 2), Direction.UP);
        scene.world().showSection(util.select().position(first), Direction.DOWN);
        scene.world().setKineticSpeed(util.select().position(1, 0, 2), 64);
        scene.world().setKineticSpeed(util.select().position(2, 0, 2), -64);
        scene.world().setKineticSpeed(util.select().position(first), 64);
        fill(scene, util, first, ItemStack.EMPTY, ItemStack.EMPTY,
                PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 2, 1.08F));
        scene.idle(20);

        PonderFx.line(scene, "Natural uranium is only 0.72%% U-235. Reactor fuel wants about 3%%, which takes a few "
                        + "trips through centrifuges")
                .key().at(util.vector().blockSurface(first, Direction.NORTH)).show();

        int pass = PonderFx.line(scene, "Put Uranium Hexafluoride back into a centrifuge, no Fluoride needed: each run "
                        + "takes two and returns one, richer in U-235")
                .at(util.vector().topOf(first)).showNoWait();
        scene.idle(pass / 2);
        fill(scene, util, first, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 1.61F),
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        scene.overlay().showControls(util.vector().topOf(first), Pointing.DOWN, 50)
                .withItem(PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 1.61F));
        scene.idle(pass / 2 + 10);

        scene.world().showSection(util.select().fromTo(3, 0, 2, 5, 0, 2), Direction.UP);
        scene.world().showSection(util.select().position(second), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(third), Direction.DOWN);
        scene.world().setKineticSpeed(util.select().position(second), 64);
        scene.world().setKineticSpeed(util.select().position(third), 64);
        scene.world().setKineticSpeed(util.select().fromTo(3, 0, 2, 3, 0, 2).add(util.select().position(5, 0, 2)),
                64);
        scene.world().setKineticSpeed(util.select().position(4, 0, 2), -64);
        scene.idle(20);

        PonderFx.line(scene, "Feed the product of one centrifuge into the next to build a cascade, with Funnels, "
                        + "Chutes or Mechanical Arms")
                .key().at(util.vector().topOf(second)).show();

        for (int i = 0; i < 3; i++) {
            fill(scene, util, stages[i], ItemStack.EMPTY, ItemStack.EMPTY,
                    PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 2, grades[i]));
        }
        scene.idle(20);
        for (int i = 0; i < 3; i++) {
            scene.overlay().showText(55)
                    .colored(PonderPalette.GREEN)
                    .text("%s%% to %s%%", grades[i], grades[i + 1])
                    .pointAt(util.vector().topOf(stages[i]))
                    .placeNearTarget();
            if (i < 2) {
                scene.world().createItemEntity(util.vector().topOf(stages[i]).add(0, 0.2, 0),
                        util.vector().of(0.11, 0.3, 0),
                        PonderItems.enriched(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), grades[i + 1]));
            }
            scene.world().createItemEntity(util.vector().topOf(stages[i]).add(0, 0.2, 0),
                    util.vector().of(0, 0.25, -0.1), new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
            scene.idle(60);
        }
        scene.idle(10);

        PonderFx.line(scene, "Three passes give 3.54%%, good reactor fuel. Each pass halves the amount, so one costs eight "
                        + "Yellowcake and eight Fluoride")
                .key().color(PonderPalette.GREEN).at(util.vector().blockSurface(third, Direction.NORTH)).show();

        PonderFx.line(scene, "Enrichment stops at 90%%: seventeen passes after the first run, so one 90%% Hexafluoride "
                        + "costs 131,072 Yellowcake. It will not go back in")
                .color(PonderPalette.RED).at(util.vector().topOf(third)).show();

        PonderFx.line(scene, "Only identical grades stack, so give each stage of the cascade its own grade, and filter "
                        + "the waste out of the line")
                .at(util.vector().topOf(second)).show();
        PonderFx.line(scene, "The grade stays with the uranium through crushing and pressing. A Fuel Rod takes the "
                        + "average grade of its pellets")
                .color(PonderPalette.GREEN)
                .at(util.vector().topOf(util.grid().at(3, 1, 2))).show();

        PonderFx.line(scene, "Every pass leaves 3 to 15 Nuclear Waste. See the Nuclear Waste scene before you stockpile "
                        + "it")
                .key().color(PonderPalette.RED).at(util.vector().blockSurface(first, Direction.NORTH)).show();
        scene.markAsFinished();
    }

    private static void fill(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack... slots) {
        scene.world().modifyBlockEntityNBT(util.select().position(pos),
                BasicCentrifugeBlockEntity.class,
                nbt -> nbt.put("Inventory", PonderItems.inventory(scene, 5, slots)));
    }
}
