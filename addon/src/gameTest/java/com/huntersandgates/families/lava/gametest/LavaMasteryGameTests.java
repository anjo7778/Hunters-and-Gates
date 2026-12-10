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
    public static void nativeMageHitsPreserveArchivedLavaWithoutIndependentProgression(GameTestHelper helper) {
        new LavaArchiveTrial(helper).start();
    }

    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_lava_journey")
    public static void nativeMageCombatPreservesRetiredLavaResearchAcrossOriginalEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }

    /** The old Lava-family research is archival. These class regressions retain
     * the original useful-hit counts, native quiet encounter windows and budgets,
     * while proving that paid ordinary Mage combat cannot revive independent
     * superhero progression or its retired higher techniques.
     * Uses the real encounter clock and native casts. No earned-milestone
     * injection or world-clock manipulation or training completion is used in this journey.
     * Resource refill/cooldown clear are explicit test setup between real casts. */
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;
        LivingEntity target;
        int stage=1,index;
        int paidClassCasts;
        float beforeDomain;
        Journey(GameTestHelper h) {
            this.h=h; fixture=classFixture(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            PowerProfiles.ensureAwakening(actor);
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"The native Lava archive journey begins at Beginner");
            hit();
        }); }
        MasteryChallenge challenge() {
            var next=PowerMastery.values()[stage];
            return PowerMasteryCatalog.challenges("lava").stream().filter(c -> c.unlocks()==next).findFirst().orElseThrow();
        }
        FamilyProgress progress() { return legacyProgress(fixture); }
        void hit() { guard(() -> {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("fire_1");
                h.runAfterDelay(24,() -> guard(() -> {
                    // The first real hit knocks the target away. Re-establish the
                    // second technique's range without bypassing hit recovery.
                    target.setPos(fixture.player.position().add(0,0,3));
                    target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    beforeDomain=target.getHealth();
                    cast("fire_2"); h.runAfterDelay(24,() -> finishOutcome());
                }));
            } else {
                cast(challenge().abilities().iterator().next());
                h.runAfterDelay(stage==PowerMastery.ADVANCED.ordinal()?24:12,() -> finishOutcome());
            }
        }); }
        void cast(String id) {
            PowerCombat.clear(fixture.player);
            if(!com.huntersandgates.classes.HunterClassAccess.permits(fixture.player,id)){
                AbilityCooldowns.clear(fixture.player,"huntersgates",id);fixture.state().MP=HunterMana.maximum(fixture.player);
                var requested=PowerAbilities.byId(id);NativeHunterAccess.learn(fixture.player,requested.name());
                var before=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();float health=target.getHealth();
                HunterAbilityRegistry.cast(fixture.player,requested.name());
                h.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(before)
                                &&target.getHealth()==health&&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                                &&com.huntersandgates.platform.PowerRuntime.activeCount(fixture.player)==0
                                &&PowerCombat.activeConstructs(fixture.player)==0,
                        "An archived Lava milestone cannot authorize a retired technique, native payment or effect: "+id);
                NativeHunterAccess.forget(fixture.player,requested.name());id="fire_1";
            }
            AbilityCooldowns.clear(fixture.player,"huntersgates",id);
            fixture.state().MP=HunterMana.maximum(fixture.player); double before=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                    && HunterMana.current(fixture.player)<before,"Each ordinary Mage journey action is admitted and paid by native SLR: "+id);
            paidClassCasts++;
        }
        void finishOutcome() { guard(() -> {
            h.assertTrue(target.getHealth()<500,"The authored Lava archive journey needs an actual useful hostile hit");
            if(stage==PowerMastery.MASTER.ordinal()) h.assertTrue(target.getHealth()<beforeDomain,
                    "The second technique must cause its own confirmed damage after the native Mage Cinder opener");
            target.discard(); PowerCombat.clear(fixture.player);
            var c=challenge(); index++;
            assertArchive(h,fixture);
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),
                    "Actual useful class hit "+index+" in the original "+c.id()+" window cannot revive archived family mastery");
            if(index<c.outcomes()) {
                // More than 600 quiet native ticks creates a genuine new encounter.
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),() -> hit()); return;
            }
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER&&PowerProgression.get(fixture.player).isEmpty(),
                    "The native class remains the only ordinary owner after the complete original research window: "+stage);
            com.mojang.logging.LogUtils.getLogger().info("Native Mage preserved retired Lava archive through original {} window and {} useful paid outcomes",PowerMastery.values()[stage],index);
            var saved=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
            h.assertTrue(saved.families().get("lava").equals(progress()),"The exact archived record survives its native codec without an earned transition");
            if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,() -> hit()); return; }
            h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                    && !NativeHunterAccess.isSystemPlayer(fixture.player),"All original encounter windows preserve actual native Mage rank, level and System ownership");
            int expected=java.util.stream.IntStream.range(1,PowerMastery.values().length).map(slot->{
                var transition=PowerMasteryCatalog.challenges("lava").stream().filter(item->item.unlocks()==PowerMastery.values()[slot]).findFirst().orElseThrow();
                return transition.outcomes()*(transition.unlocks()==PowerMastery.MASTER?2:1);
            }).sum();
            h.assertTrue(progress().completed().isEmpty()&&paidClassCasts==expected,
                    "Every original useful-hit threshold, including both actual Master-window class techniques, executes without a retired milestone grant");
            assertArchive(h,fixture);
            close(); h.succeed();
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }

    /** Explicit old-save record, never a live entitlement or another acquisition API. */
    private static FamilyTestFixture classFixture(GameTestHelper h){
        var fixture=FamilyTestFixture.awakened(h);
        try{
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,
                    net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual ordinary native Mage fixture");
            fixture.state().Level=1;fixture.state().prevLevel=1;
            fixture.player.setData(PowerProfiles.FAMILY,"1:lava");
            fixture.player.setData(PowerProfiles.PROGRESSION,legacyArchive());
            PowerProfiles.ensureAwakening(fixture.player);assertArchive(h,fixture);return fixture;
        }catch(RuntimeException|Error failure){try{fixture.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    private static net.minecraft.nbt.CompoundTag legacyArchive(){return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("lava"));}
    private static FamilyProgress legacyProgress(FamilyTestFixture fixture){return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("lava");}
    private static void assertArchive(GameTestHelper h,FamilyTestFixture fixture){
        h.assertTrue(legacyArchive().equals(fixture.player.getData(PowerProfiles.PROGRESSION))
                        &&fixture.player.getData(PowerProfiles.FAMILY).equals("1:lava")&&PowerProgression.get(fixture.player).isEmpty()
                        &&com.huntersandgates.classes.HunterClassAccess.role(fixture.player).orElseThrow()==com.huntersandgates.classes.HunterRole.MAGE,
                "Real class combat preserves the complete old Lava archive while only the actual native Mage owns ordinary techniques");
    }

    private static final class LavaArchiveTrial {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final double level;
        final String rank;
        LivingEntity target;
        LavaArchiveTrial(GameTestHelper h) {
            this.h=h; fixture=classFixture(h);
            level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player);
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
                        "A real paid native Mage Cinder cast that misses cannot earn Fire mastery");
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
                h.assertTrue(target.getHealth()<500,"The real native native Mage Cinder projectile hits its eligible corridor target");
                target.discard();
                if(index<2) { h.runAfterDelay(90,() -> hit(index+1)); return; }
                h.assertTrue(progress().equals(FamilyProgress.BEGINNER)&&PowerProgression.get(fixture.player).isEmpty(),
                        "Three distinct spaced native Mage hits cannot create independent Fire progression");
                assertArchive(h,fixture);
                h.assertTrue(fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                        && !NativeHunterAccess.isSystemPlayer(fixture.player),"Fire mastery does not grant native level, rank or the System");
                var restored=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
                h.assertTrue(restored.families().get("lava").equals(progress()),"The untouched old Lava record survives its native save codec");
                close(); h.succeed();
            }));
        }); }
        FamilyProgress progress() { return legacyProgress(fixture); }
        void spawn(boolean temporary) {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(temporary) target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());
        }
        void cast() {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates","fire_1");
            fixture.state().MP=HunterMana.maximum(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("fire_1").name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","fire_1"),"Native SLR admits and pays the real native Mage Cinder cast");
        }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
