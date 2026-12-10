package com.huntersandgates.transport.service;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.NativeParkingAccess;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.integration.WorldInfrastructureRegistry;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.TransportState.*;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Tickets, the selected native currency, offscreen trips and actual boarding share one authoritative service ledger. */
public final class TransportService {
    public record TripResult(boolean ok, String message, UUID tripId) {}
    public record Quote(boolean available, String message, long fare, long departure, long arrival, List<Route> legs) {}
    public record Offer(String model, String name, long price, int seats) {}
    public static final List<Offer> OFFERS = List.of(
            new Offer("huntersgates:city_car", "City car", 1200, 4),
            new Offer("huntersgates:city_taxi", "Passenger sedan", 1600, 4),
            new Offer("huntersgates:delivery_van", "Delivery van", 2400, 2),
            new Offer("huntersgates:freight_truck", "Freight truck", 4800, 2),
            new Offer("huntersgates:city_bus", "City bus", 6400, 11),
            new Offer("huntersgates:ambulance", "Medical transport", 5200, 4));
    private record Geometry(String fingerprint, RoadVehicleRoute router, Map<String, RoadVehicleRoute.Path> paths) {}
    private static final Map<ServerLevel, Geometry> GEOMETRY = new WeakHashMap<>();
    private TransportService() {}

    public static TransportState state(MinecraftServer server) {
        CountryServer.requireThread(server);
        if (!ModList.get().isLoaded("hunter_society")) return null;
        var services = SocietyServices.state(server); return services == null ? null : services.transport();
    }
    public static Trip trip(MinecraftServer server, UUID id) { var state = state(server); return state == null ? null : state.trip(id); }

    public static Quote quote(MinecraftServer server, String origin, String destination, long budget, Set<Mode> modes) {
        var state = state(server); if (state == null) return unavailable("Transport records are unavailable.");
        var facilities = InfrastructureServer.planFor(server.overworld()).orElse(null);
        if (facilities == null) return unavailable("This world has no active modern infrastructure.");
        var from = facilities.facility(origin).orElse(null); var to = facilities.facility(destination).orElse(null);
        if (from == null || to == null) return unavailable("Both stops must belong to the saved infrastructure plan.");
        if(facilities.nativePlan()&&(!modes.contains(Mode.TAXI)&&!modes.contains(Mode.FREIGHT_ROAD)
                ||!NativeParkingAccess.ready(server.overworld(),from)||!NativeParkingAccess.ready(server.overworld(),to)))
            return unavailable("Native public parking supports taxi and road freight only while both original endpoints are loaded and usable.");
        if (!state.options().internationalTravel() && from.countryId() != to.countryId()) return unavailable("International public travel is currently closed by the world policy.");
        state.trimUnusedRoadServices();
        var roadFrom=GrowthWalking.ensure(server.overworld(),state,facilities,from);
        var roadTo=GrowthWalking.ensure(server.overworld(),state,facilities,to);
        if(roadFrom==null||roadTo==null)return unavailable("The new lot's completed walking entrance is not available.");
        ensureRoadServices(server.overworld(), state, roadFrom, roadTo);
        long cycle = clock(server);
        List<Route> routes = state.itinerary(origin, destination, cycle, Math.clamp(budget, 0, TransportState.MAX_MONEY), modes,
                r->!TransportState.growthWalk(r)||((from.municipalExpansionLot()&&(r.origin().equals(origin)||r.destination().equals(origin))
                    ||to.municipalExpansionLot()&&(r.origin().equals(destination)||r.destination().equals(destination)))
                    &&GrowthWalking.ready(server.overworld(),r)),TransportState.MAX_LEGS);
        if (routes.isEmpty()) return unavailable("No verified operational service connects those entrances yet.");
        if(facilities.nativePlan()&&routes.stream().anyMatch(r->!nativeRoadService(r)||!TransportReadiness.roadCommissioned(server.overworld(),r)))
            return unavailable("A native endpoint, permission or exact original road is unavailable; no fare is reserved.");
        long total = 0, arrival = cycle, departure = TransportState.departure(cycle, routes.getFirst().interval());
        for (Route route : routes) { total = Math.addExact(total, route.fare()); arrival = TransportState.departure(arrival, route.interval()) + route.duration(); }
        String message = routes.size() == 1 ? "Direct service" : routes.size() - 1 + " transfer(s)";
        if (routes.stream().anyMatch(r -> r.status() == ServiceStatus.PROVISIONED)) message += "; reserved corridor continues construction as passengers approach";
        return new Quote(true, message, total, departure, arrival, routes);
    }

    public static final int PHONE_MAX_LEGS=3;
    /** Read-only verified public endpoint and route policy for exact phone
     * reservations. No remote chunk loads or route construction. */
    public static boolean publicPassengerStop(ServerPlayer player,InfrastructurePlan.Facility facility){
        if(facility==null||!WorldInfrastructureRegistry.facility(player.server.overworld(),facility.id())
                .map(view->view.matchesCommissioned(facility)).orElse(false))return false;
        return publicPassengerAccess(player,facility);
    }
    private static boolean publicPassengerAccess(ServerPlayer player,InfrastructurePlan.Facility facility){
        if(facility.nativeParking())return NativeParkingAccess.permission(player.server.overworld(),facility);
        var city=CityLifeService.state(player.server);var p=city==null?null:city.property(facility.id());
        return p!=null&&p.owner().kind()==com.huntersandgates.citylife.CityLifeState.OwnerKind.PUBLIC
                &&p.mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }
    public static boolean publicPassengerRoute(ServerPlayer player,TransportState state,InfrastructurePlan plan,Route r){
        if(TransportReadiness.publicRoute(player.server.overworld(),state,plan,r)!=TransportReadiness.Reason.ELIGIBLE)return false;
        var from=plan.facility(r.origin()).orElseThrow();var to=plan.facility(r.destination()).orElseThrow();
        return publicPassengerAccess(player,from)&&publicPassengerAccess(player,to);
    }
    /** Validate the exact displayed legs rather than searching a new path
     * after consent. A public booking never consumes a charter or rescue route. */
    public static Quote quoteRegisteredPassenger(ServerPlayer player,List<Route> legs){
        CountryServer.requireThread(player.server);
        if(player.serverLevel()!=player.server.overworld()||!player.isAlive()||player.isRemoved()||player.isSpectator()
                ||player.isPassenger()||legs==null||legs.isEmpty()||legs.size()>PHONE_MAX_LEGS)
            return unavailable("No eligible registered public itinerary.");
        var state=state(player.server);var plan=InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        var city=CityLifeService.state(player.server);
        if(state==null||plan==null||city==null||!plan.fingerprint().equals(city.infrastructureFingerprint()))
            return unavailable("Transport records unavailable.");
        var first=legs.getFirst();
        if(first==null)return unavailable("Invalid departure service.");
        var from=plan.facility(first.origin()).orElse(null);
        if(!publicPassengerStop(player,from)||!player.serverLevel().hasChunkAt(from.entrance())
                ||player.distanceToSqr(Vec3.atCenterOf(from.entrance()))>24*24
                ||player.distanceToSqr(Vec3.atCenterOf(from.terminal()))>24*24
                ||from.nativeParking()&&!NativeParkingAccess.atService(player,from))
            return unavailable("Visit the real departure facility.");
        long now=clock(player.server),arrival=now,fare=0,depart=-1;
        if(now>Long.MAX_VALUE-20_000_000)return unavailable("Transport clock unavailable.");
        var seen=new java.util.HashSet<String>();seen.add(first.origin());
        String previous=first.origin();
        for(var r:legs){
            if(!publicPassengerRoute(player,state,plan,r)||!previous.equals(r.origin())
                    ||!seen.add(r.destination())||r.fare()>TransportState.MAX_MONEY-fare)
                return unavailable("A route, transfer or access permission changed.");
            // Historical construction proof is checked without generating
            // or forcing chunks. Actual road movement still owns live safety.
            if(!nativeMode(r.mode())&&!TransportReadiness.roadCommissioned(player.serverLevel(),r))
                return unavailable("The exact road is not commissioned or its saved identity changed.");
            long next=TransportState.departure(arrival,r.interval());if(depart<0)depart=next;
            arrival=next+r.duration();fare+=r.fare();previous=r.destination();
        }
        return new Quote(true,legs.size()==1?"Direct registered service":(legs.size()-1)+" registered transfer(s)",fare,depart,arrival,List.copyOf(legs));
    }
    /** One funded native ticket for the precise registered itinerary. */
    public static TripResult requestRegisteredPassengerTrip(ServerPlayer player,List<Route> expected,long expectedFare){
        CountryServer.requireThread(player.server);
        if(player.server.getPlayerList().getPlayer(player.getUUID())!=player)return fail("No authenticated traveler.");
        var quote=quoteRegisteredPassenger(player,expected);
        if(!quote.available()||quote.fare()!=expectedFare)return fail("The exact public itinerary or fare changed; no charge.");
        var state=state(player.server);
        if(quote.legs().stream().anyMatch(r->!TravelBorder.permits(player,state,r)))return fail(TravelBorder.denial());
        var actor=new Actor(ActorKind.PLAYER,player.getUUID());long now=clock(player.server);
        UUID id=UUID.randomUUID();
        if(!state.canBook(id,actor,Purpose.PERSONAL,quote.legs(),now,"")||!PlayerGuildFunds.spend(player,quote.fare()))
            return fail("Finish your existing journey or fund the exact fare.");
        state.book(id,actor,Purpose.PERSONAL,quote.legs(),now,"");SocietyServices.changed(player.server);
        return new TripResult(true,"Ticket reserved for "+quote.fare()+" "+WorldCredits.unitLabel(player)+". "+quote.legs().size()+" leg(s); board each actual service in order. Unused fares are refundable.",id);
    }

