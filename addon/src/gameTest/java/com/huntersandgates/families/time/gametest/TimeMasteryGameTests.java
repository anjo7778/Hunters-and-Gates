package com.huntersandgates.families.time.gametest;

import com.huntersandgates.families.time.ChronalWindow;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TimeMasteryGameTests {
    @GameTest(template="formation_arena",timeoutTicks=22000,batch="spatial_time_journey")
    public static void sixStagesRequireActualLocksStrikesSnareCombinationAndScheduledControl(GameTestHelper h) { new Journey(h).start(); }
    private static final class Journey {
        final GameTestHelper h; final FamilyTestFixture fixture; final double level; final String rank;
        LivingEntity target; ChronalWindow clock; int stage=1,index;
        Journey(GameTestHelper h) { this.h=h; fixture=FamilyTestFixture.awakened(h); level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player); }
        void start() { guard(()-> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(8,2,8));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5); actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor); fixture.state().Intelligence=100;
            actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("time").orElseThrow());
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Time begins without seeded challenge evidence"); next();
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("time"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("time").stream().filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        void next() { guard(()-> {
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,11)); target.setNoGravity(true); ((Mob)target).setNoAi(false);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500); clock=null;
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("time_time_snare");
                h.runAfterDelay(2,()->guard(()-> {
                    h.assertTrue(com.huntersandgates.platform.PowerOperations.controlled(target,"stasis") && ((Mob)target).isNoAi(),"The combination opener is actual source-owned native stasis");
                    h.runAfterDelay(23,()->guard(()-> { cast("time_delayed_strike"); clock=onlyClock(); h.runAfterDelay(45,this::finish); }));
                }));
            } else {
                cast(challenge().abilities().iterator().next());
                if(stage==PowerMastery.TRANSCENDENT.ordinal()) { clock=onlyClock(); h.runAfterDelay(25,this::finish); }
                else if(stage==PowerMastery.ADVANCED.ordinal()) h.runAfterDelay(1,()->combatTick(25,()-> {
                    h.assertTrue(com.huntersandgates.platform.PowerRuntime.activeTechniques(fixture.player,com.huntersandgates.platform.PowerCatalog.Operator.BUFF).contains("time_2"),"Borrowed Moment remains a real native buff during the attack");
                    h.assertTrue(fixture.player.getAttackStrengthScale(.5f)>.9f,"The disposable networkless player's native attack cooldown advances through real scheduled ticks");
                    fixture.player.attack(target); h.runAfterDelay(1,this::finish);
                }));
                else h.runAfterDelay(stage==PowerMastery.INTERMEDIATE.ordinal()?25:4,this::finish);
            }
        }); }
        void combatTick(int remaining,Runnable complete) { guard(()-> {
            // This embedded player has no live network listener to call doTick.
            // Drive its ordinary native body tick once per real server tick;
            // never advance the world clock or set attack-cooldown counters.
            fixture.player.doTick();
            if(remaining==1) complete.run(); else h.runAfterDelay(1,()->combatTick(remaining-1,complete));
        }); }
        ChronalWindow onlyClock() { return h.getLevel().getEntitiesOfClass(ChronalWindow.class,fixture.player.getBoundingBox().inflate(24),c->c.ownedBy(fixture.player)).getFirst(); }
        void cast(String id) {
            PowerCombat.clear(fixture.player); AbilityCooldowns.clear(fixture.player,"huntersgates",id); fixture.state().MP=HunterMana.maximum(fixture.player);
            double mana=HunterMana.current(fixture.player); HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
            h.assertTrue(HunterMana.current(fixture.player)<mana && AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Each Time journey action is an actual paid native cast: "+id);
        }
        void finish() { guard(()-> {
            if(stage==PowerMastery.ADVANCED.ordinal() || stage==PowerMastery.MASTER.ordinal()) h.assertTrue(target.getHealth()<500,"Actual hostile health loss confirms each striking milestone");
            else h.assertTrue(com.huntersandgates.platform.PowerOperations.controlled(target,"stasis") && ((Mob)target).isNoAi(),"Actual shared native stasis confirms the temporal-control milestone");
            if(stage==PowerMastery.MASTER.ordinal()) h.assertTrue(clock.hits()==1 && clock.resolved()==1,"The combination ends in one actual delayed hit after its real local deadline");
            if(stage==PowerMastery.TRANSCENDENT.ordinal()) h.assertTrue(clock.controls()==1 && clock.resolved()==1,"The final transition follows a committed scheduled control, rather than a clock animation");
            target.discard(); PowerCombat.clear(fixture.player); var c=challenge(); index++;
            var evidence=progress().evidence().get(c.id());
            h.assertTrue(progress().completed().contains(c.id()) || evidence!=null && evidence.outcomes()>=index,"The exact stable Time milestone receives the native useful event: "+c.id()+" #"+index+" "+progress());
            if(index<c.outcomes()) { h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::next); return; }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Individual Time mastery earns the next stage in order");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow()));
            h.assertTrue(saved.families().get("time").equals(progress()),"Stable earned Time milestones round-trip through the native codec");
            h.runAfterDelay(25,()->guard(()-> {
                PowerProfiles.ensureAwakening(fixture.player);
                String unlocked=switch(PowerMastery.values()[stage]) {
                    case INTERMEDIATE -> "time_brief_reprieve"; case ADVANCED -> "time_time_snare";
                    case EXPERT -> "time_delayed_strike"; case MASTER -> "time_localized_chronosphere"; default -> "time_temporal_sovereignty";
                };
                h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(unlocked).name()),"Ordinary native profile synchronization learns the genuinely earned skill");
                if(++stage<PowerMastery.values().length) { index=0; h.runAfterDelay(650,this::next); return; }
                h.assertTrue(progress().completed().size()==5 && fixture.state().Level==level && NativeHunterAccess.rank(fixture.player).equals(rank)
                        && !NativeHunterAccess.isSystemPlayer(fixture.player),"Individual mastery grants no native level, rank, System or Authority");
                close(); h.succeed();
            }));
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable error) { close(); throw error; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
