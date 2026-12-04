package net.multyfora.sta.tank;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import com.simibubi.create.foundation.fluid.SmartFluidTank;

public class ReinforcedFluidTank extends SmartFluidTank {

    private static final String KEY_STEAM = "Steam";
    private static final String KEY_CONDENSED_FROM = "CondensedFrom";
    private static final String KEY_EXPANDED_STEAM = "ExpandedSteam";
    private static final String KEY_EXPANDED_REMAINDER = "ExpandedRemainder";
    private static final String KEY_DRAIN_REMAINDER = "DrainRemainder";

    private FluidStack steam = FluidStack.EMPTY;
    private Fluid condensedFrom;
    private int expandedSteam;
    private int expandedRemainder;
    private int drainRemainder;
    private int lastCondensedWater;
    private IntConsumer steamDrainListener;
    private IntConsumer steamFillListener;
    private IntConsumer steamSqueezeListener;

    public static final int LIQUID_TANK = 0;
    public static final int STEAM_TANK = 1;

    public ReinforcedFluidTank(int capacity, Consumer<FluidStack> updateCallback) {
        super(capacity, updateCallback);
    }

    public void setSteamDrainListener(IntConsumer listener) {
        this.steamDrainListener = listener;
    }

    public void setSteamFillListener(IntConsumer listener) {
        this.steamFillListener = listener;
    }

    public void setSteamSqueezeListener(IntConsumer listener) {
        this.steamSqueezeListener = listener;
    }

    public FluidStack getSteam() {
        return steam;
    }

    public int getSteamAmount() {
        return steam.getAmount();
    }

    public boolean hasSteam() {
        return steam.getAmount() > 0;
    }

    public boolean hasLiquid() {
        return getFluidAmount() > 0;
    }

    public int getTotalAmount() {
        return getFluidAmount() + getSteamAmount();
    }

    public Fluid getCondensedFrom() {
        return condensedFrom;
    }

