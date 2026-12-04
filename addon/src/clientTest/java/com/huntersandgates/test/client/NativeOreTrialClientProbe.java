package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;

/** Real native generation at cold allocated sites in the disposable smoke world. */
public final class NativeOreTrialClientProbe {
    private static final int MAX_SITE_CANDIDATES=16;
    private static volatile Map<String,Object> evidence=Map.of();
    public static Map<String,Object> evidence(){return evidence;}

    public static void run(ServerPlayer player){
        evidence=Map.of();
        var server=player.getServer();
        check(server!=null&&server.isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(server.getWorldData().getLevelName()),
            "Cold-site cleanup is restricted to the disposable client-smoke world");
        var results=new ArrayList<Map<String,Object>>();
        for(var trial:NativeOreTrial.trials())results.add(runTrial(player,trial));
        check(results.size()==5,"Exactly five authored D-S trials generated");
        // Keep existing D-pilot evidence keys for downstream diagnostics.
        var combined=new LinkedHashMap<String,Object>(results.getFirst());
        combined.put("ranked_trials",List.copyOf(results));
        combined.put("all_five_ranked_trials_generated",true);
        evidence=Map.copyOf(combined);
    }
    private static Map<String,Object> runTrial(ServerPlayer player,NativeOreTrial.Trial trial){
        var server=player.getServer();
        check(server!=null&&server.isSameThread(),"Native trial executes on server thread");
        var dimension=ResourceKey.create(Registries.DIMENSION,trial.dimension());
        var level=server.getLevel(dimension);
        check(level!=null&&NativeOreTrial.definitionMatches(trial),"Native dimension and authored definition: "+trial.rank());
        var leases=new ArrayList<UUID>();
        var registry=DungeonInstanceSavedData.get(level);
        var size=trial.layout().size();
        BlockPos site=null;
        UUID generatedId=null;
        boolean generationAttempted=false;
        try{
            // claim() does not load chunks. Keep rejected leases: releasing a hot
            // candidate here would let the allocator select the same lowest slot.
            for(int attempt=0;attempt<MAX_SITE_CANDIDATES;attempt++){
                var lease=UUID.randomUUID();
                leases.add(lease);
                var candidate=DungeonSiteAllocator.claim(level,dimension,lease);
                if(candidate!=null&&coldSite(level,candidate,size)){
                    site=candidate.immutable();
                    break;
                }
            }
            check(site!=null,"Cold native site within the bounded allocator search: "+trial.rank());
            check(coldSite(level,site,size),"Template, shell and one-chunk margin remain unloaded before generation");
            // No getChunk, block-state or block-entity read may precede native generation.
            // Null matches native gate admission: the authored definition chooses its level.
            generationAttempted=true;
            var result=DungeonRuntimeGenerator.generate(level,trial.dungeon(),site,81273L+trial.threat(),List.of(player),null);
            generatedId=result.instanceId();
            check(result.success()&&result.instanceId()!=null,"Actual native generator succeeded: "+trial.rank()+" "+result.message());
            var instance=registry.getInstance(generatedId).orElseThrow();
            check(NativeGateDepositContext.matchesGeneration(instance,result)
                &&instance.participants().contains(player.getUUID())&&instance.rooms().size()==1
                &&instance.effectiveLevel()==trial.level(),"Native generation owns instance, participant, room and effective level");
            check(instance.encounters().size()==2&&instance.encounters().stream().filter(e->e.boss()).count()==1
                &&instance.encounters().stream().mapToInt(e->e.markers().size()).sum()==3,
                "Native generator persisted two normal and one boss marker");
            var first=instance.encounters().stream().filter(e->!e.boss()).findFirst().orElseThrow();
            var last=instance.encounters().stream().filter(e->e.boss()).findFirst().orElseThrow();
            check(first.sequenced()&&last.sequenced()&&first.sequenceKey().equals(last.sequenceKey())
                &&first.sequenceOrder()==0&&last.sequenceOrder()==1&&last.delayTicks()==20
                &&first.triggerBounds().isPresent()&&trial.normalPool().equals(first.poolId())
                &&trial.bossPool().equals(last.poolId()),"Actual native saved wave sequence and intended pools");
            var room=instance.rooms().getFirst();
            check(room.structureId().equals(trial.layout().template()),"Exact rank-specific authored template");
            var authored=NativeMineGallery.resolve(level,room).orElseThrow();
            check(authored.cells().size()==32,"Exact authored ore faces");
            var expected=new EnumMap<GateDepositPlan.Metal,Integer>(GateDepositPlan.Metal.class);
            for(var quota:GateDepositPlan.quotas(trial.threat()))expected.put(quota.metal(),quota.count());
            var oreCounts=new LinkedHashMap<String,Integer>();
            var extracted=new LinkedHashMap<BlockPos,Block>();
            // No call to NativeMineGallery.afterGeneration preceded these assertions.
            // Count all nine first-party ore types, including forbidden higher-tier ores.
            for(var metal:GateDepositPlan.Metal.values()){
                var oreId=ResourceLocation.parse(metal.oreId());
                var rawId=ResourceLocation.parse(metal.rawId());
                check(BuiltInRegistries.BLOCK.containsKey(oreId)&&BuiltInRegistries.ITEM.containsKey(rawId),"Registered ore and raw material");
                var ore=BuiltInRegistries.BLOCK.get(oreId);
                var positions=authored.cells().stream().filter(pos->level.getBlockState(pos).is(ore)).toList();
                int count=expected.getOrDefault(metal,0);
                check(positions.size()==count,trial.rank()+" automatic "+metal+" quota: expected "+count+", found "+positions.size());
                if(count==0)continue;
                oreCounts.put(metal.oreId(),count);
                var pos=positions.getFirst();
                var tool=new ItemStack(metal==GateDepositPlan.Metal.ARGENTITE||metal==GateDepositPlan.Metal.MITHRIL
                    ?Items.IRON_PICKAXE:Items.DIAMOND_PICKAXE);
                var state=level.getBlockState(pos);
                check(tool.isCorrectToolForDrops(state),"Correct native mining tool for "+metal);
                var drops=Block.getDrops(state,level,pos,null,null,tool);
                check(drops.size()==1&&drops.getFirst().getCount()==1
                    &&drops.getFirst().is(BuiltInRegistries.ITEM.get(rawId)),"Actual raw material loot for "+metal);
                check(level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS),"Remove one extracted block");
                extracted.put(pos,ore);
            }
            int total=oreCounts.values().stream().mapToInt(Integer::intValue).sum();
            check(total==GateDepositPlan.count(trial.threat()),"Complete finite native rank budget");
            var ledger=GateDepositLedger.get(server);
            var receipt=ledger.receipt(generatedId).orElseThrow();
            check(receipt.nativeThreat()==trial.threat()&&receipt.plannedBlocks()==total
                &&receipt.dimension().equals(trial.dimension().toString()),"Correct native ranked allocation receipt");
            var confirmed=ledger.confirmedPlacements(generatedId).orElseThrow();
            check(confirmed.size()==total&&confirmed.stream().allMatch(p->authored.cells().contains(
                new BlockPos(p.cell().x(),p.cell().y(),p.cell().z()))),"Exact witnessed original authored placement cells");
            var remainingWitness=com.huntersandgates.equipment.NativeGateDepositContext.observedOreCells(level,generatedId);
            check(remainingWitness.size()==total-extracted.size(),"Loaded native survey reflects actual physical extraction");
            check(com.huntersandgates.equipment.NativeGateDepositContext.originalOreCandidates(level,generatedId).equals(remainingWitness),
                "Ordinary generator original candidates retire with physical extraction");
            NativeOreTrial.generated(level,trial.dungeon(),result);
            check(ledger.confirmedPlacements(generatedId).filter(confirmed::equals).isPresent(),
                "Generation replay cannot amend exact placement evidence");
            check(extracted.keySet().stream().allMatch(p->level.getBlockState(p).isAir()),"Replay cannot refill any extracted block");
            for(var entry:expected.entrySet()){
                var ore=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(entry.getKey().oreId()));
                long remaining=authored.cells().stream().filter(p->level.getBlockState(p).is(ore)).count();
                check(remaining==entry.getValue()-1,"Remaining finite ore after replay: "+entry.getKey());
            }
            // Run only after cold generation, loot and replay checks: spawn initialization
            // must not prepare chunks on behalf of the automatic deposit observer.
            var spawnFit=RankedGallerySpawnProbe.run(level,trial,instance);
            return Map.ofEntries(
                Map.entry("definition",trial.dungeon().toString()),Map.entry("dimension",trial.dimension().toString()),
                Map.entry("native_generator",true),Map.entry("rank",trial.rank().name()),Map.entry("native_rank",trial.threat()),
                Map.entry("cold_site_before_generation",true),Map.entry("explicit_level_override",false),
                Map.entry("template",trial.layout().template().toString()),Map.entry("structure_size",List.of(size.getX(),size.getY(),size.getZ())),
                Map.entry("effective_level",result.effectiveLevel()),Map.entry("encounters",2),Map.entry("spawn_markers",3),
                Map.entry("automatic_ore_blocks",total),Map.entry("ore_counts",Map.copyOf(oreCounts)),
                Map.entry("native_loot_types_checked",extracted.size()),Map.entry("no_refill",true),
                Map.entry("native_spawn_fit",spawnFit),Map.entry("actual_portal_entry",false));
        }finally{
            try{
                if(generatedId!=null){
                    var instance=registry.getInstance(generatedId).orElse(null);
                    if(instance!=null)for(var encounter:instance.encounters())
                        for(UUID mob:encounter.trackedMobs()){
                            var entity=level.getEntity(mob);
                            if(entity!=null)entity.discard();
                        }
                    registry.remove(generatedId);registry.setDirty();
                    DungeonSiteAllocator.releaseAll(level,generatedId);
                }
                if(generationAttempted&&site!=null){
                    // The Gradle clientSmoke profile deletes this world before every run;
                    // the pinned D-S dimensions are flat air. We can clear this owned
                    // template plus reviewed shell margin without warming it for a snapshot.
                    // Never reuse this cleanup for existing worlds or unreviewed datapack
                    // origin/shell overrides: wider shells would escape these fixed bounds.
                    for(BlockPos pos:BlockPos.betweenClosed(site.offset(-2,-2,-2),
                            site.offset(size.getX()+1,size.getY()+1,size.getZ()+1)))
                        level.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
                }
            }finally{
                for(UUID lease:leases)DungeonSiteAllocator.releaseAll(level,lease);
            }
        }
    }
    private static boolean coldSite(ServerLevel level,BlockPos site,Vec3i size){
        int minX=((site.getX()-2)>>4)-1,minZ=((site.getZ()-2)>>4)-1;
        int maxX=((site.getX()+size.getX()+1)>>4)+1,maxZ=((site.getZ()+size.getZ()+1)>>4)+1;
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
            if(level.getChunkSource().getChunkNow(x,z)!=null)return false;
        return true;
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeOreTrialClientProbe(){}
}
