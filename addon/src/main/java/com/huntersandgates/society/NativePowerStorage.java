package com.huntersandgates.society;

import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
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

    /** Bootstrap import includes offscreen native characters, without enrolling or drawing powers. */
    public static void observeExistingHoldings(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return;
        for (var profile : HunterSocietySavedData.get(server.overworld()).allHunterProfiles()) {
            var owner = carrier(profile);
            var state = owner.hg$getPowers();
            if (state == null && owner.hg$getPendingPowers() != null) state = owner.hg$getPendingPowers().powers();
            if(state!=null){
                var families=state.portfolio().families().isEmpty()?java.util.Set.of(state.familyId()):state.portfolio().families().keySet();
                for(var family:families)PowerPolicyServer.observeExisting(server,PowerHolder.nativeHunter(profile.hunterId),family);
            }
        }
    }

    /** Preserve old entity data before native reconciliation can discard it, without enrolling growth. */
    public static void captureLegacy(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null) return;
        var owner = carrier(profile);
        if (owner.hg$getPowers() != null || owner.hg$getQuarantinedPowers() != null
                || owner.hg$getPendingPowers() != null) return;
        var legacy = hunter.getPersistentData();
        var original = new CompoundTag();
        for (String key : legacy.getAllKeys()) {
            if (key.equals(LEGACY_FAMILY) || key.equals(LEGACY_POTENTIAL) || key.startsWith(LEGACY_COOLDOWN_PREFIX)) {
                original.put(key, legacy.get(key).copy());
            }
        }
        if (original.isEmpty()) return;
        try {
            String family = null;
            if (original.contains(LEGACY_FAMILY)) {
                if (!original.contains(LEGACY_FAMILY, Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid legacy family type");
                family = original.getString(LEGACY_FAMILY);
            }
            // Unknown-but-well-formed families remain saved and disabled; catalog changes do not reroll them.
            long now = hunter.getServer().overworld().getGameTime();
            long nativeNow = hunter.level().getGameTime();
            if (now < 0 || nativeNow < 0) throw new IllegalArgumentException("Invalid legacy cooldown clock");
            var ready = new LinkedHashMap<String, Long>();
            for (String key : original.getAllKeys()) {
                if (!key.startsWith(LEGACY_COOLDOWN_PREFIX)) continue;
                if (!original.contains(key, Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid legacy cooldown type");
                long until = NativePowerMigration.overworldDeadline(original.getLong(key), nativeNow, now);
                if (until > 0) ready.put(key.substring(LEGACY_COOLDOWN_PREFIX.length()), until);
            }
            HumanRank previous = null;
            if (original.contains(LEGACY_POTENTIAL)) {
                if (!original.contains(LEGACY_POTENTIAL, Tag.TAG_STRING)) throw new IllegalArgumentException("Invalid legacy potential type");
                previous = HumanRank.valueOf(original.getString(LEGACY_POTENTIAL));
            }
            var pending = family == null
                    ? NativePowerMigration.unassigned(profile.hunterId, ready, previous)
                    : new NativePowerMigration(new NativePowerState(profile.hunterId, family, 0, ready), previous);
            owner.hg$setPendingPowers(pending);
            dirty(hunter);
        } catch (RuntimeException invalid) {
            original.putInt("schema", -1);
            original.putString("reason", "invalid_legacy_power_profile");
            quarantine(profile, original, invalid);
            dirty(hunter);
        }
        var pending = owner.hg$getPendingPowers();
        if (pending != null && pending.hasFamily()) {
            // This physical entity is proven to belong to the native character by profile(hunter).
            PowerPolicyServer.transferEntityToNative(hunter.getServer(), hunter.getUUID(),
                    profile.hunterId, pending.powers().familyId());
            PowerPolicyServer.observeExisting(hunter.getServer(), PowerHolder.nativeHunter(profile.hunterId),
                    pending.powers().familyId());
        }
        bindPending(profile);
    }

    /** Bind only an initialized native character; a staged assignment always wins over later entities. */
    public static void ensure(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null) return;
        captureLegacy(hunter);
        bindPending(profile);
        var owner = carrier(profile);
        if (owner.hg$getPowers() != null) {
            PowerPolicyServer.observeExisting(hunter.getServer(), PowerHolder.nativeHunter(profile.hunterId),
                    owner.hg$getPowers().familyId());
            NativeSocietyPowerBridge.observeMastery(profile);
            return;
        }
        if (owner.hg$getQuarantinedPowers() != null
                || owner.hg$getPendingPowers() != null
                || owner.hg$getGrowth() == null || owner.hg$getQuarantinedGrowth() != null) return;
        var acquired = PowerPolicyServer.acquireInitial(hunter.getServer(), PowerHolder.nativeHunter(profile.hunterId),
                family -> NativeSocietyGuardBridge.canAcquireFamily(profile, family));
        if (acquired.isEmpty()) return;
        owner.hg$setPowers(NativePowerState.fresh(profile.hunterId,acquired.get()));
        NativeSocietyPowerBridge.observeMastery(profile);
        dirty(hunter);
    }

    /** Normal enrollment consumes migration before any offscreen earned-growth observation. */
    public static boolean bindPending(SocietyHunterProfile profile) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (profile == null || server == null || !server.isSameThread()) return false;
        var savedData = HunterSocietySavedData.get(server.overworld());
        if (savedData.getHunterProfile(profile.hunterId) != profile) return false;
        var owner = carrier(profile);
        var pending = owner.hg$getPendingPowers();
        if (pending == null || owner.hg$getPowers() != null || owner.hg$getQuarantinedPowers() != null
                || owner.hg$getGrowth() == null || owner.hg$getQuarantinedGrowth() != null) return false;
        boolean changed = false;
        try {
            if (!pending.hunterId().equals(profile.hunterId)) {
                throw new IllegalArgumentException("Pending native power identity mismatch");
            }
            var growth = owner.hg$getGrowth();
            if (pending.previousPotential() != null) {
                // A previously earned character record remains authoritative.
                growth = growth.inheritInitialPotential(pending.previousPotential());
                owner.hg$setGrowth(growth);
                // The initial ceiling must be consumed before earned growth, even with no eligible family.
                pending = pending.withoutPreviousPotential();
                owner.hg$setPendingPowers(pending);
                changed = true;
            }
            if (!pending.hasFamily()) {
                var acquired = PowerPolicyServer.acquireInitial(server, PowerHolder.nativeHunter(profile.hunterId),
                        family -> NativeSocietyGuardBridge.canAcquireFamily(profile, family));
                if (acquired.isEmpty()) {
                    if (changed) savedData.setDirty();
                    return changed;
                }
                pending = pending.withFamily(acquired.get());
            }
            PowerPolicyServer.observeExisting(server, PowerHolder.nativeHunter(profile.hunterId), pending.powers().familyId());
            owner.hg$setPowers(pending.powers());
            owner.hg$setPendingPowers(null);
            NativeSocietyPowerBridge.observeMastery(profile);
        } catch (RuntimeException invalid) {
            quarantine(profile, NativePowerCodec.writeMigration(pending), invalid);
        }
        savedData.setDirty();
        return true;
    }

    /** Mutations happen only on the owning server; callers commit this together with native fatigue. */
    public static void setState(HunterEntity hunter, NativePowerState state) {
        var profile = profile(hunter);
        if (profile == null || state == null || !state.hunterId().equals(profile.hunterId)) {
            throw new IllegalArgumentException("Native power identity mismatch");
        }
        var owner = carrier(profile);
        if (owner.hg$getQuarantinedPowers() != null) throw new IllegalStateException("Native powers are quarantined");
        if (owner.hg$getPendingPowers() != null) throw new IllegalStateException("Native legacy powers await binding");
        if (owner.hg$getPowers() == null || !owner.hg$getPowers().familyId().equals(state.familyId())) {
            throw new IllegalStateException("Resource updates cannot acquire or replace a native power family");
        }
        if (state.earnedMastery().ordinal() < owner.hg$getPowers().earnedMastery().ordinal()) {
            throw new IllegalStateException("Resource updates cannot erase earned native mastery");
        }
        if(!state.portfolio().preserves(owner.hg$getPowers().portfolio())){
            throw new IllegalStateException("Resource updates cannot erase or roll back acquired power progression");
        }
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
        if (from.hg$getPowers() != null || from.hg$getPendingPowers() != null || from.hg$getQuarantinedPowers() != null) {
            to.hg$setPowers(from.hg$getPowers());
            to.hg$setPendingPowers(from.hg$getPendingPowers());
            to.hg$setQuarantinedPowers(from.hg$getQuarantinedPowers() == null ? null : from.hg$getQuarantinedPowers().copy());
        }
    }

    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var data = carrier(profile);
        if (data.hg$getQuarantinedPowers() != null) {
            saved.put(NativePowerCodec.TAG_KEY, data.hg$getQuarantinedPowers().copy());
        } else if (data.hg$getPowers() != null) {
            saved.put(NativePowerCodec.TAG_KEY, NativePowerCodec.write(data.hg$getPowers()));
        } else if (data.hg$getPendingPowers() != null) {
            saved.put(NativePowerCodec.TAG_KEY, NativePowerCodec.writeMigration(data.hg$getPendingPowers()));
        }
    }

    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        Tag encoded = saved.get(NativePowerCodec.TAG_KEY);
        if (encoded == null) return;
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("Native powers are not a compound");
            var pending = tag.contains("migration") ? NativePowerCodec.readMigration(tag) : null;
            var state = pending == null ? NativePowerCodec.read(tag) : null;
            var identity = pending == null ? state.hunterId() : pending.hunterId();
            if (!identity.equals(profile.hunterId)) throw new IllegalArgumentException("Native power identity mismatch");
            carrier(profile).hg$setPowers(pending == null ? state : null);
            carrier(profile).hg$setPendingPowers(pending);
            carrier(profile).hg$setQuarantinedPowers(null);
        } catch (RuntimeException invalid) {
            quarantine(profile, encoded, invalid);
        }
    }

    private static void quarantine(SocietyHunterProfile profile, Tag encoded, RuntimeException reason) {
        var data = carrier(profile);
        data.hg$setPowers(null);
        data.hg$setPendingPowers(null);
        data.hg$setQuarantinedPowers(encoded.copy());
        LogUtils.getLogger().error("Hunters & Gates disabled powers for native hunter {}: {}. Preserving its saved extension.",
                profile.hunterId, reason.getMessage());
    }
}
