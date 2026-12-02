package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RaidAdmissionScopeTest {
    private record Gate(int value){}
    @Test void exactIdentityReplayAndCapacity(){
        var scope=new RaidAdmissionScope<Gate>();
        var cleared=new Gate(1);var observed=new Gate(1);var live=new Gate(1);
        scope.invalidate(cleared);scope.invalidate(observed);
        scope.offer(cleared);scope.offer(observed);scope.offer(live);scope.offer(live);
        assertEquals(1,scope.candidates().size());assertSame(live,scope.candidates().getFirst());
        assertTrue(scope.take(live));assertFalse(scope.take(live));scope.offer(live);
        assertTrue(scope.candidates().isEmpty());
        for(int i=0;i<61;i++)scope.offer(new Gate(i));
        assertEquals(61,scope.candidates().size());scope.offer(new Gate(100));
        assertTrue(scope.candidates().isEmpty());scope.offer(new Gate(101));assertTrue(scope.candidates().isEmpty());
    }
    @Test void randomizedObservationsMatchIndependentIdentityOracle(){
        var random=new Random(31650);
        for(int trial=0;trial<4000;trial++){
            Gate[] gates=new Gate[80];for(int i=0;i<80;i++)gates[i]=new Gate(i%2);
            var scope=new RaidAdmissionScope<Gate>();int[] marks=new int[80];boolean invalid=false;int count=0;
            for(int n=0;n<250;n++){
                int i=random.nextInt(80),op=random.nextInt(100);Gate gate=gates[i];
                if(op<45){scope.offer(gate);if(!invalid&&marks[i]==0){if(count==64)invalid=true;else{marks[i]=1;count++;}}}
                else if(op<80){scope.invalidate(gate);if(!invalid&&marks[i]!=2){if(marks[i]==0){if(count==64)invalid=true;else count++;}marks[i]=2;}}
                else if(op<99){boolean expected=!invalid&&marks[i]==1;assertEquals(expected,scope.take(gate));if(expected)marks[i]=2;}
                else {scope.invalidateAll();invalid=true;}
                var actual=scope.candidates();int size=0;
                for(int k=0;k<80;k++){boolean expected=!invalid&&marks[k]==1;boolean seen=false;
                    for(Gate g:actual)if(g==gates[k])seen=true;
                    assertEquals(expected,seen);if(expected)size++;}
                assertEquals(size,actual.size());
            }
        }
    }
}
