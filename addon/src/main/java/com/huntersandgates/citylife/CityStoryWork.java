package com.huntersandgates.citylife;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.history.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import static com.huntersandgates.history.StoryObjectives.Type;
import static com.huntersandgates.history.StoryObjectives.Status;

/** Optional player-paid assistance, not a second city scheduler, rescue payout or completion command. */
public final class CityStoryWork {
    public record Offer(UUID source,Type type,String name,String address,Status status,boolean available,
                        boolean actionable,int fee) {}
    private record Context(HunterSocietySavedData data,WorldChronicle history,CountryState countries,
                           CivicState civic,CityLifeState city,long cycle) {}
    private CityStoryWork(){}

    private static Context context(ServerPlayer player){
        var server=player.getServer();
        if(server==null||!server.isSameThread()||!ModList.get().isLoaded("hunter_society")||
                !Level.OVERWORLD.equals(player.level().dimension()))return null;
        var data=SocietyServices.nativeData(server);
        var archive=((ChronicleCarrier)(Object)data).hg$getChronicleSnapshot();
        var carrier=(SocietyServicesCarrier)(Object)data;
        var countries=CountryServer.data(server);
        if(archive.status()!=ChronicleStorage.Status.CONFIGURED||carrier.hg$getQuarantinedServices()!=null||
                carrier.hg$getServices()==null||!countries.healthy()||!data.isWorldAgeInitialized()||
                countries.state().seed()!=archive.chronicle().seed()||data.getSimulationCycle()<archive.chronicle().startCycle())
            return null;
        var city=carrier.hg$getServices().cityLife();
        var plan=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(player.serverLevel()).orElse(null);
        if(plan==null||!city.infrastructureFingerprint.equals(plan.fingerprint()))return null;
        return new Context(data,archive.chronicle(),countries.state(),carrier.hg$getServices().civic(),city,data.getSimulationCycle());
    }
    private static UUID region(Context ctx,int country){
        return country<0||country>=ctx.countries().config().countryCount()?null:
                CivicChronicleSource.countryRegion(ctx.history().seed(),country);
    }
    private static boolean eligible(ServerPlayer player,Context ctx,int country){
        var region=region(ctx,country);
        var own=ctx.civic().registration(player.getUUID());
        return region!=null&&ctx.history().containsRegion(region)&&player.isAlive()&&!player.isRemoved()&&
                !player.isCreative()&&!player.isSpectator()&&!TrainingService.active(player)&&
                NativeHunterAccess.isAwakened(player)&&own!=null&&own.status()==CivicState.LicenseStatus.ACTIVE&&
                ctx.countries().citizen(player.getUUID())!=null&&
                ctx.civic().authorize(player.getUUID(),country,ctx.countries(),true,ctx.cycle()).allowed();
    }
    private static UUID incidentRoot(CityLifeState.Incident incident){
        return CityChronicleSource.rootId(incident.id(),CityChronicleSource.IncidentType.valueOf(incident.kind().name()));
    }
    private static UUID repairRoot(CityLifeState.RepairJob job){
        return CityChronicleSource.identity(job.id(),WorldChronicle.Kind.CITY_REPAIR_NEEDED);
    }
    private static boolean publicIncident(Context ctx,CityLifeState.Incident incident){
        var region=region(ctx,incident.country());
        if(region==null)return false;
        var event=ctx.history().retainedEvent(incidentRoot(incident)).orElse(null);
        return event!=null&&event.region().equals(region)&&event.origin()==WorldChronicle.Origin.COMMITTED&&
                event.visibility()==WorldChronicle.Visibility.PUBLIC&&event.subjects().isEmpty()&&event.causes().isEmpty();
    }
    private static boolean activeIncident(CityLifeState.Incident incident){
        return incident.status()!=CityLifeState.IncidentStatus.REPORTED&&incident.status()!=CityLifeState.IncidentStatus.CLOSED;
    }
    private static boolean aidOpportunity(Context ctx,CityLifeState.Incident incident){
        if(!activeIncident(incident)||incident.hospital().isEmpty())return false;
        var property=ctx.city().property(incident.hospital());
        if(property==null||property.owner().kind()!=CityLifeState.OwnerKind.PUBLIC||property.renter()!=null||
                property.locked()||property.country()!=incident.country()||
                !Set.of("HOSPITAL","CLINIC").contains(property.kind()))return false;
        for(UUID id:incident.affected()){
            var p=ctx.city().civilian(id);
            if(p!=null&&p.health()>0&&p.health()<20)return true;
        }
        return false;
    }
    public static List<Offer> offers(ServerPlayer player){
        var ctx=context(player);if(ctx==null)return List.of();
        var result=new ArrayList<Offer>();
        for(var incident:ctx.city().incidents()){
            if(!publicIncident(ctx,incident)||!aidOpportunity(ctx,incident))continue;
            var property=ctx.city().property(incident.hospital());
            var status=StoryObjectives.status(ctx.history(),player.getUUID(),incidentRoot(incident),Type.CIVILIAN_AID);
            if(status!=Status.NOT_STARTED&&status!=Status.ACCEPTED)continue;
            boolean allowed=eligible(player,ctx,incident.country());
            result.add(new Offer(incident.id(),Type.CIVILIAN_AID,"Civilian emergency treatment",property.address(),status,
                    status==Status.NOT_STARTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),2),
                    status==Status.ACCEPTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),1)&&CityLifeService.aidTarget(player,ctx.city(),incident,ctx.cycle())!=null,8));
            if(result.size()>=4)break;
        }
        int rescueOffers=0;
        for(var incident:ctx.city().incidents()){
            if(rescueOffers>=4)break;
            if(!publicIncident(ctx,incident))continue;
            UUID root=incidentRoot(incident);
            Status status=StoryObjectives.status(ctx.history(),player.getUUID(),root,Type.CIVILIAN_RESCUE);
            if(status!=Status.NOT_STARTED&&status!=Status.ACCEPTED&&status!=Status.DISPATCHED)continue;
            boolean allowed=eligible(player,ctx,incident.country());
            boolean actionable=false;String address;
            if(status==Status.DISPATCHED){
                var claim=StoryObjectives.rescueTicket(ctx.history(),player.getUUID(),root).orElseThrow();
                var trip=com.huntersandgates.transport.service.TransportService.trip(player.server,claim.trip());
                var property=trip==null?null:ctx.city().property(trip.destination());
                address=property==null?"Retained emergency journey":property.address();
                actionable=allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),1)&&CityLifeService.rescueArrival(player,ctx.city(),incident,claim);
            }else{
                if(incident.status()!=CityLifeState.IncidentStatus.EVACUATING||incident.nativeResolved()||incident.affected().isEmpty())continue;
                var pos=incident.position();
                address="Public incident origin "+pos.x()+", "+pos.y()+", "+pos.z();
                actionable=status==Status.ACCEPTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),2)&&CityLifeService.rescueTarget(player,ctx.city(),incident)!=null;
            }
            result.add(new Offer(incident.id(),Type.CIVILIAN_RESCUE,"Emergency civilian evacuation",address,status,
                    status==Status.NOT_STARTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),3),actionable,0));
            rescueOffers++;
        }
        // Only inspect a bounded set of nearby candidate jobs; no read loads remote chunks.
        var nearby=ctx.city().repairs().stream().filter(j->!j.complete())
                .sorted(Comparator.comparingDouble(j->{
                    var pos=j.blocks().get(j.cursor()).position();
                    return player.distanceToSqr(pos.x()+.5,pos.y()+.5,pos.z()+.5);
                })).limit(32).toList();
        int repairOffers=0;
        for(var job:nearby){
            var target=CityReconstruction.sponsorTarget(player.serverLevel(),ctx.city(),job,ctx.cycle());
            if(target==null)continue;
            var status=StoryObjectives.status(ctx.history(),player.getUUID(),repairRoot(job),Type.RECONSTRUCTION);
            if(status!=Status.NOT_STARTED&&status!=Status.ACCEPTED)continue;
            boolean allowed=eligible(player,ctx,target.property().country());
            var pos=target.position();
            result.add(new Offer(job.id(),Type.RECONSTRUCTION,"Public reconstruction",target.property().address()+" · "+pos.getX()+", "+pos.getY()+", "+pos.getZ(),
                    status,status==Status.NOT_STARTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),3),
                    status==Status.ACCEPTED&&allowed&&StoryObjectives.hasArchiveSpace(ctx.history(),1)&&player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=8*8,1));
            if(++repairOffers>=4)break;
        }
        return List.copyOf(result);
    }

    public static NativeStoryRuntime.Result act(ServerPlayer player,Type type,UUID source,String action){
        var ctx=context(player);if(ctx==null)return fail("Readable city and world history records are required.");
        if(type==Type.CIVILIAN_RESCUE)return rescue(player,ctx,source,action);
        if(type!=Type.CIVILIAN_AID&&type!=Type.RECONSTRUCTION)return fail("Choose a listed city objective.");
        UUID root;
        int country;
        CityLifeState.Incident incident=null;
        CityReconstruction.SponsorTarget target=null;
        if(type==Type.CIVILIAN_AID){
            incident=ctx.city().incident(source);
            if(incident==null||!publicIncident(ctx,incident))return fail("This public city incident is unavailable.");
            root=incidentRoot(incident);country=incident.country();
        }else{
            var job=ctx.city().repairs.get(source);
            if(job==null)return fail("This native repair job is unavailable. Use your journal to abandon old tracking.");
            root=repairRoot(job);
            var property=ctx.city().property(job.facility());
            if(property==null)return fail("The original property is unavailable.");
            country=property.country();
            target=CityReconstruction.sponsorTarget(player.serverLevel(),ctx.city(),job,ctx.cycle());
        }
        UUID actor=player.getUUID();
        if("abandon".equals(action))return save(ctx,StoryObjectives.abandon(ctx.history(),actor,root,type,ctx.cycle()),"Objective abandoned.");
        if(!eligible(player,ctx,country))return fail("Active awakened Hunter and lawful civic authorization required.");
        if("accept".equals(action)){
            if(StoryObjectives.status(ctx.history(),actor,root,type)!=Status.NOT_STARTED)
                return fail("Already tracked or completed.");
            if(type==Type.CIVILIAN_AID&&!aidOpportunity(ctx,incident)||type==Type.RECONSTRUCTION&&target==null)
                return fail("The native opportunity is no longer available.");
            if(!StoryObjectives.hasArchiveSpace(ctx.history(),type==Type.CIVILIAN_AID?2:3))return fail("Archive capacity unavailable.");
            if(type==Type.RECONSTRUCTION){
                // The exact original block was checked as loaded air; only now record the real need.
                var needed=CityChronicleSource.repairNeeded(ctx.history(),source,region(ctx,country),ctx.cycle());
                if(needed.changed())ctx.data().setDirty();
                if(needed.blocked()!=null)return fail("The recorded repair need could not be retained.");
            }
            return save(ctx,StoryObjectives.accept(ctx.history(),actor,root,type,ctx.cycle()),
                    type==Type.CIVILIAN_AID?"Accepted: visit the assigned hospital and sponsor one actual patient's treatment for 8 gold."
                            :"Accepted: visit the current recorded damaged block and sponsor one original-block repair for 1 gold.");
        }
        if(!"work".equals(action)||StoryObjectives.status(ctx.history(),actor,root,type)!=Status.ACCEPTED)
            return fail("Accept the exact objective before contributing.");
        UUID proof;
        CityLifeService.AidTarget patient=null;
        if(type==Type.CIVILIAN_AID){
            patient=CityLifeService.aidTarget(player,ctx.city(),incident,ctx.cycle());
            if(patient==null)return fail("Visit the assigned hospital and an actual eligible injured evacuee within eight blocks and line of sight.");
            proof=UUID.nameUUIDFromBytes(("huntersgates:city-aid:v1:"+source+":"+patient.person().id()+":"+ctx.cycle()).getBytes(StandardCharsets.UTF_8));
        }else{
            if(target==null||player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(target.position()))>8*8)
                return fail("Visit the current loaded, eligible damaged block within eight blocks.");
            proof=UUID.nameUUIDFromBytes(("huntersgates:city-repair:v1:"+source+":"+target.cursor()).getBytes(StandardCharsets.UTF_8));
        }
        var receipt=StoryObjectives.cityWorkReceipt(ctx.history(),actor,root,type,proof,ctx.cycle());
        if(receipt.isEmpty()||!receipt.get().region().equals(region(ctx,country)))
            return fail("The exact private completion cannot currently be retained.");
        // Native owner revalidates target, real funds and work before the personal record.
        boolean paid=type==Type.CIVILIAN_AID?CityLifeService.sponsorCivilianCare(player,ctx.city(),patient,ctx.cycle())
                :CityReconstruction.sponsor(player,ctx.city(),target,ctx.cycle());
        if(!paid)return fail("Native work was not performed. Check funds, current location and eligibility.");
        var recorded=ctx.history().observe(receipt.get());
        if(recorded!=WorldChronicle.Result.ADDED&&recorded!=WorldChronicle.Result.DUPLICATE){
            ctx.history().noteCaptureFailure(receipt.get().id(),ctx.cycle());ctx.data().setDirty();
            if(type==Type.RECONSTRUCTION)CityHistoryRuntime.repair(player.serverLevel(),target.property(),target.job(),ctx.cycle());
            return new NativeStoryRuntime.Result(true,"Native work and payment completed, but the private history record could not be retained.");
        }
        ctx.data().setDirty();
        if(type==Type.RECONSTRUCTION)CityHistoryRuntime.repair(player.serverLevel(),target.property(),target.job(),ctx.cycle());
        return new NativeStoryRuntime.Result(true,type==Type.CIVILIAN_AID?
                "Verified civilian aid completed: 8 gold paid to the existing hospital, actual injury treated. No extra rescue reward.":
                "Verified reconstruction contribution completed: 1 gold paid to the existing workshop, original block restored. No extra reward.");
    }

    private static NativeStoryRuntime.Result rescue(ServerPlayer player,Context ctx,UUID source,String action){
        var incident=ctx.city().incident(source);
        if(incident==null||!publicIncident(ctx,incident))return fail("This public city incident is unavailable. Use the journal for old tracking.");
        UUID actor=player.getUUID(),root=incidentRoot(incident);
        Type type=Type.CIVILIAN_RESCUE;
        if("abandon".equals(action))return save(ctx,StoryObjectives.abandon(ctx.history(),actor,root,type,ctx.cycle()),
                "Stopped tracking the rescue. Any native emergency trip continues normally.");
        if(!eligible(player,ctx,incident.country()))return fail("Active awakened Hunter and lawful civic authorization required.");
        Status status=StoryObjectives.status(ctx.history(),actor,root,type);
        if("accept".equals(action)){
            if(status!=Status.NOT_STARTED||incident.status()!=CityLifeState.IncidentStatus.EVACUATING||
                    incident.nativeResolved()||incident.affected().isEmpty()||
                    !StoryObjectives.hasArchiveSpace(ctx.history(),3))return fail("No eligible evacuation remains.");
            return save(ctx,StoryObjectives.accept(ctx.history(),actor,root,type,ctx.cycle()),
                    "Accepted: approach an affected civilian within eight blocks at the incident scene and dispatch emergency transport.");
        }
        if(!"work".equals(action))return fail("Choose an available rescue action.");
        if(status==Status.ACCEPTED){
            if(!StoryObjectives.hasArchiveSpace(ctx.history(),2))return fail("Archive capacity unavailable.");
            var target=CityLifeService.rescueTarget(player,ctx.city(),incident);
            if(target==null)return fail("Approach a living, visible, unbooked evacuee near this active incident.");
            var trip=CityLifeService.dispatchRescue(player,ctx.city(),target);
            if(trip==null)return fail("No new native emergency journey was booked. Existing city response continues.");
            var claim=new StoryObjectives.RescueTicket(target.person().id(),trip.id(),StoryObjectives.rescueDestination(trip.destination()));
            var result=StoryObjectives.rescueDispatched(ctx.history(),actor,root,claim,ctx.cycle());
            if(result!=WorldChronicle.Result.ADDED){
                ctx.history().noteCaptureFailure(trip.id(),ctx.cycle());ctx.data().setDirty();
                return new NativeStoryRuntime.Result(true,"Native emergency journey booked, but the personal tracking receipt could not be retained.");
            }
            ctx.data().setDirty();
            return new NativeStoryRuntime.Result(true,"Emergency transport dispatched. Visit the actual assigned destination and confirm this civilian's safe arrival.");
        }
        if(status==Status.DISPATCHED){
            if(!StoryObjectives.hasArchiveSpace(ctx.history(),1))return fail("Archive capacity unavailable; the native journey remains unaffected.");
            var claim=StoryObjectives.rescueTicket(ctx.history(),actor,root).orElseThrow();
            if(!CityLifeService.rescueArrival(player,ctx.city(),incident,claim))
                return fail("Wait for the exact native journey to arrive. Confirm beside the actual living civilian at the assigned safe facility.");
            return save(ctx,StoryObjectives.rescueArrived(ctx.history(),actor,root,claim,ctx.cycle()),
                    "Verified evacuation contribution completed. Actual native arrival and living civilian confirmed; no extra reward.");
        }
        return fail("Accept the exact rescue objective before dispatching.");
    }

    private static NativeStoryRuntime.Result save(Context ctx,WorldChronicle.Result result,String message){
        if(result==WorldChronicle.Result.ADDED){ctx.data().setDirty();return new NativeStoryRuntime.Result(true,message);}
        return fail("The objective could not be updated safely.");
    }
    private static NativeStoryRuntime.Result fail(String message){return new NativeStoryRuntime.Result(false,message);}
}
