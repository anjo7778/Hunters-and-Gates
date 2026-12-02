package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.NpcMaterialAllocation.*;
import static com.huntersandgates.society.commerce.NpcArrowRules.Material;

class NpcArrowRulesTest {
    @Test void oneRealUnitOfEachIngredientAndBoundedStock(){
        var flint=new Stock(new UUID(0,1),1);
        var stick=new Stock(new UUID(0,2),4);
        var feather=new Stock(new UUID(0,3),2);
        var stocks=Map.of(Material.FLINT,List.of(flint),Material.STICK,List.of(stick),Material.FEATHER,List.of(feather));
        var plan=NpcArrowRules.select(stocks,512,512,12);
        assertNotNull(plan);
        assertEquals(List.of(new Take(flint.id(),1,1),new Take(stick.id(),4,1),new Take(feather.id(),2,1)),plan.all());
        assertEquals(1,plan.freed());
        assertNull(NpcArrowRules.select(stocks,512,512,13));
        assertNull(NpcArrowRules.select(stocks,512,512,-1));
        assertNull(NpcArrowRules.select(Map.of(Material.FLINT,List.of(flint),Material.STICK,List.of(stick)),3,512,0));
        assertThrows(IllegalArgumentException.class,()->NpcArrowRules.select(
                Map.of(Material.FLINT,List.of(flint),Material.STICK,List.of(flint),Material.FEATHER,List.of(feather)),3,512,0));
        assertFalse(NpcArrowRules.eligible("Fighter","minecraft:bow"));
        assertFalse(NpcArrowRules.eligible("Ranger","mod:unknown"));
        assertTrue(NpcArrowRules.eligible("Ranger","minecraft:bow"));
        assertTrue(NpcArrowRules.eligible("ARCHER","minecraft:crossbow"));
    }

    @Test void randomizedArrowAllocationAndFundingRemainConservative(){
        var rng=new Random(31642);
        for(int i=0;i<20_000;i++){
            var stocks=new EnumMap<Material,List<Stock>>(Material.class);
            int total=0;boolean enough=true,freed=false;
            for(var m:Material.values()){
                var group=new ArrayList<Stock>();int n=rng.nextInt(8);enough&=n>0;total+=n;
                for(int j=0;j<n;j++){
                    int units=rng.nextInt(1,65);freed|=units==1;
                    group.add(new Stock(new UUID(m.ordinal(),j),units));
                }
                stocks.put(m,group);
            }
            int capacity=rng.nextInt(Math.max(3,total),513),lots=rng.nextInt(total,capacity+1),owned=rng.nextInt(-1,24);
            var plan=NpcArrowRules.select(stocks,lots,capacity,owned);
            assertEquals(owned>=0&&owned<=12&&enough&&lots>=3&&(lots<capacity||freed),plan!=null);
            if(plan!=null){
                assertTrue(lots-plan.freed()+1<=capacity);
                for(var m:Material.values()){
                    var take=plan.group(m);
                    assertEquals(1,take.units());assertTrue(stocks.get(m).contains(new Stock(take.id(),take.count())));
                    Collections.shuffle(stocks.get(m),rng);
                }
                assertEquals(plan,NpcArrowRules.select(stocks,lots,capacity,owned));
            }
            long wallet=rng.nextLong(16_000_000_000_001L),fee=rng.nextLong(1,CommerceRules.MAX_PRICE+1),sum=fee;
            var prices=new ArrayList<Long>();
            for(int j=0,n=rng.nextInt(4);j<n;j++){long p=rng.nextLong(CommerceRules.MAX_PRICE+1);prices.add(p);sum+=p;}
            assertEquals(sum*4<=wallet,NpcArrowRules.affordable(wallet,prices,fee));
        }
        assertFalse(NpcArrowRules.affordable(Long.MAX_VALUE,List.of(1L,1L,1L,1L),1));
    }
}
