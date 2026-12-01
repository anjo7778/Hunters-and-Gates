package com.huntersandgates.appearance;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeGateDisclosureTest {
    @Test void reportedNativeRankIsIndependentOfAllUndisclosedState(){
        var rank=NativeGateDisclosure.rankOnly("S-Rank").orElseThrow();
        assertEquals(GateAppearance.Rank.S,rank.appearance().rank());
        assertEquals(GateAppearance.Kind.UNKNOWN,rank.appearance().kind());
        assertEquals(GateAppearance.State.UNKNOWN,rank.appearance().state());
        assertTrue(rank.reportedBreakTicks().isEmpty());
        assertEquals("Not reported",rank.countdownText());
        assertEquals(GateAppearance.Rank.OMEGA,NativeGateDisclosure.rankOnly("\u03A9").orElseThrow().appearance().rank());
    }
    @Test void unknownOrInventedRankIsNotPromoted(){
        for(String value:new String[]{"","unknown","God","red","S+","S Rank break","X999","unreported","A B","1","x".repeat(33)})
            assertTrue(NativeGateDisclosure.rankOnly(value).isEmpty(),value);
        assertTrue(NativeGateDisclosure.rankOnly(null).isEmpty());
    }
}
