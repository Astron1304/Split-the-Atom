package net.multyfora.sta.heat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.simibubi.create.foundation.fluid.FluidHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public final class WaterHeat {

    private static final int MAX_DEFERRED_ATTEMPTS = 3;

    public sealed interface HeatResult {

        record Heated(WaterBody body, double applied) implements HeatResult {
        }

        record Inspected(WaterBody body) implements HeatResult {
        }

        record Unheatable(BlockPos pos, int limit) implements HeatResult {
        }

        record NoFluid(BlockPos pos) implements HeatResult {
        }

        record Deferred(BlockPos pos) implements HeatResult {
        }
    }

    private static final class Pending {
        private final BlockPos pos;

        private final Double kelvin;
        private final Consumer<HeatResult> callback;
        private int deferredAttempts;
        private WaterBodySearch search;

        private Pending(ServerLevel level, BlockPos pos, Double kelvin, Consumer<HeatResult> callback) {
            this.pos = pos;
            this.kelvin = kelvin;
            this.callback = callback;
            this.search = WaterBodySearch.begin(level, pos, HeatTuning.MAX_SEARCH_RANGE,
                    HeatTuning.MAX_HEATABLE_BLOCKS);
        }
    }

    private static final Map<ResourceKey<Level>, List<Pending>> PENDING = new HashMap<>();

    private WaterHeat() {
    }

    public static WaterBody getCachedBody(ServerLevel level, BlockPos pos) {
        FluidState state = level.getFluidState(pos);
        if (state.isEmpty()) {
            return null;
        }

        return WaterBodySavedData.get(level).findAt(pos, FluidHelper.convertToStill(state.getType()));
    }

    public static void heat(ServerLevel level, BlockPos pos, double kelvin, Consumer<HeatResult> callback) {
        PENDING.computeIfAbsent(level.dimension(), key -> new ArrayList<>())
                .add(new Pending(level, pos.immutable(), kelvin, callback));
    }

    public static void revalidate(ServerLevel level, BlockPos pos, Consumer<HeatResult> callback) {
        WaterBody cached = getCachedBody(level, pos);
        if (cached != null && !cached.wasNeverValidated()
                && level.getGameTime() - cached.getLastValidated() < HeatTuning.REVALIDATE_INTERVAL) {
            callback.accept(new HeatResult.Inspected(cached));
            return;
        }
        inspect(level, pos, callback);
    }

    public static void inspect(ServerLevel level, BlockPos pos, Consumer<HeatResult> callback) {
        PENDING.computeIfAbsent(level.dimension(), key -> new ArrayList<>())
                .add(new Pending(level, pos.immutable(), null, callback));
    }

    public static void tick(ServerLevel level) {
        tickPendingSearches(level);
        coolBodies(level);
        tickConduction(level);
    }

    private static void tickConduction(ServerLevel level) {
        int interval = Math.max(1, HeatTuning.CONDUCTION_INTERVAL);
        if (level.getGameTime() % interval != 0) {
            return;
        }
        WaterConduction.tick(level);
    }

    private static void tickPendingSearches(ServerLevel level) {
        List<Pending> pending = PENDING.get(level.dimension());
        if (pending == null || pending.isEmpty()) {
            return;
        }

        int budget = HeatTuning.SEARCH_BLOCKS_PER_TICK;

        List<Runnable> finished = new ArrayList<>();
        for (Iterator<Pending> iterator = pending.iterator(); iterator.hasNext();) {
            Pending entry = iterator.next();
            switch (entry.search.step(budget)) {
                case RUNNING -> {
                }
                case COMPLETE -> {
                    iterator.remove();
                    HeatResult result = finishSearch(level, entry);
                    finished.add(() -> entry.callback.accept(result));
                }
                case TOO_LARGE -> {
                    iterator.remove();
                    HeatResult result = finishTooLargeSearch(level, entry);
                    finished.add(() -> entry.callback.accept(result));
                }
                case DEFERRED -> {
                    if (entry.deferredAttempts >= MAX_DEFERRED_ATTEMPTS) {
                        iterator.remove();
                        HeatResult result = new HeatResult.Deferred(entry.pos);
                        finished.add(() -> entry.callback.accept(result));
                    } else {
                        entry.deferredAttempts++;
                        entry.search = WaterBodySearch.begin(level, entry.pos,
                                HeatTuning.MAX_SEARCH_RANGE, HeatTuning.MAX_HEATABLE_BLOCKS);
                    }
                }
            }
        }

        if (pending.isEmpty()) {
            PENDING.remove(level.dimension());
        }

        for (Runnable callback : finished) {
            callback.run();
        }
    }

    private static HeatResult finishSearch(ServerLevel level, Pending entry) {
        if (entry.search.getBlockCount() == 0) {
            return new HeatResult.NoFluid(entry.pos);
        }

        WaterBody body = reconcile(level, entry.search.toBody(HeatTuning.AMBIENT_TEMPERATURE));

        if (entry.kelvin == null) {
            return new HeatResult.Inspected(body);
        }
        double applied = body.addHeat(entry.kelvin, HeatTuning.MAX_TEMPERATURE);
        return new HeatResult.Heated(body, applied);
    }

    private static HeatResult finishTooLargeSearch(ServerLevel level, Pending entry) {
        Fluid fluid = entry.search.getFluid();
        if (fluid != null) {

            WaterBodySavedData data = WaterBodySavedData.get(level);
            for (WaterBody existing : data.findOverlapping(fluid, entry.search.getMinX(),
                    entry.search.getMinY(), entry.search.getMinZ(), entry.search.getMaxX(),
                    entry.search.getMaxY(), entry.search.getMaxZ())) {
                data.remove(existing);
            }
            WaterBody body = entry.search.toBody(HeatTuning.AMBIENT_TEMPERATURE);
            body.setLastValidated(level.getGameTime());
            data.put(body);
        }
        return new HeatResult.Unheatable(entry.pos, HeatTuning.MAX_HEATABLE_BLOCKS);
    }

    private static WaterBody reconcile(ServerLevel level, WaterBody found) {
        WaterBodySavedData data = WaterBodySavedData.get(level);
        double ambient = HeatTuning.AMBIENT_TEMPERATURE;
        List<WaterBody> overlapping =
                data.findOverlapping(found.getFluid(), found.getMinX(), found.getMinY(), found.getMinZ(),
                        found.getMaxX(), found.getMaxY(), found.getMaxZ());

        WaterBody largest = null;
        for (WaterBody body : overlapping) {
            if (largest == null || body.getBlockCount() > largest.getBlockCount()) {
                largest = body;
            }
        }

        double heat = 0.0D;
        long accounted = 0L;
        if (largest != null) {
            for (WaterBody body : overlapping) {
                if (body != largest && largest.encloses(body)) {

                    continue;
                }
                heat += body.getTemperature() * body.getBlockCount();
                accounted += body.getBlockCount();
            }
        }

        int total = found.getBlockCount();
        if (total <= 0) {
            found.setTemperature(ambient);
        } else if (accounted > total) {

            found.setTemperature(largest == null ? ambient : largest.getTemperature());
        } else {

            long fresh = total - accounted;
            found.setTemperature((heat + ambient * fresh) / total);
        }
        found.setLastValidated(level.getGameTime());

        for (WaterBody body : overlapping) {
            data.remove(body);
        }
        data.put(found);
        return found;
    }

    private static void coolBodies(ServerLevel level) {
        WaterBodySavedData data = WaterBodySavedData.get(level);
        double ambient = HeatTuning.AMBIENT_TEMPERATURE;
        double rate = HeatTuning.COOLING_RATE;
        if (rate <= 0.0D) {
            return;
        }

        boolean changed = false;
        for (WaterBody body : data.getBodies()) {
            changed |= body.cool(rate, ambient) != 0.0D;
        }
        if (changed) {
            data.setDirty();
        }
    }
}
