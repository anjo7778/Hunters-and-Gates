package com.huntersandgates.worldgen.lostcities;

/** Constants shared by early Mixin loading and the optional runtime bridge. */
public final class LostCitiesCompatibility {
    public static final String MOD_ID = "lostcities";
    public static final String VERSION = "1.21-8.4.8";
    public static final String PROFILE = "huntersgates_modern_v1";

    private LostCitiesCompatibility() {}

    public static boolean supports(String version) {
        return VERSION.equals(version);
    }
}
