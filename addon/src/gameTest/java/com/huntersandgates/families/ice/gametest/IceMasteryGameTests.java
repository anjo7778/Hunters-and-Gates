package com.huntersandgates.families.ice.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class IceMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=600,batch="class_job_frost_historical_research")
    public static void nativeFrostLanceHitsEarnControlWhileMissesAndTemporaryVictimsDoNot(GameTestHelper helper) {
        new FrostLanceTrial(helper).start();
    }

    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_ice_journey")
    public static void allSixStagesAreEarnedByNativeOutcomesAcrossRealEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }

    /** Historical empty research checkpoint of a genuinely selected earlier Frost job; not native job acquisition.
     * Uses the real encounter clock and native casts. No receipt injection, earned-mastery
     * seed, world-clock manipulation or training completion is used in this journey.
     * Resource refill/cooldown clear are explicit test setup between real casts. */
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;final boolean system;
        LivingEntity target;
        int stage=1,index;
        float beforeDomain;
        Journey(GameTestHelper h) {
            this.h=h; fixture=FamilyTestFixture.awakened(h);
            fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.FROST_MANIFESTATION);fixture.loadEmptyArchivedJobResearch(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);system=fixture.state().Player;
        }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            PowerProfiles.ensureAwakening(actor);
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The native Ice journey begins at Beginner");
            hit();
        }); }
        MasteryChallenge challenge() {
            var next=PowerMastery.values()[stage];
            return PowerMasteryCatalog.challenges("ice").stream().filter(c -> c.unlocks()==next).findFirst().orElseThrow();
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("ice"); }
        void hit() { guard(() -> {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("ice_1");
                h.runAfterDelay(24,() -> guard(() -> {
                    // Re-establish the target inside the second technique's native field. Re-establish the
                    // second technique's range without bypassing hit recovery.
                    target.setPos(fixture.player.position().add(0,0,3));
                    target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    beforeDomain=target.getHealth();
                    cast("ice_2"); h.runAfterDelay(24,() -> finishOutcome());
                }));
            } else {
                cast(challenge().abilities().iterator().next());
                h.runAfterDelay(stage==PowerMastery.ADVANCED.ordinal()?24:12,() -> finishOutcome());
            }
        }); }
        void cast(String id) {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates",id);
            fixture.state().MP=HunterMana.maximum(fixture.player); double before=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                    && HunterMana.current(fixture.player)<before,"Each journey action is admitted and paid by native SLR: "+id);
        }
        void finishOutcome() { guard(() -> {
            h.assertTrue(target.getHealth()<500,"The authored Ice journey needs an actual useful hostile hit");
            if(stage==PowerMastery.MASTER.ordinal()) h.assertTrue(target.getHealth()<beforeDomain,
                    "The second technique must cause its own confirmed damage after the FrostLance opener");
            target.discard(); PowerCombat.clear(fixture.player);
            var c=challenge(); index++;
            var record=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id()) || record!=null && record.outcomes()>=index,
                    "Native outcome credited to the exact authored transition "+c.id()+" at "+index);
            if(index<c.outcomes()) {
                // More than 600 quiet native ticks creates a genuine new encounter.
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),() -> hit()); return;
            }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"The next stage is earned without skipping: "+stage);
            com.mojang.logging.LogUtils.getLogger().info("Ice native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(saved.families().get("ice").equals(progress()),"Each earned transition survives the native codec");
            if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,() -> hit()); return; }
            h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                    && NativeHunterAccess.isSystemPlayer(fixture.player)==system,"Transcendent Ice grants no native rank, level or System");
            h.assertTrue(PowerProgression.get(fixture.player).orElseThrow().families().get("ice").completed().size()==5,
                    "All five stable Ice milestone IDs are earned through useful native outcomes");
            close(); h.succeed();
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }

    private static final class FrostLanceTrial {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;final boolean system;
        LivingEntity target;
        FrostLanceTrial(GameTestHelper h) {
            this.h=h; fixture=FamilyTestFixture.awakened(h);
            fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.FROST_MANIFESTATION);fixture.loadEmptyArchivedJobResearch(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);system=fixture.state().Player;
        }
        void start() { guard(() -> {
            var actor=fixture.player;
            var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor);
            fixture.state().Intelligence=100;
            PowerProfiles.ensureAwakening(actor);
            cast();
            h.runAfterDelay(75,() -> guard(() -> {
                h.assertTrue(progress().evidence().isEmpty() && progress().earned()==PowerMastery.BEGINNER,
                        "A real paid FrostLance cast that misses cannot earn Ice mastery");
                spawn(true); cast();
                h.runAfterDelay(12,() -> guard(() -> {
                    h.assertTrue(target.getHealth()<500 && progress().evidence().isEmpty(),
                            "A damaging native hit on a temporary target earns no mastery");
                    target.discard();
                    h.runAfterDelay(85,() -> hit(0));
                }));
            }));
        }); }
        void hit(int index) { guard(() -> {
            spawn(false); cast();
            h.runAfterDelay(12,() -> guard(() -> {
                h.assertTrue(target.getHealth()<500,"The real native Frost Lance projectile hits its eligible corridor target");
                target.discard();
                if(index<2) { h.runAfterDelay(90,() -> hit(index+1)); return; }
                h.assertTrue(progress().earned()==PowerMastery.INTERMEDIATE && progress().completed().contains("ice_intermediate"),
                        "Three distinct, spaced native hits earn the authored Intermediate transition");
                h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                        && NativeHunterAccess.isSystemPlayer(fixture.player)==system,"Ice mastery does not grant native level, rank or the System");
                var restored=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
                h.assertTrue(restored.families().get("ice").equals(progress()),"The earned Ice challenge survives its native save codec");
                close(); h.succeed();
            }));
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("ice"); }
        void spawn(boolean temporary) {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(temporary) target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());
        }
        void cast() {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates","ice_1");
            fixture.state().MP=HunterMana.maximum(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("ice_1").name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","ice_1"),"Native SLR admits and pays the real FrostLance cast");
        }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
