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
    private static final int MAX_SITE_CLAIMS=16;
    // Existing Expansion rooms remain live after their independent admission
    // proof. Their ranged residents can reach beyond the room's block bounds
    // (the pinned Ashen Conjurer follows at 46 blocks and casts at 18).
    private static final int SITE_ENCOUNTER_MARGIN=64;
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
        UUID lease;
        boolean generationAttempted;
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
            var site=claimCleanSite(f,key);
            f.generationAttempted=true;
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

    /**
     * Disposable fixture only. A free allocator lease does not prove that
     * its template/shell is free of prior generated geometry. Retain rejected
     * leases until selection completes so the lowest slot cannot repeat.
     * Never write or restore any rejected site's blocks or block entities.
     */
    private static BlockPos claimCleanSite(Fixture f,ResourceKey<net.minecraft.world.level.Level> key){
        var level=f.level;var size=f.trial.layout().size();
        var registry=DungeonInstanceSavedData.get(level);
        var leases=new ArrayList<UUID>();
        try{
            for(int attempt=0;attempt<MAX_SITE_CLAIMS;attempt++){
                var lease=UUID.randomUUID();leases.add(lease);
                var candidate=DungeonSiteAllocator.claim(level,key,lease);
                check(candidate!=null,"Native disposable site within bounded allocator search");
                var low=candidate.offset(-2,-2,-2);
                var high=candidate.offset(size.getX()+1,size.getY()+1,size.getZ()+1);
                boolean overlap=false;
                for(var view:registry.views()){
                    var instance=registry.getInstance(view.id()).orElseThrow();
                    // Conservatively exclude other instance rooms even across dimensions,
                    // as the existing upper-gallery fixture does.
                    for(var room:instance.rooms()){
                        var b=room.bounds();
                        if(low.getX()<=b.max().getX()+SITE_ENCOUNTER_MARGIN&&high.getX()>=b.min().getX()-SITE_ENCOUNTER_MARGIN
                                &&low.getY()<=b.max().getY()+SITE_ENCOUNTER_MARGIN&&high.getY()>=b.min().getY()-SITE_ENCOUNTER_MARGIN
                                &&low.getZ()<=b.max().getZ()+SITE_ENCOUNTER_MARGIN&&high.getZ()>=b.min().getZ()-SITE_ENCOUNTER_MARGIN){
                            com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_NEAR_ROOM rank={} origin={} instance={} dungeon={} bounds={}",
                                f.trial.rank(),candidate,instance.id(),instance.dungeonId(),b);
                            overlap=true;break;
                        }
                    }
                    if(overlap)break;
                }
                if(overlap){
                    com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_REJECT rank={} attempt={} origin={} reason=existing_native_room",f.trial.rank(),attempt+1,candidate);
                    continue;
                }
                int cx=low.getX()>>4,cz=low.getZ()>>4,lastX=high.getX()>>4,lastZ=high.getZ()>>4;
                // Live combat fixture preparation only; independent cold-site proof
                // remains in NativeOreTrialClientProbe.
                for(int x=cx-1;x<=lastX+1;x++)for(int z=cz-1;z<=lastZ+1;z++)level.getChunk(x,z);
                // Reject an already occupied site without moving, disabling or
                // removing anybody from another fixture's native encounter.
                var nearby=new AABB(Vec3.atLowerCornerOf(low),Vec3.atLowerCornerOf(high.offset(1,1,1)))
                    .inflate(SITE_ENCOUNTER_MARGIN);
                var occupants=level.getEntitiesOfClass(Mob.class,nearby,Mob::isAlive);
                if(!occupants.isEmpty()){
                    var occupant=occupants.getFirst();
                    com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_REJECT rank={} attempt={} origin={} reason=existing_native_mob count={} entity={} position={}",
                        f.trial.rank(),attempt+1,candidate,occupants.size(),BuiltInRegistries.ENTITY_TYPE.getKey(occupant.getType()),occupant.position());
                    continue;
                }
                var snapshot=new LinkedHashMap<BlockPos,BlockState>();
                BlockPos occupied=null;
                for(var mutable:BlockPos.betweenClosed(low,high)){
                    var pos=mutable.immutable();var state=level.getBlockState(pos);
                    // Block state also catches block entities pending native loading.
                    if(state.hasBlockEntity()||level.getBlockEntity(pos)!=null){occupied=pos;break;}
                    snapshot.put(pos,state);
                }
                if(occupied!=null){
                    com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_REJECT rank={} attempt={} origin={} reason=existing_block_entity position={}",f.trial.rank(),attempt+1,candidate,occupied);
                    continue;
                }
                // The original no-block-entities guard remains mandatory for every
                // cell of the selected site's complete snapshot before generation.
                for(var entry:snapshot.entrySet())
                    check(!entry.getValue().hasBlockEntity()&&level.getBlockEntity(entry.getKey())==null,
                        "Fixture site contains no block entities");
                f.prior.putAll(snapshot);f.lease=lease;
                com.mojang.logging.LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_SELECTED rank={} attempt={} origin={} snapshot={}",f.trial.rank(),attempt+1,candidate,snapshot.size());
                return candidate.immutable();
            }
            throw new IllegalStateException("No clean native disposable site within "+MAX_SITE_CLAIMS+" allocator claims for "+f.trial.rank());
        }finally{
            for(UUID lease:leases)if(!lease.equals(f.lease))DungeonSiteAllocator.releaseAll(level,lease);
        }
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
            // Block chunks alone do not establish native entity visibility for
            // the ItemEntity drops. Wait for the actual ore sections before mining.
            if(f.orePositions.values().stream().flatMap(Collection::stream).anyMatch(pos->
                    !f.level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong())
                    ||!f.level.isPositionEntityTicking(pos)))return false;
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
                if(held.is(raw(metal)))com.mojang.logging.LogUtils.getLogger().info(
                        "HG_PHASE6_MINING_HELD_STACK_CUSTODY rank={} metal={} held_count={} baseline={} observation_after_restore=true",
                        f.trial.rank(),metal,held.getCount(),f.originalInventory.get(raw(metal)));
                try{
                    player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(
                        metal==GateDepositPlan.Metal.ARGENTITE||metal==GateDepositPlan.Metal.MITHRIL?Items.IRON_PICKAXE:Items.DIAMOND_PICKAXE));
                    check(player.gameMode.destroyBlock(pos),"Actual survival-player block break: "+metal);
                }finally{player.setItemInHand(InteractionHand.MAIN_HAND,held);}
                // Observe after restoring the original held stack. It is part
                // of the baseline inventory, even when it is an earlier ore.
                check(f.level.getBlockState(pos).isAir()&&f.acquired(player,raw(metal))==1,
                        "Exactly one actual raw material from mining "+metal+": acquired="+f.acquired(player,raw(metal))
                                +", inventory="+player.getInventory().countItem(raw(metal))+", baseline="+f.originalInventory.get(raw(metal))
                                +", entity_io="+f.level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong())
                                +", ticking="+f.level.isPositionEntityTicking(pos)+", position="+pos);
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
        if(active!=null&&(player.serverLevel()!=active.level||!player.isAlive())){
            try{
                var damage=player.getLastDamageSource();
                var attacker=damage==null?null:damage.getEntity();
                var owners=new ArrayList<String>();
                if(attacker!=null){
                    var registry=DungeonInstanceSavedData.get(active.level);
                    for(var view:registry.views()){
                        var instance=registry.getInstance(view.id()).orElseThrow();
                        if(instance.encounters().stream().anyMatch(e->e.trackedMobs().contains(attacker.getUUID())))
                            owners.add(instance.id()+"/"+instance.dungeonId());
                    }
                }
                com.mojang.logging.LogUtils.getLogger().warn("HG_PHASE6_LIVE_PLAYER_FAILURE rank={} instance={} alive={} playerDimension={} playerPosition={} attacker={} attackerDimension={} attackerPosition={} nativeOwners={}",
                    active.trial.rank(),active.instanceId,player.isAlive(),player.level().dimension().location(),player.position(),
                    attacker==null?"none":BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()),
                    attacker==null?"none":attacker.level().dimension().location(),attacker==null?"none":attacker.position(),owners);
            }catch(RuntimeException observationFailure){
                com.mojang.logging.LogUtils.getLogger().warn("HG_PHASE6_LIVE_PLAYER_FAILURE observation unavailable",observationFailure);
            }
        }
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
            if(f.generationAttempted)f.prior.forEach((pos,state)->f.level.setBlock(pos,state,Block.UPDATE_CLIENTS));
        }finally{if(f.lease!=null)DungeonSiteAllocator.releaseAll(f.level,f.lease);}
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
