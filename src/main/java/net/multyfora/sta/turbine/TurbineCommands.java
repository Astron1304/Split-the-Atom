package net.multyfora.sta.turbine;

import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class TurbineCommands {

    private TurbineCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> turbineNode() {
        LiteralArgumentBuilder<CommandSourceStack> build = Commands.literal("build");
        for (Map.Entry<String, TurbineSize> preset : TurbineSize.PRESETS.entrySet()) {
            build.then(Commands.literal(preset.getKey()).executes(context -> build(context, preset.getValue())));
        }
        return Commands.literal("turbine").then(build);
    }

    private static int build(CommandContext<CommandSourceStack> context, TurbineSize size) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("commands.sta.plant.players_only"));
            return 0;
        }
        Direction flow = player.getDirection();
        BlockPos chest = player.blockPosition().relative(flow, 3).relative(flow.getClockWise(), 4).above(3);
        TurbineSteamChestBlockEntity built = place(player.serverLevel(), chest, flow, size);
        if (built == null || !built.isAssembled()) {
            TurbineStructure.Survey survey = TurbineStructure.survey(player.serverLevel(), chest.relative(flow));
            context.getSource().sendFailure(survey.problem() == null ? Component.literal("?") : survey.problem());
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("sta.turbine.encased", size.hpStages(),
                size.lpStages(), size.vaned(), size.stages()).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    @Nullable
    public static TurbineSteamChestBlockEntity place(ServerLevel level, BlockPos chest, Direction flow, TurbineSize size) {
        List<TurbinePart> parts = size.parts();
        for (int i = 1; i < parts.size() - 1; i++) {
            Block block = switch (parts.get(i)) {
                case HP_VANES -> SplittheAtom.TURBINE_HP_VANES.get();
                case HP_ROTOR -> SplittheAtom.TURBINE_HP_STAGE.get();
                case LP_VANES -> SplittheAtom.TURBINE_LP_VANES.get();
                default -> SplittheAtom.TURBINE_LP_STAGE.get();
            };
            BlockState state = block.defaultBlockState().setValue(TurbinePartBlock.FACING, flow);
            level.setBlock(chest.relative(flow, i), state, Block.UPDATE_ALL);
        }
        TurbineStructure.encase(level, chest.relative(flow), ItemStack.EMPTY, true);
        return level.getBlockEntity(chest) instanceof TurbineSteamChestBlockEntity controller ? controller : null;
    }
}
