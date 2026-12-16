package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.society.life.LifeState;
import java.io.*;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.progression.SovereignCovenant.*;
import static com.huntersandgates.progression.SovereignCovenant.State.*;
import static org.junit.jupiter.api.Assertions.*;

class SovereignCovenantTest {
    static final PowerHolder PATRON = PowerHolder.nativeHunter(new UUID(45, 1));
    static final PowerHolder HUNTER = PowerHolder.player(new UUID(45, 2));
    static final PowerHolder GUILD_OWNER = PowerHolder.player(new UUID(45, 3));

    static PowerPortfolio earned(String family) {
        var challenges = PowerMasteryCatalog.challenges(family);
        var first = challenges.stream().filter(c -> c.unlocks() == PowerMastery.INTERMEDIATE).findFirst().orElseThrow();
        var progress = FamilyProgress.BEGINNER;
        for (int i = 1; i <= first.outcomes(); i++) {
            var hit = new MasteryEvidence(new UUID(1, i), new UUID(2, i), new UUID(3, i), family + "_1",
                    MasteryEvidence.Kind.HIT, (long) i * first.minimumInterval(), first.minimumMagnitude(), true, false, false);
            progress = progress.observe(challenges, hit);
        }
        assertEquals(PowerMastery.INTERMEDIATE, progress.earned());
        assertTrue(progress.completed().contains(first.id()));
        return PowerPortfolio.EMPTY.acquire(family).progress(family, progress);
    }

    static class Fixture implements Owner {
        PowerHolder patron = PATRON, hunter = HUNTER, actor = PATRON;
        PowerPortfolio source = earned("ice"), personal = earned("fire");
        PowerMastery cap = PowerMastery.INTERMEDIATE;
        String identity = "frost";
        boolean compatible = true, capacity = true;
        SovereignCovenant slot;

        LifeState life = new LifeState();
        public boolean recordedHunterDeath(UUID id) {
            var person = life.person(id);
            return person != null && person.dead();
        }
        void recordDeath(UUID id) {
            life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.GENERAL, "Guild", false, 25, false, 0, 0, 0);
            assertTrue(life.observe(id, 9, 0, 0, false, true, 0, LifeState.Routine.DECEASED));
        }

