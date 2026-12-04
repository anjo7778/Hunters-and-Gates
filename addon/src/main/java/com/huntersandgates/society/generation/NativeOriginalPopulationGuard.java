package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.HunterSocietySavedData;

/** Creation-only guard. Never deletes a profile, changes an affiliation or awards anything. */
public final class NativeOriginalPopulationGuard {
    private NativeOriginalPopulationGuard() {}

    public static SocietyGenerationStorage.Snapshot snapshot(HunterSocietySavedData owner) {
        return ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
    }

    public static boolean quarantined(HunterSocietySavedData owner) {
        return snapshot(owner).status() == SocietyGenerationStorage.Status.QUARANTINED;
    }

    /**
     * The complete original founding manifest opts into original identity
     * protection, including later repair and operator revival. Settings-only
     * or guild-only fixtures and existing legacy worlds remain native.
     */
    public static boolean blockCanonicalRegistration(HunterSocietySavedData owner) {
        var snapshot = snapshot(owner);
        return snapshot.status() == SocietyGenerationStorage.Status.QUARANTINED
                || snapshot.independents() != null;
    }

    /** Unknown original definitions must not fall back to an unreviewed native name. */
    public static boolean blockGuildDefinition(HunterSocietySavedData owner, String id) {
        var snapshot = snapshot(owner);
        return snapshot.status() == SocietyGenerationStorage.Status.QUARANTINED
                || snapshot.guilds() != null && !snapshot.guilds().names().containsKey(id);
    }
}
