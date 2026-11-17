package net.multyfora.sta.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.RadiationRegistry;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class RadiationScenes {

    private RadiationScenes() {
    }

    static ElementLink<EntityElement> stand(CreateSceneBuilder scene, Vec3 at, float yaw) {
        return scene.world().createEntity(level -> {
            ArmorStand stand = EntityType.ARMOR_STAND.create(level);
            stand.setPos(at);
            stand.setYRot(yaw);
            stand.yRotO = yaw;
            stand.setYBodyRot(yaw);
            stand.setYHeadRot(yaw);
            return stand;
        });
    }

    static void reading(CreateSceneBuilder scene, Vec3 at, String text, PonderPalette color) {
        PonderFx.line(scene, text).color(color).at(at).show();
    }

    static void meters(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radiation_meters", "Measuring Radiation");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection drums = util.select().fromTo(1, 1, 1, 1, 2, 2);
        Vec3 drum = util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.NORTH);

        scene.idle(10);
        scene.world().showSection(drums, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "Uranium, and everything made from it, gives off radiation you can neither see nor feel. "
                        + "These filled Nuclear Waste Drums are strong sources")
                .key().at(drum).show();
        PonderFx.line(scene, "Radiation is measured in Gy (gray), the dose your body takes in. Gy/h is how fast it "
                        + "builds up")
                .at(drum).show();
        PonderFx.line(scene, "An hour here is a radiation hour: just 50 seconds of play. Every Gy/h in this mod builds "
                        + "up that fast")
                .key().color(PonderPalette.RED).at(drum).show();

        ElementLink<EntityElement> person = stand(scene, util.vector().of(3.5, 1, 2.5), 90);
        scene.idle(15);
        Vec3 head = util.vector().of(3.5, 2.6, 2.5);
        scene.overlay().showControls(head, Pointing.DOWN, 60)
                .withItem(new ItemStack(RadiationRegistry.GEIGER_COUNTER.get())).rightClick();
        scene.idle(10);
        PonderFx.line(scene, "Hold a Geiger Counter and right-click to switch it on. It clicks faster the stronger the "
                        + "radiation, and its needle shows the dose rate")
                .key().at(head).show();
        PonderFx.line(scene, "Its scale: Background, Low, Elevated, Hazardous and Lethal")
                .at(head).show();
        PonderFx.line(scene, "Uranium Ore gives a faint Low reading from close by: a Geiger Counter can help find a deposit")
                .at(head).show();
        PonderFx.line(scene, "Low starts at 1 µGy/h, Elevated at 20 µGy/h, Hazardous at 1 mGy/h, Lethal at 1 Gy/h. "
                        + "1 Gy is 1000 mGy, 1 mGy is 1000 µGy")
                .at(head).show();
        reading(scene, head, "Two blocks from these three drums: about 10 mGy/h, Hazardous", PonderPalette.RED);

        Vec3 far = util.vector().of(6.5, 1, 2.5);
        scene.world().modifyEntity(person, e -> e.setPos(far));
        scene.idle(10);
        PonderFx.line(scene, "The rate falls with the square of the distance: twice as far, a quarter as much")
                .key().at(util.vector().of(6.5, 2.6, 2.5)).show();
        reading(scene, util.vector().of(6.5, 2.6, 2.5), "Five blocks away: about 2 mGy/h, still Hazardous",
                PonderPalette.OUTPUT);

        scene.overlay().showControls(util.vector().of(6.5, 2.6, 2.5), Pointing.DOWN, 70)
                .withItem(new ItemStack(RadiationRegistry.DOSIMETER.get()));
        PonderFx.line(scene, "A Dosimeter adds up the total dose you have taken. Hold right-click to read it, "
                        + "and sneak while holding right-click to clear it")
                .key().at(util.vector().of(6.5, 2.6, 2.5)).show();
        PonderFx.line(scene, "It records from anywhere in your inventory. Players in Creative take no dose")
                .at(util.vector().of(6.5, 2.6, 2.5)).show();
        PonderFx.line(scene, "It alarms at 50 mGy, 500 mGy and 2 Gy. A few Gy taken quickly causes radiation sickness; "
                        + "over 5 Gy untreated is fatal")
                .color(PonderPalette.RED).at(util.vector().of(6.5, 2.6, 2.5)).show();
        scene.markAsFinished();
    }

    static void shielding(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radiation_shielding", "Shielding and Distance");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection drums = util.select().fromTo(1, 1, 1, 1, 1, 3);
        Selection wall = util.select().fromTo(4, 1, 1, 4, 2, 3);
        Selection wall2 = util.select().fromTo(5, 1, 1, 5, 2, 3);
        Vec3 person = util.vector().of(7.5, 2.6, 2.5);

        scene.idle(10);
        scene.world().showSection(drums, Direction.DOWN);
        stand(scene, util.vector().of(7.5, 1, 2.5), 90);
        scene.idle(20);
        reading(scene, person, "Three drums, six blocks away, nothing in between: about 1.4 mGy/h, Hazardous",
                PonderPalette.RED);

        PonderFx.line(scene, "Every block between you and a source soaks some of it up")
                .key().at(util.vector().topOf(util.grid().at(4, 2, 2))).show();

        scene.world().setBlocks(wall, Blocks.STONE.defaultBlockState(), false);
        scene.world().showSection(wall, Direction.DOWN);
        scene.idle(15);
        reading(scene, person, "One block of stone cuts it to a quarter: about 0.35 mGy/h, Elevated", PonderPalette.OUTPUT);

        scene.world().setBlocks(wall, Blocks.GRAY_CONCRETE.defaultBlockState(), true);
        scene.idle(15);
        reading(scene, person, "Concrete stops more: about 0.17 mGy/h", PonderPalette.OUTPUT);

        scene.world().setBlocks(wall, Blocks.IRON_BLOCK.defaultBlockState(), true);
        scene.idle(15);
        reading(scene, person, "Metal blocks stop the most: about 0.07 mGy/h", PonderPalette.GREEN);

        scene.world().setBlocks(wall2, Blocks.IRON_BLOCK.defaultBlockState(), false);
        scene.world().showSection(wall2, Direction.DOWN);
        scene.idle(15);
        reading(scene, person, "Each extra block cuts it again by the same share. Two blocks of iron: a few µGy/h, Low",
                PonderPalette.GREEN);

        PonderFx.line(scene, "Best to worst: iron, steel, copper and netherite; then concrete and obsidian; stone; "
                        + "earth; water; wood; glass")
                .key().at(util.vector().topOf(util.grid().at(4, 2, 2))).show();
        PonderFx.line(scene, "Neutrons, from a Neutron Initiator or an open running core, get through shielding more easily than "
                        + "other radiation").color(PonderPalette.RED)
                .at(util.vector().topOf(util.grid().at(4, 2, 2))).show();
        PonderFx.line(scene, "Slabs, stairs, walls, doors and bars only count for part of a block")
                .at(util.vector().topOf(util.grid().at(4, 2, 2))).show();
        PonderFx.line(scene, "Chests and machines don't shield what they hold: stored uranium radiates through them")
                .color(PonderPalette.RED).at(util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.NORTH))
                .show();
        PonderFx.line(scene, "What you carry doses you too. A Shulker Box in your inventory only blocks about half").color(PonderPalette.RED)
                .at(util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.NORTH)).show();
        PonderFx.line(scene, "A sealed reactor vessel holds its core's radiation in completely. Open or broken, "
                        + "its core reaches out 48 blocks")
                .key().color(PonderPalette.RED).at(util.vector().blockSurface(util.grid().at(1, 1, 2), Direction.NORTH))
                .show();
        scene.markAsFinished();
    }

    static void spentFuel(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("spent_fuel", "Handling Spent Fuel");
        PonderFx.plate(scene);
        scene.showBasePlate();

        BlockPos fresh = util.grid().at(1, 1, 3);
        BlockPos stored = util.grid().at(6, 1, 3);
        Selection pool = util.select().fromTo(4, 1, 1, 8, 2, 5).substract(util.select().position(stored));

        scene.idle(10);
        scene.world().showSection(util.select().position(fresh), Direction.DOWN);
        scene.idle(15);
        PonderFx.line(scene, "A fresh Fuel Rod is only mildly radioactive, safe enough to carry")
                .key().at(util.vector().blockSurface(fresh, Direction.WEST)).show();

        PonderFx.line(scene, "A rod burns up over about 30 days of running, darkening as it goes. Spent rods then "
                        + "have to come out of the core")
                .at(util.vector().blockSurface(fresh, Direction.WEST)).show();
        scene.effects().emitParticles(util.vector().centerOf(fresh), scene.effects()
                .particleEmitterWithinBlockSpace(PonderFx.CHERENKOV, new Vec3(0, 0.02, 0)), 1.5F, 320);
        scene.effects().emitParticles(util.vector().centerOf(fresh), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.END_ROD, new Vec3(0, 0.03, 0)), 0.4F, 320);
        PonderFx.line(scene, "Every moment in a running core makes a rod more radioactive. Its tooltip shows how "
                        + "strong it is at one block")
                .key().color(PonderPalette.RED).at(util.vector().blockSurface(fresh, Direction.WEST)).show();
        PonderFx.line(scene, "Out of a running core a lone rod gives about 2 Gy/h at one block, a packed one several "
                        + "times that. Minutes beside it can kill")
                .color(PonderPalette.RED).at(util.vector().topOf(fresh)).show();

        scene.world().showSection(util.select().position(stored), Direction.DOWN);
        scene.idle(20);
        scene.world().showSection(pool, Direction.DOWN);
        scene.idle(15);
        scene.effects().emitParticles(util.vector().of(6.5, 2.9, 3.5), scene.effects()
                .particleEmitterWithinBlockSpace(PonderFx.CHERENKOV, new Vec3(0, 0.02, 0)), 1.0F, 900);
        PonderFx.line(scene, "Store spent rods away from people, under water or behind thick stone, while they cool")
                .key().at(util.vector().topOf(util.grid().at(6, 2, 3))).show();
        PonderFx.line(scene, "Water shields a little over half as well as stone, block for block, so make the pool deep")
                .at(util.vector().topOf(util.grid().at(5, 2, 2))).show();
        PonderFx.line(scene, "The fiercest part fades over about half an hour of play. A weaker part lingers for a "
                        + "very long time")
                .color(PonderPalette.GREEN).at(util.vector().topOf(util.grid().at(6, 2, 3))).show();
        PonderFx.line(scene, "Move rods with Create contraptions, Mechanical Arms or Deployers rather than by hand")
                .at(util.vector().blockSurface(fresh, Direction.WEST)).show();
        scene.markAsFinished();
    }

    static void waste(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("nuclear_waste", "Storing Nuclear Waste");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Selection drums = util.select().fromTo(2, 1, 2, 3, 2, 3);
        Selection bunker = util.select().fromTo(1, 1, 1, 4, 4, 4).substract(drums);

        scene.idle(10);
        scene.world().showSection(drums, Direction.DOWN);
        scene.idle(15);
        Vec3 front = util.vector().blockSurface(util.grid().at(2, 2, 2), Direction.NORTH);
        PonderFx.line(scene, "Seal Nuclear Waste in Waste Drums. One drum holds 2,048, more than a chest, and nothing "
                        + "else goes in")
                .key().at(front).show();
        scene.overlay().showControls(front, Pointing.DOWN, 60).rightClick()
                .withItem(new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 64));
        PonderFx.line(scene, "Right-click with waste to fill a drum, sneak to pour in all you carry. An empty hand takes "
                        + "a stack back out. Hoppers and Funnels work too")
                .at(front).show();
        PonderFx.line(scene, "The steel wall holds back most of the radiation, but a full drum is still Hazardous to "
                        + "stand next to")
                .color(PonderPalette.RED).at(front).show();

        scene.world().showSection(bunker, Direction.DOWN);
        scene.idle(20);
        PonderFx.line(scene, "Keep them in a bunker of thick concrete or metal, away from where you work")
                .key().at(util.vector().topOf(util.grid().at(2, 4, 1))).show();
        Selection cut = util.select().fromTo(1, 1, 1, 1, 4, 4).add(util.select().fromTo(1, 1, 1, 4, 4, 1))
                .add(util.select().fromTo(1, 4, 1, 4, 4, 4)).substract(drums);
        scene.world().hideSection(cut, Direction.UP);
        scene.idle(25);

        Vec3 doorway = util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.NORTH);
        scene.overlay().showControls(doorway, Pointing.DOWN, 60).withItem(new ItemStack(Items.IRON_PICKAXE));
        PonderFx.line(scene, "Pick drums up with a stone pickaxe or better and they keep their waste. Broken any other way, "
                        + "a filled drum bursts")
                .key().at(doorway).show();
        scene.world().destroyBlock(util.grid().at(2, 2, 2));
        scene.effects().emitParticles(util.vector().centerOf(util.grid().at(2, 2, 2)), scene.effects()
                .particleEmitterWithinBlockSpace(new DustParticleOptions(new Vector3f(0.55F, 0.6F, 0.4F), 2.0F),
                        new Vec3(0, 0.06, -0.06)), 6, 60);
        scene.effects().emitParticles(util.vector().centerOf(util.grid().at(2, 2, 2)), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.ASH, new Vec3(0, 0.05, -0.05)), 8, 80);
        scene.overlay().showOutline(PonderPalette.RED, "fallout", util.select().fromTo(0, 0, 0, 5, 0, 5), 120);
        PonderFx.line(scene, "Explosions burst them too, and so do fire and lava on a dropped drum. A burst drum scatters "
                        + "its contents as fallout over the area")
                .color(PonderPalette.RED).at(doorway).show();
        scene.world().restoreBlocks(util.select().position(2, 2, 2));
        scene.world().showSection(util.select().position(2, 2, 2), Direction.DOWN);
        scene.world().showSection(cut, Direction.DOWN);
        scene.idle(20);
        scene.markAsFinished();
    }

    static void protection(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("radiation_protection", "Protection and Treatment");
        PonderFx.plate(scene);
        scene.showBasePlate();

        Vec3 head = util.vector().of(2.5, 2.7, 2.5);
        ElementLink<EntityElement> person = stand(scene, util.vector().of(2.5, 1, 2.5), 90);
        scene.idle(20);
        scene.effects().emitParticles(util.vector().of(2.5, 3.5, 2.5), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.ASH, new Vec3(0, -0.02, 0)), 6, 200);
        PonderFx.line(scene, "Outdoors after a bomb, or near a burst drum, fallout dust settles on whatever you wear "
                        + "and on your skin, and you breathe it in")
                .key().at(head).show();

        scene.world().modifyEntity(person, e -> {
            ArmorStand stand = (ArmorStand) e;
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RadiationRegistry.HAZMAT_HOOD.get()));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RadiationRegistry.HAZMAT_SUIT.get()));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RadiationRegistry.HAZMAT_TROUSERS.get()));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(RadiationRegistry.HAZMAT_BOOTS.get()));
        });
        scene.idle(15);
        PonderFx.line(scene, "A full set of Hazmat gear catches almost all of that dust, and the Hazmat Hood filters the "
                        + "air you breathe. Other armour catches about half")
                .key().color(PonderPalette.GREEN).at(head).show();
        PonderFx.line(scene, "Hazmat does nothing against radiation from sources like spent fuel or waste drums. "
                        + "Only distance and shielding help there")
                .color(PonderPalette.RED).at(head).show();
        PonderFx.line(scene, "Dust caught on the suit stays on it and keeps dosing you until it is washed off")
                .at(head).show();

        Vec3 shower = util.vector().of(4.5, 0.2, 1.5);
        scene.world().modifyEntity(person, e -> e.setPos(shower));
        scene.idle(15);
        Vec3 wet = util.vector().of(4.5, 1.9, 1.5);
        scene.overlay().showControls(wet, Pointing.DOWN, 60)
                .withItem(new ItemStack(RadiationRegistry.DECON_SOAP.get()));
        scene.effects().emitParticles(util.vector().of(4.5, 1.2, 1.5), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.BUBBLE_POP, new Vec3(0, 0.05, 0)), 4, 90);
        scene.effects().emitParticles(util.vector().of(4.5, 1.1, 1.5), scene.effects()
                .particleEmitterWithinBlockSpace(ParticleTypes.SPLASH, new Vec3(0, 0.1, 0)), 4, 90);
        PonderFx.line(scene, "Use Decontamination Soap standing in water or rain to wash dust off you and what you "
                        + "hold. Used dry, it only wipes some away")
                .key().at(wet).show();
        PonderFx.line(scene, "A water cauldron washes a contaminated item clean. Its tooltip shows how contaminated it is")
                .at(wet).show();
        PonderFx.line(scene, "Clean water and rain slowly rinse you anyway, but not while heavy fallout is still "
                        + "coming down")
                .at(wet).show();

        Vec3 kit = util.vector().of(2.5, 2.0, 3.5);
        scene.overlay().showControls(kit, Pointing.DOWN, 80)
                .withItem(new ItemStack(RadiationRegistry.DIAGNOSTIC_KIT.get()));
        PonderFx.line(scene, "Use a Blood Test Kit on yourself: it shows your blood counts and what to take")
                .key().at(kit).show();
        PonderFx.line(scene, "Radiation sickness makes every wound hurt more. With low platelets, stay out of fights").color(PonderPalette.RED)
                .at(kit).show();

        Object[][] drugs = {
                { RadiationRegistry.POTASSIUM_IODIDE.get(), "Potassium Iodide stops your body soaking up the radioactive "
                        + "iodine in fallout. Take it before or just after; it lasts a day" },
                { RadiationRegistry.PRUSSIAN_BLUE.get(), "Prussian Blue flushes swallowed caesium from fallout out of "
                        + "your body faster, for three days" },
                { RadiationRegistry.ANTIEMETIC.get(), "Antiemetic eases the nausea for half a day" },
                { RadiationRegistry.MARROW_STIMULANT.get(), "Marrow Stimulant helps blood counts recover. It takes most "
                        + "of a day to start and lasts five" },
                { RadiationRegistry.ANTIBIOTICS.get(), "Antibiotics hold off infection while your counts are low, "
                        + "for three days" } };
        for (Object[] drug : drugs) {
            String text = (String) drug[1];
            scene.overlay().showControls(kit, Pointing.DOWN, PonderFx.readTicks(text))
                    .withItem(new ItemStack((net.minecraft.world.level.ItemLike) drug[0]));
            PonderFx.line(scene, text).at(kit).show();
        }
        PonderFx.line(scene, "Days here are Minecraft days. Radiation sickness takes days to show, so test early")
                .color(PonderPalette.RED).at(kit).show();
        scene.markAsFinished();
    }
}
