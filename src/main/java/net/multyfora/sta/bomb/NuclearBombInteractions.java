package net.multyfora.sta.bomb;

import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsInputHandler;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class NuclearBombInteractions {

    private NuclearBombInteractions() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (customise(event)) {
            return;
        }
        if (!(level.getBlockState(event.getPos()).getBlock() instanceof NuclearBombPartBlock)
                || !ValueSettingsInputHandler.canInteract(event.getEntity())
                || event.getItemStack().getItem() instanceof BombFuseItem) {
            return;
        }
        NuclearBombBlockEntity bomb = NuclearBombBlock.bombAt(level, event.getPos());
        if (bomb == null || !(bomb.getBehaviour(FuseValueBehaviour.TYPE) instanceof FuseValueBehaviour fuse)
                || !fuse.isActive() || event.getHitVec() == null || !fuse.testHit(event.getHitVec().getLocation())) {
            return;
        }
        if (level.isClientSide && NuclearBombClientAccess.holding(bomb.getBlockPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide) {
            NuclearBombClientAccess.startHolding(bomb.getBlockPos());
        }
    }

    private static boolean customise(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        BombCasing casing = BombCasing.of(stack);
        DyeColor dye = stack.getItem() instanceof DyeItem item ? item.getDyeColor() : null;
        boolean wash = stack.is(Items.WET_SPONGE);
        if (player.isShiftKeyDown() || (casing == null && dye == null && !wash)) {
            return false;
        }
        Level level = event.getLevel();
        NuclearBombBlockEntity bomb = NuclearBombBlock.bombAt(level, event.getPos());
        if (bomb == null || (casing != null && casing == bomb.casing()) || (dye != null && dye == bomb.dye())
                || (wash && bomb.dye() == null)) {
            return false;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) {
            return true;
        }
        boolean free = player.getAbilities().instabuild;
        if (casing != null) {
            ItemStack old = bomb.recase(casing);
            if (!free) {
                stack.shrink(1);
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            if (casing.item() instanceof BlockItem block) {
                level.playSound(null, event.getPos(), block.getBlock().defaultBlockState().getSoundType().getPlaceSound(),
                        SoundSource.BLOCKS, 1.0F, 0.9F);
            }
        } else {
            bomb.paint(dye);
            if (dye != null && !free) {
                stack.shrink(1);
            }
            level.playSound(null, event.getPos(), dye != null ? SoundEvents.DYE_USE : SoundEvents.SPONGE_ABSORB,
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }
}
