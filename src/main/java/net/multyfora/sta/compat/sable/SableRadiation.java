package net.multyfora.sta.compat.sable;

import java.util.ArrayList;
import java.util.List;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;

import net.multyfora.sta.radiation.ContraptionSources;
import net.multyfora.sta.radiation.Emission;
import net.multyfora.sta.radiation.MovingFrame;
import net.multyfora.sta.radiation.RadiationConfig;
import net.multyfora.sta.radiation.RadiationSources;
import net.multyfora.sta.radiation.SourceCache;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SableRadiation {

    private record Frame(ServerLevel level, Pose3dc pose, AABB bounds) implements MovingFrame {

        @Override
        public Vec3 toLocal(Vec3 world) {
            return pose.transformPositionInverse(world);
        }

        @Override
        public BlockState blockAt(BlockPos local) {
            return level.isLoaded(local) ? level.getBlockState(local) : null;
        }
    }

    private SableRadiation() {
    }

    static void sources(ServerLevel level, AABB area, List<SourceCache.Point> into) {
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(area))) {
            if (subLevel.isRemoved()) {
                continue;
            }
            Pose3dc pose = subLevel.logicalPose();
            AABB local = local(area, pose);
            List<SourceCache.Point> found = new ArrayList<>();
            int minY = Math.max(level.getMinBuildHeight(), Mth.floor(local.minY));
            int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(local.maxY));
            for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                if (chunk == null || !overlaps(chunk.getPos(), local)) {
                    continue;
                }
                if (minY <= maxY) {
                    for (int index = chunk.getSectionIndex(minY); index <= chunk.getSectionIndex(maxY); index++) {
                        found.addAll(SourceCache.blocks(level, chunk, index));
                    }
                }
                found.addAll(SourceCache.blockEntities(level, chunk));
            }
            if (RadiationConfig.itemSources()) {
                long now = level.getGameTime();
                for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, local)) {
                    Emission emission = RadiationSources.stack(entity.getItem(), now);
                    if (!emission.isEmpty()) {
                        found.add(new SourceCache.Point(entity.position().add(0.0D, 0.1D, 0.0D), emission));
                    }
                }
            }
            ContraptionSources.sources(level, local, ContraptionSources.Placement.WORLD, found);
            for (SourceCache.Point point : found) {
                into.add(new SourceCache.Point(pose.transformPosition(point.pos()), point.emission()));
            }
        }
    }

    static void frames(ServerLevel level, AABB area, List<MovingFrame> into) {
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(area))) {
            if (subLevel.isRemoved()) {
                continue;
            }
            Pose3dc pose = subLevel.logicalPose();
            BoundingBox3dc box = subLevel.boundingBox();
            into.add(new Frame(level, pose, new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(),
                    box.maxZ())));
            ContraptionSources.frames(level, local(area, pose),
                    new ContraptionSources.Placement(pose::transformPosition, pose::transformPositionInverse), into);
        }
    }

    private static AABB local(AABB area, Pose3dc pose) {
        BoundingBox3d box = new BoundingBox3d(area).transformInverse(pose);
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static boolean overlaps(ChunkPos chunk, AABB box) {
        return chunk.getMaxBlockX() + 1 > box.minX && chunk.getMinBlockX() < box.maxX
                && chunk.getMaxBlockZ() + 1 > box.minZ && chunk.getMinBlockZ() < box.maxZ;
    }
}
