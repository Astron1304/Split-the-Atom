package net.multyfora.sta.hologram;

import java.util.Locale;

import net.minecraft.network.chat.Component;

public enum HologramLine {
    STEAM_IN(0xBFE6F5, true),
    EXHAUST(0xA2B8CC, false),
    SHAFT(0xE8BE55, false),
    CONDENSATE(0x5ED1C2, false),
    COOLING_IN(0x5A9DF0, true),
    COOLING_OUT(0xF0A55E, false);

    private final int color;
    private final boolean intoMachine;

    HologramLine(int color, boolean intoMachine) {
        this.color = color;
        this.intoMachine = intoMachine;
    }

    public int color() {
        return color;
    }

    public boolean intoMachine() {
        return intoMachine;
    }

    public boolean carriesFluid() {
        return this != SHAFT;
    }

    public Component title() {
        return Component.translatable("sta.hologram." + name().toLowerCase(Locale.ROOT));
    }
}
