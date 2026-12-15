package net.tapacywka.teyvatcartographia.map.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DiscoveryRegionsTest {
    @Test
    void wholeSmallIslandAcrossGridBoundariesButNotAnotherCoast() {
        Island.Land land = (x, z) -> Math.abs(z) <= 4 && (Math.abs(x) <= 7 || x >= 12);
        Island a = Island.natural(land, -224, 0, 256);
        Island b = Island.natural(land, 224, 0, 256);
        for (int x = -7; x <= 7; x++) {
            assertEquals(1f, a.weight(x * 32, 0));
            assertEquals(1f, b.weight(x * 32, 0));
        }
        assertEquals(0f, a.weight(384, 0));
    }

    @Test
    void continentalAndServerMasksAgreeAndHaveNoRadialCut() {
        for (int radius : new int[]{256, 512, 1024, 2048}) {
            Island continent = Island.natural((x, z) -> true, -320, -96, radius);
            Island server = Island.natural(null, -320, -96, radius);
            assertEquals(1f, server.weight(-320, -96));
            double min = Double.MAX_VALUE, max = 0;
            for (int degrees = 0; degrees < 360; degrees += 5) {
                double angle = Math.toRadians(degrees);
                int distance = 0;
                for (; distance <= radius * 4; distance += 16) {
                    double x = -320 + distance * Math.cos(angle), z = -96 + distance * Math.sin(angle);
                    float value = continent.weight(x, z);
                    assertEquals(value, server.weight(x, z));
                    if (value == 0) break;
                }
                min = Math.min(min, distance);
                max = Math.max(max, distance);
            }
            assertTrue(max < radius * 4);
            assertTrue(max - min > radius / 3.0);
        }
    }

    @Test
    void stoneOffshoreStillOpensTheMap() {
        Island mask = Island.natural((x, z) -> false, 7, -13, 512);
        assertEquals(1f, mask.weight(7, -13));
        assertEquals(0f, mask.weight(4096, 4096));
    }

    @Test
    void coastlineUsesClosestLandAndKeepsTheStoneVisible() {
        // The north-west corner is first in scan order, but the south-east coast is closer.
        Island mask = Island.natural((x, z) -> x == z && (x == -1 || x == 1 || x == 2), 15.5, 15.5, 256);
        assertEquals(1f, mask.weight(15.5, 15.5));
        assertEquals(1f, mask.weight(64, 64));
        assertEquals(0f, mask.weight(-64, -64));
        for (double x : new double[]{-15.5, 0.5, 15.5}) {
            for (double z : new double[]{-15.5, 0.5, 15.5}) {
                Island shore = Island.natural((gx, gz) -> gx < 0 && gz < 0, x, z, 256);
                assertEquals(1f, shore.weight(x, z));
            }
        }
    }

    @Test
    void coastalSliverJoinsOneMainlandRegionButCannotJumpAnOcean() {
        // At this location the stone's original Voronoi cell meets only two samples of the western shore.
        Island mask = Island.natural((x, z) -> x <= 0 || x >= 5, -7.5, -21.5, 512);
        assertEquals(1f, mask.weight(-7.5, -21.5));
        assertEquals(1f, mask.weight(-200, -200));
        assertEquals(0f, mask.weight(224, -32));
        assertEquals(0f, mask.weight(-1800, -32));
    }

    @Test
    void noLongGridAlignedCutsAtTheReportedScale() {
        Island mask = Island.natural(null, -7.5, -21.5, 256);
        for (int direction = 0; direction < 4; direction++) {
            int run = 0, previous = -1;
            for (int i = -800; i <= 800; i += 4) {
                int j = 800;
                for (; j >= 0; j -= 4) {
                    int d = direction >= 2 ? -j : j;
                    if (mask.weight(-8 + (direction % 2 == 0 ? i : d), -22 + (direction % 2 == 0 ? d : i)) >= 0.5f) break;
                }
                run = j < 0 ? 0 : previous == j ? run + 4 : 4;
                assertTrue(run < 128, "straight boundary of at least four terrain cells");
                previous = j;
            }
        }
    }

    @Test
    void contourSurvivesTileCullingAndReloadAtAllScales() {
        for (int radius : new int[]{256, 512, 1024, 2048}) {
            int x = -29980000, z = 29980000;
            Island mask = Island.natural(null, x, z, radius);
            Island reopened = Island.natural(null, x, z, radius);
            var point = new FarTint.Circle(x, z, radius, true).with(mask);
            var areas = List.of(point);
            java.util.Random random = new java.util.Random(904);
            for (int n = 0; n < 8000; n++) {
                int u = x + random.nextInt(-2 * radius, 2 * radius);
                int v = z + random.nextInt(-2 * radius, 2 * radius);
                float weight = mask.weight(u, v);
                assertEquals(weight, reopened.weight(u, v));
                assertEquals(weight, RevealMask.weight(areas, u, v));
                assertTrue(weight >= 0 && weight <= 1);
                if (weight == 0) continue;
                assertTrue(mask.touches(u, v, 0));
                assertTrue(FarTint.reaches(point, u, v, 1));
                for (int step : FarLandRules.STEPS) {
                    assertTrue(FarTint.cellIn(areas, Math.floorDiv(u, step * 16), Math.floorDiv(v, step * 16), step));
                }
            }
        }
    }

    @Test
    void activationReusesGeometryAndSwitchingModesClearsIt() throws InterruptedException {
        var inactive = new FarTint.Circle(-12, 72, 256, false);
        var active = new FarTint.Circle(-12, 72, 256, true);
        try (var regions = new DiscoveryRegions()) {
            var natural = DiscoveryRegions.Shape.NATURAL_REGIONS;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            List<FarTint.Circle> result;
            while ((result = regions.resolve(List.of(inactive), natural, null)).isEmpty()) {
                assertTrue(System.nanoTime() < deadline);
                Thread.sleep(5);
            }
            var unlocked = regions.resolve(List.of(active), natural, null).getFirst();
            assertTrue(unlocked.active());
            assertNotNull(unlocked.island());
            assertSame(result.getFirst().island(), unlocked.island());
            assertEquals(List.of(active), regions.resolve(List.of(active), DiscoveryRegions.Shape.CIRCLE, null));
            assertEquals(List.of(active), regions.resolve(List.of(active), DiscoveryRegions.Shape.ISLAND, null));
            assertTrue(regions.resolve(List.of(), natural, null).isEmpty());
        }
    }
}
