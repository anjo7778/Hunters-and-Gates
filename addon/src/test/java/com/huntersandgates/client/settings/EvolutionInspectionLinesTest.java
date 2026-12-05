package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyView.DisciplineInspection;
import com.huntersandgates.society.network.SocietyView.EvolutionInspection;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EvolutionInspectionLinesTest {
    @Test void fourBoundedRatesAppearUnderTheFrozenBaseWithExplicitSourceScope() {
        var view = new EvolutionInspection("35", "0 / 100", "0", "1.050", "100", "100", true,
                new DisciplineInspection(1, 1_207, 2_000, 10_000, true));
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            var lines = EvolutionInspectionLines.of(view);
            assertEquals(12, lines.size()); assertEquals("Frozen base learning rate: ×1.050", lines.get(2));
            assertEquals("Discipline learning: active for eligible lessons and medical work.", lines.get(3));
            assertEquals(List.of("Physical: ×0.001", "Weapon / technique: ×1.207", "Arcane: ×2.000", "Healing: ×10.000"), lines.subList(4, 8));
            assertTrue(lines.get(8).contains("include the frozen base"));
            assertThrows(UnsupportedOperationException.class, () -> lines.add("Unbounded data"));
        } finally { Locale.setDefault(previous); }
    }

    @Test void pausedRatesAreExplicitlyStoredAndAbsentTalentsHaveNoInventedRows() {
        var paused = new EvolutionInspection("35", "0 / 100", "0", "1.050", "100", "100", true,
                new DisciplineInspection(1_050, 1_050, 1_050, 1_050, false));
        assertEquals("Discipline learning paused · stored rates, currently not applied.", EvolutionInspectionLines.of(paused).get(3));
        var old = new EvolutionInspection("35", "0 / 100", "0", "1.050", "100", "100", false);
        var lines = EvolutionInspectionLines.of(old);
        assertEquals(6, lines.size()); assertTrue(lines.stream().noneMatch(line -> line.startsWith("Discipline") || line.startsWith("Healing:")));
    }
}
