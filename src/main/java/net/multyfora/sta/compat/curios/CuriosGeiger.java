package net.multyfora.sta.compat.curios;

import net.multyfora.sta.radiation.GeigerCounterItem;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

public final class CuriosGeiger {

    private static final boolean LOADED = ModList.get().isLoaded("curios");

    private CuriosGeiger() {
    }

    public static ItemStack worn(Player player) {
        return LOADED ? Bridge.worn(player) : ItemStack.EMPTY;
    }

    private static final class Bridge {

        static ItemStack worn(Player player) {
            return CuriosApi.getCuriosInventory(player)
                    .flatMap(inventory -> inventory.findFirstCurio(
                            stack -> stack.getItem() instanceof GeigerCounterItem))
                    .map(SlotResult::stack)
                    .orElse(ItemStack.EMPTY);
        }
    }
}
