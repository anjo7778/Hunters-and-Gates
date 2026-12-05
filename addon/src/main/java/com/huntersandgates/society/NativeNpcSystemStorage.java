package com.huntersandgates.society;

import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Reads never acquire a System or alter the separate growth/power quarantine records. */
public final class NativeNpcSystemStorage {
    private NativeNpcSystemStorage() {}
    static NativeNpcSystemCarrier carrier(SocietyHunterProfile profile) { return (NativeNpcSystemCarrier) (Object) profile; }
    public static NativeNpcSystemState state(SocietyHunterProfile profile) {
        if (profile == null) return null;
        var owner = carrier(profile);
        return owner.hg$getQuarantinedNpcSystem() == null ? owner.hg$getNpcSystem() : null;
    }
    public static boolean absent(SocietyHunterProfile profile) {
        var owner = carrier(profile);
        return owner.hg$getNpcSystem() == null && owner.hg$getQuarantinedNpcSystem() == null;
    }
    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var owner = carrier(profile);
        if (owner.hg$getQuarantinedNpcSystem() != null) saved.put(NativeNpcSystemCodec.KEY, owner.hg$getQuarantinedNpcSystem().copy());
        else if (owner.hg$getNpcSystem() != null) saved.put(NativeNpcSystemCodec.KEY, NativeNpcSystemCodec.write(owner.hg$getNpcSystem()));
    }
    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        Tag encoded = saved.get(NativeNpcSystemCodec.KEY); if (encoded == null) return;
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("NPC System is not a compound");
            var state = NativeNpcSystemCodec.read(tag);
            if (!profile.hunterId.equals(state.hunter())) throw new IllegalArgumentException("NPC System owner mismatch");
            carrier(profile).hg$setNpcSystem(state); carrier(profile).hg$setQuarantinedNpcSystem(null);
        } catch (RuntimeException invalid) {
            carrier(profile).hg$setNpcSystem(null); carrier(profile).hg$setQuarantinedNpcSystem(encoded.copy());
            LogUtils.getLogger().error("Preserved unreadable private NPC System for {}: {}", profile.hunterId, invalid.getMessage());
        }
    }
    public static void preserveIdentity(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread() || existing == null || incoming == null
                || !existing.hunterId.equals(incoming.hunterId)) return;
        var source = carrier(existing); var target = carrier(incoming);
        if (source.hg$getNpcSystem() != null || source.hg$getQuarantinedNpcSystem() != null) {
            target.hg$setNpcSystem(source.hg$getNpcSystem());
            target.hg$setQuarantinedNpcSystem(source.hg$getQuarantinedNpcSystem() == null ? null : source.hg$getQuarantinedNpcSystem().copy());
        }
    }
}
