package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonCompletionHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;
import net.solocraft.entity.DatapackGateEntity;

/**
 * Isolate actual native generation and the production outcrop allocator from
 * asynchronous gate admission. The test invokes the post-generation observer
 * explicitly; it cannot substitute for the separate automatic admission proof.
 * Only the disposable integrated smoke world is permitted.
 */
final class NativeUpperGeneratedOreProbe {
    private static final long SEED=81273L;
    private static final BlockPos GATE_POS=new BlockPos(12,81,12);
    private static final int MAX_SITE_CLAIMS=16, SITE_MARGIN=1024;
    private static volatile List<Map<String,Object>> evidence=List.of();
    static List<Map<String,Object>> evidence(){return evidence;}
    static void run(ServerPlayer player){
        evidence=List.of();
        var server=player.getServer();
        check(server!=null&&server.isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(server.getWorldData().getLevelName())
            &&player.serverLevel()==server.overworld(),"Native generated ore probe is restricted to the disposable world");
        var rows=new ArrayList<Map<String,Object>>();
        var usedSites=new ArrayList<BlockPos>();
        for(var pilot:NativeExpansionDepositContext.pilots())rows.add(runPilot(player,pilot,usedSites));
        check(rows.size()==3,"All upper-rank generated outcrop fixtures");
        evidence=List.copyOf(rows);
    }
    private static Map<String,Object> runPilot(ServerPlayer player,NativeExpansionDepositContext.Pilot pilot,List<BlockPos> usedSites){
        var server=player.getServer();var home=player.serverLevel();
        var area=new AABB(GATE_POS).inflate(4);
        var priorGates=new HashSet<UUID>();
        for(var gate:home.getEntitiesOfClass(DatapackGateEntity.class,area))priorGates.add(gate.getUUID());
        var ledger=GateDepositLedger.get(server);var registry=DungeonInstanceSavedData.get(server);
        int priorReceipts=ledger.size(),priorInstances=registry.size();
        var priorInstanceIds=new HashSet<UUID>();
        for(var view:registry.views())priorInstanceIds.add(view.id());
        check(ledger.healthy()&&!home.getBlockState(GATE_POS.below()).isAir(),"Real disposable supported gate site");
        ServerLevel target=null;UUID instanceId=null;
        UUID lease=null;boolean generated=false;
        var rejectedLeases=new ArrayList<UUID>();
        try{
            var rankClass=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var nativeRank=rankClass.getMethod("fromNumeric",int.class).invoke(null,pilot.threat());
            var opener=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
            var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
            var isBound=compat.getMethod("isDungeonBound",ServerPlayer.class);
            check(!(Boolean)isBound.invoke(null,player)&&player.getPersistentData().getString("slr_dungeon_instance").isBlank(),
                "The direct generation fixture must not inherit an admitted player");
            check((Boolean)opener.getMethod("openAt",ServerLevel.class,BlockPos.class,float.class,ResourceLocation.class,rankClass)
                .invoke(null,home,GATE_POS,0F,pilot.dungeon(),nativeRank),"Real native upper gate fixture");
            var created=home.getEntitiesOfClass(DatapackGateEntity.class,area).stream()
                .filter(g->!priorGates.contains(g.getUUID())).toList();
            check(created.size()==1,"Exactly one real upper gate fixture");
            var gate=created.getFirst();
            var binding=NativeExpansionDepositContext.resolve(gate).orElseThrow();
            check(binding.pilot().equals(pilot)&&binding.gateId().equals(gate.getUUID())
                &&!DatapackDungeonGateHandler.isGenerated(gate),"Exact authentic upper gate binding");
            target=server.getLevel(binding.destination());check(target!=null,"Real existing carrier");
            // The public allocator may return a free lease whose planned shell
            // overlaps a still-existing automatic test instance. Reserve rejected
            // candidates temporarily so the native allocator can offer a new site.
            // This is only a disposable direct-generation fixture preflight; the
            // mandatory real gate admission test remains unchanged.
            BlockPos site=null;
            for(int attempt=0;attempt<MAX_SITE_CLAIMS;attempt++){
                var candidateLease=UUID.randomUUID();
                var candidate=DungeonSiteAllocator.claim(target,binding.destination(),candidateLease);
                check(candidate!=null,"Bounded native fixture site availability");
                if(clearSite(candidate,registry,priorInstanceIds,usedSites)){
                    site=candidate;lease=candidateLease;break;
                }
                rejectedLeases.add(candidateLease);
                LogUtils.getLogger().info("HG_PHASE6_UPPER_DIRECT_SITE_REJECT rank={} origin={}",pilot.rank(),candidate);
            }
            check(site!=null,"Find a separated native fixture site without touching an existing instance");
            usedSites.add(site);
            LogUtils.getLogger().info("HG_PHASE6_UPPER_DIRECT_SITE rank={} origin={}",pilot.rank(),site);
            // No explicit chunk preparation or block inspection before the
            // production observer. Native generation alone owns room creation.
            var result=DungeonRuntimeGenerator.generate(target,pilot.dungeon(),site,SEED+pilot.threat(),List.of(player),null);
            generated=true;
            check(result.success()&&result.instanceId()!=null,"Actual upper generation succeeds: "+pilot.rank()+"/"+result.message());
            check(!priorInstanceIds.contains(result.instanceId()),"Never take ownership of an existing native instance");
            instanceId=result.instanceId();
            var instance=registry.getInstance(instanceId).orElseThrow();
            check(NativeGateDepositContext.matchesGeneration(instance,result)&&instance.dungeonId().equals(pilot.dungeon())
                &&instance.participants().equals(Set.of(player.getUUID()))&&instance.createdGameTime()==target.getGameTime(),
                "Exact fresh native generation contract");
            check(ledger.size()==priorReceipts&&!ledger.contains(instanceId),"Unrelated direct native generator does not auto-grant upper ores");
            var definitions=new TreeMap<String,Integer>();var placedKeys=new HashSet<String>();
            for(var room:instance.rooms()){
                definitions.merge(room.roomId(),1,Integer::sum);
                check(placedKeys.add(NativeExpansionOutcrops.placedRoomKey(room)),"Exact native placed geometry has distinct identity");
            }
            LogUtils.getLogger().info("HG_PHASE6_UPPER_PLACED_IDENTITIES rank={} definitions={} placedRooms={}",
                pilot.rank(),definitions,placedKeys.size());
            NativeExpansionOutcrops.generated(gate,binding,target,pilot.dungeon(),List.of(player),result);
            var receipt=ledger.receipt(instanceId).orElseThrow(()->new IllegalStateException("Upper allocator did not reserve "+pilot.rank()));
            check(receipt.nativeThreat()==pilot.threat()&&receipt.plannedBlocks()==GateDepositPlan.count(pilot.threat())
                &&receipt.dimension().equals(target.dimension().location().toString())&&ledger.size()==priorReceipts+1,
                "One exact upper-rank receipt");
            var ores=count(target,instance);
            var confirmed=ledger.confirmedPlacements(instanceId).orElseThrow();
            check(confirmed.size()==receipt.plannedBlocks()&&confirmed.stream().allMatch(p->ores.get(p.metal()).contains(
                new BlockPos(p.cell().x(),p.cell().y(),p.cell().z()))),"Each exact upper witness matches a real placed ore");
            check(NativeGateDepositContext.observedOreCells(target,instanceId).equals(confirmed)
                &&NativeGateDepositContext.originalOreCandidates(target,instanceId).equals(confirmed),
                "Loaded native survey and original candidates match the complete upper witness");
            var expected=new EnumMap<GateDepositPlan.Metal,Integer>(GateDepositPlan.Metal.class);
            for(var q:GateDepositPlan.quotas(pilot.threat()))expected.put(q.metal(),q.count());
            var before=new LinkedHashMap<String,Integer>();var after=new LinkedHashMap<String,Integer>();
            var removed=new ArrayList<BlockPos>();
            for(var metal:GateDepositPlan.Metal.values()){
                var positions=ores.get(metal);int n=expected.getOrDefault(metal,0);
                check(positions.size()==n,"Exact physical generated "+pilot.rank()+" "+metal+" count="+positions.size()+" expected="+n);
                if(n==0)continue;
                before.put(metal.oreId(),n);
                var pos=positions.getFirst();var state=target.getBlockState(pos);
                var pickaxe=new ItemStack(Items.DIAMOND_PICKAXE);
                var drops=Block.getDrops(state,target,pos,null,null,pickaxe);
                check(pickaxe.isCorrectToolForDrops(state)&&drops.size()==1&&drops.getFirst().getCount()==1
                    &&drops.getFirst().is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId()))),"Actual native ore loot "+metal);
                check(target.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS),"Test-only simulated extraction of one counted ore");
                removed.add(pos);
            }
            // Replay the exact same fresh generation result before the tick changes.
            NativeExpansionOutcrops.generated(gate,binding,target,pilot.dungeon(),List.of(player),result);
            var remaining=count(target,instance);
            check(ledger.confirmedPlacements(instanceId).filter(confirmed::equals).isPresent()
                &&NativeGateDepositContext.observedOreCells(target,instanceId).size()==confirmed.size()-removed.size(),
                "Exact saved upper placement evidence remains immutable while the live survey depletes");
            for(var q:GateDepositPlan.quotas(pilot.threat())){
                check(remaining.get(q.metal()).size()==q.count()-1,"Replay cannot refill "+q.metal());
                after.put(q.metal().oreId(),q.count()-1);
            }
            for(var pos:removed)check(target.getBlockState(pos).isAir(),"Previously extracted cell stays empty");
            var originalRemaining=NativeGateDepositContext.originalOreCandidates(target,instanceId);
            check(originalRemaining.size()==confirmed.size()-removed.size(),"Native mutation retires removed original ore");
            for(var pos:removed){
                var witness=confirmed.stream().filter(p->new BlockPos(p.cell().x(),p.cell().y(),p.cell().z()).equals(pos)).findFirst().orElseThrow();
                var ore=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(witness.metal().oreId()));
                check(target.setBlock(pos,ore.defaultBlockState(),Block.UPDATE_CLIENTS),"Replace with identical ore in disposable fixture");
            }
            check(NativeGateDepositContext.observedOreCells(target,instanceId).equals(confirmed)
                &&NativeGateDepositContext.originalOreCandidates(target,instanceId).equals(originalRemaining),
                "Identical replacement is historical only, never a revived original candidate");
            for(var pos:removed)target.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
            check(ledger.size()==priorReceipts+1&&ledger.receipt(instanceId).filter(receipt::equals).isPresent()
                &&!DatapackDungeonGateHandler.isGenerated(gate)&&!instance.completed()&&player.serverLevel()==home,
                "Replay does not duplicate receipt, enter the gate, or complete the dungeon");
            LogUtils.getLogger().info("HG_PHASE6_UPPER_DIRECT_PHYSICAL rank={} instance={} counts={} remaining={} replayBlocked=true",
                pilot.rank(),instanceId,before,after);
            return Map.ofEntries(Map.entry("rank",pilot.rank()),Map.entry("dungeon",pilot.dungeon().toString()),
                Map.entry("dimension",target.dimension().location().toString()),Map.entry("gate_uuid",gate.getUUID().toString()),
                Map.entry("instance_uuid",instanceId.toString()),Map.entry("native_generator",true),
                Map.entry("explicit_observer",true),Map.entry("automatic_gate_entry",false),Map.entry("actual_survival_break",false),
                Map.entry("ore_counts",Map.copyOf(before)),Map.entry("remaining_ores",Map.copyOf(after)),
                Map.entry("native_loot_types_checked",removed.size()),Map.entry("one_receipt",true),Map.entry("no_refill",true));
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned direct upper fixture API",failure);}
        finally{
            try{
                if(instanceId!=null&&target!=null){
                    var instance=registry.getInstance(instanceId).orElse(null);
                    if(instance!=null){
                        for(var encounter:instance.encounters())for(var id:encounter.trackedMobs()){
                            var mob=target.getEntity(id);if(mob!=null)mob.discard();
                        }
                    }
                    ProceduralDungeonCompletionHandler.discardMatchingReturnPortals(target,instanceId,"");
                    registry.remove(instanceId);registry.setDirty();
                    DungeonSiteAllocator.releaseAll(target,instanceId);
                }
                // Keep the fixture's own lease for any generated geometry
                // until the disposable world is deleted; never recycle dirty
                // multi-room sites into the subsequent real admission tests.
                if(target!=null){
                    for(var rejected:rejectedLeases)DungeonSiteAllocator.releaseAll(target,rejected);
                    if(lease!=null&&!generated)DungeonSiteAllocator.releaseAll(target,lease);
                }
                check(registry.size()==priorInstances,"Remove only our generated test instance");
                var binding=player.getPersistentData().getString("slr_dungeon_instance");
                var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
                var isBound=compat.getMethod("isDungeonBound",ServerPlayer.class);
                if((Boolean)isBound.invoke(null,player)||!binding.isBlank()){
                    check(instanceId!=null&&(binding.isBlank()||binding.equals(instanceId.toString())),
                        "Only our retired test binding may be released");
                    compat.getMethod("unbindFromDungeon",ServerPlayer.class).invoke(null,player);
                }
                check(!(Boolean)isBound.invoke(null,player)&&player.getPersistentData().getString("slr_dungeon_instance").isBlank(),
                    "Direct generation fixture leaves the entrant unbound");
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Native generated fixture cleanup",failure);}
            finally{
                try{
                    var opener=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
                    var release=opener.getMethod("releaseSite",DatapackGateEntity.class,ServerLevel.class);
                    for(var gate:home.getEntitiesOfClass(DatapackGateEntity.class,area)){
                        if(!priorGates.contains(gate.getUUID()))try{release.invoke(null,gate,home);}finally{gate.discard();}
                    }
                }catch(ReflectiveOperationException failure){throw new IllegalStateException("Native test gate cleanup",failure);}
            }
        }
    }
    private static boolean clearSite(BlockPos candidate,DungeonInstanceSavedData registry,Set<UUID> prior,List<BlockPos> used){
        for(var site:used)
            if(Math.abs((long)site.getX()-candidate.getX())<=SITE_MARGIN&&Math.abs((long)site.getZ()-candidate.getZ())<=SITE_MARGIN)return false;
        for(var id:prior){
            var instance=registry.getInstance(id).orElseThrow();
            // Conservative cross-dimension exclusion is deliberate in this small
            // test world; native generation still performs its own exact checks.
            for(var room:instance.rooms()){
                var b=room.bounds();
                if((long)candidate.getX()>=(long)b.min().getX()-SITE_MARGIN
                    &&(long)candidate.getX()<=(long)b.max().getX()+SITE_MARGIN
                    &&(long)candidate.getZ()>=(long)b.min().getZ()-SITE_MARGIN
                    &&(long)candidate.getZ()<=(long)b.max().getZ()+SITE_MARGIN)return false;
            }
        }
        return true;
    }
    private static Map<GateDepositPlan.Metal,List<BlockPos>> count(ServerLevel target,DungeonInstanceSavedData.Instance instance){
        var result=new EnumMap<GateDepositPlan.Metal,List<BlockPos>>(GateDepositPlan.Metal.class);
        var blocks=new HashMap<Block,GateDepositPlan.Metal>();
        for(var m:GateDepositPlan.Metal.values()){
            result.put(m,new ArrayList<>());blocks.put(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(m.oreId())),m);
        }
        var seen=new HashSet<BlockPos>();
        for(var room:instance.rooms()){
            var b=room.bounds();check((long)b.sizeX()*b.sizeY()*b.sizeZ()<=UpperOreFaceSurvey.MAX_VOLUME,"Bounded generated inspection");
            for(var mutable:BlockPos.betweenClosed(b.min(),b.max())){
                var p=mutable.immutable();var metal=blocks.get(target.getBlockState(p).getBlock());
                if(metal!=null){
                    check(seen.add(p)&&NativeUpperRoomTemplates.approvedDefinition(instance.dungeonId(),room.structureId()).isPresent(),
                        "Exact nonoverlapping approved normal room ore");
                    result.get(metal).add(p);
                }
            }
        }
        return result;
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeUpperGeneratedOreProbe(){}
}
