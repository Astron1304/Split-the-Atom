package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

public class FalloutSavedData extends SavedData {

    private static final String DATA_NAME = "sta_fallout";
    private static final String KEY_PLUMES = "Plumes";
    private static final double ALTITUDE_SCALE = 25.0D;

    private final List<FalloutPlume> plumes = new ArrayList<>();
    private boolean changed = true;

    public FalloutSavedData() {
    }

    public static FalloutSavedData get(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(FalloutSavedData::new, FalloutSavedData::load), DATA_NAME);
    }

    public List<FalloutPlume> plumes() {
        return Collections.unmodifiableList(plumes);
    }

    public void add(FalloutPlume plume, long gameTime) {
        plumes.add(plume);
        prune(gameTime);
        changed = true;
        setDirty();
    }

    public int forget(Collection<FalloutPlume> gone) {
        int before = plumes.size();
        plumes.removeIf(plume -> gone.stream().anyMatch(other -> other == plume));
        if (plumes.size() != before) {
            changed = true;
            setDirty();
        }
        return before - plumes.size();
    }

    public int clear() {
        int count = plumes.size();
        plumes.clear();
        changed = true;
        setDirty();
        return count;
    }

    public int prune(long gameTime) {
        int before = plumes.size();
        double cutoff = RadiationConfig.falloutCutoff();
        plumes.removeIf(plume -> plume.peakRate(gameTime) < cutoff);
        int cap = RadiationConfig.maxPlumes();
        if (plumes.size() > cap) {
            plumes.sort((a, b) -> Double.compare(b.peakRate(gameTime), a.peakRate(gameTime)));
            while (plumes.size() > cap) {
                plumes.remove(plumes.size() - 1);
            }
        }
        int removed = before - plumes.size();
        if (removed > 0) {
            changed = true;
            setDirty();
        }
        return removed;
    }

    public boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    public double groundRate(double x, double z, long gameTime) {
        if (plumes.isEmpty() || !RadiationConfig.falloutEnabled()) {
            return 0.0D;
        }
        double sum = 0.0D;
        for (FalloutPlume plume : plumes) {
            sum += plume.rateAt(x, z, gameTime);
        }
        return sum;
    }

    public double freshness(double x, double z, long gameTime) {
        double weighted = 0.0D;
        double total = 0.0D;
        for (FalloutPlume plume : plumes) {
            double rate = plume.rateAt(x, z, gameTime);
            if (rate <= 0.0D) {
                continue;
            }
            double days = (gameTime - plume.startTick()) / (double) RadiationConfig.bioDayTicks();
            weighted += rate * Math.pow(0.5D, days / 8.0D);
            total += rate;
        }
        return total <= 0.0D ? 0.0D : weighted / total;
    }

    public double rateAt(ServerLevel level, Vec3 pos) {
        double ground = groundRate(pos.x, pos.z, level.getGameTime());
        if (ground <= 0.0D) {
            return 0.0D;
        }
        if (!level.hasChunk(Mth.floor(pos.x) >> 4, Mth.floor(pos.z) >> 4)) {
            return ground;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(pos.x), Mth.floor(pos.z));
        double altitude = pos.y - surface;
        if (altitude > 0.0D) {
            double ratio = altitude / ALTITUDE_SCALE;
            ground /= 1.0D + ratio * ratio;
        }
        return ground;
    }

    public double rateAt(ServerLevel level, BlockPos pos) {
        return rateAt(level, Vec3.atCenterOf(pos));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FalloutPlume plume : plumes) {
            list.add(plume.save());
        }
        tag.put(KEY_PLUMES, list);
        return tag;
    }

    public static FalloutSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        FalloutSavedData data = new FalloutSavedData();
        ListTag list = tag.getList(KEY_PLUMES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            data.plumes.add(FalloutPlume.load(list.getCompound(i)));
        }
        return data;
    }
}
