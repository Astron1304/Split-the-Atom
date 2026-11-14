package net.multyfora.sta.bomb;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class NuclearBombClient {

    private NuclearBombClient() {
    }

    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(new IClientBlockExtensions() {

            @Override
            public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
                return true;
            }
        }, SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), SplittheAtom.NUCLEAR_BOMB_LARGE.get(),
                SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM.get(), SplittheAtom.NUCLEAR_BOMB_STAND_LARGE.get(),
                SplittheAtom.NUCLEAR_BOMB_PART.get());
    }
}
