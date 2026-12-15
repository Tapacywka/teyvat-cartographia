package net.tapacywka.teyvatcartographia.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.tapacywka.teyvatcartographia.TeyvatCartographia;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds the wild waystones of Waystones not seen yet within the circle of an activated one, in single player, from the
 * world's own rules and nothing of its chunks: Waystones' own rule for where a wild waystone goes
 * ({@link WaystoneLandRules#wildChunk}), and the generator's heights for whether it stands there (on dry ground). So
 * activating a stone shows the next ones, as the statues of a region in the games this is modelled on. On its own
 * thread; the generator's formulas take any thread, as the game's own world generation does.
 * <p>
 * Not the waystones of villages: a village can only be told by laying it out, and Waystones keeps every village
 * waystone laid out in a set of its own, and places no other within 100 blocks of one there. A village laid out here
 * would take its real waystone's place, and the world would get none. They show once seen.
 */
final class WaystoneFinder {
    private WaystoneFinder() {}

    /** The circles searched this visit (centre and radius): each once. */
    private static final Set<String> SEARCHED = new HashSet<>();
    // Each world owns its completion queue. A late task can only publish into its old queue.
    private static final class Visit {
        final ConcurrentLinkedQueue<List<WaystonesCompat.Stone>> done = new ConcurrentLinkedQueue<>();
        volatile boolean failed;
    }
    private static ExecutorService thread;
    private static Visit visit = new Visit();

    /** Every tick in single player: what was found taken in, a search started for each new circle of an activated stone. */
    static void tick(ServerLevel overworld, List<BlockPos> active, double radius) {
        List<WaystonesCompat.Stone> found;
        while ((found = visit.done.poll()) != null) WaystonesCompat.found(Level.OVERWORLD, found);
        if (visit.failed) return;
        for (BlockPos p : active) {
            if (!SEARCHED.add(p.getX() + "," + p.getZ() + "," + radius)) continue;
            if (thread == null) {
                thread = Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "TeyvatCartographia-Waystones");
                    t.setDaemon(true);
                    t.setPriority(Thread.MIN_PRIORITY);
                    return t;
                });
            }
            Visit at = visit;
            thread.execute(() -> {
                try {
                    List<WaystonesCompat.Stone> stones = search(overworld, p.getX() + 0.5, p.getZ() + 0.5, radius);
                    at.done.add(stones);
                } catch (Exception | LinkageError e) {
                    // A mod's generator that does not take this: only the stones seen show.
                    if (!at.failed) TeyvatCartographia.LOGGER.warn("Waystones: the stones around an activated one could not be found", e);
                    at.failed = true;
                }
            });
        }
    }

    /** Leaving the world: what is searched or on its way is forgotten. */
    static void forget() {
        visit = new Visit();
        SEARCHED.clear();
        if (thread != null) thread.shutdownNow();
        thread = null;
    }

    /** The wild waystones within {@code radius} blocks of (x, z). */
    static List<WaystonesCompat.Stone> search(ServerLevel level, double x, double z, double radius) {
        List<WaystonesCompat.Stone> out = new ArrayList<>();
        Settings settings = Settings.read();
        if (!settings.wildInOverworld) return out;
        ServerChunkCache cache = level.getChunkSource();
        ChunkGenerator generator = cache.getGenerator();
        for (int[] c : WaystoneLandRules.wildChunks(level.getSeed(), x, z, radius, settings.chunksBetween)) {
            if (Thread.currentThread().isInterrupted()) return List.of();
            int bx = c[0] * 16, bz = c[1] * 16;
            int floor = generator.getFirstOccupiedHeight(bx, bz, Heightmap.Types.OCEAN_FLOOR_WG, level, cache.randomState());
            int surface = generator.getFirstOccupiedHeight(bx, bz, Heightmap.Types.WORLD_SURFACE_WG, level, cache.randomState());
            if (WaystoneLandRules.dry(floor, surface)) out.add(new WaystonesCompat.Stone(Level.OVERWORLD, new BlockPos(bx, floor, bz),
                    WaystonesCompat.Kind.WAYSTONE, false, null, null));
        }
        return out;
    }

    /** What Waystones' own settings say of its wild waystones (read from it by reflection; its defaults if that fails). */
    private record Settings(int chunksBetween, boolean wildInOverworld) {
        static Settings read() {
            try {
                Object data = Class.forName("net.blay09.mods.waystones.config.WaystonesConfig").getMethod("getActive").invoke(null);
                Object gen = field(data, "worldGen");
                int between = (Integer) field(gen, "chunksBetweenWildWaystones");
                Set<?> allow = (Set<?>) field(gen, "wildWaystonesDimensionAllowList"), deny = (Set<?>) field(gen, "wildWaystonesDimensionDenyList");
                String overworld = Level.OVERWORLD.identifier().toString();
                return new Settings(between, (allow.isEmpty() || contains(allow, overworld)) && !contains(deny, overworld));
            } catch (ReflectiveOperationException | RuntimeException e) {
                return new Settings(25, true);
            }
        }

        private static boolean contains(Set<?> set, String id) {
            String path = id.substring(id.indexOf(':') + 1);
            for (Object o : set) {
                String s = String.valueOf(o);
                if (s.equals(id) || s.equals(path)) return true;
            }
            return false;
        }

        private static Object field(Object o, String name) throws ReflectiveOperationException {
            Field f = o.getClass().getField(name);
            return f.get(o);
        }
    }
}
