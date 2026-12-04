package net.multyfora.sta.radiation.client;

import java.util.ArrayDeque;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.client.event.ScreenEvent;

public final class RadiationTrail {

    private static final int MAX_PUFFS = 96;
    private static final int MAX_SPARKS = 24;
    private static final int MAX_STEPS = 32;
    private static final float PUFF_MILLIS = 600.0F;
    private static final float SPARK_MILLIS = 850.0F;
    private static final float PUFF_SPACING = 2.5F;
    private static final float SPARK_SPACING = 11.0F;
    private static final float TRAIL_Z = 300.0F;

    private static final ArrayDeque<Puff> PUFFS = new ArrayDeque<>();
    private static final ArrayDeque<Spark> SPARKS = new ArrayDeque<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private static boolean tracking;
    private static float lastX;
    private static float lastY;
    private static long lastMillis;
    private static float sparkDebt;

    private record Puff(float x, float y, long born, int color, float strength) {
    }

    private record Spark(float x, float y, float vx, float vy, long born, int color, float strength) {
    }

    private RadiationTrail() {
    }

    public static void onScreenRender(ScreenEvent.Render.Post event) {
        long now = Util.getMillis();
        ItemStack carried = event.getScreen() instanceof AbstractContainerScreen<?> screen
                ? screen.getMenu().getCarried() : ItemStack.EMPTY;
        float strength = RadiationGlow.strength(carried);
        if (strength > 0.0F) {
            follow(event.getMouseX(), event.getMouseY(), now, RadiationGlow.tint(carried), strength);
        } else {
            tracking = false;
        }
        while (!PUFFS.isEmpty() && now - PUFFS.peekFirst().born() >= PUFF_MILLIS) {
            PUFFS.pollFirst();
        }
        while (!SPARKS.isEmpty() && now - SPARKS.peekFirst().born() >= SPARK_MILLIS) {
            SPARKS.pollFirst();
        }
        if (PUFFS.isEmpty() && SPARKS.isEmpty()) {
            return;
        }
        draw(event.getGuiGraphics(), now);
    }

    private static void follow(float x, float y, long now, int color, float strength) {
        if (!tracking) {
            tracking = true;
            lastX = x;
            lastY = y;
            lastMillis = now;
            sparkDebt = 0.0F;
            return;
        }
        float dx = x - lastX;
        float dy = y - lastY;
        float distance = Mth.sqrt(dx * dx + dy * dy);
        if (distance < PUFF_SPACING) {
            return;
        }
        int steps = Math.min(MAX_STEPS, Mth.ceil(distance / PUFF_SPACING));
        for (int i = 1; i <= steps; i++) {
            float t = i / (float) steps;
            long born = lastMillis + (long) ((now - lastMillis) * t);
            if (PUFFS.size() >= MAX_PUFFS) {
                PUFFS.pollFirst();
            }
            PUFFS.addLast(new Puff(lastX + dx * t, lastY + dy * t, born, color, strength));
        }
        sparkDebt += distance;
        while (sparkDebt >= SPARK_SPACING) {
            sparkDebt -= SPARK_SPACING;
            float t = RANDOM.nextFloat();
            if (SPARKS.size() >= MAX_SPARKS) {
                SPARKS.pollFirst();
            }
            SPARKS.addLast(new Spark(lastX + dx * t + (RANDOM.nextFloat() - 0.5F) * 9.0F,
                    lastY + dy * t + (RANDOM.nextFloat() - 0.5F) * 9.0F,
                    (RANDOM.nextFloat() - 0.5F) * 10.0F - dx * 0.15F,
                    -3.0F - RANDOM.nextFloat() * 9.0F - dy * 0.15F, now, color, strength));
        }
        lastX = x;
        lastY = y;
        lastMillis = now;
    }

    private static void draw(GuiGraphics graphics, long now) {
        graphics.flush();
        Matrix4f matrix = graphics.pose().last().pose();
        RenderSystem.enableDepthTest();
        BufferBuilder buffer = RadiationGlow.begin();
        for (Puff puff : PUFFS) {
            float fade = 1.0F - Mth.clamp((now - puff.born()) / PUFF_MILLIS, 0.0F, 1.0F);
            float size = 8.0F + 12.0F * fade;
            float alpha = 0.24F * (0.4F + 0.6F * puff.strength()) * fade * Mth.sqrt(fade);
            RadiationGlow.quad(buffer, matrix, puff.x() - size / 2.0F, puff.y() - size / 2.0F, size, size, TRAIL_Z,
                    0.0F, 1.0F, puff.color(), alpha);
        }
        for (Spark spark : SPARKS) {
            float age = Mth.clamp((now - spark.born()) / SPARK_MILLIS, 0.0F, 1.0F);
            float seconds = (now - spark.born()) / 1000.0F;
            float x = spark.x() + spark.vx() * seconds;
            float y = spark.y() + spark.vy() * seconds;
            float alpha = Mth.sin(age * Mth.PI) * (0.5F + 0.4F * spark.strength());
            RadiationGlow.quad(buffer, matrix, x, y, 1.0F, 1.0F, TRAIL_Z, 0.5F, 0.5F, spark.color(), alpha);
            RadiationGlow.quad(buffer, matrix, x - 1.0F, y, 3.0F, 1.0F, TRAIL_Z, 0.5F, 0.5F, spark.color(),
                    alpha * 0.3F);
            RadiationGlow.quad(buffer, matrix, x, y - 1.0F, 1.0F, 3.0F, TRAIL_Z, 0.5F, 0.5F, spark.color(),
                    alpha * 0.3F);
        }
        RadiationGlow.end(buffer);
    }
}
