package com.huntersandgates.test.client;

import com.google.gson.*;
import com.huntersandgates.families.sans.ranged.*;
import com.huntersandgates.monarch.input.*;
import com.huntersandgates.monarch.input.client.MonarchInputClient;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.power.NativeCastCommits;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.network.SololevelingModVariables;
import org.lwjgl.glfw.GLFW;

/** Separate controlled Master client fixture. Every input crosses real X11/
 * GLFW and the original production controls. This fixture only observes the
 * actual PlayerList body and source; it cannot cast, grant, set motion, move,
 * change physics/resources, manufacture ticks or replace either visual test. */
public final class SansLevitationClientProof {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final Minecraft mc=Minecraft.getInstance();
    private final UUID owner;private final String source;private final Path output;
    private final Map<String,Object> evidence=new LinkedHashMap<>();
    private final Queue<Step> steps=new ArrayDeque<>();private final List<String> checks=new ArrayList<>();
    private final Queue<Body> nativeBodies=new ConcurrentLinkedQueue<>();
    private final Queue<Map<String,Object>> utilityIntents=new ConcurrentLinkedQueue<>(),utilityFeedback=new ConcurrentLinkedQueue<>(),utilityMessages=new ConcurrentLinkedQueue<>();
    private final Queue<Map<String,Object>> roots=new ConcurrentLinkedQueue<>();
    private final List<Map<String,Object>> clientBodies=new ArrayList<>();
    private final Set<Object> confirmations=Collections.newSetFromMap(new IdentityHashMap<>());
    private SansNativeClientInput input;private NativeCastCommits.Subscription subscription;
    private Step current;private long stepStarted;private final long started=System.nanoTime();
    private int ticks,frames,pressAt;private boolean finished,inTick,opening;
    private record NativeInterval(int nativeTick,int playerTick,long elapsedNanos){}
    private final Queue<NativeInterval> nativeIntervals=new ConcurrentLinkedQueue<>();
    private ServerPlayer cadenceBody;
    private long lastNativePost;
    private int stableNativeTicks,intervalCount;
    private record TapFrame(int clientTick,int renderFrame,long preToPostNanos,long postToPostNanos){}
    private final Deque<TapFrame> tapFrames=new ArrayDeque<>();
    private long actualFrameStarted,lastFramePost;private boolean watchTapFrames;
    private volatile boolean watching,observeSerialization;private volatile int hoverStart=-1;
    private volatile Body initial,hoverFirst,hoverLast,descentFirst,descentLast,landed,logoutActive,beforeSave,reopened;
    private UUID firstNonce,flightSource;private double groundY;
    private double rootBank;private volatile int originalRootObserverArmedTick=-1;
    private final Set<UUID> debitEvents=new HashSet<>();
    private final Queue<Upkeep> upkeep=new ConcurrentLinkedQueue<>();
    private static volatile SansLevitationClientProof observer;
    private long observationSequence;
    private record ClassCall(String method,ServerPlayer body,Body before){}
    private final Deque<ClassCall> classCalls=new ArrayDeque<>();
    private final Queue<Serialization> classSerializations=new ConcurrentLinkedQueue<>();
    private final Queue<Serialization> reopenedClassSerializations=new ConcurrentLinkedQueue<>();
    private Body serializationBefore;private ServerPlayer serializationBody;
    private final Queue<Serialization> serializations=new ConcurrentLinkedQueue<>();
    private final Queue<Serialization> reopenedSerializations=new ConcurrentLinkedQueue<>();
    private final Queue<Map<String,Object>> originalSaveLoad=new ConcurrentLinkedQueue<>();
    private volatile boolean observeNativeSaveLoad;
    private record Step(String name,BooleanSupplier run){}
    private record Body(UUID owner,int body,int nativeTick,int playerTick,String world,Vec3 position,Vec3 velocity,
            double gravity,boolean noGravity,boolean noPhysics,boolean flying,boolean mayFly,boolean invulnerable,
            boolean onGround,boolean passenger,boolean crouching,float health,double mana,double maximum,
            double level,double job,double points,String learned,Long revision,String utility,String preferenceStatus,int sources,
            UUID paidSource,RangedFlightController.MotionObservation force,RangedFlightInput.Sample accepted,RangedCombatRuntime.FlightRetirement retirement,long observation,Map<String,Object> nativeMotionContext){}
    private record Serialization(String originalOwner,Body before,Body after){}
    private record Upkeep(UUID event,UUID owner,UUID source,int nativeTick,int paid,double before,double after){}

