package net.multyfora.sta.tower;

import java.util.Random;

import net.minecraft.util.Mth;

public final class DraftField {

    public static final int CLEARANCE_CAP = 12;

    private static final double TRACE_LENGTH = 96.0D;
    private static final double TRACE_STEP = 0.4D;
    private static final int TRACE_BUDGET = 384;

    public final int x0;
    public final int y0;
    public final int z0;
    public final int nx;
    public final int ny;
    public final int nz;

    private final int strideZ;
    private final int strideY;
    private final byte[] clearance;
    private final float[] phi;

    private boolean choked;
    private double rise;
    private double upShare;

    private DraftField(int x0, int y0, int z0, int nx, int ny, int nz, byte[] clearance, float[] phi) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.strideZ = nx;
        this.strideY = nx * nz;
        this.clearance = clearance;
        this.phi = phi;
    }

    public boolean choked() {
        return choked;
    }

    public double rise() {
        return rise;
    }

    public double upShare() {
        return upShare;
    }

    public float[] potential() {
        return phi;
    }

    public boolean sameShape(int ox, int oy, int oz, int sx, int sy, int sz) {
        return ox == x0 && oy == y0 && oz == z0 && sx == nx && sy == ny && sz == nz;
    }

    public boolean contains(int x, int y, int z) {
        return x >= x0 && x < x0 + nx && y >= y0 && y < y0 + ny && z >= z0 && z < z0 + nz;
    }

    public int clearanceAt(int x, int y, int z) {
        if (y < y0) {
            return 0;
        }
        if (!contains(x, y, z)) {
            return CLEARANCE_CAP;
        }
        return clearance[(y - y0) * strideY + (z - z0) * strideZ + (x - x0)];
    }

    public boolean solidAt(int x, int y, int z) {
        return clearanceAt(x, y, z) == 0;
    }

    public float enclosure(int x, int y, int z) {
        if (!contains(x, y, z)) {
            return 0.0F;
        }
        int walled = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                int cx = x - x0 + dx;
                int cz = z - z0 + dz;
                int row = (y - y0) * strideY;
                while (cx >= 0 && cx < nx && cz >= 0 && cz < nz) {
                    if (clearance[row + cz * strideZ + cx] == 0) {
                        walled++;
                        break;
                    }
                    cx += dx;
                    cz += dz;
                }
            }
        }
        return walled / 8.0F;
    }

    public boolean velocity(double x, double y, double z, float[] out) {
        int bx = Mth.floor(x);
        int by = Mth.floor(y);
        int bz = Mth.floor(z);
        out[0] = 0.0F;
        out[1] = 0.0F;
        out[2] = 0.0F;
        if (!contains(bx, by, bz)) {
            return false;
        }
        int cx = bx - x0;
        int cy = by - y0;
        int cz = bz - z0;
        int i = cy * strideY + cz * strideZ + cx;
        if (clearance[i] == 0) {
            return true;
        }
        float here = phi[i];
        float fx = (float) (x - bx);
        float fy = (float) (y - by);
        float fz = (float) (z - bz);
        float west = cx == 0 ? -here : clearance[i - 1] == 0 ? 0.0F : phi[i - 1] - here;
        float east = cx == nx - 1 ? here : clearance[i + 1] == 0 ? 0.0F : here - phi[i + 1];
        float north = cz == 0 ? -here : clearance[i - strideZ] == 0 ? 0.0F : phi[i - strideZ] - here;
        float south = cz == nz - 1 ? here : clearance[i + strideZ] == 0 ? 0.0F : here - phi[i + strideZ];
        float down = cy == 0 || clearance[i - strideY] == 0 ? 0.0F : phi[i - strideY] - here;
        float up = cy == ny - 1 ? here : clearance[i + strideY] == 0 ? 0.0F : here - phi[i + strideY];
        out[0] = west + (east - west) * fx;
        out[1] = down + (up - down) * fy;
        out[2] = north + (south - north) * fz;
        return true;
    }

    public static DraftField solve(int x0, int y0, int z0, int nx, int ny, int nz, byte[] solid, int[] sources,
            float[] warm) {
        int n = nx * ny * nz;
        int strideZ = nx;
        int strideY = nx * nz;
        for (int source : sources) {
            solid[source] = 0;
        }

        boolean[] active = new boolean[n];
        int[] queue = new int[n];
        int head = 0;
        int tail = 0;
        for (int source : sources) {
            if (!active[source]) {
                active[source] = true;
                queue[tail++] = source;
            }
        }
        boolean vented = false;
        while (head < tail) {
            int i = queue[head++];
            int x = i % nx;
            int z = i / nx % nz;
            int y = i / strideY;
            if (x == 0 || x == nx - 1 || z == 0 || z == nz - 1 || y == ny - 1) {
                vented = true;
            }
            if (x > 0 && solid[i - 1] == 0 && !active[i - 1]) {
                active[i - 1] = true;
                queue[tail++] = i - 1;
            }
            if (x < nx - 1 && solid[i + 1] == 0 && !active[i + 1]) {
                active[i + 1] = true;
                queue[tail++] = i + 1;
            }
            if (z > 0 && solid[i - strideZ] == 0 && !active[i - strideZ]) {
                active[i - strideZ] = true;
                queue[tail++] = i - strideZ;
            }
            if (z < nz - 1 && solid[i + strideZ] == 0 && !active[i + strideZ]) {
                active[i + strideZ] = true;
                queue[tail++] = i + strideZ;
            }
            if (y > 0 && solid[i - strideY] == 0 && !active[i - strideY]) {
                active[i - strideY] = true;
                queue[tail++] = i - strideY;
            }
            if (y < ny - 1 && solid[i + strideY] == 0 && !active[i + strideY]) {
                active[i + strideY] = true;
                queue[tail++] = i + strideY;
            }
        }
        int reached = tail;
        int[] cells = new int[reached];
        System.arraycopy(queue, 0, cells, 0, reached);
        java.util.Arrays.sort(cells);

        float[] phi = new float[n];
        if (vented && sources.length > 0) {
            if (warm != null && warm.length == n) {
                for (int i : cells) {
                    phi[i] = warm[i];
                }
            }
            relax(nx, ny, nz, solid, cells, sources, phi);
        }

        byte[] clearance = clearance(nx, ny, nz, solid, queue);
        DraftField field = new DraftField(x0, y0, z0, nx, ny, nz, clearance, phi);
        field.choked = !vented;
        if (vented && sources.length > 0) {
            field.trace(sources);
        }
        return field;
    }

    private static void relax(int nx, int ny, int nz, byte[] solid, int[] cells, int[] sources, float[] phi) {
        int strideZ = nx;
        int strideY = nx * nz;
        float[] feed = new float[phi.length];
        for (int source : sources) {
            feed[source] += 1.0F;
        }
        byte[] links = new byte[cells.length];
        float[] share = new float[cells.length];
        for (int k = 0; k < cells.length; k++) {
            int i = cells[k];
            int x = i % nx;
            int z = i / nx % nz;
            int y = i / strideY;
            int link = 0;
            int open = 0;
            if (x == 0) {
                open++;
            } else if (solid[i - 1] == 0) {
                link |= 1;
            }
            if (x == nx - 1) {
                open++;
            } else if (solid[i + 1] == 0) {
                link |= 2;
            }
            if (z == 0) {
                open++;
            } else if (solid[i - strideZ] == 0) {
                link |= 4;
            }
            if (z == nz - 1) {
                open++;
            } else if (solid[i + strideZ] == 0) {
                link |= 8;
            }
            if (y > 0 && solid[i - strideY] == 0) {
                link |= 16;
            }
            if (y == ny - 1) {
                open++;
            } else if (solid[i + strideY] == 0) {
                link |= 32;
            }
            open += Integer.bitCount(link);
            links[k] = (byte) link;
            share[k] = open == 0 ? 0.0F : 1.0F / open;
        }
        int span = Math.max(nx, Math.max(ny, nz));
        float omega = (float) (2.0D / (1.0D + Math.sin(Math.PI / (span + 1))));
        int sweeps = 8 * span + 200;
        for (int sweep = 0; sweep < sweeps; sweep++) {
            float moved = 0.0F;
            float peak = 0.0F;
            for (int k = 0; k < cells.length; k++) {
                int i = cells[k];
                int link = links[k];
                float sum = feed[i];
                if ((link & 1) != 0) {
                    sum += phi[i - 1];
                }
                if ((link & 2) != 0) {
                    sum += phi[i + 1];
                }
                if ((link & 4) != 0) {
                    sum += phi[i - strideZ];
                }
                if ((link & 8) != 0) {
                    sum += phi[i + strideZ];
                }
                if ((link & 16) != 0) {
                    sum += phi[i - strideY];
                }
                if ((link & 32) != 0) {
                    sum += phi[i + strideY];
                }
                float before = phi[i];
                float after = before + omega * (sum * share[k] - before);
                phi[i] = after;
                moved = Math.max(moved, Math.abs(after - before));
                peak = Math.max(peak, Math.abs(after));
            }
            if (sweep > 20 && moved <= 2.0E-4F * peak) {
                break;
            }
        }
    }

    private static byte[] clearance(int nx, int ny, int nz, byte[] solid, int[] queue) {
        int n = nx * ny * nz;
        int strideY = nx * nz;
        byte[] clearance = new byte[n];
        int head = 0;
        int tail = 0;
        for (int i = 0; i < n; i++) {
            if (solid[i] != 0) {
                queue[tail++] = i;
            } else {
                clearance[i] = CLEARANCE_CAP;
            }
        }
        for (int i = 0; i < strideY; i++) {
            if (solid[i] == 0) {
                clearance[i] = 1;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int next = clearance[i] + 1;
            if (next >= CLEARANCE_CAP) {
                continue;
            }
            int x = i % nx;
            int z = i / nx % nz;
            int y = i / strideY;
            for (int dy = -1; dy <= 1; dy++) {
                int yy = y + dy;
                if (yy < 0 || yy >= ny) {
                    continue;
                }
                for (int dz = -1; dz <= 1; dz++) {
                    int zz = z + dz;
                    if (zz < 0 || zz >= nz) {
                        continue;
                    }
                    for (int dx = -1; dx <= 1; dx++) {
                        int xx = x + dx;
                        if (xx < 0 || xx >= nx) {
                            continue;
                        }
                        int j = yy * strideY + zz * nx + xx;
                        if (clearance[j] > next) {
                            clearance[j] = (byte) next;
                            queue[tail++] = j;
                        }
                    }
                }
            }
        }
        return clearance;
    }

    private void trace(int[] sources) {
        Random random = new Random(0x5747EA4DL);
        int stride = Math.max(1, sources.length / 96);
        int emitters = (sources.length + stride - 1) / stride;
        int each = Mth.clamp(TRACE_BUDGET / emitters, 3, 16);
        float[] flow = new float[3];
        double risen = 0.0D;
        int upward = 0;
        int traced = 0;
        for (int s = 0; s < sources.length; s += stride) {
            int source = sources[s];
            int sx = source % nx;
            int sz = source / nx % nz;
            int sy = source / strideY;
            for (int k = 0; k < each; k++) {
                double startX = x0 + sx + 0.05D + random.nextDouble() * 0.9D;
                double startY = y0 + sy + 0.05D + random.nextDouble() * 0.9D;
                double startZ = z0 + sz + 0.05D + random.nextDouble() * 0.9D;
                double x = startX;
                double y = startY;
                double z = startZ;
                for (double path = 0.0D; path < TRACE_LENGTH; path += TRACE_STEP) {
                    if (!velocity(x, y, z, flow)) {
                        break;
                    }
                    double speed = Math.sqrt(flow[0] * flow[0] + flow[1] * flow[1] + flow[2] * flow[2]);
                    if (speed < 1.0E-12D) {
                        break;
                    }
                    double stepX = flow[0] / speed * TRACE_STEP;
                    double stepY = flow[1] / speed * TRACE_STEP;
                    double stepZ = flow[2] / speed * TRACE_STEP;
                    if (solidAt(Mth.floor(x + stepX), Mth.floor(y), Mth.floor(z))) {
                        stepX = 0.0D;
                    }
                    if (solidAt(Mth.floor(x + stepX), Mth.floor(y + stepY), Mth.floor(z))) {
                        stepY = 0.0D;
                    }
                    if (solidAt(Mth.floor(x + stepX), Mth.floor(y + stepY), Mth.floor(z + stepZ))) {
                        stepZ = 0.0D;
                    }
                    if (stepX == 0.0D && stepY == 0.0D && stepZ == 0.0D) {
                        break;
                    }
                    x += stepX;
                    y += stepY;
                    z += stepZ;
                }
                double climbed = y - startY;
                risen += Math.max(0.0D, climbed);
                if (climbed > Math.hypot(x - startX, z - startZ)) {
                    upward++;
                }
                traced++;
            }
        }
        rise = traced == 0 ? 0.0D : risen / traced;
        upShare = traced == 0 ? 0.0D : (double) upward / traced;
    }
}
