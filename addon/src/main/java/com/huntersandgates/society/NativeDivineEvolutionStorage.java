package com.huntersandgates.society;

import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.nbt.CompoundTag;

/** Reads and native registration preserve exactly one existing terminal slot, including raw quarantine. */
public final class NativeDivineEvolutionStorage {
    private NativeDivineEvolutionStorage() {}

    static NativeDivineEvolutionCarrier carrier(SocietyHunterProfile profile) {
        return (NativeDivineEvolutionCarrier) (Object) profile;
    }
    public static NativeDivineEvolutionState state(SocietyHunterProfile profile) {
        var slot = profile == null ? null : carrier(profile).hg$getDivineEvolution();
        return slot == null ? null : slot.state();
    }
    public static boolean quarantined(SocietyHunterProfile profile) {
        var slot = profile == null ? null : carrier(profile).hg$getDivineEvolution();
        return slot != null && slot.quarantined();
    }
    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var slot = carrier(profile).hg$getDivineEvolution();
        if (slot != null && slot.present()) saved.put(NativeDivineEvolutionCodec.KEY, slot.encoded());
    }
    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        if (saved.contains(NativeDivineEvolutionCodec.KEY))
            carrier(profile).hg$setDivineEvolution(NativeDivineEvolutionCodec.decode(profile.hunterId,
                    saved.get(NativeDivineEvolutionCodec.KEY)));
    }
    public static void preserveIdentity(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        if (existing == null || incoming == null || existing.hunterId == null
                || !existing.hunterId.equals(incoming.hunterId)) return;
        var slot = carrier(existing).hg$getDivineEvolution();
        // Slot is immutable. Its raw field is copied on ingress and egress, never exposed by reference.
        if (slot != null && slot.present()) carrier(incoming).hg$setDivineEvolution(slot);
    }
}
