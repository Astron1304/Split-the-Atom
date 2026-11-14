package net.multyfora.sta.tower;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.simibubi.create.content.fluids.pipes.AxisPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;

import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import net.neoforged.neoforge.event.level.LevelEvent;

public final class DraftSite {

    private static final Map<Level, List<DraftSite>> SITES = Collections.synchronizedMap(new IdentityHashMap<>());

    private static final ExecutorService SOLVER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "sta-tower-draft");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });

    private static final Direction[] FACES = Direction.values();

    private final Set<BlockPos> sprays = new HashSet<>();
    private final Reference2BooleanOpenHashMap<BlockState> blocking = new Reference2BooleanOpenHashMap<>();
    private DraftSite mergedInto;
    private boolean dead;
    private boolean moved = true;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;

    private int scanX;
    private int scanY;
    private int scanZ;
    private int scanWide;
    private int scanTall;
    private int scanDeep;
    private byte[] scan;
    private int scanRow;
    private int scanTop;
    private int rest;

    private byte[] solvedMask;
    private int[] solvedSources;
    private CompletableFuture<DraftField> job;
    private volatile DraftField field;
    private long lastTick = Long.MIN_VALUE;

    public Object attachment;

    private DraftSite() {
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        List<DraftSite> sites = SITES.remove(event.getLevel());
        if (sites != null) {
            for (DraftSite site : sites) {
                site.dead = true;
            }
        }
    }

    public static DraftSite resolve(DraftSite site, Level level, BlockPos spray) {
        while (site != null && site.mergedInto != null) {
            site = site.mergedInto;
        }
        if (site != null && !site.dead && site.sprays.contains(spray)) {
            return site;
        }
        return join(level, spray.immutable());
    }

    private static DraftSite join(Level level, BlockPos spray) {
        List<DraftSite> sites = SITES.computeIfAbsent(level, key -> new ArrayList<>());
        DraftSite home = null;
        for (Iterator<DraftSite> all = sites.iterator(); all.hasNext();) {
            DraftSite site = all.next();
            if (!site.near(spray)) {
                continue;
            }
            if (home == null) {
                home = site;
            } else {
                home.sprays.addAll(site.sprays);
                site.sprays.clear();
                site.mergedInto = home;
                site.dead = true;
                all.remove();
            }
        }
        if (home == null) {
            home = new DraftSite();
            sites.add(home);
        }
        home.sprays.add(spray);
        home.bound();
        return home;
    }

    public static void leave(DraftSite site, Level level, BlockPos spray) {
        while (site != null && site.mergedInto != null) {
            site = site.mergedInto;
        }
        if (site == null || !site.sprays.remove(spray)) {
            return;
        }
        if (site.sprays.isEmpty()) {
            site.dead = true;
            List<DraftSite> sites = SITES.get(level);
            if (sites != null) {
                sites.remove(site);
            }
        } else {
            site.bound();
        }
    }

    private boolean near(BlockPos pos) {
        int reach = CoolingTowerTuning.DRAFT_LINK;
        return !sprays.isEmpty() && pos.getX() >= minX - reach && pos.getX() <= maxX + reach
                && pos.getY() >= minY - reach && pos.getY() <= maxY + reach
                && pos.getZ() >= minZ - reach && pos.getZ() <= maxZ + reach;
    }

    private void bound() {
        minX = minY = minZ = Integer.MAX_VALUE;
        maxX = maxY = maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : sprays) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }
        moved = true;
    }

    public boolean isDead() {
        return dead;
    }

    public Collection<BlockPos> sprays() {
        return sprays;
    }

    public DraftField field() {
        return field;
    }

    public double centreX() {
        return (minX + maxX + 1) * 0.5D;
    }

    public double centreZ() {
        return (minZ + maxZ + 1) * 0.5D;
    }

    public int baseY() {
        return minY;
    }

    public void tick(Level level) {
        long now = level.getGameTime();
        if (now == lastTick || dead) {
            return;
        }
        lastTick = now;
        if (job != null && job.isDone()) {
            try {
                field = job.join();
            } catch (RuntimeException e) {
                SplittheAtom.LOGGER.warn("Cooling tower draft solve failed", e);
                solvedMask = null;
            }
            job = null;
        }
        if (moved) {
            moved = false;
            begin(level);
        }
        if (rest > 0) {
            if (--rest == 0) {
                begin(level);
            }
            return;
        }
        int cells = scanWide * scanTall * scanDeep;
        int budget = field == null ? CoolingTowerTuning.DRAFT_SCAN_FAST
                : Math.max(2048, cells / CoolingTowerTuning.DRAFT_SCAN_TICKS);
        read(level, Math.max(1, budget / scanWide));
        if (scanRow >= scanTall * scanDeep) {
            finish();
            rest = CoolingTowerTuning.DRAFT_SCAN_REST;
        }
    }

    private void begin(Level level) {
        int margin = CoolingTowerTuning.DRAFT_MARGIN;
        int span = CoolingTowerTuning.DRAFT_MAX_SPAN;
        scanX = minX - margin;
        scanWide = maxX - minX + 1 + 2 * margin;
        if (scanWide > span) {
            scanX += (scanWide - span) / 2;
            scanWide = span;
        }
        scanZ = minZ - margin;
        scanDeep = maxZ - minZ + 1 + 2 * margin;
        if (scanDeep > span) {
            scanZ += (scanDeep - span) / 2;
            scanDeep = span;
        }
        scanY = Math.max(level.getMinBuildHeight(), minY - CoolingTowerTuning.MAX_FALL - 2);
        int top = Math.min(level.getMaxBuildHeight() - 1, maxY + CoolingTowerTuning.DRAFT_HEADROOM);
        scanTall = Math.max(1, top - scanY + 1);
        scan = new byte[scanWide * scanTall * scanDeep];
        scanRow = 0;
        scanTop = 0;
        rest = 0;
    }

    private void read(Level level, int rows) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int end = Math.min(scanTall * scanDeep, scanRow + rows);
        for (; scanRow < end; scanRow++) {
            int y = scanRow / scanDeep;
            int worldY = scanY + y;
            int worldZ = scanZ + scanRow % scanDeep;
            int base = scanRow * scanWide;
            LevelChunk chunk = null;
            int chunkX = Integer.MIN_VALUE;
            for (int x = 0; x < scanWide; x++) {
                int worldX = scanX + x;
                if (worldX >> 4 != chunkX) {
                    chunkX = worldX >> 4;
                    chunk = level.getChunkSource().getChunkNow(chunkX, worldZ >> 4);
                }
                if (chunk == null) {
                    continue;
                }
                BlockState state = chunk.getBlockState(pos.set(worldX, worldY, worldZ));
                if (!state.isAir() && blocks(level, state, pos)) {
                    scan[base + x] = 1;
                    scanTop = Math.max(scanTop, y);
                }
            }
        }
    }

    private boolean blocks(Level level, BlockState state, BlockPos pos) {
        if (blocking.containsKey(state)) {
            return blocking.getBoolean(state);
        }
        boolean blocks = false;
        Block block = state.getBlock();
        if (block instanceof CoolingTowerBasinBlock || block instanceof FluidPipeBlock
                || block instanceof AxisPipeBlock) {
            blocks = true;
        } else if (!(block instanceof CoolingTowerSprayBlock)) {
            blocks = state.isCollisionShapeFullBlock(level, pos);
            for (int i = 0; i < FACES.length && !blocks; i++) {
                blocks = state.isFaceSturdy(level, pos, FACES[i]);
            }
        }
        blocking.put(state, blocks);
        return blocks;
    }

    private void finish() {
        if (job != null) {
            return;
        }
        int tall = Math.min(scanTall, Math.max(scanTop, maxY - scanY) + 1 + CoolingTowerTuning.DRAFT_MARGIN);
        int layer = scanWide * scanDeep;
        byte[] mask = Arrays.copyOf(scan, layer * tall);
        int[] sources = new int[sprays.size()];
        int count = 0;
        for (BlockPos pos : sprays) {
            int x = pos.getX() - scanX;
            int y = pos.getY() - scanY;
            int z = pos.getZ() - scanZ;
            if (x >= 0 && x < scanWide && y >= 0 && y < tall && z >= 0 && z < scanDeep) {
                sources[count++] = y * layer + z * scanWide + x;
            }
        }
        sources = Arrays.copyOf(sources, count);
        Arrays.sort(sources);
        DraftField last = field;
        boolean sameShape = last != null && last.sameShape(scanX, scanY, scanZ, scanWide, tall, scanDeep);
        if (sameShape && Arrays.equals(mask, solvedMask) && Arrays.equals(sources, solvedSources)) {
            return;
        }
        solvedMask = mask.clone();
        solvedSources = sources;
        int x0 = scanX;
        int y0 = scanY;
        int z0 = scanZ;
        int wide = scanWide;
        int deep = scanDeep;
        int[] feed = sources;
        float[] warm = sameShape ? last.potential() : null;
        job = CompletableFuture.supplyAsync(() -> DraftField.solve(x0, y0, z0, wide, tall, deep, mask, feed, warm),
                SOLVER);
    }
}
