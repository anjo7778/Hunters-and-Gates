package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** Actual adopted-world utility components from explicitly supplied historical
 * Jobs. Native learning, original casts, positive payments and effect owners
 * are exercised. No later Authority, live restraint, source lease or resource
 * receipt is seeded; these cases are not an earned campaign playthrough. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeRangedUtilityGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1400,batch="alpha2_finite_paid_eye")
    public static void originalPaidEyeHasFiveFiniteVisibleObservationWindows(GameTestHelper helper){new EyeRun(helper,false).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1200,batch="alpha2_eye_original_dismissal")
    public static void freeManaSenseAndEyeDismissalPreserveOriginalNativePayment(GameTestHelper helper){new EyeRun(helper,true).start();}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="alpha2_unearned_optional_utility")
    public static void copiedUtilityNamesAndUnfundedBodyCannotCreateAnEffect(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            fixture.observeNativePresences();var owner=fixture.player;owner.setGameMode(GameType.SURVIVAL);
            double mana=HunterMana.current(owner);var session=PowerCombat.castSession(owner);
            for(var mode:RangedUtilityRules.Mode.values()){
                var original=PowerCatalog.get().abilities().get(mode.root);NativeHunterAccess.learn(owner,original.name());
                var copy=new PowerCatalog.Ability(original.id(),original.family(),original.name(),original.summary(),original.detail(),original.color(),
                        original.cost(),original.cooldown(),original.tier(),original.steps(),original.requiredMastery());
                HunterAbilityRegistry.cast(owner,original.name());
                helper.assertTrue(!RangedJobTrial.completedNativeJob(owner)&&!RangedUtilityPlanning.available(owner,original)
                                &&!RangedLearningEligibility.automaticLearningAllowed(owner,original)&&!PowerEvolution.canUse(owner,original)
                                &&RangedNativeAdmission.prepare(owner,original).prepared().isEmpty()&&!PowerEngine.execute(owner,copy)
                                &&AbilityCooldowns.remainingTicks(owner,"huntersgates",mode.root)==0,
                        "Copied learned names and extension shape cannot grant the missing native Job or utility payment");
            }
            boolean[] invoked={false};
            helper.assertTrue(!NativeCastCommits.afterCommit(owner,null,receipt->invoked[0]=true),
                    "The utility-specific pending path cannot register a generic callback outside an actual native frame");
            var body=new RangedUtilityController(RangedUtilityRegistration.TYPE.get(),helper.getLevel());body.setPos(owner.position());
            helper.assertTrue(helper.getLevel().addFreshEntity(body),"An original unbound negative-fixture body joins");body.tick();
            helper.assertTrue(body.isRemoved()&&!body.fundedActive()&&!invoked[0]&&RangedUtilityController.eye(owner).isEmpty()
                            &&PowerOperations.observeResistedRelease(owner).isEmpty()&&HunterMana.current(owner)==mana
                            &&PowerCombat.isCurrentSession(owner,session),
                    "An unpaid body cannot observe, release control, debit mana, publish callbacks or retire a native session");
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1600,batch=PvpBatchFixture.ENABLED_BATCH)
    public static void paidBreakFreeReleasesOnlyItsOriginalResistedControl(GameTestHelper helper){
        // The opponent's separate native claim must close before the historical
        // holder compares its original whole-claim snapshot, including timeout.
        ReleaseRun[] owned={null};helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){if(owned[0]!=null)owned[0].close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){if(owned[0]!=null)owned[0].close();}
            public void testAddedForRerun(GameTestInfo before,GameTestInfo after,GameTestRunner runner){if(owned[0]!=null)owned[0].close();}
        });owned[0]=new ReleaseRun(helper);owned[0].start();
    }

    private static PowerCatalog.Ability original(String root){return PowerCatalog.get().abilities().get(root);}
    private static boolean learned(ServerPlayer owner,String root){return HunterSkills.hasLearned(owner,original(root).name());}
    private static void choose(GameTestHelper h,ServerPlayer owner,RangedPreferences.Utility utility){
        var old=RangedPreferencesStore.read(owner).preferences().orElseThrow();
        var requested=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,.05,
                RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),old.bones(),old.gravity(),utility,old.authority(),
                RangedPreferences.Spending.BALANCED,0,false);
        h.assertTrue(RangedPreferencesStore.update(owner,old.revision(),requested).status()==RangedPreferencesStore.Status.SAVED,
                "Only ordinary persisted utility, attack, reserve and defense choices change");
    }
    private static NativeCastCommits.Receipt paid(GameTestHelper h,ServerPlayer owner,String root,Runnable input,Consumer<NativeCastCommits.Receipt> atCommit){
        var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(owner);Throwable[] failure={null};
        try(var watch=NativeCastCommits.observe(owner,1,r->{receipts.add(r);if(atCommit!=null)try{atCommit.accept(r);}catch(Throwable problem){failure[0]=problem;}}).orElseThrow()){
            input.run();
        }
        h.assertTrue(failure[0]==null,"Original commit observation must not fail: "+failure[0]);
        double after=HunterMana.current(owner);int clock=AbilityCooldowns.remainingTicks(owner,"huntersgates",root);
        String observation=" root="+root+" receipts="+receipts.size()+" mana_before="+before+" mana_after="+after+" native_clock="+clock;
        h.assertTrue(receipts.size()==1,"Exactly one original native receipt is mandatory;"+observation);
        var receipt=receipts.getFirst();
        h.assertTrue(receipt.ability()==original(root)&&receipt.paidAmount()>0&&receipt.actorId().equals(owner.getUUID())
                        &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipt.borrowed(),
                "Original canonical owner and positive native bank payment are mandatory;"+observation
                        +" paid="+receipt.paidAmount()+" receipt_root="+receipt.abilityId()+" payment="+receipt.paymentKind()+" borrowed="+receipt.borrowed());
        h.assertTrue(before-after==receipt.paidAmount(),"Original native bank debit must match its receipt exactly;"+observation+" paid="+receipt.paidAmount());
        h.assertTrue(clock>0,"The same original cast must own a positive canonical native clock;"+observation);
        return receipt;
    }
    private static void aim(ServerPlayer owner,Vec3 point){
        var direction=point.subtract(owner.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
        owner.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,owner.onGround()));
    }
    private static Vec3 preparePad(GameTestHelper h,ServerPlayer owner){
        // Explicit disposable component site, entirely before either utility
        // or enemy cast. Keep the Eye's real 16-block query inside native world
        // bounds instead of asking the original near-minY template to bypass them.
        var level=owner.serverLevel();
        var origin=owner.blockPosition();
        // Digging a buried pad released 32 gravity blocks into the Eye query.
        // Build in clear air above every native column without clearing terrain.
        int feet=origin.getY()+24;
        for(int x=-17;x<=17;x++)for(int z=-17;z<=18;z++){
            int surface=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                    origin.getX()+x,origin.getZ()+z);
            feet=Math.max(feet,surface+19);
        }
        h.assertTrue(feet+18<level.getMaxBuildHeight(),"Original vertical clearance");
        var anchor=new BlockPos(origin.getX(),feet,origin.getZ());
        for(int x=-17;x<=17;x++)for(int z=-17;z<=18;z++){
            level.setBlock(anchor.offset(x,-1,z),Blocks.STONE.defaultBlockState(),3);
            for(int y=0;y<=5;y++)h.assertTrue(level.isEmptyBlock(anchor.offset(x,y,z)),"Clear original observation pad");
        }
        var site=new Vec3(anchor.getX()+.5,anchor.getY(),anchor.getZ()+.5);
        h.assertTrue(site.y-16>=level.getMinBuildHeight()&&site.y+18<level.getMaxBuildHeight(),"Declared Eye site respects original native bounds");
        owner.teleportTo(level,site.x,site.y,site.z,0,0);return site;
    }
    private static void finished(GameTestHelper h,NativeLastJudgmentFixtures f,String component,Map<String,Object> details){
        h.assertTrue(PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).isEmpty()
                        &&PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).isEmpty(),
                "Optional utility components never create later earned Authority or trial history");
        var report=new LinkedHashMap<String,Object>();report.put("component",component);report.put("declared_start",f.startingRecord());report.putAll(details);
        System.out.println("HG_RANGED_UTILITY_NATIVE "+new com.google.gson.Gson().toJson(report));
    }
    private abstract static class Run implements AutoCloseable {
        final GameTestHelper h;final NativeLastJudgmentFixtures f;boolean closed;int phase;Vec3 site;
        Run(GameTestHelper h,NativeLastJudgmentFixtures.Start start){this.h=h;f=NativeLastJudgmentFixtures.open(h,start);}
        void start(){h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
            public void testAddedForRerun(GameTestInfo before,GameTestInfo after,GameTestRunner runner){close();}
        });h.onEachTick(()->{if(!closed){beforeAcknowledgement();f.tick();tick();}});}
        void beforeAcknowledgement(){}
        abstract void tick();
        @Override public abstract void close();
        void success(){close();h.succeed();}
        void live(){var p=f.player;h.assertTrue(p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics,
                "The same original vulnerable Survival body stays live, without combat health or resource replacement");}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=1200,batch="alpha21_gaster_cancellation")
    public static void retiredGasterReportsNoPaymentAndDoesNotRetry(GameTestHelper helper){
        new CancelledGaster(helper).start();
    }

    private static final class CancelledGaster extends Run {
        Ravager target;
        int deniedTick,joins,notices;
        static final String NOTICE="Gaster canceled before payment. Check your aim and try again.";
        @Override void beforeAcknowledgement(){
            // Count once per queue drain, including the next normal server flush.
            if(phase==3||phase==4){
                notices+=f.pendingOverlayCount(NOTICE);
                h.assertTrue(notices<=1,"Canceled input sent duplicate private overlays");
            }
        }
        double priorMana;
        float priorHealth;
        CancelledGaster(GameTestHelper h){super(h,NativeLastJudgmentFixtures.Start.PILOT40);}
        @Override void tick(){
            live();
            var p=f.player;
            if(phase==0){
                if(!f.ready()||!learned(p,"gaster_blaster"))return;
                f.automaticDodge(false);
                site=preparePad(h,p);phase=1;return;
            }
            if(phase==1){
                if(!f.ready()||p.isChangingDimension())return;
                target=EntityType.RAVAGER.create(p.serverLevel());
                h.assertTrue(target!=null,"Ordinary original hostile");
                target.setPos(site.add(0,0,8));
                h.assertTrue(p.serverLevel().addFreshEntity(target)&&!target.isNoAi(),"Live opponent");
                aim(p,target.getEyePosition());phase=2;return;
            }
            if(!f.ready()||target.tickCount==0)return;
            if(phase==2){
                h.assertTrue(f.pendingOverlayCount(NOTICE)==0,"No prior refusal on the original connection");
                priorHealth=target.getHealth();priorMana=HunterMana.current(p);
                var receipts=new ArrayList<NativeCastCommits.Receipt>();
                Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> cancel=event->{
                    if(event.getEntity() instanceof RangedGasterController source&&source.ownedBy(p)){
                        joins++;event.setCanceled(true);
                    }
                };
                var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                TestHunters.NativeCastFeedback response;
                bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,cancel);
                try(var watch=NativeCastCommits.observe(p,1,receipts::add).orElseThrow()){
                    response=f.observeOriginalCastFeedback(()->HunterAbilityRegistry.cast(p,original("gaster_blaster").name()));
                }finally{bus.unregister(cancel);}
                h.assertTrue(joins==1&&receipts.isEmpty()&&!response.truncated()
                        &&response.messages().stream().filter(x->x.equals("overlay: "+NOTICE)).count()==f.pendingOverlayCount(NOTICE),
                        "Exact original synchronous snapshot and no replan, joins="+joins+" receipts="+receipts.size()+" response="+response);
                System.out.println("HG_CANCEL_INPUT "+response+" mana="+priorMana+" after="+HunterMana.current(p));
                deniedTick=p.server.getTickCount();phase=3;
            }
            if(phase==3){
                h.assertTrue(target.getHealth()==priorHealth&&HunterMana.current(p)>=priorMana
                        &&(deniedTick!=p.server.getTickCount()||HunterMana.current(p)==priorMana)
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")==0
                        &&PowerCombat.activeConstructs(p)==0,"No charge, stray cast, damage, cooldown or capacity leak");
                if(p.server.getTickCount()-deniedTick<3)return;
                h.assertTrue(notices==1,"Exactly one private notice on the initial connection after native flush, got "+notices);
                var receipt=paid(h,p,"gaster_blaster",()->HunterAbilityRegistry.cast(p,original("gaster_blaster").name()),null);
                h.assertTrue(receipt.paidAmount()>0,"A separate later input pays normally");
                phase=4;return;
            }
            if(target.getHealth()<priorHealth){
                h.assertTrue(target.getLastHurtByMob()==p,"Only the later paid input hit the original body");
                finished(h,f,"gaster_cancel_feedback",Map.of("canceled_joins",joins,"notices",notices,"loss",priorHealth-target.getHealth()));
                success();
            }
        }
        @Override public void close(){
            if(closed)return;
            closed=true;
            try{if(target!=null)target.discard();}finally{f.close();}
        }
    }

    private static final class EyeRun extends Run {
        final boolean dismiss;final List<Ravager> targets=new ArrayList<>();
        RangedUtilityController eye;RangedGasterController attack;FamilyDamageObservations.Subscription damage;
        NativeCastCommits.Receipt receipt;int castTick,hits,maxSamples;boolean usefulObservation;long gesture;
        EyeRun(GameTestHelper h,boolean dismiss){super(h,NativeLastJudgmentFixtures.Start.PILOT40);this.dismiss=dismiss;}
        void input(){RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.UTILITY,MonarchInputArbiter.Kind.TAP,++gesture));}
        @Override void tick(){
            live();var p=f.player;
            if(phase==0){if(!f.ready()||!learned(p,RangedUtilityRules.EYE)||!learned(p,"gaster_blaster"))return;
                f.automaticDodge(false);choose(h,p,RangedPreferences.Utility.EYE);site=preparePad(h,p);phase=1;return;}
            if(phase==1){if(!f.ready()||p.isChangingDimension())return;
                if(!dismiss)prepareTargets();else aim(p,p.getEyePosition().add(0,0,1));phase=2;return;
            }
            if(phase==2){if(!f.ready()||targets.stream().anyMatch(body->p.serverLevel().getEntity(body.getUUID())!=body||body.tickCount==0))return;
                if(!dismiss)verifyTargetVisibility();
                castTick=p.server.getTickCount();receipt=paid(h,p,RangedUtilityRules.EYE,this::input,null);
                var seen=RangedUtilityController.eye(p).orElseThrow();eye=(RangedUtilityController)p.serverLevel().getEntity(seen.source());
                h.assertTrue(eye!=null&&eye.fundedActive()&&seen.active()&&seen.manaPaid()==receipt.paidAmount()&&seen.samples()==1,
                        "The actual finite paid original Eye starts exactly one observation window after native payment");
                if(!dismiss){
                    boolean originalVisibility=seen.visibleTargets()==1&&seen.observedKarma()==0&&seen.observedImpact().equals("unobserved");
                    if(!originalVisibility)describeEyeRefusal(seen);
                    h.assertTrue(originalVisibility,
                            "Only the actual visible front hostile is observed; wall and invisible bodies do not expose identity or invented resistance: "+seen);
                    var target=targets.getFirst();damage=FamilyDamageObservations.open(p,()->!closed&&RangedJobTrial.completedNativeJob(p),body->body==target,outcome->{
                        if(outcome.current()&&outcome.abilityId().equals("gaster_blaster")&&outcome.entryManaPaid()>0&&outcome.actualHealthAndAbsorptionLost()>0)hits++;
                    }).orElseThrow();
                    paid(h,p,"gaster_blaster",this::castOriginalEmpiricalGaster,null);
                    var bodies=p.serverLevel().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(64),body->body.ownedBy(p));
                    h.assertTrue(bodies.size()==1,"One actual paid Gaster source supplies the empirical observation");attack=bodies.getFirst();
                }
                phase=3;return;
            }
            var seen=eye.observation();maxSamples=Math.max(maxSamples,seen.samples());
            h.assertTrue(seen.samples()<=5&&seen.manaPaid()==receipt.paidAmount(),"Finite sampling cannot add another payment or exceed its prepaid work");
            if(dismiss){
                double before=HunterMana.current(p);int clock=AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.EYE);
                choose(h,p,RangedPreferences.Utility.MANA_SENSE);var free=new ArrayList<NativeCastCommits.Receipt>();
                try(var observer=NativeCastCommits.observe(p,1,free::add).orElseThrow()){input();}
                h.assertTrue(free.isEmpty()&&HunterMana.current(p)==before&&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.EYE)==clock
                                &&RangedUtilityController.eye(p).filter(s->s.source().equals(eye.getUUID())&&s.active()).isPresent(),
                        "Baseline Mana Sense remains free and neither replaces nor repays the existing Eye");
                choose(h,p,RangedPreferences.Utility.EYE);
                var funded=RangedThreatObservation.capture(p);
                h.assertTrue(funded.snapshot().filter(view->view.current(p)).isPresent(),
                        "The original paid Eye can supply a current warning snapshot before dismissal: "+funded.denial());
                input();
                h.assertTrue(!funded.snapshot().orElseThrow().current(p),
                        "Dismissal retires the original paid warning snapshot within the same tick");
                h.assertTrue(eye.isRemoved()&&RangedUtilityController.eye(p).isEmpty()&&HunterMana.current(p)==before
                                &&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.EYE)==clock,
                        "The original utility toggle dismisses only its source, without refund or native clock reset");
                finished(h,f,"paid_eye_native_dismissal",Map.of("entry_mana",receipt.paidAmount(),"remaining_clock",clock,"final_observation",eye.observation()));success();return;
            }
            if(seen.observedKarma()>0&&!seen.observedImpact().equals("unobserved"))usefulObservation=true;
            int elapsed=p.server.getTickCount()-castTick;if(elapsed<100){h.assertTrue(!eye.isRemoved(),"Original prepaid Eye remains available throughout its exact native interval");return;}
            if(!eye.isRemoved())return;
            h.assertTrue(hits==1&&usefulObservation&&maxSamples==5&&RangedUtilityController.eye(p).isEmpty()
                            &&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.EYE)>0,
                    "Five bounded windows observe a real paid impact/Karma and expire while the original native clock still runs");
            finished(h,f,"paid_eye_finite_visible_observation",Map.of("entry_mana",receipt.paidAmount(),"actual_paid_hits",hits,
                    "native_elapsed",elapsed,"observed_useful_impact",usefulObservation,"final_observation",eye.observation()));success();
        }
        void castOriginalEmpiricalGaster(){
            var p=f.player;
            double before=HunterMana.current(p);var beforeNativeClock=TestHunters.observeNativeAbilityClock(p,"gaster_blaster");
            int beforeClock=beforeNativeClock.remainingTicks();
            var feedback=f.observeOriginalCastFeedback(()->HunterAbilityRegistry.cast(p,original("gaster_blaster").name()));
            double after=HunterMana.current(p);var afterNativeClock=TestHunters.observeNativeAbilityClock(p,"gaster_blaster");
            int afterClock=afterNativeClock.remainingTicks();
            var row=new LinkedHashMap<String,Object>();row.put("scope","single_original_native_input");
            row.put("root","gaster_blaster");row.put("owner",p.getStringUUID());row.put("native_tick",p.server.getTickCount());
            row.put("native_returned",feedback.nativeReturned());row.put("original_native_feedback",feedback.messages());
            row.put("feedback_truncated",feedback.truncated());row.put("position",p.position().toString());
            row.put("bounded_outbound_before",feedback.beforePackets());row.put("bounded_outbound_after",feedback.afterPackets());
            row.put("mana_before",before);row.put("mana_after",after);row.put("clock_before",beforeClock);row.put("clock_after",afterClock);
            row.put("clock_deadline_key",beforeNativeClock.deadlineKey());
            row.put("clock_deadline_before",beforeNativeClock.deadline());row.put("clock_deadline_after",afterNativeClock.deadline());
            row.put("clock_world_tick_before",beforeNativeClock.gameTime());row.put("clock_world_tick_after",afterNativeClock.gameTime());
            row.put("look",p.getLookAngle().toString());
            // The pinned registry also returns true for recognized but refused
            // inputs. Its boolean is not evidence of a paid native outcome.
            if(!feedback.nativeReturned()||!(after<before&&afterClock>0)){
                // Read the exact native Gaster query box after its original
                // refusal. This does not call another planner, target predicate,
                // LOS trace or work-budget owner, and never loads a chunk.
                int[] roots={0};var kinds=new LinkedHashMap<String,Integer>();var originals=new ArrayList<String>();
                p.serverLevel().getEntities().get(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Entity.class),
                        p.getBoundingBox().inflate(128),body->{
                            roots[0]++;
                            if(roots[0]<=128){
                                String kind=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString();
                                kinds.merge(kind,1,Integer::sum);
                                if(targets.contains(body))originals.add(body.getStringUUID());
                            }
                            return roots[0]>=129?net.minecraft.util.AbortableIterationConsumer.Continuation.ABORT
                                    :net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                        });
                row.put("scene_phase","after_original_unpaid_or_refused_input");row.put("root_probe_limit",129);row.put("root_probe_count",roots[0]);
                row.put("root_probe_complete",roots[0]<129);row.put("first_128_root_types",kinds);
                row.put("original_targets_in_first_128",originals);
                row.put("original_targets",targets.stream().map(body->Map.of("id",body.getStringUUID(),"position",body.position().toString(),
                        "alive",body.isAlive(),"removed",body.isRemoved(),"invisible",body.isInvisible())).toList());
            }
            System.out.println("HG_RANGED_EYE_GASTER_INPUT "+new com.google.gson.Gson().toJson(row));
        }
        void prepareTargets(){
            var p=f.player;var level=p.serverLevel();var center=BlockPos.containing(site);
            for(int x=-6;x<=-1;x++)for(int y=0;y<=4;y++)level.setBlock(center.offset(x,y,4),Blocks.STONE.defaultBlockState(),3);
            for(var offset:List.of(new Vec3(0,0,8),new Vec3(-4,0,8),new Vec3(6,0,8))){
                var mob=EntityType.RAVAGER.create(level);h.assertTrue(mob!=null,"An ordinary physical hostile is available");
                mob.setPos(site.add(offset));mob.setPersistenceRequired();
                if(targets.size()==2)mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,200));
                h.assertTrue(level.addFreshEntity(mob)&&!mob.isNoAi()&&!mob.isNoGravity()&&!mob.noPhysics&&!mob.isInvulnerable(),
                        "All visibility-fixture bodies retain native health, AI, collision and vulnerability");targets.add(mob);
            }
            aim(p,targets.getFirst().getEyePosition());
        }
        void verifyTargetVisibility(){
            // Native addEffect marks effects dirty; the first ordinary living
            // tick publishes invisibility. Observe that lifecycle after the
            // same original bodies join instead of setting the flag ourselves.
            var p=f.player;
            h.assertTrue(PowerCombat.hasLoadedLineOfSight(p,targets.getFirst()),
                    "The original front hostile must have native loaded line of sight: owner="+p.getEyePosition()+" target="+targets.getFirst().getEyePosition());
            h.assertTrue(!PowerCombat.hasLoadedLineOfSight(p,targets.get(1)),
                    "The original wall must occlude its hostile: owner="+p.getEyePosition()+" target="+targets.get(1).getEyePosition());
            h.assertTrue(targets.get(2).isInvisible(),
                    "The original concealed hostile must expose its native invisible state; effect="+targets.get(2).getEffect(MobEffects.INVISIBILITY)
                            +" added="+targets.get(2).isAddedToLevel()+" tick="+targets.get(2).tickCount);
        }
        void describeEyeRefusal(RangedUtilityController.Observation seen){
            // Bounded observation only after the original acceptance predicate
            // has failed. Inspect at most33 actual roots to distinguish the
            // production32-root query limit from visibility or fixture state.
            // No query budget, body, flag, mana or target authority is changed.
            var p=f.player;var rows=new ArrayList<Map<String,Object>>();
            p.serverLevel().getEntities().get(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.Entity.class),
                    p.getBoundingBox().inflate(RangedUtilityRules.EYE_RANGE),body->{
                        var row=new LinkedHashMap<String,Object>();row.put("id",body.getUUID().toString());
                        row.put("type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
                        row.put("position",body.position().toString());row.put("original_fixture_body",targets.contains(body));
                        row.put("original_actor",body==p);row.put("invisible",body.isInvisible());
                        row.put("alive",body.isAlive());row.put("removed",body.isRemoved());row.put("native_tick",body.tickCount);
                        if(body instanceof net.minecraft.world.entity.LivingEntity living){
                            row.put("native_valid_target",NativeHunterAccess.isValidTarget(p,living));
                            row.put("loaded_line_of_sight",PowerCombat.hasLoadedLineOfSight(p,living));
                            row.put("view_dot",living.getEyePosition().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()));
                        }
                        rows.add(row);return rows.size()>=33?net.minecraft.util.AbortableIterationConsumer.Continuation.ABORT
                                :net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                    });
            System.out.println("HG_RANGED_EYE_REFUSAL "+new com.google.gson.Gson().toJson(Map.of("observation",seen,
                    "owner_position",p.position().toString(),"owner_look",p.getLookAngle().toString(),"bounded_original_entities",rows)));
        }
        @Override public void close(){if(closed)return;closed=true;try{if(damage!=null)damage.close();if(attack!=null&&!attack.isRemoved())attack.discard();
            if(eye!=null&&!eye.isRemoved())eye.discard();for(var mob:targets)mob.discard();}finally{f.close();}}
    }
    private static final class ReleaseRun extends Run {
        final TestHunters caster;PvpBatchFixture.Registration batch;
        RangedUtilityController changedSource,releasedSource;PowerOperations.ResistedRelease stale;
        NativeCastCommits.Receipt changedReceipt,releaseReceipt,replacementReceipt;
        int changedAt;long gesture;boolean replacementRetained;
        ReleaseRun(GameTestHelper h){super(h,NativeLastJudgmentFixtures.Start.ENDGAME_COMPONENT);caster=TestHunters.opposing(h);
            try{
                caster.observeNativePresences();var state=caster.state();state.Player=true;state.Level=state.prevLevel=100;
                state.Strength=state.Vitality=state.Intelligence=state.perception=state.Speed=state.Durability=100;
                state.SkillPoints=300;
                // This declared starting bank uses the matching native capacity.
                // Native recovery clamps MP to capability.Mana, so leaving the
                // latter at its uninitialized zero erases the supplied start.
                state.Mana=HunterMana.maximum(caster.player);
                h.assertTrue(state.Mana==11_000,"Declared level100/intelligence100 opponent must retain its original native 11000 capacity");
                state.MP=11_000;state.syncPlayerVariables(caster.player);
                caster.qualifyJobIdentity(h,"shadow");
                h.assertTrue(state.Mana==11_000&&HunterMana.maximum(caster.player)==11_000&&HunterMana.current(caster.player)==11_000,
                        "The original guarded Shadow selection preserves the declared native capacity and untouched starting bank before play");
            }catch(RuntimeException|Error failed){caster.close();f.close();throw failed;}
        }
        @Override void start(){batch=PvpBatchFixture.observe(h,true,this::close);super.start();}
        void input(){RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.UTILITY,MonarchInputArbiter.Kind.TAP,++gesture));}
        NativeCastCommits.Receipt castRoot(String root){
            aim(caster.player,f.player.getEyePosition());
            System.out.println("HG_RANGED_UTILITY_ROOT_INPUT "+new com.google.gson.Gson().toJson(Map.of(
                    "root",root,"owner",caster.player.getUUID().toString(),"target",f.player.getUUID().toString(),
                    "owner_position",caster.player.position().toString(),"target_position",f.player.position().toString(),
                    "look",caster.player.getLookAngle().toString(),"valid_target",NativeHunterAccess.isValidTarget(caster.player,f.player),
                    "loaded_line_of_sight",PowerCombat.hasLoadedLineOfSight(caster.player,f.player),
                    "aimed_original",PowerTargets.aimed(caster.player,original(root).steps().getFirst().number("range",14))==f.player,
                    "native_admission",Map.of("mana",HunterMana.current(caster.player),"free",HunterMana.isFree(caster.player),
                            "cost",HunterMana.cost(caster.player,HunterAbilityRegistry.byName(original(root).name()).orElseThrow().cost()),
                            "can_use",PowerCombat.canUseAbility(caster.player,root),
                            "action_lock",Objects.toString(com.huntersandgates.integration.NativeActionCastGate.reason(caster.player),"none")))));
            return paid(h,caster.player,root,()->HunterAbilityRegistry.cast(caster.player,original(root).name()),null);
        }
        RangedUtilityController currentBody(){var bodies=f.player.serverLevel().getEntitiesOfClass(RangedUtilityController.class,f.player.getBoundingBox().inflate(4),body->body.ownedBy(f.player)&&!body.isRemoved());
            h.assertTrue(bodies.size()==1,"Exactly one paid utility body owns this finite release");return bodies.getFirst();}
        @Override void tick(){
            live();var p=f.player;caster.acknowledgeNativeKeepAlives();caster.acknowledgeNativeTeleports();HunterClassAccess.ensurePlayer(caster.player);
            h.assertTrue(caster.player.isAlive()&&!caster.player.isCreative()&&!caster.player.isSpectator(),"Original opposing native caster remains ordinary Survival");
            if(phase==0){if(!f.ready()||!learned(p,RangedUtilityRules.BREAK_FREE)||!learned(caster.player,"darkness_1")||!learned(caster.player,"necromancy_2"))return;
                f.automaticDodge(false);choose(h,p,RangedPreferences.Utility.RESISTANCE);site=preparePad(h,p);
                caster.player.teleportTo(p.serverLevel(),site.x,site.y,site.z+3,180,0);phase=1;return;}
            if(phase==1){if(!f.ready()||p.isChangingDimension()||caster.player.isChangingDimension())return;
                double before=HunterMana.current(p);var refused=new ArrayList<NativeCastCommits.Receipt>();
                try(var watch=NativeCastCommits.observe(p,1,refused::add).orElseThrow()){HunterAbilityRegistry.cast(p,original(RangedUtilityRules.BREAK_FREE).name());}
                h.assertTrue(refused.isEmpty()&&PowerOperations.observeResistedRelease(p).isEmpty()&&HunterMana.current(p)==before
                                &&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.BREAK_FREE)==0,
                        "An ordinary paid release with no original restraint is rejected before debit or cooldown");
                castRoot("darkness_1");stale=PowerOperations.observeResistedRelease(p).orElseThrow();
                h.assertTrue(stale.current(p)&&stale.resistedBy(NativeHunterAccess.intelligence(p))&&!stale.release(null)&&PowerOperations.controlled(p,"root"),
                        "Only an actual original supported native root is observed; possession of its readout cannot release it");
                changedAt=p.server.getTickCount();changedReceipt=paid(h,p,RangedUtilityRules.BREAK_FREE,this::input,receipt->{
                    replacementReceipt=castRoot("necromancy_2");replacementRetained=PowerOperations.controlled(p,"root")&&!stale.current(p);
                });changedSource=currentBody();
                h.assertTrue(replacementReceipt!=null&&replacementReceipt.paidAmount()>0&&replacementRetained&&!changedSource.observation().released()
                                &&PowerOperations.controlled(p,"root")&&!stale.current(p),
                        "A different actual paid root installed at native commit survives; the already debited release cannot cleanse the replacement");
                phase=2;return;
            }
            if(phase==2){
                h.assertTrue(!stale.current(p)&&!stale.release(null),"A stale exact-control token never regains release permission on another native tick");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.BREAK_FREE)>0
                        ||AbilityCooldowns.remainingTicks(caster.player,"huntersgates","darkness_1")>0)return;
                h.assertTrue(p.server.getTickCount()-changedAt>=RangedUtilityRules.Mode.BREAK_FREE.cooldown&&changedSource.isRemoved()
                                &&!PowerOperations.controlled(p,"root"),
                        "The original positive clock and replaced root expire naturally; no cleanup resets either native owner");
                castRoot("darkness_1");var exact=PowerOperations.observeResistedRelease(p).orElseThrow();
                var weakness=p.getEffect(MobEffects.WEAKNESS);h.assertTrue(weakness!=null&&exact.current(p),"The incoming original cast also owns its separate native Weakness effect");
                releaseReceipt=paid(h,p,RangedUtilityRules.BREAK_FREE,this::input,null);releasedSource=currentBody();
                h.assertTrue(releasedSource.observation().released()&&!PowerOperations.controlled(p,"root")&&!exact.current(p)
                                &&p.getEffect(MobEffects.WEAKNESS)==weakness&&weakness.getDuration()>0,
                        "The actual resisted paid release restores only its exact control, preserving the separate native status and source");
                h.assertTrue(!stale.release(null)&&!exact.release(null),"Consumed or stale observations never become generic release authority");
                phase=3;return;
            }
            if(!releasedSource.isRemoved())return;
            h.assertTrue(AbilityCooldowns.remainingTicks(p,"huntersgates",RangedUtilityRules.BREAK_FREE)>0&&!PowerOperations.controlled(p,"root"),
                    "One-shot source cleanup preserves the original paid clock and does not recreate incoming control");
            finished(h,f,"exact_paid_resisted_release",Map.of("first_debit",changedReceipt.paidAmount(),"replacement_debit",replacementReceipt.paidAmount(),
                    "replacement_survived",replacementRetained,"second_debit",releaseReceipt.paidAmount(),"changed_source",changedSource.observation(),
                    "released_source",releasedSource.observation(),"opponent_setup","synthetic native Shadow selector prerequisites; level100/base_stats100/300 unspent/11000 native capacity and initial MP"));success();
        }
        @Override public void close(){if(closed)return;closed=true;try{
            if(changedSource!=null&&!changedSource.isRemoved())changedSource.discard();if(releasedSource!=null&&!releasedSource.isRemoved())releasedSource.discard();
            caster.close();
        }finally{f.close();}}
    }
}
