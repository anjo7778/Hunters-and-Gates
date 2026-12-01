package com.huntersandgates.society.civic;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Voluntary raid challenges count future native outcomes only. No competition ever grants combat XP or money. */
public final class CivicCompetitionState {
    public static final int MAX_CHALLENGES=256,MAX_ACTIVE=16;
    public enum Status{OPEN,FINISHED,DRAW,CANCELLED}
    public record Challenge(UUID id,UUID first,UUID second,int country,long openedCycle,long endsCycle,
                            long firstRaids,long firstWins,long secondRaids,long secondWins,
                            Status status,long firstClears,long secondClears,UUID winner,long closedCycle){
        public Challenge{
            Objects.requireNonNull(id);Objects.requireNonNull(first);Objects.requireNonNull(second);Objects.requireNonNull(status);CivicState.validCountry(country);
            if(first.equals(second)||openedCycle<0||endsCycle<=openedCycle||firstRaids<0||firstWins<0||firstWins>firstRaids
                    ||secondRaids<0||secondWins<0||secondWins>secondRaids||firstClears<0||secondClears<0||closedCycle< -1
                    ||status==Status.OPEN&&(winner!=null||closedCycle!=-1||firstClears!=0||secondClears!=0)
                    ||status==Status.FINISHED&&(winner==null||!winner.equals(first)&&!winner.equals(second))
                    ||status!=Status.FINISHED&&winner!=null||status!=Status.OPEN&&closedCycle<openedCycle)CivicState.invalid("Invalid raid challenge");
        }
    }
    public record Winner(UUID id,long wins){public Winner{Objects.requireNonNull(id);if(wins<1)CivicState.invalid("Invalid competition record");}}
    record Saved(boolean enabled,List<Challenge> challenges,List<Winner> winners,long replayFloor){}
    private final Map<UUID,Challenge> challenges=new LinkedHashMap<>();
    private final Map<UUID,Long> wins=new LinkedHashMap<>();
    private boolean enabled;private long changes,replayFloor=-1;
    public boolean enabled(){return enabled;}public long changes(){return changes;}public long wins(UUID id){return wins.getOrDefault(id,0L);}
    public List<Challenge> challenges(){return List.copyOf(challenges.values());}
    public boolean enabled(boolean value){if(enabled==value)return false;enabled=value;changes++;return true;}
    public boolean entered(UUID hunter){return challenges.values().stream().anyMatch(c->c.status()==Status.OPEN&&(c.first().equals(hunter)||c.second().equals(hunter)));}
    public boolean start(Challenge value){
        if(!enabled||value.status()!=Status.OPEN||value.openedCycle()<=replayFloor||challenges.containsKey(value.id())
                ||entered(value.first())||entered(value.second())||challenges.values().stream().filter(c->c.status()==Status.OPEN).count()>=MAX_ACTIVE)return false;
        if(challenges.size()>=MAX_CHALLENGES){
            Challenge oldest=challenges.values().stream().filter(c->c.status()!=Status.OPEN&&c.openedCycle()<value.openedCycle())
                    .min(java.util.Comparator.comparingLong(Challenge::openedCycle)).orElse(null);if(oldest==null)return false;
            replayFloor=Math.max(replayFloor,oldest.openedCycle());challenges.remove(oldest.id());
        }
        challenges.put(value.id(),value);changes++;return true;
    }
    public Challenge finish(UUID id,long cycle,long firstRaids,long firstWins,long secondRaids,long secondWins,boolean participantsActive){
        Challenge value=challenges.get(id);if(value==null||value.status()!=Status.OPEN||cycle<value.endsCycle())return null;
        long a=firstWins>=value.firstWins()?firstWins-value.firstWins():0,b=secondWins>=value.secondWins()?secondWins-value.secondWins():0;
        boolean valid=enabled&&participantsActive&&firstRaids>value.firstRaids()&&secondRaids>value.secondRaids()
                &&firstWins>=value.firstWins()&&secondWins>=value.secondWins()&&a<=firstRaids-value.firstRaids()&&b<=secondRaids-value.secondRaids();
        UUID winner=valid&&a!=b?(a>b?value.first():value.second()):null;
        long total=winner==null?0:Math.addExact(wins(winner),1);
        Status status=!valid?Status.CANCELLED:winner==null?Status.DRAW:Status.FINISHED;
        Challenge next=new Challenge(value.id(),value.first(),value.second(),value.country(),value.openedCycle(),value.endsCycle(),
                value.firstRaids(),value.firstWins(),value.secondRaids(),value.secondWins(),status,valid?a:0,valid?b:0,winner,cycle);
        if(winner!=null)wins.put(winner,total);challenges.put(id,next);changes++;return next;
    }
    Saved saved(){return new Saved(enabled,challenges(),wins.entrySet().stream().map(e->new Winner(e.getKey(),e.getValue())).toList(),replayFloor);}
    static CivicCompetitionState restore(Saved saved,Set<UUID> people){
        Objects.requireNonNull(saved);if(saved.challenges().size()>MAX_CHALLENGES||saved.winners().size()>CivicState.MAX_PEOPLE||saved.replayFloor()< -1)CivicState.invalid("Invalid competition ledger");
        var result=new CivicCompetitionState();result.enabled=saved.enabled();result.replayFloor=saved.replayFloor();
        var active=new java.util.LinkedHashSet<UUID>();int opened=0;
        for(Challenge value:saved.challenges()){
            if(!people.contains(value.first())||!people.contains(value.second())||result.challenges.putIfAbsent(value.id(),value)!=null)CivicState.invalid("Unknown challenge participant");
            if(value.status()==Status.OPEN&&(!active.add(value.first())||!active.add(value.second())||++opened>MAX_ACTIVE))CivicState.invalid("Duplicate active competitor");
        }
        for(Winner value:saved.winners())if(!people.contains(value.id())||result.wins.putIfAbsent(value.id(),value.wins())!=null)CivicState.invalid("Unknown or duplicate competition winner");
        return result;
    }
}
