package com.huntersandgates.test.client;

import com.huntersandgates.bestiary.*;
import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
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

/** Live native waves in a disposable generated gallery. No manual wave activation or loot insertion. */
public final class NativeOreTrialLiveProbe {
    private static Fixture active;
    private static volatile Map<String,Object> evidence=Map.of();
    public static Map<String,Object> evidence(){return evidence;}

    private static final class Fixture {
        final ServerLevel home,level;
        final Vec3 homePosition;
        final float yaw,pitch;
        final UUID lease=UUID.randomUUID();
        final Map<BlockPos,BlockState> prior=new LinkedHashMap<>();
        final Set<UUID> mobs=new HashSet<>();
        final Map<Item,Integer> originalInventory=new HashMap<>();
        final Set<UUID> originalDrops=new HashSet<>();
        final float health;
        UUID instanceId;
        DungeonInstanceSavedData.Instance instance;
        DungeonInstanceSavedData.EncounterState normal,boss;
        List<BlockPos> orePositions;
        BlockPos mined;
        AABB area;
        long deadline,bossNotBefore;
        boolean minedVerified,slimesDefeated,bossDefeated;
        Fixture(ServerPlayer player,ServerLevel target){
            home=player.serverLevel();level=target;homePosition=player.position();
            yaw=player.getYRot();pitch=player.getXRot();health=player.getHealth();
            for(Item item:List.of(EquipmentContent.RAW_ARGENTITE.get(),MonsterMaterialContent.SLIME_RESIDUE.get(),
                MonsterMaterialContent.ORC_WAR_SIGIL.get()))
                originalInventory.put(item,player.getInventory().countItem(item));
        }
        void deadline(){deadline=level.getGameTime()+400;}
        void checkTime(String step){check(level.getGameTime()<=deadline,"Timed out awaiting natural native "+step);}
        int acquired(ServerPlayer player,Item item){
            return player.getInventory().countItem(item)-originalInventory.get(item)
                +level.getEntitiesOfClass(ItemEntity.class,area,e->!originalDrops.contains(e.getUUID())&&e.getItem().is(item))
                    .stream().mapToInt(e->e.getItem().getCount()).sum();
        }
    }

