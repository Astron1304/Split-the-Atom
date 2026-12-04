package net.multyfora.sta.tank;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.Direction;

public final class SteamGeneratorBundle {

    public static final int TUBE = 2;
    private static final int LEG = 3;
    private static final int LEG_TWO_WIDE = 5;
    private static final int BEND = 3;
    private static final int CAP = 4;
    private static final int HEADROOM = 6;
    private static final int CLEARANCE = 1;

    private static final int DOGLEG_COST = 40;
    private static final int TWIST_COST = 12;
    private static final int VIEW_COST = 55;
    private static final int SADDLE_RUN = 4;
    private static final int TURN_COST = 2;
    private static final int BLOCKED = 1_000_000;
    private static final int CANDIDATES = 16;
    private static final int SEARCH_BUDGET = 400_000;


    public record Port(Direction face, int x, int y, int z) {
    }

    public record Mesh(int width, int height, int[] quads, float[] sweeps) {

        public static final Mesh EMPTY = new Mesh(0, 0, new int[0], new float[0]);

        public int quadCount() {
            return quads.length / QUAD + sweeps.length / SWEEP;
        }
    }

    public static final int QUAD = 8;
    public static final int SWEEP = 24;
    public static final int STEEL = 1;
    public static final int RUN_X = 2;

    public record Bend(int[] centre, int[] in, int[] out, int radius) {
    }

    public record Layout(int width, int height, BitSet voxels, BitSet[] runs, BitSet steel, List<Bend> bends,
            int routedPorts, int wantedPorts) {

        static Layout empty(int width, int height) {
            return new Layout(width, height, new BitSet(), new BitSet[] { new BitSet(), new BitSet(), new BitSet() },
                    new BitSet(), List.of(), 0, 0);
        }

        public int sizeX() {
            return width * 16;
        }

        public int sizeY() {
            return height * 16;
        }

        public boolean filled(int x, int y, int z) {
            int s = width * 16;
            return x >= 0 && y >= 0 && z >= 0 && x < s && z < s && y < height * 16
                    && voxels.get((y * s + z) * s + x);
        }
    }

    private SteamGeneratorBundle() {
    }

    public static Mesh build(int width, int height, List<Port> ports) {
        return mesh(plan(width, height, ports));
    }

    public static Layout plan(int width, int height, List<Port> ports) {
        if (width <= 0 || height <= 0) {
            return Layout.empty(Math.max(0, width), Math.max(0, height));
        }
        Layout best = null;
        for (int symmetry = 0; symmetry < 8; symmetry++) {
            List<Port> turned = new ArrayList<>();
            for (Port port : ports) {
                turned.add(transform(port, symmetry, width));
            }
            Layout layout = untransform(planOnce(width, height, turned), symmetry);
            if (best == null || layout.routedPorts() > best.routedPorts()) {
                best = layout;
            }
            if (best.routedPorts() == best.wantedPorts()) {
                break;
            }
        }
        return best;
    }

    private static Port transform(Port port, int symmetry, int width) {
        int x = port.x();
        int z = port.z();
        int dx = port.face().getStepX();
        int dz = port.face().getStepZ();
        if ((symmetry & 4) != 0) {
            int t = x;
            x = z;
            z = t;
            t = dx;
            dx = dz;
            dz = t;
        }
        if ((symmetry & 1) != 0) {
            x = width - 1 - x;
            dx = -dx;
        }
        if ((symmetry & 2) != 0) {
            z = width - 1 - z;
            dz = -dz;
        }
        Direction face = port.face().getAxis() == Direction.Axis.Y ? port.face() : Direction.fromDelta(dx, 0, dz);
        return new Port(face, x, port.y(), z);
    }

    private static Layout untransform(Layout layout, int symmetry) {
        if (symmetry == 0) {
            return layout;
        }
        int s = layout.sizeX();
        List<Bend> bends = new ArrayList<>();
        for (Bend bend : layout.bends()) {
            bends.add(new Bend(untransformPoint(bend.centre(), symmetry, s), untransformStep(bend.in(), symmetry),
                    untransformStep(bend.out(), symmetry), bend.radius()));
        }
        BitSet[] runs = new BitSet[3];
        for (int axis = 0; axis < 3; axis++) {
            int back = (symmetry & 4) != 0 && axis != 1 ? 2 - axis : axis;
            runs[back] = untransform(layout.runs()[axis], symmetry, s);
        }
        return new Layout(layout.width(), layout.height(), untransform(layout.voxels(), symmetry, s), runs,
                untransform(layout.steel(), symmetry, s), bends, layout.routedPorts(), layout.wantedPorts());
    }

    private static BitSet untransform(BitSet voxels, int symmetry, int s) {
        BitSet back = new BitSet(voxels.size());
        for (int i = voxels.nextSetBit(0); i >= 0; i = voxels.nextSetBit(i + 1)) {
            int y = i / (s * s);
            int[] p = untransformPoint(new int[] { i % s, y, (i / s) % s }, symmetry, s - 1);
            back.set((y * s + p[2]) * s + p[0]);
        }
        return back;
    }

    private static int[] untransformPoint(int[] p, int symmetry, int far) {
        int x = p[0];
        int z = p[2];
        if ((symmetry & 2) != 0) {
            z = far - z;
        }
        if ((symmetry & 1) != 0) {
            x = far - x;
        }
        return (symmetry & 4) != 0 ? new int[] { z, p[1], x } : new int[] { x, p[1], z };
    }

    private static int[] untransformStep(int[] d, int symmetry) {
        int x = (symmetry & 1) != 0 ? -d[0] : d[0];
        int z = (symmetry & 2) != 0 ? -d[2] : d[2];
        return (symmetry & 4) != 0 ? new int[] { z, d[1], x } : new int[] { x, d[1], z };
    }

    private static Layout planOnce(int width, int height, List<Port> ports) {
        Geometry geometry = new Geometry(width, height);
        Port[] ends = pickEnds(ports);
        List<Candidate> candidates = search(geometry, ends[0], ends[1]);

        Chain best = null;
        for (Candidate candidate : candidates) {
            Chain chain = route(geometry, candidate, ends[0], ends[1]);
            if (chain == null) {
                continue;
            }
            if (best == null || chain.routed > best.routed) {
                best = chain;
            }
            if (chain.routed == chain.wanted) {
                break;
            }
        }
        if (best == null) {
            return Layout.empty(width, height);
        }
        int size = geometry.sx * geometry.sy * geometry.sz;
        BitSet voxels = new BitSet(size);
        BitSet[] runs = { new BitSet(size), new BitSet(size), new BitSet(size) };
        List<Bend> bends = new ArrayList<>();
        for (Piece piece : best.pieces) {
            piece.rasterize(geometry, voxels);
            if (piece.centre == null) {
                piece.rasterize(geometry, runs[piece.axis]);
            } else {
                bends.add(new Bend(piece.centre, piece.a, piece.b, piece.radius));
            }
        }
        return new Layout(width, height, voxels, runs, saddles(geometry, best.pieces), bends, best.routed,
                best.wanted);
    }

