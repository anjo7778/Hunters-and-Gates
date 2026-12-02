package com.huntersandgates.transport.service;

import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;
import org.mtr.core.tool.Utilities;

/** Read-only native platform observation shared by paid player and NPC owners.
 * Ticket identity, destination readiness, passenger proximity and safe exit
 * remain the caller's responsibility. This never authorizes boarding. */
public final class NativePlatformArrival {
    private NativePlatformArrival() {}

    public static boolean matches(Vehicle vehicle, Platform platform) {
        if(vehicle==null||platform==null||platform.getId()==0||vehicle.isMoving()||!vehicle.getIsOnRoute())return false;
        var extra=vehicle.vehicleExtraData;
        if(extra.getDoorMultiplier()<=0)return false;
        if(extra.getThisPlatformId()==platform.getId())return true;

        // Pinned MTR finite routes advance display metadata to the outgoing
        // final-platform-to-siding section while opening the completed platform
        // section's doors. There is no next route platform, so this/next IDs are
        // zero. Recover only that exact completed native stop, never a nearby
        // platform or a stale previous-platform ID by itself.
        if(extra.getThisPlatformId()!=0||extra.getNextPlatformId()!=0
                ||extra.getThisRouteId()!=0||extra.getNextRouteId()!=0
                ||extra.getPreviousPlatformId()!=platform.getId())return false;
        double stoppingPoint=extra.getStoppingPoint();
        if(!Double.isFinite(stoppingPoint)||extra.immutablePath.isEmpty())return false;
        int index=Utilities.getIndexFromConditionalList(extra.immutablePath,stoppingPoint);
        if(index<1||index>=extra.immutablePath.size())return false;
        var completed=extra.immutablePath.get(index-1);var outgoing=extra.immutablePath.get(index);
        return completed.getSavedRailBaseId()==platform.getId()&&completed.getDwellTime()>0
                &&completed.getEndDistance()==stoppingPoint&&outgoing.getStartDistance()==stoppingPoint
                &&completed.getStopIndex()>=0&&outgoing.getStopIndex()==completed.getStopIndex()+1
                &&extra.getStopIndex()==outgoing.getStopIndex()
                &&platform.containsPos(completed.getOrderedPosition1())&&platform.containsPos(completed.getOrderedPosition2());
    }
}
