package com.huntersandgates.release;

import java.util.Set;

/** Versioned release selection; gameplay records remain with their existing owners. */
public final class Alpha1Policy {
    public static final String LEGACY = "legacy";
    public static final String AWAKENING = "alpha1-awakening-v1";
    public static final int SCHEMA = 1;
    public static final Set<String> REQUIRED = Set.of("waystones", "balm", "lostcities", "hunter_society");
    public static final Set<String> PHYSICAL_TRANSPORT = Set.of("automobility", "mtr", "simpleplanes");

    private Alpha1Policy() {}
    public static boolean valid(Object value) { return LEGACY.equals(value) || AWAKENING.equals(value); }
    public static boolean permitsNewAdvancement(String profile, String rosterId) {
        // Native Shadow advancement is the retained Alpha 1 route. Existing earned
        // identities never pass through this new-acquisition policy.
        return LEGACY.equals(profile) || AWAKENING.equals(profile) && "shadow".equals(rosterId);
    }
    public static void requireCompatible(String configured, String saved, boolean initialized, boolean hasOlderData) {
        if (!valid(configured)) throw new IllegalStateException("Unknown Hunters & Gates release profile.");
        if (saved != null && !AWAKENING.equals(saved))
            throw new IllegalStateException("Unsupported saved Hunters & Gates release profile. Preserve this save and use its original release.");
        if (saved != null && !saved.equals(configured))
            throw new IllegalStateException("This save requires Alpha 1: Awakening. Reopen it with the matching candidate profile.");
        if (AWAKENING.equals(configured) && saved == null && (initialized || hasOlderData))
            throw new IllegalStateException("Alpha 1: Awakening requires a new world. Reopen existing worlds with their original pack; no conversion was performed.");
    }
}
