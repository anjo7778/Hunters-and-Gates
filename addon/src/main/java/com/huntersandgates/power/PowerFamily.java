package com.huntersandgates.power;

import java.util.Optional;

/** Stable identifiers for the additional awakening families, independent of native hunter class. */
public enum PowerFamily {
    SANS("sans", "Sans"),
    LIGHTNING("lightning", "Lightning"),
    SPIRIT_ARSENAL("spirit_arsenal", "Spirit Arsenal"),
    KINETIC("kinetic", "Kinetic Absorption");

    private final String id;
    private final String displayName;

    PowerFamily(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** Unknown saved identifiers are not silently converted into another family. */
    public static Optional<PowerFamily> fromId(String id) {
        for (PowerFamily family : values()) {
            if (family.id.equals(id)) {
                return Optional.of(family);
            }
        }
        return Optional.empty();
    }
}
