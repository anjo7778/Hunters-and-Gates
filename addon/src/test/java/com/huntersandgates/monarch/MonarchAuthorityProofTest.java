package com.huntersandgates.monarch;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.AuthorityLedgerCodec;
import com.huntersandgates.policy.AuthoritySettings;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.progression.MasteryEvidence.Kind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.policy.AuthorityLedger.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic proof fixtures test journal validation; they do not claim to earn a native trial. */
final class MonarchAuthorityProofTest {
    @Test void unchargedNativeMeleeHeadroomOverlapsRatherThanSpendsTheNextCastReserve(){
        var plan=new MonarchAuthorityProof.NpcCastPlan(java.util.Optional.of(MonarchTechniques.CREATION_MANIFESTATION),Set.of(),
                Set.of(),java.util.Optional.empty(),java.util.Optional.of(MonarchTechniques.CREATION_CONSTRUCT));
        assertTrue(plan.allowsPreferredCast(54,21,25,16,true));
        assertFalse(plan.allowsPreferredCast(55,21,25,16,true));
        assertFalse(plan.allowsPreferredCast(54,21,25,16,false));
        // A headroom requirement larger than the following cast still wins;
        // knowing that the weapon is free cannot authorize an exhausted form.
        assertFalse(plan.allowsPreferredCast(60,21,10,20,true));
        for(int fatigue=0;fatigue<=100;fatigue++)for(int headroom=1;headroom<=40;headroom++)
            if(plan.allowsPreferredCast(fatigue,21,25,headroom,true)){
                assertTrue(fatigue+21+25<=100);assertTrue(fatigue+21+headroom<=100);
            }
    }
    @Test void aPaidFormFundsItsNativeHitAndNextIndependentCastTogether(){
        var plan=new MonarchAuthorityProof.NpcCastPlan(java.util.Optional.of(MonarchTechniques.CREATION_MANIFESTATION),Set.of(),
                Set.of(),java.util.Optional.empty(),java.util.Optional.of(MonarchTechniques.CREATION_CONSTRUCT));
        // Each former separate check approves this state, although performing
        // both original actions would exceed the actual hundred-point pool.
        assertTrue(plan.allowsPreferredCast(54,21,25));
        assertTrue(plan.allowsNativeOffense(54,21,16));
        assertFalse(plan.allowsPreferredCast(54,21,25,16));
        assertTrue(plan.allowsPreferredCast(38,21,25,16));
        assertFalse(plan.allowsPreferredCast(39,21,25,16));
        for(int fatigue=0;fatigue<=100;fatigue++)for(int execution=1;execution<=40;execution++)
            if(plan.allowsPreferredCast(fatigue,21,25,execution))assertTrue(fatigue+21+25+execution<=100);
        assertFalse(plan.allowsPreferredCast(0,21,21,-1));
        assertFalse(plan.allowsPreferredCast(0,21,21,101));
        // Once the form is paid, native skills reserve only the actual future
        // Construct payment. A cheaper original strike remains a real option.
        assertTrue(plan.allowsNativeOffense(73,6,21));
        assertFalse(plan.allowsNativeOffense(73,12,21));
    }
    @Test void aFinalPaidFormStillFundsItsNativeHitWithoutInventingAnotherPayment(){
        var plan=new MonarchAuthorityProof.NpcCastPlan(java.util.Optional.of(MonarchTechniques.CREATION_MANIFESTATION),Set.of(),
                Set.of(),java.util.Optional.empty());
        assertTrue(plan.allowsPreferredCast(63,21,0,16));
        assertFalse(plan.allowsPreferredCast(64,21,0,16));
        assertTrue(plan.allowsPreferredCast(79,21,0,0));
    }
    @org.junit.jupiter.api.Test void movementHeadroomPreservesAReadyPairAfterItsNativeWait() {
        var plan=new MonarchAuthorityProof.NpcCastPlan(java.util.Optional.of("domain"),java.util.Set.of(),
                java.util.Set.of("brood"),java.util.Optional.empty(),java.util.Optional.of("brood"));
        int movement=MonarchAuthorityProof.NpcCastPlan.movementAllowance(21,21,27);
        assertEquals(4,movement);
        assertFalse(plan.allowsPreferredCast(58,21,21+movement));
        assertTrue(plan.allowsPreferredCast(54,21,21+movement));
        // Two ordinary native movement charges can occur before Brood is
        // ready; the original full-cost follow-up remains affordable.
        assertEquals(100,54+21+movement+21);
        int approach=MonarchAuthorityProof.NpcCastPlan.movementAllowance(21,21,240);
        assertFalse(plan.allowsNativeOffense(30,12,42+approach));
        assertTrue(plan.allowsNativeOffense(0,12,42+approach));
    }
    @org.junit.jupiter.api.Test void movementHeadroomCannotCreateAnImpossibleOrUnboundedReserve() {
        for(int current=1;current<=100;current++)for(int follow=0;follow<=100-current;follow++){
            int allowance=MonarchAuthorityProof.NpcCastPlan.movementAllowance(current,follow,Integer.MAX_VALUE);
            assertTrue(allowance>=0&&allowance<=30&&current+follow+allowance<=100);
        }
        assertEquals(0,MonarchAuthorityProof.NpcCastPlan.movementAllowance(100,0,27));
        assertEquals(0,MonarchAuthorityProof.NpcCastPlan.movementAllowance(60,50,27));
        assertEquals(0,MonarchAuthorityProof.NpcCastPlan.movementAllowance(0,21,27));
        assertEquals(0,MonarchAuthorityProof.NpcCastPlan.movementAllowance(21,-1,27));
        assertEquals(0,MonarchAuthorityProof.NpcCastPlan.movementAllowance(21,21,0));
    }
    private static final PowerHolder PLAYER = PowerHolder.player(id(1)), NPC = PowerHolder.nativeHunter(id(2));
    private static final UUID FRAGMENT = id(3), BODY = id(4), CONSUME = id(8);
    private static UUID id(long value) { return new UUID(0x415554484f524954L, value); }
    private static UUID random() { return UUID.randomUUID(); }

