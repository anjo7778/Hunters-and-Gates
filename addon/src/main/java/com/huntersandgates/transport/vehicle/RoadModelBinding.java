package com.huntersandgates.transport.vehicle;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;

/**
 * Immutable provider binding encoded in the existing saved model ID.
 * No new save schema and no registry of parallel vehicle ownership.
 * Legacy road frame IDs remain unchanged; the future MTS namespace is
 * separate and cannot be decoded as an Automobility frame.
 *
 * The MTS key must come from a reviewed native registry and include the
 * stable pack/model/variant identity. This helper does not approve, resolve
 * or spawn a vehicle. Native registry qualification and dispatch remain
 * separate requirements.
 */
public final class RoadModelBinding {
    public enum Provider { AUTOMOBILITY, MTS, OTHER }
    private static final String MTS_PREFIX = "huntersgates_mts:";
    private static final Set<String> LEGACY = Set.of(
            "huntersgates:city_car", "huntersgates:city_taxi",
            "huntersgates:delivery_van", "huntersgates:freight_truck",
            "huntersgates:city_bus", "huntersgates:ambulance");

    private RoadModelBinding() {}

    public static Provider provider(String savedModel) {
        if (savedModel == null) return Provider.OTHER;
        if (LEGACY.contains(savedModel)) return Provider.AUTOMOBILITY;
        if (savedModel.startsWith(MTS_PREFIX)
                && savedModel.substring(MTS_PREFIX.length()).matches("[a-f0-9]{64}"))
            return Provider.MTS;
        return Provider.OTHER;
    }

    public static boolean automobility(String savedModel) {
        return provider(savedModel) == Provider.AUTOMOBILITY;
    }

    /** Derive a bounded stable model ID, independent of runtime version.
     * Case is significant, and arbitrary key normalization is prohibited. */
    public static String mtsModelId(String qualifiedNativeKey) {
        if (qualifiedNativeKey == null || qualifiedNativeKey.isBlank()
                || qualifiedNativeKey.length() > 192
                || !qualifiedNativeKey.equals(qualifiedNativeKey.strip())
                || qualifiedNativeKey.chars().anyMatch(Character::isISOControl)
                || !StandardCharsets.UTF_8.newEncoder().canEncode(qualifiedNativeKey))
            throw new IllegalArgumentException("Invalid qualified MTS model key");
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return MTS_PREFIX + HexFormat.of().formatHex(
                    digest.digest(qualifiedNativeKey.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static boolean matchesMts(String savedModel, String qualifiedNativeKey) {
        return provider(savedModel) == Provider.MTS
                && savedModel.equals(mtsModelId(qualifiedNativeKey));
    }
}
