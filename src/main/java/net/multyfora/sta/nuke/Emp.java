package net.multyfora.sta.nuke;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;

import net.createmod.catnip.data.Couple;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.compat.simulated.SimulatedEmp;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class Emp {

    private static final double MIN_RADIUS = 96.0D;
    private static final double MAX_RADIUS = 640.0D;
    private static final double REACH_PAST_BLAST = 2.0D;
    private static final int DURATION = 240;
    private static final int MAX_SOURCES = 32768;
    private static final double FLICKER = 1.3D;
    private static final int WINDOW = 10;
    private static final double DROPOUT = 0.85D;

    public record Zone(int minX, int minZ, int maxX, int maxZ, double cx, double cy, double cz, double radius,
            double fixed) {

        boolean contains(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }

        double intensity(int x, int y, int z) {
            if (!contains(x, z)) {
                return 0.0D;
            }
            if (fixed >= 0.0D) {
                return fixed;
            }
            double dx = x + 0.5D - cx;
            double dy = y + 0.5D - cy;
            double dz = z + 0.5D - cz;
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz) / radius;
            return d >= 1.0D ? 0.0D : 0.5D + 0.5D * (1.0D - d * d * d * d);
        }

        public static Zone sphere(Vec3 centre, double radius) {
            return new Zone(Mth.floor(centre.x - radius), Mth.floor(centre.z - radius), Mth.floor(centre.x + radius),
                    Mth.floor(centre.z + radius), centre.x, centre.y, centre.z, radius, -1.0D);
        }

        public static Zone plot(int minX, int minZ, int maxX, int maxZ, double intensity) {
            return new Zone(minX, minZ, maxX, maxZ, 0.0D, 0.0D, 0.0D, 1.0D, intensity);
        }
    }

    public static final class Pulse {
        final ResourceKey<Level> dimension;
        final long start;
        final int duration;
        final List<Zone> zones;
        boolean blast;
        final List<BlockPos> sources = new ArrayList<>();
        final Set<Couple<Frequency>> frequencies = new HashSet<>();
        public final List<BlockEntity> devices = new ArrayList<>();
        public final Map<BlockPos, Integer> saved = new java.util.HashMap<>();

        Pulse(ResourceKey<Level> dimension, long start, int duration, List<Zone> zones) {
            this.dimension = dimension;
            this.start = start;
            this.duration = duration;
            this.zones = zones;
        }

        double fade(long now) {
            long age = now - start;
            return age < 0 || age > duration ? 0.0D : Math.sqrt(1.0D - (double) age / duration);
        }

        double intensity(BlockPos pos) {
            double best = 0.0D;
            for (Zone zone : zones) {
                best = Math.max(best, zone.intensity(pos.getX(), pos.getY(), pos.getZ()));
            }
            return best;
        }

        public EmpPayload toPayload() {
            return new EmpPayload(dimension, start, duration, zones);
        }
    }

    private static final List<Pulse> SERVER = new CopyOnWriteArrayList<>();
    private static final List<Pulse> CLIENT = new CopyOnWriteArrayList<>();
    private static volatile boolean active;

    private Emp() {
    }

    public static boolean active() {
        return active;
    }

    private static void refresh() {
        active = !SERVER.isEmpty() || !CLIENT.isEmpty();
    }

    public static double radius(float power) {
        return Mth.clamp(REACH_PAST_BLAST * NukeScale.GLASS * NukeScale.scale(power), MIN_RADIUS, MAX_RADIUS);
    }

    public static void blast(ServerLevel level, Vec3 centre, float power) {
        pulse(level, centre, radius(power)).blast = true;
    }

    public static Pulse pulse(ServerLevel level, Vec3 centre, double radius) {
        List<Zone> zones = new ArrayList<>();
        zones.add(Zone.sphere(centre, radius));
        List<LevelChunk> chunks = new ArrayList<>();
        int c0x = SectionPos.blockToSectionCoord(centre.x - radius);
        int c1x = SectionPos.blockToSectionCoord(centre.x + radius);
        int c0z = SectionPos.blockToSectionCoord(centre.z - radius);
        int c1z = SectionPos.blockToSectionCoord(centre.z + radius);
        for (int cx = c0x; cx <= c1x; cx++) {
            for (int cz = c0z; cz <= c1z; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null) {
                    chunks.add(chunk);
                }
            }
        }
        SableCompat.empZones(level, centre, radius, zones, chunks);
        Pulse pulse = new Pulse(level.dimension(), level.getGameTime(), DURATION, List.copyOf(zones));
        collect(level, pulse, chunks);
        SERVER.add(pulse);
        refresh();
        PacketDistributor.sendToPlayersInDimension(level, pulse.toPayload());
        return pulse;
    }

    private static void collect(ServerLevel level, Pulse pulse, List<LevelChunk> chunks) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (LevelChunk chunk : chunks) {
            LevelChunkSection[] sections = chunk.getSections();
            int baseX = chunk.getPos().getMinBlockX();
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int s = 0; s < sections.length && pulse.sources.size() < MAX_SOURCES; s++) {
                LevelChunkSection section = sections[s];
                if (section.hasOnlyAir() || !section.maybeHas(BlockState::isSignalSource)) {
                    continue;
                }
                int baseY = level.getSectionYFromSectionIndex(s) << 4;
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            if (section.getBlockState(x, y, z).isSignalSource()) {
                                cursor.set(baseX + x, baseY + y, baseZ + z);
                                if (pulse.intensity(cursor) > 0.0D && !shielded(level, cursor)) {
                                    pulse.sources.add(cursor.immutable());
                                }
                            }
                        }
                    }
                }
            }
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (pulse.intensity(be.getBlockPos()) > 0.0D && SimulatedEmp.accepts(be)) {
                    pulse.devices.add(be);
                }
            }
        }
        for (Map.Entry<Couple<Frequency>, Set<IRedstoneLinkable>> network
                : Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level).entrySet()) {
            for (IRedstoneLinkable link : network.getValue()) {
                if (link.isAlive() && pulse.intensity(link.getLocation()) > 0.0D) {
                    pulse.frequencies.add(network.getKey());
                    break;
                }
            }
        }
        SimulatedEmp.save(pulse);
    }

    public static double strength(Level level, BlockPos pos) {
        if (!active) {
            return 0.0D;
        }
        List<Pulse> pulses = level.isClientSide ? CLIENT : SERVER;
        double best = 0.0D;
        long now = level.getGameTime();
        for (Pulse pulse : pulses) {
            if (pulse.dimension != level.dimension()) {
                continue;
            }
            double fade = pulse.fade(now);
            if (fade > best) {
                best = Math.max(best, fade * pulse.intensity(pos));
            }
        }
        return best;
    }

    public static boolean flicker(Level level, BlockPos pos, int salt) {
        double strength = strength(level, pos);
        return strength > 0.0D && roll(pos, window(level, pos), salt) < strength * FLICKER && !shielded(level, pos);
    }

    private static boolean shielded(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof CommandBlock) {
                return true;
            }
        }
        return false;
    }

    public static int noise(Level level, BlockPos pos, int salt) {
        return roll(pos, window(level, pos), salt + 31) < DROPOUT ? 0 : 15;
    }

    private static long window(Level level, BlockPos pos) {
        return (level.getGameTime() + Math.floorMod(pos.hashCode(), WINDOW)) / WINDOW;
    }

    private static double roll(BlockPos pos, long time, int salt) {
        long h = pos.asLong() * 0x9E3779B97F4A7C15L + time * 0xC2B2AE3D27D4EB4FL + salt * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (SERVER.isEmpty()) {
            return;
        }
        for (Iterator<Pulse> it = SERVER.iterator(); it.hasNext(); ) {
            Pulse pulse = it.next();
            ServerLevel level = event.getServer().getLevel(pulse.dimension);
            if (level == null) {
                SERVER.remove(pulse);
                continue;
            }
            long now = level.getGameTime();
            if (now - pulse.start > pulse.duration) {
                restore(level, pulse);
                SERVER.remove(pulse);
                continue;
            }
            disturb(level, pulse, pulse.fade(now));
        }
        refresh();
    }

    private static void disturb(ServerLevel level, Pulse pulse, double fade) {
        RandomSource random = level.getRandom();
        int touches = Math.min(pulse.sources.size(), Math.max(8, Math.min(4096, pulse.sources.size() / 4)));
        for (int i = 0; i < touches; i++) {
            BlockPos pos = pulse.sources.get(random.nextInt(pulse.sources.size()));
            if (level.isLoaded(pos)) {
                BlockState state = level.getBlockState(pos);
                level.updateNeighborsAt(pos, state.getBlock());
            }
        }
        if (level.getGameTime() % 2 == 0) {
            Map<Couple<Frequency>, Set<IRedstoneLinkable>> networks = Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level);
            for (Couple<Frequency> key : pulse.frequencies) {
                Set<IRedstoneLinkable> network = networks.get(key);
                if (network == null) {
                    continue;
                }
                for (IRedstoneLinkable link : List.copyOf(network)) {
                    if (link.isAlive() && link.isListening() && random.nextDouble() < 0.5D * fade + 0.1D) {
                        link.setReceivedStrength(random.nextBoolean() ? random.nextInt(16) : 0);
                    }
                }
            }
        }
        SimulatedEmp.disturb(level, pulse, fade, random);
    }

    private static void restore(ServerLevel level, Pulse pulse) {
        for (BlockPos pos : pulse.sources) {
            if (level.isLoaded(pos)) {
                level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
            }
        }
        Map<Couple<Frequency>, Set<IRedstoneLinkable>> networks = Create.REDSTONE_LINK_NETWORK_HANDLER.networksIn(level);
        for (Couple<Frequency> key : pulse.frequencies) {
            Set<IRedstoneLinkable> network = networks.get(key);
            if (network == null) {
                continue;
            }
            for (IRedstoneLinkable link : List.copyOf(network)) {
                if (link.isAlive()) {
                    Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, link);
                    break;
                }
            }
        }
        SimulatedEmp.restore(level, pulse);
    }

    public static void handleClient(EmpPayload payload) {
        CLIENT.add(new Pulse(payload.dimension(), payload.start(), payload.duration(), payload.zones()));
        refresh();
    }

    public static void tickClient(Level level) {
        if (CLIENT.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        CLIENT.removeIf(pulse -> pulse.dimension != level.dimension() || now - pulse.start > pulse.duration);
        refresh();
    }

    public static void clearClient() {
        CLIENT.clear();
        refresh();
    }

    public static void clearBlasts(MinecraftServer server) {
        for (Pulse pulse : SERVER) {
            if (pulse.blast) {
                end(server, pulse);
            }
        }
    }

    public static void end(MinecraftServer server, Pulse pulse) {
        if (SERVER.remove(pulse)) {
            ServerLevel level = server.getLevel(pulse.dimension);
            if (level != null) {
                restore(level, pulse);
            }
        }
        refresh();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER.clear();
        refresh();
    }
}
