package com.huntersandgates.test.client;

import com.huntersandgates.equipment.*;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;

/** Exact real native gate admission, finite ore counts and survival mining, disposable world only. */
final class NativeExpansionOutcropClientProbe {
    // Separate arena sites avoid competing with the prior still-owned native gate.
    private static final Map<String,BlockPos> GATE_POSITIONS=Map.of(
        "SS",new BlockPos(8,81,8),"NATIONAL",new BlockPos(-8,81,24),"GOD",new BlockPos(8,81,40));
    private static Fixture active;
    private static long requestAt,lastProgressTick;
    private static String lastProgress="";
    private static Exit pendingExit;
    private record Exit(Fixture fixture,Map<String,Object> row,long deadline){}
    private static volatile List<Map<String,Object>> evidence=List.of();
    static List<Map<String,Object>> evidence(){return evidence;}
    private static final int MAX_RETAINED_ROOMS=256;
    private record SavedWorld(String root,String name,long seed){}
    private record FootprintRun(UUID id,SavedWorld world){}
    record RoomFootprint(String dimension,UUID instance,BlockPos min,BlockPos max){}
    private static volatile FootprintRun footprintRun;
    private static volatile List<RoomFootprint> retainedRooms=List.of();
    private static volatile Set<String> retainedRanks=Set.of();