    /** Preview an ordinary direct road route without registering services or constructing chunks. */
    public static Route previewMedicalRoad(ServerLevel level,InfrastructurePlan.Facility from,InfrastructurePlan.Facility to){
        CountryServer.requireThread(level.getServer());
        if(from==null||to==null||from.id().equals(to.id())||!from.site().equals(to.site())||!ModList.get().isLoaded("automobility"))return null;
        var state=state(level.getServer());var geometry=geometry(level);
        if(state==null||geometry==null)return null;
        var path=geometry.router.route(point(from),point(to),state.closedRoadEdges()).orElse(null);
        if(path==null||path.distance()<1||path.distance()>4096||path.references().size()>512
                ||!RoadConstructionServer.isReady(level,path.points()))return null;
        String id="road/"+UUID.nameUUIDFromBytes((from.id()+">"+to.id()+":"+Mode.TAXI+":"+path.fingerprint()).getBytes(StandardCharsets.UTF_8));
        Route candidate=new Route(id,from.id(),to.id(),Mode.TAXI,from.countryId(),path.distance(),Math.max(1,1+path.distance()/128),
                Math.max(1,(path.distance()+7)/8),1,ServiceStatus.READY,path.fingerprint(),path.references());
        var old=state.route(id);
        if(old!=null&&!old.equals(candidate)&&!(old.status()==ServiceStatus.PROVISIONED&&old.withStatus(ServiceStatus.READY,old.verification()).equals(candidate)))return null;
        return state.available(candidate)?candidate:null;
    }
    /** Resolve a private pickup only against the existing completed loaded road.
     * The endpoint is not inserted into the infrastructure/facility registry. */
    public static Vec3 medicalPickupPosition(ServerLevel level,String id){
        var pickup=MedicalPickup.parse(id);
        if(pickup==null)return null;
        var plan=RoadConstructionServer.planFor(level).orElse(null);
        if(plan==null)return null;
        var column=plan.surface(pickup.x(),pickup.z()).orElse(null);
        if(column==null||column.shoulder()||!RoadConstructionServer.traversableLoaded(level,pickup.x(),pickup.z()))return null;
        var position=new Vec3(pickup.x()+.5,column.surfaceY(),pickup.z()+.5);
        if(!level.getWorldBorder().isWithinBounds(net.minecraft.core.BlockPos.containing(position)))return null;
        return position;
    }
    /** Two frozen private roads between the player's actual local road and a real hospital. */
    public static List<Route> previewRoadsideMedical(ServerPlayer patient,InfrastructurePlan.Facility hospital){
        CountryServer.requireThread(patient.server);
        var level=patient.serverLevel();var geometry=geometry(level);var state=state(patient.server);
        if(hospital==null||geometry==null||state==null||!ModList.get().isLoaded("automobility"))return List.of();
        if(!RoadConstructionServer.traversableLoaded(level,patient.getBlockX(),patient.getBlockZ()))return List.of();
        var path=geometry.router.routeFromRoad(new Point(patient.getBlockX(),patient.getBlockZ()),point(hospital),state.closedRoadEdges()).orElse(null);
        if(path==null||path.distance()<16||path.distance()>CityMedicalResponse.MAX_DISPATCH_DISTANCE||path.references().size()>512
                ||!RoadConstructionServer.isReady(level,path.points()))return List.of();
        var start=path.points().getFirst();MedicalPickup pickup;
        try{pickup=new MedicalPickup(start.x(),start.z());}catch(IllegalArgumentException invalid){return List.of();}
        var at=medicalPickupPosition(level,pickup.id());
        if(at==null||patient.distanceToSqr(at)>36)return List.of();
        var returnRoad=privateMedicalRoad(state,pickup.id(),hospital.id(),hospital.countryId(),path);
        var outbound=privateMedicalRoad(state,hospital.id(),pickup.id(),hospital.countryId(),path.reversed());
        if(returnRoad==null||outbound==null)return List.of();
        return List.of(outbound,returnRoad);
    }
    private static Route privateMedicalRoad(TransportState state,String from,String to,int country,RoadVehicleRoute.Path path){
        String id=MedicalPickup.ROUTE+UUID.nameUUIDFromBytes((from+">"+to+":"+path.fingerprint()).getBytes(StandardCharsets.UTF_8));
        var route=new Route(id,from,to,Mode.TAXI,country,path.distance(),Math.max(1,1+path.distance()/128),
                Math.max(1,(path.distance()+7)/8),1,ServiceStatus.READY,path.fingerprint(),path.references());
        var old=state.route(id);
        return (old==null||old.equals(route))&&state.available(route)?route:null;
    }

