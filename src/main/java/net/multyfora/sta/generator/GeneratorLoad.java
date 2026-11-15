package net.multyfora.sta.generator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

public final class GeneratorLoad {

    public static int live;

    private GeneratorLoad() {
    }

    public static boolean active() {
        return live > 0;
    }

    public static void rebalance(Map<KineticBlockEntity, Float> members, float capacity, float unloadedStress) {
        List<GeneratorBlockEntity> absorbing = null;
        double others = unloadedStress;
        for (Map.Entry<KineticBlockEntity, Float> entry : members.entrySet()) {
            KineticBlockEntity member = entry.getKey();
            if (member instanceof GeneratorBlockEntity generator) {
                if (generator.absorbing()) {
                    if (absorbing == null) {
                        absorbing = new ArrayList<>();
                    }
                    absorbing.add(generator);
                } else if (entry.getValue() != 0.0F) {
                    entry.setValue(0.0F);
                    generator.assignLoad(0.0F, 0.0F);
                }
                continue;
            }
            others += entry.getValue() * Math.abs(member.getTheoreticalSpeed());
        }
        if (absorbing == null) {
            return;
        }
        absorbing.sort(Comparator.comparingDouble(GeneratorBlockEntity::wantedSU));
        double spare = Math.max(0.0D, capacity - others) * GeneratorTuning.LOAD_MARGIN;
        int left = absorbing.size();
        for (GeneratorBlockEntity generator : absorbing) {
            double share = Math.min(generator.wantedSU(), spare / left);
            spare -= share;
            left--;
            float applied = (float) (share / Math.abs(generator.getTheoreticalSpeed()));
            members.put(generator, applied);
            generator.assignLoad((float) share, applied);
        }
    }
}
