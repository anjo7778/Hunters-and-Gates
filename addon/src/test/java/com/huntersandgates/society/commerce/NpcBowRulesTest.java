package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;

class NpcBowRulesTest {
    @Test void twoIngredientGroupsConserveRealStockAndCapacity(){
        var a=new Stock(new UUID(1,1),1);var b=new Stock(new UUID(1,2),4);
        var c=new Stock(new UUID(2,1),2);var d=new Stock(new UUID(2,2),2);
        var p=NpcBowRules.select(List.of(b,a),List.of(d,c),512,512);
        assertNotNull(p);
        assertEquals(List.of(new Take(a.id(),1,1),new Take(b.id(),4,2)),p.sticks());
        assertEquals(List.of(new Take(c.id(),2,2),new Take(d.id(),2,1)),p.string());
        assertEquals(2,p.freed());
        assertEquals(p,NpcBowRules.select(List.of(a,b),List.of(c,d),512,512));
        assertNull(NpcBowRules.select(List.of(b),List.of(new Stock(new UUID(3,1),4)),512,512));
        assertNull(NpcBowRules.select(List.of(a),List.of(c,d),4,512));
        assertThrows(IllegalArgumentException.class,()->NpcBowRules.select(List.of(b),List.of(b),2,512));
        assertThrows(IllegalArgumentException.class,()->new NpcBowRules.Plan(
                List.of(new Take(b.id(),4,3)),List.of(new Take(b.id(),4,3))));
    }
    @Test void randomizedAllocationAndFundingAgreeWithIndependentOracle(){
        var rng=new Random(31640);
        for(int i=0;i<20_000;i++){
            int a=rng.nextInt(13),b=rng.nextInt(13);
            int capacity=rng.nextInt(Math.max(2,a+b),513),lots=rng.nextInt(a+b,capacity+1);
            var x=new ArrayList<Stock>();var y=new ArrayList<Stock>();
            int sx=0,sy=0,min=65;
            for(int j=0;j<a;j++){int n=rng.nextInt(1,65);sx+=n;min=Math.min(min,n);x.add(new Stock(new UUID(1,j),n));}
            for(int j=0;j<b;j++){int n=rng.nextInt(1,65);sy+=n;min=Math.min(min,n);y.add(new Stock(new UUID(2,j),n));}
            var plan=NpcBowRules.select(x,y,lots,capacity);
            assertEquals(sx>=3&&sy>=3&&(lots<capacity||min<=3),plan!=null);
            if(plan!=null){
                assertEquals(3,plan.sticks().stream().mapToInt(Take::units).sum());
                assertEquals(3,plan.string().stream().mapToInt(Take::units).sum());
                assertTrue(plan.all().size()<=6&&lots-plan.freed()+1<=capacity);
                Collections.shuffle(x,rng);Collections.shuffle(y,rng);
                assertEquals(plan,NpcBowRules.select(x,y,lots,capacity));
            }
            long wallet=rng.nextLong(0,12_000_000_000_001L);
            long stick=rng.nextLong(0,CommerceRules.MAX_PRICE+1),string=rng.nextLong(0,CommerceRules.MAX_PRICE+1);
            long fee=rng.nextLong(1,CommerceRules.MAX_PRICE+1);
            assertEquals((stick+string+fee)*4<=wallet,NpcBowRules.affordable(wallet,stick,string,fee));
        }
    }
    @Test void onlyKnownRangedRolesAndBasicLoadoutsQualify(){
        assertTrue(NpcBowRules.eligible("Ranger",""));
        assertTrue(NpcBowRules.eligible("ARCHER","minecraft:wooden_sword"));
        assertFalse(NpcBowRules.eligible("Fighter",""));
        assertFalse(NpcBowRules.eligible("Archer","minecraft:crossbow"));
        assertFalse(NpcBowRules.eligible("Ranger","mod:unknown"));
        assertEquals(3,NpcBowRules.missing(0));assertEquals(1,NpcBowRules.missing(2));
        assertEquals(0,NpcBowRules.missing(5));
        assertFalse(NpcBowRules.affordable(79,5,5,10));
        assertTrue(NpcBowRules.affordable(80,5,5,10));
    }
}
