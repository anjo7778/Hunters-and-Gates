package com.huntersandgates.society.life;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.evolution.time.CalendarPhase;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.HunterPhysiologyStateTest.*;
import static org.junit.jupiter.api.Assertions.*;

class HunterPhysiologyEncodingTest {
    private static int bytes(JsonObject value) { return value.toString().getBytes(StandardCharsets.UTF_8).length; }
    private static String longest(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).max(Comparator.comparingInt(String::length)).orElseThrow();
    }
    @Test void everyOriginalBiographyFieldAndOptionalCredentialFitsTheTighterProvedReserve() {
        var row = HunterPhysiologyLifeTest.json(HunterPhysiologyLifeTest.life(60)).getAsJsonArray("people").get(0).getAsJsonObject();
        row.addProperty("career", longest(LifeState.Career.values())); row.addProperty("specialty", longest(LifeState.Specialty.values()));
        row.addProperty("routine", longest(LifeState.Routine.values())); row.addProperty("ambition", "漢".repeat(80));
        for (String key : List.of("enrolledCycle", "lastCycle", "observedTraining", "nativeTrainingCycle", "observedRaids",
                "lessonCycle", "supportCycle", "lastWorkCycle", "partnershipCycle")) row.addProperty(key, Long.MAX_VALUE);
        for (String key : List.of("lessons", "workDays")) row.addProperty(key, Integer.MAX_VALUE);
        for (String key : List.of("canonical", "romanceOptIn", "active", "dead")) row.addProperty(key, false);
        for (String key : List.of("mentor", "partner", "predecessor", "successor")) row.addProperty(key, HUNTER.toString());
        row.addProperty("adultAgeAtEnrollment", 100); row.addProperty("country", 63);
        JsonObject conversations = new JsonObject();
        for (int i = 0; i < 16; i++) conversations.addProperty(new UUID(0, i + 100).toString(), Long.MAX_VALUE);
        row.add("playerConversations", conversations); row.add("memories", new JsonArray());
        JsonObject credential = new JsonObject(); credential.addProperty("tier", longest(AcademyQualifications.Tier.values()));
        credential.addProperty("instructor", HUNTER.toString()); credential.addProperty("country", 63);
        credential.addProperty("paidLessons", Integer.MAX_VALUE);
        for (String key : List.of("cycle", "nativeTraining", "nativeRaids", "nativeWins")) credential.addProperty(key, Long.MAX_VALUE);
        row.add("credential", credential);
        Set<String> serializedFields = Arrays.stream(LifeState.Person.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers()))
                .map(java.lang.reflect.Field::getName).collect(Collectors.toSet());
        assertEquals(serializedFields, row.keySet(), "A new biography field must participate in the bound proof");
        assertEquals(Arrays.stream(AcademyQualifications.Credential.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName).collect(Collectors.toSet()), credential.keySet());
        assertTrue(bytes(row) + 1 <= LifeState.MAX_PERSON_SCALAR_BYTES);
    }
    @Test void originalCivilCodecMaximumFieldWidthsFitWithoutRemovingAnyAgeFields() {
        // Field-width envelope deliberately overestimates simultaneous semantic validity.
        var fraction = new CivilAgeFraction(BigInteger.ONE.shiftLeft(512).subtract(BigInteger.ONE),
                BigInteger.ONE.shiftLeft(320).subtract(BigInteger.TWO));
        var owner = new CivilAgingState(CIVIL, clock(0));
        var age = new CivilAgingState.Age(HUNTER, CivilAgingState.Origin.LEGACY_DEPENDENT,
                Long.MAX_VALUE, fraction, fraction, false, false, true);
        age.deadDays = fraction; age.frozenAt = fraction; age.lastStatusCycle = Long.MAX_VALUE; owner.ages.put(HUNTER, age);
        var row = CivilAgingCodec.write(owner).getAsJsonArray("ages").get(0).getAsJsonObject();
        assertEquals(Set.of("id", "origin", "source_cycle", "initial_years", "start_days", "known", "legacy_capped",
                "dead_days", "frozen_at", "last_status_cycle"), row.keySet());
        assertTrue(bytes(row) + 1 <= LifeState.MAX_CIVIL_AGE_BYTES);
    }
    @Test void realOptionalCodecRoundtripHasOneCompactClockAndFitsEveryBiographyAtCapacity() {
        BigInteger denominator = BigInteger.ONE.shiftLeft(320).subtract(BigInteger.TWO);
        BigInteger numerator = BigInteger.ONE.shiftLeft(512).subtract(BigInteger.ONE);
        var adopted = new CivilAgeFraction(numerator.subtract(denominator.multiply(BigInteger.valueOf(50))), denominator);
        var observed = new CivilAgeFraction(numerator, denominator);
        var wear = new CivilAgeFraction(denominator.multiply(BigInteger.valueOf(50)).subtract(BigInteger.ONE), denominator);
        var clock = new HunterPhysiologyState.Clock(EPOCH, Long.MAX_VALUE,
                new LivingTimeSettings(true, 10080, 10080, 10080, 10080), Long.MAX_VALUE, Long.MAX_VALUE);
        var state = new HunterPhysiologyState(HUNTER, ADOPTION, CIVIL, adopted, observed, wear, clock,
                Long.MAX_VALUE - 1, Long.MAX_VALUE, HunterPhysiologyState.Availability.INELIGIBLE, false);
        var encoded = HunterPhysiologyCodec.write(state);
        assertEquals(state, HunterPhysiologyCodec.read(encoded));
        assertFalse(encoded.getAsJsonObject("checkpoint").has("position"));
        assertEquals(Set.of("epoch", "settings_revision", "settings", "game_time", "native_cycle"),
                encoded.getAsJsonObject("checkpoint").keySet());
        assertTrue(bytes(encoded) + ",\"physiology\":".length() <= LifeState.MAX_PHYSIOLOGY_BYTES);
        assertEquals(532_201_472L, LifeState.maximumValidJsonBytes());
        assertEquals(512 * 1024 * 1024, LifeState.MAX_JSON_BYTES);
        assertTrue(LifeState.maximumValidJsonBytes() < LifeState.MAX_JSON_BYTES);
    }
    @Test void oneGlobalPolicyKeepsItsExactSolarCheckpointInsideTheExistingGlobalEnvelope() {
        var denominator = BigInteger.ONE.shiftLeft(256).subtract(BigInteger.ONE);
        var position = new CalendarPosition(CalendarPosition.MAX_SOLAR_DAY, CalendarPhase.DAYLIGHT,
                denominator.subtract(BigInteger.ONE), denominator);
        var clock = new CivilAgingState.Observation(EPOCH, Long.MAX_VALUE,
                new LivingTimeSettings(true, 10080, 10080, 10080, 10080), position, Long.MAX_VALUE, Long.MAX_VALUE);
        var policy = new HunterPhysiologyState.Policy(ADOPTION, CIVIL, clock, Long.MAX_VALUE, false);
        var encoded = HunterPhysiologyCodec.writePolicy(policy);
        assertEquals(policy, HunterPhysiologyCodec.readPolicy(encoded));
        assertTrue(encoded.getAsJsonObject("adopted_at").has("position"));
        assertTrue(bytes(encoded) < 1024, "The single policy fits inside the unchanged 65,536-byte global envelope");
    }
}
