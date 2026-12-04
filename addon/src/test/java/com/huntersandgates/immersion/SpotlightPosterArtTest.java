package com.huntersandgates.immersion;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class SpotlightPosterArtTest {
    @Test void allPublicRanksAndBoundedNamesFitTheNativeMap() {
        for(var rank:new String[]{"E","D","C","B","A","S","SS","SSS","EX","X"})
            for(var name:new String[]{"Hunter","Élodie","河野","A Very Long Hunter Name That Must Be Shortened","🦊Raven",""})
                for(long day:new long[]{0,30,Long.MAX_VALUE}) {
                    byte[] pixels=SpotlightPosterArt.render(name,rank,512,0,0,0,day);
                    assertEquals(128*128,pixels.length);
                    assertArrayEquals(pixels,SpotlightPosterArt.render(name,rank,512,0,0,0,day));
                    boolean[] seen=new boolean[5];
                    for(byte color:pixels){assertTrue(color>=0&&color<5);seen[color]=true;}
                    for(boolean present:seen)assertTrue(present);
                    assertTrue(SpotlightPosterArt.shortName(name).length()<=14);
                }
    }
    @Test void PublicRankAndRecordedCountsChangeTheArtwork() {
        var poster=SpotlightPosterArt.render("Raven","S",5,2,0,0,30);
        assertFalse(Arrays.equals(poster,SpotlightPosterArt.render("Raven","A",5,2,0,0,30)));
        assertFalse(Arrays.equals(poster,SpotlightPosterArt.render("Raven","S",6,2,0,0,30)));
        assertEquals("ELODIE",SpotlightPosterArt.shortName("Élodie"));
        assertEquals("HUNTER",SpotlightPosterArt.shortName("河野"));
        assertThrows(IllegalArgumentException.class,()->SpotlightPosterArt.render("Raven","GOD",5,0,0,0,0));
        assertThrows(IllegalArgumentException.class,()->SpotlightPosterArt.render("Raven","S",512,1,0,0,0));
        assertThrows(IllegalArgumentException.class,()->SpotlightPosterArt.render("Raven","S",0,0,0,0,-1));
    }
}
