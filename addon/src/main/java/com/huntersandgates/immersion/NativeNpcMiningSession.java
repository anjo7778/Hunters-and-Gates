package com.huntersandgates.immersion;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Permission for one freshly paid original claim; no resources, elapsed work or XP are owned here. */
public record NativeNpcMiningSession(UUID id, UUID gate, UUID guild, UUID guildOwner, UUID team,
        List<UUID> crew, long claimTick, long admittedTick, long startCycle, long policyRevision, End end) {
    public static final int MAX_CREW = 64;
    public enum End { NONE, NATIVE_COMPLETION, POLICY_CHANGED, IDENTITY_CHANGED, UNAVAILABLE, RIGHTS_CHANGED, CLOCK_CHANGED }

    public NativeNpcMiningSession {
        Objects.requireNonNull(id); Objects.requireNonNull(gate); Objects.requireNonNull(guild);
        Objects.requireNonNull(guildOwner); Objects.requireNonNull(team); Objects.requireNonNull(end);
        crew = List.copyOf(crew);
        if (crew.isEmpty() || crew.size() > MAX_CREW || new HashSet<>(crew).size() != crew.size()
                || claimTick < 0 || admittedTick != claimTick || startCycle < 0 || policyRevision < 1)
            throw new IllegalArgumentException("Invalid original NPC mining admission");
    }

    public boolean active() { return end == End.NONE; }

    public NativeNpcMiningSession closed(End reason) {
        if (reason == null || reason == End.NONE) throw new IllegalArgumentException("Missing mining closure reason");
        return active() ? new NativeNpcMiningSession(id, gate, guild, guildOwner, team, crew,
                claimTick, admittedTick, startCycle, policyRevision, reason) : this;
    }
}
