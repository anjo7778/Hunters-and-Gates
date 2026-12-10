package com.huntersandgates.test;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Exercises the actual transformed SLR registry. No test issuer, replacement executor or fabricated receipt. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeCastCommitGameTests {
    private static TestHunters prepare(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        // Native class assignment does not initialize the independent System level field.
        // Declare the level-one test resource baseline explicitly, without granting System/job ownership.
        fixture.state().Level=1;fixture.state().prevLevel=1;
        PowerProfiles.ensureAwakening(fixture.player);
        h.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(fixture.player)
                        .filter(role->role==com.huntersandgates.classes.HunterRole.FIGHTER).isPresent()
                        &&!fixture.player.hasData(PowerProfiles.FAMILY)&&!NativeHunterAccess.isSystemPlayer(fixture.player)
                        &&NativeHunterAccess.level(fixture.player)==1,
                "Native commit fixtures use an ordinary level-one Fighter without family grants or System eligibility: class="
                        +NativeHunterAccess.hunterClass(fixture.player)+", level="+NativeHunterAccess.level(fixture.player)
                        +", system="+NativeHunterAccess.isSystemPlayer(fixture.player)+", family_attachment="+fixture.player.hasData(PowerProfiles.FAMILY));
        fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
    }
    private static PowerCatalog.Ability strike(){return PowerCatalog.get().abilities().get("super_strength_1");}
    private static net.minecraft.world.entity.LivingEntity enemy(GameTestHelper h){
        var target=FormationGameTests.enemy(h);
        // The replacement native class skill is the authored four-block cone,
        // rather than the retired ranged chain. Exercise its real useful hit.
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(8,2,11));
        target.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);return target;
    }
    private static void cast(TestHunters f,String id){HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_d24cd752a61f")
    public static void aReceiptFollowsRealPaymentAndCooldownWithoutARecentCastCache(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(f.player);
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                cast(f,"super_strength_1");
                h.assertTrue(receipts.size()==1,"Exactly one committed native cast emits one server observation");var receipt=receipts.getFirst();
                h.assertTrue(receipt.ability()==strike()&&receipt.actorId().equals(f.player.getUUID())&&receipt.level()==h.getLevel()
                        &&receipt.castSession().equals(PowerCombat.castSession(f.player))&&receipt.catalogueFingerprint().equals(PowerCatalog.fingerprint())
                        &&receipt.holder().equals(com.huntersandgates.policy.PowerHolder.player(f.player.getUUID()))&&!receipt.borrowed(),"Receipt retains exact canonical source identity");
                h.assertTrue(receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()==HunterMana.cost(f.player,AbilityCost.MEDIUM)
                        &&HunterMana.current(f.player)==before-receipt.paidAmount()&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates","super_strength_1"),"Observation follows one real native spend and committed cooldown");
                cast(f,"super_strength_1");h.assertTrue(receipts.size()==1,"The native cooldown refusal does not repeat the previous receipt");
            }
            var late=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(f.player,80,late::add).orElseThrow()){
                h.assertTrue(late.isEmpty(),"Arming after a cast cannot retrieve historical proof");
                PowerEngine.execute(f.player,PowerCatalog.get().abilities().get("reinforcement_1"));
                h.assertTrue(late.isEmpty(),"Direct engine execution supplies no native payment provenance");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_b39f81df13a4")
    public static void trueNoEffectReturnIsNotAPaidUseAndCannotLeavePendingState(GameTestHelper h){
        try(var f=prepare(h)){
            var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(f.player);
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                h.assertTrue(HunterAbilityRegistry.cast(f.player,strike().name()),"SLR reports true even for the no-target contributed refusal");
                h.assertTrue(receipts.isEmpty()&&HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",strike().id()),"No effect produces neither payment nor commit evidence");
                var target=enemy(h);cast(f,strike().id());h.assertTrue(receipts.size()==1,"A later real useful invocation remains independently observable");target.discard();
            }PowerCombat.clear(f.player);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_d0a5717b2529")
    public static void zeroManaAndUnlearnedRefusalsCannotPublish(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                f.state().MP=0;cast(f,strike().id());
                h.assertTrue(receipts.isEmpty()&&target.getHealth()==target.getMaxHealth(),"An unaffordable native use never executes or emits a receipt");
                f.state().MP=HunterMana.maximum(f.player);NativeHunterAccess.forget(f.player,strike().name());cast(f,strike().id());
                h.assertTrue(receipts.isEmpty()&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates",strike().id()),"A learned-skill refusal cannot mint receipt evidence");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_4005b9931f69")
    public static void failedSpendAfterReentrantResourceChangeRunsNoDeferredWork(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var receipts=new ArrayList<NativeCastCommits.Receipt>();int[] staged={0},ran={0};
            Consumer<LivingIncomingDamageEvent> drain=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){
                var lease=PowerEngine.lease(f.player,strike().id(),strike().steps().getFirst());
                if(NativeCastCommits.afterCommit(f.player,lease,r->ran[0]++))staged[0]++;
                f.state().MP=0;
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,drain);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(drain);}
                h.assertTrue(staged[0]==1&&ran[0]==0&&receipts.isEmpty()&&target.getHealth()<target.getMaxHealth(),"A real useful hit stages work, but failed native payment publishes and executes nothing");
                h.assertTrue(HunterMana.current(f.player)==0&&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",strike().id()),"The native failed-spend/cooldown behavior is preserved exactly");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_8636c6cc8c2c")
    public static void nestedNativeCastsUseExactContextsAndFinallyClearBothScopes(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var receipts=new ArrayList<NativeCastCommits.Receipt>();var deferred=new ArrayList<NativeCastCommits.Receipt>();boolean[] entered={false},staged={false};
            var armedDuringOuter=new ArrayList<NativeCastCommits.Receipt>();NativeCastCommits.Subscription[] late={null};
            Consumer<LivingIncomingDamageEvent> nested=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player&&!entered[0]){
                entered[0]=true;var lease=PowerEngine.lease(f.player,strike().id(),strike().steps().getFirst());
                staged[0]=NativeCastCommits.afterCommit(f.player,lease,deferred::add);
                late[0]=NativeCastCommits.observe(f.player,80,armedDuringOuter::add).orElseThrow();
                cast(f,"reinforcement_1");cast(f,"reinforcement_1");HunterAbilityRegistry.cast(f.player,"HG missing native skill");
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,nested);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(nested);if(late[0]!=null)late[0].close();}
                h.assertTrue(staged[0]&&receipts.size()==2&&receipts.get(0).abilityId().equals("reinforcement_1")&&receipts.get(1).ability()==strike()
                        &&!receipts.get(0).eventId().equals(receipts.get(1).eventId()),"Nested success and outer success retain separate exact contexts; nested refusals produce no stale result");
                h.assertTrue(deferred.size()==1&&deferred.getFirst()==receipts.get(1),"Deferred outer work receives its own committed event, never nested success");
                h.assertTrue(armedDuringOuter.size()==1&&armedDuringOuter.getFirst().abilityId().equals("reinforcement_1"),"Arming inside outer damage may witness the later nested cast but cannot retroactively claim the already executing outer use");
                h.assertTrue(!NativeCastCommits.afterCommit(f.player,PowerEngine.lease(f.player,strike().id(),strike().steps().getFirst()),r->{}),"No deferred work can be staged after native invocation cleanup");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_08726bbaf023")
    public static void executorExceptionAndReentrantSessionRevocationPublishNothing(GameTestHelper h){
        for(boolean exception:new boolean[]{true,false})try(var f=prepare(h)){
            var target=enemy(h);var receipts=new ArrayList<NativeCastCommits.Receipt>();boolean[] entered={false};
            Consumer<LivingIncomingDamageEvent> stop=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){entered[0]=true;
                if(exception)throw new IllegalStateException("Intentional native executor failure fixture");else PowerCombat.clear(f.player);
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,stop);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(stop);}
                h.assertTrue(entered[0]&&receipts.isEmpty(),"An exception or revoked actual cast session publishes no receipt");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_71d1e276c03f")
    public static void subscriptionsAreFiniteAndAnExpiredObserverCannotWitness(GameTestHelper h){
        var f=prepare(h);var target=enemy(h);var subscriptions=new ArrayList<NativeCastCommits.Subscription>();
        try{
            for(int i=0;i<8;i++)subscriptions.add(NativeCastCommits.observe(f.player,20,r->{}).orElseThrow());
            h.assertTrue(NativeCastCommits.observe(f.player,20,r->{}).isEmpty(),"One source cannot allocate an unbounded observer set");
            subscriptions.forEach(NativeCastCommits.Subscription::close);var receipts=new ArrayList<NativeCastCommits.Receipt>();
            var watch=NativeCastCommits.observe(f.player,1,receipts::add).orElseThrow();
            h.runAfterDelay(3,()->{try{cast(f,strike().id());h.assertTrue(receipts.isEmpty(),"An expired pre-armed watch cannot claim a later paid use");h.succeed();}
                finally{watch.close();PowerCombat.clear(f.player);target.discard();f.close();}});
        }catch(RuntimeException|Error failure){subscriptions.forEach(NativeCastCommits.Subscription::close);target.discard();f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_12e128b09a59")
    public static void qualifiedObservationRequiresBothNativeEntryAndCommitBoundary(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);boolean[] late={false},lost={true},entered={false};
            var positive=new ArrayList<NativeCastCommits.Receipt>();var lateReceipts=new ArrayList<NativeCastCommits.Receipt>();var lostReceipts=new ArrayList<NativeCastCommits.Receipt>();
            Consumer<LivingIncomingDamageEvent> change=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){entered[0]=true;late[0]=true;lost[0]=false;}};
            double before=HunterMana.current(f.player);
            try(var validWatch=NativeCastCommits.observe(f.player,80,()->true,positive::add).orElseThrow();
                    var lateWatch=NativeCastCommits.observe(f.player,80,()->late[0],lateReceipts::add).orElseThrow();
                    var lostWatch=NativeCastCommits.observe(f.player,80,()->lost[0],lostReceipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,change);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(change);}
                h.assertTrue(entered[0]&&target.getHealth()<target.getMaxHealth()&&HunterMana.current(f.player)==before-HunterMana.cost(f.player,AbilityCost.MEDIUM)
                        &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",strike().id()),"Qualification changes occur inside a genuine useful paid native source use");
                h.assertTrue(positive.size()==1&&positive.getFirst().ability()==strike(),"A pre-entry qualified watch receives exactly the committed original use");
                h.assertTrue(lateReceipts.isEmpty()&&lostReceipts.isEmpty(),"Becoming qualified during the source effect is too late; losing qualification before commit also denies witnessing");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_e806e5aec80f")
    public static void qualifiedObserversRunBeforeDeferredWorkMovesTheSource(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var origin=f.player.position();var order=new ArrayList<String>();var receipts=new ArrayList<NativeCastCommits.Receipt>();boolean[] staged={false};
            Consumer<LivingIncomingDamageEvent> stage=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){
                staged[0]=NativeCastCommits.afterCommit(f.player,PowerEngine.lease(f.player,strike().id(),strike().steps().getFirst()),receipt->{
                    order.add("deferred");receipts.add(receipt);f.player.setPos(origin.add(4,0,0));
                });
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,()->f.player.position().distanceToSqr(origin)<.01,
                    receipt->{order.add("observer");receipts.add(receipt);}).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,stage);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(stage);}
                h.assertTrue(staged[0]&&order.equals(List.of("observer","deferred"))&&receipts.size()==2&&receipts.get(0)==receipts.get(1)
                        &&f.player.position().distanceToSqr(origin)>15,"The pre-armed guard qualifies the actual commit boundary before deferred movement; both callbacks retain one exact event");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_nativecastcommitgametests_96fb103f69d9")
    public static void losingNativeSpectatorEligibilityWithoutChangingSessionCannotMint(GameTestHelper h){
        try(var f=prepare(h)){
            var target=enemy(h);var session=PowerCombat.castSession(f.player);var receipts=new ArrayList<NativeCastCommits.Receipt>();int[] deferred={0};boolean[] entered={false},stagedBefore={false},stagedAfter={true};double mana=HunterMana.current(f.player);
            Consumer<LivingIncomingDamageEvent> revoke=event->{if(event.getEntity()==target&&event.getSource().getEntity()==f.player){
                entered[0]=true;var lease=PowerEngine.lease(f.player,strike().id(),strike().steps().getFirst());
                stagedBefore[0]=NativeCastCommits.afterCommit(f.player,lease,r->deferred[0]++);
                f.player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                stagedAfter[0]=NativeCastCommits.afterCommit(f.player,lease,r->deferred[0]++);
            }};
            try(var watch=NativeCastCommits.observe(f.player,80,receipts::add).orElseThrow()){
                NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,revoke);
                try{cast(f,strike().id());}finally{NeoForge.EVENT_BUS.unregister(revoke);}
                h.assertTrue(entered[0]&&stagedBefore[0]&&!stagedAfter[0]&&PowerCombat.isCurrentSession(f.player,session)
                        &&NativeHunterAccess.hasLearned(f.player,strike().name()),"A genuine source callback loses native eligibility while retaining its original session and learned skill");
                h.assertTrue(HunterMana.current(f.player)==mana-HunterMana.cost(f.player,AbilityCost.MEDIUM)
                        &&AbilityCooldowns.isOnCooldown(f.player,"huntersgates",strike().id()),"The existing native payment and cooldown commit are preserved despite the eligibility change");
                h.assertTrue(receipts.isEmpty()&&deferred[0]==0,"Losing the nonspectator source entitlement denies receipts and previously staged activation at completion");
            }PowerCombat.clear(f.player);target.discard();
        }h.succeed();
    }
}
