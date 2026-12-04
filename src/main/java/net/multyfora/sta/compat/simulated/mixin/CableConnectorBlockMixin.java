package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;

import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;

import net.multyfora.sta.cable.CableConnectorBlock;
import net.multyfora.sta.cable.CableConnectorBlockEntity;

@Mixin(value = CableConnectorBlock.class, remap = false)
public abstract class CableConnectorBlockMixin implements RopeHolderBlock<CableConnectorBlockEntity> {
}
