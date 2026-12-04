package com.huntersandgates.immersion;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PublicityRulesTest {
    @Test void thresholdAndScoreAreBasedOnlyOnBoundedRecentCounts(){
        assertFalse(new PublicityRules.Counts(4,1,2,0).notable());
        assertTrue(new PublicityRules.Counts(5,0,0,0).notable());
        assertTrue(new PublicityRules.Counts(0,2,0,0).notable());
        assertTrue(new PublicityRules.Counts(0,0,3,0).notable());
        assertTrue(new PublicityRules.Counts(0,0,0,1).notable());
        assertEquals(18,new PublicityRules.Counts(5,2,1,1).score());
        assertThrows(IllegalArgumentException.class,()->new PublicityRules.Counts(-1,0,0,0));
        assertThrows(IllegalArgumentException.class,()->new PublicityRules.Counts(512,1,0,0));
    }
    @Test void noFutureOrStaleReport(){
        assertTrue(PublicityRules.recent(10,40));
        assertFalse(PublicityRules.recent(10,41));
        assertFalse(PublicityRules.recent(40,10));
        assertFalse(PublicityRules.recent(-1,0));
        assertTrue(PublicityRules.recent(Long.MAX_VALUE-30,Long.MAX_VALUE));
    }
}
