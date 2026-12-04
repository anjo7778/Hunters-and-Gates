package com.huntersandgates.worldgen;

import static org.junit.jupiter.api.Assertions.*;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.LivingNationsPlan;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class LivingNationsCheckpointTest {
    private static final long SEED = 81;
    private static final LivingNationsPlan.Settings SETTINGS = LivingNationsPlan.Settings.defaults();

    @Test
    void expandedCheckpointRoundTripsCanonicalOrderAndPartialSurvey() {
        var countries = LivingNationsPlan.preview(SEED, SETTINGS);
        var geometry = CitySitePlan.of(SEED, countries);
        var plan = LivingDistrictPlan.of(geometry, 0, 0);
        var a = LivingDistrictTerrain.survey(plan, plan.districts().getFirst().key(),
                (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var b = LivingDistrictTerrain.survey(plan, plan.districts().getLast().key(),
                (x, z) -> new CityTerrainSurvey.Heights(61, 64));
        var checkpoint = LivingNationsCheckpoint.capture(SEED, countries, 3, List.of(b, a));
        var bytes = checkpoint.encode();
        var decoded = LivingNationsCheckpoint.decode(bytes, SEED, countries);
        assertEquals(geometry.fingerprint(), decoded.geometry());
        assertEquals(24, decoded.provinces().size());
        assertEquals(List.of(a, b), decoded.surveyed());
        assertTrue(decoded.surveyed().getFirst().assessment().suitable());
        assertFalse(decoded.surveyed().getLast().assessment().suitable());
        assertArrayEquals(bytes, decoded.encode());
        assertArrayEquals(bytes, LivingNationsCheckpoint.capture(SEED,
                countries.reversed(), 3, List.of(a, b)).encode());
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.capture(
                SEED, countries, 3, List.of(a, a)));
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.capture(
                SEED + 1, LivingNationsPlan.preview(SEED + 1, SETTINGS), 3, List.of(a)));
    }

    @Test
    void legacyGeometryStaysStableAcrossRenameAndRestore() {
        var countries = CountryModel.generate(SEED, CountryConfig.defaults());
        var renamed = countries.stream().map(c -> c.edited("Nation " + c.id(), "Capital",
                new CountryModel.Policy(CountryModel.BorderPolicy.ALLIES, false, true))).toList();
        var checkpoint = LivingNationsCheckpoint.capture(SEED, countries, 3, List.of());
        var bytes = checkpoint.encode();
        assertEquals(checkpoint.provinces(), LivingNationsCheckpoint.decode(bytes, SEED, renamed).provinces());
        assertEquals(checkpoint.geometry(), CitySitePlan.of(SEED, renamed).fingerprint());
        assertTrue(checkpoint.surveyed().isEmpty());
        assertEquals(96, countries.getFirst().cities().getFirst().radius());
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(
                bytes, SEED, LivingNationsPlan.preview(SEED, SETTINGS)));
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(
                bytes, SEED + 1, countries));
    }

    @Test
    void strictDecoderRejectsChangedPolicyProvinceAndMalformedRecords() {
        var countries = LivingNationsPlan.preview(SEED, SETTINGS);
        var plan = LivingDistrictPlan.of(CitySitePlan.of(SEED, countries), 0, 0);
        var a = LivingDistrictTerrain.survey(plan, plan.districts().getFirst().key(),
                (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var bytes = LivingNationsCheckpoint.capture(SEED, countries, 3, List.of(a)).encode();
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(
                Arrays.copyOf(bytes, bytes.length - 1), SEED, countries));
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(
                Arrays.copyOf(bytes, bytes.length + 1), SEED, countries));
        var policy = bytes.clone();
        ByteBuffer.wrap(policy).putInt(4, 99);
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(policy, SEED, countries));
        var province = bytes.clone();
        // 20 bytes of policy header + 64 hash + 8 counts + 8 province identity.
        ByteBuffer.wrap(province).putInt(100, 0);
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(province, SEED, countries));
        var sample = bytes.clone();
        // The single evidence entry ends with nine four-int samples.
        ByteBuffer.wrap(sample).putInt(sample.length - 144, Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(sample, SEED, countries));
        var huge = bytes.clone();
        ByteBuffer.wrap(huge).putInt(huge.length - 164, Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> LivingNationsCheckpoint.decode(huge, SEED, countries));
    }

    @Test
    void nativeEnvelopePreservesBadAndMismatchedDataWithoutResetting() {
        var countries = CountryModel.generate(SEED, CountryConfig.defaults());
        var original = LivingNationsCheckpoint.capture(SEED, countries, 3, List.of());
        var saved = LivingNationsSavedData.create(original);
        CompoundTag tag = saved.save(new CompoundTag(), null);
        var reopened = LivingNationsSavedData.load(tag, null);
        assertTrue(reopened.envelopeHealthy());
        assertArrayEquals(original.encode(), reopened.restore(SEED, countries).encode());
        assertThrows(IllegalArgumentException.class, () -> reopened.restore(SEED + 1, countries));
        assertEquals(tag, reopened.save(new CompoundTag(), null));
        var corrupt = tag.copy();
        var bytes = corrupt.getByteArray("payload");
        bytes[0] ^= 1;
        corrupt.putByteArray("payload", bytes);
        var bad = LivingNationsSavedData.load(corrupt, null);
        assertFalse(bad.envelopeHealthy());
        assertThrows(IllegalStateException.class, () -> bad.restore(SEED, countries));
        assertEquals(corrupt, bad.save(new CompoundTag(), null));
        var unknown = tag.copy();
        unknown.putInt("unknown", 1);
        assertFalse(LivingNationsSavedData.load(unknown, null).envelopeHealthy());
        assertThrows(IllegalStateException.class, () ->
                LivingNationsSavedData.unreadableFile().save(new CompoundTag(), null));
    }
}
