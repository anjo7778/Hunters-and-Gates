package com.huntersandgates.progression;

import java.util.*;

/** Bounded anti-replay evidence; one target in one encounter earns at most one outcome. */
public record ChallengeProgress(int outcomes,long lastTick,Set<UUID> events,Set<UUID> targets,
                                Set<UUID> encounters,Set<String> pairs){
    public static final ChallengeProgress EMPTY=new ChallengeProgress(0,-1,Set.of(),Set.of(),Set.of(),Set.of());
    public ChallengeProgress{
        if(outcomes<0||outcomes>64||lastTick< -1||events==null||targets==null||encounters==null||pairs==null
                ||events.size()>64||targets.size()>16||encounters.size()>16||pairs.size()>64
                ||outcomes!=events.size()||outcomes!=pairs.size()||targets.size()>outcomes||encounters.size()>outcomes
                ||(outcomes==0)!=(lastTick==-1))
            throw new IllegalArgumentException("Invalid bounded challenge evidence");
        events=Set.copyOf(events);targets=Set.copyOf(targets);encounters=Set.copyOf(encounters);pairs=Set.copyOf(pairs);
        for(String pair:pairs)if(!pair.matches("[a-f0-9-]{36}:[a-f0-9-]{36}"))throw new IllegalArgumentException("Invalid encounter witness");
    }
    public ChallengeProgress observe(MasteryChallenge challenge,MasteryEvidence event){
        String pair=event.encounterId()+":"+event.targetId();
        if(complete(challenge)||!challenge.accepts(event)||events.contains(event.eventId())||pairs.contains(pair)
                ||event.tick()<=lastTick||lastTick>=0&&event.tick()-lastTick<challenge.minimumInterval())return this;
        if(events.size()>=64||pairs.size()>=64)return this;
        var es=new HashSet<>(events);es.add(event.eventId());var ts=new HashSet<>(targets);if(ts.size()<16)ts.add(event.targetId());
        var cs=new HashSet<>(encounters);if(cs.size()<16)cs.add(event.encounterId());var ps=new HashSet<>(pairs);ps.add(pair);
        return new ChallengeProgress(outcomes+1,event.tick(),es,ts,cs,ps);
    }
    public boolean complete(MasteryChallenge challenge){return outcomes>=challenge.outcomes()&&targets.size()>=challenge.distinctTargets()&&encounters.size()>=challenge.distinctEncounters();}
}
