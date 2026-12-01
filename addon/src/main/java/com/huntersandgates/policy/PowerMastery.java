package com.huntersandgates.policy;

/** Addon stage names projected from existing native mastery, never another XP pool. */
public enum PowerMastery {
    BEGINNER, INTERMEDIATE, ADVANCED, EXPERT, MASTER, TRANSCENDENT;

    public static PowerMastery fromNativeLevel(int level) {
        if (level >= 100) return TRANSCENDENT;
        if (level >= 81) return MASTER;
        if (level >= 61) return EXPERT;
        if (level >= 41) return ADVANCED;
        if (level >= 21) return INTERMEDIATE;
        return BEGINNER;
    }

    /** Provisional aptitude bands; this is independent of Hunter rank and family rarity. */
    public static PowerMastery naturalCap(int aptitude) {
        if (aptitude >= 95) return TRANSCENDENT;
        return fromNativeLevel(Math.min(94, aptitude));
    }

    public static PowerMastery min(PowerMastery first, PowerMastery second) {
        return first.ordinal() <= second.ordinal() ? first : second;
    }

    public static PowerMastery max(PowerMastery first, PowerMastery second) {
        return first.ordinal() >= second.ordinal() ? first : second;
    }

    public String displayName() {
        String value = name().toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
