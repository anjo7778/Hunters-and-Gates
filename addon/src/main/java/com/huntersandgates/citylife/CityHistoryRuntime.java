package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFacilityTemplates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.history.*;
import com.huntersandgates.society.SocietyServices;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.AABB;

/** Consumes the actual city owner's work; never advances evacuation, repairs or creates an incident. */
final class CityHistoryRuntime {
    private static final Map<WorldChronicle,Set<UUID>> BLOCKED = new WeakHashMap<>();
    private static final Map<InfrastructurePlan,Map<Long,InfrastructurePlan.Facility>> PARKS = new WeakHashMap<>();
    private static final String MARKER = "huntersgates:history_memorial";
    private CityHistoryRuntime() {}

    private record Context(WorldChronicle history,UUID region,com.nexshey.huntersociety.data.HunterSocietySavedData data) {}
    private static Context context(ServerLevel level,int country,long cycle) {
        var server=level.getServer();
        if(!server.isSameThread()||!level.dimension().equals(Level.OVERWORLD))return null;
        var archive=NativeChronicleRuntime.configured(server);
        if(archive.isEmpty())return null;
        var history=archive.get();
        var data=SocietyServices.nativeData(server);
        var geography=CountryServer.data(server);
        if(!data.isWorldAgeInitialized()||cycle<history.startCycle()||cycle>data.getSimulationCycle()||
                !geography.healthy()||geography.state().seed()!=history.seed()||country<0||
                country>=geography.state().config().countryCount())return null;
        UUID region=CivicChronicleSource.countryRegion(history.seed(),country);
        return history.containsRegion(region)?new Context(history,region,data):null;
    }
    private static void retain(Context ctx,CityChronicleSource.Update result,long cycle) {
        if(result.changed())ctx.data().setDirty();
        if(result.blocked()!=null) {
            var sources=BLOCKED.computeIfAbsent(ctx.history(),ignored->new HashSet<>());
            if(sources.size()<2048&&sources.add(result.blocked())) {
                ctx.history().noteCaptureFailure(result.blocked(),cycle);ctx.data().setDirty();
            }
        }
    }

    static void incident(ServerLevel level,CityLifeState state,InfrastructurePlan plan,CityLifeState.Incident incident,long cycle) {
        try {
            var ctx=context(level,incident.country(),cycle);
            if(ctx==null)return;
            var update=CityChronicleSource.incident(ctx.history(),incident.id(),ctx.region(),
                    CityChronicleSource.IncidentType.valueOf(incident.kind().name()),
                    CityChronicleSource.Stage.valueOf(incident.status().name()),incident.nativeResolved(),cycle);
            retain(ctx,update,cycle);
            if(update.blocked()==null&&incident.status()==CityLifeState.IncidentStatus.CLOSED&&incident.nativeResolved())
                memorial(level,state,plan,incident,ctx,cycle);
        } catch(RuntimeException failure) {
            LogUtils.getLogger().warn("City history observation failed; native civic work retained",failure);
        }
    }
    /** Called only on a native paid block restoration or actual finalization of already-restored work. */
    static void repair(ServerLevel level,CityLifeState.Property property,CityLifeState.RepairJob job,long cycle) {
        try {
            if(property==null||job.restored()==0)return;
            var ctx=context(level,property.country(),cycle);if(ctx==null)return;
            retain(ctx,CityChronicleSource.repair(ctx.history(),job.id(),ctx.region(),job.restored(),job.cursor(),
                    job.blocks().size(),cycle),cycle);
        } catch(RuntimeException failure) {
            LogUtils.getLogger().warn("City repair history observation failed; paid physical work retained",failure);
        }
    }

    private static long site(int country,int city){return ((long)country<<32)|(city&0xffffffffL);}
    private static Map<Long,InfrastructurePlan.Facility> parks(InfrastructurePlan plan) {
        return PARKS.computeIfAbsent(plan, p -> {
            var result=new HashMap<Long,InfrastructurePlan.Facility>();
            for(var park:p.facilities())if(park.kind()==FacilityKind.PARK)
                result.merge(site(park.countryId(),park.cityId()),park,
                        (a,b)->a.id().compareTo(b.id())<=0?a:b);
            return Map.copyOf(result);
        });
    }

    /** Single small standing memorial, outside travel corridors, in an existing completed public park. */
    private static void memorial(ServerLevel level,CityLifeState state,InfrastructurePlan plan,CityLifeState.Incident incident,
                                 Context ctx,long cycle) {
        var park=parks(plan).get(site(incident.country(),incident.city()));
        if(park==null)return;
        retain(ctx,placeMemorial(level,state,park,ctx.history(),ctx.region(),
                CityChronicleSource.closureId(incident.id()),incident.kind(),cycle),cycle);
    }

