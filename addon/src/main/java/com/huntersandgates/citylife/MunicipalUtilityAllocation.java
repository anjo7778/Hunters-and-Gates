package com.huntersandgates.citylife;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Shared bounded whole-connection allocation for the two civic pilot services.
 * The caller supplies the authoritative priority order and only intact connections. */
final class MunicipalUtilityAllocation {
    record Request(String facility,int demand){
        Request{
            Objects.requireNonNull(facility);
            if(facility.isBlank()||demand<1||demand>6)throw new IllegalArgumentException("Invalid utility request");
        }
    }
    record Result(int allocated,Set<String> served){}
    private MunicipalUtilityAllocation(){}
    static Result allocate(int capacity,List<Request> requests){
        return allocateBounded(capacity,requests,6,3);
    }
    /** Separate versioned power rating. Water and the original pilot keep
     * their strict six-unit / three-connection limit. */
    static Result allocateExpandedPower(int capacity,List<Request> requests){
        return allocateBounded(capacity,requests,12,8);
    }
    static Result allocateOperatingPower(int capacity,List<Request> requests){
        return allocateBounded(capacity,requests,24,13);
    }
    static Result allocateOperatingWater(int capacity,List<Request> requests){
        return allocateBounded(capacity,requests,15,13);
    }
    private static Result allocateBounded(int capacity,List<Request> requests,int maxCapacity,int maxRequests){
        if(capacity<0||capacity>maxCapacity||requests.size()>maxRequests)throw new IllegalArgumentException("Invalid utility allocation bound");
        int remaining=capacity;Set<String> seen=new HashSet<>(),served=new HashSet<>();
        for(var request:requests){
            if(!seen.add(request.facility()))throw new IllegalArgumentException("Duplicate utility connection");
            if(request.demand()<=remaining){remaining-=request.demand();served.add(request.facility());}
        }
        return new Result(capacity-remaining,Set.copyOf(served));
    }
}
