package com.huntersandgates.society;

import net.minecraft.nbt.Tag;

/** Implemented on the native SavedData, never on a second population owner. */
public interface SocietyServicesCarrier {
    SocietyServicesState hg$getServices();
    void hg$setServices(SocietyServicesState state);
    Tag hg$getQuarantinedServices();
    void hg$setQuarantinedServices(Tag original);
}