    private static AuthorityLedger attuned(PowerHolder holder, String identity) {
        var defaults = AuthoritySettings.defaults();
        var settings = new AuthoritySettings(true, true, true, true, 100, defaults.npcAccess());
        var custody = new Custody(holder.npc() ? CustodyKind.HUNTER_LOT : CustodyKind.PLAYER_INVENTORY,
                holder.id(), holder.npc() ? id(5) : holder.id());
        UUID attune = id(6), factId = id(7);
        var ledger = AuthorityLedger.empty().withSettings(settings)
                .prepareDiscovery(new Provenance(id(10), "slr_dungeon:exceptional_boss", "sololeveling:dungeon_dimension_s", id(11), 10),
                        FRAGMENT, identity, custody, id(12)).commit(id(12), id(13), 11)
                .beginAttempt(attune, holder, identity, Stage.ATTUNED, FRAGMENT, 20)
                .recordFact(attune, new Fact(factId, MonarchAuthorityProof.attunement(identity),
                        MonarchAuthorityProof.attunementEncounter(attune), FRAGMENT, null, 21))
                .prepareConsumption(CONSUME, FRAGMENT, 1, attune, 22).commit(CONSUME, id(9), 23);
        return ledger.completeAttempt(attune, Set.of(factId), CONSUME, 24);
    }
    private static Attempt header(PowerHolder holder, String identity, Stage stage, UUID instance, long started) {
        UUID attempt = random();
        var header = new Fact(attempt, MonarchAuthorityProof.header(identity, stage), instance,
                holder.npc() ? BODY : holder.id(), null, started);
        return new Attempt(attempt, holder, identity, stage, FRAGMENT, started, Map.of(attempt, header), AttemptStatus.ACTIVE, -1, Set.of(), null);
    }
    private static Attempt with(Attempt original, Fact... additions) {
        var facts = new LinkedHashMap<>(original.facts()); for (var fact : additions) facts.put(fact.event(), fact);
        return new Attempt(original.id(), original.holder(), original.monarch(), original.stage(), original.fragment(),
                original.startedAt(), facts, original.status(), original.endedAt(), original.qualifyingFacts(), original.consumedBy());
    }
    private static Attempt without(Attempt original, UUID event) {
        var facts = new LinkedHashMap<>(original.facts()); facts.remove(event);
        return new Attempt(original.id(), original.holder(), original.monarch(), original.stage(), original.fragment(),
                original.startedAt(), facts, original.status(), original.endedAt(), original.qualifyingFacts(), original.consumedBy());
    }
    private static Fact replace(Fact original, String objective, UUID encounter, UUID target, UUID cast, long tick) {
        return new Fact(original.event(), objective, encounter, target, cast, tick);
    }
    private static Attempt objectives(PowerHolder holder, String identity, Stage stage, UUID instance, long started) {
        var attempt = header(holder, identity, stage, instance, started); var prior = new ArrayList<Fact>(); long tick = started + 10;
        for (var goal : MonarchAuthorityProof.goals(identity, stage)) {
            UUID target = goal.targetReference() >= 0 && goal.sameTarget() ? prior.get(goal.targetReference()).target() : random();
            UUID cast = goal.incoming() ? null : goal.castReference() >= 0 && goal.sameCast() ? prior.get(goal.castReference()).nativeCast() : random();
            assertTrue(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), goal.kinds().iterator().next(),
                    goal.minimum(), tick, goal.incoming()), identity + " " + stage + " " + goal.name());
            if (cast != null && !attempt.facts().containsKey(MonarchAuthorityProof.paymentEvent(cast)))
                attempt = with(attempt, new Fact(MonarchAuthorityProof.paymentEvent(cast), MonarchAuthorityProof.paymentObjective(holder, goal.ability()),
                        instance, holder.npc() ? BODY : holder.id(), cast, tick - 1));
            var outcome = new Fact(random(), MonarchAuthorityProof.objective(identity, stage, goal), instance, target, cast, tick);
            attempt = with(attempt, outcome); prior.add(outcome); tick += 10;
        }
        assertTrue(MonarchAuthorityProof.readyForBoss(attempt), identity + " " + stage);
        return attempt;
    }
    private static Attempt terminal(Attempt attempt, long tick) {
        var header = MonarchAuthorityProof.headerFact(attempt);
        return with(attempt, new Fact(MonarchAuthorityProof.terminalEvent(attempt.holder(), header.encounter()),
                MonarchAuthorityProof.terminal(attempt.monarch(), attempt.stage()), header.encounter(), random(), null, tick));
    }
    private static AuthorityLedger earn(AuthorityLedger ledger, Attempt attempt) {
        ledger = ledger.beginAttempt(attempt.id(), attempt.holder(), attempt.monarch(), attempt.stage(), attempt.fragment(), attempt.startedAt());
        for (var fact : attempt.facts().values()) ledger = ledger.recordFact(attempt.id(), fact);
        long ended = attempt.facts().values().stream().mapToLong(Fact::tick).max().orElseThrow();
        return ledger.completeAttempt(attempt.id(), MonarchAuthorityProof.qualifyingFacts(attempt), CONSUME, ended);
    }
    private static Fact goalFact(Attempt attempt, int index) {
        var goal = MonarchAuthorityProof.goals(attempt.monarch(), attempt.stage()).get(index);
        return attempt.facts().values().stream().filter(f -> f.objective().equals(MonarchAuthorityProof.objective(attempt.monarch(), attempt.stage(), goal))).findFirst().orElseThrow();
    }
    /** Frozen pre-infection journal shape, independent of the current goal factory. */
    private static Attempt legacyPlagueAward(PowerHolder holder, Stage stage, UUID instance, long started) {
        UUID attempt = random(), first = random(), second = random(), domain = random(), brood = random(), mantle = random();
        String prefix = "authority_plague_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "/";
        String[] names = stage == Stage.PARTIAL ? new String[]{"colony_takes_hold", "brood_converges"}
                : new String[]{"colony_origin", "colony_spreads", "brood_reinforces", "living_colony_strikes"};
        String[] abilities = stage == Stage.PARTIAL ? new String[]{"monarch_plague_domain", "monarch_plague_brood"}
                : new String[]{"monarch_plague_domain", "monarch_plague_domain", "monarch_plague_brood", "monarch_plague_manifestation"};
        UUID[] targets = stage == Stage.PARTIAL ? new UUID[]{first, first} : new UUID[]{first, second, first, second};
        UUID[] casts = stage == Stage.PARTIAL ? new UUID[]{domain, brood} : new UUID[]{domain, domain, brood, mantle};
        var facts = new LinkedHashMap<UUID, Fact>();
        facts.put(attempt, new Fact(attempt, prefix + "expedition_v1", instance, holder.npc() ? BODY : holder.id(), null, started));
        for (int i = 0; i < names.length; i++) {
            long tick = started + (i + 1) * 10;
            UUID payment = MonarchAuthorityProof.paymentEvent(casts[i]);
            facts.putIfAbsent(payment, new Fact(payment, MonarchAuthorityProof.paymentObjective(holder, abilities[i]),
                    instance, holder.npc() ? BODY : holder.id(), casts[i], tick - 1));
            UUID event = random();
            facts.put(event, new Fact(event, prefix + names[i], instance, targets[i], casts[i], tick));
        }
        UUID terminal = MonarchAuthorityProof.terminalEvent(holder, instance);
        facts.put(terminal, new Fact(terminal, prefix + "exceptional_defeat_v1", instance, random(), null, started + 200));
        return new Attempt(attempt, holder, "plague", stage, FRAGMENT, started, facts,
                AttemptStatus.COMPLETED, started + 200, Set.copyOf(facts.keySet()), CONSUME);
    }
    /** Reconstruct an already-completed synthetic old save; never use the new live grant matcher. */
    private static AuthorityLedger retainLegacyAward(AuthorityLedger ledger, Attempt award) {
        ledger = ledger.beginAttempt(award.id(), award.holder(), award.monarch(), award.stage(), award.fragment(), award.startedAt());
        for (var fact : award.facts().values()) ledger = ledger.recordFact(award.id(), fact);
        return ledger.completeAttempt(award.id(), award.qualifyingFacts(), CONSUME, award.endedAt());
    }

    @Test void allNineNativeIdentitiesHaveDistinctPaidPartialAndCompleteSequences() {
        var partialShapes = new java.util.HashSet<List<String>>(); var fullShapes = new java.util.HashSet<List<String>>();
        for (String identity : MonarchAuthorityProof.IDENTITIES) {
            var first = objectives(NPC, identity, Stage.PARTIAL, random(), 100);
            var full = objectives(NPC, identity, Stage.COMPLETE, random(), 1000);
            assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(first, 300)).size() >= 5);
            assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(full, 1300)).size() >= 8);
            partialShapes.add(MonarchAuthorityProof.goals(identity, Stage.PARTIAL).stream().map(g -> g.ability() + g.kinds()).toList());
            fullShapes.add(MonarchAuthorityProof.goals(identity, Stage.COMPLETE).stream().map(g -> g.ability() + g.kinds()).toList());
        }
        assertEquals(9, partialShapes.size()); assertEquals(9, fullShapes.size());
    }
    @Test void npcAdvisoryPreferenceRequestsOnlyNewPaymentsAcrossEveryAuthoredPrefix() {
        for (String identity : MonarchAuthorityProof.IDENTITIES) {
            for (var stage : List.of(Stage.PARTIAL, Stage.COMPLETE)) {
                var full = objectives(NPC, identity, stage, random(), 100);
                var initial = MonarchAuthorityProof.headerFact(full);
                var prefix = new Attempt(full.id(), full.holder(), full.monarch(), full.stage(), full.fragment(),
                        full.startedAt(), Map.of(initial.event(), initial), AttemptStatus.ACTIVE, -1, Set.of(), null);
                var goals = MonarchAuthorityProof.goals(identity, stage);
                for (int i = 0; i < goals.size(); i++) {
                    var goal = goals.get(i);
                    assertEquals(goal, MonarchAuthorityProof.next(prefix).orElseThrow());
                    var expected = goal.incoming() || goal.castReference() >= 0 && goal.sameCast()
                            ? java.util.Optional.<String>empty() : java.util.Optional.of(goal.ability());
                    assertEquals(expected, MonarchAuthorityProof.nextPaidCastAbility(prefix), identity + " " + goal.name());
                    var retained = !goal.incoming() && goal.castReference() >= 0 && goal.sameCast()
                            ? java.util.Optional.of(goal.ability()) : java.util.Optional.<String>empty();
                    assertEquals(retained, MonarchAuthorityProof.retainedCastAbility(prefix),
                            identity + " " + stage + " " + goal.name());
                    assertFalse(expected.isPresent() && retained.isPresent(),
                            "A new payment and a retained-source follow-up are mutually exclusive");
                    var plan = MonarchAuthorityProof.npcCastPlan(prefix);
                    assertEquals(expected, plan.preferredAbility());
                    var targetRule = plan.targetRule();
                    var offensiveKinds = Set.of(Kind.BEAM, Kind.DOMAIN, Kind.INFECTION, Kind.INFECTION_SPREAD, Kind.SUMMON_ASSIST,
                            Kind.TRANSFORMATION, Kind.TELEPORT);
                    boolean targeted = expected.isPresent() && goal.targetReference() >= 0
                            && offensiveKinds.containsAll(goal.kinds());
                    assertEquals(targeted, targetRule.isPresent(), identity + " " + stage + " " + goal.name());
                    if (targeted) {
                        UUID reference = goalFact(full, goal.targetReference()).target();
                        var rule = targetRule.orElseThrow();
                        assertEquals(reference, rule.reference());
                        assertEquals(goal.sameTarget(), rule.sameTarget());
                        assertEquals(goal.sameTarget(), rule.matches(reference));
                        assertEquals(!goal.sameTarget(), rule.matches(id(987)));
                        assertFalse(rule.matches(null));
                    }
                    var needed = new java.util.HashSet<String>();
                    for (int pending = i; pending < goals.size(); pending++) {
                        var future = goals.get(pending);
                        if (future.sameCast() && future.castReference() >= 0 && future.castReference() < i)
                            needed.add(goals.get(future.castReference()).ability());
                    }
                    assertEquals(needed, plan.retainedAbilities(), identity + " " + stage + " " + goal.name());
                    var upcoming = new java.util.HashSet<String>();
                    for (int j = i + 1; j < goals.size(); j++) {
                        var later = goals.get(j);
                        if (!later.incoming() && !(later.castReference() >= 0 && later.sameCast())
                                && expected.filter(later.ability()::equals).isEmpty())
                            upcoming.add(later.ability());
                    }
                    assertEquals(upcoming, plan.futureAbilities(), identity + " " + stage + " " + goal.name());
                    for (var authored : goals) {
                        assertEquals(!needed.contains(authored.ability()) && !upcoming.contains(authored.ability()),
                                plan.allowsOptionalCast(authored.ability(), false));
                        assertTrue(plan.allowsOptionalCast(authored.ability(), true), "Emergency native priorities are preserved");
                    }
                    assertTrue(plan.allowsOptionalCast("unrelated_native_custom_ability", false));
                    expected.ifPresent(ability -> assertTrue(plan.allowsOptionalCast(ability, false),
                            "The authored new payment cannot conflict with a retained original source"));
                    var fact = goalFact(full, i);
                    if (fact.nativeCast() != null) {
                        var paid = full.facts().get(MonarchAuthorityProof.paymentEvent(fact.nativeCast()));
                        if (!prefix.facts().containsKey(paid.event())) prefix = with(prefix, paid);
                    }
                    prefix = with(prefix, fact);
                }
                assertTrue(MonarchAuthorityProof.readyForBoss(prefix));
                assertTrue(MonarchAuthorityProof.nextPaidCastAbility(prefix).isEmpty());
                assertTrue(MonarchAuthorityProof.retainedCastAbility(prefix).isEmpty());
            }
        }
    }
    @Test void completeShadowRetainsMantleAcrossRetinueAndReleasesEachSourceAfterItsLastUse() {
        var full = objectives(NPC, "shadow", Stage.COMPLETE, random(), 100);
        var header = MonarchAuthorityProof.headerFact(full);
        var prefix = new Attempt(full.id(), full.holder(), full.monarch(), full.stage(), full.fragment(),
                full.startedAt(), Map.of(header.event(), header), AttemptStatus.ACTIVE, -1, Set.of(), null);
        String mantle = MonarchTechniques.SHADOW_MANIFESTATION, retinue = MonarchTechniques.SHADOW_RETINUE;
        var first = goalFact(full, 0);
        prefix = with(prefix, full.facts().get(MonarchAuthorityProof.paymentEvent(first.nativeCast())), first);
        var plan = MonarchAuthorityProof.npcCastPlan(prefix);
        assertEquals(Set.of(mantle), plan.retainedAbilities());
        assertEquals(java.util.Optional.of(retinue), plan.preferredAbility());
        assertTrue(plan.allowsOptionalCast(retinue, false));
        assertFalse(plan.allowsOptionalCast(mantle, false));
        assertTrue(plan.allowsOptionalCast(mantle, true));
        var second = goalFact(full, 1);
        prefix = with(prefix, full.facts().get(MonarchAuthorityProof.paymentEvent(second.nativeCast())), second);
        assertEquals(Set.of(mantle, retinue), MonarchAuthorityProof.npcCastPlan(prefix).retainedAbilities());
        prefix = with(prefix, goalFact(full, 2));
        assertEquals(Set.of(mantle), MonarchAuthorityProof.npcCastPlan(prefix).retainedAbilities());
        prefix = with(prefix, goalFact(full, 3));
        assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(prefix));
        assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(
                without(full, MonarchAuthorityProof.paymentEvent(first.nativeCast()))));
        assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(
                header(PLAYER, "frost", Stage.PARTIAL, random(), 100)));
        assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(null));
    }
    @Test void plagueReservesBroodUntilColonyOutcomeAndReleasesAfterItsFinalGoal() {
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var header = MonarchAuthorityProof.headerFact(full);
        var start = new Attempt(full.id(), full.holder(), full.monarch(), full.stage(), full.fragment(),
                full.startedAt(), Map.of(header.event(), header), AttemptStatus.ACTIVE, -1, Set.of(), null);
        String colony = MonarchTechniques.PLAGUE_DOMAIN, brood = MonarchTechniques.PLAGUE_BROOD;
        var plan = MonarchAuthorityProof.npcCastPlan(start);
        assertEquals(java.util.Optional.of(colony), plan.preferredAbility());
        assertEquals(Set.of(brood), plan.futureAbilities());
        assertFalse(plan.allowsOptionalCast(brood, false));
        assertTrue(plan.allowsOptionalCast(brood, true));
        var first = goalFact(full, 0);
        var afterColony = with(start, full.facts().get(MonarchAuthorityProof.paymentEvent(first.nativeCast())), first);
        plan = MonarchAuthorityProof.npcCastPlan(afterColony);
        assertEquals(java.util.Optional.of(brood), plan.preferredAbility());
        assertTrue(plan.futureAbilities().isEmpty());
        assertTrue(plan.allowsOptionalCast(brood, false));
        assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(full));
    }

    @Test void plagueFollowUpKeepsNativeFatigueForBroodInsteadOfCheaperOptionalPoison() {
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var brood = goalFact(full, 1);
        var afterColony = without(without(full, brood.event()), MonarchAuthorityProof.paymentEvent(brood.nativeCast()));
        var plan = MonarchAuthorityProof.npcCastPlan(afterColony);
        assertEquals(java.util.Optional.of(MonarchTechniques.PLAGUE_BROOD), plan.preferredAbility());
        // The observed native failure had 84 fatigue, a 21-cost Brood and
        // an unrelated 12-cost poison that the old ID-only filter allowed.
        assertTrue(plan.allowsOptionalCast("poison_2", false));
        assertFalse(plan.allowsOptionalCast("poison_2", false, 84, 12, 21));
        assertFalse(plan.allowsOptionalCast("poison_2", false, 79, 12, 21),
                "Recovering just enough for Brood must not reopen unrelated spending");
        assertTrue(plan.allowsOptionalCast("poison_2", false, 67, 12, 21),
                "A surplus may fund another action while preserving the full 21-cost reserve");
        assertFalse(plan.allowsOptionalCast("poison_2", false, 68, 12, 21));
        assertTrue(plan.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD, false, 84, 21, 21),
                "Reservation never replaces the preferred action's real affordability check");
        assertTrue(plan.allowsOptionalCast("poison_2", true, 84, 12, 21),
                "Existing emergency recovery and charged guard priorities retain their own native gates");
    }

    @Test void fatigueReservationPreservesFirstGoalSourceCooldownAndEmergencyRules() {
        var first = MonarchAuthorityProof.npcCastPlan(header(NPC, "plague", Stage.PARTIAL, random(), 100));
        assertFalse(first.allowsOptionalCast("poison_1", false, 84, 12, 21),
                "The first requested paid action also keeps its native capacity");
        assertFalse(first.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD, false, 0, 21, 21),
                "Spare fatigue cannot spend a later objective's reserved cooldown early");
        assertTrue(first.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD, true, 84, 21, 21));

        var shadow = objectives(NPC, "shadow", Stage.COMPLETE, random(), 100);
        var header = MonarchAuthorityProof.headerFact(shadow); var mantle = goalFact(shadow, 0);
        var prefix = new Attempt(shadow.id(), shadow.holder(), shadow.monarch(), shadow.stage(), shadow.fragment(),
                shadow.startedAt(), Map.of(header.event(), header), AttemptStatus.ACTIVE, -1, Set.of(), null);
        prefix = with(prefix, shadow.facts().get(MonarchAuthorityProof.paymentEvent(mantle.nativeCast())), mantle);
        var retained = MonarchAuthorityProof.npcCastPlan(prefix);
        assertFalse(retained.allowsOptionalCast(MonarchTechniques.SHADOW_MANIFESTATION, false, 0, 21, 21),
                "Budget availability cannot replace an original paid source still needed by the trial");
        assertTrue(retained.allowsOptionalCast(MonarchTechniques.SHADOW_MANIFESTATION, true, 84, 21, 21));

        for (int invalid : new int[]{-1, 101, Integer.MAX_VALUE})
            assertFalse(first.allowsOptionalCast("poison_1", false, invalid, 12, 21));
        for (int invalid : new int[]{-1, 0, 101, Integer.MAX_VALUE}) {
            assertFalse(first.allowsOptionalCast("poison_1", false, 0, invalid, 21));
            assertFalse(first.allowsOptionalCast("poison_1", false, 0, 12, invalid));
        }
    }

    @Test void fatigueReservationEndsWithInactivePlansAndFundsOnlyFuturePaymentsAcrossSameSourceGoals() {
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var abandoned = new Attempt(full.id(), full.holder(), full.monarch(), full.stage(), full.fragment(),
                full.startedAt(), full.facts(), AttemptStatus.ABANDONED, 300, Set.of(), null);
        var colony = goalFact(full, 0);
        var invalid = without(full, MonarchAuthorityProof.paymentEvent(colony.nativeCast()));
        var destruction = objectives(NPC, "destruction", Stage.PARTIAL, random(), 100);
        var initial = MonarchAuthorityProof.headerFact(destruction); var breath = goalFact(destruction, 0);
        var sameSource = new Attempt(destruction.id(), destruction.holder(), destruction.monarch(), destruction.stage(),
                destruction.fragment(), destruction.startedAt(), Map.of(initial.event(), initial), AttemptStatus.ACTIVE, -1, Set.of(), null);
        sameSource = with(sameSource, destruction.facts().get(MonarchAuthorityProof.paymentEvent(breath.nativeCast())), breath);
        for (var plan : List.of(MonarchAuthorityProof.NpcCastPlan.empty(),
                MonarchAuthorityProof.npcCastPlan(header(PLAYER, "plague", Stage.PARTIAL, random(), 100)),
                MonarchAuthorityProof.npcCastPlan(full), MonarchAuthorityProof.npcCastPlan(abandoned),
                MonarchAuthorityProof.npcCastPlan(invalid),
                MonarchAuthorityProof.npcCastPlan(header(NPC, "judgment", Stage.PARTIAL, random(), 100)),
                MonarchAuthorityProof.npcCastPlan(destruction))) {
            assertTrue(plan.preferredAbility().isEmpty());
            assertTrue(plan.allowsOptionalCast("unrelated_native_custom_ability", false, 84, 12, 21),
                    "An inactive or incoming goal creates no new paid-action reserve");
        }
        var waiting=MonarchAuthorityProof.npcCastPlan(sameSource);
        assertTrue(waiting.preferredAbility().isEmpty(),"The paid breath's sweep cannot request another breath payment");
        assertEquals(List.of(MonarchTechniques.DESTRUCTION_MANIFESTATION),waiting.sequenceAbilities());
        assertFalse(waiting.allowsOptionalCast("unrelated_native_custom_ability",false,84,12,21),
                "The later independently paid transformation still needs its actual capacity");
        assertFalse(waiting.allowsOptionalCast(MonarchTechniques.DESTRUCTION_MANIFESTATION,false),
                "The later transformation cannot cast before the original breath sweep is observed");
        assertTrue(waiting.allowsOptionalCast("emergency_guard",true));
    }

    @Test void nativeOffensiveSpendingPreservesTheNextPaidTrialActionAtExactBoundaries() {
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var brood = goalFact(full, 1);
        var plan = MonarchAuthorityProof.npcCastPlan(without(without(full, brood.event()),
                MonarchAuthorityProof.paymentEvent(brood.nativeCast())));
        assertFalse(plan.allowsNativeOffense(73, 16, 21), "The observed Slash Fury debit would consume Brood capacity");
        assertTrue(plan.allowsNativeOffense(63, 16, 21));
        assertFalse(plan.allowsNativeOffense(64, 16, 21));
        assertFalse(plan.allowsNativeOffense(84, 12, 21));
        assertTrue(plan.allowsNativeOffense(100, 0, 21), "A genuinely free action consumes no reserved capacity");
        var first = MonarchAuthorityProof.npcCastPlan(header(NPC, "plague", Stage.PARTIAL, random(), 100));
        assertFalse(first.allowsNativeOffense(84, 12, 21), "The first paid objective receives the same reservation");
        for (int invalid : new int[]{-1, 101, Integer.MAX_VALUE})
            assertFalse(plan.allowsNativeOffense(invalid, 12, 21));
        for (int invalid : new int[]{-1, 101, Integer.MAX_VALUE})
            assertFalse(plan.allowsNativeOffense(0, invalid, 21));
        for (int invalid : new int[]{-1, 0, 101, Integer.MAX_VALUE})
            assertFalse(plan.allowsNativeOffense(0, 12, invalid));
    }

    @Test void nativeOffensiveReservationDoesNotExtendToPlayersOrPassiveAndRetiredPlans() {
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var abandoned = new Attempt(full.id(), full.holder(), full.monarch(), full.stage(), full.fragment(),
                full.startedAt(), full.facts(), AttemptStatus.ABANDONED, 300, Set.of(), null);
        for (var plan : List.of(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(full),
                MonarchAuthorityProof.npcCastPlan(abandoned),
                MonarchAuthorityProof.npcCastPlan(header(PLAYER, "plague", Stage.PARTIAL, random(), 100)),
                MonarchAuthorityProof.npcCastPlan(header(NPC, "judgment", Stage.PARTIAL, random(), 100)))) {
            assertTrue(plan.preferredAbility().isEmpty());
            assertTrue(plan.allowsNativeOffense(84, 12, 21));
            assertTrue(plan.allowsNativeOffense(-1, -1, -1), "An absent reservation cannot replace ordinary native validation");
        }
    }

    @Test void consecutivePaidTrialActionsReserveTheirActualCombinedCapacity() {
        var plan = MonarchAuthorityProof.npcCastPlan(header(NPC, "plague", Stage.PARTIAL, random(), 100));
        assertEquals(java.util.Optional.of(MonarchTechniques.PLAGUE_BROOD), plan.followUpAbility());
        assertFalse(plan.allowsPreferredCast(74, 21, 21), "The observed late Domain payment would strand Brood");
        assertTrue(plan.allowsPreferredCast(58, 21, 21));
        assertFalse(plan.allowsPreferredCast(59, 21, 21));
        assertFalse(plan.allowsOptionalCast("poison_1", false, 47, 12, 42));
        assertTrue(plan.allowsOptionalCast("poison_1", false, 46, 12, 42));
        assertFalse(plan.allowsNativeOffense(47, 12, 42));
        assertTrue(plan.allowsPreferredCast(74, 21, 0), "An unavailable follow-up cannot reserve capacity");
        var full = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var brood = goalFact(full, 1);
        var last = MonarchAuthorityProof.npcCastPlan(without(without(full, brood.event()),
                MonarchAuthorityProof.paymentEvent(brood.nativeCast())));
        assertTrue(last.followUpAbility().isEmpty());
        assertTrue(last.allowsPreferredCast(79, 21, 21));
        assertTrue(MonarchAuthorityProof.npcCastPlan(header(PLAYER, "plague", Stage.PARTIAL, random(), 100)).followUpAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(header(NPC, "plague", Stage.COMPLETE, random(), 100)).followUpAbility().isEmpty(),
                "An intervening same-source spread observation does not invent a second paid cast");
        assertTrue(MonarchAuthorityProof.npcCastPlan(header(NPC, "judgment", Stage.PARTIAL, random(), 100)).followUpAbility().isEmpty());
        for (int bad : new int[]{-1, 101, Integer.MAX_VALUE}) assertFalse(plan.allowsPreferredCast(bad,21,21));
    }

    @Test void completeBudgetIncludesLaterPaymentsAcrossTheSameDomainSpreadObservation(){
        var attempt=header(NPC,"plague",Stage.COMPLETE,random(),100);
        var plan=MonarchAuthorityProof.npcCastPlan(attempt);
        assertEquals(List.of(MonarchTechniques.PLAGUE_DOMAIN,MonarchTechniques.PLAGUE_BROOD,
                MonarchTechniques.PLAGUE_MANIFESTATION),plan.sequenceAbilities());
        assertTrue(plan.followUpAbility().isEmpty(),"The spread observation cannot invent another Domain payment");
        assertFalse(plan.allowsPreferredCast(38,21,42),"Paying Domain must leave both later independent payments fundable");
        assertTrue(plan.allowsPreferredCast(37,21,42));
        assertFalse(plan.allowsOptionalCast("unrelated_offense",false,30,12,63));
        assertTrue(plan.allowsOptionalCast("emergency_heal",true,99,21,63));
        assertEquals(1,attempt.facts().size(),"Budgeting never writes an observation or payment");
    }
    @Test void waitingForPaidDomainSpreadReservesFutureCostsWithoutCastingThemEarly(){
        var full=objectives(NPC,"plague",Stage.COMPLETE,random(),100);var waiting=full;
        for(int i=3;i>=1;i--){
            var outcome=goalFact(full,i);waiting=without(waiting,outcome.event());
            if(i!=1)waiting=without(waiting,MonarchAuthorityProof.paymentEvent(outcome.nativeCast()));
        }
        var facts=waiting.facts();var plan=MonarchAuthorityProof.npcCastPlan(waiting);
        assertTrue(plan.preferredAbility().isEmpty());
        assertEquals(MonarchTechniques.PLAGUE_BROOD,plan.budgetAbility().orElseThrow());
        assertEquals(List.of(MonarchTechniques.PLAGUE_BROOD,MonarchTechniques.PLAGUE_MANIFESTATION),plan.sequenceAbilities());
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD,false));
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.PLAGUE_MANIFESTATION,false));
        assertFalse(plan.allowsNativeOffense(50,12,42));
        assertTrue(plan.allowsOptionalCast("emergency_guard",true));
        assertEquals(facts,waiting.facts());assertFalse(MonarchAuthorityProof.readyForBoss(waiting));
    }
    @Test void paidSequenceReservationIsImmutableAndLeavesPlayerAndIncomingOwnersAlone(){
        var plan=MonarchAuthorityProof.npcCastPlan(header(NPC,"plague",Stage.COMPLETE,random(),100));
        assertThrows(UnsupportedOperationException.class,()->plan.sequenceAbilities().clear());
        assertTrue(MonarchAuthorityProof.npcCastPlan(header(PLAYER,"plague",Stage.COMPLETE,random(),100)).sequenceAbilities().isEmpty());
        var reactive=MonarchAuthorityProof.npcCastPlan(header(NPC,"judgment",Stage.PARTIAL,random(),100));
        assertTrue(reactive.sequenceAbilities().isEmpty());assertTrue(reactive.budgetAbility().isEmpty());
    }
    @Test void plagueColonyUsesOneEstablishedInfectionInsteadOfDamageMagnitudeForBothHolders() {
        for (var holder : List.of(PLAYER, NPC)) for (var stage : List.of(Stage.PARTIAL, Stage.COMPLETE)) {
            var attempt = header(holder, "plague", stage, random(), 100);
            var goal = MonarchAuthorityProof.next(attempt).orElseThrow();
            UUID target = random(), cast = random();
            assertTrue(MonarchAuthorityProof.headerFact(attempt).objective().endsWith("/expedition_infection_v2"));
            assertTrue(MonarchAuthorityProof.objective("plague", stage, goal).endsWith("_infection_v2"));
            for (var kind : List.of(Kind.INFECTION, Kind.INFECTION_SPREAD))
                assertTrue(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), kind, 1, 110, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), Kind.DOMAIN, .3723, 110, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), Kind.DOMAIN, 100, 110, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), Kind.INFECTION, .3723, 110, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, goal, target, null, goal.ability(), Kind.INFECTION, 1, 110, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, goal, target, cast, goal.ability(), Kind.INFECTION, 1, 99, false));
        }
        assertEquals("authority_frost_partial/expedition_v1", MonarchAuthorityProof.header("frost", Stage.PARTIAL));
        assertEquals(1, MonarchAuthorityProof.goals("plague", Stage.PARTIAL).get(1).minimum());
        assertEquals(1, MonarchAuthorityProof.goals("plague", Stage.COMPLETE).get(3).minimum());
    }

    @Test void plagueSpreadRequiresActualTransmissionFromTheSamePaidCastToAnotherTarget() {
        for (var holder : List.of(PLAYER, NPC)) {
            var full = objectives(holder, "plague", Stage.COMPLETE, random(), 100);
            var first = goalFact(full, 0); var header = MonarchAuthorityProof.headerFact(full);
            var attempt = new Attempt(full.id(), holder, "plague", Stage.COMPLETE, FRAGMENT, 100,
                    Map.of(header.event(), header), AttemptStatus.ACTIVE, -1, Set.of(), null);
            attempt = with(attempt, full.facts().get(MonarchAuthorityProof.paymentEvent(first.nativeCast())), first);
            var spread = MonarchAuthorityProof.next(attempt).orElseThrow();
            UUID target = random(); long tick = first.tick() + 120;
            assertTrue(MonarchAuthorityProof.matches(attempt, spread, target, first.nativeCast(), spread.ability(), Kind.INFECTION_SPREAD, 1, tick, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, spread, target, first.nativeCast(), spread.ability(), Kind.INFECTION, 1, tick, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, spread, target, first.nativeCast(), spread.ability(), Kind.DOMAIN, 100, tick, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, spread, first.target(), first.nativeCast(), spread.ability(), Kind.INFECTION_SPREAD, 1, tick, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, spread, target, random(), spread.ability(), Kind.INFECTION_SPREAD, 1, tick, false));
            assertFalse(MonarchAuthorityProof.matches(attempt, spread, target, first.nativeCast(), spread.ability(), Kind.INFECTION_SPREAD, 1, tick + 1, false));
            assertEquals(java.util.Optional.of(MonarchTechniques.PLAGUE_DOMAIN), MonarchAuthorityProof.retainedCastAbility(attempt));
        }
    }

    @Test void newPlagueProtocolsRetainBothHolderChainsAcrossUnchangedSaveSchema() {
        for (var holder : List.of(PLAYER, NPC)) {
            var ledger = earn(attuned(holder, "plague"), terminal(objectives(holder, "plague", Stage.PARTIAL, random(), 100), 300));
            ledger = earn(ledger, terminal(objectives(holder, "plague", Stage.COMPLETE, random(), 1000), 1300));
            var saved = AuthorityLedgerCodec.write(ledger);
            var loaded = AuthorityLedgerCodec.read(saved);
            assertEquals(1, saved.getInt("schema"));
            assertEquals(saved, AuthorityLedgerCodec.write(loaded));
            assertTrue(MonarchAuthorityProof.qualified(loaded, holder, "plague", Stage.COMPLETE));
            assertTrue(loaded.attempts().values().stream().filter(a -> a.stage() != Stage.ATTUNED)
                    .allMatch(a -> MonarchAuthorityProof.headerFact(a).objective().endsWith("/expedition_infection_v2")));
        }
    }

    @Test void completedLegacyPlagueAwardsStayHistoricalWithoutRewritingTheirFacts() {
        for (var holder : List.of(PLAYER, NPC)) {
            var partial = legacyPlagueAward(holder, Stage.PARTIAL, random(), 100);
            var complete = legacyPlagueAward(holder, Stage.COMPLETE, random(), 1000);
            var ledger = retainLegacyAward(retainLegacyAward(attuned(holder, "plague"), partial), complete);
            var saved = AuthorityLedgerCodec.write(ledger); var loaded = AuthorityLedgerCodec.read(saved);
            assertTrue(MonarchAuthorityProof.qualified(loaded, holder, "plague", Stage.PARTIAL));
            assertTrue(MonarchAuthorityProof.qualified(loaded, holder, "plague", Stage.COMPLETE));
            assertEquals(partial.facts(), loaded.attempts().get(partial.id()).facts());
            assertEquals(complete.facts(), loaded.attempts().get(complete.id()).facts());
            assertEquals(saved, AuthorityLedgerCodec.write(loaded));
            assertTrue(complete.facts().values().stream().noneMatch(f -> f.objective().endsWith("_infection_v2")));
            assertTrue(MonarchAuthorityProof.next(loaded.attempts().get(complete.id())).isEmpty());
            assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(complete));
        }
    }

    @Test void retainedLegacyPartialCanPrecedeANewDistinctInfectionCompleteTrial() {
        for (var holder : List.of(PLAYER, NPC)) {
            var partial = legacyPlagueAward(holder, Stage.PARTIAL, random(), 100);
            var ledger = retainLegacyAward(attuned(holder, "plague"), partial);
            ledger = earn(ledger, terminal(objectives(holder, "plague", Stage.COMPLETE, random(), 1000), 1300));
            assertTrue(MonarchAuthorityProof.qualified(ledger, holder, "plague", Stage.COMPLETE));
            assertEquals(partial.facts(), ledger.attempts().get(partial.id()).facts());
        }
    }

    @Test void unfinishedLegacyPlagueJournalsRetainEncounterHistoryWithoutResumingOrEarning() {
        for (var holder : List.of(PLAYER, NPC)) for (var stage : List.of(Stage.PARTIAL, Stage.COMPLETE)) {
            UUID instance = random(); var old = legacyPlagueAward(holder, stage, instance, 100);
            for (var status : List.of(AttemptStatus.ACTIVE, AttemptStatus.ABANDONED)) {
                for (var facts : List.of(old.facts(), Map.of(old.id(), old.facts().get(old.id())))) {
                    var unfinished = new Attempt(old.id(), holder, "plague", stage, FRAGMENT, old.startedAt(), facts,
                            status, status == AttemptStatus.ACTIVE ? -1 : old.endedAt(), Set.of(), null);
                    var retainedHeader = MonarchAuthorityProof.headerFact(unfinished);
                    assertNotNull(retainedHeader, "Autonomous admission must still see the original attempted instance");
                    assertEquals(instance, retainedHeader.encounter());
                    assertEquals(old.facts().get(old.id()), retainedHeader);
                    assertTrue(MonarchAuthorityProof.qualifyingFacts(unfinished).isEmpty());
                    assertTrue(MonarchAuthorityProof.next(unfinished).isEmpty());
                    assertFalse(MonarchAuthorityProof.readyForBoss(unfinished));
                    assertEquals(-1, MonarchAuthorityProof.lastProvenActivity(unfinished));
                    assertEquals(MonarchAuthorityProof.NpcCastPlan.empty(), MonarchAuthorityProof.npcCastPlan(unfinished));
                }
            }
        }
    }

    @Test void mixedUnknownAndTamperedLegacyPlagueProofsAreRejected() {
        for (var holder : List.of(PLAYER, NPC)) for (var stage : List.of(Stage.PARTIAL, Stage.COMPLETE)) {
            var old = legacyPlagueAward(holder, stage, random(), 100); var oldHeader = MonarchAuthorityProof.headerFact(old);
            var current = terminal(objectives(holder, "plague", stage, random(), 100), 300);
            var newHeader = MonarchAuthorityProof.headerFact(current); var newColony = goalFact(current, 0);
            String firstName = stage == Stage.PARTIAL ? "colony_takes_hold" : "colony_origin";
            var oldColony = old.facts().values().stream().filter(f -> f.objective().endsWith("/" + firstName)).findFirst().orElseThrow();
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, replace(oldHeader, newHeader.objective(),
                    oldHeader.encounter(), oldHeader.target(), null, oldHeader.tick()))).isEmpty());
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, replace(oldColony, newColony.objective(),
                    oldColony.encounter(), oldColony.target(), oldColony.nativeCast(), oldColony.tick()))).isEmpty());
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(current, replace(newColony, oldColony.objective(),
                    newColony.encounter(), newColony.target(), newColony.nativeCast(), newColony.tick()))).isEmpty());
            var duplicate = new Fact(random(), newHeader.objective(), oldHeader.encounter(), oldHeader.target(), null, oldHeader.tick());
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, duplicate)).isEmpty());
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, replace(oldHeader,
                    oldHeader.objective().replace("expedition_v1", "expedition_v99"), oldHeader.encounter(), oldHeader.target(), null, oldHeader.tick()))).isEmpty());
            var payment = old.facts().get(MonarchAuthorityProof.paymentEvent(oldColony.nativeCast()));
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, replace(payment, payment.objective(),
                    payment.encounter(), random(), payment.nativeCast(), payment.tick()))).isEmpty());
            assertTrue(MonarchAuthorityProof.qualifyingFacts(with(old, replace(payment, payment.objective(),
                    payment.encounter(), payment.target(), payment.nativeCast(), oldColony.tick() + 1))).isEmpty());
        }
    }

    @Test void judgmentReservesItsPaidActionsUntilOriginalIncomingHarm() {
        var start = header(NPC, "judgment", Stage.PARTIAL, random(), 100);
        var plan = MonarchAuthorityProof.npcCastPlan(start);
        assertTrue(plan.preferredAbility().isEmpty());
        assertEquals(Set.of(MonarchTechniques.JUDGMENT_DOMAIN, MonarchTechniques.JUDGMENT_MANIFESTATION),
                plan.futureAbilities());
        assertFalse(plan.allowsOptionalCast(MonarchTechniques.JUDGMENT_DOMAIN, false));
        assertTrue(plan.allowsOptionalCast(MonarchTechniques.JUDGMENT_MANIFESTATION, true));
        var goal = MonarchAuthorityProof.next(start).orElseThrow();
        var harm = new Fact(random(), MonarchAuthorityProof.objective("judgment", Stage.PARTIAL, goal),
                MonarchAuthorityProof.headerFact(start).encounter(), random(), null, 110);
        plan = MonarchAuthorityProof.npcCastPlan(with(start, harm));
        assertEquals(java.util.Optional.of(MonarchTechniques.JUDGMENT_DOMAIN), plan.preferredAbility());
        assertEquals(Set.of(MonarchTechniques.JUDGMENT_MANIFESTATION), plan.futureAbilities());
        assertTrue(plan.allowsOptionalCast(MonarchTechniques.JUDGMENT_DOMAIN, false));
    }

    @Test void plagueTargetsOriginalEnemyWhileVoidRequiresDifferentEnemyForSecondEvasion() {
        var plague = objectives(NPC, "plague", Stage.PARTIAL, random(), 100);
        var plagueSecond = goalFact(plague, 1);
        var plaguePrefix = without(without(plague, plagueSecond.event()),
                MonarchAuthorityProof.paymentEvent(plagueSecond.nativeCast()));
        var same = MonarchAuthorityProof.npcCastPlan(plaguePrefix).targetRule().orElseThrow();
        assertTrue(same.matches(goalFact(plague, 0).target()));
        assertFalse(same.matches(id(999)));

        var complete = objectives(NPC, "void", Stage.COMPLETE, random(), 100);
        var third = goalFact(complete, 2); var fourth = goalFact(complete, 3);
        var voidPrefix = without(without(without(without(complete, third.event()),
                MonarchAuthorityProof.paymentEvent(third.nativeCast())), fourth.event()),
                MonarchAuthorityProof.paymentEvent(fourth.nativeCast()));
        var distinct = MonarchAuthorityProof.npcCastPlan(voidPrefix).targetRule().orElseThrow();
        assertFalse(distinct.matches(goalFact(complete, 0).target()));
        assertTrue(distinct.matches(third.target()));
        assertFalse(MonarchAuthorityProof.npcCastPlan(complete).targetRule().isPresent());
    }
    @Test void allSupportedCompleteChainsRetainOriginalConsumedFragmentAndDistinctAttempts() {
        for (String identity : MonarchAuthorityProof.IDENTITIES) {
            var ledger = attuned(NPC, identity);
            assertTrue(MonarchAuthorityProof.qualified(ledger, NPC, identity, Stage.ATTUNED));
            assertFalse(MonarchAuthorityProof.qualified(ledger, NPC, identity, Stage.PARTIAL));
            ledger = earn(ledger, terminal(objectives(NPC, identity, Stage.PARTIAL, random(), 100), 300));
            assertTrue(MonarchAuthorityProof.qualified(ledger, NPC, identity, Stage.PARTIAL));
            assertFalse(MonarchAuthorityProof.qualified(ledger, NPC, identity, Stage.COMPLETE));
            ledger = earn(ledger, terminal(objectives(NPC, identity, Stage.COMPLETE, random(), 1000), 1300));
            assertTrue(MonarchAuthorityProof.qualified(ledger, NPC, identity, Stage.COMPLETE), identity);
            assertEquals(1, ledger.transactions().values().stream().filter(t -> t.kind() == TxKind.CONSUME).count());
        }
    }
    @Test void playerShadowAndPlayerJudgmentNeverUseTheBattlefieldAdapter() {
        assertFalse(MonarchAuthorityProof.supported(PLAYER, "shadow")); assertFalse(MonarchAuthorityProof.supported(PLAYER, "judgment"));
        assertTrue(MonarchAuthorityProof.supported(NPC, "shadow")); assertTrue(MonarchAuthorityProof.supported(NPC, "judgment"));
        assertFalse(MonarchAuthorityProof.supported(PowerHolder.entityHunter(id(70)), "frost"));
        for (String identity : List.of("destruction", "frost", "evolution", "plague", "iron_body", "creation", "void")) {
            var ledger = earn(attuned(PLAYER, identity), terminal(objectives(PLAYER, identity, Stage.PARTIAL, random(), 100), 300));
            assertTrue(MonarchAuthorityProof.qualified(ledger, PLAYER, identity, Stage.PARTIAL));
        }
    }
    @Test void voidUsesNativeShortSpatialEvasionAndPreservesRestrictedRoutes() {
        for (var stage : List.of(Stage.PARTIAL, Stage.COMPLETE)) {
            var goals = MonarchAuthorityProof.goals("void", stage);
            assertTrue(goals.stream().noneMatch(g -> g.ability().equals(MonarchTechniques.VOID_ROUTE)));
            assertTrue(goals.stream().anyMatch(g -> g.ability().equals("dimensional_manipulation_2") && g.kinds().contains(Kind.TELEPORT)));
        }
    }
    @Test void savedMasterCertificateOrAttunedLabelCannotReplaceOriginalProof() {
        var original = attuned(PLAYER, "frost"); var progress = original.progress(PLAYER, "frost").orElseThrow();
        var attempt = original.attempts().get(progress.attunement()); var fact = attempt.facts().values().iterator().next();
        var bad = replace(fact, "monarch_frost_master_certificate", fact.encounter(), fact.target(), null, fact.tick());
        assertTrue(MonarchAuthorityProof.qualifyingFacts(with(attempt, bad)).isEmpty());
        assertFalse(MonarchAuthorityProof.qualified(original, PLAYER, "frost", Stage.PARTIAL));
    }
    @Test void missingUnpaidOrForeignPaymentCannotValidateAnOutcome() {
        var attempt = objectives(PLAYER, "frost", Stage.PARTIAL, random(), 100); var fact = goalFact(attempt, 0);
        var payment = attempt.facts().get(MonarchAuthorityProof.paymentEvent(fact.nativeCast()));
        assertTrue(MonarchAuthorityProof.next(without(attempt, payment.event())).isEmpty());
        assertFalse(MonarchAuthorityProof.readyForBoss(without(attempt, payment.event())));
        for (Fact altered : List.of(replace(payment, payment.objective(), payment.encounter(), random(), payment.nativeCast(), payment.tick()),
                replace(payment, MonarchAuthorityProof.paymentObjective(NPC, MonarchTechniques.FROST_DOMAIN), payment.encounter(), payment.target(), payment.nativeCast(), payment.tick()),
                replace(payment, payment.objective(), payment.encounter(), payment.target(), random(), payment.tick()),
                replace(payment, payment.objective(), payment.encounter(), null, payment.nativeCast(), payment.tick())))
            assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, altered)));
    }
    @Test void paymentAtAdmissionOrAfterOutcomeIsDenied() {
        var attempt = objectives(PLAYER, "plague", Stage.PARTIAL, random(), 100); var fact = goalFact(attempt, 0);
        var payment = attempt.facts().get(MonarchAuthorityProof.paymentEvent(fact.nativeCast()));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(payment, payment.objective(), payment.encounter(), payment.target(), payment.nativeCast(), 100))));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(payment, payment.objective(), payment.encounter(), payment.target(), payment.nativeCast(), fact.tick() + 1))));
    }
    @Test void sameCastAndDistinctTargetRequirementsSurviveReloadReview() {
        var attempt = objectives(PLAYER, "destruction", Stage.PARTIAL, random(), 100);
        var first = goalFact(attempt, 0); var second = goalFact(attempt, 1);
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(second, second.objective(), second.encounter(), first.target(), second.nativeCast(), second.tick()))));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(second, second.objective(), second.encounter(), second.target(), random(), second.tick()))));
    }
    @Test void incorrectOrderSkippedObjectiveAndOverlongCombinationAreDenied() {
        var attempt = objectives(PLAYER, "evolution", Stage.COMPLETE, random(), 100); var first = goalFact(attempt, 0); var second = goalFact(attempt, 1);
        assertFalse(MonarchAuthorityProof.readyForBoss(without(attempt, first.event())));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(second, second.objective(), second.encounter(), second.target(), second.nativeCast(), first.tick() - 1))));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(second, second.objective(), second.encounter(), second.target(), second.nativeCast(), first.tick() + 121))));
    }
    @Test void wrongNativeInstanceAndWrongPlayerBodyDenyTheWholeProof() {
        var attempt = objectives(PLAYER, "iron_body", Stage.PARTIAL, random(), 100); var fact = goalFact(attempt, 0);
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(fact, fact.objective(), random(), fact.target(), fact.nativeCast(), fact.tick()))));
        var header = MonarchAuthorityProof.headerFact(attempt);
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(header, header.objective(), header.encounter(), BODY, null, header.tick()))));
    }
    @Test void originalPhysicalHarmNeverFabricatesASpellPayment() {
        var attempt = objectives(NPC, "judgment", Stage.PARTIAL, random(), 100); var harm = goalFact(attempt, 0);
        assertNull(harm.nativeCast());
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(harm, harm.objective(), harm.encounter(), harm.target(), random(), harm.tick()))));
        var first = header(NPC, "judgment", Stage.PARTIAL, random(), 100); var goal = MonarchAuthorityProof.next(first).orElseThrow();
        assertFalse(MonarchAuthorityProof.matches(first, goal, random(), null, goal.ability(), Kind.HIT, 5, 110, false));
    }
    @Test void creationCompleteRequiresARealOtherPatientAndTwoDifferentPatients() {
        var attempt = objectives(NPC, "creation", Stage.COMPLETE, random(), 100); var first = goalFact(attempt, 0); var second = goalFact(attempt, 2);
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(first, first.objective(), first.encounter(), BODY, first.nativeCast(), first.tick()))));
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, replace(second, second.objective(), second.encounter(), first.target(), second.nativeCast(), second.tick()))));
    }
    @Test void nativeLiveMatchRequiresActualKindMagnitudeAbilityAndNextObjective() {
        var attempt = header(PLAYER, "void", Stage.PARTIAL, random(), 100); var goal = MonarchAuthorityProof.next(attempt).orElseThrow();
        assertFalse(MonarchAuthorityProof.matches(attempt, goal, random(), random(), goal.ability(), Kind.HIT, 10, 110, false));
        assertFalse(MonarchAuthorityProof.matches(attempt, goal, random(), random(), goal.ability(), Kind.TELEPORT, 3.99, 110, false));
        assertFalse(MonarchAuthorityProof.matches(attempt, goal, random(), random(), MonarchTechniques.VOID_ROUTE, Kind.TELEPORT, 10, 110, false));
        assertFalse(MonarchAuthorityProof.matches(attempt, goal, random(), random(), goal.ability(), Kind.TELEPORT, Double.NaN, 110, false));
        assertFalse(MonarchAuthorityProof.matches(attempt, goal, random(), random(), goal.ability(), Kind.TELEPORT, 10, 2501, false));
    }
    @Test void terminalRequiresAllObjectivesExactHolderInstanceEventAndRecentRealActivity() {
        var attempt = objectives(PLAYER, "frost", Stage.PARTIAL, random(), 100);
        assertTrue(MonarchAuthorityProof.qualifyingFacts(attempt).isEmpty());
        assertFalse(MonarchAuthorityProof.qualifyingFacts(terminal(attempt, 300)).isEmpty());
        assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(attempt, 3000)).isEmpty());
        var completed = terminal(attempt, 300); var terminal = completed.facts().get(MonarchAuthorityProof.terminalEvent(PLAYER, MonarchAuthorityProof.headerFact(attempt).encounter()));
        var forged = new Fact(random(), terminal.objective(), terminal.encounter(), terminal.target(), null, terminal.tick());
        assertTrue(MonarchAuthorityProof.qualifyingFacts(with(without(completed, terminal.event()), forged)).isEmpty());
    }
    @Test void continuousPaidCombatExtendsBossWindowButIdleOrMissingPaymentCannot() {
        var attempt = objectives(PLAYER, "frost", Stage.PARTIAL, random(), 100); var header = MonarchAuthorityProof.headerFact(attempt);
        String ability = MonarchTechniques.FROST_DOMAIN; UUID cast = random();
        var payment = new Fact(MonarchAuthorityProof.paymentEvent(cast), MonarchAuthorityProof.paymentObjective(PLAYER, ability), header.encounter(), PLAYER.id(), cast, 1999);
        var activity = new Fact(random(), MonarchAuthorityProof.continuation("frost", Stage.PARTIAL, 1, ability), header.encounter(), random(), cast, 2000);
        var continued = with(attempt, payment, activity);
        assertEquals(1, MonarchAuthorityProof.continuationCount(continued));
        assertFalse(MonarchAuthorityProof.qualifyingFacts(terminal(continued, 3000)).isEmpty());
        assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(without(continued, payment.event()), 3000)).isEmpty());
        var idle = replace(activity, activity.objective(), activity.encounter(), activity.target(), cast, 2600);
        assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(with(attempt, payment, idle), 3000)).isEmpty());
        var skipped = replace(activity, MonarchAuthorityProof.continuation("frost", Stage.PARTIAL, 2, ability), activity.encounter(), activity.target(), cast, activity.tick());
        assertFalse(MonarchAuthorityProof.readyForBoss(with(attempt, payment, skipped)));
    }
    @Test void npcBossPhasePrefersAnExistingHostileContinuationOnlyWhenDue(){
        var attempt=objectives(NPC,"plague",Stage.PARTIAL,random(),100);
        long last=MonarchAuthorityProof.lastProvenActivity(attempt);int facts=attempt.facts().size();
        assertTrue(MonarchAuthorityProof.npcCastPlan(attempt,last+599).preferredAbility().isEmpty());
        var plan=MonarchAuthorityProof.npcCastPlan(attempt,last+600);
        assertEquals(MonarchTechniques.PLAGUE_BROOD,plan.preferredAbility().orElseThrow());
        assertTrue(plan.targetRule().isEmpty());assertTrue(plan.followUpAbility().isEmpty());
        assertFalse(plan.allowsNativeOffense(80,5,21));
        assertTrue(plan.allowsOptionalCast("emergency_heal",true));
        assertEquals(facts,attempt.facts().size());assertEquals(last,MonarchAuthorityProof.lastProvenActivity(attempt));
        assertTrue(MonarchAuthorityProof.qualifyingFacts(attempt).isEmpty());
    }
    @Test void npcBossBudgetProtectsTheNextPaidContinuationWithoutCastingItEarly(){
        var attempt=objectives(NPC,"plague",Stage.PARTIAL,random(),100);
        long last=MonarchAuthorityProof.lastProvenActivity(attempt);var originalFacts=attempt.facts();
        for(long gap:new long[]{0,1,380,599}){
            var plan=MonarchAuthorityProof.npcCastPlan(attempt,last+gap);
            assertTrue(plan.preferredAbility().isEmpty());
            assertEquals(MonarchTechniques.PLAGUE_BROOD,plan.budgetAbility().orElseThrow());
            assertFalse(plan.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD,false),
                    "An available cooldown cannot spend the reserved source before its real continuation interval");
            assertFalse(plan.allowsNativeOffense(74,2,25));
            assertFalse(plan.allowsOptionalCast("unrelated_offense",false,74,2,25));
            assertTrue(plan.allowsNativeOffense(60,10,25));
            assertTrue(plan.allowsOptionalCast("emergency_heal",true,99,20,25));
            assertEquals(originalFacts,attempt.facts());assertEquals(last,MonarchAuthorityProof.lastProvenActivity(attempt));
            assertTrue(MonarchAuthorityProof.qualifyingFacts(attempt).isEmpty());
        }
        var due=MonarchAuthorityProof.npcCastPlan(attempt,last+600);
        assertEquals(MonarchTechniques.PLAGUE_BROOD,due.preferredAbility().orElseThrow());
        assertTrue(due.allowsOptionalCast(MonarchTechniques.PLAGUE_BROOD,false));
    }
    @Test void aFutureContinuationBudgetCannotSurviveInvalidExpiredOrFinishedProof(){
        var attempt=objectives(NPC,"plague",Stage.PARTIAL,random(),100);
        long last=MonarchAuthorityProof.lastProvenActivity(attempt);
        assertTrue(MonarchAuthorityProof.npcCastPlan(attempt,last-1).budgetAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(attempt,last+2401).budgetAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(terminal(attempt,last+1),last+2).budgetAbility().isEmpty());
        var missing=without(attempt,MonarchAuthorityProof.paymentEvent(goalFact(attempt,1).nativeCast()));
        assertTrue(MonarchAuthorityProof.npcCastPlan(missing,last+1).budgetAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(objectives(PLAYER,"plague",Stage.PARTIAL,random(),100),last+1).budgetAbility().isEmpty());
    }
    @Test void npcBossContinuationPreferenceNeverRevivesExpiredFinishedOrInvalidProof(){
        var attempt=objectives(NPC,"plague",Stage.PARTIAL,random(),100);
        long last=MonarchAuthorityProof.lastProvenActivity(attempt);
        assertTrue(MonarchAuthorityProof.npcCastPlan(attempt,last+2401).preferredAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(terminal(attempt,last+601),last+602).preferredAbility().isEmpty());
        var missing=without(attempt,MonarchAuthorityProof.paymentEvent(goalFact(attempt,1).nativeCast()));
        assertTrue(MonarchAuthorityProof.npcCastPlan(missing,last+600).preferredAbility().isEmpty());
        assertTrue(MonarchAuthorityProof.npcCastPlan(objectives(PLAYER,"frost",Stage.PARTIAL,random(),100),last+600).preferredAbility().isEmpty());
    }
    @Test void npcHostileContinuationDoesNotSelectAFriendlyRepairGoal(){
        var attempt=objectives(NPC,"creation",Stage.PARTIAL,random(),100);
        var plan=MonarchAuthorityProof.npcCastPlan(attempt,MonarchAuthorityProof.lastProvenActivity(attempt)+600);
        assertEquals(MonarchTechniques.CREATION_CONSTRUCT,plan.preferredAbility().orElseThrow());
    }
    @Test void onlyTheActualPaidContinuationRestartsItsNextPlanningInterval(){
        var attempt=objectives(NPC,"plague",Stage.PARTIAL,random(),100);
        long last=MonarchAuthorityProof.lastProvenActivity(attempt);var header=MonarchAuthorityProof.headerFact(attempt);
        UUID cast=random();String ability=MonarchTechniques.PLAGUE_BROOD;
        var payment=new Fact(MonarchAuthorityProof.paymentEvent(cast),MonarchAuthorityProof.paymentObjective(NPC,ability),header.encounter(),BODY,cast,last+600);
        var outcome=new Fact(random(),MonarchAuthorityProof.continuation("plague",Stage.PARTIAL,1,ability),header.encounter(),random(),cast,last+601);
        var continued=with(attempt,payment,outcome);
        assertEquals(last+601,MonarchAuthorityProof.lastProvenActivity(continued));
        assertTrue(MonarchAuthorityProof.npcCastPlan(continued,last+1200).preferredAbility().isEmpty());
        assertEquals(ability,MonarchAuthorityProof.npcCastPlan(continued,last+1201).preferredAbility().orElseThrow());
    }
    @Test void completeCannotReusePartialInstanceEvenWithDifferentAttemptAndBossEvent() {
        UUID instance = random();
        var ledger = earn(attuned(PLAYER, "frost"), terminal(objectives(PLAYER, "frost", Stage.PARTIAL, instance, 100), 300));
        var complete = terminal(objectives(PLAYER, "frost", Stage.COMPLETE, instance, 1000), 1300);
        // The global original terminal event is itself single-use, before any native adapter award.
        var original = ledger;
        assertThrows(IllegalArgumentException.class, () -> earn(original, complete));
    }
    @Test void abandonedFutureOrExtraneousFactsNeverBecomeACompletedTrial() {
        var attempt = objectives(PLAYER, "frost", Stage.PARTIAL, random(), 100);
        var extra = new Fact(random(), "made_up_grant", random(), random(), null, 200);
        assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(with(attempt, extra), 300)).isEmpty());
        var ended = terminal(attempt, 300);
        var abandoned = new Attempt(ended.id(), ended.holder(), ended.monarch(), ended.stage(), ended.fragment(), ended.startedAt(),
                ended.facts(), AttemptStatus.ABANDONED, 300, Set.of(), null);
        assertTrue(MonarchAuthorityProof.qualifyingFacts(abandoned).isEmpty());
        assertTrue(MonarchAuthorityProof.qualifyingFacts(terminal(attempt, 18_101)).isEmpty());
        assertFalse(MonarchAuthorityProof.qualified(null, PLAYER, "frost", Stage.PARTIAL));
        assertFalse(MonarchAuthorityProof.supported(null, "frost")); assertFalse(MonarchAuthorityProof.supported(PLAYER, null));
        assertTrue(MonarchAuthorityProof.goals("frost", null).isEmpty());
    }
}
