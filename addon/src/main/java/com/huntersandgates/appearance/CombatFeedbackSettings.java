package com.huntersandgates.appearance;

/** Independent local accessibility preferences. New and unreadable settings are off. */
public record CombatFeedbackSettings(int shakePercent, int impactPercent) {
    public static final CombatFeedbackSettings OFF = new CombatFeedbackSettings(0, 0);
    public CombatFeedbackSettings {
        if (shakePercent < 0 || shakePercent > 100 || impactPercent < 0 || impactPercent > 100)
            throw new IllegalArgumentException("Combat feedback intensity must be between 0 and 100.");
    }
    public String encode() { return "1:" + shakePercent + ":" + impactPercent; }
    public static CombatFeedbackSettings decode(String value) {
        if (value == null || !value.matches("1:(0|[1-9][0-9]?|100):(0|[1-9][0-9]?|100)"))
            throw new IllegalArgumentException("Unknown combat feedback preference.");
        String[] fields = value.split(":");
        return new CombatFeedbackSettings(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
    }
}
