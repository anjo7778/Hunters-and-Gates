package com.huntersandgates.progression;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.monarch.MonarchRoster;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativePowerState;
import com.huntersandgates.society.NpcGrowthProfile;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.GateRaidRoster;
import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.progression.SovereignCovenant.*;
import static com.huntersandgates.progression.SovereignCovenant.Stage.*;
import static com.huntersandgates.progression.SovereignCovenant.State.*;
import static com.huntersandgates.progression.SovereignCovenantTest.*;
import static org.junit.jupiter.api.Assertions.*;

class CovenantDevelopmentTest {
    static class Policy extends Fixture implements PromotionOwner {
        CovenantDevelopment proof;
        boolean permitted = true;
        int promotions;

        Policy(boolean npcHunter) {
            this(npcHunter, "frost", "ice_1", earned("ice"));
        }

        Policy(boolean npcHunter, String patronId, String skill, PowerPortfolio mastery) {
            if (npcHunter) { actor = patron = HUNTER; hunter = PATRON; }
            identity = patronId;
            source = mastery;
            personal = PowerPortfolio.EMPTY.acquire("fire");
            var id = offer(this, hunter, skill).orElseThrow();
            assertTrue(slot.activeStage().isEmpty());
            actor = hunter;
            assertTrue(decide(this, hunter, id, ACTIVE));
            actor = patron;
        }

        @Override public String eligiblePatron(PowerHolder who, PowerCatalog.Ability skill) {
            return who.equals(patron) && MonarchRoster.byId(identity)
                    .filter(job -> HunterAdvancements.supports(job, skill)).isPresent() ? identity : null;
        }

        public CovenantDevelopment development(SovereignCovenant agreement, Stage target) {
            return permitted && agreement == slot ? proof : null;
        }

        public boolean replace(SovereignCovenant expected, SovereignCovenant next) {
            if (slot != expected) return false;
            boolean advancing = expected != null && expected.pendingPromotion().isPresent()
                    && next.state() == ACTIVE && !next.activeStage().equals(expected.activeStage());
            if (advancing && !capacity) return false;
            if (advancing) promotions++;
            slot = next;
            return true;
        }

        // Controlled owner selects a personal challenge. No family or mastery tier is mapped in production.
        void earn(Stage target, String challenge) {
            var rules = PowerMasteryCatalog.challenges("fire");
            var rule = rules.stream().filter(c -> c.id().equals(challenge)).findFirst().orElseThrow();
            var progress = personal.families().get("fire");
            var ability = rule.abilities().iterator().next();
            var kind = rule.kinds().iterator().next();
            MasteryEvidence training = null;
            for (int i = 0; i < rule.outcomes(); i++) {
                long tick = Math.max(0, progress.lastOutcomeTick()) + rule.minimumInterval();
                var event = new MasteryEvidence(new UUID(91,tick), new UUID(92,tick), new UUID(93,tick),
                        ability, kind, tick, rule.minimumMagnitude(), i > 0, false, i == 0, rule.tactics());
                if (i == 0) training = event;
                if (i == rule.outcomes() - 1)
                    proof = new CovenantDevelopment(slot.id(), hunter, target, challenge, progress, training, event);
                progress = progress.observe(rules, event);
            }
            assertTrue(progress.completed().contains(challenge));
            personal = personal.progress("fire", progress);
            cap = progress.earned();
        }

        UUID propose(Stage target) {
            actor = patron;
            return proposePromotion(this, hunter, slot.id(), target).orElseThrow();
        }

        boolean accept(UUID id) {
            actor = hunter;
            return decidePromotion(this, hunter, id, true);
        }
    }

    private static PowerPortfolio earnThrough(String family, MasteryChallenge goal) {
        var progress = FamilyProgress.BEGINNER;
        var rules = PowerMasteryCatalog.challenges(family);
        for (var rule : rules) {
            assertEquals(1, rule.abilities().size());
            for (int i = 0; i < rule.outcomes(); i++) {
                long tick = Math.max(0, progress.lastOutcomeTick()) + rule.minimumInterval();
                var fact = new MasteryEvidence(new UUID(81, tick), new UUID(82, tick), new UUID(83, tick),
                        rule.abilities().iterator().next(), rule.kinds().iterator().next(), tick,
                        rule.minimumMagnitude(), true, false, false, rule.tactics());
                progress = progress.observe(rules, fact);
            }
            assertTrue(progress.completed().contains(rule.id()), rule.id());
            if (goal.equals(rule)) return PowerPortfolio.EMPTY.acquire(family).progress(family, progress);
        }
        throw new AssertionError(goal.id());
    }

    static final class MissionPolicy extends Policy implements MissionOwner {
        GateInvitation open;
        Boolean answer;
        int asked;
        int replacements;

