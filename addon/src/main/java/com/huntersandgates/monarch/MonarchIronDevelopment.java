package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;

/** Optional Iron Body refinements recorded by the original Super Strength portfolio and outcome filters. */
public final class MonarchIronDevelopment {
    public static final String TEMPERED_COUNTER = "monarch_iron_tempered_counter";
    public static final String LIVING_RAMPART = "monarch_iron_living_rampart";
    public static final String BREACH_COUNTER = "monarch_iron_breach_counter";
    public record Description(String name, String benefit) {}
    private static final Map<String, Description> DESCRIPTIONS = Map.of(
            TEMPERED_COUNTER, new Description("Tempered Counter",
                    "Actual Rebuke blocks bank a short counter against that aggressor. Land a native melee hit within three seconds to spend it on a shove; the native defense must still have reserve."),
            LIVING_RAMPART, new Description("Living Rampart",
                    "Stand between a direct attacker and an ally within four blocks. Your paid Rebuke spends its same finite reserve to prevent up to thirty-five percent of that hit; indirect projectiles cannot use the shooter's position as cover."),
            BREACH_COUNTER, new Description("Breach Counter",
                    "After learning Counter and Rampart, genuine ally protection earns a counter that can split at most six stored impact across two other nearby visible hostiles. No additional reserve is created."));
    private static final List<MasteryChallenge> CHALLENGES = List.of(
            challenge(TEMPERED_COUNTER, MasteryEvidence.Kind.GUARD, MonarchTechniques.IRON_REBUKE),
            challenge(LIVING_RAMPART, MasteryEvidence.Kind.TRANSFORMATION, MonarchTechniques.IRON_MANIFESTATION),
            challenge(BREACH_COUNTER, MasteryEvidence.Kind.ALLY_PROTECTION, MonarchTechniques.IRON_REBUKE));

    private MonarchIronDevelopment() {}
    private static MasteryChallenge challenge(String id, MasteryEvidence.Kind kind, String ability) {
        return new MasteryChallenge(id, PowerMastery.MASTER, Set.of(kind), Set.of(ability),
                6, 3, 2, 100, .5, false, Set.of(MasteryEvidence.Tactic.UNDER_PRESSURE));
    }
    public static List<MasteryChallenge> challenges() { return CHALLENGES; }
    public static Description description(String id) { return DESCRIPTIONS.get(id); }

    /** Existing earned refinements remain usable while acquisition is paused; native identity and effective mastery remain mandatory. */
    public static boolean has(LivingEntity actor, String id) {
        if (id == null || !DESCRIPTIONS.containsKey(id) || actor == null || actor.getServer() == null || !actor.getServer().isSameThread()
                || !PowerPolicyServer.healthy(actor.getServer())
                || MonarchNativeAccess.identity(actor).filter("iron_body"::equals).isEmpty()
                || !PowerProgression.owns(actor, "super_strength")
                || PowerProgression.effective(actor, "super_strength").ordinal() < PowerMastery.MASTER.ordinal()) return false;
        return PowerProgression.get(actor).map(portfolio -> portfolio.families().get("super_strength"))
                .filter(progress -> progress.earned().ordinal() >= PowerMastery.MASTER.ordinal())
                .map(progress -> progress.completed().contains(id) && (!id.equals(BREACH_COUNTER)
                        || progress.completed().containsAll(Set.of(TEMPERED_COUNTER, LIVING_RAMPART)))).orElse(false);
    }

    public static List<MasteryChallenge> withCertificates(LivingEntity actor, String family, List<MasteryChallenge> base) {
        if (!"super_strength".equals(family) || IronDefense.countering() || !MonarchResearch.mayEarn(actor, "iron_body")) return base;
        boolean advanced = has(actor, TEMPERED_COUNTER) && has(actor, LIVING_RAMPART);
        var additions = CHALLENGES.stream().filter(challenge -> advanced || !challenge.id().equals(BREACH_COUNTER))
                .filter(challenge -> challenge.abilities().stream().anyMatch(id ->
                        com.huntersandgates.platform.PowerRuntime.hasPaidMonarchOutcomeSource(actor, id))).toList();
        if (additions.isEmpty()) return base;
        if (base.size() + additions.size() > 64) return base;
        var names = new HashSet<String>();
        for (var challenge : base) if (!names.add(challenge.id())) return base;
        for (var challenge : additions) if (!names.add(challenge.id())) return base;
        var result = new ArrayList<>(base);
        result.addAll(additions);
        return List.copyOf(result);
    }
}
