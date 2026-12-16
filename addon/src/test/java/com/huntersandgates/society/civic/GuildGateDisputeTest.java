package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel.Relation;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.ChronicleCodec;
import com.huntersandgates.history.GuildPolitics;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.society.life.LifeState;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CivicState.*;
import static com.huntersandgates.society.civic.GateRightsState.*;
import static org.junit.jupiter.api.Assertions.*;

class GuildGateDisputeTest {
    private static UUID id(long n) { return new UUID(46, n); }
    private static final UUID VISITOR = id(1), MASTER = id(2), OFFICER = id(3), REPORTER = id(4);
    private static final UUID CLAIMANT = id(5), RIVAL = id(6), CASE = id(7);
    private static final GateKey GATE = new GateKey(id(8), "minecraft:overworld");
    private static final Ownership OWNER = new Ownership(CLAIMANT, MASTER, 10);

    private static WorldChronicle restart(WorldChronicle history) {
        return ChronicleCodec.decode(ChronicleCodec.encode(history));
    }

    private static CivicState legacy(CivicState state) {
        var root = com.google.gson.JsonParser.parseString(state.toJson()).getAsJsonObject();
        root.addProperty("schema", 1);
        for (String key : List.of("gateRights", "nationalAwards", "authorityDisclosures", "soloS", "sDefeats"))
            root.remove(key);
        return CivicState.fromJson(root.toString());
    }

    private static LifeState participants() {
        var life = new LifeState();
        for (UUID who : List.of(MASTER, REPORTER, VISITOR))
            life.enroll(who, LifeState.Career.HUNTER, LifeState.Specialty.GENERAL, "Independent",
                    false, 24, false, 0, 0, 0);
        return life;
    }

    @Test void lawfulCompetitionIsSeparateFromRumorAndOptionalEnforcementAcrossMigration() {
        for (boolean old : List.of(false, true)) for (int intensity : List.of(0, 1)) {
            var civic = new CivicState();
            if (intensity > 0) assertTrue(civic.configure(civic.revision(), intensity, civic.law(0)));
            if (old) civic = legacy(civic);
            assertFalse(civic.competitions().enabled());
            assertTrue(civic.law(0).protectProperty());
            for (UUID who : List.of(MASTER, REPORTER, VISITOR, OFFICER))
                civic.observe(who, false, "Hunter", 0, "B", LicenseStatus.ACTIVE, 0);
            assertTrue(civic.assignStaff(0, Department.INVESTIGATIONS, OFFICER));
            var life = participants();
            var region = id(9);
            var pair = new GuildPolitics.Pair(region, CLAIMANT, RIVAL);
            var history = WorldChronicle.existingWorld(1, 0, WorldChronicle.Era.ESTABLISHED, List.of(region));
            assertEquals(WorldChronicle.Result.ADDED, history.observe(new WorldChronicle.Event(id(30), 1, region,
                    WorldChronicle.Kind.RIVALRY, WorldChronicle.Origin.RUMOR, WorldChronicle.Visibility.PUBLIC,
                    List.of(CLAIMANT, RIVAL), List.of())));
            assertEquals(intensity > 0, civic.report(CASE, VISITOR, 0, Offense.PROPERTY_DAMAGE, REPORTER, Source.REPORT, 1));
            for (int day = 1; day <= GuildPolitics.MIN_SIGNALS; day++) {
                assertTrue(GuildPolitics.observe(history, pair, day, GuildPolitics.Signal.CONTEST, true).changed());
                history = restart(history);
                assertEquals(day < GuildPolitics.MIN_SIGNALS ? GuildPolitics.Relation.NEUTRAL
                        : GuildPolitics.Relation.RIVALS, GuildPolitics.current(history, pair));
            }
            civic.investigate(3, Set.of(OFFICER), 1);
            civic = CivicState.fromJson(civic.toJson());
            civic.investigate(8, Set.of(OFFICER), 1);
            if (intensity == 0) assertNull(civic.investigation(CASE));
            else assertEquals(CaseStatus.DISMISSED, civic.investigation(CASE).status());
            assertTrue(civic.authorize(VISITOR, 0, null, false, 8).allowed());
            assertTrue(civic.news().isEmpty());
            assertEquals(intensity, civic.crimeIntensity());
            assertTrue(civic.law(0).protectProperty());
            assertFalse(civic.competitions().enabled());
            life = LifeState.fromJson(life.toJson());
            assertNull(life.relationship(REPORTER, VISITOR));
            assertNull(life.relationship(MASTER, VISITOR));
            assertEquals(1, GuildPolitics.recent(history, 8).size());
        }
    }

