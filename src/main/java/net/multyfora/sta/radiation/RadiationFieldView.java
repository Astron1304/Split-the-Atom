package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class RadiationFieldView {

    private static final int SLICES = 10;
    private static final int DRAW_INTERVAL = 10;
    private static final int MAX_SAMPLES = 6000;
    private static final int FIELD_SOURCES = 24;
    private static final double LOG_LOW = Math.log10(1.0E-6D);
    private static final double LOG_HIGH = Math.log10(10.0D);
    private static final float[][] GRADIENT = {
            {0.20F, 0.45F, 1.00F},
            {0.15F, 0.95F, 0.55F},
            {0.85F, 1.00F, 0.20F},
            {1.00F, 0.62F, 0.10F},
            {1.00F, 0.15F, 0.10F},
            {0.95F, 0.20F, 1.00F},
    };

    private static final Map<UUID, View> VIEWS = new HashMap<>();

    private RadiationFieldView() {
    }

    private static final class View {
        final ServerLevel level;
        final int radius;
        final double threshold;
        final long endTick;
        final List<BlockPos> offsets = new ArrayList<>();
        final BlockPos[] positions;
        final double[] rates;
        BlockPos centre;
        List<SourceCache.Point> sources = List.of();
        List<MovingFrame> frames = List.of();
        int slice;
        int age;

        View(ServerLevel level, BlockPos centre, int radius, double threshold, long endTick) {
            this.level = level;
            this.centre = centre;
            this.radius = radius;
            this.threshold = threshold;
            this.endTick = endTick;
            int step = 1;
            while (count(radius, step) > MAX_SAMPLES) {
                step++;
            }
            double reach = (radius + 0.5D) * (radius + 0.5D);
            for (int dx = -radius; dx <= radius; dx += step) {
                for (int dy = -radius; dy <= radius; dy += step) {
                    for (int dz = -radius; dz <= radius; dz += step) {
                        if (dx * dx + dy * dy + dz * dz <= reach) {
                            offsets.add(new BlockPos(dx, dy, dz));
                        }
                    }
                }
            }
            positions = new BlockPos[offsets.size()];
            rates = new double[offsets.size()];
        }

        private static int count(int radius, int step) {
            int across = 2 * (radius / step) + 1;
            return (int) (across * across * across * 0.53D);
        }
    }

    public static int start(ServerPlayer player, int radius, int seconds, double threshold) {
        ServerLevel level = player.serverLevel();
        View view = new View(level, player.blockPosition(), radius, threshold,
                level.getGameTime() + seconds * 20L);
        view.sources = sources(view);
        view.frames = frames(view);
        sample(view, 0, view.offsets.size());
        VIEWS.put(player.getUUID(), view);
        double peak = 0.0D;
        BlockPos peakPos = view.centre;
        for (int i = 0; i < view.rates.length; i++) {
            if (view.rates[i] > peak) {
                peak = view.rates[i];
                peakPos = view.positions[i];
            }
        }
        player.sendSystemMessage(Component.translatable("commands.sta.radiation.field.started", radius, seconds,
                view.sources.size(), RadiationFormat.rateComponent(peak),
                peakPos.getX(), peakPos.getY(), peakPos.getZ()));
        player.sendSystemMessage(Component.translatable("commands.sta.radiation.field.legend",
                RadiationFormat.rate(threshold)));
        return view.offsets.size();
    }

    public static boolean stop(ServerPlayer player) {
        return VIEWS.remove(player.getUUID()) != null;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (VIEWS.isEmpty()) {
            return;
        }
        VIEWS.entrySet().removeIf(entry -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            View view = entry.getValue();
            if (player == null || player.serverLevel() != view.level || view.level.getGameTime() > view.endTick) {
                return true;
            }
            tick(player, view);
            return false;
        });
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        VIEWS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        VIEWS.clear();
    }

    private static void tick(ServerPlayer player, View view) {
        if (view.slice == 0) {
            view.centre = player.blockPosition();
            view.sources = sources(view);
            view.frames = frames(view);
        }
        int size = view.offsets.size();
        sample(view, size * view.slice / SLICES, size * (view.slice + 1) / SLICES);
        view.slice = (view.slice + 1) % SLICES;

        if (view.age++ % DRAW_INTERVAL != 0) {
            return;
        }
        for (int i = 0; i < size; i++) {
            double rate = view.rates[i];
            if (rate < view.threshold) {
                continue;
            }
            double t = Mth.clamp((Math.log10(rate) - LOG_LOW) / (LOG_HIGH - LOG_LOW), 0.0D, 1.0D);
            BlockPos pos = view.positions[i];
            DustParticleOptions dust = new DustParticleOptions(colour(t), (float) (0.35D + 0.75D * t));
            view.level.sendParticles(player, dust, true, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void sample(View view, int from, int to) {
        for (int i = from; i < to; i++) {
            view.positions[i] = view.centre.offset(view.offsets.get(i));
            view.rates[i] = rateAt(view, view.positions[i]);
        }
    }

    private static Vector3f colour(double t) {
        double scaled = t * (GRADIENT.length - 1);
        int index = Math.min((int) scaled, GRADIENT.length - 2);
        float f = (float) (scaled - index);
        float[] a = GRADIENT[index];
        float[] b = GRADIENT[index + 1];
        return new Vector3f(Mth.lerp(f, a[0], b[0]), Mth.lerp(f, a[1], b[1]), Mth.lerp(f, a[2], b[2]));
    }

    private static List<SourceCache.Point> sources(View view) {
        if (!RadiationConfig.itemSources() && !RadiationConfig.blockSources()) {
            return List.of();
        }
        return RadiationExposure.gather(view.level, Vec3.atCenterOf(view.centre),
                view.radius + RadiationConfig.scanRadius(), FIELD_SOURCES);
    }

    private static List<MovingFrame> frames(View view) {
        return Shielding.frames(view.level,
                new AABB(view.centre).inflate(view.radius + RadiationConfig.scanRadius()));
    }

    private static double rateAt(View view, BlockPos pos) {
        ServerLevel level = view.level;
        if (!level.isLoaded(pos)) {
            return 0.0D;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isSolidRender(level, pos)) {
            return 0.0D;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        ExposureReading reading = new ExposureReading();
        if (RadiationConfig.falloutEnabled()) {
            double raw = FalloutSavedData.get(level).rateAt(level, at);
            if (raw > 0.0D) {
                reading.fallout = raw * Shielding.groundShine(level, pos);
            }
        }
        double reachSq = (double) RadiationConfig.scanRadius() * RadiationConfig.scanRadius();
        for (SourceCache.Point point : view.sources) {
            double distanceSq = point.pos().distanceToSqr(at);
            if (distanceSq > reachSq) {
                continue;
            }
            double range = point.emission().range();
            if (range > 0.0D && distanceSq >= range * range) {
                continue;
            }
            double depth = Shielding.rayDepth(level, point.pos(), at, view.frames);
            reading.addPoint(point.emission(), Math.max(Math.sqrt(distanceSq), 0.5D), depth, 1.0D, false);
        }
        return reading.body();
    }
}