    /** A dispatch preview may read only already loaded, entity-ticking road chunks. */
    public static boolean loadedMedicalDispatchPath(ServerLevel level,Route route){
        if(route==null||route.distance()>CityMedicalResponse.MAX_DISPATCH_DISTANCE)return false;
        var path=roadPath(level,route);
        if(path==null||!RoadConstructionServer.isReady(level,path.points()))return false;
        for(long key:RoadConstructionServer.requiredChunks(path.points())){
            int x=net.minecraft.world.level.ChunkPos.getX(key),z=net.minecraft.world.level.ChunkPos.getZ(key);
            if(!level.hasChunk(x,z)||!level.isPositionEntityTicking(new net.minecraft.core.BlockPos(x*16+8,80,z*16+8)))return false;
        }
        return true;
    }
    public static TripResult requestMedicalDispatch(ServerPlayer player,CityMedicalResponse.DispatchQuote expected){
        CountryServer.requireThread(player.server);
        if(expected==null||player.server.getPlayerList().getPlayer(player.getUUID())!=player)return fail("No authenticated dispatch request.");
        var quote=CityMedicalResponse.dispatchQuote(player);
        if(quote==null||!quote.equals(expected))return fail("Pickup, hospital, staff or physical road changed; no fare taken.");
        var state=state(player.server);var actor=new Actor(ActorKind.PLAYER,player.getUUID());
        var legs=List.of(quote.outbound(),quote.ride().route());
        if(state==null||!state.hasRevisionRoom(3)||state.activeMedicalCrew(quote.ride().clinician())!=null
                ||state.trips().size()>=TransportState.MAX_TRIPS||state.vehicles().size()>=TransportState.MAX_VEHICLES
                ||state.routes().size()+legs.stream().filter(r->state.route(r.id())==null).count()>TransportState.MAX_ROUTES)
            return fail("Native dispatch capacity is full.");
        long now=clock(player.server);
        if(now>Long.MAX_VALUE-1_000_000)return fail("Native transport clock unavailable.");
        for(var route:legs)state.register(route);
        SocietyServices.changed(player.server);
        UUID id=UUID.randomUUID();
        String manifest=TransportState.medicalCrewManifest(quote.ride().clinician());
        if(!state.canBook(id,actor,Purpose.EMERGENCY,legs,now,manifest)||!PlayerGuildFunds.spend(player,quote.fare()))
            return fail("The dispatch could not be funded; no additional fare taken.");
        state.book(id,actor,Purpose.EMERGENCY,legs,now,manifest);
        SocietyServices.changed(player.server);
        return new TripResult(true,"Staffed ambulance reserved. Wait at pickup for the actual clinician; reopen Travel after assessment. Completed legs are paid; unused fare is refundable.",id);
    }

    /** Exactly one native ticket; the original wallet and native transport escrow remain authoritative. */
    public static TripResult requestMedicalTransport(ServerPlayer player,CityMedicalResponse.AmbulanceQuote expected){
        CountryServer.requireThread(player.server);
        if(expected==null||player.server.getPlayerList().getPlayer(player.getUUID())!=player)return fail("No authenticated medical transport request.");
        var current=CityMedicalResponse.ambulanceQuote(player);
        if(current==null||!current.equals(expected))return fail("The patient, route or staffed hospital changed. No fare taken.");
        var state=state(player.server);var route=current.route();var actor=new Actor(ActorKind.PLAYER,player.getUUID());
        if(state==null||!state.hasRevisionRoom(2)||state.trips().size()>=TransportState.MAX_TRIPS
                ||state.route(route.id())==null&&state.routes().size()>=TransportState.MAX_ROUTES)return fail("Native transport capacity is full.");
        long cycle=clock(player.server);
        state.register(route);SocietyServices.changed(player.server);
        UUID id=UUID.randomUUID();
        if(!state.canBook(id,actor,Purpose.EMERGENCY,List.of(route),cycle,"")||!PlayerGuildFunds.spend(player,route.fare()))
            return fail("A medical ticket could not be funded. No additional fare taken.");
        state.book(id,actor,Purpose.EMERGENCY,List.of(route),cycle,"");
        SocietyServices.changed(player.server);
        return new TripResult(true,"Ambulance ticket reserved for "+route.fare()+" "+WorldCredits.unitLabel(player)+". Reopen Travel to board at the departure entrance. Treatment costs 40 "+WorldCredits.unitLabel(player)+" separately.",id);
    }

    public static TripResult requestTrip(MinecraftServer server, UUID actorId, ActorKind kind,
                                         String origin, String destination, Purpose purpose, long budget) {
        if(kind==ActorKind.PLAYER&&purpose==Purpose.EMERGENCY)return fail("Use the authenticated medical transport service.");
        return request(server, actorId, kind, origin, destination, purpose, budget, "", null);
    }

    public static TripResult requestFreight(ServerPlayer player, String origin, String destination, String cargoId, long maximumFare) {
        UUID.fromString(cargoId);
        return request(player.server, player.getUUID(), ActorKind.PLAYER, origin, destination, Purpose.FREIGHT, maximumFare, cargoId, null);
    }

    /** Internal freight owner books an exact guild parcel against the existing native treasury. */
    public static TripResult requestGuildFreight(MinecraftServer server, UUID guildId, String origin,
                                                 String destination, UUID cargoId, long maximumFare) {
        if(server==null||!server.isSameThread()||guildId==null||cargoId==null||maximumFare<0)
            return fail("Invalid guild freight request.");
        var guild=net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(guildId);
        if(!com.huntersandgates.immersion.NativeMiningWork.autonomousGuild(server,SocietyServices.nativeData(server),guild))
            return fail("Only an autonomous native guild can dispatch this shipment.");
        return request(server,guildId,ActorKind.GUILD,origin,destination,Purpose.FREIGHT,maximumFare,
                cargoId.toString(),EnumSet.of(Mode.FREIGHT_ROAD));
    }

    /** Internal municipal parcel owner books one exact READY road service
     * against the existing country treasury, not an NPC or new wallet. */
    public static TripResult requestMunicipalFreight(MinecraftServer server,int country,String origin,
                                                      String destination,UUID cargoId,long maximumFare){
        return requestMunicipalFreight(server,country,origin,destination,cargoId,maximumFare,false);
    }
    /** Trusted internal call for existing native public leather custody.
     * The same fare ledger, direct READY route and reserve remain authoritative. */
    public static TripResult requestMunicipalRegionalLeatherFreight(MinecraftServer server,int country,String origin,
                                                                     String destination,UUID cargoId,long maximumFare){
        return requestMunicipalFreight(server,country,origin,destination,cargoId,maximumFare,true);
    }
    /** Finished-hardware admission through the original route quote. The
     * ordinary service reconciliation still applies, but this preference
     * check cannot book a trip, debit material, or spend public funds. */
    public static Quote quoteMunicipalFreight(MinecraftServer server,int country,String origin,
                                                String destination,long maximumFare){
        return municipalFreightQuote(server,country,origin,destination,maximumFare,false);
    }
    private static Quote municipalFreightQuote(MinecraftServer server,int country,String origin,
                                                 String destination,long maximumFare,boolean leather){
        if(server==null||!server.isSameThread()||country<0||country>31||maximumFare<=0||maximumFare>100)
            return unavailable("Invalid municipal freight request.");
        var city=CityLifeService.state(server);var plan=InfrastructureServer.planFor(server.overworld()).orElse(null);
        var from=plan==null?null:plan.facility(origin).orElse(null);
        var to=plan==null?null:plan.facility(destination).orElse(null);
        var workshop=plan==null?null:leather?plan.repairSupplier().orElse(null):to;
        if(city==null||from==null||to==null||workshop==null||from.equals(to)||!workshop.municipalWorkshopAssetRepair()
                ||plan.repairSupplier(workshop.site()).filter(workshop::equals).isEmpty()
                ||!(leather?to.regionalManufacturing()&&plan.municipalFreightOrigin(to,workshop):to.equals(workshop))
                ||!plan.municipalFreightOrigin(from,workshop)||to.countryId()!=country
                ||!java.util.Set.of("GOVERNMENT","SHOP","SUPERMARKET","RESTAURANT").contains(from.kind().name())
                ||!InfrastructureServer.isReady(server.overworld(),origin)||!InfrastructureServer.isReady(server.overworld(),destination))
            return unavailable("Original public municipal freight endpoints are unavailable.");
        var a=city.property(origin);var b=city.property(destination);
        var owner=com.huntersandgates.citylife.CityLifeState.Owner.publicOwner(country);
        if(a==null||b==null||!a.owner().equals(owner)||!b.owner().equals(owner)||a.locked()||b.locked()
                ||a.renter()!=null||b.renter()!=null)return unavailable("Both endpoints must be surviving public stock.");
        Actor actor=new Actor(ActorKind.PUBLIC,new UUID(0,country+1L));
        long budget=Math.min(maximumFare,Math.max(0,balance(server,actor)-100));
        var quote=quote(server,origin,destination,budget,EnumSet.of(Mode.FREIGHT_ROAD));
        var state=state(server);long cycle=clock(server);
        if(state==null||!quote.available()||quote.fare()<=0||quote.fare()>budget||quote.legs().size()!=1
                ||quote.legs().getFirst().status()!=ServiceStatus.READY||quote.legs().getFirst().country()!=country
                ||!state.canBook(actor,quote.legs(),cycle))return unavailable("No affordable ready direct municipal freight service.");
        return quote;
    }
    private static TripResult requestMunicipalFreight(MinecraftServer server,int country,String origin,
                                                       String destination,UUID cargoId,long maximumFare,boolean leather){
        if(cargoId==null)return fail("Invalid municipal freight request.");
        var quote=municipalFreightQuote(server,country,origin,destination,maximumFare,leather);
        if(!quote.available())return fail(quote.message());
        Actor actor=new Actor(ActorKind.PUBLIC,new UUID(0,country+1L));
        var state=state(server);long cycle=clock(server);
        if(!spend(server,actor,quote.fare()))return fail("The original treasury cannot fund the fare.");
        UUID id=UUID.randomUUID();state.book(id,actor,Purpose.FREIGHT,quote.legs(),cycle,cargoId.toString());
        SocietyServices.changed(server);
        return new TripResult(true,"Municipal freight reserved for "+quote.fare()+" gold.",id);
    }

