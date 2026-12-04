package net.multyfora.sta.compat;

import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class GeigerDiscConversion {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "/mystery_conversion/music_disc_geiger");

    private GeigerDiscConversion() {
    }

    public static List<ItemStack> inputs() {
        return BuiltInRegistries.ITEM.stream()
                .filter(item -> item.components().has(DataComponents.JUKEBOX_PLAYABLE))
                .filter(item -> item != SplittheAtom.MUSIC_DISC_GEIGER.get())
                .map(ItemStack::new)
                .toList();
    }

    public static ItemStack output() {
        return new ItemStack(SplittheAtom.MUSIC_DISC_GEIGER.get());
    }
}
