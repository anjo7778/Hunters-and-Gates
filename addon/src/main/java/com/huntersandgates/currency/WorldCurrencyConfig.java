package com.huntersandgates.currency;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Explicit per-server choice. Installing a mod never changes an existing world's money owner. */
public final class WorldCurrencyConfig {
    public static final String FILE = "huntersgates-currency-server.toml";
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> BACKEND;
    static {
        var builder = new ModConfigSpec.Builder();
        builder.comment("Public Credits are separate from private System Gold. New Credits accounts start at zero.",
                "Choose the backend before first use. A saved world never switches automatically; a mismatch pauses Credits.",
                "Existing Gold balances and legacy pending payments are not automatically migrated.")
                .push("worldCurrency");
        BACKEND = builder.comment("preserve (default), legacy, builtin, or lightmanscurrency.",
                        "Preserve keeps the saved authority; worlds without a currency marker retain their native Gold wallet.",
                        "Explicit new-world selections can choose separate Credits. The optional bank uses only its personal account.")
                .define("backend", CurrencySelection.PRESERVE, CurrencySelection::validSetting);
        builder.pop(); SPEC = builder.build();
    }
    private WorldCurrencyConfig() {}
    public static CreditsLedger.Backend selected() { return CurrencySelection.initial(BACKEND.get()); }
    public static CreditsLedger.Backend configuredFor(CreditsLedger.Backend persisted) {
        return CurrencySelection.configured(BACKEND.get(), persisted);
    }
}
