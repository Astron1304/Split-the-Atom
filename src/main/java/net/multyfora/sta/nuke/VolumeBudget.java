package net.multyfora.sta.nuke;

import java.util.Arrays;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

final class VolumeBudget {

    private static final int FRAMES = 4;
    private static final double NEAR_MILLIS = 4.5D;
    private static final double FAR_MILLIS = 3.5D;
    private static final double SMOOTHING = 0.15D;
    private static final int[] QUERIES = new int[FRAMES * 2];
    private static final boolean[] PENDING = new boolean[FRAMES];
    private static final double[] SCALE = new double[FRAMES];
    private static int frame;
    private static double millis;
    private static boolean near;
    private static boolean started;

    private VolumeBudget() {
    }

    static boolean near() {
        int slot = frame % FRAMES;
        if (PENDING[slot] && GL15.glGetQueryObjecti(QUERIES[slot * 2 + 1], GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            long start = GL33.glGetQueryObjecti64(QUERIES[slot * 2], GL15.GL_QUERY_RESULT);
            long end = GL33.glGetQueryObjecti64(QUERIES[slot * 2 + 1], GL15.GL_QUERY_RESULT);
            double sample = Math.max(0L, end - start) / 1.0e6D * SCALE[slot];
            millis = millis <= 0.0D ? sample : millis + (sample - millis) * SMOOTHING;
            PENDING[slot] = false;
            if (millis > NEAR_MILLIS) {
                near = true;
            } else if (millis < FAR_MILLIS) {
                near = false;
            }
        }
        return near;
    }

    static void begin() {
        if (QUERIES[0] == 0) {
            GL15.glGenQueries(QUERIES);
        }
        GL33.glQueryCounter(QUERIES[frame % FRAMES * 2], GL33.GL_TIMESTAMP);
        started = true;
    }

    static void end(double farScale) {
        if (!started) {
            return;
        }
        int slot = frame % FRAMES;
        GL33.glQueryCounter(QUERIES[slot * 2 + 1], GL33.GL_TIMESTAMP);
        PENDING[slot] = true;
        SCALE[slot] = farScale;
        started = false;
        frame++;
    }

    static void reset() {
        if (QUERIES[0] != 0) {
            GL15.glDeleteQueries(QUERIES);
            Arrays.fill(QUERIES, 0);
        }
        Arrays.fill(PENDING, false);
        millis = 0.0D;
        near = false;
        started = false;
        frame = 0;
    }
}
