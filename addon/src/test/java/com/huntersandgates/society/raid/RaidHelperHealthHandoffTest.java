package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidHelperHealthHandoff.*;

class RaidHelperHealthHandoffTest {
    @Test void healthNeverHealsOrResurrectsAcrossDifferentMaximums(){
        var sample=new Health(new UUID(1,1),new UUID(2,1),25,100);
        assertEquals(12.5f,sample.cap(50,50));
        assertEquals(25f,sample.cap(200,200));
        assertEquals(10f,sample.cap(10,200));
        assertEquals(0f,sample.cap(0,200));
        assertThrows(IllegalArgumentException.class,()->new Health(sample.profile(),sample.body(),0,100));
        assertThrows(IllegalArgumentException.class,()->new Health(sample.profile(),sample.body(),Float.NaN,100));
    }
    @Test void pendingSnapshotIsBoundedCanonicalAndConsumedOnce(){
        var session=new Session(new UUID(1,1),new UUID(2,1),10,20);
        var state=new RaidHelperHealthHandoff(session);
        for(int i=0;i<MAX_HELPERS;i++){
            var sample=new Health(new UUID(3,i),new UUID(4,i),5,10);
            assertTrue(state.remember(sample));
            assertFalse(state.remember(new Health(sample.profile(),new UUID(5,i),10,10)));
        }
        assertFalse(state.remember(new Health(new UUID(6,0),new UUID(7,0),5,10)));
        byte[] bytes=state.save();
        assertEquals(MAX_BYTES,bytes.length);
        var restored=RaidHelperHealthHandoff.load(bytes);
        assertEquals(session,restored.session());
        assertArrayEquals(bytes,restored.save());
        for(var sample:restored.pending()){
            assertTrue(restored.consume(sample));
            assertFalse(restored.consume(sample));
        }
        assertTrue(restored.empty());
        assertThrows(IllegalArgumentException.class,()->RaidHelperHealthHandoff.load(Arrays.copyOf(bytes,bytes.length-1)));
        assertThrows(IllegalArgumentException.class,()->RaidHelperHealthHandoff.load(Arrays.copyOf(bytes,bytes.length+1)));
        bytes[3]=2;
        assertThrows(IllegalArgumentException.class,()->RaidHelperHealthHandoff.load(bytes));
    }
}
