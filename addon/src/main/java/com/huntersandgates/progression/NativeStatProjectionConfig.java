package com.huntersandgates.progression;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Candidate opt-in server configuration. Never enable this in an existing save
 * before native qualification, an offline backup, and explicit operator adoption.
 * The default preserves all original native numerical channels. */
public final class NativeStatProjectionConfig {
    public static final String FILE = "huntersgates-uncapped-progression-server.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    static {
        var builder = new ModConfigSpec.Builder();
        ENABLED = builder.comment("Experimental channel-specific progression. Default false preserves native calculations.",
                "Only enable in an isolated test world until exact runtime qualification. Do not live-toggle during combat.")
                .define("enableReviewedStatProjection", false);
        SPEC = builder.build();
    }
    private NativeStatProjectionConfig() {}
    public static boolean enabled() {
        try { if (ENABLED.get()) return true; } catch (IllegalStateException notLoaded) { /* Startup policy remains authoritative. */ }
        return SharedProgressionWorldPolicy.active();
    }
    /** Malformed saved numbers contribute no derived attribute. Keep raw saved
     * investments intact for diagnosis; they cannot obtain a reduced mana quote. */
    public static boolean validStat(double raw) {
        return Double.isFinite(raw) && raw >= 0 && raw <= UncappedProgressionRules.MAX_EXACT_INTEGER_STAT;
    }
    public static double linear(double raw) {
        if (!enabled()) return raw;
        if (!validStat(raw)) return 0;
        return UncappedStatChannels.linearChannel(raw);
    }
}
