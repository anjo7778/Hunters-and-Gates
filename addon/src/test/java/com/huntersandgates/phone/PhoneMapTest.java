package com.huntersandgates.phone;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneMapTest {
    private static PhoneMap.Site site(int country,int city,int x,int z) {
        return new PhoneMap.Site(country,city,"Region "+country,"City "+city,x,z,city==0);
    }
    @Test void compassUsesMinecraftNorthAndRealHorizontalDistance() {
        assertEquals(new PhoneMap.Guidance(100,"N"), PhoneMap.guidance(0,0,site(0,0,0,-100)));
        assertEquals(new PhoneMap.Guidance(100,"E"), PhoneMap.guidance(0,0,site(0,0,100,0)));
        assertEquals(new PhoneMap.Guidance(100,"S"), PhoneMap.guidance(0,0,site(0,0,0,100)));
        assertEquals(new PhoneMap.Guidance(100,"W"), PhoneMap.guidance(0,0,site(0,0,-100,0)));
        assertEquals(new PhoneMap.Guidance(141,"NE"), PhoneMap.guidance(0,0,site(0,0,100,-100)));
        assertEquals(new PhoneMap.Guidance(0,"At site"), PhoneMap.guidance(100,100,site(0,0,100,100)));
    }
    @Test void projectionKeepsNorthUpAndEqualScale() {
        var a=site(0,0,-100,-100); var b=site(0,1,100,100);
        var e=PhoneMap.extent(List.of(a,b));
        var p=e.project(a.x(),a.z(),300,150); var q=e.project(b.x(),b.z(),300,150);
        assertTrue(p.x()<q.x()&&p.y()<q.y());
        assertEquals(q.x()-p.x(),q.y()-p.y(),0.0001);
        assertTrue(p.x()>=0&&q.x()<=300&&p.y()>=0&&q.y()<=150);
    }
    @Test void stableDirectoryRejectsDuplicatesAndOutOfRangeSites() {
        var a=site(0,0,10,10); var b=site(1,0,20,20);
        assertEquals(List.of(a,b),PhoneMap.directory(List.of(b,a)).sites());
        assertThrows(IllegalArgumentException.class,()->PhoneMap.directory(List.of(a,a)));
        assertThrows(IllegalArgumentException.class,()->site(32,0,0,0));
        assertThrows(IllegalArgumentException.class,()->site(0,0,Integer.MIN_VALUE,0));
        assertFalse(PhoneMap.unavailable().available());
    }
}
