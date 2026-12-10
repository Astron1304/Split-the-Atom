package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import com.mojang.math.Axis;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllPartialModels;

import net.multyfora.ruminate.Hint;
import net.multyfora.ruminate.Hints;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbinePart;
import net.multyfora.sta.turbine.TurbinePartBlock;
import net.multyfora.sta.turbine.TurbinePieces;
import net.multyfora.sta.turbine.TurbineRotorBlockEntity;
import net.multyfora.sta.turbine.TurbineTuning;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class HologramBlading {

    private static final int NEXT_COLOR = 0xC4D6E6;
    private static final int NEEDED_COLOR = 0xF2B84B;
    private static final int READY_COLOR = 0x8FE38A;
    private static final double LABEL_GAP = 0.4D;
    private static final int MAX_OBSTRUCTIONS = 24;

    private record Piece(BlockPos pos, TurbinePart part, Direction facing) {
    }

    private HologramBlading() {
    }

    @Nullable
    private static TurbinePart looseBlading(BlockState state, Direction.Axis axis) {
        if (!(state.getBlock() instanceof TurbinePartBlock block) || !block.part().blading()
                || state.getValue(TurbinePartBlock.ASSEMBLED)
                || state.getValue(TurbinePartBlock.FACING).getAxis() != axis) {
            return null;
        }
        return block.part();
    }

    static void line(TurbineRotorBlockEntity blading, Hints hints) {
        Level level = hints.level();
        BlockPos from = blading.getBlockPos();
        BlockState origin = level.getBlockState(from);
        if (!(origin.getBlock() instanceof TurbinePartBlock) || origin.getValue(TurbinePartBlock.ASSEMBLED)) {
            return;
        }
        Direction.Axis axis = origin.getValue(TurbinePartBlock.FACING).getAxis();
        if (looseBlading(origin, axis) == null) {
            return;
        }
        Direction positive = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        BlockPos start = from;
        while (looseBlading(level.getBlockState(start.relative(positive.getOpposite())), axis) != null) {
            start = start.relative(positive.getOpposite());
        }
        if (!hints.claim(start.asLong() * 3 + axis.ordinal())) {
            return;
        }
        List<Piece> pieces = new ArrayList<>();
        BlockPos at = start;
        TurbinePart part;
        while ((part = looseBlading(level.getBlockState(at), axis)) != null && pieces.size() <= 64) {
            pieces.add(new Piece(at, part, level.getBlockState(at).getValue(TurbinePartBlock.FACING)));
            at = at.relative(positive);
        }

        Direction flow = majorityFlow(pieces, positive);
        if (flow != positive) {
            pieces = new ArrayList<>(pieces.reversed());
        }
        boolean trouble = false;

        for (Piece piece : pieces) {
            if (piece.facing() != flow) {
                trouble = true;
                hints.add(alert("flip", piece.pos(), piece.part(), flow,
                        Component.translatable("sta.hologram.flip"),
                        Component.translatable("sta.hologram.flip_hint", AllItems.WRENCH.get().getDescription()))
                        .arrows(flow));
            }
        }

        boolean seenLp = false;
        boolean hpLabelled = false;
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece.part().highPressure() && seenLp) {
                trouble = true;
                hints.add(alert("order", piece.pos(), piece.part(), flow,
                        hpLabelled ? null : Component.translatable("sta.hologram.hp_first"),
                        block(piece.part()).getName()));
                hpLabelled = true;
            }
            seenLp |= !piece.part().highPressure();
            if (!piece.part().vanes()) {
                continue;
            }
            TurbinePart rotor = piece.part() == TurbinePart.HP_VANES ? TurbinePart.HP_ROTOR : TurbinePart.LP_ROTOR;
            Piece next = i + 1 < pieces.size() ? pieces.get(i + 1) : null;
            if (next == null) {
                trouble = true;
                BlockPos cell = piece.pos().relative(flow);
                hints.add(ghost(hints, "rotor", cell, rotor, flow, NEEDED_COLOR,
                        Component.translatable("sta.hologram.needs_rotor")));
            } else if (next.part() != rotor) {
                trouble = true;
                hints.add(alert("rotor", next.pos(), next.part(), flow,
                        Component.translatable("sta.hologram.needs_rotor"), block(rotor).getName()));
            }
        }
        if (trouble) {
            return;
        }

        Piece last = pieces.getLast();
        BlockPos end = last.pos().relative(flow);
        TurbinePart wanted = heldBlading(hints.heldItem());
        if (wanted == null) {
            wanted = last.part().highPressure() ? TurbinePart.HP_VANES : TurbinePart.LP_VANES;
        }
        if (pieces.size() < TurbineTuning.MAX_BLADING && clear(level, end)
                && !(wanted.highPressure() && !last.part().highPressure())) {
            hints.add(ghost(hints, "next", end, wanted, flow, NEXT_COLOR,
                    Component.translatable("sta.hologram.next_stage")));
        }

        List<TurbinePart> parts = new ArrayList<>();
        parts.add(TurbinePart.STEAM_CHEST);
        pieces.forEach(piece -> parts.add(piece.part()));
        parts.add(TurbinePart.EXHAUST_HOOD);
        TurbineLayout layout = new TurbineLayout(pieces.getFirst().pos().relative(flow.getOpposite()), flow, parts);
        AABB envelope = new AABB(layout.chest()).minmax(new AABB(layout.hood()));

        if (pieces.size() > TurbineTuning.MAX_BLADING) {
            hints.add(envelope(layout, envelope, Hint.ALERT, Component.translatable("sta.hologram.too_long"),
                    Component.translatable("sta.hologram.too_long_hint", TurbineTuning.MAX_BLADING)).alert());
            return;
        }

        List<BlockPos> needed = new ArrayList<>();
        needed.add(layout.chest());
        needed.add(layout.hood());
        for (TurbineLayout.CasingCell cell : layout.casingCells()) {
            needed.add(cell.pos());
            envelope = envelope.minmax(new AABB(cell.pos()));
        }
        needed.add(layout.inletPort());
        needed.add(layout.exhaustPort());
        int obstructions = 0;
        for (BlockPos cell : needed) {
            if (clear(level, cell)) {
                continue;
            }
            Hint.Builder way = Hint.box(cell).id("way").blocked();
            if (obstructions == 0) {
                way.label(Component.translatable("sta.hologram.in_the_way"), level.getBlockState(cell).getBlock().getName());
            }
            hints.add(way);
            if (++obstructions >= MAX_OBSTRUCTIONS) {
                break;
            }
        }
        if (obstructions == 0) {
            hints.add(envelope(layout, envelope, READY_COLOR, Component.translatable("sta.hologram.ready"),
                    Component.translatable("sta.hologram.casing_count", layout.blading(),
                            SplittheAtom.STEEL_CASING_ITEM.get().getDescription())));
        }
    }

    private static Direction majorityFlow(List<Piece> pieces, Direction positive) {
        int votes = 0;
        Direction firstRotor = null;
        for (Piece piece : pieces) {
            votes += piece.facing() == positive ? 1 : -1;
            if (firstRotor == null && piece.part().rotor()) {
                firstRotor = piece.facing();
            }
        }
        if (votes != 0) {
            return votes > 0 ? positive : positive.getOpposite();
        }
        return firstRotor != null ? firstRotor : pieces.getFirst().facing();
    }

    @Nullable
    private static TurbinePart heldBlading(ItemStack held) {
        if (held.getItem() instanceof BlockItem item && item.getBlock() instanceof TurbinePartBlock block
                && block.part().blading()) {
            return block.part();
        }
        return null;
    }

    private static boolean clear(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private static Block block(TurbinePart part) {
        return switch (part) {
            case HP_VANES -> SplittheAtom.TURBINE_HP_VANES.get();
            case LP_VANES -> SplittheAtom.TURBINE_LP_VANES.get();
            case LP_ROTOR -> SplittheAtom.TURBINE_LP_STAGE.get();
            default -> SplittheAtom.TURBINE_HP_STAGE.get();
        };
    }

    private static AABB disc(BlockPos pos, TurbinePart part, Direction flow) {
        int radius = part.bladeRadius();
        Direction across = flow.getClockWise();
        return new AABB(pos).expandTowards(Vec3.atLowerCornerOf(across.getNormal()).scale(radius))
                .expandTowards(Vec3.atLowerCornerOf(across.getNormal()).scale(-radius))
                .inflate(0.0D, radius, 0.0D);
    }

    private static Hint.Builder ghost(Hints hints, String id, BlockPos pos, TurbinePart part, Direction flow,
            int color, Component title) {
        Block block = block(part);
        Quaternionf facing = TurbinePieces.facing(flow);
        PartialModel wheel = switch (part) {
            case HP_VANES -> TurbinePieces.HP_STATOR;
            case LP_VANES -> TurbinePieces.LP_STATOR;
            case LP_ROTOR -> TurbinePieces.LP_ROTOR;
            default -> TurbinePieces.HP_ROTOR;
        };
        boolean blocked = !clear(hints.level(), pos);
        return Hint.ghost(pos, block.defaultBlockState().setValue(TurbinePartBlock.FACING, flow))
                .id(id)
                .box(disc(pos, part, flow))
                .frame(TurbineFrames.disc(pos, part, flow))
                .color(color)
                .label(title, block.getName())
                .labelAbove(LABEL_GAP)
                .part(AllPartialModels.SHAFT::get, new Quaternionf(facing).mul(Axis.XP.rotationDegrees(90.0F)))
                .part(wheel::get, facing)
                .arrows(flow)
                .blocked(blocked);
    }

    private static Hint.Builder alert(String id, BlockPos pos, TurbinePart part, Direction flow,
            @Nullable Component title, Component detail) {
        Hint.Builder hint = Hint.box(disc(pos, part, flow))
                .id(id)
                .at(pos)
                .frame(TurbineFrames.disc(pos, part, flow))
                .color(Hint.ALERT)
                .labelAbove(LABEL_GAP)
                .alert();
        return title == null ? hint : hint.label(title, detail);
    }

    private static Hint.Builder envelope(TurbineLayout layout, AABB box, int color, Component title,
            Component detail) {
        Vec3 chest = Vec3.atCenterOf(layout.chest());
        return Hint.outline(TurbineFrames.casing(layout))
                .id("envelope")
                .at(layout.chest())
                .box(box)
                .color(color)
                .label(title, detail)
                .labelAt(new Vec3(chest.x, box.maxY + 0.6D, chest.z));
    }
}
