package com.huntersandgates.families.probability.gametest;

import com.huntersandgates.families.probability.FateLedger;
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
public final class ProbabilityMasteryGameTests {
    @GameTest(template="formation_arena",timeoutTicks=60000,batch="spatial_probability_journey")
    public static void sixStagesRequireActualDefenseDomainReadingAndConservedUnseededDraws(GameTestHelper h) { new Journey(h).start(); }
    private static final class Journey {
        final GameTestHelper h; final FamilyTestFixture fixture; final double level; final String rank;
        LivingEntity target; FateLedger ledger; int stage=1,index,attempts; int priorEvidence; float beforeHealth; double paid;
        net.minecraft.world.phys.Vec3 origin;
        Journey(GameTestHelper h) { this.h=h; fixture=FamilyTestFixture.awakened(h); level=fixture.state().Level; rank=NativeHunterAccess.rank(fixture.player); }
        void start() { guard(()-> {
            var actor=fixture.player; var pos=h.absolutePos(new BlockPos(8,2,8)); actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            origin=actor.position(); actor.setYRot(0); actor.setXRot(0); actor.setNoGravity(true); h.getLevel().addNewPlayer(actor);
            for(int tick=0;tick<61;tick++) actor.tick(); // Ordinary independent spawn-grace fixture warmup.
            fixture.state().Intelligence=100; PowerProfiles.assignForTest(actor,PowerFamily.fromId("probability").orElseThrow());
            net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);
            h.assertTrue(progress().earned()==PowerMastery.BEGINNER,"Probability begins without seeded mastery evidence or forced RNG"); next();
        }); }
        FamilyProgress progress() { return PowerProgression.get(fixture.player).orElseThrow().families().get("probability"); }
        MasteryChallenge challenge() { return PowerMasteryCatalog.challenges("probability").stream().filter(c->c.unlocks()==PowerMastery.values()[stage]).findFirst().orElseThrow(); }
        int evidenceCount() { var evidence=progress().evidence().get(challenge().id()); return evidence==null?0:evidence.outcomes(); }
        void next() { guard(()-> {
            h.assertTrue(++attempts<=80,"The unseeded native journey has a finite per-stage trial budget; it never rerolls a settled declaration");
            // Independent geometry setup removes knockback from the previous
            // actual incoming hit; this placement is never ability evidence.
            fixture.player.connection.teleport(origin.x,origin.y,origin.z,0,0); fixture.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            fixture.player.setHealth(fixture.player.getMaxHealth());
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,11)); target.setNoGravity(true); ((Mob)target).setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); target.setHealth(500); ledger=null; priorEvidence=evidenceCount();
            if(stage==PowerMastery.MASTER.ordinal()) {
                cast("probability_risk_reading",true);
                h.runAfterDelay(2,()->guard(()-> {
                    h.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),"An actual useful native reading opens the combination");
                    h.runAfterDelay(23,()->guard(()-> { cast("probability_declared_outcome",false); ledger=onlyLedger(); h.runAfterDelay(45,this::finish); }));
                }));
            } else {
                cast(challenge().abilities().iterator().next(),true);
                if(stage==PowerMastery.INTERMEDIATE.ordinal()) h.runAfterDelay(2,()->guard(()-> {
                    beforeHealth=fixture.player.getHealth(); fixture.player.hurt(fixture.player.damageSources().mobAttack(target),8);
                    h.runAfterDelay(1,()->bodyTick(21,this::finish));
                }));
                else if(stage==PowerMastery.TRANSCENDENT.ordinal()) { ledger=onlyLedger(); h.runAfterDelay(65,this::finish); }
                else h.runAfterDelay(stage==PowerMastery.ADVANCED.ordinal()?27:3,this::finish);
            }
        }); }
        FateLedger onlyLedger() { return h.getLevel().getEntitiesOfClass(FateLedger.class,fixture.player.getBoundingBox().inflate(24),f->f.ownedBy(fixture.player)).getFirst(); }
        void cast(String id,boolean independentSetup) {
            PowerCombat.clear(fixture.player);
            if(independentSetup) {
                AbilityCooldowns.clear(fixture.player,"huntersgates",id); fixture.state().Mana=HunterMana.maximum(fixture.player); fixture.state().MP=fixture.state().Mana;
            }
            double mana=HunterMana.current(fixture.player); HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name()); paid=HunterMana.current(fixture.player);
            h.assertTrue(paid<mana&&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id),"Each declaration, reading or ward is a real paid native cast: "+id);
        }
        void bodyTick(int remaining,Runnable complete) { guard(()-> {
            // The embedded player has no network listener to drive ordinary
            // body recovery. Advance it once per actual scheduled server tick.
            fixture.player.tick(); fixture.player.doTick();
            if(remaining==1) complete.run(); else h.runAfterDelay(1,()->bodyTick(remaining-1,complete));
        }); }
        void finish() { guard(()-> {
            boolean earned=progress().completed().contains(challenge().id())||evidenceCount()>priorEvidence;
            if(stage==PowerMastery.INTERMEDIATE.ordinal()) {
                if(earned) h.assertTrue(fixture.player.getHealth()>beforeHealth-7.5,"A genuine native prevented-damage event confirms Fortune Ward mastery");
                else h.assertTrue(fixture.player.getHealth()<beforeHealth,"A failed native defensive roll does not manufacture a useful guard receipt");
            } else if(stage==PowerMastery.ADVANCED.ordinal()) h.assertTrue(earned&&target.getHealth()<500,"Actual native domain damage earns its own milestone: health="+target.getHealth()+", distance="+fixture.player.distanceTo(target)+", progress="+progress());
            else if(stage==PowerMastery.EXPERT.ordinal()) h.assertTrue(earned&&target.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING),"A confirmed useful native reading earns the contested-information milestone");
            else {
                h.assertTrue(ledger.attempts()==1&&ledger.settled()&&ledger.declaredTargets().size()==1,"One real eligible target receives at most one native draw in this original declaration");
                h.assertTrue(earned==(target.getHealth()<500),"Only a confirmed native hostile hit can earn chance-based hit mastery");
                if(!earned) h.assertTrue(evidenceCount()==priorEvidence&&HunterMana.current(fixture.player)==paid,"A failed settled native draw grants no evidence and refunds no paid cost");
            }
            target.discard(); PowerCombat.clear(fixture.player);
            if(!earned) { h.runAfterDelay(Math.max(650,challenge().minimumInterval()+30),this::next); return; }
            index++; var c=challenge();
            if(index<c.outcomes()) { h.runAfterDelay(index%2==0?650:Math.max(125,c.minimumInterval()+30),this::next); return; }
            h.assertTrue(progress().earned()==PowerMastery.values()[stage],"Each Probability stage follows its actual individual useful outcomes");
            var saved=PowerPortfolioNbt.read(PowerPortfolioNbt.write(PowerProgression.get(fixture.player).orElseThrow())); h.assertTrue(saved.families().get("probability").equals(progress()),"Stable earned Probability milestones survive the native codec");
            h.runAfterDelay(25,()->guard(()-> {
                PowerProfiles.ensureAwakening(fixture.player);
                String owned=switch(PowerMastery.values()[stage]) { case INTERMEDIATE -> "probability_declared_outcome"; case ADVANCED,EXPERT -> "probability_unlucky_opening"; case MASTER -> "probability_field_of_possibilities"; default -> "probability_causal_ledger"; };
                h.assertTrue(NativeHunterAccess.hasLearned(fixture.player,PowerAbilities.byId(owned).name()),"Ordinary native profile synchronization retains genuinely earned Probability techniques");
                if(++stage<PowerMastery.values().length) { index=0; attempts=0; h.runAfterDelay(650,this::next); return; }
                h.assertTrue(progress().completed().size()==5&&fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&!NativeHunterAccess.isSystemPlayer(fixture.player),"Individual mastery grants no native level, rank, System or Authority");
                close(); h.succeed();
            }));
        }); }
        void guard(Runnable action) { try { action.run(); } catch(Throwable error) { close(); throw error; } }
        void close() { PowerCombat.clear(fixture.player); if(target!=null) target.discard(); fixture.close(); }
    }
}
