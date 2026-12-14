package com.huntersandgates.test;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.families.sans.gametest.JudgmentSelectionFixture;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.MonarchNativeAccess;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.release.Alpha1Profile;
import java.util.Optional;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.JobChangeQuestManager;
import net.solocraft.util.VesselClaimSavedData;

/** Explicit synthetic pre-existing-holder component, never a Job acquisition
 * or four-trial playthrough. Requires the real configured Alpha2 native world.
 * Restores only a declared historical native Job/claim/certificate and starting
 * stats and, only for the declared dungeon continuation, a historical C
 * licence through the original native licence owner. It never writes an adoption version, BossPermit, ranged readiness,
 * Last Judgment record, Authority stage or live encounter resource. */
public final class NativeLastJudgmentFixtures implements AutoCloseable {
    public enum Start { PILOT40,ENDGAME_COMPONENT,ENDGAME_C_LICENSE_COMPONENT }
    public final ServerPlayer player;
    public final Vec3 home;
    public final Start start;
    private final GameTestHelper helper;
    private final TestHunters original;
    private final VesselClaimSavedData claims;
    private final CompoundTag originalClaims;
    private boolean closed,entered,healthPrepared;
    private int ticks,traceCount,lastTraceAt;
    private String lastTrace="";
    private RangedLastJudgmentTrial.BossPermit issued;

