package com.huntersandgates.society.commerce;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcCraftRulesTest {
    @Test void exactIngredientAndWarehouseCapacityConservation(){
        for(int iron=-1;iron<=65;iron++)for(int sticks=-1;sticks<=65;sticks++)
            for(int capacity=2;capacity<=32;capacity++)for(int lots=0;lots<=capacity+1;lots++){
                var plan=NpcCraftRules.plan(iron,sticks,lots,capacity);
                int remaining=lots-(iron==2?1:0)-(sticks==1?1:0);
                boolean eligible=iron>=2&&iron<=64&&sticks>=1&&sticks<=64
                        &&lots>=2&&lots<=capacity&&remaining<capacity;
                if(eligible){
                    if(plan==null||plan.ironLeft()+2!=iron||plan.sticksLeft()+1!=sticks
                            ||plan.freedLots()!=lots-remaining||lots-plan.freedLots()+1>capacity)
                        fail("Invalid material conservation or output capacity");
                }else if(plan!=null)fail("An invalid or over-capacity recipe was accepted");
            }
        var random=new Random(316);
        for(int i=0;i<100_000;i++){
            int capacity=random.nextInt(2,513),lots=random.nextInt(2,capacity+1);
            int iron=random.nextInt(2,65),sticks=random.nextInt(1,65);
            var plan=NpcCraftRules.plan(iron,sticks,lots,capacity);
            if(plan==null){
                assertEquals(capacity,lots);assertTrue(iron>2&&sticks>1);
            }else{
                assertEquals(iron,plan.ironLeft()+2);
                assertEquals(sticks,plan.sticksLeft()+1);
                assertTrue(lots-plan.freedLots()+1<=capacity);
            }
        }
    }

    @Test void fullWarehouseMayOnlyReuseExhaustedIngredientSlots(){
        assertNull(NpcCraftRules.plan(4,3,512,512));
        assertEquals(new NpcCraftRules.Plan(0,2,1),NpcCraftRules.plan(2,3,512,512));
        assertEquals(new NpcCraftRules.Plan(2,0,1),NpcCraftRules.plan(4,1,512,512));
        assertEquals(new NpcCraftRules.Plan(0,0,2),NpcCraftRules.plan(2,1,512,512));
        assertNull(NpcCraftRules.plan(Integer.MAX_VALUE,1,2,512));
        assertNull(NpcCraftRules.plan(2,1,Integer.MAX_VALUE,512));
    }

    @Test void highestQualityRequiresActualStockSkillDesignCapacityAndGold(){
        for(int iron=-1;iron<=65;iron++)for(int sticks=-1;sticks<=5;sticks++)
            for(int lots=0;lots<=9;lots++)for(int flags=0;flags<4;flags++)
                for(long wallet:new long[]{0,39,40,119,120,199,200,10_000}){
                    boolean master=(flags&1)!=0,learned=(flags&2)!=0;
                    NpcCraftRules.Quality expected=null;int need=0,days=0;
                    for(var quality:NpcCraftRules.Quality.values()){
                        int extra=quality.ordinal()*2,units=2+extra;
                        if((quality.ordinal()==0||master&&(quality.ordinal()!=2||learned))
                                &&iron>=units&&iron<=64&&sticks>=1&&sticks<=64
                                &&lots>=2&&lots<=8&&lots-(iron==units?1:0)-(sticks==1?1:0)+1<=8
                                &&(1+extra)*10L<=wallet/4){
                            expected=quality;need=units;days=1+extra;
                        }
                    }
                    var actual=NpcCraftRules.preferred(master,learned,250,iron,sticks,lots,8,1,100,wallet);
                    if(expected==null){if(actual!=null)fail("Unauthorized quality");continue;}
                    if(actual==null||actual.quality()!=expected||actual.days()!=days||actual.fee()!=10L*days
                            ||actual.plan().ironLeft()!=iron-need||actual.plan().sticksLeft()!=sticks-1)
                        fail("Incorrect quality choice or material conservation");
                }
    }

    @Test void durabilityAndLegacyOrdinaryFallbackStayBounded(){
        var ordinary=NpcCraftRules.Quality.ORDINARY;var master=NpcCraftRules.Quality.MASTERWORK;
        var signature=NpcCraftRules.Quality.SIGNATURE;
        assertEquals(250,ordinary.durability(250));
        assertEquals(287,master.durability(250));
        assertEquals(312,signature.durability(250));
        assertEquals(0,signature.durability(5001));
        assertNull(NpcCraftRules.quote(signature,true,false,250,6,1,4,512,1,100,10000));
        assertNull(NpcCraftRules.quote(master,false,true,250,4,1,4,512,1,100,10000));
        assertNull(NpcCraftRules.quote(signature,true,true,250,5,1,4,512,1,100,10000));
        assertEquals(ordinary,NpcCraftRules.preferred(true,true,250,6,1,4,512,1,100,40).quality());
        assertEquals(master,NpcCraftRules.preferred(true,true,250,4,1,4,512,1,100,10_000).quality());
        assertEquals(signature,NpcCraftRules.preferred(true,true,250,6,1,512,512,1,100,10_000).quality());
    }

    @Test void reviewedSwordRecipesNeverDowngradeKnownOrUnknownEquipment(){
        String[] loadouts={null,"","minecraft:wooden_sword","minecraft:stone_sword",
                "minecraft:iron_sword","minecraft:diamond_sword","minecraft:netherite_sword","mod:legendary_sword"};
        for(var recipe:NpcCraftRules.Recipe.values()){
            assertEquals(recipe,NpcCraftRules.Recipe.fromId(recipe.id));
            assertTrue(NpcCraftRules.ingredient(recipe.material));
            for(int i=0;i<loadouts.length;i++)
                assertEquals(i<3||i<=5&&recipe.ordinal()>i-3,recipe.upgrades(loadouts[i]));
            for(var quality:NpcCraftRules.Quality.values()){
                int need=quality.ironUnits();
                assertNull(NpcCraftRules.plan(need-1,1,2,512,quality));
                assertEquals(new NpcCraftRules.Plan(0,0,2),NpcCraftRules.plan(need,1,512,512,quality));
                assertEquals(new NpcCraftRules.Plan(1,1,0),NpcCraftRules.plan(need+1,2,511,512,quality));
            }
        }
        assertThrows(IllegalArgumentException.class,()->NpcCraftRules.Recipe.fromId("mod:legendary_sword"));
    }

    @Test void onlyReviewedOrdinaryIngredientsAreSupported(){
        assertTrue(NpcCraftRules.ingredient("minecraft:iron_ingot"));
        assertTrue(NpcCraftRules.ingredient("minecraft:stick"));
        assertTrue(NpcCraftRules.ingredient("minecraft:diamond"));
        assertTrue(NpcCraftRules.ingredient("minecraft:cobblestone"));
        assertFalse(NpcCraftRules.ingredient("minecraft:netherite_ingot"));
        assertFalse(NpcCraftRules.ingredient("modded:iron_ingot"));
        assertFalse(NpcCraftRules.ingredient(null));
    }
}
