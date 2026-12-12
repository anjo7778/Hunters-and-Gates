package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Preserves retired Treasury data through the original33quiet encounters and
 * paid returning-weapon cycle of an earlier genuinely selected Creation job.
 * Advanced Creation research is explicit isolated fixture setup, not an earning
 * journey or a new-job starting-state claim. No Treasury source is authorized. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TreasuryMasteryPlaythrough {
    @GameTest(template="formation_arena",batch="treasury_mastery_playthrough",setupTicks=4,timeoutTicks=25000)
    public static void earnedCreationCombatPreservesRetiredTreasuryThroughOriginalEncounterAndUpkeepWindows(GameTestHelper helper){
        var trial=new Trial(helper);
        try{trial.start();}catch(RuntimeException|Error failure){trial.close();throw failure;}
    }
    private static final class Trial {
        final GameTestHelper helper;FamilyTestFixture fixture;Husk witness;PowerArmamentEntity dominion;
        net.minecraft.world.phys.Vec3 origin;
        double nativeLevel,initialMana,fixtureRecovery,spent,dominionMana;String nativeRank;boolean nativeSystem,closed;
        int outcomes;
        Trial(GameTestHelper helper){this.helper=helper;}
        void later(int ticks,Runnable action){helper.runAfterDelay(ticks,()->{if(closed)return;try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        void start(){
            fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            fixture.qualifyNativeJob(helper,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
            var owned=PowerProgression.get(fixture.player).orElseThrow();var research=owned.families().get("spirit_arsenal");
            var advanced=owned.progress("spirit_arsenal",research.preserveLegacy(PowerMastery.TRANSCENDENT,research.legacyAbilities()));
            helper.assertTrue(advanced.equals(owned)||PowerProgression.updatePlayer(fixture.player,owned.revision(),advanced),
                    "Explicit earlier-earned Creation research fixture uses the existing monotonic owner");
            fixture.player.setData(PowerProfiles.FAMILY,"1:gate_of_babylon");fixture.player.setData(PowerProfiles.PROGRESSION,archive());
            origin=fixture.player.position();
            helper.onEachTick(()->{if(!closed){fixture.player.tick();fixture.player.doTick();}});
            helper.assertTrue(progress().equals(FamilyProgress.BEGINNER),"The treasury starts with no seeded stage, challenge witness or legacy technique");
            fixture.state().Intelligence=100;PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",1000000);
            initialMana=HunterMana.current(fixture.player);nativeLevel=fixture.state().Level;nativeRank=NativeHunterAccess.rank(fixture.player);nativeSystem=fixture.state().Player;
            next();
        }
        net.minecraft.nbt.CompoundTag archive(){return PowerPortfolioNbt.write(PowerPortfolio.EMPTY.acquire("gate_of_babylon"));}
        FamilyProgress progress(){return PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION)).families().get("gate_of_babylon");}
        void assertArchive(){helper.assertTrue(archive().equals(fixture.player.getData(PowerProfiles.PROGRESSION))
                        &&fixture.player.getData(PowerProfiles.FAMILY).equals("1:gate_of_babylon")
                        &&PowerProgression.get(fixture.player).filter(record->!record.owns("gate_of_babylon")&&record.owns("spirit_arsenal")).isPresent(),
                "Only actual earlier Creation owns live research; both complete old Treasury attachments remain unchanged");}
        void opponent(){
            witness=EntityType.HUSK.create(helper.getLevel());witness.setNoAi(true);witness.setNoGravity(true);
            witness.setPos(fixture.player.position().add(0,0,6));witness.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);witness.setHealth(1000);
            helper.assertTrue(helper.getLevel().addFreshEntity(witness)&&NativeHunterAccess.isValidTarget(fixture.player,witness),"An independent eligible combat witness enters the loaded arena");
        }
        void cast(String suffix){
            String retired="gate_of_babylon_"+suffix;var unavailable=PowerAbilities.byId(retired);
            NativeHunterAccess.learn(fixture.player,unavailable.name());var nativeBefore=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();
            float health=witness.getHealth();int existing=PowerCombat.activeConstructs(fixture.player);
            var sources=helper.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(64),weapon->weapon.ownedBy(fixture.player)).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet());
            HunterAbilityRegistry.cast(fixture.player,unavailable.name());
            helper.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(nativeBefore)&&witness.getHealth()==health
                            &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",retired)&&PowerCombat.activeConstructs(fixture.player)==existing
                            &&helper.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(64),weapon->weapon.ownedBy(fixture.player)).stream().map(net.minecraft.world.entity.Entity::getUUID).collect(java.util.stream.Collectors.toSet()).equals(sources),
                    "Copied retired Treasury entries cannot charge, damage or create projected channels");
            NativeHunterAccess.forget(fixture.player,unavailable.name());
            String id=switch(suffix){case "1"->"spirit_arsenal";case "2"->"arsenal_guard";case "golden_shutter"->"arsenal_parrying_constellation";
                case "weapon_gate_net"->"arsenal_thousandfold_phalanx";case "royal_treasury_dominion"->"arsenal_infinite_blade_dominion";default->throw new AssertionError(suffix);};
            var ability=PowerAbilities.byId(id);double before=HunterMana.current(fixture.player);
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&NativeHunterAccess.hasLearned(fixture.player,ability.name()),"Earned stage naturally teaches an available native skill: "+id);
            HunterAbilityRegistry.cast(fixture.player,ability.name());
            int cost=HunterMana.cost(fixture.player,ability.cost());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==before-cost,"A real survival cast pays exactly one native initial cost: "+id+" outcome="+outcomes+" mana="+before+" -> "+HunterMana.current(fixture.player)+" cost="+cost+" alive="+fixture.player.isAlive()+" admitted="+PowerCombat.canUseAbility(fixture.player,id)+" action="+com.huntersandgates.integration.NativeActionCastGate.reason(fixture.player)
                    +" position="+fixture.player.position()+" velocity="+fixture.player.getDeltaMovement()+" yaw="+fixture.player.getYRot()+" pitch="+fixture.player.getXRot()
                    +" mastery="+PowerProgression.effective(fixture.player,"spirit_arsenal")+" constructs="+PowerCombat.activeConstructs(fixture.player)
                    +" nearbyFormations="+helper.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(128)).stream().map(e->e.getUUID()+":"+e.sourceAbility()+":owned="+e.ownedBy(fixture.player)).toList());
            spent+=cost;
        }
        void next(){
            // Explicit between-encounter test setup, as in the native family
            // matrix. Never refill between a combination's two paid casts or
            // while observing the Transcendent upkeep/return cycle. No native
            // cooldown is cleared and no mastery witness is manufactured.
            // Match the actual Arsenal encounter fixture: earlier native hits
            // can displace a gravity-free actor. Re-establish this independent
            // arena only after cleanup and all original quiet world ticks, so
            // the later rearward wall does not inherit earlier knockback drift.
            fixture.player.setPos(origin);fixture.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            fixture.player.setYRot(0);fixture.player.setXRot(0);
            reserve();
            opponent();
            if(outcomes<3||outcomes>=7&&outcomes<13){cast("1");}
            else if(outcomes<7){
                // Creation guards genuinely protect melee within four blocks.
                // Keep the original guard observation tick, with an eligible
                // close hostile instead of claiming protection from six blocks.
                witness.setPos(fixture.player.position().add(0,0,3));
                cast("2");later(8,()->{fixture.player.invulnerableTime=0;fixture.player.hurt(fixture.player.damageSources().mobAttack(witness),2);});
            }else if(outcomes<21){
                cast("1");later(32,()->cast("golden_shutter"));later(53,()->{
                    var arrow=new Arrow(EntityType.ARROW,helper.getLevel());arrow.setOwner(witness);arrow.setNoGravity(true);
                    arrow.setPos(fixture.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.7);helper.getLevel().addFreshEntity(arrow);
                });
            }else cast("weapon_gate_net");
            later(110,this::verifyOutcome);
        }
        void verifyOutcome(){
            var weapons=helper.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(32),weapon->weapon.ownedBy(fixture.player));
            boolean useful=witness.getHealth()<1000||weapons.stream().anyMatch(weapon->weapon.hits()>0||weapon.interceptions()>0);
            helper.assertTrue(useful,"Every original encounter requires actual Creation damage or protection, not merely paying for a cast");
            outcomes++;assertArchive();
            helper.assertTrue(progress().equals(FamilyProgress.BEGINNER),"All real paid Creation outcomes leave retired Treasury research archival");
            // This fixture's embedded transport has no normal connection tick.
            // Invoke the same native-learning synchronization as PlayerTick;
            // it reads the earned record and cannot submit or seed evidence.
            PowerProfiles.ensureAwakening(fixture.player);
            PowerCombat.clear(fixture.player);witness.discard();witness=null;
            if(outcomes==33){
                helper.assertTrue(outcomes==33&&progress().completed().isEmpty(),"All33original encounters execute without reviving any of the five retired transitions");
                later(30,this::transcend);
            }else later(590,this::next); // Actual world ticks separate encounters; no clock edits.
        }
        void transcend(){
            reserve();opponent();cast("royal_treasury_dominion");dominionMana=HunterMana.current(fixture.player);
            dominion=helper.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(16),c->c.ownedBy(fixture.player)).getFirst();
            later(125,()->{
                helper.assertTrue(dominion.volleys()>=2&&dominion.hits()>=2&&HunterMana.current(fixture.player)<dominionMana,"Earned Transcendence returns surviving channels and pays useful native upkeep for subsequent volleys");
                helper.assertTrue(fixture.state().Level==nativeLevel&&NativeHunterAccess.rank(fixture.player).equals(nativeRank)&&fixture.state().Player==nativeSystem,"Six-stage mastery changes no Hunter rank, level or System ownership");
                helper.assertTrue(HunterMana.current(fixture.player)<=initialMana+fixtureRecovery-spent&&progress().equals(FamilyProgress.BEGINNER),"Every cast and useful automatic operation consumed the native resource owner; only explicit encounter fixture recovery supplied reserves");
                assertArchive();helper.assertTrue(PowerPortfolioNbt.read(fixture.player.getData(PowerProfiles.PROGRESSION).copy()).families().get("gate_of_babylon").equals(progress()),"Exact old Treasury record survives its native save codec");
                close();helper.succeed();
            });
        }
        void reserve(){double reserve=HunterMana.maximum(fixture.player);fixtureRecovery+=Math.max(0,reserve-HunterMana.current(fixture.player));fixture.state().MP=reserve;}
        void close(){if(closed)return;closed=true;if(witness!=null)witness.discard();if(fixture!=null){PowerCombat.clear(fixture.player);fixture.close();}}
    }
}
