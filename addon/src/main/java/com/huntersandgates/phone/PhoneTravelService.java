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
import com.huntersandgates.transport.service.PrivateAirService;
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
    private record Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip,
                         PhoneVehicleService.Offer vehicle,List<TransportState.Route> itinerary,PrivateAirService.Offer charter,PhoneAirService.Offer air){
        Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip){
            this(row,origin,destination,route,trip,null,List.of(),null,null);
        }
        Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip,PhoneVehicleService.Offer vehicle){
            this(row,origin,destination,route,trip,vehicle,List.of(),null,null);
        }
        Offer(PhoneTravel.Row row,String origin,String destination,TransportState.Route route,TransportState.Trip trip,
              PhoneVehicleService.Offer vehicle,List<TransportState.Route> itinerary,PrivateAirService.Offer charter){
            this(row,origin,destination,route,trip,vehicle,itinerary,charter,null);
        }
        Offer(PhoneAirService.Offer air){
            this(air.row(),"","",null,null,null,List.of(),null,air);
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
    private static Offer journey(ServerPlayer viewer,InfrastructurePlan plan,List<TransportState.Route> legs){
        var q=TransportService.quoteRegisteredPassenger(viewer,legs);
        if(!q.available())return null;
        var from=plan.facility(legs.getFirst().origin()).orElseThrow();
        var to=plan.facility(legs.getLast().destination()).orElseThrow();
        boolean transfer=legs.size()>1;
        String detail;
        if(transfer){
            var parts=new ArrayList<String>();
            for(var leg:legs){
                var next=plan.facility(leg.destination()).orElseThrow();
                parts.add(leg.mode().name().replace('_',' ')+" to "+next.kind().label()
                        +" C"+next.countryId()+"/"+next.cityId()+" ("+leg.fare()+"g)");
            }
            detail="From "+from.address()+" · "+String.join(" → ",parts)+". Board each leg.";
            if(detail.length()>PhoneTravel.MAX_DETAIL)return null; // never hide a quoted transfer
        }else detail="From "+from.address()+" · native direct service · "+legs.getFirst().distance()+" blocks. Fare and route rechecked.";
        if(TransportService.state(viewer.server).passportChecks()&&legs.stream().anyMatch(r->com.huntersandgates.transport.service.TravelBorder.crosses(viewer,r))){
            detail+=" Passport required.";if(detail.length()>PhoneTravel.MAX_DETAIL)return null;
        }
        var action=transfer?PhoneTravel.Action.BOOK_TRANSFER:PhoneTravel.Action.BOOK;
        return new Offer(row((transfer?"Transfer ("+legs.size()+" legs)":legs.getFirst().mode().name().replace('_',' '))+" · "+to.address(),
                detail,q.fare(),q.departure(),q.arrival(),action),from.id(),to.id(),legs.getFirst(),null,null,List.copyOf(legs),null);
    }
    /** Bounded reachable destinations through the existing native graph.
     * All candidates and all intermediate facilities are ready/public; no
     * quote creates speculative roads. */
    private static List<Offer> transfers(ServerPlayer viewer,SocietyServicesState services,InfrastructurePlan plan,List<TransportState.Route> routes){
        if(routes.isEmpty())return List.of();
        var byOrigin=new java.util.HashMap<String,List<TransportState.Route>>();
        for(var r:routes)byOrigin.computeIfAbsent(r.origin(),x->new ArrayList<>()).add(r);
        Set<String> allowed=routes.stream().map(TransportState.Route::id).collect(java.util.stream.Collectors.toUnmodifiableSet());
        var origins=byOrigin.keySet().stream().map(id->plan.facility(id).orElse(null))
                .filter(f->f!=null&&near(viewer,f)).sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->
                        viewer.distanceToSqr(Vec3.atCenterOf(f.entrance()))).thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        var result=new ArrayList<Offer>();
        for(var origin:origins){
            var visited=new java.util.LinkedHashSet<String>();visited.add(origin.id());
            var frontier=List.of(origin.id());
            var destinations=new ArrayList<String>();
            for(int depth=1;depth<=TransportService.PHONE_MAX_LEGS&&!frontier.isEmpty();depth++){
                var next=new ArrayList<String>();
                for(String stop:frontier)for(var r:byOrigin.getOrDefault(stop,List.of()))if(visited.size()<128&&visited.add(r.destination())){
                    next.add(r.destination());if(depth>1)destinations.add(r.destination());
                }
                frontier=List.copyOf(next);
            }
            destinations.sort(Comparator.comparingDouble((String id)->plan.facility(id).orElseThrow().entrance().distSqr(origin.entrance())).thenComparing(id->id));
            for(String destination:destinations.stream().limit(6).toList()){
                var legs=services.transport().itinerary(origin.id(),destination,TransportService.clock(viewer.server),
                        TransportState.MAX_MONEY,MODES,r->allowed.contains(r.id()),TransportService.PHONE_MAX_LEGS);
                if(legs.size()<2)continue;
                var offer=journey(viewer,plan,legs);
                if(offer!=null)result.add(offer);
                if(result.size()>=6)return List.copyOf(result);
            }
        }
        return List.copyOf(result);
    }
    private static Offer charter(ServerPlayer viewer,SocietyServicesState services,InfrastructurePlan plan,String origin,String destination){
        if(!ModList.get().isLoaded("mtr")||!viewer.isAlive()||viewer.isSpectator()||viewer.isRemoved()||viewer.isPassenger())return null;
        var from=plan.facility(origin).orElse(null);var to=plan.facility(destination).orElse(null);
        if(from==null||to==null||from.kind()!=FacilityKind.AIRPORT||to.kind()!=FacilityKind.AIRPORT
                ||!near(viewer,from)||!TransportService.publicPassengerStop(viewer,from)||!TransportService.publicPassengerStop(viewer,to))return null;
        var q=PrivateAirService.offer(viewer,origin,destination);
        if(!q.available()||q.aircraft()==0)return null;
        var route=services.transport().route(q.route());
        if(!TransportService.publicPassengerRoute(viewer,services.transport(),plan,route)||route.mode()!=TransportState.Mode.FLIGHT)return null;
        return new Offer(row("Private charter · "+to.address(),
                "From "+from.address()+" · "+q.fare()+" gold · exclusive currently empty native aircraft. Board its open doors; guests need matching tickets.",
                q.fare(),-1,-1,PhoneTravel.Action.BOOK_CHARTER),origin,destination,route,null,null,List.of(),q);
    }
    private static PhoneTravel.View snapshot(ServerPlayer viewer,boolean authorize,String message){
        var services=services(viewer);
        if(services==null)return PhoneTravel.unavailable("Modern transport registry unavailable in this world.");
        var plan=InfrastructureServer.planFor(viewer.server.overworld()).orElseThrow();
        var state=services.transport();var actor=new TransportState.Actor(TransportState.ActorKind.PLAYER,viewer.getUUID());
        var offers=new ArrayList<Offer>();
        if(state.passportChecks())offers.add(new Offer(row("International passport checks",
                PhoneCredentialService.carriesPassport(viewer)?"Current personal passport carried. International public services remain subject to world policy."
                        :"Carry a current personal passport for international public tickets. Issue it in ID. Domestic services are unaffected.",
                0,-1,-1,PhoneTravel.Action.NONE),"","",null,null));
        if(CityNavigationService.active(viewer))offers.add(new Offer(row("Active road navigation","Stop current native road guidance.",0,-1,-1,
                PhoneTravel.Action.STOP_NAVIGATION),"","",null,null));
        for(var t:state.trips().stream().filter(t->actor.equals(t.actor())&&!t.terminal()&&(t.purpose()==TransportState.Purpose.PERSONAL||t.purpose()==TransportState.Purpose.EMERGENCY))
                .sorted(Comparator.comparing(TransportState.Trip::id)).limit(4).toList()){
            String destination=plan.facility(t.destination()).map(InfrastructurePlan.Facility::address).orElse("Registered destination");
            boolean medical=t.purpose()==TransportState.Purpose.EMERGENCY;
            var currentRoute=state.route(t.currentRoute());
            boolean chartered=currentRoute!=null&&currentRoute.id().startsWith("charter/");
            String detail=t.status()+" · paid "+t.paid()+" gold · unused fare "+t.refundable()+" gold.";
            if(!medical&&currentRoute!=null){
                String next=plan.facility(currentRoute.origin()).map(InfrastructurePlan.Facility::address).orElse("Recorded departure");
                detail="Leg "+(t.leg()+1)+"/"+t.routes().size()+" · "+currentRoute.mode().name().replace('_',' ')
                        +" · "+t.status()+" · Board at "+next+". Unused "+t.refundable()+" gold."
                        +(chartered?" Exact reserved aircraft only.":"");
            }
            detail+=(medical?" Medical transport only; treatment is separate. Leaving your ambulance ends unfinished travel after a brief wait.":"");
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
            offers.add(new Offer(row((medical?"Ambulance · ":chartered?"Your charter · ":"Your ticket · ")+destination,detail,t.paid(),-1,-1,boardAction),"","",null,t));
            if(!t.materialized()||t.dispatching())offers.add(new Offer(row("Cancel ticket · "+destination,detail,t.refundable(),-1,-1,PhoneTravel.Action.CANCEL),"","",null,t));
        }
        if(viewer.level().dimension().equals(Level.OVERWORLD)){
            var shownCountries=new java.util.HashSet<Integer>();
            for(var departure:plan.facilities().stream().filter(f->near(viewer,f)&&readyPublic(viewer,services,f))
                    .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->viewer.distanceToSqr(Vec3.atCenterOf(f.terminal())))
                            .thenComparing(InfrastructurePlan.Facility::id))
                    .filter(f->shownCountries.add(f.countryId())).limit(2).toList()){
                var opening=com.huntersandgates.transport.service.TransportCalendar.atDeparture(viewer.server,departure.id());
                if(opening.restricted())offers.add(new Offer(row("Public ticket hours · country "+departure.countryId(),
                        opening.message()+" Existing paid tickets remain valid.",0,-1,-1,PhoneTravel.Action.NONE),"","",null,null));
            }
            var air=PhoneAirService.aircraft(viewer);var guests=PhoneAirService.guests(viewer);
            for(var guest:guests)offers.add(new Offer(guest));
            for(var aircraft:air)offers.add(new Offer(aircraft));
            int vehicleSlots=Math.max(0,12-air.size()-guests.size());
            for(var vehicle:PhoneVehicleService.offers(viewer).stream().limit(vehicleSlots).toList())
                offers.add(new Offer(vehicle.row(),"","",null,null,vehicle));
            // Limit the vehicle section so the public timetable and transfers
            // cannot be crowded out by dealership catalogue rows.
            var routes=state.routes().stream().filter(r->TransportState.publicPassengerRoute(r)&&modeReady(r.mode()))
                    .filter(r->TransportService.publicPassengerRoute(viewer,state,plan,r))
                    .sorted(Comparator.comparing(TransportState.Route::id)).toList();
            offers.addAll(transfers(viewer,services,plan,routes));
            routes.stream().filter(r->r.mode()==TransportState.Mode.FLIGHT&&near(viewer,plan.facility(r.origin()).orElseThrow()))
                    .limit(6).map(r->charter(viewer,services,plan,r.origin(),r.destination())).filter(java.util.Objects::nonNull)
                    .distinct().limit(2).forEach(offers::add);
            routes.stream().filter(r->near(viewer,plan.facility(r.origin()).orElseThrow()))
                    .map(r->journey(viewer,plan,List.of(r))).filter(java.util.Objects::nonNull)
                    .limit(10).forEach(offers::add);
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
            case BOOK,BOOK_TRANSFER -> {
                var current=journey(viewer,plan,offer.itinerary());
                if(current==null||!current.itinerary().equals(offer.itinerary())
                        ||!PhoneTravel.sameServiceQuote(offer.row(),current.row()))
                    message="Exact route, transfer or departure changed. Reopen the phone.";
                else message=TransportService.requestRegisteredPassengerTrip(viewer,offer.itinerary(),offer.row().fare()).message();
            }
            case BOOK_CHARTER -> {
                var current=charter(viewer,services,plan,offer.origin(),offer.destination());
                if(current==null||!current.equals(offer))message="The exact empty aircraft, public flight or charter price changed. Reopen your phone.";
                else message=PrivateAirService.reserve(viewer,offer.origin(),offer.destination(),offer.charter().aircraft(),offer.row().fare()).message();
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
            case BUY_AIRCRAFT,COLLECT_AIRCRAFT,STORE_AIRCRAFT,REPAIR_AIRCRAFT,INVITE_CHARTER_GUEST,REVOKE_CHARTER_GUEST -> {
                message=PhoneAirService.execute(viewer,offer.air()).message();
                PhoneSafetyService.invalidate(viewer);PhoneCredentialService.invalidate(viewer);
            }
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
