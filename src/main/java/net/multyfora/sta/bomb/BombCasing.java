package net.multyfora.sta.bomb;

import javax.annotation.Nullable;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public enum BombCasing implements StringRepresentable {

    ANDESITE("andesite", "create:andesite_casing"),
    BRASS("brass", "create:brass_casing"),
    COPPER("copper", "create:copper_casing"),
    RAILWAY("railway", "create:railway_casing"),
    SHADOW_STEEL("shadow_steel", "create:shadow_steel_casing"),
    REFINED_RADIANCE("refined_radiance", "create:refined_radiance_casing"),
    STEEL("steel", "sta:steel_casing");

    public static final BombCasing DEFAULT = ANDESITE;

    private final String name;
    private final ResourceLocation item;

    BombCasing(String name, String item) {
        this.name = name;
        this.item = ResourceLocation.parse(item);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public Item item() {
        return BuiltInRegistries.ITEM.get(item);
    }

    public ItemStack refund() {
        return this == DEFAULT || item() == Items.AIR ? ItemStack.EMPTY : new ItemStack(item());
    }

    @Nullable
    public static BombCasing of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (BombCasing casing : values()) {
            if (stack.is(casing.item()) && casing.item() != Items.AIR) {
                return casing;
            }
        }
        return null;
    }

    public static BombCasing byName(String name) {
        for (BombCasing casing : values()) {
            if (casing.name.equals(name)) {
                return casing;
            }
        }
        return DEFAULT;
    }
}
