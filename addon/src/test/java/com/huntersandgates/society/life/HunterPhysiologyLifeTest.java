package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.SocietyServicesStorage;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.HunterPhysiologyStateTest.*;
import static com.huntersandgates.society.life.HunterPhysiologyState.Availability.*;
import static org.junit.jupiter.api.Assertions.*;

class HunterPhysiologyLifeTest {
    static LifeState life(int age) {
        var life = new LifeState(); person(life, HUNTER, age, false); life.adoptCivilAging(CIVIL, clock(0)); return life;
    }
    static void person(LifeState life, UUID id, int age, boolean canonical) {
        life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Original biography", canonical,
                age, false, 0, 0, 0);
    }
    static void adopt(LifeState life) { assertTrue(life.adoptPhysiology(ADOPTION, 0, ignored -> PRESENT)); }
    static void years(LifeState life, long count) {
        var previous = life.civilAging().checkpoint(); long ticks = count * 365 * SETTINGS.cycleTicks();
        life.civilAging().observe(new CivilAgingState.Observation(previous.epoch(), previous.settingsRevision(), previous.settings(),
                previous.position().advance(ticks, previous.settings()), previous.gameTime() + ticks, previous.nativeCycle()));
    }
    static HunterPhysiologyState state(LifeState life) { return life.person(HUNTER).physiology(); }
    static JsonObject json(LifeState life) { return JsonParser.parseString(life.toJson()).getAsJsonObject(); }
    static JsonObject row(JsonObject root) { return root.getAsJsonArray("people").get(0).getAsJsonObject().getAsJsonObject("physiology"); }

    @Test void defaultAndCivilOnlyOwnersKeepTheirOriginalExactWriteShape() {
        var legacy = new LifeState(); person(legacy, HUNTER, 60, false);
        for (LifeState original : new LifeState[]{legacy, life(60)}) {
            String bytes = original.toJson(); var loaded = LifeState.fromJson(bytes);
            assertNull(loaded.physiologyPolicy()); assertNull(loaded.person(HUNTER).physiology());
            assertEquals(bytes, loaded.toJson()); assertFalse(json(loaded).has("physiology"));
        }
    }
    @Test void adoptionCreatesOnlyItsOptionalRecordAndPreservesAllPriorBiographyFields() {
        var life = life(80); var original = json(life); adopt(life); var after = json(life);
        assertEquals(6, after.get("schema").getAsInt());
        var biography = after.getAsJsonArray("people").get(0).getAsJsonObject().deepCopy(); biography.remove("physiology");
        assertEquals(original.getAsJsonArray("people").get(0), biography);
        assertEquals(original.get("civilAging"), after.get("civilAging")); assertEquals(1, state(life).conditionFactor());
        String bytes = life.toJson(); assertEquals(bytes, LifeState.fromJson(bytes).toJson());
        assertFalse(life.adoptPhysiology(UUID.randomUUID(), 0, ignored -> PRESENT)); assertEquals(bytes, life.toJson());
    }
    @Test void unknownCanonicalAndOldCappedAgesRemainAbsent() {
        var life = new LifeState();
        person(life, HUNTER, 60, false); person(life, new UUID(0, 10), 0, false);
        person(life, new UUID(0, 11), 100, false); person(life, new UUID(0, 12), 60, true);
        life.adoptCivilAging(CIVIL, clock(0)); adopt(life);
        assertNotNull(state(life));
        for (long id : new long[]{10, 11, 12}) assertNull(life.person(new UUID(0, id)).physiology());
        assertEquals(life.toJson(), LifeState.fromJson(life.toJson()).toJson());
    }
    @Test void unhealthyOrUnadoptedCivilStateCannotBeSilentlyEnabledByPhysiology() {
        var legacy = new LifeState(); person(legacy, HUNTER, 80, false); String before = legacy.toJson();
        assertThrows(IllegalStateException.class, () -> legacy.adoptPhysiology(ADOPTION, 0, ignored -> PRESENT));
        assertEquals(before, legacy.toJson());
        var paused = life(80); paused.civilAging().enabled(false, paused.civilAging().checkpoint()); before = paused.toJson();
        assertThrows(IllegalStateException.class, () -> paused.adoptPhysiology(ADOPTION, 0, ignored -> PRESENT));
        assertEquals(before, paused.toJson());
    }
    @Test void originalCivilProgressAndRepeatedNativeWorkSettleOnlyOnceAcrossReopen() {
        var life = life(60); adopt(life); years(life, 1);
        assertTrue(life.observePhysiology(HUNTER, 0, PRESENT)); assertEquals(.995, state(life).conditionFactor(), 1e-12);
        String bytes = life.toJson(); life = LifeState.fromJson(bytes);
        assertFalse(life.observePhysiology(HUNTER, 0, PRESENT)); assertEquals(bytes, life.toJson());
        years(life, 1); assertTrue(life.observePhysiology(HUNTER, 0, PRESENT));
        assertEquals(CivilAgeFraction.of(2), state(life).wearYears());
    }
    @Test void pauseSettlesItsActualBoundaryAndResumeConsumesTheWholeDisabledPeriod() {
        var life = life(60); adopt(life); years(life, 1);
        assertTrue(life.physiologyEnabled(false, 0, ignored -> PRESENT));
        assertEquals(CivilAgeFraction.of(1), state(life).wearYears()); assertFalse(state(life).continuous());
        years(life, 10); assertTrue(life.physiologyEnabled(true, 0, ignored -> PRESENT));
        assertEquals(CivilAgeFraction.of(1), state(life).wearYears());
        years(life, 1); life.observePhysiology(HUNTER, 0, PRESENT);
        assertEquals(CivilAgeFraction.of(2), state(life).wearYears());
    }
    @Test void newBiographiesStartProspectivelyAndDisabledAbsenceIsNotPopulated() {
        var life = life(60); adopt(life); assertTrue(life.physiologyEnabled(false, 0, ignored -> PRESENT));
        UUID newcomer = new UUID(0, 20); person(life, newcomer, 80, false); years(life, 2);
        assertFalse(life.observePhysiology(newcomer, 0, PRESENT)); assertNull(life.person(newcomer).physiology());
        assertTrue(life.physiologyEnabled(true, 0, ignored -> PRESENT));
        assertEquals(CivilAgeFraction.of(82), life.person(newcomer).physiology().adoptedYears());
        assertEquals(CivilAgeFraction.ZERO, life.person(newcomer).physiology().wearYears());
    }
    @Test void originalUnavailableObservationCannotGrantCatchupWhenTheProfileReturns() {
        var life = life(60); adopt(life); years(life, 1); life.observePhysiology(HUNTER, 0, PRESENT);
        years(life, 1); life.observePhysiology(HUNTER, 0, MISSING);
        years(life, 5); life.observePhysiology(HUNTER, 0, PRESENT);
        assertEquals(CivilAgeFraction.of(1), state(life).wearYears());
        years(life, 1); life.observePhysiology(HUNTER, 0, PRESENT);
        assertEquals(CivilAgeFraction.of(2), state(life).wearYears());
    }
    @Test void policyPreflightFailureCannotPartiallyAdoptOtherBiographies() {
        var life = life(60); person(life, new UUID(0, 30), 70, false); String original = life.toJson();
        assertThrows(IllegalStateException.class, () -> life.adoptPhysiology(ADOPTION, 0, id -> {
            if (!id.equals(HUNTER)) throw new IllegalStateException("Missing original owner observation"); return PRESENT;
        }));
        assertEquals(original, life.toJson()); assertNull(life.physiologyPolicy()); assertNull(state(life));
    }
    @Test void inconsistentIdentityAgeClockOrFutureFieldsRejectTheWholeLifeRecord() {
        var life = life(60); adopt(life); years(life, 1); life.observePhysiology(HUNTER, 0, PRESENT);
        for (String field : new String[]{"hunter", "adoption", "civil_adoption"}) {
            var root = json(life); row(root).addProperty(field, UUID.randomUUID().toString());
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(root.toString()));
        }
        var age = json(life); row(age).getAsJsonObject("observed_years").addProperty("numerator", "999");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(age.toString()));
        var settings = json(life); row(settings).getAsJsonObject("checkpoint").getAsJsonObject("settings").addProperty("daylight", 2);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(settings.toString()));
        var future = json(life); row(future).addProperty("future_longevity", 1);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(future.toString()));
        var downgrade = json(life); downgrade.addProperty("schema", 5);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(downgrade.toString()));
    }
    @Test void compactClockDoesNotAcceptADuplicateOrUnknownSolarOwner() {
        var life = life(60); adopt(life); var root = json(life);
        assertFalse(row(root).getAsJsonObject("checkpoint").has("position"));
        row(root).getAsJsonObject("checkpoint").add("position", root.getAsJsonObject("civilAging").getAsJsonObject("checkpoint").get("position").deepCopy());
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(root.toString()));
    }
    @Test void originalNativeCycleBoundsAlsoConstrainTheOptionalRecord() {
        var life = life(60); adopt(life); life.observePhysiology(HUNTER, 1, PRESENT);
        assertThrows(IllegalArgumentException.class, () -> life.validateCivilNativeCycle(0));
        assertDoesNotThrow(() -> life.validateCivilNativeCycle(1));
    }
    @Test void malformedPhysiologyPreservesTheExactOriginalRawServicesEnvelope() {
        var life = life(60); adopt(life); var malformed = json(life); row(malformed).addProperty("schema", 99);
        CompoundTag payload = new CompoundTag(); payload.putInt("schema", 1); payload.putLong("policy_revision", 0);
        payload.putByteArray("life", malformed.toString().getBytes(StandardCharsets.UTF_8)); payload.putByteArray("civic", new byte[]{1});
        payload.put("commerce", new CompoundTag());
        CompoundTag original = new CompoundTag(); original.put(SocietyServicesStorage.TAG_KEY, payload.copy());
        FakeOwner owner = new FakeOwner(); SocietyServicesStorage.read(owner, original, 0);
        assertNull(owner.hg$getServices()); assertEquals(payload, owner.hg$getQuarantinedServices());
        CompoundTag rewritten = new CompoundTag(); SocietyServicesStorage.write(owner, rewritten); assertEquals(original, rewritten);
    }
    private static final class FakeOwner implements SocietyServicesCarrier {
        private SocietyServicesState state; private Tag raw;
        public SocietyServicesState hg$getServices() { return state; }
        public void hg$setServices(SocietyServicesState value) { state = value; }
        public Tag hg$getQuarantinedServices() { return raw; }
        public void hg$setQuarantinedServices(Tag value) { raw = value; }
    }
}
