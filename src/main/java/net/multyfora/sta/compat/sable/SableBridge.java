package net.multyfora.sta.compat.sable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.joml.Matrix4d;
import org.joml.Vector3d;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.ClientSubLevelAccess;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;

import net.multyfora.sta.nuke.Emp;
import net.multyfora.sta.nuke.NukeEffects;
import net.multyfora.sta.nuke.NukeScale;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

final class SableBridge {

    private static final int SHATTER_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final double MAX_KICK = 60.0D;
    private static final double KICK_PER_PRESSURE = 250.0D;

    private SableBridge() {
    }

    static Vec3 toWorld(Level level, Vec3 pos) {
        SubLevelAccess subLevel = Sable.HELPER.getContaining(level, pos);
        return subLevel == null ? pos : subLevel.logicalPose().transformPosition(pos);
    }

    static Vec3 toWorldNormal(Level level, Vec3 at, Vec3 normal) {
        SubLevelAccess subLevel = Sable.HELPER.getContaining(level, at);
        return subLevel == null ? normal : subLevel.logicalPose().transformNormal(normal);
    }

    static Matrix4d renderMatrix(Level level, Vec3 pos) {
        return Sable.HELPER.getContaining(level, pos) instanceof ClientSubLevelAccess subLevel
                ? subLevel.renderPose().bakeIntoMatrix(new Matrix4d())
                : null;
    }

    static Vec3 toLocal(Level level, Vec3 inside, Vec3 world) {
        SubLevelAccess subLevel = Sable.HELPER.getContaining(level, inside);
        return subLevel == null ? world : subLevel.logicalPose().transformPositionInverse(world);
    }
//im an AI beep boop, hey chatbbt fix tis
    static Vec3 toPlot(Level level, Vec3 world) {
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, around(world, 0.01D))) {
            if (subLevel.isRemoved()) {
                continue;
            }
            Vec3 local = subLevel.logicalPose().transformPositionInverse(world);
            if (Sable.HELPER.getContaining(level, local) == subLevel) {
                return local;
            }
        }
        return world;
    }

    static boolean onSubLevel(Level level, Vec3 pos) {
        return Sable.HELPER.getContaining(level, pos) != null;
    }

    private static BoundingBox3d around(Vec3 centre, double radius) {
        return new BoundingBox3d(centre.x - radius, centre.y - radius, centre.z - radius, centre.x + radius,
                centre.y + radius, centre.z + radius);
    }

    static void push(ServerLevel level, Vec3 centre, float power, double radius, Set<UUID> struck) {
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, around(centre, radius))) {
            if (!(subLevel instanceof ServerSubLevel server) || subLevel.isRemoved()) {
                continue;
            }
            Pose3dc pose = subLevel.logicalPose();
            Vec3 at = JOMLConversion.toMojang(pose.position());
            Vec3 offset = at.subtract(centre);
            double distance = Math.max(offset.length(), 1.0D);
            if (distance > radius || !struck.add(subLevel.getUniqueId())) {
                continue;
            }
            shatter(level, subLevel, centre, power);
            if (subLevel.isRemoved()) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(server);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            double pressure = NukeScale.overpressure(power, distance);
            double kick = Math.min(MAX_KICK, KICK_PER_PRESSURE * pressure);
            double mass = server.getMassTracker().getMass();
            if (kick <= 0.0D || mass <= 0.0D) {
                continue;
            }
            Vec3 direction = offset.scale(1.0D / distance).add(0.0D, 0.35D, 0.0D).normalize();
            Vec3 local = pose.transformNormalInverse(direction.scale(kick * mass));
            handle.applyImpulseAtPoint(new Vector3d(pose.rotationPoint()), JOMLConversion.toJOML(local));
        }
    }

    private static void shatter(ServerLevel level, SubLevel subLevel, Vec3 centre, float power) {
        Pose3dc pose = subLevel.logicalPose();
        RandomSource random = level.getRandom();
        List<BlockPos> broken = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (PlotChunkHolder holder : subLevel.getPlot().getLoadedChunks()) {
            LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }
            LevelChunkSection[] sections = chunk.getSections();
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int s = 0; s < sections.length; s++) {
                LevelChunkSection section = sections[s];
                if (section.hasOnlyAir()) {
                    continue;
                }
                int baseY = level.getSectionYFromSectionIndex(s) << 4;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (state.isAir()) {
                                continue;
                            }
                            cursor.set(baseX + x, baseY + y, baseZ + z);
                            double distance = pose.transformPosition(Vec3.atCenterOf(cursor)).distanceTo(centre);
                            if (NukeEffects.shatters(state, cursor, distance, power, 0.75D + 0.5D * random.nextDouble())) {
                                broken.add(cursor.immutable());
                            }
                        }
                    }
                }
            }
        }
        for (BlockPos pos : broken) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), SHATTER_FLAGS);
        }
    }

    static void empZones(ServerLevel level, Vec3 centre, double radius, List<Emp.Zone> zones, List<LevelChunk> chunks) {
        for (SubLevel subLevel : Sable.HELPER.getAllIntersecting(level, around(centre, radius))) {
            if (subLevel.isRemoved()) {
                continue;
            }
            Vec3 at = JOMLConversion.toMojang(subLevel.logicalPose().position());
            double d = at.distanceTo(centre) / radius;
            double intensity = d >= 1.0D ? 0.25D : Math.max(0.25D, 1.0D - d * d);
            LevelPlot plot = subLevel.getPlot();
            ChunkPos min = plot.getChunkMin();
            ChunkPos max = plot.getChunkMax();
            zones.add(Emp.Zone.plot(min.getMinBlockX(), min.getMinBlockZ(), max.getMaxBlockX(), max.getMaxBlockZ(),
                    intensity));
            for (PlotChunkHolder holder : plot.getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                if (chunk != null) {
                    chunks.add(chunk);
                }
            }
        }
    }

    static UUID launch(ServerLevel level, BlockPos anchor, Collection<BlockPos> blocks, Vec3 velocity, Vec3 spin) {
        if (blocks.isEmpty()) {
            return null;
        }
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos pos : blocks) {
            min = min == null ? pos : BlockPos.min(min, pos);
            max = max == null ? pos : BlockPos.max(max, pos);
        }
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks,
                new BoundingBox3i(min, max));
        if (subLevel == null) {
            return null;
        }
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle != null && handle.isValid()) {
            handle.addLinearAndAngularVelocity(JOMLConversion.toJOML(velocity), JOMLConversion.toJOML(spin));
        }
        return subLevel.getUniqueId();
    }

    static Vec3 position(ServerLevel level, UUID id) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        SubLevel subLevel = container == null ? null : container.getSubLevel(id);
        return subLevel == null || subLevel.isRemoved() ? null
                : JOMLConversion.toMojang(subLevel.logicalPose().position());
    }

    static boolean remove(ServerLevel level, UUID id) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        SubLevel subLevel = container == null ? null : container.getSubLevel(id);
        if (!(subLevel instanceof ServerSubLevel server) || server.isRemoved()) {
            return false;
        }
        if (server.getPlot() instanceof ServerLevelPlot plot) {
            plot.destroyAllBlocks();
        }
        server.markRemoved();
        return true;
    }
}
