package net.tapacywka.teyvatcartographia.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.tapacywka.teyvatcartographia.map.data.FarTint;
import net.tapacywka.teyvatcartographia.marker.Marker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The land around the stones of Waystones: where wild waystones stand, the circles, stones found by the rules. */
class WaystoneLandRulesTest {
    @AfterEach
    void forget() {
        WaystonesCompat.clearForTest();
    }

    /** Waystones' own rule, written out as its bytecode reads, against which the rule here is checked. */
    private static boolean waystonesOwn(long seed, int blockX, int blockZ, int n) {
        int half = (int) Math.ceil(n / 2f);
        int cx = blockX / 16, cz = blockZ / 16;
        Random r = new Random(seed * (long) (blockX / 16 * half) * (long) (blockZ / 16 * half));
        int a = r.nextInt(half), b = r.nextInt(half);
        return (cx + a) % n == 0 && (cz + b) % n == 0;
    }

    @Test
    void wildWaystonesFollowWaystonesOwnRule() {
        long seed = 1234567890123L;
        for (int cz = -60; cz <= 60; cz++) {
            for (int cx = -60; cx <= 60; cx++) {
                assertEquals(waystonesOwn(seed, cx * 16, cz * 16, 25), WaystoneLandRules.wildChunk(seed, cx, cz, 25), cx + ", " + cz);
            }
        }
    }

    @Test
    void aboutOneWildWaystoneInEverySquareOfTheSpacing() {
        int n = 0;
        for (int cz = 0; cz < 250; cz++) for (int cx = 0; cx < 250; cx++) if (WaystoneLandRules.wildChunk(42L, cx, cz, 25)) n++;
        // 10 x 10 squares of 25 chunks: one each, give or take where an offset lands.
        assertTrue(n >= 70 && n <= 130, "found " + n);
        assertFalse(WaystoneLandRules.wildChunk(42L, 0, 0, 0), "0: no wild waystones");
    }

    @Test
    void wildChunksAreThoseOfTheRuleWithinTheCircle() {
        long seed = 99L;
        List<int[]> found = WaystoneLandRules.wildChunks(seed, 100, -300, 1024, 25);
        assertFalse(found.isEmpty());
        int count = 0;
        for (int cz = -100; cz <= 100; cz++) {
            for (int cx = -100; cx <= 100; cx++) {
                if (WaystoneLandRules.wildChunk(seed, cx, cz, 25) && Math.hypot(cx * 16.0 - 100, cz * 16.0 + 300) <= 1024) count++;
            }
        }
        assertEquals(count, found.size());
    }

    @Test
    void aWildWaystoneNeedsDryGround() {
        assertTrue(WaystoneLandRules.dry(70, 70), "grass under the sky");
        assertFalse(WaystoneLandRules.dry(52, 63), "the floor of the sea");
    }

    @Test
    void activeStonesGetColourTheOthersGrey() {
        BlockPos a = new BlockPos(0, 70, 0), b = new BlockPos(300, 70, 0);
        List<FarTint.Circle> circles = WaystoneLandRules.circles(List.of(a), List.of(a, b), 512);
        assertEquals(2, circles.size(), "a stone both active and seen counts once, as active");
        assertTrue(circles.get(0).active());
        assertEquals(0.5, circles.get(0).x());
        assertFalse(circles.get(1).active());
        assertEquals(512, circles.get(1).radius());
    }

    @Test
    void predictionsFollowCurrentRadiusAndActivation() {
        var active = stone(0, 0);
        var predicted = stone(300, 0);
        var found = java.util.Map.of(predicted.key(), predicted);
        assertEquals(List.of(predicted), WaystonesCompat.shownFound(Level.OVERWORLD, null, found, List.of(active), 512));
        assertTrue(WaystonesCompat.shownFound(Level.OVERWORLD, null, found, List.of(active), 256).isEmpty());
        assertTrue(WaystonesCompat.shownFound(Level.OVERWORLD, null, found, List.of(), 512).isEmpty());
    }

    @Test
    void aStoneFoundNearAKnownOneIsThatOne() {
        WaystonesCompat.Stone seen = new WaystonesCompat.Stone(Level.OVERWORLD, new BlockPos(1000, 70, 0), WaystonesCompat.Kind.WAYSTONE, false, null, null);
        WaystonesCompat.seenForTest(seen);
        WaystonesCompat.Stone active = new WaystonesCompat.Stone(Level.OVERWORLD, new BlockPos(0, 70, 0), WaystonesCompat.Kind.WAYSTONE, false, UUID.randomUUID(), "Home");
        WaystonesCompat.listReceived("waystones:waystone", List.of(active));
        WaystonesCompat.found(Level.OVERWORLD, List.of(
                stone(1020, 10),   // the seen one, a little off
                stone(30, -20),    // the active one
                stone(400, 400))); // a new one
        List<Marker> markers = WaystonesCompat.markersForTest(Level.OVERWORLD);
        assertEquals(3, markers.size(), "the active, the seen and the one new stone");
        assertTrue(markers.stream().anyMatch(m -> m.x == 400 && m.inactive));
        List<BlockPos> on = new java.util.ArrayList<>(), off = new java.util.ArrayList<>();
        WaystonesCompat.places(Level.OVERWORLD, on, off);
        assertEquals(List.of(active.pos()), on);
        assertEquals(2, off.size());
    }

    private static WaystonesCompat.Stone stone(int x, int z) {
        return new WaystonesCompat.Stone(Level.OVERWORLD, new BlockPos(x, 64, z), WaystonesCompat.Kind.WAYSTONE, false, null, null);
    }
}
