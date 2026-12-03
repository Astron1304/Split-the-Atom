package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;

import net.minecraft.world.level.block.entity.BlockEntity;

@Mixin(value = AbstractBlockEntityVisual.class, remap = false)
public interface BlockEntityVisualAccessor {

    @Accessor("blockEntity")
    BlockEntity sta$blockEntity();
}
