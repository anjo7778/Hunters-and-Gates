package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Exercises the shared owner through the actual paid ordinary Assassin projectile and native potion events. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OwnedStatusReentrancyGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_ownedstatusreentrancygametests_bf54a5fef4f3")
    public static void applicableForeignCarrierCannotKeepOwnedHiddenContributionAfterCancel(GameTestHelper h){
        var test=new StatusCase(h);MobEffectInstance[] owned={null},foreign={null};int[] foreignAt={0};
        test.listen(MobEffectEvent.Applicable.class,event->{
            if(owned[0]!=null||event.getEntity()!=test.target||event.getEffectSource()!=test.actor
                    ||!event.getEffectInstance().getEffect().equals(MobEffects.POISON))return;
            owned[0]=event.getEffectInstance();foreign[0]=new MobEffectInstance(MobEffects.POISON,12,2);foreignAt[0]=test.target.tickCount;
            h.assertTrue(test.target.addEffect(foreign[0],test.target),"A real foreign effect enters during native Applicable before carrier lookup");
            test.after(1,()->{
                var carrier=test.target.getEffect(MobEffects.POISON);var saved=carrier==null?new CompoundTag():(CompoundTag)carrier.save();
                h.assertTrue(carrier==foreign[0]&&saved.contains("hidden_effect",Tag.TAG_COMPOUND)
                                &&saved.getCompound("hidden_effect").getInt("amplifier")==0,
                        "Native merge keeps foreign B as carrier and inserts owned A as hidden state even when update returns false");
                PowerCombat.clear(test.actor);
                var restored=test.target.getEffect(MobEffects.POISON);
                h.assertTrue(restored!=null&&restored.getAmplifier()==2
                                &&Math.abs(restored.getDuration()-(12-(test.target.tickCount-foreignAt[0])))<=1
                                &&!((CompoundTag)restored.save()).contains("hidden_effect",Tag.TAG_COMPOUND),
                        "Source cancellation removes A from its actual B carrier and restores only the aged foreign contribution");
                test.after(18,()->{
                    h.assertTrue(!test.target.hasEffect(MobEffects.POISON),"Owned hidden A cannot resurface when short foreign B expires");
                    test.succeed();
                });
            });
        });
        test.cast();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110,batch="class_job_ownedstatusreentrancygametests_cd5ed2e594cb")
    public static void restorationVetoThenNewForeignCarrierRetainsTheOlderForeignContribution(GameTestHelper h){
        var test=new StatusCase(h);boolean[] started={false},blocked={false};int[] attempts={0},olderAt={0},newerAt={0};
        MobEffectInstance newer=new MobEffectInstance(MobEffects.POISON,40,2);
        test.listen(MobEffectEvent.Applicable.class,event->{
            if(blocked[0]&&event.getEntity()==test.target&&event.getEffectInstance()!=newer
                    &&event.getEffectSource()==test.target&&event.getEffectInstance().getEffect().equals(MobEffects.POISON)){
                attempts[0]++;event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        });
        test.listen(MobEffectEvent.Added.class,event->{
            if(started[0]||event.getEntity()!=test.target||event.getEffectSource()!=test.actor
                    ||!event.getEffectInstance().getEffect().equals(MobEffects.POISON))return;
            started[0]=true;
            test.after(1,()->{
                olderAt[0]=test.target.tickCount;
                test.target.addEffect(new MobEffectInstance(MobEffects.POISON,200,0),test.target);
                blocked[0]=true;PowerCombat.clear(test.actor);
                h.assertTrue(attempts[0]>0&&!test.target.hasEffect(MobEffects.POISON),
                        "Native veto blocks restoration after precise owned removal; the older foreign contribution remains pending");
                newerAt[0]=test.target.tickCount;
                h.assertTrue(test.target.addEffect(newer,test.target),"A genuinely new foreign carrier is admitted while older restoration is vetoed");
                test.after(2,()->{
                    h.assertTrue(test.target.getEffect(MobEffects.POISON)==newer,"Pending restoration never removes or replaces unrelated foreign C");
                    blocked[0]=false;
                    test.after(12,()->{
                        var current=test.target.getEffect(MobEffects.POISON);var saved=current==null?new CompoundTag():(CompoundTag)current.save();
                        h.assertTrue(current==newer&&current.getAmplifier()==2
                                        &&Math.abs(current.getDuration()-(40-(test.target.tickCount-newerAt[0])))<=1
                                        &&saved.contains("hidden_effect",Tag.TAG_COMPOUND)
                                        &&saved.getCompound("hidden_effect").getInt("amplifier")==0
                                        &&Math.abs(saved.getCompound("hidden_effect").getInt("duration")-(200-(test.target.tickCount-olderAt[0])))<=1,
                                "Retry merges the aged older foreign B into C through native add, retaining C identity and both native durations");
                        test.after(35,()->{
                            var older=test.target.getEffect(MobEffects.POISON);
                            h.assertTrue(older!=null&&older.getAmplifier()==0
                                            &&Math.abs(older.getDuration()-(200-(test.target.tickCount-olderAt[0])))<=1,
                                    "The retained older foreign contribution resumes after C expires instead of being silently forgotten");
                            test.succeed();
                        });
                    });
                });
            });
        });
        test.cast();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_ownedstatusreentrancygametests_f1ec37b171dd")
    public static void cancelInsideNativeAddCannotReviveOwnedEffectOrLoseForeignContribution(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);var actor=fixture.player;
        var target=poisonTarget(h);target.setPos(actor.position().add(0,0,3));
        h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,
                net.solocraft.api.hunter.HunterClassRegistry.ASSASSIN),"Source ownership uses the actual ordinary Assassin class");
        fixture.state().Level=1;fixture.state().prevLevel=1;
        h.assertTrue(!fixture.state().Player&&!actor.hasData(PowerProfiles.FAMILY),
                "Actual paid source-status tests need no superhero family, System or job grant");
        PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);CooldownManager.set(actor,"mana_refresh",12000);
        String id="poison_1";AbilityCooldowns.clear(actor,"huntersgates",id);
        double mana=HunterMana.current(actor);int cost=HunterMana.cost(actor,PowerAbilities.byId(id).cost());
        boolean[] canceled={false},closed={false};int[] foreignAt={0};
        Consumer<MobEffectEvent.Added> listener=event->{
            if(canceled[0]||event.getEntity()!=target||!event.getEffectInstance().getEffect().equals(MobEffects.POISON))return;
            canceled[0]=true;PowerCombat.clear(actor);
            // A later native contribution arrives while the original add is still in flight.
            foreignAt[0]=target.tickCount;target.addEffect(new MobEffectInstance(MobEffects.POISON,200,2),target);
        };
        Runnable cleanup=()->{if(!closed[0]){closed[0]=true;NeoForge.EVENT_BUS.unregister(listener);PowerCombat.clear(actor);target.discard();fixture.close();}};
        NeoForge.EVENT_BUS.addListener(MobEffectEvent.Added.class,listener);
        try{
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(id).name());
            h.assertTrue(AbilityCooldowns.isOnCooldown(actor,"huntersgates",id)&&HunterMana.current(actor)==mana-cost,
                    "One actual native Assassin projectile activation pays mana/cooldown before its later native impact");
            h.runAfterDelay(25,()->{
                try{
                    var foreign=target.getEffect(MobEffects.POISON);
                    h.assertTrue(canceled[0]&&foreign!=null&&foreign.getAmplifier()==2
                            &&Math.abs(foreign.getDuration()-(200-(target.tickCount-foreignAt[0])))<=1,
                            "Cancel during native add removes the owned contribution and preserves the later foreign effect with its real age");
                    h.assertTrue(HunterMana.current(actor)==mana-cost&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),
                            "Reentrant cleanup neither refunds nor charges another cast");
                }finally{cleanup.run();}
                h.succeed();
            });
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
    }

    /** The actual Poison technique must hit a native poison-susceptible hostile.
     * Retain the original source/target geometry and1000HP safety reserve. */
    private static LivingEntity poisonTarget(GameTestHelper h){
        var target=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PILLAGER,new net.minecraft.core.BlockPos(8,2,14));
        target.setNoGravity(true);target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        target.setHealth(1000);return target;
    }

    /** One canonical paid source, with real listener cleanup on every native test terminal path. */
    private static final class StatusCase implements AutoCloseable {
        static final String ID="poison_1";
        final GameTestHelper h;final FamilyTestFixture fixture;final ServerPlayer actor;final LivingEntity target;
        final double mana;final int cost;final List<Object> listeners=new ArrayList<>();boolean closed;
        StatusCase(GameTestHelper h){
            this.h=h;fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);actor=fixture.player;
            target=poisonTarget(h);target.setPos(actor.position().add(0,0,3));
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,
                    net.solocraft.api.hunter.HunterClassRegistry.ASSASSIN),"Source ownership uses the actual ordinary Assassin class");
            fixture.state().Level=1;fixture.state().prevLevel=1;
            h.assertTrue(!fixture.state().Player&&!actor.hasData(PowerProfiles.FAMILY),
                    "Actual paid source-status tests need no superhero family, System or job grant");
            PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);CooldownManager.set(actor,"mana_refresh",12000);
            AbilityCooldowns.clear(actor,"huntersgates",ID);mana=HunterMana.current(actor);cost=HunterMana.cost(actor,PowerAbilities.byId(ID).cost());
            h.testInfo.addListener(new GameTestListener(){
                @Override public void testStructureLoaded(GameTestInfo test) {}
                @Override public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
        }
        <T extends Event> void listen(Class<T> type,Consumer<T> listener){NeoForge.EVENT_BUS.addListener(type,listener);listeners.add(listener);}
        void cast(){try{HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ID).name());payment();}catch(RuntimeException|Error error){close();throw error;}}
        void payment(){h.assertTrue(HunterMana.current(actor)==mana-cost&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",ID),
                "The existing real native cast pays its original mana and cooldown once, without cleanup refunds or replay charges");}
        void after(int ticks,Runnable action){h.runAfterDelay(ticks,()->{if(closed||h.testInfo.isDone())return;try{action.run();}catch(RuntimeException|Error error){close();throw error;}});}
        void succeed(){payment();close();h.succeed();}
        @Override public void close(){
            if(closed)return;closed=true;
            try{for(var listener:List.copyOf(listeners))NeoForge.EVENT_BUS.unregister(listener);PowerCombat.clear(actor);}
            finally{try{target.discard();}finally{fixture.close();}}
        }
    }
}