        MissionPolicy(boolean npc) {
            super(npc);
            if (npc) life.enroll(hunter.id(), LifeState.Career.HUNTER, LifeState.Specialty.GENERAL,
                    "Earn distinction", false, 25, false, 0, 0, 0);
        }

        @Override public boolean replace(SovereignCovenant expected, SovereignCovenant next) {
            replacements++;
            return super.replace(expected, next);
        }

        void appoint() {
            earn(CHOSEN, "fire_intermediate");
            assertTrue(accept(propose(CHOSEN)));
            earn(APOSTLE, "fire_advanced");
            assertTrue(accept(propose(APOSTLE)));
        }

        void invite(UUID request, boolean reserved) {
            var candidate = new GateRaidRoster.Hunter(hunter.id(), GateRaidRoster.Rank.B, true, true, true, reserved);
            open = new GateInvitation(request, slot.id(), slot.apostleAppointment().orElse(null), patron, hunter, candidate);
        }

        public GateInvitation currentInvitation(UUID request) { return open; }
        public LifeState.View nativeLife(UUID id) { return life.publicView(id); }
        public Boolean willing(GateInvitation invitation) {
            assertEquals(hunter, actor);
            assertSame(open, invitation);
            asked++;
            return answer;
        }

        MissionChoice review(UUID request) { return reviewMission(this, hunter, slot.id(), request); }
    }

    @Test void refusalIsPrivateAndSpecificToTheMissionEvenAfterReload() throws IOException {
        for (boolean npc : new boolean[]{true, false}) {
            var f = new MissionPolicy(npc);
            f.appoint();
            var first = new UUID(45, 101);
            var later = new UUID(45, 102);
            f.invite(first, false);
            var grant = f.slot.save();
            var earned = f.personal;
            var source = f.source;
            int writes = f.replacements;
            f.answer = false;
            assertEquals(MissionChoice.DECLINED, f.review(first));
            f.restart();
            assertEquals(MissionChoice.DECLINED, f.review(first));
            assertEquals(APOSTLE, f.slot.activeStage().orElseThrow());
            assertTrue(mayBorrow(f, f.hunter, f.slot.id(), "ice_1"));
            f.answer = true;
            for (var outsider : java.util.List.of(f.patron, GUILD_OWNER)) {
                f.actor = outsider;
                assertEquals(MissionChoice.UNAVAILABLE, f.review(first));
            }
            f.actor = f.hunter;
            f.invite(later, false);
            assertEquals(MissionChoice.UNAVAILABLE, f.review(first));
            assertEquals(2, f.asked);
            assertEquals(MissionChoice.WILLING, f.review(later));
            f.open = null;
            f.restart();
            assertEquals(MissionChoice.UNAVAILABLE, f.review(later));
            assertEquals(writes, f.replacements);
            assertEquals(2, f.promotions);
            assertEquals(grant, f.slot.save());
            assertEquals(earned, f.personal);
            assertEquals(source, f.source);
            assertFalse(f.personal.owns("ice"));
        }
    }

    @Test void dutyAndRecoveryPreventVolunteeringUntilTheIndividualIsReady() throws IOException {
        var f = new MissionPolicy(true);
        f.appoint();
        var request = new UUID(45, 103);
        f.invite(request, true);
        f.answer = true;
        f.restart();
        assertEquals(MissionChoice.CONFLICTING_DUTY, f.review(request));
        f.invite(request, false);
        assertTrue(f.life.observe(f.hunter.id(), 6, 0, 0, true, false, 0, LifeState.Routine.RECOVERING));
        f.restart();
        assertEquals(MissionChoice.RECOVERING, f.review(request));
        assertEquals(0, f.asked);
        assertTrue(f.life.observe(f.hunter.id(), 7, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE));
        f.restart();
        f.answer = null;
        assertEquals(MissionChoice.UNAVAILABLE, f.review(request));
        f.answer = false;
        assertEquals(MissionChoice.DECLINED, f.review(request));
        var next = new UUID(45, 104);
        f.invite(next, false);
        f.answer = true;
        assertEquals(MissionChoice.WILLING, f.review(next));
        f.invite(next, true);
        assertEquals(MissionChoice.CONFLICTING_DUTY, f.review(next));
        assertEquals(APOSTLE, f.slot.activeStage().orElseThrow());
        f.recordDeath(f.hunter.id());
        f.restart();
        assertEquals(MissionChoice.UNAVAILABLE, f.review(next));
    }

