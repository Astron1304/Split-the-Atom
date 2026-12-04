package net.multyfora.sta.instrument;

import java.util.Locale;

import net.minecraft.network.chat.Component;

public enum Alarm {
    CORE_RUNAWAY(Lamp.RED),
    CORE_DAMAGE(Lamp.RED),
    HYDROGEN(Lamp.RED),
    FUEL_HOT(Lamp.AMBER),
    RELIEF_OPEN(Lamp.RED),
    HIGH_PRESSURE(Lamp.RED),
    LOW_COOLANT(Lamp.RED),
    NO_PRIMARY_FLOW(Lamp.RED),
    CORE_THROTTLED(Lamp.AMBER),
    BOILING(Lamp.AMBER),
    VAT_OPEN(Lamp.AMBER),
    CORE_CRITICAL(Lamp.GREEN),
    FUEL_SPENT(Lamp.AMBER),
    RODS_OUT(Lamp.AMBER),
    LOOP_DOWN(Lamp.RED),
    LOW_WATER(Lamp.RED),
    LOOP_FILLING(Lamp.AMBER),
    STEAM_CONDENSING(Lamp.AMBER),
    STEAMING(Lamp.GREEN),
    NO_STEAM(Lamp.RED),
    EXHAUST_BLOCKED(Lamp.RED),
    VENTING(Lamp.AMBER),
    MISSING_VANES(Lamp.AMBER),
    SPINNING_UP(Lamp.AMBER),
    RUNNING(Lamp.GREEN),
    IDLE(Lamp.AMBER),
    AT_PRESSURE(Lamp.GREEN),
    NOT_FORMED(Lamp.RED),
    HOTWELL_FULL(Lamp.RED),
    NO_COOLANT(Lamp.RED),
    COOLANT_STILL(Lamp.AMBER),
    BACKING_UP(Lamp.AMBER),
    CONDENSER_RUNNING(Lamp.GREEN),
    CHOKED(Lamp.RED),
    NO_BASIN(Lamp.RED),
    POOR_DRAFT(Lamp.AMBER),
    LOW_BASIN(Lamp.AMBER),
    GOOD_DRAFT(Lamp.GREEN),
    OVERSTRESSED(Lamp.RED),
    BUFFER_FULL(Lamp.AMBER),
    NO_SPARE_STRESS(Lamp.AMBER),
    MOTORING(Lamp.AMBER),
    GENERATING(Lamp.GREEN),
    EMPTY(Lamp.RED),
    FULL(Lamp.AMBER),
    DISCHARGING(Lamp.AMBER),
    CHARGING(Lamp.GREEN),
    OVER_PRESSURE(Lamp.RED),
    HOT(Lamp.AMBER),
    PRESSURISED(Lamp.GREEN),
    PUMP_STOPPED(Lamp.RED),
    PUMPING(Lamp.GREEN),
    RODS_IN(Lamp.GREEN),
    FUEL_OK(Lamp.GREEN),
    CORE_UNCOVERED(Lamp.RED),
    RELIEF_STUCK(Lamp.RED),
    COOLANT_LEAK(Lamp.RED),
    HYDROGEN_BURNABLE(Lamp.RED),
    HYDROGEN_DETONABLE(Lamp.RED),
    HIGH_RADIATION(Lamp.RED),
    AIR_CLEAR(Lamp.GREEN),
    CORIUM_MOLTEN(Lamp.RED),
    CORIUM_HOT(Lamp.AMBER),
    CORIUM_COLD(Lamp.GREEN),
    LID_RODS_OUT(Lamp.RED),
    LID_FLOODED(Lamp.RED),
    LID_PRESSURISED(Lamp.RED),
    LID_FUEL_HOT(Lamp.RED),
    LID_HYDROGEN(Lamp.RED),
    LID_SAFE(Lamp.GREEN);

    public enum Lamp {
        RED(0xFF3B2B, true),
        AMBER(0xFFA62B, false),
        GREEN(0x5BEA4E, false);

        private final int color;
        private final boolean flashes;

        Lamp(int color, boolean flashes) {
            this.color = color;
            this.flashes = flashes;
        }

        public int color() {
            return color;
        }

        public boolean flashes() {
            return flashes;
        }

        public boolean fault() {
            return this != GREEN;
        }
    }

    private final Lamp lamp;

    Alarm(Lamp lamp) {
        this.lamp = lamp;
    }

    public Lamp lamp() {
        return lamp;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable("sta.alarm." + id());
    }

    public String tileKey() {
        return "sta.alarm." + id() + ".tile";
    }
}
