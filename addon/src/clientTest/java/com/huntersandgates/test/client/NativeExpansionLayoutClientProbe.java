package com.huntersandgates.test.client;

import com.huntersandgates.equipment.GateDepositLedger;
import com.huntersandgates.equipment.NativeExpansionDepositContext;
import com.huntersandgates.equipment.NativeUpperRoomTemplates;
import com.huntersandgates.equipment.UpperOreOutcropPlan;
import com.huntersandgates.equipment.GateDepositPlan;
import com.mojang.logging.LogUtils;
import java.lang.reflect.RecordComponent;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;
import net.solocraft.entity.DatapackGateEntity;

/**
 * Integrated-server-only survey. Real Expansion gate binding and native
 * planner, with the actual loaded S destination. Never generates an
 * instance, writes ore, admits the player, or changes donor rank fields.
 */
public final class NativeExpansionLayoutClientProbe {
    private static final int MAX_ROOMS=512,MAX_CONNECTIONS=1024;
    private static final long SEED=81273L;
    private static final int CAPACITY_SAMPLES=4, SAMPLE_STRIDE=1009;
    private static volatile List<Map<String,Object>> evidence=List.of();
    public static List<Map<String,Object>> evidence(){return evidence;}

    private static Map<String,String> geometry(Object room)throws ReflectiveOperationException{
        // Retain compact IDs, sizes, positions and bounds only. Do not copy
        // full native template data or render/copy its original artwork.
        if(!room.getClass().isRecord())throw new IllegalStateException("Native room preview is not a record");
        var fields=new LinkedHashMap<String,String>();
        for(RecordComponent field:room.getClass().getRecordComponents()){
            Object value=field.getAccessor().invoke(room);
            if(value instanceof ResourceLocation||value instanceof Vec3i||value instanceof Enum<?>
                ||value instanceof Number||value instanceof Boolean
                ||value instanceof DungeonInstanceSavedData.Bounds
                ||value instanceof net.solocraft.dungeon.runtime.DungeonTemplatePlacer.WorldBounds
                ||value instanceof String id&&id.matches("[A-Za-z0-9_.:/-]{1,180}")){
                String text=String.valueOf(value);
                if(text.length()<=240)fields.put(field.getName(),text);
            }
        }
        check(!fields.isEmpty(),"Native room preview exposes actual bounded geometry metadata");
        return Map.copyOf(fields);
    }

