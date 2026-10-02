package net.multyfora.sta.tank;

import java.util.Locale;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class TankCommands {

    private static final double REACH = 64.0D;
    private static final int FILL_MBT = 1000;

    private TankCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> tankNode() {
        return Commands.literal("tank")
                .then(Commands.literal("give")
                        .executes(context -> give(context, HeatTuning.AMBIENT_PRESSURE))
                        .then(Commands.argument("kpa", DoubleArgumentType.doubleArg(0.0D, 100_000.0D))
                                .executes(context -> give(context,
                                        DoubleArgumentType.getDouble(context, "kpa")))))
                .then(Commands.literal("pressure")
                        .then(Commands.argument("kpa", DoubleArgumentType.doubleArg(0.0D, 100_000.0D))
                                .executes(context -> setPressure(context,
                                        DoubleArgumentType.getDouble(context, "kpa")))))
                .then(Commands.literal("temperature")
                        .then(Commands.argument("kelvin", DoubleArgumentType.doubleArg(0.0D, 100_000.0D))
                                .executes(context -> setTemperature(context,
                                        DoubleArgumentType.getDouble(context, "kelvin")))))
                .then(Commands.literal("fill")
                        .executes(context -> fill(context)))
                .then(Commands.literal("steam")
                        .then(Commands.argument("mbt", DoubleArgumentType.doubleArg(0.0D, 1_000_000.0D))
                                .executes(context -> setSteam(context,
                                        (int) DoubleArgumentType.getDouble(context, "mbt")))))
                .then(Commands.literal("vent")
                        .executes(context -> vent(context)))
                .then(Commands.literal("info")
                        .executes(context -> info(context)))
                .build();
    }

    private static int give(CommandContext<CommandSourceStack> context, double kpa) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ItemStack stack = new ItemStack(SplittheAtom.REINFORCED_TANK_ITEM.get());
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }

        BlockPos placed = findTank(player);
        if (placed == null) {
            context.getSource().sendSuccess(() -> Component.translatable("commands.sta.tank.given"), false);
            return 1;
        }

        ReinforcedTankBlockEntity tank = at(player, placed);
        if (tank != null) {
            tank.setPressure(kpa);
            if (tank.isRemoved()) {
                context.getSource().sendSuccess(
                        () -> Component.translatable("commands.sta.tank.burst", number(kpa)), false);
                return 1;
            }
        }
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.tank.given_at", pressure(tank, kpa)), false);
        return 1;
    }

    private static int setPressure(CommandContext<CommandSourceStack> context, double kpa) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        tank.setPressure(kpa);
        if (tank.isRemoved()) {
            context.getSource().sendSuccess(
                    () -> Component.translatable("commands.sta.tank.burst", number(kpa)), false);
            return 1;
        }
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.tank.pressure_set", pressure(tank, kpa)), false);
        return 1;
    }

    private static int setTemperature(CommandContext<CommandSourceStack> context, double kelvin) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        tank.setTemperature(kelvin);
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.tank.temperature_set", temperature(tank, kelvin)), false);
        return 1;
    }

    private static int fill(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        int room = tank.getVesselTank().getSpace();
        if (room <= 0) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.full"));
            return 0;
        }

        int amount = Math.min(FILL_MBT, room);
        int taken = tank.fillWithAmbientWater(amount);
        if (taken <= 0) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.full"));
            return 0;
        }
        player.serverLevel().playSound(null, tank.getBlockPos(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F,
                1.2F);
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.tank.filled", taken,
                        temperature(tank, tank.getTemperature())),
                false);
        return 1;
    }

    private static int setSteam(CommandContext<CommandSourceStack> context, int amount) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        ReinforcedFluidTank inventory = tank.vesselInventory();
        if (inventory == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        int held = Math.min(amount, inventory.getFluidAmount());
        int moved = inventory.vaporise(held);
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.sta.tank.steam_set", moved, tank.getSteamAmount()), false);
        return 1;
    }

    private static int vent(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        ReinforcedFluidTank inventory = tank.vesselInventory();
        if (inventory == null || !inventory.hasSteam()) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_steam"));
            return 0;
        }

        int vented = inventory.getSteamAmount();
        inventory.clearSteam();
        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.tank.vented", vented), false);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.players_only"));
            return 0;
        }

        ReinforcedTankBlockEntity tank = lookedAt(player);
        if (tank == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.tank.no_tank"));
            return 0;
        }

        context.getSource().sendSuccess(() -> Component.translatable("commands.sta.tank.info",
                number(tank.getPressure()), number(tank.getTemperature()),
                number(tank.getTemperature() - WaterPhysics.ZERO_CELSIUS), number(tank.getBoilingPoint()),
                number(tank.getBoilingPoint() - WaterPhysics.ZERO_CELSIUS),
                tank.getVesselTank().getFluidAmount(), tank.getSteamAmount(),
                tank.getVesselTank().getCapacity()), false);
        context.getSource().sendSuccess(() -> Component.translatable(statusKey(tank),
                number(tank.getTemperature() - WaterPhysics.ZERO_CELSIUS),
                number(tank.getBoilingPoint() - WaterPhysics.ZERO_CELSIUS)), false);
        return 1;
    }

    private static String statusKey(ReinforcedTankBlockEntity tank) {
        if (tank.isBoiling()) {
            return "commands.sta.tank.status_boiling";
        }
        if (tank.isCondensing()) {
            return "commands.sta.tank.status_condensing";
        }
        if (!tank.getVesselTank().isEmpty()) {
            return "commands.sta.tank.status_held";
        }
        return tank.hasSteam() ? "commands.sta.tank.status_vented" : "commands.sta.tank.status_empty";
    }

    private static ReinforcedTankBlockEntity lookedAt(ServerPlayer player) {
        return at(player, findTank(player));
    }

    private static ReinforcedTankBlockEntity at(ServerPlayer player, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ReinforcedTankBlock)) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }

    private static BlockPos findTank(ServerPlayer player) {
        if (!(player.pick(REACH, 0.0F, true) instanceof BlockHitResult hit)) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        if (player.serverLevel().getBlockState(pos).getBlock() instanceof ReinforcedTankBlock) {
            return pos;
        }
        BlockPos front = pos.relative(hit.getDirection());
        return player.serverLevel().getBlockState(front).getBlock() instanceof ReinforcedTankBlock ? front : null;
    }

    private static String pressure(ReinforcedTankBlockEntity tank, double requested) {
        if (tank == null) {
            return number(requested) + " kPa";
        }
        return number(tank.getPressure()) + " kPa, boils at "
                + number(tank.getBoilingPoint() - WaterPhysics.ZERO_CELSIUS) + " C";
    }

    private static String temperature(ReinforcedTankBlockEntity tank, double requested) {
        if (tank == null) {
            return kelvin(requested);
        }
        return kelvin(tank.getTemperature()) + " (" + number(tank.getTemperature() - WaterPhysics.ZERO_CELSIUS)
                + " C)";
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String kelvin(double value) {
        return number(value) + " K";
    }
}
