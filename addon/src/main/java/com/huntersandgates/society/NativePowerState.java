package com.huntersandgates.society;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Immutable family and cast deadlines belonging to the character, not its current entity. */
public record NativePowerState(UUID hunterId, String familyId, long globalReadyAt,
                               Map<String, Long> readyAt) {
    public static final int MAX_COOLDOWNS = 64;
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]{0,79}");

    public NativePowerState {
        Objects.requireNonNull(hunterId, "hunterId");
        requireId(familyId);
        if (globalReadyAt < 0 || readyAt == null || readyAt.size() > MAX_COOLDOWNS) {
            throw new IllegalArgumentException("Invalid native power deadlines");
        }
        var copy = new LinkedHashMap<String, Long>();
        readyAt.forEach((id, until) -> {
            requireId(id);
            if (until == null || until < 0) throw new IllegalArgumentException("Invalid ability deadline");
            copy.put(id, until);
        });
        readyAt = Map.copyOf(copy);
    }

    public boolean ready(String abilityId, long now) {
        requireId(abilityId);
        return now >= 0 && now < Long.MAX_VALUE && now >= globalReadyAt && now >= readyAt.getOrDefault(abilityId, 0L)
                && (readyAt.containsKey(abilityId) || readyAt.size() < MAX_COOLDOWNS
                    || readyAt.values().stream().anyMatch(until -> until <= now));
    }

    /** Keep only outstanding deadlines, so disabled/renamed abilities cannot grow the save forever. */
    public NativePowerState afterCast(String abilityId, long now, int cooldown, int globalDelay) {
        if (now < 0 || cooldown < 0 || globalDelay < 0 || !ready(abilityId, now)) {
            throw new IllegalArgumentException("Cast is not ready");
        }
        var deadlines = new LinkedHashMap<String, Long>();
        readyAt.forEach((id, until) -> { if (until > now) deadlines.put(id, until); });
        deadlines.put(abilityId, saturatedAdd(now, cooldown));
        return new NativePowerState(hunterId, familyId, saturatedAdd(now, globalDelay), deadlines);
    }

    private static long saturatedAdd(long time, int duration) {
        return time > Long.MAX_VALUE - duration ? Long.MAX_VALUE : time + duration;
    }

    private static void requireId(String id) {
        if (id == null || !ID.matcher(id).matches()) throw new IllegalArgumentException("Invalid power identifier");
    }
}
