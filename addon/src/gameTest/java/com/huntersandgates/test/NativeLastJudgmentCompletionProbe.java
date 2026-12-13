package com.huntersandgates.test;

import com.huntersandgates.equipment.NativeOreTrial;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.compat.solocraft.GateOpener;
import java.nio.file.Files;
import java.util.*;
import com.huntersandgates.test.NativeSharedMonarchGodContinuation.Walking;
import static com.huntersandgates.test.NativeSharedMonarchGodContinuation.point;
import static com.huntersandgates.test.NativeSharedMonarchGodContinuation.vector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.util.VesselClaimSavedData;

/** Continues the genuinely defeated and durably returned Last Judge actor.
 * The prior native Job and separately declared C licence are historical
 * fixture inputs, installed before the first encounter. Gate generation,
 * original bodies, damage, native clear and both Authority checkpoints belong
 * to production owners. No HP, mana, AI, membership or award is seeded. */
final class NativeLastJudgmentCompletionProbe implements NativeLastJudgmentGameTests.Continuation {
    private static final NativeOreTrial.Trial GALLERY=NativeOreTrial.trials().stream()
            .filter(t->t.rank()==ProceduralDungeonRank.C).findFirst().orElseThrow();
    private static final String GASTER=RangedLegacyRoutes.Destination.GASTER_DOMINION.canonicalRoot;
    private static final String BONES=RangedLegacyRoutes.Destination.BONE_DOMINION.canonicalRoot;
    private static final String GRAVITY=RangedLegacyRoutes.Destination.SOUL_GRAVITY.canonicalRoot;
    private static final String DOMAIN=RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot;
    private static final String GATE=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot;
    private static final WeakHashMap<net.minecraft.server.MinecraftServer,Integer> SITES=new WeakHashMap<>();
    private final GameTestHelper h;
    private final NativeLastJudgmentFixtures f;
    private final LastJudgmentInheritance parent;
    private final AuthorityLedger originalAuthority;
    private final CompoundTag originalClaims;
    private final RangedPreferences originalChoices;
    private final IdentityHashMap<LivingEntity,UUID> originalBodies=new IdentityHashMap<>();
    private final List<FamilyExecution.PaidDamage> paid=new ArrayList<>();
    private FamilyDamageObservations.Subscription observation;
    private ServerLevel dungeon;
    private DatapackGateEntity gate;
    private DungeonInstanceSavedData.Instance instance;
    private Vec3 anchor;
    private UUID domainSource,gateSource,manifestationSource;
    private RangedGravityController gravitySource;
    private LivingEntity gravityTarget;
    private int gravityNativeTick;
    private int age,step,stepAt,gravityAt=-1,lastCastAt=-20,casts;
    private int failedCastObservations,nextCastObservation;
    private int missingBodyTicks,blockedSightTicks,clockWaitTicks,unknownRootTicks,admissionRefusals;
    private String lastRoot="none";
    private final Deque<Walking.Point> sightPath=new ArrayDeque<>();
    private LivingEntity sightTarget;
    private int lastSightPlan=-20,sightPlans,sightInputs;
    private long gesture,paidMana;
    private boolean closed,completed,fullOutput;

