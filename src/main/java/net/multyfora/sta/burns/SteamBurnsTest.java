package net.multyfora.sta.burns;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class SteamBurnsTest {

    private static final String PLOT = "empty16x32x16";

    private static IronGolem golem(GameTestHelper helper, int x, int z) {
        helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
        return helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(x, 2, z));
    }

    private static void jetEastFrom(GameTestHelper helper, int x, int z) {
        Vec3 nozzle = helper.absoluteVec(new Vec3(x + 0.5D, 2.5D, z + 0.5D));
        helper.onEachTick(() -> {
            if (helper.getTick() % 5 == 0) {
                SteamBurns.jet(helper.getLevel(), nozzle.x, nozzle.y, nozzle.z, Direction.EAST, 6.0D, 1.0D, 0.0D);
            }
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 400)
    public static void standingInAJetBurnsHarderTheLongerItLasts(GameTestHelper helper) {
        IronGolem golem = golem(helper, 8, 8);
        float full = golem.getHealth();
        jetEastFrom(helper, 4, 8);

        helper.runAfterDelay(12L, () -> helper.assertTrue(golem.getHealth() <= full - BurnTuning.JET_DAMAGE_MIN,
                "the steam itself should scald it straight away, lost " + (full - golem.getHealth())));
        helper.runAfterDelay(30L, () -> {
            MobEffectInstance burns = golem.getEffect(SteamBurns.SKIN_BURNS);
            helper.assertTrue(burns != null, "a golem stood in the jet should have skin burns by now");
            helper.assertTrue(burns.getAmplifier() == 0,
                    "a short dose should be the first level, reading " + burns.getAmplifier());
        });
        helper.succeedWhen(() -> {
            MobEffectInstance burns = golem.getEffect(SteamBurns.SKIN_BURNS);
            helper.assertTrue(burns != null && burns.getAmplifier() >= 1,
                    "ten seconds in the steam should raise the burns a level, reading "
                            + (burns == null ? "none" : burns.getAmplifier()));
            helper.assertTrue(burns.getDuration() > BurnTuning.duration(BurnTuning.TICKS_PER_LEVEL) / 2,
                    "and stretch how long they last, reading " + burns.getDuration() + " ticks");
            helper.assertTrue(golem.getHealth() <= full - 25.0F,
                    "ten seconds in a jet plus the burns should have cost it at least 25 health, lost "
                            + (full - golem.getHealth()));
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aWallKeepsTheJetOff(GameTestHelper helper) {
        IronGolem golem = golem(helper, 8, 8);
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(new BlockPos(6, y, 8), Blocks.STONE.defaultBlockState());
        }
        jetEastFrom(helper, 4, 8);

        helper.runAfterDelay(60L, () -> {
            helper.assertTrue(!golem.hasEffect(SteamBurns.SKIN_BURNS),
                    "the jet should stop at the wall and leave the golem behind it alone");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aBurstCloudScaldsWhatIsAroundIt(GameTestHelper helper) {
        IronGolem near = golem(helper, 8, 8);
        IronGolem far = golem(helper, 14, 14);
        float full = near.getHealth();
        SteamBurns.cloud(helper.getLevel(), helper.absoluteVec(new Vec3(8.5D, 3.0D, 8.5D)), 2.0D);
        helper.assertTrue(near.getHealth() <= full - 15.0F,
                "the blast should take a big bite out of whatever is at its heart, lost " + (full - near.getHealth()));
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "and leave the one out of reach whole");

        helper.runAfterDelay(30L, () -> {
            helper.assertTrue(near.hasEffect(SteamBurns.SKIN_BURNS), "the golem in the cloud should be burnt");
            helper.assertTrue(!far.hasEffect(SteamBurns.SKIN_BURNS), "the one well outside it should not");
            helper.succeed();
        });
    }
}
