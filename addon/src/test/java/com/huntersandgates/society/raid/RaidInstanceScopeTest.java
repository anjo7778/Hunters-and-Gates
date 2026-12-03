package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidInstanceScope.*;

class RaidInstanceScopeTest {
    @Test void exactInstanceAndNativeRosterRequiredEvenInSharedDimension(){
        var viewer=new UUID(0,1);var foreign=new UUID(0,2);var id=new UUID(0,3);
        var arrival=new Point(-15,40,0);
        var b=new Binding(id,10,"sololeveling:dungeon",arrival);
        var room=new Volume(arrival,new Point(-5,50,10));
        var other=new Volume(new Point(20,40,0),new Point(30,50,10));
        var boxes=List.of(room,other);var participants=List.of(viewer);
        assertTrue(matches(b,b,viewer,participants,boxes,new Point(25,45,5)));
        assertFalse(matches(b,b,viewer,participants,boxes,new Point(0,45,5)));
        assertFalse(matches(b,b,foreign,participants,boxes,arrival));
        assertFalse(matches(b,new Binding(id,11,b.dimension(),arrival),viewer,participants,boxes,arrival));
        assertFalse(matches(b,b,viewer,List.of(viewer,viewer),boxes,arrival));
        assertFalse(matches(b,b,viewer,participants,List.of(other),other.min()));
        assertFalse(matches(b,b,viewer,participants,Collections.nCopies(MAX_VOLUMES+1,room),arrival));
        assertFalse(matches(b,b,viewer,Collections.nCopies(MAX_PARTICIPANTS+1,viewer),boxes,arrival));
    }

    @Test void exactHostileBindingRequiredAndMalformedGeometryIsRefused(){
        var id=new UUID(0,1);
        assertTrue(entityMatches(id,id.toString(),true));
        assertFalse(entityMatches(id,new UUID(0,2).toString(),false));
        assertTrue(entityMatches(id,"",false));
        assertFalse(entityMatches(id,"",true));
        assertFalse(entityMatches(id,null,false));
        assertTrue(entityMatches(null,"",true));
        assertFalse(entityMatches(null,id.toString(),true));
        assertThrows(IllegalArgumentException.class,()->new Volume(new Point(2,0,0),new Point(1,1,1)));
        var extreme=new Volume(new Point(Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE),
                new Point(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE));
        assertTrue(contains(List.of(extreme),new Point(0,0,0)));
        assertFalse(contains(Arrays.asList(extreme,null),new Point(0,0,0)));
    }
}
