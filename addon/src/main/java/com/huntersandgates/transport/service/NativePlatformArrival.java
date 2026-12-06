package com.huntersandgates.transport.service;

import org.mtr.core.data.Platform;
import org.mtr.core.data.Vehicle;
import org.mtr.core.tool.Utilities;

/** Read-only native platform observation shared by paid player and NPC owners.
 * Ticket identity, destination readiness, passenger proximity and safe exit
 * remain the caller's responsibility. This never authorizes boarding. */
public final class NativePlatformArrival {
    private NativePlatformArrival() {}

    /** Optional caller-owned primitive witness. The ordinary API supplies null. */
    public interface Observation { void observed(String field, String scalar); }

    public static boolean matches(Vehicle vehicle, Platform platform) {
        return matches(vehicle,platform,null);
    }

    public static boolean matches(Vehicle vehicle, Platform platform, Observation observation) {
        if(observed(observation,"vehicle_null",vehicle==null)||observed(observation,"platform_null",platform==null)
                ||observed(observation,"platform_id_guard",platform.getId())==0
                ||observed(observation,"moving",vehicle.isMoving())
                ||!observed(observation,"on_route",vehicle.getIsOnRoute()))return result(observation,false,"initial_guard");
        var extra=vehicle.vehicleExtraData;
        if(observed(observation,"door_multiplier",extra.getDoorMultiplier())<=0)return result(observation,false,"doors_nonpositive");
        if(observed(observation,"this_platform_direct",extra.getThisPlatformId())
                ==observed(observation,"platform_id_direct",platform.getId()))return result(observation,true,"direct_platform");

        // Pinned MTR finite routes advance display metadata to the outgoing
        // final-platform-to-siding section while opening the completed platform
        // section's doors. There is no next route platform, so this/next IDs are
        // zero. Recover only that exact completed native stop, never a nearby
        // platform or a stale previous-platform ID by itself.
        if(observed(observation,"this_platform_final",extra.getThisPlatformId())!=0
                ||observed(observation,"next_platform_final",extra.getNextPlatformId())!=0
                ||observed(observation,"this_route_final",extra.getThisRouteId())!=0
                ||observed(observation,"next_route_final",extra.getNextRouteId())!=0
                ||observed(observation,"previous_platform_final",extra.getPreviousPlatformId())
                !=observed(observation,"platform_id_previous",platform.getId()))return result(observation,false,"final_display_metadata");
        double stoppingPoint=observed(observation,"stopping_point",extra.getStoppingPoint());
        if(!observed(observation,"stopping_point_finite",Double.isFinite(stoppingPoint))
                ||observed(observation,"path_empty",extra.immutablePath.isEmpty()))return result(observation,false,"stopping_point_or_path");
        int index=observed(observation,"path_index",Utilities.getIndexFromConditionalList(extra.immutablePath,stoppingPoint));
        if(index<1||index>=observed(observation,"path_size",extra.immutablePath.size()))return result(observation,false,"path_index");
        var completed=extra.immutablePath.get(index-1);var outgoing=extra.immutablePath.get(index);
        return result(observation,
                observed(observation,"completed_platform",completed.getSavedRailBaseId())==observed(observation,"platform_id_completed",platform.getId())
                &&observed(observation,"completed_dwell",completed.getDwellTime())>0
                &&observed(observation,"completed_end",completed.getEndDistance())==stoppingPoint
                &&observed(observation,"outgoing_start",outgoing.getStartDistance())==stoppingPoint
                &&observed(observation,"completed_stop_nonnegative_read",completed.getStopIndex())>=0
                &&observed(observation,"outgoing_stop_sequence_read",outgoing.getStopIndex())==observed(observation,"completed_stop_sequence_read",completed.getStopIndex())+1
                &&observed(observation,"vehicle_stop_index",extra.getStopIndex())==observed(observation,"outgoing_stop_current_read",outgoing.getStopIndex())
                &&observed(observation,"contains_completed_position1",platform.containsPos(completed.getOrderedPosition1()))
                &&observed(observation,"contains_completed_position2",platform.containsPos(completed.getOrderedPosition2())),"final_stop");
    }

    private static void record(Observation observation,String field,String value) {
        if(observation!=null)try{observation.observed(field,value);}catch(Throwable ignored){}
    }
    private static boolean observed(Observation observation,String field,boolean value) {
        if(observation!=null)try{record(observation,field,Boolean.toString(value));}catch(Throwable ignored){}
        return value;
    }
    private static long observed(Observation observation,String field,long value) {
        if(observation!=null)try{record(observation,field,Long.toString(value));}catch(Throwable ignored){}
        return value;
    }
    private static int observed(Observation observation,String field,int value) {
        if(observation!=null)try{record(observation,field,Integer.toString(value));}catch(Throwable ignored){}
        return value;
    }
    private static float observed(Observation observation,String field,float value) {
        if(observation!=null)try{record(observation,field,Float.toString(value));}catch(Throwable ignored){}
        return value;
    }
    private static double observed(Observation observation,String field,double value) {
        if(observation!=null)try{record(observation,field,Double.toString(value));}catch(Throwable ignored){}
        return value;
    }
    private static boolean result(Observation observation,boolean value,String reason) {
        if(observation!=null)try{record(observation,"return_reason",reason);}catch(Throwable ignored){}
        return observed(observation,"returned",value);
    }

}
