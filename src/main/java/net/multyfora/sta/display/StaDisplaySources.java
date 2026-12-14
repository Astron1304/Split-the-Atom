package net.multyfora.sta.display;

import java.util.List;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.instrument.Instruments;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StaDisplaySources {

    private static final DeferredRegister<DisplaySource> SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, SplittheAtom.MODID);

    public static final DeferredHolder<DisplaySource, AccumulatorDisplaySource> ACCUMULATOR_CHARGE =
            SOURCES.register("accumulator_charge", AccumulatorDisplaySource::new);
    public static final DeferredHolder<DisplaySource, ChannelDisplaySource> SYSTEM_CHANNEL =
            SOURCES.register("system_channel", ChannelDisplaySource::new);
    public static final DeferredHolder<DisplaySource, SystemOverviewDisplaySource> SYSTEM_OVERVIEW =
            SOURCES.register("system_overview", SystemOverviewDisplaySource::new);
    public static final DeferredHolder<DisplaySource, AlarmDisplaySource> SYSTEM_ALARMS =
            SOURCES.register("system_alarms", AlarmDisplaySource::new);

    private StaDisplaySources() {
    }

    public static void register(IEventBus modEventBus) {
        SOURCES.register(modEventBus);
        modEventBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(StaDisplaySources::associate));
    }

    private static void associate() {
        DisplaySource.BY_BLOCK_ENTITY.add(SplittheAtom.ACCUMULATOR_ENTITY.get(), ACCUMULATOR_CHARGE.get());
        DisplaySource.BY_BLOCK_ENTITY.add(SplittheAtom.HORIZONTAL_ACCUMULATOR_ENTITY.get(), ACCUMULATOR_CHARGE.get());
        for (BlockEntityType<?> type : List.of(Instruments.SYSTEM_LINK_ENTITY.get(), Instruments.INSTRUMENT_ENTITY.get())) {
            DisplaySource.BY_BLOCK_ENTITY.add(type, SYSTEM_CHANNEL.get());
            DisplaySource.BY_BLOCK_ENTITY.add(type, SYSTEM_OVERVIEW.get());
            DisplaySource.BY_BLOCK_ENTITY.add(type, SYSTEM_ALARMS.get());
        }
    }
}
