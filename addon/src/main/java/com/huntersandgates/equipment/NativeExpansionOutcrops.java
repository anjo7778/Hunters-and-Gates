package com.huntersandgates.equipment;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonTemplatePlacer;
import net.solocraft.entity.DatapackGateEntity;
import static com.huntersandgates.equipment.GateDepositPlan.Cell;
import static com.huntersandgates.equipment.UpperOreFaceSurvey.Kind;

/** Finite upper-rank outcrops, only at native successful fresh gate generation. */
public final class NativeExpansionOutcrops {
    private record Site(String room,BlockPos pos,Set<BlockPos> air,Set<BlockPos> floors){
        Set<BlockPos> footprint(){var result=new HashSet<>(air);result.addAll(floors);return result;}
    }
    public static void generated(DatapackGateEntity gate,NativeExpansionDepositContext.Binding before,ServerLevel level,
            ResourceLocation dungeon,Collection<ServerPlayer> entrants,DungeonRuntimeGenerator.GenerationResult generation){
        if(before==null||generation==null||!generation.success()||generation.instanceId()==null)return;
        try{
            var result=place(gate,before,level,dungeon,entrants,generation);
            LogUtils.getLogger().info("HG_PHASE6_UPPER_OUTCROPS rank={} gate={} instance={} status={} planned={} placed={}",
                before.pilot().rank(),before.gateId(),generation.instanceId(),result.status(),result.planned(),result.placed());
        }catch(RuntimeException|LinkageError failure){
            LogUtils.getLogger().error("Upper outcrop allocation failed closed; native generation remains owned by SLR",failure);
        }
    }
    private static GateDepositService.Result result(GateDepositService.Status s,int count,int actual){return new GateDepositService.Result(s,count,actual);}
    private static GateDepositService.Result place(DatapackGateEntity gate,NativeExpansionDepositContext.Binding before,ServerLevel level,
            ResourceLocation dungeon,Collection<ServerPlayer> entrants,DungeonRuntimeGenerator.GenerationResult generation){
        var invalid=result(GateDepositService.Status.INVALID_CONTEXT,0,0);
        if(gate==null||level==null||!level.getServer().isSameThread()||gate.level().getServer()!=level.getServer()
            ||!before.destination().equals(level.dimension())||!before.pilot().dungeon().equals(dungeon)
            ||!before.gateId().equals(gate.getUUID())||NativeExpansionDepositContext.resolve(gate).filter(before::equals).isEmpty()
            ||DatapackDungeonGateHandler.isGenerated(gate)||entrants==null||entrants.isEmpty()||entrants.size()>64)return invalid;
        var id=generation.instanceId();
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(!NativeGateDepositContext.matchesGeneration(instance,generation)||!instance.dimension().equals(level.dimension())
            ||!instance.dungeonId().equals(dungeon)||instance.createdGameTime()!=level.getGameTime()
            ||instance.rooms().isEmpty()||instance.rooms().size()>UpperOreOutcropPlan.MAX_ROOMS||instance.carvedConnections().size()>1024)return invalid;
        var participants=new HashSet<UUID>();
        for(var p:entrants)if(p==null||p.getServer()!=level.getServer()||!participants.add(p.getUUID()))return invalid;
        if(!instance.participants().equals(participants))return invalid;
        int threat=before.pilot().threat(),count=GateDepositPlan.count(threat);
        var ledger=GateDepositLedger.get(level.getServer());
        if(!ledger.healthy())return result(GateDepositService.Status.LEDGER_UNAVAILABLE,count,0);
        if(ledger.contains(id))return result(GateDepositService.Status.REPLAY,count,0);
        var protectedPositions=new ArrayList<BlockPos>();
        protectedPositions.add(instance.playerStart().orElseThrow());protectedPositions.add(instance.exit().orElseThrow());
        for(var e:instance.encounters())for(var marker:e.markers()){
            if(protectedPositions.size()>=2048)return invalid;protectedPositions.add(marker.position());
        }
        var rooms=new ArrayList<>(instance.rooms());rooms.sort(Comparator.comparing(DungeonInstanceSavedData.PlacedRoom::roomId));
        var seen=new HashSet<String>();
        var snapshots=new HashMap<ResourceLocation,Optional<NativeUpperRoomTemplates.Snapshot>>();
        var candidates=new ArrayList<Site>();var ore=new HashSet<BlockPos>();var reserved=new HashSet<BlockPos>();
        for(var room:rooms){
            if(!seen.add(room.roomId()))return invalid;
            var snapshot=snapshots.computeIfAbsent(room.structureId(),k->NativeUpperRoomTemplates.read(level,dungeon,k)).orElse(null);
            if(snapshot==null)continue;
            var prepared=DungeonTemplatePlacer.prepare(level,room.structureId(),room.bounds().min(),room.rotation());
            if(!prepared.success()||prepared.template()==null)continue;
            var template=prepared.template();var size=snapshot.size();
            if(template.sourceSize().getX()!=size.x()||template.sourceSize().getY()!=size.y()||template.sourceSize().getZ()!=size.z()
                ||!template.worldBounds().min().equals(room.bounds().min())||!template.worldBounds().max().equals(room.bounds().max()))continue;
            var transformed=new HashMap<UpperOreOutcropPlan.Node,Site>();
            var nodes=UpperOreOutcropPlan.survey(size,snapshot.blocks(),snapshot.exclusions(),
                instance.seed()^id.getMostSignificantBits()^room.roomId().hashCode(),node->{
                var site=transform(room,template,node);
                if(reserved.contains(site.pos())||site.footprint().stream().anyMatch(ore::contains)
                    ||ore.stream().anyMatch(p->UpperOreOutcropPlan.near(cell(p),cell(site.pos())))
                    ||!safe(level,instance,room,protectedPositions,site))return false;
                transformed.put(node,site);return true;
            });
            for(var node:nodes){
                var site=transformed.get(node);
                if(site==null||!ore.add(site.pos()))return invalid;
                candidates.add(site);reserved.addAll(site.footprint());
            }
        }
        LogUtils.getLogger().info("HG_PHASE6_UPPER_CAPACITY rank={} instance={} candidates={} quota={}",before.pilot().rank(),id,candidates.size(),count);
        var plan=UpperOreOutcropPlan.allocate(instance.seed(),id,threat,candidates.stream()
            .map(s->new UpperOreOutcropPlan.Candidate(s.room(),cell(s.pos()))).toList());
        if(plan.isEmpty())return result(GateDepositService.Status.DEFERRED,count,0);
        var states=new EnumMap<GateDepositPlan.Metal,BlockState>(GateDepositPlan.Metal.class);
        var byCell=new HashMap<Cell,Site>();for(var site:candidates)byCell.put(cell(site.pos()),site);
        for(var p:plan.orElseThrow()){
            var site=byCell.get(p.cell());
            var room=rooms.stream().filter(r->r.roomId().equals(site.room())).findFirst().orElseThrow();
            if(!safe(level,instance,room,protectedPositions,site))return result(GateDepositService.Status.DEFERRED,count,0);
            var key=ResourceLocation.parse(p.metal().oreId());
            if(!BuiltInRegistries.BLOCK.containsKey(key))return invalid;
            states.putIfAbsent(p.metal(),BuiltInRegistries.BLOCK.get(key).defaultBlockState());
        }
        var claim=ledger.reserve(id,new GateDepositLedger.Receipt(level.dimension().location().toString(),threat,count));
        if(claim==GateDepositLedger.Claim.ALREADY_RESERVED)return result(GateDepositService.Status.REPLAY,count,0);
        if(claim!=GateDepositLedger.Claim.RESERVED)return result(GateDepositService.Status.LEDGER_UNAVAILABLE,count,0);
        int placed=0;
        for(var p:plan.orElseThrow()){
            var pos=byCell.get(p.cell()).pos();
            if(loaded(level,pos)&&NativeUpperRoomTemplates.classify(level.getBlockState(pos))==Kind.AIR
                &&level.setBlock(pos,states.get(p.metal()),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))placed++;
        }
        return result(placed==count?GateDepositService.Status.PLACED:GateDepositService.Status.PARTIAL,count,placed);
    }
    private static Site transform(DungeonInstanceSavedData.PlacedRoom room,DungeonTemplatePlacer.PreparedTemplate template,UpperOreOutcropPlan.Node node){
        var air=new HashSet<BlockPos>();var floor=new HashSet<BlockPos>();
        for(var p:node.air())air.add(template.transformRelative(pos(p)).immutable());
        for(var p:node.floors())floor.add(template.transformRelative(pos(p)).immutable());
        return new Site(room.roomId(),template.transformRelative(pos(node.cell())).immutable(),Set.copyOf(air),Set.copyOf(floor));
    }
    private static boolean safe(ServerLevel level,DungeonInstanceSavedData.Instance instance,DungeonInstanceSavedData.PlacedRoom room,List<BlockPos> markers,Site site){
        for(var p:site.footprint()){
            if(!room.bounds().contains(p)||level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p)||!loaded(level,p))return false;
            if(instance.rooms().stream().filter(r->r.bounds().contains(p)).count()!=1)return false;
            if(markers.stream().anyMatch(m->UpperOreOutcropPlan.near(cell(m),cell(p))))return false;
            for(var c:instance.carvedConnections())if(near(c,p))return false;
        }
        for(var p:site.air())if(NativeUpperRoomTemplates.classify(level.getBlockState(p))!=Kind.AIR||level.getBlockEntity(p)!=null)return false;
        for(var p:site.floors())if(!UpperOreOutcropPlan.solid(NativeUpperRoomTemplates.classify(level.getBlockState(p)))||level.getBlockEntity(p)!=null)return false;
        return level.getEntitiesOfClass(Entity.class,new AABB(site.pos())).isEmpty();
    }
    private static boolean near(DungeonInstanceSavedData.Bounds b,BlockPos p){
        return p.getX()>=(long)b.min().getX()-1&&p.getX()<=(long)b.max().getX()+1
            &&p.getY()>=(long)b.min().getY()-1&&p.getY()<=(long)b.max().getY()+1
            &&p.getZ()>=(long)b.min().getZ()-1&&p.getZ()<=(long)b.max().getZ()+1;
    }
    private static boolean loaded(ServerLevel level,BlockPos p){return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    private static Cell cell(BlockPos p){return new Cell(p.getX(),p.getY(),p.getZ());}
    private static BlockPos pos(Cell p){return new BlockPos(p.x(),p.y(),p.z());}
    private NativeExpansionOutcrops(){}
}
