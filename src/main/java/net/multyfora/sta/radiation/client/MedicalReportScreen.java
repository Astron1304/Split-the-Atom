package net.multyfora.sta.radiation.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.PlayerRadiation;
import net.multyfora.sta.radiation.RadiationFormat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class MedicalReportScreen extends Screen {

    private static final ResourceLocation SHEET =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/medical_report.png");
    private static final ResourceLocation FX =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/medical_report_fx.png");
    private static final ResourceLocation GLARE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/medical_report_glare.png");
    private static final int WIDTH = 260;
    private static final int HEIGHT = 316;
    private static final int PAPER_X = 12;
    private static final int PAPER_Y = 20;
    private static final int PAPER_U = 264;
    private static final int PAPER_W = 236;
    private static final int PAPER_H = 288;
    private static final int CLIP_U = 264;
    private static final int CLIP_V = 292;
    private static final int CLIP_W = 96;
    private static final int CLIP_H = 40;
    private static final int CLIP_X = (WIDTH - CLIP_W) / 2;
    private static final int CLIP_Y = -8;
    private static final int SHADOW_PAD = 24;
    private static final int LEFT = PAPER_X + 10;
    private static final int RIGHT = PAPER_X + PAPER_W - 10;
    private static final int TABLE_Y = 82;
    private static final int CHART_X = LEFT;
    private static final int CHART_Y = 131;
    private static final int CHART_W = 112;
    private static final int CHART_H = 46;
    private static final int ORGANS_X = 146;
    private static final int ORGANS_Y = 131;
    private static final int STAMP_X = 200;
    private static final int STAMP_Y = 44;
    private static final float MAX_YAW = 9.0F;
    private static final float MAX_PITCH = 7.0F;
    private static final float DEPTH = 640.0F;
    private static final float TYPE_SPEED = 260.0F;
    private static final float CHART_AT = 0.9F;
    private static final float STAMP_AT = 1.45F;
    private static final float PEN_AT = 1.8F;
    private static final float CLOSE_SECONDS = 0.38F;
    private static final float Z_HIGHLIGHT = 2.0F;
    private static final float Z_INK = 2.4F;
    private static final float Z_PLOT = 2.8F;
    private static final float Z_HOVER = 3.2F;
    private static final float Z_STAMP = 3.6F;
    private static final float Z_PEN = 4.0F;
    private static final float Z_CLIP = 8.0F;
    private static final float Z_GLARE = 9.0F;
    private static final float Z_NOTE = 14.0F;

    private static final int INK = 0xFF25272C;
    private static final int FADED = 0xFF7A7D84;
    private static final int RULE = 0xFFCDC9BE;
    private static final int GRID = 0xFFDDE1E4;
    private static final int NORMAL_LINE = 0xFFB4B0A6;
    private static final int RED_PEN = 0xFFB0271F;
    private static final int BLUE = 0xFF2F55A4;
    private static final int HIGHLIGHT = 0x66F0D64A;
    private static final int[] SERIES = {INK, BLUE, 0xFF70747C};
    private static final String[] KEYS = {"neutrophils", "platelets", "lymphocytes"};
    private static final String[] TAGS = {"Neutrophils", "Platelets", "Lymphocytes"};
    private static final float[] NORMAL = {4.0F, 250.0F, 2.0F};
    private static final float[][] RANGE = {{1.8F, 7.5F}, {150.0F, 400.0F}, {1.0F, 3.0F}};
    private static final float[] CRITICAL = {0.5F, 50.0F, 0.5F};

    private final CompoundTag report;
    private final Spring yaw = new Spring();
    private final Spring pitch = new Spring();
    private final Spring roll = new Spring();
    private final Spring rise = new Spring();
    private final Spring push = new Spring();
    private final Spring lift = new Spring();
    private final float[] highlight = new float[8];
    private final List<Mark> marks = new ArrayList<>();
    private long opened;
    private long lastFrame;
    private long closingAt = -1L;
    private float skipped;
    private boolean stamped;
    private Matrix3f inverse;
    private Matrix4f board;
    private float hoverX = -1000.0F;
    private float hoverY = -1000.0F;

    public MedicalReportScreen(CompoundTag report) {
        super(Component.translatable("screen.sta.medical.title"));
        this.report = report;
        rise.value = 1.0F;
        pitch.value = 30.0F;
        roll.value = -7.0F;
    }

    @Override
    protected void init() {
        if (opened == 0L) {
            opened = Util.getMillis();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.85F, 0.9F));
        }
        marks.clear();
        for (int i = 0; i < 3; i++) {
            if (value(i) < CRITICAL[i]) {
                int w = font.width(flag(i));
                marks.add(new Mark(RIGHT - w / 2.0F, rowY(i) + 3.5F, w / 2.0F + 5.0F, 7.0F, i * 1.7F, false));
            }
        }
        int[] levels = levels();
        for (int i = 0; i < levels.length; i++) {
            if (levels[i] >= 3) {
                Component word = organWord(i, levels[i]);
                int w = font.width(word);
                marks.add(new Mark(RIGHT - w / 2.0F, ORGANS_Y + i * 11 + 3.5F, w / 2.0F + 4.0F, 7.0F, 3.1F + i, false));
            }
        }
        if (report.getInt("Cancer") > 0) {
            int w = font.width(Component.translatable("screen.sta.medical.malignancy"));
            marks.add(new Mark(ORGANS_X + w / 2.0F, ORGANS_Y + 5 * 11 + 10.0F, w / 2.0F + 2.0F, 0.0F, 0.6F, true));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (closingAt < 0L) {
            closingAt = Util.getMillis();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.25F, 0.7F));
        }
    }

    @Override
    public void tick() {
        if (closing() >= 1.0F) {
            super.onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closingAt >= 0L) {
            return true;
        }
        Vector3f point = toBoard(mouseX, mouseY);
        if (point == null || !onBoard(point.x, point.y)) {
            onClose();
            return true;
        }
        if (age() < PEN_AT + marks.size() * 0.3F + 0.4F) {
            skipped += PEN_AT + marks.size() * 0.3F + 0.4F - age();
        }
        float nx = (point.x - WIDTH / 2.0F) / (WIDTH / 2.0F);
        float ny = (point.y - HEIGHT / 2.0F) / (HEIGHT / 2.0F);
        yaw.velocity += nx * 70.0F;
        pitch.velocity -= ny * 60.0F;
        push.velocity -= 110.0F;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PUT, 1.4F, 0.35F));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float presence = presence();
        int top = Math.round(0x98 * presence) << 24 | 0x0B0D11;
        int bottom = Math.round(0xC4 * presence) << 24 | 0x050608;
        graphics.fillGradient(0, 0, width, height, top, bottom);
        quad(graphics, FX, 0, 0, width, height, 0.0F, 384, 384, 128, 128, 512, alpha(0xFFFFFF, presence));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float dt = lastFrame == 0L ? 0.0F : Math.min(0.05F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        float age = age();
        animate(mouseX, mouseY, dt, age);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!stamped && age >= STAMP_AT) {
            stamped = true;
            push.velocity -= 150.0F;
            pitch.velocity += 22.0F;
            roll.velocity -= 9.0F;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PUT, 0.75F, 1.0F));
        }
        shadow(graphics);
        graphics.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        Matrix4f perspective = perspective();
        view.mul(perspective);
        RenderSystem.applyModelViewMatrix();
        PoseStack pose = graphics.pose();
        pose.pushPose();
        boardPose(pose, age);
        board = new Matrix4f(perspective).mul(pose.last().pose());
        inverse = new Matrix3f(board.m00(), board.m01(), board.m03(), board.m10(), board.m11(), board.m13(),
                board.m30(), board.m31(), board.m33()).invert();
        Vector3f hover = toBoard(mouseX, mouseY);
        hoverX = hover == null ? -1000.0F : hover.x;
        hoverY = hover == null ? -1000.0F : hover.y;
        drawBoard(graphics, age, dt);
        pose.popPose();
        graphics.flush();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        chartNote(graphics, age);
    }

    private void animate(int mouseX, int mouseY, float dt, float age) {
        float closing = closing();
        float nx = Mth.clamp((mouseX - width / 2.0F) / (width / 2.0F), -1.0F, 1.0F);
        float ny = Mth.clamp((mouseY - height / 2.0F) / (height / 2.0F), -1.0F, 1.0F);
        boolean live = closingAt < 0L && age > 0.3F;
        boolean over = live && onBoard(hoverX, hoverY);
        float tiltStiffness = 95.0F;
        float tiltDamping = 2.0F * Mth.sqrt(tiltStiffness) * 0.5F;
        if (closingAt >= 0L) {
            rise.step(1.35F, 140.0F, 2.0F * Mth.sqrt(140.0F) * 0.9F, dt);
            pitch.step(26.0F, tiltStiffness, tiltDamping, dt);
            roll.step(6.0F, tiltStiffness, tiltDamping, dt);
            yaw.step(0.0F, tiltStiffness, tiltDamping, dt);
        } else {
            rise.step(0.0F, 75.0F, 2.0F * Mth.sqrt(75.0F) * 0.62F, dt);
            yaw.step(live ? nx * MAX_YAW : 0.0F, tiltStiffness, tiltDamping, dt);
            pitch.step(live ? -ny * MAX_PITCH : 0.0F, tiltStiffness, tiltDamping, dt);
            roll.step(0.0F, 60.0F, 2.0F * Mth.sqrt(60.0F) * 0.45F, dt);
        }
        push.step(0.0F, 260.0F, 13.0F, dt);
        lift.step(over ? 1.0F : 0.0F, 120.0F, 2.0F * Mth.sqrt(120.0F) * 0.8F, dt);
        float rate = Math.min(1.0F, dt * 14.0F);
        for (int i = 0; i < highlight.length; i++) {
            float target = closing <= 0.0F && rowHovered(i) && age > rowTime(i) + 0.2F ? 1.0F : 0.0F;
            highlight[i] += (target - highlight[i]) * rate;
        }
    }

    private Matrix4f perspective() {
        return new Matrix4f().translation(width / 2.0F, height / 2.0F, 0.0F)
                .mul(new Matrix4f().m23(-1.0F / DEPTH))
                .translate(-width / 2.0F, -height / 2.0F, 0.0F);
    }

    private float fit() {
        return Math.min(1.0F, Math.min((float) width / (WIDTH + 16), (float) height / (HEIGHT + 16)));
    }

    private void boardPose(PoseStack pose, float age) {
        float bob = Mth.sin(age * 1.1F) * 0.8F;
        pose.translate(width / 2.0F, height / 2.0F + rise.value * height + bob, push.value + lift.value * 12.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(roll.value + Mth.sin(age * 0.7F) * 0.3F));
        pose.mulPose(Axis.XP.rotationDegrees(pitch.value));
        pose.mulPose(Axis.YP.rotationDegrees(yaw.value));
        float scale = fit();
        pose.scale(scale, scale, scale);
        pose.translate(-WIDTH / 2.0F, -HEIGHT / 2.0F, 0.0F);
    }

    private void shadow(GuiGraphics graphics) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        float scale = fit() * (1.0F + lift.value * 0.015F);
        float dx = 5.0F - yaw.value * 0.5F + lift.value * 3.0F;
        float dy = 9.0F + pitch.value * 0.5F + lift.value * 5.0F + push.value * 0.05F;
        pose.translate(width / 2.0F + dx, height / 2.0F + rise.value * height + dy, 0.0F);
        pose.scale(scale, scale, 1.0F);
        pose.translate(-WIDTH / 2.0F - SHADOW_PAD, -HEIGHT / 2.0F - SHADOW_PAD, 0.0F);
        float strength = presence() * (0.78F - lift.value * 0.12F);
        quad(graphics, FX, 0, 0, WIDTH + SHADOW_PAD * 2, HEIGHT + SHADOW_PAD * 2, 0.0F, 0, 0,
                WIDTH + SHADOW_PAD * 2, HEIGHT + SHADOW_PAD * 2, 512, alpha(0xFFFFFF, strength));
        pose.popPose();
    }

    private void drawBoard(GuiGraphics graphics, float age, float dt) {
        PoseStack pose = graphics.pose();
        shaded(graphics, SHEET, 0, 0, WIDTH, HEIGHT, 0.0F, 0, 0, 0.82F);
        pose.pushPose();
        pose.translate(PAPER_X + PAPER_W / 2.0F + 2.5F, PAPER_Y + PAPER_H / 2.0F + 2.0F, 0.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(1.4F));
        pose.translate(-PAPER_W / 2.0F, -PAPER_H / 2.0F, 0.0F);
        shaded(graphics, SHEET, 0, 0, PAPER_W, PAPER_H, 0.0F, PAPER_U, 0, 0.86F);
        pose.popPose();
        shaded(graphics, SHEET, PAPER_X, PAPER_Y, PAPER_W, PAPER_H, 1.0F, PAPER_U, 0, 1.0F);

        layer(graphics, Z_HIGHLIGHT, () -> highlights(graphics));
        layer(graphics, Z_INK, () -> {
            header(graphics, age);
            table(graphics, age);
            chartFrame(graphics, age);
            organs(graphics, age);
            footer(graphics, age);
        });
        layer(graphics, Z_PLOT, () -> plot(graphics, age));
        layer(graphics, Z_HOVER, () -> chartHover(graphics, age));
        layer(graphics, Z_STAMP, () -> stamp(graphics, age));
        layer(graphics, Z_PEN, () -> pen(graphics, age));

        float sx = 2.0F - yaw.value * 0.35F;
        float sy = 4.0F + pitch.value * 0.35F;
        quad(graphics, SHEET, CLIP_X + sx, CLIP_Y + sy, CLIP_W, CLIP_H, Z_PEN + 0.3F, CLIP_U, CLIP_V, CLIP_W, CLIP_H,
                512, 0x50000000);
        shaded(graphics, SHEET, CLIP_X, CLIP_Y, CLIP_W, CLIP_H, Z_CLIP, CLIP_U, CLIP_V, 1.0F);

        float tilt = Mth.clamp(Mth.sqrt(sq(yaw.value / MAX_YAW) + sq(pitch.value / MAX_PITCH)), 0.0F, 1.6F);
        float offset = 150.0F - yaw.value / MAX_YAW * 70.0F + pitch.value / MAX_PITCH * 45.0F;
        quad(graphics, GLARE, PAPER_X, PAPER_Y, PAPER_W, PAPER_H, Z_GLARE, offset, 0.0F, PAPER_W, PAPER_H, 256,
                alpha(0xFFFFFF, 0.05F + 0.2F * tilt));
    }

    private void layer(GuiGraphics graphics, float z, Runnable draw) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, z);
        draw.run();
        graphics.pose().popPose();
    }

    private void highlights(GuiGraphics graphics) {
        for (int i = 0; i < highlight.length; i++) {
            float h = highlight[i];
            if (h < 0.01F) {
                continue;
            }
            int x0 = (i < 3 ? LEFT : ORGANS_X) - 2;
            int x1 = RIGHT + 2;
            int y = rowY(i) - 1;
            int end = x0 + Math.round((x1 - x0) * ease(h));
            graphics.fill(x0, y, end, y + 10, HIGHLIGHT);
            graphics.fill(x0 + 1, y - 1, end - 1, y, HIGHLIGHT & 0x00FFFFFF | 0x2A000000);
        }
    }

    private void header(GuiGraphics graphics, float age) {
        type(graphics, Component.literal(title.getString().toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.BOLD),
                LEFT, 32, INK, 0.25F, age);
        type(graphics, Component.translatable("screen.sta.medical.patient", report.getString("Patient")), LEFT, 43,
                FADED, 0.35F, age);
        Component label = Component.translatable("screen.sta.medical.diagnosis");
        type(graphics, label, LEFT, 54, FADED, 0.42F, age);
        type(graphics, Component.translatable("screen.sta.medical.phase." + report.getInt("Phase")),
                LEFT + font.width(label) + 4, 54, INK, 0.48F, age);
        rule(graphics, 66, 0.5F, age);
    }

    private void table(GuiGraphics graphics, float age) {
        int y = TABLE_Y - 11;
        type(graphics, Component.translatable("screen.sta.medical.test"), LEFT + 10, y, FADED, 0.55F, age);
        typeRight(graphics, Component.translatable("screen.sta.medical.result"), 126, y, FADED, 0.55F, age);
        type(graphics, Component.translatable("screen.sta.medical.units"), 132, y, FADED, 0.55F, age);
        type(graphics, Component.translatable("screen.sta.medical.range"), 170, y, FADED, 0.55F, age);
        typeRight(graphics, Component.translatable("screen.sta.medical.flag"), RIGHT, y, FADED, 0.55F, age);
        for (int i = 0; i < 3; i++) {
            float start = rowTime(i);
            if (age < start) {
                continue;
            }
            int row = rowY(i);
            swatch(graphics, LEFT, row + 3, i, Mth.clamp((age - start) / 0.15F, 0.0F, 1.0F));
            type(graphics, Component.translatable("screen.sta.medical." + KEYS[i]), LEFT + 10, row, INK, start, age);
            float count = ease(Mth.clamp((age - start) / 0.5F, 0.0F, 1.0F));
            boolean abnormal = !flag(i).isEmpty();
            Component result = Component.literal(number(i, value(i) * count))
                    .withStyle(abnormal ? ChatFormatting.BOLD : ChatFormatting.RESET);
            graphics.drawString(font, result, 126 - font.width(result), row, INK, false);
            type(graphics, Component.translatable("screen.sta.medical.unit"), 132, row, FADED, start + 0.05F, age);
            type(graphics, Component.literal(number(i, RANGE[i][0]) + "-" + number(i, RANGE[i][1])), 170, row, FADED,
                    start + 0.08F, age);
            if (abnormal && count >= 1.0F) {
                Component flag = Component.literal(flag(i)).withStyle(ChatFormatting.BOLD);
                graphics.drawString(font, flag, RIGHT - font.width(flag), row, INK, false);
            }
        }
        rule(graphics, 113, 0.82F, age);
    }

    private void chartFrame(GuiGraphics graphics, float age) {
        type(graphics, Component.translatable("screen.sta.medical.counts"), LEFT, CHART_Y - 12, FADED, CHART_AT - 0.05F,
                age);
        float shown = Mth.clamp((age - CHART_AT) / 0.25F, 0.0F, 1.0F);
        if (shown <= 0.0F) {
            return;
        }
        int right = CHART_X + Math.round(CHART_W * ease(shown));
        for (float level : new float[] {0.25F, 0.5F, 0.75F}) {
            int y = chartY(level);
            graphics.fill(CHART_X, y, right, y + 1, GRID);
        }
        for (int day = 0; day < PlayerRadiation.SAMPLE_DAYS; day += 7) {
            int x = chartX(day);
            if (x < right) {
                graphics.fill(x, CHART_Y, x + 1, CHART_Y + CHART_H, GRID);
            }
        }
        int full = chartY(1.0F);
        for (int x = CHART_X; x < right; x += 3) {
            graphics.fill(x, full, x + 2, full + 1, NORMAL_LINE);
        }
        graphics.fill(CHART_X, CHART_Y + CHART_H, right, CHART_Y + CHART_H + 1, RULE);
        if (shown >= 1.0F) {
            int y = CHART_Y + CHART_H + 3;
            graphics.drawString(font, Component.translatable("screen.sta.medical.ago", PlayerRadiation.SAMPLE_DAYS - 1),
                    CHART_X, y, FADED, false);
            Component today = Component.translatable("screen.sta.medical.today");
            graphics.drawString(font, today, CHART_X + CHART_W - font.width(today), y, FADED, false);
        }
    }

    private void plot(GuiGraphics graphics, float age) {
        float progress = ease(Mth.clamp((age - CHART_AT - 0.15F) / 0.85F, 0.0F, 1.0F));
        if (progress <= 0.0F) {
            return;
        }
        float reveal = CHART_X + progress * (CHART_W - 1);
        int count = sampleCount();
        for (int series = 2; series >= 0; series--) {
            float lastX = Float.NaN;
            float lastY = 0.0F;
            float tipX = Float.NaN;
            float tipY = 0.0F;
            for (int i = count - 1; i >= 0; i--) {
                float x = chartX(i);
                float y = chartY(sample(i, series));
                if (Float.isNaN(lastX)) {
                    if (x <= reveal) {
                        line(graphics, x, y, x, y, SERIES[series], series == 2);
                        tipX = x;
                        tipY = y;
                    }
                } else if (lastX <= reveal) {
                    float endX = Math.min(x, reveal);
                    float endY = x == lastX ? y : Mth.lerp((endX - lastX) / (x - lastX), lastY, y);
                    line(graphics, lastX, lastY, endX, endY, SERIES[series], series == 2);
                    tipX = endX;
                    tipY = endY;
                }
                lastX = x;
                lastY = y;
            }
            if (progress < 1.0F && !Float.isNaN(tipX)) {
                int px = Math.round(tipX);
                int py = Math.round(tipY);
                graphics.fill(px - 1, py - 1, px + 1, py + 1, SERIES[series]);
            }
        }
    }

    private void chartHover(GuiGraphics graphics, float age) {
        int day = hoveredDay(age);
        if (day < 0) {
            return;
        }
        int x = chartX(day);
        for (int y = CHART_Y; y < CHART_Y + CHART_H; y += 2) {
            graphics.fill(x, y, x + 1, y + 1, FADED);
        }
        for (int series = 0; series < 3; series++) {
            int y = chartY(sample(day, series));
            graphics.fill(x - 2, y - 2, x + 3, y + 3, 0xFFF3F1EC);
            graphics.pose().translate(0.0F, 0.0F, 0.1F);
            graphics.fill(x - 1, y - 1, x + 2, y + 2, SERIES[series]);
        }
    }

    private void chartNote(GuiGraphics graphics, float age) {
        int day = hoveredDay(age);
        if (day < 0) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(day == 0 ? Component.translatable("screen.sta.medical.today")
                : Component.translatable("screen.sta.medical.ago", day));
        int width = font.width(lines.get(0));
        for (int series = 0; series < 3; series++) {
            Component line = Component.translatable("screen.sta.medical." + KEYS[series]).append(" ")
                    .append(number(series, sample(day, series) * NORMAL[series]));
            lines.add(line);
            width = Math.max(width, font.width(line) + 9);
        }
        int boxW = width + 10;
        int boxH = lines.size() * 10 + 7;
        int x = chartX(day) + 8;
        if (x + boxW > PAPER_X + PAPER_W - 2) {
            x = chartX(day) - 8 - boxW;
        }
        Vector4f corner = board.transform(new Vector4f(x, CHART_Y - 6, Z_NOTE, 1.0F));
        Vector4f across = board.transform(new Vector4f(x + 10, CHART_Y - 6, Z_NOTE, 1.0F));
        float scale = Mth.sqrt(sq(across.x / across.w - corner.x / corner.w)
                + sq(across.y / across.w - corner.y / corner.w)) / 10.0F;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(corner.x / corner.w, corner.y / corner.w, 400.0F);
        pose.scale(scale, scale, 1.0F);
        x = 0;
        int y = 0;
        graphics.fill(x + 2, y + 3, x + boxW + 2, y + boxH + 3, 0x30000000);
        graphics.fill(x, y, x + boxW, y + boxH, 0xFFBFBAAE);
        graphics.fill(x + 1, y + 1, x + boxW - 1, y + boxH - 1, 0xFFF7F5EF);
        graphics.fill(x + 1, y + 1, x + boxW - 1, y + 2, 0xFFFFFFFF);
        graphics.drawString(font, lines.get(0), x + 5, y + 4, FADED, false);
        for (int series = 0; series < 3; series++) {
            int row = y + 4 + (series + 1) * 10;
            swatch(graphics, x + 5, row + 3, series, 1.0F);
            graphics.drawString(font, lines.get(series + 1), x + 14, row, INK, false);
        }
        pose.popPose();
    }

    private void organs(GuiGraphics graphics, float age) {
        type(graphics, Component.translatable("screen.sta.medical.organs"), ORGANS_X, ORGANS_Y - 12, FADED,
                CHART_AT - 0.05F, age);
        String[] keys = {"gut", "skin", "fever", "nausea", "organ"};
        int[] levels = levels();
        for (int i = 0; i < keys.length; i++) {
            float start = rowTime(i + 3);
            int y = ORGANS_Y + i * 11;
            type(graphics, Component.translatable("screen.sta.medical." + keys[i]), ORGANS_X, y,
                    levels[i] == 0 ? FADED : INK, start, age);
            Component word = organWord(i, levels[i]);
            typeRight(graphics, word, RIGHT, y, levels[i] == 0 ? FADED : INK, start + 0.06F, age);
        }
        if (report.getInt("Cancer") > 0) {
            type(graphics, Component.translatable("screen.sta.medical.malignancy").withStyle(ChatFormatting.BOLD),
                    ORGANS_X, ORGANS_Y + 5 * 11 + 1, INK, rowTime(8), age);
        }
        rule(graphics, 196, 1.0F, age);
    }

    private Component organWord(int index, int level) {
        String key = new String[] {"gut", "skin", "fever", "nausea", "organ"}[index];
        Component word = Component.translatable("screen.sta.medical." + key + "." + level);
        return level >= 2 ? word.copy().withStyle(ChatFormatting.BOLD) : word;
    }

    private int[] levels() {
        float mucosa = report.getFloat("Mucosa");
        float fever = report.getFloat("Fever");
        float nausea = report.getFloat("Nausea");
        float failure = Math.max(report.getFloat("Failure"), report.getFloat("Vascular"));
        return new int[] {
                mucosa > 0.85F ? 0 : mucosa > 0.6F ? 1 : mucosa > 0.35F ? 2 : 3,
                Mth.clamp(report.getInt("Skin"), 0, 3),
                fever < 0.05F ? 0 : fever < 0.35F ? 1 : fever < 0.7F ? 2 : 3,
                nausea < 0.05F ? 0 : nausea < 0.3F ? 1 : nausea < 0.65F ? 2 : 3,
                failure < 0.05F ? 0 : failure < 0.3F ? 1 : failure < 0.65F ? 2 : 3};
    }

    private void footer(GuiGraphics graphics, float age) {
        float external = report.getFloat("External");
        float internal = report.getFloat("Internal") + report.getFloat("Radioiodine");
        String[] labels = {"lifetime", "day", "skin_dose", "rate", "skin_contamination", "internal"};
        Component[] values = {
                Component.literal(RadiationFormat.dose(report.getFloat("Lifetime"))),
                Component.literal(RadiationFormat.dose(report.getFloat("DayDose"))),
                Component.literal(RadiationFormat.dose(report.getFloat("SkinDose"))),
                Component.literal(RadiationFormat.rate(report.getFloat("DoseRate"))),
                contamination(external),
                contamination(internal)};
        for (int i = 0; i < labels.length; i++) {
            int x = LEFT + (i % 3) * 74;
            int y = 201 + (i / 3) * 22;
            float start = 1.05F + i * 0.05F;
            type(graphics, Component.translatable("screen.sta.medical.field." + labels[i]), x, y, FADED, start, age);
            type(graphics, values[i], x, y + 9, INK, start + 0.06F, age);
        }
        int y = 246;
        float start = 1.3F;
        Component label = Component.translatable("screen.sta.medical.treatment");
        type(graphics, label, LEFT, y, FADED, start, age);
        y += 10;
        for (FormattedCharSequence line : font.split(treatments(), RIGHT - LEFT)) {
            typeSequence(graphics, line, LEFT, y, INK, start + 0.05F, age);
            y += 9;
        }
        y += 5;
        type(graphics, Component.translatable("screen.sta.medical.advice"), LEFT, y, FADED, start + 0.1F, age);
        y += 10;
        List<Component> advice = advice();
        for (int i = 0; i < advice.size(); i++) {
            Component line = Component.literal((i + 1) + ". ").append(advice.get(i));
            for (FormattedCharSequence split : font.split(line, RIGHT - LEFT)) {
                if (y > PAPER_Y + PAPER_H - 16) {
                    return;
                }
                typeSequence(graphics, split, LEFT, y, INK, start + 0.15F + i * 0.08F, age);
                y += 9;
            }
        }
    }

    private void stamp(GuiGraphics graphics, float age) {
        float t = age - STAMP_AT;
        if (t <= -0.12F) {
            return;
        }
        float landing = Mth.clamp((t + 0.12F) / 0.12F, 0.0F, 1.0F);
        float fall = 1.0F - landing * landing;
        float opacity = Mth.clamp(landing * 1.4F, 0.0F, 1.0F) * (t < 0.0F ? 0.35F : 0.86F);
        int phase = report.getInt("Phase");
        int ink = alpha(phase == 0 || phase == 5 ? BLUE : RED_PEN, opacity);
        if ((ink >>> 24) < 6) {
            return;
        }
        Component word = Component.translatable("screen.sta.medical.stamp." + phase).withStyle(ChatFormatting.BOLD);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(STAMP_X, STAMP_Y, fall * 90.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(-8.0F + fall * 6.0F));
        float scale = 1.45F * (1.0F + fall * 0.5F);
        pose.scale(scale, scale, 1.0F);
        int half = font.width(word) / 2;
        dashedFrame(graphics, -half - 6, -9, half + 6, 8, ink, 11);
        dashedFrame(graphics, -half - 4, -7, half + 4, 6, ink, 7);
        graphics.drawString(font, word, -half, -4, ink, false);
        pose.popPose();
    }

    private void pen(GuiGraphics graphics, float age) {
        for (int i = 0; i < marks.size(); i++) {
            float progress = Mth.clamp((age - PEN_AT - i * 0.3F) / 0.28F, 0.0F, 1.0F);
            if (progress > 0.0F) {
                marks.get(i).draw(graphics, progress);
            }
        }
    }

    private void type(GuiGraphics graphics, Component text, int x, int y, int colour, float start, float age) {
        typeSequence(graphics, text.getVisualOrderText(), x, y, colour, start, age);
    }

    private void typeRight(GuiGraphics graphics, Component text, int right, int y, int colour, float start,
            float age) {
        type(graphics, text, right - font.width(text), y, colour, start, age);
    }

    private void typeSequence(GuiGraphics graphics, FormattedCharSequence text, int x, int y, int colour, float start,
            float age) {
        int shown = (int) ((age - start) * TYPE_SPEED);
        if (shown <= 0) {
            return;
        }
        FormattedCharSequence clipped = sink -> {
            int[] index = {0};
            return text.accept((position, style, codePoint) ->
                    index[0]++ >= shown || sink.accept(position, style, codePoint));
        };
        graphics.drawString(font, clipped, x, y, colour, false);
        int total = font.width(text);
        int drawn = font.width(clipped);
        if (drawn < total) {
            graphics.fill(x + drawn + 1, y, x + drawn + 2, y + 8, FADED);
        }
    }

    private void rule(GuiGraphics graphics, int y, float start, float age) {
        float shown = ease(Mth.clamp((age - start) / 0.3F, 0.0F, 1.0F));
        if (shown > 0.0F) {
            graphics.fill(LEFT, y, LEFT + Math.round((RIGHT - LEFT) * shown), y + 1, RULE);
        }
    }

    private void swatch(GuiGraphics graphics, int x, int y, int series, float shown) {
        int length = Math.round(7 * shown);
        for (int i = 0; i < length; i++) {
            if (series != 2 || (i / 2) % 2 == 0) {
                graphics.fill(x + i, y, x + i + 1, y + 1, SERIES[series]);
            }
        }
    }

    private void dashedFrame(GuiGraphics graphics, int x0, int y0, int x1, int y1, int colour, int seed) {
        for (int x = x0; x < x1; x++) {
            if (worn(x, seed)) {
                graphics.fill(x, y0, x + 1, y0 + 1, colour);
            }
            if (worn(x, seed + 3)) {
                graphics.fill(x, y1 - 1, x + 1, y1, colour);
            }
        }
        for (int y = y0 + 1; y < y1 - 1; y++) {
            if (worn(y, seed + 5)) {
                graphics.fill(x0, y, x0 + 1, y + 1, colour);
            }
            if (worn(y, seed + 9)) {
                graphics.fill(x1 - 1, y, x1, y + 1, colour);
            }
        }
    }

    private static boolean worn(int i, int seed) {
        int h = (i * 73856093) ^ (seed * 19349663);
        return Math.floorMod(h, 13) != 0;
    }

    private Component contamination(float amount) {
        if (amount < 0.01F) {
            return Component.translatable("screen.sta.medical.clean");
        }
        return Component.literal(String.format(Locale.ROOT, "%.2f", amount)).withStyle(ChatFormatting.BOLD);
    }

    private Component treatments() {
        List<String> active = new ArrayList<>();
        addTreatment(active, "Stimulant", "stimulant");
        addTreatment(active, "Antibiotic", "antibiotic");
        addTreatment(active, "Antiemetic", "antiemetic");
        addTreatment(active, "Chelation", "chelator");
        addTreatment(active, "Iodine", "iodine");
        if (active.isEmpty()) {
            return Component.translatable("screen.sta.medical.untreated");
        }
        var text = Component.empty();
        for (int i = 0; i < active.size(); i++) {
            if (i > 0) {
                text.append(", ");
            }
            text.append(Component.translatable("screen.sta.medical.drug." + active.get(i),
                    String.format(Locale.ROOT, "%.1f", report.getFloat(capital(active.get(i))))));
        }
        return text;
    }

    private void addTreatment(List<String> active, String tag, String key) {
        if (report.getFloat(tag) > 0.0F) {
            active.add(key);
        }
    }

    private static String capital(String key) {
        return switch (key) {
            case "stimulant" -> "Stimulant";
            case "antibiotic" -> "Antibiotic";
            case "antiemetic" -> "Antiemetic";
            case "chelator" -> "Chelation";
            default -> "Iodine";
        };
    }

    private List<Component> advice() {
        List<Component> lines = new ArrayList<>();
        float neutrophils = report.getFloat("Neutrophils");
        float platelets = report.getFloat("Platelets");
        if (neutrophils < 0.3F && report.getFloat("Antibiotic") <= 0.0F) {
            lines.add(Component.translatable("screen.sta.medical.advice.antibiotic"));
        }
        if (neutrophils < 0.5F && report.getFloat("Stimulant") <= 0.0F) {
            lines.add(Component.translatable("screen.sta.medical.advice.stimulant"));
        }
        if (platelets < 0.25F) {
            lines.add(Component.translatable("screen.sta.medical.advice.bleeding"));
        }
        if (report.getFloat("External") > 0.05F) {
            lines.add(Component.translatable("screen.sta.medical.advice.wash"));
        }
        if (report.getFloat("Radioiodine") > 0.02F && report.getFloat("Iodine") <= 0.0F) {
            lines.add(Component.translatable("screen.sta.medical.advice.iodine"));
        }
        if (report.getFloat("Internal") > 0.05F && report.getFloat("Chelation") <= 0.0F) {
            lines.add(Component.translatable("screen.sta.medical.advice.chelate"));
        }
        if (report.getFloat("Nausea") > 0.2F && report.getFloat("Antiemetic") <= 0.0F) {
            lines.add(Component.translatable("screen.sta.medical.advice.antiemetic"));
        }
        if (lines.isEmpty()) {
            boolean exposed = report.getFloat("Lifetime") > 0.5F;
            boolean recovering = neutrophils < 0.9F || platelets < 0.9F;
            lines.add(Component.translatable(recovering ? "screen.sta.medical.advice.rest"
                    : exposed ? "screen.sta.medical.advice.risk" : "screen.sta.medical.advice.none"));
        }
        return lines.size() > 3 ? lines.subList(0, 3) : lines;
    }

    private float value(int series) {
        return report.getFloat(TAGS[series]) * NORMAL[series];
    }

    private String flag(int series) {
        float value = value(series);
        if (value < CRITICAL[series]) {
            return "LL";
        }
        if (value < RANGE[series][0]) {
            return "L";
        }
        return value > RANGE[series][1] ? "H" : "";
    }

    private static String number(int series, float value) {
        return series == 1 ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    private int sampleCount() {
        byte[] samples = report.getByteArray("Samples");
        int count = Mth.clamp(report.getInt("SampleCount"), 0, PlayerRadiation.SAMPLE_DAYS);
        return Math.min(count, samples.length / 3);
    }

    private float sample(int day, int series) {
        return (float) PlayerRadiation.unpack(report.getByteArray("Samples")[day * 3 + series]);
    }

    private int hoveredDay(float age) {
        int count = sampleCount();
        if (count == 0 || closingAt >= 0L || age < CHART_AT + 1.0F || hoverX < CHART_X - 3
                || hoverX > CHART_X + CHART_W + 2 || hoverY < CHART_Y - 2 || hoverY > CHART_Y + CHART_H + 2) {
            return -1;
        }
        float span = (CHART_W - 1) / (float) (PlayerRadiation.SAMPLE_DAYS - 1);
        int day = Math.round((CHART_X + CHART_W - 1 - hoverX) / span);
        return Mth.clamp(day, 0, count - 1);
    }

    private static int chartX(int day) {
        return CHART_X + CHART_W - 1 - Math.round(day * (CHART_W - 1) / (float) (PlayerRadiation.SAMPLE_DAYS - 1));
    }

    private static int chartY(float value) {
        return CHART_Y + CHART_H - 1 - Math.round(Mth.clamp(value / 1.2F, 0.0F, 1.0F) * (CHART_H - 1));
    }

    private static int rowY(int row) {
        return row < 3 ? TABLE_Y + row * 10 : ORGANS_Y + (row - 3) * 11;
    }

    private static float rowTime(int row) {
        return row < 3 ? 0.62F + row * 0.07F : CHART_AT + 0.05F + (row - 3) * 0.07F;
    }

    private boolean rowHovered(int row) {
        if (row >= 8) {
            return false;
        }
        int x0 = row < 3 ? LEFT : ORGANS_X;
        int y = rowY(row);
        return hoverX >= x0 - 2 && hoverX <= RIGHT + 2 && hoverY >= y - 1 && hoverY < y + 9;
    }

    private static boolean onBoard(float x, float y) {
        return x >= 0 && x < WIDTH && y >= CLIP_Y && y < HEIGHT;
    }

    private Vector3f toBoard(double mouseX, double mouseY) {
        if (inverse == null) {
            return null;
        }
        Vector3f point = inverse.transform(new Vector3f((float) mouseX, (float) mouseY, 1.0F));
        if (Math.abs(point.z) < 1.0E-6F) {
            return null;
        }
        return point.set(point.x / point.z, point.y / point.z, 0.0F);
    }

    private float age() {
        return opened == 0L ? 0.0F : (Util.getMillis() - opened) / 1000.0F + skipped;
    }

    private float closing() {
        return closingAt < 0L ? 0.0F
                : Mth.clamp((Util.getMillis() - closingAt) / 1000.0F / CLOSE_SECONDS, 0.0F, 1.0F);
    }

    private float presence() {
        return Mth.clamp((Util.getMillis() - opened) / 300.0F, 0.0F, 1.0F) * (1.0F - closing());
    }

    private void shaded(GuiGraphics graphics, ResourceLocation texture, float x, float y, float w, float h, float z,
            float u, float v, float base) {
        Matrix4f matrix = graphics.pose().last().pose();
        float centre = matrix.transform(new Vector4f(WIDTH / 2.0F, HEIGHT / 2.0F, 0.0F, 1.0F)).z;
        int[] colours = new int[4];
        float[][] corners = {{x, y}, {x, y + h}, {x + w, y + h}, {x + w, y}};
        for (int i = 0; i < 4; i++) {
            float depth = matrix.transform(new Vector4f(corners[i][0], corners[i][1], 0.0F, 1.0F)).z - centre;
            float light = Mth.clamp(base * (1.0F + depth * 0.0075F), 0.0F, 1.0F);
            int c = Math.round(light * 255.0F);
            colours[i] = 0xFF000000 | c << 16 | c << 8 | c;
        }
        quad(graphics, texture, x, y, w, h, z, u, v, w, h, 512, colours);
    }

    private static void quad(GuiGraphics graphics, ResourceLocation texture, float x, float y, float w, float h,
            float z, float u, float v, float uw, float vh, int size, int colour) {
        quad(graphics, texture, x, y, w, h, z, u, v, uw, vh, size, new int[] {colour, colour, colour, colour});
    }

    private static void quad(GuiGraphics graphics, ResourceLocation texture, float x, float y, float w, float h,
            float z, float u, float v, float uw, float vh, int size, int[] colours) {
        graphics.flush();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        Matrix4f matrix = graphics.pose().last().pose();
        float u0 = u / size;
        float v0 = v / size;
        float u1 = (u + uw) / size;
        float v1 = (v + vh) / size;
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, x, y, z).setUv(u0, v0).setColor(colours[0]);
        buffer.addVertex(matrix, x, y + h, z).setUv(u0, v1).setColor(colours[1]);
        buffer.addVertex(matrix, x + w, y + h, z).setUv(u1, v1).setColor(colours[2]);
        buffer.addVertex(matrix, x + w, y, z).setUv(u1, v0).setColor(colours[3]);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void line(GuiGraphics graphics, float fx0, float fy0, float fx1, float fy1, int colour,
            boolean dotted) {
        int x0 = Math.round(fx0);
        int y0 = Math.round(fy0);
        int x1 = Math.round(fx1);
        int y1 = Math.round(fy1);
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int x = x0;
        int y = y0;
        while (true) {
            if (!dotted || Math.floorMod(x + y, 3) != 2) {
                graphics.fill(x, y, x + 1, y + 1, colour);
            }
            if (x == x1 && y == y1) {
                return;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private static int alpha(int colour, float alpha) {
        return Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | colour & 0xFFFFFF;
    }

    private static float ease(float t) {
        float inverse = 1.0F - t;
        return 1.0F - inverse * inverse * inverse;
    }

    private static float sq(float value) {
        return value * value;
    }

    private record Mark(float x, float y, float rx, float ry, float seed, boolean underline) {

        void draw(GuiGraphics graphics, float progress) {
            if (underline) {
                int steps = Math.round(rx * 2.0F * progress);
                float lastX = x - rx;
                float lastY = y;
                for (int i = 1; i <= steps; i++) {
                    float px = x - rx + i;
                    float py = y + Mth.sin(i * 0.45F + seed) * 0.7F + i * 0.015F;
                    line(graphics, lastX, lastY, px, py, RED_PEN, false);
                    lastX = px;
                    lastY = py;
                }
                return;
            }
            float sweep = Mth.TWO_PI + 0.55F;
            int steps = 56;
            int shown = Math.round(steps * progress);
            float start = -2.3F + seed * 0.4F;
            float lastX = Float.NaN;
            float lastY = 0.0F;
            for (int i = 0; i <= shown; i++) {
                float t = i / (float) steps;
                float angle = start + sweep * t;
                float wobble = 1.0F + 0.06F * Mth.sin(angle * 2.0F + seed) + 0.1F * t;
                float px = x + Mth.cos(angle) * rx * wobble;
                float py = y + Mth.sin(angle) * ry * wobble - t * 1.5F;
                if (!Float.isNaN(lastX)) {
                    line(graphics, lastX, lastY, px, py, RED_PEN, false);
                }
                lastX = px;
                lastY = py;
            }
        }
    }

    private static final class Spring {

        float value;
        float velocity;

        void step(float target, float stiffness, float damping, float dt) {
            int steps = Math.max(1, (int) Math.ceil(dt / 0.004F));
            float h = dt / steps;
            for (int i = 0; i < steps; i++) {
                float acceleration = stiffness * (target - value) - damping * velocity;
                velocity += acceleration * h;
                value += velocity * h;
            }
        }
    }
}