    public static TripResult requestPassengerTrip(ServerPlayer player,String origin,String destination,Set<Mode> modes,long maximumFare) {
        if(modes==null||modes.isEmpty())return fail("Choose at least one passenger transport mode.");
        Set<Mode> accepted=EnumSet.copyOf(modes);accepted.removeAll(EnumSet.of(Mode.WALK,Mode.CAR,Mode.FREIGHT_ROAD,Mode.FREIGHT_RAIL,Mode.FREIGHT_WATER,Mode.FREIGHT_AIR));
        if(!accepted.equals(modes))return fail("Choose public passenger transport modes for this ticket.");
        return request(player.server,player.getUUID(),ActorKind.PLAYER,origin,destination,Purpose.PERSONAL,maximumFare,"",accepted);
    }

    public static boolean retireFreight(MinecraftServer server, UUID tripId, String cargoId) {
        var state = state(server); var trip = state == null ? null : state.trip(tripId);
        if (trip == null || trip.purpose() != Purpose.FREIGHT || !trip.terminal() || trip.materialized() || !trip.cargo().equals(cargoId)) return false;
        // A Food reservation belongs to a different saved owner. Its exact
        // ticket is the booking replay guard until a qualified source receipt
        // and retirement have been independently read back from both primaries.
        if (trip.actor().kind() == ActorKind.BUSINESS) return false;
        state.trips.remove(tripId); state.cursor = 0; state.changed(); SocietyServices.changed(server); return true;
    }

    /** Only the trusted native bridge supplies independently decoded primary
     * views and the identity reconstructed from original Food custody. The
     * live inventory, business cash and ticket are always their native owners. */
    public static boolean retireDeliveredFoodFreight(MinecraftServer server,
            com.huntersandgates.food.economy.FoodEconomy liveFood,com.huntersandgates.food.economy.FoodEconomy savedFood,
            com.huntersandgates.citylife.CityLifeState savedCity,TransportState savedTransport,
            com.huntersandgates.food.economy.FoodEconomy.CitySupplyManifest source,BusinessFreightManifest manifest,
            String originParking,String destinationParking){
        if(source==null||manifest==null||originParking==null||destinationParking==null||!originalFoodOwner(server,liveFood))return false;
        var original=state(server);var trip=original==null||manifest==null?null:original.trip(manifest.tripId());
        if(trip!=null&&trip.status()==Status.CANCELLED){
            var terminal=source==null?null:liveFood.regionalShipment(source.sequence()).orElse(null);
            var recovery=terminal==null?null:terminal.recovery();
            if(recovery==null||!VehicleRecoveryService.completedIncidentDestination(server.overworld(),recovery.vehicle(),recovery.incident(),recovery.generation())
                    .filter(destinationParking::equals).isPresent())return false;
        }
        boolean changed=FoodFreightBooking.retireDelivered(liveFood,savedFood,CityLifeService.state(server),savedCity,
                state(server),savedTransport,source,manifest,originParking,destinationParking);
        if(changed)SocietyServices.changed(server);return changed;
    }
    public static boolean retireReturnedFoodFreight(MinecraftServer server,
            com.huntersandgates.food.economy.FoodEconomy liveFood,com.huntersandgates.food.economy.FoodEconomy savedFood,
            com.huntersandgates.citylife.CityLifeState savedCity,TransportState savedTransport,
            com.huntersandgates.food.economy.FoodEconomy.CitySupplyManifest source,BusinessFreightManifest manifest,
            String originParking,String destinationParking){
        if(source==null||manifest==null||originParking==null||destinationParking==null||!originalFoodOwner(server,liveFood))return false;
        boolean changed=FoodFreightBooking.retireReturned(liveFood,savedFood,CityLifeService.state(server),savedCity,
                state(server),savedTransport,source,manifest,originParking,destinationParking);
        if(changed)SocietyServices.changed(server);return changed;
    }
    private static boolean originalFoodOwner(MinecraftServer server,com.huntersandgates.food.economy.FoodEconomy liveFood){
        if(server==null||!server.isSameThread()||liveFood==null)return false;
        var original=com.huntersandgates.food.FoodRuntime.existingData(server);
        return original!=null&&original.healthy()&&original.economy()==liveFood;
    }

    public static FoodFreightBooking.Result rebookRecoveredFoodFreight(MinecraftServer server,
            com.huntersandgates.food.economy.FoodEconomy liveFood,com.huntersandgates.food.economy.FoodEconomy savedFood,
            com.huntersandgates.citylife.CityLifeState savedCity,TransportState savedTransport,
            com.huntersandgates.food.economy.FoodEconomy.CitySupplyManifest source,Trip previous,
            UUID vehicle,UUID incident,long generation,String recoveryParking,String destinationParking,
            List<Route> itinerary,long maximumFare){
        var rejected=new FoodFreightBooking.Result(FoodFreightBooking.Decision.REJECTED,null);
        if(!originalFoodOwner(server,liveFood)||vehicle==null||incident==null||generation<1
                ||recoveryParking==null||destinationParking==null||itinerary==null||itinerary.size()!=1
                ||!VehicleRecoveryService.completedIncidentDestination(server.overworld(),vehicle,incident,generation)
                    .filter(recoveryParking::equals).isPresent())return rejected;
        var origin=InfrastructureServer.facility(server.overworld(),recoveryParking).orElse(null);
        var destination=InfrastructureServer.facility(server.overworld(),destinationParking).orElse(null);
        var route=itinerary.getFirst();
        if(origin==null||destination==null||!origin.nativeParking()||!destination.nativeParking()
                ||!NativeParkingAccess.ready(server.overworld(),origin)||!NativeParkingAccess.ready(server.overworld(),destination)
                ||route==null||!nativeRoadService(route)||!TransportReadiness.roadCommissioned(server.overworld(),route))return rejected;
        var result=FoodFreightBooking.rebookRecovered(liveFood,savedFood,CityLifeService.state(server),savedCity,state(server),savedTransport,
                source,previous,vehicle,incident,generation,recoveryParking,destinationParking,itinerary,clock(server),maximumFare);
        if(result.decision()==FoodFreightBooking.Decision.CREATED)SocietyServices.changed(server);return result;
    }

