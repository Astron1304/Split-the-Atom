package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.nbt.CompoundTag;

public record TurbineSize(int hpStages, int hpVaned, int lpStages, int lpVaned) {

    public static final TurbineSize COMPACT = new TurbineSize(1, 1, 1, 1);
    public static final TurbineSize STANDARD = new TurbineSize(2, 2, 2, 2);
    public static final TurbineSize LARGE = new TurbineSize(3, 3, 3, 3);
    public static final TurbineSize LOW_PRESSURE = new TurbineSize(0, 0, 2, 2);
    public static final TurbineSize HIGH_PRESSURE = new TurbineSize(2, 2, 0, 0);

    public static final Map<String, TurbineSize> PRESETS = presets();

    private record Design(@Nullable ExpansionSection hp, @Nullable ExpansionSection lp, double inlet,
            double crossover, double ratedKw) {
    }

    private static final Map<TurbineSize, Design> DESIGNS = new ConcurrentHashMap<>();

    private static Map<String, TurbineSize> presets() {
        Map<String, TurbineSize> map = new LinkedHashMap<>();
        map.put("compact", COMPACT);
        map.put("standard", STANDARD);
        map.put("large", LARGE);
        map.put("low_pressure", LOW_PRESSURE);
        map.put("high_pressure", HIGH_PRESSURE);
        map.put("standard_without_vanes", new TurbineSize(2, 0, 2, 0));
        return map;
    }

    public static TurbineSize of(List<TurbinePart> parts) {
        int hp = 0;
        int hpVaned = 0;
        int lp = 0;
        int lpVaned = 0;
        for (int i = 0; i < parts.size(); i++) {
            TurbinePart part = parts.get(i);
            if (!part.rotor()) {
                continue;
            }
            boolean vaned = i > 0 && parts.get(i - 1) == part.vanesFor();
            if (part.highPressure()) {
                hp++;
                hpVaned += vaned ? 1 : 0;
            } else {
                lp++;
                lpVaned += vaned ? 1 : 0;
            }
        }
        return new TurbineSize(hp, hpVaned, lp, lpVaned);
    }

    public List<TurbinePart> parts() {
        List<TurbinePart> parts = new ArrayList<>();
        parts.add(TurbinePart.STEAM_CHEST);
        for (int i = 0; i < hpStages; i++) {
            if (i < hpVaned) {
                parts.add(TurbinePart.HP_VANES);
            }
            parts.add(TurbinePart.HP_ROTOR);
        }
        for (int i = 0; i < lpStages; i++) {
            if (i < lpVaned) {
                parts.add(TurbinePart.LP_VANES);
            }
            parts.add(TurbinePart.LP_ROTOR);
        }
        parts.add(TurbinePart.EXHAUST_HOOD);
        return parts;
    }

    public int length() {
        return hpStages + hpVaned + lpStages + lpVaned + 2;
    }

    public int stages() {
        return hpStages + lpStages;
    }

    public int vaned() {
        return hpVaned + lpVaned;
    }

    public int designFlow() {
        return TurbineTuning.FLOW_PER_STAGE * Math.max(1, Math.max(hpStages, lpStages));
    }

    public double ratedRpm() {
        return Math.max(hpStages, lpStages) <= 2 ? 128.0D : 96.0D;
    }

    @Nullable
    public ExpansionSection hp() {
        return design().hp();
    }

    @Nullable
    public ExpansionSection lp() {
        return design().lp();
    }

    public double ratedKw() {
        return design().ratedKw();
    }

    public int chestCapacity() {
        return (int) Math.round(designFlow() * TurbineTuning.CHEST_VOLUME);
    }

    public int crossoverCapacity() {
        return (int) Math.round(designFlow() * TurbineTuning.CROSSOVER_VOLUME);
    }

    public int hoodCapacity() {
        return (int) Math.round(designFlow() * TurbineTuning.HOOD_VOLUME);
    }

    private Design design() {
        return DESIGNS.computeIfAbsent(this, TurbineSize::designFor);
    }

    private static Design designFor(TurbineSize size) {
        int flow = size.designFlow();
        double exhaust = TurbineTuning.DESIGN_EXHAUST_PRESSURE;
        boolean hasHp = size.hpStages > 0;
        boolean hasLp = size.lpStages > 0;
        double inlet = hasHp ? TurbineTuning.DESIGN_INLET_PRESSURE : TurbineTuning.LP_ONLY_INLET_PRESSURE;
        double crossover = hasHp && hasLp ? TurbineTuning.DESIGN_CROSSOVER_PRESSURE : hasHp ? exhaust : inlet;
        ExpansionSection hp = hasHp
                ? ExpansionSection.designedFor(size.hpStages, size.hpVaned, flow, inlet, crossover) : null;
        ExpansionSection lp = hasLp
                ? ExpansionSection.designedFor(size.lpStages, size.lpVaned, flow, crossover, exhaust) : null;

        double kilowatts = 0.0D;
        double kelvin = WaterPhysics.boilingPointKelvin(inlet);
        double quality = 1.0D;
        if (hp != null) {
            ExpansionSection.Result high = hp.expand(flow, kelvin, quality, inlet, crossover);
            kilowatts += high.kilowatts();
            kelvin = high.exitKelvin();
            quality = high.exitQuality();
        }
        if (lp != null) {
            kilowatts += lp.expand(flow, kelvin, quality, crossover, exhaust).kilowatts();
        }
        return new Design(hp, lp, inlet, crossover, Math.max(1.0D, kilowatts * TurbineTuning.MECHANICAL_EFFICIENCY));
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Hp", hpStages);
        tag.putInt("HpVaned", hpVaned);
        tag.putInt("Lp", lpStages);
        tag.putInt("LpVaned", lpVaned);
        return tag;
    }

    public static TurbineSize read(CompoundTag tag) {
        return new TurbineSize(tag.getInt("Hp"), tag.getInt("HpVaned"), tag.getInt("Lp"), tag.getInt("LpVaned"));
    }
}
