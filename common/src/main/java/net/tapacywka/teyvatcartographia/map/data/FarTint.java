package net.tapacywka.teyvatcartographia.map.data;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.List;

/**
 * How the far land looks, laid on its pictures on the way to the GPU ({@link MapTile#textureId}): a picture keeps each
 * pixel's land, coast and biome colour ({@link FarLandRules#kept}), and this makes of it what shows. Around a stone of
 * Waystones not activated yet the land is a grey silhouette, around an activated one it takes its biome's colour; the
 * rest is the pale veil of the far land where that setting is on, else nothing. Water stays the fog everywhere. So a
 * stone activated, or the settings changed, only lays the pictures again, nothing is worked out anew.
 */
public final class FarTint {
    private FarTint() {}

    /**
     * With a mask, radius is a conservative bound for tile selection. Only unmasked points
     * use it to draw a circle. Pending regions are omitted until the worker has finished.
     */
    public record Circle(double x, double z, double radius, boolean active, Island island) {
        public Circle(double x, double z, double radius, boolean active) {
            this(x, z, radius, active, null);
        }

        /** The same stone with its island, as far as {@code limit} blocks. */
        public Circle with(Island island) {
            return new Circle(x, z, island.limit(), active, island);
        }
    }

    /** Blocks over which a circle's edge fades in. */
    static final double FADE = 32;

    /** The grey silhouette: land at 75%, the coast a light line at 42%. */
    static final int GREY_LAND = abgr(191, 74, 80, 91), GREY_COAST = abgr(107, 190, 198, 212);
    /** Land in its biome's colour at this opacity; the coast a light line. */
    static final int COLOUR_ALPHA = 184, COLOUR_COAST = abgr(128, 225, 232, 245);

    private static volatile List<Circle> circles = List.of();
    private static volatile boolean veil, biomeColours = true;
    private static volatile int version;

    /** Changes whenever what shows of the far land changes: the pictures are laid again. */
    public static int version() {
        return version;
    }

    /** Whether anything of the far land shows at all. */
    public static boolean shows() {
        return veil || !circles.isEmpty();
    }

    /** What shows from now on: the circles around stones, and the veil everywhere else (the far land's setting). */
    public static void set(List<Circle> around, boolean everywhere) {
        set(around, everywhere, true);
    }

    static void set(List<Circle> around, boolean everywhere, boolean colours) {
        if (everywhere == veil && around.equals(circles) && colours == biomeColours) return;
        biomeColours = colours;
        circles = List.copyOf(around);
        veil = everywhere;
        version++;
    }

    /** The same coverage for the preview and the explored map at every zoom level. */
    public static float inside(Circle c, double x, double z) {
        if (c.island() != null) return c.island().weight(x, z);
        double d = Math.hypot(x - c.x(), z - c.z());
        return (float) Math.max(0, Math.min(1, (c.radius() - d) / FADE));
    }

    /**
     * The pixel shown for a kept one: {@code colour} and {@code grey} how far it lies in circles of activated stones and
     * of the others (0 to 1), {@code veil} whether the far land's veil is on. The colour lies over the grey, the grey
     * over the veil.
     */
    static int pixel(int kept, float colour, float grey, boolean veil) {
        int a = kept >>> 24;
        if (a != FarLandRules.KEPT_LAND && a != FarLandRules.KEPT_COAST) return 0;
        boolean coast = a == FarLandRules.KEPT_COAST;
        int out = veil ? (coast ? FarLandRules.COAST_ABGR : FarLandRules.LAND_ABGR) : 0;
        if (grey > 0) out = lerp(out, coast ? GREY_COAST : GREY_LAND, grey);
        if (colour > 0) out = lerp(out, coast ? COLOUR_COAST : COLOUR_ALPHA << 24 | kept & 0xFFFFFF, colour);
        return out;
    }

    /** From one colour (ABGR, alpha not multiplied in) towards another by {@code w}, as a layer laid over at that strength. */
    static int lerp(int from, int to, float w) {
        float a0 = (from >>> 24) / 255f, a1 = (to >>> 24) / 255f;
        float a = a0 + (a1 - a0) * w;
        if (a <= 0) return 0;
        float k0 = a0 * (1 - w) / a, k1 = a1 * w / a;
        int r = Math.round((from & 0xFF) * k0 + (to & 0xFF) * k1);
        int g = Math.round((from >> 8 & 0xFF) * k0 + (to >> 8 & 0xFF) * k1);
        int b = Math.round((from >> 16 & 0xFF) * k0 + (to >> 16 & 0xFF) * k1);
        return Math.round(a * 255) << 24 | Math.min(255, b) << 16 | Math.min(255, g) << 8 | Math.min(255, r);
    }

    private static NativeImage shared;

