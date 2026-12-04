package com.huntersandgates.immersion;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.NpcGrowthProfile.HumanRank.*;

final class ManaPerceptionPolicyTest {
    @Test void rangeIsFiniteMonotonicAndBounded() {
        assertEquals(8,ManaPerceptionPolicy.range(Double.NaN));
        assertEquals(8,ManaPerceptionPolicy.range(Double.POSITIVE_INFINITY));
        assertEquals(8,ManaPerceptionPolicy.range(-1));
        assertEquals(16,ManaPerceptionPolicy.range(100));
        assertTrue(ManaPerceptionPolicy.range(1000)>ManaPerceptionPolicy.range(100));
        assertTrue(ManaPerceptionPolicy.range(Double.MAX_VALUE)<=24);
    }
    @Test void signalsHaveNoExactExtendedRank() {
        assertEquals(ManaPerceptionPolicy.Signal.FAINT,ManaPerceptionPolicy.coarse(E));
        assertEquals(ManaPerceptionPolicy.Signal.FAINT,ManaPerceptionPolicy.coarse(D));
        assertEquals(ManaPerceptionPolicy.Signal.DISTINCT,ManaPerceptionPolicy.coarse(C));
        assertEquals(ManaPerceptionPolicy.Signal.DISTINCT,ManaPerceptionPolicy.coarse(B));
        for(var rank : new com.huntersandgates.society.NpcGrowthProfile.HumanRank[]{A,S,SS,SSS,EX,X})
            assertEquals(ManaPerceptionPolicy.Signal.STRONG,ManaPerceptionPolicy.coarse(rank));
        assertEquals(ManaPerceptionPolicy.Signal.INDETERMINATE,ManaPerceptionPolicy.coarse(null));
    }
    @Test void onlyRareEligibleOriginalIndependentPersonalitiesPreferToDefer() {
        UUID id = new UUID(0,16);
        assertTrue(RankConcealmentPolicy.prefersLowProfile(id,false,false,false,20,80));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(id,true,false,false,20,80));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(id,false,true,false,20,80));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(id,false,false,true,20,80));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(id,false,false,false,70,80));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(id,false,false,false,20,30));
        assertFalse(RankConcealmentPolicy.prefersLowProfile(new UUID(0,17),false,false,false,20,80));
    }
}
