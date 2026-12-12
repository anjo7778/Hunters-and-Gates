package com.huntersandgates.test;

import com.huntersandgates.monarch.MonarchAuthorityDamage;
import com.huntersandgates.monarch.MonarchAuthorityTrials;
import com.huntersandgates.monarch.MonarchEndgameQualification;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.policy.MonarchAuthorityJourney;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.NativeCastCommits;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.HunterMana;

/** Actual native negative components. A declared historical starting owner
 * enters the unchanged S expedition and pays through its ordinary input.
 * One deliberately unpaid native hurt is injected from the original paid
 * hit's Post callback. It must never earn a fatal, DEFEAT or saved return.
 * Neither adversarial case qualifies an earned journey. */
@GameTestHolder("huntersgates")
public final class NativeSharedMonarchDamageSequenceGameTests {
    @GameTestGenerator public static Collection<TestFunction> originalDamageSequences(){
        if(!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY))return List.of();
        return List.of(
                new TestFunction("alpha2_shared_damage_sequence_different",
                        "huntersgates:alpha2_shared_paid_hit_rejects_reentrant_unpaid_fatal",
                        "huntersgates:formation_arena",90_000,4,true,
                        h->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->run(h,false))),
                new TestFunction("alpha2_shared_damage_sequence_reused",
                        "huntersgates:alpha2_shared_paid_hit_rejects_reused_source_unpaid_fatal",
                        "huntersgates:formation_arena",90_000,4,true,
                        h->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->run(h,true))));
    }
    private static void run(GameTestHelper h,boolean reuseSource){
        var start=new NativeSharedMonarchJourneyGameTests.OrdinarySStart(h);var original=new Negative[1];
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){if(original[0]!=null)original[0].close();}
            public void testFailed(GameTestInfo t,GameTestRunner r){if(original[0]!=null)original[0].close();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner r){if(original[0]!=null)original[0].close();}
        });
        h.onEachTick(()->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->{
            if(h.testInfo.isDone()||!start.ready())return;
            if(original[0]==null)original[0]=new Negative(h,reuseSource);
            var negative=original[0];
            if(negative.closed)return;
            try{if(negative.tick()){negative.close();h.succeed();}}
            catch(RuntimeException|Error failure){negative.close();throw failure;}
        }));
    }
    private static final class Negative implements AutoCloseable {
        private static final StackWalker STACK=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
        final GameTestHelper h;final boolean reuseSource;final NativeSharedMonarchJourneyGameTests.Journey journey;
        final Consumer<LivingDamageEvent.Post> post=this::afterOriginalHealth;
        final Consumer<LivingIncomingDamageEvent> incoming=this::nestedIncoming;
        final Consumer<LivingDeathEvent> death=this::nativeDeath;
        Mob originalBoss;DamageSource outerSource,nestedSource;LivingDeathEvent originalDeath;
        UUID attempt,originalCast;int hurtAt,nestedIncomingCount,deathEvents,defeatsBefore;
        float originalPostDamage,healthAfterPaidHit,negativeAmount;
        double manaBeforeNested;boolean injecting,closed;

        Negative(GameTestHelper h,boolean reuseSource){
            this.h=h;this.reuseSource=reuseSource;
            journey=new NativeSharedMonarchJourneyGameTests.Journey(h,"plague",false);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,LivingDamageEvent.Post.class,post);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,incoming);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingDeathEvent.class,death);
        }
        void afterOriginalHealth(LivingDamageEvent.Post event){
            var p=journey.p;
            if(closed||originalBoss!=null||event.getEntity().level().isClientSide
                    ||event.getSource().getEntity()!=p||event.getSource().getDirectEntity()!=p
                    ||!(event.getEntity() instanceof Mob body)||!body.isAlive()||event.getNewDamage()<=0)return;
            var observation=MonarchAuthorityTrials.observe(p).orElse(null);
            if(observation==null||!observation.kind().equals(MonarchAuthorityJourney.Kind.DISCOVERY.name())
                    ||!observation.step().equals("COMBAT")||!observation.originals().contains(body.getUUID()))return;
            if(!STACK.walk(frames->frames.anyMatch(f->f.getDeclaringClass()==PowerTargets.class&&f.getMethodName().equals("hit"))))return;
            // Read only the already installed original capture. This does
            // not construct a lease or install/replay an observation.
            var capture=currentOriginalCapture();
            h.assertTrue(capture!=null&&capture.actor()==p&&capture.target()==body,
                    "The original production operator owns its already active native damage sequence");
            if(!capture.lease().abilityId().equals(MonarchTechniques.PLAGUE_DOMAIN))return;
            var receipt=NativeCastCommits.paidReceipt(p,capture.lease()).orElseThrow(()->
                    new AssertionError("The callback requires the original paid colony, not an unpaid stand-in"));
            h.assertTrue(receipt.paidAmount()>0&&!receipt.borrowed()
                            &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&journey.receipts.get(receipt.eventId())==receipt
                            &&p.serverLevel().getEntity(body.getUUID())==body&&observation.confirmedDefeats()==0,
                    "One original registered payment and living original boss precede the first adversarial fatal");
            originalBoss=body;attempt=observation.attempt();defeatsBefore=observation.confirmedDefeats();
            originalCast=receipt.eventId();outerSource=event.getSource();originalPostDamage=event.getNewDamage();
            healthAfterPaidHit=body.getHealth();hurtAt=p.server.getTickCount();manaBeforeNested=HunterMana.current(p);
            nestedSource=reuseSource?outerSource:new DamageSource(outerSource.typeHolder(),p,p);
            h.assertTrue((nestedSource==outerSource)==reuseSource&&nestedSource.getEntity()==p&&nestedSource.getDirectEntity()==p,
                    "The negative varies exact native source identity while retaining the same attacker");
            negativeAmount=(float)Math.min(1_000_000,Math.max(1024,(double)body.getMaxHealth()*64));
            var injectedReceipts=new ArrayList<NativeCastCommits.Receipt>();boolean accepted;
            try(var watch=NativeCastCommits.observe(p,1,injectedReceipts::add).orElseThrow()){
                injecting=true;
                try{accepted=body.hurt(nestedSource,negativeAmount);}finally{injecting=false;}
            }
            h.assertTrue(accepted&&!body.isAlive()&&body.getHealth()<=0&&nestedIncomingCount==1
                            &&originalDeath!=null&&!originalDeath.isCanceled()&&originalDeath.getSource()==nestedSource,
                    "One reentrant native unpaid hurt kills this original boss before the paid operator returns");
            h.assertTrue(injectedReceipts.isEmpty()&&HunterMana.current(p)==manaBeforeNested,
                    "The injected raw fatal has no payment, debit, refund or borrowed receipt");
        }
        void nestedIncoming(LivingIncomingDamageEvent event){
            if(injecting&&event.getEntity()==originalBoss){
                h.assertTrue(event.getSource()==nestedSource,"The nested incoming event retains its exact source");nestedIncomingCount++;
            }
        }
        void nativeDeath(LivingDeathEvent event){if(event.getEntity()==originalBoss){deathEvents++;originalDeath=event;}}
        boolean tick(){
            h.assertTrue(journey.kind==MonarchAuthorityJourney.Kind.DISCOVERY&&journey.returned.isEmpty(),
                    "A negative cannot continue into Attunement or borrow a later earned stage");
            if(originalBoss==null){h.assertTrue(!journey.tick(),"Injection must precede any successful journey");return false;}
            journey.f.acknowledgeNativeKeepAlives();journey.f.acknowledgeNativeTeleports();
            h.assertTrue(!originalBoss.isAlive()&&originalDeath!=null&&!originalDeath.isCanceled()
                            &&originalDeath.getSource()==nestedSource&&deathEvents==1,
                    "The unpaid death remains the single original uncanceled native death");
            if(journey.p.server.getTickCount()-hurtAt<3)return false;
            var observation=MonarchAuthorityTrials.observe(journey.p).orElseThrow(()->
                    new AssertionError("The original expedition must remain observable after denied credit"));
            var ledger=PowerPolicyServer.authorityLedger(journey.p.server);var checkpoint=ledger.monarchJourneys().get(attempt);
            h.assertTrue(observation.attempt().equals(attempt)&&observation.confirmedDefeats()==defeatsBefore
                            &&MonarchAuthorityTrials.lessonProgress(journey.p).stream().noneMatch(p->p.target().equals(originalBoss.getUUID())&&p.fatal())
                            &&checkpoint!=null&&checkpoint.fatal().isEmpty()&&checkpoint.defeats().isEmpty()
                            &&checkpoint.returned().isEmpty()&&!checkpoint.returnedVictory()
                            &&(checkpoint.state()==MonarchAuthorityJourney.State.ARMED
                                ||checkpoint.state()==MonarchAuthorityJourney.State.FAILED_RETURN_PENDING),
                    "The outer payment cannot certify a reentrant unpaid death as a paid fatal, DEFEAT or saved return");
            h.assertTrue(ledger.monarchJourney(journey.p.getUUID(),"plague",MonarchAuthorityJourney.Kind.DISCOVERY).isEmpty()
                            &&MonarchEndgameQualification.earnedAuthority(journey.p).isEmpty()
                            &&!ledger.fragments().containsKey(checkpoint.fragment()),
                    "The adversarial death awards no Fragment, returned discovery or later Authority");
            var evidence=new LinkedHashMap<String,Object>();evidence.put("case",reuseSource?"reused_source":"different_source");
            evidence.put("actor",journey.p.getUUID());evidence.put("original_boss",originalBoss.getUUID());evidence.put("attempt",attempt);
            evidence.put("paid_cast",originalCast);evidence.put("original_paid_post_damage",originalPostDamage);
            evidence.put("original_health_after_paid_hit",healthAfterPaidHit);evidence.put("negative_native_amount",negativeAmount);
            evidence.put("native_hurt_tick",hurtAt);evidence.put("observed_native_ticks",journey.p.server.getTickCount()-hurtAt);
            evidence.put("same_source_object",nestedSource==outerSource);evidence.put("nested_native_incoming",nestedIncomingCount);
            evidence.put("native_deaths",deathEvents);evidence.put("confirmed_paid_defeats",observation.confirmedDefeats());
            evidence.put("checkpoint",checkpoint.state());
            evidence.put("earned_journey_qualified",false);evidence.put("status","passed");
            System.out.println("HG_ALPHA2_SHARED_DAMAGE_SEQUENCE "+new com.google.gson.Gson().toJson(evidence));
            MonarchAuthorityTrials.leave(journey.p);return true;
        }
        private static MonarchAuthorityDamage.Capture currentOriginalCapture(){
            try{
                var field=MonarchAuthorityDamage.class.getDeclaredField("ACTIVE");field.setAccessible(true);
                Object value=((ThreadLocal<?>)field.get(null)).get();
                return value instanceof Deque<?> stack&&stack.peekLast() instanceof MonarchAuthorityDamage.Capture capture?capture:null;
            }catch(ReflectiveOperationException failure){throw new AssertionError("Original native sequence observation unavailable",failure);}
        }
        @Override public void close(){
            if(closed)return;closed=true;
            NeoForge.EVENT_BUS.unregister(post);NeoForge.EVENT_BUS.unregister(incoming);NeoForge.EVENT_BUS.unregister(death);journey.close();
        }
    }
}