    @Test void onlyTheExactEarnedAppointmentAndCurrentOperationCanBeReviewed() throws IOException {
        var f = new MissionPolicy(true);
        var id = new UUID(45, 105);
        f.invite(id, false);
        f.answer = true;
        f.actor = f.hunter;
        assertEquals(MissionChoice.UNAVAILABLE, f.review(id));
        f.earn(CHOSEN, "fire_intermediate");
        assertTrue(f.accept(f.propose(CHOSEN)));
        f.earn(APOSTLE, "fire_advanced");
        var promotion = f.propose(APOSTLE);
        f.actor = f.hunter;
        f.restart();
        assertEquals(MissionChoice.UNAVAILABLE, f.review(id));
        assertTrue(f.accept(promotion));
        f.restart();
        // An invitation predating the appointment cannot acquire consent retroactively.
        assertEquals(MissionChoice.UNAVAILABLE, f.review(id));
        var row = f.open.candidate();
        var agreement = f.slot.id();
        for (var stale : java.util.List.of(
                new GateInvitation(id, promotion, promotion, f.patron, f.hunter, row),
                new GateInvitation(id, agreement, agreement, f.patron, f.hunter, row),
                new GateInvitation(id, agreement, promotion, GUILD_OWNER, f.hunter, row),
                new GateInvitation(id, agreement, promotion, f.patron, PowerHolder.player(f.hunter.id()), row),
                new GateInvitation(id, agreement, promotion, f.patron, f.hunter,
                        new GateRaidRoster.Hunter(GUILD_OWNER.id(), row.rank(), true, true, true, false)),
                new GateInvitation(id, agreement, promotion, f.patron, f.hunter,
                        new GateRaidRoster.Hunter(row.id(), row.rank(), true, false, true, false)))) {
            f.open = stale;
            assertEquals(MissionChoice.UNAVAILABLE, f.review(id));
        }
        assertEquals(0, f.asked);
    }

    @Test void priorCooperationAndConflictCanChangeTheSameApostlesChoice() throws IOException {
        var f = new MissionPolicy(true);
        f.appoint();
        UUID teammate = new UUID(45, 107);
        var member = f.hunter.id();
        f.life.enroll(teammate, LifeState.Career.HUNTER, LifeState.Specialty.GENERAL, "Hunter", false, 25, false, 0, 0, 0);
        for (int i = 1; i <= 3; i++)
            assertTrue(f.life.relationshipEvent(member, teammate, LifeState.Activity.BETRAYAL, i, "witnessed_betrayal", i));
        f.restart();
        var first = new UUID(45, 108);
        f.invite(first, false);
        f.answer = !f.life.relationship(member, teammate).declinesCooperation();
        assertEquals(MissionChoice.DECLINED, f.review(first));
        for (int i = 4; i <= 6; i++)
            assertTrue(f.life.relationshipEvent(member, teammate, LifeState.Activity.RESCUE, i, "rescue", i));
        f.restart();
        var next = new UUID(45, 109);
        f.invite(next, false);
        f.answer = !f.life.relationship(member, teammate).declinesCooperation();
        assertEquals(MissionChoice.UNAVAILABLE, f.review(first));
        assertEquals(MissionChoice.WILLING, f.review(next));
        assertEquals(6, f.life.relationship(member, teammate).interactions());
        assertEquals(APOSTLE, f.slot.activeStage().orElseThrow());
    }

    @Test void missionRefusalIsSeparateFromDepartureAndConfirmedPatronLoss() throws IOException {
        for (boolean departure : new boolean[]{true, false}) {
            var f = new MissionPolicy(false);
            f.appoint();
            var request = new UUID(45, 106);
            f.invite(request, false);
            f.answer = false;
            var personal = f.personal;
            assertEquals(MissionChoice.DECLINED, f.review(request));
            assertEquals(ACTIVE, f.slot.state());
            var grant = f.slot.id();
            if (departure) {
                assertTrue(decide(f, f.hunter, grant, DEPARTED));
            } else {
                f.recordDeath(f.patron.id());
                f.restart();
                assertEquals(MissionChoice.UNAVAILABLE, f.review(request));
                assertEquals(ACTIVE, f.slot.state());
                assertTrue(reconcilePatronDeath(f, f.patron, f.hunter, grant));
            }
            f.restart();
            f.answer = true;
            assertEquals(MissionChoice.UNAVAILABLE, f.review(request));
            assertEquals(departure ? DEPARTED : REVOKED, f.slot.state());
            assertTrue(f.slot.activeStage().isEmpty());
            assertEquals(personal, f.personal);
        }
    }

    @Test void judgmentMasteryStillDoesNotConferASignatureOrShadowRoute() throws IOException {
        var f = new Fixture() {
            @Override public String eligiblePatron(PowerHolder who, PowerCatalog.Ability skill) {
                return who.equals(patron) && skill.family().equals("sans") ? "judgment" : null;
            }
        };
        f.actor = f.patron = HUNTER;
        f.hunter = PATRON;
        var top = PowerMasteryCatalog.challenges("sans").stream()
                .filter(c -> c.abilities().contains("sans_blaster_wall")).findFirst().orElseThrow();
        f.source = earnThrough("sans", top);
        f.cap = top.unlocks();
        assertEquals(top.unlocks(), f.source.families().get("sans").earned());
        assertTrue(offer(f, f.hunter, "sans_blaster_wall").isEmpty());
        assertTrue(offer(f, f.hunter, "sans_dimensional_shortcut").isEmpty());
        var id = offer(f, f.hunter, "gaster_blaster").orElseThrow();
        f.actor = f.hunter;
        assertTrue(decide(f, f.hunter, id, ACTIVE));
        f.restart();
        assertTrue(mayBorrow(f, f.hunter, id, "gaster_blaster"));
        assertFalse(mayBorrow(f, f.hunter, id, "bone_barrage"));
        assertFalse(mayBorrow(f, f.hunter, id, "sans_blaster_wall"));
        assertFalse(f.personal.owns("sans"));
    }

