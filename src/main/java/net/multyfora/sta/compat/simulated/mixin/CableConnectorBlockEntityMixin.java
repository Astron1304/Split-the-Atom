package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;

import net.multyfora.sta.cable.CableConnectorBlockEntity;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

@Mixin(value = CableConnectorBlockEntity.class, remap = false)
public abstract class CableConnectorBlockEntityMixin implements RopeStrandHolderBlockEntity {

    @Override
    public RopeStrandHolderBehavior getBehavior() {
        return SteelCableLinks.holder((SmartBlockEntity) (Object) this);
    }

    @Override
    public Vec3 getAttachmentPoint(BlockPos pos, BlockState state) {
        return SteelCableLinks.attachment(pos, state);
    }
}
