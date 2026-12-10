package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.progression.MasteryEvidence.Kind;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import static com.huntersandgates.monarch.MonarchTechniques.*;
import static com.huntersandgates.policy.AuthorityLedger.*;

/** Authored battlefield combinations. This validates original journals; it cannot create a native observation or grant. */
public final class MonarchAuthorityProof {
    public static final long MAX_TRIAL_TICKS = 18_000, MAX_IDLE_TICKS = 2_400;
    public static final String INCOMING = "native_incoming_harm";
    public static final String VOID_EVASION = "dimensional_manipulation_2";
    private static final String MANA = "authority_paid_mana/", FATIGUE = "authority_paid_fatigue/";
    private static final String EXPEDITION_V1 = "expedition_v1", PLAGUE_EXPEDITION_V2 = "expedition_infection_v2";
    public static final Set<String> IDENTITIES = Set.of("shadow", "destruction", "frost", "evolution", "plague", "iron_body", "creation", "void", "judgment");
    private MonarchAuthorityProof() {}

    public record Goal(String name, String ability, Set<Kind> kinds, double minimum,
                       int targetReference, boolean sameTarget, int castReference, boolean sameCast,
                       int maximumGap, boolean otherPatient) {
        public Goal { kinds = Set.copyOf(kinds); }
        private Goal target(int previous, boolean same) { return new Goal(name, ability, kinds, minimum, previous, same, castReference, sameCast, maximumGap, otherPatient); }
        private Goal cast(int previous, boolean same) { return new Goal(name, ability, kinds, minimum, targetReference, sameTarget, previous, same, maximumGap, otherPatient); }
        private Goal within(int ticks) { return new Goal(name, ability, kinds, minimum, targetReference, sameTarget, castReference, sameCast, ticks, otherPatient); }
        private Goal other() { return new Goal(name, ability, kinds, minimum, targetReference, sameTarget, castReference, sameCast, maximumGap, true); }
        private Goal amount(double value) { return new Goal(name, ability, kinds, value, targetReference, sameTarget, castReference, sameCast, maximumGap, otherPatient); }
        public boolean incoming() { return ability.equals(INCOMING); }
    }
    private static Goal g(String name, String ability, Kind... kinds) {
        return new Goal(name, ability, Set.of(kinds), 1, -1, false, -1, false, 600, false);
    }
    public static boolean supported(PowerHolder holder, String monarch) {
        return holder != null && holder.kind() != PowerHolder.Kind.ENTITY_HUNTER && monarch != null && IDENTITIES.contains(monarch)
                && !(holder.kind() == PowerHolder.Kind.PLAYER && Set.of("shadow", "judgment").contains(monarch));
    }
    public static List<Goal> goals(String monarch, Stage stage) {
        if (monarch == null || stage == null || !IDENTITIES.contains(monarch) || stage == Stage.ATTUNED) return List.of();
        boolean partial = stage == Stage.PARTIAL;
        return switch (monarch) {
            case "shadow" -> partial ? List.of(
                    g("retinue_pressure", SHADOW_RETINUE, Kind.SUMMON_ASSIST),
                    g("mantle_reckoning", SHADOW_MANIFESTATION, Kind.TRANSFORMATION).target(0, true).within(200))
                    : List.of(g("mantle_lead", SHADOW_MANIFESTATION, Kind.TRANSFORMATION),
                    g("retinue_follow", SHADOW_RETINUE, Kind.SUMMON_ASSIST).target(0, true).within(120),
                    g("retinue_flank", SHADOW_RETINUE, Kind.SUMMON_ASSIST).target(0, false).cast(1, true).within(100),
                    g("mantle_finish", SHADOW_MANIFESTATION, Kind.TRANSFORMATION).target(2, true).cast(0, true).within(100));
            case "destruction" -> partial ? List.of(
                    g("ruin_front", DESTRUCTION_BREATH, Kind.BEAM),
                    g("ruin_sweep", DESTRUCTION_BREATH, Kind.BEAM).target(0, false).cast(0, true).within(60),
                    g("dragon_advance", DESTRUCTION_MANIFESTATION, Kind.TRANSFORMATION).within(240))
                    : List.of(g("legion_marks", DESTRUCTION_MANIFESTATION, Kind.SUMMON_ASSIST),
                    g("ruin_follows", DESTRUCTION_BREATH, Kind.BEAM).target(0, true).within(120),
                    g("ruin_flank", DESTRUCTION_BREATH, Kind.BEAM).target(0, false).cast(1, true).within(60),
                    g("legion_closes", DESTRUCTION_MANIFESTATION, Kind.SUMMON_ASSIST).target(2, true).cast(0, true).within(120));
            case "frost" -> partial ? List.of(
                    g("winter_holds", FROST_DOMAIN, Kind.DOMAIN),
                    g("guardian_reaches", FROST_MANIFESTATION, Kind.SUMMON_ASSIST).target(0, true).within(200))
                    : List.of(g("pillar_intercepts", FROST_DOMAIN, Kind.INTERCEPT),
                    g("winter_answers", FROST_DOMAIN, Kind.DOMAIN).target(0, true).cast(0, true).within(120),
                    g("guardian_flanks", FROST_MANIFESTATION, Kind.SUMMON_ASSIST).target(0, false).within(160),
                    g("pillar_preserves", FROST_DOMAIN, Kind.INTERCEPT).target(2, true).cast(0, true).within(100));
            case "evolution" -> partial ? List.of(
                    g("carapace_reads", "adaptation_1", Kind.GUARD),
                    g("predator_answers", EVOLUTION_MANIFESTATION, Kind.TRANSFORMATION).target(0, true).within(120))
                    : List.of(g("pack_selects", EVOLUTION_PACK, Kind.SUMMON_ASSIST),
                    g("carapace_counters", "adaptation_1", Kind.GUARD).target(0, true).within(120),
                    g("predator_strikes", EVOLUTION_MANIFESTATION, Kind.TRANSFORMATION).target(0, true).within(100),
                    g("pack_changes_prey", EVOLUTION_PACK, Kind.SUMMON_ASSIST).target(0, false).cast(0, true).within(100));
            case "plague" -> partial ? List.of(
                    g("colony_takes_hold", PLAGUE_DOMAIN, Kind.INFECTION, Kind.INFECTION_SPREAD),
                    g("brood_converges", PLAGUE_BROOD, Kind.SUMMON_ASSIST).target(0, true).within(200))
                    : List.of(g("colony_origin", PLAGUE_DOMAIN, Kind.INFECTION, Kind.INFECTION_SPREAD),
                    g("colony_spreads", PLAGUE_DOMAIN, Kind.INFECTION_SPREAD).target(0, false).cast(0, true).within(120),
                    g("brood_reinforces", PLAGUE_BROOD, Kind.SUMMON_ASSIST).target(0, true).within(160),
                    g("living_colony_strikes", PLAGUE_MANIFESTATION, Kind.TRANSFORMATION).target(1, true).within(160));
            case "iron_body" -> partial ? List.of(
                    g("rebuke_absorbs", IRON_REBUKE, Kind.GUARD),
                    g("tempered_answer", IRON_REBUKE, Kind.CONTROL).target(0, true).cast(0, true).within(80))
                    : List.of(g("rampart_interposes", IRON_REBUKE, Kind.ALLY_PROTECTION),
                    g("tempered_counter", IRON_REBUKE, Kind.CONTROL).target(0, true).cast(0, true).within(80),
                    g("breach_reaches", IRON_REBUKE, Kind.HIT).target(0, false).cast(0, true).within(20),
                    g("iron_advance", IRON_MANIFESTATION, Kind.TRANSFORMATION).target(2, true).within(120));
            case "creation" -> partial ? List.of(
                    g("construct_engages", CREATION_CONSTRUCT, Kind.SUMMON_ASSIST),
                    g("workshop_restores", CREATION_WORKSHOP, Kind.REPAIR).amount(2).within(240))
                    : List.of(g("ally_equipment_restored", CREATION_WORKSHOP, Kind.REPAIR).amount(2).other(),
                    g("construct_covers", CREATION_CONSTRUCT, Kind.SUMMON_ASSIST).within(160),
                    g("second_patient_restored", CREATION_WORKSHOP, Kind.REPAIR).amount(2).target(0, false).cast(0, true).within(160),
                    g("maker_answers", CREATION_MANIFESTATION, Kind.TRANSFORMATION).target(1, true).within(160));
            case "void" -> partial ? List.of(
                    g("spatial_evasion", VOID_EVASION, Kind.TELEPORT).amount(4),
                    g("boundary_contains", VOID_DOMAIN, Kind.DOMAIN).target(0, true).within(240))
                    : List.of(g("first_spatial_evasion", VOID_EVASION, Kind.TELEPORT).amount(4),
                    g("first_boundary", VOID_DOMAIN, Kind.DOMAIN).target(0, true).within(240),
                    g("second_spatial_evasion", VOID_EVASION, Kind.TELEPORT).amount(4).target(0, false).cast(0, false).within(1200),
                    g("second_boundary", VOID_DOMAIN, Kind.DOMAIN).target(2, true).cast(1, false).within(600));
            case "judgment" -> partial ? List.of(
                    g("native_harm", INCOMING, Kind.HIT),
                    g("verdict_returns", JUDGMENT_DOMAIN, Kind.DOMAIN).target(0, true).within(240),
                    g("bone_guard", JUDGMENT_MANIFESTATION, Kind.INTERCEPT, Kind.GUARD).within(200))
                    : List.of(g("native_harm", INCOMING, Kind.HIT),
                    g("verdict_returns", JUDGMENT_DOMAIN, Kind.DOMAIN).target(0, true).within(240),
                    g("wounded_ally_aid", JUDGMENT_DOMAIN, Kind.HEAL).cast(1, true).other().within(160),
                    g("second_attacker_guard", JUDGMENT_MANIFESTATION, Kind.INTERCEPT, Kind.GUARD).target(0, false).within(200));
            default -> List.of();
        };
    }
    /** Solo facts use a new protocol; retained party awards keep their original meaning. */
    public static String soloHeader(String monarch, Stage stage) { return prefix(monarch, stage) + ("evolution".equals(monarch)&&stage==Stage.COMPLETE?"solo_expedition_v7":"solo_expedition_v6"); }
    private static String soloV6Header(String monarch,Stage stage){return prefix(monarch,stage)+"solo_expedition_v6";}
    private static String soloV5Header(String monarch,Stage stage){return prefix(monarch,stage)+"solo_expedition_v5";}
    private static String soloV4Header(String monarch,Stage stage){return prefix(monarch,stage)+"solo_expedition_v4";}
    private static String soloV3Header(String monarch,Stage stage){return prefix(monarch,stage)+"solo_expedition_v3";}
    public static boolean solo(Attempt attempt) {
        return attempt != null && attempt.stage() != Stage.ATTUNED && attempt.facts().values().stream()
                .anyMatch(f -> f.objective().equals(soloHeader(attempt.monarch(), attempt.stage()))
                        ||f.objective().equals(soloV6Header(attempt.monarch(),attempt.stage()))
                        ||f.objective().equals(soloV5Header(attempt.monarch(),attempt.stage()))
                        ||f.objective().equals(soloV4Header(attempt.monarch(),attempt.stage()))
                        ||f.objective().equals(soloV3Header(attempt.monarch(),attempt.stage())));
    }
    private static List<Goal> soloV3Goals(String monarch, Stage stage) {
        if (stage != Stage.COMPLETE) return goals(monarch, stage);
        return switch (monarch) {
            case "iron_body" -> List.of(g("rampart_endures_alone", IRON_REBUKE, Kind.GUARD),
                    g("tempered_counter", IRON_REBUKE, Kind.CONTROL).target(0,true).cast(0,true).within(80),
                    g("breach_reaches", IRON_REBUKE, Kind.HIT).target(0,false).cast(0,true).within(20),
                    g("iron_advance", IRON_MANIFESTATION, Kind.TRANSFORMATION).target(2,true).within(120));
            case "creation" -> List.of(g("construct_engages_alone", CREATION_CONSTRUCT, Kind.SUMMON_ASSIST),
                    g("own_equipment_restored", CREATION_WORKSHOP, Kind.REPAIR).amount(2).within(240),
                    g("construct_changes_front", CREATION_CONSTRUCT, Kind.SUMMON_ASSIST).target(0,false).cast(0,true).within(160),
                    g("maker_answers", CREATION_MANIFESTATION, Kind.TRANSFORMATION).target(2,true).within(160));
            case "judgment" -> List.of(g("native_harm", INCOMING, Kind.HIT),
                    g("verdict_returns", JUDGMENT_DOMAIN, Kind.DOMAIN).target(0,true).within(240),
                    g("own_wounds_restored", JUDGMENT_DOMAIN, Kind.HEAL).cast(1,true).within(160),
                    g("second_attacker_guard", JUDGMENT_MANIFESTATION, Kind.INTERCEPT, Kind.GUARD).target(0,false).within(200));
            default -> goals(monarch,stage);
        };
    }
    /** Personal mastery in one continuous guardian encounter. Health, source lifetime,
     * native cooldowns and owned payment remain authoritative; old v3 journals retain their choreography. */
    public static List<Goal> soloGoals(String monarch,Stage stage){
        if("evolution".equals(monarch)&&stage==Stage.COMPLETE)return List.of(
                g("carapace_reads_alone","adaptation_1",Kind.GUARD),
                g("predator_leads",EVOLUTION_MANIFESTATION,Kind.TRANSFORMATION).within(600),
                g("pack_follows",EVOLUTION_PACK,Kind.SUMMON_ASSIST).within(600),
                g("pack_changes_front",EVOLUTION_PACK,Kind.SUMMON_ASSIST).target(2,false).cast(2,true).within(600));
        if("judgment".equals(monarch)&&stage==Stage.PARTIAL)return List.of(
                g("native_harm",INCOMING,Kind.HIT),
                g("verdict_personal_response",JUDGMENT_DOMAIN,Kind.DOMAIN).within(600),
                g("bone_guard_alone",JUDGMENT_MANIFESTATION,Kind.INTERCEPT,Kind.GUARD).within(600));
        if("judgment".equals(monarch)&&stage==Stage.COMPLETE)return List.of(
                g("native_harm",INCOMING,Kind.HIT),
                g("verdict_personal_response",JUDGMENT_DOMAIN,Kind.DOMAIN).within(600),
                g("own_wounds_restored",JUDGMENT_DOMAIN,Kind.HEAL).cast(1,true).within(160),
                g("personal_bone_guard",JUDGMENT_MANIFESTATION,Kind.INTERCEPT,Kind.GUARD).within(600));
        return soloV5Goals(monarch,stage);
    }
    private static List<Goal> soloV5Goals(String monarch,Stage stage){
        if("creation".equals(monarch)&&stage==Stage.COMPLETE)return List.of(
                g("construct_engages_alone",CREATION_CONSTRUCT,Kind.SUMMON_ASSIST),
                g("own_equipment_restored",CREATION_WORKSHOP,Kind.REPAIR).amount(2).within(600),
                g("maker_answers",CREATION_MANIFESTATION,Kind.TRANSFORMATION).within(600),
                // A guardian lasts 240 ticks. Rebuild with a new paid cast and owned material;
                // do not wait for an expired original source or extend its lifetime.
                g("construct_rebuilt",CREATION_CONSTRUCT,Kind.SUMMON_ASSIST).cast(0,false).within(600));
        return soloV4Goals(monarch,stage);
    }
    private static List<Goal> soloV4Goals(String monarch,Stage stage){
        if(stage==Stage.PARTIAL)return switch(monarch){
            case "shadow"->List.of(g("retinue_pressure",SHADOW_RETINUE,Kind.SUMMON_ASSIST),
                    g("mantle_reckoning",SHADOW_MANIFESTATION,Kind.TRANSFORMATION).within(600));
            case "frost"->List.of(g("winter_holds",FROST_DOMAIN,Kind.DOMAIN),
                    g("guardian_reaches",FROST_MANIFESTATION,Kind.SUMMON_ASSIST).within(600));
            case "iron_body"->List.of(g("rebuke_absorbs",IRON_REBUKE,Kind.GUARD),
                    g("iron_answers_alone",IRON_MANIFESTATION,Kind.TRANSFORMATION).within(600));
            default->goals(monarch,stage);
        };
        if(stage!=Stage.COMPLETE)return List.of();
        return switch(monarch){
            case "shadow"->List.of(g("mantle_lead",SHADOW_MANIFESTATION,Kind.TRANSFORMATION),
                    g("retinue_follow",SHADOW_RETINUE,Kind.SUMMON_ASSIST).within(600),
                    g("retinue_flank",SHADOW_RETINUE,Kind.SUMMON_ASSIST).target(1,false).cast(1,true).within(600),
                    g("mantle_finish",SHADOW_MANIFESTATION,Kind.TRANSFORMATION).cast(0,true).within(600));
            case "destruction"->List.of(g("legion_marks",DESTRUCTION_MANIFESTATION,Kind.SUMMON_ASSIST),
                    g("ruin_follows",DESTRUCTION_BREATH,Kind.BEAM).within(600),
                    g("ruin_flank",DESTRUCTION_BREATH,Kind.BEAM).target(1,false).cast(1,true).within(60),
                    g("dragon_heart_strikes",DESTRUCTION_MANIFESTATION,Kind.TRANSFORMATION).cast(0,true).within(600));
            case "frost"->List.of(g("winter_front",FROST_DOMAIN,Kind.DOMAIN),
                    g("winter_second_front",FROST_DOMAIN,Kind.DOMAIN).target(0,false).cast(0,true).within(200),
                    g("guardian_advances",FROST_MANIFESTATION,Kind.SUMMON_ASSIST).within(600),
                    g("winter_mantle_strikes",FROST_MANIFESTATION,Kind.TRANSFORMATION).cast(2,true).within(600));
            case "iron_body"->List.of(g("rampart_endures_alone",IRON_REBUKE,Kind.GUARD),
                    g("tempered_counter",IRON_REBUKE,Kind.CONTROL).target(0,true).cast(0,true).within(80),
                    g("iron_advance",IRON_MANIFESTATION,Kind.TRANSFORMATION).within(600));
            case "creation"->List.of(g("construct_engages_alone",CREATION_CONSTRUCT,Kind.SUMMON_ASSIST),
                    g("own_equipment_restored",CREATION_WORKSHOP,Kind.REPAIR).amount(2).within(600),
                    g("maker_answers",CREATION_MANIFESTATION,Kind.TRANSFORMATION).within(600),
                    g("construct_rejoins",CREATION_CONSTRUCT,Kind.SUMMON_ASSIST).cast(0,true).within(600));
            case "judgment"->List.of(g("native_harm",INCOMING,Kind.HIT),
                    g("verdict_returns",JUDGMENT_DOMAIN,Kind.DOMAIN).target(0,true).within(600),
                    g("own_wounds_restored",JUDGMENT_DOMAIN,Kind.HEAL).cast(1,true).within(160),
                    g("personal_bone_guard",JUDGMENT_MANIFESTATION,Kind.INTERCEPT,Kind.GUARD).within(600));
            default->goals(monarch,stage);
        };
    }
    public static List<Goal> goals(Attempt attempt) {
        if(attempt==null)return List.of();
        if(attempt.facts().values().stream().anyMatch(f->f.objective().equals(soloV3Header(attempt.monarch(),attempt.stage()))))
            return soloV3Goals(attempt.monarch(),attempt.stage());
        if(attempt.facts().values().stream().anyMatch(f->f.objective().equals(soloV5Header(attempt.monarch(),attempt.stage()))))
            return soloV5Goals(attempt.monarch(),attempt.stage());
        if(attempt.facts().values().stream().anyMatch(f->f.objective().equals(soloV4Header(attempt.monarch(),attempt.stage()))))
            return soloV4Goals(attempt.monarch(),attempt.stage());
        if("evolution".equals(attempt.monarch())&&attempt.stage()==Stage.COMPLETE
                &&attempt.facts().values().stream().anyMatch(f->f.objective().equals(soloV6Header(attempt.monarch(),attempt.stage()))))
            return List.of(g("pack_selects",EVOLUTION_PACK,Kind.SUMMON_ASSIST),
                    g("carapace_counters_alone","adaptation_1",Kind.GUARD).within(600),
                    g("predator_answers_alone",EVOLUTION_MANIFESTATION,Kind.TRANSFORMATION).within(600),
                    g("pack_reassembled",EVOLUTION_PACK,Kind.SUMMON_ASSIST).target(0,false).cast(0,false).within(600));
        return solo(attempt)?soloGoals(attempt.monarch(),attempt.stage()):goals(attempt.monarch(),attempt.stage());
    }
    public static String attunement(String monarch) { return "authority_" + monarch + "_attuned_original_v1"; }
    public static String header(String monarch, Stage stage) {
        return prefix(monarch, stage) + ("plague".equals(monarch) ? PLAGUE_EXPEDITION_V2 : EXPEDITION_V1);
    }
    public static String objective(String monarch, Stage stage, Goal goal) {
        // Persist the observation's meaning. A retained damage-proxy fact has
        // no kind or magnitude field and cannot be relabelled as an infection.
        boolean infection = "plague".equals(monarch)
                && (goal.kinds().contains(Kind.INFECTION) || goal.kinds().contains(Kind.INFECTION_SPREAD));
        return prefix(monarch, stage) + goal.name() + (infection ? "_infection_v2" : "");
    }
    public static String terminal(String monarch, Stage stage) { return prefix(monarch, stage) + "exceptional_defeat_v1"; }
    private static String prefix(String monarch, Stage stage) { return "authority_" + monarch + "_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "/"; }
    public static UUID attunementEncounter(UUID attempt) { return derived("authority_attunement:" + attempt); }
    public static UUID paymentEvent(UUID cast) { return derived("authority_payment:" + cast); }
    public static UUID terminalEvent(PowerHolder holder, UUID instance) { return derived("authority_terminal:" + holder.key() + ":" + instance); }
    private static UUID derived(String value) { return UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)); }
    public static String paymentObjective(PowerHolder holder, String ability) { return (holder.kind() == PowerHolder.Kind.PLAYER ? MANA : FATIGUE) + ability; }
    public static Fact headerFact(Attempt attempt) {
        if (attempt == null) return null;
        var headers = attempt.facts().values().stream().filter(f ->
                f.objective().equals(header(attempt.monarch(), attempt.stage()))
                        || f.objective().equals(soloHeader(attempt.monarch(), attempt.stage()))
                        || f.objective().equals(soloV6Header(attempt.monarch(),attempt.stage()))
                        || f.objective().equals(soloV5Header(attempt.monarch(),attempt.stage()))
                        || f.objective().equals(soloV4Header(attempt.monarch(),attempt.stage()))
                        || f.objective().equals(soloV3Header(attempt.monarch(),attempt.stage()))
                        || plagueBattlefieldTrial(attempt) && f.objective().equals(prefix("plague", attempt.stage()) + EXPEDITION_V1))
                .limit(2).toList();
        return headers.size() == 1 ? headers.getFirst() : null;
    }
    private static boolean plagueBattlefieldTrial(Attempt attempt) {
        return attempt.monarch().equals("plague") && attempt.stage() != Stage.ATTUNED;
    }
    /** Historical damage-proxy semantics are read only for already earned awards. */
    private static List<Goal> legacyPlagueGoals(Stage stage) {
        return stage == Stage.PARTIAL ? List.of(
                g("colony_takes_hold", PLAGUE_DOMAIN, Kind.DOMAIN),
                g("brood_converges", PLAGUE_BROOD, Kind.SUMMON_ASSIST).target(0, true).within(200))
                : List.of(g("colony_origin", PLAGUE_DOMAIN, Kind.DOMAIN),
                g("colony_spreads", PLAGUE_DOMAIN, Kind.DOMAIN).target(0, false).cast(0, true).within(120),
                g("brood_reinforces", PLAGUE_BROOD, Kind.SUMMON_ASSIST).target(0, true).within(160),
                g("living_colony_strikes", PLAGUE_MANIFESTATION, Kind.TRANSFORMATION).target(1, true).within(160));
    }
    public static Optional<Goal> next(Attempt attempt) {
        var prefix = reviewedPrefix(attempt, false); if (prefix == null || prefix.terminal() != null) return Optional.empty();
        var goals = goals(attempt);
        return prefix.objectives().size() < goals.size() ? Optional.of(goals.get(prefix.objectives().size())) : Optional.empty();
    }
    /** Advisory NPC cast preference. An incoming hit or a continuation of an
     * existing paid cast cannot be earned by prioritizing a fresh cast. */
    public static Optional<String> nextPaidCastAbility(Attempt attempt) {
        return next(attempt).filter(goal -> !goal.incoming()
                && !(goal.castReference() >= 0 && goal.sameCast())).map(Goal::ability);
    }
    /** A same-cast follow-up can only use the already paid source, not a replacement cast. */
    public static Optional<String> retainedCastAbility(Attempt attempt) {
        return next(attempt).filter(goal -> !goal.incoming()
                && goal.castReference() >= 0 && goal.sameCast()).map(Goal::ability);
    }
    /** A constraint on a new offensive cast, not permission to acquire or attack a target. */
    public record NpcTargetRule(UUID reference, boolean sameTarget) {
        public NpcTargetRule { java.util.Objects.requireNonNull(reference); }
        public boolean matches(UUID candidate) {
            return candidate != null && reference.equals(candidate) == sameTarget;
        }
    }
    private static final Set<Kind> TARGETED_CAST_OUTCOMES = Set.of(
            Kind.BEAM, Kind.DOMAIN, Kind.INFECTION, Kind.INFECTION_SPREAD,
            Kind.SUMMON_ASSIST, Kind.TRANSFORMATION, Kind.TELEPORT);

    /** One read supplies priority, original-source dependencies, upcoming cooldown reservations and target relation. */
    public record NpcCastPlan(Optional<String> preferredAbility, Set<String> retainedAbilities,
                              Set<String> futureAbilities, Optional<NpcTargetRule> targetRule,
                              Optional<String> followUpAbility, Optional<String> reservedAbility,
                              List<String> sequenceAbilities) {
        public NpcCastPlan {
            java.util.Objects.requireNonNull(preferredAbility);
            java.util.Objects.requireNonNull(targetRule);
            java.util.Objects.requireNonNull(followUpAbility);
            java.util.Objects.requireNonNull(reservedAbility);
            retainedAbilities = Set.copyOf(retainedAbilities);
            futureAbilities = Set.copyOf(futureAbilities);
            sequenceAbilities = List.copyOf(sequenceAbilities);
            if(sequenceAbilities.size()>16||!sequenceAbilities.isEmpty()
                    &&!preferredAbility.or(()->reservedAbility).filter(sequenceAbilities.getFirst()::equals).isPresent())
                throw new IllegalArgumentException("Invalid bounded native paid sequence");
        }
        public NpcCastPlan(Optional<String> preferred, Set<String> retained, Set<String> future,
                           Optional<NpcTargetRule> target, Optional<String> followUp, Optional<String> reserved) {
            this(preferred,retained,future,target,followUp,reserved,preferred.or(()->reserved)
                    .map(first->followUp.map(follow->List.of(first,follow)).orElse(List.of(first))).orElse(List.of()));
        }
        public NpcCastPlan(Optional<String> preferred, Set<String> retained, Set<String> future,
                           Optional<NpcTargetRule> target, Optional<String> followUp) {
            this(preferred,retained,future,target,followUp,preferred);
        }
        public NpcCastPlan(Optional<String> preferred, Set<String> retained, Set<String> future,
                           Optional<NpcTargetRule> target) {
            this(preferred, retained, future, target, Optional.empty());
        }
        /** A short consecutive paid objective must remain fundable after this cast. */
        public boolean allowsPreferredCast(int fatigue, int currentCost, int followUpCost) {
            return allowsPreferredCast(fatigue,currentCost,followUpCost,0);
        }
        /** A paid form's native weapon execution and its next independent
         * payment share one pool. Testing each reserve separately can approve
         * a form that cannot fund both actual actions. */
        public boolean allowsPreferredCast(int fatigue,int currentCost,int followUpCost,int nativeExecutionCost){
            return allowsPreferredCast(fatigue,currentCost,followUpCost,nativeExecutionCost,false);
        }
        /** Native basic melee spends no fatigue. Its approach/retreat headroom
         * remains required, but can overlap the next paid cast's reserve. */
        public boolean allowsPreferredCast(int fatigue,int currentCost,int followUpCost,int nativeExecutionCost,boolean freeNativeWeapon){
            if(nativeExecutionCost<0||nativeExecutionCost>100)return false;
            if(nativeExecutionCost>0&&!leavesCapacity(fatigue,currentCost,nativeExecutionCost))return false;
            return sequenceAbilities.size()<2||followUpCost==0
                    ||leavesCapacity(fatigue,currentCost,followUpCost+(freeNativeWeapon?0:nativeExecutionCost));
        }
        /** Advisory headroom only. Pinned ordinary movement costs at most two
         * fatigue per sixteen ticks; reactive bursts/support remain independent.
         * This never debits resources or changes native movement/cooldowns. */
        public static int movementAllowance(int currentCost,int followUpCost,int ticks) {
            if(currentCost<=0||currentCost>100||followUpCost<0||followUpCost>100
                    ||currentCost+followUpCost>100||ticks<=0)return 0;
            int intervals=(Math.min(ticks,240)+15)/16;
            return Math.min(100-currentCost-followUpCost,2*intervals);
        }
        public static NpcCastPlan empty() {
            return new NpcCastPlan(Optional.empty(), Set.of(), Set.of(), Optional.empty());
        }
        /** A future reservation cannot authorize an early cast or a proof fact. */
        public Optional<String> budgetAbility(){return preferredAbility.or(()->reservedAbility);}
        public boolean allowsOptionalCast(String ability, boolean emergency) {
            return emergency || !retainedAbilities.contains(ability) && !futureAbilities.contains(ability);
        }
        /**
         * Preserve capacity for the next accessible paid action before an
         * unrelated optional cast spends it. This is advisory reservation,
         * not affordability: preferred and emergency actions still pay their
         * entire native cost through the ordinary execution gate.
         */
        public boolean allowsOptionalCast(String ability, boolean emergency, int fatigue,
                                          int candidateCost, int reservedCost) {
            if (!allowsOptionalCast(ability, emergency)) return false;
            if (emergency || budgetAbility().isEmpty() || preferredAbility.filter(ability::equals).isPresent()) return true;
            return leavesCapacity(fatigue, candidateCost, reservedCost);
        }
        /** Native offensive skills share the same resource; support selection remains outside this predicate. */
        public boolean allowsNativeOffense(int fatigue, int candidateCost, int reservedCost) {
            return budgetAbility().isEmpty() || candidateCost == 0 || leavesCapacity(fatigue, candidateCost, reservedCost);
        }
        private static boolean leavesCapacity(int fatigue, int candidateCost, int reservedCost) {
            return fatigue >= 0 && fatigue <= 100 && candidateCost > 0 && candidateCost <= 100
                    && reservedCost > 0 && reservedCost <= 100
                    && candidateCost <= 100 - fatigue - reservedCost;
        }
    }
    public static NpcCastPlan npcCastPlan(Attempt attempt) {
        return npcCastPlan(attempt,-1);
    }
    /** After the ordered sequence, continue through the existing real paid
     * hostile-outcome protocol. A preference is never activity or proof itself. */
    public static NpcCastPlan npcCastPlan(Attempt attempt,long now) {
        if (attempt == null || attempt.status() != AttemptStatus.ACTIVE || !attempt.holder().npc())
            return NpcCastPlan.empty();
        var reviewed = reviewedPrefix(attempt, false);
        if (reviewed == null || reviewed.terminal() != null) return NpcCastPlan.empty();
        var goals = goals(attempt);
        int observed = reviewed.objectives().size();
        if (observed >= goals.size()) {
            if(reviewed.continuations()>=30||now<attempt.startedAt()||now<reviewed.lastActivity()
                    ||now-reviewed.lastActivity()>MAX_IDLE_TICKS
                    ||now-attempt.startedAt()>MAX_TRIAL_TICKS)return NpcCastPlan.empty();
            // Prefer the latest authored hostile source. In Plague Partial
            // this is the paid Brood, which can actually contribute to the
            // original boss even when that boss cannot carry an infection.
            for(int i=goals.size()-1;i>=0;i--){
                var goal=goals.get(i);
                if(!goal.incoming()&&goal.kinds().stream().anyMatch(kind->kind!=Kind.HEAL&&kind!=Kind.REPAIR)){
                    boolean due=now-reviewed.lastActivity()>=600;
                    return new NpcCastPlan(due?Optional.of(goal.ability()):Optional.empty(),Set.of(),
                            due?Set.of():Set.of(goal.ability()),Optional.empty(),Optional.empty(),Optional.of(goal.ability()));
                }
            }
            return NpcCastPlan.empty();
        }
        var next = goals.get(observed);
        var preferred = next.incoming() || next.castReference() >= 0 && next.sameCast()
                ? Optional.<String>empty() : Optional.of(next.ability());
        var retained = new HashSet<String>();
        var future = new HashSet<String>();
        for (int i = observed; i < goals.size(); i++) {
            var pending = goals.get(i);
            int reference = pending.castReference();
            // The original paid source can be required again after several different objectives.
            if (!pending.incoming() && pending.sameCast() && reference >= 0 && reference < observed
                    && reviewed.objectives().get(reference).nativeCast() != null)
                retained.add(goals.get(reference).ability());
            // A later independently paid action must not be consumed as ordinary
            // fallback before its turn. Its native cooldown may exceed the
            // short authored combination window. Never reserve the current
            // requested cast, or an incoming/same-source observation.
            if (i > observed && !pending.incoming() && !(reference >= 0 && pending.sameCast())
                    && preferred.filter(pending.ability()::equals).isEmpty())
                future.add(pending.ability());
        }
        // Reactive guards, friendly repair/heal, incoming harm and outcomes
        // from an already-paid cast must retain their native target owners.
        var targetRule = preferred.isPresent() && next.targetReference() >= 0
                && next.targetReference() < observed
                && TARGETED_CAST_OUTCOMES.containsAll(next.kinds())
                ? Optional.of(new NpcTargetRule(
                        reviewed.objectives().get(next.targetReference()).target(), next.sameTarget()))
                : Optional.<NpcTargetRule>empty();
        int combinationWindow=240;
        var following = observed + 1 < goals.size() ? goals.get(observed + 1) : null;
        var followUp = preferred.isPresent() && following != null && !following.incoming()
                && !(following.castReference() >= 0 && following.sameCast())
                && following.maximumGap() <= combinationWindow
                ? Optional.of(following.ability()) : Optional.<String>empty();
        var sequence=new ArrayList<String>();
        int firstPaidGoal=-1;
        // Preserve all separately paid actions in the short authored chain.
        // A delayed observation of an already-paid source costs nothing again,
        // but cannot hide the capacity needed for the actions following it.
        for(int i=observed;i<goals.size();i++){
            var pending=goals.get(i);
            // Waiting for genuine incoming harm must not spend the response budget first.
            // Reserve its later paid actions without selecting or casting them early.
            if(pending.incoming()){
                if(i==observed&&solo(attempt))continue;
                break;
            }
            // A long personal window allows natural recovery. Do not demand
            // the whole multi-cast pool before its first affordable action.
            // While awaiting actual harm, still retain the first paid response.
            if(i>observed&&pending.maximumGap()>combinationWindow
                    &&!(solo(attempt)&&next.incoming()&&i==observed+1))break;
            if(pending.castReference()>=0&&pending.sameCast())continue;
            if(sequence.isEmpty())firstPaidGoal=i;
            sequence.add(pending.ability());
        }
        // A thirty-second lesson is not a promise that an NPC can regenerate
        // a whole next spell while defending itself. Fund one following paid
        // action, including across observations from the same existing source.
        // Do not reserve the entire four-action long chain up front.
        // Keep the same response budget before and after genuine incoming
        // harm. Otherwise optional movement can spend the following guard's
        // capacity while waiting, stranding the response once harm is observed.
        if(solo(attempt)&&(preferred.isPresent()||next.incoming())&&sequence.size()==1){
            for(int i=firstPaidGoal+1;i<goals.size();i++){
                var pending=goals.get(i);
                if(pending.incoming()||pending.maximumGap()>600)break;
                if(pending.castReference()>=0&&pending.sameCast())continue;
                sequence.add(pending.ability());followUp=Optional.of(pending.ability());break;
            }
        }
        var reserved=sequence.isEmpty()?Optional.<String>empty():Optional.of(sequence.getFirst());
        return new NpcCastPlan(preferred, retained, future, targetRule, followUp, reserved,sequence);
    }
    public static boolean readyForBoss(Attempt attempt) {
        var reviewed = reviewedPrefix(attempt, false);
        return reviewed != null && reviewed.terminal() == null && reviewed.objectives().size() == goals(attempt).size();
    }
    static Fact objectiveFact(Attempt attempt,int index) {
        var reviewed=reviewedPrefix(attempt,false);
        return reviewed!=null&&index>=0&&index<reviewed.objectives().size()?reviewed.objectives().get(index):null;
    }
    public static boolean matches(Attempt attempt, Goal goal, UUID target, UUID cast, String ability, Kind kind,
                                  double magnitude, long tick, boolean incoming) {
        var reviewed = reviewedPrefix(attempt, false);
        if (reviewed == null || reviewed.terminal() != null || next(attempt).filter(goal::equals).isEmpty()
                || !goal.ability().equals(ability) || !goal.kinds().contains(kind) || goal.incoming() != incoming
                || !Double.isFinite(magnitude) || magnitude < goal.minimum() || target == null
                || !incoming && cast == null || incoming && cast != null) return false;
        return relation(goal, reviewed.header(), reviewed.objectives(), target, cast, tick);
    }
    private static boolean relation(Goal goal, Fact header, List<Fact> previous, UUID target, UUID cast, long tick) {
        if (tick < header.tick() || tick - header.tick() > MAX_TRIAL_TICKS || target.equals(header.target()) && goal.otherPatient()) return false;
        if (previous.isEmpty() && tick - header.tick() > MAX_IDLE_TICKS) return false;
        if (!previous.isEmpty()) {
            long before = previous.getLast().tick();
            if (tick < before || tick - before > goal.maximumGap()) return false;
        }
        if (goal.targetReference() >= 0 && (goal.targetReference() >= previous.size()
                || previous.get(goal.targetReference()).target().equals(target) != goal.sameTarget())) return false;
        return goal.castReference() < 0 || goal.castReference() < previous.size()
                && java.util.Objects.equals(previous.get(goal.castReference()).nativeCast(), cast) == goal.sameCast();
    }
    public static Set<UUID> qualifyingFacts(Attempt attempt) {
        if (attempt == null || !supported(attempt.holder(), attempt.monarch()) || attempt.status() == AttemptStatus.ABANDONED) return Set.of();
        if (attempt.stage() == Stage.ATTUNED) {
            if (attempt.facts().size() != 1) return Set.of();
            var fact = attempt.facts().values().iterator().next();
            if (!fact.objective().equals(attunement(attempt.monarch())) || !fact.encounter().equals(attunementEncounter(attempt.id()))
                    || !attempt.fragment().equals(fact.target()) || fact.nativeCast() != null || fact.tick() < attempt.startedAt()) return Set.of();
        } else if (reviewedPrefix(attempt, true) == null) return Set.of();
        var facts = Set.copyOf(attempt.facts().keySet());
        return attempt.status() == AttemptStatus.COMPLETED && !attempt.qualifyingFacts().equals(facts) ? Set.of() : facts;
    }
    /** A continuation is a real paid hostile outcome after the authored sequence, never idle time. */
    public static String continuation(String monarch, Stage stage, int index, String ability) {
        if (index < 1 || index > 30 || java.util.stream.Stream.concat(goals(monarch,stage).stream(),soloGoals(monarch,stage).stream())
                .noneMatch(g -> !g.incoming() && g.ability().equals(ability)))
            throw new IllegalArgumentException("Invalid paid continuation");
        return prefix(monarch, stage) + "continuation_" + index + "/" + ability;
    }
    public static int continuationCount(Attempt attempt) {
        var reviewed = reviewedPrefix(attempt, false); return reviewed == null ? -1 : reviewed.continuations();
    }
    public static long lastProvenActivity(Attempt attempt) {
        var reviewed = reviewedPrefix(attempt, false); return reviewed == null ? -1 : reviewed.lastActivity();
    }
    private record Reviewed(Fact header, List<Fact> objectives, Fact terminal, int continuations, long lastActivity) {}
    private static Reviewed reviewedPrefix(Attempt attempt, boolean finished) {
        if (attempt == null || !supported(attempt.holder(), attempt.monarch()) || attempt.stage() == Stage.ATTUNED
                || attempt.status() == AttemptStatus.ABANDONED) return null;
        var header = headerFact(attempt);
        if (header == null || !header.event().equals(attempt.id()) || header.target() == null || header.nativeCast() != null
                || header.tick() != attempt.startedAt()
                || attempt.holder().kind() == PowerHolder.Kind.PLAYER && !header.target().equals(attempt.holder().id())) return null;
        boolean legacy = plagueBattlefieldTrial(attempt)
                && header.objective().equals(prefix("plague", attempt.stage()) + EXPEDITION_V1);
        // Header metadata also preserves failed/stale encounter history for
        // admission's one-autonomous-attempt rule. Only earned old journals
        // may validate their original damage-proxy facts.
        if (legacy && attempt.status() != AttemptStatus.COMPLETED) return null;
        var goals = legacy ? legacyPlagueGoals(attempt.stage()) : goals(attempt);
        if (goals.isEmpty()) return null;
        var byObjective = new HashMap<String, Fact>();
        for (var fact : attempt.facts().values()) {
            if (!fact.encounter().equals(header.encounter()) || byObjective.putIfAbsent(fact.objective(), fact) != null
                    && !fact.objective().startsWith(MANA) && !fact.objective().startsWith(FATIGUE)) return null;
        }
        var used = new HashSet<UUID>(); used.add(header.event()); var prior = new ArrayList<Fact>();
        boolean gap = false;
        for (var goal : goals) {
            var fact = byObjective.get(legacy ? prefix("plague", attempt.stage()) + goal.name()
                    : objective(attempt.monarch(), attempt.stage(), goal));
            if (fact == null) { gap = true; continue; }
            if (gap || fact.target() == null || !relation(goal, header, prior, fact.target(), fact.nativeCast(), fact.tick())) return null;
            if (goal.incoming()) { if (fact.nativeCast() != null) return null; }
            else {
                if (fact.nativeCast() == null) return null;
                var payment = attempt.facts().get(paymentEvent(fact.nativeCast()));
                if (payment == null || !payment.objective().equals(paymentObjective(attempt.holder(), goal.ability()))
                        || !java.util.Objects.equals(payment.target(), header.target()) || !fact.nativeCast().equals(payment.nativeCast())
                        || payment.tick() <= attempt.startedAt() || payment.tick() > fact.tick()) return null;
                used.add(payment.event());
            }
            prior.add(fact); used.add(fact.event());
        }
        int continuations = 0; long lastActivity = prior.isEmpty() ? header.tick() : prior.getLast().tick();
        var allowed = goals.stream().filter(g -> !g.incoming()).map(Goal::ability).collect(java.util.stream.Collectors.toSet());
        for (int index = 1; index <= 30; index++) {
            Fact activity = null; String source = null;
            for (String ability : allowed) {
                var found = byObjective.get(continuation(attempt.monarch(), attempt.stage(), index, ability));
                if (found != null) { if (activity != null) return null; activity = found; source = ability; }
            }
            if (activity == null) break;
            if (prior.size() != goals.size() || activity.target() == null || activity.target().equals(header.target())
                    || activity.nativeCast() == null || activity.tick() <= lastActivity
                    || activity.tick() - lastActivity > MAX_IDLE_TICKS || activity.tick() - header.tick() > MAX_TRIAL_TICKS) return null;
            var payment = attempt.facts().get(paymentEvent(activity.nativeCast()));
            if (payment == null || !payment.objective().equals(paymentObjective(attempt.holder(), source))
                    || !java.util.Objects.equals(payment.target(), header.target())
                    || !activity.nativeCast().equals(payment.nativeCast()) || payment.tick() <= attempt.startedAt()
                    || payment.tick() > activity.tick()) return null;
            used.add(payment.event()); used.add(activity.event()); continuations++; lastActivity = activity.tick();
        }
        var terminal = byObjective.get(terminal(attempt.monarch(), attempt.stage()));
        if (terminal != null) {
            if (prior.size() != goals.size() || !terminal.event().equals(terminalEvent(attempt.holder(), header.encounter()))
                    || terminal.nativeCast() != null || terminal.target() == null || terminal.target().equals(header.target())
                    || terminal.tick() < lastActivity || terminal.tick() - header.tick() > MAX_TRIAL_TICKS
                    || terminal.tick() - lastActivity > MAX_IDLE_TICKS) return null;
            used.add(terminal.event());
        }
        if (finished && terminal == null || !used.equals(attempt.facts().keySet())) return null;
        return new Reviewed(header, List.copyOf(prior), terminal, continuations, lastActivity);
    }
    public static boolean qualified(AuthorityLedger ledger, PowerHolder holder, String monarch, Stage stage) {
        if (ledger == null || stage == null || !supported(holder, monarch)) return false;
        var progress = ledger.progress(holder, monarch).orElse(null);
        if (progress == null || progress.stage().ordinal() < stage.ordinal()) return false;
        var attuned = ledger.attempts().get(progress.attunement());
        if (attuned == null || attuned.status() != AttemptStatus.COMPLETED || qualifyingFacts(attuned).isEmpty()) return false;
        var consumed = ledger.transactions().get(attuned.consumedBy());
        if (consumed == null || consumed.kind() != TxKind.CONSUME || consumed.status() != TxStatus.COMMITTED
                || !consumed.attempt().equals(attuned.id()) || !consumed.fragment().equals(progress.fragment())
                || consumed.from().holder().filter(holder::equals).isEmpty()) return false;
        Fact partialHeader = null;
        if (stage.ordinal() >= Stage.PARTIAL.ordinal()) {
            var partial = ledger.attempts().get(progress.partial());
            if (partial == null || partial.status() != AttemptStatus.COMPLETED || qualifyingFacts(partial).isEmpty()) return false;
            partialHeader = headerFact(partial);
        }
        if (stage == Stage.COMPLETE) {
            var complete = ledger.attempts().get(progress.complete());
            if (complete == null || complete.status() != AttemptStatus.COMPLETED || qualifyingFacts(complete).isEmpty()
                    || headerFact(complete).encounter().equals(partialHeader.encounter())) return false;
        }
        return true;
    }
}