    public static void run(ServerPlayer player){
        evidence=List.of();
        var server=player.getServer();
        check(server!=null&&server.isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(server.getWorldData().getLevelName()),
            "Expansion survey is restricted to the disposable integrated test world");
        check(ModList.get().isLoaded("slrdungeons"),"Pinned Dungeon Expansion must actually be loaded");
        var source=player.serverLevel();
        check(source==server.overworld(),"Survey gate source is the existing Overworld test arena");
        var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("sololeveling:dungeon_dimension_s"));
        var target=server.getLevel(key);
        check(target!=null,"Existing loaded SLR S carrier dimension");
        var instances=DungeonInstanceSavedData.get(server);
        var ledger=GateDepositLedger.get(server);
        int beforeInstances=instances.size(),beforeReceipts=ledger.size();
        check(ledger.healthy(),"Existing finite allocation ledger healthy");
        // The original dedicated GameTest lacked this destination entirely.
        // Survey the native planner with a remote origin, not an allocated site.
        BlockPos site=DungeonSiteAllocator.siteFor(DungeonSiteAllocator.MAX_SLOTS-1);
        check(site!=null,"Bounded native layout preview origin");
        var gatePos=new BlockPos(8,81,8);
        var search=new AABB(gatePos).inflate(4);
        check(!source.getBlockState(gatePos.below()).isAir(),"Existing arena support for test-only gates");
        var rows=new ArrayList<Map<String,Object>>();
        try{
            var rankType=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var ranks=rankType.getMethod("fromNumeric",int.class);
            var gates=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
            var open=gates.getMethod("openAt",ServerLevel.class,BlockPos.class,float.class,ResourceLocation.class,rankType);
            var release=gates.getMethod("releaseSite",DatapackGateEntity.class,ServerLevel.class);
            for(var pilot:NativeExpansionDepositContext.pilots()){
                var prior=new HashSet<UUID>();
                for(var gate:source.getEntitiesOfClass(DatapackGateEntity.class,search))prior.add(gate.getUUID());
                UUID gateId;
                List<Map<String,String>> roomGeometry=new ArrayList<>();
                List<Map<String,Object>> oreFaces,capacitySamples;
                int roomCount,connectionCount;
                long requestedSeed=SEED+pilot.threat();
                try{
                    var nativeRank=ranks.invoke(null,pilot.threat());
                    check(nativeRank instanceof Enum<?> rank&&rank.name().equals(pilot.rank()),
                        "Actual Expansion native rank: "+pilot.rank());
                    check((Boolean)open.invoke(null,source,gatePos,0F,pilot.dungeon(),nativeRank),
                        "Actual donor upper-rank gate opens: "+pilot.rank());
                    var created=source.getEntitiesOfClass(DatapackGateEntity.class,search).stream()
                        .filter(g->!prior.contains(g.getUUID())).toList();
                    check(created.size()==1,"Exactly one new native gate: "+pilot.rank());
                    var gate=created.getFirst();
                    gateId=gate.getUUID();
                    var binding=NativeExpansionDepositContext.resolve(gate).orElseThrow(
                        ()->new IllegalStateException("Actual loaded destination eligibility: "+pilot.rank()));
                    check(binding.gateId().equals(gateId)&&binding.pilot().equals(pilot)
                        &&binding.destination().equals(key),"Exact native gate rank, ID and live destination agree");
                    check(!DatapackDungeonGateHandler.isGenerated(gate),"Gate is not generated before survey");
                    var preview=DungeonRuntimeGenerator.simulate(target,pilot.dungeon(),site,requestedSeed);
                    check(preview!=null&&preview.success(),
                        "Actual native layout preview succeeds: "+pilot.rank()+"/"+(preview==null?"null":preview.message()));
                    check(pilot.dungeon().equals(preview.dungeonId()),"Native preview keeps original dungeon identity");
                    var rooms=preview.rooms();var connections=preview.connections();
                    roomCount=rooms.size();connectionCount=connections.size();
                    check(roomCount>0&&roomCount<=MAX_ROOMS&&connectionCount<=MAX_CONNECTIONS,
                        "Native preview uses bounded rooms and connections");
                    for(var room:rooms)roomGeometry.add(geometry(room));
                    oreFaces=ExpansionOreFaceTemplateProbe.run(target,roomGeometry);
                    // Separate template-local capacity diagnostics, independent
                    // of whether the donor's asynchronous admission completes.
                    int capacity=0;
                    for(var room:roomGeometry){
                        if(!"normal".equals(room.get("role")))continue;
                        var structure=ResourceLocation.parse(room.get("structureId"));
                        var snapshot=com.huntersandgates.equipment.NativeUpperRoomTemplates.read(target,pilot.dungeon(),structure).orElse(null);
                        int count=snapshot==null?0:com.huntersandgates.equipment.UpperOreOutcropPlan.survey(
                            snapshot.size(),snapshot.blocks(),snapshot.exclusions(),requestedSeed,n->true).stream().mapToInt(n->n.height()).sum();
                        capacity+=count;
                        LogUtils.getLogger().info("HG_PHASE6_UPPER_TEMPLATE_CAPACITY rank={} structure={} supported={} candidates={}",
                            pilot.rank(),structure,snapshot!=null,count);
                    }
                    LogUtils.getLogger().info("HG_PHASE6_UPPER_TEMPLATE_TOTAL rank={} candidates={} quota={}",
                        pilot.rank(),capacity,com.huntersandgates.equipment.GateDepositPlan.count(pilot.threat()));
                    capacitySamples=capacitySamples(target,pilot,site,requestedSeed,roomGeometry);
                    for(var row:oreFaces)LogUtils.getLogger().info("HG_PHASE6_EXPANSION_ORE_FACES rank={} definition={} template={} size={} status={} candidates={}",
                        pilot.rank(),row.get("definition"),row.get("template"),row.get("size"),row.get("status"),row.get("candidate_count"));
                    check(!DatapackDungeonGateHandler.isGenerated(gate),"Preview cannot mark the gate generated");
                    check(instances.size()==beforeInstances&&ledger.size()==beforeReceipts,
                        "Native preview cannot allocate an instance or ore receipt");
                    LogUtils.getLogger().info("HG_PHASE6_EXPANSION_LAYOUT rank={} dungeon={} dimension={} rooms={} connections={}",
                        pilot.rank(),pilot.dungeon(),target.dimension().location(),roomCount,connectionCount);
                    for(int i=0;i<roomGeometry.size();i++)
                        LogUtils.getLogger().info("HG_PHASE6_EXPANSION_ROOM rank={} index={} fields={}",pilot.rank(),i,roomGeometry.get(i));
                }finally{
                    for(var gate:source.getEntitiesOfClass(DatapackGateEntity.class,search)){
                        if(!prior.contains(gate.getUUID())){
                            try{release.invoke(null,gate,source);}finally{gate.discard();}
                        }
                    }
                }
                check(source.getEntitiesOfClass(DatapackGateEntity.class,search).stream()
                    .allMatch(g->prior.contains(g.getUUID())),"No survey gate remains");
                check(instances.size()==beforeInstances&&ledger.size()==beforeReceipts,
                    "Gate cleanup retains original instance and receipt counts");
                rows.add(Map.ofEntries(
                    Map.entry("rank",pilot.rank()),Map.entry("threat",pilot.threat()),
                    Map.entry("dungeon",pilot.dungeon().toString()),Map.entry("dimension",key.location().toString()),
                    Map.entry("gate_uuid",gateId.toString()),Map.entry("requested_seed",requestedSeed),
                    Map.entry("native_gate_binding",true),Map.entry("destination_loaded",true),
                    Map.entry("native_preview",true),Map.entry("room_count",roomCount),Map.entry("connection_count",connectionCount),
                    Map.entry("room_geometry",List.copyOf(roomGeometry)),Map.entry("ore_face_survey",oreFaces),
                    Map.entry("template_capacity_samples",capacitySamples),
                    Map.entry("instances_unchanged",true),
                    Map.entry("receipts_unchanged",true),Map.entry("gate_removed",true),
                    Map.entry("actual_portal_entry",false),Map.entry("physical_ore_placement",false)));
            }
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Pinned Expansion gate survey API",e);}
        check(rows.size()==3,"All three native upper-rank layouts observed");
        evidence=List.copyOf(rows);
    }
    // A native layout-only survey catches seed-dependent capacity shortfalls
    // without mutating the dungeon, claiming sites, or asserting live placement.
    private static List<Map<String,Object>> capacitySamples(ServerLevel level,NativeExpansionDepositContext.Pilot pilot,
            BlockPos site,long initialSeed,List<Map<String,String>> initialGeometry)throws ReflectiveOperationException{
        var rows=new ArrayList<Map<String,Object>>();
        var snapshots=new HashMap<ResourceLocation,Optional<NativeUpperRoomTemplates.Snapshot>>();
        int quota=GateDepositPlan.count(pilot.threat());
        for(int sample=0;sample<CAPACITY_SAMPLES;sample++){
            long seed=initialSeed+SAMPLE_STRIDE*(long)sample;
            List<Map<String,String>> rooms;
            if(sample==0)rooms=initialGeometry;
            else{
                var preview=DungeonRuntimeGenerator.simulate(level,pilot.dungeon(),site,seed);
                check(preview!=null&&preview.success()&&pilot.dungeon().equals(preview.dungeonId()),
                    "Native capacity preview must succeed: "+pilot.rank()+"/"+seed);
                rooms=new ArrayList<>();
                for(var room:preview.rooms())rooms.add(geometry(room));
            }
            check(!rooms.isEmpty()&&rooms.size()<=UpperOreOutcropPlan.MAX_ROOMS,"Actual allocator room bound");
            int normal=0,supported=0,capacity=0;
            for(var room:rooms){
                if(!"normal".equals(room.get("role")))continue;
                normal++;
                var structure=ResourceLocation.parse(Objects.requireNonNull(room.get("structureId")));
                var snapshot=snapshots.computeIfAbsent(structure,k->NativeUpperRoomTemplates.read(level,pilot.dungeon(),k)).orElse(null);
                if(snapshot==null)continue;
                supported++;
                var nodes=UpperOreOutcropPlan.survey(snapshot.size(),snapshot.blocks(),snapshot.exclusions(),
                    seed^structure.hashCode()^Objects.requireNonNull(room.get("placementKey")).hashCode(),n->true);
                capacity+=nodes.stream().mapToInt(UpperOreOutcropPlan.Node::height).sum();
            }
            boolean enough=capacity>=quota;
            LogUtils.getLogger().info("HG_PHASE6_UPPER_CAPACITY_SAMPLE rank={} seed={} rooms={} normal={} supported={} candidates={} quota={} sufficient={}",
                pilot.rank(),seed,rooms.size(),normal,supported,capacity,quota,enough);
            rows.add(Map.of("seed",seed,"rooms",rooms.size(),"normal_rooms",normal,"supported_rooms",supported,
                "candidate_blocks",capacity,"quota",quota,"sufficient",enough,"live_placement",false));
        }
        return List.copyOf(rows);
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeExpansionLayoutClientProbe(){}
}