    public static void begin(ServerPlayer player){
        check(active==null&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Isolated survival-player live trial");
        var key=ResourceKey.create(Registries.DIMENSION,NativeOreTrial.DIMENSION);
        var level=player.getServer().getLevel(key);
        check(level!=null,"Real D dimension");
        var f=new Fixture(player,level);active=f;evidence=Map.of();
        try{
            var site=DungeonSiteAllocator.claim(level,key,f.lease);
            check(site!=null,"Native disposable site");
            int cx=site.getX()>>4,cz=site.getZ()>>4;
            // Preparation is test-only, not part of production generation.
            for(int x=-1;x<=2;x++)for(int z=-1;z<=2;z++)level.getChunk(cx+x,cz+z);
            for(var mutable:BlockPos.betweenClosed(site.offset(-2,-2,-2),site.offset(16,8,14))){
                var pos=mutable.immutable();
                check(level.getBlockEntity(pos)==null,"Fixture site contains no block entities");
                f.prior.put(pos,level.getBlockState(pos));
            }
            var result=DungeonRuntimeGenerator.generate(level,NativeOreTrial.DUNGEON,site,721941L,List.of(player),2);
            check(result.success()&&result.instanceId()!=null,"Actual native live trial generation: "+result.message());
            f.instanceId=result.instanceId();
            f.instance=DungeonInstanceSavedData.get(level).getInstance(f.instanceId).orElseThrow();
            f.normal=f.instance.encounters().stream().filter(e->!e.boss()).findFirst().orElseThrow();
            f.boss=f.instance.encounters().stream().filter(e->e.boss()).findFirst().orElseThrow();
            check(f.normal.sequenced()&&f.boss.sequenced()&&f.normal.sequenceKey().equals(f.boss.sequenceKey())
                &&f.normal.sequenceOrder()==0&&f.boss.sequenceOrder()==1&&!f.normal.activated()&&!f.boss.activated(),
                "Native generation creates an unactivated ordered sequence");
            var room=f.instance.rooms().getFirst();
            var approved=NativeMineGallery.resolve(level,room).orElseThrow();
            f.orePositions=approved.cells().stream().filter(pos->level.getBlockState(pos).is(EquipmentContent.ARGENTITE_ORE.get())).toList();
            check(f.orePositions.size()==6,"Automatic native deposits");
            f.area=new AABB(Vec3.atLowerCornerOf(room.bounds().min().offset(-2,-2,-2)),
                Vec3.atLowerCornerOf(room.bounds().max().offset(3,3,3)));
            for(var drop:level.getEntitiesOfClass(ItemEntity.class,f.area))f.originalDrops.add(drop.getUUID());

            // Native portal admission is a separate fixture; set only its deferred
            // return policy on this generated test instance. No manual wave spawn,
            // completion, player progression or reward action.
            check(f.instance.setReturnPortalDeferred(true),"Native deferred-return fixture");
            DungeonInstanceSavedData.get(level).setDirty();
            check(!ProceduralDungeonCompletionHandler.hasMatchingReturnPortal(level,f.instanceId,""),
                "No return portal before the terminal boss");
            var start=result.playerStart();
            player.teleportTo(level,start.getX()+.5,start.getY(),start.getZ()+.5,0F,0F);
            f.deadline();
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    /** Native tick, trigger region and pool resolver must independently spawn the first wave. */
    public static boolean awaitSlimes(ServerPlayer player){
        var f=fixture(player);
        try{
            f.checkTime("slime wave");
            check(!f.boss.activated()&&f.boss.trackedMobs().isEmpty()&&!f.instance.completed(),"Boss cannot start before slimes");
            if(!f.normal.activated()||f.normal.trackedMobs().size()!=2)return false;
            var entities=f.normal.trackedMobs().stream().map(f.level::getEntity).toList();
            if(entities.stream().anyMatch(Objects::isNull))return false;
            check(entities.stream().allMatch(e->e instanceof GreenSlimeEntity),"Actual native slime pool resolved");
            for(var entity:entities){
                f.mobs.add(entity.getUUID());
                ((GreenSlimeEntity)entity).setNoAi(true); // keep this acquisition fixture independent from combat balance.
            }
            return true;
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    public static void mineAndDefeatSlimes(ServerPlayer player){
        var f=fixture(player);
        try{
            check(f.normal.activated()&&!f.boss.activated(),"Live first wave only");
            var room=f.instance.rooms().getFirst();
            var approved=NativeMineGallery.resolve(f.level,room).orElseThrow();
            var prep=DungeonTemplatePlacer.prepare(f.level,NativeMineGallery.TEMPLATE,room.bounds().min(),room.rotation());
            check(prep.success()&&prep.template()!=null,"Mining approach uses native template coordinates");
            f.mined=f.orePositions.getFirst();
            int index=approved.cells().indexOf(f.mined);
            var local=NativeMineGallery.LOCAL_CELLS.get(index);
            var foot=prep.template().transformRelative(new BlockPos(local.getX()==2?3:11,1,local.getZ()));
            check(f.level.getBlockState(foot).isAir()&&f.level.getBlockState(foot.above()).isAir(),"Safe authored mining approach");
            player.teleportTo(f.level,foot.getX()+.5,foot.getY(),foot.getZ()+.5,0F,0F);
            var held=player.getMainHandItem().copy();
            try{
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));
                check(player.gameMode.destroyBlock(f.mined),"Actual survival-player block-break transaction");
                check(f.level.getBlockState(f.mined).isAir()&&f.acquired(player,EquipmentContent.RAW_ARGENTITE.get())==1,
                    "One actual raw Argentite from the real mining action");
            }finally{player.setItemInHand(InteractionHand.MAIN_HAND,held);}
            f.minedVerified=true;
            for(UUID id:List.copyOf(f.normal.trackedMobs())){
                var mob=(GreenSlimeEntity)f.level.getEntity(id);
                check(mob!=null&&NativeMonsterMaterialDrops.eligible(mob,player),"Native tracked material authorization");
                mob.setHealth(.25F);
                check(mob.hurt(f.level.damageSources().playerAttack(player),1000F)&&!mob.isAlive(),"Actual survival-player-attributed death");
            }
            check(f.normal.completed()&&!f.instance.completed()&&!f.boss.activated()
                &&f.acquired(player,MonsterMaterialContent.SLIME_RESIDUE.get())==2,"Native normal-wave completion and two real materials");
            f.bossNotBefore=f.level.getGameTime()+20;
            check(f.boss.scheduledGameTime()>=f.bossNotBefore,"Persisted native next-wave delay");
            f.slimesDefeated=true;f.deadline();
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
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
            check(entity instanceof OrcWarriorEntity,"Actual native terminal Orc pool");
            f.mobs.add(entity.getUUID());
            var mob=(OrcWarriorEntity)entity;mob.setNoAi(true);
            check(NativeMonsterMaterialDrops.eligible(mob,player),"Actual tracked Orc material authorization");
            mob.setHealth(.25F);
            check(mob.hurt(f.level.damageSources().playerAttack(player),1000F)&&!mob.isAlive(),"Actual boss death");
            check(f.instance.completed()&&f.boss.completed()&&f.acquired(player,MonsterMaterialContent.ORC_WAR_SIGIL.get())==1,
                "Native terminal completion and one real Orc material");
            f.bossDefeated=true;f.deadline();return true;
        }catch(RuntimeException|Error failure){cleanup(player);throw failure;}
    }

    public static boolean finishWhenPortalReady(ServerPlayer player){
        var f=fixture(player);
        try{
            f.checkTime("return portal");
            if(!ProceduralDungeonCompletionHandler.hasMatchingReturnPortal(f.level,f.instanceId,""))return false;
            check(f.instance.completed()&&f.minedVerified&&f.slimesDefeated&&f.bossDefeated
                &&f.level.getBlockState(f.mined).isAir()
                &&f.orePositions.stream().filter(pos->f.level.getBlockState(pos).is(EquipmentContent.ARGENTITE_ORE.get())).count()==5,
                "Finite physical ore and complete ordered combat");
            evidence=Map.of("native_generator",true,"live_native_waves",2,"normal_deaths",2,"boss_deaths",1,
                "slime_materials",2,"orc_materials",1,"actual_player_block_break",true,"native_completed",true,
                "native_return_portal",true,"actual_portal_entry",false);
            cleanup(player);return true;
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
        DungeonSiteAllocator.releaseAll(f.level,f.lease);
    }
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private NativeOreTrialLiveProbe(){}
}
