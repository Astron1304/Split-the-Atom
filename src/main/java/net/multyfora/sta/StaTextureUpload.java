package net.multyfora.sta;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class StaTextureUpload {

    private static final int[] UNPACK_PARAMS = {
            GL11.GL_UNPACK_ROW_LENGTH,
            GL11.GL_UNPACK_SKIP_ROWS,
            GL11.GL_UNPACK_SKIP_PIXELS,
            GL12.GL_UNPACK_IMAGE_HEIGHT,
            GL12.GL_UNPACK_SKIP_IMAGES,
            GL11.GL_UNPACK_ALIGNMENT
    };
    private static final int[] DEFAULTS = {0, 0, 0, 0, 0, 1};

    private StaTextureUpload() {
    }

    public static void withTightUnpack(Runnable upload) {
        int[] saved = new int[UNPACK_PARAMS.length];
        for (int i = 0; i < UNPACK_PARAMS.length; i++) {
            saved[i] = GL11.glGetInteger(UNPACK_PARAMS[i]);
            GL11.glPixelStorei(UNPACK_PARAMS[i], DEFAULTS[i]);
        }
        int unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        if (unpackBuffer != 0) {
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        }
        try {
            upload.run();
        } finally {
            if (unpackBuffer != 0) {
                GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
            }
            for (int i = 0; i < UNPACK_PARAMS.length; i++) {
                GL11.glPixelStorei(UNPACK_PARAMS[i], saved[i]);
            }
        }
    }
}
