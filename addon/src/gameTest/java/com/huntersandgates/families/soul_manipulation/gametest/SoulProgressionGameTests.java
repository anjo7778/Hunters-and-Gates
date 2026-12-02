package com.huntersandgates.families.soul_manipulation.gametest;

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
public final class SoulProgressionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=18000,batch="soul_identity_journey")
    public static void allSoulStagesNeedRealControlAndProtectionWithoutGrantingAuthority(GameTestHelper helper) { new Journey(helper).start(); }
    private static final class Journey {
        final GameTestHelper helper;final FamilyTestFixture fixture;final Map<String,FamilyProgress> before;
        final double level;final String rank;final boolean system;
        LivingEntity enemy,opener;int stage=1,index;
        Journey(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();level=fixture.state().Level;
            rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("soul_manipulation"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("soul_manipulation").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        String primary() { return switch(PowerMastery.values()[stage]) {
            case INTERMEDIATE->"soul_manipulation_1";case ADVANCED,MASTER->"soul_manipulation_2";
            case EXPERT->"soul_manipulation_soul_pin";case TRANSCENDENT->"soul_manipulation_soul_constellation";
            default->throw new IllegalStateException("No Beginner transition");
        }; }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close();throw failure; } }
        void start() { guard(()->{helper.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The soul family starts independently at Beginner");scenario();}); }
        LivingEntity threat() {
            var target=FamilyTestFixture.enemy(helper);((Mob)target).setTarget(fixture.player);return target;
        }
        void cast(String id) {
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(id).name())
                    &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Only actual earned and natively ready soul skills are usable: "+id);
            double mana=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==mana-cost,
                    "Each soul action pays the actual native survival registry once: "+id+" mana="+mana+" cost="+cost
                            +" after="+HunterMana.current(fixture.player)+" cooldown="+AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id));
        }
        void scenario() { guard(()->{
            // Explicit target-scenario reserves, never replenished between the
            // combination's actual source-owned pin and native protection.
            fixture.state().MP=HunterMana.maximum(fixture.player);
            if(stage==PowerMastery.MASTER.ordinal()) {
                opener=threat();cast("soul_manipulation_soul_pin");
                helper.runAfterDelay(12,()->guard(()->{enemy=threat();cast(primary());strike();}));
            } else {
                enemy=threat();cast(primary());
                if(stage==PowerMastery.ADVANCED.ordinal())strike();else helper.runAfterDelay(14,this::finish);
            }
        }); }
        void strike() {
            enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
            helper.runAfterDelay(3,()->guard(()->{
                // An actual vanilla melee event must meet the existing ward.
                // There is no manual guard/mastery receipt or invulnerability reset.
                ((Mob)enemy).doHurtTarget(fixture.player);helper.runAfterDelay(3,this::finish);
            }));
        }
        void finish() { guard(()->{
            var transition=challenge();index++;
            var record=progress().evidence().get(transition.id());
            helper.assertTrue(progress().completed().contains(transition.id())||record!=null&&record.outcomes()>=index,
                    "Real native restraint or prevented hostile damage proves "+transition.id()+" outcome "+index);
            enemy.discard();enemy=null;if(opener!=null){opener.discard();opener=null;}
            if(index<transition.outcomes()) {
                int pause=Math.max(125,Math.max(transition.minimumInterval()+30,PowerCatalog.get().abilities().get(primary()).cooldown()));
                // A ready cooldown does not replace an already active ward.
                pause=Math.max(pause,PowerCatalog.get().abilities().get(primary()).steps().stream()
                        .mapToInt(step->step.integer("duration_ticks",0)).max().orElse(0)+2);
                helper.runAfterDelay(index%2==0?650:pause,this::scenario);return;
            }
            helper.assertTrue(progress().earned()==PowerMastery.values()[stage],"The next soul stage is earned without skipping");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("soul_manipulation").equals(progress()),"Each earned soul transition survives native save encoding");
            com.mojang.logging.LogUtils.getLogger().info("Soul native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            PowerProfiles.ensureAwakening(fixture.player);
            if(++stage<PowerMastery.values().length){index=0;helper.runAfterDelay(650,this::scenario);return;}
            var after=PowerProgression.get(fixture.player).orElseThrow().families();
            helper.assertTrue(progress().completed().size()==5&&before.entrySet().stream().filter(e->!e.getKey().equals("soul_manipulation"))
                            .allMatch(e->e.getValue().equals(after.get(e.getKey())))&&fixture.state().Level==level
                            &&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                    "All five soul milestones preserve native identity, level/rank, System and other families");
            helper.assertTrue(!NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("soul_manipulation_authority").name()),
                    "Transcendent mastery cannot grant an Authority skill through the native provisioning owner");
            close();helper.succeed();
        }); }
        void close() { if(enemy!=null)enemy.discard();if(opener!=null)opener.discard();fixture.close(); }
    }
}
