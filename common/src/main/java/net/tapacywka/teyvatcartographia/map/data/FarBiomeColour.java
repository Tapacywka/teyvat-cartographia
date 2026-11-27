package net.tapacywka.teyvatcartographia.map.data;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The colour the far land takes in a biome around an activated stone of Waystones ({@link FarTint}): not the real map's
 * colours, which only a loaded chunk has, but a plain one for the kind of land, so forests read green, deserts sand and
 * snow white. Modded biomes are sorted by the same tags.
 */
public final class FarBiomeColour {
    private FarBiomeColour() {}

    /** The kinds of land, each its own colour. */
    enum Kind { SNOW, BEACH, DESERT, BADLANDS, MUSHROOM, STONE, WOODS, GRASS }

    static final int SNOW = 0xE2E9F2, BEACH = 0xD6C896, DESERT = 0xDBCF9F, BADLANDS = 0xBF6736, MUSHROOM = 0x8C7690, STONE = 0x888A88;

    private static final TagKey<Biome> DESERT_TAG = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_desert"));
    private static final TagKey<Biome> MUSHROOM_TAG = TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath("c", "is_mushroom"));
    private static final BlockPos AT = new BlockPos(0, 80, 0);
    /** The sea level the snow line is measured from (the Overworld's). */
    private static final int SEA = 63;
    private static final Map<Holder<Biome>, Integer> MADE = new ConcurrentHashMap<>();

    /** The colour of a kind of land, 0xRRGGBB: grass and woods from the biome's own grass and leaves, a little darker. */
    static int colour(Kind kind, int grass, int foliage) {
        return switch (kind) {
            case SNOW -> SNOW;
            case BEACH -> BEACH;
            case DESERT -> DESERT;
            case BADLANDS -> BADLANDS;
            case MUSHROOM -> MUSHROOM;
            case STONE -> STONE;
            case WOODS -> darker(foliage, 0.78f);
            case GRASS -> darker(grass, 0.9f);
        };
    }

    /** The colour of a biome, 0xRRGGBB (any thread). */
    static int of(Holder<Biome> biome) {
        return MADE.computeIfAbsent(biome, b -> colour(kind(b), b.value().getGrassColor(0, 0), b.value().getFoliageColor()));
    }

    private static Kind kind(Holder<Biome> b) {
        Biome biome = b.value();
        if (b.is(BiomeTags.IS_BADLANDS)) return Kind.BADLANDS;
        if (biome.getPrecipitationAt(AT, SEA) == Biome.Precipitation.SNOW) return Kind.SNOW;
        if (b.is(BiomeTags.IS_BEACH)) return Kind.BEACH;
        if (b.is(MUSHROOM_TAG) || b.is(Biomes.MUSHROOM_FIELDS)) return Kind.MUSHROOM;
        if (b.is(DESERT_TAG) || b.is(Biomes.DESERT)) return Kind.DESERT;
        if (b.is(Biomes.STONY_PEAKS) || b.is(Biomes.STONY_SHORE)) return Kind.STONE;
        if (b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_JUNGLE) || b.is(BiomeTags.IS_TAIGA)) return Kind.WOODS;
        return Kind.GRASS;
    }

    static int darker(int rgb, float k) {
        int r = Math.round((rgb >> 16 & 0xFF) * k), g = Math.round((rgb >> 8 & 0xFF) * k), b = Math.round((rgb & 0xFF) * k);
        return r << 16 | g << 8 | b;
    }
}
