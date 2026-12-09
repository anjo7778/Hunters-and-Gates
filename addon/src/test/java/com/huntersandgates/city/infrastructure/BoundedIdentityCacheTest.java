package com.huntersandgates.city.infrastructure;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoundedIdentityCacheTest {
    @Test void equalCoordinatesFromDifferentOwnersDoNotShareSnapshots(){
        var cache=new BoundedIdentityCache<String,String>(2,8);
        var worldA=new String("24,29");var worldB=new String("24,29");
        cache.put(worldA,"first terrain",3);cache.put(worldB,"other terrain",3);
        assertEquals("first terrain",cache.get(worldA));assertEquals("other terrain",cache.get(worldB));
        assertNull(cache.get(new String("24,29")));
    }
    @Test void recentOwnersSurviveCountAndWeightPressure(){
        var cache=new BoundedIdentityCache<Object,String>(2,6);
        Object a=new Object(),b=new Object(),c=new Object();
        cache.put(a,"a",2);cache.put(b,"b",2);assertEquals("a",cache.get(a));
        cache.put(c,"c",2);assertNull(cache.get(b));assertEquals(2,cache.size());
        cache.put(c,"larger c",5);assertNull(cache.get(a));assertEquals(5,cache.weight());
        assertEquals("larger c",cache.get(c));
    }
    @Test void oversizedAndReplacedEncodingsCannotExceedTheRetainedBudget(){
        var cache=new BoundedIdentityCache<Object,String>(8,6);Object a=new Object(),b=new Object();
        cache.put(a,"old",4);cache.put(a,"replacement",2);cache.put(b,"b",4);
        assertEquals(6,cache.weight());assertEquals(2,cache.size());
        cache.put(a,"oversized",7);assertNull(cache.get(a));assertEquals("b",cache.get(b));
        assertEquals(4,cache.weight());assertEquals(1,cache.size());
        assertThrows(IllegalArgumentException.class,()->cache.put(a,"invalid",-1));
        assertEquals(4,cache.weight());
    }
}
