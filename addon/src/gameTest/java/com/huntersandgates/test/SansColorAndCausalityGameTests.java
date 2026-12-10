package com.huntersandgates.test;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansColorAndCausalityGameTests {
    private static TestHunters prepare(GameTestHelper h,PowerMastery mastery){
        var f=FormationGameTests.prepare(h,mastery);f.state().Level=100;f.state().prevLevel=100;
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static SansOrangeController orange(GameTestHelper h,TestHunters f){
        var found=h.getLevel().getEntitiesOfClass(SansOrangeController.class,f.player.getBoundingBox().inflate(24),c->c.ownedBy(f.player));
        h.assertTrue(found.size()==1,"One actual paid Orange field");return found.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sanscolorandcausalitygametests_6682c32f282c")
    public static void olderBluePreventsContradictoryOrangeAndNativeKnockbackIsNotVoluntary(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.EXPERT)){
            var target=FormationGameTests.enemy(h);try{
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("sans_blue_bones").name());var blue=FormationGameTests.only(h,f.player);
                for(int i=0;i<20;i++)blue.tick();
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("sans_orange_bones").name());var orange=orange(h,f);
                for(int i=0;i<20;i++)orange.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth()&&!SansBoneMotionRules.ruleAllowed(orange,target),"Stationary targets retain the older Blue safe response; new Orange cannot trap them");
                ((Mob)target).getMoveControl().setWantedPosition(target.getX()+1,target.getY(),target.getZ(),1);
                target.knockback(.6,-1,0);target.move(MoverType.SELF,new Vec3(.65,0,0));blue.tick();blue.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth(),"Actual native knockback cannot masquerade as voluntary Blue movement even with AI intent");
                blue.discard();h.assertTrue(SansBoneMotionRules.ruleAllowed(orange,target),"Removing the older source releases only its conflicting rule");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sanscolorandcausalitygametests_d036d263cd26")
    public static void orangeHitsStillnessButNativeAiMovementRetainsTheSafeResponse(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.EXPERT)){
            var target=FormationGameTests.enemy(h);try{
                HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("sans_orange_bones").name());var orange=orange(h,f);
                for(int i=0;i<14;i++)orange.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth(),"Orange's complete warning is harmless");
                ((Mob)target).getMoveControl().setWantedPosition(target.getX()+1,target.getY(),target.getZ(),1);
                target.move(MoverType.SELF,new Vec3(.3,0,0));orange.tick();orange.tick();
                h.assertTrue(target.getHealth()==target.getMaxHealth(),"Voluntary physical movement avoids active Orange exposure");
                orange.tick();orange.tick();h.assertTrue(target.getHealth()<target.getMaxHealth(),"Standing still after the warning receives real native damage");
                h.assertTrue(orange.appearance().rgb(com.huntersandgates.appearance.SansAppearance.Channel.BONE_GLOW)==SansOrangeController.COLOR,"Semantic orange remains distinct");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="class_job_sanscolorandcausalitygametests_686f625aedbd")
    public static void qualifiedCausalityPurchasesOneToldRecallAndCannotReplay(GameTestHelper h){
        try(var f=prepare(h,PowerMastery.TRANSCENDENT)){
            var target=FormationGameTests.enemy(h);try{
                target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
                var ability=PowerCatalog.get().abilities().get("sans_causality_lock");double before=HunterMana.current(f.player);
                h.assertTrue(!PowerEvolution.canUse(f.player,ability),"Old Transcendent alone does not authorize the new root");
                HunterAbilityRegistry.cast(f.player,ability.name());h.assertTrue(HunterMana.current(f.player)==before,"Incomplete qualification cannot charge a mark");
                SansQualificationFixture.newTranscendent(f.player);h.assertTrue(PowerEvolution.canUse(f.player,ability),"Explicit fixture certificates and trial qualify without granting a native job");
                HunterAbilityRegistry.cast(f.player,ability.name());int price=(int)Math.ceil(HunterMana.maximum(f.player)*.05);
                h.assertTrue(HunterMana.current(f.player)==before-price,"Native mark costs exactly5%");
                var sources=h.getLevel().getEntitiesOfClass(SansSpatialController.class,f.player.getBoundingBox().inflate(24),s->s.ownedBy(f.player));
                h.assertTrue(sources.size()==1,"One paid mark controller");var source=sources.getFirst();source.tick();Vec3 mark=target.position();
                target.setPos(mark.add(3,0,0));Vec3 displaced=target.position();
                h.assertTrue(source.recall(f.player)&&HunterMana.current(f.player)==before-2*price&&!source.recall(f.player),"One additional exact5% commits one recall, never another attempt");
                for(int i=0;i<11;i++)source.tick();h.assertTrue(target.position().equals(displaced),"The complete0.6-second recall tell precedes displacement");
                source.tick();h.assertTrue(target.position().distanceToSqr(mark)<.001&&source.isRemoved(),"Actual opposed target returns to the saved safe position once");
                h.assertTrue(AbilityCooldowns.isOnCooldown(f.player,"huntersgates",ability.id()),"Original25-second native mark cooldown remains active");
            }finally{target.discard();PowerCombat.clear(f.player);}
        }h.succeed();
    }
}
