package net.multyfora.sta.instrument;

import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Instruments {

    public static final DeferredBlock<SystemLinkBlock> SYSTEM_LINK = SplittheAtom.BLOCKS.register("system_link",
            () -> new SystemLinkBlock(properties()));

    public static final DeferredItem<BlockItem> SYSTEM_LINK_ITEM = SplittheAtom.ITEMS.registerItem("system_link",
            properties -> new BlockItem(SYSTEM_LINK.get(), properties) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                        TooltipFlag flag) {
                    tooltip.add(Component.translatable("sta.system_link.tooltip").withStyle(ChatFormatting.GRAY));
                }
            });

    public static final DeferredBlock<InstrumentBlock> READOUT_SCREEN = instrument("readout_screen",
            InstrumentType.SCREEN);
    public static final DeferredBlock<InstrumentBlock> ANALOGUE_GAUGE = instrument("analogue_gauge",
            InstrumentType.GAUGE);
    public static final DeferredBlock<InstrumentBlock> LEVEL_METER = instrument("level_meter", InstrumentType.METER);
    public static final DeferredBlock<InstrumentBlock> WARNING_LIGHT = instrument("warning_light",
            InstrumentType.LAMP);
    public static final DeferredBlock<InstrumentBlock> ANNUNCIATOR_PANEL = instrument("annunciator_panel",
            InstrumentType.ANNUNCIATOR);

    public static final DeferredBlock<InstrumentBlock> LID_MONITOR = instrument("lid_monitor",
            InstrumentType.LID_MONITOR);

    public static final List<DeferredBlock<InstrumentBlock>> INSTRUMENTS = List.of(READOUT_SCREEN, ANALOGUE_GAUGE,
            LEVEL_METER, WARNING_LIGHT, ANNUNCIATOR_PANEL, LID_MONITOR);

    public static final List<DeferredItem<InstrumentItem>> INSTRUMENT_ITEMS = INSTRUMENTS.stream()
            .map(block -> SplittheAtom.ITEMS.registerItem(block.getId().getPath(),
                    properties -> new InstrumentItem(block.get(), properties)))
            .toList();

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SystemLinkBlockEntity>> SYSTEM_LINK_ENTITY =
            SplittheAtom.BLOCK_ENTITIES.register("system_link", () -> BlockEntityType.Builder
                    .<SystemLinkBlockEntity>of((pos, state) -> new SystemLinkBlockEntity(
                            Instruments.SYSTEM_LINK_ENTITY.get(), pos, state), SYSTEM_LINK.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InstrumentBlockEntity>> INSTRUMENT_ENTITY =
            SplittheAtom.BLOCK_ENTITIES.register("instrument", () -> BlockEntityType.Builder
                    .<InstrumentBlockEntity>of((pos, state) -> new InstrumentBlockEntity(
                            Instruments.INSTRUMENT_ENTITY.get(), pos, state),
                            INSTRUMENTS.stream().map(DeferredBlock::get).toArray(InstrumentBlock[]::new))
                    .build(null));

    private Instruments() {
    }

    public static void init() {
    }

    public static void addToTab(CreativeModeTab.Output output) {
        output.accept(SYSTEM_LINK_ITEM.get());
        INSTRUMENT_ITEMS.forEach(item -> output.accept(item.get()));
    }

    private static DeferredBlock<InstrumentBlock> instrument(String name, InstrumentType type) {
        return SplittheAtom.BLOCKS.register(name, () -> new InstrumentBlock(type, properties()
                .lightLevel(state -> state.getValue(InstrumentBlock.LIT) ? 9 : 0)
                .sound(type == InstrumentType.LAMP ? SoundType.LANTERN : SoundType.COPPER)));
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE)
                .mapColor(MapColor.COLOR_GRAY)
                .strength(1.5F, 4.0F)
                .sound(SoundType.COPPER)
                .noOcclusion()
                .isValidSpawn(Blocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false);
    }
}