    private static SavedWorld savedWorld(ServerPlayer player){
        var server=player.getServer();
        check(server!=null&&server.isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(server.getWorldData().getLevelName()),
            "Native footprint custody is restricted to the original disposable smoke world");
        return new SavedWorld(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString(),
            server.getWorldData().getLevelName(),server.overworld().getSeed());
    }
    private static void beginFootprintRank(ServerPlayer player,String rank){
        var world=savedWorld(player);
        // SS is the first original automatic-entry fixture in this client run.
        // Save/rejoin replaces the server objects, not this run's saved-world identity.
        if("SS".equals(rank)){
            retainedRooms=List.of();retainedRanks=Set.of();
            footprintRun=new FootprintRun(UUID.randomUUID(),world);
        }else check(footprintRun!=null&&footprintRun.world().equals(world),
            "Upper native footprints remain in the original saved-world run");
    }
    private static void retainRooms(ServerPlayer player,String rank,List<RoomFootprint> rooms){
        check(footprintRun!=null&&footprintRun.world().equals(savedWorld(player))&&!retainedRanks.contains(rank),
            "Retain each actual native rank footprint once in its original world");
        check(retainedRooms.size()+rooms.size()<=MAX_RETAINED_ROOMS,"Bounded original native room footprints");
        var all=new ArrayList<>(retainedRooms);all.addAll(rooms);retainedRooms=List.copyOf(all);
        var ranks=new HashSet<>(retainedRanks);ranks.add(rank);retainedRanks=Set.copyOf(ranks);
    }
    static List<RoomFootprint> retainedNativeRooms(ServerPlayer player){
        check(footprintRun!=null&&footprintRun.world().equals(savedWorld(player))
            &&retainedRanks.equals(Set.of("SS","NATIONAL","GOD")),
            "Live trials retain all three original native footprints across saved-world rejoin");
        return retainedRooms;
    }
    private record Fixture(NativeExpansionDepositContext.Pilot pilot,ServerLevel home,Vec3 position,float yaw,float pitch,
                           ItemStack held,DatapackGateEntity gate,Method unbind,Method isBound,NativeUpperRaidFixture raid,int priorReceipts,Set<UUID> priorInstances,long deadline){}
    static void begin(ServerPlayer player,String rank){
        var server=player.getServer();
        check(server!=null&&server.isSameThread()&&Boolean.getBoolean("huntersgates.clientSmoke")
            &&"hunters-gates-client-smoke".equals(server.getWorldData().getLevelName()),"Upper outcrop disposable test only");
        check(active==null&&pendingExit==null&&player.serverLevel()==server.overworld()&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Unbound survival entrant");
        var pilot=NativeExpansionDepositContext.pilots().stream().filter(p->p.rank().equals(rank)).findFirst().orElseThrow();
        check(evidence.stream().noneMatch(r->rank.equals(r.get("rank"))),"Rank tested once");
        beginFootprintRank(player,rank);
        var home=player.serverLevel();var gatePos=Objects.requireNonNull(GATE_POSITIONS.get(rank));
        var area=new AABB(gatePos).inflate(4);
        var prior=new HashSet<UUID>();for(var gate:home.getEntitiesOfClass(DatapackGateEntity.class,area))prior.add(gate.getUUID());
        NativeUpperRaidFixture raid=null;
        try{
            var rankClass=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var nativeRank=rankClass.getMethod("fromNumeric",int.class).invoke(null,pilot.threat());
            var opener=Class.forName("fr.saruki.slrdungeons.compat.solocraft.GateOpener");
            var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
            var unbind=compat.getMethod("unbindFromDungeon",ServerPlayer.class);
            var isBound=compat.getMethod("isDungeonBound",ServerPlayer.class);
            // The preceding D-S acquisition fixture deliberately teleports
            // out instead of going through the real return portal. Expansion's
            // own gate-click handler repairs adrift binding in the Overworld.
            // Exercise that public native path, not an NBT or capability write.
            boolean stale=(Boolean)isBound.invoke(null,player);
            String previousBinding=player.getPersistentData().getString("slr_dungeon_instance");
            if(stale||!previousBinding.isBlank()){
                if(!previousBinding.isBlank()){
                    var previousId=UUID.fromString(previousBinding);
                    check(DungeonInstanceSavedData.get(server).getInstance(previousId).isEmpty(),
                        "Refuse to clear an existing native instance belonging to another test");
                }
                var recovery=Class.forName("fr.saruki.slrdungeons.dungeon.access.DungeonBinding");
                recovery.getMethod("releaseForGateClick",ServerPlayer.class).invoke(null,player);
                // releaseForGateClick can defer while its adrift timer settles.
                // The preceding fixture has already retired the identified
                // instance, so explicit public native unbinding is safe here.
                boolean deferred=(Boolean)isBound.invoke(null,player)
                    ||!player.getPersistentData().getString("slr_dungeon_instance").isBlank();
                if(deferred)unbind.invoke(null,player);
                LogUtils.getLogger().info("HG_PHASE6_UPPER_BINDING_RECOVERY previous={} deferred={} boundAfter={}",
                    previousBinding,deferred,isBound.invoke(null,player));
            }
            check(!(Boolean)isBound.invoke(null,player)&&player.getPersistentData().getString("slr_dungeon_instance").isBlank(),
                "Native public recovery cleared only stale fixture binding");
            LogUtils.getLogger().info("HG_PHASE6_UPPER_ENTRY_READY rank={} staleBinding={} clean=true",rank,stale);
            check(!home.getBlockState(gatePos.below()).isAir(),"Existing supported arena gate site");
            check((Boolean)opener.getMethod("openAt",ServerLevel.class,BlockPos.class,float.class,ResourceLocation.class,rankClass)
                .invoke(null,home,gatePos,0F,pilot.dungeon(),nativeRank),"Native gate opens");
            var gates=home.getEntitiesOfClass(DatapackGateEntity.class,area).stream().filter(g->!prior.contains(g.getUUID())).toList();
            check(gates.size()==1,"One new native gate");
            var gate=gates.getFirst();
            check(NativeExpansionDepositContext.resolve(gate).filter(b->b.pilot().equals(pilot)).isPresent(),"Real eligible gate");
            var previous=new HashSet<UUID>();for(var view:DungeonInstanceSavedData.get(server).views())previous.add(view.id());
            raid=NativeUpperRaidFixture.prepare(player,rankClass,compat);
            active=new Fixture(pilot,home,player.position(),player.getYRot(),player.getXRot(),player.getMainHandItem().copy(),
                gate,unbind,isBound,raid,GateDepositLedger.get(server).size(),Set.copyOf(previous),home.getGameTime()+1200);
            player.connection.teleport(gatePos.getX()+.5,gatePos.getY(),gatePos.getZ()-1.5,0,0);
            // Allow the player's actual client movement and server ticks to
            // settle before asking the native gate to accept a raid.
            requestAt=home.getGameTime()+10;lastProgressTick=-1;lastProgress="";
            LogUtils.getLogger().info("HG_PHASE6_UPPER_GATE_OPEN rank={} gate={}",rank,gate.getUUID());
        }catch(ReflectiveOperationException|RuntimeException|Error failure){
            if(active!=null){try{abort(player);}catch(RuntimeException suppressed){failure.addSuppressed(suppressed);}}
            else if(raid!=null)raid.restore(player);
            throw new IllegalStateException("Pinned native admission API",failure);
        }
    }
    static boolean awaitPrompt(ServerPlayer player){
        var f=Objects.requireNonNull(active,"Native upper entry fixture");
        try{
            check(f.home().getGameTime()<=f.deadline(),"Timed out reaching upper gate");
            check(player.serverLevel()==f.home()&&!f.gate().isRemoved(),"Fresh native gate and player remain in the source level");
            if(f.home().getGameTime()<requestAt||player.distanceToSqr(f.gate())>16)return false;
            var rankClass=Class.forName("fr.saruki.slrdungeons.api.DungeonRank");
            var nativeRank=rankClass.getMethod("fromNumeric",int.class).invoke(null,f.pilot().threat());
            f.raid().prompt(player,f.gate(),f.pilot().threat(),nativeRank,rankClass);
            requestAt=f.home().getGameTime()+5;
            return true;
        }catch(ReflectiveOperationException|RuntimeException|Error failure){
            try{abort(player);}catch(RuntimeException suppressed){failure.addSuppressed(suppressed);}
            throw new IllegalStateException("Actual upper gate prompt",failure);
        }
    }
    static boolean awaitConfirmation(ServerPlayer player){
        var f=Objects.requireNonNull(active,"Native upper entry fixture");
        try{
            check(f.home().getGameTime()<=f.deadline(),"Timed out confirming upper gate");
            check(player.serverLevel()==f.home()&&!f.gate().isRemoved(),"Original native gate remains available");
            if(f.home().getGameTime()<requestAt||player.distanceToSqr(f.gate())>16)return false;
            f.raid().confirm(player,f.gate(),f.pilot().threat());
            LogUtils.getLogger().info("HG_PHASE6_UPPER_ENTRY_REQUEST rank={} gate={} generated={} generating={} bound={}",
                f.pilot().rank(),f.gate().getUUID(),DatapackDungeonGateHandler.isGenerated(f.gate()),
                f.gate().getPersistentData().getBoolean("slr_datapack_gate_generating"),f.isBound().invoke(null,player));
            return true;
        }catch(ReflectiveOperationException|RuntimeException|Error failure){
            try{abort(player);}catch(RuntimeException suppressed){failure.addSuppressed(suppressed);}
            throw new IllegalStateException("Actual upper gate confirmation",failure);
        }
    }
    private static String entryProgress(ServerPlayer player,Fixture f){
        var progress=com.nexshey.huntersociety.compat.DungeonExpansionCompatibility.entryProgress(player,f.gate());
        String summary="state="+progress.state()+" generating="+progress.generating()
            +" generated="+progress.generated()+" instance="+progress.instanceId()
            +" playerBound="+progress.playerBoundToInstance()+" raidActive="+NativeUpperRaidFixture.hasRaid(player)
            +" raidEntered="+NativeUpperRaidFixture.confirmed(player,f.gate())+" feedback="+progress.feedback();
        long now=f.home().getGameTime();
        if(!summary.equals(lastProgress)||lastProgressTick<0||now-lastProgressTick>=100){
            LogUtils.getLogger().info("HG_PHASE6_UPPER_ENTRY_PROGRESS rank={} tick={} {}",f.pilot().rank(),now,summary);
            lastProgress=summary;lastProgressTick=now;
        }
        return summary;
    }
    static boolean awaitAndMine(ServerPlayer player){
        var f=Objects.requireNonNull(active,"Native upper entry fixture");
        try{
            String progress=entryProgress(player,f);
            check(f.home().getGameTime()<=f.deadline(),"Native gate entry timed out: "+f.pilot().rank()
                +" "+progress+" dimension="+player.serverLevel().dimension().location()
                +" binding="+player.getPersistentData().getString("slr_dungeon_instance"));
            check(NativeUpperRaidFixture.hasRaid(player),"Native Society rejected or retired pending entry: "+progress);
            if(player.serverLevel()==f.home()||!DatapackDungeonGateHandler.isGenerated(f.gate())
                ||!NativeUpperRaidFixture.confirmed(player,f.gate()))return false;
            var level=player.serverLevel();
            check(level.dimension().location().equals(ResourceLocation.parse("sololeveling:dungeon_dimension_s")),"Native entry reached S carrier");
            var id=UUID.fromString(player.getPersistentData().getString("slr_dungeon_instance"));
            check(!f.priorInstances().contains(id)&&id.toString().equals(f.gate().getPersistentData().getString("slr_datapack_gate_instance")),
                "Exact fresh native gate/instance binding");
            var instance=DungeonInstanceSavedData.get(level).getInstance(id).orElseThrow();
            check(instance.dungeonId().equals(f.pilot().dungeon())&&instance.participants().contains(player.getUUID())&&!instance.completed(),
                "Native participant and instance identity");
            var ledger=GateDepositLedger.get(level.getServer());
            var receipt=ledger.receipt(id).orElseThrow(()->new IllegalStateException("Missing automatic upper ore receipt: "+f.pilot().rank()));
            check(ledger.size()==f.priorReceipts()+1&&receipt.nativeThreat()==f.pilot().threat()
                &&receipt.plannedBlocks()==GateDepositPlan.count(f.pilot().threat())&&receipt.dimension().equals(level.dimension().location().toString()),
                "Exactly one automatic finite native allocation");
            var ores=new EnumMap<GateDepositPlan.Metal,List<BlockPos>>(GateDepositPlan.Metal.class);
            var byBlock=new HashMap<Block,GateDepositPlan.Metal>();
            for(var m:GateDepositPlan.Metal.values()){ores.put(m,new ArrayList<>());byBlock.put(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(m.oreId())),m);}
            var footprints=new ArrayList<RoomFootprint>();
            // After entry, test-only reads may load native room chunks; the production hook never requests chunks.
            for(var room:instance.rooms()){
                var b=room.bounds();check(b.sizeX()*b.sizeY()*b.sizeZ()<=UpperOreFaceSurvey.MAX_VOLUME,"Bounded native test inspection");
                check(footprints.size()<MAX_RETAINED_ROOMS,"Bounded actual native rank rooms");
                footprints.add(new RoomFootprint(level.dimension().location().toString(),id,b.min().immutable(),b.max().immutable()));
                for(var mutable:BlockPos.betweenClosed(b.min(),b.max())){
                    var p=mutable.immutable();var metal=byBlock.get(level.getBlockState(p).getBlock());
                    if(metal!=null){
                        check(NativeUpperRoomTemplates.approvedDefinition(instance.dungeonId(),room.structureId()).isPresent(),"Ore only in approved normal rooms");
                        ores.get(metal).add(p);
                    }
                }
            }
            // Native instance metadata may later retire while its generated blocks remain.
            // Retain only immutable values already observed in this actual entry fixture.
            retainRooms(player,f.pilot().rank(),footprints);
            var expected=new EnumMap<GateDepositPlan.Metal,Integer>(GateDepositPlan.Metal.class);
            for(var q:GateDepositPlan.quotas(f.pilot().threat()))expected.put(q.metal(),q.count());
            var counts=new LinkedHashMap<String,Integer>();var mined=new LinkedHashMap<String,Integer>();var remaining=new LinkedHashMap<String,Integer>();
            for(var metal:GateDepositPlan.Metal.values()){
                var positions=ores.get(metal);int count=expected.getOrDefault(metal,0);
                check(positions.size()==count,"Exact upper ore quota "+metal+" expected "+count+" got "+positions.size());
                if(count==0)continue;
                counts.put(metal.oreId(),count);
                var spot=miningSpot(player,level,instance,positions).orElseThrow(
                    ()->new IllegalStateException("Actual supported mining approach for "+metal));
                var p=spot.ore();var approach=spot.feet();
                player.teleportTo(level,approach.getX()+.5,approach.getY(),approach.getZ()+.5,0,0);
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
                var raw=BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId()));var area=new AABB(p).inflate(3);
                int before=player.getInventory().countItem(raw);var priorDrops=new HashSet<UUID>();
                for(var drop:level.getEntitiesOfClass(ItemEntity.class,area))priorDrops.add(drop.getUUID());
                check(player.gameMode.destroyBlock(p)&&level.getBlockState(p).isAir(),"Real survival ore extraction "+metal);
                int collected=player.getInventory().countItem(raw)-before+level.getEntitiesOfClass(ItemEntity.class,area,
                    d->!priorDrops.contains(d.getUUID())&&d.getItem().is(raw)).stream().mapToInt(d->d.getItem().getCount()).sum();
                check(collected==1,"Exactly one native raw mineral "+metal);
                check(positions.stream().filter(q->!q.equals(p)).allMatch(q->level.getBlockState(q).is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(metal.oreId())))),
                    "Remaining finite ores intact");
                mined.put(metal.rawId(),collected);remaining.put(metal.oreId(),count-1);
                for(var drop:level.getEntitiesOfClass(ItemEntity.class,area,d->!priorDrops.contains(d.getUUID())&&d.getItem().is(raw)))drop.discard();
            }
            check(!instance.completed()&&ledger.receipt(id).filter(receipt::equals).isPresent()&&ledger.size()==f.priorReceipts()+1,
                "Mining does not mutate completion or recreate receipt");
            var row=Map.<String,Object>ofEntries(
                Map.entry("rank",f.pilot().rank()),Map.entry("dungeon",instance.dungeonId().toString()),
                Map.entry("dimension",level.dimension().location().toString()),Map.entry("native_threat",f.pilot().threat()),
                Map.entry("gate_uuid",f.gate().getUUID().toString()),Map.entry("instance_uuid",id.toString()),
                Map.entry("native_entry",true),Map.entry("society_solo_confirmed",true),Map.entry("physical_outcrops",true),Map.entry("automatic_blocks",receipt.plannedBlocks()),
                Map.entry("ore_counts",Map.copyOf(counts)),Map.entry("raw_mined",Map.copyOf(mined)),Map.entry("remaining_ores",Map.copyOf(remaining)),
                Map.entry("one_receipt",true),Map.entry("native_completion_unchanged",true),Map.entry("survival_break",true),
                Map.entry("actual_return_portal",false),Map.entry("save_rejoin",false),Map.entry("native_binding_cleared",true));
            returnToGate(player,f);
            pendingExit=new Exit(f,row,f.home().getGameTime()+400);
            active=null;
            return true;
        }catch(RuntimeException|Error failure){try{abort(player);}catch(RuntimeException suppressed){failure.addSuppressed(suppressed);}throw failure;}
    }
    private record MiningSpot(BlockPos ore,BlockPos feet){}
    private static Optional<MiningSpot> miningSpot(ServerPlayer player,ServerLevel level,DungeonInstanceSavedData.Instance instance,List<BlockPos> positions){
        // Mineral columns may now reach four blocks, but only with retained
        // support, overhead space and a reachable adjacent standing lane.
        // Check the real native ray and reach rather than pretending to fly.
        for(var ore:positions.stream().sorted(Comparator.comparingInt(BlockPos::getY)).toList()){
            var room=instance.rooms().stream().filter(r->r.bounds().contains(ore)).findFirst().orElse(null);
            if(room==null)continue;
            for(int drop=0;drop<UpperOreOutcropPlan.MAX_HEIGHT;drop++)for(var side:Direction.Plane.HORIZONTAL){
                var feet=ore.relative(side).below(drop);
                if(!room.bounds().contains(feet)||!room.bounds().contains(feet.above())
                    ||!level.getBlockState(feet).isAir()||!level.getBlockState(feet.above()).isAir()
                    ||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP))continue;
                var eye=new Vec3(feet.getX()+.5,feet.getY()+1.62,feet.getZ()+.5);
                var target=Vec3.atCenterOf(ore);
                if(eye.distanceToSqr(target)>4.5*4.5)continue;
                var hit=level.clip(new net.minecraft.world.level.ClipContext(eye,target,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                    player));
                if(hit.getBlockPos().equals(ore)&&hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)
                    return Optional.of(new MiningSpot(ore,feet));
            }
        }
        return Optional.empty();
    }
    private static void returnToGate(ServerPlayer player,Fixture f){
        try{
            f.unbind().invoke(null,player);
            check(!(Boolean)f.isBound().invoke(null,player)
                &&player.getPersistentData().getString("slr_dungeon_instance").isBlank(),
                "Native unbind clears the test entrant, not its occupied site");
            // Test-controlled exit, not a completed dungeon or return portal.
            // Society's native tick settles the active raid near its origin.
            var pos=GATE_POSITIONS.get(f.pilot().rank());
            player.teleportTo(f.home(),pos.getX()+.5,pos.getY(),pos.getZ()-1.5,f.yaw(),f.pitch());
            player.setItemInHand(InteractionHand.MAIN_HAND,f.held());
            check(player.serverLevel()==f.home(),"Test-only return to original world completed");
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Pinned native unbinding API",e);}
    }
    static boolean awaitRaidCleanup(ServerPlayer player){
        var exit=Objects.requireNonNull(pendingExit,"Native raid cleanup fixture");
        var f=exit.fixture();
        if(f.home().getGameTime()>exit.deadline()){
            pendingExit=null;f.raid().restore(player);
            throw new IllegalStateException("Native Society raid cleanup timed out: "+f.pilot().rank());
        }
        if(NativeUpperRaidFixture.hasRaid(player))return false;
        check(player.serverLevel()==f.home(),"Society cleanup occurred in the original world");
        f.raid().restore(player);
        player.teleportTo(f.home(),f.position().x,f.position().y,f.position().z,f.yaw(),f.pitch());
        var row=new LinkedHashMap<String,Object>(exit.row());row.put("society_raid_finished",true);
        var rows=new ArrayList<>(evidence);rows.add(Map.copyOf(row));evidence=List.copyOf(rows);
        pendingExit=null;
        LogUtils.getLogger().info("HG_PHASE6_UPPER_ENTRY_CLEAN rank={} nativeBindingCleared=true societyRaidFinished=true",f.pilot().rank());
        return true;
    }
    private static void abort(ServerPlayer player){
        var f=active;active=null;
        if(f==null)return;
        try{returnToGate(player,f);}finally{f.raid().restore(player);}
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeExpansionOutcropClientProbe(){}
}
