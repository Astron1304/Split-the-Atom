package net.multyfora.sta.display;

import net.minecraft.util.Mth;

public enum Bar {
    BLOCKS,
    SHADED,
    FINE,
    TICKS,
    PIPS,
    SQUARES,
    SEGMENTS,
    NEEDLE,
    BATTERY;

    public String draw(float fraction, int glyphs) {
        int n = Math.max(1, glyphs);
        float f = Mth.clamp(fraction, 0.0F, 1.0F);
        return switch (this) {
            case BLOCKS -> fill(f, n, '█', '▒');
            case SHADED -> shaded(f, n);
            case FINE -> fine(f, n);
            case TICKS -> fill(f, n, '|', '.');
            case PIPS -> fill(f, n, '●', '○');
            case SQUARES -> fill(f, n, '■', '□');
            case SEGMENTS -> fill(f, n, '▮', '▯');
            case NEEDLE -> needle(f, n);
            case BATTERY -> n < 3 ? fill(f, n, '█', '▒')
                    : "[" + fill(f, n - 2, '█', '░') + "]";
        };
    }

    private static String fill(float f, int n, char full, char empty) {
        int filled = Mth.clamp(Math.round(f * n), 0, n);
        if (filled == 0 && f > 0.0F) {
            filled = 1;
        }
        if (filled == n && f < 1.0F && n > 1) {
            filled = n - 1;
        }
        return String.valueOf(full).repeat(filled) + String.valueOf(empty).repeat(n - filled);
    }

    private static String shaded(float f, int n) {
        float cells = f * n;
        int full = Math.min(n, (int) cells);
        StringBuilder out = new StringBuilder("█".repeat(full));
        if (full < n) {
            float rest = cells - full;
            out.append(rest >= 2.0F / 3.0F ? '▓' : rest >= 1.0F / 3.0F ? '▒' : '░');
            out.append("░".repeat(n - full - 1));
        }
        return out.toString();
    }

    private static String fine(float f, int n) {
        int halves = Mth.clamp(Math.round(f * n * 2), 0, n * 2);
        int full = halves / 2;
        StringBuilder out = new StringBuilder("█".repeat(full));
        if (full < n) {
            out.append(halves % 2 == 1 ? '▌' : '░');
            out.append("░".repeat(n - full - 1));
        }
        return out.toString();
    }

    private static String needle(float f, int n) {
        int at = Mth.clamp(Math.round(f * (n - 1)), 0, n - 1);
        StringBuilder out = new StringBuilder("─".repeat(n));
        out.setCharAt(at, '◆');
        return out.toString();
    }
}
