package com.huntersandgates.society.generation;

import java.nio.ByteBuffer;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;
import static com.huntersandgates.society.generation.SocietyGenerationSettings.*;

class EraFoundingPolicyTest {
    @Test void onlyNewOriginalCreationFreezesPolicyAndOldRecordsStayByteIdentical() {
        for (var era : Era.values()) {
            var old = new SocietyGenerationSettings(original(7, 19L, era, Population.NORMAL),
                    true, true, true, EventIntensity.NORMAL, true);
            byte[] bytes = old.encode();
            assertEquals(25, bytes.length);
            assertEquals(1, ByteBuffer.wrap(bytes).getInt(4));
            var loaded = decode(bytes);
            assertNull(loaded.eraPolicy());
            assertArrayEquals(bytes, loaded.encode());

            var draft = new SocietyGenerationDraft(Mode.ORIGINAL, 19L, era, Population.NORMAL,
                    true, true, true, EventIntensity.NORMAL, true);
            var created = draft.resolve(7);
            assertEquals(old.plan(), created.plan(), "Policy must not reroll existing identity/seed contract");
            assertEquals(EraFoundingPolicy.forEra(era), created.eraPolicy());
            assertEquals(42, created.encode().length);
            assertEquals(2, ByteBuffer.wrap(created.encode()).getInt(4));
            assertEquals(created, decode(created.encode()));
            assertArrayEquals(created.encode(), decode(created.encode()).encode());

            var legacy = new SocietyGenerationDraft(Mode.LEGACY, null, era, Population.NORMAL,
                    true, true, true, EventIntensity.NORMAL, true).resolve(7);
            assertNull(legacy.eraPolicy());
            assertEquals(25, legacy.encode().length);
        }
    }

    @Test void savedPolicyValuesNeverRecalculateFromTheCurrentEraDefaults() {
        var frozen = new EraFoundingPolicy(1, Era.DEVELOPING, 37, 42, 21, 28, 31,
                19, 17, 19, 47, true, false, false, 2);
        var settings = new SocietyGenerationSettings(original(7, -91L, Era.DEVELOPING, Population.LARGE),
                false, true, false, EventIntensity.LOW, true, frozen);
        assertNotEquals(EraFoundingPolicy.forEra(Era.DEVELOPING), frozen);
        assertEquals(frozen, decode(settings.encode()).eraPolicy());
    }

    @Test void policyMustMatchOriginalEraAndUnknownDataFailsClosed() {
        var policy = EraFoundingPolicy.forEra(Era.VETERAN);
        assertThrows(IllegalArgumentException.class, () -> new SocietyGenerationSettings(legacy(1),
                true, true, true, EventIntensity.NORMAL, true, policy));
        assertThrows(IllegalArgumentException.class, () -> new SocietyGenerationSettings(
                original(1, null, Era.DEVELOPING, Population.NORMAL),
                true, true, true, EventIntensity.NORMAL, true, policy));
        byte[] valid = new SocietyGenerationSettings(original(1, null, Era.VETERAN, Population.NORMAL),
                true, true, true, EventIntensity.NORMAL, true, policy).encode();
        for (int size = 0; size < valid.length; size++) {
            byte[] truncated = Arrays.copyOf(valid, size);
            assertThrows(IllegalArgumentException.class, () -> decode(truncated));
        }
        assertThrows(IllegalArgumentException.class, () -> decode(Arrays.copyOf(valid, valid.length + 1)));
        for (int offset : new int[]{7, 28, 29, 30, 37, 38, 39, 40}) {
            byte[] malformed = valid.clone(); malformed[offset] = (byte) 0xff;
            assertThrows(IllegalArgumentException.class, () -> decode(malformed), "field at " + offset);
        }
        byte[] missingPolicy = valid.clone(); ByteBuffer.wrap(missingPolicy).putInt(4, 1);
        assertThrows(IllegalArgumentException.class, () -> decode(missingPolicy));
    }

    @Test void fourProfilesDistinguishInitialHunterInstitutionsWithoutChangingThePlanIdentity() {
        var first = EraFoundingPolicy.forEra(Era.FIRST_AWAKENING);
        var early = EraFoundingPolicy.forEra(Era.DEVELOPING);
        var mature = EraFoundingPolicy.forEra(Era.ESTABLISHED);
        var veteran = EraFoundingPolicy.forEra(Era.VETERAN);
        assertEquals(0, first.guildPresencePercent());
        assertFalse(first.licensingAvailable());
        assertFalse(first.academyAvailable());
        assertFalse(first.advancedServicesAvailable());
        assertTrue(early.guildPresencePercent() > 0 && early.guildPresencePercent() < mature.guildPresencePercent());
        assertTrue(early.licensingAvailable() && early.academyAvailable());
        assertFalse(early.advancedServicesAvailable());
        assertTrue(mature.advancedServicesAvailable() && veteran.advancedServicesAvailable());
        assertTrue(first.hunterExperiencePercent() < early.hunterExperiencePercent());
        assertTrue(early.hunterExperiencePercent() < mature.hunterExperiencePercent());
        assertTrue(mature.hunterExperiencePercent() < veteran.hunterExperiencePercent());
        assertTrue(veteran.founderMaximumAge() > mature.founderMaximumAge());
        assertTrue(veteran.backstoryYears() >= 30);
        assertEquals(0, first.backstoryYears());
    }

    @Test void frozenAgeCannotExceedTheActualLifeEnrollmentCapacity() {
        var supported = new EraFoundingPolicy(1, Era.VETERAN, 100, 100, 100, 100, 100,
                100, 100, 18, 100, true, true, true, 30);
        var settings = new SocietyGenerationSettings(original(1, null, Era.VETERAN, Population.SMALL),
                true, true, true, EventIntensity.NORMAL, true, supported);
        assertEquals(100, decode(settings.encode()).eraPolicy().founderMaximumAge());
        assertThrows(IllegalArgumentException.class, () -> new EraFoundingPolicy(1, Era.VETERAN,
                100, 100, 100, 100, 100, 100, 100, 18, 101, true, true, true, 30));
        byte[] malformed = settings.encode();
        malformed[38] = 101; // The frozen policy's maximum-age field in settings schema two.
        byte[] retained = malformed.clone();
        assertThrows(IllegalArgumentException.class, () -> decode(malformed));
        assertArrayEquals(retained, malformed, "Fail-closed decoding must not rewrite unsupported saved bytes");
    }
}
