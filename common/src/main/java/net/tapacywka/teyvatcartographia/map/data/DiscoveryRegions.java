package net.tapacywka.teyvatcartographia.map.data;

import net.tapacywka.teyvatcartographia.TeyvatCartographia;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Per-world geometry shared by the explored map and the biome preview. Activation only changes presentation. */
public final class DiscoveryRegions implements AutoCloseable {
    public static final double ISLAND_REACH = 2;
    public enum Shape { NATURAL_REGIONS, ISLAND, CIRCLE }

    private record Key(double x, double z, double radius, Shape shape) {}
    private final Map<Key, CompletableFuture<Island>> cache = new HashMap<>();
    private ExecutorService worker;
    private List<FarTint.Circle> previous = List.of();
    private Shape mode;

    List<FarTint.Circle> resolve(List<FarTint.Circle> points, Shape shape, Island.Land land) {
        if (points.isEmpty()) {
            if (worker != null) close();
            return points;
        }
        if (mode != shape || !previous.isEmpty() && points.getFirst().radius() != previous.getFirst().radius()) {
            close();
            mode = shape;
        }
        if (shape == Shape.CIRCLE || shape == Shape.ISLAND && land == null) return points;
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(r, "TeyvatCartographia-Regions");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });
        }
        boolean changed = !previous.equals(points);
        List<FarTint.Circle> out = new ArrayList<>(points.size());
        for (FarTint.Circle point : points) {
            Key key = new Key(point.x(), point.z(), point.radius(), shape);
            var result = cache.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(() -> calculate(k, land), worker));
            Island mask = result.getNow(null);
            if (mask != null) out.add(mask.empty() ? point : point.with(mask));
        }
        if (changed) {
            previous = List.copyOf(points);
            if (cache.size() > points.size()) {
                var wanted = new java.util.HashSet<Key>();
                for (var p : points) wanted.add(new Key(p.x(), p.z(), p.radius(), shape));
                cache.entrySet().removeIf(entry -> {
                    if (wanted.contains(entry.getKey())) return false;
                    entry.getValue().cancel(false);
                    return true;
                });
            }
        }
        return out;
    }

    private static Island calculate(Key key, Island.Land land) {
        try {
            return key.shape == Shape.ISLAND ? Island.of(land, key.x, key.z, ISLAND_REACH * key.radius)
                    : Island.natural(land, key.x, key.z, key.radius);
        } catch (CancellationException cancelled) {
            throw cancelled;
        } catch (RuntimeException | LinkageError failure) {
            TeyvatCartographia.LOGGER.warn("Cannot sample terrain for a map region, using coordinate boundaries", failure);
            return Island.natural(null, key.x, key.z, key.radius);
        }
    }

    @Override
    public void close() {
        if (worker != null) worker.shutdownNow();
        worker = null;
        cache.clear();
        previous = List.of();
    }
}
