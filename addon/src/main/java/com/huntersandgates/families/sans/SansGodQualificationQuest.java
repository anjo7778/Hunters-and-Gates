package com.huntersandgates.families.sans;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import java.util.*;
import static com.huntersandgates.progression.MasteryEvidence.Kind.*;
import static com.huntersandgates.progression.MasteryEvidence.Tactic.*;

/**
 * The separately started, post-Authority God-qualification quest. This journal
 * contains new observed combat evidence, never a rank, job, stat or XP balance.
 * Its serialized value is owned by the existing world-power transaction owner.
 */
public record SansGodQualificationQuest(UUID owner, UUID attempt, long startedAt,
        long claimedAt, Map<String, ChallengeProgress> evidence) {
    public static final int MAX_ENCODED_LENGTH = 16_384;
    public record Goal(String label, MasteryChallenge challenge) {}

    private static MasteryChallenge challenge(String id, Set<MasteryEvidence.Kind> kinds,
            Set<String> abilities, int outcomes, Set<MasteryEvidence.Tactic> tactics) {
        return new MasteryChallenge(id, PowerMastery.TRANSCENDENT, kinds, abilities,
                outcomes, 1, outcomes, 100, 1, false, tactics);
    }
    private static Goal branch(String id, String label, Set<MasteryEvidence.Kind> kinds,
            Set<String> abilities, Set<MasteryEvidence.Tactic> tactics) {
        return new Goal(label, challenge(id, kinds, abilities, 3, tactics));
    }
    private static Goal weapon(String id, String label, MasteryEvidence.Kind kind,
            Set<MasteryEvidence.Tactic> tactics) {
        return new Goal(label, challenge(id, Set.of(kind), Set.of("sans_osteoforge"), 1, tactics));
    }
    private static final List<Goal> GOALS = List.of(
        branch("sans_god_quest_bone", "Bone: useful hostile damage", Set.of(HIT),
                Set.of("bone_barrage", "sans_bone_lance", "sans_bone_spikes", "sans_bone_wave", "sans_bone_storm"), Set.of(UNDER_PRESSURE)),
        branch("sans_god_quest_blaster", "Blaster / Colossus: useful hostile damage", Set.of(BEAM, SUMMON_ASSIST),
                Set.of("gaster_blaster", "sans_twin_blasters", "sans_blaster_wall", "sans_blaster_formation",
                    "sans_crossfire", "sans_concentrated_judgment", "sans_gaster_colossus"), Set.of(UNDER_PRESSURE)),
        branch("sans_god_quest_soul", "Soul: successful control", Set.of(CONTROL),
                Set.of("sans_blue_soul", "sans_soul_grip", "sans_soul_crush", "sans_soul_immobilization",
                    "sans_gravity_reversal", "sans_soul_slam", "sans_karmic_retribution"), Set.of(UNDER_PRESSURE)),
        branch("sans_god_quest_spatial", "Spatial: useful travel or real evasion", Set.of(TELEPORT, DODGE),
                Set.of("shortcut", "sans_chain_shortcut", "sans_emergency_shortcut", "sans_instinctive_dodge"), Set.of(UNDER_PRESSURE)),
        branch("sans_god_quest_osteoforge", "Osteoforge: paid native weapon hits", Set.of(HIT),
                Set.of("sans_osteoforge"), Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON)),
        branch("sans_god_quest_vitality", "Vitality: actual hostile wounds healed", Set.of(HEAL),
                Set.of("sans_soul_restoration"), Set.of(UNDER_PRESSURE)),
        weapon("sans_god_quest_spear", "Native Spear hit", HIT, Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON, OSTEOFORGE_SPEAR)),
        weapon("sans_god_quest_staff", "Native Staff hit", HIT, Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON, OSTEOFORGE_STAFF)),
        weapon("sans_god_quest_eclipse", "Native Eclipse hit", HIT, Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON, OSTEOFORGE_ECLIPSE)),
        weapon("sans_god_quest_defense", "Native weapon defense", GUARD, Set.of(UNDER_PRESSURE, PAID_NATIVE_WEAPON))
    );
    private static final Map<String, Goal> BY_ID;
    static {
        var goals = new LinkedHashMap<String, Goal>();
        for (var goal : GOALS) if (goals.put(goal.challenge().id(), goal) != null)
            throw new IllegalStateException("Duplicate God quest goal");
        BY_ID = Map.copyOf(goals);
    }

    public SansGodQualificationQuest {
        if (!identity(owner) || evidence == null || evidence.size() > GOALS.size()
                || startedAt < -1 || claimedAt < -1)
            throw new IllegalArgumentException("Invalid God quest journal");
        evidence = Map.copyOf(evidence);
        if (attempt == null) {
            if (startedAt != -1 || claimedAt != -1 || !evidence.isEmpty())
                throw new IllegalArgumentException("Unstarted God quest contains evidence");
        } else {
            if (!identity(attempt) || attempt.equals(owner) || startedAt < 0)
                throw new IllegalArgumentException("Invalid God quest attempt");
            for (var entry : evidence.entrySet()) {
                var goal = BY_ID.get(entry.getKey()); var progress = entry.getValue();
                if (goal == null || progress == null || progress.outcomes() < 1
                        || progress.outcomes() > goal.challenge().outcomes() || progress.lastTick() <= startedAt
                        || progress.encounters().size() != progress.outcomes()
                        || progress.events().stream().anyMatch(id -> !identity(id))
                        || progress.targets().stream().anyMatch(id -> !identity(id))
                        || progress.encounters().stream().anyMatch(id -> !identity(id)))
                    throw new IllegalArgumentException("Invalid God quest goal evidence");
                // Every pair must identify exactly one of the retained encounters
                // and targets. A string with plausible counts is not a receipt.
                var pairEncounters = new HashSet<UUID>(); var pairTargets = new HashSet<UUID>();
                for (var pair : progress.pairs()) {
                    String[] fields = pair.split(":", -1);
                    if (fields.length != 2) throw new IllegalArgumentException("Invalid God quest pair");
                    UUID encounter = uuid(fields[0]), target = uuid(fields[1]);
                    if (!pairEncounters.add(encounter)) throw new IllegalArgumentException("Repeated God quest encounter");
                    pairTargets.add(target);
                }
                if (!pairEncounters.equals(progress.encounters()) || !pairTargets.equals(progress.targets()))
                    throw new IllegalArgumentException("Unbound God quest witness");
            }
            if (claimedAt >= 0 && (claimedAt < lastTick(startedAt, evidence) || !complete(evidence)))
                throw new IllegalArgumentException("Unfinished God quest cannot be claimed");
        }
    }

    public static List<Goal> goals() { return GOALS; }
    public static SansGodQualificationQuest initial(UUID owner) { return new SansGodQualificationQuest(owner, null, -1, -1, Map.of()); }
    public boolean started() { return attempt != null; }
    public boolean claimed() { return claimedAt >= 0; }
    public boolean complete() { return started() && complete(evidence); }
    public long lastTick() { return lastTick(startedAt, evidence); }
    public int completedGoals() { return (int) GOALS.stream().filter(g -> evidence.getOrDefault(g.challenge().id(), ChallengeProgress.EMPTY).complete(g.challenge())).count(); }
    private static long lastTick(long started, Map<String, ChallengeProgress> records) { return records.values().stream().mapToLong(ChallengeProgress::lastTick).max().orElse(started); }
    private static boolean complete(Map<String, ChallengeProgress> records) { return GOALS.stream().allMatch(g -> records.getOrDefault(g.challenge().id(), ChallengeProgress.EMPTY).complete(g.challenge())); }

    public Optional<SansGodQualificationQuest> start(UUID newAttempt, long tick) {
        if (started() || !identity(newAttempt) || newAttempt.equals(owner) || tick < 0) return Optional.empty();
        return Optional.of(new SansGodQualificationQuest(owner, newAttempt, tick, -1, Map.of()));
    }
    public SansGodQualificationQuest observe(MasteryEvidence event) {
        if (!started() || claimed() || event == null || event.temporary() || event.training()
                || event.tick() <= lastTick() || !identity(event.eventId()) || !identity(event.targetId())
                || !identity(event.encounterId()) || !event.tactics().contains(UNDER_PRESSURE)
                || event.targetId().equals(owner) && event.kind() != HEAL
                || evidence.values().stream().anyMatch(p -> p.events().contains(event.eventId()))) return this;
        var records = new LinkedHashMap<>(evidence); boolean changed = false;
        for (var goal : GOALS) {
            var old = records.getOrDefault(goal.challenge().id(), ChallengeProgress.EMPTY);
            // Exactly one credit per branch in a real encounter. This also bounds
            // the complete journal to 22 goal witnesses without truncating proof.
            if (old.encounters().contains(event.encounterId())) continue;
            var next = old.observe(goal.challenge(), event);
            if (next != old) { records.put(goal.challenge().id(), next); changed = true; }
        }
        return changed ? new SansGodQualificationQuest(owner, attempt, startedAt, -1, records) : this;
    }
    public Optional<SansGodQualificationQuest> claim(long tick) {
        if (claimed() || !complete() || tick < lastTick()) return Optional.empty();
        return Optional.of(new SansGodQualificationQuest(owner, attempt, startedAt, tick, evidence));
    }

    /** A bounded canonical value; empty means a genuinely unstarted quest. */
    public String encode() {
        if (!started()) return "";
        var lines = new ArrayList<String>();
        lines.add("1"); lines.add(owner.toString()); lines.add(attempt.toString());
        lines.add(Long.toString(startedAt)); lines.add(Long.toString(claimedAt));
        evidence.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            var p = e.getValue();
            lines.add(e.getKey() + "|" + p.outcomes() + "|" + p.lastTick() + "|" + join(p.events())
                    + "|" + join(p.targets()) + "|" + join(p.encounters()) + "|" + join(p.pairs()));
        });
        String encoded = String.join("\n", lines);
        if (encoded.length() > MAX_ENCODED_LENGTH) throw new IllegalStateException("God quest journal exceeds storage bound");
        return encoded;
    }
    public static Optional<SansGodQualificationQuest> decode(UUID owner, String encoded) {
        if (!identity(owner) || encoded == null || encoded.length() > MAX_ENCODED_LENGTH) return Optional.empty();
        if (encoded.isEmpty()) return Optional.of(initial(owner));
        try {
            String[] lines = encoded.split("\n", -1);
            if (lines.length < 5 || lines.length > 5 + GOALS.size() || !lines[0].equals("1") || !lines[1].equals(owner.toString())) return Optional.empty();
            var records = new LinkedHashMap<String, ChallengeProgress>();
            for (int i = 5; i < lines.length; i++) {
                String[] fields = lines[i].split("\\|", -1);
                if (fields.length != 7 || !BY_ID.containsKey(fields[0])) return Optional.empty();
                var progress = new ChallengeProgress(Integer.parseInt(fields[1]), Long.parseLong(fields[2]),
                        uuids(fields[3]), uuids(fields[4]), uuids(fields[5]), strings(fields[6]));
                if (records.put(fields[0], progress) != null) return Optional.empty();
            }
            var value = new SansGodQualificationQuest(owner, uuid(lines[2]), Long.parseLong(lines[3]), Long.parseLong(lines[4]), records);
            return value.encode().equals(encoded) ? Optional.of(value) : Optional.empty();
        } catch (IllegalArgumentException | IllegalStateException invalid) { return Optional.empty(); }
    }
    /** Additional CAS guard for the world owner: no reset, direct claim or bulk fabricated completion. */
    public static boolean validTransition(UUID owner, String before, String after) {
        var previous = decode(owner, before); var proposed = decode(owner, after);
        if (previous.isEmpty() || proposed.isEmpty() || before.equals(after)) return false;
        var old = previous.get(); var next = proposed.get();
        if (old.claimed()) return false;
        if (!old.started()) return next.started() && !next.claimed() && next.evidence().isEmpty();
        if (!Objects.equals(old.attempt(), next.attempt()) || old.startedAt() != next.startedAt()) return false;
        if (next.claimed()) return old.complete() && old.evidence().equals(next.evidence()) && next.claimedAt() >= old.lastTick();
        if (!next.evidence().keySet().containsAll(old.evidence().keySet()) || next.lastTick() <= old.lastTick()) return false;
        var addedEvents = new HashSet<UUID>(); var updatedGoals = new HashSet<String>();
        for (var entry : next.evidence().entrySet()) {
            var prior = old.evidence().getOrDefault(entry.getKey(), ChallengeProgress.EMPTY); var updated = entry.getValue();
            if (prior.equals(updated)) continue;
            var challenge = BY_ID.get(entry.getKey()).challenge();
            if (prior.complete(challenge) || updated.outcomes() != prior.outcomes() + 1
                    || updated.lastTick() != next.lastTick() || !updated.events().containsAll(prior.events())
                    || !updated.targets().containsAll(prior.targets()) || !updated.encounters().containsAll(prior.encounters())
                    || !updated.pairs().containsAll(prior.pairs())
                    || prior.lastTick() >= 0 && updated.lastTick() - prior.lastTick() < challenge.minimumInterval()) return false;
            var additions = new HashSet<>(updated.events()); additions.removeAll(prior.events());
            if (additions.size() != 1) return false;
            addedEvents.addAll(additions); updatedGoals.add(entry.getKey());
        }
        // A real native weapon hit can advance its broad branch and exactly one
        // active form together. No other outcome spans independent quest goals.
        if (updatedGoals.size() > 1 && (updatedGoals.size() != 2
                || !updatedGoals.contains("sans_god_quest_osteoforge")
                || Collections.disjoint(updatedGoals, Set.of("sans_god_quest_spear", "sans_god_quest_staff", "sans_god_quest_eclipse")))) return false;
        return addedEvents.size() == 1 && old.evidence().values().stream().noneMatch(p -> p.events().containsAll(addedEvents));
    }
    private static String join(Collection<?> values) { return values.stream().map(Object::toString).sorted().collect(java.util.stream.Collectors.joining(",")); }
    private static Set<String> strings(String value) {
        if (value.isEmpty()) return Set.of();
        var values = value.split(",", -1); var result = new HashSet<String>();
        for (var part : values) if (part.isEmpty() || !result.add(part)) throw new IllegalArgumentException("Duplicate God quest value");
        return result;
    }
    private static Set<UUID> uuids(String value) { var result = new HashSet<UUID>(); for (var part : strings(value)) result.add(uuid(part)); return Set.copyOf(result); }
    private static UUID uuid(String value) { UUID id = UUID.fromString(value); if (!identity(id) || !id.toString().equals(value)) throw new IllegalArgumentException("Noncanonical God quest identity"); return id; }
    private static boolean identity(UUID id) { return id != null && (id.getMostSignificantBits() != 0 || id.getLeastSignificantBits() != 0); }
}
