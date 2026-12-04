package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.EmergencyResponderPolicy.*;

class EmergencyResponderPolicyTest {
    @Test void exhaustiveOrderedCandidateSelectionRetainsNativeFallbackAndUnknowns(){
        for(int n=0;n<=8;n++)for(int mask=0;mask<(1<<(2*n));mask++){
            var candidates=new ArrayList<Candidate>();boolean ready=false;
            for(int i=0;i<n;i++){
                var r=Readiness.values()[(mask>>(2*i))&3];ready|=r==Readiness.READY;
                candidates.add(new Candidate(new UUID(316,i),r));
            }
            var expected=new ArrayList<UUID>();
            for(var candidate:candidates)
                if(!ready||candidate.readiness()==Readiness.READY||candidate.readiness()==Readiness.UNKNOWN)
                    expected.add(candidate.guild());
            var actual=prefer(candidates);
            assertEquals(expected,actual);
            if(!candidates.isEmpty())assertFalse(actual.isEmpty());
        }
    }
    @Test void maximumCandidateCountAndDuplicateGuard(){
        var candidates=new ArrayList<Candidate>();
        for(int i=0;i<MAX_CANDIDATES;i++)candidates.add(new Candidate(new UUID(1,i),Readiness.UNAVAILABLE));
        assertEquals(MAX_CANDIDATES,prefer(candidates).size());
        candidates.add(candidates.getFirst());
        assertThrows(IllegalArgumentException.class,()->prefer(candidates));
        assertThrows(IllegalArgumentException.class,()->prefer(List.of(candidates.getFirst(),candidates.getFirst())));
    }
}
