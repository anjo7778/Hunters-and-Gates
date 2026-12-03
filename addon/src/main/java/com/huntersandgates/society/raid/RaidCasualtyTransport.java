package com.huntersandgates.society.raid;

import java.util.*;
import java.util.function.BiPredicate;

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
        return select(assault,nativeQuiet,(patient,carrier)->true);
    }

    /** Match the most living casualties before preferring the more urgent patients.
     * The caller supplies loaded-world eligibility for each otherwise legal edge. */
    public static List<Pair> select(List<Member> assault,boolean nativeQuiet,BiPredicate<UUID,UUID> eligible){
        if(eligible==null||!nativeQuiet||assault==null||assault.size()<2||assault.size()>MAX_ASSAULT)return List.of();
        var seen=new HashSet<UUID>();var patients=new ArrayList<Member>();var carriers=new ArrayList<Member>();
        for(var member:assault){
            if(member==null||!seen.add(member.id()))return List.of();
            if(!member.free()||member.leaderDistanceSquared()<=NATIVE_FOLLOW_DISTANCE_SQUARED||member.leaderDistanceSquared()>MAX_DISTANCE_SQUARED)continue;
            if(member.health()<=20)patients.add(member);
            else if(member.health()>=65&&member.fatigue()<=50)carriers.add(member);
        }
        patients.sort(Comparator.comparingInt(Member::health).thenComparing(Member::id));
        var options=new ArrayList<List<Member>>();
        for(var patient:patients){
            options.add(carriers.stream().filter(c->c.leaderDistanceSquared()<=patient.leaderDistanceSquared()
                    &&c.distance(patient)<=6.25&&eligible.test(patient.id(),c.id()))
                    .sorted(Comparator.comparingDouble((Member c)->c.distance(patient))
                            .thenComparing(Comparator.comparingInt(Member::health).reversed())
                            .thenComparingInt(Member::fatigue).thenComparing(Member::id)).toList());
        }
        // At most six assault members total, with disjoint patient/carrier sets.
        // Exhaustive matching is bounded; do not greedily consume a unique carrier.
        var best=new ArrayList<Pair>();
        match(patients,options,0,new HashSet<>(),new ArrayList<>(),best);
        return List.copyOf(best);
    }

    private static void match(List<Member> patients,List<List<Member>> options,int index,
                              Set<UUID> used,List<Pair> current,List<Pair> best){
        if(index==patients.size()){
            if(prefer(current,best,patients)){
                best.clear();best.addAll(current);
            }
            return;
        }
        var patient=patients.get(index);
        for(var carrier:options.get(index))if(used.add(carrier.id())){
            current.add(new Pair(patient.id(),carrier.id()));
            match(patients,options,index+1,used,current,best);
            current.removeLast();used.remove(carrier.id());
        }
        match(patients,options,index+1,used,current,best);
    }

    private static boolean prefer(List<Pair> current,List<Pair> best,List<Member> patients){
        if(current.size()!=best.size())return current.size()>best.size();
        // When equally many can be carried, prefer the more critically wounded.
        for(var patient:patients){
            boolean a=current.stream().anyMatch(p->p.casualty().equals(patient.id()));
            boolean b=best.stream().anyMatch(p->p.casualty().equals(patient.id()));
            if(a!=b)return a;
        }
        // Equal patient sets keep the first deterministic, distance/health/fatigue
        // ordered assignment visited by the bounded search.
        return false;
    }

    /** Never keep a casualty attached once the native quiet follow condition is lost. */
    public static boolean continueCarry(int patientHealth,int carrierHealth,int carrierFatigue,
                                        double carrierLeaderDistanceSquared,boolean nativeQuiet){
        return nativeQuiet&&patientHealth>=1&&patientHealth<=35&&carrierHealth>=50&&carrierHealth<=100
                &&carrierFatigue>=0&&carrierFatigue<85&&Double.isFinite(carrierLeaderDistanceSquared)
                &&carrierLeaderDistanceSquared>NATIVE_FOLLOW_DISTANCE_SQUARED&&carrierLeaderDistanceSquared<=MAX_DISTANCE_SQUARED;
    }
}