    /**
     * The picture of far region (tx, tz) of a level with pixels of {@code step} blocks as it shows now, in one copy
     * shared by every picture (render thread): its upload follows at once.
     */
    static NativeImage tinted(NativeImage kept, int tx, int tz, int step) {
        return tinted(kept, tx, tz, step, false);
    }

    /**
     * As {@link #tinted(NativeImage, int, int, int)} for a small copy of the far land ({@link LodStore}), whose pixels
     * are averages of the kept ones: the alpha the share of land, the colour the biomes' mean. Laid as land (the coast
     * is lost that far out) at that share of its opacity.
     */
    static NativeImage tintedAverage(NativeImage averaged, int lx, int lz, int step) {
        return tinted(averaged, lx, lz, step, true);
    }

    /** A pixel of a small copy as it shows: {@code avg} its averaged kept pixel (see {@link #tintedAverage}). */
    static int averagePixel(int avg, float colour, float grey, boolean veil) {
        int share = avg >>> 24;
        if (share == 0) return 0;
        int land = pixel(FarLandRules.KEPT_LAND << 24 | avg & 0xFFFFFF, colour, grey, veil);
        return Math.round((land >>> 24) * share / 255f) << 24 | land & 0xFFFFFF;
    }

    private static NativeImage tinted(NativeImage kept, int tx, int tz, int step, boolean averaged) {
        if (shared == null) shared = new NativeImage(MapTile.SIZE, MapTile.SIZE, false);
        List<Circle> all = circles;
        boolean everywhere = veil;
        double size = (double) MapTile.SIZE * step, x0 = tx * size, z0 = tz * size;
        // Only the circles that reach this picture: most reach none, or one or two.
        Circle[] near = all.stream().filter(c -> reaches(c, x0, z0, size)).toArray(Circle[]::new);
        for (int z = 0; z < MapTile.SIZE; z++) {
            double wz = z0 + (z + 0.5) * step;
            for (int x = 0; x < MapTile.SIZE; x++) {
                int k = kept.getPixelRGBA(x, z);
                if (k == 0) {
                    shared.setPixelRGBA(x, z, 0);
                    continue;
                }
                double wx = x0 + (x + 0.5) * step;
                float colour = 0, grey = 0;
                for (Circle c : near) {
                    float w = inside(c, wx, wz);
                    if (c.active() && biomeColours) colour = Math.max(colour, w);
                    else grey = Math.max(grey, w);
                }
                shared.setPixelRGBA(x, z, averaged ? averagePixel(k, colour, grey, everywhere) : pixel(k, colour, grey, everywhere));
            }
        }
        return shared;
    }

    /**
     * The pixel shown now at block (x, z) by level {@code level} of the far land, as the GPU gets it (for the in-game
     * tests); -1 where that region is not in memory.
     */
    public static int shownAt(FarLand far, int level, double x, double z) {
        int step = FarLandRules.STEPS[level];
        double px = Math.floor(x / step), pz = Math.floor(z / step);
        int tx = Math.floorDiv((int) px, MapTile.SIZE), tz = Math.floorDiv((int) pz, MapTile.SIZE);
        MapTile t = far.store(level).peek(tx, tz);
        if (t == null) return -1;
        int k = t.image.getPixelRGBA(Math.floorMod((int) px, MapTile.SIZE), Math.floorMod((int) pz, MapTile.SIZE));
        double wx = (px + 0.5) * step, wz = (pz + 0.5) * step;
        float colour = 0, grey = 0;
        for (Circle c : circles) {
            float w = inside(c, wx, wz);
            if (c.active() && biomeColours) colour = Math.max(colour, w);
            else grey = Math.max(grey, w);
        }
        return pixel(k, colour, grey, veil);
    }

    /** The circles now (for the in-game tests). */
    public static List<Circle> circles() {
        return circles;
    }

    /** Whether a circle reaches the square from (x0, z0), {@code size} blocks on a side. */
    static boolean reaches(Circle c, double x0, double z0, double size) {
        double dx = Math.max(0, Math.max(x0 - c.x(), c.x() - (x0 + size)));
        double dz = Math.max(0, Math.max(z0 - c.z(), c.z() - (z0 + size)));
        return dx * dx + dz * dz < c.radius() * c.radius();
    }

    /** Whether the middle of cell (x, z) of a level with this {@code step} lies within a circle, or near enough its edge. */
    static boolean cellIn(List<Circle> around, int x, int z, int step) {
        double half = 8.0 * step, cx = x * 16.0 * step + half, cz = z * 16.0 * step + half, reach = half * 1.5;
        for (Circle c : around) {
            double r = c.radius() + reach;
            if ((cx - c.x()) * (cx - c.x()) + (cz - c.z()) * (cz - c.z()) > r * r) continue;
            if (c.island() == null || c.island().touches(cx - half - reach, cz - half - reach, 2 * (half + reach))) return true;
        }
        return false;
    }

    private static int abgr(int a, int r, int g, int b) {
        return a << 24 | b << 16 | g << 8 | r;
    }
}
