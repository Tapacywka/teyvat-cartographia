package net.tapacywka.teyvatcartographia.map.data;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.tapacywka.teyvatcartographia.TeyvatCartographia;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * Land or water from the world's own generator, without making a chunk (measured by the
 * suite's category farland): only the generator's formulas are asked, nothing of the world, so any thread may ask, also
 * after the world closed. No reflection by name: on Fabric the game's names differ in a released game.
 * <p>
 * The density around the sea (about 30 microseconds) is asked every {@link FarLandRules#FINE} blocks and blended between
 * (99.38% of the columns as the real map), the same answers for every level, and asked there
 * only near a coast: the corners of each {@link FarLandRules#SQUARE} first, and between them only where they are not
 * all sure of one thing ({@link FarLandRules#sure}). Carvers, structures and features are not seen (a spring's stream,
 * a village's farms), nor ice on the water.
 */
final class FarLandSource {
    /** The density before caves over which the game counts a place as solid ({@code NoiseChunk.computePreliminarySurfaceLevel}). */
    private static final float SOLID = 0.390625f;

    private final DensityFunction density, softDensity;
    private final NoiseRouter router;
    private final Climate.Sampler worldSampler;
    private final BiomeSource biomes;
    private final int topQuart;
    /** The colours of the biomes asked so far, every {@link #BIOME_GRID} blocks (4 MB). */
    private final Answers colours = new Answers(10, 9);
    /** The biomes are asked every so many blocks: their shapes are far coarser than a pixel of the far land. */
    static final int BIOME_GRID = 16;
    private final int below, above, higher;
    private final double blend;
    private final ThreadLocal<Scratch> scratch = ThreadLocal.withInitial(Scratch::new);
    /**
     * Made by the first thread that asks ({@link #answers()}): made with the source it was filled on the game's thread,
     * a frame of 13 ms when the far land came on.
     */
    private volatile Answers answers;
    private final LongAdder asked = new LongAdder();
    /**
     * The world's densities were compiled by a mod into classes of its own, which take no parts of others (C2ME: "cannot
     * be cast to IFastCacheLike"): the threads copy the functions they were made from.
     */
    private volatile boolean compiled;
    /** How the densities are asked, said once: 0 not yet, 1 copied, 2 as they are. */
    private volatile int told;

    /** What a thread keeps between cells, and its way of asking. */
    private final class Scratch implements FarLandRules.Grid {
        final float[] square = new float[FarLandRules.SIDE * FarLandRules.SIDE], around = new float[8];
        final Place place = new Place();
        /** The thread's own copies of the densities ({@link Columns}), or the densities as they are. */
        final DensityFunction density, soft;
        /** The thread's own way of asking the biomes, through the same copies. */
        final Climate.Sampler sampler;

        Scratch() {
            Columns columns = new Columns();
            DensityFunction d = copy(FarLandSource.this.density, columns), s = d == null ? null : copy(softDensity, columns);
            if (d == null || s == null) {
                // Slower, but the same answers.
                d = FarLandSource.this.density;
                s = softDensity;
                if (told != 2) TeyvatCartographia.LOGGER.info("The far land asks the world's densities as they are, a part per column anew");
                told = 2;
            } else if (told == 0) {
                told = 1;
                if (compiled) TeyvatCartographia.LOGGER.info("The far land asks the densities the world's compiled ones were made from");
            }
            density = d;
            soft = s;
            sampler = sampler(columns);
        }

        @Override
        public float asked(int gx, int gz) {
            Answers answers = answers();
            float v = answers.get(gx, gz);
            if (!Float.isNaN(v)) return v;
            v = value(this, gx * FarLandRules.FINE, gz * FarLandRules.FINE);
            answers.put(gx, gz, v);
            asked.increment();
            return v;
        }
    }

    /** The table of answers, made once by whichever thread asks first. */
    private Answers answers() {
        Answers a = answers;
        if (a == null) {
            synchronized (this) {
                a = answers;
                if (a == null) answers = a = new Answers();
            }
        }
        return a;
    }

    /** A thread's own copy of {@code f} ({@link Columns}), or of the function a mod compiled it from; null if neither. */
    private DensityFunction copy(DensityFunction f, Columns columns) {
        if (!compiled) {
            try {
                return f.mapAll(columns);
            } catch (RuntimeException | LinkageError e) {
                compiled = true;
            }
        }
        DensityFunction original = original(f);
        if (original == null) return null;
        try {
            return original.mapAll(columns);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * The function a mod's compiled density was made from: C2ME keeps it as a supplier, for the blending of old chunks.
     * Found by the field's type, so no name of the mod's is needed; null when there is none or it is closed to us.
     */
    private static DensityFunction original(DensityFunction f) {
        for (Class<?> c = f.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType() != Supplier.class) continue;
                try {
                    field.setAccessible(true);
                    if (field.get(f) instanceof Supplier<?> s && s.get() instanceof DensityFunction d && d != f) return d;
                } catch (RuntimeException | ReflectiveOperationException e) {
                    // not open to us: the next field
                }
            }
        }
        return null;
    }

    /**
     * Makes each part the game keeps per column ({@code flat_cache}, {@code cache_2d}: the continents, the erosion, the
     * splines of the height) one that keeps its last answer, parts alike one part: the five densities of a place all ask
     * them at one column, and the game's own densities, asked outside a chunk, worked them out anew each time. Measured
     * by the trial: 15.7 microseconds a question in place of 91.7, not a pixel otherwise. For one thread: the
     * copies hold what they last worked out.
     */
    private static final class Columns implements DensityFunction.Visitor {
        private final Map<DensityFunction, DensityFunction> made = new HashMap<>();

        @Override
        public DensityFunction apply(DensityFunction f) {
            if (f instanceof DensityFunctions.MarkerOrMarked m && perColumn(m)) return made.computeIfAbsent(m, k -> new LastColumn(m.wrapped()));
            return f;
        }

        private static boolean perColumn(DensityFunctions.MarkerOrMarked m) {
            Object type = m.type(); // its class is the game's own
            String name = type instanceof StringRepresentable s ? s.getSerializedName() : "";
            return name.equals("flat_cache") || name.equals("cache_2d");
        }
    }

    /** A part of a density that depends on x and z alone, keeping its answer for the last column asked. */
    private static final class LastColumn implements DensityFunction.SimpleFunction {
        private final DensityFunction wrapped;
        private int x, z;
        private boolean known;
        private double value;

        LastColumn(DensityFunction wrapped) {
            this.wrapped = wrapped;
        }

        @Override
        public double compute(DensityFunction.FunctionContext c) {
            int cx = c.blockX(), cz = c.blockZ();
            if (!known || cx != x || cz != z) {
                value = wrapped.compute(c);
                x = cx;
                z = cz;
                known = true;
            }
            return value;
        }

        @Override
        public double minValue() {
            return wrapped.minValue();
        }

        @Override
        public double maxValue() {
            return wrapped.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return wrapped.codec();
        }
    }

    /** A place to ask a density at, written over for each question: a new one for each would be thousands a second. */
    private static final class Place implements DensityFunction.FunctionContext {
        int x, y, z;

        @Override
        public int blockX() {
            return x;
        }

        @Override
        public int blockY() {
            return y;
        }

        @Override
        public int blockZ() {
            return z;
        }
    }

    /**
     * The answers asked so far, shared by the threads (cells side by side, and every level, ask the same places): one
     * slot for each place of a window of 2048 x 1024 answers (16 384 x 8 192 blocks, in turn over the world), which a
     * place as far on takes over. A slot holds the rest of the place's coordinates and its answer, written and read whole,
     * so a thread never reads half of another's. 16 MB, for the life of the world.
     */
    private static final class Answers {
        private final int bitsX, bitsZ;
        private static final VarHandle SLOT = MethodHandles.arrayElementVarHandle(long[].class);
        /** No place: its upper half is more than any place's rest (25 bits). */
        private static final long EMPTY = -1L;
        private final long[] slots;

        Answers() {
            this(11, 10);
        }

        Answers(int bitsX, int bitsZ) {
            this.bitsX = bitsX;
            this.bitsZ = bitsZ;
            slots = new long[1 << bitsX + bitsZ];
            Arrays.fill(slots, EMPTY);
        }

        /** Whether a place has a slot: the rest of its coordinates must fit in 12 and 13 bits (the world border is far within). */
        private boolean fits(int gx, int gz) {
            int hx = gx >> bitsX, hz = gz >> bitsZ;
            return hx >= -2048 && hx < 2048 && hz >= -4096 && hz < 4096;
        }

        private int index(int gx, int gz) {
            return gx & (1 << bitsX) - 1 | (gz & (1 << bitsZ) - 1) << bitsX;
        }

        private long rest(int gx, int gz) {
            return (gx >> bitsX & 0xFFF | (gz >> bitsZ & 0x1FFF) << 12) & 0xFFFFFFFFL;
        }

        /** The answer at a place, NaN when it is not kept. */
        float get(int gx, int gz) {
            if (!fits(gx, gz)) return Float.NaN;
            long v = (long) SLOT.getOpaque(slots, index(gx, gz));
            return v >>> 32 == rest(gx, gz) ? Float.intBitsToFloat((int) v) : Float.NaN;
        }

        void put(int gx, int gz, float value) {
            if (fits(gx, gz)) SLOT.setOpaque(slots, index(gx, gz), rest(gx, gz) << 32 | Float.floatToRawIntBits(value) & 0xFFFFFFFFL);
        }
    }

    /** A sampler of the biomes over this thread's copies of the climate's parts; the world's own where they cannot be copied. */
    private Climate.Sampler sampler(Columns columns) {
        NoiseRouter r = router;
        DensityFunction[] parts = {r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges()};
        for (int i = 0; i < parts.length; i++) {
            parts[i] = copy(parts[i], columns);
            if (parts[i] == null) return worldSampler;
        }
        return new Climate.Sampler(parts[0], parts[1], parts[2], parts[3], parts[4], parts[5], worldSampler.spawnTarget());
    }

    /** For a dimension whose generator works from noise; null for others (a flat world, a mod's own generator). */
    static FarLandSource of(ServerLevel level) {
        ServerChunkCache cache = level.getChunkSource();
        return cache.getGenerator() instanceof NoiseBasedChunkGenerator generator ? new FarLandSource(generator, cache.randomState(), level) : null;
    }

    private FarLandSource(NoiseBasedChunkGenerator generator, RandomState random, ServerLevel level) {
        NoiseGeneratorSettings noise = generator.generatorSettings().value();
        NoiseSettings whole = noise.noiseSettings().clampToHeightAccessor(level);
        int sea = noise.seaLevel(), cell = whole.getCellHeight();
        router = random.router();
        worldSampler = random.sampler();
        biomes = generator.getBiomeSource();
        // High over any land: the biomes of the surface, never a cave's (asked at the sea, inland they were caves).
        topQuart = QuartPos.fromBlock(level.getMaxBuildHeight() - 1);
        density = random.router().finalDensity();
        softDensity = random.router().initialDensityWithoutJaggedness();
        // The top of the sea lies between the heights of two cell corners, which the game itself blends between.
        below = Math.floorDiv(sea - 1, cell) * cell;
        above = below + cell;
        higher = above + cell;
        blend = (sea - 1 - below) / (double) cell;
    }

    /**
     * Whether there is land at grid point (gx, gz) of {@link Island#CELL} blocks, a corner of the far land's sure squares:
     * one answer of the shared table, so the island and the far land ask each place once. Any thread.
     */
    boolean land(int gx, int gz) {
        int per = Island.CELL / FarLandRules.FINE;
        return scratch.get().asked(gx * per, gz * per) > 0;
    }

    /** Places asked of the generator since it started. */
    long questions() {
        return asked.sum();
    }

    /**
     * The colour of the land's biome at a place, 0xRRGGBB ({@link FarBiomeColour}): the biome of the surface every
     * {@link #BIOME_GRID} blocks, each place asked once for every level.
     */
    int colour(double x, double z) {
        int gx = (int) Math.floor(x / BIOME_GRID), gz = (int) Math.floor(z / BIOME_GRID);
        float kept = colours.get(gx, gz);
        if (!Float.isNaN(kept)) return Float.floatToRawIntBits(kept);
        Holder<Biome> biome = biomes.getNoiseBiome(QuartPos.fromBlock(gx * BIOME_GRID + BIOME_GRID / 2), topQuart,
                QuartPos.fromBlock(gz * BIOME_GRID + BIOME_GRID / 2), scratch.get().sampler);
        int rgb = FarBiomeColour.of(biome);
        colours.put(gx, gz, Float.intBitsToFloat(rgb)); // 24 bits: never a NaN
        return rgb;
    }

    /** The mask of cell (x, z) of a level with pixels of {@code step} blocks ({@link FarLandRules#cell}). */
    long[] cell(int x, int z, int step) {
        Scratch s = scratch.get();
        return FarLandRules.cell(s, x, z, step, s.square, s.around);
    }

    /**
     * Over 0 on land: the highest of the density at the top of the sea, the density a cell higher (a cave at sea level
     * with rock over it) and the density before caves over the game's line (a wide cave: the two alone drew false lakes).
     */
    private float value(Scratch s, int x, int z) {
        Place p = s.place;
        p.x = x;
        p.z = z;
        double soft = atSea(s.soft, p) - SOLID;
        if (soft > FarLandRules.MARGIN) return (float) soft; // land for sure: the dearer density need not be asked
        double sea = atSea(s.density, p);
        p.y = higher;
        return (float) Math.max(soft, Math.max(sea, s.density.compute(p)));
    }

    /** A density at the top of the sea. */
    private double atSea(DensityFunction f, Place p) {
        p.y = below;
        double low = f.compute(p);
        p.y = above;
        double high = f.compute(p);
        return low + (high - low) * blend;
    }
}