    @Test void everyMonarchFamilyRequiresPersonalMasteryAndNeverLendsItsKit() throws IOException {
        assertEquals(9, MonarchRoster.definitions().size());
        for (var job : MonarchRoster.definitions()) {
            for (var family : new java.util.TreeSet<>(job.supportedFamilies())) {
                var rule = PowerMasteryCatalog.challenges(family).stream()
                        .filter(c -> c.unlocks() == PowerMastery.INTERMEDIATE).findFirst().orElseThrow();
                var portfolio = earnThrough(family, rule);
                var basic = rule.abilities().iterator().next();
                var ability = PowerCatalog.get().abilities().get(basic);
                assertTrue(HunterAdvancements.supports(job, ability), basic);
                var f = new Policy(true, job.id(), basic, portfolio);
                var id = f.slot.id();
                f.restart();
                f.actor = f.hunter;
                assertEquals(DISCIPLE, f.slot.activeStage().orElseThrow());
                assertEquals(basic, report(f, f.hunter, id).orElseThrow().inheritedSkill());
                assertTrue(mayBorrow(f, f.hunter, id, basic), basic);
                f.compatible = false;
                assertFalse(mayBorrow(f, f.hunter, id, basic));
                f.compatible = true;
                f.cap = PowerMastery.BEGINNER;
                assertFalse(mayBorrow(f, f.hunter, id, basic));
                f.cap = PowerMastery.INTERMEDIATE;
                f.earn(CHOSEN, "fire_intermediate");
                assertTrue(f.accept(f.propose(CHOSEN)));
                f.restart();
                assertEquals(CHOSEN, f.slot.activeStage().orElseThrow());
                f.earn(APOSTLE, "fire_advanced");
                assertTrue(f.accept(f.propose(APOSTLE)));
                f.restart();
                assertEquals(APOSTLE, f.slot.activeStage().orElseThrow());
                assertTrue(mayBorrow(f, f.hunter, id, basic));
                assertFalse(f.personal.owns(family));
                var personal = f.personal;
                for (String exclusive : MonarchTechniques.abilityIds(job.id())) {
                    assertNotNull(PowerCatalog.get().abilities().get(exclusive), exclusive);
                    assertFalse(mayBorrow(f, f.hunter, id, exclusive));
                }
                assertTrue(decide(f, f.hunter, id, DEPARTED));
                f.restart();
                assertEquals(personal, f.personal);
                assertEquals(portfolio, f.source);
                assertFalse(mayBorrow(f, f.hunter, id, basic));
                f.actor = f.patron;
                for (var other : PowerCatalog.get().abilities().values()) {
                    if (other.family().equals(family) && !other.tier().equals("awakening"))
                        assertTrue(offer(f, f.hunter, other.id()).isEmpty(), other.id());
                }
            }
        }
    }

    @Test void aMismatchedOrMissingSavedTechniqueCannotBecomeAnInheritedGrant() throws IOException {
        for (String skill : java.util.List.of("missing_skill", "fire_1", "monarch_frost_domain", "ice_authority")) {
            var f = new Policy(true);
            var original = f.slot.save();
            original.putString("skill", skill);
            f.slot = SovereignCovenant.load(f.hunter, original);
            f.restart();
            var id = f.slot.id();
            f.actor = f.hunter;
            assertFalse(mayBorrow(f, f.hunter, id, skill));
            assertTrue(report(f, f.hunter, id).isEmpty(), skill);
            assertEquals(original, f.slot.save());
            assertTrue(decide(f, f.hunter, id, DEPARTED));
        }
    }

    @Test void awakeningLabelAloneCannotExposeAnUnwitnessableTechnique() throws IOException {
        var f = new Policy(true);
        var original = f.slot.save();
        original.putString("identity", "judgment");
        original.putString("skill", "sans_awakened_eye");
        f.slot = SovereignCovenant.load(f.hunter, original);
        f.restart();
        f.actor = f.hunter;
        assertEquals("awakening", PowerCatalog.get().abilities().get("sans_awakened_eye").tier());
        assertTrue(report(f, f.hunter, f.slot.id()).isEmpty());
        assertFalse(mayBorrow(f, f.hunter, f.slot.id(), "sans_awakened_eye"));
        assertTrue(decide(f, f.hunter, f.slot.id(), DEPARTED));
    }

