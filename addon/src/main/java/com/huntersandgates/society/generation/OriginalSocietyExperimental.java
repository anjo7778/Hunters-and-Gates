package com.huntersandgates.society.generation;

/** Explicit development-only gate; an unfinished original bootstrap never becomes a released default. */
public final class OriginalSocietyExperimental {
    public static final String PROPERTY = "huntersgates.test.originalSociety";
    private OriginalSocietyExperimental() {}
    public static boolean enabled() { return Boolean.getBoolean(PROPERTY); }
}
