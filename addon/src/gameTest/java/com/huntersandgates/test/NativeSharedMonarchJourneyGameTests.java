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
import com.nexshey.huntersociety.gate.GateEntryManager;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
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
        else if(identity.equals("plague"))component=switch(caseName){
            case "huntersgates:alpha2_shared_paid_hit_rejects_reentrant_unpaid_fatal"->1;
            case "huntersgates:alpha2_shared_paid_hit_rejects_reused_source_unpaid_fatal"->2;
            default->throw new IllegalArgumentException("Unknown original shared Monarch component");
        };
        else throw new IllegalArgumentException("Unknown original shared Monarch component");
        return new BlockPos(36_000+ordinal*256,80,36_000+component*256);
    }
    static final class Journey implements AutoCloseable {
        private static final NativeOreTrial.Trial GALLERY=NativeOreTrial.trials().stream()
                .filter(t->t.rank()==ProceduralDungeonRank.S).findFirst().orElseThrow();
        final GameTestHelper h;final String identity,family,caseName;final BlockPos galleryOrigin;
        final TestHunters f;final ServerPlayer p;final Vec3 home;final boolean positiveComponent;
        final AuthorityLedger initial;final CompoundTag claims;final Map<UUID,LivingEntity> observedBodies=new LinkedHashMap<>();
        final Map<UUID,NativeCastCommits.Receipt> receipts=new LinkedHashMap<>();
        final List<MonarchAuthorityJourney> returned=new ArrayList<>();final List<Map<String,Object>> snapshots=new ArrayList<>();
        final Map<String,Object> ordinarySAdmission=new LinkedHashMap<>();
        final Set<String> historicalResearch;final long startNanos=System.nanoTime();
        Kind kind=Kind.DISCOVERY;DatapackGateEntity gate;NativeSharedMonarchGodContinuation god;
        int age,lastCast=-20,lastAttack=-20,traceAt,phase;long paidMana;boolean admitted,closed,failureEvidenceAttempted;

        Journey(GameTestHelper h,String identity){this(h,identity,true);}
        Journey(GameTestHelper h,String identity,boolean positiveComponent){
            this.h=h;this.identity=identity;this.positiveComponent=positiveComponent;var server=h.getLevel().getServer();
            caseName=h.testInfo.getTestName();galleryOrigin=galleryOrigin(identity,caseName);
            h.assertTrue(positiveComponent==caseName.equals("huntersgates:alpha2_"+identity+"_original_paid_authority_and_god_journey"),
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
            }catch(RuntimeException|Error failure){
                // Construction precedes the result listener. Release only this
                // original disposable actor/scope if its starting checks fail.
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
            if(phase==2){h.assertTrue(god!=null,"A real separate donor God continuation is mandatory");return god.tick();}
            if(!admitted){
                h.assertTrue(p.serverLevel()==p.server.overworld()&&!p.isChangingDimension(),"Every later trial begins after a physical native home return");
                var reason=MonarchAuthorityTrials.begin(p,kind);
                h.assertTrue(MonarchAuthorityTrials.observe(p).filter(o->o.kind().equals(kind.name())).isPresent(),
                        "Production owner must accept the exact earned predecessor: "+kind+"; "+reason);
                admitted=true;if(kind==Kind.DISCOVERY)openGallery();return false;
            }
            var won=PowerPolicyServer.authorityLedger(p.server).monarchJourney(p.getUUID(),identity,kind).orElse(null);
            if(won!=null&&!MonarchAuthorityTrials.ownsReturn(p)){
                verifyReturn(won);returned.add(won);admitted=false;observedBodies.clear();
                if(kind==Kind.DIVINE){phase=2;god=new NativeSharedMonarchGodContinuation(h,p);return false;}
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
            ordinarySAdmission.put("schema",1);ordinarySAdmission.put("scope","original_native_available_points_for_ordinary_s_entry");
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
                            &&snapshot.getInt("gateRank")==6&&snapshot.getInt("hunterRankScore")==6
                            &&!snapshot.getBoolean("nationalLevel")&&snapshot.getBoolean("soloPowerRequirement")
                            &&snapshot.getLong("targetPower")==21_000,
                    "Only the unchanged original ordinary S Gate and native power requirement own this assessment: "+snapshot);
        }
        CompoundTag nonInvestmentNativeState(){
            var copy=f.state().serializeNBT(p.registryAccess()).copy();
            copy.remove("Strength");copy.remove("SkillPoints");return copy;
        }
        Map<String,Object> sAdmissionState(CompoundTag snapshot){
            var state=f.state();return Map.of("points",state.SkillPoints,
                    "stats",Map.of("strength",state.Strength,"vitality",state.Vitality,"intelligence",state.Intelligence,
                            "speed",state.Speed,"perception",state.perception,"durability",state.Durability),
                    "resources",sAdmissionResources(),"power",snapshot.getLong("hunterPower"),
                    "solo_allowed",snapshot.getBoolean("soloAllowed"),"target_power",snapshot.getLong("targetPower"),
                    "gate_rank",snapshot.getInt("gateRank"),"hunter_rank_score",snapshot.getInt("hunterRankScore"),
                    "native_power_requirement",snapshot.getBoolean("soloPowerRequirement"),"national_level",snapshot.getBoolean("nationalLevel"));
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
            result.sort(Comparator.comparingDouble(p::distanceToSqr));return result;
        }
        void combat(MonarchAuthorityTrials.Observation observation){
            var targets=targets(observation);if(targets.isEmpty())return;
            var goals=MonarchAuthorityRules.goals(identity,kind);var prior=MonarchAuthorityTrials.lessonProgress(p);
            h.assertTrue(prior.size()==observation.goals(),"Read-only lesson observations match the production owner");
            var goal=prior.size()<goals.size()?goals.get(prior.size()):null;
            LivingEntity selected=targets.getFirst();
            if(goal!=null&&goal.targetReference()>=0){var id=prior.get(goal.targetReference()).target();
                selected=targets.stream().filter(t->t.getUUID().equals(id)==goal.sameTarget()).findFirst().orElse(selected);}
            face(selected.getEyePosition());
            String manifest=manifestation();
            if(goal==null){
                cast(manifest);if(transformed(manifest))melee(selected);
                if(identity.equals("destruction"))cast(MonarchTechniques.DESTRUCTION_BREATH);
                if(identity.equals("frost"))cast(MonarchTechniques.FROST_DOMAIN);
                if(identity.equals("plague"))cast(MonarchTechniques.PLAGUE_DOMAIN);
                if(identity.equals("creation"))cast(MonarchTechniques.CREATION_CONSTRUCT);
                approach(selected,transformed(manifest)?2.4:5);return;
            }
            if(goal.mechanic()==MonarchAuthorityRules.Mechanic.BEAM&&targets.size()>1){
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
                case DOMAIN,INFECTION,INFECTION_SPREAD,SUMMON_ASSIST->approach(selected,5.2);
                case BEAM->approach(selected,8);
                case TELEPORT,HIT->{}
            }
        }
        String manifestation(){return switch(identity){
            case "destruction"->MonarchTechniques.DESTRUCTION_MANIFESTATION;case "frost"->MonarchTechniques.FROST_MANIFESTATION;
            case "evolution"->MonarchTechniques.EVOLUTION_MANIFESTATION;case "plague"->MonarchTechniques.PLAGUE_MANIFESTATION;
            case "iron_body"->MonarchTechniques.IRON_MANIFESTATION;case "creation"->MonarchTechniques.CREATION_MANIFESTATION;
            case "void"->MonarchTechniques.VOID_MANIFESTATION;default->throw new AssertionError(identity);};}
        boolean transformed(String root){return PowerRuntime.activeTechniques(p,PowerCatalog.Operator.TRANSFORMATION).contains(root);}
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
            if(age-lastAttack<20||!p.canInteractWithEntity(target,0)||!p.hasLineOfSight(target))return;
            face(target.getEyePosition());p.swing(InteractionHand.MAIN_HAND);p.attack(target);lastAttack=age;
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
        void moveToward(Vec3 destination){
            var d=destination.subtract(p.position()).multiply(1,0,1);if(d.lengthSqr()<.04||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return;
            var delta=d.normalize().scale(.24);var next=p.position().add(delta);var box=p.getBoundingBox().move(delta);
            if(!PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,box)||p.serverLevel().containsAnyLiquid(box))return;
            var feet=BlockPos.containing(next).below();if(!p.serverLevel().hasChunkAt(feet)
                    ||!p.serverLevel().getBlockState(feet).isFaceSturdy(p.serverLevel(),feet,net.minecraft.core.Direction.UP))return;
            p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,p.getYRot(),p.getXRot(),p.onGround()));
        }
        void useOriginalExit(MonarchAuthorityTrials.Observation observation){
            var level=p.serverLevel();var instance=DungeonInstanceSavedData.get(level).getInstance(observation.instance()).orElseThrow();
            h.assertTrue(instance.completed(),"Only the genuinely cleared original S instance may supply the native exit");
            var portals=level.getEntitiesOfClass(Portal12Entity.class,p.getBoundingBox().inflate(64),e->e.isAlive()&&!e.isRemoved());
            h.assertTrue(portals.size()<=1,"Only one original native return portal may own this expedition");if(portals.isEmpty())return;
            var exit=portals.getFirst();face(exit.getEyePosition());
            if(p.canInteractWithEntity(exit,0)&&p.hasLineOfSight(exit))exit.mobInteract(p,InteractionHand.MAIN_HAND);else moveToward(exit.position());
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
        public void close(){if(closed)return;closed=true;try{if(god!=null)god.close();}finally{f.close();}}
    }
}
