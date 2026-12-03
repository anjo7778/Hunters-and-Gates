package com.huntersandgates.currency;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Explicit per-server choice. Installing a mod never changes an existing world's money owner. */
public final class WorldCurrencyConfig {
    public static final String FILE = "huntersgates-currency-server.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> BACKEND;
    static {
        var builder = new ModConfigSpec.Builder();
        builder.comment("World Credits are separate from private System Gold. New player accounts start at zero.",
                "Choose the backend before first use. A saved world never switches automatically; a mismatch pauses Credits.",
                "Existing Gold balances and legacy pending payments are not automatically migrated.")
                .push("worldCurrency");
        BACKEND = builder.comment("builtin or lightmanscurrency. The optional backend uses only its personal bank account.")
                .define("backend", "builtin", value -> value instanceof String text
                        && (text.equals("builtin") || text.equals("lightmanscurrency")));
        builder.pop(); SPEC = builder.build();
    }
    private WorldCurrencyConfig() {}
    public static CreditsLedger.Backend selected() { return CreditsLedger.Backend.parse(BACKEND.get()); }
}
