package com.huntersandgates.society;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.NativeGateSurveyTest.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativeGateSurveyCodecTest {
    static NativeLocalLogisticsReceipt delivery(long cycle) {
        return new NativeLocalLogisticsReceipt(id(1), id(2), id(3), id(4), 99, 0, 6099, 6100,
                cycle, cycle - 1, 3, 3, NativeLocalLogisticsReceipt.crystalForRank(3), 1, 1, 1, 0, 20, 21, 71, 1, 999075);
    }
    static NativeGrowthState medical() {
        return adopted().medicalSupport(new NativeMedicalSupportReceipt(id(1), id(40), id(41), id(42), 1, 2000), true, true);
    }
    static CompoundTag valid() { return NativeGrowthCodec.write(adopted().surveyedGate(receipt(10, 1, 0, 1), true)); }

    @Test void allPriorContinuationShapesKeepAbsentSurveyAndCanonicalBytes() {
        for (var state : List.of(legacy(), adopted(),
                adopted().medicalSupport(new NativeMedicalSupportReceipt(id(1), id(40), id(41), id(42), 1, 2000), true),
                medical(), medical().localLogistics(delivery(2), true))) {
            var original = NativeGrowthCodec.write(state);
            assertFalse(original.getCompound("evolution").contains("scouting"));
            assertEquals(original, NativeGrowthCodec.write(NativeGrowthCodec.read(original)));
        }
    }

    @Test void genuineSourceAloneAdoptsSchemaFiveAndRetainsOtherOptionalAbsence() {
        var tag = valid(); var continuation = tag.getCompound("evolution");
        assertEquals(5, continuation.getInt("schema"));
        for (String field : List.of("medical_support", "talents", "local_logistics")) assertFalse(continuation.contains(field));
        assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
    }

    @Test void oldMedicalTalentLogisticsAndNewSurveySurviveAllLaterAwardCopies() {
        var original = medical().localLogistics(delivery(2), true);
        var surveyed = original.surveyedGate(receipt(10, 3, 2, 3), true);
        assertEquals(original.evolution().medicalSupport(), surveyed.evolution().medicalSupport());
        assertEquals(original.evolution().talents(), surveyed.evolution().talents());
        assertEquals(original.evolution().localLogistics(), surveyed.evolution().localLogistics());
        var later = surveyed.medicalSupport(new NativeMedicalSupportReceipt(id(1), id(43), id(41), id(42), 4, 2000), true, true)
                .localLogistics(delivery(5), true).awardEvolution(28, 1, 0, 0, true);
        assertEquals(surveyed.evolution().scouting(), later.evolution().scouting());
        var tag = NativeGrowthCodec.write(later); assertEquals(later, NativeGrowthCodec.read(tag));
        assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
    }

    @Test void originalReopenDoesNotMakePausedOrEarlierGatesNewAgain() {
        var paused = adopted().surveyedGate(receipt(10, 1, 0, 2), false);
        var loaded = NativeGrowthCodec.read(NativeGrowthCodec.write(paused));
        var resumed = loaded.surveyedGate(receipt(10, 2, 1, 3), true);
        assertEquals(adopted().evolution().progress(), resumed.evolution().progress());
        var later = resumed.surveyedGate(receipt(11, 3, 2, 3), true);
        var reloaded = NativeGrowthCodec.read(NativeGrowthCodec.write(later));
        assertEquals(later.evolution().progress(), reloaded.surveyedGate(receipt(10, 4, 3, 3), true).evolution().progress());
    }

    @Test void missingUnknownWrongTypesAndRelabeledSchemasPreserveRawInput() {
        var survey = valid().getCompound("evolution").getCompound("scouting");
        for (String key : survey.getAllKeys()) {
            malformed(t -> t.remove(key)); malformed(t -> t.putString(key, "wrong type or value"));
        }
        for (String key : survey.getCompound("latest").getAllKeys()) {
            malformed(t -> t.getCompound("latest").remove(key));
            malformed(t -> t.getCompound("latest").putString(key, "wrong primitive or identity"));
        }
        malformed(t -> t.putInt("future_discovery", 1));
        malformed(t -> t.getCompound("latest").putInt("future_reward", 4));
        for (int version : new int[]{0, 2, Integer.MAX_VALUE}) malformed(t -> t.putInt("schema", version));
        for (int version : new int[]{1, 2, 3, 4, 6, Integer.MAX_VALUE}) {
            var tag = valid(); tag.getCompound("evolution").putInt("schema", version); rejectsUnchanged(tag);
        }
    }

    @Test void identitiesCapacityAndNativeCountryEnvelopeAreStrict() {
        malformed(t -> t.putString("hunter", id(99).toString()));
        malformed(t -> t.getCompound("latest").putString("event", id(99).toString()));
        malformed(t -> t.putString("hunter", id(1).toString().toUpperCase(java.util.Locale.ROOT)));
        malformed(t -> t.putString("hunter", "17510-0-0-0-1"));
        malformed(t -> t.put("gates", new ListTag()));
        malformed(t -> { var list = new ListTag(); list.add(StringTag.valueOf(id(10).toString())); list.add(StringTag.valueOf(id(10).toString())); t.put("gates", list); });
        malformed(t -> { var list = new ListTag(); for (int i = 0; i <= NativeGateSurveys.CAPACITY; i++) list.add(StringTag.valueOf(id(10 + i).toString())); t.put("gates", list); });
        // Keep the event coherent so the country envelope, not just its fingerprint, must reject it.
        for (int country : new int[]{-1, 32, Integer.MAX_VALUE}) {
            var bad = valid(); var tag = bad.getCompound("evolution").getCompound("scouting").getCompound("latest");
            tag.putInt("country", country);
            String input = "huntersgates:" + NativeGateSurveyReceipt.RULE + ":" + id(1) + ":" + id(2) + ":" + id(10)
                    + ":1:0:0:1:1000:1:" + country + ":3";
            tag.putString("event", java.util.UUID.nameUUIDFromBytes(input.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
            rejectsUnchanged(bad);
            assertThrows(IllegalArgumentException.class, () -> new NativeGateSurveyReceipt(id(1), id(2), id(10), 1, 0, 0, 1, 1000, 1, country, 3));
        }
        for (int country : new int[]{0, 31}) {
            var source = new NativeGateSurveyReceipt(id(1), id(2), id(10), 1, 0, 0, 1, 1000, 1, country, 3);
            assertEquals(NativeGateSurveys.first(source), NativeGateSurveyCodec.read(NativeGateSurveyCodec.write(NativeGateSurveys.first(source))));
        }
    }

    @Test void anInternallyConsistentForeignArchiveStillCannotReplaceTheHunter() {
        var source = new NativeGateSurveyReceipt(id(99), id(2), id(10), 1, 0, 0, 1, 1000, 1, 0, 3);
        var bad = valid(); bad.getCompound("evolution").put("scouting", NativeGateSurveyCodec.write(NativeGateSurveys.first(source)));
        rejectsUnchanged(bad);
    }

    private static void malformed(Consumer<CompoundTag> edit) {
        var tag = valid(); edit.accept(tag.getCompound("evolution").getCompound("scouting")); rejectsUnchanged(tag);
    }
    private static void rejectsUnchanged(CompoundTag tag) {
        var original = tag.copy(); assertThrows(IllegalArgumentException.class, () -> NativeGrowthCodec.read(tag));
        assertEquals(original, tag, "Reading must not rewrite or drop the unknown original owner");
    }
}
