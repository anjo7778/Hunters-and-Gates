package com.huntersandgates.food;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.NativeParkingAccess;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.citylife.FiniteGoodsSupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyAdmission;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.economy.FoodFiniteGoodsSource;
import com.huntersandgates.food.economy.RegionalDispatchWindow;
import com.huntersandgates.food.economy.RegionalShipment;
import com.huntersandgates.food.economy.RegionalShipment.CargoPhase;
import com.huntersandgates.food.economy.RegionalShipment.DriverLeg;
import com.huntersandgates.food.economy.RegionalSupplyRoute;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodRegionalCourierRoute;
import com.huntersandgates.food.world.FoodRegionalTransfer;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.BusinessFreightManifest;
import com.huntersandgates.transport.service.FoodFreightBooking;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Original Food cargo, original CityLife employees and original native road
 * tickets, joined by explicit physical handoffs and completed primary saves.
 * With no explicitly enrolled route this adapter performs no work. */
public final class NativeRegionalFoodFreight {
    private static final Map<MinecraftServer,Integer> ACTIVE_CURSOR=new WeakHashMap<>(),ROUTE_CURSOR=new WeakHashMap<>();
    private static final Map<MinecraftServer,RegionalDispatchWindow> DISPATCH_WINDOWS=new WeakHashMap<>();
    // Ephemeral authorizations, reconstructed only from independent primary
    // checkpoints. These contain no goods, money, sequence or durable state.
    private static final Map<MinecraftServer,Map<UUID,RegionalShipment>> VERIFIED=new WeakHashMap<>();
    private NativeRegionalFoodFreight(){}
    private record Context(ServerLevel level,FoodSavedData food,CityLifeState city,TransportState transport,
                           InfrastructurePlan plan,RegionalSupplyCheckpoint checkpoint){}
    private record Mapping(FoodSavedData.District district,FoodDistrictPlan.Site source,
                           InfrastructurePlan.Facility origin,InfrastructurePlan.Facility destination,
                           InfrastructurePlan.Facility shop){}

    public static void clear(MinecraftServer server){ACTIVE_CURSOR.remove(server);ROUTE_CURSOR.remove(server);VERIFIED.remove(server);DISPATCH_WINDOWS.remove(server);}
    /** Read-only exclusion for one new competing local dispatch. No effect on
     * an existing shipment, production, wages or native walking. */
    static boolean localDispatchAllowed(MinecraftServer server,String supplier,UUID driver){
        var window=DISPATCH_WINDOWS.get(server);
        return window==null||!window.holdsLocal(server.overworld().getGameTime(),supplier,driver);
    }
    private static Context context(MinecraftServer server){
        if(server==null||!server.isSameThread()||!ModList.get().isLoaded("hunter_society")||!ModList.get().isLoaded("automobility"))return null;
        var food=FoodRuntime.existingData(server);var city=SocietyServices.publishedCityState(server).orElse(null);
        var level=server.overworld();var plan=InfrastructureServer.planFor(level).orElse(null);
        var checkpoint=RegionalSupplyCheckpoint.existing(level,food);var transport=TransportService.state(server);
        return food==null||!food.healthy()||city==null||transport==null||plan==null||!plan.nativePlan()
                ||!plan.fingerprint().equals(city.infrastructureFingerprint())||checkpoint==null?null:
                new Context(level,food,city,transport,plan,checkpoint);
    }
    private static BlockPos block(FoodEconomy.Position p){return new BlockPos(p.x(),p.y(),p.z());}
    private static BlockPos service(InfrastructurePlan.Facility f){
        var p=f.servicePosition();return new BlockPos((int)Math.floor(p.x),(int)Math.ceil(p.y),(int)Math.floor(p.z));
    }
    private static CityLifeState.Good good(String item){
        for(var good:CityLifeState.Good.values())if(good.item().equals(item))return good;return null;
    }
    private static RegionalSupplyRoute candidate(Context c,String destination,String supplier,String originParking,
                                                  String destinationParking,long maximumFare,String commodity){
        if(c==null||destination==null||supplier==null||maximumFare<0||maximumFare>TransportState.MAX_MONEY
                ||!Set.of("food","minecraft:paper","minecraft:book","minecraft:stick").contains(commodity))return null;
        var source=c.food.economy().business(supplier);var property=c.city.property(destination);
        var shop=c.plan.facility(destination).orElse(null);var origin=c.plan.facility(originParking).orElse(null);
        var terminal=c.plan.facility(destinationParking).orElse(null);var item=good(commodity);
        if(source==null||source.kind()!=FoodEconomy.BusinessKind.WAREHOUSE&&source.kind()!=FoodEconomy.BusinessKind.AGRICULTURAL_CENTER
                ||property==null||shop==null||c.city.business(destination)==null||!property.kind().equals(shop.kind().name())
                ||property.country()!=shop.countryId()||property.city()!=shop.cityId()
                ||!commodity.equals("food")&&(item==null||item.foodSupply()||!item.admitted(property.kind()))
                ||commodity.equals("food")&&!Set.of("SHOP","SUPERMARKET","RESTAURANT").contains(property.kind())
                ||origin==null||terminal==null||!origin.nativeParking()||!terminal.nativeParking()||origin.equals(terminal))return null;
        FoodSavedData.District district=null;FoodDistrictPlan.Site site=null;
        for(var d:c.food.districts())if(d.commissioned&&d.dimension.equals("minecraft:overworld")
                &&d.nextBlock==d.plan().placements().size())for(var s:d.plan().sites())if(s.id().equals(supplier)){
            if(site!=null)return null;site=s;district=d;
        }
        if(site==null||!source.kind().name().equals(site.kind())||!source.position().equals(FoodRuntime.position(c.level,site.counter())))return null;
        var transfer=FoodRegionalTransfer.select(district.plan(),site.loadingDock(),service(origin)).orElse(null);
        if(transfer==null||shop.entrance().distSqr(service(terminal))>24*24)return null;
        try{return new RegionalSupplyRoute(c.plan.fingerprint(),district.id,district.fingerprint,supplier,destination,commodity,
                originParking,destinationParking,FoodRuntime.position(c.level,site.loadingDock()),FoodRuntime.position(c.level,transfer),
                FoodRuntime.position(c.level,service(origin)),FoodRuntime.position(c.level,service(terminal)),
                FoodRuntime.position(c.level,shop.entrance()),maximumFare);
        }catch(IllegalArgumentException invalid){return null;}
    }
    private static Mapping mapping(Context c,RegionalSupplyRoute route){
        if(c==null||route==null||!route.equals(candidate(c,route.destination(),route.supplier(),route.originParking(),
                route.destinationParking(),route.maximumFare(),route.commodity())))return null;
        var d=c.food.districts().stream().filter(x->x.id.equals(route.district())).findFirst().orElse(null);
        var site=d==null?null:d.plan().sites().stream().filter(x->x.id().equals(route.supplier())).findFirst().orElse(null);
        return site==null?null:new Mapping(d,site,c.plan.facility(route.originParking()).orElseThrow(),
                c.plan.facility(route.destinationParking()).orElseThrow(),c.plan.facility(route.destination()).orElseThrow());
    }
    private static boolean operational(Context c,RegionalSupplyRoute route,Mapping map){
        if(map==null||!c.food.settings().enabled())return false;
        var property=c.city.property(route.destination());var source=c.food.economy().business(route.supplier());
        return property!=null&&source!=null&&source.open()&&!property.locked()&&!property.listed()&&property.renter()==null
                &&c.city.repairs().stream().noneMatch(job->job.facility().equals(route.destination())&&!job.complete())
                &&InfrastructureServer.isReady(c.level,route.destination())
                &&NativeParkingAccess.ready(c.level,map.origin)&&NativeParkingAccess.ready(c.level,map.destination)
                &&FoodProductionSites.ready(c.level,map.source)&&FoodDistrictBuilder.walkable(c.level,block(route.transfer()))
                &&FoodDistrictBuilder.walkable(c.level,block(route.sourceDock()))&&FoodDistrictBuilder.walkable(c.level,block(route.doorway()));
    }
    public static NativeCitySupplyEnrollment.Result inspect(CommandSourceStack source,String destination,String supplier,
            String originParking,String destinationParking,long maximumFare){
        return enrollOrInspect(source,destination,supplier,originParking,destinationParking,maximumFare,"food",false);
    }
    public static NativeCitySupplyEnrollment.Result enroll(CommandSourceStack source,String destination,String supplier,
            String originParking,String destinationParking,long maximumFare){
        return enrollOrInspect(source,destination,supplier,originParking,destinationParking,maximumFare,"food",true);
    }
    public static NativeCitySupplyEnrollment.Result inspectGoods(CommandSourceStack source,String destination,String supplier,
            String originParking,String destinationParking,long maximumFare,String commodity){
        return enrollOrInspect(source,destination,supplier,originParking,destinationParking,maximumFare,commodity,false);
    }
    public static NativeCitySupplyEnrollment.Result enrollGoods(CommandSourceStack source,String destination,String supplier,
            String originParking,String destinationParking,long maximumFare,String commodity){
        return enrollOrInspect(source,destination,supplier,originParking,destinationParking,maximumFare,commodity,true);
    }
    private static NativeCitySupplyEnrollment.Result result(boolean ok,String message){return new NativeCitySupplyEnrollment.Result(ok,message);}
    private static NativeCitySupplyEnrollment.Result enrollOrInspect(CommandSourceStack source,String destination,String supplier,
            String originParking,String destinationParking,long maximumFare,String commodity,boolean enroll){
        if(!NativeCitySupplyEnrollment.authorized(source))return result(false,"Only the world owner or a dedicated permission-4 operator may enroll regional supply.");
        if(!source.getLevel().dimension().equals(Level.OVERWORLD))return result(false,"Regional supply uses the original Overworld owners.");
        var c=context(source.getServer());var route=candidate(c,destination,supplier,originParking,destinationParking,maximumFare,commodity);
        if(route==null)return result(false,"No exact completed producer district, registered receiving business and two native parking terminals form this bounded first/last-mile route.");
        var existing=c.food.economy().regionalRoutes().stream().filter(r->r.key().equals(route.key())).findFirst().orElse(null);
        if(existing!=null&&!existing.equals(route))return result(false,"This destination already has a different immutable regional route. Supplier or terminal rebinding is not supported.");
        boolean ready=operational(c,route,mapping(c,route));
        if(!enroll)return result(true,"Regional route "+route.key()+"; source "+supplier+"; enrolled="+(existing!=null)+"; endpointsReady="+ready
                +"; maximum fare="+maximumFare+". Delivery requires an original paid source driver, original receiving employee, native cargo vehicle and saved primary checkpoints.");
        if(!ready)return result(false,"The source, original terminals or receiving premises are unloaded, closed, obstructed or under repair. No fresh route was admitted.");
        var saved=c.checkpoint.read();
        if(saved==null||!saved.city().infrastructureFingerprint().equals(c.city.infrastructureFingerprint()))
            return result(false,"Both existing primary checkpoints must be readable before enrollment.");
        if(commodity.equals("food")&&(!c.city.mayBindFiniteFoodSupplier(destination,supplier)||!saved.city().mayBindFiniteFoodSupplier(destination,supplier)))
            return result(false,"The food supplier conflicts with the original shop's existing supply authority.");
        if(!commodity.equals("food")){
            var previous=c.city.business(destination).finiteGoodsIntakes().get(good(commodity));
            var savedPrevious=saved.city().business(destination)==null?null:saved.city().business(destination).finiteGoodsIntakes().get(good(commodity));
            if(previous!=null&&!previous.supplier().equals(FoodFiniteGoodsSource.supplier(supplier))
                    ||savedPrevious!=null&&!savedPrevious.supplier().equals(FoodFiniteGoodsSource.supplier(supplier)))
                return result(false,"This commodity is already bound to another original supplier.");
            var admission=admission(route);
            if(admission==null||c.city.finiteGoodsSupplyDemand(admission)<0||saved.city().finiteGoodsSupplyDemand(admission)<0)
                return result(false,"The original business cannot receive this commodity from this supplier.");
        }
        if(!c.food.economy().enrollRegionalRoute(route)||!c.checkpoint.saveFood())
            return result(false,"The exact route is retained for retry, but its original Food primary save is unverified.");
        if(commodity.equals("food")&&(!c.city.bindFiniteFoodSupplier(destination,supplier)||!c.checkpoint.saveSociety()))
            return result(false,"The source route is saved; retry this exact enrollment to finish the original shop's supplier checkpoint.");
        return result(true,"Saved regional route "+route.key()+". The ordinary controller will reserve actual stock and original employees when demand and a native route are available.");
    }

