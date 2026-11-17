package net.multyfora.sta.ponder;

import net.multyfora.sta.fuel.Enrichment;

import net.createmod.ponder.api.scene.SceneBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.items.ItemStackHandler;

final class PonderItems {

    private PonderItems() {
    }

    static ItemStack stack(ItemLike item, int count) {
        return new ItemStack(item, count);
    }

    static ItemStack enriched(ItemLike item, int count, float percent) {
        ItemStack stack = new ItemStack(item, count);
        Enrichment.set(stack, percent);
        return stack;
    }

    static ItemStack enriched(ItemLike item, float percent) {
        return enriched(item, 1, percent);
    }

    static CompoundTag inventory(SceneBuilder scene, int size, ItemStack... slots) {
        ItemStackHandler handler = new ItemStackHandler(size);
        for (int i = 0; i < slots.length && i < size; i++) {
            if (slots[i] != null) {
                handler.setStackInSlot(i, slots[i]);
            }
        }
        HolderLookup.Provider registries = scene.world().getHolderLookupProvider();
        return handler.serializeNBT(registries);
    }

    static Item item(ItemLike like) {
        return like.asItem();
    }
}
