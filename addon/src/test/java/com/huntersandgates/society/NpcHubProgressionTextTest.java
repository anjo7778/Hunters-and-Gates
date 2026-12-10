package com.huntersandgates.society;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NpcHubProgressionTextTest {
    @Test void ordinaryExperienceAndProfessionalWorkUseCompactPublicWords() {
        assertEquals("Nov.", NpcHubProgressionText.shortLabel("Novice Fighter"));
        assertEquals("Vet.", NpcHubProgressionText.shortLabel("Veteran Assassin"));
        assertEquals("Exp.", NpcHubProgressionText.shortLabel("Experienced Mage"));
        assertEquals("Master", NpcHubProgressionText.shortLabel("Master Blacksmith"));
        assertEquals("Appr.", NpcHubProgressionText.shortLabel("Apprentice Miner"));
        assertEquals("M1001", NpcHubProgressionText.shortLabel("Monarch Lv. 1001"));
        assertEquals("M" + Long.MAX_VALUE, NpcHubProgressionText.shortLabel("Monarch Lv. " + Long.MAX_VALUE));
    }

    @Test void invalidOrPrivateMetadataCannotReplaceNativePresentation() {
        for (String value : new String[]{"", "Level 42", "potentialCeiling X", "Monarch Lv. 0",
                "Monarch Lv. -2", "Monarch Lv. 01", "Monarch Lv. 1x", "Veteran\nFighter", "Veteran §kFighter",
                "Novice " + "x".repeat(96)}) assertEquals("", NpcHubProgressionText.shortLabel(value));
        assertEquals("", NpcHubProgressionText.shortLabel(null));
    }

    @Test void compactDossierReplacementPreservesEveryOtherNativeFieldAndGuildLevelText() {
        String original = "Lv.42 • Power 2.5K • Potential 70% • 10W/2L";
        assertEquals("Veteran Fighter • Power 2.5K • Potential 70% • 10W/2L",
                NpcHubProgressionText.dossierSummary(original, 42, "Veteran Fighter"));
        assertEquals(original, NpcHubProgressionText.dossierSummary(original, 42, ""));
        assertEquals(original, NpcHubProgressionText.dossierSummary(original, 41, "Veteran Fighter"));
        String guild = "Master: Alice • Rank #3 • Lv.42 • 10 clears";
        assertEquals(guild, NpcHubProgressionText.dossierSummary(guild, 42, "Veteran Fighter"));
    }
}
