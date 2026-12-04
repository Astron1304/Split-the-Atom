package net.multyfora.sta.compat.simulated;

import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;

import net.multyfora.sta.nuke.Emp;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;

public final class SimulatedEmp {

    private static final boolean LOADED = ModList.get().isLoaded("simulated");

    private SimulatedEmp() {
    }

    public static boolean accepts(BlockEntity be) {
        return LOADED && Bridge.accepts(be);
    }

    public static void save(Emp.Pulse pulse) {
        if (LOADED) {
            Bridge.save(pulse);
        }
    }

    public static void disturb(ServerLevel level, Emp.Pulse pulse, double fade, RandomSource random) {
        if (LOADED) {
            Bridge.disturb(pulse, fade, random);
        }
    }

    public static void restore(ServerLevel level, Emp.Pulse pulse) {
        if (LOADED) {
            Bridge.restore(pulse);
        }
    }

    private static final class Bridge {

        static boolean accepts(BlockEntity be) {
            return be instanceof ThrottleLeverBlockEntity || be instanceof LinkedTypewriterBlockEntity;
        }

        static void save(Emp.Pulse pulse) {
            for (BlockEntity be : pulse.devices) {
                if (be instanceof ThrottleLeverBlockEntity lever) {
                    pulse.saved.put(lever.getBlockPos(), signal(lever, lever.getState()));
                }
            }
        }

        private static int signal(ThrottleLeverBlockEntity lever, int state) {
            return lever.getBlockState().getValue(ThrottleLeverBlock.INVERTED) ? 15 - state : state;
        }

        static void disturb(Emp.Pulse pulse, double fade, RandomSource random) {
            for (BlockEntity be : pulse.devices) {
                if (be.isRemoved()) {
                    continue;
                }
                if (be instanceof ThrottleLeverBlockEntity lever && random.nextDouble() < 0.12D * fade) {
                    lever.setSignal(random.nextInt(16));
                } else if (be instanceof LinkedTypewriterBlockEntity typewriter && typewriter.isInUse()
                        && random.nextDouble() < 0.01D * fade) {
                    typewriter.disconnectUser();
                }
            }
        }

        static void restore(Emp.Pulse pulse) {
            for (BlockEntity be : pulse.devices) {
                if (!be.isRemoved() && be instanceof ThrottleLeverBlockEntity lever) {
                    Integer signal = pulse.saved.get(lever.getBlockPos());
                    if (signal != null) {
                        lever.setSignal(signal);
                    }
                }
            }
        }
    }
}
