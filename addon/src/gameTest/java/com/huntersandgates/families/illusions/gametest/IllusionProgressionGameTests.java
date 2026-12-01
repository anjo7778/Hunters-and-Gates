package com.huntersandgates.families.illusions.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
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
public final class IllusionProgressionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=18000,batch="soul_illusion_journey")
    public static void actualNativeAttentionChangesEarnEveryIllusionStage(GameTestHelper helper) { new Journey(helper).start(); }
    private static final class Journey {
        final GameTestHelper helper;final FamilyTestFixture fixture;final Map<String,FamilyProgress> before;
        final double level;final String rank;final boolean system;
        LivingEntity enemy,opener;int stage=1,index;
        Journey(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("illusions").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();level=fixture.state().Level;
            rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("illusions"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("illusions").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        String primary() { return switch(PowerMastery.values()[stage]) {
            case INTERMEDIATE->"illusions_1";case ADVANCED->"illusions_illusory_marker";
            case EXPERT,MASTER->"illusions_mirage_corridor";case TRANSCENDENT->"illusions_theatre_of_mirrors";
            default->throw new IllegalStateException("No Beginner transition");
        }; }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close();throw failure; } }
        void start() { guard(()->{helper.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Illusions starts independently at Beginner");scenario();}); }
        LivingEntity threat() {
            var target=FamilyTestFixture.enemy(helper);var mob=(Mob)target;
            mob.setNoAi(false);mob.setTarget(fixture.player);return target;
        }
        void cast(String id) {
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(id).name())
                    &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Only earned and natively ready image skills are usable: "+id);
            double mana=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==mana-cost,
                    "Native image operations pay the survival registry once: "+id);
        }
        void scenario() { guard(()->{
            // Explicit scenario mana, never an intermediate combination refill.
            fixture.state().MP=HunterMana.maximum(fixture.player);
            if(stage==PowerMastery.MASTER.ordinal()) {
                opener=threat();cast("illusions_2");
                helper.runAfterDelay(12,()->guard(()->{
                    // The new image targets a genuinely active threat, not the
                    // already interrupted opener; no inactive-target credit.
                    opener.discard();opener=null;enemy=threat();cast(primary());helper.runAfterDelay(10,this::finish);
                }));
            } else { enemy=threat();cast(primary());helper.runAfterDelay(10,this::finish); }
        }); }
        void finish() { guard(()->{
            var transition=challenge();index++;
            var record=progress().evidence().get(transition.id());
            helper.assertTrue(progress().completed().contains(transition.id())||record!=null&&record.outcomes()>=index,
                    "A real admitted change of hostile attention proves "+transition.id()+" outcome "+index);
            enemy.discard();enemy=null;
            if(index<transition.outcomes()) {
                int pause=Math.max(125,Math.max(transition.minimumInterval()+30,PowerCatalog.get().abilities().get(primary()).cooldown()));
                helper.runAfterDelay(index%2==0?650:pause,this::scenario);return;
            }
            helper.assertTrue(progress().earned()==PowerMastery.values()[stage],"Illusion stages advance through actual independent milestones");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("illusions").equals(progress()),"Actual image milestones survive the native save codec");
            com.mojang.logging.LogUtils.getLogger().info("Illusions native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            PowerProfiles.ensureAwakening(fixture.player);
            if(++stage<PowerMastery.values().length){index=0;helper.runAfterDelay(650,this::scenario);return;}
            var after=PowerProgression.get(fixture.player).orElseThrow().families();
            helper.assertTrue(progress().completed().size()==5&&before.entrySet().stream().filter(e->!e.getKey().equals("illusions"))
                            .allMatch(e->e.getValue().equals(after.get(e.getKey())))&&fixture.state().Level==level
                            &&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                    "All five image milestones preserve actual identity, native level/rank, System and other families");
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("illusions_manifested_illusion").name()),
                    "The normal provisioning owner unlocks Manifested Illusion after actual Transcendence");
            close();helper.succeed();
        }); }
        void close() { if(enemy!=null)enemy.discard();if(opener!=null)opener.discard();fixture.close(); }
    }
}
