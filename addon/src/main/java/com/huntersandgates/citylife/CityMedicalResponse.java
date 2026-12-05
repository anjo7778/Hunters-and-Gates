package com.huntersandgates.citylife;

import com.huntersandgates.transport.vehicle.VehicleSeats;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.tournament.TournamentSuppression;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.MedicalPickup;
import com.huntersandgates.transport.service.TransportState;
import net.neoforged.fml.ModList;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import com.huntersandgates.society.SocietyServices;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Local on-duty medical attendance. No spawned responder, chunk ticket,
 * arbitrary incident, offscreen healing, teleport or new currency.
 * Pending reservations are deliberately online-only; disconnect/restart
 * releases them without a fee. Completed care uses the existing saved ledger.
 */
public final class CityMedicalResponse {
    public static final long FARE=40,TIMEOUT=1200;
    private static final int MAX_ACTIVE=32,RANGE=24;
    public record Quote(String facility,UUID medic,long propertyVersion,long fare,String address){}
    public record Pending(UUID id,String facility,long started,long expires){}
    public record SceneQuote(UUID ticket,UUID clinician,String hospital,long propertyVersion,long societyCycle,long fare){}
    public record StretcherQuote(UUID ticket,UUID clinician,BlockPos start,BlockPos staging,String routeProof){}
    /** A local facility-to-facility ticket, not a promise of roadside pickup or medical treatment. */
    public record AmbulanceQuote(TransportState.Route route,long originVersion,long hospitalVersion,UUID clinician,
                                 String originAddress,String hospitalAddress){}
    public record DispatchQuote(AmbulanceQuote ride,TransportState.Route outbound){
        public DispatchQuote{
            if(ride==null||!TransportState.medicalItinerary(java.util.Arrays.asList(outbound,ride.route())))
                throw new IllegalArgumentException("Invalid dispatch quote");
        }
        public long fare(){return outbound.fare()+ride.route().fare();}
    }
    private static final int AMBULANCE_RADIUS=2048;
    public static final int MAX_DISPATCH_DISTANCE=512,MAX_DISPATCHES=8;
    private static final long DISPATCH_WAIT_SECONDS=300,PICKUP_WAIT_SECONDS=120;
    private static final String CREW_TRIP="huntersgates_ambulance_crew",ATTENDED="huntersgates_ambulance_attended";
    private record Request(UUID id,ServerPlayer patient,Quote quote,long start,BlockPos anchor){}
    private static final Map<MinecraftServer,Map<UUID,Request>> ACTIVE=new WeakHashMap<>();
    private CityMedicalResponse(){}
    private static Map<UUID,Request> requests(MinecraftServer server){return ACTIVE.computeIfAbsent(server,s->new LinkedHashMap<>());}
    private static boolean activePatient(ServerPlayer p){
        return p!=null&&p.level().dimension().equals(Level.OVERWORLD)&&ModernWorldServer.enabled(p.serverLevel())
                &&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!TrainingService.active(p)
                &&!TournamentSuppression.limited(p);
    }
    private static boolean presentPatient(ServerPlayer p){return activePatient(p)&&!p.isPassenger();}
    private static boolean readyPatient(ServerPlayer p,CityLifeState s){
        return presentPatient(p)&&p.getHealth()<p.getMaxHealth()
                &&s.recoveryUsedCycle.getOrDefault(p.getUUID(),-1L)<CityLifeService.cycle(p.server)
                &&PlayerGuildFunds.balance(p)>=FARE;
    }
    private static boolean eligibleWaitingPatient(ServerPlayer patient,CityLifeState city,TransportState.Trip ticket){
        // A completed physical assessment is sufficient to continue the
        // already-funded return, even if treatment consumed the daily limit
        // or the actual injury has now healed. It is not a new treatment right.
        boolean ridingAid=activePatient(patient)&&patient.getVehicle() instanceof com.huntersandgates.entity.MedicalStretcherEntity stretcher
                &&stretcher.owns(patient,ticket);
        return (presentPatient(patient)||ridingAid)&&(readyPatient(patient,city)||!ticket.dispatching()
                &&ticket.clinician()!=null&&pickupAssessed(patient.serverLevel(),ticket));
    }
    private static boolean validFacility(ServerPlayer p,CityLifeState s,InfrastructurePlan.Facility f){
        if(f==null||(f.kind()!=FacilityKind.HOSPITAL&&f.kind()!=FacilityKind.CLINIC)
                ||!InfrastructureServer.isReady(p.serverLevel(),f.id())||!p.serverLevel().hasChunkAt(f.terminal()))return false;
        var property=s.property(f.id());
        return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                &&property.mayEnter(p.getUUID(),CityLifeService.cycle(p.server))&&CityLifeService.nearService(p,f.id());
    }
    private static boolean medicAvailable(CityLifeState s,CityLifeState.Civilian c,String facility){
        if(c==null||c.health()<16||c.trip()!=null||!c.destination().isEmpty()||c.routine()!=CityLifeState.Routine.WORKING
                ||(c.job()!=CityLifeState.Job.DOCTOR&&c.job()!=CityLifeState.Job.NURSE)
                ||!facility.equals(c.workplace())||!facility.equals(c.location()))return false;
        var business=s.business(facility);
        return business!=null&&business.employees().contains(c.id())
                &&s.incidents().stream().noneMatch(i->i.status()!=CityLifeState.IncidentStatus.CLOSED
                &&(i.affected().contains(c.id())||i.workers().contains(c.id())));
    }
    private static Villager body(ServerPlayer patient,CityLifeState state,Quote q){
        var c=state.civilian(q.medic());
        if(!medicAvailable(state,c,q.facility()))return null;
        var body=CityLifeService.transitBody(patient.serverLevel(),q.medic());
        return body!=null&&!body.isRemoved()&&!body.isPassenger()&&body.getHealth()>=16
                &&patient.serverLevel().hasChunkAt(body.blockPosition())
                &&body.distanceToSqr(patient)<=RANGE*RANGE?body:null;
    }
    private static boolean inUse(MinecraftServer server,UUID medic){
        var transit=TransportService.state(server);
        return requests(server).values().stream().anyMatch(r->r.quote().medic().equals(medic))
                ||transit!=null&&transit.activeMedicalCrew(medic)!=null;
    }
    /** Select only real nearby, already materialized on-duty clinicians. */
    public static Quote quote(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        var state=CityLifeService.state(patient.server);
        if(state==null||!readyPatient(patient,state)||activeAmbulance(patient)||requests(patient.server).containsKey(patient.getUUID())
                ||requests(patient.server).size()>=MAX_ACTIVE)return null;
        var plan=InfrastructureServer.planFor(patient.serverLevel()).orElse(null);
        if(plan==null||!plan.fingerprint().equals(state.infrastructureFingerprint()))return null;
        // The bounded physical search avoids scanning all doctors or loading any remote medical facility.
        return patient.serverLevel().getEntitiesOfClass(Villager.class,patient.getBoundingBox().inflate(RANGE),
                v->v.isAlive()&&!v.isRemoved()&&v.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                        &&v.distanceToSqr(patient)<=RANGE*RANGE)
                .stream().sorted(Comparator.comparingDouble((Villager v)->v.distanceToSqr(patient)).thenComparing(Villager::getUUID))
                .limit(32).map(v->{
                    var person=state.civilian(v.getUUID());
                    if(person==null||inUse(patient.server,person.id())||!medicAvailable(state,person,person.workplace()))return null;
                    var facility=plan.facility(person.workplace()).orElse(null);
                    if(!validFacility(patient,state,facility))return null;
                    var p=state.property(facility.id());
                    var q=new Quote(facility.id(),person.id(),p.version(),FARE,facility.address());
                    return body(patient,state,q)!=null?q:null;
                }).filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }
    private static boolean activeAmbulance(ServerPlayer patient){
        var state=TransportService.state(patient.server);
        return state!=null&&state.trips().stream().anyMatch(t->t.actor().kind()==TransportState.ActorKind.PLAYER
                &&t.actor().id().equals(patient.getUUID())&&t.purpose()==TransportState.Purpose.EMERGENCY&&!t.terminal());
    }
    private static boolean publicFacility(ServerPlayer patient,CityLifeState state,InfrastructurePlan.Facility facility){
        if(facility==null||facility.kind()==FacilityKind.ISLAND_ESTATE||!InfrastructureServer.isReady(patient.serverLevel(),facility.id()))return false;
        var property=state.property(facility.id());
        return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC
                &&property.mayEnter(patient.getUUID(),CityLifeService.cycle(patient.server));
    }
    private static boolean hospital(InfrastructurePlan.Facility facility){
        return facility!=null&&(facility.kind()==FacilityKind.HOSPITAL||facility.kind()==FacilityKind.CLINIC);
    }
    private static UUID onDutyClinician(CityLifeState state,String facility){
        var business=state.business(facility);
        return business==null?null:business.employees().stream().sorted()
                .filter(id->medicAvailable(state,state.civilian(id),facility)).findFirst().orElse(null);
    }
    /** A staffed dispatch can reserve only an existing loaded clinician near the hospital's actual entrance. */
    private static UUID physicalDispatchClinician(ServerPlayer patient,CityLifeState city,InfrastructurePlan.Facility hospital){
        if(hospital==null||city.density()==0)return null;
        var business=city.business(hospital.id());
        if(business==null)return null;
        return business.employees().stream().sorted().filter(id->!inUse(patient.server,id)
                &&medicAvailable(city,city.civilian(id),hospital.id())).filter(id->{
            var body=CityLifeService.transitBody(patient.serverLevel(),id);
            return body!=null&&!body.isPassenger()&&!body.isRemoved()&&body.getHealth()>=16
                    &&patient.serverLevel().isPositionEntityTicking(body.blockPosition())
                    &&body.distanceToSqr(Vec3.atBottomCenterOf(hospital.entrance()))<=24*24;
        }).findFirst().orElse(null);
    }
    /** Read-only bounded survey; no generation, no new ticket/vehicle and no fee on phone open. */
    public static AmbulanceQuote ambulanceQuote(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        var city=CityLifeService.state(patient.server);var transit=TransportService.state(patient.server);
        if(city==null||transit==null||!ModList.get().isLoaded("automobility")||!readyPatient(patient,city)
                ||requests(patient.server).containsKey(patient.getUUID())
                ||transit.trips().stream().anyMatch(t->t.actor().kind()==TransportState.ActorKind.PLAYER
                        &&t.actor().id().equals(patient.getUUID())&&!t.terminal()))return null;
        var plan=InfrastructureServer.planFor(patient.serverLevel()).orElse(null);
        if(plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint()))return null;
        var origin=plan.facilities().stream().filter(f->patient.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=24*24
                        &&patient.distanceToSqr(Vec3.atCenterOf(f.terminal()))<=24*24&&patient.serverLevel().hasChunkAt(f.entrance())
                        &&publicFacility(patient,city,f))
                .min(Comparator.comparingDouble((InfrastructurePlan.Facility f)->patient.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).orElse(null);
        if(origin==null||hospital(origin))return null;
        // Limit path searches to the two nearest commissioned staffed local destinations.
        var destinations=plan.bySite(origin.site()).stream().filter(f->hospital(f)&&!f.id().equals(origin.id())
                        &&patient.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=(long)AMBULANCE_RADIUS*AMBULANCE_RADIUS
                        &&publicFacility(patient,city,f)&&onDutyClinician(city,f.id())!=null)
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->patient.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        for(var destination:destinations){
            var route=TransportService.previewMedicalRoad(patient.serverLevel(),origin,destination);
            if(route==null||PlayerGuildFunds.balance(patient)<route.fare()+FARE)continue;
            return new AmbulanceQuote(route,city.property(origin.id()).version(),city.property(destination.id()).version(),
                    onDutyClinician(city,destination.id()),origin.address(),destination.address());
        }
        return null;
    }
    /** The outbound road must already be loaded and entity-ticking; no new chunk tickets. */
    public static DispatchQuote dispatchQuote(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        var transit=TransportService.state(patient.server);
        if(transit==null||transit.options().trafficDensity()==0||transit.trips().stream()
                .filter(t->t.medicalDispatch()&&!t.terminal()).count()>=MAX_DISPATCHES)return null;
        var ride=ambulanceQuote(patient);
        if(ride==null||ride.route().distance()>MAX_DISPATCH_DISTANCE)return roadsideDispatchQuote(patient,transit);
        var hospital=InfrastructureServer.facility(patient.serverLevel(),ride.route().destination()).orElse(null);
        var pickup=InfrastructureServer.facility(patient.serverLevel(),ride.route().origin()).orElse(null);
        var city=CityLifeService.state(patient.server);
        UUID clinician=city==null?null:physicalDispatchClinician(patient,city,hospital);
        var outbound=TransportService.previewMedicalRoad(patient.serverLevel(),hospital,pickup);
        if(clinician==null||outbound==null||outbound.distance()>MAX_DISPATCH_DISTANCE
                ||!TransportService.loadedMedicalDispatchPath(patient.serverLevel(),outbound)
                ||!TransportService.loadedMedicalDispatchPath(patient.serverLevel(),ride.route())
                ||PlayerGuildFunds.balance(patient)<outbound.fare()+ride.route().fare()+FARE)return roadsideDispatchQuote(patient,transit);
        return new DispatchQuote(new AmbulanceQuote(ride.route(),ride.originVersion(),ride.hospitalVersion(),clinician,
                ride.originAddress(),ride.hospitalAddress()),outbound);
    }
    private static boolean samePickupCity(ServerPlayer patient,MedicalPickup point,InfrastructurePlan.Facility hospital){
        var saved=CountryServer.data(patient.server);
        if(!saved.healthy())return false;
        var countries=saved.state();
        int country=countries.countryAt(point.x(),point.z());
        return country>=0&&country==hospital.countryId()&&countries.closestCity(country,point.x(),point.z())==hospital.cityId();
    }
    private static Vec3 validRoadside(ServerPlayer patient,InfrastructurePlan plan,MedicalPickup pickup){
        if(pickup==null)return null;
        var position=TransportService.medicalPickupPosition(patient.serverLevel(),pickup.id());
        if(position==null||patient.distanceToSqr(position)>64
                ||plan.at(pickup.x(),(int)Math.floor(position.y),pickup.z()).isPresent()
                ||plan.at(patient.getBlockX(),patient.getBlockY(),patient.getBlockZ()).isPresent())return null;
        return position;
    }
    /** Server-derived local road position, not an arbitrary coordinate supplied by a client. */
    private static DispatchQuote roadsideDispatchQuote(ServerPlayer patient,TransportState transit){
        var city=CityLifeService.state(patient.server);
        if(city==null||!readyPatient(patient,city)||requests(patient.server).containsKey(patient.getUUID())
                ||transit.trips().stream().anyMatch(t->t.actor().kind()==TransportState.ActorKind.PLAYER
                        &&t.actor().id().equals(patient.getUUID())&&!t.terminal()))return null;
        var plan=InfrastructureServer.planFor(patient.serverLevel()).orElse(null);
        if(plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ||plan.at(patient.getBlockX(),patient.getBlockY(),patient.getBlockZ()).isPresent())return null;
        var hospitals=plan.facilities().stream().filter(f->hospital(f)&&publicFacility(patient,city,f)
                        &&patient.distanceToSqr(Vec3.atCenterOf(f.entrance()))<=MAX_DISPATCH_DISTANCE*MAX_DISPATCH_DISTANCE
                        &&physicalDispatchClinician(patient,city,f)!=null)
                .sorted(Comparator.comparingDouble((InfrastructurePlan.Facility f)->patient.distanceToSqr(Vec3.atCenterOf(f.entrance())))
                        .thenComparing(InfrastructurePlan.Facility::id)).limit(2).toList();
        for(var h:hospitals){
            UUID clinician=physicalDispatchClinician(patient,city,h);
            if(clinician==null)continue;
            var legs=TransportService.previewRoadsideMedical(patient,h);
            if(legs.size()!=2)continue;
            var out=legs.getFirst();var back=legs.getLast();var pickup=MedicalPickup.parse(back.origin());
            if(validRoadside(patient,plan,pickup)==null||!samePickupCity(patient,pickup,h)
                    ||!TransportService.loadedMedicalDispatchPath(patient.serverLevel(),out)
                    ||!TransportService.loadedMedicalDispatchPath(patient.serverLevel(),back)
                    ||PlayerGuildFunds.balance(patient)<out.fare()+back.fare()+FARE)continue;
            return new DispatchQuote(new AmbulanceQuote(back,0,city.property(h.id()).version(),clinician,
                    pickup.label(),h.address()),out);
        }
        return null;
    }
    /** Checks the real owner still waiting at the agreed public pickup. No client coordinates or offscreen arrival. */
    public static boolean awaitingDispatch(ServerPlayer patient,TransportState.Trip ticket){
        if(patient==null||ticket==null||!ticket.medicalDispatch()||ticket.terminal()
                ||!ticket.actor().id().equals(patient.getUUID()))return false;
        CountryServer.requireThread(patient.server);
        var city=CityLifeService.state(patient.server);var transit=TransportService.state(patient.server);
        if(city==null||transit==null||!eligibleWaitingPatient(patient,city,ticket)||requests(patient.server).containsKey(patient.getUUID())
                ||ticket.clinician()!=null&&!crewEligible(patient.serverLevel(),ticket))return false;
        long now=TransportService.clock(patient.server);
        long since=ticket.dispatching()?ticket.createdCycle():ticket.departureCycle();
        if(now<since||now-since>=(ticket.dispatching()?DISPATCH_WAIT_SECONDS:PICKUP_WAIT_SECONDS))return false;
        var out=transit.route(ticket.routes().getFirst());var back=transit.route(ticket.routes().getLast());
        if(!TransportState.medicalItinerary(java.util.Arrays.asList(out,back))
                ||back.status()!=TransportState.ServiceStatus.READY||!transit.available(back)
                ||ticket.dispatching()&&(out.status()!=TransportState.ServiceStatus.READY||!transit.available(out)||transit.options().trafficDensity()==0))return false;
        var plan=InfrastructureServer.planFor(patient.serverLevel()).orElse(null);
        if(plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint()))return false;
        var pickup=plan.facility(back.origin()).orElse(null);var hospital=plan.facility(back.destination()).orElse(null);
        if(MedicalPickup.privateRoute(back.id())){
            var point=MedicalPickup.parse(back.origin());
            return hospital(hospital)&&publicFacility(patient,city,hospital)&&onDutyClinician(city,hospital.id())!=null
                    &&validRoadside(patient,plan,point)!=null&&samePickupCity(patient,point,hospital)
                    &&TransportService.roadPath(patient.serverLevel(),back)!=null
                    &&(!ticket.dispatching()||TransportService.roadPath(patient.serverLevel(),out)!=null);
        }
        return publicFacility(patient,city,pickup)&&hospital(hospital)&&publicFacility(patient,city,hospital)
                &&pickup.site().equals(hospital.site())&&onDutyClinician(city,hospital.id())!=null
                &&patient.serverLevel().hasChunkAt(pickup.entrance())
                &&patient.distanceToSqr(Vec3.atCenterOf(pickup.entrance()))<=24*24;
    }
    /** Before first boarding, recheck the actual patient's condition, local departure and staffed destination. */
    public static boolean canBoardAmbulance(ServerPlayer patient,TransportState.Trip ticket,TransportState.Route route){
        CountryServer.requireThread(patient.server);
        var city=CityLifeService.state(patient.server);
        if(city==null||ticket==null||route==null
                ||!eligibleWaitingPatient(patient,city,ticket)
                ||ticket.purpose()!=TransportState.Purpose.EMERGENCY
                ||ticket.actor().kind()!=TransportState.ActorKind.PLAYER||!ticket.actor().id().equals(patient.getUUID())
                ||ticket.dispatching()||ticket.medicalDispatch()&&!awaitingDispatch(patient,ticket)
                ||!ticket.medicalDispatch()&&ticket.routes().size()!=1||!ticket.currentRoute().equals(route.id())
                ||route.mode()!=TransportState.Mode.TAXI||route.status()!=TransportState.ServiceStatus.READY
                ||!route.id().startsWith("road/")||requests(patient.server).containsKey(patient.getUUID()))return false;
        var plan=InfrastructureServer.planFor(patient.serverLevel()).orElse(null);
        if(plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint()))return false;
        if(ticket.clinician()!=null&&!pickupAssessed(patient.serverLevel(),ticket))return false;
        if(MedicalPickup.privateRoute(route.id()))
            return ticket.medicalDispatch()&&!ticket.dispatching()&&awaitingDispatch(patient,ticket)
                    &&TransportService.loadedMedicalDispatchPath(patient.serverLevel(),route);
        var from=plan.facility(route.origin()).orElse(null);var to=plan.facility(route.destination()).orElse(null);
        return publicFacility(patient,city,from)&&hospital(to)&&publicFacility(patient,city,to)&&from.site().equals(to.site())
                &&onDutyClinician(city,to.id())!=null&&patient.distanceToSqr(Vec3.atCenterOf(from.entrance()))<=24*24
                &&patient.serverLevel().hasChunkAt(from.entrance())
                &&route.equals(TransportService.previewMedicalRoad(patient.serverLevel(),from,to));
    }
    /** Existing worker, exact persisted ticket, never a newly created civilian. */
    public static Villager crewBody(ServerLevel level,TransportState.Trip ticket){
        if(ticket==null||ticket.clinician()==null)return null;
        return CityLifeService.transitBody(level,ticket.clinician());
    }
    private static boolean crewEligible(ServerLevel level,TransportState.Trip ticket){
        var city=CityLifeService.state(level.getServer());
        var transit=TransportService.state(level.getServer());
        if(city==null||transit==null||ticket.clinician()==null||!ticket.equals(transit.activeMedicalCrew(ticket.clinician()))
                ||!medicAvailable(city,city.civilian(ticket.clinician()),ticket.destination()))return false;
        var body=crewBody(level,ticket);
        if(body==null||body.isRemoved()||body.getHealth()<16||!level.hasChunkAt(body.blockPosition()))return false;
        var tag=body.getPersistentData();
        if(tag.hasUUID(CREW_TRIP)&&ticket.id().equals(tag.getUUID(CREW_TRIP))){
            if(!body.isPassenger())return true;
            return com.huntersandgates.transport.vehicle.RoadTrafficServer.hasTripOccupant(level,ticket,body);
        }
        var home=InfrastructureServer.facility(level,ticket.destination()).orElse(null);
        return ticket.dispatching()&&!body.isPassenger()&&home!=null
                &&body.distanceToSqr(Vec3.atBottomCenterOf(home.entrance()))<=24*24;
    }
    public static boolean assignedCrew(TransportState.Trip ticket,Entity body){
        return ticket!=null&&ticket.clinician()!=null&&body instanceof Villager
                &&ticket.clinician().equals(body.getUUID())&&body.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG)
                &&body.getPersistentData().hasUUID(CREW_TRIP)&&ticket.id().equals(body.getPersistentData().getUUID(CREW_TRIP));
    }
    /** Real local approach and mount. The native automobile must wait for this exact body. */
    public static boolean boardDispatchCrew(ServerLevel level,TransportState.Trip ticket,Entity vehicle){
        return boardDispatchCrew(level,ticket,vehicle,VehicleSeats.DIRECT);
    }
    public static <E extends Entity> boolean boardDispatchCrew(ServerLevel level,TransportState.Trip ticket,E vehicle,VehicleSeats<E> seats){
        if(ticket.clinician()==null)return true;
        var body=crewBody(level,ticket);
        // Once the actual crew is seated on the hospital-bound leg, injury or
        // a changed duty must not strand the patient and worker away from care.
        if(!ticket.dispatching()&&assignedCrew(ticket,body)&&seats.hasOccupant(vehicle,body))return true;
        if(!crewEligible(level,ticket))return false;
        var tags=body.getPersistentData();
        if(!tags.hasUUID(CREW_TRIP)||!ticket.id().equals(tags.getUUID(CREW_TRIP))){
            tags.putUUID(CREW_TRIP,ticket.id());tags.remove(ATTENDED);
        }
        if(seats.hasOccupant(vehicle,body))return true;
        if(body.isPassenger()||!ticket.dispatching()&&!pickupAssessed(level,ticket))return false;
        if(body.distanceToSqr(vehicle)>16||!body.hasLineOfSight(vehicle)){
            body.setNoAi(false);
            if(RoadFurnitureServer.mayCross(level,body.position(),vehicle.position()))
                body.getNavigation().moveTo(vehicle,0.8);
            else body.getNavigation().stop();
            return false;
        }
        body.getNavigation().stop();
        boolean mounted=seats.board(vehicle,body);
        body.setNoAi(mounted);
        return mounted;
    }
    public static boolean pickupAssessed(ServerLevel level,TransportState.Trip ticket){
        if(ticket.clinician()==null)return true;
        var body=crewBody(level,ticket);
        return crewEligible(level,ticket)&&assignedCrew(ticket,body)&&body.getPersistentData().getBoolean(ATTENDED);
    }
    /** Quotes only the caller's current, assessed pickup with the original real clinician at contact. */
    public static SceneQuote sceneQuote(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        var city=CityLifeService.state(patient.server);var transit=TransportService.state(patient.server);
        if(city==null||transit==null||!readyPatient(patient,city))return null;
        var ticket=transit.trips().stream().filter(t->!t.terminal()&&t.medicalDispatch()&&!t.dispatching()
                &&!t.materialized()&&t.clinician()!=null&&t.actor().id().equals(patient.getUUID())).findFirst().orElse(null);
        if(ticket==null||!awaitingDispatch(patient,ticket)||!pickupAssessed(patient.serverLevel(),ticket))return null;
        var medic=crewBody(patient.serverLevel(),ticket);
        if(medic==null||medic.isPassenger()||medic.distanceToSqr(patient)>9||!medic.hasLineOfSight(patient))return null;
        var property=city.property(ticket.destination());
        if(property==null)return null;
        return new SceneQuote(ticket.id(),ticket.clinician(),ticket.destination(),property.version(),
                CityLifeService.cycle(patient.server),FARE);
    }
    /** Optional, explicit consent to the native daily care transaction at the scene. */
    public static CityLifeState.Outcome sceneCare(ServerPlayer patient,SceneQuote expected){
        CountryServer.requireThread(patient.server);
        if(expected==null||patient.server.getPlayerList().getPlayer(patient.getUUID())!=patient)
            return CityLifeService.fail("No authenticated on-scene medical quote.");
        var current=sceneQuote(patient);
        if(current==null||!current.equals(expected))
            return CityLifeService.fail("The clinician, patient or treatment quote changed; no charge.");
        var city=CityLifeService.state(patient.server);
        var result=CityLifeService.settleMedicalCare(patient,city,city.property(current.hospital()),true);
        if(result.ok()){
            var actual=TransportService.trip(patient.server,current.ticket());
            var medic=actual==null?null:crewBody(patient.serverLevel(),actual);
            if(medic!=null&&assignedCrew(actual,medic)){
                medic.getLookControl().setLookAt(patient.getX(),patient.getEyeY(),patient.getZ());
                medic.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                patient.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        patient.getX(),patient.getY()+.8,patient.getZ(),5,.2,.3,.2,.01);
            }
            patient.sendSystemMessage(Component.literal("On-scene care complete. Your existing ambulance ticket remains valid; hospital care shares today's medical limit."));
        }
        return result;
    }
    /** Loaded flat corridor for a temporary patient-loading aid. It never
     * generates a road, changes a block, crosses a private deed, or ignores collisions. */
    public static boolean stretcherSpace(ServerPlayer patient,TransportState.Trip ticket,Vec3 position,Entity aid){
        if(ticket==null||position==null||!ticket.actor().id().equals(patient.getUUID())||ticket.clinician()==null)return false;
        var level=patient.serverLevel();var city=CityLifeService.state(patient.server);
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(city==null||plan==null||!plan.fingerprint().equals(city.infrastructureFingerprint())
                ||Math.abs(position.y-Math.floor(position.y))>.05)return false;
        // A square clearance envelope conservatively covers the full turning
        // length of the cot and the unmodified upright player collision body.
        var box=new net.minecraft.world.phys.AABB(position.x-1.16,position.y+.01,position.z-1.16,
                position.x+1.16,position.y+2.45,position.z+1.16);
        for(double dx:new double[]{-1.15,0,1.15})for(double dz:new double[]{-1.15,0,1.15}){
            var feet=BlockPos.containing(position.add(dx,0,dz));
            if(!level.hasChunkAt(feet)||!level.isPositionEntityTicking(feet)||!level.getWorldBorder().isWithinBounds(feet)
                    ||!level.hasChunkAt(feet.below())||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP))return false;
            var facility=plan.at(feet.getX(),feet.getY(),feet.getZ()).orElse(null);
            if(facility!=null&&!publicFacility(patient,city,facility))return false;
        }
        return level.noCollision(aid==null?patient:aid,box)&&!level.containsAnyLiquid(box);
    }
    private static boolean flatStretcherCorridor(ServerPlayer patient,TransportState.Trip ticket,Vec3 start,Vec3 end){
        double distance=start.distanceTo(end);
        if(distance<1||distance>16||Math.abs(start.y-end.y)>.05)return false;
        int steps=Math.max(1,(int)Math.ceil(distance*4));
        for(int i=0;i<=steps;i++){
            Vec3 at=start.lerp(end,i/(double)steps);
            if(!stretcherSpace(patient,ticket,at,null))return false;
        }
        return true;
    }
    /** Quote an optional short real roll to a safe local staging point, not a substitute for native travel. */
    public static StretcherQuote stretcherQuote(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        if(!presentPatient(patient)||patient.getHealth()>patient.getMaxHealth()*.5f)return null;
        var transit=TransportService.state(patient.server);
        if(transit==null)return null;
        var ticket=transit.trips().stream().filter(t->!t.terminal()&&t.medicalDispatch()&&!t.dispatching()
                &&!t.materialized()&&t.clinician()!=null&&t.actor().id().equals(patient.getUUID())).findFirst().orElse(null);
        if(ticket==null||!awaitingDispatch(patient,ticket)||!pickupAssessed(patient.serverLevel(),ticket))return null;
        var medic=crewBody(patient.serverLevel(),ticket);
        if(medic==null||medic.isPassenger()||medic.distanceToSqr(patient)>9||!medic.hasLineOfSight(patient))return null;
        var route=transit.route(ticket.currentRoute());var path=route==null?null:TransportService.roadPath(patient.serverLevel(),route);
        if(path==null)return null;
        var start=path.sample(0,2);var forward=path.sample(Math.min(4,path.distance()),2);
        Vec3 lane=new Vec3(start.x(),start.y(),start.z());
        Vec3 side=new Vec3(forward.x()-start.x(),0,forward.z()-start.z()).normalize().cross(new Vec3(0,1,0));
        for(int direction:new int[]{1,-1})for(int offset:new int[]{4,5}){
            BlockPos pos=BlockPos.containing(lane.add(side.scale(direction*offset)));
            Vec3 staging=Vec3.atBottomCenterOf(pos);
            if(staging.distanceToSqr(lane)>36||!flatStretcherCorridor(patient,ticket,patient.position(),staging))continue;
            return new StretcherQuote(ticket.id(),ticket.clinician(),patient.blockPosition(),pos,route.verification());
        }
        return null;
    }
    public static CityLifeState.Outcome assistBoarding(ServerPlayer patient,StretcherQuote expected){
        CountryServer.requireThread(patient.server);
        if(expected==null||patient.server.getPlayerList().getPlayer(patient.getUUID())!=patient)
            return CityLifeService.fail("No authenticated stretcher request.");
        var current=stretcherQuote(patient);
        if(!expected.equals(current))return CityLifeService.fail("The patient, clinician or loading corridor changed.");
        var ticket=TransportService.trip(patient.server,current.ticket());
        if(ticket==null||!com.huntersandgates.entity.MedicalStretcherEntity.start(patient,ticket,Vec3.atBottomCenterOf(current.staging())))
            return CityLifeService.fail("The native stretcher could not accept the patient.");
        return CityLifeService.ok("Clinician-assisted loading started. The stretcher rolls only along the checked local corridor; no additional fare.",ticket.id().toString());
    }
    /** Called only after the road owner has physically stopped and verified a safe local exit. */
    public static void crewDismounted(ServerLevel level,TransportState.Trip ticket,Villager body,Vec3 position){
        if(!assignedCrew(ticket,body))return;
        crewDismounted(level,ticket,body,position,body.getVehicle(),VehicleSeats.DIRECT);
    }
    public static <E extends Entity> void crewDismounted(ServerLevel level,TransportState.Trip ticket,Villager body,
                                                        Vec3 position,E vehicle,VehicleSeats<E> seats){
        if(!assignedCrew(ticket,body))return;
        if(vehicle!=null)seats.dismount(vehicle,body);
        if(body.isPassenger())return;
        body.setNoAi(false);body.getNavigation().stop();
        body.moveTo(position.x,position.y,position.z,body.getYRot(),body.getXRot());
        var city=CityLifeService.state(level.getServer());var worker=city==null?null:city.civilian(body.getUUID());
        if(worker!=null){
            worker.position=new CityLifeState.Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
            worker.health=Math.clamp((int)Math.ceil(body.getHealth()),0,20);
            city.changed();SocietyServices.changed(level.getServer());
        }
    }
    /** During pickup, the actual clinician must reach and inspect the actual patient.
     * This acknowledges attendance only; it does not heal or take a treatment payment. */
    static boolean tickDispatchCrew(ServerLevel level,CityLifeState city,CityLifeState.Civilian worker,Villager body){
        // Unrelated civilians never scan the native trip ledger in the physical tick.
        if(!body.getPersistentData().hasUUID(CREW_TRIP))return false;
        var transit=TransportService.state(level.getServer());
        var trip=transit==null?null:transit.activeMedicalCrew(worker.id());
        if(trip==null){
            if(!body.isPassenger()){
                var old=transit==null?null:transit.trip(body.getPersistentData().getUUID(CREW_TRIP));
                if(old!=null&&old.terminal()&&worker.id().equals(old.clinician()))
                    releaseDispatchCrew(level.getServer(),old,old.status()==TransportState.Status.ARRIVED);
                else{
                    body.getPersistentData().remove(CREW_TRIP);body.getPersistentData().remove(ATTENDED);
                    body.setNoAi(false);body.getNavigation().stop();
                }
            }
            return false;
        }
        worker.position=new CityLifeState.Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
        worker.health=Math.clamp((int)Math.ceil(body.getHealth()),0,20);
        if(!trip.dispatching()&&!trip.materialized()&&assignedCrew(trip,body)&&!body.isPassenger()
                &&!body.getPersistentData().getBoolean(ATTENDED)&&crewEligible(level,trip)){
            var patient=level.getServer().getPlayerList().getPlayer(trip.actor().id());
            if(patient!=null&&awaitingDispatch(patient,trip)){
                if(body.distanceToSqr(patient)<=9&&body.hasLineOfSight(patient)){
                    body.getNavigation().stop();body.getLookControl().setLookAt(patient.getX(),patient.getEyeY(),patient.getZ());
                    body.getPersistentData().putBoolean(ATTENDED,true);
                    patient.sendSystemMessage(Component.literal("The assigned clinician reached you. Reopen Safety to review optional on-scene care, or Travel to board. Medical care shares the hospital daily limit."));
                }else if(RoadFurnitureServer.mayCross(level,body.position(),patient.position())){
                    body.setNoAi(false);body.getNavigation().moveTo(patient,0.8);
                }else body.getNavigation().stop();
            }
        }
        city.changed();SocietyServices.changed(level.getServer());return true;
    }
    /** Terminal cancellation/arrival releases the existing worker without creating a replacement body. */
    public static void releaseDispatchCrew(MinecraftServer server,TransportState.Trip ticket,boolean arrived){
        if(ticket==null||ticket.clinician()==null)return;
        var transit=TransportService.state(server);var current=transit==null?null:transit.trip(ticket.id());
        var city=CityLifeService.state(server);
        if(city==null||current==null||!current.terminal())return;
        var worker=city.civilian(ticket.clinician());var body=crewBody(server.overworld(),ticket);
        if(worker==null||body!=null&&body.isPassenger())return;
        if(body!=null&&assignedCrew(ticket,body)){
            body.getPersistentData().remove(CREW_TRIP);body.getPersistentData().remove(ATTENDED);
            body.setNoAi(false);body.getNavigation().stop();
            worker.position=new CityLifeState.Position(body.getBlockX(),body.getBlockY(),body.getBlockZ());
            worker.health=Math.clamp((int)Math.ceil(body.getHealth()),0,20);
        }
        if(arrived){
            worker.location=ticket.destination();worker.destination="";
        }else if(worker.position!=null){
            var point=new Vec3(worker.position.x()+.5,worker.position.y(),worker.position.z()+.5);
            var near=CityLifeService.nearestTransitEntrance(server.overworld(),point);
            if(near!=null)worker.location=near.id();
        }
        worker.lastRoutineSlot=-1;
        city.changed();SocietyServices.changed(server);
    }

    public static Pending pending(ServerPlayer patient){
        CountryServer.requireThread(patient.server);
        var request=requests(patient.server).get(patient.getUUID());
        return request==null||request.patient()!=patient?null:new Pending(request.id(),request.quote().facility(),request.start(),request.start()+TIMEOUT);
    }
    public static CityLifeState.Outcome request(ServerPlayer patient,Quote expected){
        CountryServer.requireThread(patient.server);
        var current=quote(patient);
        if(current==null||!current.equals(expected))return CityLifeService.fail("No matching available on-duty local medic. No payment taken.");
        long now=patient.server.overworld().getGameTime();
        if(now<0||now>Long.MAX_VALUE-TIMEOUT)return CityLifeService.fail("Local medical clock unavailable.");
        UUID id=UUID.randomUUID();
        requests(patient.server).put(patient.getUUID(),new Request(id,patient,current,now,patient.blockPosition()));
        return CityLifeService.ok("Local medic requested. Remain near the clinic; 40 gold is charged only when actual treatment is performed.",id.toString());
    }
    public static CityLifeState.Outcome cancel(ServerPlayer patient,UUID expected){
        CountryServer.requireThread(patient.server);
        var current=requests(patient.server).get(patient.getUUID());
        if(current==null||current.patient()!=patient||!current.id().equals(expected))return CityLifeService.fail("Medical request is no longer active.");
        release(patient.server,current);
        return CityLifeService.ok("Local medical request cancelled. No treatment or payment.",current.id().toString());
    }
    private static void release(MinecraftServer server,Request r){
        var active=ACTIVE.get(server);
        if(active==null||!active.remove(r.patient().getUUID(),r))return;
        var medic=CityLifeService.transitBody(server.overworld(),r.quote().medic());
        if(medic!=null&&!medic.isPassenger())medic.getNavigation().stop();
    }
    private static void finish(Request r,String message){
        release(r.patient().server,r);
        if(!r.patient().isRemoved())r.patient().sendSystemMessage(Component.literal("Medical SOS · "+message));
    }
    /** A real incident always wins; ordinary routine scheduling pauses only this on-duty worker. */
    static boolean reserved(MinecraftServer server,CityLifeState state,CityLifeState.Civilian worker){
        var active=ACTIVE.get(server);
        // Only medical staff (or an existing crew-tagged body whose job
        // changed during dispatch) need the reservation lookup.
        boolean clinician=worker.job()==CityLifeState.Job.DOCTOR||worker.job()==CityLifeState.Job.NURSE;
        if(!clinician){
            var existing=CityLifeService.transitBody(server.overworld(),worker.id());
            clinician=existing!=null&&existing.getPersistentData().hasUUID(CREW_TRIP);
        }
        if(clinician){
            var transit=TransportService.state(server);
            if(transit!=null&&transit.activeMedicalCrew(worker.id())!=null)return true;
        }
        if(active==null||active.isEmpty()||worker.trip()!=null)return false;
        for(var r:active.values()){
            if(!r.quote().medic().equals(worker.id()))continue;
            if(!medicAvailable(state,worker,r.quote().facility()))return false;
            var b=CityLifeService.transitBody(server.overworld(),worker.id());
            if(b==null||!b.isAlive()||b.isPassenger())return false;
            worker.position=new CityLifeState.Position(b.getBlockX(),b.getBlockY(),b.getBlockZ());
            worker.health=Math.clamp((int)Math.ceil(b.getHealth()),1,20);
            return true;
        }
        return false;
    }
    public static void tick(ServerPlayer patient){
        if(patient.tickCount%10!=0)return;
        var active=ACTIVE.get(patient.server);if(active==null)return;
        var r=active.get(patient.getUUID());if(r==null||r.patient()!=patient)return;
        var state=CityLifeService.state(patient.server);
        long now=patient.server.overworld().getGameTime();
        if(state==null||!readyPatient(patient,state)||now<r.start()||now-r.start()>=TIMEOUT
                ||patient.blockPosition().distSqr(r.anchor())>RANGE*RANGE){
            finish(r,"Request ended before treatment; no fee charged.");return;
        }
        var f=InfrastructureServer.facility(patient.serverLevel(),r.quote().facility()).orElse(null);
        var p=state.property(r.quote().facility());
        var medic=body(patient,state,r.quote());
        if(p==null||p.version()!=r.quote().propertyVersion()||!validFacility(patient,state,f)||medic==null){
            finish(r,"The assigned medic or treatment site is unavailable. No fee charged.");return;
        }
        if(medic.distanceToSqr(patient)<=9&&medic.hasLineOfSight(patient)){
            // Use the same native hospital treatment, daily limit and public account settlement.
            var result=CityLifeService.medicalCare(patient,r.quote().facility());
            finish(r,result.message());return;
        }
        if(!RoadFurnitureServer.mayCross(patient.serverLevel(),medic.position(),patient.position())){
            medic.getNavigation().stop();return;
        }
        medic.setNoAi(false);medic.getNavigation().moveTo(patient,0.8);
    }
    static void logout(ServerPlayer patient){
        var map=ACTIVE.get(patient.server);if(map==null)return;
        var r=map.get(patient.getUUID());if(r!=null&&r.patient()==patient)release(patient.server,r);
    }
    static void stopped(MinecraftServer server){ACTIVE.remove(server);}
}
