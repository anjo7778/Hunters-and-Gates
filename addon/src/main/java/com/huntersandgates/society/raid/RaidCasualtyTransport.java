package com.huntersandgates.society.raid;

import java.util.*;

/** Select close living casualty/carrier pairs for the existing native assault follow branch. */
public final class RaidCasualtyTransport {
    public static final int MAX_ASSAULT=6;
    // The audited native assault follow branch only navigates beyond seven blocks.
    private static final double NATIVE_FOLLOW_DISTANCE_SQUARED=49, MAX_DISTANCE_SQUARED=256;
    public record Member(UUID id,int health,int fatigue,double x,double y,double z,double leaderDistanceSquared,boolean free){
        public Member {
            Objects.requireNonNull(id);
            if(health<1||health>100||fatigue<0||fatigue>100||!Double.isFinite(x)||!Double.isFinite(y)
                    ||!Double.isFinite(z)||!Double.isFinite(leaderDistanceSquared)||leaderDistanceSquared<0)
                throw new IllegalArgumentException("Invalid living rescue observation");
        }
        double distance(Member other){double dx=x-other.x,dy=y-other.y,dz=z-other.z;return dx*dx+dy*dy+dz*dz;}
    }
    public record Pair(UUID casualty,UUID carrier){}
    private RaidCasualtyTransport(){}

    public static List<Pair> select(List<Member> assault,boolean nativeQuiet){
        if(!nativeQuiet||assault==null||assault.size()<2||assault.size()>MAX_ASSAULT)return List.of();
        var seen=new HashSet<UUID>();var patients=new ArrayList<Member>();var carriers=new ArrayList<Member>();
        for(var member:assault){
            if(member==null||!seen.add(member.id()))return List.of();
            if(!member.free()||member.leaderDistanceSquared()<=NATIVE_FOLLOW_DISTANCE_SQUARED||member.leaderDistanceSquared()>MAX_DISTANCE_SQUARED)continue;
            if(member.health()<=20)patients.add(member);
            else if(member.health()>=65&&member.fatigue()<=50)carriers.add(member);
        }
        patients.sort(Comparator.comparingInt(Member::health).thenComparing(Member::id));
        var result=new ArrayList<Pair>();
        for(var patient:patients){
            var carrier=carriers.stream().filter(c->c.leaderDistanceSquared()<=patient.leaderDistanceSquared()
                    &&c.distance(patient)<=6.25).min(Comparator.comparingDouble((Member c)->c.distance(patient))
                    .thenComparing(Comparator.comparingInt(Member::health).reversed())
                    .thenComparingInt(Member::fatigue).thenComparing(Member::id)).orElse(null);
            if(carrier!=null){result.add(new Pair(patient.id(),carrier.id()));carriers.remove(carrier);}
        }
        return List.copyOf(result);
    }

    /** Never keep a casualty attached once the native quiet follow condition is lost. */
    public static boolean continueCarry(int patientHealth,int carrierHealth,int carrierFatigue,
                                        double carrierLeaderDistanceSquared,boolean nativeQuiet){
        return nativeQuiet&&patientHealth>=1&&patientHealth<=35&&carrierHealth>=50&&carrierHealth<=100
                &&carrierFatigue>=0&&carrierFatigue<85&&Double.isFinite(carrierLeaderDistanceSquared)
                &&carrierLeaderDistanceSquared>NATIVE_FOLLOW_DISTANCE_SQUARED&&carrierLeaderDistanceSquared<=MAX_DISTANCE_SQUARED;
    }
}
