package net.multyfora.sta.radiation;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

public final class Physiology {

    public enum Phase {
        HEALTHY,
        PRODROMAL,
        LATENT,
        MANIFEST,
        CRITICAL,
        RECOVERY;

        public boolean ill() {
            return this == MANIFEST || this == CRITICAL;
        }
    }

    public record Care(double stimulant, boolean antibiotic, boolean antiemetic, double effectiveness,
            double recovery, double infection) {

        public static final Care NONE = new Care(0.0D, false, false, 1.0D, 1.0D, 1.0D);
    }

    private static final double LN2 = Math.log(2.0D);
    private static final double FLOOR = 1.0E-6D;
    private static final double REPAIR_HALF_DAYS = 0.09D;

    private static final double MARROW_ALPHA = 0.62D;
    private static final double MARROW_BETA = 0.035D;
    private static final double MARROW_REGROWTH = 0.085D;
    private static final double PROGENITOR_DAYS = 6.0D;
    private static final double NEUTROPHIL_DAYS = 2.0D;
    private static final double PLATELET_DAYS = 7.0D;
    private static final double LYMPH_D0 = 2.4D;
    private static final double LYMPH_DAYS = 0.6D;
    private static final double LYMPH_REGEN_DAYS = 25.0D;

    private static final double GUT_ALPHA = 0.2D;
    private static final double GUT_BETA = 0.035D;
    private static final double GUT_REGROWTH = 0.55D;
    private static final double MUCOSA_DAYS = 3.0D;

    private static final double SKIN_ALPHA = 0.08D;
    private static final double SKIN_BETA = 0.008D;
    private static final double SKIN_REGROWTH = 0.12D;
    private static final double EPIDERMIS_DAYS = 14.0D;
    private static final double ERYTHEMA_HALF_DAYS = 1.0D;

    private static final double ACUTE_HALF_DAYS = 0.5D;
    private static final double EMESIS_THRESHOLD = 0.6D;
    private static final double EMESIS_SPAN = 3.5D;
    private static final double EMESIS_DAYS = 0.22D;

    private static final double VASCULAR_THRESHOLD = 20.0D;
    private static final double VASCULAR_SPAN = 30.0D;
    private static final double VASCULAR_HEAL_DAYS = 20.0D;

    private static final double SEPSIS_RATE = 0.5D;
    private static final double SEPSIS_CLEARANCE = 0.9D;
    private static final double FAIL_SEPSIS = 0.9D;
    private static final double FAIL_BLEED = 0.35D;
    private static final double FAIL_GUT = 1.3D;
    private static final double FAIL_VASCULAR = 1.4D;
    private static final double FAIL_HEAL = 0.25D;

    private static final double STIMULANT_REGROWTH = 0.8D;
    private static final double STIMULANT_RELEASE = 0.6D;
    private static final double ANTIBIOTIC_SHIELD = 0.8D;
    private static final double ANTIEMETIC_RELIEF = 0.75D;

    public double stem = 1.0D;
    public double marrowRepair;
    public double progenitors = 1.0D;
    public double neutrophils = 1.0D;
    public double platelets = 1.0D;
    public double lymphTarget = 1.0D;
    public double lymphocytes = 1.0D;
    public double crypts = 1.0D;
    public double gutRepair;
    public double mucosa = 1.0D;
    public double basal = 1.0D;
    public double skinRepair;
    public double epidermis = 1.0D;
    public double erythemaPool;
    public double acute;
    public double emetic;
    public double nausea;
    public double vascular;
    public double sepsis;
    public double failure;
    public double sensitivity = 1.0D;

    public transient double trend;

    public boolean pristine() {
        return stem >= 0.9999D && crypts >= 0.9999D && basal >= 0.9999D && neutrophils >= 0.9999D
                && platelets >= 0.9999D && lymphocytes >= 0.9999D && mucosa >= 0.9999D && epidermis >= 0.9999D
                && acute < 1.0E-4D && nausea < 1.0E-4D && vascular <= 0.0D && sepsis < 1.0E-4D
                && failure < 1.0E-4D && erythemaPool < 1.0E-4D;
    }

