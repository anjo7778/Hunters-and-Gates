package com.huntersandgates.society.commerce;

import java.util.*;

/** A starter procurement quote is advice, not a reservation or a guarantee of future auctions. */
public final class NpcProcurementRules {
    public record Offer(UUID lot,long price){
        public Offer{Objects.requireNonNull(lot);if(price<1||price>CommerceRules.MAX_PRICE)throw new IllegalArgumentException("Invalid bid");}
    }
    public record Plan(NpcCraftRules.Recipe recipe,Offer material,Offer sticks,long labor){
        public Plan{
            Objects.requireNonNull(recipe);Objects.requireNonNull(material);Objects.requireNonNull(sticks);
            if(material.lot().equals(sticks.lot())||labor<1||labor>CommerceRules.MAX_PRICE)throw new IllegalArgumentException("Invalid starter quote");
        }
        public long total(){return material.price()+sticks.price()+labor;}
    }
    private NpcProcurementRules(){}
    public static Offer cheaper(Offer a,Offer b){
        if(a==null)return b;if(b==null)return a;
        return a.price()<b.price()||a.price()==b.price()&&a.lot().compareTo(b.lot())<=0?a:b;
    }
    /** Compare all available complete ordinary recipes; only the first bid will be placed. */
    public static Plan choose(long wallet,List<Plan> plans){
        Objects.requireNonNull(plans);
        if(wallet<0||plans.size()>NpcCraftRules.Recipe.values().length)return null;
        var seen=EnumSet.noneOf(NpcCraftRules.Recipe.class);Plan best=null;
        for(var p:plans){
            Objects.requireNonNull(p);
            if(!seen.add(p.recipe()))throw new IllegalArgumentException("Duplicate recipe quote");
            if(p.total()>wallet/4)continue;
            if(best==null||p.total()<best.total()||p.total()==best.total()&&p.recipe().ordinal()>best.recipe().ordinal())best=p;
        }
        return best;
    }
}
