package com.huntersandgates.families.shrine.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.Map;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ShrineProgressionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=500)
    public static void realSpacedNativeHitsEarnTheFirstStageWithoutProgressOrCooldownEdits(GameTestHelper helper) { new Trial(helper).start(); }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=18000,batch="soul_shrine_journey")
    public static void everyShrineStageIsEarnedThroughNativeCadenceAndDistinctUsefulTechniques(GameTestHelper helper) { new Journey(helper).start(); }

    /** Real encounter waits and paid native casts; no inserted progress/evidence,
     * cooldown clear or world-clock edits. Mana is independent encounter-fixture
     * setup, never replenished between a combination's two native actions. */
    private static final class Journey {
        final GameTestHelper helper;
        final FamilyTestFixture fixture;
        final Map<String,FamilyProgress> before;
        final double level;
        final String rank;
        final boolean system;
        LivingEntity enemy;
        int stage=1,index;
        float beforePrimary;
        Journey(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("shrine").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();level=fixture.state().Level;
            rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("shrine"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("shrine").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close();throw failure; } }
        void start() { guard(()->{
            helper.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().completed().isEmpty(),"The independent Shrine journey starts at Beginner");
            hit();
        }); }
        String primary() { return switch(PowerMastery.values()[stage]) {
            case INTERMEDIATE->"shrine_1";case ADVANCED->"shrine_cleave";case EXPERT,MASTER->"shrine_crosscut_lanes";
            case TRANSCENDENT->"shrine_world_cutting_line";default->throw new IllegalStateException("No Beginner transition");
        }; }
        void cast(String id) {
            var player=fixture.player;
            helper.assertTrue(NativeHunterAccess.hasLearned(player,PowerAbilities.byId(id).name())
                            &&!AbilityCooldowns.isOnCooldown(player,"huntersgates",id),
                    "Only an actually earned native skill with an expired cooldown can be used: "+id);
            double mana=HunterMana.current(player);int cost=HunterMana.cost(player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(player,"huntersgates",id)&&HunterMana.current(player)==mana-cost,
                    "Each journey action pays the existing survival registry exactly once: "+id
                            +" mana="+mana+" cost="+cost+" after="+HunterMana.current(player)
                            +" cooldown="+AbilityCooldowns.isOnCooldown(player,"huntersgates",id)
                            +" actionLocked="+com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(player));
        }
        void hit() { guard(()->{
            // This embedded transport does not simulate a live client's mana
            // recovery loop. Setup one independent encounter's reserves only.
            fixture.state().MP=HunterMana.maximum(fixture.player);
            enemy=FamilyTestFixture.enemy(helper);
            if(stage==PowerMastery.ADVANCED.ordinal())enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("shrine_1");
                helper.runAfterDelay(35,()->guard(()->{
                    helper.assertTrue(enemy.getHealth()<enemy.getMaxHealth(),"The combination opener is a real native Dismantle hit");
                    beforePrimary=enemy.getHealth();cast(primary());helper.runAfterDelay(34,this::finish);
                }));
            } else { beforePrimary=enemy.getHealth();cast(primary());helper.runAfterDelay(stage==1?40:34,this::finish); }
        }); }
        void finish() { guard(()->{
            helper.assertTrue(enemy.getHealth()<beforePrimary,"The current authored primary causes its own real native health loss");
            enemy.discard();enemy=null;
            var transition=challenge();index++;
            var record=progress().evidence().get(transition.id());
            helper.assertTrue(progress().completed().contains(transition.id())||record!=null&&record.outcomes()>=index,
                    "Exactly the current authored transition receives useful native evidence: "+transition.id()+" outcome "+index);
            if(index<transition.outcomes()) {
                helper.runAfterDelay(index%2==0?650:Math.max(125,transition.minimumInterval()+30),this::hit);return;
            }
            helper.assertTrue(progress().earned()==PowerMastery.values()[stage],"The next individual Shrine stage is earned without skipping: "+stage);
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            helper.assertTrue(saved.families().get("shrine").equals(progress()),"Earned Shrine evidence survives the native codec at each stage");
            com.mojang.logging.LogUtils.getLogger().info("Shrine native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            // Use the normal provisioning owner for this embedded transport.
            PowerProfiles.ensureAwakening(fixture.player);
            if(++stage<PowerMastery.values().length) { index=0;helper.runAfterDelay(650,this::hit);return; }
            var after=PowerProgression.get(fixture.player).orElseThrow().families();
            helper.assertTrue(progress().completed().size()==5&&before.entrySet().stream().filter(e->!e.getKey().equals("shrine"))
                            .allMatch(e->e.getValue().equals(after.get(e.getKey())))&&fixture.state().Level==level
                            &&NativeHunterAccess.rank(fixture.player).equals(rank)&&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                    "All five saved milestones are earned independently without native rank, level, System or other-family changes");
            helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("shrine_surgical_shrine").name()),
                    "The normal owner provisions Surgical Shrine only after actual Transcendence");
            close();helper.succeed();
        }); }
        void close() { if(enemy!=null)enemy.discard();fixture.close(); }
    }
    private static final class Trial {
        final GameTestHelper helper;
        final FamilyTestFixture fixture;
        final Map<String,FamilyProgress> before;
        final double level;
        final String rank;
        final boolean system;
        LivingEntity enemy;
        Trial(GameTestHelper helper) {
            this.helper=helper;fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("shrine").orElseThrow());
            before=PowerProgression.get(fixture.player).orElseThrow().families();level=fixture.state().Level;
            rank=NativeHunterAccess.rank(fixture.player);system=NativeHunterAccess.isSystemPlayer(fixture.player);
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("shrine"); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close();throw failure; } }
        void start() { guard(()->{
            helper.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().evidence().isEmpty(),"Shrine starts independently at Beginner with no fixture progress");
            cast(); // A genuinely paid miss cannot advance the milestone.
            helper.runAfterDelay(35,()->guard(()->{
                helper.assertTrue(progress().earned()==PowerMastery.BEGINNER&&progress().evidence().isEmpty(),"A real native cast without a useful target earns nothing");
                helper.runAfterDelay(85,()->hit(0));
            }));
        }); }
        void cast() {
            var player=fixture.player;String id="shrine_1";
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(player,"huntersgates",id),"The actual native cooldown must expire without clearing it");
            double mana=HunterMana.current(player);int cost=HunterMana.cost(player,PowerAbilities.byId(id).cost());
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(id).name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(player,"huntersgates",id)&&HunterMana.current(player)==mana-cost,
                    "Every ordinary survival cast pays its existing native registry exactly once");
        }
        void hit(int index) { guard(()->{
            enemy=FamilyTestFixture.enemy(helper);cast();
            helper.runAfterDelay(40,()->guard(()->{
                helper.assertTrue(enemy.getHealth()<enemy.getMaxHealth(),"Dismantle damages a fresh actual hostile through native admission");
                enemy.discard();enemy=null;
                if(index<2) { helper.runAfterDelay(80,()->hit(index+1));return; }
                helper.assertTrue(progress().earned()==PowerMastery.INTERMEDIATE&&progress().completed().contains("shrine_intermediate"),
                        "Three real spaced useful outcomes complete the authored first individual milestone");
                var after=PowerProgression.get(fixture.player).orElseThrow().families();
                helper.assertTrue(before.entrySet().stream().filter(e->!e.getKey().equals("shrine")).allMatch(e->e.getValue().equals(after.get(e.getKey())))
                                &&fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                                &&NativeHunterAccess.isSystemPlayer(fixture.player)==system,
                        "Other families, native level/rank and System ownership remain unchanged");
                // The embedded transport does not drive a complete login/tick loop;
                // provision the actually earned stage through the existing owner.
                PowerProfiles.ensureAwakening(fixture.player);
                helper.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("shrine_cut_reading").name())
                                &&!NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId("shrine_surgical_shrine").name()),
                        "Native provisioning learns the newly earned stage and keeps Transcendence locked");
                close();helper.succeed();
            }));
        }); }
        void close() { if(enemy!=null)enemy.discard();fixture.close(); }
    }
}