    public void step(double bodyGray, double skinGray, double days, Care care) {
        if (days <= 0.0D && bodyGray <= 0.0D && skinGray <= 0.0D) {
            return;
        }
        double body = Math.max(0.0D, bodyGray) * sensitivity;
        double skin = Math.max(0.0D, skinGray) * sensitivity;
        double repair = Math.exp(-LN2 * days / REPAIR_HALF_DAYS);

        stem = Math.max(FLOOR, stem * Math.exp(-kill(body, marrowRepair, MARROW_ALPHA, MARROW_BETA)));
        crypts = Math.max(FLOOR, crypts * Math.exp(-kill(body, gutRepair, GUT_ALPHA, GUT_BETA)));
        basal = Math.max(FLOOR, basal * Math.exp(-kill(skin, skinRepair, SKIN_ALPHA, SKIN_BETA)));
        marrowRepair = marrowRepair * repair + body;
        gutRepair = gutRepair * repair + body;
        skinRepair = skinRepair * repair + skin;
        lymphTarget *= Math.exp(-body / LYMPH_D0);
        acute = acute * Math.exp(-LN2 * days / ACUTE_HALF_DAYS) + body;
        erythemaPool = erythemaPool * Math.exp(-LN2 * days / ERYTHEMA_HALF_DAYS) + skin;

        double boost = Mth.clamp(care.stimulant(), 0.0D, 1.0D) * care.effectiveness();
        double recovery = care.recovery();
        stem = logistic(stem, MARROW_REGROWTH * recovery * (1.0D + STIMULANT_REGROWTH * boost), days);
        crypts = logistic(crypts, GUT_REGROWTH * recovery, days);
        basal = logistic(basal, SKIN_REGROWTH * recovery, days);

        double before = neutrophils + platelets;
        progenitors = relax(progenitors, stem, PROGENITOR_DAYS, days);
        neutrophils = relax(neutrophils, Math.min(1.0D, progenitors * (1.0D + STIMULANT_RELEASE * boost)),
                NEUTROPHIL_DAYS, days);
        platelets = relax(platelets, progenitors, PLATELET_DAYS, days);
        lymphTarget = relax(lymphTarget, Math.min(1.0D, stem), LYMPH_REGEN_DAYS, days);
        lymphocytes = relax(lymphocytes, lymphTarget, LYMPH_DAYS, days);
        mucosa = relax(mucosa, crypts, MUCOSA_DAYS, days);
        epidermis = relax(epidermis, basal, EPIDERMIS_DAYS, days);
        if (days > 0.0D) {
            trend = (neutrophils + platelets - before) / days;
        }

        double emesisTarget = Mth.clamp((acute - EMESIS_THRESHOLD) / EMESIS_SPAN, 0.0D, 1.0D);
        double emesisDays = EMESIS_DAYS / (1.0D + 0.6D * acute);
        emetic = relax(emetic, emesisTarget, emesisDays, days);
        nausea = relax(nausea, emetic, emesisDays, days);

        double vascularTarget = Mth.clamp((acute - VASCULAR_THRESHOLD) / VASCULAR_SPAN, 0.0D, 1.0D);
        vascular = Math.max(vascular * Math.exp(-days / VASCULAR_HEAL_DAYS), vascularTarget);
        if (vascular < 1.0E-4D) {
            vascular = 0.0D;
        }

        double neutropenia = Math.max(0.0D, (0.3D - neutrophils) / 0.3D);
        double shield = care.antibiotic() ? ANTIBIOTIC_SHIELD * Math.min(1.0D, care.effectiveness()) : 0.0D;
        double drive = SEPSIS_RATE * care.infection() * Math.pow(neutropenia, 1.5D) * (1.0D - shield);
        double clearance = SEPSIS_CLEARANCE * neutrophils * (care.antibiotic() ? 1.5D : 1.0D);
        sepsis = Mth.clamp(sepsis + (drive - clearance * sepsis) * days, 0.0D, 1.5D);
        if (sepsis < 1.0E-5D) {
            sepsis = 0.0D;
        }

        double harm = harm();
        failure += (harm - FAIL_HEAL * recovery * (1.0D - Math.min(1.0D, harm * 4.0D)) * failure) * days;
        failure = Math.max(0.0D, failure);
        if (failure < 1.0E-5D) {
            failure = 0.0D;
        }
    }

    private double harm() {
        return FAIL_SEPSIS * Math.max(0.0D, sepsis - 0.35D) + FAIL_BLEED * square(bleeding())
                + FAIL_GUT * Math.pow(Math.max(0.0D, (0.35D - mucosa) / 0.35D), 1.5D)
                + FAIL_VASCULAR * Math.pow(vascular, 1.5D);
    }

    private static double kill(double dose, double pool, double alpha, double beta) {
        return alpha * dose + beta * dose * dose + 2.0D * beta * pool * dose;
    }

    private static double logistic(double value, double rate, double days) {
        if (days <= 0.0D || value >= 1.0D) {
            return Math.min(value, 1.0D);
        }
        return 1.0D / (1.0D + (1.0D / value - 1.0D) * Math.exp(-rate * days));
    }

    private static double relax(double value, double target, double tau, double days) {
        return value + (target - value) * (1.0D - Math.exp(-days / tau));
    }

    private static double square(double value) {
        return value * value;
    }

    public boolean dead() {
        return failure >= 1.0D;
    }

    public double felt(Care care) {
        return care.antiemetic() ? nausea * (1.0D - ANTIEMETIC_RELIEF * Math.min(1.0D, care.effectiveness()))
                : nausea;
    }