    private static CityChronicleSource.Update noPlacement() { return new CityChronicleSource.Update(false,null); }

    /** All physical memorial types use the same loaded, public, unoccupied park preflight. */
    private static boolean validPark(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility park,
                                     WorldChronicle history,UUID region) {
        if(!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD)||
                park.kind()!=FacilityKind.PARK||!InfrastructureServer.isReady(level,park.id())||
                InfrastructureServer.facility(level,park.id()).filter(park::equals).isEmpty())return false;
        var property=state.property(park.id());
        return property!=null&&property.owner().kind()==CityLifeState.OwnerKind.PUBLIC&&property.renter()==null&&
                !property.locked()&&property.kind().equals("PARK")&&property.country()==park.countryId()&&
                property.city()==park.cityId()&&region.equals(CivicChronicleSource.countryRegion(history.seed(),park.countryId()));
    }

    /** Shared physical placement path; native callers must supply an already verified city closure. */
    static CityChronicleSource.Update placeMemorial(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility park,
            WorldChronicle history,UUID region,UUID closure,CityLifeState.IncidentKind type,long cycle) {
        if(!validPark(level,state,park,history,region)||
                !CityChronicleSource.canCommemorate(history,park.identity(),region,closure,cycle))return noPlacement();
        String label=switch(type){
            case GATE_BREAK -> "Gate break";
            case ESCAPED_MONSTER -> "Monster escape";
            case FIRE -> "City fire";
            case ROAD_ACCIDENT -> "Road accident";
        };
        var closed=history.retainedEvent(closure).orElseThrow();
        var root=history.retainedEvent(closed.causes().getFirst()).orElseThrow();
        var expectedRoot=switch(type){
            case GATE_BREAK -> WorldChronicle.Kind.CITY_GATE_BREAK_REPORTED;
            case ESCAPED_MONSTER -> WorldChronicle.Kind.CITY_ESCAPE_REPORTED;
            case FIRE -> WorldChronicle.Kind.CITY_FIRE_REPORTED;
            case ROAD_ACCIDENT -> WorldChronicle.Kind.CITY_ACCIDENT_REPORTED;
        };
        if(root.kind()!=expectedRoot)return noPlacement();
        return placePlaque(level,park,7,7,closure,List.of("City remembrance",label,"Response closed","Cycle "+closed.cycle()),
                ()->CityChronicleSource.memorial(history,park.identity(),region,closure,cycle));
    }

    /** The regular bounded facility dispatcher supplies only completed parks. */
    static void hunterMemorial(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility park,long cycle) {
        try {
            var ctx=context(level,park.countryId(),cycle);
            if(ctx==null||!validPark(level,state,park,ctx.history(),ctx.region()))return;
            var civic=SocietyServices.state(level.getServer());
            if(civic==null)return;
            var history=ctx.history();
            // One candidate batch and at most one successful physical installation per visit.
            for(var death:HunterMemorialSource.candidates(history,ctx.region())){
                UUID id=death.subjects().getFirst();
                var registration=civic.civic().registration(id);
                var memorial=civic.civic().memorial(id);
                var nativeHunter=ctx.data().getHunterProfile(id);
                if(registration==null||registration.player()||registration.concealed()||
                        registration.status()!=com.huntersandgates.society.civic.CivicState.LicenseStatus.DECEASED||
                        memorial==null||memorial.country()!=park.countryId()||memorial.cycle()!=death.cycle()||
                        !memorial.name().equals(registration.name())||nativeHunter==null||nativeHunter.canonical||
                        nativeHunter.status!=com.nexshey.huntersociety.data.HunterLifeStatus.DEAD)continue;
                var source=com.huntersandgates.society.civic.CivicState.derived(id,"memorial",memorial.cycle());
                var fact=new com.huntersandgates.society.civic.CivicState.HistoryFact(source,id,
                        memorial.country(),memorial.cycle(),com.huntersandgates.society.civic.CivicState.HistoryFactKind.DEATH,0);
                if(!CivicHistoryFacts.event(fact,history.seed()).equals(death))continue;
                var inscription=HunterMemorialSource.inscription(memorial.name());
                if(inscription.isEmpty())continue;
                for(int slot=0;slot<HunterMemorialSource.SLOTS_PER_PARK;slot++){
                    var result=placeHunterMemorial(level,state,park,history,ctx.region(),id,death.id(),
                            memorial.name(),slot,cycle);
                    retain(ctx,result,cycle);
                    if(result.changed())return;
                }
            }
        } catch(RuntimeException failure) {
            LogUtils.getLogger().warn("Hunter memorial observation failed; native city work retained",failure);
        }
    }

    /** Package-private physical endpoint; production caller authenticates native death and public disclosure. */
    static CityChronicleSource.Update placeHunterMemorial(ServerLevel level,CityLifeState state,InfrastructurePlan.Facility park,
            WorldChronicle history,UUID region,UUID hunter,UUID death,String name,int ordinal,long cycle) {
        if(!validPark(level,state,park,history,region))return noPlacement();
        UUID slot=HunterMemorialSource.slotId(park.identity(),ordinal);
        if(!HunterMemorialSource.canPlace(history,hunter,slot,region,death,cycle))return noPlacement();
        var inscription=HunterMemorialSource.inscription(name);
        if(inscription.isEmpty())return noPlacement();
        // Three unused corners distinct from the civic recovery memorial.
        int dx=ordinal==1?7:park.footprint().width()-8;
        int dz=ordinal==0?7:park.footprint().depth()-8;
        return placePlaque(level,park,dx,dz,death,inscription.get(),
                ()->HunterMemorialSource.installed(history,hunter,slot,region,death,cycle));
    }

    private static CityChronicleSource.Update placePlaque(ServerLevel level,InfrastructurePlan.Facility park,
            int dx,int dz,UUID marker,List<String> lines,java.util.function.Supplier<CityChronicleSource.Update> receipt) {
        var pos=new BlockPos(park.footprint().minX()+dx,park.groundY()+1,park.footprint().minZ()+dz);
        var signPos=pos.above();
        if(!level.hasChunkAt(pos.below())||!level.hasChunkAt(pos)||!level.hasChunkAt(signPos))return noPlacement();
        if(!level.getWorldBorder().isWithinBounds(pos)||!level.getWorldBorder().isWithinBounds(signPos))return noPlacement();
        if(!level.getBlockState(pos.below()).equals(ModernFacilityTemplates.block(park,pos.getX(),pos.getY()-1,pos.getZ())))return noPlacement();
        var pedestal=Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        var sign=Blocks.OAK_SIGN.defaultBlockState();
        // Replay only an exact previously placed tagged memorial, never adopt an arbitrary sign.
        if(level.getBlockState(pos).equals(pedestal)&&level.getBlockState(signPos).is(Blocks.OAK_SIGN)&&
                level.getBlockEntity(signPos) instanceof SignBlockEntity existing&&existing.isWaxed()&&
                existing.getPersistentData().hasUUID(MARKER)&&marker.equals(existing.getPersistentData().getUUID(MARKER))&&
                exactText(existing.getFrontText(),lines)&&exactText(existing.getBackText(),lines))
            return receipt.get();
        if(!level.getBlockState(pos).isAir()||!level.getBlockState(signPos).isAir()||
                level.getBlockEntity(pos)!=null||level.getBlockEntity(signPos)!=null||
                !ModernFacilityTemplates.block(park,pos.getX(),pos.getY(),pos.getZ()).isAir()||
                !ModernFacilityTemplates.block(park,signPos.getX(),signPos.getY(),signPos.getZ()).isAir()||
                !level.getEntities((Entity)null,new AABB(pos).minmax(new AABB(signPos)),Entity::isAlive).isEmpty())return noPlacement();
        boolean basePlaced=false, signPlaced=false, recorded=false;
        try {
            basePlaced=level.setBlock(pos,pedestal,3);
            if(!basePlaced||!sign.canSurvive(level,signPos))return noPlacement();
            signPlaced=level.setBlock(signPos,sign,3);
            if(!signPlaced||!(level.getBlockEntity(signPos) instanceof SignBlockEntity plaque))return noPlacement();
            SignText signText=new SignText();
            for(int i=0;i<lines.size();i++)signText=signText.setMessage(i,Component.literal(lines.get(i)));
            plaque.setText(signText,true);plaque.setText(signText,false);plaque.setWaxed(true);
            plaque.getPersistentData().putUUID(MARKER,marker);plaque.setChanged();
            level.sendBlockUpdated(signPos,sign,sign,3);
            if(!plaque.isWaxed()||!exactText(plaque.getFrontText(),lines)||!exactText(plaque.getBackText(),lines))return noPlacement();
            var result=receipt.get();
            recorded=result.blocked()==null;
            return result;
        } finally {
            if(!recorded){
                if(signPlaced&&level.getBlockState(signPos).is(Blocks.OAK_SIGN))level.setBlock(signPos,Blocks.AIR.defaultBlockState(),3);
                if(basePlaced&&level.getBlockState(pos).equals(pedestal))level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            }
        }
    }

    private static boolean exactText(SignText text,List<String> lines){
        for(int i=0;i<lines.size();i++)if(!text.getMessage(i,false).getString().equals(lines.get(i))||
                !text.getMessage(i,true).getString().equals(lines.get(i)))return false;
        return true;
    }

}
