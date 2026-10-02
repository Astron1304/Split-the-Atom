package net.multyfora.sta.particle;

import static net.multyfora.sta.particle.BurstDraw.clamp01;
import static net.multyfora.sta.particle.BurstDraw.ease;
import static net.multyfora.sta.particle.BurstDraw.frac;
import static net.multyfora.sta.particle.BurstDraw.lerp;
import static net.multyfora.sta.particle.BurstDraw.pow;
import static net.multyfora.sta.particle.BurstDraw.quad2;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.multyfora.sta.heat.HeatTuning;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SteamJetParticle extends Particle {

    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private static final int PLUME_RINGS = 12;
    private static final int PLUME_SEGS = 16;
    private static final int PLUME_STRIDE = PLUME_SEGS + 1;
    private static final int CORE_RINGS = 7;
    private static final int CORE_SEGS = 12;
    private static final int CORE_STRIDE = CORE_SEGS + 1;
    private static final float CORE_TIP = 0.6F;
    private static final int SPRAY_COUNT = 12;
    private static final int NOSE_FLASH_LIFE = 8;

    private static final float NOISE_U1 = 0.5F;
    private static final float NOISE_V0 = 0.52F;
    private static final float NOISE_V1 = 0.98F;
    private static final float GLOW_U0 = 0.52F;
    private static final float GLOW_U1 = 0.98F;
    private static final float GLOW_V0 = 0.02F;
    private static final float GLOW_V1 = 0.48F;
    private static final float STREAK_U0 = 0.52F;
    private static final float STREAK_U1 = 0.98F;
    private static final float STREAK_V0 = 0.52F;
    private static final float STREAK_V1 = 0.98F;

    private final float reach;
    private final float size;
    private final float dirX;
    private final float dirY;
    private final float dirZ;
    private final float bAX;
    private final float bAY;
    private final float bAZ;
    private final float bBX;
    private final float bBY;
    private final float bBZ;
    private final float liftScale;
    private final float phase;

    private final float[] plumePos = new float[(PLUME_RINGS + 1) * PLUME_STRIDE * 3];
    private final float[] plumeAlpha = new float[(PLUME_RINGS + 1) * PLUME_STRIDE];
    private final int[] plumeLight = new int[(PLUME_RINGS + 1) * PLUME_STRIDE];
    private final float[] plumeJitter = new float[(PLUME_RINGS + 1) * PLUME_STRIDE];
    private final float[] corePos = new float[(CORE_RINGS + 1) * CORE_STRIDE * 3];
    private final float[] coreAlpha = new float[(CORE_RINGS + 1) * CORE_STRIDE];
    private final int[] coreLight = new int[(CORE_RINGS + 1) * CORE_STRIDE];
    private final List<Spray> sprays = new ArrayList<>(SPRAY_COUNT);

    SteamJetParticle(ClientLevel level, double x, double y, double z, SteamJetOptions options) {
        super(level, x, y, z);
        this.reach = Math.max(options.reach(), 1.0F);
        this.size = Math.max(options.size(), 0.1F);
        Direction face = options.face();
        this.dirX = face.getStepX();
        this.dirY = face.getStepY();
        this.dirZ = face.getStepZ();
        if (Math.abs(dirY) > 0.9F) {
            this.bAX = 1.0F;
            this.bAY = 0.0F;
            this.bAZ = 0.0F;
            this.bBX = 0.0F;
            this.bBY = 0.0F;
            this.bBZ = 1.0F;
        } else {
            this.bAX = -dirZ;
            this.bAY = 0.0F;
            this.bAZ = dirX;
            this.bBX = 0.0F;
            this.bBY = -1.0F;
            this.bBZ = 0.0F;
        }
        this.liftScale = 1.0F - Math.abs(dirY);
        this.lifetime = HeatTuning.STEAM_JET_LIFE;
        this.hasPhysics = false;

        long seed = Double.doubleToLongBits(x) * 0x9E3779B97F4A7C15L
                + Double.doubleToLongBits(y) * 0xC2B2AE3D27D4EB4FL
                + Double.doubleToLongBits(z) * 0x165667B19E3779F9L
                + Float.floatToIntBits(options.reach()) + Float.floatToIntBits(options.size()) * 0x85EBCA6BL
                + options.direction() * 0x9E3779B9L;
        this.random.setSeed(seed);
        this.phase = random.nextFloat() * TWO_PI;

        for (int i = 0; i < plumeJitter.length; i++) {
            plumeJitter[i] = random.nextFloat() * 2.0F - 1.0F;
        }
        int sprayCount = Mth.clamp(Math.round(SPRAY_COUNT * size), 6, SPRAY_COUNT * 2);
        for (int i = 0; i < sprayCount; i++) {
            sprays.add(new Spray(random, x, y, z, dirX, dirY, dirZ, bAX, bAY, bAZ, bBX, bBY, bBZ, size));
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return BurstRenderTypes.SHAPE;
    }

    @Override
    public AABB getRenderBoundingBox(float partialTicks) {
        double margin = reach + 6.0D * Math.max(size, 1.0F);
        return new AABB(x - margin, y - margin, z - margin, x + margin, y + margin, z + margin);
    }

    @Override
    public void tick() {
        age++;
        if (age >= lifetime) {
            remove();
            return;
        }
        for (Spray spray : sprays) {
            spray.xo = spray.x;
            spray.yo = spray.y;
            spray.zo = spray.z;
            spray.vx *= 0.965D;
            spray.vy = spray.vy * 0.965D - 0.10D;
            spray.vz *= 0.965D;
            spray.x += spray.vx;
            spray.y += spray.vy;
            spray.z += spray.vz;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 cam = camera.getPosition();
        float ageF = age + partialTicks;

        float progress = ease(ageF / (lifetime * 0.5F), 1.6F);
        float alphaMul = clamp01(ageF / 3.0F)
                * (1.0F - clamp01((ageF - lifetime * 0.55F) / (lifetime * 0.45F)));

        if (progress > 0.02F && alphaMul > 0.004F) {
            renderPlume(buffer, cam, ageF, progress, alphaMul);
            renderCore(buffer, cam, ageF, progress, alphaMul);
        }
        renderNose(buffer, cam, ageF);
        renderSpray(buffer, cam, ageF);
    }

    private float axisAlong(float t, float progress) {
        return pow(t, 0.85F) * reach * progress;
    }

    private float axisLift(float t) {
        return pow(t, 2.4F) * reach * 0.20F * liftScale;
    }

    private float axisSway(float t, float ageF) {
        return (float) Math.sin(t * 4.2F - ageF * 0.06F + phase)
                * pow(t, 1.8F) * reach * 0.05F;
    }

    private float radiusAt(float t) {
        float shear = Math.max(0.0F, t - 0.16F);
        float billow = Math.max(0.0F, (t - 0.5F) / 0.5F);
        return (0.26F + reach * (0.115F * shear + 0.10F * pow(billow, 1.5F))) * size;
    }

    private void renderPlume(VertexConsumer buf, Vec3 cam, float ageF, float progress, float alphaMul) {
        float swirl = ageF * 0.03F + phase;
        for (int i = 0; i <= PLUME_RINGS; i++) {
            float t = i / (float) PLUME_RINGS;
            float along = axisAlong(t, progress);
            float lift = axisLift(t);
            float sway = axisSway(t, ageF);
            float baseRadius = radiusAt(t);
            float ax = (float) x + dirX * along + bAX * sway;
            float ay = (float) y + dirY * along + lift + bAY * sway;
            float az = (float) z + dirZ * along + bAZ * sway;
            for (int j = 0; j <= PLUME_SEGS; j++) {
                int cell = i * PLUME_STRIDE + j;
                float theta = TWO_PI * j / PLUME_SEGS + t * 1.35F + swirl;
                float amp = 0.05F + 0.38F * pow(t, 1.4F);
                float wobble = 1.0F + plumeJitter[cell] * amp
                        + (float) Math.sin(ageF * 0.16F + i * 1.35F + phase) * (0.02F + 0.05F * t);
                float radius = baseRadius * wobble;
                float c = (float) Math.cos(theta);
                float s = (float) Math.sin(theta);
                float px = ax + bAX * c * radius + bBX * s * radius;
                float py = ay + bAY * c * radius + bBY * s * radius;
                float pz = az + bAZ * c * radius + bBZ * s * radius;
                int k = cell * 3;
                plumePos[k] = px;
                plumePos[k + 1] = py;
                plumePos[k + 2] = pz;

                float flicker = 0.80F + 0.20F * (float) Math.sin(ageF * 0.45F + i * 1.1F + j * 0.25F);
                float condense = clamp01((t - 0.01F) / 0.10F);
                plumeAlpha[cell] = condense * pow(1.0F - t, 1.0F) * alphaMul * flicker
                        * lerp(1.25F, 0.95F, t);
                plumeLight[cell] = lightAt(px, py, pz);
            }
        }

        float camX = (float) cam.x;
        float camY = (float) cam.y;
        float camZ = (float) cam.z;
        for (int i = 0; i < PLUME_RINGS; i++) {
            float t0 = i / (float) PLUME_RINGS;
            float t1 = (i + 1) / (float) PLUME_RINGS;
            float r = lerp(1.0F, 0.88F, t1);
            float g = lerp(1.0F, 0.92F, t1);
            float b = lerp(1.0F, 0.98F, t1);
            for (int j = 0; j < PLUME_SEGS; j++) {
                int c00 = i * PLUME_STRIDE + j;
                int c10 = (i + 1) * PLUME_STRIDE + j;
                int c11 = (i + 1) * PLUME_STRIDE + j + 1;
                int c01 = i * PLUME_STRIDE + j + 1;

                float u0 = frac(j * 0.13F + t0 * 0.6F - ageF * (0.045F + 0.05F * t0)) * NOISE_U1;
                float u1 = frac((j + 1) * 0.13F + t0 * 0.6F - ageF * (0.045F + 0.05F * t0)) * NOISE_U1;
                float v0 = NOISE_V0 + frac(i * 0.19F - ageF * 0.03F) * (NOISE_V1 - NOISE_V0);
                float v1 = NOISE_V0 + frac((i + 1) * 0.19F - ageF * 0.03F) * (NOISE_V1 - NOISE_V0);

                float qThetaJ = TWO_PI * (j + 0.5F) / PLUME_SEGS + t0 * 1.35F + swirl;
                float shade = 0.84F + 0.16F * (bAY * (float) Math.cos(qThetaJ)
                        + bBY * (float) Math.sin(qThetaJ));

                int k00 = c00 * 3;
                int k10 = c10 * 3;
                int k11 = c11 * 3;
                int k01 = c01 * 3;
                quad2(buf,
                        plumePos[k00] - camX, plumePos[k00 + 1] - camY, plumePos[k00 + 2] - camZ,
                        u0, v0, plumeAlpha[c00], plumeLight[c00],
                        plumePos[k10] - camX, plumePos[k10 + 1] - camY, plumePos[k10 + 2] - camZ,
                        u0, v1, plumeAlpha[c10], plumeLight[c10],
                        plumePos[k11] - camX, plumePos[k11 + 1] - camY, plumePos[k11 + 2] - camZ,
                        u1, v1, plumeAlpha[c11], plumeLight[c11],
                        plumePos[k01] - camX, plumePos[k01 + 1] - camY, plumePos[k01 + 2] - camZ,
                        u1, v0, plumeAlpha[c01], plumeLight[c01],
                        r * shade, g * shade, b * shade, 0.55F);
            }
        }
    }

    private void renderCore(VertexConsumer buf, Vec3 cam, float ageF, float progress, float alphaMul) {
        float swirl = ageF * 0.05F + phase;
        for (int i = 0; i <= CORE_RINGS; i++) {
            float t = (i / (float) CORE_RINGS) * CORE_TIP;
            float along = axisAlong(t, progress);
            float lift = axisLift(t);
            float sway = axisSway(t, ageF);
            float baseRadius = radiusAt(t) * 0.55F;
            float ax = (float) x + dirX * along + bAX * sway;
            float ay = (float) y + dirY * along + lift + bAY * sway;
            float az = (float) z + dirZ * along + bAZ * sway;
            for (int j = 0; j <= CORE_SEGS; j++) {
                int cell = i * CORE_STRIDE + j;
                float theta = TWO_PI * j / CORE_SEGS + t * 2.2F + swirl;
                float wobble = 1.0F + (float) Math.sin(ageF * 0.22F + i * 1.7F + phase) * 0.07F;
                float radius = baseRadius * wobble;
                float c = (float) Math.cos(theta);
                float s = (float) Math.sin(theta);
                float px = ax + bAX * c * radius + bBX * s * radius;
                float py = ay + bAY * c * radius + bBY * s * radius;
                float pz = az + bAZ * c * radius + bBZ * s * radius;
                int k = cell * 3;
                corePos[k] = px;
                corePos[k + 1] = py;
                corePos[k + 2] = pz;

                float condense = clamp01((t - 0.01F) / 0.04F);
                coreAlpha[cell] = condense * pow(1.0F - t / CORE_TIP, 1.4F) * alphaMul * 0.95F;
                coreLight[cell] = lightAt(px, py, pz);
            }
        }

        float camX = (float) cam.x;
        float camY = (float) cam.y;
        float camZ = (float) cam.z;
        for (int i = 0; i < CORE_RINGS; i++) {
            float t0 = (i / (float) CORE_RINGS) * CORE_TIP;
            for (int j = 0; j < CORE_SEGS; j++) {
                int c00 = i * CORE_STRIDE + j;
                int c10 = (i + 1) * CORE_STRIDE + j;
                int c11 = (i + 1) * CORE_STRIDE + j + 1;
                int c01 = i * CORE_STRIDE + j + 1;

                float u0 = frac(j * 0.21F + t0 * 1.4F - ageF * 0.13F) * NOISE_U1;
                float u1 = frac((j + 1) * 0.21F + t0 * 1.4F - ageF * 0.13F) * NOISE_U1;
                float v0 = NOISE_V0 + frac(i * 0.27F - ageF * 0.06F) * (NOISE_V1 - NOISE_V0);
                float v1 = NOISE_V0 + frac((i + 1) * 0.27F - ageF * 0.06F) * (NOISE_V1 - NOISE_V0);

                int k00 = c00 * 3;
                int k10 = c10 * 3;
                int k11 = c11 * 3;
                int k01 = c01 * 3;
                quad2(buf,
                        corePos[k00] - camX, corePos[k00 + 1] - camY, corePos[k00 + 2] - camZ,
                        u0, v0, coreAlpha[c00], coreLight[c00],
                        corePos[k10] - camX, corePos[k10 + 1] - camY, corePos[k10 + 2] - camZ,
                        u0, v1, coreAlpha[c10], coreLight[c10],
                        corePos[k11] - camX, corePos[k11 + 1] - camY, corePos[k11 + 2] - camZ,
                        u1, v1, coreAlpha[c11], coreLight[c11],
                        corePos[k01] - camX, corePos[k01 + 1] - camY, corePos[k01 + 2] - camZ,
                        u1, v0, coreAlpha[c01], coreLight[c01],
                        1.0F, 1.0F, 1.0F, 0.65F);
            }
        }
    }

    private void renderNose(VertexConsumer buf, Vec3 cam, float ageF) {
        if (ageF >= NOSE_FLASH_LIFE) {
            return;
        }
        float u = ageF / NOSE_FLASH_LIFE;
        float pulse = 1.0F + 0.30F * (float) Math.sin(u * TWO_PI * 1.5F);
        float size = 0.34F * (1.0F - u * 0.5F) * pulse * this.size;
        float alpha = pow(1.0F - u, 1.5F) * 0.65F;
        billboard(buf, cam, x, y, z, size, GLOW_U0, GLOW_V0, GLOW_U1, GLOW_V1,
                alpha, 0.94F, 0.97F, 1.0F, LightTexture.FULL_BRIGHT);
        billboard(buf, cam, x, y, z, size * 0.45F, GLOW_U0, GLOW_V0, GLOW_U1, GLOW_V1,
                alpha * 0.8F, 1.0F, 1.0F, 1.0F, LightTexture.FULL_BRIGHT);

        for (int i = 0; i < 3; i++) {
            float angle = phase + ageF * 0.25F + i * (TWO_PI / 3.0F);
            float ca = (float) Math.cos(angle);
            float sa = (float) Math.sin(angle);
            float ring = 0.13F * this.size * (1.0F + u);
            float lx = bAX * ca + bBX * sa;
            float ly = bAY * ca + bBY * sa;
            float lz = bAZ * ca + bBZ * sa;
            billboard(buf, cam,
                    x + lx * ring + dirX * 0.06D, y + ly * ring + dirY * 0.06D,
                    z + lz * ring + dirZ * 0.06D,
                    0.13F * this.size * (1.0F - u * 0.4F), GLOW_U0, GLOW_V0, GLOW_U1, GLOW_V1,
                    pow(1.0F - u, 1.8F) * 0.35F, 0.97F, 0.98F, 1.0F, LightTexture.FULL_BRIGHT);
        }
    }

    private void renderSpray(VertexConsumer buf, Vec3 cam, float ageF) {
        float partial = frac(ageF);
        for (Spray spray : sprays) {
            if (ageF >= spray.total) {
                continue;
            }
            float progress = ageF / spray.total;
            double px = spray.xo + (spray.x - spray.xo) * partial;
            double py = spray.yo + (spray.y - spray.yo) * partial;
            double pz = spray.zo + (spray.z - spray.zo) * partial;
            float rx = (float) (px - cam.x);
            float ry = (float) (py - cam.y);
            float rz = (float) (pz - cam.z);

            float speed = (float) Math.sqrt(spray.vx * spray.vx + spray.vy * spray.vy
                    + spray.vz * spray.vz);
            if (speed < 1.0E-3F) {
                continue;
            }
            float dx = (float) (spray.vx / speed);
            float dy = (float) (spray.vy / speed);
            float dz = (float) (spray.vz / speed);

            float viewLen = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
            float vx;
            float vy;
            float vz;
            if (viewLen < 1.0E-4F) {
                vx = 0.0F;
                vy = 1.0F;
                vz = 0.0F;
            } else {
                vx = -rx / viewLen;
                vy = -ry / viewLen;
                vz = -rz / viewLen;
            }

            float sideX = dy * vz - dz * vy;
            float sideY = dz * vx - dx * vz;
            float sideZ = dx * vy - dy * vx;
            float sideLen = (float) Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ);
            if (sideLen < 1.0E-4F) {
                sideX = 1.0F;
                sideY = 0.0F;
                sideZ = 0.0F;
                sideLen = 1.0F;
            }
            sideX /= sideLen;
            sideY /= sideLen;
            sideZ /= sideLen;

            float length = clamp(speed * 0.16F, 0.06F, 0.9F) * spray.size;
            float width = 0.022F + length * 0.04F;
            float alpha = pow(1.0F - progress, 1.5F) * 0.8F;
            if (alpha <= 0.004F) {
                continue;
            }

            float halfLX = dx * length * 0.5F;
            float halfLY = dy * length * 0.5F;
            float halfLZ = dz * length * 0.5F;
            float halfWX = sideX * width;
            float halfWY = sideY * width;
            float halfWZ = sideZ * width;

            quad2(buf,
                    rx - halfLX - halfWX, ry - halfLY - halfWY, rz - halfLZ - halfWZ,
                    STREAK_U0, STREAK_V0, alpha, lightAt(px, py, pz),
                    rx + halfLX - halfWX, ry + halfLY - halfWY, rz + halfLZ - halfWZ,
                    STREAK_U1, STREAK_V0, alpha, lightAt(px, py, pz),
                    rx + halfLX + halfWX, ry + halfLY + halfWY, rz + halfLZ + halfWZ,
                    STREAK_U1, STREAK_V1, alpha, lightAt(px, py, pz),
                    rx - halfLX + halfWX, ry - halfLY + halfWY, rz - halfLZ + halfWZ,
                    STREAK_U0, STREAK_V1, alpha, lightAt(px, py, pz),
                    1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private void billboard(VertexConsumer buf, Vec3 cam, double wx, double wy, double wz,
            float size, float u0, float v0, float u1, float v1,
            float alpha, float r, float g, float b, int light) {
        if (alpha <= 0.004F || size <= 0.01F) {
            return;
        }
        float cx = (float) (wx - cam.x);
        float cy = (float) (wy - cam.y);
        float cz = (float) (wz - cam.z);
        float centreLen = (float) Math.sqrt(cx * cx + cy * cy + cz * cz);
        float dx;
        float dy;
        float dz;
        if (centreLen < 1.0E-4F) {
            dx = 0.0F;
            dy = 0.0F;
            dz = -1.0F;
        } else {
            dx = -cx / centreLen;
            dy = -cy / centreLen;
            dz = -cz / centreLen;
        }
        float upRefX = 0.0F;
        float upRefY = Math.abs(dy) > 0.99F ? 0.0F : 1.0F;
        float upRefZ = Math.abs(dy) > 0.99F ? 1.0F : 0.0F;
        float rx = dy * upRefZ - dz * upRefY;
        float ry = dz * upRefX - dx * upRefZ;
        float rz = dx * upRefY - dy * upRefX;
        float rLen = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rLen < 1.0E-4F) {
            return;
        }
        rx /= rLen;
        ry /= rLen;
        rz /= rLen;
        float ux = ry * dz - rz * dy;
        float uy = rz * dx - rx * dz;
        float uz = rx * dy - ry * dx;
        float uLen = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (uLen < 1.0E-4F) {
            return;
        }
        ux /= uLen;
        uy /= uLen;
        uz /= uLen;

        quad2(buf,
                cx - rx * size - ux * size, cy - ry * size - uy * size, cz - rz * size - uz * size,
                u0, v1, alpha, light,
                cx + rx * size - ux * size, cy + ry * size - uy * size, cz + rz * size - uz * size,
                u1, v1, alpha, light,
                cx + rx * size + ux * size, cy + ry * size + uy * size, cz + rz * size + uz * size,
                u1, v0, alpha, light,
                cx - rx * size + ux * size, cy - ry * size + uy * size, cz - rz * size + uz * size,
                u0, v0, alpha, light,
                r, g, b, 1.0F);
    }

    private int lightAt(double wx, double wy, double wz) {
        BlockPos pos = BlockPos.containing(wx, wy, wz);
        boolean loaded = level.hasChunk(
                SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        return loaded ? LevelRenderer.getLightColor(level, pos) : 0;
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(v, max);
    }

    public static class Provider implements ParticleProvider<SteamJetOptions> {
        @Override
        public Particle createParticle(SteamJetOptions options, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new SteamJetParticle(level, x, y, z, options);
        }
    }

    private static final class Spray {
        double x, y, z;
        double xo, yo, zo;
        double vx, vy, vz;
        final float total;
        final float size;

        Spray(net.minecraft.util.RandomSource rnd, double cx, double cy, double cz,
                float dirX, float dirY, float dirZ,
                float bAX, float bAY, float bAZ, float bBX, float bBY, float bBZ, float jetSize) {
            float angle = rnd.nextFloat() * TWO_PI;
            float radial = rnd.nextFloat();
            float latX = bAX * (float) Math.cos(angle) + bBX * (float) Math.sin(angle);
            float latY = bAY * (float) Math.cos(angle) + bBY * (float) Math.sin(angle);
            float latZ = bAZ * (float) Math.cos(angle) + bBZ * (float) Math.sin(angle);
            double start = 0.15D + rnd.nextDouble() * 0.30D;
            double spread = (0.04D + radial * 0.10D);
            this.x = cx + dirX * start + latX * spread;
            this.y = cy + dirY * start + latY * spread;
            this.z = cz + dirZ * start + latZ * spread;
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            double speed = (0.34D + rnd.nextDouble() * 0.42D) * (0.75D + 0.25D * jetSize);
            double lateral = 0.03D + rnd.nextDouble() * 0.07D;
            this.vx = dirX * speed + latX * lateral;
            this.vy = dirY * speed + latY * lateral;
            this.vz = dirZ * speed + latZ * lateral;
            this.total = 10.0F + rnd.nextFloat() * 8.0F;
            this.size = (0.7F + rnd.nextFloat() * rnd.nextFloat() * 1.0F) * (0.8F + 0.2F * jetSize);
        }
    }
}