    @Test void aKnownPatronNameCannotAuthorizeAnUnrelatedMasteredFamily() {
        var f = new Fixture();
        f.identity = "plague"; // Simulate an adapter checking the holder but missing the exact technique.
        assertTrue(offer(f, f.hunter, "ice_1").isEmpty());
        assertNull(f.slot);
    }

    @Test void onlyPartiesToTheCurrentAgreementSeeItsStageAfterRestart() throws IOException {
        var f = new Policy(true);
        var id = f.slot.id();
        var disciple = report(f, f.hunter, id).orElseThrow();
        assertEquals("ice_1", disciple.inheritedSkill());
        assertEquals(ACTIVE, disciple.state());
        assertEquals(DISCIPLE, disciple.stage().orElseThrow());
        assertTrue(disciple.proposedStage().isEmpty());

        f.earn(CHOSEN, "fire_intermediate");
        assertEquals(disciple, report(f, f.hunter, id).orElseThrow());
        var request = f.propose(CHOSEN);
        f.restart();
        var pending = report(f, f.hunter, id).orElseThrow();
        assertEquals(DISCIPLE, pending.stage().orElseThrow());
        assertEquals(CHOSEN, pending.proposedStage().orElseThrow());
        f.actor = GUILD_OWNER;
        assertTrue(report(f, f.hunter, id).isEmpty());
        assertFalse(decidePromotion(f, f.hunter, request, true));
        f.actor = PowerHolder.nativeHunter(f.patron.id());
        assertTrue(report(f, f.hunter, id).isEmpty());
        f.actor = f.hunter;
        assertEquals(pending, report(f, f.hunter, id).orElseThrow());
        assertTrue(f.accept(request));
        f.earn(APOSTLE, "fire_advanced");
        assertTrue(f.accept(f.propose(APOSTLE)));
        var personal = f.personal;
        f.restart();
        f.actor = f.patron;
        var view = report(f, f.hunter, id).orElseThrow();
        assertEquals(APOSTLE, view.stage().orElseThrow());
        assertTrue(view.proposedStage().isEmpty());
        assertEquals("ice_1", view.inheritedSkill());
        assertTrue(report(f, f.hunter, request).isEmpty());
        assertTrue(report(f, GUILD_OWNER, id).isEmpty());
        assertTrue(decide(f, f.hunter, id, REVOKED));
        f.restart();
        assertTrue(report(f, f.hunter, id).isEmpty());
        f.actor = GUILD_OWNER;
        assertTrue(report(f, f.hunter, id).isEmpty());
        f.actor = f.hunter;
        assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
        assertEquals(personal, f.personal);
        assertTrue(f.personal.owns("fire"));
        assertFalse(f.personal.owns("ice"));

        f.actor = f.patron;
        var next = offer(f, f.hunter, "ice_1").orElseThrow();
        f.restart();
        assertTrue(report(f, f.hunter, id).isEmpty());
        var offer = report(f, f.hunter, next).orElseThrow();
        assertEquals(OFFERED, offer.state());
        assertTrue(offer.stage().isEmpty());
        f.actor = f.hunter;
        assertTrue(decide(f, f.hunter, next, REFUSED));
        f.restart();
        f.actor = f.patron;
        assertTrue(report(f, f.hunter, next).isEmpty());
    }

    @Test void grantReportsCannotProbePrivateAcquisitionsOrOutlivePatronAuthority() throws IOException {
        var f = new Fixture() {
            boolean reading;
            @Override public PowerPortfolio personal(PowerHolder who) {
                assertFalse(reading, "No portfolio lookup on a roster read");
                return super.personal(who);
            }
            @Override public boolean compatible(PowerHolder who, PowerCatalog.Ability skill) {
                assertFalse(reading, "No compatibility or potential lookup on a roster read");
                return super.compatible(who, skill);
            }
        };
        f.actor = f.patron = HUNTER;
        f.hunter = PATRON;
        var id = offer(f, f.hunter, "ice_1").orElseThrow();
        f.actor = f.hunter;
        assertTrue(decide(f, f.hunter, id, ACTIVE));
        f.actor = f.patron;
        f.reading = true;
        var view = report(f, f.hunter, id).orElseThrow();
        var earnedIce = earned("ice").families().get("ice");
        f.personal = f.personal.acquire("ice").progress("ice", earnedIce);
        f.restart();
        assertEquals(view, report(f, f.hunter, id).orElseThrow());
        f.compatible = false;
        assertEquals(view, report(f, f.hunter, id).orElseThrow());
        f.identity = null;
        assertTrue(report(f, f.hunter, id).isEmpty());
        f.actor = null;
        assertTrue(report(f, f.hunter, id).isEmpty());
        f.actor = f.hunter;
        assertEquals(view, report(f, f.hunter, id).orElseThrow());
        assertTrue(decide(f, f.hunter, id, DEPARTED));
        f.restart();
        f.actor = f.patron;
        f.identity = "frost";
        assertTrue(report(f, f.hunter, id).isEmpty());
        assertEquals(earnedIce, f.personal.families().get("ice"));
    }

