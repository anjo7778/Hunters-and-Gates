package com.huntersandgates.evolution.faction;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.evolution.faction.FactionDecisionRules.*;
import static org.junit.jupiter.api.Assertions.*;

final class FactionDecisionRulesTest {
    private static final UUID GUILD = new UUID(7, 1);
    private static final Traits PREDATORY = new Traits(10, 90, 85, 30, 65, 50);
    private static final Traits HONOURABLE = new Traits(85, 90, 95, 75, 90, 90);
    private static Actor actor(int id, UUID guild, int rank, long gold, Traits traits) {
        return new Actor(new UUID(1, id), guild, rank, gold, traits);
    }
    private static Opportunity opportunity(Actor target) {
        return new Opportunity(target, Relationship.UNKNOWN, false);
    }

    @Test void ambitionAndRichTargetsDoNotTurnAnHonourableHunterIntoACriminal() {
        var hunter = actor(1, null, 9, 100, HONOURABLE);
        assertFalse(hunter.traits().criminalIntent());
        assertTrue(chooseTheft(hunter, List.of(opportunity(actor(2, null, 0, 100_000, PREDATORY))), 3, true).isEmpty());
    }

    @Test void disablingCrimeProducesNoPlanEvenForAnEstablishedRival() {
        var hunter = actor(1, null, 5, 100, PREDATORY);
        var rival = new Opportunity(actor(2, null, 0, 500, HONOURABLE), new Relationship(-100, 100, false), false);
        assertTrue(chooseTheft(hunter, List.of(rival), 0, false).isEmpty());
    }

    @Test void recordedRivalryCanOutweighAPoorerProfitableTarget() {
        var hunter = actor(1, null, 3, 100, PREDATORY);
        var rival = new Opportunity(actor(2, null, 3, 20, HONOURABLE), new Relationship(-35, 30, false), false);
        var wealthy = opportunity(actor(3, null, 3, 100_000, HONOURABLE));
        var plan = chooseTheft(hunter, List.of(wealthy, rival), 3, false).orElseThrow();
        assertEquals(rival.target().id(), plan.target());
        assertEquals(Motive.REVENGE, plan.motive());
        assertEquals(1, plan.amount());
        assertEquals(Motive.PROFIT, chooseTheft(hunter, List.of(opportunity(rival.target())), 3, false).orElseThrow().motive());
    }

    @Test void CurrentGuildPartnersFriendsAndTheSameCellAreNotTargets() {
        var hunter = actor(1, GUILD, 4, 100, PREDATORY);
        List<Opportunity> targets = List.of(
                opportunity(actor(2, GUILD, 0, 100_000, HONOURABLE)),
                new Opportunity(actor(3, null, 0, 100_000, HONOURABLE), new Relationship(-100, 100, true), false),
                new Opportunity(actor(4, null, 0, 100_000, HONOURABLE), new Relationship(25, 0, false), false),
                new Opportunity(actor(5, null, 0, 100_000, PREDATORY), Relationship.UNKNOWN, true),
                opportunity(hunter));
        assertTrue(chooseTheft(hunter, targets, 3, true).isEmpty());
    }

    @Test void ThreatAssessmentsUseDisclosedRankAndCautionInsteadOfHiddenCombatPower() {
        var cautious = actor(1, null, 2, 100, new Traits(10, 90, 85, 30, 40, 50));
        assertTrue(chooseTheft(cautious, List.of(opportunity(actor(2, null, 3, 1000, HONOURABLE))), 3, false).isEmpty());
        assertTrue(chooseTheft(cautious, List.of(opportunity(actor(2, null, -1, 1000, HONOURABLE))), 3, false).isEmpty());
        assertTrue(chooseTheft(cautious, List.of(opportunity(actor(2, null, 2, 1000, HONOURABLE))), 3, false).isPresent());
        var reckless = actor(1, null, 2, 100, new Traits(10, 90, 85, 30, 90, 50));
        assertTrue(chooseTheft(reckless, List.of(opportunity(actor(2, null, -1, 1000, HONOURABLE))), 3, false).isPresent());
    }

