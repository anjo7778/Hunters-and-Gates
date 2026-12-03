package com.huntersandgates.society.raid;

import java.util.*;

/** Deterministic local treatment assignments; never changes native health or revives a Hunter. */
final class ForecastTriage {
    private static final int TREAT_AT=75;
    record Treatment(UUID recipient,ForecastTechnique skill,int amount) {}
    private ForecastTriage(){}

    static Map<UUID,Treatment> assign(List<ExpeditionProgress.Member> roster,long now){
        var treatments=new LinkedHashMap<UUID,Treatment>();
        var treated=new HashSet<UUID>();
        // Exact sorted roster from the encounter state. Self-only powers cannot
        // repair a distant ally; reserve their own valid recipients first.
        for(var member:roster){
            if(!wounded(member))continue;
            var skill=member.loadout().choose(ForecastTechnique.Kind.SELF_HEAL,member.fatigue(),now);
            if(skill!=null)record(member,member,skill,treatments,treated);
        }
        var candidates=roster.stream().filter(ForecastTriage::wounded)
                .sorted(Comparator.comparingInt(ExpeditionProgress.Member::condition).thenComparing(ExpeditionProgress.Member::id)).toList();
        for(var member:roster){
            if(member.condition()==0||treatments.containsKey(member.id()))continue;
            var skill=member.loadout().choose(ForecastTechnique.Kind.ALLY_HEAL,member.fatigue(),now);
            if(skill==null)continue;
            for(var target:candidates){
                if(member.id().equals(target.id())||treated.contains(target.id()))continue;
                record(member,target,skill,treatments,treated);break;
            }
        }
        return Map.copyOf(treatments);
    }
    private static boolean wounded(ExpeditionProgress.Member m){return m.condition()>0&&m.condition()<=TREAT_AT;}
    private static void record(ExpeditionProgress.Member source,ExpeditionProgress.Member target,ForecastTechnique skill,
                               Map<UUID,Treatment> treatments,Set<UUID> treated){
        treated.add(target.id());
        treatments.put(source.id(),new Treatment(target.id(),skill,Math.min(skill.recovery(),100-target.condition())));
    }
}
