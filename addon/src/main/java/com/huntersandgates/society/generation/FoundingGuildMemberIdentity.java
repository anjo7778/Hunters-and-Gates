package com.huntersandgates.society.generation;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/** Stable, disjoint founding guild member UUIDs assigned before native team construction. */
public final class FoundingGuildMemberIdentity {
    public static final int MAX_ROSTER = 50;
    private FoundingGuildMemberIdentity() {}

    public static UUID id(SocietyGenerationPlan plan, String definitionId, int ordinarySlot) {
        Objects.requireNonNull(plan);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL || definitionId == null || definitionId.isBlank()
                || definitionId.length() > 256 || ordinarySlot < 0 || ordinarySlot >= MAX_ROSTER - 1)
            throw new IllegalArgumentException("Invalid original guild founding slot");
        String key = "huntersgates:founding-guild-member:v" + plan.version() + ":" + plan.seed()
                + ":" + definitionId.length() + ":" + definitionId + ":" + ordinarySlot;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
}
