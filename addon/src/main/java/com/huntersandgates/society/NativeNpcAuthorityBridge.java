package com.huntersandgates.society;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.NpcAuthorityTrials;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import net.solocraft.entity.HunterEntity;

/** Optional native adapter: genuine family evidence and grants, never a fabricated System or rank. */
public final class NativeNpcAuthorityBridge {
    public static AuthorityLedger.Key key(HunterEntity hunter, String family) {
        if (hunter == null || family == null || !NpcAuthorityTrials.supports(family)
                || !NativeSocietyPowerBridge.eligible(hunter)) return null;
        var holder = SocietyPowerAccess.holder(hunter);
        if (holder == null || holder.kind() != PowerHolder.Kind.NATIVE_HUNTER
                || !PowerPolicyServer.mayEarnNpcAuthority(hunter.getServer(), holder, family, false)) return null;
        var portfolio = NativeSocietyPowerBridge.portfolio(hunter).orElse(null);
        if (portfolio == null || !portfolio.owns(family)
                || NativeSocietyPowerBridge.effectiveMastery(hunter, family).orElse(PowerMastery.BEGINNER) != PowerMastery.TRANSCENDENT
                || !NpcAuthorityTrials.masteryProven(family, portfolio.families().get(family))) return null;
        return new AuthorityLedger.Key(holder, family);
    }

    public static AuthorityLedger.Stage activeStage(HunterEntity hunter, String family) {
        var owner = key(hunter, family); if (owner == null) return AuthorityLedger.Stage.NONE;
        var grant = PowerPolicyServer.authorityGrant(hunter.getServer(), owner).orElse(null);
        if (grant == null) return AuthorityLedger.Stage.NONE;
        return grant.stage() == AuthorityLedger.Stage.COMPLETE
                && !PowerPolicyServer.mayEarnNpcAuthority(hunter.getServer(), owner.holder(), family, true)
                ? AuthorityLedger.Stage.PARTIAL : grant.stage();
    }

    public static boolean canUse(HunterEntity hunter, PowerCatalog.Ability ability) {
        return ability != null && PowerCatalog.get().abilities().get(ability.id()) == ability
                && ability.tier().equals("authority") && !ability.family().equals("sans")
                && activeStage(hunter, ability.family()) != AuthorityLedger.Stage.NONE;
    }

    /** Partial manifests the primary expression; Complete also permits its separately authored accompanying ward. */
    public static boolean permitsStep(HunterEntity hunter, PowerCatalog.Ability ability, PowerCatalog.Step step) {
        if (ability == null || !ability.tier().equals("authority")) return true;
        if (step == null || PowerCatalog.get().abilities().get(ability.id()) != ability) return false;
        var stage = activeStage(hunter, ability.family());
        return stage != AuthorityLedger.Stage.NONE && (stage == AuthorityLedger.Stage.COMPLETE
                ? ability.steps().stream().anyMatch(candidate -> candidate == step) : ability.steps().getFirst() == step);
    }

    /** Only new useful outcomes after an authentic attunement can enter these extra trials. */
    public static List<MasteryChallenge> withTrials(HunterEntity hunter, String family, List<MasteryChallenge> base) {
        var owner = key(hunter, family); if (owner == null) return base;
        var grant = PowerPolicyServer.authorityGrant(hunter.getServer(), owner).orElse(null);
        if (grant == null || grant.pending() == null || hunter.getServer().overworld().getGameTime() <= grant.pending().attunedAt()) return base;
        var stage = grant.partial().certified() ? AuthorityLedger.Stage.COMPLETE : AuthorityLedger.Stage.PARTIAL;
        if (stage == AuthorityLedger.Stage.COMPLETE && !PowerPolicyServer.mayEarnNpcAuthority(hunter.getServer(), owner.holder(), family, true)) return base;
        var result = new ArrayList<>(base); result.addAll(NpcAuthorityTrials.challenges(family, stage));
        return result.size() <= 64 ? List.copyOf(result) : base;
    }

    /** Called after the same family portfolio commits an actual useful-outcome observation. */
    public static void finishTrials(HunterEntity hunter, String family) {
        var owner = key(hunter, family); if (owner == null) return;
        var server = hunter.getServer(); var grant = PowerPolicyServer.authorityGrant(server, owner).orElse(null);
        if (grant == null || grant.pending() == null) return;
        var stage = grant.partial().certified() ? AuthorityLedger.Stage.COMPLETE : AuthorityLedger.Stage.PARTIAL;
        var progress = NativeSocietyPowerBridge.portfolio(hunter).map(p -> p.families().get(family)).orElse(null);
        if (!NpcAuthorityTrials.complete(family, stage, progress, grant.pending().attunedAt())) return;
        var certified = PowerPolicyServer.certifyNpcAuthority(server, grant, stage, server.overworld().getGameTime());
        if (certified.isPresent()) {
            var data = HunterSocietySavedData.get(server.overworld());
            var profile = HunterPresenceManager.profileFor(data, hunter);
            if (profile != null) {
                profile.addCareerEvent("Earned " + (stage == AuthorityLedger.Stage.PARTIAL ? "Partial" : "Complete")
                        + " " + PowerCatalog.get().families().get(family).name() + " Authority through attunement and family trials.");
                data.setDirty();
            }
        }
    }

    private NativeNpcAuthorityBridge() {}
}
