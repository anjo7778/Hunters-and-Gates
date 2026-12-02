package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityNavigationService;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Native tickets remain authoritative, including real proximity, funding, capacity and boarding rules. */
final class PhoneTravelService {
    private record Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip,PhoneVehicleService.Offer vehicle){
        Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip){
            this(row,origin,destination,route,trip,null);
        }
    }
    private record Lease(UUID actor,UUID token,long tick,List<Offer> offers){}
    private static final Map<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private static final Set<TransportState.Mode> MODES=Set.of(TransportState.Mode.TAXI,TransportState.Mode.BUS,
            TransportState.Mode.METRO,TransportState.Mode.REGIONAL_RAIL,TransportState.Mode.INTERCITY_RAIL,
            TransportState.Mode.INTERNATIONAL_RAIL,TransportState.Mode.FERRY,TransportState.Mode.FLIGHT);
    private PhoneTravelService(){}
    static void invalidate(ServerPlayer player){LEASES.remove(player);}
    private static SocietyServicesState services(ServerPlayer viewer){
        var level=viewer.server.overworld();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!ModernWorldServer.enabled(level)||plan==null)return null;
        var state=SocietyServices.state(viewer.server);
        return state!=null&&plan.fingerprint().equals(state.cityLife().infrastructureFingerprint())?state:null;
    }
    static PhoneTravel.View open(ServerPlayer viewer){
        CountryServer.requireThread(viewer.server);invalidate(viewer);
        return snapshot(viewer,true,"Open near a completed departure, dealership or garage. Reopen for fresh native service and vehicle quotes.");
    }
    private static boolean readyPublic(ServerPlayer viewer,SocietyServicesState services,InfrastructurePlan.Facility f){
        if(f==null||!InfrastructureServer.isReady(viewer.server.overworld(),f.id()))return false;
        var p=services.cityLife().property(f.id());
        return p!=null&&p.owner().kind()==CityLifeState.OwnerKind.PUBLIC;
    }
    private static boolean near(ServerPlayer viewer,InfrastructurePlan.Facility f){
        return viewer.level().dimension().equals(Level.OVERWORLD)
                &&viewer.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=24*24
                &&viewer.distanceToSqr(Vec3.atCenterOf(f.terminal()))<=24*24;
    }
    private static PhoneTravel.Row row(String title,String detail,long fare,long departure,long arrival,PhoneTravel.Action action){
        return new PhoneTravel.Row(PhoneInbox.clean(title,PhoneTravel.MAX_TITLE),PhoneInbox.clean(detail,PhoneTravel.MAX_DETAIL),
                fare,departure,arrival,action);
    }
    private static boolean modeReady(TransportState.Mode mode){
        return MODES.contains(mode)&&(TransportService.nativeMode(mode)?ModList.get().isLoaded("mtr"):ModList.get().isLoaded("automobility"));
    }
    private static Offer direct(ServerPlayer viewer,SocietyServicesState services,InfrastructurePlan plan,TransportState.Route r){
        var state=services.transport();
        if(r==null||!PhoneTravel.publicRoute(r.id())||!modeReady(r.mode())||r.status()!=TransportState.ServiceStatus.READY
                ||!state.available(r))return null;
        var from=plan.facility(r.origin()).orElse(null);var to=plan.facility(r.destination()).orElse(null);
        if(!readyPublic(viewer,services,from)||!readyPublic(viewer,services,to)||!near(viewer,from)
                ||!state.options().internationalTravel()&&from.countryId()!=to.countryId())return null;
        long now=TransportService.clock(viewer.server);
        if(now>Long.MAX_VALUE-r.interval()-r.duration())return null;
        long depart=TransportState.departure(now,r.interval());
        return new Offer(row(r.mode().name().replace('_',' ')+" · "+to.address(),
                "From "+from.address()+" · native direct service · "+r.distance()+" blocks. Fare and route rechecked before payment.",
                r.fare(),depart,depart+r.duration(),PhoneTravel.Action.BOOK),from.id(),to.id(),r,null);
    }
    private static PhoneTravel.View snapshot(ServerPlayer viewer,boolean authorize,String message){
        var services=services(viewer);
        if(services==null)return PhoneTravel.unavailable("Modern transport registry unavailable in this world.");
        var plan=InfrastructureServer.planFor(viewer.server.overworld()).orElseThrow();
        var state=services.transport();var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,viewer.getUUID());
        var offers=new ArrayList<Offer>();
        if(CityNavigationService.active(viewer))offers.add(new Offer(row("Active road navigation","Stop current native road guidance.",0,-1,-1,
                PhoneTravel.Action.STOP_NAVIGATION),"","",null,null));
        for(var t:state.trips().stream().filter(t->actor.equals(t.actor())&&!t.terminal()&&(t.purpose()==TransportState.Purpose.PERSONAL||t.purpose()==TransportState.Purpose.EMERGENCY))
                .sorted(Comparator.comparing(TransportState.Trip::id)).limit(4).toList()){
            String destination=plan.facility(t.destination()).map(InfrastructurePlan.Facility::address).orElse("Registered destination");
            boolean medical=t.purpose()==TransportState.Purpose.EMERGENCY;
            String detail=t.status()+" · paid "+t.paid()+" gold · unused fare "+t.refundable()+" gold."
                    +(medical?" Medical transport only; treatment is separate. Leaving your ambulance ends unfinished travel after a brief wait.":"");
            if(t.dispatching()){
                String pickupId=state.route(t.currentRoute()).destination();
                var roadside=com.huntersandgates.transport.service.MedicalPickup.parse(pickupId);
                String pickup=roadside!=null?roadside.label():plan.facility(pickupId).map(InfrastructurePlan.Facility::address).orElse("Registered pickup");
                detail=(t.materialized()?"Ambulance travelling to ":"Dispatch waiting for safe departure to ")+pickup
                        +" · "+t.refundable()+" gold unused. Remain nearby; reopen to refresh.";
            }else if(t.medicalDispatch()&&!t.materialized())detail=(t.clinician()==null?"Ambulance pickup reached":
                    com.huntersandgates.citylife.CityMedicalResponse.pickupAssessed(viewer.serverLevel(),t)
                        ?"Clinician assessment complete · optional treatment in Safety":"Ambulance pickup reached · wait for your clinician's physical assessment")
                    +" · stand within six blocks of the departure lane. "+t.refundable()+" gold unused; treatment separate.";
            var boardAction=!t.dispatching()&&(t.status()==TransportState.Status.WAITING||t.status()==TransportState.Status.BOARDING
                    ||t.status()==TransportState.Status.TRANSFER||medical&&!t.materialized())
                    ?PhoneTravel.Action.BOARD:PhoneTravel.Action.NONE;
            offers.add(new Offer(row((medical?"Ambulance · ":"Your ticket · ")+destination,detail,t.paid(),-1,-1,boardAction),"","",null,t));
            if(!t.materialized()||t.dispatching())offers.add(new Offer(row("Cancel ticket · "+destination,detail,t.refundable(),-1,-1,PhoneTravel.Action.CANCEL),"","",null,t));
        }
        if(viewer.level().dimension().equals(Level.OVERWORLD)){
            for(var vehicle:PhoneVehicleService.offers(viewer))
                offers.add(new Offer(vehicle.row(),"","",null,null,vehicle));
            // Bound work: list registered ready direct services only, without invoking route generation on phone open.
            state.routes().stream().filter(r->PhoneTravel.publicRoute(r.id())&&modeReady(r.mode())&&r.status()==TransportState.ServiceStatus.READY)
                    .sorted(Comparator.comparing(TransportState.Route::id)).map(r->direct(viewer,services,plan,r)).filter(java.util.Objects::nonNull)
                    .limit(16).forEach(offers::add);
            var origin=plan.facilities().stream().filter(f->f.kind()!=FacilityKind.ISLAND_ESTATE&&near(viewer,f)&&readyPublic(viewer,services,f))
                    .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->viewer.distanceToSqr(Vec3.atCenterOf(f.terminal())))
                            .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
            if(origin!=null){
                plan.facilities().stream().filter(f->!f.id().equals(origin.id())&&f.kind()!=FacilityKind.ISLAND_ESTATE
                                &&readyPublic(viewer,services,f))
                        .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->viewer.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                                .thenComparing(InfrastructurePlan.Facility::id)).limit(8).forEach(f->
                            offers.add(new Offer(row("Road GPS · "+f.address(),"From "+origin.address()+" · actual native road routing, subject to closures.",
                                    0,-1,-1,PhoneTravel.Action.NAVIGATE),origin.id(),f.id(),null,null)));
            }
        }
        var visible=List.copyOf(offers.subList(0,Math.min(offers.size(),PhoneTravel.MAX_ROWS)));
        UUID token=null;
        if(authorize&&visible.stream().anyMatch(o->o.row().action()!=PhoneTravel.Action.NONE)){
            token=UUID.randomUUID();LEASES.put(viewer,new Lease(viewer.getUUID(),token,viewer.server.overworld().getGameTime(),visible));
        }
        return new PhoneTravel.View(true,visible.stream().map(Offer::row).toList(),token,PhoneInbox.clean(message,PhoneTravel.MAX_DETAIL));
    }
    static PhoneNetwork.TravelReply act(ServerPlayer viewer,PhoneNetwork.TravelRequest request){
        CountryServer.requireThread(viewer.server);
        var lease=LEASES.get(viewer);
        if(lease==null||!lease.token().equals(request.token()))return denied(request,"Travel quote expired or already used.");
        invalidate(viewer);
        if(!viewer.isAlive()||viewer.isSpectator()||viewer.isRemoved()
                ||!(SmartphoneItem.ownedBy(viewer.getMainHandItem(),viewer)||SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer))
                ||!PhoneTravel.validLease(lease.actor(),viewer.getUUID(),lease.token(),request.token(),lease.tick(),viewer.server.overworld().getGameTime())
                ||request.index()<0||request.index()>=lease.offers().size())
            return denied(request,"Hold your own phone and refresh the expired travel quote.");
        var services=services(viewer);
        if(services==null)return denied(request,"Native transport registry unavailable.");
        var offer=lease.offers().get(request.index());
        if(offer.row().action()!=request.action()||request.action()==PhoneTravel.Action.NONE)return denied(request,"Invalid travel choice.");
        var plan=InfrastructureServer.planFor(viewer.server.overworld()).orElseThrow();
        var state=services.transport();
        String message;
        switch(request.action()){
            case BOOK -> {
                var current=direct(viewer,services,plan,state.route(offer.route().id()));
                if(current==null||!current.route().equals(offer.route())||!PhoneTravel.sameServiceQuote(offer.row(),current.row()))
                    message="Route or departure changed. Reopen the phone.";
                else{
                    var q=TransportService.quote(viewer.server,offer.origin(),offer.destination(),offer.row().fare(),Set.of(offer.route().mode()));
                    if(!q.available()||q.fare()!=offer.row().fare()||q.departure()!=current.row().departure()
                            ||q.arrival()!=current.row().arrival()||!q.legs().equals(List.of(offer.route())))
                        message="Native route quote changed. Review the departure terminal or reopen your phone.";
                    else message=TransportService.requestPassengerTrip(viewer,offer.origin(),offer.destination(),Set.of(offer.route().mode()),q.fare()).message();
                }
            }
            case BOARD,CANCEL -> {
                var current=state.trip(offer.trip().id());
                var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,viewer.getUUID());
                if(current==null||!actor.equals(current.actor())||current.terminal()||current.purpose()!=offer.trip().purpose()
                        ||current.purpose()!=TransportState.Purpose.PERSONAL&&current.purpose()!=TransportState.Purpose.EMERGENCY
                        ||current.status()!=offer.trip().status()||current.leg()!=offer.trip().leg()
                        ||current.materialized()!=offer.trip().materialized())
                    message="Ticket state changed; reopen the phone.";
                else if(request.action()==PhoneTravel.Action.BOARD)message=TransportService.board(viewer,current.id()).message();
                else message=TransportService.cancelTrip(viewer.server,viewer.getUUID(),current.id()).message();
            }
            case NAVIGATE -> {
                var from=plan.facility(offer.origin()).orElse(null);var to=plan.facility(offer.destination()).orElse(null);
                message=readyPublic(viewer,services,from)&&readyPublic(viewer,services,to)&&near(viewer,from)
                        ?CityNavigationService.start(viewer,from.id(),to.id()):"Departure facility changed or is too far away.";
            }
            case STOP_NAVIGATION -> message=CityNavigationService.stop(viewer);
            case BUY_VEHICLE,BUY_USED_VEHICLE,SELL_VEHICLE,RENT_VEHICLE,COLLECT_VEHICLE,STORE_VEHICLE,RETURN_RENTAL,REPAIR_VEHICLE -> {
                message=PhoneVehicleService.execute(viewer,offer.vehicle()).message();
                PhoneSafetyService.invalidate(viewer);PhoneCredentialService.invalidate(viewer);
            }
            default -> message="Invalid travel action.";
        }
        PhoneBankSessions.invalidate(viewer);
        var bank=PhoneBank.view(PhoneBank.quote(viewer.getUUID(),PlayerGuildFunds.balance(viewer),
                services.commerce().payments().stream().filter(p->p.owner.equals(CommerceState.Owner.player(viewer.getUUID())))
                        .map(p->new PhoneBank.Receipt(viewer.getUUID(),p.id,p.amount,p.reason)).toList()),null,
                "Reopen your phone before collecting proceeds.");
        return new PhoneNetwork.TravelReply(request.token(),snapshot(viewer,false,message),bank);
    }
    private static PhoneNetwork.TravelReply denied(PhoneNetwork.TravelRequest r,String message){
        return new PhoneNetwork.TravelReply(r.token(),PhoneTravel.unavailable(message),PhoneBank.unavailable("Reopen the phone to refresh your wallet."));
    }
}
