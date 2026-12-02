package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.society.commerce.NpcMaterialAllocation.Stock;
import com.huntersandgates.society.commerce.NpcArmorRules.*;

class NpcArmorRulesTest {
    @Test void allFourRecipesAndOwnedSlotMasks(){
        for(var piece:Piece.values()){
            assertEquals(piece,Piece.fromId(piece.id));
            assertEquals(piece,Piece.knownArmor(piece.id));
            assertEquals(piece.height,piece.grid.size());
            int units=0;
            for(String row:piece.grid){
                assertEquals(piece.width,row.length());units+=(int)row.chars().filter(c->c=='I').count();
            }
            assertEquals(piece.units,units);
            var stocks=new ArrayList<Stock>();
            for(int j=0;j<piece.units;j++)stocks.add(new Stock(new UUID(0,j),1));
            var plan=NpcArmorRules.select(piece,stocks,512,512,0);
            assertNotNull(plan);assertEquals(piece.units,plan.freed());assertEquals(piece.units,plan.takes().size());
            assertNull(NpcArmorRules.select(piece,stocks,512,512,piece.bit()));
            assertNull(NpcArmorRules.select(piece,stocks,512,512,-1));
            assertThrows(IllegalArgumentException.class,()->new Plan(piece,List.of(new Take(new UUID(0,0),1,1))));
        }
        assertEquals(Piece.HEAD,Piece.knownArmor("minecraft:turtle_helmet"));
        assertEquals(Piece.CHEST,Piece.knownArmor("minecraft:diamond_chestplate"));
        assertNull(Piece.knownArmor("mod:unknown"));
        assertThrows(IllegalArgumentException.class,()->NpcArmorRules.select(Piece.FEET,
                List.of(new Stock(new UUID(0,0),4),new Stock(new UUID(0,0),4)),2,512,0));
    }

    @Test void deterministicAllocationConservesEveryActualInputAndOutputCapacity(){
        var rng=new Random(31643);
        for(int i=0;i<20_000;i++){
            int n=rng.nextInt(17),cap=rng.nextInt(Math.max(1,n),513),lots=rng.nextInt(n,cap+1),mask=rng.nextInt(-1,17);
            var stocks=new ArrayList<Stock>();int total=0,min=65;
            for(int j=0;j<n;j++){int v=rng.nextInt(1,65);stocks.add(new Stock(new UUID(0,j),v));total+=v;min=Math.min(min,v);}
            for(var piece:Piece.values()){
                var plan=NpcArmorRules.select(piece,stocks,lots,cap,mask);
                boolean valid=mask>=0&&mask<=15&&(mask&piece.bit())==0&&total>=piece.units&&(lots<cap||min<=piece.units);
                assertEquals(valid,plan!=null);
                if(plan!=null){
                    assertEquals(piece.units,plan.takes().stream().mapToInt(Take::units).sum());
                    assertTrue(lots-plan.freed()+1<=cap);
                    for(var t:plan.takes())assertTrue(stocks.contains(new Stock(t.id(),t.count()))&&t.left()>=0);
                    Collections.shuffle(stocks,rng);assertEquals(plan,NpcArmorRules.select(piece,stocks,lots,cap,mask));
                }
            }
            long wallet=rng.nextLong(0,8_000_000_000_001L),material=rng.nextLong(0,CommerceRules.MAX_PRICE+1),
                    labor=rng.nextLong(1,CommerceRules.MAX_PRICE+1);
            assertEquals((material+labor)*4<=wallet,NpcArmorRules.affordable(wallet,material,labor));
        }
    }
}
