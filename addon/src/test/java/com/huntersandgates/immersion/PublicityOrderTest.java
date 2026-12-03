package com.huntersandgates.immersion;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PublicityOrderTest {
    @Test void boundedMetadataAndLaterWorkDay(){
        var id=UUID.randomUUID();
        for(var edition:PublicityOrder.Edition.values()){
            assertEquals(id,new PublicityOrder(id,31,edition).subject());
            assertThrows(IllegalArgumentException.class,()->new PublicityOrder(id,-1,edition));
            assertThrows(IllegalArgumentException.class,()->new PublicityOrder(id,32,edition));
        }
        assertFalse(PublicityOrder.due(10,10));
        assertTrue(PublicityOrder.due(10,11));
        assertFalse(PublicityOrder.due(Long.MAX_VALUE,Long.MAX_VALUE));
    }
    @Test void noSimultaneousFinishedCopyAndReturnedMaterials(){
        assertTrue(PublicityOrder.validEscrow("WORKING",0,1,2,0));
        assertTrue(PublicityOrder.validEscrow("CANCELLED",0,1,2,0));
        assertTrue(PublicityOrder.validEscrow("READY",1,1,0,1));
        assertTrue(PublicityOrder.validEscrow("CLAIMED",1,1,0,0));
        assertTrue(PublicityOrder.validEscrow("CLAIMED",0,1,0,0));
        assertFalse(PublicityOrder.validEscrow("READY",1,1,2,1));
        assertFalse(PublicityOrder.validEscrow("WORKING",0,1,2,1));
        assertFalse(PublicityOrder.validEscrow("CANCELLED",1,1,2,0));
        assertFalse(PublicityOrder.validEscrow("CLAIMED",0,1,2,0));
        assertFalse(PublicityOrder.validEscrow("WORKING",0,2,2,0));
    }
}
