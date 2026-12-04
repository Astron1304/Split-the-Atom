package net.multyfora.sta.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.particle.StaParticles;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class OverviewScenes {

    private OverviewScenes() {
    }

    static void plant(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("plant_overview", "A Whole Nuclear Power Plant");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos controller = util.grid().at(4, 1, 4);
        Selection vessel = util.select().fromTo(2, 1, 2, 6, 5, 6);
        Selection rods = util.select().fromTo(3, 6, 4, 4, 8, 4);
        Selection hotLeg = util.select().fromTo(4, 2, 1, 8, 2, 1).add(util.select().position(8, 2, 2))
                .add(util.select().position(6, 1, 1));
        Selection pressuriser = util.select().fromTo(5, 3, 1, 5, 4, 1).add(util.select().position(5, 4, 0));
        Selection coldLeg = util.select().position(7, 3, 4);
        Selection tank = util.select().fromTo(8, 1, 3, 9, 3, 4);
        Selection steamLine = util.select().fromTo(9, 4, 4, 9, 11, 4).add(util.select().fromTo(9, 11, 5, 9, 11, 10));
        Selection turbine = util.select().fromTo(3, 3, 7, 8, 11, 13).substract(util.select().fromTo(3, 1, 9, 3, 2, 11))
                .add(util.select().fromTo(7, 1, 9, 7, 3, 9)).add(util.select().fromTo(7, 1, 11, 7, 3, 11));
        Selection generator = util.select().fromTo(0, 7, 10, 2, 7, 10).add(util.select().fromTo(1, 1, 10, 1, 6, 10));
        Selection condenser = util.select().fromTo(3, 1, 9, 3, 2, 11);
        Selection feed = util.select().fromTo(4, 1, 10, 8, 1, 10).add(util.select().position(5, 1, 11))
                .add(util.select().fromTo(8, 1, 5, 8, 1, 9));
        Selection tower = util.select().fromTo(0, 1, 5, 1, 1, 6).add(util.select().fromTo(0, 5, 5, 1, 5, 6));
        Selection cooling = util.select().fromTo(1, 1, 7, 3, 1, 7).add(util.select().fromTo(3, 1, 8, 4, 1, 8))
                .add(util.select().fromTo(0, 1, 12, 3, 1, 12)).add(util.select().fromTo(0, 1, 11, 1, 1, 11))
                .add(util.select().fromTo(0, 1, 9, 0, 1, 10)).add(util.select().fromTo(0, 2, 9, 0, 5, 9))
                .add(util.select().fromTo(0, 5, 7, 0, 5, 8));
        Selection spinning = turbine.copy().add(util.select().fromTo(0, 7, 10, 2, 7, 10));
        Vec3 vesselFace = util.vector().blockSurface(util.grid().at(3, 3, 2), Direction.NORTH);

        scene.idle(10);
        scene.world().showSection(vessel, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(rods, Direction.DOWN);
        ReactorScenes.water(scene, controller, 0.9F);
        scene.idle(20);
        PonderFx.glow(scene, util.vector().centerOf(util.grid().at(4, 3, 4)), 0.6, 0.4F, 3000);
        PonderFx.line(scene, "This is a whole nuclear power plant: the chain every other scene in this mod builds a "
                        + "part of")
                .key().free().show();
        PonderFx.line(scene, "1. The Reactor Vessel. Fuel Rods under water make the heat")
                .key().outline(vessel).color(PonderPalette.WHITE).at(vesselFace).show();
        PonderFx.line(scene, "Control Rods hung through its lid tune that heat. At least one must always reach into "
                        + "the core, or it runs away and explodes")
                .outline(rods).color(PonderPalette.RED).at(util.vector().blockSurface(util.grid().at(4, 7, 4),
                        Direction.WEST)).longer(10).show();

        scene.world().showSection(hotLeg, Direction.DOWN);
        scene.world().showSection(coldLeg, Direction.DOWN);
        scene.world().showSection(pressuriser, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(6, 1, 1, 6, 2, 1), 64);
        scene.world().setKineticSpeed(util.select().fromTo(5, 4, 0, 5, 4, 1), 256);
        scene.idle(10);
        scene.world().showSection(tank, Direction.DOWN);
        scene.idle(10);
        PonderFx.flow(scene, PonderFx.HOT, 0.5F, 3000, util.vector().centerOf(util.grid().at(4, 2, 1)),
                util.vector().centerOf(util.grid().at(8, 2, 1)), util.vector().centerOf(util.grid().at(8, 2, 2)));
        PonderFx.flow(scene, PonderFx.COLD, 0.5F, 3000, util.vector().centerOf(util.grid().at(8, 3, 4)),
                util.vector().centerOf(util.grid().at(6, 3, 4)));
        PonderFx.line(scene, "2. The primary loop. A pump drives the reactor's water through Heat Pipes to a Steam "
                        + "Generator and back")
                .key().outline(hotLeg.copy().add(coldLeg)).color(PonderPalette.RED)
                .at(util.vector().topOf(util.grid().at(7, 2, 1))).show();
        PonderFx.line(scene, "The Pressuriser on that loop keeps the hot water from boiling")
                .outline(pressuriser).color(PonderPalette.OUTPUT)
                .at(util.vector().blockSurface(util.grid().at(5, 4, 1), Direction.NORTH)).show();
        PonderFx.line(scene, "3. The Steam Generator, a Reinforced Tank. The hot loop boils a separate supply of water "
                        + "into steam")
                .outline(tank).color(PonderPalette.WHITE)
                .at(util.vector().blockSurface(util.grid().at(8, 2, 3), Direction.NORTH)).show();

        scene.world().showSection(steamLine, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(turbine, Direction.DOWN);
        scene.idle(10);
        PonderFx.flow(scene, StaParticles.STEAM.get(), 0.15F, 3000, util.vector().centerOf(util.grid().at(9, 4, 4)),
                util.vector().centerOf(util.grid().at(9, 11, 4)), util.vector().centerOf(util.grid().at(9, 11, 10)));
        PonderFx.line(scene, "4. The turbine. Steam flows to it through Reinforced Fluid Pipes on its own pressure, "
                        + "no pump needed, and spins its shaft")
                .key().outline(turbine.copy().add(steamLine)).color(PonderPalette.WHITE)
                .at(util.vector().topOf(util.grid().at(6, 11, 10))).show();

        scene.world().showSection(generator, Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(spinning, 128);
        scene.effects().rotationSpeedIndicator(util.grid().at(2, 7, 10));
        PonderFx.line(scene, "5. The shaft drives Create machines directly, or an Electric Generator that turns it "
                        + "into FE for other mods")
                .outline(generator).color(PonderPalette.WHITE)
                .at(util.vector().blockSurface(util.grid().at(0, 7, 10), Direction.WEST)).show();

        scene.rotateCameraY(-90);
        scene.idle(25);
        scene.world().showSection(condenser, Direction.UP);
        scene.idle(10);
        scene.world().showSection(feed, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(5, 1, 10, 5, 1, 11), 64);
        scene.idle(10);
        PonderFx.flow(scene, PonderFx.COLD, 0.4F, 3000, util.vector().centerOf(util.grid().at(4, 1, 10)),
                util.vector().centerOf(util.grid().at(8, 1, 10)), util.vector().centerOf(util.grid().at(8, 1, 5)));
        PonderFx.line(scene, "6. The Condenser under the turbine turns its spent steam back into water, and a pump "
                        + "returns that water to the Steam Generator")
                .key().outline(condenser.copy().add(feed)).color(PonderPalette.BLUE)
                .at(util.vector().blockSurface(util.grid().at(3, 2, 10), Direction.WEST)).longer(20).show();

        scene.world().showSection(tower, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(cooling, Direction.DOWN);
        scene.world().setKineticSpeed(util.select().fromTo(3, 1, 8, 4, 1, 8), 64);
        scene.world().setKineticSpeed(util.select().fromTo(0, 1, 11, 1, 1, 11), 64);
        scene.idle(10);
        PonderFx.flow(scene, PonderFx.COOLING, 0.4F, 3000, util.vector().centerOf(util.grid().at(1, 1, 7)),
                util.vector().centerOf(util.grid().at(3, 1, 7)), util.vector().centerOf(util.grid().at(3, 1, 8)));
        PonderFx.flow(scene, PonderFx.COOLING, 0.4F, 3000, util.vector().centerOf(util.grid().at(3, 1, 12)),
                util.vector().centerOf(util.grid().at(0, 1, 12)), util.vector().centerOf(util.grid().at(0, 1, 9)),
                util.vector().centerOf(util.grid().at(0, 5, 9)), util.vector().centerOf(util.grid().at(0, 5, 7)));
        for (int i = 0; i < 4; i++) {
            BlockPos spray = util.grid().at(i % 2, 5, 5 + i / 2);
            scene.effects().emitParticles(util.vector().blockSurface(spray, Direction.DOWN),
                    scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.FALLING_WATER, Vec3.ZERO), 1.0F,
                    3000);
            PonderFx.steam(scene, util.vector().topOf(spray), new Vec3(0, 0.06, 0), 0.25F, 3000);
        }
        PonderFx.line(scene, "7. A third circuit, cooling water, carries the waste heat from the Condenser to a "
                        + "Cooling Tower and back")
                .key().outline(tower.copy().add(cooling)).color(PonderPalette.GREEN)
                .at(util.vector().blockSurface(util.grid().at(0, 5, 6), Direction.WEST)).longer(20).show();

        scene.overlay().showOutline(PonderPalette.RED, "coolant", hotLeg.copy().add(coldLeg).add(tank), 160);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.BLUE, "feedwater", feed.copy().add(condenser).add(steamLine), 140);
        scene.idle(20);
        scene.overlay().showOutline(PonderPalette.GREEN, "cooling", cooling.copy().add(tower), 120);
        PonderFx.line(scene, "Three separate water circuits: reactor coolant, feedwater and cooling water. Keep their "
                        + "pipes apart, or they join and mix")
                .key().color(PonderPalette.RED).free().show();
        PonderFx.line(scene, "Every liquid only moves while a pump drives it. Steam is the one thing that moves on its "
                        + "own pressure")
                .free().show();
        scene.rotateCameraY(90);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(4, 8, 4)), Pointing.DOWN, 120)
                .withItem(new ItemStack(SplittheAtom.STEEL_VAT_ITEM.get()));
        PonderFx.line(scene, "Each part has its own scenes. Press Q, then click any block here to open them")
                .key().color(PonderPalette.GREEN).free().show();
        scene.markAsFinished();
    }

    static void steelCable(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("steel_cable", "Stringing Steel Cable");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos left = util.grid().at(1, 3, 2);
        BlockPos right = util.grid().at(7, 3, 2);
        Vec3 from = util.vector().centerOf(left).add(0, 0.2, 0);
        Vec3 to = util.vector().centerOf(right).add(0, 0.2, 0);

        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 3, 2), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(7, 1, 2, 7, 3, 2), Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "With the Simulated mod installed, Steel Cable carries FE through the air between two "
                        + "Cable Connectors")
                .key().at(util.vector().topOf(left)).show();

        scene.overlay().showControls(util.vector().topOf(left), Pointing.DOWN, 40)
                .withItem(new ItemStack(SplittheAtom.STEEL_CABLE.get()))
                .rightClick();
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(right), Pointing.DOWN, 40)
                .withItem(new ItemStack(SplittheAtom.STEEL_CABLE.get()))
                .rightClick();
        scene.idle(10);
        PonderFx.Line strung = PonderFx.line(scene, "Right-click one connector with it, then the other")
                .key().at(util.vector().of(4.5, 3.8, 2.5));
        PonderFx.Line takesOver = PonderFx.line(scene, "It takes over from any copper cable behind those connectors")
                .at(util.vector().topOf(right));
        PonderFx.Line shock = PonderFx.line(scene, "Bare steel cable shocks any creature touching it while either end "
                        + "is live")
                .key().color(PonderPalette.RED).at(util.vector().of(4.5, 3.5, 2.5));
        PonderFx.Line insulated = PonderFx.line(scene, "Insulated Steel Cable carries FE the same way but never shocks")
                .color(PonderPalette.GREEN).at(util.vector().of(4.5, 3.5, 2.5));
        int bare = strung.duration() + takesOver.duration() + shock.duration() + 30;
        scene.overlay().showBigLine(PonderPalette.BLACK, from, to, bare);
        strung.show();
        takesOver.show();
        for (int i = 0; i < 5; i++) {
            PonderFx.sparks(scene, from.add((to.x - from.x) * (i + 0.5) / 5, 0, 0), 1.0F, 120);
        }
        shock.show();
        scene.overlay().showControls(util.vector().of(4.5, 3.8, 2.5), Pointing.DOWN, 60)
                .withItem(new ItemStack(SplittheAtom.INSULATED_STEEL_CABLE.get()));
        scene.overlay().showBigLine(PonderPalette.GREEN, from, to, insulated.duration() + 20);
        insulated.show();

        scene.overlay().showControls(util.vector().topOf(left), Pointing.DOWN, 60)
                .withItem(new ItemStack(net.minecraft.world.item.Items.SHEARS)).rightClick();
        PonderFx.line(scene, "Cut it at a connector with Shears. Ordinary rope won't tie to a Cable Connector")
                .key().at(util.vector().topOf(left)).show();
        PonderFx.line(scene, "It can also hang from Simulated rope connectors and winches, and link a ship to the "
                        + "ground or to another ship")
                .at(util.vector().of(4.5, 3.5, 2.5)).show();
        scene.markAsFinished();
    }
}
