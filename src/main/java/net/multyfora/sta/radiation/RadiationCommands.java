package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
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
                .then(Commands.literal("mob")
                        .then(Commands.literal("status")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(RadiationCommands::mobStatus)))
                        .then(Commands.literal("dose")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.argument("gray", DoubleArgumentType.doubleArg(0.0D, 1000.0D))
                                                .executes(RadiationCommands::mobDose))))
                        .then(Commands.literal("advance")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .then(Commands.argument("days", DoubleArgumentType.doubleArg(0.0D, 400.0D))
                                                .executes(RadiationCommands::mobAdvance))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(RadiationCommands::mobReset))))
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

    private static List<Mob> mobs(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        List<Mob> mobs = new ArrayList<>();
        for (Entity entity : EntityArgument.getEntities(context, "targets")) {
            if (entity instanceof Mob mob) {
                mobs.add(mob);
            }
        }
        return mobs;
    }

    private static int mobStatus(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(context, "target");
        if (!(entity instanceof Mob mob)) {
            context.getSource().sendFailure(Component.literal("Not a mob"));
            return 0;
        }
        String name = mob.getType().getDescription().getString();
        if (MobRadiationProcessor.exempt(mob)) {
            context.getSource().sendSuccess(() -> Component.literal(name + " is immune to radiation"), false);
            return 0;
        }
        if (!MobRadiationProcessor.tracked(mob)) {
            context.getSource().sendSuccess(() -> Component.literal(name + " has never been exposed"), false);
            return 1;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        Physiology body = data.body;
        String exposure = String.format(Locale.ROOT, "%s: lifetime %s, rate %s, internal %s, sensitivity x%.2f, %s",
                name, RadiationFormat.dose(data.lifetime), RadiationFormat.rate(data.doseRate),
                RadiationFormat.amount(data.internal), body.sensitivity,
                MobRadiationProcessor.sterile(mob) ? "sterile" : "fertile");
        String organs = String.format(Locale.ROOT,
                "marrow %.0f%%, neutrophils %.0f%%, platelets %.0f%%, gut %.0f%%, skin %.0f%%, failure %.0f%%",
                body.stem * 100.0D, body.neutrophils * 100.0D, body.platelets * 100.0D, body.mucosa * 100.0D,
                body.epidermis * 100.0D, body.failure * 100.0D);
        context.getSource().sendSuccess(() -> Component.literal(exposure), false);
        context.getSource().sendSuccess(() -> Component.literal(organs), false);
        return 1;
    }

    private static int mobDose(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        double gray = DoubleArgumentType.getDouble(context, "gray");
        int count = 0;
        for (Mob mob : mobs(context)) {
            if (!MobRadiationProcessor.exempt(mob)) {
                MobRadiationProcessor.dose(mob, gray);
                MobRadiationProcessor.advance(mob, 1.0D / 1440.0D, false);
                count++;
            }
        }
        int dosed = count;
        context.getSource().sendSuccess(() -> Component.literal("Gave " + RadiationFormat.dose(gray) + " to "
                + dosed + " mob(s)"), true);
        return dosed;
    }

    private static int mobAdvance(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        double days = DoubleArgumentType.getDouble(context, "days");
        int count = 0;
        for (Mob mob : mobs(context)) {
            if (!MobRadiationProcessor.exempt(mob)) {
                MobRadiationProcessor.advance(mob, days, true);
                count++;
            }
        }
        int advanced = count;
        context.getSource().sendSuccess(() -> Component.literal("Advanced " + advanced + " mob(s) by "
                + RadiationFormat.amount(days) + " biological days"), true);
        return advanced;
    }

    private static int mobReset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        List<Mob> mobs = mobs(context);
        for (Mob mob : mobs) {
            MobRadiationProcessor.reset(mob);
        }
        context.getSource().sendSuccess(() -> Component.literal("Cleared radiation from " + mobs.size()
                + " mob(s)"), true);
        return mobs.size();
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
