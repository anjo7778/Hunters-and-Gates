package com.huntersandgates.monster.intelligence.model;

import java.io.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import static org.junit.jupiter.api.Assertions.*;

final class MonsterMindTest {
    private static final UUID SELF = new UUID(1, 1), FIRST = new UUID(2, 2), OTHER = new UUID(2, 3);
    private static final IntelligenceSettings SETTINGS = IntelligenceSettings.defaults()
            .withRetention(IntelligenceSettings.Retention.LIFETIME);
    private static final CognitionTraits TRAITS = new CognitionTraits(75,75,75,75,80,80,80,70,80,75,50,80,
            CognitionTraits.Personality.CAUTIOUS);
    private static final Observation.Point SEEN = new Observation.Point(10,64,5);

    private static MonsterMind restart(MonsterMind mind) throws IOException {
        var bytes = new ByteArrayOutputStream();
        mind.write(new DataOutputStream(bytes));
        return MonsterMind.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
    }

    private static MonsterMind encounter() {
        var mind = new MonsterMind(SELF, TRAITS);
        for (int i=1; i<=3; i++) {
            var fact = new Observation(new UUID(7,i), FIRST, SELF, "beam", Observation.Sense.VISUAL,
                    Observation.Outcome.HIT, i*20L, SEEN, 1);
            assertTrue(mind.observe(fact, fact.observedTick(), SETTINGS));
        }
        return mind;
    }

    private static Decision lost(MonsterMind mind, UUID previous, long now, double distance) {
        return mind.decide(TacticalContext.builder(now).target(previous,false,false,distance)
                .actions(Action.SEARCH,Action.OBSERVE,Action.FLANK,Action.INTERRUPT).build(), SETTINGS);
    }

    @Test void delayedReportRetainsItsCueWithoutErasingUsableFirsthandPosition() throws IOException {
        var mind = encounter(); // Last visual at tick 60, usable through 485.
        var sender = new UUID(4, 7);
        var report = new Observation(new UUID(7, 9), FIRST, sender, "charge", Observation.Sense.VISUAL,
                Observation.Outcome.SEEN, 70, new Observation.Point(19,64,5), .9).asReport(.75);
        assertTrue(mind.observe(report, 271, SETTINGS));
        mind = restart(mind);
        assertFalse(mind.observe(report, 272, SETTINGS));
        var remembered = mind.knowledge(FIRST, "charge", 272, SETTINGS).orElseThrow();
        assertEquals(1, remembered.exposures());
        assertEquals(0, remembered.directExposures());
        assertEquals(70, remembered.lastObservedTick());
        assertEquals(Action.SEARCH, lost(mind, FIRST, 272, 0).action());
        assertEquals(SEEN, mind.target(FIRST, 485, SETTINGS).orElseThrow().position());
        assertNull(lost(mind, FIRST, 486, 0).targetId());
    }

    @Test void anonymousSoundAfterLosingSightDoesNotNameAnExpiredTarget() throws IOException {
        var mind = encounter();
        long last = 60 + 200 + TRAITS.memory()*3L;
        assertEquals(FIRST, lost(mind,FIRST,last,0).targetId());
        assertEquals(Action.SEARCH, lost(mind,FIRST,last,0).action());
        var noise = new Observation(new UUID(8,1),null,SELF,"footstep",Observation.Sense.AUDITORY,
                Observation.Outcome.SEEN,last+1,new Observation.Point(-4,64,8),.35);
        assertTrue(mind.observe(noise,last+1,SETTINGS));
        mind = restart(mind);
        assertTrue(mind.target(FIRST,last+1,SETTINGS).isEmpty());
        assertTrue(mind.knowledge(FIRST,"beam",last+1,SETTINGS).orElseThrow().familiar());
        var search = lost(mind,FIRST,last+1,0);
        assertEquals(Action.SEARCH,search.action());
        assertNull(search.targetId());
        assertEquals(search,lost(mind,OTHER,last+1,1000));
        assertEquals(search,lost(mind,null,last+1,0));
        assertEquals(search,lost(mind,FIRST,last+121,0));
        assertEquals(Action.OBSERVE,lost(mind,FIRST,last+122,0).action());
        assertEquals(3,mind.learnedExposures());
        assertFalse(mind.observe(noise,last+122,SETTINGS));
    }

    @Test void anUnavailableReplacementCannotBorrowTheFirstTargetsPositionOrIdentity() throws IOException {
        var mind = restart(encounter());
        assertTrue(mind.target(FIRST,70,SETTINGS).isPresent());
        var wait = lost(mind,OTHER,70,1);
        assertEquals(Action.OBSERVE,wait.action());
        assertEquals(lost(mind,null,70,0),wait);
        assertNull(wait.targetId());
        var heard = TacticalContext.builder(71).target(OTHER,false,true,0).actions(Action.SEARCH).build();
        assertEquals(OTHER,mind.decide(heard,SETTINGS).targetId());
        assertEquals(Action.SEARCH,mind.decide(heard,SETTINGS).action());
        assertTrue(mind.target(OTHER,71,SETTINGS).isEmpty());
    }

    @Test void aWarningWithoutASourceCannotBorrowAnExpiredOpponentsCounters() throws IOException {
        var mind = restart(encounter());
        var warning = new TacticalContext.Threat("beam",590,40,true,false,false,false);
        var context = TacticalContext.builder(600).target(FIRST,false,false,0)
                .actions(Action.DODGE,Action.TAKE_COVER).threat(warning).build();
        assertTrue(mind.knowledge(FIRST,"beam",600,SETTINGS).orElseThrow().familiar());
        assertTrue(mind.target(FIRST,600,SETTINGS).isEmpty());
        var response = mind.decide(context,SETTINGS);
        assertEquals(Action.DODGE,response.action());
        assertNull(response.targetId());
        var identified = TacticalContext.builder(600).target(FIRST,false,true,0)
                .actions(Action.DODGE,Action.TAKE_COVER).threat(warning).build();
        assertEquals(Action.TAKE_COVER,mind.decide(identified,SETTINGS).action());
        assertEquals(FIRST,mind.decide(identified,SETTINGS).targetId());
    }

    @Test void aRecognizedPatternDoesNotTransferOnTargetSwitch() throws IOException {
        var mind = restart(encounter());
        var cue = new TacticalContext.Threat("beam",100,40,true,false,false,false);
        for (UUID current : new UUID[]{FIRST,OTHER,FIRST}) {
            var context = TacticalContext.builder(110).target(current,true,false,8).threat(cue)
                    .actions(Action.DODGE,Action.TAKE_COVER).build();
            var response = mind.decide(context,SETTINGS);
            assertEquals(current,response.targetId());
            assertEquals(current.equals(FIRST) ? Action.TAKE_COVER : Action.DODGE,response.action());
        }
        var committed = TacticalContext.builder(110).target(FIRST,true,false,8).threat(cue)
                .actions(Action.DODGE,Action.TAKE_COVER).committedUntil(111).build();
        assertEquals(Action.CONTINUE_NATIVE,mind.decide(committed,SETTINGS).action());
        assertTrue(mind.knowledge(OTHER,"beam",110,SETTINGS).isEmpty());
    }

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
