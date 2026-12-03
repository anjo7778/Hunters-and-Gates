package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.equipment.WorkshopSupplyCatalog;
import java.util.*;

/** Read-only, deterministic procurement proposals over actual finite listings.
 * A proposal is not a reservation and never authorizes creating an item. */
final class WorkshopSupplySelection {
    record Offer(UUID lot,String item,int count,long price,boolean local){
        Offer{
            Objects.requireNonNull(lot);Objects.requireNonNull(item);
            if(!WorkshopSupplyCatalog.supply(item)||count<1||count>64||price<1||price>CommerceState.MAX_PRICE
                    ||WorkshopSupplyCatalog.pattern(item)&&count!=1)
                throw new IllegalArgumentException("Invalid reviewed supply offer");
        }
    }
    record Plan(NativeStationWorkPlan.Stage stage,List<Offer> offers,long price,int missing,boolean fuelNeeded){
        Plan{offers=List.copyOf(offers);}
    }
    static Map<String,Integer> needs(NativeStationWorkPlan.Stage stage,boolean fuel){
        var result=new TreeMap<String,Integer>();
        for(var input:stage.inputs())result.merge(input,1,Integer::sum);
        if(stage.pattern()!=null)result.merge(stage.pattern(),1,Integer::sum);
        if(fuel)result.merge(WorkshopSupplyCatalog.FUEL,1,Integer::sum);
        return result;
    }
    static List<Plan> plans(List<NativeStationWorkPlan.Stage> qualified,Map<String,Integer> stock,
                            List<Offer> offers,long budget,String mode,int mana,boolean canFuel){
        if(budget<0||mana<0)return List.of();
        var byItem=new HashMap<String,List<Offer>>();
        for(var offer:offers)byItem.computeIfAbsent(offer.item(),ignored->new ArrayList<>()).add(offer);
        var offerOrder=Comparator.comparing((Offer o)->!o.local())
            .thenComparingLong(Offer::price).thenComparingInt(Offer::count).thenComparing(Offer::lot);
        byItem.values().forEach(l->l.sort(offerOrder));
        var candidates=new ArrayList<Plan>();
        for(var stage:qualified){
            boolean fuel=mana<stage.mana();
            if(fuel&&!canFuel)continue;
            var selected=new ArrayList<Offer>();long total=0;int missing=0;boolean possible=true;
            for(var need:needs(stage,fuel).entrySet()){
                int deficit=Math.max(0,need.getValue()-Math.max(0,stock.getOrDefault(need.getKey(),0)));
                missing+=deficit;
                if(deficit==0)continue;
                for(var offer:byItem.getOrDefault(need.getKey(),List.of())){
                    if(offer.price()>budget-total)continue;
                    // Do not buy a huge surplus for a small job. The seller's
                    // exact whole lot is purchased or left alone.
                    if(offer.count()>Math.max(4,need.getValue()*2))continue;
                    total+=offer.price();selected.add(offer);deficit-=offer.count();
                    if(deficit<=0)break;
                }
                if(deficit>0){possible=false;break;}
            }
            if(possible)candidates.add(new Plan(stage,selected,total,missing,fuel));
        }
        // Finish an already supplied route first; otherwise favor the
        // smallest deficit, modest total cost and the current native mode.
        candidates.sort(Comparator.comparingInt((Plan p)->p.offers().size())
            .thenComparingInt(Plan::missing).thenComparingLong(Plan::price)
            .thenComparing(p->!p.stage().mode().equals(mode))
            .thenComparing(p->p.stage().recipe().contains("/shaping/")||p.stage().recipe().contains("/preparation/"))
            .thenComparing(p->p.stage().recipe()));
        return List.copyOf(candidates);
    }
    private WorkshopSupplySelection(){}
}
