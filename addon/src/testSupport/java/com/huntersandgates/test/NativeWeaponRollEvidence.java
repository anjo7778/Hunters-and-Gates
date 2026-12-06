package com.huntersandgates.test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

/**
 * Bounded copies of original native roll returns, with no live owner or world.
 * The independent oracle checks the pinned owner's seed formula; it never
 * supplies a native return or chooses an execution input. Damage, health,
 * equipment, custody and the observation deadline remain native-fixture checks.
 */
public final class NativeWeaponRollEvidence {
    public static final int MAX_ROWS = 128;
    public static final int MAX_SKILL_BYTES = 64;
    private final List<Row> rows = new ArrayList<>(MAX_ROWS);
    private int attempts, hits, faults, omitted;
    private String firstFault = "";

    /** A callback is counted even when its details cannot be retained. */
    public void record(long tick, UUID actor, UUID target, String skill,
                       double accuracy, boolean returnedHit, double distance) {
        if (attempts == Integer.MAX_VALUE) {
            fault("attempt_counter_overflow");
            omit();
            return;
        }
        attempts++;
        if (returnedHit) hits++;
        if (rows.size() == MAX_ROWS) {
            omit();
            return;
        }
        // Do not retain an unbounded string or substitute a truncated skill
        // whose hash would no longer identify the original native roll.
        if (skill != null && (skill.length() > MAX_SKILL_BYTES
                || skill.getBytes(StandardCharsets.UTF_8).length > MAX_SKILL_BYTES)) {
            fault("skill_name_over_limit");
            omit();
            return;
        }
        rows.add(new Row(tick, actor, target, skill, accuracy, returnedHit, distance));
    }

    /** A sampling failure permanently prevents later snapshots from qualifying. */
    public void fault(String scope) {
        if (faults < Integer.MAX_VALUE) faults++;
        if (firstFault.isEmpty()) {
            String value = scope == null || scope.isBlank() ? "unspecified" : scope;
            firstFault = value.substring(0, Math.min(80, value.length()));
        }
    }

    private void omit() {
        if (omitted < Integer.MAX_VALUE) omitted++;
        else fault("omitted_counter_overflow");
    }

    public Snapshot snapshot() {
        return new Snapshot(attempts, hits, faults, omitted, rows, firstFault);
    }

    public record Row(long tick, UUID actor, UUID target, String skill,
                      double accuracy, boolean returnedHit, double distance) {}

    public enum Verdict { INVALID, NO_ATTEMPTS, MISSES_ONLY, HIT_OBSERVED }

    /** The list is copied, and its records contain only immutable values. */
    public record Snapshot(int attempts, int hits, int faults, int omitted,
                           List<Row> rows, String firstFault) {
        public Snapshot {
            rows = List.copyOf(rows);
            firstFault = Objects.requireNonNull(firstFault);
        }

        /**
         * Validate complete evidence in [startInclusive, endExclusive).
         * Calls on the same native tick are allowed; decreasing ticks are not.
         * The caller must use the current snapshot at the observation boundary,
         * not an earlier snapshot taken before a later callback or fault.
         */
        public Assessment assess(UUID actor, UUID target, long startInclusive, long endExclusive) {
            var errors = new LinkedHashSet<String>();
            if (startInclusive < 0 || endExclusive <= startInclusive) errors.add("invalid_window");
            if (actor == null) errors.add("missing_actor");
            if (target == null) errors.add("missing_target");
            if (attempts < 0 || hits < 0 || faults < 0 || omitted < 0 || hits > attempts
                    || omitted > attempts) errors.add("invalid_counts");
            if (faults != 0 || !firstFault.isEmpty()) errors.add("observer_fault");
            if (omitted != 0) errors.add("omitted_rows");
            if (rows.size() > MAX_ROWS) errors.add("row_limit_exceeded");
            if ((long) rows.size() + omitted != attempts) errors.add("attempt_count_mismatch");

            int observedHits = 0;
            long previousTick = Long.MIN_VALUE;
            for (var row : rows) {
                if (row.returnedHit()) observedHits++;
                if (row.tick() < startInclusive || row.tick() >= endExclusive) errors.add("row_outside_window");
                if (row.tick() < previousTick) errors.add("row_order");
                previousTick = row.tick();
                if (row.actor() == null || !row.actor().equals(actor)) errors.add("actor_mismatch");
                if (row.target() == null || !row.target().equals(target)) errors.add("target_mismatch");
                boolean skillValid = row.skill() != null && !row.skill().isBlank()
                        && row.skill().length() <= MAX_SKILL_BYTES
                        && row.skill().getBytes(StandardCharsets.UTF_8).length <= MAX_SKILL_BYTES;
                boolean accuracyValid = Double.isFinite(row.accuracy())
                        && row.accuracy() > 0 && row.accuracy() < 1;
                if (!skillValid) errors.add("invalid_skill");
                if (!accuracyValid) errors.add("invalid_accuracy");
                if (!Double.isFinite(row.distance()) || row.distance() < 0) errors.add("invalid_distance");
                if (row.actor() != null && row.target() != null && skillValid && accuracyValid) {
                    // Java long wrapping is deliberate: this is the original
                    // pinned native formula, including String.hashCode's sign.
                    long seed = (row.tick() * 31L) ^ row.actor().getLeastSignificantBits()
                            ^ row.target().getMostSignificantBits() ^ (long) row.skill().hashCode();
                    boolean expected = new Random(seed).nextDouble() <= row.accuracy();
                    if (row.returnedHit() != expected) errors.add("native_return_mismatch");
                }
            }
            if (observedHits != hits) errors.add("hit_count_mismatch");
            if (!errors.isEmpty()) return new Assessment(Verdict.INVALID, List.copyOf(errors));
            if (attempts == 0) return new Assessment(Verdict.NO_ATTEMPTS, List.of("no_attempts"));
            return new Assessment(hits == 0 ? Verdict.MISSES_ONLY : Verdict.HIT_OBSERVED, List.of());
        }
    }

    public static final class Assessment {
        private final Verdict verdict;
        private final List<String> errors;

        private Assessment(Verdict verdict, List<String> errors) {
            this.verdict = verdict;
            this.errors = List.copyOf(errors);
        }

        public Verdict verdict() { return verdict; }
        public List<String> errors() { return errors; }
        public boolean valid() {
            return errors.isEmpty() && (verdict == Verdict.MISSES_ONLY || verdict == Verdict.HIT_OBSERVED);
        }

        /**
         * Aggregate consistency only. The fixture must obtain these events
         * from its original exact-source, paid-item native damage listener and
         * separately prove health, attribution, modifier and custody invariants.
         */
        public List<String> damageErrors(int acceptedNativeDamageEvents) {
            if (!valid()) return List.of("roll_evidence_not_valid");
            if (acceptedNativeDamageEvents < 0) return List.of("invalid_damage_count");
            if (verdict == Verdict.MISSES_ONLY && acceptedNativeDamageEvents != 0)
                return List.of("damage_without_successful_roll");
            if (verdict == Verdict.HIT_OBSERVED && acceptedNativeDamageEvents == 0)
                return List.of("successful_roll_without_accepted_damage");
            return List.of();
        }
    }
}
