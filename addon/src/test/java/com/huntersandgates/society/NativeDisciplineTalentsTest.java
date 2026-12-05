package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.EnumMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NativeDisciplineTalentsTest {
    static final UUID HUNTER = UUID.fromString("26afc6f3-e827-42af-b8c2-30d5734a8961");
    static final UUID TEACHER = UUID.fromString("ef7c9b35-360b-4dcf-a857-0b93fe7c8102");
    static NativeGrowthState actor() {
        return NativeGrowthState.enroll(HUNTER, NpcGrowthProfile.HumanRank.E, 100, 200, 25, 0, 0, 0, 0)
                .enableEvolution(35, 123, 150, 0, 0, 0);
    }
    static NativePaidLessonReceipt lesson(long cycle, long training, NativeDisciplineTalents.Discipline discipline) {
        return new NativePaidLessonReceipt(HUNTER, TEACHER, discipline, cycle, training, 45, 40);
    }
    static NativeMedicalSupportReceipt medical(long cycle, int health) {
        return new NativeMedicalSupportReceipt(HUNTER, new UUID(10, cycle), new UUID(20, 1), new UUID(30, 1), cycle, health);
    }
    static long earned(NativeGrowthState state, NativeDisciplineTalents.Discipline discipline) {
        return state.evolution().talents().disciplines().get(discipline).earnedPermille();
    }

    @Test void fourPrivateDisciplinesRemainStableAndIndependentOfLegacyRankOrAptitude() {
        var talents = NativeDisciplineTalents.enroll(HUNTER);
        assertEquals(talents, NativeDisciplineTalents.enroll(HUNTER));
        assertEquals(4, talents.disciplines().size());
        assertTrue(talents.disciplines().values().stream().map(NativeDisciplineTalents.Aptitude::initialPermille).distinct().count() > 1);
        assertThrows(UnsupportedOperationException.class, () -> talents.disciplines().clear());
        var exceptional = NativeGrowthState.enroll(HUNTER, NpcGrowthProfile.HumanRank.X, 900_000, 1_000_000, 100, 0, 0, 0, 0)
                .enableEvolution(100, 0, 950_000, 0, 0, 0);
        var receipt = lesson(1, 1, NativeDisciplineTalents.Discipline.ARCANE);
        assertEquals(actor().awardEvolution(40, 1, 0, 0, true, receipt, true).evolution().talents(),
                exceptional.awardEvolution(40, 1, 0, 0, true, receipt, true).evolution().talents());
    }

    @Test void paidCompletionUsesPriorEfficiencyAndNeverAwardsASecondXpPayment() {
        var original = actor(); var discipline = NativeDisciplineTalents.Discipline.ARCANE;
        var first = lesson(1, 1, discipline);
        var initial = NativeDisciplineTalents.enroll(HUNTER);
        var awarded = original.awardEvolution(40, 1, 0, 0, true, first, true);
        assertEquals(original.evolution().progress().award(40, initial.efficiency(950, discipline)), awarded.evolution().progress());
        assertEquals(0, earned(awarded, discipline));
        var completed = awarded.completedLesson(first, true);
        assertEquals(1, earned(completed, discipline));
        assertEquals(awarded.evolution().progress(), completed.evolution().progress());
        assertEquals(original.growth(), completed.growth());
        assertEquals(original.curve(), completed.curve());
        assertEquals(original.nativeMasteryPotential(), completed.nativeMasteryPotential());
        assertEquals(original.evolution().efficiencyPermille(), completed.evolution().efficiencyPermille());
        var second = lesson(2, 2, discipline);
        var next = completed.awardEvolution(40, 2, 0, 0, true, second, true);
        assertEquals(completed.evolution().progress().award(40, completed.evolution().talents().efficiency(950, discipline)), next.evolution().progress());
        assertEquals(1, earned(next, discipline));
        assertEquals(2, earned(next.completedLesson(second, true), discipline));
    }

    @Test void disabledSourcesConsumeCheckpointsWithoutBankingAnImprovement() {
        var first = lesson(1, 1, NativeDisciplineTalents.Discipline.PHYSICAL);
        var before = actor().awardEvolution(40, 1, 0, 0, true, first, true).completedLesson(first, true);
        var disabled = lesson(2, 2, first.discipline());
        var after = before.awardEvolution(40, 2, 0, 0, true, disabled, false).completedLesson(disabled, false);
        assertEquals(before.evolution().progress().award(40, 950), after.evolution().progress());
        assertEquals(1, earned(after, first.discipline()));
        assertEquals(disabled, after.evolution().talents().lastLesson());
        assertEquals(after, after.awardEvolution(40, 2, 0, 0, true, disabled, true).completedLesson(disabled, true));
        assertEquals(after, after.completedLesson(first, true));
        var growthOff = lesson(3, 3, first.discipline());
        var frozen = after.awardEvolution(40, 3, 0, 0, false, growthOff, true).completedLesson(growthOff, false);
        assertEquals(after.evolution().progress(), frozen.evolution().progress());
        assertEquals(1, earned(frozen, first.discipline()));
        assertEquals(3, frozen.trainingSessions());
    }

    @Test void enablingAfterDisabledWorkAdoptsOnlyForTheNextNewSource() {
        var disabled = lesson(1, 1, NativeDisciplineTalents.Discipline.WEAPON_TECHNIQUE);
        var untouched = actor().awardEvolution(40, 1, 0, 0, true, disabled, false).completedLesson(disabled, false);
        assertNull(untouched.evolution().talents());
        assertEquals(untouched, untouched.awardEvolution(40, 1, 0, 0, true, disabled, true).completedLesson(disabled, true));
        var next = lesson(2, 2, disabled.discipline());
        var adopted = untouched.awardEvolution(40, 2, 0, 0, true, next, true).completedLesson(next, true);
        assertEquals(1, earned(adopted, next.discipline()));
        assertEquals(next, adopted.evolution().talents().lastLesson());
    }

    @Test void authenticatedMedicalWorkAppliesOldHealingTalentThenImprovesOnlyHealing() {
        var original = actor(); var receipt = medical(2, 2_000);
        var initial = NativeDisciplineTalents.enroll(HUNTER);
        var result = original.medicalSupport(receipt, true, true);
        assertEquals(original.evolution().progress().award(7, initial.efficiency(950, NativeDisciplineTalents.Discipline.HEALING)), result.evolution().progress());
        assertEquals(1, earned(result, NativeDisciplineTalents.Discipline.HEALING));
        assertEquals(0, earned(result, NativeDisciplineTalents.Discipline.ARCANE));
        assertEquals(original.trainingSessions(), result.trainingSessions());
        assertEquals(result, result.medicalSupport(receipt, true, true));
        var disabled = result.medicalSupport(medical(3, 2_000), true, false);
        assertEquals(result.evolution().progress().award(7, 950), disabled.evolution().progress());
        assertEquals(1, earned(disabled, NativeDisciplineTalents.Discipline.HEALING));
        assertEquals(disabled, disabled.medicalSupport(medical(3, 2_000), true, true));
        var subsequent = disabled.medicalSupport(medical(4, 2_000), true, true);
        assertEquals(disabled.evolution().progress().award(7, disabled.evolution().talents().efficiency(950, NativeDisciplineTalents.Discipline.HEALING)), subsequent.evolution().progress());
        assertEquals(2, earned(subsequent, NativeDisciplineTalents.Discipline.HEALING));
    }

    @Test void SubthresholdAndDisabledMedicalWorkRemainConsumedWithoutImprovement() {
        var partial = actor().medicalSupport(medical(1, 500), true, true);
        assertEquals(0, earned(partial, NativeDisciplineTalents.Discipline.HEALING));
        assertEquals(1, partial.evolution().medicalSupport().rawXp());
        var frozen = partial.medicalSupport(medical(2, 2_000), false, true);
        assertEquals(partial.evolution().progress(), frozen.evolution().progress());
        assertEquals(0, earned(frozen, NativeDisciplineTalents.Discipline.HEALING));
        assertEquals(frozen, frozen.medicalSupport(medical(2, 2_000), true, true));
    }

    @Test void ordinaryRaidsAndExistingSystemQuestKeepTheFrozenLegacyEfficiency() {
        var initial = actor().medicalSupport(medical(1, 2_000), true, true);
        var raid = initial.awardEvolution(50, 0, 1, 1, true);
        assertEquals(initial.evolution().progress().award(50, 950), raid.evolution().progress());
        var quest = raid.completedSystemQuest();
        assertEquals(raid.evolution().progress().award(NativeNpcSystemState.QUEST_RAW_XP, 950), quest.evolution().progress());
        assertEquals(raid.evolution().talents(), quest.evolution().talents());
        assertEquals(raid.evolution().medicalSupport(), quest.evolution().medicalSupport());
        assertEquals(raid.trainingSessions(), quest.trainingSessions());
        assertEquals(raid.raids(), quest.raids());
    }

    @Test void aCounterBacklogCannotBeRelabelledAsOneDisciplineLesson() {
        var receipt = lesson(5, 5, NativeDisciplineTalents.Discipline.ARCANE);
        var result = actor().awardEvolution(40, 5, 0, 0, true, receipt, true);
        assertEquals(actor().evolution().progress().award(40, 950), result.evolution().progress());
        assertNull(result.evolution().talents());
        assertEquals(result, result.completedLesson(receipt, true));
    }

    @Test void nativePrecisionAndUnboundedCanonicalLevelsSurviveTalentLearning() {
        var original = actor(); var level = BigInteger.ONE.shiftLeft(70);
        var progress = new EvolutionProgress(level, EvolutionProgress.nextLevelCost(level).subtract(BigInteger.ONE), 999);
        var e = original.evolution();
        var continuation = new NativeEvolutionState(progress, e.efficiencyPermille(), e.initialNativeLevel(), e.initialAwakeningPower(),
                e.initialPowerCeiling(), e.initialCombatPower());
        var high = new NativeGrowthState(HUNTER, original.growth(), original.curve(), original.baseAwakeningPower(), original.basePowerCeiling(),
                original.nativeMasteryPotential(), 0, 0, 0, 0, 0, continuation);
        var receipt = lesson(1, 1, NativeDisciplineTalents.Discipline.PHYSICAL);
        var result = high.awardEvolution(40, 1, 0, 0, true, receipt, true).completedLesson(receipt, true);
        assertEquals(level.add(BigInteger.ONE), result.evolution().progress().level());
        assertEquals(100, result.evolution().progress().nativeLevelCarrier());
        assertEquals(0, result.evolution().progress().nativeXpCarrier());
        assertEquals(progress.award(40, NativeDisciplineTalents.enroll(HUNTER).efficiency(950, receipt.discipline())), result.evolution().progress());
    }

    @Test void numericEfficiencyProjectionNeverErasesEarnedValuesOrStopsCheckpointConsumption() {
        var initial = NativeDisciplineTalents.enroll(HUNTER);
        var values = new EnumMap<NativeDisciplineTalents.Discipline, NativeDisciplineTalents.Aptitude>(initial.disciplines());
        var discipline = NativeDisciplineTalents.Discipline.HEALING;
        values.put(discipline, new NativeDisciplineTalents.Aptitude(values.get(discipline).initialPermille(), Long.MAX_VALUE));
        var saturated = new NativeDisciplineTalents(HUNTER, values, null);
        assertEquals(10_000, saturated.efficiency(950, discipline));
        var receipt = lesson(1, 1, discipline);
        var next = saturated.completedLesson(receipt, true);
        assertEquals(Long.MAX_VALUE, next.disciplines().get(discipline).earnedPermille());
        assertEquals(receipt, next.lastLesson());
    }

    @Test void foreignAndMalformedNativeSourceRecordsAreRejected() {
        var talents = NativeDisciplineTalents.enroll(HUNTER);
        assertThrows(IllegalArgumentException.class, () -> new NativeDisciplineTalents(TEACHER, talents.disciplines(), null));
        assertThrows(IllegalArgumentException.class, () -> new NativeDisciplineTalents.Aptitude(850, -1));
        assertThrows(IllegalArgumentException.class, () -> new NativePaidLessonReceipt(HUNTER, HUNTER, NativeDisciplineTalents.Discipline.ARCANE, 1, 1, 45, 40));
        var foreign = new NativePaidLessonReceipt(TEACHER, HUNTER, NativeDisciplineTalents.Discipline.ARCANE, 1, 1, 45, 40);
        assertThrows(IllegalArgumentException.class, () -> actor().awardEvolution(40, 1, 0, 0, true, foreign, true));
        assertThrows(IllegalArgumentException.class, () -> talents.completedLesson(foreign, true));
    }
}
