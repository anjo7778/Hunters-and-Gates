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

    @Test void armorQualityAndUpgradeRequireExactStockAndEarnedDesign(){
        var ordinary=NpcCraftRules.Quality.ORDINARY;
        var master=NpcCraftRules.Quality.MASTERWORK;
        var signature=NpcCraftRules.Quality.SIGNATURE;
        var empty=new Reserve(0,0);
        var ironOnly=new Reserve(Piece.CHEST.bit(),Piece.CHEST.bit());
        var protectedSlot=new Reserve(Piece.CHEST.bit(),0);
        var stocks=new ArrayList<Stock>();
        for(int i=0;i<12;i++)stocks.add(new Stock(new UUID(0,i),1));
        for(var tier:Tier.values())for(var quality:NpcCraftRules.Quality.values()){
            var spec=new Spec(Piece.CHEST,tier,quality);
            assertEquals(spec,Spec.fromId(spec.id(),quality));
            var plan=NpcArmorRules.select(spec,stocks,512,512,empty);
            assertNotNull(plan);assertEquals(8+quality.extraIron,plan.takes().size());
            assertEquals(8+quality.extraIron,plan.freed());
            assertEquals(tier==Tier.DIAMOND,NpcArmorRules.select(spec,stocks,512,512,ironOnly)!=null);
            assertNull(NpcArmorRules.select(spec,stocks,512,512,protectedSlot));
            assertNotNull(NpcArmorRules.quote(plan,true,true,250,1,100,1000));
            if(quality!=ordinary)assertNull(NpcArmorRules.quote(plan,false,true,250,1,100,1000));
            if(quality==signature)assertNull(NpcArmorRules.quote(plan,true,false,250,1,100,1000));
            assertNull(NpcArmorRules.quote(plan,true,true,250,1,100,0));
        }
        assertThrows(IllegalArgumentException.class,()->new Reserve(0,1));
        assertThrows(IllegalArgumentException.class,()->Spec.fromId("minecraft:netherite_chestplate",master));
        assertEquals(Tier.DIAMOND,Tier.fromMaterial("minecraft:diamond"));
        assertNull(Tier.fromMaterial("mod:diamond"));
    }

    @Test void randomizedArmorTierAndQualityAllocationAndQuote(){
        var rng=new Random(31644);
        for(int i=0;i<3000;i++){
            int occupied=rng.nextInt(16),plain=rng.nextInt(16)&occupied,n=rng.nextInt(17);
            int cap=rng.nextInt(Math.max(1,n),513),lots=rng.nextInt(n,cap+1);
            var reserve=new Reserve(occupied,plain);var stocks=new ArrayList<Stock>();int sum=0,min=65;
            for(int j=0;j<n;j++){int v=rng.nextInt(1,65);stocks.add(new Stock(new UUID(0,j),v));sum+=v;min=Math.min(min,v);}
            for(var piece:Piece.values())for(var tier:Tier.values())for(var quality:NpcCraftRules.Quality.values()){
                var spec=new Spec(piece,tier,quality);int required=piece.units+quality.ordinal()*2;
                boolean eligible=(occupied&piece.bit())==0||tier==Tier.DIAMOND&&(plain&piece.bit())!=0;
                var plan=NpcArmorRules.select(spec,stocks,lots,cap,reserve);
                assertEquals(eligible&&sum>=required&&(lots<cap||min<=required),plan!=null);
                if(plan!=null){
                    assertEquals(required,plan.takes().stream().mapToInt(Take::units).sum());
                    assertTrue(lots-plan.freed()+1<=cap);
                    Collections.shuffle(stocks,rng);assertEquals(plan,NpcArmorRules.select(spec,stocks,lots,cap,reserve));
                }
                boolean master=rng.nextBoolean(),learned=rng.nextBoolean();int base=rng.nextInt(0,5501),days=rng.nextInt(1,9);
                long value=rng.nextLong(1,1000001),wallet=rng.nextLong(0,10000001);
                var quote=NpcArmorRules.quote(plan,master,learned,base,days,value,wallet);
                boolean permitted=quality==NpcCraftRules.Quality.ORDINARY?base>0:
                        master&&(quality!=NpcCraftRules.Quality.SIGNATURE||learned)&&base>=100&&base<=5000;
                assertEquals(plan!=null&&permitted&&CommerceRules.workFee(value,days+quality.extraDays)<=wallet/4,quote!=null);
            }
        }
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
