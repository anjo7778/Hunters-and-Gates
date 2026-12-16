package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.MonsterChronicleSource;
import com.huntersandgates.history.StoryDefense;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.SoloSClearance.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real casualty and Association owners. The native credit adapter is controlled. */
class SoloMonsterDefeatTest {
    private static final UUID PLAYER = new UUID(902, 1), NPC = new UUID(902, 2);
    private static final UUID INCIDENT = new UUID(903, 1), CREATURE = new UUID(903, 2), OTHER = new UUID(903, 3);
    private static final GateKey GATE = new GateKey(new UUID(904, 1), "minecraft:overworld");

    private static class Records implements MonsterRecords {
        MonsterSocietyState ecology;
        MonsterCredit credit;
        int reads;

        Records(UUID actor, int incidentRank) {
            this(actor, incidentRank, 0L);
        }

        Records(UUID actor, int incidentRank, long seed) {
            ecology = new MonsterSocietyState(seed, 0);
            assertTrue(disasters().observeEscape(INCIDENT, CREATURE, MonsterSocietyState.Species.DRAGON,
                    incidentRank, "Observed escape", new MonsterDisasters.BlockAnchor(8, 64, 8), 0));
            credit = new MonsterCredit(INCIDENT, CREATURE, actor, 6);
        }

        @Override public MonsterDisasters disasters() { return ecology == null ? null : ecology.disasters(); }
        @Override public MonsterCredit creditedDefeat(UUID creature) {
            reads++;
            return credit;
        }
        void confirm() { assertTrue(disasters().confirmDeath(INCIDENT, CREATURE, 0)); }
        void reload() { ecology = MonsterSocietyState.decode(ecology.encode()); }
    }

    static Evidence verified(UUID actor) {
        var source = new Records(actor, 5);
        source.confirm();
        return escapedMonsterDefeat(actor, CREATURE, source);
    }

    private static CivicState registered() {
        var state = new CivicState();
        state.observe(PLAYER, true, "Hidden player", 0, "GOD", CivicState.LicenseStatus.ACTIVE, 1);
        state.observe(NPC, false, "Hidden recruit", 0, "E", CivicState.LicenseStatus.ACTIVE, 1);
        state.conceal(PLAYER, true);
        state.conceal(NPC, true);
        return state;
    }

    private static void denied(CivicState state, UUID applicant, Evidence evidence, Finding reason) {
        var decision = state.reviewSoloS(applicant, GATE, 6, List.of(evidence));
        assertEquals(Action.DENY, decision.action());
        assertEquals(0, decision.credited());
        assertEquals(List.of(new Considered(Route.S_MONSTER_DEFEAT, reason)), decision.considered());
    }

    @Test void confirmedCreditSupportsOnePrivateApplicationWithoutCreatingAClearOrNews() {
        for (var actor : List.of(PLAYER, NPC)) {
            var state = registered();
            var source = new Records(actor, 5);
            source.confirm();
            var proof = escapedMonsterDefeat(actor, CREATURE, source);
            var before = state.toJson();
            var ecology = source.ecology.encode();
            var decision = state.reviewSoloS(actor, GATE, 6, List.of(proof, escapedMonsterDefeat(actor, CREATURE, source)));
            assertEquals(Action.ELIGIBLE_ONCE, decision.action());
            assertEquals(0, decision.credited());
            assertEquals(List.of(new Considered(Route.S_MONSTER_DEFEAT, Finding.ACCEPTED)), decision.considered());
            assertEquals(1, source.reads);
            assertEquals(GATE, decision.gate());
            assertTrue(state.registration(actor).concealed());
            assertTrue(state.news().isEmpty());
            for (var secret : List.of("GOD", "Hidden", INCIDENT.toString(), CREATURE.toString())) {
                assertFalse(decision.toString().contains(secret));
                assertFalse(proof.toString().contains(secret));
                assertFalse(source.credit.toString().contains(secret));
            }
            assertEquals(before, state.toJson());
            assertArrayEquals(ecology, source.ecology.encode());
        }
    }

