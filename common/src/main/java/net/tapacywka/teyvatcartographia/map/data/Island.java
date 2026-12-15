package net.tapacywka.teyvatcartographia.map.data;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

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
    private double extent;
    private RegionEdge edge;
    /** The grid point at the west north corner of the mask, and its side in points. */
    private final int gx0, gz0, side;
    /** The points shown: the land reached and the points beside it. */
    private final BitSet shown;

    private Island(double x, double z, double limit, int gx0, int gz0, int side, BitSet shown) {
        this.x = x;
        this.z = z;
        this.limit = limit;
        this.extent = limit;
        this.gx0 = gx0;
        this.gz0 = gz0;
        this.side = side;
        this.shown = shown;
    }

    /** The island of the land at block (x, z) as far as {@code limit} blocks; none of it when no land lies within a cell. */
    public static Island of(Land land, double x, double z, double limit) {
        return build(land, x, z, limit, 0);
    }

    /** Keep a complete small island. On continents use the fixed region containing the stone.
     * With no generator the same grid alone determines the region. */
    static Island natural(Land land, double x, double z, double radius) {
        // Each point is within (sqrt(2)*.7 + sqrt(2)*.18) site spacings of its site.
        // Four radii cover the diameter. Allow an extra half radius for an attached coastal sliver.
        return build(land, x, z, 4.5 * radius + 3 * CELL, radius);
    }

    private static Island build(Land land, double x, double z, double limit, double radius) {
        int reach = (int) Math.ceil(limit / CELL) + 1, cx = (int) Math.round(x / CELL), cz = (int) Math.round(z / CELL);
        int gx0 = cx - reach, gz0 = cz - reach, side = 2 * reach + 1;
        boolean gridOnly = land == null;
        if (gridOnly) land = (gx, gz) -> true;
        byte[] known = new byte[side * side]; // 0 not asked, 1 land, 2 water
        BitSet reached = new BitSet(side * side);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        Island island = new Island(x, z, limit, gx0, gz0, side, new BitSet(side * side));
        // The stone's own point, or the nearest land beside it (a stone on the shore, a point that fell in the water).
        int centre = (cz - gz0) * side + cx - gx0;
        int start = island.isLand(land, known, centre) ? centre : -1;
        if (start < 0) {
            double nearest = Double.POSITIVE_INFINITY;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int i = island.index(cx - gx0 + dx, cz - gz0 + dz);
                    double distance = Math.hypot((cx + dx) * (double) CELL - x, (cz + dz) * (double) CELL - z);
                    if (distance < nearest && island.isLand(land, known, i)) {
                        start = i;
                        nearest = distance;
                    }
                }
            }
        }
        // A floating or offshore stone must still unlock the ground around the player.
        if (start < 0) return radius > 0 ? natural(null, x, z, radius) : island;
        long owner = radius > 0 ? RegionGrid.owner(gx0 + start % side, gz0 + start / side, radius) : 0;
        boolean partition = gridOnly;
        BitSet mainland = null;
        int left = side, right = 0, top = side, bottom = 0;
        reached.set(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            int i = queue.poll(), px = i % side, pz = i / side;
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            if (radius > 0 && !partition) {
                left = Math.min(left, px);
                right = Math.max(right, px);
                top = Math.min(top, pz);
                bottom = Math.max(bottom, pz);
                if (Math.max(right - left, bottom - top) * CELL > 2 * radius) {
                    // Start again with the same terrain samples. The span test is independent of the starting point.
                    partition = true;
                    mainland = reached;
                    reached = new BitSet(side * side);
                    queue.clear();
                    reached.set(start);
                    queue.add(start);
                    continue;
                }
            }
            for (int d = 0; d < 4; d++) {
                int sx = d == 0 ? 1 : d == 1 ? -1 : 0, sz = d == 2 ? 1 : d == 3 ? -1 : 0;
                int n = island.index(px + sx, pz + sz);
                if (n < 0 || reached.get(n)) continue;
                if (!island.isLand(land, known, n)) {
                    // Cross water one cell wide, including where a river coincides with a region boundary.
                    n = island.index(px + 2 * sx, pz + 2 * sz);
                    if (n < 0 || reached.get(n) || !island.isLand(land, known, n)) continue;
                }
                if (partition && island.owner(n, radius) != owner) continue;
                reached.set(n);
                queue.add(n);
            }
            if (queue.isEmpty() && mainland != null && reached.cardinality() * CELL * CELL < radius * radius / 8) {
                // A Voronoi boundary can strand a tiny peninsula. Attach it to one connected neighbour,
                // using only land already reached by the original flood. Never chain across the continent.
                int neighbour = island.neighbour(mainland, reached, owner, radius);
                mainland = null;
                if (neighbour >= 0) {
                    owner = island.owner(neighbour, radius);
                    reached.set(neighbour);
                    queue.add(neighbour);
                }
            }
        }
        // Include the stone's grid point after the flood, without using it as a bridge to another island.
        if (radius > 0) reached.set(centre);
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
        if (radius > 0) {
            double maxSquared = 0;
            for (int i = island.shown.nextSetBit(0); i >= 0; i = island.shown.nextSetBit(i + 1)) {
                double dx = (gx0 + i % side) * (double) CELL - x, dz = (gz0 + i / side) * (double) CELL - z;
                maxSquared = Math.max(maxSquared, dx * dx + dz * dz);
            }
            island.extent = Math.sqrt(maxSquared) + 2 * CELL;
            if (partition) {
                island.edge = new RegionEdge(island, x, z, gx0, gz0, side, island.shown);
                island.extent += CELL;
            }
        }
        return island;
    }

    private long owner(int i, double radius) {
        return RegionGrid.owner(gx0 + i % side, gz0 + i / side, radius);
    }

    /** Prefer the adjacent region with the most connected land in the original sample. */
    private int neighbour(BitSet mainland, BitSet reached, long current, double radius) {
        Map<Long, Integer> counts = new HashMap<>();
        for (int i = mainland.nextSetBit(0); i >= 0; i = mainland.nextSetBit(i + 1)) {
            if (!reached.get(i)) counts.merge(owner(i, radius), 1, Integer::sum);
        }
        int best = -1, score = 0;
        int[] offsets = {-1, 1, -side, side};
        for (int i = reached.nextSetBit(0); i >= 0; i = reached.nextSetBit(i + 1)) {
            // Only neighbours within half a radius are eligible. Work in the interior of the scratch grid.
            if (i % side < 2 || i % side >= side - 2 || i / side < 2 || i / side >= side - 2) continue;
            for (int delta : offsets) {
                int n = i + delta;
                if (!mainland.get(n)) n += delta;
                if (!mainland.get(n) || reached.get(n)) continue;
                double dx = (gx0 + n % side) * (double) CELL - x, dz = (gz0 + n / side) * (double) CELL - z;
                if (dx * dx + dz * dz > radius * radius / 4) continue;
                long key = owner(n, radius);
                if (key != current && counts.get(key) > score) {
                    score = counts.get(key);
                    best = n;
                }
            }
        }
        return best;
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
        return edge == null ? coarse(bx, bz) : edge.weight(bx, bz);
    }

    float coarse(double bx, double bz) {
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
        // Fine contour samples may reach one cell beyond the original bilinear mask.
        if (edge != null) {
            bx0 -= CELL;
            bz0 -= CELL;
            size += 2 * CELL;
        }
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
        return extent;
    }
}
