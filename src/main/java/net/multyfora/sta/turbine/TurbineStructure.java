package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class TurbineStructure {

    public record Survey(@Nullable TurbineLayout layout, @Nullable Component problem, @Nullable BlockPos at) {

        static Survey failed(String key, @Nullable BlockPos at, Object... args) {
            return new Survey(null, Component.translatable("sta.turbine." + key, args), at);
        }
    }

    private TurbineStructure() {
    }

    @Nullable
    private static TurbinePart bladingOf(BlockState state, Direction flow) {
        if (!(state.getBlock() instanceof TurbinePartBlock part) || !part.part().blading()
                || state.getValue(TurbinePartBlock.ASSEMBLED) || state.getValue(TurbinePartBlock.FACING) != flow) {
            return null;
        }
        return part.part();
    }

    public static Survey survey(Level level, BlockPos pos) {
        BlockState clicked = level.getBlockState(pos);
        if (!(clicked.getBlock() instanceof TurbinePartBlock block) || !block.part().blading()) {
            return Survey.failed("not_blading", pos);
        }
        Direction flow = clicked.getValue(TurbinePartBlock.FACING);

        BlockPos first = pos;
        while (bladingOf(level.getBlockState(first.relative(flow.getOpposite())), flow) != null) {
            first = first.relative(flow.getOpposite());
        }
        List<TurbinePart> blading = new ArrayList<>();
        BlockPos at = first;
        TurbinePart part;
        while ((part = bladingOf(level.getBlockState(at), flow)) != null) {
            blading.add(part);
            at = at.relative(flow);
            if (blading.size() > TurbineTuning.MAX_BLADING) {
                return Survey.failed("too_long", at, TurbineTuning.MAX_BLADING);
            }
        }
        BlockState beyond = level.getBlockState(at);
        if (beyond.getBlock() instanceof TurbinePartBlock other && other.part().blading()
                && !beyond.getValue(TurbinePartBlock.ASSEMBLED)) {
            return Survey.failed("facing_mismatch", at);
        }

        boolean seenLp = false;
        boolean anyRotor = false;
        for (int i = 0; i < blading.size(); i++) {
            TurbinePart p = blading.get(i);
            BlockPos where = first.relative(flow, i);
            if (p.highPressure() && seenLp) {
                return Survey.failed("hp_after_lp", where);
            }
            seenLp |= !p.highPressure();
            anyRotor |= p.rotor();
            if (p.vanes()) {
                TurbinePart next = i + 1 < blading.size() ? blading.get(i + 1) : null;
                if (next == null || !next.rotor() || next.vanesFor() != p) {
                    return Survey.failed("vanes_without_rotor", where);
                }
            }
        }
        if (!anyRotor) {
            return Survey.failed("no_rotor", first);
        }

        List<TurbinePart> parts = new ArrayList<>();
        parts.add(TurbinePart.STEAM_CHEST);
        parts.addAll(blading);
        parts.add(TurbinePart.EXHAUST_HOOD);
        TurbineLayout layout = new TurbineLayout(first.relative(flow.getOpposite()), flow, parts);

        for (BlockPos end : new BlockPos[] { layout.chest(), layout.hood() }) {
            if (!isClear(level, end)) {
                return Survey.failed("end_obstructed", end, level.getBlockState(end).getBlock().getName());
            }
        }
        for (TurbineLayout.CasingCell cell : layout.casingCells()) {
            if (!isClear(level, cell.pos())) {
                return Survey.failed("casing_obstructed", cell.pos(), level.getBlockState(cell.pos()).getBlock().getName());
            }
        }
        for (BlockPos port : new BlockPos[] { layout.inletPort(), layout.exhaustPort() }) {
            if (!isClear(level, port)) {
                return Survey.failed("port_obstructed", port, level.getBlockState(port).getBlock().getName());
            }
        }
        return new Survey(layout, null, null);
    }

    private static boolean isClear(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    public static Survey encase(Level level, BlockPos pos, ItemStack casing, boolean free) {
        Survey survey = survey(level, pos);
        TurbineLayout layout = survey.layout();
        if (layout == null) {
            return survey;
        }
        int needed = layout.blading();
        if (!free && casing.getCount() < needed) {
            return Survey.failed("not_enough_casing", pos, needed);
        }
        if (!free) {
            casing.shrink(needed);
        }
        assemble(level, layout, free ? 0 : needed);
        return survey;
    }

    public static void assemble(Level level, TurbineLayout layout, int casingUsed) {
        Direction flow = layout.flow();
        level.setBlock(layout.chest(), SplittheAtom.TURBINE_STEAM_CHEST.get().defaultBlockState()
                .setValue(TurbinePartBlock.FACING, flow).setValue(TurbinePartBlock.ASSEMBLED, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(layout.chest()) instanceof TurbineSteamChestBlockEntity chest) {
            chest.takeLayout(layout, casingUsed);
        }
        for (TurbineLayout.CasingCell cell : layout.casingCells()) {
            level.setBlock(cell.pos(), SplittheAtom.TURBINE_CASING.get().defaultBlockState()
                    .setValue(TurbineCasingBlock.FACING, cell.towardAxis()), Block.UPDATE_ALL);
        }
        level.setBlock(layout.hood(), SplittheAtom.TURBINE_EXHAUST_HOOD.get().defaultBlockState()
                .setValue(TurbinePartBlock.FACING, flow).setValue(TurbinePartBlock.ASSEMBLED, true), Block.UPDATE_ALL);
        for (int i = 1; i < layout.length(); i++) {
            BlockPos pos = layout.axial(i);
            BlockState state = level.getBlockState(pos);
            if (!state.getValue(TurbinePartBlock.ASSEMBLED)) {
                level.setBlock(pos, state.setValue(TurbinePartBlock.ASSEMBLED, true), Block.UPDATE_ALL);
            }
            if (level.getBlockEntity(pos) instanceof TurbineComponent component) {
                component.joinTurbine(layout.chest());
            }
        }
        placePort(level, layout.inletPort(), SplittheAtom.TURBINE_STEAM_INLET.get().defaultBlockState()
                .setValue(TurbinePortBlock.FACING, flow.getClockWise()), layout);
        placePort(level, layout.exhaustPort(), SplittheAtom.TURBINE_STEAM_EXHAUST.get().defaultBlockState(), layout);
        level.playSound(null, layout.chest(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 0.7F);
    }

    private static void placePort(Level level, BlockPos pos, BlockState state, TurbineLayout layout) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof TurbinePortBlockEntity port) {
            port.joinTurbine(layout.chest());
        }
    }

    public static void disassemble(Level level, TurbineLayout layout, int ventedSteam, int casingUsed) {
        for (TurbineLayout.CasingCell cell : layout.casingCells()) {
            if (level.getBlockState(cell.pos()).getBlock() instanceof TurbineCasingBlock) {
                level.setBlock(cell.pos(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (BlockPos port : new BlockPos[] { layout.inletPort(), layout.exhaustPort() }) {
            if (level.getBlockState(port).getBlock() instanceof TurbinePortBlock) {
                level.setBlock(port, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (int i = 1; i < layout.length() - 1; i++) {
            BlockPos pos = layout.axial(i);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TurbinePartBlock && state.getValue(TurbinePartBlock.ASSEMBLED)) {
                if (level.getBlockEntity(pos) instanceof TurbineComponent component) {
                    component.leaveTurbine();
                }
                level.setBlock(pos, state.setValue(TurbinePartBlock.ASSEMBLED, false), Block.UPDATE_ALL);
            }
        }
        for (BlockPos end : new BlockPos[] { layout.hood(), layout.chest() }) {
            BlockState state = level.getBlockState(end);
            if (state.getBlock() instanceof TurbineSteamChestBlock || state.getBlock() instanceof TurbineExhaustHoodBlock) {
                level.setBlock(end, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos middle = layout.axial(layout.length() / 2);
        if (casingUsed > 0) {
            Block.popResource(level, middle, new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), casingUsed));
        }
        if (ventedSteam > 0 && level instanceof ServerLevel server) {
            int puffs = Math.min(64, 8 + ventedSteam / 50);
            server.sendParticles(StaParticles.STEAM.get(), middle.getX() + 0.5D, middle.getY() + 0.5D,
                    middle.getZ() + 0.5D, puffs, 2.0D, 1.5D, 2.0D, 0.05D);
            level.playSound(null, middle, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }

    @Nullable
    public static BlockPos controllerOf(Level level, BlockPos pos) {
        BlockPos at = pos;
        for (int step = 0; step < 8; step++) {
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof TurbineCasingBlock) {
                at = at.relative(state.getValue(TurbineCasingBlock.FACING));
                continue;
            }
            return level.getBlockEntity(at) instanceof TurbineComponent component ? component.controllerPos() : null;
        }
        return null;
    }

    public static void breakUp(Level level, @Nullable BlockPos controller) {
        if (controller == null || level.isClientSide() || !level.isLoaded(controller)) {
            return;
        }
        if (level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest) {
            chest.disassemble();
        }
    }
}
