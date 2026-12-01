package com.huntersandgates.policy;

import java.util.Objects;
import java.util.UUID;

/** Stable, typed ownership keys: a managed hunter is never keyed by its replaceable presence. */
public record PowerHolder(Kind kind, UUID id) {
    public enum Kind { PLAYER, NATIVE_HUNTER, ENTITY_HUNTER }

    public PowerHolder { Objects.requireNonNull(kind); Objects.requireNonNull(id); }
    public static PowerHolder player(UUID id) { return new PowerHolder(Kind.PLAYER, id); }
    public static PowerHolder nativeHunter(UUID id) { return new PowerHolder(Kind.NATIVE_HUNTER, id); }
    public static PowerHolder entityHunter(UUID id) { return new PowerHolder(Kind.ENTITY_HUNTER, id); }
    public boolean npc() { return kind != Kind.PLAYER; }
    public String key() { return kind.name() + ":" + id; }

    public static PowerHolder parse(String key) {
        int separator = key.indexOf(':');
        if (separator < 1) throw new IllegalArgumentException("Invalid power holder");
        var id = UUID.fromString(key.substring(separator + 1));
        if (!id.toString().equals(key.substring(separator + 1))) throw new IllegalArgumentException("Invalid holder UUID");
        return new PowerHolder(Kind.valueOf(key.substring(0, separator)), id);
    }
}
