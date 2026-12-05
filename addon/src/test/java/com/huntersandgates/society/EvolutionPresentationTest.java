package com.huntersandgates.society;

import com.huntersandgates.society.network.SocietyView.Dossier;
import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import com.huntersandgates.society.network.SocietyView.DisciplineInspection;
import java.math.BigInteger;
import java.util.EnumMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class EvolutionPresentationTest {
    @Test void OwnerInspectionUsesCanonicalLevelWhilePublicRegistrationRemainsSeparate() {
        var state = NativeEvolutionState.migrate(100, 0, 50, 900_000, 1_200_000, 963_000).award(1_000_000_000);
        var inspection = EvolutionPresentation.inspect(state, 2_000_000, true);
        assertEquals(state.progress().level().toString(), inspection.level());
        assertNotEquals("100", inspection.level());
        assertEquals("1.050", inspection.efficiency());
        var publicDossier = new Dossier("X", true, "Region", "ACTIVE", "Registered Hunter", 5, 1, 0);
        assertNull(publicDossier.evolution());
        var ownerDossier = publicDossier.withEvolution(inspection);
        assertEquals("X", ownerDossier.rank());
        assertEquals(publicDossier.raids(), ownerDossier.raids());
        assertNull(publicDossier.evolution(), "Adding owner data cannot mutate the public record");
    }

    @Test void ExtremelyLargeDisplayValuesRemainBoundedWithoutChangingCanonicalNumbers() {
        BigInteger level = BigInteger.TEN.pow(1_000);
        var state = new NativeEvolutionState(new EvolutionProgress(level, BigInteger.ONE, 0),
                1_000, 100, 100, 200, 100);
        var view = EvolutionPresentation.inspect(state, Long.MAX_VALUE, false);
        assertEquals("1.00000e1000", view.level());
        assertTrue(view.xp().length() <= 192 && view.combatStrength().length() <= 192);
        assertEquals(level, state.progress().level());
        assertFalse(view.growthActive());
        assertThrows(IllegalArgumentException.class, () -> new EvolutionInspection("9".repeat(193), "1", "0", "1", "1", "1", true));
    }

    @Test void storedDisciplinesUseTheOriginalEffectiveRatesAndNeverChangeTheirOwner() {
        var state = adopted(1_050, 37); var original = state.talents();
        var view = EvolutionPresentation.inspect(state, 100, true, true);
        var rates = view.disciplines();
        assertNotNull(rates); assertTrue(rates.active()); assertEquals("1.050", view.efficiency());
        assertEquals(original.efficiency(1_050, NativeDisciplineTalents.Discipline.PHYSICAL), rates.physicalPermille());
        assertEquals(original.efficiency(1_050, NativeDisciplineTalents.Discipline.WEAPON_TECHNIQUE), rates.weaponTechniquePermille());
        assertEquals(original.efficiency(1_050, NativeDisciplineTalents.Discipline.ARCANE), rates.arcanePermille());
        assertEquals(original.efficiency(1_050, NativeDisciplineTalents.Discipline.HEALING), rates.healingPermille());
        assertSame(original, state.talents()); assertEquals(BigInteger.ZERO, state.progress().xp());
        assertEquals(view, EvolutionPresentation.inspect(state, 100, true, true));
        var published = new Dossier("E", true, "Country", "ACTIVE", "Hunter", 4, 2, 1);
        var owner = published.withEvolution(view);
        assertNull(published.evolution()); assertEquals(published.rank(), owner.rank());
        assertEquals(published.raids(), owner.raids()); assertEquals(published.discoveries(), owner.discoveries());
    }

    @Test void unavailableTalentsStayAbsentAndBothIndependentGatesControlTheActiveLabel() {
        var absent = NativeEvolutionState.migrate(35, 0, 50, 100, 200, 100);
        assertNull(EvolutionPresentation.inspect(absent, 100, true, true).disciplines());
        assertNull(absent.talents());
        var state = adopted(1_050, 37);
        var active = EvolutionPresentation.inspect(state, 100, true, true).disciplines();
        for (boolean[] gates : new boolean[][]{{false, false}, {false, true}, {true, false}}) {
            var paused = EvolutionPresentation.inspect(state, 100, gates[0], gates[1]).disciplines();
            assertEquals(new DisciplineInspection(active.physicalPermille(), active.weaponTechniquePermille(),
                    active.arcanePermille(), active.healingPermille(), false), paused);
        }
        assertFalse(EvolutionPresentation.inspect(state, 100, true).disciplines().active(),
                "The old projection overload cannot assume the independent talent policy is enabled");
    }

    @Test void extremeEarnedEfficiencyUsesTheOriginalBoundedProjectionWithoutOverflowOrActivityCounts() {
        var state = adopted(10_000, Long.MAX_VALUE);
        var view = EvolutionPresentation.inspect(state, 100, true, true);
        assertEquals(new DisciplineInspection(10_000, 10_000, 10_000, 10_000, true), view.disciplines());
        assertEquals(Long.MAX_VALUE, state.talents().disciplines().get(NativeDisciplineTalents.Discipline.HEALING).earnedPermille());
        assertEquals(10_000, state.efficiencyPermille());
    }

    @Test void typedRatesRejectOutOfRangeValuesAndImpossibleActiveStateWhileKeepingTheOldConstructor() {
        for (int bad : new int[]{0, -1, 10_001, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> new DisciplineInspection(bad, 1, 1, 1, false));
            assertThrows(IllegalArgumentException.class, () -> new DisciplineInspection(1, bad, 1, 1, false));
            assertThrows(IllegalArgumentException.class, () -> new DisciplineInspection(1, 1, bad, 1, false));
            assertThrows(IllegalArgumentException.class, () -> new DisciplineInspection(1, 1, 1, bad, false));
        }
        assertThrows(IllegalArgumentException.class, () -> new EvolutionInspection("1", "0 / 1", "0", "1.000", "1", "1", false,
                new DisciplineInspection(1, 10_000, 1, 10_000, true)));
        assertNull(new EvolutionInspection("1", "0 / 1", "0", "1.000", "1", "1", true).disciplines());
    }

    private static NativeEvolutionState adopted(int base, long earned) {
        UUID id = new UUID(71, 2); var original = NativeDisciplineTalents.enroll(id);
        var disciplines = new EnumMap<NativeDisciplineTalents.Discipline, NativeDisciplineTalents.Aptitude>(NativeDisciplineTalents.Discipline.class);
        original.disciplines().forEach((key, value) -> disciplines.put(key, new NativeDisciplineTalents.Aptitude(value.initialPermille(), earned)));
        return new NativeEvolutionState(new EvolutionProgress(BigInteger.valueOf(35), BigInteger.ZERO, 0), base, 35, 100, 200, 100,
                null, new NativeDisciplineTalents(id, disciplines, null));
    }
}
