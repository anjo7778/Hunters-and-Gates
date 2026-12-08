package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.CitySupplySchedule;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Disabled-by-default development pilot. Only explicitly enrolled stores
 * participate, and at most one store is visited per 200 native ticks.
 * No automatic enrollment, synthetic supplier, path creation, chunk ticket
 * or new currency/stock owner. Long-distance freight is not qualified here. */
final class NativeCitySupplyScheduler {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityFoodLocalPilot");
    private static final Map<MinecraftServer,CitySupplySchedule> CURSORS=new WeakHashMap<>();
    private NativeCitySupplyScheduler(){}
    static boolean enabled(){return ENABLED;}
    static void clear(MinecraftServer server){CURSORS.remove(server);}

    record LocalRoute(String destinationId,String supplier,FoodDistrictPlan.Site site,BlockPos destination){
        boolean operational(ServerLevel level,FoodSavedData saved,CityLifeState city){
            var property=city.property(destinationId);
            var source=saved.economy.business(supplier);
            return property!=null&&source!=null&&source.open()
                    &&!property.locked()&&!property.listed()&&property.renter()==null
                    &&!city.ordinaryRetailRepairPending(destinationId)&&InfrastructureServer.isReady(level,destinationId)
                    &&FoodProductionSites.ready(level,site)&&FoodDistrictBuilder.walkable(level,site.loadingDock())
                    &&FoodDistrictBuilder.walkable(level,destination);
        }
    }

    /** Shared exact endpoint mapping for the scheduler and original courier
     * gate. Identity is independent of temporary operational closures. */
    static LocalRoute localRoute(ServerLevel level,FoodSavedData saved,CityLifeState city,String destination,String supplier){
        if(level==null||saved==null||!saved.healthy()||city==null||destination==null||supplier==null
                ||!city.hasFiniteFoodSupplier(destination,supplier))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint()))return null;
        var property=city.property(destination);var facility=plan.facility(destination).orElse(null);
        var source=saved.economy.business(supplier);
        if(property==null||facility==null||city.business(destination)==null
                ||!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(property.kind())
                ||!facility.kind().name().equals(property.kind())||property.country()!=facility.countryId()||property.city()!=facility.cityId()
                ||source==null||source.kind()!=FoodEconomy.BusinessKind.WAREHOUSE&&source.kind()!=FoodEconomy.BusinessKind.AGRICULTURAL_CENTER)return null;
        String dimension=level.dimension().location().toString();
        if(!dimension.equals(source.position().dimension()))return null;
        FoodDistrictPlan.Site site=null;
        for(var district:saved.districts)if(district.commissioned&&dimension.equals(district.dimension))
            for(var candidate:district.plan().sites())if(candidate.id().equals(supplier)){
                if(site!=null)return null;
                site=candidate;
            }
        if(site==null||!source.kind().name().equals(site.kind())
                ||!source.position().equals(FoodRuntime.position(level,site.counter())))return null;
        var door=facility.entrance();double distance=site.loadingDock().distSqr(door);
        if(distance<=9||distance>FoodWorldActors.MAX_CITY_WALK*FoodWorldActors.MAX_CITY_WALK)return null;
        return new LocalRoute(destination,supplier,site,door);
    }

    static void advance(MinecraftServer server,FoodSavedData saved,long now){
        if(!ENABLED||server==null||!server.isSameThread()||saved==null||!saved.healthy()||!saved.settings().enabled())return;
        var owner=SocietyServices.publishedNativeOwner(server).orElse(null);
        var city=SocietyServices.publishedCityState(server).orElse(null);
        if(owner==null||city==null)return;
        // FoodRuntime calls this every 20 ticks. Do not scan the city list
        // on all those calls; the cursor also prevents duplicated visits.
        if(now%CitySupplySchedule.INTERVAL_TICKS!=0)return;
        var enrolled=city.businesses().stream().filter(b->b.finiteFoodSupplier()!=null).map(CityLifeState.Business::facility).toList();
        var selected=CURSORS.computeIfAbsent(server,ignored->new CitySupplySchedule()).next(now,enrolled).orElse(null);
        if(selected==null)return;
        var business=city.business(selected);if(business==null)return;
        String supplier=business.finiteFoodSupplier();
        var level=server.overworld();
        var route=localRoute(level,saved,city,selected,supplier);
        if(route==null)return;
        var food=saved.economy();
        var manifest=food.pendingCitySupply(selected);
        var authority=CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY;
        if(manifest!=null){
            if(!supplier.equals(manifest.source())||!manifest.position().equals(FoodRuntime.position(level,route.destination())))return;
            var status=food.shipments().stream().filter(s->s.id().equals(manifest.shipmentId())).findFirst().orElse(null);
            if(status==null)return;
            // Native movement already owns the transit phase. Only admission
            // save retry or receipt settlement warrants a full checkpoint visit.
            if(status.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP
                    &&status.status()!=FoodEconomy.ShipmentStatus.WAITING_FOR_CITY_RECEIPT)return;
            boolean applied=CitySupplyCoordinator.receiverEvidence(city,CitySupplyCoordinator.receipt(manifest))
                    ==CitySupplyRecovery.Receiver.APPLIED;
            if(!applied&&!route.operational(level,saved,city))return;
            NativeCitySupplySettlement.advance(level,level.getDataStorage(),saved,owner,manifest,authority,true);
            return;
        }
        if(!route.operational(level,saved,city))return;
        // No needless disk flush for a full store or absent driver. A paid
        // previous acknowledgement is still checked in admit before any order.
        if(city.foodSupplyDemand(selected).isEmpty())return;
        var source=food.business(supplier);
        var drivers=source.workers().stream().filter(w->w.role()==FoodEconomy.WorkerRole.DRIVER&&w.onDuty())
                .map(FoodEconomy.WorkerView::id).filter(id->!FoodCollectionTeams.busy(saved,id)
                        &&FoodWorldActors.cityCourierAtDock(level,id,supplier,route.site().loadingDock(),route.destination())).collect(java.util.stream.Collectors.toSet());
        if(drivers.isEmpty())return;
        NativeCitySupplySettlement.admit(level,level.getDataStorage(),saved,owner,selected,supplier,
                FoodRuntime.position(level,route.destination()),true,drivers::contains);
    }
}
