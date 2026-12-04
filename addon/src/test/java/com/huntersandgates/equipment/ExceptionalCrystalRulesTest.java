package com.huntersandgates.equipment;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.equipment.ExceptionalCrystalRules.*;

final class ExceptionalCrystalRulesTest {
    @Test void outcomesAreExclusiveAndRare(){
        var counts=new EnumMap<Outcome,Integer>(Outcome.class);
        for(int i=0;i<BASIS;i++)counts.merge(outcome(i),1,Integer::sum);
        assertEquals(100,counts.get(Outcome.GOD).intValue());
        assertEquals(500,counts.get(Outcome.OMEGA).intValue());
        assertEquals(9400,counts.get(Outcome.NONE).intValue());
        assertThrows(IllegalArgumentException.class,()->outcome(-1));
        assertThrows(IllegalArgumentException.class,()->outcome(BASIS));
    }
    @Test void rollUsesOnlySeedAndStableInstanceIdentity(){
        var rng=new Random(918273L);
        var counts=new EnumMap<Outcome,Integer>(Outcome.class);
        for(int i=0;i<100_000;i++){
            var id=new UUID(rng.nextLong(),rng.nextLong());long seed=rng.nextLong();
            int value=roll(seed,id);
            assertTrue(value>=0&&value<BASIS);
            assertEquals(value,roll(seed,id));
            counts.merge(outcome(value),1,Integer::sum);
        }
        assertTrue(counts.get(Outcome.GOD)>800&&counts.get(Outcome.GOD)<1200);
        assertTrue(counts.get(Outcome.OMEGA)>4600&&counts.get(Outcome.OMEGA)<5400);
    }
}
