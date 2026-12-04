package com.huntersandgates.society;

import com.huntersandgates.society.network.SocietyView.Dossier;
import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import java.math.BigInteger;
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
}
