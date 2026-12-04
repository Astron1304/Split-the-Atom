package net.multyfora.sta.centrifuge;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.item.ItemHelper;

import java.util.List;
import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.particle.AirSealRenderer;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class BasicCentrifugeBlockEntity extends KineticBlockEntity implements Clearable {

    static final int YELLOWCAKE = 0;
    static final int FLUORIDE = 1;
    static final int FEED = 2;
    static final int PRODUCT = 3;
    static final int WASTE = 4;

    private static final String KEY_INVENTORY = "Inventory";
    private static final String KEY_PROGRESS = "Progress";
    private static final int SYNC_INTERVAL = 10;
    private static final float BASIN_EASING = 0.1F;
    private static final float LID_SEALED = 0.03F;
    private static final int LID_CLOSE_TICKS = 15;
    private static final double LID_CLOSE_X1 = 0.412D;
    private static final double LID_CLOSE_Y1 = 1.187D;
    private static final double LID_CLOSE_X2 = 0.846D;
    private static final double LID_CLOSE_Y2 = 0.6D;
    private static final double SEAM_Y = 15.0D / 16.0D;
    private static final double SEAM_FRONT_Z = 2.0D / 16.0D;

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
    private float basinSpeed;
    private float openProgress;
    private float previousOpenProgress;
    private boolean lidAnimated;
    private boolean lidClosing;
    private float lidCloseStart;
    private int lidCloseElapsed;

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
        if (!isRunning()) {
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

    private boolean isRunning() {
        return !isLidOpen() && Math.abs(getSpeed()) >= CentrifugeTuning.MIN_SPEED && canOperate();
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
                && inventory.insertItem(WASTE, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), CentrifugeTuning.MAX_WASTE),
                        true).isEmpty();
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
        inventory.insertItem(WASTE, new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(),
                Mth.nextInt(level.random, CentrifugeTuning.MIN_WASTE, CentrifugeTuning.MAX_WASTE)), false);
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
    public void clearContent() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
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
        StaGoggles.header(tooltip, "centrifuge");
        if (isLidOpen()) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "centrifuge_lid_open");
        } else if (Math.abs(getSpeed()) < CentrifugeTuning.MIN_SPEED) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "centrifuge_too_slow",
                    StaGoggles.whole(CentrifugeTuning.MIN_SPEED));
        } else if (canOperate()) {
            StaGoggles.note(tooltip, ChatFormatting.AQUA, "centrifuge_progress",
                    StaGoggles.percent(progress / CentrifugeTuning.WORK_PER_OPERATION));
        } else if (hasInputs()) {
            StaGoggles.note(tooltip, ChatFormatting.GOLD, "centrifuge_output_full");
        } else {
            StaGoggles.note(tooltip, ChatFormatting.GRAY, "centrifuge_needs_input");
        }

        countLine(tooltip, inventory.getStackInSlot(YELLOWCAKE));
        countLine(tooltip, inventory.getStackInSlot(FLUORIDE));
        enrichmentLine(tooltip, "centrifuge_feed", inventory.getStackInSlot(FEED));
        enrichmentLine(tooltip, "centrifuge_product", inventory.getStackInSlot(PRODUCT));
        countLine(tooltip, inventory.getStackInSlot(WASTE));
        return true;
    }

    private boolean hasInputs() {
        ItemStack feed = inventory.getStackInSlot(FEED);
        boolean enrichable = feed.getCount() >= CentrifugeTuning.FEED_PER_PASS
                && Enrichment.get(feed) < CentrifugeTuning.MAX_ENRICHMENT;
        return enrichable || !inventory.getStackInSlot(YELLOWCAKE).isEmpty()
                && !inventory.getStackInSlot(FLUORIDE).isEmpty();
    }

    private static void countLine(List<Component> tooltip, ItemStack stack) {
        if (!stack.isEmpty()) {
            StaGoggles.lang().add(stack.getHoverName().copy()).style(ChatFormatting.GRAY).text(": ")
                    .add(Component.literal("x" + stack.getCount()).withStyle(ChatFormatting.AQUA))
                    .forGoggles(tooltip, 1);
        }
    }

    private static void enrichmentLine(List<Component> tooltip, String labelKey, ItemStack stack) {
        if (!stack.isEmpty()) {
            StaGoggles.stat(tooltip, labelKey, ChatFormatting.AQUA, "centrifuge_enriched", stack.getCount(),
                    String.format(Locale.ROOT, "%.2f", Enrichment.get(stack)));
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
        float targetSpeed = isRunning() ? KineticBlockEntity.convertToAngular(getSpeed()) : 0.0F;
        basinSpeed += (targetSpeed - basinSpeed) * BASIN_EASING;
        if (Math.abs(basinSpeed - targetSpeed) < 0.01F) {
            basinSpeed = targetSpeed;
        }
        previousAngle = angle;
        angle += basinSpeed;
        float target = isLidOpen() ? 1.0F : 0.0F;
        if (!lidAnimated) {
            lidAnimated = true;
            openProgress = target;
        }
        previousOpenProgress = openProgress;
        if (target == 0.0F) {
            if (!lidClosing && openProgress > 0.0F) {
                lidClosing = true;
                lidCloseStart = openProgress;
                lidCloseElapsed = 0;
            }
            if (lidClosing) {
                lidCloseElapsed++;
                openProgress = closeLidStep(lidCloseStart, lidCloseElapsed);
                if (lidCloseElapsed >= LID_CLOSE_TICKS || openProgress <= 0.0F) {
                    openProgress = 0.0F;
                    lidClosing = false;
                }
            }
        } else {
            lidClosing = false;
            openProgress += (target - openProgress) * 0.25F;
            if (Math.abs(openProgress - target) < 0.001F) {
                openProgress = target;
            }
        }
        if (target == 0.0F && previousOpenProgress > LID_SEALED && openProgress <= LID_SEALED) {
            breathe(false);
        } else if (target == 1.0F && previousOpenProgress == 0.0F && openProgress > 0.0F) {
            breathe(true);
        }
    }

    private static float closeLidStep(float start, int elapsed) {
        float t = Mth.clamp((float) elapsed / LID_CLOSE_TICKS, 0.0F, 1.0F);
        float closed = cubicBezier(t, LID_CLOSE_X1, LID_CLOSE_Y1, LID_CLOSE_X2, LID_CLOSE_Y2);
        return start * (1.0F - closed);
    }

    private static float cubicBezier(float x, double x1, double y1, double x2, double y2) {
        double u = solveBezierParameter(x, x1, x2);
        double oneMinus = 1.0D - u;
        return (float) (3.0D * oneMinus * oneMinus * u * y1
                + 3.0D * oneMinus * u * u * y2
                + u * u * u);
    }

    private static double solveBezierParameter(double x, double x1, double x2) {
        double u = x;
        for (int i = 0; i < 8; i++) {
            double oneMinus = 1.0D - u;
            double currentX = 3.0D * oneMinus * oneMinus * u * x1
                    + 3.0D * oneMinus * u * u * x2
                    + u * u * u;
            double error = currentX - x;
            if (Math.abs(error) < 1.0E-6D) {
                return u;
            }
            double slope = 3.0D * oneMinus * oneMinus * x1
                    + 6.0D * oneMinus * u * (x2 - x1)
                    + 3.0D * u * u * (1.0D - x2);
            if (Math.abs(slope) < 1.0E-6D) {
                break;
            }
            u = Mth.clamp(u - error / slope, 0.0D, 1.0D);
        }
        double low = 0.0D;
        double high = 1.0D;
        for (int i = 0; i < 20; i++) {
            double mid = (low + high) * 0.5D;
            double oneMinus = 1.0D - mid;
            double currentX = 3.0D * oneMinus * oneMinus * mid * x1
                    + 3.0D * oneMinus * mid * mid * x2
                    + mid * mid * mid;
            if (currentX < x) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) * 0.5D;
    }

    private void breathe(boolean inflow) {
        Direction facing = getBlockState().getValue(BasicCentrifugeBlock.FACING);
        Vec3 front = Vec3.atLowerCornerOf(worldPosition)
                .add(BasicCentrifugeBlock.orientPoint(new Vec3(0.5D, SEAM_Y, SEAM_FRONT_Z), facing));
        level.playLocalSound(front.x, front.y, front.z, inflow ? StaSounds.CENTRIFUGE_UNSEAL.get()
                        : StaSounds.CENTRIFUGE_SEAL.get(), SoundSource.BLOCKS, inflow ? 0.35F : 0.5F,
                0.94F + level.random.nextFloat() * 0.14F, false);
        if (AirSealRenderer.available()) {
            AirSealRenderer.breathe(worldPosition, facing, inflow, level.getGameTime());
            return;
        }
        RandomSource random = level.random;
        for (int i = 0; i < (inflow ? 6 : 9); i++) {
            seamDraft(random, facing, inflow, random.nextDouble() * 0.76D + 0.12D, SEAM_FRONT_Z, 0.0D, -1.0D);
        }
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < (inflow ? 2 : 3); i++) {
                double x = side == 0 ? 0.0D : 1.0D;
                seamDraft(random, facing, inflow, x, random.nextDouble() * 0.7D + 0.2D, side == 0 ? -1.0D : 1.0D, 0.0D);
            }
        }
    }

    private void seamDraft(RandomSource random, Direction facing, boolean inflow, double localX, double localZ,
            double localNx, double localNz) {
        Vec3 seam = BasicCentrifugeBlock.orientPoint(new Vec3(localX, 0.0D, localZ), facing);
        Vec3 normal = BasicCentrifugeBlock.orient(new Vec3(localNx, 0.0D, localNz), facing);
        double x = seam.x;
        double z = seam.z;
        double nx = normal.x;
        double nz = normal.z;
        double seamX = worldPosition.getX() + x + nx * 0.01D;
        double seamY = worldPosition.getY() + SEAM_Y + random.nextDouble() * 0.02D;
        double seamZ = worldPosition.getZ() + z + nz * 0.01D;
        if (inflow) {
            double reach = 0.16D + random.nextDouble() * 0.14D;
            double lift = (random.nextDouble() - 0.4D) * 0.12D;
            double x0 = seamX + nx * reach + (random.nextDouble() - 0.5D) * 0.06D;
            double y0 = seamY + lift;
            double z0 = seamZ + nz * reach + (random.nextDouble() - 0.5D) * 0.06D;
            double speed = 0.018D + random.nextDouble() * 0.01D;
            double dx = seamX - x0;
            double dy = seamY - y0;
            double dz = seamZ - z0;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            level.addParticle(StaParticles.AIR_IN.get(), x0, y0, z0, dx / length * speed, dy / length * speed,
                    dz / length * speed);
        } else {
            double speed = 0.035D + random.nextDouble() * 0.03D;
            double spread = (random.nextDouble() - 0.5D) * 0.016D;
            level.addParticle(StaParticles.AIR_OUT.get(), seamX, seamY, seamZ,
                    nx * speed + (nz != 0.0D ? spread : 0.0D), 0.004D + random.nextDouble() * 0.008D,
                    nz * speed + (nx != 0.0D ? spread : 0.0D));
        }
    }

    float renderAngle(float partialTick) {
        return (float) ((previousAngle + (angle - previousAngle) * partialTick) % 360.0D);
    }

    IItemHandler inventory() {
        return inventory;
    }

    float lidProgress(float partialTick) {
        return Mth.lerp(partialTick, previousOpenProgress, openProgress);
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
