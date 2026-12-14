package com.huntersandgates.test;

import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.integration.NativeActionCastGate;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.input.MonarchInputArbiter;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.nio.file.Files;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.util.VesselClaimSavedData;

/** Continues the same actually earned Complete actor after its real Verdict
 * mechanism. No later history, opponent capability, HP/MP or skill is seeded.
 * Deliberately unpaid damage belongs only to the explicit negative attempt. */
final class NativeLastJudgmentAscensionProbe implements NativeLastJudgmentGameTests.Continuation {
    private enum Step { ABANDON_ENTER, ABANDON_RETURN, FAULT_ENTER, FAULT_COMBAT, FAULT_RETURN,
        BEYOND_ENTER, BEYOND_COMBAT, BEYOND_RETURN, DIVINE_ENTER, DIVINE_COMBAT, DIVINE_RETURN, DIVINE_BANK }
    private static final String GASTER=RangedLegacyRoutes.Destination.GASTER_DOMINION.canonicalRoot;
    private static final String BONES=RangedLegacyRoutes.Destination.BONE_DOMINION.canonicalRoot;
    private static final String GRAVITY=RangedLegacyRoutes.Destination.SOUL_GRAVITY.canonicalRoot;
    private static final String VERDICT=RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot;
    private final GameTestHelper h;private final NativeLastJudgmentFixtures f;
    private final JudgmentCompletion completion;private final LastJudgmentInheritance inherited;
    private final AuthorityLedger originalAuthority;private final CompoundTag originalClaims;
    private final Map<UUID,Mob> originals=new LinkedHashMap<>();
    private final Map<UUID,RangedAscensionTrials.EnemyPermit> permits=new LinkedHashMap<>();
    private final Map<UUID,NativeCastCommits.Receipt> payments=new LinkedHashMap<>();
    private final Set<UUID> actualDeaths=new HashSet<>();
    private final Consumer<LivingDeathEvent> deaths=this::died;
    private NativeCastCommits.Subscription watch;private ServerLevel watchedWorld;private UUID watchedSession;
    private Step step=Step.ABANDON_ENTER;private int age,stepAt,lastCastAt=-20,watchUntil,lastTrace=-500,room=-1,casts;
    private static final String REWARDS="huntersgates:monarch_stage_xp_v1";
    private CompoundTag priorMarkers;
    private double priorLevel,priorXp,priorPoints;
    private int returnedAt;
    private UUID attempt,abandoned,failed,beyondAttempt,divineAttempt,preSession;
    private Mob target;private JudgmentAscension beyond,divine;private double output=-1,committedMana;
    private RangedAscensionTrials.Observation lastNativeObservation;private int lastNativeObservationAt=-1;
    private Map<String,Object> lastJoinReadiness=Map.of();private UUID joinObservedAttempt;
    private int joinObservedRoom=-1,joinFirstNativeTick;private long joinFirstNanos;
    private long gesture;private boolean closed,done,fault,castFailureObserved,joinFailureObserved;

