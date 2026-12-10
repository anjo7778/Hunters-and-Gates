package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import com.huntersandgates.transport.service.TransportState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;

/** Waiting passengers leave the shared entrance clear. This selects an
 * existing reachable floor; it never publishes, relocates or boards a body. */
final class CityRoadWaiting {
    private CityRoadWaiting() {}

    static boolean navigate(ServerLevel level, Villager body, InfrastructurePlan.Facility origin,
                            TransportState.Route route) {
        return navigate(level, body, origin, route, 0);
    }

    static boolean navigate(ServerLevel level, Villager body, InfrastructurePlan.Facility origin,
                            TransportState.Route route, int householdSide) {
        if (route == null || !java.util.Set.of(TransportState.Mode.TAXI, TransportState.Mode.BUS,
                TransportState.Mode.CAR).contains(route.mode())) return false;
        // This Facility schema has only original first-party reservations;
        // native endpoint/storefront overlay records are not part of it.
        var entrance = origin.entrance();
        // The authored waiting area is inside this original facility, away
        // from its public entrance and terminal vehicle cross-section.
        int side = (body.getUUID().hashCode() & 1) == 0 ? 1 : -1;
        int[] depths = householdSide == 0 ? new int[]{3, 4, 5} : new int[]{5, 4, 3};
        int[] offsets = householdSide == 0 ? new int[]{2 * side, -2 * side, 0} : new int[]{householdSide, 0, -householdSide};
        for (int depth : depths) for (int offset : offsets) {
            BlockPos feet = entrance.relative(origin.facing().getOpposite(), depth)
                    .relative(origin.facing().getClockWise(), offset);
            Vec3 target = Vec3.atBottomCenterOf(feet);
            if (!origin.usableBounds().contains(target) || !CityLifeService.safeSpawn(level, feet, body)) continue;
            if (body.distanceToSqr(target) <= .25) {
                body.getNavigation().stop();
                return true;
            }
            if (!RoadFurnitureServer.mayCross(level, body.position(), target)) {
                body.getNavigation().stop();
                return true;
            }
            var path = body.getNavigation().createPath(feet, 0);
            if (path == null || !path.canReach() || path.getEndNode() == null
                    || !path.getEndNode().asBlockPos().equals(feet)) continue;
            body.setNoAi(false);
            body.getNavigation().moveTo(path, .8);
            return true;
        }
        // No safe waiting floor grants permission to occupy the taxi lane.
        body.getNavigation().stop();
        return true;
    }
}
