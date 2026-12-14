package com.huntersandgates.society.gate;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StarterPartyTest {
    private static StarterParty.Member h(int id, String role, String rank, long power) {
        return new StarterParty.Member(new UUID(1,id),role,rank,power);
    }
    private final List<StarterParty.Member> team = List.of(h(1,"Tank","E",180),h(2,"Healer","E",170),
            h(3,"Mage","E",167),h(4,"Fighter","E",170));
    private final StarterParty.Member backup = h(5,"Mage","D",206);
    @Test void measuredShortfallRequiresAnActualSameRoleSubstitute() {
        var pool=List.of(h(6,"Mage","E",205),h(7,"Mage","D",290),backup,h(8,"Mage","D",206));
        var swap=StarterParty.propose(1,4,110,836,team,pool).orElseThrow();
        assertEquals(new StarterParty.Swap(2,2,797,836),swap);
        assertEquals(167,team.get(2).power());
        assertEquals(4,pool.size());
    }
    @Test void noCrossRoleOverRankInadequateOrDuplicateMember() {
        for(var candidate:List.of(h(7,"Archer","D",300),h(7,"Mage","C",300),h(5,"Mage","E",205),
                h(1,"Mage","D",206),h(7,"Mage","D",Long.MAX_VALUE),h(7,null,"E",230)))
            assertTrue(StarterParty.propose(1,4,110,836,team,List.of(candidate)).isEmpty());
        assertTrue(StarterParty.propose(1,4,110,836,team,List.of(backup,backup)).isEmpty());
    }
    @Test void nativeSuccessOtherRanksAndPartialSearchesUnaffected() {
        for(int rank=2;rank<=9;rank++) assertTrue(StarterParty.propose(rank,4,110,836,team,List.of(backup)).isEmpty());
        assertTrue(StarterParty.propose(1,4,149,836,team,List.of(backup)).isEmpty());
        assertTrue(StarterParty.propose(1,4,110,836,team.subList(0,3),List.of(backup)).isEmpty());
        assertTrue(StarterParty.propose(1,5,110,836,team,List.of(backup)).isEmpty());
        assertTrue(StarterParty.propose(1,4,0,836,team,List.of(backup)).isEmpty());
    }
}
