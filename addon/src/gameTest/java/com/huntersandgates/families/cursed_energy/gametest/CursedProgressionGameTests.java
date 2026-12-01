package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CursedProgressionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=2200,batch="soul_cursed_guard_journey")
    public static void reinforcementAdvancesThroughActuallyPreventedDamageRatherThanUnattributedBuffHits(GameTestHelper helper) {
        new GuardJourney(helper).start();
    }
    /** This independent fixture starts at Intermediate. Beginner's charged-hit
     * transition remains separately blocked on the reproduced shared SC-006. */
    private static final class GuardJourney {
        final GameTestHelper helper;final FamilyTestFixture fixture;
        final double level;final String rank;final boolean system;
        Mob enemy;int outcomes;
        GuardJourney(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("cursed_energy").orElseThrow());
            var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("cursed_energy");
            helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                    portfolio.progress("cursed_energy",old.preserveLegacy(PowerMastery.INTERMEDIATE,old.legacyAbilities()))),
                    "Explicit independent Intermediate fixture, with no inserted useful evidence");
            PowerProfiles.ensureAwakening(fixture.player);
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("cursed_energy");}
        void guard(Runnable action){try{action.run();}catch(Throwable failure){close();throw failure;}}
        void start(){guard(()->{
            helper.assertTrue(progress().earned()==PowerMastery.INTERMEDIATE&&progress().evidence().isEmpty(),
                    "This guard transition begins without manufactured milestone evidence");
            scenario();
        });}
        void scenario(){guard(()->{
            // Explicit reserves for an independent hostile encounter. No refill
            // or readiness mutation occurs between the cast and its real hit.
            fixture.state().MP=HunterMana.maximum(fixture.player);
            enemy=(Mob)FamilyTestFixture.enemy(helper);enemy.setTarget(fixture.player);
            enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
            String id="cursed_energy_2";
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"The native reinforcement cooldown expires normally");
            double mana=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==mana-cost,
                    "A real native reinforcement cast spends its survival cost once");
            helper.runAfterDelay(3,()->guard(()->{
                enemy.doHurtTarget(fixture.player);
                helper.runAfterDelay(3,this::finish);
            }));
        });}
        void finish(){guard(()->{
            outcomes++;
            var evidence=progress().evidence().get("cursed_energy_advanced");
            helper.assertTrue(progress().completed().contains("cursed_energy_advanced")||evidence!=null&&evidence.outcomes()>=outcomes,
                    "Actual prevented hostile damage earns the reinforcement transition outcome "+outcomes);
            enemy.discard();enemy=null;
            if(outcomes<4){helper.runAfterDelay(outcomes%2==0?650:200,this::scenario);return;}
            helper.assertTrue(progress().earned()==PowerMastery.ADVANCED&&progress().completed().contains("cursed_energy_advanced"),
                    "Four spaced hostile guard outcomes earn exactly the next Cursed stage");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("cursed_energy").equals(progress())&&fixture.state().Level==level
                            &&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                    "Earned guard progress survives the native codec without changing level, rank or System identity");
            close();helper.succeed();
        });}
        void close(){if(enemy!=null)enemy.discard();fixture.close();}
    }
}
