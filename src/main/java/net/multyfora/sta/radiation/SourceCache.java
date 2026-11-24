package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.reactor.corium.CoriumBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

public final class SourceCache {

    public record Point(Vec3 pos, Emission emission) {
    }

    private record Entry(long tick, List<Point> points) {
    }

    private static final long LIFETIME = 40L;
    private static final int MAX_SCANNED_SLOTS = 256;
    private static final long SWEEP_INTERVAL = 600L;
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> SECTIONS = new HashMap<>();
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Entry>> CHUNKS = new HashMap<>();
    private static long lastSweep;

    private SourceCache() {
    }

    public static synchronized void clear() {
        SECTIONS.clear();
        CHUNKS.clear();
    }

    public static synchronized List<Point> blocks(ServerLevel level, LevelChunk chunk, int sectionIndex) {
        long now = level.getGameTime();
        sweep(now);
        int sectionY = chunk.getSectionYFromSectionIndex(sectionIndex);
        long key = SectionPos.asLong(chunk.getPos().x, sectionY, chunk.getPos().z);
        Long2ObjectOpenHashMap<Entry> map = SECTIONS.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        Entry entry = map.get(key);
        if (entry == null || now - entry.tick() > LIFETIME) {
            entry = new Entry(now, scanSection(chunk, chunk.getSections()[sectionIndex], sectionY));
            map.put(key, entry);
        }
        return entry.points();
    }

    public static synchronized List<Point> blockEntities(ServerLevel level, LevelChunk chunk) {
        long now = level.getGameTime();
        sweep(now);
        long key = chunk.getPos().toLong();
        Long2ObjectOpenHashMap<Entry> map = CHUNKS.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        Entry entry = map.get(key);
        if (entry == null || now - entry.tick() > LIFETIME) {
            entry = new Entry(now, scanBlockEntities(level, chunk, now));
            map.put(key, entry);
        }
        return entry.points();
    }

    private static void sweep(long now) {
        if (now - lastSweep < SWEEP_INTERVAL && now >= lastSweep) {
            return;
        }
        lastSweep = now;
        for (Long2ObjectOpenHashMap<Entry> map : SECTIONS.values()) {
            map.values().removeIf(entry -> now - entry.tick() > LIFETIME * 4L || entry.tick() > now);
        }
        for (Long2ObjectOpenHashMap<Entry> map : CHUNKS.values()) {
            map.values().removeIf(entry -> now - entry.tick() > LIFETIME * 4L || entry.tick() > now);
        }
    }

    private static List<Point> scanSection(LevelChunk chunk, LevelChunkSection section, int sectionY) {
        if (!RadiationConfig.blockSources() || !RadiationSources.hasBlockSources() || section == null
                || section.hasOnlyAir() || !section.maybeHas(RadiationSources::isRadioactive)) {
            return Collections.emptyList();
        }
        ChunkPos chunkPos = chunk.getPos();
        int baseY = SectionPos.sectionToBlockCoord(sectionY);
        List<Point> points = new ArrayList<>();
        double scale = RadiationConfig.blockScale();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = section.getBlockState(x, y, z);
                    SourceSpec spec = RadiationSources.block(state.getBlock());
                    if (spec == null || state.hasBlockEntity()) {
                        continue;
                    }
                    Emission emission = new Emission();
                    emission.add(spec, scale);
                    points.add(new Point(new Vec3(chunkPos.getMinBlockX() + x + 0.5D, baseY + y + 0.5D,
                            chunkPos.getMinBlockZ() + z + 0.5D), emission));
                }
            }
        }
        return points;
    }

    private static List<Point> scanBlockEntities(ServerLevel level, LevelChunk chunk, long now) {
        List<Point> points = new ArrayList<>();
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            BlockPos pos = entity.getBlockPos();
            Emission emission = new Emission();
            if (entity instanceof WasteDrumBlockEntity drum) {
                RadiationSources.wasteDrum(drum, emission, now);
                if (!emission.isEmpty()) {
                    points.add(new Point(Vec3.atCenterOf(pos), emission));
                }
                continue;
            }
            if (entity instanceof FuelRodBlockEntity rod) {
                if (RadiationConfig.blockSources() && !ReactorContainment.sealed(level, pos)) {
                    RadiationSources.fuelRod(rod, emission, now);
                }
            } else if (entity instanceof CoriumBlockEntity corium) {
                if (RadiationConfig.blockSources() && !ReactorContainment.sealed(level, pos)) {
                    RadiationSources.corium(corium, emission, now);
                }
            } else if (RadiationConfig.blockSources()) {
                SourceSpec spec = RadiationSources.block(entity.getBlockState().getBlock());
                if (spec != null) {
                    emission.add(spec, RadiationConfig.blockScale());
                }
            }
            if (RadiationConfig.itemSources()) {
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos,
                        entity.getBlockState(), entity, null);
                if (handler != null) {
                    int slots = Math.min(handler.getSlots(), MAX_SCANNED_SLOTS);
                    for (int slot = 0; slot < slots; slot++) {
                        ItemStack stack = handler.getStackInSlot(slot);
                        if (!stack.isEmpty()) {
                            RadiationSources.accumulate(stack, emission, 1.0D, 0, now);
                        }
                    }
                }
            }
            if (!emission.isEmpty()) {
                points.add(new Point(Vec3.atCenterOf(pos), emission));
            }
        }
        return points;
    }
}
