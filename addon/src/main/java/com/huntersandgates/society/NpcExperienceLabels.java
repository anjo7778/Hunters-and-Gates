package com.huntersandgates.society;

/** Public descriptions of existing earned records, never hidden potential or a new XP pool. */
public final class NpcExperienceLabels {
    private NpcExperienceLabels() {}

    public static String hunter(int nativeMastery, long training, long raids, long wins) {
        if (nativeMastery < 0 || training < 0 || raids < 0 || wins < 0 || wins > raids) return "Hunter";
        if (raids >= 20 && wins >= 10) return "Veteran";
        if (nativeMastery >= 50 || raids >= 5 || training >= 20) return "Experienced";
        if (nativeMastery >= 10 || training >= 5) return "Trained";
        return "Novice";
    }

    /** Reputation is the existing capability gate; work receipts distinguish actual practice. */
    public static String profession(int reputation, int workDays) {
        if (reputation < 0 || workDays < 0) return "Professional";
        if (reputation >= 75 && workDays >= 50) return "Master";
        if (reputation >= 50 && workDays >= 25) return "Expert";
        if (reputation >= 25 && workDays >= 10) return "Skilled";
        if (reputation > 0 || workDays > 0) return "Practiced";
        return "Apprentice";
    }
}
