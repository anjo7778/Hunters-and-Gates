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
        try { return ENABLED.get(); } catch (IllegalStateException notLoaded) { return false; }
    }
    /** Preserve the old path for out-of-domain inputs; native invalid-state admission
     * and integer-cost saturation require independent qualification before adoption. */
    public static double linear(double raw) {
        if (!enabled()) return raw;
        if (!Double.isFinite(raw) || raw < 0 || raw > UncappedProgressionRules.MAX_EXACT_INTEGER_STAT) return raw;
        return UncappedStatChannels.linearChannel(raw);
    }
}
