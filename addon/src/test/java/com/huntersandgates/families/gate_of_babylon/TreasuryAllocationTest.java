package com.huntersandgates.families.gate_of_babylon;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.gate_of_babylon.TreasuryAllocation.Role.*;

final class TreasuryAllocationTest {
    @Test void aFlyingArmamentCannotKeepAnApertureOrBeLaunchedTwice(){
        var channel=new TreasuryAllocation.Channel(SHUTTER,0);
        assertTrue(channel.launch());assertFalse(channel.aperture());assertFalse(channel.launch());assertFalse(channel.retask());
        assertTrue(channel.recall());assertTrue(channel.returnHome());assertTrue(channel.aperture());
    }
    @Test void retirementCannotBeReversedByRecallOrPatternCommands(){
        for(int count:new int[]{1,4,8,16,24,32,64}){
            var treasury=new TreasuryAllocation(count,true);
            for(var channel:treasury.channels()){assertTrue(channel.retire());assertFalse(channel.retire());assertFalse(channel.recall());assertFalse(channel.returnHome());}
            assertEquals(0,treasury.retask());assertEquals(0,treasury.active());
        }
    }
    @Test void aPinOccupiesItsOnlyChannelUntilReleased(){
        var channel=new TreasuryAllocation.Channel(READY,1);assertThrows(IllegalStateException.class,channel::pin);
        assertTrue(channel.launch());channel.pin();assertEquals(PINNING,channel.role());assertFalse(channel.launch());assertFalse(channel.retask());
        assertTrue(channel.recall());assertTrue(channel.returnHome());assertEquals(READY,channel.role());
    }
    @Test void aCommandOnlyReallocatesReadiedChannels(){
        var treasury=new TreasuryAllocation(8,false);treasury.channels().get(0).launch();treasury.channels().get(1).retire();
        assertEquals(6,treasury.retask());assertEquals(7,treasury.active());assertEquals(FLIGHT,treasury.channels().get(0).role());assertEquals(RETIRED,treasury.channels().get(1).role());
        assertEquals(8,treasury.channels().size());assertThrows(UnsupportedOperationException.class,()->treasury.channels().clear());
    }
    @Test void invalidAndUnboundedAllocationsAreRejected(){
        for(int count:new int[]{Integer.MIN_VALUE,-1,0,65,Integer.MAX_VALUE})assertThrows(IllegalArgumentException.class,()->new TreasuryAllocation(count,false));
    }
}
