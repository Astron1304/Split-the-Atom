package net.multyfora.sta.radiation;

import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

public class WasteDrumBlockEntity extends BlockEntity implements IHaveGoggleInformation {

    public static final int CAPACITY = 2048;

    private final IItemHandler handler = new Handler();
    private int waste;

    public WasteDrumBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.NUCLEAR_WASTE_DRUM_ENTITY.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SplittheAtom.NUCLEAR_WASTE_DRUM_ENTITY.get(),
                (drum, side) -> drum.handler);
    }

    public int waste() {
        return waste;
    }

    public int space() {
        return CAPACITY - waste;
    }

    public ItemStack contents() {
        return waste == 0 ? ItemStack.EMPTY : new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), waste);
    }

    public int insert(int amount, boolean simulate) {
        int moved = Mth.clamp(amount, 0, space());
        if (!simulate && moved > 0) {
            setWaste(waste + moved);
        }
        return moved;
    }

    public int extract(int amount, boolean simulate) {
        int taken = Mth.clamp(amount, 0, waste);
        if (!simulate && taken > 0) {
            setWaste(waste - taken);
        }
        return taken;
    }

    public void setWaste(int amount) {
        waste = Mth.clamp(amount, 0, CAPACITY);
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        boolean filled = waste > 0;
        if (state.getValue(WasteDrumBlock.FILLED) != filled) {
            level.setBlock(worldPosition, state.setValue(WasteDrumBlock.FILLED, filled), Block.UPDATE_ALL);
        } else {
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
        level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
    }

    public int comparatorLevel() {
        return waste == 0 ? 0 : 1 + Mth.floor(14.0F * waste / CAPACITY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Waste", waste);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        waste = Mth.clamp(tag.getInt("Waste"), 0, CAPACITY);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (waste > 0) {
            components.set(DeviceComponents.WASTE_DRUM_FILL.get(), waste);
            components.set(DataComponents.MAX_STACK_SIZE, 1);
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        waste = Mth.clamp(input.getOrDefault(DeviceComponents.WASTE_DRUM_FILL.get(), 0), 0, CAPACITY);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Waste");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        StaGoggles.header(tooltip, "waste_drum");
        StaGoggles.stat(tooltip, "waste_drum_contents", waste >= CAPACITY ? ChatFormatting.GOLD : ChatFormatting.AQUA,
                "waste_drum_fill", StaGoggles.whole(waste), StaGoggles.whole(CAPACITY));
        if (waste >= CAPACITY) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "waste_drum_full");
        }
        return true;
    }

    private class Handler implements IItemHandler {

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return contents();
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) {
                return stack;
            }
            int moved = insert(stack.getCount(), simulate);
            return moved == 0 ? stack : stack.copyWithCount(stack.getCount() - moved);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            int taken = extract(Math.min(amount, SplittheAtom.NUCLEAR_WASTE.get().getDefaultMaxStackSize()), simulate);
            return taken == 0 ? ItemStack.EMPTY : new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), taken);
        }

        @Override
        public int getSlotLimit(int slot) {
            return CAPACITY;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(SplittheAtom.NUCLEAR_WASTE.get());
        }
    }
}
