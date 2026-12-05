package com.huntersandgates.appearance;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CombatFeedbackTimelineTest {
    private static final CombatFeedbackSettings FULL = new CombatFeedbackSettings(100, 100);
    @Test void defaultOffConsumesEventsWithoutBankingAVisibleEffect() {
        var t = new CombatFeedbackTimeline(); var id = UUID.randomUUID();
        assertFalse(t.offer(id, 0, 0, 1, 0, 1, 100, CombatFeedbackSettings.OFF));
        assertEquals(0, t.activePulses()); assertEquals(0, t.takeFrame(0, 0));
        assertFalse(t.offer(id, 1, 1, 1, 0, 1, 100, FULL));
        assertEquals(CombatFeedbackTimeline.Camera.STILL, t.camera(1, 0, 1, 0));
    }
    @Test void directionalCameraOffsetsReverseWithTheActualRelativeBearing() {
        var left = new CombatFeedbackTimeline(); var right = new CombatFeedbackTimeline();
        assertTrue(left.offer(UUID.randomUUID(), 0, 0, -1, 0, 1, 100, FULL));
        assertTrue(right.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, FULL));
        var a = left.camera(0, 0, 0, 0); var b = right.camera(0, 0, 0, 0);
        assertTrue(a.yaw() > 0 && b.yaw() < 0); assertEquals(a.yaw(), -b.yaw()); assertEquals(a.roll(), -b.roll());
        assertEquals(-a.yaw(), left.camera(0, 0, 0, 180).yaw(), .00001);
    }
    @Test void independentPreferencesCannotEnableTheOtherEffect() {
        var shake = new CombatFeedbackTimeline(); var frame = new CombatFeedbackTimeline();
        shake.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, new CombatFeedbackSettings(100, 0));
        frame.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, new CombatFeedbackSettings(0, 100));
        assertNotEquals(CombatFeedbackTimeline.Camera.STILL, shake.camera(0, 0, 0, 0)); assertEquals(0, shake.takeFrame(0, 0));
        assertEquals(CombatFeedbackTimeline.Camera.STILL, frame.camera(0, 0, 0, 0)); assertTrue(frame.takeFrame(0, 0) > 0);
    }
    @Test void impactHasTwoFramesAndASeparateOneSecondAdmissionInterval() {
        var t = new CombatFeedbackTimeline(); var frameOnly = new CombatFeedbackSettings(0, 100);
        assertTrue(t.offer(UUID.randomUUID(), 0, 0, 0, 0, 0, 100, frameOnly));
        assertEquals(32, t.takeFrame(0, 0)); assertEquals(16, t.takeFrame(0, 1)); assertEquals(0, t.takeFrame(0, 2));
        assertFalse(t.offer(UUID.randomUUID(), 19, 950_000_000L, 0, 0, 0, 100, frameOnly));
        assertFalse(t.offer(UUID.randomUUID(), 20, 999_999_999L, 0, 0, 0, 100, frameOnly));
        assertTrue(t.offer(UUID.randomUUID(), 21, 1_000_000_000L, 0, 0, 0, 100, frameOnly));
        assertEquals(0, t.takeFrame(21, 1_150_000_001L));
    }
    @Test void wallTimeAndTickExpiryIndependentlyPreventStaleCameraMotion() {
        var t = new CombatFeedbackTimeline();
        t.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, FULL);
        assertEquals(CombatFeedbackTimeline.Camera.STILL, t.camera(0, 0, 500_000_001L, 0));
        t.offer(UUID.randomUUID(), 20, 1_000_000_000L, 1, 0, 1, 100, FULL);
        assertEquals(CombatFeedbackTimeline.Camera.STILL, t.camera(28, 0, 1_000_000_001L, 0));
        t.offer(UUID.randomUUID(), 40, 2_000_000_000L, 1, 0, 1, 100, FULL); t.cancelEffects();
        assertEquals(CombatFeedbackTimeline.Camera.STILL, t.camera(40, 0, 2_000_000_001L, 0)); assertEquals(0, t.takeFrame(40, 2_000_000_001L));
    }
    @Test void crowdedEventsHaveFiniteMemoryAndCannotStackBeyondCameraBounds() {
        var t = new CombatFeedbackTimeline();
        for (int tick = 0; tick < 1000; tick++) {
            for (int incoming = 0; incoming < 100; incoming++) t.offer(UUID.randomUUID(), tick, tick * 50_000_000L, 1, 1, 2, 100, FULL);
            assertTrue(t.activePulses() <= CombatFeedbackTimeline.MAX_PULSES);
            assertTrue(t.rememberedEvents() <= CombatFeedbackTimeline.MAX_SEEN);
            var v = t.camera(tick, .5, tick * 50_000_000L, tick * 17);
            assertTrue(Float.isFinite(v.yaw()) && Float.isFinite(v.pitch()) && Float.isFinite(v.roll()));
            assertTrue(Math.abs(v.yaw()) <= 1.5 && Math.abs(v.pitch()) <= .800001 && Math.abs(v.roll()) <= 1.200001);
        }
        t.clear(); assertEquals(0, t.activePulses()); assertEquals(0, t.rememberedEvents());
    }
    @Test void malformedOrDistantInputCannotEnterTheCosmeticQueue() {
        var t = new CombatFeedbackTimeline();
        assertFalse(t.offer(UUID.randomUUID(), 0, 0, Double.NaN, 0, 1, 100, FULL));
        assertFalse(t.offer(UUID.randomUUID(), 0, 0, Double.MAX_VALUE, Double.MAX_VALUE, 0, 100, FULL));
        assertFalse(t.offer(UUID.randomUUID(), 0, 0, 1, 0, 32, 100, FULL));
        assertFalse(t.offer(UUID.randomUUID(), Long.MAX_VALUE, 0, 1, 0, 1, 100, FULL));
        assertFalse(t.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 0, FULL));
        assertEquals(0, t.rememberedEvents()); assertEquals(CombatFeedbackTimeline.Camera.STILL, t.camera(0, Double.NaN, 0, 0));
    }
    @Test void distanceAndChosenIntensityReduceTheSameNativeEvent() {
        var near = new CombatFeedbackTimeline(); var far = new CombatFeedbackTimeline(); var quiet = new CombatFeedbackTimeline();
        near.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, FULL);
        far.offer(UUID.randomUUID(), 0, 0, 24, 0, 24, 100, FULL);
        quiet.offer(UUID.randomUUID(), 0, 0, 1, 0, 1, 100, new CombatFeedbackSettings(25, 25));
        assertTrue(Math.abs(far.camera(0, 0, 0, 0).yaw()) < Math.abs(near.camera(0, 0, 0, 0).yaw()));
        assertEquals(near.camera(0, 0, 0, 0).yaw() / 4, quiet.camera(0, 0, 0, 0).yaw());
        assertTrue(quiet.takeFrame(0, 0) < near.takeFrame(0, 0));
    }
}
