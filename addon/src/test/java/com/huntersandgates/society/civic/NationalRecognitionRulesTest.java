package com.huntersandgates.society.civic;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.civic.NationalRecognitionRules.*;

class NationalRecognitionRulesTest {
    @Test void exhaustiveRecognitionEvidenceAndCadence() {
        String[] ranks={"E","D","C","B","A","S","SS","SSS","EX","X"};
        UUID id=new UUID(1,1);
        for(int rank=0;rank<10;rank++)for(int day=0;day<=56;day++)
            for(int clears=39;clears<=41;clears++)for(int rescues=7;rescues<=9;rescues++)
                for(int eligible=0;eligible<2;eligible++){
                    var c=new Candidate(id,ranks[rank],0,clears,rescues,eligible==1);
                    assertEquals(rank>=5&&day>=28&&day%14==0&&clears>=40&&rescues>=8&&eligible==1,
                            select(day,List.of(c)).isPresent());
                }
    }
    @Test void priorityAndAwardsCannotIncludeTheirOwnVotersOrGodRank() {
        UUID a=new UUID(1,1),b=new UUID(1,2),c=new UUID(1,3);
        var first=new Candidate(a,"S",0,50,9,true);var second=new Candidate(b,"X",0,49,9,true);
        assertEquals(first,select(28,List.of(second,first)).orElseThrow());
        assertEquals(first,select(28,List.of(first,second)).orElseThrow());
        assertThrows(IllegalArgumentException.class,()->new Award(a,0,28,"GOD",40,8,List.of(b,c)));
        assertThrows(IllegalArgumentException.class,()->new Award(a,0,28,"S",40,8,List.of(a,b)));
        assertThrows(IllegalArgumentException.class,()->select(28,List.of(first,first)));
    }
}
