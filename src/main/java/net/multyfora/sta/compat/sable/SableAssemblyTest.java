package net.multyfora.sta.compat.sable;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.accumulator.AccumulatorBlockEntity;
import net.multyfora.sta.burns.SteamBurns;
import net.multyfora.sta.cherenkov.CherenkovEffects;
import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.generator.GeneratorBlock;
import net.multyfora.sta.generator.GeneratorBlockEntity;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.SteamThrust;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineComponent;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbinePart;
import net.multyfora.sta.turbine.TurbinePartBlock;
import net.multyfora.sta.turbine.TurbineSize;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;
import net.multyfora.sta.turbine.TurbineStructure;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(SplittheAtom.MODID)
public class SableAssemblyTest {

    private static final String PLOT = "empty16x32x16";
    private static final String BATCH = "sable_assembly";

    private record Ship(ServerSubLevel subLevel, BlockPos anchor, BlockPos plotAnchor) {

        BlockPos plot(BlockPos world) {
            return plotAnchor.offset(world.subtract(anchor));
        }
    }

    private static boolean skip(GameTestHelper helper) {
        if (!SableCompat.loaded()) {
            helper.succeed();
            return true;
        }
        return false;
    }

    private static Ship assemble(GameTestHelper helper, BlockPos from, BlockPos to) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos rel : BlockPos.betweenClosed(from, to)) {
            if (helper.getBlockState(rel).isAir()) {
                continue;
            }
            BlockPos abs = helper.absolutePos(rel).immutable();
            blocks.add(abs);
            min = min == null ? abs : BlockPos.min(min, abs);
            max = max == null ? abs : BlockPos.max(max, abs);
        }
        BlockPos anchor = blocks.get(0);
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks,
                new BoundingBox3i(min, max));
        return new Ship(subLevel, anchor, subLevel.getPlot().getCenterBlock());
    }

    private static List<ItemEntity> drops(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(16.0D, 32.0D, 16.0D).inflate(2.0D));
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aPressurisedVatSurvivesBeingAssembledIntoASublevel(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos centre = new BlockPos(7, 2, 7);
        int radius = 1;
        int height = 4;
        for (int y = 0; y < height; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    boolean part = y == 0 ? SteelVatStructure.inFootprint(dx, dz, radius)
                            : SteelVatStructure.isWall(dx, dz, radius);
                    if (part) {
                        helper.setBlock(centre.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (SteelVatStructure.inFootprint(dx, dz, radius)) {
                    helper.setBlock(centre.offset(dx, height, dz), SplittheAtom.REACTOR_GLASS_CASING.get());
                }
            }
        }
        BlockPos marker = centre.offset(radius + 3, 1, 0);
        helper.setBlock(marker, Blocks.GLASS);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = (SteelVatBlockEntity) helper.getBlockEntity(centre);
            vat.fillWithWater(1.0F);
            vat.setTemperature(600.0D);
            helper.runAfterDelay(5L, () -> {
                double pressure = vat.getPressure();
                int water = vat.getTank().getFluidAmount();
                helper.assertTrue(pressure > 10_000.0D, "the vat should be pressurised first, it holds "
                        + Math.round(pressure) + " kPa");
                Ship ship = assemble(helper, centre.offset(-radius - 1, 0, -radius - 1),
                        centre.offset(radius + 1, height, radius + 1));
                BlockPos plotCentre = ship.plot(helper.absolutePos(centre));
                helper.runAfterDelay(30L, () -> {
                    helper.assertBlockPresent(Blocks.GLASS, marker);
                    SteelVatBlockEntity moved = helper.getLevel().getBlockEntity(plotCentre)
                            instanceof SteelVatBlockEntity v ? v : null;
                    helper.assertTrue(moved != null && moved.isController(),
                            "the vat should still be formed on the sublevel");
                    helper.assertTrue(moved.isSealed(), "and still sealed");
                    helper.assertTrue(moved.getTank().getFluidAmount() == water,
                            "and keep its " + water + " mB, it holds " + moved.getTank().getFluidAmount());
                    helper.assertTrue(moved.getPressure() > 0.9D * pressure, "and keep its pressure, "
                            + Math.round(moved.getPressure()) + " of " + Math.round(pressure) + " kPa");
                    SteelVatBlockEntity wall = helper.getLevel().getBlockEntity(plotCentre.offset(radius + 1, 2, 0))
                            instanceof SteelVatBlockEntity v ? v : null;
                    helper.assertTrue(wall != null && wall.getControllerBE() == moved,
                            "its walls should point at the moved controller");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void anEncasedTurbineStaysWholeAndGivesNoCasingBack(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos chestRel = new BlockPos(2, 12, 8);
        BlockPos start = helper.absolutePos(chestRel).east();
        List<TurbinePart> parts = TurbineSize.STANDARD.parts();
        for (int i = 1; i < parts.size() - 1; i++) {
            BlockState state = (parts.get(i).vanes() ? parts.get(i).highPressure() ? SplittheAtom.TURBINE_HP_VANES
                    : SplittheAtom.TURBINE_LP_VANES : parts.get(i).highPressure() ? SplittheAtom.TURBINE_HP_STAGE
                            : SplittheAtom.TURBINE_LP_STAGE).get().defaultBlockState()
                    .setValue(TurbinePartBlock.FACING, Direction.EAST);
            helper.getLevel().setBlockAndUpdate(start.east(i - 1), state);
        }
        ItemStack casing = new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 16);
        TurbineLayout layout = TurbineStructure.encase(helper.getLevel(), start.east(3), casing, false).layout();
        helper.assertTrue(layout != null, "the blading should encase");
        TurbineSteamChestBlockEntity chest = (TurbineSteamChestBlockEntity) helper.getLevel()
                .getBlockEntity(layout.chest());
        chest.fillFromInlet(100, true);
        int held = chest.steam().held();
        Ship ship = assemble(helper, chestRel.offset(0, -4, -4), chestRel.offset(layout.length() + 1, 4, 4));
        helper.runAfterDelay(20L, () -> {
            helper.assertTrue(drops(helper).isEmpty(), "assembling should not give any Steel Casing back, "
                    + drops(helper).size() + " item stacks dropped");
            TurbineSteamChestBlockEntity moved = helper.getLevel().getBlockEntity(ship.plot(layout.chest()))
                    instanceof TurbineSteamChestBlockEntity c ? c : null;
            helper.assertTrue(moved != null && moved.isAssembled(), "the turbine should still be encased");
            helper.assertTrue(moved.steam().held() > 0 || held == 0, "and keep its steam");
            BlockPos hood = ship.plot(layout.hood());
            helper.assertTrue(helper.getLevel().getBlockEntity(hood) instanceof TurbineComponent component
                    && moved.getBlockPos().equals(component.controllerPos()),
                    "and its exhaust hood should point at the moved steam chest");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aChargedAccumulatorKeepsItsCharge(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos from = new BlockPos(4, 2, 4);
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(1, 2, 1))) {
            helper.setBlock(pos, SplittheAtom.ACCUMULATOR.get());
        }
        helper.runAfterDelay(8L, () -> {
            AccumulatorBlockEntity head = ((AccumulatorBlockEntity) helper.getBlockEntity(from)).getControllerBE();
            helper.assertTrue(head != null && head.blocks() == 12, "one bank of twelve first");
            head.setEnergy(head.capacity() / 2);
            int energy = head.energy();
            Ship ship = assemble(helper, from, from.offset(1, 2, 1));
            helper.runAfterDelay(20L, () -> {
                AccumulatorBlockEntity moved = helper.getLevel().getBlockEntity(ship.plot(helper.absolutePos(from)))
                        instanceof AccumulatorBlockEntity a ? a.getControllerBE() : null;
                helper.assertTrue(moved != null && moved.blocks() == 12, "still one bank of twelve on the sublevel");
                helper.assertTrue(moved.energy() == energy, "holding " + energy + " FE, it holds " + moved.energy());
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aBigGeneratorStaysOneGenerator(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos from = new BlockPos(4, 2, 4);
        BlockState block = SplittheAtom.ELECTRIC_GENERATOR.get().defaultBlockState()
                .setValue(GeneratorBlock.HORIZONTAL_AXIS, Axis.X);
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(1, 2, 2))) {
            helper.setBlock(pos, block);
        }
        helper.runAfterDelay(8L, () -> {
            GeneratorBlockEntity head = ((GeneratorBlockEntity) helper.getBlockEntity(from)).getControllerBE();
            helper.assertTrue(head != null && head.getWidth() == 3, "a three by three generator first");
            head.setEnergy(head.energyCapacity() / 2);
            int energy = head.energy();
            BlockPos headPos = head.getBlockPos();
            Ship ship = assemble(helper, from, from.offset(1, 2, 2));
            helper.runAfterDelay(20L, () -> {
                GeneratorBlockEntity moved = helper.getLevel().getBlockEntity(ship.plot(helper.absolutePos(from)))
                        instanceof GeneratorBlockEntity g ? g.getControllerBE() : null;
                helper.assertTrue(moved != null && moved.getWidth() == 3, "still three by three on the sublevel");
                helper.assertTrue(moved.getBlockPos().equals(ship.plot(headPos)), "with the same controller");
                helper.assertTrue(moved.energy() == energy, "holding " + energy + " FE, it holds " + moved.energy());
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aPressurisedTankKeepsItsPressure(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos from = new BlockPos(4, 2, 4);
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(1, 1, 1))) {
            helper.setBlock(pos, SplittheAtom.REINFORCED_TANK.get());
        }
        helper.runAfterDelay(8L, () -> {
            ReinforcedTankBlockEntity tank = ((ReinforcedTankBlockEntity) helper.getBlockEntity(from)).vessel();
            helper.assertTrue(tank != null && tank.getWidth() == 2 && tank.getHeight() == 2, "a 2x2x2 tank first");
            tank.setPressure(3000.0D);
            BlockPos headPos = tank.getBlockPos();
            Ship ship = assemble(helper, from, from.offset(1, 1, 1));
            helper.runAfterDelay(5L, () -> {
                ReinforcedTankBlockEntity moved = helper.getLevel().getBlockEntity(ship.plot(helper.absolutePos(from)))
                        instanceof ReinforcedTankBlockEntity t ? t.vessel() : null;
                helper.assertTrue(moved != null && moved.getWidth() == 2 && moved.getHeight() == 2,
                        "still one 2x2x2 tank on the sublevel");
                helper.assertTrue(moved.getBlockPos().equals(ship.plot(headPos)), "with the same controller");
                helper.assertTrue(moved.getPressure() > 2000.0D, "still pressurised, " + Math.round(moved.getPressure())
                        + " kPa");
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aCondenserStaysFormed(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos from = new BlockPos(4, 2, 4);
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(2, 1, 1))) {
            helper.setBlock(pos, SplittheAtom.CONDENSER.get());
        }
        helper.runAfterDelay(8L, () -> {
            CondenserBlockEntity condenser = (CondenserBlockEntity) helper.getBlockEntity(from);
            helper.assertTrue(condenser.getShape() != null, "a condenser first");
            int volume = condenser.getShape().volume();
            Ship ship = assemble(helper, from, from.offset(2, 1, 1));
            helper.runAfterDelay(30L, () -> {
                BlockPos plotFrom = ship.plot(helper.absolutePos(from));
                CondenserBlockEntity moved = helper.getLevel().getBlockEntity(plotFrom)
                        instanceof CondenserBlockEntity c ? c : null;
                helper.assertTrue(moved != null && moved.getShape() != null && moved.getShape().volume() == volume
                        && moved.getShape().min().equals(plotFrom), "still the same condenser on the sublevel");
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 200)
    public static void aCentrifugeKeepsItsItemsWithoutDroppingCopies(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos at = new BlockPos(6, 2, 6);
        helper.setBlock(at, SplittheAtom.BASIC_CENTRIFUGE.get());
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at),
                Direction.UP);
        ItemStack yellowcake = new ItemStack(SplittheAtom.YELLOWCAKE.get(), 8);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            yellowcake = items.insertItem(slot, yellowcake, false);
        }
        helper.assertTrue(yellowcake.isEmpty(), "the centrifuge should take the yellowcake");
        Ship ship = assemble(helper, at, at);
        helper.runAfterDelay(10L, () -> {
            helper.assertTrue(drops(helper).isEmpty(), "assembling should not drop the contents too");
            IItemHandler moved = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    ship.plot(helper.absolutePos(at)), Direction.UP);
            int count = 0;
            for (int slot = 0; slot < moved.getSlots(); slot++) {
                count += moved.getStackInSlot(slot).getCount();
            }
            helper.assertTrue(count == 8, "and the sublevel copy keeps all 8, it has " + count);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 100)
    public static void steamFromASublevelScaldsWhatIsBesideTheShip(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos block = new BlockPos(4, 6, 8);
        helper.setBlock(block, Blocks.STONE);
        helper.setBlock(new BlockPos(7, 5, 8), Blocks.STONE);
        IronGolem golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(7, 6, 8));
        Ship ship = assemble(helper, block, block);
        BlockPos plot = ship.plot(helper.absolutePos(block));
        Vec3 nozzle = Vec3.atCenterOf(plot).add(0.5D, 0.0D, 0.0D);
        SteamBurns.jet(helper.getLevel(), nozzle.x, nozzle.y, nozzle.z, Direction.EAST, 6.0D, 1.0D, 1.0D);
        helper.assertTrue(SteamBurns.inSteam(helper.getLevel(), golem),
                "a jet blown east out of the sublevel should reach the golem standing east of it");
        helper.succeed();
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 100)
    public static void steamBlowingEastPushesTheSublevelWest(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos block = new BlockPos(8, 8, 8);
        helper.setBlock(block, Blocks.STONE);
        Ship ship = assemble(helper, block, block);
        ServerLevel level = helper.getLevel();
        Vec3 nozzle = Vec3.atCenterOf(ship.plot(helper.absolutePos(block))).add(0.51D, 0.0D, 0.0D);
        Vec3 start = SableCompat.position(level, ship.subLevel().getUniqueId());
        helper.onEachTick(() -> SteamThrust.jet(level, nozzle.x, nozzle.y, nozzle.z, Direction.EAST, 2000.0D,
                HeatTuning.STEAM_VENT_AREA));
        helper.runAfterDelay(10L, () -> {
            Vec3 now = SableCompat.position(level, ship.subLevel().getUniqueId());
            helper.assertTrue(now != null && now.x < start.x - 1.0D,
                    "an east jet should shove the ship west, it went from " + start + " to " + now);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, batch = BATCH, timeoutTicks = 100)
    public static void aCherenkovGlowAimedAtAShipVatFollowsTheShip(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos centre = new BlockPos(7, 2, 7);
        int radius = 1;
        int height = 4;
        for (int y = 0; y < height; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    boolean part = y == 0 ? SteelVatStructure.inFootprint(dx, dz, radius)
                            : SteelVatStructure.isWall(dx, dz, radius);
                    if (part) {
                        helper.setBlock(centre.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
        helper.runAfterDelay(5L, () -> {
            Ship ship = assemble(helper, centre.offset(-radius - 1, 0, -radius - 1),
                    centre.offset(radius + 1, height - 1, radius + 1));
            BlockPos plotCentre = ship.plot(helper.absolutePos(centre));
            Vec3 inside = Vec3.atBottomCenterOf(plotCentre).add(0.0D, 2.5D, 0.0D);
            helper.runAfterDelay(5L, () -> {
                Vec3 aim = ship.subLevel().logicalPose().transformPosition(inside);
                OptionalInt id = CherenkovEffects.start(helper.getLevel(), aim, Float.NaN, 40);
                helper.assertTrue(id.isPresent(), "the glow should start");
                CherenkovEffects.Effect effect = CherenkovEffects.active().stream()
                        .filter(e -> e.id() == id.getAsInt()).findFirst().orElseThrow();
                CherenkovEffects.stop(helper.getLevel().getServer(), id.getAsInt());
                helper.assertTrue(effect.pos().distanceTo(inside) < 0.01D,
                        "the glow should sit in the ship's plot at " + inside + ", it is at " + effect.pos());
                helper.assertTrue(plotCentre.equals(effect.vessel()),
                        "the glow should find the vat on the ship at " + plotCentre + ", got " + effect.vessel());
                helper.succeed();
            });
        });
    }
}
