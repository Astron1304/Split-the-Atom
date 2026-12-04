package net.multyfora.sta.bomb;

import java.util.ArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.multyfora.sta.SplittheAtom;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

public final class BombChunkLoading {

    private static final TicketController TICKETS = new TicketController(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "bomb_fuse"), BombChunkLoading::validate);

    private BombChunkLoading() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(RegisterTicketControllersEvent.class, event -> event.register(TICKETS));
    }

    static void hold(ServerLevel level, BlockPos owner, boolean add) {
        TICKETS.forceChunk(level, owner, owner.getX() >> 4, owner.getZ() >> 4, add, true);
    }

    private static void validate(ServerLevel level, TicketHelper tickets) {
        for (BlockPos owner : new ArrayList<>(tickets.getBlockTickets().keySet())) {
            if (!(level.getBlockEntity(owner) instanceof NuclearBombBlockEntity bomb) || !bomb.counting()) {
                tickets.removeAllTickets(owner);
            }
        }
    }
}
