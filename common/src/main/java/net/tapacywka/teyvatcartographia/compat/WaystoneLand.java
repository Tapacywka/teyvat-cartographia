package net.tapacywka.teyvatcartographia.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.tapacywka.teyvatcartographia.config.MapConfig;
import net.tapacywka.teyvatcartographia.map.data.DiscoveryRegions;
import net.tapacywka.teyvatcartographia.map.data.FarTint;

import java.util.ArrayList;
import java.util.List;

/** Adapts the Overworld stones to the client discovery system. */
public final class WaystoneLand {
    private WaystoneLand() {}

    /** A stone's island reaches this many radii of the setting ({@code DiscoveryRegions}): a small island shows whole. */
    public static final double ISLAND_REACH = DiscoveryRegions.ISLAND_REACH;

    /** Whether the land around the stones is on: Waystones in the game and the setting on. */
    public static boolean on() {
        return WaystonesCompat.loaded() && MapConfig.get(MapConfig.WAYSTONE_LAND);
    }

    /** Whether the explored map shows only around activated stones ({@code RevealMask}): also available on servers. */
    public static boolean mapOnly() {
        return WaystonesCompat.loaded() && MapConfig.get(MapConfig.WAYSTONE_MAP_ONLY);
    }

    public static boolean nearby() {
        return on() && MapConfig.get(MapConfig.WAYSTONE_NEARBY);
    }

    /** The circles around the stones of the Overworld now (none while off). */
    public static List<FarTint.Circle> circles() {
        if (!on() && !mapOnly()) return List.of();
        List<BlockPos> active = new ArrayList<>(), others = new ArrayList<>();
        WaystonesCompat.places(Level.OVERWORLD, active, others, nearby() ? radius() : 0);
        return WaystoneLandRules.circles(active, on() ? others : List.of(), radius());
    }

    static double radius() {
        return MapConfig.get(MapConfig.WAYSTONE_LAND_RADIUS).chunks * 16.0;
    }

    /** Every tick in single player: the stones around activated ones are looked for. */
    public static void tick(ServerLevel overworld) {
        if (!nearby() || overworld == null) return;
        List<BlockPos> active = new ArrayList<>(), others = new ArrayList<>();
        WaystonesCompat.places(Level.OVERWORLD, active, others, 0);
        WaystoneFinder.tick(overworld, active, radius());
    }
}
