package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import static com.huntersandgates.test.NativeSharedMonarchGodContinuation.*;
import com.huntersandgates.power.PowerCombat;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import com.huntersandgates.navigation.GateNavigation;
import com.huntersandgates.navigation.GateNavigationService;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.huntersandgates.families.sans.ranged.RangedGasterController;
import com.huntersandgates.families.sans.ranged.RangedManifestationController;
import com.huntersandgates.families.sans.ranged.RangedManifestationRules;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.monarch.input.MonarchControlPacket;
import com.huntersandgates.monarch.input.MonarchControlStatePacket;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.families.sans.ranged.JudgmentControl;
import com.huntersandgates.families.sans.ranged.RangedPreferences;
import com.huntersandgates.families.sans.ranged.RangedPreferencesStore;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import com.huntersandgates.families.sans.ranged.RangedUtilityController;
import com.huntersandgates.families.sans.ranged.RangedPresence;
import com.huntersandgates.immersion.ManaPerceptionPolicy;
import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import com.huntersandgates.families.sans.ranged.RangedPlayerSessions;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.PowerProgression;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.*;
import net.solocraft.api.*;
import com.huntersandgates.power.NativeCastCommits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.solocraft.util.HunterEvaluationRules;
import net.solocraft.util.HunterEvaluationManager;
import net.solocraft.util.JobChangeQuestManager;

