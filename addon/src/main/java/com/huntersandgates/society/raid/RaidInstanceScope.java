package com.huntersandgates.society.raid;

import java.util.*;

/** Read-only proof of a native generated instance, not a route or exit authorization. */
public final class RaidInstanceScope {
    public static final int MAX_PARTICIPANTS=64, MAX_VOLUMES=256;
    public record Point(int x,int y,int z) {}
    public record Volume(Point min,Point max) {
        public Volume {
            Objects.requireNonNull(min);Objects.requireNonNull(max);
            if(min.x()>max.x()||min.y()>max.y()||min.z()>max.z())throw new IllegalArgumentException("Invalid native room volume");
        }
        public boolean contains(Point p){
            return p!=null&&p.x()>=min.x()&&p.x()<=max.x()&&p.y()>=min.y()&&p.y()<=max.y()
                    &&p.z()>=min.z()&&p.z()<=max.z();
        }
    }
    public record Binding(UUID instance,long created,String dimension,Point arrival) {
        public Binding {
            Objects.requireNonNull(instance);Objects.requireNonNull(arrival);
            if(created<0||dimension==null||dimension.length()>240||!dimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
                throw new IllegalArgumentException("Invalid native instance binding");
        }
    }
    private RaidInstanceScope(){}
    public static boolean contains(List<Volume> volumes,Point point){
        if(volumes==null||volumes.isEmpty()||volumes.size()>MAX_VOLUMES||point==null)return false;
        boolean found=false;
        for(var volume:volumes){if(volume==null)return false;found|=volume.contains(point);}
        return found;
    }
    /** No admission by proximity alone: exact frozen native instance, real participant and occupied volume. */
    public static boolean matches(Binding frozen,Binding actual,UUID participant,Collection<UUID> participants,
                                  List<Volume> volumes,Point current){
        if(frozen==null||!frozen.equals(actual)||participant==null||participants==null
                ||participants.isEmpty()||participants.size()>MAX_PARTICIPANTS)return false;
        var ids=new HashSet<UUID>();
        for(UUID id:participants)if(id==null||!ids.add(id))return false;
        return ids.contains(participant)&&contains(volumes,actual.arrival())&&contains(volumes,current);
    }
    /** A missing native entity instance marker is allowed only for already-owned helpers. */
    public static boolean entityMatches(UUID instance,String marker,boolean explicitRequired){
        if(instance==null)return marker!=null&&marker.isEmpty();
        if(marker==null)return false;
        if(marker.isEmpty())return !explicitRequired;
        return instance.toString().equals(marker);
    }
}
