package com.huntersandgates.food.economy;

import java.util.List;
import java.util.Set;

/** One read-only native-visit snapshot of actual funded downstream requests.
 * Existing Food accounts, reserves, recipes and shipments remain sole owners. */
public final class FoodDemandPriority {
    private static final Set<String> STAPLES=Set.of("minecraft:bread","minecraft:apple","minecraft:baked_potato","minecraft:cooked_beef");
    public record Need(String destination,Set<String> producers,String commodity,int quantity){
        public Need{
            if(destination==null||destination.isBlank()||destination.length()>160||producers==null||producers.isEmpty()||producers.size()>19
                    ||!STAPLES.contains(commodity)||quantity<1||quantity>8)throw new IllegalArgumentException("Invalid funded Food demand");
            producers=Set.copyOf(producers);
            if(producers.stream().anyMatch(id->id==null||id.isBlank()||id.length()>160))
                throw new IllegalArgumentException("Invalid Food producer set");
        }
    }
    private final FoodEconomy economy;
    private final List<Need> needs;
    public FoodDemandPriority(FoodEconomy economy,List<Need> needs){
        if(economy==null||needs==null||needs.size()>4096)throw new IllegalArgumentException("Invalid priority snapshot");
        this.economy=economy;this.needs=List.copyOf(needs);
    }
    public int incoming(String destination,String commodity){
        return needs.stream().anyMatch(n->n.destination().equals(destination)&&n.commodity().equals(commodity)
                &&economy.fundedIncomingNeed(destination,commodity,n.quantity())>0)?1:0;
    }
    public int production(FoodEconomy.BusinessView producer,FoodCatalog.Recipe recipe){
        if(producer==null||recipe==null)return 0;
        for(var n:needs){
            if(!n.producers().contains(producer.id())||!recipe.outputs().containsKey(n.commodity()))continue;
            int missing=economy.fundedIncomingNeed(n.destination(),n.commodity(),n.quantity());
            long available=n.producers().stream().filter(id->!id.equals(n.destination())).mapToLong(id->economy.exportableStock(id,n.commodity())).sum();
            if(missing>available)return 1;
        }
        return 0;
    }
    public boolean yieldUnrelated(FoodEconomy.WorkerView worker,String destination,String commodity){
        if(worker==null)return false;
        for(var n:needs)if(n.producers().contains(worker.businessId())&&economy.fundedIncomingNeed(n.destination(),n.commodity(),n.quantity())>0
                &&economy.canOfferInternal(worker.businessId(),n.destination(),n.commodity(),worker.id())
                &&(!n.destination().equals(destination)||!n.commodity().equals(commodity)))return true;
        return false;
    }
    public boolean selected(String source,String destination,String commodity){
        return needs.stream().anyMatch(n->n.producers().contains(source)&&n.destination().equals(destination)&&n.commodity().equals(commodity));
    }
}