    NativeLastJudgmentCompletionProbe(GameTestHelper helper,NativeLastJudgmentFixtures fixture){
        h=helper;f=fixture;
        h.assertTrue(f.returned()&&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.PARTIAL,
                "The original returned Partial actor starts ordinary dungeon achievements");
        originalAuthority=PowerPolicyServer.authorityLedger(f.player.server);
        parent=originalAuthority.lastJudgmentInheritance(PowerHolder.player(f.player.getUUID())).orElseThrow();
        h.assertTrue(PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).isEmpty(),
                "No prepared achievement, native victory or Complete history enters this continuation");
        originalClaims=VesselClaimSavedData.get(f.player.server.overworld()).save(new CompoundTag(),f.player.server.registryAccess()).copy();
        originalChoices=RangedPreferencesStore.read(f.player).preferences().orElseThrow();
    }

    @Override public boolean tick(){
        if(completed)return true;
        h.assertTrue(!closed&&++age<=10_000&&f.player.isAlive()&&!f.player.isRemoved(),
                "The same Survival actor must finish without a refill or resurrection; "+diagnostic());
        h.assertTrue(!f.player.isCreative()&&!f.player.isSpectator()&&!f.player.isInvulnerable()
                        &&!f.player.noPhysics&&!HunterMana.isFree(f.player),"The native actor remains vulnerable and pays for work");
        h.assertTrue(PowerPolicyServer.authorityHealthy(f.player.server)
                        &&PowerPolicyServer.authorityLedger(f.player.server).lastJudgments().get(parent.attempt())==parent
                        &&PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).orElse(null)==parent
                        &&parent.returnedVictory()&&!PowerPolicyServer.lastJudgmentReturnPending(f.player.server,f.player.getUUID()),
                "The exact original returned Partial history survives every native travel and combat tick");
        // Real dungeon travel retires the prior cast context. Keep checking
        // the exact saved parent while native migration establishes the
        // destination Ready capability; no effect or observer starts before it.
        // The same original 10,000-tick continuation deadline includes waiting.
        if(step==1&&(f.player.serverLevel()!=dungeon||f.player.isChangingDimension()||!f.ready()))return false;
        var stage=RangedLastJudgmentQualification.earnedStage(f.player).orElse(null);
        h.assertTrue(stage==AuthorityLedger.Stage.PARTIAL||stage==AuthorityLedger.Stage.COMPLETE,
                "The exact returned Partial parent remains owned throughout travel and combat");
        if(step==0){enterGallery();next();return false;}
        if(step==1){
            String id=f.player.getPersistentData().getString("slr_dungeon_instance");if(id.isBlank())return false;
            instance=DungeonInstanceSavedData.get(dungeon).getInstance(UUID.fromString(id)).orElseThrow();
            h.assertTrue(instance.dungeonId().equals(GALLERY.dungeon())&&instance.dimension().equals(dungeon.dimension())
                            &&instance.participants().contains(f.player.getUUID())&&instance.rooms().size()==1&&!instance.completed()
                            &&id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))&&DatapackDungeonGateHandler.isGenerated(gate),
                    "Original generation/admission own the authored gallery, participant and active instance");
            anchor=f.player.position().add(0,0,3);
            observation=FamilyDamageObservations.open(f.player,()->!closed&&instance!=null,originalBodies::containsKey,fact->{
                h.assertTrue(paid.size()<256&&fact.current()&&fact.actor()==f.player
                                &&fact.entryManaPaid()>0&&fact.actualHealthAndAbsorptionLost()>0,
                        "Bounded original paid positive native hit observer");paid.add(fact);
                // Retain the actual bounded positive sequence if native clear
                // precedes the portfolio. These facts observe the original
                // callback; no planner, attack, recovery or writer is invoked.
                System.out.println("HG_LAST_JUDGMENT_COMPLETE_HIT "+new com.google.gson.Gson().toJson(Map.ofEntries(
                        Map.entry("owner",f.player.getStringUUID()),Map.entry("phase",step),Map.entry("age",age),
                        Map.entry("event",fact.event().toString()),Map.entry("cast",fact.nativeInvocation().toString()),
                        Map.entry("root",fact.abilityId()),Map.entry("target",fact.originalTarget().getStringUUID()),
                        Map.entry("damage",fact.actualHealthAndAbsorptionLost()),Map.entry("health_after",fact.originalTarget().getHealth()),
                        Map.entry("mana_paid",fact.entryManaPaid()),Map.entry("manifestation",fact.manifestation().isPresent()))));
            }).orElseThrow();next();return false;
        }
        h.assertTrue(f.player.serverLevel()==dungeon&&DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).orElse(null)==instance,
                "The original native instance remains the encounter owner");
        var targets=originalTargets();var record=PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).orElse(null);
        if(record!=null&&record.completed())return verifyComplete(record);
        h.assertTrue(stage==AuthorityLedger.Stage.PARTIAL,"Achievements cannot skip native victory and saved completion");
        if(targets.isEmpty()){
            missingBodyTicks++;
            // Production waits at least one native tick after the exact death.
            // Its pending original witness is deliberately private to that owner.
            h.assertTrue(!instance.completed()||record!=null&&record.portfolioReady(),
                    "Native clear cannot substitute for the original paid portfolio; "+diagnostic());return false;
        }
        var target=step==3&&gravityTarget!=null&&targets.stream().anyMatch(body->body==gravityTarget)
                ?gravityTarget:chooseTarget(targets);face(target);
        if(!PowerCombat.hasLoadedLineOfSight(f.player,target)){
            blockedSightTicks++;
            h.assertTrue(age-stepAt<=3_000,"Blocked sight cannot extend the original mechanic bound; "+diagnostic());
            seekSight(target);return false;
        }
        sightPath.clear();sightTarget=null;
        if(step!=3&&f.player.position().distanceToSqr(anchor)>1&&age-stepAt<24){
            moveToward(anchor,target);
            if(!PowerCombat.hasLoadedLineOfSight(f.player,target))return false;
        }
        focus(target);
        // Gate coordination needs two different original hostiles. Perform it
        // before the one-target territorial follow-up: the original native
        // replay exhausted both ordinary guards during territorial practice,
        // leaving only the boss when the pilot first requested a Gate. The
        // production portfolio has no mechanic-order requirement; retain the
        // same three bodies, paid inputs, output and original time bounds.
        if(step==3){
            if(has(record,JudgmentCompletion.Mechanic.TERRITORIAL_CONTROL)){
                RangedAuthorityController.dismiss(f.player,RangedAuthorityRules.Mode.DOMAIN);next();return false;
            }
            var domain=RangedAuthorityController.observe(f.player,RangedAuthorityRules.Mode.DOMAIN).orElse(null);
            if(domain==null){domainSource=null;cast(DOMAIN);return false;}
            if(domainSource==null)domainSource=domain.source();
            h.assertTrue(domain.source().equals(domainSource)&&domain.active(),"One original paid anchored Domain assists the work");
            if(domain.upkeepPayments()<1)return false;
            h.assertTrue(domain.upkeepMana()>0,"The Domain actually pays native continuation before assisting gravity");
            territorialFollowUp(target);
        }else if(step==2){
            if(has(record,JudgmentCompletion.Mechanic.GATE_COORDINATION)){
                RangedAuthorityController.dismiss(f.player,RangedAuthorityRules.Mode.GATE);next();return false;
            }
            var source=RangedAuthorityController.observe(f.player,RangedAuthorityRules.Mode.GATE).orElse(null);
            if(source==null){
                gateSource=null;
                // Earlier native casts retain their actual root clocks
                // across travel. A Gate lasts only 200 ticks and its
                // children share those original clocks. Wait for both learned
                // canonical roots before paying for this finite deployment;
                // repeated Bone-only Gates can kill its required opponents.
                if(net.solocraft.api.AbilityCooldowns.remainingTicks(f.player,"huntersgates",GASTER)>0
                        ||net.solocraft.api.AbilityCooldowns.remainingTicks(f.player,"huntersgates",BONES)>0){clockWaitTicks++;return false;}
                cast(GATE);return false;
            }
            if(gateSource==null)gateSource=source.source();
            h.assertTrue(source.source().equals(gateSource)&&source.paidWaves()<=10,
                    "One finite original Gate owns each bounded attempt and its actual native children");
            var last=paid.stream().filter(p->source.nativeWaveInvocations().contains(p.nativeInvocation())).reduce((a,b)->b).orElse(null);
            if(last!=null)targets.stream().filter(t->t!=last.originalTarget()).findFirst().ifPresent(this::focus);
        }else if(step==4){
            if(has(record,JudgmentCompletion.Mechanic.SUSTAINED_MANIFESTATION)){
                h.assertTrue(record.portfolioReady(),"The third mechanic retains three distinct original dungeon bodies");
                RangedManifestationController.dismiss(f.player);chooseOutput(1);fullOutput=true;next();return false;
            }
            var source=RangedManifestationController.observe(f.player).orElse(null);
            if(source==null){manifestationSource=null;cast(RangedManifestationRules.ROOT);return false;}
            if(manifestationSource==null)manifestationSource=source.source();
            h.assertTrue(source.source().equals(manifestationSource)
                            &&RangedManifestationController.observedIntensity(f.player).orElse(null)==RangedManifestationRules.Intensity.MEDIUM,
                    "Genuine Partial admits Medium; one actual source must support both techniques");
            if(source.continuingPayments()<1)return false;
            h.assertTrue(source.continuingMana()>0,"Medium actually pays its own continuing native cost");
            var last=paid.stream().filter(p->p.manifestation().filter(b->b.source().equals(manifestationSource)).isPresent()).reduce((a,b)->b).orElse(null);
            cast(last!=null&&RangedLegacyRoutes.route(last.abilityId()).filter(r->r.destination()==RangedLegacyRoutes.Destination.GASTER_DOMINION).isPresent()?BONES:GASTER);
        }else if(step==5){
            h.assertTrue(fullOutput&&record!=null&&record.portfolioReady(),"Original achievements precede the qualifying boss clear");
            cast((casts&1)==0?GASTER:BONES);
        }
        h.assertTrue(age-stepAt<=3_000,"A mechanic must finish within its bounded original combat attempt; "+diagnostic());return false;
    }

    private void enterGallery(){
        h.assertTrue(NativeOreTrial.definitionMatches(GALLERY),"Exact shipped gallery with two ordinary guards and terminal boss");
        dungeon=f.player.server.getLevel(ResourceKey.create(Registries.DIMENSION,GALLERY.dimension()));
        h.assertTrue(dungeon!=null,"Configured profile exposes the original shipped gallery dimension");chooseOutput(.02);
        var home=f.player.serverLevel();var site=BlockPos.containing(f.player.position()).offset(1,0,1);var box=new AABB(site).inflate(3);
        h.assertTrue(home.getEntitiesOfClass(DatapackGateEntity.class,box).isEmpty(),"Bounded entry site contains no previous gate");
        h.assertTrue(GateOpener.openAt(home,site,0,GALLERY.dungeon(),DungeonRank.C),"Original public opener creates the native C-rank gallery gate");
        var opened=home.getEntitiesOfClass(DatapackGateEntity.class,box);
        h.assertTrue(opened.size()==1,"Exactly one original native gate opened");gate=opened.getFirst();
        int ordinal=SITES.getOrDefault(f.player.server,0);h.assertTrue(ordinal<4,"Four disjoint native gallery sites at most");SITES.put(f.player.server,ordinal+1);
        // Declared pre-generation site only. Native owners create the plan,
        // structure, instance, participants, markers, original mobs and exit.
        gate.getPersistentData().putDouble("tpx",34_000+ordinal*256);gate.getPersistentData().putDouble("tpy",80);gate.getPersistentData().putDouble("tpz",34_000);
        gate.mobInteract(f.player,InteractionHand.MAIN_HAND);
        var snapshot=GateEntryManager.buildSnapshot(f.player,gate,"");
        System.out.println("HG_LAST_JUDGMENT_COMPLETE_ENTRY "+new com.google.gson.Gson().toJson(Map.of(
                "scope","original_native_gate_snapshot_after_actual_returned_partial_with_declared_historical_C_license",
                "declared_start",f.startingRecord(),"snapshot",snapshot.toString())));
        h.assertTrue(snapshot.getBoolean("soloAllowed")||snapshot.getBoolean("soloPermitAffordable"),
                "Actual prior ownership and existing resources must satisfy original gate entry: rank="+snapshot.getString("hunterRank")
                        +", level="+snapshot.getInt("hunterLevel")+", state="+snapshot.getString("soloState")
                        +", reason="+snapshot.getString("soloReason")+", gold="+snapshot.getLong("playerGold"));
        long wallet=PlayerGuildFunds.balance(f.player);
        h.assertTrue(f.start==NativeLastJudgmentFixtures.Start.ENDGAME_C_LICENSE_COMPONENT
                        &&snapshot.getInt("hunterRankScore")==3&&snapshot.getBoolean("soloAllowed")&&wallet==0,
                "The explicitly supplied historical C licence and surviving original level qualify through normal free solo entry");
        GateEntryManager.handleAction(f.player,gate.getStringUUID(),snapshot.getBoolean("soloAllowed")?"solo":"solo_permit");
        h.assertTrue(f.player.getPersistentData().hasUUID("hs_active_gate")&&gate.getUUID().equals(f.player.getPersistentData().getUUID("hs_active_gate")),
                "Original Society entry authorizes the exact Hunter; no participant is installed by this helper");
        h.assertTrue(PlayerGuildFunds.balance(f.player)==wallet&&!f.player.getPersistentData().getBoolean("hs_active_gate_permit_refund_pending"),
                "Genuine licence-based admission creates no paid permit or synthetic credit balance");
    }
    private List<LivingEntity> originalTargets(){
        h.assertTrue(instance.rooms().size()==1&&instance.encounters().size()<=4,"Bounded authored encounter inventory");
        var targets=new ArrayList<LivingEntity>();
        for(var encounter:instance.encounters()){
            h.assertTrue(encounter.trackedMobs().size()<=3,"No unbounded native encounter scan");
            for(var id:encounter.trackedMobs()){
                var body=dungeon.getEntity(id);if(!(body instanceof LivingEntity living)||!living.isAlive()||living.isRemoved())continue;
                h.assertTrue(living instanceof Mob mob&&!mob.isNoAi()&&!living.noPhysics&&!living.isInvulnerable()
                                &&living.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                                &&instance.id().toString().equals(living.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                                &&encounter.key().equals(living.getPersistentData().getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)),
                        "Only actual registered gallery enemies retain their original AI, physics and vulnerability");
                originalBodies.putIfAbsent(living,id);h.assertTrue(originalBodies.size()<=3,"Exactly three authored original bodies, never replacements");targets.add(living);
            }
        }
        targets.sort(Comparator.comparingDouble(f.player::distanceToSqr));return List.copyOf(targets);
    }
    private LivingEntity chooseTarget(List<LivingEntity> targets){
        // 16686467958 spent both Medium hits on the two opponents already
        // used for Gate coordination. The last achievement needs a third body.
        if(step==4){
            var progress=PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).orElse(null);
            if(progress!=null&&progress.achievements().size()==2){
                var seen=new HashSet<UUID>();
                progress.achievements().values().forEach(a->a.hits().forEach(hit->seen.add(hit.target())));
                if(seen.size()<3)for(var body:targets)if(!seen.contains(body.getUUID()))return body;
            }
        }
        var current=RangedCombatRuntime.current(f.player).flatMap(RangedCombatRuntime::focus).orElse(null);
        if(current!=null)for(var target:targets)if(target.getUUID().equals(current))return target;return targets.getFirst();
    }
    private void face(LivingEntity target){
        var direction=target.getEyePosition().subtract(f.player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(direction.y,Math.sqrt(direction.x*direction.x+direction.z*direction.z)));
        f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,f.player.onGround()));
    }
    private void focus(LivingEntity target){
        face(target);var runtime=RangedCombatRuntime.current(f.player).orElseThrow();
        if(runtime.focus().filter(target.getUUID()::equals).isPresent())return;
        if(runtime.focus().isPresent())RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.FOCUS,MonarchInputArbiter.Kind.PRESS,++gesture));
        RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.FOCUS,MonarchInputArbiter.Kind.PRESS,++gesture));
    }
    // Test movement only. The real loaded ray is checked on the next tick
    // before requesting focus or any paid ability. No guessed shot can count.
    private void seekSight(LivingEntity target){
        var player=f.player;
        if(!PowerCombat.hasLoadedBlockSupport(dungeon,player))return;
        var start=point(player.position());
        var body=NativeSharedMonarchGodContinuation.box(player.getBoundingBox().move(player.position().scale(-1)));
        var room=NativeSharedMonarchGodContinuation.bounds(instance.rooms().getFirst().bounds());
        var terrain=NativeSharedMonarchGodContinuation.walkingTerrain(dungeon,player);
        double rise=Math.min(.6,Math.max(0,player.maxUpStep()));
        if(target!=sightTarget){sightPath.clear();sightTarget=target;}
        if(age-lastSightPlan>=16){
            lastSightPlan=age;sightPlans++;sightPath.clear();
            var end=target.getEyePosition();
            var plan=Walking.sightPath(start,point(end),body,rise,terrain,room::contains,
                    at->PowerCombat.blockedEnd(dungeon,player,vector(at).add(0,player.getEyeHeight(),0),end)
                            .distanceToSqr(end)<1.0e-8);
            sightPath.addAll(plan.points());
            if(sightPlans<=8||sightPlans%32==0)
                System.out.println("HG_JUDGMENT_SIGHT age="+age+" from="+start+" eye="+end+" target="+target.getUUID()
                        +" cells="+plan.visited()+" complete="+plan.complete()+" route="+sightPath.size());
        }
        while(!sightPath.isEmpty()&&vector(sightPath.getFirst()).distanceToSqr(player.position())<1e-8)sightPath.removeFirst();
        if(sightPath.isEmpty())return;
        var next=Walking.advance(start,sightPath.getFirst(),.24,body,rise,terrain,room::contains);
        if(next==null){sightPath.clear();return;}
        var before=player.position();var mana=HunterMana.current(player);var health=player.getHealth();
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x(),next.y(),next.z(),
                player.getYRot(),player.getXRot(),player.onGround()));
        sightInputs++;
        h.assertTrue(Math.hypot(player.getX()-before.x,player.getZ()-before.z)<=.240001
                        &&Math.abs(player.getY()-before.y)<=rise+1e-6&&PowerCombat.hasLoadedBlockSupport(dungeon,player)
                        &&mana==HunterMana.current(player)&&health==player.getHealth(),
                "Sight movement preserves native footing, step, health and mana");
        if(player.position().distanceToSqr(before)<1e-10)sightPath.clear();
    }
    private void moveToward(Vec3 destination,LivingEntity target){
        var offset=destination.subtract(f.player.position()).multiply(1,0,1);
        if(offset.lengthSqr()<.04||!PowerCombat.hasLoadedBlockSupport(dungeon,f.player))return;
        var delta=offset.normalize().scale(.24);var next=f.player.position().add(delta);
        if(!dungeon.noCollision(f.player,f.player.getBoundingBox().move(delta)))return;
        face(target);f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,f.player.getYRot(),f.player.getXRot(),true));
    }

    private void territorialFollowUp(LivingEntity target){
        separateForWell(target);
        if(gravityAt<0||age-gravityAt>90){
            // One focused WELL offsets its center only beyond two blocks.
            // Make room through ordinary movement before paying; the native
            // charge, resistance, AI and collision still decide actual motion.
            if(target.position().subtract(f.player.position()).horizontalDistanceSqr()<16)return;
            if(cast(GRAVITY)){
                gravityAt=age;gravityNativeTick=f.player.server.getTickCount();
                gravityTarget=target;gravitySource=null;
            }
            return;
        }
        if(target!=gravityTarget||!target.getUUID().equals(originalBodies.get(target)))return;
        if(gravitySource==null){
            var sources=dungeon.getEntitiesOfClass(RangedGravityController.class,f.player.getBoundingBox().inflate(4),
                    source->source.ownedBy(f.player)&&source.sourceAbility().equals(GRAVITY));
            h.assertTrue(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),
                    "The original paid WELL must retain its one actual source before observing control");
            gravitySource=sources.getFirst();
        }
        // The public source observation guides this next input only. The
        // production owner still independently requires its private same-body
        // Domain/motion witness and the later positive paid hit. Charge time
        // alone cannot authorize another damaging practice attempt.
        boolean moved=gravitySource.observations().stream().anyMatch(control->control.id().equals(target.getUUID())
                &&control.actualDirectionalMotionObserved());
        int elapsed=f.player.server.getTickCount()-gravityNativeTick;
        if(moved&&age-gravityAt>=6&&elapsed>=6&&elapsed<=JudgmentCompletion.CONTROL_FOLLOWUP_TICKS)cast(GASTER);
    }

    private void separateForWell(LivingEntity target){
        var current=f.player.position();var away=current.subtract(target.position()).multiply(1,0,1);
        if(away.lengthSqr()>=16||!PowerCombat.hasLoadedBlockSupport(dungeon,f.player))return;
        if(away.lengthSqr()<1.0e-4)away=f.player.getLookAngle().multiply(-1,0,-1);
        double angle=Math.atan2(away.z,away.x);
        for(double offset:new double[]{0,Math.PI/4,-Math.PI/4,Math.PI/2,-Math.PI/2}){
            var delta=new Vec3(Math.cos(angle+offset)*.24,0,Math.sin(angle+offset)*.24);var next=current.add(delta);
            var floor=BlockPos.containing(next).below();
            if(dungeon.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4)==null
                    ||!dungeon.getBlockState(floor).isCollisionShapeFullBlock(dungeon,floor)
                    ||!PowerCombat.isLoadedAndUnobstructed(dungeon,f.player,f.player.getBoundingBox().expandTowards(delta)))continue;
            face(target);f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,
                    f.player.getYRot(),f.player.getXRot(),true));return;
        }
    }

    private boolean cast(String root){
        if(age-lastCastAt<8)return false;
        lastRoot=root;
        int beforeClock=net.solocraft.api.AbilityCooldowns.remainingTicks(f.player,"huntersgates",root);
        if(beforeClock>0){clockWaitTicks++;return false;}
        var ability=PowerCatalog.get().abilities().get(root);if(ability==null||!HunterSkills.hasLearned(f.player,ability.name())){unknownRootTicks++;return false;}
        var receipts=new ArrayList<NativeCastCommits.Receipt>();double before=HunterMana.current(f.player);
        var watch=NativeCastCommits.observe(f.player,1,()->!closed,receipts::add).orElseThrow();
        boolean observe=step>=2&&step<=5&&failedCastObservations<8&&age>=nextCastObservation;
        TestHunters.NativeCastFeedback feedback=null;
        if(observe)nextCastObservation=age+200;
        try{
            if(observe)feedback=f.observeOriginalCastFeedback(()->HunterAbilityRegistry.cast(f.player,ability.name()));
            else HunterAbilityRegistry.cast(f.player,ability.name());
        }finally{watch.close();}lastCastAt=age;
        if(feedback!=null){
            double after=HunterMana.current(f.player);
            if(receipts.isEmpty()||!(after<before))observeFailedCast(root,before,after,beforeClock,receipts.size(),feedback);
        }
        if(receipts.isEmpty()){
            admissionRefusals++;
            h.assertTrue(before==HunterMana.current(f.player),"Native admission refusal cannot silently debit or supply a source");
            return false; // Only ordinary native regeneration/cooldowns continue. Never refill or replay.
        }
        h.assertTrue(receipts.size()==1&&receipts.getFirst().ability()==ability
                        &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                        &&receipts.getFirst().paidAmount()>0&&before-HunterMana.current(f.player)==receipts.getFirst().paidAmount(),
                "Successful original input spends one exact native payment on the learned root: "+root);
        casts++;paidMana+=receipts.getFirst().paidAmount();return true;
    }
    /** Read only the feedback from the one input above. Native recognition is
     * not a payment receipt; this observation never supplies another input. */
    private void observeFailedCast(String root,double before,double after,int beforeClock,int receipts,TestHunters.NativeCastFeedback feedback){
        failedCastObservations++;
        var messages=feedback.messages().stream().limit(4).map(text->text.length()>256?text.substring(0,256):text).toList();
        var row=new LinkedHashMap<String,Object>();row.put("scope","single_original_phase"+step+"_input_no_added_retry");
        row.put("owner",f.player.getStringUUID());row.put("root",root);row.put("phase",step);row.put("ticks",age);
        row.put("native_tick",f.player.server.getTickCount());row.put("successful_casts",casts);row.put("receipts",receipts);
        row.put("position",f.player.position().toString());row.put("look",f.player.getLookAngle().toString());
        row.put("mana_before",before);row.put("mana_after",after);row.put("clock_before",beforeClock);
        // The native getter expires a marker; observe its saved deadline without it.
        var clock=TestHunters.observeNativeAbilityClock(f.player,root);
        row.put("clock_after",clock.remainingTicks());row.put("clock_deadline_key",clock.deadlineKey());
        row.put("clock_deadline_after",clock.deadline());row.put("native_game_time",clock.gameTime());
        row.put("native_returned",feedback.nativeReturned());row.put("original_native_feedback",messages);
        row.put("feedback_truncated",feedback.truncated()||feedback.messages().size()>4||feedback.messages().stream().anyMatch(text->text.length()>256));
        row.put("bounded_outbound_before",feedback.beforePackets());row.put("bounded_outbound_after",feedback.afterPackets());
        row.put("observation",failedCastObservations);row.put("limits",Map.of("rows",8,"spacing_ticks",200,"messages_per_row",4,"message_chars",256,"outbound_packets",128));
        System.out.println("HG_LAST_JUDGMENT_COMPLETE_CAST_REFUSAL "+new com.google.gson.Gson().toJson(row));
    }
    private void chooseOutput(double output){
        var old=RangedPreferencesStore.read(f.player).preferences().orElseThrow();
        var selected=new RangedPreferences(old.revision(),
                new RangedPreferences.Gaster(RangedPreferences.Formation.WING,RangedPreferences.Firing.SINGLE,
                        RangedPreferences.BlasterType.STANDARD,1,output,RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW),
                new RangedPreferences.Bones(RangedPreferences.BonePattern.BARRAGE,RangedPreferences.RandomStyle.TACTICAL,
                        RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,1,output),
                new RangedPreferences.Gravity(RangedPreferences.GravityAction.WELL,1,.5,24),old.utility(),old.authority(),
                RangedPreferences.Spending.CONSERVATIVE,old.reserveMana(),old.automaticDodge());
        h.assertTrue(RangedPreferencesStore.update(f.player,old.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                "Only normal character-owned count/output/technique choices change; no price, mana or result is supplied");
    }
    private boolean verifyComplete(JudgmentCompletion record){
        h.assertTrue(instance.completed()&&record.portfolioReady()&&record.completed()&&originalBodies.size()==3
                        &&record.matches(parent)&&record.victory().isPresent()&&record.completion().isPresent()
                        &&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.COMPLETE,
                "Only the actual portfolio, original paid fatal boss clear and exact saved receipts qualify Complete Authority");
        var victory=record.victory().orElseThrow();
        h.assertTrue(victory.fatal().instance().equals(instance.id())&&paid.stream().anyMatch(p->p.event().equals(victory.fatal().event())
                        &&p.originalTarget().getUUID().equals(victory.fatal().target())&&!p.originalTarget().isAlive()
                        &&p.nativeInvocation().equals(victory.fatal().cast())&&p.actualHealthAndAbsorptionLost()==victory.fatal().damage()),
                "Completed instance belongs to the exact observed original-body paid fatal attack, not a copied clear archive");
        var now=PowerPolicyServer.authorityLedger(f.player.server);
        h.assertTrue(now.lastJudgments().get(parent.attempt())==parent&&now.progress().equals(originalAuthority.progress())
                        &&now.fragments().equals(originalAuthority.fragments())&&now.transactions().equals(originalAuthority.transactions())
                        &&originalClaims.equals(VesselClaimSavedData.get(f.player.server.overworld()).save(new CompoundTag(),f.player.server.registryAccess())),
                "Exact returned parent, all legacy fragment data and every native claim survive the achievement upgrade");
        try{
            var root=f.player.server.getWorldPath(LevelResource.ROOT);
            var disk=read(root.resolve("data").resolve(PowerPolicySavedData.NAME+".dat")).getCompound("data");
            h.assertTrue(AuthorityLedgerCodec.write(now).equals(disk.getCompound(AuthorityLedgerCodec.TAG_KEY)),
                    "Exact completed Authority owner is genuinely present in the original native world checkpoint");
            var player=read(root.resolve("playerdata").resolve(f.player.getStringUUID()+".dat"));
            var receipt=player.getCompound("NeoForgeData").getCompound("PlayerPersisted").getCompound("huntersgates:judgment_completion");
            h.assertTrue(receipt.hasUUID("receipt")&&record.completion().orElseThrow().receipt().equals(receipt.getUUID("receipt"))
                            &&record.identity().equals(receipt.getUUID("portfolio"))&&parent.attempt().equals(receipt.getUUID("parent")),
                    "Same original native player save carries the matching completion receipt; no test installed it");
        }catch(java.io.IOException failed){throw new IllegalStateException("Original Complete checkpoints must be readable",failed);}
        System.out.println("HG_LAST_JUDGMENT_COMPLETE_RESULT "+new com.google.gson.Gson().toJson(Map.ofEntries(
                Map.entry("scope","synthetic_prior_job_then_actual_last_judge_return_and_native_dungeon_achievements"),
                Map.entry("owner",f.player.getStringUUID()),Map.entry("parent_attempt",parent.attempt().toString()),
                Map.entry("portfolio",record.identity().toString()),Map.entry("instance",instance.id().toString()),
                Map.entry("dungeon",GALLERY.dungeon().toString()),Map.entry("mechanics",record.achievements().size()),
                Map.entry("original_native_bodies",originalBodies.size()),Map.entry("actual_paid_hits",paid.size()),
                Map.entry("direct_native_casts",casts),Map.entry("direct_native_mana",paidMana),
                Map.entry("fatal_paid_event",victory.fatal().event().toString()),
                Map.entry("completion_receipt",record.completion().orElseThrow().receipt().toString()),
                Map.entry("stage","COMPLETE"),Map.entry("earned_first_job_campaign",false))));
        completed=true;return true;
    }
    private static CompoundTag read(java.nio.file.Path path)throws java.io.IOException{
        if(!Files.isRegularFile(path)||Files.size(path)<=0||Files.size(path)>64L*1024*1024)throw new java.io.IOException("Missing or oversized checkpoint");
        try(var stream=Files.newInputStream(path)){return NbtIo.readCompressed(stream,NbtAccounter.create(64L*1024*1024));}
    }
    private static boolean has(JudgmentCompletion record,JudgmentCompletion.Mechanic kind){return record!=null&&record.achievements().containsKey(kind);}
    private void next(){
        step++;stepAt=age;
        // Per-mechanic observation only. Keep all combat clocks, paid evidence and attempts.
        failedCastObservations=nextCastObservation=0;
        missingBodyTicks=blockedSightTicks=clockWaitTicks=unknownRootTicks=admissionRefusals=0;
        lastRoot="none";
    }
    private String diagnostic(){return "phase="+step+", ticks="+age+", casts="+casts+", positiveHits="+paid.size()
            +", originalBodies="+originalBodies.size()+", mana="+HunterMana.current(f.player)
            +", position="+f.player.position()+", lastRoot="+lastRoot+", missingBodyTicks="+missingBodyTicks
            +", sightPlans="+sightPlans+", sightInputs="+sightInputs+", blockedSightTicks="+blockedSightTicks+", clockWaitTicks="+clockWaitTicks
            +", unknownRootTicks="+unknownRootTicks+", refused="+admissionRefusals+", progress="+RangedCompletionAchievements.status(f.player);}
    /** A following mechanism probe may observe the same earned actor without
     * removing its native gate, restoring preferences or closing its fixture. */
    void finishObservation(){
        if(!completed)throw new IllegalStateException("Actual saved Complete qualification must finish first");
        if(observation!=null){observation.close();observation=null;}
    }
    @Override public void close(){
        if(closed)return;closed=true;if(observation!=null)observation.close();
        for(var mode:RangedAuthorityRules.Mode.values())RangedAuthorityController.dismiss(f.player,mode);
        RangedManifestationController.dismiss(f.player);
        var old=RangedPreferencesStore.read(f.player).preferences().orElse(null);
        if(old!=null)RangedPreferencesStore.update(f.player,old.revision(),new RangedPreferences(old.revision(),originalChoices.gaster(),
                originalChoices.bones(),originalChoices.gravity(),originalChoices.utility(),originalChoices.authority(),
                originalChoices.spending(),originalChoices.reserveMana(),originalChoices.automaticDodge()));
        if(gate!=null)gate.discard();
    }
}
