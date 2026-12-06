package net.multyfora.sta.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;

@Mixin(value = StateDefinition.Builder.class, remap = false)
public interface StateDefinitionBuilderAccessor {

    @Accessor("properties")
    Map<String, Property<?>> sta$properties();
}
