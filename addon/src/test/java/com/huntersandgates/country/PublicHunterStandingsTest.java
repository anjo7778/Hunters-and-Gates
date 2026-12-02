package com.huntersandgates.country;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.country.PublicHunterStandings.*;

class PublicHunterStandingsTest {
    private static final List<String> RANKS=List.of("E","D","C","B","A","S","SS","SSS","EX","X");

    // Independent full-sort oracle, rather than reusing the production comparator.
    private static int compare(Entry a,Entry b){
        int c=Integer.compare(RANKS.indexOf(b.rank()),RANKS.indexOf(a.rank()));if(c!=0)return c;
        c=Long.compare(b.rescues(),a.rescues());if(c!=0)return c;
        c=Long.compare(b.clears(),a.clears());if(c!=0)return c;
        c=Long.compare(b.discoveries(),a.discoveries());if(c!=0)return c;
        c=a.name().compareToIgnoreCase(b.name());if(c!=0)return c;
        c=a.name().compareTo(b.name());if(c!=0)return c;
        return a.id().compareTo(b.id());
    }
    private static void verify(List<Entry> input){
        var expected=new TreeMap<Integer,List<Entry>>();
        var groups=new TreeMap<Integer,ArrayList<Entry>>();
        for(var p:input)groups.computeIfAbsent(p.nationality(),k->new ArrayList<>()).add(p);
        for(var pair:groups.entrySet()){
            pair.getValue().sort(PublicHunterStandingsTest::compare);
            expected.put(pair.getKey(),pair.getValue().subList(0,Math.min(LIMIT,pair.getValue().size())));
        }
        assertEquals(expected,top(input));
    }
    @Test void boundedPublicStandingsMatchOracleAndInputOrder(){
        Random random=new Random(316);
        for(int n=0;n<1000;n++){
            int count=random.nextInt(301);var input=new ArrayList<Entry>();
            for(int i=0;i<count;i++)input.add(new Entry(new UUID(n,i),random.nextInt(32),i%2==0?"Same":"same",
                    RANKS.get(random.nextInt(10)),"Guild",random.nextInt(7),random.nextInt(7),random.nextInt(7)));
            verify(input);Collections.shuffle(input,random);verify(input);
        }
        var full=new ArrayList<Entry>();
        for(int i=0;i<MAX_HUNTERS;i++)full.add(new Entry(new UUID(1001,i),i%32,"Member "+i,RANKS.get(i%10),"Guild",i%3,i%4,i%5));
        verify(full);Collections.reverse(full);verify(full);
        assertThrows(IllegalArgumentException.class,()->top(List.of(full.getFirst(),full.getFirst())));
        assertThrows(IllegalArgumentException.class,()->new Entry(new UUID(1,2),0,"Name","GOD","Guild",0,0,0));
        assertThrows(UnsupportedOperationException.class,()->top(full).get(0).clear());
        assertTrue(top(List.of()).isEmpty());
    }
}
