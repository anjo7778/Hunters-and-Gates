package com.huntersandgates.test;

import com.google.gson.*;
import com.huntersandgates.platform.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.entity.HunterEntity;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FamilySafetyGameTests {
    private static final List<TestHunters> PLAYERS=new ArrayList<>();
    private static boolean cleanupRegistered;
    private static PowerCatalog.Step spec(PowerCatalog.Operator type,Object... pairs){
        Map<String,JsonElement> values=new HashMap<>();for(int i=0;i<pairs.length;i+=2)values.put((String)pairs[i],pairs[i+1] instanceof Number n?new JsonPrimitive(n):new JsonPrimitive(pairs[i+1].toString()));return new PowerCatalog.Step(type,Map.copyOf(values));
    }
    private static LivingEntity actor(GameTestHelper h){
        if(!cleanupRegistered){net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class,e->{PLAYERS.forEach(TestHunters::close);PLAYERS.clear();});cleanupRegistered=true;}
        var fixture=TestHunters.awakened(h);PLAYERS.add(fixture);var actor=fixture.player;
        com.huntersandgates.power.PowerProfiles.assignForTest(actor,com.huntersandgates.power.PowerFamily.fromId("vector_manipulation").orElseThrow());
        var pos=h.absolutePos(new BlockPos(3,2,2));actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);actor.setNoGravity(true);h.getLevel().addNewPlayer(actor);
        for(int i=0;i<61;i++)actor.tick();actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);actor.setHealth(20);return actor;
    }
    @GameTest(template="empty",timeoutTicks=50) public static void bindingAndStasisRestoreRealMovementAndAi(GameTestHelper h){
        var owner=actor(h);var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));target.setNoGravity(true);target.setNoAi(false);double base=target.getAttributeValue(Attributes.MOVEMENT_SPEED);
        PowerOperations.applyControl(owner,target,"root",10);h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"Root must bind the actual movement attribute");
        h.runAfterDelay(12,()->{h.assertTrue(target.getAttributeValue(Attributes.MOVEMENT_SPEED)==base,"Expired root restores native movement");PowerOperations.applyControl(owner,target,"stasis",10);h.assertTrue(target.isNoAi(),"Stasis suspends native AI");});
        h.runAfterDelay(25,()->{h.assertTrue(!target.isNoAi(),"Expired stasis restores original native AI");PowerRuntime.clear(owner);h.succeed();});
    }
    @GameTest(template="empty") public static void savedStasisCannotLeavePermanentNoAi(GameTestHelper h){
        var owner=actor(h);var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,5));target.setNoAi(false);PowerOperations.applyControl(owner,target,"stasis",100);
        var loaded=EntityType.HUSK.create(h.getLevel());loaded.load(target.saveWithoutId(new CompoundTag()));h.assertTrue(loaded.isNoAi(),"Fixture retains the actual saved NoAI state");
        PowerOperations.joined(new EntityJoinLevelEvent(loaded,h.getLevel(),true));h.assertTrue(!loaded.isNoAi(),"Disk load recovers original AI before joining");PowerRuntime.clear(owner);loaded.discard();h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=70) public static void temporalFieldBindsMultipleTargetsAndRestoresThem(GameTestHelper h){
        var owner=actor(h);var a=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));var b=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(4,2,4));a.setNoAi(false);b.setNoAi(false);a.setNoGravity(true);b.setNoGravity(true);
        PowerRuntime.activate(owner,"temporal_field",spec(PowerCatalog.Operator.DOMAIN,"mode","stasis","radius",6,"damage",0,"pulse_ticks",10,"duration_ticks",20,"target_limit",2));
        h.runAfterDelay(12,()->h.assertTrue(a.isNoAi()&&b.isNoAi()&&a.getAttributeValue(Attributes.MOVEMENT_SPEED)==0&&b.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"The real field must freeze multiple native targets"));
        h.runAfterDelay(45,()->{h.assertTrue(!a.isNoAi()&&!b.isNoAi()&&a.getAttributeValue(Attributes.MOVEMENT_SPEED)>0&&b.getAttributeValue(Attributes.MOVEMENT_SPEED)>0,"Expired field restores both native targets");PowerRuntime.clear(owner);owner.discard();h.succeed();});
    }
    @GameTest(template="empty",timeoutTicks=30) public static void reversalReflectsAnActualHostileArrow(GameTestHelper h){
        var owner=actor(h);var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,6));enemy.setNoGravity(true);
        PowerOperations.reactive(owner,"arrow_reversal",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"mode","reflect_projectiles","duration_ticks",20));
        Arrow arrow=EntityType.ARROW.create(h.getLevel());arrow.setOwner(enemy);arrow.setNoGravity(true);arrow.setPos(owner.getEyePosition().add(0,0,2.8));arrow.setDeltaMovement(0,0,-.3);h.getLevel().addFreshEntity(arrow);
        h.runAfterDelay(5,()->{h.assertTrue(arrow.getOwner()==owner&&arrow.getDeltaMovement().z>0,"Real arrow owner and velocity must reverse");PowerRuntime.clear(owner);arrow.discard();h.succeed();});
    }
    @GameTest(template="empty") public static void infinityStopsProjectileDamageButAllowsMelee(GameTestHelper h){
        var owner=actor(h);var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,6));
        PowerOperations.reactive(owner,"infinity",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"mode","infinity","duration_ticks",20));
        Arrow arrow=EntityType.ARROW.create(h.getLevel());arrow.setOwner(enemy);float health=owner.getHealth();owner.hurt(owner.damageSources().arrow(arrow,enemy),3);
        h.assertTrue(owner.getHealth()==health,"Infinity cancels a real projectile damage event");owner.invulnerableTime=0;owner.hurt(owner.damageSources().mobAttack(enemy),3);
        h.assertTrue(owner.getHealth()<health,"Infinity does not silently grant general invulnerability");PowerRuntime.clear(owner);arrow.discard();h.succeed();
    }
    @GameTest(template="empty") public static void phoenixRebirthIsSingleUse(GameTestHelper h){
        var owner=actor(h);PowerOperations.execute(owner,"rebirth",spec(PowerCatalog.Operator.REVIVE,"duration_ticks",100,"heal",8));
        owner.hurt(owner.damageSources().generic(),100);h.assertTrue(owner.isAlive()&&owner.getHealth()==8,"First real lethal hit triggers rebirth");owner.invulnerableTime=0;owner.hurt(owner.damageSources().generic(),100);
        h.assertTrue(!owner.isAlive(),"The same covenant cannot repeatedly resurrect");PowerRuntime.clear(owner);h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40) public static void phaseExpiryEscapesWallAndRestoresCollision(GameTestHelper h){
        h.setBlock(new BlockPos(3,1,2),Blocks.STONE);var owner=actor(h);Vec3 safe=owner.position();h.setBlock(new BlockPos(4,2,2),Blocks.STONE);h.setBlock(new BlockPos(4,3,2),Blocks.STONE);
        PowerOperations.execute(owner,"phase",spec(PowerCatalog.Operator.PHASE,"duration_ticks",10));h.assertTrue(owner.noPhysics,"Phase changes collision temporarily");owner.teleportTo(safe.x+1,safe.y,safe.z);
        h.runAfterDelay(15,()->{h.assertTrue(!owner.noPhysics&&owner.position().distanceToSqr(safe)<.01,"Expiry returns from solid blocks to the last safe position");PowerRuntime.clear(owner);h.succeed();});
    }
    @GameTest(template="empty") public static void sharedEffectBudgetRejectsPortalBeforeMoving(GameTestHelper h){
        var owner=actor(h);for(int i=0;i<3;i++)h.assertTrue(PowerRuntime.activate(owner,"ward_"+i,spec(PowerCatalog.Operator.BARRIER,"duration_ticks",100)),"Ward fits shared budget");
        h.assertTrue(PowerOperations.reactive(owner,"reactive",spec(PowerCatalog.Operator.AUTOMATIC_DEFENSE,"mode","chance","duration_ticks",100)),"Fourth state fits");
        Vec3 start=owner.position();h.assertTrue(!PowerOperations.execute(owner,"portal_over_budget",spec(PowerCatalog.Operator.PORTAL,"range",5,"duration_ticks",100))&&start.equals(owner.position()),"Rejected portal must not move the actor for free");
        PowerRuntime.clear(owner);h.assertTrue(PowerRuntime.activeCount(owner)+PowerOperations.activeCount(owner)==0,"Cleanup clears both state stores");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=100) public static void nativeNpcAutonomouslyCastsWithoutPlayerMana(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.fromId("fire").orElseThrow());
        fixture.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);fixture.target.setHealth(500);fixture.allowNativeDecisions();
        h.runAfterDelay(50,()->{try{h.assertTrue(fixture.cooldown("fire_1")&&fixture.target.getHealth()<500&&fixture.fatigue()>0,"Native target AI drives real family damage, saved deadlines and native fatigue");h.succeed();}finally{fixture.close();}});
    }
    @GameTest(template="empty",timeoutTicks=100) public static void injuredNativeNpcRecoversWithoutAnEnemy(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        var fixture=new ManagedFamilyFixture(h,com.huntersandgates.power.PowerFamily.fromId("healing").orElseThrow());var hunter=fixture.hunter;
        fixture.target.discard();hunter.setTarget(null);hunter.setHealth(4);
        h.runAfterDelay(45,()->{try{h.assertTrue(fixture.cooldown("healing_1")&&hunter.getHealth()>4&&fixture.fatigue()>0,"Injured managed hunter uses real healing and native fatigue outside combat");h.succeed();}finally{fixture.close();}});
    }
    @GameTest(template="empty") public static void defeatedSummonCannotFarmNativeProgression(GameTestHelper h){
        try(var fixture=TestHunters.awakened(h)){
            fixture.state().Player=true;double xp=fixture.state().Xp,level=fixture.state().Level;int vanillaXp=fixture.player.totalExperience;
            var pos=h.absolutePos(new BlockPos(3,2,2));fixture.player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            h.assertTrue(PowerRuntime.activate(fixture.player,"reward_safe_summon",spec(PowerCatalog.Operator.SUMMON,"entity","minecraft:skeleton","count",1,"duration_ticks",100)),"Actual native skeleton summon created");
            var summoned=h.getLevel().getEntitiesOfClass(LivingEntity.class,fixture.player.getBoundingBox().inflate(10),e->e.getPersistentData().getBoolean("huntersgates_temporary_summon")).getFirst();
            summoned.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(summoned.isRemoved()&&fixture.state().Xp==xp&&fixture.state().Level==level&&fixture.player.totalExperience==vanillaXp,"A defeated temporary construct must disappear without native XP or level rewards");
            var real=h.spawnWithNoFreeWill(EntityType.SKELETON,new BlockPos(3,2,5));real.hurt(fixture.player.damageSources().playerAttack(fixture.player),10000);
            h.assertTrue(real.isDeadOrDying()&&!real.isRemoved(),"Ordinary native mobs must retain their normal death pipeline");PowerRuntime.clear(fixture.player);
        }h.succeed();
    }
}
