package net.multyfora.sta.model;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import org.apache.commons.lang3.tuple.Pair;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class SharedMultiPartModel extends MultiPartBakedModel {

    private final List<Pair<Predicate<BlockState>, BakedModel>> parts;
    private final Map<BlockState, BitSet> selected = new ConcurrentHashMap<>();

    public SharedMultiPartModel(List<Pair<Predicate<BlockState>, BakedModel>> parts) {
        super(parts);
        this.parts = parts;
    }

    public static boolean shares(Block block) {
        return SplittheAtom.MODID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace());
    }

    @Override
    public BitSet getSelectors(@Nullable BlockState state) {
        if (state == null) {
            return new BitSet();
        }
        return selected.computeIfAbsent(state, this::select);
    }

    private BitSet select(BlockState state) {
        BitSet bits = new BitSet(parts.size());
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).getLeft().test(state)) {
                bits.set(i);
            }
        }
        return bits;
    }
}
