package net.multyfora.sta.ponder;

import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.bomb.NuclearBombBlock;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class WeaponScenes {

    private WeaponScenes() {
    }

    static void bomb(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("nuclear_bomb", "Arming a Nuclear Bomb");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos stand = util.grid().at(3, 1, 3);
        BlockPos bomb = util.grid().at(3, 2, 3);
        BlockPos lever = util.grid().at(4, 3, 3);
        Selection trigger = util.select().fromTo(4, 1, 3, 4, 3, 3);
        Vec3 side = util.vector().blockSurface(bomb, Direction.NORTH);
        Vec3 lamp = util.vector().topOf(bomb);

        scene.idle(10);
        scene.world().showSection(util.select().position(stand), Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "Each bomb has a matching Bomb Stand. The stand is only for show: a bomb works just as "
                        + "well on the ground")
                .key().at(util.vector().blockSurface(stand, Direction.NORTH)).show();

        scene.world().showSection(util.select().position(bomb), Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "There are three: the Tactical bomb (20 kt), the Strategic bomb (200 kt) and the "
                        + "Thermonuclear bomb (2000 kt), built from 90%% pellets. Lower-grade pellets cut the "
                        + "yield in proportion")
                .key().at(side).show();
        PonderFx.line(scene, "The bigger bombs fill several blocks and need that space clear")
                .at(lamp).show();

        scene.world().showSection(trigger, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(lever), Pointing.DOWN, 30).rightClick();
        scene.idle(7);
        scene.world().modifyBlock(lever, s -> s.setValue(LeverBlock.POWERED, true), false);
        scene.effects().indicateRedstone(lever);
        scene.world().modifyBlock(bomb, s -> s.setValue(NuclearBombBlock.ARMED, true), false);
        DustParticleOptions red = new DustParticleOptions(new Vector3f(1.0F, 0.1F, 0.1F), 1.2F);
        int[] gaps = { 20, 20, 20, 20, 16, 14, 12, 10, 10, 8, 8, 6, 6, 5, 5, 4, 4, 4, 4, 4 };
        int fuse = PonderFx.line(scene, "A bomb has no fuse of its own. Fit a Timed Fuse and a redstone signal lights "
                        + "it; hold right-click on its gauge to set 1 to 60 seconds")
                .key().color(PonderPalette.RED).at(side).showNoWait();
        int spent = 0;
        for (int i = 0; i < 10; i++) {
            scene.effects().emitParticles(lamp, scene.effects().simpleParticleEmitter(red, Vec3.ZERO), 3, 1);
            scene.idle(gaps[i]);
            spent += gaps[i];
        }
        scene.world().modifyBlock(lever, s -> s.setValue(LeverBlock.POWERED, false), false);
        int stop = PonderFx.line(scene, "It beeps faster and faster as the fuse burns down. Turning the signal off "
                        + "does not stop it")
                .color(PonderPalette.RED).at(lamp).showNoWait();
        for (int i = 10; i < gaps.length; i++) {
            scene.effects().emitParticles(lamp, scene.effects().simpleParticleEmitter(red, Vec3.ZERO), 3, 1);
            scene.idle(gaps[i]);
            spent += gaps[i];
        }
        scene.idle(Math.max(10, Math.max(fuse, stop + 140) - spent));

        scene.overlay().showControls(lamp, Pointing.DOWN, 40)
                .withItem(AllItems.WRENCH.asStack())
                .rightClick();
        scene.idle(7);
        scene.world().modifyBlock(bomb, s -> s.setValue(NuclearBombBlock.ARMED, false), false);
        scene.effects().indicateSuccess(bomb);
        scene.idle(10);
        PonderFx.line(scene, "Right-click the armed bomb with a Wrench to pull the fuse and make it safe")
                .key().color(PonderPalette.GREEN).at(lamp).show();
        PonderFx.line(scene, "Breaking an armed bomb also makes it safe: it drops as an item with its fuse pulled")
                .at(lamp).show();

        scene.effects().emitParticles(util.vector().centerOf(bomb), scene.effects()
                .simpleParticleEmitter(ParticleTypes.FLASH, Vec3.ZERO), 1, 3);
        scene.world().hideSection(util.select().position(bomb), Direction.UP);
        for (int i = 0; i < 4; i++) {
            scene.effects().emitParticles(util.vector().centerOf(bomb).add((i % 2 - 0.5) * 1.2, 0.3 * i,
                    (i / 2 - 0.5) * 1.2), scene.effects().simpleParticleEmitter(ParticleTypes.EXPLOSION_EMITTER,
                    Vec3.ZERO), 1, 1);
            scene.idle(3);
        }
        for (int i = 0; i < 3; i++) {
            scene.effects().emitParticles(util.vector().centerOf(bomb).add(i - 1, 1, 0), scene.effects()
                    .simpleParticleEmitter(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, new Vec3((i - 1) * 0.02, 0.14, 0)),
                    3, 80);
        }
        PonderFx.line(scene, "If it goes off, the blast flattens everything for a long way around and leaves "
                        + "radioactive fallout. Surviving a Detonation shows how far")
                .key().color(PonderPalette.RED).at(side).show();
        scene.world().showSection(util.select().position(bomb), Direction.DOWN);
        scene.idle(10);
        PonderFx.line(scene, "Keep redstone, and any block it powers, away from every block of the bomb, "
                        + "unless you mean it")
                .at(util.vector().blockSurface(util.grid().at(4, 2, 3), Direction.NORTH)).show();
        scene.markAsFinished();
    }

    static void effects(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("nuclear_bomb_effects", "Surviving a Detonation");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos bomb = util.grid().at(5, 1, 5);
        Vec3 centre = util.vector().centerOf(bomb);
        Selection hut = util.select().fromTo(7, 1, 2, 8, 2, 2);
        Selection glass = util.select().fromTo(7, 2, 2, 8, 2, 2);
        Selection field = util.select().fromTo(1, 1, 8, 3, 1, 9);
        BlockPos cauldron = util.grid().at(9, 1, 9);

        scene.idle(10);
        scene.world().showSection(util.select().position(bomb), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(hut, Direction.DOWN);
        scene.world().showSection(field, Direction.DOWN);
        scene.world().showSection(util.select().position(cauldron), Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "A detonation does its damage in rings. These are for the 20 kt Tactical bomb; the others "
                        + "reach about two and five times as far")
                .key().at(util.vector().topOf(bomb)).show();

        scene.world().hideSection(util.select().position(bomb), Direction.UP);
        scene.effects().emitParticles(centre, scene.effects().simpleParticleEmitter(ParticleTypes.FLASH, Vec3.ZERO),
                1, 3);
        for (int i = 0; i < 4; i++) {
            scene.effects().emitParticles(centre.add((i % 2 - 0.5) * 1.5, 0.3 * i, (i / 2 - 0.5) * 1.5),
                    scene.effects().simpleParticleEmitter(ParticleTypes.EXPLOSION_EMITTER, Vec3.ZERO), 1, 1);
            scene.idle(3);
        }
        for (int i = 0; i < 3; i++) {
            scene.effects().emitParticles(centre.add(i - 1, 0.5, 0), scene.effects().simpleParticleEmitter(
                    ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, new Vec3(0, 0.15, 0)), 3, 80);
        }
        scene.idle(20);

        scene.overlay().showOutline(PonderPalette.RED, "fireball", util.select().fromTo(4, 0, 4, 6, 0, 6), 110);
        PonderFx.line(scene, "Inside about 19 blocks the fireball wipes everything out and leaves a crater")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(4, 0, 5))).show();

        scene.overlay().showOutline(PonderPalette.OUTPUT, "thermal", util.select().fromTo(3, 0, 3, 7, 0, 7), 110);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            scene.effects().emitParticles(centre.add(Math.cos(a) * 2, -0.4, Math.sin(a) * 2), scene.effects()
                    .particleEmitterWithinBlockSpace(ParticleTypes.FLAME, new Vec3(0, 0.03, 0)), 1, 80);
        }
        PonderFx.line(scene, "Out to about 76 blocks the flash sets creatures alight and scorches the ground")
                .color(PonderPalette.OUTPUT).at(util.vector().topOf(util.grid().at(3, 0, 5))).show();

        scene.overlay().showOutline(PonderPalette.WHITE, "glass", util.select().fromTo(2, 0, 2, 8, 0, 8), 110);
        for (BlockPos pos : new BlockPos[] { util.grid().at(7, 2, 2), util.grid().at(8, 2, 2) }) {
            scene.world().destroyBlock(pos);
        }
        PonderFx.line(scene, "Glass shatters out to about 160 blocks")
                .at(util.vector().blockSurface(util.grid().at(7, 1, 2), Direction.NORTH)).show();

        PonderFx.line(scene, "The flash also carries a burst of radiation about 100 blocks out. Anything solid between "
                        + "you and the bomb blocks it, like any other source")
                .key().color(PonderPalette.RED).at(util.vector().blockSurface(util.grid().at(7, 1, 2), Direction.NORTH))
                .show();

        scene.overlay().showOutline(PonderPalette.GREEN, "fallout", util.select().fromTo(0, 0, 0, 10, 0, 10), 360);
        for (int i = 0; i < 9; i++) {
            scene.effects().emitParticles(util.vector().of(1 + i, 3.5, 1 + (i * 4) % 9), scene.effects()
                    .particleEmitterWithinBlockSpace(ParticleTypes.ASH, new Vec3(0.02, -0.03, 0)), 3, 360);
        }
        PonderFx.line(scene, "Then fallout comes down over about 330 blocks, stretched further downwind")
                .key().color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(5, 0, 1))).show();
        PonderFx.line(scene, "It spreads out at about 5 blocks a second, so ground further away stays clean for a "
                        + "while. Use that time to get under cover")
                .at(util.vector().topOf(util.grid().at(5, 0, 1))).show();
        PonderFx.line(scene, "Fallout fades fast at first: seven times as much time later, it is about a tenth as strong")
                .color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(5, 0, 1))).show();

        scene.overlay().showOutline(PonderPalette.RED, "field", field, 100);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(2, 1, 8)), Pointing.DOWN, 80)
                .withItem(new ItemStack(Items.WHEAT));
        PonderFx.line(scene, "Crops harvested in fallout come out contaminated. Eating them takes the dust inside you")
                .key().color(PonderPalette.RED).at(util.vector().topOf(util.grid().at(2, 1, 8))).show();

        scene.overlay().showControls(util.vector().topOf(cauldron), Pointing.DOWN, 60)
                .withItem(new ItemStack(Items.WHEAT)).rightClick();
        scene.effects().emitParticles(util.vector().topOf(cauldron), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.SPLASH, new Vec3(0, 0.1, 0)), 4, 30);
        PonderFx.line(scene, "Right-click a water cauldron with a contaminated item to wash it clean")
                .at(util.vector().topOf(cauldron)).show();

        scene.world().showSection(util.select().position(bomb), Direction.DOWN);
        scene.world().restoreBlocks(glass);
        scene.world().showSection(glass, Direction.DOWN);
        scene.idle(10);
        PonderFx.line(scene, "Shelter behind thick walls, wear Hazmat gear outside, and carry a Geiger Counter until "
                        + "the fallout has faded")
                .key().color(PonderPalette.GREEN).at(util.vector().topOf(bomb)).show();
        scene.markAsFinished();
    }
}
