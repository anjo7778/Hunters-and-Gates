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
        if(budget<0||mana<0||offers.size()>CommerceState.MAX_LOTS)return List.of();
        var byItem=new HashMap<String,List<Offer>>();
        var identities=new HashSet<UUID>();
        for(var offer:offers){
            if(!identities.add(offer.lot()))return List.of();
            byItem.computeIfAbsent(offer.item(),ignored->new ArrayList<>()).add(offer);
        }
        var offerOrder=Comparator.comparing((Offer o)->!o.local())
            .thenComparingLong(Offer::price).thenComparingInt(Offer::count).thenComparing(Offer::lot);
        byItem.values().forEach(l->l.sort(offerOrder));
        var candidates=new ArrayList<Plan>();
        // A native stage has at most 64 declared ingredients plus a pattern
        // and one fuel unit. Reuse bounded whole-lot calculations across
        // catalogue stages with identical material requirements.
        var cheapest=new HashMap<Need,Optional<Bundle>>();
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
            if(!possible){
                // Local-first remains the preferred policy when the entire
                // route is affordable. Otherwise recover a genuinely
                // affordable complete combination, not a speculative partial
                // purchase that strands the specialist's funds.
                selected.clear();total=0;missing=0;possible=true;
                for(var need:needs(stage,fuel).entrySet()){
                    int deficit=Math.max(0,need.getValue()-Math.max(0,stock.getOrDefault(need.getKey(),0)));
                    missing+=deficit;
                    if(deficit==0)continue;
                    var key=new Need(need.getKey(),deficit,Math.max(4,need.getValue()*2));
                    var bundle=cheapest.computeIfAbsent(key,k->minimumBundle(k,byItem.getOrDefault(k.item(),List.of()),budget)).orElse(null);
                    if(bundle==null||bundle.price()>budget-total){possible=false;break;}
                    total+=bundle.price();
                    selected.addAll(bundle.offers());
                }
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
    private record Need(String item,int deficit,int maximumLot){}
    private record Bundle(long price,int size,int remote,Offer tail,Bundle previous){
        List<Offer> offers(){
            var result=new ArrayList<Offer>(size);
            for(Bundle b=this;b.tail()!=null;b=b.previous())result.add(b.tail());
            Collections.reverse(result);return List.copyOf(result);
        }
        Bundle plus(Offer offer){
            return new Bundle(price+offer.price(),size+1,remote+(offer.local()?0:1),offer,this);
        }
    }
    /** Bounded 0/1 whole-lot knapsack. Quantities saturate at the actual
     * deficit; descending transitions prohibit reusing an offered lot.
     * Price wins, then fewer remote lots, then fewer total lots. Equal
     * alternatives retain the first in the stable, sorted offer order. */
    private static Optional<Bundle> minimumBundle(Need need,List<Offer> ordered,long budget){
        if(need.deficit()<1||need.deficit()>65)return Optional.empty();
        Bundle[] best=new Bundle[need.deficit()+1];
        best[0]=new Bundle(0,0,0,null,null);
        for(var offer:ordered){
            if(offer.count()>need.maximumLot()||offer.price()>budget)continue;
            for(int quantity=need.deficit()-1;quantity>=0;quantity--){
                var previous=best[quantity];
                if(previous==null||offer.price()>budget-previous.price())continue;
                int reached=Math.min(need.deficit(),quantity+offer.count());
                var existing=best[reached];
                long price=previous.price()+offer.price();
                int remote=previous.remote()+(offer.local()?0:1),size=previous.size()+1;
                if(existing==null||price<existing.price()
                        ||price==existing.price()&&(remote<existing.remote()
                        ||remote==existing.remote()&&size<existing.size()))
                    best[reached]=previous.plus(offer);
            }
        }
        return Optional.ofNullable(best[need.deficit()]);
    }
    private WorkshopSupplySelection(){}
}
