package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState;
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

/** Bounded local supply using original Food and Society owners. Saved automatic
 * policy permits selecting an existing commissioned source for an eligible
 * shop. Existing explicit bindings remain one-way; no route creates cargo,
 * currency, chunks or endpoints. Regional freight has a separate lifecycle. */
final class NativeCitySupplyScheduler {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.cityFoodLocalPilot");
    private static final Map<MinecraftServer,CitySupplySchedule> CURSORS=new WeakHashMap<>();
    private NativeCitySupplyScheduler(){}
    static boolean enabled(){return ENABLED;}
    static boolean enabled(FoodSavedData saved){return ENABLED||saved!=null&&saved.citySupplyActivated();}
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
        return city!=null&&city.hasFiniteFoodSupplier(destination,supplier)?candidateRoute(level,saved,city,destination,supplier):null;
    }
    /** Exact mapping only. Prospective enrollment does not grant scheduling authority. */
    static LocalRoute candidateRoute(ServerLevel level,FoodSavedData saved,CityLifeState city,String destination,String supplier){
        if(level==null||saved==null||!saved.healthy()||city==null||destination==null||supplier==null)return null;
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
        if(!enabled(saved)||server==null||!server.isSameThread()||saved==null||!saved.healthy()||!saved.settings().enabled())return;
        var owner=SocietyServices.publishedNativeOwner(server).orElse(null);
        var city=SocietyServices.publishedCityState(server).orElse(null);
        if(owner==null||city==null)return;
        // FoodRuntime calls this every 20 ticks. Do not scan the city list
        // on all those calls; the cursor also prevents duplicated visits.
        if(now%CitySupplySchedule.INTERVAL_TICKS!=0)return;
        var enrolled=city.businesses().stream().filter(b->b.finiteFoodSupplier()!=null
                ||saved.automaticCitySupply()&&city.property(b.facility())!=null
                    &&Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(city.property(b.facility()).kind()))
                .map(CityLifeState.Business::facility).toList();
        var selected=CURSORS.computeIfAbsent(server,ignored->new CitySupplySchedule()).next(now,enrolled).orElse(null);
        if(selected==null)return;
        var business=city.business(selected);if(business==null)return;
        String supplier=business.finiteFoodSupplier();
        var level=server.overworld();
        if(supplier==null){
            // A single selected shop gets one bounded search; never switch an
            // existing binding to an apparently closer or better stocked source.
            var candidate=saved.economy().businesses().stream()
                    .filter(b->city.mayBindFiniteFoodSupplier(selected,b.id()))
                    .map(b->candidateRoute(level,saved,city,selected,b.id()))
                    .filter(java.util.Objects::nonNull).filter(r->r.operational(level,saved,city))
                    .min(java.util.Comparator.comparingDouble((LocalRoute r)->r.site().loadingDock().distSqr(r.destination()))
                            .thenComparing(LocalRoute::supplier)).orElse(null);
            if(candidate!=null)NativeCitySupplyEnrollment.enrollAutomatic(level,saved,owner,city,candidate);
            return; // Enrollment never creates a shipment in the same visit.
        }
        var route=localRoute(level,saved,city,selected,supplier);
        if(route==null)return;
        var food=saved.economy();
        var manifest=food.pendingCitySupply(selected);
        boolean operational=route.operational(level,saved,city);
        Set<java.util.UUID> drivers=Set.of();
        if(manifest==null&&operational&&!city.foodSupplyDemand(selected).isEmpty()){
            var source=food.business(supplier);
            drivers=source.workers().stream().filter(w->w.role()==FoodEconomy.WorkerRole.DRIVER&&w.onDuty())
                    .map(FoodEconomy.WorkerView::id).filter(id->!FoodCollectionTeams.busy(saved,id)
                            &&FoodWorldActors.cityCourierAtDock(level,id,supplier,route.site().loadingDock(),route.destination())).collect(java.util.stream.Collectors.toSet());
        }
        // Existing cargo and a previous paid acknowledgement get their
        // bounded persistence visit even when no fresh delivery can operate.
        if(manifest==null&&food.latestCitySupplyAcknowledgement(selected)==null&&drivers.isEmpty())return;
        NativeCitySupplySettlement.visitMapped(level,level.getDataStorage(),saved,owner,selected,supplier,
                FoodRuntime.position(level,route.destination()),operational,drivers::contains);
    }
}
