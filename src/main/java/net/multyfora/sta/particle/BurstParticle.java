package net.multyfora.sta.particle;

import static net.multyfora.sta.particle.BurstDraw.clamp01;
import static net.multyfora.sta.particle.BurstDraw.ease;
import static net.multyfora.sta.particle.BurstDraw.frac;
import static net.multyfora.sta.particle.BurstDraw.lerp;
import static net.multyfora.sta.particle.BurstDraw.pow;
import static net.multyfora.sta.particle.BurstDraw.quad2;
import static net.multyfora.sta.particle.BurstDraw.tri;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class BurstParticle extends Particle {

    private static final float TWO_PI = (float) (Math.PI * 2.0);
    private static final float HALF_PI = (float) (Math.PI * 0.5);

    private static final int LIFE = 50;
    private static final int SHELL_LIFE = 20;
    private static final int SHELL_EXPAND = 8;
    private static final int RING_LIFE = 34;
    private static final int RING_EXPAND = 13;

    private static final int SHELL_LAT = 10;
    private static final int SHELL_LON = 18;
    private static final int SHELL_STRIDE = SHELL_LON + 1;
    private static final int RING_SEGMENTS = 30;
    private static final int SHARD_COUNT = 16;

    private static final double SHELL_BOXINESS = 0.55;
    private static final float SHELL_PEAK_ALPHA = 0.52F;
    private static final float SHELL_FILL_ALPHA = 0.05F;
    private static final float SHELL_BACK_ALPHA = 0.45F;

    private static final float NOISE_U0 = 0.0F;
    private static final float NOISE_U1 = 0.5F;
    private static final float NOISE_V0 = 0.52F;
    private static final float NOISE_V1 = 0.98F;

    private final float radius;
    private final float halfWidth;
    private final float halfHeight;

    private final float[] shellPos = new float[(SHELL_LAT + 1) * SHELL_STRIDE * 3];
    private final float[] shellAlpha = new float[(SHELL_LAT + 1) * SHELL_STRIDE];
    private final int[] shellLight = new int[(SHELL_LAT + 1) * SHELL_STRIDE];
    private final float[] shellWobble = new float[(SHELL_LAT + 1) * SHELL_STRIDE];
    private final float[] ringRadiusJitter = new float[RING_SEGMENTS];
    private final float[] ringAlphaJitter = new float[RING_SEGMENTS];
    private final List<Shard> shards = new ArrayList<>(SHARD_COUNT);

    private final float[] exScratch = new float[3];
    private final float[] eyScratch = new float[3];

    BurstParticle(ClientLevel level, double x, double y, double z, BurstParticleOptions options) {
        super(level, x, y, z);
        this.radius = Math.max(options.radius(), 1.0F);
        this.halfWidth = Math.max(options.width() * 0.5F, 0.5F);
        this.halfHeight = Math.max(options.height() * 0.5F, 0.5F);
        this.lifetime = LIFE;
        this.hasPhysics = false;

        long seed = Double.doubleToLongBits(x) * 0x9E3779B97F4A7C15L
                + Double.doubleToLongBits(y) * 0xC2B2AE3D27D4EB4FL
                + Double.doubleToLongBits(z) * 0x165667B19E3779F9L
                + Float.floatToIntBits(options.radius());
        this.random.setSeed(seed);

        for (int i = 0; i < shellWobble.length; i++) {
            shellWobble[i] = (random.nextFloat() * 2.0F - 1.0F) * 0.055F;
        }
        for (int i = 0; i < RING_SEGMENTS; i++) {
            ringRadiusJitter[i] = random.nextFloat();
            ringAlphaJitter[i] = 0.55F + random.nextFloat() * 0.45F;
        }
        double cx = x;
        double cy = y + halfHeight;
        double cz = z;
        for (int i = 0; i < SHARD_COUNT; i++) {
            shards.add(new Shard(random, cx, cy, cz, radius));
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return BurstRenderTypes.SHAPE;
    }

    @Override
    public AABB getRenderBoundingBox(float partialTicks) {
        double reach = radius + 12.0D;
        return new AABB(x - reach, y - 1.0D, z - reach, x + reach, y + halfHeight * 2.0D + reach, z + reach);
    }

    @Override
    public void tick() {
        age++;
        if (age >= lifetime) {
            remove();
            return;
        }
        double floorY = y;
        for (Shard shard : shards) {
            shard.xo = shard.x;
            shard.yo = shard.y;
            shard.zo = shard.z;
            shard.vy -= 0.26D;
            shard.vx *= 0.986D;
            shard.vy *= 0.986D;
            shard.vz *= 0.986D;
            shard.x += shard.vx;
            shard.y += shard.vy;
            shard.z += shard.vz;
            double rest = floorY + shard.size * 0.3D;
            if (shard.y < rest) {
                shard.y = rest;
                if (shard.vy < 0.0D) {
                    shard.vy = -shard.vy * 0.30D;
                }
                shard.vx *= 0.60D;
                shard.vz *= 0.60D;
                shard.spin *= 0.55D;
                if (Math.abs(shard.vy) < 0.06D) {
                    shard.vy = 0.0D;
                }
            }
            shard.phase += shard.spin;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 cam = camera.getPosition();
        float ageF = age + partialTicks;

        if (ageF < LIFE - 1.0F) {
            renderShards(buffer, cam, ageF);
        }
        if (ageF < SHELL_LIFE) {
            renderShell(buffer, cam, ageF);
        }
        if (ageF < RING_LIFE) {
            renderRing(buffer, cam, ageF);
        }
    }

    private void renderShell(VertexConsumer buf, Vec3 cam, float ageF) {
        float age01 = clamp01(ageF / SHELL_LIFE);
        float expand = ease(ageF / SHELL_EXPAND, 2.2F);
        float margin = Math.max(0.05F, radius * expand);
        float extentX = halfWidth + margin;
        float extentY = halfHeight + margin;
        float fade = pow(1.0F - age01, 1.6F);
        if (fade <= 0.004F) {
            return;
        }

        for (int i = 0; i <= SHELL_LAT; i++) {
            float phi = -HALF_PI + (float) Math.PI * i / SHELL_LAT;
            float cv = se((float) SHELL_BOXINESS, (float) Math.cos(phi));
            float sv = se((float) SHELL_BOXINESS, (float) Math.sin(phi));
            for (int j = 0; j <= SHELL_LON; j++) {
                float theta = TWO_PI * j / SHELL_LON;
                float cu = se((float) SHELL_BOXINESS, (float) Math.cos(theta));
                float su = se((float) SHELL_BOXINESS, (float) Math.sin(theta));
                int cell = i * SHELL_STRIDE + j;
                float wobble = 1.0F + shellWobble[cell] * (0.35F + 0.65F * expand);
                int k = cell * 3;
                shellPos[k] = extentX * cv * cu * wobble;
                shellPos[k + 1] = extentY * sv * wobble;
                shellPos[k + 2] = extentX * cv * su * wobble;
            }
        }

        float centreWorldY = (float) (y + halfHeight);
        for (int i = 0; i <= SHELL_LAT; i++) {
            for (int j = 0; j <= SHELL_LON; j++) {
                int cell = i * SHELL_STRIDE + j;
                int k = cell * 3;
                float lx = shellPos[k];
                float ly = shellPos[k + 1];
                float lz = shellPos[k + 2];
                float rx = (float) (x + lx - cam.x);
                float ry = (float) (centreWorldY + ly - cam.y);
                float rz = (float) (z + lz - cam.z);
                float viewLen = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
                float radialLen = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
                float rim;
                if (viewLen < 1.0E-3F || radialLen < 1.0E-3F) {
                    rim = 0.0F;
                } else {
                    float dot = (lx * rx + ly * ry + lz * rz) / (radialLen * viewLen);
                    rim = 1.0F - Math.abs(dot);
                }
                shellAlpha[cell] = fade * (SHELL_PEAK_ALPHA * pow(rim, 1.6F) + SHELL_FILL_ALPHA);
                shellLight[cell] = lightAt(x + lx, centreWorldY + ly, z + lz);
            }
        }

        float r = lerp(1.0F, 0.72F, age01);
        float g = lerp(1.0F, 0.86F, age01);
        float b = lerp(0.97F, 1.0F, age01);

        for (int i = 0; i < SHELL_LAT; i++) {
            for (int j = 0; j < SHELL_LON; j++) {
                int c00 = i * SHELL_STRIDE + j;
                int c10 = (i + 1) * SHELL_STRIDE + j;
                int c11 = (i + 1) * SHELL_STRIDE + j + 1;
                int c01 = i * SHELL_STRIDE + j + 1;

                int q0 = c00, q1 = c10, q2 = c11, q3 = c01;
                float[] p0 = cornerOf(q0);
                if (dotOutward(p0, q1, q2) < 0.0F) {
                    q0 = c00;
                    q1 = c01;
                    q2 = c11;
                    q3 = c10;
                }

                emitShellQuad(buf, cam, centreWorldY, q0, q1, q2, q3, r, g, b, 1.0F);
                emitShellQuad(buf, cam, centreWorldY, q0, q3, q2, q1, r, g, b, SHELL_BACK_ALPHA);
            }
        }
    }

    private final float[] cornerScratch = new float[3];

    private float[] cornerOf(int cell) {
        int k = cell * 3;
        cornerScratch[0] = shellPos[k];
        cornerScratch[1] = shellPos[k + 1];
        cornerScratch[2] = shellPos[k + 2];
        return cornerScratch;
    }

    private float dotOutward(float[] p0, int c1, int c2) {
        int k1 = c1 * 3;
        int k2 = c2 * 3;
        float ax = shellPos[k1] - p0[0];
        float ay = shellPos[k1 + 1] - p0[1];
        float az = shellPos[k1 + 2] - p0[2];
        float bx = shellPos[k2] - p0[0];
        float by = shellPos[k2 + 1] - p0[1];
        float bz = shellPos[k2 + 2] - p0[2];
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        float ox = shellPos[k1] + shellPos[k2] + p0[0];
        float oy = shellPos[k1 + 1] + shellPos[k2 + 1] + p0[1];
        float oz = shellPos[k1 + 2] + shellPos[k2 + 2] + p0[2];
        return nx * ox + ny * oy + nz * oz;
    }

    private void emitShellQuad(VertexConsumer buf, Vec3 cam, float centreWorldY,
            int c0, int c1, int c2, int c3, float r, float g, float b, float alphaMul) {
        if (alphaMul <= 0.004F) {
            return;
        }
        int k0 = c0 * 3;
        int k1 = c1 * 3;
        int k2 = c2 * 3;
        int k3 = c3 * 3;
        float ax = (float) (x + shellPos[k0] - cam.x);
        float ay = (float) (centreWorldY + shellPos[k0 + 1] - cam.y);
        float az = (float) (z + shellPos[k0 + 2] - cam.z);
        float bx = (float) (x + shellPos[k1] - cam.x);
        float by = (float) (centreWorldY + shellPos[k1 + 1] - cam.y);
        float bz = (float) (z + shellPos[k1 + 2] - cam.z);
        float cx = (float) (x + shellPos[k2] - cam.x);
        float cy = (float) (centreWorldY + shellPos[k2 + 1] - cam.y);
        float cz = (float) (z + shellPos[k2 + 2] - cam.z);
        float dx = (float) (x + shellPos[k3] - cam.x);
        float dy = (float) (centreWorldY + shellPos[k3 + 1] - cam.y);
        float dz = (float) (z + shellPos[k3 + 2] - cam.z);

        float a0 = shellAlpha[c0] * alphaMul;
        float a1 = shellAlpha[c1] * alphaMul;
        float a2 = shellAlpha[c2] * alphaMul;
        float a3 = shellAlpha[c3] * alphaMul;
        int l0 = shellLight[c0];
        int l1 = shellLight[c1];
        int l2 = shellLight[c2];
        int l3 = shellLight[c3];

        tri(buf, ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b, a0, a1, a2, l0, l1, l2);
        tri(buf, ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b, a0, a2, a3, l0, l2, l3);
    }

    private void renderRing(VertexConsumer buf, Vec3 cam, float ageF) {
        float age01 = clamp01(ageF / RING_LIFE);
        float expand = ease(ageF / RING_EXPAND, 2.0F);
        float margin = radius * 1.12F * expand;
        float inner = halfWidth * 0.85F + margin * 0.72F;
        float outer = inner + 1.05F + margin * 0.32F;
        float lift = 0.10F + margin * 0.11F;
        float fade = pow(1.0F - age01, 1.4F);
        if (fade <= 0.004F || outer <= inner) {
            return;
        }

        float r = 0.60F;
        float g = 0.54F;
        float b = 0.45F;
        float deck = (float) y;

        for (int s = 0; s < RING_SEGMENTS; s++) {
            int sNext = (s + 1) % RING_SEGMENTS;
            float a0 = TWO_PI * s / RING_SEGMENTS;
            float a1 = TWO_PI * sNext / RING_SEGMENTS;
            float f0 = 0.90F + 0.20F * ringRadiusJitter[s];
            float f1 = 0.90F + 0.20F * ringRadiusJitter[sNext];
            float alpha0 = fade * 0.62F * ringAlphaJitter[s];
            float alpha1 = fade * 0.62F * ringAlphaJitter[sNext];

            float in0x = (float) (x + Math.cos(a0) * inner * f0);
            float in0z = (float) (z + Math.sin(a0) * inner * f0);
            float in1x = (float) (x + Math.cos(a1) * inner * f1);
            float in1z = (float) (z + Math.sin(a1) * inner * f1);
            float ou0x = (float) (x + Math.cos(a0) * outer * f0);
            float ou0z = (float) (z + Math.sin(a0) * outer * f0);
            float ou1x = (float) (x + Math.cos(a1) * outer * f1);
            float ou1z = (float) (z + Math.sin(a1) * outer * f1);

            int lightIn0 = lightAt(in0x, deck, in0z);
            int lightIn1 = lightAt(in1x, deck, in1z);
            int lightOut0 = lightAt(ou0x, deck + lift, ou0z);
            int lightOut1 = lightAt(ou1x, deck + lift, ou1z);

            float u0 = NOISE_U0 + (NOISE_U1 - NOISE_U0) * frac(s * 0.37F);
            float u1 = NOISE_U0 + (NOISE_U1 - NOISE_U0) * frac(sNext * 0.37F);

            float ia0 = (float) (in0x - cam.x), ib0 = (float) (deck + 0.04F - cam.y), ic0 = (float) (in0z - cam.z);
            float ia1 = (float) (in1x - cam.x), ib1 = (float) (deck + 0.04F - cam.y), ic1 = (float) (in1z - cam.z);
            float oa0 = (float) (ou0x - cam.x), ob0 = (float) (deck + lift - cam.y), oc0 = (float) (ou0z - cam.z);
            float oa1 = (float) (ou1x - cam.x), ob1 = (float) (deck + lift - cam.y), oc1 = (float) (ou1z - cam.z);

            quad2(buf,
                    ia0, ib0, ic0, u0, NOISE_V0, alpha0, lightIn0,
                    ia1, ib1, ic1, u1, NOISE_V0, alpha1, lightIn1,
                    oa1, ob1, oc1, u1, NOISE_V1, alpha1, lightOut1,
                    oa0, ob0, oc0, u0, NOISE_V1, alpha0, lightOut0,
                    r, g, b, 1.0F);
        }
    }

    private void renderShards(VertexConsumer buf, Vec3 cam, float ageF) {
        float fade = ageF > LIFE - 14.0F ? clamp01((LIFE - ageF) / 14.0F) : 1.0F;
        float partial = frac(ageF);
        float lx = 0.45F;
        float ly = 0.85F;
        float lz = 0.30F;
        float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= ll;
        ly /= ll;
        lz /= ll;

        for (Shard shard : shards) {
            double px = shard.xo + (shard.x - shard.xo) * partial;
            double py = shard.yo + (shard.y - shard.yo) * partial;
            double pz = shard.zo + (shard.z - shard.zo) * partial;

            float angle = (float) (shard.phase + shard.spin * partial);
            rotateAxis(exScratch, 1.0F, 0.0F, 0.0F, shard.ax, shard.ay, shard.az, angle);
            rotateAxis(eyScratch, 0.0F, 1.0F, 0.0F, shard.ax, shard.ay, shard.az, angle);

            float nx = exScratch[1] * eyScratch[2] - exScratch[2] * eyScratch[1];
            float ny = exScratch[2] * eyScratch[0] - exScratch[0] * eyScratch[2];
            float nz = exScratch[0] * eyScratch[1] - exScratch[1] * eyScratch[0];
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (nl > 1.0E-4F) {
                nx /= nl;
                ny /= nl;
                nz /= nl;
            }

            float shadeFront = 0.40F + 0.60F * Math.max(0.0F, nx * lx + ny * ly + nz * lz);
            float shadeBack = 0.40F + 0.60F * Math.max(0.0F, -nx * lx - ny * ly - nz * lz);

            float cool = clamp01((ageF - 12.0F) / 28.0F);
            float r = shard.hot ? lerp(shard.r, 0.40F, cool) : shard.r;
            float g = shard.hot ? lerp(shard.g, 0.43F, cool) : shard.g;
            float b = shard.hot ? lerp(shard.b, 0.47F, cool) : shard.b;
            float alpha = fade;

            int light = lightAt(px, py, pz);
            float size = shard.size;

            for (int k = 0; k < shard.vertexCount; k++) {
                int kNext = (k + 1) % shard.vertexCount;
                float[] v0 = shardCorner(shard, k, px, py, pz, size);
                float ax = v0[0] - (float) cam.x;
                float ay = v0[1] - (float) cam.y;
                float az = v0[2] - (float) cam.z;
                float[] v1 = shardCorner(shard, kNext, px, py, pz, size);
                float bx = v1[0] - (float) cam.x;
                float by = v1[1] - (float) cam.y;
                float bz = v1[2] - (float) cam.z;
                float ox = (float) (px - cam.x);
                float oy = (float) (py - cam.y);
                float oz = (float) (pz - cam.z);

                tri(buf, ox, oy, oz, ax, ay, az, bx, by, bz,
                        r * shadeFront, g * shadeFront, b * shadeFront, alpha, alpha, alpha,
                        light, light, light);
                tri(buf, bx, by, bz, ax, ay, az, ox, oy, oz,
                        r * shadeBack, g * shadeBack, b * shadeBack, alpha, alpha, alpha,
                        light, light, light);
            }
        }
    }

    private final float[] shardScratch = new float[3];

    private float[] shardCorner(Shard shard, int k, double px, double py, double pz, float size) {
        float lx = shard.polyX[k] * shard.stretch * size;
        float ly = shard.polyY[k] * size;
        shardScratch[0] = (float) px + exScratch[0] * lx + eyScratch[0] * ly;
        shardScratch[1] = (float) py + exScratch[1] * lx + eyScratch[1] * ly;
        shardScratch[2] = (float) pz + exScratch[2] * lx + eyScratch[2] * ly;
        return shardScratch;
    }

    private int lightAt(double wx, double wy, double wz) {
        BlockPos pos = BlockPos.containing(wx, wy, wz);
        boolean loaded = level.hasChunk(
                SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return loaded ? LevelRenderer.getLightColor(level, pos) : 0;
    }

    private static void rotateAxis(float[] out, float vx, float vy, float vz,
            float ax, float ay, float az, float angle) {
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float dot = ax * vx + ay * vy + az * vz;
        float cx = ay * vz - az * vy;
        float cy = az * vx - ax * vz;
        float cz = ax * vy - ay * vx;
        float oneMinusCos = 1.0F - cos;
        out[0] = vx * cos + cx * sin + ax * dot * oneMinusCos;
        out[1] = vy * cos + cy * sin + ay * dot * oneMinusCos;
        out[2] = vz * cos + cz * sin + az * dot * oneMinusCos;
    }

    private static float se(float e, float t) {
        return t < 0.0F ? (float) -Math.pow(-t, e) : (float) Math.pow(t, e);
    }

    public static class Provider implements ParticleProvider<BurstParticleOptions> {
        @Override
        public Particle createParticle(BurstParticleOptions options, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new BurstParticle(level, x, y, z, options);
        }
    }

    private static final class Shard {
        double x, y, z;
        double xo, yo, zo;
        double vx, vy, vz;
        final float[] polyX;
        final float[] polyY;
        final int vertexCount;
        final float ax, ay, az;
        float phase;
        double spin;
        final float size;
        final float stretch;
        final float r, g, b;
        final boolean hot;

        Shard(RandomSource rnd, double cx, double cy, double cz, float radius) {
            this.vertexCount = 4 + rnd.nextInt(3);
            this.polyX = new float[vertexCount];
            this.polyY = new float[vertexCount];
            float speedScale = 0.65F + radius * 0.11F;
            for (int i = 0; i < vertexCount; i++) {
                float angle = TWO_PI * i / vertexCount + (rnd.nextFloat() - 0.5F) * 0.7F;
                float rad = 0.62F + rnd.nextFloat() * 0.38F;
                polyX[i] = (float) Math.cos(angle) * rad;
                polyY[i] = (float) Math.sin(angle) * rad;
            }

            double theta = rnd.nextDouble() * Math.PI * 2.0D;
            double phi = Math.acos(2.0D * rnd.nextDouble() - 1.0D);
            double dx = Math.sin(phi) * Math.cos(theta);
            double dy = Math.cos(phi);
            double dz = Math.sin(phi) * Math.sin(theta);
            this.x = cx + dx * 0.4D;
            this.y = cy + dy * 0.4D;
            this.z = cz + dz * 0.4D;
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            double speed = (2.2D + rnd.nextDouble() * 4.4D) * speedScale;
            this.vx = dx * speed;
            this.vy = Math.abs(dy) * speed * 0.7D + (0.6D + rnd.nextDouble() * 2.6D) * speedScale;
            this.vz = dz * speed;

            float axisX = (float) rnd.nextGaussian();
            float axisY = (float) rnd.nextGaussian();
            float axisZ = (float) rnd.nextGaussian();
            float axisLen = (float) Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
            if (axisLen < 1.0E-3F) {
                axisX = 0.0F;
                axisY = 1.0F;
                axisZ = 0.0F;
            } else {
                axisX /= axisLen;
                axisY /= axisLen;
                axisZ /= axisLen;
            }
            this.ax = axisX;
            this.ay = axisY;
            this.az = axisZ;
            this.phase = rnd.nextFloat() * TWO_PI;
            this.spin = (rnd.nextBoolean() ? 1.0D : -1.0D) * (0.10D + rnd.nextDouble() * 0.28D);
            this.size = 0.13F + rnd.nextFloat() * rnd.nextFloat() * 0.42F;
            this.stretch = rnd.nextFloat() < 0.35F ? 1.8F + rnd.nextFloat() * 1.1F : 1.0F;

            float pick = rnd.nextFloat();
            this.hot = pick >= 0.78F;
            if (pick < 0.50F) {
                this.r = 0.40F;
                this.g = 0.43F;
                this.b = 0.47F;
            } else if (pick < 0.78F) {
                this.r = 0.38F;
                this.g = 0.25F;
                this.b = 0.15F;
            } else {
                this.r = 1.0F;
                this.g = 0.42F;
                this.b = 0.10F;
            }
        }
    }
}
