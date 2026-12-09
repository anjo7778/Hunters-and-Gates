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
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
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

    /** Stable canonical ownership for private disclosure, including ordinary witnesses. */
    public static UUID stableHunterId(HunterEntity hunter) {
        var profile=profile(hunter);return profile==null?null:profile.hunterId;
    }

    public static boolean soloHeld(SocietyHunterProfile profile){
        return (Object)profile instanceof com.huntersandgates.monarch.MonarchSoloNpcCarrier carrier&&carrier.hg$getSoloTrial()!=null;
    }
    public static boolean readyForSolo(HunterEntity hunter){
        var profile=profile(hunter);
        return profile!=null&&!soloHeld(profile)&&profile.isOperationallyIdle()&&profile.combatFatigue<=10
                &&hunter.getTarget()==null&&hunter.getHealth()>=hunter.getMaxHealth()*.9f
                &&!hunter.getPersistentData().hasUUID("hs_party_owner")&&com.huntersandgates.society.SocietyPowerAccess.eligible(hunter);
    }
    /** Respect the original combat owner's fresh retreat decision when a
     * wounded candidate can choose to abandon its own personal trial. */
    public static boolean withdrawingFromSolo(HunterEntity hunter){
        if(hunter==null||!hunter.isAlive()||hunter.isRemoved()
                ||hunter.getHealth()>hunter.getMaxHealth()*.35f||hunter.getTarget()==null)return false;
        var profile=profile(hunter);if(profile==null||!soloHeld(profile))return false;
        var tag=hunter.getPersistentData();
        return tag.getString(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_INTENT)
                    .equals(com.nexshey.huntersociety.combat.HunterCombatMovementManager.Intent.RETREAT.name())
                &&tag.getString(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_TARGET_ID)
                    .equals(hunter.getTarget().getUUID().toString())
                &&tag.contains(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_INTENT_UNTIL,Tag.TAG_LONG)
                &&tag.getLong(com.nexshey.huntersociety.combat.HunterCombatMovementManager.TAG_INTENT_UNTIL)>hunter.level().getGameTime();
    }
    /** Free only an authenticated, permanently DEAD NPC's exact original
     * native slot. Historical records stay with that NPC; no identity, army,
     * Authority, resources or disclosure is copied to another character. */
    public static void releasePermanentlyDeadClaims(MinecraftServer server){
        var saved=cachedOwner(server);if(saved==null)return;
        var claims=VesselClaimSavedData.get(server.overworld());
        if(!((Object)claims instanceof NativeVesselClaimView view))return;
        var eligible=new java.util.LinkedHashMap<UUID,String>();
        for(var definition:MonarchRoster.definitions()){
            var key=MonarchNativeAccess.claimKey(definition).orElse(null);if(key==null)continue;
            for(var id:view.hg$claimHolders(key)){
                var profile=saved.getHunterProfile(id);
                if(profile==null||!id.equals(profile.hunterId)||owner(server,profile)!=saved||profile.status!=HunterLifeStatus.DEAD
                        ||server.getPlayerList().getPlayer(id)!=null||!view.hg$claimKeys(id).equals(java.util.Set.of(key)))continue;
                var state=candidate(server,profile).orElse(null);
                if(state!=null&&state.hunterId().equals(id)&&state.monarchId().equals(definition.id())
                        &&state.stage()==NativeMonarchState.Stage.SOVEREIGN)eligible.put(id,key);
            }
        }
        if(eligible.isEmpty())return;
        // Persist the native permanent-death owner before reopening its slot.
        // A crash before release leaves the old claim for a later reconciliation.
        saved.setDirty();server.overworld().getDataStorage().save();
        for(var entry:eligible.entrySet()){
            var profile=saved.getHunterProfile(entry.getKey());
            if(profile==null||profile.status!=HunterLifeStatus.DEAD
                    ||!view.hg$claimKeys(entry.getKey()).equals(java.util.Set.of(entry.getValue())))continue;
            claims.release(entry.getKey());
            LogUtils.getLogger().info("HG_MONARCH_NPC_SLOT_REOPENED holder={} native_claim={} permanent_death=true",
                    entry.getKey(),entry.getValue());
        }
        server.overworld().getDataStorage().save();
    }
    /** Preparation preference only: an authenticated attuned candidate may
     * spend its own existing recovery gear before another permitted trial.
     * Item ownership, finite charges, cooldowns and actual healing stay with
     * the original artifact owner. This never heals or admits the character. */
    public static boolean recoveringForSolo(HunterEntity hunter){
        if(hunter==null)return false;
        var profile=profile(hunter);
        if(profile==null||soloHeld(profile)||!profile.isOperationallyIdle()||hunter.getTarget()!=null
                ||!hunter.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)
                ||hunter.getHealth()<=0||hunter.getHealth()>=hunter.getMaxHealth()*.9f
                ||hunter.getPersistentData().hasUUID("hs_party_owner")||!SocietyPowerAccess.eligible(hunter))return false;
        if(PowerPolicyServer.policy(hunter.getServer()).monarchs().mode()!=com.huntersandgates.monarch.MonarchRules.Mode.LIVING_WORLD)return false;
        var identity=identity(hunter).orElse(null);if(identity==null)return false;
        var holder=PowerHolder.nativeHunter(profile.hunterId);
        var ledger=PowerPolicyServer.authorityLedger(hunter.getServer());
        var progress=ledger.progress(holder,identity).orElse(null);
        if(progress==null||progress.stage()==com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE)return false;
        var next=progress.stage()==com.huntersandgates.policy.AuthorityLedger.Stage.ATTUNED
                ?com.huntersandgates.policy.AuthorityLedger.Stage.PARTIAL:com.huntersandgates.policy.AuthorityLedger.Stage.COMPLETE;
        return ledger.settings().permits(holder,identity,next)&&com.huntersandgates.monarch.MonarchAuthorityProof.qualified(
                ledger,holder,identity,com.huntersandgates.policy.AuthorityLedger.Stage.ATTUNED);
    }
    public static void holdSolo(HunterEntity hunter,UUID instance,boolean hold){
        var profile=profile(hunter);
        if(profile==null||!((Object)profile instanceof com.huntersandgates.monarch.MonarchSoloNpcCarrier carrier))throw new IllegalStateException("Original solo profile unavailable");
        if(hold){
            if(soloHeld(profile))throw new IllegalStateException("Original profile is already reserved");
            var tag=new CompoundTag();tag.putUUID("instance",instance);tag.putUUID("body",hunter.getUUID());
            carrier.hg$setSoloTrial(tag);hunter.getPersistentData().putUUID("huntersgates_solo_trial",instance);
        }else{
            var tag=carrier.hg$getSoloTrial();
            if(tag==null)return;
            if(!(tag instanceof CompoundTag saved)||!saved.hasUUID("instance")||!instance.equals(saved.getUUID("instance"))
                    ||!saved.hasUUID("body")||!hunter.getUUID().equals(saved.getUUID("body")))throw new IllegalStateException("Original return reservation changed");
            carrier.hg$setSoloTrial(null);hunter.getPersistentData().remove("huntersgates_solo_trial");
        }
        var saved=owner(hunter.getServer(),profile);if(saved!=null)saved.setDirty();
    }
    /** Release by the saved original owner even after the active presence has died.
     * Unknown or changed reservations remain untouched for recovery; no profile is recreated. */
    public static boolean releaseSolo(HunterEntity hunter,com.huntersandgates.policy.PowerHolder holder,UUID instance){
        if(hunter==null||hunter.getServer()==null||!hunter.getServer().isSameThread()||holder==null||!holder.npc())return false;
        var journal=com.huntersandgates.monarch.MonarchSoloTrialSavedData.get(hunter.getServer());
        var visit=journal.state().visits().get(instance);
        if(!journal.healthy()||visit==null||!visit.holder().equals(holder)||!visit.body().equals(hunter.getUUID()))return false;
        var data=cachedOwner(hunter.getServer());if(data==null)return false;
        var profile=data.getHunterProfile(holder.id());
        if(profile==null)return false;
        {
            if(!((Object)profile instanceof com.huntersandgates.monarch.MonarchSoloNpcCarrier carrier))return false;
            var tag=carrier.hg$getSoloTrial();
            if(tag!=null){
                if(!(tag instanceof CompoundTag saved)||!saved.hasUUID("instance")||!instance.equals(saved.getUUID("instance"))
                        ||!saved.hasUUID("body")||!hunter.getUUID().equals(saved.getUUID("body")))return false;
                carrier.hg$setSoloTrial(null);data.setDirty();
            }
        }
        var physical=hunter.getPersistentData();
        if(physical.hasUUID("huntersgates_solo_trial")&&instance.equals(physical.getUUID("huntersgates_solo_trial")))
            physical.remove("huntersgates_solo_trial");
        return true;
    }
    public static void checkpointSolo(HunterEntity hunter){
        var profile=profile(hunter);if(profile==null||!soloHeld(profile))return;
        double x=profile.presenceX,y=profile.presenceY,z=profile.presenceZ;float yaw=profile.presenceYaw;
        try{com.huntersandgates.society.mixin.CityHunterPresenceInvoker.hg$save(profile,hunter,hunter.level().getGameTime());}
        finally{profile.presenceX=x;profile.presenceY=y;profile.presenceZ=z;profile.presenceYaw=yaw;}
        var saved=owner(hunter.getServer(),profile);if(saved!=null)saved.setDirty();
    }
    /** A real safe-spawn rescue updates the actual physical presence anchor through its native owner. */
    public static void checkpointSafeReturn(HunterEntity hunter){
        var profile=profile(hunter);
        if(profile==null||!soloHeld(profile)||!hunter.isAlive()||!hunter.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD))return;
        com.huntersandgates.society.mixin.CityHunterPresenceInvoker.hg$save(profile,hunter,hunter.level().getGameTime());
        var saved=owner(hunter.getServer(),profile);if(saved!=null)saved.setDirty();
    }

    public static void refreshDisclosure(HunterEntity hunter) {
        var profile=profile(hunter);
        if(profile!=null)NativeSocietyPresentationBridge.refreshNameplate(hunter,profile);
    }

    /** A character may expose its power under pressure; disciplined low-profile characters do not. */
    public static void considerDisclosure(HunterEntity hunter) {
        var profile=profile(hunter);
        var id=com.huntersandgates.monarch.MonarchDisclosure.identity(hunter).orElse(null);
        if(profile==null||id==null)return;
        var data=com.huntersandgates.monarch.MonarchDisclosureSavedData.get(hunter.getServer());
        if(!data.healthy())return;
        var entry=data.state().entry(id);if(entry.manual())return;
        var target=hunter.getTarget();
        boolean reveal=profile.ambition>=70&&profile.discipline<50
                &&target!=null&&target.isAlive()&&hunter.getHealth()<hunter.getMaxHealth()*.5f
                &&com.huntersandgates.society.SocietyPowerAccess.validTarget(hunter,target);
        if(reveal!=entry.revealed())com.huntersandgates.monarch.MonarchDisclosure.choose(hunter,reveal,false);
    }

    static SocietyHunterProfile profile(HunterEntity hunter) {
        if (hunter == null || hunter.getServer() == null || !hunter.getServer().isSameThread()
                || !HunterPresenceManager.isSocietyCombatant(hunter)) return null;
        var saved = cachedOwner(hunter.getServer());
        if (saved == null) return null;
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        return owner(hunter.getServer(), profile) == saved ? profile : null;
    }

    public static Optional<String> identity(MinecraftServer server, SocietyHunterProfile profile) {
        // Identity is earned ownership, independent of future-acquisition settings or activity/retirement.
        // Lifecycle and world-mode restrictions belong to observeCareer and native combat admission.
        if (owner(server, profile) == null) return Optional.empty();
        var carrier = carrier(profile);
        var state = carrier.hg$getMonarch();
        if (carrier.hg$getQuarantinedMonarch() != null || state == null || !state.hunterId().equals(profile.hunterId)
                || state.stage() != NativeMonarchState.Stage.SOVEREIGN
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
            if (previous == null) {
                if (!permitted || !MonarchWorldSettings.mode(server).autonomousNpcs()
                        || !NativeMonarchState.selected(server.overworld().getSeed(), profile.hunterId,
                            MonarchWorldSettings.rules(server).candidateChancePerMillion())) return false;
                var powers = carrier.hg$getPowers();
                var definition = MonarchRoster.definitions().stream()
                        .filter(d -> !d.npcFamilyId().isEmpty())
                        .filter(d -> familyPermitted(server, powers, d))
                        .sorted(Comparator.comparing(MonarchRoster.Definition::id)).findFirst();
                if (definition.isEmpty()) return false;
                carrier.hg$setMonarch(NativeMonarchState.candidate(profile.hunterId, definition.get().id(),
                        profile.trainingSessions, profile.raids, profile.wins));
                saved.setDirty(); return true;
            }
            if (!previous.hunterId().equals(profile.hunterId)) throw new IllegalArgumentException("Monarch owner mismatch");
            boolean familyPermitted = permitted && MonarchRoster.byId(previous.monarchId())
                    .filter(d -> familyPermitted(server, carrier.hg$getPowers(), d)).isPresent();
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
                if (claims.tryClaim(key, profile.hunterId, claimLimit(server))) next = sovereign;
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

    private static boolean familyPermitted(MinecraftServer server, NativePowerState powers, MonarchRoster.Definition definition) {
        // A supporting family cannot substitute for, or bank history through, a restricted primary.
        String family = definition.npcFamilyId();
        return powers != null && !family.isEmpty() && (powers.portfolio().owns(family) || powers.familyId().equals(family))
                && PowerSelection.baseEligible(PowerPolicyServer.policy(server), PowerCatalog.get(), family, true)
                && !PowerPolicyServer.policy(server).family(family).reservePlayer();
    }

    private static boolean dynamicProgression(HunterSocietySavedData owner) {
        var settings = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot().settings();
        return settings == null || settings.plan().mode() != SocietyGenerationPlan.Mode.ORIGINAL || settings.dynamicProgression();
    }

    private static boolean progressionPermitted(MinecraftServer server, HunterSocietySavedData saved, SocietyHunterProfile profile) {
        var carrier = carrier(profile);
        return saved != null && PowerPolicyServer.healthy(server) && MonarchWorldSettings.active(server)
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
                && state.revision() < Long.MAX_VALUE && state.retainers().size() < state.army().rosterCapacity()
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
        if (owner(server, profile) == null || state == null || !state.hunterId().equals(profile.hunterId))
            return "An authenticated saved Hunter is required.";
        if (!PowerPolicyServer.healthy(server) || !MonarchWorldSettings.active(server)
                || !MonarchWorldSettings.mode(server).allowsNpcs()) return "NPC Monarch ascension is paused by world settings.";
        if (!dynamicProgression(owner(server, profile))) return "Future Society progression is paused by world settings.";
        var carrier = carrier(profile);
        if (profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested || profile.canonical
                || profile.injuryDaysRemaining > 0 || profile.operationalState == HunterOperationalState.RECOVERING
                || carrier.hg$getQuarantinedMonarch() != null || carrier.hg$getQuarantinedGrowth() != null
                || carrier.hg$getQuarantinedPowers() != null || carrier.hg$getPendingPowers() != null
                || carrier.hg$getGrowth() == null || !carrier.hg$getGrowth().hunterId().equals(profile.hunterId)
                || carrier.hg$getPowers() == null)
            return "This Hunter is not eligible for ascension.";
        var definition = MonarchRoster.byId(state.monarchId()).orElse(null);
        if (definition == null) return "The saved Monarch identity is not registered in this roster.";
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
        var progress = powers.portfolio().families().get(family);
        if (family.isEmpty() || progress == null || !powers.hunterId().equals(profile.hunterId)
                || !PowerPolicyServer.ownedFamilies(server, PowerHolder.nativeHunter(profile.hunterId)).contains(family)
                || !PowerSelection.baseEligible(PowerPolicyServer.policy(server), PowerCatalog.get(), family, true)
                || PowerPolicyServer.policy(server).family(family).reservePlayer())
            return "The Monarch's primary family must be owned and available to this Hunter.";
        var effective = PowerPolicyServer.policy(server).npcMasteryFor(family)
                .effective(progress.earned(), carrier.hg$getGrowth().nativeMasteryPotential());
        if (progress.earned().ordinal() < PowerMastery.MASTER.ordinal() || effective.ordinal() < PowerMastery.MASTER.ordinal())
            return "Earn Master mastery in the Monarch's primary family within the current NPC mastery rules.";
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
        if (hunter == null || hunter.getServer() == null || !hunter.getServer().isSameThread()
                || !HunterPresenceManager.isSocietyCombatant(hunter)) return "No authenticated Society Hunter is selected.";
        var server = hunter.getServer();
        var saved = cachedOwner(server);
        if (saved == null) return "No authenticated Society Hunter is selected.";
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        if (owner(server, profile) == null) return "No authenticated Society Hunter is selected.";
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
