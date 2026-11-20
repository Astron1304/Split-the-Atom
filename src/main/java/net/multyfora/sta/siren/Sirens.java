package net.multyfora.sta.siren;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Sirens {

    public static final DeferredBlock<SirenBlock> SIREN = SplittheAtom.BLOCKS.register("civil_defense_siren",
            () -> new SirenBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.COPPER)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    public static final DeferredBlock<SirenPoleBlock> POLE = SplittheAtom.BLOCKS.register("siren_pole",
            () -> new SirenPoleBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_LOG)
                    .mapColor(MapColor.TERRACOTTA_BLACK)
                    .strength(2.0F, 3.0F)
                    .noOcclusion()
                    .isValidSpawn(Blocks::never)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    public static final DeferredItem<BlockItem> SIREN_ITEM = SplittheAtom.ITEMS.registerSimpleBlockItem(SIREN);
    public static final DeferredItem<BlockItem> POLE_ITEM = SplittheAtom.ITEMS.registerSimpleBlockItem(POLE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SirenBlockEntity>> SIREN_ENTITY =
            SplittheAtom.BLOCK_ENTITIES.register("civil_defense_siren", () -> BlockEntityType.Builder
                    .<SirenBlockEntity>of((pos, state) -> new SirenBlockEntity(Sirens.SIREN_ENTITY.get(), pos, state),
                            SIREN.get())
                    .build(null));

    private Sirens() {
    }

    public static void init() {
    }

    public static void addToTab(CreativeModeTab.Output output) {
        output.accept(SIREN_ITEM.get());
        output.accept(POLE_ITEM.get());
    }
}
