package net.multyfora.sta.vat;

import javax.annotation.Nullable;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.multyfora.sta.cherenkov.CherenkovEffects;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class VatCommands {

    private static final double REACH = 128.0D;

    private VatCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> vatNode() {
        return Commands.literal("vat")
                .then(Commands.literal("fill")
                        .then(Commands.argument("percent", FloatArgumentType.floatArg(0.0F, 100.0F))
                                .executes(context -> fill(context, null))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(context -> fill(context,
                                                BlockPosArgument.getLoadedBlockPos(context, "pos"))))))
                .build();
    }

    private static int fill(CommandContext<CommandSourceStack> context, @Nullable BlockPos pos) {
        CommandSourceStack source = context.getSource();
        SteelVatBlockEntity vat = target(source, pos);
        if (vat == null) {
            source.sendFailure(Component.translatable("commands.sta.vat.no_vat"));
            return 0;
        }
        float percent = FloatArgumentType.getFloat(context, "percent");
        int amount = vat.fillWithWater(percent / 100.0F);
        source.getLevel().playSound(null, vat.getBlockPos().above(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS,
                1.0F, 0.8F);
        String shown = String.format(java.util.Locale.ROOT, "%.1f", percent);
        source.sendSuccess(() -> Component.translatable("commands.sta.vat.filled", shown, amount), true);
        return amount;
    }

    @Nullable
    public static SteelVatBlockEntity target(CommandSourceStack source, @Nullable BlockPos pos) {
        ServerLevel level = source.getLevel();
        if (pos != null) {
            return resolve(level, pos);
        }
        ServerPlayer player = source.getPlayer();
        if (player != null) {
            HitResult hit = player.pick(REACH, 0.0F, false);
            if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
                SteelVatBlockEntity vat = resolve(level, block.getBlockPos());
                if (vat != null) {
                    return vat;
                }
            }
        }
        return resolve(level, BlockPos.containing(source.getPosition()));
    }

    @Nullable
    private static SteelVatBlockEntity resolve(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SteelVatBlockEntity part) {
            return part.getControllerBE();
        }
        return CherenkovEffects.findVessel(level, Vec3.atCenterOf(pos));
    }
}
