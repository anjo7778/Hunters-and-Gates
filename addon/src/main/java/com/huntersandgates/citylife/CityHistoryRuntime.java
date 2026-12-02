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
        if(park==null||!InfrastructureServer.isReady(level,park.id()))return;
        var property=state.property(park.id());
        if(property==null||property.owner().kind()!=CityLifeState.OwnerKind.PUBLIC||property.renter()!=null||
                property.locked()||!property.kind().equals("PARK"))return;
        UUID closure=CityChronicleSource.closureId(incident.id());
        if(!CityChronicleSource.canCommemorate(ctx.history(),park.identity(),ctx.region(),closure,cycle))return;
        // This corner is outside the template's central cross-path, benches, trees and entrance.
        var pos=new BlockPos(park.footprint().minX()+7,park.groundY()+1,park.footprint().minZ()+7);
        var signPos=pos.above();
        if(!level.hasChunkAt(pos.below())||!level.hasChunkAt(pos)||!level.hasChunkAt(signPos))return;
        if(!level.getWorldBorder().isWithinBounds(pos)||!level.getWorldBorder().isWithinBounds(signPos))return;
        if(!level.getBlockState(pos.below()).equals(ModernFacilityTemplates.block(park,pos.getX(),pos.getY()-1,pos.getZ())))return;
        var pedestal=Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        var sign=Blocks.OAK_SIGN.defaultBlockState();
        // Replay only an exact previously placed tagged memorial, never adopt an arbitrary sign.
        if(level.getBlockState(pos).equals(pedestal)&&level.getBlockState(signPos).is(Blocks.OAK_SIGN)&&
                level.getBlockEntity(signPos) instanceof SignBlockEntity existing&&
                existing.getPersistentData().hasUUID(MARKER)&&closure.equals(existing.getPersistentData().getUUID(MARKER))) {
            retain(ctx,CityChronicleSource.memorial(ctx.history(),park.identity(),ctx.region(),closure,cycle),cycle);
            return;
        }
        if(!level.getBlockState(pos).isAir()||!level.getBlockState(signPos).isAir()||
                level.getBlockEntity(pos)!=null||level.getBlockEntity(signPos)!=null||
                !ModernFacilityTemplates.block(park,pos.getX(),pos.getY(),pos.getZ()).isAir()||
                !ModernFacilityTemplates.block(park,signPos.getX(),signPos.getY(),signPos.getZ()).isAir()||
                !level.getEntities((Entity)null,new AABB(pos).minmax(new AABB(signPos)),Entity::isAlive).isEmpty())return;
        boolean basePlaced=false, signPlaced=false, recorded=false;
        try {
            basePlaced=level.setBlock(pos,pedestal,3);
            if(!basePlaced||!sign.canSurvive(level,signPos))return;
            signPlaced=level.setBlock(signPos,sign,3);
            if(!signPlaced||!(level.getBlockEntity(signPos) instanceof SignBlockEntity plaque))return;
            String label=switch(incident.kind()){
                case GATE_BREAK -> "Gate break";
                case ESCAPED_MONSTER -> "Monster escape";
                case FIRE -> "City fire";
                case ROAD_ACCIDENT -> "Road accident";
            };
            long observed=ctx.history().retainedEvent(closure).orElseThrow().cycle();
            SignText text=new SignText().setMessage(0,Component.literal("City remembrance"))
                    .setMessage(1,Component.literal(label))
                    .setMessage(2,Component.literal("Response closed"))
                    .setMessage(3,Component.literal("Cycle "+observed));
            plaque.setText(text,true);plaque.setText(text,false);plaque.setWaxed(true);
            plaque.getPersistentData().putUUID(MARKER,closure);plaque.setChanged();
            level.sendBlockUpdated(signPos,sign,sign,3);
            var result=CityChronicleSource.memorial(ctx.history(),park.identity(),ctx.region(),closure,cycle);
            recorded=result.blocked()==null;
            retain(ctx,result,cycle);
        } finally {
            if(!recorded){
                if(signPlaced&&level.getBlockState(signPos).is(Blocks.OAK_SIGN))level.setBlock(signPos,Blocks.AIR.defaultBlockState(),3);
                if(basePlaced&&level.getBlockState(pos).equals(pedestal))level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            }
        }
    }
}
