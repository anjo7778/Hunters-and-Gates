package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidEvacuationMuster.*;

class RaidEvacuationMusterTest {
    private static UUID profile(int n){return new UUID(31677,n);}
    private static UUID body(int n){return new UUID(31678,n);}

    @Test void missingAndReportedDeadAreNotGathered(){
        var ids=List.of(profile(1),profile(2),profile(3));
        var observed=List.of(living(profile(1),body(1),15,100,49,false),
                new Observation(profile(2),body(2),Status.NATIVE_REPORTED_DEAD,false,false));
        assertEquals(new Report(3,1,0,1,1,1,0),review(ids,observed));
        assertFalse(review(ids,observed).allGathered());
        assertTrue(review(List.of(),List.of()).allGathered());
        assertFalse(review(ids,List.of()).allGathered());
    }

    @Test void rejectAmbiguousOrForeignEvidence(){
        var a=living(profile(1),body(1),100,100,49,false);
        assertNull(review(List.of(profile(1),profile(1)),List.of()));
        assertNull(review(List.of(profile(2)),List.of(a)));
        assertNull(review(List.of(profile(1),profile(2)),List.of(a,
                living(profile(2),body(1),100,100,49,false))));
        assertNull(review(List.of(profile(1)),List.of(a,a)));
        var tooMany=new ArrayList<UUID>();
        for(int i=0;i<=MAX_MEMBERS;i++)tooMany.add(profile(i));
        assertNull(review(tooMany,List.of()));
    }

    @Test void randomizedRosterConservationAndInputOrder(){
        var rng=new Random(31677);
        for(int sample=0;sample<10000;sample++){
            int n=rng.nextInt(MAX_MEMBERS+1);
            var ids=new ArrayList<UUID>();var rows=new ArrayList<Observation>();
            int gathered=0,separated=0,unknown=0,dead=0,critical=0,engaged=0;
            for(int i=0;i<n;i++){
                var id=profile(i);var body=body(i);ids.add(id);
                boolean wounded=rng.nextBoolean(),fighting=rng.nextBoolean();
                switch(rng.nextInt(5)){
                    case 0 -> unknown++;
                    case 1 -> {rows.add(new Observation(id,body,Status.UNACCOUNTED,false,false));unknown++;}
                    case 2 -> {rows.add(new Observation(id,body,Status.NATIVE_REPORTED_DEAD,false,false));dead++;}
                    case 3 -> {rows.add(living(id,body,wounded?20:21,100,49,fighting));gathered++;
                        if(wounded)critical++;if(fighting)engaged++;}
                    case 4 -> {rows.add(living(id,body,wounded?20:21,100,Math.nextUp(49d),fighting));separated++;
                        if(wounded)critical++;if(fighting)engaged++;}
                }
            }
            var expected=new Report(n,gathered,separated,unknown,dead,critical,engaged);
            assertEquals(expected,review(ids,rows));
            Collections.shuffle(ids,rng);Collections.shuffle(rows,rng);
            assertEquals(expected,review(ids,rows));
            assertEquals(gathered==n,expected.allGathered());
        }
    }

    @Test void invalidPhysicalHealthAndDistanceRemainUnknown(){
        assertEquals(Status.UNACCOUNTED,living(profile(1),body(1),0,100,0,true).status());
        assertEquals(Status.UNACCOUNTED,living(profile(1),body(1),Float.NaN,100,0,true).status());
        assertEquals(Status.UNACCOUNTED,living(profile(1),body(1),101,100,0,true).status());
        assertEquals(Status.UNACCOUNTED,living(profile(1),body(1),100,100,Double.NaN,true).status());
        assertEquals(Status.GATHERED,living(profile(1),body(1),20,100,49,false).status());
        assertTrue(living(profile(1),body(1),20,100,49,false).critical());
        assertEquals(Status.SEPARATED,living(profile(1),body(1),21,100,Math.nextUp(49d),true).status());
    }
}
