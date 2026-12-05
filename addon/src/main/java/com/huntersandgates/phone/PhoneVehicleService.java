package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.service.VehicleOwnershipService;
import com.huntersandgates.transport.service.NativeVehicleAcquisition;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.huntersandgates.transport.vehicle.RoadVehicleBackends;
import com.huntersandgates.transport.vehicle.RoadVehicleCatalog;
import com.huntersandgates.transport.vehicle.RoadModelBinding;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Read-only, owner-bound garage/dealer offers. No parallel stock, ownership,
 * payment or vehicle registry. PhoneTravelService owns the one-use lease. */
public final class PhoneVehicleService {
    public static final int MAX_OFFERS=20;
    public record Choice(PhoneTravel.Action action,String dealer,String garage,String model,int days,UUID registration){}
    public record Offer(UUID actor,Choice choice,PhoneTravel.Row row,Vehicle original,long dealerVersion,long garageVersion,long day,String sourceItem){}
    private record Context(CityLifeState city,TransportState transit,InfrastructurePlan plan){}
    private PhoneVehicleService(){}
    private static Context context(ServerPlayer p){
        CountryServer.requireThread(p.server);
        if(!p.isAlive()||p.isRemoved()||p.isSpectator()||p.isPassenger()
                ||!p.level().dimension().equals(Level.OVERWORLD)
                ||!ModList.get().isLoaded("hunter_society")||!RoadVehicleBackends.available()
                ||!ModernWorldServer.enabled(p.serverLevel()))return null;
        var plan=InfrastructureServer.planFor(p.serverLevel()).orElse(null);
        var city=CityLifeService.state(p.server);var transit=TransportService.state(p.server);
        return plan==null||city==null||transit==null||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ?null:new Context(city,transit,plan);
    }
    private static boolean near(ServerPlayer p,InfrastructurePlan.Facility f){
        return f!=null&&p.serverLevel().hasChunkAt(f.entrance())&&p.serverLevel().hasChunkAt(f.terminal())
                &&p.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=24*24
                &&p.distanceToSqr(Vec3.atCenterOf(f.terminal()))<=24*24;
    }
    private static boolean dealer(ServerPlayer p,Context c,InfrastructurePlan.Facility f){
        if(f==null||f.kind()!=FacilityKind.DEALERSHIP||!near(p,f)||!InfrastructureServer.isReady(p.serverLevel(),f.id()))return false;
        var property=c.city().property(f.id());
        return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                &&property.mayEnter(p.getUUID(),CityLifeService.cycle(p.server));
    }
    private static boolean garage(ServerPlayer p,InfrastructurePlan.Facility f){
        return f!=null&&(f.kind()==FacilityKind.GARAGE||f.kind()==FacilityKind.PARKING)
                &&CityLifeService.canUseGarage(p,f.id());
    }
    private static boolean personal(ServerPlayer p,Vehicle v){
        return v!=null&&v.owner().equals(new Actor(ActorKind.PLAYER,p.getUUID()))&&v.renter()==null;
    }
    private static boolean rental(ServerPlayer p,Vehicle v){
        return v!=null&&v.owner().kind()==ActorKind.PUBLIC&&p.getUUID().equals(v.renter());
    }
    private static boolean stationary(ServerPlayer p,Vehicle v,InfrastructurePlan.Facility f){
        var e=p.serverLevel().getEntity(v.entityId());
        var backend=RoadVehicleBackends.INSTANCE;
        var auto=e;
        return backend.ready(auto)&&RoadVehicleBackends.matchesModel(auto,v.model())&&!auto.isRemoved()&&backend.grounded(auto)
                &&backend.occupants(auto).isEmpty()&&Math.abs(backend.speed(auto))<=.02
                &&auto.getDeltaMovement().horizontalDistanceSqr()<=.0004
                &&auto.getPersistentData().hasUUID(AutomobilityAdapter.VEHICLE_TAG)
                &&v.id().equals(auto.getPersistentData().getUUID(AutomobilityAdapter.VEHICLE_TAG))
                &&p.distanceToSqr(auto)<=12*12&&auto.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=32*32;
    }
    private static TransportService.Offer model(String id){
        return RoadVehicleCatalog.display(id);
    }
    private static Offer quoted(ServerPlayer p,Context c,Choice choice){
        if(choice==null||!choice.action().vehicleAction())return null;
        var action=choice.action();
        var f=c.plan().facility(choice.garage()).orElse(null);
        var d=choice.dealer().isEmpty()?null:c.plan().facility(choice.dealer()).orElse(null);
        var car=model(choice.model());var v=choice.registration()==null?null:c.transit().vehicle(choice.registration());
        if(car==null||f==null||action!=PhoneTravel.Action.SUPPLY_PUBLIC_BUS&&!garage(p,f)
                ||v!=null&&(!v.garage().equals(f.id())||!v.model().equals(car.model())))return null;
        if(choice.registration()!=null&&v==null)return null;
        boolean atDealer=dealer(p,c,d);
        boolean atGarage=near(p,f);
        long day=CityLifeService.cycle(p.server);
        long price=0;String title,detail;String sourceItem="";
        switch(action){
            case BUY_VEHICLE -> {
                if(!RoadModelBinding.automobility(car.model())||v!=null||choice.registration()!=null||choice.days()!=0||!atDealer||!d.site().equals(f.site())
                        ||c.transit().vehicles().size()>=TransportState.MAX_VEHICLES)return null;
                price=car.price();title="Buy new · "+car.name();
                detail=price+" gold · "+car.seats()+" seats · personal ownership. Collect at "+f.address()+".";
            }
            case BUY_USED_VEHICLE -> {
                if(v==null||choice.days()!=0||!atDealer||!d.site().equals(f.site()))return null;
                var used=VehicleOwnershipService.used(p,d.id()).stream().filter(o->o.registration().equals(v.id())).findFirst().orElse(null);
                if(used==null)return null;
                price=used.price();title="Buy used · "+car.name();
                detail=price+" gold · condition "+v.condition()+"% · "+v.odometer()+" blocks. Original vehicle and parts; collect at "+f.address()+".";
            }
            case SELL_VEHICLE -> {
                if(!personal(p,v)||choice.days()!=0||!atDealer||!d.site().equals(f.site()))return null;
                price=VehicleOwnershipService.buybackQuote(p,d.id(),v.id());
                if(price<1||c.city().publicBalance(d.countryId())<price)return null;
                title="Sell used · "+car.name();detail="Receive "+price+" gold · condition "+v.condition()+"%. Transfer this stored empty vehicle and revoke its old keys.";
            }
            case RENT_VEHICLE -> {
                if(!RoadModelBinding.automobility(car.model())||v!=null||choice.registration()!=null||!choice.dealer().isEmpty()||!atGarage||choice.days()<1||choice.days()>7
                        ||day>Long.MAX_VALUE-choice.days()||c.transit().vehicles().size()>=TransportState.MAX_VEHICLES
                        ||c.transit().vehicles().stream().anyMatch(x->p.getUUID().equals(x.renter())))return null;
                price=Math.max(20,car.price()/20)*choice.days();title="Rent · "+car.name()+" · "+choice.days()+" day(s)";
                detail=price+" gold · through society day "+(day+choice.days())+". Collect and return at "+f.address()+".";
            }
            case COLLECT_VEHICLE -> {
                if(v==null||RoadVehicleBackends.forModel(v.model())==null||choice.days()!=0||!atGarage||!choice.dealer().isEmpty()||v.trip()!=null||v.status()!=VehicleStatus.STORED
                        ||!personal(p,v)&&!(rental(p,v)&&day<=v.rentalUntil()))return null;
                title="Collect · "+car.name();detail="Collect the same registered vehicle at "+f.address()+". The actual departure space must be clear.";
            }
            case STORE_VEHICLE -> {
                if(v==null||choice.days()!=0||!atGarage||!choice.dealer().isEmpty()||v.trip()!=null
                        ||v.status()!=VehicleStatus.PARKED&&v.status()!=VehicleStatus.RENTED
                        ||!personal(p,v)&&!(rental(p,v)&&day<=v.rentalUntil())||!stationary(p,v,f))return null;
                title="Store · "+car.name();detail="Store your stopped, empty vehicle body at "+f.address()+". Original installed parts and cargo are preserved.";
            }
            case RETURN_RENTAL -> {
                if(!rental(p,v)||choice.days()!=0||!atGarage||!choice.dealer().isEmpty()
                        ||v.trip()!=null||v.status()!=VehicleStatus.STORED)return null;
                title="Return rental · "+car.name();detail="Return at "+f.address()+". Empty the native cargo first; paid hire time is not refunded.";
            }
            case REPAIR_VEHICLE -> {
                if(!RoadModelBinding.automobility(car.model())||!personal(p,v)||choice.days()!=0||!atGarage||!choice.dealer().isEmpty()||v.trip()!=null
                        ||v.status()!=VehicleStatus.STORED&&v.status()!=VehicleStatus.WRECKED||v.condition()>=100)return null;
                price=Math.max(1,v.purchasePrice()*(100-v.condition())/500);
                title="Repair · "+car.name();detail=price+" gold · condition "+v.condition()+"% to 100%. Does not recreate lost cargo or destroyed components.";
            }
            case REGISTER_VEHICLE -> {
                if(v!=null||choice.registration()!=null||choice.days()!=0||!atDealer||!d.site().equals(f.site())
                        ||!NativeVehicleAcquisition.mayRegister(p,d.id(),f.id())
                        ||!car.model().equals(NativeVehicleAcquisition.model(p.getOffhandItem())))return null;
                sourceItem=NativeVehicleAcquisition.snapshot(p,p.getOffhandItem());
                if(sourceItem.isEmpty())return null;
                title="Register original · "+car.name();
                detail="Move the one original vehicle item in your off hand, including its native parts and fuel, into your garage at "+f.address()+". No new vehicle is purchased.";
            }
            case SUPPLY_PUBLIC_BUS -> {
                if(v!=null||choice.registration()!=null||choice.days()!=0||!choice.dealer().isEmpty())return null;
                var quote=NativeVehicleAcquisition.fleetQuote(p,f.id());
                if(quote==null||!car.model().equals(quote.model()))return null;
                sourceItem=quote.original();price=quote.price();title="Supply public bus · "+car.name();
                detail="Receive "+price+" gold from the city's available funds. Transfer the original bus in your off hand to this terminal's finite public fleet.";
            }
            default -> {return null;}
        }
        if(price<0||price>PhoneTravel.MAX_FARE)return null;
        var row=new PhoneTravel.Row(PhoneInbox.clean(title,PhoneTravel.MAX_TITLE),PhoneInbox.clean(detail,PhoneTravel.MAX_DETAIL),price,-1,-1,action);
        return new Offer(p.getUUID(),choice,row,v,d==null?-1:c.city().property(d.id()).version(),
                c.city().property(f.id()).version(),day,sourceItem);
    }
    private static void add(List<Offer> list,ServerPlayer p,Context c,Choice choice){
        if(list.size()>=MAX_OFFERS)return;
        var offer=quoted(p,c,choice);if(offer!=null)list.add(offer);
    }
    private static Choice forVehicle(PhoneTravel.Action action,String dealer,Vehicle v){
        return new Choice(action,dealer,v.garage(),v.model(),0,v.id());
    }
    /** A bounded local catalogue. Prefer existing personal vehicles and used
     * stock, then all six new models at the nearest authorized same-city garage.
     * A rental counter shows all models for one day and longer options if room. */
    public static List<Offer> offers(ServerPlayer p){
        var c=context(p);if(c==null)return List.of();
        var result=new ArrayList<Offer>();
        String heldOriginal=NativeVehicleAcquisition.model(p.getOffhandItem());
        if(heldOriginal!=null)for(var terminal:c.plan().facilities().stream()
                .filter(f->(f.kind()==FacilityKind.BUS_STOP||f.kind()==FacilityKind.BUS_TERMINAL)&&near(p,f))
                .sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).limit(2).toList())
            add(result,p,c,new Choice(PhoneTravel.Action.SUPPLY_PUBLIC_BUS,"",terminal.id(),heldOriginal,0,null));
        var local=c.plan().facilities().stream().filter(f->garage(p,f)&&near(p,f))
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->p.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        var d=c.plan().facilities().stream().filter(f->dealer(p,c,f))
                .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->p.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
        var owned=c.transit().vehicles().stream().filter(v->personal(p,v)||rental(p,v)).sorted(Comparator.comparing(Vehicle::id)).toList();
        for(var v:owned.stream().filter(v->local.stream().anyMatch(f->v.garage().equals(f.id()))).limit(4).toList()){
            add(result,p,c,forVehicle(PhoneTravel.Action.COLLECT_VEHICLE,"",v));
            add(result,p,c,forVehicle(PhoneTravel.Action.STORE_VEHICLE,"",v));
            add(result,p,c,forVehicle(PhoneTravel.Action.RETURN_RENTAL,"",v));
            add(result,p,c,forVehicle(PhoneTravel.Action.REPAIR_VEHICLE,"",v));
        }
        if(d!=null){
            for(var v:owned.stream().filter(v->personal(p,v)&&v.status()==VehicleStatus.STORED).limit(4).toList())
                add(result,p,c,forVehicle(PhoneTravel.Action.SELL_VEHICLE,d.id(),v));
            for(var used:VehicleOwnershipService.used(p,d.id()).stream().limit(4).toList()){
                var v=c.transit().vehicle(used.registration());
                if(v!=null)add(result,p,c,forVehicle(PhoneTravel.Action.BUY_USED_VEHICLE,d.id(),v));
            }
            var storage=c.plan().bySite(d.site()).stream().filter(f->garage(p,f))
                    .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->Vec3.atCenterOf(d.entrance()).distanceToSqr(Vec3.atCenterOf(f.entrance())))
                            .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
            if(storage!=null){
                String original=NativeVehicleAcquisition.model(p.getOffhandItem());
                if(original!=null)add(result,p,c,new Choice(PhoneTravel.Action.REGISTER_VEHICLE,d.id(),storage.id(),original,0,null));
                for(var model:TransportService.OFFERS)
                    add(result,p,c,new Choice(PhoneTravel.Action.BUY_VEHICLE,d.id(),storage.id(),model.model(),0,null));
            }
        }
        if(!local.isEmpty()&&c.transit().vehicles().stream().noneMatch(v->p.getUUID().equals(v.renter()))){
            for(int days:new int[]{1,3,7})for(var model:TransportService.OFFERS)
                add(result,p,c,new Choice(PhoneTravel.Action.RENT_VEHICLE,"",local.getFirst().id(),model.model(),days,null));
        }
        return List.copyOf(result);
    }
    /** Invoked only after the phone's held-owner, single-use lease check.
     * Recompute every quoted property/price/registration and delegate once. */
    public static TransportService.TripResult execute(ServerPlayer p,Offer expected){
        var c=context(p);
        if(c==null||expected==null||!p.getUUID().equals(expected.actor())
                ||p.server.getPlayerList().getPlayer(p.getUUID())!=p||!expected.equals(quoted(p,c,expected.choice())))
            return new TransportService.TripResult(false,"Vehicle, price or facility authorization changed. Reopen your phone.",null);
        var q=expected.choice();long price=expected.row().fare();
        return switch(q.action()){
            case BUY_VEHICLE -> TransportService.purchaseVehicle(p,q.dealer(),q.garage(),q.model());
            case BUY_USED_VEHICLE -> VehicleOwnershipService.buyUsed(p,q.dealer(),q.registration(),price);
            case SELL_VEHICLE -> VehicleOwnershipService.sellUsed(p,q.dealer(),q.registration(),price);
            case RENT_VEHICLE -> TransportService.rentVehicle(p,q.garage(),q.model(),q.days());
            case COLLECT_VEHICLE -> RoadTrafficServer.collect(p,q.registration());
            case STORE_VEHICLE -> RoadTrafficServer.store(p,q.registration());
            case RETURN_RENTAL -> TransportService.returnRental(p,q.registration());
            case REPAIR_VEHICLE -> TransportService.repairVehicle(p,q.registration());
            case REGISTER_VEHICLE -> NativeVehicleAcquisition.register(p,q.dealer(),q.garage(),expected.sourceItem());
            case SUPPLY_PUBLIC_BUS -> NativeVehicleAcquisition.supplyFleet(p,q.garage(),
                    new NativeVehicleAcquisition.FleetQuote(q.model(),expected.sourceItem(),price));
            default -> new TransportService.TripResult(false,"Invalid vehicle transaction.",null);
        };
    }
}
