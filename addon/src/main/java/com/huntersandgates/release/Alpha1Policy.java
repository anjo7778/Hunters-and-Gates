package com.huntersandgates.release;

import java.util.Set;

/** Versioned release selection; gameplay records remain with their existing owners. */
public final class Alpha1Policy {
    public static final String LEGACY = "legacy";
    public static final String AWAKENING = "alpha1-awakening-v1";
    public static final String MONARCHS = "alpha2-age-of-monarchs-v1";
    public static final int SCHEMA = 1;
    public static final Set<String> REQUIRED = Set.of("waystones", "balm", "lostcities", "hunter_society");
    public static final Set<String> PHYSICAL_TRANSPORT = Set.of("automobility", "mtr", "simpleplanes");
    private static final Set<String> MONARCH_PLAYER_JOBS = Set.of("shadow", "judgment", "destruction", "frost",
            "evolution", "plague", "iron_body", "creation", "void");

    private Alpha1Policy() {}
    public static boolean valid(Object value) {
        return LEGACY.equals(value) || AWAKENING.equals(value) || MONARCHS.equals(value);
    }
    /** Validate the raw setting before any profile-dependent action. Do not trim,
     * coerce or let an unknown value silently fall back to the legacy runtime. */
    public static String configured(Object value) {
        if (!(value instanceof String profile) || !valid(profile))
            throw new IllegalStateException("Unknown Hunters & Gates release profile. Use its exact supported identifier.");
        return profile;
    }
    /** Shared settlement/travel foundation, independent of advanced-content admission. */
    public static boolean reducedRuntime(String profile) {
        return AWAKENING.equals(profile) || MONARCHS.equals(profile);
    }
    /** Both scoped releases enforce a closed new-acquisition inventory. */
    public static boolean scopedAcquisitions(String profile) {
        return AWAKENING.equals(profile) || MONARCHS.equals(profile);
    }
    public static String displayName(String profile) {
        return switch (configured(profile)) {
            case AWAKENING -> "Alpha 1: Awakening";
            case MONARCHS -> "Alpha 2: Age of Monarchs";
            default -> "Legacy";
        };
    }
    public static boolean permitsNewAdvancement(String profile, String rosterId) {
        // This is only release scope, never native Job/claim or later-trial
        // evidence. Judgment retains its completed six-chamber/return owner;
        // the other native jobs retain their class/System/level, one-use
        // original selection and original claim guards. No later award is here.
        // Existing earned identities never pass through new-acquisition scope.
        return LEGACY.equals(profile)
                || AWAKENING.equals(profile) && "shadow".equals(rosterId)
                || MONARCHS.equals(profile) && rosterId != null && MONARCH_PLAYER_JOBS.contains(rosterId);
    }
    public static boolean permitsNewNpcAdvancement(String profile, String rosterId) {
        // New NPC ascension remains closed until its Alpha 2 integration qualifies.
        return LEGACY.equals(profile);
    }
    public static void requireCompatible(String configured, String saved, boolean initialized, boolean hasOlderData) {
        configured(configured);
        if (saved != null && !reducedRuntime(saved))
            throw new IllegalStateException("Unsupported saved Hunters & Gates release profile. Preserve this save and use its original release.");
        if (saved != null && !saved.equals(configured))
            throw new IllegalStateException("This save requires " + displayName(saved) + ". Reopen it with the matching candidate profile.");
        if (reducedRuntime(configured) && saved == null && (initialized || hasOlderData))
            throw new IllegalStateException(displayName(configured) + " requires a new world. Reopen existing worlds with their original pack; no conversion was performed.");
    }
}
