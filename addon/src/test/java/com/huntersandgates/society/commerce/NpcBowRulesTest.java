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
    @Test void crossbowRequiresExactFourGroupsAndNeverDuplicatesStock(){
        var stocks=new EnumMap<NpcBowRules.Material,List<Stock>>(NpcBowRules.Material.class);
        var recipe=NpcBowRules.Recipe.CROSSBOW;
        for(var material:NpcBowRules.Material.values()){
            var group=new ArrayList<Stock>();
            for(int i=0;i<recipe.units(material);i++)group.add(new Stock(new UUID(material.ordinal(),i),1));
            stocks.put(material,group);
        }
        var plan=NpcBowRules.select(recipe,stocks,512,512);
        assertNotNull(plan);assertEquals(recipe,plan.recipe());
        assertEquals(7,plan.all().size());assertEquals(7,plan.freed());
        for(var material:NpcBowRules.Material.values())
            assertEquals(recipe.units(material),plan.group(material).stream().mapToInt(Take::units).sum());
        assertThrows(IllegalArgumentException.class,()->new NpcBowRules.Plan(recipe,plan.sticks(),plan.string(),plan.iron(),plan.iron()));
        assertThrows(IllegalArgumentException.class,()->new NpcBowRules.Plan(recipe,plan.sticks(),plan.string(),plan.iron(),List.of()));
        stocks.remove(NpcBowRules.Material.HOOK);
        assertNull(NpcBowRules.select(recipe,stocks,512,512));
        assertEquals(1,NpcBowRules.missing(recipe,NpcBowRules.Material.HOOK,0));
        assertFalse(NpcBowRules.affordable(79,List.of(1L,2L,3L,4L),10));
        assertTrue(NpcBowRules.affordable(80,List.of(1L,2L,3L,4L),10));
        assertFalse(NpcBowRules.affordable(Long.MAX_VALUE,List.of(1L,2L,3L,4L,5L),10));
    }

    @Test void randomizedRangedRecipesAgreeWithIndependentCapacityAndFundingOracle(){
        var rng=new Random(31641);
        for(int n=0;n<20_000;n++){
            var stocks=new EnumMap<NpcBowRules.Material,List<Stock>>(NpcBowRules.Material.class);
            int[] sums=new int[4],min={65,65,65,65};int total=0;
            for(var m:NpcBowRules.Material.values()){
                var group=new ArrayList<Stock>();int count=rng.nextInt(8);total+=count;
                for(int j=0;j<count;j++){
                    int units=rng.nextInt(1,65);group.add(new Stock(new UUID(m.ordinal(),j),units));
                    sums[m.ordinal()]+=units;min[m.ordinal()]=Math.min(min[m.ordinal()],units);
                }
                stocks.put(m,group);
            }
            int capacity=rng.nextInt(Math.max(2,total),513),lots=rng.nextInt(total,capacity+1);
            for(var recipe:NpcBowRules.Recipe.values()){
                boolean enough=true,free=false;
                for(var m:NpcBowRules.Material.values()){
                    enough&=sums[m.ordinal()]>=recipe.units(m);
                    free|=recipe.units(m)>0&&min[m.ordinal()]<=recipe.units(m);
                }
                var plan=NpcBowRules.select(recipe,stocks,lots,capacity);
                assertEquals(enough&&(lots<capacity||free),plan!=null);
                if(plan!=null){
                    assertEquals(recipe,plan.recipe());
                    assertTrue(plan.all().size()<=7&&lots-plan.freed()+1<=capacity);
                    for(var m:NpcBowRules.Material.values()){
                        assertEquals(recipe.units(m),plan.group(m).stream().mapToInt(Take::units).sum());
                        for(var take:plan.group(m))assertTrue(stocks.get(m).contains(new Stock(take.id(),take.count())));
                        Collections.shuffle(stocks.get(m),rng);
                    }
                    assertEquals(plan,NpcBowRules.select(recipe,stocks,lots,capacity));
                }
            }
            var prices=new ArrayList<Long>();long sum=0;
            for(int i=0;i<4;i++){long p=rng.nextLong(CommerceRules.MAX_PRICE+1);prices.add(p);sum+=p;}
            long fee=rng.nextLong(1,CommerceRules.MAX_PRICE+1),wallet=rng.nextLong(20_000_000_000_001L);
            assertEquals((sum+fee)*4<=wallet,NpcBowRules.affordable(wallet,prices,fee));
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
