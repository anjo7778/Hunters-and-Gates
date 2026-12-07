package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.society.WorldCurrencyLabels;
import com.huntersandgates.transport.service.PrivateAircraftService;
import com.huntersandgates.transport.service.PrivateAirService;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.TransportState.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** A bounded view of actual native private aircraft and charter guest
 * permissions. PhoneTravelService owns the held-device one-use lease. */
public final class PhoneAirService {
    public record Choice(PhoneTravel.Action action,String facility,String model,UUID registration,UUID ticket,UUID guest){}
    public record Offer(UUID actor,Choice choice,PhoneTravel.Row row,Vehicle original,long propertyVersion){}
    private record Context(TransportState state,InfrastructurePlan plan,com.huntersandgates.citylife.CityLifeState city){}
    private PhoneAirService(){}
    private static Context context(ServerPlayer p){
        CountryServer.requireThread(p.server);
        if(!ModList.get().isLoaded("hunter_society")||!p.isAlive()||p.isRemoved()||p.isSpectator()
                ||p.serverLevel()!=p.server.overworld())return null;
        var plan=InfrastructureServer.planFor(p.serverLevel()).orElse(null);
        var state=TransportService.state(p.server);var city=CityLifeService.state(p.server);
        return plan==null||state==null||city==null||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ?null:new Context(state,plan,city);
    }
    private static boolean personal(ServerPlayer p,Vehicle v){
        return v!=null&&v.owner().equals(new Actor(ActorKind.PLAYER,p.getUUID()))&&v.renter()==null;
    }
    private static PhoneTravel.Row row(String title,String detail,long fare,PhoneTravel.Action action){
        return new PhoneTravel.Row(PhoneInbox.clean(title,PhoneTravel.MAX_TITLE),PhoneInbox.clean(detail,PhoneTravel.MAX_DETAIL),fare,-1,-1,action);
    }
    private static Offer quote(ServerPlayer p,Context c,Choice q){
        if(q==null||p.isPassenger())return null;
        var facility=c.plan().facility(q.facility()).orElse(null);
        var property=c.city().property(q.facility());
        if(facility==null||property==null)return null;
        var vehicle=q.registration()==null?null:c.state().vehicle(q.registration());
        if(q.action().guestAction()){
            if(!ModList.get().isLoaded("mtr")||vehicle==null||q.ticket()==null||q.guest()==null
                    ||facility.kind()!=FacilityKind.AIRPORT||!TransportService.publicPassengerStop(p,facility)
                    ||p.distanceToSqr(Vec3.atCenterOf(facility.entrance()))>24*24
                    ||p.distanceToSqr(Vec3.atCenterOf(facility.terminal()))>24*24)return null;
            boolean invite=q.action()==PhoneTravel.Action.INVITE_CHARTER_GUEST;
            var ticket=c.state().trip(q.ticket());
            if(ticket==null||!facility.id().equals(ticket.origin())
                    ||!PrivateAirService.guestChangeAllowed(c.state(),p.getUUID(),q.ticket(),q.registration(),q.guest(),invite))return null;
            var guest=p.server.getPlayerList().getPlayer(q.guest());
            if(invite&&guest==null)return null;
            String name=guest==null?"Offline named guest":guest.getGameProfile().getName();
            return new Offer(p.getUUID(),q,row((invite?"Invite · ":"Revoke · ")+name,
                    (invite?"Allow boarding on this exact charter. Guest needs a matching paid flight ticket.":"Remove this named guest's boarding permission before departure.")
                    +" Named guests: "+vehicle.keys().size()+"/16.",0,q.action()),vehicle,property.version());
        }
        if(!q.action().aircraftAction()||!ModList.get().isLoaded("simpleplanes")
                ||!PrivateAircraftService.enabled()||!PrivateAircraftService.supports(q.model(),facility)
                ||!PrivateAircraftService.mayUseFacility(p,facility)
                ||!PrivateAircraftService.atFacility(p,facility)||!p.serverLevel().hasChunkAt(p.blockPosition()))return null;
        var model=PrivateAircraftService.offers().stream().filter(o->o.model().equals(q.model())).findFirst().orElse(null);
        if(model==null||q.registration()!=null&&(!personal(p,vehicle)||!vehicle.model().equals(q.model())||vehicle.trip()!=null))return null;
        long price=0;String title,detail;
        switch(q.action()){
            case BUY_AIRCRAFT -> {
                if(q.registration()!=null||c.state().vehicles().size()>=TransportState.MAX_VEHICLES)return null;
                price=model.price();title="Buy · "+model.label();
                detail=price+WorldCurrencyLabels.forCurrency(" Credits · ",WorldCredits.displaysCredits(p))+model.seats()+" seats. Native engine, initial fuel and storage. Collect here; fly with native controls.";
            }
            case COLLECT_AIRCRAFT -> {
                if(vehicle==null||vehicle.status()!=VehicleStatus.STORED||!vehicle.garage().equals(facility.id()))return null;
                title="Collect · "+model.label();detail="Original stored aircraft at "+facility.address()+". The actual apron must be clear.";
            }
            case STORE_AIRCRAFT -> {
                if(vehicle==null||!PrivateAircraftService.canStore(p,vehicle.id(),facility.id()))return null;
                title="Store · "+model.label();detail="Secure the landed aircraft, native fuel, upgrades and cargo together at "+facility.address()+".";
            }
            case REPAIR_AIRCRAFT -> {
                if(vehicle==null||!vehicle.garage().equals(facility.id()))return null;
                price=PrivateAircraftService.repairQuote(p,vehicle.id());
                if(price<1)return null;
                title="Repair · "+model.label();detail=price+WorldCurrencyLabels.forCurrency(" Credits · restore actual native health. Does not recreate lost components or cargo.",WorldCredits.displaysCredits(p));
            }
            default -> {return null;}
        }
        return new Offer(p.getUUID(),q,row(title,detail,price,q.action()),vehicle,property.version());
    }
    private static void add(List<Offer> result,ServerPlayer p,Context c,Choice q,int max){
        if(result.size()>=max)return;
        var offer=quote(p,c,q);if(offer!=null)result.add(offer);
    }
    public static List<Offer> aircraft(ServerPlayer p){
        var c=context(p);if(c==null||!ModList.get().isLoaded("simpleplanes")||p.isPassenger())return List.of();
        var result=new ArrayList<Offer>();
        var local=c.plan().facilities().stream().filter(f->PrivateAircraftService.atFacility(p,f)
                &&PrivateAircraftService.mayUseFacility(p,f)
                &&PrivateAircraftService.offers().stream().anyMatch(o->PrivateAircraftService.supports(o.model(),f)))
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->p.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        var owned=c.state().vehicles().stream().filter(v->personal(p,v)&&PrivateAircraftService.supported(v.model()))
                .sorted(Comparator.comparing(Vehicle::id)).limit(4).toList();
        for(var v:owned){
            var status=PrivateAircraftService.status(p,v.id());
            String storage=c.plan().facility(v.garage()).map(InfrastructurePlan.Facility::address).orElse("Registered air facility");
            if(status.available()&&result.size()<8)result.add(new Offer(p.getUUID(),null,row("Aircraft · "+v.model(),
                    status.message()+" · condition "+status.condition()+"% · fuel items "+status.fuelItems()+" · burn ticks "+status.burnTicks()
                    +". Last saved if unloaded. Storage: "+storage,0,PhoneTravel.Action.NONE),null,-1));
            for(var f:local)for(var action:List.of(PhoneTravel.Action.COLLECT_AIRCRAFT,PhoneTravel.Action.STORE_AIRCRAFT,PhoneTravel.Action.REPAIR_AIRCRAFT))
                add(result,p,c,new Choice(action,f.id(),v.model(),v.id(),null,null),8);
        }
        for(var f:local)for(var model:PrivateAircraftService.offers())
            add(result,p,c,new Choice(PhoneTravel.Action.BUY_AIRCRAFT,f.id(),model.model(),null,null,null),8);
        return List.copyOf(result);
    }
    public static List<Offer> guests(ServerPlayer p){
        var c=context(p);if(c==null||!ModList.get().isLoaded("mtr")||p.isPassenger())return List.of();
        var result=new ArrayList<Offer>();
        var ticket=c.state().trips().stream().filter(t->!t.terminal()&&!t.materialized()
                &&t.actor().equals(new Actor(ActorKind.PLAYER,p.getUUID()))
                &&PrivateAirService.charteredAircraft(c.state().route(t.currentRoute()))!=0).findFirst().orElse(null);
        if(ticket==null)return List.of();
        long aircraft=PrivateAirService.charteredAircraft(c.state().route(ticket.currentRoute()));
        var v=c.state().vehicle(PrivateAirService.recordId(p.serverLevel(),aircraft));
        if(v==null)return List.of();
        for(UUID id:v.keys().stream().sorted().toList())
            add(result,p,c,new Choice(PhoneTravel.Action.REVOKE_CHARTER_GUEST,ticket.origin(),v.model(),v.id(),ticket.id(),id),8);
        for(var guest:p.server.getPlayerList().getPlayers().stream().filter(g->g.isAlive()&&!g.isSpectator()
                &&!g.getUUID().equals(p.getUUID())&&!v.keys().contains(g.getUUID())).sorted(Comparator.comparing(ServerPlayer::getUUID)).limit(8).toList())
            add(result,p,c,new Choice(PhoneTravel.Action.INVITE_CHARTER_GUEST,ticket.origin(),v.model(),v.id(),ticket.id(),guest.getUUID()),8);
        return List.copyOf(result);
    }
    public static TransportService.TripResult execute(ServerPlayer p,Offer expected){
        var c=context(p);
        if(c==null||expected==null||expected.choice()==null||!p.getUUID().equals(expected.actor())
                ||p.server.getPlayerList().getPlayer(p.getUUID())!=p||!expected.equals(quote(p,c,expected.choice())))
            return new TransportService.TripResult(false,"Aircraft, facility or guest permission changed. Reopen the phone.",null);
        var q=expected.choice();
        return switch(q.action()){
            case BUY_AIRCRAFT -> PrivateAircraftService.purchase(p,q.facility(),q.model(),expected.row().fare());
            case COLLECT_AIRCRAFT -> PrivateAircraftService.collect(p,q.registration());
            case STORE_AIRCRAFT -> PrivateAircraftService.store(p,q.registration(),q.facility());
            case REPAIR_AIRCRAFT -> PrivateAircraftService.repairQuoted(p,q.registration(),expected.row().fare());
            case INVITE_CHARTER_GUEST,REVOKE_CHARTER_GUEST -> PrivateAirService.setGuest(p,q.ticket(),q.registration(),q.guest(),
                    q.action()==PhoneTravel.Action.INVITE_CHARTER_GUEST);
            default -> new TransportService.TripResult(false,"Invalid aircraft transaction.",null);
        };
    }
}