    @Test void voluntaryChallengesCanMakePersonalRivalsAndLaterCooperationSoftensTheBond() {
        var civic = new CivicState();
        assertTrue(civic.competitions(civic.revision(), true));
        civic = legacy(civic);
        assertTrue(civic.competitions().enabled());
        for (UUID who : List.of(MASTER, REPORTER))
            civic.observe(who, false, "Competitor", 0, "B", LicenseStatus.ACTIVE, 0);
        var life = participants();
        for (int i = 0; i < 8; i++) {
            long start = i * 8L, end = start + 7;
            var challenge = new CivicCompetitionState.Challenge(id(100 + i), MASTER, REPORTER, 0, start, end,
                    i, i, i, 0, CivicCompetitionState.Status.OPEN, 0, 0, null, -1);
            assertTrue(civic.competitions().start(challenge));
            var result = civic.competitions().finish(challenge.id(), end, i + 1, i + 1, i + 1, 0, true);
            assertEquals(CivicCompetitionState.Status.FINISHED, result.status());
            assertTrue(life.relationshipEvent(result.first(), result.second(), LifeState.Activity.COMPETITION,
                    end, "raid_challenge", end));
            civic = CivicState.fromJson(civic.toJson());
            life = LifeState.fromJson(life.toJson());
            assertNull(civic.competitions().finish(challenge.id(), end, i + 1, i + 1, i + 1, 0, true));
            assertFalse(life.relationshipEvent(REPORTER, MASTER, LifeState.Activity.COMPETITION,
                    end, "raid_challenge", end));
        }
        assertEquals(8, civic.competitions().wins(MASTER));
        assertEquals(LifeState.Bond.RIVAL, life.relationship(MASTER, REPORTER).bond());
        assertTrue(life.relationshipEvent(MASTER, REPORTER, LifeState.Activity.RESCUE, 65, "rescue", 1));
        life = LifeState.fromJson(life.toJson());
        assertNotEquals(LifeState.Bond.RIVAL, life.relationship(MASTER, REPORTER).bond());
        assertEquals(9, life.relationship(MASTER, REPORTER).interactions());
        assertNull(life.relationship(MASTER, VISITOR));
    }

    private static boolean mayAlly(CountryState countries) {
        return countries.allowsCrossing(0, 1, false) && countries.allowsCrossing(1, 0, false);
    }

    @Test void reopenedBordersDoNotBackdateAnAllianceOnDuplicateCooperation() {
        var countries = new CountryState(1, new CountryConfig(2, 4096, 0));
        UUID region = id(9);
        var pair = new GuildPolitics.Pair(region, CLAIMANT, RIVAL);
        var history = WorldChronicle.existingWorld(1, 0, WorldChronicle.Era.ESTABLISHED, List.of(region));
        for (int day = 1; day <= 3; day++)
            assertTrue(GuildPolitics.observe(history, pair, day, GuildPolitics.Signal.CONTEST, mayAlly(countries)).changed());
        assertEquals(GuildPolitics.Relation.RIVALS, GuildPolitics.current(history, pair));
        assertTrue(countries.diplomacy(0, 1, Relation.CLOSED, 4));
        for (int day = 4; day <= 8; day++)
            assertTrue(GuildPolitics.observe(history, pair, day, GuildPolitics.Signal.COOPERATION, mayAlly(countries)).changed());
        history = restart(history);
        assertEquals(GuildPolitics.Relation.NEUTRAL, GuildPolitics.current(history, pair));
        assertTrue(countries.diplomacy(0, 1, Relation.NEUTRAL, 9));
        countries = CountryState.restore(countries.save());
        assertTrue(mayAlly(countries));
        var before = history.snapshot();
        var duplicate = GuildPolitics.observe(history, pair, 8, GuildPolitics.Signal.COOPERATION, mayAlly(countries));
        assertEquals(GuildPolitics.Relation.NEUTRAL, GuildPolitics.current(history, pair));
        assertFalse(duplicate.changed() || duplicate.conflict() || duplicate.full());
        assertEquals(before, history.snapshot());
        assertTrue(GuildPolitics.observe(history, pair, 9, GuildPolitics.Signal.COOPERATION, mayAlly(countries)).changed());
        history = restart(history);
        assertEquals(GuildPolitics.Relation.ALLIED, GuildPolitics.current(history, pair));
        assertEquals(9, GuildPolitics.recent(history, 1).getFirst().cycle());
    }