    public double bleeding() {
        return Mth.clamp((0.25D - platelets) / 0.25D, 0.0D, 1.0D);
    }

    public double gutDistress() {
        return Mth.clamp((0.7D - mucosa) / 0.6D, 0.0D, 1.0D);
    }

    public double fever() {
        return Mth.clamp((sepsis - 0.1D) / 0.6D, 0.0D, 1.0D);
    }

    public double cytopenia() {
        double low = Math.min(neutrophils, platelets);
        return Mth.clamp((0.75D - low) / 0.65D, 0.0D, 1.0D);
    }

    public double fatigue() {
        double value = 0.55D * cytopenia() + 0.35D * fever() + 0.3D * gutDistress() + 0.5D * vascular
                + 0.25D * nausea + 0.4D * Math.min(1.0D, failure);
        return Mth.clamp(value, 0.0D, 1.0D);
    }

    public int skinLevel() {
        if (epidermis < 0.15D) {
            return 3;
        }
        if (epidermis < 0.45D) {
            return 2;
        }
        if (epidermis < 0.75D || erythemaPool > 3.0D) {
            return 1;
        }
        return 0;
    }

    public Phase phase(Phase previous) {
        if (failure > 0.35D || vascular > 0.3D) {
            return Phase.CRITICAL;
        }
        boolean wasIll = previous == Phase.MANIFEST || previous == Phase.CRITICAL || previous == Phase.RECOVERY;
        double blood = Math.min(neutrophils, platelets);
        if (blood < 0.35D || mucosa < 0.5D || sepsis > 0.2D) {
            return wasIll && trend > 0.004D && sepsis < 0.2D ? Phase.RECOVERY : Phase.MANIFEST;
        }
        if (nausea > 0.12D) {
            return Phase.PRODROMAL;
        }
        if (progenitors < 0.8D || lymphocytes < 0.6D || blood < 0.8D || mucosa < 0.8D) {
            if (wasIll) {
                return Phase.RECOVERY;
            }
            return previous == Phase.LATENT && trend > 0.002D ? Phase.RECOVERY : Phase.LATENT;
        }
        if (wasIll && (blood < 0.9D || epidermis < 0.9D)) {
            return Phase.RECOVERY;
        }
        return Phase.HEALTHY;
    }

    public void reset() {
        load(new CompoundTag());
        trend = 0.0D;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Stem", stem);
        tag.putDouble("MarrowRepair", marrowRepair);
        tag.putDouble("Progenitors", progenitors);
        tag.putDouble("Neutrophils", neutrophils);
        tag.putDouble("Platelets", platelets);
        tag.putDouble("LymphTarget", lymphTarget);
        tag.putDouble("Lymphocytes", lymphocytes);
        tag.putDouble("Crypts", crypts);
        tag.putDouble("GutRepair", gutRepair);
        tag.putDouble("Mucosa", mucosa);
        tag.putDouble("Basal", basal);
        tag.putDouble("SkinRepair", skinRepair);
        tag.putDouble("Epidermis", epidermis);
        tag.putDouble("Erythema", erythemaPool);
        tag.putDouble("Acute", acute);
        tag.putDouble("Emetic", emetic);
        tag.putDouble("Nausea", nausea);
        tag.putDouble("Vascular", vascular);
        tag.putDouble("Sepsis", sepsis);
        tag.putDouble("Failure", failure);
        tag.putDouble("Sensitivity", sensitivity);
        return tag;
    }

    public void load(CompoundTag tag) {
        stem = healthy(tag, "Stem");
        marrowRepair = tag.getDouble("MarrowRepair");
        progenitors = healthy(tag, "Progenitors");
        neutrophils = healthy(tag, "Neutrophils");
        platelets = healthy(tag, "Platelets");
        lymphTarget = healthy(tag, "LymphTarget");
        lymphocytes = healthy(tag, "Lymphocytes");
        crypts = healthy(tag, "Crypts");
        gutRepair = tag.getDouble("GutRepair");
        mucosa = healthy(tag, "Mucosa");
        basal = healthy(tag, "Basal");
        skinRepair = tag.getDouble("SkinRepair");
        epidermis = healthy(tag, "Epidermis");
        erythemaPool = tag.getDouble("Erythema");
        acute = tag.getDouble("Acute");
        emetic = tag.getDouble("Emetic");
        nausea = tag.getDouble("Nausea");
        vascular = tag.getDouble("Vascular");
        sepsis = tag.getDouble("Sepsis");
        failure = tag.getDouble("Failure");
        sensitivity = tag.contains("Sensitivity") ? tag.getDouble("Sensitivity") : 1.0D;
    }

    private static double healthy(CompoundTag tag, String key) {
        return tag.contains(key) ? tag.getDouble(key) : 1.0D;
    }
}
