package net.multyfora.sta;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.multyfora.sta.heat.WaterHeat;
import net.multyfora.sta.tank.ReinforcedTankBlock;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.tank.ReinforcedTankItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SplittheAtom.MODID)
public class SplittheAtom {
    public static final String MODID = "sta";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    public static final DeferredBlock<ReinforcedTankBlock> REINFORCED_TANK = BLOCKS.register(
            "reinforced_tank", () -> new ReinforcedTankBlock());

    public static final DeferredItem<ReinforcedTankItem> REINFORCED_TANK_ITEM = ITEMS.registerItem(
            "reinforced_tank", ReinforcedTankItem::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReinforcedTankBlockEntity>> REINFORCED_TANK_ENTITY =
            BLOCK_ENTITIES.register("reinforced_tank", () -> BlockEntityType.Builder
                    .of(ReinforcedTankBlockEntity::new, REINFORCED_TANK.get())
                    .build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sta.main"))
                    .icon(() -> REINFORCED_TANK_ITEM.get().getDefaultInstance())
                    .displayItems((parameters, output) -> output.accept(REINFORCED_TANK_ITEM.get()))
                    .build());

    public SplittheAtom(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);

        modEventBus.addListener(ReinforcedTankBlockEntity::registerCapabilities);

        NeoForge.EVENT_BUS.addListener(StaCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(SplittheAtom::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SplittheAtom::onLevelUnload);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WaterHeat.tick(level);
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WaterHeat.clearPending(level);
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
    }
}
