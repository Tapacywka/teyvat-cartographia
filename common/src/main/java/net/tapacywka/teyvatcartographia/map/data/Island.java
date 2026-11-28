package net.tapacywka.teyvatcartographia.map.data;

import java.util.ArrayDeque;
import java.util.BitSet;

/**
 * The land a stone of Waystones stands on, as far as {@code limit} blocks from it: the land of the far land joined to
 * the stone's, water no wider than one {@link #CELL} not counting as a parting (rivers and straits). Asked on a grid of
 * {@link #CELL} blocks, so its edge is soft over one cell; the coast is taken in whole, so is the water beside it.
 * Pure: the land comes from a {@link Land}, the generator's in the game.
 */
public final class Island {
    /** Blocks between the places asked: the far land's sure squares. */
    public static final int CELL = FarLandRules.SQUARE;

    /** Whether there is land at grid point (gx, gz), that is block (gx, gz) * {@link #CELL}. */
    public interface Land {
        boolean at(int gx, int gz);
    }

    private final double x, z, limit;
    /** The grid point at the west north corner of the mask, and its side in points. */
    private final int gx0, gz0, side;
    /** The points shown: the land reached and the points beside it. */
    private final BitSet shown;

    private Island(double x, double z, double limit, int gx0, int gz0, int side, BitSet shown) {
        this.x = x;
        this.z = z;
        this.limit = limit;
        this.gx0 = gx0;
        this.gz0 = gz0;
        this.side = side;
        this.shown = shown;
    }

    /** The island of the land at block (x, z) as far as {@code limit} blocks; none of it when no land lies within a cell. */
    public static Island of(Land land, double x, double z, double limit) {
        int reach = (int) Math.ceil(limit / CELL) + 1, cx = (int) Math.round(x / CELL), cz = (int) Math.round(z / CELL);
        int gx0 = cx - reach, gz0 = cz - reach, side = 2 * reach + 1;
        byte[] known = new byte[side * side]; // 0 not asked, 1 land, 2 water
        BitSet reached = new BitSet(side * side);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        Island island = new Island(x, z, limit, gx0, gz0, side, new BitSet(side * side));
        // The stone's own point, or the nearest land beside it (a stone on the shore, a point that fell in the water).
        int start = -1;
        for (int r = 0; r <= 1 && start < 0; r++) {
            for (int dz = -r; dz <= r && start < 0; dz++) {
                for (int dx = -r; dx <= r && start < 0; dx++) {
                    int i = (cz + dz - gz0) * side + cx + dx - gx0;
                    if (island.isLand(land, known, i)) start = i;
                }
            }
        }
        if (start < 0) return island;
        reached.set(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            int i = queue.poll(), px = i % side, pz = i / side;
            for (int d = 0; d < 4; d++) {
                int sx = d == 0 ? 1 : d == 1 ? -1 : 0, sz = d == 2 ? 1 : d == 3 ? -1 : 0;
                int n = island.index(px + sx, pz + sz);
                if (n < 0 || reached.get(n)) continue;
                if (island.isLand(land, known, n)) {
                    reached.set(n);
                    queue.add(n);
                } else {
                    // Water one cell wide: the land just past it is the same island.
                    int m = island.index(px + 2 * sx, pz + 2 * sz);
                    if (m >= 0 && !reached.get(m) && island.isLand(land, known, m)) {
                        reached.set(m);
                        queue.add(m);
                    }
                }
            }
        }
        // The points beside the land reached: the whole coast shows, and the narrow water crossed.
        for (int i = reached.nextSetBit(0); i >= 0; i = reached.nextSetBit(i + 1)) {
            int px = i % side, pz = i / side;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int n = island.index(px + dx, pz + dz);
                    if (n >= 0) island.shown.set(n);
                }
            }
        }
        return island;
    }

    /** Index of mask point (px, pz) within the limit, or -1. */
    private int index(int px, int pz) {
        if (px < 0 || pz < 0 || px >= side || pz >= side) return -1;
        double bx = (gx0 + px) * (double) CELL - x, bz = (gz0 + pz) * (double) CELL - z;
        return bx * bx + bz * bz <= limit * limit ? pz * side + px : -1;
    }

    private boolean isLand(Land land, byte[] known, int i) {
        if (i < 0) return false;
        if (known[i] == 0) known[i] = land.at(gx0 + i % side, gz0 + i / side) ? (byte) 1 : (byte) 2;
        return known[i] == 1;
    }

    private boolean shownAt(int px, int pz) {
        return px >= 0 && pz >= 0 && px < side && pz < side && shown.get(pz * side + px);
    }

    /** How far in the island block (bx, bz) lies, 0 to 1: blended between the points around it, so the edge fades over a cell. */
    public float weight(double bx, double bz) {
        double fx = bx / CELL - gx0, fz = bz / CELL - gz0;
        int px = (int) Math.floor(fx), pz = (int) Math.floor(fz);
        if (px < -1 || pz < -1 || px >= side || pz >= side) return 0;
        double ax = fx - px, az = fz - pz;
        double top = (shownAt(px, pz) ? 1 - ax : 0) + (shownAt(px + 1, pz) ? ax : 0);
        double bottom = (shownAt(px, pz + 1) ? 1 - ax : 0) + (shownAt(px + 1, pz + 1) ? ax : 0);
        return (float) (top * (1 - az) + bottom * az);
    }

    /** Whether any of the square from (bx0, bz0), {@code size} blocks on a side, is in the island. */
    public boolean touches(double bx0, double bz0, double size) {
        int px0 = (int) Math.floor(bx0 / CELL) - gx0, pz0 = (int) Math.floor(bz0 / CELL) - gz0;
        int px1 = (int) Math.floor((bx0 + size) / CELL) - gx0 + 1, pz1 = (int) Math.floor((bz0 + size) / CELL) - gz0 + 1;
        for (int pz = Math.max(0, pz0); pz <= Math.min(side - 1, pz1); pz++) {
            for (int px = Math.max(0, px0); px <= Math.min(side - 1, px1); px++) if (shown.get(pz * side + px)) return true;
        }
        return false;
    }

    /** Whether it holds no land at all. */
    public boolean empty() {
        return shown.isEmpty();
    }

    /** How far from the stone it may reach, in blocks. */
    public double limit() {
        return limit;
    }
}
