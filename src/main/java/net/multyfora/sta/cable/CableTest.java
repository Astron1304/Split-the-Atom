package net.multyfora.sta.cable;

import java.util.List;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.accumulator.AccumulatorBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class CableTest {

    private static final String PLOT = "empty16x32x16";
    private static final int ROOM = 20000;
    private static final int SETTLE = 6;

    private static BlockPos abs(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    private static Direction towards(BlockPos from, BlockPos to) {
        return Direction.fromDelta(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
    }

    private static void run(GameTestHelper helper, Block block, BlockPos... path) {
        ServerLevel level = helper.getLevel();
        for (int i = 1; i < path.length - 1; i++) {
            BlockState state = block.defaultBlockState()
                    .setValue(CableShape.SIDES.get(towards(path[i], path[i - 1])), true)
                    .setValue(CableShape.SIDES.get(towards(path[i], path[i + 1])), true);
            level.setBlock(path[i], state, 3);
        }
    }

    private static void line(GameTestHelper helper, Block block, BlockPos from, BlockPos to) {
        Direction step = towards(from, from.offset(Integer.signum(to.getX() - from.getX()),
                Integer.signum(to.getY() - from.getY()), Integer.signum(to.getZ() - from.getZ())));
        int length = from.distManhattan(to);
        BlockPos[] path = new BlockPos[length + 1];
        for (int i = 0; i <= length; i++) {
            path[i] = from.relative(step, i);
        }
        run(helper, block, path);
    }

    private static void connector(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.getLevel().setBlock(pos, SplittheAtom.CABLE_CONNECTOR.get().defaultBlockState()
                .setValue(CableConnectorBlock.FACING, facing), 3);
    }

    private static IEnergyStorage feed(GameTestHelper helper, BlockPos connector) {
        Direction facing = helper.getLevel().getBlockState(connector).getValue(CableConnectorBlock.FACING);
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, connector, facing);
    }

    private static Sink sink(GameTestHelper helper, BlockPos pos, int room) {
        helper.getLevel().setBlock(pos, SplittheAtom.ACCUMULATOR.get().defaultBlockState(), 3);
        return new Sink(helper, pos, room);
    }

    private record Sink(GameTestHelper helper, BlockPos pos, int room) {

        private AccumulatorBlockEntity bank() {
            return ((AccumulatorBlockEntity) helper.getLevel().getBlockEntity(pos)).getControllerBE();
        }

        void prepare() {
            bank().setEnergy(bank().capacity() - room);
        }

        void fill(int amount) {
            bank().setEnergy(amount);
        }

        int gained() {
            return bank().energy() - (bank().capacity() - room);
        }
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void aCableCarriesPowerBetweenTwoConnectors(GameTestHelper helper) {
        BlockPos a = abs(helper, 2, 2, 2);
        BlockPos b = abs(helper, 9, 2, 2);
        Direction along = towards(a, a.relative(towards(a, abs(helper, 3, 2, 2))));
        Sink sink = sink(helper, b.relative(along), ROOM);
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        line(helper, SplittheAtom.CABLE.get(), a, b);
        helper.runAfterDelay(SETTLE, () -> {
            sink.prepare();
            IEnergyStorage feed = feed(helper, a);
            helper.assertTrue(feed != null, "the connector takes FE on its flange");
            helper.assertTrue(feed.receiveEnergy(500, true) == 500, "simulated " + feed.receiveEnergy(500, true));
            helper.assertTrue(sink.gained() == 0, "a simulation moves nothing");
            helper.assertTrue(feed.receiveEnergy(500, false) == 500, "sent");
            helper.assertTrue(sink.gained() == 500, "arrived " + sink.gained());
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void aBrokenCableCarriesNothing(GameTestHelper helper) {
        BlockPos a = abs(helper, 2, 2, 2);
        BlockPos b = abs(helper, 9, 2, 2);
        Direction along = towards(a, abs(helper, 3, 2, 2));
        Sink sink = sink(helper, b.relative(along), ROOM);
        connector(helper, a, along.getOpposite());
        connector(helper, b, along);
        line(helper, SplittheAtom.INSULATED_CABLE.get(), a, b);
        helper.runAfterDelay(SETTLE, () -> {
            sink.prepare();
            helper.assertTrue(feed(helper, a).receiveEnergy(100, false) == 100, "whole cable");
            helper.getLevel().destroyBlock(a.relative(along, 3), false);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(feed(helper, a).receiveEnergy(100, false) == 0, "cut cable");
                helper.assertTrue(sink.gained() <= 100, "sink " + sink.gained());
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void aSplitterSharesEvenlyAndSpillsOver(GameTestHelper helper) {
        BlockPos hub = abs(helper, 6, 2, 6);
        BlockPos in = abs(helper, 2, 2, 6);
        Direction along = towards(in, abs(helper, 3, 2, 6));
        Direction left = along.getCounterClockWise();
        Direction right = along.getClockWise();
        helper.getLevel().setBlock(hub, SplittheAtom.CABLE_SPLITTER.get().defaultBlockState()
                .setValue(CableJunctionBlock.FACING, along.getOpposite()), 3);
        connector(helper, in, along.getOpposite());
        line(helper, SplittheAtom.CABLE.get(), in, hub);
        List<Direction> outs = List.of(along, left, right);
        Sink[] sinks = new Sink[3];
        for (int i = 0; i < 3; i++) {
            BlockPos end = hub.relative(outs.get(i), 3);
            connector(helper, end, outs.get(i));
            line(helper, SplittheAtom.CABLE.get(), hub, end);
            sinks[i] = sink(helper, end.relative(outs.get(i)), i == 0 ? 100 : ROOM);
        }
        helper.runAfterDelay(SETTLE, () -> {
            for (Sink each : sinks) {
                each.prepare();
            }
            int sent = feed(helper, in).receiveEnergy(900, false);
            helper.assertTrue(sent == 900, "sent " + sent);
            helper.assertTrue(sinks[0].gained() == 100, "small side " + sinks[0].gained());
            helper.assertTrue(sinks[1].gained() == 400, "left " + sinks[1].gained());
            helper.assertTrue(sinks[2].gained() == 400, "right " + sinks[2].gained());
            BlockPos out = hub.relative(left, 3);
            IEnergyStorage back = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, out, left);
            helper.assertTrue(back.receiveEnergy(100, false) == 0, "nothing flows back into a splitter");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void aMergerGathersThreeIntoOne(GameTestHelper helper) {
        BlockPos hub = abs(helper, 6, 2, 6);
        Direction along = towards(hub, abs(helper, 7, 2, 6));
        helper.getLevel().setBlock(hub, SplittheAtom.CABLE_MERGER.get().defaultBlockState()
                .setValue(CableJunctionBlock.FACING, along), 3);
        BlockPos out = hub.relative(along, 3);
        connector(helper, out, along);
        line(helper, SplittheAtom.CABLE.get(), hub, out);
        Sink sink = sink(helper, out.relative(along), ROOM);
        List<Direction> ins = List.of(along.getOpposite(), along.getClockWise(), along.getCounterClockWise());
        for (Direction side : ins) {
            BlockPos end = hub.relative(side, 3);
            connector(helper, end, side);
            line(helper, SplittheAtom.CABLE.get(), hub, end);
        }
        helper.runAfterDelay(SETTLE, () -> {
            sink.prepare();
            for (Direction side : ins) {
                IEnergyStorage feed = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                        hub.relative(side, 3), side);
                helper.assertTrue(feed.receiveEnergy(200, false) == 200, "in from " + side);
            }
            helper.assertTrue(sink.gained() == 600, "merged " + sink.gained());
            helper.assertTrue(feed(helper, out).receiveEnergy(100, false) == 0, "nothing flows back into a merger");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 60)
    public static void cablesJoinOnlyTwoNeighbours(GameTestHelper helper) {
        BlockPos a = abs(helper, 3, 2, 3);
        BlockPos end = abs(helper, 7, 2, 3);
        Direction along = towards(a, abs(helper, 4, 2, 3));
        line(helper, SplittheAtom.CABLE.get(), a.relative(along.getOpposite()), end.relative(along));
        BlockPos beside = a.relative(along, 2).relative(along.getClockWise());
        helper.getLevel().setBlock(beside, SplittheAtom.CABLE.get().defaultBlockState(), 3);
        CableShape.relay(helper.getLevel(), beside, along.getCounterClockWise());
        helper.runAfterDelay(2, () -> {
            BlockState middle = helper.getLevel().getBlockState(a.relative(along, 2));
            helper.assertTrue(CableShape.count(middle) == 2, "the run stays a run: " + middle);
            helper.assertTrue(CableShape.count(helper.getLevel().getBlockState(beside)) == 0, "no branch");
            BlockPos tip = end.relative(along);
            helper.getLevel().setBlock(tip, SplittheAtom.CABLE.get().defaultBlockState(), 3);
            CableShape.relay(helper.getLevel(), tip, along.getOpposite());
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(CableShape.connected(helper.getLevel().getBlockState(end), along),
                        "a free end takes the new piece");
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aLiveBareCableShocksAndAnInsulatedOneDoesNot(GameTestHelper helper) {
        BlockPos a = abs(helper, 2, 2, 2);
        BlockPos b = abs(helper, 9, 2, 2);
        BlockPos c = abs(helper, 2, 2, 8);
        BlockPos d = abs(helper, 9, 2, 8);
        Direction along = towards(a, abs(helper, 3, 2, 2));
        Sink[] sources = new Sink[2];
        int index = 0;
        for (BlockPos[] pair : new BlockPos[][] {{a, b}, {c, d}}) {
            sources[index++] = sink(helper, pair[0].relative(along.getOpposite()), ROOM);
            sink(helper, pair[1].relative(along), ROOM);
            connector(helper, pair[0], along.getOpposite());
            connector(helper, pair[1], along);
        }
        line(helper, SplittheAtom.CABLE.get(), a, b);
        line(helper, SplittheAtom.INSULATED_CABLE.get(), c, d);
        helper.runAfterDelay(SETTLE, () -> {
            for (Sink source : sources) {
                source.fill(15000);
            }
        });
        BlockPos bareSpot = a.relative(along, 3);
        BlockPos safeSpot = c.relative(along, 3);
        Pig shocked = EntityType.PIG.create(helper.getLevel());
        Pig safe = EntityType.PIG.create(helper.getLevel());
        shocked.setPos(bareSpot.getX() + 0.5D, bareSpot.getY() + 0.7D, bareSpot.getZ() + 0.5D);
        safe.setPos(safeSpot.getX() + 0.5D, safeSpot.getY() + 0.7D, safeSpot.getZ() + 0.5D);
        helper.getLevel().addFreshEntity(shocked);
        helper.getLevel().addFreshEntity(safe);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(shocked.getHealth() < shocked.getMaxHealth(), "bare cable hurts: " + shocked.getHealth());
            helper.assertTrue(safe.getHealth() == safe.getMaxHealth(), "insulated cable is safe: " + safe.getHealth());
            shocked.discard();
            safe.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aCableHoldsBackFlowingWater(GameTestHelper helper) {
        BlockPos cable = new BlockPos(4, 0, 4);
        helper.setBlock(cable, SplittheAtom.CABLE.get());
        helper.setBlock(cable.west(), Blocks.WATER);
        helper.runAfterDelay(60L, () -> {
            helper.assertBlockPresent(SplittheAtom.CABLE.get(), cable);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 40)
    public static void bracketsAndEveryCasingFitACable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        line(helper, SplittheAtom.CABLE.get(), abs(helper, 1, 2, 4), abs(helper, 12, 2, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos braced = abs(helper, 2, 2, 4);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(CableShape.straight(level.getBlockState(braced)), "the run is straight");
            use(level, player, braced, AllBlocks.METAL_BRACKET.asStack());
            helper.assertTrue(bracketed(level, braced), "a bracket goes on a straight cable");
            use(level, player, braced, new ItemStack(Items.KELP));
            helper.assertTrue(level.getBlockState(braced).is(SplittheAtom.INSULATED_CABLE.get()), "kelp wraps it");
            helper.assertTrue(bracketed(level, braced), "and the bracket stays on");
            for (int i = 0; i < SplittheAtom.ENCASED_CABLES.size(); i++) {
                EncasedCableBlock encased = SplittheAtom.ENCASED_CABLES.get(i).get();
                BlockPos pos = braced.relative(towards(abs(helper, 1, 2, 4), braced), i + 1);
                use(level, player, pos, new ItemStack(encased.getCasing()));
                helper.assertTrue(level.getBlockState(pos).is(encased),
                        "a cable takes " + BuiltInRegistries.BLOCK.getKey(encased.getCasing()));
            }
            use(level, player, braced, AllBlocks.ANDESITE_CASING.asStack());
            helper.assertTrue(level.getBlockState(braced).getBlock() instanceof EncasedCableBlock,
                    "a bracketed cable can be encased");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(braced).inflate(1.5D),
                    item -> item.getItem().is(AllBlocks.METAL_BRACKET.asItem())).size() == 1,
                    "and its bracket drops");
            helper.succeed();
        });
    }

    private static void use(ServerLevel level, Player player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        ItemInteractionResult result = level.getBlockState(pos).useItemOn(stack, level, player,
                InteractionHand.MAIN_HAND, hit);
        if (!result.consumesAction()) {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
    }

    private static boolean bracketed(ServerLevel level, BlockPos pos) {
        BracketedBlockEntityBehaviour behaviour = BlockEntityBehaviour.get(level, pos,
                BracketedBlockEntityBehaviour.TYPE);
        return behaviour != null && behaviour.isBracketPresent();
    }
}
