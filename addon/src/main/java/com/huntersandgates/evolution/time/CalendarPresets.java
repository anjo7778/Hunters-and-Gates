package com.huntersandgates.evolution.time;

import java.util.List;

/** Explicit whole-minute solar templates; choosing one preserves the original enable/disable state. */
public final class CalendarPresets {
    public record Preset(int totalMinutes, int daylight, int night, int sunrise, int sunset) {
        public Preset {
            var checked = new LivingTimeSettings(false, daylight, night, sunrise, sunset);
            if (checked.cycleTicks() / LivingTimeSettings.TICKS_PER_MINUTE != totalMinutes)
                throw new IllegalArgumentException("Preset phases must add to the advertised day length");
        }
        public LivingTimeSettings settings(boolean enabled) {
            return new LivingTimeSettings(enabled, daylight, night, sunrise, sunset);
        }
        public String description() {
            return totalMinutes + "m day: " + daylight + "m daylight, " + night + "m night, "
                    + sunrise + "m sunrise, " + sunset + "m sunset";
        }
    }
    public static final List<Preset> ALL = List.of(
            new Preset(20, 11, 7, 1, 1), new Preset(40, 23, 13, 2, 2), new Preset(60, 34, 20, 3, 3),
            new Preset(105, 60, 35, 5, 5), new Preset(120, 68, 40, 6, 6),
            new Preset(240, 136, 80, 12, 12), new Preset(1440, 822, 480, 69, 69));
    private CalendarPresets() {}
    public static Preset select(int minutes) {
        return ALL.stream().filter(p -> p.totalMinutes() == minutes).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Choose 20, 40, 60, 105, 120, 240 or 1440 minutes"));
    }
}