/** Separate dedicated-server check. No migration helper, synthetic character or quest prerequisite. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class JudgmentRegistrationServer {
    private static final String RUN=System.getProperty("huntersgates.associationCheck","");
    private static final String PHASE=System.getProperty("huntersgates.associationPhase","");
    private static final List<String> STARTERS=List.of("gaster_blaster","bone_barrage","shortcut",
            "sans_emergency_shortcut","sans_soul_grip");
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static NativeSansRangedJourneyServer.Player body;
    private static int age,awakened;
    private static boolean finished;
    private static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}

    @SubscribeEvent public static void tick(ServerTickEvent.Post event)throws Exception{
        if(RUN.isBlank()||finished)return;
        var server=event.getServer();
        Path dir=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        Path world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        require(List.of("job-death","job-retry","first","reopen","eye","practice","rotation","pressure","synergy","elite","elite-reopen","scaling","scaled-reopen","titan","party").contains(PHASE)&&UUID.fromString(RUN).toString().equals(RUN)
                &&world.equals(dir.resolve("native-world"))&&dir.getFileName().toString().equals(RUN)
                &&Files.readString(dir.resolve("alpha1-association.marker")).trim().equals(RUN)
                &&!Files.exists(dir.resolve(PHASE+".json")),"Fresh disposable Association run only");
        try{
            if(!step(server,world))return;
            Path profile=dir.resolve("config/huntersgates-release.toml");
            require(!Files.isSymbolicLink(profile)&&Files.readAllLines(profile).stream()
                    .filter(line->!line.isBlank()&&!line.startsWith("#")).toList()
                    .equals(List.of("profile = \"alpha2-age-of-monarchs-v1\"")),"Exact release configuration");
            String digest=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(profile)));
            report.put("release_sha256",digest);
            if(!PHASE.equals("first")&&!PHASE.equals("job-death")){
                var prior=com.google.gson.JsonParser.parseString(Files.readString(dir.resolve(PHASE.equals("job-retry")?"job-death.json":"first.json"))).getAsJsonObject();
                require(digest.equals(prior.get("release_sha256").getAsString()),"Same native release file after restart");
            }
            report.put("status","passed");
        }catch(Throwable error){
            error.printStackTrace();report.put("status","failed");report.put("failure",error.toString());
            if(body!=null)report.put("messages",body.feedback);
        }
        if(probing){
            NeoForge.EVENT_BUS.unregister(incoming);
            NeoForge.EVENT_BUS.unregister(applied);
            probing=false;
        }
        finished=true;
        report.put("age",age);report.put("run",RUN);report.put("stage",PHASE);
        report.put("pid",ProcessHandle.current().pid());
        report.put("source",System.getProperty("huntersgates.associationSource"));
        try{
            Files.writeString(dir.resolve(PHASE+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(report),
                    java.nio.file.StandardOpenOption.CREATE_NEW);
        }finally{server.halt(false);}
    }

    private static net.minecraft.world.entity.monster.Monster target;
    private static int contactStart;
    private static float health;
    private static NativeCastCommits.Subscription watch;
    private static final List<NativeCastCommits.Receipt> casts=new ArrayList<>();
    private static final Map<Integer,net.minecraft.world.item.ItemStack> inventory=new HashMap<>();

    private static void verifyProgress(ServerPlayer p,UUID victim){
        var eye=PowerCatalog.get().abilities().get("sans_awakened_eye");
        require(eye!=null&&!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(p,eye)
                &&!HunterSkills.hasLearned(p,eye.name()),"First contact must not open paid Eye before mastery");
        var history=PowerPolicyServer.judgmentHistory(p);
        var marks=history.getCompound("karma");
        String key=victim.toString();
        require(marks.size()==1&&marks.hasUUID(key)&&PowerPolicyServer.judgmentReceipt(p).equals(marks.getUUID(key))
                &&history.size()==1,"One receipt-bound hostile mark and no victory, Gate or mastery grant");
        var progress=PowerProgression.get(p).orElseThrow().families().get("sans").evidence().get("judgment_contact");
        require(progress!=null&&progress.outcomes()==1&&progress.targets().equals(Set.of(victim))
                &&progress.encounters().size()==1&&progress.events().size()==1,"One confirmed natural starter outcome");
        report.put("victim",key);
        report.put("outcome",progress.events().iterator().next().toString());
    }
    private static final List<Map<String,Object>> reopenedContacts=new ArrayList<>();
    private static boolean checkedOriginal;
    private static int lastHit;
    private static void reopenedOutcome(ServerPlayer p){
        int additional=reopenedContacts.size()+1;
        var history=PowerPolicyServer.judgmentHistory(p);
        var marks=history.getCompound("karma");
        var receipt=PowerPolicyServer.judgmentReceipt(p);
        String key=target.getUUID().toString();
        require(marks.size()==additional+1 && marks.hasUUID(key) && receipt.equals(marks.getUUID(key))
                && marks.hasUUID((String)report.get("victim"))&&receipt.equals(marks.getUUID((String)report.get("victim"))),
                "The original and every new paid hostile must have distinct marks");
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        var progress=family.evidence().get("judgment_contact");
        var proof=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p).orElseThrow();
        if(additional<3){
            require(progress!=null&&progress.outcomes()==additional+1&&progress.targets().size()==additional+1
                    &&progress.targets().contains(target.getUUID())&&progress.encounters().size()>=2
                    &&progress.events().contains(UUID.fromString((String)report.get("outcome")))
                    &&family.earned()==PowerMastery.BEGINNER&&!history.contains("mastery_1"),
                    "New paid contacts must add to the saved outcome before promotion");
        }else{
            var witness=history.getCompound("mastery_1");
            require(progress==null&&family.completed().contains("judgment_contact")&&family.earned()==PowerMastery.INTERMEDIATE
                    &&proof.tier()==com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.INTERMEDIATE
                    &&witness.size()==1,"Fourth paid outcome must earn the first milestone and its world witness");
            String event=witness.getAllKeys().iterator().next();
            require(witness.hasUUID(event)&&receipt.equals(witness.getUUID(event))&&!event.equals(report.get("outcome")),
                    "The original evaluation must own the distinct finishing event");
            report.put("earned_milestone",event);
            report.put("earned_mastery",family.earned().name());
            report.put("gaster_points",proof.tier().blasterPoints);
        }
        require(!com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.contestsHall(p),
                "An early evaluation mirror alone must not cancel an opposing Hall advantage");
        require(!com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.qualified(p),
                "Beginner and Intermediate cannot activate Manifestation or Sovereign Resistance");
        require(proof.current(p)&&com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.earnedStage(p).isEmpty()
                &&com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.returnedStage(p).isEmpty()
                &&!p.getPersistentData().getCompound("PlayerPersisted").contains("huntersgates:monarch_stage_xp_v1")
                &&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p),"Early mastery grants no Authority, payment or God");
        var abilities=PowerCatalog.get().abilities();
        var eye=abilities.get("sans_awakened_eye");
        var flight=abilities.get("sans_soul_levitation");
        require(eye!=null&&flight!=null,"Both utility roots registered");
        boolean eyeReady=com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(p,eye);
        require(eyeReady==(additional==3)
                &&!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(p,flight),
                "Only the earned first milestone may admit Eye learning. Flight still requires Expert.");
        report.put("eye_learning_allowed",eyeReady);
        reopenedContacts.add(Map.of("age",age,"target",key,"paid",casts.getFirst().paidAmount(),
                "loss",health-target.getHealth(),"mana_before",report.get("mana_before"),"mana_after",report.get("mana_after")));
        report.put("reopened_contacts",reopenedContacts);
        lastHit=age;
    }
    private static final List<Map<String,Object>> rotation=new ArrayList<>();
    private static final RangedPreferences.Bones STRAIGHT=new RangedPreferences.Bones(
            RangedPreferences.BonePattern.BARRAGE,RangedPreferences.RandomStyle.TACTICAL,
            RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,3,0);
    private static boolean rotationStep(ServerPlayer p){
        require(JudgmentAwakening.awakened(p)&&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                &&p.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL,"Same Survival awakening after practice");
        if(!checkedOriginal){
            if(age<45||RangedPlayerSessions.ready(p).filter(session->session.current(p)).isEmpty())return false;
            var history=PowerPolicyServer.judgmentHistory(p);
            var family=PowerProgression.get(p).orElseThrow().families().get("sans");
            require(family.completed().containsAll(Set.of("judgment_contact","judgment_practice"))
                    &&!family.evidence().containsKey("judgment_rotation")&&history.size()==3
                    &&history.getCompound("karma").size()==12&&history.getCompound("mastery_2").size()==1,
                    "The original earned Advanced record survived the restart");
            // 4f245d8c paid for the adaptive third cast without a contact.
            // Use the normal deterministic white barrage and record misses.
            var pref=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var selected=new RangedPreferences(pref.revision(),pref.gaster(),STRAIGHT,pref.gravity(),pref.utility(),
                    pref.authority(),pref.spending(),pref.reserveMana(),pref.automaticDodge());
            require(RangedPreferencesStore.update(p,pref.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                    "Original selectable white barrage");
            checkedOriginal=true;
            return false;
        }
        require(RangedPreferencesStore.read(p).preferences().orElseThrow().bones().equals(STRAIGHT),"Current white barrage");
        if(rotation.size()%3==0){
            if(!rotation.isEmpty()&&age-lastHit<=600)return false;
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0)return false;
        }
        return paidContact(p);
    }
    private static void rotationHit(ServerPlayer p,String root){
        int i=rotation.size(), expected=2*(i/3)+i%3;
        var history=PowerPolicyServer.judgmentHistory(p);
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        var progress=family.evidence().get("judgment_rotation");
        var credential=PowerPolicyServer.judgmentReceipt(p);
        var id=target.getUUID();
        var marks=history.getCompound("karma");
        require(target.isAlive()&&marks.hasUUID(id.toString())&&credential.equals(marks.getUUID(id.toString()))
                &&marks.size()==13+i,"Living contact needs a new native mark for "+root+" at "+i);
        String event="";
        if(expected<6){
            require(!history.contains("mastery_3")&&(expected==0?progress==null:
                    progress!=null&&progress.outcomes()==expected&&progress.targets().size()==expected
                    &&progress.targets().contains(id)==(i%3!=0)&&progress.events().size()==expected
                    &&progress.events().containsAll(practiceEvents)&&progress.encounters().size()==(expected+1)/2),
                    "Only a new combination within this encounter may add evidence, index="+i+" progress="+progress);
            if(i%3!=0)event=progress.events().stream().filter(v->!practiceEvents.contains(v)).findFirst().orElseThrow().toString();
        }else{
            var witness=history.getCompound("mastery_3");
            require(progress==null&&family.completed().contains("judgment_rotation")&&witness.size()==1,"Earn Expert on combination six");
            event=witness.getAllKeys().iterator().next();
            require(witness.hasUUID(event)&&credential.equals(witness.getUUID(event)),"Expert bound to original evaluation");
        }
        var live=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p).orElseThrow();
        require((event.isEmpty()||practiceEvents.add(UUID.fromString(event)))&&live.current(p)
                &&live.tier().blasterPoints==(i==8?4:3)&&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p)
                &&!com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.qualified(p),"Live earned tier, no Authority or God");
        require(live.tier().name().equals(i==8?"MASTER":"ADVANCED"),"Capacity tier follows the original mapping");
        var hit=new LinkedHashMap<String,Object>(Map.of("age",age,"target",id,"event",event,"cast",casts.getFirst().eventId(),"root",root,
                "paid",casts.getFirst().paidAmount(),"mana_before",report.get("mana_before"),"mana_after",report.get("mana_after"),
                "loss",health-target.getHealth(),"tier",PowerProgression.earned(p,"sans").name()));
        hit.put("capacity",live.tier().name());
        rotation.add(Map.copyOf(hit));
        report.put("rotation",rotation);lastHit=age;
    }

    // Avoid lethal automatic volleys when the earned capacity reaches eight.
    // This exercise requires a living mark, not a kill.
    private static final RangedPreferences.Gaster STUDY=new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
            RangedPreferences.Firing.VOLLEY,RangedPreferences.BlasterType.STANDARD,2,1,
            RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW);
    private static boolean advancedStudy(){
        return PHASE.equals("pressure")||PHASE.equals("synergy");
    }
    private static int lessonLength(){return PHASE.equals("pressure")?16:18;}
    private static boolean studyStep(ServerPlayer p){
        boolean combined=PHASE.equals("synergy");
        require(JudgmentAwakening.awakened(p)&&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                &&p.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL,
                "Original Association owner in Survival");
        if(age<45||RangedPlayerSessions.ready(p).filter(s->s.current(p)).isEmpty())return false;
        require(RangedPreferencesStore.read(p).preferences().orElseThrow().bones().equals(STRAIGHT),"Retain original earned rotation choices");
        if(!checkedOriginal){
            var family=PowerProgression.get(p).orElseThrow().families().get("sans");
            var history=PowerPolicyServer.judgmentHistory(p);
            require(family.completed().contains("judgment_rotation")&&family.completed().contains("judgment_pressure")==combined
                    &&!family.evidence().containsKey("judgment_"+PHASE)
                    &&history.size()==(combined?5:4)&&history.getCompound("karma").size()==(combined?37:21),
                    "Exact earned milestones and paid contacts on fresh process");
            var pref=RangedPreferencesStore.read(p).preferences().orElseThrow();
            if(!combined){
                var selected=new RangedPreferences(pref.revision(),STUDY,pref.bones(),pref.gravity(),pref.utility(),
                        pref.authority(),pref.spending(),pref.reserveMana(),pref.automaticDodge());
                require(RangedPreferencesStore.update(p,pref.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                        "Player-selectable two-head Standard volley");
            }else require(pref.gaster().equals(STUDY),"Saved Standard volley retained on restart");
            checkedOriginal=true;
        }
        // Use the existing first encounter break, without lengthening it
        // or clearing any cooldown, item, training state or resource.
        if(combined&&rotation.size()==3&&target==null&&!manifestFinished){
            require(age-lastHit<=600,"Manifestation must settle inside the original rest");
            if(age-lastHit>=100)manifestDuringRest(p);
            return false;
        }
        if(rotation.size()%3==0&&target==null){
            if(!rotation.isEmpty()&&age-lastHit<=600)return false;
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0)return false;
        }
        return paidContact(p);
    }
    private static int manifestRequest,manifestEntry,manifestDismiss;
    private static boolean manifestFinished;
    private static RangedManifestationController manifestBody;
    private static NativeCastCommits.Subscription manifestWatch;
    private static final List<NativeCastCommits.Receipt> manifestCasts=new ArrayList<>();
    private static final Map<String,Object> manifest=new LinkedHashMap<>();
    private static void manifestDuringRest(ServerPlayer p){
        int tick=p.server.getTickCount();
        require(PowerProgression.earned(p,"sans")==PowerMastery.MASTER
                &&body.controls!=null&&body.controls.status()==MonarchControlStatePacket.Status.READY
                &&RangedPreferencesStore.read(p).preferences().orElseThrow().authority()==RangedPreferences.Authority.MANIFESTATION
                &&p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"Original Master unarmed control");
        if(manifestRequest==0){
            manifestRequest=tick;
            report.put("manifestation",manifest);
            manifest.put("request_tick",tick);
            manifest.put("session",body.controls.session());
            var root=PowerCatalog.get().abilities().get(RangedManifestationRules.ROOT);
            require(HunterSkills.hasLearned(p,root.name())&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",root.id())
                    &&RangedManifestationController.observe(p).isEmpty(),"Ready original learned Manifestation");
            manifestWatch=NativeCastCommits.observe(p,80,r->{
                require(r.ability()==root&&r.actorId().equals(p.getUUID())&&!r.borrowed()&&r.paidAmount()>0
                        &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA,"Original paid Manifestation");
                manifestEntry=p.server.getTickCount();manifestCasts.add(r);
                manifest.put("entry_tick",manifestEntry);manifest.put("event",r.eventId());manifest.put("paid",r.paidAmount());
            }).orElseThrow();
            groupKey(p,20,11,MonarchInputArbiter.Kind.TAP);
            groupKey(p,20,11,MonarchInputArbiter.Kind.TAP);
            return;
        }
        require(body.controls.session().equals(manifest.get("session"))&&tick-manifestRequest<60,"Bounded original input session "+manifest);
        if(manifestCasts.isEmpty()){require(tick-manifestRequest<12,"Authority tap did not pay "+body.feedback);return;}
        require(manifestCasts.size()==1,"No duplicate Manifestation payment");
        if(manifestDismiss>0){
            if(tick-manifestDismiss<5)return;
            require(manifestBody.isRemoved()&&RangedManifestationController.observe(p).isEmpty()
                    &&RangedManifestationController.observedIntensity(p).isEmpty(),"Dismissed source and bonus retired");
            manifest.put("retired_tick",tick);manifestWatch.close();manifestFinished=true;return;
        }
        if(tick<=manifestEntry+1)return;
        var live=RangedManifestationController.observe(p).orElseThrow();
        require(live.active()&&live.entryPaid()==manifestCasts.getFirst().paidAmount()
                &&RangedManifestationController.observedIntensity(p).orElseThrow()==RangedManifestationRules.Intensity.LOW,
                "Master without Authority has only the paid low interval");
        if(manifestBody==null){
            manifestBody=(RangedManifestationController)p.serverLevel().getEntity(live.source());
            int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",RangedManifestationRules.ROOT);
            require(manifestBody!=null&&cooldown>0&&live.continuingPayments()==0,"Single live Manifestation with cooldown");
            manifest.put("source",live.source());manifest.put("cooldown",cooldown);
        }
        require(manifestBody==p.serverLevel().getEntity(live.source()),"Same original body");
        if(live.continuingPayments()==0)return;
        var debits=manifestBody.continuingDebits();
        require(live.continuingPayments()==1&&debits.size()==1,"One continuation");
        var debit=debits.getFirst();
        require(debit.source().equals(live.source())&&debit.nativeTick()==manifestEntry+20
                &&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana()
                &&debit.paidMana()==live.continuingMana(),"Exact source and native upkeep debit");
        manifest.put("maintenance_tick",debit.nativeTick());manifest.put("upkeep",debit.paidMana());
        manifest.put("before",debit.beforeMana());manifest.put("after",debit.afterMana());
        manifestDismiss=tick;manifest.put("dismiss_tick",tick);
        groupKey(p,21,11,MonarchInputArbiter.Kind.TAP);
        groupKey(p,21,11,MonarchInputArbiter.Kind.TAP);
    }
    private static void studyHit(ServerPlayer p,String root){
        int i=rotation.size();
        boolean combined=PHASE.equals("synergy"),earned=i+1==lessonLength();
        var history=PowerPolicyServer.judgmentHistory(p);
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        var milestone="judgment_"+PHASE;
        var witness=combined?"mastery_5":"mastery_4";
        var progress=family.evidence().get(milestone);
        var credential=PowerPolicyServer.judgmentReceipt(p);
        var id=target.getUUID();
        var marks=history.getCompound("karma");
        require(target.isAlive()&&marks.hasUUID(id.toString())&&credential.equals(marks.getUUID(id.toString()))
                &&marks.size()==(combined?38:22)+i,"Each living hit gains a distinct mark at "+i);
        String event="";
        if(earned){
            var rows=history.getCompound(witness);
            require(progress==null&&family.completed().contains(milestone)&&rows.size()==1,"Complete "+milestone);
            event=rows.getAllKeys().iterator().next();
            require(rows.hasUUID(event)&&credential.equals(rows.getUUID(event)),"Final witness belongs to the original evaluation");
        }else{
            boolean counted=!combined||i%3!=0;
            int count=combined?2*(i/3)+i%3:i+1;
            require(!history.contains(witness)&&!family.completed().contains(milestone)
                    &&(count==0?progress==null:progress!=null&&progress.outcomes()==count
                    &&progress.targets().size()==count&&progress.targets().contains(id)==counted
                    &&progress.events().size()==count&&progress.events().containsAll(practiceEvents)
                    &&progress.encounters().size()==(combined?(count+1)/2:1+i/3)),
                    "Distinct native outcomes in six encounters at "+i+" progress="+progress);
            if(counted)event=progress.events().stream().filter(v->!practiceEvents.contains(v)).findFirst().orElseThrow().toString();
        }
        var live=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p).orElseThrow();
        boolean monarch=combined||earned;
        require(JudgmentControl.currentDisclosure(p)==!monarch,"Disclosure cannot transfer to a new title");
        require((event.isEmpty()||practiceEvents.add(UUID.fromString(event)))&&live.current(p)
                &&live.tier().name().equals(monarch?"MONARCH":"MASTER")
                &&live.tier().blasterPoints==(monarch?8:4)
                &&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p)
                &&com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.qualified(p)==monarch,
                "Monarch capacity follows earned Master, divine certification stays locked");
        var hit=new LinkedHashMap<String,Object>(Map.of("age",age,"target",id,"event",event,"cast",casts.getFirst().eventId(),"root",root,
                "paid",casts.getFirst().paidAmount(),"mana_before",report.get("mana_before"),"mana_after",report.get("mana_after"),
                "loss",health-target.getHealth(),"tier",PowerProgression.earned(p,"sans").name()));
        hit.put("capacity",live.tier().name());
        rotation.add(Map.copyOf(hit));report.put(PHASE,rotation);lastHit=age;
    }
    // Dedicated fourth launch. The same unarmed character faces one intact
    // hostile behind a low physical rail. One ability and one body throughout.
    private static final List<Map<String,Object>> eliteHits=new ArrayList<>();
    private static int eliteCast;
    private static String carriedElite;
    private static boolean eliteStudy(){
        return PHASE.equals("elite")||PHASE.equals("elite-reopen");
    }
    private static float previousHp;
    private static boolean eliteStep(ServerPlayer p){
        if(age-awakened<45||RangedPlayerSessions.ready(p).isEmpty()||body.controls==null
                ||body.controls.status()!=MonarchControlStatePacket.Status.READY)return false;
        var history=PowerPolicyServer.judgmentHistory(p);
        var receipt=PowerPolicyServer.judgmentReceipt(p);
        require(!history.contains("gates")&&!history.contains("apex")&&!history.contains("mastery_2")
                &&history.getCompound("mastery_1").size()==1&&p.isAlive()&&!p.isCreative()
                &&!p.isInvulnerable()&&!HunterMana.isFree(p),"Live Intermediate without Gate or higher credit");
        boolean resumed=PHASE.equals("elite-reopen");
        int prior=resumed?1:0;
        if(resumed&&carriedElite!=null){
            for(var group:List.of("elite","karma")){
                var entries=history.getCompound(group);
                require(entries.hasUUID(carriedElite)&&receipt.equals(entries.getUUID(carriedElite)),
                        "Original mark and victory persist throughout the next encounter");
            }
        }
        if(target==null){
            if(resumed){
                require(history.size()==3&&history.getCompound("karma").size()==5
                        &&history.getCompound("elite").size()==1,"Original victory on reload");
                var key=history.getCompound("elite").getAllKeys().iterator().next();
                require(carriedElite==null||key.equals(carriedElite),"Carried victory cannot change during recovery");
                carriedElite=key;
                report.put("carried_elite",key);
            }else require(history.size()==2&&history.getCompound("karma").size()==4,"Original four paid contacts");
            // Use the same readiness boundary as the earlier practice run. A
            // carried native cooldown must elapse before placing the opponent.
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||HunterMana.current(p)<40)return false;
            require(JudgmentControl.currentDisclosure(p)&&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                    &&RangedUtilityController.eye(p).isEmpty(),"Original settings and no retained Eye");
            int slot=p.getInventory().getFreeSlot();
            require(slot>=0&&slot<9&&p.getOffhandItem().isEmpty(),"Unarmed slot");
            p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(slot));
            var level=p.serverLevel();
            var pos=p.blockPosition();
            // Connected bars leave 1.875 blocks through the centre, clear
            // for a Standard beam but narrower than the 1.95-block Ravager.
            // Keep native movement and confirm the same lane on restart.
            var wall=net.minecraft.world.level.block.Blocks.STONE;
            var post=net.minecraft.world.level.block.Blocks.IRON_BARS;
            for(int x=-2;x<=2;x++)for(int z=6;z<=14;z++){
                require(level.getBlockState(pos.offset(x,-1,z)).is(wall),"Original test platform");
                for(int y=0;y<3;y++){
                    var at=pos.offset(x,y,z);
                    if(Math.abs(x)<2&&z!=14&&(z!=6||x==0)){
                        require(level.isEmptyBlock(at),"Open sight corridor");
                        continue;
                    }
                    var block=z==6&&Math.abs(x)==1?post:wall;
                    if(resumed){
                        require(level.getBlockState(at).is(block),"Reuse the original enclosure after restart");
                    }else{
                        require(level.isEmptyBlock(at),"Build only in clear space");
                        level.setBlockAndUpdate(at,block.defaultBlockState());
                    }
                }
            }
            target=new net.minecraft.world.entity.monster.Ravager(net.minecraft.world.entity.EntityType.RAVAGER,level);
            target.setPos(p.getX(),p.getY(),p.getZ()+10);
            require(level.addFreshEntity(target)&&!target.isNoAi()&&target.getMaxHealth()==100
                    &&target.getHealth()==100,"Native full health Ravager");
            target.setTarget(p);
            previousHp=health=target.getHealth();
            require(!target.getStringUUID().equals(carriedElite),"New opponent after restart");
            report.put("elite_target",target.getUUID());
            report.put("strikes",eliteHits);
            return false;
        }
        var victim=target.getStringUUID();
        require(!target.isNoAi()&&!target.isOnFire()&&p.getMainHandItem().isEmpty()
                &&p.getOffhandItem().isEmpty()&&target.getMaxHealth()==100,"Same hostile and empty hands");
        if(target.getHealth()!=previousHp){
            require(casts.size()==1&&age>eliteCast&&age-eliteCast<=80&&target.getHealth()<previousHp
                    &&target.getLastHurtByMob()==p,"Damage requires one current paid attack");
            var row=eliteHits.getLast();
            row.put("after",target.getHealth());
            row.put("loss",health-target.getHealth());
            row.put("impact",age);
            previousHp=target.getHealth();
        }
        if(target.isDeadOrDying()){
            var marks=history.getCompound("karma");
            var wins=history.getCompound("elite");
            require(target.getKillCredit()==p&&target.getHealth()==0&&casts.size()==1&&eliteHits.size()>=2
                    &&history.size()==3&&marks.size()==5+prior&&marks.hasUUID(victim)&&receipt.equals(marks.getUUID(victim))
                    &&wins.size()==1+prior&&wins.hasUUID(victim)&&receipt.equals(wins.getUUID(victim)),
                    "Exactly one lethal body and one new Karma source tied to this owner");
            watch.close();
            report.put("elite_once",true);
            return true;
        }
        require((resumed?history.getCompound("elite").size()==1:!history.contains("elite"))&&target.isAlive()&&!target.isRemoved(),"No premature elite credit");
        if(!casts.isEmpty()){
            require(casts.size()==1,"One receipt per attack");
            if(age-eliteCast<=80)return false;
            require(previousHp<health,"Each paid volley must land");
            watch.close();casts.clear();
        }
        if(target.tickCount<3||AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||HunterMana.current(p)<40)return false;
        require(eliteHits.size()<12&&p.hasLineOfSight(target)&&target.tickCount>0,"Visible original target");
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target.getEyePosition());
        var ability=PowerCatalog.get().abilities().get("gaster_blaster");
        health=previousHp;
        double mana=HunterMana.current(p);
        watch=NativeCastCommits.observe(p,100,casts::add).orElseThrow();
        var runtime=com.huntersandgates.families.sans.ranged.RangedCombatRuntime.current(p).orElseThrow();
        int beforeWork=runtime.observation().currentWorkUnits();
        var feedback=TestHunters.observeNativeCastFeedback(body.channel,()->HunterAbilityRegistry.cast(p,ability.name()));
        report.put("volley_feedback",Map.of("age",age,"before_work",beforeWork,
                "after_work",runtime.observation().currentWorkUnits(),"messages",feedback.messages(),
                "truncated",feedback.truncated(),"returned",feedback.nativeReturned()));
        eliteCast=age;
        int eliteCooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",ability.id());
        report.put("last_volley",Map.of("age",age,"caster",p.position(),"opponent",target.position(),
                "target_eye",target.getEyePosition(),"visible",p.hasLineOfSight(target),"cooldown",eliteCooldown,
                "mana_before",mana,"mana_after",HunterMana.current(p),"receipts",casts.size(),"hp",health));
        require(casts.size()==1&&casts.getFirst().actorId().equals(p.getUUID())&&!casts.getFirst().borrowed()
                &&casts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                &&casts.getFirst().ability()==ability&&casts.getFirst().paidAmount()>0
                &&mana-HunterMana.current(p)==casts.getFirst().paidAmount()&&eliteCooldown==240,
                "Original paid Standard volley with full cooldown");
        eliteHits.add(new LinkedHashMap<>(Map.of("cast",casts.getFirst().eventId(),"age",age,"before",health,
                "paid",casts.getFirst().paidAmount(),"mana_before",mana,"mana_after",HunterMana.current(p),
                "cooldown",eliteCooldown,"target",victim)));
        return false;
    }

    private static final boolean GATE_CHECK=Boolean.getBoolean("huntersgates.associationGateCheck");

    // Registration follows the same service as the Association's register
    // action. Never register on reload, even when a record is missing.
    private static void verifyLicense(ServerPlayer p,boolean first,Path dir)throws Exception{
        var services=com.huntersandgates.society.SocietyServices.state(p.server);
        require(services!=null&&JudgmentAwakening.awakened(p),"Live Society and original evaluated owner");
        var before=services.civic().registration(p.getUUID());
        if(first){
            report.put("license_before",before==null?"none":before.status().name());
            report.put("license_message",com.huntersandgates.society.civic.CivicService.registerPlayer(p));
        }
        var row=services.civic().registration(p.getUUID());
        require(row!=null&&row.id().equals(p.getUUID())&&row.player()&&"E".equals(row.rank())
                &&row.status()==com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE
                &&row.raids()==0,"One active provisional E licence with no clears, got "+row);
        if(!first){
            var firstReport=com.google.gson.JsonParser.parseString(Files.readString(dir.resolve("first.json"))).getAsJsonObject();
            require(row.registeredCycle()==firstReport.get("license_cycle").getAsLong()
                    &&row.country()==firstReport.get("license_country").getAsInt()
                    &&p.getStringUUID().equals(firstReport.get("owner").getAsString()),
                    "Original licence, jurisdiction and owner restored without registration");
        }
        report.put("license_cycle",row.registeredCycle());
        report.put("license_country",row.country());
        report.put("license_rank",row.rank());
        require(finderEmpty(p),"No matchmaking state before first use or after a restart");
        report.put("finder_empty_on_login",true);
    }

    private static boolean finderEmpty(ServerPlayer p){
        var data=p.getPersistentData();
        return !data.contains("hs_raid_finder_gate")&&!data.contains("hs_gate_pending_gate")
                &&!data.contains("hs_gate_pending_helpers")&&!data.contains("hs_gate_matchmaking_gate")
                &&!data.contains("hs_active_gate")&&GateNavigationService.snapshot(p).status()==GateNavigation.Status.NONE
                &&HunterSocietySavedData.get(p.server.overworld()).allHunterProfiles().stream()
                    .noneMatch(h->p.getUUID().equals(h.publicContractOwnerId));
    }

    // Readiness and real matchmaking are separate actions. Native Society
    // must pick the actual helpers and own every reservation and release.
    private record Search(net.minecraft.world.entity.Entity gate,long funds,int started,
                          net.minecraft.nbt.CompoundTag history,String feedback) {}
    private static Search waiting;
    // A separate fourth process, after the paid Eye check. Matchmaking still
    // owns the roster. Only the ordinary confirmed action can start travel.
    // Optional extension only, after the ordinary entry proof. Encounter data
    // guides this test driver, never the player's map, skills or NPC decisions.
    private static final boolean FIELD_CONTACT="1".equals(System.getenv("HG_ALPHA21_PARTY_CONTACT"));
    private static final boolean RETURN_CHECK="1".equals(System.getenv("HG_ALPHA21_PARTY_RETURN"));
    private static int enteredAt,shotAt,steps,contactAt,exitAt,homeAt,nextAction;
    private static UUID portalId;
    private static final Map<UUID,Walking.SightHold> aimHolds=new LinkedHashMap<>();
    private static int seenTicks,hurtTicks,exposedTicks;
    private static final List<Map<String,Object>> chargeView=new ArrayList<>();
    private static final List<Map<String,Object>> followup=new ArrayList<>();
    private static void partyAim(ServerPlayer p,net.minecraft.world.phys.Vec3 aim){
        var direction=aim.subtract(p.getEyePosition());
        p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(
                (float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),
                (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())),p.onGround()));
        require(p.getLookAngle().dot(direction.normalize())>.999,"Original server aim at visible target");
    }
    // Continue only after the unchanged first-contact gate. The extra phase
    // has its own budget and cannot rescue late, refused or missed openings.
    private static boolean partyHome(ServerPlayer p){
        require(portalId!=null&&exitAt>contactAt&&age>exitAt&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()
                &&p.getUUID().equals(report.get("owner"))&&JudgmentAwakening.awakened(p),
                "Original living owner returns only via the observed completed dungeon portal");
        if(homeAt==0)report.put("home_tick",homeAt=age);
        if(p.isChangingDimension()||age-homeAt<40)return false;
        var profile=com.huntersandgates.society.SocietyServices.state(p.server).civic().registration(p.getUUID());
        var history=PowerPolicyServer.judgmentHistory(p);
        report.put("career_raids",profile.raids());
        report.put("released",finderEmpty(p));
        require(profile.raids()==1&&finderEmpty(p)
                &&!p.getPersistentData().contains("slr_dungeon_instance")
                &&history.getCompound("gates").equals(walk.history().getCompound("gates")),
                "Native clear counted once with no retained reservations or difficult Gate credit for regular E");
        report.put("returned_owner",p.getUUID());
        report.put("returned_mana",HunterMana.current(p));
        return true;
    }
    private static void defendParty(ServerPlayer p,net.minecraft.world.entity.Mob mob,boolean clear){
        if(age<nextAction||age-contactAt<24||mob.invulnerableTime>0)return;
        for(String name:List.of("bone_barrage","gaster_blaster")){
            if((!clear&&name.equals("gaster_blaster"))||AbilityCooldowns.remainingTicks(p,"huntersgates",name)>0)continue;
            var skill=PowerCatalog.get().abilities().get(name);
            require(skill!=null&&HunterSkills.hasLearned(p,skill.name())&&p.getMainHandItem().isEmpty()
                    &&p.getOffhandItem().isEmpty()&&followup.size()<256,"Bounded learned unarmed combat");
            partyAim(p,mob.getBoundingBox().getCenter());
            List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
            double before=HunterMana.current(p);
            var sub=NativeCastCommits.observe(p,60,receipts::add).orElseThrow();
            try{HunterAbilityRegistry.cast(p,skill.name());}finally{sub.close();}
            double after=HunterMana.current(p);
            int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",name);
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("age",age);row.put("before",before);row.put("after",after);row.put("cooldown",cooldown);
            row.put("root",name);row.put("target",mob.getUUID());
            followup.add(row);
            if(receipts.isEmpty()){
                require(before==after&&cooldown==0,"Refused follow-up has no cost or cooldown");
            }else{
                var event=receipts.getFirst();
                require(receipts.size()==1&&event.ability()==skill&&event.actorId().equals(p.getUUID())
                        &&event.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!event.borrowed()
                        &&event.paidAmount()>0&&before-after==event.paidAmount()&&cooldown>0,"Original paid follow-up");
                row.put("event",event.eventId());row.put("paid",event.paidAmount());
            }
            nextAction=age+24;
            return;
        }
    }
    private static final ArrayDeque<Walking.Point> advance=new ArrayDeque<>();
    private static final Map<UUID,net.minecraft.world.entity.Mob> originals=new LinkedHashMap<>();

    private static boolean deployedContact(ServerPlayer p){
        var world=p.serverLevel();
        if(contactAt!=0&&world==p.server.overworld())return partyHome(p);
        var id=(UUID)report.get("entered_instance");
        var instance=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(world).getInstance(id).orElseThrow();
        require(p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&world.dimension().equals(instance.dimension())
                &&instance.participants().contains(p.getUUID())&&(!instance.completed()||contactAt!=0)
                &&id.toString().equals(p.getPersistentData().getString("slr_dungeon_instance"))
                &&walk.gate().getUUID().equals(p.getPersistentData().getUUID("hs_active_gate")),
                "Original live party inside its registered encounter");
        report.put("location",p.position().toString());
        report.put("party_steps",steps);
        if(shotAt!=0&&contactAt==0){
            if(age-shotAt<=12||age-shotAt==60){
                var original=originals.get((UUID)report.get("aimed"));
                chargeView.add(Map.of("delay",age-shotAt,"owner",p.position().toString(),
                        "target",original.position().toString(),"alive",original.isAlive(),
                        "visible",original.isAlive()&&p.hasLineOfSight(original),
                        "hp",original.getHealth(),"hurt",original.invulnerableTime));
                report.put("charge_observations",chargeView);
            }
            report.put("opening_casts",casts.stream().limit(8).map(c->Map.of("id",c.eventId(),
                    "ability",c.abilityId(),"actor",c.actorId(),"paid",c.paidAmount(),"tick",c.tick())).toList());
            require(age-shotAt<=60&&casts.size()==1,"One timely native commitment against a tracked encounter");
            if(contacts.isEmpty())return false;
            var hit=contacts.getFirst();
            var victim=hit.originalTarget();
            require(originals.get(victim.getUUID())==victim&&hit.actor()==p
                    &&casts.getFirst().eventId().equals(hit.nativeInvocation())
                    &&hit.continuingDebit().isEmpty()&&hit.actualHealthAndAbsorptionLost()>0
                    &&hit.submittedNativeDamageMaximum()>0,"Observed original funded encounter loss");
            report.put("damage_event",hit.event());
            report.put("target",victim.getUUID());
            report.put("loss",hit.actualHealthAndAbsorptionLost());
            report.put("hit_delay",age-shotAt);
            watch.close();damageWatch.close();
            if(!RETURN_CHECK)return true;
            require(age<=600&&age>=shotAt,"Timely first paid contact");
            require(!RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge(),
                    "Same manual choice at first hit");
            report.put("contact_age",contactAt=age);
            // Restore the actual original preference after the single-shot
            // observation closes. Further defensive casts pay normally.
            if(Boolean.TRUE.equals(report.get("opening_automatic_before"))){
                var pref=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var restored=new RangedPreferences(pref.revision(),pref.gaster(),pref.bones(),pref.gravity(),
                        pref.utility(),pref.authority(),pref.spending(),pref.reserveMana(),true);
                require(RangedPreferencesStore.update(p,pref.revision(),restored).status()==RangedPreferencesStore.Status.SAVED
                                &&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(restored.nextRevision()),
                        "Restore personal automatic evasion after contact");
            }
            report.put("field_automatic",RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge());
            report.put("followup",followup);
            advance.clear();
            return false;
        }
        // Dimension travel retires the original family session. Do not attach
        // damage observations or spend the first attack against a pending owner.
        boolean ready=RangedPlayerSessions.ready(p).filter(s->s.current(p)).isPresent();
        boolean eligible=PowerCombat.eligible(p,com.huntersandgates.power.PowerFamily.SANS);
        if(!ready||!eligible){
            report.put("last_pending_tick",age);
            report.put("pending_custody",RangedPlayerSessions.pendingReason(p));
            report.put("pending_eligible",eligible);
            report.put("pending_session_ready",ready);
            report.put("pending_travel",p.isChangingDimension());
            if(contactAt==0)require(casts.isEmpty()&&watch==null&&damageWatch==null,"No contact while reacquiring native custody");
            else require(exitAt>0,"Do not continue fighting after losing the active owner");
            return false;
        }
        report.putIfAbsent("dungeon_ready_tick",age);
        originals.clear();
        List<Walking.Region> regions=new ArrayList<>();
        for(var placed:instance.rooms())regions.add(new Walking.Region(bounds(placed.bounds()),false));
        for(var c:instance.carvedConnections())regions.add(new Walking.Region(bounds(c),true));
        var here=point(p.position());
        double best=Double.POSITIVE_INFINITY;
        Walking.Box goal=null;
        int room=-1;
        for(var e:instance.encounters()){
            for(var key:e.trackedMobs()){
                if(!(world.getEntity(key) instanceof net.minecraft.world.entity.Mob mob)||!mob.isAlive()||mob.isNoAi())continue;
                var data=mob.getPersistentData();
                require(data.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                        &&id.toString().equals(data.getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                        &&e.key().equals(data.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG))
                        &&e.markers().stream().anyMatch(m->m.id().equals(data.getString(DungeonMobLevelAdapter.MARKER_TAG))),
                        "Original Gate instance, encounter and marker");
                if(p.canAttack(mob)&&!p.isAlliedTo(mob))originals.put(key,mob);
            }
            if(e.activated()||(contactAt==0?e.boss():e.completed()))continue;
            for(var m:e.markers())for(int i=0;i<instance.rooms().size();i++){
                if(!instance.rooms().get(i).bounds().contains(m.position()))continue;
                var area=e.triggerBounds().map(NativeSharedMonarchGodContinuation::bounds).orElse(regions.get(i).bounds());
                double dist=area.horizontalDistance(here);
                if(dist<best){best=dist;goal=area;room=i;}
            }
        }
        report.put("encounters",instance.encounters().size());report.put("live",originals.size());
        // The first long diagonal at 17.775 blocks exhausted 4096 units.
        // Approach through supported floor first. Never retry a refused shot
        // or treat a clear player sight line as a verified muzzle path.
        final double engagement=10;
        var laneTerrain=walkingTerrain(world,p);
        net.minecraft.world.entity.Mob foe=null;
        if(contactAt==0){
            // A hurt or rapidly moving opponent in front must not hide a
            // second exposed target. Each sighting belongs to its own body.
            var visible=originals.values().stream().filter(m->!m.isInvisible()
                    &&p.distanceToSqr(m)<=engagement*engagement&&p.hasLineOfSight(m)
                    &&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(p,m))
                    .sorted(Comparator.comparingDouble(m->p.distanceToSqr(m))).limit(16).toList();
            aimHolds.keySet().removeIf(key->visible.stream().noneMatch(m->m.getUUID().equals(key)));
            if(!visible.isEmpty())seenTicks++;
            boolean waitingForPose=false;
            if(!visible.isEmpty()&&visible.getFirst().invulnerableTime>0)hurtTicks++;
            for(var candidate:visible){
                if(candidate.invulnerableTime>0||!Walking.standardLane(here,point(candidate.getEyePosition()),laneTerrain))continue;
                var hold=aimHolds.computeIfAbsent(candidate.getUUID(),key->new Walking.SightHold());
                if(!hold.settled(candidate.getUUID(),age,point(candidate.getBoundingBox().getCenter()))){
                    waitingForPose=true;continue;
                }
                foe=candidate;break;
            }
            if(waitingForPose||foe!=null)exposedTicks++;
            report.put("opening_view",Map.of("visible_ticks",seenTicks,"closest_hurt_ticks",hurtTicks,
                    "ready_lane_ticks",exposedTicks,"current_visible",visible.size(),"age",age));
            if(waitingForPose&&foe==null)return false;
        }
        net.minecraft.world.entity.Entity pursuit=null;
        boolean exiting=instance.completed();
        if(contactAt!=0){
            report.put("field_hp",p.getHealth());
            if(age%100==0)System.out.println("HG_PARTY_FIELD age="+age+" hp="+p.getHealth()+" pos="+p.position()
                    +" live="+originals.size()+" done="+instance.encounters().stream().filter(e->e.completed()).count()
                    +" steps="+steps+" attempts="+followup.size()+" complete="+exiting+" room="+room);
            if(exiting){
                report.putIfAbsent("completed_tick",age);
                if(exitAt!=0)return false;
                var exits=world.getEntitiesOfClass(net.solocraft.entity.Portal12Entity.class,
                        p.getBoundingBox().inflate(64),e->e.isAlive()&&!e.isRemoved());
                require(exits.size()<=1,"Only the original exit may be used");
                if(exits.isEmpty())return false;
                var portal=exits.getFirst();
                if(portalId==null){portalId=portal.getUUID();advance.clear();}
                require(portalId.equals(portal.getUUID()),"Track the same exit");
                if(p.canInteractWithEntity(portal,0)&&p.hasLineOfSight(portal)){
                    partyAim(p,portal.getEyePosition());
                    report.put("exit_tick",exitAt=age);report.put("portal",portalId);
                    portal.mobInteract(p,net.minecraft.world.InteractionHand.MAIN_HAND);
                    return false;
                }
                pursuit=portal;room=Walking.pursuitRegion(regions,here,point(portal.position()));
            }else{
                var near=originals.values().stream().filter(m->!m.isInvisible()&&p.distanceToSqr(m)<=100&&p.hasLineOfSight(m))
                        .sorted(Comparator.comparingDouble(m->p.distanceToSqr(m))).limit(17).toList();
                if(!near.isEmpty()){
                    var target=near.getFirst();
                    defendParty(p,target,Walking.standardLane(here,point(target.getEyePosition()),laneTerrain));
                    if(p.distanceToSqr(target)<36&&PowerCombat.hasLoadedBlockSupport(world,p)){
                        double lift=Math.min(.6,Math.max(0,p.maxUpStep()));
                        var dest=near.size()==1?Walking.withdraw(here,point(target.position()),List.of(point(target.position())),
                                box(p.getBoundingBox().move(p.position().scale(-1))),lift,laneTerrain,
                                at->regions.stream().anyMatch(r->r.bounds().contains(at))):Walking.spaceGroup(here,point(target.position()),near.stream().map(m->point(m.position())).toList(),
                                box(p.getBoundingBox().move(p.position().scale(-1))),lift,laneTerrain,
                                at->regions.stream().anyMatch(r->r.bounds().contains(at)));
                        if(dest!=null){advance.clear();partyStep(p,dest,lift);}
                    }
                    return false;
                }
                if(!originals.isEmpty())room=-1;
            }
            foe=null;
        }
        // A dormant trigger across several rooms is not a reason to
        // walk past combatants already released by the original encounter.
        // Preserve the dormant destination if no connected body exists.
        if(!exiting&&foe==null&&!originals.isEmpty()){
            for(var mob:originals.values().stream().sorted(Comparator.comparingDouble(m->p.distanceToSqr(m))).limit(32).toList()){
                int index=Walking.pursuitRegion(regions,here,point(mob.position()));
                if(index>=0){pursuit=mob;room=index;break;}
            }
            report.put("pursuit",pursuit==null?"none":pursuit.getUUID().toString());
        }
        report.put("next_room",room);
        if(foe!=null){
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||foe.invulnerableTime>0)return false;
            var d=foe.getBoundingBox().getCenter().subtract(p.getEyePosition());
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot(
                    (float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())),p.onGround()));
            require(p.getLookAngle().dot(d.normalize())>.999&&p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),
                    "Native aim and unarmed placement");
            var skill=PowerCatalog.get().abilities().get("gaster_blaster");
            watch=NativeCastCommits.observe(p,60,casts::add).orElseThrow();
            damageWatch=FamilyDamageObservations.open(p,()->true,t->originals.get(t.getUUID())==t,contacts::add)
                    .orElseThrow(()->new AssertionError("Paid damage observation refused after current native eligibility"));
            double before=HunterMana.current(p);
            shotAt=age;report.put("shot_tick",age);report.put("aimed",foe.getUUID());report.put("originals",List.copyOf(originals.keySet()));
            // Observe the original input once. A second preflight would spend
            // the same native visibility/geometry work allowance a second time.
            var runtime=com.huntersandgates.families.sans.ranged.RangedCombatRuntime.current(p).orElseThrow();
            int initialWork=runtime.observation().currentWorkUnits();
            var feedback=TestHunters.observeNativeCastFeedback(body.channel,()->HunterAbilityRegistry.cast(p,skill.name()));
            int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster");
            report.put("shot_feedback",Map.of("returned",feedback.nativeReturned(),"messages",feedback.messages(),
                    "truncated",feedback.truncated(),"initial_work",initialWork,"final_work",runtime.observation().currentWorkUnits(),
                    "before",before,"after",HunterMana.current(p),"cooldown",cooldown,"receipts",casts.size()));
            report.put("shot_pose",Map.of("target",foe.position(),"eye",p.getEyePosition(),"direction",p.getLookAngle(),
                    "distance",p.distanceTo(foe),"visible",p.hasLineOfSight(foe),"alive",foe.isAlive(),"actor_hp",p.getHealth(),
                    "target_hp",foe.getHealth(),"learned",HunterSkills.hasLearned(p,skill.name())));
            require(casts.size()==1&&casts.getFirst().actorId().equals(p.getUUID())&&casts.getFirst().ability()==skill
                    &&!casts.getFirst().borrowed()&&casts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&casts.getFirst().paidAmount()>0&&before-HunterMana.current(p)==casts.getFirst().paidAmount()
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0,"One paid native dungeon shot: "+report.get("shot_feedback"));
            report.put("paid",casts.getFirst().paidAmount());report.put("commit",casts.getFirst().eventId());
            return false;
        }
        boolean grounded=PowerCombat.hasLoadedBlockSupport(world,p);
        report.put("supported",grounded);
        if(room<0||!grounded)return false;
        var terrain=walkingTerrain(world,p);
        var shape=box(p.getBoundingBox().move(p.position().scale(-1)));
        double step=Math.min(.6,Math.max(0,p.maxUpStep()));
        if(advance.isEmpty()||(age-enteredAt)%20==0){
            advance.clear();
            var route=Walking.regions(regions,here,Set.of(room));
            report.put("route",route);
            if(route.isEmpty())return false;
            var current=regions.get(route.getFirst()).bounds();
            var next=route.size()>1?regions.get(route.get(1)).bounds():current;
            var destination=route.size()>1?next:goal;
            var target=pursuit;
            boolean approach=route.size()==1&&target!=null;
            int[] inspected={0};
            var plan=Walking.search(here,4096,48,at->Walking.departures(here,at,shape,step,terrain,
                    pos->current.contains(pos)||next.contains(pos)),
                    approach&&exiting?at->Walking.inReach(at,p.getEyeHeight(),box(target.getBoundingBox()),p.entityInteractionRange())
                            &&PowerCombat.blockedEnd(world,p,vector(at).add(0,p.getEyeHeight(),0),target.getEyePosition())
                                    .distanceToSqr(target.getEyePosition())<1e-8
                    :approach?at->vector(at).distanceToSqr(target.position())<=engagement*engagement
                            &&PowerCombat.blockedEnd(world,p,vector(at).add(0,p.getEyeHeight(),0),target.getEyePosition())
                                    .distanceToSqr(target.getEyePosition())<1e-8
                            &&++inspected[0]<=96&&Walking.standardLane(at,point(target.getEyePosition()),laneTerrain):destination::contains,
                    approach?at->at.horizontalDistance(point(target.position())):destination::horizontalDistance);
            advance.addAll(plan.points());report.put("searched",plan.visited());
            report.put("waypoints",plan.points().size());
            report.put("plan_age",age);
            report.put("plan_origin",here.toString());
            report.put("lanes_inspected",Math.min(96,inspected[0]));report.put("complete_path",plan.complete());
        }
        while(!advance.isEmpty()&&vector(advance.peekFirst()).distanceToSqr(p.position())<1e-8)advance.removeFirst();
        if(advance.isEmpty())return false;
        var next=Walking.advance(here,advance.peekFirst(),.24,shape,step,terrain,
                at->regions.stream().anyMatch(r->r.bounds().contains(at)));
        if(next==null){
            report.put("blocked_step",Map.of("age",age,"from",here.toString(),"toward",advance.peekFirst().toString(),"lift",step));
            advance.clear();return false;
        }
        partyStep(p,next,step);
        return false;
    }
    private static void partyStep(ServerPlayer p,Walking.Point next,double step){
        var world=p.serverLevel();
        var before=p.position();
        p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                next.x(),next.y(),next.z(),p.getYRot(),p.getXRot(),p.onGround()));
        require(Math.hypot(p.getX()-before.x,p.getZ()-before.z)<=.240001&&Math.abs(p.getY()-before.y)<=step+1e-6
                &&PowerCombat.hasLoadedBlockSupport(world,p),"Supported native dungeon movement");
        if(before.distanceToSqr(p.position())<1e-10){
            report.put("unmoved",Map.of("age",age,"from",before.toString(),"request",next.toString(),
                    "vehicle",p.isPassenger(),"sleeping",p.isSleeping(),"changing",p.isChangingDimension()));
            advance.clear();
        }else{steps++;report.put("last_step",age);}
    }

    private static Search walk;
    private static java.util.Set<UUID> walkers;
    private static int approachSteps,confirmedAt;
    private static boolean enterPublicTeam(ServerPlayer p){
        var gate=walk.gate();
        var data=p.getPersistentData();
        var id=gate.getUUID();
        require(p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator(),"Original live Survival registrant");
        if(confirmedAt==0){
            var view=GateNavigationService.snapshot(p);
            require(view.status()==GateNavigation.Status.REGISTERED&&view.target()!=null&&view.target().gate().equals(id)
                    &&GateNavigation.canGuide(view,p.level().dimension().location().toString())
                    &&data.hasUUID("hs_gate_pending_gate")&&data.getUUID("hs_gate_pending_gate").equals(id)
                    &&!data.contains("hs_active_gate")&&p.serverLevel().getEntity(id)==gate&&p.hasLineOfSight(gate)
                    &&PlayerGuildFunds.balance(p)==walk.funds()&&walk.history().equals(PowerPolicyServer.judgmentHistory(p)),
                    "Walk to the exact reserved entrance before confirming");
            if(p.distanceToSqr(gate)>16){
                var before=p.position();
                var delta=gate.position().subtract(before).multiply(1,0,1).normalize().scale(.2);
                var next=before.add(delta);
                require(approachSteps<32&&p.serverLevel().noCollision(p,p.getBoundingBox().move(delta))
                        &&p.serverLevel().getBlockState(net.minecraft.core.BlockPos.containing(next).below()).is(net.minecraft.world.level.block.Blocks.STONE),
                        "Clear supported walk on the observed test platform");
                float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
                p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                        next.x,next.y,next.z,yaw,0,p.onGround()));
                require(p.position().distanceToSqr(next)<1e-6&&p.distanceToSqr(gate)<gate.distanceToSqr(before),
                        "A real accepted movement packet must advance toward the registered entrance");
                report.put("approach_steps",++approachSteps);
                return false;
            }
            require(approachSteps>=18&&gate instanceof net.solocraft.entity.DatapackGateEntity,"Original physical approach");
            report.put("gate_distance",p.distanceTo(gate));
            ((net.solocraft.entity.DatapackGateEntity)gate).mobInteract(p,net.minecraft.world.InteractionHand.MAIN_HAND);
            confirmedAt=age;
            GateEntryManager.handleAction(p,gate.getStringUUID(),"confirm_public_team");
            require(data.hasUUID("hs_active_gate")&&data.getUUID("hs_active_gate").equals(id),
                    "Native confirmation must accept this Gate and team: "+GateEntryManager.buildSnapshot(p,gate,""));
            report.put("confirmed",true);
            return false;
        }
        require(data.hasUUID("hs_active_gate")&&data.getUUID("hs_active_gate").equals(id)&&age-confirmedAt<=480,
                "Original active Gate until native travel and helper deployment");
        if(p.serverLevel()==p.server.overworld()||data.getString("slr_dungeon_instance").isBlank())return false;
        var instanceId=UUID.fromString(data.getString("slr_dungeon_instance"));
        var instance=net.solocraft.dungeon.runtime.DungeonInstanceSavedData.get(p.serverLevel()).getInstance(instanceId).orElseThrow();
        var vars=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        require(vars.dungeoning&&instance.participants().contains(p.getUUID())&&!instance.completed()&&!instance.rooms().isEmpty()
                &&instanceId.toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                &&instance.dungeonId().toString().equals("slrdungeons:goblin_ruins"),"Native player inside the reserved dungeon");
        report.put("entered_instance",instanceId);report.put("physical_rooms",instance.rooms().size());
        var deployed=data.getList("hs_active_gate_npcs",net.minecraft.nbt.Tag.TAG_COMPOUND);
        report.put("deployment_rows",deployed.size());
        var bodies=new java.util.LinkedHashMap<UUID,UUID>();
        for(int i=0;i<deployed.size();i++){
            var tag=deployed.getCompound(i);
            require(tag.hasUUID("id")&&tag.hasUUID("profile")&&!tag.getBoolean("dead"),"Live independent deployment row");
            var profile=tag.getUUID("profile");var key=tag.getUUID("id");
            require(walkers.contains(profile)&&!bodies.containsValue(key)&&bodies.putIfAbsent(profile,key)==null,
                    "Unique selected helper, one actual entity per profile");
            if(p.serverLevel().getEntity(key)==null)return false;
            require(p.serverLevel().getEntity(key) instanceof net.solocraft.entity.HunterEntity h&&h.isAlive()
                    &&!h.isRemoved()&&!h.isNoAi(),"Living native Hunter on this side of the Gate");
        }
        if(!walkers.equals(bodies.keySet()))return false;
        require(GateEntryManager.isOccupied(gate)&&data.getBoolean("hs_active_gate_entered")
                &&PowerPolicyServer.judgmentHistory(p).equals(walk.history())
                &&com.huntersandgates.society.SocietyServices.state(p.server).civic().registration(p.getUUID()).raids()==0,
                "Entry alone grants no clear or Judgment milestone");
        report.put("deployed",bodies);report.put("deployment_ticks",age-confirmedAt);
        report.put("raid_clear_qualified",false);
        return true;
    }

    // Separate negative and positive scenarios. The original D-only
    // reservation case stays intact and still requires an actual roster.
    private static final boolean PAIR=Boolean.getBoolean("huntersgates.associationGatePair");
    private static final boolean LOGOUT_CHECK=Boolean.getBoolean("huntersgates.associationPartyLogout");
    private static boolean searchingD(){return PAIR&&PHASE.equals("first")&&!report.containsKey("declined_gate");}
    private static boolean logoutCheck(){return LOGOUT_CHECK&&PHASE.equals("reopen");}
    private static void searchGoblinRuins(ServerPlayer p,net.minecraft.world.phys.Vec3 pos,UUID previous){
        var level=p.serverLevel();
        var gate=net.solocraft.init.SololevelingModEntities.DATAPACK_GATE.get().create(level);
        require(gate!=null,"Native E dungeon factory");
        gate.setPos(pos);
        net.solocraft.dungeon.DatapackDungeonGateHandler.initializeSpawn(gate,net.minecraft.world.entity.MobSpawnType.COMMAND);
        require(net.solocraft.dungeon.DatapackDungeonGateHandler.bind(gate,
                net.minecraft.resources.ResourceLocation.parse("slrdungeons:goblin_ruins"),
                net.solocraft.dungeon.ProceduralDungeonRank.E)&&level.addFreshEntity(gate)
                &&!gate.getUUID().equals(previous)&&p.hasLineOfSight(gate),"Distinct original E-rank Goblin Ruins");
        checkFinder(p,gate);
    }

    private static void checkFinder(ServerPlayer p,net.minecraft.world.entity.Entity gate){
        var data=p.getPersistentData();
        var id=gate.getUUID();
        long wallet=PlayerGuildFunds.balance(p);
        require(finderEmpty(p)&&!GateEntryManager.isOccupied(gate),"Reading did not reserve a team");
        String response=GateEntryManager.startRemoteMatchmaking(p,id.toString());
        report.put(searchingD()?"declined_response":"finder_response",response);
        report.put(searchingD()?"first_gate":"reservation_gate",id);
        var view=GateNavigationService.snapshot(p);
        var target=view.target();
        require(data.hasUUID("hs_raid_finder_gate")&&id.equals(data.getUUID("hs_raid_finder_gate"))
                &&view.status()==GateNavigation.Status.REGISTERED&&target!=null&&id.equals(target.gate())
                &&GateNavigation.canGuide(view,p.level().dimension().location().toString())
                &&new net.minecraft.core.BlockPos(target.x(),target.y(),target.z()).equals(gate.blockPosition()),
                "Real Finder action points at this exact entrance: "+response+" "+view);
        var guide=GateNavigation.guidance(target,p.getX(),p.getY(),p.getZ(),p.getYRot());
        report.put("finder_direction",guide.cardinal());
        report.put("finder_distance",guide.blocks());
        require(guide.cardinal().equals(PHASE.equals("party")?"S":"E")&&guide.blocks()>=7&&guide.blocks()<=9,"Correct bearing to the nearby entrance");
        waiting=new Search(gate,wallet,age,PowerPolicyServer.judgmentHistory(p).copy(),response);
        observeTeam(p);
    }

    // Remote matching is asynchronous. The native manager polls each 100
    // world ticks. Do not repeat its action, invoke its tick, change a
    // helper or grant a permit. The original total 600-tick limit applies.
    private static boolean observeTeam(ServerPlayer p){
        var gate=waiting.gate();
        var id=gate.getUUID();
        var data=p.getPersistentData();
        var response=waiting.feedback();
        long wallet=waiting.funds();
        int elapsed=age-waiting.started();
        report.put(searchingD()?"declined_elapsed":"finder_elapsed",elapsed);
        require(p.isAlive()&&gate.isAlive()&&p.serverLevel().getEntity(id)==gate&&p.hasLineOfSight(gate)
                &&data.hasUUID("hs_raid_finder_gate")&&id.equals(data.getUUID("hs_raid_finder_gate"))
                &&GateNavigationService.snapshot(p).status()==GateNavigation.Status.REGISTERED
                &&!data.contains("hs_active_gate")&&!GateEntryManager.isOccupied(gate)
                &&wallet==PlayerGuildFunds.balance(p)&&waiting.history().equals(PowerPolicyServer.judgmentHistory(p))
                &&com.huntersandgates.society.SocietyServices.state(p.server).civic().registration(p.getUUID()).raids()==0,
                "Same visible unentered Gate, original wallet, history and registration while matching");
        if(elapsed%100==0||data.hasUUID("hs_gate_pending_gate")){
            var view=GateEntryManager.buildSnapshot(p,gate,"");
            report.put((searchingD()?"declined_poll_":"finder_poll_")+elapsed,Map.of("search",view.getBoolean("matchmaking"),
                    "ready",view.getBoolean("publicPartyReady"),"selected",view.getBoolean("publicPartySelected"),
                    "helpers",view.getList("helpers",net.minecraft.nbt.Tag.TAG_COMPOUND).size(),
                    "available",view.getInt("availableIndependentHunters"),"minimum",view.getInt("publicMinimumHunters"),
                    "target_power",view.getLong("targetPower"),"team_power",view.getLong("partyPower"),
                    "hunter_power",view.getLong("hunterPower"),"world_tick",p.level().getGameTime()));
        }
        if(searchingD()){
            require(!data.hasUUID("hs_gate_pending_gate")&&data.hasUUID("hs_gate_matchmaking_gate")
                    &&id.equals(data.getUUID("hs_gate_matchmaking_gate"))&&data.getBoolean("hs_gate_matchmaking_remote"),
                    "Native search must stay pending for this underpowered team");
            if(elapsed<200)return false;
            var pendingView=GateEntryManager.buildSnapshot(p,gate,"");
            require(pendingView.getInt("gateRank")==2&&pendingView.getLong("targetPower")==2100
                    &&pendingView.getLong("partyPower")>0&&pendingView.getLong("partyPower")<1596
                    &&pendingView.getBoolean("matchmaking")&&!pendingView.getBoolean("publicPartyReady")
                    &&!pendingView.getBoolean("publicPartySelected"),"Two real cycles without a ready party");
            report.put("declined_cancel",GateEntryManager.cancelRaidFinder(p));
            require(finderEmpty(p)&&PlayerGuildFunds.balance(p)==wallet,"Withdraw the search without a charge");
            report.put("declined_gate",id);
            var pos=gate.position();
            waiting=null;
            gate.discard();
            searchGoblinRuins(p,pos,id);
            return waiting==null;
        }
        if(!data.hasUUID("hs_gate_pending_gate")){
            require(data.hasUUID("hs_gate_matchmaking_gate")&&id.equals(data.getUUID("hs_gate_matchmaking_gate"))
                    &&data.getBoolean("hs_gate_matchmaking_remote")&&elapsed<210,
                    "Expected an actual ready team after two native search cycles: "+response);
            return false;
        }
        var pending=data.getList("hs_gate_pending_helpers",net.minecraft.nbt.Tag.TAG_COMPOUND);
        var selected=new HashSet<UUID>();
        for(int i=0;i<pending.size();i++){
            var row=pending.getCompound(i);
            require(row.hasUUID("id")&&selected.add(row.getUUID("id")),"Unique native helper");
        }
        var held=new HashSet<UUID>();
        for(var h:HunterSocietySavedData.get(p.server.overworld()).allHunterProfiles()){
            if(!p.getUUID().equals(h.publicContractOwnerId))continue;
            require(id.equals(h.publicContractGateId)&&h.isIndependent()&&held.add(h.hunterId)
                    &&h.hasActivePublicContractReservation(p.level().getGameTime()),"Live independent reservation");
        }
        report.put("finder_selected",selected);
        report.put("finder_reserved",held);
        require(selected.size()>=2&&held.equals(selected)&&data.hasUUID("hs_gate_pending_gate")
                &&id.equals(data.getUUID("hs_gate_pending_gate"))&&data.getBoolean("hs_gate_pending_remote")
                &&!data.hasUUID("hs_active_gate")&&!GateEntryManager.isOccupied(gate)
                &&wallet==PlayerGuildFunds.balance(p),"Ready temporary party before entry: "+response);
        if(PHASE.equals("party")){
            walk=waiting;
            walkers=java.util.Set.copyOf(selected);
            waiting=null;
            return false;
        }
        if(logoutCheck()){
            // Keep the real pending reservation alive until PlayerList.remove.
            // The third JVM must find no owner, target or pending team.
            report.put("reserved_at_exit",true);
            waiting=null;
            return true;
        }
        report.put("finder_cancel",GateEntryManager.cancelRaidFinder(p));
        require(finderEmpty(p)&&!GateEntryManager.isOccupied(gate)&&wallet==PlayerGuildFunds.balance(p),
                "Cancellation releases the team and compass without opening the Gate or charging the wallet");
        report.put("finder_released",true);
        waiting=null;
        gate.discard();
        return true;
    }

    // One temporary controlled Gate after the actual paid attack. The request
    // runs at player permission and must never authorize entry or mint credit.
    private static void checkReadiness(ServerPlayer p)throws Exception{
        var level=p.serverLevel();
        var gate=net.solocraft.init.SololevelingModEntities.DATAPACK_GATE.get().create(level);
        require(gate!=null,"Original native Gate entity factory");
        gate.setPos(p.position().add(8,0,0));
        net.solocraft.dungeon.DatapackDungeonGateHandler.initializeSpawn(gate,net.minecraft.world.entity.MobSpawnType.COMMAND);
        require(net.solocraft.dungeon.DatapackDungeonGateHandler.bind(gate,
                net.minecraft.resources.ResourceLocation.parse("slrdungeons:blood_catacombs"),
                net.solocraft.dungeon.ProceduralDungeonRank.D),"Register the original D-rank dungeon");
        require(level.addFreshEntity(gate),"Controlled Gate enters the actual server");
        try{
            require(com.huntersandgates.society.gate.GateAccessService.nearestGate(p)==gate
                    &&p.hasLineOfSight(gate)&&!p.getPersistentData().hasUUID("hs_active_gate"),"Visible Gate and no raid");
            body.acknowledge();
            body.feedback.clear();
            var source=p.createCommandSourceStack().withPermission(0);
            int remain=AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster");
            var expected="Skills cooling down · Gaster "+((remain+19)/20)+"s";
            var history=PowerPolicyServer.judgmentHistory(p);
            double mana=HunterMana.current(p);
            int code=p.server.getCommands().getDispatcher().execute("huntergates readiness",source);
            body.acknowledge();
            report.put("readiness",List.copyOf(body.feedback));
            report.put("readiness_gate",gate.getUUID());
            report.put("readiness_ticks",remain);
            require(code==1&&remain>0&&remain<=240&&body.feedback.stream().filter(expected::equals).count()==1
                    &&body.feedback.stream().anyMatch(line->line.startsWith("Your native power is ")),
                    "Original command must deliver one private active cooldown and power estimate, got "+body.feedback);
            require(mana==HunterMana.current(p)&&casts.size()==1
                    &&remain==AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")
                    &&history.equals(PowerPolicyServer.judgmentHistory(p))
                    &&!p.getPersistentData().hasUUID("hs_active_gate")
                    &&com.huntersandgates.society.SocietyServices.state(p.server).civic().registration(p.getUUID()).raids()==0,
                    "Reading readiness leaves payment, clock, raid and mastery alone");
            if(PAIR)require(body.feedback.stream().anyMatch(line->line.contains("No suitable team")),
                    "A listed pool alone is not a ready team");
            checkFinder(p,gate);
            require(mana==HunterMana.current(p)&&casts.size()==1
                    &&remain==AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")
                    &&history.equals(PowerPolicyServer.judgmentHistory(p))
                    &&com.huntersandgates.society.SocietyServices.state(p.server).civic().registration(p.getUUID()).raids()==0,
                    "Reserving and withdrawing confer no raid or progression credit");
        }finally{if(waiting==null&&!gate.isRemoved())gate.discard();}
    }

    private static boolean paidContact(ServerPlayer p){
        boolean combo=PHASE.equals("rotation")||advancedStudy();
        String skill=combo&&rotation.size()%3!=1?"bone_barrage":"gaster_blaster";
        if(target==null){
            if(checkedOriginal&&(age-lastHit<25||AbilityCooldowns.remainingTicks(p,"huntersgates",skill)>0))
                return false;
            if(body.controls==null||body.controls.status()!=com.huntersandgates.monarch.input.MonarchControlStatePacket.Status.READY)return false;
            var display=com.huntersandgates.monarch.input.MonarchInputHost.rangedDisplaySession(p).orElseThrow();
            require(display.equals(body.controls.session())&&!display.equals(com.huntersandgates.power.PowerCombat.castSession(p)),
                    "The public display epoch follows actual controls and never exports cast custody");
            int slot=-1;
            for(int i=0;i<p.getInventory().getContainerSize();i++){
                var item=p.getInventory().getItem(i);
                if(!item.isEmpty())inventory.put(i,item.copy());
                else if(i<9&&slot<0)slot=i;
            }
            require(slot>=0,"Free unarmed hotbar slot required");
            p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(slot));
            p.setXRot(0);p.setYRot(0);body.acknowledge();
            // Two Intermediate blasters can kill an ordinary zombie outright.
            // A dead target cannot retain a live Karma mark. Observe the same
            // paid attack against a naturally sturdier hostile during practice.
            target=combo||PHASE.equals("practice")
                    ?new net.minecraft.world.entity.monster.Ravager(net.minecraft.world.entity.EntityType.RAVAGER,p.serverLevel())
                    :new Zombie(net.minecraft.world.entity.EntityType.ZOMBIE,p.serverLevel());
            target.setPos(p.getX(),p.getY(),p.getZ()+11);
            require(p.serverLevel().addFreshEntity(target),"Real hostile joined");
            target.setTarget(p);health=target.getHealth();contactStart=age;
            var before=PowerProgression.get(p).orElseThrow();
            com.huntersandgates.progression.PowerMasteryEvents.control(p,target,"sans_soul_grip",true);
            require(before.equals(PowerProgression.get(p).orElseThrow()),"Copied control rejected");
            report.put("copied_control_rejected",true);
            return false;
        }
        if(combo){
            report.put("last_aim",Map.of("age",age,"target",target.getUUID(),"feet",target.position(),
                    "player",p.position(),"alive",target.isAlive(),"hp",target.getHealth(),
                    "hurt_window",target.invulnerableTime,"visible",p.hasLineOfSight(target),
                    "cast_count",casts.size(),"skill",skill));
        }
        require(age-contactStart<60,"Unarmed "+skill+" must commit and damage the original hostile");
        if(age-contactStart==3){
            require(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty()&&health==target.getHealth(),"Unarmed against intact target");
            var ability=PowerCatalog.get().abilities().get(skill);
            watch=NativeCastCommits.observe(p,60,casts::add).orElseThrow();
            double mana=HunterMana.current(p);
            report.put("mana_before",mana);
            HunterAbilityRegistry.cast(p,ability.name());
            report.put("mana_after",HunterMana.current(p));
            require(casts.size()==1&&casts.getFirst().ability()==ability&&casts.getFirst().actorId().equals(p.getUUID())
                    &&!casts.getFirst().borrowed()&&casts.getFirst().paidAmount()>0
                    &&casts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&mana-HunterMana.current(p)==casts.getFirst().paidAmount()
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",skill)>0,"One native payment and cooldown");
            if(PHASE.equals("first")){
                int ticks=AbilityCooldowns.remainingTicks(p,"huntersgates",skill);
                var bank=HunterMana.current(p);
                var original=p.getPersistentData().copy();
                var timers=com.huntersandgates.families.sans.ranged.RangedHudTelemetry.gateCooldowns(p);
                report.put("opening_cooldowns",timers);
                require(skill.equals("gaster_blaster")&&ticks==240&&timers.equals("Skills cooling down · Gaster 12s")
                        &&original.equals(p.getPersistentData())&&bank==HunterMana.current(p)&&casts.size()==1
                        &&ticks==AbilityCooldowns.remainingTicks(p,"huntersgates",skill),
                        "Private Gate timer reports the paid opening without changing native state");
            }
            if(PHASE.equals("practice")){
                int cd=AbilityCooldowns.remainingTicks(p,"huntersgates",skill);
                require(cd==240,"Full native Gaster cooldown for every practice commitment");
                report.put("practice_cd",cd);
            }
            report.put("paid",casts.getFirst().paidAmount());
            return false;
        }
        if(casts.isEmpty()||target.getHealth()>=health)return false;
        require(casts.size()==1&&target.getLastHurtByMob()==p&&!target.isOnFire(),"Paid contact by this player");
        if(advancedStudy())studyHit(p,skill);
        else if(combo)rotationHit(p,skill);
        else if(PHASE.equals("practice"))practiceOutcome(p);
        else if(checkedOriginal)reopenedOutcome(p);
        else verifyProgress(p,target.getUUID());
        inventory.forEach((slot,item)->require(net.minecraft.world.item.ItemStack.matches(item,p.getInventory().getItem(slot)),
                "Original registration items remain in place"));
        report.put("loss",health-target.getHealth());
        watch.close();target.discard();
        if(checkedOriginal){
            casts.clear();target=null;
            if(advancedStudy())return rotation.size()==lessonLength();
            if(combo)return rotation.size()==9;
            if(PHASE.equals("practice"))return practice.size()==8;
            if(reopenedContacts.size()<3)return false;
        }
        return true;
    }
    private static final List<Map<String,Object>> practice=new ArrayList<>();
    private static final Set<UUID> practiceEvents=new HashSet<>();
    private static boolean practiceStep(ServerPlayer p,boolean starters){
        require(JudgmentAwakening.awakened(p)&&JudgmentControl.currentDisclosure(p)
                &&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                &&RangedUtilityController.eye(p).isEmpty(),"Same holder and disclosure, no active Eye after logout");
        var abilities=PowerCatalog.get().abilities();
        require(!HunterSkills.hasLearned(p,abilities.get("sans_soul_levitation").name()),
                "Practice cannot skip Expert flight requirement");
        if(age<45||!starters||!HunterSkills.hasLearned(p,abilities.get("sans_awakened_eye").name())
                ||RangedPlayerSessions.ready(p).filter(s->s.current(p)).isEmpty())return false;
        if(!checkedOriginal){
            var family=PowerProgression.get(p).orElseThrow().families().get("sans");
            var history=PowerPolicyServer.judgmentHistory(p);
            require(family.completed().contains("judgment_contact")&&!family.evidence().containsKey("judgment_practice")
                    &&history.getCompound("karma").size()==4&&history.getCompound("mastery_1").size()==1
                    &&history.size()==2,"Paid Eye must leave original practice and witnesses intact");
            checkedOriginal=true;
            report.put("explicit_disclosure",true);
        }
        // Let the native encounter lapse twice. No clock, cooldown or resource writes.
        if((practice.size()==3||practice.size()==6)&&age-lastHit<=600)return false;
        return paidContact(p);
    }
    private static void practiceOutcome(ServerPlayer p){
        var history=PowerPolicyServer.judgmentHistory(p);
        var receipt=PowerPolicyServer.judgmentReceipt(p);
        int n=practice.size()+1;
        var marks=history.getCompound("karma");
        String victim=target.getUUID().toString();
        require(target.isAlive()&&target.getHealth()>0&&target.getType()==net.minecraft.world.entity.EntityType.RAVAGER,
                "Practice requires a living target after the native hit, hp="+target.getHealth());
        require(marks.size()==4+n&&marks.hasUUID(victim)&&receipt.equals(marks.getUUID(victim))
                &&history.size()==(n==8?3:2),"Exactly one new bound mark per paid contact");
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        var progress=family.evidence().get("judgment_practice");
        UUID event;
        if(n<8){
            require(progress!=null&&progress.outcomes()==n&&progress.events().size()==n
                    &&progress.events().containsAll(practiceEvents)&&progress.targets().size()==n
                    &&progress.targets().contains(target.getUUID())&&progress.encounters().size()==1+(n-1)/3
                    &&!history.contains("mastery_2"),"Actual practice target, event and encounter counts at "+n);
            event=progress.events().stream().filter(id->!practiceEvents.contains(id)).findFirst().orElseThrow();
        }else{
            var witness=history.getCompound("mastery_2");
            require(progress==null&&family.completed().containsAll(Set.of("judgment_contact","judgment_practice"))
                    &&witness.size()==1,"Advanced on the eighth useful outcome");
            String id=witness.getAllKeys().iterator().next();
            require(witness.hasUUID(id)&&receipt.equals(witness.getUUID(id)),"Evaluation owns final practice witness");
            event=UUID.fromString(id);
        }
        var q=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p).orElseThrow();
        require(practiceEvents.add(event)&&q.current(p)&&q.tier().blasterPoints==(n<8?2:3)
                &&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p)
                &&!com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.qualified(p),
                "Live tier and distinct practice events, no God or Manifestation");
        var hit=new LinkedHashMap<String,Object>(Map.of("before_hp",health,"after_hp",target.getHealth(),"age",age,"target",victim,"event",event.toString(),"paid",casts.getFirst().paidAmount(),
                "loss",health-target.getHealth(),"mana_before",report.get("mana_before"),"mana_after",report.get("mana_after"),
                "tier",q.tier().name()));
        hit.put("cooldown",report.get("practice_cd"));
        practice.add(Map.copyOf(hit));
        report.put("practice",practice);lastHit=age;
    }
    private static int eyeCastAt;
    private static UUID eyeSource;
    private static boolean paidEye(ServerPlayer p,boolean starters){
        var abilities=PowerCatalog.get().abilities();
        var eye=abilities.get("sans_awakened_eye");
        var flight=abilities.get("sans_soul_levitation");
        require(JudgmentAwakening.awakened(p)&&JudgmentControl.currentDisclosure(p)
                &&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                &&!HunterSkills.hasLearned(p,flight.name())
                &&PowerProgression.get(p).orElseThrow().families().get("sans").completed().contains("judgment_contact")
                &&com.huntersandgates.families.sans.ranged.JudgmentDevelopment.current(p)
                    ==com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.INTERMEDIATE,
                "Original Intermediate receipt, public category and unearned flight lock after second restart");
        report.put("explicit_disclosure",true);
        // The initial world/portfolio read above must work before controls are ready.
        // Combat qualification additionally requires a current live input session.
        var ready=RangedPlayerSessions.ready(p).filter(session->session.current(p)).isPresent();
        boolean controls=body.controls!=null
                &&body.controls.status()==com.huntersandgates.monarch.input.MonarchControlStatePacket.Status.READY;
        boolean learned=HunterSkills.hasLearned(p,eye.name());
        if(age==8){
            report.put("eye_join_ready",ready);
            report.put("eye_join_controls",controls);
            report.put("eye_join_learned",learned);
        }
        if(ready)report.putIfAbsent("eye_session_age",age);
        if(controls)report.putIfAbsent("eye_controls_age",age);
        if(learned)report.putIfAbsent("eye_learned_age",age);
        if(age<45||!starters||!ready||!controls)return false;
        var qualification=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p)
                .orElseThrow(()->new IllegalStateException("Live Intermediate combat qualification absent at age "+age));
        require(qualification.current(p)&&qualification.tier()
                ==com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.INTERMEDIATE,
                "Only the original live Intermediate can use Eye after restart");
        if(!learned)return false;
        require(p.getMainHandItem().isEmpty()&&!HunterMana.isFree(p),"Original unarmed paid character required");
        if(target==null){
            require(RangedUtilityController.eye(p).isEmpty(),"No active Eye carries over");
            p.setXRot(0);p.setYRot(0);body.acknowledge();
            target=new Zombie(net.minecraft.world.entity.EntityType.ZOMBIE,p.serverLevel());
            target.setPos(p.getX(),p.getY(),p.getZ()+11);
            require(p.serverLevel().addFreshEntity(target),"Observation hostile joined");
            target.setTarget(p);health=target.getHealth();contactStart=age;
            return false;
        }
        require(target.isAlive()&&target.getHealth()==health&&target.getLastHurtByMob()!=p,"Eye cannot deal free damage");
        if(age-contactStart<3)return false;
        if(eyeSource==null){
            double before=HunterMana.current(p);
            watch=NativeCastCommits.observe(p,60,casts::add).orElseThrow();
            HunterAbilityRegistry.cast(p,eye.name());
            var seen=RangedUtilityController.eye(p).orElseThrow();
            double after=HunterMana.current(p);
            int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",eye.id());
            require(casts.size()==1&&casts.getFirst().ability()==eye&&casts.getFirst().actorId().equals(p.getUUID())
                    &&!casts.getFirst().borrowed()&&casts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&casts.getFirst().paidAmount()==seen.manaPaid()&&seen.manaPaid()>0&&before-after==seen.manaPaid()
                    &&cooldown>0&&seen.active()&&seen.samples()==1&&seen.visibleTargets()==1,"One paid Eye on the visible hostile");
            eyeSource=seen.source();eyeCastAt=age;
            report.put("eye_source",eyeSource);report.put("eye_victim",target.getUUID());
            report.put("mana_before",before);report.put("mana_after",after);report.put("paid",seen.manaPaid());
            report.put("cooldown",cooldown);report.put("cast_age",age);
            HunterAbilityRegistry.cast(p,eye.name());
            require(casts.size()==1&&HunterMana.current(p)==after&&AbilityCooldowns.remainingTicks(p,"huntersgates",eye.id())==cooldown
                    &&RangedUtilityController.eye(p).orElseThrow().source().equals(eyeSource),"Repeat input cannot spend, refresh or replace Eye");
            report.put("repeat_blocked",true);
            return false;
        }
        var observed=RangedUtilityController.eye(p).orElseThrow();
        require(observed.source().equals(eyeSource)&&observed.active()&&casts.size()==1,"Original paid source retained");
        if(observed.samples()<2)return false;
        require(observed.samples()==2&&observed.visibleTargets()==1&&age-eyeCastAt==20,"Second live sample at native cadence");
        report.put("samples",observed.samples());report.put("visible",observed.visibleTargets());
        watch.close();target.discard();
        return true;
    }
    private static void verifyNativeFloor(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos start)throws Exception{
        // Call the original private predicate only in this disposable server.
        // A valid platform and obstructed body must still reach native checks.
        var predicate=Class.forName("fr.saruki.slrdungeons.dungeon.GateSeeding").getDeclaredMethod(
                "standable",net.minecraft.server.level.ServerLevel.class,net.minecraft.core.BlockPos.class);
        require(predicate.trySetAccessible(),"Pinned Gate site predicate");
        var stand=start.atY(280);
        require(Boolean.TRUE.equals(predicate.invoke(null,level,stand))
                &&Boolean.FALSE.equals(predicate.invoke(null,level,stand.below())),"Native floor and obstruction");
        var outside=start.offset(4096,0,0);
        require(!level.hasChunkAt(outside),"Fresh remote column");
        var missing=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,outside);
        require(missing.getY()==level.getMinBuildHeight()&&!level.hasChunkAt(missing)
                &&Boolean.FALSE.equals(predicate.invoke(null,level,missing))&&!level.hasChunkAt(missing)
                &&level.getChunkSource().getChunkNow(missing.getX()>>4,missing.getZ()>>4)==null,
                "No terrain generation to inspect a missing floor");
        report.put("gate_floor",Map.of("loaded_valid",true,"blocked_rejected",true,"unloaded_rejected",true,
                "chunk_loaded_after",false,"sentinel_y",missing.getY()));
    }
    private static FirstJobExposure exposure;

    private static int retryLogout=-1;
    private static final List<Map<String,Object>> retryDrain=new ArrayList<>();
    private static boolean step(MinecraftServer server,Path world)throws Exception{
        // Both controlled deaths and their respawn assertions already ran.
        // Only the second process stays up briefly after removing the player.
        // The first process must still stop immediately with retry outstanding.
        if(retryLogout>=0){
            int elapsed=server.getTickCount()-retryLogout;
            require(PHASE.equals("job-retry")&&elapsed>0&&elapsed<=100
                    &&server.getPlayerList().getPlayerCount()==0
                    &&server.overworld().getGameTime()==((Long)report.get("death_time"))+elapsed,
                    "Bounded empty-server observation after second disconnect");
            if(elapsed%20==0)retryDrain.add(exposure.observeShutdown(body.p,elapsed));
            return elapsed==100;
        }
        if(PHASE.equals("job-retry")){
            require(++age<=1500,"Bounded native re-entry and second exposure");
            if(age==1){
                var id=UUID.fromString(System.getProperty("huntersgates.judgment.player"));
                var prior=com.google.gson.JsonParser.parseString(Files.readString(world.getParent().resolve("job-death.json"))).getAsJsonObject();
                require(server.isDedicatedServer()&&server.overworld().getSeed()==9&&PowerPolicyServer.healthy(server)
                        &&com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                        &&!com.huntersandgates.release.Alpha1Profile.newMonarchsWorld()
                        &&Files.isRegularFile(world.resolve("playerdata").resolve(id+".dat"))
                        &&prior.get("run").getAsString().equals(RUN)&&prior.get("owner").getAsString().equals(id.toString())
                        &&prior.get("source").getAsString().equals(System.getProperty("huntersgates.associationSource"))
                        &&prior.get("pid").getAsLong()!=ProcessHandle.current().pid()
                        &&prior.get("status").getAsString().equals("passed")&&prior.get("stage").getAsString().equals("job-death"),
                        "Same stopped actor and successful native death in another process");
                body=new NativeSansRangedJourneyServer.Player(server,id);
                body.join();
                report.put("owner",id);report.put("controlled_start",true);report.put("earned_campaign_qualified",false);
                exposure=new FirstJobExposure(body,prior,report);
                return false;
            }
            body.acknowledge();
            if(!exposure.tick(body,report))return false;
            body.close();
            retryLogout=server.getTickCount();
            retryDrain.add(exposure.observeShutdown(body.p,0));
            report.put("after_logout",retryDrain);
            return false;
        }
        if(PHASE.equals("job-death")){
            require(++age<=1500,"Native dungeon exposure must finish within the original limit");
            if(age==1){
                var id=UUID.fromString(System.getProperty("huntersgates.judgment.player"));
                require(server.isDedicatedServer()&&server.overworld().getSeed()==9&&PowerPolicyServer.healthy(server)
                        &&com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                        &&com.huntersandgates.release.Alpha1Profile.newMonarchsWorld()
                        &&!Files.exists(world.resolve("playerdata").resolve(id+".dat")),"Fresh seed-9 Job control only");
                body=new NativeSansRangedJourneyServer.Player(server,id);
                body.join();
                exposure=new FirstJobExposure(body);
                report.put("owner",id);
                report.put("controlled_start",true);
                report.put("earned_campaign_qualified",false);
                return false;
            }
            body.acknowledge();
            if(!exposure.tick(body,report))return false;
            body.close();
            return true;
        }
        ++age;
        // Five independent 240-tick cooldowns plus two 600-tick encounter breaks
        // alone consume 2400 ticks, before initial login/aim and projectile travel.
        if(PHASE.equals("practice"))require(age<=5*240+2*600+300,"Three real encounters and eight paid attacks");
        else if(eliteStudy())require(age<=3400,"Bounded repeated paid strikes");
        else if(advancedStudy())require(age<=4800,"Six separate encounters with real recovery");
        else if(PHASE.equals("rotation"))require(age<=2400,"Three paid three-contact combinations");
        else if(contactAt!=0)require(RETURN_CHECK&&PHASE.equals("party")&&contactAt<=600&&age-contactAt<=6000,
                "Separate five minute dungeon continuation after timely paid contact");
        else if(checkedOriginal)require(age<=1200,"Post-restart cooldown and earned contact window expired");
        else require(age<=600,"Bounded native evaluation or starter readiness timed out");
        boolean first=PHASE.equals("first");
        if(age==1){
            var id=UUID.fromString(System.getProperty("huntersgates.judgment.player"));
            require(server.isDedicatedServer()&&PowerPolicyServer.healthy(server)
                    &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1
                    &&com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                    &&com.huntersandgates.release.Alpha1Profile.newMonarchsWorld()==first,"Authenticated world and lifecycle");
            require(Files.exists(world.resolve("playerdata").resolve(id+".dat"))!=first,"Expected player file lifecycle");
            // Keep the mandatory generated settlement. A small test platform above
            // spawn provides stable contact without replacing any terrain.
            if(first){
                var level=server.overworld();
                var start=level.getSharedSpawnPos();
                for(int x=-5;x<=(GATE_CHECK?10:5);x++)for(int z=-3;z<=14;z++){
                    var floor=new net.minecraft.core.BlockPos(start.getX()+x,279,start.getZ()+z);
                    for(int y=0;y<=14;y++)require(level.isEmptyBlock(floor.above(y)),"Clear test platform required");
                    level.setBlockAndUpdate(floor,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    // Keep sunlight from damaging the target before the paid hit.
                    level.setBlockAndUpdate(floor.above(14),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
                verifyNativeFloor(level,start);
            }
            body=new NativeSansRangedJourneyServer.Player(server,id);
            body.join();
            if(first){
                var start=server.overworld().getSharedSpawnPos();
                body.p.teleportTo(start.getX()+.5,280,start.getZ()+.5);
            }
            report.put("owner",id);
        }
        body.acknowledge();
        var p=body.p;
        if(age<8)return false;
        if(enteredAt!=0)return deployedContact(p)&&finish();
        if(walk!=null){
            if(!enterPublicTeam(p))return false;
            if(!FIELD_CONTACT)return finish();
            report.put("entry_tick",enteredAt=age);
            return false;
        }
        if(waiting!=null){
            require(GATE_CHECK&&(first||logoutCheck()||PHASE.equals("party")),"Only the declared original reservation scenarios can search");
            return observeTeam(p)&&finish();
        }
        if(age==8&&first){
            require(!HunterClassRegistry.isAwakened(p)&&JudgmentAwakening.selected(p)&&JudgmentAwakening.available(p)
                    &&PowerPolicyServer.judgmentReceipt(p)==null&&!JudgmentAwakening.awakened(p),"Selection alone cannot awaken");
            // The pinned evaluator extends beyond its anchor. Keep it in
            // native interaction range on the opposite side of the platform,
            // clear of the +X shoulder used by the default full-sized Gaster.
            var pos=p.blockPosition().offset(-4,0,0);
            require(p.canInteractWithBlock(pos,0),"Evaluator must remain within ordinary block interaction range");
            p.serverLevel().setBlockAndUpdate(pos,net.solocraft.init.SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get().defaultBlockState());
            var shoulder=p.position().add(1.6,1.8,0);
            var hull=new net.minecraft.world.phys.AABB(shoulder,shoulder).inflate(1.33);
            require(!p.serverLevel().getBlockCollisions(p,hull).iterator().hasNext(),
                    "The evaluator must leave the full Standard shoulder volume clear");
            net.solocraft.procedures.RankEvaluatorOnBlockRightClickedProcedure.execute(p.level(),pos.getX(),pos.getY(),pos.getZ(),p);
        }
        var root=p.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
        var session=root.getCompound("Session");
        if(first&&!root.getBoolean("InitialComplete")){
            require(session.hasUUID("Id"),"Original evaluation session");
            var phase=HunterEvaluationRules.Phase.fromId(session.getInt("Phase"));
            report.put("last_phase",phase.name());
            if(phase==HunterEvaluationRules.Phase.CONTACT&&session.getLong("Deadline")<=0)
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.BEGIN_CONTACT);
            if(phase==HunterEvaluationRules.Phase.DECISION)
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.ACCEPT_RESULT);
            return false;
        }
        require(root.getBoolean("InitialComplete")&&JudgmentAwakening.awakened(p)
                &&!PowerPolicyServer.canRegisterJudgment(p),"Exact owner, receipt and claim without re-enrollment");
        if(awakened==0){
            awakened=age;
            if(first){
                require(body.feedback.contains(JudgmentAwakening.REPORT),"Original Association report");
                HunterEvaluationManager.handleAction(p,session.getUUID("Id"),HunterEvaluationRules.Action.ACKNOWLEDGE);
            }
        }
        if(PHASE.equals("scaling")||PHASE.equals("scaled-reopen")||PHASE.equals("titan"))return scaling(p)&&finish();
        var vars=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        report.put("rank",vars.HunterRank);report.put("level",vars.Level);report.put("job",vars.JOB);
        report.put("receipt",PowerPolicyServer.judgmentReceipt(p).toString());
        require(!p.getPersistentData().getCompound("PlayerPersisted").contains("huntersgates:monarch_stage_xp_v1"),
                "Association registration and a paid starter cannot earn Authority XP");
        report.put("unearned_authority_credit",false);
        // Probe the actual server entry point once per process. The configured
        // native owner must deny this even when no menu or retry lock intervenes.
        if(!report.containsKey("second_job_denied")){
            require(JobChangeQuestManager.isOverworld(p)&&JobChangeQuestManager.retryDelayTicks(p)==0
                    &&JobChangeQuestManager.activeAttemptId(p)==null&&JudgmentAwakening.registered(p)
                    &&!JobChangeQuestManager.isSelectionPending(p)&&!JobChangeQuestManager.isFinished(p),
                    "Fresh registered Judgment owner with no original Job attempt or retry lock");
            var receipt=PowerPolicyServer.judgmentReceipt(p);
            var unlocked=vars.unlocked_quests;
            var finishedQuests=vars.finished_quests;
            double job=vars.JOB,timer=vars.jobtimer,nativeTimer=vars.JobChange_timer,points=vars.jobadvpoint;
            boolean accepted=JobChangeQuestManager.startDungeonRun(p);
            report.put("second_job_admitted",accepted);
            report.put("second_job_attempt",String.valueOf(JobChangeQuestManager.activeAttemptId(p)));
            require(!accepted&&JobChangeQuestManager.activeAttemptId(p)==null&&!JobChangeQuestManager.isDungeonActive(p)
                    &&!JobChangeQuestManager.isVisible(p)&&!JobChangeQuestManager.isFinished(p)
                    &&!JobChangeQuestManager.isSelectionPending(p)&&JobChangeQuestManager.retryDelayTicks(p)==0
                    &&vars.JOB==job&&vars.jobtimer==timer&&vars.JobChange_timer==nativeTimer&&vars.jobadvpoint==points
                    &&java.util.Objects.equals(unlocked,vars.unlocked_quests)&&java.util.Objects.equals(finishedQuests,vars.finished_quests)
                    &&JudgmentAwakening.awakened(p)&&receipt.equals(PowerPolicyServer.judgmentReceipt(p)),
                    "Association Judgment cannot start a second native Job or alter the existing receipt");
            report.put("second_job_denied",true);
            if(GATE_CHECK)verifyLicense(p,first,world.getParent());
        }
        // This observer runs at ServerTick.Post, after damage and mastery are
        // already committed. Require the exact transition on the finishing hit.
        boolean finishingHit=checkedOriginal&&reopenedContacts.size()==2&&casts.size()==1&&target!=null
                &&target.getHealth()<health&&target.getLastHurtByMob()==p&&!target.isOnFire();
        if(PHASE.equals("practice"))finishingHit=practice.size()==7&&target!=null&&casts.size()==1
                &&target.getHealth()<health&&target.getLastHurtByMob()==p&&!target.isOnFire();
        if(PHASE.equals("rotation"))finishingHit=rotation.size()==8&&target!=null&&casts.size()==1
                &&target.getHealth()<health&&target.getLastHurtByMob()==p&&!target.isOnFire();
        if(advancedStudy())finishingHit=rotation.size()==lessonLength()-1&&target!=null&&casts.size()==1
                &&target.getHealth()<health&&target.getLastHurtByMob()==p&&!target.isOnFire();
        var expectedMastery=PHASE.equals("synergy")?(finishingHit?PowerMastery.TRANSCENDENT:PowerMastery.MASTER)
                :PHASE.equals("pressure")?(finishingHit?PowerMastery.MASTER:PowerMastery.EXPERT)
                :PHASE.equals("rotation")?(finishingHit?PowerMastery.EXPERT:PowerMastery.ADVANCED)
                :PHASE.equals("practice")?(finishingHit?PowerMastery.ADVANCED:PowerMastery.INTERMEDIATE)
                :finishingHit||PHASE.equals("eye")||PHASE.equals("party")||eliteStudy()?PowerMastery.INTERMEDIATE:PowerMastery.BEGINNER;
        require(PowerProgression.earned(p,"sans")==expectedMastery,
                "Expected "+expectedMastery+" at contact count "+reopenedContacts.size()+" finishing="+finishingHit);
        // The historical sans_authority ID is the ordinary Manifestation
        // root. Neither the Hall nor Gate of Judgment is that root.
        var abilities=PowerCatalog.get().abilities();
        var manifestation=abilities.get("sans_authority");
        boolean learnedManifestation=HunterSkills.hasLearned(p,manifestation.name());
        boolean capacity=advancedStudy()&&expectedMastery.ordinal()>=PowerMastery.MASTER.ordinal();
        require(!learnedManifestation||capacity&&com.huntersandgates.families.sans.ranged.RangedManifestationEligibility.available(p,manifestation),
                "No early Manifestation");
        if(PHASE.equals("synergy")&&age>=100)require(learnedManifestation,"Native Manifestation unlock after Master");
        report.put("manifestation_learned",learnedManifestation);
        require(vars.HunterRank==1&&vars.Level==0&&!vars.Player&&vars.JOB>0&&JobChangeQuestManager.advancementPoints(p)==0
                &&!JobChangeQuestManager.isFinished(p)
                &&!HunterSkills.hasLearned(p,abilities.get("sans_judgment_domain").name())
                &&!HunterSkills.hasLearned(p,abilities.get("sans_gaster_armageddon").name()),
                "No Job Change, System, levels or Authority granted");
        var learned=STARTERS.stream().filter(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())).toList();
        report.put("learned",learned);
        if(eliteStudy())return learned.equals(STARTERS)&&eliteStep(p)&&finish();
        if(advancedStudy())return studyStep(p)&&finish();
        if(PHASE.equals("rotation"))return rotationStep(p)&&finish();
        if(PHASE.equals("practice"))return practiceStep(p,learned.equals(STARTERS))&&finish();
        if(PHASE.equals("party")){
            require(GATE_CHECK&&LOGOUT_CHECK&&PAIR,"Dedicated team entry follows the complete logout check");
            if(age<70||!learned.equals(STARTERS)||RangedPlayerSessions.ready(p).isEmpty())return false;
            if(RETURN_CHECK){
                // This pilot deliberately plays manual evasion. The original
                // shot remains the only allowed cast until actual contact.
                var pref=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var manual=new RangedPreferences(pref.revision(),pref.gaster(),pref.bones(),pref.gravity(),
                        pref.utility(),pref.authority(),pref.spending(),pref.reserveMana(),false);
                if(pref.automaticDodge())require(RangedPreferencesStore.update(p,pref.revision(),manual).status()
                        ==RangedPreferencesStore.Status.SAVED,"Ordinary manual dodge selection before matchmaking");
                var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();
                require(saved.equals(pref.automaticDodge()?manual.nextRevision():manual),
                        "Only the original personal dodge option changes");
                report.put("opening_automatic_before",pref.automaticDodge());
                report.put("opening_automatic",saved.automaticDodge());
            }
            searchGoblinRuins(p,p.position().add(0,0,8),null);
            return false;
        }
        if(PHASE.equals("eye"))return paidEye(p,learned.equals(STARTERS))&&finish();
        if(checkedOriginal){
            require(!first&&learned.equals(STARTERS),"All original skills remain learned on reopen");
            if(!paidContact(p))return false;
            if(logoutCheck()){
                require(PAIR&&GATE_CHECK&&reopenedContacts.size()==3,"Reopened after original paid encounters");
                searchGoblinRuins(p,p.position().add(8,0,0),null);
                if(waiting!=null)return false;
            }
            return finish();
        }
        if(age-awakened<45||RangedPlayerSessions.ready(p).isEmpty()||!learned.equals(STARTERS))return false;
        var proof=com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.natural(p).orElseThrow();
        require(proof.current(p)&&proof.tier()==com.huntersandgates.families.sans.ranged.RangedDevelopmentLimits.BEGINNER
                &&com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.returnedStage(p).isEmpty()
                &&com.huntersandgates.families.sans.ranged.RangedLastJudgmentQualification.earnedStage(p).isEmpty()
                &&!com.huntersandgates.monarch.god.NativeGodQualification.earned(p),"Receipt cannot supply trial, Authority or Divine");
        if(first&&!paidContact(p))return false;
        if(first&&GATE_CHECK)checkReadiness(p);
        if(!first){
            var prior=com.google.gson.JsonParser.parseString(Files.readString(world.getParent().resolve("first.json"))).getAsJsonObject();
            verifyProgress(p,UUID.fromString(prior.get("victim").getAsString()));
            for(String field:List.of("run","source","receipt","owner","victim","outcome")){
                Object value=switch(field){case "run"->RUN;case "source"->System.getProperty("huntersgates.associationSource");default->report.get(field);};
                require(prior.get(field).getAsString().equals(value.toString()),"Original "+field+" retained");
            }
            require(prior.get("status").getAsString().equals("passed")&&prior.get("pid").getAsLong()!=ProcessHandle.current().pid(),
                    "Original successful process exited before restart");
        }
        var unchanged=PowerProgression.get(p).orElseThrow();
        var history=PowerPolicyServer.judgmentHistory(p);
        double mana=HunterMana.current(p);
        server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"hunterjudgment status");
        body.acknowledge();
        require(body.feedback.stream().anyMatch(line->line.contains("1/4 outcomes")&&line.contains("1/3 opponents")
                        &&line.contains("1/2 encounters"))&&body.feedback.getLast().contains("optional.")
                &&unchanged.equals(PowerProgression.get(p).orElseThrow())&&history.equals(PowerPolicyServer.judgmentHistory(p))
                &&HunterMana.current(p)==mana,"Private command must show the saved objective without changing progression or resources");
        report.put("objective",body.feedback.stream().filter(line->line.contains("1/4 outcomes")).findFirst().orElseThrow());
        if(first){
            require(JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC,"Fresh default");
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"hunterjudgment output concealed");
        }
        require(JudgmentControl.concealed(p)&&RangedPresence.forVisibleWitness(p).orElseThrow()==ManaPerceptionPolicy.Signal.NONE,
                "Presence must override native mana inference before Job and survive process exit");
        report.put("concealed",true);
        if(first){
            require(!JudgmentControl.currentDisclosure(p),"Setting output must not disclose an identity");
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"hunterjudgment reveal");
            require(!JudgmentControl.currentDisclosure(p),"Reviewing the command must keep the original choice private");
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"hunterjudgment reveal confirm");
        }
        require(JudgmentControl.currentDisclosure(p)&&JudgmentControl.reveal(p)==0
                        &&JudgmentControl.concealed(p)&&RangedPresence.forVisibleWitness(p).orElseThrow()==ManaPerceptionPolicy.Signal.NONE,
                "One explicit disclosure survives restart independently of mana concealment, with no repeat announcement");
        report.put("explicit_disclosure",true);
        if(!first){
            require(RangedPresence.cycle(p).isPresent()&&JudgmentControl.mode(p)==JudgmentControl.Mode.RESTRAINED,"Restrained");
            require(RangedPresence.cycle(p).isPresent()&&JudgmentControl.mode(p)==JudgmentControl.Mode.UNRESTRICTED
                    &&RangedPresence.forVisibleWitness(p).orElseThrow()==ManaPerceptionPolicy.Signal.STRONG,"Unrestricted");
            require(RangedPresence.cycle(p).isPresent()&&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC,"Automatic");
            report.put("restored_auto",true);
        }
        require(unchanged.equals(PowerProgression.get(p).orElseThrow())&&history.equals(PowerPolicyServer.judgmentHistory(p))
                &&HunterMana.current(p)==mana&&PowerPolicyServer.judgmentReceipt(p).toString().equals(report.get("receipt")),
                "Output control must not grant mana, progression or another identity");
        if(!first){
            checkedOriginal=true;
            lastHit=age;
            return false;
        }
        return waiting==null&&finish();
    }
    // Isolated controlled stat test. Never feed this world into an earned journey.
    private static boolean probing;
    private static final List<Float> originalAmounts=new ArrayList<>(),appliedAmounts=new ArrayList<>();
    private static final java.util.function.Consumer<LivingIncomingDamageEvent> incoming=e->{
        if(e.getEntity()==target&&e.getSource().getEntity()==body.p)originalAmounts.add(e.getOriginalAmount());
    };
    private static final java.util.function.Consumer<LivingDamageEvent.Post> applied=e->{
        if(e.getEntity()==target&&e.getSource().getEntity()==body.p)appliedAmounts.add(e.getNewDamage());
    };
    private static final RangedPreferences.Gaster HIGH=new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
            RangedPreferences.Firing.VOLLEY,RangedPreferences.BlasterType.STANDARD,2,.25,
            RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW);
    private static final RangedPreferences.Gaster HIGH_TITAN=new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
            RangedPreferences.Firing.VOLLEY,RangedPreferences.BlasterType.TITAN,1,.25,
            RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW);
    private static boolean scaling(ServerPlayer p){
        boolean titan=PHASE.equals("titan");
        var selection=titan?HIGH_TITAN:HIGH;
        var state=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        report.put("receipt",PowerPolicyServer.judgmentReceipt(p).toString());
        report.put("controlled_stat_fixture",true);
        require(p.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL
                &&JudgmentAwakening.awakened(p)&&JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC
                &&PowerProgression.earned(p,"sans")==(titan?PowerMastery.ADVANCED:PowerMastery.INTERMEDIATE),"Original paid stage before controlled input");
        if(age<45||RangedPlayerSessions.ready(p).filter(session->session.current(p)).isEmpty())return false;
        var original=RangedPreferencesStore.read(p).preferences().orElseThrow();
        if(PHASE.equals("scaled-reopen")){
            require(original.gaster().equals(HIGH)&&state.Intelligence==16_000_000
                    &&com.huntersandgates.families.sans.ranged.RangedCombatRuntime.current(p).isPresent(),
                    "Restart preserves the stat and the original 25 percent choice");
            report.put("selected_fraction",original.gaster().outputFraction());
            report.put("intelligence",state.Intelligence);
            return sustained(p);
        }
        if(!probing){
            // Starting values only, before any damage or input. No further resource write.
            state.Intelligence=16_000_000;state.Mana=1_000_000;state.MP=1_000_000;
            state.syncPlayerVariables(p);
            var next=new RangedPreferences(original.revision(),selection,original.bones(),original.gravity(),original.utility(),
                    original.authority(),original.spending(),100,false);
            require(RangedPreferencesStore.update(p,original.revision(),next).status()==RangedPreferencesStore.Status.SAVED,
                    "Save through the original preference owner");
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,incoming);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,applied);
            probing=true;
            report.put("prepared_tick",age);
            report.put("original_amounts",originalAmounts);report.put("applied_amounts",appliedAmounts);
            return false;
        }
        require(original.gaster().equals(selection),"Stable manual output");
        if(target==null){
            if(age-(int)report.get("prepared_tick")<25||AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0)return false;
            require(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"Original unarmed selection");
            target=new net.minecraft.world.entity.monster.Ravager(net.minecraft.world.entity.EntityType.RAVAGER,p.serverLevel());
            target.setPos(p.getX(),p.getY(),p.getZ()+11);
            p.setYRot(0);p.setXRot(0);body.acknowledge();
            require(p.serverLevel().addFreshEntity(target),"Real high-output target joined");
            target.setTarget(p);health=target.getHealth();contactStart=age;report.put("target",target.getUUID());
            return false;
        }
        if(age-contactStart<3)return false;
        if(age-contactStart==3){
            double effective=net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(p);
            double mana=HunterMana.current(p);
            report.put("intelligence",effective);report.put("mana_before",mana);
            report.put("selected_fraction",original.gaster().outputFraction());
            require(effective==16_000_000&&health==target.getHealth()&&target.isAlive(),"Settled effective INT and intact original body");
            var ability=PowerCatalog.get().abilities().get("gaster_blaster");
            watch=NativeCastCommits.observe(p,60,casts::add).orElseThrow();
            HunterAbilityRegistry.cast(p,ability.name());
            int cd=AbilityCooldowns.remainingTicks(p,"huntersgates",ability.id());
            var after=HunterMana.current(p);report.put("mana_after",after);report.put("cooldown",cd);
            require(casts.size()==1&&casts.getFirst().actorId().equals(p.getUUID())&&casts.getFirst().ability()==ability
                    &&casts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!casts.getFirst().borrowed()
                    &&mana-after==casts.getFirst().paidAmount()&&mana>after&&after>=100&&cd>0,"One paid original volley");
            report.put("paid",casts.getFirst().paidAmount());report.put("cast_tick",age);
            HunterAbilityRegistry.cast(p,ability.name());
            require(casts.size()==1&&HunterMana.current(p)==after&&cd==AbilityCooldowns.remainingTicks(p,"huntersgates",ability.id()),
                    "Cooldown blocks repeat without another payment");
            report.put("repeat_blocked",true);return false;
        }
        if(age-contactStart<55)return false;
        watch.close();report.put("before_hp",health);report.put("after_hp",target.getHealth());
        require(casts.size()==1&&originalAmounts.equals(List.of(titan?3280f:2624f))&&appliedAmounts.size()==1
                &&Float.isFinite(appliedAmounts.getFirst())&&appliedAmounts.getFirst()>0&&target.getHealth()<health,
                "Selected volley must produce exactly one native event at 25% selected INT, observed "+originalAmounts+" -> "+appliedAmounts);
        return true;
    }
    private static final List<FamilyExecution.PaidDamage> contacts=new ArrayList<>();
    private static FamilyDamageObservations.Subscription damageWatch;
    private static RangedGasterController deployment;
    private static int startTick,stopTick;
    private static void groupKey(ServerPlayer p,int sequence,int action,MonarchInputArbiter.Kind kind){
        p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                new MonarchControlPacket.Input(body.controls.session(),sequence,action,kind.ordinal(),sequence)));
    }
    private static void newContact(ServerPlayer p){
        target=new net.minecraft.world.entity.monster.Ravager(net.minecraft.world.entity.EntityType.RAVAGER,p.serverLevel());
        target.setPos(p.getX(),p.getY(),p.getZ()+11);
        require(p.serverLevel().addFreshEntity(target),"New living contact for this paid cycle");
        target.setTarget(p);
    }
    private static boolean sustained(ServerPlayer p){
        int tick=p.server.getTickCount();
        if(!probing){
            require(FamilyConstructs.count(p)==0,"No inherited Gaster after process restart");
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||body.controls==null
                    ||body.controls.status()!=MonarchControlStatePacket.Status.READY)return false;
            require(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"Unarmed persistent deployment");
            p.setYRot(0);p.setXRot(0);body.acknowledge();
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,true,LivingIncomingDamageEvent.class,incoming);
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,applied);
            probing=true;newContact(p);contactStart=age;
            report.put("original_amounts",originalAmounts);report.put("applied_amounts",appliedAmounts);
            return false;
        }
        if(age-contactStart<3)return false;
        if(age-contactStart==3){
            watch=NativeCastCommits.observe(p,140,r->{
                require(r.actorId().equals(p.getUUID())&&r.ability()==PowerCatalog.get().abilities().get("gaster_blaster")
                        &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!r.borrowed()&&r.paidAmount()>0,
                        "Only the original native player root");
                casts.add(r);startTick=p.server.getTickCount();
                report.put("root",r.eventId());report.put("start_tick",startTick);report.put("paid",r.paidAmount());
            }).orElseThrow();
            damageWatch=FamilyDamageObservations.open(p,()->true,t->t==target,contacts::add).orElseThrow();
            report.put("deploy_mana",HunterMana.current(p));
            groupKey(p,20,4,MonarchInputArbiter.Kind.PRESS);
            groupKey(p,20,4,MonarchInputArbiter.Kind.PRESS);
            return false;
        }
        if(casts.isEmpty()){require(age-contactStart<13,"Persistent input must admit promptly");return false;}
        require(casts.size()==1&&tick-startTick<120,"One deployment, bounded cycles");
        if(stopTick>0){
            require(originalAmounts.size()==2&&appliedAmounts.size()==2&&contacts.size()==2,
                    "No additional pulse during dismissal");
            if(tick-stopTick<5)return false;
            require(deployment.isRemoved()&&FamilyConstructs.count(p)==0,"Original owner dismissed the paid group");
            report.put("dismissed",true);watch.close();damageWatch.close();
            return true;
        }
        if(deployment==null){
            var sources=p.serverLevel().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(8),s->s.ownedBy(p));
            require(sources.size()==1,"Exactly one deployed body");
            deployment=sources.getFirst();
            report.put("controller",deployment.getUUID());
        }
        require(deployment.persistent()&&deployment.fundedActive()&&deployment.leaseValid()&&FamilyConstructs.count(p)==1,
                "Live paid custody until dismissal");
        if(contacts.isEmpty()){
            var forecast=deployment.committedDamage();
            if(!forecast.isEmpty()){
                require(forecast.size()==1&&forecast.getOrDefault(target.getUUID(),0d)==2624d,
                        "Only the two scheduled pulses for the current native victim count toward projected loss");
                report.putIfAbsent("projected",Map.of("tick",tick,"target",target.getStringUUID(),"damage",forecast.get(target.getUUID())));
            }
        }
        var hud=body.lastRangedHud;
        if(hud!=null&&hud.nativeTick()>startTick&&hud.actualQuantity()>0){
            require(hud.available()&&hud.owner().equals(p.getUUID())&&hud.session().equals(body.controls.session())
                    &&hud.nativeMaximum()==HunterMana.maximum(p)&&hud.actualFiring().equals("VOLLEY")
                    &&hud.actualType().equals("STANDARD")&&hud.actualQuantity()==2&&hud.blasters()==2
                    &&hud.blasterLimit()==2,"Actual paid HUD packet must reflect this owner's current capacity and native maximum");
            report.putIfAbsent("deployment_hud",Map.of("tick",hud.nativeTick(),"owner",hud.owner(),"session",hud.session(),
                    "firing",hud.actualFiring(),"type",hud.actualType(),"quantity",hud.actualQuantity(),
                    "occupied",hud.blasters(),"limit",hud.blasterLimit(),"maximum",hud.nativeMaximum()));
        }
        var debits=deployment.continuingDebits();
        report.put("debits",debits.stream().map(d->Map.of("event",d.event(),"tick",d.nativeTick(),"paid",d.paidMana(),
                "before",d.beforeMana(),"after",d.afterMana(),"volley",d.damaging())).toList());
        require(contacts.size()<=2&&contacts.size()==originalAmounts.size()&&contacts.size()==appliedAmounts.size(),
                "One actual native event for two overlapping beams each cycle");
        if(contacts.isEmpty())return false;
        for(int i=0;i<contacts.size();i++){
            var hit=contacts.get(i);
            require(hit.actor()==p&&hit.controller().equals(deployment.getUUID())&&hit.nativeInvocation().equals(casts.getFirst().eventId())
                    &&hit.originalAllocatedDamage()==2624&&hit.submittedNativeDamageMaximum()==2624
                    &&originalAmounts.get(i)==2624f&&hit.actualHealthAndAbsorptionLost()>0&&appliedAmounts.get(i)>0,
                    "Exact selected native overlap through current original actor");
            var debit=hit.continuingDebit().orElse(null);
            require(i==0?debit==null:debit!=null&&debit.damaging()&&debits.contains(debit),"Distinct paid exposure for continuation");
            require(hit.nativeServerTick()-(debit==null?startTick:debit.nativeTick())>=8,"Full Standard charge after payment");
        }
        if(contacts.size()==1){
            if(contacts.getFirst().originalTarget()==target){
                require(!target.isAlive(),"Original lethal pulse");
                newContact(p);
            }
            return false;
        }
        if(debits.stream().allMatch(FamilyExecution.GasterDebit::damaging))return false;
        require(contacts.getLast().originalTarget()==target&&!target.isAlive(),"Separate second victim");
        report.put("contacts",contacts.stream().map(h->Map.of("event",h.event(),"tick",h.nativeServerTick(),
                "target",h.originalTarget().getUUID(),"loss",h.actualHealthAndAbsorptionLost(),
                "funding",h.continuingDebit().map(FamilyExecution.GasterDebit::event).orElse(h.nativeInvocation()))).toList());
        require(report.containsKey("projected")&&report.containsKey("deployment_hud"),"Original plan and HUD visible before release");
        stopTick=tick;
        report.put("stop_tick",tick);
        groupKey(p,21,5,MonarchInputArbiter.Kind.DISMISS_ALL);
        groupKey(p,21,5,MonarchInputArbiter.Kind.DISMISS_ALL);
        return false;
    }
    private static boolean finish() {
        if(logoutCheck()){
            var p=body.p;
            require(report.containsKey("reserved_at_exit")&&p.getPersistentData().hasUUID("hs_gate_pending_gate"),
                    "The original pending team must be held at disconnect");
            var owner=p.getUUID();
            var server=p.server;
            body.close();
            require(HunterSocietySavedData.get(server.overworld()).allHunterProfiles().stream()
                    .noneMatch(h->owner.equals(h.publicContractOwnerId)),"Native logout must release every reservation");
            report.put("released_at_logout",true);
            return true;
        }
        body.close();
        // The controlled load test reached saveAllChunks inside ServerTick.Post
        // and stalled waiting for native chunk work. Allow the server's normal
        // halt(false) path to flush after this tick. The external verifier needs
        // the completed shutdown, actual player and policy files and next JVM.
        return true;
    }
}
