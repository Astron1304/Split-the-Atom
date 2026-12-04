package net.multyfora.sta.reactor.chernobyl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.multyfora.sta.radiation.FalloutPlume;
import net.multyfora.sta.radiation.FalloutSavedData;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

final class ChernobylSet {

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final BoundingBox box;
    private final BlockState[] states;
    private final Map<BlockPos, CompoundTag> entities = new HashMap<>();
    private final Set<FalloutPlume> plumes = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<BlockPos> strays = new ArrayList<>();

    private ChernobylSet(BoundingBox box) {
        this.box = box;
        this.states = new BlockState[box.getXSpan() * box.getYSpan() * box.getZSpan()];
    }

    static ChernobylSet capture(ServerLevel level, BoundingBox box) {
        ChernobylSet set = new ChernobylSet(box);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int i = 0;
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    set.states[i++] = state;
                    if (state.hasBlockEntity()) {
                        BlockEntity entity = level.getBlockEntity(cursor);
                        if (entity != null) {
                            set.entities.put(cursor.immutable(), entity.saveWithFullMetadata(level.registryAccess()));
                        }
                    }
                }
            }
        }
        set.plumes.addAll(FalloutSavedData.get(level).plumes());
        return set;
    }

    BoundingBox box() {
        return box;
    }

    void stray(BlockPos pos) {
        if (!box.isInside(pos)) {
            strays.add(pos.immutable());
        }
    }

    int restore(ServerLevel level) {
        AABB area = AABB.of(box).inflate(48.0D);
        for (Entity entity : level.getEntities((Entity) null, area,
                entity -> entity instanceof FallingBlockEntity || entity instanceof ItemEntity)) {
            entity.discard();
        }
        for (BlockPos pos : strays) {
            if (level.isLoaded(pos)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
        strays.clear();
        int changed = 0;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int i = 0;
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    BlockState saved = states[i++];
                    cursor.set(x, y, z);
                    BlockState now = level.getBlockState(cursor);
                    CompoundTag tag = entities.get(cursor);
                    if (now == saved) {
                        if (tag != null && level.getBlockEntity(cursor) instanceof BlockEntity entity
                                && !tag.equals(entity.saveWithFullMetadata(level.registryAccess()))) {
                            entity.loadWithComponents(tag, level.registryAccess());
                            entity.setChanged();
                            level.sendBlockUpdated(cursor, saved, saved, Block.UPDATE_CLIENTS);
                            changed++;
                        }
                        continue;
                    }
                    if (now.hasBlockEntity() || tag != null) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                    level.setBlock(cursor, saved, FLAGS);
                    if (tag != null && level.getBlockEntity(cursor) instanceof BlockEntity entity) {
                        entity.loadWithComponents(tag, level.registryAccess());
                        entity.setChanged();
                        level.sendBlockUpdated(cursor, saved, saved, Block.UPDATE_CLIENTS);
                    }
                    changed++;
                }
            }
        }
        FalloutSavedData fallout = FalloutSavedData.get(level);
        List<FalloutPlume> added = new ArrayList<>();
        for (FalloutPlume plume : fallout.plumes()) {
            if (!plumes.contains(plume)) {
                added.add(plume);
            }
        }
        fallout.forget(added);
        return changed;
    }
}
