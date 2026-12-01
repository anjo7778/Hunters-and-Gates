package com.huntersandgates.society;

import com.huntersandgates.power.AwakeningRules;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;

/** Optional native storage adapter. Reads never enroll, reroll or manufacture player capability state. */
public final class NativePowerStorage {
    private static final String LEGACY_FAMILY = "huntersgates_family_v1";
    private static final String LEGACY_POTENTIAL = "huntersgates_hidden_potential_v1";
    private static final String LEGACY_COOLDOWN_PREFIX = "cd_huntersgates:";

    private NativePowerStorage() {}

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static SocietyHunterProfile profile(HunterEntity hunter) {
        if (hunter == null || !(hunter.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || !HunterPresenceManager.isSocietyCombatant(hunter)) return null;
        return HunterPresenceManager.profileFor(HunterSocietySavedData.get(level.getServer().overworld()), hunter);
    }

    public static Optional<NativePowerState> state(HunterEntity hunter) {
        var profile = profile(hunter);
        return profile == null ? Optional.empty() : Optional.ofNullable(carrier(profile).hg$getPowers());
    }

    public static boolean eligible(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null) return false;
        var data = carrier(profile);
        return data.hg$getGrowth() != null && data.hg$getQuarantinedGrowth() == null
                && data.hg$getPowers() != null && data.hg$getQuarantinedPowers() == null;
    }

    /** Bind only an initialized native character; a loaded old presence may contribute its first saved assignment. */
    public static void ensure(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null) return;
        var owner = carrier(profile);
        if (owner.hg$getPowers() != null || owner.hg$getQuarantinedPowers() != null
                || owner.hg$getGrowth() == null || owner.hg$getQuarantinedGrowth() != null) return;
        var legacy = hunter.getPersistentData();
        var original = new CompoundTag();
        for (String key : legacy.getAllKeys()) {
            if (key.equals(LEGACY_FAMILY) || key.equals(LEGACY_POTENTIAL) || key.startsWith(LEGACY_COOLDOWN_PREFIX)) {
                original.put(key, legacy.get(key).copy());
            }
        }
        try {
            String family;
            if (legacy.contains(LEGACY_FAMILY)) {
                if (!legacy.contains(LEGACY_FAMILY, Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid legacy family type");
                family = legacy.getString(LEGACY_FAMILY);
            } else {
                family = AwakeningRules.assign(profile.hunterId, hunter.getServer().overworld().getSeed()).id();
            }
            // Unknown-but-well-formed families remain saved and disabled; catalog changes do not reroll them.
            long now = hunter.getServer().overworld().getGameTime();
            long nativeNow = hunter.level().getGameTime();
            var ready = new LinkedHashMap<String, Long>();
            for (String key : original.getAllKeys()) {
                if (!key.startsWith(LEGACY_COOLDOWN_PREFIX)) continue;
                if (!legacy.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid legacy cooldown type");
                long until = legacy.getLong(key);
                if (until > nativeNow) {
                    long left = until - nativeNow;
                    ready.put(key.substring(LEGACY_COOLDOWN_PREFIX.length()),
                            now > Long.MAX_VALUE - left ? Long.MAX_VALUE : now + left);
                }
            }
            var state = new NativePowerState(profile.hunterId, family, 0, ready);
            var growth = owner.hg$getGrowth();
            if (legacy.contains(LEGACY_POTENTIAL)) {
                if (!legacy.contains(LEGACY_POTENTIAL, Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid legacy potential type");
                HumanRank previous = HumanRank.valueOf(legacy.getString(LEGACY_POTENTIAL));
                // A previously earned character record is already authoritative.
                // A first binding before any earned outcomes can preserve the published platform's old ceiling.
                growth = growth.inheritInitialPotential(previous);
            }
            owner.hg$setGrowth(growth);
            owner.hg$setPowers(state);
            dirty(hunter);
        } catch (RuntimeException invalid) {
            original.putInt("schema", -1);
            original.putString("reason", "invalid_legacy_power_profile");
            quarantine(profile, original, invalid);
            dirty(hunter);
        }
    }

    /** Mutations happen only on the owning server; callers commit this together with native fatigue. */
    public static void setState(HunterEntity hunter, NativePowerState state) {
        var profile = profile(hunter);
        if (profile == null || state == null || !state.hunterId().equals(profile.hunterId)) {
            throw new IllegalArgumentException("Native power identity mismatch");
        }
        var owner = carrier(profile);
        if (owner.hg$getQuarantinedPowers() != null) throw new IllegalStateException("Native powers are quarantined");
        owner.hg$setPowers(state);
        dirty(hunter);
    }

    private static void dirty(HunterEntity hunter) {
        HunterSocietySavedData.get(hunter.getServer().overworld()).setDirty();
    }

    public static void preserveIdentity(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        if (existing == null || incoming == null || !existing.hunterId.equals(incoming.hunterId)) return;
        var from = carrier(existing);
        var to = carrier(incoming);
        if (from.hg$getPowers() != null || from.hg$getQuarantinedPowers() != null) {
            to.hg$setPowers(from.hg$getPowers());
            to.hg$setQuarantinedPowers(from.hg$getQuarantinedPowers() == null ? null : from.hg$getQuarantinedPowers().copy());
        }
    }

    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var data = carrier(profile);
        if (data.hg$getQuarantinedPowers() != null) {
            saved.put(NativePowerCodec.TAG_KEY, data.hg$getQuarantinedPowers().copy());
        } else if (data.hg$getPowers() != null) {
            saved.put(NativePowerCodec.TAG_KEY, NativePowerCodec.write(data.hg$getPowers()));
        }
    }

    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        Tag encoded = saved.get(NativePowerCodec.TAG_KEY);
        if (encoded == null) return;
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("Native powers are not a compound");
            var state = NativePowerCodec.read(tag);
            if (!state.hunterId().equals(profile.hunterId)) throw new IllegalArgumentException("Native power identity mismatch");
            carrier(profile).hg$setPowers(state);
            carrier(profile).hg$setQuarantinedPowers(null);
        } catch (RuntimeException invalid) {
            quarantine(profile, encoded, invalid);
        }
    }

    private static void quarantine(SocietyHunterProfile profile, Tag encoded, RuntimeException reason) {
        var data = carrier(profile);
        data.hg$setPowers(null);
        data.hg$setQuarantinedPowers(encoded.copy());
        LogUtils.getLogger().error("Hunters & Gates disabled powers for native hunter {}: {}. Preserving its saved extension.",
                profile.hunterId, reason.getMessage());
    }
}
