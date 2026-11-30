package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Shielding {

    public enum Material {
        AIR,
        FOLIAGE,
        GLASS,
        WOOD,
        WATER,
        EARTH,
        STONE,
        CONCRETE,
        METAL;

        public double weight() {
            return switch (this) {
                case AIR -> 0.0D;
                case FOLIAGE -> RadiationConfig.weightFoliage();
                case GLASS -> RadiationConfig.weightGlass();
                case WOOD -> RadiationConfig.weightWood();
                case WATER -> RadiationConfig.weightWater();
                case EARTH -> RadiationConfig.weightEarth();
                case STONE -> RadiationConfig.weightStone();
                case CONCRETE -> RadiationConfig.weightConcrete();
                case METAL -> RadiationConfig.weightMetal();
            };
        }
    }

    private static final Map<Block, Material> MATERIALS = new ConcurrentHashMap<>();
    private static final int MAX_VERTICAL = 96;
    private static final double CUTOFF_DEPTH = 14.0D;
    private static final int HORIZONTAL_REACH = 8;
    private static final double[][] DIRECTIONS = new double[8][];
    private static final double UP_SHARE = 0.3D;
    private static final double OPEN_DEPTH = 0.1D;

    static {
        for (int i = 0; i < DIRECTIONS.length; i++) {
            double angle = i * Math.PI / 4.0D;
            DIRECTIONS[i] = new double[] {Math.cos(angle), Math.sin(angle)};
        }
    }

    private Shielding() {
    }

    public static void invalidate() {
        MATERIALS.clear();
    }

    public static Material material(BlockState state) {
        if (state.isAir()) {
            return Material.AIR;
        }
        return MATERIALS.computeIfAbsent(state.getBlock(), block -> classify(block.defaultBlockState()));
    }

    private static Material classify(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof LiquidBlock) {
            return Material.WATER;
        }
        if (block == Blocks.BARRIER || block == Blocks.LIGHT) {
            return Material.AIR;
        }
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (path.endsWith("_concrete") || block == Blocks.OBSIDIAN || block == Blocks.CRYING_OBSIDIAN
                || block == Blocks.REINFORCED_DEEPSLATE) {
            return Material.CONCRETE;
        }
        if (block instanceof LeavesBlock) {
            return Material.FOLIAGE;
        }
        SoundType sound = state.getSoundType();
        if (sound == SoundType.METAL || sound == SoundType.NETHERITE_BLOCK || sound == SoundType.COPPER
                || sound == SoundType.ANVIL || sound == SoundType.CHAIN || sound == SoundType.COPPER_BULB
                || sound == SoundType.COPPER_GRATE || sound == SoundType.HEAVY_CORE
                || sound == SoundType.LANTERN) {
            return Material.METAL;
        }
        if (hasNoCollision(state)) {
            return Material.AIR;
        }
        if (sound == SoundType.GLASS) {
            return Material.GLASS;
        }
        if (sound == SoundType.WOOD || sound == SoundType.BAMBOO_WOOD || sound == SoundType.CHERRY_WOOD
                || sound == SoundType.NETHER_WOOD || sound == SoundType.STEM || sound == SoundType.BAMBOO
                || sound == SoundType.SCAFFOLDING || sound == SoundType.LADDER) {
            return Material.WOOD;
        }
        if (sound == SoundType.WOOL || sound == SoundType.SNOW || sound == SoundType.MOSS
                || sound == SoundType.AZALEA_LEAVES || sound == SoundType.HONEY_BLOCK
                || sound == SoundType.SLIME_BLOCK) {
            return Material.FOLIAGE;
        }
        if (sound == SoundType.GRAVEL || sound == SoundType.SAND || sound == SoundType.SOUL_SAND
                || sound == SoundType.SOUL_SOIL || sound == SoundType.GRASS || sound == SoundType.ROOTED_DIRT
                || sound == SoundType.MUD || sound == SoundType.MUDDY_MANGROVE_ROOTS
                || sound == SoundType.POWDER_SNOW || sound == SoundType.CORAL_BLOCK) {
            return Material.EARTH;
        }
        return Material.STONE;
    }

    private static boolean hasNoCollision(BlockState state) {
        try {
            return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static double weight(BlockState state) {
        Material material = material(state);
        if (material == Material.AIR) {
            return 0.0D;
        }
        double weight = material.weight();
        Block block = state.getBlock();
        if (block instanceof SlabBlock) {
            return state.getValue(SlabBlock.TYPE) == SlabType.DOUBLE ? weight : weight * 0.5D;
        }
        if (block instanceof StairBlock) {
            return weight * 0.75D;
        }
        if (block instanceof IronBarsBlock) {
            return weight * 0.15D;
        }
        if (block instanceof WallBlock || block instanceof FenceBlock) {
            return weight * 0.4D;
        }
        if (block instanceof DoorBlock || block instanceof TrapDoorBlock) {
            return weight * 0.5D;
        }
        if (block instanceof CarpetBlock) {
            return weight * 0.1D;
        }
        return weight;
    }

    public static double transmission(double depth, RadiationType type) {
        if (depth <= 0.0D) {
            return 1.0D;
        }
        double tau = depth * RadiationConfig.gammaPerWeight() * type.attenuationFactor();
        return Math.max(Math.exp(-tau), RadiationConfig.leakage());
    }

    public static List<MovingFrame> frames(ServerLevel level, AABB area) {
        List<MovingFrame> frames = new ArrayList<>();
        ContraptionSources.frames(level, area, ContraptionSources.Placement.WORLD, frames);
        SableCompat.radiationFrames(level, area, frames);
        return frames;
    }

    public static double rayDepth(Level level, Vec3 from, Vec3 to) {
        return rayDepth(level, from, to, level instanceof ServerLevel server
                ? frames(server, new AABB(from, to).inflate(0.5D)) : List.of());
    }

    public static double rayDepth(Level level, Vec3 from, Vec3 to, List<MovingFrame> frames) {
        double length = from.distanceTo(to);
        if (length < 0.6D) {
            return 0.0D;
        }
        double depth = march(from, to, length, 0.0D,
                cursor -> level.isLoaded(cursor) ? level.getBlockState(cursor) : null);
        if (frames.isEmpty()) {
            return depth;
        }
        AABB ray = new AABB(from, to).inflate(0.5D);
        for (MovingFrame frame : frames) {
            if (depth > CUTOFF_DEPTH) {
                break;
            }
            if (frame.bounds().intersects(ray)) {
                depth = march(frame.toLocal(from), frame.toLocal(to), length, depth, frame::blockAt);
            }
        }
        return depth;
    }

    private static double march(Vec3 from, Vec3 to, double length, double depth,
            Function<BlockPos, BlockState> blocks) {
        int steps = Math.max(1, (int) Math.ceil(length / 0.5D));
        double step = length / steps;
        BlockPos start = BlockPos.containing(from);
        BlockPos end = BlockPos.containing(to);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < steps; i++) {
            double t = (i + 0.5D) / steps;
            cursor.set(Mth.floor(from.x + (to.x - from.x) * t), Mth.floor(from.y + (to.y - from.y) * t),
                    Mth.floor(from.z + (to.z - from.z) * t));
            if (cursor.equals(start) || cursor.equals(end)) {
                continue;
            }
            BlockState state = blocks.apply(cursor);
            if (state == null) {
                continue;
            }
            depth += weight(state) * step;
            if (depth > CUTOFF_DEPTH) {
                break;
            }
        }
        return depth;
    }

    private static boolean clearToSky(Level level, BlockPos pos) {
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return false;
        }
        return pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
    }

    public static boolean exposed(Level level, BlockPos pos) {
        return clearToSky(level, pos) || overheadDepth(level, pos) < OPEN_DEPTH;
    }

    public static double overheadDepth(Level level, BlockPos head) {
        if (clearToSky(level, head)) {
            return 0.0D;
        }
        BlockPos.MutableBlockPos cursor = head.mutable();
        double depth = 0.0D;
        int top = Math.min(level.getMaxBuildHeight(), head.getY() + MAX_VERTICAL);
        for (int y = head.getY() + 1; y < top; y++) {
            cursor.setY(y);
            if (!level.isLoaded(cursor)) {
                break;
            }
            depth += weight(level.getBlockState(cursor));
            if (depth > CUTOFF_DEPTH) {
                break;
            }
        }
        return depth;
    }

    public static double horizontalDepth(Level level, BlockPos head, double[] direction) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double depth = 0.0D;
        for (int i = 1; i <= HORIZONTAL_REACH; i++) {
            cursor.set(Mth.floor(head.getX() + 0.5D + direction[0] * i), head.getY(),
                    Mth.floor(head.getZ() + 0.5D + direction[1] * i));
            if (!level.isLoaded(cursor)) {
                break;
            }
            depth += weight(level.getBlockState(cursor));
            if (depth > CUTOFF_DEPTH) {
                break;
            }
        }
        return depth;
    }

    public static double groundShine(Level level, BlockPos head) {
        double up = transmission(overheadDepth(level, head), RadiationType.GAMMA);
        double around = 0.0D;
        for (double[] direction : DIRECTIONS) {
            around += transmission(horizontalDepth(level, head, direction), RadiationType.GAMMA);
        }
        around /= DIRECTIONS.length;
        return Math.max(UP_SHARE * up + (1.0D - UP_SHARE) * around, RadiationConfig.leakage());
    }
}
