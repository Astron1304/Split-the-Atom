package net.multyfora.sta.reactor.chernobyl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;

public final class ChernobylOptions {

    public enum Lid {
        AUTO, FLIP, THROW, NONE
    }

    private static final DynamicCommandExceptionType BAD = new DynamicCommandExceptionType(
            message -> Component.translatable("commands.sta.reactor.chernobyl.bad_option", message));

    private static final Map<String, String> HELP = new LinkedHashMap<>();

    static {
        HELP.put("preset", "quick|realistic|hollywood");
        HELP.put("delay", "seconds before AZ-5 (0)");
        HELP.put("surge", "seconds of power surge before the first blast (3)");
        HELP.put("gap", "seconds between the steam blast and the second blast (3)");
        HELP.put("steam", "first (steam) blast power, or auto");
        HELP.put("blast", "second blast power, or auto");
        HELP.put("lid", "auto|flip|throw|none");
        HELP.put("lift", "lid launch speed in m/s (24)");
        HELP.put("spin", "lid tumble in rad/s (1.6)");
        HELP.put("eject", "share of the fuel thrown out as corium, 0-1 (0.35)");
        HELP.put("chunks", "burning building debris thrown (24)");
        HELP.put("throw", "debris speed multiplier (1)");
        HELP.put("fire", "set fires where debris lands (true)");
        HELP.put("corium", "melt the fuel left in the vat (true)");
        HELP.put("smoke", "seconds the core burns and smokes, -1 = until stop (600)");
        HELP.put("beam", "ionised-air glow above the core (true)");
        HELP.put("beamheight", "beam height in blocks (90)");
        HELP.put("glow", "Cherenkov flash during the surge (true)");
        HELP.put("scram", "drive the control rods in at AZ-5 (true)");
        HELP.put("break", "the second blast breaks blocks (true)");
        HELP.put("fallout", "fallout release multiplier, 0 = none (1)");
        HELP.put("sound", "play the sequence sounds (true)");
        HELP.put("retake", "snapshot the area for /sta reactor chernobyl retake (true)");
    }

    public double delay = 0.0D;
    public double surge = 3.0D;
    public double gap = 3.0D;
    public double steam = Double.NaN;
    public double blast = Double.NaN;
    public double steamScale = 1.0D;
    public double blastScale = 1.0D;
    public Lid lid = Lid.AUTO;
    public double lift = 24.0D;
    public double spin = 1.6D;
    public double eject = 0.35D;
    public int chunks = 24;
    public double throwScale = 1.0D;
    public boolean fire = true;
    public boolean corium = true;
    public double smoke = 600.0D;
    public boolean beam = true;
    public double beamHeight = 90.0D;
    public boolean glow = true;
    public boolean scram = true;
    public boolean breakBlocks = true;
    public double fallout = 1.0D;
    public boolean sound = true;
    public boolean retake = true;

    public static Map<String, String> help() {
        return HELP;
    }

    public static ChernobylOptions parse(String input) throws CommandSyntaxException {
        ChernobylOptions options = new ChernobylOptions();
        String[] tokens = input.trim().isEmpty() ? new String[0] : input.trim().split("\\s+");
        for (String token : tokens) {
            if (token.toLowerCase(Locale.ROOT).startsWith("preset=")) {
                options.preset(token.substring(7).toLowerCase(Locale.ROOT));
            }
        }
        for (String token : tokens) {
            int eq = token.indexOf('=');
            if (eq <= 0 || eq == token.length() - 1) {
                throw BAD.create(token);
            }
            String key = token.substring(0, eq).toLowerCase(Locale.ROOT);
            String value = token.substring(eq + 1).toLowerCase(Locale.ROOT);
            if (!HELP.containsKey(key)) {
                throw BAD.create(token);
            }
            try {
                options.set(key, value);
            } catch (IllegalArgumentException e) {
                throw BAD.create(token);
            }
        }
        return options;
    }

