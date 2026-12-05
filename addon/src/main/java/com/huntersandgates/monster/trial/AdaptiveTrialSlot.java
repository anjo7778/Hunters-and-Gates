package com.huntersandgates.monster.trial;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Optional data on the original Instance; this value is never an admission capability. */
public final class AdaptiveTrialSlot {
    /** Read-only projection of the actual loaded native Instance, including its current participant subset. */
    public record NativeIdentity(UUID instance, String dungeon, String dimension, long seed, long createdGameTime,
                                 int effectiveLevel, Set<UUID> participants) {
        public NativeIdentity { participants = Set.copyOf(participants); }
    }

    private final AdaptiveTrialAdmission admission;
    private final Tag opaqueField;
    private final CompoundTag opaqueTrial;
    private AdaptiveTrialSlot(AdaptiveTrialAdmission admission, Tag opaqueField, CompoundTag opaqueTrial) {
        this.admission = admission;
        this.opaqueField = opaqueField == null ? null : preserve(opaqueField);
        this.opaqueTrial = opaqueTrial == null ? null : (CompoundTag) preserve(opaqueTrial);
    }
    public static AdaptiveTrialSlot absent() { return new AdaptiveTrialSlot(null, null, null); }
    static AdaptiveTrialSlot created(AdaptiveTrialAdmission admission) {
        if (admission == null || !AdaptiveTrialProfile.SHA256.equals(admission.profileSha256()))
            throw new IllegalArgumentException("Missing immutable native practice admission");
        return new AdaptiveTrialSlot(admission, null, null);
    }
    public AdaptiveTrialAdmission admission() { return admission; }
    public boolean present() { return admission != null || opaqueField != null || opaqueTrial != null; }
    public boolean quarantined() { return opaqueField != null || opaqueTrial != null; }

    /**
     * Both compounds come from the original private load/save methods. A trial
     * normalized by the native loader is retained whole and remains blocked;
     * a later save cannot silently turn that normalization into valid proof.
     * Other dungeon IDs keep their original encoding and never gain authority
     * from a copied optional field.
     */
    public static AdaptiveTrialSlot loaded(NativeIdentity owner, CompoundTag original, CompoundTag nativeCanonical) {
        var raw = original.get(AdaptiveTrialAdmission.KEY);
        boolean trial = AdaptiveTrialAdmission.DUNGEON.equals(owner.dungeon());
        if (!trial) return raw == null ? absent() : new AdaptiveTrialSlot(null, raw, null);
        try {
            var admission = AdaptiveTrialAdmission.decode(raw);
            if (!matches(admission, owner) || !AdaptiveTrialProfile.SHA256.equals(admission.profileSha256()))
                throw new IllegalArgumentException("Practice provenance does not match its exact original native Instance");
            var before = original.copy(); before.remove(AdaptiveTrialAdmission.KEY);
            var canonical = nativeCanonical.copy(); canonical.remove(AdaptiveTrialAdmission.KEY);
            if (!before.equals(canonical)) throw new IllegalArgumentException("Original native Instance was normalized or truncated");
            return new AdaptiveTrialSlot(admission, null, null);
        } catch (RuntimeException invalid) {
            return new AdaptiveTrialSlot(null, raw, original);
        }
    }
    public static boolean matches(AdaptiveTrialAdmission admission, NativeIdentity owner) {
        return admission != null && owner != null && admission.matchesNative(owner.instance(), owner.dungeon(), owner.dimension(),
                owner.seed(), owner.createdGameTime(), owner.effectiveLevel())
                && owner.participants().size() <= AdaptiveTrialAdmission.MAX_PARTICIPANTS
                && owner.participants().stream().allMatch(admission::admits);
    }

    /** Called only at the original save return. It mutates no caller-owned prior record. */
    public CompoundTag save(CompoundTag nativeEncoded) {
        if (opaqueTrial != null) return (CompoundTag) preserve(opaqueTrial);
        if (opaqueField != null) nativeEncoded.put(AdaptiveTrialAdmission.KEY, preserve(opaqueField));
        else if (admission != null) nativeEncoded.put(AdaptiveTrialAdmission.KEY, admission.encode());
        return nativeEncoded;
    }

    /** Keep an opaque NBT payload's field iteration order, including through later native copies. */
    private static final class PreservedCompound extends CompoundTag {
        PreservedCompound(Map<String, Tag> values) { super(values); }
        @Override public CompoundTag copy() { return (CompoundTag) preserve(this); }
    }
    private static Tag preserve(Tag original) {
        if (original instanceof CompoundTag compound) {
            var values = new LinkedHashMap<String, Tag>();
            for (var key : compound.getAllKeys()) values.put(key, preserve(compound.get(key)));
            return new PreservedCompound(values);
        }
        if (original instanceof ListTag list) {
            if (list.isEmpty()) return list.copy();
            var values = new ListTag();
            for (var value : list) values.add(preserve(value));
            return values;
        }
        return original.copy();
    }
}
