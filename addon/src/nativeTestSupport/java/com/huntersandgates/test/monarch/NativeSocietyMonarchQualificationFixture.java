package com.huntersandgates.test.monarch;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerPortfolio;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeMonarchState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.NativeSocietyMonarchAccess;
import com.huntersandgates.society.NativeSocietyShadowRetainers;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.VesselClaimSavedData;

/**
 * Optional, disposable native test setup shared by GameTests and the integrated client.
 * The caller supplies a real saved Hunter with an actual native class and native Master-level preconditions.
 * Career observations, a Shadow's hostile defeat, native selection limits and world claims are real.
 * This is not a production grant API or a progression-playthrough claim.
 */
public final class NativeSocietyMonarchQualificationFixture {
    private NativeSocietyMonarchQualificationFixture() {}

    /** Suppress alternative jobs through real disposable-world controls, retaining every target rule. */
    public static com.huntersandgates.policy.PowerPolicy restrictOtherAdvancements(
            com.huntersandgates.policy.PowerPolicy policy,String monarch){
        require(MonarchRoster.byId(monarch).isPresent(),"A registered target job is required");
        var rules=new LinkedHashMap<>(policy.families());
        for(var other:MonarchRoster.definitions())if(!other.id().equals(monarch)){
            var prior=rules.get(other.npcFamilyId());
            if(prior!=null)rules.put(other.npcFamilyId(),new com.huntersandgates.policy.PowerPolicy.FamilyRule(
                    com.huntersandgates.policy.PowerPolicy.Availability.DISABLED,prior.rarity(),
                    prior.playerWeight(),prior.npcWeight(),prior.npcOptIn(),false,prior.npcMastery()));
        }
        return new com.huntersandgates.policy.PowerPolicy(rules,policy.playerPools(),policy.npcPools(),
                policy.npcMastery(),policy.playerStart(),policy.monarchs());
    }

