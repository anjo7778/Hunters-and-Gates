package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.equipment.NativeOreTrial;
import com.huntersandgates.monarch.*;
import com.huntersandgates.monarch.god.NativeGodQualification;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.policy.MonarchAuthorityJourney.Kind;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.FamilyProgress;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.release.Alpha1Profile;
import com.nexshey.huntersociety.compat.DungeonExpansionCompatibility;
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.network.PanelRework2ButtonMessage;
import net.solocraft.util.VesselClaimSavedData;

/** Each case keeps one actual Survival body from a declared historical Job,
 * Transcendent/research and S-license start through a genuine S expedition,
 * physical Fragment and consumption, three paid native chambers, five saved
 * returns and a separate original donor GOD encounter. No later qualification,
 * enemy, native payment/death or encounter membership is supplied by this test.
 * Native regeneration, AI, damage, resources and cooldowns remain in force. */
@GameTestHolder("huntersgates")
public final class NativeSharedMonarchJourneyGameTests {
    @GameTestGenerator public static Collection<TestFunction> originalSharedJourneys(){
        if(!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY))return List.of();
        return MonarchAuthorityRules.IDENTITIES.stream().sorted().map(id->new TestFunction(
                "alpha2_shared_journey_"+id,"huntersgates:alpha2_"+id+"_original_paid_authority_and_god_journey",
                "huntersgates:formation_arena",90_000,4,true,
                h->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->run(h,id)))).toList();
    }
    static final String CONTEXTUAL="huntersgates:alpha21_iron_body_contextual_solo";
    // Additional isolated experiment. It cannot satisfy the historical
    // numerical-only solo campaign or alter the other seven test identities.
    @GameTestGenerator public static Collection<TestFunction> contextualIronBody(){
        if(!Boolean.getBoolean(Alpha2ConfiguredMonarchAdmissionGameTests.PROPERTY)
                ||!Boolean.getBoolean("huntersgates.alpha21.contextualSolo"))return List.of();
        return List.of(new TestFunction("alpha21_contextual_solo",CONTEXTUAL,
                "huntersgates:formation_arena",90_000,4,true,
                h->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->run(h,"iron_body"))));
    }
    private static void run(GameTestHelper h,String identity){
        var start=new OrdinarySStart(h);var original=new Journey[1];
        h.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo t){}
            public void testPassed(GameTestInfo t,GameTestRunner r){if(original[0]!=null)original[0].close();}
            public void testFailed(GameTestInfo t,GameTestRunner r){if(original[0]!=null){original[0].writeFailure(t.getError());original[0].close();}}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner r){if(original[0]!=null)original[0].close();}
        });
        h.onEachTick(()->NativeMonarchAuthorityAdmissionGameTests.retainAssertions(h,()->{
            if(h.testInfo.isDone()||!start.ready())return;
            if(original[0]==null)original[0]=new Journey(h,identity);
            var journey=original[0];
            if(journey.closed)return;
            try{if(journey.tick()){journey.writeEvidence();journey.close();h.succeed();}}
            catch(RuntimeException|Error failure){
                journey.writeFailure(failure);
                try{journey.trace(true);}catch(RuntimeException|Error diagnostic){failure.addSuppressed(diagnostic);}
                try{journey.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }));
    }
    /** Native Society recognition legitimately promotes this historical S
     * checkpoint every 200 Overworld ticks when its world rank qualifies.
     * Isolate the original pre-recognition S-entry component by constructing
     * its one actor at phase 1, before the unchanged 20-tick warmup. No actor,
     * resource, claim or profile exists during this bounded scheduling delay;
     * native recognition remains active throughout the subsequent journey. */
    static final class OrdinarySStart {
        private final GameTestHelper h;private final long requestedAt,startNanos,delay;
        private boolean started;
        OrdinarySStart(GameTestHelper h){
            this.h=h;requestedAt=h.getLevel().getGameTime();startNanos=System.nanoTime();
            delay=ordinarySStartDelay(requestedAt);
        }
        boolean ready(){
            long now=h.getLevel().getGameTime(),elapsed=now-requestedAt;
            // The scheduling delay consumes the original campaign budget.
            // Its native, wall and outer GameTest deadlines are never moved.
            h.assertTrue(elapsed>=0&&elapsed<89_000
                            &&System.nanoTime()-startNanos<java.util.concurrent.TimeUnit.MINUTES.toNanos(35),
                    "The original campaign deadline includes its pre-actor scheduling delay");
            if(started)return true;
            h.assertTrue(elapsed<=199,"Original ordinary S actor construction waits at most 199 native ticks");
            if(elapsed<delay)return false;
            h.assertTrue(elapsed==delay&&Math.floorMod(now,200L)==1,
                    "The original actor is constructed only at the verified native recognition phase");
            started=true;
            System.out.println("HG_ALPHA2_SHARED_MONARCH_ACTOR_START_CADENCE "+new com.google.gson.Gson().toJson(Map.of(
                    "schema",1,"original_case",h.testInfo.getTestName(),"requested_world_tick",requestedAt,
                    "construction_world_tick",now,"delay_ticks",delay,"recognition_period",200,
                    "construction_phase",1,"original_warmup_ticks",20,"campaign_deadline_unchanged",true)));
            return true;
        }
    }
    static long ordinarySStartDelay(long worldTick){return Math.floorMod(1L-Math.floorMod(worldTick,200L),200L);}
    /** The native generator retains original instances after a component ends.
     * Keep their unchanged rooms and protective shells at distinct declared
     * sites, including both Plague negatives; never erase a previous instance.
     * Their horizontal coordinates remain between 36,000 and 37,536. */
    static BlockPos galleryOrigin(String identity,String caseName){
        int ordinal=new ArrayList<>(new TreeSet<>(MonarchAuthorityRules.IDENTITIES)).indexOf(identity);
        if(ordinal<0||ordinal>=7)throw new IllegalArgumentException("Unknown original shared Monarch identity");
        int component;
        if(caseName.equals("huntersgates:alpha2_"+identity+"_original_paid_authority_and_god_journey"))component=0;
        else if(identity.equals("iron_body")&&CONTEXTUAL.equals(caseName))component=1;
        else if(identity.equals("plague"))component=switch(caseName){
            case "huntersgates:alpha2_shared_paid_hit_rejects_reentrant_unpaid_fatal"->1;
            case "huntersgates:alpha2_shared_paid_hit_rejects_reused_source_unpaid_fatal"->2;
            default->throw new IllegalArgumentException("Unknown original shared Monarch component");
        };
        else throw new IllegalArgumentException("Unknown original shared Monarch component");
        return new BlockPos(36_000+ordinal*256,80,36_000+component*256);
    }
    static final class Journey implements AutoCloseable {
        private static final java.lang.reflect.Field EXISTING_ENTITY_DATA=existingEntityDataField();
        private static final NativeOreTrial.Trial GALLERY=NativeOreTrial.trials().stream()
                .filter(t->t.rank()==ProceduralDungeonRank.S).findFirst().orElseThrow();
        final GameTestHelper h;final String identity,family,caseName;final BlockPos galleryOrigin;
        final TestHunters f;final ServerPlayer p;final Vec3 home;final boolean positiveComponent;
        final AuthorityLedger initial;final CompoundTag claims;final Map<UUID,LivingEntity> observedBodies=new LinkedHashMap<>();
        final Map<UUID,NativeCastCommits.Receipt> receipts=new LinkedHashMap<>();
        final List<MonarchAuthorityJourney> returned=new ArrayList<>();final List<Map<String,Object>> snapshots=new ArrayList<>();
        final Map<String,Object> ordinarySAdmission=new LinkedHashMap<>();
        final Set<String> historicalResearch;final long startNanos=System.nanoTime();
        Kind kind=Kind.DISCOVERY,observedAdmissionCooldownKind;DatapackGateEntity gate;NativeSharedMonarchGodContinuation god,citadel;
        int age,lastCast=-20,lastAttack=-20,traceAt,phase;long paidMana;boolean admitted,closed,failureEvidenceAttempted,initialDiscoveryCohortChecked;
        final List<Map<String,Object>> firstCombatObservations=new ArrayList<>();
        final Deque<Map<String,Object>> recentCombatObservations=new ArrayDeque<>();
        List<MonarchAuthorityJourney.Paid> observedLessons=List.of();List<LivingEntity> lastObservedTargets=List.of();
        LivingEntity lastObservedTarget;MonarchAuthorityTrials.Observation lastCombatObservation;
        int combatObservationAt=-20,lastCombatObservationAge=-1,combatObservationCount,meleeVisits,meleeInputs,meleeHealthChanges;
        String combatObservationError="",lastMeleeDecision="not_visited",lastManifestation="";
        boolean lastManifestationActive,combatEvidenceWritten;int lastManifestationAt=-1,lastMeleeAt=-1;
        // Positive pilot only. Actual home time, finite supplies and public purchases.
        Kind recoveryKind;int recoveryStarted=-1,recoveryLastFood=-100;
        TrialSupplyInputs supplies;
        boolean recoveryFinished;
        int citadelWait;
        final ChamberRetreat.Approach coveredApproach=new ChamberRetreat.Approach();
        final ChamberRetreat.BreathOpening breathOpening=new ChamberRetreat.BreathOpening();
        Map<String,Object> lastMeleeInput=Map.of(),lastRetreatInput=Map.of(),lastApproachInput=Map.of();
        final Map<UUID,LivingEntity> broodCandidates=new LinkedHashMap<>();
        final List<Map<String,Object>> firstBroodEvents=new ArrayList<>();
        final Deque<Map<String,Object>> recentBroodEvents=new ArrayDeque<>();
        final IdentityHashMap<DamageSource,Integer> broodSources=new IdentityHashMap<>();
        long broodEventCount,broodOversizeRows,broodUnretainedCandidateCallbacks,broodReplacedCandidateCallbacks;
        boolean broodEventsRegistered,broodEventsWritten;String broodEventError="";
        final Consumer<LivingIncomingDamageEvent> broodIncoming=e->observeBroodEvent("incoming_lowest",e,e.getEntity(),e.getSource(),(double)e.getAmount(),e.isCanceled());
        final Consumer<LivingDamageEvent.Post> broodPost=e->observeBroodEvent("damage_post_lowest",e,e.getEntity(),e.getSource(),(double)e.getNewDamage(),null);
        final Consumer<LivingDeathEvent> broodDeath=e->observeBroodEvent("death_lowest",e,e.getEntity(),e.getSource(),null,e.isCanceled());
        final Consumer<EntityLeaveLevelEvent> broodLeave=e->{if(e.getEntity() instanceof LivingEntity body)observeBroodEvent("leave_level",e,body,null,null,null);};

        Journey(GameTestHelper h,String identity){this(h,identity,true);}
        Journey(GameTestHelper h,String identity,boolean positiveComponent){
            this.h=h;this.identity=identity;this.positiveComponent=positiveComponent;var server=h.getLevel().getServer();
            caseName=h.testInfo.getTestName();galleryOrigin=galleryOrigin(identity,caseName);
            if(CONTEXTUAL.equals(caseName)){
                h.assertTrue(positiveComponent&&identity.equals("iron_body")
                                &&com.huntersandgates.society.gate.ContextualSolo.enabled(),
                        "Only the explicit Iron Body development test owns the alternate Gallery");
            }else h.assertTrue(positiveComponent==caseName.equals("huntersgates:alpha2_"+identity+"_original_paid_authority_and_god_journey"),
                    "The exact original case identity owns its declared native Gallery site before actor admission");
            h.assertTrue(server instanceof GameTestServer&&!server.isPublished()&&h.getLevel()==server.overworld()
                            &&Alpha1Profile.monarchsDevelopment()&&Alpha1Profile.newMonarchsWorld()
                            &&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1
                            &&PowerPolicyServer.policy(server).monarchs().equals(MonarchRules.recommended())
                            &&h.getLevel().getSeed()==9L&&h.getLevel().getChunkSource().getGenerator().getClass()
                                ==net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class,
                    "Only an actual fresh normal seed9 configured Alpha2 world qualifies this component");
            initial=PowerPolicyServer.authorityLedger(server);f=TestHunters.awakened(h);p=f.player;
            try{
            f.observeNativePresences();
            p.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());p.onUpdateAbilities();
            f.enableNativeConnectionTicking();
            var state=f.state();state.Player=true;state.Level=state.prevLevel=150;
            state.Strength=state.Speed=state.perception=state.Durability=150;state.Vitality=state.Intelligence=180;
            state.SkillPoints=390;state.Mana=state.MP=19_000;
            f.qualifyJobIdentity(h,identity);
            var definition=HunterAdvancements.definition(p).orElseThrow();family=definition.familyId();
            historicalResearch=switch(identity){
                case "destruction"->Set.of(MonarchLineages.DRAGON_HEART);
                case "frost"->Set.of(MonarchFrostDevelopment.GUARDIANS);
                case "evolution"->Set.of(MonarchLineages.PREDATOR);
                case "iron_body"->Set.of(MonarchIronDevelopment.TEMPERED_COUNTER);
                default->Set.of();
            };
            var portfolio=HunterAdvancements.portfolio(p).orElseThrow();var prior=portfolio.families().get(family);
            var completed=new HashSet<>(prior.completed());completed.addAll(historicalResearch);
            var historical=new FamilyProgress(PowerMastery.TRANSCENDENT,completed,prior.evidence(),prior.legacyAbilities(),prior.lastOutcomeTick());
            h.assertTrue(HunterAdvancements.write(p,portfolio.progress(family,historical)),
                    "Declared pre-Authority Transcendent/research checkpoint belongs to this original historical Job only");
            h.assertTrue(SoloCraftCompat.raiseLicence(p,DungeonRank.S)&&GateEntryManager.playerRankScore(p)==6
                            &&state.Level==150&&state.MP==19_000&&state.golds==0,
                    "Declared historical S licence alters no level, finite resource or empty credit balance");
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
            if(identity.equals("creation"))p.getInventory().add(new ItemStack(Items.IRON_INGOT,32));
            for(int x=2;x<=8;x++)for(int z=2;z<=8;z++){
                h.setBlock(new BlockPos(x,2,z),Blocks.STONE);for(int y=3;y<=6;y++)h.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            var feet=h.absolutePos(new BlockPos(5,3,5));home=new Vec3(feet.getX()+.5,feet.getY(),feet.getZ()+.5);
            p.teleportTo(server.overworld(),home.x,home.y,home.z,0,0);state.syncPlayerVariables(p);PowerProfiles.ensureAwakening(p);
            claims=VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()).copy();
            h.assertTrue(initial==PowerPolicyServer.authorityLedger(server)&&initial.monarchJourneys(p.getUUID()).isEmpty()
                            &&MonarchEndgameQualification.earnedAuthority(p).isEmpty()&&!NativeGodQualification.earned(p),
                    "Historical starting prerequisites create no S clear, Fragment, trial history, Authority or God qualification");
            System.out.println((positiveComponent?"HG_ALPHA2_SHARED_MONARCH_START ":"HG_ALPHA2_SHARED_MONARCH_NEGATIVE_START ")+new com.google.gson.Gson().toJson(Map.of(
                    "identity",identity,"alpha2",true,"fresh",true,"shared",1,"ranged",1,"mode","LIVING_WORLD","seed",9,
                    "start",starting())));
            if(identity.equals("plague")){
                broodEventsRegistered=true;
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingIncomingDamageEvent.class,broodIncoming);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,broodPost);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,LivingDeathEvent.class,broodDeath);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,broodLeave);
            }
            }catch(RuntimeException|Error failure){
                // Construction precedes the result listener. Release only this
                // original disposable actor/scope if its starting checks fail.
                removeBroodObservers();
                try{f.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        Map<String,Object> starting(){return Map.ofEntries(Map.entry("scope","historical_job_mastery_research_license_component"),
                Map.entry("level",150),Map.entry("intelligence",180),Map.entry("vitality",180),Map.entry("initial_mana",19_000),
                Map.entry("remaining_skill_points",390),Map.entry("license","S"),Map.entry("initial_credits",0),
                Map.entry("historical_family_mastery","TRANSCENDENT"),Map.entry("historical_research",historicalResearch),
                Map.entry("equipment","ordinary_unenchanted_diamond"),Map.entry("initial_iron",identity.equals("creation")?32:0),
                Map.entry("later_earned_records_supplied",false));}
        boolean tick(){
            h.assertTrue(!closed&&++age<=89_000&&System.nanoTime()-startNanos<java.util.concurrent.TimeUnit.MINUTES.toNanos(35),
                    "One original finite campaign component remains within its native and wall bounds: "+status());
            f.acknowledgeNativeKeepAlives();f.acknowledgeNativeTeleports();
            h.assertTrue(p.isAlive()&&!p.isRemoved()&&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics
                            &&!HunterMana.isFree(p)&&p.server.getPlayerList().getPlayer(p.getUUID())==p&&f.ownsNativeConnectionTicking(),
                    "One connected vulnerable Survival body must finish; no refill or resurrection: "+status());
            h.assertTrue(claims.equals(VesselClaimSavedData.get(p.server.overworld()).save(new CompoundTag(),p.registryAccess())),
                    "Every stage preserves the original native claims");
            trace(false);
            if(phase==0){
                HunterClassAccess.ensurePlayer(p);if(age<20)return false;
                h.assertTrue(p.getAttackStrengthScale(0)>0,
                        "The original registered native connection must advance ordinary player attack recharge before admission");
                System.out.println("HG_ALPHA2_SHARED_MONARCH_NATIVE_PLAYER "+new com.google.gson.Gson().toJson(Map.of(
                        "actor",p.getStringUUID(),"native_tick",p.server.getTickCount(),"player_ticks",p.tickCount,
                        "native_connection_registered",true,"attack_strength",p.getAttackStrengthScale(0))));
                // Declared initial health once, before the first admission;
                // every subsequent injury and recovery is actual native play.
                p.setHealth(p.getMaxHealth());phase=1;return false;
            }
            if(phase==3){
                if(!investReturnedBank())return false;
                // Optional additional work on this exact actor. It cannot
                // complete the case, replace GOD or change the case limits.
                if(!citadelMeasured && "iron_body".equals(identity)
                        &&"1".equals(System.getenv("HG_ALPHA21_MEASURE_CITADEL"))){
                    int remaining=Math.max(AbilityCooldowns.remainingTicks(p,"huntersgates",manifestation()),
                            AbilityCooldowns.remainingTicks(p,"huntersgates","monarch_iron_rebuke"));
                    if(remaining>0){
                        if(citadelWait++==0)System.out.println("HG_CITADEL_COOLDOWN actor="+p.getUUID()+" remaining="+remaining);
                        h.assertTrue(citadelWait<=400,"Original Iron kit must recover normally before the raid");
                        return false;
                    }
                    if(splitCitadelBank()){
                        h.assertTrue(citadelVitalitySpent==180&&f.state().SkillPoints==0,
                                "Measured split uses exactly 180 existing points for Vitality and spends the balance on Strength");
                        System.out.println("HG_CITADEL_SPLIT health="+p.getHealth()+" max="+p.getMaxHealth()
                                +" armor="+p.getArmorValue()+" vit="+f.state().Vitality+" str="+f.state().Strength
                                +" food="+p.getFoodData().getFoodLevel());
                    }
                    citadel=new NativeSharedMonarchGodContinuation(h,p);
                    phase=4;return false;
                }
                if(CONTEXTUAL.equals(caseName))
                    h.assertTrue(citadelVitalitySpent==vitalityPlan()&&f.state().SkillPoints==0,
                            "Contextual Iron Body invests exactly "+vitalityPlan()+" returned points in Vitality and all others in Strength");
                phase=2;god=new NativeSharedMonarchGodContinuation(h,p);return false;
            }
            if(phase==4){
                if(!citadel.tickCitadel())return false;
                citadel.close();citadel=null;citadelMeasured=true;
                phase=3;return false;
            }
            if(phase==2){h.assertTrue(god!=null,"A real separate donor God continuation is mandatory");return god.tick();}
            if(!admitted){
                h.assertTrue(p.serverLevel()==p.server.overworld()&&!p.isChangingDimension(),"Every later trial begins after a physical native home return");
                if(MonarchAuthorityRules.combat(kind)&&!originalStageInputsReady())return false;
                if(positiveComponent && com.huntersandgates.monarch.MonarchTrialRewardRules.amount(kind.name())>0){
                    preLevel=f.state().Level;preXp=f.state().Xp;prePoints=f.state().SkillPoints;
                    firstReturnTick=-1;
                }
                var reason=MonarchAuthorityTrials.begin(p,kind);
                h.assertTrue(MonarchAuthorityTrials.observe(p).filter(o->o.kind().equals(kind.name())).isPresent(),
                        "Production owner must accept the exact earned predecessor: "+kind+"; "+reason);
                admitted=true;if(kind==Kind.DISCOVERY)openGallery();return false;
            }
            var won=PowerPolicyServer.authorityLedger(p.server).monarchJourney(p.getUUID(),identity,kind).orElse(null);
            if(won!=null&&!MonarchAuthorityTrials.ownsReturn(p)){
                if(positiveComponent&&!verifyStageXP(won))return false;
                verifyReturn(won);returned.add(won);admitted=false;observedBodies.clear();
                if(kind==Kind.DIVINE){
                    if(positiveComponent)phase=3;
                    else{phase=2;god=new NativeSharedMonarchGodContinuation(h,p);}
                    return false;
                }
                kind=Kind.values()[kind.ordinal()+1];return false;
            }
            var observation=MonarchAuthorityTrials.observe(p).orElseThrow(()->new AssertionError("Original journey unexpectedly disappeared: "+status()));
            h.assertTrue(!observation.checkpoint().startsWith("FAILED"),"Native trial failed rather than earned: "+observation);
            if(kind==Kind.DISCOVERY&&p.serverLevel()!=p.server.overworld()&&observation.step().equals("RETURN")){
                useOriginalExit(observation);return false;
            }
            if(!observation.step().equals("COMBAT")||p.isChangingDimension())return false;
            combat(observation);return false;
        }
        /** Plan only the next original combat controller's inputs at the real
         * returned home. Its lessons and paid manifestation cleanup must not
         * begin with a source still cooling from the preceding chamber. This
         * wait consumes the unchanged overall journey clock; no native trial
         * has been admitted. Ordinary food and waiting are native preparation,
         * not a resource refill or grant. */
        boolean originalStageInputsReady(){
            var roots=new LinkedHashSet<String>();
            for(var goal:MonarchAuthorityRules.goals(identity,kind))roots.add(goal.ability());
            roots.add(manifestation());
            int remaining=roots.stream().mapToInt(root->AbilityCooldowns.remainingTicks(p,"huntersgates",root)).max().orElse(0);
            if(observedAdmissionCooldownKind!=kind){
                observedAdmissionCooldownKind=kind;
                System.out.println("HG_ALPHA2_SHARED_MONARCH_ADMISSION_COOLDOWN "+new com.google.gson.Gson().toJson(Map.of(
                        "scope","original_controller_cooldowns_before_native_admission","original_case",caseName,
                        "actor",p.getStringUUID(),"identity",identity,"kind",kind.name(),"journey_age",age,
                        "world_tick",p.serverLevel().getGameTime(),"maximum_remaining_native_cooldown_ticks",remaining,
                        "controller_ability_roots",List.copyOf(roots))));
            }
            boolean recovery= !positiveComponent || prepareOriginalRecovery();
            return remaining<=0 && recovery;
        }
        /** Uses only the original bounded preparation window, never a native admission change. */
        boolean prepareOriginalRecovery(){
            if(recoveryKind!=kind){
                recoveryKind=kind;recoveryStarted=age;recoveryLastFood=-100;recoveryFinished=false;
                supplies=new TrialSupplyInputs(h,p,()->positiveComponent && !admitted && phase==1
                        && !MonarchAuthorityTrials.ownsReturn(p));
            }
            int elapsed=age-recoveryStarted;
            if(!supplies.settled(elapsed))return false;
            if(recoveryFinished)return true;
            boolean injured=MonarchTrialPreparationRules.injured(p.getHealth(),p.getMaxHealth());
            int food=p.getFoodData().getFoodLevel();
            boolean lowMana=MonarchTrialPreparationRules.lowMana(HunterMana.current(p),HunterMana.maximum(p));
            if(elapsed>=600||!injured&&!lowMana)
                return recoveryDone(elapsed>=600?"bounded_wait_exhausted":"health_target");
            if(TrialSupplyRules.inputDue(elapsed,age-recoveryLastFood,injured,p.isUsingItem())){
                recoveryLastFood=age;
                supplies.tryInput(food);
                if(!supplies.settled(elapsed))return false;
            }
            if(lowMana || elapsed<100 || supplies.hasInput(food)
                    || MonarchTrialPreparationRules.foodSupportsRecovery(food,
                       p.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION)))
                return false;
            return recoveryDone("owned_recovery_unavailable");
        }
        private boolean recoveryDone(String reason){
            recoveryFinished=true;
            System.out.println("HG_ALPHA2_SHARED_MONARCH_PREPARATION "+identity+" "+kind+" health="+p.getHealth()
                    +" max="+p.getMaxHealth()+" food="+p.getFoodData().getFoodLevel()+" age="+age+" reason="+reason
                    +" mana="+HunterMana.current(p)+" shop="+supplies.shop());
            return true;
        }
        void openGallery(){
            h.assertTrue(NativeOreTrial.definitionMatches(GALLERY),"The unchanged shipped ordinary S gallery is the genuine expedition");
            var homeLevel=p.serverLevel();var site=BlockPos.containing(home).offset(1,0,1);var box=new AABB(site).inflate(3);
            h.assertTrue(homeLevel.getEntitiesOfClass(DatapackGateEntity.class,box).isEmpty()
                            &&GateOpener.openAt(homeLevel,site,0,GALLERY.dungeon(),DungeonRank.S),"Original public opener creates one ordinary S gate");
            var all=homeLevel.getEntitiesOfClass(DatapackGateEntity.class,box);h.assertTrue(all.size()==1,"One native gate body only");gate=all.getFirst();
            gate.getPersistentData().putDouble("tpx",galleryOrigin.getX());gate.getPersistentData().putDouble("tpy",galleryOrigin.getY());gate.getPersistentData().putDouble("tpz",galleryOrigin.getZ());
            gate.mobInteract(p,InteractionHand.MAIN_HAND);var snapshot=GateEntryManager.buildSnapshot(p,gate,"");
            snapshot=investExistingPointsForOrdinaryS(snapshot);
            h.assertTrue(snapshot.getBoolean("soloAllowed")&&snapshot.getInt("hunterRankScore")==6,
                    "Declared S licence qualifies through normal original solo entry: "+snapshot);
            GateEntryManager.handleAction(p,gate.getStringUUID(),"solo");
            h.assertTrue(p.getPersistentData().hasUUID("hs_active_gate")&&gate.getUUID().equals(p.getPersistentData().getUUID("hs_active_gate")),
                    "Original Society entry owns the actual participant; no fixture installs one");
            ordinarySAdmission.put("active_gate_after_native_entry",p.getPersistentData().getUUID("hs_active_gate").toString());
            ordinarySAdmission.put("original_case",caseName);
            ordinarySAdmission.put("planned_native_gallery_origin",List.of(galleryOrigin.getX(),galleryOrigin.getY(),galleryOrigin.getZ()));
            System.out.println((positiveComponent?"HG_ALPHA2_SHARED_MONARCH_S_ADMISSION ":"HG_ALPHA2_SHARED_MONARCH_NEGATIVE_S_ADMISSION ")
                    +new com.google.gson.Gson().toJson(ordinarySAdmission));
        }
        /** Spend only the original available bank through its actual panel input.
         * This is ordinary progression after the declared start, not a new start
         * or a substitute for the native Gate's unchanged solo assessment. */
        CompoundTag investExistingPointsForOrdinaryS(CompoundTag snapshot){
            var state=f.state();var level=p.serverLevel();var inputs=new ArrayList<Map<String,Object>>();
            h.assertTrue(ordinarySAdmission.isEmpty()&&state.SkillPoints==390&&state.Strength==150,
                    "The first ordinary S admission uses only the unchanged historical available point bank");
            verifyOrdinarySGate(snapshot);
            ordinarySAdmission.put("schema",2);ordinarySAdmission.put("scope","original_native_available_points_for_ordinary_s_entry");
            ordinarySAdmission.put("identity",identity);ordinarySAdmission.put("actor",p.getStringUUID());
            ordinarySAdmission.put("gate",gate.getStringUUID());ordinarySAdmission.put("maximum_inputs",39);
            ordinarySAdmission.put("initial",sAdmissionState(snapshot));ordinarySAdmission.put("inputs",inputs);
            ordinarySAdmission.put("final",sAdmissionState(snapshot));
            while(!snapshot.getBoolean("soloAllowed")){
                h.assertTrue(inputs.size()<39&&state.SkillPoints>=10&&state.SkillPoints==390-10*inputs.size(),
                        "Native S entry must fit the original finite point bank: "+snapshot);
                var feet=p.blockPosition();var session=PowerCombat.castSession(p);var position=p.position();
                h.assertTrue(level==p.serverLevel()&&level.hasChunkAt(feet)&&p.isAlive()&&!p.isRemoved()
                                &&!p.isCreative()&&!p.isSpectator()&&!p.isInvulnerable()&&!p.noPhysics&&!HunterMana.isFree(p)
                                &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&level.getEntity(p.getUUID())==p,
                        "The same original connected Survival actor owns this loaded native stat-button input");
                double points=state.SkillPoints,strength=state.Strength;long power=snapshot.getLong("hunterPower");
                var otherState=nonInvestmentNativeState();var inventory=p.getInventory().save(new ListTag());
                var persistent=p.getPersistentData().copy();var resources=sAdmissionResources();
                var authority=PowerPolicyServer.authorityLedger(p.server);
                // This public native handler owns both the exact point debit and
                // stat change. No gameplay state is written by this controller.
                PanelRework2ButtonMessage.handleButtonAction(p,0,feet.getX(),feet.getY(),feet.getZ(),10);
                h.assertTrue(f.state()==state&&state.SkillPoints==points-10&&state.Strength==strength+10
                                &&otherState.equals(nonInvestmentNativeState())&&resources.equals(sAdmissionResources())
                                &&inventory.equals(p.getInventory().save(new ListTag()))&&persistent.equals(p.getPersistentData())
                                &&claims.equals(VesselClaimSavedData.get(p.server.overworld()).save(new CompoundTag(),p.registryAccess()))
                                &&authority==PowerPolicyServer.authorityLedger(p.server)&&PowerCombat.isCurrentSession(p,session)
                                &&p.position().equals(position)&&p.serverLevel()==level&&level.getEntity(p.getUUID())==p
                                &&p.server.getPlayerList().getPlayer(p.getUUID())==p
                                &&HunterAdvancements.definition(p).filter(d->d.familyId().equals(family)).isPresent(),
                        "One native Strength input debits ten owned points and preserves every other native field, resource and owner");
                var after=GateEntryManager.buildSnapshot(p,gate,"");verifyOrdinarySGate(after);
                h.assertTrue(after.getLong("hunterPower")>power,"Original native power must observe the actual paid stat investment");
                inputs.add(Map.ofEntries(Map.entry("sequence",inputs.size()),Map.entry("native_tick",p.server.getTickCount()),
                        Map.entry("button",0),Map.entry("amount",10),Map.entry("loaded_position",List.of(feet.getX(),feet.getY(),feet.getZ())),
                        Map.entry("points_before",points),Map.entry("points_after",state.SkillPoints),
                        Map.entry("strength_before",strength),Map.entry("strength_after",state.Strength),
                        Map.entry("power_before",power),Map.entry("power_after",after.getLong("hunterPower")),
                        Map.entry("solo_before",false),Map.entry("solo_after",after.getBoolean("soloAllowed")),
                        Map.entry("other_native_state_and_owners_unchanged",true)));
                snapshot=after;ordinarySAdmission.put("final",sAdmissionState(snapshot));
            }
            return snapshot;
        }
        void verifyOrdinarySGate(CompoundTag snapshot){
            h.assertTrue(gate!=null&&gate.isAlive()&&!gate.isRemoved()&&p.serverLevel().getEntity(gate.getUUID())==gate
                            &&snapshot.getBoolean("valid")&&gate.getStringUUID().equals(snapshot.getString("gateKey"))
                            // The public snapshot may intentionally underestimate
                            // an unentered gate. Native solo entry uses this owner.
                            &&DungeonExpansionCompatibility.gateRank(gate)==6&&snapshot.getInt("hunterRankScore")==6
                            &&!snapshot.getBoolean("nationalLevel")&&snapshot.getBoolean("soloPowerRequirement")
                            &&snapshot.getLong("targetPower")==21_000,
                    "Only the unchanged original ordinary S Gate and native power requirement own this assessment: "+snapshot);
        }
        private boolean citadelMeasured;
        private int earnedInputs, citadelVitalitySpent;
        private int vitalityPlan(){
            return CONTEXTUAL.equals(caseName)&&"1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))
                    &&!"1".equals(System.getenv("HG_ALPHA21_MEASURE_CITADEL"))?120:180;
        }
        // Optional comparison to the original all-Strength raid. Only distribute
        // points already held after all five returns. Preserve the S entry path.
        private boolean splitCitadelBank(){
            return !citadelMeasured && identity.equals("iron_body")
                    &&"1".equals(System.getenv("HG_ALPHA21_MEASURE_CITADEL"))
                    &&"1".equals(System.getenv("HG_ALPHA21_CITADEL_SPLIT"));
        }
        /** Separate from the historical S licence setup. Spend only the live
         * remaining bank, one public panel input per tick, after all five
         * original checkpoints. The original GOD gate still decides entry. */
        private boolean investReturnedBank(){
            var state=f.state();var feet=p.blockPosition();var level=p.serverLevel();
            h.assertTrue(positiveComponent&&returned.size()==5&&kind==Kind.DIVINE
                            &&!MonarchAuthorityTrials.ownsReturn(p)&&NativeGodQualification.earned(p)
                            &&level==p.server.overworld()&&!p.isChangingDimension()&&level.hasChunkAt(feet)
                            &&level.getEntity(p.getUUID())==p&&p.server.getPlayerList().getPlayer(p.getUUID())==p
                            &&state.SkillPoints>=0&&state.SkillPoints==Math.rint(state.SkillPoints)&&state.SkillPoints<=1000,
                    "Only the same returned, qualified owner may use the remaining point bank");
            if(state.SkillPoints==0)return true;
            h.assertTrue(++earnedInputs<=109,"Finite original 10/1 stat panel input budget");
            int amount=state.SkillPoints>=10?10:1;
            double points=state.SkillPoints,strength=state.Strength,vitality=state.Vitality;
            boolean bolster=(CONTEXTUAL.equals(caseName)||splitCitadelBank())&&citadelVitalitySpent+amount<=vitalityPlan();
            int button=bolster?3:0;
            var other=nonInvestmentNativeState(bolster?"Vitality":"Strength");var resources=sAdmissionResources();
            var inv=p.getInventory().save(new ListTag());var persisted=p.getPersistentData().copy();
            var session=PowerCombat.castSession(p);var position=p.position();
            var authority=PowerPolicyServer.authorityLedger(p.server);
            PanelRework2ButtonMessage.handleButtonAction(p,button,feet.getX(),feet.getY(),feet.getZ(),amount);
            h.assertTrue(f.state()==state&&state.SkillPoints==points-amount
                            &&state.Strength==strength+(bolster?0:amount)&&state.Vitality==vitality+(bolster?amount:0)
                            &&other.equals(nonInvestmentNativeState(bolster?"Vitality":"Strength"))&&resources.equals(sAdmissionResources())
                            &&inv.equals(p.getInventory().save(new ListTag()))&&persisted.equals(p.getPersistentData())
                            &&PowerCombat.isCurrentSession(p,session)&&authority==PowerPolicyServer.authorityLedger(p.server)
                            &&p.serverLevel()==level&&p.position().equals(position)&&level.getEntity(p.getUUID())==p,
                    "Preparation spends only existing points through the selected native panel button "+button);
            if(bolster)citadelVitalitySpent+=amount;
            System.out.println("HG_AUTHORITY_INVESTMENT "+new com.google.gson.Gson().toJson(Map.of(
                    "actor",p.getStringUUID(),"tick",p.server.getTickCount(),"button",button,"amount",amount,
                    "before",points,"after",state.SkillPoints,"strength_before",strength,"strength_after",state.Strength,
                    "vitality_before",vitality,"vitality_after",state.Vitality)));
            return false;
        }
        CompoundTag nonInvestmentNativeState(){return nonInvestmentNativeState("Strength");}
        CompoundTag nonInvestmentNativeState(String stat){
            var copy=f.state().serializeNBT(p.registryAccess()).copy();
            copy.remove(stat);copy.remove("SkillPoints");return copy;
        }
        Map<String,Object> sAdmissionState(CompoundTag snapshot){
            var state=f.state();var row=new LinkedHashMap<String,Object>(Map.of("points",state.SkillPoints,
                    "stats",Map.of("strength",state.Strength,"vitality",state.Vitality,"intelligence",state.Intelligence,
                            "speed",state.Speed,"perception",state.perception,"durability",state.Durability),
                    "resources",sAdmissionResources(),"power",snapshot.getLong("hunterPower"),
                    "solo_allowed",snapshot.getBoolean("soloAllowed"),"target_power",snapshot.getLong("targetPower"),
                    "gate_rank",snapshot.getInt("gateRank"),"hunter_rank_score",snapshot.getInt("hunterRankScore"),
                    "native_power_requirement",snapshot.getBoolean("soloPowerRequirement"),"national_level",snapshot.getBoolean("nationalLevel")));
            row.put("native_gate_rank",DungeonExpansionCompatibility.gateRank(gate));
            row.put("native_gate_rank_source","DungeonExpansionCompatibility.gateRank");
            row.put("assessment_state",snapshot.getString("assessmentState"));return row;
        }
        Map<String,Object> sAdmissionResources(){
            var state=f.state();return Map.ofEntries(Map.entry("health",p.getHealth()),Map.entry("max_health",p.getMaxHealth()),
                    Map.entry("absorption",p.getAbsorptionAmount()),Map.entry("level",state.Level),Map.entry("previous_level",state.prevLevel),
                    Map.entry("xp",state.Xp),Map.entry("mana_capacity",state.Mana),Map.entry("mana_balance",state.MP),
                    Map.entry("native_mana",HunterMana.current(p)),Map.entry("gold",state.golds),
                    Map.entry("food",p.getFoodData().getFoodLevel()),Map.entry("saturation",p.getFoodData().getSaturationLevel()));
        }
        List<LivingEntity> targets(MonarchAuthorityTrials.Observation observation){
            var level=p.serverLevel();var instance=DungeonInstanceSavedData.get(level).getInstance(observation.instance()).orElseThrow();
            h.assertTrue(instance.participants().equals(Set.of(p.getUUID()))&&instance.encounters().size()<=4&&instance.rooms().size()==1,
                    "One exact original solo native instance owns the bounded trial");
            var result=new ArrayList<LivingEntity>();
            for(var encounter:instance.encounters())for(var id:encounter.trackedMobs()){
                var entity=level.getEntity(id);if(!(entity instanceof Mob body)||!body.isAlive()||body.isRemoved())continue;
                h.assertTrue(!body.isNoAi()&&!body.isInvulnerable()&&!body.noPhysics
                                &&body.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                                &&instance.id().toString().equals(body.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG)),
                        "Only original native spawned enemies with unchanged AI, physics and health owner are targets");
                var previous=observedBodies.putIfAbsent(id,body);h.assertTrue(previous==null||previous==body,"Original enemy identity cannot be replaced");
                h.assertTrue(observedBodies.size()<=8,"One bounded original roster; no artificial replacement enemies");result.add(body);
            }
            if(kind==Kind.DISCOVERY&&!initialDiscoveryCohortChecked){
                // Native teleport acknowledgement can delay this first input.
                // Bind the original ARM time to the first current gallery wave,
                // not to later waves that legitimately activate after combat.
                long firstScheduled=instance.encounters().stream().filter(e->e.activated()&&!e.completed())
                        .filter(e->result.stream().anyMatch(body->e.trackedMobs().contains(body.getUUID())))
                        .mapToLong(DungeonInstanceSavedData.EncounterState::scheduledGameTime).min().orElse(-1);
                var checkpoint=PowerPolicyServer.authorityLedger(p.server).monarchJourneys().get(observation.attempt());
                h.assertTrue(firstScheduled>=0&&checkpoint!=null&&checkpoint.state()==MonarchAuthorityJourney.State.ARMED
                                &&checkpoint.owner().equals(p.getUUID())&&checkpoint.instance().equals(instance.id())
                                &&checkpoint.armedAt()>=firstScheduled,
                        "Original Discovery cannot arm before its first actual native gallery cohort: scheduled="+firstScheduled
                                +" armed="+(checkpoint==null?-1:checkpoint.armedAt()));
                initialDiscoveryCohortChecked=true;
            }
            result.sort(Comparator.comparingDouble(p::distanceToSqr));return result;
        }
        // Only the independent contextual driver. Once all lessons are paid,
        // use the existing Citadel reserve decision during a real Rebuke gap.
        // Reach, native availability, learned roots and the exact debit still
        // control every attempt. Never delay a ready form or main guard.
        void fieldCover(LivingEntity nearest,boolean active){
            if(!CONTEXTUAL.equals(caseName)||kind!=Kind.DIVINE||!"1".equals(System.getenv("HG_ALPHA21_FIELD_BALANCE"))
                    ||age-lastCast<8||!p.hasLineOfSight(nearest)||p.distanceToSqr(nearest)>64)return;
            int remaining=AbilityCooldowns.remainingTicks(p,"huntersgates",MonarchTechniques.IRON_REBUKE);
            if(remaining<24)return;
            var running=PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION,
                    PowerCatalog.Operator.BARRIER,PowerCatalog.Operator.BUFF);
            boolean guarded=running.contains(MonarchTechniques.IRON_REBUKE)
                    ||running.contains("reinforcement_1")||running.contains("reinforcement_2");
            var input=ChamberRetreat.citadelCover(p.distanceToSqr(nearest),active,guarded,remaining,id->{
                var ability=PowerCatalog.get().abilities().get(id);
                return ability!=null&&HunterSkills.hasLearned(p,ability.name())
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates",id)<=0;
            });
            if(input==null)return;
            double before=HunterMana.current(p);
            boolean accepted=cast(input);
            System.out.println("HG_FIELD_RESERVE tick="+p.server.getTickCount()+" age="+age+" root="+input
                    +" rebuke="+remaining+" accepted="+accepted+" debit="+(before-HunterMana.current(p))
                    +" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel());
        }
        void combat(MonarchAuthorityTrials.Observation observation){
            var targets=targets(observation);if(targets.isEmpty())return;
            var goals=MonarchAuthorityRules.goals(identity,kind);var prior=MonarchAuthorityTrials.lessonProgress(p);
            h.assertTrue(prior.size()==observation.goals(),"Read-only lesson observations match the production owner");
            var goal=prior.size()<goals.size()?goals.get(prior.size()):null;
            LivingEntity selected=targets.getFirst();
            if(goal!=null&&goal.targetReference()>=0){var id=prior.get(goal.targetReference()).target();
                selected=targets.stream().filter(t->t.getUUID().equals(id)==goal.sameTarget()).findFirst().orElse(selected);}
            observeCombat(observation,prior,targets,selected);
            face(selected.getEyePosition());
            String manifest=manifestation();
            if(goal==null){
                cast(manifest);if(transformed(manifest))melee(selected);
                if(identity.equals("destruction"))cast(MonarchTechniques.DESTRUCTION_BREATH);
                if(identity.equals("frost")&&p.hasLineOfSight(selected))cast(MonarchTechniques.FROST_DOMAIN);
                if(identity.equals("plague")&&p.hasLineOfSight(selected))cast(MonarchTechniques.PLAGUE_DOMAIN);
                // 16684979733 spent 29 of 32 ingots before Divine. Only optional
                // extra summons after the last lesson draw from the surplus.
                if(identity.equals("creation")&&MonarchTrialPreparationRules.spareConstructAfter(
                        kind,p.getInventory().countItem(Items.IRON_INGOT)))cast(MonarchTechniques.CREATION_CONSTRUCT);
                boolean active=transformed(manifest);
                // Creation 16681478319 stood in reach during swing recovery
                // against six originals. A real attack has already been attempted.
                if(identity.equals("creation")&&kind==Kind.DIVINE&&active&&selected.isAlive()&&!selected.isRemoved()
                        &&ChamberRetreat.spaceDuringSwing(age-lastAttack,p.distanceToSqr(selected))){
                    retreat(selected,4.5,targets);return;
                }
                // Once the authored lessons are confirmed, the actor still
                // needs a funded defeat. Use the original spacing controller
                // during native swing recovery and inactive form intervals.
                boolean iron=identity.equals("iron_body");
                if(iron&&(kind==Kind.COMPLETE||kind==Kind.DIVINE)
                        ||(identity.equals("void")||identity.equals("evolution"))&&MonarchAuthorityRules.combat(kind)){
                    if(!selected.isAlive()||selected.isRemoved())return;
                    if(iron&&p.distanceToSqr(selected)<=25)cast(MonarchTechniques.IRON_REBUKE);
                    if(iron)fieldCover(selected,active);
                    if(!active)retreat(selected,5,targets);
                    else if(ChamberRetreat.breakContact(age-lastAttack,p.distanceToSqr(selected)))
                        retreat(selected,4.5,targets);
                    else if("native_reach".equals(lastMeleeDecision)||"native_sight".equals(lastMeleeDecision))
                        approach(selected,2.4);
                    return;
                }
                // Frost replay 16643132098 completed both lessons but then
                // stood behind cover, repeatedly spending on an unseen Cerberus.
                // Plague replay 16644395819 also spent its final eight
                // samples with no sight of Cerberus after both lessons.
                // Destruction 16647298697 completed all three lessons, but
                // remained outside melee reach at one position for 120+
                // ticks. Reuse the same physical detour for armed Discovery.
                if((identity.equals("frost")||identity.equals("plague")
                        // Evolution 16654886919 made 8,978 visits
                        // to melee logic, ending with a stalled straight-line approach.
                        // 16678606927: Iron finished both lessons but never
                        // closed 12.3 blocks to the live original Cerberus.
                        ||(identity.equals("destruction")||identity.equals("evolution")||iron)&&kind==Kind.DISCOVERY)
                        &&active&&selected.isAlive()&&!selected.isRemoved()){
                    if(identity.equals("plague")&&MonarchAuthorityRules.combat(kind)
                            &&ChamberRetreat.breakContact(age-lastAttack,p.distanceToSqr(selected))){
                        retreat(selected,4.5,targets);return;
                    }
                    var here=p.position();boolean blind=!p.hasLineOfSight(selected);
                    if(blind||here.subtract(selected.position()).multiply(1,0,1).lengthSqr()>=2.4*2.4){
                        boolean submitted=coveredApproach.step(age,selected,new ChamberRetreat.Point(here.x,here.z),
                                new ChamberRetreat.Point(selected.getX(),selected.getZ()),blind,
                                step->moveToward(here.add(step.x(),0,step.z())));
                        if(iron)observeApproachInput(blind?"covered":"visible",0,here,selected,2.4,submitted);
                    }
                    return;
                }
                // These paid forms end before their native cooldowns. Ordinary
                // movement avoids standing in melee contact during that gap.
                // Existing paid Domain/guardian routes remain active; melee
                // still requires the actor's active paid manifestation.
                if((identity.equals("iron_body")||identity.equals("frost")
                        ||identity.equals("creation")||identity.equals("plague")||identity.equals("evolution")||identity.equals("destruction"))&&!active)retreat(selected,5,targets);
                else if(identity.equals("creation")&&kind==Kind.DISCOVERY&&active)approachCreationDiscovery(selected,2.4);
                else approach(selected,active?2.4:5);return;
            }
            // A later lesson can require renewal of a source whose original
            // native cooldown still runs. Back away until a distinct paid cast
            // actually exists; approaching cannot make that cast ready sooner.
            if(waitingForRecast(goal,prior)){retreat(targets.getFirst(),5.2,targets);return;}
            if(goal.ability().equals(MonarchTechniques.DESTRUCTION_BREATH)&&targets.size()>1){
                if(goal.castReference()>=0&&goal.sameCast())return;
                if(AbilityCooldowns.remainingTicks(p,"huntersgates",goal.ability())>0){
                    retreat(targets.getFirst(),5,targets);return;
                }
                // 16639446149 locked onto a distant target while the nearer
                // opponent crossed behind the caster during the 24-tick charge.
                // Aim between rays, not world positions. Do not spend the one
                // opening cast while either original is out of the cone.
                var eye=p.getEyePosition();
                var first=targets.getFirst();var second=targets.get(1);
                var near=first.getEyePosition().subtract(eye);
                var far=second.getEyePosition().subtract(eye);
                var aim=near.normalize().add(far.normalize()).normalize();
                // 6dc65362 held the same aligned pair at 2.27 and 9.21 blocks for
                // three samples across 40 ticks. Native range, cone, visibility,
                // charge and the same-cast two-target outcome remain mandatory.
                if(!breathOpening.ready(age,first,second,new ChamberRetreat.Point(near.x,near.z),
                        new ChamberRetreat.Point(far.x,far.z))
                        ||!com.huntersandgates.families.destruction.DestructionBreathRules.covered(near.lengthSqr(),near.dot(aim))
                        ||!com.huntersandgates.families.destruction.DestructionBreathRules.covered(far.lengthSqr(),far.dot(aim))
                        ||!PowerCombat.hasLoadedLineOfSight(p,first)||!PowerCombat.hasLoadedLineOfSight(p,second)){
                    if(near.horizontalDistanceSqr()<16||far.horizontalDistanceSqr()<16)retreat(first,5,targets);
                    else if(far.lengthSqr()>24*24)approach(second,16);
                    else{
                        var side=new Vec3(-near.z,0,near.x).normalize();
                        if(side.dot(far)>0)side=side.scale(-1);
                        if(!moveToward(p.position().add(side)))moveToward(p.position().subtract(side));
                    }
                    return;
                }
                face(eye.add(aim));
            }else if(goal.mechanic()==MonarchAuthorityRules.Mechanic.BEAM&&targets.size()>1){
                var center=targets.get(0).getEyePosition().add(targets.get(1).getEyePosition()).scale(.5);face(center);
            }
            if(goal.mechanic()==MonarchAuthorityRules.Mechanic.TELEPORT){
                var horizontal=selected.position().subtract(p.position()).multiply(1,0,1);
                if(horizontal.lengthSqr()>.01)face(p.getEyePosition().add(horizontal.normalize().scale(10)));
            }
            boolean retained=goal.castReference()>=0&&goal.sameCast();
            if(!retained)cast(goal.ability());
            switch(goal.mechanic()){
                case TRANSFORMATION->{if(transformed(goal.ability()))melee(selected);approach(selected,2.4);}
                case GUARD->approach(selected,2.2);
                case CONTROL->{cast(manifest);if(transformed(manifest))melee(selected);approach(selected,2.2);}
                case REPAIR->approach(selected,2.2);
                case DOMAIN,INFECTION,INFECTION_SPREAD,SUMMON_ASSIST->{
                    // A live area or pack may work from outside melee. Keep
                    // the lesson's selected target and original cast reference.
                    var nearest=targets.getFirst();
                    // 16644395819 lost 43 HP waiting for Brood in contact
                    // with five originals. Keep the actual paid lesson and
                    // target, moving while the summoned bodies do their work.
                    // Creation 16654129649 also remained in contact with
                    // all six original guardians while awaiting the final
                    // renewed construct assist. Retreat without replacing it.
                    if((identity.equals("void")||identity.equals("evolution")||identity.equals("plague")
                            // Frost 16681613704 stood within a block of the front
                            // line while awaiting guardian contact in Divine.
                            ||(identity.equals("creation")||identity.equals("frost")&&kind==Kind.DIVINE)
                                &&goal.mechanic()==MonarchAuthorityRules.Mechanic.SUMMON_ASSIST)
                            &&MonarchAuthorityRules.combat(kind)
                            &&p.distanceToSqr(nearest)<16)retreat(nearest,4.5,targets);
                    else approach(selected,5.2);
                }
                case BEAM->{
                    // Breath fixes its direction but follows the actor. Withhold approach inputs
                    // through its two same-cast cone lessons; the next lesson resumes normal movement.
                    if(!identity.equals("destruction")||!goal.ability().equals(MonarchTechniques.DESTRUCTION_BREATH))approach(selected,8);
                }
                case TELEPORT,HIT->{}
            }
        }
        boolean waitingForRecast(MonarchAuthorityRules.Goal goal,List<MonarchAuthorityJourney.Paid> prior){
            if(AbilityCooldowns.remainingTicks(p,"huntersgates",goal.ability())<=0)return false;
            // Teleport has an immediate outcome; an unfulfilled lesson has no
            // pending timed source that requires standing beside an attacker.
            if(goal.mechanic()==MonarchAuthorityRules.Mechanic.TELEPORT)return true;
            if(goal.castReference()<0||goal.sameCast())return false;
            var original=receipts.get(prior.get(goal.castReference()).cast());
            h.assertTrue(original!=null&&original.actorId().equals(p.getUUID())
                            &&original.level()==p.serverLevel()&&original.abilityId().equals(goal.ability()),
                    "A renewed source keeps its original actor, world and exact paid reference");
            // Observing a later real receipt only resumes controller movement.
            // The production owner still requires its own useful paid outcome.
            return receipts.values().stream().noneMatch(receipt->receipt.actorId().equals(p.getUUID())
                    &&receipt.level()==p.serverLevel()&&receipt.abilityId().equals(goal.ability())
                    &&receipt.tick()>original.tick()&&receipt.paidAmount()>0&&!receipt.borrowed()
                    &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA);
        }
        String manifestation(){return switch(identity){
            case "destruction"->MonarchTechniques.DESTRUCTION_MANIFESTATION;case "frost"->MonarchTechniques.FROST_MANIFESTATION;
            case "evolution"->MonarchTechniques.EVOLUTION_MANIFESTATION;case "plague"->MonarchTechniques.PLAGUE_MANIFESTATION;
            case "iron_body"->MonarchTechniques.IRON_MANIFESTATION;case "creation"->MonarchTechniques.CREATION_MANIFESTATION;
            case "void"->MonarchTechniques.VOID_MANIFESTATION;default->throw new AssertionError(identity);};}
        boolean transformed(String root){
            boolean active=PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION).contains(root);
            lastManifestation=root;lastManifestationActive=active;lastManifestationAt=age;return active;
        }
        boolean cast(String root){
            if(age-lastCast<8||AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0)return false;
            var ability=PowerCatalog.get().abilities().get(root);h.assertTrue(ability!=null&&HunterSkills.hasLearned(p,ability.name()),"Original learned technique required: "+root);
            var received=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(p);
            try(var watch=NativeCastCommits.observe(p,1,received::add).orElseThrow()){HunterAbilityRegistry.cast(p,ability.name());}lastCast=age;
            if(received.isEmpty()){h.assertTrue(HunterMana.current(p)==before,"Native refusal creates no debit or fake source: "+root);return false;}
            var receipt=received.getFirst();h.assertTrue(received.size()==1&&receipt.ability()==ability&&!receipt.borrowed()
                            &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0
                            &&before-HunterMana.current(p)==receipt.paidAmount()&&receipts.putIfAbsent(receipt.eventId(),receipt)==null,
                    "One original learned cast owns its exact positive native resource receipt");
            h.assertTrue(receipts.size()<=1024,"Finite original input receipt inventory");paidMana+=receipt.paidAmount();return true;
        }
        void melee(LivingEntity target){
            meleeVisits++;lastMeleeAt=age;
            // Keep the original short-circuit order and exactly one invocation
            // of each native decision. The record does not retry a refused hit.
            if(age-lastAttack<20){lastMeleeDecision="input_spacing";return;}
            if(!p.canInteractWithEntity(target,0)){lastMeleeDecision="native_reach";return;}
            if(!p.hasLineOfSight(target)){lastMeleeDecision="native_sight";return;}
            lastMeleeDecision="original_attack";
            face(target.getEyePosition());
            float health=target.getHealth(),absorption=target.getAbsorptionAmount(),strength=p.getAttackStrengthScale(0);
            // The original client sends its attack before its swing animation;
            // ServerPlayer.swing resets the charge the native attack must read.
            p.attack(target);p.swing(InteractionHand.MAIN_HAND);lastAttack=age;
            meleeInputs++;if(target.getHealth()+target.getAbsorptionAmount()<health+absorption)meleeHealthChanges++;
            lastMeleeInput=Map.of("age",age,"target",target.getStringUUID(),"strength_before",strength,
                    "strength_after",p.getAttackStrengthScale(0),"health_before",health,"health_after",target.getHealth(),
                    "absorption_before",absorption,"absorption_after",target.getAbsorptionAmount());
        }
        void face(Vec3 target){
            var d=target.subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z)));
            p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
        }
        void approach(LivingEntity target,double range){
            var delta=target.position().subtract(p.position()).multiply(1,0,1);if(delta.lengthSqr()<range*range)return;
            moveToward(target.position());
        }
        void approachCreationDiscovery(LivingEntity target,double range){
            var origin=p.position();var delta=target.position().subtract(origin).multiply(1,0,1);
            if(delta.lengthSqr()<range*range)return;
            if(moveToward(target.position())){observeApproachInput("direct",0,origin,target,range,true);return;}
            // The original completed both lessons, then repeatedly aimed into
            // a gallery pillar. Only after a direct step submits no packet,
            // try the two same-sign axes; the native helper owns every guard.
            boolean xFirst=Math.abs(delta.x)>=Math.abs(delta.z);
            var x=new Vec3(delta.x,0,0);var z=new Vec3(0,0,delta.z);
            var axes=xFirst?List.of(x,z):List.of(z,x);
            for(int index=0;index<axes.size();index++){
                // Keep the raw axis magnitude: moveToward's .04 threshold
                // rejects short components before normalizing the .24 step.
                if(moveToward(origin.add(axes.get(index)))){
                    observeApproachInput((index==0)==xFirst?"x_axis":"z_axis",index+1,origin,target,range,true);return;
                }
            }
            observeApproachInput("no_supported_axis",2,origin,target,range,false);
        }
        void observeApproachInput(String choice,int axes,Vec3 origin,LivingEntity target,double range,boolean submitted){
            var actual=p.position();
            lastApproachInput=Map.of("age",age,"choice",choice,"axes_inspected",axes,"maximum_axes",2,
                    "native_step",.24,"original_target",target.getStringUUID(),"range",range,"packet_submitted",submitted,
                    "origin",List.of(origin.x,origin.y,origin.z),"actual",List.of(actual.x,actual.y,actual.z));
        }
        void retreat(LivingEntity target,double range,List<LivingEntity> originals){
            // Reuse only this tick's bounded original roster. A stale, removed
            // or replaced body cannot provide a movement clearance claim.
            var level=p.serverLevel();
            if(originals.isEmpty()||originals.size()>8||originals.stream().noneMatch(body->body==target)
                    ||originals.stream().anyMatch(body->!body.isAlive()||body.isRemoved()||body.level()!=level
                            ||level.getEntity(body.getUUID())!=body||observedBodies.get(body.getUUID())!=body))return;
            var origin=p.position();var away=origin.subtract(target.position()).multiply(1,0,1);
            if(away.lengthSqr()>=range*range)return;
            if(kind==Kind.COMPLETE||kind==Kind.DIVINE){
                var direction=ChamberRetreat.steer(new ChamberRetreat.Point(origin.x,origin.z),
                        originals.stream().map(body->new ChamberRetreat.Point(body.getX(),body.getZ())).toList());
                if(direction!=null&&moveToward(origin.add(direction.x(),0,direction.z()))){
                    observeRetreatInput("chamber_turn",0,origin,originals);return;
                }
            }
            // An overlapping nearest body rules out its own heading. The
            // bounded crowd solver above can still find a legal separating step.
            if(away.lengthSqr()<.04)return;
            var heading=away.normalize();double clearance=nearestOriginalDistanceSquared(origin,originals);
            if(nearestOriginalDistanceSquared(origin.add(heading.scale(.24)),originals)>clearance+1e-7
                    &&moveToward(origin.add(away))){observeRetreatInput("straight",0,origin,originals);return;}
            // The original Iron replay reached z=1.30053 and then requested
            // the same blocked outward step until death. Try only the two
            // tangents after a refused direct step, without another scene scan.
            var tangents=List.of(new Vec3(-heading.z,0,heading.x),new Vec3(heading.z,0,-heading.x));
            for(int index=0;index<tangents.size();index++){
                var next=origin.add(tangents.get(index).scale(.24));
                if(nearestOriginalDistanceSquared(next,originals)<=clearance+1e-7)continue;
                if(moveToward(next)){observeRetreatInput(index==0?"left_tangent":"right_tangent",index+1,origin,originals);return;}
            }
            observeRetreatInput("no_supported_tangent",2,origin,originals);
        }
        double nearestOriginalDistanceSquared(Vec3 point,List<LivingEntity> originals){
            return originals.stream().mapToDouble(body->point.subtract(body.position()).multiply(1,0,1).lengthSqr()).min().orElse(0);
        }
        void observeRetreatInput(String choice,int tangents,Vec3 origin,List<LivingEntity> originals){
            var actual=p.position();
            lastRetreatInput=Map.of("age",age,"choice",choice,"tangents_inspected",tangents,"maximum_tangents",2,
                    "native_step",.24,"origin",List.of(origin.x,origin.y,origin.z),"actual",List.of(actual.x,actual.y,actual.z),
                    "clearance_squared_before",nearestOriginalDistanceSquared(origin,originals),
                    "clearance_squared_after",nearestOriginalDistanceSquared(actual,originals));
        }
        boolean moveToward(Vec3 destination){
            var d=destination.subtract(p.position()).multiply(1,0,1);if(d.lengthSqr()<.04||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return false;
            var delta=d.normalize().scale(ChamberRetreat.STEP);var next=p.position().add(delta);var box=p.getBoundingBox().move(delta);
            if(!PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,box)||p.serverLevel().containsAnyLiquid(box))return false;
            var feet=BlockPos.containing(next).below();if(!p.serverLevel().hasChunkAt(feet)
                    ||!p.serverLevel().getBlockState(feet).isFaceSturdy(p.serverLevel(),feet,net.minecraft.core.Direction.UP))return false;
            p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,p.getYRot(),p.getXRot(),p.onGround()));
            // A submitted input consumes this tick even if the native listener
            // refuses it. Never issue a second packet or amplify the gait.
            return true;
        }
        void useOriginalExit(MonarchAuthorityTrials.Observation observation){
            var level=p.serverLevel();var instance=DungeonInstanceSavedData.get(level).getInstance(observation.instance()).orElseThrow();
            h.assertTrue(instance.completed(),"Only the genuinely cleared original S instance may supply the native exit");
            var portals=level.getEntitiesOfClass(Portal12Entity.class,p.getBoundingBox().inflate(64),e->e.isAlive()&&!e.isRemoved());
            h.assertTrue(portals.size()<=1,"Only one original native return portal may own this expedition");if(portals.isEmpty())return;
            var exit=portals.getFirst();face(exit.getEyePosition());
            if(p.canInteractWithEntity(exit,0)&&p.hasLineOfSight(exit))exit.mobInteract(p,InteractionHand.MAIN_HAND);else moveToward(exit.position());
        }
        double preLevel,preXp,prePoints;
        int firstReturnTick=-1;
        boolean verifyStageXP(MonarchAuthorityJourney won){
            int amount=switch(kind){case PARTIAL->4928;case COMPLETE->13312;case DIVINE->29952;default->0;};
            if(amount==0)return true;
            // Observe two normal post-return player ticks. No simulated level-up
            // call or repair of the bank, character, cooldowns, or inventory.
            if(firstReturnTick<0)firstReturnTick=age;
            if(age-firstReturnTick<2)return false;
            var saved=p.getPersistentData().getCompound("PlayerPersisted")
                    .getCompound("huntersgates:monarch_stage_xp_v1").getCompound(identity+"/"+kind.name());
            h.assertTrue(saved.getInt("schema")==1&&saved.getInt("xp")==amount
                    &&p.getUUID().equals(saved.getUUID("owner"))&&won.attempt().equals(saved.getUUID("attempt"))
                    &&won.returned().orElseThrow().receipt().equals(saved.getUUID("receipt")),
                    "Stage XP must refer to the original returned certificate");
            var state=f.state();
            var expected=com.huntersandgates.progression.UncappedProgressionRules.advance((int)preLevel,
                    new java.math.BigDecimal(preXp+amount),0);
            System.out.println("HG_AUTHORITY_NATIVE_REWARD "+new com.google.gson.Gson().toJson(Map.of(
                    "actor",p.getStringUUID(),"stage",kind.name(),"attempt",won.attempt().toString(),
                    "amount",amount,"prior_level",preLevel,"level",state.Level,"prior_xp",preXp,"xp",state.Xp,
                    "prior_points",prePoints,"points",state.SkillPoints)));
            h.assertTrue(state.Level==expected.level()&&state.SkillPoints==prePoints+expected.skillPointsGained()
                            &&Math.abs(state.Xp-expected.remainingXp().doubleValue())<1e-7,
                    "Returned XP must settle once through native leveling and original point rewards");
            return true;
        }
        void verifyReturn(MonarchAuthorityJourney original){
            h.assertTrue(original.returnedVictory()&&original.owner().equals(p.getUUID())&&original.kind()==kind
                            &&p.serverLevel()==p.server.overworld()&&!p.isChangingDimension()
                            &&original.returned().isPresent()&&PowerPolicyServer.authorityLedger(p.server).monarchJourneys().get(original.attempt())==original,
                    "An actual original saved physical return precedes every later stage");
            if(kind!=Kind.ATTUNEMENT){
                h.assertTrue(!original.fatal().isEmpty()&&original.fatal().size()==original.defeats().size()
                                &&original.fatal().stream().allMatch(v->receipts.containsKey(v.cast())
                                    &&receipts.get(v.cast()).paidAmount()==v.mana()&&observedBodies.containsKey(v.target())
                                    &&!observedBodies.get(v.target()).isAlive()),
                        "Every required dead original enemy retains its own actual positive native payment");
                MonarchAuthorityJourney.validateGoals(identity,kind,original.useful(),original.armedAt(),original.updatedAt());
            }
            if(kind==Kind.ATTUNEMENT)h.assertTrue(p.getInventory().items.stream().noneMatch(stack->
                            com.huntersandgates.equipment.AuthorityFragmentItem.read(stack).filter(mark->mark.fragment().equals(original.fragment())).isPresent())
                            &&PowerPolicyServer.authorityLedger(p.server).fragments().get(original.fragment()).consumed(),
                    "The authentic physical Fragment is really consumed once before returned Attunement");
            if(kind==Kind.DIVINE)h.assertTrue(MonarchEndgameQualification.earnedGod(p).isPresent()&&NativeGodQualification.earned(p),
                    "Only the complete original returned chain admits the later donor God component");
            try{
                var world=p.server.getWorldPath(LevelResource.ROOT);var saved=world.resolve("data").resolve(PowerPolicySavedData.NAME+".dat");
                var nbt=NbtIo.readCompressed(saved,NbtAccounter.create(64L*1024*1024)).getCompound("data");
                h.assertTrue(nbt.getCompound(AuthorityLedgerCodec.TAG_KEY).equals(AuthorityLedgerCodec.write(PowerPolicyServer.authorityLedger(p.server))),
                        "Original native world storage contains this exact returned Authority revision");
                var playerFile=p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID()+".dat");
                var directory=Path.of("shared-monarch-evidence",identity);Files.createDirectories(directory);
                var checkpoint=directory.resolve(kind.name().toLowerCase(Locale.ROOT)+"-player.original.nbt");Files.copy(playerFile,checkpoint);
                // The original reward checkpoint can legitimately precede
                // PlayerTickEvent.Post. Retain it intact, then independently
                // save and compare the post-level actor via the native owner.
                if(positiveComponent&&MonarchTrialRewardRules.amount(kind.name())>0){
                    h.assertTrue(NativeStageBankWitness.save(p),"The settled native player must be durably saved");
                    var settled=directory.resolve(kind.name().toLowerCase(Locale.ROOT)+"-bank.original.nbt");
                    Files.copy(playerFile,settled);
                    var data=NbtIo.readCompressed(settled,NbtAccounter.create(8L*1024*1024));
                    var cap=data.getCompound("neoforge:attachments").getCompound("sololeveling:player_variables");
                    h.assertTrue(data.hasUUID("UUID")&&data.getUUID("UUID").equals(p.getUUID())
                                    &&cap.getDouble("Level")==f.state().Level&&cap.getDouble("Xp")==f.state().Xp
                                    &&cap.getDouble("SkillPoints")==f.state().SkillPoints,
                            "Original level, points and remaining XP persist after the native tick");
                    System.out.println("HG_AUTHORITY_SETTLED_BANK "+kind.name()+" "+hash(settled));
                }
                var worldCheckpoint=directory.resolve(kind.name().toLowerCase(Locale.ROOT)+"-world.original.nbt");Files.copy(saved,worldCheckpoint);
                snapshots.add(Map.of("kind",kind.name(),"attempt",original.attempt().toString(),"return",original.returned().orElseThrow().receipt().toString(),
                        "world_file",worldCheckpoint.toString(),"world_sha256",hash(worldCheckpoint),"player_file",checkpoint.toString(),"player_sha256",hash(checkpoint)));
            }catch(java.io.IOException failure){throw new AssertionError("Original native saved return evidence is unavailable",failure);}
            System.out.println("HG_ALPHA2_SHARED_MONARCH_RETURN "+new com.google.gson.Gson().toJson(Map.of(
                    "identity",identity,"kind",kind.name(),"attempt",original.attempt(),"paid_fatals",original.fatal().size(),"goals",original.useful().size())));
        }
        String status(){return "identity="+identity+" kind="+kind+" phase="+phase+" tick="+age+" health="+p.getHealth()+" mana="+HunterMana.current(p)
                +" current="+MonarchAuthorityTrials.observe(p).orElse(null);}
        void trace(boolean terminal){if(!terminal&&age-traceAt<200)return;traceAt=age;System.out.println("HG_ALPHA2_SHARED_MONARCH_TRACE "+status());}
        /** Retain the original controller's observations before its paid sources
         * and temporary bodies retire. The same bounded window follows every
         * combat stage; these records never admit an outcome. */
        void observeCombat(MonarchAuthorityTrials.Observation observation,List<MonarchAuthorityJourney.Paid> prior,
                List<LivingEntity> targets,LivingEntity selected){
            lastCombatObservation=observation;lastCombatObservationAge=age;observedLessons=prior;lastObservedTargets=List.copyOf(targets);lastObservedTarget=selected;
            if(age-combatObservationAt<20)return;
            combatObservationAt=age;retainCombatObservation("before_original_controller_input");
        }
        void retainCombatObservation(String phase){
            try{
                var row=new LinkedHashMap<String,Object>();row.put("age",age);row.put("phase",phase);
                row.put("native_tick",p.server.getTickCount());row.put("world_tick",p.serverLevel().getGameTime());
                row.put("simulation_distance",p.server.getPlayerList().getSimulationDistance());
                row.put("view_distance",p.server.getPlayerList().getViewDistance());row.put("actor",bodyObservation(p));
                row.put("actor_attack_strength_at_observation",p.getAttackStrengthScale(0));
                row.put("original_owner_observation",lastCombatObservation);
                row.put("original_owner_observation_age",lastCombatObservationAge);
                row.put("selected_original_target",lastObservedTarget==null?"":lastObservedTarget.getStringUUID());
                row.put("original_lesson_count",observedLessons.size());row.put("original_lessons",observedLessons.stream().limit(8).toList());
                row.put("original_targets",lastObservedTargets.stream().limit(8).map(this::bodyObservation).toList());
                row.put("original_paid_casts",receipts.size());row.put("original_paid_mana",paidMana);
                if(identity.equals("creation"))row.put("iron_ingots",p.getInventory().countItem(Items.IRON_INGOT));
                row.put("last_cast_age",lastCast);row.put("last_attack_age",lastAttack);
                row.put("melee_visits",meleeVisits);row.put("melee_inputs",meleeInputs);row.put("melee_health_decreases",meleeHealthChanges);
                row.put("last_melee_decision",lastMeleeDecision);row.put("last_melee_age",lastMeleeAt);row.put("last_melee_input",lastMeleeInput);
                row.put("last_original_manifestation_query",Map.of("age",lastManifestationAt,"root",lastManifestation,"active",lastManifestationActive));
                row.put("last_retreat_input",lastRetreatInput);
                row.put("last_approach_input",lastApproachInput);
                // The loaded lookup is bounded independently of matching tags.
                // No targeting, LOS, permission/lease getter or chunk load runs.
                // Tags identify candidates only; they never prove a paid source.
                int[] scanned={0},matched={0};var summons=new ArrayList<Map<String,Object>>();
                p.serverLevel().getEntities().get(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
                        p.getBoundingBox().inflate(32),body->{
                            if(++scanned[0]<=128&&body instanceof LivingEntity living){
                                var data=existingEntityData(body);
                                if(data!=null&&data.getBoolean("huntersgates_temporary_summon")
                                        &&p.getStringUUID().equals(data.getString("huntersgates_summoner"))){
                                    if(identity.equals("plague"))broodCandidate(living);
                                    matched[0]++;if(summons.size()<8)summons.add(bodyObservation(living));
                                }
                            }
                            return scanned[0]>=129?net.minecraft.util.AbortableIterationConsumer.Continuation.ABORT
                                    :net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                        });
                row.put("loaded_scene_roots_scanned",scanned[0]);row.put("loaded_scene_complete",scanned[0]<129);
                row.put("existing_entity_nbt_readable",EXISTING_ENTITY_DATA!=null);
                row.put("summon_tag_candidates_seen",matched[0]);row.put("summon_tag_candidates_truncated",matched[0]>8);
                row.put("summon_tag_candidates_not_paid_lease_proof",summons);
                combatObservationCount++;
                if(firstCombatObservations.size()<8)firstCombatObservations.add(row);
                else{if(recentCombatObservations.size()>=8)recentCombatObservations.removeFirst();recentCombatObservations.addLast(row);}
            }catch(RuntimeException diagnostic){combatObservationError=diagnostic.getClass().getName();}
        }
        private static java.lang.reflect.Field existingEntityDataField(){
            try{var field=Entity.class.getDeclaredField("persistentData");return field.trySetAccessible()?field:null;}
            catch(ReflectiveOperationException|RuntimeException unavailable){return null;}
        }
        private static CompoundTag existingEntityData(Entity body){
            // Entity.getPersistentData() allocates a missing tag. Diagnostics
            // must read the original nullable field without creating metadata.
            if(EXISTING_ENTITY_DATA==null)return null;
            try{return (CompoundTag)EXISTING_ENTITY_DATA.get(body);}
            catch(IllegalAccessException unavailable){throw new IllegalStateException("Existing native entity data is unreadable",unavailable);}
        }
        Map<String,Object> bodyObservation(LivingEntity body){
            var level=(net.minecraft.server.level.ServerLevel)body.level();var row=new LinkedHashMap<String,Object>();
            row.put("id",body.getStringUUID());row.put("type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
            row.put("world",level.dimension().location().toString());row.put("position",List.of(body.getX(),body.getY(),body.getZ()));
            row.put("chunk",List.of(body.chunkPosition().x,body.chunkPosition().z));row.put("body_ticks",body.tickCount);
            row.put("entity_ticking",level.isPositionEntityTicking(body.blockPosition()));
            // Component diagnostics distinguish the two original ticking
            // predicates. Read existing holders/futures only; never request,
            // promote, schedule, or force a chunk for an observed body.
            var chunkMap=level.getChunkSource().chunkMap;
            row.put("entity_visibility_ticking",level.isNaturalSpawningAllowed(body.blockPosition()));
            row.put("distance_manager_entity_ticking",chunkMap.getDistanceManager().inEntityTickingRange(body.chunkPosition().toLong()));
            var holder=chunkMap.getVisibleChunkIfPresent(body.chunkPosition().toLong());
            var chunk=new LinkedHashMap<String,Object>();chunk.put("present",holder!=null);
            if(holder!=null){
                chunk.put("ticket_level",holder.getTicketLevel());
                chunk.put("full_future",observeChunkFuture(holder.getFullChunkFuture()));
                chunk.put("block_ticking_future",observeChunkFuture(holder.getTickingChunkFuture()));
                chunk.put("entity_ticking_future",observeChunkFuture(holder.getEntityTickingChunkFuture()));
            }
            row.put("existing_chunk_holder",chunk);
            row.put("full_chunk_present",level.getChunkSource().getChunkNow(body.chunkPosition().x,body.chunkPosition().z)!=null);
            row.put("tracked_exact_body",level.getEntity(body.getUUID())==body);row.put("alive",body.isAlive());row.put("removed",body.isRemoved());
            row.put("health",body.getHealth());row.put("absorption",body.getAbsorptionAmount());
            row.put("hurt_time",body.hurtTime);row.put("invulnerable_time",body.invulnerableTime);
            row.put("native_no_ai",body instanceof Mob mob&&mob.isNoAi());row.put("no_physics",body.noPhysics);
            row.put("distance_squared_to_actor",body.distanceToSqr(p));return row;
        }
        private static String observeChunkFuture(java.util.concurrent.CompletableFuture<? extends net.minecraft.server.level.ChunkResult<?>> future){
            if(!future.isDone())return "pending";
            if(future.isCancelled())return "cancelled";
            if(future.isCompletedExceptionally())return "exceptional";
            var result=future.getNow(null);
            return result==null?"no_result":result.isSuccess()?"success":"unloaded";
        }
        /** Passive original notifications only. Tags identify candidates, not
         * a paid lease. Remember exact bodies so their later removal remains
         * observable even if native cleanup removes their original metadata. */
        boolean broodCandidate(Entity body){
            if(body==null)return false;
            var original=broodCandidates.get(body.getUUID());
            if(original!=null){if(original!=body)broodReplacedCandidateCallbacks++;return original==body;}
            if(!(body instanceof LivingEntity living)||body.getType()!=EntityType.CAVE_SPIDER||body.level()!=p.level())return false;
            var data=existingEntityData(body);
            if(data==null||!data.getBoolean("huntersgates_temporary_summon")
                    ||!p.getStringUUID().equals(data.getString("huntersgates_summoner")))return false;
            if(broodCandidates.size()>=8){broodUnretainedCandidateCallbacks++;return false;}
            broodCandidates.put(body.getUUID(),living);return true;
        }
        void observeBroodEvent(String notification,Object event,LivingEntity body,DamageSource source,Double amount,Boolean canceled){
            if(!broodEventsRegistered||closed||body.level().isClientSide)return;
            try{
                boolean candidate=broodCandidate(body);
                boolean originalTarget=observedBodies.get(body.getUUID())==body;
                boolean ownerSource=source!=null&&(source.getEntity()==p||source.getDirectEntity()==p);
                boolean candidateSource=source!=null&&(broodCandidate(source.getEntity())||broodCandidate(source.getDirectEntity()));
                if(!candidate&&!(originalTarget&&(ownerSource||candidateSource)))return;
                // Brood's delayed controller attributes native hurt to its
                // original owner, not to the cave-spider body. This observes
                // only the existing call path; it never requests a lease,
                // target plan, permission, hit, or additional native input.
                var frames=StackWalker.getInstance().walk(stream->stream.limit(65).toList());
                boolean summonPath=false,cleanupPath=false,fatalDiscardPath=false;var path=new ArrayList<String>();
                for(int i=0;i<Math.min(64,frames.size());i++){
                    var frame=frames.get(i);String owner=frame.getClassName(),method=frame.getMethodName();
                    if(owner.equals(PowerRuntime.class.getName())){
                        summonPath|=method.equals("tickSummons");cleanupPath|=method.equals("cleanup");
                        fatalDiscardPath|=method.equals("defeatedSummon");
                    }
                    if(path.size()<8&&!owner.startsWith(NativeSharedMonarchJourneyGameTests.class.getName())
                            &&(owner.startsWith("com.huntersandgates.")||owner.startsWith("net.minecraft.world.entity.")
                                ||owner.startsWith("net.solocraft.")||owner.startsWith("fr.saruki."))){
                        String frameName=owner+"#"+method+":"+frame.getLineNumber();path.add(frameName.substring(0,Math.min(160,frameName.length())));
                    }
                }
                if(!candidate&&!candidateSource&&!summonPath)return;
                var row=new LinkedHashMap<String,Object>();row.put("notification_sequence",++broodEventCount);
                row.put("notification",notification);row.put("age",age);row.put("native_tick",p.server.getTickCount());
                row.put("world_tick",body.level().getGameTime());row.put("kind",kind.name());row.put("journey_phase",phase);
                row.put("event_identity_hash",System.identityHashCode(event));row.put("subject",bodyObservation(body));
                row.put("subject_is_tag_candidate",candidate);row.put("subject_is_original_encounter_body",originalTarget);
                if(amount!=null)row.put("observed_damage",Double.isFinite(amount)?amount:amount.toString());
                if(canceled!=null)row.put("canceled_at_lowest_listener",canceled);
                row.put("removal_reason",body.getRemovalReason()==null?"":body.getRemovalReason().name());
                if(source!=null){
                    Integer sourceId=broodSources.get(source);
                    if(sourceId==null&&broodSources.size()<64){sourceId=broodSources.size()+1;broodSources.put(source,sourceId);}
                    String type=source.typeHolder().unwrapKey().map(key->key.location().toString()).orElse(source.getMsgId());
                    row.put("source",Map.of("original_identity",sourceId==null?-1:sourceId,
                            "identity_retained",sourceId!=null,"type",type.substring(0,Math.min(160,type.length())),
                            "causing_entity",source.getEntity()==null?"":source.getEntity().getStringUUID(),
                            "direct_entity",source.getDirectEntity()==null?"":source.getDirectEntity().getStringUUID(),
                            "exact_original_actor",ownerSource,"candidate_body_source",candidateSource));
                }
                row.put("summon_controller_in_call_path",summonPath);row.put("runtime_cleanup_in_call_path",cleanupPath);
                row.put("fatal_summon_discard_in_call_path",fatalDiscardPath);row.put("call_path",path);
                row.put("call_path_scan_complete",frames.size()<65);
                byte[] encoded=new com.google.gson.Gson().toJson(row).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(encoded.length>3072){broodOversizeRows++;return;}
                if(firstBroodEvents.size()<16)firstBroodEvents.add(row);
                else{if(recentBroodEvents.size()>=16)recentBroodEvents.removeFirst();recentBroodEvents.addLast(row);}
            }catch(RuntimeException diagnostic){broodEventError=diagnostic.getClass().getName();}
        }
        void removeBroodObservers(){
            if(!broodEventsRegistered)return;broodEventsRegistered=false;
            // Unregister only these four original instance listeners. A
            // diagnostic failure cannot prevent ordinary owned actor cleanup.
            for(var listener:List.of(broodIncoming,broodPost,broodDeath,broodLeave))try{NeoForge.EVENT_BUS.unregister(listener);}
            catch(RuntimeException diagnostic){broodEventError=diagnostic.getClass().getName();}
        }
        void writeBroodEvents(){
            if(!identity.equals("plague")||broodEventsWritten)return;broodEventsWritten=true;
            removeBroodObservers();
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","passive_original_brood_notifications_only");
                row.put("combined_journey_qualified",false);row.put("original_case",caseName);row.put("actor",p.getStringUUID());
                row.put("notifications_are_not_independent_death_counts",true);row.put("tag_candidates_are_not_paid_lease_proof",true);
                row.put("stopped_before_original_fixture_cleanup",true);row.put("candidate_body_ids",broodCandidates.keySet());
                row.put("existing_entity_nbt_readable",EXISTING_ENTITY_DATA!=null);row.put("candidate_body_limit",8);
                row.put("unretained_candidate_callbacks",broodUnretainedCandidateCallbacks);row.put("notification_count",broodEventCount);
                row.put("replaced_candidate_callbacks_rejected",broodReplacedCandidateCallbacks);
                row.put("first_notifications",firstBroodEvents);row.put("recent_notifications",recentBroodEvents);
                row.put("oversize_rows_not_retained",broodOversizeRows);row.put("row_byte_limit",3072);row.put("row_count_limit",32);
                row.put("original_source_identity_limit",64);row.put("observation_error",broodEventError);
                row.put("call_path_scan_limit",64);row.put("call_path_retained_frame_limit",8);
                row.put("limitation","Only emitted native damage/death/leave events are observed; rejected plans or hurts that emit no event remain unobserved. No lease validity is queried.");
                var bytes=(new com.google.gson.Gson().toJson(row)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>131_072)throw new IllegalStateException("Passive Brood notifications exceed their separate byte bound");
                var directory=Path.of("shared-monarch-evidence",identity);Files.createDirectories(directory);
                var path=directory.resolve("brood-events-"+caseName.replace(':','_')+".original.json");Files.write(path,bytes,StandardOpenOption.CREATE_NEW);
                System.out.println("HG_ALPHA2_SHARED_MONARCH_BROOD_EVENTS case="+caseName+" file="+path);
            }catch(java.io.IOException|RuntimeException diagnostic){
                System.err.println("HG_ALPHA2_SHARED_MONARCH_BROOD_EVENTS_UNAVAILABLE case="+caseName+" type="+diagnostic.getClass().getName());
            }
        }
        void writeCombatObservations(){
            if(combatEvidenceWritten||lastCombatObservation==null)return;combatEvidenceWritten=true;
            retainCombatObservation("before_original_fixture_cleanup");
            try{
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","bounded_original_combat_observations_only");
                row.put("combined_journey_qualified",false);row.put("original_case",caseName);row.put("actor",p.getStringUUID());
                row.put("first_samples",List.copyOf(firstCombatObservations));row.put("recent_samples",List.copyOf(recentCombatObservations));
                row.put("sample_count",combatObservationCount);row.put("sample_interval_ticks",20);row.put("observation_error",combatObservationError);
                var paid=new ArrayList<Map<String,Object>>();int index=0;
                for(var receipt:receipts.values()){
                    if(index<8||index>=receipts.size()-8)paid.add(Map.of("cast",receipt.eventId(),"actor",receipt.actorId(),
                            "world",receipt.world().location().toString(),"root",receipt.abilityId(),"world_tick",receipt.tick(),
                            "payment",receipt.paymentKind().name(),"paid",receipt.paidAmount(),"borrowed",receipt.borrowed()));
                    index++;
                }
                row.put("original_paid_receipts_first_and_last_eight",paid);row.put("original_paid_receipt_count",receipts.size());
                row.put("receipt_list_truncated",receipts.size()>16);
                var bytes=(new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>196_608)throw new IllegalStateException("Combat observation exceeds its independent byte bound");
                var directory=Path.of("shared-monarch-evidence",identity);Files.createDirectories(directory);
                var path=directory.resolve("combat-"+caseName.replace(':','_')+".original.json");Files.write(path,bytes,StandardOpenOption.CREATE_NEW);
                System.out.println("HG_ALPHA2_SHARED_MONARCH_COMBAT_OBSERVATIONS case="+caseName+" file="+path);
            }catch(java.io.IOException|RuntimeException diagnostic){
                System.err.println("HG_ALPHA2_SHARED_MONARCH_COMBAT_OBSERVATIONS_UNAVAILABLE case="+caseName+" type="+diagnostic.getClass().getName());
            }
        }
        void writeEvidence(){
            h.assertTrue(returned.size()==5&&paidMana>0&&god!=null,"All five distinct original returns and separate donor God component are mandatory");
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("identity",identity);row.put("status","passed");
            row.put("starting",starting());row.put("actor",p.getStringUUID());row.put("original_paid_casts",receipts.size());row.put("original_paid_mana",paidMana);
            row.put("ordinary_s_admission",ordinarySAdmission);
            row.put("returned_stages",snapshots);row.put("real_donor_god_continuation",true);row.put("native_ticks",age);
            row.put("natural_first_job_qualified",false);row.put("rendered_survival_qualified",false);
            try{Files.writeString(Path.of("shared-monarch-evidence",identity,"journey.original.json"),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n",StandardOpenOption.CREATE_NEW);}
            catch(java.io.IOException failure){throw new AssertionError("Cannot retain original shared Monarch evidence",failure);}
        }
        /** Diagnostic only: retain previously verified native checkpoints without
         * saving new game state, fabricating a return or completing the failed case. */
        void writeFailure(Throwable failure){
            if(failureEvidenceAttempted)return;failureEvidenceAttempted=true;
            try{
                if(snapshots.size()>Kind.values().length)throw new IllegalStateException("Returned checkpoint bound exceeded");
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("status","failed");
                row.put("scope","diagnostic_only_original_return_checkpoints");row.put("combined_journey_qualified",false);
                row.put("identity",identity);row.put("actor",p.getStringUUID());row.put("starting",starting());
                row.put("ordinary_s_admission",ordinarySAdmission);
                row.put("native_ticks",age);row.put("phase",phase);row.put("current_kind",kind.name());
                row.put("god_component_started",god!=null);row.put("completed_return_checkpoints",snapshots.size());
                row.put("returned_stages",List.copyOf(snapshots));
                row.put("original_paid_casts",receipts.size());row.put("original_paid_mana",paidMana);
                row.put("failure_type",failure==null?"unavailable":failure.getClass().getName());
                String message=failure==null?"GameTest failed without an available exception":String.valueOf(failure.getMessage());
                row.put("failure_message",message.substring(0,Math.min(message.length(),2048)));
                var bytes=(new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>65_536)throw new IllegalStateException("Failure observation exceeds its byte bound");
                var directory=Path.of("shared-monarch-evidence",identity);Files.createDirectories(directory);
                var path=directory.resolve("journey.failure.original.json");Files.write(path,bytes,StandardOpenOption.CREATE_NEW);
                System.out.println("HG_ALPHA2_SHARED_MONARCH_FAILURE identity="+identity+" completed_returns="+snapshots.size()+" file="+path);
            }catch(java.io.IOException|RuntimeException diagnostic){
                if(failure!=null&&failure!=diagnostic)failure.addSuppressed(diagnostic);
                System.err.println("HG_ALPHA2_SHARED_MONARCH_FAILURE_EVIDENCE_UNAVAILABLE identity="+identity+" type="+diagnostic.getClass().getName());
            }
        }
        static String hash(Path p)throws java.io.IOException{
            try(var in=Files.newInputStream(p)){var d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];int n;while((n=in.read(b))>=0)d.update(b,0,n);return HexFormat.of().formatHex(d.digest());}
            catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        }
        public void close(){if(closed)return;writeCombatObservations();writeBroodEvents();closed=true;try{if(citadel!=null)citadel.close();if(god!=null)god.close();}finally{f.close();}}
    }
}
