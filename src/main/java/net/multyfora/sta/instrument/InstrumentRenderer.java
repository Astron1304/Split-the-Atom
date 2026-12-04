package net.multyfora.sta.instrument;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public class InstrumentRenderer implements BlockEntityRenderer<InstrumentBlockEntity> {

    public static final PartialModel NEEDLE = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/instrument/needle"));

    private static final int AMBER = 0xFFB347;
    private static final int AMBER_DIM = 0xB07A2E;
    private static final int AMBER_FAINT = 0x5A3E1A;
    private static final int RED = 0xFF5A45;
    private static final int GREEN = 0x8CFF6E;
    private static final int INK = 0x2B2522;
    private static final int INK_RED = 0x9A2A20;
    private static final int PAPER_INK = 0x3A2E24;
    private static final float SWEEP = 270.0F;
    private static final int PAGE_TICKS = 80;
    private static final int ROWS = 5;

    private static final float[] LENS_FRONT = {0, 0, 6, 6};
    private static final float[] LENS_SIDE = {8, 0, 11, 6};
    private static final float[] TILE = {0, 0, 5, 3};
    private static final float[] COLUMN = {0, 0, 4, 8};

    private final Font font;

    public InstrumentRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
    }

    @Override
    public void render(InstrumentBlockEntity be, float partialTick, PoseStack ms, MultiBufferSource buffers,
            int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(InstrumentBlock.FACING);
        long time = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        float now = time + partialTick;
        SystemReading reading = be.reading();
        ms.pushPose();
        ms.translate(0.5D, 0.5D, 0.5D);
        ms.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
        ms.translate(-0.5D, -0.5D, -0.5D);
        ms.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        if (state.getValue(InstrumentBlock.FLAT)) {
            ms.translate(0.0F, 0.0F, be.type().flatShift());
        }
        switch (be.type()) {
            case SCREEN -> screen(be, reading, now, ms, buffers);
            case GAUGE -> gauge(be, reading, partialTick, ms, buffers, light, state);
            case METER -> meter(be, reading, partialTick, now, ms, buffers, light);
            case LAMP -> lamp(be, reading, now, ms, buffers, light);
            case ANNUNCIATOR, LID_MONITOR -> annunciator(be, reading, now, ms, buffers, light);
        }
        ms.popPose();
    }

    private static String str(Component component) {
        return component.getString();
    }

    private static boolean blink(float now, float hz) {
        return Mth.frac(now / 20.0F * hz) < 0.5F;
    }

    private void screen(InstrumentBlockEntity be, SystemReading reading, float now, PoseStack ms,
            MultiBufferSource buffers) {
        float z = 11.96F;
        float tz = 11.85F;
        int bright = InstrumentDraw.FULL_BRIGHT;
        InstrumentDraw.rect(ms, buffers, 2.0F, 3.0F, 14.0F, 13.0F, z, InstrumentDraw.argb(0x2A1A08, 0.55F), bright);
        for (float y = 3.25F; y < 13.0F; y += 0.5F) {
            InstrumentDraw.rect(ms, buffers, 2.0F, y, 14.0F, y + 0.12F, z - 0.005F,
                    InstrumentDraw.argb(0x000000, 0.10F), bright);
        }
        float left = 13.3F;
        float right = 2.7F;
        float s = 1.0F / 7.5F;
        float line = 9.0F * s + 0.05F;
        float top = 12.6F;
        if (reading == null) {
            String message = str(Component.translatable(be.linked() ? "sta.screen.no_signal" : "sta.screen.unlinked"));
            if (blink(now, 1.0F)) {
                InstrumentDraw.textCentred(ms, buffers, font, message, 8.0F, 8.6F, tz, s, AMBER_DIM, bright);
            }
            return;
        }
        Alarm worst = reading.worst();
        String title = str(reading.kind().title()).toUpperCase(java.util.Locale.ROOT);
        InstrumentDraw.rect(ms, buffers, right - 0.15F, top - line + 0.05F, left + 0.15F, top + 0.15F, z - 0.01F,
                InstrumentDraw.argb(AMBER, 0.85F), bright);
        InstrumentDraw.text(ms, buffers, font, title, left, top, tz, InstrumentDraw.fit(font, title, s, left - right - 1.6F),
                0x1C1206, bright);
        if (worst != null && worst.lamp().fault() && (!worst.lamp().flashes() || blink(now, 2.0F))) {
            InstrumentDraw.rect(ms, buffers, right, top - line + 0.3F, right + 0.9F, top - 0.1F, tz,
                    InstrumentDraw.argb(worst.lamp() == Alarm.Lamp.RED ? RED : AMBER, 1.0F), bright);
        }
        float y = top - line - 0.25F;
        Channel focus = be.channel(reading);
        if (be.showsAlarms()) {
            alarmList(reading, now, ms, buffers, left, right, y, s, line, tz);
        } else if (focus != null) {
            trend(be, reading, focus, ms, buffers, left, right, y, s, tz, z);
        } else {
            overview(reading, now, ms, buffers, left, right, y, s, line, tz, worst);
        }
    }

    private void overview(SystemReading reading, float now, PoseStack ms, MultiBufferSource buffers, float left,
            float right, float y, float s, float line, float tz, Alarm worst) {
        int bright = InstrumentDraw.FULL_BRIGHT;
        List<Channel> channels = reading.kind().channels();
        int pages = Math.max(1, (channels.size() + ROWS - 1) / ROWS);
        int page = (int) (now / PAGE_TICKS) % pages;
        for (int i = page * ROWS; i < Math.min(channels.size(), page * ROWS + ROWS); i++) {
            Channel channel = channels.get(i);
            String label = str(channel.shortLabel());
            String value = reading.format(channel);
            float valueScale = InstrumentDraw.fit(font, value, s, (left - right) * 0.62F);
            float labelRoom = left - right - InstrumentDraw.width(font, value, valueScale) - 0.5F;
            InstrumentDraw.text(ms, buffers, font, label, left, y, tz, InstrumentDraw.fit(font, label, s, labelRoom),
                    AMBER_DIM, bright);
            InstrumentDraw.textRight(ms, buffers, font, value, right, y, tz, valueScale, AMBER, bright);
            y -= line;
        }
        float footer = 3.2F + line;
        if (pages > 1) {
            for (int p = 0; p < pages; p++) {
                float x = 8.0F + (pages - 1) * 0.45F - p * 0.9F;
                InstrumentDraw.rect(ms, buffers, x - 0.25F, footer + 0.15F, x + 0.25F, footer + 0.45F, tz,
                        InstrumentDraw.argb(p == page ? AMBER : AMBER_FAINT, 1.0F), bright);
            }
        }
        String status;
        int colour;
        if (worst != null && worst.lamp().fault()) {
            status = str(worst.label()).toUpperCase(java.util.Locale.ROOT);
            colour = worst.lamp() == Alarm.Lamp.RED ? RED : AMBER;
            if (worst.lamp().flashes() && !blink(now, 2.0F)) {
                return;
            }
        } else {
            status = str(Component.translatable("sta.screen.normal"));
            colour = GREEN;
        }
        InstrumentDraw.textCentred(ms, buffers, font, status, 8.0F, 3.2F + line - 0.1F, tz,
                InstrumentDraw.fit(font, status, s, left - right), colour, bright);
    }

    private void alarmList(SystemReading reading, float now, PoseStack ms, MultiBufferSource buffers, float left,
            float right, float y, float s, float line, float tz) {
        int bright = InstrumentDraw.FULL_BRIGHT;
        List<Alarm> active = new ArrayList<>();
        for (Alarm alarm : reading.kind().alarms()) {
            if (reading.active(alarm)) {
                active.add(alarm);
            }
        }
        active.sort((a, b) -> a.lamp().ordinal() - b.lamp().ordinal());
        if (active.stream().noneMatch(a -> a.lamp().fault())) {
            String normal = str(Component.translatable("sta.screen.normal"));
            InstrumentDraw.textCentred(ms, buffers, font, normal, 8.0F, 8.6F, tz, s, GREEN, bright);
            y -= line;
        }
        int rows = 0;
        for (Alarm alarm : active) {
            if (rows++ >= 6) {
                break;
            }
            int colour = switch (alarm.lamp()) {
                case RED -> RED;
                case AMBER -> AMBER;
                case GREEN -> GREEN;
            };
            boolean on = !alarm.lamp().flashes() || blink(now, 2.0F);
            InstrumentDraw.rect(ms, buffers, left - 0.75F, y - 1.0F, left - 0.15F, y - 0.4F, tz,
                    InstrumentDraw.argb(on ? colour : InstrumentDraw.scale(colour, 0.35F), 1.0F), bright);
            String label = str(alarm.label()).toUpperCase(java.util.Locale.ROOT);
            InstrumentDraw.text(ms, buffers, font, label, left - 1.0F, y, tz,
                    InstrumentDraw.fit(font, label, s, left - right - 1.0F), colour, bright);
            y -= line;
        }
    }

    private void trend(InstrumentBlockEntity be, SystemReading reading, Channel channel, PoseStack ms,
            MultiBufferSource buffers, float left, float right, float y, float s, float tz, float z) {
        int bright = InstrumentDraw.FULL_BRIGHT;
        String label = str(channel.label()).toUpperCase(java.util.Locale.ROOT);
        InstrumentDraw.text(ms, buffers, font, label, left, y, tz, InstrumentDraw.fit(font, label, s, left - right),
                AMBER_DIM, bright);
        String value = reading.format(channel);
        float big = InstrumentDraw.fit(font, value, s * 2.0F, left - right);
        InstrumentDraw.textCentred(ms, buffers, font, value, 8.0F, y - 1.3F, tz, big, AMBER, bright);
        float gx0 = right + 0.1F;
        float gx1 = left - 0.1F;
        float gy0 = 3.35F;
        float gy1 = 7.6F;
        InstrumentDraw.rect(ms, buffers, gx0, gy0, gx1, gy1, z - 0.004F, InstrumentDraw.argb(AMBER_FAINT, 0.35F), bright);
        for (int k = 1; k < 4; k++) {
            float gy = gy0 + (gy1 - gy0) * k / 4.0F;
            InstrumentDraw.rect(ms, buffers, gx0, gy - 0.04F, gx1, gy + 0.04F, z - 0.006F,
                    InstrumentDraw.argb(AMBER_FAINT, 0.6F), bright);
        }
        int count = be.historyCount();
        if (count < 2) {
            return;
        }
        float lo = reading.min(channel);
        float hi = reading.max(channel);
        for (int i = 0; i < count; i++) {
            float v = be.history(i);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        float span = Math.max(hi - lo, 1.0E-3F);
        float step = (gx1 - gx0) / (InstrumentBlockEntity.HISTORY - 1);
        float prev = Float.NaN;
        for (int i = 0; i < count; i++) {
            float x = gx0 + step * i;
            float gy = gy0 + (gy1 - gy0) * (be.history(i) - lo) / span;
            float a = Float.isNaN(prev) ? gy : Math.min(prev, gy);
            float b = Float.isNaN(prev) ? gy : Math.max(prev, gy);
            InstrumentDraw.rect(ms, buffers, x, a - 0.12F, x + step + 0.02F, b + 0.12F, tz,
                    InstrumentDraw.argb(i == 0 ? 0xFFE0A8 : AMBER, 1.0F - 0.5F * i / count), bright);
            prev = gy;
        }
    }

    private void gauge(InstrumentBlockEntity be, SystemReading reading, float partialTick, PoseStack ms,
            MultiBufferSource buffers, int light, BlockState state) {
        float dz = 12.85F;
        Channel channel = reading == null ? null : be.channel(reading);
        if (channel != null) {
            String label = str(channel.shortLabel()).toUpperCase(java.util.Locale.ROOT);
            float s = InstrumentDraw.fit(font, label, 1.0F / 13.0F, 5.0F);
            InstrumentDraw.textCentred(ms, buffers, font, label, 8.0F, 6.6F, dz, s, INK, light);
            String unit = channel.unit().symbol();
            if (!unit.isEmpty()) {
                InstrumentDraw.textCentred(ms, buffers, font, unit, 8.0F, 11.1F, dz, 1.0F / 16.0F, INK, light);
            }
            float ns = 1.0F / 17.0F;
            String lo = channel.unit().scale(reading.min(channel));
            String hi = channel.unit().scale(reading.max(channel));
            InstrumentDraw.textCentred(ms, buffers, font, lo, 11.2F, 5.0F, dz, ns, INK, light);
            InstrumentDraw.textCentred(ms, buffers, font, hi, 4.8F, 5.0F, dz, ns, INK_RED, light);
        }
        float fraction = be.needle(partialTick);
        float angle = -SWEEP / 2.0F + SWEEP * fraction;
        ms.pushPose();
        ms.translate(8.0F, 8.0F, 13.05F);
        ms.mulPose(Axis.ZP.rotationDegrees(angle));
        ms.scale(16.0F, 16.0F, 16.0F);
        ms.translate(-0.5D, -0.5D, -0.5D);
        CachedBuffers.partial(NEEDLE, state).light(light).renderInto(ms, buffers.getBuffer(RenderType.cutout()));
        ms.popPose();
    }

    private static int columnColour(Channel channel) {
        return switch (channel) {
            case COOLANT_LEVEL, WATER_LEVEL, HOTWELL, BASIN_LEVEL, LOOP_FILL, STEAM -> 0x3E8FE0;
            case CHARGE, BUFFER, STORED, NET_FLOW, ELECTRIC_OUTPUT -> 0x38D0E8;
            default -> switch (channel.unit()) {
                case CELSIUS, CELSIUS_PER_SECOND -> 0xE8603A;
                case KPA -> 0xE8A93A;
                case PERCENT -> 0x7BD45A;
                default -> 0xD8C25A;
            };
        };
    }

    private void meter(InstrumentBlockEntity be, SystemReading reading, float partialTick, float now, PoseStack ms,
            MultiBufferSource buffers, int light) {
        Channel channel = reading == null ? null : be.channel(reading);
        int bright = InstrumentDraw.FULL_BRIGHT;
        if (channel == null) {
            if (be.linked() && blink(now, 1.0F)) {
                InstrumentDraw.rect(ms, buffers, 6.6F, 13.4F, 9.4F, 14.2F, 11.96F, InstrumentDraw.argb(RED, 0.9F),
                        bright);
            }
            return;
        }
        float fraction = be.needle(partialTick);
        float top = 4.0F + 8.0F * fraction;
        int colour = columnColour(channel);
        TextureAtlasSprite column = InstrumentDraw.sprite("column");
        if (fraction > 0.002F) {
            InstrumentDraw.spriteFront(ms, buffers, column, COLUMN, 6.0F, 4.0F, 10.0F, top, 12.97F,
                    InstrumentDraw.argb(colour, 1.0F), bright);
            InstrumentDraw.glow(ms, buffers, 6.0F, Math.max(4.0F, top - 0.35F), 10.0F, top, 12.95F,
                    InstrumentDraw.argb(InstrumentDraw.mix(colour, 0xFFFFFF, 0.5F), 0.35F));
        }
        String value = reading.format(channel);
        InstrumentDraw.rect(ms, buffers, 5.0F, 13.0F, 11.0F, 15.0F, 11.97F, InstrumentDraw.argb(0x2A1A08, 0.4F), bright);
        InstrumentDraw.textCentred(ms, buffers, font, value, 8.0F, 14.55F, 11.85F,
                InstrumentDraw.fit(font, value, 1.0F / 8.0F, 5.6F), AMBER, bright);
        String label = str(channel.shortLabel()).toUpperCase(java.util.Locale.ROOT);
        InstrumentDraw.textCentred(ms, buffers, font, label, 8.0F, 2.55F, 11.88F,
                InstrumentDraw.fit(font, label, 1.0F / 10.0F, 6.6F), PAPER_INK, light);
    }

    private void lamp(InstrumentBlockEntity be, SystemReading reading, float now, PoseStack ms,
            MultiBufferSource buffers, int light) {
        Alarm.Lamp colour = reading == null ? Alarm.Lamp.RED : be.lampColour(reading);
        boolean active = reading != null && be.lampActive(reading);
        boolean on = active && (!colour.flashes() || blink(now, 2.0F));
        boolean dead = reading == null && be.linked();
        TextureAtlasSprite lens = InstrumentDraw.sprite("lens");
        int rgb = colour.color();
        if (on) {
            InstrumentDraw.spriteBox(ms, buffers, lens, LENS_FRONT, LENS_SIDE, 5.0F, 5.0F, 10.0F, 11.0F, 11.0F, 13.0F,
                    InstrumentDraw.argb(InstrumentDraw.mix(rgb, 0xFFFFFF, 0.25F), 1.0F), InstrumentDraw.FULL_BRIGHT);
            float pulse = 0.85F + 0.15F * Mth.sin(now * 0.6F);
            InstrumentDraw.glowBox(ms, buffers, 4.6F, 4.6F, 9.6F, 11.4F, 11.4F, 13.0F,
                    InstrumentDraw.argb(rgb, 0.28F * pulse));
            InstrumentDraw.glowBox(ms, buffers, 4.0F, 4.0F, 8.8F, 12.0F, 12.0F, 13.0F,
                    InstrumentDraw.argb(rgb, 0.12F * pulse));
        } else {
            float dim = dead && blink(now, 0.5F) ? 0.55F : 0.42F;
            InstrumentDraw.spriteBox(ms, buffers, lens, LENS_FRONT, LENS_SIDE, 5.0F, 5.0F, 10.0F, 11.0F, 11.0F, 13.0F,
                    InstrumentDraw.argb(InstrumentDraw.scale(rgb, dim), 1.0F), light);
        }
    }

    private void annunciator(InstrumentBlockEntity be, SystemReading reading, float now, PoseStack ms,
            MultiBufferSource buffers, int light) {
        TextureAtlasSprite tile = InstrumentDraw.sprite("tile");
        float[][] cells = {{9, 11, 14, 14}, {2, 11, 7, 14}, {9, 7, 14, 10}, {2, 7, 7, 10}, {9, 3, 14, 6},
                {2, 3, 7, 6}};
        List<Alarm> tiles = reading == null ? List.of() : be.tiles(reading);
        for (int i = 0; i < cells.length; i++) {
            float[] c = cells[i];
            Alarm alarm = i < tiles.size() ? tiles.get(i) : null;
            boolean active = alarm != null && reading.active(alarm);
            boolean on = active && (!alarm.lamp().flashes() || blink(now, 2.0F));
            int rgb = alarm == null ? 0x8A8478 : alarm.lamp().color();
            if (on) {
                InstrumentDraw.spriteFront(ms, buffers, tile, TILE, c[0], c[1], c[2], c[3], 12.98F,
                        InstrumentDraw.argb(InstrumentDraw.mix(rgb, 0xFFFFFF, 0.2F), 1.0F), InstrumentDraw.FULL_BRIGHT);
            } else {
                int base = alarm == null ? 0x6E6A62 : InstrumentDraw.mix(0xB8B2A4, rgb, 0.22F);
                InstrumentDraw.spriteFront(ms, buffers, tile, TILE, c[0], c[1], c[2], c[3], 12.98F,
                        InstrumentDraw.argb(InstrumentDraw.scale(base, 0.8F), 1.0F), light);
            }
            if (alarm == null) {
                continue;
            }
            String[] lines = Component.translatable(alarm.tileKey()).getString().split("\\|");
            float s = 0.15F;
            float cx = (c[0] + c[2]) / 2.0F;
            float lineHeight = 9.0F * s;
            float top = (c[1] + c[3]) / 2.0F + lines.length * lineHeight / 2.0F - 0.05F;
            int ink = on ? 0x24160E : InstrumentDraw.scale(InstrumentDraw.mix(0x4A443C, rgb, 0.3F), 1.0F);
            int inkLight = on ? InstrumentDraw.FULL_BRIGHT : light;
            for (String text : lines) {
                InstrumentDraw.textCentred(ms, buffers, font, text, cx, top, 12.82F,
                        InstrumentDraw.fit(font, text, s, c[2] - c[0] - 0.5F), ink, inkLight);
                top -= lineHeight;
            }
        }
    }
}
