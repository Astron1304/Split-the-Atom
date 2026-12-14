package net.multyfora.sta.radiation;

import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class MobRadiationTest {

    private static final String TEMPLATE = "empty16x32x16";

    private static <T extends Mob> T subject(GameTestHelper helper, EntityType<T> type, int x, int z) {
        T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, z));
        if (!MobRadiationProcessor.exempt(mob)) {
            RadiationRegistry.mobData(mob).reset();
        }
        return mob;
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation1")
    public static void species_undeadAndGolemsAreImmuneAndSpidersAreTough(GameTestHelper helper) {
        Mob zombie = subject(helper, EntityType.ZOMBIE, 3, 3);
        Mob golem = subject(helper, EntityType.IRON_GOLEM, 6, 3);
        Mob cow = subject(helper, EntityType.COW, 9, 3);
        Mob spider = subject(helper, EntityType.SPIDER, 12, 3);
        helper.assertTrue(MobRadiationProcessor.exempt(zombie), "a zombie should be immune");
        helper.assertTrue(MobRadiationProcessor.exempt(golem), "an iron golem should be immune");
        helper.assertFalse(MobRadiationProcessor.exempt(cow), "a cow should not be immune");
        helper.assertTrue(MobRadiationProcessor.speciesFactor(spider) < 0.1D, "a spider should be far tougher");
        MobRadiationProcessor.dose(zombie, 50.0D);
        helper.assertFalse(MobRadiationProcessor.tracked(zombie), "dosing a zombie should do nothing");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation2")
    public static void illness_aLethalDoseKillsACowButNotASpider(GameTestHelper helper) {
        Mob cow = subject(helper, EntityType.COW, 4, 4);
        Mob spider = subject(helper, EntityType.SPIDER, 11, 11);
        MobRadiationProcessor.dose(cow, 10.0D);
        MobRadiationProcessor.dose(spider, 10.0D);
        MobRadiationProcessor.advance(cow, 30.0D, false);
        MobRadiationProcessor.advance(spider, 30.0D, false);
        helper.assertFalse(cow.isAlive(), "a cow given 10 Gy should die");
        helper.assertTrue(spider.isAlive(), "a spider should shrug off 10 Gy");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation3")
    public static void illness_aSevereDoseSickensThenHeals(GameTestHelper helper) {
        Mob sheep = subject(helper, EntityType.SHEEP, 8, 8);
        double health = sheep.getAttributeValue(Attributes.MAX_HEALTH);
        double speed = sheep.getAttributeValue(Attributes.MOVEMENT_SPEED);
        MobRadiationProcessor.dose(sheep, 6.0D);
        MobRadiationProcessor.advance(sheep, 0.05D, false);
        helper.assertTrue(sheep.isAlive(), "6 Gy should not kill a sheep outright");
        helper.assertTrue(sheep.getAttributeValue(Attributes.MAX_HEALTH) < health,
                "a badly sick sheep should lose max health");
        helper.assertTrue(sheep.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed, "a sick sheep should slow down");
        MobRadiationProcessor.advance(sheep, 30.0D, false);
        helper.assertTrue(sheep.isAlive(), "the sheep should recover");
        helper.assertTrue(Math.abs(sheep.getAttributeValue(Attributes.MAX_HEALTH) - health) < 1.0E-6D,
                "max health should come back after recovery");
        helper.assertTrue(Math.abs(sheep.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1.0E-6D,
                "speed should come back after recovery");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation4")
    public static void breeding_heavilyDosedAnimalsAreSterile(GameTestHelper helper) {
        Mob healthy = subject(helper, EntityType.PIG, 4, 4);
        Mob dosed = subject(helper, EntityType.PIG, 11, 11);
        MobRadiationProcessor.dose(dosed, 4.0D);
        MobRadiationProcessor.advance(dosed, 0.5D, false);
        helper.assertFalse(MobRadiationProcessor.sterile(healthy), "an unexposed pig should be fertile");
        helper.assertTrue(MobRadiationProcessor.sterile(dosed), "a pig given 4 Gy should be sterile");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation5")
    public static void exposure_wasteNearAMobDosesIt(GameTestHelper helper) {
        Mob pig = subject(helper, EntityType.PIG, 8, 8);
        Vec3 at = helper.absoluteVec(new Vec3(9.5D, 2.0D, 8.5D));
        ItemEntity waste = new ItemEntity(helper.getLevel(), at.x, at.y, at.z,
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 16));
        waste.setNoGravity(true);
        waste.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(waste);
        double rate = RadiationExposure.measure(pig).body();
        helper.assertTrue(rate > 0.0D, "waste beside a pig should reach it");
        MobRadiationProcessor.tick(pig);
        MobRadiationProcessor.tick(pig);
        helper.assertTrue(MobRadiationProcessor.tracked(pig), "an exposed pig should be tracked");
        helper.assertTrue(RadiationRegistry.mobData(pig).dose > 0.0D, "an exposed pig should build up dose");
        waste.discard();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "mobradiation6")
    public static void food_meatFromAGrazedAnimalIsContaminated(GameTestHelper helper) {
        Mob cow = subject(helper, EntityType.COW, 8, 8);
        RadiationRegistry.mobData(cow).internal = 0.6D;
        Vec3 at = helper.absoluteVec(new Vec3(8.5D, 2.0D, 8.5D));
        ItemEntity beef = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.BEEF, 2));
        ItemEntity leather = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(Items.LEATHER));
        MobRadiationProcessor.contaminateDrops(cow, List.of(beef, leather));
        helper.assertTrue(Contamination.has(beef.getItem()), "beef from a contaminated cow should be contaminated");
        helper.assertFalse(Contamination.has(leather.getItem()), "only food should carry the contamination");
        helper.succeed();
    }
}
