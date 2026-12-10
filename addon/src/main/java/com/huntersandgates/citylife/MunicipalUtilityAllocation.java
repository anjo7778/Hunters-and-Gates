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
    /** New construction must have capacity for the complete admitted cohort,
     * not merely its own lower-priority connection after a larger existing
     * consumer was skipped. Ordinary service allocation remains unchanged. */
    static boolean servesAll(int capacity,List<Request> requests,boolean housingCohort){
        return allocate(capacity,requests,housingCohort).served().size()==requests.size();
    }
    static boolean servesAll(int capacity,List<Request> requests,boolean housingCohort,boolean expansion){
        return allocate(capacity,requests,housingCohort,expansion).served().size()==requests.size();
    }
    static Result allocate(int capacity,List<Request> requests){return allocate(capacity,requests,false);}
    static Result allocate(int capacity,List<Request> requests,boolean housingCohort){
        return allocate(capacity,requests,housingCohort,false);
    }
    static Result allocate(int capacity,List<Request> requests,boolean housingCohort,boolean expansion){
        int connections=(housingCohort?4:3)+(expansion?com.huntersandgates.city.infrastructure.InfrastructurePlan.MAX_GROWTH_LOTS_PER_SITE:0);
        if(capacity<0||capacity>6||requests.size()>connections||expansion&&!housingCohort)throw new IllegalArgumentException("Invalid utility allocation bound");
        int remaining=capacity;Set<String> seen=new HashSet<>(),served=new HashSet<>();
        for(var request:requests){
            if(!seen.add(request.facility()))throw new IllegalArgumentException("Duplicate utility connection");
            if(request.demand()<=remaining){remaining-=request.demand();served.add(request.facility());}
        }
        return new Result(capacity-remaining,Set.copyOf(served));
    }
}
