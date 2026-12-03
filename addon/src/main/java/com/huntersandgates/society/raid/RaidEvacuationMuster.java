package com.huntersandgates.society.raid;

import java.util.*;

/** Read-only accounting of the exact admitted roster. No movement or exit authority. */
public final class RaidEvacuationMuster {
    public static final int MAX_MEMBERS=50;
    public enum Status { GATHERED, SEPARATED, UNACCOUNTED, NATIVE_REPORTED_DEAD }
    public record Observation(UUID profile,UUID body,Status status,boolean critical,boolean engaged){
        public Observation {
            Objects.requireNonNull(profile);Objects.requireNonNull(status);
            boolean living=status==Status.GATHERED||status==Status.SEPARATED;
            if(living&&body==null||!living&&(critical||engaged))throw new IllegalArgumentException("Invalid evacuation observation");
        }
    }
    public record Report(int assigned,int gathered,int separated,int unaccounted,int nativeReportedDead,int critical,int engaged){
        /** All living assignments verified near the leader; NOT proof of an exit or a safe room. */
        public boolean allGathered(){return assigned==gathered;}
    }
    private RaidEvacuationMuster(){}

    /** Missing observations remain unaccounted. Malformed, duplicate or foreign evidence invalidates the report. */
    public static Report review(Collection<UUID> assigned,Collection<Observation> observations){
        if(assigned==null||observations==null||assigned.size()>MAX_MEMBERS||observations.size()>MAX_MEMBERS)return null;
        var missing=new HashSet<UUID>();
        for(UUID id:assigned)if(id==null||!missing.add(id))return null;
        var bodies=new HashSet<UUID>();int gathered=0,separated=0,unknown=0,dead=0,critical=0,engaged=0;
        for(var row:observations){
            if(row==null||!missing.remove(row.profile())||row.body()!=null&&!bodies.add(row.body()))return null;
            switch(row.status()){
                case GATHERED -> gathered++;
                case SEPARATED -> separated++;
                case UNACCOUNTED -> unknown++;
                case NATIVE_REPORTED_DEAD -> dead++;
            }
            if(row.critical())critical++;
            if(row.engaged())engaged++;
        }
        return new Report(assigned.size(),gathered,separated,unknown+missing.size(),dead,critical,engaged);
    }

    /** Use actual finite health and native seven-block follow stopping range. */
    public static Observation living(UUID profile,UUID body,float hp,float max,double distanceSquared,boolean engaged){
        if(body==null||!Float.isFinite(hp)||!Float.isFinite(max)||hp<=0||max<hp
                ||!Double.isFinite(distanceSquared)||distanceSquared<0)
            return new Observation(profile,body,Status.UNACCOUNTED,false,false);
        return new Observation(profile,body,distanceSquared<=49?Status.GATHERED:Status.SEPARATED,
                (double)hp/max<=0.20,engaged);
    }
}
