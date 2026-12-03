package com.huntersandgates.monster.intelligence.model;

import java.io.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DormantDevelopmentTest {
    @Test void dormancyForgetsEncounterDetailButPreservesDevelopmentAndReplay()throws Exception{
        UUID id=new UUID(90,1),opponent=new UUID(90,2);var settings=IntelligenceSettings.defaults();
        var mind=new MonsterMind(id,CognitionTraits.forSpecies("goblin",id,false));
        var original=new Observation(new UUID(90,3),opponent,id,"attack:beam",Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,10,new Observation.Point(1,64,1),.9);
        assertTrue(mind.observe(original,10,settings));double morale=mind.morale();
        var dormant=mind.dormantCopy(2_000);
        assertEquals(id,dormant.id());assertEquals(mind.traits(),dormant.traits());assertEquals(1,dormant.learnedExposures());
        assertEquals(morale,dormant.morale());assertTrue(dormant.isDormantSnapshot());assertEquals(0,dormant.opponentCount());assertEquals(0,dormant.receiptCount());
        assertTrue(dormant.replayFloor()>=mind.clock());assertEquals(mind.lastActivityTick(),dormant.lastActivityTick());
        assertTrue(mind.knowledge(opponent,"attack:beam",10,settings).isPresent(),"Creating a snapshot cannot mutate the current live owner");
        var bytes=new ByteArrayOutputStream();dormant.write(new DataOutputStream(bytes));assertTrue(bytes.size()<=256);
        var restored=MonsterMind.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
        var lifetime=settings.withRetention(IntelligenceSettings.Retention.LIFETIME);
        assertFalse(restored.observe(original,2_001,lifetime),"The old event remains rejected even if the owner later increases retention");
        assertTrue(restored.observe(new Observation(new UUID(90,4),opponent,id,"attack:beam",Observation.Sense.DAMAGE,
                Observation.Outcome.HIT,2_001,new Observation.Point(2,64,1),.9),2_001,lifetime));
        assertEquals(2,restored.learnedExposures());assertThrows(IllegalArgumentException.class,()->mind.dormantCopy(9));
    }
}
