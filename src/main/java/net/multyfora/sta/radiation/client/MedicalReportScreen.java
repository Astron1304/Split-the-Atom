package net.multyfora.sta.radiation.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.PlayerRadiation;
import net.multyfora.sta.radiation.RadiationFormat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class MedicalReportScreen extends Screen {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/medical_report.png");
    private static final int WIDTH = 248;
    private static final int HEIGHT = 250;
    private static final int CHART_X = 12;
    private static final int CHART_Y = 56;
    private static final int CHART_W = 112;
    private static final int CHART_H = 56;
    private static final int INK = 0xFF2E2A24;
    private static final int FADED = 0xFF7A7264;
    private static final int GOOD = 0xFF3D6B2E;
    private static final int FAIR = 0xFF9A6A12;
    private static final int POOR = 0xFFA8321E;
    private static final int GRAVE = 0xFF7A1010;
    private static final int[] SERIES = {0xFFC07818, 0xFF7848A0, 0xFF2E64A8};

    private final CompoundTag report;
    private int left;
    private int top;

    public MedicalReportScreen(CompoundTag report) {
        super(Component.translatable("screen.sta.medical.title"));
        this.report = report;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.pose().pushPose();
        float scale = Math.min(1.0F, Math.min((float) width / (WIDTH + 8), (float) height / (HEIGHT + 8)));
        if (scale < 1.0F) {
            graphics.pose().translate(width / 2.0F, height / 2.0F, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.pose().translate(-WIDTH / 2.0F, -HEIGHT / 2.0F, 0.0F);
        } else {
            graphics.pose().translate(left, top, 0.0F);
        }
        graphics.blit(TEXTURE, 0, 0, 0, 0, WIDTH, HEIGHT, 256, 256);
        header(graphics);
        chart(graphics);
        organs(graphics);
        footer(graphics);
        graphics.pose().popPose();
    }

    private void header(GuiGraphics graphics) {
        graphics.drawString(font, title, 12, 16, INK, false);
        Component patient = Component.translatable("screen.sta.medical.patient", report.getString("Patient"));
        graphics.drawString(font, patient, WIDTH - 12 - font.width(patient), 16, FADED, false);
        int phase = report.getInt("Phase");
        int colour = switch (phase) {
            case 0 -> GOOD;
            case 2, 5 -> FAIR;
            case 1, 3 -> POOR;
            default -> GRAVE;
        };
        graphics.drawString(font, Component.translatable("screen.sta.medical.phase." + phase), 12, 28, colour, false);
    }

    private void chart(GuiGraphics graphics) {
        graphics.drawString(font, Component.translatable("screen.sta.medical.counts"), CHART_X, CHART_Y - 10, FADED,
                false);
        byte[] samples = report.getByteArray("Samples");
        int count = Mth.clamp(report.getInt("SampleCount"), 0, PlayerRadiation.SAMPLE_DAYS);
        if (samples.length < count * 3) {
            count = samples.length / 3;
        }
        for (int series = 2; series >= 0; series--) {
            int lastX = Integer.MIN_VALUE;
            int lastY = 0;
            for (int i = count - 1; i >= 0; i--) {
                double value = PlayerRadiation.unpack(samples[i * 3 + series]);
                int x = CHART_X + CHART_W - 1 - Math.round(i * (CHART_W - 1) / (float) (PlayerRadiation.SAMPLE_DAYS - 1));
                int y = CHART_Y + CHART_H - 1 - (int) Math.round(Mth.clamp(value / 1.2D, 0.0D, 1.0D) * (CHART_H - 1));
                if (lastX != Integer.MIN_VALUE) {
                    line(graphics, lastX, lastY, x, y, SERIES[series]);
                } else {
                    graphics.fill(x, y, x + 1, y + 1, SERIES[series]);
                }
                lastX = x;
                lastY = y;
            }
        }
        String[] keys = {"neutrophils", "platelets", "lymphocytes"};
        String[] tags = {"Neutrophils", "Platelets", "Lymphocytes"};
        for (int i = 0; i < 3; i++) {
            int y = CHART_Y + CHART_H + 5 + i * 10;
            graphics.fill(CHART_X, y + 2, CHART_X + 5, y + 7, SERIES[i]);
            float value = report.getFloat(tags[i]);
            graphics.drawString(font, Component.translatable("screen.sta.medical." + keys[i]), CHART_X + 8, y, INK,
                    false);
            String percent = String.format(Locale.ROOT, "%d%%", Math.round(value * 100.0F));
            graphics.drawString(font, percent, CHART_X + CHART_W - font.width(percent), y, countColour(value), false);
        }
    }

    private void organs(GuiGraphics graphics) {
        int x = 136;
        int y = 46;
        graphics.drawString(font, Component.translatable("screen.sta.medical.organs"), x, y, FADED, false);
        y += 12;
        float mucosa = report.getFloat("Mucosa");
        y = row(graphics, x, y, "gut", mucosa > 0.85F ? 0 : mucosa > 0.6F ? 1 : mucosa > 0.35F ? 2 : 3);
        int skin = report.getInt("Skin");
        y = row(graphics, x, y, "skin", skin);
        float fever = report.getFloat("Fever");
        y = row(graphics, x, y, "fever", fever < 0.05F ? 0 : fever < 0.35F ? 1 : fever < 0.7F ? 2 : 3);
        float nausea = report.getFloat("Nausea");
        y = row(graphics, x, y, "nausea", nausea < 0.05F ? 0 : nausea < 0.3F ? 1 : nausea < 0.65F ? 2 : 3);
        float failure = Math.max(report.getFloat("Failure"), report.getFloat("Vascular"));
        y = row(graphics, x, y, "organ", failure < 0.05F ? 0 : failure < 0.3F ? 1 : failure < 0.65F ? 2 : 3);
        if (report.getInt("Cancer") > 0) {
            graphics.drawString(font, Component.translatable("screen.sta.medical.malignancy"), x, y + 2, GRAVE, false);
        }
    }

    private int row(GuiGraphics graphics, int x, int y, String key, int level) {
        graphics.drawString(font, Component.translatable("screen.sta.medical." + key), x, y, INK, false);
        Component word = Component.translatable("screen.sta.medical." + key + "." + level);
        int colour = level == 0 ? GOOD : level == 1 ? FAIR : level == 2 ? POOR : GRAVE;
        graphics.drawString(font, word, x + 102 - font.width(word), y, colour, false);
        return y + 11;
    }

    private void footer(GuiGraphics graphics) {
        int y = 156;
        int x = 12;
        graphics.drawString(font, Component.translatable("screen.sta.medical.dose",
                RadiationFormat.dose(report.getFloat("Lifetime")), RadiationFormat.dose(report.getFloat("DayDose")),
                RadiationFormat.dose(report.getFloat("SkinDose"))), x, y, INK, false);
        y += 11;
        float external = report.getFloat("External");
        float internal = report.getFloat("Internal") + report.getFloat("Radioiodine");
        graphics.drawString(font, Component.translatable("screen.sta.medical.contamination",
                contamination(external), contamination(internal)), x, y,
                external > 0.05F || internal > 0.05F ? POOR : INK, false);
        y += 11;
        for (var split : font.split(treatments(), WIDTH - 24)) {
            graphics.drawString(font, split, x, y, FADED, false);
            y += 9;
        }
        y += 5;
        graphics.drawString(font, Component.translatable("screen.sta.medical.advice"), x, y, FADED, false);
        y += 10;
        for (Component line : advice()) {
            for (var split : font.split(line, WIDTH - 26)) {
                graphics.drawString(font, split, x + 6, y, INK, false);
                y += 9;
                if (y > HEIGHT - 18) {
                    return;
                }
            }
        }
    }

    private Component contamination(float amount) {
        if (amount < 0.01F) {
            return Component.translatable("screen.sta.medical.clean");
        }
        return Component.literal(String.format(Locale.ROOT, "%.2f", amount));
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
        var text = Component.translatable("screen.sta.medical.treated");
        for (int i = 0; i < active.size(); i++) {
            text.append(i == 0 ? " " : ", ").append(Component.translatable("screen.sta.medical.drug." + active.get(i),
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

    private static int countColour(float value) {
        return value > 0.75F ? GOOD : value > 0.45F ? FAIR : value > 0.2F ? POOR : GRAVE;
    }

    private static void line(GuiGraphics graphics, int x0, int y0, int x1, int y1, int colour) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int x = x0;
        int y = y0;
        while (true) {
            graphics.fill(x, y, x + 1, y + 1, colour);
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
}
