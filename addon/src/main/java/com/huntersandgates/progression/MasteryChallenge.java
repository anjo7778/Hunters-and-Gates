package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.util.Objects;
import java.util.Set;

/** Authored milestones have distinct tactics, targets and encounter requirements. */
public record MasteryChallenge(String id,PowerMastery unlocks,Set<MasteryEvidence.Kind> kinds,
        Set<String> abilities,int outcomes,int distinctTargets,int distinctEncounters,
        int minimumInterval,double minimumMagnitude,boolean allowsTraining,Set<MasteryEvidence.Tactic> tactics){
    public MasteryChallenge(String id,PowerMastery unlocks,Set<MasteryEvidence.Kind> kinds,Set<String> abilities,int outcomes,int distinctTargets,int distinctEncounters,int minimumInterval,double minimumMagnitude,boolean allowsTraining){
        this(id,unlocks,kinds,abilities,outcomes,distinctTargets,distinctEncounters,minimumInterval,minimumMagnitude,allowsTraining,Set.of());
    }
    public MasteryChallenge{
        MasteryEvidence.requireId(id);Objects.requireNonNull(unlocks);Objects.requireNonNull(kinds);Objects.requireNonNull(abilities);
        if(unlocks==PowerMastery.BEGINNER||kinds.isEmpty()||kinds.size()>MasteryEvidence.Kind.values().length
                ||abilities.size()>64||outcomes<1||outcomes>64||distinctTargets<1||distinctTargets>16
                ||distinctEncounters<1||distinctEncounters>16||outcomes<Math.max(distinctTargets,distinctEncounters)
                ||minimumInterval<20||minimumInterval>72000||!Double.isFinite(minimumMagnitude)||minimumMagnitude<=0)
            throw new IllegalArgumentException("Invalid mastery challenge bounds");
        abilities.forEach(MasteryEvidence::requireId);kinds=Set.copyOf(kinds);abilities=Set.copyOf(abilities);tactics=Set.copyOf(tactics);
    }
    boolean accepts(MasteryEvidence event){
        // A simulated opponent can itself be hostile. Natural Judgment
        // milestones reject that evidence even at the lower portfolio boundary.
        if(event.training() && !allowsTraining && switch(id){
            case "judgment_contact","judgment_practice","judgment_rotation","judgment_pressure","judgment_synergy" -> true;
            default -> false;
        })return false;
        return !event.temporary()&&event.tactics().containsAll(tactics)&&kinds.contains(event.kind())&&(abilities.isEmpty()||abilities.contains(event.abilityId()))
                &&event.magnitude()>=minimumMagnitude&&(event.hostile()||event.training()&&allowsTraining()
                    ||Set.of(MasteryEvidence.Kind.HEAL,MasteryEvidence.Kind.CLEANSE,MasteryEvidence.Kind.REPAIR,
                        MasteryEvidence.Kind.ALLY_PROTECTION,MasteryEvidence.Kind.GUARD,MasteryEvidence.Kind.INTERCEPT).contains(event.kind()));
    }
}
