package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.nuke.NukeEffects;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllEntityTypes;
import com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType;
import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;
import java.util.UUID;

import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

@GameTestHolder(SplittheAtom.MODID)
public class RadiationTest {

    private static final String TEMPLATE = "empty16x32x16";
    private static final long RAD_HOUR = 1000L;

    private static final class Patient extends FakePlayer {

        private boolean killed;

        Patient(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "patient"));
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (amount >= 1.0E6F) {
                killed = true;
                return true;
            }
            return super.hurt(source, amount);
        }

        @Override
        public boolean isAlive() {
            return !killed && super.isAlive();
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }
    }

    private static ServerPlayer survivor(GameTestHelper helper, Vec3 relative) {
        ServerPlayer player = new Patient(helper.getLevel());
        Vec3 at = helper.absoluteVec(relative);
        player.moveTo(at.x, at.y, at.z);
        PlayerRadiation data = RadiationRegistry.data(player);
        data.reset();
        data.rolled = true;
        data.body.sensitivity = 1.0D;
        return player;
    }

    private static void quietAdvance(ServerPlayer player, double days) {
        RadiationProcessor.advance(player, days, false);
    }

    private static void tidy(GameTestHelper helper) {
        FalloutSavedData.get(helper.getLevel()).clear();
    }

    private static double days(double count) {
        return count * RadiationConfig.bioDayTicks();
    }

    private static PlayerRadiation dosed(ServerPlayer player, double gray) {
        PlayerRadiation data = RadiationRegistry.data(player);
        data.addAcuteDose(gray);
        RadiationProcessor.process(player, data, 20L, new ExposureReading());
        return data;
    }

    private static void treatedAdvance(ServerPlayer player, double total) {
        PlayerRadiation data = RadiationRegistry.data(player);
        for (int day = 0; day < total && player.isAlive(); day++) {
            if (day >= 1) {
                if (data.support < days(1.0D)) {
                    TreatmentItem.apply(data, TreatmentItem.Kind.STIMULANT);
                }
                if (data.antibiotic < days(1.0D)) {
                    TreatmentItem.apply(data, TreatmentItem.Kind.ANTIBIOTIC);
                }
            }
            quietAdvance(player, 1.0D);
        }
    }

    private static FalloutPlume burst(double power) {
        return FalloutPlume.burst(0.0D, 0.0D, 0L, power, 0.0D, RandomSource.create(7L));
    }

    private static void box(GameTestHelper helper, net.minecraft.world.level.block.Block block, int min, int max,
            int floor, int top, int thickness) {
        for (int x = min; x <= max; x++) {
            for (int y = floor; y <= top; y++) {
                for (int z = min; z <= max; z++) {
                    boolean shell = x < min + thickness || x > max - thickness || z < min + thickness
                            || z > max - thickness || y < floor + thickness || y > top - thickness;
                    if (shell) {
                        helper.setBlock(new BlockPos(x, y, z), block);
                    }
                }
            }
        }
    }

    @GameTest(template = TEMPLATE, batch = "radiation1")
    public static void fallout_spreadsInEveryDirectionAndWeakensWithDistance(GameTestHelper helper) {
        FalloutPlume plume = burst(20.0D);
        long now = 48L * RAD_HOUR;
        double reach = plume.reach();
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2.0D / 24.0D;
            double previous = Double.MAX_VALUE;
            for (int step = 1; step <= 40; step++) {
                double r = reach * step / 41.0D;
                double rate = plume.rateAt(Math.cos(angle) * r, Math.sin(angle) * r, now);
                helper.assertTrue(rate >= 0.0D && rate <= previous + 1.0E-9D,
                        "rate rose with distance at angle " + i + " step " + step);
                previous = rate;
            }
            double near = plume.rateAt(Math.cos(angle) * plume.coreRadius() * 2.0D,
                    Math.sin(angle) * plume.coreRadius() * 2.0D, now);
            double middle = plume.rateAt(Math.cos(angle) * reach * 0.3D, Math.sin(angle) * reach * 0.3D, now);
            helper.assertTrue(near > 0.0D && middle > 0.0D, "no contamination at angle " + i);
            helper.assertTrue(near > middle * 5.0D, "the epicentre should be far hotter than the outskirts");
            helper.assertTrue(plume.rateAt(Math.cos(angle) * reach * 1.6D, Math.sin(angle) * reach * 1.6D, now)
                    == 0.0D, "contamination should end somewhere");
        }
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation2")
    public static void fallout_decaysOverTime(GameTestHelper helper) {
        FalloutPlume plume = burst(20.0D);
        double r = plume.reach() * 0.1D;
        double first = plume.rateAt(r, 0.0D, RAD_HOUR);
        double seven = plume.rateAt(r, 0.0D, 7 * RAD_HOUR);
        double fortyNine = plume.rateAt(r, 0.0D, 49 * RAD_HOUR);
        double month = plume.rateAt(r, 0.0D, 24 * 30 * RAD_HOUR);
        double year = plume.rateAt(r, 0.0D, 24 * 365 * RAD_HOUR);
        helper.assertTrue(seven / first > 0.07D && seven / first < 0.16D, "seven hours left " + seven / first);
        helper.assertTrue(fortyNine / first < 0.02D, "two days left " + fortyNine / first);
        helper.assertTrue(month > 0.0D && month < fortyNine * 0.3D, "a month on it should still be there but weaker");
        helper.assertTrue(year < month * 0.05D, "a year on it should be close to gone: " + year / first);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation30")
    public static void fallout_arrivesOutwardsOverTime(GameTestHelper helper) {
        FalloutPlume plume = burst(200.0D);
        double far = plume.reach() * 0.6D;
        helper.assertTrue(plume.rateAt(20.0D, 0.0D, 2L * RAD_HOUR) > 0.0D, "ground zero should be dirty at once");
        helper.assertTrue(plume.rateAt(far, 0.0D, 50L) == 0.0D, "the far ground should still be clean");
        helper.assertTrue(plume.settling(far, 0.0D, 50L, RAD_HOUR) == 0.0D, "nothing should be falling there yet");
        long arrival = Math.round(plume.arrivalHours(far) * RAD_HOUR);
        helper.assertTrue(plume.settling(far, 0.0D, arrival, RAD_HOUR) > 0.5D, "the fallout should be landing there");
        helper.assertTrue(plume.rateAt(far, 0.0D, arrival * 3L) > 0.0D, "it should have landed in the end");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation3")
    public static void fallout_survivesSavingAndReloading(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = new FalloutSavedData();
        data.add(burst(20.0D), 0L);
        data.add(FalloutPlume.spill(400.0D, -300.0D, 50L, 3.0D, 20.0D, 100.0D, RandomSource.create(3L)), 50L);
        CompoundTag saved = data.save(new CompoundTag(), level.registryAccess());
        FalloutSavedData loaded = FalloutSavedData.load(saved, level.registryAccess());
        helper.assertTrue(loaded.plumes().size() == 2, "lost a plume");
        for (double[] p : new double[][] {{30, 10}, {120, -40}, {400, -290}, {-60, 5}, {0, 0}}) {
            double a = data.groundRate(p[0], p[1], 5000L);
            double b = loaded.groundRate(p[0], p[1], 5000L);
            helper.assertTrue(Math.abs(a - b) <= 1.0E-12D * Math.max(1.0D, a), "reload changed " + a + " to " + b);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation31")
    public static void fallout_clientCopyReadsTheSameField(GameTestHelper helper) {
        FalloutSavedData data = new FalloutSavedData();
        data.add(burst(200.0D), 0L);
        FalloutSyncPayload payload = FalloutSyncPayload.of(data);
        FalloutPlume copy = FalloutPlume.load(payload.plumes().get(0));
        long now = 30L * RAD_HOUR;
        for (double[] p : new double[][] {{40, 10}, {200, -150}, {-90, 300}}) {
            double server = data.groundRate(p[0], p[1], now);
            double client = copy.rateAt(p[0], p[1], now, payload.intensity(), payload.hourTicks());
            helper.assertTrue(Math.abs(server - client) <= 1.0E-12D * Math.max(1.0D, server),
                    "the client would see " + client + " where the server has " + server);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation4")
    public static void fallout_isNotTiedToLoadedChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = new FalloutSavedData();
        data.add(burst(2000.0D), 0L);
        helper.assertTrue(!level.hasChunk(20000 >> 4, 0), "the far chunk should not be loaded");
        helper.assertTrue(data.groundRate(300.0D, 0.0D, 24L * RAD_HOUR) > 0.0D, "far contamination should be known");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation5")
    public static void bomb_detonationLaysFalloutAndPromptDose(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        int before = data.plumes().size();
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        Vec3 burst = helper.absoluteVec(new Vec3(8, 2, 8)).add(20.0D, 0.0D, 0.0D);
        level.addNewPlayer(player);
        NukeEffects.Detonation detonation;
        try {
            detonation = NukeEffects.detonate(level, burst, 20.0F, false);
            NukeEffects.clearAll(level.getServer());
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        helper.assertTrue(detonation != null, "the detonation was refused");
        helper.assertTrue(data.plumes().size() == before + 1, "the burst left no fallout");
        double rate = data.groundRate(burst.x + 40.0D, burst.z, level.getGameTime() + 2L * RAD_HOUR);
        helper.assertTrue(rate > 0.0D, "no contamination around ground zero");
        helper.assertTrue(RadiationRegistry.data(player).lifetime > 1.0D, "the prompt flash gave no dose");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation6")
    public static void shielding_shelterBeatsOpenGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos open = helper.absolutePos(new BlockPos(8, 2, 8));
        double outdoors = Shielding.groundShine(level, open);
        box(helper, Blocks.WHITE_CONCRETE, 4, 12, 1, 9, 2);
        BlockPos bunker = helper.absolutePos(new BlockPos(8, 4, 8));
        double concrete = Shielding.groundShine(level, bunker);
        helper.assertTrue(outdoors > 0.8D, "open ground should not be shielded: " + outdoors);
        helper.assertTrue(concrete < 0.02D, "a concrete bunker should shield, got " + concrete);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation7")
    public static void shielding_materialsDifferInStrength(GameTestHelper helper) {
        double wood = shineInside(helper, Blocks.OAK_PLANKS, 1);
        double stone = shineInside(helper, Blocks.STONE, 1);
        double concrete = shineInside(helper, Blocks.GRAY_CONCRETE, 2);
        helper.assertTrue(wood > stone && stone > concrete,
                "wood " + wood + ", stone " + stone + ", concrete " + concrete);
        helper.assertTrue(wood > 0.2D, "thin wood should leave most of the dose: " + wood);
        helper.succeed();
    }

    private static double shineInside(GameTestHelper helper, net.minecraft.world.level.block.Block block, int thickness) {
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 14; y++) {
                for (int z = 0; z < 16; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        box(helper, block, 4, 12, 1, 9, thickness);
        return Shielding.groundShine(helper.getLevel(), helper.absolutePos(new BlockPos(8, 4, 8)));
    }

    @GameTest(template = TEMPLATE, batch = "radiation8")
    public static void items_carryingRadioactiveMaterialExposesThePlayer(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        double bare = RadiationExposure.measure(player).carried;
        player.getInventory().setItem(5, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        double one = RadiationExposure.measure(player).carried;
        player.getInventory().setItem(6, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        double two = RadiationExposure.measure(player).carried;
        helper.assertTrue(bare == 0.0D, "a clean player read " + bare);
        helper.assertTrue(one > 0.02D, "waste in a hotbar slot read only " + one);
        helper.assertTrue(Math.abs(two / one - 2.0D) < 0.01D, "two wastes should about double it: " + one + " then " + two);
        player.getInventory().setItem(5, ItemStack.EMPTY);
        player.getInventory().setItem(6, ItemStack.EMPTY);
        helper.assertTrue(RadiationExposure.measure(player).carried == 0.0D, "removing the waste should end it");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation32")
    public static void items_aStackOfOreIsAChronicNotAnAcuteHazard(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        player.getInventory().setItem(9, new ItemStack(SplittheAtom.RAW_URANIUM_ITEM.get(), 64));
        double rate = RadiationExposure.measure(player).carried;
        helper.assertTrue(rate > 1.0E-5D, "a stack of raw uranium should be measurable: " + rate);
        helper.assertTrue(rate * 24.0D < 0.05D, "a day of carrying ore should stay far below sickness: " + rate);
        PlayerRadiation data = RadiationRegistry.data(player);
        RadiationProcessor.advance(player, 10.0D, true);
        helper.assertTrue(data.phase != Physiology.Phase.MANIFEST && data.phase != Physiology.Phase.CRITICAL
                && data.nauseaFelt() < 0.05D, "ten days with ore made the miner ill: " + data.phase);
        helper.assertTrue(data.lifetime > 0.0D, "the dose should still add up");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation9")
    public static void items_heldCloserThanPocketed(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, new ItemStack(SplittheAtom.URANIUM_PIT.get()));
        double held = RadiationExposure.measure(player).carried;
        player.getInventory().setItem(0, ItemStack.EMPTY);
        player.getInventory().setItem(5, new ItemStack(SplittheAtom.URANIUM_PIT.get()));
        double pocket = RadiationExposure.measure(player).carried;
        helper.assertTrue(held > pocket && pocket > 0.0D, "held " + held + ", pocketed " + pocket);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation10")
    public static void items_aShulkerBoxShieldsWhatItHolds(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        player.getInventory().setItem(3, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        double loose = RadiationExposure.measure(player).carried;
        player.getInventory().setItem(3, ItemStack.EMPTY);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()))));
        player.getInventory().setItem(3, box);
        double boxed = RadiationExposure.measure(player).carried;
        helper.assertTrue(boxed > 0.0D && boxed < loose * 0.6D, "loose " + loose + ", boxed " + boxed);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation11")
    public static void sources_blocksShieldAndSourcesCombine(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        helper.setBlock(new BlockPos(11, 2, 8), SplittheAtom.URANIUM_ORE.get());
        SourceCache.clear();
        double one = RadiationExposure.measure(player).world;
        helper.setBlock(new BlockPos(5, 2, 8), SplittheAtom.URANIUM_ORE.get());
        SourceCache.clear();
        double two = RadiationExposure.measure(player).world;
        helper.assertTrue(one > 0.0D, "an ore block should radiate");
        helper.assertTrue(two > one * 1.5D, "two sources should add: " + one + " then " + two);
        for (int y = 1; y <= 4; y++) {
            for (int z = 6; z <= 10; z++) {
                helper.setBlock(new BlockPos(9, y, z), Blocks.WHITE_CONCRETE);
                helper.setBlock(new BlockPos(10, y, z), Blocks.WHITE_CONCRETE);
            }
        }
        double shielded = RadiationExposure.measure(player).world;
        helper.assertTrue(shielded < two * 0.8D && shielded > 0.0D, "concrete wall: " + two + " became " + shielded);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation12")
    public static void sources_containersAndDroppedItemsRadiate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        helper.setBlock(new BlockPos(10, 2, 8), Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(helper.absolutePos(new BlockPos(10, 2, 8)));
        helper.assertTrue(chest != null, "no chest");
        chest.setItem(0, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 4));
        SourceCache.clear();
        double inChest = RadiationExposure.measure(player).world;
        helper.assertTrue(inChest > 0.0D, "waste in a chest should radiate");
        Vec3 drop = helper.absoluteVec(new Vec3(6.5, 2.2, 8.5));
        ItemEntity item = new ItemEntity(level, drop.x, drop.y, drop.z, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        item.setNoGravity(true);
        level.addFreshEntity(item);
        double both = RadiationExposure.measure(player).world;
        helper.assertTrue(both > inChest, "a dropped item should add to the chest: " + inChest + " then " + both);
        item.discard();
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation33")
    public static void sources_irradiatedFuelStaysHotAfterShutdown(GameTestHelper helper) {
        long day = RadiationConfig.bioDayTicks();
        Irradiation fresh = Irradiation.FRESH;
        Irradiation burned = fresh.irradiate(1.0D, 3L * day, 0L);
        double running = burned.grayPerHour(0L);
        double nextDay = burned.grayPerHour(day);
        double month = burned.grayPerHour(30L * day);
        helper.assertTrue(fresh.grayPerHour(0L) == 0.0D, "fresh fuel carries no fission products");
        helper.assertTrue(running > 1.0D, "a rod straight out of a running core should be lethal to hold: " + running);
        helper.assertTrue(nextDay < running && nextDay > running * 0.1D, "a day later " + nextDay + " of " + running);
        helper.assertTrue(month > 0.0D && month < nextDay, "a month on it should still be hot but cooler");

        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        helper.setBlock(new BlockPos(10, 2, 8), SplittheAtom.FUEL_ROD.get());
        FuelRodBlockEntity rod = (FuelRodBlockEntity) helper.getLevel()
                .getBlockEntity(helper.absolutePos(new BlockPos(10, 2, 8)));
        helper.assertTrue(rod != null, "no fuel rod entity");
        SourceCache.clear();
        double cold = RadiationExposure.measure(player).world;
        rod.irradiate(1.0D, 3L * day);
        SourceCache.clear();
        double hot = RadiationExposure.measure(player).world;
        helper.assertTrue(hot > cold * 1000.0D, "a burned and running rod should swamp a fresh one: " + cold + " vs " + hot);
        ItemStack dropped = new ItemStack(SplittheAtom.FUEL_ROD_ITEM.get());
        dropped.applyComponents(rod.collectComponents());
        helper.assertTrue(RadiationSources.stack(dropped, helper.getLevel().getGameTime()).total() > 1.0D,
                "the rod should keep its fission products when broken out");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation13")
    public static void exposure_accumulatesAndOutlastsTheField(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        Vec3 at = player.position();
        Fallout.spill(level, at, 2.0D, 60.0D, 300.0D);
        RadiationProcessor.process(player, data, RAD_HOUR / 2);
        double inField = data.lifetime;
        helper.assertTrue(inField > 0.5D, "half an hour in 2 Gy/h gave " + inField);
        helper.assertTrue(data.external > 0.0D && data.internal > 0.0D, "dust should have stuck to and entered the player");
        helper.assertTrue(data.body.stem < 0.9D, "the marrow should have taken damage");
        FalloutSavedData.get(level).clear();
        RadiationProcessor.process(player, data, 20L);
        helper.assertTrue(data.lifetime >= inField, "leaving should not undo the dose");
        helper.assertTrue(data.doseRate < 0.5D, "the dose rate should drop once the field is gone");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation14")
    public static void exposure_undergroundTakesLessThanOutside(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer outside = survivor(helper, new Vec3(8, 2, 8));
        Fallout.spill(level, outside.position(), 4.0D, 80.0D, 300.0D);
        double open = RadiationExposure.measure(outside).fallout;
        box(helper, Blocks.STONE, 4, 12, 1, 9, 3);
        outside.moveTo(helper.absoluteVec(new Vec3(8, 4, 8)));
        double sheltered = RadiationExposure.measure(outside).fallout;
        helper.assertTrue(open > 1.0D, "open ground read only " + open);
        helper.assertTrue(sheltered < open * 0.1D, "shelter: " + open + " became " + sheltered);
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation15")
    public static void decontamination_washesTheSkinButNotTheDose(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        data.lifetime = 1.4D;
        data.body.stem = 0.3D;
        data.external = 10.0D;
        data.internal = 2.0D;
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        Contamination.set(helmet, 3.0D);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        DeconSoapItem.wash(player, data, 0.03D);
        helper.assertTrue(data.external < 0.5D, "skin still held " + data.external);
        helper.assertTrue(Contamination.get(player.getItemBySlot(EquipmentSlot.HEAD)) < 0.2F, "the helmet stayed dirty");
        helper.assertTrue(data.lifetime == 1.4D && data.body.stem == 0.3D, "washing must not undo absorbed dose");
        helper.assertTrue(data.internal == 2.0D, "washing cannot reach what was swallowed");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation16")
    public static void decontamination_contaminatedGearKeepsExposing(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        Contamination.set(chest, 20.0D);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        ExposureReading dirty = RadiationExposure.measure(player);
        Contamination.set(chest, 0.0D);
        ExposureReading clean = RadiationExposure.measure(player);
        helper.assertTrue(dirty.skin > 0.0D && dirty.carried > 0.0D, "contaminated armour should irradiate its wearer");
        helper.assertTrue(clean.carried == 0.0D, "clean armour should not");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation34")
    public static void protection_aSealedSuitKeepsDustOffAndARespiratorKeepsItOut(GameTestHelper helper) {
        ServerPlayer bare = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer suited = survivor(helper, new Vec3(8, 2, 9));
        suited.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RadiationRegistry.HAZMAT_HOOD.get()));
        suited.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RadiationRegistry.HAZMAT_SUIT.get()));
        suited.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RadiationRegistry.HAZMAT_TROUSERS.get()));
        suited.setItemSlot(EquipmentSlot.FEET, new ItemStack(RadiationRegistry.HAZMAT_BOOTS.get()));
        ServerPlayer armoured = survivor(helper, new Vec3(8, 2, 10));
        armoured.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        ExposureReading dusty = new ExposureReading();
        dusty.falloutOutdoor = 1.0D;
        dusty.fallout = 1.0D;
        for (ServerPlayer player : List.of(bare, suited, armoured)) {
            RadiationProcessor.process(player, RadiationRegistry.data(player), RAD_HOUR, dusty);
        }
        PlayerRadiation open = RadiationRegistry.data(bare);
        PlayerRadiation sealed = RadiationRegistry.data(suited);
        PlayerRadiation helmeted = RadiationRegistry.data(armoured);
        helper.assertTrue(sealed.external < open.external * 0.1D, "the suit let dust through: " + open.external
                + " vs " + sealed.external);
        helper.assertTrue(Contamination.get(suited.getItemBySlot(EquipmentSlot.CHEST)) > 0.0F,
                "the dust should sit on the suit instead");
        helper.assertTrue(sealed.internal + sealed.radioiodine < (open.internal + open.radioiodine) * 0.1D,
                "the respirator should keep most dust out of the lungs");
        helper.assertTrue(Math.abs(helmeted.internal - open.internal) < 1.0E-9D, "an iron helmet is not a respirator");
        helper.assertTrue(sealed.lifetime > open.lifetime * 0.9D, "a suit does not stop gamma rays");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation35")
    public static void protection_potassiumIodideKeepsOutOnlyTheIodine(GameTestHelper helper) {
        ServerPlayer plain = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer dosed = survivor(helper, new Vec3(8, 2, 9));
        TreatmentItem.apply(RadiationRegistry.data(dosed), TreatmentItem.Kind.IODINE);
        ExposureReading fresh = new ExposureReading();
        fresh.falloutOutdoor = 1.0D;
        fresh.falloutFreshness = 1.0D;
        RadiationProcessor.process(plain, RadiationRegistry.data(plain), RAD_HOUR, fresh);
        RadiationProcessor.process(dosed, RadiationRegistry.data(dosed), RAD_HOUR, fresh);
        PlayerRadiation a = RadiationRegistry.data(plain);
        PlayerRadiation b = RadiationRegistry.data(dosed);
        helper.assertTrue(a.radioiodine > 0.0D && b.radioiodine < a.radioiodine * 0.2D,
                "iodide should block radioiodine: " + a.radioiodine + " vs " + b.radioiodine);
        helper.assertTrue(Math.abs(a.internal - b.internal) < 1.0E-9D, "iodide does nothing for caesium");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation17")
    public static void ars_lowDosesNeverCauseAcuteSickness(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = dosed(player, 0.4D);
        double worst = 1.0D;
        double nausea = 0.0D;
        for (int i = 0; i < 60; i++) {
            quietAdvance(player, 1.0D);
            worst = Math.min(worst, data.body.neutrophils);
            nausea = Math.max(nausea, data.nauseaFelt());
            helper.assertTrue(!data.phase.ill(), "0.4 Gy made someone ill on day " + i);
        }
        helper.assertTrue(player.isAlive() && worst > 0.8D && nausea < 0.05D, "0.4 Gy: neutrophils " + worst
                + ", nausea " + nausea);
        ServerPlayer slow = survivor(helper, new Vec3(8, 2, 9));
        PlayerRadiation trickle = RadiationRegistry.data(slow);
        double low = 1.0D;
        for (int i = 0; i < 200; i++) {
            trickle.addAcuteDose(0.02D);
            quietAdvance(slow, 1.0D);
            low = Math.min(low, trickle.body.neutrophils);
            helper.assertTrue(!trickle.phase.ill(), "a slow trickle made someone ill on day " + i);
        }
        helper.assertTrue(slow.isAlive() && low > 0.7D, "four Gy spread over 200 days left neutrophils at " + low);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation36")
    public static void ars_theSameDoseSpreadOutDoesLessHarm(GameTestHelper helper) {
        ServerPlayer acute = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer protracted = survivor(helper, new Vec3(8, 2, 9));
        PlayerRadiation fast = dosed(acute, 4.0D);
        PlayerRadiation slow = RadiationRegistry.data(protracted);
        double fastLow = 1.0D;
        double slowLow = 1.0D;
        for (int i = 0; i < 40; i++) {
            if (i < 30) {
                slow.addAcuteDose(4.0D / 30.0D);
            }
            treatedAdvanceNone(acute, protracted);
            fastLow = Math.min(fastLow, fast.body.neutrophils);
            slowLow = Math.min(slowLow, slow.body.neutrophils);
        }
        helper.assertTrue(slowLow > fastLow * 1.6D, "4 Gy over a month should spare the marrow: acute " + fastLow
                + ", spread " + slowLow);
        helper.assertTrue(Math.abs(fast.lifetime - slow.lifetime) < 0.01D, "both should have the same dose");
        helper.succeed();
    }

    private static void treatedAdvanceNone(ServerPlayer first, ServerPlayer second) {
        quietAdvance(first, 1.0D);
        quietAdvance(second, 1.0D);
    }

    @GameTest(template = TEMPLATE, batch = "radiation18")
    public static void ars_moderateDoseRunsProdromeLatencyManifestRecovery(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = dosed(player, 3.0D);
        helper.assertTrue(data.phase == Physiology.Phase.HEALTHY, "symptoms should take a while: " + data.phase);
        quietAdvance(player, 0.15D);
        helper.assertTrue(data.phase == Physiology.Phase.PRODROMAL && data.nauseaFelt() > 0.2D,
                "after a few hours: " + data.phase + ", nausea " + data.nauseaFelt());
        quietAdvance(player, 2.85D);
        helper.assertTrue(data.phase == Physiology.Phase.LATENT && data.nauseaFelt() < 0.05D,
                "the latent phase should feel like health: " + data.phase);
        double fatigue = RadiationSymptoms.fatigue(data);
        helper.assertTrue(fatigue < 0.2D, "latent fatigue " + fatigue);
        Physiology.Phase phase = data.phase;
        int manifestDay = -1;
        for (int i = 3; i < 30 && manifestDay < 0; i++) {
            quietAdvance(player, 1.0D);
            if (data.phase == Physiology.Phase.MANIFEST) {
                manifestDay = i;
            }
        }
        helper.assertTrue(manifestDay >= 7, "manifest illness should wait a week or more: " + manifestDay);
        helper.assertTrue(RadiationSymptoms.fatigue(data) > 0.3D, "manifest illness should be felt");
        boolean recovered = false;
        for (int i = 0; i < 120 && !recovered; i++) {
            quietAdvance(player, 1.0D);
            recovered = data.phase == Physiology.Phase.HEALTHY;
            helper.assertTrue(data.phase != Physiology.Phase.LATENT, "recovery fell back to latent on day " + i);
        }
        helper.assertTrue(player.isAlive() && recovered, "the patient should have recovered: " + data.phase);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation19")
    public static void ars_severeDosesKillAndHigherDosesKillSooner(GameTestHelper helper) {
        double marrow = deathDay(helper, 7.5D, 60, new Vec3(8, 2, 8));
        double gut = deathDay(helper, 12.0D, 30, new Vec3(8, 2, 9));
        double neuro = deathDay(helper, 60.0D, 5, new Vec3(8, 2, 10));
        helper.assertTrue(marrow > 10.0D && marrow < 60.0D, "7.5 Gy should kill within weeks: " + marrow);
        helper.assertTrue(gut < 14.0D && gut < marrow, "12 Gy should kill within two weeks: " + gut);
        helper.assertTrue(neuro < 3.0D, "60 Gy should kill within days: " + neuro);
        helper.succeed();
    }

    private static double deathDay(GameTestHelper helper, double gray, int limit, Vec3 where) {
        ServerPlayer player = survivor(helper, where);
        dosed(player, gray);
        for (int i = 0; i < limit * 8; i++) {
            quietAdvance(player, 0.125D);
            if (!player.isAlive()) {
                return (i + 1) * 0.125D;
            }
        }
        return Double.MAX_VALUE;
    }

    @GameTest(template = TEMPLATE, batch = "radiation20")
    public static void ars_supportiveCareSavesALethalDose(GameTestHelper helper) {
        ServerPlayer untreated = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer treated = survivor(helper, new Vec3(8, 2, 9));
        dosed(untreated, 5.5D);
        PlayerRadiation care = dosed(treated, 5.5D);
        quietAdvance(untreated, 60.0D);
        treatedAdvance(treated, 60.0D);
        helper.assertTrue(!untreated.isAlive(), "5.5 Gy untreated should be fatal");
        helper.assertTrue(treated.isAlive(), "5.5 Gy with a marrow stimulant and antibiotics should be survivable");
        helper.assertTrue(care.lifetime >= 5.5D, "treatment must not erase dose");
        helper.assertTrue(care.chelation == 0.0D, "an unrelated clock moved");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation21")
    public static void internal_chelationClearsContaminationFaster(GameTestHelper helper) {
        ServerPlayer untreated = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation natural = RadiationRegistry.data(untreated);
        natural.internal = 0.5D;
        quietAdvance(untreated, 10.0D);
        ServerPlayer treated = survivor(helper, new Vec3(8, 2, 9));
        PlayerRadiation cured = RadiationRegistry.data(treated);
        cured.internal = 0.5D;
        cured.chelation = 20.0D * RadiationConfig.bioDayTicks();
        quietAdvance(treated, 10.0D);
        helper.assertTrue(untreated.isAlive() && treated.isAlive(), "someone died");
        helper.assertTrue(cured.internal < natural.internal * 0.3D,
                "natural " + natural.internal + ", treated " + cured.internal);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation22")
    public static void skin_burnsAppearLateAndHeal(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        data.addAcuteDose(0.0D, 20.0D);
        RadiationProcessor.process(player, data, 20L, new ExposureReading());
        helper.assertTrue(data.body.skinLevel() == 1, "early erythema should show within hours");
        quietAdvance(player, 4.0D);
        helper.assertTrue(data.body.skinLevel() <= 1, "blisters should not come in days: " + data.body.skinLevel());
        int worst = 0;
        int blisterDay = -1;
        for (int i = 4; i < 40; i++) {
            quietAdvance(player, 1.0D);
            if (data.body.skinLevel() >= 2 && blisterDay < 0) {
                blisterDay = i;
            }
            worst = Math.max(worst, data.body.skinLevel());
        }
        helper.assertTrue(worst >= 2 && blisterDay >= 7, "20 Gy to the skin should blister after a week or more: "
                + blisterDay);
        quietAdvance(player, 80.0D);
        helper.assertTrue(data.body.skinLevel() == 0, "the skin should have healed: " + data.body.skinLevel());
        helper.assertTrue(data.body.neutrophils > 0.95D, "a skin dose must not reach the marrow");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation23")
    public static void stochastic_highLifetimeDoseRaisesCancerRisk(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        data.lifetime = 60.0D;
        quietAdvance(player, 60.0D);
        helper.assertTrue(data.cancerStage >= 1, "no malignancy after a huge lifetime dose");
        ServerPlayer other = survivor(helper, new Vec3(8, 2, 9));
        PlayerRadiation clean = RadiationRegistry.data(other);
        quietAdvance(other, 60.0D);
        helper.assertTrue(clean.cancerStage == 0, "an unexposed player got cancer");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation24")
    public static void data_playerStateRoundTrips(GameTestHelper helper) {
        PlayerRadiation data = new PlayerRadiation();
        data.lifetime = 7.0D;
        data.external = 1.25D;
        data.internal = 0.75D;
        data.radioiodine = 0.125D;
        data.body.stem = 0.031D;
        data.body.neutrophils = 0.42D;
        data.body.sepsis = 0.3D;
        data.body.sensitivity = 1.07D;
        data.rolled = true;
        data.support = 999.0D;
        data.cancerStage = 2;
        data.history[3] = 0.4D;
        data.sampleDays(3.0D);
        data.phase = Physiology.Phase.MANIFEST;
        data.flags = 5;
        PlayerRadiation copy = PlayerRadiation.fromTag(data.toTag());
        helper.assertTrue(copy.lifetime == 7.0D && copy.external == 1.25D && copy.internal == 0.75D
                && copy.radioiodine == 0.125D && copy.body.stem == 0.031D && copy.body.neutrophils == 0.42D
                && copy.body.sepsis == 0.3D && copy.body.sensitivity == 1.07D && copy.rolled
                && copy.support == 999.0D && copy.cancerStage == 2 && copy.history[3] == 0.4D
                && copy.sampleCount == data.sampleCount && copy.samples[3] == data.samples[3]
                && copy.phase == Physiology.Phase.MANIFEST && copy.flags == 5, "state changed in the round trip");
        helper.assertTrue(new PlayerRadiation().pristine(), "a new record should be pristine");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation90")
    public static void multiplayer_aCarrierIrradiatesWhoeverStandsNear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer carrier = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer bystander = survivor(helper, new Vec3(10, 2, 8));
        level.addNewPlayer(carrier);
        level.addNewPlayer(bystander);
        try {
            double before = RadiationExposure.measure(bystander).neighbours;
            carrier.getInventory().setItem(4, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 3));
            RadiationExposure.measure(carrier);
            double near = RadiationExposure.measure(bystander).neighbours;
            bystander.moveTo(helper.absoluteVec(new Vec3(8, 2, 14)));
            double far = RadiationExposure.measure(bystander).neighbours;
            carrier.getInventory().setItem(4, ItemStack.EMPTY);
            RadiationExposure.measure(carrier);
            double after = RadiationExposure.measure(bystander).neighbours;
            helper.assertTrue(before == 0.0D, "nothing was carried yet");
            helper.assertTrue(near > far && far > 0.0D, "near " + near + ", far " + far);
            helper.assertTrue(after == 0.0D, "putting the waste away should stop it: " + after);
        } finally {
            level.removePlayerImmediately(carrier, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(bystander, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation91")
    public static void recipes_everyRadiationItemCanBeMade(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : List.of("geiger_counter", "dosimeter", "diagnostic_kit", "decontamination_soap",
                "potassium_iodide", "prussian_blue", "antiemetic", "marrow_stimulant", "antibiotics", "hazmat_hood",
                "hazmat_suit", "hazmat_trousers", "hazmat_boots")) {
            helper.assertTrue(recipes.byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    SplittheAtom.MODID, id)).isPresent(), id + " did not load");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation25")
    public static void performance_manyPlumesAndSourcesStayCheap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        FalloutSavedData data = FalloutSavedData.get(level);
        RandomSource random = RandomSource.create(11L);
        for (int i = 0; i < 48; i++) {
            data.add(FalloutPlume.burst(random.nextInt(4000) - 2000, random.nextInt(4000) - 2000, 0L,
                    5.0D + random.nextInt(1000), 0.0D, random), level.getGameTime());
        }
        for (int i = 0; i < 12; i++) {
            helper.setBlock(new BlockPos(1 + i, 2, 1), SplittheAtom.DEEPSLATE_URANIUM_ORE.get());
        }
        SourceCache.clear();
        RadiationExposure.measure(player);
        long start = System.nanoTime();
        int runs = 200;
        for (int i = 0; i < runs; i++) {
            RadiationExposure.measure(player);
        }
        double millis = (System.nanoTime() - start) / 1.0E6D / runs;
        helper.assertTrue(millis < 2.0D, "one exposure update took " + millis + " ms");
        long cold = System.nanoTime();
        for (int i = 0; i < 20; i++) {
            SourceCache.clear();
            RadiationExposure.measure(player);
        }
        double coldMillis = (System.nanoTime() - cold) / 1.0E6D / 20;
        helper.assertTrue(coldMillis < 10.0D, "an uncached exposure update took " + coldMillis + " ms");
        long big = System.nanoTime();
        double sum = 0.0D;
        for (int i = 0; i < 100000; i++) {
            sum += data.groundRate(i * 37 % 4000 - 2000, i * 91 % 4000 - 2000, level.getGameTime());
        }
        double perQuery = (System.nanoTime() - big) / 1.0E3D / 100000;
        helper.assertTrue(perQuery < 50.0D && sum >= 0.0D, "one field query took " + perQuery + " us");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation26")
    public static void devices_dosimeterRecordsLifetimeAndResets(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        ItemStack device = new ItemStack(RadiationRegistry.DOSIMETER.get());
        player.getInventory().setItem(4, device);
        data.lifetime = 1.0D;
        DosimeterItem.record(player, data);
        double dose = DeviceComponents.dosimeterDose(device);
        helper.assertTrue(Math.abs(dose - 1.0D) < 1.0E-9D, "first sweep read " + dose);
        data.lifetime = 3.0D;
        DosimeterItem.record(player, data);
        dose = DeviceComponents.dosimeterDose(device);
        helper.assertTrue(Math.abs(dose - 3.0D) < 1.0E-9D, "second sweep read " + dose);
        DosimeterItem.record(player, data);
        dose = DeviceComponents.dosimeterDose(device);
        helper.assertTrue(Math.abs(dose - 3.0D) < 1.0E-9D, "idle sweep moved the dose to " + dose);
        helper.assertTrue(DosimeterItem.tier(dose) == 3, "3 Gy should trip every alarm");
        DeviceComponents.setDosimeterDose(device, 0.0D);
        helper.assertTrue(DeviceComponents.dosimeterDose(device) == 0.0D, "the reset did not clear");
        player.getInventory().setItem(4, ItemStack.EMPTY);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation27")
    public static void devices_geigerReadsTheFieldOnALogScale(GameTestHelper helper) {
        ItemStack device = new ItemStack(RadiationRegistry.GEIGER_COUNTER.get());
        helper.assertTrue(!DeviceComponents.geigerScanning(device), "a fresh device scans");
        DeviceComponents.setGeigerScanning(device, true);
        ItemStack copy = device.copy();
        DeviceComponents.setGeigerScanning(device, false);
        helper.assertTrue(!DeviceComponents.geigerScanning(device) && DeviceComponents.geigerScanning(copy),
                "switching one off must not change the other");
        float previous = -1.0F;
        double previousCps = -1.0D;
        for (double rate = 1.0E-7D; rate < 100.0D; rate *= 3.0D) {
            float needle = GeigerCounterItem.needle(rate);
            double cps = GeigerCounterItem.countRate(rate);
            helper.assertTrue(needle >= previous && cps > previousCps, "the reading fell as the field rose at " + rate);
            previous = needle;
            previousCps = cps;
        }
        helper.assertTrue(GeigerCounterItem.needle(GeigerCounterItem.FULL_SCALE * 10.0D) == 1.0F, "should peg");
        helper.assertTrue(GeigerCounterItem.countRate(1.0E3D) < 1.0D / GeigerCounterItem.DEAD_TIME,
                "dead time should cap the count rate");
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        player.getInventory().setItem(5, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()));
        RadiationProcessor.sample(player, data);
        helper.assertTrue(GeigerCounterItem.tier(data.ambientRate) >= 3, "waste in the pocket should alarm: "
                + data.ambientRate);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation28")
    public static void treatment_stimulantRampsUpAndSpeedsMarrowRecovery(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        TreatmentItem.apply(data, TreatmentItem.Kind.STIMULANT);
        helper.assertTrue(data.stimulantStrength() < 0.01D, "a fresh injection should still be ramping");
        quietAdvance(player, 1.0D);
        helper.assertTrue(data.stimulantStrength() >= 0.99D, "one day should have warmed it up: "
                + data.stimulantStrength());
        TreatmentItem.apply(data, TreatmentItem.Kind.STIMULANT);
        helper.assertTrue(data.supportWarm > 0.0D, "a re-dose must not reset the warm clock");

        ServerPlayer plain = survivor(helper, new Vec3(8, 2, 9));
        ServerPlayer boosted = survivor(helper, new Vec3(8, 2, 10));
        PlayerRadiation a = dosed(plain, 4.0D);
        PlayerRadiation b = dosed(boosted, 4.0D);
        double lowA = 1.0D;
        double lowB = 1.0D;
        for (int i = 0; i < 30; i++) {
            if (b.support < days(1.0D)) {
                TreatmentItem.apply(b, TreatmentItem.Kind.STIMULANT);
            }
            quietAdvance(plain, 1.0D);
            quietAdvance(boosted, 1.0D);
            lowA = Math.min(lowA, a.body.neutrophils);
            lowB = Math.min(lowB, b.body.neutrophils);
        }
        helper.assertTrue(lowB > lowA * 1.5D, "the stimulant should lift the neutrophil nadir: " + lowA + " vs " + lowB);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation29")
    public static void treatment_capsStopInfiniteStacking(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        PlayerRadiation data = RadiationRegistry.data(player);
        double bioDay = RadiationConfig.bioDayTicks();
        for (int i = 0; i < 12; i++) {
            TreatmentItem.apply(data, TreatmentItem.Kind.CHELATOR);
            TreatmentItem.apply(data, TreatmentItem.Kind.ANTIEMETIC);
        }
        double chelatorCap = 2.0D * 3.0D * bioDay;
        double antiemeticCap = 2.0D * 0.5D * bioDay;
        helper.assertTrue(data.chelation <= chelatorCap + 1.0E-6D,
                "chelation stacked to " + data.chelation / bioDay + " d");
        helper.assertTrue(data.antiemetic <= antiemeticCap + 1.0E-6D,
                "antiemetic stacked to " + data.antiemetic / bioDay + " d");
        for (int i = 0; i < 12; i++) {
            TreatmentItem.apply(data, TreatmentItem.Kind.IODINE);
        }
        helper.assertTrue(data.iodine >= bioDay - 1.0E-6D, "iodine should cover a full day");
        helper.assertTrue(data.iodine <= 1.0D * bioDay + 1.0E-6D, "iodine overhangs");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation37")
    public static void treatment_antiemeticEasesNauseaWithoutTouchingTheMarrow(GameTestHelper helper) {
        ServerPlayer plain = survivor(helper, new Vec3(8, 2, 8));
        ServerPlayer eased = survivor(helper, new Vec3(8, 2, 9));
        PlayerRadiation a = dosed(plain, 4.0D);
        PlayerRadiation b = dosed(eased, 4.0D);
        TreatmentItem.apply(b, TreatmentItem.Kind.ANTIEMETIC);
        quietAdvance(plain, 0.2D);
        quietAdvance(eased, 0.2D);
        helper.assertTrue(a.nauseaFelt() > 0.3D && b.nauseaFelt() < a.nauseaFelt() * 0.5D,
                "nausea " + a.nauseaFelt() + " vs " + b.nauseaFelt());
        helper.assertTrue(Math.abs(a.body.stem - b.body.stem) < 1.0E-9D, "an antiemetic does not protect the marrow");
        helper.succeed();
    }

    private static WasteDrumBlockEntity drum(GameTestHelper helper, BlockPos pos, int waste) {
        helper.setBlock(pos, SplittheAtom.NUCLEAR_WASTE_DRUM.get());
        WasteDrumBlockEntity drum = (WasteDrumBlockEntity) helper.getBlockEntity(pos);
        drum.setWaste(waste);
        return drum;
    }

    private static ItemStack drumItem(int waste) {
        ItemStack stack = new ItemStack(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get());
        stack.set(DeviceComponents.WASTE_DRUM_FILL.get(), waste);
        return stack;
    }

    @GameTest(template = TEMPLATE, batch = "radiation40")
    public static void waste_aPlacedDrumRadiates(GameTestHelper helper) {
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 8));
        WasteDrumBlockEntity drum = drum(helper, new BlockPos(10, 2, 8), 0);
        SourceCache.clear();
        double empty = RadiationExposure.measure(player).world;
        drum.setWaste(64);
        SourceCache.clear();
        double near = RadiationExposure.measure(player).world;
        helper.assertTrue(near - empty > 1.0E-3D, "a waste drum two blocks away read only " + near
                + " over an empty one at " + empty);
        helper.assertTrue(helper.getBlockState(new BlockPos(10, 2, 8)).getValue(WasteDrumBlock.FILLED),
                "a drum with waste in it should look filled");
        double sealed = RadiationSources.stack(drumItem(64), helper.getLevel().getGameTime()).total();
        double loose = RadiationSources.stack(new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 64),
                helper.getLevel().getGameTime()).total();
        helper.assertTrue(sealed > 0.0D && sealed < loose * 0.2D, "a drum should shield its waste: " + sealed
                + " vs " + loose);
        helper.assertTrue(SplittheAtom.NUCLEAR_WASTE.get().getEntityLifespan(
                new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()), helper.getLevel()) == Integer.MAX_VALUE,
                "dropped waste must not despawn");
        helper.assertTrue(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get().getEntityLifespan(drumItem(5),
                helper.getLevel()) == Integer.MAX_VALUE, "a dropped filled drum must not despawn");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation41")
    public static void waste_burningADrumSpillsItsContents(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        int before = data.plumes().size();
        Vec3 at = helper.absoluteVec(new Vec3(8.5, 2.2, 8.5));
        ItemEntity empty = new ItemEntity(level, at.x, at.y, at.z,
                new ItemStack(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get()));
        level.addFreshEntity(empty);
        for (int i = 0; i < 10 && empty.isAlive(); i++) {
            empty.hurt(level.damageSources().lava(), 4.0F);
        }
        helper.assertTrue(data.plumes().size() == before, "an empty drum has nothing to spill");
        ItemEntity drum = new ItemEntity(level, at.x, at.y, at.z, drumItem(64));
        level.addFreshEntity(drum);
        for (int i = 0; i < 10 && drum.isAlive(); i++) {
            drum.hurt(level.damageSources().lava(), 4.0F);
        }
        helper.assertTrue(!drum.isAlive(), "the drum should have burned");
        helper.assertTrue(data.plumes().size() == before + 1, "burning waste left no contamination");
        helper.assertTrue(data.groundRate(at.x + 3.0D, at.z, level.getGameTime()) > 0.1D,
                "the ground around the fire should be hot");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation42")
    public static void waste_anExplosionRupturesAPlacedDrum(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        int before = data.plumes().size();
        BlockPos pos = new BlockPos(8, 2, 8);
        drum(helper, pos, 64);
        Vec3 at = helper.absoluteVec(new Vec3(8.5, 2.5, 8.5));
        level.explode(null, at.x, at.y, at.z, 2.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        helper.assertTrue(!helper.getBlockState(pos).is(SplittheAtom.NUCLEAR_WASTE_DRUM.get()), "the drum survived");
        helper.assertTrue(data.plumes().size() >= before + 1, "the blast spread nothing");
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(at, at)
                .inflate(4.0D))) {
            helper.assertTrue(!item.getItem().is(SplittheAtom.NUCLEAR_WASTE.get())
                    && !item.getItem().is(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get()), "a ruptured drum should not drop");
        }
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation43")
    public static void waste_breakingADrumByHandRupturesIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        int before = data.plumes().size();
        ServerPlayer player = survivor(helper, new Vec3(8, 2, 6));
        BlockPos pos = new BlockPos(8, 2, 8);
        WasteDrumBlockEntity drum = drum(helper, pos, 64);
        BlockPos absolute = helper.absolutePos(pos);
        var state = level.getBlockState(absolute);
        state.getBlock().playerDestroy(level, player, absolute, state, drum, ItemStack.EMPTY);
        helper.assertTrue(data.plumes().size() == before + 1, "smashing a drum by hand should spill it");
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
        state.getBlock().playerDestroy(level, player, absolute, state, drum, pick);
        helper.assertTrue(data.plumes().size() == before + 1, "a pickaxe should lift the drum out intact");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation92")
    public static void waste_aDrumHoldsMoreThanAChestOfWasteOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(8, 2, 8);
        WasteDrumBlockEntity drum = drum(helper, pos, 0);
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        helper.assertTrue(handler != null, "the drum exposes no item handler");
        ItemStack stone = new ItemStack(Items.COBBLESTONE, 64);
        helper.assertTrue(handler.insertItem(0, stone, false).getCount() == 64, "a drum must refuse anything but waste");
        helper.assertTrue(handler.insertItem(0, new ItemStack(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get()), false)
                .getCount() == 1, "a drum must refuse other drums");
        int chest = 27 * 64;
        for (int i = 0; i < 40; i++) {
            handler.insertItem(0, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), 64), false);
        }
        helper.assertTrue(drum.waste() == WasteDrumBlockEntity.CAPACITY && drum.waste() > chest,
                "a drum should fill to " + WasteDrumBlockEntity.CAPACITY + ", held " + drum.waste());
        helper.assertTrue(handler.insertItem(0, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()), false).getCount() == 1,
                "a full drum must refuse more");
        ItemStack out = handler.extractItem(0, 100, false);
        helper.assertTrue(out.is(SplittheAtom.NUCLEAR_WASTE.get()) && out.getCount() == 64,
                "extraction should hand out one stack, got " + out);
        drum.insert(64, false);
        BlockPos absolute = helper.absolutePos(pos);
        List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(absolute), level,
                absolute, drum, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.size() == 1 && WasteDrumItem.contents(drops.get(0)) == WasteDrumBlockEntity.CAPACITY,
                "a mined drum should keep its waste, dropped " + drops);
        helper.assertTrue(drops.get(0).getMaxStackSize() == 1, "filled drums must not stack");
        helper.assertTrue(new ItemStack(SplittheAtom.NUCLEAR_WASTE_DRUM_ITEM.get()).getMaxStackSize() == 16,
                "empty drums should stack");
        drum.setWaste(0);
        List<ItemStack> empty = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(absolute), level,
                absolute, drum, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(empty.size() == 1 && WasteDrumItem.contents(empty.get(0)) == 0
                && !helper.getBlockState(pos).getValue(WasteDrumBlock.FILLED), "an emptied drum should drop empty");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation44")
    public static void waste_powdersSpillWhenDestroyedToo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        int before = data.plumes().size();
        Vec3 at = helper.absoluteVec(new Vec3(8.5, 2.2, 8.5));
        ItemEntity powder = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(SplittheAtom.YELLOWCAKE.get(), 16));
        level.addFreshEntity(powder);
        for (int i = 0; i < 10 && powder.isAlive(); i++) {
            powder.hurt(level.damageSources().cactus(), 2.0F);
        }
        helper.assertTrue(!powder.isAlive() && data.plumes().size() == before + 1,
                "yellowcake shredded on a cactus should scatter");
        ItemEntity ore = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(SplittheAtom.RAW_URANIUM_ITEM.get()));
        level.addFreshEntity(ore);
        for (int i = 0; i < 10 && ore.isAlive(); i++) {
            ore.hurt(level.damageSources().lava(), 4.0F);
        }
        helper.assertTrue(data.plumes().size() == before + 1, "a lump of ore does not turn to dust");
        tidy(helper);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "radiation45", timeoutTicks = 200)
    public static void reactor_aSealedCoreKeepsItsRadiationIn(GameTestHelper helper) {
        BlockPos center = new BlockPos(8, 1, 8);
        int radius = 1;
        int height = 4;
        for (int y = 0; y <= height; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    boolean part = y == 0 || y == height ? SteelVatStructure.inFootprint(dx, dz, radius)
                            : SteelVatStructure.isWall(dx, dz, radius);
                    if (part) {
                        helper.setBlock(center.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
        for (int y = 1; y < height; y++) {
            helper.setBlock(center.offset(0, y, 0), SplittheAtom.FUEL_ROD.get());
            if (helper.getBlockEntity(center.offset(0, y, 0)) instanceof FuelRodBlockEntity rod) {
                rod.irradiate(1.0D, 3L * RadiationConfig.bioDayTicks());
            }
        }
        ServerPlayer player = survivor(helper, new Vec3(14.5, 2, 8.5));
        helper.runAfterDelay(30L, () -> {
            SteelVatBlockEntity vat = helper.getBlockEntity(center) instanceof SteelVatBlockEntity v ? v : null;
            helper.assertTrue(vat != null && vat.isSealed(), "the vessel should have formed sealed");
            SourceCache.clear();
            double sealed = RadiationExposure.measure(player).world;
            helper.assertTrue(sealed == 0.0D, "a sealed core leaked " + sealed);
            helper.setBlock(center.offset(1, height, 0), Blocks.AIR);
            helper.runAfterDelay(30L, () -> {
                SourceCache.clear();
                double breached = RadiationExposure.measure(player).world;
                helper.assertTrue(breached > 1.0E-3D, "a breached core should shine out: " + breached);
                helper.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE, batch = "radiation_yellowcake", timeoutTicks = 100)
    public static void yellowcake_potatoCannonShotIrradiatesPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(PotatoCannonProjectileType.getTypeForItem(level.registryAccess(),
                SplittheAtom.YELLOWCAKE.get()).isPresent(), "yellowcake is not potato cannon ammo");
        ServerPlayer player = survivor(helper, new Vec3(8.5, 2, 8.5));
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "spawnInvulnerableTime");
        level.addFreshEntity(player);
        PlayerRadiation data = RadiationRegistry.data(player);
        PotatoProjectileEntity shot = AllEntityTypes.POTATO_PROJECTILE.create(level);
        helper.assertTrue(shot != null, "no projectile");
        shot.setItem(new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        Vec3 from = helper.absoluteVec(new Vec3(4.5, 3, 8.5));
        shot.setPos(from);
        shot.setDeltaMovement(player.position().add(0.0D, 1.0D, 0.0D).subtract(from).normalize().scale(1.5D));
        level.addFreshEntity(shot);
        helper.succeedWhen(() -> {
            helper.assertTrue(data.lifetime >= 3.0D && data.skinDose >= 6.0D,
                    "dose after the hit: body " + data.lifetime + " skin " + data.skinDose);
            player.discard();
        });
    }
}