    private static TripResult request(MinecraftServer server, UUID actorId, ActorKind kind, String origin, String destination, Purpose purpose, long budget, String cargo, Set<Mode> requestedModes) {
        if (kind == ActorKind.BUSINESS) return fail("Business freight requires the original reserved Food manifest and authenticated terminal handoff.");
        if(kind==ActorKind.CIVILIAN&&com.huntersandgates.food.NativeRegionalFoodFreight.receiverReserved(server,actorId))
            return fail("This original employee is reserved for a physical freight handoff.");
        var state = state(server); if (state == null) return fail("Transport records are unavailable.");
        var infrastructure=InfrastructureServer.planFor(server.overworld()).orElse(null);
        if(infrastructure!=null&&infrastructure.nativePlan()&&(kind!=ActorKind.PLAYER
                ||purpose!=Purpose.PERSONAL&&purpose!=Purpose.FREIGHT))
            return fail("These native parking endpoints currently admit authenticated passenger and exact player-parcel services only.");
        Actor actor = new Actor(kind, actorId); long available = Math.min(Math.max(0, budget), balance(server, actor));
        if(requestedModes==null&&(kind==ActorKind.CIVILIAN||kind==ActorKind.HUNTER)){
            var owned=NpcVehicleTrips.tryRequest(server,actor,origin,destination,purpose,available);if(owned!=null)return owned;
        }
        Set<Mode> allowed = purpose == Purpose.FREIGHT ? EnumSet.of(Mode.FREIGHT_ROAD, Mode.FREIGHT_RAIL, Mode.FREIGHT_WATER, Mode.FREIGHT_AIR)
                : kind == ActorKind.PLAYER ? EnumSet.complementOf(EnumSet.of(Mode.WALK, Mode.CAR, Mode.FREIGHT_ROAD, Mode.FREIGHT_RAIL, Mode.FREIGHT_WATER, Mode.FREIGHT_AIR))
                : EnumSet.complementOf(EnumSet.of(Mode.CAR,Mode.FREIGHT_ROAD, Mode.FREIGHT_RAIL, Mode.FREIGHT_WATER, Mode.FREIGHT_AIR));
        if(requestedModes!=null)allowed=requestedModes;
        boolean emergency = purpose == Purpose.EMERGENCY && kind != ActorKind.PLAYER;
        Quote quote = quote(server, origin, destination, emergency ? TransportState.MAX_MONEY : available, allowed);
        if (emergency && quote.available()) {
            List<Route> rescue = new ArrayList<>();
            for (Route route : quote.legs()) {
                Route free = new Route("rescue/" + route.id(), route.origin(), route.destination(), route.mode(), route.country(), route.distance(),
                        0, route.duration(), 1, route.status(), route.verification(), route.roadEdges());
                if (state.routes.size() >= TransportState.MAX_ROUTES && state.route(free.id()) == null) return fail("Emergency dispatch capacity is full.");
                state.register(free); rescue.add(free);
            }
            quote = new Quote(true, "Public emergency dispatch", 0, quote.departure(), quote.arrival(), List.copyOf(rescue));
        }
        if (!quote.available()) return fail(quote.message());
        var data = SocietyServices.nativeData(server); long cycle = clock(server);
        if (!state.canBook(actor, quote.legs(), cycle)) return fail("A traveler may have only one active trip; the bounded service registry may also be full.");
        if (kind == ActorKind.PLAYER) {
            ServerPlayer player = server.getPlayerList().getPlayer(actorId);
            var departureFacility=InfrastructureServer.facility(server.overworld(),origin).orElseThrow();
            var entrance = departureFacility.entrance();
            if (player == null || player.serverLevel() != server.overworld() || !InfrastructureServer.isReady(server.overworld(), origin) || player.distanceToSqr(Vec3.atCenterOf(entrance)) > 24 * 24)
                return fail("Buy the ticket at the departure facility.");
            if(departureFacility.nativeParking()&&(!NativeParkingAccess.atService(player,departureFacility)
                    ||quote.legs().stream().anyMatch(r->!TransportReadiness.roadCommissioned(server.overworld(),r))))
                return fail("Use the measured public service point while the exact native route and endpoints remain available.");
            if(purpose==Purpose.PERSONAL&&quote.legs().stream().anyMatch(r->!TravelBorder.permits(player,state,r)))return fail(TravelBorder.denial());
        }
        UUID id = UUID.randomUUID();
        if (!state.canBook(id, actor, purpose, quote.legs(), cycle, cargo)) return fail("The exact ticket or cargo manifest is no longer admissible; no fare taken.");
        if (!spend(server, actor, quote.fare())) return fail("The native " + WorldCredits.unitLabel(server) + " account cannot pay that fare.");
        state.book(id, actor, purpose, quote.legs(), cycle, cargo); data.setDirty();
        return new TripResult(true, "Ticket reserved for " + quote.fare() + " " + WorldCredits.unitLabel(server) + "; boarding eligibility in " + Math.max(0,quote.departure()-cycle) + " game seconds.", id);
    }

    public static TripResult cancelTrip(MinecraftServer server, UUID actorId, UUID tripId) {
        var state = state(server); Trip trip = state == null ? null : state.trip(tripId);
        if (trip == null || !trip.actor().id().equals(actorId)) return fail("That ticket does not belong to this traveler.");
        long cycle = clock(server);
        if(trip.dispatching()&&trip.materialized())
            return ModList.get().isLoaded("automobility")?RoadTrafficServer.cancelMedicalDispatch(server.overworld(),state,trip)
                    :fail("The native ambulance engine is unavailable.");
        if (trip.purpose() == Purpose.FREIGHT && (trip.status() != Status.WAITING || trip.elapsed() > 0 || trip.leg() > 0))
            return fail("Goods already dispatched must be collected at the destination.");
        if (!state.cancel(trip.actor(), tripId, cycle)) return fail("Leave the vehicle before cancelling; an owned car already travelling must reach a safe stop first.");
        CityMedicalResponse.releaseDispatchCrew(server,trip,false);
        claimRefund(server, trip.actor()); SocietyServices.changed(server);
        boolean pending = state.refund(trip.actor()) > 0;
        return new TripResult(true, pending
                ? "Travel cancelled. Its unused fare is retained for the original account until that account can receive it."
                : "Unused travel refunded to its original account; completed legs remain paid.", tripId);
    }

    public static TripResult board(ServerPlayer player, UUID tripId) {
        var state = state(player.server); Trip trip = state == null ? null : state.trip(tripId);
        if (trip == null || !trip.actor().equals(new Actor(ActorKind.PLAYER, player.getUUID()))) return fail("That ticket does not belong to you.");
        Route route=state.route(trip.currentRoute());
        if(!trip.materialized()&&!TravelBorder.permitsNewBoarding(player,state,trip))return fail(TravelBorder.denial());
        if(trip.dispatching())return fail("The ambulance has not reached your pickup entrance yet.");
        if(trip.purpose()==Purpose.EMERGENCY&&!trip.materialized()&&trip.elapsed()==0
                &&!CityMedicalResponse.canBoardAmbulance(player,trip,route))return fail("Medical boarding is no longer eligible. Cancel the unused ticket to recover its fare.");
        if (route != null && nativeMode(route.mode())) return ModList.get().isLoaded("mtr") ? MtrJourneyServer.board(player,state,trip) : fail("The native public-transport engine is unavailable.");
        return ModList.get().isLoaded("automobility") ? RoadTrafficServer.board(player, state, trip) : fail("The native road vehicle engine is unavailable.");
    }

