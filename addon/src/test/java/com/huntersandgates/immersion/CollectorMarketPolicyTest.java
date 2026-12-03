package com.huntersandgates.immersion;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.immersion.CollectorMarketPolicy.*;

final class CollectorMarketPolicyTest {
    @Test void optionalCollectingIsBoundedByRealFunds(){
        for(var edition:Edition.values()){
            for(long wallet=-10;wallet<=1000;wallet++){
                long limit=bidLimit(wallet,edition);
                assertTrue(limit>=0&&limit<=edition.ceiling);
                if(wallet<=CASH_RESERVE)assertEquals(0,limit);
                else assertTrue(limit<=wallet/20&&wallet-limit>=CASH_RESERVE);
            }
            assertEquals(edition.ceiling,bidLimit(Long.MAX_VALUE,edition));
        }
        assertTrue(interested(new UUID(0,0)));
        assertFalse(interested(new UUID(0,1)));
        assertFalse(interested(null));
    }
    @Test void editionsCannotDuplicateThroughDifferentPrintDates(){
        var id=new UUID(1,2);
        var first=new Print(id,Edition.CARD,0);
        assertTrue(first.sameSubjectEdition(new Print(id,Edition.CARD,Long.MAX_VALUE)));
        assertFalse(first.sameSubjectEdition(new Print(id,Edition.MAGAZINE,0)));
        assertThrows(IllegalArgumentException.class,()->new Print(id,Edition.CARD,-1));
        assertFalse(mayResell(10,23));assertTrue(mayResell(10,24));
        assertFalse(mayResell(10,9));assertFalse(mayResell(0,Long.MAX_VALUE));
    }
}
