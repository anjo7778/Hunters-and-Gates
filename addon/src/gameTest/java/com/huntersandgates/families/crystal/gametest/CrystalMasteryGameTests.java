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

/** Real native casts, incoming damage and encounter windows; no mastery receipts
 * are injected. Mana/health refill and cooldown cleanup are explicit fixture setup,
 * so these tests establish outcome reachability rather than natural resource balance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CrystalMasteryGameTests {
    @GameTest(template="empty", timeoutTicks=18000, batch="elemental_crystal_journey")
    public static void allSixCrystalStagesRequireNativeLanceHitsAndAegisPrevention(GameTestHelper helper) {
        new Journey(helper).start();
    }

    @GameTest(template="empty", timeoutTicks=240)
    public static void idleEnvironmentalAndTemporaryAttacksCannotFarmAegisMastery(GameTestHelper helper) {
        new GuardTrial(helper).start();
    }

    private abstract static class Trial {
        final GameTestHelper h;
        final FamilyTestFixture fixture;
        LivingEntity target;
        Trial(GameTestHelper h) { this.h=h; fixture=FamilyTestFixture.awakened(h); }
        void start() { guard(() -> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(3,2,1));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("crystal").orElseThrow());
            actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); actor.setHealth(500);
            // Let the actual joined player's native initial damage grace expire.
            h.runAfterDelay(65,() -> guard(this::begin));
        }); }
        abstract void begin();
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("crystal"); }
        void spawn(boolean temporary) {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4)); target.setNoGravity(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500);
            if(temporary) target.getPersistentData().putString("huntersgates_summoner",UUID.randomUUID().toString());
        }
        void cast(String id) {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates",id);
            fixture.state().MP=HunterMana.maximum(fixture.player); double before=HunterMana.current(fixture.player);
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)
                    && HunterMana.current(fixture.player)<before,"Native SLR admits and pays Crystal action "+id);
        }
        float incoming(boolean environmental) {
            var actor=fixture.player; actor.removeAllEffects(); actor.setAbsorptionAmount(0);
            actor.invulnerableTime=0; actor.setHealth(actor.getMaxHealth());
            float before=actor.getHealth();
            actor.hurt(environmental?actor.damageSources().genericKill():actor.damageSources().mobAttack(target),12);
            return before-actor.getHealth();
        }
        void guard(Runnable action) { try { action.run(); } catch(Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null)target.discard(); fixture.close(); }
    }

    private static final class Journey extends Trial {
        final double level;
        final String rank;
        int stage=1,index;
        Journey(GameTestHelper h) { super(h); level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player); }
        void begin() {
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Crystal begins at Beginner without seeded mastery");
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
            h.assertTrue(protectedDamage<unprotected,"The paid native Aegis prevents actual incoming hostile damage: "+unprotected+" -> "+protectedDamage);
            finishOutcome();
        }
        void finishOutcome() { guard(() -> {
            target.discard(); PowerCombat.clear(fixture.player);
            var c=challenge(); index++;
            var record=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id())||record!=null&&record.outcomes()>=index,
                    "The exact authored Crystal milestone accepts its useful native outcome: "+c.id()+" #"+index);
            if(index<c.outcomes()) {
                h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),() -> nextOutcome()); return;
            }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Crystal earns only the next stage: "+stage);
            var restored=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(restored.families().get("crystal").equals(progress()),"Earned Crystal progression survives the native save codec");
            com.mojang.logging.LogUtils.getLogger().info("Crystal native journey earned {} through {} useful outcomes",PowerMastery.values()[stage],index);
            if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,() -> nextOutcome()); return; }
            h.assertTrue(progress().completed().size()==5,"All five stable Crystal milestones were earned");
            h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)
                    &&!NativeHunterAccess.isSystemPlayer(fixture.player),"Crystal mastery grants no native level, rank or System");
            close(); h.succeed();
        }); }
    }

    private static final class GuardTrial extends Trial {
        GuardTrial(GameTestHelper h) { super(h); }
        void begin() {
            // This separate negative test isolates the Advanced guard milestone.
            // The full journey above earns Intermediate without a seed.
            var portfolio=PowerProgression.get(fixture.player).orElseThrow();
            var old=portfolio.families().get("crystal");
            h.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                    portfolio.progress("crystal",old.preserveLegacy(PowerMastery.INTERMEDIATE,old.legacyAbilities()))),
                    "Seed Intermediate only in this independent negative guard fixture");
            cast("crystal_2");
            h.runAfterDelay(12,() -> guard(() -> {
                h.assertTrue(progress().evidence().isEmpty(),"Paying for idle Aegis is not a guard outcome");
                incoming(true);
                h.assertTrue(progress().evidence().isEmpty(),"Blocked environmental damage has no eligible hostile witness");
                spawn(true); incoming(false);
                h.assertTrue(progress().evidence().isEmpty(),"A temporary attacker cannot farm guard mastery");
                target.discard(); spawn(false); incoming(false);
                var record=progress().evidence().get("crystal_advanced");
                h.assertTrue(record!=null&&record.outcomes()==1,"Only confirmed prevention against a genuine hostile credits Aegis");
                incoming(false);
                h.assertTrue(progress().evidence().get("crystal_advanced").outcomes()==1,"Repeated same-tick attacks cannot bypass the native milestone interval");
                close(); h.succeed();
            }));
        }
    }
}