    @Test void trackedOrAbsentMonsterAndColonyCasualtyAreNotConfirmedEscapeDefeats() {
        var state = registered();
        var source = new Records(PLAYER, 6);
        var proof = escapedMonsterDefeat(PLAYER, CREATURE, source);
        assertTrue(source.disasters().response(INCIDENT, List.of(PLAYER), false, 0));
        source.reload();
        denied(state, PLAYER, proof, Finding.UNVERIFIED);
        assertTrue(source.disasters().combatLoss(INCIDENT, OTHER, 0));
        source.credit = new MonsterCredit(INCIDENT, OTHER, PLAYER, 6);
        denied(state, PLAYER, escapedMonsterDefeat(PLAYER, OTHER, source), Finding.UNVERIFIED);
        source.confirm();
        denied(state, PLAYER, proof, Finding.UNVERIFIED);
        source.credit = new MonsterCredit(OTHER, CREATURE, PLAYER, 6);
        denied(state, PLAYER, proof, Finding.UNVERIFIED);
    }

    @Test void responseAttendanceAndApplicantSubstitutionCannotTransferCredit() {
        var state = registered();
        var source = new Records(NPC, 6);
        assertTrue(source.disasters().response(INCIDENT, List.of(PLAYER, NPC), true, 0));
        source.confirm();
        denied(state, PLAYER, escapedMonsterDefeat(PLAYER, CREATURE, source), Finding.WRONG_HUNTER);
        denied(state, PLAYER, escapedMonsterDefeat(NPC, CREATURE, source), Finding.WRONG_HUNTER);
        source.credit = new MonsterCredit(INCIDENT, CREATURE, null, 6);
        denied(state, PLAYER, escapedMonsterDefeat(PLAYER, CREATURE, source), Finding.UNVERIFIED);
    }

    @Test void onlyTheIndividualConfirmedSRankCountsEvenInAnSIncident() {
        var state = registered();
        var source = new Records(PLAYER, 6);
        source.confirm();
        var proof = escapedMonsterDefeat(PLAYER, CREATURE, source);
        for (int rank : new int[]{0, 1, 5, 7, 9}) {
            source.credit = new MonsterCredit(INCIDENT, CREATURE, PLAYER, rank);
            denied(state, PLAYER, proof, rank == 0 ? Finding.UNVERIFIED : Finding.INSUFFICIENT);
        }
    }

    @Test void reloadRechecksBothOwnersAndDuplicateReportsNeverBecomeSoloRaidProofs() {
        var state = registered();
        var source = new Records(NPC, 5);
        source.confirm();
        var proof = escapedMonsterDefeat(NPC, CREATURE, source);
        assertEquals(Action.ELIGIBLE_ONCE, state.reviewSoloS(NPC, GATE, 6, List.of(proof)).action());
        state = CivicState.fromJson(state.toJson());
        source.reload();
        assertFalse(source.disasters().confirmDeath(INCIDENT, CREATURE, 0));
        var credit = source.credit;
        source.credit = null;
        denied(state, NPC, proof, Finding.UNVERIFIED);
        source.credit = credit;
        var retry = state.reviewSoloS(NPC, GATE, 6, List.of(proof, proof));
        assertEquals(Action.ELIGIBLE_ONCE, retry.action());
        assertEquals(0, retry.credited());
        assertEquals(1, retry.considered().size());
        assertEquals(Action.DENY, state.reviewSoloS(NPC, GATE, 6, List.of()).action());
        assertTrue(state.registration(NPC).concealed());
        source.credit = new MonsterCredit(INCIDENT, CREATURE, PLAYER, 6);
        denied(state, NPC, proof, Finding.WRONG_HUNTER);
        source.ecology = null;
        denied(state, NPC, proof, Finding.UNVERIFIED);
        denied(state, NPC, escapedMonsterDefeat(NPC, CREATURE, null), Finding.UNVERIFIED);
    }

