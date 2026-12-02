package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.families.cursed_energy.CursedExpression;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CursedMasteryJourneyGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=26000,batch="soul_cursed_mastery_journey")
    public static void allCursedStagesNeedActualChargedHitsGuardsAndPreparedContacts(GameTestHelper helper){new Journey(helper).start();}
    private CursedMasteryJourneyGameTests() {}
    private static final class Journey {
        final GameTestHelper helper;final FamilyTestFixture fixture;final Map<String,FamilyProgress> before;
        final double level;final String rank;final boolean system;
        Mob enemy,opener;int stage=1,index;float beforePrimary;net.minecraft.world.phys.Vec3 primaryOrigin;
        Journey(GameTestHelper helper){
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("cursed_energy").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
            fixture.state().MP=HunterMana.maximum(fixture.player);
        }
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("cursed_energy");}
        MasteryChallenge challenge(){return PowerMasteryCatalog.challenges("cursed_energy").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();}
        String primary(){return switch(PowerMastery.values()[stage]){
            case INTERMEDIATE->"cursed_energy_1";case ADVANCED->"cursed_energy_2";case EXPERT->"cursed_energy_divergent_strike";
            case MASTER->"cursed_energy_precision_black_flash";case TRANSCENDENT->"cursed_energy_personal_domain";
            default->throw new IllegalStateException("No Beginner transition");};}
        void guard(Runnable action){try{action.run();}catch(Throwable failure){close();throw failure;}}
        void start(){guard(()->{
            helper.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty()&&progress().evidence().isEmpty(),
                    "The Cursed journey begins without seeded stages or useful evidence");
            helper.assertTrue(!NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("cursed_energy_refined_cursed_expression").name()),
                    "The Transcendent expression is not provisioned at Beginner");
            scenario();
        });}
        Mob threat(){var target=(Mob)FamilyTestFixture.enemy(helper);target.setTarget(fixture.player);
            target.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);return target;}
        void cast(String id){
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(id).name())
                            &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),
                    "Only an actually earned, normally ready Cursed technique may be cast: "+id);
            double mana=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==mana-cost,
                    "Each real native survival cast pays exactly once: "+id+" mana="+mana+" after="+HunterMana.current(fixture.player));
        }
        void scenario(){guard(()->{
            // The first earned transition has no post-setup refill. Later
            // independent encounter reserves are explicit; combinations receive
            // no helper refill between their actual paid preparation/actions.
            if(stage>PowerMastery.INTERMEDIATE.ordinal())fixture.state().MP=HunterMana.maximum(fixture.player);
            if(stage==PowerMastery.MASTER.ordinal())opener=threat();else enemy=threat();
            if(stage<=PowerMastery.ADVANCED.ordinal()){
                beforePrimary=enemy.getHealth();cast(primary());
                helper.runAfterDelay(3,()->guard(()->{
                    if(stage==PowerMastery.ADVANCED.ordinal())enemy.doHurtTarget(fixture.player);else fixture.player.attack(enemy);
                    helper.runAfterDelay(3,this::finish);
                }));return;
            }
            cast("cursed_energy_cursed_flow");
            helper.runAfterDelay(8,()->guard(()->{
                if(stage==PowerMastery.MASTER.ordinal()){
                    cast("cursed_energy_binding_residue");
                    helper.runAfterDelay(10,()->guard(()->{
                        fixture.player.attack(opener);helper.runAfterDelay(3,()->secondary(0));
                    }));
                }else if(stage==PowerMastery.TRANSCENDENT.ordinal()){
                    // The original free victim escaped the five-block Domain
                    // through real knockback. Spend an actually earned binding
                    // node/cast to contain this threat; never move it back or
                    // relax the Domain's escape and native hurt-window rules.
                    cast("cursed_energy_binding_residue");
                    helper.runAfterDelay(10,()->guard(()->{
                        fixture.player.attack(enemy);helper.runAfterDelay(24,()->guard(()->{
                            helper.assertTrue(com.huntersandgates.platform.PowerOperations.controlled(enemy,"root"),
                                    "A separately paid prepared binding holds the actual threat inside its contested Domain");
                            preparedPrimary();
                        }));
                    }));
                }else preparedPrimary();
            }));
        });}
        void secondary(int retries){guard(()->{
            if(com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(fixture.player)
                    ||AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",primary())){
                helper.assertTrue(retries<40,"A real native recovery window must open without deadline edits");
                helper.runAfterDelay(2,()->secondary(retries+1));return;
            }
            helper.assertTrue(com.huntersandgates.platform.PowerOperations.controlled(opener,"root"),"Binding Residue supplies the real useful combination opener");
            enemy=threat();enemy.teleportTo(enemy.getX()+.7,enemy.getY(),enemy.getZ());preparedPrimary();
        });}
        void preparedPrimary(){
            beforePrimary=enemy.getHealth();primaryOrigin=fixture.player.position();cast(primary());
            helper.runAfterDelay(10,()->guard(()->{fixture.player.attack(enemy);helper.runAfterDelay(40,this::finish);}));
        }
        void finish(){guard(()->{
            if(stage!=PowerMastery.ADVANCED.ordinal())helper.assertTrue(enemy.getHealth()<beforePrimary,"The current Cursed scenario produces actual native HP loss");
            if(stage>=PowerMastery.EXPERT.ordinal()){
                var fields=helper.getLevel().getEntitiesOfClass(CursedExpression.class,fixture.player.getBoundingBox().inflate(24),
                        field->field.ownedBy(fixture.player)&&field.sourceAbility().equals(primary()));
                helper.assertTrue(fields.size()==1&&fields.getFirst().confirmedReactions()==1,
                        "A paid prepared expression produces its own single admitted useful release: stage="+stage+" index="+index+" id="+primary()
                                +" fields="+fields.stream().map(field->field.mode()+" nodes="+field.nodes()+" confirmed="+field.confirmedReactions()+" age="+field.controllerAge()+" position="+field.position()).toList()
                                +" origin="+primaryOrigin+" caster="+fixture.player.position()+" victim="+enemy.position()+" velocity="+enemy.getDeltaMovement()
                                +" health="+enemy.getHealth()+" before="+beforePrimary+" hurtWindow="+enemy.invulnerableTime+" noGravity="+enemy.isNoGravity()+" noAI="+enemy.isNoAi());
            }
            var transition=challenge();index++;var evidence=progress().evidence().get(transition.id());
            helper.assertTrue(progress().completed().contains(transition.id())||evidence!=null&&evidence.outcomes()>=index,
                    "Actual charged damage, guard or prepared outcome proves "+transition.id()+" outcome "+index+": "+progress());
            enemy.discard();enemy=null;if(opener!=null){opener.discard();opener=null;}
            if(index<transition.outcomes()){
                // Let real flow, charge and reinforcement lifetimes end as well
                // as native cooldowns. Quiet intervals create new encounters.
                helper.runAfterDelay(index%2==0?650:Math.max(300,transition.minimumInterval()+30),this::scenario);return;
            }
            helper.assertTrue(progress().earned()==PowerMastery.values()[stage],"Each Cursed stage is independently earned in order");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("cursed_energy").equals(progress()),"Each actual earned transition survives the native save codec");
            com.mojang.logging.LogUtils.getLogger().info("Cursed native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            PowerProfiles.ensureAwakening(fixture.player);
            if(++stage<PowerMastery.values().length){index=0;helper.runAfterDelay(650,this::scenario);return;}
            var after=PowerProgression.get(fixture.player).orElseThrow().families();
            helper.assertTrue(progress().completed().size()==5&&fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                            &&NativeHunterAccess.isSystemPlayer(fixture.player)==system&&before.entrySet().stream().filter(e->!e.getKey().equals("cursed_energy"))
                            .allMatch(e->e.getValue().equals(after.get(e.getKey()))),"All six Cursed stages preserve native level/rank/System and other families");
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("cursed_energy_refined_cursed_expression").name()),
                    "The individual Transcendent expression is provisioned only after its actual earned stage");
            close();helper.succeed();
        });}
        void close(){if(enemy!=null)enemy.discard();if(opener!=null)opener.discard();fixture.close();}
    }
}
