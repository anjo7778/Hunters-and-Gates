package com.huntersandgates.immersion;

import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class GuildCrestTest {
    @Test void stableCosmeticIdentityUsesAllPalettesAndMotifs() {
        var palettes=new HashSet<GuildCrest.Palette>();
        var motifs=new HashSet<GuildCrest.Motif>();
        for(int i=0;i<1024;i++){
            UUID id=new UUID(123,i);
            var crest=GuildCrest.of(id);
            assertEquals(crest,GuildCrest.of(UUID.fromString(id.toString())));
            assertNotEquals(crest.palette().field,crest.palette().accent);
            assertTrue(crest.code().matches("[A-F0-9]{8}"));
            palettes.add(crest.palette());motifs.add(crest.motif());
        }
        assertEquals(8,palettes.size());assertEquals(6,motifs.size());
    }
    @Test void publicLabelsAreBoundedAndRejectFormattingControls() {
        assertEquals("Guild",GuildCrest.cleanName("  \u0000Guild§\u202e  ",20));
        assertEquals("🦊A",GuildCrest.cleanName("🦊ABC",2));
        assertEquals("Guild",GuildCrest.cleanName("",12));
    }
}
