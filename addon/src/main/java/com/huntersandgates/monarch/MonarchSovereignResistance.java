package com.huntersandgates.monarch;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Earned control resistance attached to the exact original paid manifestation. Native player Shadow stays upstream. */
public final class MonarchSovereignResistance {
    private final LivingEntity owner;
    private final PowerEngine.StepLease lease;
    private final MonarchSovereignResistanceRules.Profile profile;
    private final MonarchSovereignResistanceRules allowance;
    private final boolean learnedAtAdmission;
    private boolean retired;

    private MonarchSovereignResistance(LivingEntity owner, PowerEngine.StepLease lease,
                                       MonarchSovereignResistanceRules.Profile profile) {
        this.owner = owner;
        this.lease = lease;
        this.profile = profile;
        allowance = new MonarchSovereignResistanceRules(profile);
        learnedAtAdmission = has(owner);
    }

    public static MonarchSovereignResistance create(LivingEntity actor, PowerEngine.StepLease lease) {
        if (lease == null || lease.step().type() != PowerCatalog.Operator.TRANSFORMATION || !lease.valid(actor)) return null;
        var profile = MonarchSovereignResistanceRules.manifestation(lease.abilityId());
        return profile != null && MonarchTechniques.canUse(actor, PowerCatalog.get().abilities().get(lease.abilityId()))
                ? new MonarchSovereignResistance(actor, lease, profile) : null;
    }

    public static String certificate(String monarch) {
        var profile = MonarchSovereignResistanceRules.profile(monarch);
        return profile == null ? "" : profile.certificate();
    }

    public static List<MasteryChallenge> challenges(String monarch) {
        var profile = MonarchSovereignResistanceRules.profile(monarch);
        return profile == null ? List.of() : List.of(new MasteryChallenge(profile.certificate(), PowerMastery.MASTER,
                Set.of(MasteryEvidence.Kind.TRANSFORMATION), Set.of(profile.manifestation()),
                12, 4, 3, 40, 1, false, Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)));
    }

    public static List<MasteryChallenge> withCertificates(LivingEntity actor, String family, List<MasteryChallenge> base) {
        var profile = profile(actor);
        if (profile == null || !profile.family().equals(family) || base.size() >= 64
                || !MonarchResearch.mayEarn(actor, profile.monarch())
                || !PowerRuntime.hasPaidMonarchManifestationSource(actor, profile.manifestation())
                || base.stream().anyMatch(challenge -> challenge.id().equals(profile.certificate()))) return base;
        var result = new ArrayList<>(base);
        result.addAll(challenges(profile.monarch()));
        return List.copyOf(result);
    }

    /** The existing individual family portfolio owns the learned certificate across save/load. */
    public static boolean has(LivingEntity actor) {
        var profile = profile(actor);
        if (profile == null || !actor.isAlive() || actor.isRemoved() || !PowerPolicyServer.healthy(actor.getServer())
                || !PowerProgression.owns(actor, profile.family())
                || PowerProgression.effective(actor, profile.family()).ordinal() < PowerMastery.MASTER.ordinal()) return false;
        return PowerProgression.get(actor).map(portfolio -> portfolio.families().get(profile.family()))
                .filter(progress -> progress.earned().ordinal() >= PowerMastery.MASTER.ordinal())
                .map(progress -> progress.completed().contains(profile.certificate())).orElse(false);
    }

    private static MonarchSovereignResistanceRules.Profile profile(LivingEntity actor) {
        if (actor == null || !(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return null;
        var profile = MonarchSovereignResistanceRules.profile(MonarchNativeAccess.identity(actor).orElse(""));
        return profile != null && !(actor instanceof ServerPlayer && profile.monarch().equals("shadow")) ? profile : null;
    }

    /** The opaque receipt can only be created for PowerOperations' actual admitted control, never a caller's proposed effect. */
    public boolean canResist(PowerOperations.AcceptedControl incoming) {
        if (retired || !learnedAtAdmission || incoming == null || incoming.target() != owner
                || !incoming.valid() || !profile.equals(profile(owner)) || !has(owner)
                || !PowerRuntime.ownsSovereignResistance(owner, lease, this)) return false;
        return allowance.quote(incoming.lease().nativeCastIdentity(), incoming.mode(), incoming.remainingTicks(),
                owner.level().getGameTime()) > 0;
    }

    public int resist(PowerOperations.AcceptedControl incoming) {
        if (!canResist(incoming) || !NativeCastCommits.paidLease(incoming.owner(), incoming.lease())) return 0;
        return allowance.commit(incoming.lease().nativeCastIdentity(), incoming.mode(), incoming.remainingTicks(),
                owner.level().getGameTime());
    }

    public int responsesRemaining() { return retired || !learnedAtAdmission ? 0 : allowance.responsesRemaining(); }
    public int ticksRemaining() { return retired || !learnedAtAdmission ? 0 : allowance.ticksRemaining(); }
    public void close() { retired = true; allowance.close(); }

    public static List<String> describe(LivingEntity actor) {
        var profile = profile(actor);
        if (profile == null) return List.of();
        var progress = PowerProgression.get(actor).map(portfolio -> portfolio.families().get(profile.family())).orElse(null);
        var evidence = progress == null ? ChallengeProgress.EMPTY : progress.evidence().getOrDefault(profile.certificate(), ChallengeProgress.EMPTY);
        String state = progress != null && progress.completed().contains(profile.certificate()) ? "learned"
                : evidence.outcomes() + "/12 native melee outcomes, " + Math.min(4, evidence.targets().size())
                    + "/4 distinct opponents, " + Math.min(3, evidence.encounters().size()) + "/3 encounters";
        String accepted = profile.modes().stream().sorted().map(mode -> mode.replace('_', ' ')).collect(java.util.stream.Collectors.joining(", "));
        return List.of(profile.name() + " — Sovereign Resistance: " + state + ". Earn through real combat while your paid manifestation is active.",
                "A newly paid manifestation shortens accepted addon controls (" + accepted + ") by at most one second and half their duration. Three responses and three seconds prevented per original cast; each hostile cast can be answered only once.",
                "Counterplay: " + profile.counters() + ", continued control pulses, or exhausting the three responses. The allowance ends with its form and is never saved; native player Shadow uses its upstream controls.");
    }
}
