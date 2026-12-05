package com.huntersandgates.story.voice;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Persist snapshot() in the owning NPC save domain. Missing profiles never reroll identities. */
public final class VoiceAssignments {
    public static final int MAX_ASSIGNMENTS = 65_536;
    private final Map<UUID, String> assignments = new LinkedHashMap<>();

    public Optional<String> find(UUID npc) { return Optional.ofNullable(assignments.get(npc)); }

    public String assign(UUID npc, long worldSeed, Collection<String> eligibleProfiles) {
        Objects.requireNonNull(npc, "npc");
        var existing = assignments.get(npc);
        if (existing != null) return existing;
        if (assignments.size() >= MAX_ASSIGNMENTS) throw new IllegalStateException("Voice assignment capacity reached");
        if (eligibleProfiles.isEmpty() || eligibleProfiles.size() > 256)
            throw new IllegalArgumentException("Invalid candidate voices");
        var candidates = eligibleProfiles.stream().map(VoiceProfile::identifier).distinct().sorted().toList();
        byte[] seed = ByteBuffer.allocate(24).putLong(worldSeed).putLong(npc.getMostSignificantBits())
                .putLong(npc.getLeastSignificantBits()).array();
        long index = Integer.toUnsignedLong(ByteBuffer.wrap(sha256(seed)).getInt());
        var selected = candidates.get((int) (index % candidates.size()));
        assignments.put(npc, selected);
        return selected;
    }

    public Map<UUID, String> snapshot() { return Map.copyOf(assignments); }

    public static VoiceAssignments restore(Map<UUID, String> snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.size() > MAX_ASSIGNMENTS) throw new IllegalArgumentException("Oversized voice assignments");
        var result = new VoiceAssignments();
        snapshot.forEach((id, profile) -> result.assignments.put(Objects.requireNonNull(id), VoiceProfile.identifier(profile)));
        return result;
    }

    static byte[] sha256(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
