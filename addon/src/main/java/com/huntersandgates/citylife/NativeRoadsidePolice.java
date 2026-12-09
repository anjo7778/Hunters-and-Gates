package com.huntersandgates.citylife;

import com.huntersandgates.citylife.CityLifeState.*;
import java.util.Comparator;
import java.util.UUID;
import java.util.function.Predicate;

/** Original incident/person assignment only. Native vehicle, saved cargo,
 * premises and actual-body evidence must be established by the caller; this
 * policy owns no worker, queue, account, arrival or recovery receipt. */
final class NativeRoadsidePolice {
    private NativeRoadsidePolice(){}

    static boolean unassigned(CityLifeState state,Incident incident){
        return original(state,incident)&&incident.status==IncidentStatus.REPORTED&&!incident.nativeResolved
                &&incident.affected.isEmpty()&&incident.workers.isEmpty()&&incident.shelter.isEmpty()&&incident.hospital.isEmpty();
    }
    static Civilian choose(CityLifeState state,Incident incident,Predicate<Civilian> physical){
        if(!unassigned(state,incident)||physical==null)return null;
        return state.civilians.values().stream().filter(person->eligible(state,incident,person))
                .filter(physical).min(Comparator.comparing(Civilian::id)).orElse(null);
    }
    static boolean eligible(CityLifeState state,Incident incident,Civilian person){
        return original(state,incident)&&person!=null&&state.civilian(person.id)==person&&person.health>=16
                &&person.routine==Routine.WORKING&&person.trip==null&&person.destination.isEmpty()
                &&person.location.equals(person.workplace)&&employed(state,incident,person)
                &&state.property(person.workplace).owner.kind()==OwnerKind.PUBLIC
                &&!state.property(person.workplace).locked&&state.property(person.workplace).renter==null;
    }
    static boolean assign(CityLifeState state,Incident incident,Civilian person,long cycle){
        if(cycle<0||state.changes()==Long.MAX_VALUE||!unassigned(state,incident)||!eligible(state,incident,person))return false;
        incident.responder=person.workplace;incident.workers.add(person.id);incident.status=IncidentStatus.RESPONDING;incident.changedCycle=cycle;
        person.routine=Routine.RESPONDING;state.changed();return true;
    }
    static boolean assigned(CityLifeState state,Incident incident,Civilian person){
        return original(state,incident)&&!incident.nativeResolved&&incident.status==IncidentStatus.RESPONDING
                &&incident.affected.isEmpty()&&incident.shelter.isEmpty()&&incident.hospital.isEmpty()
                &&incident.workers.size()==1&&person!=null&&state.civilian(person.id)==person
                &&incident.workers.contains(person.id)&&incident.responder.equals(person.workplace)
                &&person.routine==Routine.RESPONDING&&person.trip==null&&person.destination.isEmpty()
                &&person.location.equals(person.workplace)&&employed(state,incident,person);
    }
    static UUID vehicle(Incident incident){
        if(incident==null||!incident.source.startsWith("native-vehicle:"))return null;
        try{var id=UUID.fromString(incident.source.substring("native-vehicle:".length()));return incident.source.equals("native-vehicle:"+id)?id:null;}
        catch(IllegalArgumentException malformed){return null;}
    }
    private static boolean original(CityLifeState state,Incident incident){
        return state!=null&&incident!=null&&state.incident(incident.id)==incident
                &&incident.kind==IncidentKind.ROAD_ACCIDENT&&vehicle(incident)!=null;
    }
    private static boolean employed(CityLifeState state,Incident incident,Civilian person){
        var business=state.business(person.workplace);var property=state.property(person.workplace);
        return person.job==Job.POLICE&&person.country==incident.country&&person.city==incident.city
                &&business!=null&&business.job==Job.POLICE&&business.employees.contains(person.id)
                &&property!=null&&property.kind.equals("POLICE")&&property.country==incident.country&&property.city==incident.city;
    }
}