    public SansLevitationClientProof(){
        try{
            require("true".equals(System.getenv("CI"))&&Boolean.getBoolean("huntersgates.sansRangedClient")
                    &&"levitation".equals(System.getProperty("huntersgates.sansRangedClientVariant")),"Explicit isolated CI utility client required");
            var marker=JsonParser.parseString(Files.readString(mc.gameDirectory.toPath().resolve("sans-ranged-client.marker.json"))).getAsJsonObject();
            source=marker.get("source").getAsString();owner=UUID.fromString(marker.get("owner").getAsString());
            require(source.matches("[0-9a-f]{40}")&&source.equals(System.getProperty("huntersgates.sansRangedClientSource"))
                    &&marker.get("visual_variant").getAsString().equals("levitation")&&marker.get("native_development").getAsString().equals("master"),"Exact original controlled utility input marker required");
            output=mc.gameDirectory.toPath().resolve("sans-ranged-client-evidence");Files.createDirectory(output);
            evidence.put("source",source);evidence.put("owner",owner);evidence.put("input",marker);
            evidence.put("pid",ProcessHandle.current().pid());evidence.put("process_started",ProcessHandle.current().info().startInstant().orElseThrow().toString());
            evidence.put("scope","Separate actual client controlled native Master personal Sans utility proof only. Physical F22/W/Space/Shift, ordinary gravity/collision, paid root/upkeep,100native-tick hover, descent/toggle/natural landing/active logout/reopen. No earned progression, native Job, Authority/trial, low-mana/death/dimension/high-airborne chaining or full integration acceptance. Original Standard/Titan tests remain mandatory.");
            observer=this;NeoForge.EVENT_BUS.addListener(this::tick);NeoForge.EVENT_BUS.addListener(this::nativeTick);NeoForge.EVENT_BUS.addListener(this::beginFrame);NeoForge.EVENT_BUS.addListener(this::render);
            schedule();report("running",null);
        }catch(Exception failure){throw new IllegalStateException("Cannot initialize separate actual Sans utility client",failure);}
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    private void waitFor(String name,BooleanSupplier run){steps.add(new Step(name,run));}
    private void action(String name,Runnable run){waitFor(name,()->{run.run();return true;});}
    private void server(String name,Function<ServerPlayer,Boolean> run){
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            public boolean getAsBoolean(){
                if(pending==null){var server=mc.getSingleplayerServer();require(server!=null,"Original integrated server required");
                    pending=server.submit(()->{var p=server.getPlayerList().getPlayer(owner);require(p!=null&&p.isAlive()&&p.connection.player==p,"Same original living PlayerList owner required");return run.apply(p);});return false;}
                if(!pending.isDone())return false;boolean result=pending.join();pending=null;return result;
            }
        }
        waitFor(name,new Poll());
    }
    private MonarchControlStatePacket.State controls(){
        try{var field=MonarchInputClient.class.getDeclaredField("state");field.setAccessible(true);var s=(MonarchControlStatePacket.State)field.get(null);
            return s!=null&&s.owner().equals(owner)&&s.status()==MonarchControlStatePacket.Status.READY?s:null;
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original controls observation API changed",failure);}
    }
    private Body sample(ServerPlayer p){
        return sample(p,false);
    }
    /** Early original native serializers may run before Sans is eligible.
     * Observe the actual unavailable status/null projection; never substitute
     * defaults, grant readiness or skip the later strict native custody gate. */
    private Body serializerSample(ServerPlayer p){return sample(p,true);}
    private Body sample(ServerPlayer p,boolean originalSerializer){
        require(p.server.isSameThread()&&p.server.getPlayerList().getPlayer(owner)==p&&p.getUUID().equals(owner),"Original native thread/body/owner only");
        var state=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
        var read=RangedPreferencesStore.read(p);var preferences=read.preferences().orElse(null);
        require(originalSerializer||preferences!=null,"Actual ready native utility settings required");
        var actual=p.serverLevel().getEntitiesOfClass(RangedFlightController.class,p.getBoundingBox().inflate(8),e->!e.isRemoved());
        require(actual.size()<=1,"One original paid personal source required");var paid=actual.isEmpty()?null:actual.getFirst();
        return new Body(p.getUUID(),System.identityHashCode(p),p.server.getTickCount(),p.tickCount,p.level().dimension().location().toString(),p.position(),p.getDeltaMovement(),
                p.getGravity(),p.isNoGravity(),p.noPhysics,p.getAbilities().flying,p.mayFly(),p.isInvulnerable(),p.onGround(),p.isPassenger(),p.isShiftKeyDown(),p.getHealth(),
                HunterMana.current(p),HunterMana.maximum(p),state.Level,state.JOB,state.SkillPoints,state.Plist,preferences==null?null:preferences.revision(),preferences==null?null:preferences.utility().name(),read.status().name(),FamilyConstructs.count(p),
                paid==null?null:paid.getUUID(),paid==null?null:paid.lastMotion().orElse(null),paid==null?null:paid.currentAcceptedInput().orElse(null),
                RangedCombatRuntime.lastPersonalFlightRetirement(p).orElse(null),observationSequence=Math.incrementExact(observationSequence),nativeMotionContext(p));
    }
    /** Exact native read observations only, exclusive to this isolated fixture.
     * Never start/stop an action or alter animation, input, physics or a guard. */
    private static Map<String,Object> nativeMotionContext(ServerPlayer p){
        require(p.server.isSameThread(),"Native motion context belongs to its actual server thread");
        var row=new LinkedHashMap<String,Object>();row.put("native_tick",p.server.getTickCount());row.put("body",System.identityHashCode(p));
        if(net.neoforged.fml.ModList.get().isLoaded("parcool")){
            var ability=com.alrex.parcool.common.attachment.common.Parkourability.get(p);var actions=new ArrayList<String>();
            if(ability!=null)for(var action:ability.getList())if(action.isDoing()){
                require(actions.size()<64,"Bounded actual native parkour action observations required");actions.add(action.getClass().getName());
            }
            row.put("original_active_parkour_actions",List.copyOf(actions));
        }
        if(net.neoforged.fml.ModList.get().isLoaded("epicfight")){
            var patch=yesman.epicfight.world.capabilities.EpicFightCapabilities.getServerPlayerPatch(p);
            if(patch!=null){
                var state=patch.getEntityState();row.put("epicfight_vanilla_mode",patch.isVanillaMode());row.put("epicfight_stunned",patch.isStunned());row.put("epicfight_holding",patch.isHoldingAny());
                row.put("epicfight_attacking",state.attacking());row.put("epicfight_inaction",state.inaction());row.put("epicfight_hurt",state.hurt());row.put("epicfight_knock_down",state.knockDown());row.put("epicfight_can_use_skill",state.canUseSkill());
                var player=patch.getServerAnimator().getPlayerFor(null);
                if(player!=null&&player.getAnimation()!=null){
                    var animation=player.getAnimation().get();row.put("original_epicfight_animation_class",animation.getClass().getName());
                    String nativeText=String.valueOf(animation);row.put("original_epicfight_animation_text",nativeText.substring(0,Math.min(256,nativeText.length())));NativeDiagnosticNumbers.recordFloat(row,"original_epicfight_elapsed",player.getElapsedTime());
                }
            }
        }
        return Collections.unmodifiableMap(row);
    }
    private static void physics(Body b){require(b.gravity()>0&&b.gravity()<=1&&!b.noGravity()&&!b.noPhysics()&&!b.flying()&&!b.mayFly()&&!b.invulnerable()&&!b.passenger(),"Ordinary original gravity/collision/flight/damage and unmounted body required");}
    private void arm(ServerPlayer p){
        if(subscription!=null)subscription.close();rootBank=HunterMana.current(p);originalRootObserverArmedTick=p.server.getTickCount();
        subscription=NativeCastCommits.observe(p,200,receipt->{if(!receipt.abilityId().equals("sans_soul_levitation"))return;
            double bank=HunterMana.current(p);
            require(roots.size()<2&&receipt.actorId().equals(owner)&&receipt.paidAmount()>0&&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&rootBank-bank==receipt.paidAmount(),"Original root callback must match the exact actually sampled native bank");
            roots.add(Map.of("event",receipt.eventId(),"owner",receipt.actorId(),"ability",receipt.abilityId(),"paid",receipt.paidAmount(),"bank_before",rootBank,"bank_after",bank,"native_tick",p.server.getTickCount(),"position",p.position()));
        }).orElseThrow();
    }
    private boolean rawCustody(Body first,Body last){
        boolean observedRemoval=false;int previous=-1;
        for(var tx:serializations){var a=tx.before();var b=tx.after();
            require(tx.originalOwner().equals("net.solocraft.util.JobSkillManager.syncJobSkills")&&a.playerTick()==b.playerTick()&&a.playerTick()%40==0
                    &&a.nativeTick()==b.nativeTick()&&a.owner().equals(b.owner())&&a.body()==b.body()&&a.world().equals(b.world())
                    &&a.mana()==b.mana()&&a.maximum()==b.maximum()&&a.sources()==b.sources()&&a.level()==b.level()&&a.job()==b.job()&&a.points()==b.points()&&Objects.equals(a.revision(),b.revision())
                    &&Objects.equals(a.utility(),b.utility())&&a.preferenceStatus().equals(b.preferenceStatus())&&(a.learned().equals(b.learned())||(!b.learned().startsWith(".")&&a.learned().equals("."+b.learned()))),"Only unchanged-custody naturally invoked original raw serializer allowed");
            if(a.body()!=first.body())continue;
            require(a.playerTick()>previous,"No replayed native formatter observations");previous=a.playerTick();
            if(a.playerTick()>first.playerTick()&&a.playerTick()<=last.playerTick())observedRemoval|=a.learned().equals(first.learned())&&b.learned().equals(last.learned())
                    &&!b.learned().startsWith(".")&&a.learned().equals("."+b.learned());
        }
        boolean restored=observedClassRestoration(first,last);return first.learned().equals(last.learned())||observedRemoval||restored;
    }
    private static boolean sameClassCustody(Body a,Body b){
        return a.owner().equals(b.owner())&&a.body()==b.body()&&a.nativeTick()==b.nativeTick()&&a.playerTick()==b.playerTick()&&a.world().equals(b.world())
                &&a.mana()==b.mana()&&a.maximum()==b.maximum()&&a.sources()==b.sources()&&a.level()==b.level()&&a.job()==b.job()&&a.points()==b.points()
                &&Objects.equals(a.revision(),b.revision())&&Objects.equals(a.utility(),b.utility())&&a.preferenceStatus().equals(b.preferenceStatus());
    }
    public static void observeOriginalClassSerializer(ServerPlayer p,boolean before,String method){
        var proof=observer;if(proof==null||proof.finished||(!proof.observeSerialization&&proof.classCalls.isEmpty())||!p.server.isSameThread()
                ||!p.getUUID().equals(proof.owner)||p.server.getPlayerList().getPlayer(proof.owner)!=p||!(method.equals("reconcileAliases")||method.equals("reconcileRankEntitlements")||method.equals("removeInvalidMageSkills")))return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(5).anyMatch(f->f.getDeclaringClass()==(method.equals("removeInvalidMageSkills")?net.solocraft.util.MageSpellProgression.class:net.solocraft.procedures.ClassProgressionHelper.class)&&f.getMethodName().equals(method))))return;
        if(before){require(proof.classCalls.size()<4,"Bounded original utility class nesting required");proof.classCalls.push(new ClassCall(method,p,proof.serializerSample(p)));return;}
        if(proof.classCalls.isEmpty())return;var call=proof.classCalls.pop();var after=proof.serializerSample(p);require(call.body()==p&&call.method().equals(method),"Original utility class HEAD/RETURN must match");
        if(!sameClassCustody(call.before(),after)||!call.before().learned().equals(after.learned())){
            var rows=proof.initial!=null&&call.before().body()!=proof.initial.body()?proof.reopenedClassSerializations:proof.classSerializations;
            require(rows.size()<64,"Bounded original changed utility class calls per actual body required");
            rows.add(new Serialization((method.equals("removeInvalidMageSkills")?"net.solocraft.util.MageSpellProgression.":"net.solocraft.procedures.ClassProgressionHelper.")+method,call.before(),after));
        }
    }
    private boolean observedClassRestoration(Body first,Body last){
        boolean observed=false;long previous=-1;
        for(var tx:classSerializations){var a=tx.before();var b=tx.after();
            require((tx.originalOwner().equals("net.solocraft.procedures.ClassProgressionHelper.reconcileAliases")||tx.originalOwner().equals("net.solocraft.procedures.ClassProgressionHelper.reconcileRankEntitlements")||tx.originalOwner().equals("net.solocraft.util.MageSpellProgression.removeInvalidMageSkills"))
                    &&sameClassCustody(a,b)&&a.owner().equals(first.owner())&&a.body()==first.body()&&a.level()==first.level()&&a.job()==first.job()&&a.points()==first.points()
                    &&a.observation()<b.observation()&&b.observation()>previous&&(a.learned().equals(b.learned())||(!a.learned().startsWith(".")&&b.learned().equals("."+a.learned()))),"Only original unchanged-custody utility class reconciliation may restore one sentinel");
            previous=b.observation();observed|=a.playerTick()>=first.playerTick()&&b.playerTick()<=last.playerTick()&&a.observation()>first.observation()&&b.observation()<=last.observation()&&a.learned().equals(first.learned())&&b.learned().equals(last.learned())&&!a.learned().startsWith(".")&&b.learned().equals("."+a.learned());
        }
        return observed;
    }
    public static void observeOriginalSkillSerializer(ServerPlayer p,boolean before){
        var proof=observer;if(proof==null||proof.finished||(before&&!proof.observeSerialization)||(!before&&proof.serializationBefore==null)
                ||!p.server.isSameThread()||!p.getUUID().equals(proof.owner)||p.server.getPlayerList().getPlayer(proof.owner)!=p)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(f->f.getDeclaringClass()==net.solocraft.util.JobSkillManager.class&&f.getMethodName().equals("syncJobSkills"))))return;
        if(before){require(proof.serializationBefore==null,"No nested original utility serializer");proof.serializationBefore=proof.serializerSample(p);proof.serializationBody=p;return;}
        var prior=proof.serializationBefore;proof.serializationBefore=null;var body=proof.serializationBody;proof.serializationBody=null;
        if(prior!=null){var rows=proof.initial!=null&&prior.body()!=proof.initial.body()?proof.reopenedSerializations:proof.serializations;
            require(body==p&&rows.size()<64,"Bounded original HEAD/RETURN observations per actual body required");rows.add(new Serialization("net.solocraft.util.JobSkillManager.syncJobSkills",prior,proof.serializerSample(p)));}
    }
    private static SansLevitationClientProof nativeProof(ServerPlayer p){
        var proof=observer;return proof!=null&&!proof.finished&&p!=null&&p.server.isSameThread()&&p.getUUID().equals(proof.owner)
                &&p.server.getPlayerList().getPlayer(proof.owner)==p?proof:null;
    }
    /** Test-only original Entity save/load boundary. The new body need not
     * already be in PlayerList while its real native load is running. No
     * native serializer is called here, and these rows grant no raw allowance. */
    public static void observeOriginalSaveLoad(ServerPlayer p,net.minecraft.nbt.CompoundTag tag,String boundary){
        var proof=observer;
        if(proof==null||proof.finished||!proof.observeNativeSaveLoad||p==null||tag==null||!p.server.isSameThread()||!p.getUUID().equals(proof.owner))return;
        var stack=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(16).toList());
        if(stack.stream().noneMatch(f->f.getDeclaringClass()==net.minecraft.world.entity.Entity.class
                &&f.getMethodName().equals(boundary.equals("save_return")?"saveWithoutId":"load")))return;
        if(stack.stream().noneMatch(f->f.getDeclaringClass()==net.minecraft.world.level.storage.PlayerDataStorage.class
                ||f.getDeclaringClass()==net.minecraft.server.players.PlayerList.class
                ||f.getDeclaringClass()==net.minecraft.client.server.IntegratedPlayerList.class))return;
        require(Set.of("save_return","load_head","load_return").contains(boundary)&&proof.originalSaveLoad.size()<32,"Bounded original native save/load observations required");
        long size=tag.sizeInBytes();require(size>0&&size<=1024*1024,"Bounded original native player tag required");
        String snbt=tag.toString();require(snbt.length()<=1024*1024,"Bounded original native player SNBT required");
        var row=new LinkedHashMap<String,Object>();
        row.put("boundary",boundary);row.put("owner",p.getUUID());row.put("body",System.identityHashCode(p));row.put("native_tick",p.server.getTickCount());row.put("player_tick",p.tickCount);
        row.put("world",p.level().dimension().location().toString());row.put("actual_current_player_list_body",p.server.getPlayerList().getPlayer(proof.owner)==p);
        row.put("observation",proof.observationSequence=Math.incrementExact(proof.observationSequence));row.put("actual_tag_bytes",size);row.put("original_native_tag_snbt",snbt);
        var nativeFields=tag.getCompound("neoforge:attachments").getCompound("sololeveling:player_variables");
        if(tag.hasUUID("UUID")&&nativeFields.contains("Plist",net.minecraft.nbt.Tag.TAG_STRING)
                &&List.of("Level","JOB","SkillPoints","MP").stream().allMatch(key->nativeFields.contains(key,net.minecraft.nbt.Tag.TAG_DOUBLE)&&Double.isFinite(nativeFields.getDouble(key)))){
            var fields=new LinkedHashMap<String,Object>();fields.put("owner",tag.getUUID("UUID").toString());fields.put("learned",nativeFields.getString("Plist"));
            for(var key:List.of("Level","JOB","SkillPoints","MP"))fields.put(key,nativeFields.getDouble(key));row.put("original_tag_fields",Collections.unmodifiableMap(fields));
        }
        var state=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        row.put("original_native_state_available",state!=null);
        if(state!=null){row.put("actual_raw_learned",state.Plist);row.put("actual_level",state.Level);row.put("actual_job",state.JOB);row.put("actual_points",state.SkillPoints);}
        row.put("original_stack",stack.stream().map(StackWalker.StackFrame::toString).toList());proof.originalSaveLoad.add(Collections.unmodifiableMap(row));
    }
    public static void observeOriginalUtilityIntent(ServerPlayer p,MonarchInputArbiter.Intent intent,boolean before){
        var proof=nativeProof(p);if(proof==null||intent==null||intent.action()!=MonarchInputArbiter.Action.UTILITY)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(f->f.getDeclaringClass()==RangedPlayerControls.class&&f.getMethodName().equals("intent"))))return;
        require(proof.utilityIntents.size()<8,"Bounded original utility dispatch observations required");
        proof.utilityIntents.add(Map.of("original_owner","com.huntersandgates.families.sans.ranged.RangedPlayerControls.intent","before",before,"intent",intent,"body",proof.sample(p)));
    }
    public static void observeOriginalUtilityFeedback(ServerPlayer p,String reason){
        var proof=nativeProof(p);if(proof==null||reason==null)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(f->f.getDeclaringClass()==RangedPlayerControls.class&&f.getMethodName().equals("feedback"))))return;
        require(proof.utilityFeedback.size()<16,"Bounded original utility feedback observations required");
        proof.utilityFeedback.add(Map.of("native_tick",p.server.getTickCount(),"owner",p.getUUID(),"body",System.identityHashCode(p),"original_reason",reason.substring(0,Math.min(512,reason.length()))));
    }
    public static void observeOriginalUtilitySession(Object original,MonarchInputCommand input,long tick,boolean accepted){
        var proof=observer;if(proof==null||proof.finished||input==null||input.action()!=MonarchInputArbiter.Action.UTILITY)return;
        var server=proof.mc.getSingleplayerServer();if(server==null||!server.isSameThread())return;
        var p=server.getPlayerList().getPlayer(proof.owner);if(nativeProof(p)!=proof)return;
        if(!StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(4).anyMatch(f->f.getDeclaringClass()==MonarchInputSession.class&&f.getMethodName().equals("receive"))))return;
        try{
            var field=MonarchInputHost.class.getDeclaredField("ACTIVE");field.setAccessible(true);var host=((Map<?,?>)field.get(null)).get(p);if(host==null)return;
            var owned=host.getClass().getDeclaredField("input");owned.setAccessible(true);if(owned.get(host)!=original)return;
            require(proof.utilityMessages.size()<16&&tick==server.getTickCount(),"Bounded actual original session/body/clock observations required");
            var row=new LinkedHashMap<String,Object>();row.put("original_owner","com.huntersandgates.monarch.input.MonarchInputSession.receive");row.put("command",input);row.put("accepted",accepted);row.put("body",proof.sample(p));
            for(String name:List.of("session","sequence","highestGesture","retired","lastTick","messageTick","messages")){
                var value=MonarchInputSession.class.getDeclaredField(name);value.setAccessible(true);row.put(name,value.get(original));
            }
            var done=MonarchInputSession.class.getDeclaredField("finished");done.setAccessible(true);row.put("gesture_finished",((Set<?>)done.get(original)).contains(input.gesture()));
            row.put("original_inventory_menu",p.containerMenu==p.inventoryMenu);row.put("original_listener_body",p.connection.player==p);proof.utilityMessages.add(row);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Original utility session observation API changed",failure);}
    }
    private void open(){opening=true;mc.createWorldOpenFlows().openWorld("world",()->fail(new IllegalStateException("Original verified utility world open failed")));}
    private boolean nativeMenu(){
        if(input==null||mc.screen==null)return false;
        String key=null;
        if(opening&&mc.screen instanceof BackupConfirmScreen)key="selectWorld.backupJoinSkipButton";
        else if(opening&&mc.screen instanceof ConfirmScreen&&(mc.screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||mc.screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title"))))key="gui.yes";
        if(key!=null&&!confirmations.contains(mc.screen)){
            require(confirmations.size()<8,"Bounded verified world confirmations required");var label=Component.translatable(key).getString();
            var button=mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.active&&b.visible&&b.getMessage().getString().equals(label)).findFirst().orElseThrow();
            confirmations.add(mc.screen);input.click(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0);return true;
        }
        String type=mc.screen.getClass().getName();boolean sls=type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if(mc.player!=null&&mc.player.getUUID().equals(owner)&&!confirmations.contains(mc.screen)
                &&(sls||type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen"))){
            require(confirmations.size()<8,"Bounded original native welcome confirmations required");
            int panel=Math.min(sls?590:560,mc.screen.width-36),height=Math.min(sls?318:300,mc.screen.height-36);
            int left=(mc.screen.width-panel)/2,top=(mc.screen.height-height)/2,button=(panel-44-16)/3;
            require(button>=60&&height>=200,"Original welcome layout must fit");confirmations.add(mc.screen);input.close();
            input.click(left+14+button+8+button/2.0,top+height-42+13);return true;
        }
        return false;
    }
    private boolean physicalUtilityReady(){
        if(mc.screen!=null||mc.getOverlay()!=null||mc.player==null||!mc.isWindowActive()||controls()==null
                ||GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_FOCUSED)!=GLFW.GLFW_TRUE
                ||!MonarchInputClient.motionSession(controls().session(),owner))return false;
        try{var field=MonarchInputClient.class.getDeclaredField("arbiter");field.setAccessible(true);var arbiter=field.get(null);
            var held=MonarchInputArbiter.class.getDeclaredField("suppressed");held.setAccessible(true);
            return !((Set<?>)held.get(arbiter)).contains(MonarchInputArbiter.Action.UTILITY);
        }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
    }
    private void tap(String label){
        action(label+" focus actual native window",()->input.focus());
        action(label+" begin actual native input frame readiness",()->{tapFrames.clear();watchTapFrames=true;});
        waitFor(label+" eight actual stable unobstructed input frames",()->{
            var rows=List.copyOf(tapFrames);evidence.put(label+"_latest_actual_input_frames",rows);
            if(!stableTapFrames())return false;
            evidence.put(label+"_actual_input_frames",rows);return true;
        });
        waitFor(label+" original focused unobstructed utility input ready",this::physicalUtilityReady);
        if(!label.equals("dismiss"))server(label+" sample exact native bank and arm original root observer",p->{
            if(MonarchInputHost.currentMotionSession(p).filter(firstNonce::equals).isEmpty())return false;
            var b=sample(p);require(b.sources()==0&&b.paidSource()==null,"No inherited paid source before actual activation");
            evidence.put(label+"_actual_before_root",b);arm(p);return true;
        });
        waitFor(label+" physical default F22 press",()->{
            // The preceding server observation crosses real asynchronous
            // frames; a welcome/focus event may arrive after the first gate.
            // Wait for the SAME actual physical conditions, never clear a
            // screen or synthesize focus/readiness fields to make progress.
            if(!physicalUtilityReady()||!stableTapFrames())return false;
            if(!label.equals("dismiss")){
                var server=mc.getSingleplayerServer();require(server!=null,"Original native server required before physical tap");
                int elapsed=server.getTickCount()-originalRootObserverArmedTick;
                require(originalRootObserverArmedTick>=0&&elapsed>=0&&elapsed<200,"Original200native-tick root observer expired before physical tap; no unobserved activation permitted");
            }
            evidence.put(label+"_actual_input_frames_at_press",List.copyOf(tapFrames));watchTapFrames=false;
            pressAt=ticks;input.down("F22");return true;
        });
        waitFor(label+" original GLFW utility intent and release",()->{
            require(ticks-pressAt<5,"A physical utility tap cannot become a wheel hold");
            try{var field=MonarchInputClient.class.getDeclaredField("arbiter");field.setAccessible(true);var arbiter=field.get(null);var active=MonarchInputArbiter.class.getDeclaredField("active");active.setAccessible(true);
                if(GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_F22)!=GLFW.GLFW_PRESS||!((Map<?,?>)active.get(arbiter)).containsKey(MonarchInputArbiter.Action.UTILITY))return false;
                evidence.put(label+"_actual_glfw_intent",Map.of("client_tick",ticks,"press_client_tick",pressAt,"action","UTILITY","key","F22"));input.up("F22");return true;
            }catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}
        });
        waitFor(label+" original physical key released",()->GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_F22)==GLFW.GLFW_RELEASE);
    }
    private void schedule(){
        waitFor("normal title screen",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("open original verified utility copy",()->{input=new SansNativeClientInput(mc);input.focus();open();});
        waitFor("actual original client owner and ready nonce",()->mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&controls()!=null&&mc.screen==null);
        action("retain actual first controls nonce",()->{opening=false;firstNonce=controls().session();evidence.put("first_nonce",firstNonce);});
        server("original ground resources and learned utility",p->{
            // First join can hold the integrated server for several client ticks
            // even during steady rendering. Observe a full ten seconds of native
            // player ticks and eight consecutive paced intervals before input.
            // Once pressed, every stall remains part of the original measurement.
            if(!p.onGround()||p.tickCount<200||cadenceBody!=p||stableNativeTicks<8)return false;
            var b=sample(p);if(b.mana()!=b.maximum()||b.sources()!=0)return false;physics(b);
            var ability=PowerCatalog.get().abilities().get("sans_soul_levitation");
            require(b.utility().equals("LEVITATION")&&HunterSkills.hasLearned(p,ability.name())&&com.huntersandgates.platform.PowerEvolution.canUse(p,ability),"Original saved learned available utility required; no fixture grant");
            initial=b;groundY=p.getY();observeSerialization=true;evidence.put("initial",b);evidence.put("ground_y",groundY);
            return true;
        });
        tap("activate");
        server("original physical tap actually paid and funded",p->{var b=sample(p);evidence.put("root_actual_native_poll",b);if(b.paidSource()==null||b.force()==null)return false;
            require(roots.size()==1&&b.sources()==1&&b.mana()<initial.mana(),"Exactly one paid root/source after actual key tap required");physics(b);flightSource=b.paidSource();watching=true;evidence.put("after_root",b);return true;});
        action("actual native forward and ascend keys",()->{input.down("w");input.down("space");});
        server("same original source moves actual unmounted body forward and up",p->{var b=sample(p);evidence.put("ascent_actual_native_poll",b);
            require(flightSource.equals(b.paidSource()),"Original paid utility source retired before actual requested ascent; preserve native retirement observation");
            if(b.position().y<groundY+2||b.position().subtract(initial.position()).horizontalDistanceSqr()<1)return false;
            require(flightSource.equals(b.paidSource())&&b.accepted()!=null&&b.accepted().forward()>0&&b.accepted().jumping(),"Actual keyboard direction must reach the same current source");physics(b);evidence.put("ascent",b);return true;});
        action("release actual forward and ascend keys",()->{input.up("w");input.up("space");});
        server("neutral native motion settles before hover observation",p->{var b=sample(p);if(b.accepted()==null||b.accepted().jumping()||b.accepted().forward()!=0||b.accepted().strafe()!=0||Math.abs(b.velocity().y)>.12)return false;
            if(hoverStart<0){hoverStart=b.nativeTick()+8;return false;}if(b.nativeTick()<hoverStart)return false;
            // Neutral keys can arrive while the same paid body is still
            // correcting at full ascent speed. Require actual support first.
            // Retain all transition frames. Never reset a begun hover.
            if(b.force()==null||b.force().input().jumping()||b.force().input().descending()
                    ||b.force().input().forward()!=0||b.force().input().strafe()!=0
                    ||Math.abs(b.force().desired().y)>.04)return false;
            require(b.position().y>groundY+1&&flightSource.equals(b.paidSource()),"Actually airborne original source required for hover");hoverFirst=b;hoverStart=b.nativeTick();evidence.put("hover_first",b);return true;});
        server("one hundred consecutive actual native airborne hover ticks",p->{var b=sample(p);if(b.nativeTick()-hoverStart<100)return false;
            var trace=nativeBodies.stream().filter(v->v.nativeTick()>=hoverStart&&v.nativeTick()<=b.nativeTick()).toList();
            require(trace.size()>=100,"At least100actual native observed hover body ticks required");int previous=-1;double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
            for(var v:trace){physics(v);require(previous<0||v.nativeTick()==previous+1,"No synthetic/skipped native hover ticks");previous=v.nativeTick();
                require(v.body()==initial.body()&&v.owner().equals(owner)&&flightSource.equals(v.paidSource())&&v.sources()==1&&!v.onGround()&&v.position().y>groundY+.5
                        &&v.accepted()!=null&&!v.accepted().jumping()&&!v.accepted().descending()&&v.accepted().strafe()==0&&v.accepted().forward()==0,"Same real neutral unmounted airborne body/source every hover tick");
                low=Math.min(low,v.position().y);high=Math.max(high,v.position().y);
            }
            require(high-low<=.5&&Math.abs(b.position().y-hoverFirst.position().y)<=.25&&b.mana()<hoverFirst.mana(),"Sustained physical hover must stay bounded and actually spend native upkeep");
            hoverLast=b;descentFirst=b;evidence.put("hover_last",b);evidence.put("hover_native_ticks",trace.size());evidence.put("hover_vertical_range",high-low);return true;});
        action("press actual native crouch to descend",()->input.down("Shift_L"));
        server("actual original crouch descends without changing gravity",p->{var b=sample(p);if(b.position().y>groundY+.6)return false;
            require(descentFirst.position().y-b.position().y>.5&&flightSource.equals(b.paidSource())&&b.crouching()&&b.accepted()!=null&&b.accepted().descending(),"Actual native crouch and same source must cause real descent");physics(b);descentLast=b;evidence.put("descent",b);return true;});
        action("release actual native crouch",()->input.up("Shift_L"));tap("dismiss");
        server("original utility source retired and native gravity naturally lands",p->{var b=sample(p);if(b.sources()!=0||b.paidSource()!=null||!b.onGround())return false;
            require(Math.abs(b.position().y-groundY)<.001&&b.health()==initial.health()&&roots.size()==1&&!RangedCombatRuntime.supportsPaidPersonalFlight(p),"Real normal-gravity unharmed landing with no remaining source/support required");physics(b);
            require(initial.level()==b.level()&&initial.job()==b.job()&&initial.points()==b.points()&&Objects.equals(initial.revision(),b.revision())&&rawCustody(initial,b),"Utility cannot change original skills/progression/settings");
            watching=false;landed=b;evidence.put("landed",b);return true;});
        tap("reactivate_for_logout");
        server("second original root is active before real logout",p->{var b=sample(p);if(b.paidSource()==null||b.force()==null)return false;
            require(roots.size()==2&&b.sources()==1&&!b.paidSource().equals(flightSource)&&rawCustody(initial,b),"New separately paid original source and unchanged raw custody required before actual logout");physics(b);logoutActive=b;beforeSave=b;evidence.put("logout_active",b);observeNativeSaveLoad=true;subscription.close();subscription=null;return true;});
        action("normal native disconnect and save with utility active",()->{input.close();observeSerialization=false;mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("actual utility native save closed and title restored",()->mc.getSingleplayerServer()==null&&mc.level==null&&mc.screen instanceof TitleScreen);
        action("reopen same original utility saved owner",()->{confirmations.clear();observeSerialization=true;open();});
        waitFor("original utility new body nonce actually ready",()->mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&controls()!=null&&mc.screen==null);
        server("new actual native body has no inherited source or paid force",p->{var b=sample(p);if(b.playerTick()<80)return false;
            evidence.put("reopened_actual_assertion_snapshot",b);evidence.put("reopened_original_logout_baseline",beforeSave);
            // Evaluate the original support predicate once, in the same
            // short-circuit position, while retaining its actual result.
            boolean sourceClean=b.body()!=initial.body()&&b.sources()==0&&b.paidSource()==null;
            if(sourceClean){boolean support=RangedCombatRuntime.supportsPaidPersonalFlight(p);evidence.put("reopened_original_paid_support",support);sourceClean=!support;}
            boolean unchanged=sourceClean
                    &&b.owner().equals(owner)&&b.level()==initial.level()&&b.job()==initial.job()&&b.points()==initial.points()&&Objects.equals(b.revision(),initial.revision())
                    &&b.utility().equals(initial.utility());
            if(unchanged){
                var gson=new Gson();var old=gson.toJsonTree(beforeSave).getAsJsonObject();var current=gson.toJsonTree(b).getAsJsonObject();
                var saved=gson.toJsonTree(originalSaveLoad).getAsJsonArray();var oldFormats=gson.toJsonTree(serializations).getAsJsonArray();var newFormats=gson.toJsonTree(reopenedSerializations).getAsJsonArray();
                var witness=OriginalReopenSkillCustody.explain(old,current,saved,oldFormats,newFormats);evidence.put("reopened_original_raw_custody",witness);
                if(!witness.get("mode").getAsString().equals("exact_original_logout_raw_bytes"))
                    evidence.put("reopened_original_raw_negative_controls",OriginalReopenSkillCustodyControls.verify(old,current,saved,oldFormats,newFormats));
            }
            require(unchanged,"Actual reopened native owner cannot inherit old source or change raw skills/progression/settings");physics(b);reopened=b;evidence.put("reopened",b);return true;});
        action("verify new original controls epoch and finish",()->{require(!controls().session().equals(firstNonce),"Native reconnect must rotate original controls nonce");evidence.put("reopened_nonce",controls().session());opening=false;input.close();report("passed",null);finished=true;mc.stop();});
    }
    private void nativeTick(ServerTickEvent.Post event){
        if(finished)return;
        var p=event.getServer().getPlayerList().getPlayer(owner);
        long now=System.nanoTime();
        if(p==null||p!=cadenceBody){
            cadenceBody=p;lastNativePost=now;stableNativeTicks=0;
        }else{
            long elapsed=now-lastNativePost;lastNativePost=now;
            stableNativeTicks=elapsed>=25_000_000L&&elapsed<=80_000_000L?stableNativeTicks+1:0;
            if(intervalCount++<2048)nativeIntervals.add(new NativeInterval(event.getServer().getTickCount(),p.tickCount,elapsed));
        }
        if(p==null||!watching)return;
        try{require(nativeBodies.size()<512,"Bounded actual native utility observations required");nativeBodies.add(sample(p));
            for(var paid:p.serverLevel().getEntitiesOfClass(RangedFlightController.class,p.getBoundingBox().inflate(8),e->!e.isRemoved()))
                for(var debit:paid.continuingDebits())if(debitEvents.add(debit.event())){
                    require(upkeep.size()<64&&debit.paidMana()>0&&debit.beforeMana()-debit.afterMana()==debit.paidMana(),"Bounded opaque actual positive native upkeep receipts required");
                    upkeep.add(new Upkeep(debit.event(),owner,paid.getUUID(),debit.nativeTick(),debit.paidMana(),debit.beforeMana(),debit.afterMana()));
                }
        }catch(Throwable failure){mc.execute(()->fail(failure));}
    }
    private boolean stableTapFrames(){
        return tapFrames.size()==8&&frames-tapFrames.getLast().renderFrame()<=1
                &&tapFrames.stream().mapToLong(TapFrame::postToPostNanos).average().orElseThrow()<=80_000_000;
    }
    private void beginFrame(RenderFrameEvent.Pre event){actualFrameStarted=System.nanoTime();}
    private void render(RenderFrameEvent.Post event){
        if(finished)return;frames++;long post=System.nanoTime(),previous=lastFramePost;lastFramePost=post;
        if(watchTapFrames){
            long duration=post-actualFrameStarted,interval=post-previous;
            boolean world=mc.player!=null&&mc.level!=null&&mc.player.getUUID().equals(owner)&&!mc.isPaused()
                    &&mc.screen==null&&mc.getOverlay()==null&&mc.isWindowActive();
            if(!world||actualFrameStarted<=0||previous<=0||duration<=0||duration>100_000_000||interval<=0||interval>120_000_000
                    ||!tapFrames.isEmpty()&&ticks-tapFrames.getLast().clientTick()>2)tapFrames.clear();
            else{if(tapFrames.size()==8)tapFrames.removeFirst();tapFrames.addLast(new TapFrame(ticks,frames,duration,interval));}
        }
        if(watching&&mc.player!=null&&mc.level!=null&&clientBodies.size()<512){var p=mc.player;var row=new LinkedHashMap<String,Object>();
            row.put("frame",frames);row.put("client_tick",ticks);row.put("position",p.position());row.put("velocity",p.getDeltaMovement());row.put("on_ground",p.onGround());
            row.put("observed_native_tick",mc.getSingleplayerServer().getTickCount());
            row.put("no_gravity",p.isNoGravity());row.put("no_physics",p.noPhysics);row.put("flying",p.getAbilities().flying);row.put("passenger",p.isPassenger());row.put("gravity",p.getGravity());
            row.put("forward",p.input.forwardImpulse);row.put("strafe",p.input.leftImpulse);row.put("jumping",p.input.jumping);row.put("descending",p.input.shiftKeyDown);
            row.put("original_jump_key_down",mc.options.keyJump.isDown());
            row.put("sans_owns_jump_input",com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient.ownsJumpInput());
            row.put("actual_paid_neutral_support",com.huntersandgates.families.sans.client.ranged.RangedFlightInputClient.neutralSupportObservation());
            row.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());clientBodies.add(row);
        }
    }
    private void tick(ClientTickEvent.Post event){
        if(finished||inTick)return;inTick=true;ticks++;
        try{require(System.nanoTime()-started<300_000_000_000L,"Original five-minute client fixture guard required");if(nativeMenu())return;
            if(current==null){current=steps.poll();if(current==null)return;stepStarted=System.nanoTime();report("running",null);}
            require(System.nanoTime()-stepStarted<90_000_000_000L,"Original ninety-second client step guard: "+current.name());
            if(current.run().getAsBoolean()){checks.add(current.name());current=null;}
        }catch(Throwable failure){fail(failure);}finally{inTick=false;}
    }
    private void report(String status,Throwable failure){
        try{var r=new LinkedHashMap<String,Object>(evidence);r.put("status",status);r.put("checks",List.copyOf(checks));r.put("current_step",current==null?"":current.name());
            r.put("original_input_boundary_trace",SansOriginalInputTrace.snapshot());
            r.put("reopened_native_serializations",List.copyOf(reopenedSerializations));r.put("reopened_native_class_serializations",List.copyOf(reopenedClassSerializations));
            r.put("original_native_save_load_boundaries",List.copyOf(originalSaveLoad));
            r.put("integrated_server_intervals",List.copyOf(nativeIntervals));
            r.put("client_ticks",ticks);r.put("render_frames",frames);r.put("native_bodies",List.copyOf(nativeBodies));r.put("client_bodies",List.copyOf(clientBodies));r.put("roots",List.copyOf(roots));
            r.put("actual_original_utility_intents",List.copyOf(utilityIntents));r.put("actual_original_utility_feedback",List.copyOf(utilityFeedback));r.put("actual_original_utility_messages",List.copyOf(utilityMessages));r.put("native_serializations",List.copyOf(serializations));r.put("native_class_serializations",List.copyOf(classSerializations));r.put("upkeep",List.copyOf(upkeep));if(input!=null)r.put("actual_native_input_command_timings",input.commandTimings());if(failure!=null){r.put("failure",failure.toString());
                r.put("failure_actual_client_context",Map.of("screen",mc.screen==null?"none":mc.screen.getClass().getName(),"screen_title",mc.screen==null?"none":mc.screen.getTitle().getString(),
                        "overlay",mc.getOverlay()==null?"none":mc.getOverlay().getClass().getName(),"window_active",mc.isWindowActive(),"glfw_focused",GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_FOCUSED),"original_root_observer_armed_tick",originalRootObserverArmedTick));
            }
            Files.writeString(output.resolve("result.json"),JSON.toJson(r)+"\n");
        }catch(Exception failureToReport){throw new IllegalStateException(failureToReport);}
    }
    private void fail(Throwable failure){
        if(finished)return;
        try{report("failed",failure);}finally{
            finished=true;
            // NativeCastCommits.Watch.close is SERVER-thread-owned. Never
            // let a diagnostic cleanup throw on the client and skip stop.
            var watch=subscription;subscription=null;var server=mc.getSingleplayerServer();
            try{if(watch!=null&&server!=null)server.execute(watch::close);}
            finally{try{if(input!=null)input.close();}finally{mc.stop();}}
        }
    }
}
