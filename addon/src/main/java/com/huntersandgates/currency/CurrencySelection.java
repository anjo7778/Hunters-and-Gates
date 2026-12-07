package com.huntersandgates.currency;

import java.util.Objects;

/** Pure selection policy. Installing a currency mod cannot choose a different money owner. */
public final class CurrencySelection {
    public static final String PRESERVE = "preserve";
    private CurrencySelection() {}

    public static boolean validSetting(Object value) {
        if (!(value instanceof String text)) return false;
        if (PRESERVE.equals(text)) return true;
        for (var backend : CreditsLedger.Backend.values()) if (backend.id().equals(text)) return true;
        return false;
    }

    /** A previously unmarked world keeps the pre-existing native public wallet. */
    public static CreditsLedger.Backend initial(String setting) {
        return configured(setting, CreditsLedger.Backend.LEGACY);
    }

    /** Explicit changes remain detectable; the caller must reject a persisted/configured mismatch. */
    public static CreditsLedger.Backend configured(String setting, CreditsLedger.Backend persisted) {
        Objects.requireNonNull(persisted);
        return PRESERVE.equals(setting) ? persisted : CreditsLedger.Backend.parse(setting);
    }

    public static boolean acceptsFreshSelection(String setting, CreditsLedger.Backend requested) {
        Objects.requireNonNull(requested);
        return configured(setting, requested) == requested;
    }
}