    /** Before physical loading, the owner can send this same cargo and
     * source employee home. An original paid ticket is cancelled/refunded in
     * Society before stock may be restored at the observed source dock. */
    public static NativeCitySupplyEnrollment.Result cancel(CommandSourceStack source,long sequence){
        if(!NativeCitySupplyEnrollment.authorized(source))return result(false,"Only the world owner or a dedicated permission-4 operator may cancel regional supply.");
        var c=context(source.getServer());var s=c==null?null:c.food.economy().regionalShipment(sequence).orElse(null);
        if(s==null)return result(false,"No original regional shipment has that sequence.");
        if(s.phase()==CargoPhase.WITH_RETURN_DRIVER||s.phase()==CargoPhase.RETURNED)
            return result(true,"The original cargo is already returning to its source dock.");
        if(!Set.of(CargoPhase.TO_ORIGIN,CargoPhase.AT_ORIGIN,CargoPhase.LOADING).contains(s.phase()))
            return result(false,"The original truck already accepted this cargo. Delivery or native incident recovery must finish before retirement.");
        var primary=c.checkpoint.read();
        if(primary==null||!s.equals(primary.food().economy().regionalShipment(sequence).orElse(null)))
            return result(false,"The exact current source custody must be independently verified before cancellation.");
        var expected=BusinessFreightManifest.from(s.manifest(),s.route().originParking(),s.route().destinationParking());
        var trip=c.transport.trip(expected.tripId());
        if(trip==null&&primary.transport().trip(expected.tripId())!=null)
            return result(false,"The original saved ticket conflicts with the live transport owner; its checkpoint was preserved.");
        if(trip!=null&&(trip.materialized()||trip.elapsed()>0||trip.leg()>0
                ||trip.status()!=TransportState.Status.WAITING&&trip.status()!=TransportState.Status.CANCELLED))
            return result(false,"The original carrier has already begun physical service.");
        if(trip!=null){
            if(!expected.matches(trip))return result(false,"The original ticket does not match this cargo.");
            if(!trip.equals(primary.transport().trip(trip.id()))){
                if(!c.checkpoint.saveSociety())return result(false,"The original booked ticket must be saved before cargo can return.");
                primary=c.checkpoint.read();
                if(primary==null||!trip.equals(primary.transport().trip(trip.id())))return result(false,"The original ticket primary remains unverified.");
            }
        }
        if(trip!=null&&s.carrier()==null){
            if(s.phase()!=CargoPhase.AT_ORIGIN||!expected.matches(trip))return result(false,"Original cargo and ticket custody disagree.");
            var loading=s.with(CargoPhase.LOADING,DriverLeg.AT_TERMINAL,null,new RegionalShipment.Carrier(trip.id(),trip.cargo(),trip.origin(),trip.destination()));
            if(!update(c,s,loading))return result(false,"Original loading custody is retained, but its primary save is unverified.");
            s=loading;
        }
        return beginReturn(c,s)?result(true,"The same cargo and source employee will return physically; stock is restored only at the original dock.")
                :result(false,"The original return reservation could not be saved. Existing cargo and ticket remain owned.");
    }
    private static boolean beginReturn(Context c,RegionalShipment s){
        var leg=s.driverLeg()==DriverLeg.TO_TRANSFER?DriverLeg.RETURN_DOCK:DriverLeg.RETURN_TRANSFER;
        return update(c,s,s.with(CargoPhase.WITH_RETURN_DRIVER,leg,s.recovery(),s.carrier()));
    }
    private static boolean cancelledBeforeReturn(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk){
        if(received(c.city,s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED||received(disk.city(),s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED)return false;
        if(s.carrier()==null)return java.util.stream.Stream.concat(c.transport.trips().stream(),disk.transport().trips().stream()).noneMatch(t->{
            var cargo=BusinessFreightManifest.parse(t.cargo());return cargo!=null&&cargo.sequence()==s.manifest().sequence();
        });
        var trip=c.transport.trip(s.carrier().trip());
        if(trip==null||!matches(s,trip))return false;
        if(trip.status()==TransportState.Status.WAITING&&!trip.materialized()&&trip.elapsed()==0&&trip.leg()==0){
            var outcome=TransportService.cancelTrip(c.level.getServer(),trip.actor().id(),trip.id());
            if(outcome.ok())c.checkpoint.saveSociety();return false;
        }
        if(trip.status()!=TransportState.Status.CANCELLED||trip.materialized()||trip.vehicle()!=null)return false;
        if(!trip.equals(disk.transport().trip(trip.id()))){c.checkpoint.saveSociety();return false;}
        return true;
    }

    /** Reservations are meaningful even while the Food controller is paused
     * or before ServerStarted; ordinary CityLife must retain these bodies. */
    public static boolean receiverReserved(MinecraftServer server,UUID receiver){return receiverReserved(server,receiver,null);}
    public static boolean receiverReserved(MinecraftServer server,UUID receiver,String facility){
        if(server==null||receiver==null||!server.isSameThread())return false;
        var food=FoodRuntime.existingData(server);
        return food!=null&&food.healthy()&&food.economy().regionalShipments().stream().anyMatch(s->s.receiver().equals(receiver)
                &&(facility==null||s.manifest().destination().equals(facility)));
    }
    private static CitySupplyRecovery.Receiver received(CityLifeState city,FoodEconomy.CitySupplyManifest manifest){
        return RegionalRecoveryCheckpoint.received(city,manifest);
    }
    private static boolean sameTicket(TransportState.Trip a,TransportState.Trip b){
        return a!=null&&b!=null&&a.id().equals(b.id())&&a.actor().equals(b.actor())&&a.purpose()==b.purpose()
                &&a.origin().equals(b.origin())&&a.destination().equals(b.destination())&&a.routes().equals(b.routes())
                &&a.cargo().equals(b.cargo())&&a.paid()==b.paid()&&a.createdCycle()==b.createdCycle()
                &&(!b.terminal()||a.status()==b.status());
    }
    private static boolean matches(RegionalShipment s,TransportState.Trip trip){
        return RegionalRecoveryCheckpoint.matches(s,trip);
    }
    private static void authorize(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk){
        if(s.carrier()==null)return;
        var map=VERIFIED.computeIfAbsent(c.level.getServer(),ignored->new HashMap<>());map.remove(s.carrier().trip());
        if(disk!=null&&s.equals(disk.food().economy().regionalShipment(s.manifest().sequence()).orElse(null))
                &&received(c.city,s.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED
                &&received(disk.city(),s.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED
                &&matches(s,c.transport.trip(s.carrier().trip()))&&sameTicket(c.transport.trip(s.carrier().trip()),disk.transport().trip(s.carrier().trip()))
                &&Set.of(CargoPhase.LOADING,CargoPhase.RELOADING,CargoPhase.CARRIER,CargoPhase.AT_DESTINATION).contains(s.phase()))map.put(s.carrier().trip(),s);
    }
    public static boolean carriesShipment(MinecraftServer server,TransportState.Trip trip){
        if(server==null||!server.isSameThread()||trip==null||trip.terminal()||trip.actor().kind()!=TransportState.ActorKind.BUSINESS)return false;
        var proof=VERIFIED.getOrDefault(server,Map.of()).get(trip.id());if(proof==null)return false;
        var food=FoodRuntime.existingData(server);var current=food==null||!food.healthy()?null:food.economy().regionalShipment(proof.manifest().sequence()).orElse(null);
        var city=SocietyServices.publishedCityState(server).orElse(null);
        return proof.equals(current)&&food.settings().enabled()&&matches(current,trip)
                &&received(city,proof.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED;
    }

    static void advance(MinecraftServer server,FoodSavedData food,long now){
        if(food==null||!food.healthy()||!food.settings().enabled()||food.economy().regionalRoutes().isEmpty()){
            DISPATCH_WINDOWS.remove(server);return;
        }
        var c=context(server);if(c==null||c.food!=food){DISPATCH_WINDOWS.remove(server);return;}
        var active=new ArrayList<>(food.economy().regionalShipments());
        active.sort(Comparator.comparingLong(s->s.manifest().sequence()));
        int cursor=ACTIVE_CURSOR.getOrDefault(server,0);
        for(int i=0;i<Math.min(4,active.size());i++)advanceOne(c,active.get(Math.floorMod(cursor++,active.size())));
        ACTIVE_CURSOR.put(server,cursor<0?0:cursor);
        if(now%200!=0)return;
        var routes=food.economy().regionalRoutes();
        var window=DISPATCH_WINDOWS.computeIfAbsent(server,ignored->new RegionalDispatchWindow());
        window.expire(now);var turn=window.current(now);
        if(turn!=null){
            var held=routes.stream().filter(r->r.key().equals(turn.route())&&r.supplier().equals(turn.supplier())).findFirst().orElse(null);
            if(held==null||!destinationFree(food.economy(),held)){window.finish(now);return;}
            admit(c,held,window,now);return;
        }
        int next=ROUTE_CURSOR.getOrDefault(server,0);
        var route=routes.get(Math.floorMod(next,routes.size()));ROUTE_CURSOR.put(server,next==Integer.MAX_VALUE?0:next+1);
        if(destinationFree(food.economy(),route))admit(c,route,window,now);
    }
    private static boolean destinationFree(FoodEconomy food,RegionalSupplyRoute route){
        return food.pendingExternalSupply(route.destination())==null
                &&food.regionalShipments().stream().noneMatch(s->s.manifest().destination().equals(route.destination()));
    }
    private static CityLifeState.FiniteGoodsAdmission admission(RegionalSupplyRoute route){
        var good=good(route.commodity());return good==null||good.foodSupply()?null:new CityLifeState.FiniteGoodsAdmission(
                route.infrastructure(),route.destination(),good,FoodFiniteGoodsSource.supplier(route.supplier()));
    }
    private static FoodFiniteGoodsSource source(FoodEconomy food,RegionalSupplyRoute route,java.util.function.Predicate<UUID> drivers){
        return new FoodFiniteGoodsSource(food,route.supplier(),destination->destination.equals(route.destination())?route.doorway():null,drivers);
    }
    private static boolean potentialCargo(Context c,RegionalSupplyRoute route,long budget){
        if(route.commodity().equals("food"))
            return c.city.foodSupplyDemand(route.destination()).keySet().stream()
                    .anyMatch(g->c.food.economy().hasCitySupplyStock(route.supplier(),g.item(),budget));
        var request=admission(route);
        return request!=null&&c.city.finiteGoodsSupplyDemand(request)>0
                &&c.food.economy().hasCitySupplyStock(route.supplier(),route.commodity(),budget);
    }
    private static boolean eligibleDispatchDriver(Context c,RegionalSupplyRoute route,UUID receiver,FoodEconomy.WorkerView worker){
        if(worker.role()!=FoodEconomy.WorkerRole.DRIVER||!worker.onDuty()||worker.id().equals(receiver)
                ||FoodCollectionTeams.busy(c.food,worker.id()))return false;
        var person=c.food.economy().citizen(worker.id());var body=FoodWorldActors.loaded(c.level,worker.id());
        return person!=null&&person.available()&&route.supplier().equals(person.employer())
                &&person.activity()!=FoodEconomy.Activity.SHOPPING&&person.activity()!=FoodEconomy.Activity.DINING
                &&body!=null&&body.isAlive()&&!body.isPassenger()&&!body.isNoAi()
                &&route.supplier().equals(FoodWorldActors.businessId(body))&&"DRIVER".equals(FoodWorldActors.role(body))
                &&!body.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC);
    }
    private static void admit(Context c,RegionalSupplyRoute route,RegionalDispatchWindow window,long now){
        var map=mapping(c,route);if(!operational(c,route,map))return;
        var disk=c.checkpoint.read();if(disk==null||!disk.food().economy().regionalRoutes().contains(route))return;
        // An interrupted enrollment is completed on its original owners.
        if(route.commodity().equals("food")&&(!c.city.hasFiniteFoodSupplier(route.destination(),route.supplier())
                ||!disk.city().hasFiniteFoodSupplier(route.destination(),route.supplier())))return;
        var receiver=c.city.civilians().stream().map(CityLifeState.Civilian::id).sorted().filter(id->
                CityLifeService.regionalFreightReceiverAvailable(c.level,id,route.destination())).findFirst().orElse(null);
        if(receiver==null)return;
        var quote=TransportService.quote(c.level.getServer(),route.originParking(),route.destinationParking(),route.maximumFare(),Set.of(TransportState.Mode.FREIGHT_ROAD));
        if(!quote.available()||quote.legs().size()!=1||quote.legs().getFirst().status()!=TransportState.ServiceStatus.READY)return;
        var liveBusiness=c.city.business(route.destination());var diskBusiness=disk.city().business(route.destination());
        if(liveBusiness==null||diskBusiness==null)return;
        long preliminaryCash=Math.min(liveBusiness.cash(),diskBusiness.cash());
        if(preliminaryCash<quote.fare()||!potentialCargo(c,route,preliminaryCash-quote.fare()))return;
        var eligible=c.food.economy().business(route.supplier()).workers().stream()
                .filter(w->eligibleDispatchDriver(c,route,receiver,w)).map(FoodEconomy.WorkerView::id).sorted().toList();
        var busy=c.food.economy().shipments().stream().map(FoodEconomy.ShipmentView::courier)
                .collect(java.util.stream.Collectors.toSet());
        var drivers=eligible.stream().filter(id->!busy.contains(id)
                    &&FoodWorldActors.cityCourierAtDock(c.level,id,route.supplier(),block(route.sourceDock()),block(route.sourceDock())))
                .collect(java.util.stream.Collectors.toSet());
        if(drivers.isEmpty()){
            // Existing cargo completes normally. Hold only one paid original
            // employee from NEW competing local jobs, long enough to return
            // to the dock. The transient window cannot be renewed indefinitely.
            if(!eligible.isEmpty())window.begin(now,route.key(),route.supplier(),
                    eligible.stream().filter(id->!busy.contains(id)).findFirst().orElse(eligible.getFirst()));
            return;
        }
        // The source cannot durably reserve a receiver whose employment,
        // paid attendance or observed cell exists only in dirty CityLife.
        // Persist that original biography before the first Food mutation;
        // a cold load can then restore its transient view at this exact cell.
        var receiverPosition=CityLifeService.captureRegionalFreightReceiver(c.level,receiver,route.destination());
        if(receiverPosition==null||!c.checkpoint.saveSociety())return;
        disk=c.checkpoint.read();
        var savedReceiver=disk==null?null:disk.city().civilian(receiver);
        if(savedReceiver==null||!disk.food().economy().regionalRoutes().contains(route)
                ||!disk.city().regionalFreightEmployee(receiver,route.destination())
                ||!disk.city().hasFundedWork(receiver,CityLifeService.cycle(c.level.getServer()))
                ||!receiverPosition.equals(savedReceiver.position())
                ||savedReceiver.health()!=c.city.civilian(receiver).health())return;
        var receiverBusiness=c.city.business(route.destination());var savedBusiness=disk.city().business(route.destination());
        if(receiverBusiness==null||savedBusiness==null)return;
        long cash=Math.min(receiverBusiness.cash(),savedBusiness.cash());
        if(cash<quote.fare())return;
        long invoiceBudget=cash-quote.fare();
        FoodEconomy.CitySupplyManifest manifest;
        if(route.commodity().equals("food"))manifest=CitySupplyAdmission.reserveNext(c.food.economy(),disk.food().economy(),c.city,disk.city(),
                route.destination(),route.supplier(),route.doorway(),true,drivers::contains,invoiceBudget);
        else{
            var adapter=source(c.food.economy(),route,drivers::contains);
            var receipt=FiniteGoodsSupplyCoordinator.reserveNext(adapter,source(disk.food().economy(),route,id->false),c.city,disk.city(),admission(route),true,invoiceBudget);
            manifest=receipt==null?null:adapter.manifest(receipt);
        }
        if(manifest!=null&&c.food.economy().attachRegionalShipment(manifest,route,receiver)){
            c.checkpoint.saveFood();window.finish(now);
        }
    }
    private static boolean update(Context c,RegionalShipment before,RegionalShipment after){
        if(!c.food.economy().advanceRegionalShipment(before,after))return false;
        boolean saved=c.checkpoint.saveFood();
        if(after.carrier()!=null)VERIFIED.getOrDefault(c.level.getServer(),new HashMap<>()).remove(after.carrier().trip());
        if(saved)authorize(c,after,c.checkpoint.read());return saved;
    }
    private static void advanceOne(Context c,RegionalShipment s){
        var disk=c.checkpoint.read();if(disk==null)return;
        var savedAttachment=disk.food().economy().regionalShipment(s.manifest().sequence()).orElse(null);
        if(!s.equals(savedAttachment)){
            boolean newReservation=savedAttachment==null&&s.phase()==CargoPhase.TO_ORIGIN&&s.driverLeg()==DriverLeg.TO_TRANSFER
                    &&disk.food().economy().regionalRoutes().contains(s.route())
                    &&disk.food().economy().citySupplyEvidence(s.manifest())==CitySupplyRecovery.Source.NOT_RESERVED;
            if(newReservation||FoodEconomy.regionalFollows(savedAttachment,s))c.checkpoint.saveFood();
            return;
        }
        if(c.food.economy().citySupplyEvidence(s.manifest())==CitySupplyRecovery.Source.RETIRED||c.food.economy().citySupplyReturnEvidence(s.manifest())){
            retire(c,s,disk);return;
        }
        var map=mapping(c,s.route());
        if(map==null)return;
        authorize(c,s,disk);
        if(s.phase()==CargoPhase.WITH_RETURN_DRIVER||s.phase()==CargoPhase.RETURNED){
            if(!cancelledBeforeReturn(c,s,disk)||!FoodProductionSites.ready(c.level,map.source))return;
            if(s.driverLeg()==DriverLeg.HOME&&!home(c,s,map))return;
            if(s.phase()==CargoPhase.RETURNED){if(c.food.economy().returnRegionalSupply(s))c.checkpoint.saveFood();return;}
            if(s.driverLeg()==DriverLeg.HOME){update(c,s,s.with(CargoPhase.RETURNED,DriverLeg.HOME,s.recovery(),s.carrier()));return;}
            returnDriver(c,s,map);return;
        }
        // Source employee physically returns independently of the road leg.
        if(s.driverLeg()==DriverLeg.RETURN_TRANSFER||s.driverLeg()==DriverLeg.RETURN_DOCK){
            if(returnDriver(c,s,map))return;
        }
        if(s.ready()&&(received(c.city,s.manifest())==CitySupplyRecovery.Receiver.APPLIED
                ||received(disk.city(),s.manifest())==CitySupplyRecovery.Receiver.APPLIED)){
            settle(c,s,disk,map);return;
        }
        if(!operational(c,s.route(),map)){
            if(s.driverLeg().ordinal()<DriverLeg.RETURN_TRANSFER.ordinal())
                FoodWorldActors.holdCityCourier(c.level,s.driver(),s.manifest().source(),FoodWorldActors.Status.BLOCKED);
            return;
        }
        switch(s.phase()){
            case TO_ORIGIN -> firstMile(c,s,map);
            case AT_ORIGIN -> book(c,s,disk,map);
            case LOADING -> {
                var ticket=c.transport.trip(s.carrier().trip());
                if(ticket!=null&&matches(s,ticket)&&ticket.status()==TransportState.Status.CANCELLED&&!ticket.materialized()
                        &&ticket.equals(disk.transport().trip(ticket.id())))beginReturn(c,s);
                else if(driver(c,s))moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.TERMINAL);
                // Only the original road owner's actual body callback may load.
            }
            case RELOADING -> { /* Native replacement body must accept original recovered cargo. */ }
            case CARRIER -> CityLifeService.moveRegionalFreightReceiver(c.level,s.receiver(),s.manifest().destination(),
                    block(s.route().doorway()),block(s.route().destinationService()),block(s.route().destinationService()));
            case AT_DESTINATION -> {
                var trip=c.transport.trip(s.carrier().trip());
                if(trip==null||!matches(s,trip)||trip.materialized())return;
                boolean recovered=s.recovery()!=null&&s.carrier().equals(s.recovery().predecessor())
                        &&s.recovery().terminal().equals(s.route().destinationParking())
                        &&VehicleRecoveryService.completedIncidentDestination(c.level,s.recovery().vehicle(),s.recovery().incident(),s.recovery().generation())
                            .filter(s.route().destinationParking()::equals).isPresent();
                if(trip.status()!=TransportState.Status.ARRIVED&&(!recovered||trip.status()!=TransportState.Status.CANCELLED))return;
                // The receiver's observed position is a separate native
                // restart boundary even when a recovered predecessor ticket
                // was already durably cancelled before the tow.
                if(!c.checkpoint.saveSociety())return;
                update(c,s,s.with(CargoPhase.WITH_RECEIVER,s.driverLeg(),s.recovery(),s.carrier()));
            }
            case WITH_RECEIVER -> {
                if(CityLifeService.moveRegionalFreightReceiver(c.level,s.receiver(),s.manifest().destination(),block(s.route().doorway()),
                        block(s.route().destinationService()),block(s.route().doorway()))==CityLifeService.RegionalFreightMove.ARRIVED
                        &&c.checkpoint.saveSociety())
                    update(c,s,s.with(CargoPhase.DELIVERED,s.driverLeg(),s.recovery(),s.carrier()));
            }
            case DELIVERED -> {if(s.ready())settle(c,s,disk,map);}
            case RECOVERY -> recover(c,s,disk);
            case WITH_RETURN_DRIVER -> {if(s.driverLeg()==DriverLeg.HOME)update(c,s,s.with(CargoPhase.RETURNED,DriverLeg.HOME,s.recovery(),s.carrier()));}
            case RETURNED -> {if(c.food.economy().returnRegionalSupply(s))c.checkpoint.saveFood();}
            default -> { /* Unsupported recovery geometry holds original custody. */ }
        }
    }
    private static boolean driver(Context c,RegionalShipment s){
        var actor=FoodWorldActors.loaded(c.level,s.driver());var citizen=c.food.economy().citizen(s.driver());
        return actor!=null&&actor.isAlive()&&!actor.isRemoved()&&!actor.isPassenger()&&!actor.isNoAi()
                &&"DRIVER".equals(FoodWorldActors.role(actor))&&s.manifest().source().equals(FoodWorldActors.businessId(actor))
                &&!actor.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.PANIC)
                &&citizen!=null&&citizen.available();
    }
    private static void firstMile(Context c,RegionalShipment s,Mapping map){
        if(!driver(c,s))return;
        if(s.driverLeg()==DriverLeg.TO_TRANSFER){
            if(moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.TRANSFER)==FoodWorldActors.Status.ARRIVED)
                update(c,s,s.with(s.phase(),DriverLeg.TO_TERMINAL,s.recovery(),s.carrier()));
        }else if(s.driverLeg()==DriverLeg.TO_TERMINAL&&moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.TERMINAL)==FoodWorldActors.Status.ARRIVED)
            update(c,s,s.with(CargoPhase.AT_ORIGIN,DriverLeg.AT_TERMINAL,s.recovery(),s.carrier()));
    }
    private static boolean returnDriver(Context c,RegionalShipment s,Mapping map){
        if(!driver(c,s))return false;
        if(s.driverLeg()==DriverLeg.RETURN_TRANSFER){
            if(moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.TRANSFER)==FoodWorldActors.Status.ARRIVED)
                return update(c,s,s.with(s.phase(),DriverLeg.RETURN_DOCK,s.recovery(),s.carrier()));
        }else if(moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.DOCK)==FoodWorldActors.Status.ARRIVED)
            return update(c,s,s.with(s.phase(),DriverLeg.HOME,s.recovery(),s.carrier()));
        return false;
    }
    private static FoodWorldActors.Status moveDriver(Context c,RegionalShipment s,Mapping map,FoodRegionalCourierRoute.Goal goal){
        return FoodWorldActors.moveRegionalCourier(c.level,s.driver(),s.manifest().source(),map.district.plan(),block(s.route().originService()),goal);
    }
    private static boolean home(Context c,RegionalShipment s,Mapping map){
        // Native entity storage can be older than Food's saved HOME leg.
        // Re-observe this still-reserved employee at its original dock only
        // before source release; independent road/final-mile movement may
        // continue while the source body is temporarily unloaded.
        return driver(c,s)&&moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.DOCK)==FoodWorldActors.Status.ARRIVED;
    }
    private static void book(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk,Mapping map){
        if(!driver(c,s)||moveDriver(c,s,map,FoodRegionalCourierRoute.Goal.TERMINAL)!=FoodWorldActors.Status.ARRIVED
                ||!at(c.level.getEntity(s.driver()),c.plan.facility(s.route().originParking()).orElseThrow().servicePosition()))return;
        var quote=TransportService.quote(c.level.getServer(),s.route().originParking(),s.route().destinationParking(),s.route().maximumFare(),Set.of(TransportState.Mode.FREIGHT_ROAD));
        if(!quote.available())return;
        var result=FoodFreightBooking.book(c.food.economy(),disk.food().economy(),c.city,disk.city(),c.transport,s.manifest(),
                s.route().originParking(),s.route().destinationParking(),quote.legs(),TransportService.clock(c.level.getServer()),s.route().maximumFare());
        var trip=result.trip();if(trip==null||trip.status()==TransportState.Status.ARRIVED)return;
        if(!c.checkpoint.saveSociety())return;
        var carrier=new RegionalShipment.Carrier(trip.id(),trip.cargo(),trip.origin(),trip.destination());
        update(c,s,s.with(CargoPhase.LOADING,s.driverLeg(),s.recovery(),carrier));
    }
    private static boolean at(Entity body,Vec3 point){return body!=null&&body.isAlive()&&!body.isRemoved()&&!body.isPassenger()&&body.distanceToSqr(point)<=1.4*1.4;}
    private static Entity carrierBody(Context c,TransportState.Trip trip,UUID vehicleId,String terminal){
        return NativeCarrier.carrierBody(c,trip,vehicleId,terminal);
    }
    public static boolean acceptLoadingHandoff(ServerLevel level,TransportState.Trip trip,UUID vehicleId){
        if(level==null||trip==null||vehicleId==null)return false;
        var c=context(level.getServer());if(c==null||c.level!=level||!carriesShipment(level.getServer(),trip))return false;
        var key=BusinessFreightManifest.parse(trip.cargo());var s=c.food.economy().regionalShipment(key.sequence()).orElse(null);
        if(s==null)return false;
        if(s.phase()==CargoPhase.CARRIER||s.phase()==CargoPhase.AT_DESTINATION)return true;
        if(s.phase()==CargoPhase.RELOADING){
            var recovery=s.recovery();var previous=c.transport.vehicle(recovery.vehicle());
            if(carrierBody(c,trip,vehicleId,trip.origin())==null||previous==null||!trip.origin().equals(previous.garage())
                    ||!trip.origin().equals(recovery.terminal())||!VehicleRecoveryService.completedIncidentDestination(level,
                        recovery.vehicle(),recovery.incident(),recovery.generation()).filter(trip.origin()::equals).isPresent()
                    ||!c.checkpoint.saveSociety())return false;
            return update(c,s,s.with(CargoPhase.CARRIER,s.driverLeg(),recovery,s.carrier()));
        }
        if(s.phase()!=CargoPhase.LOADING||carrierBody(c,trip,vehicleId,trip.origin())==null||!driver(c,s)
                ||!at(level.getEntity(s.driver()),c.plan.facility(trip.origin()).orElseThrow().servicePosition()))return false;
        // Save the actual materialized ticket before transferring source custody.
        if(!c.checkpoint.saveSociety())return false;
        return update(c,s,s.with(CargoPhase.CARRIER,DriverLeg.RETURN_TRANSFER,s.recovery(),s.carrier()));
    }
    public static boolean acceptArrivalHandoff(ServerLevel level,TransportState.Trip trip,UUID vehicleId){
        if(level==null||trip==null||vehicleId==null)return false;
        var c=context(level.getServer());if(c==null||c.level!=level||!carriesShipment(level.getServer(),trip))return false;
        var key=BusinessFreightManifest.parse(trip.cargo());var s=c.food.economy().regionalShipment(key.sequence()).orElse(null);
        if(s==null||carrierBody(c,trip,vehicleId,trip.destination())==null)return false;
        if(CityLifeService.moveRegionalFreightReceiver(level,s.receiver(),s.manifest().destination(),block(s.route().doorway()),
                block(s.route().destinationService()),block(s.route().destinationService()))!=CityLifeService.RegionalFreightMove.ARRIVED
                ||!at(level.getEntity(s.receiver()),c.plan.facility(trip.destination()).orElseThrow().servicePosition()))return false;
        if(!c.checkpoint.saveSociety())return false;
        if(s.phase()==CargoPhase.AT_DESTINATION)return true;
        return s.phase()==CargoPhase.CARRIER&&update(c,s,s.with(CargoPhase.AT_DESTINATION,s.driverLeg(),s.recovery(),s.carrier()));
    }
    public static boolean interruptRoadFreight(ServerLevel level,UUID vehicleId,UUID incidentId,long generation,String nativeData){
        // Do not link the optional native automobile implementation while
        // ordinary CityLife reads its existing Food reservation ownership.
        if(level==null||context(level.getServer())==null)return false;
        return NativeCarrier.interruptRoadFreight(level,vehicleId,incidentId,generation,nativeData);
    }

    /** A native disk row can predate the independently saved actual accident
     * observation. Return only that exact original snapshot; the road owner
     * alone may reconcile the same incoming, not-yet-published native body.
     * This read performs no owner write, ticket progress, arrival or pickup. */
    public static Optional<CompoundTag> recoveryBodyCheckpoint(ServerLevel level,UUID vehicleId,UUID entityId,long generation){
        var c=level==null?null:context(level.getServer());
        if(c==null||c.level!=level||vehicleId==null||entityId==null||generation<1)return Optional.empty();
        var attachments=recoveryAttachments(c.food,c.transport,vehicleId);
        if(attachments.size()!=1||mapping(c,attachments.getFirst().route())==null)return Optional.empty();
        var disk=c.checkpoint.read();
        return disk==null?Optional.empty():RegionalRecoveryCheckpoint.recoveryBodyCheckpoint(c.food.economy(),c.city,c.transport,
                disk.food().economy(),disk.city(),disk.transport(),vehicleId,entityId,generation);
    }
    /** A body may save its new marker before the first Society write succeeds.
     * Only the exact unchanged pre-incident owners can authorize removing that
     * unrecorded marker. A recorded, conflicting or recovered incident cannot
     * be forgotten to make a later drive or accident appear eligible. */
    public static boolean mayClearUnrecordedRecoveryCheckpoint(ServerLevel level,UUID vehicleId,
            com.huntersandgates.transport.service.RegionalVehicleCheckpoint.Marker marker){
        var c=level==null?null:context(level.getServer());
        if(c==null||c.level!=level||vehicleId==null||marker==null)return false;
        var attachments=recoveryAttachments(c.food,c.transport,vehicleId);
        if(attachments.size()!=1||mapping(c,attachments.getFirst().route())==null)return false;
        var disk=c.checkpoint.read();
        return disk!=null&&RegionalRecoveryCheckpoint.mayClearUnrecordedRecoveryCheckpoint(c.food.economy(),c.city,c.transport,
                disk.food().economy(),disk.city(),disk.transport(),vehicleId,marker);
    }
    /** Read-only authorization for the original police dispatcher. Both
     * primaries must retain the same unpaid cargo and original accident;
     * this predicate supplies no employee, arrival or recovery receipt. */
    public static boolean hasRecoveryCustody(ServerLevel level,UUID vehicleId,UUID incidentId,long generation){
        var c=level==null?null:context(level.getServer());
        if(c==null||c.level!=level||vehicleId==null||incidentId==null||generation<1)return false;
        var matches=recoveryAttachments(c.food,c.transport,vehicleId);
        return matches.size()==1&&recoveryCustody(c,matches.getFirst(),c.checkpoint.read(),vehicleId,incidentId,generation);
    }
    private static List<RegionalShipment> recoveryAttachments(FoodSavedData food,TransportState transport,UUID vehicle){
        return recoveryAttachments(food.economy(),transport,vehicle);
    }
    private static List<RegionalShipment> recoveryAttachments(FoodEconomy food,TransportState transport,UUID vehicle){
        return RegionalRecoveryCheckpoint.recoveryAttachments(food,transport,vehicle);
    }
    private static boolean recoveryVehicle(TransportState.Vehicle live,TransportState.Vehicle saved,long generation){
        if(live==null||saved==null||!live.id().equals(saved.id())||!live.entityId().equals(saved.entityId())
                ||!live.owner().equals(saved.owner())||live.owner().kind()!=TransportState.ActorKind.PUBLIC
                ||live.trip()!=null||saved.trip()!=null)return false;
        try{
            for(var vehicle:List.of(live,saved)){
                var nativeBody=TagParser.parseTag(vehicle.nativeData());var data=nativeBody.getCompound("NeoForgeData");
                if(!nativeBody.hasUUID("UUID")||!nativeBody.getUUID("UUID").equals(vehicle.entityId())
                        ||!data.hasUUID(AutomobilityAdapter.VEHICLE_TAG)||!data.getUUID(AutomobilityAdapter.VEHICLE_TAG).equals(vehicle.id())
                        ||data.getLong("huntersgates_generation")!=generation)return false;
            }
            return true;
        }catch(Exception malformed){return false;}
    }
    private static boolean recoveryCustody(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk,
            UUID vehicle,UUID incident,long generation){
        var r=s.recovery();
        if(disk==null||s.phase()!=CargoPhase.RECOVERY||r==null||!r.vehicle().equals(vehicle)
                ||!r.incident().equals(incident)||r.generation()!=generation
                ||!s.equals(disk.food().economy().regionalShipment(s.manifest().sequence()).orElse(null))
                ||received(c.city,s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED
                ||received(disk.city(),s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED
                ||c.food.economy().citySupplyEvidence(s.manifest())!=CitySupplyRecovery.Source.RESERVED
                ||disk.food().economy().citySupplyEvidence(s.manifest())!=CitySupplyRecovery.Source.RESERVED)return false;
        var liveIncident=c.city.incident(incident);var savedIncident=disk.city().incident(incident);
        if(liveIncident==null||savedIncident==null||liveIncident.kind()!=CityLifeState.IncidentKind.ROAD_ACCIDENT
                ||savedIncident.kind()!=liveIncident.kind()||liveIncident.country()!=savedIncident.country()
                ||liveIncident.city()!=savedIncident.city()||!liveIncident.source().equals("native-vehicle:"+vehicle)
                ||!liveIncident.source().equals(savedIncident.source()))return false;
        var previous=c.transport.trip(r.previousTrip());var manifest=BusinessFreightManifest.parse(r.previousCargo());
        return previous!=null&&manifest!=null&&manifest.matches(previous)
                &&previous.origin().equals(r.previousOrigin())&&previous.destination().equals(r.previousDestination())
                &&previous.status()==TransportState.Status.CANCELLED&&!previous.materialized()&&previous.vehicle()==null
                &&previous.equals(disk.transport().trip(previous.id()))
                &&recoveryVehicle(c.transport.vehicle(vehicle),disk.transport().vehicle(vehicle),generation);
    }

    /** Before the original tow retires its native body, save/read the same
     * funded pending job in Society. A failed save keeps the existing body and
     * accepted job for retry. Unrelated recovery keeps its original behavior. */
    public static boolean checkpointRecoveryPickup(ServerLevel level,UUID vehicle,UUID incident,long generation){
        if(level==null||!level.getServer().isSameThread()||vehicle==null)return false;
        var food=FoodRuntime.existingData(level.getServer());
        if(food==null)return true;
        if(!food.healthy())return false;
        var transport=TransportService.state(level.getServer());var attachments=recoveryAttachments(food,transport,vehicle);
        if(attachments.isEmpty())return true;
        var c=context(level.getServer());
        if(c==null||c.level!=level||attachments.size()!=1||incident==null||generation<1
                ||!recoveryCustody(c,attachments.getFirst(),c.checkpoint.read(),vehicle,incident,generation))return false;
        var pending=c.transport.vehicle(vehicle);
        if(pending.status()!=TransportState.VehicleStatus.RECOVERING
                ||!pickupBodyVisibleOrReleased(level,pending.entityId())||!c.checkpoint.saveSociety())return false;
        var saved=c.checkpoint.read();
        return saved!=null&&pending.equals(saved.transport().vehicle(vehicle))
                &&recoveryCustody(c,attachments.getFirst(),saved,vehicle,incident,generation);
    }
    /** Hidden native sections still own an unretired body. Only a visible
     * body may proceed to the existing checked retirement; a truly released
     * UUID may resume its already saved pending pickup after restart. */
    private static boolean pickupBodyVisibleOrReleased(ServerLevel level,UUID entity){
        return level.getEntity(entity)!=null||level instanceof com.huntersandgates.mixin.NativeEntitySectionsAccessor access
                &&!access.huntersgates$nativeEntitySections().isLoaded(entity);
    }
    /** Preservation only, never pickup/arrival authority. A pending original
     * snapshot already contains its funded recovery job, so a departing live
     * body cannot overwrite it while a save is still being retried. Unknown
     * Food ownership also preserves that pending snapshot for inspection. */
    public static boolean retainsRecoverySnapshot(ServerLevel level,TransportState.Vehicle vehicle){
        if(level==null||vehicle==null||!level.getServer().isSameThread()
                ||vehicle.status()!=TransportState.VehicleStatus.RECOVERING)return false;
        var transport=TransportService.state(level.getServer());
        if(transport==null||transport.vehicle(vehicle.id())!=vehicle)return false;
        var food=FoodRuntime.existingData(level.getServer());
        return food!=null&&(!food.healthy()||!recoveryAttachments(food,transport,vehicle.id()).isEmpty());
    }
    private static void recover(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk){
        var recovery=s.recovery();
        var predecessor=c.transport.trip(recovery.previousTrip());
        if(predecessor!=null&&predecessor.status()==TransportState.Status.CANCELLED
                &&sameTicket(predecessor,disk.transport().trip(predecessor.id()))
                &&!predecessor.equals(disk.transport().trip(predecessor.id()))){c.checkpoint.saveSociety();return;}
        var terminal=VehicleRecoveryService.completedIncidentDestination(c.level,recovery.vehicle(),recovery.incident(),recovery.generation()).orElse(null);
        if(terminal==null||!RegionalSupplyRoute.parking(terminal)
                ||predecessor==null||predecessor.status()!=TransportState.Status.CANCELLED
                ||predecessor.materialized()||predecessor.vehicle()!=null
                ||!matches(s,predecessor)||!predecessor.equals(disk.transport().trip(predecessor.id())))return;
        // Do not publish a Food terminal until the actual original completed
        // tow exists in Society's independently read primary. Only a verified
        // earlier funded progress of this exact job may be checkpointed here.
        var completed=c.transport.vehicle(recovery.vehicle());
        var savedCompleted=disk.transport().vehicle(recovery.vehicle());
        if(completed==null)return;
        if(!completed.equals(savedCompleted)){
            if(VehicleRecoveryService.canCheckpointCompletedIncident(completed,savedCompleted,recovery.incident(),recovery.generation()))
                c.checkpoint.saveSociety();
            return;
        }
        if(recovery.terminal().isEmpty()){update(c,s,s.with(s.phase(),s.driverLeg(),recovery.at(terminal),s.carrier()));return;}
        if(!terminal.equals(recovery.terminal()))return;
        if(terminal.equals(s.route().destinationParking())){
            var parking=c.plan.facility(terminal).orElse(null);var original=c.transport.vehicle(recovery.vehicle());
            var previous=c.transport.trip(recovery.previousTrip());
            if(parking==null||!NativeParkingAccess.ready(c.level,parking)||original==null||!terminal.equals(original.garage())
                    ||previous==null||previous.status()!=TransportState.Status.CANCELLED||previous.materialized()
                    ||!previous.equals(disk.transport().trip(previous.id())))return;
            if(CityLifeService.moveRegionalFreightReceiver(c.level,s.receiver(),s.manifest().destination(),block(s.route().doorway()),
                    block(s.route().destinationService()),block(s.route().destinationService()))==CityLifeService.RegionalFreightMove.ARRIVED
                    &&at(c.level.getEntity(s.receiver()),parking.servicePosition())&&c.checkpoint.saveSociety())
                update(c,s,s.with(CargoPhase.AT_DESTINATION,s.driverLeg(),recovery,s.carrier()));
            return;
        }
        var quote=TransportService.quote(c.level.getServer(),terminal,s.route().destinationParking(),s.route().maximumFare(),Set.of(TransportState.Mode.FREIGHT_ROAD));
        if(!quote.available())return;
        var previous=c.transport.trip(recovery.previousTrip());
        var result=TransportService.rebookRecoveredFoodFreight(c.level.getServer(),c.food.economy(),disk.food().economy(),disk.city(),disk.transport(),
                s.manifest(),previous,recovery.vehicle(),recovery.incident(),recovery.generation(),terminal,s.route().destinationParking(),quote.legs(),s.route().maximumFare());
        var trip=result.trip();if(trip==null||trip.terminal()||!c.checkpoint.saveSociety())return;
        update(c,s,s.with(CargoPhase.RELOADING,s.driverLeg(),recovery,new RegionalShipment.Carrier(trip.id(),trip.cargo(),trip.origin(),trip.destination())));
    }
    private static void settle(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk,Mapping map){
        if(!s.ready()||!home(c,s,map))return;
        CitySupplyRecovery.Decision decision;
        if(FoodEconomy.cityFood(s.manifest().commodity()))decision=CitySupplyCoordinator.step(c.food.economy(),c.city,s.manifest(),
                disk.food().economy().citySupplyEvidence(s.manifest()),java.util.Optional.of(disk.city()),CityLifeState.FoodSupplyAuthority.FINITE_DELIVERY_ONLY,true).decision();
        else decision=FiniteGoodsSupplyCoordinator.step(source(c.food.economy(),s.route(),id->false),source(disk.food().economy(),s.route(),id->false),
                c.city,disk.city(),FoodFiniteGoodsSource.receipt(s.manifest()),admission(s.route()),true).decision();
        switch(decision){
            case APPLY_RECEIVER,WAIT_FOR_RECEIVER_SAVE -> c.checkpoint.saveSociety();
            case WAIT_FOR_SOURCE_READY_SAVE,ACKNOWLEDGE_SOURCE,WAIT_FOR_SOURCE_ACK_SAVE -> c.checkpoint.saveFood();
            default -> {}
        }
    }
    private static void retire(Context c,RegionalShipment s,RegionalSupplyCheckpoint.View disk){
        boolean returned=c.food.economy().citySupplyReturnEvidence(s.manifest());
        var savedSource=disk.food().economy().citySupplyEvidence(s.manifest());
        if(returned&&!disk.food().economy().citySupplyReturnEvidence(s.manifest())){
            if(savedSource==CitySupplyRecovery.Source.RESERVED&&s.phase()==CargoPhase.RETURNED
                    &&received(c.city,s.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED
                    &&received(disk.city(),s.manifest())==CitySupplyRecovery.Receiver.NOT_APPLIED)c.checkpoint.saveFood();
            return;
        }
        if(!returned&&savedSource==CitySupplyRecovery.Source.READY
                &&received(c.city,s.manifest())==CitySupplyRecovery.Receiver.APPLIED
                &&received(disk.city(),s.manifest())==CitySupplyRecovery.Receiver.APPLIED){c.checkpoint.saveFood();return;}
        if(returned?!disk.food().economy().citySupplyReturnEvidence(s.manifest()):
                disk.food().economy().citySupplyEvidence(s.manifest())!=CitySupplyRecovery.Source.RETIRED
                ||received(c.city,s.manifest())!=CitySupplyRecovery.Receiver.APPLIED||received(disk.city(),s.manifest())!=CitySupplyRecovery.Receiver.APPLIED)return;
        if(returned&&(received(c.city,s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED||received(disk.city(),s.manifest())!=CitySupplyRecovery.Receiver.NOT_APPLIED))return;
        if(s.carrier()!=null){
            var carrier=s.carrier();var live=c.transport.trip(carrier.trip());var saved=disk.transport().trip(carrier.trip());
            if(live!=null){
                var exact=BusinessFreightManifest.parse(carrier.cargo());
                boolean retired=returned?TransportService.retireReturnedFoodFreight(c.level.getServer(),c.food.economy(),disk.food().economy(),disk.city(),disk.transport(),s.manifest(),exact,carrier.origin(),carrier.destination())
                        :TransportService.retireDeliveredFoodFreight(c.level.getServer(),c.food.economy(),disk.food().economy(),disk.city(),disk.transport(),s.manifest(),exact,carrier.origin(),carrier.destination());
                if(retired)c.checkpoint.saveSociety();return;
            }
            if(saved!=null){c.checkpoint.saveSociety();return;}
            VERIFIED.getOrDefault(c.level.getServer(),new HashMap<>()).remove(carrier.trip());
        }
        if(c.food.economy().forgetRegionalTerminal(s))c.checkpoint.saveFood();
    }

    /** JVM verification resolves AutomobileEntity before entering an outer
     * method. Keep those physical operations behind the existing enabled
     * context; receiver reservation reads remain valid with the mod absent. */
    private static final class NativeCarrier {
        private static Entity carrierBody(Context c,TransportState.Trip trip,UUID vehicleId,String terminal){
            var vehicle=c.transport.vehicle(vehicleId);var facility=c.plan.facility(terminal).orElse(null);
            if(vehicle==null||facility==null||!facility.nativeParking()||!NativeParkingAccess.ready(c.level,facility)
                    ||!trip.equals(c.transport.trip(trip.id()))||!trip.materialized()
                    ||!vehicleId.equals(trip.vehicle())||!trip.id().equals(vehicle.trip()))return null;
            var body=c.level.getEntity(vehicle.entityId());var berth=facility.nativeEndpoint().berth();
            var point=new Vec3(berth.x()+.5,berth.y(),berth.z()+.5);
            if(!(body instanceof io.github.foundationgames.automobility.entity.AutomobileEntity auto)
                    ||!auto.isAlive()||auto.isRemoved()||auto.isPassenger()||!auto.getPassengers().isEmpty()
                    ||!(Math.abs(auto.getHSpeed())<.08)||auto.distanceToSqr(point)>16)return null;
            var live=auto.getPersistentData();long generation=live.getLong("huntersgates_generation");
            if(generation<1||!live.hasUUID(AutomobilityAdapter.VEHICLE_TAG)||!live.hasUUID(AutomobilityAdapter.TRIP_TAG)
                    ||!vehicleId.equals(live.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                    ||!trip.id().equals(live.getUUID(AutomobilityAdapter.TRIP_TAG)))return null;
            try{
                var saved=TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData");
                return saved.getLong("huntersgates_generation")==generation
                        &&saved.hasUUID(AutomobilityAdapter.VEHICLE_TAG)&&saved.hasUUID(AutomobilityAdapter.TRIP_TAG)
                        &&vehicleId.equals(saved.getUUID(AutomobilityAdapter.VEHICLE_TAG))
                        &&trip.id().equals(saved.getUUID(AutomobilityAdapter.TRIP_TAG))?auto:null;
            }catch(Exception malformed){return null;}
        }
        public static boolean interruptRoadFreight(ServerLevel level,UUID vehicleId,UUID incidentId,long generation,String nativeData){
            var c=level==null?null:context(level.getServer());if(c==null||c.level!=level||vehicleId==null||incidentId==null||generation<1)return false;
            var incident=c.city.incident(incidentId);var original=c.transport.vehicle(vehicleId);
            if(incident==null||incident.kind()!=CityLifeState.IncidentKind.ROAD_ACCIDENT||incident.nativeResolved()
                    ||incident.status()==CityLifeState.IncidentStatus.CLOSED||!incident.source().equals("native-vehicle:"+vehicleId)||original==null)return false;
            var body=level.getEntity(original.entityId());
            if(!(body instanceof io.github.foundationgames.automobility.entity.AutomobileEntity automobile)
                    ||!body.isAlive()||body.isRemoved()||!body.getPassengers().isEmpty()||!body.getPersistentData().hasUUID("huntersgates_vehicle")
                    ||!vehicleId.equals(body.getPersistentData().getUUID("huntersgates_vehicle"))
                    ||body.getPersistentData().getLong("huntersgates_generation")!=generation
                    ||!body.getPersistentData().hasUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)
                    ||!incidentId.equals(body.getPersistentData().getUUID(com.huntersandgates.citylife.CityDisasterService.ACCIDENT)))return false;
            var tickets=c.transport.passengers(vehicleId);if(tickets.size()!=1)return false;
            var trip=tickets.getFirst();var key=BusinessFreightManifest.parse(trip.cargo());
            var s=key==null?null:c.food.economy().regionalShipment(key.sequence()).orElse(null);
            if(s==null||!matches(s,trip)||!Set.of(CargoPhase.CARRIER,CargoPhase.AT_DESTINATION,CargoPhase.RECOVERY).contains(s.phase()))return false;
            if(c.transport.changes()>Long.MAX_VALUE-2||nativeData==null||nativeData.isBlank()||nativeData.length()>131_072)return false;
            if(!com.huntersandgates.transport.vehicle.NativeRegionalVehicleCheckpoint.markObserved(
                    automobile,vehicleId,incidentId,generation,trip.id()))return false;
            // A source recovery reference must never outlive an unsaved incident
            // identity. Retain the actual original body snapshot and incident in
            // Society before Food can point at them, then cancel the paid ticket.
            String snapshot;
            try{
                var observed=AutomobilityAdapter.capture(automobile);
                var marker=com.huntersandgates.transport.service.RegionalVehicleCheckpoint.marker(observed).orElse(null);
                if(marker==null||!com.huntersandgates.transport.service.RegionalVehicleCheckpoint.complete(observed,marker))return false;
                snapshot=observed.toString();
                // Both saved cuts retain one actual observation and the same
                // components. Detaching the ticket cannot normalize attachments
                // or reuse the caller's older pre-checkpoint body serialization.
                var detached=observed.copy();detached.getCompound("NeoForgeData").remove(AutomobilityAdapter.TRIP_TAG);
                nativeData=detached.toString();
            }
            catch(Exception unavailable){return false;}
            if(snapshot.length()>131_072||nativeData.length()>131_072)return false;
            c.transport.captureVehicle(vehicleId,snapshot,
                    original.odometer(),original.condition(),original.status());
            SocietyServices.changed(level.getServer());
            if(!c.checkpoint.saveSociety())return false;
            var recovery=new RegionalShipment.Recovery(trip.id(),trip.cargo(),trip.origin(),trip.destination(),vehicleId,incidentId,generation,"");
            if(s.phase()==CargoPhase.RECOVERY){if(!recovery.equals(s.recovery())||!c.checkpoint.saveFood())return false;}
            else if(!update(c,s,s.with(CargoPhase.RECOVERY,s.driverLeg(),recovery,s.carrier())))return false;
            if(!c.transport.interruptPhysicalPublicFreight(vehicleId,TransportService.clock(level.getServer()),nativeData))return false;
            SocietyServices.changed(level.getServer());return c.checkpoint.saveSociety();
        }
    }
}
