package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityDisasterService;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityMedicalResponse;
import com.huntersandgates.monster.HunterRescueRequests;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.WorldCurrencyLabels;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import net.neoforged.fml.ModList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Does not dispatch fabricated responders, publish arbitrary incidents, move vehicles or grant credentials. */
final class PhoneSafetyService {
    private static final Map<ServerPlayer,PhoneSafety.Lease> LEASES=new WeakHashMap<>();
    private static final String VEHICLE_TAG="huntersgates_vehicle",GENERATION="huntersgates_generation";
    private static final Set<FacilityKind> CONTACTS=Set.of(FacilityKind.HOSPITAL,FacilityKind.CLINIC,FacilityKind.POLICE,
            FacilityKind.FIRE_STATION,FacilityKind.ASSOCIATION,FacilityKind.CONTAINMENT);
    private PhoneSafetyService(){}
    static void invalidate(ServerPlayer player){LEASES.remove(player);}
    private static SocietyServicesState state(ServerPlayer player){
        var level=player.server.overworld();
        var plan=InfrastructureServer.planFor(level).orElse(null);
        if(!ModernWorldServer.enabled(level)||plan==null)return null;
        var services=SocietyServices.state(player.server);
        return SocietyServices.currentPhoneViewer(player,services)&&plan.fingerprint().equals(services.cityLife().infrastructureFingerprint())?services:null;
    }
    static PhoneSafety.View open(ServerPlayer player){
        CountryServer.requireThread(player.server);invalidate(player);
        return snapshot(player,true,"Native contacts and authorized vehicles. Locations are snapshots, not live tracking or a promise of rescue.");
    }
    /** Standalone controller never exposes other vehicles, contacts or unrelated services. */
    static PhoneSafety.View openKey(ServerPlayer player,UUID registration){
        CountryServer.requireThread(player.server);invalidate(player);
        if(com.huntersandgates.release.Alpha1Profile.reducedRuntime())
            return PhoneSafety.unavailable("Vehicle controls are unavailable in Alpha 1.");
        var services=state(player);
        if(services==null)return PhoneSafety.unavailable("Native vehicle registry unavailable.");
        var v=services.transport().vehicle(registration);
        if(v==null)return PhoneSafety.unavailable("Vehicle no longer registered.");
        var row=vehicleEvidence(player,v);
        if(row==null)return PhoneSafety.unavailable("Vehicle tracking requires current personal ownership or rental.");
        UUID token=null;
        if(row.row().action()!=PhoneSafety.Action.NONE){
            token=UUID.randomUUID();
            LEASES.put(player,new PhoneSafety.Lease(player.getUUID(),token,player.server.overworld().getGameTime(),List.of(row)));
        }
        return new PhoneSafety.View(true,List.of(row.row()),token,"Vehicle key controller · current native registration only.");
    }
    private static boolean heldKeyFor(ServerPlayer player,PhoneSafety.Evidence expected){
        if(expected==null||expected.row().kind()!=PhoneSafety.Kind.VEHICLE
                ||expected.row().action()!=PhoneSafety.Action.LOCK&&expected.row().action()!=PhoneSafety.Action.UNLOCK)return false;
        UUID id=UUID.fromString(expected.target());
        return id.equals(PhoneCredentialService.verifiedVehicleKey(player,player.getMainHandItem()))
                ||id.equals(PhoneCredentialService.verifiedVehicleKey(player,player.getOffhandItem()));
    }
    private static PhoneSafety.View snapshot(ServerPlayer player,boolean authorize,String message){
        var services=state(player);
        if(services==null)return PhoneSafety.unavailable("Modern emergency and vehicle records unavailable.");
        var evidence=new ArrayList<PhoneSafety.Evidence>();
        var hunter=hunterEvidence(player,authorize);
        if(hunter!=null)evidence.add(hunter);
        var medical=medicalEvidence(player,authorize);
        if(medical!=null)evidence.add(medical);
        if(authorize && !com.huntersandgates.release.Alpha1Profile.reducedRuntime()){
            var treatment=sceneEvidence(player);
            if(treatment!=null)evidence.add(treatment);
            var assist=stretcherEvidence(player);
            if(assist!=null)evidence.add(assist);
            var ambulance=ambulanceEvidence(player);
            if(ambulance!=null)evidence.add(ambulance);
            var dispatch=dispatchEvidence(player);
            if(dispatch!=null)evidence.add(dispatch);
        }
        var fire=fireEvidence(player,services);
        if(fire!=null)evidence.add(fire);
        var level=player.server.overworld();
        var plan=InfrastructureServer.planFor(level).orElseThrow();
        // One closest completed public institution per kind. Never claim staff or a responder is available.
        for(var kind:CONTACTS.stream().sorted().toList()){
            var facility=plan.facilities().stream().filter(f->f.kind()==kind&&InfrastructureServer.isReady(level,f.id()))
                    .filter(f->{var p=services.cityLife().property(f.id());return p!=null&&p.owner().kind()==CityLifeState.OwnerKind.PUBLIC;})
                    .min(Comparator.comparingDouble((com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility f)->
                            Math.hypot(f.entrance().getX()-player.getX(),f.entrance().getZ()-player.getZ())).thenComparing(f->f.id())).orElse(null);
            if(facility==null)continue;
            var pos=facility.entrance();
            evidence.add(evidence(facility.id(),"public-facility",PhoneSafety.Kind.EMERGENCY_CONTACT,kind.label(),
                    facility.address()+" · Overworld X "+pos.getX()+" Z "+pos.getZ()+" · visit the native service terminal.",PhoneSafety.Action.NONE));
        }
        var countries=CountryServer.data(player.server);
        if(countries.healthy()&&player.level().dimension().equals(Level.OVERWORLD)){
            var geography=countries.state();
            int country=geography.countryAt(player.getX(),player.getZ());
            if(country>=0){
                int city=geography.closestCity(country,player.getX(),player.getZ());
                // Same local public incident summary already available in the city terminal; no victims or hidden coordinates.
                services.cityLife().incidents().stream().filter(i->i.country()==country&&i.city()==city
                        &&i.status()!=CityLifeState.IncidentStatus.CLOSED)
                        .sorted(Comparator.comparing(CityLifeState.Incident::id)).limit(8).forEach(i->
                            evidence.add(evidence(i.id().toString(),"local-incident",PhoneSafety.Kind.INCIDENT,
                                    i.kind().name().replace('_',' '),"Native response: "+i.status()+" · affected residents: "+i.affected().size(),
                                    PhoneSafety.Action.NONE)));
            }
        }
        // At most four expensive native route quotes per phone open. Recovery remains a local,
        // funded roadside service, not an arbitrary remote recall or offscreen teleport.
        if(player.level().dimension().equals(Level.OVERWORLD)&&ModList.get().isLoaded("automobility")){
            for(var v:VehicleRecoveryService.recoveries(player).stream().filter(v->tracks(player,v)).limit(4).toList()){
                var status=VehicleRecoveryService.status(player,v.id());
                String destination=plan.facility(status.destination()).map(f->f.address()).orElse("Registered garage");
                evidence.add(evidence(v.id().toString(),"recovery-status",PhoneSafety.Kind.RECOVERY,
                        "Recovery · "+v.model(),status.message()+" · "+destination+" · "+status.elapsed()+"/"+status.duration()+" game seconds",PhoneSafety.Action.NONE));
            }
            if(authorize)for(var v:VehicleRecoveryService.nearby(player).stream().filter(v->tracks(player,v)).limit(2).toList()){
                for(var destination:VehicleRecoveryService.destinations(player,v.id()).stream().limit(2).toList()){
                    var recovery=recoveryEvidence(player,v,destination.id());
                    if(recovery!=null)evidence.add(recovery);
                }
            }
        }
        // Commissioned native terminals already implement property guest/key management, dealership
        // purchases and professional services. Open only a currently accessible real terminal.
        if(authorize&&player.level().dimension().equals(Level.OVERWORLD)){
            plan.facilities().stream().filter(f->nearTerminal(player,services,f.id()))
                    .sorted(Comparator.comparingDouble((com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility f)->
                            player.distanceToSqr(Vec3.atCenterOf(f.terminal()))).thenComparing(f->f.id()))
                    .limit(4).map(f->terminalEvidence(player,services,f.id()))
                    .filter(java.util.Objects::nonNull).forEach(evidence::add);
        }
        // Keep named property permissions on the same one-use Safety lease.
        if(authorize)evidence.addAll(PhonePropertyAccess.offers(player,services.cityLife()));
        var vehicles=new ArrayList<PhoneSafety.Evidence>();
        for(var v:services.transport().vehicles()){
            var e=vehicleEvidence(player,v);
            if(e!=null)vehicles.add(e);
        }
        vehicles.sort(Comparator.comparing(PhoneSafety.Evidence::target));
        for(var e:vehicles)if(evidence.size()<PhoneSafety.MAX_ROWS)evidence.add(e);
        var visible=List.copyOf(evidence.subList(0,Math.min(evidence.size(),PhoneSafety.MAX_ROWS)));
        UUID token=null;
        if(authorize&&visible.stream().anyMatch(e->e.row().action()!=PhoneSafety.Action.NONE)){
            token=UUID.randomUUID();
            LEASES.put(player,new PhoneSafety.Lease(player.getUUID(),token,level.getGameTime(),visible));
        }
        return new PhoneSafety.View(true,visible.stream().map(PhoneSafety.Evidence::row).toList(),token,
                PhoneInbox.clean(message,PhoneSafety.MAX_DETAIL));
    }
    private static PhoneSafety.Evidence evidence(String target,String identity,PhoneSafety.Kind kind,String title,String detail,PhoneSafety.Action action){
        return new PhoneSafety.Evidence(target,identity,new PhoneSafety.Row(kind,PhoneInbox.clean(title,PhoneSafety.MAX_TITLE),
                PhoneInbox.clean(detail,PhoneSafety.MAX_DETAIL),action));
    }
    /** A conservative short visual ray. Stop at the first non-air block and never request an unloaded chunk. */
    private static BlockPos witnessedFire(ServerPlayer player){
        if(!player.level().dimension().equals(Level.OVERWORLD))return null;
        var level=player.serverLevel();var eye=player.getEyePosition();var look=player.getLookAngle();
        BlockPos previous=null;
        for(int i=0;i<=32;i++){
            var pos=BlockPos.containing(eye.add(look.scale(i*.25)));
            if(pos.equals(previous))continue;previous=pos;
            if(!level.hasChunkAt(pos))return null;
            var block=level.getBlockState(pos);
            if(block.is(Blocks.FIRE))return pos;
            if(!block.isAir())return null;
        }
        return null;
    }
    private static PhoneSafety.Evidence fireEvidence(ServerPlayer player,SocietyServicesState services){
        if(com.huntersandgates.release.Alpha1Profile.reducedRuntime())return null;
        var pos=witnessedFire(player);
        if(pos==null)return null;
        var level=player.serverLevel();
        if(!level.hasChunkAt(pos.below())||level.getBlockState(pos.below()).is(Blocks.NETHERRACK)
                ||level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK))return null;
        var plan=InfrastructureServer.planFor(level).orElse(null);
        var facility=plan==null?null:plan.at(pos.getX(),pos.getY(),pos.getZ()).orElse(null);
        if(facility==null||!InfrastructureServer.isReady(level,facility.id()))return null;
        var property=services.cityLife().property(facility.id());
        if(property==null||property.owner().kind()==CityLifeState.OwnerKind.PLAYER||property.renter()!=null)return null;
        return evidence(Long.toString(pos.asLong()),facility.id()+":"+property.version(),PhoneSafety.Kind.FIRE_REPORT,
                "Report witnessed fire",facility.address()+" · actual visible fire within 8 blocks. Submit to the existing incident service.",
                PhoneSafety.Action.REPORT_FIRE);
    }
    private static Entity loadedBody(ServerPlayer player,TransportState.Vehicle vehicle){
        var level=player.server.overworld();
        if(vehicle.status()!=TransportState.VehicleStatus.PARKED&&vehicle.status()!=TransportState.VehicleStatus.RENTED)return null;
        var body=level.getEntity(vehicle.entityId());
        if(body==null||body.isRemoved()||!level.hasChunkAt(body.blockPosition()))return null;
        var tag=body.getPersistentData();
        if(!tag.hasUUID(VEHICLE_TAG)||!vehicle.id().equals(tag.getUUID(VEHICLE_TAG)))return null;
        String type=BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString();
        if(!(type.startsWith("automobility:")||type.startsWith("simpleplanes:")&&type.equals(vehicle.model())))return null;
        // Same generation check used by the native aircraft and road owners. Do not trust a stale entity UUID alone.
        try{
            long generation=TagParser.parseTag(vehicle.nativeData()).getCompound("NeoForgeData").getLong(GENERATION);
            if(generation<1||tag.getLong(GENERATION)!=generation)return null;
        }catch(Exception invalid){return null;}
        return body;
    }
    private static PhoneSafety.Evidence vehicleEvidence(ServerPlayer player,TransportState.Vehicle v){
        UUID id=player.getUUID();long day=CityLifeService.cycle(player.server);
        boolean personal=v.owner().kind()==TransportState.ActorKind.PLAYER;
        if(!PhoneSafety.explicitVehicleTracking(id,v.owner().id(),personal,v.renter(),v.rentalUntil(),day))return null;
        boolean own=personal&&id.equals(v.owner().id());
        boolean rented=v.renter()!=null&&day<=v.rentalUntil();
        boolean stored=v.status()==TransportState.VehicleStatus.STORED;
        var body=loadedBody(player,v);
        boolean stationary=body!=null&&v.status()==TransportState.VehicleStatus.PARKED&&body.getPassengers().isEmpty()
                &&body.getDeltaMovement().lengthSqr()<0.0004&&body.onGround();
        boolean manageable=PhoneSafety.mayChangeLock(own,v.trip()==null,rented,stored,stationary);
        var action=manageable?(v.locked()?PhoneSafety.Action.UNLOCK:PhoneSafety.Action.LOCK):PhoneSafety.Action.NONE;
        String location="Location unverified; registered storage site is not a live position.";
        var facility=InfrastructureServer.facility(player.server.overworld(),v.garage()).orElse(null);
        if(stored&&facility!=null&&InfrastructureServer.isReady(player.server.overworld(),v.garage())){
            var pos=facility.entrance();location="Stored at "+facility.address()+" · X "+pos.getX()+" Z "+pos.getZ();
        }else if(body!=null)location="Verified loaded body · X "+body.getBlockX()+" Y "+body.getBlockY()+" Z "+body.getBlockZ();
        String identity=v.owner()+":"+v.entityId()+":"+v.garage()+":"+v.status()+":"+v.locked()+":"+v.renter()+":"+v.rentalUntil()
                +":"+v.keys().stream().sorted().toList();
        return evidence(v.id().toString(),identity,PhoneSafety.Kind.VEHICLE,v.model(),
                (own?"Owner":"Current renter")+" · "+v.status()+" · "+(v.locked()?"Locked":"Unlocked")+" · "+location,action);
    }
    private static PhoneSafety.Evidence hunterEvidence(ServerPlayer player,boolean allowNew){
        var pending=HunterRescueRequests.pending(player);
        if(pending!=null)return evidence(pending.id().toString(),"hunter:"+pending.started(),PhoneSafety.Kind.HUNTER_SOS,
                "Hunter emergency request",pending.acknowledged()?"Native response reviewed. Assigned Hunters: "+pending.assigned()
                        +". Arrival is not guaranteed. Reopen to refresh.":"Witnessed danger reported. Awaiting the native response manager; no guaranteed arrival.",
                PhoneSafety.Action.CANCEL_HUNTER);
        if(!allowNew)return null;
        return hunterOffer(HunterRescueRequests.quote(player));
    }
    private static PhoneSafety.Evidence hunterOffer(HunterRescueRequests.Quote q){
        return q==null?null:evidence(q.incident().toString(),q.threat()+":"+q.episode(),PhoneSafety.Kind.HUNTER_SOS,
                "Request Hunter assistance","Report the actual escaped monster targeting you to the native response. Available lawful teams only; no guaranteed rescue.",
                PhoneSafety.Action.REQUEST_HUNTER);
    }
    private static PhoneSafety.Evidence medicalEvidence(ServerPlayer player,boolean allowNew){
        var pending=CityMedicalResponse.pending(player);
        if(pending!=null)return evidence(pending.id().toString(),"medical:"+pending.started(),PhoneSafety.Kind.MEDICAL,
                "Local medical assistance","An on-duty medic is assigned. Stay near the clinic; treatment is not guaranteed. No charge before care.",
                PhoneSafety.Action.CANCEL_MEDIC);
        if(!allowNew)return null;
        var quote=CityMedicalResponse.quote(player);
        return quote==null?null:evidence(quote.facility(),quote.medic()+":"+quote.propertyVersion()+":"+quote.fare(),
                PhoneSafety.Kind.MEDICAL,"Request local medic","At "+quote.address()+" · "+quote.fare()+WorldCurrencyLabels.forCurrency(" Credits only on treatment. Stay near clinic; medic must reach you.",WorldCredits.displaysCredits(player)),
                PhoneSafety.Action.REQUEST_MEDIC);
    }
    private static PhoneSafety.Evidence ambulanceEvidence(ServerPlayer player){
        var quote=CityMedicalResponse.ambulanceQuote(player);
        if(quote==null)return null;
        var route=quote.route();
        return evidence(route.id(),route.verification()+":"+route.fare()+":"+route.duration()+":"+quote.originVersion()+":"
                        +quote.hospitalVersion()+":"+quote.clinician(),PhoneSafety.Kind.AMBULANCE,
                "Medical ambulance · "+quote.hospitalAddress(),
                "From "+quote.originAddress()+" to "+quote.hospitalAddress()+" · "+route.fare()+WorldCurrencyLabels.forCurrency(" Credits fare, ",WorldCredits.displaysCredits(player))+CityMedicalResponse.FARE
                        +WorldCurrencyLabels.forCurrency(" Credits treatment separately. ",WorldCredits.displaysCredits(player))+route.distance()+" blocks; board in Travel. No guaranteed care or arrival.",
                PhoneSafety.Action.REQUEST_AMBULANCE);
    }
    private static PhoneSafety.Evidence sceneEvidence(ServerPlayer player){
        var q=CityMedicalResponse.sceneQuote(player);
        return q==null?null:evidence(q.ticket().toString(),q.clinician()+":"+q.hospital()+":"+q.propertyVersion()+":"+q.societyCycle()+":"+q.fare(),
                PhoneSafety.Kind.AMBULANCE,"Receive on-scene care",WorldCurrencyLabels.forCurrency("40 native Credits · restores up to eight health. Shares the hospital's once-per-society-day treatment limit. Your existing ride remains paid.",WorldCredits.displaysCredits(player)),
                PhoneSafety.Action.TREAT_ON_SCENE);
    }
    private static PhoneSafety.Evidence stretcherEvidence(ServerPlayer player){
        var q=CityMedicalResponse.stretcherQuote(player);
        return q==null?null:evidence(q.ticket().toString(),q.clinician()+":"+q.start().asLong()+":"+q.staging().asLong()+":"+q.routeProof(),
                PhoneSafety.Kind.AMBULANCE,"Clinician-assisted boarding",
                "Use a temporary wheeled stretcher to roll to the boarding lane with your assigned clinician. Short clear ground only; no additional fee. Dismount to stop.",
                PhoneSafety.Action.ASSIST_BOARDING);
    }
    private static PhoneSafety.Evidence dispatchEvidence(ServerPlayer player){
        var q=CityMedicalResponse.dispatchQuote(player);
        if(q==null)return null;
        var ride=q.ride();var out=q.outbound();var back=ride.route();
        return evidence(out.id(),out.verification()+":"+back.id()+":"+back.verification()+":"+out.fare()+":"+back.fare()
                        +":"+ride.originVersion()+":"+ride.hospitalVersion()+":"+ride.clinician(),PhoneSafety.Kind.AMBULANCE,
                "Dispatch ambulance to your pickup",
                "Wait at "+ride.originAddress()+". Actual clinician comes from "+ride.hospitalAddress()+". "+q.fare()
                        +WorldCurrencyLabels.forCurrency(" Credits round-trip; unused fare refundable. Physical assessment required; 40 Credits treatment separate.",WorldCredits.displaysCredits(player)),
                PhoneSafety.Action.DISPATCH_AMBULANCE);
    }
    private static boolean nearTerminal(ServerPlayer player,SocietyServicesState services,String id){
        if(!player.level().dimension().equals(Level.OVERWORLD))return false;
        var level=player.serverLevel();
        var facility=InfrastructureServer.facility(level,id).orElse(null);
        if(facility==null||!InfrastructureServer.isReady(level,id)||!level.hasChunkAt(facility.terminal())
                ||!level.getBlockState(facility.terminal()).is(Blocks.LECTERN)
                ||player.blockPosition().distSqr(facility.terminal())>24*24)return false;
        var property=services.cityLife().property(id);
        return property!=null&&property.mayEnter(player.getUUID(),CityLifeService.cycle(player.server));
    }
    private static PhoneSafety.Evidence terminalEvidence(ServerPlayer player,SocietyServicesState services,String id){
        if(!nearTerminal(player,services,id))return null;
        var f=InfrastructureServer.facility(player.serverLevel(),id).orElseThrow();
        var p=services.cityLife().property(id);
        return evidence(id,"terminal:"+p.version(),PhoneSafety.Kind.TERMINAL,
                "Local terminal · "+f.kind().label(),f.address()+" · Open the original native facility controls. Purchases and access still follow native rules.",
                PhoneSafety.Action.OPEN_TERMINAL);
    }
    private static boolean tracks(ServerPlayer player,TransportState.Vehicle vehicle){
        return PhoneSafety.explicitVehicleTracking(player.getUUID(),vehicle.owner().id(),
                vehicle.owner().kind()==TransportState.ActorKind.PLAYER,vehicle.renter(),vehicle.rentalUntil(),CityLifeService.cycle(player.server));
    }
    private static PhoneSafety.Evidence recoveryEvidence(ServerPlayer player,TransportState.Vehicle vehicle,String destination){
        if(!ModList.get().isLoaded("automobility")||!player.level().dimension().equals(Level.OVERWORLD)
                ||!tracks(player,vehicle))return null;
        var q=VehicleRecoveryService.quote(player,vehicle.id(),destination);
        var facility=InfrastructureServer.facility(player.serverLevel(),destination).orElse(null);
        if(!q.available()||facility==null||q.fare()<1||q.seconds()<1||q.generation()<1||q.routeFingerprint().isBlank())return null;
        String identity=vehicle.owner()+":"+vehicle.renter()+":"+vehicle.rentalUntil()+":"+vehicle.entityId()
                +":"+vehicle.status()+":"+q.generation()+":"+q.routeFingerprint()+":"+q.fare()+":"+q.seconds();
        return evidence(vehicle.id()+"|"+destination,identity,PhoneSafety.Kind.RECOVERY,"Recover · "+vehicle.model(),
                "To "+facility.address()+" · "+q.fare()+WorldCurrencyLabels.forCurrency(" Credits · ",WorldCredits.displaysCredits(player))+q.seconds()+" game seconds estimate. Vehicle and cargo stay together; collect at garage.",
                PhoneSafety.Action.RECOVER);
    }
    static PhoneNetwork.SafetyReply act(ServerPlayer player,PhoneNetwork.SafetyRequest request){
        CountryServer.requireThread(player.server);
        if (com.huntersandgates.release.Alpha1Profile.reducedRuntime() && switch (request.action()) {
            case REQUEST_AMBULANCE, DISPATCH_AMBULANCE, TREAT_ON_SCENE, ASSIST_BOARDING, RECOVER, LOCK, UNLOCK, REPORT_FIRE -> true;
            default -> false;
        }) {
            invalidate(player);
            return new PhoneNetwork.SafetyReply(request.token(), PhoneSafety.unavailable(
                    "This service is unavailable in Alpha 1. Visit an available settlement service on foot."));
        }
        var lease=LEASES.get(player);
        if(lease==null||!lease.token().equals(request.token()))
            return new PhoneNetwork.SafetyReply(request.token(),PhoneSafety.unavailable("Safety quote expired or already used. Reopen the phone."));
        invalidate(player);
        var expected=request.index()>=0&&request.index()<lease.evidence().size()?lease.evidence().get(request.index()):null;
        boolean phone=SmartphoneItem.ownedBy(player.getMainHandItem(),player)||SmartphoneItem.ownedBy(player.getOffhandItem(),player);
        if(!player.isAlive()||player.isSpectator()||player.isRemoved()||!phone&&!heldKeyFor(player,expected))
            return new PhoneNetwork.SafetyReply(request.token(),PhoneSafety.unavailable("Hold your own phone or current matching vehicle key."));
        var services=state(player);
        if(services==null)return new PhoneNetwork.SafetyReply(request.token(),PhoneSafety.unavailable("Native safety records unavailable."));
        PhoneSafety.Evidence current=null;
        if(expected!=null){
            if(expected.row().kind()==PhoneSafety.Kind.HUNTER_SOS)current=hunterEvidence(player,true);
            else if(expected.row().kind()==PhoneSafety.Kind.MEDICAL)current=medicalEvidence(player,true);
            else if(expected.row().kind()==PhoneSafety.Kind.AMBULANCE&&phone)current=switch(request.action()){
                case DISPATCH_AMBULANCE->dispatchEvidence(player);
                case TREAT_ON_SCENE->sceneEvidence(player);
                case ASSIST_BOARDING->stretcherEvidence(player);
                case REQUEST_AMBULANCE->ambulanceEvidence(player);
                default->null;
            };
            else if(expected.row().kind()==PhoneSafety.Kind.FIRE_REPORT)current=fireEvidence(player,services);
            else if(expected.row().kind()==PhoneSafety.Kind.VEHICLE){
                var v=services.transport().vehicle(UUID.fromString(expected.target()));
                if(v!=null)current=vehicleEvidence(player,v);
            }else if(expected.row().kind()==PhoneSafety.Kind.PROPERTY_ACCESS&&phone){
                current=PhonePropertyAccess.quote(player,services.cityLife(),expected.target(),request.action());
            }else if(expected.row().kind()==PhoneSafety.Kind.TERMINAL){
                current=terminalEvidence(player,services,expected.target());
            }else if(expected.row().kind()==PhoneSafety.Kind.RECOVERY&&request.action()==PhoneSafety.Action.RECOVER){
                int separator=expected.target().indexOf('|');
                if(separator>0){
                    var v=services.transport().vehicle(UUID.fromString(expected.target().substring(0,separator)));
                    if(v!=null)current=recoveryEvidence(player,v,expected.target().substring(separator+1));
                }
            }
        }
        String message;
        if(!lease.permits(player.getUUID(),request.token(),player.server.overworld().getGameTime(),request.index(),request.action(),current))
            message="Safety observation or authorization changed. Reopen the phone.";
        else if(request.action()==PhoneSafety.Action.REQUEST_HUNTER){
            var quote=HunterRescueRequests.quote(player);
            message=quote!=null&&expected.equals(hunterOffer(quote))&&HunterRescueRequests.request(player,quote)
                    ?"Witnessed danger reported to the native response. Reopen for actual assignment status."
                    :"The reported threat is no longer eligible; no dispatch was fabricated.";
        }else if(request.action()==PhoneSafety.Action.CANCEL_HUNTER){
            message=HunterRescueRequests.cancel(player,UUID.fromString(expected.target()))
                    ?"Your priority request is cancelled. The native public incident remains active."
                    :"The personal request is no longer active.";
        }
        else if(request.action()==PhoneSafety.Action.ASSIST_BOARDING){
            var quote=CityMedicalResponse.stretcherQuote(player);
            if(quote==null||!expected.equals(stretcherEvidence(player)))message="The actual patient, clinician or loading corridor changed.";
            else message=CityMedicalResponse.assistBoarding(player,quote).message();
            PhoneTravelService.invalidate(player);
        }
        else if(request.action()==PhoneSafety.Action.TREAT_ON_SCENE){
            var quote=CityMedicalResponse.sceneQuote(player);
            if(quote==null||!expected.equals(sceneEvidence(player)))message="Medical contact or treatment quote changed. No charge.";
            else message=CityMedicalResponse.sceneCare(player,quote).message();
            PhoneBankSessions.invalidate(player);PhoneTravelService.invalidate(player);
            return new PhoneNetwork.SafetyReply(request.token(),snapshot(player,false,message),
                    PhoneBankService.refreshed(player,services,"Reopen the phone to refresh the native wallet."));
        }
        else if(request.action()==PhoneSafety.Action.DISPATCH_AMBULANCE){
            var quote=CityMedicalResponse.dispatchQuote(player);
            if(quote==null||!expected.equals(dispatchEvidence(player)))message="Dispatch road, fare or staffing changed. No fare taken.";
            else message=TransportService.requestMedicalDispatch(player,quote).message();
            PhoneBankSessions.invalidate(player);PhoneTravelService.invalidate(player);
            return new PhoneNetwork.SafetyReply(request.token(),snapshot(player,false,message),
                    PhoneBankService.refreshed(player,services,"Reopen the phone for a new banking quote."));
        }
        else if(request.action()==PhoneSafety.Action.REQUEST_AMBULANCE){
            var quote=CityMedicalResponse.ambulanceQuote(player);
            if(quote==null||!expected.equals(ambulanceEvidence(player)))message="Medical route or eligibility changed; no fare taken.";
            else message=TransportService.requestMedicalTransport(player,quote).message();
            PhoneBankSessions.invalidate(player);PhoneTravelService.invalidate(player);
            return new PhoneNetwork.SafetyReply(request.token(),snapshot(player,false,message),
                    PhoneBankService.refreshed(player,services,"Reopen the phone for a new banking quote."));
        }
        else if(request.action()==PhoneSafety.Action.REQUEST_MEDIC){
            var quote=CityMedicalResponse.quote(player);
            if(quote==null||!expected.equals(medicalEvidence(player,true)))message="Medical availability changed; no payment taken.";
            else message=CityMedicalResponse.request(player,quote).message();
        }else if(request.action()==PhoneSafety.Action.CANCEL_MEDIC){
            message=CityMedicalResponse.cancel(player,UUID.fromString(expected.target())).message();
        }
        else if(request.action().propertyGuest()){
            message=PhonePropertyAccess.execute(player,services.cityLife(),expected);
            PhoneCredentialService.invalidate(player);PhoneEstateService.invalidate(player);
        }
        else if(request.action()==PhoneSafety.Action.OPEN_TERMINAL){
            // Native network rechecks its own facility and range; no crafted terminal requests.
            CityTerminalNetwork.open(player,expected.target());
            message="Opened the native facility terminal.";
        }
        else if(request.action()==PhoneSafety.Action.REPORT_FIRE){
            var pos=BlockPos.of(Long.parseLong(expected.target()));
            CityDisasterService.observedFire(player.serverLevel(),pos);
            boolean recorded=services.cityLife().incidents().stream().anyMatch(i->i.kind()==CityLifeState.IncidentKind.FIRE
                    &&!i.nativeResolved()&&i.status()!=CityLifeState.IncidentStatus.CLOSED
                    &&Math.abs(i.position().x()-pos.getX())<=4&&Math.abs(i.position().y()-pos.getY())<=2
                    &&Math.abs(i.position().z()-pos.getZ())<=4);
            message=recorded?"Native fire incident recorded or already active. Response depends on actual staffing and access."
                    :"Native incident service did not accept this observation.";
        }else if(request.action()==PhoneSafety.Action.RECOVER){
            int separator=expected.target().indexOf('|');
            UUID vehicle=UUID.fromString(expected.target().substring(0,separator));
            String destination=expected.target().substring(separator+1);
            // Requote immediately and check the complete displayed proof before the native atomic pickup.
            var q=VehicleRecoveryService.quote(player,vehicle,destination);
            var live=services.transport().vehicle(vehicle);
            var fresh=live==null?null:recoveryEvidence(player,live,destination);
            if(!q.available()||!expected.equals(fresh))message="Recovery route or price changed. Reopen to review.";
            else message=VehicleRecoveryService.request(player,vehicle,destination,q.fare()).message();
            PhoneBankSessions.invalidate(player);
            return new PhoneNetwork.SafetyReply(request.token(),snapshot(player,false,message),
                    PhoneBankService.refreshed(player,services,"Reopen your phone for a new banking quote."));
        }else{
            message=TransportService.vehicleKeys(player,UUID.fromString(expected.target()),request.action()==PhoneSafety.Action.LOCK,null,false).message();
        }
        if(!phone){
            var v=services.transport().vehicle(UUID.fromString(expected.target()));
            var row=v==null?null:vehicleEvidence(player,v);
            return new PhoneNetwork.SafetyReply(request.token(),row==null?PhoneSafety.unavailable(message):
                    new PhoneSafety.View(true,List.of(row.row()),null,PhoneInbox.clean(message,PhoneSafety.MAX_DETAIL)));
        }
        return new PhoneNetwork.SafetyReply(request.token(),snapshot(player,false,message));
    }
}
