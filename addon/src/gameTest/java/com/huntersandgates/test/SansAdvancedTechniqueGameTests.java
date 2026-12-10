package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansAdvancedTechniqueRules;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import static com.huntersandgates.families.sans.SansAdvancedTechniqueRules.*;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansAdvancedTechniqueGameTests {
    private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath("huntersgates","sans_dominion_control");
    private static void setup(TestHunters f,int level) {
        f.state().Level=level; f.state().prevLevel=level;
        PowerProfiles.ensureAwakening(f.player);
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
        f.state().Mana=HunterMana.maximum(f.player); f.state().MP=f.state().Mana;
        f.player.getFoodData().setFoodLevel(10); f.player.getFoodData().setSaturation(0);
        f.player.setDeltaMovement(Vec3.ZERO);
    }
    private static void paid(GameTestHelper h,TestHunters f,String id) {
        var a=PowerCatalog.get().abilities().get(id);
        h.assertTrue(PowerEvolution.canUse(f.player,a)&&NativeHunterAccess.hasLearned(f.player,a.name()),"Exact level and earned mastery enable "+id);
        double before=HunterMana.current(f.player);
        var receipts=new ArrayList<NativeCastCommits.Receipt>();
        try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()) {
            HunterAbilityRegistry.cast(f.player,a.name());
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().abilityId().equals(id)
                &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                &&receipts.getFirst().paidAmount()>0&&!receipts.getFirst().borrowed()
                &&HunterMana.current(f.player)==before-receipts.getFirst().paidAmount()
                &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",id),
                "One actual native mana debit and cooldown must precede "+id);
    }
    private static void close(TestHunters f,LivingEntity... targets) {
        PowerCombat.clear(f.player);
        for(var target:targets)target.discard();
        f.close();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansadvancedtechniquegametests_b1d5a3a8c521")
    public static void reconstructionPaysBeforeChannelAndHealsOnce(GameTestHelper h) {
        var f=FormationGameTests.prepare(h,PowerMastery.EXPERT);var p=f.player;
        try {
            setup(f,80);
            var a=PowerCatalog.get().abilities().get(RECONSTRUCTION);
            p.setHealth(p.getMaxHealth()*.5f);float before=p.getHealth(),heal=reconstruction(before,p.getMaxHealth());
            h.assertTrue(!PowerEngine.execute(p,a)&&p.getHealth()==before,"A direct engine call cannot start unpaid healing");
            f.state().MP=0;HunterAbilityRegistry.cast(p,a.name());
            h.assertTrue(p.getHealth()==before&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",RECONSTRUCTION),"Zero mana cannot start the channel");
            f.state().MP=HunterMana.maximum(p);paid(h,f,RECONSTRUCTION);
            h.assertTrue(p.getHealth()==before,"Payment alone is not immediate healing");
            h.runAfterDelay(12,()->{
                try{h.assertTrue(p.getHealth()==before,"No healing before the channel duration");}
                catch(RuntimeException|Error e){close(f);throw e;}
            });
            h.runAfterDelay(30,()->{
                try {
                    h.assertTrue(Math.abs(p.getHealth()-before-heal)<.01f,"Completed channel restores actual 30% max health");
                    double mana=HunterMana.current(p);float health=p.getHealth();HunterAbilityRegistry.cast(p,a.name());
                    h.assertTrue(p.getHealth()==health&&HunterMana.current(p)==mana,"Cooldown rejects repeat healing and payment");
                    close(f);h.succeed();
                }catch(RuntimeException|Error e){close(f);throw e;}
            });
        }catch(RuntimeException|Error e){close(f);throw e;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansadvancedtechniquegametests_28555fa999c6")
    public static void reconstructionMovementInterruptsWithoutRefund(GameTestHelper h) {
        var f=FormationGameTests.prepare(h,PowerMastery.EXPERT);var p=f.player;
        try {
            setup(f,80);p.setHealth(p.getMaxHealth()*.5f);float before=p.getHealth();
            paid(h,f,RECONSTRUCTION);double paidBalance=HunterMana.current(p);
            h.runAfterDelay(5,()->p.setPos(p.position().add(.8,0,0)));
            h.runAfterDelay(35,()->{
                try{
                    h.assertTrue(p.getHealth()==before&&HunterMana.current(p)==paidBalance
                            &&AbilityCooldowns.isOnCooldown(p,"huntersgates",RECONSTRUCTION),
                            "Interrupted paid channel neither heals nor refunds");
                    close(f);h.succeed();
                }catch(RuntimeException|Error e){close(f);throw e;}
            });
        }catch(RuntimeException|Error e){close(f);throw e;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sansadvancedtechniquegametests_1215aff092f4")
    public static void dominionRequiresPaymentRespectsResistanceAndReleasesOnExit(GameTestHelper h) {
        var f=FormationGameTests.prepare(h,PowerMastery.MASTER);var p=f.player;
        var target=FormationGameTests.enemy(h);
        var resistant=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(10,2,13));
        resistant.setNoGravity(true);
        try{
            setup(f,84);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            resistant.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            h.assertTrue(PowerTargets.hostiles(p,DOMINION_RADIUS,DOMINION_TARGETS).contains(target)
                    &&PowerTargets.hostiles(p,DOMINION_RADIUS,DOMINION_TARGETS).contains(resistant),"Both targets must be native-valid within the field");
            var a=PowerCatalog.get().abilities().get(DOMINION);
            h.assertTrue(!PowerEngine.execute(p,a),"Direct engine invocation cannot admit an unpaid domain");
            var step=a.steps().getFirst();
            var forged=PowerEngine.lease(p,DOMINION,step);
            h.assertTrue(forged!=null&&forged.valid(p),"The negative fixture needs an otherwise valid, unpaid lease");
            h.assertTrue(!PowerRuntime.area(p,DOMINION,step,p.position()),"Unpaid direct domain pulse must fail");
            PowerOperations.applyControl(p,target,"soul_dominion",15,forged);
            h.assertTrue(!PowerOperations.controlled(target,"soul_dominion")
                    &&target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(SLOW)==null,
                    "An ordinary step lease cannot grant a paid domain's movement control");
            double speed=target.getAttributeValue(Attributes.MOVEMENT_SPEED);float health=target.getHealth();
            paid(h,f,DOMINION);
            h.runAfterDelay(20,()->{
                try{
                    h.assertTrue(PowerOperations.controlled(target,"soul_dominion")
                            &&target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(SLOW)!=null
                            &&Math.abs(target.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed*.35)<.001
                            &&target.getHealth()==health,"Paid field applies real movement reduction without damage");
                    h.assertTrue(!PowerOperations.controlled(resistant,"soul_dominion")
                            &&resistant.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(SLOW)==null,"Full native resistance prevents the field's binding");
                    var foreignLease=PowerEngine.lease(p,DOMINION,step);
                    h.assertTrue(foreignLease!=null&&foreignLease.valid(p),"Negative fixture must retain an otherwise valid lease");
                    h.assertTrue(!PowerRuntime.area(p,DOMINION,step,p.position()),"Even a live paid domain cannot fund an unrelated direct pulse");
                    PowerOperations.applyControl(p,target,"soul_dominion",120,foreignLease);
                    h.assertTrue(!PowerOperations.controlledBy(p,target,"soul_dominion",foreignLease)
                            &&PowerOperations.controlled(target,"soul_dominion"),"An unrelated lease cannot replace the original paid control");
                    target.setPos(p.position().add(12,0,0));
                }catch(RuntimeException|Error e){close(f,target,resistant);throw e;}
            });
            h.runAfterDelay(25,()->{
                try{
                    h.assertTrue(!PowerOperations.controlled(target,"soul_dominion")
                            &&target.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(SLOW)==null
                            &&Math.abs(target.getAttributeValue(Attributes.MOVEMENT_SPEED)-speed)<.001,"Leaving the radius removes the source-owned modifier");
                    close(f,target,resistant);h.succeed();
                }catch(RuntimeException|Error e){close(f,target,resistant);throw e;}
            });
        }catch(RuntimeException|Error e){close(f,target,resistant);throw e;}
    }
}
