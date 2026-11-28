package net.tapacywka.teyvatcartographia.map.data;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The island a stone of Waystones stands on, and the explored map shown only around activated stones. */
class IslandTest {
    private static final int C = Island.CELL;

    /** Land where the picture has '#', row by row from grid point (0, 0); water elsewhere. */
    private static Island.Land drawn(String... rows) {
        return (gx, gz) -> gz >= 0 && gz < rows.length && gx >= 0 && gx < rows[gz].length() && rows[gz].charAt(gx) == '#';
    }

    private static final String[] TWO_ISLANDS = {
            "..............",
            ".####....###..",
            ".####....###..",
            ".####....###..",
            "..............",
    };

    @Test
    void theIslandStopsAtWideWater() {
        Island i = Island.of(drawn(TWO_ISLANDS), 2 * C, 2 * C, 20 * C);
        assertEquals(1, i.weight(2 * C, 2 * C), 1e-6);
        assertEquals(1, i.weight(4 * C, 3 * C), 1e-6, "its own land to the coast");
        assertEquals(0, i.weight(10 * C, 2 * C), 1e-6, "the other island, four cells of water away");
    }

    @Test
    void narrowWaterDoesNotPartIt() {
        Island i = Island.of(drawn(
                "........",
                ".##.##..",
                ".##.##..",
                "........"), C, C, 20 * C);
        assertEquals(1, i.weight(5 * C, 2 * C), 1e-6, "past a river one cell wide");
    }

    @Test
    void itReachesNoFartherThanItsLimit() {
        String row = "#".repeat(40);
        Island i = Island.of(drawn(row, row, row), 0, C, 10 * C);
        assertEquals(1, i.weight(8 * C, C), 1e-6);
        assertEquals(0, i.weight(14 * C, C), 1e-6, "a continent is cut at the limit");
        assertTrue(i.touches(8 * C, 0, C));
        assertFalse(i.touches(20 * C, 0, C));
    }

    @Test
    void aStoneInTheSeaShowsNothing() {
        Island i = Island.of((gx, gz) -> false, 0, 0, 10 * C);
        assertTrue(i.empty());
        assertEquals(0, i.weight(0, 0), 1e-6);
    }

    @Test
    void eachPlaceIsAskedOnce() {
        Set<Long> asked = new HashSet<>();
        int[] repeats = {0};
        Island.of((gx, gz) -> {
            if (!asked.add((long) gx << 32 | gz & 0xFFFFFFFFL)) repeats[0]++;
            return Math.abs(gx) + Math.abs(gz) < 6;
        }, 0, 0, 12 * C);
        assertEquals(0, repeats[0]);
    }

    @Test
    void theFarLandTakesTheIslandsShape() {
        Island i = Island.of(drawn(TWO_ISLANDS), 2 * C, 2 * C, 20 * C);
        FarTint.Circle c = new FarTint.Circle(2 * C, 2 * C, 10 * C, true).with(i);
        assertEquals(20 * C, c.radius(), 1e-6, "as far as the island may reach");
        assertEquals(1, FarTint.inside(c, 3 * C, 2 * C), 1e-6);
        assertEquals(0, FarTint.inside(c, 10 * C, 2 * C), 1e-6, "inside the circle, but another island");
        assertTrue(FarTint.cellIn(List.of(c), 0, 0, 2));
        assertFalse(FarTint.cellIn(List.of(c), 10, 0, 2), "the far land is not worked out over the other island");
    }

    @Test
    void theMaskShowsOnlyActivatedStonesAreas() {
        FarTint.Circle activated = new FarTint.Circle(0, 0, 100, true), grey = new FarTint.Circle(1000, 0, 100, false);
        RevealMask.set(List.of(activated, grey));
        try {
            assertTrue(RevealMask.on());
            assertEquals(1, RevealMask.shownAt(0, 0), 1e-6);
            assertEquals(0, RevealMask.shownAt(1000, 0), 1e-6, "a stone not activated reveals nothing");
            assertEquals(0, RevealMask.shownAt(500, 0), 1e-6);
            int version = RevealMask.version();
            RevealMask.set(List.of(activated, grey));
            assertEquals(version, RevealMask.version(), "nothing changed: the pictures stay");
        } finally {
            RevealMask.set(null);
        }
        assertFalse(RevealMask.on());
        assertEquals(1, RevealMask.shownAt(1000, 0), 1e-6, "off: the whole map");
    }

    @Test
    void aMaskedPixelFadesWithItsAlpha() {
        int p = 200 << 24 | 0x336699;
        assertEquals(p, RevealMask.faded(p, 1));
        assertEquals(0, RevealMask.faded(p, 0));
        assertEquals(100 << 24 | 0x336699, RevealMask.faded(p, 0.5f));
    }
}
