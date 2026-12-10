package com.huntersandgates.families.nature.gametest;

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

/** Historical nature research stays archival during actual class-owned outcomes.
 * Original useful-action counts and native encounter windows remain unchanged. Test setup refills resources and restores fixture positions;
 * it does not prove natural balance or physical keyboard/combat animations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NatureMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_nature_journey")
    public static void nativeClassActionsPreserveArchivedNatureAcrossOriginalEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final FamilyTestFixture partner;
        double level;
        String rank;
        final List<FamilyTestFixture> patients=new ArrayList<>();
        LivingEntity target;
        Vec3 origin;
        int stage=1,index;
        Journey(GameTestHelper h) {
            this.h=h;fixture=FamilyTestFixture.awakened(h);
            try{partner=FamilyTestFixture.awakened(h);}catch(RuntimeException|Error failure){fixture.close();throw failure;}
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);
        }
        void start() { guard(() -> {
            var actor=fixture.player;var pos=h.absolutePos(new BlockPos(3,2,1));
            origin=new Vec3(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setPos(origin);actor.setYRot(0);actor.setXRot(0);actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor);fixture.state().Intelligence=100;
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE)
                            &&net.solocraft.api.hunter.HunterClassRegistry.assign(partner.player,net.solocraft.api.hunter.HunterClassRegistry.SUPPORT_MAGE),
                    "Separate actual native classes own their respective techniques");
            fixture.state().Level=1;fixture.state().prevLevel=1;partner.state().Level=1;partner.state().prevLevel=1;partner.state().Intelligence=100;
            partner.player.setPos(origin);partner.player.setYRot(0);partner.player.setXRot(0);partner.player.setNoGravity(true);h.getLevel().addNewPlayer(partner.player);
            for(var owner:java.util.List.of(fixture,partner)){owner.player.setData(PowerProfiles.FAMILY,"1:nature");owner.player.setData(PowerProfiles.PROGRESSION,archive());PowerProfiles.ensureAwakening(owner.player);}
            level=fixture.state().Level;rank=NativeHunterAccess.rank(actor);
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);actor.setHealth(500);
            fixture.state().party="nature_trial_"+actor.getUUID();partner.state().party=fixture.state().party;
            for(int i=0;i<5;i++) {
                var patient=FamilyTestFixture.awakened(h);patients.add(patient);
                patient.state().party=fixture.state().party;
                patient.player.setPos(origin.add(.5,0,.5));patient.player.setNoGravity(true);
                patient.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);patient.player.setHealth(500);
                h.getLevel().addNewPlayer(patient.player);
            }
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Nature starts at Beginner without seeded mastery");
            h.runAfterDelay(65,() -> nextOutcome());
        }); }
        net.minecraft.nbt.CompoundTag archive() {return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("nature"));}
        FamilyProgress progress() {return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("nature");}
        void assertArchive() {for(var owner:java.util.List.of(fixture,partner))h.assertTrue(
                archive().equals(owner.player.getData(PowerProfiles.PROGRESSION))&&owner.player.getData(PowerProfiles.FAMILY).equals("1:nature")
                        &&PowerProgression.get(owner.player).map(record->!record.owns("nature")).orElse(true),
                "Actual class actions cannot revive archived Nature research or rewrite either complete historical attachment");}
        MasteryChallenge challenge() {return PowerMasteryCatalog.challenges("nature").stream()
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
            PowerCombat.clear(fixture.player);PowerCombat.clear(partner.player);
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
            var owner=id.equals("nature_1")?fixture:partner;String actual=id.equals("nature_1")?"fire_1":"healing_2";
            AbilityCooldowns.clear(owner.player,"huntersgates",actual);owner.state().MP=HunterMana.maximum(owner.player);double before=HunterMana.current(owner.player);
            HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId(actual).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner.player,"huntersgates",actual)
                            &&HunterMana.current(owner.player)==before-HunterMana.cost(owner.player,PowerAbilities.byId(actual).cost()),
                    "The actual native class/job owner pays exactly once for "+actual);assertArchive();
        }
        void perform(boolean first,Runnable done) { guard(() -> {
            if(first) {
                float before=target.getHealth();cast("nature_1");
                h.runAfterDelay(12,() -> guard(() -> {
                    h.assertTrue(target.getHealth()<before,"The actual native Mage projectile must hit");done.run();
                }));
            } else {
                for(var patient:patients)patient.player.setHealth(patient.player.getMaxHealth());
                var patient=patients.get(index%patients.size()).player;
                patient.invulnerableTime=0;patient.removeAllEffects();patient.setAbsorptionAmount(0);
                float healthy=patient.getHealth();patient.hurt(patient.damageSources().mobAttack(target),12);
                float wounded=patient.getHealth();
                h.assertTrue(wounded<healthy,"The native hostile damage pipeline must establish a genuine patient wound");
                cast("nature_2");
                h.runAfterDelay(24,() -> guard(() -> {
                    h.assertTrue(patient.getHealth()>wounded,"The actual native Healer Sanctuary restores hostile-wounded party health");done.run();
                }));
            }
        }); }
        void finishOutcome() { guard(() -> {
            target.discard();PowerCombat.clear(fixture.player);PowerCombat.clear(partner.player);
            var c=challenge();index++;assertArchive();
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Real useful class actions cannot grant retired family milestones");
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::nextOutcome);return;
            }
            assertArchive();
            var restored=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
            h.assertTrue(restored.families().get("nature").equals(progress()),"The native save codec preserves the exact historical record");
            if(++stage<PowerMastery.values().length) {index=0;h.runAfterDelay(650,this::nextOutcome);return;}
            h.assertTrue(progress().completed().isEmpty(),"All five original Nature encounter windows finish without a retired milestone grant");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Nature mastery grants no native rank, level or System");
            close();h.succeed();
        }); }
        void guard(Runnable action) {try{action.run();}catch(Throwable failure){close();throw failure;}}
        void close() {PowerCombat.clear(partner.player);PowerCombat.clear(fixture.player);if(target!=null)target.discard();for(var patient:patients)patient.close();try{fixture.close();}finally{partner.close();}}
    }
}
