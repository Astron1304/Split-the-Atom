package net.multyfora.sta.reactor;

import java.util.Locale;

import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;
import net.multyfora.sta.vat.VatCommands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class ReactorCommands {

    private static final int PANEL_WIDTH = 8;
    private static final int PANEL_HEIGHT = 5;

    private interface Fault {
        int apply(CommandContext<CommandSourceStack> context, ServerLevel level, SteelVatBlockEntity vat);
    }

    private ReactorCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> reactorNode() {
        LiteralArgumentBuilder<CommandSourceStack> scenario = Commands.literal("scenario");
        for (ReactorScenarios.Scenario value : ReactorScenarios.Scenario.values()) {
            scenario.then(Commands.literal(value.id()).executes(context -> scenario(context, value, false))
                    .then(Commands.literal("hold").executes(context -> scenario(context, value, true))));
        }
        scenario.then(Commands.literal("go").executes(ReactorCommands::go));
        LiteralArgumentBuilder<CommandSourceStack> fault = Commands.literal("fault")
                .then(fault("rod_ejection", (context, level, vat) -> report(context, "rod_ejection",
                        ReactorFaults.ejectRods(level, vat))))
                .then(fault("scram", (context, level, vat) -> report(context, "scram",
                        ReactorFaults.scram(level, vat))))
                .then(fault("blackout", (context, level, vat) -> {
                    ReactorFaults.scram(level, vat);
                    return report(context, "blackout", ReactorFaults.cutPower(level, vat.getBlockPos()));
                }))
                .then(fault("restore_power", (context, level, vat) -> report(context, "restore_power",
                        ReactorFaults.restorePower(level))))
                .then(fault("stuck_relief", (context, level, vat) -> {
                    vat.setReliefFault(SteelVatBlockEntity.ReliefFault.STUCK_OPEN);
                    return report(context, "stuck_relief", 1);
                }))
                .then(fault("relief_fail_shut", (context, level, vat) -> {
                    vat.setReliefFault(SteelVatBlockEntity.ReliefFault.FAILED_SHUT);
                    return report(context, "relief_fail_shut", 1);
                }))
                .then(breakNode())
                .then(Commands.literal("hydrogen")
                        .then(Commands.argument("moles", DoubleArgumentType.doubleArg(1.0D, 1.0E6D))
                                .executes(context -> run(context, null, (ctx, level, vat) -> {
                                    double moles = DoubleArgumentType.getDouble(ctx, "moles");
                                    HydrogenClouds.release(level, vat.getVentPos(), moles);
                                    return report(ctx, "hydrogen", (int) Math.round(moles));
                                }))))
                .then(fault("ignite", (context, level, vat) -> {
                    BlockPos at = context.getSource().getPlayer() != null
                            ? context.getSource().getPlayer().blockPosition().above() : vat.getVentPos();
                    boolean lit = ReactorFaults.ignite(level, at) || ReactorFaults.ignite(level, vat.getVentPos());
                    return report(context, lit ? "ignite" : "ignite_none", lit ? 1 : 0);
                }))
                .then(fault("repair", (context, level, vat) -> {
                    ReactorFaults.repair(level, vat);
                    return report(context, "repair", 1);
                }));
        return Commands.literal("reactor")
                .then(scenario)
                .then(fault)
                .then(Commands.literal("status")
                        .executes(context -> status(context, null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> status(context, BlockPosArgument.getLoadedBlockPos(context, "pos")))))
                .then(Commands.literal("panel").executes(ReactorCommands::panel))
                .build();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> fault(String name, Fault fault) {
        return Commands.literal(name)
                .executes(context -> run(context, null, fault))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(context -> run(context, BlockPosArgument.getLoadedBlockPos(context, "pos"), fault)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> breakNode() {
        Fault fault = (context, level, vat) -> {
            double flow = flowArgument(context);
            vat.setBreakFlow(flow);
            return report(context, flow > 0.0D ? "break" : "break_closed", (int) Math.round(flow));
        };
        return Commands.literal("break")
                .executes(context -> run(context, null, fault))
                .then(Commands.argument("flow", DoubleArgumentType.doubleArg(0.0D, 4000.0D))
                        .executes(context -> run(context, null, fault))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> run(context, BlockPosArgument.getLoadedBlockPos(context, "pos"),
                                        fault))));
    }

    private static double flowArgument(CommandContext<CommandSourceStack> context) {
        try {
            return DoubleArgumentType.getDouble(context, "flow");
        } catch (IllegalArgumentException e) {
            return ReactorFaults.DEFAULT_BREAK_FLOW;
        }
    }

    private static int run(CommandContext<CommandSourceStack> context, @Nullable BlockPos pos, Fault fault) {
        CommandSourceStack source = context.getSource();
        SteelVatBlockEntity vat = VatCommands.target(source, pos);
        if (vat == null || vat.getShape() == null) {
            source.sendFailure(Component.translatable("commands.sta.vat.no_vat"));
            return 0;
        }
        return fault.apply(context, source.getLevel(), vat);
    }

    private static int report(CommandContext<CommandSourceStack> context, String key, int count) {
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.reactor.fault." + key, count),
                true);
        return Math.max(1, count);
    }

    private static int go(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        int released = ReactorScenarios.release(player.serverLevel(), player.getUUID());
        if (released == 0) {
            context.getSource().sendFailure(Component.translatable("commands.sta.reactor.scenario.none_held"));
            return 0;
        }
        return released;
    }

    private static int scenario(CommandContext<CommandSourceStack> context, ReactorScenarios.Scenario scenario,
            boolean hold) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        ReactorScenarios.start(player.serverLevel(), player, scenario, hold);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> context, @Nullable BlockPos pos) {
        CommandSourceStack source = context.getSource();
        SteelVatBlockEntity vat = VatCommands.target(source, pos);
        if (vat == null || vat.getShape() == null) {
            source.sendFailure(Component.translatable("commands.sta.vat.no_vat"));
            return 0;
        }
        String line = ReactorFaults.status(vat) + "; "
                + ReactorFaults.air(source.getLevel(), vat.getVentPos());
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    private static int panel(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        SteelVatBlockEntity vat = VatCommands.target(source, null);
        if (vat == null || vat.getShape() == null) {
            source.sendFailure(Component.translatable("commands.sta.vat.no_vat"));
            return 0;
        }
        ServerLevel level = source.getLevel();
        SteelVatStructure.Shape shape = vat.getShape();
        BlockPos centre = shape.center();
        int dx = player.getBlockX() - centre.getX();
        int dz = player.getBlockZ() - centre.getZ();
        Direction side = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? Direction.EAST : Direction.WEST)
                : (dz >= 0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos link = null;
        for (int y = 1; y < shape.height() && link == null; y++) {
            BlockPos candidate = centre.above(y).relative(side, shape.radius() + 2);
            if (level.getBlockState(candidate).isAir()) {
                link = candidate;
            }
        }
        if (link == null) {
            source.sendFailure(Component.translatable("commands.sta.reactor.panel.no_room"));
            return 0;
        }
        Direction facing = player.getDirection().getOpposite();
        Direction along = facing.getCounterClockWise();
        BlockPos corner = player.blockPosition().relative(player.getDirection(), 3)
                .relative(along.getOpposite(), PANEL_WIDTH / 2);
        for (int column = 0; column < PANEL_WIDTH; column++) {
            for (int row = 0; row < PANEL_HEIGHT; row++) {
                BlockPos cell = corner.relative(along, column).above(row);
                if (!level.getBlockState(cell).isAir() || !level.getBlockState(cell.relative(facing)).isAir()) {
                    source.sendFailure(Component.translatable("commands.sta.reactor.panel.no_room"));
                    return 0;
                }
            }
        }
        ReactorPanel.link(level, link, side);
        new ReactorPanel(level, corner, facing).reactor(link, 0).build(PANEL_WIDTH, PANEL_HEIGHT);
        String where = link.toShortString();
        source.sendSuccess(() -> Component.translatable("commands.sta.reactor.panel.built",
                String.format(Locale.ROOT, "%s", where)), true);
        return 1;
    }
}
