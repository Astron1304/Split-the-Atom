package net.multyfora.sta.fuel;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FuelRodBlockEntity extends BlockEntity {

    private static final String ENRICHMENT_KEY = "Enrichment";

    private Float enrichment;

    public FuelRodBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.FUEL_ROD_ENTITY.get(), pos, state);
    }

    public Float getEnrichment() {
        return enrichment;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        enrichment = input.get(Enrichment.ENRICHMENT.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (enrichment != null) {
            components.set(Enrichment.ENRICHMENT.get(), enrichment);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(ENRICHMENT_KEY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (enrichment != null) {
            tag.putFloat(ENRICHMENT_KEY, enrichment);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        enrichment = tag.contains(ENRICHMENT_KEY) ? tag.getFloat(ENRICHMENT_KEY) : null;
    }
}