    private void preset(String name) throws CommandSyntaxException {
        switch (name) {
            case "quick" -> {
                surge = 0.5D;
                gap = 1.0D;
            }
            case "realistic" -> {
                surge = 4.0D;
                gap = 3.0D;
                lift = 20.0D;
                chunks = 16;
            }
            case "hollywood" -> {
                surge = 3.0D;
                gap = 2.0D;
                steamScale = 1.4D;
                blastScale = 1.8D;
                lift = 34.0D;
                spin = 2.4D;
                eject = 0.6D;
                chunks = 60;
                throwScale = 1.5D;
            }
            default -> throw BAD.create("preset=" + name);
        }
    }

    private void set(String key, String value) {
        switch (key) {
            case "preset" -> {
            }
            case "delay" -> delay = seconds(value);
            case "surge" -> surge = seconds(value);
            case "gap" -> gap = seconds(value);
            case "steam" -> steam = power(value);
            case "blast" -> blast = power(value);
            case "lid" -> lid = Lid.valueOf(value.toUpperCase(Locale.ROOT));
            case "lift" -> lift = range(value, 0.0D, 120.0D);
            case "spin" -> spin = range(value, 0.0D, 20.0D);
            case "eject" -> eject = range(value, 0.0D, 1.0D);
            case "chunks" -> chunks = (int) range(value, 0.0D, 400.0D);
            case "throw" -> throwScale = range(value, 0.0D, 5.0D);
            case "fire" -> fire = bool(value);
            case "corium" -> corium = bool(value);
            case "smoke" -> smoke = value.equals("-1") ? -1.0D : range(value, 0.0D, 36000.0D);
            case "beam" -> beam = bool(value);
            case "beamheight" -> beamHeight = range(value, 4.0D, 320.0D);
            case "glow" -> glow = bool(value);
            case "scram" -> scram = bool(value);
            case "break" -> breakBlocks = bool(value);
            case "fallout" -> fallout = range(value, 0.0D, 100.0D);
            case "sound" -> sound = bool(value);
            case "retake" -> retake = bool(value);
            default -> throw new IllegalArgumentException(key);
        }
    }

    private static double seconds(String value) {
        return range(value, 0.0D, 600.0D);
    }

    private static double power(String value) {
        return value.equals("auto") ? Double.NaN : range(value, 0.0D, 60.0D);
    }

    private static double range(String value, double min, double max) {
        double parsed = Double.parseDouble(value);
        if (!(parsed >= min && parsed <= max)) {
            throw new IllegalArgumentException(value);
        }
        return parsed;
    }

    private static boolean bool(String value) {
        return switch (value) {
            case "true", "on", "yes", "1" -> true;
            case "false", "off", "no", "0" -> false;
            default -> throw new IllegalArgumentException(value);
        };
    }

    public float steamPower(int radius) {
        double base = Double.isNaN(steam) ? 3.0D + 1.2D * radius : steam;
        return (float) (base * steamScale);
    }

    public float blastPower(int radius) {
        double base = Double.isNaN(blast) ? (Double.isNaN(steam) ? 3.0D + 1.2D * radius : steam) * 1.7D : blast;
        return (float) (base * blastScale);
    }

    public static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
        String all = builder.getRemaining();
        int cut = all.lastIndexOf(' ') + 1;
        String current = all.substring(cut).toLowerCase(Locale.ROOT);
        SuggestionsBuilder tail = builder.createOffset(builder.getStart() + cut);
        int eq = current.indexOf('=');
        if (eq < 0) {
            for (String key : HELP.keySet()) {
                if (key.startsWith(current) && !all.toLowerCase(Locale.ROOT).contains(key + "=")) {
                    tail.suggest(key + "=", Component.literal(HELP.get(key)));
                }
            }
            return tail.buildFuture();
        }
        String key = current.substring(0, eq);
        List<String> values = switch (key) {
            case "preset" -> List.of("quick", "realistic", "hollywood");
            case "lid" -> List.of("auto", "flip", "throw", "none");
            case "steam", "blast" -> List.of("auto", "6", "10", "16");
            case "fire", "corium", "beam", "glow", "scram", "break", "sound", "retake" -> List.of("true", "false");
            case "smoke" -> List.of("0", "60", "600", "-1");
            default -> List.of();
        };
        for (String value : values) {
            String option = key + "=" + value;
            if (option.startsWith(current)) {
                tail.suggest(option, Component.literal(HELP.getOrDefault(key, "")));
            }
        }
        return tail.buildFuture();
    }
}