    @Test void persistedDefenseRetainsTheActualPlayerAndVictimButDoesNotSupplyMonsterRank() {
        var countries = new CountryState(42, new CountryConfig(1, 4096, 0));
        var source = new Records(PLAYER, 6, countries.seed());
        source.credit = null;
        var civic = registered();
        var region = CivicChronicleSource.countryRegion(countries.seed(), 0);
        var history = WorldChronicle.existingWorld(countries.seed(), 100, WorldChronicle.Era.ESTABLISHED, List.of(region));
        assertTrue(source.disasters().witness(INCIDENT, 0));
        var incident = source.disasters().incident(INCIDENT).orElseThrow();
        var root = MonsterChronicleSource.rootId(incident);
        assertEquals(countries.seed(), source.ecology.seed());
        var imported = MonsterChronicleSource.advance(history, countries, source.ecology, 100, 0, 4);
        assertTrue(imported.changed());
        assertEquals(0, imported.blocked());
        history.drain(WorldChronicle.MAX_DRAIN_BUDGET);
        assertEquals(StoryDefense.Action.RECORDED, StoryDefense.accept(history, PLAYER, root, 100));
        var claim = StoryDefense.prepare(history, PLAYER, root, CREATURE).orElseThrow();
        var proof = escapedMonsterDefeat(PLAYER, CREATURE, source);
        denied(civic, PLAYER, proof, Finding.UNVERIFIED);
        source.confirm();
        assertTrue(MonsterChronicleSource.confirmedEscape(incident, CREATURE, incident.civilEpisode()));
        denied(civic, PLAYER, proof, Finding.UNVERIFIED);
        assertEquals(StoryDefense.Action.QUEUED, StoryDefense.complete(history, claim, 101));
        history.drain(WorldChronicle.MAX_DRAIN_BUDGET);
        history = ChronicleCodec.decode(ChronicleCodec.encode(history));
        source.reload();
        civic = CivicState.fromJson(civic.toJson());
        assertEquals(StoryDefense.Status.COMPLETED, StoryDefense.status(history, PLAYER, root));
        assertEquals(StoryDefense.Action.NOT_ACTIVE, StoryDefense.complete(history, claim, 102));
        // This isolated fixture contains one defense. No production scan of private player history.
        var records = history.snapshot().events().stream()
                .filter(e -> e.kind() == WorldChronicle.Kind.STORY_DEFENSE_COMPLETED).toList();
        assertEquals(1, records.size());
        var record = records.getFirst();
        assertEquals(WorldChronicle.Origin.COMMITTED, record.origin());
        assertEquals(WorldChronicle.Visibility.PRIVATE, record.visibility());
        assertEquals(List.of(PLAYER, CREATURE), record.subjects());
        var actor = record.subjects().getFirst();
        var victim = record.subjects().getLast();
        source.credit = new MonsterCredit(INCIDENT, victim, actor, 0);
        denied(civic, PLAYER, proof, Finding.UNVERIFIED);
        // Only the independent creature assessment remains a controlled input here.
        source.credit = new MonsterCredit(INCIDENT, victim, actor, 6);
        var before = civic.toJson();
        var publicBefore = history.publicPage(0, 32);
        assertEquals(Action.ELIGIBLE_ONCE, civic.reviewSoloS(PLAYER, GATE, 6, List.of(proof)).action());
        denied(civic, NPC, escapedMonsterDefeat(NPC, victim, source), Finding.WRONG_HUNTER);
        assertEquals(before, civic.toJson());
        assertEquals(publicBefore, history.publicPage(0, 32));
        assertFalse(publicBefore.contains(record));
    }

    @Test void oneEntityCannotSupplyBothHunterAndMonsterIdentity() {
        var source = new Records(CREATURE, 6);
        source.confirm();
        var state = new CivicState();
        state.observe(CREATURE, false, "Invalid projection", 0, "S", CivicState.LicenseStatus.ACTIVE, 1);
        denied(state, CREATURE, escapedMonsterDefeat(CREATURE, CREATURE, source), Finding.UNVERIFIED);
    }

    @Test void ineligibleApplicationsDoNotQueryPrivateDefeatHistory() {
        var state = registered();
        var source = new Records(NPC, 5);
        source.confirm();
        var proof = escapedMonsterDefeat(NPC, CREATURE, source);
        assertEquals(Reason.NOT_S_GATE, state.reviewSoloS(NPC, GATE, 5, List.of(proof)).reason());
        state.observe(NPC, false, "Hidden recruit", 0, "E", CivicState.LicenseStatus.DECEASED, 2);
        assertEquals(Reason.INACTIVE_LICENSE, state.reviewSoloS(NPC, GATE, 6, List.of(proof)).reason());
        assertEquals(0, source.reads);
    }
}
