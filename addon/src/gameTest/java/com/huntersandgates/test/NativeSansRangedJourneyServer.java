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
 * proves custody/payment only; never an earned trial, boss or Authority grant. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class NativeSansRangedJourneyServer {
    private static final int ARENA_FEET=64;
    private record NativeSkillSample(UUID owner,int body,String world,int nativeTick,int playerTick,String learned,
            double level,double job,double points,double mana,double maximum,int sources,long revision){}
    private record NativeSkillSerialization(String originalOwner,NativeSkillSample before,NativeSkillSample after,long invocation){}
    private static NativeSkillSample nativeSkillSample(ServerPlayer p){
        var preferences=RangedPreferencesStore.read(p).preferences().orElse(null);var state=state(p);
        return new NativeSkillSample(p.getUUID(),System.identityHashCode(p),p.level().dimension().location().toString(),p.server.getTickCount(),p.tickCount,
                state.Plist,state.Level,state.JOB,state.SkillPoints,HunterMana.current(p),HunterMana.maximum(p),FamilyConstructs.count(p),preferences==null?-1:preferences.revision());
    }
    public static void observeOriginalNativeSkillSerializer(ServerPlayer p,boolean before){
        var scenario=active;
        if(scenario==null||!(scenario.levitationRequested||scenario.meleeRequested||scenario.eyeRequested)||scenario.stage.equals("seed")||scenario.finished||scenario.player==null||scenario.player.p!=p
                ||!p.server.isSameThread()||p.server.getPlayerList().getPlayer(p.getUUID())!=p)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(frame->
                frame.getDeclaringClass()==net.solocraft.util.JobSkillManager.class&&frame.getMethodName().equals("syncJobSkills"))))return;
        if(before){scenario.nativeSerializerBefore=nativeSkillSample(p);return;}
        var prior=scenario.nativeSerializerBefore;scenario.nativeSerializerBefore=null;if(prior==null)return;
        if(scenario.nativeSkillSerializations.size()>=64){scenario.nativeSerializationOverflow++;return;}
        scenario.nativeSkillSerializations.add(new NativeSkillSerialization("net.solocraft.util.JobSkillManager.syncJobSkills",prior,nativeSkillSample(p),scenario.nextNativeSkillCall()));
    }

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
        if(active.jobJourney!=null)return;
        try{if(active.eyeJourney!=null)active.eyeJourney.tick();else if(active.levitationJourney!=null)active.levitationJourney.tick();else if(active.meleeJourney!=null)active.meleeJourney.tick();else if(active.lifecycle!=null)active.lifecycle.tick();else if(active.gravityJourney!=null)active.gravityJourney.tick();else active.tick();}catch(Throwable t){fail(e.getServer(),t);}
    }
    /** Native tickCount has already advanced at this event. Submit the Job
     * driver's ordinary user packets before world/controller/passive work,
     * rather than after that tick's original shared work budget is consumed.
     * The original connection alone still ticks the actual player body. */
    @SubscribeEvent public static void jobInputs(ServerTickEvent.Pre e){
        if(active==null||active.finished||active.server!=e.getServer()||active.jobJourney==null)return;
        try{active.jobJourney.tick();}catch(Throwable t){fail(e.getServer(),t);}
    }
    /** Actual opaque native hurt scope only. No extra admission, ledger read,
     * world query, damage call or scope/fact mutation. */
    public static void originalConversionExternalEntryProbe(net.neoforged.bus.api.ICancellableEvent event,net.minecraft.world.level.LevelAccessor world,
            net.minecraft.world.damagesource.DamageSource source,net.minecraft.world.entity.Entity victim,net.minecraft.world.entity.Entity attacker,
            net.minecraft.world.damagesource.DamageSource converted,float amount){
        var s=active;if(s==null||s.finished||s.jobJourney==null||s.probingNativeConversion||s.nativeConversionExternalRefusals>=64
                ||!s.server.isSameThread()||victim!=s.player.p||world!=victim.level())return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(12).anyMatch(f->f.getDeclaringClass()==net.solocraft.procedures.BeforePlayerHurtProcedure.class)))return;
        s.probingNativeConversion=true;RangedHostileDamageObservation.Conversion forged=null;
        try{
            // Exact real cancelled event/source/victim/attacker arguments at
            // native entry, but this independent test caller is NOT SLR.
            // The recursive test observation is suppressed, never the native
            // factory/caller check. No event or damage is manufactured.
            forged=RangedHostileDamageObservation.beginNativeConversion(event,world,source,victim,attacker,converted,amount);
            check(forged==null,"An external caller cannot arm conversion even with the exact current cancelled native event arguments");
            s.report.put("native_conversion_actual_external_entry_refusals",++s.nativeConversionExternalRefusals);
        }finally{if(forged!=null)forged.close();s.probingNativeConversion=false;}
    }
    public static void originalHostileKarmaGain(RangedHostileDamageObservation.Fact fact,Object original,UUID invocation,UUID event,double lost,int tick,double gain){
        var s=active;if(s==null||s.finished||s.jobJourney==null||fact==null||fact.owner()!=s.player.p||!s.server.isSameThread())return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(8).anyMatch(f->f.getDeclaringClass()==RangedCombatRuntime.class&&f.getMethodName().equals("confirmedHostileKarma"))))return;
        check(original==fact.attacker()&&invocation.equals(fact.attacker().getUUID())&&event.equals(fact.event())&&lost==fact.actualLost()
                &&tick==s.server.getTickCount()&&Double.isFinite(gain)&&gain>=0&&gain<=Math.min(2,lost*.1)+1e-6,
                "Only the same original consumed native hostile fact and bounded ledger result may be observed");
        if(s.originalHostileKarmaGains.size()==64){s.originalHostileKarmaGains.remove(32);s.report.put("original_hostile_karma_gain_observations_omitted",++s.omittedHostileKarmaGains);}
        s.originalHostileKarmaGains.add(Map.of("native_tick",tick,"owner",fact.owner().getUUID(),"body",System.identityHashCode(fact.owner()),
                "original_attacker",fact.attacker().getUUID(),"original_attacker_body",System.identityHashCode(fact.attacker()),"original_event",event,"actual_health_and_absorption_lost",lost,"actual_ledger_gain",gain));
    }
    /** Actual opaque native hurt scope only. No extra admission, ledger read,
     * world query, damage call or scope/fact mutation. */
    public static void originalHostileKarmaScope(RangedHostileDamageObservation.Scope scope,boolean accepted){
        var s=active;if(s==null||s.finished||s.jobJourney==null||scope==null||!s.server.isSameThread())return;
        var stack=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(24).toList());
        if(stack.stream().noneMatch(f->f.getDeclaringClass()==RangedHostileDamageObservation.class&&f.getMethodName().equals("complete"))
                ||stack.stream().noneMatch(f->f.getDeclaringClass()==LivingEntity.class))return;
        try{
            var ownerField=scope.getClass().getDeclaredField("owner");ownerField.setAccessible(true);
            if(ownerField.get(scope)!=s.player.p||s.server.getPlayerList().getPlayer(s.player.p.getUUID())!=s.player.p)return;
            if(s.originalHostileKarmaScopes.size()==64){s.originalHostileKarmaScopes.remove(32);s.report.put("original_hostile_karma_scope_observations_omitted",++s.omittedHostileKarmaScopes);}
            var row=new LinkedHashMap<String,Object>();var p=s.player.p;
            row.put("owner",p.getUUID());row.put("body",System.identityHashCode(p));row.put("native_tick",s.server.getTickCount());row.put("player_tick",p.tickCount);
            row.put("original_native_accepted",accepted);row.put("original_native_player_flag",state(p).Player);
            row.put("actual_health",p.getHealth());row.put("actual_absorption",p.getAbsorptionAmount());
            for(String name:List.of("session","tick","health","absorption","incoming","pre","post","preHealth","preAbsorption","damage","absorbed","invalid","closed","completed")){
                var field=scope.getClass().getDeclaredField(name);field.setAccessible(true);var value=field.get(scope);
                row.put(name,value instanceof Float f&&!Float.isFinite(f)?Map.of("finite",false,"original_nonfinite",Float.toString(f)):value);
            }
            var sourceField=scope.getClass().getDeclaredField("source");sourceField.setAccessible(true);var source=(net.minecraft.world.damagesource.DamageSource)sourceField.get(scope);
            var conversionField=scope.getClass().getDeclaredField("conversion");conversionField.setAccessible(true);row.put("original_native_conversion_scope",conversionField.get(scope)!=null);
            row.put("original_damage_type",source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("unbound"));
            if(source.getEntity()!=null){row.put("original_attacker",source.getEntity().getUUID());row.put("original_attacker_body",System.identityHashCode(source.getEntity()));}
            if(source.getDirectEntity()!=null){row.put("original_direct_entity",source.getDirectEntity().getUUID());row.put("original_direct_type",source.getDirectEntity().getType().toShortString());}
            var scopes=RangedHostileDamageObservation.class.getDeclaredField("ACTIVE");scopes.setAccessible(true);
            var actual=((ThreadLocal<?>)scopes.get(null)).get();row.put("original_active_depth",actual instanceof Deque<?> entries?entries.size():0);
            row.put("original_stack",stack.stream().map(StackWalker.StackFrame::toString).toList());s.originalHostileKarmaScopes.add(row);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original hostile Karma scope observation API changed",failure);}
    }
    /** Observe the actual owned controller call, including native root cooldown.
     * Does not query the world, invoke a source, alter inputs or compute plans. */
    public static void originalJobGasterTick(RangedGasterController source,boolean before){
        var s=active;if(s==null||s.finished||s.jobJourney==null||source==null||!s.server.isSameThread()
                ||source.getServer()!=s.server||!source.ownedBy(s.player.p))return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(6).anyMatch(frame->
                frame.getDeclaringClass()==RangedGasterController.class&&frame.getMethodName().equals("serverTick"))))return;
        if(s.originalGasterTicks.size()>=64){s.report.put("original_job_gaster_tick_observations_omitted",++s.omittedGasterTicks);s.originalGasterTicks.remove(32);}
        var p=s.player.p;var row=new LinkedHashMap<String,Object>();
        row.put("native_tick",s.server.getTickCount());row.put("boundary",before?"HEAD":"RETURN");row.put("owner",p.getUUID());row.put("body",System.identityHashCode(p));
        row.put("original_source",source.getUUID());row.put("original_source_identity",System.identityHashCode(source));row.put("source_age",source.controllerAge());row.put("source_position",source.position());row.put("owner_position",p.position());
        row.put("source_removed",source.isRemoved());row.put("source_funded",source.fundedActive());row.put("source_lease_valid",source.leaseValid());row.put("persistent",source.persistent());row.put("paused",source.paused());
        row.put("original_root_cooldown",AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster"));row.put("actual_native_mana",HunterMana.current(p));
        var debits=source.continuingDebits();row.put("original_continuing_debits",debits.size());
        if(!debits.isEmpty()){var debit=debits.getLast();row.put("last_actual_debit",Map.of("event",debit.event(),"native_tick",debit.nativeTick(),"paid",debit.paidMana(),"before",debit.beforeMana(),"after",debit.afterMana(),"damaging",debit.damaging()));}
        source.frame().ifPresent(frame->{row.put("original_frame_revision",frame.revision());row.put("original_frame_nodes",frame.nodes().size());
            row.put("original_frame_phases",frame.nodes().stream().collect(java.util.stream.Collectors.groupingBy(node->node.phase().name(),java.util.stream.Collectors.counting())));});
        try{runtimeObservation(p).ifPresent(observation->row.put("actual_existing_ranged_runtime",observation));}
        catch(ReflectiveOperationException unavailable){row.put("existing_runtime_diagnostic_unavailable",unavailable.toString());}
        s.originalGasterTicks.add(row);
    }
    /** Original incoming attempts before the native damage-type conversion.
     * The normal observer below still runs unchanged. This separate bounded
     * trace never cancels, mutates or supplies an input to the Job driver. */
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGHEST,receiveCanceled=true)
    public static void originalJobIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event){
        var s=active;if(s==null||s.finished||s.jobJourney==null||event.getEntity()!=s.player.p||!s.server.isSameThread())return;
        var damage=event.getSource();var direct=damage.getDirectEntity();
        if(!(direct instanceof net.minecraft.world.entity.projectile.Projectile projectile))return;
        if(s.originalProjectileIncoming.size()>=64){s.report.put("original_job_projectile_incoming_omitted",++s.omittedProjectileIncoming);s.originalProjectileIncoming.remove(32);}
        var p=s.player.p;var row=new LinkedHashMap<String,Object>();
        row.put("native_tick",s.server.getTickCount());row.put("player_tick",p.tickCount);row.put("owner",p.getUUID());row.put("body",System.identityHashCode(p));
        row.put("original_damage_type",damage.getMsgId());row.put("original_attempt_amount",event.getAmount());row.put("canceled_at_observation",event.isCanceled());
        row.put("owner_position",p.position());row.put("owner_eye_position",p.getEyePosition());row.put("owner_bounds",p.getBoundingBox());row.put("owner_look",p.getLookAngle());row.put("owner_velocity",p.getDeltaMovement());
        row.put("projectile",projectile.getUUID());row.put("projectile_type",projectile.getType().toString());row.put("projectile_tick",projectile.tickCount);row.put("projectile_position",projectile.position());row.put("projectile_bounds",projectile.getBoundingBox());row.put("projectile_velocity",projectile.getDeltaMovement());
        if(projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow)row.put("original_arrow_airborne",RangedNativeArrowFlight.airborne(arrow));
        row.put("projectile_silent",projectile.isSilent());row.put("projectile_invisible",projectile.isInvisible());row.put("projectile_no_gravity",projectile.isNoGravity());row.put("projectile_no_physics",projectile.noPhysics);row.put("projectile_in_water",projectile.isInWaterOrBubble());
        var source=projectile.getOwner();row.put("projectile_owner",source==null?"none":source.getUUID().toString());
        if(source!=null){row.put("source_silent",source.isSilent());row.put("source_invisible",source.isInvisible());row.put("source_position",source.position());}
        try{runtimeObservation(p).ifPresent(observation->row.put("actual_existing_ranged_runtime_at_incoming",observation));}
        catch(ReflectiveOperationException unavailable){row.put("existing_runtime_diagnostic_unavailable",unavailable.toString());}
        row.put("stack",StackWalker.getInstance().walk(frames->frames.limit(24).map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList()));
        s.originalProjectileIncoming.add(row);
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
        if(s.jobJourney!=null&&victim==s.player.p){
            // Original incoming attempt, not a confirmed damage fact. Preserve
            // its exact existing defensive bookkeeping and actual facing now,
            // rather than inferring these from a later twenty-tick sample.
            row.put("actual_owner_look",victim.getLookAngle());
            if(damage.getEntity()!=null){row.put("actual_attacker_position_at_incoming",damage.getEntity().position());row.put("actual_attacker_velocity_at_incoming",damage.getEntity().getDeltaMovement());}
            if(damage.getDirectEntity()!=null)row.put("actual_direct_position_at_incoming",damage.getDirectEntity().position());
            try{runtimeObservation(s.player.p).ifPresent(observation->row.put("actual_existing_ranged_runtime_at_incoming",observation));}
            catch(ReflectiveOperationException unavailable){row.put("existing_runtime_diagnostic_unavailable",unavailable.toString());}
        }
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
        }catch(Exception secondary){
            t.addSuppressed(secondary);secondary.printStackTrace();
            // A diagnostic serialization failure must not hide the original
            // failed assertion. This separate FAILED scalar record never
            // substitutes for the mandatory original successful result.
            try{Files.writeString(FMLPaths.GAMEDIR.get().resolve(System.getProperty("huntersgates.sansRangedJourneyStage","startup")+"-reporting-failure.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("status","failed","original_failure",t.toString(),"reporting_failure",secondary.toString(),
                            "source",System.getProperty("huntersgates.sansRangedJourneySource","unknown")))+"\n");}
            catch(Exception fallbackFailure){secondary.addSuppressed(fallbackFailure);fallbackFailure.printStackTrace();}
        }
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
    private static final class Player implements AutoCloseable {
        ServerPlayer p;final EmbeddedChannel channel;final Connection transport;final CommonListenerCookie cookie;boolean joined;int playerTicksAtJoin;
        MonarchControlStatePacket.State controls;
        UUID settingsOpened;boolean legacyMenuObserved;
        net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket lastPositionPacket;
        int ownMotionPackets;
        net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket lastOwnMotionPacket;
        RangedFlightInputPacket.Support lastNeutralSupport;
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
            var old=p;check(!old.isAlive()&&old.connection.player==old,"Original dead body must own the real native listener before respawn");
            old.connection.handleClientCommand(new net.minecraft.network.protocol.game.ServerboundClientCommandPacket(net.minecraft.network.protocol.game.ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            p=old.server.getPlayerList().getPlayer(old.getUUID());
            check(p!=null&&p!=old&&p.connection.player==p&&transport.getPacketListener()==p.connection,
                    "Normal native respawn packet must replace the body and original listener owner together");
            survival();acknowledge();
        }
        void join(){
            var observed=active!=null&&(active.levitationRequested||active.meleeRequested||active.eyeRequested)&&active.player==this?nativeSkillSample(p):null;
            p.server.getPlayerList().placeNewPlayer(transport,p,cookie);
            if(observed!=null)active.nativeJoinSerialization=new NativeSkillSerialization("net.minecraft.server.players.PlayerList.placeNewPlayer",observed,nativeSkillSample(p),active.nextNativeSkillCall());
            joined=true;survival();acknowledge();playerTicksAtJoin=p.tickCount;
            check(transport.isConnected()&&transport.getPacketListener()==p.connection,"Original placed native listener must own this connected transport");
            var connections=p.server.getConnection().getConnections();
            synchronized(connections){check(!connections.contains(transport),"One original server-owned transport registration");connections.add(transport);}
        }
        void acknowledge(){
            channel.runPendingTasks();channel.checkException();Object next;
            while((next=channel.readOutbound())!=null){
                if(next instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket message){var text=message.content().getString();feedback.addLast(text.substring(0,Math.min(512,text.length())));while(feedback.size()>16)feedback.removeFirst();}
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof MonarchControlStatePacket.State s)controls=s;
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof RangedFlightInputPacket.Support support)lastNeutralSupport=support;
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof MonarchSettingsOpenPacket opened)settingsOpened=opened.session();
                if(next instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket payload&&payload.payload() instanceof com.huntersandgates.families.sans.SansMenuNetwork.State)legacyMenuObserved=true;
                if(next instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket move){lastPositionPacket=move;p.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket(move.getId()));}
                if(next instanceof net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket motion&&motion.getId()==p.getId()){ownMotionPackets++;lastOwnMotionPacket=motion;}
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
        int ticks,paidAt,phase,phaseAt,originalIncoming,negativeIncoming,motionPacketsAtPaid,observedContactTicks;long sequence=20000;
        Vec3 paidOrigin,lastVoluntaryPosition;int actualClock=-1,recovery,approachInputs;float negativeHealth;double negativeMana;long legacyChanceBefore;
        com.huntersandgates.progression.FamilyProgress ordinaryBefore;float ordinaryTargetHealth;double ordinaryMana,ordinaryKarmaBefore;int ordinaryPaid;
        final List<Map<String,Object>> nativeSamples=new ArrayList<>();
        final List<Map<String,Object>> paymentSamples=new ArrayList<>();
        MeleeJourney(Scenario s){
            this.s=s;s.custody();var p=s.player.p;
            check(p.onGround()&&!p.isNoGravity()&&!p.noPhysics&&!p.isInvulnerable(),"Original grounded survival body required for actual melee observation");
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge(),"Actual saved automatic defense must be enabled");
            var originalPosition=p.position();var originalVelocity=p.getDeltaMovement();double originalMana=HunterMana.current(p);
            p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());s.player.acknowledge();
            check(s.player.lastPositionPacket!=null&&s.player.lastPositionPacket.getRelativeArguments().isEmpty()
                    &&p.position().equals(originalPosition)&&p.getDeltaMovement().equals(originalVelocity)&&HunterMana.current(p)==originalMana,
                    "An ordinary same-position native synchronization outside paid evasion keeps its original absolute flags/body/velocity/resources");
            s.report.put("melee_ordinary_native_sync_unmodified",true);
            int empty=-1;for(int slot=0;slot<9;slot++)if(p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
            check(empty>=0,"An actual empty native slot is required without deleting owned loot");p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));check(p.getMainHandItem().isEmpty(),"Native melee proof uses a real empty hand without deleting the sword");
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),0,0,p.onGround()));
            enemy=new net.minecraft.world.entity.monster.Husk(EntityType.HUSK,p.serverLevel());enemy.setPos(p.position().add(0,0,4));enemy.setTarget(p);
            check(p.serverLevel().addFreshEntity(enemy),"Actual original vanilla melee opponent joins the native world");enemyStarted=enemy.tickCount;
            s.target=enemy;s.report.put("melee_original_native_samples",nativeSamples);
            startingPosition=p.position();lastVoluntaryPosition=startingPosition;startingHealth=p.getHealth();startingMana=HunterMana.current(p);
            s.report.put("melee_original_payment_observations",paymentSamples);
            watch=NativeCastCommits.observe(p,200,receipt->{try{
                check(paymentSamples.size()<8,"Original native melee payment diagnostics remain bounded");
                paymentSamples.add(Map.of("native_tick",s.server.getTickCount(),"original_entry_bank",startingMana,"actual_bank",HunterMana.current(p),
                        "actual_receipt_paid",receipt.paidAmount(),"current_work_units",RangedCombatRuntime.current(p).orElseThrow().observation().currentWorkUnits(),"actual_position",p.position(),"prior_receipts",receipts.size()));
                check(RangedLegacyRoutes.route(receipt.ability().id()).orElseThrow().destination()==RangedLegacyRoutes.Destination.AUTOMATIC_EVASION,"Only the original learned paid native evasion may fund a melee escape");
                var automatic=RangedCombatRuntime.current(p).orElseThrow().observation().lastAutomaticEvasion();
                check(automatic!=null&&automatic.nativeTick()==s.server.getTickCount()&&automatic.tickPhase().equals("BEFORE_WORLD")&&automatic.threatened(),
                        "The actual original paid melee response must observe current native preparation before world/AI ticking");
                s.report.put("melee_actual_defense_tick_phase",automatic.tickPhase());
                receipts.add(receipt);paidAt=s.server.getTickCount();paidOrigin=p.position();
                check(!p.hurtMarked,"Positive momentum proof starts without an unrelated pending native hurt/knockback synchronization");motionPacketsAtPaid=s.player.ownMotionPackets;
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
                var forecast=RangedCombatRuntime.current(p).orElseThrow().observation();
                var original=forecast.originalThreatForecasts().stream().filter(source->source.source().equals(enemy.getUUID())).findFirst().orElseThrow();
                var travel=original.nativeRootTravel();
                observedContactTicks=travel.size();
                check(forecast.automaticThreatScopeOpen()&&forecast.threatNativeTick()==paidAt&&travel.size()>=4&&travel.size()<=8&&travel.getLast()>0&&travel.getLast()<=8
                        &&travel.stream().allMatch(distance->Double.isFinite(distance)&&distance>=0),"Actual original native zombie preparation must include its bounded authored root-motion curve before payment movement");
                for(int i=1;i<travel.size();i++)check(travel.get(i)>=travel.get(i-1),"Original cumulative root travel cannot erase turning movement");
                s.report.put("melee_root_motion_native_tick",forecast.threatNativeTick());s.report.put("melee_root_motion_original_body",original.source());
                s.report.put("melee_root_motion_per_tick",travel);s.report.put("melee_root_motion_original_observation",true);
                check(actualClock>=0&&actualClock<=4&&enemy.getTarget()==p&&p.position().equals(lastVoluntaryPosition),"Actual running original melee goal/clock and actual last ordinary input position must precede paid correction");
                check(startingMana-HunterMana.current(p)==receipt.paidAmount(),"Actual native melee evasion debit must precede movement");
            }catch(Throwable failure){
                // Keep the original failed native receipt/actor/work evidence
                // even when a production tick invokes this observer outside
                // the journey tick's normal assertion boundary.
                fail(s.server,failure);
                if(failure instanceof Error error)throw error;
                if(failure instanceof RuntimeException error)throw error;
                throw new IllegalStateException("Original native receipt observer failed",failure);
            }}).orElseThrow();s.report.put("melee_original_enemy",enemy.getUUID().toString());
        }
        void automatic(boolean value){
            var p=s.player.p;var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,8,gesture,saved.revision(),RangedManualFields.AUTOMATIC_DODGE.wireId(),value?1:0)));
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge()==value,"Native settings-only lease must save the actual defense toggle");
        }
        void approachOrdinarily(){
            var p=s.player.p;if(!p.onGround()||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return;
            var toward=enemy.position().subtract(p.position()).multiply(1,0,1);
            boolean perceived=com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p);
            Vec3 delta;
            if(!perceived&&toward.lengthSqr()<=2.25*2.25){
                // Native voluntary AI cannot use an unseen target behind its
                // head-facing cone. Walk around into actual view; never turn
                // the opponent or install awareness/AI state on its behalf.
                var outward=toward.scale(-1).normalize();
                var face=Vec3.directionFromRotation(enemy.getXRot(),enemy.getYHeadRot()).multiply(1,0,1).normalize();
                double turn=outward.x*face.z-outward.z*face.x;
                var tangent=new Vec3(-outward.z,0,outward.x).scale(turn<0?-1:1);
                double radius=outward.lengthSqr()>0?Math.sqrt(toward.lengthSqr()):0;
                delta=tangent.add(outward.scale(Math.max(-.5,Math.min(.5,(1.8-radius)*.5)))).normalize().scale(.18);
            }else{
                if(toward.lengthSqr()<=1.6*1.6)return;
                delta=toward.normalize().scale(Math.min(.18,Math.sqrt(toward.lengthSqr())-1.6));
            }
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
                row.put("enemy_y_head",enemy.getYHeadRot());row.put("enemy_perceives_owner",com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.canSee(enemy,p));
                check(enemy.goalSelector.getAvailableGoals().size()<=32,"Original native goal observation stays bounded");
                row.put("goals",enemy.goalSelector.getAvailableGoals().stream().map(g->Map.of("type",g.getGoal().getClass().getName(),"running",g.isRunning(),"clock",g.getGoal() instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal?((com.huntersandgates.mixin.RangedMeleeGoalAccess)g.getGoal()).huntersgates$meleeRemaining():-1)).toList());
                var existing=runtimeObservation(p);existing.ifPresent(observation->row.put("actual_runtime",observation));
                if(receipts.isEmpty()&&existing.isPresent())s.report.put("melee_default_runtime_present_before_payment",true);nativeSamples.add(row);}
            check(p.isAlive()&&!p.isNoGravity()&&!p.noPhysics&&!p.isInvulnerable()&&(phase==3||enemy.isAlive())&&!enemy.isNoAi()&&!enemy.isNoGravity()&&!enemy.noPhysics&&!enemy.isInvulnerable(),"Both original melee bodies retain real native physics/AI/vulnerability");
            check(phase==3&&!enemy.isAlive()||enemy.getTarget()==p,"Original actual native hostile target must remain this owner");
            if(phase==3){ordinaryMastery();return;}
            if(phase==0){
                check(ticks<180,"Actual native melee approach must expose a perceivable original attack before its bounded deadline");
                if(receipts.isEmpty()){approachOrdinarily();return;}if(s.server.getTickCount()-paidAt<Math.max(5,observedContactTicks))return;
                check(receipts.size()==1&&recovery>0&&actualClock>=0&&actualClock<=4&&p.getHealth()==startingHealth&&enemy.tickCount-enemyStarted>=observedContactTicks,"One real paid defense must escape the complete observed native contact window without suppressing native opponent ticks");
                check(!RangedCombatRuntime.current(p).orElseThrow().observation().automaticThreatScopeOpen(),"Original automatic observation scope must retire with its one native cast");
                s.report.put("melee_full_observed_contact_ticks",observedContactTicks);s.report.put("melee_original_observation_scope_retired",true);
                var movement=RangedCombatRuntime.current(p).orElseThrow().observation().lastMovement();
                check(movement!=null&&movement.moved()&&movement.result().equals("CURRENT")&&movement.originalThreatSources().contains(enemy.getUUID())
                        &&p.position().distanceToSqr(paidOrigin)>.25,"Actual original melee source must appear in the genuinely moved paid native escape");
                var packet=s.player.lastPositionPacket;var expected=movement.positionAfter().subtract(movement.origin());
                check(movement.kind().equals("STEP")&&packet!=null&&packet.getRelativeArguments().equals(EnumSet.of(RelativeMovement.X,RelativeMovement.Y,RelativeMovement.Z))
                        &&new Vec3(packet.getX(),packet.getY(),packet.getZ()).distanceToSqr(expected)<1e-12,
                        "Actual native paid step packet must contain its real displacement and all XYZ relative flags; a zero-offset or absolute correction would strand/reset the client");
                check(s.player.ownMotionPackets==motionPacketsAtPaid,"Paid native step must not inject an owner velocity packet that overwrites the client's native momentum");
                s.report.put("melee_paid_step_no_owner_velocity_packet",true);
                s.report.put("melee_native_relative_step_packet",Map.of("teleport_id",packet.getId(),"relative_axes",packet.getRelativeArguments().stream().map(Enum::name).sorted().toList(),
                        "wire_delta",new Vec3(packet.getX(),packet.getY(),packet.getZ()),"actual_delta",expected,"original_native_acknowledged",true));
                var afterStep=p.position();var afterVelocity=p.getDeltaMovement();double afterMana=HunterMana.current(p);
                p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot(),EnumSet.of(RelativeMovement.X,RelativeMovement.Y,RelativeMovement.Z));s.player.acknowledge();
                var ordinary=s.player.lastPositionPacket;
                check(ordinary!=null&&ordinary.getId()!=packet.getId()&&ordinary.getX()==0&&ordinary.getY()==0&&ordinary.getZ()==0
                        &&p.position().equals(afterStep)&&p.getDeltaMovement().equals(afterVelocity)&&HunterMana.current(p)==afterMana&&receipts.size()==1,
                        "A following ordinary relative synchronization must not replay the private paid offset or change body/velocity/resources");
                s.report.put("melee_paid_sync_scope_retired",true);
                s.report.put("melee_paid_native_mana",receipts.getFirst().paidAmount());s.report.put("melee_paid_native_debit",startingMana-HunterMana.current(p));s.report.put("melee_actual_displacement",p.position().distanceTo(paidOrigin));
                s.report.put("melee_original_attack_clock",actualClock);s.report.put("melee_original_recovery",recovery);s.report.put("melee_actual_paid_movement",movement);
                s.report.put("melee_actual_native_enemy_ticks",enemy.tickCount-enemyStarted);s.report.put("melee_positive_no_native_health_loss",true);
                watch.close();automatic(false);phase=1;phaseAt=ticks;return;
            }
            if(phase==1){
                check(ticks-phaseAt<100,"Original native recovery must expire normally before disabled-defense control");
                if(AbilityCooldowns.remainingTicks(p,"huntersgates",receipts.getFirst().ability().id())>0)return;
                check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Original paid escape source must retire before native melee negative control");
                legacyChanceBefore=RangedLegacyChanceDodge.observedNativeRetirements(p);
                check(!RangedLegacyChanceDodge.retireNative(p)&&RangedLegacyChanceDodge.observedNativeRetirements(p)==legacyChanceBefore,
                        "A caller outside the original native SenseEffect procedure cannot manufacture a retirement observation");
                negativeHealth=p.getHealth();negativeMana=HunterMana.current(p);negativeIncoming=originalIncoming;phaseAt=ticks;phase=2;return;
            }
            check(ticks-phaseAt<180,"Same real active native melee opponent must be able to damage undefended original owner");
            if(p.getHealth()>=negativeHealth){approachOrdinarily();return;}
            check(originalIncoming>negativeIncoming&&!RangedPreferencesStore.read(p).preferences().orElseThrow().automaticDodge()&&HunterMana.current(p)==negativeMana&&receipts.size()==1,
                    "Disabled defense takes actual original opponent damage without a new debit/source/immunity");
            s.report.put("melee_disabled_actual_health_lost",negativeHealth-p.getHealth());s.report.put("melee_disabled_original_incoming_events",originalIncoming-negativeIncoming);
            long retired=RangedLegacyChanceDodge.observedNativeRetirements(p)-legacyChanceBefore;
            check(retired>0,"The actual original native incoming hit must retire unpaid chance cancellation/teleport before applying genuine damage");
            s.report.put("legacy_native_chance_dodge_retired",true);s.report.put("legacy_native_chance_dodge_actual_calls",retired);s.report.put("legacy_native_chance_dodge_caller_entry_rejected",true);
            automatic(true);s.report.put("melee_original_automatic_preference_restored",true);s.report.put("melee_disabled_no_payment_or_free_defense",true);s.report.put("melee_original_ai_physics_and_damage_preserved",true);
            noOutcomeObserver();ordinaryBefore=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow().families().get("sans");ordinaryTargetHealth=enemy.getHealth();
            var karma=RangedCombatRuntime.current(p).orElseThrow();ordinaryKarmaBefore=karma.paidKarmaOn(enemy);
            check(ordinaryKarmaBefore==0,"Paid evasion and native incoming damage must not fabricate useful outgoing Karma evidence");
            double hostile=karma.karmaOn(enemy);
            check(hostile>0&&hostile<=Math.min(2,(negativeHealth-p.getHealth())*.1)+1e-6,
                    "The real original disabled-defense native hit must instead produce bounded hostile-action Karma on its original attacker, without paid outgoing evidence");
            check(RangedHostileDamageObservation.begin(p,p.damageSources().mobAttack(enemy))==null,
                    "A caller outside original native LivingEntity.hurt cannot open a hostile-action evidence scope");
            s.report.put("hostile_karma_actual_native_hit",true);s.report.put("hostile_karma_after",hostile);
            s.report.put("hostile_karma_paid_outgoing_after",ordinaryKarmaBefore);s.report.put("hostile_karma_fabricated_entry_rejected",true);
            check(ordinaryBefore!=null&&!enemy.getPersistentData().getBoolean("huntersgates_mastery_farm"),"Controlled ordinary mastery regression must use the actual existing native portfolio and a non-trial target");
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
            var now=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow().families().get("sans");
            if(enemy.getHealth()<ordinaryTargetHealth&&now.lastOutcomeTick()>ordinaryBefore.lastOutcomeTick()&&!now.evidence().equals(ordinaryBefore.evidence())){
                check(ordinaryPaid>0,"Ordinary useful mastery must follow actual native payment");
                double marked=RangedCombatRuntime.current(p).orElseThrow().paidKarmaOn(enemy);
                check(marked>ordinaryKarmaBefore&&marked<=Math.min(2,(ordinaryTargetHealth-enemy.getHealth())*.1)+1e-6,
                        "The same ordinary confirmed paid HP loss must create bounded Karma on its exact original enemy without any optional outcome observer");
                s.report.put("ordinary_karma_before",ordinaryKarmaBefore);s.report.put("ordinary_karma_after",marked);s.report.put("ordinary_karma_original_confirmed_damage_only",true);
                s.report.put("ordinary_mastery_no_optional_observer",true);s.report.put("ordinary_mastery_actual_health_lost",ordinaryTargetHealth-enemy.getHealth());s.report.put("ordinary_mastery_paid_native_mana",ordinaryPaid);
                s.report.put("ordinary_mastery_before_tick",ordinaryBefore.lastOutcomeTick());s.report.put("ordinary_mastery_after_tick",now.lastOutcomeTick());
                s.report.put("ordinary_mastery_original_evidence_changed",true);watch.close();enemy.discard();s.finish();return;
            }
            if(ordinaryPaid>0||ticks%10!=0)return;
            var aim=enemy.getEyePosition().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            var ability=PowerCatalog.get().abilities().get("bone_barrage");check(HunterSkills.hasLearned(p,ability.name()),"Ordinary source must already be natively learned");ordinaryMana=HunterMana.current(p);HunterAbilityRegistry.cast(p,ability.name());
        }
    }
    private static final class JobJourney {
        final Scenario s;final List<Map<String,Object>> trace=new ArrayList<>();
        int ticks,entryAt,trialAt,claimAt,sequence;boolean entered,questComplete,ordinaryControlsStarted;
        final Set<UUID> nativeEnemies=new HashSet<>();int paidHits;double paidDamage;
        final Set<String> chambers=new LinkedHashSet<>();final Map<String,List<UUID>> chamberEnemies=new LinkedHashMap<>();
        FamilyDamageObservations.Subscription damage;RangedPlayerSessions.Ready watched;
        NativeCastCommits.Subscription manaWatch;int manaWatchAt;
        final List<Map<String,Object>> nativeManaReceipts=new ArrayList<>(),observedGasterDebits=new ArrayList<>();
        final Set<UUID> nativeManaEvents=new HashSet<>(),gasterDebitEvents=new HashSet<>();
        final IdentityHashMap<RangedGasterController,Integer> gasterDebitCursors=new IdentityHashMap<>();
        final List<Map<String,Object>> idleGasterDismissals=new ArrayList<>();
        final List<Map<String,Object>> settledEvasionInputs=new ArrayList<>();int settledEvasionInputsOmitted;
        boolean claimCustodyRetired;RangedPlayerSessions.Ready claimCustodyBefore;
        RangedManifestController manifest;int manifestTick;UUID manifestRoot;
        BlockPos breaking,openedGateColumn;int breakingAt;boolean breakStopped;
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> openedGateWorld;
        final Deque<Vec3> walkingRoute=new ArrayDeque<>();UUID walkingTarget;BlockPos walkingGate;int walkingPlannedAt;boolean walkingForward;
        Vec3 ordinaryEntry,corridorForward;
        BlockPos firstOpening;int openedAt,lastOpeningPressure;boolean leftOpening;
        boolean guardCover;
        final List<Map<String,Object>> blockInputs=new ArrayList<>();
        JobJourney(Scenario s){
            s.report.put("native_job_input_phase","ORIGINAL_SERVER_PRE_TICK");
            this.s=s;ordinaryControlsStarted=!s.stage.equals("adopted");s.report.put("native_job_observations",trace);s.report.put("native_job_original_block_inputs",blockInputs);
            s.report.put("native_job_actual_root_mana_receipts",nativeManaReceipts);s.report.put("native_job_observed_continuing_gaster_debits",observedGasterDebits);
            s.report.put("native_job_mana_observation_scope","Original opaque paid root receipts plus observed original persistent-source debit history only. No future cash, inferred regeneration, extra world query, cast or resource edit. Continuing-source history is observed-only, not complete for sources ending between samples.");int empty=-1;
            s.report.put("native_job_original_idle_gaster_dismissals",idleGasterDismissals);
            s.report.put("native_job_original_paid_evasion_input_settling",settledEvasionInputs);
            for(int slot=0;slot<9;slot++)if(s.player.p.getInventory().getItem(slot).isEmpty()){empty=slot;break;}
            check(empty>=0,"Original native inventory must offer an actually empty hand for weaponless qualification");
            s.player.p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));
            check(s.player.p.getMainHandItem().isEmpty(),"Normal native hotbar input must select the real empty hand without changing owned items");s.report.put("native_job_weaponless",true);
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
            if(ready!=watched){if(damage!=null)damage.close();damage=null;if(manaWatch!=null)manaWatch.close();manaWatch=null;watched=ready;}
            if(ready!=null&&(manaWatch==null||ticks-manaWatchAt>=180)){
                if(manaWatch!=null)manaWatch.close();manaWatchAt=ticks;
                manaWatch=NativeCastCommits.observe(p,200,()->watched!=null&&watched.current(p),receipt->{
                    check(receipt.actorId().equals(p.getUUID())&&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipt.borrowed()&&receipt.paidAmount()>0,
                            "Mana evidence must come from this original body's actual nonborrowed native player-mana payment");
                    check(nativeManaReceipts.size()<4096&&nativeManaEvents.add(receipt.eventId()),"Bounded unique original native cast receipts required");
                    nativeManaReceipts.add(Map.of("event",receipt.eventId(),"actor",receipt.actorId(),"original_session",receipt.castSession(),"original_world",receipt.world().location().toString(),
                            "native_world_time",receipt.tick(),"observed_native_server_tick",s.server.getTickCount(),"source_ability",receipt.abilityId(),"actual_paid_mana",receipt.paidAmount()));
                }).orElseThrow();
            }
            if(s.stage.equals("adopted")&&ready!=null&&damage==null)damage=FamilyDamageObservations.open(p,()->watched!=null&&watched.current(p),
                    target->target instanceof net.minecraft.world.entity.Mob&&nativeEnemies.contains(target.getUUID()),fact->{paidHits++;paidDamage+=fact.actualHealthAndAbsorptionLost();}).orElseThrow();
            if(ticks%20==0&&trace.size()<256){var row=new LinkedHashMap<String,Object>();row.put("tick",s.server.getTickCount());row.put("world",p.level().dimension().location().toString());row.put("player_ticks",p.tickCount);
                row.put("position",p.position());row.put("hp",p.getHealth());row.put("mp",HunterMana.current(p));row.put("points",net.solocraft.util.JobChangeQuestManager.advancementPoints(p));row.put("required",net.solocraft.util.JobChangeQuestManager.requiredPoints(p));
                row.put("maximum_hp",p.getMaxHealth());row.put("native_vitality",state(p).Vitality);row.put("native_agility",state(p).Speed);row.put("native_perception",state(p).perception);row.put("native_durability",state(p).Durability);
                row.put("selection",net.solocraft.util.JobChangeQuestManager.isSelectionPending(p));row.put("paid_hits",paidHits);row.put("paid_damage",paidDamage);row.put("trial",RangedJobTrial.observe(p).orElse(null));
                row.put("retired_native_unpaid_chance_dodge_calls",RangedLegacyChanceDodge.observedNativeRetirements(p));
                com.huntersandgates.progression.PowerProgression.get(p).map(portfolio->portfolio.families().get("sans")).ifPresent(progress->{
                    row.put("actual_earned_mastery",progress.earned().name());row.put("actual_completed_mastery_challenges",progress.completed());
                    row.put("actual_pending_mastery_challenges",progress.evidence().keySet());row.put("actual_mastery_last_outcome",progress.lastOutcomeTick());
                });
                row.put("on_ground",p.onGround());row.put("no_gravity",p.isNoGravity());row.put("invulnerable",p.isInvulnerable());row.put("no_physics",p.noPhysics);row.put("mining",breaking==null?"":breaking.toShortString());
                row.put("native_feedback",List.copyOf(s.player.feedback));row.put("native_sprinting",p.isSprinting());
                row.put("native_ready_current",ready!=null&&ready.current(p));row.put("native_listener_owns_body",p.connection.player==p);
                // Retain only the latest actual bounded perception/movement
                // snapshot, with its own native threat/sample ticks intact.
                // No forecast is relabelled as current or used as input.
                if(ready!=null)RangedCombatRuntime.current(p).ifPresent(runtime->{
                    var actual=runtime.observation();row.put("actual_last_automatic_evasion",actual.lastAutomaticEvasion());
                    RangedNativeRecovery.snapshot(p).ifPresent(resource->{
                        var net=resource.observedManaChangeLastSecond();var observed=new LinkedHashMap<String,Object>();
                        observed.put("native_bank",resource.nativeMana());observed.put("native_maximum",resource.nativeMaximum());observed.put("complete_original_recovery_window",resource.completeRecoveryWindow());
                        observed.put("actual_base_recovered_last_second",resource.baseRecoveredLastSecond());observed.put("actual_stage_recovered_last_second",resource.stageRecoveredLastSecond());
                        observed.put("net_bank_change_observed",net.isPresent());if(net.isPresent())observed.put("actual_net_bank_change_last_second",net.getAsDouble());
                        row.put("original_native_mana_observation",observed);
                    });
                    row.put("actual_native_root_receipts_seen",nativeManaReceipts.size());row.put("actual_continuing_debits_observed",observedGasterDebits.size());
                    s.report.put("native_job_last_ranged_observation",Map.of("runtime",actual,"actual_body",p.getBoundingBox(),"actual_velocity",p.getDeltaMovement(),"actual_xxa",p.xxa,"actual_zza",p.zza));
                });
                row.put("native_targets",p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(96),m->nativeEnemies.contains(m.getUUID())).stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(8)
                        .map(m->Map.of("id",m.getUUID().toString(),"type",m.getType().toString(),"hp",m.getHealth(),"position",m.position(),"no_ai",m.isNoAi(),"invulnerable",m.isInvulnerable(),"native_los",p.hasLineOfSight(m),"target_owner",m.getTarget()==p,"native_ticks",m.tickCount,"entity_ticking_chunk",p.serverLevel().isPositionEntityTicking(m.blockPosition()))).toList());trace.add(row);}
            if(s.stage.equals("adopted")){nativeQuest(p,ready);return;}
            check(s.stage.equals("reopened"),"Only original adopted/reopened native job phases");
            if(!questComplete){
                check(net.solocraft.util.JobChangeQuestManager.isSelectionPending(p)&&net.solocraft.util.JobChangeQuestManager.advancementPoints(p)>=net.solocraft.util.JobChangeQuestManager.requiredPoints(p)
                        &&state(p).JOB==0&&!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p),"Original earned native prerequisites must persist, without a new chamber certificate or premature job");
                questComplete=true;s.report.put("native_job_original_eligibility_reopened",true);
            }
            if(ready==null||!baselineLearned(p))return;
            if(trialAt==0){
                check(p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)&&p.onGround()&&!p.isNoGravity(),"Ordinary supported native body required before replacement trial");
                var result=RangedJobTrial.enter(p);s.report.put("native_job_trial_entry",result);check(RangedJobTrial.observe(p).isPresent(),"Actual original eligible owner must reserve replacement trial");trialAt=ticks;return;
            }
            var trial=RangedJobTrial.observe(p).orElse(null);
            if(trial!=null){
                if(!trial.step().equals("COMBAT"))return;
                if(chambers.add(trial.chamber())){
                    String guidance=RangedJobTrial.status(p);
                    check(guidance.startsWith("Chamber "+(trial.completed()+1)+"/6 (")&&guidance.contains("). "),
                            "Live player guidance must identify the actual next chamber");
                    s.report.put("native_job_guidance_"+trial.chamber(),guidance);
                }
                chamberEnemies.putIfAbsent(trial.chamber(),trial.originalEnemies());
                var enemies=trial.originalEnemies().stream().map(p.serverLevel()::getEntity).filter(e->e instanceof net.minecraft.world.entity.Mob m&&m.isAlive()).map(e->(net.minecraft.world.entity.Mob)e).toList();
                check(!p.isNoGravity()&&!p.isInvulnerable()&&enemies.stream().allMatch(e->!e.isNoAi()&&!e.isNoGravity()&&!e.noPhysics&&!e.isInvulnerable()),"Original authored chamber and player bodies retain normal native AI/gravity/collision/damage");
                if(enemies.isEmpty())return;var target=enemies.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow();move(p,target,false);
                if((trial.chamber().equals("GRAVITY")||trial.chamber().equals("COMBINED"))&&!trial.gravity()){cast(p,"sans_soul_grip");return;}
                if((trial.chamber().equals("EVASION")||trial.chamber().equals("COMBINED"))&&!trial.evasion())return;
                if((trial.chamber().equals("GASTER")||trial.chamber().equals("COMBINED"))&&!trial.gaster()){cast(p,"gaster_blaster");return;}
                cast(p,"bone_barrage");if(trial.chamber().equals("GUARDIAN"))cast(p,"gaster_blaster");return;
            }
            check(p.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD),"Original native claim requires the Overworld");
            if(claimAt==0)check(RangedJobTrial.certified(p),"All six actual chambers and durable return must precede original native claim");
            else{
                check(RangedJobTrial.completedAfterClaim(p)&&!RangedJobTrial.certified(p)
                        &&!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p),
                        "The durable six-chamber record must survive selection without allowing a second claim");
                s.report.put("native_job_durable_after_claim_no_replay",true);
            }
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
                net.solocraft.util.JobChangeQuestManager.selectVessel(p,net.solocraft.api.vessel.Vessel.Kind.MONARCH.legacyType(),com.huntersandgates.families.sans.JudgmentNativeAccess.SOUL_WARDEN.toString());claimAt=ticks;return;
            }
            check(net.solocraft.api.vessel.VesselRegistry.of(p).orElse(null)==com.huntersandgates.families.sans.JudgmentNativeAccess.definition()
                    &&state(p).JOB>0&&net.solocraft.util.JobChangeQuestManager.isFinished(p),"Original native selection, assignment and quest finish must issue the real stable job");
            check(!com.huntersandgates.families.sans.SansQualification.trueAuthority(p),"Job Change cannot issue Last Judgment Authority");
            var domain=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot);
            check(domain!=null&&!RangedLearningEligibility.available(p,domain)&&!RangedLearningEligibility.automaticLearningAllowed(p,domain),
                    "The actual Soul Warden selection alone cannot unlock Judgment Hall");
            var ultimate=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT.canonicalRoot);
            check(ultimate!=null&&!RangedLearningEligibility.available(p,ultimate)&&!RangedLearningEligibility.automaticLearningAllowed(p,ultimate),
                    "Gate of Judgment requires the actual Last Judge, even after real native Job Change");
            check(RangedSovereignResistance.active(p),"Actual native Soul Warden completion must activate basic resistance");
            check(RangedJobTrial.status(p).startsWith("Monarch of Judgment (Soul Warden)."),"Display the earned title and preserve the native selection name");
            s.report.put("native_job_basic_resistance_after_claim",true);
            check(chambers.equals(Set.of("GASTER","BONES","GRAVITY","EVASION","COMBINED","GUARDIAN")),"Every actual original replacement chamber must be observed, not inferred from a copied certificate");
            s.report.put("native_job_six_real_chambers",true);s.report.put("native_job_original_selection_and_finish",true);s.report.put("native_job_no_authority_grant",true);
            s.report.put("native_job_actual_chambers",chambers);s.report.put("native_job_original_chamber_enemies",chamberEnemies);
            s.report.put("native_job_actual_identity",state(p).vesselIdentity);s.report.put("native_job_actual_job",state(p).JOB);
            if(postClaimManifest(p))finish();
        }
        void tapManifest(ServerPlayer p){
            long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(s.player.controls.session(),gesture,11,MonarchInputArbiter.Kind.TAP.ordinal(),gesture)));
        }
        void verifyFormHud(ServerPlayer p,String phase,boolean powered){
            var scene=RangedCombatRuntime.manifestScene(p).orElse(null);
            var earned=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans"));
            var hud=RangedCombatRuntime.current(p).orElseThrow().hud().orElseThrow();
            int tier=scene==null?0:scene.intensity();
            check(powered?scene!=null&&scene.source().equals(manifest.getUUID())&&tier>=1&&tier<=3:scene==null,
                    "Only the same paid native Manifestation may publish its tier");
            check(hud.blasterLimit()==Math.min(48,earned.blasterPoints*(6+tier)/6)
                    &&hud.boneLimit()==earned.bonePoints*(6+tier)/6,
                    "Original HUD must expose the current earned limits with a single paid tier");
            s.report.put("manifest_hud_"+phase,Map.of("native_tick",p.server.getTickCount(),"earned",earned.name(),
                    "tier",tier,"blaster_limit",hud.blasterLimit(),"bone_limit",hud.boneLimit()));
        }
        boolean postClaimManifest(ServerPlayer p){
            String root=RangedLegacyRoutes.Destination.MANIFESTATION.canonicalRoot;
            var ability=PowerCatalog.get().abilities().get(root);
            if(!HunterSkills.hasLearned(p,ability.name())||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return false;
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().authority()==RangedPreferences.Authority.MANIFESTATION,
                    "Original native Job player's saved default Authority must select Manifestation");
            int now=s.server.getTickCount();
            if(manifest==null){
                check(FamilyConstructs.count(p)==0&&AbilityCooldowns.remainingTicks(p,"huntersgates",root)==0,"Clean original post-claim player required");
                double before=HunterMana.current(p);int receipts=nativeManaReceipts.size();
                tapManifest(p);
                var sources=p.serverLevel().getEntitiesOfClass(RangedManifestController.class,p.getBoundingBox().inflate(2),m->m.ownedBy(p)&&m.fundedActive()&&m.leaseValid());
                check(sources.size()==1&&FamilyConstructs.count(p)==1&&nativeManaReceipts.size()==receipts+1,"One real Manifestation source and one original debit required");
                var receipt=nativeManaReceipts.getLast();double paid=((Number)receipt.get("actual_paid_mana")).doubleValue();
                s.report.put("native_paid_manifest_pose",paidPose(p,root,(UUID)receipt.get("event"),"CONVERGE"));
                check(root.equals(receipt.get("source_ability"))&&paid>0&&before-HunterMana.current(p)==paid&&AbilityCooldowns.remainingTicks(p,"huntersgates",root)>0,
                        "Original native Manifestation learning, root price and cooldown must remain in force");
                manifestRoot=(UUID)receipt.get("event");manifest=sources.getFirst();manifestTick=now;
                verifyFormHud(p,"activation",true);
                s.report.put("manifest_root",Map.of("event",manifestRoot,"source",manifest.getUUID(),"tick",now,"before",before,"after",HunterMana.current(p),"paid",paid));
                return false;
            }
            check(!manifest.isRemoved()&&manifest.ownedBy(p)&&manifest.fundedActive()&&manifest.leaseValid()&&p.serverLevel().getEntity(manifest.getUUID())==manifest,
                    "Original Manifestation source must survive until its first real upkeep");
            var debits=manifest.continuingDebits();if(debits.isEmpty()){check(now-manifestTick<=20,"Initial service may not extend past its paid interval");return false;}
            var debit=debits.getFirst();
            check(debits.size()==1&&!manifestRoot.equals(debit.event())&&debit.nativeTick()==manifestTick+20&&debit.supports(manifest,now)
                    &&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana(),"Same paid Manifestation needs its own positive original upkeep receipt");
            verifyFormHud(p,"upkeep",true);
            double bank=HunterMana.current(p);int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",root);
            tapManifest(p);
            check(manifest.isRemoved()&&FamilyConstructs.count(p)==0&&HunterMana.current(p)==bank
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",root)==cooldown&&RangedSovereignResistance.active(p),
                    "Ending the paid form retains only basic resistance, original bank and cooldown");
            s.report.put("manifest_upkeep",Map.of("event",debit.event(),"source",manifest.getUUID(),"tick",debit.nativeTick(),"before",debit.beforeMana(),"after",debit.afterMana(),"paid",debit.paidMana()));
            verifyFormHud(p,"dismissal",false);
            s.report.put("manifest_dismissed_without_refund",true);return true;
        }
        boolean baselineLearned(ServerPlayer p){return List.of("gaster_blaster","bone_barrage","shortcut","sans_soul_grip","sans_emergency_shortcut").stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name()));}
        void nativeQuest(ServerPlayer p,RangedPlayerSessions.Ready ready)throws Exception{
            if(!entered){
                if(ready==null||!baselineLearned(p))return;
                var choices=RangedPreferencesStore.read(p).preferences().orElseThrow();
                if(choices.gaster().persistence()!=RangedPreferences.Persistence.FOLLOW){
                    if(s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
                    double mana=HunterMana.current(p);long gesture=++sequence;
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),gesture,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,2,gesture,choices.revision(),RangedManualFields.PERSISTENCE.wireId(),RangedPreferences.Persistence.FOLLOW.ordinal())));
                    var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();
                    check(saved.gaster().persistence()==RangedPreferences.Persistence.FOLLOW&&saved.revision()==choices.revision()+1&&HunterMana.current(p)==mana,
                            "Ordinary native Follow selection changes only its saved choice before original Job admission");
                    s.report.put("native_job_follow_selected_by_original_wheel",Map.of("native_tick",s.server.getTickCount(),"actual_revision",saved.revision(),"actual_native_mana",mana));
                    return;
                }
                if(choices.spending()!=RangedPreferences.Spending.AGGRESSIVE){
                    if(s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
                    double mana=HunterMana.current(p),level=state(p).Level,job=state(p).JOB,points=state(p).SkillPoints;
                    String learned=state(p).Plist;long gesture=++sequence;
                    // A normal deliberate user budget selection for this
                    // finite native encounter, not higher stats/free output.
                    // Other original default-control journeys remain intact.
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),gesture,8,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,8,gesture,choices.revision(),RangedManualFields.SPENDING.wireId(),RangedPreferences.Spending.AGGRESSIVE.ordinal())));
                    var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();
                    check(saved.equals(RangedManualFields.SPENDING.apply(choices,RangedPreferences.Spending.AGGRESSIVE.ordinal()).nextRevision())
                            &&HunterMana.current(p)==mana&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points&&state(p).Plist.equals(learned),
                            "Original native budget wheel changes only the explicit saved spending choice/revision, without MP, learned skill or progression grants");
                    s.report.put("native_job_aggressive_selected_by_original_wheel",Map.of("native_tick",s.server.getTickCount(),"actual_revision",saved.revision(),
                            "actual_native_mana",mana,"original_spending",choices.spending().name(),"selected_spending",saved.spending().name(),"input_button",8,
                            "native_output_prices_and_reserve_unchanged",true,"scope","Explicit original player budget choice for this quest; not default Auto qualification"));
                    return;
                }
                check(state(p).JOB==0&&!RangedJobTrial.certified(p),"Normal learning is not earned Job Change");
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
                if(ready==null||!p.onGround())return;
                check(!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p)&&!RangedJobTrial.certified(p)&&state(p).JOB==0,"Earned native quest points still cannot bypass six replacement chambers");
                s.report.put("native_job_original_quest_points",net.solocraft.util.JobChangeQuestManager.advancementPoints(p));s.report.put("native_job_original_required_points",net.solocraft.util.JobChangeQuestManager.requiredPoints(p));
                s.report.put("native_job_actual_paid_hits",paidHits);s.report.put("native_job_actual_paid_damage",paidDamage);s.report.put("native_job_original_quest_defeated",true);s.report.put("native_job_original_return_portal",true);s.report.put("native_job_no_premature_claim",true);finish();return;
            }
            if(ready==null)return;
            conserveIdleGasterOrdinarily(p);
            chooseEarnedAdaptiveBones(p);
            var mobs=p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(96),m->m.isAlive()
                    &&net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,m)&&!(m instanceof net.solocraft.entity.Portal12Entity)
                    &&!(m instanceof net.solocraft.entity.PortalJobChangeEntity)&&!(m instanceof net.solocraft.entity.IgrisDeadBodyEntity));
            check(mobs.size()<=64,"Original native quest observation remains bounded");mobs.forEach(m->nativeEnemies.add(m.getUUID()));
            if(mobs.isEmpty()){check(ticks-entryAt<800,"Original native quest must produce its real original enemies");return;}
            if(!ordinaryControlsStarted){
                check(ticks-entryAt<200,"Original native dungeon entry must supply its actual supported clear actor before normal controls");
                if(p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext()||!PowerCombat.hasLoadedBlockSupport(p.serverLevel(),p))return;
                ordinaryControlsStarted=true;ordinaryEntry=p.position();s.report.put("native_job_original_entry_body_ready_tick",s.server.getTickCount());
            }
            var visibleBoss=mobs.stream().filter(p::hasLineOfSight).filter(m->p.distanceToSqr(m)<=18*18&&net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString().equals("sololeveling:blood_red_com_igris"))
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            var target=mobs.stream().filter(p::hasLineOfSight).min(Comparator.comparingDouble(p::distanceToSqr))
                    .orElseGet(()->mobs.stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElseThrow());
            // Only current nearby original attempt bodies, actual targeting
            // and native sight. No unseen boss location or future attack.
            closeMiningThreat=mobs.stream().filter(m->m.getTarget()==p&&p.distanceToSqr(m)<=16&&p.hasLineOfSight(m))
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if(breaking!=null&&p.serverLevel().hasChunkAt(breaking)&&nativeMiningObstacle(p.serverLevel().getBlockState(breaking))&&closeCombatBeforeMining(p)){
                var previousBar=breaking;stopMining(p,"actual_visible_close_combat_priority");
                var actual=Map.of("native_tick",s.server.getTickCount(),"actual_original_attacker",closeMiningThreat.getUUID(),
                        "actual_distance_squared",p.distanceToSqr(closeMiningThreat),"actual_origin",p.position(),
                        "actual_candidate_bar",previousBar.toShortString(),"native_mining_aborted_or_deferred",true);
                s.report.putIfAbsent("native_job_first_close_combat_mining_priority",actual);
                s.report.put("native_job_last_close_combat_mining_priority",actual);
            }
            // Fight the visible front rank from the first real opening.
            // Previous runs abandoned it while fresh guards were still
            // pouring through. Do not read any hidden body or future route.
            boolean atOpening=!leftOpening&&visibleBoss==null&&firstOpening!=null&&firstOpening.equals(openedGateColumn)
                    &&p.level().dimension().equals(openedGateWorld)&&p.position().subtract(firstOpening.getCenter()).dot(corridorForward)<12;
            if(atOpening){
                // An elapsed timer alone sent the actor straight into a live
                // volley. Wait for a gap in the visible front rank, then
                // commit once. The original overall quest deadline still runs.
                boolean pressure=p.hasLineOfSight(target)&&p.distanceToSqr(target)<=12*12;
                if(pressure)lastOpeningPressure=ticks;
                int quiet=ticks-Math.max(openedAt,lastOpeningPressure);
                if(quiet>=30||HunterMana.current(p)<=4500||ticks-openedAt>=1400){
                    leftOpening=true;atOpening=false;
                    s.report.put("native_job_leave_opening",Map.of("native_tick",s.server.getTickCount(),
                            "quiet_ticks",quiet,"elapsed",ticks-openedAt,"visible_pressure",pressure,
                            "hp",p.getHealth(),"mana",HunterMana.current(p),"position",p.position()));
                }
            }
            // Walk into sight first. A brief occlusion behind a bar should
            // not cause a long blink into an unobserved crowd. Retreat and
            // fire normally whenever the front rank becomes visible.
            guardCover=atOpening&&p.hasLineOfSight(target)&&p.distanceToSqr(target)<=16*16;
            if(guardCover)s.report.put("native_job_last_opening_defense",Map.of("native_tick",s.server.getTickCount(),
                    "observed_opening",firstOpening.toShortString(),"position",p.position(),"mana",HunterMana.current(p),
                    "hp",p.getHealth(),"elapsed",ticks-openedAt,"paid_damage",paidDamage));
            if(precisionPassageInput(p,mobs,visibleBoss==null&&!atOpening))return;
            // A one-tick occlusion isn't a safe passage. Keep the real
            // cover position until sight returns or the gap is confirmed.
            if(atOpening&&!p.hasLineOfSight(target)&&settlingPaidEvasion(p)==null)return;
            move(p,target,false,visibleBoss==null&&!atOpening);
            if(breaking!=null){
                // Ordinary scripted player choice: keep the real mining
                // interaction while requesting legal paid defensive gravity.
                // Do not request another manual walking/Shortcut escape here;
                // automatic native paid defense and all damage keep running.
                defend(p,target,visibleBoss==null,false);return;
            }
            defend(p,target,visibleBoss==null&&!guardCover);
            // A real defensive Shortcut changes the camera deliberately.
            // Restore ordinary aiming before requesting offensive controls.
            // Keep the actual body selected by the native focus key while it
            // remains legal and visible. Repeatedly clearing it for another
            // nearby body strands attacks behind a stale manual focus and
            // wastes the original paid group's useful contact windows.
            if(visibleBoss==null&&!p.hasLineOfSight(target))return;
            var retainedFocus=RangedCombatRuntime.current(p).orElseThrow().focus().map(p.serverLevel()::getEntity)
                    .filter(body->body instanceof net.minecraft.world.entity.Mob&&mobs.contains(body)&&body.isAlive()&&p.hasLineOfSight(body)&&p.distanceToSqr(body)<=18*18)
                    .map(body->(net.minecraft.world.entity.Mob)body).orElse(null);
            var ranged=retainedFocus!=null&&(p.distanceToSqr(retainedFocus)<16||p.distanceToSqr(target)>=16)?retainedFocus
                    :p.distanceToSqr(target)<16?target:visibleBoss!=null?visibleBoss:mobs.stream().filter(p::hasLineOfSight).filter(m->p.distanceToSqr(m)<=18*18
                    &&(m.getMainHandItem().getItem() instanceof BowItem||m.getMainHandItem().getItem() instanceof CrossbowItem))
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(target);
            // Ordinary input priority, using only these already observed
            // live attempt bodies. Finish one visibly wounded close guard
            // before returning to automatic crowd pressure. Never use an
            // unseen boss/body, predicted damage or injected focus UUID.
            var wounded=visibleBoss==null?mobs.stream().filter(p::hasLineOfSight).filter(m->p.distanceToSqr(m)<=36
                    &&Float.isFinite(m.getHealth())&&Float.isFinite(m.getMaxHealth())&&m.getHealth()>0&&m.getMaxHealth()>0
                    &&m.getHealth()<=m.getMaxHealth()*.25f)
                    .min(Comparator.<net.minecraft.world.entity.Mob>comparingDouble(m->m.getHealth()).thenComparingDouble(p::distanceToSqr)).orElse(null):null;
            // Keep a visible bow user under pressure in a crowd. In the
            // previous real attempt arrows accounted for 31 of 35 incoming
            // events. Do not infer an attacker from a hidden entity or UUID.
            boolean closeGuard=p.distanceToSqr(target)<=25&&p.hasLineOfSight(target)
                    &&!(target.getMainHandItem().getItem() instanceof BowItem)
                    &&!(target.getMainHandItem().getItem() instanceof CrossbowItem);
            var shooter=visibleBoss==null&&wounded==null&&!closeGuard?mobs.stream()
                    .filter(m->p.distanceToSqr(m)<=18*18&&p.hasLineOfSight(m)
                            &&(m.getMainHandItem().getItem() instanceof BowItem||m.getMainHandItem().getItem() instanceof CrossbowItem))
                    .min(Comparator.<net.minecraft.world.entity.Mob>comparingInt(m->m==retainedFocus?0:1)
                            .thenComparingDouble(m->m.getHealth()).thenComparingDouble(p::distanceToSqr)).orElse(null):null;
            if(wounded!=null)ranged=wounded;
            else if(closeGuard)ranged=target;
            else if(shooter!=null)ranged=shooter;
            aim(p,ranged);
            // Away from this bounded finish opportunity, retain the original
            // automatic crowd input. Each cast still uses original native
            // observation, capacity, geometry, cooldown and actual payment.
            boolean crowd=wounded==null&&shooter==null&&visibleBoss==null&&mobs.stream().filter(p::hasLineOfSight).filter(m->p.distanceToSqr(m)<=18*18).limit(3).count()>=3;
            if(crowd)clearFocusOrdinarily(p);else focusOrdinarily(p,ranged);
            if(shooter!=null){
                var choice=Map.of("native_tick",s.server.getTickCount(),"original_visible_shooter",shooter.getUUID(),
                        "distance_squared",p.distanceToSqr(shooter),"health",shooter.getHealth(),
                        "actual_focus",RangedCombatRuntime.current(p).orElseThrow().focus().map(UUID::toString).orElse("none"));
                s.report.putIfAbsent("native_job_first_visible_bow_priority",choice);
                s.report.put("native_job_last_visible_bow_priority",choice);
            }
            if(wounded!=null){
                var decision=Map.of("native_tick",s.server.getTickCount(),"actual_visible_body",wounded.getUUID(),"actual_health",wounded.getHealth(),
                        "actual_maximum_health",wounded.getMaxHealth(),"actual_distance_squared",p.distanceToSqr(wounded),"actual_owner_position",p.position(),
                        "actual_native_focus_after_ordinary_key",RangedCombatRuntime.current(p).orElseThrow().focus().map(UUID::toString).orElse("none"));
                s.report.putIfAbsent("native_job_first_visible_wounded_focus_input",decision);s.report.put("native_job_last_visible_wounded_focus_input",decision);
            }
            // The guard corridor can consume the entire bank in repeated
            // sustained cycles. Keep mobility, real automatic evasion and
            // gravity live. Save persistent fire for the visible native boss.
            // This is input selection only, never an MP reservation or grant.
            if(visibleBoss!=null){
                engagedIgris=true;
                s.report.putIfAbsent("native_job_first_visible_boss_engagement",Map.of(
                        "native_tick",s.server.getTickCount(),"body",visibleBoss.getUUID(),
                        "hp",visibleBoss.getHealth(),"mana",HunterMana.current(p),"distance",p.distanceTo(visibleBoss)));
                cast(p,"bone_barrage");persistent(p);
            }else if(HunterMana.current(p)>3000&&p.hasLineOfSight(ranged)){
                cast(p,"bone_barrage");
                // Keep the boss bank, but don't die holding most of it when
                // several visible guards close at once. Reuse the ordinary
                // persistent key, its capacity and its actual continuation.
                if(HunterMana.current(p)>6500&&mobs.stream().filter(m->p.distanceToSqr(m)<=64&&p.hasLineOfSight(m)).limit(3).count()==3){
                    s.report.putIfAbsent("native_job_first_crowded_guard_pressure",Map.of(
                            "native_tick",s.server.getTickCount(),"position",p.position(),"mana",HunterMana.current(p)));
                    persistent(p);
                }
            }
        }
        boolean adaptiveBonesSelected;
        void chooseEarnedAdaptiveBones(ServerPlayer p){
            var actual=com.huntersandgates.progression.PowerProgression.earned(p,"sans");
            if(adaptiveBonesSelected||actual.ordinal()<com.huntersandgates.policy.PowerMastery.INTERMEDIATE.ordinal()
                    ||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            var before=RangedPreferencesStore.read(p).preferences().orElseThrow();
            if(before.bones().pattern()==RangedPreferences.BonePattern.ADAPTIVE){adaptiveBonesSelected=true;return;}
            double mana=HunterMana.current(p),level=state(p).Level,job=state(p).JOB,points=state(p).SkillPoints;String raw=state(p).Plist;
            int sources=FamilyConstructs.count(p);var capacity=RangedCombatRuntime.current(p).orElseThrow().capacity().occupied();long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),gesture,7,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,7,gesture,before.revision(),RangedWheelFields.BONES.ordinal(),RangedPreferences.BonePattern.ADAPTIVE.ordinal())));
            var saved=RangedPreferencesStore.read(p).preferences().orElseThrow();
            check(saved.equals(RangedWheelFields.BONES.apply(before,RangedPreferences.BonePattern.ADAPTIVE.ordinal()).nextRevision())
                    &&HunterMana.current(p)==mana&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points&&state(p).Plist.equals(raw)
                    &&FamilyConstructs.count(p)==sources&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().equals(capacity)
                    &&com.huntersandgates.progression.PowerProgression.earned(p,"sans")==actual,
                    "Actual earned Intermediate mastery permits an ordinary Adaptive pattern choice, never a free cast, resource or stage");
            adaptiveBonesSelected=true;s.report.put("native_job_earned_adaptive_bones_original_wheel",Map.of("native_tick",s.server.getTickCount(),"actual_earned_mastery",actual.name(),
                    "actual_completed_challenges",com.huntersandgates.progression.PowerProgression.get(p).orElseThrow().families().get("sans").completed(),
                    "original_pattern",before.bones().pattern().name(),"selected_pattern",saved.bones().pattern().name(),"before_revision",before.revision(),"after_revision",saved.revision(),
                    "actual_native_mana",mana,"scope","Ordinary player pattern choice after real earned native mastery; all original count/color/terrain/work/payment/quest/survival guards unchanged"));
        }
        void clearFocusOrdinarily(ServerPlayer p){
            if(s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            var runtime=RangedCombatRuntime.current(p).orElseThrow();var previous=runtime.focus();if(previous.isEmpty())return;
            double before=HunterMana.current(p);long input=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(s.player.controls.session(),input,6,MonarchInputArbiter.Kind.PRESS.ordinal(),input)));
            check(runtime.focus().isEmpty()&&HunterMana.current(p)==before,"Ordinary crowd targeting clears only the prior manual focus without payment or another body's permission");
            s.report.put("native_job_last_actual_crowd_focus_clear",Map.of("native_tick",s.server.getTickCount(),"previous_original_focus",previous.orElseThrow(),
                    "actual_focus",runtime.focus().map(UUID::toString).orElse("none"),"actual_native_mana",HunterMana.current(p),"original_observer_and_capacity_unchanged",true));
        }
        void focusOrdinarily(ServerPlayer p,net.minecraft.world.entity.Mob target){
            if(ticks%5!=1||!p.hasLineOfSight(target)||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            var runtime=RangedCombatRuntime.current(p).orElseThrow();if(runtime.focus().filter(target.getUUID()::equals).isPresent())return;
            double before=HunterMana.current(p);int workBefore=runtime.observation().currentWorkUnits();long input=++sequence;
            // The ordinary focus key may clear an old focus or acquire the
            // nearest actual legal reticle body. Never write a target UUID.
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(s.player.controls.session(),input,6,MonarchInputArbiter.Kind.PRESS.ordinal(),input)));
            check(HunterMana.current(p)==before,"Actual focus input changes neither resources nor a paid source");
            var selected=runtime.focus();
            if(selected.isPresent()&&!selected.get().equals(target.getUUID())){
                // The native reticle may legitimately acquire an intervening
                // body. Aiming at a wounded enemy does NOT prove that this
                // actual selection names it. Clear that unwanted choice with
                // the same ordinary key; let paid Auto targeting operate.
                // Never inject the requested UUID or alter native picking.
                var capacity=runtime.capacity().occupied();int sources=FamilyConstructs.count(p);var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
                long clear=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(s.player.controls.session(),clear,6,MonarchInputArbiter.Kind.PRESS.ordinal(),clear)));
                check(runtime.focus().isEmpty()&&HunterMana.current(p)==before&&FamilyConstructs.count(p)==sources&&runtime.capacity().occupied().equals(capacity)
                        &&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(preferences),
                        "Ordinary unwanted-reticle clear changes only transient focus, never mana, source capacity or saved choices");
                var decision=Map.of("native_tick",s.server.getTickCount(),"visible_requested_body",target.getUUID(),"actual_unwanted_native_reticle_body",selected.orElseThrow(),
                        "actual_focus_after_ordinary_clear","none","actual_native_mana",before,"scope","Actual native key selection and separate ordinary clear only; no target UUID injection, new observation or cast");
                s.report.putIfAbsent("native_job_first_original_unwanted_focus_clear",decision);s.report.put("native_job_last_original_unwanted_focus_clear",decision);
            }
            s.report.put("native_job_last_actual_focus_input",Map.of("native_tick",s.server.getTickCount(),"visible_requested_body",target.getUUID(),
                    "actual_native_focus",runtime.focus().map(UUID::toString).orElse("none"),"actual_visible_mainhand",target.getMainHandItem().getItem().toString(),
                    "work_before",workBefore,"work_after",runtime.observation().currentWorkUnits()));
        }
        // Before crossing, the opening is a point, not a compass heading.
        // A parallel path several blocks to one side runs into intact bars.
        // Use only the column this player actually opened and the original
        // direction. This is an input preference, never route clearance.
        // The closest visible bow is a concrete line to break. Only test
        // loaded cells from an already visible opponent to a candidate.
        // This ranks ordinary movement requests, never redirects an arrow.
        net.minecraft.world.entity.Mob visibleBow(ServerPlayer p,List<net.minecraft.world.entity.Mob> seen){
            return seen.stream().filter(m->m.getMainHandItem().getItem() instanceof BowItem
                    ||m.getMainHandItem().getItem() instanceof CrossbowItem)
                    .min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        }
        boolean screened(ServerPlayer p,net.minecraft.world.entity.Mob bow,Vec3 at){
            if(bow==null||!p.serverLevel().hasChunksAt(bow.blockPosition(),BlockPos.containing(at)))return false;
            return p.serverLevel().clip(new net.minecraft.world.level.ClipContext(bow.getEyePosition(),at.add(0,p.getEyeHeight(),0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p))
                    .getType()==net.minecraft.world.phys.HitResult.Type.BLOCK;
        }
        int precisionHeldFrom=-1,nextPrecisionLook;
        long passageGesture;
        boolean precisionPassageInput(ServerPlayer p,List<net.minecraft.world.entity.Mob> mobs,boolean exploring){
            // A human can hold Mobility to aim beyond the guards. Use only
            // the player's own mined opening and a currently visible landing.
            // Never read a hidden boss coordinate or move the player directly.
            var controls=s.player.controls;
            boolean connected=controls!=null&&controls.status()==MonarchControlStatePacket.Status.READY;
            boolean corridor=connected&&exploring&&breaking==null&&corridorForward!=null&&openedGateColumn!=null
                    &&p.level().dimension().equals(openedGateWorld)&&p.serverLevel().hasChunkAt(openedGateColumn)
                    &&!nativeMiningObstacle(p.serverLevel().getBlockState(openedGateColumn))
                    &&!nativeMiningObstacle(p.serverLevel().getBlockState(openedGateColumn.above()));
            // Finger-down time may overlap walking, landing and the tail of
            // native recovery. Never tap the same key during a hold. The actual
            // release still needs a settled player, cleared clock and safe ray.
            var recovery=AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut");
            boolean ready=corridor&&p.onGround()&&settlingPaidEvasion(p)==null&&recovery==0;
            if(passageGesture==0){
                if(!corridor||recovery>5||ticks<nextPrecisionLook){precisionHeldFrom=-1;return false;}
                if(precisionHeldFrom<0)precisionHeldFrom=ticks;
                if(ticks-precisionHeldFrom<5)return false;
                precisionHeldFrom=-1;
                passageGesture=++sequence;
                s.report.merge("native_job_precision_begins",1,(a,b)->((Number)a).intValue()+1);
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(controls.session(),sequence,9,MonarchInputArbiter.Kind.BEGIN_PRECISION.ordinal(),passageGesture)));
                return true;
            }
            long held=passageGesture;passageGesture=0;nextPrecisionLook=ticks+10;
            if(!connected)return false;
            var level=p.serverLevel();
            double range=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")).precisionShortcutRange;
            Vec3 chosen=null;double best=-1,clearance=-1;
            if(ready){
                var preferred=passageHeading(p);
                var seen=mobs.stream().filter(m->p.distanceToSqr(m)<=24*24&&p.hasLineOfSight(m)).toList();
                var bow=visibleBow(p,seen);
                for(int i=0;i<9;i++){
                    var heading=preferred.yRot((float)(((i+1)/2)*(i%2==0?1:-1)*Math.PI/16));
                    double forward=heading.dot(corridorForward);if(forward<.55)continue;
                    var end=p.getEyePosition().add(heading.scale(range));
                    var at=p.position().add(heading.scale(range-p.getBbWidth()*.5-.03));
                    if(!level.hasChunksAt(p.blockPosition(),BlockPos.containing(end))||!walkable(p,at)
                            ||!level.getWorldBorder().isWithinBounds(p.getBoundingBox().move(at.subtract(p.position()))))continue;
                    if(level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),end,net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
                    // Precision is also an exploration control. A clear
                    // loaded visible passage needs no enemy lock.
                    // Report absent observations explicitly, without
                    // manufacturing a clearance to a nonexistent target.
                    double space=seen.stream().mapToDouble(m->m.position().distanceToSqr(at)).min().orElse(-1);
                    if(!seen.isEmpty()&&space<16)continue;
                    // Don't choose a landing ringed by archers solely
                    // because the closest melee guard is four blocks away.
                    long exposed=seen.stream().filter(m->m.position().distanceToSqr(at)<100).count();
                    double score=64*forward+(seen.isEmpty()?0:Math.min(space,64))-12*exposed+(screened(p,bow,at)?48:0);
                    if(score>best){best=score;chosen=heading;clearance=space;}
                }
            }
            if(chosen!=null){
                float yaw=(float)Math.toDegrees(Math.atan2(-chosen.x,chosen.z));
                p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(
                        p.getX(),p.getY(),p.getZ(),yaw,0,p.onGround()));
            }
            var kind=chosen==null?MonarchInputArbiter.Kind.CANCEL:MonarchInputArbiter.Kind.COMMIT_PRECISION;
            var before=p.position();double mana=HunterMana.current(p);
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(controls.session(),++sequence,9,kind.ordinal(),held)));
            if(chosen==null){
                s.report.put("native_job_last_precision_cancel",Map.of("native_tick",s.server.getTickCount(),
                        "corridor",corridor,"grounded",p.onGround(),"settled",settlingPaidEvasion(p)==null,
                        "cooldown",recovery,"searched",ready,"position",p.position()));
                return false;
            }
            var actual=Map.of("native_tick",s.server.getTickCount(),"observed_gate",openedGateColumn.toShortString(),
                    "heading",chosen,"visible_clearance_squared",clearance,"earned_range",range,
                    "before",before,"after",p.position(),"mana_before",mana,"mana_after",HunterMana.current(p));
            s.report.putIfAbsent("native_job_first_precision_input",actual);s.report.put("native_job_last_precision_input",actual);
            if(!p.position().equals(before)&&HunterMana.current(p)<mana)s.report.put("native_job_last_paid_precision_move",actual);
            return true;
        }
        Vec3 passageHeading(ServerPlayer p){
            var toOpening=openedGateColumn.getCenter().subtract(p.position()).multiply(1,0,1);
            return toOpening.dot(corridorForward)>.25?toOpening.normalize():corridorForward;
        }
        void defend(ServerPlayer p,net.minecraft.world.entity.Mob target,boolean exploreDuringCombat){
            defend(p,target,exploreDuringCombat,true);
        }
        void defend(ServerPlayer p,net.minecraft.world.entity.Mob target,boolean exploreDuringCombat,boolean manualShortcut){
            if(ticks%10!=0||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY||!p.hasLineOfSight(target))return;
            var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
            if(preferences.gravity().action()!=RangedPreferences.GravityAction.REPULSION){
                long gesture=++sequence;double before=HunterMana.current(p);
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture)));
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(s.player.controls.session(),++sequence,8,gesture,preferences.revision(),RangedWheelFields.GRAVITY.ordinal(),RangedPreferences.GravityAction.REPULSION.ordinal())));
                check(HunterMana.current(p)==before,"Actual native gravity wheel changes only its saved preference, never grants a source or debit");return;
            }
            if(p.distanceToSqr(target)<36&&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_grip")==0){
                var runtime=RangedCombatRuntime.current(p).orElseThrow();var originalFocus=runtime.focus();double before=HunterMana.current(p);
                // The player driver aims at the close visible attacker, but
                // gravity deliberately honors an existing manual focus. Clear
                // a DIFFERENT old offensive focus through the real focus key,
                // so this defensive request uses its actual aimed/nearest
                // observation rather than repelling a remote archer instead.
                if(originalFocus.isPresent()&&!originalFocus.get().equals(target.getUUID())){
                    long clear=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),clear,6,MonarchInputArbiter.Kind.PRESS.ordinal(),clear)));
                    check(runtime.focus().isEmpty()&&HunterMana.current(p)==before,"An actual focus clear must retire only the old targeting choice without native payment or target injection");
                }
                long gesture=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,8,MonarchInputArbiter.Kind.TAP.ordinal(),gesture)));
                s.report.put("native_job_last_defensive_gravity_request",Map.of("native_tick",s.server.getTickCount(),"actual_visible_close_body",target.getUUID().toString(),
                        "actual_close_distance",p.distanceTo(target),"original_offensive_focus",originalFocus.map(UUID::toString).orElse("none"),
                        "actual_focus_at_request",runtime.focus().map(UUID::toString).orElse("none"),"actual_native_mana_before",before,"actual_native_mana_after",HunterMana.current(p)));
            }
            if(!manualShortcut||precisionHeldFrom>=0||passageGesture!=0||settlingPaidEvasion(p)!=null)return;
            // Request the same paid movement earlier against an approaching
            // melee guard. A preemptive hop must improve current separation
            // from the entire observed group, not trade one guard for another.
            double currentDistance=p.distanceToSqr(target);
            boolean approaching=exploreDuringCombat&&s.stage.equals("adopted")&&currentDistance>=9&&currentDistance<=25
                    &&target.getTarget()==p&&target.getDeltaMovement().multiply(1,0,1).dot(p.position().subtract(target.position()))>0
                    &&!(target.getMainHandItem().getItem() instanceof BowItem)
                    &&!(target.getMainHandItem().getItem() instanceof CrossbowItem);
            if((currentDistance<9||approaching)&&AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")==0){
                var away=p.position().subtract(target.position()).multiply(1,0,1);if(away.lengthSqr()<1e-5)return;
                // Choose a currently visible, loaded landing direction before
                // sending ONE ordinary quick-Shortcut request. Repeatedly
                // looking straight into the nearest corridor wall is not a
                // meaningful use of the already learned native mobility root.
                var level=p.serverLevel();double range=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")).quickShortcutRange;
                var threats=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(12),
                        m->m.isAlive()&&p.hasLineOfSight(m)&&(nativeEnemies.contains(m.getUUID())||chamberEnemies.values().stream().anyMatch(ids->ids.contains(m.getUUID()))));
                check(threats.size()<=64,"Actual local Shortcut steering stays bounded");
                // Use only the direction learned by this actor opening its
                // real gate. A safe forward escape can continue ordinary
                // exploration instead of repeatedly blinking toward entry.
                // No hidden boss position or unseen target is consulted.
                boolean forwardEscape=exploreDuringCombat&&s.stage.equals("adopted")&&corridorForward!=null&&openedGateColumn!=null
                        &&p.level().dimension().equals(openedGateWorld)&&level.hasChunkAt(openedGateColumn)
                        &&!nativeMiningObstacle(level.getBlockState(openedGateColumn))&&!nativeMiningObstacle(level.getBlockState(openedGateColumn.above()));
                double best=-Double.MAX_VALUE,chosenClearance=-1;boolean choseForward=false;Vec3 chosen=null;var originalAway=away.normalize();
                var preferred=forwardEscape?passageHeading(p):originalAway;
                var bow=forwardEscape?visibleBow(p,threats):null;
                int aligned=forwardEscape&&!preferred.equals(corridorForward)
                        ?Math.floorMod((int)Math.round(Math.atan2(originalAway.z*preferred.x-originalAway.x*preferred.z,originalAway.dot(preferred))*8/Math.PI),16):-1;
                for(int i=0;i<16;i++){
                    var direction=i==aligned?preferred:originalAway.yRot((float)(i*Math.PI/8));var delta=direction.scale(range);var at=p.position().add(delta);var feet=BlockPos.containing(at);
                    if(!level.hasChunkAt(feet)||!level.getWorldBorder().isWithinBounds(p.getBoundingBox().move(delta))
                            ||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(delta))
                            ||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP))continue;
                    var sight=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),at.add(0,p.getEyeHeight(),0),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                    if(sight.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
                    double clearance=threats.stream().mapToDouble(m->m.position().distanceToSqr(at)).min().orElse(p.distanceToSqr(target));
                    // Keep the SAME16current visible-body/floor/ray probes.
                    // Prefer forward only with at least4m actual clearance;
                    // otherwise the original maximum-clearance escape wins.
                    if(approaching&&clearance<=currentDistance)continue;
                    double alignment=forwardEscape?direction.dot(preferred):0;
                    boolean progressSafe=forwardEscape&&clearance>=16&&direction.dot(corridorForward)>=.25&&alignment>=.25;
                    double score=clearance+.01*direction.dot(originalAway)+(progressSafe?120*alignment:0)
                            +(clearance>=16&&screened(p,bow,at)?64:0);
                    if(score>best){best=score;chosen=direction;chosenClearance=clearance;choseForward=progressSafe;}
                }
                if(chosen==null)return;away=chosen;
                if(approaching)s.report.put("native_job_last_approaching_melee_escape_input",Map.of(
                        "native_tick",s.server.getTickCount(),"actual_visible_target",target.getUUID(),
                        "current_distance_squared",currentDistance,"landing_clearance_squared",chosenClearance));
                if(forwardEscape){
                    var actual=Map.of("native_tick",s.server.getTickCount(),"actual_origin",p.position(),"actual_visible_bodies",threats.size(),
                            "observed_opened_gate",openedGateColumn.toShortString(),"observed_gate_direction",corridorForward,
                            "selected_direction",chosen,"selected_visible_clearance_squared",chosenClearance,"safe_forward_preferred",choseForward,"passage_heading",preferred);
                    s.report.putIfAbsent("native_job_first_observed_forward_shortcut_choice",actual);s.report.put("native_job_last_observed_forward_shortcut_choice",actual);
                }
                float yaw=(float)Math.toDegrees(Math.atan2(-away.x,away.z));p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,0,p.onGround()));
                var origin=p.position();double mana=HunterMana.current(p);
                long gesture=++sequence;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),sequence,9,MonarchInputArbiter.Kind.TAP.ordinal(),gesture)));
                s.report.put("native_job_last_defensive_shortcut",Map.of("native_tick",s.server.getTickCount(),"origin",origin,"after_request",p.position(),"mana_before",mana,"mana_after",HunterMana.current(p),"actual_block_collision",p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext(),"ordinary_selected_direction",chosen,"actual_earned_quick_range",range));
            }
        }
        void observePersistentMana(RangedGasterController persistent){
            // Reuse the source from the original driver query; no extra scan.
            check(gasterDebitCursors.containsKey(persistent)||gasterDebitCursors.size()<256,"Bounded actual original persistent-source histories required");
            var history=persistent.continuingDebits();int cursor=gasterDebitCursors.getOrDefault(persistent,0);
            check(cursor<=history.size(),"Original continuing debit history cannot silently shrink or replace its body");
            for(int i=cursor;i<history.size();i++){
                var debit=history.get(i);
                check(observedGasterDebits.size()<4096&&gasterDebitEvents.add(debit.event())&&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana(),
                        "Only bounded unique original exact-bank continuing receipts can enter mana evidence");
                observedGasterDebits.add(Map.of("event",debit.event(),"original_source",persistent.getUUID(),"original_source_body",System.identityHashCode(persistent),
                        "native_tick",debit.nativeTick(),"actual_paid_mana",debit.paidMana(),"actual_bank_before",debit.beforeMana(),"actual_bank_after",debit.afterMana(),"paid_firing_cycle",debit.damaging()));
            }
            gasterDebitCursors.put(persistent,history.size());
        }
        /** Scripted player housekeeping, including while mining. Read the
         * actual existing runtime pointer rather than adding a world query.
         * Cleanup is ordinary input, never free upkeep or a cooldown reset. */
        UUID savingGroup;
        boolean engagedIgris;
        void conserveIdleGasterOrdinarily(ServerPlayer p)throws ReflectiveOperationException{
            if(s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            var runtime=RangedCombatRuntime.current(p).orElse(null);if(runtime==null)return;
            var field=RangedCombatRuntime.class.getDeclaredField("persistent");field.setAccessible(true);
            var source=(RangedGasterController)field.get(runtime);
            if(source==null||source.isRemoved()||source.level()!=p.level()||!source.ownedBy(p)
                    ||!source.persistent()||!source.fundedActive()||!source.leaseValid())return;
            observePersistentMana(source);
            // A deployment already on the field will keep buying volleys
            // without another press. Pause via the native toggle, then let
            // the ordinary three-maintenance idle check below decide when
            // it is safe to dismiss. Never destroy a paid charging source.
            if(!engagedIgris&&!source.paused()&&HunterMana.current(p)<=6500&&ticks%10==0&&passageGesture==0){
                long key=++sequence;double bank=HunterMana.current(p);
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(s.player.controls.session(),key,4,MonarchInputArbiter.Kind.PRESS.ordinal(),key)));
                if(source.paused()){
                    savingGroup=source.getUUID();
                    check(HunterMana.current(p)==bank&&source.fundedActive()&&source.leaseValid(),
                            "Pausing an existing deployment cannot refund, replace or grant a paid source");
                    s.report.put("native_job_paused_guard_source",Map.of("native_tick",s.server.getTickCount(),
                            "source",savingGroup,"actual_mana",bank,"observed_debits",source.continuingDebits().size()));
                }
            }
            if(source.paused()&&!source.getUUID().equals(savingGroup))return;
            var history=source.continuingDebits();if(history.size()<3)return;
            var tail=history.subList(history.size()-3,history.size());
            if(tail.stream().anyMatch(FamilyExecution.GasterDebit::damaging))return;
            if(tail.get(1).nativeTick()-tail.getFirst().nativeTick()<20||tail.getLast().nativeTick()-tail.get(1).nativeTick()<20)return;
            var frame=source.frame().orElse(null);
            if(frame==null||frame.nodes().isEmpty()||frame.nodes().stream().anyMatch(n->n.phase()!=RangedBlasterFrame.Phase.IDLE))return;
            int points=frame.nodes().stream().mapToInt(n->n.kind().points).sum();var occupied=runtime.capacity().occupied();
            // Dismiss-all may not cut off another already paid charging or
            // temporary group. This verified idle group must own ALL actual
            // occupied blaster points, with no pending admission.
            if(points<1||occupied.blasters()!=points||occupied.pending()!=0)return;
            check(idleGasterDismissals.size()<32,"Bounded original idle source cleanup inputs required");
            double mana=HunterMana.current(p);int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster");
            var raw=state(p).Plist;var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();long gesture=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(s.player.controls.session(),gesture,5,MonarchInputArbiter.Kind.DISMISS_ALL.ordinal(),gesture)));
            var after=runtime.capacity().occupied();
            check(source.isRemoved()&&after.blasters()==0&&after.bones()==occupied.bones()
                    &&HunterMana.current(p)==mana&&AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")==cooldown
                    &&state(p).Plist.equals(raw)&&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(preferences),
                    "Ordinary idle Gaster dismissal releases only its blaster capacity; no refund, cooldown reset, bone loss, skill or saved-choice edit");
            var row=new LinkedHashMap<String,Object>();row.put("native_tick",s.server.getTickCount());row.put("original_source",source.getUUID());
            row.put("original_body",System.identityHashCode(p));row.put("original_idle_frame",frame);
            // Project only actual receipt scalars, never serialize the opaque
            // debit's live source/execution/world references as JSON.
            row.put("actual_last_three_paid_maintenance",tail.stream().map(d->Map.of("event",d.event(),"native_tick",d.nativeTick(),
                    "paid_native_mana",d.paidMana(),"before_native_mana",d.beforeMana(),"after_native_mana",d.afterMana(),"paid_firing_cycle",d.damaging())).toList());
            row.put("actual_native_mana_before",mana);row.put("actual_native_mana_after",HunterMana.current(p));row.put("original_root_cooldown_before",cooldown);
            row.put("original_root_cooldown_after",AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster"));row.put("original_capacity_before",occupied);row.put("original_capacity_after",after);
            row.put("original_native_control","RECALL/DISMISS_ALL");row.put("scope","Scripted native component input only; not a physical keyboard/hold claim. Sole actual idle paid Gaster after three original maintenance receipts without a new paid firing cycle. No active charge/group cut off or refund.");
            idleGasterDismissals.add(row);
        }
        void persistent(ServerPlayer p){
            if(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0||s.player.controls==null||s.player.controls.status()!=MonarchControlStatePacket.Status.READY)return;
            var existing=p.serverLevel().getEntitiesOfClass(RangedGasterController.class,p.getBoundingBox().inflate(128),g->g.ownedBy(p)&&g.fundedActive()&&g.leaseValid()).stream().findFirst().orElse(null);
            if(existing!=null){
                observePersistentMana(existing);
                if(engagedIgris&&existing.paused()&&existing.getUUID().equals(savingGroup)&&ticks%10==0){
                    long key=++sequence;
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),key,4,MonarchInputArbiter.Kind.PRESS.ordinal(),key)));
                    return;
                }
                existing.frame().ifPresent(frame->s.report.put("native_job_last_actual_gaster_source",Map.of("native_tick",s.server.getTickCount(),"actual_source",existing.getUUID(),
                        "actual_source_position",existing.position(),"actual_owner_position",p.position(),"actual_saved_mode",RangedPreferencesStore.read(p).preferences().orElseThrow().gaster().persistence().name(),
                        "actual_persistent",existing.persistent(),"actual_paused",existing.paused(),"actual_source_age",existing.controllerAge(),"actual_frame",frame)));
                var runtime=RangedCombatRuntime.current(p).orElseThrow();runtime.capacity().tick(s.server.getTickCount());
                var occupied=runtime.capacity().occupied();var earned=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans"));
                if(existing.persistent()&&!existing.paused()&&ticks%20==0&&occupied.blasters()<earned.blasterPoints){
                    // Keep the original paid group and explicitly request an
                    // ordinary temporary cast in genuinely spare earned space.
                    // The root's normal native cooldown/capacity/mana/geometry
                    // may refuse; this never expands a retained paid lease.
                    double mana=HunterMana.current(p);long gesture=++sequence;
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),gesture,1,MonarchInputArbiter.Kind.HOLD_BEGIN.ordinal(),gesture)));
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            new MonarchControlPacket.Input(s.player.controls.session(),++sequence,1,MonarchInputArbiter.Kind.HOLD_END.ordinal(),gesture)));
                    s.report.put("native_job_last_ordinary_spare_capacity_request",Map.of("native_tick",s.server.getTickCount(),"original_persistent_source",existing.getUUID(),
                            "actual_earned_point_limit",earned.blasterPoints,"actual_occupied_before",occupied,"actual_occupied_after_request",runtime.capacity().occupied(),
                            "actual_native_mana_before",mana,"actual_native_mana_after",HunterMana.current(p)));
                }
                return;
            }
            if(ticks%20!=0)return;long input=++sequence;
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(s.player.controls.session(),input,4,MonarchInputArbiter.Kind.PRESS.ordinal(),input)));
        }
        boolean nativeMiningObstacle(net.minecraft.world.level.block.state.BlockState block){
            // Ordinary original quest blocks only. Native GameMode still owns
            // all permission/progress/destruction; this is no terrain power.
            return block.is(Blocks.IRON_BARS)||block.is(Blocks.DEEPSLATE_BRICK_STAIRS);
        }
        boolean breakNativeBars(ServerPlayer p,BlockPos at){
            var level=p.serverLevel();
            // All ordinary mining entry points share this guard, including
            // exploration before a hostile becomes visible and the later
            // movement-obstacle fallback. Preserve this actor's usable gap.
            if(openedGateColumn!=null&&level.dimension().equals(openedGateWorld)
                    &&at.getY()>=openedGateColumn.getY()&&at.getY()<=openedGateColumn.getY()+1
                    &&Math.abs(at.getX()-openedGateColumn.getX())+Math.abs(at.getZ()-openedGateColumn.getZ())<=1){
                boolean loaded=level.hasChunkAt(openedGateColumn);
                boolean cleared=loaded&&!nativeMiningObstacle(level.getBlockState(openedGateColumn))&&!nativeMiningObstacle(level.getBlockState(openedGateColumn.above()));
                boolean usable=cleared&&walkable(p,new Vec3(openedGateColumn.getX()+.5,openedGateColumn.getY(),openedGateColumn.getZ()+.5));
                var actual=Map.of("native_tick",s.server.getTickCount(),"actual_previously_mined_column",openedGateColumn.toShortString(),
                        "actual_candidate_bar",at.toShortString(),"actual_origin",p.position(),"original_passage_loaded",loaded,
                        "original_two_bars_cleared",cleared,"original_body_collision_and_floor_clear",usable);
                s.report.putIfAbsent("native_job_first_cleared_neighbor_passage_decision",actual);
                s.report.put("native_job_last_cleared_neighbor_passage_decision",actual);
                if(usable){stopMining(p,"actual_completed_neighbor_passage_available");s.report.put("native_job_last_existing_passage_preferred",actual);return false;}
            }
            // Ordinary player priority, not a new defensive power. Do not
            // spend hundreds of bare-hand mining ticks standing beside an
            // actual visible current attacker while suppressing all manual
            // combat input. The original ABORT and normal controls suffice.
            if(closeCombatBeforeMining(p)){
                stopMining(p,"actual_visible_close_combat_priority");
                var actual=Map.of("native_tick",s.server.getTickCount(),"actual_original_attacker",closeMiningThreat.getUUID(),
                        "actual_distance_squared",p.distanceToSqr(closeMiningThreat),"actual_origin",p.position(),
                        "actual_candidate_bar",at.toShortString(),"native_mining_aborted_or_deferred",true);
                s.report.putIfAbsent("native_job_first_close_combat_mining_priority",actual);
                s.report.put("native_job_last_close_combat_mining_priority",actual);return false;
            }
            if(!level.hasChunkAt(at)||!nativeMiningObstacle(level.getBlockState(at))||p.getEyePosition().distanceToSqr(at.getCenter())>16){
                stopMining(p,"actual_gate_out_of_reach_or_changed");return false;
            }
            var aim=at.getCenter().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            var hit=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),at.getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!hit.getBlockPos().equals(at)){
                stopMining(p,"actual_gate_ray_obstructed");return false;
            }
            if(breaking!=null&&!breaking.equals(at))p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,breaking,net.minecraft.core.Direction.UP,++sequence));
            if(!at.equals(breaking)){
                breaking=at.immutable();breakingAt=ticks;breakStopped=false;
                if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",at.toShortString(),"action","START_DESTROY_BLOCK","original_state",level.getBlockState(at).toString()));
                p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,at,hit.getDirection(),++sequence));
            }
            // The original ServerPlayerGameMode.tick owns actual progressive
            // mining and all break vetoes. No destroyBlock/setBlock/fast tool,
            // game rule, artificial progress or through-wall cast is used.
            if(!nativeMiningObstacle(level.getBlockState(at))){breaking=null;return false;}
            if(!breakStopped&&(ticks-breakingAt+1)*level.getBlockState(at).getDestroyProgress(p,level,at)>=1){
                p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,at,hit.getDirection(),++sequence));breakStopped=true;
                if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",at.toShortString(),"action","STOP_DESTROY_BLOCK","elapsed_native_ticks",ticks-breakingAt));
            }
            check(ticks-breakingAt<700,"Ordinary native bare-hand gate interaction must finish or refuse within its bounded observation");return true;
        }
        void stopMining(ServerPlayer p){
            stopMining(p,"actual_visible_hostile");
        }
        void stopMining(ServerPlayer p,String reason){
            if(breaking==null)return;
            p.connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,breaking,net.minecraft.core.Direction.UP,++sequence));
            if(blockInputs.size()<16)blockInputs.add(Map.of("native_tick",s.server.getTickCount(),"block",breaking.toShortString(),"action","ABORT_DESTROY_BLOCK","reason",reason));breaking=null;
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
        boolean walkable(ServerPlayer p,Vec3 at){
            var level=p.serverLevel();var feet=BlockPos.containing(at);
            return level.hasChunkAt(feet)&&PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(at.subtract(p.position())))
                    &&level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP);
        }
        Vec3 ordinaryRoute(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean exploring){
            return ordinaryRoute(p,target,exploring,null);
        }
        Vec3 ordinaryRoute(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean exploring,BlockPos gate){
            // Test-driver navigation only: bounded queries of actual loaded
            // blocks, followed solely by normal native movement packets. A
            // straight line through a wall must not strand the player beside
            // an already-open doorway. No native mob navigation/AI is changed.
            if(exploring!=walkingForward||!Objects.equals(gate,walkingGate)||!target.getUUID().equals(walkingTarget)||ticks-walkingPlannedAt>=20){
                walkingRoute.clear();walkingTarget=target.getUUID();walkingGate=gate;walkingPlannedAt=ticks;walkingForward=exploring;
                var start=p.blockPosition();var parents=new LinkedHashMap<BlockPos,BlockPos>();
                var queue=new ArrayDeque<BlockPos>();parents.put(start,start);queue.add(start);BlockPos goal=null;
                double goalDistance=Math.min(18,Math.max(3,Math.sqrt(p.distanceToSqr(target))-2));
                while(!queue.isEmpty()&&parents.size()<=1024){
                    var cell=queue.removeFirst();var at=new Vec3(cell.getX()+.5,p.getY(),cell.getZ()+.5);
                    if(gate!=null){
                        var eye=at.add(0,p.getEyeHeight(),0);
                        if(eye.distanceToSqr(gate.getCenter())<=16){
                            var ray=p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye,gate.getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                            if(ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&ray.getBlockPos().equals(gate)){goal=cell;break;}
                        }
                    }
                    if(gate==null&&exploring&&!cell.equals(start)&&at.subtract(p.position()).dot(corridorForward)>=3){goal=cell;break;}
                    if(gate==null&&!exploring&&!cell.equals(start)&&at.distanceToSqr(target.position())<=goalDistance*goalDistance){
                        var eye=at.add(0,p.getEyeHeight(),0);
                        var ray=p.serverLevel().clip(new net.minecraft.world.level.ClipContext(eye,target.getEyePosition(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(ray.getType()==net.minecraft.world.phys.HitResult.Type.MISS){goal=cell;break;}
                    }
                    for(var side:new net.minecraft.core.Direction[]{net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.SOUTH,net.minecraft.core.Direction.WEST,net.minecraft.core.Direction.EAST}){
                        var next=cell.relative(side);
                        if(parents.size()>=1024||Math.abs(next.getX()-start.getX())>16||Math.abs(next.getZ()-start.getZ())>16||parents.containsKey(next))continue;
                        var destination=new Vec3(next.getX()+.5,p.getY(),next.getZ()+.5);
                        if(!walkable(p,destination)||!walkable(p,at.add(destination).scale(.5)))continue;
                        parents.put(next,cell);queue.addLast(next);
                    }
                }
                if(goal!=null){
                    for(var cell=goal;!cell.equals(start);cell=parents.get(cell))walkingRoute.addFirst(new Vec3(cell.getX()+.5,p.getY(),cell.getZ()+.5));
                    var center=new Vec3(start.getX()+.5,p.getY(),start.getZ()+.5);
                    if(walkable(p,center))walkingRoute.addFirst(center);else walkingRoute.clear();
                }
                s.report.put("native_job_last_collision_route",Map.of("native_tick",s.server.getTickCount(),"actual_origin",p.position(),"original_target",target.getUUID(),
                        "loaded_cells",parents.size(),"waypoints",List.copyOf(walkingRoute),"observed_corridor_only",exploring,"native_packet_movement_only",true));
            }
            while(!walkingRoute.isEmpty()&&walkingRoute.peekFirst().distanceToSqr(p.position())<.01)walkingRoute.removeFirst();
            return walkingRoute.isEmpty()?null:walkingRoute.peekFirst();
        }
        net.minecraft.world.entity.Mob closeMiningThreat;
        boolean closeCombatBeforeMining(ServerPlayer p){
            var body=closeMiningThreat;
            return body!=null&&body.isAlive()&&!body.isRemoved()&&body.level()==p.level()&&p.serverLevel().getEntity(body.getUUID())==body
                    &&body.getTarget()==p&&net.solocraft.util.JobChangeQuestManager.matchesActiveAttempt(p,body)
                    // Deliberately finish the ordinary gate under nearby
                    // pressure rather than aborting every time a visible
                    // attacker approaches within4m. This2m threshold is ONLY
                    // this scripted player's risk choice, not a claim about
                    // native attack reach, immunity or safety. Actual native
                    // ranged/special attacks and paid evasion are unchanged.
                    &&p.distanceToSqr(body)<=4&&p.hasLineOfSight(body);
        }
        void move(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean approach){
            move(p,target,approach,false);
        }
        RangedCombatRuntime.MovementObservation settlingPaidEvasion(ServerPlayer p){
            var runtime=RangedCombatRuntime.current(p).orElse(null);
            var movement=runtime==null?null:runtime.observation().lastMovement();
            if(movement==null||!movement.moved()||!movement.result().equals("CURRENT")||movement.originalThreatSources().isEmpty())return null;
            int age=s.server.getTickCount()-movement.nativeTick();
            return age>=0&&age<=4?movement:null;
        }
        void move(ServerPlayer p,net.minecraft.world.entity.Entity target,boolean approach,boolean exploreDuringCombat){
            var settling=settlingPaidEvasion(p);
            if(settling!=null){
                // Ordinary scripted player choice only: let the existing paid
                // four-tick escape finish before pressing another direction.
                // Do not undo its actual destination with our next footstep.
                // Native movement/knockback/gravity/AI and offensive inputs
                // keep running; no body, resource or recovery is changed.
                if(settledEvasionInputs.size()==64){settledEvasionInputs.remove(32);settledEvasionInputsOmitted++;}
                settledEvasionInputs.add(Map.of("native_tick",s.server.getTickCount(),"original_paid_movement",settling,
                        "actual_owner_position",p.position(),"actual_native_velocity",p.getDeltaMovement(),"actual_native_mana",HunterMana.current(p),
                        "scope","Scripted player withholds an ordinary walking packet and another manual Shortcut during the existing four-tick paid evasion forecast; normal native physics/AI/combat remain active"));
                s.report.put("native_job_original_paid_evasion_input_settling_omitted",settledEvasionInputsOmitted);return;
            }
            var delta=target.getBoundingBox().getCenter().subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
            var horizontal=target.position().subtract(p.position()).multiply(1,0,1);var direction=horizontal.lengthSqr()<1e-6?Vec3.ZERO:horizontal.normalize();
            boolean observedForward=!approach&&corridorForward!=null&&!p.hasLineOfSight(target);
            if(observedForward){
                // An unseen enemy behind the completed gate is not a route
                // back to another bar column. Explore only the actual loaded
                // corridor direction learned from this actor's mined gate.
                direction=corridorForward;yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));pitch=0;
            }
            // The original native boss is beyond the guard corridor. A
            // nearest-guard ranged orbit alone is not an exploration objective.
            // Only reuse this actor's genuinely opened gate direction; never
            // the offline saved boss position or an unseen target coordinate.
            boolean corridorCombatProgress=exploreDuringCombat&&!approach&&s.stage.equals("adopted")&&corridorForward!=null
                    &&openedGateColumn!=null&&p.level().dimension().equals(openedGateWorld)
                    &&p.serverLevel().hasChunkAt(openedGateColumn)
                    &&!nativeMiningObstacle(p.serverLevel().getBlockState(openedGateColumn))
                    &&!nativeMiningObstacle(p.serverLevel().getBlockState(openedGateColumn.above()));
            var passage=corridorCombatProgress?passageHeading(p):corridorForward;
            if(observedForward&&corridorCombatProgress){
                direction=passage;yaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
            }
            if(!approach&&horizontal.lengthSqr()<=18*18&&p.hasLineOfSight(target)){
                // A visible body does not establish a clear ranged muzzle.
                // Continue ordinary lateral footwork inside casting distance;
                // standing on one obstructed cell otherwise stalls the run.
                var lateral=new Vec3(direction.z,0,-direction.x);
                // A remembered corridor direction guides unseen exploration,
                // not combat against an actually visible body behind us. The
                // old unconditional forward bias stranded the real actor at
                //18m for thousands of ticks behind native bars. Approach the
                // current visible opponent into8-12m, then strafe; close-range
                // ordinary retreat below still observes actual hostile bodies.
                direction=direction.scale(horizontal.lengthSqr()<64?-.7:horizontal.lengthSqr()>144?.7:0).add(lateral.scale(.6)).normalize();
                if(corridorCombatProgress&&horizontal.lengthSqr()>=64)
                    direction=direction.add(passage.scale(1.25)).normalize();
                if(guardCover&&s.stage.equals("adopted")&&horizontal.lengthSqr()>=64){
                    // Only choose a normal footstep. Keep every later
                    // collision, floor and native movement check intact.
                    var cover=firstOpening.getCenter().subtract(corridorForward.scale(4));
                    var back=cover.subtract(p.position()).multiply(1,0,1);
                    if(back.lengthSqr()>1)direction=back.normalize();
                    else if(horizontal.lengthSqr()<=14*14)return;
                }
            }
            if(!approach&&!p.isSprinting()&&p.getFoodData().getFoodLevel()>6)p.connection.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(p,net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING));
            double step=p.isSprinting()?.28:.18;
            var offset=direction.scale(step);var destination=p.position().add(offset);var level=p.serverLevel();var feet=BlockPos.containing(destination);
            if(breaking!=null&&!nativeMiningObstacle(level.getBlockState(breaking))){
                if(corridorForward==null&&ordinaryEntry!=null&&breakStopped&&level.getBlockState(breaking).isAir()){
                    // Navigation preference from this actor's actual original
                    // gate interaction, never an injected boss coordinate.
                    var advance=breaking.getCenter().subtract(ordinaryEntry);
                    corridorForward=Math.abs(advance.x)>Math.abs(advance.z)?new Vec3(Math.signum(advance.x),0,0):new Vec3(0,0,Math.signum(advance.z));
                    s.report.put("native_job_observed_gate_forward",Map.of("actual_entry",ordinaryEntry,"actual_mined_gate",breaking.toShortString(),"ordinary_forward",corridorForward));
                }
                if(breakStopped&&level.getBlockState(breaking).isAir()){
                    // Finish the same actual two-block-high passage rather
                    // than wandering to another head-height gate column.
                    openedGateColumn=new BlockPos(breaking.getX(),BlockPos.containing(p.position()).getY(),breaking.getZ());openedGateWorld=level.dimension();
                    if(firstOpening==null&&corridorForward!=null
                            &&!nativeMiningObstacle(level.getBlockState(openedGateColumn))
                            &&!nativeMiningObstacle(level.getBlockState(openedGateColumn.above()))){
                        firstOpening=openedGateColumn;openedAt=ticks;
                    }
                    s.report.put("native_job_observed_gate_column",Map.of("native_tick",s.server.getTickCount(),"actual_mined_gate",breaking.toShortString(),"actual_foot_column",openedGateColumn.toShortString()));
                }
                breaking=null;
            }
            if(!approach&&openedGateColumn!=null&&level.dimension().equals(openedGateWorld)){
                // Seeing a hostile through the actually mined upper bar does
                // not make the unfinished lower bar traversable. Finish this
                // actor's observed passage with the SAME native reach/ray and
                // progressive bare-hand mining, even if partial enemy sight
                // becomes available. No unseen doorway/boss coordinate is used.
                BlockPos remaining=null;
                for(int height=0;height<2;height++){
                    var at=openedGateColumn.above(height);
                    if(level.hasChunkAt(at)&&nativeMiningObstacle(level.getBlockState(at))){remaining=at;break;}
                }
                if(remaining!=null){
                    if(breakNativeBars(p,remaining)){
                        s.report.put("native_job_known_gate_completion",Map.of("native_tick",s.server.getTickCount(),"actual_remaining_bar",remaining.toShortString(),"actual_eye_distance",p.getEyePosition().distanceTo(remaining.getCenter()),"native_progress_only",true));
                        return;
                    }
                    var waypoint=ordinaryRoute(p,target,false,remaining);
                    if(waypoint!=null){
                        var toward=waypoint.subtract(p.position());var advance=toward.length()>step?toward.normalize().scale(step):toward;
                        var next=p.position().add(advance);
                        if(walkable(p,next)&&walkable(p,p.position().add(advance.scale(.5)))){
                            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(next.x,next.y,next.z,yaw,pitch,p.onGround()));
                            s.report.put("native_job_known_gate_approach",Map.of("native_tick",s.server.getTickCount(),"actual_remaining_bar",remaining.toShortString(),"requested",next,"after_packet",p.position(),"native_packet_movement_only",true));
                            return;
                        }
                        walkingRoute.clear();
                    }
                }
            }
            boolean blocked=!level.hasChunkAt(feet)||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(offset));
            boolean visibleThreat=!approach&&p.hasLineOfSight(target);
            // After the actual gate is open, incidental stairs farther down
            // the corridor must not interrupt ordinary casts and footwork
            // while the nearest visible opponent is in our combat envelope.
            // The initial two-bar interaction and all reach checks stay intact.
            boolean fightInPassage=corridorCombatProgress&&visibleThreat&&horizontal.lengthSqr()<=12*12;
            if(fightInPassage&&breaking!=null){
                s.report.put("native_job_last_corridor_mining_interruption",Map.of(
                        "native_tick",s.server.getTickCount(),"visible_target",target.getUUID(),
                        "actual_distance",p.distanceTo(target),"block",breaking.toShortString()));
                stopMining(p,"visible_corridor_combat");
            }
            if(!approach&&!fightInPassage&&(!visibleThreat||horizontal.lengthSqr()>=16)){
                // Observe an actual bar through the ordinary eye ray while
                // it is already in the SAME four-block interaction reach.
                // Waiting for a body collision first made the actor mine for
                //499 native ticks while pressed against the hostile gate.
                // Start at normal reach and retain that position instead.
                BlockPos observed=breaking;
                if(observed==null&&openedGateColumn!=null&&level.dimension().equals(openedGateWorld)){
                    for(int height=0;height<2; height++){
                        var remaining=openedGateColumn.above(height);
                        if(!level.hasChunkAt(remaining)||!nativeMiningObstacle(level.getBlockState(remaining))||p.getEyePosition().distanceToSqr(remaining.getCenter())>16)continue;
                        var actual=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),remaining.getCenter(),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(actual.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&actual.getBlockPos().equals(remaining)){observed=remaining;break;}
                    }
                }
                if(observed==null&&direction.lengthSqr()>0){
                    for(var end:List.of(p.getEyePosition().add(direction.scale(4)),p.getEyePosition().add(direction.scale(3.7)).add(0,-1.2,0))){
                        var hit=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),end,
                                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&nativeMiningObstacle(level.getBlockState(hit.getBlockPos()))){
                            observed=hit.getBlockPos();break;
                        }
                    }
                }
                // Preserve eye-height cover during the first bare-hand
                // break. Never switch a live mining action or infer a bar
                // from the one above it without a second actual eye ray.
                if(observed!=null&&breaking==null&&openedGateColumn==null&&s.stage.equals("adopted")
                        &&observed.getY()==p.blockPosition().getY()+1&&level.hasChunkAt(observed)
                        &&level.getBlockState(observed).is(Blocks.IRON_BARS)){
                    var lower=observed.below();
                    if(level.getBlockState(lower).is(Blocks.IRON_BARS)&&p.getEyePosition().distanceToSqr(lower.getCenter())<=16){
                        var ray=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),lower.getCenter(),
                                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                        if(ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&ray.getBlockPos().equals(lower)){
                            s.report.putIfAbsent("native_job_visible_lower_bar_choice",Map.of("native_tick",s.server.getTickCount(),
                                    "upper",observed.toShortString(),"lower",lower.toShortString(),
                                    "eye_distance",p.getEyePosition().distanceTo(lower.getCenter())));
                            observed=lower;
                        }
                    }
                }
                if(observed!=null&&breakNativeBars(p,observed)){
                    s.report.put("native_job_last_ordinary_gate_interaction",Map.of("native_tick",s.server.getTickCount(),"actual_visible_block",observed.toShortString(),
                            "actual_eye_distance",p.getEyePosition().distanceTo(observed.getCenter()),"position",p.position(),"original_native_progress_only",true));
                    return;
                }
            }
            if(visibleThreat){
                stopMining(p);
                if(horizontal.lengthSqr()<64){
                    // Bounded ordinary steering from current perceived bodies,
                    // not teleports, future attack knowledge or mob AI changes.
                    var nearby=level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(12),
                            m->m.isAlive()&&(nativeEnemies.contains(m.getUUID())||chamberEnemies.values().stream().anyMatch(ids->ids.contains(m.getUUID())))&&p.hasLineOfSight(m));
                    check(nearby.size()<=64,"Current native retreat observation remains bounded");
                    var bow=corridorCombatProgress?visibleBow(p,nearby):null;
                    double currentClearance=nearby.stream().mapToDouble(m->m.position().distanceToSqr(p.position())).min().orElse(horizontal.lengthSqr());
                    double best=-Double.MAX_VALUE,selectedClearance=-1;int selectedClearAhead=-1;Vec3 selected=null;
                    for(int i=0;i<16;i++){
                        var candidate=direction.yRot((float)(i*Math.PI/8)).scale(step);var at=p.position().add(candidate);var support=BlockPos.containing(at);
                        if(!level.hasChunkAt(support)||!PowerCombat.isLoadedAndUnobstructed(level,p,p.getBoundingBox().move(candidate))
                                ||!level.getBlockState(support.below()).isFaceSturdy(level,support.below(),net.minecraft.core.Direction.UP))continue;
                        double clearance=nearby.stream().mapToDouble(m->m.position().distanceToSqr(at)).min().orElse(horizontal.lengthSqr());
                        // Actual close combat needs distance from the current
                        // visible group. Capping it at3m and preferring the
                        // old mined-corridor direction steered this ranged
                        // actor into the horde instead of maintaining range.
                        // One clear footstep can still steer this ordinary
                        // ranged driver into the observed corridor corner.
                        // At most two additional bounded current-world body/
                        // floor probes prefer room for subsequent footwork.
                        // They grant NO future movement: every later actual
                        // packet repeats its original native collision check.
                        var heading=candidate.normalize();int clearAhead=0;
                        if(walkable(p,p.position().add(heading.scale(1.5)))){
                            clearAhead=1;if(walkable(p,p.position().add(heading.scale(3))))clearAhead=2;
                        }
                        // With four actual blocks of current visible-body
                        // clearance, prefer advancing through the known open
                        // corridor instead of endlessly orbiting its guards.
                        // Close unsafe space retains the original retreat
                        // score; no unseen route, extra probe or free motion.
                        // A retreat used to collect almost the entire advance
                        // bonus. Only reward actual progress along the passage
                        // and never project straight into an observed guard.
                        double alignment=corridorCombatProgress?heading.dot(passage):0;
                        boolean progressSafe=alignment>=.25&&clearance>=16&&clearAhead>0;
                        if(progressSafe){
                            var ahead=p.position().add(heading.scale(1.5));
                            for(var opponent:nearby)if(opponent.position().distanceToSqr(ahead)<16){
                                progressSafe=false;break;
                            }
                        }
                        double progress=progressSafe?50*alignment:0;
                        if(guardCover&&s.stage.equals("adopted")&&clearAhead>0&&clearance>=currentClearance){
                            var towardCover=firstOpening.getCenter().subtract(corridorForward.scale(4)).subtract(p.position()).multiply(1,0,1);
                            if(towardCover.lengthSqr()>1)progress=50*Math.max(0,heading.dot(towardCover.normalize()));
                        }
                        // Prefer existing cover in the direction of a
                        // walkable step without sacrificing melee clearance.
                        boolean cover=clearAhead>0&&clearance>=currentClearance&&screened(p,bow,p.position().add(heading.scale(1.5)));
                        double score=100*clearAhead+progress+clearance+.01*candidate.dot(direction)+(cover?70:0);
                        if(score>best){best=score;selected=candidate;selectedClearance=clearance;selectedClearAhead=clearAhead;}
                    }
                    if(selected!=null){
                        s.report.put("native_job_last_actual_retreat_choice",Map.of("native_tick",s.server.getTickCount(),"actual_origin",p.position(),"normal_step",selected,
                                "current_nearest_visible_distance_squared",currentClearance,"selected_nearest_visible_distance_squared",selectedClearance,"original_visible_bodies",nearby.size(),
                                "actual_clear_body_floor_waypoints_ahead",selectedClearAhead,"maximum_current_lookahead_probes",32));
                        if(corridorCombatProgress){
                            var actual=Map.of("native_tick",s.server.getTickCount(),"actual_origin",p.position(),"ordinary_step",selected,
                                    "observed_opened_gate",openedGateColumn.toShortString(),"observed_gate_direction",corridorForward,
                                    "current_visible_clearance_squared",currentClearance,"selected_visible_clearance_squared",selectedClearance,
                                    "original_visible_bodies",nearby.size(),"actual_clear_waypoints_ahead",selectedClearAhead,"passage_heading",passage);
                            s.report.putIfAbsent("native_job_first_observed_corridor_combat_progress",actual);
                            s.report.put("native_job_last_observed_corridor_combat_progress",actual);
                        }
                        offset=selected;destination=p.position().add(offset);feet=BlockPos.containing(destination);blocked=false;
                    }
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
            if((blocked||!walkingRoute.isEmpty())&&(!visibleThreat||horizontal.lengthSqr()>=9)&&direction.lengthSqr()>0){
                var waypoint=ordinaryRoute(p,target,observedForward);
                if(waypoint!=null){
                    var toward=waypoint.subtract(p.position());var advance=toward.length()>step?toward.normalize().scale(step):toward;
                    var next=p.position().add(advance);
                    if(walkable(p,next)&&walkable(p,p.position().add(advance.scale(.5)))){
                        stopMining(p,"actual_loaded_collision_route");destination=next;feet=BlockPos.containing(next);blocked=false;
                    }else walkingRoute.clear();
                }
            }else if(visibleThreat&&horizontal.lengthSqr()<9)walkingRoute.clear();
            if(blocked&&!visibleThreat&&direction.lengthSqr()>0){
                var moved=p.getBoundingBox().move(offset);BlockPos obstacle=null;
                for(int y=(int)Math.floor(moved.minY);y<=(int)Math.floor(moved.maxY)&&obstacle==null;y++)for(int x=(int)Math.floor(moved.minX);x<=(int)Math.floor(moved.maxX)&&obstacle==null;x++)for(int z=(int)Math.floor(moved.minZ);z<=(int)Math.floor(moved.maxZ)&&obstacle==null;z++){
                    var at=new BlockPos(x,y,z);if(!level.hasChunkAt(at)||!nativeMiningObstacle(level.getBlockState(at)))continue;
                    for(var shape:level.getBlockState(at).getCollisionShape(level,at).toAabbs())if(shape.move(x,y,z).intersects(moved)){obstacle=at;break;}
                }
                if(obstacle!=null){
                    if(breaking==null&&level.getBlockState(obstacle).is(Blocks.DEEPSLATE_BRICK_STAIRS)){
                        // Align inside the current real walkable cell before
                        // ordinary mining, without straddling two columns.
                        // Same native <=.28 horizontal input and collision/
                        // support checks; no vertical movement or flag change.
                        var cell=p.blockPosition();var center=new Vec3(cell.getX()+.5,p.getY(),cell.getZ()+.5);var toward=center.subtract(p.position());
                        if(toward.lengthSqr()>.01){
                            var advance=toward.length()>step?toward.normalize().scale(step):toward;var at=p.position().add(advance);
                            if(walkable(p,at)&&walkable(p,p.position().add(advance.scale(.5)))){
                                var origin=p.position();p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(at.x,at.y,at.z,yaw,pitch,p.onGround()));
                                s.report.put("native_job_last_original_stair_cell_alignment",Map.of("native_tick",s.server.getTickCount(),"actual_origin",origin,
                                        "actual_current_cell",cell.toShortString(),"actual_blocking_stair",obstacle.toShortString(),"requested",at,"actual_after_packet",p.position(),"maximum_original_step",step));return;
                            }
                        }
                    }
                    var aim=obstacle.getCenter().subtract(p.getEyePosition());yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));pitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
                    breakNativeBars(p,obstacle);
                }
            }
            if(blocked||!level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),net.minecraft.core.Direction.UP))destination=p.position();
            var origin=p.position();
            p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(destination.x,destination.y,destination.z,yaw,pitch,p.onGround()));
            s.report.put("native_job_last_ordinary_walk",Map.of("native_tick",s.server.getTickCount(),"origin",origin,"requested",destination,"after_packet",p.position(),"actual_block_collision",p.serverLevel().getBlockCollisions(p,p.getBoundingBox().deflate(1e-7)).iterator().hasNext(),
                    "original_target",target.getUUID(),"actual_visible_target",visibleThreat,"actual_target_distance",p.distanceTo(target)));
        }
        void finish()throws Exception{if(damage!=null){damage.close();damage=null;}if(manaWatch!=null){manaWatch.close();manaWatch=null;}s.finish();}
    }
    /** Independent four-action physics proof; no additional combat-journey
     * time or exception to native cooldown/resource/collision/control guards. */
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
                String expectedPose=switch(order[index]){
                    case WELL,GRIP->"PULL";
                    case CRUSH->"PRONOUNCE";
                    case REPULSION->"PUSH";
                };
                s.report.put("native_paid_gravity_pose_"+order[index].name(),paidPose(p,"sans_soul_grip",receipts.getFirst().eventId(),expectedPose));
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
    /** Original already-learned personal Shortcut through the actual held input
     * lease. Controlled saved combat fixture only, never earned flight/trial
     * qualification. No native clock/resource reset or direct cast/move. */
    private static final class PrecisionShortcutProof {
        final Scenario s;final int started;final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
        int phase,heldAt,paidAt;double bank,heldBank;Vec3 origin,aim;float yaw,pitch;
        String raw;long revision;NativeCastCommits.Subscription watcher;
        PrecisionShortcutProof(Scenario s){this.s=s;started=s.ticks;}
        void input(int sequence,MonarchInputArbiter.Kind kind,long gesture){
            var p=s.player.p;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(s.player.controls.session(),sequence,9,kind.ordinal(),gesture)));
        }
        void unchanged(Vec3 position,double mana){
            var p=s.player.p;check(p.position().equals(position)&&HunterMana.current(p)==mana&&receipts.isEmpty()
                    &&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,
                    "Opening/cancelling/unopened precision release cannot move, pay or create a native source");
        }
        boolean tick(){
            var p=s.player.p;check(s.ticks-started<40,"Separate initial precision proof keeps its bounded native input window and original overall600tick deadline");
            if(phase==0){
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")>0)return false;
                var pos=p.position();double mana=HunterMana.current(p);
                input(5,MonarchInputArbiter.Kind.COMMIT_PRECISION,3);unchanged(pos,mana);
                input(6,MonarchInputArbiter.Kind.BEGIN_PRECISION,4);unchanged(pos,mana);
                input(7,MonarchInputArbiter.Kind.CANCEL,4);unchanged(pos,mana);
                input(8,MonarchInputArbiter.Kind.COMMIT_PRECISION,4);unchanged(pos,mana);
                s.report.put("precision_unopened_cancelled_release_without_effect",true);
                yaw=p.getYRot();pitch=p.getXRot();aim=new Vec3(p.getX(),ARENA_FEET,p.getZ()+5);
                var delta=aim.subtract(p.getEyePosition());float aimedYaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
                float aimedPitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
                p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),aimedYaw,aimedPitch,p.onGround()));
                s.player.acknowledge();pos=p.position();mana=HunterMana.current(p);
                input(9,MonarchInputArbiter.Kind.BEGIN_PRECISION,5);unchanged(pos,mana);
                heldAt=s.ticks;heldBank=HunterMana.current(p);phase=1;return false;
            }
            if(phase==1){
                if(s.ticks-heldAt==5)input(10,MonarchInputArbiter.Kind.HOLD_HEARTBEAT,5);
                check(receipts.isEmpty()&&HunterMana.current(p)==heldBank&&FamilyConstructs.count(p)==0,"Held precision cannot pay or admit a source before actual release");
                if(s.ticks-heldAt<6)return false;
                origin=p.position();bank=HunterMana.current(p);raw=state(p).Plist;revision=RangedPreferencesStore.read(p).preferences().orElseThrow().revision();
                watcher=NativeCastCommits.observe(p,30,r->{
                    check(r.ability()==PowerCatalog.get().abilities().get("shortcut")&&r.actorId().equals(p.getUUID())&&r.paidAmount()>0
                            &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&p.position().equals(origin),
                            "Original learned native precision payment precedes this same body's displacement");
                    check(bank-HunterMana.current(p)==r.paidAmount()&&AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")>0,
                            "One actual native precision debit and original recovery required");receipts.add(r);
                }).orElseThrow();
                paidAt=s.ticks;input(11,MonarchInputArbiter.Kind.COMMIT_PRECISION,5);phase=2;return false;
            }
            if(receipts.isEmpty()){check(s.ticks-paidAt<10,"Actual held native precision release must commit promptly");return false;}
            if(s.ticks-paidAt<5)return false;
            var destination=p.position();double distance=destination.distanceTo(origin);double horizontal=destination.subtract(origin).horizontalDistance();
            double quick=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")).quickShortcutRange;
            check(receipts.size()==1&&bank-HunterMana.current(p)==receipts.getFirst().paidAmount(),"Exactly one actual precision receipt/debit must survive cleanup");
            check(p.serverLevel()==s.server.overworld()&&horizontal>4&&horizontal<5.2&&Math.abs(horizontal-quick)>1&&destination.distanceToSqr(aim)<.5,
                    "Actual aimed loaded-floor precision destination must differ from ordinary fixed-range quick Shortcut");
            check(PowerCombat.isLoadedAndUnobstructed(p.serverLevel(),p,p.getBoundingBox())
                    &&p.serverLevel().getBlockState(BlockPos.containing(destination).below()).isFaceSturdy(p.serverLevel(),BlockPos.containing(destination).below(),net.minecraft.core.Direction.UP),
                    "Actual native precision body must occupy clear supported terrain in its original world");
            s.report.put("precision_actual_raw_before",raw);s.report.put("precision_actual_raw_after",state(p).Plist);
            s.report.put("precision_actual_settings_before",revision);s.report.put("precision_actual_settings_after",RangedPreferencesStore.read(p).preferences().orElseThrow().revision());
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0
                    &&state(p).Plist.equals(raw)&&RangedPreferencesStore.read(p).preferences().orElseThrow().revision()==revision,
                    "Actual precision cleanup preserves exact raw native skills/settings and releases utility capacity");
            input(11,MonarchInputArbiter.Kind.COMMIT_PRECISION,5);input(12,MonarchInputArbiter.Kind.COMMIT_PRECISION,5);
            check(receipts.size()==1&&bank-HunterMana.current(p)==receipts.getFirst().paidAmount()&&p.position().equals(destination),
                    "Both original sequence replay and fresh-sequence completed-gesture replay cannot fund or move again");
            s.report.put("precision_paid_native_mana",receipts.getFirst().paidAmount());s.report.put("precision_paid_native_debit",bank-HunterMana.current(p));
            s.report.put("precision_actual_displacement",distance);s.report.put("precision_actual_origin",origin);s.report.put("precision_actual_destination",destination);
            s.report.put("precision_actual_aim_point",aim);s.report.put("precision_held_native_ticks",paidAt-heldAt);s.report.put("precision_original_event",receipts.getFirst().eventId().toString());
            s.report.put("precision_actual_aimed_supported_destination",true);s.report.put("precision_exact_custody_capacity_cleanup",true);s.report.put("precision_both_replays_rejected",true);
            watcher.close();p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            s.player.acknowledge();return true;
        }
    }

    /** Original native root/upkeep/custody proof only. Server-side force
     * observations are NOT real client translation or physical hover proof. */
    private static final class LevitationJourney {
        final Scenario s;final ServerPlayer original;final UUID nonce;final String raw;final long initialRevision;
        final List<Map<String,Object>> roots=new ArrayList<>(),motions=new ArrayList<>(),debits=new ArrayList<>();
        final Set<UUID> debitEvents=new HashSet<>();NativeCastCommits.Subscription watcher;
        RangedFlightController source;int ticks,sequence=30000,phase,requestedAt,lastMotionTick=-1,motionInputAt=-1;double dismissMana;boolean observedMotionIntent,observedMotionExpiry,observedNeutralSupport;
        LevitationJourney(Scenario scenario){
            s=scenario;original=s.player.p;nonce=s.player.controls.session();raw=state(original).Plist;
            initialRevision=RangedPreferencesStore.read(original).preferences().orElseThrow().revision();s.custody();
            check(s.master&&s.levitationRequested&&PowerCombat.eligible(original,PowerFamily.SANS),"Explicit controlled original Sans fixture required");
            var ability=PowerCatalog.get().abilities().get("sans_soul_levitation");
            check(HunterSkills.hasLearned(original,ability.name())&&com.huntersandgates.platform.PowerEvolution.canUse(original,ability),"Actual original learned native available levitation root required");
            check(!RangedCombatRuntime.supportsPaidPersonalFlight(original)&&FamilyConstructs.count(original)==0,"No paid personal force entitlement before actual original root payment");
            s.report.put("levitation_native_roots",roots);s.report.put("levitation_native_motions",motions);s.report.put("levitation_native_upkeep",debits);
            s.report.put("levitation_initial",sample());s.report.put("controls_session",nonce.toString());
            watcher=NativeCastCommits.observe(original,180,receipt->{
                check(receipt.actorId().equals(original.getUUID())&&receipt.ability()==ability&&receipt.abilityId().equals("sans_soul_levitation")
                        &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipt.borrowed()&&receipt.paidAmount()>0,
                        "Only the actual original native player-mana utility root may enter this proof");
                check(roots.isEmpty(),"Replay cannot fund a duplicate native utility root");
                roots.add(Map.of("event",receipt.eventId(),"actor",receipt.actorId(),"source_ability",receipt.abilityId(),"actual_paid_mana",receipt.paidAmount(),"native_tick",s.server.getTickCount()));
            }).orElseThrow();
        }
        Map<String,Object> sample(){
            var p=s.player.p;var result=new LinkedHashMap<String,Object>();
            result.put("owner",p.getUUID());result.put("body",System.identityHashCode(p));result.put("native_tick",s.server.getTickCount());result.put("player_tick",p.tickCount);
            result.put("position",p.position());result.put("velocity",p.getDeltaMovement());result.put("mana",HunterMana.current(p));result.put("maximum",HunterMana.maximum(p));
            result.put("sources",FamilyConstructs.count(p));result.put("level",state(p).Level);result.put("job",state(p).JOB);result.put("points",state(p).SkillPoints);
            result.put("learned",state(p).Plist);result.put("revision",RangedPreferencesStore.read(p).preferences().orElseThrow().revision());
            result.put("gravity",p.getGravity());result.put("no_gravity",p.isNoGravity());result.put("no_physics",p.noPhysics);result.put("flying",p.getAbilities().flying);result.put("may_fly",p.mayFly());
            return result;
        }
        void input(MonarchControlPacket.Input request){original.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(request));}
        void motion(RangedFlightInput.Command command){original.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new RangedFlightInputPacket.Input(command)));}

        MonarchControlPacket.Input tap(){long gesture=++sequence;return new MonarchControlPacket.Input(nonce,sequence,10,MonarchInputArbiter.Kind.TAP.ordinal(),gesture);}
        void tick()throws Exception{
            ticks++;check(ticks<180,"Separate native personal utility proof must remain bounded");s.player.acknowledge();var p=s.player.p;
            check(p==original&&s.ready.current(p)&&p.connection.player==p&&nonce.equals(s.player.controls.session()),"Same real current PlayerList body/connection/controls required");
            check(p.isAlive()&&!p.isNoGravity()&&!p.noPhysics&&!p.getAbilities().flying&&!p.mayFly()&&!p.isInvulnerable()
                    &&p.getGravity()>0&&p.getGravity()<=1,"Personal paid force must never grant free flight, altered gravity, collision or immunity flags");
            s.report.put("utility_actual_custody_before_assertion",sample());
            check(state(p).Level==80&&state(p).JOB==0&&state(p).SkillPoints==7&&s.originalRawSkillCustody(raw,state(p).Plist),"Native utility cannot rewrite progression or raw original learned skills");
            if(phase==0){
                var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();double bank=HunterMana.current(p);
                var position=p.position();var velocity=p.getDeltaMovement();
                s.report.put("levitation_motion_no_source_before",sample());
                motion(new RangedFlightInput.Command(nonce,UUID.randomUUID(),1,0,1,true,false));
                s.report.put("levitation_motion_no_source_after",sample());
                check(HunterMana.current(p)==bank&&FamilyConstructs.count(p)==0&&position.equals(p.position())&&velocity.equals(p.getDeltaMovement()),
                        "A steering packet without an original paid source cannot cast, debit, allocate source or move the original body");
                s.report.put("levitation_motion_without_source_rejected",true);

                if(preferences.utility()!=RangedPreferences.Utility.LEVITATION){
                    long gesture=++sequence;input(new MonarchControlPacket.Input(nonce,sequence,10,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),gesture));
                    p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,++sequence,10,gesture,preferences.revision(),RangedWheelFields.UTILITY.ordinal(),RangedPreferences.Utility.LEVITATION.ordinal())));
                    var actual=RangedPreferencesStore.read(p).preferences().orElseThrow();
                    check(actual.utility()==RangedPreferences.Utility.LEVITATION&&actual.revision()==preferences.revision()+1,"Original utility wheel must select exactly one real saved choice");
                    s.report.put("levitation_actual_utility_edits",1);
                }else s.report.put("levitation_actual_utility_edits",0);
                check(HunterMana.current(p)==bank&&FamilyConstructs.count(p)==0,"Settings-only native wheel cannot fund or create personal force");phase=1;return;
            }
            if(phase==1){
                if(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation")>0)return;
                s.report.put("levitation_actual_before_root",sample());
                double bank=HunterMana.current(p);var request=tap();input(request);
                check(roots.size()==1&&bank-HunterMana.current(p)==((Number)roots.getFirst().get("actual_paid_mana")).doubleValue(),"Exact original root debit must follow actual utility tap");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation")>0,"Original native root recovery must remain active");
                double after=HunterMana.current(p);input(request);
                check(roots.size()==1&&HunterMana.current(p)==after&&FamilyConstructs.count(p)==1,"Original input sequence replay cannot toggle, duplicate or debit the funded source");
                s.report.put("levitation_replayed_root_input_rejected",true);s.report.put("levitation_after_root",sample());requestedAt=s.server.getTickCount();phase=2;return;
            }
            if(phase==2){
                var actual=p.serverLevel().getEntitiesOfClass(RangedFlightController.class,p.getBoundingBox().inflate(8),body->body.ownedBy(p)&&body.fundedActive()&&body.leaseValid());
                check(actual.size()==1&&FamilyConstructs.count(p)==1,"One original paid native personal source must remain owned");
                if(source==null)source=actual.getFirst();check(actual.getFirst()==source,"A replacement controller cannot inherit original paid custody");s.report.put("levitation_actual_source_uuid",source.getUUID());
                var motion=source.lastMotion().orElse(null);if(motion==null)return;
                if(motionInputAt<0){
                    double bank=HunterMana.current(p);var position=p.position();var velocity=p.getDeltaMovement();
                    s.report.put("levitation_motion_data_only_before",sample());
                    var command=new RangedFlightInput.Command(nonce,source.getUUID(),1,0,1,true,false);motion(command);
                    var accepted=source.currentAcceptedInput().orElseThrow();
                    check(accepted.sequence()==1&&accepted.receivedTick()==s.server.getTickCount()&&accepted.strafe()==0&&accepted.forward()==1&&accepted.jumping()&&!accepted.descending(),
                            "Original registered native packet must update only this paid source's bounded intent sample");
                    motion(command);motion(new RangedFlightInput.Command(UUID.randomUUID(),source.getUUID(),2,-1,0,false,false));
                    motion(new RangedFlightInput.Command(nonce,UUID.randomUUID(),2,-1,0,false,false));
                    motion(new RangedFlightInput.Command(nonce,source.getUUID(),2,-1,0,false,false));
                    check(source.currentAcceptedInput().orElseThrow().equals(accepted)&&bank==HunterMana.current(p)&&roots.size()==1&&position.equals(p.position())&&velocity.equals(p.getDeltaMovement()),
                            "Replay/wrong original epoch/source and same-native-tick flood cannot replace input or supply an effect/payment");
                    s.report.put("levitation_motion_data_only_after",sample());
                    motionInputAt=s.server.getTickCount();s.report.put("levitation_actual_controlled_motion_command",command);s.report.put("levitation_actual_controlled_motion_accepted",accepted);
                    s.report.put("levitation_original_motion_replay_epoch_rate_rejected",true);return;
                }
                if(motion.input().sequence()==1&&motion.desired().horizontalDistanceSqr()>0&&motion.desired().y>0){
                    observedMotionIntent=true;s.report.putIfAbsent("levitation_actual_controlled_direction_force",motion);
                }
                if(s.server.getTickCount()-motionInputAt>=6&&source.currentAcceptedInput().orElseThrow().equals(RangedFlightInput.NEUTRAL)
                        &&motion.input().equals(RangedFlightInput.NEUTRAL)&&motion.desired().equals(Vec3.ZERO)){
                    observedMotionExpiry=true;s.report.putIfAbsent("levitation_actual_controlled_motion_expiry",motion);
                }

                if(motion.nativeTick()!=lastMotionTick){
                    check(motions.size()<128,"Bounded original native force samples required");
                    var wire=s.player.lastOwnMotionPacket;var sync=motion.ownerSync();
                    check(wire!=null&&wire.getId()==p.getId()&&sync.entityId()==p.getId()
                            &&sync.nativeHurtMarkedBefore()==sync.nativeHurtMarkedAfter()
                            &&Math.abs(sync.wireVelocity().x-motion.actualAfter().x)<=1.0/8000
                            &&Math.abs(sync.wireVelocity().y-motion.actualAfter().y)<=1.0/8000
                            &&Math.abs(sync.wireVelocity().z-motion.actualAfter().z)<=1.0/8000
                            &&new Vec3(wire.getXa(),wire.getYa(),wire.getZa()).equals(sync.wireVelocity()),
                            "Original owner must receive the exact current paid pre-travel native velocity packet without changing hurt synchronization");
                    motions.add(Map.of("motion",motion,"owner",sample(),"actual_owner_wire_velocity",new Vec3(wire.getXa(),wire.getYa(),wire.getZa()),"actual_owner_wire_entity_id",wire.getId()));lastMotionTick=motion.nativeTick();
                    if(motion.desired().equals(Vec3.ZERO)&&motion.actualAfter().equals(Vec3.ZERO)&&motion.input().strafe()==0&&motion.input().forward()==0&&!motion.input().jumping()&&!motion.input().descending()){
                        var support=s.player.lastNeutralSupport;
                        check(support!=null&&support.session().equals(nonce)&&support.owner().equals(p.getUUID())&&support.source().equals(source.getUUID())
                                &&support.world().equals(p.level().dimension().location())&&support.nativeTick()==motion.nativeTick()&&support.paidTicks()>=1&&support.paidTicks()<=2
                                &&Double.compare(support.gravity(),p.getGravity())==0,"Actual current paid neutral force alone must issue its bounded source-specific native client support packet");
                        observedNeutralSupport=true;s.report.put("levitation_original_paid_neutral_support_packet",support);
                    }
                }
                check(motion.work()>0&&motion.work()<=40&&!motion.noGravity()&&!motion.flying()&&!motion.noPhysics()
                        &&RangedCombatRuntime.supportsPaidPersonalFlight(p),"Original current paid workload alone may support the same recent real body");
                for(var debit:source.continuingDebits())if(debitEvents.add(debit.event())){
                    check(debits.size()<32&&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana(),"Original opaque upkeep must be a unique exact positive native debit");
                    debits.add(Map.of("event",debit.event(),"native_tick",debit.nativeTick(),"actual_paid_mana",debit.paidMana(),"before",debit.beforeMana(),"after",debit.afterMana()));
                }
                if(s.server.getTickCount()-requestedAt<26)return;
                check(!debits.isEmpty()&&motions.size()>=20,"Actual later native upkeep and repeated original force observations required");
                check(observedMotionIntent&&observedMotionExpiry,"Actual original controlled steering must affect the paid source then expire on native time; never call it real GLFW/physical proof");
                check(observedNeutralSupport,"Original native connection must receive actual bounded paid neutral support; not physical client hover proof");
                var debit=source.continuingDebits().getLast();var forgery=new RangedFlightController(RangedFlightRegistration.TYPE.get(),p.level());
                check(debit.supports(source,motion.work(),s.server.getTickCount())&&!debit.supports(forgery,motion.work(),s.server.getTickCount())
                        &&!debit.supports(source,41,s.server.getTickCount())&&!debit.supports(source,motion.work(),s.server.getTickCount()+1),"Opaque paid service cannot transfer body, enlarge work or pretend a future native clock");
                s.report.put("levitation_original_service_forgery_rejected",true);s.report.put("levitation_before_dismiss",sample());
                // Controlled native negative query only, after all original
                // real root/upkeep/motion/forgery checks. Move the NONPLAYER
                // anchor briefly beyond its original range, never the owner.
                // A refused lookup cannot retire that actual paid source.
                var anchor=source.position();var bodyPosition=p.position();var bodyVelocity=p.getDeltaMovement();
                double queryMana=HunterMana.current(p);int queryRecovery=AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation");
                try{
                    source.setPos(anchor.add(2,0,0));
                    check(!source.leaseValid()&&!RangedCombatRuntime.supportsPaidPersonalFlight(p),
                            "A transient out-of-range native anchor must still refuse the original support query");
                }finally{source.setPos(anchor);}
                check(!source.isRemoved()&&source.fundedActive()&&source.leaseValid()&&RangedCombatRuntime.supportsPaidPersonalFlight(p)
                        &&HunterMana.current(p)==queryMana&&p.position().equals(bodyPosition)&&p.getDeltaMovement().equals(bodyVelocity)
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation")==queryRecovery&&roots.size()==1,
                        "Restored original native anchor retains the SAME paid source after a rejected read; no owner movement, extra cast/debit/refund or recovery reset");
                s.report.put("levitation_original_transient_anchor_query",Map.of("native_tick",s.server.getTickCount(),"source",source.getUUID(),
                        "original_anchor",anchor,"temporary_anchor",anchor.add(2,0,0),"restored_anchor",source.position(),"actual_native_mana",queryMana,
                        "actual_native_recovery",queryRecovery,"scope","Controlled nonplayer anchor/query negative control only; not a physical client owner movement or hover witness"));
                var position=p.position();var velocity=p.getDeltaMovement();
                int nativeRecovery=AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation");
                double bank=HunterMana.current(p);input(tap());dismissMana=HunterMana.current(p);
                check(position.equals(p.position())&&velocity.equals(p.getDeltaMovement())&&nativeRecovery==AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation"),
                        "Dismissing original paid utility cannot teleport, erase current momentum or reset native recovery");
                s.report.put("levitation_immediate_after_dismiss",sample());s.report.put("levitation_native_recovery_at_dismiss",nativeRecovery);
                check(bank==dismissMana&&source.isRemoved()&&FamilyConstructs.count(p)==0&&!RangedCombatRuntime.supportsPaidPersonalFlight(p),"Actual native utility toggle retires only this original paid source without refund or extra debit");
                requestedAt=s.server.getTickCount();phase=3;return;
            }
            check(source.isRemoved()&&FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().manaDemands().isEmpty()
                    &&!RangedCombatRuntime.supportsPaidPersonalFlight(p)&&HunterMana.current(p)==dismissMana,"Original source cleanup cannot retain demand, force recognition or delayed native debit");
            if(s.server.getTickCount()-requestedAt<3||AbilityCooldowns.remainingTicks(p,"huntersgates","sans_soul_levitation")>0)return;
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().revision()==initialRevision+((Number)s.report.get("levitation_actual_utility_edits")).longValue(),"Only the original acknowledged settings edit changes revision");
            s.report.put("levitation_after_cleanup",sample());s.report.put("levitation_original_cleanup_and_recovery",true);
            var after=sample();s.report.put("levitation_motion_after_cleanup_before",after);
            motion(new RangedFlightInput.Command(nonce,source.getUUID(),3,0,1,true,false));
            s.report.put("levitation_motion_after_cleanup_after",sample());
            check(after.equals(sample())&&roots.size()==1,"Late steering for a removed source cannot recreate, charge or move after original cleanup");
            s.report.put("levitation_original_motion_after_cleanup_rejected",true);
            s.report.put("levitation_no_real_client_or_hover_claim",true);watcher.close();s.finish();
        }
    }

    /** Separate controlled native payment/perception component; not an earned
     * skill/trial certificate or a physical keyboard/combat-damage proof. */
    private static final class EyeJourney {
        final Scenario s;final ServerPlayer owner;final UUID nonce;final String raw;
        final List<NativeCastCommits.Receipt> roots=new ArrayList<>();NativeCastCommits.Subscription watcher;
        RangedEyeController source;int ticks,phase,rootAt,sequence=40000;
        EyeJourney(Scenario s){this.s=s;owner=s.player.p;nonce=s.player.controls.session();raw=state(owner).Plist;
            check(s.eyeRequested&&s.master&&FamilyConstructs.count(owner)==0&&!RangedCombatRuntime.supportsPaidAwakenedEye(owner),"Separate explicit controlled native Eye fixture starts without any source");
            s.report.put("eye_initial",sample());s.report.put("controls_session",nonce.toString());}
        Map<String,Object> sample(){var m=new LinkedHashMap<String,Object>();m.put("owner",owner.getUUID());m.put("body",System.identityHashCode(owner));
            m.put("native_tick",s.server.getTickCount());m.put("player_tick",owner.tickCount);m.put("position",owner.position());m.put("velocity",owner.getDeltaMovement());
            m.put("mana",HunterMana.current(owner));m.put("maximum",HunterMana.maximum(owner));m.put("sources",FamilyConstructs.count(owner));
            m.put("level",state(owner).Level);m.put("job",state(owner).JOB);m.put("points",state(owner).SkillPoints);m.put("learned",state(owner).Plist);
            m.put("revision",RangedPreferencesStore.read(owner).preferences().orElseThrow().revision());m.put("gravity",owner.getGravity());
            m.put("no_gravity",owner.isNoGravity());m.put("no_physics",owner.noPhysics);m.put("flying",owner.getAbilities().flying);m.put("may_fly",owner.mayFly());return m;}
        void input(MonarchControlPacket.Input request){owner.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(request));}
        MonarchControlPacket.Input tap(){int gesture=++sequence;return new MonarchControlPacket.Input(nonce,sequence,10,MonarchInputArbiter.Kind.TAP.ordinal(),gesture);}
        net.minecraft.world.entity.projectile.Arrow rearArrow(){
            var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,owner.serverLevel());var look=owner.getLookAngle();
            arrow.setPos(owner.getEyePosition().subtract(look.scale(6)));arrow.shoot(look.x,look.y,look.z,1.6f,0);
            check(!arrow.isNoGravity()&&!arrow.noPhysics&&!arrow.isSilent()&&!arrow.isInvisible()&&owner.serverLevel().addFreshEntity(arrow),"Original ordinary dry airborne rear arrow fixture required");return arrow;
        }
        RangedThreatObservation.Snapshot observe(){return RangedThreatObservation.capture(owner).snapshot().orElseThrow(()->new AssertionError("Complete current original native perception snapshot required"));}
        void tick()throws Exception{
            ticks++;check(ticks<500,"Separate original native Eye proof must finish within its unchanged native clock budget");s.player.acknowledge();s.custody();
            check(owner==s.player.p&&s.ready.current(owner)&&nonce.equals(s.player.controls.session())&&owner.connection.player==owner&&owner.isAlive()
                    &&!owner.isNoGravity()&&!owner.noPhysics&&!owner.getAbilities().flying&&!owner.mayFly()&&!owner.isInvulnerable()
                    &&state(owner).Level==80&&state(owner).JOB==0&&state(owner).SkillPoints==7&&s.originalRawSkillCustody(raw,state(owner).Plist),"Original current living native Eye owner/progression/raw skill/physics custody required");
            var ability=PowerCatalog.get().abilities().get("sans_karmic_retribution");
            check(HunterSkills.hasLearned(owner,ability.name())&&com.huntersandgates.platform.PowerEvolution.canUse(owner,ability),"Actual original learned qualified native Karma alias required; fixture is not earned learning");
            if(phase==0){
                if(AbilityCooldowns.remainingTicks(owner,"huntersgates",ability.id())>0)return;
                check(RangedPreferencesStore.read(owner).preferences().orElseThrow().utility()==RangedPreferences.Utility.EYE,"Original default Eye choice must persist without a direct preference write");
                owner.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(owner.getX(),owner.getY(),owner.getZ(),0,0,owner.onGround()));
                var before=sample();check(!HunterAbilityRegistry.cast(owner,ability.name())&&before.equals(sample()),"Ordinary passive Karma cast cannot activate the Eye, spend, move or create a source outside explicit utility intent");
                s.report.put("eye_original_passive_cast_rejected",true);
                watcher=NativeCastCommits.observe(owner,100,r->{check(r.ability()==ability&&r.actorId().equals(owner.getUUID())&&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!r.borrowed()&&r.paidAmount()>0&&roots.isEmpty(),"One exact original positive native Eye root receipt required");roots.add(r);}).orElseThrow();
                var arrow=rearArrow();
                try{
                    var passive=observe();check(passive.current(owner)&&passive.trajectories().stream().noneMatch(t->t.originalSource().equals(arrow.getUUID())),"A distant rear native arrow is outside the unchanged passive warning angle");
                    var position=owner.position();var velocity=owner.getDeltaMovement();double bank=HunterMana.current(owner);var request=tap();input(request);
                    var bodies=owner.serverLevel().getEntitiesOfClass(RangedEyeController.class,owner.getBoundingBox().inflate(2),e->e.ownedBy(owner)&&e.fundedActive()&&e.leaseValid());
                    s.report.put("eye_actual_original_admission",Map.of("native_tick",s.server.getTickCount(),"native_root_receipts",roots.size(),"actual_owned_bodies",bodies.size(),
                            "actual_family_sources",FamilyConstructs.count(owner),"native_bank_before",bank,"native_bank_after",HunterMana.current(owner),"actual_position",owner.position(),"actual_velocity",owner.getDeltaMovement()));
                    check(bodies.size()==1&&FamilyConstructs.count(owner)==1&&roots.size()==1&&bank-HunterMana.current(owner)==roots.getFirst().paidAmount()
                            &&RangedCombatRuntime.supportsPaidAwakenedEye(owner)&&RangedCombatRuntime.current(owner).orElseThrow().hud().orElseThrow().eye()
                            &&position.equals(owner.position())&&velocity.equals(owner.getDeltaMovement()),"Explicit original native utility input pays exactly once for one nonmoving original Eye source and actual owner HUD state");source=bodies.getFirst();
                    var paid=observe();check(paid.current(owner)&&!passive.current(owner)&&paid.trajectories().stream().anyMatch(t->t.originalSource().equals(arrow.getUUID())),"Same actual unobscured native rear arrow becomes observed only with the genuine paid Eye; old passive snapshot is stale");
                    s.report.put("eye_actual_rear_arrow",Map.of("native_tick",s.server.getTickCount(),"original_arrow",arrow.getUUID(),"original_arrow_width",arrow.getBbWidth(),"position",arrow.position(),"velocity",arrow.getDeltaMovement(),"owner_position",owner.position(),"owner_look",owner.getLookAngle(),"actual_paid_trajectories",NativeSansEyeTrajectoryEvidence.project(arrow.getUUID(),paid.trajectories()),"scope","Actual native current observation only; authored probe removed after observation without claiming a hit, damage, defeat or earned progress"));
                    double paidBank=HunterMana.current(owner);input(request);check(HunterMana.current(owner)==paidBank&&!source.isRemoved()&&FamilyConstructs.count(owner)==1,"Exact utility replay cannot toggle, duplicate, move or charge the paid Eye");
                    var receipt=roots.getFirst();s.report.put("eye_original_root",Map.of("event",receipt.eventId(),"source_ability",receipt.abilityId(),"actor",receipt.actorId(),"actual_paid_mana",receipt.paidAmount(),"native_tick",s.server.getTickCount(),"bank_before",bank,"bank_after",paidBank));
                    s.report.put("eye_original_source",source.getUUID());s.report.put("eye_after_root",sample());s.report.put("eye_original_replay_rejected",true);rootAt=s.server.getTickCount();phase=1;
                    check(RangedCombatRuntime.current(owner).orElseThrow().manaDemands().stream().anyMatch(d->d.channel()==RangedManaForecast.Channel.EYE
                            &&d.nativePrice()==receipt.paidAmount()&&d.nextInTicks()==20&&d.intervalTicks()==20),"Actual paid Eye enters the shared native spending forecast immediately in its root commit tick");
                    s.report.put("eye_original_immediate_shared_forecast",true);
                }finally{arrow.discard();}return;
            }
            check(!source.isRemoved()&&source.fundedActive()&&source.leaseValid()&&source.ownedBy(owner)&&RangedCombatRuntime.supportsPaidAwakenedEye(owner)&&FamilyConstructs.count(owner)==1,"Same real original paid Eye remains supported");
            if(s.server.getTickCount()-rootAt<26)return;
            var history=source.continuingDebits();check(!history.isEmpty()&&history.stream().allMatch(d->d.paidMana()>0&&d.beforeMana()-d.afterMana()==d.paidMana()),"Actual continuing native Eye debit with exact finite bank change required");
            var last=history.getLast();var forgery=new RangedEyeController(RangedEyeRegistration.TYPE.get(),owner.level());
            check(last.supports(source,s.server.getTickCount())&&!last.supports(forgery,s.server.getTickCount())&&!last.supports(source,s.server.getTickCount()+1),"Opaque original Eye interval cannot transfer source or pretend a future native clock");
            s.report.put("eye_original_upkeep",history.stream().map(d->Map.of("event",d.event(),"source",source.getUUID(),"native_tick",d.nativeTick(),"paid",d.paidMana(),"before",d.beforeMana(),"after",d.afterMana())).toList());
            s.report.put("eye_original_service_forgery_rejected",true);s.report.put("eye_before_dismiss",sample());var arrow=rearArrow();
            try{
                var paid=observe();check(paid.current(owner)&&paid.trajectories().stream().anyMatch(t->t.originalSource().equals(arrow.getUUID())),"Actual paid native rear observation required before genuine source dismissal");
                var position=owner.position();var velocity=owner.getDeltaMovement();double bank=HunterMana.current(owner);int recovery=AbilityCooldowns.remainingTicks(owner,"huntersgates",ability.id());
                input(tap());check(source.isRemoved()&&FamilyConstructs.count(owner)==0&&!RangedCombatRuntime.supportsPaidAwakenedEye(owner)&&!RangedCombatRuntime.current(owner).orElseThrow().hud().orElseThrow().eye()&&!paid.current(owner)
                        &&bank==HunterMana.current(owner)&&recovery==AbilityCooldowns.remainingTicks(owner,"huntersgates",ability.id())&&position.equals(owner.position())&&velocity.equals(owner.getDeltaMovement()),"Ordinary utility tap retires only its paid Eye with no refund, movement or native cooldown reset; old perception snapshot cannot survive");
                var passive=observe();check(passive.current(owner)&&passive.trajectories().stream().noneMatch(t->t.originalSource().equals(arrow.getUUID())),"Actual source retirement restores unchanged passive rear warning exclusion");
            }finally{arrow.discard();}
            s.report.put("eye_after_dismiss",sample());s.report.put("eye_original_cleanup_restores_passive",true);s.report.put("eye_no_earned_or_physical_client_claim",true);watcher.close();s.finish();
        }
    }

    private static final class Scenario {
        final MinecraftServer server;final int startedNativeTick;final Path directory,world;final String run,source,stage,development;final boolean advanced,master;final UUID owner;
        final Map<String,Object> report=new LinkedHashMap<>();
        final List<NativeSkillSerialization> nativeSkillSerializations=new ArrayList<>();
        NativeSkillSerialization nativeJoinSerialization;NativeSkillSample nativeSerializerBefore;int nativeSerializationOverflow;
        private long nativeSkillCallSequence;
        long nextNativeSkillCall(){return nativeSkillCallSequence=Math.incrementExact(nativeSkillCallSequence);}
        boolean originalRawSkillCustody(String baseline,String actual){
            check(nativeSerializationOverflow==0,"Original native serializer observations must remain bounded");
            report.put((meleeRequested?"melee":"utility")+"_original_skill_serializations",List.copyOf(nativeSkillSerializations));
            report.put((meleeRequested?"melee":"utility")+"_original_join_serialization",nativeJoinSerialization);
            var p=player.p;
            for(var tx:nativeSkillSerializations){
                var a=tx.before();var b=tx.after();
                check(tx.originalOwner().equals("net.solocraft.util.JobSkillManager.syncJobSkills")&&a.owner().equals(p.getUUID())&&a.body()==System.identityHashCode(p)
                        &&a.owner().equals(b.owner())&&a.body()==b.body()&&a.world().equals(b.world())&&a.nativeTick()==b.nativeTick()&&a.playerTick()==b.playerTick()
                        &&a.level()==b.level()&&a.job()==b.job()&&a.points()==b.points()&&a.mana()==b.mana()&&a.maximum()==b.maximum()&&a.sources()==b.sources()&&a.revision()==b.revision()
                        &&(a.learned().equals(b.learned())||!b.learned().startsWith(".")&&a.learned().equals("."+b.learned())),
                        "Only an actual original same-body unchanged-custody native formatter may remove its leading sentinel");
            }
            if(actual.equals(baseline))return true;
            var join=nativeJoinSerialization;
            if(join!=null&&join.originalOwner().equals("net.minecraft.server.players.PlayerList.placeNewPlayer")
                    &&join.before().owner().equals(p.getUUID())&&join.before().body()==System.identityHashCode(p)&&join.after().owner().equals(join.before().owner())&&join.after().body()==join.before().body()
                    &&join.before().world().equals(join.after().world())&&join.before().level()==join.after().level()&&join.before().job()==join.after().job()&&join.before().points()==join.after().points()
                    &&join.before().learned().equals(baseline)&&join.after().learned().equals(actual)&&!baseline.startsWith(".")&&actual.equals("."+baseline))return true;
            return !actual.startsWith(".")&&baseline.equals("."+actual)&&nativeSkillSerializations.stream().anyMatch(tx->
                    tx.before().learned().equals(baseline)&&tx.after().learned().equals(actual)&&tx.after().nativeTick()<=server.getTickCount());
        }

        final List<Map<String,Object>> damageTraces=new ArrayList<>();int omittedDamageTraces;
        final List<Map<String,Object>> originalProjectileIncoming=new ArrayList<>();int omittedProjectileIncoming;
        final List<Map<String,Object>> originalGasterTicks=new ArrayList<>();int omittedGasterTicks;
        final List<Map<String,Object>> originalHostileKarmaScopes=new ArrayList<>();int omittedHostileKarmaScopes;
        final List<Map<String,Object>> originalHostileKarmaGains=new ArrayList<>();int omittedHostileKarmaGains,nativeConversionExternalRefusals;boolean probingNativeConversion;
        Player player;RangedPlayerSessions.Ready ready,priorBodyReady;NativeCastCommits.Subscription castWatch;
        FamilyDamageObservations.Subscription damageWatch;
        RangedGasterController gasterSource;
        Zombie titanCollateral;float titanCollateralHealth;boolean titanWideObserved;
        RangedPreferences.Gaster beforeTitanChoice;
        final List<FamilyExecution.PaidDamage> titanCollateralFacts=new ArrayList<>();
        GravityJourney gravityJourney;
        final boolean gravityRequested=Boolean.getBoolean("huntersgates.sansGravityJourney");
        final boolean learningRequested=Boolean.getBoolean("huntersgates.sansLearningJourney");
        final boolean jobRequested=Boolean.getBoolean("huntersgates.sansNativeJobJourney");
        final boolean meleeRequested=Boolean.getBoolean("huntersgates.sansMeleeJourney");MeleeJourney meleeJourney;
        JobJourney jobJourney;
        final boolean levitationRequested=Boolean.getBoolean("huntersgates.sansLevitationJourney");LevitationJourney levitationJourney;
        final boolean eyeRequested=Boolean.getBoolean("huntersgates.sansAwakenedEyeJourney");EyeJourney eyeJourney;
        Lifecycle lifecycle;
        final boolean lifecycleRequested=Boolean.getBoolean("huntersgates.sansGasterLifecycle");
        boolean retainedPlanningObserved;
        PrecisionShortcutProof precisionShortcut;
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
        int shortcutAt,shortcutQueuedAt;double shortcutBeforeMana;net.minecraft.world.phys.Vec3 shortcutOrigin;net.minecraft.server.level.ServerLevel shortcutWorld;
        final List<NativeCastCommits.Receipt> shortcutReceipts=new ArrayList<>();boolean shortcutReplaySent,shortcutObservedBeforeMove;
        Zombie target;int ticks,readyAt,castAt,respawnAt,castServerTick,requestedAt,settingsAt;float originalHealth;double beforeMana;long wheelRevision;
        String learned,archive;boolean pendingObserved,finished;
        Map<String,Object> seedSkillSerialization;
        final boolean association=!System.getProperty("huntersgates.judgment.player","").isBlank();
        boolean station,respawned;
        JudgmentDevelopment.Qualification beforeDeath;
        int awakeAt;
        void associationTick()throws Exception{
            if(ticks==1){
                var file=world.resolve("playerdata").resolve(owner+".dat");
                check(Files.exists(file)!=stage.equals("seed"),"Fresh character only on first process");
                player=new Player(server,owner);
                player.join();
                player.p.teleportTo(.5,ARENA_FEET,.5);
            }
            player.acknowledge();
            var p=player.p;
            if(ticks<8)return;
            if(stage.equals("seed")&&!station){
                check(!HunterClassRegistry.isAwakened(p)&&PowerProfiles.family(p).isEmpty()&&state(p).JOB==0,"Unmodified unawakened player required");
                check(JudgmentAwakening.selected(p)&&JudgmentAwakening.available(p),"Association option must be effective before the evaluation");
                check(PowerPolicyServer.acquireInitial(server,com.huntersandgates.policy.PowerHolder.player(owner)).isEmpty(),
                        "Choosing a power cannot assign it before the real evaluation");
                var pos=new net.minecraft.core.BlockPos(2,ARENA_FEET,0);
                p.serverLevel().setBlockAndUpdate(pos,net.solocraft.init.SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get().defaultBlockState());
                net.solocraft.procedures.RankEvaluatorOnBlockRightClickedProcedure.execute(p.level(),2,ARENA_FEET,0,p);
                station=true;report.put("initial_station",true);
            }
            var root=p.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
            if(stage.equals("seed")&&!root.getBoolean("InitialComplete")){
                var session=root.getCompound("Session");
                check(session.hasUUID("Id"),"Native evaluator must open a session");
                var phase=net.solocraft.util.HunterEvaluationRules.Phase.fromId(session.getInt("Phase"));
                report.put("last_phase",phase.name());
                if(phase==net.solocraft.util.HunterEvaluationRules.Phase.CONTACT&&session.getLong("Deadline")<=0)
                    net.solocraft.util.HunterEvaluationManager.handleAction(p,session.getUUID("Id"),net.solocraft.util.HunterEvaluationRules.Action.BEGIN_CONTACT);
                if(phase==net.solocraft.util.HunterEvaluationRules.Phase.DECISION)
                    net.solocraft.util.HunterEvaluationManager.handleAction(p,session.getUUID("Id"),net.solocraft.util.HunterEvaluationRules.Action.ACCEPT_RESULT);
                return;
            }
            check(root.getBoolean("InitialComplete")&&JudgmentAwakening.awakened(p),"Association identity and native owner must agree");
            if(awakeAt==0){
                awakeAt=ticks;
                if(stage.equals("seed")){
                    check(player.feedback.contains(JudgmentAwakening.REPORT),"Original report must reach the owner");
                    report.put("report_received",true);
                    var session=root.getCompound("Session");
                    net.solocraft.util.HunterEvaluationManager.handleAction(p,session.getUUID("Id"),net.solocraft.util.HunterEvaluationRules.Action.ACKNOWLEDGE);
                }
            }
            if(ticks-awakeAt<45||RangedPlayerSessions.ready(p).isEmpty())return;
            var starters=List.of("gaster_blaster","bone_barrage","shortcut","sans_emergency_shortcut","sans_soul_grip");
            if(!starters.stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())))return;
            if(stage.equals("seed")){
                check(JudgmentControl.mode(p)==JudgmentControl.Mode.AUTOMATIC && !JudgmentControl.revealed(p),"Private initial status");
                check(JudgmentControl.select(p,JudgmentControl.Mode.CONCEALED)==1,"Select concealment");
            }
            // Combat deliberately changes mode after the reopened owner has proved persistence.
            var expectedMode=stage.equals("reopened")&&target!=null
                    ?JudgmentControl.Mode.AUTOMATIC:JudgmentControl.Mode.CONCEALED;
            check(JudgmentControl.mode(p)==expectedMode&&!JudgmentControl.revealed(p),
                    "Private mode must survive death and reload until explicitly changed");
            if(expectedMode==JudgmentControl.Mode.CONCEALED)report.put("concealment_confirmed",true);
            else report.put("automatic_confirmed",true);
            var bonus=com.huntersandgates.families.sans.SansPassiveRules.stage(p);
            check(bonus.health()>0&&bonus.mana()>0&&bonus.regeneration()>0,"Native starter passives");
            check(!HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get("sans_authority").name())
                    &&!RangedSovereignResistance.active(p)&&JudgmentDevelopment.current(p)==RangedDevelopmentLimits.BEGINNER,
                    "A new Association character cannot inherit Monarch powers");
            check(state(p).HunterRank==1&&!net.solocraft.util.JobChangeQuestManager.isFinished(p)
                &&net.solocraft.util.JobChangeQuestManager.advancementPoints(p)==0&&!RangedJobTrial.certified(p),"Provisional rank without Job Change or trial credit");
            check(!com.huntersandgates.policy.PowerSelection.baseEligible(PowerPolicyServer.policy(server),PowerCatalog.get(),"sans",true),"No NPC draw");
            if(stage.equals("adopted")&&!respawned){
                beforeDeath=JudgmentDevelopment.qualification(p).orElseThrow();
                check(beforeDeath.current(p),"Living owner must hold the original receipt");
                p.kill();player.respawn();
                check(!beforeDeath.current(player.p)&&!beforeDeath.current(p),"Dead-body eligibility cannot transfer");
                respawned=true;awakeAt=ticks;report.put("respawned",true);return;
            }
            report.put("npc_rejected",true);report.put("starter_count",starters.size());report.put("rank",state(p).HunterRank);
            report.put("quest_points",net.solocraft.util.JobChangeQuestManager.advancementPoints(p));
            report.put("quest_finished",net.solocraft.util.JobChangeQuestManager.isFinished(p));
            report.put("receipt",PowerPolicyServer.judgmentReceipt(p).toString());
            var proof=JudgmentDevelopment.qualification(p).orElseThrow();
            check(proof.current(p)&&proof.title()==com.huntersandgates.families.sans.JudgmentTrialRules.Stage.SOUL_WARDEN,
                    "Only current receipt qualifies the new character");
            var history=PowerPolicyServer.judgmentHistory(p);
            JudgmentDevelopment.cleared(p,UUID.randomUUID(),6,true);
            check(history.equals(PowerPolicyServer.judgmentHistory(p)),"An artificial Gate clear is powerless");
            if(stage.equals("reopened")&&!associationCombat(p))return;
            if(stage.equals("seed")){
                var placed=new BlockPos(2,ARENA_FEET,0);
                check(station&&p.serverLevel().getBlockState(placed).is(net.solocraft.init.SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get()),
                        "Only the temporary evaluation station can be removed");
                check(p.serverLevel().removeBlock(placed,false)&&p.serverLevel().isEmptyBlock(placed),"Restore original disposable arena air");
                report.put("station_removed",true);
            }
            learned=state(p).Plist;finish();
        }
        private final List<String> additionalStarters=List.of("bone_barrage","sans_soul_grip","shortcut");
        private int starterIndex=-1,starterAt,starterPaid;
        private final List<Map<String,Object>> starterBarrageTrace=new ArrayList<>();
        private Vec3 lastBarragePosition;
        private int aimedTicks;
        private boolean barrageRequested;
        private boolean observeBarrageApproach(ServerPlayer p,int age){
            Vec3 here=target.position(),offset=here.subtract(p.position());
            Vec3 step=lastBarragePosition==null?Vec3.ZERO:here.subtract(lastBarragePosition);
            lastBarragePosition=here;
            double distance=offset.horizontalDistance();
            double lateral=Math.abs(offset.x*step.z-offset.z*step.x)/Math.max(.001,distance);
            boolean clear=target.isAlive()&&!target.isNoAi()&&target.getTarget()==p&&p.hasLineOfSight(target);
            // A live hostile can stand its ground before its first path update.
            // A stationary target in sight is also a clear shot.
            boolean steady=step.horizontalDistanceSqr()<1e-6||offset.x*step.x+offset.z*step.z<0;
            aimedTicks=clear&&steady&&lateral<.015?aimedTicks+1:0;
            var frames=p.serverLevel().getEntitiesOfClass(RangedBoneController.class,p.getBoundingBox().inflate(4),s->s.ownedBy(p))
                    .stream().flatMap(s->s.frame().stream()).toList();
            starterBarrageTrace.add(Map.of("age",age,"position",here,"step",step,"health",target.getHealth(),
                    "lateral",lateral,"clear",clear,"aimed_ticks",aimedTicks,"frames",frames));
            // Fire once at a clear live target. A locked volley can
            // legitimately miss a sidestep. Do not steer the AI or the bones.
            // The spawn sample has no velocity history. Observe a full
            // Standard windup of actual motion before trusting the lane.
            // This consumes the original 70-tick window, including spawn.
            if(barrageRequested||age<=RangedBoneProgram.Kind.STANDARD.charge
                    ||aimedTicks<3||distance>12||distance<3)return false;
            barrageRequested=true;report.put("starter_barrage_aim_age",age);return true;
        }
        private final Map<Integer,net.minecraft.world.item.ItemStack> originalInventory=new LinkedHashMap<>();
        private void selectEmptySlot(ServerPlayer p) {
            var inventory=p.getInventory();int empty=-1;
            for(int slot=0;slot<inventory.getContainerSize();slot++){
                var stack=inventory.getItem(slot);
                if(!stack.isEmpty())originalInventory.put(slot,stack.copy());
                else if(slot<9&&empty<0)empty=slot;
            }
            check(empty>=0,"Unarmed trial requires an actual free hotbar slot");
            p.connection.handleSetCarriedItem(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(empty));
            check(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"Select empty slot without deleting the starter rewards");
            report.put("unarmed_slot",empty);
            report.put("original_inventory",originalInventory.values().stream()
                    .map(stack->net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()).toList());
        }
        private net.minecraft.world.phys.Vec3 starterOrigin;
        private boolean starterEffective;
        private boolean additionalCombat(ServerPlayer p) {
            // Each cast waits for the preceding source to retire. Never refill the
            // player, change attributes, edit a cooldown, or award a skill here.
            if(starterIndex==additionalStarters.size()){
                if(FamilyConstructs.count(p)!=0||RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()!=0)return false;
                var first=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow()
                        .families().get("sans").evidence().get("judgment_contact");
                report.put("useful_starter_outcomes",first.outcomes());
                check(first.outcomes()==4 && first.encounters().size()==1 && first.targets().size()==4,
                        "Four distinct credited starter contacts in one encounter cannot complete mastery");
                originalInventory.forEach((slot,stack)->check(net.minecraft.world.item.ItemStack.matches(stack,p.getInventory().getItem(slot)),
                        "Original Association reward must remain in its slot"));
                report.put("original_inventory_preserved",true);
                report.put("starter_cleanup",true);
                return true;
            }
            String id=additionalStarters.get(starterIndex);
            if(starterAt==0){
                if(ticks-requestedAt<25||FamilyConstructs.count(p)!=0||HunterMana.current(p)<HunterMana.maximum(p)*.5)return false;
                check(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"Unarmed starter required");
                p.setXRot(0);p.setYRot(0);player.acknowledge();
                target=new Zombie(EntityType.ZOMBIE,server.overworld());
                target.setPos(p.getX(),ARENA_FEET,p.getZ()+11);
                check(server.overworld().addFreshEntity(target),"Fresh original hostile required");
                target.setTarget(p);originalHealth=target.getHealth();starterAt=ticks;
                starterPaid=0;starterEffective=false;starterOrigin=p.position();
                report.put("starter_attempt",id);
                return false;
            }
            int age=ticks-starterAt;
            check(age<70,"Beginner effect missing for "+id);
            boolean barrage=id.equals("bone_barrage");
            if(barrage&&age==1)report.put("starter_barrage_trace",starterBarrageTrace);
            if(barrage?observeBarrageApproach(p,age):age==3){
                beforeMana=HunterMana.current(p);
                var ability=PowerCatalog.get().abilities().get(id);
                castWatch=NativeCastCommits.observe(p,80,r->{
                    check(r.ability()==ability&&r.actorId().equals(owner)&&r.paidAmount()>0&&!r.borrowed()
                            &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&starterPaid==0,"One real starter debit "+id);
                    starterPaid=r.paidAmount();
                    check(beforeMana-HunterMana.current(p)==starterPaid&&AbilityCooldowns.remainingTicks(p,"huntersgates",id)>0,
                            "Exact native mana and cooldown required for "+id);
                    report.put(id+"_paid",starterPaid);
                }).orElseThrow();
                HunterAbilityRegistry.cast(p,ability.name());
                return false;
            }
            if(age<4||starterPaid==0)return false;
            if(id.equals("bone_barrage")&&target.getHealth()<originalHealth){
                var marks=PowerPolicyServer.judgmentHistory(p).getCompound("karma");
                starterEffective=marks.hasUUID(target.getUUID().toString());
                report.put("starter_bone_damage",originalHealth-target.getHealth());
            }
            if(id.equals("sans_soul_grip")){
                for(var controller:p.serverLevel().getEntitiesOfClass(RangedGravityController.class,p.getBoundingBox().inflate(6),c->c.ownedBy(p)))
                    for(var effect:controller.observations())
                        if(effect.id().equals(target.getUUID())&&effect.impulses()>0&&effect.actualDirectionalMotionObserved()){
                            starterEffective=true;report.put("starter_blue_impulses",effect.impulses());
                        }
            }
            if(id.equals("shortcut")&&p.position().distanceToSqr(starterOrigin)>=4){
                starterEffective=true;report.put("starter_shortcut_distance",p.position().distanceTo(starterOrigin));
            }
            if(!starterEffective)return false;
            castWatch.close();target.discard();starterIndex++;starterAt=0;requestedAt=ticks;
            return false;
        }
        boolean associationCombat(ServerPlayer p){
            if(starterIndex>=0)return additionalCombat(p);
            if(player.controls==null||player.controls.status()!=MonarchControlStatePacket.Status.READY)return false;
            if(target==null){
                selectEmptySlot(p);
                check(JudgmentControl.select(p,JudgmentControl.Mode.AUTOMATIC)==1,"Restore automatic paid selection");
                p.teleportTo(.5,ARENA_FEET,.5);p.setXRot(0);p.setYRot(0);player.acknowledge();
                target=new Zombie(EntityType.ZOMBIE,server.overworld());
                target.setPos(.5,ARENA_FEET,11.5);
                check(server.overworld().addFreshEntity(target),"An original hostile must join");
                target.setTarget(p);originalHealth=target.getHealth();requestedAt=ticks;
                var untouched=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow();
                com.huntersandgates.progression.PowerMasteryEvents.control(p,target,"sans_soul_grip",true);
                check(untouched.equals(com.huntersandgates.progression.PowerProgression.get(p).orElseThrow()),
                        "A copied control event without a real controller must give no mastery");
                report.put("copied_control_rejected",true);
                report.put("native_start_mana",HunterMana.current(p));
                report.put("native_start_maximum",HunterMana.maximum(p));
                report.put("native_start_level",state(p).Level);
                report.put("native_start_system",state(p).Player);
                return false;
            }
            if(ticks-requestedAt==3){
                var ability=PowerCatalog.get().abilities().get("gaster_blaster");
                check(p.getMainHandItem().isEmpty(),"Starter cast requires no weapon");
                beforeMana=HunterMana.current(p);
                castWatch=NativeCastCommits.observe(p,60,r->{
                    check(r.ability()==ability&&r.actorId().equals(owner)&&r.paidAmount()>0&&!r.borrowed()
                            &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&castAt==0,"One real Gaster debit required");
                    castAt=ticks;report.put("native_cast_cost",r.paidAmount());
                    check(AbilityCooldowns.remainingTicks(p,"huntersgates","gaster_blaster")>0,"Original Gaster cooldown");
                }).orElseThrow();
                HunterAbilityRegistry.cast(p,ability.name());
                return false;
            }
            check(ticks-requestedAt<60,"First paid Gaster must damage the hostile and earn natural mastery");
            if(castAt==0||target.getHealth()>=originalHealth)return false;
            var portfolio=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow();
            var progress=portfolio.families().get("sans").evidence().get("judgment_contact");
            if(progress==null || !progress.targets().contains(target.getUUID()))return false;
            check(com.huntersandgates.policy.PowerPolicyServer.judgmentHistory(p).getCompound("karma").hasUUID(target.getUUID().toString()),
                    "Positive Karma must be confirmed against the same actual hostile");
            report.put("native_hit_loss",originalHealth-target.getHealth());
            report.put("starter_mastery_outcomes",progress.outcomes());
            castWatch.close();target.discard();starterIndex=0;requestedAt=ticks;return false;
        }
        Scenario(MinecraftServer server)throws Exception{
            this.server=server;startedNativeTick=server.getTickCount();directory=FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();world=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            run=System.getProperty("huntersgates.sansRangedJourneyRun","");source=System.getProperty("huntersgates.sansRangedJourneySource","");stage=System.getProperty("huntersgates.sansRangedJourneyStage","");
            development=System.getProperty("huntersgates.sansRangedJourneyDevelopment","beginner");check(List.of("beginner","advanced","master").contains(development),"Explicit controlled development fixture required");advanced=development.equals("advanced");master=development.equals("master");
            check(master==(levitationRequested||eyeRequested),"Controlled Master fixture is exclusive to separate personal Sans utility profiles");
            check(UUID.fromString(run).toString().equals(run)&&source.matches("[0-9a-f]{40}")&&List.of("seed","adopted","reopened").contains(stage),"Exact native Sans run/source/stage required");
            check(world.getParent().equals(directory)&&world.getFileName().toString().equals("native-world")&&Files.readString(directory.resolve("sans-ranged-journey.marker")).trim().equals(run),"Only this explicitly marked new disposable world is in scope");
            check(!Boolean.getBoolean("huntersgates.workshopRestart")&&!Boolean.getBoolean("huntersgates.progressionJourney"),"Other native scenarios must remain inactive");
            owner=UUID.nameUUIDFromBytes(("HG-Sans-disk-"+run).getBytes(StandardCharsets.UTF_8));
            check((lifecycleRequested?1:0)+(gravityRequested?1:0)+(learningRequested?1:0)+(jobRequested?1:0)+(levitationRequested?1:0)+(eyeRequested?1:0)<=1,"One separate native scenario at a time");
            check(!learningRequested||!advanced,"Learning journey uses ordinary Beginner mastery only");
            check(!jobRequested||!advanced,"Actual native Job Change uses no seeded earned mastery");
            check(!gravityRequested||advanced,"Separate gravity requires controlled Advanced native seed");
            check(!lifecycleRequested||advanced,"Separate lifecycle fixture requires its original controlled Advanced native seed");
            report.put("qualification_scenario",association?"association":eyeRequested?"eye":levitationRequested?"levitation":meleeRequested?"melee":jobRequested?"native-job":learningRequested?"learning":gravityRequested?"gravity":lifecycleRequested?"lifecycle":"combat");
            report.put("original_native_target_damage_traces",damageTraces);
            report.put("original_job_projectile_incoming_before_conversion",originalProjectileIncoming);
            report.put("original_job_gaster_controller_tick_observations",originalGasterTicks);
            report.put("original_hostile_karma_scope_observations",originalHostileKarmaScopes);
            report.put("original_hostile_karma_gain_observations",originalHostileKarmaGains);
            report.put("schema",1);report.put("run",run);report.put("source",source);report.put("stage",stage);report.put("owner",owner.toString());
            report.put("pid",ProcessHandle.current().pid());report.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("world",world.toString());report.put("boot_time",server.overworld().getGameTime());report.put("os",System.getProperty("os.name"));
            report.put("development",development);report.put("controlled_mastery_fixture",advanced||master);
            report.put("scope","Controlled native Sans migration, original saved custody and paid source proof. Advanced variant seeds explicit level50/advanced mastery only in its fresh seed process; NOT earned mastery, Job Change, Authority, trials, rendered or full redesign acceptance.");
            if(levitationRequested)report.put("scope","Controlled fresh native level80/Expert personal Sans utility fixture, not earned progression, Job, Authority, trial, real-client input or physical hover proof. Actual native root/opaque upkeep/controller/cleanup only; original server connection ticks the player.");
            if(eyeRequested)report.put("scope","Separate controlled fresh level80/Expert original learned Karma fixture for paid awakened Eye only. Actual native mana/cooldown/source/replay/upkeep and original rear arrow perception; never earned learning/mastery/Job/Authority, actual hostile damage or real-client Eye acceptance.");
            if(jobRequested)report.put("scope","Controlled fresh native class/XP/resource seed uses original level/automatic stat awards and original point investment. Actual normal learning, original native quest and earned chambers/claim must be proven separately; no earned initial level40/mastery history or later Authority/rendered/full Sans acceptance is claimed.");
            if(association){
                report.put("scope","New native Association character, ownership and disk lifecycle. No level, class, mana, skill or job fixture.");
                check(PowerPolicyServer.healthy(server)&&PowerPolicyServer.sharedProgressionVersion(server)==1&&PowerPolicyServer.sansRangedVersion(server)==1,"New exclusive world must start on the ranged profile");
            }else check(PowerPolicyServer.healthy(server)&&PowerPolicyServer.sharedProgressionVersion(server)==(stage.equals("seed")?0:1)&&PowerPolicyServer.sansRangedVersion(server)==(stage.equals("seed")?0:1),"Original world must be adopted only by the offline helper between processes");
            prepareArena(server.overworld());report.put("native_source_arena_real_enclosure",true);report.put("native_source_arena_feet_y",ARENA_FEET);
            server.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            server.overworld().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true,server);
            server.overworld().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);server.overworld().setDayTime(18000);
        }
        void custody(){
            var p=player.p;var item=p.getInventory().getItem(0);var marker=item.get(DataComponents.CUSTOM_DATA);
            check(item.is(Items.IRON_SWORD)&&item.getDamageValue()==37&&marker!=null&&marker.copyTag().getUUID("original").equals(owner),"Exact original native item custody must survive");
            if(!jobRequested)check(state(p).JOB==0&&state(p).SkillPoints==7&&state(p).HunterRank==0,"No native job, rank or skill points are granted by migration");
            else check(Double.isFinite(state(p).SkillPoints)&&state(p).SkillPoints>=0&&(state(p).JOB==0||net.solocraft.api.vessel.VesselRegistry.of(p).orElse(null)==com.huntersandgates.families.sans.JudgmentNativeAccess.definition()),"Only the actual original native quest/selection owners can advance this native Job Change actor");
            if(levitationRequested||meleeRequested||eyeRequested)check(originalRawSkillCustody(learned,state(p).Plist),"Raw custody requires exact original load/join/formatter evidence; never normalize or rewrite native skills");
            else if(!learningRequested&&!jobRequested)check(learned.equals(state(p).Plist),"Migration/reopen/death must preserve the exact original native learned list");
            else {
                var before=java.util.Arrays.stream(learned.split("[.,]" )).filter(n->!n.isBlank()).collect(java.util.stream.Collectors.toSet());
                var after=new java.util.HashSet<>(HunterSkills.learned(p));
                check(after.containsAll(before),"Ordinary learning must preserve every original native learned skill");
                boolean claimed=jobRequested&&stage.equals("reopened")&&RangedJobTrial.completedAfterClaim(p)&&RangedSovereignResistance.active(p);
                check(after.stream().allMatch(n->jobRequested&&before.contains(n)
                        ||claimed&&PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.MANIFESTATION.canonicalRoot).name().equals(n)
                        ||List.of("bone_barrage","gaster_blaster","shortcut","sans_soul_grip","sans_emergency_shortcut").stream().map(id->PowerCatalog.get().abilities().get(id).name()).anyMatch(n::equals)),
                        "Preserve every original skill and allow only the five baseline roots plus canonical Manifestation after the verified native claim");
            }
        }
        void tick()throws Exception{
            ticks++;check(ticks<600,"Bounded actual native Sans journey timed out");
            if(association){associationTick();return;}
            if(ticks==1){
                player=new Player(server,owner);var p=player.p;var file=world.resolve("playerdata").resolve(owner+".dat");
                if(stage.equals("seed")){
                    check(!Files.exists(file),"Never seed an existing actor");check(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER),"Controlled native class fixture");PowerProfiles.assignForTest(p,PowerFamily.SANS);
                    var s=state(p);s.Player=true;s.Level=jobRequested?40:master?80:advanced?50:10;s.prevLevel=s.Level;s.Intelligence=100;s.Mana=jobRequested?10000:(advanced||master)?10000:1000;s.MP=jobRequested?8000:(advanced||master)?5000:800;s.SkillPoints=7;s.JOB=0;s.HunterRank=0;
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
                    if(master){
                        var portfolio=com.huntersandgates.progression.PowerProgression.get(p).orElseThrow();
                        var fixture=com.huntersandgates.progression.FamilyProgress.BEGINNER.preserveLegacy(com.huntersandgates.policy.PowerMastery.EXPERT,List.of());
                        check(com.huntersandgates.progression.PowerProgression.updatePlayer(p,portfolio.revision(),portfolio.progress("sans",fixture)),"Explicit fresh controlled Expert fixture; never earned Authority");
                        // Freeze the new canonical Expert learning in the
                        // fresh controlled utility seed BEFORE raw custody is
                        // recorded. Otherwise its ordinary periodic learning
                        // would correctly change a later immutable baseline.
                        // This is not earned learning/mastery qualification.
                        HunterSkills.learn(p,PowerCatalog.get().abilities().get("sans_karmic_retribution").name());
                        if(levitationRequested)HunterSkills.learn(p,PowerCatalog.get().abilities().get("sans_soul_levitation").name());
                    }
                    if(meleeRequested||levitationRequested||eyeRequested){
                        // Both original native APIs own valid serializations:
                        // HunterSkills writes a leading '.', native job-skill
                        // synchronization removes it every40ticks. Observe
                        // this FRESH seed's original serializer separately
                        // from the subsequent native login/save snapshots.
                        var skillsBefore=List.copyOf(HunterSkills.learned(p));var formatBefore=s.Plist;
                        var resourcesBefore=Map.of("level",s.Level,"points",s.SkillPoints,"job",s.JOB,"mp",s.MP,"maximum",HunterMana.maximum(p));
                        net.solocraft.util.JobSkillManager.syncJobSkills(p);
                        var skillsAfter=List.copyOf(HunterSkills.learned(p));
                        var resourcesAfter=Map.of("level",s.Level,"points",s.SkillPoints,"job",s.JOB,"mp",s.MP,"maximum",HunterMana.maximum(p));
                        seedSkillSerialization=new LinkedHashMap<>(Map.of("original_owner","JobSkillManager.syncJobSkills","before_format",formatBefore,"after_format",s.Plist,
                                "before_skills",skillsBefore,"after_skills",skillsAfter,"before_resources",resourcesBefore,"after_resources",resourcesAfter));
                        report.put("native_seed_skill_canonicalization",seedSkillSerialization);
                        check(skillsBefore.equals(skillsAfter)&&resourcesBefore.equals(resourcesAfter)&&formatBefore.equals("."+s.Plist),
                                "Original native seed job-skill serializer may remove ONLY its formatting sentinel, with no skill or resource grant");
                    }
                    var item=new ItemStack(Items.IRON_SWORD);item.setDamageValue(37);var marker=new CompoundTag();marker.putUUID("original",owner);item.set(DataComponents.CUSTOM_DATA,CustomData.of(marker));p.getInventory().setItem(0,item);
                    CooldownManager.set(p,"mana_refresh",12000);storage(server).save(p);
                }else check(Files.isRegularFile(file)&&server.getPlayerList().load(p).isPresent(),"Original native playerdata must load");
                learned=state(p).Plist;report.put("raw_loaded_mana",state(p).MP);report.put("raw_loaded_journal",journal(p).toString());
                if(levitationRequested||meleeRequested||eyeRequested)report.put((meleeRequested?"melee":"utility")+"_native_before_join",nativeSkillSample(player.p));
                custody();player.join();if(!jobRequested&&!meleeRequested&&!levitationRequested&&!eyeRequested)player.p.setNoGravity(true);
                if(stage.equals("seed"))learned=state(player.p).Plist;
                if(stage.equals("seed")){
                    if(meleeRequested||levitationRequested||eyeRequested){seedSkillSerialization.put("post_join_format",learned);seedSkillSerialization.put("post_join_skills",List.copyOf(HunterSkills.learned(player.p)));}
                    if(learningRequested){report.put("learning_before",learned);report.put("learning_after",state(player.p).Plist);report.put("learning_seed_uses_original_owner_only",true);}
                    check(RangedPlayerSessions.ready(player.p).isEmpty()&&PowerCombat.familyAdmissionOpen(player.p,PowerFamily.SANS),"A legacy native actor must not adopt itself");return;
                }
                check(RangedPlayerSessions.ready(player.p).isEmpty(),"Saved metadata must not immediately grant fresh body readiness");pendingObserved=true;
                check(!PowerCombat.familyAdmissionOpen(player.p,PowerFamily.SANS),"Native Sans admission stays paused during original custody settlement");
                double before=HunterMana.current(player.p);check(!HunterAbilityRegistry.cast(player.p,PowerCatalog.get().abilities().get("gaster_blaster").name())&&HunterMana.current(player.p)==before,"A pending actor cannot execute or pay for old/new Sans");
            }
            player.acknowledge();
            if(stage.equals("seed")){
                if(player.p.tickCount-player.playerTicksAtJoin<2)return;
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
            if(eyeRequested){if(player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY)eyeJourney=new EyeJourney(this);return;}
            if(levitationRequested){if(player.controls!=null&&player.controls.status()==MonarchControlStatePacket.Status.READY)levitationJourney=new LevitationJourney(this);return;}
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
            if(precisionShortcut!=null){
                if(precisionShortcut.tick()){precisionShortcut=null;afterInitialGaster();}return;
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
            if(shortcutQueuedAt>0){
                check(ticks-shortcutQueuedAt<120,"The original100tick Shortcut recovery must expire normally inside the unchanged600tick scenario");
                if(AbilityCooldowns.remainingTicks(player.p,"huntersgates","shortcut")>0)return;
                shortcutQueuedAt=0;beginShortcut();return;
            }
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
                var aim=com.huntersandgates.families.sans.SansCastMotions.cue(player.p).orElseThrow(
                        ()->new AssertionError("A paid Gaster controller must present its scoped AIM cue"));
                check(aim.gesture()==com.huntersandgates.families.sans.SansCastGesture.AIM
                        &&aim.source().equals("gaster_blaster")&&aim.lease().valid(player.p)
                        &&receipts.size()==1&&receipts.getFirst().eventId().equals(aim.lease().nativeCastIdentity()),
                        "AIM must belong to this actual native paid entry and its live actor");
                report.put("native_paid_aim",Map.of("event",aim.lease().nativeCastIdentity(),"source",aim.source(),
                        "generation",aim.generation(),"gesture",aim.gesture().name(),"controller",gasterSource.getUUID()));
                report.put("gaster_activation_original_health",originalHealth);report.put("gaster_activation_actual_health",target.getHealth());report.put("gaster_activation_original_mana",beforeMana);report.put("gaster_activation_actual_mana",HunterMana.current(player.p));
                report.put("gaster_activation_original_target",target.saveWithoutId(new CompoundTag()).toString());report.put("gaster_activation_source_age",sources.getFirst().controllerAge());report.put("gaster_activation_paid_damage_facts",facts.size());
                check(HunterMana.current(player.p)<beforeMana&&target.getHealth()==originalHealth,"Native input/debit must precede charge and damage");
                castAt=ticks;
                // The earlier sequence has already ended. Replaying it through
                // the actual native packet listener cannot re-open the hold.
                player.p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),3,1,MonarchInputArbiter.Kind.HOLD_BEGIN.ordinal(),2)));
            }
            if(castAt>0&&server.getTickCount()-castServerTick<(advanced?24:8)){
                report.put("gaster_precharge_elapsed_native_ticks",server.getTickCount()-castServerTick);report.put("gaster_precharge_source_age",gasterSource.controllerAge());
                report.put("gaster_precharge_actual_health",target.getHealth());report.put("gaster_precharge_actual_maximum_health",target.getMaxHealth());report.put("gaster_precharge_paid_damage_facts",facts.size());
                check(target.getHealth()==originalHealth&&(!advanced||titanCollateral.getHealth()==titanCollateralHealth),"Every actual paid target must remain unharmed through its complete8/24tick native charge");
            }
            if(advanced&&castAt>0&&!titanWideObserved){
                var frame=gasterSource.frame().orElse(null);
                if(frame!=null&&frame.nodes().stream().anyMatch(n->n.phase()==RangedBlasterFrame.Phase.FIRING)){
                    check(frame.nodes().size()==1&&frame.nodes().getFirst().kind()==RangedBlasterGeometryPlan.Kind.TITAN&&frame.nodes().getFirst().charge()==24,
                            "An explicit actually paid Titan must publish one genuine24tick Titan beam, not three Standard heads");
                    var node=frame.nodes().getFirst();var a=target.getBoundingBox();var b=titanCollateral.getBoundingBox();
                    check(target.getHealth()<originalHealth&&titanCollateral.getHealth()<titanCollateralHealth&&!facts.isEmpty()&&!titanCollateralFacts.isEmpty(),
                            "The SAME actual paid native Titan beam must damage both original distinct bodies");
                    boolean firstOff=!RangedBeamGeometry.intersects(node.origin(),node.end(),1,a)&&RangedBeamGeometry.intersects(node.origin(),node.end(),4,a);
                    boolean secondOff=!RangedBeamGeometry.intersects(node.origin(),node.end(),1,b)&&RangedBeamGeometry.intersects(node.origin(),node.end(),4,b);
                    check(firstOff||secondOff,"One actual damaged original body must lie outside the native Standard width and inside the native Titan width");
                    check(RangedCombatRuntime.current(player.p).orElseThrow().capacity().occupied().blasters()==3,"Actual one-Titan deployment occupies all three Advanced shared blaster points");
                    titanWideObserved=true;report.put("titan_actual_native_frame",frame);report.put("titan_native_width",4);report.put("titan_native_weighted_points",3);
                    report.put("titan_actual_off_axis_body",(firstOff?target:titanCollateral).getUUID().toString());report.put("titan_actual_off_axis_bounds",firstOff?a:b);
                    report.put("titan_actual_both_bodies",List.of(target.getUUID().toString(),titanCollateral.getUUID().toString()));
                    report.put("titan_actual_wide_hit_not_standard",true);report.put("titan_no_early_native_damage",true);
                }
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
                if(advanced){
                    check(titanWideObserved&&titanCollateralFacts.stream().allMatch(f->f.actor()==player.p&&f.originalTarget()==titanCollateral
                            &&f.nativeInvocation().equals(receipts.getFirst().eventId())&&f.entryManaPaid()==receipts.getFirst().paidAmount())
                            &&titanCollateralFacts.stream().allMatch(f->f.nativeServerTick()-castServerTick>=24),"Every collateral native HP fact must bind the same original Titan receipt after its full24tick charge");
                    report.put("titan_collateral_paid_native_facts",titanCollateralFacts.size());report.put("titan_collateral_actual_health_lost",titanCollateralHealth-titanCollateral.getHealth());
                    report.put("titan_original_native_event",receipts.getFirst().eventId().toString());
                    titanCollateral.discard();selectInitialTitan(false);report.put("titan_explicit_choices_restored_after_cleanup",true);
                }
                castWatch.close();damageWatch.close();
                precisionShortcut=new PrecisionShortcutProof(this);return;
            }
        }
        void afterInitialGaster(){
            if(advanced){boneSettlingAt=ticks;boneSetupMana=HunterMana.current(player.p);bonePreviousPosition=target.position();report.put("bone_native_setup_samples",boneSetupSamples);}
            else beginBones();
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
                    new MonarchControlPacket.Input(player.controls.session(),13,7,MonarchInputArbiter.Kind.TAP.ordinal(),6)));
        }
        void tickBones()throws Exception{
            var p=player.p;
            if(boneReceipts.isEmpty()){check(ticks-boneAt<10,"Actual native Bone input must commit promptly");return;}
            if(!boneSourceObserved){
                var sources=server.overworld().getEntitiesOfClass(RangedBoneController.class,p.getBoundingBox().inflate(4),s->s.ownedBy(p));
                check(sources.size()==1&&sources.getFirst().fundedActive()&&sources.getFirst().leaseValid(),"Exactly one native funded Bone source required");
                check(target.getHealth()==boneBeforeHealth&&HunterMana.current(p)<boneBeforeMana,"Actual Bone payment precedes its charge/damage");
                report.put("native_paid_bone_pose",paidPose(p,"bone_barrage",boneReceipts.getFirst().eventId(),"FAN"));
                boneSourceObserved=true;
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),13,7,MonarchInputArbiter.Kind.TAP.ordinal(),6)));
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
                    new MonarchControlPacket.Input(player.controls.session(),14,8,MonarchInputArbiter.Kind.TAP.ordinal(),7)));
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
                        new MonarchControlPacket.Input(player.controls.session(),14,8,MonarchInputArbiter.Kind.TAP.ordinal(),7)));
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
                        new MonarchControlPacket.Input(player.controls.session(),15,7,MonarchInputArbiter.Kind.TAP.ordinal(),8)));return;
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
                        new MonarchControlPacket.Input(player.controls.session(),15,7,MonarchInputArbiter.Kind.TAP.ordinal(),8)));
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
        void finishCombat()throws Exception{target.discard();shortcutQueuedAt=ticks;}
        void beginShortcut(){
            var p=player.p;shortcutAt=ticks;shortcutBeforeMana=HunterMana.current(p);shortcutOrigin=p.position();shortcutWorld=p.serverLevel();
            castWatch=NativeCastCommits.observe(p,40,receipt->{
                check(receipt.ability()==PowerCatalog.get().abilities().get("shortcut")&&receipt.paidAmount()>0,"Only the actual learned native personal Shortcut may own its receipt");
                check(p.position().equals(shortcutOrigin),"Original native debit/commit observers must run before personal displacement");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","shortcut")>0,"Actual native personal recovery clock required");
                shortcutObservedBeforeMove=true;shortcutReceipts.add(receipt);
            }).orElseThrow();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),advanced?16:14,9,MonarchInputArbiter.Kind.TAP.ordinal(),advanced?9:7)));
        }
        void tickShortcut()throws Exception{
            var p=player.p;
            if(shortcutReceipts.isEmpty()){check(ticks-shortcutAt<10,"Native personal Shortcut input must commit promptly");return;}
            check(p.serverLevel()==shortcutWorld&&p.position().distanceToSqr(shortcutOrigin)>1,"Genuine paid personal Shortcut must move the original body in its original native world");
            if(!shortcutReplaySent){
                shortcutReplaySent=true;p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(player.controls.session(),advanced?16:14,9,MonarchInputArbiter.Kind.TAP.ordinal(),advanced?9:7)));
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
            if(!advanced){
                // Original normal native walking packet above reports actual
                // supported ground; this is a controlled source observation,
                // not an earned evasion, flight or a manual world/body tick.
                var far=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,server.overworld());
                far.setPos(p.getEyePosition().add(p.getLookAngle().scale(5.5)));far.setDeltaMovement(p.getLookAngle().scale(1.25));
                check(server.overworld().addFreshEntity(far),"Original outgoing native arrow actually joins this same current world");
                try{
                    var excluded=RangedThreatObservation.capture(p).snapshot().orElseThrow();
                    check(excluded.current(p)&&excluded.analyticallyExcludedArrows()==1&&excluded.trajectories().stream().noneMatch(t->t.originalSource().equals(far.getUUID()))
                            &&HunterMana.current(p)==inputMana&&FamilyConstructs.count(p)==0,"Actual unreachable outgoing arrow can avoid world traces without funding, movement or a fake threat");
                    far.setDeltaMovement(p.getLookAngle().scale(.75));
                    check(!excluded.current(p)&&HunterMana.current(p)==inputMana&&FamilyConstructs.count(p)==0,
                            "Even an excluded original native arrow must invalidate the old snapshot after actual motion changes");
                    report.put("evasion_actual_excluded_native_arrow",far.getUUID().toString());
                    report.put("evasion_unreachable_original_arrow_excluded_without_effect",true);report.put("evasion_excluded_arrow_mutation_invalidates_snapshot",true);
                }finally{far.discard();}
            }
            evasionAt=ticks;evasionBeforeMana=HunterMana.current(p);evasionBeforeHealth=p.getHealth();evasionOrigin=p.position();evasionEye=p.getEyePosition();evasionLook=p.getLookAngle();
            castWatch=NativeCastCommits.observe(p,60,receipt->{
                String expectedRoot=advanced?"sans_instinctive_dodge":"sans_emergency_shortcut";
                check(receipt.ability()==PowerCatalog.get().abilities().get(expectedRoot)&&receipt.paidAmount()>0,"Actual original learned native evasion alias owns its payment");
                check(p.position().equals(evasionOrigin),"Actual native payment/commit must precede automatic displacement");
                int expected=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(p,"sans")).dodgeRecoveryTicks;
                check(AbilityCooldowns.remainingTicks(p,"huntersgates","sans_emergency_shortcut")==expected,"Exact newly committed private native recovery must follow earned development");
                check(AbilityCooldowns.remainingTicks(p,"huntersgates",expectedRoot)==expected,"Original actually committed alias clock and merged canonical clock must agree");
                report.put("evasion_original_learned_root",expectedRoot);report.put("evasion_original_alias_clock_preserved",true);
                var automatic=RangedCombatRuntime.current(p).orElseThrow().observation().lastAutomaticEvasion();
                check(automatic!=null&&automatic.nativeTick()==server.getTickCount()&&automatic.tickPhase().equals("BEFORE_WORLD")&&automatic.threatened(),
                        "Actual original automatic projectile escape must be paid from before-world preparation");
                report.put("evasion_actual_defense_tick_phase",automatic.tickPhase());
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
                    new MonarchControlPacket.Input(player.controls.session(),advanced?17:15,12,MonarchInputArbiter.Kind.PRESS.ordinal(),advanced?10:8)));
        }
        void tickManualEvasion(){
            var p=player.p;
            if(manualReceipts.isEmpty()){check(ticks-manualEvasionAt<10,"Explicit native emergency key must commit promptly");return;}
            if(ticks-manualEvasionAt<8)return;
            check(manualObserved&&manualReceipts.size()==1&&manualBeforeMana-HunterMana.current(p)==manualReceipts.getFirst().paidAmount(),"Exactly one actual native emergency-key receipt/debit");
            check(p.position().distanceToSqr(manualOrigin)>.25&&p.getHealth()==manualBeforeHealth&&!evasionArrow.isRemoved()&&evasionArrow.position().subtract(manualEye).dot(evasionLook)<-1,"Explicit native emergency key must really move the original body and let the original arrow pass its old body");
            check(FamilyConstructs.count(p)==0&&RangedCombatRuntime.current(p).orElseThrow().capacity().occupied().sources()==0,"Manual emergency source/shared capacity must retire exactly");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    new MonarchControlPacket.Input(player.controls.session(),advanced?17:15,12,MonarchInputArbiter.Kind.PRESS.ordinal(),advanced?10:8)));
            check(manualReceipts.size()==1&&manualBeforeMana-HunterMana.current(p)==manualReceipts.getFirst().paidAmount(),"Replayed original emergency packet cannot fund another maneuver");
            report.put("manual_evasion_paid_native_mana",manualReceipts.getFirst().paidAmount());report.put("manual_evasion_paid_native_debit",manualBeforeMana-HunterMana.current(p));report.put("manual_evasion_actual_displacement",p.position().distanceTo(manualOrigin));
            report.put("manual_evasion_real_arrow_missed",true);report.put("manual_evasion_automatic_disabled",true);report.put("manual_evasion_source_capacity_released",true);report.put("manual_evasion_input_replay_rejected",true);
            castWatch.close();evasionArrow.discard();manualEvasionAt=0;waitingUnprotected=true;waitClockAt=ticks;
        }
        void selectInitialTitan(boolean enable){
            var p=player.p;var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();var g=preferences.gaster();
            if(enable){check(beforeTitanChoice==null,"One explicit initial Titan choice only");beforeTitanChoice=g;}
            check(beforeTitanChoice!=null&&FamilyConstructs.count(p)==0,"Native Titan choice changes only before/after the actual finite source");
            var request=new RangedPreferences(preferences.revision(),new RangedPreferences.Gaster(g.formation(),g.firing(),enable?RangedPreferences.BlasterType.TITAN:beforeTitanChoice.type(),
                    enable?1:beforeTitanChoice.quantity(),g.outputFraction(),g.targeting(),g.persistence()),preferences.bones(),preferences.gravity(),preferences.utility(),preferences.authority(),preferences.spending(),preferences.reserveMana(),preferences.automaticDodge());
            double mana=HunterMana.current(p);
            check(RangedPreferencesStore.update(p,preferences.revision(),request).status()==RangedPreferencesStore.Status.SAVED&&HunterMana.current(p)==mana,
                    "Explicit controlled Titan type/count selection uses original revision checks without any native cast/debit/grant");
        }
        void cast(){
            var p=player.p;custody();
            for(int x=-8;x<=8;x++)for(int z=-8;z<=40;z++)server.overworld().setBlockAndUpdate(new BlockPos(x,ARENA_FEET-1,z),Blocks.STONE.defaultBlockState());
            p.teleportTo(.5,ARENA_FEET,.5);p.setYRot(0);p.setXRot(0);player.acknowledge();
            target=advanced?new PhysicsTarget(server.overworld()):new Zombie(EntityType.ZOMBIE,server.overworld());target.setPos(.5,ARENA_FEET,10.5);target.setNoAi(!advanced);target.setNoGravity(!advanced);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);target.setHealth(5000);check(server.overworld().addFreshEntity(target),"Actual native target joins world");originalHealth=target.getHealth();
            if(advanced){
                titanCollateral=new PhysicsTarget(server.overworld());titanCollateral.setPos(2,ARENA_FEET,10.5);
                titanCollateral.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000);titanCollateral.setHealth(5000);
                check(server.overworld().addFreshEntity(titanCollateral),"Distinct original controlled native collateral body actually joins the same world");
                titanCollateralHealth=titanCollateral.getHealth();selectInitialTitan(true);
                report.put("titan_controlled_fixture_scope","Explicit controlled Advanced native mastery and physics targets only; not earned Titan mastery, native Job/boss/trial or rendered Titan qualification.");
            }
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
            }).orElseThrow();damageWatch=FamilyDamageObservations.open(p,()->true,t->t==target||advanced&&t==titanCollateral,
                    fact->{if(fact.originalTarget()==target)facts.add(fact);else titanCollateralFacts.add(fact);}).orElseThrow();
            beforeMana=HunterMana.current(p);
            check(player.controls!=null&&player.controls.owner().equals(p.getUUID()),"Actual server-issued owner controls snapshot required");
            report.put("controls_session",player.controls.session().toString());
            var nonce=player.controls.session();settingsAt=ticks;wheelRevision=RangedPreferencesStore.read(p).preferences().orElseThrow().revision();
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,1,2,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),1)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,2,2,1,wheelRevision,RangedWheelFields.FORMATION.ordinal(),RangedPreferences.Formation.WING.ordinal())));
        }
        void tickLearning()throws Exception{
            var p=player.p;check(!advanced,"No mastery fixture is admitted into the normal learning proof");
            check(ticks-readyAt<100,"Original periodic learning must supply baseline roots within its bounded native cadence");
            var roots=List.of("gaster_blaster","bone_barrage","shortcut","sans_soul_grip","sans_emergency_shortcut");
            if(!roots.stream().allMatch(id->HunterSkills.hasLearned(p,PowerCatalog.get().abilities().get(id).name())))return;
            check(roots.stream().allMatch(id->com.huntersandgates.platform.PowerEvolution.canUse(p,PowerCatalog.get().abilities().get(id))),"Every normally learned baseline root is actually usable before native Job Change");
            custody();check(FamilyConstructs.count(p)==0,"Learning cannot create paid or free combat sources");
            var personal=PowerCatalog.get().abilities().get("sans_soul_levitation");
            check(personal!=null&&!HunterSkills.hasLearned(p,personal.name())
                    &&!RangedLearningEligibility.automaticLearningAllowed(p,personal)
                    &&!com.huntersandgates.platform.PowerEvolution.canUse(p,personal),
                    "Original Beginner learning must exclude the optional Expert utility");
            var denied=RangedJobTrial.enter(p);
            check(!RangedJobTrial.certified(p)&&!com.huntersandgates.families.sans.JudgmentVesselClaim.ready(p)&&state(p).JOB==0,
                    "Normal starter learning cannot satisfy native Job Change or issue a trial/job/Authority");
            report.put("learning_before",learned);report.put("learning_after",state(p).Plist);report.put("learning_original_periodic_owner",true);
            report.put("learning_original_skills_preserved",true);report.put("learning_only_five_consolidated_roots",HunterSkills.learned(p).size()==5);
            report.put("learning_baseline_usable_before_job",true);report.put("learning_native_job_still_locked",true);report.put("learning_native_denial",denied);
            report.put("learning_actual_skill_points",state(p).SkillPoints);report.put("learning_actual_level",state(p).Level);
            report.put("learning_elapsed_native_ticks",ticks-readyAt);finish();
        }
        void finish()throws Exception{
            if(!association&&!stage.equals("seed")&&!meleeRequested&&!levitationRequested&&!eyeRequested&&!Boolean.getBoolean("huntersgates.sansNativeJobJourney")&&!Boolean.getBoolean("huntersgates.sansLearningJourney")
                    &&!Boolean.getBoolean("huntersgates.sansGasterLifecycle")&&!Boolean.getBoolean("huntersgates.sansGravityJourney"))manualSettings();
            check(server.getConnection().getConnections().contains(player.transport)&&player.transport.getPacketListener()==player.p.connection&&player.p.tickCount-player.playerTicksAtJoin>=2,"Actual original server connection must tick the real current native player body");
            report.put("native_connection_registered",true);report.put("native_connection_current_listener",true);report.put("native_actual_player_ticks",player.p.tickCount-player.playerTicksAtJoin);
            if(stage.equals("seed")&&(meleeRequested||levitationRequested||eyeRequested))seedSkillSerialization.put("saved_format",state(player.p).Plist);
            if(!association)custody();
            if(levitationRequested||meleeRequested||eyeRequested)report.put((meleeRequested?"melee":"utility")+"_native_before_save",nativeSkillSample(player.p));
            storage(server).save(player.p);player.close();
            if(levitationRequested||meleeRequested||eyeRequested){
                var actual=nativeSkillSample(player.p);report.put((meleeRequested?"melee":"utility")+"_native_after_save_and_close",actual);
                check(((NativeSkillSample)report.get((meleeRequested?"melee":"utility")+"_native_before_save")).learned().equals(actual.learned()),"Keep exact raw native skill bytes through actual save/close, without replacing the pre-save snapshot");
            }
            server.saveEverything(true,true,true);IOUtilities.waitUntilIOWorkerComplete();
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
            focusControlProof(nonce);
            verdictSelectionProof(nonce);
            check(com.huntersandgates.families.sans.SansMenuNetwork.send(p,true),"Original Sans menu command must use the current adopted controls route");player.acknowledge();
            check(nonce.equals(player.settingsOpened)&&!player.legacyMenuObserved,"Actual adopted menu sends its original session and never the retired legacy controls");report.put("manual_settings_native_menu_uses_current_session",true);
        }
        void verdictSelectionProof(UUID nonce){
            var p=player.p;var runtime=RangedCombatRuntime.current(p).orElseThrow();var original=RangedPreferencesStore.read(p).preferences().orElseThrow();
            double mana=HunterMana.current(p);var capacity=runtime.capacity().occupied();int sources=FamilyConstructs.count(p);String raw=state(p).Plist;
            double level=state(p).Level,job=state(p).JOB,points=state(p).SkillPoints;var position=p.position();var velocity=p.getDeltaMovement();
            check(!com.huntersandgates.families.sans.SansQualification.trueAuthority(p),"This original baseline native journey has no genuinely earned Complete Authority");
            check(!RangedSovereignResistance.active(p),"Original baseline player must not receive Soul Warden resistance");
            check(RangedJobTrial.status(p).startsWith("Soul Mage."),"Original awakened player sees the pre-Job title");
            report.put("basic_resistance_absent_before_job",true);
            var hall=PowerCatalog.get().abilities().get(RangedLegacyRoutes.Destination.JUDGMENT_HALL.canonicalRoot);
            check(hall!=null&&!RangedLearningEligibility.automaticLearningAllowed(p,hall)
                    &&!RangedLearningEligibility.available(p,hall),"Judgment Hall cannot be learned from starter progression");
            int hallRecovery=AbilityCooldowns.remainingTicks(p,"huntersgates",hall.id());
            var deniedHall=RangedNativeAdmission.prepare(p,hall);
            check(deniedHall.denial()==RangedNativeAdmission.Denial.PLAN&&deniedHall.prepared().isEmpty()
                    &&HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources&&runtime.capacity().occupied().equals(capacity)
                    &&state(p).Plist.equals(raw)&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points
                    &&p.position().equals(position)&&p.getDeltaMovement().equals(velocity)&&original.equals(RangedPreferencesStore.read(p).preferences().orElseThrow())
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",hall.id())==hallRecovery,
                    "Judgment Hall must stop before native payment or mutation without earned Authority");
            report.put("hall_pre_job_planning_denial",deniedHall.reason());
            int gateAliases=0;
            for(var id:RangedLegacyRoutes.legacyIds()){
                if(RangedLegacyRoutes.route(id).orElseThrow().destination()!=RangedLegacyRoutes.Destination.GATE_OF_JUDGMENT)continue;
                var gate=PowerCatalog.get().abilities().get(id);
                check(gate!=null&&!RangedLearningEligibility.automaticLearningAllowed(p,gate)&&!RangedLearningEligibility.available(p,gate),
                        "No legacy Gate alias can supply earned Authority");
                int oldRecovery=AbilityCooldowns.remainingTicks(p,"huntersgates",id);
                var refusal=RangedNativeAdmission.prepare(p,gate);
                check(refusal.denial()==RangedNativeAdmission.Denial.PLAN&&refusal.prepared().isEmpty()
                        &&HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources&&runtime.capacity().occupied().equals(capacity)
                        &&state(p).Plist.equals(raw)&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points
                        &&p.position().equals(position)&&p.getDeltaMovement().equals(velocity)
                        &&original.equals(RangedPreferencesStore.read(p).preferences().orElseThrow())
                        &&AbilityCooldowns.remainingTicks(p,"huntersgates",id)==oldRecovery,"Pre-Authority Gate must preserve native custody");
                gateAliases++;
            }
            check(gateAliases>=2,"Original Gate aliases must both be checked");
            report.put("gate_pre_job_alias_denials",gateAliases);
            int recovery=AbilityCooldowns.remainingTicks(p,"huntersgates",RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot);
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,30000,11,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),30000)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,30001,11,30000,original.revision(),RangedWheelFields.AUTHORITY.ordinal(),RangedPreferences.Authority.FINAL_VERDICT.ordinal())));
            var selected=RangedPreferencesStore.read(p).preferences().orElseThrow();
            check(selected.equals(RangedWheelFields.AUTHORITY.apply(original,RangedPreferences.Authority.FINAL_VERDICT.ordinal()).nextRevision()),"Actual Authority wheel saves ONLY its original selected choice/revision, never an entitlement");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,30002,11,MonarchInputArbiter.Kind.TAP.ordinal(),30002)));
            check(HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources&&runtime.capacity().occupied().equals(capacity)
                    &&state(p).Plist.equals(raw)&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points
                    &&p.position().equals(position)&&p.getDeltaMovement().equals(velocity)&&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(selected)
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",RangedLegacyRoutes.Destination.FINAL_VERDICT.canonicalRoot)==recovery,
                    "An actual Final Verdict tap without earned Authority cannot debit, spawn, move, reset cooldown, learn or advance the original native owner");
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,30003,11,MonarchInputArbiter.Kind.OPEN_WHEEL.ordinal(),30003)));
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Choice(nonce,30004,11,30003,selected.revision(),RangedWheelFields.AUTHORITY.ordinal(),original.authority().ordinal())));
            check(RangedPreferencesStore.read(p).preferences().orElseThrow().equals(original.nextRevision().nextRevision()),"An actual ordinary wheel restores the exact original Authority choice and every unrelated setting");
            check(original.authority()==RangedPreferences.Authority.MANIFESTATION,"The original player fixture must have its default Manifestation selection");
            var root=RangedLegacyRoutes.Destination.MANIFESTATION.canonicalRoot;
            int beforeManifest=AbilityCooldowns.remainingTicks(p,"huntersgates",root);
            p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(new MonarchControlPacket.Input(nonce,30005,11,MonarchInputArbiter.Kind.TAP.ordinal(),30005)));
            check(HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources&&runtime.capacity().occupied().equals(capacity)
                    &&state(p).Plist.equals(raw)&&state(p).Level==level&&state(p).JOB==job&&state(p).SkillPoints==points
                    &&p.position().equals(position)&&p.getDeltaMovement().equals(velocity)&&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(original.nextRevision().nextRevision())
                    &&AbilityCooldowns.remainingTicks(p,"huntersgates",root)==beforeManifest&&!RangedSovereignResistance.active(p),
                    "Ordinary Manifestation input before the native job cannot grant a passive, activate, spend, learn or change progression");
            report.put("manifestation_pre_job_tap_refused",true);
            report.put("verdict_original_wheel_choice_without_entitlement",true);report.put("verdict_original_unearned_tap_rejected_without_effect",true);report.put("verdict_original_authority_choice_restored",true);
        }
        void focusControlProof(UUID nonce){
            var p=player.p;var runtime=RangedCombatRuntime.current(p).orElseThrow();
            var originalPosition=p.position();float yaw=p.getYRot(),pitch=p.getXRot();
            double mana=HunterMana.current(p);var capacity=runtime.capacity().occupied();int sources=FamilyConstructs.count(p);
            var preferences=RangedPreferencesStore.read(p).preferences().orElseThrow();
            check(runtime.focus().isEmpty(),"Native focus proof starts without a preselected body");
            var direction=new Vec3(p.getLookAngle().x,0,p.getLookAngle().z);if(direction.lengthSqr()<.01)direction=new Vec3(0,0,1);
            var fixture=new net.minecraft.world.entity.monster.Husk(EntityType.HUSK,p.serverLevel());
            fixture.setPos(p.position().add(direction.normalize().scale(2)));fixture.setNoAi(true);
            fixture.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
            check(p.serverLevel().addFreshEntity(fixture),"A new owned native no-combat reticle fixture must actually join this disposable world");
            try{
                var aim=fixture.getBoundingBox().getCenter().subtract(p.getEyePosition());
                float aimedYaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),aimedPitch=(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance()));
                p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),aimedYaw,aimedPitch,p.onGround()));
                var press=new MonarchControlPacket.Input(nonce,20000,6,MonarchInputArbiter.Kind.PRESS.ordinal(),20000);
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(press));
                check(runtime.focus().filter(fixture.getUUID()::equals).isPresent(),"Actual native focus press must select the original legal reticle body");
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(press));
                check(runtime.focus().filter(fixture.getUUID()::equals).isPresent(),"Replaying the original native focus packet cannot toggle or replace the selection");
                p.connection.handleCustomPayload(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                        new MonarchControlPacket.Input(nonce,20001,6,MonarchInputArbiter.Kind.PRESS.ordinal(),20001)));
                check(runtime.focus().isEmpty(),"A distinct ordinary native focus press must clear the original selection");
                check(p.position().equals(originalPosition)&&HunterMana.current(p)==mana&&FamilyConstructs.count(p)==sources
                        &&runtime.capacity().occupied().equals(capacity)&&RangedPreferencesStore.read(p).preferences().orElseThrow().equals(preferences),
                        "Native focus/replay/clear cannot move, debit, create effects/capacity or change saved settings");
                report.put("focus_native_original_reticle_body",true);report.put("focus_native_replay_rejected",true);report.put("focus_native_clear_without_source_or_debit",true);
            }finally{
                fixture.discard();p.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.PosRot(p.getX(),p.getY(),p.getZ(),yaw,pitch,p.onGround()));
            }
        }
    }
}
