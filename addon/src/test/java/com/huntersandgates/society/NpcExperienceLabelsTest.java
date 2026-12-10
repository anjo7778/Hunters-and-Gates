package com.huntersandgates.society;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcExperienceLabelsTest {
    @Test void combatExperienceUsesTheHuntersOwnEarnedRecordWithoutAVisibleLevel() {
        assertEquals("Novice", NpcExperienceLabels.hunter(1, 0, 0, 0));
        assertEquals("Trained", NpcExperienceLabels.hunter(10, 0, 0, 0));
        assertEquals("Experienced", NpcExperienceLabels.hunter(100, 0, 0, 0));
        assertEquals("Veteran", NpcExperienceLabels.hunter(10, 0, 20, 10));
        assertEquals("Hunter", NpcExperienceLabels.hunter(1, 0, 0, 1));
    }

    @Test void professionalProficiencyNeedsWorkAndReputationWithoutCombatInput() {
        assertEquals("Apprentice", NpcExperienceLabels.profession(0, 0));
        assertEquals("Practiced", NpcExperienceLabels.profession(1, 1));
        assertEquals("Practiced", NpcExperienceLabels.profession(100, 0));
        assertEquals("Practiced", NpcExperienceLabels.profession(0, 1_000));
        assertEquals("Skilled", NpcExperienceLabels.profession(25, 10));
        assertEquals("Expert", NpcExperienceLabels.profession(50, 25));
        assertEquals("Master", NpcExperienceLabels.profession(75, 50));
    }
}