    private static BitSet saddles(Geometry g, List<Piece> pieces) {
        BitSet steel = new BitSet(g.sx * g.sy * g.sz);
        for (Piece piece : pieces) {
            if (piece.centre != null || piece.wallEnd || piece.min[1] != g.floor - TUBE / 2
                    || piece.max[1] != g.floor + TUBE / 2) {
                continue;
            }
            int along = piece.max[0] - piece.min[0] > TUBE ? 0 : piece.max[2] - piece.min[2] > TUBE ? 2 : -1;
            if (along < 0 || piece.max[along] - piece.min[along] < SADDLE_RUN) {
                continue;
            }
            int across = 2 - along;
            int mid = (piece.min[along] + piece.max[along]) / 2;
            int[] lo = piece.min.clone();
            int[] hi = piece.max.clone();
            lo[along] = mid - 1;
            hi[along] = mid + 1;
            lo[1] = CAP;
            hi[1] = g.floor - TUBE / 2;
            List<Piece> others = new ArrayList<>(pieces);
            others.remove(piece);
            if (hi[1] <= lo[1] || hits(others, lo, hi)) {
                continue;
            }
            fill(g, steel, lo, hi);
            int[] footLo = lo.clone();
            int[] footHi = hi.clone();
            footLo[along]--;
            footHi[along]++;
            footLo[across]--;
            footHi[across]++;
            footHi[1] = CAP + 1;
            if (!hits(others, footLo, footHi)) {
                fill(g, steel, footLo, footHi);
            }
        }
        return steel;
    }

    private static void fill(Geometry g, BitSet voxels, int[] lo, int[] hi) {
        for (int y = Math.max(0, lo[1]); y < Math.min(g.sy, hi[1]); y++) {
            for (int z = Math.max(0, lo[2]); z < Math.min(g.sz, hi[2]); z++) {
                for (int x = Math.max(0, lo[0]); x < Math.min(g.sx, hi[0]); x++) {
                    voxels.set((y * g.sz + z) * g.sx + x);
                }
            }
        }
    }

    public static Mesh mesh(Layout layout) {
        if (layout.voxels().isEmpty()) {
            return Mesh.EMPTY;
        }
        Geometry g = new Geometry(layout.width(), layout.height());
        BitSet solid = (BitSet) layout.voxels().clone();
        solid.or(layout.steel());
        int[] quads = mesh(g, layout.steel(), solid, STEEL);
        for (int axis = 0; axis < 3; axis++) {
            int[] run = mesh(g, layout.runs()[axis], solid, RUN_X + axis);
            int at = quads.length;
            quads = java.util.Arrays.copyOf(quads, at + run.length);
            System.arraycopy(run, 0, quads, at, run.length);
        }
        return new Mesh(layout.width(), layout.height(), quads, sweeps(g, layout.bends()));
    }

    private static final class Geometry {
        final int width;
        final int height;
        final int sx;
        final int sy;
        final int sz;
        final int floor;
        final int bend;
        final int top;
        final int spread;
        final int lean;

        Geometry(int width, int height) {
            this.width = width;
            this.height = height;
            this.sx = width * 16;
            this.sy = height * 16;
            this.sz = width * 16;
            spread = width == 2 && height >= 2 ? LEG_TWO_WIDE : LEG;
            lean = width == 2 && height >= 2 ? LEG_TWO_WIDE : 0;
            if (height >= 2) {
                floor = 8;
                bend = BEND;
                top = sy - CAP - HEADROOM - spread - TUBE / 2;
            } else {
                floor = 6;
                bend = 1;
                top = sy - CAP - spread - TUBE / 2;
            }
        }

        boolean behindWindow(int column, boolean northSouth) {
            int x = column % width;
            int z = column / width;
            int start = ReinforcedTankBlockEntity.windowStart(width);
            int end = width - 1 - start;
            return northSouth ? (z == 0 || z == width - 1) && x >= start && x <= end
                    : (x == 0 || x == width - 1) && z >= start && z <= end;
        }

        int[] leg(int column, int state, boolean entry) {
            int cx = (column % width) * 16 + 8;
            int cz = (column / width) * 16 + 8;
            int sign = (state & 1) == 0 ? -1 : 1;
            if (!entry) {
                sign = -sign;
            }
            int leanX = column % width == 0 ? lean : -lean;
            int leanZ = column / width == 0 ? lean : -lean;
            return (state >> 1) == 0 ? new int[] { cx + sign * spread, cz + leanZ }
                    : new int[] { cx + leanX, cz + sign * spread };
        }
    }

    private record Candidate(int[] path, int[] states, int cost) {
    }

    private static Port[] pickEnds(List<Port> ports) {
        if (ports.isEmpty()) {
            return new Port[] { null, null };
        }
        List<Port> sorted = new ArrayList<>(ports);
        sorted.sort(Comparator.comparingInt(Port::y).thenComparingInt(Port::x).thenComparingInt(Port::z)
                .thenComparingInt(p -> p.face().ordinal()));
        if (sorted.size() == 1) {
            return new Port[] { sorted.get(0), sorted.get(0) };
        }
        Port a = sorted.get(0);
        Port b = sorted.get(1);
        long far = -1;
        for (int i = 0; i < sorted.size(); i++) {
            for (int j = i + 1; j < sorted.size(); j++) {
                long d = distanceSq(sorted.get(i), sorted.get(j));
                if (d > far) {
                    far = d;
                    a = sorted.get(i);
                    b = sorted.get(j);
                }
            }
        }
        return new Port[] { a, b };
    }

    private static long distanceSq(Port a, Port b) {
        long dx = (a.x() * 2L + a.face().getStepX()) - (b.x() * 2L + b.face().getStepX());
        long dy = (a.y() * 2L + a.face().getStepY()) - (b.y() * 2L + b.face().getStepY());
        long dz = (a.z() * 2L + a.face().getStepZ()) - (b.z() * 2L + b.face().getStepZ());
        return dx * dx + dy * dy + dz * dz;
    }

