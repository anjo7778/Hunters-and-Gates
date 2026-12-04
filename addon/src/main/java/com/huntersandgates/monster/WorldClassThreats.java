package com.huntersandgates.monster;

import java.util.*;
import static com.huntersandgates.monster.MonsterDisasters.*;

/** A read-only assessment of the existing persistent native incident owner.
 * Exceptional response classification never modifies a gate's rank or spawns enemies. */
public final class WorldClassThreats {
    public static final int WORLD_RESPONSE_RANK=9;
    public record Report(UUID id,int episode,String name,Phase phase,BlockAnchor anchor,
                         int gateRank,int knownAreas,int trackedEscapes){}
    private WorldClassThreats(){}

    /** Provisional escalation thresholds: a witnessed live God-origin incident,
     * a National swarm/spread, or an SS incident with wider observed spread.
     * The counted areas are only occupied, previously witnessed territories. */
    public static Optional<Report> assess(MonsterSocietyState state,UUID id){
        if(state==null||id==null)return Optional.empty();
        var ledger=state.disasters();var incident=ledger.incident(id).orElse(null);
        if(incident==null||!incident.detected()||incident.rank()<7||incident.rank()>9
                ||ledger.canResolve(state,id))return Optional.empty();
        var phase=ledger.reportedPhase(id);
        if(phase==Phase.RECLAMATION||phase==Phase.RECOVERY||phase==Phase.RESOLVED)return Optional.empty();
        var areas=new HashSet<MonsterSocietyState.Region>();
        if(incident.tracked()>0)areas.add(incident.anchor().region());
        for(var home:ledger.knownTerritories(id))
            if(state.totalRegionPopulation(home)>0)areas.add(home);
        int tracked=incident.tracked();
        boolean exceptional=incident.rank()==9
            ||incident.rank()==8&&(tracked>=32||areas.size()>=2)
            ||incident.rank()==7&&areas.size()>=3;
        if(!exceptional)return Optional.empty();
        return Optional.of(new Report(id,incident.civilEpisode(),incident.name(),phase,incident.anchor(),
            incident.rank(),areas.size(),tracked));
    }
    public static List<Report> reports(MonsterSocietyState state){
        if(state==null)return List.of();
        return state.disasters().incidents().stream().map(i->assess(state,i.id())).flatMap(Optional::stream)
            .sorted(Comparator.comparingInt(Report::gateRank).reversed()
                .thenComparing(Comparator.comparingInt(Report::knownAreas).reversed())
                .thenComparing(Comparator.comparingInt(Report::trackedEscapes).reversed())
                .thenComparing(Report::id)).toList();
    }
    public static int responseRank(MonsterSocietyState state,UUID id,int nativeRank){
        // Do not accept a stale/mismatched native incident or reclassify an unknown rank.
        return assess(state,id).filter(r->r.gateRank()==nativeRank).isPresent()?WORLD_RESPONSE_RANK:nativeRank;
    }
}
