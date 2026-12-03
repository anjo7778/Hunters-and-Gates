package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidInstanceScope.Point;
import static com.huntersandgates.society.raid.RaidTraversalTrail.*;

class RaidTraversalTrailTest {
    @Test void interruptedOrStaleTrailsCannotInventWaypoints(){
        var a=new Point(0,0,0);var b=new Point(1,0,0);var c=new Point(2,0,0);
        var start=start(a,0);
        var step=observe(start,b,5);
        assertEquals(List.of(a),backtrack(step,b,5,6));
        assertTrue(backtrack(step,b,11,6).isEmpty());
        var gap=observe(step,c,15);
        assertEquals(Mode.GAP,gap.mode());
        assertEquals(step.points(),gap.points());
        assertTrue(backtrack(gap,c,15,6).isEmpty());
        assertEquals(gap,observe(gap,a,15));
        var reconnect=observe(gap,b,20);
        assertEquals(Mode.CONNECTED,reconnect.mode());
        assertEquals(List.of(a,b),reconnect.points());
        var continued=observe(reconnect,c,25);
        assertEquals(List.of(b,a),backtrack(continued,c,25,6));
        var loop=observe(continued,b,30);
        assertEquals(List.of(a,b),loop.points());
        assertEquals(loop,load(save(loop)));
    }
    @Test void capacityAndCorruptionFailClosed(){
        var state=start(new Point(0,0,0),0);
        for(int i=1;i<MAX_POINTS;i++)state=observe(state,new Point(i,0,0),i);
        var cap=observe(state,new Point(MAX_POINTS,0,0),MAX_POINTS);
        assertEquals(Mode.CAPACITY,cap.mode());
        assertEquals(MAX_POINTS,cap.points().size());
        assertTrue(backtrack(cap,cap.last(),MAX_POINTS,6).isEmpty());
        var restored=load(save(cap));
        assertEquals(cap,restored);
        assertEquals(Mode.CONNECTED,observe(restored,new Point(100,0,0),MAX_POINTS+5).mode());
        byte[] encoded=save(cap);
        assertThrows(IllegalArgumentException.class,()->load(Arrays.copyOf(encoded,encoded.length-1)));
        assertThrows(IllegalArgumentException.class,()->load(Arrays.copyOf(encoded,encoded.length+1)));
        encoded[0]=(byte)255;
        assertThrows(IllegalArgumentException.class,()->load(encoded));
        var low=start(new Point(Integer.MIN_VALUE,0,0),0);
        assertEquals(Mode.GAP,observe(low,new Point(Integer.MAX_VALUE,0,0),1).mode());
    }
}
