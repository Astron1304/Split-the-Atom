package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.reactor.corium.CoriumBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ContraptionSources {

    public record Placement(UnaryOperator<Vec3> toWorld, UnaryOperator<Vec3> fromWorld) {

        public static final Placement WORLD = new Placement(UnaryOperator.identity(), UnaryOperator.identity());

        AABB toWorld(AABB box) {
            if (this == WORLD) {
                return box;
            }
            AABB out = null;
            for (int i = 0; i < 8; i++) {
                Vec3 corner = toWorld.apply(new Vec3((i & 1) == 0 ? box.minX : box.maxX,
                        (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
                out = out == null ? new AABB(corner, corner) : out.minmax(new AABB(corner, corner));
            }
            return out;
        }
    }

    private record Local(Vec3 pos, Emission emission) {
    }

    private record Entry(long tick, List<Local> points) {
    }

    private record Frame(AbstractContraptionEntity entity, Contraption contraption, Placement placement, AABB bounds)
            implements MovingFrame {

        @Override
        public Vec3 toLocal(Vec3 world) {
            return entity.toLocalVector(placement.fromWorld().apply(world), 1.0F);
        }

        @Override
        public BlockState blockAt(BlockPos local) {
            StructureBlockInfo info = contraption.getBlocks().get(local);
            return info == null ? Blocks.AIR.defaultBlockState() : info.state();
        }
    }

    private static final long LIFETIME = 40L;
    private static final long SWEEP_INTERVAL = 600L;
    private static final int MAX_SCANNED_SLOTS = 256;
    private static final Map<UUID, Entry> CACHE = new HashMap<>();
    private static long lastSweep;

    private ContraptionSources() {
    }

    public static synchronized void clear() {
        CACHE.clear();
    }

    public static void sources(ServerLevel level, AABB area, Placement placement, List<SourceCache.Point> into) {
        if (!RadiationConfig.itemSources() && !RadiationConfig.blockSources()) {
            return;
        }
        for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class, area)) {
            for (Local local : scanned(level, entity)) {
                Vec3 at = placement.toWorld().apply(entity.toGlobalVector(local.pos(), 1.0F));
                into.add(new SourceCache.Point(at, local.emission()));
            }
        }
    }

    public static void frames(ServerLevel level, AABB area, Placement placement, List<MovingFrame> into) {
        for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class, area)) {
            Contraption contraption = entity.getContraption();
            if (contraption != null && !contraption.getBlocks().isEmpty()) {
                into.add(new Frame(entity, contraption, placement, placement.toWorld(entity.getBoundingBox())));
            }
        }
    }

    private static synchronized List<Local> scanned(ServerLevel level, AbstractContraptionEntity entity) {
        long now = level.getGameTime();
        sweep(now);
        Entry entry = CACHE.get(entity.getUUID());
        if (entry == null || now - entry.tick() > LIFETIME || entry.tick() > now) {
            entry = new Entry(now, scan(level, entity, now));
            CACHE.put(entity.getUUID(), entry);
        }
        return entry.points();
    }

    private static void sweep(long now) {
        if (now - lastSweep < SWEEP_INTERVAL && now >= lastSweep) {
            return;
        }
        lastSweep = now;
        CACHE.values().removeIf(entry -> now - entry.tick() > LIFETIME * 4L || entry.tick() > now);
    }

    private static List<Local> scan(ServerLevel level, AbstractContraptionEntity entity, long now) {
        Contraption contraption = entity.getContraption();
        if (contraption == null) {
            return List.of();
        }
        MountedStorageManager storage = contraption.getStorage();
        Map<BlockPos, MountedItemStorage> storages = storage == null ? Map.of() : storage.getAllItemStorages();
        List<Local> points = new ArrayList<>();
        for (Map.Entry<BlockPos, StructureBlockInfo> block : contraption.getBlocks().entrySet()) {
            BlockPos pos = block.getKey();
            BlockState state = block.getValue().state();
            Emission emission = new Emission();
            BlockEntity loaded = load(level, pos, state, block.getValue().nbt());
            if (loaded instanceof WasteDrumBlockEntity drum) {
                RadiationSources.wasteDrum(drum, emission, now);
            } else {
                if (loaded instanceof FuelRodBlockEntity rod) {
                    if (RadiationConfig.blockSources()) {
                        RadiationSources.fuelRod(rod, emission, now);
                    }
                } else if (loaded instanceof CoriumBlockEntity corium) {
                    if (RadiationConfig.blockSources()) {
                        RadiationSources.corium(corium, emission, now);
                    }
                } else if (RadiationConfig.blockSources()) {
                    SourceSpec spec = RadiationSources.block(state.getBlock());
                    if (spec != null) {
                        emission.add(spec, RadiationConfig.blockScale());
                    }
                }
                MountedItemStorage items = storages.get(pos);
                if (items != null && RadiationConfig.itemSources()) {
                    int slots = Math.min(items.getSlots(), MAX_SCANNED_SLOTS);
                    for (int slot = 0; slot < slots; slot++) {
                        ItemStack stack = items.getStackInSlot(slot);
                        if (!stack.isEmpty()) {
                            RadiationSources.accumulate(stack, emission, 1.0D, 0, now);
                        }
                    }
                }
            }
            if (!emission.isEmpty()) {
                points.add(new Local(Vec3.atCenterOf(pos), emission));
            }
        }
        return points;
    }

    private static BlockEntity load(ServerLevel level, BlockPos pos, BlockState state, CompoundTag nbt) {
        if (nbt == null || !(state.is(SplittheAtom.FUEL_ROD.get()) || state.is(SplittheAtom.CORIUM.get())
                || state.is(SplittheAtom.NUCLEAR_WASTE_DRUM.get()))) {
            return null;
        }
        return BlockEntity.loadStatic(pos, state, nbt, level.registryAccess());
    }
}