    @Test void FiniteWalletsBoundEveryPlanAndOverflowNeverWrapsMoney() {
        var target = opportunity(actor(2, null, 1, Long.MAX_VALUE, HONOURABLE));
        var hunter = actor(1, null, 1, 10, PREDATORY);
        assertEquals(100, chooseTheft(hunter, List.of(target), 1, false).orElseThrow().amount());
        assertEquals(300, chooseTheft(hunter, List.of(target), 3, false).orElseThrow().amount());
        assertTrue(chooseTheft(actor(1, null, 1, Long.MAX_VALUE - 299, PREDATORY), List.of(target), 3, false).isEmpty());
        assertEquals(300, chooseTheft(actor(1, null, 1, Long.MAX_VALUE - 300, PREDATORY), List.of(target), 3, false).orElseThrow().amount());
        assertTrue(chooseTheft(hunter, List.of(opportunity(actor(2, null, 1, 19, HONOURABLE))), 3, false).isEmpty());
    }

    @Test void ExistingLeaderAndWillingActualMembersDefinePrivateGuildIntent() {
        var leader = actor(1, GUILD, 4, 100, PREDATORY);
        var accomplice = actor(2, GUILD, 3, 100, PREDATORY);
        var dissenter = actor(3, GUILD, 6, 100, HONOURABLE);
        var intent = guildIntent(GUILD, leader.id(), List.of(leader, accomplice, dissenter));
        assertEquals(GuildDisposition.CRIMINAL_LEADERSHIP, intent.disposition());
        assertEquals(2, intent.willingMembers());
        assertEquals(GuildDisposition.RESTRAINED,
                guildIntent(GUILD, dissenter.id(), List.of(leader, accomplice, dissenter)).disposition());
        assertEquals(GuildDisposition.RESTRAINED, guildIntent(GUILD, leader.id(), List.of(leader, dissenter)).disposition());
        assertEquals(GuildDisposition.RESTRAINED, guildIntent(GUILD, leader.id(), List.of(accomplice, dissenter)).disposition());
    }

    @Test void MissingLeaderIsAnIndependentCellNotAnInventedCriminalGuild() {
        var member = actor(1, GUILD, 4, 100, PREDATORY);
        var intent = guildIntent(GUILD, null, List.of(member));
        assertEquals(GuildDisposition.INDEPENDENT_CELL, intent.disposition());
        assertNull(intent.leader());
        assertEquals(GuildDisposition.INDEPENDENT_CELL, guildIntent(null, null, List.of()).disposition());
    }

    @Test void CorruptOrDuplicateRostersAreRejectedWithoutChangingAnyNativeOwner() {
        var member = actor(1, GUILD, 4, 100, PREDATORY);
        assertThrows(IllegalArgumentException.class, () -> guildIntent(GUILD, member.id(), List.of(member, member)));
        assertThrows(IllegalArgumentException.class,
                () -> guildIntent(GUILD, member.id(), List.of(actor(2, null, 4, 100, PREDATORY))));
    }

    @Test void RealTemperamentChoosesSupportedResearchTradeOrRogueOperations() {
        assertEquals(Purpose.SECRET_RESEARCH, purpose(new Traits(10, 70, 90, 90, 70, 70)));
        assertEquals(Purpose.BLACK_MARKET, purpose(new Traits(10, 95, 75, 70, 50, 50)));
        assertEquals(Purpose.ROGUE, purpose(PREDATORY));
        var leader = actor(1, GUILD, 4, 100, new Traits(10, 70, 90, 90, 70, 70));
        assertEquals(Purpose.SECRET_RESEARCH, guildIntent(GUILD, leader.id(),
                List.of(leader, actor(2, GUILD, 2, 100, PREDATORY))).purpose());
    }

    @Test void GuildDirectionChangesMotiveWithoutCreatingFundsOrAdditionalProgression() {
        var hunter = actor(1, GUILD, 2, 100, PREDATORY);
        var target = opportunity(actor(2, null, 2, 1000, HONOURABLE));
        var privatePlan = chooseTheft(hunter, List.of(target), 2, false).orElseThrow();
        var guildPlan = chooseTheft(hunter, List.of(target), 2, true).orElseThrow();
        assertEquals(Motive.GUILD_ADVANTAGE, guildPlan.motive());
        assertEquals(privatePlan.target(), guildPlan.target());
        assertEquals(privatePlan.amount(), guildPlan.amount());
        assertEquals(100, hunter.funds()); assertEquals(1000, target.target().funds());
    }

    @Test void TiesAreStableRegardlessOfIterationOrder() {
        var hunter = actor(1, null, 2, 100, PREDATORY);
        var first = opportunity(actor(2, null, 2, 1000, HONOURABLE));
        var second = opportunity(actor(3, null, 2, 1000, HONOURABLE));
        assertEquals(first.target().id(), chooseTheft(hunter, List.of(second, first), 2, false).orElseThrow().target());
        assertEquals(chooseTheft(hunter, List.of(second, first), 2, false), chooseTheft(hunter, List.of(first, second), 2, false));
    }

