package com.huntersandgates.integration;

import java.util.UUID;
import java.util.function.Supplier;

/** A transient witness of one object in the native failed-activation consumer.
 * It cannot authorize a later sweep or another object, even on the same thread. */
public final class FailedEncounterRollback {
    public record Origin(Object body, UUID bodyId, Object level, Object encounter,
                         UUID instanceId, String encounterKey) {}

    /** Facts read again when the native removal guard evaluates its own rule. */
    public record Observation(Object body, UUID bodyId, Object loadedBody, Object level,
                              Object canonicalEncounter, String instanceId, String encounterKey,
                              int markerMatches, boolean serverThread, boolean alive, boolean removed,
                              boolean matchingDimension, boolean runtimeTagged, boolean pending,
                              boolean abilitySummon, boolean instanceCompleted,
                              boolean encounterActivated, boolean encounterCompleted, boolean tracked) {}

    private record Frame(Origin origin, Supplier<Observation> observation) {}
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();

    /** Invoke the original native consumer exactly once, including exclusions.
     * Nested consumers temporarily replace, then restore, the previous witness. */
    public static void invoke(Origin origin, Supplier<Observation> observation, Runnable original) {
        Frame previous = CURRENT.get();
        CURRENT.set(new Frame(origin, observation));
        try {
            original.run();
        } finally {
            if (previous == null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static boolean permits(Object body, boolean discarded) {
        Frame frame = CURRENT.get();
        if (!discarded || body == null || frame == null || frame.origin() == null) return false;
        Origin origin = frame.origin();
        if (origin.body() != body || origin.bodyId() == null || origin.level() == null
                || origin.encounter() == null || origin.instanceId() == null
                || origin.encounterKey() == null || origin.encounterKey().isBlank()
                || frame.observation() == null) return false;
        Observation actual = frame.observation().get();
        return actual != null && actual.body() == body && actual.loadedBody() == body
                && origin.bodyId().equals(actual.bodyId()) && actual.level() == origin.level()
                && actual.canonicalEncounter() == origin.encounter()
                && origin.instanceId().toString().equals(actual.instanceId())
                && origin.encounterKey().equals(actual.encounterKey()) && actual.markerMatches() == 1
                && actual.serverThread() && actual.alive() && !actual.removed() && actual.matchingDimension()
                && actual.runtimeTagged() && actual.pending() && !actual.abilitySummon()
                && !actual.instanceCompleted() && actual.encounterActivated()
                && !actual.encounterCompleted() && !actual.tracked();
    }

    private FailedEncounterRollback() {}
}
