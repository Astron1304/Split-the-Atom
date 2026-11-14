package net.multyfora.sta;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class StaClientConfig {

    public enum Quality {
        LOW(0.35F, 0.40F),
        MEDIUM(0.65F, 0.70F),
        HIGH(1.00F, 1.00F),
        CINEMATIC(1.45F, 1.35F);

        private final float puffScale;
        private final float debrisScale;

        Quality(float puffScale, float debrisScale) {
            this.puffScale = puffScale;
            this.debrisScale = debrisScale;
        }

        public float puffScale() {
            return puffScale;
        }

        public float debrisScale() {
            return debrisScale;
        }
    }

    public enum Particles {
        OFF(0.0F),
        LOW(0.3F),
        MEDIUM(0.6F),
        HIGH(1.0F);

        private final float density;

        Particles(float density) {
            this.density = density;
        }

        public float density() {
            return density;
        }
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<Particles> RADIATION_PARTICLES;
    public static final ModConfigSpec.DoubleValue RADIATION_SCREEN_EFFECTS;
    public static final ModConfigSpec.BooleanValue RADIATION_CAMERA_SWAY;
    public static final ModConfigSpec.BooleanValue RADIATION_SICKNESS_AUDIO;
    public static final ModConfigSpec.BooleanValue RADIATION_ITEM_GLOW;
    public static final ModConfigSpec.BooleanValue GEIGER_HUD;
    public static final ModConfigSpec.DoubleValue GEIGER_VOLUME;
    public static final ModConfigSpec.EnumValue<Quality> QUALITY;
    public static final ModConfigSpec.EnumValue<Quality> NUKE_QUALITY;
    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ModConfigSpec.BooleanValue SHADERS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.comment("Visual and cinematic effects configuration for Split the Atom")
                .push("visuals");

        QUALITY = builder
                .comment("Visual quality preset for high-pressure steam plumes, vessel explosions and Cherenkov glows (LOW, MEDIUM, HIGH, CINEMATIC). LOW falls back to the original simple steam rendering and a cheap, reduced-resolution Cherenkov glow; CINEMATIC renders everything in full.")
                .defineEnum("quality", Quality.CINEMATIC);

        NUKE_QUALITY = builder
                .comment("Visual quality preset for nuclear detonations (LOW, MEDIUM, HIGH, CINEMATIC). CINEMATIC is the full volumetric cloud at full rate; HIGH and MEDIUM march the same cloud at reduced resolution with coarser lighting and less detail; LOW draws a blocky, Minecraft-style voxel cloud with no volumetric rendering at all.")
                .defineEnum("nukeQuality", Quality.CINEMATIC);

        CAMERA_SHAKE = builder
                .comment("Enable distance-attenuated camera shake, FOV punch, and overexposure flash during tank explosions.")
                .define("cameraShake", true);

        SHADERS = builder
                .comment("Enable custom volumetric & soft-particle shaders when no external shader pack (Iris/Oculus) is active.")
                .define("shaders", true);

        builder.pop();

        builder.comment("How radiation, fallout and radiation sickness are shown. None of these change the simulation itself.")
                .push("radiation");
        RADIATION_PARTICLES = builder
                .comment("Fallout dust and falling ash around contaminated ground (OFF, LOW, MEDIUM, HIGH).")
                .defineEnum("falloutParticles", Particles.HIGH);
        RADIATION_SCREEN_EFFECTS = builder
                .comment("Strength of the screen tints and vignettes that show nausea, fever, fatigue, bleeding and collapse. 0 turns them off. Vanilla's Distortion Effects slider scales this too.")
                .defineInRange("screenEffects", 1.0D, 0.0D, 1.0D);
        RADIATION_CAMERA_SWAY = builder
                .comment("Let nausea and disorientation sway the camera a little.")
                .define("cameraSway", true);
        RADIATION_SICKNESS_AUDIO = builder
                .comment("Heartbeat and laboured breathing while gravely ill.")
                .define("sicknessAudio", true);
        RADIATION_ITEM_GLOW = builder
                .comment("Give radioactive, irradiated and contaminated items a faint green glow and drifting motes in inventories and the hotbar.")
                .define("itemGlow", true);
        GEIGER_HUD = builder
                .comment("Show the Geiger counter's meter above the hotbar while one is switched on in a hand.")
                .define("geigerHud", true);
        GEIGER_VOLUME = builder
                .comment("Volume of the Geiger counter's clicks and alarm, on top of the Players volume slider.")
                .defineInRange("geigerVolume", 1.0D, 0.0D, 1.0D);
        builder.pop();
        SPEC = builder.build();
    }

    private StaClientConfig() {
    }

    public static Quality quality() {
        try {
            return QUALITY.get();
        } catch (IllegalStateException e) {
            return Quality.CINEMATIC;
        }
    }

    public static Quality nukeQuality() {
        try {
            return NUKE_QUALITY.get();
        } catch (IllegalStateException e) {
            return Quality.CINEMATIC;
        }
    }

    public static boolean cameraShake() {
        try {
            return CAMERA_SHAKE.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean shaders() {
        try {
            return SHADERS.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static Particles radiationParticles() {
        try {
            return RADIATION_PARTICLES.get();
        } catch (IllegalStateException e) {
            return Particles.HIGH;
        }
    }

    public static float radiationScreenEffects() {
        try {
            return RADIATION_SCREEN_EFFECTS.get().floatValue();
        } catch (IllegalStateException e) {
            return 1.0F;
        }
    }

    public static boolean radiationCameraSway() {
        try {
            return RADIATION_CAMERA_SWAY.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean radiationSicknessAudio() {
        try {
            return RADIATION_SICKNESS_AUDIO.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean radiationItemGlow() {
        try {
            return RADIATION_ITEM_GLOW.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean geigerHud() {
        try {
            return GEIGER_HUD.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static float geigerVolume() {
        try {
            return GEIGER_VOLUME.get().floatValue();
        } catch (IllegalStateException e) {
            return 1.0F;
        }
    }

    public static boolean legacySteamRendering() {
        return quality() == Quality.LOW;
    }
}
