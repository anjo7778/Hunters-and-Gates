package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.CivilAgingStateTest.*;
import static org.junit.jupiter.api.Assertions.*;

class CivilAgingLifeTest {
    private static FamilyState.Dependent child(LifeState life) { return life.families().dependents().iterator().next(); }
    private static JsonObject json(LifeState life) { return JsonParser.parseString(life.toJson()).getAsJsonObject(); }
    private static JsonObject childRow(JsonObject root) { return root.getAsJsonObject("families").getAsJsonArray("dependents").get(0).getAsJsonObject(); }
    private static JsonObject anchor(JsonObject root, UUID id) {
        for (var item : root.getAsJsonObject("civilAging").getAsJsonArray("ages"))
            if (item.getAsJsonObject().get("id").getAsString().equals(id.toString())) return item.getAsJsonObject();
        throw new AssertionError("No original age anchor");
    }
    private static LifeState adult() {
        LifeState life = family(18 * 365L - 1, 365);
        life.civilAging().observe(ticks(life.civilAging().checkpoint(), FAST.cycleTicks())); return life;
    }
    private static void register(LifeState life) {
        var child = child(life); long cycle = life.civilAging().checkpoint().nativeCycle();
        person(life, child.id(), 18, cycle);
        assertTrue(life.families().confirmNativeRegistration(child.id(), cycle));
    }
    @Test void readingAndSavingLegacyRecordsNeverAdoptsOrChangesTheirWriteShape() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0); person(life, id(2), 24, 0);
        life.families().welcome(id(1), id(2), 0, "Child", 0, "Korea", true);
        String original = life.toJson(); var loaded = LifeState.fromJson(original);
        assertNull(loaded.civilAging()); assertFalse(json(loaded).has("civilAging"));
        assertEquals(17, child(loaded).age(17 * 120L)); assertEquals(original, loaded.toJson());
    }
    @Test void adoptionPreservesEveryOriginalBiographyAndDependentField() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0); person(life, id(2), 24, 0);
        var child = life.families().welcome(id(1), id(2), 0, "Child", 0, "Korea", true);
        life.families().recordCare(child.id(), 119, true);
        JsonObject before = json(life); assertTrue(life.adoptCivilAging(ADOPTION, point(119)));
        JsonObject after = json(life); var originalChild = childRow(after).deepCopy(); originalChild.remove("civil");
        assertEquals(before.get("people"), after.get("people")); assertEquals(childRow(before), originalChild);
        assertEquals(CivilAgeFraction.of(119, 120), life.civilAging().exactYears(child.id()));
        assertEquals(CivilAgeFraction.of(2_999, 120), life.civilAging().exactYears(id(1)));
        assertFalse(life.adoptCivilAging(UUID.randomUUID(), point(999))); assertEquals(after, json(life));
    }
    @Test void nearAdulthoodNeedsExactlyOneRealCivilDayAndRecordsOneTransition() {
        LifeState life = family(18 * 365L - 1, 365); var child = child(life); var state = life.civilAging();
        assertEquals(CivilAgeFraction.of(6_569, 365), state.exactYears(child.id()));
        assertNull(life.families().observeBirthdayTransition(child.id(), 6_569));
        state.observe(ticks(state.checkpoint(), FAST.cycleTicks() - 1)); assertEquals(17, child.age(Long.MAX_VALUE));
        assertNull(life.families().eligibleAdult(6_569, Set.of()));
        state.observe(ticks(state.checkpoint(), 1)); assertEquals(18, child.age(0));
        var birthday = life.families().observeBirthdayTransition(child.id(), 6_569);
        assertEquals(new FamilyState.Birthday(17, 18), birthday); assertTrue(birthday.cameOfAge());
        assertTrue(child.civilAdulthoodRecorded()); assertNull(life.families().observeBirthdayTransition(child.id(), 6_569));
        assertEquals(0, child.supportedDays()); assertNull(life.person(child.id()));
        life = LifeState.fromJson(life.toJson());
        assertNull(life.families().observeBirthdayTransition(child.id(), 6_569));
        assertTrue(life.families().dependent(child.id()).civilAdulthoodRecorded());
    }
    @Test void adoptionDoesNotInventPastBirthdaysOrCameOfAgeMemories() {
        LifeState life = family(20 * 120L, 120); var child = child(life);
        assertNull(life.families().observeBirthdayTransition(child.id(), 2_400));
        assertFalse(child.civilAdulthoodRecorded());
        life.civilAging().observe(ticks(life.civilAging().checkpoint(), 365 * FAST.cycleTicks()));
        var observed = life.families().observeBirthdayTransition(child.id(), 2_400);
        assertEquals(new FamilyState.Birthday(20, 21), observed); assertFalse(observed.cameOfAge());
        assertEquals(life.toJson(), LifeState.fromJson(life.toJson()).toJson());
    }
    @Test void nativeVacancyEligibilityAndRegistrationKeepTheExactExistingCivilIdentity() {
        LifeState life = adult(); var child = child(life); long cycle = life.civilAging().checkpoint().nativeCycle();
        assertEquals(child, life.families().eligibleAdult(cycle, Set.of(), "Korea"));
        assertNull(life.families().eligibleAdult(cycle, Set.of(child.id()), "Korea"));
        assertNull(life.families().eligibleAdult(cycle, Set.of(), "France"));
        var exact = life.civilAging().exactYears(child.id()); register(life);
        assertEquals(exact, life.civilAging().exactYears(child.id()));
        assertTrue(cycle < child.adulthoodCycle(), "The typed proof is necessary; legacy cycle adulthood has not occurred");
        assertFalse(life.families().confirmNativeRegistration(child.id(), cycle));
        life = LifeState.fromJson(life.toJson()); assertTrue(child(life).hunterRegistered());
        assertEquals(18, life.ageYears(child.id(), Long.MAX_VALUE));
    }
    @Test void careRemainsOncePerNativeCycleAndStopsAtActualAdulthood() {
        LifeState life = family(6_569, 365); var child = child(life);
        assertTrue(life.families().recordCare(child.id(), 6_569, true));
        assertFalse(life.families().recordCare(child.id(), 6_569, true));
        life.civilAging().observe(ticks(life.civilAging().checkpoint(), FAST.cycleTicks()));
        assertFalse(life.families().recordCare(child.id(), 6_570, true));
        assertEquals(1, child.spentGold()); assertEquals(1, child.supportedDays());
    }
    @Test void newlyEnrolledPeopleAndChildrenReceiveOnlyProspectiveChronology() {
        LifeState life = family(6_569, 365);
        person(life, id(10), 24, 6_569); person(life, id(11), 24, 6_569);
        var newborn = life.families().welcome(id(10), id(11), 6_569, "Prospective child", 0, "Korea", false);
        assertNotNull(newborn); assertEquals(0, newborn.age(Long.MAX_VALUE)); assertEquals(24, life.ageYears(id(10), Long.MAX_VALUE));
        life.civilAging().observe(ticks(life.civilAging().checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(1, newborn.age(0)); assertEquals(25, life.ageYears(id(10), 0));
        assertEquals(life.toJson(), LifeState.fromJson(life.toJson()).toJson());
    }
    @Test void aRejectedBirthCannotLeaveAnAgeAnchorOrAnOrphanWitness() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0); person(life, id(2), 24, 0);
        life.adoptCivilAging(ADOPTION, point(0)); String before = life.toJson();
        assertThrows(IllegalArgumentException.class, () -> life.families().welcome(id(1), id(2), 0, "Invalid\nname", 0, "Korea", true));
        assertEquals(before, life.toJson());
        UUID collision = UUID.nameUUIDFromBytes(("huntersgates:family:" + id(1) + ":" + id(2) + ":0").getBytes(StandardCharsets.UTF_8));
        person(life, collision, 24, 0); before = life.toJson();
        assertNull(life.families().welcome(id(1), id(2), 0, "Collision", 0, "Korea", true));
        assertEquals(before, life.toJson());
        assertEquals(0, json(life).getAsJsonObject("civilAging").getAsJsonArray("witnesses").size());
    }
    @Test void missingProspectiveRegistrationProofCannotFallBackToLegacyCycleEligibility() {
        LifeState life = adult(); register(life); JsonObject root = json(life);
        childRow(root).getAsJsonObject("civil").remove("awakening");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        childRow(root).addProperty("awakeningCycle", child(life).adulthoodCycle() + 1);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
    }
    @Test void futureProofSchemaAndWrongOriginalParentOrChildAreQuarantined() {
        LifeState life = adult(); register(life);
        for (String field : new String[]{"schema", "dependent", "first_parent", "subject", "adoption"}) {
            JsonObject root = json(life), proof = childRow(root).getAsJsonObject("civil").getAsJsonObject("awakening");
            if (field.equals("schema")) proof.addProperty(field, 2); else proof.addProperty(field, id(999).toString());
            assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()), field);
        }
    }
    @Test void futureAgeAndFutureClockProofCannotBeAccepted() {
        LifeState life = adult(); register(life);
        JsonObject root = json(life), proof = childRow(root).getAsJsonObject("civil").getAsJsonObject("awakening");
        proof.getAsJsonObject("progress_days").addProperty("numerator", "1000");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        JsonObject other = json(life);
        childRow(other).getAsJsonObject("civil").getAsJsonObject("awakening").getAsJsonObject("clock").addProperty("game_time", Long.MAX_VALUE);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(other.toString()));
    }
    @Test void unseenEpochAndFutureTimeCannotInventAnIssuedHistoricalWitness() {
        LifeState life = adult(); register(life); JsonObject root = json(life);
        var proof = childRow(root).getAsJsonObject("civil").getAsJsonObject("awakening");
        proof.getAsJsonObject("clock").addProperty("epoch", id(999).toString());
        proof.getAsJsonObject("clock").addProperty("game_time", Long.MAX_VALUE);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
    }
    @Test void anOldClockCannotBeSwappedIntoCurrentProgressAndOriginalWitnessInventoryIsExact() {
        LifeState life = adult(); register(life); JsonObject root = json(life);
        var proof = childRow(root).getAsJsonObject("civil").getAsJsonObject("awakening");
        proof.add("clock", root.getAsJsonObject("civilAging").get("adopted_at").deepCopy());
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        JsonObject missing = json(life); missing.getAsJsonObject("civilAging").getAsJsonArray("witnesses").remove(0);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(missing.toString()));
        JsonObject orphan = json(life); childRow(orphan).getAsJsonObject("civil").remove("awakening");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(orphan.toString()));
    }
    @Test void issuedHistoricalReceiptsSurviveAnActualModelEpochAndSettingsTransition() {
        LifeState life = adult(); register(life); var state = life.civilAging();
        var before = childRow(json(life)).getAsJsonObject("civil").get("awakening").deepCopy();
        var old = state.checkpoint();
        state.observe(new CivilAgingState.Observation(id(888), old.settingsRevision() + 1,
                new com.huntersandgates.evolution.time.LivingTimeSettings(true, 2, 3, 4, 5),
                com.huntersandgates.evolution.time.CalendarPosition.fromNativeDayTime(0), old.gameTime() + 1, old.nativeCycle()));
        state.observe(ticks(state.checkpoint(), 100));
        LifeState loaded = LifeState.fromJson(life.toJson());
        assertEquals(before, childRow(json(loaded)).getAsJsonObject("civil").get("awakening"));
        assertEquals(life.toJson(), loaded.toJson());
    }
    @Test void aFabricatedAdultProofCannotExceedTheActualAgeOfAChildDeadThroughout() {
        // This corrupts both the canonical receipt and its family reference;
        // the independent chronological upper bound must still reject it.
        LifeState life = adult(); register(life); JsonObject root = json(life); UUID id = child(life).id();
        var age = anchor(root, id); age.add("frozen_at", CivilAgingCodec.fraction(CivilAgeFraction.ZERO));
        for (var item : root.getAsJsonArray("people")) {
            var p = item.getAsJsonObject(); if (p.get("id").getAsString().equals(id.toString())) {
                p.addProperty("dead", true); p.addProperty("active", false); p.addProperty("routine", "DECEASED");
            }
        }
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
    }
    @Test void theCurrentNativeCycleCannotPredateTheOriginalAdoption() {
        LifeState life = adult(); JsonObject root = json(life);
        root.getAsJsonObject("civilAging").getAsJsonObject("checkpoint").addProperty("native_cycle", 0);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        var state = life.civilAging(); var previous = state.checkpoint();
        state.observe(new CivilAgingState.Observation(previous.epoch(), previous.settingsRevision(), previous.settings(), previous.position(), previous.gameTime(), 0));
        assertEquals(previous, state.checkpoint()); assertEquals(CivilAgingState.Status.TIME_DISCONTINUITY, state.status());
    }
    @Test void legitimateClockOffEnrollmentDeathAndFamilyEventsRoundTripAgainstTheNativeOwner() {
        LifeState life = clockOffLife(); String original = life.toJson();
        long nativeCycle = 2_167;
        assertEquals(2_160, life.civilAging().checkpoint().nativeCycle());
        assertTrue(life.civilAging().age(id(1)).deceased());
        assertEquals(24, life.ageYears(id(12), nativeCycle));
        assertEquals(CivilAgeFraction.ZERO, life.civilAging().acceptedDays());
        assertTrue(child(life).hunterRegistered());
        CompoundTag nativeRoot = envelope(life, nativeCycle);
        FakeOwner loaded = new FakeOwner(); SocietyServicesStorage.read(loaded, nativeRoot, nativeCycle);
        assertNull(loaded.hg$getQuarantinedServices()); assertNotNull(loaded.hg$getServices());
        assertEquals(original, loaded.hg$getServices().life().toJson());
        CompoundTag rewritten = new CompoundTag(); rewritten.putLong("simulationCycle", nativeCycle);
        SocietyServicesStorage.write(loaded, rewritten); assertEquals(nativeRoot, rewritten);
    }
    @Test void coherentFutureCyclesStillQuarantineTheCompleteServicesAtTheOriginalNativeBoundary() {
        LifeState life = clockOffLife(); long nativeCycle = 2_167, future = nativeCycle + 1;
        for (String field : new String[]{"source", "status", "event", "clock"}) {
            JsonObject modified = json(life);
            switch (field) {
                case "source" -> {
                    var age = anchor(modified, id(12)); age.addProperty("source_cycle", future); age.addProperty("last_status_cycle", future);
                    var person = personRow(modified, id(12)); person.addProperty("enrolledCycle", future); person.addProperty("lastCycle", future);
                }
                case "status" -> {
                    anchor(modified, id(1)).addProperty("last_status_cycle", future);
                    personRow(modified, id(1)).addProperty("lastCycle", future);
                }
                case "event" -> {
                    childRow(modified).addProperty("awakeningCycle", future);
                    childRow(modified).getAsJsonObject("civil").getAsJsonObject("awakening").addProperty("native_cycle", future);
                    for (var row : modified.getAsJsonObject("civilAging").getAsJsonArray("witnesses"))
                        if (row.getAsJsonObject().get("role").getAsString().equals("AWAKENING"))
                            row.getAsJsonObject().getAsJsonObject("proof").addProperty("native_cycle", future);
                }
                case "clock" -> modified.getAsJsonObject("civilAging").getAsJsonObject("checkpoint").addProperty("native_cycle", future);
                default -> throw new AssertionError(field);
            }
            // Both references are structurally coherent. The independently loaded
            // native cycle, not an older civil checkpoint, rejects the future.
            LifeState decoded = assertDoesNotThrow(() -> LifeState.fromJson(modified.toString()), field);
            assertThrows(IllegalArgumentException.class, () -> decoded.validateCivilNativeCycle(nativeCycle), field);
            CompoundTag nativeRoot = envelope(life, nativeCycle);
            nativeRoot.getCompound(SocietyServicesStorage.TAG_KEY).putByteArray("life", modified.toString().getBytes(StandardCharsets.UTF_8));
            Tag original = nativeRoot.get(SocietyServicesStorage.TAG_KEY).copy();
            FakeOwner loaded = new FakeOwner(); SocietyServicesStorage.read(loaded, nativeRoot, nativeCycle);
            assertNull(loaded.hg$getServices(), field); assertEquals(original, loaded.hg$getQuarantinedServices(), field);
            CompoundTag rewritten = new CompoundTag(); rewritten.putLong("simulationCycle", nativeCycle);
            SocietyServicesStorage.write(loaded, rewritten); assertEquals(nativeRoot, rewritten, field);
        }
    }
    private static LifeState clockOffLife() {
        LifeState life = family(2_160, 120);
        life.civilAging().unavailable(CivilAgingState.Status.CLOCK_UNAVAILABLE);
        for (int i : new int[]{10, 11, 12}) person(life, id(i), 24, 2_167);
        var newborn = life.families().welcome(id(10), id(11), 2_167, "Clock-off child", 0, "Korea", false);
        assertNotNull(newborn); assertTrue(life.families().recordCare(newborn.id(), 2_167, true));
        life.observe(id(1), 2_167, 0, 0, false, true, 0, LifeState.Routine.DECEASED);
        person(life, child(life).id(), 18, 2_167);
        assertTrue(life.families().confirmNativeRegistration(child(life).id(), 2_167));
        return life;
    }
    private static JsonObject personRow(JsonObject root, UUID id) {
        for (var item : root.getAsJsonArray("people"))
            if (item.getAsJsonObject().get("id").getAsString().equals(id.toString())) return item.getAsJsonObject();
        throw new AssertionError("No original biography");
    }
    private static CompoundTag envelope(LifeState life, long nativeCycle) {
        var defaults = new SocietyServicesState(); var owner = new FakeOwner();
        owner.hg$setServices(new SocietyServicesState(life, defaults.commerce(), defaults.civic(), 0));
        CompoundTag root = new CompoundTag(); root.putLong("simulationCycle", nativeCycle);
        SocietyServicesStorage.write(owner, root); return root;
    }
    @Test void adoptionRequiresSettledCursorsAndTheOriginalNativeDeathStatus() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0);
        assertEquals("", CivilAgingAdoption.issue(life, id -> new CivilAgingAdoption.NativeStatus(true, false)));
        assertTrue(CivilAgingAdoption.issue(life, id -> new CivilAgingAdoption.NativeStatus(false, true)).contains("death"));
        assertTrue(CivilAgingAdoption.issue(life, id -> null).contains("death"));
        life.beginCycle(1, Set.of(id(1)));
        assertTrue(CivilAgingAdoption.issue(life, id -> new CivilAgingAdoption.NativeStatus(true, false)).contains("pending"));
        life.finishWork(id(1)); life.observe(id(1), 1, 0, 0, false, true, 0, LifeState.Routine.DECEASED);
        assertEquals("", CivilAgingAdoption.issue(life, id -> new CivilAgingAdoption.NativeStatus(false, true)));
    }
    @Test void everyMaximalIssuedProofFitsTheDeclaredOriginalOwnerStorageAllowance() {
        var denominator = java.math.BigInteger.ONE.shiftLeft(CivilAgingState.MAX_CARRY_BITS).subtract(java.math.BigInteger.ONE);
        var nearLimit = new CivilAgeFraction(denominator.multiply(CivilAgingState.MAX_DAYS.numerator()).subtract(java.math.BigInteger.ONE), denominator);
        var phaseDenominator = java.math.BigInteger.ONE.shiftLeft(256).subtract(java.math.BigInteger.ONE);
        var position = new com.huntersandgates.evolution.time.CalendarPosition(com.huntersandgates.evolution.time.CalendarPosition.MAX_SOLAR_DAY,
                com.huntersandgates.evolution.time.CalendarPhase.SUNRISE, phaseDenominator.subtract(java.math.BigInteger.ONE), phaseDenominator);
        var clock = new CivilAgingState.Observation(EPOCH, Long.MAX_VALUE,
                new com.huntersandgates.evolution.time.LivingTimeSettings(true, 10_080, 10_080, 10_080, 10_080), position, Long.MAX_VALUE, Long.MAX_VALUE);
        var proof = new CivilAgingState.Proof(CivilAgingState.Event.PARENT_AT_BIRTH, ADOPTION, id(1), id(3), id(1), id(2), Long.MAX_VALUE,
                nearLimit, nearLimit, clock);
        assertTrue(CivilAgingCodec.proof(proof).toString().getBytes(StandardCharsets.UTF_8).length <= 1_536);
        assertTrue(LifeState.maximumValidJsonBytes() < LifeState.MAX_JSON_BYTES);
    }
    @Test void originalCompletedAwakeningHistoryRemainsVerbatimAndHasNoInventedCivilProof() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0); person(life, id(2), 24, 0);
        var child = life.families().welcome(id(1), id(2), 0, "Old adult", 0, "Korea", true);
        person(life, child.id(), 18, 2_160); assertTrue(life.families().confirmNativeRegistration(child.id(), 2_160));
        life.adoptCivilAging(ADOPTION, point(2_160)); JsonObject root = json(life);
        assertFalse(childRow(root).getAsJsonObject("civil").has("awakening"));
        assertEquals(life.toJson(), LifeState.fromJson(life.toJson()).toJson());
        childRow(root).addProperty("awakeningCycle", 2_161);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
    }
    @Test void missingDuplicateOrReinterpretedAgeAnchorsFailClosed() {
        LifeState life = adult();
        JsonObject missing = json(life); missing.getAsJsonObject("civilAging").getAsJsonArray("ages").remove(0);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(missing.toString()));
        JsonObject duplicate = json(life); var entries = duplicate.getAsJsonObject("civilAging").getAsJsonArray("ages"); entries.add(entries.get(0).deepCopy());
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(duplicate.toString()));
        JsonObject changed = json(life); anchor(changed, child(life).id()).getAsJsonObject("initial_years").addProperty("numerator", "7000");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(changed.toString()));
    }
    @Test void adoptedSchemaCannotBeDowngradedOrSilentlyLoseItsFamilyOwner() {
        LifeState life = adult();
        JsonObject root = json(life); root.addProperty("schema", 2);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        root.remove("civilAging"); assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        JsonObject family = json(life); family.getAsJsonObject("families").addProperty("schema", 1);
        family.getAsJsonObject("families").remove("civilAgingId");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(family.toString()));
    }
    @Test void noncanonicalFractionsAndUnknownFieldsCannotSilentlyNormalizeSavedAuthority() {
        LifeState life = adult(); JsonObject root = json(life);
        var fraction = root.getAsJsonObject("civilAging").getAsJsonObject("accepted_days");
        fraction.addProperty("numerator", "2"); fraction.addProperty("denominator", "2");
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(root.toString()));
        JsonObject other = json(life); other.getAsJsonObject("civilAging").addProperty("future_age_owner", true);
        assertThrows(RuntimeException.class, () -> LifeState.fromJson(other.toString()));
    }
    @Test void originalRawNativeEnvelopeSurvivesMalformedProofReadAndRewriteExactly() {
        LifeState life = adult(); register(life); JsonObject bad = json(life);
        childRow(bad).getAsJsonObject("civil").getAsJsonObject("awakening").addProperty("schema", 99);
        CompoundTag payload = new CompoundTag(); payload.putInt("schema", 1); payload.putLong("policy_revision", 0);
        payload.putByteArray("life", bad.toString().getBytes(StandardCharsets.UTF_8)); payload.putByteArray("civic", new byte[]{1});
        payload.put("commerce", new CompoundTag());
        CompoundTag nativeRoot = new CompoundTag(); nativeRoot.put(SocietyServicesStorage.TAG_KEY, payload.copy());
        FakeOwner owner = new FakeOwner(); SocietyServicesStorage.read(owner, nativeRoot);
        assertNull(owner.hg$getServices()); assertEquals(payload, owner.hg$getQuarantinedServices());
        CompoundTag rewritten = new CompoundTag(); SocietyServicesStorage.write(owner, rewritten);
        assertEquals(nativeRoot, rewritten);
    }
    private static final class FakeOwner implements SocietyServicesCarrier {
        private SocietyServicesState state; private Tag raw;
        public SocietyServicesState hg$getServices() { return state; }
        public void hg$setServices(SocietyServicesState value) { state = value; }
        public Tag hg$getQuarantinedServices() { return raw; }
        public void hg$setQuarantinedServices(Tag value) { raw = value; }
    }
}
