package com.huntersandgates.worldgen.provider;

/** Decide ownership before country or legacy city initialization. No save writes. */
final class CityProviderAdmission {
    enum Mode { LEGACY, REPLACEMENT_UNBOUND, RESTORE, CREATE }
    private CityProviderAdmission() {}

    static Mode decide(boolean selected, boolean decoded, boolean checkpointMayExist,
                       boolean healthy, boolean legacyConflict, boolean legacyMarker, boolean initialized) {
        if ((!decoded && checkpointMayExist) || (decoded && !healthy))
            throw new IllegalStateException("Saved city provider data is unreadable; preserve the world.");
        if (!selected) {
            if (decoded) throw new IllegalStateException("This save requires its recorded city provider.");
            return Mode.LEGACY;
        }
        if (legacyConflict || (!decoded && legacyMarker))
            throw new IllegalStateException("Existing city or infrastructure ownership cannot be rebound to a different generator.");
        if (decoded) return Mode.RESTORE;
        return initialized ? Mode.REPLACEMENT_UNBOUND : Mode.CREATE;
    }
    /** Caller must already prove the exact saved binding and native survey policy.
     * This classifies that owner's restore; it never authorizes new adoption. */
    static boolean planningRestoreConflict(boolean fullInfrastructure,boolean modernPresent,boolean modernHealthy,
                                            boolean modernEnabled,boolean fullDependents,boolean foreignInfrastructure){
        if(fullInfrastructure)return !modernPresent||!modernHealthy||!modernEnabled;
        return modernPresent&&(!modernHealthy||modernEnabled)||fullDependents||foreignInfrastructure;
    }

}
