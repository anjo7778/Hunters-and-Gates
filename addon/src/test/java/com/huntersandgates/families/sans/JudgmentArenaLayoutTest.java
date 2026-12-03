package com.huntersandgates.families.sans;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.JudgmentArenaLayout.*;

final class JudgmentArenaLayoutTest {
    @Test void nativeGameTestPresetUsesTheExactProductionHallDefinition()throws java.io.IOException{
        var actual=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/huntersgates/dimension/judgment_hall.json")));
        var preset=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/gameTest/resources/data/minecraft/worldgen/world_preset/flat.json"))).getAsJsonObject();
        assertEquals(actual,preset.getAsJsonObject("dimensions").get("huntersgates:judgment_hall"));
    }
    @Test void roomsAreIsolatedAndAllEntryAndEnemyCellsStayInside(){
        for(int i=0;i<ROOMS;i++){
            var e=entry(i);assertTrue(inside(i,e.x()+.5,e.y(),e.z()+.5));
            assertEquals(8,guardians(i).stream().distinct().count());
            for(var g:guardians(i))assertTrue(inside(i,g.x()+.5,g.y(),g.z()+.5));
            for(var seal:seals(i))assertTrue(inside(i,seal.x()+.5,FEET,seal.z()+.5));
            for(int j=0;j<ROOMS;j++)if(i!=j)assertFalse(inside(i,center(j)+.5,FEET,.5));
            assertFalse(inside(i,center(i)+.5,ROOF,.5));assertFalse(inside(i,Double.NaN,FEET,.5));
        }
    }
    @Test void bossCannotSkipItsThreeAttackPhases(){
        for(int hp=20;hp<=1600;hp++){
            assertEquals(hp*.70,bossFloor(1,false,true,hp),1e-6);
            assertEquals(hp*.35,bossFloor(2,true,false,hp),1e-6);
            assertFalse(nextBossPhase(1,hp*.70,hp,false,true));
            assertTrue(nextBossPhase(1,hp*.70,hp,true,true));
            assertFalse(nextBossPhase(2,hp*.35,hp,true,false));
            assertTrue(nextBossPhase(2,hp*.35,hp,true,true));
            assertEquals(1,bossFloor(3,false,true,hp));assertEquals(0,bossFloor(3,true,true,hp));
        }
        assertEquals(0,waveStart(1));assertEquals(600,waveStart(2));assertEquals(1200,waveStart(3));
    }
}
