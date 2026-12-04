package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopProbeCursorTest {
    @Test void rejectedFirstWindowCannotStarveLaterCandidates(){
        var cursor=new WorkshopProbeCursor();
        var ordered=List.of("a","b","c","d","e","f","g","h","i");
        var visited=new HashSet<String>();
        for(int pass=0;pass<3;pass++){
            var window=cursor.window(ordered,s->s,4);
            assertEquals(4,window.size());
            for(var recipe:window){visited.add(recipe);cursor.examined(recipe);}
        }
        assertEquals(Set.copyOf(ordered),visited);
    }
    @Test void resumesAfterActualAttemptRatherThanUnusedWindow(){
        var cursor=new WorkshopProbeCursor();var ordered=List.of("a","b","c","d","e");
        assertEquals(List.of("a","b","c","d"),cursor.window(ordered,s->s,4));
        cursor.examined("a");
        assertEquals(List.of("b","c","d","e"),cursor.window(ordered,s->s,4));
    }
    @Test void modeTargetIsRevalidatedFirstAndNeverDuplicated(){
        var cursor=new WorkshopProbeCursor();cursor.examined("shape");cursor.modeChanged("shape");
        var reordered=List.of("shape","otherShape","assemble","assemble","more");
        var window=cursor.window(reordered,s->s,4);
        assertEquals(List.of("shape","otherShape","assemble","more"),window);
        cursor.examined("shape");
        assertEquals(List.of("otherShape","assemble"),cursor.window(reordered,s->s,2));
        cursor.modeChanged("removed");
        assertEquals(List.of("new"),cursor.window(List.of("new"),s->s,4));
        assertTrue(cursor.window(List.<String>of(),s->s,4).isEmpty());
        assertTrue(cursor.window(reordered,s->s,0).isEmpty());
    }
    @Test void perWorkerHintsAreBoundedAndIsolated(){
        var pool=new WorkshopProbeCursor.Pool(2);
        var a=UUID.randomUUID();var b=UUID.randomUUID();var c=UUID.randomUUID();
        var first=pool.forWorker(a);var second=pool.forWorker(b);
        first.examined("a");
        assertEquals(List.of("a"),second.window(List.of("a","b"),s->s,1));
        assertSame(first,pool.forWorker(a));
        pool.forWorker(c);
        assertEquals(2,pool.size());
        assertNotSame(second,pool.forWorker(b));
        assertEquals(2,pool.size());
    }
}
