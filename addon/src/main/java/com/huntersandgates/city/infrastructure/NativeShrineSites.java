package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Loaded-independent veto before the native shrine owner reserves, writes or spawns.
 * Native terrain selection, retry cadence, layout, rewards and cleanup remain native. */
public final class NativeShrineSites {
    private NativeShrineSites() {}

    public static boolean available(ServerLevel level, BlockPos at, int nativeReach, int nativeHeight) {
        if (!ModernWorldServer.enabled(level)) return true;
        if (at == null || nativeReach < 0 || nativeReach > 8 || nativeHeight < 0 || nativeHeight > 11) return false;
        var roads = RoadConstructionServer.planFor(level).orElse(null);
        var facilities = InfrastructureServer.planFor(level).orElse(null);
        var rail = com.huntersandgates.release.Alpha1Profile.reducedRuntime()?null:RailInfrastructureServer.planFor(level).orElse(null);
        // The pinned round layout has radius 4.5, while Kind.reach() is 4.
        // Include its complete square bound and one boundary cell for every native variant.
        int radius = nativeReach + 1, bottom = at.getY() - 3, top = at.getY() + nativeHeight + 1;
        for (int z = at.getZ() - radius; z <= at.getZ() + radius; z++)
            for (int x = at.getX() - radius; x <= at.getX() + radius; x++) {
                var road = roads == null ? null : roads.surface(x, z).orElse(null);
                if (road != null && bottom <= road.floorY() + RoadConstructionPlan.CLEARANCE + 2
                        && top >= road.floorY() - 3) return false;
                if (facilities != null) for (var facility : facilities.atChunk(x >> 4, z >> 4))
                    if (facility.footprint().contains(x, z) && bottom <= facility.maximumY()
                            && top >= facility.minimumY()) return false;
                if (rail != null) for (int y = bottom; y <= top; y++) if (rail.reserved(x, y, z)) return false;
            }
        return true;
    }
}
