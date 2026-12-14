package net.multyfora.sta.mixin;

import java.util.List;
import java.util.function.Predicate;

import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(value = MultiPartBakedModel.class, remap = false)
public interface MultiPartBakedModelAccessor {

    @Accessor("selectors")
    List<Pair<Predicate<BlockState>, BakedModel>> sta$selectors();
}
