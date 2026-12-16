package com.huntersandgates.society;

import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchWorldSettings;
import com.huntersandgates.monarch.NativeVesselClaimView;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.policy.PowerSelection;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.util.VesselClaimSavedData;

/** Optional Society integration. Candidate evidence lives only in the exact saved character, never a presence tag. */
public final class NativeSocietyMonarchAccess {
    private NativeSocietyMonarchAccess() {}
    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) { return (NativeGrowthCarrier) (Object) profile; }

    private static HunterSocietySavedData cachedOwner(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return null;
        // Native profile loading recalculates power before DimensionDataStorage publishes its owner.
        // Looking that owner up through get() here recursively opens the same file. Authentication is
        // read-only: an object still being decoded cannot be an authoritative registered character.
        Object storage = server.overworld().getDataStorage();
        if (!(storage instanceof WorkshopDataStorageAccessor access)) return null;
        HunterSocietySavedData result = null;
        for (var saved : access.huntersgates$cachedData().values()) {
            if (!(saved instanceof HunterSocietySavedData society)) continue;
            if (result != null && result != society) return null;
            result = society;
        }
        return result;
    }

    static HunterSocietySavedData owner(MinecraftServer server, SocietyHunterProfile profile) {
        if (profile == null || profile.hunterId == null) return null;
        var saved = cachedOwner(server);
        return saved != null && saved.getHunterProfile(profile.hunterId) == profile ? saved : null;
    }

    public static Optional<String> identity(HunterEntity hunter) {
        var profile = profile(hunter);
        return profile == null ? Optional.empty() : identity(hunter.getServer(), profile);
    }

    static SocietyHunterProfile profile(HunterEntity hunter) {
        if (hunter == null || hunter.getServer() == null || !hunter.getServer().isSameThread()
                || !hunter.isAlive() || hunter.isRemoved() || !HunterPresenceManager.isSocietyCombatant(hunter)
                || !(hunter.level() instanceof ServerLevel level) || level.getEntity(hunter.getUUID()) != hunter) return null;
        var saved = cachedOwner(hunter.getServer());
        if (saved == null) return null;
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        if (owner(hunter.getServer(), profile) != saved || !hunter.getUUID().equals(profile.presenceEntityId))
            return null;
        return livingIdentity(saved, profile) ? profile : null;
    }

    // A saved sovereign can authenticate history even when no living body can exercise the title.
    static boolean livingIdentity(HunterSocietySavedData saved, SocietyHunterProfile profile) {
        return profile != null && profile.status != HunterLifeStatus.DEAD && eligibleIdentity(saved, profile);
    }

    public static Optional<String> identity(MinecraftServer server, SocietyHunterProfile profile) {
        // Identity is earned ownership, independent of future-acquisition settings or activity/retirement.
        // Lifecycle and world-mode restrictions belong to observeCareer and native combat admission.
        if (owner(server, profile) == null) return Optional.empty();
        var carrier = carrier(profile);
        var state = carrier.hg$getMonarch();
        if (carrier.hg$getQuarantinedMonarch() != null || state == null || !state.hunterId().equals(profile.hunterId)
                || state.stage() != NativeMonarchState.Stage.SOVEREIGN
                || NpcMonarchEligibility.conflictsWithGrowth(profile.hunterId, carrier.hg$getGrowth(), state)
                || state.monarchId().equals("shadow") && state.retainers().isEmpty()
                || !MonarchNativeAccess.npcKitBlocker(state.monarchId()).isEmpty()) return Optional.empty();
        return MonarchRoster.byId(state.monarchId()).flatMap(MonarchNativeAccess::claimKey)
                .filter(key -> MonarchNativeAccess.holdsClaim(server, profile.hunterId, key)).map(key -> state.monarchId());
    }

    public static Optional<NativeMonarchState> candidate(MinecraftServer server, SocietyHunterProfile profile) {
        if (owner(server, profile) == null || carrier(profile).hg$getQuarantinedMonarch() != null) return Optional.empty();
        return Optional.ofNullable(carrier(profile).hg$getMonarch());
    }

    /** Called after settled native career outcomes. A candidate gains no System, stat bonus, job or Authority. */
    public static boolean observeCareer(MinecraftServer server, SocietyHunterProfile profile) {
        var saved = owner(server, profile);
        if (saved == null) return false;
        var carrier = carrier(profile);
        if (carrier.hg$getQuarantinedMonarch() != null) return false;
        var previous = carrier.hg$getMonarch();
        boolean permitted = progressionPermitted(server, saved, profile);
        try {
            if (previous != null && !previous.hunterId().equals(profile.hunterId))
                throw new IllegalArgumentException("Monarch owner mismatch");
            // A mixed checkpoint is not a vacancy. Keep both records intact for reconciliation.
            if (NpcMonarchEligibility.conflictsWithGrowth(profile.hunterId, carrier.hg$getGrowth(), previous))
                return false;
            if (previous == null) {
                if (!permitted || !MonarchWorldSettings.mode(server).autonomousNpcs()
                        || !NativeMonarchState.selected(server.overworld().getSeed(), profile.hunterId,
                            MonarchWorldSettings.rules(server).candidateChancePerMillion())) return false;
                var powers = carrier.hg$getPowers();
                var definition = MonarchRoster.definitions().stream()
                        .filter(d -> !d.npcFamilyId().isEmpty())
                        .filter(d -> familyPermitted(server, profile, d))
                        .sorted(Comparator.comparingInt(d -> (profile.hunterId.toString()+":"+d.id()).hashCode())).findFirst();
                if (definition.isEmpty()) return false;
                carrier.hg$setMonarch(NativeMonarchState.candidate(profile.hunterId, definition.get().id(),
                        profile.trainingSessions, profile.raids, profile.wins));
                saved.setDirty(); return true;
            }
            boolean familyPermitted = permitted && MonarchRoster.byId(previous.monarchId())
                    .filter(d -> familyPermitted(server, profile, d)).isPresent();
            var next = familyPermitted ? previous.observe(profile.trainingSessions, profile.raids, profile.wins)
                    : previous.checkpoint(profile.trainingSessions, profile.raids, profile.wins);
            boolean claimRecovered = false;
            // One native ledger owns both player and NPC slots. Prepare the immutable character transition
            // before claiming, and never move a different native claim already belonging to this Hunter.
            if (familyPermitted && next.stage() == NativeMonarchState.Stage.TRIAL_COMPLETE
                    && ascensionBlocker(server, profile, next).isEmpty()) {
                var sovereign = next.ascend();
                var definition = MonarchRoster.byId(next.monarchId()).orElseThrow();
                var key = MonarchNativeAccess.claimKey(definition).orElseThrow();
                var claims = VesselClaimSavedData.get(server.overworld());
                // A prior native commit may have reached disk before this Hunter's earned transition.
                if (MonarchNativeAccess.holdsClaim(server, profile.hunterId, key)
                        || claims.tryClaim(key, profile.hunterId, claimLimit(server))) next = sovereign;
            }
            // Native and Society saved data are separate files. A previously earned sovereign may repair a
            // missing same-identity claim after an interrupted save, under the same current admission limits.
            else if (familyPermitted && next.stage() == NativeMonarchState.Stage.SOVEREIGN
                    && ascensionBlocker(server, profile, next).isEmpty()) {
                var key = MonarchNativeAccess.claimKey(MonarchRoster.byId(next.monarchId()).orElseThrow()).orElseThrow();
                if (!MonarchNativeAccess.holdsClaim(server, profile.hunterId, key))
                    claimRecovered = VesselClaimSavedData.get(server.overworld()).tryClaim(key, profile.hunterId, claimLimit(server));
            }
            if (next == previous && !claimRecovered) return false;
            carrier.hg$setMonarch(next);
            saved.setDirty(); return true;
        } catch (RuntimeException malformed) {
            var encoded = previous == null ? new CompoundTag() : NativeMonarchCodec.write(previous);
            quarantine(profile, encoded, malformed);
            saved.setDirty(); return true;
        }
    }

    private static boolean familyPermitted(MinecraftServer server, SocietyHunterProfile profile, MonarchRoster.Definition definition) {
        if (!NpcMonarchEligibility.permitsTitle(definition.id())) return false;
        // Candidacy follows the native class; world availability still governs this later job.
        String family = definition.npcFamilyId();
        var existing = carrier(profile).hg$getMonarch();
        boolean earned = existing != null && existing.stage() == NativeMonarchState.Stage.SOVEREIGN
                && existing.monarchId().equals(definition.id());
        return (earned || com.huntersandgates.release.Alpha1Profile.permitsNewNpcAdvancement(definition.id()))
                && com.huntersandgates.classes.HunterRole.fromSocietyClass(profile.hunterClass).isPresent() && !family.isEmpty()
                && PowerSelection.baseEligible(PowerPolicyServer.policy(server), PowerCatalog.get(), family, true)
                && !PowerPolicyServer.policy(server).family(family).reservePlayer();
    }

    private static boolean dynamicProgression(HunterSocietySavedData owner) {
        var settings = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot().settings();
        return settings == null || settings.plan().mode() != SocietyGenerationPlan.Mode.ORIGINAL || settings.dynamicProgression();
    }

    static boolean eligibleIdentity(HunterSocietySavedData saved, SocietyHunterProfile profile) {
        if (saved == null || saved.getPlayerProfile(profile.hunterId) != null) return false;
        var carrier = (SocietyServicesCarrier) (Object) saved;
        if (carrier.hg$getQuarantinedServices() != null) return false;
        var services = carrier.hg$getServices();
        return services != null && NpcMonarchEligibility.permitsCareer(profile.hunterId, services.life(), services.civic());
    }

    private static boolean progressionPermitted(MinecraftServer server, HunterSocietySavedData saved, SocietyHunterProfile profile) {
        var carrier = carrier(profile);
        return eligibleIdentity(saved, profile) && PowerPolicyServer.healthy(server) && MonarchWorldSettings.active(server)
                && dynamicProgression(saved) && MonarchWorldSettings.mode(server).allowsNpcs()
                && profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested && !profile.canonical
                && profile.injuryDaysRemaining <= 0 && profile.operationalState != HunterOperationalState.RECOVERING
                && carrier.hg$getGrowth() != null && carrier.hg$getGrowth().hunterId().equals(profile.hunterId)
                && carrier.hg$getQuarantinedGrowth() == null && carrier.hg$getPowers() != null
                && carrier.hg$getPowers().hunterId().equals(profile.hunterId)
                && carrier.hg$getQuarantinedPowers() == null && carrier.hg$getPendingPowers() == null
                && carrier.hg$getQuarantinedMonarch() == null;
    }

    /** Future research awards pause independently of already earned identity, traits and combat ownership. */
    public static boolean researchAllowed(HunterEntity hunter) {
        var profile = profile(hunter);
        return profile != null && hunter.isAlive() && !hunter.isRemoved()
                && progressionPermitted(hunter.getServer(), owner(hunter.getServer(), profile), profile)
                && identity(hunter.getServer(), profile).isPresent();
    }

    static boolean retainerAllowed(HunterEntity hunter, SocietyHunterProfile expected) {
        var profile = profile(hunter);
        if (profile == null || profile != expected || !hunter.isAlive() || hunter.isRemoved()
                || !progressionPermitted(hunter.getServer(), owner(hunter.getServer(), profile), profile)) return false;
        var state = carrier(profile).hg$getMonarch();
        var definition = MonarchRoster.byId("shadow").orElseThrow();
        return state != null && state.hunterId().equals(profile.hunterId) && state.monarchId().equals("shadow")
                && !NpcMonarchEligibility.conflictsWithGrowth(profile.hunterId, carrier(profile).hg$getGrowth(), state)
                && state.revision() < Long.MAX_VALUE && state.retainers().size() < NativeMonarchState.MAX_RETAINERS
                && MonarchNativeAccess.npcKitBlocker("shadow").isEmpty()
                && primaryMasterBlocker(hunter.getServer(), profile, definition).isEmpty();
    }

    static boolean recordRetainer(HunterEntity hunter, SocietyHunterProfile expected, NativeMonarchState.Retainer retainer) {
        if (!retainerAllowed(hunter, expected)) return false;
        var owner = owner(hunter.getServer(), expected);
        var previous = carrier(expected).hg$getMonarch();
        var next = previous.withRetainer(retainer);
        if (next == previous) return false;
        carrier(expected).hg$setMonarch(next); owner.setDirty();
        observeCareer(hunter.getServer(), expected);
        return true;
    }

    public static final class VoidRouteSnapshot {
        private final SocietyHunterProfile profile;
        private final NativeMonarchState state;
        private VoidRouteSnapshot(SocietyHunterProfile profile, NativeMonarchState state) { this.profile = profile; this.state = state; }
        public long revision() { return state.revision(); }
        public List<NativeMonarchState.Waypoint> waypoints() { return state.waypoints(); }
    }

    public static Optional<VoidRouteSnapshot> voidRoutes(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null || !identity(hunter.getServer(), profile).filter("void"::equals).isPresent()) return Optional.empty();
        return Optional.of(new VoidRouteSnapshot(profile, carrier(profile).hg$getMonarch()));
    }

    /** The paid Void runtime owns invocation admission; this compare-and-set only mutates that exact saved sovereign. */
    public static boolean updateVoidRoutes(HunterEntity hunter, VoidRouteSnapshot expected, List<NativeMonarchState.Waypoint> waypoints) {
        var profile = profile(hunter);
        if (profile == null || expected == null || expected.profile != profile || waypoints == null
                || !PowerPolicyServer.healthy(hunter.getServer()) || expected.state != carrier(profile).hg$getMonarch()
                || expected.state.revision() == Long.MAX_VALUE
                || !identity(hunter.getServer(), profile).filter("void"::equals).isPresent()) return false;
        try {
            var next = expected.state.withWaypoints(waypoints);
            if (next != expected.state) { carrier(profile).hg$setMonarch(next); owner(hunter.getServer(), profile).setDirty(); }
            return true;
        } catch (IllegalArgumentException | NullPointerException invalid) { return false; }
    }

    /** Read-only qualification report. Career counters alone cannot bypass earned family mastery or native slots. */
    public static String ascensionBlocker(MinecraftServer server, SocietyHunterProfile profile, NativeMonarchState state) {
        var saved = owner(server, profile);
        if (!eligibleIdentity(saved, profile) || state == null || !state.hunterId().equals(profile.hunterId))
            return "An authenticated saved Hunter is required.";
        if (!NpcMonarchEligibility.permitsTitle(state.monarchId())) return "This advancement is reserved for players.";
        if (!PowerPolicyServer.healthy(server) || !MonarchWorldSettings.active(server)
                || !MonarchWorldSettings.mode(server).allowsNpcs()) return "NPC Monarch ascension is paused by world settings.";
        if (!dynamicProgression(saved)) return "Future Society progression is paused by world settings.";
        var carrier = carrier(profile);
        if (profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested || profile.canonical
                || profile.injuryDaysRemaining > 0 || profile.operationalState == HunterOperationalState.RECOVERING
                || carrier.hg$getQuarantinedMonarch() != null || carrier.hg$getQuarantinedGrowth() != null
                || carrier.hg$getQuarantinedPowers() != null || carrier.hg$getPendingPowers() != null
                || carrier.hg$getGrowth() == null || !carrier.hg$getGrowth().hunterId().equals(profile.hunterId)
                || carrier.hg$getPowers() == null)
            return "This Hunter is not eligible for ascension.";
        if (NpcMonarchEligibility.conflictsWithGrowth(profile.hunterId, carrier.hg$getGrowth(), state))
            return "The saved career records need reconciliation.";
        var definition = MonarchRoster.byId(state.monarchId()).orElse(null);
        if (definition == null) return "The saved Monarch identity is not registered in this roster.";
        if (state.stage() != NativeMonarchState.Stage.SOVEREIGN
                && !com.huntersandgates.release.Alpha1Profile.permitsNewNpcAdvancement(definition.id()))
            return "This new class advancement is reserved for a later release; existing career records are preserved.";
        String kit = MonarchNativeAccess.npcKitBlocker(state.monarchId());
        if (!kit.isEmpty()) return kit;
        String mastery = primaryMasterBlocker(server, profile, definition);
        if (!mastery.isEmpty()) return mastery;
        if (state.monarchId().equals("shadow") && state.retainers().isEmpty())
            return "Defeat an eligible hostile through this Hunter's real combat to earn the first Shadow retainer.";
        if (state.stage() == NativeMonarchState.Stage.CANDIDATE) return "Complete the earned career trial first.";
        if (state.revision() == Long.MAX_VALUE) return "Saved Monarch progression is exhausted and preserved.";
        var key = MonarchNativeAccess.claimKey(definition).orElse(null);
        Object claims = VesselClaimSavedData.get(server.overworld());
        if (key == null || !(claims instanceof NativeVesselClaimView view)) return "The native Monarch claim owner is unavailable.";
        if (view.hg$hasAnyClaim(profile.hunterId) && !view.hg$holdsClaim(key, profile.hunterId))
            return "This Hunter already owns a different native Vessel claim.";
        int limit = claimLimit(server);
        if (!view.hg$holdsClaim(key, profile.hunterId) && limit > 0
                && ((VesselClaimSavedData) claims).count(key) >= limit)
            return "This Monarch's native world slot already has a holder.";
        return "";
    }

    private static String primaryMasterBlocker(MinecraftServer server, SocietyHunterProfile profile, MonarchRoster.Definition definition) {
        String family = definition.npcFamilyId();
        var carrier = carrier(profile);
        var powers = carrier.hg$getPowers();
        if (powers == null || carrier.hg$getGrowth() == null) return "The Hunter's saved growth and power owners are unavailable.";
        if (family.isEmpty() || !powers.hunterId().equals(profile.hunterId)
                || com.huntersandgates.classes.HunterRole.fromSocietyClass(profile.hunterClass).isEmpty()
                || !PowerSelection.baseEligible(PowerPolicyServer.policy(server), PowerCatalog.get(), family, true)
                || PowerPolicyServer.policy(server).family(family).reservePlayer())
            return "An authenticated native class and available class advancement are required.";
        var earned = PowerMastery.fromNativeLevel(profile.level);
        var effective = PowerPolicyServer.policy(server).npcMasteryFor(family)
                .effective(earned, carrier.hg$getGrowth().nativeMasteryPotential());
        if (earned.ordinal() < PowerMastery.MASTER.ordinal() || effective.ordinal() < PowerMastery.MASTER.ordinal())
            return "Develop native class mastery to Master within the current NPC mastery rules.";
        return "";
    }

    private static int claimLimit(MinecraftServer server) {
        int nativeLimit = server.overworld().getGameRules().getInt(SololevelingModGameRules.SOLO_LEVELING_MONARCH_LIMIT);
        return MonarchWorldSettings.mode(server).unique() ? 1 : nativeLimit;
    }

    public static String status(MinecraftServer server, SocietyHunterProfile profile) {
        var candidate = candidate(server, profile);
        if (candidate.isEmpty()) return "No Monarch candidacy recorded.";
        var state = candidate.get();
        String name = MonarchRoster.byId(state.monarchId()).map(MonarchRoster.Definition::name).orElse(state.monarchId());
        if (state.stage() == NativeMonarchState.Stage.SOVEREIGN)
            return identity(server, profile).isPresent() ? name + ": earned sovereign identity and native world claim."
                    : name + ": earned identity preserved; its native claim or combat kit is currently unavailable.";
        String progress = name + " candidate: training " + state.trainingEarned() + "/" + NativeMonarchState.REQUIRED_TRAINING
                + ", raids " + state.raidsEarned() + "/" + NativeMonarchState.REQUIRED_RAIDS
                + ", wins " + state.winsEarned() + "/" + NativeMonarchState.REQUIRED_WINS + ".";
        return state.stage() == NativeMonarchState.Stage.CANDIDATE ? progress
                : progress + " Career trial complete. " + ascensionBlocker(server, profile, state);
    }

    public static String status(HunterEntity hunter) {
        var profile = profile(hunter);
        if (profile == null) return "No authenticated Society Hunter is selected.";
        var server = hunter.getServer();
        if (carrier(profile).hg$getQuarantinedMonarch() != null) return "Saved Monarch candidacy is unreadable and preserved; progression is paused.";
        return status(server, profile);
    }

    public static void preserveIdentity(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        if (existing == null || incoming == null || !existing.hunterId.equals(incoming.hunterId)) return;
        var from = carrier(existing); var to = carrier(incoming);
        if (from.hg$getMonarch() != null || from.hg$getQuarantinedMonarch() != null) {
            to.hg$setMonarch(from.hg$getMonarch());
            to.hg$setQuarantinedMonarch(from.hg$getQuarantinedMonarch());
        }
    }

    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var carrier = carrier(profile);
        if (carrier.hg$getQuarantinedMonarch() != null) saved.put(NativeMonarchCodec.TAG_KEY, carrier.hg$getQuarantinedMonarch().copy());
        else if (carrier.hg$getMonarch() != null) saved.put(NativeMonarchCodec.TAG_KEY, NativeMonarchCodec.write(carrier.hg$getMonarch()));
    }

    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var encoded = saved.get(NativeMonarchCodec.TAG_KEY);
        if (encoded == null) return;
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("Monarch state is not a compound");
            var state = NativeMonarchCodec.read(tag);
            if (!state.hunterId().equals(profile.hunterId)) throw new IllegalArgumentException("Monarch owner mismatch");
            carrier(profile).hg$setMonarch(state);
            carrier(profile).hg$setQuarantinedMonarch(null);
        } catch (RuntimeException invalid) { quarantine(profile, encoded, invalid); }
    }

    private static void quarantine(SocietyHunterProfile profile, Tag encoded, RuntimeException reason) {
        carrier(profile).hg$setMonarch(null);
        carrier(profile).hg$setQuarantinedMonarch(encoded);
        LogUtils.getLogger().warn("Preserved invalid Monarch candidacy for native Hunter {}: {}", profile.hunterId, reason.getMessage());
    }
}
