package com.huntersandgates.immersion;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GuildNoticeArtTest {
    @Test void allCrestsAndBoundedNamesProduceValidDistinctDatedLayouts() {
        var motifs=new HashSet<GuildCrest.Motif>();
        var palettes=new HashSet<GuildCrest.Palette>();
        for(int i=0;i<256;i++){
            var crest=GuildCrest.of(new UUID(5,i));
            motifs.add(crest.motif());palettes.add(crest.palette());
            for(String name:List.of("Raven","Élodie","河野","🦊 Raven","","An extraordinarily long guild name")){
                byte[] home=GuildNoticeArt.render(name,"Asterra",crest,false,Long.MAX_VALUE);
                byte[] regional=GuildNoticeArt.render(name,"Asterra",crest,true,Long.MAX_VALUE);
                assertEquals(128*128,home.length);
                assertArrayEquals(home,GuildNoticeArt.render(name,"Asterra",crest,false,Long.MAX_VALUE));
                assertFalse(Arrays.equals(home,regional));
                boolean[] colors=new boolean[5];
                boolean valid=true;
                for(byte color:home){
                    if(color<0||color>=5){valid=false;break;}
                    colors[color]=true;
                }
                assertTrue(valid,"Only valid palette indices are emitted");
                for(boolean color:colors)assertTrue(color);
            }
        }
        assertEquals(6,motifs.size());assertEquals(8,palettes.size());
    }

    @Test void publicPosterRejectsUnknownData(){
        var crest=GuildCrest.of(new UUID(5,1));
        assertThrows(IllegalArgumentException.class,()->GuildNoticeArt.render("Guild","Region",crest,true,-1));
        assertThrows(IllegalArgumentException.class,()->GuildNoticeArt.render("Guild","Region",null,true,0));
    }
}
