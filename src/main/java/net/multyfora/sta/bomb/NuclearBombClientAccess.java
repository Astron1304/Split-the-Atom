package net.multyfora.sta.bomb;

import net.minecraft.core.BlockPos;
import net.neoforged.fml.loading.FMLEnvironment;

final class NuclearBombClientAccess {

    private NuclearBombClientAccess() {
    }

    static boolean holding(BlockPos master) {
        return FMLEnvironment.dist.isClient() && NuclearBombClient.holding(master);
    }

    static void startHolding(BlockPos master) {
        if (FMLEnvironment.dist.isClient()) {
            NuclearBombClient.startHolding(master);
        }
    }
}
