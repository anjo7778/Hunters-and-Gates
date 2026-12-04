package com.huntersandgates.society;

import com.huntersandgates.evolution.system.NpcSystemEnrollment;
import net.minecraft.nbt.Tag;

/** Inline native identity extension; never stored on a transient presence entity. */
public interface NativeNpcSystemCarrier {
    boolean hg$knownSystemRegistration();
    void hg$markSystemRegistrationKnown();
    NpcSystemEnrollment hg$getNpcSystem();
    void hg$setNpcSystem(NpcSystemEnrollment value);
    Tag hg$getQuarantinedNpcSystem();
    void hg$setQuarantinedNpcSystem(Tag value);
}
