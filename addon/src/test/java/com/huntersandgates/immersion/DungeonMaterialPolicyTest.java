package com.huntersandgates.immersion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DungeonMaterialPolicyTest {
    @Test void collectionWalkingIsLocalBoundedAndExpires(){
        assertTrue(DungeonMaterialPolicy.within(144,12));
        assertFalse(DungeonMaterialPolicy.within(144.01,12));
        assertTrue(DungeonMaterialPolicy.within(16,4));
        assertFalse(DungeonMaterialPolicy.within(16.01,4));
        assertFalse(DungeonMaterialPolicy.within(Double.NaN,12));
        assertFalse(DungeonMaterialPolicy.within(-1,4));
        assertFalse(DungeonMaterialPolicy.within(1,13));
        assertTrue(DungeonMaterialPolicy.validPathSize(48));
        assertFalse(DungeonMaterialPolicy.validPathSize(49));
        assertFalse(DungeonMaterialPolicy.validPathSize(0));
        assertFalse(DungeonMaterialPolicy.expired(10,209));
        assertTrue(DungeonMaterialPolicy.expired(10,210));
        assertTrue(DungeonMaterialPolicy.expired(10,9));
    }
    private record Claim(int guild,int instance){}
    @Test void unrelatedClaimsNeverMaskTheCorrectGuildAndAmbiguityFailsClosed(){
        var claims=new ArrayList<Claim>();
        for(int i=0;i<300;i++)claims.add(new Claim(2,7));
        Claim own=new Claim(1,7);claims.add(own);
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        assertSame(own,DungeonMaterialPolicy.uniqueClaim(claims,c->c.guild()==1,c->{calls.incrementAndGet();return c.instance()==7;}));
        assertEquals(1,calls.get());
        claims.add(new Claim(1,7));
        assertNull(DungeonMaterialPolicy.uniqueClaim(claims,c->c.guild()==1,c->c.instance()==7));
        claims.removeLast();
        for(int i=0;i<127;i++)claims.add(new Claim(1,9));
        assertSame(own,DungeonMaterialPolicy.uniqueClaim(claims,c->c.guild()==1,c->c.instance()==7));
        claims.add(new Claim(1,9));
        calls.set(0);
        assertNull(DungeonMaterialPolicy.uniqueClaim(claims,c->c.guild()==1,c->{calls.incrementAndGet();return c.instance()==7;}));
        assertEquals(128,calls.get());
        assertNull(DungeonMaterialPolicy.uniqueClaim(claims,c->c.guild()==3,c->true));
    }
    @Test void onlyOneBoundedProvenNativeGuildCanOwnAutonomousDungeonWork(){
        UUID guild=UUID.randomUUID(),other=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(),id->guild));
        assertEquals(guild,DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->guild));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->id.equals(a)?guild:other));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,b),id->id.equals(a)?guild:null));
        assertNull(DungeonMaterialPolicy.unanimousGuild(List.of(a,a),id->guild));
        var roster=new ArrayList<UUID>();
        for(int i=0;i<64;i++)roster.add(UUID.randomUUID());
        assertEquals(guild,DungeonMaterialPolicy.unanimousGuild(roster,id->guild));
        roster.add(UUID.randomUUID());
        assertNull(DungeonMaterialPolicy.unanimousGuild(roster,id->guild));
    }
}
