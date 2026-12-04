package net.multyfora.sta.cable;

import java.util.List;

import org.joml.Vector3d;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.accumulator.AccumulatorBlockEntity;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class SteelCableTest {

    private static final String PLOT = "empty16x32x16";
    private static final int ROOM = 20000;
    private static final int SETTLE = 20;

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static Direction along(GameTestHelper helper) {
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 3, 8, 8);
        return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
    }

    private static void connector(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.getLevel().setBlock(pos, SplittheAtom.CABLE_CONNECTOR.get().defaultBlockState()
                .setValue(CableConnectorBlock.FACING, facing), 3);
    }

    private static InteractionResult use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
    }

    private static void link(GameTestHelper helper, BlockPos a, BlockPos b) {
        link(helper, a, b, SplittheAtom.STEEL_CABLE.get());
    }

    private static void link(GameTestHelper helper, BlockPos a, BlockPos b, Item cable) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(cable, 4);
        use(helper, player, stack, a);
        use(helper, player, stack, b);
    }

    private static AccumulatorBlockEntity bank(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlock(pos, SplittheAtom.ACCUMULATOR.get().defaultBlockState(), 3);
        return (AccumulatorBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    private static IEnergyStorage feed(GameTestHelper helper, BlockPos connector) {
        Direction facing = helper.getLevel().getBlockState(connector).getValue(CableConnectorBlock.FACING);
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, connector, facing);
    }

    private static CableConnectorBlockEntity at(GameTestHelper helper, BlockPos pos) {
        return (CableConnectorBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aSteelCableCarriesPowerBetweenTwoConnectors(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        AccumulatorBlockEntity sink = bank(helper, b.relative(along));
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b);
        helper.runAfterDelay(SETTLE, () -> {
            helper.assertTrue(SteelCableLinks.partner(at(helper, a)) == at(helper, b), "a sees b over the cable");
            helper.assertTrue(SteelCableLinks.partner(at(helper, b)) == at(helper, a), "b sees a over the cable");
            AccumulatorBlockEntity bank = sink.getControllerBE();
            bank.setEnergy(bank.capacity() - ROOM);
            IEnergyStorage in = feed(helper, a);
            helper.assertTrue(in.receiveEnergy(500, false) == 500, "sent " + in.receiveEnergy(500, true));
            int gained = bank.energy() - (bank.capacity() - ROOM);
            helper.assertTrue(gained == 500, "arrived " + gained);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void plainRopeWillNotTieToACableConnector(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        connector(helper, a, along.getOpposite());
        Item rope = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("simulated", "rope_coupling"));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        InteractionResult result = use(helper, player, new ItemStack(rope), a);
        helper.assertTrue(result == InteractionResult.FAIL, "rope on a cable connector gave " + result);
        helper.succeed();
    }

    @GameTest(template = PLOT, timeoutTicks = 200)
    public static void aLiveSteelCableZapsAMob(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        AccumulatorBlockEntity sink = bank(helper, b.relative(along));
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b);
        Pig[] pig = new Pig[1];
        helper.runAfterDelay(SETTLE, () -> {
            List<Vector3d> points = SteelCableLinks.holder(at(helper, a)).getOwnedStrand().getPoints();
            Vector3d middle = points.get(points.size() / 2);
            pig[0] = EntityType.PIG.create(helper.getLevel());
            pig[0].setNoAi(true);
            pig[0].setNoGravity(true);
            pig[0].moveTo(middle.x, middle.y - 0.4D, middle.z);
            helper.getLevel().addFreshEntity(pig[0]);
        });
        helper.onEachTick(() -> {
            if (helper.getTick() > SETTLE) {
                sink.getControllerBE().setEnergy(0);
                feed(helper, a).receiveEnergy(1000, false);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(pig[0] != null, "pig not placed yet");
            helper.assertTrue(pig[0].getHealth() < pig[0].getMaxHealth(), "pig untouched at "
                    + pig[0].position());
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void anInsulatedSteelCableCarriesPower(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        AccumulatorBlockEntity sink = bank(helper, b.relative(along));
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b, SplittheAtom.INSULATED_STEEL_CABLE.get());
        helper.runAfterDelay(SETTLE, () -> {
            helper.assertTrue(SteelCableLinks.kind(SteelCableLinks.holder(at(helper, a))) == SteelCableLinks.INSULATED,
                    "the cable is insulated");
            AccumulatorBlockEntity bank = sink.getControllerBE();
            bank.setEnergy(bank.capacity() - ROOM);
            helper.assertTrue(feed(helper, a).receiveEnergy(500, false) == 500, "sent");
            int gained = bank.energy() - (bank.capacity() - ROOM);
            helper.assertTrue(gained == 500, "arrived " + gained);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 120)
    public static void aLiveInsulatedSteelCableLeavesAMobAlone(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        AccumulatorBlockEntity sink = bank(helper, b.relative(along));
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b, SplittheAtom.INSULATED_STEEL_CABLE.get());
        Pig[] pig = new Pig[1];
        helper.runAfterDelay(SETTLE, () -> {
            List<Vector3d> points = SteelCableLinks.holder(at(helper, a)).getOwnedStrand().getPoints();
            Vector3d middle = points.get(points.size() / 2);
            pig[0] = EntityType.PIG.create(helper.getLevel());
            pig[0].setNoAi(true);
            pig[0].setNoGravity(true);
            pig[0].moveTo(middle.x, middle.y - 0.4D, middle.z);
            helper.getLevel().addFreshEntity(pig[0]);
        });
        helper.onEachTick(() -> {
            if (helper.getTick() > SETTLE) {
                sink.getControllerBE().setEnergy(0);
                feed(helper, a).receiveEnergy(1000, false);
            }
        });
        helper.runAfterDelay(SETTLE + 60, () -> {
            helper.assertTrue(at(helper, a).recentFlow(), "the insulated cable is live");
            helper.assertTrue(pig[0].getHealth() == pig[0].getMaxHealth(), "an insulated cable hurt the pig");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aDeadSteelCableLeavesAMobAlone(GameTestHelper helper) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b);
        Pig[] pig = new Pig[1];
        helper.runAfterDelay(SETTLE, () -> {
            List<Vector3d> points = SteelCableLinks.holder(at(helper, a)).getOwnedStrand().getPoints();
            Vector3d middle = points.get(points.size() / 2);
            pig[0] = EntityType.PIG.create(helper.getLevel());
            pig[0].setNoAi(true);
            pig[0].setNoGravity(true);
            pig[0].moveTo(middle.x, middle.y - 0.4D, middle.z);
            helper.getLevel().addFreshEntity(pig[0]);
        });
        helper.runAfterDelay(SETTLE + 40, () -> {
            helper.assertTrue(pig[0].getHealth() == pig[0].getMaxHealth(), "a dead cable hurt the pig");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void breakingAConnectorDropsTheSteelCable(GameTestHelper helper) {
        breakAndDrop(helper, SplittheAtom.STEEL_CABLE.get());
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void breakingAConnectorDropsTheInsulatedSteelCable(GameTestHelper helper) {
        breakAndDrop(helper, SplittheAtom.INSULATED_STEEL_CABLE.get());
    }

    private static void breakAndDrop(GameTestHelper helper, Item cable) {
        if (!SteelCables.LOADED) {
            helper.succeed();
            return;
        }
        Direction along = along(helper);
        BlockPos a = abs(helper, 2, 8, 8);
        BlockPos b = abs(helper, 9, 8, 8);
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        link(helper, a, b, cable);
        helper.runAfterDelay(SETTLE, () -> {
            helper.getLevel().setBlock(b, Blocks.AIR.defaultBlockState(), 3);
        });
        helper.runAfterDelay(SETTLE + 5, () -> {
            AABB around = new AABB(a).inflate(12.0D);
            boolean dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).stream()
                    .anyMatch(item -> item.getItem().is(cable));
            helper.assertTrue(dropped, "no " + cable + " dropped");
            helper.assertTrue(!SteelCableLinks.holder((SmartBlockEntity) helper.getLevel().getBlockEntity(a))
                    .isAttached(), "a still holds a cable");
            helper.succeed();
        });
    }
}
