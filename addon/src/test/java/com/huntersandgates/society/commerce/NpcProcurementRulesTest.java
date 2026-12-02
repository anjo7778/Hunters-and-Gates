package com.huntersandgates.society.commerce;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.commerce.NpcProcurementRules.*;

class NpcProcurementRulesTest {
    @Test void starterQuoteRequiresBothOffersAndLaborWithinOneQuarterOfWallet(){
        var material=new Offer(new UUID(0,1),20);
        var sticks=new Offer(new UUID(0,2),10);
        var quote=new Plan(NpcCraftRules.Recipe.IRON_SWORD,material,sticks,40);
        assertNull(choose(279,List.of(quote)));
        assertEquals(quote,choose(280,List.of(quote)));
        assertNull(choose(Long.MAX_VALUE,List.of()));
        assertThrows(IllegalArgumentException.class,()->new Plan(NpcCraftRules.Recipe.IRON_SWORD,material,material,40));
        assertThrows(IllegalArgumentException.class,()->new Offer(new UUID(0,1),0));
        assertThrows(IllegalArgumentException.class,()->choose(280,List.of(quote,quote)));
    }

    @Test void randomizedCompleteQuotesAgreeWithIndependentBudgetAndOrderingOracle(){
        var rng=new Random(31638);
        for(int n=0;n<200_000;n++){
            long wallet=rng.nextLong(0,12_000_000_000_001L);
            var plans=new ArrayList<Plan>();
            Plan expected=null;
            var stick=new Offer(new UUID(0,0),rng.nextLong(1,CommerceRules.MAX_PRICE+1));
            for(var recipe:NpcCraftRules.Recipe.values())if(rng.nextBoolean()){
                var p=new Plan(recipe,new Offer(new UUID(0,1+recipe.ordinal()),
                        rng.nextLong(1,CommerceRules.MAX_PRICE+1)),stick,rng.nextLong(1,CommerceRules.MAX_PRICE+1));
                plans.add(p);
                if(p.total()*4<=wallet&&(expected==null||p.total()<expected.total()
                        ||p.total()==expected.total()&&p.recipe().ordinal()>expected.recipe().ordinal()))expected=p;
            }
            Collections.shuffle(plans,rng);
            assertEquals(expected,choose(wallet,plans));
            var a=new Offer(new UUID(0,1),rng.nextLong(1,10));
            var b=new Offer(new UUID(0,2),rng.nextLong(1,10));
            assertEquals(a.price()<=b.price()?a:b,cheaper(a,b));
            assertEquals(cheaper(a,b),cheaper(b,a));
        }
        var max=new Plan(NpcCraftRules.Recipe.DIAMOND,new Offer(new UUID(0,1),CommerceRules.MAX_PRICE),
                new Offer(new UUID(0,2),CommerceRules.MAX_PRICE),CommerceRules.MAX_PRICE);
        assertNull(choose(max.total()*4-1,List.of(max)));
        assertEquals(max,choose(max.total()*4,List.of(max)));
        assertEquals(max,choose(Long.MAX_VALUE,List.of(max)));
    }
}
