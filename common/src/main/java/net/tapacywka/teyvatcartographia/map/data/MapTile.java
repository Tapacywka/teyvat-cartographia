package net.tapacywka.teyvatcartographia.map.data;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.resources.ResourceKey;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.tapacywka.teyvatcartographia.map.MapView;
import net.tapacywka.teyvatcartographia.render.GpuImage;
import net.tapacywka.teyvatcartographia.render.Tex;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;

/**
 * One 256x256-block map region: rendered pixels (NativeImage, RGBA), per-column heights and flags used for
 * relief shading across chunk borders, and per-chunk metadata (biome, which neighbours were known when the
 * chunk was shaded). Main/render thread only.
 */
public final class MapTile {
    public static final int SIZE = MapView.TILE_SIZE;
    public static final int CHUNKS = MapView.CHUNKS_PER_TILE;
    /** About the memory of a region: per pixel its colour, height, flags, light, and the colour again on the GPU. */
    public static final int BYTES = SIZE * SIZE * 12;
    public static final short UNKNOWN_HEIGHT = Short.MIN_VALUE;

    public static final byte FLAG_KNOWN = 1;
    public static final byte FLAG_WATER = 2;
    /** Not walkable: water two blocks deep or more, or lava (for the far path; regions mapped before it lack it). */
    public static final byte FLAG_IMPASSABLE = 4;

    public final int tx, tz;
    public final long key;

    final NativeImage image;
    final short[] heights;
    final byte[] flags;
    /** Per column: real block light (0..15) above the surface. */
    final byte[] light;
    /** Lit pixels only (tile colour, alpha from the light level); created when the tile has any light. */
    private NativeImage lightImage;
    private GpuImage lightTexture;
    private boolean lightDirty;
    private int litColumns;
    /** Per chunk: bit 0..3 = neighbour N/S/W/E was known when the chunk was shaded; bit 7 = chunk present. */
    final byte[] chunkState;
    /** Per chunk: index into {@link #biomePalette} (-1 = unknown). */
    final short[] chunkBiome;
    final List<ResourceKey<Biome>> biomePalette = new ArrayList<>();

    // Cached biome label (computed lazily by the renderer, invalidated when the chunk count changes).
    public ResourceKey<Biome> labelBiome;
    public double labelX, labelZ;
    public int labelForCount = -1;

    private GpuImage texture;
    boolean gpuDirty = true;
    /** Its outline, on the way to the GPU only: {@link #image} stays whole. */
    final EdgeMask edge = new EdgeMask(() -> {
        gpuDirty = true;
        lightDirty = true;
    });
    boolean diskDirty;
    /** A picture of the far land: blocks a pixel stands for ({@link FarTint} lays it on the way to the GPU); 0 for the map. */
    int farStep;
    /** The {@link FarTint#version} the far picture on the GPU was laid at. */
    private int tintedAt = -1;
    /** A picture of the Overworld's map, shown only around stones while {@link RevealMask} is on; set by its store. */
    boolean revealable;
    /** The {@link RevealMask#version} the picture and its light went to the GPU at. */
    private int maskedAt = -1, lightMaskedAt = -1;
    long lastUsedMs = System.currentTimeMillis();
    int chunkCount;

    public MapTile(int tx, int tz) {
        this(tx, tz, new NativeImage(SIZE, SIZE, true), newHeights(), new byte[SIZE * SIZE], new byte[SIZE * SIZE], new byte[CHUNKS * CHUNKS], newBiomes());
    }

    MapTile(int tx, int tz, NativeImage image, short[] heights, byte[] flags, byte[] light, byte[] chunkState, short[] chunkBiome) {
        this.tx = tx;
        this.tz = tz;
        this.key = MapView.tileKey(tx, tz);
        this.image = image;
        this.heights = heights;
        this.flags = flags;
        this.light = light;
        for (byte l : light) if (l > 0) litColumns++;
        this.chunkState = chunkState;
        this.chunkBiome = chunkBiome;
        for (byte s : chunkState) if ((s & 0x80) != 0) chunkCount++;
    }

    private static short[] newHeights() {
        short[] h = new short[SIZE * SIZE];
        Arrays.fill(h, UNKNOWN_HEIGHT);
        return h;
    }

