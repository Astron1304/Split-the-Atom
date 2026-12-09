package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RadiationExposure {

    private record Carry(long tick, Vec3 pos, Emission emission) {
    }

    private static final Map<UUID, Carry> CARRIES = new ConcurrentHashMap<>();
    private static final long CARRY_TTL = 200L;

    private RadiationExposure() {
    }

    public static void forget(UUID player) {
        CARRIES.remove(player);
    }

    public static void forgetAll() {
        CARRIES.clear();
    }

    public static Emission carriedBy(ServerPlayer player, boolean atBody) {
        Emission total = new Emission();
        long now = player.level().getGameTime();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) {
            ItemStack stack = inventory.items.get(i);
            if (!stack.isEmpty()) {
                double distance = i == inventory.selected ? RadiationConfig.heldDistance()
                        : RadiationConfig.inventoryDistance();
                total.merge(RadiationSources.stack(stack, now), atBody ? invSquare(distance) : 1.0D);
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (!stack.isEmpty()) {
                total.merge(RadiationSources.stack(stack, now), atBody ? invSquare(RadiationConfig.heldDistance()) : 1.0D);
            }
        }
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                total.merge(RadiationSources.stack(stack, now), atBody ? invSquare(RadiationConfig.wornDistance()) : 1.0D);
            }
        }
        return total;
    }

    public static Emission carriedBy(LivingEntity entity, boolean atBody) {
        if (entity instanceof ServerPlayer player) {
            return carriedBy(player, atBody);
        }
        Emission total = new Emission();
        long now = entity.level().getGameTime();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            double distance = slot.getType() == EquipmentSlot.Type.HAND ? RadiationConfig.heldDistance()
                    : RadiationConfig.wornDistance();
            total.merge(RadiationSources.stack(stack, now), atBody ? invSquare(distance) : 1.0D);
        }
        return total;
    }

    private static double invSquare(double distance) {
        return 1.0D / Math.max(distance * distance, 0.04D);
    }

    public static ExposureReading measure(ServerPlayer player) {
        return measure((LivingEntity) player);
    }

    public static ExposureReading measure(LivingEntity entity) {
        ServerLevel level = (ServerLevel) entity.level();
        ExposureReading reading = new ExposureReading();
        Vec3 chest = entity.position().add(0.0D, entity.getBbHeight() * 0.6D, 0.0D);
        BlockPos head = BlockPos.containing(entity.getEyePosition());

        if (RadiationConfig.falloutEnabled()) {
            double raw = FalloutSavedData.get(level).rateAt(level, chest);
            if (raw > 0.0D) {
                reading.shine = Shielding.groundShine(level, head);
                reading.fallout = raw * reading.shine;
                reading.falloutOutdoor = Shielding.exposed(level, head) ? raw : raw * Math.min(1.0D, reading.shine * 0.5D);
                reading.falloutFreshness = FalloutSavedData.get(level).freshness(chest.x, chest.z, level.getGameTime());
            }
        }

        Emission own = carriedBy(entity, true);
        if (!own.isEmpty()) {
            for (RadiationType type : RadiationType.values()) {
                Emission single = new Emission();
                single.add(type, own.get(type), 1000.0D);
                reading.addPoint(single, 1.0D, 0.0D, 1.0D, true);
            }
            if (entity instanceof ServerPlayer) {
                CARRIES.put(entity.getUUID(), new Carry(level.getGameTime(), chest, carriedBy(entity, false)));
            }
        } else if (entity instanceof ServerPlayer) {
            CARRIES.remove(entity.getUUID());
        }

        long now = level.getGameTime();
        double radius = RadiationConfig.scanRadius();
        List<MovingFrame> frames = Shielding.frames(level, new AABB(chest, chest).inflate(radius * 2.0D));
        for (ServerPlayer other : level.players()) {
            if (other == entity) {
                continue;
            }
            Carry carry = CARRIES.get(other.getUUID());
            if (carry == null || now - carry.tick() > CARRY_TTL) {
                continue;
            }
            double distance = carry.pos().distanceTo(chest);
            if (distance > radius * 2.0D) {
                continue;
            }
            double depth = Shielding.rayDepth(level, carry.pos(), chest, frames);
            ExposureReading part = new ExposureReading();
            part.addPoint(carry.emission(), Math.max(distance, 0.8D), depth, 1.0D, false);
            reading.neighbours += part.world;
            reading.skin += part.skin;
        }

        if (RadiationConfig.itemSources() || RadiationConfig.blockSources()) {
            for (SourceCache.Point point : gather(level, chest)) {
                double distance = point.pos().distanceTo(chest);
                double depth = Shielding.rayDepth(level, point.pos(), chest, frames);
                reading.addPoint(point.emission(), Math.max(distance, 0.5D), depth, 1.0D, false);
            }
        }
        return reading;
    }

    private static List<SourceCache.Point> gather(ServerLevel level, Vec3 center) {
        return gather(level, center, RadiationConfig.scanRadius(), RadiationConfig.maxSources());
    }

    static List<SourceCache.Point> gather(ServerLevel level, Vec3 center, int radius, int maxSources) {
        double radiusSq = (double) radius * radius;
        List<SourceCache.Point> points = new ArrayList<>();
        long now = level.getGameTime();

        AABB box = new AABB(center, center).inflate(radius);
        if (RadiationConfig.itemSources()) {
            for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, box)) {
                if (entity.position().distanceToSqr(center) > radiusSq) {
                    continue;
                }
                Emission emission = RadiationSources.stack(entity.getItem(), now);
                if (!emission.isEmpty()) {
                    points.add(new SourceCache.Point(entity.position().add(0.0D, 0.1D, 0.0D), emission));
                }
            }
        }

        BlockPos origin = BlockPos.containing(center);
        int minY = Math.max(level.getMinBuildHeight(), origin.getY() - radius);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, origin.getY() + radius);
        for (int cx = (origin.getX() - radius) >> 4; cx <= (origin.getX() + radius) >> 4; cx++) {
            for (int cz = (origin.getZ() - radius) >> 4; cz <= (origin.getZ() + radius) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int index = chunk.getSectionIndex(minY); index <= chunk.getSectionIndex(maxY); index++) {
                    collect(SourceCache.blocks(level, chunk, index), center, radiusSq, points);
                }
                collect(SourceCache.blockEntities(level, chunk), center, radiusSq, points);
            }
        }

        List<SourceCache.Point> moving = new ArrayList<>();
        ContraptionSources.sources(level, box, ContraptionSources.Placement.WORLD, moving);
        SableCompat.radiationSources(level, box, moving);
        collect(moving, center, radiusSq, points);

        if (points.size() > maxSources) {
            points.sort(Comparator.comparingDouble((SourceCache.Point p) -> -p.emission().total()
                    / Math.max(p.pos().distanceToSqr(center), 1.0D)));
            return new ArrayList<>(points.subList(0, maxSources));
        }
        return points;
    }

    private static void collect(List<SourceCache.Point> from, Vec3 center, double radiusSq,
            List<SourceCache.Point> into) {
        for (SourceCache.Point point : from) {
            if (point.pos().distanceToSqr(center) <= radiusSq) {
                into.add(point);
            }
        }
    }

    public static double dosePerHourAt(ServerLevel level, Vec3 pos) {
        double raw = FalloutSavedData.get(level).rateAt(level, pos);
        if (raw <= 0.0D) {
            return 0.0D;
        }
        return raw * Shielding.groundShine(level, BlockPos.containing(pos));
    }
}