    public static void advance(MinecraftServer server, HunterSocietySavedData data, long societyCycle, int budget) {
        long cycle=clock(server);
        var state = state(server);
        if (state == null || InfrastructureServer.planFor(server.overworld()).isEmpty()) return;
        long before = state.changes();
        for (UUID id : state.work(cycle, budget)) {
            Trip trip = state.trip(id);
            if (trip == null || trip.terminal()) continue;
            if(trip.medicalDispatch()&&!trip.materialized()){
                var patient=server.getPlayerList().getPlayer(trip.actor().id());
                if(!CityMedicalResponse.awaitingDispatch(patient,trip))cancelTrip(server,trip.actor().id(),trip.id());
                // All medical dispatch movement and both arrivals belong to the physical road owner.
                continue;
            }
            if (trip.status() == Status.DISRUPTED && trip.actor().kind() != ActorKind.BUSINESS) reroute(server, state, trip, cycle);
            Route route=state.route(trip.currentRoute());
            if(nativeRoadService(route)){
                // An elapsed estimate cannot deliver original native parcels or
                // passengers. The physical vehicle owner is the only arrival source.
                state.holdObserved(id,cycle);continue;
            }
            if(route!=null&&nativeMode(route.mode())&&trip.purpose()!=Purpose.FREIGHT
                    &&(trip.actor().kind()==ActorKind.HUNTER||trip.actor().kind()==ActorKind.CIVILIAN)){
                // The same actual MTR fleet carries distant and visible NPCs.
                // A duration estimate cannot independently finish a native ride.
                state.holdObserved(id,cycle);continue;
            }
            if(trip.actor().kind()==ActorKind.HUNTER&&!com.huntersandgates.citylife.TransportHunterBridge.mayAdvanceOffscreen(server,trip.id())){state.holdObserved(id,cycle);continue;}
            if(trip.actor().kind()==ActorKind.CIVILIAN&&!com.huntersandgates.citylife.CityLifeService.mayAdvanceOffscreen(server,trip.id())){state.holdObserved(id,cycle);continue;}
            state.advanceOffscreen(id, cycle);
        }
        // Revenue is transferred into the same public gold account as civilian/property services.
        for (var entry : List.copyOf(state.revenue.entrySet())) if (entry.getValue() > 0 && state.hasRevisionRoom(1)
                && CityLifeService.creditPublic(server, entry.getKey(), entry.getValue())) {
            state.revenue.put(entry.getKey(), 0L); state.changed();
        }
        if(server.overworld().getGameTime()%1200==0)state.prune(cycle);
        if (before != state.changes()) data.setDirty();
    }

    /** Called by a native walking owner only after the exact actor reaches the real destination. */
    /** Pauses with the saved Minecraft clock; rentals and daily salaries retain their Society-day clock. */
    public static long clock(MinecraftServer server){CountryServer.requireThread(server);return new WorldClockDomains.Elapsed(server.overworld().getGameTime()).transportSeconds();}

