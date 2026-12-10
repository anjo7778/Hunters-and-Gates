package com.huntersandgates.families.crystal.gametest;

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

/** Actual Mage projectile hits and Tank prevention preserve retired Crystal research.
 * Original real encounter windows, thresholds and test budgets remain; class
 * fixture resource recovery is explicit and no retired milestone is earned. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CrystalMasteryGameTests {
    @GameTest(template="empty", timeoutTicks=18000, batch="elemental_crystal_journey")
    public static void nativeMageAndTankPreserveArchivedCrystalAcrossOriginalEncounterWindows(GameTestHelper helper) {
        new Journey(helper).start();
    }

    @GameTest(template="empty", timeoutTicks=240)
    public static void nativeTankPreventionCannotReviveArchivedCrystalResearch(GameTestHelper helper) {
        new GuardTrial(helper).start();
    }

    private abstract static class Trial {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        final FamilyTestFixture tank;
        net.minecraft.nbt.CompoundTag expectedArchive;
        LivingEntity target;
        Trial(GameTestHelper h) {
            this.h=h;fixture=FamilyTestFixture.awakened(h);
            try{tank=FamilyTestFixture.awakened(h);}catch(RuntimeException|Error failure){fixture.close();throw failure;}
        }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE)
                            &&net.solocraft.api.hunter.HunterClassRegistry.assign(tank.player,net.solocraft.api.hunter.HunterClassRegistry.TANKER),
                    "Separate actual native Mage and Tank own their respective actions");
            fixture.state().Level=1;fixture.state().prevLevel=1;tank.state().Level=1;tank.state().prevLevel=1;tank.state().Intelligence=100;
            expectedArchive=PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("crystal"));
            for(var owner:java.util.List.of(fixture,tank)){owner.player.setData(PowerProfiles.FAMILY,"1:crystal");owner.player.setData(PowerProfiles.PROGRESSION,expectedArchive.copy());PowerProfiles.ensureAwakening(owner.player);}
            tank.player.setPos(actor.position());tank.player.setNoGravity(true);h.getLevel().addNewPlayer(tank.player);
            tank.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);tank.player.setHealth(500);
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); actor.setHealth(500);
            // Let the actual joined player's native initial damage grace expire.
            h.runAfterDelay(65,() -> guard(this::begin));
        }); }
        abstract void begin();
        FamilyProgress progress() { return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("crystal"); }
        void assertArchive() {for(var owner:java.util.List.of(fixture,tank))h.assertTrue(
                expectedArchive.equals(owner.player.getData(PowerProfiles.PROGRESSION))&&owner.player.getData(PowerProfiles.FAMILY).equals("1:crystal")
                        &&PowerProgression.get(owner.player).isEmpty(),"Paid class projectiles/prevention preserve both complete historical records without independent progression");}
        void spawn(boolean temporary) {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(temporary) target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());
        }
        void cast(String id) {
            boolean guarding=id.equals("crystal_2");var owner=guarding?tank:fixture;
            PowerCombat.clear(owner.player);
            if(!com.huntersandgates.classes.HunterClassAccess.permits(owner.player,id)){
                AbilityCooldowns.clear(owner.player,"huntersgates",id);owner.state().MP=HunterMana.maximum(owner.player);
                var retired=PowerAbilities.byId(id);NativeHunterAccess.learn(owner.player,retired.name());
                var before=owner.state().serializeNBT(owner.player.registryAccess()).copy();
                HunterAbilityRegistry.cast(owner.player,retired.name());
                h.assertTrue(owner.state().serializeNBT(owner.player.registryAccess()).equals(before)
                                &&!AbilityCooldowns.isOnCooldown(owner.player,"huntersgates",id)
                                &&com.huntersandgates.platform.PowerRuntime.activeCount(owner.player)==0&&PowerCombat.activeConstructs(owner.player)==0,
                        "An archived/copy-learned technique cannot authorize payment or effects");
                NativeHunterAccess.forget(owner.player,retired.name());
            }
            String actual=guarding?"reinforcement_2":"earth_1";
            AbilityCooldowns.clear(owner.player,"huntersgates",actual);owner.state().MP=HunterMana.maximum(owner.player);
            double before=HunterMana.current(owner.player);HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId(actual).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(owner.player,"huntersgates",actual)
                            &&HunterMana.current(owner.player)==before-HunterMana.cost(owner.player,PowerAbilities.byId(actual).cost()),
                    "The actual native class owns and pays exactly once for "+actual);assertArchive();
        }
        float incoming(boolean environmental) {
            var actor=tank.player; actor.removeAllEffects(); actor.setAbsorptionAmount(0);
            actor.invulnerableTime=0; actor.setHealth(actor.getMaxHealth());
            float before=actor.getHealth();
            actor.hurt(environmental?actor.damageSources().genericKill():actor.damageSources().mobAttack(target),12);
            return before-actor.getHealth();
        }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player);PowerCombat.clear(tank.player);if(target!=null)target.discard();try{fixture.close();}finally{tank.close();} }
    }

    private static final class Journey extends Trial {
        double level;
        String rank;
        int stage=1,index;
        Journey(GameTestHelper h) { super(h); level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player); }
        void begin() {
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Crystal begins at Beginner as an explicit old-save record");
            nextOutcome();
        }
        MasteryChallenge challenge() {
            return PowerMasteryCatalog.challenges("crystal").stream()
                    .filter(c -> c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow();
        }
        void nextOutcome() { guard(() -> {
            spawn(false);
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("crystal_1");
                h.runAfterDelay(12,() -> guard(() -> {
                    h.assertTrue(target.getHealth()<500,"The Aegis combination requires an actual Stone Lance hit first");
                    aegis();
                }));
            } else if(stage==PowerMastery.ADVANCED.ordinal()) aegis();
            else {
                cast("crystal_1");
                h.runAfterDelay(12,() -> guard(() -> {
                    h.assertTrue(target.getHealth()<500,"The next Crystal outcome needs actual hostile lance damage");
                    finishOutcome();
                }));
            }
        }); }
        void aegis() {
            PowerCombat.clear(fixture.player);
            float unprotected=incoming(false);
            h.assertTrue(unprotected>0,"The live hostile attack damages the unprotected native player");
            cast("crystal_2");
            float protectedDamage=incoming(false);
            h.assertTrue(protectedDamage<unprotected,"The genuinely paid native Tank fortification prevents actual incoming hostile damage: "+unprotected+" -> "+protectedDamage);
            finishOutcome();
        }
        void finishOutcome() { guard(() -> {
            target.discard(); PowerCombat.clear(fixture.player);PowerCombat.clear(tank.player);
            var c=challenge(); index++;
            assertArchive();h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Actual class hits and prevention cannot revive old family stages");
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),() -> nextOutcome()); return;
            }
            assertArchive();
            var restored=PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy());
            h.assertTrue(restored.families().get("crystal").equals(progress()),"Exact archived data survives the native save codec");
            if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,() -> nextOutcome()); return; }
            h.assertTrue(progress().completed().isEmpty(),"All original Crystal encounter windows finish without a retired stage grant");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Crystal mastery grants no native level, rank or System");
            close(); h.succeed();
        }); }
    }

    private static final class GuardTrial extends Trial {
        GuardTrial(GameTestHelper h) { super(h); }
        void begin() {
            // Explicit old-save Intermediate record is archival, not a live entitlement.
            expectedArchive=PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("crystal").progress("crystal",
                    FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.INTERMEDIATE,java.util.Set.of())));
            for(var owner:java.util.List.of(fixture,tank))owner.player.setData(PowerProfiles.PROGRESSION,expectedArchive.copy());
            assertArchive();
            cast("crystal_2");
            h.runAfterDelay(12,() -> guard(() -> {
                h.assertTrue(progress().evidence().isEmpty(),"Paying for idle class protection cannot alter archived research");
                incoming(true);
                h.assertTrue(progress().evidence().isEmpty(),"Blocked environmental damage has no eligible hostile witness");
                spawn(true); incoming(false);
                h.assertTrue(progress().evidence().isEmpty(),"A temporary attacker cannot farm guard mastery");
                target.discard();spawn(false);cast("crystal_2");
                float protectedDamage=incoming(false);
                PowerCombat.clear(tank.player);float unprotected=incoming(false);
                h.assertTrue(unprotected>0&&protectedDamage<unprotected,"Fresh genuinely paid native Tank protection prevents actual hostile damage");
                assertArchive();incoming(false);assertArchive();
                close(); h.succeed();
            }));
        }
    }
}
