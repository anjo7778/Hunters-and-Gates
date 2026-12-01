package com.huntersandgates.families.mind_manipulation.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class MindProgressionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=18000,batch="soul_cognition_journey")
    public static void allMentalStagesRequireActualIndependentNativeIntentOutcomes(GameTestHelper helper) { new Journey(helper).start(); }
    private static final class Journey {
        final GameTestHelper helper;final FamilyTestFixture fixture;final Map<String,FamilyProgress> before;
        final double level;final String rank;final boolean system;
        LivingEntity enemy,opener;int stage=1,index;
        Journey(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("mind_manipulation").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();level=fixture.state().Level;
            rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("mind_manipulation"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("mind_manipulation").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        String primary() { return switch(PowerMastery.values()[stage]) {
            case INTERMEDIATE->"mind_manipulation_1";case ADVANCED->"mind_manipulation_psychic_boundary";
            case EXPERT,MASTER->"mind_manipulation_conflicting_command";case TRANSCENDENT->"mind_manipulation_mental_theatre";
            default->throw new IllegalStateException("No Beginner transition");
        }; }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close();throw failure; } }
        void start() { guard(()->{helper.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The mental family starts independently at Beginner");scenario();}); }
        LivingEntity threat() {
            var target=FamilyTestFixture.enemy(helper);var mob=(Mob)target;
            mob.setNoAi(false);mob.setTarget(fixture.player);return target;
        }
        void cast(String id) {
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(id).name())
                    &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Only actual learned and natively ready mental skills are usable: "+id);
            double mana=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==mana-cost,
                    "Each actual intent operation pays native survival cost once: "+id);
        }
        void scenario() { guard(()->{
            // Explicit scenario reserves; no refill, reset or evidence insertion
            // occurs between the combination's actual native actions.
            fixture.state().MP=HunterMana.maximum(fixture.player);
            if(stage==PowerMastery.MASTER.ordinal()) {
                opener=threat();cast("mind_manipulation_1");
                helper.runAfterDelay(12,()->guard(()->{enemy=threat();cast(primary());helper.runAfterDelay(10,this::finish);}));
            } else { enemy=threat();cast(primary());helper.runAfterDelay(10,this::finish); }
        }); }
        void finish() { guard(()->{
            var transition=challenge();index++;
            var record=progress().evidence().get(transition.id());
            helper.assertTrue(progress().completed().contains(transition.id())||record!=null&&record.outcomes()>=index,
                    "A real useful native control of a distinct hostile intent proves "+transition.id()+" outcome "+index);
            enemy.discard();enemy=null;if(opener!=null){opener.discard();opener=null;}
            if(index<transition.outcomes()) {
                int pause=Math.max(125,Math.max(transition.minimumInterval()+30,PowerCatalog.get().abilities().get(primary()).cooldown()));
                helper.runAfterDelay(index%2==0?650:pause,this::scenario);return;
            }
            helper.assertTrue(progress().earned()==PowerMastery.values()[stage],"Mental mastery advances one earned stage at a time");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("mind_manipulation").equals(progress()),"Each actual mental transition survives native save encoding");
            com.mojang.logging.LogUtils.getLogger().info("Mind native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            PowerProfiles.ensureAwakening(fixture.player);
            if(++stage<PowerMastery.values().length){index=0;helper.runAfterDelay(650,this::scenario);return;}
            var after=PowerProgression.get(fixture.player).orElseThrow().families();
            helper.assertTrue(progress().completed().size()==5&&before.entrySet().stream().filter(e->!e.getKey().equals("mind_manipulation"))
                            .allMatch(e->e.getValue().equals(after.get(e.getKey())))&&fixture.state().Level==level
                            &&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                    "Five independently earned mental milestones grant no other family, native level/rank, identity or System");
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("mind_manipulation_bounded_cognition").name()),
                    "The native provisioning owner unlocks Bounded Cognition only after earned Transcendence");
            close();helper.succeed();
        }); }
        void close() { if(enemy!=null)enemy.discard();if(opener!=null)opener.discard();fixture.close(); }
    }
}