    public static Map<String, Object> qualify(HunterEntity hunter, String monarch) {
        var server = hunter.getServer();
        require(server != null && server.isSameThread(), "Native Monarch fixture requires the owning server thread");
        var saved = HunterSocietySavedData.get(server.overworld());
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        require(profile != null && saved.getHunterProfile(profile.hunterId) == profile && MonarchTechniques.npcReady(monarch),
                "A canonical saved Hunter and implemented Monarch kit are required");
        String family = MonarchRoster.byId(monarch).orElseThrow().npcFamilyId();
        var carrier=(NativeGrowthCarrier)(Object)profile;
        require(com.huntersandgates.classes.HunterRole.fromSocietyClass(profile.hunterClass).isPresent()
                        &&carrier.hg$getGrowth()!=null
                        &&PowerMastery.fromNativeLevel(profile.level).ordinal()>=PowerMastery.MASTER.ordinal()
                        &&PowerPolicyServer.policy(server).npcMasteryFor(family).effective(
                            PowerMastery.fromNativeLevel(profile.level),carrier.hg$getGrowth().nativeMasteryPotential())
                            .ordinal()>=PowerMastery.MASTER.ordinal(),
                "The caller must supply native class mastery within the existing world/potential cap");
        if (NativeSocietyMonarchAccess.identity(hunter).filter(monarch::equals).isPresent()) return evidence(hunter, monarch);
        var claims = VesselClaimSavedData.get(server.overworld());
        require((Object) claims instanceof com.huntersandgates.monarch.NativeVesselClaimView,
                "The original native claim owner must expose read-only membership");
        boolean originalClaim = ((com.huntersandgates.monarch.NativeVesselClaimView) (Object) claims).hg$hasAnyClaim(profile.hunterId);
        var original = PowerPolicyServer.policy(server);
        boolean acquired = false;
        try {
            // Native candidacy no longer follows an owned family. In this disposable scene,
            // suppress alternative jobs through the existing world settings, retaining the
            // requested job's actual availability/opt-in/reservation/mastery restrictions.
            require(com.huntersandgates.policy.PowerSelection.baseEligible(original,
                            com.huntersandgates.platform.PowerCatalog.get(),family,true)
                            &&!original.family(family).reservePlayer(),
                    "The requested native class advancement must already be available to NPCs");
            var temporary = restrictOtherAdvancements(original,monarch).withMonarchs(
                    new MonarchRules(MonarchRules.Mode.LIVING_WORLD, false, 1_000_000));
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), temporary);
            require(PowerPolicyServer.policy(server).equals(temporary), "Temporary native qualification settings were rejected");
            NativeSocietyGrowthBridge.onNativeAward(profile, 1);
            require(NativeSocietyMonarchAccess.candidate(server, profile).filter(s -> s.monarchId().equals(monarch)).isPresent(),
                    "Actual native class enrollment must select the intended immutable candidate: "
                            + enrollmentDiagnostic(hunter, profile, family));
            for (int i = 0; i < NativeMonarchState.REQUIRED_TRAINING; i++) {
                profile.trainingSessions++; HunterProgressionRules.awardXp(profile, 20);
            }
            for (int i = 0; i < NativeMonarchState.REQUIRED_RAIDS; i++) {
                profile.raids++; if (i < NativeMonarchState.REQUIRED_WINS) profile.wins++;
                profile.lastGateRank = 0; HunterProgressionRules.awardXp(profile, 20);
            }
            NativeSocietyGrowthBridge.onNativeAward(profile, 1);
            if (monarch.equals("shadow")) earnFirstRetainer(hunter);
            NativeSocietyGrowthBridge.onNativeAward(profile, 1);
            require(NativeSocietyMonarchAccess.identity(hunter).filter(monarch::equals).isPresent(),
                    "Actual native class mastery, career, distinctive prerequisite and native slot must commit: "
                            + NativeSocietyMonarchAccess.status(server, profile));
            acquired = true;
        } finally {
            if (!acquired && !originalClaim) claims.release(profile.hunterId);
            PowerPolicyServer.update(server, PowerPolicyServer.revision(server), original);
            require(PowerPolicyServer.policy(server).equals(original), "The original qualification policy must be restored exactly");
        }
        return evidence(hunter, monarch);
    }

    /** A real native damage/death transaction, after candidacy and mastery, supplies the missing Shadow prerequisite. */
    public static void earnFirstRetainer(HunterEntity hunter) {
        var server = hunter.getServer();
        require(server != null && server.isSameThread() && hunter.level() instanceof ServerLevel, "Native hostile trial requires a server level");
        var saved = HunterSocietySavedData.get(server.overworld());
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        var state = profile == null ? null : ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        require(state != null && state.monarchId().equals("shadow"), "A Shadow candidate must exist before its hostile trial");
        if (!state.retainers().isEmpty()) return;
        var level = (ServerLevel) hunter.level();
        var target = EntityType.HUSK.create(level);
        require(target != null, "A reviewed hostile trial target can be created");
        var previous = hunter.getTarget();
        try {
            target.setPos(hunter.getX() + 2, hunter.getY(), hunter.getZ());
            target.setNoAi(true); target.setNoGravity(true); target.setPersistenceRequired();
            require(level.addFreshEntity(target), "The actual hostile trial target joins the same server level");
            hunter.setTarget(target);
            require(NativeHunterAccess.isValidTarget(hunter, target), "The native Hunter must independently accept the hostile target");
            require(NativeHunterAccess.hurt(hunter, target, 2048) && target.isDeadOrDying(), "The native Hunter's real fatal hit must defeat its hostile");
            // hurt() has returned, so every damage/death subscriber has already finalized its cancellation state.
            NativeSocietyShadowRetainers.tick(server);
            var after = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
            require(after.retainers().stream().anyMatch(r -> r.id().equals(target.getUUID())),
                    "Only the confirmed witnessed hostile defeat may create the persistent retainer record");
        } finally {
            target.discard();
            hunter.setTarget(previous != null && previous.isAlive() && !previous.isRemoved() ? previous : null);
        }
    }

    private static Map<String, Object> evidence(HunterEntity hunter, String monarch) {
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(hunter.getServer().overworld()), hunter);
        var state = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        var receipt = new LinkedHashMap<String, Object>();
        receipt.put("setup", "synthetic_earned_state"); receipt.put("progression_playthrough", false);
        receipt.put("monarch_id", monarch); receipt.put("native_career_observed", true);
        receipt.put("native_unique_claim", true); receipt.put("restores_original_policy", true);
        receipt.put("eligible_hostile_defeat_recorded", monarch.equals("shadow") && !state.retainers().isEmpty());
        receipt.put("saved_retainer_count", state.retainers().size());
        return Map.copyOf(receipt);
    }

    /** Explicit test-only snapshot cleanup; production updates deliberately reject removing earned certificates. */
    public static void restorePortfolio(HunterEntity hunter, PowerPortfolio original) {
        var server = hunter.getServer();
        require(server != null && server.isSameThread() && original != null, "Native fixture cleanup requires its owning server");
        var saved = HunterSocietySavedData.get(server.overworld());
        var profile = HunterPresenceManager.profileFor(saved, hunter);
        require(profile != null && saved.getHunterProfile(profile.hunterId) == profile, "Portfolio cleanup requires the exact saved fixture owner");
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var current = carrier.hg$getPowers();
        require(current != null && current.hunterId().equals(profile.hunterId) && original.owns(current.familyId())
                        && carrier.hg$getQuarantinedPowers() == null && carrier.hg$getPendingPowers() == null,
                "Portfolio cleanup must retain the same valid native family owner");
        carrier.hg$setPowers(new NativePowerState(current.hunterId(), current.familyId(), current.globalReadyAt(),
                current.readyAt(), original.families().get(current.familyId()).earned(), original));
        saved.setDirty();
    }

    private static String enrollmentDiagnostic(HunterEntity hunter,
            com.nexshey.huntersociety.data.SocietyHunterProfile profile, String family) {
        var server = hunter.getServer();
        var data = HunterSocietySavedData.get(server.overworld());
        var carrier = (NativeGrowthCarrier) (Object) profile;
        var generation = ((com.huntersandgates.society.generation.SocietyGenerationCarrier) (Object) data)
                .hg$getGenerationSnapshot().settings();
        var candidate = NativeSocietyMonarchAccess.candidate(server, profile);
        var policy = PowerPolicyServer.policy(server);
        return "candidate=" + candidate.map(s -> s.monarchId() + "/" + s.stage()).orElse("absent")
                + ", exact_owner=" + (data.getHunterProfile(profile.hunterId) == profile)
                + ", status=" + profile.status + ", operation=" + profile.operationalState
                + ", injury_days=" + profile.injuryDaysRemaining + ", retirement=" + profile.retirementRequested
                + ", canonical=" + profile.canonical + ", healthy_policy=" + PowerPolicyServer.healthy(server)
                + ", native_dynamic=" + (generation == null ? "unset" : generation.dynamicProgression())
                + ", generation_mode=" + (generation == null ? "unset" : generation.plan().mode())
                + ", growth=" + (carrier.hg$getGrowth() != null) + ", powers=" + (carrier.hg$getPowers() != null)
                + ", pending_powers=" + (carrier.hg$getPendingPowers() != null)
                + ", quarantined_growth=" + (carrier.hg$getQuarantinedGrowth() != null)
                + ", quarantined_powers=" + (carrier.hg$getQuarantinedPowers() != null)
                + ", quarantined_monarch=" + (carrier.hg$getQuarantinedMonarch() != null)
                + ", family_eligible=" + com.huntersandgates.policy.PowerSelection.baseEligible(policy,
                        com.huntersandgates.platform.PowerCatalog.get(), family, true)
                + ", family_reserved=" + policy.family(family).reservePlayer();
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
