package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ProtectiveGear {

    public static final EquipmentSlot[] BODY = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};

    public static final TagKey<Item> PROTECTIVE_CLOTHING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "protective_clothing"));
    public static final TagKey<Item> RESPIRATORS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "respirators"));

    private static final double SEALED_CATCH = 0.97D;
    private static final double CLOTH_CATCH = 0.5D;
    private static final double RESPIRATOR_PASS = 0.05D;

    private ProtectiveGear() {
    }

    public static double coverage(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0.12D;
            case CHEST -> 0.42D;
            case LEGS -> 0.32D;
            case FEET -> 0.14D;
            default -> 0.0D;
        };
    }

    public static boolean sealed(ItemStack stack) {
        return !stack.isEmpty() && stack.is(PROTECTIVE_CLOTHING);
    }

    public static double catches(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0D;
        }
        return sealed(stack) ? SEALED_CATCH : CLOTH_CATCH;
    }

    public static double inhalation(ItemStack head) {
        return !head.isEmpty() && head.is(RESPIRATORS) ? RESPIRATOR_PASS : 1.0D;
    }

    public static int sealedPieces(Player player) {
        int pieces = 0;
        for (EquipmentSlot slot : BODY) {
            if (sealed(player.getItemBySlot(slot))) {
                pieces++;
            }
        }
        return pieces;
    }
}
