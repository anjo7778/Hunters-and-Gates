package com.huntersandgates.test.client;

import com.google.gson.*;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.*;
import com.huntersandgates.families.sans.client.ranged.*;
import com.huntersandgates.monarch.input.client.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.power.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.ModList;
import net.solocraft.api.*;
import net.solocraft.api.skill.*;
import net.solocraft.network.SololevelingModVariables;
import org.lwjgl.glfw.GLFW;

/** Dedicated actual-client fixture on a byte-verified copy of this source's
 * ordinary native Sans world. No generic smoke/NPC/retired-kit probes, fake
 * connection, manual body tick, progression/resource/terrain mutation or audio.
 * The one vanilla NoAI visual target is not earned combat/trial evidence. */
public final class SansRangedClientProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output;
    private final UUID owner;
    private final String source;
    private final Queue<Step> steps=new ArrayDeque<>();
    private final Map<String,Object> evidence=new LinkedHashMap<>(),captures=new LinkedHashMap<>();
    private final List<String> checks=new ArrayList<>();
    private final Set<String> pendingCaptures=new HashSet<>();
    // A single paid charge can produce both a HUD and a skull screenshot.
    // Keep the real readbacks, but keep PNG compression off the CPU until
    // the firing frame has been read. The renderer never waits on this latch.
    private final CountDownLatch beamRead=new CountDownLatch(1);
    private long lastProgressWrite;
    private final ThreadPoolExecutor imageIo=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(9),
            Thread.ofPlatform().daemon(true).name("HG-SansProofPng-",0).factory(),new ThreadPoolExecutor.AbortPolicy());
    private final List<Map<String,Object>> observedGasterFrames=new ArrayList<>();
    private final long started=System.nanoTime();
    private final Queue<Map<String,Object>> receipts=new ConcurrentLinkedQueue<>();
    private final List<Map<String,Object>> physicalPolls=new ArrayList<>();
    private long sequenceBeforePhysicalInput;
    private SansNativeClientInput input;
    private Step current;
    private long stepStarted;
    private int ticks,frames,holdStarted;
    private com.huntersandgates.families.sans.client.SoulEvasionClient.Draw priorSlip;
    private long actualFrameStarted,lastActualFramePost;
    private final List<Map<String,Object>> actualFrameTimings=new ArrayList<>();
    private int menuRequestedAt,menuRequests;
    private boolean finished,inTick;
    private boolean opening;
    private boolean watchGasterFrames;
    private final Set<Object> confirmedScreens=Collections.newSetFromMap(new IdentityHashMap<>());
    private record PrecastFrame(int clientTick,int renderFrame,long preToPostNanos,long postToPostNanos){}
    private final Deque<PrecastFrame> precastFrames=new ArrayDeque<>();
    private boolean watchPrecastFrames;
    private volatile int receiptArmedAt=-1,visualEntityId=-1;
    private long primaryPressedAt;
    private String capture;
    private RangedBlasterFrame.Phase capturePhase;
    private int captureAfter;
    private UUID firstNonce;
    private RangedPreferences beforeSettings;
    private Sample before,after,afterCombat;
    private Sample beforeAerial,afterAerial,actualBeforeSave;
    private static volatile SansRangedClientProof serializerObserver;
    private volatile boolean observeNativeIdle,observeBetweenActions,observeSettings,observeAerialCustody;
    private boolean nativeSerializerSettings;
    private final Queue<NativeSerialization> nativeSettingsSamples=new ConcurrentLinkedQueue<>();
    private ServerPlayer nativeSerializerBody;
    private boolean nativeSerializerBetweenActions;
    private boolean nativeSerializerAerial;
    private final Queue<NativeSerialization> nativeAerialSamples=new ConcurrentLinkedQueue<>();
    private final Queue<NativeSerialization> nativeBetweenActionSamples=new ConcurrentLinkedQueue<>();
    private Sample nativeSerializerBefore;
    private long observationSequence;
    private record ClassCall(String method,ServerPlayer body,Sample before,boolean aerial){}
    private final Deque<ClassCall> classCalls=new ArrayDeque<>();
    private final Queue<NativeSerialization> classSerializations=new ConcurrentLinkedQueue<>();
    private final Queue<NativeSerialization> nativeIdleSaveSamples=new ConcurrentLinkedQueue<>();
    private record NativeSerialization(String originalOwner,Sample before,Sample after){}
    private float aerialHealth;
    private double aerialGroundY;
    private UUID aerialArrow;
    private volatile boolean watchAerialFrames;
    private boolean jumpHeld;
    private volatile Throwable aerialFailure;
    private Map<String,Object> originalArrow;
    private RangedCombatRuntime.Observation paidObservation;
    private volatile RangedCombatRuntime.MovementObservation aerialMovement;
    private final Queue<Map<String,Object>> aerialReceipts=new ConcurrentLinkedQueue<>();
    private String visualVariant;
    private UUID associationReceipt,firstVictim,firstEvent,currentCast;
    private final List<Map<String,Object>> earnedHits=new ArrayList<>();
    private net.minecraft.world.entity.monster.Husk masteryOpponent;
    private int masteryStart,masteryPrice;
    private double masteryHealth,masteryMana;
    private JudgmentDevelopment.Qualification originalTier;
    /** After every original client check, start a distinct encounter on the same
     * reopened body. Never edit mastery or resources to prepare the upgrade. */
    private record EncounterPoll(int nativeTick,int bodyTick,int hits,double mana,double maximum,int cooldown,
                                 int constructs,String target,float health,double distance,boolean visible,
                                 int age,int price,boolean committed,boolean ready){}
    private final ArrayDeque<EncounterPoll> recentEncounter=new ArrayDeque<>();
    private volatile List<EncounterPoll> encounterPolls=List.of();
    private boolean secondEncounter(ServerPlayer p){
        // The integrated client can stall while real server clocks advance.
        // Record the actual boundary without advancing either clock.
        var poll=new EncounterPoll(p.server.getTickCount(),p.tickCount,earnedHits.size(),HunterMana.current(p),
                HunterMana.maximum(p),AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster"),
                FamilyConstructs.count(p),masteryOpponent==null?"none":masteryOpponent.getStringUUID(),
                masteryOpponent==null?0:masteryOpponent.getHealth(),masteryOpponent==null?0:p.distanceTo(masteryOpponent),
                masteryOpponent!=null&&p.hasLineOfSight(masteryOpponent),masteryOpponent==null?0:p.tickCount-masteryStart,
                masteryPrice,currentCast!=null,RangedPlayerSessions.ready(p).isPresent());
        var last=recentEncounter.peekLast();
        if(last==null||poll.nativeTick()-last.nativeTick()>=10||last.hits()!=poll.hits()
                ||!last.target().equals(poll.target())||last.committed()!=poll.committed()){
            if(recentEncounter.size()>=200)recentEncounter.removeFirst();
            recentEncounter.addLast(poll);
            encounterPolls=List.copyOf(recentEncounter);
        }
        if(masteryOpponent==null){
            if(HunterMana.current(p)!=HunterMana.maximum(p)||FamilyConstructs.count(p)!=0
                    ||AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")!=0)return false;
            associationBody(p,"association_mastery");
            originalTier=JudgmentDevelopment.qualification(p).orElseThrow();
            var record=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow()
                    .families().get("sans").evidence().get("judgment_contact");
            require(originalTier.current(p)&&originalTier.tier()==RangedDevelopmentLimits.BEGINNER
                    &&record!=null&&record.outcomes()==1+earnedHits.size()
                    &&record.targets().size()==record.outcomes()&&record.targets().contains(firstVictim)
                    &&record.events().contains(firstEvent)&&record.encounters().size()>=(earnedHits.isEmpty()?1:2)
                    &&!RangedLearningEligibility.automaticLearningAllowed(p,PowerCatalog.get().abilities().get("sans_awakened_eye")),
                    "The controlled visual body cannot complete a second encounter");
            var visual=p.serverLevel().getEntity(UUID.fromString((String)evidence.get("controlled_visual_target")));
            if(visual!=null){
                require(visual instanceof net.minecraft.world.entity.monster.Husk old&&old.isNoAi(),"Only retire our own visual target");
                visual.discard();
            }
            masteryOpponent=Objects.requireNonNull(EntityType.HUSK.create(p.serverLevel()));
            masteryOpponent.setPos(p.position().add(0,0,8));
            require(!masteryOpponent.isNoAi()&&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),masteryOpponent,masteryOpponent.getBoundingBox())
                    &&p.hasLineOfSight(masteryOpponent)&&p.serverLevel().addFreshEntity(masteryOpponent),"Original active second opponent");
            masteryOpponent.setTarget(p);masteryHealth=masteryOpponent.getHealth();masteryStart=p.tickCount;
            return false;
        }
        int age=p.tickCount-masteryStart;
        require(age<100,"Second encounter must earn Intermediate within the paid source lifetime");
        if(age<3)return false;
        if(masteryMana==0){
            masteryMana=HunterMana.current(p);
            var ability=PowerCatalog.get().abilities().get("gaster_blaster");
            subscription=NativeCastCommits.observe(p,100,r->{
                require(r.actorId().equals(owner)&&r.ability()==ability&&masteryPrice==0&&r.paidAmount()>0&&!r.borrowed()
                        &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&masteryMana-HunterMana.current(p)==r.paidAmount()
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0,"New native paid Gaster required");
                masteryPrice=r.paidAmount();currentCast=r.eventId();
            }).orElseThrow();
            HunterAbilityRegistry.cast(p,ability.name());
            return false;
        }
        if(masteryPrice==0||masteryOpponent.getHealth()>=masteryHealth||FamilyConstructs.count(p)>0)return false;
        var history=com.huntersandgates.policy.PowerPolicyServer.judgmentHistory(p);
        var marks=history.getCompound("karma");
        UUID victim=masteryOpponent.getUUID();
        require(masteryOpponent.getLastHurtByMob()==p&&!masteryOpponent.isOnFire()
                &&marks.size()==earnedHits.size()+2&&marks.hasUUID(victim.toString())
                &&associationReceipt.equals(marks.getUUID(victim.toString()))
                &&associationReceipt.equals(marks.getUUID(firstVictim.toString())),
                "Only actual attributed hits with new receipt-bound marks qualify");
        var advanced=JudgmentDevelopment.qualification(p).orElseThrow();
        require(advanced.current(p)&&!RangedManifestationEligibility.qualified(p)
                &&!RangedManifestationEligibility.contestsHall(p),"No early Authority from native contacts");
        earnedHits.add(Map.of("paid",masteryPrice,"event",currentCast.toString(),"target",victim.toString(),
                "age",age,"loss",masteryHealth-masteryOpponent.getHealth(),"tier",advanced.tier().name()));
        evidence.put("client_mastery_hits",List.copyOf(earnedHits));
        if(earnedHits.size()<3){
            subscription.close();masteryOpponent.discard();
            require(advanced.tier()==RangedDevelopmentLimits.BEGINNER&&!history.contains("mastery_1"),
                    "Intermediate requires all four contacts");
            masteryOpponent=null;masteryPrice=0;masteryMana=0;currentCast=null;
            return false;
        }
        var witness=history.getCompound("mastery_1");
        require(witness.size()==1&&associationReceipt.equals(witness.getUUID(witness.getAllKeys().iterator().next()))
                &&RangedLearningEligibility.automaticLearningAllowed(p,PowerCatalog.get().abilities().get("sans_awakened_eye"))
                &&!RangedLearningEligibility.automaticLearningAllowed(p,PowerCatalog.get().abilities().get("sans_soul_levitation")),
                "Actual earned Intermediate admits Eye but keeps flight locked");
        evidence.put("second_encounter_receipt",currentCast.toString());
        require(!originalTier.current(p)&&advanced.current(p)&&advanced.tier()==RangedDevelopmentLimits.INTERMEDIATE
                &&advanced.tier().blasterPoints==2&&!RangedManifestationEligibility.qualified(p)&&!RangedManifestationEligibility.contestsHall(p),"Earn two points without premature Authority");
        evidence.put("second_encounter",Map.of("paid",masteryPrice,"loss",masteryHealth-masteryOpponent.getHealth(),
                "before",originalTier.tier().blasterPoints,"after",advanced.tier().blasterPoints,"tier",advanced.tier().name()));
        subscription.close();masteryOpponent.discard();return true;
    }
    private void checkDisplayedMana(String step,double maximum){
        var packet=Optional.ofNullable(RangedHudClient.observation()).orElseThrow();
        var vars=mc.player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        evidence.put(step,Map.of("server",maximum,"packet",packet.nativeMaximum(),"display",vars.Mana,
                "current",vars.MP,"session",packet.session(),"native_tick",packet.nativeTick()));
        require(packet.owner().equals(owner)&&packet.session().equals(state().session())
                &&packet.nativeMaximum()==maximum&&vars.Mana==maximum,
                "Owner's native maximum must include earned Mana Affinity after the client refresh");
    }
    private void associationBody(net.minecraft.server.level.ServerPlayer p,String entry){
        if(associationReceipt==null)return;
        UUID stored=com.huntersandgates.policy.PowerPolicyServer.judgmentReceipt(p);
        require(associationReceipt.equals(stored)
                &&com.huntersandgates.families.sans.ranged.JudgmentAwakening.awakened(p)
                &&!net.solocraft.util.JobChangeQuestManager.isFinished(p)
                &&net.solocraft.util.JobChangeQuestManager.advancementPoints(p)==0
                &&p.getMainHandItem().isEmpty(),"Original unarmed Association character without Job Change required");
        evidence.put(entry,stored.toString());
    }
    private long beforePoseFrame;
    private boolean titan;
    private int titanTypeClicks;
    private long originalTitanPrice;
    private Sample titanTypeBefore;
    private Sample dodgeSettingBefore;
    private int dodgeSettingClicks;
    private String aerialLearnedRoot;
    private Sample hudCustodyBefore;
    private RangedPresentationPreferences.Hud hudLayoutBefore,hudLayoutAfter;
    private String hudSavedSha;
    private double hudDragX,hudDragY;
    private NativeCastCommits.Subscription subscription;
    private record Step(String name,BooleanSupplier action){}
    private record Sample(UUID owner,int body,int tick,double mana,double maximum,int sources,
                          double level,double job,double points,String learned,long revision,int quantity,String blasterType,boolean automaticDodge,long observation){}

    private record Recovery(UUID owner,int body,int tick,long observation,double before,double after){}
    private final List<Recovery> recovered=new ArrayList<>();
    private double recoveryHead=Double.NaN;
    public static void nativeRecovery(ServerPlayer p,boolean head){
        var proof=serializerObserver;
        if(proof==null||proof.associationReceipt==null||!proof.observeNativeIdle||!p.server.isSameThread()
                ||!proof.owner.equals(p.getUUID())||p.server.getPlayerList().getPlayer(proof.owner)!=p)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4)
                .anyMatch(f->f.getDeclaringClass()==net.solocraft.procedures.ManaRegenProcedure.class
                        &&f.getMethodName().equals("onPlayerTick"))))return;
        var bank=HunterMana.current(p);
        if(head){
            require(Double.isNaN(proof.recoveryHead),"No nested recovery");
            proof.recoveryHead=bank;return;
        }
        double start=proof.recoveryHead;proof.recoveryHead=Double.NaN;
        require(Double.isFinite(start)&&bank>=start&&bank<=proof.afterAerial.maximum(),"Only bounded natural recovery");
        if(bank>start){
            require(proof.recovered.size()<512,"Bounded recovery evidence");
            proof.recovered.add(new Recovery(p.getUUID(),System.identityHashCode(p),p.tickCount,++proof.observationSequence,start,bank));
        }
    }
    private double verifiedMana(Sample sample){
        double expected=afterAerial.mana();
        for(var gain:recovered){
            if(gain.observation()>=sample.observation())break;
            require(gain.owner().equals(sample.owner())&&gain.body()==sample.body()&&gain.before()==expected
                    &&gain.tick()<=sample.tick(),"No unexplained recovery between observed native gains");
            expected=gain.after();
        }
        return expected;
    }
    public static void observeOriginalSkillSerializer(ServerPlayer player,boolean before){
        var proof=serializerObserver;
        if(proof==null||(!proof.observeNativeIdle&&!proof.observeBetweenActions&&!proof.observeSettings&&!proof.observeAerialCustody)||!player.server.isSameThread()
                ||!player.getUUID().equals(proof.owner)||player.server.getPlayerList().getPlayer(proof.owner)!=player)return;
        // Only the original injected invocation may publish observations. This
        // never calls, reschedules or edits the native skill serializer.
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(frame->
                frame.getDeclaringClass()==net.solocraft.util.JobSkillManager.class&&frame.getMethodName().equals("syncJobSkills"))))return;
        if(before){
            require(proof.nativeSerializerBefore==null,"No nested/replayed native serialization observation");
            proof.nativeSerializerBody=player;proof.nativeSerializerBetweenActions=proof.observeBetweenActions;proof.nativeSerializerSettings=proof.observeSettings;
            proof.nativeSerializerAerial=proof.observeAerialCustody;
            proof.nativeSerializerBefore=proof.sample(player);return;
        }
        var prior=proof.nativeSerializerBefore;proof.nativeSerializerBefore=null;
        var body=proof.nativeSerializerBody;proof.nativeSerializerBody=null;if(prior==null)return;
        require(body==player,"Original serializer HEAD/RETURN must observe the same actual player body");
        var samples=proof.nativeSerializerAerial?proof.nativeAerialSamples:proof.nativeSerializerSettings?proof.nativeSettingsSamples:proof.nativeSerializerBetweenActions?proof.nativeBetweenActionSamples:proof.nativeIdleSaveSamples;
        require(samples.size()<64,"Bounded actual original native formatter observations required");
        samples.add(new NativeSerialization("net.solocraft.util.JobSkillManager.syncJobSkills",prior,proof.sample(player)));
    }
    public static void observeOriginalClassSerializer(ServerPlayer player,boolean before,String method){
        var proof=serializerObserver;
        if(proof==null||(!proof.observeSettings&&!proof.observeAerialCustody&&proof.classCalls.isEmpty())||!player.server.isSameThread()
                ||!player.getUUID().equals(proof.owner)||player.server.getPlayerList().getPlayer(proof.owner)!=player
                ||!(method.equals("reconcileAliases")||method.equals("reconcileRankEntitlements")||method.equals("removeInvalidMageSkills")))return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(5).anyMatch(f->
                f.getDeclaringClass()==(method.equals("removeInvalidMageSkills")?net.solocraft.util.MageSpellProgression.class:net.solocraft.procedures.ClassProgressionHelper.class)&&f.getMethodName().equals(method))))return;
        // During the separate aerial interval only the actual leaf Mage
        // writer is needed. Do not sample enclosing helper calls as duplicate
        // independent writes or invoke any native formatter ourselves.
        if(!proof.observeSettings&&!method.equals("removeInvalidMageSkills"))return;
        if(before){require(proof.classCalls.size()<4,"Bounded original nested class observations required");proof.classCalls.push(new ClassCall(method,player,proof.sample(player),proof.observeAerialCustody));return;}
        if(proof.classCalls.isEmpty())return;var call=proof.classCalls.pop();var after=proof.sample(player);
        require(call.body()==player&&call.method().equals(method),"Original class HEAD/RETURN must match exact body and method");
        if(call.aerial()){
            require(proof.nativeAerialSamples.size()<64,"Bounded original aerial native writer observations required");
            proof.nativeAerialSamples.add(new NativeSerialization("net.solocraft.util.MageSpellProgression."+method,call.before(),after));
        }else if(!sameSerializerCustody(call.before(),after)||!call.before().learned().equals(after.learned())){
            require(proof.classSerializations.size()<64,"Bounded original changed class observations required");
            proof.classSerializations.add(new NativeSerialization((method.equals("removeInvalidMageSkills")?"net.solocraft.util.MageSpellProgression.":"net.solocraft.procedures.ClassProgressionHelper.")+method,call.before(),after));
        }
    }
    private boolean observedClassRestoration(Sample first,Sample last){
        var rows=List.copyOf(classSerializations);evidence.put("native_settings_class_serializer_samples",rows);long previous=-1;boolean observed=false;
        for(var tx:rows){var a=tx.before();var b=tx.after();
            require((tx.originalOwner().equals("net.solocraft.procedures.ClassProgressionHelper.reconcileAliases")||tx.originalOwner().equals("net.solocraft.procedures.ClassProgressionHelper.reconcileRankEntitlements")||tx.originalOwner().equals("net.solocraft.util.MageSpellProgression.removeInvalidMageSkills"))
                    &&sameSerializerCustody(a,b)&&a.owner().equals(first.owner())&&a.body()==first.body()&&a.level()==first.level()&&a.job()==first.job()&&a.points()==first.points()
                    &&a.observation()<b.observation()&&b.observation()>previous
                    &&(a.learned().equals(b.learned())||(!a.learned().startsWith(".")&&b.learned().equals("."+a.learned()))),"Only original unchanged-custody class reconciliation may restore exactly one sentinel");
            previous=b.observation();
            observed|=a.tick()>=first.tick()&&b.tick()<=last.tick()&&a.observation()>first.observation()&&b.observation()<=last.observation()&&a.learned().equals(first.learned())&&b.learned().equals(last.learned())
                    &&!a.learned().startsWith(".")&&b.learned().equals("."+a.learned());
        }
        return observed;
    }
    private static boolean sameSerializerCustody(Sample first,Sample last){
        return first.tick()==last.tick()&&first.body()==last.body()&&first.owner().equals(last.owner())
                &&first.mana()==last.mana()&&first.maximum()==last.maximum()&&first.sources()==last.sources()
                &&first.level()==last.level()&&first.job()==last.job()&&first.points()==last.points()
                &&first.revision()==last.revision()&&first.quantity()==last.quantity()
                &&first.blasterType().equals(last.blasterType())&&first.automaticDodge()==last.automaticDodge();
    }
    private boolean observedSettingsFormat(Sample first,Sample last){
        var transactions=List.copyOf(nativeSettingsSamples);evidence.put("native_settings_serializer_samples",transactions);
        boolean observedRemoval=false;int previous=-1;
        for(var transaction:transactions){
            var head=transaction.before();var tail=transaction.after();
            require(transaction.originalOwner().equals("net.solocraft.util.JobSkillManager.syncJobSkills")
                    &&sameSerializerCustody(head,tail)&&head.tick()>previous&&head.tick()%40==0
                    &&head.owner().equals(first.owner())&&head.body()==first.body()
                    &&head.level()==first.level()&&head.job()==first.job()&&head.points()==first.points()
                    &&(head.learned().equals(tail.learned())||(!tail.learned().startsWith(".")&&head.learned().equals("."+tail.learned()))),
                    "Only actual unchanged-custody original serializer calls may explain settings raw formatting");
            previous=head.tick();
            if(head.tick()>first.tick()&&head.tick()<=last.tick()){
                observedRemoval|=head.learned().equals(first.learned())&&tail.learned().equals(last.learned())
                        &&!tail.learned().startsWith(".")&&head.learned().equals("."+tail.learned());
            }
        }
        boolean restored=observedClassRestoration(first,last);
        return first.learned().equals(last.learned())||observedRemoval||restored;
    }
    private boolean observedBetweenActionFormat(){
        var transactions=List.copyOf(nativeBetweenActionSamples);
        evidence.put("native_between_actions_serializer_samples",transactions);
        boolean observedRemoval=false;int previous=afterCombat.tick();
        for(var transaction:transactions){
            var first=transaction.before();var last=transaction.after();
            require(transaction.originalOwner().equals("net.solocraft.util.JobSkillManager.syncJobSkills")
                    &&sameSerializerCustody(first,last)&&first.tick()>previous&&last.tick()<=beforeAerial.tick()
                    &&first.tick()%40==0&&first.owner().equals(afterCombat.owner())&&first.body()==afterCombat.body()
                    &&first.level()==afterCombat.level()&&first.job()==afterCombat.job()&&first.points()==afterCombat.points()
                    &&first.revision()==afterCombat.revision()&&first.quantity()==afterCombat.quantity()
                    &&first.blasterType().equals(afterCombat.blasterType())&&first.automaticDodge()==afterCombat.automaticDodge()
                    &&sameNativeSkillFormatting(first.learned(),afterCombat.learned())
                    &&(first.learned().equals(last.learned())||(!last.learned().startsWith(".")&&first.learned().equals("."+last.learned()))),
                    "Only original bounded unchanged-custody native serializer calls may explain the inter-action sentinel");
            previous=last.tick();
            observedRemoval|=first.learned().equals(afterCombat.learned())&&last.learned().equals(beforeAerial.learned())
                    &&!last.learned().startsWith(".")&&first.learned().equals("."+last.learned());
        }
        return beforeAerial.learned().equals(afterCombat.learned())||beforeAerial.learned().equals("."+afterCombat.learned())
                ||observedRemoval;
    }
    public SansRangedClientProof(){
        try{
            require("true".equals(System.getenv("CI"))&&Boolean.getBoolean("huntersgates.sansRangedClient"),"Dedicated CI-only profile required");
            var marker=JsonParser.parseString(Files.readString(mc.gameDirectory.toPath().resolve("sans-ranged-client.marker.json"))).getAsJsonObject();
            source=marker.get("source").getAsString();owner=UUID.fromString(marker.get("owner").getAsString());
            visualVariant=marker.get("visual_variant").getAsString();
            require((visualVariant.equals("standard")||visualVariant.equals("titan")||visualVariant.equals("association"))&&visualVariant.equals(System.getProperty("huntersgates.sansRangedClientVariant")),"Exact original declared client visual variant required");
            titan=visualVariant.equals("titan");
            require(visualVariant.equals("association"),"Only verified Association inputs are supported here");
            associationReceipt=UUID.fromString(marker.get("association_receipt").getAsString());
            firstVictim=UUID.fromString(marker.get("victim").getAsString());
            firstEvent=UUID.fromString(marker.get("outcome").getAsString());
            require(marker.get("native_development").getAsString().equals(titan?"advanced":"beginner"),"Original verified native development must match this visual variant");
            if(titan){originalTitanPrice=marker.get("original_native_titan_entry_price").getAsLong();require(originalTitanPrice>0,"Original actual native Titan price required");}
            require(source.matches("[0-9a-f]{40}")&&source.equals(System.getProperty("huntersgates.sansRangedClientSource")),"Exact verified input source required");
            output=mc.gameDirectory.toPath().resolve("sans-ranged-client-evidence");Files.createDirectory(output);
            evidence.put("input",marker);evidence.put("source",source);evidence.put("owner",owner.toString());
            evidence.put("visual_variant",visualVariant);evidence.put("pid",ProcessHandle.current().pid());
            evidence.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            evidence.put("mods",ModList.get().getMods().stream().map(m->m.getModId()).sorted().toList());
            serializerObserver=this;
            evidence.put("scope","Actual client GUI2/settings acknowledgement/one paid "+(titan?"Titan":"Standard")+" Gaster, physical ordinary jump/one paid horizontal aerial dodge against a real native arrow/natural landing/eleven rendered images with original HUD input and paid combat display/reopen on a verified original native copy. "+(titan?"Original controlled Advanced history, not earned Titan mastery. ":"")+"Controlled vanilla visual target and arrow; no earned level, Job/trial, full integration, flight/hover or complete Sans proof.");
            NeoForge.EVENT_BUS.addListener(this::observeJump);
            NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::beginFrame);NeoForge.EVENT_BUS.addListener(this::render);
            schedule();report("running",null);
        }catch(Exception failure){throw new IllegalStateException("Cannot initialize isolated Sans client proof",failure);}
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    private boolean visibleInputTarget(){
        var target=mc.level.getEntity(visualEntityId);
        return target instanceof net.minecraft.world.entity.monster.Husk husk && husk.isAlive()
                &&husk.getUUID().toString().equals(evidence.get("controlled_visual_target"))&&mc.player.hasLineOfSight(husk);
    }
    private boolean readyForPrimary(){
        if(precastFrames.size()!=8||frames-precastFrames.getLast().renderFrame()>1
                ||ticks-precastFrames.getLast().clientTick()>2
                ||precastFrames.stream().mapToLong(PrecastFrame::postToPostNanos).average().orElseThrow()>80_000_000)return false;
        var inputState=physicalInputObservation();
        if(!Boolean.TRUE.equals(inputState.get("window_active"))||!Boolean.TRUE.equals(inputState.get("production_current"))
                ||Boolean.TRUE.equals(inputState.get("primary_suppressed")))return false;
        return true;
    }
    private void waitFor(String name,BooleanSupplier condition){steps.add(new Step(name,condition));}
    private void action(String name,Runnable action){waitFor(name,()->{action.run();return true;});}
    private void delay(String name,int count){int[] start={-1};waitFor(name,()->{if(start[0]<0)start[0]=ticks;return ticks-start[0]>=count;});}
    // Several client ticks can share one render iteration. Physical X events
    // must cross actual GLFW polls before testing focus or releasing a chord.
    private void nativePolls(String name,int count){int[] start={-1};waitFor(name,()->{if(start[0]<0)start[0]=frames;return frames-start[0]>=count;});}
    private void server(String name,Function<ServerPlayer,Boolean> operation){
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean(){
                if(pending==null){var server=mc.getSingleplayerServer();require(server!=null,"Actual integrated server required");
                    pending=server.submit(()->{var p=server.getPlayerList().getPlayer(owner);require(p!=null&&p.isAlive()&&p.connection.player==p,"Actual original living listener/body required");return operation.apply(p);});return false;}
                if(!pending.isDone())return false;boolean result=pending.join();pending=null;return result;
            }
        }
        waitFor(name,new Poll());
    }
    private MonarchControlStatePacket.State state(){
        try{
            var field=MonarchInputClient.class.getDeclaredField("state");field.setAccessible(true);
            var value=(MonarchControlStatePacket.State)field.get(null);
            return value!=null&&value.owner().equals(owner)&&value.status()==MonarchControlStatePacket.Status.READY?value:null;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original client state API changed",failure);}
    }
    private RangedPreferences preferences(){
        try{var value=state();return value==null?null:RangedPreferences.decode(TagParser.parseTag(value.settings())).orElse(null);}
        catch(Exception failure){throw new IllegalStateException("Actual received settings are malformed",failure);}
    }
    private Sample sample(ServerPlayer p){
        var nativeState=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
        return new Sample(p.getUUID(),System.identityHashCode(p),p.tickCount,HunterMana.current(p),HunterMana.maximum(p),FamilyConstructs.count(p),
                nativeState.Level,nativeState.JOB,nativeState.SkillPoints,nativeState.Plist,preferences.revision(),preferences.gaster().quantity(),preferences.gaster().type().name(),preferences.automaticDodge(),observationSequence=Math.incrementExact(observationSequence));
    }
    // The two pinned original native serializers differ only in one leading
    // sentinel. Preserve raw observations; never rewrite the native capability.
    private static boolean sameNativeSkillFormatting(String a,String b){
        return a.equals(b)||a.equals("."+b)||b.equals("."+a);
    }
    private void menu(){require(mc.getConnection()!=null,"Actual client connection required");mc.getConnection().sendCommand("huntersans menu");}
    private boolean settingsOpened(){
        if(mc.screen instanceof RangedSettingsScreen)return true;
        // An original delayed native welcome can legitimately replace the
        // first menu or cause its normal client-open guard to refuse it. Let
        // nativeWelcome physically dismiss that screen, then request the
        // original command again. Never clear screens or bypass its guard.
        if(mc.screen==null&&mc.getOverlay()==null&&ticks-menuRequestedAt>=20&&menuRequests<8){
            menu();menuRequestedAt=ticks;menuRequests++;evidence.put("ordinary_menu_command_requests",menuRequests);
        }
        return false;
    }
    private void open(){opening=true;mc.createWorldOpenFlows().openWorld("world",()->fail(new IllegalStateException("Normal verified-copy world open failed")));}
    private boolean nativeWelcome(){
        if(mc.screen==null||input==null||mc.player==null||!mc.player.getUUID().equals(owner)||confirmedScreens.contains(mc.screen))return false;
        String type=mc.screen.getClass().getName();
        boolean sls=type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if(!sls&&!type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen"))return false;
        require(confirmedScreens.size()<8,"Verified-copy welcome count exceeded its bound");
        // Exact original pinned SLS/Society mouseClicked layouts, both also
        // observed in retained real failure frames. Their LATER buttons call
        // postponeForSession(); no prompt/config setter or menu-guard bypass.
        int panel=Math.min(sls?590:560,mc.screen.width-36),height=Math.min(sls?318:300,mc.screen.height-36);
        int left=(mc.screen.width-panel)/2,top=(mc.screen.height-height)/2,button=(panel-44-16)/3;
        require(button>=60&&height>=200,"Original native welcome must fit this actual framebuffer");
        double x=left+14+button+8+button/2.0,y=top+height-42+13;
        evidence.put("verified_copy_confirmation_"+confirmedScreens.size(),Map.of("screen",mc.screen.getClass().getName(),"title",mc.screen.getTitle().getString(),
                "actual_button","LATER","client_tick",ticks,"native_gui_x",x,"native_gui_y",y));
        confirmedScreens.add(mc.screen);input.close();input.click(x,y);return true;
    }
    /** Actual GLFW/production-owner reads only; never presses a binding,
     * fabricates intent, changes focus flags or bypasses native input gates. */
    private Map<String,Object> physicalInputObservation(){
        try{
            var row=new LinkedHashMap<String,Object>();long window=mc.getWindow().getWindow();
            row.put("client_tick",ticks);row.put("window_active",mc.isWindowActive());
            row.put("native_screen",mc.screen==null?"none":mc.screen.getClass().getName());
            row.put("native_overlay",mc.getOverlay()==null?"none":mc.getOverlay().getClass().getName());
            row.put("glfw_scancode",GLFW.glfwGetKeyScancode(GLFW.GLFW_KEY_F13));
            row.put("glfw_down",GLFW.glfwGetKey(window,GLFW.GLFW_KEY_F13)==GLFW.GLFW_PRESS);
            row.put("mapping_down",MonarchKeyBindings.mapping(MonarchInputArbiter.Action.PRIMARY_CAST).isDown());
            var current=MonarchInputClient.class.getDeclaredMethod("current");current.setAccessible(true);row.put("production_current",current.invoke(null));
            var sequence=MonarchInputClient.class.getDeclaredField("sequence");sequence.setAccessible(true);row.put("production_sequence",sequence.getLong(null));
            var field=MonarchInputClient.class.getDeclaredField("arbiter");field.setAccessible(true);var arbiter=field.get(null);
            var active=MonarchInputArbiter.class.getDeclaredField("active");active.setAccessible(true);
            row.put("primary_active",((Map<?,?>)active.get(arbiter)).containsKey(MonarchInputArbiter.Action.PRIMARY_CAST));
            var suppressed=MonarchInputArbiter.class.getDeclaredField("suppressed");suppressed.setAccessible(true);
            row.put("primary_suppressed",((Set<?>)suppressed.get(arbiter)).contains(MonarchInputArbiter.Action.PRIMARY_CAST));return row;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original physical input owner API changed",failure);}
    }
    private boolean worldConfirmation(){
        if(!opening||mc.screen==null||input==null||confirmedScreens.contains(mc.screen))return false;
        String key=null;
        if(mc.screen instanceof BackupConfirmScreen)key="selectWorld.backupJoinSkipButton";
        else if(mc.screen instanceof ConfirmScreen&&(mc.screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                ||mc.screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title"))))key="gui.yes";
        if(key==null)return false;
        require(confirmedScreens.size()<8,"Verified-copy confirmation count exceeded its bound");
        var label=Component.translatable(key).getString();
        var button=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b->b.active&&b.visible&&b.getMessage().getString().equals(label)).findFirst().orElseThrow();
        evidence.put("verified_copy_confirmation_"+confirmedScreens.size(),Map.of("screen",mc.screen.getClass().getName(),"title",mc.screen.getTitle().getString(),"actual_button",label,"client_tick",ticks));
        confirmedScreens.add(mc.screen);input.click(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0);return true;
    }
    private void screen(){
        require(mc.screen instanceof RangedSettingsScreen,"Production Sans settings screen required");
        require(mc.getWindow().getWidth()==1280&&mc.getWindow().getHeight()==720&&mc.getWindow().getGuiScale()==2
                &&mc.screen.width==640&&mc.screen.height==360,"Actual GUI2 native framebuffer/scaled bounds required");
    }
    private void click(AbstractWidget widget){screen();require(widget.active&&widget.visible,"Original widget must be enabled and visible");
        require(widget.getX()>=0&&widget.getY()>=0&&widget.getX()+widget.getWidth()<=mc.screen.width&&widget.getY()+widget.getHeight()<=mc.screen.height,"Widget is outside actual GUI2 bounds");
        input.click(widget.getX()+widget.getWidth()/2.0,widget.getY()+widget.getHeight()/2.0);
    }
    private boolean hudEditor(){return mc.screen!=null&&mc.screen.getClass().getName().equals("com.huntersandgates.families.sans.client.ranged.RangedHudEditorScreen");}
    private Path hudFile(){return RangedPresentationConfig.file();}
    private RangedPresentationPreferences.Hud layout(){
        try{
            var current=RangedPresentationConfig.get();
            if(Files.exists(hudFile()))require(RangedPresentationConfig.decode(Files.readString(hudFile())).equals(current),"Saved preferences differ from the actual controller");
            return current.hud();
        }catch(java.io.IOException failure){throw new IllegalStateException(failure);}
    }
    private void hudButton(Component label){
        require(hudEditor()||mc.screen instanceof RangedPresentationSettingsScreen,"Actual presentation controls required");var b=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button->button.active&&button.visible&&button.getMessage().getString().equals(label.getString())).findFirst().orElseThrow();
        input.click(b.getX()+b.getWidth()/2.0,b.getY()+b.getHeight()/2.0);
    }
    private void tab(int index){screen();var buttons=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();require(buttons.size()>index,"Original tab widget absent");click(buttons.get(index));}
    private void capture(String name){steps.add(new Step("capture "+name,()->{
        if(capture==null&&!captures.containsKey(name)&&!pendingCaptures.contains(name)){capture=name;capturePhase=null;captureAfter=frames+3;}
        return captures.containsKey(name);
    }));}
    private void phase(String name,RangedBlasterFrame.Phase phase){steps.add(new Step("render "+name,()->{
        if(!captures.containsKey(name)){if(!pendingCaptures.contains(name)){capture=name;capturePhase=phase;captureAfter=frames;}return false;}return true;
    }));}
    private RangedGasterController visibleSource(){
        if(mc.level==null||mc.player==null)return null;
        return mc.level.getEntitiesOfClass(RangedGasterController.class,mc.player.getBoundingBox().inflate(64),
                body->body.renderAdmitted()&&body.visualOwner().filter(owner::equals).isPresent()&&body.frame().isPresent()).stream().findFirst().orElse(null);
    }
    private void schedule(){
        waitFor("normal title screen",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("open original copied world",()->{input=new SansNativeClientInput(mc);input.focus();open();});
        waitFor("actual client original owner and received READY",()->mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&state()!=null&&preferences()!=null);
        action("record first actual input nonce",()->{opening=false;firstNonce=state().session();beforeSettings=preferences();evidence.put("first_nonce",firstNonce.toString());});
        server("wait for original natural mana recovery and idle sources",p->{before=sample(p);
            if(before.mana()!=before.maximum()||before.sources()!=0)return false;
            associationBody(p,"association_before");return true;});
        action("request production settings by normal client command",()->{menu();menuRequestedAt=ticks;menuRequests=1;});
        waitFor("production settings visible",this::settingsOpened);
        server("observe original custody before optional automatic dodge choice",p->{dodgeSettingBefore=sample(p);observeSettings=true;return true;});
        action("open original Resources page for automatic dodge choice",()->{if(!dodgeSettingBefore.automaticDodge())tab(3);});
        waitFor("actual Resources page selected when an edit is needed",()->{if(dodgeSettingBefore.automaticDodge())return true;screen();var buttons=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();return !buttons.get(3).active&&buttons.getFirst().active;});
        waitFor("enable automatic dodge through original native button only when disabled",()->{
            if(dodgeSettingBefore.automaticDodge())return true;
            screen();var choices=preferences();if(choices==null)return false;
            if(choices.automaticDodge())return choices.revision()==dodgeSettingBefore.revision()+dodgeSettingClicks;
            if(choices.revision()!=dodgeSettingBefore.revision()+dodgeSettingClicks||dodgeSettingClicks!=0)return false;
            var reserve=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
            var button=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b->b.getY()==reserve.getY()+23&&b.getX()==reserve.getX()).findFirst().orElseThrow();
            if(!button.active)return false;click(button);dodgeSettingClicks++;return false;
        });
        server("original dodge choice preserves resources skills and progression",p->{
            var actual=sample(p);evidence.put("automatic_dodge_choice_preflight",dodgeSettingBefore);
            // An already-enabled preference issued NO edit. Keep its early
            // preflight verbatim, then record one current no-edit observation.
            // Native login formatter changes in that untouched window are not
            // a real settings transaction or permission to rewrite a skill.
            var editBefore=dodgeSettingClicks==0?actual:dodgeSettingBefore;
            evidence.put("automatic_dodge_setting_edit",Map.of("actual_before",editBefore,"actual_after",actual,"actual_native_ui_clicks",dodgeSettingClicks,"no_setting_edit",dodgeSettingClicks==0));
            require(dodgeSettingClicks==(dodgeSettingBefore.automaticDodge()?0:1)
                    &&actual.automaticDodge()&&actual.revision()==editBefore.revision()+dodgeSettingClicks
                    &&actual.owner().equals(editBefore.owner())&&actual.body()==editBefore.body()
                    &&actual.mana()==editBefore.mana()&&actual.maximum()==editBefore.maximum()&&actual.sources()==editBefore.sources()
                    &&actual.level()==editBefore.level()&&actual.job()==editBefore.job()&&actual.points()==editBefore.points()
                    &&observedSettingsFormat(editBefore,actual)&&actual.quantity()==editBefore.quantity()&&actual.blasterType().equals(editBefore.blasterType()),
                    "A native automatic dodge preference cannot grant skills resources or progression");before=actual;return true;
        });
        action("return to original Gaster page after dodge choice",()->{if(dodgeSettingClicks>0)tab(0);});
        waitFor("actual Gaster page before type and quantity",()->{screen();var buttons=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();return !buttons.getFirst().active&&buttons.get(3).active;});
        action("record original post-dodge quantity baseline",()->beforeSettings=preferences());
        server("record native custody before local HUD controls",p->{hudCustodyBefore=sample(p);return true;});
        action("open actual General controls",()->tab(3));
        nativePolls("poll General controls",2);
        action("open original HUD editor through real settings button",()->{
            hudLayoutBefore=layout();
            var label=Component.translatable("gui.huntersgates.sans.settings.open_presentation").getString();
            var b=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(button->button.getMessage().getString().equals(label)).findFirst().orElseThrow();click(b);
        });
        waitFor("presentation controls ready",()->mc.screen instanceof RangedPresentationSettingsScreen);
        action("check original clean local display",()->require(layout().visible()&&layout().autoHide(),"Fresh client requires original visible auto-hide settings"));
        action("open HUD layout editor",()->hudButton(Component.translatable("gui.huntersgates.sans.presentation.move")));
        waitFor("actual HUD editor native screen",this::hudEditor);
        action("begin real HUD drag inside actual card",()->{
            var l=layout();require(l.visible(),"Original UI must save optional enabled display");
            var box=RangedHudClient.bounds(mc.screen.width,mc.screen.height,l);
            hudDragX=box.x()+20;hudDragY=box.y()+15;
            input.move(hudDragX,hudDragY);input.mouseDown();
        });
        nativePolls("poll actual held mouse over HUD card",1);
        action("drag existing display through native mouse movement",()->input.move(hudDragX-40,hudDragY+20));
        nativePolls("poll original native HUD drag",2);
        action("release actual display drag",()->input.mouseUp());nativePolls("poll local HUD drag save",1);
        action("preserve actual saved local HUD layout",()->{try{
            hudLayoutAfter=layout();require(hudLayoutAfter.visible()&&hudLayoutAfter.x()<hudLayoutBefore.x()&&hudLayoutAfter.y()>hudLayoutBefore.y()
                    &&hudLayoutAfter.scale()==hudLayoutBefore.scale()&&hudLayoutAfter.opacity()==hudLayoutBefore.opacity()&&hudLayoutAfter.autoHide()==hudLayoutBefore.autoHide(),"Actual native drag must change only local position");
            hudSavedSha=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(hudFile())));
            evidence.put("hud_layout_edit",Map.of("before",hudLayoutBefore,"after",hudLayoutAfter,"saved_sha256",hudSavedSha,"actual_native_drag",true));
        }catch(Exception failure){throw new IllegalStateException(failure);}});
        capture("hud-editor");
        action("close local HUD editor by its actual Done button",()->hudButton(Component.translatable("gui.done")));
        waitFor("presentation controls after drag",()->mc.screen instanceof RangedPresentationSettingsScreen);
        action("close actual presentation controls",()->hudButton(Component.translatable("gui.done")));
        waitFor("same original settings after local HUD controls",()->mc.screen instanceof RangedSettingsScreen);
        action("restore original Gaster tab",()->tab(0));
        nativePolls("poll return to Gaster",2);
        server("local HUD controls cannot change native custody",p->{var actual=sample(p);
            evidence.put("hud_native_custody_before",hudCustodyBefore);evidence.put("hud_native_custody_after",actual);
            require(actual.owner().equals(hudCustodyBefore.owner())&&actual.body()==hudCustodyBefore.body()&&actual.mana()==hudCustodyBefore.mana()&&actual.maximum()==hudCustodyBefore.maximum()
                    &&actual.sources()==hudCustodyBefore.sources()&&actual.level()==hudCustodyBefore.level()&&actual.job()==hudCustodyBefore.job()&&actual.points()==hudCustodyBefore.points()
                    &&observedSettingsFormat(hudCustodyBefore,actual)&&actual.revision()==hudCustodyBefore.revision()&&actual.quantity()==hudCustodyBefore.quantity()
                    &&actual.blasterType().equals(hudCustodyBefore.blasterType())&&actual.automaticDodge()==hudCustodyBefore.automaticDodge(),"Optional local HUD edits cannot grant or change native gameplay state");return true;});
        if(titan){
            server("observe original custody before native Titan type edit",p->{titanTypeBefore=sample(p);return true;});
            waitFor("select Titan through actual native type button",()->{
                screen();var choices=preferences();if(choices==null)return false;
                if(choices.gaster().type()==RangedPreferences.BlasterType.TITAN)return true;
                if(choices.revision()!=titanTypeBefore.revision()+titanTypeClicks)return false;
                require(titanTypeClicks<3,"Original native type cycle must reach Titan within its finite choices");
                var quantity=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
                var button=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(b->b.getY()==quantity.getY()-23&&b.getX()==quantity.getX()).findFirst().orElseThrow();
                if(!button.active)return false;
                click(button);titanTypeClicks++;return false;
            });
            waitFor("actual native Titan selection acknowledged",()->preferences()!=null&&preferences().gaster().type()==RangedPreferences.BlasterType.TITAN
                    &&preferences().revision()==titanTypeBefore.revision()+titanTypeClicks);
            server("native Titan type edit preserves actual progression and resources",p->{
                var actual=sample(p);var type=RangedPreferencesStore.read(p).preferences().orElseThrow().gaster().type();
                evidence.put("titan_type_edit",Map.of("actual_before",titanTypeBefore,"actual_after",actual,"actual_native_ui_clicks",titanTypeClicks,"actual_native_type",type.name()));
                require(type==RangedPreferences.BlasterType.TITAN&&actual.revision()==titanTypeBefore.revision()+titanTypeClicks
                        &&actual.owner().equals(titanTypeBefore.owner())&&actual.body()==titanTypeBefore.body()&&actual.mana()==titanTypeBefore.mana()
                        &&actual.maximum()==titanTypeBefore.maximum()&&actual.sources()==titanTypeBefore.sources()&&actual.level()==titanTypeBefore.level()
                        &&actual.job()==titanTypeBefore.job()&&actual.points()==titanTypeBefore.points()&&observedSettingsFormat(titanTypeBefore,actual)
                        &&actual.quantity()==titanTypeBefore.quantity(),"A real Titan type setting cannot grant resources, source or progression");
                before=actual;return true;
            });
            action("record actual post-type quantity-edit baseline",()->beforeSettings=preferences());
        }
        action("validate GUI2 production widgets",()->{screen();evidence.put("before_settings",before);evidence.put("framebuffer",List.of(1280,720));evidence.put("scaled",List.of(640,360));evidence.put("gui_scale",2);});
        capture("settings-gaster");
        action("open native Bones tab",()->tab(1));delay("allow Bones native UI event",2);capture("settings-bones");
        action("open native Gravity tab",()->tab(2));delay("allow Gravity native UI event",2);capture("settings-gravity");
        action("open native Resources tab",()->tab(3));delay("allow Resources native UI event",2);capture("settings-resources");
        action("return to native Gaster tab",()->tab(0));
        waitFor("actual Gaster tab selected",()->{screen();var buttons=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).toList();return !buttons.getFirst().active&&buttons.get(3).active;});
        nativePolls("allow Gaster native rendering and input poll",1);
        action("focus actual quantity field with native X11",()->{
            screen();var fields=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();require(fields.size()>=2,"Original quantity/output fields required");click(fields.getFirst());
        });
        waitFor("original quantity EditBox has native focus",()->{screen();return mc.isWindowActive()&&mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow().isFocused();});
        action("hold native select-all control",()->input.down("Control_L"));nativePolls("poll actual held Control",1);
        action("hold native select-all A",()->input.down("a"));nativePolls("poll actual select-all chord",1);
        action("release actual select-all chord",()->{input.up("a");input.up("Control_L");});nativePolls("poll actual chord release",1);
        action("edit actual quantity field with native X11",()->input.number("1"));nativePolls("allow actual numeric input",1);
        action("click quantity Save with native X11",()->{
            screen();var box=mc.screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
            require(box.getValue().equals("1"),"Native numeric input did not reach original EditBox");
            var save=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getY()==box.getY()&&b.getX()>box.getX()+box.getWidth()).findFirst().orElseThrow();click(save);
        });
        waitFor("actual server revision acknowledged",()->preferences()!=null&&preferences().revision()==beforeSettings.revision()+1&&preferences().gaster().quantity()==1);
        server("settings edit cannot grant resource/source or progression",p->{after=sample(p);
            // Preserve the exact assertion-time native snapshot even when
            // custody fails. A later ordinary world save can differ from the
            // value which actually caused rejection and cannot replace it.
            evidence.put("settings_custody_actual_before",before);evidence.put("settings_custody_actual_after",after);
            require(after.mana()==before.mana()&&after.maximum()==before.maximum()&&after.sources()==before.sources()
                    &&after.level()==before.level()&&after.job()==before.job()&&after.points()==before.points()&&observedSettingsFormat(before,after)
                    &&after.revision()==before.revision()+1&&after.quantity()==1&&after.blasterType().equals(before.blasterType()),"Original settings acknowledgement changed gameplay custody");evidence.put("after_settings",after);observeSettings=false;return true;});
        capture("settings-saved");
        action("close settings normally",()->mc.screen.onClose());
        waitFor("actual gameplay unobstructed after native welcome",()->mc.screen==null&&mc.getOverlay()==null);
        delay("physical input unsuppressed after menu",3);
        waitFor("actual owner HUD packet hides during idle native gameplay",()->{
            var packet=Optional.ofNullable(RangedHudClient.observation()).orElse(null);if(packet==null||packet.activity()||packet!=lastRenderedHud)return false;
            require(packet.owner().equals(owner)&&packet.session().equals(firstNonce)&&layout().autoHide()
                    &&Optional.ofNullable(hudDraw).isEmpty(),"Actual optional auto-hide must suppress the idle display");
            evidence.put("idle_activity",packet.activity());evidence.put("hud_idle_original_packet",packet);evidence.put("hud_idle_auto_hidden",true);return true;
        });
        if(associationReceipt!=null)action("Association maximum visible in native HUD",()->checkDisplayedMana("mana_before_cast",before.maximum()));
        action("ordinary client third person camera",()->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(0);});
        action("focus actual native gameplay",()->input.focus());delay("allow original native focus event",3);
        waitFor("production focused input is ready",()->{var observed=physicalInputObservation();return Boolean.TRUE.equals(observed.get("window_active"))&&Boolean.TRUE.equals(observed.get("production_current"))&&!Boolean.TRUE.equals(observed.get("primary_suppressed"));});
        action("begin actual world and camera frame readiness observation",()->{precastFrames.clear();watchPrecastFrames=true;});
        waitFor("actual world and camera frames settle before one paid cast",()->{
            if(precastFrames.size()!=8)return false;
            var rows=List.copyOf(precastFrames);
            if(frames-rows.getLast().renderFrame()>1||rows.stream().mapToLong(PrecastFrame::postToPostNanos).average().orElseThrow()>80_000_000)return false;
            evidence.put("actual_precast_world_frames",rows);evidence.put("precast_readiness_scope","Eight actual unobstructed original world/camera frames before arming the original root observer; no fake model/source/cast, phase/tick delay or timeout/FPS/resolution/quality change.");return true;
        });
        // Wait for the world and camera first. A real mob can be hit by
        // somebody else while the renderer warms up. Spawn exactly once.
        server("create only owned controlled vanilla visual target",p->{
            require(HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get("gaster_blaster").name()),"Only original already learned Gaster may render");
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")!=0||HunterMana.current(p)!=HunterMana.maximum(p))return false;
            var at=p.position().add(0,0,6);var target=EntityType.HUSK.create(p.serverLevel());require(target!=null,"Vanilla visual target required");target.setPos(at);target.setNoAi(true);
            // This visual-only body may spawn over an open edge of the arena.
            // Keep it in the original sight line without changing the player,
            // real mastery opponent, world blocks, targeting or native damage.
            target.setNoGravity(true);target.setPersistenceRequired();
            // The ordinary open-air spawn can receive unrelated native hits
            // before F13. Give only this single visual fixture a larger initial
            // health pool. No immunity, healing, replacement or target lock.
            if(!titan&&associationReceipt==null){
                var health=Objects.requireNonNull(target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH));
                health.setBaseValue(500);target.setHealth(target.getMaxHealth());
                require(target.getHealth()==500&&!target.isInvulnerable(),"Damageable Standard visual fixture required");
            }
            evidence.put("visual_initial_health",target.getHealth());
            evidence.put("visual_spawn",at);evidence.put("visual_spawn_tick",p.server.getTickCount());
            require(p.serverLevel().hasChunkAt(target.blockPosition())&&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),target,target.getBoundingBox())&&p.hasLineOfSight(target),"Original visual scene must already have loaded clear geometry");
            require(p.serverLevel().addFreshEntity(target),"Native vanilla target registration required");evidence.put("controlled_visual_target",target.getUUID().toString());
            visualEntityId=target.getId();
            return true;
        });
        // Spawning the target can trigger model and chunk work after the
        // camera settles. Require a fresh full window with that same body
        // visible before opening the single, unextended payment observer.
        waitFor("track the original visible target before arming",()->{
            if(!visibleInputTarget())return false;
            precastFrames.clear();
            evidence.put("target_ready_frame",frames);
            return true;
        });
        waitFor("settle original target and camera before receipt",()->{
            if(!visibleInputTarget()){
                precastFrames.clear();
                return false;
            }
            if(!readyForPrimary())return false;
            evidence.put("target_frames_before_arm",List.copyOf(precastFrames));
            return true;
        });
        server("arm original receipt after actual scene readiness",p->{
            require(HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get("gaster_blaster").name())&&PowerEvolution.canUse(p,PowerCatalog.get().abilities().get("gaster_blaster")),"Original learned native root must still be available after actual frame readiness");
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")!=0||HunterMana.current(p)!=HunterMana.maximum(p)||FamilyConstructs.count(p)!=0)return false;
            var visual=p.serverLevel().getEntity(UUID.fromString((String)evidence.get("controlled_visual_target")));
            evidence.put("visual_server_at_arm",visual==null?"absent":Map.of("alive",visual.isAlive(),
                    "position",visual.position(),"visible",p.hasLineOfSight(visual),"tick",p.server.getTickCount()));
            require(visual!=null&&visual.isAlive()&&p.hasLineOfSight(visual)
                    &&visual.position().distanceToSqr((Vec3)evidence.get("visual_spawn"))<.0001,
                    "Actual original visual target must still be present and visible at input");
            require(visualEntityId==visual.getId(),"Original tracked body retained until arming");
            evidence.put("visual_at_input",visual.position());
            before=sample(p);evidence.put("before_input",before);receiptArmedAt=p.server.getTickCount();
            subscription=NativeCastCommits.observe(p,200,r->{
                require(r.abilityId().equals("gaster_blaster")&&r.actorId().equals(owner)&&r.paidAmount()>0&&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA,"Actual original learned player-mana Gaster receipt required");
                require(!titan||r.paidAmount()==originalTitanPrice,"Actual graphical Titan must pay the same native workload price as its original verified Advanced journey");
                double bank=HunterMana.current(p);require(bank==before.mana()-r.paidAmount(),"Actual original native entry debit must match one receipt");
                receipts.add(Map.of("event",r.eventId().toString(),"source_ability",r.abilityId(),"actor",r.actorId().toString(),"paid",r.paidAmount(),"bank_before",before.mana(),"bank_after",bank,"native_tick",r.tick()));
            }).orElseThrow();return true;
        });
        waitFor("press actual default primary F13",()->{
            // Focus and server observer installation can outlast the first
            // window of rendered frames. Check the current window at keydown.
            int elapsed=mc.getSingleplayerServer().getTickCount()-receiptArmedAt;
            require(receiptArmedAt>=0&&elapsed>=0&&elapsed<200,"Original Gaster receipt observer expired before keydown");
            if(!readyForPrimary())return false;
            // A native target can disappear while waiting for camera readiness.
            // Require the actual tracked client body at this single gesture.
            var visual=mc.level.getEntity(visualEntityId);
            if(!(visual instanceof net.minecraft.world.entity.monster.Husk husk))return false;
            require(husk.getUUID().toString().equals(evidence.get("controlled_visual_target"))&&husk.isAlive(),
                    "The original visual target must survive to the one physical cast");
            if(!mc.player.hasLineOfSight(husk))return false;
            evidence.put("visual_at_keydown",Map.of("id",husk.getUUID().toString(),"health",husk.getHealth(),
                    "position",husk.position(),"server_ticks_since_armed",elapsed));
            evidence.put("precast_frames_at_keydown",List.copyOf(precastFrames));watchPrecastFrames=false;
            beforePoseFrame=com.huntersandgates.families.sans.client.SansCastClient.frame();
            evidence.put("native_pose_frame_before_input",beforePoseFrame);
            require(mc.screen==null&&mc.getOverlay()==null,"Original gameplay must be unobstructed before physical casting; no menu guard bypass");
            require(MonarchKeyBindings.mapping(MonarchInputArbiter.Action.PRIMARY_CAST).saveString().equals("key.keyboard.f13"),"Original rebindable primary mapping must match tested native input");
            var before=physicalInputObservation();sequenceBeforePhysicalInput=((Number)before.get("production_sequence")).longValue();evidence.put("before_physical_input",before);
            watchGasterFrames=true;primaryPressedAt=System.nanoTime();input.down("F13");holdStarted=ticks;
            evidence.put("input_press_client_tick",ticks);evidence.put("input_press_native_screen","none");return true;});
        waitFor("actual GLFW key and original primary intent",()->{
            var observed=physicalInputObservation();if(physicalPolls.size()<8)physicalPolls.add(observed);evidence.put("physical_primary_polls",physicalPolls);
            boolean accepted=Boolean.TRUE.equals(observed.get("glfw_down"))&&Boolean.TRUE.equals(observed.get("primary_active"))
                    &&((Number)observed.get("production_sequence")).longValue()>sequenceBeforePhysicalInput;
            if(accepted){evidence.put("actual_glfw_primary_press_observed",true);evidence.put("actual_native_primary_intent_observed",true);}return accepted;
        });
        waitFor("hold physical key across two client polls",()->ticks-holdStarted>=2);
        action("release actual primary F13",()->{input.up("F13");evidence.put("input_release_client_tick",ticks);});
        phase("gaster-charging",RangedBlasterFrame.Phase.CHARGING);
        phase("gaster-firing",RangedBlasterFrame.Phase.FIRING);
        waitFor("actual optional HUD rendered during the same original paid source",()->captures.containsKey("hud-combat"));
        waitFor("verify the real caster moved the aiming arm after physical input",()->{
            var draw=com.huntersandgates.families.sans.client.SansCastClient.lastDraw(owner).orElse(null);
            var motion=com.huntersandgates.families.sans.client.SansCastClient.motion(owner).orElse(null);
            if(draw!=null)evidence.put("native_paid_aim_draw",draw);
            if(motion!=null)evidence.put("native_paid_aim_motion",motion);
            // Two client ticks can run inside a single render. Only wait while
            // this original paid gesture is still playing. Never replay it.
            if((motion==null||motion.frames()<2)&&mc.player!=null
                    &&com.huntersandgates.families.sans.client.SansCastClient.active(mc.player))return false;
            require(draw!=null&&motion!=null&&draw.frame()>beforePoseFrame&&draw.generation()==motion.generation()
                    &&draw.source().equals("gaster_blaster")&&draw.gesture()==com.huntersandgates.families.sans.SansCastGesture.AIM
                    &&draw.otherPartsUntouched()&&motion.frames()>=2&&Float.isFinite(motion.maximumHandChange())&&motion.maximumHandChange()>0
                    &&(draw.renderer().equals("native_humanoid")||draw.renderer().equals("epicfight_native")),
                    "Actual paid Gaster needs its own changing arm pose on the rendered owner");
            return true;
        });
        server("finish paid source under original native lifetime",p->{if(FamilyConstructs.count(p)!=0)return false;
            require(receipts.size()==1,"One physical gesture must have exactly one actual original native root receipt");subscription.close();evidence.put("receipts",List.copyOf(receipts));
            afterCombat=sample(p);
            var originalSkills=Arrays.stream(after.learned().split("[.,]")).filter(n->!n.isBlank()).toList();
            require(afterCombat.revision()==after.revision()&&afterCombat.quantity()==1&&afterCombat.job()==after.job()&&afterCombat.blasterType().equals(after.blasterType())
                    &&HunterSkills.learned(p).containsAll(originalSkills),"Paid visual casting cannot erase original skills, edit settings or claim a Job");
            evidence.put("after_paid_visual_native_save_baseline",afterCombat);nativeBetweenActionSamples.clear();observeBetweenActions=true;return true;});
        server("arm original paid airborne dodge without granting anything",p->{
            // Match this variant's ORIGINAL native seed, not a granted or
            // substituted canonical root. The production dispatcher already
            // accepts these two learned aliases through one shared admission.
            aerialLearnedRoot=titan?"sans_instinctive_dodge":"sans_emergency_shortcut";
            var originalAbility=PowerCatalog.get().abilities().get(aerialLearnedRoot);
            require(RangedLegacyRoutes.route(aerialLearnedRoot).orElseThrow().destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION
                    &&HunterSkills.hasLearned(p,originalAbility.name())&&PowerEvolution.canUse(p,originalAbility)
                    &&RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge(),"Original variant's already learned available evasion root and saved automatic dodge must authorize aerial proof");
            evidence.put("aerial_original_learned_root",Map.of("id",aerialLearnedRoot,"native_name",originalAbility.name(),"actual_learned",true,"actual_native_available",true));
            if(!p.onGround()||FamilyConstructs.count(p)!=0||AbilityCooldowns.remainingTicks(p,"huntersgates",aerialLearnedRoot)!=0||AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")!=0
                    ||HunterMana.current(p)!=HunterMana.maximum(p))return false;
            require(!p.isNoGravity()&&!p.noPhysics&&!p.getAbilities().flying&&!p.isInvulnerable()&&!p.isCreative()&&!p.isSpectator()&&p.invulnerableTime==0,"Ordinary original native player physics/damage required");
            // Native JobSkillManager.syncJobSkills can strip a leading
            // sentinel every 40 ticks. Observe it in the existing strictly
            // audited inter-action window, never normalize the action samples.
            // Start only once. Keep the same deadline, raw comparison and
            // observer live across the entire physical jump and landing.
            // The original serializer runs on the body clock. Server uptime
            // has a different origin after the initial integrated join.
            int phase=Math.floorMod(p.tickCount,40);
            // The second writer has a per-body offset. Use the original
            // observed serialization and current native list, never a guessed
            // restoration tick. Keep the same input window and raw equality.
            if(phase<6||phase>13)return false;
            boolean restores=classSerializations.stream().anyMatch(tx->
                    tx.after().owner().equals(p.getUUID())&&tx.after().body()==System.identityHashCode(p)
                    &&sameSerializerCustody(tx.before(),tx.after())
                    &&tx.after().learned().equals("."+tx.before().learned()));
            if(restores&&!sample(p).learned().startsWith("."))return false;
            evidence.put("aerial_waited_for_native_restoration",restores);
            evidence.put("aerial_start_phase",phase);
            evidence.put("aerial_server_phase",Math.floorMod(p.server.getTickCount(),40));
            nativeAerialSamples.clear();observeAerialCustody=true;
            beforeAerial=sample(p);aerialHealth=p.getHealth();aerialGroundY=p.getY();evidence.put("before_aerial",beforeAerial);evidence.put("aerial_ground_y",aerialGroundY);evidence.put("aerial_health_before",aerialHealth);
            require(beforeAerial.owner().equals(afterCombat.owner())&&beforeAerial.body()==afterCombat.body()&&beforeAerial.level()==afterCombat.level()
                    &&beforeAerial.job()==afterCombat.job()&&beforeAerial.points()==afterCombat.points()&&beforeAerial.revision()==afterCombat.revision()&&beforeAerial.quantity()==afterCombat.quantity()&&beforeAerial.blasterType().equals(afterCombat.blasterType()),
                    "Original native identity/progression/settings must remain unchanged before the next actual action");
            observeBetweenActions=false;
            require(observedBetweenActionFormat(),
                    "A removed leading sentinel requires the exact observed original serializer transaction; no raw skill rewrite/grant");
            subscription=NativeCastCommits.observe(p,120,r->{
                require(r.abilityId().equals(aerialLearnedRoot)&&r.ability()==originalAbility&&r.actorId().equals(owner)&&r.paidAmount()>0&&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA,
                        "One actual already learned original player-mana Emergency receipt required");
                require(!p.onGround()&&p.getY()>aerialGroundY+.05&&!p.isNoGravity()&&!p.noPhysics&&!p.getAbilities().flying&&!p.isInvulnerable()&&p.invulnerableTime==0&&p.getHealth()==aerialHealth,
                        "Actual native airborne body must remain ordinary and unharmed at payment");
                double bank=HunterMana.current(p);require(bank==beforeAerial.mana()-r.paidAmount(),"Actual aerial native debit must match exactly one original receipt");
                require(r.tick()==p.serverLevel().getGameTime(),"Original native receipt must retain its own world-time clock");
                var row=new LinkedHashMap<String,Object>(Map.of("event",r.eventId().toString(),"source_ability",r.abilityId(),"actor",r.actorId().toString(),"paid",r.paidAmount(),"bank_before",beforeAerial.mana(),"bank_after",bank,"native_tick",r.tick(),"native_position_at_payment",p.position(),"native_velocity_at_payment",p.getDeltaMovement()));
                row.put("native_server_tick",p.server.getTickCount());row.put("native_world_tick_at_commit",p.serverLevel().getGameTime());aerialReceipts.add(Map.copyOf(row));
            }).orElseThrow();return true;
        });
        action("press physical default Space for an ordinary jump",()->{
            require(mc.screen==null&&mc.getOverlay()==null&&mc.player.onGround()&&mc.options.keyJump.saveString().equals("key.keyboard.space"),"Actual unobstructed supported native client with its default jump key required");
            watchAerialFrames=true;jumpHeld=true;input.down("space");evidence.put("aerial_jump_press_client_tick",ticks);
        });
        server("observe actual native jump arrow and paid aerial movement",p->{
            if(aerialFailure!=null)throw new IllegalStateException("Native jump observation failed",aerialFailure);
            var moved=aerialMovement;if(moved==null)return false;
            evidence.put("aerial_original_arrow",originalArrow);
            evidence.put("aerial_latest_native_observation",paidObservation);
            evidence.put("aerial_movement",moved);evidence.put("aerial_receipts",List.copyOf(aerialReceipts));return true;
        });
        waitFor("actual paid airborne client frame",()->{
            if(captures.containsKey("aerial-dodge")){
                watchAerialFrames=false;return true;
            }
            require(pendingCaptures.contains("aerial-dodge")||!mc.player.onGround(),
                    "Original airborne frame missing before landing");
            return false;
        });
        waitFor("actual client naturally landed after physical jump",()->!jumpHeld&&mc.player.onGround()&&Math.abs(mc.player.getY()-aerialGroundY)<.001);
        server("actual original native gravity naturally lands the unharmed owner",p->{
            if(!p.onGround()||FamilyConstructs.count(p)!=0)return false;
            require(Math.abs(p.getY()-aerialGroundY)<.001&&!p.isNoGravity()&&!p.noPhysics&&!p.getAbilities().flying&&!p.isInvulnerable()&&p.invulnerableTime==0&&p.getHealth()==aerialHealth,
                    "Actual native normal gravity must naturally land the same unharmed player without hover/lift/physics grants");
            require(aerialReceipts.size()==1,"Exactly one original aerial receipt must survive natural landing");subscription.close();afterAerial=sample(p);
            evidence.put("aerial_custody_actual_before",beforeAerial);evidence.put("aerial_custody_actual_after",afterAerial);
            observeAerialCustody=false;evidence.put("native_aerial_serializer_samples",List.copyOf(nativeAerialSamples));
            evidence.put("aerial_natural_landing",Map.of("position",p.position(),"velocity",p.getDeltaMovement(),"on_ground",p.onGround(),"gravity",p.getGravity(),"no_gravity",p.isNoGravity(),"no_physics",p.noPhysics,"flying",p.getAbilities().flying,"health",p.getHealth(),"native_tick",p.server.getTickCount(),"invulnerable",p.isInvulnerable()));
            require(afterAerial.owner().equals(beforeAerial.owner())&&afterAerial.body()==beforeAerial.body()&&afterAerial.job()==beforeAerial.job()
                    &&afterAerial.revision()==beforeAerial.revision()&&afterAerial.quantity()==1&&afterAerial.level()==beforeAerial.level()
                    &&afterAerial.points()==beforeAerial.points()&&afterAerial.learned().equals(beforeAerial.learned())&&afterAerial.blasterType().equals(beforeAerial.blasterType()),"Aerial evasion cannot claim progression or rewrite native saved choices/skills");
            evidence.put("after_aerial_native_save_baseline",afterAerial);nativeIdleSaveSamples.clear();observeNativeIdle=true;return true;
        });
        server("observe original native serializer before actual save",p->{
            var transactions=List.copyOf(nativeIdleSaveSamples);if(transactions.isEmpty())return false;
            evidence.put("native_idle_before_save_samples",transactions);
            if(associationReceipt!=null)evidence.put("native_association_recovery",List.copyOf(recovered));
            var transaction=transactions.getLast();var current=transaction.after();
            for(var entry:transactions){
                var first=entry.before();var last=entry.after();
                require(first.mana()==verifiedMana(first),"Every balance change requires a native recovery observation");
                require(first.tick()==last.tick()&&first.body()==last.body()&&first.owner().equals(last.owner())
                        &&first.mana()==last.mana()&&first.maximum()==last.maximum()&&first.sources()==last.sources()
                        &&first.level()==last.level()&&first.job()==last.job()&&first.points()==last.points()
                        &&first.revision()==last.revision()&&first.quantity()==last.quantity()&&first.blasterType().equals(last.blasterType())&&first.automaticDodge()==last.automaticDodge()
                        &&(first.learned().equals(last.learned())||first.learned().equals("."+last.learned())),"Actual original native serializer may change only its leading sentinel");
            }
            require(current.owner().equals(afterAerial.owner())&&current.body()==afterAerial.body()
                    &&current.mana()==verifiedMana(current)&&current.maximum()==afterAerial.maximum()&&current.sources()==afterAerial.sources()
                    &&current.level()==afterAerial.level()&&current.job()==afterAerial.job()&&current.points()==afterAerial.points()
                    &&sameNativeSkillFormatting(current.learned(),afterAerial.learned())&&current.revision()==afterAerial.revision()
                    &&current.quantity()==afterAerial.quantity()&&current.blasterType().equals(afterAerial.blasterType())&&current.automaticDodge()==afterAerial.automaticDodge(),
                    "Actual native pre-save observation cannot grant or remove skills/resources/preferences");
            // Observe the ORIGINAL handler's actual return; no periodic client
            // polling can miss this narrow native formatter boundary.
            if(associationReceipt!=null&&current.mana()!=current.maximum())return false;
            if(current.tick()<=afterAerial.tick()||current.tick()%40!=0||current.learned().startsWith(".")||p.tickCount-current.tick()>4)return false;
            actualBeforeSave=current;observeNativeIdle=false;evidence.put("actual_native_before_save",current);evidence.put("native_before_save_poll",sample(p));return true;
        });
        action("normal disconnect and save",()->{input.close();mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("actual integrated server stopped",()->mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        action("disconnected HUD retains no current presentation",()->require(Optional.ofNullable(RangedHudClient.observation()).isEmpty()&&Optional.ofNullable(hudDraw).isEmpty(),"Original disconnected body cannot retain a visible or accepted HUD epoch"));
        action("reopen same original copied world",this::open);
        waitFor("new actual client body receives new READY nonce",()->mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&state()!=null&&!state().session().equals(firstNonce)&&preferences()!=null);
        action("finish normal verified-copy reopen",()->opening=false);
        waitFor("fresh original HUD input epoch after actual native reopen",()->{
            var packet=Optional.ofNullable(RangedHudClient.observation()).orElse(null);if(packet==null)return false;
            require(packet.owner().equals(owner)&&packet.session().equals(state().session())&&!packet.session().equals(firstNonce),"Only this new original native HUD owner/nonce may be current");
            evidence.put("hud_reopened_original_packet",packet);return true;
        });
        action("local display survives original disconnect and reopen",()->{try{
            require(layout().equals(hudLayoutAfter)&&HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(hudFile()))).equals(hudSavedSha),"Exact original local display settings must survive real client disconnect/reopen");
            evidence.put("hud_reopened_layout",layout());evidence.put("hud_reopened_sha256",hudSavedSha);
        }catch(Exception failure){throw new IllegalStateException(failure);}});
        server("original preferences survive actual native save reopen",p->{var reopened=sample(p);
            if(reopened.tick()<80||reopened.learned().startsWith("."))return false;
            associationBody(p,"association_reopened");
            evidence.put("reopened_actual_before_assertion",reopened);evidence.put("reopened_expected_before_save",actualBeforeSave);
            require(reopened.quantity()==1&&reopened.revision()==actualBeforeSave.revision()&&reopened.body()!=actualBeforeSave.body()&&reopened.owner().equals(owner)
                    &&reopened.level()==actualBeforeSave.level()&&reopened.job()==actualBeforeSave.job()&&reopened.points()==actualBeforeSave.points()&&reopened.learned().equals(actualBeforeSave.learned())&&reopened.blasterType().equals(actualBeforeSave.blasterType()),
                    "New original native body must retain the actual native state from immediately before its save");evidence.put("reopened",reopened);return true;});
        if(associationReceipt!=null){
            delay("observe an entire original mana display interval on the new body",21);
            action("Association native HUD maximum survives reconnect",()->checkDisplayedMana("mana_after_reopen",((Sample)evidence.get("reopened")).maximum()));
            server("earn Intermediate through a separate live second encounter",this::secondEncounter);
        }
        action("request fresh native menu with new nonce",()->{evidence.put("reopened_nonce",state().session().toString());menu();menuRequestedAt=ticks;menuRequests=1;});
        waitFor("reopened production settings visible",this::settingsOpened);capture("settings-reopened");
        action("finish actual Sans client proof",()->{require(pendingCaptures.isEmpty(),"All original native framebuffer PNG writes must finish before success");report("passed",null);finished=true;imageIo.shutdown();input.close();mc.stop();});
    }
    private void tick(ClientTickEvent.Post event){
        if(finished||inTick)return;inTick=true;
        try{
            ticks++;require(System.nanoTime()-started<300_000_000_000L,"Sans client exceeded original five-minute fixture bound");
            if(nativeWelcome()||worldConfirmation())return;
            if(jumpHeld&&mc.player!=null&&!mc.player.onGround()&&mc.player.getY()>aerialGroundY+.05){
                require(GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_SPACE)==GLFW.GLFW_PRESS&&mc.options.keyJump.isDown(),"Actual GLFW Space and original native jump mapping must both observe the physical jump");
                evidence.put("aerial_actual_glfw_jump",true);evidence.put("aerial_client_jump_position",mc.player.position());evidence.put("aerial_client_jump_velocity",mc.player.getDeltaMovement());
                input.up("space");jumpHeld=false;evidence.put("aerial_jump_release_client_tick",ticks);
            }
            if(current==null){current=steps.poll();if(current==null)return;stepStarted=System.nanoTime();report("running",null);}
            require(System.nanoTime()-stepStarted<90_000_000_000L,"Sans client step exceeded ninety seconds: "+current.name());
            if(current.action().getAsBoolean()){checks.add(current.name());current=null;}
        }catch(Throwable failure){fail(failure);}finally{inTick=false;}
    }
    // The server can process several real movement ticks between client
    // polls. Publish the original paid motion immediately for the next draw.
    private void observeJump(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        if(!watchAerialFrames||aerialMovement!=null||aerialFailure!=null)return;
        try{
            var p=event.getServer().getPlayerList().getPlayer(owner);
            require(p!=null&&p.isAlive()&&p.connection.player==p,"Actual original living listener/body required");
            if(aerialArrow==null){
                if(p.onGround()||p.getY()<=aerialGroundY+.05)return;
                require(!p.isNoGravity()&&!p.noPhysics&&!p.getAbilities().flying&&!p.isInvulnerable()&&p.invulnerableTime==0&&p.getHealth()==aerialHealth,"Physical jump must preserve normal native damage/gravity/collision");
                var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,p.serverLevel());
                arrow.setPos(p.getEyePosition().add(0,0,5));arrow.setDeltaMovement(0,0,-1.25);arrow.setBaseDamage(2);
                require(p.serverLevel().hasChunkAt(arrow.blockPosition())&&PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),arrow,arrow.getBoundingBox())&&p.hasLineOfSight(arrow),"Actual approaching arrow must originate in visible loaded native air");
                require(p.serverLevel().addFreshEntity(arrow),"Original normally ticking native arrow registration required");aerialArrow=arrow.getUUID();
                originalArrow=Map.of("uuid",aerialArrow,"position",arrow.position(),"velocity",arrow.getDeltaMovement(),"gravity",arrow.getGravity(),"no_gravity",arrow.isNoGravity(),"native_tick",p.server.getTickCount());
            }
            var observation=RangedCombatRuntime.current(p).orElseThrow().observation();
            var moved=observation.lastMovement();if(moved==null||!moved.originalThreatSources().contains(aerialArrow))return;
            require(moved.kind().equals("AERIAL_STEP")&&moved.result().equals("CURRENT")&&moved.moved(),"Actual paid native aerial movement, not a ground step or teleport, must complete");
            require(moved.origin().y==moved.destination().y&&moved.positionAfter().distanceToSqr(moved.destination())<.0001
                    &&moved.origin().distanceToSqr(moved.positionAfter())>.0025,"Actual native movement must be a completed horizontal displacement");
            var motion=moved.motionBefore();var actual=moved.motionAfter();
            require(!motion.grounded()&&!actual.grounded()&&!motion.noGravity()&&!actual.noGravity()&&!motion.noPhysics()&&!actual.noPhysics()&&!motion.invulnerable()&&!actual.invulnerable()
                    &&motion.gravity()>0&&motion.gravity()==actual.gravity()&&motion.velocity().equals(actual.velocity()),"Original native motion/gravity must survive the paid move unchanged");
            require(aerialReceipts.size()==1&&p.getHealth()==aerialHealth,"One real receipt and unchanged actual native HP required");
            paidObservation=observation;
            aerialMovement=moved;
        }catch(Throwable failure){aerialFailure=failure;}
    }
    public record HudDraw(UUID owner,UUID session,long nativeTick,int x,int y,int width,int height,
            int blasters,int blasterLimit,int bones,int boneLimit,boolean activity,boolean autoHide,double scale,double opacity){}
    private static RangedHudSnapshot lastRenderedHud;
    private static HudDraw hudDraw;
    public static void completedHudPass(){lastRenderedHud=RangedHudClient.observation();}
    public static void panelDrawn(net.minecraft.client.gui.GuiGraphics g,RangedPresentationPreferences.Hud h){
        var p=Objects.requireNonNull(RangedHudClient.observation());
        var b=RangedHudClient.bounds(g.guiWidth(),g.guiHeight(),h);
        hudDraw=new HudDraw(p.owner(),p.session(),p.nativeTick(),b.x(),b.y(),b.width(),b.height(),p.blasters(),
                p.blasterLimit(),p.bones(),p.boneLimit(),p.activity(),h.autoHide(),h.scale(),h.opacity());
    }
    private void beginFrame(RenderFrameEvent.Pre event){actualFrameStarted=System.nanoTime();priorSlip=com.huntersandgates.families.sans.client.SoulEvasionClient.lastDraw();hudDraw=null;lastRenderedHud=null;}
    private void render(RenderFrameEvent.Post event){
        if(finished)return;frames++;long actualPost=System.nanoTime();
        if(watchGasterFrames&&actualFrameStarted>0&&lastActualFramePost>0&&actualFrameTimings.size()<64){
            actualFrameTimings.add(Map.of("client_tick",ticks,"render_frame",frames,"actual_frame_pre_to_post_nanos",actualPost-actualFrameStarted,"actual_post_to_post_nanos",actualPost-lastActualFramePost));
            evidence.put("actual_rendered_frame_timings",actualFrameTimings);
        }
        long previousActualPost=lastActualFramePost;lastActualFramePost=actualPost;
        try{
            if(watchPrecastFrames){
                long duration=actualPost-actualFrameStarted,interval=actualPost-previousActualPost;
                boolean actualWorld=mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&!mc.isPaused()&&mc.screen==null&&mc.getOverlay()==null
                        &&mc.isWindowActive()&&mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK;
                if(!actualWorld||actualFrameStarted<=0||previousActualPost<=0||duration<=0||duration>100_000_000||interval<=0||interval>120_000_000)precastFrames.clear();
                else{
                    if(precastFrames.size()==8)precastFrames.removeFirst();precastFrames.addLast(new PrecastFrame(ticks,frames,duration,interval));
                    evidence.put("latest_actual_precast_world_frames",List.copyOf(precastFrames));
                }
            }
            var moved=aerialMovement;
            var slip=com.huntersandgates.families.sans.client.SoulEvasionClient.lastDraw();
            if(watchAerialFrames&&moved!=null&&slip!=null&&slip!=priorSlip&&!captures.containsKey("aerial-dodge")&&!pendingCaptures.contains("aerial-dodge")&&mc.player!=null&&!mc.player.onGround()
                    &&mc.player.getY()>aerialGroundY+.05&&mc.player.position().subtract(moved.positionAfter()).horizontalDistanceSqr()<.01
                    &&mc.screen==null&&mc.getOverlay()==null){
                require(mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK&&!mc.player.isNoGravity()&&!mc.player.noPhysics&&!mc.player.getAbilities().flying&&!mc.player.isInvulnerable(),
                        "Actual unhindered native aerial client must render without gravity/physics changes");
                var draw=slip;
                var delta=aerialMovement.positionAfter().subtract(aerialMovement.origin()).multiply(1,0,1).normalize();
                require(draw!=null&&draw.body()==mc.player.getId()&&draw.age()>=0&&draw.age()<6
                        &&Float.isFinite(draw.lean())&&Math.abs(draw.lean())>0&&Math.abs(draw.lean())<=.225f
                        &&draw.x()*delta.x+draw.z()*delta.z>.999,"Actual rendered slip must follow the original paid movement");
                evidence.put("paid_evasion_draw",draw);
                var metadata=new LinkedHashMap<String,Object>();metadata.put("actual_movement",moved);
                metadata.put("paid_evasion_draw",draw);metadata.put("client_body",mc.player.getId());metadata.put("original_arrow_uuid",aerialArrow);
                metadata.put("actual_client_position",mc.player.position());metadata.put("actual_client_velocity",mc.player.getDeltaMovement());metadata.put("actual_client_on_ground",mc.player.onGround());
                metadata.put("actual_client_gravity",mc.player.getGravity());metadata.put("actual_client_no_gravity",mc.player.isNoGravity());metadata.put("actual_client_no_physics",mc.player.noPhysics);metadata.put("actual_client_flying",mc.player.getAbilities().flying);
                metadata.put("actual_client_invulnerable",mc.player.isInvulnerable());
                metadata.put("camera",mc.options.getCameraType().name());metadata.put("native_screen","none");writeCapture("aerial-dodge",metadata);
            }
            // Observe actual rendered native charge frames immediately after
            // the physical press, including frames before the release step.
            // Slow software rendering must not miss a short genuine charge
            // merely because the fixture was still waiting to release F13.
            if(watchGasterFrames&&mc.screen==null&&mc.getOverlay()==null){
                var source=visibleSource();
                if(source!=null){var frame=source.frame().orElseThrow();
                    var drawn=Optional.ofNullable(hudDraw).orElse(null);
                    if(drawn!=null&&drawn.owner().equals(owner)&&drawn.session().equals(firstNonce)&&drawn.blasters()==(titan?3:1)
                            &&drawn.activity()&&!captures.containsKey("hud-combat")&&!pendingCaptures.contains("hud-combat")){
                        var metadata=new LinkedHashMap<String,Object>();metadata.put("actual_hud_draw",drawn);metadata.put("actual_paid_source",source.getUUID());
                        metadata.put("actual_original_frame",frame);metadata.put("native_screen","none");writeCapture("hud-combat",metadata);
                    }
                    if(observedGasterFrames.size()<64){
                        observedGasterFrames.add(Map.of("client_tick",ticks,"render_frame",frames,"original_source",source.getUUID().toString(),"actual_frame",frame));
                        evidence.put("actual_rendered_gaster_observations",observedGasterFrames);
                    }
                    for(var phase:List.of(RangedBlasterFrame.Phase.CHARGING,RangedBlasterFrame.Phase.FIRING)){
                        String name=phase==RangedBlasterFrame.Phase.CHARGING?"gaster-charging":"gaster-firing";
                        if(!captures.containsKey(name)&&!pendingCaptures.contains(name)&&frame.nodes().stream().anyMatch(n->n.phase()==phase)){
                            var metadata=gasterMetadata(source,frame,phase);writeCapture(name,metadata);
                            if(name.equals(capture)){capture=null;capturePhase=null;}
                        }
                    }
                }
            }
            if(capture==null||frames<captureAfter||pendingCaptures.contains(capture))return;
            var metadata=new LinkedHashMap<String,Object>();
            if(capturePhase!=null){
                if(mc.screen!=null||mc.getOverlay()!=null)return;
                var body=visibleSource();if(body==null)return;var frame=body.frame().orElseThrow();
                if(frame.nodes().stream().noneMatch(n->n.phase()==capturePhase))return;
                metadata.putAll(gasterMetadata(body,frame,capturePhase));
            }else if(capture.equals("hud-editor")){require(hudEditor(),"Actual original HUD editor must render");metadata.put("actual_local_layout",hudLayoutAfter);metadata.put("saved_sha256",hudSavedSha);}
            else screen();
            writeCapture(capture,metadata);capture=null;capturePhase=null;
        }catch(Throwable failure){fail(failure);}
    }
    private LinkedHashMap<String,Object> gasterMetadata(RangedGasterController body,RangedBlasterFrame frame,RangedBlasterFrame.Phase phase){
        require(mc.screen==null&&mc.getOverlay()==null&&mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK&&body.renderAdmitted(),
                "Actual admitted source must render in unobstructed declared third-person gameplay");
        var data=new LinkedHashMap<String,Object>();data.put("actual_source_uuid",body.getUUID().toString());data.put("actual_visual_owner",body.visualOwner().orElseThrow().toString());
        require(frame.nodes().size()==1,"One original paid visual node required");var node=frame.nodes().getFirst();
        require(node.kind().name().equals(titan?"TITAN":"STANDARD")&&node.charge()==(titan?24:8)&&node.beamWidth()==(titan?4:1),"Actual original rendered node must retain its paid type, full charge and beam width");
        require(frame.fullSize()&&node.kind().scale(true)==(titan?.875f:.35f),
                "The open arena must show the full-size paid skull");
        data.put("actual_model_scale",node.kind().scale(frame.fullSize()));
        data.put("actual_mouth_radius",node.kind().mouthRadius(frame.fullSize()));
        data.put("actual_beam_width",node.beamWidth());
        data.put("actual_phase",phase.name());data.put("actual_frame",frame);data.put("camera",mc.options.getCameraType().name());data.put("native_screen","none");data.put("original_render_admitted",true);return data;
    }
    private void writeCapture(String name,LinkedHashMap<String,Object> metadata)throws Exception{
        var file=output.resolve(name+".png");require(!Files.exists(file)&&!pendingCaptures.contains(name)&&pendingCaptures.size()<9,"Preserve earlier rendered evidence and bounded capture storage");
        // The actual framebuffer MUST be read now on the render thread, bound
        // to this exact native source/phase/frame. Only PNG compression/file IO
        // leaves that thread; no world tick, phase or renderer is delayed/faked.
        long readStarted=System.nanoTime();var bitmap=Screenshot.takeScreenshot(mc.getMainRenderTarget());
        if(bitmap.getWidth()!=1280||bitmap.getHeight()!=720){bitmap.close();throw new IllegalStateException("Original native framebuffer size changed");}
        metadata.put("width",bitmap.getWidth());metadata.put("height",bitmap.getHeight());
        metadata.put("file",file.getFileName().toString());metadata.put("source",source);metadata.put("client_tick",ticks);metadata.put("render_frame",frames);
        metadata.put("framebuffer_readback_nanos",System.nanoTime()-readStarted);metadata.put("capture_io","BOUNDED_ASYNC_PNG");
        pendingCaptures.add(name);
        if(name.equals("gaster-firing"))beamRead.countDown();
        try{imageIo.execute(()->{
            long writeStarted=System.nanoTime();
            try(bitmap){
                if(name.equals("gaster-charging")||name.equals("hud-combat")){
                    long queued=System.nanoTime();
                    beamRead.await(2,TimeUnit.SECONDS);
                    metadata.put("png_queue_wait_nanos",System.nanoTime()-queued);
                }
                bitmap.writeToFile(file);metadata.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
                metadata.put("png_write_nanos",System.nanoTime()-writeStarted);
                mc.execute(()->{pendingCaptures.remove(name);if(finished)return;if(name.equals(capture)){capture=null;capturePhase=null;}captures.put(name,metadata);report("running",null);});
            }catch(Throwable failure){mc.execute(()->{pendingCaptures.remove(name);fail(failure);});}
        });}catch(RuntimeException failure){pendingCaptures.remove(name);bitmap.close();throw failure;}
    }
    private void report(String status,Throwable failure){
        // Coalesce only intermediate disk writes while real physical actions
        // are in flight. All input, motion, timing and capture evidence stays
        // in memory and every success or failure is flushed immediately.
        long now=System.nanoTime();
        // Avoid serializing the entire trace between two real Epic Fight
        // draws during the first second of this one physical press.
        if(status.equals("running")&&watchGasterFrames&&beamRead.getCount()!=0&&now-primaryPressedAt<1_000_000_000L)return;
        if(status.equals("running")&&(watchAerialFrames||watchGasterFrames&&beamRead.getCount()!=0)
                &&now-lastProgressWrite<250_000_000L)return;
        lastProgressWrite=now;
        if(!encounterPolls.isEmpty())evidence.put("earned_contact_polls",encounterPolls);
        evidence.put("original_input_boundary_trace",SansOriginalInputTrace.snapshot());
        evidence.put("native_aerial_serializer_samples",List.copyOf(nativeAerialSamples));
        try{
            var result=new LinkedHashMap<String,Object>(evidence);if(input!=null)result.put("actual_native_input_command_timings",input.commandTimings());result.put("status",status);result.put("checks",List.copyOf(checks));result.put("captures",captures);
            result.put("client_ticks",ticks);result.put("render_frames",frames);result.put("pending_original_pngs",List.copyOf(pendingCaptures));result.put("current_step",current==null?"":current.name());
            if(failure!=null)result.put("failure",failure.toString());Files.writeString(output.resolve("result.json"),JSON.toJson(result)+"\n");
        }catch(Exception error){throw new IllegalStateException("Cannot preserve original Sans rendered evidence",error);}
    }
    private void fail(Throwable failure){
        if(finished)return;
        beamRead.countDown();
        try{
            var state=new LinkedHashMap<String,Object>();
            state.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());state.put("title",mc.screen==null?"":mc.screen.getTitle().getString());
            state.put("buttons",mc.screen==null?List.of():mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .map(b->Map.of("label",b.getMessage().getString(),"active",b.active,"visible",b.visible,"x",b.getX(),"y",b.getY())).toList());
            state.put("actual_client_owner",mc.player==null?"none":mc.player.getUUID().toString());state.put("actual_integrated_server_present",mc.getSingleplayerServer()!=null);
            evidence.put("failure_native_ui",state);
            try{evidence.put("failure_physical_input",physicalInputObservation());}catch(RuntimeException diagnostic){evidence.put("failure_physical_input_error",diagnostic.toString());}
            if(visualEntityId>=0&&mc.level!=null){
                var visual=mc.level.getEntity(visualEntityId);
                evidence.put("visual_at_failure",visual==null?"absent":Map.of("id",visual.getUUID().toString(),
                        "alive",visual.isAlive(),"position",visual.position()));
            }
            evidence.put("receipts_at_failure",List.copyOf(receipts));
            evidence.put("aerial_receipts_at_failure",List.copyOf(aerialReceipts));
            try(var bitmap=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                var file=output.resolve("failure-native-frame.png");if(!Files.exists(file)){bitmap.writeToFile(file);evidence.put("failure_frame_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));}
            }catch(Exception diagnostic){evidence.put("failure_frame_error",diagnostic.toString());}
            report("failed",failure);
        }finally{finished=true;imageIo.shutdown();try{if(input!=null)input.close();}finally{mc.stop();}}
    }
}
