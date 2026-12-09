package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import com.mojang.math.Axis;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllPartialModels;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbinePart;
import net.multyfora.sta.turbine.TurbinePartBlock;
import net.multyfora.sta.turbine.TurbinePieces;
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

    static final int NEXT_COLOR = 0xC4D6E6;
    static final int NEEDED_COLOR = 0xF2B84B;
    static final int ALERT_COLOR = 0xFF6B5E;
    static final int READY_COLOR = 0x8FE38A;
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

    static void line(Level level, BlockPos from, ItemStack held, Set<Long> done, List<Hologram> out) {
        BlockState origin = level.getBlockState(from);
        if (!(origin.getBlock() instanceof TurbinePartBlock)) {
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
        if (!done.add(start.asLong() * 3 + axis.ordinal())) {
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
        String id = "blading@" + start.asLong() + ":" + axis.getName() + ":";
        boolean trouble = false;

        for (Piece piece : pieces) {
            if (piece.facing() != flow) {
                trouble = true;
                out.add(alert(id + "flip@" + piece.pos().asLong(), piece.pos(), piece.part(), flow,
                        Component.translatable("sta.hologram.flip"),
                        Component.translatable("sta.hologram.flip_hint", AllItems.WRENCH.get().getDescription()),
                        true));
            }
        }

        boolean seenLp = false;
        boolean hpLabelled = false;
        for (int i = 0; i < pieces.size(); i++) {
            Piece piece = pieces.get(i);
            if (piece.part().highPressure() && seenLp) {
                trouble = true;
                out.add(alert(id + "order@" + piece.pos().asLong(), piece.pos(), piece.part(), flow,
                        hpLabelled ? null : Component.translatable("sta.hologram.hp_first"),
                        hpLabelled ? null : block(piece.part()).getName(), false));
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
                out.add(ghost(level, id + "rotor@" + cell.asLong(), cell, rotor, flow, NEEDED_COLOR,
                        Component.translatable("sta.hologram.needs_rotor")));
            } else if (next.part() != rotor) {
                trouble = true;
                out.add(alert(id + "rotor@" + next.pos().asLong(), next.pos(), next.part(), flow,
                        Component.translatable("sta.hologram.needs_rotor"), block(rotor).getName(), false));
            }
        }
        if (trouble) {
            return;
        }

        Piece last = pieces.getLast();
        BlockPos end = last.pos().relative(flow);
        TurbinePart wanted = heldBlading(held);
        if (wanted == null) {
            wanted = last.part().highPressure() ? TurbinePart.HP_VANES : TurbinePart.LP_VANES;
        }
        if (pieces.size() < TurbineTuning.MAX_BLADING && clear(level, end)
                && !(wanted.highPressure() && !last.part().highPressure())) {
            out.add(ghost(level, id + "next@" + end.asLong(), end, wanted, flow, NEXT_COLOR,
                    Component.translatable("sta.hologram.next_stage")));
        }

        List<TurbinePart> parts = new ArrayList<>();
        parts.add(TurbinePart.STEAM_CHEST);
        pieces.forEach(piece -> parts.add(piece.part()));
        parts.add(TurbinePart.EXHAUST_HOOD);
        TurbineLayout layout = new TurbineLayout(pieces.getFirst().pos().relative(flow.getOpposite()), flow, parts);
        AABB envelope = new AABB(layout.chest()).minmax(new AABB(layout.hood()));

        if (pieces.size() > TurbineTuning.MAX_BLADING) {
            out.add(envelope(id, layout, envelope, ALERT_COLOR, Component.translatable("sta.hologram.too_long"),
                    Component.translatable("sta.hologram.too_long_hint", TurbineTuning.MAX_BLADING), true));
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
            BlockState there = level.getBlockState(cell);
            boolean first = obstructions == 0;
            out.add(new Hologram(id + "way@" + cell.asLong(), cell, new AABB(cell),
                    HologramFrame.box(new AABB(cell).inflate(1.0D / 32.0D), true), ALERT_COLOR,
                    first ? Component.translatable("sta.hologram.in_the_way") : null,
                    first ? there.getBlock().getName() : null, null, List.of(), flow, false,
                    new Vec3(0.0D, 0.72D, 0.0D), 0.0F, true, false));
            if (++obstructions >= MAX_OBSTRUCTIONS) {
                break;
            }
        }
        if (obstructions == 0) {
            out.add(envelope(id, layout, envelope, READY_COLOR, Component.translatable("sta.hologram.ready"),
                    Component.translatable("sta.hologram.casing_count", layout.blading(),
                            SplittheAtom.STEEL_CASING_ITEM.get().getDescription()),
                    false));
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

    private static Vec3 above(TurbinePart part) {
        return new Vec3(0.0D, part.bladeRadius() + 0.9D, 0.0D);
    }

    private static Hologram ghost(Level level, String id, BlockPos pos, TurbinePart part, Direction flow, int color,
            Component title) {
        Block block = block(part);
        BlockState state = block.defaultBlockState().setValue(TurbinePartBlock.FACING, flow);
        Quaternionf facing = TurbinePieces.facing(flow);
        PartialModel wheel = switch (part) {
            case HP_VANES -> TurbinePieces.HP_STATOR;
            case LP_VANES -> TurbinePieces.LP_STATOR;
            case LP_ROTOR -> TurbinePieces.LP_ROTOR;
            default -> TurbinePieces.HP_ROTOR;
        };
        List<Hologram.Part> parts = List.of(
                new Hologram.Part(AllPartialModels.SHAFT, new Quaternionf(facing).mul(Axis.XP.rotationDegrees(90.0F))),
                new Hologram.Part(wheel, new Quaternionf(facing)));
        boolean blocked = !clear(level, pos);
        return new Hologram(id, pos, disc(pos, part, flow), HologramFrame.disc(pos, part, flow),
                blocked ? ALERT_COLOR : color, title, block.getName(),
                blocked ? null : state, parts, flow, !blocked, above(part), 0.0F, blocked, false);
    }

    private static Hologram alert(String id, BlockPos pos, TurbinePart part, Direction flow,
            @Nullable Component title, @Nullable Component detail, boolean arrows) {
        return new Hologram(id, pos, disc(pos, part, flow), HologramFrame.disc(pos, part, flow), ALERT_COLOR, title,
                detail, null, List.of(), flow, arrows, above(part), 0.0F, true, false);
    }

    private static Vec3 centreOfChest(TurbineLayout layout, AABB box) {
        Vec3 chest = Vec3.atCenterOf(layout.chest());
        Vec3 top = new Vec3(chest.x, box.maxY + 0.6D, chest.z);
        return top.subtract(box.getCenter());
    }

    private static Hologram envelope(String id, TurbineLayout layout, AABB box, int color, Component title,
            Component detail, boolean alert) {
        return new Hologram(id + "envelope", layout.chest(), box, HologramFrame.casing(layout), color, title, detail,
                null, List.of(), layout.flow(), false, centreOfChest(layout, box), 0.0F, alert, false);
    }
}