    @Test void replayAfterClosureCannotRewriteAPactOrInventACaptureFailure() {
        var countries = new CountryState(1, new CountryConfig(2, 4096, 0));
        var pair = new GuildPolitics.Pair(id(9), CLAIMANT, RIVAL);
        var history = WorldChronicle.existingWorld(1, 0, WorldChronicle.Era.ESTABLISHED, List.of(pair.region()));
        for (int day = 1; day <= 4; day++)
            assertTrue(GuildPolitics.observe(history, pair, day, GuildPolitics.Signal.COOPERATION, mayAlly(countries)).changed());
        history = restart(history);
        var before = history.snapshot();
        assertTrue(countries.diplomacy(0, 1, Relation.CLOSED, 5));
        assertFalse(mayAlly(countries));
        for (int day : List.of(4, 1)) {
            var retry = GuildPolitics.observe(history, pair, day, GuildPolitics.Signal.COOPERATION, mayAlly(countries));
            assertEquals(GuildPolitics.Relation.ALLIED, GuildPolitics.current(history, pair));
            assertFalse(retry.changed() || retry.full() || retry.conflict());
            assertEquals(before, history.snapshot());
        }
        assertTrue(GuildPolitics.observe(history, pair, 1, GuildPolitics.Signal.CONTEST, false).conflict());
        assertTrue(GuildPolitics.observe(history, pair, 5, GuildPolitics.Signal.COOPERATION, mayAlly(countries)).changed());
        assertEquals(GuildPolitics.Relation.NEUTRAL, GuildPolitics.current(restart(history), pair));
    }

