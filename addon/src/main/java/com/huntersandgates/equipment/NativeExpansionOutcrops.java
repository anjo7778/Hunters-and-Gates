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
    private record Site(String room,BlockPos pos,List<BlockPos> column,Set<BlockPos> air,Set<BlockPos> floors){
        Set<BlockPos> footprint(){var result=new HashSet<>(air);result.addAll(floors);return result;}
    }
    private record SurveyRoom(String key,DungeonInstanceSavedData.PlacedRoom room,
            NativeUpperRoomTemplates.Snapshot snapshot,DungeonTemplatePlacer.PreparedTemplate template){}
    private record SurveyResult(List<Site> sites,int blocks){}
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
    private static GateDepositService.Result rejected(String reason){
        if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info("HG_PHASE6_UPPER_CONTEXT_REJECT reason={}",reason);
        return result(GateDepositService.Status.INVALID_CONTEXT,0,0);
    }
    private static GateDepositService.Result place(DatapackGateEntity gate,NativeExpansionDepositContext.Binding before,ServerLevel level,
            ResourceLocation dungeon,Collection<ServerPlayer> entrants,DungeonRuntimeGenerator.GenerationResult generation){
        // Retain strict context checks. Log the precise failed invariant in
        // the disposable profile, not a guessed relaxation of native ownership.
        if(gate==null||level==null||!level.getServer().isSameThread()||gate.level().getServer()!=level.getServer())
            return rejected("server_identity");
        if(!before.destination().equals(level.dimension())||!before.pilot().dungeon().equals(dungeon)
            ||!before.gateId().equals(gate.getUUID()))return rejected("captured_binding_identity");
        if(NativeExpansionDepositContext.resolve(gate).filter(before::equals).isEmpty())return rejected("binding_changed_after_generation");
        if(DatapackDungeonGateHandler.isGenerated(gate))return rejected("gate_already_generated");
        if(entrants==null||entrants.isEmpty()||entrants.size()>64)return rejected("entrant_count");
        var id=generation.instanceId();
        var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElse(null);
        if(instance==null)return rejected("missing_native_instance");
        if(!NativeGateDepositContext.matchesGeneration(instance,generation)){
            return rejected("generation_record id="+instance.id().equals(id)
                +" seed="+(instance.seed()==generation.seed())+" level="+(instance.effectiveLevel()==generation.effectiveLevel())
                +" rooms="+instance.rooms().size()+"/"+generation.roomCount()
                +" start="+instance.playerStart().filter(p->p.equals(generation.playerStart())).isPresent()
                +" exit="+instance.exit().filter(p->p.equals(generation.exit())).isPresent()+" completed="+instance.completed());
        }
        if(!instance.dimension().equals(level.dimension())||!instance.dungeonId().equals(dungeon))return rejected("instance_identity");
        if(instance.createdGameTime()!=level.getGameTime())return rejected("freshness created="+instance.createdGameTime()+" current="+level.getGameTime());
        if(instance.rooms().isEmpty()||instance.rooms().size()>UpperOreOutcropPlan.MAX_ROOMS||instance.carvedConnections().size()>1024)
            return rejected("room_connection_limit rooms="+instance.rooms().size()+" connections="+instance.carvedConnections().size());
        var participants=new HashSet<UUID>();
        for(var p:entrants)if(p==null||p.getServer()!=level.getServer()||!participants.add(p.getUUID()))return rejected("entrant_identity");
        if(!instance.participants().equals(participants))return rejected("participant_set actual="+instance.participants().size()+" expected="+participants.size());
        int threat=before.pilot().threat(),count=GateDepositPlan.count(threat);
        var ledger=GateDepositLedger.get(level.getServer());
        if(!ledger.healthy())return result(GateDepositService.Status.LEDGER_UNAVAILABLE,count,0);
        if(ledger.contains(id))return result(GateDepositService.Status.REPLAY,count,0);
        var protectedPositions=new ArrayList<BlockPos>();
        protectedPositions.add(instance.playerStart().orElseThrow());protectedPositions.add(instance.exit().orElseThrow());
        for(var e:instance.encounters())for(var marker:e.markers()){
            if(protectedPositions.size()>=2048)return rejected("protected_marker_limit");
            protectedPositions.add(marker.position());
        }
        var rooms=new ArrayList<>(instance.rooms());rooms.sort(Comparator.comparing(NativeExpansionOutcrops::placedRoomKey));
        var seen=new LinkedHashMap<String,DungeonInstanceSavedData.PlacedRoom>();
        var snapshots=new HashMap<ResourceLocation,Optional<NativeUpperRoomTemplates.Snapshot>>();
        var surveyRooms=new ArrayList<SurveyRoom>();
        for(var room:rooms){
            // A native room ID may identify a reusable definition, not an
            // occurrence in this instance. Separate repeated templates by
            // their actual placed bounds; identical bounds remain ambiguous.
            var roomKey=placedRoomKey(room);
            if(seen.putIfAbsent(roomKey,room)!=null)return rejected("duplicate_placed_room_bounds "+roomKey);
            if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info(
                "HG_PHASE6_UPPER_PLACED_ROOM definition={} structure={} key={}",room.roomId(),room.structureId(),roomKey);
            var snapshot=snapshots.computeIfAbsent(room.structureId(),k->NativeUpperRoomTemplates.read(level,dungeon,k)).orElse(null);
            if(snapshot==null){
                if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info("HG_PHASE6_UPPER_ROOM_SKIPPED key={} reason=not_reviewed_normal_template",roomKey);
                continue;
            }
            var prepared=DungeonTemplatePlacer.prepare(level,room.structureId(),room.bounds().min(),room.rotation());
            if(!prepared.success()||prepared.template()==null){
                if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info("HG_PHASE6_UPPER_ROOM_SKIPPED key={} reason=template_prepare",roomKey);
                continue;
            }
            var template=prepared.template();var size=snapshot.size();
            if(template.sourceSize().getX()!=size.x()||template.sourceSize().getY()!=size.y()||template.sourceSize().getZ()!=size.z()
                ||!template.worldBounds().min().equals(room.bounds().min())||!template.worldBounds().max().equals(room.bounds().max())){
                if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info("HG_PHASE6_UPPER_ROOM_SKIPPED key={} reason=transform_bounds",roomKey);
                continue;
            }
            surveyRooms.add(new SurveyRoom(roomKey,room,snapshot,template));
        }
        var survey=surveySites(level,instance,protectedPositions,surveyRooms,false);
        if(survey==null)return rejected("duplicate_mineral_column");
        if(survey.blocks()<count){
            // A greedy order can strand capacity (e.g. 21 safe cells for an
            // SS quota of 22). Retry planning, never block writes or admission.
            var retry=surveySites(level,instance,protectedPositions,surveyRooms,true);
            if(retry==null)return rejected("duplicate_retry_mineral_column");
            if(retry.blocks()>survey.blocks())survey=retry;
            LogUtils.getLogger().info("HG_PHASE6_UPPER_CAPACITY_RETRY rank={} instance={} candidates={} quota={}",
                before.pilot().rank(),id,survey.blocks(),count);
        }
        var candidates=survey.sites();
        LogUtils.getLogger().info("HG_PHASE6_UPPER_CAPACITY rank={} instance={} columns={} candidates={} quota={}",
            before.pilot().rank(),id,candidates.size(),survey.blocks(),count);
        var plan=UpperOreOutcropPlan.allocateClusters(instance.seed(),id,threat,candidates.stream()
            .map(s->new UpperOreOutcropPlan.Cluster(s.room(),s.column().stream().map(NativeExpansionOutcrops::cell).toList())).toList());
        if(plan.isEmpty())return result(GateDepositService.Status.DEFERRED,count,0);
        var states=new EnumMap<GateDepositPlan.Metal,BlockState>(GateDepositPlan.Metal.class);
        var byCell=new HashMap<Cell,Site>();for(var site:candidates)for(var p:site.column())byCell.put(cell(p),site);
        for(var p:plan.orElseThrow()){
            var site=byCell.get(p.cell());
            var room=seen.get(site.room());
            if(room==null)return rejected("missing_placed_room_key");
            if(!safe(level,instance,room,protectedPositions,site))return result(GateDepositService.Status.DEFERRED,count,0);
            var key=ResourceLocation.parse(p.metal().oreId());
            if(!BuiltInRegistries.BLOCK.containsKey(key))return rejected("unregistered_ore "+key);
            states.putIfAbsent(p.metal(),BuiltInRegistries.BLOCK.get(key).defaultBlockState());
        }
        var claim=ledger.reserve(id,new GateDepositLedger.Receipt(level.dimension().location().toString(),threat,count));
        if(claim==GateDepositLedger.Claim.ALREADY_RESERVED)return result(GateDepositService.Status.REPLAY,count,0);
        if(claim!=GateDepositLedger.Claim.RESERVED)return result(GateDepositService.Status.LEDGER_UNAVAILABLE,count,0);
        int placed=0;var written=new HashSet<BlockPos>();
        for(var p:plan.orElseThrow()){
            var pos=pos(p.cell());var site=byCell.get(p.cell());
            // If a lower block failed to place, skip its upper blocks too.
            if(!pos.equals(site.pos())&&!written.contains(pos.below()))continue;
            if(loaded(level,pos)&&NativeUpperRoomTemplates.classify(level.getBlockState(pos))==Kind.AIR
                &&level.setBlock(pos,states.get(p.metal()),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE)){
                placed++;written.add(pos.immutable());
            }
        }
        return result(placed==count?GateDepositService.Status.PLACED:GateDepositService.Status.PARTIAL,count,placed);
    }
    /** A planning-only pass. Each chosen layout has its own exclusion sets. */
    private static SurveyResult surveySites(ServerLevel level,DungeonInstanceSavedData.Instance instance,
            List<BlockPos> protectedPositions,List<SurveyRoom> rooms,boolean retry){
        var candidates=new ArrayList<Site>();var ore=new HashSet<BlockPos>();var reserved=new HashSet<BlockPos>();
        for(var input:rooms){
            var room=input.room();var roomKey=input.key();var snapshot=input.snapshot();var template=input.template();
            // Only cache the live predicate during this room's survey. The
            // previously selected rooms and the live world are immutable here.
            var accepted=new HashMap<UpperOreOutcropPlan.Node,Site>();
            var checked=new HashMap<UpperOreOutcropPlan.Node,Boolean>();
            java.util.function.Predicate<UpperOreOutcropPlan.Node> live=node->checked.computeIfAbsent(node,n->{
                var site=transform(roomKey,template,n);
                if(site.column().stream().anyMatch(reserved::contains)||site.footprint().stream().anyMatch(ore::contains)
                    ||ore.stream().anyMatch(p->UpperOreOutcropPlan.near(cell(p),cell(site.pos())))
                    ||!safe(level,instance,room,protectedPositions,site))return false;
                accepted.put(n,site);return true;
            });
            long seed=instance.seed()^instance.id().getMostSignificantBits()^roomKey.hashCode();
            var nodes=retry?UpperOreOutcropPlan.surveyBest(snapshot.size(),snapshot.blocks(),snapshot.exclusions(),seed,live)
                :UpperOreOutcropPlan.survey(snapshot.size(),snapshot.blocks(),snapshot.exclusions(),seed,live);
            if(Boolean.getBoolean("huntersgates.clientSmoke"))LogUtils.getLogger().info(
                "HG_PHASE6_UPPER_LIVE_ROOM key={} retry={} columns={} blocks={}",
                roomKey,retry,nodes.size(),nodes.stream().mapToInt(UpperOreOutcropPlan.Node::height).sum());
            for(var node:nodes){
                var site=accepted.get(node);
                if(site==null||site.column().stream().anyMatch(ore::contains))return null;
                ore.addAll(site.column());candidates.add(site);reserved.addAll(site.footprint());
            }
        }
        return new SurveyResult(List.copyOf(candidates),ore.size());
    }
    /** Geometry identity within one already-validated native instance. */
    public static String placedRoomKey(DungeonInstanceSavedData.PlacedRoom room){
        Objects.requireNonNull(room);
        var b=room.bounds();var min=b.min();var max=b.max();
        return "placed@"+min.getX()+","+min.getY()+","+min.getZ()+":"+max.getX()+","+max.getY()+","+max.getZ();
    }
    private static Site transform(String roomKey,DungeonTemplatePlacer.PreparedTemplate template,UpperOreOutcropPlan.Node node){
        var air=new HashSet<BlockPos>();var floor=new HashSet<BlockPos>();
        for(var p:node.air())air.add(template.transformRelative(pos(p)).immutable());
        for(var p:node.floors())floor.add(template.transformRelative(pos(p)).immutable());
        var column=node.oreCells().stream().map(p->template.transformRelative(pos(p)).immutable()).toList();
        return new Site(roomKey,column.getFirst(),column,Set.copyOf(air),Set.copyOf(floor));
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
        return site.column().stream().allMatch(p->level.getEntitiesOfClass(Entity.class,new AABB(p)).isEmpty());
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
