package com.huntersandgates.test.client;

import com.huntersandgates.bestiary.*;
import com.huntersandgates.equipment.*;
import com.mojang.logging.LogUtils;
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
    private static final int MAX_SITE_CLAIMS=16,SITE_MARGIN=1024;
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
        final List<UUID> leases=new ArrayList<>();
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
        Map<String,Object> siteEvidence=Map.of();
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

    /** Immutable identity/geometry only: native participants, waves and clocks may progress. */
    private record PriorInstance(DungeonInstanceSavedData.Instance owner,
                                 List<DungeonInstanceSavedData.PlacedRoom> rooms,
                                 List<DungeonInstanceSavedData.Bounds> connections,
                                 List<DungeonInstanceSavedData.Bounds> occupied) {
        PriorInstance(DungeonInstanceSavedData.Instance instance){
            this(instance,List.copyOf(instance.rooms()),List.copyOf(instance.carvedConnections()),
                List.copyOf(instance.occupiedVolumes()));
        }
        List<DungeonInstanceSavedData.Bounds> bounds(){
            var all=new ArrayList<>(occupied);all.addAll(connections);
            for(var room:rooms)all.add(room.bounds());
            return all;
        }
        void unchanged(DungeonInstanceSavedData registry,String stage){
            check(registry.getInstance(owner.id()).orElse(null)==owner&&owner.rooms().equals(rooms)
                &&owner.carvedConnections().equals(connections)&&owner.occupiedVolumes().equals(occupied),
                "Prior native instance identity and geometry preserved during "+stage+": "+owner.id());
        }
    }
    private static List<PriorInstance> priorInstances(DungeonInstanceSavedData registry,UUID excluded){
        return registry.listInstances().stream().filter(i->!i.id().equals(excluded)).map(PriorInstance::new).toList();
    }
    private static String source(){
        String value=System.getenv("GITHUB_SHA");
        return value!=null&&value.matches("[0-9a-fA-F]{40}")?value.toLowerCase(Locale.ROOT):"local";
    }
    private static PriorInstance blockingSite(Fixture f,BlockPos candidate,List<PriorInstance> prior){
        var size=f.trial.layout().size();
        long minX=(long)candidate.getX()-2,maxX=(long)candidate.getX()+size.getX()+1;
        long minZ=(long)candidate.getZ()-2,maxZ=(long)candidate.getZ()+size.getZ()+1;
        // Like NativeUpperGeneratedOreProbe, conservatively exclude prior rooms
        // across carrier dimensions. Include the actual preparation footprint,
        // native occupied shells and carved connections without loading chunks.
        for(var old:prior)for(var b:old.bounds())
            if(maxX>=(long)b.min().getX()-SITE_MARGIN&&minX<=(long)b.max().getX()+SITE_MARGIN
                &&maxZ>=(long)b.min().getZ()-SITE_MARGIN&&minZ<=(long)b.max().getZ()+SITE_MARGIN)return old;
        return null;
    }
    private static BlockPos claimSite(Fixture f,List<PriorInstance> prior){
        // Real gates use GATE_POOL while direct fixtures use a dimension pool.
        // A free lease therefore does not prove that its physical site is empty.
        // Hold rejected leases so the native allocator advances to another slot.
        for(int attempt=0;attempt<MAX_SITE_CLAIMS;attempt++){
            var lease=UUID.randomUUID();f.leases.add(lease);
            var candidate=DungeonSiteAllocator.claim(f.level,f.level.dimension(),lease);
            check(candidate!=null,"Bounded native live-trial site availability");
            var blocking=blockingSite(f,candidate,prior);
            if(blocking==null){
                f.siteEvidence=Map.of("origin",List.of(candidate.getX(),candidate.getY(),candidate.getZ()),
                    "candidate_count",attempt+1,"rejected_candidates",attempt,"protected_instances",prior.size(),
                    "margin_blocks",SITE_MARGIN,"native_reservations",true);
                LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE source={} rank={} origin={} candidates={} protectedInstances={}",
                    source(),f.trial.rank(),candidate,attempt+1,prior.size());
                return candidate.immutable();
            }
            LogUtils.getLogger().info("HG_PHASE6_LIVE_SITE_REJECT source={} rank={} origin={} priorInstance={} priorDungeon={}",
                source(),f.trial.rank(),candidate,blocking.owner().id(),blocking.owner().dungeonId());
        }
        throw new IllegalStateException("No separated live-trial site within the bounded fixture search");
    }
    private static void assertSeparated(Fixture f,List<PriorInstance> prior){
        var generated=new PriorInstance(f.instance);
        for(var old:prior){
            check(!old.owner().id().equals(f.instanceId),"Live trial owns a fresh native instance");
            if(!old.owner().dimension().equals(f.level.dimension()))continue;
            for(var actual:generated.bounds())for(var occupied:old.bounds())
                check(!actual.intersects(occupied),"Actual generated trial geometry is separate from prior native instance "+old.owner().id());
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
            var registry=DungeonInstanceSavedData.get(level);
            var prior=priorInstances(registry,null);
            var site=claimSite(f,prior);
            check(site!=null,"Native disposable site");
            var size=trial.layout().size();
            int cx=(site.getX()-2)>>4,cz=(site.getZ()-2)>>4;
            int lastX=(site.getX()+size.getX()+1)>>4,lastZ=(site.getZ()+size.getZ()+1)>>4;
            // Live combat fixture preparation only; independent cold-site proof
            // remains in NativeOreTrialClientProbe.
            for(int x=cx-1;x<=lastX+1;x++)for(int z=cz-1;z<=lastZ+1;z++)level.getChunk(x,z);
            for(var mutable:BlockPos.betweenClosed(site.offset(-2,-2,-2),site.offset(size.getX()+1,size.getY()+1,size.getZ()+1))){
                var pos=mutable.immutable();
                check(level.getBlockEntity(pos)==null,"Fixture site contains no block entities");
                f.prior.put(pos,level.getBlockState(pos));
            }
            var result=DungeonRuntimeGenerator.generate(level,trial.dungeon(),site,721941L+trial.threat(),List.of(player),null);
            var generatedId=result.instanceId();
            check(generatedId==null||prior.stream().noneMatch(old->old.owner().id().equals(generatedId)),
                "Live trial never takes ownership of a prior native instance");
            f.instanceId=generatedId;
            check(result.success()&&f.instanceId!=null,"Actual native live trial generation: "+result.message());
            f.instance=DungeonInstanceSavedData.get(level).getInstance(f.instanceId).orElseThrow();
            assertSeparated(f,prior);
            for(var old:prior)old.unchanged(registry,"live-trial preparation");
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
                Map.entry("site_isolation",f.siteEvidence),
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
            var prior=priorInstances(registry,f.instanceId);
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
            for(var old:prior)old.unchanged(registry,"owned live-trial cleanup");
        }finally{for(UUID lease:f.leases)DungeonSiteAllocator.releaseAll(f.level,lease);}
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
