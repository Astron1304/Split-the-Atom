package net.multyfora.sta;

import java.io.IOException;
import java.io.InputStream;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class StaModLogo {

    private static final ResourceLocation STRIP = ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/mod_logo.png");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "dynamic/mod_logo");
    private static final long FRAME_MS = 40;

    private static NativeImage strip;
    private static DynamicTexture texture;
    private static int frames;
    private static int shownFrame = -1;
    private static boolean failed;

    private StaModLogo() {}

    public static ResourceLocation texture() {
        if (texture == null && !failed) {
            load();
        }
        return texture == null ? null : TEXTURE;
    }

    public static void tick() {
        if (texture == null) {
            return;
        }
        int frame = (int) ((Util.getMillis() / FRAME_MS) % frames);
        if (frame == shownFrame) {
            return;
        }
        shownFrame = frame;
        int size = strip.getWidth();
        strip.copyRect(texture.getPixels(), 0, frame * size, 0, 0, size, size, false, false);
        texture.upload();
    }

    private static void load() {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(STRIP)) {
            strip = NativeImage.read(in);
        } catch (IOException e) {
            failed = true;
            SplittheAtom.LOGGER.warn("Could not load animated mod logo", e);
            return;
        }
        int size = strip.getWidth();
        frames = Math.max(1, strip.getHeight() / size);
        texture = new DynamicTexture(size, size, false) {
            @Override
            public void upload() {
                NativeImage pixels = getPixels();
                if (pixels != null) {
                    bind();
                    pixels.upload(0, 0, 0, 0, 0, pixels.getWidth(), pixels.getHeight(), true, false, false, false);
                }
            }
        };
        mc.getTextureManager().register(TEXTURE, texture);
        shownFrame = -1;
        tick();
    }
}
