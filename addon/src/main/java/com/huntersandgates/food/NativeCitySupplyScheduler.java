package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.economy.CitySupplySchedule;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodDispatchSchedule;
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
    private static final Map<MinecraftServer,FoodDispatchSchedule> DISPATCH=new WeakHashMap<>();
    private NativeCitySupplyScheduler(){}
    static boolean enabled(){return ENABLED;}
    static boolean enabled(FoodSavedData saved){return ENABLED||saved!=null&&saved.citySupplyActivated();}
    static void clear(MinecraftServer server){CURSORS.remove(server);DISPATCH.remove(server);}

    /** Internal Food deliveries used to reserve the returning worker before
     * the slower City scheduler could observe a free body at its dock. Give
     * an actually funded City order one turn, then allow an internal order.
     * The original courier still has to walk home and pass native admission.
     * No intent is saved as cargo and no absent/closed/unfunded route can hold
     * the worker. Existing shipments are never interrupted. */
    static boolean yieldInternal(MinecraftServer server,FoodSavedData saved,FoodEconomy.WorkerView worker){
        if(saved==null||!saved.healthy()||!saved.settings().enabled()||!enabled(saved)
                ||worker==null||!worker.onDuty()||worker.role()!=FoodEconomy.WorkerRole.DRIVER)return false;
        var schedule=DISPATCH.computeIfAbsent(server,ignored->new FoodDispatchSchedule());
        if(!schedule.yieldInternal(worker.id(),true))return dispatchObservation(server,saved,worker,false,"previous_city_turn");
        var city=SocietyServices.publishedCityState(server).orElse(null);
        if(city==null)return dispatchObservation(server,saved,worker,false,"no_published_city");
        var level=server.overworld();var food=saved.economy();
        String reason="no_bound_city";
        for(var business:city.businesses()){
            if(!worker.businessId().equals(business.finiteFoodSupplier())||food.pendingCitySupply(business.facility())!=null)continue;
            var route=localRoute(level,saved,city,business.facility(),worker.businessId());
            if(route==null||!route.operational(level,saved,city)){reason="route_unavailable";continue;}
            reason="no_funded_food_offer";
            for(var entry:city.foodSupplyDemand(business.facility()).entrySet()){
                for(int quantity=entry.getValue();quantity>0;quantity--){
                    var offer=food.quoteCitySupply(worker.businessId(),business.facility(),FoodRuntime.position(level,route.destination()),
                            entry.getKey().item(),quantity,business.cash(),worker.id()::equals);
                    if(offer!=null){
                        var intake=city.quoteFoodIntake(com.huntersandgates.food.economy.CitySupplyCoordinator.receipt(offer.manifest()),
                                CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY);
                        if(intake==CityLifeState.FoodIntakeResult.ACCEPTED)return dispatchObservation(server,saved,worker,true,"funded_city_offer");
                        reason="receiver_"+intake.name();
                    }
                }
            }
        }
        return dispatchObservation(server,saved,worker,false,reason);
    }
    /** Observation only in the existing explicit generated-world proof. No
     * registration, path request, ledger write or new dispatch opportunity. */
    private static boolean dispatchObservation(MinecraftServer server,FoodSavedData saved,FoodEconomy.WorkerView worker,boolean hold,String reason){
        if(!Boolean.getBoolean("huntersgates.cityFoodSupplyProof"))return hold;
        try{
            var source=saved.economy().business(worker.businessId());
            if(source==null||source.kind()!=FoodEconomy.BusinessKind.WAREHOUSE&&source.kind()!=FoodEconomy.BusinessKind.AGRICULTURAL_CENTER)return hold;
            var row=new java.util.LinkedHashMap<String,Object>();row.put("scope","OBSERVATION_ONLY_NO_ACCEPTANCE");
            row.put("tick",server.overworld().getGameTime());row.put("food_clock",saved.economy().now());row.put("driver",worker.id());
            row.put("supplier",worker.businessId());row.put("hold_internal",hold);row.put("reason",reason);row.put("source_stock",source.stock());
            var actor=FoodWorldActors.loaded(server.overworld(),worker.id());row.put("body",actor==null?null:actor.position().toString());
            var city=SocietyServices.publishedCityState(server).orElse(null);
            if(city!=null)row.put("stores",city.businesses().stream().filter(b->worker.businessId().equals(b.finiteFoodSupplier()))
                    .map(b->java.util.Map.of("facility",b.facility(),"cash",b.cash(),"demand",city.foodSupplyDemand(b.facility()))).toList());
            com.mojang.logging.LogUtils.getLogger().info("HG_CITY_DISPATCH_OBSERVATION {}",new com.google.gson.Gson().toJson(row));
        }catch(RuntimeException unavailable){com.mojang.logging.LogUtils.getLogger().info("HG_CITY_DISPATCH_OBSERVATION read_failure={}",unavailable.getClass().getSimpleName());}
        return hold;
    }
    /** One immutable visit snapshot. Native enrollment, current deficits,
     * ordinary balances and commissioned local endpoints authorize priority;
     * no order, cargo, clock, reserve or account is changed here. */
    static com.huntersandgates.food.economy.FoodDemandPriority fundedDemand(MinecraftServer server,FoodSavedData saved){
        var food=saved.economy();var wanted=new java.util.LinkedHashMap<String,com.huntersandgates.food.economy.FoodDemandPriority.Need>();
        if(!enabled(saved)||!saved.healthy()||!saved.settings().enabled())return new com.huntersandgates.food.economy.FoodDemandPriority(food,java.util.List.of());
        var city=SocietyServices.publishedCityState(server).orElse(null);
        if(city==null)return new com.huntersandgates.food.economy.FoodDemandPriority(food,java.util.List.of());
        var level=server.overworld();var producers=new java.util.HashMap<String,Set<String>>();
        for(var store:city.businesses()){
            String supplier=store.finiteFoodSupplier();if(supplier==null)continue;
            var route=localRoute(level,saved,city,store.facility(),supplier);
            if(route==null||!route.operational(level,saved,city))continue;
            var source=food.business(supplier);
            if(source==null||source.kind()!=FoodEconomy.BusinessKind.WAREHOUSE&&source.kind()!=FoodEconomy.BusinessKind.AGRICULTURAL_CENTER)continue;
            var members=producers.computeIfAbsent(supplier,ignored->{
                for(var district:saved.districts)if(district.commissioned&&district.dimension.equals(source.position().dimension())
                        &&district.plan().sites().stream().anyMatch(site->site.id().equals(supplier)))
                    return district.plan().sites().stream().filter(site->food.business(site.id())!=null)
                            .map(FoodDistrictPlan.Site::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
                return Set.of();
            });
            if(members.isEmpty())continue;
            var pending=food.pendingCitySupply(store.facility());
            for(var entry:city.foodSupplyDemand(store.facility()).entrySet()){
                String commodity=entry.getKey().item();var item=food.food(commodity);
                if(item==null||!food.itemAvailable(commodity)||pending!=null&&pending.commodity().equals(commodity))continue;
                int quantity=(int)Math.min(entry.getValue(),store.cash()/item.wholesalePrice());
                if(quantity<1||food.fundedIncomingNeed(supplier,commodity,quantity)<1)continue;
                String key=supplier+"/"+commodity;
                var prior=wanted.get(key);
                if(prior==null||quantity>prior.quantity())wanted.put(key,new com.huntersandgates.food.economy.FoodDemandPriority.Need(supplier,members,commodity,quantity));
                if(wanted.size()>=4096)break;
            }
            if(wanted.size()>=4096)break;
        }
        return new com.huntersandgates.food.economy.FoodDemandPriority(food,java.util.List.copyOf(wanted.values()));
    }
    static boolean yieldProcurement(MinecraftServer server,com.huntersandgates.food.economy.FoodDemandPriority demand,
                                    FoodEconomy.WorkerView worker,String destination,String commodity){
        return DISPATCH.computeIfAbsent(server,ignored->new FoodDispatchSchedule()).yieldInternal(worker.id(),true)
                &&demand.yieldUnrelated(worker,destination,commodity);
    }
    static void procurementDispatched(MinecraftServer server,java.util.UUID driver){
        DISPATCH.computeIfAbsent(server,ignored->new FoodDispatchSchedule()).cityDispatched(driver);
    }
    static void internalDispatched(MinecraftServer server,java.util.UUID driver){
        DISPATCH.computeIfAbsent(server,ignored->new FoodDispatchSchedule()).internalDispatched(driver);
    }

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
            if(candidate!=null){
                var enrolledResult=NativeCitySupplyEnrollment.enrollAutomatic(level,saved,owner,city,candidate);
                if(Boolean.getBoolean("huntersgates.cityFoodSupplyProof"))com.mojang.logging.LogUtils.getLogger().info(
                        "HG_CITY_ENROLLMENT_OBSERVATION tick={} store={} result={} message={}",now,selected,enrolledResult.ok(),enrolledResult.message());
            }else if(Boolean.getBoolean("huntersgates.cityFoodSupplyProof"))com.mojang.logging.LogUtils.getLogger().info(
                    "HG_CITY_ENROLLMENT_OBSERVATION tick={} store={} result=false message=no_operational_local_candidate",now,selected);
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
        var reserved=food.pendingCitySupply(selected);
        if(manifest==null&&reserved!=null)food.shipments().stream().filter(s->s.id().equals(reserved.shipmentId())).findFirst()
                .ifPresent(s->DISPATCH.computeIfAbsent(server,ignored->new FoodDispatchSchedule()).cityDispatched(s.courier()));
    }
}
