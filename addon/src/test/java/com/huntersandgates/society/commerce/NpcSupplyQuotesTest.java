package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.NpcSupplyQuotes.*;

class NpcSupplyQuotesTest {
    @Test void fragmentedSupplyBeatsAnExpensiveWholeStackButCannotPromiseIncompleteStock(){
        var a=new Offer(new UUID(0,1),1,2);
        var b=new Offer(new UUID(0,2),1,3);
        var c=new Offer(new UUID(0,3),2,7);
        var quote=cover(2,List.of(c,b,a));
        assertEquals(List.of(a,b),quote.offers());assertEquals(5,quote.price());assertEquals(a,quote.first());
        assertNull(cover(2,List.of(a)));
        var cheaperWhole=new Offer(c.lot(),2,4);
        assertEquals(List.of(cheaperWhole),cover(2,List.of(a,b,cheaperWhole)).offers());
        var d=new Offer(new UUID(1,0),1,1);
        var wood=cover(1,List.of(d));
        assertFalse(affordable(63,10,List.of(quote,wood)));
        assertTrue(affordable(64,10,List.of(quote,wood)));
        assertFalse(affordable(Long.MAX_VALUE,1,List.of(quote,quote)));
        assertThrows(IllegalArgumentException.class,()->cover(2,List.of(a,a)));
        assertTrue(cover(0,List.of(a)).offers().isEmpty());
    }

    @Test void randomizedWholeLotSelectionMatchesAnIndependentExhaustiveOracle(){
        var rng=new Random(31647);
        for(int n=0;n<3000;n++){
            int size=rng.nextInt(11),need=rng.nextInt(1,MAX_NEED+1);
            var offers=new ArrayList<Offer>();
            for(int i=0;i<size;i++)offers.add(new Offer(new UUID(0,i),rng.nextInt(1,10),rng.nextLong(1,101)));
            long cost=Long.MAX_VALUE;int count=Integer.MAX_VALUE;
            for(int mask=1;mask<(1<<size);mask++){
                long price=0;int units=0,lots=0;
                for(int j=0;j<size;j++)if((mask&(1<<j))!=0){
                    var offer=offers.get(j);price+=offer.price();units+=offer.units();lots++;
                }
                if(units>=need&&(price<cost||price==cost&&lots<count)){cost=price;count=lots;}
            }
            var quote=cover(need,offers);
            assertEquals(cost==Long.MAX_VALUE,quote==null);
            if(quote!=null){
                assertEquals(cost,quote.price());assertEquals(count,quote.offers().size());
                assertTrue(quote.offers().stream().allMatch(offers::contains));
                Collections.shuffle(offers,rng);assertEquals(quote,cover(need,offers));
            }
        }
        var offers=new ArrayList<Offer>();
        for(int i=0;i<MAX_OFFERS;i++)offers.add(new Offer(new UUID(0,i),1,CommerceRules.MAX_PRICE));
        var quote=cover(MAX_NEED,offers);
        assertEquals(MAX_NEED*CommerceRules.MAX_PRICE,quote.price());
        assertFalse(affordable(4*(quote.price()+1)-1,1,List.of(quote)));
        assertTrue(affordable(4*(quote.price()+1),1,List.of(quote)));
        assertNull(cover(MAX_NEED+1,offers));
    }
}
