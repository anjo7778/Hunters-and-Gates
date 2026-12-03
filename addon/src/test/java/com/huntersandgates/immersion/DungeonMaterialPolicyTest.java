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
    @Test void actualHasteAcceleratesWorkWithoutChangingTheFiniteTarget(){
        assertEquals(25,DungeonMaterialPolicy.miningWorkUnits(5,-1));
        assertEquals(30,DungeonMaterialPolicy.miningWorkUnits(5,0));
        assertEquals(35,DungeonMaterialPolicy.miningWorkUnits(5,1));
        assertEquals(35,DungeonMaterialPolicy.miningWorkUnits(5,99));
        assertEquals(0,DungeonMaterialPolicy.miningWorkUnits(0,1));
        assertEquals(0,DungeonMaterialPolicy.miningWorkUnits(11,1));
        assertEquals(200,8*DungeonMaterialPolicy.miningWorkUnits(5,-1));
        assertTrue(6*DungeonMaterialPolicy.miningWorkUnits(5,0)<DungeonMaterialPolicy.ORE_WORK_REQUIRED);
        assertTrue(7*DungeonMaterialPolicy.miningWorkUnits(5,0)>=DungeonMaterialPolicy.ORE_WORK_REQUIRED);
        assertTrue(5*DungeonMaterialPolicy.miningWorkUnits(5,1)<DungeonMaterialPolicy.ORE_WORK_REQUIRED);
        assertTrue(6*DungeonMaterialPolicy.miningWorkUnits(5,1)>=DungeonMaterialPolicy.ORE_WORK_REQUIRED);
    }
    @Test void originalOreIdentityIsStableAndBounded(){
        var instance=UUID.randomUUID();
        var a=DungeonMaterialPolicy.oreSource(instance,12,80,-3);
        assertEquals(a,DungeonMaterialPolicy.oreSource(instance,12,80,-3));
        assertNotEquals(a,DungeonMaterialPolicy.oreSource(instance,13,80,-3));
        assertNotEquals(a,DungeonMaterialPolicy.oreSource(instance,12,81,-3));
        assertNotEquals(a,DungeonMaterialPolicy.oreSource(instance,12,80,-4));
        assertNotEquals(a,DungeonMaterialPolicy.oreSource(UUID.randomUUID(),12,80,-3));
        assertThrows(IllegalArgumentException.class,()->DungeonMaterialPolicy.oreSource(null,0,0,0));
        assertThrows(IllegalArgumentException.class,()->DungeonMaterialPolicy.oreSource(instance,30_000_001,0,0));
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