    @Test void CandidateWindowsCoverEveryIdentityAndHandleLargeCycles() {
        for (int size : new int[]{1, 7, 127, 128, 129, 256, 301}) {
            var visited = new java.util.HashSet<Integer>(); int width = Math.min(128, size);
            for (long cycle = 0; cycle < size; cycle++) {
                int start = windowStart(cycle, size, width);
                for (int i = 0; i < width; i++) visited.add((start + i) % size);
            }
            assertEquals(size, visited.size());
            assertTrue(windowStart(Long.MAX_VALUE, size, width) >= 0);
            assertTrue(windowStart(Long.MAX_VALUE, size, width) < size);
        }
    }

    @Test void InvalidInputCannotBecomeAnOpportunity() {
        assertThrows(IllegalArgumentException.class, () -> new Traits(-1, 10, 10, 10, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> new Relationship(101, 0, false));
        assertThrows(IllegalArgumentException.class, () -> actor(1, null, -2, 1, PREDATORY));
        assertThrows(IllegalArgumentException.class, () -> actor(1, null, 1, -1, PREDATORY));
        var hunter = actor(1, null, 2, 100, PREDATORY);
        var target = opportunity(actor(2, null, 2, 1000, HONOURABLE));
        assertThrows(IllegalArgumentException.class, () -> chooseTheft(hunter, List.of(target, target), 1, false));
        var oversized = new ArrayList<Opportunity>();
        for (int i = 0; i < 129; i++) oversized.add(opportunity(actor(i + 2, null, 1, 100, HONOURABLE)));
        assertThrows(IllegalArgumentException.class, () -> chooseTheft(hunter, oversized, 1, false));
        assertThrows(IllegalArgumentException.class, () -> chooseTheft(hunter, List.of(target), 4, false));
        assertThrows(IllegalArgumentException.class, () -> windowStart(-1, 1, 1));
    }

    @Test void realFeudAndViolentDispositionAreBothRequiredForPhysicalEscalation() {
        var villain = actor(1, null, 2, 0, PREDATORY);
        var stranger = opportunity(actor(2, null, 0, Long.MAX_VALUE, HONOURABLE));
        assertTrue(chooseAssault(villain, List.of(stranger), 3, true).isEmpty());
        var feud = new Opportunity(stranger.target(), new Relationship(-35, 30, false), false);
        assertTrue(chooseAssault(villain, List.of(feud), 3, false).isPresent());
        assertTrue(chooseAssault(actor(1, null, 2, 0, HONOURABLE), List.of(feud), 3, true).isEmpty());
        assertTrue(chooseAssault(actor(1, null, 2, 0, new Traits(25, 90, 85, 30, 65, 50)), List.of(feud), 3, false).isEmpty());
        assertTrue(chooseAssault(villain, List.of(feud), 0, false).isEmpty());
        assertTrue(chooseAssault(villain, List.of(feud), 1, false).isEmpty());
        assertTrue(chooseAssault(villain, List.of(new Opportunity(stranger.target(), new Relationship(-90, 90, false), false)), 1, false).isPresent());
    }

    @Test void lethalDecisionsCannotUseConcealedRankOrOverridePersonalAndGuildBonds() {
        var villain = actor(1, GUILD, 2, 0, PREDATORY);
        var feud = new Relationship(-100, 100, false);
        assertTrue(chooseAssault(villain, List.of(new Opportunity(actor(2, null, -1, 100, HONOURABLE), feud, false)), 3, true).isEmpty());
        assertTrue(chooseAssault(villain, List.of(new Opportunity(actor(2, null, 3, 100, HONOURABLE), feud, false)), 3, true).isEmpty());
        assertTrue(chooseAssault(villain, List.of(new Opportunity(actor(2, GUILD, 1, 100, HONOURABLE), feud, false)), 3, true).isEmpty());
        assertTrue(chooseAssault(villain, List.of(new Opportunity(actor(2, null, 1, 100, HONOURABLE), feud, true)), 3, true).isEmpty());
        assertTrue(chooseAssault(villain, List.of(new Opportunity(actor(2, null, 1, 100, HONOURABLE), new Relationship(-100, 100, true), false)), 3, true).isEmpty());
        var enemyGuild = new UUID(7, 2);
        assertEquals(Motive.GUILD_ADVANTAGE, chooseAssault(villain,
                List.of(new Opportunity(actor(2, enemyGuild, 2, 0, HONOURABLE), feud, false)), 3, true).orElseThrow().motive());
    }
}