    private NativeLastJudgmentFixtures(GameTestHelper helper,Start start){
        this.helper=helper;this.start=java.util.Objects.requireNonNull(start);var server=helper.getLevel().getServer();
        helper.assertTrue(server instanceof GameTestServer&&!server.isPublished()&&Alpha1Profile.monarchsDevelopment()
                        &&PowerPolicyServer.healthy(server)&&PowerPolicyServer.sharedProgressionVersion(server)==1
                        &&PowerPolicyServer.sansRangedVersion(server)==1,
                "Separate actual configured Alpha2 adopted native world required; this fixture never changes runtime policy");
        helper.assertTrue(helper.getLevel()==server.overworld(),"Prepared holder starts in the actual normal-world Overworld");
        claims=VesselClaimSavedData.get(server.overworld());originalClaims=claims.save(new CompoundTag(),server.registryAccess()).copy();
        String claim="vessel:"+JudgmentNativeAccess.SOUL_WARDEN;
        helper.assertTrue(claims.count(claim)==0,"Historical-holder component cannot steal an occupied native Soul Warden claim");
        original=TestHunters.unawakened(helper);player=original.player;
        try{
            original.observeNativePresences();player.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());player.onUpdateAbilities();
            // PlayerList login alone does not register this mock transport for
            // the ordinary listener tick which owns ServerPlayer.doTick().
            // TestHunters retires only this owned registration on native close.
            original.enableNativeConnectionTicking();
            helper.assertTrue(HunterClassRegistry.assign(player,HunterClassRegistry.FIGHTER),"Original class owner provides the declared historical Fighter");
            boolean endgame=start!=Start.PILOT40;
            var state=original.state();state.Player=true;state.Level=endgame?150:40;state.prevLevel=state.Level;
            state.Strength=state.Speed=state.perception=state.Durability=state.Level;
            state.Vitality=endgame?180:93;state.Intelligence=endgame?180:100;state.SkillPoints=endgame?390:7;
            state.Mana=endgame?19_000:11_000;state.MP=state.Mana;
            if(endgame){
                player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
                player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
                player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
                player.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
            }
            if(start==Start.ENDGAME_C_LICENSE_COMPONENT){
                // The actual Society C-gate contract separately requires an
                // existing C licence. Declaring it here, before any encounter,
                // does not earn it and supplies no funds or later Authority.
                helper.assertTrue(fr.saruki.slrdungeons.compat.solocraft.SoloCraftCompat.raiseLicence(player,
                                fr.saruki.slrdungeons.api.DungeonRank.C)
                                &&com.nexshey.huntersociety.gate.GateEntryManager.playerRankScore(player)==3
                                &&state.Level==150&&state.Mana==19_000&&state.MP==19_000&&state.golds==0,
                        "The explicit historical C licence changes no declared native level, mana or empty wallet");
            }
            // Exact pinned custom-Vessel storage and original quest token from
            // a known earlier holder. No new Alpha2 selector is bypassed and no
            // claim of naturally earning this supplied history is made.
            state.JOB=VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR;state.vesselIdentity=JudgmentNativeAccess.SOUL_WARDEN.toString();
            state.vesselType=JudgmentNativeAccess.definition().kind().legacyType();
            state.finished_quests=JobChangeQuestManager.QUEST_ID+",";state.jobtimer=JobChangeQuestManager.STATE_IDLE;
            state.jobadvpoint=JobChangeQuestManager.requiredPoints(player);
            claims.claimExisting(claim,player.getUUID());JudgmentSelectionFixture.certify(player);
            helper.assertTrue(VesselRegistry.of(player).orElse(null)==JudgmentNativeAccess.definition()
                            &&MonarchNativeAccess.holdsClaim(server,player.getUUID(),claim)
                            &&JobChangeQuestManager.isFinished(player)&&!JobChangeQuestManager.isSelectionPending(player)
                            &&HunterAdvancements.definition(player).filter(d->d.id().equals("judgment")).isPresent(),
                    "Only the declared same-owner canonical historical native Job and completed certificate were supplied");
            helper.assertTrue(PowerPolicyServer.lastJudgmentInheritance(server,player.getUUID()).isEmpty()
                            &&!PowerPolicyServer.lastJudgmentReturnPending(server,player.getUUID()),
                    "Prepared historical holder has no Last Judgment victory, return or later Authority");
            // Local disposable structure setup, not trial terrain manipulation.
            for(int x=2;x<=6;x++)for(int z=2;z<=6;z++){
                helper.setBlock(new BlockPos(x,2,z),Blocks.STONE);
                for(int y=3;y<=5;y++)helper.setBlock(new BlockPos(x,y,z),Blocks.AIR);
            }
            var p=helper.absolutePos(new BlockPos(4,3,4));home=new Vec3(p.getX()+.5,p.getY(),p.getZ()+.5);
            player.teleportTo(server.overworld(),home.x,home.y,home.z,0,0);state.syncPlayerVariables(player);
            helper.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo info){}
                public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo info,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo prior,GameTestInfo next,GameTestRunner runner){close();}
            });
        }catch(RuntimeException|Error failure){claims.release(player.getUUID());original.close();throw failure;}
    }
    public static NativeLastJudgmentFixtures open(GameTestHelper helper){return open(helper,Start.PILOT40);}
    public static NativeLastJudgmentFixtures open(GameTestHelper helper,Start start){return new NativeLastJudgmentFixtures(helper,start);}
    /** Declared starting inputs, never earned-history or current-resource proof. */
    public Map<String,Object> startingRecord(){boolean endgame=start!=Start.PILOT40;return Map.ofEntries(
            Map.entry("scope","synthetic_prior_job_component_not_earned_campaign"),Map.entry("start",start.name()),
            Map.entry("level",endgame?150:40),Map.entry("automatic_each_stat",endgame?150:40),Map.entry("initial_skill_points",endgame?450:120),
            Map.entry("allocated_intelligence",endgame?30:60),Map.entry("allocated_vitality",endgame?30:53),
            Map.entry("remaining_points",endgame?390:7),Map.entry("initial_mana",endgame?19_000:11_000),
            Map.entry("historical_native_license",start==Start.ENDGAME_C_LICENSE_COMPONENT?"C":"E"),Map.entry("initial_gold",0),
            Map.entry("armor",endgame?"native_unenchanted_diamond_before_admission":"none"));}
    public void tick(){
        if(closed)return;ticks++;
        helper.assertTrue(original.ownsNativeConnectionTicking(),"The live Last Judgment actor retains its original registered native listener");
        original.acknowledgeNativeKeepAlives();original.acknowledgeNativeTeleports();
        helper.assertTrue(PowerPolicyServer.sharedProgressionVersion(player.server)==1&&PowerPolicyServer.sansRangedVersion(player.server)==1
                        &&Alpha1Profile.monarchsDevelopment(),"The actual adopted release identity remains unchanged");
        if(player.isAlive()&&!player.isRemoved()){
            HunterClassAccess.ensurePlayer(player);RangedPlayerSessions.ready(player);
            if(!entered&&!healthPrepared&&ticks>=20){player.setHealth(player.getMaxHealth());healthPrepared=true;}
        }
        if(issued==null)boss().flatMap(RangedLastJudgmentTrial::bossPermit).ifPresent(p->issued=p);
        if(entered)trace("tick",false);
    }
    /** Bounded original live observations, including the last state before a
     * native timeout listener performs its mandatory cleanup. No readiness,
     * cast, progression writer or public diagnostic-as-proof path is called. */
    private void trace(String event,boolean terminal){
        if(!player.server.isSameThread()||!terminal&&traceCount>=96)return;
        var state=RangedLastJudgmentTrial.observe(player).orElse(null);
        String phase=state==null?"absent":state.step()+":"+state.reason();
        if(!terminal&&phase.equals(lastTrace)&&ticks-lastTraceAt<200)return;
        lastTrace=phase;lastTraceAt=ticks;traceCount++;
        var row=new java.util.LinkedHashMap<String,Object>();
        row.put("event",event);row.put("owner",player.getStringUUID());row.put("tick",ticks);
        row.put("native_tick",player.server.getTickCount());row.put("dimension",player.level().dimension().location().toString());
        row.put("position",player.position().toString());row.put("health",Float.toString(player.getHealth()));
        row.put("mana",Double.toString(net.solocraft.api.HunterMana.current(player)));
        row.put("native_connection_ticking",original.ownsNativeConnectionTicking());
        row.put("native_attack_strength",player.getAttackStrengthScale(.5f));
        row.put("changing_dimension",player.isChangingDimension());row.put("actor_custody",RangedPlayerSessions.pendingReason(player));
        row.put("encounter",state);row.put("original_return_pending",PowerPolicyServer.lastJudgmentReturnPending(player.server,player.getUUID()));
        row.put("native_player_section",player.getLastSectionPos().toString());
        if(state!=null&&state.step().equals("JOIN")){
            // The authored original spawn is fixed until native tracking
            // joins it. Observe that one existing holder without requesting a
            // chunk, pumping a future, installing a ticket or changing entity
            // visibility. A loaded column alone does not prove accessibility.
            var level=player.serverLevel();var spawn=new BlockPos(0,64,8);
            var source=level.getChunkSource();var at=new net.minecraft.world.level.ChunkPos(spawn);
            var holder=source.chunkMap.getVisibleChunkIfPresent(at.toLong());
            var join=new java.util.LinkedHashMap<String,Object>();
            join.put("chunk",at.toString());join.put("loaded_full_column",source.getChunkNow(at.x,at.z)!=null);
            join.put("native_entity_ticking",level.isPositionEntityTicking(spawn));join.put("visible_holder",holder!=null);
            if(holder!=null){
                var full=holder.getFullChunkFuture();var ticking=holder.getEntityTickingChunkFuture();
                join.put("ticket_level",holder.getTicketLevel());join.put("accessible_full_done",full.isDone());
                join.put("accessible_full_exceptional",full.isCompletedExceptionally());
                if(full.isDone()&&!full.isCompletedExceptionally()){
                    var actual=full.getNow(null);join.put("accessible_full_succeeded",actual!=null&&actual.isSuccess());
                }
                join.put("entity_ticking_future_done",ticking.isDone());
                join.put("entity_ticking_future_exceptional",ticking.isCompletedExceptionally());
            }
            row.put("original_join_chunk",join);
        }
        if(issued!=null){
            var body=issued.boss();row.put("boss_health",Float.toString(body.getHealth()));
            row.put("boss_position",body.position().toString());row.put("boss_alive",body.isAlive());row.put("boss_removed",body.isRemoved());
            row.put("permit_current",issued.current());row.put("permit_may_act",issued.mayAct());
            row.put("boss",RangedLastJudgeBoss.observe(issued).orElse(null));
        }
        System.out.println("HG_LAST_JUDGMENT_NATIVE_TRACE "+new com.google.gson.Gson().toJson(row));
    }
    public boolean ready(){return !closed&&healthPrepared&&original.ownsNativeConnectionTicking()&&RangedJobTrial.completedNativeJob(player)
            &&RangedPlayerSessions.ready(player).filter(r->r.current(player)).isPresent();}
    int pendingOverlayCount(String text){return original.pendingOverlayCount(text);}
    TestHunters.NativeCastFeedback observeOriginalCastFeedback(java.util.function.BooleanSupplier input){
        return original.observeNativeCastFeedback(input);
    }
    /** Original persisted choice for a component; no manual UI acceptance or
     * cast is inferred from using the server's guarded preference owner. */
    public void automaticDodge(boolean enabled){
        helper.assertTrue(ready()&&!entered,"Choose defense only during prepared-holder setup");
        var old=RangedPreferencesStore.read(player).preferences().orElseThrow();
        var requested=new RangedPreferences(old.revision(),old.gaster(),old.bones(),old.gravity(),old.utility(),old.authority(),
                old.spending(),old.reserveMana(),enabled);
        helper.assertTrue(RangedPreferencesStore.update(player,old.revision(),requested).status()==RangedPreferencesStore.Status.SAVED,
                "The original owner stores only the declared automatic-dodge choice");
    }
    public String enter(){
        helper.assertTrue(!closed&&!entered&&ready(),"Actual original actor archive and native save custody precede admission");
        String result=RangedLastJudgmentTrial.enter(player);entered=RangedLastJudgmentTrial.active(player);
        helper.assertTrue(entered,"Actual Last Judgment owner must reserve admission: "+result);return result;
    }
    public Optional<RangedLastJudgeBossEntity> boss(){
        // Combat assertions begin only after the production owner has observed
        // its native join. A tracked body during JOIN is not combat admission;
        // the same original test deadline still bounds this wait.
        return RangedLastJudgmentTrial.observe(player).filter(state->state.step().equals("COMBAT"))
                .map(RangedLastJudgmentTrial.Observation::boss)
                .map(id->player.serverLevel().getEntity(id)).filter(RangedLastJudgeBossEntity.class::isInstance).map(RangedLastJudgeBossEntity.class::cast);
    }
    /** Only returns the original coordinator-issued object; no reflection or constructor. */
    public Optional<RangedLastJudgmentTrial.BossPermit> permit(){return Optional.ofNullable(issued);}
    public void move(Vec3 destination){
        helper.assertTrue(destination!=null&&destination.distanceToSqr(player.position())<=.35*.35
                        &&PowerCombat.hasLoadedBlockSupport(player.serverLevel(),player),"Bounded ordinary supported movement input required");
        var boss=boss().orElse(null);Vec3 toward=boss==null?new Vec3(0,0,1):boss.getEyePosition().subtract(player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-toward.x,toward.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(toward.y,Math.sqrt(toward.x*toward.x+toward.z*toward.z)));
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.PosRot(destination.x,destination.y,destination.z,yaw,pitch,true));
    }
    public void requestReturn(){RangedLastJudgmentTrial.leave(player,true);}
    /** Actual native logout/save and transport retirement exactly once. The
     * declared historical claim remains until this fixture's final cleanup,
     * allowing a distinct native login to reopen the same saved owner. */
    public void disconnectNativeBody(){if(!closed)original.close();}
    public boolean returned(){return !RangedLastJudgmentTrial.active(player)&&!PowerPolicyServer.lastJudgmentReturnPending(player.server,player.getUUID())
            &&player.serverLevel()==player.server.overworld()&&player.position().distanceToSqr(home)<.01;}
    @Override public void close(){
        if(closed)return;closed=true;
        try{trace("cleanup",true);}
        finally{
            try{if(RangedLastJudgmentTrial.active(player))RangedLastJudgmentTrial.leave(player,true);}
            finally{try{original.close();}finally{claims.release(player.getUUID());}}
        }
        helper.assertTrue(!RangedLastJudgmentTrial.active(player)
                        &&(issued==null||issued.boss().isRemoved()&&!issued.current()&&!issued.mayAct()),
                "Actual native fixture cleanup retires its exact original actor, boss and arena capability even after timeout");
        helper.assertTrue(originalClaims.equals(claims.save(new CompoundTag(),player.server.registryAccess())),
                "Disposable historical-holder setup preserves every original unrelated native claim");
    }
}
