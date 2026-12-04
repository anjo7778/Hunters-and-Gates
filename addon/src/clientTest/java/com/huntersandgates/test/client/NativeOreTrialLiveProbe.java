package com.huntersandgates.test.client;

import com.huntersandgates.bestiary.*;
import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.dungeon.ProceduralDungeonCompletionHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.DungeonSiteAllocator;
import net.solocraft.dungeon.runtime.DungeonTemplatePlacer;

/**
 * Actual native tick-driven ordered waves, survival block breaks and completion.
 * No manual wave activation, spawn, completion or loot insertion. Damage and
 * movement are test-controlled; this is not a combat-difficulty or portal test.
 */
public final class NativeOreTrialLiveProbe {
    private static final int MAX_SITE_CANDIDATES=16,MAX_SITE_EXCLUSION_ROOMS=512;
    private static Fixture active;
    private static volatile Map<String,Object> evidence=Map.of();
    private static volatile List<Map<String,Object>> rankedEvidence=List.of();
    public static Map<String,Object> evidence(){return evidence;}
    public static List<Map<String,Object>> rankedEvidence(){return rankedEvidence;}

    private static final class Fixture {
        final NativeOreTrial.Trial trial;
        final ServerLevel home,level;
        final Vec3 homePosition;
        final float yaw,pitch;
        UUID lease=UUID.randomUUID();
        final List<UUID> siteLeases=new ArrayList<>();
        final Map<BlockPos,BlockState> prior=new LinkedHashMap<>();
        final Set<UUID> mobs=new HashSet<>();
        final Map<Item,Integer> originalInventory=new HashMap<>();
        final Set<UUID> originalDrops=new HashSet<>();
        final Map<GateDepositPlan.Metal,List<BlockPos>> orePositions=new EnumMap<>(GateDepositPlan.Metal.class);
        final Map<GateDepositPlan.Metal,BlockPos> mined=new EnumMap<>(GateDepositPlan.Metal.class);
        final float health;
        UUID instanceId;
        DungeonInstanceSavedData.Instance instance;
        DungeonInstanceSavedData.EncounterState normal,boss;
        AABB area;
        long deadline,bossNotBefore;
        boolean normalsDefeated,bossDefeated;
        Fixture(ServerPlayer player,ServerLevel target,NativeOreTrial.Trial trial){
            this.trial=trial;
            home=player.serverLevel();level=target;homePosition=player.position();
            yaw=player.getYRot();pitch=player.getXRot();health=player.getHealth();
            for(var metal:GateDepositPlan.quotas(trial.threat()))
                remember(player,raw(metal.metal()));
            for(Item item:speciesMaterials())remember(player,item);
        }
        void remember(ServerPlayer player,Item item){
            originalInventory.put(item,player.getInventory().countItem(item));
        }
        void deadline(){deadline=level.getGameTime()+400;}
        void checkTime(String step){check(level.getGameTime()<=deadline,trial.rank()+" timed out awaiting natural native "+step);}
        int acquired(ServerPlayer player,Item item){
            return player.getInventory().countItem(item)-originalInventory.get(item)
                +level.getEntitiesOfClass(ItemEntity.class,area,e->!originalDrops.contains(e.getUUID())&&e.getItem().is(item))
                    .stream().mapToInt(e->e.getItem().getCount()).sum();
        }
    }
    private static List<Item> speciesMaterials(){
        return List.of(MonsterMaterialContent.SLIME_RESIDUE.get(),MonsterMaterialContent.ORC_WAR_SIGIL.get(),
            MonsterMaterialContent.YOUNG_DRAGON_SCALE.get());
    }
    private static Item raw(GateDepositPlan.Metal metal){
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(metal.rawId()));
    }
    private static Block ore(GateDepositPlan.Metal metal){
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(metal.oreId()));
    }
    private static Item species(ResourceLocation entity){
        return switch(entity.toString()){
            case "huntersgates:green_slime" -> MonsterMaterialContent.SLIME_RESIDUE.get();
            case "huntersgates:orc_warrior" -> MonsterMaterialContent.ORC_WAR_SIGIL.get();
            case "huntersgates:young_dragon" -> MonsterMaterialContent.YOUNG_DRAGON_SCALE.get();
            default -> null;
        };
    }

    public static void begin(ServerPlayer player){
        evidence=Map.of();rankedEvidence=List.of();
        beginRank(player,"D");
    }
    public static void beginRank(ServerPlayer player,String rank){
        check(Boolean.getBoolean("huntersgates.clientSmoke")&&player.getServer()!=null
            &&player.getServer().isSameThread()
            &&"hunters-gates-client-smoke".equals(player.getServer().getWorldData().getLevelName()),
            "Live gallery mutation is restricted to the isolated smoke world");
        check(active==null&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Isolated survival-player live trial");
        check(rankedEvidence.stream().noneMatch(row->rank.equals(row.get("rank"))),"Each live rank tested once");
        var trial=NativeOreTrial.trials().stream().filter(t->t.rank().name().equals(rank)).findFirst().orElseThrow();
        var key=ResourceKey.create(Registries.DIMENSION,trial.dimension());
        var level=player.getServer().getLevel(key);
        check(level!=null&&NativeOreTrial.definitionMatches(trial),"Real "+rank+" dimension and loaded trial");
        var f=new Fixture(player,level,trial);active=f;
        try{
            var size=trial.layout().size();
            var occupied=siteExclusions(player,level);
            BlockPos site=null;
            for(int attempt=0;attempt<MAX_SITE_CANDIDATES;attempt++){
                if(attempt>0)f.lease=UUID.randomUUID();
                f.siteLeases.add(f.lease);
                var candidate=DungeonSiteAllocator.claim(level,key,f.lease);
                check(candidate!=null,"Native disposable site");
                if(siteSeparated(candidate,size,occupied)){site=candidate.immutable();break;}
                // Keep this exact rejected lease until cleanup, so the native
                // allocator cannot immediately offer the same lowest slot again.
            }
            check(site!=null,"Separated native live-trial site within the bounded allocator search");
            int cx=(site.getX()-2)>>4,cz=(site.getZ()-2)>>4;
            int lastX=(site.getX()+size.getX()+1)>>4,lastZ=(site.getZ()+size.getZ()+1)>>4;
            // Live combat fixture preparation only; independent cold-site proof
            // remains in NativeOreTrialClientProbe.
            for(int x=cx-1;x<=lastX+1;x++)for(int z=cz-1;z<=lastZ+1;z++)level.getChunk(x,z);
            for(var mutable:BlockPos.betweenClosed(site.offset(-2,-2,-2),site.offset(size.getX()+1,size.getY()+1,size.getZ()+1))){
                var pos=mutable.immutable();
                var blockEntity=level.getBlockEntity(pos);
                boolean blockEntityAbsent=blockEntity==null;
                try{
                    if(!blockEntityAbsent)observeSiteRefusal(f,site,size,pos,blockEntity);
                }finally{
                    check(blockEntityAbsent,"Fixture site contains no block entities");
                }
                f.prior.put(pos,level.getBlockState(pos));
            }
            var result=DungeonRuntimeGenerator.generate(level,trial.dungeon(),site,721941L+trial.threat(),List.of(player),null);
            f.instanceId=result.instanceId();
            check(result.success()&&f.instanceId!=null,"Actual native live trial generation: "+result.message());
            f.instance=DungeonInstanceSavedData.get(level).getInstance(f.instanceId).orElseThrow();
            check(f.instance.participants().contains(player.getUUID())&&f.instance.effectiveLevel()==trial.level(),
                "Native participant and authored level");
            f.normal=f.instance.encounters().stream().filter(e->!e.boss()).findFirst().orElseThrow();
            f.boss=f.instance.encounters().stream().filter(e->e.boss()).findFirst().orElseThrow();
            check(f.normal.sequenced()&&f.boss.sequenced()&&f.normal.sequenceKey().equals(f.boss.sequenceKey())
                &&f.normal.sequenceOrder()==0&&f.boss.sequenceOrder()==1&&!f.normal.activated()&&!f.boss.activated(),
                "Native generation creates an unactivated ordered sequence");
            var room=f.instance.rooms().getFirst();
            var approved=NativeMineGallery.resolve(level,room).orElseThrow();
            for(var quota:GateDepositPlan.quotas(trial.threat())){
                var metal=quota.metal();
                var positions=approved.cells().stream().filter(pos->level.getBlockState(pos).is(ore(metal))).toList();
                check(positions.size()==quota.count(),"Automatic native "+metal+" deposit quota");
                f.orePositions.put(metal,positions);
            }
            f.area=new AABB(Vec3.atLowerCornerOf(room.bounds().min().offset(-2,-2,-2)),
                Vec3.atLowerCornerOf(room.bounds().max().offset(3,3,3)));
            for(var drop:level.getEntitiesOfClass(ItemEntity.class,f.area))f.originalDrops.add(drop.getUUID());
            // No actual portal admission is claimed: the test moves the participant
            // and selects the native gate handler's deferred-return policy.
            check(f.instance.setReturnPortalDeferred(true),"Native deferred-return fixture");
            DungeonInstanceSavedData.get(level).setDirty();
            check(!ProceduralDungeonCompletionHandler.hasMatchingReturnPortal(level,f.instanceId,""),
                "No return portal before the terminal boss");
            var start=result.playerStart();
            player.teleportTo(level,start.getX()+.5,start.getY(),start.getZ()+.5,0F,0F);
            f.deadline();
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    private static List<NativeExpansionOutcropClientProbe.RoomFootprint> siteExclusions(ServerPlayer player,ServerLevel level){
        var dimension=level.dimension().location().toString();
        var rooms=new ArrayList<NativeExpansionOutcropClientProbe.RoomFootprint>();
        for(var room:NativeExpansionOutcropClientProbe.retainedNativeRooms(player))
            if(room.dimension().equals(dimension))rooms.add(room);
        // GateOpener owns a distinct allocator namespace. A dimension-keyed
        // fixture lease alone does not establish vacancy against those rooms.
        for(var instance:DungeonInstanceSavedData.get(level).listInstances()){
            if(!instance.dimension().equals(level.dimension()))continue;
            for(var room:instance.rooms()){
                check(rooms.size()<MAX_SITE_EXCLUSION_ROOMS,"Bounded current and retained native site exclusions");
                var bounds=room.bounds();
                rooms.add(new NativeExpansionOutcropClientProbe.RoomFootprint(dimension,instance.id(),
                    bounds.min().immutable(),bounds.max().immutable()));
            }
        }
        return List.copyOf(rooms);
    }
    private static boolean siteSeparated(BlockPos site,net.minecraft.core.Vec3i size,
            List<NativeExpansionOutcropClientProbe.RoomFootprint> rooms){
        // Exactly the original selected-site snapshot/cleanup envelope, inclusive.
        var min=site.offset(-2,-2,-2);var max=site.offset(size.getX()+1,size.getY()+1,size.getZ()+1);
        for(var room:rooms)
            if(min.getX()<=room.max().getX()&&max.getX()>=room.min().getX()
                &&min.getY()<=room.max().getY()&&max.getY()>=room.min().getY()
                &&min.getZ()<=room.max().getZ()&&max.getZ()>=room.min().getZ())return false;
        return true;
    }

    /** Failure-only held-object facts; no second world read, NBT callback or allocator query. */
    private static void observeSiteRefusal(Fixture f,BlockPos site,net.minecraft.core.Vec3i size,BlockPos checked,
            net.minecraft.world.level.block.entity.BlockEntity blockEntity){
        Map<String,Object> snapshot;
        String json;
        try{
            var state=blockEntity.getBlockState();
            var position=blockEntity.getBlockPos();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("capture_complete",true);row.put("block_entity_absent",false);
            row.put("scope","held object returned by the original pre-generation site check");
            row.put("rank",f.trial.rank().name());row.put("dungeon",f.trial.dungeon().toString());
            row.put("dimension",f.trial.dimension().toString());row.put("fixture_lease",f.lease.toString());
            row.put("fixture_active_same_object",active==f);
            row.put("fixture_instance_id",f.instanceId==null?"":f.instanceId.toString());
            row.put("prior_block_count",f.prior.size());
            row.put("site",List.of(site.getX(),site.getY(),site.getZ()));
            row.put("layout_size",List.of(size.getX(),size.getY(),size.getZ()));
            row.put("checked_position",List.of(checked.getX(),checked.getY(),checked.getZ()));
            row.put("block_entity_position",List.of(position.getX(),position.getY(),position.getZ()));
            row.put("block_entity_type",String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(blockEntity.getType())));
            row.put("block_entity_class",blockEntity.getClass().getName());
            row.put("block_entity_removed",blockEntity.isRemoved());
            row.put("held_block_id",String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock())));
            row.put("held_block_state",state.toString());
            json=new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row);
            if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>8192
                ||json.lines().anyMatch(line->line.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>512))
                throw new IllegalStateException("Site observation exceeds its output bound");
            snapshot=Map.copyOf(row);
        }catch(Throwable failure){
            snapshot=Map.of("schema",1,"capture_complete",false,"block_entity_absent",false,
                "capture_error","Held-object observation unavailable or over its 8192-byte/512-byte-line bound");
            json=new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(snapshot);
        }
        // The existing client failure report already retains evidence() in result.json.
        var retained=new LinkedHashMap<String,Object>(evidence);
        retained.put("site_block_entity_refusal",snapshot);evidence=Map.copyOf(retained);
        com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_REFUSAL {}",json);
    }

    public static boolean awaitSlimes(ServerPlayer player){return awaitNormals(player);}
    public static boolean awaitNormals(ServerPlayer player){
        var f=fixture(player);
        try{
            f.checkTime("normal wave");
            check(!f.boss.activated()&&f.boss.trackedMobs().isEmpty()&&!f.instance.completed(),"Boss cannot start before normal wave");
            if(!f.normal.activated()||f.normal.trackedMobs().size()!=2)return false;
            var entities=f.normal.trackedMobs().stream().map(f.level::getEntity).toList();
            if(entities.stream().anyMatch(Objects::isNull))return false;
            check(entities.stream().allMatch(e->e instanceof Mob&&f.trial.normalEntity().equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()))),
                "Actual native normal pool resolved: "+f.trial.normalEntity());
            for(var entity:entities){
                f.mobs.add(entity.getUUID());
                ((Mob)entity).setNoAi(true); // acquisition fixture, not difficulty tuning
            }
            return true;
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    public static void mineAndDefeatSlimes(ServerPlayer player){mineAndDefeatNormals(player);}
    public static void mineAndDefeatNormals(ServerPlayer player){
        var f=fixture(player);
        try{
            check(f.normal.activated()&&!f.boss.activated(),"Live first wave only");
            var room=f.instance.rooms().getFirst();
            var approved=NativeMineGallery.resolve(f.level,room).orElseThrow();
            var prep=DungeonTemplatePlacer.prepare(f.level,f.trial.layout().template(),room.bounds().min(),room.rotation());
            check(prep.success()&&prep.template()!=null,"Mining approach uses native template coordinates");
            for(var entry:f.orePositions.entrySet()){
                var metal=entry.getKey();var pos=entry.getValue().getFirst();
                int index=approved.cells().indexOf(pos);
                var local=f.trial.layout().cells().get(index);
                var foot=prep.template().transformRelative(new BlockPos(local.getX()==2?3:local.getX()-1,1,local.getZ()));
                check(f.level.getBlockState(foot).isAir()&&f.level.getBlockState(foot.above()).isAir(),"Safe authored mining approach");
                player.teleportTo(f.level,foot.getX()+.5,foot.getY(),foot.getZ()+.5,0F,0F);
                var held=player.getMainHandItem().copy();
                try{
                    player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(
                        metal==GateDepositPlan.Metal.ARGENTITE||metal==GateDepositPlan.Metal.MITHRIL?Items.IRON_PICKAXE:Items.DIAMOND_PICKAXE));
                    check(player.gameMode.destroyBlock(pos),"Actual survival-player block break: "+metal);
                    check(f.level.getBlockState(pos).isAir()&&f.acquired(player,raw(metal))==1,
                        "Exactly one actual raw material from mining "+metal);
                }finally{player.setItemInHand(InteractionHand.MAIN_HAND,held);}
                f.mined.put(metal,pos);
            }
            for(UUID id:List.copyOf(f.normal.trackedMobs())){
                var mob=(Mob)f.level.getEntity(id);
                check(mob!=null,"Native tracked normal mob");
                defeat(player,mob);
            }
            check(f.normal.completed()&&!f.instance.completed()&&!f.boss.activated(),"Native normal-wave completion");
            var reward=species(f.trial.normalEntity());
            if(reward!=null)check(f.acquired(player,reward)==2,"Two actual native-tracked species materials");
            f.bossNotBefore=f.level.getGameTime()+20;
            check(f.boss.scheduledGameTime()>=f.bossNotBefore,"Persisted native next-wave delay");
            f.normalsDefeated=true;f.deadline();
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    private static void defeat(ServerPlayer player,Mob mob){
        if(mob instanceof TimedMeleeMonster custom)
            check(NativeMonsterMaterialDrops.eligible(custom,player),"Native tracked custom material authorization");
        mob.setNoAi(true);mob.setHealth(.25F);
        check(mob.hurt(mob.damageSources().playerAttack(player),1000F)&&!mob.isAlive(),
            "Real survival-player-attributed death: "+BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
    }

    public static boolean awaitBoss(ServerPlayer player){
        var f=fixture(player);
        try{
            f.checkTime("terminal boss wave");
            check(f.normal.completed()&&!f.instance.completed(),"Native instance remains incomplete");
            if(f.level.getGameTime()<f.bossNotBefore){
                check(!f.boss.activated(),"No premature boss spawn during persisted delay");
                return false;
            }
            if(!f.boss.activated()||f.boss.trackedMobs().size()!=1)return false;
            var entity=f.level.getEntity(f.boss.trackedMobs().iterator().next());
            if(entity==null)return false;
            check(entity instanceof Mob&&f.trial.bossEntity().equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())),
                "Actual native terminal boss pool: "+f.trial.bossEntity());
            f.mobs.add(entity.getUUID());
            defeat(player,(Mob)entity);
            check(f.instance.completed()&&f.boss.completed(),"Actual native terminal completion");
            var reward=species(f.trial.bossEntity());
            if(reward!=null)check(f.acquired(player,reward)==1,"One actual terminal species material");
            f.bossDefeated=true;f.deadline();return true;
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    public static boolean finishWhenPortalReady(ServerPlayer player){
        var f=fixture(player);
        try{
            f.checkTime("return portal");
            if(!ProceduralDungeonCompletionHandler.hasMatchingReturnPortal(f.level,f.instanceId,""))return false;
            check(f.instance.completed()&&f.normalsDefeated&&f.bossDefeated&&f.mined.size()==f.orePositions.size(),
                "Complete native ordered combat and survival mining");
            var minedCounts=new LinkedHashMap<String,Integer>();
            var remainingCounts=new LinkedHashMap<String,Integer>();
            for(var entry:f.orePositions.entrySet()){
                var metal=entry.getKey();var positions=entry.getValue();
                check(f.level.getBlockState(f.mined.get(metal)).isAir()&&f.acquired(player,raw(metal))==1,
                    "Extracted physical ore remains depleted: "+metal);
                int remaining=(int)positions.stream().filter(pos->f.level.getBlockState(pos).is(ore(metal))).count();
                check(remaining==positions.size()-1,"Exact remaining ore: "+metal);
                minedCounts.put(metal.rawId(),1);remainingCounts.put(metal.oreId(),remaining);
            }
            var materials=new LinkedHashMap<String,Integer>();
            for(Item item:speciesMaterials()){
                int expected=(item==species(f.trial.normalEntity())?2:0)+(item==species(f.trial.bossEntity())?1:0);
                int actual=f.acquired(player,item);
                check(actual==expected,"Exact first-party material payout: "+BuiltInRegistries.ITEM.getKey(item));
                if(actual>0)materials.put(BuiltInRegistries.ITEM.getKey(item).toString(),actual);
            }
            var proof=Map.<String,Object>ofEntries(
                Map.entry("rank",f.trial.rank().name()),Map.entry("definition",f.trial.dungeon().toString()),
                Map.entry("dimension",f.trial.dimension().toString()),Map.entry("effective_level",f.instance.effectiveLevel()),
                Map.entry("normal_entity",f.trial.normalEntity().toString()),Map.entry("boss_entity",f.trial.bossEntity().toString()),
                Map.entry("native_generator",true),Map.entry("live_native_waves",2),Map.entry("normal_deaths",2),
                Map.entry("boss_deaths",1),Map.entry("actual_player_block_break",true),Map.entry("native_completed",true),
                Map.entry("native_return_portal",true),Map.entry("raw_mined",Map.copyOf(minedCounts)),
                Map.entry("remaining_ores",Map.copyOf(remainingCounts)),Map.entry("species_materials",Map.copyOf(materials)),
                Map.entry("actual_portal_entry",false),Map.entry("controlled_combat_damage",true));
            boolean d=f.trial.rank().name().equals("D");
            if(d)evidence=Map.of("native_generator",true,"live_native_waves",2,"normal_deaths",2,"boss_deaths",1,
                "slime_materials",materials.get("huntersgates:slime_residue"),"orc_materials",materials.get("huntersgates:orc_war_sigil"),
                "actual_player_block_break",true,"native_completed",true,"native_return_portal",true,"actual_portal_entry",false);
            cleanup(player);
            var records=new ArrayList<>(rankedEvidence);records.add(proof);rankedEvidence=List.copyOf(records);
            return true;
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    private static Fixture fixture(ServerPlayer player){
        check(active!=null&&player.serverLevel()==active.level&&player.isAlive(),"Live trial player remains inside native dimension");
        return active;
    }
    private static void cleanup(ServerPlayer player){
        var f=active;active=null;if(f==null)return;
        if(player.serverLevel()==f.level)player.teleportTo(f.home,f.homePosition.x,f.homePosition.y,f.homePosition.z,f.yaw,f.pitch);
        if(player.isAlive())player.setHealth(f.health);
        var registry=DungeonInstanceSavedData.get(f.level);
        try{
            if(f.instanceId!=null){
                var instance=registry.getInstance(f.instanceId).orElse(null);
                if(instance!=null)for(var encounter:instance.encounters())f.mobs.addAll(encounter.trackedMobs());
                for(UUID id:f.mobs){var entity=f.level.getEntity(id);if(entity!=null)entity.discard();}
                ProceduralDungeonCompletionHandler.discardMatchingReturnPortals(f.level,f.instanceId,"");
                registry.remove(f.instanceId);registry.setDirty();DungeonSiteAllocator.releaseAll(f.level,f.instanceId);
            }
            if(f.area!=null)for(var item:f.level.getEntitiesOfClass(ItemEntity.class,f.area))
                if(!f.originalDrops.contains(item.getUUID()))item.discard();
            f.prior.forEach((pos,state)->f.level.setBlock(pos,state,Block.UPDATE_CLIENTS));
        }finally{for(UUID lease:f.siteLeases)DungeonSiteAllocator.releaseAll(f.level,lease);}
        // These mining fixtures teleport home instead of taking a return
        // portal. Release only our now-retired native dungeon binding using
        // Expansion's public API; never mutate the donor capability or NBT.
        if(f.instanceId!=null&&net.neoforged.fml.ModList.get().isLoaded("slrdungeons")){
            check(player.serverLevel()==f.home,"Trial binding cleanup occurs at home");
            try{
                var compat=Class.forName("fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat");
                var isBound=compat.getMethod("isDungeonBound",ServerPlayer.class);
                var unbind=compat.getMethod("unbindFromDungeon",ServerPlayer.class);
                String binding=player.getPersistentData().getString("slr_dungeon_instance");
                boolean bound=(Boolean)isBound.invoke(null,player);
                if(bound||!binding.isBlank()){
                    check(binding.isBlank()||binding.equals(f.instanceId.toString()),"Only the retired trial instance may be released");
                    check(registry.getInstance(f.instanceId).isEmpty(),"Retired trial instance removed");
                    unbind.invoke(null,player);
                }
                check(!(Boolean)isBound.invoke(null,player)&&player.getPersistentData().getString("slr_dungeon_instance").isBlank(),
                    "Native trial binding released");
                com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_TRIAL_BINDING_CLEANUP instance={} wasBound={}",f.instanceId,bound);
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("Native trial cleanup API",failure);}
        }
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeOreTrialLiveProbe(){}
}
