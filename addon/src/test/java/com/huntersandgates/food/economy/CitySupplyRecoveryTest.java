package com.huntersandgates.food.economy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.food.economy.CitySupplyRecovery.*;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Source.*;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Receiver.APPLIED;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Receiver.NOT_APPLIED;
import static com.huntersandgates.food.economy.CitySupplyRecovery.Decision.*;

final class CitySupplyRecoveryTest {
    private static void expect(Decision d,Source l,Source s,Receiver r,Receiver p,boolean c,boolean a){
        assertEquals(d,next(new Evidence(l,s,r,p,c,a)));
    }
    @Test void orderedSettlementAndInterruptedCheckpoints(){
        expect(WAIT_FOR_ARRIVAL,RESERVED,NOT_RESERVED,NOT_APPLIED,NOT_APPLIED,true,true);
        expect(WAIT_FOR_SOURCE_READY_SAVE,READY,RESERVED,NOT_APPLIED,NOT_APPLIED,true,true);
        expect(APPLY_RECEIVER,READY,READY,NOT_APPLIED,NOT_APPLIED,true,true);
        expect(WAIT_FOR_RECEIVER_SAVE,READY,READY,APPLIED,NOT_APPLIED,true,true);
        expect(ACKNOWLEDGE_SOURCE,READY,READY,APPLIED,APPLIED,true,false);
        expect(WAIT_FOR_SOURCE_ACK_SAVE,RETIRED,READY,APPLIED,APPLIED,false,false);
        expect(COMPLETE,RETIRED,RETIRED,APPLIED,APPLIED,false,false);
        expect(BLOCKED,READY,RESERVED,APPLIED,APPLIED,true,true);
        expect(BLOCKED,READY,READY,NOT_APPLIED,APPLIED,true,true);
        expect(BLOCKED,RETIRED,RETIRED,NOT_APPLIED,NOT_APPLIED,true,true);
        expect(BLOCKED,READY,READY,NOT_APPLIED,NOT_APPLIED,false,true);
        expect(BLOCKED,READY,READY,NOT_APPLIED,NOT_APPLIED,true,false);
    }
    @Test void everyEvidenceCombinationEnforcesBothDurableBarriers(){
        int count=0;
        for(Source l:Source.values())for(Source s:Source.values())
            for(Receiver r:Receiver.values())for(Receiver p:Receiver.values())
                for(boolean c:new boolean[]{false,true})for(boolean a:new boolean[]{false,true}){
                    Decision d=next(new Evidence(l,s,r,p,c,a));
                    if(d==APPLY_RECEIVER)assertTrue(l==READY&&s==READY&&r==NOT_APPLIED&&p==NOT_APPLIED&&c&&a);
                    if(d==ACKNOWLEDGE_SOURCE)assertTrue(l==READY&&s==READY&&r==APPLIED&&p==APPLIED&&c);
                    if(d==COMPLETE)assertTrue(l==RETIRED&&s==RETIRED&&r==APPLIED&&p==APPLIED);
                    if(l==CONFLICT||l==UNAVAILABLE||s==CONFLICT||s==UNAVAILABLE
                            ||r==Receiver.CONFLICT||r==Receiver.UNAVAILABLE||p==Receiver.CONFLICT||p==Receiver.UNAVAILABLE)
                        assertEquals(BLOCKED,d);
                    count++;
                }
        assertEquals(2304,count);
    }
}
