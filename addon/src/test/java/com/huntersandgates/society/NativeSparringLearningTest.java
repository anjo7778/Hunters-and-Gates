package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.EnumMap;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic source settlement and compatibility controls; no gameplay outcome is inferred from these values. */
final class NativeSparringLearningTest {
    private static final NativeDisciplineTalents.Discipline ARCANE = NativeDisciplineTalents.Discipline.ARCANE;
    private static NativeGrowthState actor() {
        return NativeGrowthState.enroll(NativeSparringReceiptTest.HUNTER, NpcGrowthProfile.HumanRank.E,
                100, 200, 100, 0, 0, 0, 0).enableEvolution(35, 123, 150, 0, 0, 0);
    }
    private static long earned(NativeGrowthState state) { return state.evolution().talents().disciplines().get(ARCANE).earnedPermille(); }

    @Test void terminalPracticeChangesOnlyFutureArcaneEfficiencyAndItsReceipt() {
        var original = actor(); var source = NativeSparringReceiptTest.receipt(10, 100);
        var after = original.completedSparring(source, true);
        assertEquals(1, earned(after)); assertEquals(source, after.evolution().talents().lastSparring());
        assertNull(after.evolution().talents().lastLesson());
        assertEquals(original.evolution().progress(), after.evolution().progress());
        assertEquals(original.growth(), after.growth()); assertEquals(original.curve(), after.curve());
        assertEquals(original.sequence(), after.sequence()); assertEquals(original.trainingSessions(), after.trainingSessions());
        assertEquals(original.raids(), after.raids()); assertEquals(original.wins(), after.wins());
        assertEquals(original.evolution().efficiencyPermille(), after.evolution().efficiencyPermille());
        for (var discipline : NativeDisciplineTalents.Discipline.values()) if (discipline != ARCANE)
            assertEquals(0, after.evolution().talents().disciplines().get(discipline).earnedPermille());
    }

    @Test void laterOriginalLessonUsesImprovementOnceIncludingItsFractionalXp() {
        var before = actor(); var practiced = before.completedSparring(NativeSparringReceiptTest.receipt(10, 100), true);
        var initial = NativeDisciplineTalents.enroll(before.hunterId());
        int oldEfficiency = initial.efficiency(before.evolution().efficiencyPermille(), ARCANE);
        int improved = practiced.evolution().talents().efficiency(before.evolution().efficiencyPermille(), ARCANE);
        assertTrue(improved > oldEfficiency);
        var lesson = new NativePaidLessonReceipt(before.hunterId(), NativeSparringReceiptTest.OPPONENT, ARCANE, 11, 1, 45, 40);
        var result = practiced.awardEvolution(40, 1, 0, 0, true, lesson, true);
        assertEquals(practiced.evolution().progress().award(40, improved), result.evolution().progress());
        var withoutPractice = before.evolution().progress().award(40, oldEfficiency);
        var expectedMilli = BigInteger.valueOf(40L * (improved - oldEfficiency));
        var actualMilli = result.evolution().progress().xp().subtract(withoutPractice.xp()).multiply(BigInteger.valueOf(1000))
                .add(BigInteger.valueOf(result.evolution().progress().fractionalXp() - withoutPractice.fractionalXp()));
        assertEquals(expectedMilli, actualMilli);
        var completed = result.completedLesson(lesson, true);
        assertEquals(result.evolution().progress(), completed.evolution().progress()); assertEquals(2, earned(completed));
        assertEquals(practiced.evolution().talents().lastSparring(), completed.evolution().talents().lastSparring());
    }

    @Test void sameCycleDifferentMatchAndExactReplayCannotMultiplyPractice() {
        var source = NativeSparringReceiptTest.receipt(10, 100); var after = actor().completedSparring(source, true);
        assertSame(after, after.completedSparring(source, true));
        var next = new NativeSparringReceiptTest.Sample(10, 300); next.match = new java.util.UUID(8, 99);
        assertSame(after, after.completedSparring(next.build(), true));
        assertSame(after, after.completedSparring(NativeSparringReceiptTest.receipt(9, 300), true));
    }

    @Test void aLaterCycleStillCannotReplayAnOverlappingOrIdenticalMatch() {
        var source = NativeSparringReceiptTest.receipt(10, 100); var after = actor().completedSparring(source, true);
        assertSame(after, after.completedSparring(NativeSparringReceiptTest.receipt(11, 150), true));
        var copiedMatch = new NativeSparringReceiptTest.Sample(11, 300); copiedMatch.match = source.match();
        assertSame(after, after.completedSparring(copiedMatch.build(), true));
        assertEquals(2, earned(after.completedSparring(NativeSparringReceiptTest.receipt(11, 300), true)));
    }

