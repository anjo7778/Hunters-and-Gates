package com.huntersandgates.families.water.gametest;

import com.huntersandgates.families.water.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Disposable canonical EXTENSION proof; no fake lease, direct potion-grant substitute or extra economy. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ReadyWaterStatusContractGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=135)
    public static void exactReleasePreservesAnotherPaidSourceUntilItsNaturalTtl(GameTestHelper h){
        var test=new Scenario(h);var self=test.cast();var target=FamilyTestFixture.enemy(h);
        test.targets.add(target);target.setPos(test.actor.position().add(0,0,3));
        var other=test.cast(ReadyWaterModule.HOSTILE);
        h.assertTrue(other.patient()==target&&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "A second genuine paid native ability owns a distinct patient/effect and native payment receipt");
        double beforeRelease=HunterMana.current(test.actor);
        h.assertTrue(self.sourceLease()!=other.sourceLease()&&self.releaseProof()==PowerRuntime.StatusRelease.RELEASED
                        &&!test.actor.hasEffect(MobEffects.MOVEMENT_SPEED)&&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        &&other.leaseValid()&&HunterMana.current(test.actor)==beforeRelease,"Releasing one exact source never removes another source's admitted status or refunds its payment");
        test.after(86,()->{
            h.assertTrue(!target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&other.isRemoved()&&other.releaseProof()==PowerRuntime.StatusRelease.NONE,
                    "The remaining contribution and finite controller expire naturally at their own TTL without a refresh or manual tick");
            test.payment(2); // Natural regeneration/stat updates are not a second cast or a refund by this owner.
            test.close();h.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=50)
    public static void realPaidDeclaredSourceRejectsForeignSourceEffectAndRefreshThenCancelsExactly(GameTestHelper h){
        try(var test=new Scenario(h);var other=FamilyTestFixture.awakened(h)){
            var source=test.cast();var current=test.actor.getEffect(MobEffects.MOVEMENT_SPEED);int duration=current.getDuration();
            h.assertTrue(!source.requestProof(test.actor,new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,0))
                            &&test.actor.getEffect(MobEffects.MOVEMENT_SPEED)==current&&current.getDuration()==duration,
                    "A live exact source cannot recast-refresh a preexisting same-type grant");
            h.assertTrue(!source.requestProof(test.actor,new MobEffectInstance(MobEffects.JUMP,80,0))
                            &&!source.requestProof(test.actor,new MobEffectInstance(MobEffects.MOVEMENT_SPEED,81,0))
                            &&!source.requestProof(test.actor,new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,1)),
                    "The canonical execution rejects undeclared effects and excessive declared duration/amplifier");
            h.assertTrue(!PowerRuntime.applyStatus(other.player,other.player,new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,0),source.sourceLease())
                            &&!other.player.hasEffect(MobEffects.MOVEMENT_SPEED),"A different real player's identity cannot reuse the admitted source lease");
            var canonical=PowerCatalog.get().abilities().get(ReadyWaterModule.SELF).steps().getLast();
            var forged=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,new HashMap<>(canonical.parameters()));
            var request=new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,0);var noncanonical=PowerEngine.lease(test.actor,ReadyWaterModule.SELF,forged);
            h.assertTrue(com.huntersandgates.platform.extensions.FamilyModules.permitsStatus(test.actor,test.actor,request,source.sourceLease())
                            &&(noncanonical==null||!com.huntersandgates.platform.extensions.FamilyModules.permitsStatus(test.actor,test.actor,request,noncanonical)
                            &&!PowerRuntime.applyStatus(test.actor,test.actor,request,noncanonical)),
                    "Only the real canonical source passes exact status routing; a constructible value-equal step lease grants no status permission");
            double beforeCancel=HunterMana.current(test.actor);PowerCombat.clear(test.actor);
            h.assertTrue(source.isRemoved()&&!source.sourceLease().valid(test.actor)&&!test.actor.hasEffect(MobEffects.MOVEMENT_SPEED)
                            &&source.releaseProof()==PowerRuntime.StatusRelease.NONE&&HunterMana.current(test.actor)==beforeCancel,"Normal source cancellation ends the exact admitted grant and controller once without refunding its payment");
            test.payment();
        }h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=65)
    public static void declaredExtensionReleasePreservesForeignVisibleAndHiddenContributions(GameTestHelper h){
        var test=new Scenario(h);var source=test.cast();int foreignAt=test.actor.tickCount;
        test.actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,200,0),test.actor);
        test.actor.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,20,2),test.actor);
        double beforeRelease=HunterMana.current(test.actor);
        h.assertTrue(source.releaseProof()==PowerRuntime.StatusRelease.RELEASED&&HunterMana.current(test.actor)==beforeRelease,
                "Exact declared EXTENSION release settles through the shared native status owner without refunding or charging again");
        var top=test.actor.getEffect(MobEffects.MOVEMENT_SPEED);var saved=top==null?new CompoundTag():(CompoundTag)top.save();
        h.assertTrue(top!=null&&top.getAmplifier()==2&&saved.contains("hidden_effect",Tag.TAG_COMPOUND)
                        &&saved.getCompound("hidden_effect").getInt("amplifier")==0,
                "Stronger-short and weaker-long foreign contributions retain their native visible/hidden stack");
        test.after(25,()->{
            var remaining=test.actor.getEffect(MobEffects.MOVEMENT_SPEED);
            h.assertTrue(remaining!=null&&remaining.getAmplifier()==0&&Math.abs(remaining.getDuration()-(200-(test.actor.tickCount-foreignAt)))<=1,
                    "Only the naturally aged foreign tail resumes after its stronger head expires: actual="+remaining+" elapsed="+(test.actor.tickCount-foreignAt));
            test.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=65)
    public static void declaredExtensionHonorsNativeAddAndRemovalVetoWithoutFreeEffectOrRefund(GameTestHelper h){
        var test=new Scenario(h);boolean[] denyAdd={true},denyRemove={false};int[] removeAttempts={0};
        test.listen(MobEffectEvent.Applicable.class,event->{if(denyAdd[0]&&event.getEntity()==test.actor&&event.getEffectInstance().getEffect().equals(MobEffects.MOVEMENT_SPEED))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);});
        test.listen(MobEffectEvent.Remove.class,event->{if(denyRemove[0]&&event.getEntity()==test.actor&&event.getEffect().equals(MobEffects.MOVEMENT_SPEED)){
            removeAttempts[0]++;event.setCanceled(true);
        }});
        HunterAbilityRegistry.cast(test.actor,PowerAbilities.byId(ReadyWaterModule.SELF).name());
        h.assertTrue(HunterMana.current(test.actor)==test.mana&&!AbilityCooldowns.isOnCooldown(test.actor,"huntersgates",ReadyWaterModule.SELF)
                        &&!test.actor.hasEffect(MobEffects.MOVEMENT_SPEED)&&test.controllers().isEmpty()&&test.receipts.isEmpty(),
                "Native Applicable veto admits no effect/controller and spends no native mana/cooldown");
        denyAdd[0]=false;var source=test.cast();denyRemove[0]=true;double beforeRelease=HunterMana.current(test.actor);
        h.assertTrue(source.releaseProof()==PowerRuntime.StatusRelease.PENDING&&source.releaseProof()==PowerRuntime.StatusRelease.PENDING
                        &&removeAttempts[0]==1&&test.actor.hasEffect(MobEffects.MOVEMENT_SPEED)&&HunterMana.current(test.actor)==beforeRelease,
                "Removal veto leaves a truthful retired pending contribution; repeated release does not bypass the retry window");
        test.after(2,()->{
            denyRemove[0]=false;
            test.after(12,()->{
                h.assertTrue(!test.actor.hasEffect(MobEffects.MOVEMENT_SPEED)&&source.releaseProof()==PowerRuntime.StatusRelease.NONE,
                        "The same owner settles only after native removal accepts a bounded later retry");
                test.succeed();
            });
        });
    }

    private static final class Scenario implements AutoCloseable {
        final GameTestHelper h;final FamilyTestFixture fixture;final ServerPlayer actor;final double mana;final int cost;
        final EmbeddedPlayerTicks ticks;
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();final NativeCastCommits.Subscription watch;
        final List<Object> listeners=new ArrayList<>();final List<net.minecraft.world.entity.LivingEntity> targets=new ArrayList<>();boolean closed;
        Scenario(GameTestHelper h){
            this.h=h;fixture=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);actor=fixture.player;
            PowerProfiles.assignForTest(actor,PowerFamily.fromId("water").orElseThrow());PowerProfiles.ensureAwakening(actor);
            fixture.state().MP=HunterMana.maximum(actor);CooldownManager.set(actor,"mana_refresh",12000);AbilityCooldowns.clear(actor,"huntersgates",ReadyWaterModule.SELF);
            mana=HunterMana.current(actor);cost=HunterMana.cost(actor,PowerAbilities.byId(ReadyWaterModule.SELF).cost());
            watch=NativeCastCommits.observe(actor,180,receipts::add).orElseThrow();
            ticks=EmbeddedPlayerTicks.start(h,actor);
            h.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo test){}
                public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
        }
        List<ReadyWaterStatus> controllers(){return h.getLevel().getEntitiesOfClass(ReadyWaterStatus.class,actor.getBoundingBox().inflate(12),e->e.ownedBy(actor)&&e.sourceAbility().equals(ReadyWaterModule.SELF));}
        ReadyWaterStatus cast(){return cast(ReadyWaterModule.SELF);}
        ReadyWaterStatus cast(String ability){
            try{double before=HunterMana.current(actor);int expected=HunterMana.cost(actor,PowerAbilities.byId(ability).cost()),count=receipts.size();
                HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ability).name());
                h.assertTrue(receipts.size()==count+1&&receipts.getLast().abilityId().equals(ability)
                                &&receipts.getLast().actorId().equals(actor.getUUID())&&receipts.getLast().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                                &&receipts.getLast().paidAmount()==expected&&HunterMana.current(actor)==before-expected
                                &&AbilityCooldowns.isOnCooldown(actor,"huntersgates",ability),
                        "One actual native use commits its own exact mana/cooldown once: "+ability+" receipts="+receipts.size()+" before="+before+" now="+HunterMana.current(actor)+" expected="+expected);
                var sources=h.getLevel().getEntitiesOfClass(ReadyWaterStatus.class,actor.getBoundingBox().inflate(12),e->e.ownedBy(actor)&&e.sourceAbility().equals(ability));
                var step=PowerCatalog.get().abilities().get(ability).steps().getLast();
                var effect=net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getHolder(net.minecraft.resources.ResourceLocation.parse(step.text("effect",""))).orElseThrow();
                h.assertTrue(sources.size()==1&&sources.getFirst().leaseValid()&&sources.getFirst().patient().hasEffect(effect),
                        "A real admitted paid player EXTENSION uses the declared canonical status path");return sources.getFirst();
            }catch(RuntimeException|Error error){close();throw error;}
        }
        void payment(){payment(1);}
        void payment(int expected){h.assertTrue(receipts.size()==expected&&receipts.stream().map(NativeCastCommits.Receipt::eventId).distinct().count()==expected
                        &&receipts.getFirst().abilityId().equals(ReadyWaterModule.SELF)&&receipts.getFirst().paidAmount()==cost,
                "Cleanup/TTL/native ticks produce no new or repeated payment receipt; native regeneration/stat updates remain owned by native code");}
        <T extends Event> void listen(Class<T> type,Consumer<T> listener){NeoForge.EVENT_BUS.addListener(type,listener);listeners.add(listener);}
        void after(int ticks,Runnable action){h.runAfterDelay(ticks,()->{if(closed||h.testInfo.isDone())return;try{action.run();}catch(RuntimeException|Error error){close();throw error;}});}
        void succeed(){payment();close();h.succeed();}
        @Override public void close(){if(closed)return;closed=true;try{ticks.close();watch.close();for(var listener:List.copyOf(listeners))NeoForge.EVENT_BUS.unregister(listener);PowerCombat.clear(actor);}finally{try{targets.forEach(net.minecraft.world.entity.Entity::discard);}finally{fixture.close();}}}
    }
}
