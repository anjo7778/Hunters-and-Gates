package com.huntersandgates.monster.intelligence.model;

import org.junit.jupiter.api.Test;

final class MonsterMindTest {
    @Test void speciesAndIndividualTraits(){MonsterMindAssertions.deterministicSpecies();}
    @Test void perceptionDoesNotRevealHiddenTruth(){MonsterMindAssertions.unknownAndHiddenTargets();}
    @Test void reactionAndNativeCommitment(){MonsterMindAssertions.reactionAndCommitment();}
    @Test void countersNeedRealCapabilities(){MonsterMindAssertions.actualCapabilities();}
    @Test void repeatedExperienceChangesTactics(){MonsterMindAssertions.learningChangesResponse();}
    @Test void communicatedFactsKeepProvenance(){MonsterMindAssertions.communicatedKnowledge();}
    @Test void receiptEvictionAndReloadDoNotRelearn()throws Exception{MonsterMindAssertions.replaySurvivesEviction();}
    @Test void retentionDoesNotTrackThroughWalls(){MonsterMindAssertions.retentionAndSearch();}
    @Test void lifetimeMemoryRemainsBounded()throws Exception{MonsterMindAssertions.boundedLifetimeMemory();}
    @Test void malformedAndUnknownStateIsRejected()throws Exception{MonsterMindAssertions.codecRejectsMalformedState();}
    @Test void moraleAndLocalLeadership(){MonsterMindAssertions.moraleAndCommand();}
    @Test void sophisticationDoesNotGrantPowers(){MonsterMindAssertions.presetsRemainCapabilityBounded();}
    @Test void ordinarySightRefreshDoesNotTrain()throws Exception{MonsterMindAssertions.sightingRefreshDoesNotTrain();}
    @Test void unidentifiedImpactDoesNotIdentifyItsAttacker()throws Exception{MonsterMindAssertions.unidentifiedImpact();}
}
