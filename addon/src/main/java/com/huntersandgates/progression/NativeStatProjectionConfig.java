package com.huntersandgates.progression;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.loading.FMLEnvironment;

/** Candidate opt-in server configuration. Never enable this in an existing save
 * before native qualification, an offline backup, and explicit operator adoption.
 * The default preserves all original native numerical channels. */
public final class NativeStatProjectionConfig {
    public static final String FILE = "huntersgates-uncapped-progression-server.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue ENABLED;
    static {
        var builder = new ModConfigSpec.Builder();
        ENABLED = builder.comment("Development-only channel-specific progression preview. Installed worlds require offline versioned adoption.",
                "Ignored in production. Only enable in an isolated development test world; do not live-toggle during combat.")
                .define("enableReviewedStatProjection", false);
        SPEC = builder.build();
    }
    private NativeStatProjectionConfig() {}
    public static boolean enabled() {
        boolean adopted=SharedProgressionWorldPolicy.active();
        // The experimental fixture switch must never bypass persisted adoption
        // or its closed-world backup requirements in an installed world.
        if (FMLEnvironment.production) return adopted;
        try { return ProgressionActivationPolicy.enabled(adopted,false,ENABLED.get()); }
        catch (IllegalStateException notLoaded) { return adopted; }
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
