package net.multyfora.sta.radiation;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class RadiationConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.BooleanValue AFFECT_CREATIVE;
    private static final ModConfigSpec.BooleanValue FALLOUT_ENABLED;
    private static final ModConfigSpec.BooleanValue CANCER_ENABLED;
    private static final ModConfigSpec.BooleanValue ITEM_SOURCES;
    private static final ModConfigSpec.BooleanValue BLOCK_SOURCES;

    private static final ModConfigSpec.IntValue BIO_DAY_TICKS;
    private static final ModConfigSpec.IntValue INTERVAL;
    private static final ModConfigSpec.BooleanValue AFFECT_MOBS;
    private static final ModConfigSpec.IntValue MOB_INTERVAL;
    private static final ModConfigSpec.IntValue MAX_PLUMES;
    private static final ModConfigSpec.IntValue SCAN_RADIUS;
    private static final ModConfigSpec.IntValue MAX_SOURCES;

    private static final ModConfigSpec.DoubleValue FALLOUT_RADIUS;
    private static final ModConfigSpec.DoubleValue FALLOUT_INTENSITY;
    private static final ModConfigSpec.DoubleValue FALLOUT_REFERENCE;
    private static final ModConfigSpec.DoubleValue FALLOUT_FALLOFF;
    private static final ModConfigSpec.DoubleValue FALLOUT_DECAY;
    private static final ModConfigSpec.DoubleValue FALLOUT_LONG_FRACTION;
    private static final ModConfigSpec.DoubleValue FALLOUT_LONG_HALF_LIFE;
    private static final ModConfigSpec.DoubleValue FALLOUT_WIND;
    private static final ModConfigSpec.DoubleValue FALLOUT_LOBES;
    private static final ModConfigSpec.DoubleValue FALLOUT_CUTOFF;
    private static final ModConfigSpec.DoubleValue FALLOUT_ARRIVAL;
    private static final ModConfigSpec.DoubleValue IODINE_SHARE;
    private static final ModConfigSpec.DoubleValue PROMPT_RADIUS;
    private static final ModConfigSpec.DoubleValue PROMPT_DOSE;

    private static final ModConfigSpec.DoubleValue SKIN_DEPOSIT;
    private static final ModConfigSpec.DoubleValue INHALATION;

    private static final ModConfigSpec.DoubleValue GAMMA_PER_WEIGHT;
    private static final ModConfigSpec.DoubleValue BETA_FACTOR;
    private static final ModConfigSpec.DoubleValue ALPHA_FACTOR;
    private static final ModConfigSpec.DoubleValue NEUTRON_FACTOR;
    private static final ModConfigSpec.DoubleValue LEAKAGE;
    private static final ModConfigSpec.DoubleValue W_FOLIAGE;
    private static final ModConfigSpec.DoubleValue W_GLASS;
    private static final ModConfigSpec.DoubleValue W_WOOD;
    private static final ModConfigSpec.DoubleValue W_WATER;
    private static final ModConfigSpec.DoubleValue W_EARTH;
    private static final ModConfigSpec.DoubleValue W_STONE;
    private static final ModConfigSpec.DoubleValue W_CONCRETE;
    private static final ModConfigSpec.DoubleValue W_METAL;
    private static final ModConfigSpec.DoubleValue CONTAINER_SHIELD;
    private static final ModConfigSpec.DoubleValue WASTE_DRUM_SHIELD;

    private static final ModConfigSpec.DoubleValue ITEM_SCALE;
    private static final ModConfigSpec.DoubleValue BLOCK_SCALE;
    private static final ModConfigSpec.DoubleValue DIST_HAND;
    private static final ModConfigSpec.DoubleValue DIST_INVENTORY;
    private static final ModConfigSpec.DoubleValue DIST_ARMOR;
    private static final ModConfigSpec.DoubleValue NEUTRON_WEIGHT;
    private static final ModConfigSpec.DoubleValue BETA_BODY;

    private static final ModConfigSpec.DoubleValue SENSITIVITY_SPREAD;
    private static final ModConfigSpec.DoubleValue MARROW_WARMUP;
    private static final ModConfigSpec.DoubleValue TREATMENT_EFFECT;
    private static final ModConfigSpec.DoubleValue RECOVERY_RATE;
    private static final ModConfigSpec.DoubleValue SYMPTOM_FREQUENCY;
    private static final ModConfigSpec.DoubleValue INFECTION_CHANCE;
    private static final ModConfigSpec.DoubleValue INTERNAL_COEFF;
    private static final ModConfigSpec.DoubleValue INTERNAL_HALF_LIFE;
    private static final ModConfigSpec.DoubleValue CHELATION_BOOST;
    private static final ModConfigSpec.DoubleValue EXTERNAL_BETA;
    private static final ModConfigSpec.DoubleValue EXTERNAL_GAMMA;
    private static final ModConfigSpec.DoubleValue EXTERNAL_SHED;
    private static final ModConfigSpec.DoubleValue WASH_RATE;
    private static final ModConfigSpec.DoubleValue CANCER_RISK;
    private static final ModConfigSpec.DoubleValue CANCER_WINDOW;
    private static final ModConfigSpec.DoubleValue CANCER_LATENCY;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Radiation simulation for Split the Atom").push("general");
        ENABLED = b.comment("Master switch. When off nothing is measured, accumulated or applied.")
                .define("enabled", true);
        AFFECT_CREATIVE = b.comment("Creative and spectator players are normally immune.")
                .define("affectCreative", false);
        INTERVAL = b.comment("Server ticks between exposure updates for each player.")
                .defineInRange("updateIntervalTicks", 20, 5, 200);
        AFFECT_MOBS = b.comment("Mobs and animals take radiation doses and fall ill like players. Undead, golems and other entities in the sta:radiation_immune entity type tag never do, and those in sta:radiation_resistant are far tougher.")
                .define("affectMobs", true);
        MOB_INTERVAL = b.comment("Server ticks between exposure updates for each mob.")
                .defineInRange("mobUpdateIntervalTicks", 40, 5, 400);
        BIO_DAY_TICKS = b.comment("Ticks in one biological day. Every illness timeline, decay time and recovery rate is expressed in these days, and one radiation hour is a twenty-fourth of it. 24000 is one Minecraft day, so a three week illness takes three Minecraft days of 24000 ticks per day; lower it to compress everything, raise it to stretch it.")
                .defineInRange("ticksPerBiologicalDay", 24000, 1200, 2400000);
        CANCER_ENABLED = b.comment("Long term stochastic effects (malignancy) after high lifetime doses.")
                .define("cancerEnabled", true);
        b.pop();

        b.comment("Nuclear fallout produced by detonations").push("fallout");
        FALLOUT_ENABLED = b.define("enabled", true);
        FALLOUT_RADIUS = b.comment("Multiplier on the contaminated radius, which is 120 blocks per cube root of the yield in kilotons.")
                .defineInRange("radiusScale", 1.0D, 0.05D, 20.0D);
        FALLOUT_INTENSITY = b.comment("Multiplier on every fallout dose rate.")
                .defineInRange("intensityScale", 1.0D, 0.0D, 1000.0D);
        FALLOUT_REFERENCE = b.comment("Dose rate in Gy/h one hour after the burst at the edge of the fireball for a 15 kt surface burst.")
                .defineInRange("referenceDoseRate", 600.0D, 0.0D, 1.0E6D);
        FALLOUT_FALLOFF = b.comment("Exponent of the distance law. Higher means the contamination drops off faster.")
                .defineInRange("distanceExponent", 2.5D, 0.5D, 8.0D);
        FALLOUT_DECAY = b.comment("Exponent of the Way-Wigner fallout decay law (dose rate ~ t^-n). 1.2 gives the familiar seven-ten rule.")
                .defineInRange("decayExponent", 1.2D, 0.1D, 4.0D);
        FALLOUT_LONG_FRACTION = b.comment("Share of the activity carried by long lived isotopes that decay exponentially instead.")
                .defineInRange("longLivedFraction", 0.0015D, 0.0D, 1.0D);
        FALLOUT_LONG_HALF_LIFE = b.comment("Half life of the long lived share, in biological days.")
                .defineInRange("longLivedHalfLifeDays", 30.0D, 1.0D, 1.0E6D);
        FALLOUT_WIND = b.comment("How much further the contamination reaches downwind than upwind. 1 means a circle.")
                .defineInRange("windElongation", 1.5D, 1.0D, 4.0D);
        FALLOUT_LOBES = b.comment("Random angular variation of the contamination, 0 for a smooth shape.")
                .defineInRange("angularVariation", 0.3D, 0.0D, 0.8D);
        MAX_PLUMES = b.comment("Most fallout plumes remembered per dimension. The weakest are dropped first.")
                .defineInRange("maxPlumes", 48, 1, 4096);
        FALLOUT_CUTOFF = b.comment("A plume is forgotten once its strongest dose rate falls below this, in Gy/h.")
                .defineInRange("forgetBelow", 2.0E-5D, 0.0D, 1.0D);
        FALLOUT_ARRIVAL = b.comment("How fast the falling debris spreads outwards, in blocks per radiation hour. Ground further out stays clean until the fallout gets there, which gives time to take shelter.")
                .defineInRange("arrivalBlocksPerHour", 250.0D, 1.0D, 100000.0D);
        IODINE_SHARE = b.comment("Share of freshly inhaled fallout that is radioiodine, which potassium iodide keeps out of the thyroid. It halves every eight biological days as the iodine decays.")
                .defineInRange("radioiodineShare", 0.5D, 0.0D, 1.0D);
        PROMPT_RADIUS = b.comment("Blocks of prompt neutron and gamma reach per cube root of the yield in kilotons.")
                .defineInRange("promptRadiusPerScale", 38.0D, 0.0D, 1000.0D);
        PROMPT_DOSE = b.comment("Unshielded prompt dose in Gy at the centre of the prompt radiation zone.")
                .defineInRange("promptDose", 12.0D, 0.0D, 1000.0D);
        SKIN_DEPOSIT = b.comment("External contamination picked up per radiation hour per Gy/h of outdoor fallout.")
                .defineInRange("skinDepositPerHour", 0.35D, 0.0D, 100.0D);
        INHALATION = b.comment("Internal contamination inhaled per radiation hour per Gy/h of outdoor fallout.")
                .defineInRange("inhalationPerHour", 0.01D, 0.0D, 100.0D);
        b.pop();

        b.comment("How matter weakens radiation. Weights are attenuation lengths per block for gamma rays.").push("shielding");
        GAMMA_PER_WEIGHT = b.defineInRange("gammaPerWeight", 1.4D, 0.01D, 20.0D);
        BETA_FACTOR = b.comment("Beta radiation is weakened this many times faster than gamma.")
                .defineInRange("betaFactor", 6.0D, 1.0D, 1000.0D);
        ALPHA_FACTOR = b.comment("Alpha radiation is weakened this many times faster than gamma.")
                .defineInRange("alphaFactor", 60.0D, 1.0D, 10000.0D);
        NEUTRON_FACTOR = b.comment("Neutrons are weakened by this share of the gamma rate.")
                .defineInRange("neutronFactor", 0.6D, 0.01D, 10.0D);
        LEAKAGE = b.comment("Smallest share of radiation that always gets through scatter and gaps.")
                .defineInRange("leakage", 0.0005D, 0.0D, 1.0D);
        W_FOLIAGE = b.defineInRange("foliageWeight", 0.05D, 0.0D, 10.0D);
        W_GLASS = b.defineInRange("glassWeight", 0.2D, 0.0D, 10.0D);
        W_WOOD = b.defineInRange("woodWeight", 0.3D, 0.0D, 10.0D);
        W_WATER = b.defineInRange("waterWeight", 0.6D, 0.0D, 10.0D);
        W_EARTH = b.defineInRange("earthWeight", 0.85D, 0.0D, 10.0D);
        W_STONE = b.defineInRange("stoneWeight", 1.0D, 0.0D, 10.0D);
        W_CONCRETE = b.defineInRange("concreteWeight", 1.5D, 0.0D, 10.0D);
        W_METAL = b.comment("Iron, steel, copper and netherite.")
                .defineInRange("metalWeight", 2.2D, 0.0D, 10.0D);
        CONTAINER_SHIELD = b.comment("Share of radiation that passes through a shulker box carried in the inventory.")
                .defineInRange("carriedContainerTransmission", 0.4D, 0.0D, 1.0D);
        WASTE_DRUM_SHIELD = b.defineInRange("wasteDrumTransmission", 0.05D, 0.0D, 1.0D);
        b.pop();

        b.comment("Radioactive items, blocks and machines").push("sources");
        ITEM_SOURCES = b.define("itemsAreRadioactive", true);
        BLOCK_SOURCES = b.define("blocksAreRadioactive", true);
        ITEM_SCALE = b.comment("Multiplier on the intensity of every radioactive item.")
                .defineInRange("itemIntensityScale", 1.0D, 0.0D, 1000.0D);
        BLOCK_SCALE = b.comment("Multiplier on the intensity of every radioactive block and machine.")
                .defineInRange("blockIntensityScale", 1.0D, 0.0D, 1000.0D);
        DIST_HAND = b.comment("Distance in blocks between the body and an item held in a hand.")
                .defineInRange("heldDistance", 0.45D, 0.1D, 5.0D);
        DIST_INVENTORY = b.comment("Distance in blocks between the body and an item in the inventory.")
                .defineInRange("inventoryDistance", 0.65D, 0.1D, 5.0D);
        DIST_ARMOR = b.comment("Distance in blocks between the body and a worn item.")
                .defineInRange("wornDistance", 0.25D, 0.1D, 5.0D);
        SCAN_RADIUS = b.comment("Blocks around a player searched for radioactive blocks, containers and dropped items.")
                .defineInRange("scanRadius", 12, 2, 32);
        MAX_SOURCES = b.comment("Most nearby sources counted per update, strongest first.")
                .defineInRange("maxSourcesPerScan", 64, 4, 1024);
        NEUTRON_WEIGHT = b.comment("Biological weighting of neutron dose.")
                .defineInRange("neutronWeighting", 2.0D, 0.1D, 50.0D);
        BETA_BODY = b.comment("Share of a beta emitter's skin dose that reaches the rest of the body.")
                .defineInRange("betaWholeBodyShare", 0.03D, 0.0D, 1.0D);
        b.pop();

        b.comment("Biology of exposure, illness and recovery").push("biology");
        SENSITIVITY_SPREAD = b.comment("Standard deviation of each player's personal sensitivity.")
                .defineInRange("sensitivitySpread", 0.12D, 0.0D, 0.5D);
        MARROW_WARMUP = b.comment("Biological days a freshly injected marrow stimulant (a G-CSF) needs to reach full strength. It speeds up the regrowth of the marrow and the release of neutrophils.")
                .defineInRange("marrowStimulantWarmupDays", 0.75D, 0.0D, 10.0D);
        TREATMENT_EFFECT = b.comment("Multiplier on the strength of every treatment.")
                .defineInRange("treatmentEffectiveness", 1.0D, 0.0D, 10.0D);
        RECOVERY_RATE = b.comment("Multiplier on how fast marrow, gut lining and skin grow back after radiation damage.")
                .defineInRange("recoveryRate", 1.0D, 0.1D, 20.0D);
        SYMPTOM_FREQUENCY = b.comment("Multiplier on how often symptoms flare up.")
                .defineInRange("symptomFrequency", 1.0D, 0.0D, 20.0D);
        INFECTION_CHANCE = b.comment("Multiplier on how quickly infections take hold while neutrophils are low.")
                .defineInRange("infectionChance", 1.0D, 0.0D, 20.0D);
        INTERNAL_COEFF = b.comment("Gy/h of whole body dose per unit of internal contamination.")
                .defineInRange("internalDoseRate", 0.01D, 0.0D, 10.0D);
        INTERNAL_HALF_LIFE = b.comment("Effective half life of internal contamination in days.")
                .defineInRange("internalHalfLifeDays", 20.0D, 0.1D, 10000.0D);
        CHELATION_BOOST = b.comment("How much faster Prussian blue clears internal contamination.")
                .defineInRange("chelationBoost", 6.0D, 1.0D, 100.0D);
        EXTERNAL_BETA = b.comment("Gy/h of skin dose per unit of external contamination.")
                .defineInRange("skinDoseRate", 0.15D, 0.0D, 100.0D);
        EXTERNAL_GAMMA = b.comment("Gy/h of whole body dose per unit of external contamination.")
                .defineInRange("contaminationBodyDoseRate", 0.002D, 0.0D, 10.0D);
        EXTERNAL_SHED = b.comment("Share of external contamination that falls off by itself per radiation hour.")
                .defineInRange("shedPerHour", 0.03D, 0.0D, 1.0D);
        WASH_RATE = b.comment("Share of external contamination washed off per second in water or rain.")
                .defineInRange("washPerSecond", 0.35D, 0.0D, 1.0D);
        CANCER_RISK = b.comment("Chance of malignancy per Gy of lifetime dose.")
                .defineInRange("cancerRiskPerGy", 0.08D, 0.0D, 10.0D);
        CANCER_WINDOW = b.comment("Biological days over which that risk plays out.")
                .defineInRange("cancerWindowDays", 90.0D, 1.0D, 100000.0D);
        CANCER_LATENCY = b.comment("Biological days after the dose before a malignancy can appear.")
                .defineInRange("cancerLatencyDays", 10.0D, 0.0D, 100000.0D);
        b.pop();

        SPEC = b.build();
    }

    private RadiationConfig() {
    }

    private static boolean bool(ModConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    private static int integer(ModConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    private static double num(ModConfigSpec.DoubleValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    public static boolean enabled() {
        return bool(ENABLED);
    }

    public static boolean affectCreative() {
        return bool(AFFECT_CREATIVE);
    }

    public static boolean falloutEnabled() {
        return bool(FALLOUT_ENABLED);
    }

    public static boolean cancerEnabled() {
        return bool(CANCER_ENABLED);
    }

    public static boolean itemSources() {
        return bool(ITEM_SOURCES);
    }

    public static boolean blockSources() {
        return bool(BLOCK_SOURCES);
    }

    public static boolean affectMobs() {
        return bool(AFFECT_MOBS);
    }

    public static int mobInterval() {
        return integer(MOB_INTERVAL);
    }

    public static int interval() {
        return integer(INTERVAL);
    }

    public static int bioDayTicks() {
        return integer(BIO_DAY_TICKS);
    }

    public static double radHourTicks() {
        return bioDayTicks() / 24.0D;
    }

    public static int maxPlumes() {
        return integer(MAX_PLUMES);
    }

    public static int scanRadius() {
        return integer(SCAN_RADIUS);
    }

    public static int maxSources() {
        return integer(MAX_SOURCES);
    }

    public static double falloutRadius() {
        return num(FALLOUT_RADIUS);
    }

    public static double falloutIntensity() {
        return num(FALLOUT_INTENSITY);
    }

    public static double falloutReference() {
        return num(FALLOUT_REFERENCE);
    }

    public static double falloutFalloff() {
        return num(FALLOUT_FALLOFF);
    }

    public static double falloutDecay() {
        return num(FALLOUT_DECAY);
    }

    public static double falloutLongFraction() {
        return num(FALLOUT_LONG_FRACTION);
    }

    public static double falloutLongHalfLife() {
        return num(FALLOUT_LONG_HALF_LIFE);
    }

    public static double falloutWind() {
        return num(FALLOUT_WIND);
    }

    public static double falloutLobes() {
        return num(FALLOUT_LOBES);
    }

    public static double falloutCutoff() {
        return num(FALLOUT_CUTOFF);
    }

    public static double falloutArrival() {
        return num(FALLOUT_ARRIVAL);
    }

    public static double iodineShare() {
        return num(IODINE_SHARE);
    }

    public static double promptRadius() {
        return num(PROMPT_RADIUS);
    }

    public static double promptDose() {
        return num(PROMPT_DOSE);
    }

    public static double skinDeposit() {
        return num(SKIN_DEPOSIT);
    }

    public static double inhalation() {
        return num(INHALATION);
    }

    public static double gammaPerWeight() {
        return num(GAMMA_PER_WEIGHT);
    }

    public static double betaFactor() {
        return num(BETA_FACTOR);
    }

    public static double alphaFactor() {
        return num(ALPHA_FACTOR);
    }

    public static double neutronFactor() {
        return num(NEUTRON_FACTOR);
    }

    public static double leakage() {
        return num(LEAKAGE);
    }

    public static double weightFoliage() {
        return num(W_FOLIAGE);
    }

    public static double weightGlass() {
        return num(W_GLASS);
    }

    public static double weightWood() {
        return num(W_WOOD);
    }

    public static double weightWater() {
        return num(W_WATER);
    }

    public static double weightEarth() {
        return num(W_EARTH);
    }

    public static double weightStone() {
        return num(W_STONE);
    }

    public static double weightConcrete() {
        return num(W_CONCRETE);
    }

    public static double weightMetal() {
        return num(W_METAL);
    }

    public static double containerTransmission() {
        return num(CONTAINER_SHIELD);
    }

    public static double wasteDrumTransmission() {
        return num(WASTE_DRUM_SHIELD);
    }

    public static double itemScale() {
        return num(ITEM_SCALE);
    }

    public static double blockScale() {
        return num(BLOCK_SCALE);
    }

    public static double heldDistance() {
        return num(DIST_HAND);
    }

    public static double inventoryDistance() {
        return num(DIST_INVENTORY);
    }

    public static double wornDistance() {
        return num(DIST_ARMOR);
    }

    public static double neutronWeight() {
        return num(NEUTRON_WEIGHT);
    }

    public static double betaBody() {
        return num(BETA_BODY);
    }

    public static double sensitivitySpread() {
        return num(SENSITIVITY_SPREAD);
    }

    public static double marrowWarmupDays() {
        return num(MARROW_WARMUP);
    }

    public static double treatmentEffect() {
        return num(TREATMENT_EFFECT);
    }

    public static double recoveryRate() {
        return num(RECOVERY_RATE);
    }

    public static double symptomFrequency() {
        return num(SYMPTOM_FREQUENCY);
    }

    public static double infectionChance() {
        return num(INFECTION_CHANCE);
    }

    public static double internalCoeff() {
        return num(INTERNAL_COEFF);
    }

    public static double internalHalfLife() {
        return num(INTERNAL_HALF_LIFE);
    }

    public static double chelationBoost() {
        return num(CHELATION_BOOST);
    }

    public static double externalBeta() {
        return num(EXTERNAL_BETA);
    }

    public static double externalGamma() {
        return num(EXTERNAL_GAMMA);
    }

    public static double externalShed() {
        return num(EXTERNAL_SHED);
    }

    public static double washRate() {
        return num(WASH_RATE);
    }

    public static double cancerRisk() {
        return num(CANCER_RISK);
    }

    public static double cancerWindow() {
        return num(CANCER_WINDOW);
    }

    public static double cancerLatency() {
        return num(CANCER_LATENCY);
    }
}
