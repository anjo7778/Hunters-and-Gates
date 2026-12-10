package com.huntersandgates.test;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SoulMechanicsGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_soulmechanicsgametests_f1217d931c3a")
    public static void retributionCoexistsWithBlueSoulAndCleansesWithoutRemovingItsGravity(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.EXPERT);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_soul").name());
        fixture.state().MP=net.solocraft.api.HunterMana.maximum(actor);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_karmic_retribution").name());float health=target.getHealth();
        h.runAfterDelay(22,()->{try(fixture){
            h.assertTrue(PowerOperations.controlled(target,"blue_soul")&&PowerOperations.controlled(target,"karma")&&target.getHealth()<health,
                    "Attributed retribution pulses coexist with the separately owned blue-soul gravity lease");
            h.assertTrue(com.huntersandgates.platform.PowerTargets.cleanse(target)&&!PowerOperations.controlled(target,"karma")
                    &&PowerOperations.controlled(target,"blue_soul"),"Cleansing retribution does not erase an unrelated physical control lease");
            PowerCombat.clear(actor);target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70,batch="class_job_soulmechanicsgametests_b39a6ef32b82")
    public static void blueSoulConstrainsARealJumpWithoutFreezingHorizontalMotion(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        boolean originalAi=((Mob)target).isNoAi(),originalGravity=target.isNoGravity();double initialY=target.getY();
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_soul").name());target.setDeltaMovement(.2,.9,.1);
        h.runAfterDelay(2,()->{try(fixture){
            h.assertTrue(PowerOperations.controlled(target,"blue_soul")&&target.getDeltaMovement().y<=.25&&target.getY()>initialY+.1,
                    "The real server gravity lease reduces an upward jump");
            Vec3 position=target.position();target.move(MoverType.SELF,new Vec3(.3,0,0));
            h.assertTrue(target.position().distanceToSqr(position)>.05&&((Mob)target).isNoAi()==originalAi&&target.isNoGravity()==originalGravity,
                    "Blue Soul retains horizontal motion and preserves preexisting native AI/gravity flags");
            var markers=h.getLevel().getEntitiesOfClass(PowerEffectEntity.class,target.getBoundingBox().inflate(2),e->e.ownedBy(actor)&&e.style()==PowerEffectEntity.SOUL_STATE);
            h.assertTrue(markers.size()==1,"The mechanical soul state has its own licensed visible marker");
            PowerCombat.clear(actor);h.assertTrue(!PowerOperations.controlled(target,"blue_soul")&&markers.getFirst().isRemoved(),"Cleanup removes both imposed gravity and its marker");target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_soulmechanicsgametests_2b225c104422")
    public static void reversalRaisesTheNativeBodyButCapsItsImposedHeight(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.EXPERT);var actor=fixture.player;var target=FormationGameTests.enemy(h);double originalY=target.getY();
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_gravity_reversal").name());
        h.runAfterDelay(20,()->{try(fixture){
            h.assertTrue(target.getY()>originalY+1&&target.getY()<=originalY+3.01,"A real body rises through a bounded three-block gravity interval");
            PowerCombat.clear(actor);h.assertTrue(!PowerOperations.controlled(target,"gravity_reverse")&&target.isNoGravity(),"Reversal ends without overwriting the target's original gravity setting");target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_soulmechanicsgametests_c4946658dd7d")
    public static void emergencyShortcutRespondsToARealArrowOnlyOnce(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.EXPERT);var actor=fixture.player;var enemy=FormationGameTests.enemy(h);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_emergency_shortcut").name());actor.setHealth(2);Vec3 before=actor.position();
        var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(enemy);arrow.setNoGravity(true);arrow.setBaseDamage(10);
        arrow.setPos(actor.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);
        h.runAfterDelay(6,()->{try(fixture){
            h.assertTrue(actor.isAlive()&&actor.position().distanceToSqr(before)>1,"A real lethal hostile projectile triggers a collision-safe emergency escape");
            actor.setHealth(actor.getMaxHealth());actor.invulnerableTime=0;enemy.setPos(actor.position().add(0,0,2));Vec3 escaped=actor.position();float health=actor.getHealth();
            actor.hurt(actor.damageSources().mobAttack(enemy),4);
            h.assertTrue(actor.getHealth()<health&&actor.position().distanceToSqr(escaped)<.001,"The spent response cannot grant another free evasion or permanent immunity");
            PowerCombat.clear(actor);arrow.discard();enemy.discard();h.succeed();
        }});
    }
}
