package com.huntersandgates.society.raid;

import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidPresenceEpoch.*;

class RaidPresenceEpochTest {
    @Test void physicalEvidenceCannotRollBackOrResurrectAnOldAdmission(){
        var random=new Random(31658);
        for(int trial=0;trial<1000;trial++){
            long current=0, admitted=0;
            boolean revoked=false;
            for(int turn=0;turn<100;turn++){
                long before=current;
                switch(random.nextInt(6)){
                    case 0 -> current=observed(current);
                    case 1 -> current=merge(current,Math.max(0,current-random.nextInt(8)));
                    case 2 -> current=merge(current,Math.max(0,current+1));
                    case 3 -> {if(random.nextInt(100)==0)current=merge(current,INVALID);}
                    case 4 -> {if(usable(current)){admitted=current;revoked=false;}}
                    default -> {}
                }
                if(before>=0&&current>=0)assertTrue(current>=before);
                if(before<0)assertEquals(INVALID,current);
                if(current!=admitted||!usable(current))revoked=true;
                assertEquals(!revoked,unchanged(admitted,current));
            }
        }
        assertEquals(Long.MAX_VALUE,observed(Long.MAX_VALUE-1));
        assertEquals(Long.MAX_VALUE,observed(Long.MAX_VALUE));
        assertFalse(unchanged(Long.MAX_VALUE,Long.MAX_VALUE));
        assertEquals(INVALID,merge(42,INVALID));
        assertEquals(INVALID,merge(INVALID,42));
        assertEquals(INVALID,observed(INVALID));
    }
}