    private static List<Candidate> search(Geometry g, Port inlet, Port outlet) {
        int n = g.width * g.width;
        Map<Integer, Candidate> found = new HashMap<>();
        if (n > 16) {
            for (int[] path : serpentines(g.width)) {
                Candidate candidate = assign(g, path, inlet, outlet);
                if (candidate != null) {
                    keep(found, candidate);
                }
            }
        }
        int[] path = new int[n];
        int[] budget = { n > 16 ? SEARCH_BUDGET / 4 : SEARCH_BUDGET };
        for (int start = 0; start < n; start++) {
            if (n > 16 && (inlet == null || columnDistance(g, start, inlet) > 1)) {
                continue;
            }
            path[0] = start;
            extend(g, path, 1, 1 << start, budget, found, inlet, outlet);
            if (budget[0] <= 0) {
                break;
            }
        }
        List<Candidate> best = new ArrayList<>(found.values());
        best.sort(Comparator.comparingInt(Candidate::cost).thenComparingInt(c -> c.path()[0] * 64
                + c.path()[c.path().length - 1]));
        return best.size() > CANDIDATES ? best.subList(0, CANDIDATES) : best;
    }

    private static List<int[]> serpentines(int width) {
        List<int[]> paths = new ArrayList<>();
        for (int corner = 0; corner < 4; corner++) {
            boolean fromLeft = (corner & 1) == 0;
            boolean fromFront = (corner & 2) == 0;
            for (int rowsAlongX = 0; rowsAlongX < 2; rowsAlongX++) {
                int[] path = new int[width * width];
                int k = 0;
                for (int r = 0; r < width; r++) {
                    int row = fromFront ? r : width - 1 - r;
                    for (int c = 0; c < width; c++) {
                        int col = (r % 2 == 0) == fromLeft ? c : width - 1 - c;
                        path[k++] = rowsAlongX == 1 ? row * width + col : col * width + row;
                    }
                }
                paths.add(path);
            }
        }
        return paths;
    }

    private static int columnDistance(Geometry g, int column, Port port) {
        return Math.abs(column % g.width - port.x()) + Math.abs(column / g.width - port.z());
    }

