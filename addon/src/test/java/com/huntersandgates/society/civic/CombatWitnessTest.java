package com.huntersandgates.society.civic;

import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.society.civic.GateRightsState.GateKey;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CombatWitness.*;
import static com.huntersandgates.society.civic.SoloSClearance.*;
import static org.junit.jupiter.api.Assertions.*;

class CombatWitnessTest {
    private static final UUID PLAYER = new UUID(911, 1), NPC = new UUID(911, 2);
    private static final UUID OFFICER = new UUID(912, 1), HUNTER = new UUID(912, 2);
    private static final UUID INCIDENT = new UUID(913, 1), ACTION = new UUID(913, 2), OTHER = new UUID(913, 3);
    private static final GateKey GATE = new GateKey(new UUID(914, 1), "minecraft:overworld");

    /** Simulate the native owner's exact-action lookup without writing a witness store. */
    private static final class Source implements Records {
        CivicState state;
        Observation receipt;
        long cycle = 8;
        int reads;
        Source(CivicState state) { this.state = state; }
        @Override public CivicState civic() { return state; }
        @Override public long currentCycle() { return cycle; }
        @Override public Observation firsthand(UUID action, UUID observer) {
            reads++;
            return receipt; // Deliberately return even mismatched records to exercise validation.
        }
    }

    private static CivicState registered() {
        var state = new CivicState();
        state.observe(PLAYER, true, "Private player", 0, "GOD", CivicState.LicenseStatus.ACTIVE, 1);
        state.observe(NPC, false, "Private NPC", 0, "E", CivicState.LicenseStatus.ACTIVE, 1);
        state.observe(HUNTER, true, "Hunter", 0, "E", CivicState.LicenseStatus.ACTIVE, 1);
        state.observe(OFFICER, false, "Official", 0, "D", CivicState.LicenseStatus.ACTIVE, 1);
        assertTrue(state.assignStaff(0, CivicState.Department.GATES, OFFICER));
        for (var id : List.of(PLAYER, NPC, HUNTER, OFFICER)) state.conceal(id, true);
        return state;
    }

    private static Report report(UUID actor, UUID observer, WitnessKind kind, Scene scene) {
        return new Report(INCIDENT, 0, scene, ACTION, 7, actor, observer, kind);
    }

    static Evidence verified(CivicState state, UUID actor, UUID observer, WitnessKind role, Scene scene) {
        var report = report(actor, observer, role, scene);
        var source = new Source(state);
        source.receipt = capture(state, 7, report, List.of(observer), Assessment.DEMONSTRATED);
        assertNotNull(source.receipt);
        return new CombatWitness(report, source);
    }

    private static void deny(Source source, UUID applicant, Report report, Finding expected) {
        var decision = source.state.reviewSoloS(applicant, GATE, 6, List.of(new CombatWitness(report, source)));
        assertEquals(Action.DENY, decision.action());
        assertEquals(List.of(new Considered(Route.WITNESSED_COMBAT, expected)), decision.considered());
    }

    @Test void privateDemonstrationWorksForEachActorAndSceneWithEitherObserver() {
        var state = registered();
        assertNull(state.publicStaffDepartment(OFFICER));
        var original = state.toJson();
        for (var actor : List.of(PLAYER, NPC)) {
            for (var scene : List.of(Scene.RAID, Scene.DUNGEON_BREAK)) {
                for (var observer : List.of(HUNTER, OFFICER)) {
                    var role = observer.equals(OFFICER) ? WitnessKind.OFFICIAL : WitnessKind.HUNTER;
                    var evidence = verified(state, actor, observer, role, scene);
                    var decision = state.reviewSoloS(actor, GATE, 6, List.of(evidence));
                    assertEquals(Action.ELIGIBLE_ONCE, decision.action());
                    assertEquals(0, decision.credited());
                    assertEquals(List.of(new Considered(Route.WITNESSED_COMBAT, Finding.ACCEPTED)), decision.considered());
                    for (var secret : List.of("GOD", "Private", "System", observer.toString(), INCIDENT.toString(), ACTION.toString())) {
                        assertFalse(decision.toString().contains(secret));
                        assertFalse(evidence.toString().contains(secret));
                        assertFalse(((CombatWitness)evidence).report().toString().contains(secret));
                    }
                }
            }
        }
        assertEquals(original, state.toJson());
        assertTrue(state.news().isEmpty());
    }

