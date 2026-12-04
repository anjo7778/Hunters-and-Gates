package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Test-only ownership of three actual rendered phases from one native strike.
 * This class has no clock, image writer, publication callback, or gameplay state. */
public final class ForgeCaptureSequence<P extends AutoCloseable> implements AutoCloseable {
    public static final int MAX_STRIKES = 30;
    public static final int MAX_REJECTIONS = 30;

    public enum Phase {
        RAISED("phase7_forge_raised", 0, 2),
        IMPACT("phase7_forge_impact", 4, 4),
        RECOVERY("phase7_forge_recovery", 7, 9);

        private final String captureName;
        private final int firstAge, lastAge;
        Phase(String captureName, int firstAge, int lastAge) {
            this.captureName = captureName;
            this.firstAge = firstAge;
            this.lastAge = lastAge;
        }
        public String captureName() { return captureName; }
        public boolean accepts(int age) { return age >= firstAge && age <= lastAge; }
    }

    public enum CaptureResult { REJECTED, STAGED, COMPLETE }
    public record Capture<P>(Phase phase, UUID strike, int age, long worldFrame, P payload) {}
    public record Rejection(String reason, UUID strike, Phase expectedPhase, int age, long worldFrame) {}
    private record Observation(UUID strike, int age, long worldFrame) {}

    private final List<Capture<P>> staged = new ArrayList<>(3);
    private final Set<UUID> seen = new LinkedHashSet<>();
    private final Set<UUID> retired = new LinkedHashSet<>();
    private final List<Rejection> rejections = new ArrayList<>(MAX_REJECTIONS);
    private UUID strike;
    private Observation lastObservation;
    private long lastObservedFrame = -1, lastCapturedFrame = -1, rejectionCount;
    private boolean closed, exhausted;

    public ForgeCaptureSequence() {}

    public Phase expectedPhase() {
        return closed || staged.size() == 3 ? null : Phase.values()[staged.size()];
    }
    public UUID strike() { return strike; }
    public int stagedCount() { return staged.size(); }
    public long rejectionCount() { return rejectionCount; }
    public List<Rejection> rejections() { return List.copyOf(rejections); }
    public Set<UUID> retiredStrikes() { return Set.copyOf(retired); }

    /** No partial payloads are exposed for publication. A complete set remains
     * owned here until the caller has written/hashed/published all three or closes. */
    public List<Capture<P>> completed() {
        return staged.size() == 3 ? List.copyOf(staged) : List.of();
    }

    /** Observe only an actual rendered witness. A null/no-draw observation cannot
     * expire a candidate, regardless of wall time or the supplied frame counter.
     * Returns true only when an existing partial payload set was abandoned. */
    public boolean observe(UUID renderedStrike, int age, long worldFrame) {
        if (closed || staged.size() == 3 || renderedStrike == null) return false;
        if (age < 0 || worldFrame < 0) {
            reject("invalid_observation", renderedStrike, age, worldFrame); return false;
        }
        if (worldFrame < lastObservedFrame || worldFrame == lastObservedFrame
                && (lastObservation == null || !lastObservation.equals(new Observation(renderedStrike, age, worldFrame)))) {
            reject("stale_observation", renderedStrike, age, worldFrame); return false;
        }
        lastObservedFrame = worldFrame;
        if (retired.contains(renderedStrike)) {
            reject("retired_strike", renderedStrike, age, worldFrame); return false;
        }
        if (exhausted) {
            reject("strike_limit", renderedStrike, age, worldFrame); return false;
        }
        if (lastObservation != null && renderedStrike.equals(lastObservation.strike()) && age < lastObservation.age()) {
            reject("age_regression", renderedStrike, age, worldFrame); return false;
        }
        boolean abandoned = false;
        if (strike != null && !strike.equals(renderedStrike)) {
            abandoned = !staged.isEmpty();
            retire("later_strike_rendered", age, worldFrame);
        }
        if (!seen.contains(renderedStrike)) {
            if (seen.size() == MAX_STRIKES) {
                exhausted = true;
                reject("strike_limit", renderedStrike, age, worldFrame);
                return abandoned;
            }
            seen.add(renderedStrike);
        }
        lastObservation = new Observation(renderedStrike, age, worldFrame);
        if (strike == null) strike = renderedStrike;
        if (age > expectedPhase().lastAge) {
            abandoned |= !staged.isEmpty();
            retire("phase_missed", age, worldFrame);
        }
        return abandoned;
    }

    /** Ownership transfers only on STAGED or COMPLETE. A rejected fresh payload
     * remains the caller's responsibility; never resubmit an already owned payload.
     * Captures must match the latest real rendered witness and increasing frames. */
    public CaptureResult capture(Phase phase, UUID renderedStrike, int age, long worldFrame, P payload) {
        Objects.requireNonNull(payload, "payload");
        String reason = null;
        if (closed) reason = "closed";
        else if (staged.size() == 3) reason = "already_complete";
        else if (phase != expectedPhase() || phase == null || !phase.accepts(age)) reason = "wrong_phase";
        else if (strike == null || !strike.equals(renderedStrike)) reason = "wrong_strike";
        else if (worldFrame <= lastCapturedFrame) reason = "nonincreasing_frame";
        else if (worldFrame != lastObservedFrame || lastObservation == null
                || !lastObservation.equals(new Observation(renderedStrike, age, worldFrame)))
            reason = "unobserved_frame";
        else if (staged.stream().anyMatch(value -> value.payload() == payload)) reason = "reused_payload";
        if (reason != null) {
            reject(reason, renderedStrike, age, worldFrame);
            return CaptureResult.REJECTED;
        }
        staged.add(new Capture<>(phase, renderedStrike, age, worldFrame, payload));
        lastCapturedFrame = worldFrame;
        return staged.size() == 3 ? CaptureResult.COMPLETE : CaptureResult.STAGED;
    }

    private void reject(String reason, UUID renderedStrike, int age, long worldFrame) {
        if (rejectionCount < Long.MAX_VALUE) rejectionCount++;
        if (rejections.size() < MAX_REJECTIONS)
            rejections.add(new Rejection(reason, renderedStrike, expectedPhase(), age, worldFrame));
    }

    private void retire(String reason, int age, long worldFrame) {
        reject(reason, strike, age, worldFrame);
        retired.add(strike);
        strike = null;
        releasePayloads();
    }

    private void releasePayloads() {
        var releasing = List.copyOf(staged);
        staged.clear();
        IllegalStateException failure = null;
        for (var capture : releasing) {
            try { capture.payload().close(); }
            catch (Exception cause) {
                if (failure == null) failure = new IllegalStateException("Cannot close staged forge capture", cause);
                else failure.addSuppressed(cause);
            }
        }
        if (failure != null) throw failure;
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        strike = null;
        releasePayloads();
    }
}
