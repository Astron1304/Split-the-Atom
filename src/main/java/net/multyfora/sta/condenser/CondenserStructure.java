package net.multyfora.sta.condenser;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class CondenserStructure {

    public static final int MAX_SIZE = 6;
    private static final int SCAN_LIMIT = 4096;

    public enum Problem {
        NONE, NOT_A_BOX, TOO_BIG;

        public String key() {
            return "condenser_" + name().toLowerCase(Locale.ROOT);
        }
    }

    public record Shape(BlockPos min, int sizeX, int sizeY, int sizeZ, Direction.Axis square) {

        public boolean contains(BlockPos pos) {
            return pos.getX() >= min.getX() && pos.getX() < min.getX() + sizeX && pos.getY() >= min.getY()
                    && pos.getY() < min.getY() + sizeY && pos.getZ() >= min.getZ() && pos.getZ() < min.getZ() + sizeZ;
        }

        public int volume() {
            return sizeX * sizeY * sizeZ;
        }

        public Direction.Axis axis() {
            return sizeX == sizeZ ? square : sizeX > sizeZ ? Direction.Axis.X : Direction.Axis.Z;
        }

        public BlockState stateAt(BlockState state, BlockPos pos) {
            for (Direction direction : Direction.values()) {
                state = state.setValue(CondenserBlock.joined(direction), contains(pos.relative(direction)));
            }
            boolean alongX = axis() == Direction.Axis.X;
            int length = alongX ? sizeX : sizeZ;
            int width = alongX ? sizeZ : sizeX;
            int along = alongX ? pos.getX() - min.getX() : pos.getZ() - min.getZ();
            int across = alongX ? pos.getZ() - min.getZ() : pos.getX() - min.getX();
            int up = pos.getY() - min.getY();
            boolean manway = (along == 0 || along == length - 1) && up == (sizeY - 1) / 2
                    && (across == (width - 1) / 2 || across == width / 2);
            boolean gauge = length >= 3 && along == (length - 1) / 2 && up == 0
                    && (across == 0 || across == width - 1);
            return state.setValue(CondenserBlock.AXIS, axis()).setValue(CondenserBlock.MANWAY, manway)
                    .setValue(CondenserBlock.GAUGE, gauge);
        }
    }

    public record Survey(List<BlockPos> members, Shape shape, Problem problem) {

        public boolean formed() {
            return problem == Problem.NONE;
        }
    }

    private CondenserStructure() {
    }

    public static boolean isCondenser(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CondenserBlock;
    }

    public static Survey survey(BlockGetter level, BlockPos start) {
        List<BlockPos> members = new ArrayList<>();
        if (!isCondenser(level, start)) {
            return new Survey(members, null, Problem.NOT_A_BOX);
        }
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(start.immutable());
        seen.add(start.immutable());
        int minX = start.getX();
        int minY = start.getY();
        int minZ = start.getZ();
        int maxX = minX;
        int maxY = minY;
        int maxZ = minZ;
        while (!frontier.isEmpty() && members.size() < SCAN_LIMIT) {
            BlockPos pos = frontier.removeFirst();
            members.add(pos);
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pos.relative(direction);
                if (isCondenser(level, neighbour) && seen.add(neighbour)) {
                    frontier.addLast(neighbour);
                }
            }
        }
        BlockPos min = new BlockPos(minX, minY, minZ);
        BlockState corner = level.getBlockState(min);
        Direction.Axis square = corner.getBlock() instanceof CondenserBlock ? corner.getValue(CondenserBlock.AXIS)
                : Direction.Axis.X;
        Shape shape = new Shape(min, maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1, square);
        Problem problem = Problem.NONE;
        if (!frontier.isEmpty() || members.size() != shape.volume()) {
            problem = Problem.NOT_A_BOX;
        } else if (shape.sizeX() > MAX_SIZE || shape.sizeY() > MAX_SIZE || shape.sizeZ() > MAX_SIZE) {
            problem = Problem.TOO_BIG;
        }
        return new Survey(members, shape, problem);
    }

    public static void rebuild(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        Survey survey = survey(level, pos);
        Shape formed = survey.formed() ? survey.shape() : null;
        CondenserBlockEntity.Contents held = CondenserBlockEntity.Contents.EMPTY;
        for (BlockPos member : survey.members()) {
            if (level.getBlockEntity(member) instanceof CondenserBlockEntity part) {
                held = held.plus(part.surrender());
            }
        }
        DyeColor color = commonColor(level, survey.members(), pos);
        for (BlockPos member : survey.members()) {
            BlockState state = level.getBlockState(member).setValue(CondenserBlock.COLOR, color);
            BlockState shaped = formed == null
                    ? state.getBlock().defaultBlockState().setValue(CondenserBlock.COLOR, color)
                    : formed.stateAt(state, member);
            if (shaped != level.getBlockState(member)) {
                level.setBlock(member, shaped, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (level.getBlockEntity(member) instanceof CondenserBlockEntity part) {
                part.link(formed);
            }
        }
        if (formed != null && level.getBlockEntity(formed.min()) instanceof CondenserBlockEntity head) {
            head.adopt(held);
        } else if (!survey.members().isEmpty()
                && level.getBlockEntity(survey.members().get(0)) instanceof CondenserBlockEntity keeper) {
            keeper.park(held);
        }
    }

    public static boolean paint(Level level, BlockPos pos, DyeColor color) {
        boolean painted = false;
        for (BlockPos member : survey(level, pos).members()) {
            BlockState state = level.getBlockState(member);
            if (state.getValue(CondenserBlock.COLOR) != color) {
                level.setBlock(member, state.setValue(CondenserBlock.COLOR, color),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                painted = true;
            }
        }
        return painted;
    }

    private static DyeColor commonColor(Level level, List<BlockPos> members, BlockPos preferred) {
        Map<DyeColor, Integer> counts = new EnumMap<>(DyeColor.class);
        for (BlockPos member : members) {
            counts.merge(level.getBlockState(member).getValue(CondenserBlock.COLOR), 1, Integer::sum);
        }
        BlockState preferredState = level.getBlockState(preferred);
        DyeColor common = preferredState.hasProperty(CondenserBlock.COLOR)
                ? preferredState.getValue(CondenserBlock.COLOR) : CondenserBlock.DEFAULT_COLOR;
        for (Map.Entry<DyeColor, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > counts.getOrDefault(common, 0)) {
                common = entry.getKey();
            }
        }
        return common;
    }
}
