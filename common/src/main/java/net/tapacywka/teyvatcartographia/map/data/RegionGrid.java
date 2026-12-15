package net.tapacywka.teyvatcartographia.map.data;

/** Stable, warped Voronoi cells in world coordinates. No seed or list of discovered stones is needed. */
final class RegionGrid {
    private RegionGrid() {}

    // Mix signed grid coordinates before taking the high 53 bits as a value in [-1, 1).
    private static double random(int x, int z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L + z * 0xD1B54A32D192ED03L + salt;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1.0p-52 - 1;
    }

    private static double noise(double x, double z, long salt) {
        int i = (int) Math.floor(x), j = (int) Math.floor(z);
        double u = x - i, v = z - j;
        u *= u * (3 - 2 * u);
        v *= v * (3 - 2 * v);
        double a = random(i, j, salt) * (1 - u) + random(i + 1, j, salt) * u;
        double b = random(i, j + 1, salt) * (1 - u) + random(i + 1, j + 1, salt) * u;
        return a * (1 - v) + b * v;
    }

    /** Displacement in blocks, sampled only while building the mask. Shared coordinates keep
     * adjacent regions aligned, even across negative tile coordinates and at different zooms. */
    static double edgeOffset(double x, double z, long salt) {
        // Rotate the octaves to avoid lining up the noise lattice with the map grid.
        double u = 0.8 * x + 0.6 * z, v = 0.8 * z - 0.6 * x;
        return 13 * noise(u / 61, v / 61, salt) + 6 * noise(v / 29, u / 29, salt + 1)
                + 3 * noise(x / 16, z / 16, salt + 2);
    }

    private static double warp(double x, double z, long salt) {
        return 0.13 * noise(x * 3, z * 3, salt) + 0.05 * noise(x * 8, z * 8, salt + 1);
    }

    static long owner(int gx, int gz, double radius) {
        double x = gx * Island.CELL / (1.5 * radius), z = gz * Island.CELL / (1.5 * radius);
        double u = x + warp(x, z, 17), v = z + warp(x, z, 29);
        int cx = (int) Math.floor(u), cz = (int) Math.floor(v);
        double best = Double.POSITIVE_INFINITY;
        long key = 0;
        // The current site's distance is at most sqrt(2)*0.7. All sites outside this 3x3 are >=1.3 away.
        for (int j = cz - 1; j <= cz + 1; j++) {
            for (int i = cx - 1; i <= cx + 1; i++) {
                double dx = i + 0.5 + 0.20 * random(i, j, 41) - u;
                double dz = j + 0.5 + 0.20 * random(i, j, 43) - v;
                double distance = dx * dx + dz * dz;
                if (distance < best) {
                    best = distance;
                    key = (long) i << 32 | (j & 0xffffffffL);
                }
            }
        }
        return key;
    }
}
