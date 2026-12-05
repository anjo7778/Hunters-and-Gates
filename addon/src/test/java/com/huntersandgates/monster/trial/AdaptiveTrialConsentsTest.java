package com.huntersandgates.monster.trial;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AdaptiveTrialConsentsTest {
    private static final UUID GATE = new UUID(1, 2), FIRST = new UUID(0, 1), SECOND = new UUID(0, 2);
    private static final String HASH = "a".repeat(64);
    private static AdaptiveTrialConsents.Offer offer(UUID gate, double level) {
        return new AdaptiveTrialConsents.Offer(gate, HASH, List.of(new AdaptiveTrialAdmission.Member(FIRST, 10),
                new AdaptiveTrialAdmission.Member(SECOND, level)));
    }
    @Test void initiatorCannotConsentAnotherPlayerAndExactPartyConsumesOnce() {
        var state = new AdaptiveTrialConsents(); var offer = offer(GATE, 30); var first = new Object(); var second = new Object();
        var sessions = Map.of(FIRST, first, SECOND, second);
        assertEquals("", state.consent(offer, FIRST, first, 100));
        assertFalse(state.blocker(offer, sessions, 100).isEmpty());
        assertEquals("", state.consent(offer, SECOND, second, 101));
        assertEquals("", state.blocker(offer, sessions, 102)); assertTrue(state.consume(offer, sessions, 102));
        assertFalse(state.consume(offer, sessions, 102)); assertEquals(0, state.size());
    }
    @Test void nativeSessionReplacementWithSameIdentityCannotReuseConsent() {
        var state = new AdaptiveTrialConsents(); var offer = offer(GATE, 30); var first = new Object(); var second = new Object();
        state.consent(offer, FIRST, first, 100); state.consent(offer, SECOND, second, 100);
        assertFalse(state.blocker(offer, Map.of(FIRST, first, SECOND, new Object()), 101).isEmpty());
        assertFalse(state.consume(offer, Map.of(FIRST, first, SECOND, second), 102));
        assertEquals(0, state.size());
    }
    @Test void returningToAnObservedPriorOfferCannotReviveItsConsent() {
        var original = offer(GATE, 30); var first = new Object(); var second = new Object();
        var sessions = Map.of(FIRST, first, SECOND, second);
        var changedOffers = List.of(offer(GATE, 31),
                new AdaptiveTrialConsents.Offer(GATE, "b".repeat(64), original.members()),
                new AdaptiveTrialConsents.Offer(GATE, HASH, List.of(original.members().getFirst())));
        for (var changed : changedOffers) {
            var state = new AdaptiveTrialConsents();
            state.consent(original, FIRST, first, 100); state.consent(original, SECOND, second, 100);
            assertFalse(state.blocker(changed, sessions, 101).isEmpty());
            assertFalse(state.consume(original, sessions, 102)); assertEquals(0, state.size());
            state.consent(original, FIRST, first, 103);
            assertFalse(state.consume(original, sessions, 103));
            state.consent(original, SECOND, second, 104);
            assertTrue(state.consume(original, sessions, 104));
        }
    }
    @Test void observedMissingOrSubstitutedNativeRosterCannotReviveOldSessions() {
        var original = offer(GATE, 30); var first = new Object(); var second = new Object();
        var sessions = Map.of(FIRST, first, SECOND, second);
        var changedSessions = List.of(Map.of(FIRST, first), Map.of(FIRST, first, new UUID(0, 3), second));
        for (var changed : changedSessions) {
            var state = new AdaptiveTrialConsents();
            state.consent(original, FIRST, first, 100); state.consent(original, SECOND, second, 100);
            assertFalse(state.blocker(original, changed, 101).isEmpty());
            assertFalse(state.consume(original, sessions, 102)); assertEquals(0, state.size());
        }
    }
    @Test void replacingASessionDuringConsentRequiresEveryParticipantToConsentAgain() {
        var original = offer(GATE, 30); var first = new Object(); var second = new Object(); var rejoined = new Object();
        var state = new AdaptiveTrialConsents();
        state.consent(original, FIRST, first, 100); state.consent(original, SECOND, second, 100);
        state.consent(original, SECOND, rejoined, 101);
        var current = Map.of(FIRST, first, SECOND, rejoined);
        assertFalse(state.consume(original, current, 101));
        state.consent(original, FIRST, first, 102); assertTrue(state.consume(original, current, 102));
    }
    @Test void missingEarlierConsentCannotHideALaterObservedSessionReplacement() {
        var original = offer(GATE, 30); var first = new Object(); var second = new Object();
        var state = new AdaptiveTrialConsents(); state.consent(original, SECOND, second, 100);
        assertFalse(state.blocker(original, Map.of(FIRST, first, SECOND, new Object()), 101).isEmpty());
        state.consent(original, FIRST, first, 102);
        assertFalse(state.consume(original, Map.of(FIRST, first, SECOND, second), 102));
    }
    @Test void levelRosterGateAndRulesChangesInvalidateTheWholeOffer() {
        var state = new AdaptiveTrialConsents(); var offer = offer(GATE, 30); var first = new Object(); var second = new Object();
        var sessions = Map.of(FIRST, first, SECOND, second);
        state.consent(offer, FIRST, first, 100); state.consent(offer, SECOND, second, 100);
        assertFalse(state.blocker(offer(GATE, 31), sessions, 101).isEmpty());
        assertFalse(state.blocker(offer(new UUID(1, 3), 30), sessions, 101).isEmpty());
        assertFalse(state.blocker(new AdaptiveTrialConsents.Offer(GATE, "b".repeat(64), offer.members()), sessions, 101).isEmpty());
        assertFalse(state.blocker(offer, Map.of(FIRST, first), 101).isEmpty());
        state.consent(offer(GATE, 31), FIRST, first, 101);
        assertFalse(state.blocker(offer(GATE, 31), sessions, 101).isEmpty());
        assertFalse(state.blocker(offer, sessions, 101).isEmpty());
    }
    @Test void expirationAndNativeClockRollbackRequireNewConsent() {
        var state = new AdaptiveTrialConsents(); var offer = offer(GATE, 30); var first = new Object(); var second = new Object();
        var sessions = Map.of(FIRST, first, SECOND, second);
        state.consent(offer, FIRST, first, 100); state.consent(offer, SECOND, second, 100);
        assertEquals("", state.blocker(offer, sessions, 300)); assertFalse(state.blocker(offer, sessions, 301).isEmpty());
        state.consent(offer, FIRST, first, 400); state.consent(offer, SECOND, second, 400);
        assertFalse(state.blocker(offer, sessions, 399).isEmpty()); assertFalse(state.blocker(offer, sessions, 400).isEmpty());
    }
    @Test void overflowAndForeignCallerCannotCreateConsent() {
        var state = new AdaptiveTrialConsents(); var offer = offer(GATE, 30);
        assertFalse(state.consent(offer, FIRST, new Object(), Long.MAX_VALUE).isEmpty());
        assertFalse(state.consent(offer, new UUID(0, 3), new Object(), 1).isEmpty()); assertEquals(0, state.size());
    }
    @Test void boundedPendingGatesDoNotEvictOtherLiveConsents() {
        var state = new AdaptiveTrialConsents(); var session = new Object();
        for (int index = 0; index < AdaptiveTrialConsents.MAX_GATES; index++)
            assertEquals("", state.consent(offer(new UUID(2, index), 30), FIRST, session, 10));
        assertFalse(state.consent(offer(GATE, 30), FIRST, session, 11).isEmpty());
        assertEquals(AdaptiveTrialConsents.MAX_GATES, state.size());
        assertEquals("", state.consent(offer(GATE, 30), FIRST, session, 211)); assertEquals(1, state.size());
        state.clear(); assertEquals(0, state.size());
    }
}