    @Test void acceptedAppointmentSupersedesAnOlderSelectionWithoutGrantingAnotherSkill() throws IOException {
        for (boolean npc : new boolean[]{true, false}) {
            var f = new Policy(npc);
            f.earn(CHOSEN, "fire_intermediate");
            assertTrue(f.accept(f.propose(CHOSEN)));
            var chosen = f.slot;
            f.earn(APOSTLE, "fire_advanced");
            var request = f.propose(APOSTLE);
            f.restart();
            f.actor = f.hunter;
            assertTrue(mayBorrowSelected(f, chosen, "ice_1")); // Pending consent changes no entitlement.
            assertTrue(f.accept(request));
            f.restart();
            assertFalse(mayBorrowSelected(f, chosen, "ice_1"));
            var mismatched = f.slot.save();
            mismatched.getCompound("apostle").putUUID("request", new UUID(45, 999));
            assertFalse(mayBorrowSelected(f, SovereignCovenant.load(f.hunter, mismatched), "ice_1"));
            assertTrue(mayBorrowSelected(f, f.slot, "ice_1"));
            assertFalse(mayBorrowSelected(f, f.slot, "ice_2"));
            assertFalse(mayBorrowSelected(f, f.slot, "fire_firebreak"));
            assertEquals(2, f.promotions);
        }
    }

    @Test void aMatchingSkillAndAgreementCannotSubstituteADifferentPatronOnRestore() throws IOException {
        var f = new MissionPolicy(true);
        f.appoint();
        var original = f.slot;
        // Simulate a mismatched owner restore. This is not a supported transfer.
        var changed = original.save();
        f.patron = GUILD_OWNER;
        changed.putString("patron", f.patron.key());
        f.slot = SovereignCovenant.load(f.hunter, changed);
        f.restart();
        assertFalse(mayBorrowSelected(f, original, "ice_1"));
    }

    @Test void recordedRecipientDeathVetoesStaleCompatibilityAfterReload() throws IOException {
        var f = new MissionPolicy(true);
        f.appoint();
        var personal = f.personal;
        f.recordDeath(f.hunter.id());
        f.restart();
        assertFalse(mayBorrow(f, f.hunter, f.slot.id(), "ice_1"));
        assertFalse(mayBorrowSelected(f, f.slot, "ice_1"));
        assertEquals(personal, f.personal);
    }

    @Test void narrowingThenWithdrawingJudgmentAccessPreservesPersonalFirebreakEvidence() throws IOException {
        var target = PowerMasteryCatalog.challenges("sans").stream()
                .filter(c -> c.abilities().contains("gaster_blaster")).findFirst().orElseThrow();
        var f = new Policy(true, "judgment", "bone_barrage", earnThrough("sans", target)) {
            boolean narrowed;
            @Override public boolean compatible(PowerHolder who, PowerCatalog.Ability skill) {
                return super.compatible(who, skill) && (!narrowed || skill.id().equals("gaster_blaster"));
            }
        };
        var growth = NativeGrowthState.enroll(f.hunter.id(), NpcGrowthProfile.HumanRank.E,
                100, 1000, 64, 0, 0, 0, 10).adoptBounded(0, 0, 0);
        var mage = HunterRole.fromSocietyClass("Mage").orElseThrow();
        var policy = PowerPolicy.defaults();
        String variant = "fire_firebreak";
        var nativeState = NativePowerState.fresh(f.hunter.id(), "fire");
        assertFalse(nativeState.withPortfolio(f.personal).hasClassMilestones(growth, mage, 21, policy, variant));
        f.earn(CHOSEN, "fire_intermediate");
        assertTrue(f.accept(f.propose(CHOSEN)));
        f.earn(APOSTLE, "fire_advanced");
        assertTrue(f.accept(f.propose(APOSTLE)));
        var selected = f.slot;
        var personal = f.personal;
        f.cap = target.unlocks();
        f.restart();
        assertTrue(mayBorrowSelected(f, selected, "bone_barrage"));
        assertFalse(mayBorrowSelected(f, selected, "gaster_blaster"));
        assertFalse(mayBorrowSelected(f, selected, variant));
        assertTrue(nativeState.withPortfolio(f.personal).hasClassMilestones(growth, mage, 21, policy, variant));
        f.narrowed = true;
        f.restart();
        assertFalse(mayBorrowSelected(f, selected, "bone_barrage"));
        assertFalse(mayBorrowSelected(f, selected, "gaster_blaster"));
        assertEquals(personal, f.personal);
        assertTrue(nativeState.withPortfolio(f.personal).hasClassMilestones(growth, mage, 21, policy, variant));
        f.actor = f.patron;
        assertTrue(decide(f, f.hunter, selected.id(), REVOKED));
        f.restart();
        f.actor = f.hunter;
        assertFalse(mayBorrowSelected(f, selected, "bone_barrage"));
        assertTrue(nativeState.withPortfolio(f.personal).hasClassMilestones(growth, mage, 21, policy, variant));
        f.actor = f.patron;
        var fresh = offer(f, f.hunter, "gaster_blaster").orElseThrow();
        var pending = f.slot;
        f.actor = f.hunter;
        assertTrue(decide(f, f.hunter, fresh, ACTIVE));
        f.restart();
        assertFalse(mayBorrowSelected(f, pending, "gaster_blaster"));
        assertFalse(mayBorrowSelected(f, selected, "gaster_blaster"));
        assertFalse(mayBorrowSelected(f, selected, "bone_barrage"));
        assertTrue(mayBorrowSelected(f, f.slot, "gaster_blaster"));
        assertEquals(DISCIPLE, f.slot.activeStage().orElseThrow());
        assertFalse(f.personal.owns("sans"));
        assertEquals(personal, f.personal);
        assertTrue(nativeState.withPortfolio(f.personal).hasClassMilestones(growth, mage, 21, policy, variant));
        assertFalse(mage.permits(variant)); // A milestone alone cannot expand the native kit.
    }

