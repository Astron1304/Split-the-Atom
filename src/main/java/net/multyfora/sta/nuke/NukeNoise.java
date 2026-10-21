package net.multyfora.sta.nuke;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import javax.annotation.Nullable;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.GlStateManager;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class NukeNoise {

    static final int SIZE = 128;
    private static final int BASE_CELLS = 4;

    @Nullable
    private static CompletableFuture<ByteBuffer> pending;
    private static int texture;

    private NukeNoise() {
    }

    static void prepare() {
        if (pending == null && texture == 0) {
            pending = CompletableFuture.supplyAsync(NukeNoise::generate);
        }
    }

    static int texture() {
        if (texture != 0) {
            return texture;
        }
        prepare();
        if (!pending.isDone()) {
            return 0;
        }
        ByteBuffer data;
        try {
            data = pending.join();
        } catch (RuntimeException e) {
            SplittheAtom.LOGGER.error("Failed to generate the nuclear cloud noise", e);
            pending = null;
            return 0;
        }
        pending = null;
        texture = GlStateManager._genTexture();
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, texture);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL11.GL_RGBA8, SIZE, SIZE, SIZE, 0, GL11.GL_RGBA,
                GL11.GL_UNSIGNED_BYTE, data);
        GL30.glGenerateMipmap(GL12.GL_TEXTURE_3D);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        MemoryUtil.memFree(data);
        return texture;
    }

    private static ByteBuffer generate() {
        long start = System.nanoTime();
        byte[] voxels = new byte[SIZE * SIZE * SIZE * 4];
        IntStream.range(0, SIZE).parallel().forEach(z -> {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    double u = (x + 0.5D) / SIZE;
                    double v = (y + 0.5D) / SIZE;
                    double w = (z + 0.5D) / SIZE;
                    double perlin = perlinFbm(u, v, w, BASE_CELLS, 6);
                    double worley = worleyFbm(u, v, w, BASE_CELLS);
                    double perlinWorley = remap(perlin, worley - 1.0D, 1.0D, 0.0D, 1.0D);
                    int i = ((z * SIZE + y) * SIZE + x) * 4;
                    voxels[i] = toByte(perlinWorley);
                    voxels[i + 1] = toByte(worleyFbm(u, v, w, BASE_CELLS * 2));
                    voxels[i + 2] = toByte(worleyFbm(u, v, w, BASE_CELLS * 4));
                    voxels[i + 3] = toByte(worleyFbm(u, v, w, BASE_CELLS * 8));
                }
            }
        });
        ByteBuffer buffer = MemoryUtil.memAlloc(voxels.length);
        buffer.put(voxels).flip();
        SplittheAtom.LOGGER.debug("Generated nuclear cloud noise in {} ms", (System.nanoTime() - start) / 1000000L);
        return buffer;
    }

    private static byte toByte(double value) {
        return (byte) Math.round(Math.max(0.0D, Math.min(1.0D, value)) * 255.0D);
    }

    private static double remap(double value, double fromLo, double fromHi, double toLo, double toHi) {
        return toLo + (value - fromLo) / (fromHi - fromLo) * (toHi - toLo);
    }

    private static double worleyFbm(double u, double v, double w, int cells) {
        return worley(u, v, w, cells) * 0.625D + worley(u, v, w, cells * 2) * 0.25D + worley(u, v, w, cells * 4) * 0.125D;
    }

    private static double worley(double u, double v, double w, int cells) {
        double x = u * cells;
        double y = v * cells;
        double z = w * cells;
        int cx = (int) Math.floor(x);
        int cy = (int) Math.floor(y);
        int cz = (int) Math.floor(z);
        double best = Double.MAX_VALUE;
        for (int oz = -1; oz <= 1; oz++) {
            for (int oy = -1; oy <= 1; oy++) {
                for (int ox = -1; ox <= 1; ox++) {
                    int gx = cx + ox;
                    int gy = cy + oy;
                    int gz = cz + oz;
                    int h = hash(Math.floorMod(gx, cells), Math.floorMod(gy, cells), Math.floorMod(gz, cells), cells);
                    double px = gx + unit(h) - x;
                    double py = gy + unit(h * 0x27d4eb2d) - y;
                    double pz = gz + unit(h * 0x165667b1) - z;
                    best = Math.min(best, px * px + py * py + pz * pz);
                }
            }
        }
        return 1.0D - Math.min(1.0D, Math.sqrt(best));
    }

    private static double perlinFbm(double u, double v, double w, int cells, int octaves) {
        double sum = 0.0D;
        double amplitude = 0.5D;
        double norm = 0.0D;
        for (int o = 0; o < octaves; o++) {
            sum += amplitude * perlin(u * cells, v * cells, w * cells, cells);
            norm += amplitude;
            amplitude *= 0.5D;
            cells *= 2;
        }
        return sum / norm * 0.5D + 0.5D;
    }

    private static double perlin(double x, double y, double z, int period) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double fx = x - x0;
        double fy = y - y0;
        double fz = z - z0;
        double ux = fade(fx);
        double uy = fade(fy);
        double uz = fade(fz);
        double result = 0.0D;
        for (int corner = 0; corner < 8; corner++) {
            int ix = corner & 1;
            int iy = (corner >> 1) & 1;
            int iz = (corner >> 2) & 1;
            int h = hash(Math.floorMod(x0 + ix, period), Math.floorMod(y0 + iy, period), Math.floorMod(z0 + iz, period),
                    period * 7 + 3);
            double gx = unit(h) * 2.0D - 1.0D;
            double gy = unit(h * 0x27d4eb2d) * 2.0D - 1.0D;
            double gz = unit(h * 0x165667b1) * 2.0D - 1.0D;
            double len = Math.sqrt(gx * gx + gy * gy + gz * gz) + 1e-9D;
            double dot = (gx * (fx - ix) + gy * (fy - iy) + gz * (fz - iz)) / len;
            double weight = (ix == 1 ? ux : 1.0D - ux) * (iy == 1 ? uy : 1.0D - uy) * (iz == 1 ? uz : 1.0D - uz);
            result += dot * weight;
        }
        return Math.max(-1.0D, Math.min(1.0D, result * 1.6D));
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0D - 15.0D) + 10.0D);
    }

    private static int hash(int x, int y, int z, int salt) {
        int h = x * 0x8da6b343 ^ y * 0xd8163841 ^ z * 0xcb1ab31f ^ salt * 0x9E3779B1;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h;
    }

    private static double unit(int h) {
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    static void release() {
        if (texture != 0) {
            GlStateManager._deleteTexture(texture);
            texture = 0;
        }
    }
}
