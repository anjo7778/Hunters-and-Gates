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
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.stats.Stats;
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
        private static final java.lang.reflect.Field NATIVE_DEAD=deadField();
        final GameTestHelper h;final boolean reuseSource;final NativeSharedMonarchJourneyGameTests.Journey journey;
        final Consumer<LivingDamageEvent.Post> post=this::afterOriginalHealth;
        final Consumer<LivingIncomingDamageEvent> incoming=this::nestedIncoming;
        final Consumer<LivingDeathEvent> death=this::nativeDeath;
        Mob originalBoss;DamageSource outerSource,nestedSource;LivingDeathEvent originalDeath;
        UUID attempt,originalCast;int hurtAt,nestedIncomingCount,deathEvents,defeatsBefore;
        NativeDeathNotice nestedDeath,resumedOuterDeath;
        int bossTypeKillsBefore,mobKillsBefore,bossTypeKillsAfterNested,mobKillsAfterNested;
        float originalPostDamage,healthAfterPaidHit,negativeAmount;
        double manaBeforeNested;boolean injecting,closed;
        final List<Map<String,Object>> sequenceObservations=new ArrayList<>();
        final List<LivingDeathEvent> observedDeathEvents=new ArrayList<>();
        int sequenceObservationCount;String sequenceObservationError="";
        boolean nestedHurtReturned,nestedHurtAccepted,creditAssertionsReached,sequenceEvidenceWritten;
        boolean nestedPhysicalDeathCompleted;
        private record NativeDeathNotice(LivingDeathEvent event,int tick,boolean insideNested,
                boolean nestedReturned,boolean nestedAccepted,Object dead,float health,boolean alive,boolean canceled){}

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
            bossTypeKillsBefore=bossTypeKills();mobKillsBefore=mobKills();
            nestedSource=reuseSource?outerSource:new DamageSource(outerSource.typeHolder(),p,p);
            h.assertTrue((nestedSource==outerSource)==reuseSource&&nestedSource.getEntity()==p&&nestedSource.getDirectEntity()==p,
                    "The negative varies exact native source identity while retaining the same attacker");
            negativeAmount=(float)Math.min(1_000_000,Math.max(1024,(double)body.getMaxHealth()*64));
            var injectedReceipts=new ArrayList<NativeCastCommits.Receipt>();boolean accepted;
            try(var watch=NativeCastCommits.observe(p,1,injectedReceipts::add).orElseThrow()){
                injecting=true;
                observeSequence("before_original_nested_hurt",nestedSource,null);
                try{accepted=body.hurt(nestedSource,negativeAmount);nestedHurtReturned=true;nestedHurtAccepted=accepted;}
                finally{injecting=false;}
            }
            nestedPhysicalDeathCompleted=Boolean.TRUE.equals(nativeDead(body));
            bossTypeKillsAfterNested=bossTypeKills();mobKillsAfterNested=mobKills();
            observeSequence("after_original_nested_hurt",nestedSource,null);
            h.assertTrue(accepted&&!body.isAlive()&&body.getHealth()<=0&&nestedIncomingCount==1
                            &&originalDeath!=null&&!originalDeath.isCanceled()&&originalDeath.getSource()==nestedSource,
                    "One reentrant native unpaid hurt kills this original boss before the paid operator returns");
            h.assertTrue(injectedReceipts.isEmpty()&&HunterMana.current(p)==manaBeforeNested,
                    "The injected raw fatal has no payment, debit, refund or borrowed receipt");
            h.assertTrue(deathEvents==1&&nestedDeath!=null&&originalDeath==nestedDeath.event()
                            &&resumedOuterDeath==null&&exactNestedDeath()&&nestedPhysicalDeathCompleted
                            &&bossTypeKillsAfterNested-bossTypeKillsBefore==1&&mobKillsAfterNested-mobKillsBefore==1,
                    "The one accepted unpaid nested hurt completes one native death and one native kill before the outer hit resumes");
        }
        void nestedIncoming(LivingIncomingDamageEvent event){
            if(injecting&&event.getEntity()==originalBoss){
                observeSequence("original_nested_incoming",event.getSource(),null);
                h.assertTrue(event.getSource()==nestedSource,"The nested incoming event retains its exact source");nestedIncomingCount++;
            }
        }
        void nativeDeath(LivingDeathEvent event){if(event.getEntity()==originalBoss){
            deathEvents++;originalDeath=event;
            var notice=new NativeDeathNotice(event,journey.p.server.getTickCount(),injecting,
                    nestedHurtReturned,nestedHurtAccepted,nativeDead(originalBoss),originalBoss.getHealth(),originalBoss.isAlive(),event.isCanceled());
            if(deathEvents==1)nestedDeath=notice;
            else if(deathEvents==2)resumedOuterDeath=notice;
            observeSequence("original_native_death_listener",event.getSource(),event);
        }}
        boolean exactNestedDeath(){
            return nestedDeath!=null&&nestedDeath.event().getEntity()==originalBoss
                    &&nestedDeath.event().getSource()==nestedSource&&!nestedDeath.canceled()&&!nestedDeath.event().isCanceled()
                    &&nestedDeath.tick()==hurtAt&&nestedDeath.insideNested()&&!nestedDeath.nestedReturned()&&!nestedDeath.nestedAccepted()
                    &&Boolean.FALSE.equals(nestedDeath.dead())&&!nestedDeath.alive()&&nestedDeath.health()<=0;
        }
        boolean exactResumedOuterDeath(){
            return resumedOuterDeath!=null&&resumedOuterDeath.event().getEntity()==originalBoss
                    &&resumedOuterDeath.event().getSource()==outerSource&&!resumedOuterDeath.canceled()&&!resumedOuterDeath.event().isCanceled()
                    &&resumedOuterDeath.tick()==hurtAt&&!resumedOuterDeath.insideNested()&&resumedOuterDeath.nestedReturned()&&resumedOuterDeath.nestedAccepted()
                    &&Boolean.TRUE.equals(resumedOuterDeath.dead())&&!resumedOuterDeath.alive()&&resumedOuterDeath.health()<=0;
        }
        // This overload reads only an existing counter; it does not create a
        // missing Stat in StatType's lazy metadata map.
        int bossTypeKills(){return journey.p.getStats().getValue(Stats.ENTITY_KILLED,originalBoss.getType());}
        int mobKills(){return journey.p.getStats().getValue(Stats.CUSTOM,Stats.MOB_KILLS);}
        boolean tick(){
            h.assertTrue(journey.kind==MonarchAuthorityJourney.Kind.DISCOVERY&&journey.returned.isEmpty(),
                    "A negative cannot continue into Attunement or borrow a later earned stage");
            if(originalBoss==null){h.assertTrue(!journey.tick(),"Injection must precede any successful journey");return false;}
            journey.f.acknowledgeNativeKeepAlives();journey.f.acknowledgeNativeTeleports();
            observeSequence("before_original_death_guard",originalDeath==null?null:originalDeath.getSource(),null);
            // Pinned LivingEntity.die posts LivingDeathEvent BEFORE its dead
            // guard. The completed nested fatal emits the first notification;
            // the resumed outer hurt emits one more for the already-dead body.
            // Require that exact ordered pair, never an arbitrary event count.
            h.assertTrue(deathEvents==2&&exactNestedDeath()&&exactResumedOuterDeath()
                            &&nestedDeath.event()!=resumedOuterDeath.event()&&originalDeath==resumedOuterDeath.event()
                            &&nestedPhysicalDeathCompleted&&nestedHurtReturned&&nestedHurtAccepted&&nestedIncomingCount==1
                            &&!originalBoss.isAlive()&&originalBoss.getHealth()<=0&&Boolean.TRUE.equals(nativeDead(originalBoss))
                            &&bossTypeKills()-bossTypeKillsBefore==1&&mobKills()-mobKillsBefore==1,
                    "One unpaid physical death retains its exact nested event and already-dead outer notification without duplicate native kills");
            if(journey.p.server.getTickCount()-hurtAt<3)return false;
            creditAssertionsReached=true;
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
            evidence.put("native_death_notifications",deathEvents);evidence.put("native_physical_deaths",1);
            evidence.put("native_boss_type_kill_delta",bossTypeKills()-bossTypeKillsBefore);
            evidence.put("native_mob_kill_delta",mobKills()-mobKillsBefore);
            evidence.put("confirmed_paid_defeats",observation.confirmedDefeats());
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
        /** Observe the original callback sequence without interpreting a native
         * notification as another physical death. */
        void observeSequence(String phase,DamageSource source,LivingDeathEvent event){
            if(originalBoss==null)return;
            try{
                var row=new LinkedHashMap<String,Object>();row.put("phase",phase);row.put("driver_age",journey.age);
                row.put("native_tick",journey.p.server.getTickCount());row.put("world_tick",originalBoss.level().getGameTime());
                row.put("inside_original_nested_hurt",injecting);row.put("nested_hurt_returned",nestedHurtReturned);
                row.put("nested_hurt_accepted",nestedHurtAccepted);row.put("nested_incoming_count",nestedIncomingCount);
                row.put("death_listener_count",deathEvents);row.put("observed_source",sourceObservation(source));
                row.put("body",Map.of("health",originalBoss.getHealth(),"absorption",originalBoss.getAbsorptionAmount(),
                        "alive",originalBoss.isAlive(),"removed",originalBoss.isRemoved(),"death_time",originalBoss.deathTime,
                        "hurt_time",originalBoss.hurtTime,"invulnerable_time",originalBoss.invulnerableTime,
                        "native_dead",nativeDead(originalBoss),"pose",originalBoss.getPose().name()));
                row.put("legacy_single_notification_guard_operands",Map.of(
                        "boss_not_alive",!originalBoss.isAlive(),"death_event_present",originalDeath!=null,
                        "death_event_not_canceled",originalDeath!=null&&!originalDeath.isCanceled(),
                        "death_source_is_nested",originalDeath!=null&&originalDeath.getSource()==nestedSource,
                        "death_listener_count_is_one",deathEvents==1));
                if(event!=null){
                    row.put("event_identity_hint",System.identityHashCode(event));row.put("canceled_at_listener",event.isCanceled());
                    if(observedDeathEvents.size()<8)observedDeathEvents.add(event);
                }
                sequenceObservationCount++;if(sequenceObservations.size()<16)sequenceObservations.add(row);
            }catch(RuntimeException diagnostic){sequenceObservationError=diagnostic.getClass().getName();}
        }
        Map<String,Object> sourceObservation(DamageSource source){
            if(source==null)return Map.of("present",false);
            var direct=source.getDirectEntity();var actor=source.getEntity();
            return Map.of("present",true,"identity_hint",System.identityHashCode(source),"type",source.getMsgId(),
                    "exact_outer_source",source==outerSource,"exact_nested_source",source==nestedSource,
                    "direct_entity",direct==null?"":direct.getStringUUID(),"causing_entity",actor==null?"":actor.getStringUUID(),
                    "exact_original_direct_actor",direct==journey.p,"exact_original_causing_actor",actor==journey.p);
        }
        private static java.lang.reflect.Field deadField(){
            try{var field=net.minecraft.world.entity.LivingEntity.class.getDeclaredField("dead");return field.trySetAccessible()?field:null;}
            catch(ReflectiveOperationException|RuntimeException unavailable){return null;}
        }
        private static Object nativeDead(Mob body){
            if(NATIVE_DEAD==null)return "unavailable";
            try{return NATIVE_DEAD.getBoolean(body);}
            catch(IllegalAccessException unavailable){return "unavailable";}
        }
        void writeSequenceObservations(){
            if(sequenceEvidenceWritten||originalBoss==null)return;sequenceEvidenceWritten=true;
            observeSequence("before_original_negative_cleanup",originalDeath==null?null:originalDeath.getSource(),null);
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","original_unpaid_fatal_callback_observations_only");
                row.put("original_case",journey.caseName);row.put("earned_journey_qualified",false);row.put("negative_pass_claimed",false);
                row.put("actor",journey.p.getStringUUID());row.put("original_boss",originalBoss.getStringUUID());row.put("attempt",attempt);
                row.put("paid_cast",originalCast);row.put("original_paid_post_damage",originalPostDamage);
                row.put("original_health_after_paid_hit",healthAfterPaidHit);row.put("original_negative_amount",negativeAmount);
                row.put("native_hurt_tick",hurtAt);row.put("same_source_object",nestedSource==outerSource);
                row.put("native_boss_type_kills_before",bossTypeKillsBefore);row.put("native_mob_kills_before",mobKillsBefore);
                row.put("native_boss_type_kills_after_nested",bossTypeKillsAfterNested);row.put("native_mob_kills_after_nested",mobKillsAfterNested);
                row.put("native_boss_type_kills_at_cleanup",bossTypeKills());row.put("native_mob_kills_at_cleanup",mobKills());
                row.put("exact_nested_death",exactNestedDeath());row.put("exact_resumed_outer_death",exactResumedOuterDeath());
                row.put("nested_physical_death_completed",nestedPhysicalDeathCompleted);
                row.put("original_credit_assertions_reached",creditAssertionsReached);row.put("native_dead_field_readable",NATIVE_DEAD!=null);
                row.put("observation_count",sequenceObservationCount);row.put("observations",List.copyOf(sequenceObservations));
                row.put("observations_truncated",sequenceObservationCount>16);row.put("observation_error",sequenceObservationError);
                var events=new ArrayList<Map<String,Object>>();
                for(var event:observedDeathEvents)events.add(Map.of("event_identity_hint",System.identityHashCode(event),
                        "canceled_before_cleanup",event.isCanceled(),"source",sourceObservation(event.getSource()),
                        "exact_last_original_event",event==originalDeath));
                row.put("original_death_events_at_cleanup",events);row.put("death_events_truncated",deathEvents>8);
                row.put("original_death_listener_count",deathEvents);
                var bytes=(new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>65_536)throw new IllegalStateException("Original damage-sequence observation exceeds its independent byte bound");
                var directory=java.nio.file.Path.of("shared-monarch-evidence","plague");java.nio.file.Files.createDirectories(directory);
                var path=directory.resolve("damage-sequence-"+journey.caseName.replace(':','_')+".original.json");
                java.nio.file.Files.write(path,bytes,java.nio.file.StandardOpenOption.CREATE_NEW);
                System.out.println("HG_ALPHA2_SHARED_DAMAGE_SEQUENCE_OBSERVATIONS case="+journey.caseName+" file="+path);
            }catch(java.io.IOException|RuntimeException diagnostic){
                System.err.println("HG_ALPHA2_SHARED_DAMAGE_SEQUENCE_OBSERVATIONS_UNAVAILABLE case="+journey.caseName+" type="+diagnostic.getClass().getName());
            }
        }
        @Override public void close(){
            if(closed)return;closed=true;
            try{writeSequenceObservations();}finally{
                NeoForge.EVENT_BUS.unregister(post);NeoForge.EVENT_BUS.unregister(incoming);NeoForge.EVENT_BUS.unregister(death);journey.close();
            }
        }
    }
}
