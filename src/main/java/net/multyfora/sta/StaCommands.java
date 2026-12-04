package net.multyfora.sta;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;

import net.multyfora.sta.cherenkov.CherenkovCommands;
import net.multyfora.sta.fuel.FuelRodCommands;
import net.multyfora.sta.vat.VatCommands;
import net.multyfora.sta.heat.HeatCommands;
import net.multyfora.sta.nuke.NukeCommands;
import net.multyfora.sta.pipe.PipeCommands;
import net.multyfora.sta.ponder.PonderExport;
import net.multyfora.sta.radiation.RadiationCommands;
import net.multyfora.sta.reactor.ReactorCommands;
import net.multyfora.sta.tank.TankCommands;
import net.multyfora.sta.tower.CoolingTowerDemo;
import net.multyfora.sta.tower.SteamEmitterCommands;
import net.multyfora.sta.turbine.TurbineCommands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class StaCommands {

    private StaCommands() {
    }

    private static int reactorPlant(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        ReactorPlantDemo.build(player.serverLevel(), player);
        return 1;
    }

    private static int bigReactorPlant(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        BigReactorPlantDemo.build(player.serverLevel(), player);
        return 1;
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sta")
                .requires(source -> source.hasPermission(2))
                .then(HeatCommands.heatNode())
                .then(HeatCommands.gogglesNode())
                .then(TankCommands.tankNode())
                .then(PipeCommands.pipeNode())
                .then(BurstDemoCommands.burstdemoNode())
                .then(SteamDemoCommands.steamdemoNode())
                .then(TurbineCommands.turbineNode())
                .then(Commands.literal("reactorplant").executes(StaCommands::reactorPlant))
                .then(Commands.literal("bigreactorplant").executes(StaCommands::bigReactorPlant))
                .then(CoolingTowerDemo.node())
                .then(SteamEmitterCommands.steamNode())
                .then(UraniumFactoryCommands.factoryNode())
                .then(CherenkovCommands.cherenkovNode())
                .then(VatCommands.vatNode())
                .then(ReactorCommands.reactorNode())
                .then(FuelRodCommands.fuelRodNode())
                .then(NukeCommands.nukeNode())
                .then(RadiationCommands.radiationNode())
                .then(PonderExport.node()));
    }
}
