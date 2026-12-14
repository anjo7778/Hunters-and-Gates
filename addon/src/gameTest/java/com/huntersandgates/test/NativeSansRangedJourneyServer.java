package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.monarch.input.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.UnconfiguredPipelineHandler;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.api.*;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.*;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;

/** Ordinary native Main, actual disk and PlayerList bodies. Controlled seed
 * proves custody/payment only. The native job uses explicit synthetic prerequisites
 * and the guarded original selector; this never proves an earned trial, boss or Authority grant. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class NativeSansRangedJourneyServer {
    private static final int ARENA_FEET=64;
    private static Scenario active;
    /** Real blocks in this marker-validated disposable world isolate source
     * physics from ambient combat. No external entity/AI/damage is modified. */
    private static void prepareArena(net.minecraft.server.level.ServerLevel level){
        for(int x=-12;x<=12;x++)for(int z=-12;z<=44;z++)for(int y=ARENA_FEET-1;y<=ARENA_FEET+16;y++){
            boolean boundary=x==-12||x==12||z==-12||z==44||y==ARENA_FEET-1||y==ARENA_FEET+16;
            var pos=new BlockPos(x,y,z);
            if(boundary)level.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
            else check(level.getBlockState(pos).isAir(),"Disposable enclosed arena interior must remain original clear space");
        }
    }
    private NativeSansRangedJourneyServer(){}
    private static void check(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    @SubscribeEvent public static void started(ServerStartedEvent e){
        if(!Boolean.getBoolean("huntersgates.sansRangedJourney"))return;
        try{active=new Scenario(e.getServer());}catch(Throwable t){fail(e.getServer(),t);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        if(active==null||active.finished||active.server!=e.getServer())return;
        try{if(active.meleeJourney!=null)active.meleeJourney.tick();else if(active.jobJourney!=null)active.jobJourney.tick();else if(active.lifecycle!=null)active.lifecycle.tick();else if(active.gravityJourney!=null)active.gravityJourney.tick();else active.tick();}catch(Throwable t){fail(e.getServer(),t);}
    }
    /** Only the native first Job encounter. Post-damage facts are diagnostics,
     * never quest credit or attribution to a particular input. */
    @SubscribeEvent public static void originalJobDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event){
        var s=active;
        if(s==null||s.finished||s.jobJourney==null||!s.stage.equals("adopted")
                ||!s.server.isSameThread()||!(event.getEntity() instanceof net.minecraft.world.entity.Mob mob))return;
        var j=s.jobJourney;var p=s.player.p;var victim=mob.getUUID();
        var original=j.originalJobBodies.get(victim);
        if(original==null||original.body()!=mob||original.actor()!=p||original.level()!=p.serverLevel()
                ||mob.level()!=original.level()||p.serverLevel().getEntity(victim)!=mob
                ||!net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,mob))return;
        var source=event.getSource();float damage=event.getNewDamage();
        if(!Float.isFinite(damage)||damage<=0)return;
        var row=new LinkedHashMap<String,Object>();
        row.put("native_tick",s.server.getTickCount());row.put("body",victim);row.put("type",mob.getType().toString());
        row.put("damage_type",source.getMsgId());row.put("player_attributed",source.getEntity()==p);
        row.put("direct",source.getDirectEntity()==null?"none":source.getDirectEntity().getType().toString());
        row.put("post_damage",damage);row.put("remaining",mob.getHealth());
        row.put("advancement",net.solocraft.util.JobChangeQuestManager.isAdvancementActive(p));
        // Keep synchronous basic execution separate from delayed hits.
        // Timestamp proximity alone cannot make a shot the source of damage.
        if(j.basicIntent!=null)row.put("during_basic_aimed_at",j.basicIntent);
        if(j.contacts.size()==1024){
            j.contacts.remove(512);
            s.report.put("native_job_post_events_omitted",++j.omittedContacts);
        }
        j.contacts.add(row);
    }

    /** Read-only bounded actual native damage-call trace in this explicitly
     * marked disposable scenario. Never cancels/modifies any native event. */
    @SubscribeEvent public static void nativeDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        var s=active;if(s==null||s.finished||event.getEntity()!=s.target&&!((s.jobJourney!=null||s.meleeJourney!=null)&&event.getEntity()==s.player.p))return;
        if(s.meleeJourney!=null&&event.getSource().getEntity()==s.meleeJourney.enemy&&event.getAmount()>0)s.meleeJourney.originalIncoming++;
        if(s.highRequested>0&&event.getEntity()==s.target&&event.getSource().getEntity()==s.player.p){
            s.highIncoming=event.getAmount();s.highEvents.add(s.highIncoming);
        }
        if(s.damageTraces.size()>=64){s.report.put("native_damage_traces_omitted",++s.omittedDamageTraces);s.damageTraces.remove(32);}
        var row=new LinkedHashMap<String,Object>();var damage=event.getSource();var victim=event.getEntity();
        row.put("native_tick",s.server.getTickCount());row.put("scenario_tick",s.ticks);row.put("victim",victim.getUUID().toString());row.put("amount",event.getAmount());row.put("type",damage.getMsgId());
        row.put("source",damage.getEntity()==null?"none":damage.getEntity().getType().toString()+":"+damage.getEntity().getUUID());
        row.put("direct",damage.getDirectEntity()==null?"none":damage.getDirectEntity().getType().toString()+":"+damage.getDirectEntity().getUUID());
        row.put("bone_cast_native_tick",s.boneNativeTick);row.put("bone_observed_paid_facts",s.boneFacts.size());row.put("health_before",victim.getHealth());row.put("actual_position",victim.position());
        row.put("stack",StackWalker.getInstance().walk(frames->frames.limit(36).map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList()));
        s.damageTraces.add(row);
    }
    private static void fail(MinecraftServer server,Throwable t){
        t.printStackTrace();
        try{
            var report=active==null?new LinkedHashMap<String,Object>():active.report;
            report.put("status","failed");report.put("failure",t.toString());
            if(active!=null)report.put("pending_reason",active.player==null?"no player":RangedPlayerSessions.pendingReason(active.player.p));
            if(active!=null&&active.player!=null){
                try{
                    active.player.acknowledge();report.put("original_native_client_feedback",active.player.feedback);
                    report.put("original_native_player_tick_count",active.player.p.tickCount);report.put("original_native_server_connection_registered",server.getConnection().getConnections().contains(active.player.transport));report.put("original_native_connection_current_listener",active.player.transport.getPacketListener()==active.player.p.connection);report.put("original_native_learned_list",state(active.player.p).Plist);
                    report.put("original_native_owner_position",active.player.p.position());report.put("original_native_owner_velocity",active.player.p.getDeltaMovement());report.put("original_native_owner_mana",HunterMana.current(active.player.p));
                    if(active.target!=null)report.put("original_native_combat_target",active.target.saveWithoutId(new CompoundTag()).toString());
                    runtimeObservation(active.player.p).ifPresent(observation->report.put("original_native_runtime_observation",observation));
                }catch(Throwable observationFailure){report.put("native_observation_failure",observationFailure.toString());}
            }
            Files.writeString(FMLPaths.GAMEDIR.get().resolve(System.getProperty("huntersgates.sansRangedJourneyStage","startup")+"-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }catch(Exception secondary){t.addSuppressed(secondary);}
        if(active!=null)active.finished=true;server.halt(false);
    }
    private static SololevelingModVariables.PlayerVariables state(ServerPlayer p){return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
    /** Inspect existing bookkeeping only; diagnostic reads must never start
     * actor adoption or create the very runtime the scenario is proving. */
    private static Optional<RangedCombatRuntime.Observation> runtimeObservation(ServerPlayer p)throws ReflectiveOperationException{
        var field=RangedCombatRuntime.class.getDeclaredField("ACTIVE");field.setAccessible(true);var original=((Map<?,?>)field.get(null)).get(p);
        return original instanceof RangedCombatRuntime runtime?Optional.of(runtime.observation()):Optional.empty();
    }
    private static Map<String,Object> inputHostObservation(ServerPlayer p)throws ReflectiveOperationException{
        var field=MonarchInputHost.class.getDeclaredField("ACTIVE");field.setAccessible(true);var host=((Map<?,?>)field.get(null)).get(p);
        if(host==null)return Map.of("present",false);var type=host.getClass();var nonce=type.getDeclaredField("nonce");var session=type.getDeclaredField("session");var ready=type.getDeclaredField("ready");var input=type.getDeclaredField("input");
        for(var value:List.of(nonce,session,ready,input))value.setAccessible(true);
        var sequence=MonarchInputSession.class.getDeclaredField("sequence");sequence.setAccessible(true);
        var snapshot=new LinkedHashMap<String,Object>();snapshot.put("present",true);snapshot.put("nonce",nonce.get(host));snapshot.put("power_session_current",PowerCombat.isCurrentSession(p,(UUID)session.get(host)));
        snapshot.put("ready_current",ready.get(host) instanceof RangedPlayerSessions.Ready r&&r.current(p));snapshot.put("sequence",sequence.getLong(input.get(host)));
        snapshot.put("selected_family",PowerProfiles.family(p).map(PowerFamily::id).orElse("none"));snapshot.put("native_inventory_menu",p.containerMenu==p.inventoryMenu);snapshot.put("native_listener_owns_body",p.connection.player==p);return snapshot;
    }
    private static PlayerDataStorage storage(MinecraftServer server)throws Exception{
        var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playerIo");field.setAccessible(true);return (PlayerDataStorage)field.get(server.getPlayerList());
    }
    private static CompoundTag journal(ServerPlayer p){return p.saveWithoutId(new CompoundTag()).getCompound("neoforge:attachments").getCompound(RangedActorJournal.SERIALIZED_KEY);}
    static final class Player implements AutoCloseable {
        ServerPlayer p;final EmbeddedChannel channel;final Connection transport;final CommonListenerCookie cookie;boolean joined;int playerTicksAtJoin;
        MonarchControlStatePacket.State controls;
        RangedHudSnapshot lastRangedHud;
        UUID settingsOpened;boolean legacyMenuObserved;
        final ArrayDeque<String> feedback=new ArrayDeque<>();
        Player(MinecraftServer server,UUID id){
            var profile=new GameProfile(id,"HG_Sans_Disk");var initial=CommonListenerCookie.createInitial(profile,false);
            cookie=new CommonListenerCookie(profile,0,initial.clientInformation(),false,ConnectionType.NEOFORGE);
            p=new ServerPlayer(server,server.overworld(),profile,cookie.clientInformation());transport=new Connection(PacketFlow.SERVERBOUND);
            channel=new EmbeddedChannel(new UnconfiguredPipelineHandler.Inbound(),transport);NetworkRegistry.configureMockConnection(transport);
            p.connection=new ServerGamePacketListenerImpl(server,transport,p,cookie);survival();p.setPos(.5,ARENA_FEET,.5);
        }
        void survival(){p.setGameMode(GameType.SURVIVAL);p.getAbilities().instabuild=false;p.getAbilities().invulnerable=false;}
        void respawn(){
            respawnRetainingMode();
            survival();
        }
        void respawnRetainingMode(){
            var old=p;check(!old.isAlive()&&old.connection.player==old,"Original dead body must own the real native listener before respawn");
            old.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            p=old.server.getPlayerList().getPlayer(old.getUUID());
            check(p!=null&&p!=old&&p.connection.player==p&&transport.getPacketListener()==p.connection,
                    "Normal native respawn packet must replace the body and original listener owner together");
            acknowledge();
        }
        void join(){
            p.server.getPlayerList().placeNewPlayer(transport,p,cookie);joined=true;survival();acknowledge();playerTicksAtJoin=p.tickCount;
            check(transport.isConnected()&&transport.getPacketListener()==p.connection,"Original placed native listener must own this connected transport");
            var connections=p.server.getConnection().getConnections();
            synchronized(connections){check(!connections.contains(transport),"One original server-owned transport registration");connections.add(transport);}
        }
        void acknowledge(){
            channel.runPendingTasks();channel.checkException();Object next;
            while((next=channel.readOutbound())!=null){
                if(next instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket message){var text=message.content().getString();feedback.addLast(text.substring(0,Math.min(512,text.length())));while(feedback.size()>16)feedback.removeFirst();}
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof MonarchControlStatePacket.State s)controls=s;
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof RangedHudPacket observed)lastRangedHud=observed.snapshot();
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof MonarchSettingsOpenPacket opened)settingsOpened=opened.session();
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof com.huntersandgates.families.sans.SansMenuNetwork.State)legacyMenuObserved=true;
                if(next instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move)p.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));
                if(next instanceof net.minecraft.network.protocol.common.ClientboundKeepAlivePacket keep)p.connection.handleKeepAlive(new net.minecraft.network.protocol.common.ServerboundKeepAlivePacket(keep.getId()));
            }
        }
        @Override public void close(){var connections=p.server.getConnection().getConnections();synchronized(connections){connections.remove(transport);}if(joined){p.server.getPlayerList().remove(p);joined=false;}p.discard();channel.finishAndReleaseAll();}
    }
    /** Isolated native physics fixture: normal NoAI=false Minecraft movement,
     * no voluntary goals, never a registered/available NPC or authored boss. */
    private static final class PhysicsTarget extends Zombie {
        PhysicsTarget(net.minecraft.world.level.Level level){super(EntityType.ZOMBIE,level);}
        @Override protected void registerGoals(){}
        @Override public void aiStep(){
            // Integrations may add goals after native construction/join. This
            // fixture measures externally issued physics, not voluntary AI.
            // Keep ordinary NoAI=false travel and all actual external velocity.
            goalSelector.removeAllGoals(goal->true);targetSelector.removeAllGoals(goal->true);
            getNavigation().stop();setTarget(null);setJumping(false);xxa=0;yya=0;zza=0;
            super.aiStep();
        }
    }
    /** Genuine original native quest -> persisted eligibility -> replacement
     * chambers -> original selection. Never writes a quest phase, point,
     * selection tag, certificate, mastery or job outside the original owners. */
    /** Separate original native melee preparation/paid escape/real hit proof.
     * No manual AI tick, attack callback, cooldown reset or defensive immunity. */
    private static final class MeleeJourney {
        final Scenario s;final net.minecraft.world.entity.monster.Husk enemy;
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();NativeCastCommits.Subscription watch;
        final Vec3 startingPosition;final float startingHealth;final double startingMana;final int enemyStarted;
        int ticks,paidAt,phase,phaseAt,originalIncoming,negativeIncoming,enemyAtPayment;long sequence=20000;
        Vec3 paidOrigin,lastVoluntaryPosition;int actualClock=-1,recovery,approachInputs;float negativeHealth;double negativeMana;
        com.huntersandgates.progression.FamilyProgress ordinaryBefore;float ordinaryTargetHealth;double ordinaryMana;int ordinaryPaid;
        final List<Map<String,Object>> nativeSamples=new ArrayList<>();
        final List<Map<String,Object>> ordinaryFrames=new ArrayList<>();
        RangedPreferences ordinarySettings;RangedBoneController ordinarySource;int ordinaryCastAt;
        MeleeJourney(Scenario s){
            this.s=s;s.custody();var p=s.player.p;
            check(p.onGround()&&!p.isNoGravity()&&!p.noPhysics&&!p.isInvulnerable(),"Original grounded survival body required for actual melee observation");
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge(),"Actual saved automatic defense must be enabled");
            int empty=-1;for(int slot=0;slot<9;slot++)if(p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
            check(empty>=0,"An actual empty native slot is required without deleting owned loot");p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));check(p.getMainHandItem().isEmpty(),"Native melee proof uses a real empty hand without deleting the sword");
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),0,0,p.onGround()));
            enemy=new net.minecraft.world.entity.monster.Husk(EntityType.HUSK,p.serverLevel());enemy.setPos(p.position().add(0,0,4));enemy.setTarget(p);
            var initialFacing=new LinkedHashMap<String,Object>();initialFacing.put("default_body_yaw",enemy.getYRot());initialFacing.put("default_head_yaw",enemy.getYHeadRot());
            initialFacing.put("default_native_can_see_owner",com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p));
            double initialFieldOfView=com.huntersandgates.monster.intelligence.MonsterIntelligenceAdapters.profile(enemy).orElseThrow().fieldOfView();initialFacing.put("native_field_of_view",initialFieldOfView);
            initialFacing.put("native_minimum_facing_dot",Math.cos(Math.toRadians(initialFieldOfView/2)));
            initialFacing.put("default_facing_dot",Vec3.directionFromRotation(enemy.getXRot(),enemy.getYHeadRot()).dot(p.getEyePosition().subtract(enemy.getEyePosition()).normalize()));
            // This attack challenge starts with both bodies seeing each other.
            // Set only the newly created body's initial facing; native AI owns every later turn.
            enemy.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition());enemy.setYHeadRot(enemy.getYRot());enemy.setYBodyRot(enemy.getYRot());
            check(p.serverLevel().addFreshEntity(enemy),"Actual original vanilla melee opponent joins the native world");enemyStarted=enemy.tickCount;
            initialFacing.put("spawn_body_yaw",enemy.getYRot());initialFacing.put("spawn_head_yaw",enemy.getYHeadRot());
            initialFacing.put("spawn_native_can_see_owner",com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p));s.report.put("melee_initial_native_facing",initialFacing);
            check(com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p)&&p.hasLineOfSight(enemy),"Actual melee fixture must begin with mutual native visibility before ordinary approach");
            s.target=enemy;s.report.put("melee_original_native_samples",nativeSamples);
            startingPosition=p.position();lastVoluntaryPosition=startingPosition;startingHealth=p.getHealth();startingMana=HunterMana.current(p);
            watch=NativeCastCommits.observe(p,200,receipt->{
                check(RangedLegacyRoutes.route(receipt.ability().id()).orElseThrow().destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION,"Only the original learned paid native evasion may fund a melee escape");
                receipts.add(receipt);paidAt=s.server.getTickCount();enemyAtPayment=enemy.tickCount;paidOrigin=p.position();
                actualClock=enemy.goalSelector.getAvailableGoals().stream().filter(g->g.isRunning()&&(g.getGoal().getClass()==net.minecraft.world.entity.ai.goal.MeleeAttackGoal.class||g.getGoal().getClass()==net.minecraft.world.entity.ai.goal.ZombieAttackGoal.class))
                        .mapToInt(g->((com.huntersandgates.mixin.RangedMeleeGoalAccess)g.getGoal()).huntersgates$meleeRemaining()).min().orElse(-1);
                if(actualClock<0&&net.neoforged.fml.ModList.get().isLoaded("epicfight")){
                    var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(enemy,yesman.epicfight.world.capabilities.entitypatch.mob.ZombiePatch.class);
                    if(patch!=null){var animationPlayer=patch.getServerAnimator().getPlayerFor(null);
                        if(animationPlayer.getAnimation().get() instanceof yesman.epicfight.api.animation.types.AttackAnimation attack){
                            float elapsed=animationPlayer.getElapsedTime(),speed=attack.getPlaySpeed(patch,attack);
                            actualClock=Arrays.stream(attack.phases).filter(phase->phase.contact>=elapsed&&phase.preDelay-elapsed<=.2*speed)
                                    .mapToInt(phase->(int)Math.max(0,Math.ceil((phase.preDelay-elapsed)/(.05*speed)))).min().orElse(-1);
                            s.report.put("melee_original_animation_preparation",Map.of("animation",animationPlayer.getAnimation().toString(),"elapsed",elapsed,"speed",speed,"remaining",actualClock));
                        }
                    }
                }
                recovery=AbilityCooldowns.remainingTicks(p,"huntersgates",receipt.ability().id());
                check(actualClock>=0&&actualClock<=4&&enemy.getTarget()==p&&p.position().equals(lastVoluntaryPosition),"Actual running original melee goal/clock and actual last ordinary input position must precede paid correction");
                check(startingMana-HunterMana.current(p)==receipt.paidAmount(),"Actual native melee evasion debit must precede movement");
            }).orElseThrow();s.report.put("melee_original_enemy",enemy.getUUID().toString());
        }
        void automatic(boolean value){
            var p=s.player.p;var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,8,gesture,saved.revision(),RangedManualFields.AUTOMATIC_DODGE.wireId(),value?1:0)));
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge()==value,"Native settings-only lease must save the actual defense toggle");
        }
        void boneChoice(int field,long value){
            var p=s.player.p;var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,7,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,7,gesture,saved.revision(),field,value)));
        }
        void ordinaryBoneSettings(boolean restore){
            var p=s.player.p;var before=RangedPreferencesStore.read(p).preferences().orElseThrow();double mana=HunterMana.current(p);
            var learned=List.copyOf(HunterSkills.learned(p));int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates","bone_barrage");
            if(!restore)ordinarySettings=before;
            var pattern=restore?ordinarySettings.bones().pattern():RangedPreferences.BonePattern.BARRAGE;
            var color=restore?ordinarySettings.bones().color():RangedPreferences.BoneColor.WHITE;
            boneChoice(RangedWheelFields.BONES.ordinal(),pattern.ordinal());boneChoice(RangedManualFields.BONE_COLOR.wireId(),color.ordinal());
            var after=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var expected=RangedManualFields.BONE_COLOR.apply(RangedWheelFields.BONES.apply(before,pattern.ordinal()),color.ordinal()).nextRevision().nextRevision();
            check(after.equals(expected)&&HunterMana.current(p)==mana&&HunterSkills.learned(p).equals(learned)
                            &&AbilityCooldowns.remainingTicks(p,"huntersgates","bone_barrage")==cooldown,
                    "Ordinary White/Barrage settings use actual saved leases and preserve every other choice, learned skill, native bank and clock");
            if(restore){
                check(after.equals(ordinarySettings.nextRevision().nextRevision().nextRevision().nextRevision()),"Ordinary mastery settings restore their original saved choices after actual useful combat");
                s.report.put("ordinary_mastery_original_settings_restored",true);
            }else{
                s.report.put("ordinary_mastery_input_controller","native_white_barrage_settings");
                s.report.put("ordinary_mastery_actual_bone_frames",ordinaryFrames);
                s.report.put("ordinary_mastery_selected_pattern",after.bones().pattern());s.report.put("ordinary_mastery_selected_color",after.bones().color());
                s.report.put("ordinary_mastery_settings_preserved_native_owners",true);
            }
        }
        void approachOrdinarily(){
            var p=s.player.p;if(!p.onGround()||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return;
            var toward=enemy.position().subtract(p.position()).multiply(1,0,1);
            if(toward.lengthSqr()<=1.6*1.6)return;
            var delta=toward.normalize().scale(Math.min(.18,Math.sqrt(toward.lengthSqr())-1.6));
            var destination=p.position().add(delta);var floor=BlockPos.containing(destination).below();
            if(!p.serverLevel().hasChunkAt(floor)||!p.serverLevel().getBlockState(floor).isFaceSturdy(p.serverLevel(),floor,net.minecraft.core.Direction.UP)
                    ||!PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox().expandTowards(delta)))return;
            var aim=enemy.getEyePosition().subtract(p.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(destination.x,destination.y,destination.z,yaw,pitch,p.onGround()));
            lastVoluntaryPosition=p.position();s.report.put("melee_actual_ordinary_approach_inputs",++approachInputs);
        }
        void tick()throws Exception{
            ticks++;check(ticks<600,"Separate actual native melee proof exceeded its unchanged bounded challenge");s.player.acknowledge();var p=s.player.p;
            if((ticks==1||ticks%10==0)&&nativeSamples.size()<60){var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("enemy_ticks",enemy.tickCount);row.put("position",enemy.position());row.put("phase",phase);
                row.put("enemy_ticking_chunk",p.serverLevel().isPositionEntityTicking(enemy.blockPosition()));row.put("target_owner",enemy.getTarget()==p);row.put("navigation_done",enemy.getNavigation().isDone());
                row.put("owner_los",p.hasLineOfSight(enemy));row.put("enemy_los",enemy.hasLineOfSight(p));row.put("owner_invisible",p.isInvisible());row.put("owner_ability_invulnerable",p.getAbilities().invulnerable);
                row.put("owner_position",p.position());row.put("enemy_yaw",enemy.getYRot());row.put("enemy_head_yaw",enemy.getYHeadRot());
                row.put("native_perception_owned",com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.perceptionOwned(enemy));
                row.put("native_perception_can_see_owner",com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p));
                row.put("native_perception_blocks_target",com.huntersandgates.monster.intelligence.NativePerceptionGate.blocksTarget(enemy));
                if(net.neoforged.fml.ModList.get().isLoaded("epicfight")){
                    var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(enemy,yesman.epicfight.world.capabilities.entitypatch.mob.ZombiePatch.class);
                    if(patch!=null){var player=patch.getServerAnimator().getPlayerFor(null);var animation=player.getAnimation().get();
                        float nativeElapsed=player.getElapsedTime();row.put("native_animation",player.getAnimation().toString());row.put("native_animation_type",animation.getClass().getName());row.put("native_animation_elapsed",Float.isFinite(nativeElapsed)?nativeElapsed:Float.toString(nativeElapsed));
                    }
                }
                check(enemy.goalSelector.getAvailableGoals().size()<=32,"Original native goal observation stays bounded");
                row.put("goals",enemy.goalSelector.getAvailableGoals().stream().map(g->Map.of("type",g.getGoal().getClass().getName(),"running",g.isRunning(),"clock",g.getGoal() instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal?((com.huntersandgates.mixin.RangedMeleeGoalAccess)g.getGoal()).huntersgates$meleeRemaining():-1)).toList());
                var existing=runtimeObservation(p);existing.ifPresent(observation->row.put("actual_runtime",observation));
                if(receipts.isEmpty()&&existing.isPresent())s.report.put("melee_default_runtime_present_before_payment",true);nativeSamples.add(row);}
            check(p.isAlive()&&!p.isNoGravity()&&!p.noPhysics&&!p.isInvulnerable()&&(phase==3||enemy.isAlive())&&!enemy.isNoAi()&&!enemy.isNoGravity()&&!enemy.noPhysics&&!enemy.isInvulnerable(),"Both original melee bodies retain real native physics/AI/vulnerability");
            check(phase==3&&!enemy.isAlive()||enemy.getTarget()==p,"Original actual native hostile target must remain this owner");
            if(phase==3){ordinaryMastery();return;}
            if(phase==0){
                check(ticks<180,"Actual native melee approach must expose a perceivable original attack before its bounded deadline");
                if(receipts.isEmpty()){approachOrdinarily();return;}
                // The initial wind-up is bounded by four ticks, but the last
                // authored contact can fall as late as the eighth frame.
                check(p.getHealth()==startingHealth&&originalIncoming==0,"No original melee hit through the full native contact window");
                if(s.server.getTickCount()-paidAt<8||enemy.tickCount-enemyAtPayment<8)return;
                s.report.put("melee_enemy_ticks_after_payment",enemy.tickCount-enemyAtPayment);
                s.report.put("melee_server_ticks_after_payment",s.server.getTickCount()-paidAt);
                s.report.put("melee_positive_incoming",originalIncoming);
                check(receipts.size()==1&&recovery>0&&actualClock>=0&&actualClock<=4&&p.getHealth()==startingHealth&&enemy.tickCount-enemyStarted>=5,"One real paid defense must escape actual native melee preparation without suppressing native opponent ticks");
                var movement=RangedCombatRuntime.current(p).orElseThrow().observation().lastMovement();
                check(movement!=null&&movement.moved()&&movement.result().equals("CURRENT")&&movement.originalThreatSources().contains(enemy.getUUID())
                        &&p.position().distanceToSqr(paidOrigin)>.25,"Actual original melee source must appear in the genuinely moved paid native escape");
                s.report.put("melee_paid_native_mana",receipts.getFirst().paidAmount());s.report.put("melee_paid_native_debit",startingMana-HunterMana.current(p));s.report.put("melee_actual_displacement",p.position().distanceTo(paidOrigin));
                s.report.put("melee_original_attack_clock",actualClock);s.report.put("melee_original_recovery",recovery);s.report.put("melee_actual_paid_movement",movement);
                s.report.put("melee_actual_native_enemy_ticks",enemy.tickCount-enemyStarted);s.report.put("melee_positive_no_native_health_loss",true);
                watch.close();automatic(false);phase=1;phaseAt=ticks;return;
            }
            if(phase==1){
                check(ticks-phaseAt<100,"Original native recovery must expire normally before disabled-defense control");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates",receipts.getFirst().ability().id())>0)return;
                check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Original paid escape source must retire before native melee negative control");
                negativeHealth=p.getHealth();negativeMana=HunterMana.current(p);negativeIncoming=originalIncoming;phaseAt=ticks;phase=2;return;
            }
            check(ticks-phaseAt<180,"Same real active native melee opponent must be able to damage undefended original owner");
            if(p.getHealth()>=negativeHealth){approachOrdinarily();return;}
            check(originalIncoming>negativeIncoming&&!RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge()&&HunterMana.current(p)==negativeMana&&receipts.size()==1,
                    "Disabled defense takes actual original opponent damage without a new debit/source/immunity");
            s.report.put("melee_disabled_actual_health_lost",negativeHealth-p.getHealth());s.report.put("melee_disabled_original_incoming_events",originalIncoming-negativeIncoming);
            automatic(true);s.report.put("melee_original_automatic_preference_restored",true);s.report.put("melee_disabled_no_payment_or_free_defense",true);s.report.put("melee_original_ai_physics_and_damage_preserved",true);
            noOutcomeObserver();ordinaryBefore=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow().families().get("sans");ordinaryTargetHealth=enemy.getHealth();
            check(ordinaryBefore!=null&&!enemy.getPersistentData().getBoolean("huntersgates_mastery_farm"),"Controlled ordinary mastery regression must use the actual existing native portfolio and a non-trial target");
            // The preserved5200 reopened run paid one AUTO-colored attack,
            // then waited despite changing original target motion. This
            // mastery-owner component deliberately chooses an already learned
            // unconditional color; all real collision/payment checks remain.
            ordinaryBoneSettings(false);
            watch=NativeCastCommits.observe(p,200,receipt->{if(receipt.ability()==PowerCatalog.get().abilities().get("bone_barrage")){
                ordinaryPaid+=receipt.paidAmount();check(ordinaryMana-HunterMana.current(p)==receipt.paidAmount(),"Ordinary unobserved attack still pays its original native mana before effects");
            }}).orElseThrow();phaseAt=ticks;phase=3;
        }
        void noOutcomeObserver()throws Exception{
            var field=FamilyDamageObservations.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            check(!((Map<?,?>)field.get(null)).containsKey(s.player.p),"Ordinary progression proof must not install an optional native damage observer");
        }
        void ordinaryMastery()throws Exception{
            var p=s.player.p;noOutcomeObserver();check(ticks-phaseAt<180,"An ordinary paid native outcome must reach the existing mastery owner without an optional watch");
            if(ordinarySource!=null&&!ordinarySource.isRemoved()&&ordinaryFrames.size()<16){
                var frame=ordinarySource.frame().orElse(null);
                if(frame!=null&&!frame.nodes().isEmpty()){
                    check(ordinarySource.ownedBy(p)&&ordinarySource.fundedActive()&&ordinarySource.leaseValid()
                                    &&frame.nodes().stream().allMatch(node->node.color()==RangedBoneProgram.Color.WHITE),
                            "The actual original paid body must publish its selected White primitives before useful native damage");
                    ordinaryFrames.add(Map.of("native_tick",s.server.getTickCount(),"source",ordinarySource.getUUID(),"revision",frame.revision(),
                            "anchor",frame.anchor(),"nodes",frame.nodes(),"original_target",enemy.getUUID(),"target_position",enemy.position(),"target_health",enemy.getHealth()));
                }
            }
            var now=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow().families().get("sans");
            if(enemy.getHealth()<ordinaryTargetHealth&&now.lastOutcomeTick()>ordinaryBefore.lastOutcomeTick()&&!now.evidence().equals(ordinaryBefore.evidence())){
                check(ordinaryPaid>0&&!ordinaryFrames.isEmpty()&&ordinaryFrames.stream().anyMatch(row->((List<?>)row.get("nodes")).stream().anyMatch(node->!((RangedBoneFrame.Node)node).charging())),
                        "Ordinary useful mastery must follow actual native payment and the original fired White primitive");
                s.report.put("ordinary_mastery_no_optional_observer",true);s.report.put("ordinary_mastery_actual_health_lost",ordinaryTargetHealth-enemy.getHealth());s.report.put("ordinary_mastery_paid_native_mana",ordinaryPaid);
                s.report.put("ordinary_mastery_before_tick",ordinaryBefore.lastOutcomeTick());s.report.put("ordinary_mastery_after_tick",now.lastOutcomeTick());
                s.report.put("ordinary_mastery_original_evidence_changed",true);ordinaryBoneSettings(true);watch.close();enemy.discard();s.finish();return;
            }
            if(ordinaryPaid>0||ticks%10!=0)return;
            var aim=enemy.getEyePosition().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            var ability=PowerCatalog.get().abilities().get("bone_barrage");check(HunterSkills.hasLearned(p,ability.name()),"Ordinary source must already be natively learned");ordinaryMana=HunterMana.current(p);HunterAbilityRegistry.cast(p,ability.name());
            if(ordinaryPaid>0){
                var sources=p.serverLevel().getEntitiesOfClass(RangedBoneController.class,p.getBoundingBox().inflate(128),source->source.ownedBy(p));
                check(sources.size()==1,"One actual paid ordinary Bone input must retain its original native source");ordinarySource=sources.getFirst();ordinaryCastAt=s.server.getTickCount();
                s.report.put("ordinary_mastery_original_source",ordinarySource.getUUID());s.report.put("ordinary_mastery_original_cast_tick",ordinaryCastAt);
            }
        }
    }
    private static final class JobJourney {
        static final int LIVE_ENEMY_LIMIT=64,ORIGINAL_ENEMY_RECORD_LIMIT=256,CLASS_SHOT_SPACING=12;
        static final String NATIVE_BASIC="Flame Weaving";
        final Scenario s;final List<Map<String,Object>> trace=new ArrayList<>();
        int ticks,entryAt,trialAt,claimAt,sequence;boolean entered,questComplete,ordinaryControlsStarted;
        final Set<UUID> nativeEnemies=new HashSet<>();int paidHits;double paidDamage;
        record OriginalJobBody(net.minecraft.world.entity.Mob body,ServerPlayer actor,
                net.minecraft.server.level.ServerLevel level,int firstObservedTick){}
        final Map<UUID,OriginalJobBody> originalJobBodies=new HashMap<>();
        final List<Map<String,Object>> originalBodyCaptures=new ArrayList<>();
        final Set<UUID> rangedSupplementTargets=new HashSet<>();
        final Set<UUID> supplementDiagnosticBodies=new HashSet<>();
        final List<Map<String,Object>> supplementDiagnostics=new ArrayList<>();
        final Set<String> chambers=new LinkedHashSet<>();final Map<String,List<UUID>> chamberEnemies=new LinkedHashMap<>();
        NativeJobDamageProbe damage;
        net.minecraft.server.level.ServerLevel watchedWorld;UUID watchedSession;
        final List<Map<String,Object>> classOutcomes=new ArrayList<>();
        final List<Map<String,Object>> contacts=new ArrayList<>();
        UUID basicIntent;int omittedContacts;
        NativeRangedManifestationProbe manifestation;
        boolean claimCustodyRetired;RangedPlayerSessions.Ready claimCustodyBefore;
        BlockPos breaking,doorway;int breakingAt;boolean breakStopped;float miningHealth;
        final ArrayDeque<BlockPos> walkingRoute=new ArrayDeque<>();UUID walkingTarget;int walkingRouteAt;
        Vec3 lastOpenShot;
        int lastOpenTick,repositionSteps,aimHeld,aimTicks,aimReady,aimFired;
        boolean holdOpenShot(ServerPlayer p,net.minecraft.world.entity.Mob nearest,List<net.minecraft.world.entity.Mob> bodies) {
            if(breaking!=null||doorway!=null||!p.onGround()||p.isUsingItem()||!nearest.isAlive()
                    ||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return false;
            int remaining=Math.max(0,CLASS_SHOT_SPACING-(ticks-lastClassShot));
            if(!NativeJobWalkPlanner.settleAim(p.distanceToSqr(nearest),nearest instanceof net.minecraft.world.entity.monster.RangedAttackMob,p.hurtTime>0,
                    remaining,aimHeld,nearest.invulnerableTime)||!clearObservedClassShot(p,nearest,bodies))return false;
            for(var body:bodies)if(body instanceof net.minecraft.world.entity.monster.RangedAttackMob
                    &&body.getTarget()==p&&PowerCombat.hasLoadedLineOfSight(p,body))return false;
            return true;
        }
        net.minecraft.resources.ResourceKey<Level> walkingWorld;
        final List<Map<String,Object>> doorwayInputs=new ArrayList<>();
        final List<Map<String,Object>> walkStartPlans=new ArrayList<>();
        final List<Map<String,Object>> miningInterruptions=new ArrayList<>();
        final List<Map<String,Object>> classCastInputs=new ArrayList<>(),retreatInputs=new ArrayList<>(),focusInputs=new ArrayList<>(),basicInputs=new ArrayList<>(),domainInputs=new ArrayList<>();
        final List<Map<String,Object>> crowdEscapeInputs=new ArrayList<>();Vec3 crowdEscapeHeading;int crowdEscapeAt;
        final List<Map<String,Object>> crowdPassageInputs=new ArrayList<>();CrowdPassageState crowdPassageState;int crowdPassageSequence;
        int crowdGreedyInspected;List<Vec3> crowdGreedyHeadings=List.of();List<Boolean> crowdGreedyFirstClear=List.of();
        List<NativeJobWalkPlanner.GreedyRay> crowdGreedyRays=List.of();
        final List<Map<String,Object>> walkDecisions=new ArrayList<>();
        List<Map<String,Object>> walkCandidates;String walkPlanner="none";
        Map<String,Object> crowdDirectionDecision;
        double walkSelectedTravel;boolean walkReusedGoal;
        int nextWalkObservation,walkObservationBytes,walkDecisionCount;
        final Map<net.minecraft.resources.ResourceKey<Level>,Long> domainDeadlines=new HashMap<>();
        UUID offensiveFocus,movementThreat;
        int nativeBasicSlot,nextDomain;
        final NativeJobWalkPlanner.Footwork footwork=new NativeJobWalkPlanner.Footwork();
        Vec3 retreatGoal,retreatHeading;int retreatAt,lastClassShot=-CLASS_SHOT_SPACING,nextClassShot;
        final List<Map<String,Object>> blockInputs=new ArrayList<>();
        JobJourney(Scenario s){
            this.s=s;ordinaryControlsStarted=!s.stage.equals("adopted");s.report.put("native_job_observations",trace);s.report.put("native_job_original_block_inputs",blockInputs);
            s.report.put("native_job_original_doorway_inputs",doorwayInputs);
            if(s.stage.equals("adopted"))s.report.put("native_job_original_post_damage",contacts);
            s.report.put("native_job_mining_preemption","current_original_visible_hostile_before_continuation");
            s.report.put("native_job_original_mining_interruptions",miningInterruptions);
            s.report.put("native_job_input_controller","loaded_local_walk_retained_native_doorway_visible_cast");
            s.report.put("native_job_walk_start_controller","actual_supported_pose_to_clear_first_center");
            s.report.put("native_job_walk_start_plans",walkStartPlans);
            s.report.put("native_job_original_class_cast_inputs",classCastInputs);s.report.put("native_job_retained_retreat_inputs",retreatInputs);
            s.report.put("native_job_offensive_target_controller","retained_unobstructed_ranged_then_observed_frontline");
            s.report.put("native_job_original_focus_inputs",focusInputs);
            s.report.put("native_job_original_basic_inputs",basicInputs);
            s.report.put("native_job_domain_input_controller","observed_effective_domains_full_lifetime_nonoverlap");
            s.report.put("native_job_original_domain_inputs",domainInputs);
            s.report.put("native_job_live_enemy_scan_limit",LIVE_ENEMY_LIMIT);s.report.put("native_job_cumulative_enemy_record_limit",ORIGINAL_ENEMY_RECORD_LIMIT);
            s.report.put("native_job_class_shot_spacing",CLASS_SHOT_SPACING);
            s.report.put("native_job_input_strategy","paid_opening_melee_control_once_per_attacking_ranged_then_free_native_basic");
            s.report.put("native_job_ranged_supplement_controller","one_paid_input_per_original_attacking_ranged_body");
            s.report.put("native_job_ranged_supplement_limit_per_body",1);
            s.report.put("native_job_ranged_supplement_maximum_distance",18);
            s.report.put("native_job_ranged_supplement_refusals",supplementDiagnostics);
            s.report.put("native_job_original_body_capture_controller","first_current_native_ticking_body_never_rebind");
            s.report.put("native_job_original_body_captures",originalBodyCaptures);
            s.report.put("native_job_projectile_budget_controller","original_ready_effective_domain_quote");
            s.report.put("native_job_retreat_controller","current_supported_continuous_tangent");
            s.report.put("native_job_crowd_escape_controller","original_supported_input_increases_observed_clearance");
            s.report.put("native_job_crowd_escape_inputs",crowdEscapeInputs);
            s.report.put("native_job_crowd_passage_controller","null_or_single_step_fixed_floor_eight_tick_native_prefix");
            s.report.put("native_job_crowd_passage_inputs",crowdPassageInputs);
            s.report.put("native_job_walk_decision_observations",walkDecisions);
            s.report.put("native_job_walk_decision_limits",Map.of("rows",12,"bodies_per_row",LIVE_ENEMY_LIMIT,
                    "candidate_directions",16,"route_prefix_cells",32,"serialized_bytes",196_608,"sample_spacing_ticks",20,"retention","latest_sampled_decisions"));
            s.report.put("native_job_original_class_paid_outcomes",classOutcomes);int empty=-1;
            for(int slot=0;slot<9;slot++)if(s.player.p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
            check(empty>=0,"Original native inventory must offer an actually empty hand for weaponless qualification");
            s.player.p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));
            check(s.player.p.getMainHandItem().isEmpty(),"Normal native hotbar input must select the real empty hand without changing owned items");s.report.put("native_job_weaponless",true);
            trace.add(Map.of("tick",s.server.getTickCount(),"points",net.solocraft.util.JobChangeQuestManager.advancementPoints(s.player.p),
                    "world",s.player.p.level().dimension().location().toString(),"hp",s.player.p.getHealth(),"mp",HunterMana.current(s.player.p)));
        }
        void tick()throws Exception{
            ticks++;check(ticks<5000,"Separate original native Job Change path exceeded its bounded challenge");s.player.acknowledge();var p=s.player.p;
            if(!p.getMainHandItem().isEmpty()){
                int empty=-1;for(int slot=0;slot<9;slot++)if(p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
                check(empty>=0,"An actual empty native hotbar slot is required; ordinary collected loot is never erased");
                p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));
            }
            check(p.getMainHandItem().isEmpty(),"Weaponless native Job Change cannot depend on a held weapon");
            check(p.isAlive()&&!p.isRemoved()&&!p.getAbilities().instabuild&&!p.getAbilities().invulnerable&&!p.noPhysics,"Original native job actor must remain an ordinary living survival body");
            if(ordinaryControlsStarted&&p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext()){
                s.report.put("native_job_embedded_body",Map.of("native_tick",s.server.getTickCount(),"position",p.position(),"bounds",p.getBoundingBox(),"velocity",p.getDeltaMovement()));
                throw new AssertionError("Original native body became embedded in actual blocks; preserve native movement and damage evidence");
            }
            if(PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p)&&p.getDeltaMovement().y<=.01)p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),true));
            var ready=RangedPlayerSessions.ready(p).orElse(null);
            if(s.stage.equals("adopted")){
                check(ready==null&&RangedJobTrial.trialSkills(p).isEmpty()&&!com.huntersandgates.progression.PowerProgression.owns(p,"sans"),"Ordinary pre-Job combat cannot borrow Sans custody or trial skills");
                if(watchedWorld!=p.serverLevel()||!PowerCombat.isCurrentSession(p,watchedSession)){
                    if(damage!=null)damage.close();damage=null;watchedWorld=p.serverLevel();watchedSession=PowerCombat.castSession(p);
                }
                if(damage==null)damage=NativeJobDamageProbe.open(p,
                        ()->p.isAlive()&&p.serverLevel()==watchedWorld&&PowerCombat.isCurrentSession(p,watchedSession),
                        target->target instanceof net.minecraft.world.entity.Mob&&nativeEnemies.contains(target.getUUID()),fact->{
                            if(fact.kind()!=com.huntersandgates.families.sans.JudgmentTrialEvidence.Kind.DAMAGE)return;
                            check(com.huntersandgates.classes.HunterClassAccess.role(p).orElseThrow().permits(fact.ability()),"Only actual ordinary class outcomes can fund native quest proof");
                            paidHits++;paidDamage+=fact.amount();if(classOutcomes.size()<512)classOutcomes.add(Map.of("event",fact.event(),"target",fact.target(),"ability",fact.ability(),"actual",fact.amount(),"native_tick",s.server.getTickCount()));
                        });
                check(damage.tick(),"Original native paid outcome observer must remain attached to the actual class body");
            }
            if(ticks%20==0&&trace.size()<256){var row=new LinkedHashMap<String,Object>();row.put("tick",s.server.getTickCount());row.put("world",p.level().dimension().location().toString());row.put("player_ticks",p.tickCount);
                row.put("position",p.position());row.put("hp",p.getHealth());row.put("mp",HunterMana.current(p));row.put("points",net.solocraft.util.JobChangeQuestManager.advancementPoints(p));row.put("required",net.solocraft.util.JobChangeQuestManager.requiredPoints(p));
                row.put("maximum_hp",p.getMaxHealth());row.put("native_vitality",state(p).Vitality);row.put("native_agility",state(p).Speed);row.put("native_perception",state(p).perception);row.put("native_durability",state(p).Durability);
                row.put("native_job_dungeon",net.solocraft.util.JobChangeQuestManager.isDungeonActive(p));
                row.put("native_job_advancement",net.solocraft.util.JobChangeQuestManager.isAdvancementActive(p));
                row.put("selection",net.solocraft.util.JobChangeQuestManager.isSelectionPending(p));row.put("paid_hits",paidHits);row.put("paid_damage",paidDamage);row.put("trial",RangedJobTrial.observe(p).orElse(null));
                row.put("on_ground",p.onGround());row.put("no_gravity",p.isNoGravity());row.put("invulnerable",p.isInvulnerable());row.put("no_physics",p.noPhysics);row.put("mining",breaking==null?"":breaking.toShortString());
                row.put("native_feedback",List.copyOf(s.player.feedback));row.put("native_sprinting",p.isSprinting());
            row.put("native_food",p.getFoodData().getFoodLevel());
            row.put("native_saturation",p.getFoodData().getSaturationLevel());
                row.put("native_mana_refresh_remaining",CooldownManager.getRemainingTicks(p,"mana_refresh"));
                row.put("native_ready_current",ready!=null&&ready.current(p));row.put("native_listener_owns_body",p.connection.player==p);
                var sampledTargets=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(96),
                        m->nativeEnemies.contains(m.getUUID())).stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(8).toList();
                // Read only the actual pinned SLR flags on the same bounded sample.
                // Neither a paid hit nor zero HP is proof of native quest credit.
                row.put("native_job_marked_targets",sampledTargets.stream()
                        .filter(m->m.getPersistentData().getBoolean("slr_job_change_advancement_knight")
                                &&net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,m))
                        .map(m->m.getStringUUID()).toList());
                row.put("native_job_credited_targets",sampledTargets.stream()
                        .filter(m->m.getPersistentData().getBoolean("slr_job_change_advancement_point_credited"))
                        .map(m->m.getStringUUID()).toList());
                row.put("native_targets",sampledTargets.stream()
                        .map(m->Map.of("id",m.getUUID().toString(),"type",m.getType().toString(),"hp",m.getHealth(),"position",m.position(),"no_ai",m.isNoAi(),"invulnerable",m.isInvulnerable(),"native_los",p.hasLineOfSight(m),"target_owner",m.getTarget()==p,"native_ticks",m.tickCount,"entity_ticking_chunk",p.serverLevel().isPositionEntityTicking(m.blockPosition()))).toList());trace.add(row);}
            if(s.stage.equals("adopted")){nativeQuest(p,ready);return;}
            check(s.stage.equals("reopened"),"Only original adopted/reopened native job phases");
            if(!questComplete){
                check(net.solocraft.util.JobChangeQuestManager.isSelectionPending(p)&&net.solocraft.util.JobChangeQuestManager.advancementPoints(p)>=net.solocraft.util.JobChangeQuestManager.requiredPoints(p)
                        &&state(p).JOB==0&&!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p),"Original earned native prerequisites must persist, without a new chamber certificate or premature job");
                questComplete=true;s.report.put("native_job_original_eligibility_reopened",true);
            }
            if(trialAt==0){
                check(p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)&&p.onGround()&&!p.isNoGravity(),"Ordinary supported native body required before replacement trial");
                var result=RangedJobTrial.enter(p);s.report.put("native_job_trial_entry",result);check(RangedJobTrial.observe(p).isPresent(),"Actual original eligible owner must reserve replacement trial");trialAt=ticks;return;
            }
            var trial=RangedJobTrial.observe(p).orElse(null);
            if(trial!=null){
                if(!trial.step().equals("COMBAT"))return;
                check(ready!=null&&ready.current(p)&&baselineLearned(p),"Actual arena requires fresh native custody and original periodic temporary learning");
                if(!s.report.containsKey("initial_ready_tick")){
                    s.report.put("initial_ready_tick",ticks);String hash=journal(p).getString("archive_sha256");check(hash.matches("[0-9a-f]{64}"),"Original trial native custody archive required");s.report.put("archive_sha256",hash);
                    s.report.put("native_job_trial_loan_original_class",com.huntersandgates.integration.NativeHunterAccess.hunterClass(p).toString());
                }
                chambers.add(trial.chamber());chamberEnemies.putIfAbsent(trial.chamber(),trial.originalEnemies());
                var enemies=trial.originalEnemies().stream().map(p.serverLevel()::getEntity).filter(e->e instanceof net.minecraft.world.entity.Mob m&&m.isAlive()).map(e->(net.minecraft.world.entity.Mob)e).toList();
                check(!p.isNoGravity()&&!p.isInvulnerable()&&enemies.stream().allMatch(e->!e.isNoAi()&&!e.isNoGravity()&&!e.noPhysics&&!e.isInvulnerable()),"Original authored chamber and player bodies retain normal native AI/gravity/collision/damage");
                if(enemies.isEmpty())return;var target=enemies.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow();move(p,target,false);
                if((trial.chamber().equals("GRAVITY")||trial.chamber().equals("COMBINED"))&&!trial.gravity()){cast(p,"sans_soul_grip");return;}
                if((trial.chamber().equals("EVASION")||trial.chamber().equals("COMBINED"))&&!trial.evasion())return;
                if((trial.chamber().equals("GASTER")||trial.chamber().equals("COMBINED"))&&!trial.gaster()){cast(p,"gaster_blaster");return;}
                cast(p,"bone_barrage");if(trial.chamber().equals("GUARDIAN"))cast(p,"gaster_blaster");return;
            }
            if(claimAt!=0){finishNativeClaim(p);return;}
            if(ready==null)return;
            check(p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)&&RangedJobTrial.certified(p),"All six actual chambers and durable return must precede original native claim");
            if(!claimCustodyRetired){
                claimCustodyBefore=ready;
                try(var held=PowerCombat.retireFamilySession(p,PowerFamily.SANS).orElseThrow()){
                    check(!claimCustodyBefore.current(p)&&!RangedJobTrial.certified(p)&&!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p),
                            "A real completed certificate cannot bypass retired original native actor custody");
                }
                claimCustodyRetired=true;s.report.put("native_job_completed_certificate_rejected_during_custody_retirement",true);return;
            }
            if(claimAt==0){
                check(ready!=claimCustodyBefore&&ready.current(p)&&!claimCustodyBefore.current(p),"Original actual saved actor must reacquire fresh opaque native custody before claim");
                s.report.put("native_job_actual_claim_after_fresh_custody",true);
                check(com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p),"Original native claim must accept genuine completed chamber custody");
                check(!HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(RangedFlightRules.ROOT).name()),"Temporary arena roots cannot pregrant the completed-Job Flight root");
                for(var utility:RangedUtilityRules.Mode.values())check(!HunterSkills.hasLearned(p,utility.name)
                                &&!com.huntersandgates.platform.PowerEvolution.canUse(p,PowerCatalog.get().abilities().get(utility.root)),
                        "Temporary arena roots cannot pregrant or authorize a completed-Job utility");
                s.report.put("native_job_preclaim_learned",List.copyOf(HunterSkills.learned(p)));
                net.solocraft.util.JobChangeQuestManager.selectVessel(p,net.solocraft.api.vessel.Vessel.Kind.MONARCH.legacyType(),com.huntersandgates.families.sans.JudgmentNativeAccess.SOUL_WARDEN.toString());claimAt=ticks;return;
            }
        }
        void finishNativeClaim(ServerPlayer p)throws Exception{
            check(net.solocraft.api.vessel.VesselRegistry.of(p).orElse(null)==com.huntersandgates.families.sans.JudgmentNativeAccess.definition()
                    &&state(p).JOB>0&&net.solocraft.util.JobChangeQuestManager.isFinished(p),"Original native selection, assignment and quest finish must issue the real stable job");
            check(RangedJobTrial.completedNativeJob(p)&&RangedJobTrial.trialSkills(p).isEmpty()&&!RangedJobTrial.pendingReturn(p),"Finished native Job owns its durable returned proof, without a temporary arena grant");
            check(!com.huntersandgates.families.sans.SansQualification.trueAuthority(p),"Job Change cannot issue Last Judgment Authority");
            check(chambers.equals(Set.of("GASTER","BONES","GRAVITY","EVASION","COMBINED","GUARDIAN")),"Every actual original replacement chamber must be observed, not inferred from a copied certificate");
            s.report.put("native_job_six_real_chambers",true);s.report.put("native_job_original_selection_and_finish",true);s.report.put("native_job_no_authority_grant",true);
            s.report.put("native_job_actual_chambers",chambers);s.report.put("native_job_original_chamber_enemies",chamberEnemies);
            s.report.put("native_job_actual_identity",state(p).vesselIdentity);s.report.put("native_job_actual_job",state(p).JOB);
            s.report.put("native_job_completed_native_proof",true);s.report.put("native_job_temporary_loan_revoked",true);
            var flight=PowerCatalog.get().abilities().get(RangedFlightRules.ROOT);
            if(!HunterSkills.hasLearned(p,flight.name())){check(ticks-claimAt<100,"Only original periodic learning may supply Flight after the actual native Job claim");return;}
            check(com.huntersandgates.platform.PowerEvolution.canUse(p,flight),"Normally learned Flight still needs its actual completed native Job owner");
            for(var utility:RangedUtilityRules.Mode.values()){
                if(!HunterSkills.hasLearned(p,utility.name)){check(ticks-claimAt<100,"Only original periodic learning may supply utilities after the actual native Job claim");return;}
                var ability=PowerCatalog.get().abilities().get(utility.root);
                check(ability!=null&&ability.name().equals(utility.name)&&com.huntersandgates.platform.PowerEvolution.canUse(p,ability),
                        "Normally learned utility roots still require their exact registered definition and completed native Job owner");
            }
            s.report.put("native_job_postclaim_learned",List.copyOf(HunterSkills.learned(p)));
            s.report.put("native_job_flight_root",RangedFlightRules.ROOT);s.report.put("native_job_flight_original_periodic_owner",true);
            s.report.put("native_job_utility_roots",Map.of(RangedUtilityRules.EYE,RangedUtilityRules.Mode.EYE.name,
                    RangedUtilityRules.BREAK_FREE,RangedUtilityRules.Mode.BREAK_FREE.name));
            s.report.put("native_job_utilities_completed_native_job",true);s.report.put("native_job_utilities_original_periodic_owner",true);
            if(manifestation==null){if(damage!=null){damage.close();damage=null;}manifestation=NativeRangedManifestationProbe.start(p,s.report);}
            if(manifestation.tick())finish();
        }
        boolean baselineLearned(ServerPlayer p){return List.of("gaster_blaster","bone_barrage","shortcut","sans_soul_grip","sans_emergency_shortcut").stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name()));}
        void nativeQuest(ServerPlayer p,RangedPlayerSessions.Ready ready)throws Exception{
            if(!entered){
                if(!List.of("fire_1","fire_2","ice_1","ice_2","wind_1","earth_1").stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())))return;
                check(state(p).JOB==0&&!RangedJobTrial.certified(p),"Normal learning is not earned Job Change");
                equipNativeBasic(p);
                int level=p.serverLevel().getGameRules().getInt(net.solocraft.init.SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL);
                // The same public native eligibility owner used by normal
                // level progression, never forceTriggerQuest/operator tags.
                net.solocraft.util.JobChangeQuestManager.unlockIfEligible(p.serverLevel(),p,level);
                check(net.solocraft.util.JobChangeQuestManager.isVisible(p),"Original real native quest must become visible at its actual configured threshold");
                check(net.solocraft.procedures.JobChangeQuestEntryProcedure.execute(p.serverLevel(),p),"Actual original native quest UI entry must admit its real run");
                entered=true;entryAt=ticks;s.report.put("native_job_original_entry",true);return;
            }
            if(net.solocraft.util.JobChangeQuestManager.isSelectionPending(p)){
                check(net.solocraft.util.JobChangeQuestManager.advancementPoints(p)>=net.solocraft.util.JobChangeQuestManager.requiredPoints(p)&&paidHits>0&&paidDamage>0,"Only real original boss/advancement combat can earn native points and pending selection");
                if(!p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)){
                    var exits=p.serverLevel().getEntitiesOfClass(net.solocraft.entity.Portal12Entity.class,p.getBoundingBox().inflate(96),e->e.isAlive());
                    check(!exits.isEmpty(),"Original successful native quest must retain its real return portal");var portal=exits.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow();move(p,portal,true);
                    if(p.distanceToSqr(portal)<9)p.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createInteractionPacket(portal,false,net.minecraft.world.InteractionHand.MAIN_HAND));return;
                }
                if(!p.onGround())return;
                check(!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p)&&!RangedJobTrial.certified(p)&&state(p).JOB==0,"Earned native quest points still cannot bypass six replacement chambers");
                s.report.put("native_job_original_quest_points",net.solocraft.util.JobChangeQuestManager.advancementPoints(p));s.report.put("native_job_original_required_points",net.solocraft.util.JobChangeQuestManager.requiredPoints(p));
                s.report.put("native_job_actual_paid_hits",paidHits);s.report.put("native_job_actual_paid_damage",paidDamage);s.report.put("native_job_original_quest_defeated",true);s.report.put("native_job_original_return_portal",true);s.report.put("native_job_no_premature_claim",true);
                s.report.put("native_job_original_enemy_ids",nativeEnemies);
                s.report.put("native_job_prejob_has_no_sans_custody",ready==null&&RangedJobTrial.trialSkills(p).isEmpty());finish();return;
            }
            var mobs=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(96),m->m.isAlive()
                    &&net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,m)&&!(m instanceof net.solocraft.entity.Portal12Entity)
                    &&!(m instanceof net.solocraft.entity.PortalJobChangeEntity)&&!(m instanceof net.solocraft.entity.SpawnerPortalEntity)
                    &&!(m instanceof net.solocraft.entity.IgrisDeadBodyEntity));
            check(mobs.size()<=LIVE_ENEMY_LIMIT,"Original native quest observation remains bounded");
            for(var mob:mobs){
                nativeEnemies.add(mob.getUUID());
                // Native entry can expose unticked template bodies before its
                // chunk unload/reload settles. Bind the first current ticking
                // physical body, retaining the raw UUID history above. Once
                // bound, a copied UUID/tag or later replacement never rebinds it.
                if(mob.tickCount>0&&!mob.isRemoved()&&mob.level()==p.serverLevel()
                        &&p.serverLevel().getEntity(mob.getUUID())==mob
                        &&p.serverLevel().isPositionEntityTicking(mob.blockPosition()))
                    originalJobBodies.computeIfAbsent(mob.getUUID(),ignored->{
                        check(originalBodyCaptures.size()<ORIGINAL_ENEMY_RECORD_LIMIT,"Original physical body capture remains bounded");
                        var original=new OriginalJobBody(mob,p,p.serverLevel(),s.server.getTickCount());
                        originalBodyCaptures.add(Map.ofEntries(
                                Map.entry("target",mob.getUUID()),Map.entry("actor",p.getUUID()),
                                Map.entry("world",p.serverLevel().dimension().location().toString()),
                                Map.entry("native_tick",original.firstObservedTick()),Map.entry("body_native_ticks",mob.tickCount),
                                Map.entry("native_entity_id",mob.getId()),Map.entry("current_loaded_original_body",true),
                                Map.entry("entity_ticking_chunk",true),Map.entry("native_active_attempt",true),
                                Map.entry("alive",mob.isAlive()),Map.entry("removed",mob.isRemoved())));
                        return original;
                    });
            }
            // The pinned original template owns55 knights+Igris before the
            // separate50-kill advancement phase. Keep the original64 live
            // scan guard; cumulative identity history has its own finite cap.
            check(nativeEnemies.size()<=ORIGINAL_ENEMY_RECORD_LIMIT,"Original two-phase native enemy identity history exceeded its finite recording budget");
            if(ticks%20==0)s.report.put("native_job_last_live_original_bodies",mobs.stream().map(m->Map.of(
                    "id",m.getUUID(),"type",m.getType().toString(),"health",m.getHealth(),"position",m.position(),
                    "native_ranged",m instanceof net.minecraft.world.entity.monster.RangedAttackMob,"native_target_owner",m.getTarget()==p,
                    "current_ray",clearClassShot(p,m))).toList());
            if(mobs.isEmpty()){check(ticks-entryAt<800,"Original native quest must produce its real original enemies");return;}
            if(!ordinaryControlsStarted){
                check(ticks-entryAt<200,"Original native dungeon entry must supply its actual supported clear actor before normal controls");
                if(p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext()||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return;
                ordinaryControlsStarted=true;s.report.put("native_job_original_entry_body_ready_tick",s.server.getTickCount());
            }
            var nearest=mobs.stream().filter(p::hasLineOfSight).min(Comparator.comparingDouble(p::distanceToSqr))
                    .orElseGet(()->mobs.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow());
            movementThreat=nearest.getUUID();
            // In the original chamber only, keep a clear muzzle briefly
            // instead of strafing behind cover before deciding whether to
            // fire. All targeting, paid casts and cooldowns run below.
            boolean settled=holdOpenShot(p,nearest,mobs);
            if(settled){
                aimHeld++;aimTicks++;
                if(ticks-lastClassShot>=CLASS_SHOT_SPACING)aimReady++;
                s.report.put("native_job_open_shot",Map.of("held_ticks",aimTicks,"ready_ticks",aimReady,
                        "target",nearest.getUUID(),"tick",ticks,"consecutive",aimHeld));
            }else{
                aimHeld=0;
                move(p,nearest,false,mobs);
            }
            var target=offensiveTarget(p,mobs);
            if(breaking!=null||target==null||!clearObservedClassShot(p,target,mobs))return;
            lastOpenShot=p.position();lastOpenTick=ticks;
            aim(p,target);
            // Actual pre-Job Mage learning, normal registry debits and ordinary
            // physical footwork. No pre-Job Sans family or trial-loan grant.
            // The 5aca replay's native basic cools in9 ticks, sooner than our
            // unchanged12-tick input spacing. A paid fallback after that basic
            // was unreachable. Give an actually close, unrooted, unslowed
            // melee attacker one normal paid control opportunity first. Every
            // original attacking ranged body may also receive one supplemental
            // paid shot. The04cf original escaped its crowd but then died to
            // two active archers while this exception excluded every archer.
            // A genuinely unaffordable paid input waits for native recovery.
            // The free basic would restart mana_refresh40 in that same tick.
            // Re-evaluate the original paid admission on every input decision;
            // ordinary ineligible/cooling paths retain their free fallback.
            var area=domainBudget(p,nearest);
            boolean recoveryPause=classProjectile(p,target,mobs,nearest);
            boolean ranged=target instanceof net.minecraft.world.entity.monster.RangedAttackMob;
            boolean attacking=target.getTarget()==p;
            double distanceSquared=p.distanceToSqr(target);
            boolean cornered=!ranged && area.learned() && ChamberRetreat.cornered(p.getHealth(),p.getMaxHealth(),
                    attacking,distanceSquared,HunterMana.current(p),area.nativeQuote());
            boolean urgent=cornered||ChamberRetreat.urgentBasic(p.getHealth(),p.getMaxHealth(),ranged,attacking,distanceSquared);
            boolean resting=!urgent&&basicRespite.hold(ticks,area.learned(),HunterMana.current(p),
                    HunterMana.maximum(p),area.nativeQuote(),target.getHealth());
            // The 2f3764001 witness waited at 1.31/66.5 HP instead of
            // attempting a basic. Keep every area reserve and paid input check.
            if(resting){
                s.report.put("native_job_last_low_mana_rest",Map.of(
                        "native_tick",s.server.getTickCount(),"mana",HunterMana.current(p),
                        "native_quote",area.nativeQuote(),"native_refresh_remaining",
                        CooldownManager.getRemainingTicks(p,"mana_refresh"),"held_inputs",++heldLowMana));
            }else if(urgent){
                int count=basicInputs.size();
                nativeBasic(p,target,mobs);
                if(basicInputs.size()>count)s.report.put("native_job_last_critical_basic",Map.of(
                        "native_tick",s.server.getTickCount(),"hp",p.getHealth(),"max_hp",p.getMaxHealth(),
                        "target",target.getStringUUID(),"paid_wait",recoveryPause,
                        "cornered",cornered,"distance_squared",distanceSquared));
            }else if(recoveryPause)s.report.put("native_job_last_basic_withheld_for_recovery",
                    s.report.get("native_job_last_paid_input_recovery_pause"));
            else if(!paceBasic(p,target,mobs))nativeBasic(p,target,mobs);
            if(settled&&lastClassShot==ticks)s.report.put("native_job_open_shot_inputs",++aimFired);
            if(p.distanceToSqr(nearest)<25&&PowerCombat.hasLoadedLineOfSight(p,nearest)){
                if(domainInputs.isEmpty()&&nearest instanceof net.minecraft.world.entity.monster.RangedAttackMob){
                    if(openingGroupTick<0)openingGroupTick=ticks;
                    boolean secondThreat=mobs.stream().anyMatch(other->other!=nearest&&other.isAlive()
                            &&p.distanceToSqr(other)<25&&PowerCombat.hasLoadedLineOfSight(p,other));
                    if(ChamberRetreat.waitForOpeningGroup(ticks-openingGroupTick,p.getHealth(),p.getMaxHealth(),
                            true,p.distanceToSqr(nearest),secondThreat)){
                        s.report.put("native_job_last_opening_group_wait",Map.of("elapsed",ticks-openingGroupTick,
                                "native_tick",s.server.getTickCount(),"nearby",nearest.getUUID(),
                                "distance_squared",p.distanceToSqr(nearest),"health",p.getHealth(),"maximum",p.getMaxHealth()));
                        return;
                    }
                }
                classDomain(p,areaFocus(p,nearest,mobs));
            }
        }
        void equipNativeBasic(ServerPlayer p){
            var learned=List.copyOf(HunterSkills.learned(p));var originalSlots=new ArrayList<String>();
            for(int slot=1;slot<=16;slot++)originalSlots.add(net.solocraft.procedures.SkillSlotHelper.getSlot(state(p),slot));
            int index=net.solocraft.util.SkillListHelper.skills(p).indexOf(NATIVE_BASIC)+1;
            check(index>0&&index<=256&&HunterSkills.hasLearned(p,NATIVE_BASIC)&&net.solocraft.util.MageSpellProgression.canCastLearnedSkill(p,NATIVE_BASIC),
                    "The native basic input must use an actually learned original Mage skill, without a fixture grant");
            for(int slot=1;slot<=16;slot++)if(NATIVE_BASIC.equals(originalSlots.get(slot-1))){nativeBasicSlot=slot;break;}
            boolean alreadyEquipped=nativeBasicSlot!=0;double before=HunterMana.current(p);
            if(!alreadyEquipped){
                for(int slot=1;slot<=16;slot++)if(originalSlots.get(slot-1).isBlank()||originalSlots.get(slot-1).equals("empty")){nativeBasicSlot=slot;break;}
                check(nativeBasicSlot>0,"Ordinary native basic selection cannot overwrite an occupied skill slot");
                var at=p.blockPosition();int button=nativeBasicSlot<=8?nativeBasicSlot-1:nativeBasicSlot+7;
                net.solocraft.network.EquippedAbilitiesButtonMessage.handleButtonAction(p,button,at.getX(),at.getY(),at.getZ());
                check(p.containerMenu instanceof net.solocraft.world.inventory.UnlockedSkillsTab1Menu,
                        "The original equip button must open its actual native learned-skill selector");
                net.solocraft.network.UnlockedSkillsTab1ButtonMessage.handleButtonAction(p,0,at.getX(),at.getY(),at.getZ(),index);
                p.connection.handleContainerClose(new net.minecraft.network.protocol.game.ServerboundContainerClosePacket(p.containerMenu.containerId));
            }
            var actualSlots=new ArrayList<String>();
            for(int slot=1;slot<=16;slot++){
                var actual=net.solocraft.procedures.SkillSlotHelper.getSlot(state(p),slot);actualSlots.add(actual);
                check(slot==nativeBasicSlot?NATIVE_BASIC.equals(actual):Objects.equals(originalSlots.get(slot-1),actual),
                        "Native learned-skill selection must retain every unrelated original slot");
            }
            check(learned.equals(HunterSkills.learned(p))&&HunterMana.current(p)==before&&p.containerMenu==p.inventoryMenu,
                    "Original basic equip input cannot learn a skill, debit/refill mana or leave a fixture menu open");
            var setup=new LinkedHashMap<String,Object>();setup.put("skill",NATIVE_BASIC);setup.put("slot",nativeBasicSlot);setup.put("raw_learned_index",index);
            setup.put("already_equipped",alreadyEquipped);setup.put("learned_before",learned);setup.put("learned_after",List.copyOf(HunterSkills.learned(p)));
            setup.put("slots_before",originalSlots);setup.put("slots_after",actualSlots);setup.put("mana_before",before);setup.put("mana_after",HunterMana.current(p));
            setup.put("input_owner","native_equip_buttons_and_use_skill_message");s.report.put("native_job_basic_slot_setup",setup);
        }
        // 6abbc442 used 234 basics. 232 restarted mana_refresh before it
        // expired. While a paid area spell covers the opening, occasionally
        // leave space for the ordinary native tick. Do not pause movement,
        // emergency control, actual mana/cooldown clocks or finishing shots.
        int heldBasicTicks,heldLowMana;
        final ChamberRetreat.BasicRespite basicRespite=new ChamberRetreat.BasicRespite();
        boolean paceBasic(ServerPlayer p,net.minecraft.world.entity.Mob target,List<net.minecraft.world.entity.Mob> mobs){
            if(domainInputs.isEmpty()||basicInputs.isEmpty()||ticks-lastClassShot<CLASS_SHOT_SPACING
                    ||target.invulnerableTime>10||target.getHealth()<=5||CooldownManager.isOnCooldown(p,NATIVE_BASIC))return false;
            var world=p.level().dimension();long now=p.level().getGameTime();
            long left=domainDeadlines.getOrDefault(world,0L)-now;
            if(left<=30||left>120)return false;
            var last=domainInputs.getLast();
            if(!world.location().toString().equals(last.get("world")))return false;
            int quote=(int)last.get("native_quote");double mana=HunterMana.current(p);
            if(mana>=6L*quote)return false;
            for(var body:mobs)if(body.isAlive()&&body.getTarget()==p&&body.distanceToSqr(p)<16
                    &&!PowerOperations.controlled(body,"root")&&!body.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN))return false;
            s.report.put("native_job_last_basic_rest",Map.of("native_tick",s.server.getTickCount(),"world_tick",now,
                    "paid_domain_tick",last.get("native_tick"),"duration_remaining",left,"mana",mana,"quote",quote,
                    "native_refresh_remaining",CooldownManager.getRemainingTicks(p,"mana_refresh"),"eligible_ticks_held",++heldBasicTicks));
            return true;
        }
        void nativeBasic(ServerPlayer p,net.minecraft.world.entity.Mob target,List<net.minecraft.world.entity.Mob> mobs){
            if(ticks-lastClassShot<CLASS_SHOT_SPACING||target.invulnerableTime>10||CooldownManager.isOnCooldown(p,NATIVE_BASIC))return;
            int nativeQuote=net.solocraft.util.FireMageSpellManager.manaCost(p,NATIVE_BASIC,
                    net.solocraft.util.FireMageSpellManager.outputStage(p),net.solocraft.util.QTEResult.MISS);
            check(nativeQuote==0,"The default native basic must retain its actual original zero mana quote");
            // Native mana_refresh 40 still delays recovery after this input.
            // Low MP alone does not suppress this fallback. Its caller waits
            // only after a current eligible paid input's quote/reserve refusal.
            check(nativeBasicSlot>=1&&nativeBasicSlot<=16&&NATIVE_BASIC.equals(net.solocraft.procedures.SkillSlotHelper.getSlot(state(p),nativeBasicSlot))
                    &&HunterSkills.hasLearned(p,NATIVE_BASIC)&&net.solocraft.util.MageSpellProgression.canCastLearnedSkill(p,NATIVE_BASIC),
                    "Only the actually equipped learned native basic may enter its ordinary key handler");
            boolean modeBefore=state(p).combatmode;int pageBefore=state(p).PskillPage>=2?2:1,page=nativeBasicSlot<=8?1:2;
            double before=HunterMana.current(p);int originalWindow=target.invulnerableTime,paidBefore=paidHits;
            float targetHealth=target.getHealth();int recoveryBefore=CooldownManager.getRemainingTicks(p,"mana_refresh");
            try{
                if(!state(p).combatmode)net.solocraft.network.SkillCycleButtonMessage.pressAction(p,0,0);
                if((state(p).PskillPage>=2?2:1)!=page)net.solocraft.network.UseSkillMessage.pressAction(p,0,0);
                check(state(p).combatmode&&(state(p).PskillPage>=2?2:1)==page&&clearObservedClassShot(p,target,mobs),
                        "Native combat mode/page and original current shot ray must remain valid before basic input");
                basicIntent=target.getUUID();
                try{net.solocraft.network.UseSkillMessage.pressAction(p,10+(nativeBasicSlot-1)%8,0);}
                finally{basicIntent=null;}
            }finally{
                if((state(p).PskillPage>=2?2:1)!=pageBefore)net.solocraft.network.UseSkillMessage.pressAction(p,0,0);
                if(state(p).combatmode!=modeBefore)net.solocraft.network.SkillCycleButtonMessage.pressAction(p,0,0);
            }
            int cooldown=CooldownManager.getRemainingTicks(p,NATIVE_BASIC),recovery=CooldownManager.getRemainingTicks(p,"mana_refresh");
            check(NATIVE_BASIC.equals(state(p).PselectedPower)&&HunterMana.current(p)==before&&cooldown==9&&recovery==40&&paidHits==paidBefore
                    &&state(p).combatmode==modeBefore&&(state(p).PskillPage>=2?2:1)==pageBefore,
                    "Original zero-cost basic keeps its native cooldown/recovery owner and cannot become a paid addon receipt");
            check(basicInputs.size()<512,"Original native basic input evidence stays bounded");
            var input=new LinkedHashMap<String,Object>();input.put("native_tick",s.server.getTickCount());input.put("skill",NATIVE_BASIC);input.put("native_slot",nativeBasicSlot);
            input.put("target",target.getUUID());input.put("target_health",targetHealth);input.put("target_current_ray",true);input.put("target_native_invulnerable_time",originalWindow);
            input.put("target_first_observed_body",target.getUUID());
            // Pinned Flame Weaving uses MageCombatHelper's mage damage. Its
            // direct hit has no fireImmune gate, unlike addon fire_1/fire_2.
            // Keep that native distinction; do not disable this free fallback.
            input.put("target_native_fire_immune",target.fireImmune());
            input.put("mana_before",before);input.put("mana_after",HunterMana.current(p));input.put("native_cooldown_after",cooldown);
            input.put("native_recovery_before",recoveryBefore);input.put("native_recovery_after",recovery);input.put("addon_paid_hits_before",paidBefore);input.put("addon_paid_hits_after",paidHits);
            input.put("native_quote",nativeQuote);input.put("native_mode_before",modeBefore);input.put("native_mode_after",state(p).combatmode);
            input.put("native_page_before",pageBefore);input.put("native_page_after",state(p).PskillPage>=2?2:1);
            basicInputs.add(input);lastClassShot=ticks;
        }
        net.minecraft.world.entity.Mob offensiveTarget(ServerPlayer p,List<net.minecraft.world.entity.Mob> mobs){
            // The original e857 run finished bodies but left visible archers
            // at2.774/2.450 HP while repeatedly aiming at nearer fresh melee.
            // The preserved5c68 run then aimed through living frontline bodies
            // at a terrain-visible archer: twelve paid shots, one archer hit.
            // Use the native projectile's current inflated-body contact shape,
            // within the SAME bounded originals. This is present geometry,
            // never future motion, aim lock, damage authority or an AI change.
            var terrainVisible=mobs.stream().filter(m->clearClassShot(p,m)).toList();
            var firstBodies=new IdentityHashMap<net.minecraft.world.entity.Mob,net.minecraft.world.entity.Mob>();
            terrainVisible.forEach(m->firstBodies.put(m,firstClassContact(p,m,mobs)));
            var visible=terrainVisible.stream().filter(m->firstBodies.get(m)==m).toList();
            var ranged=visible.stream().filter(m->m instanceof net.minecraft.world.entity.monster.RangedAttackMob).toList();
            var previous=mobs.stream().filter(m->m.getUUID().equals(offensiveFocus)).findFirst().orElse(null);
            boolean previousEligible=previous!=null&&visible.contains(previous);
            boolean previousRanged=previous instanceof net.minecraft.world.entity.monster.RangedAttackMob;
            var previousContact=firstBodies.get(previous);
            boolean interceptedRanged=previousRanged&&terrainVisible.contains(previous)&&previousContact!=null&&previousContact!=previous;
            double nearestDistance=visible.stream().mapToDouble(p::distanceTo).min().orElse(0);
            var frontline=visible.stream().filter(m->p.distanceTo(m)<=nearestDistance+1.5).toList();
            var healthOrder=Comparator.<net.minecraft.world.entity.Mob>comparingDouble(net.minecraft.world.entity.Mob::getHealth).thenComparingDouble(p::distanceTo);
            net.minecraft.world.entity.Mob selected;String reason;
            if(previousEligible&&(previousRanged||ranged.isEmpty())){selected=previous;reason="retained_unobstructed";}
            else if(interceptedRanged&&!frontline.isEmpty()){selected=frontline.stream().min(healthOrder).orElseThrow();reason="intercepted_ranged_frontline";}
            else if(!ranged.isEmpty()){selected=ranged.stream().min(healthOrder).orElseThrow();reason="unobstructed_ranged";}
            else{selected=frontline.stream().min(healthOrder).orElse(null);reason="visible_frontline";}
            if(selected==null){offensiveFocus=null;return null;}
            if(!selected.getUUID().equals(offensiveFocus)){
                check(focusInputs.size()<512,"Original visible offensive target changes remain bounded");
                var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());
                row.put("target",selected.getUUID());row.put("target_type",selected.getType().toString());row.put("target_health",selected.getHealth());
                row.put("target_native_ranged",selected instanceof net.minecraft.world.entity.monster.RangedAttackMob);
                row.put("target_native_target_owner",selected.getTarget()==p);row.put("target_current_ray",clearClassShot(p,selected));
                row.put("previous",offensiveFocus==null?"none":offensiveFocus.toString());row.put("previous_eligible",previousEligible);row.put("previous_native_ranged",previousRanged);
                row.put("target_first_observed_body",firstBodies.get(selected).getUUID());row.put("previous_terrain_visible",terrainVisible.contains(previous));
                row.put("previous_first_observed_body",previousContact==null?"none":previousContact.getUUID().toString());
                row.put("visible_ranged_count",ranged.size());row.put("terrain_visible_ranged_count",terrainVisible.stream().filter(m->m instanceof net.minecraft.world.entity.monster.RangedAttackMob).count());
                row.put("movement_threat",movementThreat);row.put("reason",reason);
                if(reason.endsWith("frontline")){
                    row.put("nearest_visible_distance",nearestDistance);row.put("frontline_band",1.5);
                    row.put("frontline_candidates",frontline.stream().map(m->Map.of("id",m.getUUID(),"health",m.getHealth(),"distance",p.distanceTo(m))).toList());
                }
                focusInputs.add(row);offensiveFocus=selected.getUUID();
            }
            return selected;
        }
        boolean classProjectile(ServerPlayer p,net.minecraft.world.entity.Mob target,List<net.minecraft.world.entity.Mob> mobs,
                net.minecraft.world.entity.Mob nearby){
            // Pinned native LivingEntity.hurt compares invulnerableTime>10:
            // overlapping equal hits are refused and stronger hits retain
            // only their difference. Observe that original window; never
            // reset it, force damage, refund a shot or skip a native cooldown.
            int spacing=ticks-lastClassShot;if(spacing<CLASS_SHOT_SPACING)return false;
            int observedHurtWindow=target.invulnerableTime;if(observedHurtWindow>10)return false;
            int basicCooldown=CooldownManager.getRemainingTicks(p,NATIVE_BASIC);
            boolean opening=classCastInputs.isEmpty();
            boolean rooted=PowerOperations.controlled(target,"root"),slowed=target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            double distance=p.distanceToSqr(target);
            boolean targetRanged=target instanceof net.minecraft.world.entity.monster.RangedAttackMob;
            boolean emergency=!targetRanged&&target.getTarget()==p
                    &&distance<16&&!rooted&&!slowed;
            var targetId=target.getUUID();var original=originalJobBodies.get(targetId);
            Map<String,Object> diagnostic=!opening&&targetRanged&&supplementDiagnostics.size()<16&&!supplementDiagnosticBodies.contains(targetId)
                    ?supplementDiagnostic(targetId,spacing,observedHurtWindow,basicCooldown,distance):null;
            // Cache only facts the original conjunction actually evaluates, in
            // its original order. Later predicates remain explicitly unevaluated.
            boolean rangedSupplement=supplementPredicate(diagnostic,"non_opening",!opening)
                    &&supplementPredicate(diagnostic,"ranged_body",targetRanged)
                    &&supplementPredicate(diagnostic,"native_target_owner",target.getTarget()==p)
                    &&supplementPredicate(diagnostic,"within_original_distance",distance<=18*18)
                    &&supplementPredicate(diagnostic,"not_already_supplemented",!rangedSupplementTargets.contains(targetId))
                    &&supplementPredicate(diagnostic,"original_record_present",original!=null)
                    &&supplementPredicate(diagnostic,"same_original_body",original.body()==target)
                    &&supplementPredicate(diagnostic,"same_original_actor",original.actor()==p)
                    &&supplementPredicate(diagnostic,"same_actor_world",original.level()==p.serverLevel())
                    &&supplementPredicate(diagnostic,"same_body_world",target.level()==original.level())
                    &&supplementPredicate(diagnostic,"current_loaded_original_body",original.level().getEntity(target.getUUID())==target)
                    &&supplementPredicate(diagnostic,"original_body_alive",target.isAlive())
                    &&supplementPredicate(diagnostic,"original_body_not_removed",!target.isRemoved())
                    &&supplementPredicate(diagnostic,"in_current_original_scan",mobs.stream().anyMatch(body->body==target))
                    &&supplementPredicate(diagnostic,"native_active_attempt",net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,target));
            if(!opening&&!emergency&&!rangedSupplement){
                observeOriginalBodyMismatch(diagnostic,original,target);
                keepSupplementDiagnostic(targetId,diagnostic,"supplement_predicate_refusal");return false;
            }
            var rotation=emergency||rangedSupplement?List.of("ice_1","wind_1","earth_1"):List.of("ice_1","earth_1","wind_1","fire_1");
            boolean recoveryPause=false;
            for(int n=0;n<rotation.size();n++){
                int index=(nextClassShot+n)%rotation.size();String id=rotation.get(index);
                int originalCooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",id);
                if(originalCooldown>0)continue;
                if(id.equals("fire_1")&&target.fireImmune())continue;
                var ability=PowerCatalog.get().abilities().get(id);check(HunterSkills.hasLearned(p,ability.name()),"Ordinary class projectile must remain natively learned");
                double before=HunterMana.current(p);int originalWindow=target.invulnerableTime;float targetHealth=target.getHealth();
                boolean currentRay=clearObservedClassShot(p,target,mobs),targetOwner=target.getTarget()==p;
                if(!currentRay)return false;
                var nativeAbility=HunterAbilityRegistry.byName(ability.name()).orElseThrow();
                int nativeQuote=HunterMana.cost(p,nativeAbility.cost());
                check(nativeQuote>0,"The original paid class attack must retain a positive native quote");
                var domain=domainBudget(p,nearby);
                if(!opening&&emergency){
                    var prior=classCastInputs.getLast();
                    if(ChamberRetreat.preferBasicOnRepeat(targetId.equals(prior.get("target")),spacing,
                            ((Number)prior.get("target_health")).doubleValue(),targetHealth,
                            domain.learned(),domain.nativeCooldown(),basicCooldown)){
                        s.report.put("native_job_last_repeat_paced",Map.of("target",targetId,
                                "prior_tick",prior.get("native_tick"),"tick",s.server.getTickCount(),
                                "hp",targetHealth,"domain_cooldown",domain.nativeCooldown()));
                        return false;
                    }
                }
                // The pinned registry returns true for a recognized input even
                // when it refuses insufficient mana. Wait for its real bank;
                // a handled input must never be mistaken for a paid cast.
                // In ab8a427f ten discretionary ranged inputs spent 4,400 MP.
                // Keep two pairs of area casts in hand for later groups. A
                // close-control shot only needs to leave one. This changes
                // the test player's choice, never the bank or the free basic.
                long tacticalFloor=domain.learned()?(rangedSupplement?4L:1L)*domain.nativeQuote():0;
                if(!HunterMana.canAfford(p,nativeQuote)||before-nativeQuote<Math.max(domain.reserve(),tacticalFloor)){
                    var pause=new LinkedHashMap<String,Object>();pause.put("native_tick",s.server.getTickCount());pause.put("ability",id);
                    pause.put("mana",before);pause.put("native_quote",nativeQuote);pause.put("native_recovery_remaining",CooldownManager.getRemainingTicks(p,"mana_refresh"));
                    pause.put("tactical_floor",tacticalFloor);pause.put("domain_budget",domain);s.report.put("native_job_last_paid_input_recovery_pause",pause);
                    recoveryPause=true;
                    continue;
                }
                var receipts=new ArrayList<NativeCastCommits.Receipt>();
                TestHunters.NativeCastFeedback feedback=null;
                try(var watch=NativeCastCommits.observe(p,1,receipts::add).orElseThrow()){
                    if(diagnostic!=null)feedback=TestHunters.observeNativeCastFeedback(s.player.channel,()->HunterAbilityRegistry.cast(p,ability.name()));
                    else HunterAbilityRegistry.cast(p,ability.name());
                }
                double after=HunterMana.current(p);int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",id);
                if(receipts.isEmpty()&&before==after&&cooldown==0){
                    observeSupplementCastRefusal(targetId,diagnostic,id,originalCooldown,nativeQuote,before,after,cooldown,receipts,domain,feedback);
                    diagnostic=null;continue;
                }
                boolean exactPayment=receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().actorId().equals(p.getUUID())
                                &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipts.getFirst().borrowed()
                                &&receipts.getFirst().paidAmount()==nativeQuote&&before-after==nativeQuote&&cooldown>0;
                if(!exactPayment)observeSupplementCastRefusal(targetId,diagnostic,id,originalCooldown,nativeQuote,before,after,cooldown,receipts,domain,feedback);
                check(exactPayment,
                        "An actual original projectile receipt must match its positive native debit and cooldown; handled input is not payment");
                check(classCastInputs.size()<512,"Actual ordinary projectile input timing stays bounded");
                var input=new LinkedHashMap<String,Object>();input.put("native_tick",s.server.getTickCount());input.put("ability",id);input.put("target",target.getUUID());
                input.put("target_native_invulnerable_time",originalWindow);input.put("mana_before",before);input.put("mana_after",after);input.put("native_cooldown_after",cooldown);
                input.put("target_native_ranged",target instanceof net.minecraft.world.entity.monster.RangedAttackMob);input.put("target_native_target_owner",targetOwner);
                input.put("target_health",targetHealth);input.put("target_current_ray",currentRay);input.put("movement_threat",movementThreat);
                input.put("target_first_observed_body",target.getUUID());input.put("native_quote",nativeQuote);input.put("native_receipt",receipts.getFirst().eventId());
                input.put("receipt_actor",receipts.getFirst().actorId());input.put("receipt_paid",receipts.getFirst().paidAmount());
                input.put("domain_budget",domain);
                input.put("input_reason",opening?"opening_paid_control":rangedSupplement?"observed_attacking_ranged_once":"observed_close_uncontrolled_melee");
                input.put("target_distance_squared",distance);input.put("target_native_rooted",rooted);input.put("target_native_slowed",slowed);
                input.put("target_native_fire_immune",target.fireImmune());
                input.put("native_basic_cooldown_before",basicCooldown);
                check(after>=domain.reserve(),"An optional ordinary projectile cannot spend the current ready domain's original native quote");
                if(rangedSupplement){
                    check(rangedSupplementTargets.add(target.getUUID()),"An original ranged body cannot receive a second supplemental paid input");
                    var proof=new LinkedHashMap<String,Object>();proof.put("original_target",target.getUUID());proof.put("original_actor",original.actor().getUUID());
                    proof.put("original_world",original.level().dimension().location().toString());proof.put("first_observed_tick",original.firstObservedTick());
                    proof.put("original_native_entity_id",original.body().getId());proof.put("current_native_entity_id",target.getId());
                    proof.put("same_original_body_actor_world",true);proof.put("current_loaded_original_body",true);proof.put("native_active_attempt",true);
                    proof.put("previous_supplements",0);proof.put("supplements_after",1);proof.put("maximum_per_original_body",1);proof.put("maximum_distance",18);
                    proof.put("native_projectile_cooldown_before",originalCooldown);input.put("ranged_supplement",proof);
                }
                classCastInputs.add(input);
                lastClassShot=ticks;nextClassShot=(index+1)%rotation.size();return false;
            }
            return recoveryPause;
        }
        Map<String,Object> supplementDiagnostic(UUID target,int spacing,int hurtWindow,int basicCooldown,double distance){
            var row=new LinkedHashMap<String,Object>();row.put("scope","diagnostic_only_first_original_ranged_refusal");
            row.put("native_tick",s.server.getTickCount());row.put("owner",s.report.get("owner"));row.put("target",target);
            row.put("input_spacing",spacing);row.put("target_native_invulnerable_time",hurtWindow);
            row.put("native_basic_cooldown_before",basicCooldown);row.put("target_distance_squared",distance);
            for(String key:List.of("non_opening","ranged_body","native_target_owner","within_original_distance","not_already_supplemented",
                    "original_record_present","same_original_body","same_original_actor","same_actor_world","same_body_world",
                    "current_loaded_original_body","original_body_alive","original_body_not_removed","in_current_original_scan","native_active_attempt"))
                row.put(key,"unevaluated");
            return row;
        }
        boolean supplementPredicate(Map<String,Object> row,String key,boolean value){
            if(row!=null){row.put(key,value);if(!value)row.putIfAbsent("first_failed_predicate",key);}return value;
        }
        void observeOriginalBodyMismatch(Map<String,Object> row,OriginalJobBody original,net.minecraft.world.entity.Mob current){
            if(row==null||!Boolean.FALSE.equals(row.get("same_original_body")))return;
            // Observe only after the unchanged reference guard refused. Never
            // replace its retained body or turn these facts into permission.
            var retained=original.body();var indexed=original.level().getEntity(current.getUUID());
            row.put("original_body_lifecycle",Map.ofEntries(
                    Map.entry("scope","diagnostic_only_after_original_body_reference_refusal"),
                    Map.entry("first_observed_tick",original.firstObservedTick()),
                    Map.entry("capture_world",original.level().dimension().location().toString()),
                    Map.entry("retained",bodyLifecycleObservation(retained)),
                    Map.entry("current",bodyLifecycleObservation(current)),
                    Map.entry("retained_in_capture_world",retained.level()==original.level()),
                    Map.entry("current_in_capture_world",current.level()==original.level()),
                    Map.entry("same_body_world_at_observation",retained.level()==current.level()),
                    Map.entry("capture_world_lookup_is_retained",indexed==retained),
                    Map.entry("capture_world_lookup_is_current",indexed==current)));
        }
        Map<String,Object> bodyLifecycleObservation(net.minecraft.world.entity.Mob body){
            var removal=body.getRemovalReason();
            return Map.of("uuid",body.getUUID(),"native_entity_id",body.getId(),"native_ticks",body.tickCount,
                    "type",body.getType().toString(),"world",body.level().dimension().location().toString(),
                    "removed",body.isRemoved(),"removal_reason",removal==null?"none":removal.name(),"alive",body.isAlive());
        }
        void keepSupplementDiagnostic(UUID target,Map<String,Object> row,String reason){
            if(row==null||supplementDiagnostics.size()>=16||!supplementDiagnosticBodies.add(target))return;
            row.put("reason",reason);row.put("limits",Map.of("rows",16,"rows_per_original_body",1,"messages",4,"message_chars",256,"outbound_packets",128));
            supplementDiagnostics.add(Map.copyOf(row));
        }
        void observeSupplementCastRefusal(UUID target,Map<String,Object> row,String ability,int beforeClock,int quote,double before,double after,
                int afterClock,List<NativeCastCommits.Receipt> receipts,DomainBudget domain,TestHunters.NativeCastFeedback feedback){
            if(row==null)return;
            row.put("ability",ability);row.put("native_cooldown_before",beforeClock);row.put("native_cooldown_after",afterClock);
            row.put("native_quote",quote);row.put("mana_before",before);row.put("mana_after",after);row.put("domain_budget",domain);
            row.put("receipt_count",receipts.size());row.put("receipts",receipts.stream().limit(1).map(r->Map.of(
                    "event",r.eventId(),"ability",r.ability().id(),"actor",r.actorId(),"paid",r.paidAmount(),"kind",r.paymentKind().toString(),"borrowed",r.borrowed())).toList());
            if(feedback!=null){
                row.put("native_returned",feedback.nativeReturned());
                row.put("original_native_feedback",feedback.messages().stream().limit(4).map(t->t.substring(0,Math.min(256,t.length()))).toList());
                row.put("feedback_truncated",feedback.truncated()||feedback.messages().size()>4||feedback.messages().stream().anyMatch(t->t.length()>256));
                row.put("bounded_outbound_before",feedback.beforePackets());row.put("bounded_outbound_after",feedback.afterPackets());
            }
            keepSupplementDiagnostic(target,row,"original_native_cast_refused_or_invalid_payment");
        }
        record DomainBudget(String ability,boolean learned,boolean ready,int nativeQuote,int nativeCooldown,
                String world,long worldTick,long priorPaidUntil,int reserve,UUID observedBody,boolean observedFireImmune,int originalRotation){}
        DomainBudget domainBudget(ServerPlayer p,net.minecraft.world.entity.Mob nearby){
            check(nearby.level()==p.level()&&p.serverLevel().getEntity(nearby.getUUID())==nearby&&nearby.isAlive()&&!nearby.isRemoved()
                            &&nativeEnemies.contains(nearby.getUUID()),"Effective domain choice reads one current original native body");
            // Pinned melee knights2/3 are fire-immune; the 5aca replay paid for
            // five fire domains against them while losing its actual control.
            // Observe the current body, preserve both original definitions,
            // and wait for ice's real cooldown when fire cannot affect it.
            boolean immune=nearby.fireImmune();String id=immune?"ice_2":List.of("ice_2","fire_2").get(nextDomain);
            var ability=PowerCatalog.get().abilities().get(id);
            check(ability!=null,"The effective ordinary domain retains its original registered definition");
            boolean learned=HunterSkills.hasLearned(p,ability.name());
            var nativeAbility=HunterAbilityRegistry.byName(ability.name()).orElseThrow();int quote=HunterMana.cost(p,nativeAbility.cost());
            check(quote>0,"An input-only reserve must use the actual positive registered native domain quote");
            int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",id);long now=p.level().getGameTime();
            long until=domainDeadlines.getOrDefault(p.level().dimension(),0L);boolean ready=learned&&cooldown==0&&now>=until;
            // Strategy candidate from the preserved5200 failure: its optional
            // single-target shots consumed11,000MP while the six actual area
            // sources cost2,640MP. Keep one already-ready original domain's
            // real quote; this is a decision to wait, never another MP owner.
            return new DomainBudget(id,learned,ready,quote,cooldown,p.level().dimension().location().toString(),now,until,ready?quote:0,
                    nearby.getUUID(),immune,nextDomain);
        }
        int openingGroupTick=-1,areaWaitStarted=-1,areaWaitTicks;
        net.minecraft.world.entity.Mob areaFocus(ServerPlayer p,net.minecraft.world.entity.Mob nearest,
                List<net.minecraft.world.entity.Mob> mobs){
            // Keep movement and projectile reserves bound to the nearest threat.
            // Choose a fresh area focus only after single-target inputs. In
            // 16681910656 a paid Fire field recorded no contacts while Ice
            // had only 12 ticks left to cool. Reobserve each tick, never queue.
            if(nextDomain!=1||nearest.fireImmune()||p.level().getGameTime()<domainDeadlines.getOrDefault(p.level().dimension(),0L))
                return nearest;
            var immune=mobs.stream().filter(m->m.fireImmune()&&m.isAlive()&&!m.isRemoved()&&m.level()==p.level()
                    &&p.distanceToSqr(m)<25&&p.serverLevel().getEntity(m.getUUID())==m
                    &&nativeEnemies.contains(m.getUUID())&&PowerCombat.hasLoadedLineOfSight(p,m)
                    &&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(p,m))
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if(immune==null)return nearest;
            var ice=domainBudget(p,immune);
            if(!ChamberRetreat.preferMixedIce(p.distanceToSqr(immune),ice.learned(),ice.nativeCooldown(),
                    ice.nativeQuote(),HunterMana.current(p)))return nearest;
            s.report.put(ice.ready()?"native_job_last_mixed_ice_focus":"native_job_last_mixed_ice_wait",
                    Map.of("native_tick",s.server.getTickCount(),"movement_threat",nearest.getUUID(),
                            "immune",immune.getUUID(),"distance_squared",p.distanceToSqr(immune),
                            "cooldown",ice.nativeCooldown(),"quote",ice.nativeQuote(),"mana",HunterMana.current(p)));
            return immune;
        }
        void classDomain(ServerPlayer p,net.minecraft.world.entity.Mob nearby){
            var world=p.level().dimension();long now=p.level().getGameTime(),previousUntil=domainDeadlines.getOrDefault(world,0L);
            if(now<previousUntil)return;
            var choice=domainBudget(p,nearby);if(!choice.ready())return;String id=choice.ability();
            var ability=PowerCatalog.get().abilities().get(id);
            check(ability!=null&&HunterSkills.hasLearned(p,ability.name()),"Area input requires its actually learned original class root");
            var steps=ability.steps().stream().filter(step->step.type()==PowerCatalog.Operator.DOMAIN).toList();
            check(steps.size()==1,"One original native domain workload is required");
            var step=steps.getFirst();int duration=Math.max(1,Math.min(1200,step.integer("duration_ticks",100))),pulse=Math.max(10,step.integer("pulse_ticks",20));
            check(duration==120&&pulse==20,"Keep the pinned full domain lifetime and native world-time pulse clock");
            var nativeAbility=HunterAbilityRegistry.byName(ability.name()).orElseThrow();int quote=HunterMana.cost(p,nativeAbility.cost());
            check(quote>0,"Original native domain input must retain its positive registered price");
            if(!HunterMana.canAfford(p,quote))return;
            if(!domainInputs.isEmpty()){
                if(areaWaitStarted<0)areaWaitStarted=ticks;
                if(ChamberRetreat.waitForAreaPulse(now,ticks-areaWaitStarted,p.getHealth(),p.getMaxHealth(),
                        p.distanceToSqr(nearby),nearby.invulnerableTime)){
                    s.report.put("native_job_area_pause",Map.of("wait_ticks",++areaWaitTicks,"elapsed",ticks-areaWaitStarted,
                            "world_tick",now,"observed",nearby.getUUID(),"ability",id,"quote",quote,"mana",HunterMana.current(p)));
                    return;
                }
            }
            double before=HunterMana.current(p);var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,1,receipts::add).orElseThrow()){
                HunterAbilityRegistry.cast(p,ability.name());
            }
            double after=HunterMana.current(p);int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",id);
            if(receipts.isEmpty()&&before==after&&cooldown==0)return;
            check(receipts.size()==1&&receipts.getFirst().ability()==ability&&receipts.getFirst().actorId().equals(p.getUUID())
                            &&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipts.getFirst().borrowed()
                            &&receipts.getFirst().paidAmount()==quote&&before-after==quote&&cooldown==ability.cooldown(),
                    "Only an original positive native receipt/debit/cooldown can start the next observed domain lifetime");
            check(domainInputs.size()<128&&(domainDeadlines.containsKey(world)||domainDeadlines.size()<4),"Original domain input/world evidence remains bounded");
            // PowerRuntime pulses on worldTime%20, not cast-relative age.
            // A short start stagger still overlaps every later pulse. Wait
            // the ENTIRE original paid120-tick lifetime; never alter its clock.
            var input=new LinkedHashMap<String,Object>();input.put("native_tick",s.server.getTickCount());input.put("world_tick",now);
            input.put("world",world.location().toString());input.put("ability",id);input.put("nearby_original_body",nearby.getUUID());
            input.put("nearby_distance_squared",p.distanceToSqr(nearby));input.put("previous_paid_until",previousUntil);input.put("paid_until",now+duration);
            input.put("duration_ticks",duration);input.put("pulse_ticks",pulse);input.put("mana_before",before);input.put("mana_after",after);
            input.put("nearby_native_fire_immune",choice.observedFireImmune());input.put("original_rotation",choice.originalRotation());
            input.put("native_cooldown_before",choice.nativeCooldown());
            input.put("native_quote",quote);input.put("native_cooldown_after",cooldown);input.put("native_receipt",receipts.getFirst().eventId());
            input.put("receipt_actor",receipts.getFirst().actorId());input.put("receipt_paid",receipts.getFirst().paidAmount());
            areaWaitStarted=-1;
            domainInputs.add(input);domainDeadlines.put(world,now+duration);nextDomain=id.equals("ice_2")?1:0;
        }
        void defend(ServerPlayer p,net.minecraft.world.entity.Mob target){
            if(ticks%10!=0||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY||!p.hasLineOfSight(target))return;
            var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
            if(preferences.gravity().action()!=RangedPreferences.GravityAction.REPULSION){
                long gesture=++sequence;double before=HunterMana.current(p);
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,8,gesture,preferences.revision(),RangedWheelFields.GRAVITY.ordinal(),RangedPreferences.GravityAction.REPULSION.ordinal())));
                check(HunterMana.current(p)==before,"Actual native gravity wheel changes only its saved preference, never grants a source or debit");return;
            }
            if(p.distanceToSqr(target)<36&&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")==0){
                long gesture=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.TAP.ordinal(),gesture)));
            }
            if(p.distanceToSqr(target)<9&&AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")==0){
                var away=p.position().subtract(target.position()).multiply(1,0,1);if(away.lengthSqr()<1e-5)return;
                float yaw=(float)Math.toDegrees(Math.atan2(-away.x,away.z));p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,0,p.onGround()));
                var origin=p.position();double mana=HunterMana.current(p);
                long gesture=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,9,MonarchInputArbiter.Kind.TAP.ordinal(),gesture)));
                s.report.put("native_job_last_defensive_shortcut",Map.of("native_tick",s.server.getTickCount(),"origin",origin,"after_request",p.position(),"mana_before",mana,"mana_after",HunterMana.current(p),"actual_block_collision",p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext()));
            }
        }
        void persistent(ServerPlayer p){
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            if(!p.serverLevel().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(128),g->g.ownedBy(p)&&g.fundedActive()&&g.leaseValid()).isEmpty())return;
            if(ticks%20!=0)return;long input=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),input,4,MonarchInputArbiter.Kind.PRESS.ordinal(),input)));
        }
        boolean breakNativeBars(ServerPlayer p,BlockPos at){
            var level=p.serverLevel();if(!level.getBlockState(at).is(Blocks.IRON_BARS)||p.getEyePosition().distanceToSqr(at.getCenter())>16)return false;
            var aim=at.getCenter().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            var hit=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),at.getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!hit.getBlockPos().equals(at))return false;
            if(breaking!=null&&!breaking.equals(at))p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,breaking,net.minecraft.core.Direction.UP,++sequence));
            if(!at.equals(breaking)){
                breaking=at.immutable();breakingAt=ticks;breakStopped=false;miningHealth=p.getHealth();
                if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",at.toShortString(),"action","START_DESTROY_BLOCK","original_state",level.getBlockState(at).toString()));
                p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,at,hit.getDirection(),++sequence));
            }
            // The original ServerPlayerGameMode.tick owns actual progressive
            // mining and all break vetoes. No destroyBlock/setBlock/fast tool,
            // game rule, artificial progress or through-wall cast is used.
            if(!level.getBlockState(at).is(Blocks.IRON_BARS)){breaking=null;return false;}
            if(!breakStopped&&(ticks-breakingAt+1)*level.getBlockState(at).getDestroyProgress(p,level,at)>=1){
                p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,at,hit.getDirection(),++sequence));breakStopped=true;
                if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",at.toShortString(),"action","STOP_DESTROY_BLOCK","elapsed_native_ticks",ticks-breakingAt));
            }
            check(ticks-breakingAt<700,"Ordinary native bare-hand gate interaction must finish or refuse within its bounded observation");return true;
        }
        void stopMining(ServerPlayer p){stopMining(p,"actual_visible_hostile");}
        void stopMining(ServerPlayer p,String reason){
            if(breaking==null)return;
            p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,breaking,net.minecraft.core.Direction.UP,++sequence));
            if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",breaking.toShortString(),"action","ABORT_DESTROY_BLOCK","reason",reason));breaking=null;
        }
        boolean clearClassShot(ServerPlayer p,net.minecraft.world.entity.Mob target){
            if(!p.hasLineOfSight(target)||!PowerCombat.hasLoadedLineOfSight(p,target))return false;
            // Native visibility is an eye-to-eye ray. The registered projectile
            // follows our current aim to the actual body center instead; that
            // separate ray must also clear the current gate/wall before input.
            return p.serverLevel().clip(new ClipContext(p.getEyePosition(),target.getBoundingBox().getCenter(),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
        }
        net.minecraft.world.entity.Mob firstClassContact(ServerPlayer p,net.minecraft.world.entity.Mob target,List<net.minecraft.world.entity.Mob> mobs){
            check(mobs.size()<=LIVE_ENEMY_LIMIT,"Projectile interception reads only the existing bounded original-body observation");
            var start=p.getEyePosition();var end=target.getBoundingBox().getCenter();
            return mobs.stream().filter(m->m.level()==p.level()&&m.isAlive()&&!m.isRemoved()
                            &&p.serverLevel().getEntity(m.getUUID())==m&&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(p,m)
                            &&m.getBoundingBox().inflate(.18).clip(start,end).isPresent())
                    .min(Comparator.comparingDouble(m->m.getBoundingBox().inflate(.18).clip(start,end).orElse(end).distanceToSqr(start))).orElse(null);
        }
        boolean clearObservedClassShot(ServerPlayer p,net.minecraft.world.entity.Mob target,List<net.minecraft.world.entity.Mob> mobs){
            return clearClassShot(p,target)&&firstClassContact(p,target,mobs)==target;
        }
        void interruptDoorwayForVisibleHostile(ServerPlayer p,net.minecraft.world.entity.Entity target){
            if(doorway==null||breaking==null||!(target instanceof net.minecraft.world.entity.Mob hostile)
                    ||!hostile.isAlive()||hostile.isRemoved()||hostile.level()!=p.level()
                    ||p.serverLevel().getEntity(hostile.getUUID())!=hostile
                    ||!(nativeEnemies.contains(hostile.getUUID())||chamberEnemies.values().stream().anyMatch(ids->ids.contains(hostile.getUUID())))
                    ||!p.hasLineOfSight(hostile))return;
            // The original c4f run began a second 500-tick bar input, then
            // kept mining when its actual opponent became visible 1.023 blocks
            // away. Continuing the old doorway before re-reading that threat
            // also suppressed every ordinary attack until the lethal hit.
            // Interrupt through the same native abort packet before choosing
            // current footwork/aim; no block, body or resource is changed here.
            BlockPos original=breaking;var beforeBlock=p.serverLevel().getBlockState(original);
            var beforePosition=p.position();float beforeHealth=p.getHealth();double beforeMana=HunterMana.current(p);
            int elapsed=ticks-breakingAt;
            stopMining(p,"actual_original_hostile_became_visible");doorway=null;walkingRoute.clear();
            check(breaking==null&&p.serverLevel().getBlockState(original).equals(beforeBlock)
                            &&p.position().equals(beforePosition)&&p.getHealth()==beforeHealth&&HunterMana.current(p)==beforeMana,
                    "Native mining interruption cannot remove a block, move or heal the actor, or change its mana");
            check(miningInterruptions.size()<128,"Original visible-threat mining interruptions remain bounded");
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("elapsed_native_ticks",elapsed);
            row.put("original_mining_block",original.toShortString());row.put("original_block_before",beforeBlock.toString());
            row.put("original_block_after",p.serverLevel().getBlockState(original).toString());row.put("input","ABORT_DESTROY_BLOCK");
            row.put("target",hostile.getUUID());row.put("target_distance_squared",p.distanceToSqr(hostile));
            row.put("target_native_visible",p.hasLineOfSight(hostile));row.put("original_body_current",p.serverLevel().getEntity(hostile.getUUID())==hostile);
            row.put("health_before",beforeHealth);row.put("health_after",p.getHealth());row.put("mana_before",beforeMana);row.put("mana_after",HunterMana.current(p));
            row.put("position_before",beforePosition);row.put("position_after",p.position());
            row.put("mining_active_after",breaking!=null);row.put("doorway_active_after",doorway!=null);miningInterruptions.add(row);
        }
        boolean continueDoorway(ServerPlayer p){
            if(doorway==null)return false;
            var level=p.serverLevel();
            if(breaking!=null&&p.getHealth()<miningHealth){stopMining(p,"actual_native_damage");doorway=null;walkingRoute.clear();return false;}
            // Inspect the upper opening before committing to a full entry.
            // The existing visible-hostile interrupt, paid spell ray, return
            // path and ordinary mining duration still apply to both cells.
            for(BlockPos at:List.of(doorway.above(),doorway))if(level.getBlockState(at).is(Blocks.IRON_BARS)){
                if(breakNativeBars(p,at))return true;
                stopMining(p,"original_mining_target_unreachable");doorway=null;walkingRoute.clear();return false;
            }
            var center=new Vec3(doorway.getX()+.5,p.getY(),doorway.getZ()+.5);
            boolean clear=PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(center.subtract(p.position())));
            if(doorwayInputs.size()<16)doorwayInputs.add(Map.of("native_tick",s.server.getTickCount(),"feet",doorway.toShortString(),
                    "head",doorway.above().toShortString(),"original_bar_cells_absent",true,"actual_body_passage_clear",clear));
            breaking=null;doorway=null;walkingRoute.clear();return false;
        }
        int walkCell(ServerPlayer p,BlockPos at){
            var level=p.serverLevel();if(!level.hasChunkAt(at)||!level.getBlockState(at.below()).isFaceSturdy(level,at.below(),net.minecraft.core.Direction.UP))return -1;
            var offset=new Vec3(at.getX()+.5,p.getY(),at.getZ()+.5).subtract(p.position());
            if(PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(offset)))return 1;
            int bars=0;
            for(BlockPos part:List.of(at,at.above())){
                var state=level.getBlockState(part);
                if(state.is(Blocks.IRON_BARS))bars++;
                else if(!state.getCollisionShape(level,part).isEmpty())return -1;
            }
            return bars>0?1+100*bars:-1;
        }
        boolean supportedWalkStart(ServerPlayer p,BlockPos at){
            var offset=new Vec3(at.getX()+.5,p.getY(),at.getZ()+.5).subtract(p.position());
            // An endpoint alone can sit beyond a bar or around a solid corner.
            // Inspect the whole current-body envelope before offering a seed;
            // every short floor sample also retains the original support check.
            if(!supportedWalk(p,Vec3.ZERO)||!PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox().expandTowards(offset)))return false;
            int steps=Math.max(1,(int)Math.ceil(offset.length()/.18));
            if(steps>9)return false;
            for(int i=1;i<=steps;i++)if(!supportedWalk(p,offset.scale((double)i/steps)))return false;
            return true;
        }
        void planWalk(ServerPlayer p,net.minecraft.world.entity.Entity target){
            walkingRoute.clear();walkingTarget=target.getUUID();walkingRouteAt=ticks;
            var start=p.blockPosition();var origin=p.position();
            var plan=NativeJobWalkPlanner.plan(new NativeJobWalkPlanner.Cell(start.getX(),start.getY(),start.getZ()),target.getX(),target.getY(),target.getZ(),new NativeJobWalkPlanner.Floor(){
                public int weight(NativeJobWalkPlanner.Cell cell){return walkCell(p,new BlockPos(cell.x(),cell.y(),cell.z()));}
                public boolean connectedFromActualPose(NativeJobWalkPlanner.Cell cell){return supportedWalkStart(p,new BlockPos(cell.x(),cell.y(),cell.z()));}
            });
            for(var cell:plan.cells())walkingRoute.addLast(new BlockPos(cell.x(),cell.y(),cell.z()));
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("origin",origin);
            row.put("start_block",start.toShortString());row.put("current_center_weight",walkCell(p,start));
            row.put("maximum_start_candidates",NativeJobWalkPlanner.MAX_START_CANDIDATES);row.put("maximum_inspected_cells",NativeJobWalkPlanner.MAX_INSPECTED);
            row.put("maximum_axis_distance",NativeJobWalkPlanner.MAX_AXIS_DISTANCE);row.put("maximum_connector_samples",9);
            row.put("inspected_cells",plan.inspected());row.put("route_cells",walkingRoute.size());row.put("original_target",target.getUUID());
            row.put("original_target_current",p.serverLevel().getEntity(target.getUUID())==target&&target.isAlive());
            row.put("original_target_is_return_portal",target instanceof net.solocraft.entity.Portal12Entity);
            row.put("original_selection_pending",net.solocraft.util.JobChangeQuestManager.isSelectionPending(p));
            row.put("accepted_start_centers",plan.starts().stream().map(cell->new Vec3(cell.x()+.5,p.getY(),cell.z()+.5)).toList());
            row.put("normal_mining_fallback",walkingRoute.isEmpty());
            if(!walkingRoute.isEmpty()){
                var first=walkingRoute.getFirst();check(supportedWalkStart(p,first),"A loaded walking plan must begin with an actual clear supported body connector");
                row.put("first_waypoint",new Vec3(first.getX()+.5,p.getY(),first.getZ()+.5));row.put("first_connector_verified",true);
                row.put("goal",walkingRoute.getLast().toShortString());
            }
            if(walkStartPlans.size()<128)walkStartPlans.add(row);s.report.put("native_job_last_loaded_walk_plan",row);
        }
        Vec3 routedStep(ServerPlayer p,net.minecraft.world.entity.Entity target,double step){
            if(walkingRoute.isEmpty()||!target.getUUID().equals(walkingTarget)||ticks-walkingRouteAt>=20)planWalk(p,target);
            while(!walkingRoute.isEmpty()){
                var at=walkingRoute.peekFirst();var delta=new Vec3(at.getX()+.5,p.getY(),at.getZ()+.5).subtract(p.position());
                if(delta.lengthSqr()<.01){walkingRoute.removeFirst();continue;}
                return delta.normalize().scale(Math.min(step,delta.length()));
            }
            // No reachable clear centre is not permission to invent one. Let
            // the caller retain its original collision-checked direction and
            // ordinary bar-mining fallback without submitting a larger step.
            return null;
        }
        boolean supportedWalk(ServerPlayer p,Vec3 offset){
            var level=p.serverLevel();var feet=BlockPos.containing(p.position().add(offset));
            return level.hasChunkAt(feet)&&PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(offset))
                    &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP);
        }
        double observedClearance(List<net.minecraft.world.entity.Mob> nearby,Vec3 point){
            return nearby.stream().mapToDouble(m->m.position().distanceToSqr(point)).min().orElse(64);
        }
        // In e85cf635 the mage spent more than 800 ticks strafing with
        // eye contact through bars and no body-centre shot. Retrace a short
        // distance towards an observed firing pose, never aim from that pose.
        Vec3 reacquireShot(ServerPlayer p,double step,List<net.minecraft.world.entity.Mob> nearby,
                           List<net.minecraft.world.entity.Mob> bodies){
            if(lastOpenShot==null||ticks-lastOpenTick<15||ticks-lastOpenTick>90
                    ||Math.abs(lastOpenShot.y-p.getY())>1e-6||!walkingRoute.isEmpty()
                    ||p.distanceToSqr(lastOpenShot)>144||bodies.stream().anyMatch(m->clearClassShot(p,m)))return null;
            var delta=lastOpenShot.subtract(p.position()).multiply(1,0,1);
            if(delta.lengthSqr()<.01)return null;
            var move=delta.normalize().scale(Math.min(step,delta.length()));
            if(!supportedWalk(p,move)||!PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox().expandTowards(move))
                    ||observedClearance(nearby,p.position().add(move))<4)return null;
            retreatGoal=null;retreatHeading=null;
            s.report.put("native_job_reposition_steps",++repositionSteps);
            s.report.put("native_job_last_reposition",Map.of("age",ticks-lastOpenTick,"origin",p.position(),
                    "last_clear_pose",lastOpenShot,"requested",p.position().add(move),"tick",ticks));
            return move;
        }
        // A visible archer through a bar gap can still be hidden from a
        // centre-aimed cast. Check only the currently visible body. No future
        // poses, aim, contact or input are taken from this hypothetical ray.
        boolean firingLane(ServerPlayer p,Vec3 offset,net.minecraft.world.entity.Mob seen){
            var eye=p.getEyePosition().add(offset);
            var terrain=PowerCombat.loadedTerrainView(p.serverLevel());
            for(var end:List.of(seen.getEyePosition(),seen.getBoundingBox().getCenter())){
                if(terrain.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                        .getType()!=net.minecraft.world.phys.HitResult.Type.MISS)return false;
            }
            return true;
        }
        Vec3 retainedRetreat(ServerPlayer p,Vec3 lateral,double step,List<net.minecraft.world.entity.Mob> nearby,boolean originalDungeon){
            if(walkCandidates!=null)walkPlanner="retained_retreat";
            var hostiles=crowdPoints(nearby);
            long now=p.level().getGameTime(),until=domainDeadlines.getOrDefault(p.level().dimension(),0L);
            boolean pulsePlan=now>=0&&until>now&&(now%20>=12||now%20==0)&&!domainInputs.isEmpty()
                    &&"ice_2".equals(domainInputs.getLast().get("ability"))
                    &&p.level().dimension().location().toString().equals(domainInputs.getLast().get("world"))
                    &&com.huntersandgates.platform.PowerRuntime.activeTechniques(p,PowerCatalog.Operator.DOMAIN).contains("ice_2");
            if(!(pulsePlan&&now%20==12)&&retreatGoal!=null&&ticks-retreatAt<(nearby.size()>=4?4:12)
                    &&!NativeJobWalkPlanner.converging(crowdPoint(retreatGoal),hostiles)){
                var to=retreatGoal.subtract(p.position()).multiply(1,0,1);
                if(to.lengthSqr()>.01){
                    var candidate=to.normalize().scale(Math.min(step,to.length()));
                    if(supportedWalk(p,candidate)&&observedClearance(nearby,p.position().add(candidate))>=4){
                        if(walkCandidates!=null){walkReusedGoal=true;walkSelectedTravel=to.length();}
                        return candidate;
                    }
                }
            }
            retreatGoal=null;double best=-Double.MAX_VALUE;Vec3 selected=null;var previous=retreatHeading;boolean continued=false;
            var basis=previous==null?lateral:previous;
            // In the first dungeon a prolonged loss of shots used to
            // select an open-looking dead end for hundreds of ticks. Use
            // just the existing 16 supported endpoints and one opponent.
            var seen=originalDungeon&&ticks-lastClassShot>=CLASS_SHOT_SPACING
                    ?nearby.stream().filter(m->p.distanceToSqr(m)<=144)
                            .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null):null;
            double laneBonus=0;
            double[] measured=new double[16];Vec3[] headings=new Vec3[16];int chosen=-1;
            for(int i=0;i<16;i++){
                var heading=basis.yRot((float)(i*Math.PI/8)).normalize();double travel=0;
                int inspected=0;String stop="eight_step_prefix_complete";
                for(int n=1;n<=8;n++){
                    var offset=heading.scale(step*n);inspected=n;
                    if(!supportedWalk(p,offset)){stop="loaded_support_or_collision";break;}
                    if(observedClearance(nearby,p.position().add(offset))<4){stop="danger_radius";break;}
                    travel=step*n;
                }
                observeWalkCandidate(i,heading,inspected,travel,stop);
                measured[i]=travel;headings[i]=heading;
            }
            double floor=NativeJobWalkPlanner.retreatFloor(measured,step,
                    NativeJobWalkPlanner.converging(crowdPoint(p.position()),hostiles));
            for(int i=0;i<16;i++){
                double travel=measured[i];var heading=headings[i];
                if(travel==0||travel+1e-7<floor)continue;
                var goal=p.position().add(heading.scale(travel));
                // A fully supported continuation can still lead back into
                // a pack. Compare all sixteen existing candidate prefixes.
                double score=NativeJobWalkPlanner.retreatScore(crowdPoint(goal),hostiles,travel,
                        heading.dot(lateral),previous==null?0:heading.dot(previous));
                if(nearby.size()>=2)score+=NativeJobWalkPlanner.turningRoom(measured,i,step)
                        -NativeJobWalkPlanner.narrowLaneCost(measured,i)
                        -NativeJobWalkPlanner.flankCost(measured,i,step,nearby.size())
                        -footwork.revisit(crowdPoint(goal),ticks)-NativeJobWalkPlanner.enclosure(crowdPoint(goal),hostiles);
                if(pulsePlan)score+=NativeJobWalkPlanner.frozenCoverage(crowdPoint(goal),hostiles,now,until);
                double bonus=0;
                if(seen!=null&&Double.isFinite(score)&&observedClearance(nearby,goal)>=16){
                    bonus=NativeJobWalkPlanner.firingOpportunity(observedClearance(nearby,goal),
                            firingLane(p,heading.scale(step),seen),firingLane(p,heading.scale(travel),seen));
                    score+=bonus;
                }
                if(score>best){
                    laneBonus=bonus;
                    best=score;selected=heading.scale(step);retreatGoal=goal;chosen=i;
                    continued=previous!=null&&i==0&&travel>=8*step-1e-7;
                    if(walkCandidates!=null)walkSelectedTravel=travel;
                }
            }
            if(selected!=null){
                retreatAt=ticks;retreatHeading=selected.normalize();
                footwork.record(crowdPoint(p.position()),ticks);
                var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("origin",p.position());row.put("supported_goal",retreatGoal);
                row.put("travel",p.position().distanceTo(retreatGoal));row.put("nearest_original_enemy_squared",observedClearance(nearby,retreatGoal));
                row.put("heading",retreatHeading);row.put("previous_heading",previous==null?Vec3.ZERO:previous);row.put("continued_tangent",continued);
                row.put("native_step",step);row.put("maximum_directions",16);row.put("maximum_supported_steps",8);row.put("observed_original_bodies",nearby.size());
                row.put("supported_travel_by_heading",measured);row.put("chosen_index",chosen);
                if(seen!=null){row.put("visible_lane_target",seen.getUUID());row.put("firing_opportunity",laneBonus);}
                row.put("narrow_lane_cost",nearby.size()>=2?NativeJobWalkPlanner.narrowLaneCost(measured,chosen):0);
                row.put("flank_cost",NativeJobWalkPlanner.flankCost(measured,chosen,step,nearby.size()));
                if(retreatInputs.size()<128)retreatInputs.add(row);s.report.put("native_job_last_retained_retreat",row);
            }
            return selected;
        }
        record CrowdEscape(Vec3 offset,List<net.minecraft.world.entity.Mob> bodies,Map<String,Object> observation,
                           int maximumPrefixSteps,int selectedDirection){}
        CrowdEscape crowdedEscape(ServerPlayer p,Vec3 lateral,double step,List<net.minecraft.world.entity.Mob> nearby){
            crowdGreedyInspected=0;crowdGreedyHeadings=new ArrayList<>();crowdGreedyFirstClear=new ArrayList<>();crowdGreedyRays=new ArrayList<>();
            if(walkCandidates!=null)walkPlanner="crowded_escape";
            // One last-only decision supplements the unchanged20-tick history.
            // Cache the existing clearance pass, at most64 original bodies;
            // no second position/collision/support/LOS query is introduced.
            var directionBodies=new ArrayList<Map<String,Object>>();var directionOrigin=p.position();
            double before=nearby.stream().mapToDouble(m->{var position=m.position();
                directionBodies.add(Map.of("id",m.getUUID(),"native_entity_id",m.getId(),"position",position));
                return position.distanceToSqr(directionOrigin);}).min().orElse(64);
            var directions=new ArrayList<Map<String,Object>>();crowdDirectionDecision=new LinkedHashMap<>();
            crowdDirectionDecision.put("native_tick",s.server.getTickCount());crowdDirectionDecision.put("origin",directionOrigin);
            crowdDirectionDecision.put("native_step",step);crowdDirectionDecision.put("bodies",List.copyOf(directionBodies));
            crowdDirectionDecision.put("nearest_original_enemy_squared_before",before);
            crowdDirectionDecision.put("limits",Map.of("retained_decisions",1,"directions",16,"steps_per_direction",8,"bodies",LIVE_ENEMY_LIMIT));
            crowdDirectionDecision.put("candidate_directions",List.of());
            if(nearby.isEmpty()||before>=4){crowdDirectionDecision.put("scan_status","not_crowded");return null;}
            // The original aed34723 actor became surrounded. Every safe
            // retreat was correctly refused once an enemy was within2 blocks,
            // then the unscored lateral fallback reversed near the doorway.
            // Keep that safe-retreat requirement intact. Separately choose an
            // ordinary short input which improves the current crowded body's
            // clearance, without claiming that it has already reached safety.
            Vec3 previous=ticks-crowdEscapeAt<=12?crowdEscapeHeading:null;
            Vec3 basis=previous==null?lateral:previous;
            crowdDirectionDecision.put("previous_heading",previous==null?Vec3.ZERO:previous);
            if(basis.lengthSqr()<1e-8){crowdDirectionDecision.put("scan_status","no_basis");return null;}
            Vec3 selected=null;double best=-Double.MAX_VALUE,selectedTravel=0,selectedClearance=before;
            int selectedDirection=-1,maximumPrefixSteps=0;
            for(int i=0;i<16;i++){
                var heading=basis.yRot((float)(i*Math.PI/8)).normalize();double travel=0,clearance=before;
                crowdGreedyHeadings.add(heading);
                int inspected=0,acceptedSteps=0;String stop="eight_step_prefix_complete";
                var evaluatedSteps=new ArrayList<Map<String,Object>>();
                for(int n=1;n<=8;n++){
                    var offset=heading.scale(step*n);double next=observedClearance(nearby,p.position().add(offset));inspected=n;
                    crowdGreedyInspected++;boolean supported=supportedWalk(p,offset);if(n==1)crowdGreedyFirstClear.add(supported);
                    var evaluated=new LinkedHashMap<String,Object>();evaluated.put("step",n);evaluated.put("supported",supported);
                    evaluated.put("clearance_squared",next);evaluated.put("previous_clearance_squared",clearance);
                    evaluated.put("clearance_guard_rejected","unevaluated");evaluatedSteps.add(evaluated);
                    if(!supported){stop="loaded_support_or_collision";break;}
                    boolean clearanceRejected=next<=clearance+1e-7;evaluated.put("clearance_guard_rejected",clearanceRejected);
                    if(clearanceRejected){stop="no_clearance_gain";break;}
                    travel=step*n;clearance=next;acceptedSteps=n;
                }
                maximumPrefixSteps=Math.max(maximumPrefixSteps,acceptedSteps);
                crowdGreedyRays.add(new NativeJobWalkPlanner.GreedyRay(crowdPoint(heading),inspected,acceptedSteps,crowdGreedyFirstClear.get(i)));
                observeWalkCandidate(i,heading,inspected,travel,stop);
                var candidate=new LinkedHashMap<String,Object>();candidate.put("direction",i);candidate.put("heading",heading);
                candidate.put("inspected_steps",inspected);candidate.put("accepted_prefix_travel",travel);candidate.put("stopped_by",stop);
                candidate.put("evaluated_steps",List.copyOf(evaluatedSteps));candidate.put("score","unevaluated");directions.add(candidate);
                if(travel==0)continue;
                double score=4*travel+Math.min(clearance-before,16)+(previous==null?0:2*heading.dot(previous));
                candidate.put("score",score);
                if(score>best){best=score;selected=heading.scale(step);selectedTravel=travel;selectedClearance=clearance;if(walkCandidates!=null)walkSelectedTravel=travel;selectedDirection=i;}
                if(previous!=null&&i==0&&travel>=8*step-1e-7)break;
            }
            crowdDirectionDecision.put("candidate_directions",List.copyOf(directions));
            crowdDirectionDecision.put("scan_status",selected==null?"no_admissible_direction":"selected");
            crowdDirectionDecision.put("selected_direction",selectedDirection);crowdDirectionDecision.put("selected_prefix_travel",selectedTravel);
            if(selected==null)return null;
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("input","ServerboundMovePlayerPacket.PosRot");
            row.put("origin",p.position());row.put("requested",p.position().add(selected));row.put("native_step",step);
            row.put("nearest_original_enemy_squared_before",before);row.put("nearest_original_enemy_squared_requested",observedClearance(nearby,p.position().add(selected)));
            row.put("planned_travel",selectedTravel);row.put("planned_clearance_squared",selectedClearance);
            row.put("heading",selected.normalize());row.put("previous_heading",previous==null?Vec3.ZERO:previous);
            row.put("maximum_directions",16);row.put("maximum_supported_steps",8);row.put("loaded_supported_request",supportedWalk(p,selected));
            row.put("health_before",p.getHealth());row.put("mana_before",HunterMana.current(p));
            row.put("bodies",nearby.stream().map(m->Map.of("id",m.getUUID(),"position",m.position(),"visible",p.hasLineOfSight(m),
                    "current",p.serverLevel().getEntity(m.getUUID())==m,"alive",m.isAlive())).toList());
            return new CrowdEscape(selected,List.copyOf(nearby),row,maximumPrefixSteps,selectedDirection);
        }
        void observeCrowdedInput(ServerPlayer p,CrowdEscape choice,Vec3 origin,double step){
            var row=choice.observation();var actual=p.position();double travel=actual.distanceTo(origin);
            double before=((Number)row.get("nearest_original_enemy_squared_before")).doubleValue();
            double after=observedClearance(choice.bodies(),actual);boolean moved=travel>1e-7;
            check(travel<=step+1e-6&&Math.abs(actual.y-origin.y)<1e-7&&supportedWalk(p,Vec3.ZERO)
                            &&!p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext(),
                    "A crowded escape is only an original bounded supported native walking input, never a teleport or collision bypass");
            check(!moved||after>before+1e-7,"An accepted crowded walking input must actually improve current observed clearance");
            check(p.getHealth()==((Number)row.get("health_before")).floatValue()&&HunterMana.current(p)==((Number)row.get("mana_before")).doubleValue(),
                    "Ordinary crowded footwork cannot heal the body or alter its native mana");
            row.put("actual",actual);row.put("actual_travel",travel);row.put("nearest_original_enemy_squared_after",after);
            row.put("native_moved",moved);row.put("loaded_supported_actual",true);row.put("actual_block_collision",false);
            row.put("health_after",p.getHealth());row.put("mana_after",HunterMana.current(p));
            if(moved){crowdEscapeHeading=actual.subtract(origin).normalize();crowdEscapeAt=ticks;}
            if(crowdEscapeInputs.size()<256)crowdEscapeInputs.add(row);s.report.put("native_job_last_crowd_escape",row);
        }
        static final class CrowdPassageState {
            final NativeJobWalkPlanner.CrowdRoute route;final Set<UUID> bodies;final int id;
            final String admissionReason;final Map<String,Object> singleStepGreedy;
            int completed;boolean closed;
            CrowdPassageState(NativeJobWalkPlanner.CrowdRoute route,List<net.minecraft.world.entity.Mob> bodies,int id){
                this(route,bodies,id,"null_greedy",Map.of());
            }
            CrowdPassageState(NativeJobWalkPlanner.CrowdRoute route,List<net.minecraft.world.entity.Mob> bodies,int id,
                              String admissionReason,Map<String,Object> singleStepGreedy){
                this.route=route;this.bodies=Set.copyOf(bodies.stream().map(net.minecraft.world.entity.Entity::getUUID).toList());this.id=id;
                this.admissionReason=admissionReason;this.singleStepGreedy=Map.copyOf(singleStepGreedy);
            }
        }
        record CrowdPassage(Vec3 offset,List<net.minecraft.world.entity.Mob> bodies,Map<String,Object> observation){}
        static NativeJobWalkPlanner.Point crowdPoint(Vec3 p){return new NativeJobWalkPlanner.Point(p.x,p.y,p.z);}
        static Vec3 crowdVector(NativeJobWalkPlanner.Point p){return new Vec3(p.x(),p.y(),p.z());}
        static List<NativeJobWalkPlanner.Point> crowdPoints(List<net.minecraft.world.entity.Mob> bodies){return bodies.stream().map(m->crowdPoint(m.position())).toList();}
        boolean supportedCrowdSegment(ServerPlayer p,NativeJobWalkPlanner.Point from,NativeJobWalkPlanner.Point to){
            var level=p.serverLevel();var a=crowdVector(from).subtract(p.position());var b=crowdVector(to).subtract(p.position());
            if(Math.abs(from.y()-p.getY())>1e-7||Math.abs(to.y()-p.getY())>1e-7
                    ||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(a).minmax(p.getBoundingBox().move(b))))return false;
            // Every centre-support cell crossed by this short swept segment
            // remains native loaded/sturdy floor, including diagonal corners.
            int y=(int)Math.floor(from.y())-1;
            for(int x=(int)Math.floor(Math.min(from.x(),to.x()));x<=(int)Math.floor(Math.max(from.x(),to.x()));x++)
                for(int z=(int)Math.floor(Math.min(from.z(),to.z()));z<=(int)Math.floor(Math.max(from.z(),to.z()));z++){
                    var support=new BlockPos(x,y,z);
                    if(!level.hasChunkAt(support)||!level.getBlockState(support).isFaceSturdy(level,support,net.minecraft.core.Direction.UP))return false;
                }
            return true;
        }
        CrowdPassage retainedCrowdPassage(ServerPlayer p,double step,List<net.minecraft.world.entity.Mob> nearby){
            var state=crowdPassageState;if(state==null||state.closed)return null;
            if(state.route.step()!=step||!state.bodies.equals(Set.copyOf(nearby.stream().map(net.minecraft.world.entity.Entity::getUUID).toList()))){state.closed=true;return null;}
            var check=NativeJobWalkPlanner.crowdContinuation(state.route,state.completed,crowdPoint(p.position()),s.server.getTickCount(),crowdPoints(nearby),
                    (from,to)->supportedCrowdSegment(p,from,to));
            if(!check.valid()){state.closed=true;return null;}
            return crowdPassageChoice(p,nearby,false,0,check.inspected(),check.minimumDistance(),check.endpointDistance());
        }
        CrowdPassage beginCrowdPassage(ServerPlayer p,double step,List<net.minecraft.world.entity.Mob> nearby){
            // Only the actual null result of the unchanged greedy search can
            // enter this separate policy. A failed commitment cannot renew its
            // approach allowance before normal movement recovers its old goal.
            if(crowdGreedyInspected!=16||crowdGreedyHeadings.size()!=16||crowdGreedyFirstClear.size()!=16||nearby.isEmpty())return null;
            if(crowdPassageState!=null){
                if(Math.sqrt(observedClearance(nearby,p.position()))<crowdPassageState.route.requiredDistance())return null;
                crowdPassageState=null;
            }
            var result=NativeJobWalkPlanner.crowdRoute(crowdPoint(p.position()),crowdGreedyHeadings.stream().map(JobJourney::crowdPoint).toList(),
                    step,crowdPoints(nearby),crowdGreedyInspected,false,s.server.getTickCount(),(from,to)->supportedCrowdSegment(p,from,to));
            if(result.route()==null)return null;
            crowdPassageState=new CrowdPassageState(result.route(),nearby,++crowdPassageSequence);
            return crowdPassageChoice(p,nearby,true,crowdGreedyInspected,result.inspected(),result.minimumDistance(),result.endpointDistance());
        }
        CrowdPassage compareSingleStepPassage(ServerPlayer p,double step,List<net.minecraft.world.entity.Mob> nearby,CrowdEscape greedy){
            // A complete scan can have improving one-step inputs but no
            // continuing greedy prefix. Compare a genuinely longer verified
            // passage using only the remainder of the same128 inspections.
            // Failure retains the exact scored greedy choice and its observer.
            if(greedy.maximumPrefixSteps()!=1||crowdGreedyRays.size()!=16||nearby.isEmpty())return null;
            if(crowdPassageState!=null){
                if(Math.sqrt(observedClearance(nearby,p.position()))<crowdPassageState.route.requiredDistance())return null;
                crowdPassageState=null;
            }
            var result=NativeJobWalkPlanner.crowdRouteAfterSingleStep(crowdPoint(p.position()),crowdGreedyRays,step,crowdPoints(nearby),
                    crowdGreedyInspected,greedy.selectedDirection(),s.server.getTickCount(),(from,to)->supportedCrowdSegment(p,from,to));
            crowdDirectionDecision.put("passage_comparison",Map.of("admission_reason","single_step_dead_end",
                    "greedy_inspected",crowdGreedyInspected,"segment_inspections",result.inspected(),"maximum_segment_inspections",128,
                    "selected_owner",result.route()==null?"greedy":"passage"));
            if(result.route()==null)return null;
            var proof=Map.<String,Object>of("selected_direction",greedy.selectedDirection(),
                    "previous_heading",crowdDirectionDecision.get("previous_heading"),"candidate_directions",crowdDirectionDecision.get("candidate_directions"));
            crowdPassageState=new CrowdPassageState(result.route(),nearby,++crowdPassageSequence,"single_step_dead_end",proof);
            return crowdPassageChoice(p,nearby,true,crowdGreedyInspected,result.inspected(),result.minimumDistance(),result.endpointDistance());
        }
        CrowdPassage crowdPassageChoice(ServerPlayer p,List<net.minecraft.world.entity.Mob> nearby,boolean admitted,int greedyInspected,
                                        int totalInspected,double minimum,double endpoint){
            var state=crowdPassageState;var route=state.route;var requested=crowdVector(route.at(state.completed+1));
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("input","ServerboundMovePlayerPacket.PosRot");
            row.put("route_id",state.id);row.put("admitted",admitted);row.put("started_at",route.startedAt());row.put("expires_at",route.expiresAt());
            row.put("admission_reason",state.admissionReason);row.put("single_step_greedy",admitted?state.singleStepGreedy:Map.of());
            row.put("route_origin",crowdVector(route.origin()));row.put("heading",crowdVector(route.heading()));row.put("native_step",route.step());
            row.put("route_steps",route.steps());row.put("completed_inputs",state.completed);row.put("initial_distance",route.initialDistance());
            row.put("minimum_distance",route.minimumDistance());row.put("required_distance",route.requiredDistance());
            row.put("origin",p.position());row.put("requested",requested);row.put("endpoint",crowdVector(route.at(route.steps())));
            row.put("current_suffix_minimum_distance",minimum);row.put("current_endpoint_distance",endpoint);
            row.put("greedy_inspected",greedyInspected);row.put("segment_inspections",totalInspected);row.put("maximum_segment_inspections",128);
            row.put("full_remaining_native_geometry_verified",true);row.put("health_before",p.getHealth());row.put("mana_before",HunterMana.current(p));
            var candidates=new ArrayList<Map<String,Object>>();
            if(admitted&&state.admissionReason.equals("null_greedy"))for(int i=0;i<crowdGreedyHeadings.size();i++)candidates.add(Map.of("heading",crowdGreedyHeadings.get(i),"native_supported_first_step",crowdGreedyFirstClear.get(i)));
            row.put("null_greedy_candidates",candidates);
            row.put("bodies",nearby.stream().map(m->Map.of("id",m.getUUID(),"position",m.position(),"visible",p.hasLineOfSight(m),
                    "current",p.serverLevel().getEntity(m.getUUID())==m,"alive",m.isAlive())).toList());
            if(walkCandidates!=null){walkPlanner="crowded_passage";walkSelectedTravel=(route.steps()-state.completed)*route.step();}
            return new CrowdPassage(requested.subtract(p.position()),List.copyOf(nearby),row);
        }
        void observeCrowdPassage(ServerPlayer p,CrowdPassage choice,Vec3 origin,double step){
            var state=crowdPassageState;var row=choice.observation();var actual=p.position();double travel=actual.distanceTo(origin);
            double clearance=Math.sqrt(observedClearance(choice.bodies(),actual));
            double actualMinimum=NativeJobWalkPlanner.crowdSegmentDistance(crowdPoints(choice.bodies()),crowdPoint(origin),crowdPoint(actual));
            check(travel<=step+1e-6&&Math.abs(actual.y-origin.y)<1e-7&&supportedWalk(p,Vec3.ZERO)
                            &&!p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext(),
                    "A crowded passage remains one bounded ordinary supported native input with actual collision checks");
            check(actualMinimum+1e-7>=state.route.minimumDistance(),"Accepted passage movement cannot cross its original fixed approach floor");
            check(p.getHealth()==((Number)row.get("health_before")).floatValue()&&HunterMana.current(p)==((Number)row.get("mana_before")).doubleValue(),
                    "Ordinary passage footwork cannot heal the body or change native mana");
            boolean exact=actual.distanceToSqr((Vec3)row.get("requested"))<=1e-12;
            if(exact)state.completed++;else state.closed=true;
            if(state.completed==state.route.steps())state.closed=true;
            row.put("actual",actual);row.put("actual_travel",travel);row.put("actual_distance",clearance);row.put("exact_requested_step",exact);
            row.put("actual_segment_minimum_distance",actualMinimum);
            row.put("loaded_supported_actual",true);row.put("actual_block_collision",false);row.put("route_continues",!state.closed);
            row.put("health_after",p.getHealth());row.put("mana_after",HunterMana.current(p));
            if(crowdPassageInputs.size()<128)crowdPassageInputs.add(row);s.report.put("native_job_last_crowd_passage",row);
        }
        void cast(ServerPlayer p,String id){
            if(AbilityCooldowns.remainingTicks(p,"huntersgates",id)>0)return;
            var ability=PowerCatalog.get().abilities().get(id);check(ability!=null&&HunterSkills.hasLearned(p,ability.name()),"Only normally learned native roots may enter the original cast registry");
            HunterAbilityRegistry.cast(p,ability.name());
        }
        void aim(ServerPlayer p,net.minecraft.world.entity.Entity target){
            var delta=target.getBoundingBox().getCenter().subtract(p.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z)),pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
        }
        // Diagnostic observations reuse decisions already made by the ordinary
        // pilot. They never request another route, collision/LOS query or input.
        void observeWalkCandidate(int direction,Vec3 heading,int inspected,double travel,String stop){
            if(walkCandidates!=null)walkCandidates.add(Map.of("direction",direction,"heading",heading,
                    "inspected_steps",inspected,"accepted_prefix_travel",travel,"stopped_by",stop));
        }
        Map<String,Object> walkDecision(ServerPlayer p,net.minecraft.world.entity.Entity target,List<net.minecraft.world.entity.Mob> bodies,
                List<UUID> steeringBodies,int routeLength,List<BlockPos> routePrefix,double step){
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("player_ticks",p.tickCount);
            row.put("reason",routeLength>0?"visible_threat_cleared_route":"selected_prefix_at_most_two_steps");
            row.put("origin",p.position());row.put("actor_bounds",p.getBoundingBox());row.put("original_target",target.getUUID());
            row.put("route_length_before_clear",routeLength);row.put("route_prefix_before_clear",routePrefix);
            row.put("route_target",walkingTarget);row.put("route_age_ticks",ticks-walkingRouteAt);
            row.put("planner",walkPlanner);row.put("native_step",step);row.put("selected_travel",walkSelectedTravel);
            row.put("reused_retreat_goal",walkReusedGoal);row.put("candidate_directions",List.copyOf(walkCandidates));
            row.put("steering_body_ids",steeringBodies);row.put("already_observed_bodies",bodies.size());
            row.put("bodies",bodies.stream().limit(LIVE_ENEMY_LIMIT).map(m->Map.of("id",m.getUUID(),"type",EntityType.getKey(m.getType()).toString(),
                    "position",m.position(),"bounds",m.getBoundingBox(),"health",m.getHealth())).toList());
            return row;
        }
        void keepWalkDecision(Map<String,Object> row){
            walkDecisionCount++;walkDecisions.add(row);
            while(walkDecisions.size()>12)walkDecisions.removeFirst();
            var json=new GsonBuilder().setPrettyPrinting().create();
            while(true){
                String value=json.toJson(walkDecisions);
                // Include the enclosing report's extra indentation and key.
                walkObservationBytes=value.getBytes(StandardCharsets.UTF_8).length+(int)value.lines().count()*2+128;
                if(walkObservationBytes<=196_608)break;
                walkDecisions.removeFirst();
            }
            s.report.put("native_job_walk_decision_observed_count",walkDecisionCount);
            s.report.put("native_job_walk_decision_retained_byte_bound",walkObservationBytes);
        }
        void move(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean approach){
            move(p,target,approach,List.of());
        }
        void move(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean approach,List<net.minecraft.world.entity.Mob> observedBodies){
            if(!p.level().dimension().equals(walkingWorld)){
                stopMining(p,"original_world_changed");doorway=null;walkingRoute.clear();retreatGoal=null;retreatHeading=null;footwork.clear();crowdEscapeHeading=null;crowdPassageState=null;walkingWorld=p.level().dimension();lastOpenShot=null;
            }
            if(!approach)interruptDoorwayForVisibleHostile(p,target);
            if(continueDoorway(p))return;
            var delta=target.getBoundingBox().getCenter().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
            var horizontal=target.position().subtract(p.position()).multiply(1,0,1);var direction=horizontal.lengthSqr()<1e-6?Vec3.ZERO:horizontal.normalize();
            if(!approach&&horizontal.lengthSqr()<=18*18&&p.hasLineOfSight(target)){
                // A visible body does not establish a clear ranged muzzle.
                // Continue ordinary lateral footwork inside casting distance;
                // standing on one obstructed cell otherwise stalls the run.
                var lateral=new Vec3(direction.z,0,-direction.x);
                direction=direction.scale(horizontal.lengthSqr()<64?-.7:horizontal.lengthSqr()>144?.35:0).add(lateral).normalize();
            }
            // a20308bda kept the sprint key down even during nine actual
            // starvation ticks. Release it between close, visible threats.
            int food=p.getFoodData().getFoodLevel();
            boolean sprint=!approach&&(observedBodies.isEmpty()?food>6:
                    ChamberRetreat.sprintFromContact(food,horizontal.lengthSqr(),p.hasLineOfSight(target),p.isSprinting()));
            if(p.isSprinting()!=sprint){
                var action=sprint?net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING
                        :net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.STOP_SPRINTING;
                p.connection.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(p,action));
            }
            double step=p.isSprinting()?.28:.18;
            var offset=direction.scale(step);var destination=p.position().add(offset);var level=p.serverLevel();var feet=BlockPos.containing(destination);
            if(breaking!=null&&!level.getBlockState(breaking).is(Blocks.IRON_BARS))breaking=null;
            boolean blocked=!level.hasChunkAt(feet)||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(offset));
            boolean visibleThreat=!approach&&p.hasLineOfSight(target);
            boolean observeWalk=visibleThreat&&!observedBodies.isEmpty()&&ticks>=nextWalkObservation;
            walkCandidates=observeWalk?new ArrayList<>():null;walkPlanner="none";walkSelectedTravel=0;walkReusedGoal=false;
            crowdDirectionDecision=null;
            if(observeWalk)nextWalkObservation=ticks+20;
            List<UUID> steeringBodies=List.of();List<BlockPos> cancelledPrefix=List.of();int cancelledLength=0;
            CrowdEscape crowded=null;CrowdPassage passage=null;
            if(!visibleThreat&&crowdPassageState!=null)crowdPassageState.closed=true;
            if(visibleThreat){
                stopMining(p);
                if(horizontal.lengthSqr()<64){
                    // Bounded ordinary steering from current perceived bodies,
                    // not teleports, future attack knowledge or mob AI changes.
                    var nearby=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(12),
                            m->m.isAlive()&&(nativeEnemies.contains(m.getUUID())||chamberEnemies.values().stream().anyMatch(ids->ids.contains(m.getUUID())))&&p.hasLineOfSight(m));
                    check(nearby.size()<=64,"Current native retreat observation remains bounded");
                    if(observeWalk)steeringBodies=nearby.stream().map(net.minecraft.world.entity.Entity::getUUID).toList();
                    // Safe retreats retain their>=2block assertion. Crowded
                    // greedy/passage work shares one128-inspection budget and
                    // emits only the selected owner's ordinary native input.
                    Vec3 selected;
                    if(observedClearance(nearby,p.position())<4){
                        boolean hadPassage=crowdPassageState!=null&&!crowdPassageState.closed;
                        passage=retainedCrowdPassage(p,step,nearby);selected=passage==null?null:passage.offset();
                        if(hadPassage&&passage==null){
                            // Cancellation consumes this decision. Do not add
                            // another128-segment search or an unchecked lateral
                            // input after the current suffix has been refused.
                            selected=Vec3.ZERO;
                        }else if(passage==null){
                            crowded=crowdedEscape(p,direction,step,nearby);selected=crowded==null?null:crowded.offset();
                            if(crowded==null){passage=beginCrowdPassage(p,step,nearby);selected=passage==null?null:passage.offset();}
                            else if(crowded.maximumPrefixSteps()==1){
                                passage=compareSingleStepPassage(p,step,nearby,crowded);
                                if(passage!=null){selected=passage.offset();crowded=null;}
                            }
                        }
                        // Both bounded crowd planners can refuse every input.
                        // That refusal consumes this decision: the generic lateral
                        // fallback otherwise undoes the last safe step into melee.
                    }else{
                        if(crowdPassageState!=null)crowdPassageState.closed=true;
                        selected=reacquireShot(p,step,nearby,observedBodies);
                        if(selected==null)selected=retainedRetreat(p,direction,step,nearby,!observedBodies.isEmpty());
                    }
                    // Tick 1609 in the fd73694f7 run rejected every heading,
                    // then the default strafe closed a 2.09 gap to 1.87.
                    // Hold facing and casting when no supported retreat exists.
                    offset=selected==null?Vec3.ZERO:selected;
                    destination=p.position().add(offset);feet=BlockPos.containing(destination);blocked=false;
                }
                // Walk around actual collision rather than beginning another
                // long mining action while a visible enemy is attacking.
                if(blocked){
                    for(double angle:new double[]{Math.PI/4,-Math.PI/4,Math.PI/2,-Math.PI/2,3*Math.PI/4,-3*Math.PI/4,Math.PI}){
                        var alternate=offset.yRot((float)angle);var at=p.position().add(alternate);var support=BlockPos.containing(at);
                        if(!level.hasChunkAt(support)||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(alternate))
                                ||!level.getBlockState(support.below()).isFaceSturdy(level,support.below(),net.minecraft.core.Direction.UP))continue;
                        destination=at;feet=support;blocked=false;break;
                    }
                }
            }
            if(!visibleThreat&&(blocked||!walkingRoute.isEmpty())){
                var routed=routedStep(p,target,step);if(routed!=null)offset=routed;
                destination=p.position().add(offset);feet=BlockPos.containing(destination);
                blocked=!level.hasChunkAt(feet)||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(offset));
            }else if(visibleThreat){
                if(observeWalk){cancelledLength=walkingRoute.size();cancelledPrefix=walkingRoute.stream().limit(32).toList();}
                walkingRoute.clear();
            }
            if(blocked&&!visibleThreat&&offset.lengthSqr()>0){
                var moved=p.getBoundingBox().move(offset);BlockPos obstacle=null;
                for(int y=(int)Math.floor(moved.maxY);y>=(int)Math.floor(moved.minY)&&obstacle==null;y--)for(int x=(int)Math.floor(moved.minX);x<=(int)Math.floor(moved.maxX)&&obstacle==null;x++)for(int z=(int)Math.floor(moved.minZ);z<=(int)Math.floor(moved.maxZ)&&obstacle==null;z++){
                    var at=new BlockPos(x,y,z);if(!level.hasChunkAt(at)||!level.getBlockState(at).is(Blocks.IRON_BARS))continue;
                    for(var shape:level.getBlockState(at).getCollisionShape(level,at).toAabbs())if(shape.move(x,y,z).intersects(moved)){obstacle=at;break;}
                }
                if(obstacle!=null){
                    var aim=obstacle.getCenter().subtract(p.getEyePosition());yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
                    if(breakNativeBars(p,obstacle))doorway=new BlockPos(obstacle.getX(),(int)Math.floor(p.getY()),obstacle.getZ());
                }
            }
            if(blocked||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP))destination=p.position();
            Map<String,Object> decision=observeWalk&&(cancelledLength>0||(!walkPlanner.equals("none")&&walkSelectedTravel<=2*step+1e-7))
                    ?walkDecision(p,target,observedBodies,steeringBodies,cancelledLength,cancelledPrefix,step):null;
            var origin=p.position();
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(destination.x,destination.y,destination.z,yaw,pitch,p.onGround()));
            if(crowded!=null)observeCrowdedInput(p,crowded,origin,step);
            if(passage!=null)observeCrowdPassage(p,passage,origin,step);
            s.report.put("native_job_last_ordinary_walk",Map.of("native_tick",s.server.getTickCount(),"origin",origin,"requested",destination,"after_packet",p.position(),"actual_block_collision",p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext()));
            if(crowdDirectionDecision!=null){
                crowdDirectionDecision.put("following_passage",passage!=null);
                crowdDirectionDecision.put("ordinary_input",s.report.get("native_job_last_ordinary_walk"));
                s.report.put("native_job_last_crowd_direction_decision",Map.copyOf(crowdDirectionDecision));
            }
            if(decision!=null){decision.put("ordinary_input",s.report.get("native_job_last_ordinary_walk"));keepWalkDecision(decision);}
            walkCandidates=null;
        }
        void finish()throws Exception{if(damage!=null){damage.close();damage=null;}s.finish();}
    }
    /** Independent four-action physics proof; no additional combat-journey
     * time or exception to native cooldown/resource/collision/control guards. */
    private static final class GravityJourney {
        final Scenario s;final List<Map<String,Object>> actions=new ArrayList<>();
        final RangedPreferences.GravityAction[] order={RangedPreferences.GravityAction.WELL,RangedPreferences.GravityAction.CRUSH,RangedPreferences.GravityAction.REPULSION,RangedPreferences.GravityAction.GRIP};
        int ticks,index,requestedAt,nativeTick,firstMotion,resistanceAt;double resistanceMana;int resistanceCooldown;double beforeMana,maxDisplacement;float beforeHealth;Vec3 origin,direction;
        RangedGravityController source;NativeCastCommits.Subscription watch;FamilyDamageObservations.Subscription damage;
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();final List<FamilyExecution.PaidDamage> facts=new ArrayList<>();
        final List<Map<String,Object>> samples=new ArrayList<>();
        GravityJourney(Scenario s){this.s=s;s.custody();s.report.put("native_gravity_actions",actions);}
        void tick()throws Exception{
            ticks++;check(ticks<1100,"Separate bounded native gravity journey timed out");s.player.acknowledge();var p=s.player.p;
            if(index==order.length){
                if(resistanceAt==0){
                    if(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")>0)return;
                    s.target=new PhysicsTarget(s.server.overworld());s.target.setPos(.5,ARENA_FEET,10.5);s.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                    check(s.server.overworld().addFreshEntity(s.target)&&s.target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).getValue()==1,"Actual native fully resistant original body required");
                    resistanceAt=ticks;resistanceMana=HunterMana.current(p);resistanceCooldown=AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip");
                    var input=new MonarchControlPacket.Input(s.player.controls.session(),5,8,MonarchInputArbiter.Kind.TAP.ordinal(),5);
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(input));return;
                }
                check(HunterMana.current(p)==resistanceMana&&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")==resistanceCooldown
                        &&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,
                        "Original full native resistance must reject ineffective gravity before payment/cooldown/source or shared capacity");
                if(ticks-resistanceAt<4)return;
                s.target.discard();s.report.put("native_gravity_full_resistance_rejected_without_payment",true);s.report.put("native_gravity_all_four_actions",true);s.finish();return;
            }
            if(requestedAt==0){
                check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Next gravity action starts without inherited capacity/source");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")>0)return;
                begin();return;
            }
            if(receipts.isEmpty()){check(ticks-requestedAt<10,"Original native gravity input must commit promptly");return;}
            if(source==null){
                var found=s.server.overworld().getEntitiesOfClass(RangedGravityController.class,p.getBoundingBox().inflate(8),e->e.ownedBy(p));
                check(found.size()==1&&found.getFirst().fundedActive()&&found.getFirst().leaseValid(),"One original genuinely paid gravity source required");source=found.getFirst();
                check(beforeMana-HunterMana.current(p)==receipts.getFirst().paidAmount()&&s.target.position().distanceToSqr(origin)<1e-8&&s.target.getHealth()==beforeHealth,
                        "Original native debit precedes every gravity impulse/damage");
            }
            int elapsed=s.server.getTickCount()-nativeTick;var target=s.target;
            check(!target.isNoAi()&&!target.isNoGravity()&&!target.noPhysics&&!target.isInvulnerable(),"Gravity cannot install NoAI/NoGravity/noclip/immunity");
            var sample=new LinkedHashMap<String,Object>();sample.put("native_tick",s.server.getTickCount());sample.put("elapsed",elapsed);sample.put("position",target.position());sample.put("velocity",target.getDeltaMovement());sample.put("on_ground",target.onGround());sample.put("health",target.getHealth());sample.put("controls",source.observations());samples.add(sample);
            double moved=target.position().distanceTo(origin);maxDisplacement=Math.max(maxDisplacement,moved);if(moved>.01&&firstMotion==0)firstMotion=elapsed;
            if(elapsed<6)check(moved<.001&&target.getHealth()==beforeHealth,"Original gravity preparation must precede native motion and damage");
            check(receipts.size()==1,"Native input replay cannot fund another gravity source");
            if(elapsed<64)return;
            check(source.isRemoved()&&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,
                    "Finite action releases actual source and original shared utility capacity");
            check(firstMotion>=6&&firstMotion<40&&source.observations().size()==1&&source.observations().getFirst().id().equals(target.getUUID())&&source.observations().getFirst().ended(),"Real original body must move after charge and its exact source-owned control interval must end");
            var action=order[index];var row=new LinkedHashMap<String,Object>();row.put("action",action.name());row.put("native_entry_price",receipts.getFirst().paidAmount());row.put("native_debit",beforeMana-receiptBankAfter);
            row.put("original_target",target.getUUID().toString());row.put("native_entry_tick",nativeTick);row.put("first_motion_after_native_ticks",firstMotion);row.put("actual_displacement",maxDisplacement);row.put("terminal_displacement",moved);row.put("samples",List.copyOf(samples));
            row.put("original_flags_preserved",true);row.put("source_control_capacity_released",true);row.put("native_input_replay_rejected",true);
            if(action==RangedPreferences.GravityAction.CRUSH){
                var control=source.observations().getFirst();
                check(control.lifted()&&control.slammed()&&control.damageAttempted()&&control.peakY()-control.initialY()>.5,
                        "Crush damage requires actual original lift, native downward impulse and real supported landing");
                check(!facts.isEmpty()&&target.getHealth()<beforeHealth&&facts.stream().allMatch(f->f.originalTarget()==target&&f.actor()==p&&f.nativeInvocation().equals(receipts.getFirst().eventId())
                        &&f.entryManaPaid()==receipts.getFirst().paidAmount()&&f.nativeServerTick()-nativeTick>=6),"Actual native Crush landing must cause attributable original paid damage");
                row.put("actual_health_lost",beforeHealth-target.getHealth());row.put("paid_native_damage_facts",facts.size());row.put("actual_lift_and_slam_before_damage",true);row.put("peak_lift",control.peakY()-control.initialY());
            }else{
                check(facts.isEmpty()&&target.getHealth()==beforeHealth,"Positional gravity must not add a hidden damage budget");
                double projection=target.position().subtract(origin).dot(action==RangedPreferences.GravityAction.WELL?new Vec3(0,0,-1):direction);
                check(projection>.1,"Native actual displacement must follow the deliberately selected force direction");row.put("directional_displacement",projection);row.put("no_hidden_damage",true);
                if(action==RangedPreferences.GravityAction.REPULSION)check(source.observations().getFirst().impulses()==1,"Repulsion is one real separately paid push, not repeated free forces");
            }
            actions.add(row);watch.close();damage.close();target.discard();source=null;requestedAt=0;receipts.clear();facts.clear();samples.clear();firstMotion=0;maxDisplacement=0;index++;
        }
        double receiptBankAfter;
        void begin(){
            var p=s.player.p;var action=order[index];var old=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var selected=RangedWheelFields.GRAVITY.apply(old,action.ordinal());var gr=selected.gravity();
            var request=new RangedPreferences(selected.revision(),selected.gaster(),selected.bones(),new RangedPreferences.Gravity(gr.action(),1,gr.intensity(),gr.durationTicks()),selected.utility(),selected.authority(),selected.spending(),selected.reserveMana(),selected.automaticDodge());
            check(RangedPreferencesStore.update(p,old.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Deliberate manual gravity action must use original saved revision check");
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().gravity().action()==action,"Native cast must honor exact saved gravity action");
            for(int x=-8;x<=8;x++)for(int z=-8;z<=32;z++)s.server.overworld().setBlockAndUpdate(new BlockPos(x,ARENA_FEET-1,z),Blocks.STONE.defaultBlockState());
            p.teleportTo(.5,ARENA_FEET,.5);p.setYRot(action==RangedPreferences.GravityAction.GRIP?90:0);p.setXRot(0);s.player.acknowledge();direction=p.getLookAngle();
            s.target=new PhysicsTarget(s.server.overworld());s.target.setPos(.5,ARENA_FEET,10.5);s.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);s.target.setHealth(5000);
            check(s.server.overworld().addFreshEntity(s.target),"Fresh actual original native body isolates this paid action");origin=s.target.position();beforeHealth=s.target.getHealth();beforeMana=HunterMana.current(p);requestedAt=ticks;
            watch=NativeCastCommits.observe(p,80,r->{check(r.ability()==PowerCatalog.get().abilities().get("sans_soul_grip")&&r.paidAmount()>0&&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")>0,
                    "Original learned native gravity root/cooldown/positive debit required");receipts.add(r);nativeTick=s.server.getTickCount();receiptBankAfter=HunterMana.current(p);}).orElseThrow();
            damage=FamilyDamageObservations.open(p,()->true,target->target==s.target,facts::add).orElseThrow();
            var input=new MonarchControlPacket.Input(s.player.controls.session(),index+1,8,MonarchInputArbiter.Kind.TAP.ordinal(),index+1);
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(input));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(input));
        }
    }
    /** Separate ordinary-world actual-source lifecycle qualification. It is
     * not the combat journey and cannot satisfy its original600tick checks. */
    private static final class Lifecycle {
        final Scenario s;final RangedGasterController source;final int nativeEntryTick;
        final double nativeBefore;final NativeCastCommits.Receipt receipt;final UUID oldControls;
        final List<FamilyExecution.PaidDamage> facts=new ArrayList<>();
        final FamilyDamageObservations.Subscription damage;
        int ticks,retiredAt,debtsAtRetirement;boolean killed;
        Lifecycle(Scenario s){
            this.s=s;var p=s.player.p;s.custody();
            check(RangedPlayerSessions.ready(p).filter(ready->ready.current(p)).isPresent()&&FamilyConstructs.count(p)==0,
                    "Lifecycle starts with actual fresh body readiness and no inherited paid source");
            check(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")==0,"Lifecycle cannot clear or bypass original native root recovery");
            for(int x=-8;x<=8;x++)for(int z=-8;z<=24;z++)s.server.overworld().setBlockAndUpdate(new BlockPos(x,ARENA_FEET-1,z),Blocks.STONE.defaultBlockState());
            p.teleportTo(.5,ARENA_FEET,.5);p.setYRot(0);p.setXRot(0);s.player.acknowledge();
            s.target=new PhysicsTarget(s.server.overworld());s.target.setPos(.5,ARENA_FEET,10.5);
            s.target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);s.target.setHealth(5000);
            check(!s.target.isNoAi()&&!s.target.isNoGravity()&&s.server.overworld().addFreshEntity(s.target),"Original ordinary-physics lifecycle target required");
            nativeBefore=HunterMana.current(p);oldControls=s.player.controls.session();
            var receipts=new ArrayList<NativeCastCommits.Receipt>();int[] tick={-1};
            var watch=NativeCastCommits.observe(p,40,r->{receipts.add(r);tick[0]=s.server.getTickCount();}).orElseThrow();
            damage=FamilyDamageObservations.open(p,()->true,target->target==s.target,facts::add).orElseThrow();
            input(p,oldControls,1,MonarchInputArbiter.Kind.PRESS);
            check(receipts.size()==1&&receipts.getFirst().ability()==PowerCatalog.get().abilities().get("gaster_blaster"),"Actual key4 must produce exactly one original learned native entry receipt");
            receipt=receipts.getFirst();nativeEntryTick=tick[0];watch.close();
            var sources=s.server.overworld().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(8),e->e.ownedBy(p));
            check(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid()&&sources.getFirst().persistent(),"Lifecycle uses one genuinely paid original persistent controller");
            source=sources.getFirst();check(receipt.paidAmount()>0&&nativeBefore-HunterMana.current(p)==receipt.paidAmount(),"Lifecycle entry must be exact real native MP loss");
            input(p,oldControls,2,MonarchInputArbiter.Kind.PRESS);
            check(source.paused(),"Explicit source-owned pause must admit no new firing while the initial paid charge finishes");
            s.report.put("gaster_lifecycle_native_entry_price",receipt.paidAmount());s.report.put("gaster_lifecycle_entry_native_debit",nativeBefore-HunterMana.current(p));s.report.put("gaster_lifecycle_native_cooldown_at_entry",AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster"));s.report.put("gaster_lifecycle_entry_native_tick",nativeEntryTick);
            s.report.put("gaster_lifecycle_source",source.getUUID().toString());s.report.put("gaster_lifecycle_no_source_before_entry",true);
        }
        static void input(ServerPlayer p,UUID nonce,int sequence,MonarchInputArbiter.Kind kind){
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,sequence,4,kind.ordinal(),sequence)));
        }
        void tick()throws Exception{
            ticks++;check(ticks<1100,"Separate bounded original-source lifecycle scenario timed out");s.player.acknowledge();
            if(s.highAt>0){s.highGaster(ticks);return;}
            int elapsed=s.server.getTickCount()-nativeEntryTick;var p=s.player.p;
            if(s.stage.equals("adopted")){
                if(!source.isRemoved()){
                    check(source.fundedActive()&&source.leaseValid()&&source.paused()&&FamilyConstructs.count(p)==1,"Finite lifetime proof retains one original paid paused source");
                    check(source.continuingDebits().stream().allMatch(d->!d.damaging()&&d.paidMana()>0&&d.beforeMana()-d.afterMana()==d.paidMana()),
                            "Each actual upkeep remains positive native debit; paused lifetime cannot gain another damage budget");
                    if(elapsed>=24)check(!facts.isEmpty()&&source.frame().orElseThrow().nodes().stream().allMatch(n->n.phase()==RangedBlasterFrame.Phase.IDLE),
                            "Original paid charge must actually damage before an idle paid lifetime, without any fresh firing");
                    s.report.put("gaster_lifecycle_last_live_elapsed_native_ticks",elapsed);s.report.put("gaster_lifecycle_last_live_source_age",source.controllerAge());
                    check(elapsed<=1026,"Original finite definition may not become an indefinite persistent source");return;
                }
                check(elapsed>=1023&&elapsed<=1029,"Original source must survive its paid finite lifetime and then retire at the native bound");
                if(retiredAt==0){retiredAt=ticks;debtsAtRetirement=source.continuingDebits().size();
                    s.report.put("gaster_lifecycle_expired_elapsed_native_ticks",elapsed);s.report.put("gaster_lifecycle_upkeep_payments",debtsAtRetirement);
                    check(debtsAtRetirement==51,"Full finite lifetime must contain the exact51 original20tick maintenance payments");
                    s.report.put("gaster_lifecycle_actual_upkeep_mana",source.continuingDebits().stream().mapToInt(FamilyExecution.GasterDebit::paidMana).sum());
                }
                check(source.continuingDebits().size()==debtsAtRetirement&&FamilyConstructs.count(p)==0
                        &&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0&&RangedCombatRuntime.current(p).orElseThrow().manaDemands().isEmpty(),
                        "Expired source releases exact native ownership/capacity/forecast and cannot renew or resurrect");
                if(ticks-retiredAt<3)return;
                s.report.put("gaster_lifecycle_paid_charge_hits",facts.size());s.report.put("gaster_lifecycle_exact_finite_expiry",true);s.report.put("gaster_lifecycle_no_post_expiry_debits",true);
                damage.close();s.target.discard();s.finish();return;
            }
            check(s.stage.equals("reopened"),"Only original adopted/reopened lifecycle stages can execute");
            if(!killed){
                check(source.fundedActive()&&source.leaseValid()&&elapsed<8,"Actual native death must interrupt an already paid but unfinished original charge");
                s.priorBodyReady=s.ready;s.ready=null;var old=p;
                old.hurt(old.damageSources().genericKill(),Float.MAX_VALUE);check(!old.isAlive(),"Lifecycle must use real native player death");
                s.player.respawn();
                check(s.player.p!=old&&!s.priorBodyReady.current(s.player.p)&&RangedPlayerSessions.ready(s.player.p).isEmpty()&&!source.leaseValid(),
                        "Native replacement body cannot inherit original readiness, source lease or paid charge");
                double before=HunterMana.current(s.player.p);input(s.player.p,oldControls,3,MonarchInputArbiter.Kind.PRESS);
                check(!HunterAbilityRegistry.cast(s.player.p,PowerCatalog.get().abilities().get("gaster_blaster").name())&&HunterMana.current(s.player.p)==before&&FamilyConstructs.count(s.player.p)==0,
                        "Old session packet and pre-ready native root cannot recreate paid work on a replacement body");
                killed=true;s.report.put("gaster_lifecycle_death_elapsed_native_ticks",elapsed);s.report.put("gaster_lifecycle_death_during_paid_charge",true);s.report.put("gaster_lifecycle_old_session_cannot_recast",true);return;
            }
            check(facts.isEmpty()&&source.continuingDebits().isEmpty(),"Revoked unfinished charge cannot damage, take upkeep or issue future firing");
            if(ticks>3)check(source.isRemoved(),"Actual native death must physically retire the original controller");
            var ready=RangedPlayerSessions.ready(p).orElse(null);if(ready==null)return;
            check(ready.current(p)&&!s.priorBodyReady.current(p)&&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().manaDemands().isEmpty(),
                    "New body must obtain original saved custody proof without any resurrected source or future budget");
            s.ready=ready;s.custody();s.report.put("replacement_ready_tick",s.server.getTickCount()-s.startedNativeTick);s.report.put("gaster_lifecycle_actual_death_source_cleanup",true);
            s.report.put("gaster_lifecycle_new_body_fresh_custody",true);s.report.put("gaster_lifecycle_unfinished_charge_revoked",true);
            damage.close();s.target.discard();
            s.highAt=ticks;s.report.put("high_gaster_started",ticks);
        }
    }
    private static final class Scenario {
        final MinecraftServer server;final int startedNativeTick;final Path directory,world;final String run,source,stage,development;final boolean advanced;final UUID owner;
        final Map<String,Object> report=new LinkedHashMap<>();
        final List<Map<String,Object>> damageTraces=new ArrayList<>();int omittedDamageTraces;
        Player player;RangedPlayerSessions.Ready ready,priorBodyReady;NativeCastCommits.Subscription castWatch;
        // This marker-validated new disposable world intentionally persists the
        // actual selected job/claim through three processes; no reload regrants it.
        com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope seedJob;
        FamilyDamageObservations.Subscription damageWatch;
        RangedGasterController gasterSource;
        GravityJourney gravityJourney;
        final boolean gravityRequested=Boolean.getBoolean("huntersgates.sansGravityJourney");
        final boolean learningRequested=Boolean.getBoolean("huntersgates.sansLearningJourney");
        final boolean jobRequested=Boolean.getBoolean("huntersgates.sansNativeJobJourney");
        final boolean meleeRequested=Boolean.getBoolean("huntersgates.sansMeleeJourney");MeleeJourney meleeJourney;
        JobJourney jobJourney;
        Lifecycle lifecycle;
        final boolean lifecycleRequested=Boolean.getBoolean("huntersgates.sansGasterLifecycle");
        boolean retainedPlanningObserved;
        int persistentQueuedAt,persistentAt,persistentNativeTick,pauseAt,resumeAt,dismissAt;double persistentMana,dismissMana;
        boolean recallObserved;int lowManaAt,lowManaRetiredAt,lowManaDebitCount;double lowManaBank;int pausedPaidVolleys;RangedGasterController persistentSource;RangedCapacityLedger.Occupied persistentOccupied;
        List<net.minecraft.world.phys.Vec3> originalDeployment;
        final List<NativeCastCommits.Receipt> persistentReceipts=new ArrayList<>();
        final List<FamilyExecution.PaidDamage> persistentFacts=new ArrayList<>();
        final List<FamilyExecution.PaidDamage> facts=new ArrayList<>();
        final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
        final List<FamilyExecution.PaidDamage> boneFacts=new ArrayList<>();final List<NativeCastCommits.Receipt> boneReceipts=new ArrayList<>();
        int boneSettlingAt,boneStableTicks;double boneSetupMana;net.minecraft.world.phys.Vec3 bonePreviousPosition;
        final List<Map<String,Object>> boneSetupSamples=new ArrayList<>();
        int boneAt,boneNativeTick;double boneBeforeMana;float boneBeforeHealth;boolean boneSourceObserved;
        int gravityAt,gravityNativeTick,firstGravityMotion,gravitySettlingAt,gravityStableTicks;double gravityBeforeMana,settleMana;net.minecraft.world.phys.Vec3 gravityOrigin;
        final List<NativeCastCommits.Receipt> gravityReceipts=new ArrayList<>();boolean gravitySourceObserved,gravityBeforeNoAi,gravityBeforeNoGravity;
        RangedGravityController gravitySource;final List<Map<String,Object>> gravitySamples=new ArrayList<>();
        int prisonAt,prisonRequestedAt;double prisonBeforeMana;RangedBoneController prisonSource;RangedPrisonCore prisonCore;
        final List<NativeCastCommits.Receipt> prisonReceipts=new ArrayList<>();
        int evasionAt,evasionQueuedAt,unprotectedAt;double evasionBeforeMana,unprotectedMana;float evasionBeforeHealth,unprotectedHealth;boolean waitingUnprotected;
        net.minecraft.world.phys.Vec3 evasionOrigin,unprotectedOrigin,evasionLook,evasionEye,evasionInputDelta;
        net.minecraft.world.entity.projectile.Arrow evasionArrow;boolean evasionSawOriginal;
        final List<NativeCastCommits.Receipt> evasionReceipts=new ArrayList<>();
        int manualEvasionAt,waitClockAt;boolean waitingManual,manualObserved;double manualBeforeMana;float manualBeforeHealth;
        net.minecraft.world.phys.Vec3 manualOrigin,manualEye;final List<NativeCastCommits.Receipt> manualReceipts=new ArrayList<>();
        int shortcutAt;double shortcutBeforeMana;net.minecraft.world.phys.Vec3 shortcutOrigin;net.minecraft.server.level.ServerLevel shortcutWorld;
        final List<NativeCastCommits.Receipt> shortcutReceipts=new ArrayList<>();boolean shortcutReplaySent,shortcutObservedBeforeMove;
        Zombie target;int ticks,readyAt,castAt,respawnAt,castServerTick,requestedAt,settingsAt;float originalHealth;double beforeMana;long wheelRevision;
        String learned,archive,seedObservedList;int seedListStableSince;boolean pendingObserved,finished;
        Scenario(MinecraftServer server)throws Exception{
            this.server=server;startedNativeTick=server.getTickCount();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            run=System.getProperty("huntersgates.sansRangedJourneyRun","");source=System.getProperty("huntersgates.sansRangedJourneySource","");stage=System.getProperty("huntersgates.sansRangedJourneyStage","");
            development=System.getProperty("huntersgates.sansRangedJourneyDevelopment","beginner");check(List.of("beginner","advanced").contains(development),"Explicit controlled development fixture required");advanced=development.equals("advanced");
            check(UUID.fromString(run).toString().equals(run)&&source.matches("[0-9a-f]{40}")&&List.of("seed","adopted","reopened").contains(stage),"Exact native Sans run/source/stage required");
            check(world.getParent().equals(directory)&&world.getFileName().toString().equals("native-world")&&Files.readString(directory.resolve("sans-ranged-journey.marker")).trim().equals(run),"Only this explicitly marked new disposable world is in scope");
            check(!Boolean.getBoolean("huntersgates.workshopRestart")&&!Boolean.getBoolean("huntersgates.progressionJourney"),"Other native scenarios must remain inactive");
            owner=UUID.nameUUIDFromBytes(("HG-Sans-disk-"+run).getBytes(StandardCharsets.UTF_8));
            check((lifecycleRequested?1:0)+(gravityRequested?1:0)+(learningRequested?1:0)+(jobRequested?1:0)<=1,"One separate native scenario at a time");
            check(!learningRequested||!advanced,"Learning journey uses ordinary Beginner mastery only");
            check(!jobRequested||!advanced,"Actual native Job Change uses no seeded earned mastery");
            check(!gravityRequested||advanced,"Separate gravity requires controlled Advanced native seed");
            check(!lifecycleRequested||advanced,"Separate lifecycle fixture requires its original controlled Advanced native seed");
            report.put("qualification_scenario",meleeRequested?"melee":jobRequested?"native-job":learningRequested?"post-job-learning":gravityRequested?"gravity":lifecycleRequested?"lifecycle":"combat");
            report.put("original_native_target_damage_traces",damageTraces);
            report.put("schema",1);report.put("run",run);report.put("source",source);report.put("stage",stage);report.put("owner",owner.toString());
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("world",world.toString());report.put("boot_time",server.overworld().getGameTime());report.put("os",System.getProperty("os.name"));
            report.put("development",development);report.put("controlled_mastery_fixture",!jobRequested);report.put("controlled_native_job_fixture",!jobRequested);
            report.put("native_job_setup",jobRequested?"controlled_native_class_level_resources_only":"synthetic_prerequisites_native_selector");
            report.put("qualification_path",jobRequested?"native_class_first_job":"post_job_migration");
            report.put("scope","Controlled post-Job native Sans migration, original saved custody and paid source proof. The fresh seed supplies synthetic native quest prerequisites, commits Judgment through the original selector/claim, and installs an explicit historical Beginner level40 or Advanced level50 research checkpoint. No naturally earned Job Change/mastery, Authority, trials, rendered or full redesign acceptance.");
            if(jobRequested)report.put("scope","Controlled fresh native class/XP/resource seed uses original level/automatic stat awards and original point investment. Actual normal learning, original native quest and earned chambers/claim must be proven separately; no earned initial level40/mastery history or later Authority/rendered/full Sans acceptance is claimed.");
            check(PowerPolicyServer.healthy(server)&&PowerPolicyServer.sharedProgressionVersion(server)==(stage.equals("seed")?0:1)&&PowerPolicyServer.sansRangedVersion(server)==(stage.equals("seed")?0:1),"Original world must be adopted only by the offline helper between processes");
            prepareArena(server.overworld());report.put("native_source_arena_real_enclosure",true);report.put("native_source_arena_feet_y",ARENA_FEET);
            server.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            server.overworld().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true,server);
            server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);server.overworld().setDayTime(18000);
        }
        void custody(){
            var p=player.p;var item=p.getInventory().getItem(0);var marker=item.get(DataComponents.CUSTOM_DATA);
            check(item.is(Items.IRON_SWORD)&&item.getDamageValue()==37&&marker!=null&&marker.copyTag().getUUID("original").equals(owner),"Exact original native item custody must survive");
            if(!jobRequested){
                var nativeJob=com.huntersandgates.classes.HunterAdvancements.definition(p).orElseThrow();
                check(nativeJob.id().equals("judgment")&&nativeJob.nativeVesselId().equals("huntersgates:soul_warden")
                                &&state(p).JOB>0&&state(p).SkillPoints==7&&state(p).HunterRank==0,
                        "Migration preserves the genuinely selected native Judgment job/claim and exact fixture points/rank");
                report.put("native_job_identity",nativeJob.nativeVesselId());report.put("native_job_custody",true);
            }
            else {
                check(Double.isFinite(state(p).SkillPoints)&&state(p).SkillPoints>=0&&(state(p).JOB==0||net.solocraft.api.vessel.VesselRegistry.of(p).orElse(null)==com.huntersandgates.families.sans.JudgmentNativeAccess.definition()),"Only the actual original native quest/selection owners can advance this native Job Change actor");
                report.put("native_job_prejob_class",com.huntersandgates.integration.NativeHunterAccess.hunterClass(p).toString());
            }
            if(!learningRequested&&!jobRequested)check(learned.equals(state(p).Plist),"Migration/reopen/death must preserve the exact original native learned list");
            else {
                var before=java.util.Arrays.stream(learned.split("[.,]" )).filter(n->!n.isBlank()).collect(java.util.stream.Collectors.toSet());
                var after=new java.util.HashSet<>(HunterSkills.learned(p));
                check(after.containsAll(before),"Ordinary learning must preserve every original native learned skill");
                check(after.stream().allMatch(n->before.contains(n)||List.of("bone_barrage","gaster_blaster","shortcut","sans_soul_grip","sans_emergency_shortcut").stream().map(id->PowerCatalog.get().abilities().get(id).name()).anyMatch(n::equals)
                        ||jobRequested&&com.huntersandgates.classes.HunterClassAccess.role(p).orElseThrow().skills().stream().map(id->PowerCatalog.get().abilities().get(id).name()).anyMatch(n::equals)
                        ||jobRequested&&RangedJobTrial.completedNativeJob(p)&&PowerCatalog.get().abilities().get("sans_authority").name().equals(n)
                        ||RangedJobTrial.completedNativeJob(p)&&(PowerCatalog.get().abilities().get(RangedFlightRules.ROOT).name().equals(n)
                                ||Arrays.stream(RangedUtilityRules.Mode.values()).anyMatch(utility->utility.name.equals(n)))),
                        "Normal learning preserves original native skills and adds only authorized class/trial baseline roots or actual completed-Job Low Manifestation/Flight/utilities, never a later Authority stage");
            }
        }
        void tick()throws Exception{
            ticks++;check(ticks<600,"Bounded actual native Sans journey timed out");
            if(ticks==1){
                player=new Player(server,owner);var p=player.p;var file=world.resolve("playerdata").resolve(owner+".dat");
                if(stage.equals("seed")){
                    check(!Files.exists(file),"Never seed an existing actor");check(HunterClassRegistry.assign(p,jobRequested?HunterClassRegistry.COMBAT_MAGE:HunterClassRegistry.FIGHTER),"Controlled native class fixture");
                    var s=state(p);s.Player=true;s.Level=advanced?50:40;s.prevLevel=s.Level;s.Intelligence=100;s.Mana=jobRequested?10000:advanced?10000:1000;s.MP=jobRequested?8000:advanced?5000:800;s.SkillPoints=7;s.JOB=0;s.HunterRank=0;
                    if(!jobRequested){
                        seedJob=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(p,"judgment");
                        report.put("native_selection_fixture",seedJob.evidence());
                        // This is the only brand-new actor seed branch. Restore
                        // the declared historical research checkpoint after the
                        // real selector committed its native identity and claim.
                        s.Level=advanced?50:40;s.prevLevel=s.Level;s.SkillPoints=7;s.HunterRank=0;
                        s.Intelligence=100;s.Mana=advanced?10000:1000;s.MP=advanced?5000:800;
                        var job=com.huntersandgates.classes.HunterAdvancements.definition(p).orElseThrow();
                        var checkpoint=com.huntersandgates.progression.PowerPortfolio.EMPTY;
                        for(String family:new java.util.TreeSet<>(job.supportedFamilies()))checkpoint=checkpoint.acquire(family);
                        check(com.huntersandgates.classes.HunterAdvancements.write(p,checkpoint),"Explicit new disposable native job research checkpoint");
                        for(var ability:PowerCatalog.get().abilities().values())
                            if(com.huntersandgates.classes.HunterAdvancements.supports(job,ability)
                                    &&!com.huntersandgates.platform.PowerEvolution.canUse(p,ability))
                                com.huntersandgates.integration.NativeHunterAccess.forget(p,ability.name());
                        // Explicit historical learned-name fixture only. It
                        // cannot issue an Authority stage; adopted Low
                        // Manifestation still validates the actual native job
                        // and retained original certificate before any debit.
                        HunterSkills.learn(p,PowerCatalog.get().abilities().get("sans_authority").name());
                        report.put("controlled_historical_manifestation_name",true);
                        if(!learningRequested){
                            // Explicit retained historical name for payment
                            // components only. Learning/first-Job journeys
                            // must obtain Flight from the actual periodic owner
                            // after completedNativeJob; this name grants no cast.
                            HunterSkills.learn(p,PowerCatalog.get().abilities().get(RangedFlightRules.ROOT).name());
                            report.put("controlled_historical_flight_name",true);
                            for(var utility:RangedUtilityRules.Mode.values()){
                                var ability=PowerCatalog.get().abilities().get(utility.root);
                                check(ability!=null&&ability.name().equals(utility.name),"Exact registered historical utility name required");
                                HunterSkills.learn(p,ability.name());
                            }
                            report.put("controlled_historical_utility_names",true);
                        }
                    }
                    if(jobRequested){
                        // Controlled starting level remains explicit, but its
                        // real automatic stats/point budget must come from the
                        // original native level owner, not level40 with zero
                        // vitality/agility/perception/durability. No earned XP
                        // history, mastery, quest point or job is claimed here.
                        check(s.Strength==0&&s.Speed==0&&s.perception==0&&s.Vitality==0&&s.Durability==0,"Original fresh native class baseline required");
                        s.Level=0;s.prevLevel=0;s.Intelligence=0;s.SkillPoints=0;
                        s.Xp=com.huntersandgates.progression.UncappedProgressionRules.requiredBetween(0,40).doubleValue()+.125;
                        net.solocraft.procedures.LevelUpProcedure.execute(p.level(),p.getX(),p.getY(),p.getZ(),p);
                        check(s.Level==40&&s.Xp==.125&&s.SkillPoints==120&&s.Strength==40&&s.Speed==40&&s.perception==40&&s.Vitality==40&&s.Intelligence==40&&s.Durability==40,
                                "Original native owner must commit exactly40 automatic points per channel and120 spendable points");
                        net.solocraft.util.StatInvestmentHelper.invest(p,net.solocraft.util.StatInvestmentHelper.Stat.INTELLIGENCE,60);
                        net.solocraft.util.StatInvestmentHelper.invest(p,net.solocraft.util.StatInvestmentHelper.Stat.VITALITY,53);
                        check(s.Intelligence==100&&s.Vitality==93&&s.SkillPoints==7&&s.Strength==40&&s.Speed==40&&s.perception==40&&s.Durability==40,
                                "Original native investment must debit only113 real available points; no stat/point mint");
                        report.put("native_job_seed_original_level_owner",true);report.put("native_job_seed_original_point_investment",113);
                        report.put("native_job_seed_real_stat_budget",Map.of("level",s.Level,"strength",s.Strength,"agility",s.Speed,"perception",s.perception,"vitality",s.Vitality,"intelligence",s.Intelligence,"durability",s.Durability,"unspent_points",s.SkillPoints));
                    }
                    if(!learningRequested&&!jobRequested){
                    HunterSkills.learn(p,PowerCatalog.get().abilities().get("gaster_blaster").name());
                    HunterSkills.learn(p,PowerCatalog.get().abilities().get("bone_barrage").name());
                    HunterSkills.learn(p,PowerCatalog.get().abilities().get(advanced?"sans_instinctive_dodge":"sans_emergency_shortcut").name());
                    HunterSkills.learn(p,PowerCatalog.get().abilities().get("sans_soul_grip").name());
                    if(advanced){
                        // Controlled native fixture, not earned evidence. Only
                        // the absent-player-file seed branch can write it.
                        var portfolio=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow();
                        var fixture=com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(com.huntersandgates.policy.PowerMastery.ADVANCED,List.of());
                        check(com.huntersandgates.progression.PowerProgression.updatePlayer(p,portfolio.revision(),portfolio.progress("sans",fixture)),"Controlled advanced mastery fixture");
                        HunterSkills.learn(p,PowerCatalog.get().abilities().get("sans_soul_grip").name());
                        var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();var bones=preferences.bones();
                        var request=new RangedPreferences(preferences.revision(),preferences.gaster(),new RangedPreferences.Bones(RangedPreferences.BonePattern.BARRAGE,bones.random(),bones.size(),bones.color(),bones.quantity(),bones.outputFraction()),
                                preferences.gravity(),preferences.utility(),preferences.authority(),preferences.spending(),preferences.reserveMana(),preferences.automaticDodge());
                        check(RangedPreferencesStore.update(p,preferences.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Controlled original manual Barrage selection");
                    }
                    }
                    var item=new ItemStack(Items.IRON_SWORD);item.setDamageValue(37);var marker=new CompoundTag();marker.putUUID("original",owner);item.set(DataComponents.CUSTOM_DATA,CustomData.of(marker));p.getInventory().setItem(0,item);
                    if(jobRequested){
                        // The survival quest keeps original native recovery.
                        // Other finite payment fixtures deliberately suppress
                        // it; copying that artificial 12000-tick clock here
                        // incorrectly disabled recovery for the entire run.
                        // Do not clear an existing native clock or supply MP.
                        check(CooldownManager.getRemainingTicks(p,"mana_refresh")==0,"Fresh native Job seed must not carry an artificial recovery suppression");
                        report.put("native_job_seed_recovery_owner","original_native_mana_regen");
                        report.put("native_job_seed_artificial_recovery_suppression",false);
                        report.put("native_job_seed_mana_refresh_remaining",CooldownManager.getRemainingTicks(p,"mana_refresh"));
                    }else CooldownManager.set(p,"mana_refresh",12000);
                    storage(server).save(p);
                }else check(Files.isRegularFile(file)&&server.getPlayerList().load(p).isPresent(),"Original native playerdata must load");
                learned=state(p).Plist;report.put("raw_loaded_mana",state(p).MP);report.put("raw_loaded_journal",journal(p).toString());
                custody();player.join();if(!jobRequested&&!meleeRequested)player.p.setNoGravity(true);
                if(stage.equals("seed"))learned=state(player.p).Plist;
                if(stage.equals("seed")){
                    if(learningRequested)report.put("learning_seed_before_periodic",learned);
                    check(RangedPlayerSessions.ready(player.p).isEmpty()&&PowerCombat.familyAdmissionOpen(player.p,PowerFamily.SANS),"A legacy native actor must not adopt itself");return;
                }
                if(jobRequested){
                    check(RangedPlayerSessions.ready(player.p).isEmpty()&&RangedJobTrial.trialSkills(player.p).isEmpty(),"Original native class has no pre-Job Sans or trial custody");
                    double before=HunterMana.current(player.p);check(!HunterAbilityRegistry.cast(player.p,PowerCatalog.get().abilities().get("gaster_blaster").name())&&HunterMana.current(player.p)==before,"Actual pre-Job class rejects Sans without a debit");
                    report.put("native_job_prejob_class",com.huntersandgates.integration.NativeHunterAccess.hunterClass(player.p).toString());jobJourney=new JobJourney(this);return;
                }
                check(RangedPlayerSessions.ready(player.p).isEmpty(),"Saved metadata must not immediately grant fresh body readiness");pendingObserved=true;
                check(!PowerCombat.familyAdmissionOpen(player.p,PowerFamily.SANS),"Native Sans admission stays paused during original custody settlement");
                double before=HunterMana.current(player.p);check(!HunterAbilityRegistry.cast(player.p,PowerCatalog.get().abilities().get("gaster_blaster").name())&&HunterMana.current(player.p)==before,"A pending actor cannot execute or pay for old/new Sans");
            }
            player.acknowledge();
            if(stage.equals("seed")){
                String current=state(player.p).Plist;
                if(!current.equals(seedObservedList)){seedObservedList=current;seedListStableSince=player.p.tickCount;}
                // Freeze custody only after two original periodic class-owner
                // cadences and a full unchanged cadence. No fixture re-learning
                // can manufacture the expected list after migration.
                if(player.p.tickCount-player.playerTicksAtJoin<40||player.p.tickCount-seedListStableSince<20)return;
                var before=java.util.Arrays.stream(learned.split("[.,]")).filter(n->!n.isBlank()).collect(java.util.stream.Collectors.toSet());
                check(new java.util.HashSet<>(HunterSkills.learned(player.p)).containsAll(before),"Native seed learning cannot lose an original controlled skill");
                learned=current;report.put("seed_original_periodic_learning_settled",true);report.put("seed_original_learning_native_ticks",player.p.tickCount-player.playerTicksAtJoin);
                // Migration starts from the original owner's settled saved
                // list, not the pre-login snapshot before normal class learning.
                if(learningRequested){report.put("learning_before",current);report.put("learning_after",current);report.put("learning_seed_uses_original_owner_only",true);}
                check(RangedPlayerSessions.ready(player.p).isEmpty()&&PowerCombat.familyAdmissionOpen(player.p,PowerFamily.SANS),"Native periodic ticks cannot adopt legacy metadata");finish();return;
            }
            if(ready==null){
                var found=RangedPlayerSessions.ready(player.p);
                if(found.isEmpty())return;
                ready=found.get();check(ready.current(player.p)&&pendingObserved,"Readiness is current physical-body proof after pending custody");custody();
                var saved=journal(player.p);check(saved.getString("phase").equals("READY")&&saved.getLong("revision")>=1,"Original actor save journal must be ready");
                String hash=saved.getString("archive_sha256");check(hash.matches("[0-9a-f]{64}"),"Historical archive digest required");
                if(archive!=null)check(archive.equals(hash),"Death must reopen the same historical archive");archive=hash;readyAt=ticks;
                report.put(respawnAt==0?"initial_ready_tick":"replacement_ready_tick",ticks);report.put("archive_sha256",archive);
                if(respawnAt!=0)check(!priorBodyReady.current(player.p),"Old body readiness cannot transfer through the UUID");
            }
            if(respawnAt!=0){
                player.acknowledge();
                if(player.p.containerMenu!=player.p.inventoryMenu){
                    report.put("replacement_native_container_before_close",Map.of("id",player.p.containerMenu.containerId,"type",player.p.containerMenu.getClass().getName()));
                    player.p.connection.handleContainerClose(new net.minecraft.network.protocol.game.ServerboundContainerClosePacket(player.p.containerMenu.containerId));
                    report.put("replacement_native_container_closed_via_packet",player.p.containerMenu==player.p.inventoryMenu);return;
                }
                if(player.controls==null||player.controls.status()!=MonarchControlStatePacket.Status.READY||player.controls.session().toString().equals(report.get("controls_session")))return;
                report.put("replacement_controls_fresh_nonce_before_settings",true);finish();return;
            }
            if(meleeRequested){if(player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY)meleeJourney=new MeleeJourney(this);return;}
            if(jobRequested){jobJourney=new JobJourney(this);return;}
            if(learningRequested){tickLearning();return;}
            if(gravityRequested){
                if(player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY)gravityJourney=new GravityJourney(this);
                return;
            }
            if(lifecycleRequested){
                if(player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY)lifecycle=new Lifecycle(this);
                return;
            }
            if(boneSettlingAt>0){
                check(ticks-boneSettlingAt<60,"Original native Gaster knockback must settle naturally before the stationary Bone proof");
                check(!target.isNoAi()&&!target.isNoGravity(),"Native stationary Bone setup preserves ordinary AI/physics flags");
                check(HunterMana.current(player.p)==boneSetupMana&&FamilyConstructs.count(player.p)==0,"Natural Bone setup admits no payment/source or forced target movement");
                var sample=new LinkedHashMap<String,Object>();sample.put("tick",server.getTickCount());sample.put("position",target.position());sample.put("velocity",target.getDeltaMovement());sample.put("on_ground",target.onGround());sample.put("health",target.getHealth());boneSetupSamples.add(sample);
                if(target.onGround()&&target.getDeltaMovement().horizontalDistanceSqr()<1e-6&&target.position().distanceToSqr(bonePreviousPosition)<1e-8)boneStableTicks++;else boneStableTicks=0;
                bonePreviousPosition=target.position();
                if(boneStableTicks>=8){report.put("bone_naturally_stationary_ticks_before_cast",boneStableTicks);report.put("bone_natural_setup_no_motion_or_payment",true);report.put("bone_natural_settling_ticks",ticks-boneSettlingAt);boneSettlingAt=0;beginBones();}
                return;
            }
            if(gravitySettlingAt>0){
                check(ticks-gravitySettlingAt<60,"Native physics fixture must settle naturally within its bounded setup");
                check(HunterMana.current(player.p)==settleMana&&FamilyConstructs.count(player.p)==0,"Settling admits no source or native debit");
                if(target.onGround()&&target.getDeltaMovement().horizontalDistanceSqr()<1e-6)gravityStableTicks++;else gravityStableTicks=0;
                if(gravityStableTicks>=8){
                    report.put("gravity_native_settling_ticks",ticks-gravitySettlingAt);report.put("gravity_stationary_native_ticks_before_cast",gravityStableTicks);
                    gravitySettlingAt=0;beginGravity();
                }
                return;
            }
            if(persistentQueuedAt>0){
                check(ticks-persistentQueuedAt<300,"Original Gaster cooldown must expire within its native bound before a new deployment");
                if(AbilityCooldowns.remainingTicks(player.p,"huntersgates","gaster_blaster")>0)return;
                report.put("gaster_persistent_native_recovery_wait_ticks",ticks-persistentQueuedAt);persistentQueuedAt=0;beginPersistent();return;
            }
            if(persistentAt>0){tickPersistent();return;}
            if(evasionQueuedAt>0){if(ticks>evasionQueuedAt){evasionQueuedAt=0;beginEvasion();}return;}
            if(evasionAt>0){tickEvasion();return;}
            if(shortcutAt>0){tickShortcut();return;}
            if(prisonAt>0){tickPrison();return;}
            if(gravityAt>0){tickGravity();return;}
            if(boneAt>0){tickBones();return;}
            if(settingsAt==0&&requestedAt==0&&castAt==0&&ticks>=readyAt+2&&player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY
                    &&AbilityCooldowns.remainingTicks(player.p,"huntersgates","gaster_blaster")==0){cast();return;}
            if(settingsAt>0&&requestedAt==0){
                check(ticks-settingsAt<10,"Actual settings wheel packet did not complete its native revision check");
                var changed=RangedPreferencesStore.read(player.p).preferences().orElseThrow();
                if(changed.revision()!=wheelRevision+1)return;
                check(changed.gaster().formation()==RangedPreferences.Formation.WING&&HunterMana.current(player.p)==beforeMana&&receipts.isEmpty()&&FamilyConstructs.count(player.p)==0,
                        "Releasing a native settings wheel must save exactly one revision without cast, source, cost or cooldown");
                report.put("settings_only_native_wheel",true);report.put("settings_revision_before",wheelRevision);report.put("settings_revision_after",changed.revision());
                var nonce=player.controls.session();requestedAt=ticks;
                player.p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,3,1,MonarchInputArbiter.Kind.HOLD_BEGIN.ordinal(),2)));
                player.p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,4,1,MonarchInputArbiter.Kind.HOLD_END.ordinal(),2)));
                return;
            }
            if(requestedAt>0&&castAt==0){
                check(ticks-requestedAt<10,"Actual native input packet did not produce its paid cast");
                if(receipts.isEmpty())return;
                var sources=server.overworld().getEntitiesOfClass(RangedGasterController.class,player.p.getBoundingBox().inflate(4),s->s.ownedBy(player.p));
                check(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),"Exactly one original paid ranged controller must be active");
                gasterSource=sources.getFirst();
                check(receipts.size()==1,"A single native activation pays for the Gaster pose");
                report.put("native_paid_aim",paidPose(player.p,"gaster_blaster",receipts.getFirst().eventId(),"AIM"));
                report.put("gaster_activation_original_health",originalHealth);report.put("gaster_activation_actual_health",target.getHealth());report.put("gaster_activation_original_mana",beforeMana);report.put("gaster_activation_actual_mana",HunterMana.current(player.p));
                report.put("gaster_activation_original_target",target.saveWithoutId(new CompoundTag()).toString());report.put("gaster_activation_source_age",sources.getFirst().controllerAge());report.put("gaster_activation_paid_damage_facts",facts.size());
                check(HunterMana.current(player.p)<beforeMana&&target.getHealth()==originalHealth,"Native input/debit must precede charge and damage");
                castAt=ticks;
                // The earlier sequence has already ended. Replaying it through
                // the actual native packet listener cannot re-open the hold.
                player.p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),3,1,MonarchInputArbiter.Kind.HOLD_BEGIN.ordinal(),2)));
            }
            if(castAt>0&&server.getTickCount()-castServerTick<8){
                report.put("gaster_precharge_elapsed_native_ticks",server.getTickCount()-castServerTick);report.put("gaster_precharge_source_age",gasterSource.controllerAge());
                report.put("gaster_precharge_actual_health",target.getHealth());report.put("gaster_precharge_actual_maximum_health",target.getMaxHealth());report.put("gaster_precharge_paid_damage_facts",facts.size());
                check(target.getHealth()==originalHealth,"A paid skull must finish its charge before hitting");
            }
            if(castAt>0&&!retainedPlanningObserved&&server.getTickCount()-castServerTick>=3){
                var p=player.p;var runtime=RangedCombatRuntime.current(p).orElseThrow();var before=runtime.capacity().occupied();double mana=HunterMana.current(p);float hp=target.getHealth();int sources=FamilyConstructs.count(p);
                var next=gasterSource.observeRetainedPlanning().orElseThrow();
                check(next.points()>0&&next.nextVolleyNativePrice()>0&&next.maintenanceNativePrice()>0&&next.capacityStillOccupied(),"Original paid source can price continuing work against its own still-occupied capacity");
                check(before.equals(runtime.capacity().occupied())&&sources==FamilyConstructs.count(p)&&HunterMana.current(p)==mana&&target.getHealth()==hp,
                        "Retained source planning must not pay, fire, release capacity or create another native source");
                report.put("gaster_retained_preparation_only",true);report.put("gaster_retained_points",next.points());report.put("gaster_retained_next_volley_price",next.nextVolleyNativePrice());report.put("gaster_retained_maintenance_price",next.maintenanceNativePrice());
                retainedPlanningObserved=true;
            }
            if(castAt>0&&ticks-castAt>=40){
                check(!facts.isEmpty()&&target.getHealth()<originalHealth,"The real paid native beam must produce attributable damage");
                check(receipts.size()==1&&receipts.getFirst().paidAmount()>0&&beforeMana-HunterMana.current(player.p)==receipts.getFirst().paidAmount(),"Exactly one native debit must match its committed receipt");
                check(facts.stream().allMatch(f->f.actor()==player.p&&f.originalTarget()==target&&f.nativeInvocation().equals(receipts.getFirst().eventId())&&f.entryManaPaid()==receipts.getFirst().paidAmount()),"Every damage fact must bind the actual paid invocation and original target");
                check(FamilyConstructs.count(player.p)==0,"Finite paid group must release its original controller/capacity");
                report.put("paid_native_mana",receipts.getFirst().paidAmount());report.put("paid_damage_facts",facts.size());report.put("actual_health_lost",originalHealth-target.getHealth());
                report.put("paid_native_debit",beforeMana-HunterMana.current(player.p));
                report.put("earliest_damage_after_native_ticks",facts.stream().mapToInt(f->f.nativeServerTick()-castServerTick).min().orElseThrow());
                castWatch.close();damageWatch.close();
                boneSettlingAt=ticks;boneSetupMana=HunterMana.current(player.p);bonePreviousPosition=target.position();report.put("bone_native_setup_samples",boneSetupSamples);return;
            }
        }
        void beginBones(){
            var p=player.p;
            if(advanced){
                var choices=RangedPreferencesStore.read(p).preferences().orElseThrow();
                report.put("bone_restored_pattern_before_selection",choices.bones().pattern().name());
                if(stage.equals("reopened"))check(choices.bones().pattern()==RangedPreferences.BonePattern.PRISON,"Original saved manual Prison preference must survive reopening before the controlled next selection");
                // A stationary Prison bars the perimeter; it does not promise
                // damage to a stationary body in its center. Select the actual
                // offensive pattern for this damage proof, then separately
                // select/test native Prison and counterplay below.
                var request=RangedWheelFields.BONES.apply(choices,RangedPreferences.BonePattern.BARRAGE.ordinal());
                check(RangedPreferencesStore.update(p,choices.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Controlled manual Barrage choice must pass the original saved revision check");
                check(RangedPreferencesStore.read(p).preferences().orElseThrow().bones().pattern()==RangedPreferences.BonePattern.BARRAGE,"Actual offensive damage check must execute the selected Barrage pattern");
                report.put("bone_actual_damage_pattern","BARRAGE");
            }
            boneAt=ticks;boneBeforeMana=HunterMana.current(p);boneBeforeHealth=target.getHealth();
            report.put("bone_original_target_before_cast",target.saveWithoutId(new CompoundTag()).toString());report.put("bone_original_health_before_cast",boneBeforeHealth);
            castWatch=NativeCastCommits.observe(p,100,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("bone_barrage"),"Actual original learned Bone root must own its receipt");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","bone_barrage")>0,"Actual native Bone cooldown required");
                boneReceipts.add(receipt);boneNativeTick=server.getTickCount();
            }).orElseThrow();
            damageWatch=FamilyDamageObservations.open(p,()->true,t->t==target,boneFacts::add).orElseThrow();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),5,7,MonarchInputArbiter.Kind.TAP.ordinal(),3)));
        }
        void tickBones()throws Exception{
            var p=player.p;
            if(boneReceipts.isEmpty()){check(ticks-boneAt<10,"Actual native Bone input must commit promptly");return;}
            if(!boneSourceObserved){
                var sources=server.overworld().getEntitiesOfClass(RangedBoneController.class,p.getBoundingBox().inflate(4),s->s.ownedBy(p));
                check(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),"Exactly one native funded Bone source required");
                check(target.getHealth()==boneBeforeHealth&&HunterMana.current(p)<boneBeforeMana,"Actual Bone payment precedes its charge/damage");
                boneSourceObserved=true;
                check(boneReceipts.size()==1,"A single native activation pays for the Bone pose");
                report.put("native_paid_bone_pose",paidPose(p,"bone_barrage",boneReceipts.getFirst().eventId(),"FAN"));
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),5,7,MonarchInputArbiter.Kind.TAP.ordinal(),3)));
            }
            if(server.getTickCount()-boneNativeTick<8)check(target.getHealth()==boneBeforeHealth,"Actual bones must complete their native readable charge");
            if(ticks-boneAt<120)return;
            check(boneReceipts.size()==1&&boneReceipts.getFirst().paidAmount()>0&&boneBeforeMana-HunterMana.current(p)==boneReceipts.getFirst().paidAmount(),
                    "One actual Bone debit/receipt; replay cannot fund another source");
            report.put("bone_terminal_native_health",target.getHealth());report.put("bone_terminal_native_fact_count",boneFacts.size());
            report.put("bone_terminal_native_source_count",FamilyConstructs.count(p));
            check(!boneFacts.isEmpty()&&target.getHealth()<boneBeforeHealth,"Actual loaded bone collision must produce native attributable damage");
            check(boneFacts.stream().allMatch(f->f.actor()==p&&f.originalTarget()==target&&f.nativeInvocation().equals(boneReceipts.getFirst().eventId())&&f.entryManaPaid()==boneReceipts.getFirst().paidAmount()),
                    "Every actual Bone damage fact binds its real original native payment/source/body");
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().bones()==0,
                    "Finite Bone expiry releases its exact native source and shared bone capacity");
            report.put("bone_paid_native_mana",boneReceipts.getFirst().paidAmount());report.put("bone_paid_native_debit",boneBeforeMana-HunterMana.current(p));
            report.put("bone_paid_damage_facts",boneFacts.size());report.put("bone_actual_health_lost",boneBeforeHealth-target.getHealth());
            report.put("bone_earliest_damage_after_native_ticks",boneFacts.stream().mapToInt(f->f.nativeServerTick()-boneNativeTick).min().orElseThrow());
            report.put("bone_source_expired_and_capacity_released",true);report.put("bone_input_replay_rejected",true);
            castWatch.close();damageWatch.close();boneAt=0;
            if(advanced){
                // Let the same original body's ordinary native attack
                // knockback/physics settle before measuring a paid Well.
                // Advanced fixtures already use normal gravity throughout
                // attacks; NoAI stays false and no source motion is called.
                target.setNoGravity(false);target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                gravitySettlingAt=ticks;settleMana=HunterMana.current(p);return;
            }
            finishCombat();
        }
        void beginGravity(){
            var p=player.p;gravityAt=ticks;gravityBeforeMana=HunterMana.current(p);target.setNoGravity(false);target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);gravityOrigin=target.position();
            gravityBeforeNoAi=target.isNoAi();gravityBeforeNoGravity=target.isNoGravity();
            check(!gravityBeforeNoAi&&!gravityBeforeNoGravity,"The controlled advanced target must run ordinary native physics, with neither NoAI nor NoGravity");
            report.put("gravity_origin",gravityOrigin);report.put("gravity_target_before_no_ai",gravityBeforeNoAi);report.put("gravity_target_before_no_gravity",gravityBeforeNoGravity);report.put("gravity_native_samples",gravitySamples);
            castWatch=NativeCastCommits.observe(p,100,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("sans_soul_grip")&&receipt.paidAmount()>0,"Actual original learned gravity root must pay");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")>0,"Actual native gravity recovery clock required");
                gravityReceipts.add(receipt);gravityNativeTick=server.getTickCount();
            }).orElseThrow();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),6,8,MonarchInputArbiter.Kind.TAP.ordinal(),4)));
        }
        void tickGravity()throws Exception{
            var p=player.p;
            if(gravityReceipts.isEmpty()){check(ticks-gravityAt<10,"Native gravity input must commit promptly");return;}
            if(!gravitySourceObserved){
                var sources=server.overworld().getEntitiesOfClass(RangedGravityController.class,p.getBoundingBox().inflate(4),s->s.ownedBy(p));
                check(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),"Exactly one genuine paid gravity source required");gravitySource=sources.getFirst();gravitySourceObserved=true;
                check(target.position().distanceToSqr(gravityOrigin)<1e-6&&HunterMana.current(p)<gravityBeforeMana,"Native gravity payment must precede readable charge and movement");
                var occupied=RangedCombatRuntime.current(p).orElseThrow().capacity().occupied();
                check(occupied.blasters()==0&&occupied.bones()==0&&occupied.sources()==1,"Utility uses the same bounded source envelope without fabricated construct points");
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),6,8,MonarchInputArbiter.Kind.TAP.ordinal(),4)));
            }
            if((ticks-gravityAt)%4==0&&gravitySamples.size()<16){
                var sample=new LinkedHashMap<String,Object>();sample.put("after_request",ticks-gravityAt);sample.put("native_age",gravitySource.controllerAge());
                sample.put("removed",gravitySource.isRemoved());sample.put("targets",gravitySource.observations());sample.put("actual_displacement",target.position().distanceTo(gravityOrigin));gravitySamples.add(sample);
            }
            report.put("gravity_current_position",target.position());report.put("gravity_current_velocity",target.getDeltaMovement());report.put("gravity_current_source_age",gravitySource.controllerAge());
            if(firstGravityMotion==0&&target.position().distanceToSqr(gravityOrigin)>.0001)firstGravityMotion=server.getTickCount()-gravityNativeTick;
            if(server.getTickCount()-gravityNativeTick<6)check(firstGravityMotion==0,"Gravity cannot move its target before charge completes");
            if(ticks-gravityAt<50)return;
            check(gravityReceipts.size()==1&&gravityBeforeMana-HunterMana.current(p)==gravityReceipts.getFirst().paidAmount(),"One exact native gravity debit; replay cannot create another paid force");
            check(firstGravityMotion>=6&&target.position().distanceToSqr(gravityOrigin)>.01,"Actual original native body must physically move under its paid gravity source");
            check(target.isNoAi()==gravityBeforeNoAi&&target.isNoGravity()==gravityBeforeNoGravity,"Paid gravity never rewrites original AI or gravity flags");
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0
                    &&com.huntersandgates.platform.extensions.NewControlAdmission.freedomTicks(target)>0,"Original gravity source/capacity and source-owned control interval must expire");
            report.put("gravity_paid_native_mana",gravityReceipts.getFirst().paidAmount());report.put("gravity_paid_native_debit",gravityBeforeMana-HunterMana.current(p));
            report.put("gravity_actual_body_displacement",target.position().distanceTo(gravityOrigin));report.put("gravity_first_motion_after_native_ticks",firstGravityMotion);
            report.put("gravity_source_and_control_released",true);report.put("gravity_input_replay_rejected",true);report.put("gravity_original_ai_and_flags_preserved",true);
            castWatch.close();gravityAt=0;beginPrison();
        }
        void beginPrison(){
            var p=player.p;var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();var b=preferences.bones();
            var request=new RangedPreferences(preferences.revision(),preferences.gaster(),new RangedPreferences.Bones(RangedPreferences.BonePattern.PRISON,b.random(),RangedPreferences.BoneSize.STANDARD,RangedPreferences.BoneColor.WHITE,8,b.outputFraction()),
                    preferences.gravity(),preferences.utility(),preferences.authority(),preferences.spending(),preferences.reserveMana(),preferences.automaticDodge());
            check(RangedPreferencesStore.update(p,preferences.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Controlled native manual eight-bar prison selection");
            prisonAt=ticks;prisonBeforeMana=HunterMana.current(p);
            var blocked=BlockPos.containing(target.position().add(2.2,.15,0));var original=server.overworld().getBlockState(blocked);
            check(original.isAir(),"This marked disposable flat fixture owns an empty prison muzzle cell");
            var runtime=RangedCombatRuntime.current(p).orElseThrow();var occupied=runtime.capacity().occupied();
            try{
                server.overworld().setBlockAndUpdate(blocked,Blocks.STONE.defaultBlockState());
                var observed=RangedCombatObservation.capture(p,64,null,t->t.level()==p.level()&&p.serverLevel().getWorldBorder().isWithinBounds(t.getBoundingBox())).orElseThrow();
                var selected=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var rejected=RangedBonePlanning.prepare(p,selected,observed,runtime,RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")),List.of(),HunterMana.cost(p,AbilityCost.LOW),runtime.recentBones());
                check(rejected.denial()==RangedBonePlanning.Denial.TERRAIN&&rejected.prepared().isEmpty(),"An actual solid prison muzzle must be rejected by native terrain preparation");
                check(HunterMana.current(p)==prisonBeforeMana&&runtime.capacity().occupied().equals(occupied)&&FamilyConstructs.count(p)==0,
                        "Rejected solid-muzzle preparation admits no actual native payment, capacity or source");
                report.put("prison_blocked_muzzle_rejected_without_payment",true);
            }finally{server.overworld().setBlockAndUpdate(blocked,original);}
            castWatch=NativeCastCommits.observe(p,60,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("bone_barrage")&&receipt.paidAmount()>0,"The actual learned Bone root must own prison payment");prisonReceipts.add(receipt);
            }).orElseThrow();
        }
        void tickPrison()throws Exception{
            var p=player.p;
            if(prisonRequestedAt==0){
                // A separate native tick gives actual activation its own work
                // budget after the intentionally rejected read-only test.
                prisonRequestedAt=ticks;
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),7,7,MonarchInputArbiter.Kind.TAP.ordinal(),5)));return;
            }
            if(prisonReceipts.isEmpty()){check(ticks-prisonRequestedAt<10,"Actual prison input must commit promptly");return;}
            if(prisonSource==null){
                var sources=server.overworld().getEntitiesOfClass(RangedBoneController.class,p.getBoundingBox().inflate(4),s->s.ownedBy(p));
                var cores=server.overworld().getEntitiesOfClass(RangedPrisonCore.class,p.getBoundingBox().inflate(64),c->c.ownedBy(p));
                check(sources.size()==1&&sources.getFirst().fundedActive()&&cores.size()==1,"One genuinely paid prison group and original source-owned native-health core required");
                prisonSource=sources.getFirst();prisonCore=cores.getFirst();
                check(prisonCore.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString()),"Original temporary/summoner protections must exclude farm rewards");
                check(RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().bones()==8&&PowerCombat.activeConstructs(p)==2,
                        "Every prison bar and its native core/root remain accounted in the original shared budgets");
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),7,7,MonarchInputArbiter.Kind.TAP.ordinal(),5)));
            }
            report.put("prison_native_source_age",prisonSource.controllerAge());report.put("prison_native_core_health",prisonCore.integrity());report.put("prison_actual_root_active",PowerOperations.controlled(target,"root"));
            check(ticks-prisonAt<30,"Native prison counterplay must complete before its finite expiry");
            if(prisonSource.controllerAge()<9)return;
            check(PowerOperations.controlled(target,"root"),"An actually admitted resistance-limited original prison control must exist before counterplay");
            check(target.distanceToSqr(prisonCore)<9&&target.hasLineOfSight(prisonCore),"The controlled physical enemy attack must actually reach and see the core");
            float before=prisonCore.integrity();int[] deaths={0};
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> death=event->{if(event.getEntity()==prisonCore)deaths[0]++;};
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(death);
            var attack=target.getAttribute(Attributes.ATTACK_DAMAGE);double originalAttack=attack.getBaseValue();boolean hit;
            try{
                // One explicit controlled heavy native melee hit; not an AI
                // availability/balance claim or repeated cooldown bypass.
                attack.setBaseValue(60);hit=target.doHurtTarget(prisonCore);
            }finally{attack.setBaseValue(originalAttack);net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(death);}
            check(hit&&before>0&&prisonCore.integrity()<=0&&prisonCore.isRemoved(),"A real native enemy melee attack must destroy the native-health core");
            check(!PowerOperations.controlled(target,"root")&&prisonSource.isRemoved()&&FamilyConstructs.count(p)==0
                    &&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().bones()==0&&PowerCombat.activeConstructs(p)==0,
                    "Core break immediately releases its exact native control/root/core and full weighted shared capacity");
            check(deaths[0]==0,"Construct break is not a living mob death or an XP/loot farming event");
            check(prisonReceipts.size()==1&&prisonBeforeMana-HunterMana.current(p)==prisonReceipts.getFirst().paidAmount(),"One original prison debit; replay/core break grant no extra source or refund");
            report.put("prison_paid_native_mana",prisonReceipts.getFirst().paidAmount());report.put("prison_paid_native_debit",prisonBeforeMana-HunterMana.current(p));
            report.put("prison_native_counter_hit",true);report.put("prison_source_control_capacity_released",true);report.put("prison_living_death_events",deaths[0]);report.put("prison_core_native_health_before",before);
            castWatch.close();prisonAt=0;finishCombat();
        }
        void finishCombat()throws Exception{
            target.discard();var p=player.p;shortcutAt=ticks;shortcutBeforeMana=HunterMana.current(p);shortcutOrigin=p.position();shortcutWorld=p.serverLevel();
            castWatch=NativeCastCommits.observe(p,40,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("shortcut")&&receipt.paidAmount()>0,"Only the actual learned native personal Shortcut may own its receipt");
                check(p.position().equals(shortcutOrigin),"Original native debit/commit observers must run before personal displacement");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")>0,"Actual native personal recovery clock required");
                shortcutObservedBeforeMove=true;shortcutReceipts.add(receipt);
            }).orElseThrow();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),advanced?8:6,9,MonarchInputArbiter.Kind.TAP.ordinal(),advanced?6:4)));
        }
        void tickShortcut()throws Exception{
            var p=player.p;
            if(shortcutReceipts.isEmpty()){check(ticks-shortcutAt<10,"Native personal Shortcut input must commit promptly");return;}
            check(p.serverLevel()==shortcutWorld&&p.position().distanceToSqr(shortcutOrigin)>1,"Genuine paid personal Shortcut must move the original body in its original native world");
            if(!shortcutReplaySent){
                shortcutReplaySent=true;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),advanced?8:6,9,MonarchInputArbiter.Kind.TAP.ordinal(),advanced?6:4)));
            }
            if(ticks-shortcutAt<5)return;
            check(shortcutObservedBeforeMove&&shortcutReceipts.size()==1&&shortcutBeforeMana-HunterMana.current(p)==shortcutReceipts.getFirst().paidAmount(),
                    "One actual native Shortcut debit; no prepayment motion, replay or extra native cast");
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,
                    "Original personal Shortcut source and shared utility capacity must retire exactly");
            report.put("shortcut_paid_native_mana",shortcutReceipts.getFirst().paidAmount());report.put("shortcut_paid_native_debit",shortcutBeforeMana-HunterMana.current(p));
            report.put("shortcut_actual_displacement",p.position().distanceTo(shortcutOrigin));report.put("shortcut_observer_saw_pre_movement_position",shortcutObservedBeforeMove);
            report.put("shortcut_source_and_capacity_released",true);report.put("shortcut_original_world_preserved",true);report.put("shortcut_input_replay_rejected",true);
            var runtime=RangedCombatRuntime.current(p).orElseThrow();var occupied=runtime.capacity().occupied();double beforePreparation=HunterMana.current(p);var position=p.position();float hp=p.getHealth();
            var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,server.overworld());
            arrow.setPos(p.getEyePosition().add(p.getLookAngle().scale(4)));arrow.setDeltaMovement(p.getLookAngle().scale(-1));arrow.setNoGravity(true);
            check(server.overworld().addFreshEntity(arrow),"Actual native launched projectile source must join the current world");
            try{
                var observed=RangedThreatObservation.capture(p).snapshot().orElseThrow();
                check(observed.current(p)&&observed.currentlyThreatened()&&observed.trajectories().stream().anyMatch(t->t.originalSource().equals(arrow.getUUID())),
                        "Original current native projectile, perception and body trajectory must be observed before any evasion request");
                var choices=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var escape=RangedEvasionPlanning.prepare(p,choices,runtime,RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")),observed,HunterMana.cost(p,AbilityCost.LOW)).prepared().orElseThrow();
                check(escape.currentObservation(p)&&escape.resource().current(p,choices)&&escape.resource().numerical().nativeManaCost()>0,
                        "Actual perceived joint loaded escape must have a positive native resource quote");
                check(HunterMana.current(p)==beforePreparation&&p.position().equals(position)&&p.getHealth()==hp&&runtime.capacity().occupied().equals(occupied)&&FamilyConstructs.count(p)==0,
                        "Threat/route preparation must produce no evasion, health/resource write or source");
                report.put("evasion_preparation_only",true);report.put("evasion_preparation_native_price",escape.resource().numerical().nativeManaCost());report.put("evasion_preparation_kind",escape.kind().name());
                var outward=escape.destination().subtract(p.position()).normalize().scale(p.getBbWidth()*.4);
                var blocked=BlockPos.containing(escape.destination().add(outward).add(0,.5,0));var original=server.overworld().getBlockState(blocked);
                check(original.isAir()&&!p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(blocked)),"This marked disposable fixture owns an empty destination cell clear of the original player body");
                int beforeClear=runtime.observation().currentWorkUnits();check(escape.currentActivation(p),"Actual unchanged-world activation must still be clear immediately before the dynamic obstacle control");
                int fullClearWork=runtime.observation().currentWorkUnits()-beforeClear;
                try{
                    server.overworld().setBlockAndUpdate(blocked,Blocks.STONE.defaultBlockState());
                    check(fullClearWork>0&&4096-runtime.observation().currentWorkUnits()>=fullClearWork,"The dynamic obstacle control must retain enough of the original work guard for another full clear-world check; budget exhaustion cannot stand in for geometry rejection");
                    check(escape.currentObservation(p)&&!escape.currentActivation(p),"Original identity bookkeeping stays current but actual changed-world movement geometry must veto the previously prepared route");
                    check(HunterMana.current(p)==beforePreparation&&p.position().equals(position)&&p.getHealth()==hp&&runtime.capacity().occupied().equals(occupied)&&FamilyConstructs.count(p)==0,
                            "Dynamic geometry observation grants no native payment, source, HP protection or displacement");
                    report.put("evasion_changed_world_geometry_veto_without_effect",true);
                }finally{server.overworld().setBlockAndUpdate(blocked,original);}
                arrow.discard();check(!observed.current(p)&&!escape.currentObservation(p),"Retired original projectile cannot retain its prepared evasion/body snapshot");
                report.put("evasion_retired_projectile_invalidates_snapshot",true);
            }finally{arrow.discard();}
            // A distinct original native tick separates the extra read-only
            // geometry probes from the real approaching-arrow scenario. The
            // arrow is launched only then; its four-tick pressure is unchanged.
            castWatch.close();shortcutAt=0;evasionQueuedAt=ticks;
        }
        net.minecraft.world.entity.projectile.Arrow incomingArrow(){
            var p=player.p;var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,server.overworld());
            arrow.setPos(p.getEyePosition().add(p.getLookAngle().scale(4)));arrow.setDeltaMovement(p.getLookAngle().scale(-1));arrow.setNoGravity(true);arrow.setBaseDamage(2);
            check(server.overworld().addFreshEntity(arrow),"Actual native approaching arrow joins the original world");return arrow;
        }
        void beginEvasion(){
            var p=player.p;player.acknowledge();var beforeInput=p.position();double inputMana=HunterMana.current(p);
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(p.getX()+.2,p.getY(),p.getZ(),true));
            evasionInputDelta=p.position().subtract(beforeInput);
            check(evasionInputDelta.x>.19&&evasionInputDelta.x<.21&&Math.abs(evasionInputDelta.y)<.001&&Math.abs(evasionInputDelta.z)<.001,
                    "Actual original native movement packet must accept the ordinary walking input before defensive planning");
            check(HunterMana.current(p)==inputMana&&FamilyConstructs.count(p)==0,"Ordinary walking input has no evasion source or native mana cost");
            report.put("evasion_native_walking_input_displacement",evasionInputDelta.length());
            evasionAt=ticks;evasionBeforeMana=HunterMana.current(p);evasionBeforeHealth=p.getHealth();evasionOrigin=p.position();evasionEye=p.getEyePosition();evasionLook=p.getLookAngle();
            castWatch=NativeCastCommits.observe(p,60,receipt->{
                String expectedRoot=advanced?"sans_instinctive_dodge":"sans_emergency_shortcut";
                check(receipt.ability()==PowerCatalog.get().abilities().get(expectedRoot)&&receipt.paidAmount()>0,"Actual original learned native evasion alias owns its payment");
                check(p.position().equals(evasionOrigin),"Actual native payment/commit must precede automatic displacement");
                int expected=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")).dodgeRecoveryTicks;
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")==expected,"Exact newly committed private native recovery must follow earned development");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates",expectedRoot)==expected,"Original actually committed alias clock and merged canonical clock must agree");
                report.put("evasion_original_learned_root",expectedRoot);report.put("evasion_original_alias_clock_preserved",true);
                evasionSawOriginal=true;evasionReceipts.add(receipt);report.put("evasion_native_recovery_ticks",expected);
            }).orElseThrow();
            evasionArrow=incomingArrow();
        }
        void automaticDodge(boolean enabled){
            var p=player.p;var before=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var request=new RangedPreferences(before.revision(),before.gaster(),before.bones(),before.gravity(),before.utility(),before.authority(),before.spending(),before.reserveMana(),enabled);
            check(RangedPreferencesStore.update(p,before.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Actual saved automatic dodge preference must pass native revision check");
        }
        void tickEvasion()throws Exception{
            var p=player.p;
            if(manualEvasionAt>0){tickManualEvasion();return;}
            if(waitingManual){
                check(ticks-waitClockAt<50,"Original recovery must expire before the explicit emergency key request");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")>0)return;
                waitingManual=false;beginManualEvasion();return;
            }
            if(waitingUnprotected){
                check(ticks-waitClockAt<50,"Original native recovery must expire normally before the disabled-preference control");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")>0)return;
                waitingUnprotected=false;unprotectedAt=ticks;unprotectedHealth=p.getHealth();unprotectedMana=HunterMana.current(p);unprotectedOrigin=p.position();evasionArrow=incomingArrow();return;
            }
            if(unprotectedAt==0){
                check(ticks-evasionAt<12||!evasionReceipts.isEmpty(),"Actual automatic native evasion must react before the approaching arrow");
                if(ticks-evasionAt<8)return;
                check(evasionSawOriginal&&evasionReceipts.size()==1&&evasionBeforeMana-HunterMana.current(p)==evasionReceipts.getFirst().paidAmount(),"Exactly one native maneuver/debit and no prepayment motion");
                check(p.position().distanceToSqr(evasionOrigin)>.25&&p.getHealth()==evasionBeforeHealth&&!p.isInvulnerable()&&!p.getAbilities().invulnerable&&!p.noPhysics,"Actual body must escape without immunity, noclip or HP protection");
                check(p.position().subtract(evasionOrigin).dot(evasionInputDelta)>=-.001,"Actual paid correction must not reverse the accepted original native walking direction");
                check(!evasionArrow.isRemoved()&&evasionArrow.position().subtract(evasionEye).dot(evasionLook)<-1,"Original real arrow must physically pass the old body while missing the actual displaced body");
                check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Original paid evasion source/shared utility capacity must release exactly");
                report.put("evasion_paid_native_mana",evasionReceipts.getFirst().paidAmount());report.put("evasion_paid_native_debit",evasionBeforeMana-HunterMana.current(p));
                report.put("evasion_actual_displacement",p.position().distanceTo(evasionOrigin));report.put("evasion_observer_saw_pre_movement_position",true);report.put("evasion_real_arrow_passed_old_body",true);report.put("evasion_source_and_capacity_released",true);
                report.put("evasion_native_walking_direction_preserved",true);
                castWatch.close();evasionArrow.discard();automaticDodge(false);
                waitingManual=true;waitClockAt=ticks;return;
            }
            if(ticks-unprotectedAt<8)return;
            check(HunterMana.current(p)==unprotectedMana&&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Disabled automatic preference must not fund any defense; ordinary native hit knockback remains allowed");
            check(p.getHealth()<unprotectedHealth,"The same actual native arrow must damage the original body when no evasion is authorized; no blanket hurt cancellation");
            report.put("evasion_disabled_real_arrow_health_lost",unprotectedHealth-p.getHealth());report.put("evasion_disabled_no_free_defense_or_payment",true);
            evasionArrow.discard();automaticDodge(true);evasionAt=0;
            persistentQueuedAt=ticks;
        }
        // Only the disposable Advanced lifecycle after all death, old-packet
        // refusal and fresh-body custody checks. No natural progression save.
        private int highAt,highRequested,highPrice,highPaid,highPhase;
        private boolean highDismissed;
        private List<Float> highEvents;
        private double savedInt,savedMaximum,savedBank,highBefore;
        private float highIncoming;
        private RangedPreferences highOriginal;
        private final List<FamilyExecution.PaidDamage> highFacts=new ArrayList<>();
        void afterPersistent()throws Exception{
            if(stage.equals("adopted")){finish();return;}
            priorBodyReady=ready;ready=null;var old=player.p;
            old.hurt(old.damageSources().genericKill(),Float.MAX_VALUE);check(!old.isAlive(),"Actual native death is required");
            player.respawn();
            check(player.p!=old&&!priorBodyReady.current(player.p)&&RangedPlayerSessions.ready(player.p).isEmpty(),"Replacement body must repeat saved custody proof");
            respawnAt=ticks;castAt=0;
        }
        void highGaster(int ticks)throws Exception{
            var p=player.p;var data=state(p);
            boolean pair=highPhase==2,titan=highPhase==1;
            String key=titan?"high_titan_":pair?"high_pair_":"high_standard_";
            int expected=titan?3280:pair?2624:1312;
            int sequence=30+4*highPhase;
            if(player.controls==null||player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            if(highOriginal==null){
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0)return;
                check(FamilyConstructs.count(p)==0,"High-output fixture requires a clean original source boundary");
                highOriginal=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var old=highOriginal;
                highPaid=0;highDismissed=false;highFacts.clear();highEvents=new ArrayList<>();
                report.put(key+"events",highEvents);
                p.teleportTo(.5,ARENA_FEET,.5);p.setYRot(0);p.setXRot(0);player.acknowledge();
                var single=new RangedPreferences.Gaster(RangedPreferences.Formation.WING,
                        pair?RangedPreferences.Firing.VOLLEY:RangedPreferences.Firing.SINGLE,
                        titan?RangedPreferences.BlasterType.TITAN:RangedPreferences.BlasterType.STANDARD,
                        pair?2:1,.5,RangedPreferences.Targeting.AUTO,RangedPreferences.Persistence.FOLLOW);
                var request=new RangedPreferences(old.revision(),single,old.bones(),old.gravity(),old.utility(),old.authority(),
                        old.spending(),old.reserveMana(),old.automaticDodge());
                check(RangedPreferencesStore.update(p,old.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Controlled half-output settings");
                savedInt=data.Intelligence;savedMaximum=data.Mana;savedBank=data.MP;
                data.Intelligence=8_000_000;data.Mana=40_000_000;data.MP=32_000_000;
                target=new PhysicsTarget(server.overworld());target.setPos(p.getX(),ARENA_FEET,p.getZ()+10);
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);target.setHealth(5000);
                check(server.overworld().addFreshEntity(target),"Original high-output target joins world");originalHealth=target.getHealth();
                report.put("high_gaster_controlled_fixture",true);return;
            }
            if(highRequested==0){
                highBefore=HunterMana.current(p);
                var quote=RangedNativeAdmission.prepare(p,PowerCatalog.get().abilities().get("gaster_blaster"));
                report.put(key+"quote",Map.of("reason",String.valueOf(quote.reason()),"int",data.Intelligence,"mana",highBefore));
                var prepared=quote.prepared().orElseThrow();highPrice=prepared.nativePrice();
                var program=prepared.program();double amount=prepared.totalNativeDamage();
                report.put(key+"selected",program.selectedRawOutput());report.put(key+"budget",amount);
                check(program.selectedRawOutput()==4_000_000&&program.shots().size()==(pair?2:1)&&amount==expected
                        &&highPrice>0&&HunterMana.current(p)==highBefore&&FamilyConstructs.count(p)==0,"Half-output quote without free activation");
                castWatch=NativeCastCommits.observe(p,80,r->{
                    check(highPaid==0&&r.ability()==PowerCatalog.get().abilities().get("gaster_blaster")
                            &&!r.borrowed()&&r.paidAmount()==highPrice&&highBefore-HunterMana.current(p)==highPrice,
                            "One exact high-output native debit");
                    highPaid=r.paidAmount();report.put(key+"paid",highPaid);
                }).orElseThrow();
                damageWatch=FamilyDamageObservations.open(p,()->true,body->body==target,highFacts::add).orElseThrow();
                prepared.close();highRequested=ticks;report.put(key+"requested_tick",ticks);
                if(pair)persistentInput(sequence,4,MonarchInputArbiter.Kind.PRESS);
                else{
                    persistentInput(sequence,1,MonarchInputArbiter.Kind.HOLD_BEGIN);
                    persistentInput(sequence+1,1,MonarchInputArbiter.Kind.HOLD_END);
                }
                return;
            }
            check(ticks-highRequested<80,"High-output source must land and retire");
            report.put(key+"facts",highFacts.size());
            if(pair&&highFacts.size()==2&&!highDismissed){
                var debit=highFacts.getLast().continuingDebit().orElseThrow();
                check(debit.damaging()&&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana(),
                        "Overlapping pulse repeat must spend a fresh native debit");
                report.put(key+"continuation_debit",debit.paidMana());
                persistentInput(sequence+1,5,MonarchInputArbiter.Kind.DISMISS_ALL);highDismissed=true;return;
            }
            if(highPaid==0||FamilyConstructs.count(p)>0)return;
            check(highIncoming==expected&&highFacts.size()==(pair?2:1)&&highEvents.size()==highFacts.size()
                    &&highEvents.stream().allMatch(value->value==expected)&&highFacts.getFirst().continuingDebit().isEmpty()
                    &&(!pair||highDismissed)&&target.getHealth()<originalHealth,
                    "One original incoming event and paid health loss per high-output pulse");
            report.put(key+"actual_hp_loss",originalHealth-target.getHealth());
            castWatch.close();damageWatch.close();target.discard();
            var now=RangedPreferencesStore.read(p).preferences().orElseThrow();
            var restore=new RangedPreferences(now.revision(),highOriginal.gaster(),now.bones(),now.gravity(),now.utility(),
                    now.authority(),now.spending(),now.reserveMana(),now.automaticDodge());
            check(RangedPreferencesStore.update(p,now.revision(),restore).status()==RangedPreferencesStore.Status.SAVED,"Restore pre-probe choices");
            data.Intelligence=savedInt;data.Mana=savedMaximum;data.MP=savedBank;
            report.put(key+"cleanup_tick",ticks);highRequested=0;highOriginal=null;
            if(++highPhase==3){highAt=0;finish();}
        }
        void persistentInput(int sequence,int action,MonarchInputArbiter.Kind kind){
            player.p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),sequence,action,kind.ordinal(),sequence)));
        }
        void beginPersistent(){
            var p=player.p;check(FamilyConstructs.count(p)==0,"Persistent deployment starts with no free inherited source");
            check(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")==0,"Original Gaster recovery must expire normally before deployment");
            var old=RangedPreferencesStore.read(p).preferences().orElseThrow();var g=old.gaster();
            var mode=advanced?RangedPreferences.Persistence.PURSUE:RangedPreferences.Persistence.STATION;
            var request=new RangedPreferences(old.revision(),new RangedPreferences.Gaster(g.formation(),g.firing(),g.type(),g.quantity(),g.outputFraction(),g.targeting(),mode),
                    old.bones(),old.gravity(),old.utility(),old.authority(),old.spending(),old.reserveMana(),old.automaticDodge());
            check(RangedPreferencesStore.update(p,old.revision(),request).status()==RangedPreferencesStore.Status.SAVED,"Explicit persistent manual choice uses the original saved revision check");
            target=advanced?new PhysicsTarget(server.overworld()):new Zombie(EntityType.ZOMBIE,server.overworld());
            target.setPos(p.getX(),ARENA_FEET,p.getZ()+10);target.setNoAi(!advanced);target.setNoGravity(!advanced);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);target.setHealth(5000);check(server.overworld().addFreshEntity(target),"Original real persistent target joins the disposable world");
            persistentAt=ticks;persistentMana=HunterMana.current(p);
            castWatch=NativeCastCommits.observe(p,140,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("gaster_blaster"),"Original learned Gaster root owns persistent admission");
                persistentReceipts.add(receipt);persistentNativeTick=server.getTickCount();
            }).orElseThrow();
            damageWatch=FamilyDamageObservations.open(p,()->true,body->body==target,persistentFacts::add).orElseThrow();
            persistentInput(20,4,MonarchInputArbiter.Kind.PRESS);
            persistentInput(20,4,MonarchInputArbiter.Kind.PRESS);
            report.put("gaster_persistent_requested_mode",mode.name());
        }
        void tickPersistent()throws Exception{
            var p=player.p;int elapsed=server.getTickCount()-persistentNativeTick;
            if(persistentReceipts.isEmpty()){check(ticks-persistentAt<10,"Actual key4 deployment must commit promptly");return;}
            check(persistentReceipts.size()==1,"A continuing volley or input replay must not create another root cast");
            if(persistentSource==null){
                var sources=server.overworld().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(8),source->source.ownedBy(p));
                check(sources.size()==1&&sources.getFirst().persistent()&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),"One exact original funded persistent source required");
                persistentSource=sources.getFirst();persistentOccupied=RangedCombatRuntime.current(p).orElseThrow().capacity().occupied();
                originalDeployment=persistentSource.frame().orElseThrow().nodes().stream().map(RangedBlasterFrame.Node::origin).toList();
            }
            if(lowManaAt>0){
                check(persistentSource.continuingDebits().size()==lowManaDebitCount&&HunterMana.current(p)==lowManaBank,
                        "An exhausted original source must not take another native payment, refund or authorize free work");
                if(!persistentSource.isRemoved()){
                    check(ticks-lowManaAt<=21,"Insufficient native upkeep must retire the original persistent source at its next bounded payment");return;
                }
                check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0
                        &&RangedCombatRuntime.current(p).orElseThrow().manaDemands().isEmpty(),"Low-mana failure releases exact source, shared capacity and future demands");
                if(lowManaRetiredAt==0)lowManaRetiredAt=ticks;if(ticks-lowManaRetiredAt<3)return;
                report.put("gaster_persistent_low_mp_retired_without_payment",true);report.put("gaster_persistent_exact_cleanup",true);report.put("gaster_persistent_no_free_resurrection",true);
                castWatch.close();damageWatch.close();target.discard();persistentAt=0;afterPersistent();return;
            }
            if(dismissAt>0){
                check(persistentSource.isRemoved()&&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Dismissal releases the exact real source and shared capacity");
                check(HunterMana.current(p)==dismissMana&&RangedCombatRuntime.current(p).orElseThrow().manaDemands().isEmpty(),"Dismissed source cannot continue taking upkeep/firing payments or holding another source budget");
                if(ticks-dismissAt<5)return;
                castWatch.close();damageWatch.close();target.discard();persistentAt=0;
                report.put("gaster_persistent_exact_cleanup",true);report.put("gaster_persistent_no_free_resurrection",true);afterPersistent();return;
            }
            check(!persistentSource.isRemoved()&&persistentSource.fundedActive()&&persistentSource.leaseValid()&&FamilyConstructs.count(p)==1,"Sustained work must retain its original live native-funded body");
            check(persistentOccupied.equals(RangedCombatRuntime.current(p).orElseThrow().capacity().occupied()),"Persistent and temporary work share the original still-occupied capacity; renewal cannot free or create points");
            var debits=persistentSource.continuingDebits();
            check(debits.stream().allMatch(d->d.paidMana()>0&&d.beforeMana()-d.afterMana()==d.paidMana()),"Every continuing debit must be actual exact positive original native MP loss");
            check(persistentMana-HunterMana.current(p)==persistentReceipts.getFirst().paidAmount()+debits.stream().mapToInt(FamilyExecution.GasterDebit::paidMana).sum(),"Original bank delta must equal initial native cast plus all actual upkeep/firing debits");
            var continued=persistentFacts.stream().filter(f->f.continuingDebit().isPresent()).toList();
            check(continued.stream().allMatch(f->f.originalTarget()==target&&f.actor()==p&&f.nativeInvocation().equals(persistentReceipts.getFirst().eventId())
                    &&f.nativeServerTick()-f.continuingDebit().orElseThrow().nativeTick()>=8
                    &&debits.stream().anyMatch(d->d==f.continuingDebit().orElseThrow()&&d.damaging())),"A later real hit needs its own original native debit/exposure and full elapsed charge; entry payment cannot stand in for upkeep");
            if(pauseAt==0&&!continued.isEmpty()&&elapsed>=35){
                var frame=persistentSource.frame().orElseThrow();
                if(advanced)check(frame.nodes().stream().anyMatch(node->node.origin().distanceToSqr(p.position())>16),"Actual Pursue paid cycle repositions bounded heads toward the observed enemy");
                else check(frame.nodes().stream().map(RangedBlasterFrame.Node::origin).toList().equals(originalDeployment),"Actual Station paid cycle keeps original world origins");
                double before=HunterMana.current(p);persistentInput(21,4,MonarchInputArbiter.Kind.PRESS);
                check(persistentSource.paused()&&HunterMana.current(p)==before,"Pause is an input state change, never a free new cast or extra debit");
                var runtime=RangedCombatRuntime.current(p).orElseThrow();var choices=RangedPreferencesStore.read(p).preferences().orElseThrow();
                var demands=runtime.manaDemands();check(demands.size()==1&&demands.getFirst().nativePrice()>0,"Original live persistent source publishes its real bounded upkeep estimate");
                var forecast=RangedManaForecast.estimate(demands);int emergency=HunterMana.cost(p,AbilityCost.LOW);
                var d=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans"));
                var quote=RangedManaPlanner.work(p,choices,runtime.capacity(),new RangedCapacityLedger.Limits(d.blasterPoints,d.bonePoints),RangedManaPlanner.Pool.UTILITY,
                        1,1,1,emergency,demands,runtime.spending(),com.huntersandgates.progression.UncappedProgressionRules.Band.NOMINAL).quote().orElseThrow();
                check(quote.current(p,choices)&&quote.reserveMana()>=Math.max(choices.reserveMana(),2.0*emergency)+forecast.dueSecond()
                        &&forecast.dueSecond()>0&&HunterMana.current(p)==before&&persistentOccupied.equals(runtime.capacity().occupied()),
                        "A different planned workload protects the real source upkeep without spending its forecast or changing the bank/capacity");
                report.put("gaster_persistent_shared_upkeep_forecast_only",true);report.put("gaster_persistent_forecast_due_second",forecast.dueSecond());
                pauseAt=ticks;pausedPaidVolleys=(int)debits.stream().filter(FamilyExecution.GasterDebit::damaging).count();return;
            }
            if(pauseAt>0&&resumeAt==0){
                check(debits.stream().filter(FamilyExecution.GasterDebit::damaging).count()==pausedPaidVolleys,"Paused group finishes paid charges without authorizing any new firing cycle");
                if(ticks-pauseAt<35)return;
                check(persistentSource.frame().orElseThrow().nodes().stream().allMatch(node->node.phase()==RangedBlasterFrame.Phase.IDLE),
                        "A paid paused deployment publishes idle heads, not a new charge/beam or permanently fading temporary nodes");
                report.put("gaster_persistent_paused_native_idle_frame",true);
                double before=HunterMana.current(p);var frame=persistentSource.frame().orElseThrow();
                persistentInput(22,5,MonarchInputArbiter.Kind.TAP);
                check(persistentSource.frame().orElseThrow().equals(frame)&&HunterMana.current(p)==before,"Recall intent cannot freely relocate a previously committed charge");
                persistentInput(23,4,MonarchInputArbiter.Kind.PRESS);check(!persistentSource.paused()&&HunterMana.current(p)==before,"Resume cannot mint funding or resurrect a source");resumeAt=ticks;return;
            }
            if(resumeAt>0&&!recallObserved&&ticks-resumeAt>=10){
                check(persistentSource.frame().orElseThrow().nodes().stream().allMatch(node->node.origin().distanceToSqr(p.position())<=9),"Paid recalled Wing must really return near the original player");recallObserved=true;
            }
            if(resumeAt>0&&ticks-resumeAt>=25){
                check(continued.stream().anyMatch(f->f.continuingDebit().orElseThrow().nativeTick()>=persistentNativeTick+resumeAt-persistentAt),"Resumed group must actually pay and hit again after its fresh charge");
                check(recallObserved,"Actual paid recall must precede sustained acceptance");
                check(elapsed>40&&debits.stream().anyMatch(d->!d.damaging()),"Sustained source must outlive its finite entry program and pay native maintenance");
                report.put("gaster_persistent_actual_debit",persistentMana-HunterMana.current(p));report.put("gaster_persistent_entry_price",persistentReceipts.getFirst().paidAmount());
                report.put("gaster_persistent_upkeep_debit",debits.stream().filter(d->!d.damaging()).mapToInt(FamilyExecution.GasterDebit::paidMana).sum());
                report.put("gaster_persistent_firing_debit",debits.stream().filter(FamilyExecution.GasterDebit::damaging).mapToInt(FamilyExecution.GasterDebit::paidMana).sum());
                report.put("gaster_persistent_continued_native_hits",continued.size());report.put("gaster_persistent_elapsed_native_ticks",elapsed);
                report.put("gaster_persistent_min_charge_ticks",continued.stream().mapToInt(f->f.nativeServerTick()-f.continuingDebit().orElseThrow().nativeTick()).min().orElseThrow());
                report.put("gaster_persistent_pause_paid_finish_only",true);report.put("gaster_persistent_manual_mode_and_paid_recall",true);report.put("gaster_persistent_one_root_receipt",true);report.put("gaster_persistent_shared_capacity_retained",true);
                if(stage.equals("reopened")){
                    // Negative fixture only: remove real native MP through its
                    // original spend API. No capability write/refund/top-up,
                    // recovery reset, new cast or source authority is supplied.
                    double bank=HunterMana.current(p);int protectedDefense=2*HunterMana.cost(p,AbilityCost.LOW);
                    int drain=(int)Math.floor(bank)-Math.max(0,protectedDefense-1);
                    check(drain>0&&HunterMana.spend(p,drain)&&bank-HunterMana.current(p)==drain,
                            "Controlled negative fixture removes an exact positive amount of actual native mana");
                    lowManaAt=ticks;lowManaBank=HunterMana.current(p);lowManaDebitCount=debits.size();
                    check(lowManaBank<protectedDefense,"Actual bank must be below the protected native survival reserve");
                    report.put("gaster_persistent_low_mp_fixture_native_debit",drain);report.put("gaster_persistent_low_mp_bank",lowManaBank);report.put("gaster_persistent_low_mp_protected_reserve",protectedDefense);
                }else{
                    persistentInput(24,5,MonarchInputArbiter.Kind.DISMISS_ALL);dismissAt=ticks;dismissMana=HunterMana.current(p);
                    persistentInput(24,5,MonarchInputArbiter.Kind.DISMISS_ALL);report.put("gaster_persistent_actual_dismiss_input",true);
                }
            }
            check(ticks-persistentAt<130,"Persistent payment/pause/resume/recall proof keeps its original bounded native scenario");
        }
        void beginManualEvasion(){
            var p=player.p;player.acknowledge();manualEvasionAt=ticks;manualBeforeMana=HunterMana.current(p);manualBeforeHealth=p.getHealth();manualOrigin=p.position();manualEye=p.getEyePosition();
            check(!RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge(),"Explicit emergency key works with the saved automatic driver disabled");
            castWatch=NativeCastCommits.observe(p,40,receipt->{
                String root=advanced?"sans_instinctive_dodge":"sans_emergency_shortcut";
                check(receipt.ability()==PowerCatalog.get().abilities().get(root)&&receipt.paidAmount()>0&&p.position().equals(manualOrigin),"Actual native emergency key must commit the original learned alias before movement");
                manualObserved=true;manualReceipts.add(receipt);
            }).orElseThrow();evasionArrow=incomingArrow();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),advanced?9:7,12,MonarchInputArbiter.Kind.PRESS.ordinal(),advanced?7:5)));
        }
        void tickManualEvasion(){
            var p=player.p;
            if(manualReceipts.isEmpty()){check(ticks-manualEvasionAt<10,"Explicit native emergency key must commit promptly");return;}
            if(ticks-manualEvasionAt<8)return;
            check(manualObserved&&manualReceipts.size()==1&&manualBeforeMana-HunterMana.current(p)==manualReceipts.getFirst().paidAmount(),"Exactly one actual native emergency-key receipt/debit");
            check(p.position().distanceToSqr(manualOrigin)>.25&&p.getHealth()==manualBeforeHealth&&!evasionArrow.isRemoved()&&evasionArrow.position().subtract(manualEye).dot(evasionLook)<-1,"Explicit native emergency key must really move the original body and let the original arrow pass its old body");
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Manual emergency source/shared capacity must retire exactly");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),advanced?9:7,12,MonarchInputArbiter.Kind.PRESS.ordinal(),advanced?7:5)));
            check(manualReceipts.size()==1&&manualBeforeMana-HunterMana.current(p)==manualReceipts.getFirst().paidAmount(),"Replayed original emergency packet cannot fund another maneuver");
            report.put("manual_evasion_paid_native_mana",manualReceipts.getFirst().paidAmount());report.put("manual_evasion_paid_native_debit",manualBeforeMana-HunterMana.current(p));report.put("manual_evasion_actual_displacement",p.position().distanceTo(manualOrigin));
            report.put("manual_evasion_real_arrow_missed",true);report.put("manual_evasion_automatic_disabled",true);report.put("manual_evasion_source_capacity_released",true);report.put("manual_evasion_input_replay_rejected",true);
            castWatch.close();evasionArrow.discard();manualEvasionAt=0;waitingUnprotected=true;waitClockAt=ticks;
        }
        void cast(){
            var p=player.p;custody();
            for(int x=-8;x<=8;x++)for(int z=-8;z<=40;z++)server.overworld().setBlockAndUpdate(new BlockPos(x,ARENA_FEET-1,z),Blocks.STONE.defaultBlockState());
            p.teleportTo(.5,ARENA_FEET,.5);p.setYRot(0);p.setXRot(0);player.acknowledge();
            // Both collision fixtures retain actual native knockback/travel.
            // A NoAI target can retain velocity without moving, which makes an
            // automatic blue-bone forecast unsuitable for a stationary proof.
            target=new PhysicsTarget(server.overworld());target.setPos(.5,ARENA_FEET,10.5);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);target.setHealth(5000);check(server.overworld().addFreshEntity(target),"Actual native target joins world");originalHealth=target.getHealth();
            var runtime=RangedCombatRuntime.current(p).orElseThrow();var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
            double beforeQuote=HunterMana.current(p);var occupied=runtime.capacity().occupied();
            var observed=RangedCombatObservation.capture(p,32,null,t->t.level()==p.level()&&p.serverLevel().getWorldBorder().isWithinBounds(t.getBoundingBox())).orElseThrow();
            var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans"));
            var boneQuote=RangedBonePlanning.prepare(p,preferences,observed,runtime,development,List.of(),HunterMana.cost(p,AbilityCost.LOW),List.of()).prepared().orElseThrow();
            check(boneQuote.beforePayment(p,preferences)&&boneQuote.program().weightedPoints()<=development.bonePoints&&boneQuote.program().nativeEntryPrice()>0,
                    "Actual native shared-resource context can prepare a bounded charged bone program");
            check(HunterMana.current(p)==beforeQuote&&runtime.capacity().occupied().equals(occupied)&&FamilyConstructs.count(p)==0&&target.getHealth()==originalHealth,
                    "Preparing future bone work grants no capacity, payment, source or damage");
            report.put("bone_preparation_only",true);report.put("bone_preparation_native_price",boneQuote.program().nativeEntryPrice());report.put("bone_preparation_points",boneQuote.program().weightedPoints());
            castWatch=NativeCastCommits.observe(p,100,receipt->{receipts.add(receipt);castServerTick=server.getTickCount();
                int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster");check(cooldown>0,"Actual native root cooldown must commit");report.put("native_cooldown_at_commit",cooldown);
            }).orElseThrow();damageWatch=FamilyDamageObservations.open(p,()->true,t->t==target,facts::add).orElseThrow();
            beforeMana=HunterMana.current(p);
            check(player.controls!=null&&player.controls.owner().equals(p.getUUID()),"Actual server-issued owner controls snapshot required");
            report.put("controls_session",player.controls.session().toString());
            var nonce=player.controls.session();settingsAt=ticks;wheelRevision=RangedPreferencesStore.read(p).preferences().orElseThrow().revision();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,1,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),1)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,2,2,1,wheelRevision,RangedWheelFields.FORMATION.ordinal(),RangedPreferences.Formation.WING.ordinal())));
        }
        void tickLearning()throws Exception{
            var p=player.p;check(!advanced,"Post-Job learning uses its declared historical Beginner checkpoint");
            check(ticks-readyAt<100,"Original periodic learning must supply baseline roots within its bounded native cadence");
            var roots=List.of("gaster_blaster","bone_barrage","shortcut","sans_soul_grip","sans_emergency_shortcut");
            if(!roots.stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())))return;
            check(roots.stream().allMatch(id->com.huntersandgates.platform.PowerEvolution.canUse(p,PowerCatalog.get().abilities().get(id))),"Every normally learned baseline root is usable under the already authenticated native Judgment job");
            var flight=PowerCatalog.get().abilities().get(RangedFlightRules.ROOT);
            check(RangedJobTrial.completedNativeJob(p),"Flight learning requires the original completed native Job proof separately from baseline roots");
            if(!HunterSkills.hasLearned(p,flight.name()))return;
            check(com.huntersandgates.platform.PowerEvolution.canUse(p,flight),"The canonical normally learned Flight root must pass actual native Job eligibility");
            for(var utility:RangedUtilityRules.Mode.values()){
                if(!HunterSkills.hasLearned(p,utility.name))return;
                var ability=PowerCatalog.get().abilities().get(utility.root);
                check(ability!=null&&ability.name().equals(utility.name)&&com.huntersandgates.platform.PowerEvolution.canUse(p,ability),
                        "Normally learned utility roots must pass exact current native Job eligibility");
            }
            custody();check(FamilyConstructs.count(p)==0,"Learning cannot create paid or free combat sources");
            check(!RangedJobTrial.certified(p)&&!com.huntersandgates.families.sans.SansQualification.trueAuthority(p)
                            &&com.huntersandgates.classes.HunterAdvancements.definition(p).filter(d->d.id().equals("judgment")).isPresent(),
                    "Normal post-Job learning retains native ownership without inventing a new chamber certificate or Authority");
            report.put("learning_before",learned);report.put("learning_after",state(p).Plist);report.put("learning_original_periodic_owner",true);
            report.put("learning_original_skills_preserved",true);report.put("learning_only_consolidated_additions",true);
            report.put("learning_flight_root",RangedFlightRules.ROOT);report.put("learning_flight_name",flight.name());
            report.put("learning_flight_completed_native_job",true);report.put("learning_flight_original_periodic_owner",true);
            report.put("learning_utility_roots",Map.of(RangedUtilityRules.EYE,RangedUtilityRules.Mode.EYE.name,
                    RangedUtilityRules.BREAK_FREE,RangedUtilityRules.Mode.BREAK_FREE.name));
            report.put("learning_utilities_completed_native_job",true);report.put("learning_utilities_original_periodic_owner",true);
            report.put("learning_baseline_usable_after_job",true);report.put("learning_native_job_retained",true);report.put("learning_no_trial_or_authority_grant",true);
            report.put("learning_actual_skill_points",state(p).SkillPoints);report.put("learning_actual_level",state(p).Level);
            report.put("learning_elapsed_native_ticks",ticks-readyAt);finish();
        }
        void finish()throws Exception{
            if(!stage.equals("seed")&&!meleeRequested&&!Boolean.getBoolean("huntersgates.sansNativeJobJourney")&&!Boolean.getBoolean("huntersgates.sansLearningJourney")
                    &&!Boolean.getBoolean("huntersgates.sansGasterLifecycle")&&!Boolean.getBoolean("huntersgates.sansGravityJourney"))manualSettings();
            check(server.getConnection().getConnections().contains(player.transport)&&player.transport.getPacketListener()==player.p.connection&&player.p.tickCount-player.playerTicksAtJoin>=2,"Actual original server connection must tick the real current native player body");
            report.put("native_connection_registered",true);report.put("native_connection_current_listener",true);report.put("native_actual_player_ticks",player.p.tickCount-player.playerTicksAtJoin);
            custody();storage(server).save(player.p);player.close();server.saveEverything(true,true,true);IOUtilities.waitUntilIOWorkerComplete();
            report.put("status","passed");report.put("learned",learned);report.put("finished_tick",server.overworld().getGameTime());
            Files.writeString(directory.resolve(stage+"-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report)+"\n");finished=true;server.halt(false);
        }
        void manualSettings(){
            var p=player.p;var before=RangedPreferencesStore.read(p).preferences().orElseThrow();var nonce=player.controls.session();
            double mana=HunterMana.current(p);var occupied=RangedCombatRuntime.current(p).orElseThrow().capacity().occupied();int sources=FamilyConstructs.count(p);
            var one=new MonarchControlPacket.Choice(nonce,10001,2,10000,before.revision(),RangedManualFields.BLASTER_QUANTITY.wireId(),before.gaster().quantity()==1?0:1);
            try{report.put("manual_settings_original_host_before",inputHostObservation(p));}catch(ReflectiveOperationException failure){throw new AssertionError("Original native input host diagnosis failed",failure);}
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,10000,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),10000)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(one));
            var edited=RangedPreferencesStore.read(p).preferences().orElseThrow();
            check(edited.equals(RangedManualFields.BLASTER_QUANTITY.apply(before,one.value()).nextRevision()),"An actual admitted manual settings packet must preserve every unrelated setting and save exactly once");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(one));
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().equals(edited),"Original manual choice replay must not edit again");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,10002,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),10002)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,10003,2,10002,edited.revision(),RangedManualFields.BLASTER_QUANTITY.wireId(),before.gaster().quantity())));
            var restored=RangedPreferencesStore.read(p).preferences().orElseThrow();check(restored.equals(before.nextRevision().nextRevision()),"Explicit native restore preserves exact original choices without a cast");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,10004,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),10004)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,10005,2,10004,restored.revision(),63,1)));
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().equals(restored),"Unknown native manual field must close its lease without changing preferences");
            check(HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().equals(occupied),"Actual manual settings cannot debit mana, spawn effects or reserve capacity");
            report.put("manual_settings_original_lease_without_cast",true);report.put("manual_settings_replay_and_unknown_rejected",true);report.put("manual_settings_exact_choices_restored",true);
            check(com.huntersandgates.families.sans.SansMenuNetwork.send(p,true),"Original Sans menu command must use the current adopted controls route");player.acknowledge();
            check(nonce.equals(player.settingsOpened)&&!player.legacyMenuObserved,"Actual adopted menu sends its original session and never the retired legacy controls");report.put("manual_settings_native_menu_uses_current_session",true);
        }
    }
    /** Observe the actual registered server cue after native payment.
     * A controller alone does not establish a rendered client pose. */
    private static Map<String,Object> paidPose(ServerPlayer owner,String root,UUID event,String expected){
        var cue=com.huntersandgates.families.sans.SansCastMotions.cue(owner).orElseThrow(
                ()->new AssertionError("Missing paid "+expected+" cue for "+root));
        check(cue.gesture().name().equals(expected)&&cue.source().equals(root)&&cue.lease().valid(owner)
                &&event.equals(cue.lease().nativeCastIdentity()),"Actual paid pose must name this original root, actor lease and receipt");
        return Map.of("source",root,"event",event,"generation",cue.generation(),"gesture",cue.gesture().name(),
                "native_tick",owner.server.getTickCount());
    }
}
