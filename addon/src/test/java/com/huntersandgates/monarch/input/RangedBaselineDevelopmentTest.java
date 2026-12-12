package com.huntersandgates.monarch.input;

import com.huntersandgates.families.sans.ranged.RangedBaselineDevelopment;
import com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits;
import com.huntersandgates.policy.PowerMastery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RangedBaselineDevelopmentTest {
    @Test void legacyMasteryNeverGrantsNewAuthorityOrTrialCertificates(){
        for(var mastery:PowerMastery.values())assertTrue(RangedBaselineDevelopment.fromMastery(mastery).ordinal()
                <RangedDevelopmentLimits.PARTIAL_AUTHORITY.ordinal());
        for(var mastery:PowerMastery.values())assertEquals("Soul Mage",RangedBaselineDevelopment.fromMastery(mastery).title());
        assertEquals(RangedDevelopmentLimits.MONARCH,RangedBaselineDevelopment.fromMastery(PowerMastery.TRANSCENDENT));
        assertEquals(RangedDevelopmentLimits.MASTER,RangedBaselineDevelopment.fromMastery(PowerMastery.EXPERT));
    }
    @Test void inheritedTitlesFollowTheSeparateReturnedDevelopmentStages(){
        assertEquals("Monarch of Judgment",RangedDevelopmentLimits.PARTIAL_AUTHORITY.title());
        assertEquals("Monarch of Judgment",RangedDevelopmentLimits.COMPLETE_AUTHORITY.title());
        assertEquals("Transcendent Monarch of Judgment",RangedDevelopmentLimits.TRANSCENDENT.title());
        assertEquals("God of Judgment",RangedDevelopmentLimits.DIVINE.title());
    }
}
