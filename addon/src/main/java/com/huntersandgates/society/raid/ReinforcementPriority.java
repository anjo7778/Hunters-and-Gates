package com.huntersandgates.society.raid;

import java.util.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;

/** Rank already-eligible native candidates against the current response's weakest estimated coverage.
 * Never grants admission, adds a new participant or substitutes for native settlement. */
public final class ReinforcementPriority {
    public static final int MAX_RESPONDERS=24, MAX_CANDIDATES=256;
    private static final long POWER_CAP=1_000_000_000L;
    private record Coverage(long offense,long endurance,long reach) {
        Coverage plus(Coverage c){return new Coverage(offense+c.offense,endurance+c.endurance,reach+c.reach);}
        // Maximum demand along each axis across the explicit hypothetical contexts.
        long weakest(){return Math.min(offense*100/140,Math.min(endurance*100/135,reach*100/140));}
        long total(){return offense*100/140+endurance*100/135+reach*100/140;}
    }
    private record Ranked(Member member,long weakest,long total) {}
    private ReinforcementPriority(){}

    public static List<UUID> rank(List<Member> responders,List<Member> candidates){
        Objects.requireNonNull(responders);Objects.requireNonNull(candidates);
        if(responders.size()>MAX_RESPONDERS||candidates.size()>MAX_CANDIDATES)
            throw new IllegalArgumentException("Reinforcement roster exceeds reviewed limits");
        var seen=new HashSet<UUID>();
        var existing=new Coverage(0,0,0);
        for(var member:responders){
            check(seen,member);existing=existing.plus(coverage(member));
        }
        var ranked=new ArrayList<Ranked>();
        for(var candidate:candidates){
            check(seen,candidate);
            if(!usable(candidate)||responders.size()==MAX_RESPONDERS)continue;
            var next=existing.plus(coverage(candidate));
            ranked.add(new Ranked(candidate,next.weakest(),next.total()));
        }
        ranked.sort(Comparator.comparingLong(Ranked::weakest).reversed()
                .thenComparing(Comparator.comparingLong(Ranked::total).reversed())
                .thenComparingInt(r->r.member().fatigue()).thenComparing(r->r.member().id()));
        return ranked.stream().map(r->r.member().id()).toList();
    }

    private static boolean usable(Member m){return m.ready()&&m.role()!=Role.UNKNOWN&&m.nativePower()>0&&m.fatigue()<95;}
    private static void check(Set<UUID> seen,Member m){
        if(m==null||!seen.add(m.id()))throw new IllegalArgumentException("Duplicate or absent response identity");
    }
    private static Coverage coverage(Member m){
        if(!usable(m))return new Coverage(0,0,0);
        long p=Math.min(m.nativePower(),POWER_CAP)*(100-m.fatigue()/2)/100;
        return new Coverage(p*m.role().offense/100,p*m.role().endurance/100,p*m.role().reach/100);
    }
}