    private static CivicState hearing() {
        var state = new CivicState();
        assertTrue(state.configure(state.revision(), 1, state.law(0)));
        for (UUID who : List.of(MASTER, OFFICER, REPORTER, VISITOR))
            state.observe(who, false, who.equals(VISITOR) ? "Concealed visitor" : "Officer", 0, "B", LicenseStatus.ACTIVE, 0);
        assertTrue(state.conceal(VISITOR, true));
        assertTrue(state.assignStaff(0, Department.INVESTIGATIONS, OFFICER));
        var grant = new Grant(GATE, VISITOR, Mode.PARTY, Authority.GUILD, MASTER, OWNER, -1, null, 1, 15);
        assertTrue(state.gateRights().grant(grant, 1));
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, REPORTER, Source.REPORT, 1));
        return state;
    }

    @Test void rightsChallengeAndPrivateConversationAreNotCorroboration() {
        var state = hearing();
        var region = id(9);
        var pair = new GuildPolitics.Pair(region, CLAIMANT, RIVAL);
        var history = WorldChronicle.existingWorld(1, 0, WorldChronicle.Era.ESTABLISHED, List.of(region));
        assertTrue(GuildPolitics.observe(history, pair, 1, GuildPolitics.Signal.CONTEST, true).changed());
        history = WorldChronicle.restore(history.snapshot());
        assertFalse(GuildPolitics.observe(history, pair, 1, GuildPolitics.Signal.CONTEST, true).changed());
        assertEquals(GuildPolitics.Relation.NEUTRAL, GuildPolitics.current(history, pair));
        var life = new LifeState();
        life.enroll(VISITOR, LifeState.Career.HUNTER, LifeState.Specialty.GENERAL, "Private aspiration",
                false, 24, false, 0, 0, 0);
        assertTrue(life.playerConversation(VISITOR, id(10), 1));
        life = LifeState.fromJson(life.toJson());
        assertFalse(life.playerConversation(VISITOR, id(10), 1));
        assertEquals(1, life.person(VISITOR).lastConversationWith(id(10)));
        assertTrue(life.publicView(VISITOR).publicHistory().stream().noneMatch(m -> m.kind().equals("CONVERSATION")));

        state = CivicState.fromJson(state.toJson());
        assertFalse(state.report(CASE, VISITOR, 0, Offense.BRIBERY, REPORTER, Source.REPORT, 2));
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.REPORT, 2));
        state.investigate(3, Set.of(OFFICER), 1);
        assertEquals(CaseStatus.INVESTIGATING, state.investigation(CASE).status());
        assertTrue(state.authorize(VISITOR, 0, null, false, 3).allowed());
        assertTrue(state.gateRights().hasGuildGrant(GATE, VISITOR, Mode.PARTY, OWNER, 3));
        assertFalse(state.gateRights().hasGuildGrant(GATE, VISITOR, Mode.PARTY, new Ownership(RIVAL, MASTER, 10), 3));
        assertTrue(state.news().isEmpty());
        state.investigate(8, Set.of(OFFICER), 1);
        assertEquals(CaseStatus.DISMISSED, state.investigation(CASE).status());
    }

    @Test void earlierReviewCannotBorrowLaterProofOrBackdateAnActiveWarrant() {
        var state = hearing();
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, REPORTER, Source.VERIFIED, 5));
        state = CivicState.fromJson(state.toJson());
        state.investigate(2, Set.of(OFFICER), 1);
        assertFalse(state.wanted(VISITOR, 0, null, 2));
        assertTrue(state.news().isEmpty());
        assertEquals(1, state.investigate(6, Set.of(OFFICER), 1));
        state = CivicState.fromJson(state.toJson());
        assertFalse(state.wanted(VISITOR, 0, null, 5));
        assertTrue(state.wanted(VISITOR, 0, null, 6));
        assertFalse(state.resolve(CASE, false, 5));
        assertTrue(state.resolve(CASE, false, 7));
        assertFalse(state.reopen(CASE, 6));
    }

    @Test void delayedTestimonySurvivesAnEarlierDismissalDeadline() {
        var state = hearing();
        assertFalse(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.WITNESS, 0));
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, REPORTER, Source.WITNESS, 2));
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.WITNESS, 10));
        state = CivicState.fromJson(state.toJson());
        assertEquals(1, state.investigate(8, Set.of(OFFICER), 1));
        assertEquals(CaseStatus.INVESTIGATING, state.investigation(CASE).status());
        assertTrue(state.news().isEmpty());
        assertEquals(1, state.investigate(10, Set.of(OFFICER), 1));
        var warrant = CivicState.fromJson(state.toJson()).investigation(CASE);
        assertFalse(warrant.canResolve(9));
        assertTrue(warrant.canResolve(10));
        assertFalse(warrant.activeWarrant(9));
        assertTrue(warrant.activeWarrant(10));
        assertTrue(warrant.activeWarrant(40));
        assertFalse(warrant.activeWarrant(41));
    }

    @Test void corroboratedCaseBlocksNewAuthorizationOnlyDuringItsActualReviewWindow() {
        var state = hearing();
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, REPORTER, Source.WITNESS, 2));
        assertTrue(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.WITNESS, 4));
        assertEquals(1, state.investigate(5, Set.of(OFFICER), 1));
        state = CivicState.fromJson(state.toJson());
        assertTrue(state.authorize(VISITOR, 0, null, false, 4).allowed());
        assertFalse(state.authorize(VISITOR, 0, null, false, 5).allowed());
        assertTrue(state.gateRights().hasGuildGrant(GATE, VISITOR, Mode.PARTY, OWNER, 5));
        assertFalse(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.WITNESS, 5));
        assertEquals(0, state.investigate(6, Set.of(OFFICER), 1));
        assertTrue(state.resolve(CASE, false, 6));
        state = CivicState.fromJson(state.toJson());
        var saved = state.toJson();
        assertFalse(state.resolve(CASE, false, 7));
        assertFalse(state.report(CASE, VISITOR, 0, Offense.BRIBERY, MASTER, Source.VERIFIED, 7));
        assertTrue(state.authorize(VISITOR, 0, null, false, 7).allowed());
        assertEquals(CaseStatus.RESOLVED, state.investigation(CASE).status());
        assertEquals(2, state.news().size());
        assertEquals(1, state.news().stream().filter(n -> n.topic() == Topic.WARRANT).count());
        assertEquals(1, state.news().stream().filter(n -> n.topic() == Topic.CASE_RESOLVED).count());
        assertTrue(state.publicProfile(VISITOR).isEmpty());
        for (var n : state.news()) {
            assertTrue(n.anonymous());
            assertEquals("Anonymous Hunter", n.name());
            assertFalse(n.detail().contains("Concealed visitor"));
            assertFalse(n.detail().contains("Private aspiration"));
        }
        assertEquals(saved, state.toJson());
    }
}
