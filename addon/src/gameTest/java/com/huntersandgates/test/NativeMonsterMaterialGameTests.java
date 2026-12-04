package com.huntersandgates.test;

import com.huntersandgates.bestiary.*;
import com.huntersandgates.equipment.MonsterMaterialContent;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeMonsterMaterialGameTests {
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=60)
    public static void trackedNativeSlimePaysOneMaterialButCommandSlimeDoesNot(GameTestHelper helper){
        verifySpecies(helper,MonsterEntities.GREEN_SLIME.get(),MonsterMaterialContent.SLIME_RESIDUE.get());
    }
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=60)
    public static void trackedNativeOrcPaysOneMaterialButCommandOrcDoesNot(GameTestHelper helper){
        verifySpecies(helper,MonsterEntities.ORC_WARRIOR.get(),MonsterMaterialContent.ORC_WAR_SIGIL.get());
    }
    @GameTest(template="empty",batch="gate_deposit",timeoutTicks=60)
    public static void trackedNativeDragonPaysOneMaterialButCommandDragonDoesNot(GameTestHelper helper){
        verifySpecies(helper,MonsterEntities.YOUNG_DRAGON.get(),MonsterMaterialContent.YOUNG_DRAGON_SCALE.get());
    }
    private static void verifySpecies(GameTestHelper helper,EntityType<? extends TimedMeleeMonster> species,Item reward){
        var level=helper.getLevel();
        var registry=DungeonInstanceSavedData.get(level);
        UUID id=UUID.randomUUID();
        var base=helper.absolutePos(new BlockPos(1,2,1));
        var spawn=base.offset(3,0,3);
        for(int x=0;x<7;x++)for(int z=0;z<7;z++)
            level.setBlockAndUpdate(base.offset(x,-1,z),Blocks.STONE.defaultBlockState());
        var created=registry.create(id,ResourceLocation.parse("huntersgates:species_fixture"),level.dimension(),71L,1,level.getGameTime());
        helper.assertTrue(created.success()&&created.value()!=null,"Actual native instance");
        var instance=created.value();
        TimedMeleeMonster mob=null,untracked=null;
        var area=new AABB(Vec3.atLowerCornerOf(base.offset(-1,-1,-1)),Vec3.atLowerCornerOf(base.offset(8,6,8)));
        var originals=level.getEntitiesOfClass(ItemEntity.class,area).stream().map(ItemEntity::getUUID).toList();
        try(var fixture=TestHunters.awakened(helper);var stranger=TestHunters.awakened(helper)){
            var player=fixture.player;player.setPos(base.getX()+1.5,base.getY(),base.getZ()+1.5);
            helper.assertTrue(instance.addParticipant(player.getUUID()),"Native participant");
            helper.assertTrue(instance.setPlayerStart(base)&&instance.setExit(base.offset(6,0,6)),"Native start and exit");
            helper.assertTrue(instance.addRoom("species",ResourceLocation.parse("huntersgates:species_fixture_room"),Rotation.NONE,
                new DungeonInstanceSavedData.Bounds(base.offset(0,-1,0),base.offset(6,4,6))),"Native room");
            var added=instance.createEncounter("slimes",ResourceLocation.parse("huntersgates:slime_fixture_pool"),false,1,1);
            helper.assertTrue(added.success()&&added.value()!=null,"Native encounter");
            var encounter=added.value();
            helper.assertTrue(encounter.addMarker("slime_1","normal",spawn)&&encounter.activate(),"Native marker and activation");
            var spec=new DungeonMobLevelAdapter.SpawnSpec(id.toString(),"slimes","slime_1",DungeonMobLevelAdapter.MobRole.NORMAL,1);
            var spawned=DungeonMobLevelAdapter.spawnExact(level,species,spawn,0F,spec);
            helper.assertTrue(spawned.succeeded()&&spawned.mob() instanceof TimedMeleeMonster&&spawned.mob().getType()==species,"Actual native spawn path: "+spawned.failure()+" "+spawned.message());
            mob=(TimedMeleeMonster)spawned.mob();
            mob.setNoAi(true);mob.setNoGravity(true);
            if(!encounter.trackedMobs().contains(mob.getUUID()))encounter.trackMob(mob.getUUID());
            registry.setDirty();
            helper.assertTrue(NativeMonsterMaterialDrops.eligible(mob,player),"Tracked mob is eligible for enrolled survival hunter");
            helper.assertTrue(!NativeMonsterMaterialDrops.eligible(mob,stranger.player),"Outsider denied");
            player.setPos(base.getX()+20.5,base.getY(),base.getZ()+20.5);
            helper.assertTrue(!NativeMonsterMaterialDrops.eligible(mob,player),"Enrolled player outside the native room denied");
            player.setPos(base.getX()+1.5,base.getY(),base.getZ()+1.5);
            untracked=species.create(level);
            helper.assertTrue(untracked!=null,"Command-style test mob");
            untracked.setPos(base.getX()+1.5,base.getY(),base.getZ()+4.5);untracked.setNoAi(true);untracked.setNoGravity(true);
            helper.assertTrue(level.addFreshEntity(untracked),"Untracked test mob spawned");
            helper.assertTrue(!NativeMonsterMaterialDrops.eligible(untracked,player),"Ordinary mob has no native provenance");
            // Native registration, rather than type alone or any copied entity tags, authorizes drops.
            untracked.getPersistentData().merge(mob.getPersistentData().copy());
            helper.assertTrue(!NativeMonsterMaterialDrops.eligible(untracked,player),"Copied native tags cannot forge the tracked UUID");
            untracked.setHealth(.25F);
            untracked.hurt(level.damageSources().playerAttack(player),1000F);
            helper.assertTrue(count(level,area,originals,reward)==0,"Untracked death has no species material");
            mob.setHealth(.25F);
            mob.hurt(level.damageSources().playerAttack(player),1000F);
            helper.assertTrue(!mob.isAlive()&&count(level,area,originals,reward)==1,"Real attributed death produces one actual item");
            mob.hurt(level.damageSources().playerAttack(player),1000F);
            helper.assertTrue(count(level,area,originals,reward)==1,"No repeat payout on dead mob");
            // Real native missing-mob recovery can reset a marker and assign a new
            // entity UUID. It must not recreate an already extracted material.
            var originalId=mob.getUUID();
            mob.discard();untracked.discard();
            helper.assertTrue(encounter.resetProgress()&&encounter.activate(),"Native encounter recovery fixture");
            var recovered=DungeonMobLevelAdapter.spawnExact(level,species,spawn,0F,spec);
            helper.assertTrue(recovered.succeeded()&&recovered.mob() instanceof TimedMeleeMonster,"Native replacement spawned");
            mob=(TimedMeleeMonster)recovered.mob();
            mob.setNoAi(true);mob.setNoGravity(true);
            if(!encounter.trackedMobs().contains(mob.getUUID()))encounter.trackMob(mob.getUUID());
            registry.setDirty();
            helper.assertTrue(!originalId.equals(mob.getUUID())&&!NativeMonsterMaterialDrops.eligible(mob,player),
                "Replacement entity UUID does not reset marker receipt");
            mob.setHealth(.25F);mob.hurt(level.damageSources().playerAttack(player),1000F);
            helper.assertTrue(!mob.isAlive()&&count(level,area,originals,reward)==1,"Recovered marker cannot pay again");
            for(String name:List.of("resonance_crystal_from_orc","flame_crystal_from_dragon","resonance_crystal_from_slime")){
                helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",name)).isPresent(),"Material catalyst recipe loaded");
            }
        }finally{
            if(mob!=null)mob.discard();if(untracked!=null)untracked.discard();
            registry.remove(id);registry.setDirty();
            for(var item:level.getEntitiesOfClass(ItemEntity.class,area))if(!originals.contains(item.getUUID()))item.discard();
        }
        helper.succeed();
    }
    private static int count(net.minecraft.server.level.ServerLevel level,net.minecraft.world.phys.AABB area,List<UUID> originals,Item item){
        return level.getEntitiesOfClass(ItemEntity.class,area,e->!originals.contains(e.getUUID())&&e.getItem().is(item))
            .stream().mapToInt(e->e.getItem().getCount()).sum();
    }
}
