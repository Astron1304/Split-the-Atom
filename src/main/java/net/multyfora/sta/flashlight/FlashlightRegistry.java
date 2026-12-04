package net.multyfora.sta.flashlight;

import com.mojang.serialization.Codec;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FlashlightRegistry {

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CHARGE =
            COMPONENTS.registerComponentType("flashlight_charge", builder -> builder
                    .persistent(Codec.intRange(0, CrankFlashlightItem.MAX_CHARGE))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredBlock<FlashlightLightBlock> LIGHT = SplittheAtom.BLOCKS.register("flashlight_light",
            () -> new FlashlightLightBlock(BlockBehaviour.Properties.of()
                    .replaceable()
                    .strength(-1.0F, 3600000.8F)
                    .mapColor(MapColor.NONE)
                    .noLootTable()
                    .noOcclusion()
                    .noCollission()
                    .pushReaction(PushReaction.DESTROY)
                    .lightLevel(FlashlightLightBlock.LIGHT_EMISSION)));

    public static final DeferredItem<CrankFlashlightItem> CRANK_FLASHLIGHT = SplittheAtom.ITEMS.registerItem(
            "crank_flashlight", CrankFlashlightItem::new, new Item.Properties().stacksTo(1));

    private FlashlightRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }

    public static void addToTab(CreativeModeTab.Output output) {
        output.accept(CRANK_FLASHLIGHT.get());
    }
}