    public static boolean completeWalk(MinecraftServer server,Actor actor,UUID tripId){
        CountryServer.requireThread(server);var state=state(server);Trip trip=state==null?null:state.trip(tripId);
        Route route=trip==null?null:state.route(trip.currentRoute());
        if(trip==null||!trip.actor().equals(actor)||route==null||route.mode()!=Mode.WALK)return false;
        var destination=InfrastructureServer.facility(server.overworld(),route.destination()).orElse(null);
        if(destination==null||!InfrastructureServer.isReady(server.overworld(),destination.id()))return false;
        if(TransportState.growthWalk(route)&&!GrowthWalking.ready(server.overworld(),route))return false;
        net.minecraft.world.entity.Entity entity=null;
        if(actor.kind()==ActorKind.PLAYER)entity=server.getPlayerList().getPlayer(actor.id());
        else if(actor.kind()==ActorKind.CIVILIAN){var candidate=server.overworld().getEntity(actor.id());if(candidate!=null&&candidate.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))entity=candidate;}
        else if(actor.kind()==ActorKind.HUNTER){var profile=SocietyServices.nativeData(server).getHunterProfile(actor.id());if(profile!=null&&profile.presenceEntityId!=null){var candidate=server.overworld().getEntity(profile.presenceEntityId);if(candidate instanceof net.solocraft.entity.HunterEntity)entity=candidate;}}
        if(entity==null||entity.level()!=server.overworld()||!entity.isAlive()||entity.isPassenger()||entity.distanceToSqr(Vec3.atBottomCenterOf(destination.entrance()))>16)return false;
        if(!state.arriveWalking(actor,tripId,clock(server)))return false;
        SocietyServices.changed(server);return true;
    }
    public static java.util.Optional<Vec3> currentRoadPosition(MinecraftServer server,UUID tripId){
        CountryServer.requireThread(server);var state=state(server);var trip=state==null?null:state.trip(tripId);
        var route=trip==null?null:state.route(trip.currentRoute());if(route==null||nativeMode(route.mode()))return java.util.Optional.empty();
        var path=roadPath(server.overworld(),route);if(path==null)return java.util.Optional.empty();
        var at=path.sample(Math.min(Math.max(0,path.distance()-1),trip.elapsed()*(double)path.distance()/Math.max(1,route.duration())),2);
        return java.util.Optional.of(new Vec3(at.x(),at.y(),at.z()));
    }

    private static void reroute(MinecraftServer server, TransportState state, Trip trip, long cycle) {
        Route current = state.route(trip.currentRoute()); if (current == null) return;
        List<Route> alternative = state.itinerary(current.origin(), trip.destination(), cycle, trip.refundable(), EnumSet.allOf(Mode.class));
        if (alternative.isEmpty()) return;
        // A disruption cannot silently debit a second fare. Cancel escrow and book a funded new itinerary.
        if (!state.cancel(trip.actor(), trip.id(), cycle)) return;
        claimRefund(server, trip.actor());
        // Civilian/Hunter routine owner sees cancellation and requests the replacement using the preserved identity.
    }

    public static TripResult purchaseVehicle(ServerPlayer player, String dealership, String garage, String model) {
        var state = state(player.server); if (state == null) return fail("Vehicle ownership records are unavailable.");
        Offer offer = OFFERS.stream().filter(o -> o.model.equals(model)).findFirst().orElse(null);
        var dealer = InfrastructureServer.facility(player.serverLevel(), dealership).orElse(null);
        var storage = InfrastructureServer.facility(player.serverLevel(), garage).orElse(null);
        if (offer == null || dealer == null || dealer.kind() != FacilityKind.DEALERSHIP || storage == null
                || storage.kind() != FacilityKind.GARAGE && storage.kind() != FacilityKind.PARKING
                || !InfrastructureServer.isReady(player.serverLevel(), dealership) || !InfrastructureServer.isReady(player.serverLevel(), garage)
                || player.distanceToSqr(Vec3.atCenterOf(dealer.entrance())) > 24 * 24) return fail("Choose a completed dealership and nearby garage or parking facility.");
        if (state.vehicles.size() >= TransportState.MAX_VEHICLES || !ModList.get().isLoaded("automobility")) return fail("The native vehicle engine or registration capacity is unavailable.");
        if (!CityLifeService.canUseGarage(player,garage)) return fail("Choose public parking or a garage you own, rent, or have permission to use.");
        if (!state.hasRevisionRoom(2) || state.revenue(dealer.countryId()) > TransportState.MAX_MONEY - offer.price || !PlayerGuildFunds.spend(player, offer.price)) return fail("This vehicle costs " + offer.price + " " + WorldCredits.unitLabel(player) + ".");
        UUID id = UUID.randomUUID();
        state.registerVehicle(new Vehicle(id, new Actor(ActorKind.PLAYER, player.getUUID()), model, garage,
                VehicleStatus.STORED, UUID.nameUUIDFromBytes(("vehicle:" + id).getBytes(StandardCharsets.UTF_8)), null, null, -1,
                offer.price, true, Set.of(), 0, 100, ""));
        state.revenue.merge(dealer.countryId(), offer.price, Math::addExact); state.changed(); SocietyServices.changed(player.server);
        return new TripResult(true, "Vehicle purchased and registered. Collect it at the selected garage.", id);
    }

    /** Retained entry point for existing consumers; the event projection owns the same saved ledger. */
    public static void setIncidentRoadClosure(MinecraftServer server,UUID source,net.minecraft.core.BlockPos center,int radius,boolean closed) {
        applyIncidentRoadEvent(server, closed
                ? new com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadClosure(source,center.getX(),center.getZ(),Math.clamp(radius,0,256))
                : new com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadRelease(source));
    }
    public static void applyIncidentRoadEvent(MinecraftServer server,com.huntersandgates.integration.WorldIntegrationEvent.RoadEvent event) {
        var state=state(server);if(state==null)return;
        long before=state.changes();
        IncidentRoadProjection.apply(state,event);
        if(state.changes()!=before)SocietyServices.changed(server);
    }
    public static TripResult configure(ServerPlayer player,int trafficDensity,boolean internationalTravel) {
        if(!player.hasPermissions(2)&&!player.server.isSingleplayerOwner(player.getGameProfile()))return fail("Only the world owner or an operator may change transport policy.");
        var state=state(player.server);if(state==null||trafficDensity<0||trafficDensity>64)return fail("Choose a traffic density from 0 to 64.");
        var o=state.options();state.configure(new Options(trafficDensity,internationalTravel,o.skipTravel(),o.fuel(),o.maintenance(),o.licenses(),o.theft()));SocietyServices.changed(player.server);
        return new TripResult(true,"Transport policy updated: traffic density "+trafficDensity+", international travel "+(internationalTravel?"open":"closed")+".",null);
    }

    public static TripResult rentVehicle(ServerPlayer player,String garage,String model,int days) { return VehicleOwnershipService.rent(player,garage,model,days); }
    public static TripResult returnRental(ServerPlayer player,UUID vehicle) { return VehicleOwnershipService.returnRental(player,vehicle); }
    public static TripResult vehicleKeys(ServerPlayer player,UUID vehicle,boolean locked,UUID guest,boolean grant) { return VehicleOwnershipService.keys(player,vehicle,locked,guest,grant); }
    public static TripResult repairVehicle(ServerPlayer player,UUID vehicle) { return VehicleOwnershipService.repair(player,vehicle); }

    public static boolean nativeMode(Mode mode) {
        return switch(mode) { case METRO, REGIONAL_RAIL, INTERCITY_RAIL, INTERNATIONAL_RAIL, FERRY, FLIGHT, FREIGHT_RAIL, FREIGHT_WATER, FREIGHT_AIR -> true; default -> false; };
    }

    public static boolean claimRefund(MinecraftServer server, Actor actor) {
        var state = state(server); if (state == null) return false;
        long amount = state.refund(actor);
        if (!state.canClaimRefund(actor, amount) || !credit(server, actor, amount)) return false;
        if (!state.claimRefund(actor, amount)) throw new IllegalStateException("A paid native refund changed during server-thread settlement");
        SocietyServices.changed(server); return true;
    }

    public static RoadVehicleRoute.Path roadPath(ServerLevel level, Route route) {
        CountryServer.requireThread(level.getServer());
        if (route == null) return null;
        // Native routes retain their exact measured source and corners in the
        // existing ticket references. Reobserve those same loaded columns;
        // never reroute a paid ticket or reuse a stale native height cache.
        if (route.roadEdges().stream().anyMatch(ref -> ref.startsWith("native-road/")
                || ref.startsWith("native-surface/"))) {
            var from = InfrastructureServer.facility(level, route.origin()).orElse(null);
            var to = InfrastructureServer.facility(level, route.destination()).orElse(null);
            var plan=InfrastructureServer.planFor(level).orElse(null);
            if(plan==null||!plan.nativePlan()||!NativeParkingAccess.ready(level,from)||!NativeParkingAccess.ready(level,to)
                    ||route.mode()!=Mode.TAXI&&route.mode()!=Mode.FREIGHT_ROAD)return null;
            var path = NativeRoadNavigation.restore(level, route.roadEdges()).orElse(null);
            return path!=null&&path.distance()>=8&&nativeRoute(plan,from,to,route.mode(),path).equals(route)
                    &&TransportReadiness.matchesRoadGeometry(route,path.fingerprint(),path.distance(),path.points(),point(from),point(to))
                    &&path.sample(0,0).y()==from.nativeEndpoint().berth().y()
                    &&path.sample(path.distance(),0).y()==to.nativeEndpoint().berth().y()?path:null;
        }
        if(TransportState.growthWalk(route))return null;
        var geometry = geometry(level); if (geometry == null) return null;
        var existing = geometry.paths.get(route.id()); if (existing != null) return existing;
        var from = InfrastructureServer.facility(level, route.origin()).orElse(null);
        var to = InfrastructureServer.facility(level, route.destination()).orElse(null);
        RoadVehicleRoute.Path result;
        if(MedicalPickup.privateRoute(route.id())){
            boolean fromRoad=MedicalPickup.endpoint(route.origin());
            var pickup=MedicalPickup.parse(fromRoad?route.origin():route.destination());
            var hospital=fromRoad?to:from;
            if(pickup==null||hospital==null||hospital.countryId()!=route.country()
                    ||hospital.kind()!=FacilityKind.HOSPITAL&&hospital.kind()!=FacilityKind.CLINIC)return null;
            var road=new Point(pickup.x(),pickup.z());var facility=point(hospital);
            result=geometry.router.restoreMedicalPickup(route.roadEdges(),fromRoad?road:facility,fromRoad?facility:road,road).orElse(null);
        }else{
            if (from == null || to == null) return null;
            result=route.roadEdges().stream().anyMatch(r -> r.startsWith("point/")) ? geometry.router.restore(route.roadEdges()).orElse(null) : geometry.router.route(point(from), point(to)).orElse(null);
        }
        if (result == null || !route.verification().equals(result.fingerprint())||MedicalPickup.privateRoute(route.id())&&result.distance()!=route.distance()) return null;
        if (geometry.paths.size() < TransportState.MAX_ROUTES) geometry.paths.put(route.id(), result);
        return result;
    }

    /** A bounded geometry query through the same route type used by native
     * vehicles. Facility admission, tickets and funds are separate authorities. */
    public static java.util.Optional<RoadVehicleRoute.Path> previewNativeRoad(
            ServerLevel level, Point from, Point to, int halfWidth) {
        CountryServer.requireThread(level.getServer());
        return NativeRoadNavigation.discover(level, from, to, halfWidth);
    }

    private static void ensureRoadServices(ServerLevel level, TransportState state, InfrastructurePlan.Facility from, InfrastructurePlan.Facility to) {
        if(from.id().equals(to.id()))return;
        if(from.nativeParking()||to.nativeParking()){ensureNativeRoadServices(level,state,from,to);return;}
        var geometry = geometry(level); if (geometry == null) return;
        var path = geometry.router.route(point(from), point(to), state.closedRoadEdges()).orElse(null);
        if (path == null || path.references().size() > 512) return;
        List<Mode> modes = new ArrayList<>(List.of(Mode.TAXI, Mode.FREIGHT_ROAD));
        if (path.distance() <= 192) modes.add(Mode.WALK);
        if ((from.kind() == FacilityKind.BUS_STOP || from.kind() == FacilityKind.BUS_TERMINAL)
                && (to.kind() == FacilityKind.BUS_STOP || to.kind() == FacilityKind.BUS_TERMINAL)) modes.add(Mode.BUS);
        for (Mode mode : modes) {
            if (mode != Mode.WALK && !ModList.get().isLoaded("automobility")) continue;
            String id = "road/" + UUID.nameUUIDFromBytes((from.id() + ">" + to.id() + ":" + mode + ":" + path.fingerprint()).getBytes(StandardCharsets.UTF_8));
            long fare = mode == Mode.WALK ? 0 : Math.max(1, 1 + path.distance() / (mode == Mode.TAXI ? 128 : 512));
            Route route = new Route(id, from.id(), to.id(), mode, from.countryId(), path.distance(), fare,
                    Math.max(1, (path.distance()+(mode==Mode.WALK?3:7)) / (mode == Mode.WALK ? 4 : 8))+(mode==Mode.BUS?4:0), mode == Mode.BUS ? 20 : 1,
                    RoadConstructionServer.isReady(level, path.points()) ? ServiceStatus.READY : ServiceStatus.PROVISIONED, path.fingerprint(), path.references());
            if (state.routes.size() >= TransportState.MAX_ROUTES && state.route(id) == null) continue;
            state.register(route); geometry.paths.put(id, path);
        }
    }

    /** Typed native service identity binds the immutable endpoint manifest as
     * well as the exact provider, path, width, footprint and measured heights. */
    public static boolean nativeRoadService(Route route){return route!=null&&route.id().startsWith("native-service/");}
    static Route nativeRoute(InfrastructurePlan plan,InfrastructurePlan.Facility from,InfrastructurePlan.Facility to,Mode mode,RoadVehicleRoute.Path path){
        if(!plan.nativePlan()||!from.nativeParking()||!to.nativeParking()||!path.nativeObserved()||mode!=Mode.TAXI&&mode!=Mode.FREIGHT_ROAD)
            throw new IllegalArgumentException("Unsupported native parking service");
        String id="native-service/"+UUID.nameUUIDFromBytes((plan.fingerprint()+":"+from.id()+">"+to.id()+":"+mode+":"+path.fingerprint()).getBytes(StandardCharsets.UTF_8));
        return new Route(id,from.id(),to.id(),mode,from.countryId(),path.distance(),Math.max(1,1+path.distance()/(mode==Mode.TAXI?128:512)),
                Math.max(1,(path.distance()+7)/8),1,ServiceStatus.READY,path.fingerprint(),path.references());
    }
    private static void ensureNativeRoadServices(ServerLevel level,TransportState state,InfrastructurePlan.Facility from,InfrastructurePlan.Facility to){
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(plan==null||!plan.nativePlan()||from.id().equals(to.id())||!ModList.get().isLoaded("automobility")
                ||!NativeParkingAccess.ready(level,from)||!NativeParkingAccess.ready(level,to))return;
        var path=NativeRoadNavigation.discover(level,point(from),point(to),3).orElse(null);
        if(path==null||path.distance()<8||path.references().size()>512||path.sample(0,0).y()!=from.nativeEndpoint().berth().y()
                ||path.sample(path.distance(),0).y()!=to.nativeEndpoint().berth().y())return;
        long before=state.changes();state.trimUnusedRoadServices();
        for(var mode:List.of(Mode.TAXI,Mode.FREIGHT_ROAD)){
            var route=nativeRoute(plan,from,to,mode,path);
            if(state.routes.size()>=TransportState.MAX_ROUTES&&state.route(route.id())==null)continue;
            state.register(route);
        }
        if(before!=state.changes())SocietyServices.changed(level.getServer());
    }

    private static Geometry geometry(ServerLevel level) {
        var plan = RoadConstructionServer.planFor(level).orElse(null); if (plan == null) return null;
        Geometry value = GEOMETRY.get(level);
        if (value == null || !value.fingerprint.equals(plan.fingerprint())) {
            value = new Geometry(plan.fingerprint(), new RoadVehicleRoute(plan), new HashMap<>()); GEOMETRY.put(level, value);
        }
        return value;
    }
    private static Point point(InfrastructurePlan.Facility f) { if(f.nativeParking())return new Point(f.nativeEndpoint().berth().x(),f.nativeEndpoint().berth().z());var p = f.entrance(); return new Point(p.getX(), p.getZ()); }
    public static long balance(MinecraftServer server, Actor actor) {
        if (actor.kind() == ActorKind.BUSINESS) return CityLifeService.balanceBusiness(server, actor.id());
        if (actor.kind() == ActorKind.CIVILIAN) return CityLifeService.balanceCivilian(server, actor.id());
        if (actor.kind() == ActorKind.PLAYER) { var p = server.getPlayerList().getPlayer(actor.id()); return p == null ? 0 : Math.clamp(PlayerGuildFunds.balance(p), 0, TransportState.MAX_MONEY); }
        if (actor.kind() == ActorKind.HUNTER) { var p = SocietyServices.nativeData(server).getHunterProfile(actor.id()); return p == null ? 0 : Math.clamp(p.marketGold, 0, TransportState.MAX_MONEY); }
        if(actor.kind()==ActorKind.GUILD){var guild=net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(actor.id());
            return guild==null?0:Math.clamp(com.nexshey.huntersociety.economy.GuildTreasuryManager.balance(guild,SocietyServices.nativeData(server)),0,TransportState.MAX_MONEY);}
        if(actor.kind()==ActorKind.PUBLIC&&actor.id().getMostSignificantBits()==0&&actor.id().getLeastSignificantBits()>=1&&actor.id().getLeastSignificantBits()<=32){
            var city=CityLifeService.state(server);return city==null?0:city.publicBalance((int)actor.id().getLeastSignificantBits()-1);}
        return 0;
    }
    public static boolean spend(MinecraftServer server, Actor actor, long amount) {
        if (amount < 0 || amount > balance(server, actor)) return false;
        if (actor.kind() == ActorKind.BUSINESS) return CityLifeService.spendBusiness(server, actor.id(), amount);
        if (actor.kind() == ActorKind.CIVILIAN) return CityLifeService.spendCivilian(server, actor.id(), amount);
        if (actor.kind() == ActorKind.PLAYER) { var p = server.getPlayerList().getPlayer(actor.id()); return p != null && PlayerGuildFunds.spend(p, amount); }
        if (actor.kind() == ActorKind.HUNTER) { var p = SocietyServices.nativeData(server).getHunterProfile(actor.id()); if (p == null || p.status != HunterLifeStatus.ACTIVE || p.marketGold < amount) return false; p.marketGold -= amount; return true; }
        if(actor.kind()==ActorKind.GUILD){var guild=net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(actor.id());
            return guild!=null&&com.nexshey.huntersociety.economy.GuildTreasuryManager.spend(guild,amount,SocietyServices.nativeData(server),com.nexshey.huntersociety.economy.GuildTreasuryManager.FlowKind.OPERATIONS);}
        if(actor.kind()==ActorKind.PUBLIC&&actor.id().getMostSignificantBits()==0&&actor.id().getLeastSignificantBits()>=1&&actor.id().getLeastSignificantBits()<=32)
            return CityLifeService.spendPublic(server,(int)actor.id().getLeastSignificantBits()-1,amount);
        return amount == 0;
    }
    public static boolean credit(MinecraftServer server, Actor actor, long amount) {
        if (amount < 0 || balance(server, actor) > TransportState.MAX_MONEY - amount) return false;
        if (actor.kind() == ActorKind.BUSINESS) return CityLifeService.creditBusiness(server, actor.id(), amount);
        if (actor.kind() == ActorKind.CIVILIAN) return CityLifeService.creditCivilian(server, actor.id(), amount);
        if (actor.kind() == ActorKind.PLAYER) { var p = server.getPlayerList().getPlayer(actor.id()); return p != null && PlayerGuildFunds.add(p, amount); }
        if (actor.kind() == ActorKind.HUNTER) { var p = SocietyServices.nativeData(server).getHunterProfile(actor.id()); if (p == null) return false; p.marketGold += amount; return true; }
        if(actor.kind()==ActorKind.GUILD){var guild=net.solocraft.guild.GuildSavedData.get(server.overworld()).getGuild(actor.id());
            return guild!=null&&com.nexshey.huntersociety.economy.GuildTreasuryManager.credit(guild,amount,SocietyServices.nativeData(server),com.nexshey.huntersociety.economy.GuildTreasuryManager.FlowKind.OTHER);}
        if(actor.kind()==ActorKind.PUBLIC&&actor.id().getMostSignificantBits()==0&&actor.id().getLeastSignificantBits()>=1&&actor.id().getLeastSignificantBits()<=32)
            return CityLifeService.creditPublic(server,(int)actor.id().getLeastSignificantBits()-1,amount);
        return false;
    }
    public static void stopped(MinecraftServer server) { GEOMETRY.keySet().removeIf(level -> level.getServer() == server); }
    private static Quote unavailable(String message) { return new Quote(false, message, 0, 0, 0, List.of()); }
    private static TripResult fail(String message) { return new TripResult(false, message, null); }
}
