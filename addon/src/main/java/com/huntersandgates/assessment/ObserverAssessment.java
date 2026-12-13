package com.huntersandgates.assessment;

import com.huntersandgates.monster.intelligence.hunter.HunterKnowledge;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.MonsterMind;
import com.huntersandgates.monster.intelligence.model.Observation.Sense;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Read-only view for a single authenticated observer. No registry, world lookup,
 * public broadcast, implicit subject discovery or second retention policy.
 * The caller supplies the owner's actual clock, settings and current memory.
 */
public final class ObserverAssessment {
    private ObserverAssessment() {}

    /** Field-visible dimensions only. A demonstrated dimension gives no numeric stat. */
    public enum Capability { OFFENSE, DEFENSE, SUSTAIN, REACH, MOBILITY, CONTROL, RESISTANCE }
    public enum Source { FIELD, SURVIVOR, ACADEMY, DIRECT, ALLY_REPORT }

    /** Viewer-local facts only. Confidence belongs to the original observation. */
    public record View(Source source, Sense sense, long observedAt, long age,
            double originalConfidence, ComparativePower estimate, Set<Capability> demonstrated) {
        public View {
            Objects.requireNonNull(source);
            Objects.requireNonNull(sense);
            Objects.requireNonNull(estimate);
            if (observedAt < 0 || age < 0 || !Double.isFinite(originalConfidence)
                    || originalConfidence <= 0 || originalConfidence > 1)
                throw new IllegalArgumentException("Invalid observation metadata");
            requireUncertain(estimate);
            demonstrated = Set.copyOf(demonstrated);
        }

        public boolean historical() { return age > 0; }
        public Set<Capability> unknown() {
            var rest = EnumSet.allOf(Capability.class);
            rest.removeAll(demonstrated);
            return Set.copyOf(rest);
        }
    }

    private static void requireUncertain(ComparativePower estimate) {
        switch (estimate.state()) {
            case INTERVAL, LOWER_BOUND, UNMEASURABLE, UNKNOWN -> { }
            default -> throw new IllegalArgumentException("Only uncertain field readings are supported");
        }
    }

    /**
     * Optional estimate supplied by a trusted adapter at the same visual sample.
     * Factories are package-local and samples must not be cached across owner lifetimes. Existing field notes alone have
     * no numeric reading. Never derive one from a hidden profile or an ally report.
     */
    public static final class Sample {
        private final Object owner;
        private final Object witness;
        private final ComparativePower estimate;
        private final Set<Capability> demonstrated;
        private final double confidence;

        private Sample(Object owner, Object witness, Sense sense, ComparativePower estimate,
                       Set<Capability> demonstrated, double confidence) {
            if (sense != Sense.VISUAL || !Double.isFinite(confidence) || confidence <= 0 || confidence > 1)
                throw new IllegalArgumentException("A direct visual estimate is required");
            requireUncertain(estimate);
            this.owner = owner;
            this.witness = witness;
            this.estimate = estimate;
            this.demonstrated = Set.copyOf(demonstrated);
            this.confidence = confidence;
        }

        static Sample visual(HunterKnowledge owner, HunterKnowledge.Fact field, long now,
                             ComparativePower estimate, Set<Capability> demonstrated, double confidence) {
            if (field.origin() != HunterKnowledge.Origin.FIELD || field.observation().observedTick() != now
                    || owner.clock() != now || !owner.hunter().equals(field.observation().sourceId()))
                throw new IllegalArgumentException("Indirect or debriefed evidence");
            return new Sample(owner, field, field.observation().sense(), estimate, demonstrated, confidence);
        }

        static Sample visual(MonsterMind owner, MonsterMind.TargetMemory target, long now,
                             ComparativePower estimate, Set<Capability> demonstrated, double confidence) {
            if (target.observedTick() != now || owner.clock() != now || !owner.id().equals(target.sourceId()))
                throw new IllegalArgumentException("Foreign or historical evidence");
            return new Sample(owner, target, target.sense(), estimate, demonstrated, confidence);
        }
    }

    /** Latest retained fact for this subject. Never select by the strength of an estimate. */
    public static Optional<View> hunter(HunterKnowledge owner, UUID viewer, UUID subject, long now,
                                        IntelligenceSettings settings, Optional<Sample> sample) {
        if (!eligible(owner.hunter(), viewer, subject, owner.clock(), now)) return Optional.empty();
        HunterKnowledge.Fact latest = null;
        for (var fact : owner.facts(now, settings)) {
            var event = fact.observation();
            if (!subject.equals(event.opponentId())) continue;
            if (latest == null || event.observedTick() >= latest.observation().observedTick()) latest = fact;
        }
        if (latest == null) return Optional.empty();
        var event = latest.observation();
        Source source = switch (latest.origin()) {
            case FIELD -> Source.FIELD;
            case SURVIVOR -> Source.SURVIVOR;
            case ACADEMY -> Source.ACADEMY;
        };
        return view(owner, latest, source, event.sense(), event.observedTick(), now, event.confidence(), sample);
    }

    /** The native mind owns all target horizons, supersession and eviction. */
    public static Optional<View> monster(MonsterMind owner, UUID viewer, UUID subject, long now,
                                         IntelligenceSettings settings, Optional<Sample> sample) {
        if (!eligible(owner.id(), viewer, subject, owner.clock(), now)) return Optional.empty();
        return owner.target(subject, now, settings).flatMap(target -> view(owner, target,
                target.sense() == Sense.ALLY_REPORT ? Source.ALLY_REPORT : Source.DIRECT,
                target.sense(), target.observedTick(), now, target.confidence(), sample));
    }

    private static boolean eligible(UUID owner, UUID viewer, UUID subject, long clock, long now) {
        return owner.equals(viewer) && subject != null && !owner.equals(subject) && now >= clock;
    }

    private static Optional<View> view(Object owner, Object witness, Source source, Sense sense, long tick, long now,
                                       double confidence, Optional<Sample> sample) {
        // Match the exact object held by the current owner. A copied observation,
        // reload, superseding sighting or received report cannot reuse its sample.
        if (sample.isPresent()) {
            var fact = sample.get();
            if (fact.owner != owner || fact.witness != witness) return Optional.empty();
            return Optional.of(new View(source, sense, tick, now - tick,
                    Math.min(confidence, fact.confidence), fact.estimate, fact.demonstrated));
        }
        return Optional.of(new View(source, sense, tick, now - tick,
                confidence, ComparativePower.unknown(), Set.of()));
    }
}
