package net.multyfora.sta.hologram;

import java.util.Arrays;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.world.phys.Vec3;

final class QuadSink {

    private float[] positions = new float[3 * 1024];
    private int[] colors = new int[1024];
    private int count;

    void add(Vec3 at, int r, int g, int b, int a) {
        add((float) at.x, (float) at.y, (float) at.z, r, g, b, a);
    }

    void add(float x, float y, float z, int r, int g, int b, int a) {
        if (count == colors.length) {
            positions = Arrays.copyOf(positions, positions.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        positions[count * 3] = x;
        positions[count * 3 + 1] = y;
        positions[count * 3 + 2] = z;
        colors[count] = (a << 24) | (r << 16) | (g << 8) | b;
        count++;
    }

    boolean isEmpty() {
        return count == 0;
    }

    void flush(VertexConsumer consumer, Matrix4f pose) {
        for (int i = 0; i < count; i++) {
            consumer.addVertex(pose, positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2]).setColor(colors[i]);
        }
        count = 0;
    }

    void clear() {
        count = 0;
    }
}