    @Test void earnedStagesSurviveReloadWithoutRepeatedGrantsOrExtraAbilities() throws IOException {
        for (boolean npc : new boolean[]{true, false}) {
            var f = new Policy(npc);
            var id = f.slot.id();
            var legacy = f.slot.save();
            assertFalse(legacy.contains("chosen"));
            f.restart();
            assertEquals(legacy, f.slot.save());
            assertEquals(DISCIPLE, f.slot.activeStage().orElseThrow());
            assertTrue(proposePromotion(f, f.hunter, id, CHOSEN).isEmpty());
            f.earn(CHOSEN, "fire_intermediate");
            var first = f.proof;
            assertTrue(proposePromotion(f, f.hunter, id, APOSTLE).isEmpty());
            var chosen = f.propose(CHOSEN);
            assertFalse(decidePromotion(f, f.hunter, chosen, true));
            f.restart();
            assertEquals(chosen, f.slot.pendingPromotion().orElseThrow());
            assertTrue(f.accept(chosen));
            f.restart();
            assertFalse(f.accept(chosen));
            assertEquals(CHOSEN, f.slot.activeStage().orElseThrow());
            f.actor = f.patron;
            assertTrue(proposePromotion(f, f.hunter, id, CHOSEN).isEmpty());
            f.proof = new CovenantDevelopment(id, f.hunter, APOSTLE, first.challenge(),
                    first.before(), first.training(), first.outcome());
            assertTrue(proposePromotion(f, f.hunter, id, APOSTLE).isEmpty());
            f.earn(APOSTLE, "fire_advanced");
            var personal = f.personal;
            var patron = f.source;
            var apostle = f.propose(APOSTLE);
            f.restart();
            assertTrue(f.accept(apostle));
            f.restart();
            assertFalse(f.accept(apostle));
            assertEquals(2, f.promotions);
            assertEquals(APOSTLE, f.slot.activeStage().orElseThrow());
            assertTrue(mayBorrow(f, f.hunter, id, "ice_1"));
            assertFalse(mayBorrow(f, f.hunter, id, "ice_2"));
            assertFalse(f.personal.owns("ice"));
            assertEquals(personal, f.personal);
            assertTrue(decide(f, f.hunter, id, DEPARTED));
            f.restart();
            assertTrue(f.slot.activeStage().isEmpty());
            assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
            assertEquals(personal, f.personal);
            assertEquals(patron, f.source);
        }
    }

    @Test void staleConsentOrApprovalCannotOverrideCurrentPolicy() throws IOException {
        var f = new Policy(true);
        f.earn(CHOSEN, "fire_intermediate");
        f.actor = GUILD_OWNER;
        assertTrue(proposePromotion(f, f.hunter, f.slot.id(), CHOSEN).isEmpty());
        var request = f.propose(CHOSEN);
        f.actor = GUILD_OWNER;
        assertFalse(decidePromotion(f, f.hunter, request, true));
        f.compatible = false;
        assertFalse(f.accept(request));
        f.compatible = true;
        f.identity = "plague";
        assertFalse(f.accept(request));
        f.identity = "frost";
        f.capacity = false;
        assertFalse(f.accept(request));
        f.permitted = false;
        f.restart();
        assertFalse(f.accept(request));
        assertTrue(decidePromotion(f, f.hunter, request, false));
        f.restart();
        assertTrue(f.slot.pendingPromotion().isEmpty());
        assertEquals(DISCIPLE, f.slot.activeStage().orElseThrow());
        f.capacity = f.permitted = true;
        var renewed = f.propose(CHOSEN);
        assertNotEquals(request, renewed);
        assertFalse(f.accept(request));
        f.actor = f.patron;
        assertTrue(decide(f, f.hunter, f.slot.id(), REVOKED));
        f.restart();
        assertFalse(f.accept(renewed));
        assertTrue(f.slot.pendingPromotion().isEmpty());
        assertEquals(0, f.promotions);
    }

