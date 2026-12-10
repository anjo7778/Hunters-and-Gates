package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;

/** Frost's learned construction techniques share the existing individual Ice portfolio. */
public final class MonarchFrostDevelopment {
    public static final String GUARDIANS = "monarch_frost_guardians";
    public static final String BASTION = "monarch_frost_bastion";
    private static final List<MasteryChallenge> CHALLENGES = List.of(
            new MasteryChallenge(GUARDIANS, PowerMastery.MASTER, Set.of(MasteryEvidence.Kind.DOMAIN),
                    Set.of(MonarchTechniques.FROST_DOMAIN), 9, 3, 3, 40, 1, false,
                    Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)),
            new MasteryChallenge(BASTION, PowerMastery.MASTER, Set.of(MasteryEvidence.Kind.SUMMON_ASSIST),
                    Set.of(MonarchTechniques.FROST_MANIFESTATION), 6, 3, 3, 40, 1, false,
                    Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE)));

    private MonarchFrostDevelopment() {}

    public static List<MasteryChallenge> challenges() { return CHALLENGES; }

    /** Pauses suspend future evidence; they do not remove previously learned construction. */
    public static List<MasteryChallenge> withCertificates(LivingEntity actor, String family,
                                                         List<MasteryChallenge> base) {
        if (!"ice".equals(family) || !MonarchResearch.mayEarn(actor, "frost")
                || base.size() + CHALLENGES.size() > 64) return base;
        var ids = new HashSet<String>();
        for (var challenge : base) if (!ids.add(challenge.id())) return base;
        var result = new ArrayList<>(base);
        for (var challenge : CHALLENGES) {
            String ability = challenge.id().equals(GUARDIANS) ? MonarchTechniques.FROST_DOMAIN : MonarchTechniques.FROST_MANIFESTATION;
            if (!com.huntersandgates.platform.PowerRuntime.hasPaidMonarchOutcomeSource(actor, ability)) continue;
            if (challenge.id().equals(BASTION) && !has(actor, GUARDIANS)) continue;
            if (!ids.add(challenge.id())) return base;
            result.add(challenge);
        }
        return List.copyOf(result);
    }

    /** A saved certificate is useful only to its still-authenticated, qualified native owner. */
    public static boolean has(LivingEntity actor, String certificate) {
        if (actor == null || certificate == null || actor.getServer() == null || !actor.getServer().isSameThread()
                || !Set.of(GUARDIANS, BASTION).contains(certificate)
                || !PowerPolicyServer.healthy(actor.getServer())
                || MonarchNativeAccess.identity(actor).filter("frost"::equals).isEmpty()
                || !PowerProgression.owns(actor, "ice")
                || PowerProgression.effective(actor, "ice").ordinal() < PowerMastery.MASTER.ordinal()) return false;
        return PowerProgression.get(actor).map(portfolio -> portfolio.families().get("ice"))
                .filter(progress -> progress.earned().ordinal() >= PowerMastery.MASTER.ordinal())
                .map(progress -> progress.completed().contains(certificate)
                        && (!certificate.equals(BASTION) || progress.completed().contains(GUARDIANS))).orElse(false);
    }
}
