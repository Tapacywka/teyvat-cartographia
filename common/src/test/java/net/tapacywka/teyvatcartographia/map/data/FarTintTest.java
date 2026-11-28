package net.tapacywka.teyvatcartographia.map.data;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How the far land shows: the veil, the grey around stones not activated, their biomes' colours around activated ones. */
class FarTintTest {
    private static final int GREEN = 0x5A8C3C, LAND = FarLandRules.kept(false, GREEN), COAST = FarLandRules.kept(true, GREEN);

    @Test
    void waterAndNothingStayNothing() {
        assertEquals(0, FarTint.pixel(0, 1, 1, true));
    }

    @Test
    void outsideEveryCircleTheVeilOrNothing() {
        assertEquals(FarLandRules.LAND_ABGR, FarTint.pixel(LAND, 0, 0, true));
        assertEquals(FarLandRules.COAST_ABGR, FarTint.pixel(COAST, 0, 0, true));
        assertEquals(0, FarTint.pixel(LAND, 0, 0, false), "without the far land's setting nothing outside the circles");
    }

    @Test
    void wellInsideACircleItsOwnLook() {
        assertEquals(FarTint.GREY_LAND, FarTint.pixel(LAND, 0, 1, false));
        assertEquals(FarTint.GREY_COAST, FarTint.pixel(COAST, 0, 1, true), "the grey covers the veil");
        int coloured = FarTint.pixel(LAND, 1, 1, false);
        assertEquals(FarTint.COLOUR_ALPHA, coloured >>> 24);
        assertEquals(GREEN & 0xFF, coloured >> 16 & 0xFF, "blue");
        assertEquals(GREEN >> 16 & 0xFF, coloured & 0xFF, "red");
        assertEquals(FarTint.COLOUR_COAST, FarTint.pixel(COAST, 1, 0, false));
    }

    @Test
    void theEdgeFadesInKeepingTheColour() {
        int half = FarTint.pixel(LAND, 0, 0.5f, false);
        assertEquals(Math.round((FarTint.GREY_LAND >>> 24) * 0.5f), half >>> 24, 1);
        assertEquals(FarTint.GREY_LAND & 0xFFFFFF, half & 0xFFFFFF, "faded in from nothing, not darkened");
    }

    @Test
    void circlesFadeOverTheirLastBlocks() {
        FarTint.Circle c = new FarTint.Circle(0, 0, 512, true);
        assertEquals(1f, FarTint.inside(c, 0, 0));
        assertEquals(1f, FarTint.inside(c, 512 - FarTint.FADE, 0));
        assertEquals(0.5f, FarTint.inside(c, 512 - FarTint.FADE / 2, 0), 1e-6);
        assertEquals(0f, FarTint.inside(c, 600, 0));
    }

    @Test
    void onlyTheCellsOfTheCirclesAreWanted() {
        List<FarTint.Circle> one = List.of(new FarTint.Circle(0, 0, 512, false));
        assertTrue(FarTint.cellIn(one, 0, 0, 2));
        assertTrue(FarTint.cellIn(one, 15, 0, 2), "the cell at 480 to 512 blocks");
        assertFalse(FarTint.cellIn(one, 40, 0, 2), "1280 blocks away");
        assertFalse(FarTint.cellIn(List.of(), 0, 0, 2));
        assertTrue(FarTint.reaches(one.get(0), 500, 0, 64));
        assertFalse(FarTint.reaches(one.get(0), 600, 600, 64));
    }

    /** The far out small copies average the kept pixels: never their biomes' colours outside the circles. */
    @Test
    void anAveragedPixelShowsAsLandAtItsShare() {
        int full = 255 << 24 | LAND & 0xFFFFFF, half = 128 << 24 | LAND & 0xFFFFFF;
        assertEquals(0, FarTint.averagePixel(full, 0, 0, false), "outside every circle, no veil: nothing");
        assertEquals(FarLandRules.LAND_ABGR, FarTint.averagePixel(full, 0, 0, true), "the veil, not green");
        assertEquals(FarTint.GREY_LAND, FarTint.averagePixel(full, 0, 1, false));
        assertEquals(FarTint.pixel(LAND, 1, 0, false), FarTint.averagePixel(full, 1, 0, false), "in colour inside an activated stone's circle");
        int greyHalf = FarTint.averagePixel(half, 0, 1, false);
        assertEquals(FarTint.GREY_LAND & 0xFFFFFF, greyHalf & 0xFFFFFF);
        assertEquals(Math.round((FarTint.GREY_LAND >>> 24) * 128 / 255f), greyHalf >>> 24, "half land: half as opaque");
        assertEquals(0, FarTint.averagePixel(0, 1, 1, true), "all water");
    }

    @Test
    void theBiomesKeepTheirKindOfColour() {
        assertEquals(FarBiomeColour.SNOW, FarBiomeColour.colour(FarBiomeColour.Kind.SNOW, 0, 0));
        assertEquals(FarBiomeColour.DESERT, FarBiomeColour.colour(FarBiomeColour.Kind.DESERT, 0x91BD59, 0x77AB2F));
        assertEquals(FarBiomeColour.darker(0x77AB2F, 0.78f), FarBiomeColour.colour(FarBiomeColour.Kind.WOODS, 0x91BD59, 0x77AB2F));
        assertEquals(0x646464, FarBiomeColour.darker(0xC8C8C8, 0.5f));
    }
}