    private static short[] newBiomes() {
        short[] b = new short[CHUNKS * CHUNKS];
        Arrays.fill(b, (short) -1);
        return b;
    }

    public int blockX0() {
        return tx << MapView.TILE_BITS;
    }

    public int blockZ0() {
        return tz << MapView.TILE_BITS;
    }

    public int chunkCount() {
        return chunkCount;
    }

    public void touch() {
        lastUsedMs = System.currentTimeMillis();
    }

    // ------------------------------------------------------------ column data

    static int idx(int lx, int lz) {
        return lz * SIZE + lx;
    }

    public short height(int lx, int lz) {
        return heights[idx(lx, lz)];
    }

    public byte flags(int lx, int lz) {
        return flags[idx(lx, lz)];
    }

    public boolean hasChunk(int lcx, int lcz) {
        return (chunkState[lcz * CHUNKS + lcx] & 0x80) != 0;
    }

    /** The chunks on the map, a bit each, as {@link TileStore} keeps them for regions on disk. */
    long[] chunkBits() {
        return TileStore.chunkBits(chunkState);
    }

    /** A chunk is shaded again when a neighbour is on the map now that was not when it was shaded (masks as {@link #neighbourMask}). */
    static boolean needsRedo(int neighboursNow, int neighboursShaded) {
        return (neighboursNow & ~neighboursShaded) != 0;
    }

    public int neighbourMask(int lcx, int lcz) {
        return chunkState[lcz * CHUNKS + lcx] & 0x0F;
    }

    public ResourceKey<Biome> biomeOfChunk(int lcx, int lcz) {
        short i = chunkBiome[lcz * CHUNKS + lcx];
        return i < 0 || i >= biomePalette.size() ? null : biomePalette.get(i);
    }

    /**
     * The sides of the chunk written last whose edge columns changed height or kind (bits: 1 north, 2 south, 4 west,
     * 8 east); 0 for a chunk new to the map (its neighbours are redone for their missing edge). The neighbours on those
     * sides were shaded with the old edge (relief, contours, coast rim) and are mapped again.
     */
    int changedEdges;

    /** The sides of a chunk that a column at (x, z) within it lies on (see {@link #changedEdges}). */
    static int edgeBits(int x, int z) {
        return (z == 0 ? 1 : 0) | (z == 15 ? 2 : 0) | (x == 0 ? 4 : 0) | (x == 15 ? 8 : 0);
    }