    @Test void changedChallengeOrReducedMasteryNeedsASeparateDecision() throws IOException {
        var f = new Policy(true);
        f.earn(CHOSEN, "fire_intermediate");
        var initial = f.proof;
        var id = f.propose(CHOSEN);
        f.restart();
        f.earn(CHOSEN, "fire_advanced");
        assertFalse(f.accept(id)); // Different valid result from the same personal family.
        var later = f.proof;
        f.proof = initial;
        assertTrue(f.accept(id));
        f.proof = new CovenantDevelopment(later.agreement(), later.hunter(), APOSTLE, later.challenge(),
                later.before(), later.training(), later.outcome());
        var apostle = f.propose(APOSTLE);
        f.cap = PowerMastery.INTERMEDIATE; // Frost still eligible, recipient's advanced achievement capped.
        f.restart();
        assertFalse(f.accept(apostle));
        assertEquals(CHOSEN, f.slot.activeStage().orElseThrow());
        assertEquals(1, f.promotions);
        f.cap = PowerMastery.ADVANCED;
        assertTrue(f.accept(apostle));
        assertEquals(2, f.promotions);
    }

    @Test void pendingOrMalformedRecordsCannotSkipTheChosenStage() throws IOException {
        var f = new Policy(false);
        f.earn(CHOSEN, "fire_intermediate");
        var id = f.propose(CHOSEN);
        f.restart();
        var pending = f.slot.save();
        pending.put("apostle", pending.getCompound("chosen").copy());
        assertThrows(IllegalArgumentException.class, () -> load(f.hunter, pending));
        assertTrue(f.accept(id));
        f.earn(APOSTLE, "fire_advanced");
        f.propose(APOSTLE);
        var missing = f.slot.save();
        missing.remove("chosen");
        assertThrows(IllegalArgumentException.class, () -> load(f.hunter, missing));
        var reused = f.slot.save();
        reused.getCompound("apostle").putUUID("training", reused.getCompound("chosen").getUUID("outcome"));
        assertThrows(IllegalArgumentException.class, () -> load(f.hunter, reused));
        var incomplete = f.slot.save();
        incomplete.getCompound("apostle").remove("accepted");
        assertThrows(IllegalArgumentException.class, () -> load(f.hunter, incomplete));
        var terminal = f.slot.save();
        terminal.putString("state", "DEPARTED");
        assertThrows(IllegalArgumentException.class, () -> load(f.hunter, terminal));
    }

    @Test void legacyMasteryForeignEvidenceAndUncreditedTrainingCannotQualify() {
        var f = new Policy(false);
        f.earn(CHOSEN, "fire_intermediate");
        var original = f.personal;
        var proof = f.proof;
        var id = f.slot.id();
        f.personal = PowerPortfolio.EMPTY.acquire("fire").progress("fire",
                FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER, java.util.Set.of("fire_1")));
        assertTrue(proposePromotion(f, f.hunter, id, CHOSEN).isEmpty());
        f.personal = original;
        var train = proof.training();
        var unrelated = new MasteryEvidence(new UUID(46,7), train.encounterId(), train.targetId(),
                train.abilityId(), train.kind(), train.tick(), train.magnitude(), false, false, true);
        for (var invalid : new CovenantDevelopment[]{
                new CovenantDevelopment(id, f.patron, CHOSEN, proof.challenge(), proof.before(), train, proof.outcome()),
                new CovenantDevelopment(GUILD_OWNER.id(), f.hunter, CHOSEN, proof.challenge(), proof.before(), train, proof.outcome()),
                new CovenantDevelopment(id, f.hunter, APOSTLE, proof.challenge(), proof.before(), train, proof.outcome()),
                new CovenantDevelopment(id, f.hunter, CHOSEN, proof.challenge(), proof.before(), unrelated, proof.outcome()),
                new CovenantDevelopment(id, f.hunter, CHOSEN, proof.challenge(), proof.before(), train, train),
                new CovenantDevelopment(id, f.hunter, CHOSEN, proof.challenge(), FamilyProgress.BEGINNER, train, proof.outcome())}) {
            f.proof = invalid;
            assertTrue(proposePromotion(f, f.hunter, id, CHOSEN).isEmpty());
        }
        assertEquals(original, f.personal);
        assertTrue(f.slot.pendingPromotion().isEmpty());
    }
}
