package com.huntersandgates.families.lava.gametest;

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
public final class LavaMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=600)
    public static void nativeMoltenSpearHitsEarnControlWhileMissesAndTemporaryVictimsDoNot(GameTestHelper helper) {
        new MoltenSpearTrial(helper).start();
    }

    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_lava_journey")
    public static void allSixStagesAreEarnedByNativeOutcomesAcrossRealEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }

    /** Uses the real encounter clock and native casts. No receipt injection, mastery
     * seed, world-clock manipulation or training completion is used in this journey.
     * Resource refill/cooldown clear are explicit test setup between real casts. */
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;
        LivingEntity target;
        int stage=1,index;
        float beforeDomain;
        Journey(GameTestHelper h) {
            this.h=h; fixture=FamilyTestFixture.awakened(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("lava").orElseThrow());
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The native Lava journey begins at Beginner");
            hit();
        }); }
        MasteryChallenge challenge() {
            var next=PowerMastery.values()[stage];
            return PowerMasteryCatalog.challenges("lava").stream().filter(c -> c.unlocks()==next).findFirst().orElseThrow();
        }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("lava"); }
        void hit() { guard(() -> {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("lava_1");
                h.runAfterDelay(24,() -> guard(() -> {
                    // Re-establish the target inside the second technique's native field. Re-establish the
                    // second technique's range without bypassing hit recovery.
                    target.setPos(fixture.player.position().add(0,0,3));
                    target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    beforeDomain=target.getHealth();
                    cast("lava_2"); h.runAfterDelay(24,() -> finishOutcome());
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
            h.assertTrue(target.getHealth()<500,"The authored Lava journey needs an actual useful hostile hit");
            if(stage==PowerMastery.MASTER.ordinal()) h.assertTrue(target.getHealth()<beforeDomain,
                    "The second technique must cause its own confirmed damage after the MoltenSpear opener");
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
            com.mojang.logging.LogUtils.getLogger().info("Lava native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(saved.families().get("lava").equals(progress()),"Each earned transition survives the native codec");
            if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,() -> hit()); return; }
            h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                    && !NativeHunterAccess.isSystemPlayer(fixture.player),"Transcendent Lava grants no native rank, level or System");
            h.assertTrue(PowerProgression.get(fixture.player).orElseThrow().families().get("lava").completed().size()==5,
                    "All five stable Lava milestone IDs are earned through useful native outcomes");
            close(); h.succeed();
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }

    private static final class MoltenSpearTrial {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;
        LivingEntity target;
        MoltenSpearTrial(GameTestHelper h) {
            this.h=h; fixture=FamilyTestFixture.awakened(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player;
            var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor);
            fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("lava").orElseThrow());
            cast();
            h.runAfterDelay(75,() -> guard(() -> {
                h.assertTrue(progress().evidence().isEmpty() && progress().earned()==PowerMastery.BEGINNER,
                        "A real paid MoltenSpear cast that misses cannot earn Lava mastery");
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
                h.assertTrue(target.getHealth()<500,"The real native Molten Spear projectile hits its eligible corridor target");
                target.discard();
                if(index<2) { h.runAfterDelay(90,() -> hit(index+1)); return; }
                h.assertTrue(progress().earned()==PowerMastery.INTERMEDIATE && progress().completed().contains("lava_intermediate"),
                        "Three distinct, spaced native hits earn the authored Intermediate transition");
                h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                        && !NativeHunterAccess.isSystemPlayer(fixture.player),"Lava mastery does not grant native level, rank or the System");
                var restored=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
                h.assertTrue(restored.families().get("lava").equals(progress()),"The earned Lava challenge survives its native save codec");
                close(); h.succeed();
            }));
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("lava"); }
        void spawn(boolean temporary) {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(temporary) target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());
        }
        void cast() {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates","lava_1");
            fixture.state().MP=HunterMana.maximum(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("lava_1").name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","lava_1"),"Native SLR admits and pays the real MoltenSpear cast");
        }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
