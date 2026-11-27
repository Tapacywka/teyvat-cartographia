package net.tapacywka.teyvatcartographia.compat;

import net.minecraft.core.BlockPos;
import net.tapacywka.teyvatcartographia.map.data.FarTint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;

/**
 * The rules of the land around the stones of Waystones, apart from the game so they can be tested: which circles show
 * (grey around a stone not activated, in colour around an activated one, {@link FarTint}), where Waystones puts a wild
 * waystone, and when a stone found by the rules is the same as one seen.
 */
public final class WaystoneLandRules {
    private WaystoneLandRules() {}

    /** A stone found by the rules this close to a known one (in blocks, across) is that one, a little off. */
    static final double SAME = 48;

    /**
     * Whether Waystones puts a wild waystone in chunk (cx, cz) of a world with this {@code seed}, with
     * {@code chunksBetween} its setting ({@code chunksBetweenWildWaystones}, 25 by default; 0: none). Its own rule
     * ({@code WaystonePlacement.isWaystoneChunk}), taken over to the letter: a {@link Random} of the seed times the chunk's
     * coordinates, each times half the spacing, picks an offset, and the chunk is one whose coordinates plus the offset are
     * a whole number of spacings. The stone stands at the chunk's corner of least x and z.
     */
    static boolean wildChunk(long seed, int cx, int cz, int chunksBetween) {
        if (chunksBetween == 0) return false;
        int half = (int) Math.ceil(chunksBetween / 2f);
        Random r = new Random(seed * (long) (cx * half) * (long) (cz * half));
        int ox = r.nextInt(half), oz = r.nextInt(half);
        return (cx + ox) % chunksBetween == 0 && (cz + oz) % chunksBetween == 0;
    }

    /**
     * Whether a wild waystone stands where the rule puts it: Waystones places one only where the block and the one over
     * it are air ({@code WaystoneFeature}), so not on the floor of water. {@code floor} is the height over the first
     * block that stops motion, {@code surface} over the first block of anything, water too.
     */
    static boolean dry(int floor, int surface) {
        return surface <= floor;
    }

    /** The chunks of the wild waystones within {@code radius} blocks of (x, z), as {@code chunk x, chunk z} pairs. */
    static List<int[]> wildChunks(long seed, double x, double z, double radius, int chunksBetween) {
        List<int[]> out = new ArrayList<>();
        if (chunksBetween == 0) return out;
        int cx0 = (int) Math.floor((x - radius) / 16), cx1 = (int) Math.floor((x + radius) / 16);
        int cz0 = (int) Math.floor((z - radius) / 16), cz1 = (int) Math.floor((z + radius) / 16);
        for (int cz = cz0; cz <= cz1; cz++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                if (Math.hypot(cx * 16.0 - x, cz * 16.0 - z) > radius) continue;
                if (wildChunk(seed, cx, cz, chunksBetween)) out.add(new int[]{cx, cz});
            }
        }
        return out;
    }

    /** Whether a place lies within {@link #SAME} blocks (across) of any of these. */
    static boolean nearAny(BlockPos pos, Collection<BlockPos> known) {
        for (BlockPos k : known) {
            if (Math.hypot(k.getX() - pos.getX(), k.getZ() - pos.getZ()) <= SAME) return true;
        }
        return false;
    }

    /**
     * The circles: one of {@code radius} blocks around every stone, in colour around the {@code active} ones, grey
     * around the others. A stone both active and not counts as active.
     */
    static List<FarTint.Circle> circles(Collection<BlockPos> active, Collection<BlockPos> others, double radius) {
        List<FarTint.Circle> out = new ArrayList<>();
        for (BlockPos p : active) out.add(new FarTint.Circle(p.getX() + 0.5, p.getZ() + 0.5, radius, true));
        for (BlockPos p : others) {
            if (active.contains(p)) continue;
            out.add(new FarTint.Circle(p.getX() + 0.5, p.getZ() + 0.5, radius, false));
        }
        // A stable order: the far land looks at its circles anew whenever the list differs.
        out.sort((a, b) -> a.active() != b.active() ? (a.active() ? -1 : 1)
                : a.x() != b.x() ? Double.compare(a.x(), b.x()) : Double.compare(a.z(), b.z()));
        return out;
    }
}
