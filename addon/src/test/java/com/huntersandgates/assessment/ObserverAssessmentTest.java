package com.huntersandgates.assessment;

import static com.huntersandgates.assessment.ObserverAssessment.*;
import static com.huntersandgates.monster.intelligence.model.Observation.Sense.*;
import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.monster.intelligence.hunter.HunterKnowledge;
import com.huntersandgates.monster.intelligence.model.CognitionTraits;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.MonsterMind;
import com.huntersandgates.monster.intelligence.model.Observation;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class ObserverAssessmentTest {
    private static final UUID VIEWER = new UUID(0, 1), SUBJECT = new UUID(0, 2), OTHER = new UUID(0, 3);
    private static final IntelligenceSettings SETTINGS = IntelligenceSettings.defaults()
            .withRetention(IntelligenceSettings.Retention.ENCOUNTER);
    private static final ComparativePower RANGE = ComparativePower.between(475, 510);
    private static final Set<Capability> AXES = Set.of(Capability.REACH, Capability.OFFENSE);

    private static Observation sight(long tick) {
        return new Observation(new UUID(1, tick), SUBJECT, VIEWER, "private-cue", VISUAL,
                Observation.Outcome.SEEN, tick, new Observation.Point(120.25, 73, -41), .6);
    }

    private static HunterKnowledge witnessed() {
        var owner = new HunterKnowledge(VIEWER);
        assertTrue(owner.observe(sight(10), null, 10, SETTINGS));
        return owner;
    }

    private static MonsterMind mind() {
        return new MonsterMind(VIEWER, CognitionTraits.forSpecies("orc", VIEWER, false));
    }

    @Test void noHiddenProfileOrImplicitReadingFromOneSight() {
        var owner = witnessed();
        byte[] before = owner.encode();
        var result = hunter(owner, VIEWER, SUBJECT, 10, SETTINGS, Optional.empty()).orElseThrow();
        assertEquals(Source.FIELD, result.source());
        assertEquals(VISUAL, result.sense());
        assertEquals(ComparativePower.State.UNKNOWN, result.estimate().state());
        assertEquals(EnumSet.allOf(Capability.class), result.unknown());
        assertFalse(result.historical());
        for (var secret : Set.of("private-cue", VIEWER.toString(), SUBJECT.toString(), "120.25"))
            assertFalse(result.toString().contains(secret));
        assertTrue(hunter(owner, OTHER, SUBJECT, 10, SETTINGS, Optional.empty()).isEmpty());
        assertTrue(hunter(owner, VIEWER, OTHER, 10, SETTINGS, Optional.empty()).isEmpty());
        assertTrue(hunter(owner, VIEWER, null, 10, SETTINGS, Optional.empty()).isEmpty());
        assertTrue(hunter(owner, VIEWER, SUBJECT, 9, SETTINGS, Optional.empty()).isEmpty());
        assertArrayEquals(before, owner.encode());
    }

    @Test void intervalsAreObserverBoundImmutableHistoricalAndLimitedByNativeRetention() {
        var owner = witnessed();
        var field = owner.facts(10, SETTINGS).getFirst();
        var axes = EnumSet.copyOf(AXES);
        var sample = Optional.of(Sample.visual(owner, field, 10, RANGE, axes, .95));
        axes.clear();
        var result = hunter(owner, VIEWER, SUBJECT, 1210, SETTINGS, sample).orElseThrow();
        assertTrue(result.historical());
        assertEquals(10, result.observedAt());
        assertEquals(1200, result.age());
        assertEquals(.6, result.originalConfidence());
        assertEquals(AXES, result.demonstrated());
        assertTrue(result.unknown().contains(Capability.RESISTANCE));
        assertFalse(result.unknown().contains(Capability.OFFENSE));
        assertThrows(UnsupportedOperationException.class, () -> result.demonstrated().clear());
        assertEquals(Set.of(ComparativePower.Band.D, ComparativePower.Band.C), result.estimate().possibleBands());
        assertTrue(hunter(owner, VIEWER, SUBJECT, 1211, SETTINGS, sample).isEmpty());
        assertTrue(hunter(owner, OTHER, SUBJECT, 10, SETTINGS, sample).isEmpty());
        assertTrue(hunter(owner, VIEWER, OTHER, 10, SETTINGS, sample).isEmpty());
        var reloaded = HunterKnowledge.decode(owner.encode(), VIEWER);
        assertTrue(hunter(reloaded, VIEWER, SUBJECT, 10, SETTINGS, sample).isEmpty());
        assertTrue(owner.observe(sight(20), null, 20, SETTINGS));
        assertTrue(hunter(owner, VIEWER, SUBJECT, 20, SETTINGS, sample).isEmpty());
        assertTrue(hunter(owner, VIEWER, SUBJECT, 10, SETTINGS, sample).isEmpty());
    }

    @Test void debriefAndTeachingDoNotCopyPrivateMeasurements() {
        var owner = witnessed();
        var sample = Optional.of(Sample.visual(owner, owner.facts(10, SETTINGS).getFirst(), 10, RANGE, AXES, .5));
        assertTrue(owner.localDebrief(11));
        assertTrue(hunter(owner, VIEWER, SUBJECT, 11, SETTINGS, sample).isEmpty());
        var recipient = new HunterKnowledge(OTHER);
        var debrief = owner.reports(11, SETTINGS).getFirst();
        assertTrue(recipient.learn(debrief, VIEWER, .5, 12, SETTINGS));
        var received = recipient.facts(12, SETTINGS).getFirst();
        assertThrows(IllegalArgumentException.class, () -> Sample.visual(recipient, received, 12, RANGE, AXES, .5));
        assertTrue(hunter(recipient, OTHER, SUBJECT, 12, SETTINGS, sample).isEmpty());
        var view = hunter(recipient, OTHER, SUBJECT, 12, SETTINGS, Optional.empty()).orElseThrow();
        assertEquals(Source.ACADEMY, view.source());
        assertEquals(ALLY_REPORT, view.sense());
        assertEquals(.3, view.originalConfidence());
        assertEquals(10, view.observedAt());
        assertEquals(ComparativePower.State.UNKNOWN, view.estimate().state());
        assertTrue(view.demonstrated().isEmpty());
    }

    @Test void monsterUsesOriginalSightHorizonAndSupersession() {
        var owner = mind();
        assertTrue(owner.observe(sight(10), 10, SETTINGS));
        var seen = owner.target(SUBJECT, 10, SETTINGS).orElseThrow();
        var sample = Optional.of(Sample.visual(owner, seen, 10, ComparativePower.atLeast(89_900), AXES, .4));
        var result = monster(owner, VIEWER, SUBJECT, 11, SETTINGS, sample).orElseThrow();
        assertEquals(Source.DIRECT, result.source());
        assertEquals(.4, result.originalConfidence());
        assertTrue(result.estimate().maximum().isEmpty());
        assertEquals(Set.of(ComparativePower.Band.SSS, ComparativePower.Band.EX,
                ComparativePower.Band.X), result.estimate().possibleBands());
        assertEquals(10, owner.clock());
        assertEquals(1, owner.receiptCount());
        assertTrue(monster(owner, VIEWER, SUBJECT, 511, SETTINGS, sample).isEmpty());
        assertTrue(monster(owner, VIEWER, SUBJECT, Long.MAX_VALUE, SETTINGS, sample).isEmpty());
        assertTrue(monster(owner, OTHER, SUBJECT, 10, SETTINGS, sample).isEmpty());
        assertTrue(monster(owner.dormantCopy(10), VIEWER, SUBJECT, 10, SETTINGS, sample).isEmpty());
        var otherLife = mind();
        assertTrue(otherLife.refreshTarget(seen, 10, SETTINGS));
        assertTrue(monster(otherLife, VIEWER, SUBJECT, 10, SETTINGS, sample).isEmpty());
        assertTrue(owner.observe(sight(11), 11, SETTINGS));
        assertTrue(monster(owner, VIEWER, SUBJECT, 11, SETTINGS, sample).isEmpty());
    }

    @Test void anonymousSoundAndReportsCannotFabricateMeasurements() {
        var owner = mind();
        var noise = new Observation(new UUID(1, 4), null, VIEWER, "noise", AUDITORY,
                Observation.Outcome.SEEN, 10, sight(10).position(), .5);
        assertTrue(owner.observe(noise, 10, SETTINGS));
        assertTrue(monster(owner, VIEWER, SUBJECT, 10, SETTINGS, Optional.empty()).isEmpty());
        var receiver = new MonsterMind(OTHER, owner.traits());
        assertTrue(receiver.observe(sight(10).asReport(.5), 10, SETTINGS));
        var report = receiver.target(SUBJECT, 10, SETTINGS).orElseThrow();
        assertThrows(IllegalArgumentException.class, () -> Sample.visual(receiver, report, 10, RANGE, AXES, .5));
        var view = monster(receiver, OTHER, SUBJECT, 10, SETTINGS, Optional.empty()).orElseThrow();
        assertEquals(Source.ALLY_REPORT, view.source());
        assertEquals(ComparativePower.State.UNKNOWN, view.estimate().state());
    }

    @Test void exactPrivateRatingsAndInvalidOrStaleInputsCannotBecomeObservations() {
        var owner = witnessed();
        var field = owner.facts(10, SETTINGS).getFirst();
        for (var invalid : new ComparativePower[]{ComparativePower.of(42_140), ComparativePower.of(0),
                ComparativePower.of(-1), ComparativePower.noncombat()})
            assertThrows(IllegalArgumentException.class, () -> Sample.visual(owner, field, 10, invalid, AXES, .7));
        for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, 0, -.1, 1.01})
            assertThrows(IllegalArgumentException.class, () -> Sample.visual(owner, field, 10, RANGE, AXES, invalid));
        assertThrows(IllegalArgumentException.class, () -> Sample.visual(owner, field, 11, RANGE, AXES, .5));
        var sample = Optional.of(Sample.visual(owner, field, 10, ComparativePower.unmeasurable(), AXES, .3));
        var result = hunter(owner, VIEWER, SUBJECT, 10, SETTINGS, sample).orElseThrow();
        assertEquals(ComparativePower.State.UNMEASURABLE, result.estimate().state());
        assertTrue(result.estimate().maximum().isEmpty());
    }
}
