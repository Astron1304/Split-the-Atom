package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;

import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.SteamSink;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.pipe.SteamVents;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class TurbinePorts {

    public enum Status {
        CONNECTED, NO_PIPE, NOTHING_ON_PIPE, VENTING
    }

    @Nullable
    private ReinforcedTankBlockEntity supplyVessel;
    @Nullable
    private SteamSink exhaustSink;
    private Status inletStatus = Status.NO_PIPE;
    private Status exhaustStatus = Status.NO_PIPE;
    private List<SteamVents.Mouth> exhaustVents = List.of();
    private int cooldown;

    public void tick(Level level, TurbineLayout layout) {
        if (cooldown-- > 0 && valid()) {
            return;
        }
        cooldown = TurbineTuning.PORT_SCAN_INTERVAL;
        refresh(level, layout);
    }

    public void refresh(Level level, TurbineLayout layout) {
        supplyVessel = null;
        exhaustSink = null;
        exhaustVents = List.of();

        BlockPos inlet = layout.inletPort();
        Direction up = TurbinePortBlock.Role.INLET.opening();
        inletStatus = opensOnto(level, inlet, up) ? Status.NOTHING_ON_PIPE : Status.NO_PIPE;
        if (inletStatus != Status.NO_PIPE) {
            BlockPos outer = inlet.relative(up);
            supplyVessel = level.getBlockEntity(outer) instanceof ReinforcedTankBlockEntity tank ? tank.vessel()
                    : PipePressure.nearestVessel(level, outer, TurbineTuning.PORT_SCAN_BUDGET, false);
            if (supplyVessel != null) {
                inletStatus = Status.CONNECTED;
            }
        }

        BlockPos exhaust = layout.exhaustPort();
        Direction down = TurbinePortBlock.Role.EXHAUST.opening();
        exhaustStatus = opensOnto(level, exhaust, down) ? Status.NOTHING_ON_PIPE : Status.NO_PIPE;
        if (exhaustStatus != Status.NO_PIPE) {
            BlockPos outer = exhaust.relative(down);
            SteamSink direct = PipePressure.sinkAt(level, outer);
            exhaustSink = direct != null ? direct
                    : PipePressure.nearestSink(level, outer, TurbineTuning.PORT_SCAN_BUDGET, false);
            if (exhaustSink != null) {
                exhaustStatus = Status.CONNECTED;
            }
        }
        if (exhaustSink == null && level instanceof ServerLevel server) {
            List<SteamVents.Mouth> vents = new ArrayList<>();
            if (exhaustStatus == Status.NO_PIPE) {
                if (SteamVents.opensToAir(server, exhaust, down)) {
                    vents.add(new SteamVents.Mouth(exhaust, down, 0.0D, true));
                }
            } else {
                SteamVents.walk(server, exhaust.relative(down), down, true, vents);
            }
            if (!vents.isEmpty()) {
                exhaustVents = List.copyOf(vents);
                exhaustStatus = Status.VENTING;
            }
        }
    }

    private boolean valid() {
        return (supplyVessel == null || !supplyVessel.isRemoved())
                && (!(exhaustSink instanceof BlockEntity be) || !be.isRemoved());
    }

    public static boolean opensOnto(Level level, BlockPos port, Direction opening) {
        BlockPos outer = port.relative(opening);
        if (!level.isLoaded(outer)) {
            return false;
        }
        FluidTransportBehaviour pipe = FluidPropagator.getPipe(level, outer);
        if (pipe != null) {
            return pipe.canHaveFlowToward(level.getBlockState(outer), opening.getOpposite());
        }
        return level.getCapability(Capabilities.FluidHandler.BLOCK, outer, opening.getOpposite()) != null;
    }

    @Nullable
    public TurbineSteamPath.Supply supply(Level level) {
        ReinforcedTankBlockEntity vessel = supplyVessel;
        if (vessel == null || vessel.isRemoved()) {
            return null;
        }
        return new TurbineSteamPath.Supply() {

            @Override
            public double pressure() {
                return vessel.getPressure();
            }

            @Override
            public double temperature() {
                return vessel.getTemperature();
            }

            @Override
            public int draw(int amount) {
                if (amount <= 0) {
                    return 0;
                }
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, vessel.getBlockPos(), null);
                if (handler == null) {
                    return 0;
                }
                return handler.drain(new FluidStack(StaFluids.STEAM.get(), amount), FluidAction.EXECUTE).getAmount();
            }
        };
    }

    @Nullable
    public TurbineSteamPath.Exhaust exhaust() {
        SteamSink sink = exhaustSink;
        if (sink == null && !exhaustVents.isEmpty()) {
            return new TurbineSteamPath.Exhaust() {

                @Override
                public double pressure() {
                    return HeatTuning.AMBIENT_PRESSURE;
                }

                @Override
                public int accept(int amount) {
                    return Math.max(0, amount);
                }
            };
        }
        if (sink == null || sink instanceof BlockEntity be && be.isRemoved()) {
            return null;
        }
        return new TurbineSteamPath.Exhaust() {

            @Override
            public double pressure() {
                return sink.getPressure();
            }

            @Override
            public int accept(int amount) {
                return sink.receiveSteam(amount);
            }
        };
    }

    public double supplyPressure() {
        return supplyVessel == null ? HeatTuning.AMBIENT_PRESSURE : supplyVessel.getPressure();
    }

    public double supplyTemperature() {
        return supplyVessel == null ? HeatTuning.BOILING_POINT : supplyVessel.getTemperature();
    }

    @Nullable
    public SteamSink exhaustSink() {
        return exhaustSink;
    }

    public List<SteamVents.Mouth> exhaustVents() {
        return exhaustVents;
    }

    public Status inletStatus() {
        return inletStatus;
    }

    public Status exhaustStatus() {
        return exhaustStatus;
    }

    public void forget() {
        supplyVessel = null;
        exhaustSink = null;
        exhaustVents = List.of();
        inletStatus = exhaustStatus = Status.NO_PIPE;
        cooldown = 0;
    }
}
