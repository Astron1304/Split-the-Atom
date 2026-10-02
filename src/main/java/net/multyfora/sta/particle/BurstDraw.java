package net.multyfora.sta.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class BurstDraw {

    static final float WHITE_U = 0.25F;
    static final float WHITE_V = 0.25F;

    private BurstDraw() {
    }

    static void tri(VertexConsumer buf,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float r, float g, float b,
            float a0, float a1, float a2,
            int l0, int l1, int l2) {
        vert(buf, ax, ay, az, r, g, b, a0, l0);
        vert(buf, bx, by, bz, r, g, b, a1, l1);
        vert(buf, cx, cy, cz, r, g, b, a2, l2);
    }

    static void quad2(VertexConsumer buf,
            float ax, float ay, float az, float au, float av, float aA, int lA,
            float bx, float by, float bz, float bu, float bv, float aB, int lB,
            float cx, float cy, float cz, float cu, float cv, float aC, int lC,
            float dx, float dy, float dz, float du, float dv, float aD, int lD,
            float r, float g, float b, float backMul) {
        vertUv(buf, ax, ay, az, au, av, r, g, b, aA, lA);
        vertUv(buf, bx, by, bz, bu, bv, r, g, b, aB, lB);
        vertUv(buf, cx, cy, cz, cu, cv, r, g, b, aC, lC);
        vertUv(buf, ax, ay, az, au, av, r, g, b, aA, lA);
        vertUv(buf, cx, cy, cz, cu, cv, r, g, b, aC, lC);
        vertUv(buf, dx, dy, dz, du, dv, r, g, b, aD, lD);
        vertUv(buf, cx, cy, cz, cu, cv, r, g, b, aC * backMul, lC);
        vertUv(buf, bx, by, bz, bu, bv, r, g, b, aB * backMul, lB);
        vertUv(buf, ax, ay, az, au, av, r, g, b, aA * backMul, lA);
        vertUv(buf, dx, dy, dz, du, dv, r, g, b, aD * backMul, lD);
        vertUv(buf, cx, cy, cz, cu, cv, r, g, b, aC * backMul, lC);
        vertUv(buf, ax, ay, az, au, av, r, g, b, aA * backMul, lA);
    }

    static void vert(VertexConsumer buf,
            float x, float y, float z, float r, float g, float b, float a, int light) {
        vertUv(buf, x, y, z, WHITE_U, WHITE_V, r, g, b, a, light);
    }

    static void vertUv(VertexConsumer buf,
            float x, float y, float z, float u, float v, float r, float g, float b, float a, int light) {
        buf.addVertex(x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setLight(light);
    }

    static float clamp01(float v) {
        return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
    }

    static float pow(float base, float exp) {
        return (float) Math.pow(base, exp);
    }

    static float ease(float u, float k) {
        return 1.0F - pow(1.0F - clamp01(u), k);
    }

    static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp01(t);
    }

    static float frac(float v) {
        return v - (float) Math.floor(v);
    }
}
