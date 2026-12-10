package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.NewControlAdmission;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansSoulRefinementGameTests {
    private static TestHunters prepare(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);
        f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
        f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
        net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static void cast(TestHunters f,String id){HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get(id).name());}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=180,batch="class_job_sanssoulrefinementgametests_27d419f1650a")
    public static void soulShatterRequiresPaidOutcomesAndExpiresEachStackIndependently(GameTestHelper h){
        var f=prepare(h);var target=FormationGameTests.enemy(h);target.setPos(f.player.position().add(0,0,3));
        target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.5);
        Runnable close=()->{SansSoulRefinements.cleanse(target);PowerCombat.clear(f.player);target.discard();f.close();};
        try{
            f.state().MP=0;float hp=target.getHealth();cast(f,"sans_soul_impact");
            h.assertTrue(target.getHealth()==hp&&SansSoulRefinements.stacks(target)==0,"Rejected unpaid execution grants neither damage nor resistance pressure");
            f.state().MP=f.state().Mana;double mana=HunterMana.current(f.player);cast(f,"sans_soul_impact");
            h.assertTrue(HunterMana.current(f.player)<mana&&target.getHealth()<hp&&SansSoulRefinements.stacks(target)==1,"A real paid native soul hit earns exactly one stack");
            h.assertTrue(Math.abs(SansSoulRefinements.resistance(target,.5)-.475)<.00001&&SansSoulRefinements.resistance(target,1)==1,"Only partial resistance is reduced; full immunity remains exact");
            h.runAfterDelay(21,()->{try{
                target.setPos(f.player.position().add(0,0,3));cast(f,"sans_soul_grip");
                h.assertTrue(SansSoulRefinements.stacks(target)==2,"A separately paid useful control after one second adds its own stack");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(42,()->{try{
                target.setPos(f.player.position().add(0,0,3));cast(f,"sans_soul_crush");
                h.assertTrue(SansSoulRefinements.stacks(target)==3&&Math.abs(SansSoulRefinements.resistance(target,.5)-.425)<.00001,"Three distinct paid outcomes reach the bounded fifteen-percent relative reduction");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(125,()->{try{h.assertTrue(SansSoulRefinements.stacks(target)==2,"The first six-second stack expires without refreshing the other two");}catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(130,()->{try{
                target.removeAllEffects();h.assertTrue(SansSoulRefinements.stacks(target)==0,"The actual native full cleanse clears the remaining pressure");
                close.run();h.succeed();
            }catch(RuntimeException|Error error){close.run();throw error;}});
        }catch(RuntimeException|Error error){close.run();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_sanssoulrefinementgametests_d1cbcbd43d19")
    public static void marionetteUsesCapturedViewAndFreedomAfterActualControl(GameTestHelper h){
        var f=prepare(h);var target=FormationGameTests.enemy(h);
        Runnable close=()->{PowerCombat.clear(f.player);target.discard();f.close();};
        try{
            cast(f,"sans_soul_marionette");
            var source=h.getLevel().getEntitiesOfClass(SansSoulController.class,f.player.getBoundingBox().inflate(10),s->s.ownedBy(f.player)).getFirst();
            h.runAfterDelay(1,()->{try{
                f.player.setYRot(90);h.assertTrue(source.captureView(f.player),"Owner can capture native view for this already-paid link");f.player.setYRot(0);
                var before=target.position();h.assertTrue(source.impulse(f.player,SansSoulController.Impulse.PUSH),"First resisted impulse admitted");
                h.assertTrue(target.getX()<before.x-2.9&&Math.abs(target.getZ()-before.z)<.02,"Forward follows captured view instead of current view or radial target direction");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(16,()->{try{
                var before=target.position();h.assertTrue(NewControlAdmission.freedomTicks(target)<15&&!source.impulse(f.player,SansSoulController.Impulse.PUSH)
                        &&target.position().equals(before),"Fifteen ticks after impulse start is not a fresh fifteen-tick response window");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(36,()->{try{
                h.assertTrue(NewControlAdmission.freedomTicks(target)>=15,"Actual completed control interval leaves a full response window");
                h.getLevel().getServer().getCommands().performPrefixedCommand(f.player.createCommandSourceStack(),"huntersans marionette view");
                var before=target.position();h.assertTrue(source.impulse(f.player,SansSoulController.Impulse.PUSH)&&target.getZ()>before.z+.5,"Recaptured native view guides the next diminished impulse");
                h.getLevel().getServer().getCommands().performPrefixedCommand(f.player.createCommandSourceStack(),"huntersans marionette release");
                h.assertTrue(source.isRemoved(),"The narrow public Release command immediately ends this paid link");close.run();h.succeed();
            }catch(RuntimeException|Error error){close.run();throw error;}});
        }catch(RuntimeException|Error error){close.run();throw error;}
    }
}
