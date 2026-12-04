package net.multyfora.sta.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.multyfora.sta.particle.StaParticles;

import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.TextElementBuilder;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class PonderFx {

    static final ParticleOptions HOT = new DustParticleOptions(new Vector3f(1.0F, 0.35F, 0.2F), 1.8F);
    static final ParticleOptions COLD = new DustParticleOptions(new Vector3f(0.3F, 0.55F, 1.0F), 1.8F);
    static final ParticleOptions FEED = new DustParticleOptions(new Vector3f(0.4F, 0.95F, 0.55F), 1.6F);
    static final ParticleOptions COOLING = new DustParticleOptions(new Vector3f(0.45F, 0.9F, 0.85F), 1.6F);
    static final ParticleOptions CHERENKOV = new DustParticleOptions(new Vector3f(0.35F, 0.65F, 1.0F), 2.0F);

    private PonderFx() {
    }

    static void plate(CreateSceneBuilder scene) {
        PonderLevel world = scene.getScene().getWorld();
        if (world == null) {
            return;
        }
        BoundingBox bounds = world.getBounds();
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                BlockState state = world.getBlockState(new BlockPos(x, 0, z));
                if (state.is(Blocks.WHITE_CONCRETE) || state.is(Blocks.SNOW_BLOCK)) {
                    minX = Math.min(minX, x);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x);
                    maxZ = Math.max(maxZ, z);
                }
            }
        }
        if (minX > maxX) {
            scene.configureBasePlate(0, 0, bounds.getXSpan());
            return;
        }
        int width = maxX - minX + 1;
        int depth = maxZ - minZ + 1;
        int size = Math.max(width, depth);
        scene.configureBasePlate(minX - (size - width) / 2, minZ - (size - depth) / 2, size);
        int height = height(world, bounds);
        scene.scaleSceneView(Math.min(1.3F, 10.0F / (size + 0.9F * Math.max(0, height - 3) + 1.5F)));
        scene.setSceneOffsetY(-Math.max(0, height - size / 2) / 3.0F);
    }

    private static int height(PonderLevel world, BoundingBox bounds) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = bounds.maxY(); y > 0; y--) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    if (!world.getBlockState(cursor.set(x, y, z)).isAir()) {
                        return y;
                    }
                }
            }
        }
        return 0;
    }

    static int readTicks(String text) {
        int chars = text.replace("%%", "%").length();
        return Math.max(50, 20 + chars * 4 / 3);
    }

    static Line line(CreateSceneBuilder scene, String text) {
        return new Line(scene, text);
    }

    static final class Line {
        private final CreateSceneBuilder scene;
        private final String text;
        private Vec3 at;
        private PonderPalette color;
        private Selection outline;
        private boolean key;
        private boolean near = true;
        private int extra;

        private Line(CreateSceneBuilder scene, String text) {
            this.scene = scene;
            this.text = text;
        }

        Line at(Vec3 at) {
            this.at = at;
            return this;
        }

        Line color(PonderPalette color) {
            this.color = color;
            return this;
        }

        Line outline(Selection outline) {
            this.outline = outline;
            return this;
        }

        Line key() {
            this.key = true;
            return this;
        }

        Line free() {
            this.near = false;
            return this;
        }

        Line longer(int ticks) {
            this.extra += ticks;
            return this;
        }

        int duration() {
            return readTicks(text) + extra;
        }

        int showNoWait() {
            int duration = duration();
            TextElementBuilder builder = outline != null
                    ? scene.overlay().showOutlineWithText(outline, duration)
                    : scene.overlay().showText(duration);
            if (color != null) {
                builder.colored(color);
            }
            builder.text(text);
            if (at != null) {
                builder.pointAt(at);
                if (near) {
                    builder.placeNearTarget();
                }
            } else {
                builder.independent(0);
            }
            if (key) {
                builder.attachKeyFrame();
            }
            return duration;
        }

        void show() {
            scene.idle(showNoWait() + 10);
        }
    }

    static void flow(CreateSceneBuilder scene, ParticleOptions particle, float rate, int ticks, Vec3... points) {
        PonderPalette color = particle == HOT ? PonderPalette.RED
                : particle == COLD ? PonderPalette.BLUE
                : particle == COOLING || particle == FEED ? PonderPalette.GREEN : null;
        if (color != null) {
            path(scene, color, ticks, points);
        }
        for (int i = 0; i + 1 < points.length; i++) {
            Vec3 from = points[i];
            Vec3 to = points[i + 1];
            Vec3 step = to.subtract(from);
            double length = step.length();
            if (length <= 0) {
                continue;
            }
            Vec3 velocity = step.scale(0.08 / length);
            int samples = Math.max(1, (int) Math.round(length));
            for (int s = 0; s < samples; s++) {
                Vec3 at = from.add(step.scale((s + 0.5) / samples));
                scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(particle, velocity), rate * 2,
                        ticks);
            }
        }
    }

    static void pipeFlow(CreateSceneBuilder scene, ParticleOptions particle, float rate, int ticks, Vec3... points) {
        Vec3[] lifted = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) {
            lifted[i] = points[i].add(-0.45, 0.55, -0.45);
        }
        PonderPalette color = particle == HOT ? PonderPalette.RED
                : particle == COLD ? PonderPalette.BLUE
                : PonderPalette.GREEN;
        for (int i = 0; i + 1 < lifted.length; i++) {
            scene.overlay().showBigLine(color, lifted[i], lifted[i + 1], ticks);
        }
        for (int i = 0; i + 1 < lifted.length; i++) {
            Vec3 step = lifted[i + 1].subtract(lifted[i]);
            double length = step.length();
            if (length <= 0) {
                continue;
            }
            Vec3 velocity = step.scale(0.08 / length);
            int samples = Math.max(1, (int) Math.round(length));
            for (int s = 0; s < samples; s++) {
                scene.effects().emitParticles(lifted[i].add(step.scale((s + 0.5) / samples)),
                        scene.effects().simpleParticleEmitter(particle, velocity), rate * 2, ticks);
            }
        }
    }

    static void cloud(CreateSceneBuilder scene, Vec3 at, Vec3 motion, float rate, int ticks) {
        scene.effects().emitParticles(at, scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.CLOUD, motion),
                rate, ticks);
    }

    static void path(CreateSceneBuilder scene, PonderPalette color, int ticks, Vec3... points) {
        for (int i = 0; i + 1 < points.length; i++) {
            scene.overlay().showLine(color, points[i], points[i + 1], ticks);
        }
    }

    static void steam(CreateSceneBuilder scene, Vec3 at, Vec3 motion, float rate, int ticks) {
        scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(StaParticles.STEAM.get(), motion),
                rate, ticks);
    }

    static void sparks(CreateSceneBuilder scene, Vec3 at, float rate, int ticks) {
        scene.effects().emitParticles(at, scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.ELECTRIC_SPARK,
                new Vec3(0, 0.04, 0)), rate, ticks);
    }

    static void glow(CreateSceneBuilder scene, Vec3 centre, double spread, float rate, int ticks) {
        for (int i = 0; i < 9; i++) {
            double ox = ((i % 3) - 1) * spread;
            double oz = ((i / 3) - 1) * spread;
            scene.effects().emitParticles(centre.add(ox, 0, oz), scene.effects().particleEmitterWithinBlockSpace(
                    CHERENKOV, new Vec3(0, 0.02, 0)), rate, ticks);
            scene.effects().emitParticles(centre.add(ox, 0, oz), scene.effects().particleEmitterWithinBlockSpace(
                    ParticleTypes.END_ROD, new Vec3(0, 0.03, 0)), rate * 0.4F, ticks);
        }
    }
}
