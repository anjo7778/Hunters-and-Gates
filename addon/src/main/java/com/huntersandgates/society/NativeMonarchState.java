package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Earned candidacy in the existing native character. Contains no XP, stats or combat entitlements. */
public record NativeMonarchState(UUID hunterId, String monarchId, Stage stage,
                                 long trainingCheckpoint, long raidCheckpoint, long winCheckpoint,
                                 int trainingEarned, int raidsEarned, int winsEarned, long revision,
                                 List<Retainer> retainers, List<Waypoint> waypoints, NativeShadowArmy army) {
    public enum Stage { CANDIDATE, TRIAL_COMPLETE, SOVEREIGN }
    public enum RetainerKind { GUARD, ARCHER, SPECTER, BEAST }
    public static final int MAX_RETAINERS = NativeShadowArmy.MAX_RETAINERS, MAX_WAYPOINTS = 4;
    public static final int LEGACY_MAX_RETAINERS = 6;
    /** Provenance of an earned NPC retainer, never a native player Shadow storage record or an entity save. */
    public record Retainer(UUID id, String sourceType, String name, RetainerKind kind, long earnedTick) {
        public Retainer {
            Objects.requireNonNull(id); Objects.requireNonNull(kind);
            if (id.equals(new UUID(0, 0)) || !resourceId(sourceType) || name == null || name.isBlank()
                    || name.length() > 64 || name.chars().anyMatch(c -> Character.isISOControl(c) || c == 167)
                    || earnedTick < 0) throw new IllegalArgumentException("Invalid earned retainer");
        }
    }
    /** A bounded, inert owned location; loaded-world, collision and paid-route admission remain runtime checks. */
    public record Waypoint(int slot, String dimension, double x, double y, double z, long recordedTick) {
        public Waypoint {
            if (slot < 0 || slot >= MAX_WAYPOINTS || !resourceId(dimension)
                    || !coordinate(x) || !coordinate(y) || !coordinate(z) || recordedTick < 0)
                throw new IllegalArgumentException("Invalid owned Monarch waypoint");
        }
    }
    // Provisional career trial: each item is an actual settled native activity.
    public static final int REQUIRED_TRAINING = 12, REQUIRED_RAIDS = 6, REQUIRED_WINS = 5;

    public NativeMonarchState {
        Objects.requireNonNull(hunterId); Objects.requireNonNull(stage); Objects.requireNonNull(army);
        retainers = List.copyOf(retainers); waypoints = List.copyOf(waypoints);
        if (hunterId.equals(new UUID(0, 0)) || monarchId == null || !monarchId.matches("[a-z][a-z0-9_]{0,79}")
                || trainingCheckpoint < 0 || raidCheckpoint < 0 || winCheckpoint < 0 || winCheckpoint > raidCheckpoint
                || trainingEarned < 0 || trainingEarned > REQUIRED_TRAINING
                || raidsEarned < 0 || raidsEarned > REQUIRED_RAIDS
                || winsEarned < 0 || winsEarned > REQUIRED_WINS || winsEarned > raidsEarned || revision < 0
                || stage != Stage.CANDIDATE && (trainingEarned < REQUIRED_TRAINING
                    || raidsEarned < REQUIRED_RAIDS || winsEarned < REQUIRED_WINS))
            throw new IllegalArgumentException("Invalid native Monarch candidacy");
        if (retainers.size() > MAX_RETAINERS || waypoints.size() > MAX_WAYPOINTS
                || !retainers.isEmpty() && !monarchId.equals("shadow")
                || !army.equals(NativeShadowArmy.EMPTY) && (!monarchId.equals("shadow") || stage != Stage.SOVEREIGN)
                || retainers.size() > army.rosterCapacity()
                || !waypoints.isEmpty() && (!monarchId.equals("void") || stage != Stage.SOVEREIGN))
            throw new IllegalArgumentException("Invalid owned Monarch records");
        var retainerIds = new HashSet<UUID>();
        for (var retainer : retainers) if (retainer.id().equals(hunterId) || !retainerIds.add(retainer.id()))
            throw new IllegalArgumentException("Duplicate or invalid retainer owner");
        if (army.general() != null && !retainerIds.contains(army.general()))
            throw new IllegalArgumentException("Foreign Shadow general");
        for (var battle : army.battles()) if (!retainerIds.contains(battle.retainer()) || battle.target().equals(hunterId))
            throw new IllegalArgumentException("Foreign Shadow service history");
        for (var recovery : army.recovery()) if (!retainerIds.contains(recovery.retainer()))
            throw new IllegalArgumentException("Foreign Shadow recovery record");
        var slots = new HashSet<Integer>();
        for (var waypoint : waypoints) if (!slots.add(waypoint.slot()))
            throw new IllegalArgumentException("Duplicate Monarch waypoint slot");
    }

    /** Schema-two compatibility: provenance and routes retain their values without new development. */
    public NativeMonarchState(UUID hunterId, String monarchId, Stage stage,
                              long trainingCheckpoint, long raidCheckpoint, long winCheckpoint,
                              int trainingEarned, int raidsEarned, int winsEarned, long revision,
                              List<Retainer> retainers, List<Waypoint> waypoints) {
        this(hunterId, monarchId, stage, trainingCheckpoint, raidCheckpoint, winCheckpoint,
                trainingEarned, raidsEarned, winsEarned, revision, retainers, waypoints, NativeShadowArmy.EMPTY);
    }

    /** Schema-one compatibility: existing earned identity and checkpoints remain intact. */
    public NativeMonarchState(UUID hunterId, String monarchId, Stage stage,
                              long trainingCheckpoint, long raidCheckpoint, long winCheckpoint,
                              int trainingEarned, int raidsEarned, int winsEarned, long revision) {
        this(hunterId, monarchId, stage, trainingCheckpoint, raidCheckpoint, winCheckpoint,
                trainingEarned, raidsEarned, winsEarned, revision, List.of(), List.of());
    }

    public static NativeMonarchState candidate(UUID hunter, String monarch, long training, long raids, long wins) {
        return new NativeMonarchState(hunter, monarch, Stage.CANDIDATE, training, raids, wins, 0, 0, 0, 0);
    }

    /** Prior history is checkpointed at enrollment; duplicate/rolled-back native counters never award twice. */
    public NativeMonarchState observe(long training, long raids, long wins) {
        if (training < trainingCheckpoint || raids < raidCheckpoint || wins < winCheckpoint || wins > raids)
            throw new IllegalArgumentException("Native Monarch activity counters moved backwards");
        if (training == trainingCheckpoint && raids == raidCheckpoint && wins == winCheckpoint) return this;
        if (revision == Long.MAX_VALUE) return this;
        long newRaids = raids - raidCheckpoint;
        // A delayed win without a newly settled raid cannot be credited again.
        int nextTraining = add(trainingEarned, training - trainingCheckpoint, REQUIRED_TRAINING);
        int nextRaids = add(raidsEarned, newRaids, REQUIRED_RAIDS);
        int nextWins = add(winsEarned, Math.min(wins - winCheckpoint, newRaids), REQUIRED_WINS);
        Stage next = stage == Stage.SOVEREIGN ? stage : nextTraining == REQUIRED_TRAINING
                && nextRaids == REQUIRED_RAIDS && nextWins == REQUIRED_WINS ? Stage.TRIAL_COMPLETE : Stage.CANDIDATE;
        return new NativeMonarchState(hunterId, monarchId, next, training, raids, wins,
                nextTraining, nextRaids, nextWins, revision + 1, retainers, waypoints, army);
    }

    /** Discard activity earned while progression is paused; retain every previously earned trial outcome. */
    public NativeMonarchState checkpoint(long training, long raids, long wins) {
        if (training < trainingCheckpoint || raids < raidCheckpoint || wins < winCheckpoint || wins > raids)
            throw new IllegalArgumentException("Native Monarch activity counters moved backwards");
        if (training == trainingCheckpoint && raids == raidCheckpoint && wins == winCheckpoint || revision == Long.MAX_VALUE) return this;
        return new NativeMonarchState(hunterId, monarchId, stage, training, raids, wins,
                trainingEarned, raidsEarned, winsEarned, revision + 1, retainers, waypoints, army);
    }

    /** Called only after a real supported kit and native world claim have committed. */
    NativeMonarchState ascend() {
        if (stage == Stage.SOVEREIGN) return this;
        if (stage != Stage.TRIAL_COMPLETE || revision == Long.MAX_VALUE)
            throw new IllegalStateException("A completed career trial is required");
        return new NativeMonarchState(hunterId, monarchId, Stage.SOVEREIGN, trainingCheckpoint, raidCheckpoint,
                winCheckpoint, trainingEarned, raidsEarned, winsEarned, revision + 1, retainers, waypoints, army);
    }

    NativeMonarchState withRetainer(Retainer retainer) {
        Objects.requireNonNull(retainer);
        if (!monarchId.equals("shadow")) throw new IllegalStateException("Only Shadow records extracted retainers");
        if (revision == Long.MAX_VALUE || retainers.size() >= army.rosterCapacity()
                || retainers.stream().anyMatch(r -> r.id().equals(retainer.id()))) return this;
        var next = new ArrayList<>(retainers); next.add(retainer);
        return new NativeMonarchState(hunterId, monarchId, stage, trainingCheckpoint, raidCheckpoint,
                winCheckpoint, trainingEarned, raidsEarned, winsEarned, revision + 1, next, waypoints, army);
    }

    NativeMonarchState withWaypoints(List<Waypoint> next) {
        if (!monarchId.equals("void") || stage != Stage.SOVEREIGN)
            throw new IllegalStateException("Only an earned Void sovereign records routes");
        if (next == null || next.size() > MAX_WAYPOINTS) throw new IllegalArgumentException("Too many Monarch waypoints");
        next = next.stream().sorted(Comparator.comparingInt(Waypoint::slot)).toList();
        if (revision == Long.MAX_VALUE || waypoints.equals(next)) return this;
        return new NativeMonarchState(hunterId, monarchId, stage, trainingCheckpoint, raidCheckpoint,
                winCheckpoint, trainingEarned, raidsEarned, winsEarned, revision + 1, retainers, next, army);
    }

    NativeMonarchState withArmy(NativeShadowArmy next) {
        Objects.requireNonNull(next);
        if (!monarchId.equals("shadow") || stage != Stage.SOVEREIGN)
            throw new IllegalStateException("Only a Shadow sovereign commands earned retainers");
        if (revision == Long.MAX_VALUE || army.equals(next)) return this;
        return new NativeMonarchState(hunterId, monarchId, stage, trainingCheckpoint, raidCheckpoint,
                winCheckpoint, trainingEarned, raidsEarned, winsEarned, revision + 1, retainers, waypoints, next);
    }

    private static boolean resourceId(String value) {
        return value != null && value.length() <= 128 && value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");
    }
    private static boolean coordinate(double value) { return Double.isFinite(value) && Math.abs(value) <= 30_000_000; }

    private static int add(int prior, long amount, int maximum) {
        return prior + (int) Math.min(maximum - prior, amount);
    }

    /** Stable rarity test; visiting, saving and repeated observation do not create extra draws. */
    public static boolean selected(long seed, UUID hunter, int chancePerMillion) {
        Objects.requireNonNull(hunter);
        if (chancePerMillion < 0 || chancePerMillion > 1_000_000) throw new IllegalArgumentException("Invalid rarity");
        long value = seed ^ hunter.getMostSignificantBits() ^ Long.rotateLeft(hunter.getLeastSignificantBits(), 23);
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        value ^= value >>> 31;
        return Long.remainderUnsigned(value, 1_000_000) < chancePerMillion;
    }
}
