package com.huntersandgates.test;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.SocietyPowerAccess;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyFamilyTargetGameTests {
    @GameTest(template="formation_arena",batch="native_family_target_retry",setupTicks=4,timeoutTicks=100)
    public static void movementRetriesReacquireTheValidTrialTargetAndReallyCast(GameTestHelper h){
        var f=new ManagedFamilyFixture(h,PowerFamily.fromId("super_speed").orElseThrow());
        var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(17,2,3));
        try{
            // Match FamilyKit: its controlled target replaces the managed fixture's original target.
            f.target.discard();target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
            var origin=h.absolutePos(BlockPos.ZERO);
            f.hunter.setPos(origin.getX()+3.5,origin.getY()+2,origin.getZ()+3.5);
            target.setPos(origin.getX()+17.5,origin.getY()+2,origin.getZ()+3.5);
            for(int x=0;x<=24;x++){
                h.setBlock(new BlockPos(x,1,3),Blocks.STONE);
                for(int y=2;y<=5;y++)h.setBlock(new BlockPos(x,y,3),Blocks.AIR);
            }
            h.assertTrue(SocietyPowerAccess.validTarget(f.hunter,target),"Controlled opponent must pass actual native hostility and visibility");
            f.hunter.setTarget(null);
            h.runAfterDelay(2,()->attempt(h,f,target,0));
        }catch(RuntimeException|Error failed){target.discard();f.close();throw failed;}
    }

    private static void attempt(GameTestHelper h,ManagedFamilyFixture f,LivingEntity target,int retries){
        try{
            var ability=PowerCatalog.get().abilities().get("super_speed_2");
            var state=NativePowerStorage.state(f.hunter).orElseThrow();int fatigue=f.fatigue();
            long nativeReady=f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            var targetPosition=target.position();
            // Reproduce CI's missing-target state between real scheduled native windows.
            f.hunter.setTarget(null);
            h.assertTrue(f.reacquireTrialTarget(target),"Actual controlled opponent can be reacquired");
            h.assertTrue(f.hunter.getTarget()==target&&target.position().equals(targetPosition),
                    "Preparation reacquires the actual Trial target without moving or replacing it");
            h.assertTrue(NativePowerStorage.state(f.hunter).orElseThrow().equals(state)&&f.fatigue()==fatigue
                    &&f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)==nativeReady,
                    "Reacquisition preserves native fatigue and cooldown/cadence state");
            // Native movement preparation below is a real tactical decision and
            // may legitimately update native cadence. It is not target setup.
            boolean ready=f.prepareForAbility(ability,target);
            if(!ready){
                h.assertTrue(retries<10,"Native movement decision must become available within the unchanged ten-retry budget");
                h.runAfterDelay(6,()->attempt(h,f,target,retries+1));return;
            }
            h.assertTrue(SocietyPowerAccess.mayAdvance(f.hunter),"Only the actual native approach intent admits movement");
            var start=f.hunter.position();
            h.assertTrue(PowerEngine.castNpc(f.hunter,ability)&&f.cooldown(ability.id())&&f.fatigue()>fatigue,
                    "Reacquired opponent permits a real Afterimage Rush with native fatigue and cooldown payment");
            h.runAfterDelay(12,()->{try(f){
                var decoys=h.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,f.hunter.getBoundingBox().inflate(40),
                        d->d.ownerId().equals(f.hunter.getUUID()));
                h.assertTrue(decoys.size()==2&&f.hunter.position().distanceToSqr(start)>.25,
                        "Actual paid cast creates both owned afterimages and moves the native hunter");
                target.discard();h.succeed();
            }catch(RuntimeException|Error failed){target.discard();throw failed;}});
        }catch(RuntimeException|Error failed){target.discard();f.close();throw failed;}
    }

    @GameTest(template="formation_arena",batch="native_family_target_retry",setupTicks=4,timeoutTicks=40)
    public static void nonmovementPrerequisiteReacquiresWithoutChangingResources(GameTestHelper h){
        try(var f=new ManagedFamilyFixture(h,PowerFamily.fromId("reinforcement").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get("reinforcement_1");
            h.assertTrue(ability.steps().stream().allMatch(s->s.type()==com.huntersandgates.platform.PowerCatalog.Operator.BUFF),
                    "The nonmovement fixture uses an actual native buff-only prerequisite");
            var target=f.target;
            h.assertTrue(SocietyPowerAccess.validTarget(f.hunter,target),"Actual native prerequisite opponent is valid");
            f.hunter.setTarget(null);
            var state=NativePowerStorage.state(f.hunter).orElseThrow();int fatigue=f.fatigue();
            long nativeReady=f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            var position=target.position();
            h.assertTrue(f.prepareForAbility(ability,target)&&f.hunter.getTarget()==target&&target.position().equals(position),
                    "Nonmovement prerequisite preparation retains the actual controlled opponent");
            h.assertTrue(NativePowerStorage.state(f.hunter).orElseThrow().equals(state)&&f.fatigue()==fatigue
                    &&f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)==nativeReady,
                    "Prerequisite reacquisition preserves actual resources, cooldowns and native cadence");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="native_family_target_retry",timeoutTicks=40)
    public static void movementPreparationNeverReacquiresInvalidControlledTargets(GameTestHelper h){
        try(var f=new ManagedFamilyFixture(h,PowerFamily.fromId("super_speed").orElseThrow())){
            var ability=PowerCatalog.get().abilities().get("super_speed_2");
            var neutral=h.spawnWithNoFreeWill(EntityType.SHEEP,new BlockPos(2,2,5));
            f.target.discard();f.hunter.setTarget(null);
            var state=NativePowerStorage.state(f.hunter).orElseThrow();int fatigue=f.fatigue();
            long nativeReady=f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY);
            h.assertTrue(!f.prepareForAbility(ability,null)&&!f.prepareForAbility(ability,f.target)
                    &&!f.prepareForAbility(ability,neutral)&&f.hunter.getTarget()==null,
                    "Missing, removed and native-neutral opponents never become an authorized fixture target");
            h.assertTrue(NativePowerStorage.state(f.hunter).orElseThrow().equals(state)&&f.fatigue()==fatigue
                    &&f.hunter.getPersistentData().getLong(HunterCombatAIManager.TAG_GLOBAL_READY)==nativeReady,
                    "Rejected target setup preserves native resources and deadlines");
            neutral.discard();
        }
        h.succeed();
    }
}
