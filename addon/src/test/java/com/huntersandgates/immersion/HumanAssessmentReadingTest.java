package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class HumanAssessmentReadingTest {
    @Test void standardReviewUsesExistingRankOnly() {
        for (String rank : new String[]{"E","D","C","B","A","S"})
            assertEquals("Existing native assessment: " + rank + "-rank.",HumanAssessmentReading.standard(rank));
        assertEquals(HumanAssessmentReading.standard("A"),HumanAssessmentReading.standard(" a-rank "));
        for (String rank : new String[]{"SS","SSS","EX","X","GOD"})
            assertTrue(HumanAssessmentReading.standard(rank).contains("exceeds standard human calibration"));
        for (String rank : new String[]{null,"","NATIONAL","UNAWAKENED","INVALID"})
            assertTrue(HumanAssessmentReading.standard(rank).startsWith("No readable"));
    }
}