    @Test void pausedCompletionIsConsumedBeforeReenableOrDiskRoundTrip() {
        var source = NativeSparringReceiptTest.receipt(10, 100); var paused = actor().completedSparring(source, false);
        assertEquals(0, earned(paused)); assertEquals(source, paused.evolution().talents().lastSparring());
        var restored = NativeGrowthCodec.read(NativeGrowthCodec.write(paused));
        assertEquals(paused, restored); assertSame(restored, restored.completedSparring(source, true));
        assertEquals(1, earned(restored.completedSparring(NativeSparringReceiptTest.receipt(11, 300), true)));
    }

    @Test void originalUnadoptedGrowthNeverAcquiresAContinuationFromSparring() {
        var legacy = NativeGrowthState.enroll(NativeSparringReceiptTest.HUNTER, NpcGrowthProfile.HumanRank.E,
                100, 200, 100, 0, 0, 0, 0);
        assertSame(legacy, legacy.completedSparring(NativeSparringReceiptTest.receipt(10, 100), true));
        assertNull(legacy.evolution());
    }

    @Test void originalTalentSchemaOneRemainsExactWhenNoNewSourceExists() {
        var talents = NativeDisciplineTalents.enroll(NativeSparringReceiptTest.HUNTER);
        var before = NativeDisciplineCodec.write(talents);
        assertEquals(1, before.getInt("schema")); assertFalse(before.contains("last_sparring"));
        var restored = NativeDisciplineCodec.read(before);
        assertEquals(talents, restored); assertEquals(before, NativeDisciplineCodec.write(restored));
        assertNull(restored.lastSparring());
    }

    @Test void newNestedSchemaPreservesTheExistingEnclosingGrowthSchemaAndAllOlderEvidence() {
        var source = NativeSparringReceiptTest.receipt(10, 100); var actor = actor().completedSparring(source, true);
        var tag = NativeGrowthCodec.write(actor); var evolution = tag.getCompound("evolution");
        assertEquals(2, tag.getInt("schema")); assertEquals(3, evolution.getInt("schema"));
        assertEquals(2, evolution.getCompound("talents").getInt("schema"));
        assertEquals(actor, NativeGrowthCodec.read(tag)); assertEquals(tag, NativeGrowthCodec.write(NativeGrowthCodec.read(tag)));
        var medical = new NativeMedicalSupportReceipt(actor.hunterId(), new java.util.UUID(99, 1), new java.util.UUID(99, 2), new java.util.UUID(99, 3), 11, 2000);
        var later = actor.medicalSupport(medical, true, true);
        assertEquals(source, later.evolution().talents().lastSparring()); assertEquals(1, earned(later));
    }

    @Test void unknownFutureOrDowngradedReceiptCannotBeSilentlyDiscarded() {
        var current = NativeDisciplineCodec.write(actor().completedSparring(NativeSparringReceiptTest.receipt(10, 100), true).evolution().talents());
        var future = current.copy(); future.putInt("schema", 3);
        assertThrows(IllegalArgumentException.class, () -> NativeDisciplineCodec.read(future));
        var downgraded = current.copy(); downgraded.putInt("schema", 1);
        assertThrows(IllegalArgumentException.class, () -> NativeDisciplineCodec.read(downgraded));
        var missing = current.copy(); missing.remove("last_sparring");
        assertThrows(IllegalArgumentException.class, () -> NativeDisciplineCodec.read(missing));
        var malformed = current.copy(); malformed.putString("last_sparring", "not a source");
        assertThrows(IllegalArgumentException.class, () -> NativeDisciplineCodec.read(malformed));
        assertTrue(current.contains("last_sparring", Tag.TAG_COMPOUND));
    }

    @Test void existingLongAndNativeEfficiencyLimitsPreserveEarnedValueAndConsumeNewSource() {
        var initial = NativeDisciplineTalents.enroll(NativeSparringReceiptTest.HUNTER);
        var values = new EnumMap<NativeDisciplineTalents.Discipline, NativeDisciplineTalents.Aptitude>(initial.disciplines());
        values.put(ARCANE, new NativeDisciplineTalents.Aptitude(values.get(ARCANE).initialPermille(), Long.MAX_VALUE));
        var saturated = new NativeDisciplineTalents(initial.hunter(), values, null);
        var receipt = NativeSparringReceiptTest.receipt(10, 100); var after = saturated.completedSparring(receipt, true);
        assertEquals(Long.MAX_VALUE, after.disciplines().get(ARCANE).earnedPermille());
        assertEquals(10_000, after.efficiency(1250, ARCANE)); assertEquals(receipt, after.lastSparring());
        assertEquals(saturated.disciplines(), after.disciplines());
    }

    @Test void foreignSourceCannotEnterThisOriginalHunterOwner() {
        var source = new NativeSparringReceiptTest.Sample(10, 100); source.hunter = new java.util.UUID(99, 1);
        source.winner = source.hunter;
        assertThrows(IllegalArgumentException.class, () -> actor().completedSparring(source.build(), true));
        assertThrows(IllegalArgumentException.class, () -> new NativeDisciplineTalents(NativeSparringReceiptTest.HUNTER,
                NativeDisciplineTalents.enroll(NativeSparringReceiptTest.HUNTER).disciplines(), null, source.build()));
    }
}
