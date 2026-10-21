package net.multyfora.sta;

import com.mojang.brigadier.CommandDispatcher;

import net.multyfora.sta.cherenkov.CherenkovCommands;
import net.multyfora.sta.heat.HeatCommands;
import net.multyfora.sta.nuke.NukeCommands;
import net.multyfora.sta.pipe.PipeCommands;
import net.multyfora.sta.tank.TankCommands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class StaCommands {

    private StaCommands() {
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
                .then(TurbinePlantCommands.plantNode())
                .then(UraniumFactoryCommands.factoryNode())
                .then(CherenkovCommands.cherenkovNode())
                .then(NukeCommands.nukeNode()));
    }
}
