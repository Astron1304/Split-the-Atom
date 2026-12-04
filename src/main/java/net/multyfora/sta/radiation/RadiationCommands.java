package net.multyfora.sta.radiation;

import java.util.Locale;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class RadiationCommands {

    private RadiationCommands() {
    }

    public static LiteralCommandNode<CommandSourceStack> radiationNode() {
        LiteralArgumentBuilder<CommandSourceStack> treat = Commands.literal("treat");
        for (TreatmentItem.Kind kind : TreatmentItem.Kind.values()) {
            treat.then(Commands.literal(kind.key().toLowerCase(Locale.ROOT)).executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                TreatmentItem.apply(RadiationRegistry.data(player), kind);
                return 1;
            }));
        }
        return Commands.literal("radiation")
                .then(Commands.literal("status")
                        .executes(context -> status(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> status(context, EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("rate")
                        .executes(context -> rate(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> rate(context, EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("dose")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("gray", DoubleArgumentType.doubleArg(0.0D, 1000.0D))
                                        .executes(RadiationCommands::dose))))
                .then(Commands.literal("advance")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("days", DoubleArgumentType.doubleArg(0.0D, 400.0D))
                                        .executes(RadiationCommands::advance))))
                .then(Commands.literal("reset")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(RadiationCommands::reset)))
                .then(Commands.literal("contaminate")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("external", DoubleArgumentType.doubleArg(0.0D, 200.0D))
                                        .then(Commands.argument("internal", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                                .executes(RadiationCommands::contaminate)))))
                .then(treat)
                .then(Commands.literal("field")
                        .executes(context -> field(context, 8, 60, 1.0D))
                        .then(Commands.literal("off").executes(RadiationCommands::fieldOff))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 32))
                                .executes(context -> field(context, IntegerArgumentType.getInteger(context, "radius"),
                                        60, 1.0D))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 3600))
                                        .executes(context -> field(context,
                                                IntegerArgumentType.getInteger(context, "radius"),
                                                IntegerArgumentType.getInteger(context, "seconds"), 1.0D))
                                        .then(Commands.argument("microGrayPerHour",
                                                        DoubleArgumentType.doubleArg(0.0D, 1.0E9D))
                                                .executes(context -> field(context,
                                                        IntegerArgumentType.getInteger(context, "radius"),
                                                        IntegerArgumentType.getInteger(context, "seconds"),
                                                        DoubleArgumentType.getDouble(context, "microGrayPerHour")))))))
                .then(Commands.literal("fallout")
                        .then(Commands.literal("add")
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .then(Commands.argument("power", DoubleArgumentType.doubleArg(0.01D, 10000.0D))
                                                .executes(RadiationCommands::falloutAdd))))
                        .then(Commands.literal("probe")
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(RadiationCommands::falloutProbe)))
                        .then(Commands.literal("list").executes(RadiationCommands::falloutList))
                        .then(Commands.literal("clear").executes(RadiationCommands::falloutClear)))
                .build();
    }

    private static int field(CommandContext<CommandSourceStack> context, int radius, int seconds,
            double microGrayPerHour) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        return RadiationFieldView.start(player, radius, seconds, Math.max(microGrayPerHour, 0.01D) * 1.0E-6D);
    }

    private static int fieldOff(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean stopped = RadiationFieldView.stop(context.getSource().getPlayerOrException());
        context.getSource().sendSuccess(() -> Component.translatable(stopped
                ? "commands.sta.radiation.field.stopped" : "commands.sta.radiation.field.none"), false);
        return stopped ? 1 : 0;
    }

    private static int status(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        PlayerRadiation data = RadiationRegistry.data(player);
        for (Component line : RadiationReports.status(player, data)) {
            context.getSource().sendSuccess(() -> line, false);
        }
        return 1;
    }

    private static int rate(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        ExposureReading reading = RadiationExposure.measure(player);
        String text = String.format(Locale.ROOT,
                "fallout %s (outdoor %s, shielding x%.4f), sources %s, carried %s, neighbours %s, skin %s",
                RadiationFormat.rate(reading.fallout), RadiationFormat.rate(reading.falloutOutdoor), reading.shine,
                RadiationFormat.rate(reading.world), RadiationFormat.rate(reading.carried),
                RadiationFormat.rate(reading.neighbours), RadiationFormat.rate(reading.skin));
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return (int) Math.min(Integer.MAX_VALUE, Math.round((reading.body() + reading.skin) * 1.0E6D));
    }

    private static int dose(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        double gray = DoubleArgumentType.getDouble(context, "gray");
        RadiationRegistry.data(player).addAcuteDose(gray);
        RadiationProcessor.process(player, 1L);
        context.getSource().sendSuccess(() -> Component.literal("Gave " + RadiationFormat.dose(gray)), true);
        return 1;
    }

    private static int advance(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        double days = DoubleArgumentType.getDouble(context, "days");
        RadiationProcessor.advance(player, days);
        context.getSource().sendSuccess(() -> Component.literal("Advanced " + RadiationFormat.amount(days)
                + " biological days"), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        RadiationRegistry.data(player).reset();
        RadiationSymptoms.clearModifiers(player);
        context.getSource().sendSuccess(() -> Component.literal("Radiation state cleared"), true);
        return 1;
    }

    private static int contaminate(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        PlayerRadiation data = RadiationRegistry.data(player);
        data.external += DoubleArgumentType.getDouble(context, "external");
        data.internal += DoubleArgumentType.getDouble(context, "internal");
        return 1;
    }

    private static int falloutAdd(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        Vec3 pos = Vec3Argument.getVec3(context, "pos");
        double power = DoubleArgumentType.getDouble(context, "power");
        FalloutPlume plume = Fallout.depositBurst(level, pos, power, pos.y);
        if (plume == null) {
            source.sendFailure(Component.literal("Fallout is disabled"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Laid fallout for " + RadiationFormat.amount(power)
                + " kt reaching " + Math.round(plume.reach()) + " blocks"), true);
        return 1;
    }

    private static int falloutProbe(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Vec3 pos = Vec3Argument.getVec3(context, "pos");
        double rate = FalloutSavedData.get(source.getLevel()).rateAt(source.getLevel(), pos);
        source.sendSuccess(() -> Component.literal("Open ground there reads " + RadiationFormat.rate(rate)), false);
        return (int) Math.min(Integer.MAX_VALUE, Math.round(rate * 1000.0D));
    }

    private static int falloutList(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        FalloutSavedData data = FalloutSavedData.get(level);
        for (FalloutPlume plume : data.plumes()) {
            String line = String.format(Locale.ROOT, "(%.0f, %.0f) reach %.0f, now at most %s", plume.x(), plume.z(),
                    plume.reach(), RadiationFormat.rate(plume.peakRate(level.getGameTime())));
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return data.plumes().size();
    }

    private static int falloutClear(CommandContext<CommandSourceStack> context) {
        int cleared = FalloutSavedData.get(context.getSource().getLevel()).clear();
        context.getSource().sendSuccess(() -> Component.literal("Cleared " + cleared + " fallout plume(s)"), true);
        return cleared;
    }
}
