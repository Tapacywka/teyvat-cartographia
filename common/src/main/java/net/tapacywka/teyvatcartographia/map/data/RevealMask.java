package net.tapacywka.teyvatcartographia.map.data;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.List;

/**
 * The explored map of the Overworld shown only around activated stones of Waystones (Compatibility > Waystones > Map
 * only around stones): their islands, or circles where no island is worked out ({@link FarTint.Circle}). Laid on the
 * pictures on the way to the GPU, as {@link FarTint} is on the far land's: what is mapped stays whole, so activating a
 * stone shows at once what was walked there, and the setting off gives the whole map back.
 */
public final class RevealMask {
    private RevealMask() {}

    /** The areas of the activated stones; null while the mask is off. */
    private static volatile List<FarTint.Circle> areas;
    private static volatile int version;

    /** What shows from now on: the areas of the activated stones among {@code shapes}; null turns the mask off. */
    public static void set(List<FarTint.Circle> shapes) {
        List<FarTint.Circle> active = shapes == null ? null : shapes.stream().filter(FarTint.Circle::active).toList();
        List<FarTint.Circle> now = areas;
        if (active == null ? now == null : active.equals(now)) return;
        areas = active;
        version++;
    }

    /** Whether the explored map is masked now. */
    public static boolean on() {
        return areas != null;
    }

    /** Changes whenever what shows changes: the pictures go to the GPU again. */
    public static int version() {
        return version;
    }

    /** How much of block (x, z) shows, 0 to 1: the most any area gives it. */
    static float weight(List<FarTint.Circle> around, double x, double z) {
        float w = 0;
        for (FarTint.Circle c : around) {
            w = Math.max(w, FarTint.inside(c, x, z));
            if (w >= 1) break;
        }
        return w;
    }

    private static NativeImage shared;

    /**
     * The picture from block (x0, z0) with pixels of {@code step} blocks as it shows now, its alpha faded where it lies
     * outside the areas, in one copy shared by every picture (render thread): its upload follows at once.
     */
    static NativeImage masked(NativeImage picture, double x0, double z0, double step) {
        int w = picture.getWidth(), h = picture.getHeight();
        if (shared == null || shared.getWidth() != w || shared.getHeight() != h) {
            if (shared != null) shared.close();
            shared = new NativeImage(w, h, false);
        }
        List<FarTint.Circle> all = areas;
        double size = w * step;
        FarTint.Circle[] near = all == null ? new FarTint.Circle[0]
                : all.stream().filter(c -> FarTint.reaches(c, x0, z0, size)).toArray(FarTint.Circle[]::new);
        List<FarTint.Circle> list = List.of(near);
        for (int z = 0; z < h; z++) {
            double wz = z0 + (z + 0.5) * step;
            for (int x = 0; x < w; x++) {
                int p = picture.getPixelRGBA(x, z);
                if (p >>> 24 == 0 || near.length == 0) {
                    shared.setPixelRGBA(x, z, 0);
                    continue;
                }
                shared.setPixelRGBA(x, z, faded(p, weight(list, x0 + (x + 0.5) * step, wz)));
            }
        }
        return shared;
    }

    /** A pixel (ABGR) with its alpha times {@code w}. */
    static int faded(int abgr, float w) {
        if (w >= 1) return abgr;
        if (w <= 0) return 0;
        return Math.round((abgr >>> 24) * w) << 24 | abgr & 0xFFFFFF;
    }

    /** The areas now (for the in-game tests); null while off. */
    public static List<FarTint.Circle> areas() {
        return areas;
    }

    /** How much of block (x, z) shows now (for the in-game tests): 1 everywhere while off. */
    public static float shownAt(double x, double z) {
        List<FarTint.Circle> a = areas;
        return a == null ? 1 : weight(a, x, z);
    }
}
