package com.huntersandgates.progression;

import java.util.*;

/** Stored inside the existing character owner; contains no identity, inventory or resource pool. */
public record PowerPortfolio(String primary,Map<String,FamilyProgress> families,Map<String,FamilyProgress> fusions,
        Map<String,AutomationControls> controls,long revision){
    public static final int MAX_FAMILIES=256,MAX_FUSIONS=64;
    public static final PowerPortfolio EMPTY=new PowerPortfolio("",Map.of(),Map.of(),0);
    public PowerPortfolio(String primary,Map<String,FamilyProgress> families,Map<String,FamilyProgress> fusions,long revision){this(primary,families,fusions,Map.of(),revision);}
    public PowerPortfolio{
        Objects.requireNonNull(primary);Objects.requireNonNull(families);Objects.requireNonNull(fusions);Objects.requireNonNull(controls);
        if(families.size()>MAX_FAMILIES||fusions.size()>MAX_FUSIONS||revision<0)throw new IllegalArgumentException("Power portfolio exceeds storage bounds");
        families.keySet().forEach(MasteryEvidence::requireId);fusions.keySet().forEach(MasteryEvidence::requireId);
        if(primary.isEmpty()!=families.isEmpty()||!primary.isEmpty()&&!families.containsKey(primary)||families.values().stream().anyMatch(Objects::isNull)||fusions.values().stream().anyMatch(Objects::isNull))throw new IllegalArgumentException("Invalid primary family or progress");
        if(controls.size()>MAX_FAMILIES||!families.keySet().containsAll(controls.keySet())||controls.values().stream().anyMatch(Objects::isNull))throw new IllegalArgumentException("Controls require an acquired family");
        families=Map.copyOf(families);fusions=Map.copyOf(fusions);controls=Map.copyOf(controls);
    }
    public boolean owns(String family){return families.containsKey(family);}
    /** Reject stale writers and loss of earned progress at every native storage boundary. */
    public boolean preserves(PowerPortfolio previous){
        if(equals(previous))return true;
        return revision>previous.revision&&preserves(families,previous.families)&&preserves(fusions,previous.fusions)
                &&controls.keySet().containsAll(previous.controls.keySet());
    }
    private static boolean preserves(Map<String,FamilyProgress> next,Map<String,FamilyProgress> previous){
        for(var entry:previous.entrySet()){
            var old=entry.getValue();var value=next.get(entry.getKey());
            if(value==null||value.earned().ordinal()<old.earned().ordinal()||value.lastOutcomeTick()<old.lastOutcomeTick()
                    ||!value.completed().containsAll(old.completed())||!value.legacyAbilities().containsAll(old.legacyAbilities()))return false;
            for(var proof:old.evidence().entrySet()){
                if(value.completed().contains(proof.getKey()))continue;
                var retained=value.evidence().get(proof.getKey());var before=proof.getValue();
                if(retained==null||retained.outcomes()<before.outcomes()||retained.lastTick()<before.lastTick()
                        ||!retained.events().containsAll(before.events())||!retained.targets().containsAll(before.targets())
                        ||!retained.encounters().containsAll(before.encounters())||!retained.pairs().containsAll(before.pairs()))return false;
            }
        }
        return true;
    }
    /** The server acquisition policy must commit before calling this storage operation. */
    public PowerPortfolio acquire(String family){
        MasteryEvidence.requireId(family);if(owns(family))return this;
        var added=new LinkedHashMap<>(families);added.put(family,FamilyProgress.BEGINNER);
        return new PowerPortfolio(primary.isEmpty()?family:primary,added,fusions,controls,nextRevision());
    }
    public PowerPortfolio progress(String family,FamilyProgress next){
        var previous=families.get(family);if(previous==null)throw new IllegalArgumentException("Cannot train an unacquired power");
        if(next.earned().ordinal()<previous.earned().ordinal()||!next.completed().containsAll(previous.completed())||!next.legacyAbilities().containsAll(previous.legacyAbilities()))throw new IllegalArgumentException("Earned progress cannot be reduced");
        if(next.equals(previous))return this;var changed=new LinkedHashMap<>(families);changed.put(family,next);
        return new PowerPortfolio(primary,changed,fusions,controls,nextRevision());
    }
    public PowerPortfolio select(String family){
        if(!owns(family))throw new IllegalArgumentException("Cannot select an unacquired power");
        return primary.equals(family)?this:new PowerPortfolio(family,families,fusions,controls,nextRevision());
    }
    public AutomationControls controlsFor(String family){return controls.getOrDefault(family,AutomationControls.DEFAULT);}
    public PowerPortfolio configure(String family,AutomationControls value){
        if(!owns(family))throw new IllegalArgumentException("Cannot configure an unacquired power");Objects.requireNonNull(value);
        if(value.equals(controls.get(family)))return this;
        var changed=new LinkedHashMap<>(controls);changed.put(family,value);return new PowerPortfolio(primary,families,fusions,changed,nextRevision());
    }
    private long nextRevision(){if(revision==Long.MAX_VALUE)throw new IllegalStateException("Power portfolio revision exhausted");return revision+1;}
}
