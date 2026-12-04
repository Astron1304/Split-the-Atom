package net.multyfora.sta.worldgen;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WorldgenConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue URANIUM;
    private static final ModConfigSpec.BooleanValue FLUORITE;
    private static final ModConfigSpec.BooleanValue ZIRCONIUM;
    private static final ModConfigSpec.BooleanValue PEGMATITE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Which ore deposits Split the Atom adds to the world. Turn one off when another mod in the pack already adds that ore. Takes effect for newly generated chunks after a restart.")
                .push("deposits");
        URANIUM = builder.comment("Generate uranium deposits.").define("uranium", true);
        FLUORITE = builder.comment("Generate fluorite deposits.").define("fluorite", true);
        ZIRCONIUM = builder.comment("Generate zirconium deposits.").define("zirconium", true);
        PEGMATITE = builder.comment("Generate large pegmatite deposits with granite bands and scattered uranium ore.")
                .define("pegmatite", true);
        builder.pop();
        SPEC = builder.build();
    }

    private WorldgenConfig() {
    }

    public static boolean deposit(String ore) {
        ModConfigSpec.BooleanValue value = switch (ore) {
            case "uranium" -> URANIUM;
            case "fluorite" -> FLUORITE;
            case "zirconium" -> ZIRCONIUM;
            case "pegmatite" -> PEGMATITE;
            default -> null;
        };
        if (value == null) {
            return true;
        }
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }
}
