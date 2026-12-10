package com.huntersandgates.families.fire.gametest;

import com.huntersandgates.test.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.families.fire.PowerMarks;
import com.huntersandgates.power.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Retired Fire cells/marks/warmth are refused under explicit old-save records.
 * Positive gameplay belongs to actual Mage/Tank spells or an earlier earned
 * Soul Warden. No retired field, chain, ward or progression pass is claimed. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FireFieldGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_b024e1b80a3b")
    public static void actualMageCinderHitsWithoutRevivingRetiredPillarsOrChangingTerrain(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(6);f.deny("fire_flame_pillar");f.cast("fire_1");
            f.after(18,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"The actual native Mage projectile causes attributed hostile damage");
                h.assertTrue(h.getBlockState(new BlockPos(8,1,14)).is(Blocks.STONE)&&h.getBlockState(new BlockPos(8,3,14)).isAir(),"No retired pillar places fire or replaces terrain");
                PowerCombat.clear(f.player);h.assertTrue(PowerCombat.activeConstructs(f.player)==0,"Existing character cleanup ends the real class source");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_6014bd0d8e0d")
    public static void nativeTankProtectionIsFiniteAndRetiredFirebreakCannotLeaveAnInvisibleWard(GameTestHelper h){
        try(var f=new RetiredClassFieldFixture(h,"fire")){
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(f.player,net.solocraft.api.hunter.HunterClassRegistry.TANKER),"Actual native Tank owns finite protection");PowerProfiles.ensureAwakening(f.player);
            var target=f.enemy(2);f.player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);f.player.setHealth(200);
            f.deny("fire_firebreak");f.cast("reinforcement_2");
            f.player.invulnerableTime=0;float before=f.player.getHealth();f.player.hurt(f.player.damageSources().mobAttack(target),12);float protectedDamage=before-f.player.getHealth();
            PowerCombat.clear(f.player);f.player.invulnerableTime=0;f.player.setHealth(200);before=f.player.getHealth();f.player.hurt(f.player.damageSources().mobAttack(target),12);float exposed=before-f.player.getHealth();
            h.assertTrue(exposed>0&&protectedDamage<exposed,"A genuinely paid finite Tank barrier prevents real hostile damage and owner cleanup removes protection");
            f.deny("fire_firebreak");h.assertTrue(PowerRuntime.activeCount(f.player)==0,"Refused old Firebreak leaves no invisible permanent guard");f.preserved();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_2d4a9628dcfe")
    public static void archivedPrimordialAndWarmthCannotRecycleActualMageDomainsOrHealForFree(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(3.5);f.player.setHealth(10);f.deny("fire_primordial_flame");f.deny("fire_warmth_transfer");f.cast("fire_2");double paid=HunterMana.current(f.player);
            f.deny("fire_warmth_transfer");f.after(30,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&f.player.getHealth()==10&&HunterMana.current(f.player)==paid,
                    "A real occupied Mage pulse deals its own paid damage without retired upkeep, warmth recovery or a fabricated ward conversion");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_e0c137ed60e9")
    public static void nativeMageResourcesGateItsOwnSpellWhileRetiredWarmthAndPrimordialStayDenied(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(6);f.player.setHealth(10);f.state().MP=0;f.deny("fire_warmth_transfer");f.deny("fire_primordial_flame");
            HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("fire_1").name());
            h.assertTrue(HunterMana.current(f.player)==0&&PowerCombat.activeConstructs(f.player)==0&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates","fire_1")&&f.player.getHealth()==10,
                    "The real native resource owner refuses an unaffordable class spell without effects, cooldown or free recovery");
            f.state().MP=HunterMana.maximum(f.player);f.deny("fire_primordial_flame");f.cast("fire_1");
            f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"The same actual native spell works and pays after explicit fixture resource recovery");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_e01d74a7134e")
    public static void retiredKindleCannotOverwriteAnActualEarnedSoulWardenControlLease(GameTestHelper h){
        try(var f=new RetiredClassFieldFixture(h,"fire")){
            f.nativeFixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);
            var target=f.enemy(6);f.cast("sans_blue_soul");f.deny("fire_kindled_mark");
            h.assertTrue(PowerOperations.controlled(target,"blue_soul")&&!PowerMarks.has(f.player,target,"fire"),"Retired marks cannot overwrite the actual earned native class advancement source");
            PowerCombat.clear(f.player);h.assertTrue(!PowerOperations.controlled(target,"blue_soul")&&!PowerMarks.has(f.player,target,"fire"),"Cleanup releases the actual class control and leaves no retired imprint");f.preserved();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_80ce62dcaaf4")
    public static void actualMageAreaDamageNeedsNoRetiredKindleOrChainedColumnGrant(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(3.5);var secondary=f.enemy(4.2);secondary.setPos(secondary.position().add(1,0,0));
            f.deny("fire_kindled_mark");f.deny("fire_flame_pillar");f.cast("fire_2");
            f.after(30,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&secondary.getHealth()<secondary.getMaxHealth()
                    &&!PowerMarks.has(f.player,target,"fire")&&!PowerMarks.has(f.player,secondary,"fire"),"Two genuinely in-range hostiles take actual Mage domain damage without a copied retired mark or chain grant");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_firefieldgametests_95fba06203f9")
    public static void retiredAshCannotReplaceForeignPotionsAcrossRealEntryExitAndClassCleanupWindows(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(4);target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,200,1));f.deny("fire_ash_veil");f.cast("ice_2");
            f.after(22,()->{
                h.assertTrue(PowerOperations.controlled(target,"root")&&target.getEffect(MobEffects.BLINDNESS).getAmplifier()==1,"Actual Frozen Ground owns its root and the independent blindness remains foreign");
                target.setPos(f.player.position().add(0,0,9));f.deny("fire_ash_veil");
                f.after(2,()->{
                    h.assertTrue(target.hasEffect(MobEffects.BLINDNESS)&&target.getEffect(MobEffects.BLINDNESS).getAmplifier()==1,"Leaving the actual domain cannot erase or replace an unrelated potion");target.setPos(f.player.position().add(0,0,4));
                    f.after(22,()->{try(f){
                        h.assertTrue(PowerOperations.controlled(target,"root"),"Returning to the still-live actual class domain receives a real native control pulse");
                        PowerCombat.clear(f.player);var external=target.getEffect(MobEffects.BLINDNESS);
                        h.assertTrue(!PowerOperations.controlled(target,"root")&&external!=null&&external.getAmplifier()==1&&external.getDuration()>150,"Class cleanup releases its source while preserving the exact foreign potion contribution");f.preserved();h.succeed();
                    }});
                });
            });
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_03bdc42d5f0e")
    public static void nativeMageFireSpellsPreserveFireImmunityAndNativePartySafetyWithoutRetiredColumns(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var target=f.enemy(4);var ally=f.own(FamilyTestFixture.awakened(h));f.state().party="class_fire_friends";ally.state().party=f.state().party;
            h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position());float friendly=ally.player.getHealth();
            var immune=f.track(EntityType.BLAZE.create(h.getLevel()));h.assertTrue(immune!=null,"A real native fire-immune hostile exists");immune.setNoAi(true);immune.setNoGravity(true);immune.setPos(target.position());h.getLevel().addFreshEntity(immune);float hp=immune.getHealth();
            f.deny("fire_flame_pillar");f.cast("fire_2");
            f.after(30,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==friendly&&immune.getHealth()==hp&&!immune.isOnFire(),"The actual paid native Mage fire domain damages its ordinary hostile while preserving party allies and fire-immune targets");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_native_fire_projectile_immunity")
    public static void nativeMageFireProjectileCannotDamageOrIgniteAFireImmuneTarget(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"fire");try{
            var immune=f.track(EntityType.BLAZE.create(h.getLevel()));immune.setNoAi(true);immune.setNoGravity(true);immune.setPos(f.player.position().add(0,0,4));
            h.assertTrue(h.getLevel().addFreshEntity(immune),"Actual fire-immune hostile joins the native projectile lane");float hp=immune.getHealth();
            f.cast("fire_1");double paid=HunterMana.current(f.player);
            f.after(12,()->{try(f){h.assertTrue(immune.getHealth()==hp&&!immune.isOnFire()&&HunterMana.current(f.player)==paid
                    &&PowerCombat.activeConstructs(f.player)==0,"A genuinely paid native Mage projectile respects actual fire immunity, ends on collision and grants no fabricated refund");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }

}
