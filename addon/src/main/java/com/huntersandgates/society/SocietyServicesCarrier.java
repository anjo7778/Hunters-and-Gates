package com.huntersandgates.society;

import net.minecraft.nbt.Tag;

/** Implemented on the native SavedData, never on a second population owner. */
public interface SocietyServicesCarrier {
    SocietyServicesState hg$getServices();
    void hg$setServices(SocietyServicesState state);
    Tag hg$getQuarantinedServices();
    void hg$setQuarantinedServices(Tag original);

    /** Read only the existing attachment. Missing service data is normal outside city worlds.
     * Quarantined data cannot prove that a previous passenger journey has ended. */
    static boolean travelAllowsNewResponse(SocietyServicesCarrier owner, java.util.UUID hunter) {
        if (owner == null || hunter == null || owner.hg$getQuarantinedServices() != null) return false;
        var attached = owner.hg$getServices();
        if (attached == null) return true;
        var journey = attached.cityLife().hunterJourney(hunter);
        return journey == null || journey.terminal();
    }
}