    @Override
    public int getSpace() {
        return Math.max(0, getCapacity() - getTotalAmount());
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) {
            return 0;
        }
        int space = getSpace();
        if (resource.is(StaFluids.STEAM.get())) {
            return space <= 0 ? 0 : fillSteam(Math.min(resource.getAmount(), space), action);
        }
        if (!super.isFluidValid(resource)) {
            return 0;
        }
        int squeezable = expandedSteam / HeatTuning.TANK_STEAM_EXPANSION * (HeatTuning.TANK_STEAM_EXPANSION - 1);
        int room = space + squeezable;
        if (room <= 0) {
            return 0;
        }
        if (resource.getAmount() > room) {
            resource = resource.copyWithAmount(room);
        }
        if (action.execute() && resource.getAmount() > space) {
            squeezeSteam(resource.getAmount() - space);
        }
        return super.fill(resource, action);
    }

    private void squeezeSteam(int volume) {
        int expansion = HeatTuning.TANK_STEAM_EXPANSION;
        int parcels = Math.min(expandedSteam / expansion, (volume + expansion - 2) / (expansion - 1));
        if (parcels <= 0) {
            return;
        }
        expandedSteam -= parcels * expansion;
        steam.shrink(parcels * (expansion - 1));
        if (steam.getAmount() <= 0) {
            steam = FluidStack.EMPTY;
            expandedSteam = 0;
        }
        if (steamSqueezeListener != null) {
            steamSqueezeListener.accept(parcels);
        }
    }

    public int fillSteam(int amount, FluidAction action) {
        int accepted = Math.min(amount, getSpace());
        if (accepted <= 0) {
            return 0;
        }
        if (action.simulate()) {
            return accepted;
        }
        if (steam.isEmpty()) {
            steam = new FluidStack(StaFluids.STEAM.get(), accepted);
        } else {
            steam.grow(accepted);
        }
        onContentsChanged();
        if (steamFillListener != null) {
            steamFillListener.accept(accepted);
        }
        return accepted;
    }

    @Override
    public int getTanks() {
        return 2;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return switch (tank) {
            case LIQUID_TANK -> getFluid().copy();
            case STEAM_TANK -> {
                int external = deliverableSteam();
                yield external <= 0 ? FluidStack.EMPTY : new FluidStack(StaFluids.STEAM.get(), external);
            }
            default -> FluidStack.EMPTY;
        };
    }

    private int deliverableSteam() {
        int normal = Math.max(0, getSteamAmount() - expandedSteam);
        return normal + (expandedSteam + drainRemainder) / HeatTuning.TANK_STEAM_EXPANSION;
    }

    @Override
    public int getTankCapacity(int tank) {
        return switch (tank) {
            case LIQUID_TANK, STEAM_TANK -> getCapacity();
            default -> 0;
        };
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return switch (tank) {
            case LIQUID_TANK -> isFluidValid(stack);
            case STEAM_TANK -> stack.is(StaFluids.STEAM.get());
            default -> false;
        };
    }

    @Override
    public FluidTank setCapacity(int capacity) {
        super.setCapacity(capacity);
        int overflow = getTotalAmount() - capacity;
        int vented = 0;
        if (overflow > 0) {
            vented = Math.min(overflow, getSteamAmount());
            shrinkSteam(vented);
            overflow -= vented;
            if (overflow > 0) {
                super.drain(overflow, FluidAction.EXECUTE);
            }
        }
        if (vented > 0) {
            onContentsChanged();
        }
        return this;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        FluidStack liquid = super.drain(maxDrain, action);
        if (!liquid.isEmpty()) {
            return liquid;
        }
        return drainSteam(maxDrain, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.is(StaFluids.STEAM.get())) {
            return drainSteam(resource.getAmount(), action);
        }
        return super.drain(resource, action);
    }

    public FluidStack drainSteam(int maxDrain, FluidAction action) {
        int expansion = HeatTuning.TANK_STEAM_EXPANSION;
        int steamAmount = getSteamAmount();
        int normal = Math.max(0, steamAmount - expandedSteam);
        int available = normal + (expandedSteam + drainRemainder) / expansion;
        int waterEquivalent = Math.min(maxDrain, available);
        if (waterEquivalent <= 0) {
            return FluidStack.EMPTY;
        }

        int fromNormal = Math.min(normal, waterEquivalent);
        int remainingWater = waterEquivalent - fromNormal;
        int fromExpanded = remainingWater <= 0 ? 0
                : Math.min(expandedSteam, remainingWater * expansion - drainRemainder);
        int internalDrain = fromNormal + fromExpanded;
        int nextRemainder = fromExpanded + drainRemainder - remainingWater * expansion;

        if (action.execute()) {
            steam.shrink(internalDrain);
            expandedSteam = Math.max(0, expandedSteam - fromExpanded);
            if (steam.getAmount() <= 0) {
                steam = FluidStack.EMPTY;
                expandedSteam = 0;
            }
            drainRemainder = Math.max(0, nextRemainder);
            onContentsChanged();
            if (steamDrainListener != null) {
                steamDrainListener.accept(internalDrain);
            }
        }
        return new FluidStack(StaFluids.STEAM.get(), waterEquivalent);
    }

    public double waterEquivalent() {
        int normal = Math.max(0, getSteamAmount() - expandedSteam);
        return getFluidAmount() + normal
                + (expandedSteam + expandedRemainder + drainRemainder)
                        / (double) HeatTuning.TANK_STEAM_EXPANSION;
    }

    public int vaporise(int amount) {
        int moved = Math.min(amount, getFluidAmount());
        if (moved <= 0) {
            return 0;
        }
        condensedFrom = getFluid().getFluid();
        if (steam.isEmpty()) {
            steam = new FluidStack(StaFluids.STEAM.get(), moved);
        } else {
            steam.grow(moved);
        }
        super.drain(moved, FluidAction.EXECUTE);
        return moved;
    }

    public int vaporiseExpanding(int amount, int expansion) {
        int room = expansion > 1 ? getSpace() / (expansion - 1) : amount;
        int moved = Math.min(Math.min(amount, getFluidAmount()), room);
        if (moved <= 0) {
            return 0;
        }
        condensedFrom = getFluid().getFluid();
        int made = moved * expansion;
        if (steam.isEmpty()) {
            steam = new FluidStack(StaFluids.STEAM.get(), made);
        } else {
            steam.grow(made);
        }
        expandedSteam += made;
        super.drain(moved, FluidAction.EXECUTE);
        return moved;
    }

    public int condense(int amount) {
        Fluid target = condensedFrom == null ? Fluids.WATER : condensedFrom;
        if (!fluid.isEmpty() && !fluid.is(target)) {
            return 0;
        }

        int room = getCapacity() - getFluidAmount();
        int moved = Math.min(Math.min(amount, getSteamAmount()), room);
        if (moved <= 0) {
            return 0;
        }

        int expanded = shrinkSteam(moved);
        int water = moved - expanded;
        expandedRemainder += expanded;
        water += expandedRemainder / HeatTuning.TANK_STEAM_EXPANSION;
        expandedRemainder %= HeatTuning.TANK_STEAM_EXPANSION;
        lastCondensedWater = water;
        if (water > 0) {
            if (fluid.isEmpty()) {
                fluid = new FluidStack(target, water);
            } else {
                fluid.grow(water);
            }
        }
        if (steam.getAmount() <= 0) {
            condensedFrom = null;
        }
        onContentsChanged();
        return moved;
    }

    public int lastCondensedWater() {
        return lastCondensedWater;
    }

    public void clearSteam() {
        if (steam.getAmount() <= 0) {
            return;
        }
        int cleared = steam.getAmount();
        steam = FluidStack.EMPTY;
        expandedSteam = 0;
        expandedRemainder = 0;
        drainRemainder = 0;
        condensedFrom = null;
        onContentsChanged();
        if (steamDrainListener != null) {
            steamDrainListener.accept(cleared);
        }
    }

    private int shrinkSteam(int amount) {
        if (amount <= 0) {
            return 0;
        }
        int before = steam.getAmount();
        int expanded = before > 0 && expandedSteam > 0
                ? (int) ((long) amount * expandedSteam / before)
                : 0;
        expandedSteam -= expanded;
        steam.shrink(amount);
        if (steam.getAmount() <= 0) {
            steam = FluidStack.EMPTY;
            expandedSteam = 0;
        }
        return expanded;
    }

    @Override
    public ReinforcedFluidTank readFromNBT(HolderLookup.Provider registries, CompoundTag nbt) {
        super.readFromNBT(registries, nbt);
        steam = nbt.contains(KEY_STEAM, Tag.TAG_COMPOUND)
                ? FluidStack.parseOptional(registries, nbt.getCompound(KEY_STEAM))
                : FluidStack.EMPTY;
        condensedFrom = null;
        if (nbt.contains(KEY_CONDENSED_FROM, Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(nbt.getString(KEY_CONDENSED_FROM));
            if (id != null) {
                Fluid fluid = BuiltInRegistries.FLUID.get(id);
                condensedFrom = fluid == null ? null : fluid;
            }
        }
        if (steam.getAmount() <= 0) {
            steam = FluidStack.EMPTY;
        }
        expandedSteam = Math.max(0, Math.min(nbt.getInt(KEY_EXPANDED_STEAM), steam.getAmount()));
        expandedRemainder = Math.max(0,
                Math.min(nbt.getInt(KEY_EXPANDED_REMAINDER), HeatTuning.TANK_STEAM_EXPANSION - 1));
        drainRemainder = Math.max(0,
                Math.min(nbt.getInt(KEY_DRAIN_REMAINDER), HeatTuning.TANK_STEAM_EXPANSION - 1));
        return this;
    }

    @Override
    public CompoundTag writeToNBT(HolderLookup.Provider registries, CompoundTag nbt) {
        super.writeToNBT(registries, nbt);
        if (!steam.isEmpty()) {
            nbt.put(KEY_STEAM, steam.save(registries));
        }
        if (expandedSteam > 0) {
            nbt.putInt(KEY_EXPANDED_STEAM, expandedSteam);
        }
        if (expandedRemainder > 0) {
            nbt.putInt(KEY_EXPANDED_REMAINDER, expandedRemainder);
        }
        if (drainRemainder > 0) {
            nbt.putInt(KEY_DRAIN_REMAINDER, drainRemainder);
        }
        if (condensedFrom != null && condensedFrom != Fluids.WATER) {
            ResourceLocation id = BuiltInRegistries.FLUID.getKey(condensedFrom);
            if (id != null) {
                nbt.putString(KEY_CONDENSED_FROM, id.toString());
            }
        }
        return nbt;
    }
}
