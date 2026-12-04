package net.multyfora.sta.particle;

import static net.multyfora.sta.particle.BurstDraw.clamp01;
import static net.multyfora.sta.particle.BurstDraw.flipbookPuff;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.annotation.Nullable;

import org.joml.Matrix4d;
import org.joml.Vector3d;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.tower.CoolingTowerBlockEntity;
import net.multyfora.sta.tower.DraftField;
import net.multyfora.sta.tower.DraftSite;
import net.multyfora.sta.tower.SteamEmitterBlockEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class CoolingPlumeParticle extends Particle {

    private static final float TWO_PI = (float) (Math.PI * 2.0);

    private static final int MAX_PUFFS = 4000;
    private static final int STALE_TICKS = 40;
    private static final int BASE_PUFFS = 320;
    private static final int PUFFS_PER_SPRAY = 14;
    private static final int LIFE = 1500;
    private static final int LIFE_SPREAD = 500;
    private static final double LIVE_VAPOUR = 0.03D;
    private static final double RATED_VAPOUR = 0.8D;

    private static final float MAX_SIZE = 14.0F;
    private static final float MAX_SPEED = 0.32F;
    private static final float REFERENCE_FLOW = 0.25F;
    private static final float GRIP = 0.14F;
    private static final float LOOSE_GRIP = 0.0006F;
    private static final float FREE_GRIP = 0.04F;
    private static final float DRAG = 0.9955F;
    private static final float WIND = 0.05F;
    private static final float WIND_PULL = 0.006F;
    private static final float PACK_TONE = 0.86F;
    private static final float PACK_TONE_TOP = 0.12F;
    private static final float PACK_ALPHA = 1.15F;

    private final DraftSite site;
    private long lastTick;
    private float emitDebt;
    private float rate;
    private float strength;
    private final List<BlockPos> emitters = new ArrayList<>();
    private float[] emitterShare = new float[0];

    private final boolean[] pAlive = new boolean[MAX_PUFFS];
    private final double[] px = new double[MAX_PUFFS];
    private final double[] py = new double[MAX_PUFFS];
    private final double[] pz = new double[MAX_PUFFS];
    private final double[] pxo = new double[MAX_PUFFS];
    private final double[] pyo = new double[MAX_PUFFS];
    private final double[] pzo = new double[MAX_PUFFS];
    private final float[] pvx = new float[MAX_PUFFS];
    private final float[] pvy = new float[MAX_PUFFS];
    private final float[] pvz = new float[MAX_PUFFS];
    private final int[] pAge = new int[MAX_PUFFS];
    private final int[] pMaxAge = new int[MAX_PUFFS];
    private final float[] pSize = new float[MAX_PUFFS];
    private final float[] pSizeOld = new float[MAX_PUFFS];
    private final float[] pBaseSize = new float[MAX_PUFFS];
    private final float[] pGrowRate = new float[MAX_PUFFS];
    private final float[] pRoll = new float[MAX_PUFFS];
    private final float[] pRollSpeed = new float[MAX_PUFFS];
    private final float[] pDensity = new float[MAX_PUFFS];
    private final byte[] pFrame = new byte[MAX_PUFFS];
    private final int[] pLight = new int[MAX_PUFFS];
    private final float[] pHeld = new float[MAX_PUFFS];
    private int nextSlot;
    private int active;

    private double boxMinX;
    private double boxMinY;
    private double boxMinZ;
    private double boxMaxX;
    private double boxMaxY;
    private double boxMaxZ;

    private final long[] sortKeys = new long[MAX_PUFFS];
    private final StaVolumetricLighting.EnvironmentLight envLight = new StaVolumetricLighting.EnvironmentLight();
    private final float[] flow = new float[3];
    private final float[] curl = new float[3];
    private final float[] rgbTop = new float[3];
    private final float[] rgbBottom = new float[3];

    private CoolingPlumeParticle(ClientLevel level, DraftSite site) {
        super(level, site.centreX(), site.baseY() + 1.0D, site.centreZ());
        this.site = site;
        this.hasPhysics = false;
        this.lifetime = Integer.MAX_VALUE;
        this.lastTick = level.getGameTime();
        resetBox();
    }

    public static void keep(Level level, DraftSite site) {
        if (!(level instanceof ClientLevel client)) {
            return;
        }
        if (site.attachment instanceof CoolingPlumeParticle plume && plume.isAlive() && plume.level == client
                && client.getGameTime() - plume.lastTick < STALE_TICKS) {
            return;
        }
        CoolingPlumeParticle plume = new CoolingPlumeParticle(client, site);
        site.attachment = plume;
        Minecraft.getInstance().particleEngine.add(plume);
    }

    private void resetBox() {
        boxMinX = x - 4.0D;
        boxMinY = y - 4.0D;
        boxMinZ = z - 4.0D;
        boxMaxX = x + 4.0D;
        boxMaxY = y + 4.0D;
        boxMaxZ = z + 4.0D;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return BurstRenderTypes.SHAPE;
    }

    @Override
    public AABB getRenderBoundingBox(float partialTicks) {
        Matrix4d toWorld = toWorld();
        if (toWorld == null) {
            return new AABB(boxMinX, boxMinY, boxMinZ, boxMaxX, boxMaxY, boxMaxZ);
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        Vector3d corner = new Vector3d();
        for (int i = 0; i < 8; i++) {
            toWorld.transformPosition(corner.set((i & 1) == 0 ? boxMinX : boxMaxX, (i & 2) == 0 ? boxMinY : boxMaxY,
                    (i & 4) == 0 ? boxMinZ : boxMaxZ));
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Nullable
    private Matrix4d toWorld() {
        return SableCompat.renderMatrix(level, new Vec3(site.centreX(), site.baseY(), site.centreZ()));
    }

    @Override
    public void tick() {
        age++;
        lastTick = level.getGameTime();
        if (site.attachment != this) {
            remove();
            return;
        }
        if (age % 10 == 1) {
            survey();
        }
        if (!site.isDead() && rate > 0.0F && site.field() != null) {
            emitDebt += rate;
            while (emitDebt >= 1.0F) {
                emitDebt -= 1.0F;
                emit();
            }
        }
        drift();
        if (site.isDead() && active == 0) {
            remove();
        }
    }

    private void survey() {
        emitters.clear();
        if (site.isDead()) {
            rate = 0.0F;
            return;
        }
        List<Float> vapour = new ArrayList<>();
        double total = 0.0D;
        for (BlockPos pos : site.sprays()) {
            double given = vapourAt(pos);
            if (given > LIVE_VAPOUR) {
                total += given;
                emitters.add(pos);
                vapour.add((float) total);
            }
        }
        if (emitters.isEmpty()) {
            rate = 0.0F;
            return;
        }
        emitterShare = new float[vapour.size()];
        for (int i = 0; i < emitterShare.length; i++) {
            emitterShare[i] = (float) (vapour.get(i) / total);
        }
        strength = Mth.clamp((float) Math.sqrt(total / (RATED_VAPOUR * emitters.size())), 0.25F, 1.15F);
        float quality = StaVolumetricLighting.effectiveQualityFactor(null, x, y, z);
        float wanted = Math.min((MAX_PUFFS - 40) * Math.min(1.0F, quality / 1.45F),
                (BASE_PUFFS + PUFFS_PER_SPRAY * emitters.size()) * quality * strength);
        rate = wanted / (LIFE + LIFE_SPREAD * 0.5F);
    }

    private double vapourAt(BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity instanceof CoolingTowerBlockEntity spray) {
            return spray.getEvaporation();
        }
        if (entity instanceof SteamEmitterBlockEntity emitter) {
            return emitter.getEvaporation();
        }
        return 0.0D;
    }

    private void emit() {
        float pick = random.nextFloat();
        int chosen = emitters.size() - 1;
        for (int i = 0; i < emitterShare.length; i++) {
            if (pick <= emitterShare[i]) {
                chosen = i;
                break;
            }
        }
        BlockPos nozzle = emitters.get(chosen);
        int slot = nextSlot;
        nextSlot = (nextSlot + 1) % MAX_PUFFS;
        if (!pAlive[slot]) {
            active++;
        }
        double sx = nozzle.getX() + 0.1D + random.nextDouble() * 0.8D;
        double sy = nozzle.getY() + 0.1D + random.nextDouble() * 0.85D;
        double sz = nozzle.getZ() + 0.1D + random.nextDouble() * 0.8D;
        pAlive[slot] = true;
        px[slot] = sx;
        py[slot] = sy;
        pz[slot] = sz;
        pxo[slot] = sx;
        pyo[slot] = sy;
        pzo[slot] = sz;
        pvx[slot] = (random.nextFloat() - 0.5F) * 0.05F;
        pvy[slot] = (random.nextFloat() - 0.5F) * 0.05F;
        pvz[slot] = (random.nextFloat() - 0.5F) * 0.05F;
        pAge[slot] = 0;
        pMaxAge[slot] = LIFE + random.nextInt(LIFE_SPREAD);
        pBaseSize[slot] = 0.9F + random.nextFloat() * 0.9F;
        pGrowRate[slot] = 0.013F + random.nextFloat() * 0.009F;
        pSize[slot] = 0.3F;
        pSizeOld[slot] = 0.3F;
        pRoll[slot] = random.nextFloat() * TWO_PI;
        pRollSpeed[slot] = (random.nextFloat() - 0.5F) * 0.012F;
        pDensity[slot] = (0.55F + random.nextFloat() * 0.3F) * (0.6F + 0.4F * strength);
        pFrame[slot] = (byte) random.nextInt(8);
        pHeld[slot] = 1.0F;
        pLight[slot] = StaVolumetricLighting.smoothLightAt(level, sx, sy, sz);
    }

    private void drift() {
        DraftField field = site.field();
        float time = age;
        float gust = 0.9F + 0.5F * Mth.sin(level.getGameTime() * 0.0011F);
        float windX = Mth.cos(gust) * WIND;
        float windZ = Mth.sin(gust) * WIND;
        float push = MAX_SPEED * (0.55F + 0.45F * Math.min(1.0F, strength));
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        int baseY = site.baseY();

        for (int i = 0; i < MAX_PUFFS; i++) {
            if (!pAlive[i]) {
                continue;
            }
            int a = ++pAge[i];
            if (a >= pMaxAge[i]) {
                pAlive[i] = false;
                active = Math.max(0, active - 1);
                continue;
            }
            pxo[i] = px[i];
            pyo[i] = py[i];
            pzo[i] = pz[i];
            pSizeOld[i] = pSize[i];

            double cx = px[i];
            double cy = py[i];
            double cz = pz[i];
            float vx = pvx[i] * DRAG;
            float vy = pvy[i] * DRAG;
            float vz = pvz[i] * DRAG;

            int room = DraftField.CLEARANCE_CAP;
            if (field != null) {
                field.velocity(cx, cy, cz, flow);
                float pull = Mth.sqrt(flow[0] * flow[0] + flow[1] * flow[1] + flow[2] * flow[2]);
                if (pull > 1.0E-9F) {
                    float pace = Math.min(1.0F, Mth.sqrt(pull / REFERENCE_FLOW));
                    float speed = push * pace / pull;
                    if (((a + i) & 7) == 1) {
                        float walled = field.enclosure(Mth.floor(cx), Mth.floor(cy), Mth.floor(cz));
                        pHeld[i] = Math.max(FREE_GRIP, walled * walled);
                    }
                    float grip = GRIP * pace * pace * pHeld[i] + LOOSE_GRIP;
                    vx += (flow[0] * speed - vx) * grip;
                    vy += (flow[1] * speed - vy) * grip;
                    vz += (flow[2] * speed - vz) * grip;
                }
                room = field.clearanceAt(Mth.floor(cx), Mth.floor(cy), Mth.floor(cz));
            }

            float size = pSize[i];
            float swirl = 0.16F / (1.0F + size * 0.12F);
            StaVolumetricLighting.curlNoise3D((float) cx * swirl, (float) cy * swirl, (float) cz * swirl,
                    time * 0.35F + (i & 63) * 0.9F, curl);
            float churn = 0.0012F + 0.0005F * Math.min(size, 6.0F);
            vx += curl[0] * churn;
            vy += curl[1] * churn * 0.4F;
            vz += curl[2] * churn;

            float open = clamp01((room - 4.0F) / (DraftField.CLEARANCE_CAP - 4.0F));
            if (open > 0.0F) {
                float lift = 0.6F + 0.8F * clamp01((float) (cy - baseY) / 80.0F);
                vx += (windX * lift - vx) * WIND_PULL * open;
                vz += (windZ * lift - vz) * WIND_PULL * open;
            }

            if (field != null) {
                int bx = Mth.floor(cx);
                int by = Mth.floor(cy);
                int bz = Mth.floor(cz);
                if (field.solidAt(Mth.floor(cx + vx), by, bz)) {
                    vx = -vx * 0.15F;
                } else {
                    bx = Mth.floor(cx + vx);
                }
                if (field.solidAt(bx, Mth.floor(cy + vy), bz)) {
                    vy = -vy * 0.15F;
                } else {
                    by = Mth.floor(cy + vy);
                }
                if (field.solidAt(bx, by, Mth.floor(cz + vz))) {
                    vz = -vz * 0.15F;
                }
            }
            if (field == null || !field.contains(Mth.floor(cx + vx), Mth.floor(cy + vy), Mth.floor(cz + vz))) {
                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(cx + vx), Mth.floor(cz + vz));
                if (cy + vy < ground + 0.5D && vy < 0.0F) {
                    vy = -vy * 0.15F;
                }
            }
            cx += vx;
            cy += vy;
            cz += vz;
            px[i] = cx;
            py[i] = cy;
            pz[i] = cz;
            pvx[i] = vx;
            pvy[i] = vy;
            pvz[i] = vz;

            float wanted = Math.min(MAX_SIZE, pBaseSize[i] + pGrowRate[i] * a);
            if (room < DraftField.CLEARANCE_CAP) {
                wanted = Math.min(wanted, Math.max(0.45F, room - 0.3F));
            }
            pSize[i] = size + (wanted - size) * (wanted < size ? 0.3F : 0.06F);
            pRoll[i] += pRollSpeed[i];

            float u = a / (float) pMaxAge[i];
            if (u > 0.7F && pFrame[i] < 12) {
                pFrame[i] = (byte) (12 + (i & 3));
            }
            if (((a + i) & 7) == 0) {
                pLight[i] = StaVolumetricLighting.smoothLightAt(level, cx, cy, cz);
            }

            float reach = pSize[i] + 1.0F;
            minX = Math.min(minX, cx - reach);
            minY = Math.min(minY, cy - reach);
            minZ = Math.min(minZ, cz - reach);
            maxX = Math.max(maxX, cx + reach);
            maxY = Math.max(maxY, cy + reach);
            maxZ = Math.max(maxZ, cz + reach);
        }
        if (active == 0 || minX > maxX) {
            resetBox();
        } else {
            boxMinX = minX;
            boxMinY = minY;
            boxMinZ = minZ;
            boxMaxX = maxX;
            boxMaxY = maxY;
            boxMaxZ = maxZ;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        if (active == 0) {
            return;
        }
        Vec3 cam = camera.getPosition();
        envLight.update(level, partialTicks);
        double camX = cam.x;
        double camY = cam.y;
        double camZ = cam.z;
        Matrix4d toWorld = toWorld();
        Vector3d at = new Vector3d();

        int count = 0;
        for (int i = 0; i < MAX_PUFFS; i++) {
            if (!pAlive[i]) {
                continue;
            }
            at.set(Mth.lerp(partialTicks, pxo[i], px[i]), Mth.lerp(partialTicks, pyo[i], py[i]),
                    Mth.lerp(partialTicks, pzo[i], pz[i]));
            if (toWorld != null) {
                toWorld.transformPosition(at);
            }
            double ix = at.x - camX;
            double iy = at.y - camY;
            double iz = at.z - camZ;
            double distSq = ix * ix + iy * iy + iz * iz;
            long distBits = (0x7FFFFFFFL - (long) Math.min(distSq * 64.0D, 2.0E9D)) & 0x7FFFFFFFL;
            sortKeys[count++] = (distBits << 16) | (i & 0xFFFF);
        }
        if (count == 0) {
            return;
        }
        Arrays.sort(sortKeys, 0, count);

        org.joml.Vector3f leftVec = camera.getLeftVector();
        org.joml.Vector3f upVec = camera.getUpVector();
        float camRightX = -leftVec.x;
        float camRightY = -leftVec.y;
        float camRightZ = -leftVec.z;
        float camUpX = upVec.x;
        float camUpY = upVec.y;
        float camUpZ = upVec.z;
        float axisX = (float) site.centreX();
        float axisZ = (float) site.centreZ();
        boolean pack = BurstRenderTypes.isExternalShaderPackActive();

        for (int s = 0; s < count; s++) {
            int i = (int) (sortKeys[s] & 0xFFFF);
            float ageF = pAge[i] + partialTicks;
            float u = clamp01(ageF / pMaxAge[i]);

            float wx = (float) Mth.lerp(partialTicks, pxo[i], px[i]);
            float wy = (float) Mth.lerp(partialTicks, pyo[i], py[i]);
            float wz = (float) Mth.lerp(partialTicks, pzo[i], pz[i]);
            at.set(wx, wy, wz);
            if (toWorld != null) {
                toWorld.transformPosition(at);
            }
            float rx = (float) (at.x - camX);
            float ry = (float) (at.y - camY);
            float rz = (float) (at.z - camZ);
            float viewDist = Mth.sqrt(rx * rx + ry * ry + rz * rz);
            float size = Mth.lerp(partialTicks, pSizeOld[i], pSize[i]);
            if (viewDist < 0.1F) {
                continue;
            }

            float fadeIn = clamp01(ageF / 24.0F);
            float fadeOut = 1.0F - u * u;
            float camFade = clamp01((viewDist - 0.3F) / (0.6F + size * 0.9F));
            float thin = 1.0F / (1.0F + size * 0.045F);
            float alpha = pDensity[i] * fadeIn * fadeOut * camFade * thin * 0.7F;
            if (alpha <= 0.003F) {
                continue;
            }

            float nx = wx - axisX;
            float nz = wz - axisZ;
            float off = Mth.sqrt(nx * nx + nz * nz);
            float lean = Math.min(1.0F, off / (3.0F + size)) * 0.85F;
            if (off > 1.0E-3F) {
                nx = nx / off * lean;
                nz = nz / off * lean;
            } else {
                nx = 0.0F;
                nz = 0.0F;
            }
            float ny = Mth.sqrt(Math.max(0.0F, 1.0F - lean * lean));

            float vDirX = rx / viewDist;
            float vDirY = ry / viewDist;
            float vDirZ = rz / viewDist;
            float opticalDepth = clamp01(alpha * (1.9F - 0.6F * u));
            float height01 = clamp01(0.5F + 0.4F * ny + 0.2F * u);
            int light = pLight[i];

            if (pack) {
                float tone = PACK_TONE + PACK_TONE_TOP * height01;
                flipbookPuff(buffer, rx, ry, rz,
                        camRightX, camRightY, camRightZ,
                        camUpX, camUpY, camUpZ,
                        size, pRoll[i] + pRollSpeed[i] * partialTicks, pFrame[i],
                        tone, tone, tone, tone, tone, tone,
                        Math.min(1.0F, alpha * PACK_ALPHA), light);
                continue;
            }

            StaVolumetricLighting.shadeVolumetricPuff(envLight, vDirX, vDirY, vDirZ,
                    nx, Math.max(0.25F, ny), nz,
                    opticalDepth * 0.72F, Math.min(1.0F, height01 + 0.22F),
                    light, 0.0F, rgbTop);
            StaVolumetricLighting.shadeVolumetricPuff(envLight, vDirX, vDirY, vDirZ,
                    nx, Math.min(-0.20F, ny - 1.1F), nz,
                    Math.min(1.0F, opticalDepth * 1.25F + 0.18F), Math.max(0.0F, height01 - 0.28F),
                    light, 0.0F, rgbBottom);

            flipbookPuff(buffer, rx, ry, rz,
                    camRightX, camRightY, camRightZ,
                    camUpX, camUpY, camUpZ,
                    size, pRoll[i] + pRollSpeed[i] * partialTicks, pFrame[i],
                    rgbTop[0], rgbTop[1], rgbTop[2],
                    rgbBottom[0], rgbBottom[1], rgbBottom[2],
                    alpha, light);
        }
    }
}
