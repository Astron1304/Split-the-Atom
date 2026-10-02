package net.multyfora.sta.heat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.saveddata.SavedData;

public class WaterBodySavedData extends SavedData {
    private static final String DATA_NAME = "sta_water_bodies";
    private static final String KEY_FLUID = "Fluid";
    private static final String KEY_MIN = "Min";
    private static final String KEY_MAX = "Max";
    private static final String KEY_COUNT = "BlockCount";
    private static final String KEY_TEMPERATURE = "Temperature";
    private static final String KEY_UNHEATABLE = "Unheatable";
    private static final String KEY_LAST_VALIDATED = "LastValidated";
    private static final String KEY_BOIL_PROGRESS = "BoilProgress";
    private static final String KEY_ORIGIN = "Origin";

    private final Map<String, WaterBody> bodies = new LinkedHashMap<>();

    public WaterBodySavedData() {
    }

    public static WaterBodySavedData get(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(WaterBodySavedData::new, WaterBodySavedData::load), DATA_NAME);
    }

    public Collection<WaterBody> getBodies() {
        return Collections.unmodifiableCollection(bodies.values());
    }

    public List<WaterBody> findAllAt(BlockPos pos, Fluid fluid) {
        List<WaterBody> found = new ArrayList<>();
        for (WaterBody body : bodies.values()) {
            if (body.getFluid() == fluid && body.contains(pos)) {
                found.add(body);
            }
        }
        return found;
    }

    public WaterBody findAt(BlockPos pos, Fluid fluid) {
        WaterBody best = null;
        for (WaterBody body : bodies.values()) {
            if (body.getFluid() != fluid || !body.contains(pos)) {
                continue;
            }
            if (best == null || body.getBlockCount() > best.getBlockCount()) {
                best = body;
            }
        }
        return best;
    }

    public List<WaterBody> findOverlapping(Fluid fluid, int minX, int minY, int minZ, int maxX, int maxY,
            int maxZ) {
        List<WaterBody> found = new ArrayList<>();
        for (WaterBody body : bodies.values()) {
            if (body.getFluid() != fluid) {
                continue;
            }
            if (body.getMaxX() < minX || body.getMinX() > maxX
                    || body.getMaxY() < minY || body.getMinY() > maxY
                    || body.getMaxZ() < minZ || body.getMinZ() > maxZ) {
                continue;
            }
            found.add(body);
        }
        return found;
    }

    public void put(WaterBody body) {
        bodies.put(keyOf(body), body);
        setDirty();
    }

    public void remove(WaterBody body) {
        bodies.remove(keyOf(body));
        setDirty();
    }

    private static String keyOf(WaterBody body) {
        return BuiltInRegistries.FLUID.getKey(body.getFluid())
                + ":" + body.getMinX() + "," + body.getMinY() + "," + body.getMinZ()
                + ":" + body.getMaxX() + "," + body.getMaxY() + "," + body.getMaxZ()
                + "@" + (body.getOrigin() == null ? "none" : body.getOrigin().asLong());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (WaterBody body : bodies.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString(KEY_FLUID, BuiltInRegistries.FLUID.getKey(body.getFluid()).toString());
            entry.putIntArray(KEY_MIN, new int[] {body.getMinX(), body.getMinY(), body.getMinZ()});
            entry.putIntArray(KEY_MAX, new int[] {body.getMaxX(), body.getMaxY(), body.getMaxZ()});
            entry.putInt(KEY_COUNT, body.getBlockCount());
            entry.putDouble(KEY_TEMPERATURE, body.getTemperature());
            entry.putBoolean(KEY_UNHEATABLE, body.isUnheatable());
            entry.putLong(KEY_LAST_VALIDATED, body.getLastValidated());
            if (body.getOrigin() != null) {
                entry.putIntArray(KEY_ORIGIN,
                        new int[] {body.getOrigin().getX(), body.getOrigin().getY(), body.getOrigin().getZ()});
            }
            entry.putDouble(KEY_BOIL_PROGRESS, body.getBoilProgress());
            list.add(entry);
        }
        tag.put("Bodies", list);
        return tag;
    }

    static WaterBodySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        WaterBodySavedData data = new WaterBodySavedData();
        ListTag list = tag.getList("Bodies", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation fluidId = ResourceLocation.tryParse(entry.getString(KEY_FLUID));
            if (fluidId == null) {
                continue;
            }
            var fluid = BuiltInRegistries.FLUID.getOptional(fluidId);
            if (fluid.isEmpty()) {
                continue;
            }

            int[] min = entry.getIntArray(KEY_MIN);
            int[] max = entry.getIntArray(KEY_MAX);
            if (min.length != 3 || max.length != 3) {
                continue;
            }

            WaterBody body = new WaterBody(fluid.get(), min[0], min[1], min[2], max[0], max[1], max[2],
                    entry.getInt(KEY_COUNT), entry.getDouble(KEY_TEMPERATURE),
                    entry.getBoolean(KEY_UNHEATABLE));
            if (entry.contains(KEY_LAST_VALIDATED, Tag.TAG_LONG)) {
                body.setLastValidated(entry.getLong(KEY_LAST_VALIDATED));
            }
            if (entry.contains(KEY_BOIL_PROGRESS, Tag.TAG_DOUBLE)) {
                body.setBoilProgress(entry.getDouble(KEY_BOIL_PROGRESS));
            }
            int[] origin = entry.getIntArray(KEY_ORIGIN);
            if (origin.length == 3) {
                body.setOrigin(new BlockPos(origin[0], origin[1], origin[2]));
            }
            data.bodies.put(data.keyOf(body), body);
        }
        return data;
    }
}