    /**
     * Writes a shaded chunk (16x16 ABGR pixels + heights + flags) into this tile. Returns whether anything changed:
     * chunks around the player are re-sampled every second, and an unchanged one must not trigger a texture upload,
     * a light rebuild, a disk save or a minimap refresh. With {@code merge} only the known columns of the chunk are
     * written.
     */
    boolean applyChunk(int lcx, int lcz, int[] abgr, short[] h, byte[] f, byte[] l, int neighbourMask, ResourceKey<Biome> biome, boolean merge) {
        int x0 = lcx << 4, z0 = lcz << 4;
        boolean pixels = false, lit = false, data = false;
        boolean known = (chunkState[lcz * CHUNKS + lcx] & 0x80) != 0;
        changedEdges = 0;
        // A chunk not on the map yet has nothing to compare with: its pixels go in without reading the old ones first
        // (the far land lays thousands of new cells while it fills the map, 3% of the game's thread).
        boolean fresh = !known && !merge;
        if (fresh) pixels = true;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int i = z * 16 + x, ti = idx(x0 + x, z0 + z);
                if (merge && (f[i] & FLAG_KNOWN) == 0) continue;
                if (fresh) {
                    image.setPixelABGR(x0 + x, z0 + z, abgr[i]);
                } else if (Pixels.abgr(image, x0 + x, z0 + z) != abgr[i]) {
                    image.setPixelABGR(x0 + x, z0 + z, abgr[i]);
                    pixels = true;
                }
                if (heights[ti] != h[i] || flags[ti] != f[i]) {
                    if (known) changedEdges |= edgeBits(x, z);
                    heights[ti] = h[i];
                    flags[ti] = f[i];
                    data = true;
                }
                if (light[ti] != l[i]) {
                    if (light[ti] > 0) litColumns--;
                    light[ti] = l[i];
                    if (l[i] > 0) litColumns++;
                    lit = true;
                }
            }
        }
        int ci = lcz * CHUNKS + lcx;
        if ((chunkState[ci] & 0x80) == 0) chunkCount++;
        byte state = (byte) (0x80 | (neighbourMask & 0x0F));
        if (chunkState[ci] != state) {
            chunkState[ci] = state;
            data = true;
        }
        if (biome != null) {
            int bi = biomePalette.indexOf(biome);
            if (bi < 0) {
                biomePalette.add(biome);
                bi = biomePalette.size() - 1;
            }
            if (chunkBiome[ci] != bi) {
                chunkBiome[ci] = (short) bi;
                data = true;
            }
        }
        if (pixels) {
            gpuDirty = true;
            edge.chunkChanged(lcx, lcz); // its part of a kept baked copy is laid again
        }
        if (pixels || lit) lightDirty = true; // the light layer is tinted with the tile colours
        boolean changed = pixels || lit || data;
        if (changed) diskDirty = true;
        return changed;
    }

    // ------------------------------------------------------------ GPU

    /**
     * The region's texture, uploading pending changes if {@code allowUpload}; null if not yet available. Sampled with
     * clamped edges (samples at the very edge wrapped to the opposite, often unexplored, side as 1px seams between
     * regions), smoothed or sharp as {@link #setFilter} says.
     */
    public Tex tex(boolean allowUpload) {
        RenderSystem.assertOnRenderThread();
        if (!edge.ready()) allowUpload = false;
        if (farStep > 0) return farTex(allowUpload);
        if (texture == null) {
            if (!allowUpload) return null;
            texture = new GpuImage("Teyvat Cartographia region", shown());
            edge.uploadField();
            gpuDirty = false;
            maskedAt = RevealMask.version();
        } else if ((gpuDirty || maskStale()) && allowUpload) {
            texture.upload(shown());
            edge.uploadField();
            gpuDirty = false;
            maskedAt = RevealMask.version();
        }
        return texture.tex(linear);
    }

    /** The picture as it goes to the GPU: with its baked outline, and masked around the stones ({@link RevealMask}). */
    private NativeImage shown() {
        NativeImage picture = edge.baked() ? edge.overKept(image) : image;
        return revealable && RevealMask.on() ? RevealMask.masked(picture, blockX0(), blockZ0(), 1) : picture;
    }

    /** Whether what {@link RevealMask} lets show changed since the picture went to the GPU. */
    private boolean maskStale() {
        return revealable && maskedAt != RevealMask.version();
    }

    /** A far picture as {@link FarTint} lays it: what it keeps never goes to the GPU as it is. */
    private Tex farTex(boolean allowUpload) {
        int version = FarTint.version();
        if (texture == null) {
            if (!allowUpload) return null;
            texture = new GpuImage("Teyvat Cartographia far land", FarTint.tinted(image, tx, tz, farStep));
            tintedAt = version;
            gpuDirty = false;
        } else if ((gpuDirty || tintedAt != version) && allowUpload) {
            texture.upload(FarTint.tinted(image, tx, tz, farStep));
            tintedAt = version;
            gpuDirty = false;
        }
        return texture.tex(linear);
    }

    /** Whether {@link net.tapacywka.teyvatcartographia.render.EdgeShader} draws this picture's outline, from {@link #edgeField}. */
    public boolean edgeByShader() {
        return edge.byShader();
    }

    public Tex edgeField() {
        return edge.fieldTex();
    }

    /** What {@link net.tapacywka.teyvatcartographia.render.EdgeShader} draws of the outline. */
    public int edgeMode() {
        return edge.shaderMode();
    }

    public boolean needsUpload() {
        return texture == null || gpuDirty || farStep > 0 && tintedAt != FarTint.version() || farStep == 0 && maskStale();
    }

    private boolean linear, lightLinear;

    public void setFilter(boolean blur) {
        linear = blur;
    }


    public boolean hasLight() {
        return litColumns > 0;
    }

    /** Whether {@link #lightTex} would build or upload the light texture. */
    public boolean lightNeedsUpload() {
        return litColumns > 0 && (lightTexture == null || lightDirty || lightMaskStale());
    }

    private boolean lightMaskStale() {
        return revealable && lightMaskedAt != RevealMask.version();
    }

    /**
     * Texture of the lit pixels: tile colour with alpha from the block light level, slightly warmed. Drawn over the
     * night-darkened map it brings back the day colours around torches, lava etc. Null if none or not yet uploaded.
     */
    public Tex lightTex(boolean allowUpload) {
        RenderSystem.assertOnRenderThread();
        if (litColumns <= 0) return null;
        if (lightTexture != null && !lightDirty && !lightMaskStale()) return lightTexture.tex(lightLinear);
        if (!allowUpload) return lightTexture == null ? null : lightTexture.tex(lightLinear);
        if (lightImage == null) lightImage = new NativeImage(SIZE, SIZE, true);
        boolean masked = revealable && RevealMask.on();
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int lv = light[idx(x, z)];
                if (lv <= 0) {
                    lightImage.setPixelABGR(x, z, 0);
                    continue;
                }
                int c = Pixels.abgr(image, x, z); // ABGR
                float a = LIGHT_ALPHA[Math.min(15, lv)] * ((c >>> 24) / 255f) * edge.share(idx(x, z));
                if (masked) a *= RevealMask.shownAt(blockX0() + x + 0.5, blockZ0() + z + 0.5);
                int r = c & 0xFF, gr = (c >> 8) & 0xFF, b = (c >> 16) & 0xFF;
                float warm = 0.26f * a; // torch-light warmth
                r = (int) (r + (255 - r) * warm);
                gr = (int) (gr + (214 - gr) * warm * 0.8f);
                b = (int) (b * (1 - warm * 0.5f));
                lightImage.setPixelABGR(x, z, ((int) (a * 255) << 24) | (b << 16) | (gr << 8) | r);
            }
        }
        if (lightTexture == null) lightTexture = new GpuImage("Teyvat Cartographia region light", lightImage);
        else lightTexture.upload(lightImage);
        lightDirty = false;
        lightMaskedAt = RevealMask.version();
        return lightTexture.tex(lightLinear);
    }

    /** Light level 0..15 to overlay opacity: gentle falloff, like in-game (precomputed; the overlay has 65536 pixels). */
    private static final float[] LIGHT_ALPHA = new float[16];

    static {
        for (int lv = 0; lv < 16; lv++) LIGHT_ALPHA[lv] = (float) Math.pow(Math.min(1f, lv / 12f), 0.9f);
    }

    public void setLightFilter(boolean blur) {
        lightLinear = blur;
    }

    /** Frees GPU and native memory. The tile must not be used afterwards. */
    void release() {
        if (texture != null) {
            texture.close();
            texture = null;
        }
        if (lightTexture != null) {
            lightTexture.close();
            lightTexture = null;
        }
        if (lightImage != null) {
            lightImage.close();
            lightImage = null;
        }
        edge.free();
        image.close();
    }

    /** Deep copy of the persistent data for asynchronous saving. */
    TileSnapshot snapshot() {
        NativeImage copy = new NativeImage(SIZE, SIZE, false);
        copy.copyFrom(image);
        return new TileSnapshot(tx, tz, copy, heights.clone(), flags.clone(), light.clone(), chunkState.clone(), chunkBiome.clone(),
                Collections.unmodifiableList(new ArrayList<>(biomePalette)));
    }

    /** The region again from a copy whose write failed (it takes the copy's picture), unsaved so it is written again. */
    static MapTile restore(TileSnapshot s) {
        MapTile t = new MapTile(s.tx(), s.tz(), s.image(), s.heights(), s.flags(), s.light(), s.chunkState(), s.chunkBiome());
        t.biomePalette.addAll(s.biomePalette());
        t.gpuDirty = true;
        t.diskDirty = true;
        return t;
    }

    record TileSnapshot(int tx, int tz, NativeImage image, short[] heights, byte[] flags, byte[] light, byte[] chunkState,
                        short[] chunkBiome, List<ResourceKey<Biome>> biomePalette) {}
}
