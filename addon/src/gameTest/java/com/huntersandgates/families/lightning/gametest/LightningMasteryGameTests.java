package com.huntersandgates.families.lightning.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Authored lightning progression exercised through paid native techniques and real
 * useful outcomes. Test setup refills resources and restores fixture positions;
 * it does not prove natural balance or physical keyboard/combat animations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class LightningMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_lightning_journey")
    public static void allSixStagesAreEarnedThroughAuthoredNativeOutcomes(GameTestHelper helper) {
        new Journey(helper).start();
    }
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;
        final List<FamilyTestFixture> patients=new ArrayList<>();
        LivingEntity target;
        Vec3 origin;
        int stage=1,index;
        Journey(GameTestHelper h) {
            this.h=h;fixture=FamilyTestFixture.awakened(h);
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player;var pos=h.absolutePos(new BlockPos(3,2,1));
            origin=new Vec3(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setPos(origin);actor.setYRot(0);actor.setXRot(0);actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor);fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("lightning").orElseThrow());
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);actor.setHealth(500);
            // The in-memory transport has no physical input cadence. Give the
            // native attack a fixture base strength that exceeds the authored
            // 0.5 useful-damage floor even at its minimum cooldown fraction.
            // The real player.attack, native damage pipeline and live Mantle
            // still have to produce the qualifying HP loss.
            actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6);

            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Lightning starts at Beginner without seeded mastery");
            h.runAfterDelay(65,() -> nextOutcome());
        }); }
        FamilyProgress progress() {return PowerProgression.get(fixture.player).orElseThrow().families().get("lightning");}
        MasteryChallenge challenge() {return PowerMasteryCatalog.challenges("lightning").stream()
                .filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();}
        void nextOutcome() { guard(() -> {
            fixture.player.setPos(origin);fixture.player.setDeltaMovement(Vec3.ZERO);
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);target.setHealth(500);
            if(stage==PowerMastery.MASTER.ordinal()) {
                perform(true,() -> h.runAfterDelay(24,() -> guard(() -> {
                    target.setPos(origin.add(0,0,3));target.setDeltaMovement(Vec3.ZERO);
                    perform(false,this::finishOutcome);
                })));
            } else perform(stage!=PowerMastery.ADVANCED.ordinal(),this::finishOutcome);
        }); }
        void cast(String id) {
            PowerCombat.clear(fixture.player);AbilityCooldowns.clear(fixture.player,"huntersgates",id);
            fixture.state().MP=HunterMana.maximum(fixture.player);double before=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                    &&HunterMana.current(fixture.player)==before-HunterMana.cost(fixture.player,PowerAbilities.byId(id).cost()),
                    "The canonical native owner pays exactly once for "+id);
        }
        void perform(boolean first,Runnable done) { guard(() -> {
            if(first) {
                cast("lightning_mantle");float before=target.getHealth();
                fixture.player.attack(target);
                h.assertTrue(before-target.getHealth()>=challenge().minimumMagnitude()&&PowerCombat.mantleActive(fixture.player),"A paid live Mantle requires an actual native player attack outcome");
                h.runAfterDelay(1,() -> guard(done));
            } else {
                float before=target.getHealth();cast("arc_lightning");
                h.assertTrue(target.getHealth()<before,"Native Arc Lightning causes real attributed chain damage");done.run();
            }
        }); }
        void finishOutcome() { guard(() -> {
            target.discard();PowerCombat.clear(fixture.player);
            var c=challenge();index++;var record=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id())||record!=null&&record.outcomes()>=index,
                    "The exact authored milestone receives its real native outcome: "+c.id()+" #"+index);
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::nextOutcome);return;
            }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Only the next Lightning stage is earned");
            var restored=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(restored.families().get("lightning").equals(progress()),"The native save codec retains each earned Lightning milestone");
            com.mojang.logging.LogUtils.getLogger().info("Lightning native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            if(++stage<PowerMastery.values().length) {index=0;h.runAfterDelay(650,this::nextOutcome);return;}
            h.assertTrue(progress().completed().size()==5,"All five stable Lightning challenges are earned");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Lightning mastery grants no native rank, level or System");
            close();h.succeed();
        }); }
        void guard(Runnable action) {try{action.run();}catch(Throwable failure){close();throw failure;}}
        void close() {PowerCombat.clear(fixture.player);if(target!=null)target.discard();for(var patient:patients)patient.close();fixture.close();}
    }
}
