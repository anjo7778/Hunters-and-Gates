package com.huntersandgates.society.civic;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.civic.RecognitionSummitRules.Candidate;

class RecognitionSummitRulesTest {
    @Test void exhaustiveEligibilityAndCadence() {
        for(int a=0;a<=8;a++)for(int b=0;b<=8;b++)
            for(int x=0;x<=5;x++)for(int y=0;y<=5;y++)for(int flags=0;flags<8;flags++){
                boolean cooperative=(flags&1)!=0,aid=(flags&2)!=0,explicit=(flags&4)!=0;
                var c=new Candidate(0,1,a,b,x,y,cooperative,aid,explicit);
                boolean expected=a>0&&b>0&&a+b>=3&&x>=2&&y>=2&&cooperative&&aid&&!explicit;
                assertEquals(expected,c.eligible());
                assertEquals(expected,RecognitionSummitRules.choose(14,List.of(c)).isPresent());
                assertTrue(RecognitionSummitRules.choose(13,List.of(c)).isEmpty());
            }
    }
    @Test void deterministicPriorityAndDuplicateRejection() {
        var a=new Candidate(0,1,5,1,2,2,true,true,false);
        var b=new Candidate(1,2,3,3,2,2,true,true,false);
        var c=new Candidate(2,3,3,3,2,2,true,true,false);
        assertEquals(b,RecognitionSummitRules.choose(28,List.of(c,a,b)).orElseThrow());
        assertEquals(b,RecognitionSummitRules.choose(28,List.of(b,c,a)).orElseThrow());
        assertThrows(IllegalArgumentException.class,()->RecognitionSummitRules.choose(14,List.of(a,a)));
    }
}