        public PowerHolder principal() { return actor; }
        public String eligiblePatron(PowerHolder who, PowerCatalog.Ability skill) {
            return who.equals(patron) && skill.family().equals("ice") ? identity : null;
        }
        public boolean compatible(PowerHolder who, PowerCatalog.Ability skill) {
            return compatible && hunter.equals(who);
        }
        public PowerPortfolio personal(PowerHolder who) {
            return patron.equals(who) ? source : hunter.equals(who) ? personal : null;
        }
        public PowerMastery effective(PowerHolder who, String family) { return cap; }
        public SovereignCovenant current(PowerHolder who) { return hunter.equals(who) ? slot : null; }
        public boolean replace(SovereignCovenant expected, SovereignCovenant next) {
            if (slot != expected || !capacity && next.state() == ACTIVE) return false;
            slot = next;
            return true;
        }
        void restart() throws IOException {
            var root = new CompoundTag();
            root.put("slot", slot.save());
            root.put("source", PowerPortfolioNbt.write(source));
            root.put("personal", PowerPortfolioNbt.write(personal));
            var out = new ByteArrayOutputStream();
            NbtIo.write(root, new DataOutputStream(out));
            var tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
            life = LifeState.fromJson(life.toJson());
            slot = SovereignCovenant.load(hunter, tag.getCompound("slot"));
            source = PowerPortfolioNbt.read(tag.getCompound("source"));
            personal = PowerPortfolioNbt.read(tag.getCompound("personal"));
        }
    }

    @Test void recordedDeathOverridesStalePatronApprovalBeforeDelayedCleanup() throws IOException {
        var f = new Fixture();
        var id = offer(f, HUNTER, "ice_1").orElseThrow();
        f.actor = HUNTER;
        assertTrue(decide(f, HUNTER, id, ACTIVE));
        f.recordDeath(PATRON.id());
        f.restart();
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        f.actor = PATRON;
        assertTrue(report(f, HUNTER, id).isEmpty());
    }

    @Test void staleOfferCannotBecomeActiveAfterDeath() throws IOException {
        var f = new Fixture();
        var id = offer(f, HUNTER, "ice_1").orElseThrow();
        f.recordDeath(PATRON.id());
        f.restart();
        f.actor = HUNTER;
        assertFalse(decide(f, HUNTER, id, ACTIVE));
        assertTrue(decide(f, HUNTER, id, REFUSED));
    }

    @Test void pendingPromotionCannotUseADeadPatronsApproval() throws IOException {
        var f = new CovenantDevelopmentTest.Policy(false);
        f.earn(Stage.CHOSEN, "fire_intermediate");
        assertTrue(f.accept(f.propose(Stage.CHOSEN)));
        f.earn(Stage.APOSTLE, "fire_advanced");
        var request = f.propose(Stage.APOSTLE);
        f.recordDeath(f.patron.id());
        f.restart();
        assertFalse(f.accept(request));
        assertEquals(1, f.promotions);
    }

    @Test void lossRetiresOnlyTheMatchingTermAndKeepsEarnedMastery() throws IOException {
        var f = new CovenantDevelopmentTest.Policy(false);
        f.earn(Stage.CHOSEN, "fire_intermediate");
        assertTrue(f.accept(f.propose(Stage.CHOSEN)));
        f.earn(Stage.APOSTLE, "fire_advanced");
        var pending = f.propose(Stage.APOSTLE);
        var id = f.slot.id();
        var personal = f.personal;
        var source = f.source;
        var before = f.slot.save();
        f.actor = null;
        f.capacity = false;
        f.recordDeath(f.patron.id());
        f.restart();
        assertFalse(reconcilePatronDeath(f, PowerHolder.player(PATRON.id()), HUNTER, id));
        assertFalse(reconcilePatronDeath(f, PATRON, GUILD_OWNER, id));
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, pending));
        assertEquals(before, f.slot.save());
        assertTrue(reconcilePatronDeath(f, PATRON, HUNTER, id));
        f.restart();
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, id));
        assertEquals(REVOKED, f.slot.state());
        assertEquals(before.getCompound("chosen"), f.slot.save().getCompound("chosen"));
        assertTrue(f.slot.activeStage().isEmpty());
        assertTrue(f.slot.pendingPromotion().isEmpty());
        assertFalse(f.accept(pending));
        assertEquals(1, f.promotions);
        assertEquals(personal, f.personal);
        assertEquals(source, f.source);
        assertFalse(f.personal.owns("ice"));
    }

    @Test void staleDeathNotificationCannotFollowAReplacementGrant() throws IOException {
        var f = new Fixture();
        var first = offer(f, HUNTER, "ice_1").orElseThrow();
        assertTrue(decide(f, HUNTER, first, REVOKED));
        var next = offer(f, HUNTER, "ice_1").orElseThrow();
        f.recordDeath(PATRON.id());
        f.actor = null;
        f.restart();
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, first));
        assertEquals(OFFERED, f.slot.state());
        assertTrue(reconcilePatronDeath(f, PATRON, HUNTER, next));
        f.restart();
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, next));
        f.actor = PATRON;
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
    }

    @Test void absenceAndPlayerRespawnCannotForfeitAnAcceptedGrant() throws IOException {
        for (boolean npc : new boolean[]{true, false}) {
            var f = new Fixture();
            if (!npc) { f.actor = f.patron = HUNTER; f.hunter = PATRON; }
            var id = offer(f, f.hunter, "ice_1").orElseThrow();
            f.actor = f.hunter;
            assertTrue(decide(f, f.hunter, id, ACTIVE));
            // A different native Hunter's death, even with a player's UUID, is not patron loss.
            f.recordDeath(npc ? GUILD_OWNER.id() : f.patron.id());
            f.identity = null;
            f.restart();
            assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
            assertFalse(reconcilePatronDeath(f, f.patron, f.hunter, id));
            assertEquals(ACTIVE, f.slot.state());
            f.identity = "frost";
            assertTrue(mayBorrow(f, f.hunter, id, "ice_1"));
            f.identity = null;
            assertTrue(decide(f, f.hunter, id, DEPARTED));
            f.restart();
            assertFalse(reconcilePatronDeath(f, f.patron, f.hunter, id));
            assertEquals(DEPARTED, f.slot.state());
        }
    }

    @Test void failedCleanupRetriesOnceWithoutEitherPrincipal() throws IOException {
        var f = new Fixture() {
            int attempts;
            @Override public boolean replace(SovereignCovenant expected, SovereignCovenant next) {
                if (next.state() == REVOKED && ++attempts == 1) return false;
                return super.replace(expected, next);
            }
        };
        var id = offer(f, HUNTER, "ice_1").orElseThrow();
        f.actor = HUNTER;
        assertTrue(decide(f, HUNTER, id, ACTIVE));
        f.recordDeath(PATRON.id());
        f.actor = null;
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, id));
        f.restart();
        assertEquals(ACTIVE, f.slot.state());
        f.actor = HUNTER;
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        f.actor = null;
        assertTrue(reconcilePatronDeath(f, PATRON, HUNTER, id));
        f.restart();
        assertFalse(reconcilePatronDeath(f, PATRON, HUNTER, id));
        assertEquals(2, f.attempts);
    }

    @Test void voluntaryLoanAndRevocationNeverEditEitherPersonalPortfolio() throws IOException {
        for (boolean npcPatron : new boolean[]{true, false}) {
            var f = new Fixture();
            if (!npcPatron) { f.actor = f.patron = HUNTER; f.hunter = PATRON; }
            var personal = f.personal;
            var source = f.source;
            var id = offer(f, f.hunter, "ice_1").orElseThrow();
            assertTrue(offer(f, f.hunter, "ice_1").isEmpty());
            f.restart();
            f.actor = f.hunter;
            assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
            assertTrue(decide(f, f.hunter, id, ACTIVE));
            assertFalse(decide(f, f.hunter, id, ACTIVE));
            f.restart();
            assertTrue(mayBorrow(f, f.hunter, id, "ice_1"));
            assertFalse(mayBorrow(f, f.hunter, id, "ice_2"));
            assertFalse(f.personal.owns("ice"));
            f.actor = f.patron;
            assertTrue(decide(f, f.hunter, id, REVOKED));
            f.actor = f.hunter;
            assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
            f.restart();
            assertFalse(mayBorrow(f, f.hunter, id, "ice_1"));
            assertFalse(decide(f, f.hunter, id, ACTIVE));
            assertEquals(REVOKED, f.slot.state());
            assertEquals(personal, f.personal);
            assertEquals(source, f.source);
        }
    }

    @Test void guildCannotConsentOrReverseRefusalAndReofferNeedsFreshConsent() throws IOException {
        var f = new Fixture();
        var old = offer(f, HUNTER, "ice_1").orElseThrow();
        f.actor = GUILD_OWNER;
        assertFalse(decide(f, HUNTER, old, ACTIVE));
        assertFalse(decide(f, HUNTER, old, REFUSED));
        f.actor = PowerHolder.nativeHunter(HUNTER.id());
        assertFalse(decide(f, HUNTER, old, ACTIVE));
        f.actor = HUNTER;
        assertTrue(decide(f, HUNTER, old, REFUSED));
        f.restart();
        for (var actor : new PowerHolder[]{GUILD_OWNER, PATRON, HUNTER}) {
            f.actor = actor;
            assertFalse(decide(f, HUNTER, old, ACTIVE));
            assertFalse(mayBorrow(f, HUNTER, old, "ice_1"));
        }
        f.actor = PATRON;
        var fresh = offer(f, HUNTER, "ice_1").orElseThrow();
        assertNotEquals(old, fresh);
        f.actor = HUNTER;
        assertFalse(decide(f, HUNTER, old, ACTIVE));
        assertFalse(mayBorrow(f, HUNTER, fresh, "ice_1"));
        assertThrows(IllegalArgumentException.class, () -> SovereignCovenant.load(GUILD_OWNER, f.slot.save()));
    }

    @Test void certifiedBaselineBorrowedPowerAndOtherSkillsAreInsufficient() {
        var f = new Fixture();
        var source = f.source;
        f.source = PowerPortfolio.EMPTY.acquire("ice").progress("ice",
                FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.MASTER, Set.of("ice_1")));
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
        f.source = PowerPortfolio.EMPTY;
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
        f.source = source;
        assertTrue(offer(f, HUNTER, "ice_2").isEmpty());
        assertTrue(offer(f, HUNTER, "ice_authority").isEmpty());
        assertTrue(offer(f, PATRON, "ice_1").isEmpty());
        assertTrue(offer(f, PowerHolder.entityHunter(HUNTER.id()), "ice_1").isEmpty());
        f.compatible = false;
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
        f.compatible = true;
        f.cap = PowerMastery.BEGINNER;
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
        f.cap = PowerMastery.INTERMEDIATE;
        f.personal = f.personal.acquire("ice");
        assertTrue(offer(f, HUNTER, "ice_1").isEmpty());
        assertNull(f.slot);
    }

    @Test void independentlyEarnedTechniqueDuringLoanSurvivesRevocation() throws IOException {
        var f = new Fixture();
        var id = offer(f, HUNTER, "ice_1").orElseThrow();
        f.actor = HUNTER;
        assertTrue(decide(f, HUNTER, id, ACTIVE));
        assertTrue(mayBorrow(f, HUNTER, id, "ice_1"));
        // Independent acquisition and challenge completion belong to the personal owner.
        var achieved = earned("ice").families().get("ice");
        f.personal = f.personal.acquire("ice").progress("ice", achieved);
        var earnedBoth = f.personal;
        f.restart();
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        f.actor = GUILD_OWNER;
        assertFalse(decide(f, HUNTER, id, REVOKED));
        f.actor = PATRON;
        assertTrue(decide(f, HUNTER, id, REVOKED));
        assertFalse(decide(f, HUNTER, id, REVOKED));
        f.restart();
        assertEquals(earnedBoth, f.personal);
        assertEquals(achieved, f.personal.families().get("ice"));
        assertEquals(PowerMastery.INTERMEDIATE, f.personal.families().get("fire").earned());
    }

    @Test void eligibilityIsLiveAndDepartureDoesNotRequireThePatron() throws IOException {
        var f = new Fixture();
        var id = offer(f, HUNTER, "ice_1").orElseThrow();
        f.actor = HUNTER;
        f.compatible = false;
        assertFalse(decide(f, HUNTER, id, ACTIVE));
        f.compatible = true;
        f.capacity = false;
        assertFalse(decide(f, HUNTER, id, ACTIVE));
        f.capacity = true;
        assertTrue(decide(f, HUNTER, id, ACTIVE));
        f.restart();
        f.cap = PowerMastery.BEGINNER;
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        f.cap = PowerMastery.INTERMEDIATE;
        f.identity = "other";
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        f.identity = null;
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
        assertTrue(decide(f, HUNTER, id, DEPARTED));
        f.restart();
        assertEquals(DEPARTED, f.slot.state());
        assertFalse(mayBorrow(f, HUNTER, id, "ice_1"));
    }
}
