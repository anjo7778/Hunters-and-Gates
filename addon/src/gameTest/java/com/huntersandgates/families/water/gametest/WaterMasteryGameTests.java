package com.huntersandgates.families.water.gametest;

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

/** Historical water research stays archival during actual class-owned outcomes.
 * Original useful-action counts and native encounter windows remain unchanged. Test setup refills resources and restores fixture positions;
 * it does not prove natural balance or physical keyboard/combat animations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class WaterMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_water_journey")
    public static void nativeClassActionsPreserveArchivedWaterAcrossOriginalEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        double level;
        String rank;
        boolean nativeSystem;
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
            fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            actor.setData(PowerProfiles.FAMILY,"1:water");actor.setData(PowerProfiles.PROGRESSION,archive());PowerProfiles.ensureAwakening(actor);
            level=fixture.state().Level;rank=NativeHunterAccess.rank(actor);nativeSystem=NativeHunterAccess.isSystemPlayer(actor);
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);actor.setHealth(500);

            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Water starts at Beginner without seeded mastery");
            h.runAfterDelay(65,() -> nextOutcome());
        }); }
        net.minecraft.nbt.CompoundTag archive() {return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("water"));}
        FamilyProgress progress() {return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("water");}
        void assertArchive() {for(var owner:java.util.List.of(fixture))h.assertTrue(
                archive().equals(owner.player.getData(PowerProfiles.PROGRESSION))&&owner.player.getData(PowerProfiles.FAMILY).equals("1:water")
                        &&PowerProgression.get(owner.player).map(record->!record.owns("water")).orElse(true),
                "Actual class actions cannot revive archived Water research or rewrite either complete historical attachment");}
        MasteryChallenge challenge() {return PowerMasteryCatalog.challenges("water").stream()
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
            PowerCombat.clear(fixture.player);
            // Copied retired/off-class entries cannot bypass the actual native owner.
            if(!com.huntersandgates.classes.HunterClassAccess.permits(fixture.player,id)){
                AbilityCooldowns.clear(fixture.player,"huntersgates",id);fixture.state().MP=HunterMana.maximum(fixture.player);
                var denied=PowerAbilities.byId(id);NativeHunterAccess.learn(fixture.player,denied.name());
                var before=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();float health=target.getHealth();
                HunterAbilityRegistry.cast(fixture.player,denied.name());
                h.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(before)&&target.getHealth()==health
                                &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                                &&com.huntersandgates.platform.PowerRuntime.activeCount(fixture.player)==0&&PowerCombat.activeConstructs(fixture.player)==0,
                        "Copied retired/off-class entry creates no payment, damage or effect: "+id);
                NativeHunterAccess.forget(fixture.player,denied.name());
            }
            var owner=fixture;String actual=id.equals("water_1")?"sans_soul_grip":"sans_soul_slam";
            AbilityCooldowns.clear(owner.player,"huntersgates",actual);owner.state().MP=HunterMana.maximum(owner.player);double before=HunterMana.current(owner.player);
            HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId(actual).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner.player,"huntersgates",actual)
                            &&HunterMana.current(owner.player)==before-HunterMana.cost(owner.player,PowerAbilities.byId(actual).cost()),
                    "The actual native class/job owner pays exactly once for "+actual);assertArchive();
        }
        void perform(boolean first,Runnable done) { guard(() -> {
            if(first) {
                cast("water_1");
                h.assertTrue(PowerOperations.controlled(target,"pull"),"The genuinely earned Soul Warden installs its canonical hostile pull");
                h.runAfterDelay(2,() -> guard(done));
            } else {
                float before=target.getHealth();cast("water_2");
                h.assertTrue(target.getHealth()<before,"The genuinely earned Soul Warden Slam causes its own actual hostile damage");done.run();
            }
        }); }
        void finishOutcome() { guard(() -> {
            target.discard();PowerCombat.clear(fixture.player);
            var c=challenge();index++;assertArchive();
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Real useful class actions cannot grant retired family milestones");
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::nextOutcome);return;
            }
            assertArchive();
            var restored=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
            h.assertTrue(restored.families().get("water").equals(progress()),"The native save codec preserves the exact historical record");
            if(++stage<PowerMastery.values().length) {index=0;h.runAfterDelay(650,this::nextOutcome);return;}
            h.assertTrue(progress().completed().isEmpty(),"All five original Water encounter windows finish without a retired milestone grant");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&NativeHunterAccess.isSystemPlayer(fixture.player)==nativeSystem,"Water mastery grants no native rank, level or System");
            close();h.succeed();
        }); }
        void guard(Runnable action) {try{action.run();}catch(Throwable failure){close();throw failure;}}
        void close() {PowerCombat.clear(fixture.player);if(target!=null)target.discard();for(var patient:patients)patient.close();fixture.close();}
    }
}
