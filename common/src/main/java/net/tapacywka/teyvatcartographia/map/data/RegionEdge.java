package net.tapacywka.teyvatcartographia.map.data;

import java.util.BitSet;
import java.util.concurrent.CancellationException;

/** Fine, world-aligned opacity field for continental boundaries. Built once on the discovery worker.
 * A cropped rectangle keeps the large scratch grid out of the texture upload path. */
final class RegionEdge {
    private static final int STEP = Island.CELL / 4;
    private final int x0, z0, width, height;
    private final byte[] alpha;

    RegionEdge(Island mask, double anchorX, double anchorZ, int gx0, int gz0, int side, BitSet shown) {
        int left = side, right = 0, top = side, bottom = 0;
        for (int i = shown.nextSetBit(0); i >= 0; i = shown.nextSetBit(i + 1)) {
            left = Math.min(left, i % side);
            right = Math.max(right, i % side);
            top = Math.min(top, i / side);
            bottom = Math.max(bottom, i / side);
        }
        x0 = (gx0 + left - 2) * Island.CELL;
        z0 = (gz0 + top - 2) * Island.CELL;
        width = (right - left + 4) * Island.CELL / STEP + 1;
        height = (bottom - top + 4) * Island.CELL / STEP + 1;
        alpha = new byte[width * height];
        for (int row = 0; row < height; row++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            for (int col = 0; col < width; col++) {
                int x = x0 + col * STEP, z = z0 + row * STEP;
                // Fade the displacement near a stone on the coast so it cannot hide its own activation point.
                double distance = Math.max(Math.abs(x - anchorX), Math.abs(z - anchorZ));
                double strength = Math.clamp((distance - STEP) / Island.CELL, 0, 1);
                double u = x + strength * RegionGrid.edgeOffset(x, z, 73);
                double v = z + strength * RegionGrid.edgeOffset(x, z, 83);
                // Average four nearby samples to round off grid corners, then restore the edge contrast.
                double w = (mask.coarse(u - STEP, v - STEP) + mask.coarse(u + STEP, v - STEP)
                        + mask.coarse(u - STEP, v + STEP) + mask.coarse(u + STEP, v + STEP)) * 0.25;
                double t = Math.clamp((w - 0.16) / 0.68, 0, 1);
                alpha[row * width + col] = (byte) Math.round(255 * t * t * (3 - 2 * t));
            }
        }
    }

    float weight(double x, double z) {
        double u = (x - x0) / STEP, v = (z - z0) / STEP;
        if (u < 0 || v < 0 || u >= width - 1 || v >= height - 1) return 0;
        int i = (int) v * width + (int) u;
        double dx = u - (int) u, dz = v - (int) v;
        double top = (alpha[i] & 255) * (1 - dx) + (alpha[i + 1] & 255) * dx;
        double bottom = (alpha[i + width] & 255) * (1 - dx) + (alpha[i + width + 1] & 255) * dx;
        return (float) ((top * (1 - dz) + bottom * dz) / 255);
    }
}
