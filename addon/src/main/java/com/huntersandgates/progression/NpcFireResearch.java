package com.huntersandgates.progression;

import com.huntersandgates.policy.PowerMastery;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** One authored discovery certificate inside the original family portfolio. No XP or resource balance. */
public final class NpcFireResearch {
    public static final String CERTIFICATE = "fire_research_forked_pillar_v1";
    public static final String MARK = "fire_kindled_mark", PILLAR = "fire_flame_pillar", VARIANT = "fire_forked_pillar";
    public static final int SAMPLES = 3, MIN_INTERVAL = 200, MARK_TICKS = 140, FIELD_TICKS = 92;
    private static final Set<String> PREREQUISITES = Set.of("fire_intermediate", "fire_advanced");
    private static final MasteryChallenge RECIPE = new MasteryChallenge(CERTIFICATE, PowerMastery.ADVANCED,
            Set.of(MasteryEvidence.Kind.COMBINATION), Set.of(PILLAR), SAMPLES, SAMPLES, SAMPLES,
            MIN_INTERVAL, 1, false, Set.of(MasteryEvidence.Tactic.COMBINATION));

    private NpcFireResearch() {}

    /** Actual values surrounding the original post-mitigation HP write, not a requested damage amount. */
    public record Health(float before, float after) {
        public Health {
            if (!Float.isFinite(before) || !Float.isFinite(after) || after < 1 || before - after < 1)
                throw new IllegalArgumentException("A research target must survive an actual useful native HP loss");
        }
        public float loss() { return before - after; }
    }

    /** Pure description only. The native adapter must authenticate both positive payments and the original mark removal. */
    public record Sample(UUID hunter, UUID instance, String encounter, UUID primary, UUID secondary,
                         UUID markCast, UUID fieldCast, long markTick, long fieldTick, long tick,
                         int markPaid, int fieldPaid, Health primaryHealth, Health secondaryHealth) {
        public Sample {
            Objects.requireNonNull(hunter); Objects.requireNonNull(instance); Objects.requireNonNull(primary);
            Objects.requireNonNull(secondary); Objects.requireNonNull(markCast); Objects.requireNonNull(fieldCast);
            Objects.requireNonNull(primaryHealth); Objects.requireNonNull(secondaryHealth);
            if (encounter == null || !encounter.matches("[a-zA-Z0-9_.:/-]{1,128}")
                    || primary.equals(secondary) || markCast.equals(fieldCast)
                    || markTick < 0 || fieldTick <= markTick || tick < fieldTick
                    || tick - markTick >= MARK_TICKS || tick - fieldTick > FIELD_TICKS
                    || markPaid < 1 || markPaid > 100 || fieldPaid < 1 || fieldPaid > 100)
                throw new IllegalArgumentException("Invalid paid original Fire experiment");
        }
        public UUID encounterIdentity() {
            return id("encounter/" + instance + "/" + encounter);
        }
        public UUID eventIdentity() {
            return id("sample/" + hunter + "/" + instance + "/" + encounter + "/"
                    + markCast + "/" + fieldCast + "/" + primary + "/" + secondary);
        }
        MasteryEvidence evidence() {
            // Magnitude is one completed experiment; actual HP amounts remain the authenticated Health records.
            return new MasteryEvidence(eventIdentity(), encounterIdentity(), secondary, PILLAR,
                    MasteryEvidence.Kind.COMBINATION, tick, 1, true, false, false,
                    Set.of(MasteryEvidence.Tactic.COMBINATION));
        }
    }

    private static UUID id(String value) {
        return UUID.nameUUIDFromBytes(("huntersgates:fire_research_v1/" + value).getBytes(StandardCharsets.UTF_8));
    }

    /** A grandfathered native stage or a legacy learned-skill string is not an earned research prerequisite. */
    public static boolean eligible(FamilyProgress progress) {
        return progress != null && progress.earned().ordinal() >= PowerMastery.ADVANCED.ordinal()
                && progress.completed().containsAll(PREREQUISITES);
    }

    public static boolean healthy(FamilyProgress progress) {
        if (progress == null) return false;
        var evidence = progress.evidence().get(CERTIFICATE);
        if (evidence == null) return true;
        if (progress.completed().contains(CERTIFICATE) || evidence.outcomes() < 1 || evidence.outcomes() >= SAMPLES
                || evidence.targets().size() != evidence.outcomes() || evidence.encounters().size() != evidence.outcomes()) return false;
        var targets = new HashSet<UUID>(); var encounters = new HashSet<UUID>();
        try {
            for (String pair : evidence.pairs()) {
                String[] parts = pair.split(":", -1);
                if (parts.length != 2 || !encounters.add(UUID.fromString(parts[0])) || !targets.add(UUID.fromString(parts[1]))) return false;
            }
        } catch (IllegalArgumentException malformed) { return false; }
        return targets.equals(evidence.targets()) && encounters.equals(evidence.encounters());
    }

    public static boolean certified(FamilyProgress progress) {
        return eligible(progress) && healthy(progress) && progress.completed().contains(CERTIFICATE);
    }

    public static int samples(FamilyProgress progress) {
        if (!healthy(progress)) return -1;
        if (certified(progress)) return SAMPLES;
        var evidence = progress.evidence().get(CERTIFICATE);
        return evidence == null ? 0 : evidence.outcomes();
    }

    /** The research transition cannot advance ordinary mastery or consume its same-tick observation slot. */
    public static FamilyProgress observe(FamilyProgress previous, Sample sample) {
        Objects.requireNonNull(sample);
        if (!eligible(previous) || !healthy(previous) || certified(previous)) return previous;
        var old = previous.evidence().getOrDefault(CERTIFICATE, ChallengeProgress.EMPTY);
        if (old.encounters().contains(sample.encounterIdentity()) || old.targets().contains(sample.secondary())) return previous;
        var next = old.observe(RECIPE, sample.evidence());
        if (next == old) return previous;
        var completed = new HashSet<>(previous.completed()); var evidence = new LinkedHashMap<>(previous.evidence());
        if (next.complete(RECIPE)) {
            if (completed.size() >= 128) return previous;
            completed.add(CERTIFICATE); evidence.remove(CERTIFICATE);
        } else {
            if (!evidence.containsKey(CERTIFICATE) && evidence.size() >= 64) return previous;
            evidence.put(CERTIFICATE, next);
        }
        return new FamilyProgress(previous.earned(), completed, evidence, previous.legacyAbilities(), previous.lastOutcomeTick());
    }
}
