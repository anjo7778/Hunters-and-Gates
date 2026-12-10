package com.huntersandgates.integration.auras;

import java.util.Map;
import java.util.Optional;

/** Presentation choices for existing contributed Vessel ids; this table registers or awards nothing. */
public final class MonarchAuraStyles {
    private static final Map<String, String> PALETTES = Map.of(
            "huntersgates:soul_warden", "BLUE",
            "huntersgates:plague", "BLOOD",
            "huntersgates:iron_body", "WHITE",
            "huntersgates:creation", "YELLOW",
            "huntersgates:void", "PURPLE");

    private MonarchAuraStyles() {}

    /** Exact ids only: display names, family names and native Vessels retain the original presentation. */
    public static Optional<String> palette(String vesselId) {
        return vesselId == null ? Optional.empty() : Optional.ofNullable(PALETTES.get(vesselId));
    }

    public static Map<String, String> mappings() { return PALETTES; }
}
