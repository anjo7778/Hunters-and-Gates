package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;

class NpcMaterialAllocationTest {
    @Test void splitStockConservationAndCapacity(){
        var a=new Stock(new UUID(0,1),1);
        var b=new Stock(new UUID(0,2),4);
        var plan=select(List.of(b,a),2,512,512,NpcCraftRules.Quality.MASTERWORK);
        assertNotNull(plan);
        assertEquals(List.of(new Take(a.id(),1,1),new Take(b.id(),4,3)),plan.primary());
        assertEquals(1,plan.freedLots());
        assertEquals(plan,select(List.of(a,b),2,512,512,NpcCraftRules.Quality.MASTERWORK));
        assertNull(select(List.of(a,b),2,512,512,NpcCraftRules.Quality.SIGNATURE));
        assertNull(select(List.of(b),2,512,512,NpcCraftRules.Quality.ORDINARY));
        assertNotNull(select(List.of(b),1,512,512,NpcCraftRules.Quality.ORDINARY));
        assertThrows(IllegalArgumentException.class,()->select(List.of(a,a),1,3,512,NpcCraftRules.Quality.ORDINARY));
        assertThrows(IllegalArgumentException.class,()->validate(List.of(new Take(a.id(),1,1),new Take(a.id(),1,1)),2));
        assertThrows(IllegalArgumentException.class,()->validate(List.of(new Take(b.id(),4,1),new Take(a.id(),1,1)),2));
        var six=new ArrayList<Stock>();
        for(int i=0;i<6;i++)six.add(new Stock(new UUID(1,i),1));
        var signature=select(six,1,512,512,NpcCraftRules.Quality.SIGNATURE);
        assertEquals(6,signature.primary().size());assertEquals(7,signature.freedLots());
        assertNotNull(quote(NpcCraftRules.Quality.SIGNATURE,true,true,250,signature,1,100,200));
        assertNull(quote(NpcCraftRules.Quality.SIGNATURE,true,false,250,signature,1,100,200));
        assertNull(quote(NpcCraftRules.Quality.SIGNATURE,true,true,250,signature,1,100,199));
        assertNull(quote(NpcCraftRules.Quality.ORDINARY,true,true,250,signature,1,100,200));
    }

    @Test void randomizedAllocationIsDeterministicAndConservative(){
        var random=new Random(31639);
        for(int n=0;n<20_000;n++){
            int size=random.nextInt(0,12),sticks=random.nextInt(1,5);
            int capacity=random.nextInt(Math.max(2,size+1),513),lots=random.nextInt(size+1,capacity+1);
            var stock=new ArrayList<Stock>();int sum=0,min=100;
            for(int j=0;j<size;j++){
                int count=random.nextInt(1,65);sum+=count;min=Math.min(min,count);
                stock.add(new Stock(new UUID(0,j),count));
            }
            for(var quality:NpcCraftRules.Quality.values()){
                int need=quality.ironUnits();
                boolean possible=sum>=need&&(lots<capacity||sticks==1||min<=need);
                var p=select(stock,sticks,lots,capacity,quality);
                assertEquals(possible,p!=null);
                if(p==null)continue;
                assertEquals(need,p.primary().stream().mapToInt(Take::units).sum());
                assertTrue(p.primary().size()<=need&&lots-p.freedLots()+1<=capacity);
                for(var t:p.primary())assertTrue(stock.contains(new Stock(t.id(),t.count()))&&t.left()>=0);
                var shuffled=new ArrayList<>(stock);Collections.shuffle(shuffled,random);
                assertEquals(p,select(shuffled,sticks,lots,capacity,quality));
                for(int flags=0;flags<4;flags++){
                    boolean master=(flags&1)!=0,learned=(flags&2)!=0;
                    long wallet=random.nextLong(0,1000);
                    var q=quote(quality,master,learned,250,p,1,100,wallet);
                    boolean expected=quality.authorized(master,learned)&&(1+quality.extraDays)*10<=wallet/4;
                    assertEquals(expected,q!=null);
                    if(q!=null)assertEquals(10L*(1+quality.extraDays),q.fee());
                }
            }
        }
    }
}