    @Test void aDetectedBreakAndItsRespondersDoNotEstablishWhoSawACombatAction() {
        var source = new Source(registered());
        var ecology = new MonsterSocietyState(15, 0);
        assertTrue(ecology.disasters().observeEscape(INCIDENT, OTHER, MonsterSocietyState.Species.DRAGON, 6,
                "Escape", new MonsterDisasters.BlockAnchor(8, 64, 8), 0));
        assertTrue(ecology.disasters().witness(INCIDENT, 0));
        assertTrue(ecology.disasters().response(INCIDENT, List.of(NPC, OFFICER), false, 0));
        var restored = MonsterSocietyState.decode(ecology.encode()).disasters().incident(INCIDENT).orElseThrow();
        assertTrue(restored.detected());
        assertTrue(restored.responders().containsAll(List.of(NPC, OFFICER)));
        var report = report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK);
        assertEquals(report.episode(), restored.civilEpisode());
        source.receipt = capture(source.state, 7, report, List.of(HUNTER), Assessment.DEMONSTRATED);
        assertNull(source.receipt);
        deny(source, NPC, report, Finding.NOT_EYEWITNESS);
        assertNull(capture(source.state, 7, report, null, Assessment.DEMONSTRATED));
        assertNull(capture(source.state, 8, report, List.of(OFFICER), Assessment.DEMONSTRATED));
    }

    @Test void reopenedBreakCannotReuseThePreviousEpisodesObservationAfterReload() {
        var source = new Source(registered());
        var ecology = new MonsterSocietyState(15, 0);
        var anchor = new MonsterDisasters.BlockAnchor(8, 64, 8);
        var ledger = ecology.disasters();
        assertTrue(ledger.observeEscape(INCIDENT, OTHER, MonsterSocietyState.Species.DRAGON, 6, "Escape", anchor, 0));
        assertTrue(ledger.witness(INCIDENT, 0));
        var claim = report(PLAYER, OFFICER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK);
        source.receipt = capture(source.state, 7, claim, List.of(OFFICER), Assessment.DEMONSTRATED);
        assertNotNull(source.receipt);
        assertTrue(ledger.confirmDeath(INCIDENT, OTHER, 1));
        ledger.refresh(ecology, 1);
        assertTrue(ledger.response(INCIDENT, List.of(), true, 1));
        ledger.refresh(ecology, 4);
        assertTrue(ledger.observeEscape(INCIDENT, new UUID(915, 1), MonsterSocietyState.Species.DRAGON,
                6, "Escape", anchor, 5));
        var current = MonsterSocietyState.decode(ecology.encode()).disasters().incident(INCIDENT).orElseThrow();
        assertNotEquals(claim.episode(), current.civilEpisode());
        source.state = CivicState.fromJson(source.state.toJson());
        var reused = new Report(current.id(), current.civilEpisode(), claim.scene(), ACTION, 7, PLAYER, OFFICER, claim.kind());
        deny(source, PLAYER, reused, Finding.UNVERIFIED);
    }

    @Test void aSubsequentOfficeAppointmentCannotUpgradeAnEarlierHunterReport() {
        var source = new Source(registered());
        source.state.removeStaff(OFFICER);
        var official = report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.RAID);
        assertNull(capture(source.state, 7, official, List.of(OFFICER), Assessment.DEMONSTRATED));
        var hunter = report(NPC, OFFICER, WitnessKind.HUNTER, Scene.RAID);
        source.receipt = capture(source.state, 7, hunter, List.of(OFFICER), Assessment.DEMONSTRATED);
        assertTrue(source.state.assignStaff(0, CivicState.Department.GATES, OFFICER));
        deny(source, NPC, official, Finding.UNVERIFIED);
        var decision = source.state.reviewSoloS(NPC, GATE, 6, List.of(new CombatWitness(hunter, source)));
        assertEquals(Action.ELIGIBLE_ONCE, decision.action());
    }

    @Test void exactActionIncidentEpisodeRoleAndObserverMustAgree() {
        var source = new Source(registered());
        var original = report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.RAID);
        source.receipt = capture(source.state, 7, original, List.of(OFFICER), Assessment.DEMONSTRATED);
        assertNotNull(source.receipt);
        for (var report : List.of(
                new Report(OTHER, 0, Scene.RAID, ACTION, 7, NPC, OFFICER, WitnessKind.OFFICIAL),
                new Report(INCIDENT, 1, Scene.RAID, ACTION, 7, NPC, OFFICER, WitnessKind.OFFICIAL),
                new Report(INCIDENT, 0, Scene.RAID, OTHER, 7, NPC, OFFICER, WitnessKind.OFFICIAL),
                new Report(INCIDENT, 0, Scene.RAID, ACTION, 6, NPC, OFFICER, WitnessKind.OFFICIAL),
                report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK),
                report(NPC, HUNTER, WitnessKind.HUNTER, Scene.RAID),
                report(NPC, OFFICER, WitnessKind.HUNTER, Scene.RAID)))
            deny(source, NPC, report, Finding.UNVERIFIED);
        deny(source, PLAYER, original, Finding.WRONG_HUNTER);
        deny(source, PLAYER, report(PLAYER, OFFICER, WitnessKind.OFFICIAL, Scene.RAID), Finding.WRONG_HUNTER);
    }

    @Test void noSelfReportsHearsayOrUnqualifiedWitnesses() {
        var source = new Source(registered());
        for (var report : List.of(
                report(PLAYER, PLAYER, WitnessKind.HUNTER, Scene.RAID),
                report(PLAYER, OTHER, WitnessKind.HUNTER, Scene.RAID),
                report(PLAYER, HUNTER, WitnessKind.OFFICIAL, Scene.RAID),
                report(PLAYER, HUNTER, WitnessKind.OTHER, Scene.RAID),
                report(PLAYER, HUNTER, WitnessKind.HUNTER, Scene.OTHER))) {
            assertNull(capture(source.state, 7, report, List.of(report.observer()), Assessment.DEMONSTRATED));
            deny(source, PLAYER, report, report.observer().equals(PLAYER) ? Finding.SELF_REPORT
                    : report.scene() == Scene.OTHER ? Finding.NOT_EYEWITNESS : Finding.UNVERIFIED);
        }
        assertEquals(0, source.reads);
        var claim = report(PLAYER, HUNTER, WitnessKind.HUNTER, Scene.RAID);
        deny(source, PLAYER, claim, Finding.NOT_EYEWITNESS);
        for (var assessment : List.of(Assessment.UNVERIFIED, Assessment.INSUFFICIENT)) {
            source.receipt = capture(source.state, 7, claim, List.of(HUNTER), assessment);
            deny(source, PLAYER, claim, assessment == Assessment.UNVERIFIED ? Finding.UNVERIFIED : Finding.INSUFFICIENT);
        }
    }

    @Test void duplicateAtReviewThenRecheckAfterReloadWithdrawalAndLostOffice() {
        var source = new Source(registered());
        var claim = report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK);
        var same = report(NPC, OFFICER, WitnessKind.OFFICIAL, Scene.DUNGEON_BREAK);
        var original = capture(source.state, 7, claim, List.of(OFFICER), Assessment.DEMONSTRATED);
        source.receipt = original;
        var reports = List.of(new CombatWitness(claim, source), new CombatWitness(same, source));
        var decision = source.state.reviewSoloS(NPC, GATE, 6, reports);
        assertEquals(Action.ELIGIBLE_ONCE, decision.action());
        assertEquals(1, decision.considered().size());
        assertEquals(1, source.reads);
        source.state = CivicState.fromJson(source.state.toJson());
        assertEquals(Action.DENY, source.state.reviewSoloS(NPC, GATE, 6, List.of()).action());
        source.receipt = null;
        deny(source, NPC, claim, Finding.NOT_EYEWITNESS);
        source.receipt = original;
        assertEquals(decision, source.state.reviewSoloS(NPC, GATE, 6, reports));
        assertTrue(source.state.registration(NPC).concealed());
        source.cycle = 6;
        deny(source, NPC, claim, Finding.UNVERIFIED);
        source.cycle = 9;
        source.state.removeStaff(OFFICER);
        source.state = CivicState.fromJson(source.state.toJson());
        deny(source, NPC, claim, Finding.UNVERIFIED);
        assertNull(capture(source.state, 7, claim, List.of(OFFICER), Assessment.DEMONSTRATED));
    }

    @Test void detachedWitnessSourceCannotBypassTheReviewingOfficesAfterReload() {
        var old = new Source(registered());
        var claim = report(PLAYER, OFFICER, WitnessKind.OFFICIAL, Scene.RAID);
        old.receipt = capture(old.state, 7, claim, List.of(OFFICER), Assessment.DEMONSTRATED);
        var evidence = new CombatWitness(claim, old);
        var loaded = CivicState.fromJson(old.state.toJson());
        loaded.removeStaff(OFFICER);
        var result = loaded.reviewSoloS(PLAYER, GATE, 6, List.of(evidence));
        assertEquals(Action.DENY, result.action());
        assertEquals(Finding.UNVERIFIED, result.considered().getFirst().finding());
        assertEquals(0, old.reads);
    }

    @Test void privateObservationIsSkippedForInactiveApplicantsAndPriorClearance() {
        var source = new Source(registered());
        var claim = report(PLAYER, HUNTER, WitnessKind.HUNTER, Scene.RAID);
        source.receipt = capture(source.state, 7, claim, List.of(HUNTER), Assessment.DEMONSTRATED);
        var evidence = List.of(new CombatWitness(claim, source));
        assertEquals(Reason.NOT_S_GATE, source.state.reviewSoloS(PLAYER, GATE, 5, evidence).reason());
        source.state.observe(PLAYER, true, "Private player", 0, "GOD", CivicState.LicenseStatus.SUSPENDED, 8);
        assertEquals(Reason.INACTIVE_LICENSE, source.state.reviewSoloS(PLAYER, GATE, 6, evidence).reason());
        source.state.observe(PLAYER, true, "Private player", 0, "GOD", CivicState.LicenseStatus.ACTIVE, 9);
        assertTrue(source.state.recordSoloS(new Outcome(PLAYER, OTHER, GATE, 6, List.of(PLAYER), true, true, true)));
        assertEquals(Action.PROVISIONAL, source.state.reviewSoloS(PLAYER, GATE, 6, evidence).action());
        assertEquals(0, source.reads);
    }

    @Test void observerLicenseAndRegistrationTimeSurviveReload() {
        for (var status : List.of(CivicState.LicenseStatus.SUSPENDED, CivicState.LicenseStatus.DECEASED)) {
            var source = new Source(registered());
            var claim = report(PLAYER, HUNTER, WitnessKind.HUNTER, Scene.RAID);
            source.receipt = capture(source.state, 7, claim, List.of(HUNTER), Assessment.DEMONSTRATED);
            source.state.observe(HUNTER, true, "Hunter", 0, "E", status, 8);
            source.state = CivicState.fromJson(source.state.toJson());
            deny(source, PLAYER, claim, Finding.UNVERIFIED);
            assertEquals(0, source.reads);
            source.state.observe(OTHER, false, "Later", 0, "D", CivicState.LicenseStatus.ACTIVE, 9);
            var late = report(PLAYER, OTHER, WitnessKind.HUNTER, Scene.RAID);
            assertNull(capture(source.state, 7, late, List.of(OTHER), Assessment.DEMONSTRATED));
        }
    }
}
