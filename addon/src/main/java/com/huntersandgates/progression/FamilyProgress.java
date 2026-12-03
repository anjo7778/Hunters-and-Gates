package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.*;

/** Individual technique progression, separate from rank, rarity, native XP and Authority. */
public record FamilyProgress(PowerMastery earned,Set<String> completed,
        Map<String,ChallengeProgress> evidence,Set<String> legacyAbilities,long lastOutcomeTick){
    public static final FamilyProgress BEGINNER=new FamilyProgress(PowerMastery.BEGINNER,Set.of(),Map.of(),Set.of());
    public FamilyProgress{
        Objects.requireNonNull(earned);Objects.requireNonNull(completed);Objects.requireNonNull(evidence);Objects.requireNonNull(legacyAbilities);
        if(completed.size()>128||evidence.size()>64||legacyAbilities.size()>128||lastOutcomeTick< -1)throw new IllegalArgumentException("Family progress exceeds bounded storage");
        completed.forEach(MasteryEvidence::requireId);evidence.keySet().forEach(MasteryEvidence::requireId);legacyAbilities.forEach(MasteryEvidence::requireId);
        if(evidence.values().stream().anyMatch(Objects::isNull))throw new IllegalArgumentException("Missing challenge evidence");
        completed=Set.copyOf(completed);evidence=Map.copyOf(evidence);legacyAbilities=Set.copyOf(legacyAbilities);
    }
    public FamilyProgress(PowerMastery earned,Set<String> completed,Map<String,ChallengeProgress> evidence,Set<String> legacyAbilities){this(earned,completed,evidence,legacyAbilities,-1);}
    public FamilyProgress observe(List<MasteryChallenge> challenges,MasteryEvidence event){
        if(challenges.size()>64||new HashSet<>(challenges.stream().map(MasteryChallenge::id).toList()).size()!=challenges.size())throw new IllegalArgumentException("Invalid family challenge definitions");
        if(event.tick()<=lastOutcomeTick)return this;
        var done=new HashSet<>(completed);var records=new LinkedHashMap<>(evidence);boolean changed=false;
        for(var challenge:challenges){
            // Earn the next stage through its actual techniques; no skipping every stage with one hit.
            if(done.contains(challenge.id())||challenge.unlocks().ordinal()>earned.ordinal()+1)continue;
            var old=records.getOrDefault(challenge.id(),ChallengeProgress.EMPTY);var next=old.observe(challenge,event);
            if(next==old)continue;changed=true;
            if(next.complete(challenge)){done.add(challenge.id());records.remove(challenge.id());}else records.put(challenge.id(),next);
        }
        if(!changed)return this;
        PowerMastery stage=earned;
        for(var candidate:PowerMastery.values()){
            if(candidate.ordinal()!=stage.ordinal()+1)continue;
            var required=challenges.stream().filter(c->c.unlocks()==candidate).toList();
            if(required.isEmpty()||required.stream().anyMatch(c->!done.contains(c.id())))break;
            stage=candidate;
        }
        return new FamilyProgress(stage,done,records,legacyAbilities,event.tick());
    }
    public FamilyProgress preserveLegacy(PowerMastery oldEarned,Collection<String> learned){
        var names=new HashSet<>(legacyAbilities);names.addAll(learned);
        return new FamilyProgress(PowerMastery.max(earned,oldEarned),completed,evidence,names,lastOutcomeTick);
    }
}
