package net.multyfora.sta.bomb;

import java.util.function.Supplier;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum BombFuse implements StringRepresentable {

    NONE("none", () -> null),
    TIMED("timed", () -> SplittheAtom.TIMED_FUSE.get()),
    ALTITUDE("altitude", () -> SplittheAtom.ALTITUDE_FUSE.get()),
    IMPACT("impact", () -> SplittheAtom.IMPACT_FUSE.get());

    private final String name;
    private final Supplier<Item> item;

    BombFuse(String name, Supplier<Item> item) {
        this.name = name;
        this.item = item;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean present() {
        return this != NONE;
    }

    public boolean needsArming() {
        return this == ALTITUDE || this == IMPACT;
    }

    public ItemStack stack() {
        Item fuse = item.get();
        return fuse == null ? ItemStack.EMPTY : new ItemStack(fuse);
    }

    public static BombFuse byName(String name) {
        for (BombFuse fuse : values()) {
            if (fuse.name.equals(name)) {
                return fuse;
            }
        }
        return NONE;
    }
}
