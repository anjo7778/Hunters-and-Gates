package com.huntersandgates.families.weather.gametest;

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

/** Retired weather research remains archival during real paid native Fighter combat.
 * Original useful-outcome counts and encounter windows remain; no retired stage is earned. Test setup refills resources and restores fixture positions;
 * it does not prove natural balance or physical keyboard/combat animations. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class WeatherMasteryGameTests {
    @GameTest(template="empty",timeoutTicks=18000,batch="elemental_weather_journey")
    public static void nativeFighterCombatPreservesArchivedWeatherAcrossOriginalEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }
    private static final class Journey {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        double level;
        String rank;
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
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,
                    net.solocraft.api.hunter.HunterClassRegistry.FIGHTER),"Actual native Fighter owns these class actions");
            fixture.state().Level=1;fixture.state().prevLevel=1;
            actor.setData(PowerProfiles.FAMILY,"1:weather");actor.setData(PowerProfiles.PROGRESSION,archive());
            PowerProfiles.ensureAwakening(actor);
            level=fixture.state().Level;rank=NativeHunterAccess.rank(actor);
            actor.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6);
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);actor.setHealth(500);

            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Weather starts at Beginner without seeded mastery");
            h.runAfterDelay(65,() -> nextOutcome());
        }); }
        net.minecraft.nbt.CompoundTag archive() {return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("weather"));}
        FamilyProgress progress() {return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("weather");}
        void assertArchive() {h.assertTrue(fixture.player.getData(PowerProfiles.FAMILY).equals("1:weather")
                    &&archive().equals(fixture.player.getData(PowerProfiles.PROGRESSION))&&PowerProgression.get(fixture.player).isEmpty()
                    &&com.huntersandgates.classes.HunterClassAccess.role(fixture.player).orElseThrow()==com.huntersandgates.classes.HunterRole.FIGHTER,
                "Actual class combat preserves the complete historical Weather record without independent research ownership");}
        MasteryChallenge challenge() {return PowerMasteryCatalog.challenges("weather").stream()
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
            String retired=first?"weather_1":"weather_2";
            PowerCombat.clear(fixture.player);AbilityCooldowns.clear(fixture.player,"huntersgates",retired);
            fixture.state().MP=HunterMana.maximum(fixture.player);
            var unavailable=PowerAbilities.byId(retired);NativeHunterAccess.learn(fixture.player,unavailable.name());
            var nativeBefore=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();float health=target.getHealth();
            HunterAbilityRegistry.cast(fixture.player,unavailable.name());
            h.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(nativeBefore)
                            &&target.getHealth()==health&&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",retired)
                            &&com.huntersandgates.platform.PowerRuntime.activeCount(fixture.player)==0&&PowerCombat.activeConstructs(fixture.player)==0,
                    "A copied retired Weather entry cannot charge, damage or create an effect");
            NativeHunterAccess.forget(fixture.player,unavailable.name());
            float before=target.getHealth();cast(first?"super_strength_1":"super_strength_2");
            if(!first) {
                double reinforced=fixture.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                h.assertTrue(reinforced>6,"The paid native Fighter reinforcement actually increases melee strength");
                fixture.player.attack(target);
            }
            h.runAfterDelay(first?24:1,() -> guard(() -> {
                h.assertTrue(target.getHealth()<before,"Each selected native Fighter action produces its own actual hostile damage");done.run();
            }));
        }); }
        void finishOutcome() { guard(() -> {
            target.discard();PowerCombat.clear(fixture.player);
            var c=challenge();index++;assertArchive();
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Real class damage cannot revive a retired family milestone");
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::nextOutcome);return;
            }
            assertArchive();
            var restored=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
            h.assertTrue(restored.families().get("weather").equals(progress()),"Native save codec retains the exact archived record");
            com.mojang.logging.LogUtils.getLogger().info("Preserved Weather archive through original {} window after {} real paid class outcomes",PowerMastery.values()[stage],index);
            if(++stage<PowerMastery.values().length) {index=0;h.runAfterDelay(650,this::nextOutcome);return;}
            h.assertTrue(progress().completed().isEmpty(),"All five original Weather windows finish without an archived milestone grant");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Weather mastery grants no native rank, level or System");
            close();h.succeed();
        }); }
        void guard(Runnable action) {try{action.run();}catch(Throwable failure){close();throw failure;}}
        void close() {PowerCombat.clear(fixture.player);if(target!=null)target.discard();for(var patient:patients)patient.close();fixture.close();}
    }
}
