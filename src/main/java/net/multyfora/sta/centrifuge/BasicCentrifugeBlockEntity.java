package net.multyfora.sta.centrifuge;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.item.ItemHelper;

import java.util.List;
import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class BasicCentrifugeBlockEntity extends KineticBlockEntity {

    static final int YELLOWCAKE = 0;
    static final int FLUORIDE = 1;
    static final int FEED = 2;
    static final int PRODUCT = 3;
    static final int WASTE = 4;

    private static final String KEY_INVENTORY = "Inventory";
    private static final String KEY_PROGRESS = "Progress";
    private static final int SYNC_INTERVAL = 10;

    private final ItemStackHandler inventory = new ItemStackHandler(5) {
        @Override
        protected void onContentsChanged(int slot) {
            if (level != null && !level.isClientSide) {
                setChanged();
                sendData();
            }
        }
    };

    final IItemHandler automation = new AutomationHandler();

    private float progress;

    private double angle;
    private double previousAngle;
    private float openProgress;
    private float previousOpenProgress;

    public BasicCentrifugeBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.BASIC_CENTRIFUGE_ENTITY.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SplittheAtom.BASIC_CENTRIFUGE_ENTITY.get(),
                (centrifuge, side) -> centrifuge.automation);
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = CentrifugeTuning.STRESS_IMPACT;
        return lastStressApplied;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            animate();
            return;
        }
        float speed = Math.abs(getSpeed());
        if (isLidOpen() || speed < CentrifugeTuning.MIN_SPEED || !canOperate()) {
            if (progress != 0.0F) {
                progress = 0.0F;
                sendData();
            }
            return;
        }
        progress += speed;
        if (progress >= CentrifugeTuning.WORK_PER_OPERATION) {
            progress = 0.0F;
            operate();
        } else if (level.getGameTime() % SYNC_INTERVAL == 0) {
            sendData();
        }
    }

    private boolean canOperate() {
        return canEnrich() || canConvert();
    }

    private boolean canEnrich() {
        ItemStack feed = inventory.getStackInSlot(FEED);
        return feed.getCount() >= CentrifugeTuning.FEED_PER_PASS
                && Enrichment.get(feed) < CentrifugeTuning.MAX_ENRICHMENT
                && fits(product(CentrifugeTuning.enrich(Enrichment.get(feed))));
    }

    private boolean canConvert() {
        return !inventory.getStackInSlot(YELLOWCAKE).isEmpty()
                && !inventory.getStackInSlot(FLUORIDE).isEmpty()
                && fits(product(CentrifugeTuning.firstPass()));
    }

    private boolean fits(ItemStack product) {
        return inventory.insertItem(PRODUCT, product, true).isEmpty()
                && inventory.insertItem(WASTE, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()), true).isEmpty();
    }

    private void operate() {
        ItemStack product;
        if (canEnrich()) {
            product = product(CentrifugeTuning.enrich(Enrichment.get(inventory.getStackInSlot(FEED))));
            inventory.extractItem(FEED, CentrifugeTuning.FEED_PER_PASS, false);
        } else {
            product = product(CentrifugeTuning.firstPass());
            inventory.extractItem(YELLOWCAKE, 1, false);
            inventory.extractItem(FLUORIDE, 1, false);
        }
        inventory.insertItem(PRODUCT, product, false);
        inventory.insertItem(WASTE, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get()), false);
    }

    private static ItemStack product(float enrichment) {
        ItemStack stack = new ItemStack(SplittheAtom.URANIUM_HEXAFLUORIDE.get());
        Enrichment.set(stack, enrichment);
        return stack;
    }

    static int inputSlotFor(ItemStack stack) {
        if (stack.is(SplittheAtom.YELLOWCAKE.get())) {
            return YELLOWCAKE;
        }
        if (stack.is(SplittheAtom.FLUORIDE.get())) {
            return FLUORIDE;
        }
        if (stack.is(SplittheAtom.URANIUM_HEXAFLUORIDE.get())
                && Enrichment.get(stack) < CentrifugeTuning.MAX_ENRICHMENT) {
            return FEED;
        }
        return -1;
    }

    ItemStack insertByHand(ItemStack stack) {
        int slot = inputSlotFor(stack);
        return slot < 0 ? stack : inventory.insertItem(slot, stack, false);
    }

    boolean hasOutput() {
        return !inventory.getStackInSlot(PRODUCT).isEmpty() || !inventory.getStackInSlot(WASTE).isEmpty();
    }

    ItemStack takeOutput() {
        for (int slot : new int[] {PRODUCT, WASTE}) {
            ItemStack stack = inventory.extractItem(slot, inventory.getSlotLimit(slot), false);
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private boolean isLidOpen() {
        return getBlockState().getValue(BasicCentrifugeBlock.OPEN);
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level != null) {
            ItemHelper.dropContents(level, worldPosition, inventory);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (isLidOpen()) {
            tooltip.add(Component.translatable("goggles.sta.centrifuge_lid_open").withStyle(ChatFormatting.GOLD));
        } else if (Math.abs(getSpeed()) < CentrifugeTuning.MIN_SPEED) {
            tooltip.add(Component.translatable("goggles.sta.centrifuge_too_slow",
                    number(CentrifugeTuning.MIN_SPEED)).withStyle(ChatFormatting.GOLD));
        } else if (progress > 0.0F) {
            tooltip.add(Component.translatable("goggles.sta.centrifuge_progress",
                    number(100.0F * progress / CentrifugeTuning.WORK_PER_OPERATION))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("goggles.sta.centrifuge_inputs",
                inventory.getStackInSlot(YELLOWCAKE).getCount(), inventory.getStackInSlot(FLUORIDE).getCount())
                .withStyle(ChatFormatting.DARK_GRAY));
        addHexafluorideLine(tooltip, "goggles.sta.centrifuge_feed", inventory.getStackInSlot(FEED));
        addHexafluorideLine(tooltip, "goggles.sta.centrifuge_product", inventory.getStackInSlot(PRODUCT));
        if (!inventory.getStackInSlot(WASTE).isEmpty()) {
            tooltip.add(Component.translatable("goggles.sta.centrifuge_waste",
                    inventory.getStackInSlot(WASTE).getCount()).withStyle(ChatFormatting.DARK_GRAY));
        }
        return true;
    }

    private static void addHexafluorideLine(List<Component> tooltip, String key, ItemStack stack) {
        if (!stack.isEmpty()) {
            tooltip.add(Component.translatable(key, stack.getCount(), number(Enrichment.get(stack)))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.put(KEY_INVENTORY, inventory.serializeNBT(registries));
        compound.putFloat(KEY_PROGRESS, progress);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        inventory.deserializeNBT(registries, compound.getCompound(KEY_INVENTORY));
        progress = compound.getFloat(KEY_PROGRESS);
    }

    private void animate() {
        previousAngle = angle;
        angle += KineticBlockEntity.convertToAngular(getSpeed());
        previousOpenProgress = openProgress;
        float target = isLidOpen() ? 1.0F : 0.0F;
        openProgress += (target - openProgress) * 0.25F;
        if (Math.abs(openProgress - target) < 0.001F) {
            openProgress = target;
        }
    }

    float renderAngle(float partialTick) {
        return (float) ((previousAngle + (angle - previousAngle) * partialTick) % 360.0D);
    }

    float lidProgress(float partialTick) {
        return Mth.lerp(partialTick, previousOpenProgress, openProgress);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private class AutomationHandler implements IItemHandler {

        @Override
        public int getSlots() {
            return inventory.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? inventory.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == PRODUCT || slot == WASTE ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inventory.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == inputSlotFor(stack);
        }
    }
}
