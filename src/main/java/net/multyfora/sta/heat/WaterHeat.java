package net.multyfora.sta.heat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.simibubi.create.foundation.fluid.FluidHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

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
        private final ServerLevel level;
        private final BlockPos pos;

        private final Double kelvin;
        private final Consumer<HeatResult> callback;
        private int deferredAttempts;
        private WaterBodySearch search;

        private Pending(ServerLevel level, BlockPos pos, Double kelvin, Consumer<HeatResult> callback) {
            this.level = level;
            this.pos = pos;
            this.kelvin = kelvin;
            this.callback = callback;
            this.search = WaterBodySearch.begin(level, pos, HeatTuning.MAX_SEARCH_RANGE,
                    HeatTuning.MAX_HEATABLE_BLOCKS);
        }
    }

    private static final Map<ResourceKey<Level>, List<Pending>> PENDING = new HashMap<>();
    private static final Map<ResourceKey<Level>, List<Evaporation>> EVAPORATING = new HashMap<>();

    private static final class TickBudget {
        private int left;

        private TickBudget(int left) {
            this.left = left;
        }

        private boolean take() {
            if (left <= 0) {
                return false;
            }
            left--;
            return true;
        }

        private int spend(int request) {
            int used = Math.min(left, Math.max(0, request));
            left -= used;
            return used;
        }
    }

    private static final class Evaporation {
        private final Fluid fluid;
        private final BlockPos origin;
        private final AABB surface;
        private final WaterBody body;
        private WaterBodySearch search;
        private int cursor;
        private int deferredAttempts;

        private Evaporation(ServerLevel level, WaterBody body) {
            this.body = body;
            this.fluid = body.getFluid();
            this.origin = body.getOrigin();
            this.surface = body.getBounds();
            this.search = restart(level);
        }

        private WaterBodySearch restart(ServerLevel level) {
            cursor = 0;
            return WaterBodySearch.beginCollecting(level, origin, HeatTuning.MAX_SEARCH_RANGE,
                    HeatTuning.MAX_HEATABLE_BLOCKS);
        }

        private boolean locate(ServerLevel level, TickBudget budget) {
            if (search.isDone()) {
                return true;
            }
            int granted = budget.spend(HeatTuning.EVAPORATION_SEARCH_PER_TICK);
            if (granted <= 0) {
                return false;
            }
            switch (search.step(granted)) {
                case RUNNING -> {
                    return false;
                }
                case COMPLETE, TOO_LARGE -> {
                    return true;
                }
                case DEFERRED -> {
                    if (++deferredAttempts > HeatTuning.EVAPORATION_MAX_DEFERRALS) {
                        return true;
                    }
                    search = restart(level);
                    return false;
                }
            }
            return true;
        }

        private boolean clear(ServerLevel level, TickBudget budget, TickBudget particles) {
            List<BlockPos> blocks = search.getWaterBlocks();
            int granted = budget.spend(Math.min(HeatTuning.EVAPORATION_BLOCKS_PER_TICK, blocks.size() - cursor));
            int visited = 0;
            while (cursor < blocks.size() && visited < granted) {
                BlockPos pos = blocks.get(cursor++);
                visited++;
                if (!level.isLoaded(pos)) {
                    continue;
                }
                if (FluidHelper.convertToStill(level.getFluidState(pos).getType()).isSame(fluid)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    if (particles.take()) {
                        puff(level, pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
                    }
                }
            }
            return cursor >= blocks.size();
        }

        private boolean foundWater() {
            return !search.getWaterBlocks().isEmpty();
        }

        private boolean abandoned() {
            return search.getStatus() == WaterBodySearch.Status.DEFERRED;
        }

        private void restore(ServerLevel level) {
            body.cancelBoil();
            body.setTemperature(Math.min(body.getTemperature(), HeatTuning.BOILING_POINT));
            WaterBodySavedData.get(level).put(body);
        }

        private void puffOver(ServerLevel level) {
            RandomSource random = level.getRandom();
            puff(level,
                    surface.minX + random.nextDouble() * surface.getXsize(),
                    surface.maxY,
                    surface.minZ + random.nextDouble() * surface.getZsize());
        }
    }

    private static void puff(ServerLevel level, double x, double y, double z) {
        level.sendParticles(ParticleTypes.WHITE_SMOKE, x, y, z, 1, 0.25D, 0.1D, 0.25D, 0.02D);
    }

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
        enqueue(new Pending(level, pos.immutable(), kelvin, callback));
    }

    public static void revalidate(ServerLevel level, BlockPos pos, Consumer<HeatResult> callback) {
        WaterBody cached = getCachedBody(level, pos);
        if (cached != null && cached.isFresh(level.getGameTime(), HeatTuning.REVALIDATE_INTERVAL)) {
            callback.accept(new HeatResult.Inspected(cached));
            return;
        }
        inspect(level, pos, callback);
    }

    public static void inspect(ServerLevel level, BlockPos pos, Consumer<HeatResult> callback) {
        enqueue(new Pending(level, pos.immutable(), null, callback));
    }

    private static void enqueue(Pending entry) {
        List<Pending> pending = PENDING.computeIfAbsent(entry.level.dimension(), key -> new ArrayList<>());
        if (pending.size() >= HeatTuning.MAX_PENDING_SEARCHES) {
            entry.callback.accept(new HeatResult.Deferred(entry.pos));
            return;
        }
        pending.add(entry);
    }

    public static void clearPending(ServerLevel level) {
        PENDING.remove(level.dimension());
        EVAPORATING.remove(level.dimension());
    }

    public static void tick(ServerLevel level) {
        tickPendingSearches(level);
        updateBodies(level);
        tickConduction(level);
        tickEvaporation(level);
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

        TickBudget search = new TickBudget(budget);
        int share = Math.max(1, budget / pending.size());

        List<Runnable> finished = new ArrayList<>();
        for (Iterator<Pending> iterator = pending.iterator(); iterator.hasNext();) {
            Pending entry = iterator.next();
            switch (entry.search.step(search.spend(share))) {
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

        List<WaterBody> ghosts = new ArrayList<>();
        overlapping.removeIf(body -> {
            if (stillFilled(level, body)) {
                return false;
            }
            ghosts.add(body);
            return true;
        });
        for (WaterBody ghost : ghosts) {
            data.remove(ghost);
        }

        WaterBody largest = null;
        for (WaterBody body : overlapping) {
            if (isForeignEnclosure(body, found)) {
                continue;
            }
            if (largest == null || body.getBlockCount() > largest.getBlockCount()) {
                largest = body;
            }
        }

        double heat = 0.0D;
        long accounted = 0L;
        for (WaterBody body : overlapping) {
            if (isForeignEnclosure(body, found)) {
                continue;
            }
            if (body != largest && largest != null && largest.encloses(body)) {
                continue;
            }
            heat += body.getTemperature() * body.getBlockCount();
            accounted += body.getBlockCount();
        }

        int total = found.getBlockCount();
        if (total <= 0) {
            found.setTemperature(ambient);
        } else if (accounted > total) {
            found.setTemperature(largest == null ? ambient : largest.getTemperature());
        } else {
            found.setTemperature((heat + ambient * (total - accounted)) / total);
        }
        found.setLastValidated(level.getGameTime());

        for (WaterBody body : overlapping) {
            if (isForeignEnclosure(body, found)) {
                continue;
            }
            if (body.getBoilProgress() > found.getBoilProgress()) {
                found.setBoilProgress(body.getBoilProgress());
            }
        }

        for (WaterBody body : overlapping) {
            data.remove(body);
        }
        data.put(found);
        return found;
    }

    private static boolean isForeignEnclosure(WaterBody body, WaterBody found) {
        return body.encloses(found) && !found.encloses(body);
    }

    private static boolean stillFilled(ServerLevel level, WaterBody body) {
        BlockPos origin = body.getOrigin();
        if (origin == null) {
            return false;
        }
        if (matchesFluid(level, body, origin)) {
            return true;
        }
        AABB box = body.getBounds();
        double spanX = box.getXsize() - 1.0D;
        double spanY = box.getYsize() - 1.0D;
        double spanZ = box.getZsize() - 1.0D;
        for (int i = 1; i < 8; i++) {
            BlockPos probe = new BlockPos(
                    (int) Math.floor(box.minX + ((i >> 0) & 1) * spanX),
                    (int) Math.floor(box.minY + ((i >> 1) & 1) * spanY),
                    (int) Math.floor(box.minZ + ((i >> 2) & 1) * spanZ));
            if (matchesFluid(level, body, probe)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesFluid(ServerLevel level, WaterBody body, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return true;
        }
        return FluidHelper.convertToStill(level.getFluidState(pos).getType()).isSame(body.getFluid());
    }

    private static void updateBodies(ServerLevel level) {
        WaterBodySavedData data = WaterBodySavedData.get(level);
        double ambient = HeatTuning.AMBIENT_TEMPERATURE;
        double rate = HeatTuning.COOLING_RATE;
        boolean changed = false;
        List<WaterBody> finished = new ArrayList<>();
        TickBudget particles = new TickBudget(HeatTuning.BOILING_PARTICLE_BUDGET);

        for (WaterBody body : data.getBodies()) {
            if (body.getBlockCount() <= 0 || body.isUnheatable()) {
                continue;
            }

            double reading = body.getTemperature();
            boolean aboveMark = reading > HeatTuning.BOILING_POINT
                    || (reading == HeatTuning.BOILING_POINT && body.isBoiling());
            if (aboveMark && body.canBoil()) {
                double superheat = Math.max(0.0D, reading - HeatTuning.BOILING_POINT);
                double step = HeatTuning.BOIL_PROGRESS_PER_TICK
                        * (1.0D + superheat / HeatTuning.BOIL_SUPERHEAT_SCALE);
                body.spendSuperheat(step);
                changed = true;
                if (body.advanceBoil(step) < 1.0D) {
                    puff(level, body, particles);
                } else {
                    finished.add(body);
                }
                continue;
            }

            double progressBefore = body.getBoilProgress();
            body.cancelBoil();
            if (body.getBoilProgress() != progressBefore) {
                changed = true;
            }
            if (rate > 0.0D) {
                changed |= body.cool(rate, ambient) != 0.0D;
            }
        }

        for (WaterBody body : finished) {
            data.remove(body);
            beginEvaporation(level, body);
        }
        pruneVanished(level, data);
        if (changed) {
            data.setDirty();
        }
    }

    private static void pruneVanished(ServerLevel level, WaterBodySavedData data) {
        List<WaterBody> vanished = null;
        for (WaterBody body : data.getBodies()) {
            if (body.getBlockCount() <= 0 || body.getBoilProgress() > 0.0D) {
                continue;
            }
            if (body.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE) {
                continue;
            }
            if (stillFilled(level, body)) {
                continue;
            }
            if (vanished == null) {
                vanished = new ArrayList<>();
            }
            vanished.add(body);
        }
        if (vanished == null) {
            return;
        }
        for (WaterBody body : vanished) {
            data.remove(body);
        }
    }

    private static void puff(ServerLevel level, WaterBody body, TickBudget particles) {
        if (!particles.take()) {
            return;
        }
        AABB surface = body.getBounds();
        RandomSource random = level.getRandom();
        double x = surface.minX + random.nextDouble() * surface.getXsize();
        double z = surface.minZ + random.nextDouble() * surface.getZsize();
        puff(level, x, surface.maxY, z);
    }

    private static void beginEvaporation(ServerLevel level, WaterBody body) {
        if (!body.canBoil()) {
            return;
        }
        EVAPORATING.computeIfAbsent(level.dimension(), key -> new ArrayList<>())
                .add(new Evaporation(level, body));
    }

    private static void tickEvaporation(ServerLevel level) {
        List<Evaporation> jobs = EVAPORATING.get(level.dimension());
        if (jobs == null || jobs.isEmpty()) {
            return;
        }

        TickBudget search = new TickBudget(HeatTuning.EVAPORATION_SEARCH_PER_TICK);
        TickBudget clearing = new TickBudget(HeatTuning.EVAPORATION_BLOCKS_PER_TICK);
        TickBudget particles = new TickBudget(HeatTuning.EVAPORATION_PARTICLE_BUDGET);

        for (Iterator<Evaporation> iterator = jobs.iterator(); iterator.hasNext();) {
            Evaporation job = iterator.next();
            if (!job.locate(level, search)) {
                continue;
            }
            if (job.abandoned()) {
                iterator.remove();
                job.restore(level);
                continue;
            }
            if (!job.clear(level, clearing, particles)) {
                continue;
            }

            iterator.remove();
            if (!job.foundWater()) {
                job.puffOver(level);
            }
        }

        if (jobs.isEmpty()) {
            EVAPORATING.remove(level.dimension());
        }
    }
}
