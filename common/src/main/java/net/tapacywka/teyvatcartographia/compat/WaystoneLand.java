package net.tapacywka.teyvatcartographia.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.tapacywka.teyvatcartographia.config.MapConfig;
import net.tapacywka.teyvatcartographia.map.data.FarTint;

import java.util.ArrayList;
import java.util.List;

/**
 * The land around the stones of Waystones (Compatibility > Waystones), like the statues that reveal a region in the
 * games this is modelled on: around a stone not activated yet a grey silhouette of the land, around an activated one
 * the land in its biomes' colours, and the stones within an activated one's circle shown before they are seen
 * ({@link WaystoneFinder}), each with its own grey circle. The land is the far land ({@code FarLand}) of the world's
 * generator, so single player and the Overworld only; on a server nothing changes.
 */
public final class WaystoneLand {
    private WaystoneLand() {}

    /** A stone's island reaches this many radii of the setting ({@code FarLand.shapes}): a small island shows whole. */
    public static final double ISLAND_REACH = 2;

    /** Whether the land around the stones is on: Waystones in the game and the setting on. */
    public static boolean on() {
        return WaystonesCompat.loaded() && MapConfig.get(MapConfig.WAYSTONE_LAND);
    }

    /** Whether the explored map shows only around activated stones ({@code RevealMask}): on servers too, by circles. */
    public static boolean mapOnly() {
        return on() && MapConfig.get(MapConfig.WAYSTONE_MAP_ONLY);
    }

    /** The circles around the stones of the Overworld now (none while off). */
    public static List<FarTint.Circle> circles() {
        if (!on()) return List.of();
        List<BlockPos> active = new ArrayList<>(), others = new ArrayList<>();
        WaystonesCompat.places(Level.OVERWORLD, active, others);
        return WaystoneLandRules.circles(active, others, radius());
    }

    private static double radius() {
        return MapConfig.get(MapConfig.WAYSTONE_LAND_RADIUS).chunks * 16.0;
    }

    /** Every tick in single player: the stones around activated ones are looked for. */
    public static void tick(ServerLevel overworld) {
        if (!on() || overworld == null) return;
        List<BlockPos> active = new ArrayList<>(), others = new ArrayList<>();
        WaystonesCompat.places(Level.OVERWORLD, active, others);
        WaystoneFinder.tick(overworld, active, radius());
    }
}