    private static void extend(Geometry g, int[] path, int length, int visited, int[] budget,
            Map<Integer, Candidate> found, Port inlet, Port outlet) {
        if (--budget[0] <= 0) {
            return;
        }
        int n = path.length;
        if (length == n) {
            Candidate candidate = assign(g, path, inlet, outlet);
            if (candidate != null) {
                keep(found, candidate);
            }
            return;
        }
        int last = path[length - 1];
        int x = last % g.width;
        int z = last / g.width;
        int[][] steps = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int[] step : steps) {
            int nx = x + step[0];
            int nz = z + step[1];
            if (nx < 0 || nz < 0 || nx >= g.width || nz >= g.width) {
                continue;
            }
            int next = nz * g.width + nx;
            if ((visited & (1 << next)) != 0) {
                continue;
            }
            path[length] = next;
            extend(g, path, length + 1, visited | (1 << next), budget, found, inlet, outlet);
            if (budget[0] <= 0) {
                return;
            }
        }
    }

    private static void keep(Map<Integer, Candidate> found, Candidate candidate) {
        int[] path = candidate.path();
        int ends = path[0] * 64 + path[path.length - 1];
        Candidate held = found.get(ends);
        if (held == null || candidate.cost() < held.cost()) {
            found.put(ends, candidate);
        }
    }

    private static Candidate assign(Geometry g, int[] path, Port inlet, Port outlet) {
        int n = path.length;
        int[][] cost = new int[n][4];
        int[][] from = new int[n][4];
        for (int s = 0; s < 4; s++) {
            cost[0][s] = portCost(g, path[0], s, true, inlet) + viewCost(g, path[0], s);
        }
        int turns = 0;
        for (int k = 1; k < n; k++) {
            if (k >= 2 && path[k] - path[k - 1] != path[k - 1] - path[k - 2]) {
                turns++;
            }
            for (int s = 0; s < 4; s++) {
                int best = BLOCKED;
                int arg = 0;
                for (int p = 0; p < 4; p++) {
                    int c = cost[k - 1][p] + link(g, path[k - 1], p, path[k], s) + viewCost(g, path[k], s)
                            + ((p >> 1) != (s >> 1) ? TWIST_COST : 0);
                    if (c < best) {
                        best = c;
                        arg = p;
                    }
                }
                cost[k][s] = best;
                from[k][s] = arg;
            }
        }
        int best = BLOCKED;
        int arg = 0;
        for (int s = 0; s < 4; s++) {
            int c = cost[n - 1][s] + portCost(g, path[n - 1], s, false, outlet);
            if (c < best) {
                best = c;
                arg = s;
            }
        }
        if (best >= BLOCKED) {
            return null;
        }
        int[] states = new int[n];
        states[n - 1] = arg;
        for (int k = n - 1; k > 0; k--) {
            states[k - 1] = from[k][states[k]];
        }
        return new Candidate(path.clone(), states, best + turns * TURN_COST);
    }

    private static int viewCost(Geometry g, int column, int state) {
        boolean alongX = (state >> 1) == 0;
        return (g.behindWindow(column, true) && !alongX ? VIEW_COST : 0)
                + (g.behindWindow(column, false) && alongX ? VIEW_COST : 0);
    }

    private static int link(Geometry g, int c1, int s1, int c2, int s2) {
        int[] p = g.leg(c1, s1, false);
        int[] q = g.leg(c2, s2, true);
        int[] other1 = g.leg(c1, s1, true);
        int[] other2 = g.leg(c2, s2, false);
        boolean alongX = c2 % g.width != c1 % g.width;
        int d = alongX ? Integer.signum(c2 % g.width - c1 % g.width) : Integer.signum(c2 / g.width - c1 / g.width);
        int along = alongX ? 0 : 1;
        int across = 1 - along;
        if (other1[across] == p[across] && Integer.signum(other1[along] - p[along]) == d) {
            return BLOCKED;
        }
        if (other2[across] == q[across] && Integer.signum(other2[along] - q[along]) == -d) {
            return BLOCKED;
        }
        return p[across] == q[across] ? 0 : DOGLEG_COST;
    }

    private static int portCost(Geometry g, int column, int state, boolean entry, Port port) {
        if (port == null) {
            return 0;
        }
        int[] leg = g.leg(column, state, entry);
        int[] other = g.leg(column, state, !entry);
        Direction face = port.face();
        int cost;
        if (face.getAxis().isHorizontal()) {
            boolean alongX = face.getAxis() == Direction.Axis.X;
            int n = alongX ? 0 : 1;
            int h = 1 - n;
            int wall = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? g.sx : 0;
            int block = alongX ? port.z() : port.x();
            int lo = block * 16 + BORE_LO;
            int hi = block * 16 + BORE_HI;
            int miss = leg[h] < lo ? lo - leg[h] : Math.max(0, leg[h] - hi);
            cost = Math.abs(wall - leg[n]) + 2 * miss + (miss > 0 ? 6 : 0) + Math.abs(port.y() * 16 + 8 - g.floor) / 4;
            if (other[h] == leg[h] && Math.abs(wall - other[n]) < Math.abs(wall - leg[n])) {
                cost += 30;
            }
        } else {
            int dx = outside(leg[0], port.x() * 16 + BORE_LO, port.x() * 16 + BORE_HI);
            int dz = outside(leg[1], port.z() * 16 + BORE_LO, port.z() * 16 + BORE_HI);
            cost = 2 * (dx + dz) + (dx + dz > 0 ? 6 : 0);
            if (face == Direction.UP) {
                cost += 8;
            }
        }
        return cost;
    }

    private static int outside(int value, int lo, int hi) {
        return value < lo ? lo - value : Math.max(0, value - hi);
    }

    private record Chain(List<Piece> pieces, int routed, int wanted) {
    }

    private static Chain route(Geometry g, Candidate candidate, Port inlet, Port outlet) {
        List<int[]> middle = new ArrayList<>();
        List<Integer> radii = new ArrayList<>();
        int[] path = candidate.path();
        int[] states = candidate.states();
        int crown = g.top + g.spread;
        int[] previous = null;
        for (int k = 0; k < path.length; k++) {
            int[] entry = g.leg(path[k], states[k], true);
            int[] exit = g.leg(path[k], states[k], false);
            if (previous != null) {
                boolean alongX = path[k] % g.width != path[k - 1] % g.width;
                int across = alongX ? 1 : 0;
                if (previous[across] != entry[across]) {
                    int mid = alongX
                            ? Math.max(path[k] % g.width, path[k - 1] % g.width) * 16
                            : Math.max(path[k] / g.width, path[k - 1] / g.width) * 16;
                    int jog = Math.abs(previous[across] - entry[across]);
                    add(middle, radii, alongX ? point(mid, g.floor, previous[1]) : point(previous[0], g.floor, mid),
                            Math.max(1, jog / 2));
                    add(middle, radii, alongX ? point(mid, g.floor, entry[1]) : point(entry[0], g.floor, mid),
                            Math.max(1, jog / 2));
                }
            }
            add(middle, radii, point(entry[0], g.floor, entry[1]), g.bend);
            add(middle, radii, point(entry[0], crown, entry[1]), g.spread);
            add(middle, radii, point(exit[0], crown, exit[1]), g.spread);
            add(middle, radii, point(exit[0], g.floor, exit[1]), g.bend);
            previous = exit;
        }

        int[] first = middle.get(0);
        int[] last = middle.get(middle.size() - 1);
        List<Piece> core = pieces(g, middle, radii, false, false);
        if (core == null || !clear(g, core, core.size(), 0)) {
            return null;
        }
        int wanted = (inlet != null ? 1 : 0) + (outlet != null ? 1 : 0);
        int routed = 0;

        int shift = 0;
        if (inlet != null && inlet.equals(outlet)) {
            int across = inlet.face().getAxis() == Direction.Axis.X ? 2 : 0;
            shift = first[across] <= last[across] ? -2 : 2;
        }
        int inShift = shift;

        List<int[]> in = null;
        if (inlet != null) {
            List<Piece> placed = assemble(g, List.of(first), middle, radii, List.of(last));
            in = runTo(g, placed, 0, first, inlet, inShift,
                    option -> assemble(g, option, middle, radii, List.of(last)),
                    option -> 2 * option.size() + 2, option -> 0);
        }
        if (in != null) {
            routed++;
        } else {
            in = stub(first);
        }
        List<int[]> inlet_ = in;
        List<int[]> out = null;
        if (outlet != null) {
            List<Piece> placed = assemble(g, in, middle, radii, List.of(last));
            out = runTo(g, placed, placed.size() - 1, last, outlet, -inShift,
                    option -> assemble(g, inlet_, middle, radii, option),
                    option -> 2 * inlet_.size() + 2, option -> 2 * option.size() + 2);
        }
        if (out != null) {
            routed++;
        } else {
            out = stub(last);
        }
        List<Piece> pieces = assemble(g, in, middle, radii, out);
        return new Chain(pieces != null ? pieces : core, routed, wanted);
    }

    private static List<int[]> stub(int[] foot) {
        return List.of(foot, point(foot[0], 0, foot[2]));
    }

    private static List<Piece> assemble(Geometry g, List<int[]> in, List<int[]> middle, List<Integer> radii,
            List<int[]> out) {
        List<int[]> all = new ArrayList<>();
        List<Integer> r = new ArrayList<>();
        for (int i = in.size() - 1; i >= 1; i--) {
            add(all, r, in.get(i), g.bend);
        }
        for (int i = 0; i < middle.size(); i++) {
            add(all, r, middle.get(i), radii.get(i));
        }
        for (int i = 1; i < out.size(); i++) {
            add(all, r, out.get(i), g.bend);
        }
        return pieces(g, all, r, in.size() > 1, out.size() > 1);
    }

    private static int[] point(int x, int y, int z) {
        return new int[] { x, y, z };
    }

    private static void add(List<int[]> points, List<Integer> radii, int[] p, int radius) {
        if (!points.isEmpty() && java.util.Arrays.equals(points.get(points.size() - 1), p)) {
            return;
        }
        points.add(p);
        radii.add(radius);
    }

    private static final int TURN_PENALTY = 8;
    private static final int BORE_LO = 4;
    private static final int BORE_HI = 12;
    private static final int[][] HEADINGS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    private static List<int[]> runTo(Geometry g, List<Piece> placed, int own, int[] foot, Port port, int shift,
            java.util.function.Function<List<int[]>, List<Piece>> assembler,
            java.util.function.ToIntFunction<List<int[]>> head, java.util.function.ToIntFunction<List<int[]>> tail) {
        int sx = g.sx;
        int sz = g.sz;
        boolean[] blocked = new boolean[sx * sz];
        for (int i = 0; i < placed.size(); i++) {
            if (i != own) {
                block(blocked, g, placed.get(i), g.floor - TUBE / 2, g.floor + TUBE / 2);
            }
        }
        int[] cost = new int[sx * sz * 8];
        int[] back = new int[sx * sz * 8];
        java.util.Arrays.fill(cost, Integer.MAX_VALUE);
        java.util.PriorityQueue<int[]> open = new java.util.PriorityQueue<>(
                Comparator.comparingInt((int[] e) -> e[0]).thenComparingInt(e -> e[1]));
        int startCell = foot[2] * sx + foot[0];
        int start = startCell * 8 + 1;
        cost[start] = 0;
        back[start] = -1;
        open.add(new int[] { 0, start });
        while (!open.isEmpty()) {
            int[] e = open.poll();
            int state = e[1];
            if (e[0] > cost[state]) {
                continue;
            }
            int cell = state / 8;
            int heading = state % 8 / 2;
            boolean settled = state % 2 == 1;
            boolean leaving = state == start;
            int x = cell % sx;
            int z = cell / sx;
            for (int h = 0; h < 4; h++) {
                boolean turning = h != heading && !leaving;
                if (turning && !settled) {
                    continue;
                }
                int nx = x + HEADINGS[h][0];
                int nz = z + HEADINGS[h][1];
                if (nx < 2 || nz < 2 || nx > sx - 2 || nz > sz - 2 || blocked[nz * sx + nx]) {
                    continue;
                }
                int step = 1 + (turning ? TURN_PENALTY : 0);
                boolean longRun = !turning && !leaving;
                int next = (nz * sx + nx) * 8 + h * 2 + (longRun ? 1 : 0);
                if (cost[state] + step < cost[next]) {
                    cost[next] = cost[state] + step;
                    back[next] = state;
                    open.add(new int[] { cost[next], next });
                }
            }
        }

        List<int[]> goals = new ArrayList<>();
        for (int z = 2; z <= sz - 2; z++) {
            for (int x = 2; x <= sx - 2; x++) {
                int extra = goalCost(g, placed, x, z, port, shift);
                if (extra < 0) {
                    continue;
                }
                int cell = z * sx + x;
                for (int h = 0; h < 4; h++) {
                    for (int settled = 0; settled < 2; settled++) {
                        int state = cell * 8 + h * 2 + settled;
                        if (cost[state] == Integer.MAX_VALUE || settled == 0 && !straightOn(port, h)) {
                            continue;
                        }
                        goals.add(new int[] { cost[state] + extra, state });
                    }
                }
                if (cell == startCell && !port.face().getAxis().isHorizontal()) {
                    goals.add(new int[] { extra, start });
                }
            }
        }
        goals.sort(Comparator.comparingInt((int[] e) -> e[0]).thenComparingInt(e -> e[1]));
        int tries = 0;
        for (int[] goal : goals) {
            if (++tries > 48) {
                break;
            }
            List<int[]> run = new ArrayList<>();
            for (int state = goal[1]; state >= 0; state = back[state]) {
                int cell = state / 8;
                run.add(point(cell % sx, g.floor, cell / sx));
                if (back[state] == -1) {
                    break;
                }
            }
            Collections.reverse(run);
            int[] end = run.get(run.size() - 1);
            finish(g, run, end, port);
            List<int[]> option = simplify(run);
            List<Piece> pieces = assembler.apply(option);
            if (pieces != null && clear(g, pieces, head.applyAsInt(option), tail.applyAsInt(option))) {
                return option;
            }
        }
        return null;
    }

    private static boolean straightOn(Port port, int heading) {
        Direction face = port.face();
        return face.getAxis().isHorizontal() && HEADINGS[heading][0] == face.getStepX()
                && HEADINGS[heading][1] == face.getStepZ();
    }

    private static int goalCost(Geometry g, List<Piece> placed, int x, int z, Port port, int shift) {
        Direction face = port.face();
        if (face.getAxis().isHorizontal()) {
            boolean alongX = face.getAxis() == Direction.Axis.X;
            int n = alongX ? x : z;
            int h = alongX ? z : x;
            int block = alongX ? port.z() : port.x();
            if (h < block * 16 + BORE_LO || h > block * 16 + BORE_HI) {
                return -1;
            }
            boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            int wall = positive ? g.sx : 0;
            int depth = Math.abs(wall - n);
            int rise = riseFor(g, port);
            if (depth < 3 || depth > 6) {
                return -1;
            }
            int[] lo = { x - TUBE / 2, g.floor, z - TUBE / 2 };
            int[] hi = { x + TUBE / 2, rise + TUBE / 2, z + TUBE / 2 };
            if (hits(placed, lo, hi)) {
                return -1;
            }
            int[] wlo = { Math.min(x, alongX ? wall : x) - TUBE / 2, rise - TUBE / 2, Math.min(z, alongX ? z : wall) - TUBE / 2 };
            int[] whi = { Math.max(x, alongX ? wall : x) + TUBE / 2, rise + TUBE / 2, Math.max(z, alongX ? z : wall) + TUBE / 2 };
            if (hits(placed, wlo, whi)) {
                return -1;
            }
            return 2 * Math.abs(depth - 4) + 2 * Math.abs(h - (block * 16 + 8 + shift));
        }
        if (x < port.x() * 16 + BORE_LO || x > port.x() * 16 + BORE_HI || z < port.z() * 16 + BORE_LO
                || z > port.z() * 16 + BORE_HI) {
            return -1;
        }
        if (face == Direction.UP && hits(placed, new int[] { x - TUBE / 2, g.floor, z - TUBE / 2 },
                new int[] { x + TUBE / 2, g.sy, z + TUBE / 2 })) {
            return -1;
        }
        return Math.abs(x - (port.x() * 16 + 8 + shift)) + Math.abs(z - (port.z() * 16 + 8));
    }

    private static int riseFor(Geometry g, Port port) {
        int rise = port.y() * 16 + 8;
        return Math.abs(rise - g.floor) <= 2 ? g.floor : rise;
    }

    private static void finish(Geometry g, List<int[]> run, int[] end, Port port) {
        Direction face = port.face();
        if (face == Direction.DOWN) {
            run.add(point(end[0], 0, end[2]));
        } else if (face == Direction.UP) {
            run.add(point(end[0], g.sy, end[2]));
        } else {
            int rise = riseFor(g, port);
            boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            int wall = positive ? g.sx : 0;
            if (rise != g.floor) {
                run.add(point(end[0], rise, end[2]));
            }
            run.add(face.getAxis() == Direction.Axis.X ? point(wall, rise, end[2]) : point(end[0], rise, wall));
        }
    }

    private static boolean hits(List<Piece> placed, int[] lo, int[] hi) {
        Piece probe = new Piece(lo, hi, false, -1, null, null, null, 0);
        for (Piece piece : placed) {
            if (probe.near(piece, CLEARANCE)) {
                return true;
            }
        }
        return false;
    }

    private static void block(boolean[] blocked, Geometry g, Piece piece, int y0, int y1) {
        if (piece.min[1] >= y1 + CLEARANCE || y0 >= piece.max[1] + CLEARANCE) {
            return;
        }
        int reach = TUBE / 2 + CLEARANCE - 1;
        for (int z = Math.max(0, piece.min[2] - reach); z <= Math.min(g.sz - 1, piece.max[2] + reach); z++) {
            for (int x = Math.max(0, piece.min[0] - reach); x <= Math.min(g.sx - 1, piece.max[0] + reach); x++) {
                blocked[z * g.sx + x] = true;
            }
        }
    }

    private static List<int[]> simplify(List<int[]> run) {
        List<int[]> out = new ArrayList<>();
        for (int[] p : run) {
            if (!out.isEmpty() && java.util.Arrays.equals(out.get(out.size() - 1), p)) {
                continue;
            }
            if (out.size() >= 2) {
                int[] a = out.get(out.size() - 2);
                int[] b = out.get(out.size() - 1);
                if (java.util.Arrays.equals(direction(a, b), direction(b, p))) {
                    out.set(out.size() - 1, p);
                    continue;
                }
            }
            out.add(p);
        }
        return out;
    }

    private static int[] direction(int[] a, int[] b) {
        return new int[] { Integer.signum(b[0] - a[0]), Integer.signum(b[1] - a[1]), Integer.signum(b[2] - a[2]) };
    }

    private static List<Piece> pieces(Geometry g, List<int[]> raw, List<Integer> rawRadii, boolean openStart,
            boolean openEnd) {
        List<int[]> points = new ArrayList<>();
        List<Integer> radii = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            int[] p = raw.get(i);
            if (!points.isEmpty() && java.util.Arrays.equals(points.get(points.size() - 1), p)) {
                continue;
            }
            if (points.size() >= 2) {
                int[] a = points.get(points.size() - 2);
                int[] b = points.get(points.size() - 1);
                if (java.util.Arrays.equals(direction(a, b), direction(b, p))) {
                    points.set(points.size() - 1, p);
                    radii.set(radii.size() - 1, rawRadii.get(i));
                    continue;
                }
            }
            points.add(p);
            radii.add(rawRadii.get(i));
        }
        int m = points.size();
        if (m < 2) {
            return List.of();
        }
        int[][] dirs = new int[m - 1][];
        int[] lengths = new int[m - 1];
        for (int i = 0; i < m - 1; i++) {
            int[] d = direction(points.get(i), points.get(i + 1));
            int moving = Math.abs(d[0]) + Math.abs(d[1]) + Math.abs(d[2]);
            if (moving != 1) {
                return null;
            }
            dirs[i] = d;
            lengths[i] = Math.abs(points.get(i + 1)[0] - points.get(i)[0])
                    + Math.abs(points.get(i + 1)[1] - points.get(i)[1])
                    + Math.abs(points.get(i + 1)[2] - points.get(i)[2]);
        }
        int[] r = new int[m];
        for (int i = 1; i < m - 1; i++) {
            int[] a = dirs[i - 1];
            int[] b = dirs[i];
            if (a[0] == -b[0] && a[1] == -b[1] && a[2] == -b[2]) {
                return null;
            }
            r[i] = Math.max(1, radii.get(i));
        }
        for (int pass = 0; pass < 8; pass++) {
            boolean changed = false;
            for (int i = 0; i < m - 1; i++) {
                int gap = twisted(dirs, i) ? TUBE : 0;
                while (r[i] + r[i + 1] + gap > lengths[i]) {
                    if (r[i] >= r[i + 1] && r[i] > 1) {
                        r[i]--;
                    } else if (r[i + 1] > 1) {
                        r[i + 1]--;
                    } else if (gap > 0) {
                        gap = 0;
                    } else {
                        return null;
                    }
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        List<Piece> out = new ArrayList<>();
        for (int i = 0; i < m - 1; i++) {
            if (i > 0) {
                out.add(Piece.bend(points.get(i), dirs[i - 1], dirs[i], r[i]));
            }
            int[] from = offset(points.get(i), dirs[i], r[i]);
            int[] to = offset(points.get(i + 1), dirs[i], -r[i + 1]);
            boolean wallEnd = (i == 0 && openStart) || (i == m - 2 && openEnd);
            if (!java.util.Arrays.equals(from, to)) {
                out.add(Piece.run(from, to, dirs[i], wallEnd));
            }
        }
        return out;
    }

    private static boolean twisted(int[][] dirs, int i) {
        if (i < 1 || i + 1 >= dirs.length) {
            return false;
        }
        int[] a = cross(dirs[i - 1], dirs[i]);
        int[] b = cross(dirs[i], dirs[i + 1]);
        int[] c = cross(a, b);
        return c[0] != 0 || c[1] != 0 || c[2] != 0;
    }

    private static int[] cross(int[] a, int[] b) {
        return new int[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    private static int[] offset(int[] p, int[] d, int amount) {
        return new int[] { p[0] + d[0] * amount, p[1] + d[1] * amount, p[2] + d[2] * amount };
    }

    private static boolean clear(Geometry g, List<Piece> pieces, int head, int tail) {
        int size = pieces.size();
        for (int i = 0; i < size; i++) {
            if (i >= head && i < size - tail) {
                continue;
            }
            Piece a = pieces.get(i);
            if (!a.inside(g)) {
                return false;
            }
            for (int j = 0; j < size; j++) {
                if (Math.abs(i - j) >= 3 && a.near(pieces.get(j), CLEARANCE)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static final class Piece {
        final int[] min;
        final int[] max;
        final boolean wallEnd;
        final int axis;
        final int[] centre;
        final int[] a;
        final int[] b;
        final int radius;

        private Piece(int[] min, int[] max, boolean wallEnd, int axis, int[] centre, int[] a, int[] b, int radius) {
            this.min = min;
            this.max = max;
            this.wallEnd = wallEnd;
            this.axis = axis;
            this.centre = centre;
            this.a = a;
            this.b = b;
            this.radius = radius;
        }

        static Piece run(int[] from, int[] to, int[] d, boolean wallEnd) {
            int[] min = new int[3];
            int[] max = new int[3];
            for (int i = 0; i < 3; i++) {
                if (d[i] != 0) {
                    min[i] = Math.min(from[i], to[i]);
                    max[i] = Math.max(from[i], to[i]);
                } else {
                    min[i] = from[i] - TUBE / 2;
                    max[i] = from[i] + TUBE / 2;
                }
            }
            int axis = d[0] != 0 ? 0 : d[1] != 0 ? 1 : 2;
            return new Piece(min, max, wallEnd, axis, null, null, null, 0);
        }

        static Piece bend(int[] corner, int[] a, int[] b, int radius) {
            int[] centre = new int[3];
            int[] min = new int[3];
            int[] max = new int[3];
            for (int i = 0; i < 3; i++) {
                centre[i] = corner[i] + (b[i] - a[i]) * radius;
                int reach = radius + TUBE / 2;
                if (a[i] != 0) {
                    int end = centre[i] + a[i] * reach;
                    min[i] = Math.min(centre[i], end);
                    max[i] = Math.max(centre[i], end);
                } else if (b[i] != 0) {
                    int end = centre[i] - b[i] * reach;
                    min[i] = Math.min(centre[i], end);
                    max[i] = Math.max(centre[i], end);
                } else {
                    min[i] = centre[i] - TUBE / 2;
                    max[i] = centre[i] + TUBE / 2;
                }
            }
            return new Piece(min, max, false, -1, centre, a, b, radius);
        }

        boolean inside(Geometry g) {
            if (wallEnd) {
                return true;
            }
            return min[0] >= 1 && max[0] <= g.sx - 1 && min[2] >= 1 && max[2] <= g.sz - 1
                    && min[1] >= CAP && max[1] <= g.sy - CAP;
        }

        boolean near(Piece other, int clearance) {
            if (!boxesNear(min, max, other.min, other.max, clearance)) {
                return false;
            }
            if (centre == null && other.centre == null) {
                return true;
            }
            Piece bend = centre != null ? this : other;
            Piece rest = bend == this ? other : this;
            for (int[] cell : bend.cells()) {
                int[] top = { cell[0] + 1, cell[1] + 1, cell[2] + 1 };
                if (rest.centre == null) {
                    if (boxesNear(cell, top, rest.min, rest.max, clearance)) {
                        return true;
                    }
                } else {
                    for (int[] other2 : rest.cells()) {
                        if (boxesNear(cell, top, other2, new int[] { other2[0] + 1, other2[1] + 1, other2[2] + 1 },
                                clearance)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        private int[][] cells;

        private int[][] cells() {
            if (cells == null) {
                List<int[]> found = new ArrayList<>();
                for (int x = min[0]; x < max[0]; x++) {
                    for (int y = min[1]; y < max[1]; y++) {
                        for (int z = min[2]; z < max[2]; z++) {
                            if (inBend(x, y, z)) {
                                found.add(new int[] { x, y, z });
                            }
                        }
                    }
                }
                cells = found.toArray(int[][]::new);
            }
            return cells;
        }

        static boolean boxesNear(int[] aMin, int[] aMax, int[] bMin, int[] bMax, int clearance) {
            for (int i = 0; i < 3; i++) {
                if (aMin[i] >= bMax[i] + clearance || bMin[i] >= aMax[i] + clearance) {
                    return false;
                }
            }
            return true;
        }

        void rasterize(Geometry g, BitSet voxels) {
            for (int x = Math.max(0, min[0]); x < Math.min(g.sx, max[0]); x++) {
                for (int y = Math.max(0, min[1]); y < Math.min(g.sy, max[1]); y++) {
                    for (int z = Math.max(0, min[2]); z < Math.min(g.sz, max[2]); z++) {
                        if (centre == null || inBend(x, y, z)) {
                            voxels.set((y * g.sz + z) * g.sx + x);
                        }
                    }
                }
            }
        }

        private boolean inBend(int x, int y, int z) {
            double[] p = { x + 0.5D - centre[0], y + 0.5D - centre[1], z + 0.5D - centre[2] };
            double along = p[0] * a[0] + p[1] * a[1] + p[2] * a[2];
            double back = -(p[0] * b[0] + p[1] * b[1] + p[2] * b[2]);
            if (along <= 0.0D || back <= 0.0D) {
                return false;
            }
            double distance = Math.sqrt(along * along + back * back);
            return distance >= radius - TUBE / 2.0D && distance <= radius + TUBE / 2.0D;
        }
    }

    private static final Direction[] DIRECTIONS = Direction.values();

    private static int[] mesh(Geometry g, BitSet voxels, BitSet solid, int material) {
        Map<Long, long[]> tiles = new HashMap<>();
        int[] c = new int[3];
        for (int index = voxels.nextSetBit(0); index >= 0; index = voxels.nextSetBit(index + 1)) {
            c[0] = index % g.sx;
            c[2] = (index / g.sx) % g.sz;
            c[1] = index / (g.sx * g.sz);
            for (Direction d : DIRECTIONS) {
                int nx = c[0] + d.getStepX();
                int ny = c[1] + d.getStepY();
                int nz = c[2] + d.getStepZ();
                if (nx < 0 || ny < 0 || nz < 0 || nx >= g.sx || ny >= g.sy || nz >= g.sz
                        || solid.get((ny * g.sz + nz) * g.sx + nx)) {
                    continue;
                }
                int axis = d.getAxis().ordinal();
                int plane = c[axis] + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
                int u = c[uAxis(axis)];
                int v = c[vAxis(axis)];
                long key = ((((long) d.ordinal() << 16 | plane) << 16 | (u >> 4)) << 16) | (v >> 4);
                long[] mask = tiles.computeIfAbsent(key, k -> new long[4]);
                int bit = (v & 15) * 16 + (u & 15);
                mask[bit >> 6] |= 1L << (bit & 63);
            }
        }
        List<Long> keys = new ArrayList<>(tiles.keySet());
        Collections.sort(keys);
        int[] out = new int[0];
        int count = 0;
        for (long key : keys) {
            long[] mask = tiles.get(key);
            int tileV = (int) (key & 0xFFFF);
            int tileU = (int) (key >>> 16 & 0xFFFF);
            int plane = (int) (key >>> 32 & 0xFFFF);
            int dir = (int) (key >>> 48);
            Direction d = DIRECTIONS[dir];
            int axis = d.getAxis().ordinal();
            int layer = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? plane - 1 : plane;
            int[] block = new int[3];
            block[axis] = layer >> 4;
            block[uAxis(axis)] = tileU;
            block[vAxis(axis)] = tileV;
            int blockIndex = (block[1] * g.width + block[2]) * g.width + block[0];
            for (int v = 0; v < 16; v++) {
                for (int u = 0; u < 16; u++) {
                    if (!has(mask, u, v)) {
                        continue;
                    }
                    int w = 1;
                    while (u + w < 16 && has(mask, u + w, v)) {
                        w++;
                    }
                    int h = 1;
                    grow:
                    while (v + h < 16) {
                        for (int k = 0; k < w; k++) {
                            if (!has(mask, u + k, v + h)) {
                                break grow;
                            }
                        }
                        h++;
                    }
                    for (int dv = 0; dv < h; dv++) {
                        for (int du = 0; du < w; du++) {
                            clearBit(mask, u + du, v + dv);
                        }
                    }
                    if ((count + 1) * QUAD > out.length) {
                        out = java.util.Arrays.copyOf(out, Math.max(64, out.length * 2));
                    }
                    int at = count * QUAD;
                    out[at] = dir;
                    out[at + 1] = plane;
                    out[at + 2] = tileU * 16 + u;
                    out[at + 3] = tileV * 16 + v;
                    out[at + 4] = tileU * 16 + u + w;
                    out[at + 5] = tileV * 16 + v + h;
                    out[at + 6] = blockIndex;
                    out[at + 7] = material;
                    count++;
                }
            }
        }
        return java.util.Arrays.copyOf(out, count * QUAD);
    }

    private static float[] sweeps(Geometry g, List<Bend> bends) {
        float[] out = new float[bends.size() * 4 * 4 * SWEEP];
        int at = 0;
        float half = TUBE / 2.0F;
        for (Bend bend : bends) {
            int[] a = bend.in();
            int[] b = bend.out();
            int[] e = { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
            int r = bend.radius();
            int steps = r <= 1 ? 2 : 4;
            float arc = (float) (r * Math.PI / 2.0D / steps);
            int[] c = bend.centre();
            int block = blockOf(g, c, a, b, r);
            for (int k = 0; k < steps; k++) {
                float[][] ring = new float[2][];
                float[][] radial = new float[2][];
                for (int j = 0; j < 2; j++) {
                    double angle = (k + j) * Math.PI / 2.0D / steps;
                    float cos = (float) Math.cos(angle);
                    float sin = (float) Math.sin(angle);
                    radial[j] = new float[] { -b[0] * cos + a[0] * sin, -b[1] * cos + a[1] * sin,
                            -b[2] * cos + a[2] * sin };
                    ring[j] = new float[] { c[0] + r * radial[j][0], c[1] + r * radial[j][1], c[2] + r * radial[j][2] };
                }
                float along0 = (k * arc) % 16.0F;
                if (along0 + arc > 16.0F) {
                    along0 = 16.0F - arc;
                }
                float along1 = along0 + arc;
                float[] outward = { radial[0][0] + radial[1][0], radial[0][1] + radial[1][1], radial[0][2] + radial[1][2] };
                normalise(outward);
                for (int side = 0; side < 4; side++) {
                    if (side == 1 && r <= half) {
                        continue;
                    }
                    float[][] quad = new float[4][];
                    float[] normal;
                    if (side < 2) {
                        float sign = side == 0 ? half : -half;
                        quad[0] = offset(ring[0], radial[0], sign, e, -half);
                        quad[1] = offset(ring[0], radial[0], sign, e, half);
                        quad[2] = offset(ring[1], radial[1], sign, e, half);
                        quad[3] = offset(ring[1], radial[1], sign, e, -half);
                        normal = side == 0 ? outward : new float[] { -outward[0], -outward[1], -outward[2] };
                    } else {
                        float sign = side == 2 ? half : -half;
                        quad[0] = offset(ring[0], radial[0], -half, e, sign);
                        quad[1] = offset(ring[0], radial[0], half, e, sign);
                        quad[2] = offset(ring[1], radial[1], half, e, sign);
                        quad[3] = offset(ring[1], radial[1], -half, e, sign);
                        normal = new float[] { e[0] * Math.signum(sign), e[1] * Math.signum(sign), e[2] * Math.signum(sign) };
                    }
                    float[][] tex = { { 0, along0 }, { 2, along0 }, { 2, along1 }, { 0, along1 } };
                    if (lit(quad[0]) + lit(quad[3]) < lit(quad[1]) + lit(quad[2])) {
                        for (float[] t : tex) {
                            t[0] = 2 - t[0];
                        }
                    }
                    boolean flip = dot(facingVector(quad), normal) < 0.0F;
                    for (int v = 0; v < 4; v++) {
                        int src = flip ? 3 - v : v;
                        out[at + v * 3] = quad[src][0];
                        out[at + v * 3 + 1] = quad[src][1];
                        out[at + v * 3 + 2] = quad[src][2];
                        out[at + 12 + v * 2] = tex[src][0];
                        out[at + 13 + v * 2] = tex[src][1];
                    }
                    out[at + 20] = normal[0];
                    out[at + 21] = normal[1];
                    out[at + 22] = normal[2];
                    out[at + 23] = block;
                    at += SWEEP;
                }
            }
        }
        return java.util.Arrays.copyOf(out, at);
    }

    private static int blockOf(Geometry g, int[] c, int[] a, int[] b, int r) {
        int[] p = new int[3];
        for (int i = 0; i < 3; i++) {
            float mid = c[i] + r * 0.7071F * (a[i] - b[i]);
            p[i] = Math.max(0, Math.min((i == 1 ? g.sy : g.sx) - 1, (int) Math.floor(mid)));
        }
        return ((p[1] >> 4) * g.width + (p[2] >> 4)) * g.width + (p[0] >> 4);
    }

    private static float[] offset(float[] p, float[] u, float du, int[] e, float de) {
        return new float[] { p[0] + u[0] * du + e[0] * de, p[1] + u[1] * du + e[1] * de, p[2] + u[2] * du + e[2] * de };
    }

    private static void normalise(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (length > 0.0F) {
            v[0] /= length;
            v[1] /= length;
            v[2] /= length;
        }
    }

    private static float[] facingVector(float[][] q) {
        float[] u = { q[1][0] - q[0][0], q[1][1] - q[0][1], q[1][2] - q[0][2] };
        float[] v = { q[2][0] - q[0][0], q[2][1] - q[0][1], q[2][2] - q[0][2] };
        return new float[] { u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0] };
    }

    private static float lit(float[] p) {
        return p[1] - 0.5F * (p[0] + p[2]);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    public static int uAxis(int normalAxis) {
        return normalAxis == 0 ? 2 : 0;
    }

    public static int vAxis(int normalAxis) {
        return normalAxis == 1 ? 2 : 1;
    }

    private static boolean has(long[] mask, int u, int v) {
        int bit = v * 16 + u;
        return (mask[bit >> 6] & (1L << (bit & 63))) != 0;
    }

    private static void clearBit(long[] mask, int u, int v) {
        int bit = v * 16 + u;
        mask[bit >> 6] &= ~(1L << (bit & 63));
    }
}
