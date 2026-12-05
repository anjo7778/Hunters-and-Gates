package com.huntersandgates.society;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeDisciplineCodecTest {
    private static NativeGrowthState adopted() {
        var receipt = NativeDisciplineTalentsTest.lesson(3, 1, NativeDisciplineTalents.Discipline.ARCANE);
        return NativeDisciplineTalentsTest.actor().awardEvolution(40, 1, 0, 0, true, receipt, true)
                .completedLesson(receipt, true).medicalSupport(NativeDisciplineTalentsTest.medical(4, 2_000), true, true);
    }
    private static CompoundTag talents(CompoundTag root) { return root.getCompound("evolution").getCompound("talents"); }
    private static CompoundTag lesson(CompoundTag root) { return talents(root).getCompound("last_lesson"); }
    private static void rejected(Consumer<CompoundTag> mutation) {
        var bad = NativeGrowthCodec.write(adopted()); mutation.accept(bad); var original = bad.copy();
        assertThrows(RuntimeException.class, () -> NativeGrowthCodec.read(bad));
        assertEquals(original, bad, "Decoding never rewrites malformed original evidence");
    }

    @Test void legacyAndMedicalOnlySavesRemainExactlyUnadopted() {
        for (var actor : List.of(NativeDisciplineTalentsTest.actor(),
                NativeDisciplineTalentsTest.actor().medicalSupport(NativeDisciplineTalentsTest.medical(1, 2_000), true))) {
            var tag = NativeGrowthCodec.write(actor);
            assertTrue(tag.getCompound("evolution").getInt("schema") < 3);
            assertFalse(tag.getCompound("evolution").contains("talents"));
            var loaded = NativeGrowthCodec.read(tag);
            assertNull(loaded.evolution().talents()); assertEquals(actor, loaded);
            assertEquals(tag, NativeGrowthCodec.write(loaded));
        }
    }

    @Test void adoptedRoundTripRetainsOriginalNativeXpScalarAndBothSourceReceipts() {
        var actor = adopted(); var tag = NativeGrowthCodec.write(actor);
        assertEquals(2, tag.getInt("schema")); assertEquals(3, tag.getCompound("evolution").getInt("schema"));
        assertEquals(1, talents(tag).getInt("schema"));
        assertEquals(actor, NativeGrowthCodec.read(tag));
        assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
        assertEquals(950, tag.getCompound("evolution").getInt("efficiency_permille"));
    }

    @Test void supportedTalentSchemaCanRetainAnAbsentMedicalReceipt() {
        var receipt = NativeDisciplineTalentsTest.lesson(1, 1, NativeDisciplineTalents.Discipline.PHYSICAL);
        var actor = NativeDisciplineTalentsTest.actor().awardEvolution(40, 1, 0, 0, true, receipt, true).completedLesson(receipt, true);
        var tag = NativeGrowthCodec.write(actor);
        assertFalse(tag.getCompound("evolution").contains("medical_support"));
        assertEquals(actor, NativeGrowthCodec.read(tag));
    }

    @Test void unknownSchemaRulesAndFieldsAreNeverSilentlyDowngraded() {
        rejected(root -> talents(root).putInt("schema", 2));
        rejected(root -> talents(root).putString("rule", "future-discipline-rules"));
        rejected(root -> talents(root).putBoolean("future_talent", true));
        rejected(root -> root.getCompound("evolution").putInt("schema", 2));
        rejected(root -> root.getCompound("evolution").putInt("schema", 4));
        rejected(root -> root.getCompound("evolution").remove("talents"));
        rejected(root -> root.getCompound("evolution").putBoolean("future_capacity", true));
        rejected(root -> root.putLong("future_growth", 1));
        rejected(root -> root.getCompound("curve").putBoolean("future_curve", true));
    }

    @Test void wrongIdentityMissingDisciplineAndOrdinalSubstitutionCannotReroll() {
        rejected(root -> talents(root).putString("hunter", UUID.randomUUID().toString()));
        rejected(root -> talents(root).putString("hunter", NativeDisciplineTalentsTest.HUNTER.toString().toUpperCase(java.util.Locale.ROOT)));
        rejected(root -> talents(root).getCompound("disciplines").remove("HEALING"));
        rejected(root -> talents(root).getCompound("disciplines").put("SUMMONING", new CompoundTag()));
        rejected(root -> lesson(root).putInt("discipline", 2));
        rejected(root -> lesson(root).putString("discipline", "FUTURE"));
    }

    @Test void initialValuesEarnedPrecisionAndStrictTypesAreValidated() {
        rejected(root -> talents(root).getCompound("disciplines").getCompound("ARCANE").putInt("initial_permille", 951));
        rejected(root -> talents(root).getCompound("disciplines").getCompound("HEALING").putLong("earned_permille", -1));
        rejected(root -> talents(root).getCompound("disciplines").getCompound("HEALING").putInt("earned_permille", 1));
        rejected(root -> talents(root).getCompound("disciplines").getCompound("HEALING").putBoolean("future_mastery", true));
        rejected(root -> talents(root).getCompound("disciplines").getCompound("PHYSICAL").remove("initial_permille"));
    }

    @Test void sourceCheckpointCannotClaimForeignFutureOrUnversionedWork() {
        rejected(root -> lesson(root).putString("hunter", UUID.randomUUID().toString()));
        rejected(root -> lesson(root).putString("event", UUID.randomUUID().toString()));
        rejected(root -> lesson(root).putString("rule", "label-only-report"));
        rejected(root -> lesson(root).putLong("cycle", -1));
        rejected(root -> lesson(root).putInt("training_sessions", 1));
        rejected(root -> lesson(root).remove("raw_xp"));
        rejected(root -> lesson(root).putLong("tuition", 0));
        rejected(root -> lesson(root).putBoolean("future_receipt", true));
        rejected(root -> {
            var old = adopted().evolution().talents().lastLesson();
            var future = new NativePaidLessonReceipt(old.hunter(), old.teacher(), old.discipline(), old.cycle(), 99, old.tuition(), old.rawXp());
            lesson(root).putLong("training_sessions", 99); lesson(root).putString("event", future.event().toString());
        });
    }
}
