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
                    status==Status.NOT_STARTED&&allowed&&ctx.history().archivedCount()<WorldChronicle.MAX_EVENTS-1,
                    status==Status.ACCEPTED&&allowed&&CityLifeService.aidTarget(player,ctx.city(),incident,ctx.cycle())!=null,8));
            if(result.size()>=4)break;
        }
        // Only inspect a bounded set of nearby candidate jobs; no read loads remote chunks.
        var nearby=ctx.city().repairs().stream().filter(j->!j.complete())
                .sorted(Comparator.comparingDouble(j->{
                    var pos=j.blocks().get(j.cursor()).position();
                    return player.distanceToSqr(pos.x()+.5,pos.y()+.5,pos.z()+.5);
                })).limit(32).toList();
        for(var job:nearby){
            var target=CityReconstruction.sponsorTarget(player.serverLevel(),ctx.city(),job,ctx.cycle());
            if(target==null)continue;
            var status=StoryObjectives.status(ctx.history(),player.getUUID(),repairRoot(job),Type.RECONSTRUCTION);
            if(status!=Status.NOT_STARTED&&status!=Status.ACCEPTED)continue;
            boolean allowed=eligible(player,ctx,target.property().country());
            var pos=target.position();
            result.add(new Offer(job.id(),Type.RECONSTRUCTION,"Public reconstruction",target.property().address()+" · "+pos.getX()+", "+pos.getY()+", "+pos.getZ(),
                    status,status==Status.NOT_STARTED&&allowed&&ctx.history().archivedCount()<WorldChronicle.MAX_EVENTS-2,
                    status==Status.ACCEPTED&&allowed&&player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos))<=8*8,1));
            if(result.size()>=8)break;
        }
        return List.copyOf(result);
    }

    public static NativeStoryRuntime.Result act(ServerPlayer player,Type type,UUID source,String action){
        var ctx=context(player);if(ctx==null)return fail("Readable city and world history records are required.");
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
            if(ctx.history().archivedCount()>=WorldChronicle.MAX_EVENTS-2)return fail("Archive capacity unavailable.");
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

    private static NativeStoryRuntime.Result save(Context ctx,WorldChronicle.Result result,String message){
        if(result==WorldChronicle.Result.ADDED){ctx.data().setDirty();return new NativeStoryRuntime.Result(true,message);}
        return fail("The objective could not be updated safely.");
    }
    private static NativeStoryRuntime.Result fail(String message){return new NativeStoryRuntime.Result(false,message);}
}