    NativeLastJudgmentAscensionProbe(GameTestHelper helper,NativeLastJudgmentFixtures fixture,NativeLastJudgmentVerdictProbe verdict){
        h=helper;f=fixture;var server=f.player.server;
        completion=PowerPolicyServer.judgmentCompletion(server,f.player.getUUID()).orElseThrow();
        inherited=PowerPolicyServer.lastJudgmentInheritance(server,f.player.getUUID()).orElseThrow();
        originalAuthority=PowerPolicyServer.authorityLedger(server);
        originalClaims=VesselClaimSavedData.get(server.overworld()).save(new CompoundTag(),server.registryAccess()).copy();
        h.assertTrue(completion.completed()&&completion.matches(inherited)&&completion.victory().isPresent()
                        &&RangedLastJudgmentQualification.earnedStage(f.player).orElse(null)==AuthorityLedger.Stage.COMPLETE
                        &&RangedAscensionQualification.earned(f.player).isEmpty(),
                "Only the same original completed native dungeon achievement actor starts the ordered ascension continuation");
        // The same native exit was moved before the ordinary Ravager probe.
        // Consume its observed return, and retain its time in this original
        // 82,000-tick budget; an Overworld position alone is not exit proof.
        age=verdict.assertOriginalReturn(f,completion);stepAt=age;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,deaths);
    }
    @Override public boolean tick(){
        if(done)return true;
        h.assertTrue(!closed&&++age<=82_000&&f.player.isAlive()&&!f.player.isRemoved(),
                "The same actual actor must survive the ordered paid continuation; "+diagnostic());
        h.assertTrue(PowerPolicyServer.authorityHealthy(f.player.server)
                        &&PowerPolicyServer.judgmentCompletion(f.player.server,f.player.getUUID()).orElse(null)==completion
                        &&PowerPolicyServer.lastJudgmentInheritance(f.player.server,f.player.getUUID()).orElse(null)==inherited,
                "No later trial can replace either original earned parent");
        // Retain one bounded passive snapshot even while original fixture
        // custody waits. A short native RETURN can otherwise retire between
        // the existing periodic traces; this observation never drives inputs.
        var observation=RangedAscensionTrials.observe(f.player).orElse(null);
        if(observation!=null){lastNativeObservation=observation;lastNativeObservationAt=age;observeJoinReadiness(observation);}
        if(!f.ready())return false;watchPayments();trace();
        switch(step){
            case ABANDON_ENTER->{
                preSession=PowerCombat.castSession(f.player);enter(JudgmentAscension.Kind.BEYOND_SOVEREIGN);abandoned=attempt;
                h.assertTrue(RangedAscensionTrials.observe(f.player).orElseThrow().roster().isEmpty(),"Abandonment precedes every original opponent");
                RangedAscensionTrials.leave(f.player,true);next(Step.ABANDON_RETURN);
            }
            case ABANDON_RETURN->{if(returned()){
                var record=record(abandoned);h.assertTrue(record.state()==JudgmentAscension.State.FAILED_RETURNED&&record.rooms().isEmpty()
                                &&PowerCombat.isCurrentSession(f.player,preSession)&&RangedAscensionQualification.earned(f.player).isEmpty(),
                        "Actual pre-arena abandonment is durable, awards nothing and preserves the original native cast context");
                refuseDivine();next(Step.FAULT_ENTER);
            }}
            case FAULT_ENTER->{choose(.15);enter(JudgmentAscension.Kind.BEYOND_SOVEREIGN);failed=attempt;next(Step.FAULT_COMBAT);}
            case FAULT_COMBAT->fault();
            case FAULT_RETURN->{if(returned()){
                var record=record(failed);h.assertTrue(record.state()==JudgmentAscension.State.FAILED_RETURNED&&record.rooms().isEmpty()
                                &&fault&&target!=null&&!target.isAlive()&&actualDeaths.contains(target.getUUID())
                                &&RangedAscensionQualification.earned(f.player).isEmpty(),
                        "Actual unpaid fatal damage cannot consume an earlier paid hit as an ascension room victory");
                target=null;next(Step.BEYOND_ENTER);
            }}
            case BEYOND_ENTER->{choose(1);enter(JudgmentAscension.Kind.BEYOND_SOVEREIGN);beyondAttempt=attempt;next(Step.BEYOND_COMBAT);}
            case BEYOND_COMBAT->{fight();if(!RangedAscensionTrials.active(f.player))next(Step.BEYOND_RETURN);}
            case BEYOND_RETURN->{if(returned()){
                beyond=record(beyondAttempt);verifyVictory(beyond,JudgmentAscension.Kind.BEYOND_SOVEREIGN);
                h.assertTrue(RangedAscensionQualification.earned(f.player).orElse(null)==RangedDevelopmentLimits.TRANSCENDENT,
                        "Only the real returned three-room result yields Transcendent development");
                rejectCopiedDivineReceipt();target=null;next(Step.DIVINE_ENTER);
            }}
            case DIVINE_ENTER->{captureBank();choose(.15);enter(JudgmentAscension.Kind.DIVINE);divineAttempt=attempt;next(Step.DIVINE_COMBAT);}
            case DIVINE_COMBAT->{fight();if(!RangedAscensionTrials.active(f.player))next(Step.DIVINE_RETURN);}
            case DIVINE_RETURN->{if(returned()){
                divine=record(divineAttempt);verifyVictory(divine,JudgmentAscension.Kind.DIVINE);verifyFinal();
                returnedAt=f.player.server.getTickCount();next(Step.DIVINE_BANK);
            }}
            case DIVINE_BANK->{if(verifyBank()){
                done=true;return true;
            }}
            default->throw new AssertionError("Unexpected ordered trial phase");
        }
        return false;
    }
    private net.solocraft.network.SololevelingModVariables.PlayerVariables bank(){
        return f.player.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    private TestHunters second;
    private CompoundTag settledRewards;
    private double settledLevel,settledPoints,settledXp;
    private int joinedTick,bodyTick;
    boolean checkRejoin(){
        var old=f.player;var server=old.server;var list=server.getPlayerList();
        h.assertTrue(done&&!closed&&PowerPolicyServer.authorityHealthy(server)
                &&PowerPolicyServer.judgmentCompletion(server,old.getUUID()).orElse(null)==completion
                &&PowerPolicyServer.lastJudgmentInheritance(server,old.getUUID()).orElse(null)==inherited,
                "Only the original completed chain can reach the reconnect");
        if(second==null){
            var state=bank();
            settledLevel=state.Level;settledPoints=state.SkillPoints;settledXp=state.Xp;
            settledRewards=old.getPersistentData().getCompound("PlayerPersisted").getCompound(REWARDS).copy();
            h.assertTrue(settledRewards.size()==3&&old.isAlive()&&list.getPlayer(old.getUUID())==old
                    &&RangedAscensionQualification.earned(old).orElse(null)==RangedDevelopmentLimits.DIVINE,
                    "Settled original owner immediately before logout");
            f.disconnectNativeBody();
            var connections=server.getConnection().getConnections();
            boolean removed;
            synchronized(connections){removed=connections.stream().noneMatch(c->c.getPacketListener()==old.connection);}
            h.assertTrue(old.isRemoved()&&list.getPlayer(old.getUUID())==null&&removed,
                    "Actual old player and listener removed");
            second=TestHunters.reopenIdentity(h,old.getGameProfile());
            second.observeNativePresences();second.enableNativeConnectionTicking();
            joinedTick=server.getTickCount();bodyTick=second.player.tickCount;
        }
        second.acknowledgeNativeKeepAlives();second.acknowledgeNativeTeleports();
        var p=second.player;
        var state=p.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        int elapsed=server.getTickCount()-joinedTick;
        h.assertTrue(elapsed>=0&&elapsed<=210&&second.ownsNativeConnectionTicking()
                &&p!=old&&p.connection!=old.connection&&list.getPlayer(old.getUUID())==p
                &&p.isAlive()&&!p.isRemoved()&&p.serverLevel()==server.overworld()
                &&p.gameMode.getGameModeForPlayer()==net.minecraft.world.level.GameType.SURVIVAL
                &&p.getGameProfile().equals(old.getGameProfile())&&state.HunterRank==3
                &&state.Level==settledLevel&&state.SkillPoints==settledPoints&&state.Xp==settledXp
                &&settledRewards.equals(p.getPersistentData().getCompound("PlayerPersisted").get(REWARDS)),
                "Actual rejoined owner, three payments and native bank after "+elapsed+" ticks, level="+state.Level
                        +" points="+state.SkillPoints+" xp="+state.Xp+" mode="+p.gameMode.getGameModeForPlayer());
        if(elapsed<205)return false;
        var arena=server.getLevel(RangedJobTrial.DIMENSION);
        h.assertTrue(arena!=null&&arena.players().isEmpty(),"No trial player remains after return");
        for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++){
            var cell=new net.minecraft.world.level.ChunkPos(x,z);
            var holder=arena.getChunkSource().chunkMap.getVisibleChunkIfPresent(cell.toLong());
            h.assertTrue((holder==null||holder.getTicketLevel()>31)
                    &&!arena.isPositionEntityTicking(cell.getMiddleBlockPosition(64)),
                    "No ticking spawn ticket left after the native return grace at "+cell);
        }
        h.assertTrue(p.tickCount-bodyTick>=200&&RangedAscensionQualification.earned(p).orElse(null)==RangedDevelopmentLimits.DIVINE
                &&RangedPlayerSessions.ready(p).filter(session->session.current(p)).isPresent()
                &&NativeStageBankWitness.save(p),"Real rejoined Divine owner remains eligible after two reconciliation cycles");
        System.out.println("HG_DIVINE_REJOIN "+new com.google.gson.Gson().toJson(Map.of(
                "owner",p.getStringUUID(),"attempt",divineAttempt,"elapsed",elapsed,"ticks",p.tickCount-bodyTick,
                "level",state.Level,"xp",state.Xp,"points",state.SkillPoints,"rewards",settledRewards.size(),
                "full_process_restart",false)));
        return true;
    }
    private void captureBank(){
        var state=bank();
        priorLevel=state.Level;priorXp=state.Xp;priorPoints=state.SkillPoints;
        priorMarkers=f.player.getPersistentData().getCompound("PlayerPersisted").getCompound(REWARDS).copy();
        h.assertTrue(priorMarkers.getAllKeys().equals(Set.of("judgment/PARTIAL","judgment/COMPLETE"))
                &&priorMarkers.getCompound("judgment/PARTIAL").getInt("xp")==4928
                &&priorMarkers.getCompound("judgment/COMPLETE").getInt("xp")==13312
                &&state.HunterRank==3,"The historical C licence and only the two original awards precede Divine");
    }
    private boolean verifyBank(){
        var p=f.player;var state=bank();int elapsed=p.server.getTickCount()-returnedAt;
        h.assertTrue(elapsed>=0&&elapsed<=240&&p.serverLevel()==p.server.overworld()
                &&p.server.getPlayerList().getPlayer(p.getUUID())==p&&state.HunterRank==3
                &&RangedAscensionQualification.earned(p).orElse(null)==RangedDevelopmentLimits.DIVINE,
                "Same returned Divine owner, public licence and bounded settlement window");
        // Observe two ordinary 100-tick reconciliation cycles plus level conversion.
        // Never invoke the reward owner, edit XP, reset a clock or grant another input.
        if(elapsed<205)return false;
        var expected=com.huntersandgates.progression.UncappedProgressionRules.advance(
                (int)priorLevel,new java.math.BigDecimal(priorXp+29952),0);
        var markers=p.getPersistentData().getCompound("PlayerPersisted").getCompound(REWARDS).copy();
        var marker=markers.getCompound("judgment/DIVINE");
        markers.remove("judgment/DIVINE");
        h.assertTrue(markers.equals(priorMarkers)&&marker.getInt("schema")==1&&marker.getInt("xp")==29952
                &&marker.hasUUID("owner")&&p.getUUID().equals(marker.getUUID("owner"))
                &&marker.hasUUID("attempt")&&divineAttempt.equals(marker.getUUID("attempt"))
                &&marker.hasUUID("receipt")&&divine.returned().orElseThrow().receipt().equals(marker.getUUID("receipt")),
                "Exactly one Divine award with the original owner, attempt and return, no Beyond payment: "+marker);
        markers.put("judgment/DIVINE",marker);
        h.assertTrue(state.Level==expected.level()&&state.SkillPoints==priorPoints+expected.skillPointsGained()
                &&Math.abs(state.Xp-expected.remainingXp().doubleValue())<1e-7,
                "Native bank must conserve one payment, level costs and points: before="+priorLevel+"/"+priorXp+"/"+priorPoints
                        +" after="+state.Level+"/"+state.Xp+"/"+state.SkillPoints);
        h.assertTrue(NativeStageBankWitness.save(p),"The native PlayerList persists the settled Divine award");
        try{
            var disk=read(p.server.getWorldPath(LevelResource.ROOT).resolve("playerdata").resolve(p.getStringUUID()+".dat"));
            var cap=disk.getCompound("neoforge:attachments").getCompound("sololeveling:player_variables");
            h.assertTrue(disk.hasUUID("UUID")&&disk.getUUID("UUID").equals(p.getUUID())
                    &&cap.getDouble("HunterRank")==3&&cap.getDouble("Level")==state.Level
                    &&cap.contains("Xp",Tag.TAG_DOUBLE)&&cap.getDouble("Xp")==state.Xp
                    &&cap.getDouble("SkillPoints")==state.SkillPoints
                    &&disk.getCompound("NeoForgeData").getCompound("PlayerPersisted").getCompound(REWARDS).equals(markers),
                    "The real settled player file must contain all three original awards and the exact native bank");
        }catch(java.io.IOException failure){throw new IllegalStateException("Unreadable settled native player",failure);}
        System.out.println("HG_LAST_JUDGMENT_DIVINE_BANK "+new com.google.gson.Gson().toJson(Map.of(
                "owner",p.getStringUUID(),"attempt",divineAttempt.toString(),"reward",29952,"elapsed",elapsed,
                "level_before",priorLevel,"level",state.Level,"xp_before",priorXp,"xp",state.Xp,
                "points_before",priorPoints,"points",state.SkillPoints)));
        return true;
    }
    private void next(Step next){step=next;stepAt=age;room=-1;lastTrace=-500;}
    private JudgmentAscension record(UUID id){return Objects.requireNonNull(PowerPolicyServer.authorityLedger(f.player.server).judgmentAscensions().get(id));}
    private boolean returned(){return !RangedAscensionTrials.active(f.player)&&!PowerPolicyServer.judgmentAscensionReturnPending(f.player.server,f.player.getUUID())
            &&f.player.serverLevel()==f.player.server.overworld()&&PowerCombat.hasLoadedBlockSupport(f.player.serverLevel(),f.player);}
    private void enter(JudgmentAscension.Kind kind){
        String reason=RangedAscensionTrials.enter(f.player,kind);var state=RangedAscensionTrials.observe(f.player).orElse(null);
        h.assertTrue(state!=null&&state.kind()==kind&&state.step().equals("BUILD"),"Real ordered admission must reserve its own attempt: "+reason);
        attempt=state.attempt();target=null;room=-1;
    }
    private void watchPayments(){
        var world=f.player.serverLevel();var session=PowerCombat.castSession(f.player);
        if(watch!=null&&watchedWorld==world&&session.equals(watchedSession)&&age<watchUntil)return;
        if(watch!=null)watch.close();watchedWorld=world;watchedSession=session;watchUntil=age+80;
        watch=NativeCastCommits.observe(f.player,120,()->!closed&&f.player.serverLevel()==world&&PowerCombat.isCurrentSession(f.player,session),receipt->{
            h.assertTrue(receipt.actorId().equals(f.player.getUUID())&&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                            &&receipt.paidAmount()>0&&!receipt.borrowed()&&payments.size()<8192,
                    "Every observed campaign cast belongs to the original positive native player debit");
            payments.putIfAbsent(receipt.eventId(),receipt);
        }).orElseThrow();
    }
    private record ActionGateObservation(boolean observed,String status,String reason){}
    /** Read only existing native attachments; the ordinary cast still owns any
     * first attachment initialization and its own unchanged admission decision. */
    private ActionGateObservation observeActionGateBeforeInput(){
        try{
            if(net.neoforged.fml.ModList.get().isLoaded("epicfight")
                    &&!f.player.hasData(yesman.epicfight.registry.entries.EpicFightAttachmentTypes.ENTITY_PATCH))
                return new ActionGateObservation(false,"missing_original_epicfight_attachment","");
            if(net.neoforged.fml.ModList.get().isLoaded("parcool")
                    &&!f.player.hasData(com.alrex.parcool.common.attachment.Attachments.PARKOURABILITY))
                return new ActionGateObservation(false,"missing_original_parcool_attachment","");
            String reason=NativeActionCastGate.reason(f.player);
            return new ActionGateObservation(true,"observed",reason==null?"":reason.substring(0,Math.min(reason.length(),256)));
        }catch(RuntimeException|LinkageError unavailable){
            String type=unavailable.getClass().getSimpleName();
            return new ActionGateObservation(false,"unavailable",type.substring(0,Math.min(type.length(),256)));
        }
    }
    private boolean cast(String id){
        if(age-lastCastAt<8||AbilityCooldowns.remainingTicks(f.player,"huntersgates",id)>0)return false;
        var ability=PowerCatalog.get().abilities().get(id);if(ability==null||!HunterSkills.hasLearned(f.player,ability.name()))return false;
        var prepared=RangedNativeAdmission.prepare(f.player,ability);if(prepared.prepared().isEmpty())return false;
        var plan=prepared.prepared().orElseThrow();int price=plan.nativePrice();plan.close();
        double before=HunterMana.current(f.player);var actual=new ArrayList<NativeCastCommits.Receipt>();
        var clockBefore=TestHunters.observeNativeAbilityClock(f.player,id);
        TestHunters.NativeCastFeedback feedback;ActionGateObservation actionBefore;
        try(var observation=NativeCastCommits.observe(f.player,1,()->!closed,actual::add).orElseThrow()){
            actionBefore=observeActionGateBeforeInput();
            feedback=f.observeOriginalCastFeedback(()->HunterAbilityRegistry.cast(f.player,ability.name()));
        }
        double after=HunterMana.current(f.player);
        boolean paidAsPlanned=actual.size()==1&&actual.getFirst().ability()==ability&&actual.getFirst().paidAmount()==price&&price>0
                        &&actual.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!actual.getFirst().borrowed()
                        &&before-after==price;
        if(!paidAsPlanned)observeCastFailure(id,ability,price,before,after,actual,clockBefore,feedback,actionBefore);
        h.assertTrue(paidAsPlanned,
                "A planned original input must produce its genuine exact receipt and positive bank debit; "+id+", "+diagnostic());
        payments.putIfAbsent(actual.getFirst().eventId(),actual.getFirst());casts++;committedMana+=price;lastCastAt=age;return true;
    }
    /** One failed original input only. Never replay a gate, plan or native input. */
    private void observeCastFailure(String id,PowerCatalog.Ability ability,int price,double before,double after,
            List<NativeCastCommits.Receipt> actual,TestHunters.NativeAbilityClock clockBefore,TestHunters.NativeCastFeedback feedback,
            ActionGateObservation actionBefore){
        if(castFailureObserved)return;castFailureObserved=true;
        try{
            var row=new LinkedHashMap<String,Object>();row.put("scope","single_original_ascension_input_before_unchanged_payment_assertion");
            row.put("owner",f.player.getStringUUID());row.put("root",id);row.put("ability_name",ability.name());row.put("phase",step.name());row.put("age",age);
            row.put("native_tick",f.player.server.getTickCount());row.put("last_successful_cast_age",lastCastAt);row.put("successful_casts",casts);
            row.put("planned_price",price);row.put("mana_before",before);row.put("mana_after",after);row.put("observed_debit",before-after);
            row.put("receipt_count",actual.size());var receipts=new ArrayList<Map<String,Object>>();
            for(var receipt:actual.stream().limit(4).toList()){
                var detail=new LinkedHashMap<String,Object>();detail.put("event",receipt.eventId().toString());detail.put("actor",receipt.actorId().toString());
                detail.put("ability",receipt.abilityId());detail.put("same_ability_object",receipt.ability()==ability);
                detail.put("paid",receipt.paidAmount());detail.put("payment",receipt.paymentKind().name());detail.put("borrowed",receipt.borrowed());
                detail.put("game_time",receipt.tick());detail.put("session",receipt.castSession().toString());detail.put("dimension",receipt.world().location().toString());
                receipts.add(detail);
            }
            row.put("receipts",receipts);row.put("receipts_truncated",actual.size()>4);
            var clockAfter=TestHunters.observeNativeAbilityClock(f.player,id);
            row.put("clock_deadline_key",clockBefore.deadlineKey());row.put("clock_deadline_before",clockBefore.deadline());
            row.put("clock_before",clockBefore.remainingTicks());row.put("clock_deadline_after",clockAfter.deadline());
            row.put("clock_after",clockAfter.remainingTicks());row.put("native_game_time",clockAfter.gameTime());
            var messages=feedback.messages().stream().limit(4).map(text->text.length()>256?text.substring(0,256):text).toList();
            row.put("native_returned",feedback.nativeReturned());row.put("original_native_feedback",messages);
            row.put("native_action_gate_before",Map.of("observed",actionBefore.observed(),"status",actionBefore.status(),"reason",actionBefore.reason()));
            row.put("feedback_truncated",feedback.truncated()||feedback.messages().size()>4||feedback.messages().stream().anyMatch(text->text.length()>256));
            row.put("bounded_outbound_before",feedback.beforePackets());row.put("bounded_outbound_after",feedback.afterPackets());
            row.put("limits",Map.of("rows",1,"receipts",4,"messages",4,"message_chars",256,"outbound_packets",128));
            System.out.println("HG_LAST_JUDGMENT_ASCENSION_CAST_FAILURE "+new com.google.gson.Gson().toJson(row));
        }catch(RuntimeException unavailable){
            System.out.println("HG_LAST_JUDGMENT_ASCENSION_CAST_FAILURE_UNAVAILABLE "+unavailable.getClass().getSimpleName());
        }
    }
    private void fault(){
        var state=RangedAscensionTrials.observe(f.player).orElse(null);
        if(state==null||age-stepAt>2400)observeJoinFailure();
        h.assertTrue(state!=null&&age-stepAt<=2400,"The explicit unpaid-fatal negative must reach its original room; "+diagnostic());
        if(!state.step().equals("COMBAT"))return;
        capture(state);target=target(state);h.assertTrue(target!=null,"The exact original negative roster remains present");
        circle(target);if(!focus(target))return;
        if(RangedKarma.observe(f.player,target).filter(mark->mark.marks()>0).isEmpty()){cast(GASTER);return;}
        h.assertTrue(target.isAlive()&&target.getHealth()<target.getMaxHealth()&&casts>0&&committedMana>0,
                "An original paid positive chip precedes the deliberately separate unpaid fatal negative");
        fault=true;NativeHunterAccess.hurt(f.player,target,10_000);
        h.assertTrue(!target.isAlive()&&actualDeaths.contains(target.getUUID()),
                "The negative uses an actual uncanceled native player fatal hit, never a killed flag or forged death event");
        next(Step.FAULT_RETURN);
    }
    private void fight(){
        var state=RangedAscensionTrials.observe(f.player).orElse(null);if(state==null)return;
        h.assertTrue(age-stepAt<=36_040,"The actual fixed trial retains its original encounter deadline; "+diagnostic());
        if(!state.step().equals("COMBAT"))return;
        var earned=RangedAscensionQualification.earned(f.player).orElse(null);
        h.assertTrue(state.kind()==JudgmentAscension.Kind.DIVINE?earned==RangedDevelopmentLimits.TRANSCENDENT:earned==null,
                "Unreturned current-room progress cannot grant its pending later development");
        capture(state);target=target(state);if(target==null)return;
        boolean judgment=JudgmentAscension.requiredMechanics(state.kind(),state.room()).contains(JudgmentAscension.Mechanic.JUDGMENT)
                &&!state.useful().contains(JudgmentAscension.Mechanic.JUDGMENT);
        boolean evasion=JudgmentAscension.requiresEvasion(state.kind(),state.room())&&!state.evasion();
        choose(judgment?.15:1);
        if(evasion)face(target);else circle(target);
        if(!focus(target))return;
        if(JudgmentAscension.requiresControl(state.kind(),state.room())&&!state.control()){cast(GRAVITY);return;}
        // A free test movement cannot supply the required paid evasion. Wait
        // for the ordinary automatic Shortcut owner and actual ray resolution.
        if(evasion)return;
        if(judgment){
            if(RangedKarma.observe(f.player,target).filter(mark->mark.marks()>0).isEmpty())cast(GASTER);
            else cast(VERDICT);
            return;
        }
        if(!state.useful().contains(JudgmentAscension.Mechanic.GASTER)){cast(GASTER);return;}
        if(JudgmentAscension.requiredMechanics(state.kind(),state.room()).contains(JudgmentAscension.Mechanic.BONES)
                &&!state.useful().contains(JudgmentAscension.Mechanic.BONES)){cast(BONES);return;}
        if(!cast(age%24<12?GASTER:BONES))cast(age%24<12?BONES:GASTER);
    }
    private void capture(RangedAscensionTrials.Observation state){
        if(room!=state.room()){room=state.room();target=null;lastTrace=-500;}
        h.assertTrue(state.roster().size()==state.kind().rosterSize(state.room()),"The current room keeps its exact authored original roster");
        for(var id:state.roster())if(!originals.containsKey(id)){
            var entity=f.player.serverLevel().getEntity(id);h.assertTrue(entity instanceof Mob,"A roster entry is an actual native Mob body");
            var body=(Mob)entity;boolean pressure=state.kind()==JudgmentAscension.Kind.BEYOND_SOVEREIGN&&state.room()==0;
            double health=state.kind()==JudgmentAscension.Kind.DIVINE?1200:state.room()==2?700:160;
            h.assertTrue(body.isAlive()&&!body.isRemoved()&&!body.isNoAi()&&!body.noPhysics&&!body.isInvulnerable()
                            &&body.getMaxHealth()==health&&(pressure?body instanceof Husk:body instanceof RangedLastJudgeBossEntity),
                    "Every supplied trial opponent retains its fixed authored health and genuine vulnerable physical native AI");
            h.assertTrue(f.player.serverLevel().areEntitiesLoaded(body.chunkPosition().toLong())
                            &&f.player.serverLevel().isPositionEntityTicking(body.blockPosition()),
                    "Every original opponent enters combat with native tracking and ticking");
            originals.put(id,body);
            if(!pressure){
                var permit=RangedAscensionTrials.enemyPermit(body).orElseThrow();var fixed=RangedLastJudgeRules.opponent(permit.baseline()).orElseThrow();
                var resource=RangedLastJudgeBoss.observe(permit).orElseThrow();
                h.assertTrue(permit.boss()==body&&permit.challenger()==f.player&&permit.attempt().equals(state.attempt())&&permit.mayAct()
                                &&fixed.health()==health&&resource.remaining()+resource.spent()==fixed.capacity(),
                        "Only the original room creates this exact body capability and finite entity-owned boss reserve");
                permits.put(id,permit);
            }else h.assertTrue(RangedAscensionTrials.enemyPermit(body).isEmpty(),"Ordinary pressure Husks receive no private Judge resource owner");
        }
    }
    private Mob target(RangedAscensionTrials.Observation state){
        if(target!=null&&target.isAlive()&&!target.isRemoved()&&state.roster().contains(target.getUUID()))return target;
        return state.roster().stream().map(originals::get).filter(Objects::nonNull).filter(b->b.isAlive()&&!b.isRemoved())
                .min(Comparator.comparingDouble(f.player::distanceToSqr)).orElse(null);
    }
    private void choose(double fraction){
        if(output==fraction)return;
        var old=RangedPreferencesStore.read(f.player).preferences().orElseThrow();
        var selected=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                RangedPreferences.Firing.SINGLE,RangedPreferences.BlasterType.STANDARD,1,fraction,RangedPreferences.Targeting.FOCUS,
                RangedPreferences.Persistence.FOLLOW),new RangedPreferences.Bones(RangedPreferences.BonePattern.BARRAGE,
                RangedPreferences.RandomStyle.TACTICAL,RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,1,fraction),
                new RangedPreferences.Gravity(RangedPreferences.GravityAction.REPULSION,1,.5,24),old.utility(),
                RangedPreferences.Authority.FINAL_VERDICT,RangedPreferences.Spending.CONSERVATIVE,old.reserveMana(),true);
        h.assertTrue(RangedPreferencesStore.update(f.player,old.revision(),selected).status()==RangedPreferencesStore.Status.SAVED,
                "The original owner changes ordinary manual choices only; no native progression, resource or damage is installed");
        output=fraction;
    }
    private void face(LivingEntity body){
        var toward=body.getEyePosition().subtract(f.player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-toward.x,toward.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(toward.y,Math.sqrt(toward.x*toward.x+toward.z*toward.z)));
        f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,f.player.onGround()));
    }
    private boolean focus(LivingEntity body){
        face(body);var runtime=RangedCombatRuntime.current(f.player).orElseThrow();
        if(runtime.focus().filter(body.getUUID()::equals).isPresent())return true;
        boolean clearing=runtime.focus().isPresent();
        RangedPlayerControls.intent(f.player,new MonarchInputArbiter.Intent(MonarchInputArbiter.Action.FOCUS,MonarchInputArbiter.Kind.PRESS,++gesture));
        return !clearing&&runtime.focus().filter(body.getUUID()::equals).isPresent();
    }
    private void circle(LivingEntity body){
        var current=f.player.position();double angle=Math.atan2(current.z-.5,current.x-.5)+.08;
        moveToward(new Vec3(.5+Math.cos(angle)*12,current.y,.5+Math.sin(angle)*12),body);
    }
    private void moveToward(Vec3 destination,LivingEntity facing){
        face(facing);var current=f.player.position();
        if(!PowerCombat.hasLoadedBlockSupport(f.player.serverLevel(),f.player)||f.player.isChangingDimension())return;
        var wanted=destination.subtract(current).multiply(1,0,1);if(wanted.lengthSqr()<.01)return;
        double angle=Math.atan2(wanted.z,wanted.x);var world=f.player.serverLevel();
        for(double offset:new double[]{0,Math.PI/4,-Math.PI/4,Math.PI/2,-Math.PI/2}){
            var delta=new Vec3(Math.cos(angle+offset)*.25,0,Math.sin(angle+offset)*.25);var next=current.add(delta);
            var box=f.player.getBoundingBox().move(delta);var floor=BlockPos.containing(next).below();
            if(!world.hasChunkAt(floor)||!world.getBlockState(floor).isCollisionShapeFullBlock(world,floor)
                    ||!PowerCombat.isLoadedAndUnobstructed(world,f.player,f.player.getBoundingBox().expandTowards(delta))
                    ||!world.getWorldBorder().isWithinBounds(box))continue;
            f.player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,
                    f.player.getYRot(),f.player.getXRot(),f.player.onGround()));return;
        }
    }
    private void refuseDivine(){
        var ledger=PowerPolicyServer.authorityLedger(f.player.server);var session=PowerCombat.castSession(f.player);
        double mana=HunterMana.current(f.player);float hp=f.player.getHealth();
        String reason=RangedAscensionTrials.enter(f.player,JudgmentAscension.Kind.DIVINE);
        h.assertTrue(!RangedAscensionTrials.active(f.player)&&!RangedAscensionTrials.ownsReturn(f.player)
                        &&PowerPolicyServer.authorityLedger(f.player.server)==ledger&&PowerCombat.isCurrentSession(f.player,session)
                        &&HunterMana.current(f.player)==mana&&f.player.getHealth()==hp&&RangedAscensionQualification.earned(f.player).isEmpty(),
                "A genuinely earned Complete actor still cannot skip the real returned Beyond trial: "+reason);
    }
    private void rejectCopiedDivineReceipt(){
        String key="huntersgates:judgment_ascension_returns";var persisted=f.player.getPersistentData().getCompound("PlayerPersisted");
        var original=persisted.getCompound(key).copy();var changed=original.copy();var copied=new CompoundTag();
        copied.putUUID("attempt",UUID.randomUUID());copied.putUUID("receipt",UUID.randomUUID());changed.put("divine",copied);
        var ledger=PowerPolicyServer.authorityLedger(f.player.server);double mana=HunterMana.current(f.player);float hp=f.player.getHealth();
        try{
            persisted.put(key,changed);
            h.assertTrue(PowerPolicyServer.judgmentAscension(f.player.server,f.player.getUUID(),JudgmentAscension.Kind.DIVINE).isEmpty()
                            &&RangedAscensionQualification.earned(f.player).orElse(null)==RangedDevelopmentLimits.TRANSCENDENT
                            &&PowerPolicyServer.authorityLedger(f.player.server)==ledger&&HunterMana.current(f.player)==mana&&f.player.getHealth()==hp,
                    "A copied higher native-player receipt cannot fabricate an original Divine history or erase the earned Beyond parent");
        }finally{persisted.put(key,original);}
    }
    private NativeCastCommits.Receipt paid(UUID cast,int amount,String ability){
        var receipt=payments.get(cast);
        h.assertTrue(receipt!=null&&receipt.actorId().equals(f.player.getUUID())&&receipt.paidAmount()==amount&&amount>0
                        &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipt.borrowed()
                        &&receipt.abilityId().equals(ability),
                "Every recorded useful or fatal result matches an independently observed original positive native invocation");
        return receipt;
    }
    private void verifyVictory(JudgmentAscension result,JudgmentAscension.Kind kind){
        h.assertTrue(result.kind()==kind&&result.returnedVictory()&&result.rooms().size()==kind.rooms()
                        &&result.matches(completion,kind==JudgmentAscension.Kind.DIVINE?beyond:null)
                        &&result.returned().orElseThrow().actor().equals(f.player.getUUID())&&returned(),
                "Only all real original rooms followed by the matching durable safe native return qualify "+kind
                        +"; result="+result.state()+", completed_rooms="+result.rooms().size()
                        +", last_native_observation_age="+lastNativeObservationAt+", last_native_observation="+lastNativeObservation);
        var defeated=new HashSet<UUID>();var hazards=new HashSet<UUID>();
        for(var victory:result.rooms()){
            h.assertTrue(victory.roster().size()==kind.rosterSize(victory.room())&&victory.useful().keySet().equals(JudgmentAscension.requiredMechanics(kind,victory.room()))
                            &&victory.defeated().size()==victory.roster().size(),"No label, copied roster or omitted useful mechanic can replace an authored room");
            for(var useful:victory.useful().values())paid(useful.cast(),useful.mana(),useful.ability());
            for(var death:victory.defeated()){
                var body=originals.get(death.body());var receipt=paid(death.fatal().cast(),death.fatal().mana(),death.fatal().ability());
                h.assertTrue(body!=null&&!body.isAlive()&&actualDeaths.contains(death.body())&&defeated.add(death.body())
                                &&death.body().equals(death.fatal().target())&&death.fatal().damage()>0
                                &&death.confirmedAt()>death.diedAt()&&death.diedAt()==death.fatal().at()
                                &&receipt.castSession().equals(result.session()),
                        "Every exact original native body really dies from its own same-call paid fatal and later confirmation");
                var permit=permits.get(death.body());
                if(permit!=null){
                    var closed=RangedLastJudgeBoss.observe(permit).orElseThrow();var fixed=RangedLastJudgeRules.opponent(permit.baseline()).orElseThrow();
                    h.assertTrue(!permit.current()&&!permit.mayAct()&&closed.closed()&&closed.sources()==0&&closed.blasterPoints()==0&&closed.bonePoints()==0
                                    &&closed.remaining()+closed.spent()==fixed.capacity(),
                            "Actual original opponent cleanup retires its body capability, paid sources and capacity without a resource refund");
                }
            }
            h.assertTrue(JudgmentAscension.requiresControl(kind,victory.room())==(victory.control()!=null)
                            &&JudgmentAscension.requiresEvasion(kind,victory.room())==(victory.evasion()!=null),
                    "Required useful control and resolved paid evasion are real typed observations, never phase flags");
            if(victory.control()!=null){var control=victory.control();paid(control.cast(),control.mana(),GRAVITY);
                h.assertTrue(control.distance()>0&&control.movedAt()>control.appliedAt()&&victory.roster().contains(control.target()),
                        "Required Gravity produced actual resisted motion of an original current room body");}
            if(victory.evasion()!=null){var evade=victory.evasion();
                paid(evade.movementCast(),evade.movementMana(),RangedLegacyRoutes.Destination.AUTOMATIC_EVASION.canonicalRoot);
                h.assertTrue(evade.distance()>0&&evade.attackMana()>0&&evade.verifiedAt()>evade.attackedAt()
                                &&evade.attackedAt()>=evade.movedAt()&&hazards.add(evade.hazard())&&victory.roster().contains(evade.attacker()),
                        "Original paid Shortcut avoids a separately paid original ray at its real resolution and later no-loss verification");
            }
        }
    }
    private void verifyFinal(){
        var ledger=PowerPolicyServer.authorityLedger(f.player.server);
        h.assertTrue(RangedAscensionQualification.earned(f.player).orElse(null)==RangedDevelopmentLimits.DIVINE
                        &&ledger.judgmentAscensions().get(beyondAttempt)==beyond&&ledger.judgmentAscensions().get(divineAttempt)==divine
                        &&divine.beyondAttempt().orElseThrow().equals(beyond.attempt())
                        &&divine.beyondReturn().orElseThrow().equals(beyond.returned().orElseThrow().receipt())
                        &&ledger.fragments().equals(originalAuthority.fragments())&&ledger.transactions().equals(originalAuthority.transactions())
                        &&ledger.progress().equals(originalAuthority.progress())&&ledger.attempts().equals(originalAuthority.attempts())
                        &&originalClaims.equals(VesselClaimSavedData.get(f.player.server.overworld()).save(new CompoundTag(),f.player.server.registryAccess())),
                "Only the matching returned descendant grants Divine, preserving every original legacy fragment and native unique claim");
        var ids=Set.of(abandoned,failed,beyondAttempt,divineAttempt);var receipts=new HashSet<UUID>();
        h.assertTrue(ledger.judgmentAscensions().size()==originalAuthority.judgmentAscensions().size()+4,"Only the four declared actual attempts were created");
        for(var id:ids){var result=record(id);h.assertTrue(result.returned().isPresent()&&receipts.add(result.returned().orElseThrow().receipt()),
                "Every actual abandonment, failure and victory has its own one-use durable native return");}
        try{
            var root=f.player.server.getWorldPath(LevelResource.ROOT);
            var disk=read(root.resolve("data").resolve(PowerPolicySavedData.NAME+".dat")).getCompound("data");
            h.assertTrue(AuthorityLedgerCodec.write(ledger).equals(disk.getCompound(AuthorityLedgerCodec.TAG_KEY)),
                    "The actual original native world checkpoint contains the exact complete ordered history");
            var player=read(root.resolve("playerdata").resolve(f.player.getStringUUID()+".dat"));
            var nativeReturns=player.getCompound("NeoForgeData").getCompound("PlayerPersisted").getCompound("huntersgates:judgment_ascension_returns");
            h.assertTrue(nativeReturns.getInt("schema")==1&&nativeReturns.hasUUID("owner")&&nativeReturns.getUUID("owner").equals(f.player.getUUID()),
                    "The independently saved original native-player return owner remains exact");
            for(var entry:Map.of("beyond",beyond,"divine",divine).entrySet()){
                var saved=nativeReturns.getCompound(entry.getKey());var result=entry.getValue();
                h.assertTrue(saved.hasUUID("attempt")&&saved.getUUID("attempt").equals(result.attempt())&&saved.hasUUID("receipt")
                                &&saved.getUUID("receipt").equals(result.returned().orElseThrow().receipt()),
                        "Both real original native return receipts survive independently without replacing the earlier parent");
            }
        }catch(java.io.IOException failure){throw new IllegalStateException("Actual native ordered world/player checkpoints must be readable",failure);}
        System.out.println("HG_LAST_JUDGMENT_ASCENSION_RESULT "+new com.google.gson.Gson().toJson(Map.ofEntries(
                Map.entry("scope","supplied_historical_first_job_then_actual_last_judge_partial_native_complete_verdict_beyond_divine"),
                Map.entry("earned_first_job_campaign",false),Map.entry("declared_start",f.startingRecord()),Map.entry("owner",f.player.getStringUUID()),
                Map.entry("last_judgment_attempt",inherited.attempt().toString()),Map.entry("completion",completion.identity().toString()),
                Map.entry("abandoned_attempt",abandoned.toString()),Map.entry("unpaid_fatal_failed_attempt",failed.toString()),
                Map.entry("beyond_attempt",beyondAttempt.toString()),Map.entry("divine_attempt",divineAttempt.toString()),
                Map.entry("original_rooms",4),Map.entry("original_paid_defeats",13),Map.entry("observed_player_receipts",payments.size()),
                Map.entry("observed_native_mana",payments.values().stream().mapToLong(NativeCastCommits.Receipt::paidAmount).sum()),
                Map.entry("actual_native_development","DIVINE"),Map.entry("matching_independent_native_checkpoints",true))));
    }
    private static CompoundTag read(java.nio.file.Path path)throws java.io.IOException{
        if(!Files.isRegularFile(path)||Files.size(path)<=0||Files.size(path)>64L*1024*1024)throw new java.io.IOException("Missing or oversized checkpoint");
        try(var stream=Files.newInputStream(path)){return NbtIo.readCompressed(stream,NbtAccounter.create(64L*1024*1024));}
    }
    private void died(LivingDeathEvent event){
        var body=originals.get(event.getEntity().getUUID());
        if(!closed&&body==event.getEntity()&&!event.isCanceled()&&event.getSource().getEntity()==f.player)actualDeaths.add(body.getUUID());
    }
    /** Last-only diagnostics of the cached actual JOIN roster. Never loads a
     * body/chunk, joins a future, requests custody or changes an input guard. */
    private void observeJoinReadiness(RangedAscensionTrials.Observation observation){
        if((observation.step().equals("BUILD")||observation.step().equals("CUSTODY"))&&age%100==0){
            var arena=f.player.server.getLevel(RangedJobTrial.DIMENSION);
            if(arena!=null){
                var cells=new ArrayList<Map<String,Object>>();
                for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++){
                    var chunk=new net.minecraft.world.level.ChunkPos(x,z);
                    cells.add(Map.of("x",x,"z",z,"loaded",arena.areEntitiesLoaded(chunk.toLong()),
                            "ticking",arena.isPositionEntityTicking(chunk.getMiddleBlockPosition(64)),
                            "holder",arena.getChunkSource().getChunkDebugData(chunk)));
                }
                System.out.println("HG_ASCENSION_SPAWN_CELLS "+new com.google.gson.Gson().toJson(Map.of(
                        "stage",observation.step(),"age",age,"attempt",observation.attempt(),"cells",cells)));
            }
        }
        if(!observation.step().equals("JOIN"))return;
        try{
            int tick=f.player.server.getTickCount();long nanos=System.nanoTime();
            if(!observation.attempt().equals(joinObservedAttempt)||observation.room()!=joinObservedRoom){
                joinObservedAttempt=observation.attempt();joinObservedRoom=observation.room();
                joinFirstNativeTick=tick;joinFirstNanos=nanos;
            }
            var row=new LinkedHashMap<String,Object>();row.put("age",age);row.put("native_tick",tick);
            row.put("attempt",observation.attempt().toString());row.put("room",observation.room());
            row.put("first_observed_native_tick",joinFirstNativeTick);row.put("native_ticks_since_first_observed",tick-joinFirstNativeTick);
            row.put("monotonic_elapsed_ms",Math.max(0L,nanos-joinFirstNanos)/1_000_000L);
            row.put("owner_dimension",f.player.level().dimension().location().toString());row.put("owner_position",f.player.position().toString());
            var level=f.player.server.getLevel(RangedJobTrial.DIMENSION);row.put("arena_level_present",level!=null);
            row.put("expected_roster_count",observation.roster().size());row.put("roster_truncated",observation.roster().size()>8);
            var bodies=new ArrayList<Map<String,Object>>();
            for(var id:observation.roster().stream().limit(8).toList()){
                var body=new LinkedHashMap<String,Object>();body.put("original_roster_uuid",id.toString());
                var found=level==null?null:level.getEntity(id);body.put("current_loaded_lookup_present",found!=null);
                if(found!=null){
                    body.put("same_uuid",id.equals(found.getUUID()));body.put("entity_id",found.getId());body.put("type",found.getType().toString());
                    body.put("ticks",found.tickCount);body.put("alive",found.isAlive());body.put("removed",found.isRemoved());
                    body.put("position",found.position().toString());body.put("same_level",found.level()==level);
                    body.put("native_position_entity_ticking",level.isPositionEntityTicking(found.blockPosition()));
                    if(found instanceof Mob mob){body.put("health",mob.getHealth());body.put("no_ai",mob.isNoAi());}
                }
                bodies.add(body);
            }
            row.put("roster_loaded_lookups",bodies);row.put("lookup_is_not_private_original_reference_proof",true);
            var columns=new ArrayList<Map<String,Object>>();
            // Every fixed original room spawn alternative lies within these
            // four columns; absent UUIDs are not assigned fabricated positions.
            if(level!=null)for(int x=-1;x<=0;x++)for(int z=-1;z<=0;z++){
                var at=new net.minecraft.world.level.ChunkPos(x,z);var source=level.getChunkSource();
                var holder=source.chunkMap.getVisibleChunkIfPresent(at.toLong());var column=new LinkedHashMap<String,Object>();
                column.put("x",x);column.put("z",z);column.put("loaded_full_column",source.getChunkNow(x,z)!=null);
                column.put("visible_holder",holder!=null);
                if(holder!=null){
                    column.put("ticket_level",holder.getTicketLevel());var stages=new LinkedHashMap<String,Object>();
                    for(var entry:Map.of("full",holder.getFullChunkFuture(),"block",holder.getTickingChunkFuture(),"entity",holder.getEntityTickingChunkFuture()).entrySet()){
                        var future=entry.getValue();var status=new LinkedHashMap<String,Object>();
                        status.put("done",future.isDone());status.put("exceptional",future.isCompletedExceptionally());
                        if(future.isDone()&&!future.isCompletedExceptionally()){
                            var result=future.getNow(null);status.put("succeeded",result!=null&&result.isSuccess());
                        }
                        stages.put(entry.getKey(),status);
                    }
                    column.put("native_holder_futures",stages);
                }
                columns.add(column);
            }
            row.put("authored_room_origin_columns",columns);row.put("limits",Map.of("retained_rows",1,"original_bodies",8,"columns",4));
            lastJoinReadiness=row;
        }catch(RuntimeException|LinkageError unavailable){
            lastJoinReadiness=Map.of("age",age,"observed",false,"failure",unavailable.getClass().getSimpleName());
        }
    }
    private void observeJoinFailure(){
        if(joinFailureObserved||lastJoinReadiness.isEmpty())return;joinFailureObserved=true;
        try{
            var row=new LinkedHashMap<String,Object>();row.put("scope","last_actual_join_observation_no_admission_or_award_proof");
            row.put("owner",f.player.getStringUUID());row.put("phase",step.name());row.put("failure_age",age);
            row.put("last_native_observation_age",lastNativeObservationAt);
            String original=String.valueOf(lastNativeObservation);row.put("last_native_observation",original.substring(0,Math.min(original.length(),2048)));
            row.put("last_native_observation_truncated",original.length()>2048);row.put("last_join",lastJoinReadiness);
            System.out.println("HG_LAST_JUDGMENT_ASCENSION_JOIN_FAILURE "+new com.google.gson.Gson().toJson(row));
        }catch(RuntimeException unavailable){System.out.println("HG_LAST_JUDGMENT_ASCENSION_JOIN_FAILURE_UNAVAILABLE "+unavailable.getClass().getSimpleName());}
    }
    private String diagnostic(){return "phase="+step+", age="+age+", casts="+casts+", mana="+HunterMana.current(f.player)
            +", position="+f.player.position()+", encounter="+RangedAscensionTrials.observe(f.player).orElse(null);}
    private void trace(){
        if(age-lastTrace<500)return;lastTrace=age;
        System.out.println("HG_LAST_JUDGMENT_ASCENSION_TRACE "+new com.google.gson.Gson().toJson(Map.ofEntries(
                Map.entry("scope","read_only_original_continuation_no_award_proof"),Map.entry("owner",f.player.getStringUUID()),
                Map.entry("phase",step.name()),Map.entry("age",age),Map.entry("health",Float.toString(f.player.getHealth())),
                Map.entry("mana",Double.toString(HunterMana.current(f.player))),Map.entry("casts",casts),
                Map.entry("native_verdict_cooldown",AbilityCooldowns.remainingTicks(f.player,"huntersgates",VERDICT)),
                Map.entry("position",f.player.position().toString()),Map.entry("observation",RangedAscensionTrials.observe(f.player).map(Object::toString).orElse("absent")))));
    }
    @Override public void close(){
        if(closed)return;if(!done)observeJoinFailure();closed=true;
        try{if(second!=null)second.close();}
        finally{
            try{if(watch!=null)watch.close();}finally{NeoForge.EVENT_BUS.unregister(deaths);if(RangedAscensionTrials.active(f.player))RangedAscensionTrials.leave(f.player,true);}
        }
    }
}
