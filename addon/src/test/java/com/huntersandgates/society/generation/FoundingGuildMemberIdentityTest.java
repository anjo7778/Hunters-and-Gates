package com.huntersandgates.society.generation;

import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.*;

class FoundingGuildMemberIdentityTest {
    @Test void foundingGuildMemberNamespaceIsStableAndSeedSpecific() {
        var a=original(316L,null,Era.DEVELOPING,Population.LARGE);
        var b=original(317L,null,Era.DEVELOPING,Population.LARGE);
        var seen=new HashSet<UUID>();
        for(int guild=0;guild<200;guild++)for(int i=0;i<49;i++){
            String key="native/def:"+guild;
            UUID id=FoundingGuildMemberIdentity.id(a,key,i);
            assertTrue(seen.add(id));
            assertEquals(id,FoundingGuildMemberIdentity.id(a,key,i));
            assertNotEquals(id,FoundingGuildMemberIdentity.id(b,key,i));
            assertNotEquals(id,FoundingEliteIdentity.id(a,i));
        }
        assertEquals(9800,seen.size());
        assertThrows(IllegalArgumentException.class,()->FoundingGuildMemberIdentity.id(a,"id",49));
        assertThrows(IllegalArgumentException.class,()->FoundingGuildMemberIdentity.id(legacy(316),"id",0));
    }
}
