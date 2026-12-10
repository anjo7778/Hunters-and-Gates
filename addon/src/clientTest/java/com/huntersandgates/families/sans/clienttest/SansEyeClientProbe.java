package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.appearance.*;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.client.SansCastClient;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Disposable client-world acceptance of the existing cosmetic Eye settings.
 * Owner commands, native hotbar payments, decoded packets, real production eye
 * submissions and framebuffer captures remain separate observations. No draw,
 * server reply, source lifetime or payment is manufactured. Mastery stages are
 * explicit disposable fixture data; this is no earning or playthrough proof.
 */
public final class SansEyeClientProbe {
    public static final String SOURCE="sans_twin_blasters";
    private static final String PREFIX="probe_"+SOURCE+"_eye_";
    private static final SansEyeSettings SAVED=new SansEyeSettings(SansEyeSettings.Mode.ALWAYS_ON,SansEyeSettings.Side.RIGHT);
    private static SansEyeClientProbe instance;
    private final Minecraft mc=Minecraft.getInstance();
    private ClientLevel observedWorld;
    private ClientPacketListener observedConnection;
    private IntegratedServer observedServer;
    private int epoch;
    private long wireSequence;
    private Wire wire;
    private volatile String appliedSettings="";
    private volatile String mastery="TRANSCENDENT";
    private volatile boolean combat;
    private volatile Map<String,Object> payment=Map.of();
    private volatile NativeCastCommits.Receipt receipt;
    private NativeCastCommits.Subscription watch;
    private CompoundTag originalProgression,fixtureProgression;
    private SansEyeSettings originalSettings;
    private String originalSlot,originalFamily;
    private double originalLevel,originalMana,originalManaCache,originalPage;
    private boolean originalCombat,originalVanilla;
    private CameraType originalCamera;
    private boolean originalGui,view,pressing,disconnected,pulseWindow;
    private int pressTicks;
    private long wireBefore;
    private List<String> commands=List.of();
    private Draw building,lastDraw;
    private Layer pass;
    private Window window;
    private ModeWindow waitingMode;
    private ServerPlayer savedPlayer;
    private ClientLevel savedWorld;
    private ClientPacketListener savedConnection;
    private IntegratedServer savedServer;
    private int savedEpoch;
    private volatile boolean serverRejoined,restored;
    private volatile String savedSettings="",rejoinedSettings="";
    private final Set<String> captured=new HashSet<>();
    private final Map<String,Map<String,Object>> readiness=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> modeSynchronization=new LinkedHashMap<>();
    private static final int PULSE_DIAGNOSTIC_BYTES=4096;
    private static final com.google.gson.Gson PULSE_DIAGNOSTIC_JSON=new com.google.gson.GsonBuilder().setPrettyPrinting().create();
    private Window pulseObservedWindow;
    private Map<String,Object> pulsePreceding=Map.of(),pulseFirstGap=Map.of(),pulseCapturedWindow=Map.of();
    private boolean pulseDiagnosticSealed,pulseDiagnosticOverflow;
    private long pulseCapturedFrame=-1;
    private String pulseDiagnosticFailure="none";
    private final Map<String,Map<String,Object>> capturedWindowGaps=new LinkedHashMap<>();
    private static final int MAX_NATIVE_EVENTS=32,MAX_NATIVE_GAP_SPANS=6;
    private final ArrayDeque<Map<String,Object>> nativeEvents=new ArrayDeque<>();
    private final Map<String,Map<String,Object>> capturedNativeGaps=new LinkedHashMap<>();
    private long nativeEventSequence,nativeAccepted,nativeIgnored,nativeUnknown,nativeTicks,nativeInvalidations,nativeClockDecreases,nativeErrors;
    private String firstNativeError="";
    private NativeSnapshot lastNativeClock,lastNativeLookup,lastNativeTickBefore,lastNativeTickAfter;

    /** Test-only values read from the actual cache; no native entity or world is retained here. */
    public record NativeSnapshot(int nativeWorldToken,int clientWorldToken,int playerWorldToken,
            boolean nativeWorldPresent,boolean nativeWorldMatchesClient,boolean nativeWorldMatchesPlayer,
            boolean playerPresent,boolean playerIsLocal,boolean trackedEntityPresent,boolean trackedEntityIsPlayer,
            boolean playerRemoved,boolean playerAlive,int cacheSize,boolean snapshotPresent,boolean snapshotReadable,
            SansEyeStateNetwork.State state,boolean stateMatchesPlayer,boolean receiptFresh45,boolean receiptFresh80,long nativeTick,long clientTick,String accessFailure){
        Map<String,Object> data(){
            var out=new LinkedHashMap<String,Object>();
            out.put("native_world_identity_token",nativeWorldToken);out.put("client_world_identity_token",clientWorldToken);
            out.put("player_world_identity_token",playerWorldToken);out.put("identity_token_scope","System.identityHashCode; equality flags use actual object identity");
            out.put("native_world_present",nativeWorldPresent);out.put("native_world_matches_client",nativeWorldMatchesClient);
            out.put("native_world_matches_player",nativeWorldMatchesPlayer);out.put("player_present",playerPresent);out.put("player_is_local",playerIsLocal);
            out.put("tracked_entity_present",trackedEntityPresent);out.put("tracked_entity_is_player",trackedEntityIsPlayer);
            out.put("player_removed",playerRemoved);out.put("player_alive",playerAlive);out.put("cache_size",cacheSize);
            out.put("snapshot_present",snapshotPresent);out.put("snapshot_readable",snapshotReadable);
            out.put("cached_state",nativeStateData(state));out.put("cached_state_matches_player",stateMatchesPlayer);
            out.put("native_game_tick",nativeTick);out.put("client_game_tick",clientTick);
            if(snapshotPresent&&snapshotReadable){out.put("receipt_clock_scope","session-local unpaused client ticks");out.put("cached_receipt_fresh_45",receiptFresh45);out.put("cached_receipt_fresh_80",receiptFresh80);}
            if(!accessFailure.isEmpty())out.put("access_failure",accessFailure);
            var conditions=new ArrayList<String>();
            if(!nativeWorldPresent)conditions.add("native_world_absent");
            if(!nativeWorldMatchesClient)conditions.add("native_world_differs_from_client");
            if(!nativeWorldMatchesPlayer)conditions.add("native_world_differs_from_player");
            if(!playerPresent)conditions.add("player_absent");else{
                if(!playerIsLocal)conditions.add("player_not_local");if(!trackedEntityIsPlayer)conditions.add("tracked_entity_not_player");
                if(playerRemoved)conditions.add("player_removed");if(!playerAlive)conditions.add("player_not_alive");
            }
            if(!snapshotPresent)conditions.add("native_snapshot_absent");
            else if(!snapshotReadable)conditions.add("native_snapshot_read_unavailable");
            else if(state!=null){
                if(!stateMatchesPlayer)conditions.add("cached_owner_or_id_differs");if(!state.pulses())conditions.add("cached_pulses_false");
                if(!receiptFresh45)conditions.add("cached_receipt_not_fresh_for_steady");
                if(!receiptFresh80)conditions.add("cached_receipt_not_fresh_for_eviction");
            }
            out.put("observed_conditions_not_causal_verdict",List.copyOf(conditions));return Map.copyOf(out);
        }
    }

    private static Map<String,Object> nativeStateData(SansEyeStateNetwork.State state){
        return state==null?Map.of():Map.of("entity_id",state.entityId(),"owner",state.owner().toString(),"pulses",state.pulses(),
                "steady",state.steady(),"argb",state.argb(),"side",state.side().name().toLowerCase(Locale.ROOT));
    }
    public static boolean nativeDiagnosticsActive(){return instance!=null&&instance.view;}
    public static boolean nativeReceiveDiagnosticsActive(SansEyeStateNetwork.State state){
        return nativeDiagnosticsActive()&&instance.mc.player!=null&&state.entityId()==instance.mc.player.getId()
                &&state.owner().equals(instance.mc.player.getUUID());
    }
    public static boolean nativeLookupDiagnosticsActive(AbstractClientPlayer player){return nativeDiagnosticsActive()&&activeLayer(player)!=null;}
    public static void nativeDiagnosticError(String site,Throwable error){
        var self=instance;if(self==null||!self.view)return;self.nativeErrors++;
        if(self.firstNativeError.isEmpty())self.firstNativeError=site+": "+error.getClass().getName();
    }
    public static void nativeReceive(SansEyeStateNetwork.State requested,NativeSnapshot before,NativeSnapshot after,boolean snapshotChanged){
        if(!nativeDiagnosticsActive())return;var self=instance;
        boolean readable=after.snapshotReadable();boolean accepted=readable&&snapshotChanged&&after.state()==requested;
        String outcome=!readable?"unavailable":accepted?"accepted":"ignored_or_unchanged";
        if(!readable)self.nativeUnknown++;else if(accepted)self.nativeAccepted++;else self.nativeIgnored++;
        self.nativeClock(before,"receive_before");self.nativeClock(after,"receive_after");
        self.nativeEvent("receive",Map.of("outcome",outcome,"requested_state",nativeStateData(requested),
                "snapshot_identity_changed",snapshotChanged,"stored_requested_state_instance",after.state()==requested,
                "before",before.data(),"after",after.data()));
    }
    public static void nativeTick(NativeSnapshot before,NativeSnapshot after,boolean snapshotChanged){
        if(!nativeDiagnosticsActive())return;var self=instance;self.nativeTicks++;
        self.lastNativeTickBefore=before;self.lastNativeTickAfter=after;
        self.nativeClock(before,"tick_before");self.nativeClock(after,"tick_after");
        if(before.snapshotPresent()&&!after.snapshotPresent()){
            self.nativeInvalidations++;self.nativeEvent("snapshot_removed_during_native_tick",Map.of("before",before.data(),"after",after.data()));
        }else if(snapshotChanged)self.nativeEvent("snapshot_changed_during_native_tick",Map.of("before",before.data(),"after",after.data()));
    }
    public static void nativeLookup(AbstractClientPlayer player,NativeSnapshot snapshot){
        var draw=activeLayer(player);if(!nativeDiagnosticsActive()||draw==null)return;
        draw.nativeSnapshot=snapshot;instance.lastNativeLookup=snapshot;instance.nativeClock(snapshot,"cue_lookup");
    }
    private void nativeClock(NativeSnapshot current,String site){
        if(lastNativeClock!=null&&lastNativeClock.nativeWorldPresent()&&current.nativeWorldPresent()
                &&lastNativeClock.nativeWorldToken()==current.nativeWorldToken()&&current.nativeTick()<lastNativeClock.nativeTick()){
            nativeClockDecreases++;nativeEvent("native_game_tick_decreased",Map.of("site",site,"before",lastNativeClock.data(),"after",current.data()));
        }
        lastNativeClock=current;
    }
    private void nativeEvent(String kind,Map<String,Object> details){
        var event=new LinkedHashMap<String,Object>();event.put("sequence",++nativeEventSequence);event.put("frame",SansCastClient.frame());
        event.put("world_epoch",epoch);event.put("window",window==null?"setup":window.reason);event.put("kind",kind);event.putAll(details);
        if(nativeEvents.size()==MAX_NATIVE_EVENTS)nativeEvents.removeFirst();nativeEvents.addLast(Map.copyOf(event));
    }
    private static List<Map<String,Object>> recentNativeEvents(){
        if(instance==null)return List.of();var result=new ArrayList<Map<String,Object>>(4);var iterator=instance.nativeEvents.descendingIterator();
        while(iterator.hasNext()&&result.size()<4)result.add(iterator.next());Collections.reverse(result);return List.copyOf(result);
    }
    private Map<String,Object> nativeDiagnostic(){
        var out=new LinkedHashMap<String,Object>();out.put("scope","passive cache observations while Eye view is active; no causal verdict or acceptance changes");
        out.put("receive_accepted",nativeAccepted);out.put("receive_ignored_or_unchanged",nativeIgnored);out.put("receive_unavailable",nativeUnknown);
        out.put("ticks_observed",nativeTicks);out.put("tick_snapshot_removals",nativeInvalidations);out.put("observed_game_tick_decreases",nativeClockDecreases);
        out.put("events_observed",nativeEventSequence);out.put("event_limit",MAX_NATIVE_EVENTS);out.put("recent_events",List.copyOf(nativeEvents));
        out.put("observation_errors",nativeErrors);out.put("first_observation_error",firstNativeError);
        out.put("last_cue_lookup",lastNativeLookup==null?Map.of():lastNativeLookup.data());
        out.put("last_tick_before",lastNativeTickBefore==null?Map.of():lastNativeTickBefore.data());
        out.put("last_tick_after",lastNativeTickAfter==null?Map.of():lastNativeTickAfter.data());return Map.copyOf(out);
    }

    private record Wire(SansEyeStateNetwork.State state,long sequence,int epoch,long tick){}
    private record Layer(long frame,String renderer,AbstractClientPlayer player){}
    private record ModeWindow(String reason,boolean visible,boolean hasCast){}
    private static final class Draw {
        long frame,tick;String renderer="",player="",side="none",kind="NONE";
        int layerCalls,quads,sourceId,coreArgb;boolean steady;double opacity;
        // Passive native return observations, serialized only for the first gap.
        boolean cueQueried,ordinaryLayerReturned,canRenderAfter,headVisibleAfter;
        int playerRendererResult=-1;
        float layerPartial;
        SansEyePulse.Cue returnedCue;
        // Capture the original lookup return, not a second map query. The snapshot is immutable.
        boolean settingsRead,queryPlayerLevelMatches,queryClientLevelMatches,queryAlive,queryRemoved;
        Object settingsSnapshot;
        Wire queryWire;
        long queryTick=-1;
        NativeSnapshot nativeSnapshot;
        Map<String,Object> gapPredicates(){
            var out=new LinkedHashMap<String,Object>();
            out.put("actual_cue_query_returned",cueQueried);
            if(cueQueried){
                out.put("actual_settings_lookup_executed",settingsRead);
                out.put("actual_settings_lookup_snapshot",settingsSnapshot==null?"absent":settingsSnapshot.toString());
                out.put("wire_at_cue_return",wireData(queryWire));
                out.put("client_world_tick_at_cue_return",queryTick);
                out.put("cached_level_matches_player",queryPlayerLevelMatches);
                out.put("cached_level_matches_client",queryClientLevelMatches);
                out.put("player_alive_at_cue_return",queryAlive);
                out.put("player_removed_at_cue_return",queryRemoved);
            }
            if(returnedCue!=null){
                out.put("returned_cue",Map.of("kind",returnedCue.kind().name(),"age",returnedCue.age(),
                        "lifetime",returnedCue.lifetime(),"source_id",returnedCue.sourceId(),
                        "side",returnedCue.side().name(),"steady",returnedCue.steady(),
                        "argb",returnedCue.argb(),"valid",returnedCue.valid()));
            }
            out.put("ordinary_layer_returned",ordinaryLayerReturned);
            if(ordinaryLayerReturned){
                out.put("can_render_after",canRenderAfter);out.put("head_visible_after",headVisibleAfter);
                out.put("native_partial_tick",Float.toString(layerPartial));
                out.put("computed_cue_opacity",SansEyePulse.opacity(returnedCue,layerPartial));
            }
            out.put("player_renderer_returned",playerRendererResult>=0);
            if(playerRendererResult>=0)out.put("player_renderer_quads",playerRendererResult);
            if(nativeSnapshot!=null)out.put("native_cache_at_cue_lookup",nativeSnapshot.data());
            return Map.copyOf(out);
        }
        List<Double> center=List.of();float[] head=new float[0];Map<String,Object> cast=Map.of();
        // These passive inputs never enter the accepted draw/window schemas.
        int pulsePartials,pulseCueReturns,pulseRenderCalls,pulsePartialLayer,pulseCueLayer,pulseRenderLayer;
        double pulseLayerPartial,pulseCuePartial,pulseRenderPartial;
        boolean pulseCueHasPartial,pulseRenderCueMatches;
        SansEyePulse.Cue pulseCue;
        Map<String,Object> data(){
            var out=new LinkedHashMap<String,Object>();out.put("frame",frame);out.put("world_tick",tick);
            out.put("renderer",renderer);out.put("player",player);out.put("layer_calls",layerCalls);out.put("quads",quads);
            out.put("steady",steady);out.put("kind",kind);out.put("source_id",sourceId);out.put("side",side);
            out.put("opacity",opacity);out.put("core_argb",coreArgb);out.put("center",center);out.put("head_matrix",head);
            out.put("cast",cast);out.put("camera","third_person_front");return Map.copyOf(out);
        }
    }
    private static final class Window {
        final String reason;
        long first,last;int samples,layerFrames,drawFrames,castFrames;double minimum=1;
        Map<String,Object> firstLayerGap=Map.of(),firstGeometryGap=Map.of(),firstOpacityGap=Map.of();
        final ArrayDeque<NativeCueGap> nativeGaps=new ArrayDeque<>();
        NativeCueGap firstNativeGap,openNativeGap;
        long nativeGapFrames,nativeGapCount,lastNativeFrame=-1;
        Window(String reason){this.reason=reason;}
        void observe(long frame,Draw draw){
            if(frame==last)return;if(samples++==0)first=frame;last=frame;
            if(draw!=null&&draw.frame==frame&&draw.layerCalls>0){
                layerFrames++;if(draw.quads>0)drawFrames++;if(!draw.cast.isEmpty())castFrames++;
                minimum=Math.min(minimum,draw.opacity);
            }else minimum=0;
        }
        Map<String,Object> data(){return Map.of("first_frame",first,"last_frame",last,"samples",samples,
                "layer_frames",layerFrames,"draw_frames",drawFrames,"cast_frames",castFrames,"minimum_opacity",minimum);}
        void diagnose(long frame,Draw draw,Wire wire){
            boolean current=draw!=null&&draw.frame==frame;
            if((!current||draw.layerCalls<1)&&firstLayerGap.isEmpty())firstLayerGap=gap(frame,draw,wire);
            if((!current||draw.quads==0)&&firstGeometryGap.isEmpty())firstGeometryGap=gap(frame,draw,wire);
            if((!current||draw.opacity<.749999)&&firstOpacityGap.isEmpty())firstOpacityGap=gap(frame,draw,wire);
        }
        Map<String,Object> gaps(){
            return Map.of("layer",firstLayerGap,"geometry",firstGeometryGap,"steady_opacity",firstOpacityGap);
        }
        private static Map<String,Object> gap(long frame,Draw draw,Wire wire){
            return Map.of("frame",frame,"matching_draw",draw!=null&&draw.frame==frame,
                    "draw",draw==null?Map.of():draw.data(),"wire",wireData(wire),
                    "native_predicates",draw!=null&&draw.frame==frame?draw.gapPredicates():Map.of());
        }
        void observeNativeGap(long frame,Draw draw,Wire wire){
            if(lastNativeFrame==frame)return;lastNativeFrame=frame;
            boolean missing=wire!=null&&wire.state().steady()&&draw!=null&&draw.frame==frame&&draw.cueQueried&&draw.returnedCue==null;
            if(!missing){openNativeGap=null;return;}
            nativeGapFrames++;
            if(openNativeGap==null||openNativeGap.lastFrame+1!=frame){
                openNativeGap=new NativeCueGap(frame,draw,wire);nativeGapCount++;
                if(firstNativeGap==null)firstNativeGap=openNativeGap;
                if(nativeGaps.size()==MAX_NATIVE_GAP_SPANS)nativeGaps.removeFirst();nativeGaps.addLast(openNativeGap);
            }else openNativeGap.update(frame,draw,wire);
        }
        Map<String,Object> nativeGapData(){
            return Map.of("scope","actual null cue while latest decoded wire requests steady; conditions are observations, not causes",
                    "missing_cue_frames",nativeGapFrames,"span_count",nativeGapCount,"recent_span_limit",MAX_NATIVE_GAP_SPANS,
                    "first_span",firstNativeGap==null?Map.of():firstNativeGap.data(),
                    "recent_spans",nativeGaps.stream().map(NativeCueGap::data).toList(),"last_span_open",openNativeGap!=null);
        }
    }

    private static final class NativeCueGap {
        final long firstFrame,firstTick;final Map<String,Object> firstObservation;
        long lastFrame,lastTick,frames;NativeSnapshot lastSnapshot;Wire lastWire;
        NativeCueGap(long frame,Draw draw,Wire wire){
            firstFrame=frame;firstTick=draw.tick;
            firstObservation=Map.of("native_predicates",draw.gapPredicates(),"wire",wireData(wire),"recent_native_events",recentNativeEvents());
            update(frame,draw,wire);
        }
        void update(long frame,Draw draw,Wire wire){lastFrame=frame;lastTick=draw.tick;frames++;lastSnapshot=draw.nativeSnapshot;lastWire=wire;}
        Map<String,Object> data(){return Map.of("first_frame",firstFrame,"last_frame",lastFrame,"frames",frames,
                "first_world_tick",firstTick,"last_world_tick",lastTick,"first_observation",firstObservation,
                "last_native_cache",lastSnapshot==null?Map.of():lastSnapshot.data(),"last_wire",wireData(lastWire));}
    }

    public static void plan(Host host){
        require(instance==null,"Eye client fixture planned twice");instance=new SansEyeClientProbe();
        NeoForge.EVENT_BUS.addListener(SansEyeClientProbe::frame);
        NeoForge.EVENT_BUS.addListener(SansEyeClientProbe::tick);
        NeoForge.EVENT_BUS.addListener(SansEyeClientProbe::distance);
        instance.scenarios(host);
    }
    private static void tick(ClientTickEvent.Pre event){
        if(instance==null)return;var self=instance;self.world();
        if(self.pressing&&self.mc.screen==null)self.mc.options.keyHotbarSlots[0].setDown(self.pressTicks++%8<2);
    }
    private static void distance(CalculateDetachedCameraDistanceEvent event){
        if(instance!=null&&instance.view)event.setDistance(2.5f);
    }
    public static boolean legacyPulseOnlyReady(){return instance!=null&&instance.wire!=null
            &&instance.wire.state().pulses()&&!instance.wire.state().steady();}
    private void world(){
        var connection=mc.getConnection();var server=mc.getSingleplayerServer();
        if(mc.level==null){
            if(observedConnection!=null&&observedServer!=null&&connection==null&&server==null)disconnected=true;
            return;
        }
        // Dimension travel creates a ClientLevel within the same actual session.
        // Only observed non-null connection/server identity changes advance its epoch.
        boolean sessionChanged=connection!=null&&server!=null
                &&(connection!=observedConnection||server!=observedServer);
        if(sessionChanged){observedConnection=connection;observedServer=server;epoch++;}
        if(mc.level!=observedWorld||sessionChanged){observedWorld=mc.level;wire=null;building=null;lastDraw=null;pass=null;}
    }
    private boolean rejoinedSession(){
        return savedConnection!=null&&savedServer!=null&&mc.getConnection()!=null&&mc.getSingleplayerServer()!=null
                &&mc.getConnection()!=savedConnection&&mc.getSingleplayerServer()!=savedServer
                &&mc.getConnection()==observedConnection&&mc.getSingleplayerServer()==observedServer;
    }

    /** Called only by a passive test mixin at the unchanged decoded-state receiver. */
    public static void received(SansEyeStateNetwork.State state){
        if(instance==null)return;var self=instance;self.world();
        if(self.mc.player==null||self.mc.level==null||state.entityId()!=self.mc.player.getId()
                ||!state.owner().equals(self.mc.player.getUUID()))return;
        self.wire=new Wire(state,++self.wireSequence,self.epoch,self.mc.level.getGameTime());
    }
    /** Entered by the actual ordinary or Epic Fight player eye layer, never by a test render. */
    public static void beginLayer(AbstractClientPlayer player,String renderer){
        if(instance==null||!instance.view||player!=instance.mc.player)return;var self=instance;
        long frame=SansCastClient.frame();
        if(self.building==null||self.building.frame!=frame){self.building=new Draw();self.building.frame=frame;}
        var draw=self.building;draw.layerCalls++;draw.renderer=renderer;draw.player=player.getUUID().toString();draw.tick=player.level().getGameTime();
        self.pass=new Layer(frame,renderer,player);
    }
    public static void endLayer(AbstractClientPlayer player){
        if(instance!=null&&instance.pass!=null&&instance.pass.player()==player)instance.pass=null;
    }
    private static Draw activeLayer(AbstractClientPlayer player){
        var self=instance;
        if(self==null||self.pass==null||self.pass.player()!=player||self.building==null
                ||self.building.frame!=self.pass.frame())return null;
        return self.building;
    }
    public static void actualSettingsLookup(Object key,Object snapshot){
        if(!(key instanceof AbstractClientPlayer player))return;
        var draw=activeLayer(player);if(draw==null)return;
        draw.settingsRead=true;draw.settingsSnapshot=snapshot;
    }
    public static void actualCueReturn(AbstractClientPlayer player,SansEyePulse.Cue cue,ClientLevel cachedLevel){
        var draw=activeLayer(player);if(draw==null)return;
        draw.cueQueried=true;draw.returnedCue=cue;
        draw.queryWire=instance.wire;
        draw.queryTick=cachedLevel==null?-1:cachedLevel.getGameTime();
        draw.queryPlayerLevelMatches=player.level()==cachedLevel;
        draw.queryClientLevelMatches=instance.mc.level==cachedLevel;
        draw.queryAlive=player.isAlive();draw.queryRemoved=player.isRemoved();
    }
    public static void actualPlayerRendererReturn(AbstractClientPlayer player,int quads){
        var draw=activeLayer(player);if(draw!=null)draw.playerRendererResult=quads;
    }
    public static void ordinaryLayerReturn(AbstractClientPlayer player,boolean canRender,boolean headVisible,float partial){
        var draw=activeLayer(player);if(draw==null)return;
        draw.ordinaryLayerReturned=true;draw.canRenderAfter=canRender;draw.headVisibleAfter=headVisible;
        draw.layerPartial=partial;
    }
    public static void eye(PoseStack pose,SansEyePulse.Cue cue,double partialTick){
        if(instance==null||instance.pass==null||instance.building==null||cue==null)return;
        var draw=instance.building;draw.steady=cue.steady();draw.kind=cue.kind().name();draw.sourceId=cue.sourceId();
        draw.side=cue.side().name().toLowerCase(Locale.ROOT);draw.opacity=SansEyePulse.opacity(cue,partialTick);
        draw.head=pose.last().pose().get(new float[16]);
        instance.observePulseRenderer(cue,partialTick);
    }
    /** Observes the real billboard return after its vertices have entered the production buffer. */
    public static void billboard(ResourceLocation mask,Vec3 center,double width,int argb,int submitted){
        if(instance==null||instance.pass==null||instance.building==null||submitted<=0
                ||!mask.equals(SansEffectTexture.EYE_FLARE.location()))return;
        var draw=instance.building;draw.quads+=submitted;
        if(Math.abs(width-.048)<1e-9){draw.coreArgb=argb;draw.center=List.of(center.x,center.y,center.z);}
    }
    private static void frame(RenderLevelStageEvent event){
        if(instance==null||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;var self=instance;
        if(!self.view||self.mc.level==null||self.mc.player==null||self.mc.screen!=null)return;
        require(self.mc.options.getCameraType()==CameraType.THIRD_PERSON_FRONT,"Eye fixture lost its actual front camera");
        long frame=SansCastClient.frame();var draw=self.building;
        if(draw!=null&&draw.frame==frame){
            draw.cast=self.cast();
            // No submitted vertices is an actual no-eye frame, not a private cue assertion.
            if(draw.quads==0){draw.kind="NONE";draw.side="none";draw.sourceId=0;draw.steady=false;draw.opacity=0;
                draw.coreArgb=0;draw.center=List.of();draw.head=new float[0];}
            self.lastDraw=draw;
        }
        if(self.waitingMode!=null){
            // A decoded mode packet is not yet a submitted player-layer frame.
            // Start once, within the existing capture deadline, on the first
            // actual matching draw. Every subsequent frame remains mandatory.
            if(!self.modeSynchronized(self.waitingMode))return;
            self.window=new Window(self.waitingMode.reason());self.waitingMode=null;
        }
        if(self.window!=null&&(!self.pulseWindow||self.window.samples>0
                ||draw!=null&&draw.frame==frame&&draw.quads>0&&!draw.cast.isEmpty())){
            self.window.observe(frame,draw);
            self.window.diagnose(frame,draw,self.wire);
            self.observePulseWindow(frame,draw);
            try{self.window.observeNativeGap(frame,draw,self.wire);}catch(Throwable error){nativeDiagnosticError("gap_observation",error);}
        }
    }
    /** Observe the actual native-humanoid invocation, including an early return before renderEye. */
    public static void layerPartial(AbstractClientPlayer player,double partialTick){
        var self=instance;if(self==null)return;
        try{
            if(!self.pulseLayer(player))return;
            var draw=self.building;draw.pulsePartials++;draw.pulseLayerPartial=partialTick;draw.pulsePartialLayer=draw.layerCalls;
        }catch(RuntimeException failure){self.pulseFailure(failure);}
    }
    /** Non-canceling RETURN observation; never asks production for another cue. */
    public static void returnedCue(AbstractClientPlayer player,SansEyePulse.Cue cue){
        var self=instance;if(self==null)return;
        try{
            if(!self.pulseLayer(player))return;
            var draw=self.building;
            if(++draw.pulseCueReturns==1){
                draw.pulseCue=cue;draw.pulseCueLayer=draw.layerCalls;
                draw.pulseCueHasPartial=draw.pulsePartials>0&&draw.pulsePartialLayer==draw.layerCalls;
                draw.pulseCuePartial=draw.pulseLayerPartial;
            }
        }catch(RuntimeException failure){self.pulseFailure(failure);}
    }
    private boolean pulseLayer(AbstractClientPlayer player){
        return !pulseDiagnosticSealed&&pulseWindow&&window!=null&&view&&player==mc.player
                &&pass!=null&&pass.player()==player&&pass.renderer().equals("native_humanoid")
                &&pass.frame()==SansCastClient.frame()&&building!=null&&building.frame==pass.frame();
    }
    private void observePulseRenderer(SansEyePulse.Cue cue,double partialTick){
        try{
            if(!pulseLayer(mc.player))return;
            var draw=building;
            if(++draw.pulseRenderCalls==1){
                draw.pulseRenderPartial=partialTick;draw.pulseRenderLayer=draw.layerCalls;
                draw.pulseRenderCueMatches=draw.pulseCueReturns>0&&draw.pulseCue==cue&&draw.pulseCueLayer==draw.layerCalls;
            }
        }catch(RuntimeException failure){pulseFailure(failure);}
    }
    private void observePulseWindow(long frame,Draw draw){
        try{
            if(pulseDiagnosticSealed||!pulseWindow||window==null)return;
            if(pulseObservedWindow==null)pulseObservedWindow=window;
            if(pulseObservedWindow!=window){if(pulseDiagnosticFailure.equals("none"))pulseDiagnosticFailure="unexpected_pulse_window";return;}
            if(!pulseFirstGap.isEmpty())return;
            var sample=pulseSample(frame,draw);
            if(draw!=null&&draw.frame==frame&&draw.quads>0)pulsePreceding=sample;
            else pulseFirstGap=sample;
        }catch(RuntimeException failure){pulseFailure(failure);}
    }
    private Map<String,Object> pulseSample(long frame,Draw draw){
        var out=new LinkedHashMap<String,Object>();out.put("frame",frame);
        boolean current=draw!=null&&draw.frame==frame;out.put("matching_draw",current);
        if(!current)return Map.copyOf(out);
        out.put("world_tick",draw.tick);out.put("player",draw.player);out.put("layer_calls",draw.layerCalls);
        out.put("partial_calls",draw.pulsePartials);out.put("cue_returns",draw.pulseCueReturns);
        out.put("partial_tick",draw.pulseCueReturns>0?(draw.pulseCueHasPartial?pulseNumber(draw.pulseCuePartial):"unobserved"):
                draw.pulsePartials>0?pulseNumber(draw.pulseLayerPartial):"unobserved");
        out.put("cue_layer",draw.pulseCueLayer);var cue=draw.pulseCue;
        out.put("cue",cue==null?Map.of():Map.of("kind",cue.kind()==null?"null":cue.kind().name(),"source_id",cue.sourceId(),
                "age",cue.age(),"lifetime",cue.lifetime(),"side",cue.side()==null?"null":cue.side().name(),"steady",cue.steady(),"argb",cue.argb()));
        out.put("render_eye_calls",draw.pulseRenderCalls);out.put("render_eye_layer",draw.pulseRenderLayer);
        out.put("render_eye_partial",draw.pulseRenderCalls>0?pulseNumber(draw.pulseRenderPartial):"unobserved");
        out.put("render_eye_matches_cue",draw.pulseRenderCalls>0&&draw.pulseRenderCueMatches);
        boolean inputs=draw.pulseCueReturns>0&&draw.pulseCueHasPartial;
        double opacity=inputs?SansEyePulse.opacity(cue,draw.pulseCuePartial):0;
        out.put("derived_opacity",inputs?pulseNumber(opacity):"unobserved");
        out.put("derived_core_alpha",inputs&&cue!=null?EffectMotion.opacity(cue.argb(),opacity)>>>24:"unobserved");
        out.put("submitted_quads",draw.quads);out.put("source_formation",draw.cast);
        out.put("multiple_calls",draw.layerCalls>1||draw.pulsePartials>1||draw.pulseCueReturns>1||draw.pulseRenderCalls>1);
        out.put("wire",wire==null?Map.of():Map.of("sequence",wire.sequence(),"epoch",wire.epoch(),
                "pulses",wire.state().pulses(),"steady",wire.state().steady(),"argb",wire.state().argb()));
        return Map.copyOf(out);
    }
    private static Object pulseNumber(double value){return Double.isFinite(value)?value:Double.toString(value);}
    private void sealPulseDiagnostic(String name){
        if(!name.equals("cast_only_active")||pulseDiagnosticSealed)return;
        try{
            pulseCapturedFrame=SansCastClient.frame();
            if(window!=null)pulseCapturedWindow=window.data();
            if((window==null||window!=pulseObservedWindow)&&pulseDiagnosticFailure.equals("none"))pulseDiagnosticFailure="capture_window_not_observed";
        }catch(RuntimeException failure){pulseFailure(failure);}
        finally{pulseDiagnosticSealed=true;}
    }
    private void pulseFailure(RuntimeException failure){
        if(!pulseDiagnosticFailure.equals("none"))return;
        String name=failure.getClass().getName();pulseDiagnosticFailure=name.substring(0,Math.min(96,name.length()));
    }
    /** One retained diagnostic only; never consulted by capture readiness or any acceptance assertion. */
    private Map<String,Object> pulseDiagnostic(){
        try{
            var out=new LinkedHashMap<String,Object>();out.put("case","cast_only_active");
            out.put("maximum_bytes",PULSE_DIAGNOSTIC_BYTES);out.put("sealed_at_capture",pulseDiagnosticSealed);
            out.put("capture_frame",pulseCapturedFrame);out.put("failure",pulseDiagnosticFailure);out.put("overflow",pulseDiagnosticOverflow);
            out.put("window",pulseDiagnosticSealed?pulseCapturedWindow:pulseObservedWindow==null?Map.of():pulseObservedWindow.data());
            out.put("preceding_draw",pulsePreceding);out.put("first_gap",pulseFirstGap);
            // Include the field wrapper and the extra indentation at its actual result.json depth.
            String encoded=PULSE_DIAGNOSTIC_JSON.toJson(Map.of("pulse_capture_window",out));
            long nestedBytes=encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+2*encoded.chars().filter(c->c=='\n').count();
            if(!pulseDiagnosticOverflow&&nestedBytes<=PULSE_DIAGNOSTIC_BYTES)return Map.copyOf(out);
            pulseDiagnosticOverflow=true;
        }catch(RuntimeException failure){pulseFailure(failure);}
        return Map.of("case","cast_only_active","maximum_bytes",PULSE_DIAGNOSTIC_BYTES,
                "sealed_at_capture",pulseDiagnosticSealed,"capture_frame",pulseCapturedFrame,
                "overflow",pulseDiagnosticOverflow,"failure",pulseDiagnosticFailure,"incomplete",true);
    }
    private Map<String,Object> cast(){
        if(mc.level==null||mc.player==null)return Map.of();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof PowerFormationEntity formation
                &&formation.sourceAbility().equals(SOURCE)&&formation.visualOwner().filter(mc.player.getUUID()::equals).isPresent()
                &&!formation.isRemoved()&&formation.visualAge()<formation.visualEyeLifetime())
            return Map.of("id",formation.getId(),"age",formation.visualAge(),"lifetime",formation.visualEyeLifetime(),"source",formation.sourceAbility());
        return Map.of();
    }

    private void scenarios(Host host){
        host.serverAction("prepare disposable Eye cosmetic fixtures",player->{
            PowerCombat.clear(player);require(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),"Eye fixture requires the actual uncovered native head");
            originalProgression=player.getData(PowerProfiles.PROGRESSION).copy();originalFamily=player.getData(PowerProfiles.FAMILY);
            originalSettings=AppearanceProfiles.eyeSettings(player);
            originalSlot=NativeHunterAccess.equipped(player,1);var vars=vars(player);
            originalLevel=vars.Level;originalMana=vars.MP;originalManaCache=vars.Mana;originalPage=vars.PskillPage;originalCombat=vars.combatmode;
            originalVanilla=EpicFightCapabilities.getServerPlayerPatch(player).isVanillaMode();
            PowerProfiles.assignForTest(player,PowerFamily.SANS);fixtureProgression=player.getData(PowerProfiles.PROGRESSION).copy();
            vars.Level=PowerEvolution.minimumLevel(PowerCatalog.get().abilities().get(SOURCE));vars.PskillPage=1;vars.combatmode=true;
            require(NativeHunterAccess.equip(player,PowerAbilities.byId(SOURCE).name(),1),"Cannot equip native Eye fixture source");
            vars.syncPlayerVariables(player);EpicFightCapabilities.getServerPlayerPatch(player).toVanillaMode(true);
            mastery="BEGINNER";var learning=fixtureProgression.copy();learning.getCompound("families").getCompound("sans").putString("earned","BEGINNER");
            player.setData(PowerProfiles.PROGRESSION,learning);require(PowerProgression.earned(player,"sans")==PowerMastery.BEGINNER,"Explicit learning fixture was not read");
        });
        host.await("native Eye fixture slot and renderer synchronize",()->mc.player!=null&&PowerAbilities.byId(SOURCE).name().equals(NativeHunterAccess.equipped(mc.player,1))
                &&EpicFightCapabilities.getEntityPatch(mc.player,yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class).isVanillaMode());
        host.action("observe real native Eye front view",this::startView);
        select(host,SansEyeSettings.Mode.PROGRESSIVE,SansEyeSettings.Side.LEFT,true);
        capture(host,"progressive_learning",false,false,()->true);
        host.serverAction("restore earned Transcendent Eye fixture",player->{player.setData(PowerProfiles.PROGRESSION,fixtureProgression.copy());
            require(PowerProgression.earned(player,"sans")==PowerMastery.TRANSCENDENT,"Eye acceptance requires the gallery's explicit Transcendent fixture");mastery="TRANSCENDENT";});
        select(host,SansEyeSettings.Mode.PROGRESSIVE,SansEyeSettings.Side.LEFT,true);
        capture(host,"progressive_transcendent",true,false,()->true);
        select(host,SansEyeSettings.Mode.CAST_ONLY,SansEyeSettings.Side.LEFT,true);
        capture(host,"cast_only_idle",false,false,()->true);
        prepareCast(host);
        beginWindow(host,"cast-only native pulse");
        arm(host,"cast_only_active",true,true,()->age()>=2&&age()<32);
        input(host);
        host.awaitCapture(PREFIX+"cast_only_active");
        host.await("cast-only source expires without a steady glow",()->cast().isEmpty()&&lastDraw!=null&&lastDraw.quads==0);
        capture(host,"cast_only_expired",false,false,()->true);
        finishCast(host);
        select(host,SansEyeSettings.Mode.COMBAT_ONLY,SansEyeSettings.Side.LEFT,true);
        capture(host,"combat_only_on",true,false,()->true);
        select(host,SansEyeSettings.Mode.COMBAT_ONLY,SansEyeSettings.Side.LEFT,false);
        capture(host,"combat_only_off",false,false,()->true);
        host.serverAction("use actual Epic Fight head for continuous Eye overlap",player->EpicFightCapabilities.getServerPlayerPatch(player).toEpicFightMode(true));
        host.await("Epic Fight Eye layer is selected",()->!EpicFightCapabilities.getEntityPatch(mc.player,
                yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.class).isVanillaMode());
        select(host,SansEyeSettings.Mode.ALWAYS_ON,SansEyeSettings.Side.LEFT,true);
        beginModeWindow(host,"continuous steady native Eye overlap",true,false);
        arm(host,"always_on_before",true,false,()->true);host.awaitCapture(PREFIX+"always_on_before");
        prepareCast(host);
        arm(host,"always_on_start",true,true,()->age()<=3);
        arm(host,"always_on_end",true,true,()->age()>=32);
        arm(host,"always_on_after",true,false,()->window.castFrames>=2&&captured.contains("always_on_start")&&captured.contains("always_on_end"));
        input(host);
        host.awaitCapture(PREFIX+"always_on_start");host.awaitCapture(PREFIX+"always_on_end");host.awaitCapture(PREFIX+"always_on_after");
        host.action("continuous Eye never fades at native cast boundaries",()->host.check(window.samples>=4&&window.layerFrames==window.samples
                &&window.drawFrames==window.samples&&window.castFrames>=2&&window.minimum>=.749999,
                "Actual steady Eye submissions survive native cast start and expiry"));
        finishCast(host);
        select(host,SansEyeSettings.Mode.ALWAYS_ON,SansEyeSettings.Side.RIGHT,true);
        capture(host,"always_on_right",true,false,()->true);
        select(host,SansEyeSettings.Mode.OFF,SansEyeSettings.Side.RIGHT,true);
        prepareCast(host);beginModeWindow(host,"disabled Eye during a real native cast",false,true);
        arm(host,"off_active",false,true,()->true);input(host);host.awaitCapture(PREFIX+"off_active");
        host.await("disabled Eye native source expires",()->cast().isEmpty());finishCast(host);
        restoreSettings(host);
        host.serverAction("restore Eye fixture progression and native controls",player->{
            player.setData(PowerProfiles.PROGRESSION,originalProgression.copy());player.setData(PowerProfiles.FAMILY,originalFamily);var vars=vars(player);
            vars.Level=originalLevel;vars.MP=originalMana;vars.Mana=originalManaCache;vars.PskillPage=originalPage;vars.combatmode=originalCombat;
            require(NativeHunterAccess.equip(player,originalSlot,1),"Cannot restore original native skill slot");vars.syncPlayerVariables(player);
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);if(originalVanilla)patch.toVanillaMode(true);else patch.toEpicFightMode(true);
            restored=player.getData(PowerProfiles.PROGRESSION).equals(originalProgression)&&player.getData(PowerProfiles.FAMILY).equals(originalFamily)
                    &&AppearanceProfiles.eyeSettings(player).equals(originalSettings)&&NativeHunterAccess.equipped(player,1).equals(originalSlot)
                    &&vars.Level==originalLevel&&vars.MP==originalMana&&vars.Mana==originalManaCache&&vars.PskillPage==originalPage
                    &&vars.combatmode==originalCombat&&patch.isVanillaMode()==originalVanilla;
            require(restored,"Eye fixture did not restore its exact prior native controls, progress and settings");
        });
        host.action("Sans eye client fixture restored",()->{stopView();host.check(restored,"Sans eye client fixture restored");});
    }
    private void select(Host host,SansEyeSettings.Mode mode,SansEyeSettings.Side side,boolean nativeCombat){
        var expected=new SansEyeSettings(mode,side);
        host.serverAction("set native combat fixture for Eye "+expected.encode(),player->{vars(player).combatmode=nativeCombat;vars(player).syncPlayerVariables(player);combat=nativeCombat;});
        host.action("send owner Eye commands "+expected.encode(),()->{
            wireBefore=wireSequence;commands=List.of("hunterappearance eye mode "+mode.name().toLowerCase(Locale.ROOT),
                    "hunterappearance eye side "+side.name().toLowerCase(Locale.ROOT));
            commands.forEach(mc.getConnection()::sendCommand);
        });
        host.serverAwait("owner Eye settings saved "+expected.encode(),player->{
            if(!AppearanceProfiles.eyeSettings(player).equals(expected))return false;appliedSettings=player.getData(AppearanceProfiles.SANS_EYE);return true;
        });
        host.await("decoded Eye settings synchronize "+expected.encode(),()->matches(expected,nativeCombat)
                &&(mode!=SansEyeSettings.Mode.COMBAT_ONLY||!nativeCombat||currentSteadyDrawReady()));
    }
    private boolean matches(SansEyeSettings expected,boolean nativeCombat){
        if(wire==null||wire.sequence()<=wireBefore||wire.epoch()!=epoch||!appliedSettings.equals(expected.encode()))return false;
        var state=wire.state();return state.side()==expected.side()&&state.pulses()==expected.mode().allowsPulse(nativeCombat)
                &&state.steady()==expected.mode().steady(nativeCombat,mastery.equals("TRANSCENDENT"));
    }
    /** Prepare from actual submitted geometry before the next window; never reset a started window. */
    private boolean currentSteadyDrawReady(){
        var draw=lastDraw;var received=wire;
        if(!view||received==null||received.epoch()!=epoch||draw==null||draw.frame!=SansCastClient.frame()
                ||draw.layerCalls<1||draw.quads<1||!draw.cast.isEmpty()||draw.tick<received.tick())return false;
        var state=received.state();
        return state.steady()&&draw.steady&&draw.kind.equals("BONE")
                &&draw.player.equals(state.owner().toString())&&draw.sourceId==state.entityId()
                &&draw.side.equals(state.side().name().toLowerCase(Locale.ROOT))
                &&draw.coreArgb>>>24!=0&&(draw.coreArgb&0xFFFFFF)==(state.argb()&0xFFFFFF)
                &&(draw.coreArgb>>>24)<=(state.argb()>>>24)&&draw.center.size()==3&&draw.head.length==16
                &&draw.opacity>=.749999&&draw.opacity<=1;
    }
    private void beginWindow(Host host,String reason){host.action("begin rendered Eye window "+reason,()->{
        waitingMode=null;window=new Window(reason);pulseWindow=reason.equals("cast-only native pulse");
    });}
    private void beginModeWindow(Host host,String reason,boolean visible,boolean hasCast){
        host.action("begin rendered Eye window "+reason,()->{
            window=null;pulseWindow=false;waitingMode=new ModeWindow(reason,visible,hasCast);
        });
    }
    private void capture(Host host,String name,boolean visible,boolean hasCast,BooleanSupplier condition){
        beginModeWindow(host,name,visible,hasCast);arm(host,name,visible,hasCast,condition);host.awaitCapture(PREFIX+name);
    }
    private void arm(Host host,String name,boolean visible,boolean hasCast,BooleanSupplier condition){
        host.armFrameCapture(PREFIX+name,SOURCE,()->ready(name,visible,hasCast)&&condition.getAsBoolean(),()->{
            captured.add(name);return details(name);
        });
    }
    private boolean ready(String name,boolean visible,boolean hasCast){
        observeReadiness(name,visible,hasCast);
        if(!renderReady(visible,hasCast)||window==null||window.last!=lastDraw.frame||window.samples<2
                ||window.layerFrames!=window.samples)return false;
        return !visible||!wire.state().steady()||window.minimum>=.749999;
    }
    /** The same current-frame predicates guard both mode synchronization and
     * capture. Synchronization cannot reset an already-started continuity window. */
    private boolean renderReady(boolean visible,boolean hasCast){
        var draw=lastDraw;
        if(!view||wire==null||draw==null||draw.frame!=SansCastClient.frame()
                ||draw.layerCalls<1||draw.cast.isEmpty()==hasCast||(draw.quads>0)!=visible)return false;
        if(hasCast&&payment.isEmpty())return false;
        if(visible){
            var state=wire.state();
            if(draw.coreArgb>>>24==0||draw.center.size()!=3||draw.head.length!=16||draw.opacity<=0
                    ||!draw.side.equals(state.side().name().toLowerCase(Locale.ROOT))||draw.steady!=state.steady())return false;
            if(state.steady()&&draw.opacity<.749999)return false;
            if(hasCast&&(draw.sourceId!=(Integer)draw.cast.get("id")||!draw.kind.equals("BLASTER")))return false;
        }
        return true;
    }
    private boolean modeSynchronized(ModeWindow mode){
        boolean ready=renderReady(mode.visible(),mode.hasCast());
        var sample=Map.<String,Object>of("frame",SansCastClient.frame(),"ready",ready,
                "expected_visible",mode.visible(),"expected_cast",mode.hasCast(),"wire",wireData(wire),
                "draw",lastDraw==null?Map.of():lastDraw.data(),"live_cue",cueData());
        var previous=modeSynchronization.get(mode.reason());
        Object first=previous==null?Map.of():previous.get("first_rejected");
        if(!ready&&first instanceof Map<?,?> gap&&gap.isEmpty())first=sample;
        if(modeSynchronization.size()<16||previous!=null)
            modeSynchronization.put(mode.reason(),Map.of("latest",sample,"first_rejected",first));
        return ready;
    }
    private Map<String,Object> cueData(){
        var cue=com.huntersandgates.client.appearance.ClientEyeCues.current(mc.player);
        return cue==null?Map.of():Map.of("kind",cue.kind().name(),"age",cue.age(),"lifetime",cue.lifetime(),
                "source_id",cue.sourceId(),"side",cue.side().name().toLowerCase(Locale.ROOT),"steady",cue.steady(),"argb",cue.argb());
    }
    /** Bounded observations only: none of these diagnostics participates in admission or rendering. */
    private void observeReadiness(String name,boolean visible,boolean hasCast){
        var draw=lastDraw;var state=wire==null?null:wire.state();
        var predicates=new LinkedHashMap<String,Boolean>();
        predicates.put("view_active",view);predicates.put("wire_present",wire!=null);predicates.put("window_present",window!=null);
        predicates.put("draw_present",draw!=null);predicates.put("draw_current_frame",draw!=null&&draw.frame==SansCastClient.frame());
        predicates.put("window_matches_draw_frame",window!=null&&draw!=null&&window.last==draw.frame);
        predicates.put("window_has_two_samples",window!=null&&window.samples>=2);
        predicates.put("every_window_sample_has_layer",window!=null&&window.layerFrames==window.samples);
        predicates.put("current_layer_called",draw!=null&&draw.layerCalls>=1);
        predicates.put("cast_presence_matches",draw!=null&&draw.cast.isEmpty()!=hasCast);
        predicates.put("submitted_visibility_matches",draw!=null&&(draw.quads>0)==visible);
        predicates.put("native_payment_present",!hasCast||!payment.isEmpty());
        predicates.put("core_alpha_present",!visible||draw!=null&&draw.coreArgb>>>24!=0);
        predicates.put("core_center_present",!visible||draw!=null&&draw.center.size()==3);
        predicates.put("head_transform_present",!visible||draw!=null&&draw.head.length==16);
        predicates.put("current_opacity_positive",!visible||draw!=null&&draw.opacity>0);
        predicates.put("decoded_side_matches_draw",!visible||draw!=null&&state!=null&&draw.side.equals(state.side().name().toLowerCase(Locale.ROOT)));
        predicates.put("decoded_steady_matches_draw",!visible||draw!=null&&state!=null&&draw.steady==state.steady());
        predicates.put("current_steady_opacity",!visible||state!=null&&(!state.steady()||draw!=null&&draw.opacity>=.749999));
        predicates.put("whole_window_steady_opacity",!visible||state!=null&&(!state.steady()||window!=null&&window.minimum>=.749999));
        predicates.put("native_cast_identity_matches",!visible||!hasCast||draw!=null&&Objects.equals(draw.cast.get("id"),draw.sourceId));
        predicates.put("native_cast_kind_matches",!visible||!hasCast||draw!=null&&draw.kind.equals("BLASTER"));
        if(readiness.size()<32||readiness.containsKey(name))readiness.put(name,Map.of("frame",SansCastClient.frame(),
                "expected_visible",visible,"expected_cast",hasCast,"predicates",Map.copyOf(predicates)));
    }
    private static Map<String,Object> wireData(Wire value){
        if(value==null)return Map.of();var state=value.state();
        return Map.of("sequence",value.sequence(),"world_epoch",value.epoch(),"received_tick",value.tick(),
                "entity_id",state.entityId(),"owner",state.owner().toString(),"pulses",state.pulses(),"steady",state.steady(),
                "argb",state.argb(),"side",state.side().name().toLowerCase(Locale.ROOT));
    }
    /** Included in failure receipts even when no armed Eye framebuffer was accepted. */
    public static Map<String,Object> diagnostic(){
        var self=instance;if(self==null)return Map.of("planned",false);
        var out=new LinkedHashMap<String,Object>();out.put("planned",true);out.put("frame",SansCastClient.frame());
        out.put("view",self.view);out.put("world_epoch",self.epoch);out.put("client_tick",self.mc.level==null?-1:self.mc.level.getGameTime());
        out.put("screen",self.mc.screen==null?"none":self.mc.screen.getClass().getName());out.put("settings",self.appliedSettings);
        out.put("wire",wireData(self.wire));out.put("last_draw",self.lastDraw==null?Map.of():self.lastDraw.data());
        out.put("mode_synchronization",Map.copyOf(self.modeSynchronization));
        out.put("readiness",Map.copyOf(self.readiness));out.put("window_reason",self.window==null?"none":self.window.reason);
        out.put("window",self.window==null?Map.of():self.window.data());
        out.put("first_window_gaps",self.window==null?Map.of():self.window.gaps());
        out.put("captured_window_gaps",Map.copyOf(self.capturedWindowGaps));
        out.put("pulse_capture_window",self.pulseDiagnostic());
        out.put("native_cache_diagnostic",self.nativeDiagnostic());
        out.put("native_missing_cue_spans",self.window==null?Map.of():self.window.nativeGapData());
        out.put("captured_native_missing_cue_spans",Map.copyOf(self.capturedNativeGaps));
        var cue=com.huntersandgates.client.appearance.ClientEyeCues.current(self.mc.player);
        out.put("live_cue",self.cueData());
        return Map.copyOf(out);
    }
    private int age(){return lastDraw==null||lastDraw.cast.isEmpty()?-1:(Integer)lastDraw.cast.get("age");}
    private Map<String,Object> details(String name){
        sealPulseDiagnostic(name);
        // Preserve the passive observations even after the next scenario resets its window.
        if(capturedWindowGaps.size()<32||capturedWindowGaps.containsKey(name))
            capturedWindowGaps.put(name,window.gaps());
        if(capturedNativeGaps.size()<32||capturedNativeGaps.containsKey(name))capturedNativeGaps.put(name,window.nativeGapData());
        var received=wire;var state=received.state();var wireData=new LinkedHashMap<String,Object>();
        wireData.put("sequence",received.sequence());wireData.put("world_epoch",received.epoch());wireData.put("entity_id",state.entityId());wireData.put("owner",state.owner().toString());
        wireData.put("pulses",state.pulses());wireData.put("steady",state.steady());wireData.put("argb",state.argb());wireData.put("side",state.side().name().toLowerCase(Locale.ROOT));wireData.put("received_tick",received.tick());
        var out=new LinkedHashMap<String,Object>();out.put("probe","sans_eye");out.put("case",name);out.put("settings",appliedSettings);out.put("combat",combat);out.put("mastery",mastery);
        out.put("commands",name.equals("saved_rejoined")?List.of():commands);out.put("wire",wireData);out.put("draw",lastDraw.data());out.put("window",window.data());
        out.put("captured_frame",SansCastClient.frame());out.put("native_cast",Set.of("cast_only_active","cast_only_expired",
                "always_on_start","always_on_end","always_on_after","off_active").contains(name)?payment:Map.of());
        out.put("save",name.equals("saved_rejoined")?Map.of("saved_settings",savedSettings,"rejoined_settings",rejoinedSettings,
                "disconnected",disconnected,"world_changed",savedWorld!=mc.level,"server_player_changed",serverRejoined,"old_epoch",savedEpoch,"new_epoch",epoch):Map.of());return Map.copyOf(out);
    }
    private void prepareCast(Host host){
        host.serverAction("prepare paid native Eye source",player->{
            require(watch==null,"Eye cast watch leaked");receipt=null;payment=Map.of();
            AbilityCooldowns.clear(player,"huntersgates",SOURCE);vars(player).Mana=HunterMana.maximum(player);vars(player).MP=vars(player).Mana;
            CooldownManager.set(player,"mana_refresh",12000);vars(player).syncPlayerVariables(player);
            require(!HunterMana.isFree(player),"Eye fixture must pay native mana");double before=HunterMana.current(player),maximum=HunterMana.maximum(player);
            watch=NativeCastCommits.observe(player,200,value->{
                require(receipt==null&&value.abilityId().equals(SOURCE)&&value.actorId().equals(player.getUUID())
                        &&value.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!value.borrowed()&&value.paidAmount()>0,
                        "Eye source must be one real owner-paid native hotbar cast");
                double after=HunterMana.current(player);require(Math.abs(before-after-value.paidAmount())<.0001,"Eye native payment delta differs from its receipt");
                receipt=value;payment=Map.of("receipt_id",value.eventId().toString(),"actor",value.actorId().toString(),"source",value.abilityId(),
                        "payment",value.paymentKind().name(),"paid_amount",value.paidAmount(),"borrowed",value.borrowed(),
                        "mana_before",before,"mana_after",after,"native_max_mana",maximum);
            }).orElseThrow();rate(player,5);
        });
    }
    private void input(Host host){
        host.action("press real native Eye source hotbar input",()->{pressTicks=0;pressing=true;mc.options.keyHotbarSlots[0].setDown(true);});
        host.serverAwait("native Eye source payment committed",player->receipt!=null&&AbilityCooldowns.isOnCooldown(player,"huntersgates",SOURCE));
        host.action("release real native Eye source hotbar input",()->{pressing=false;mc.options.keyHotbarSlots[0].setDown(false);});
    }
    private void finishCast(Host host){
        host.serverAwait("Eye native source retires normally",player->player.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,
                player.getBoundingBox().inflate(96),entity->entity.ownedBy(player)&&entity.sourceAbility().equals(SOURCE)&&!entity.isRemoved()).isEmpty());
        host.serverAction("close native Eye cast observation",player->{require(receipt!=null&&!payment.isEmpty(),"Eye native cast receipt missing");if(watch!=null){watch.close();watch=null;}rate(player,20);});
    }
    private void restoreSettings(Host host){
        // Settings are restored by the same actual owner commands used by a player.
        host.action("send original owner Eye settings",()->{
            wireBefore=wireSequence;commands=List.of("hunterappearance eye mode "+originalSettings.mode().name().toLowerCase(Locale.ROOT),
                    "hunterappearance eye side "+originalSettings.side().name().toLowerCase(Locale.ROOT));commands.forEach(mc.getConnection()::sendCommand);
        });
        host.serverAwait("original owner Eye settings restored",player->{
            if(!AppearanceProfiles.eyeSettings(player).equals(originalSettings))return false;appliedSettings=player.getData(AppearanceProfiles.SANS_EYE);
            combat=NativeHunterAccess.isCombatMode(player);mastery=PowerProgression.earned(player,"sans").name();return true;
        });
        host.await("restored Eye settings decoded",()->matches(originalSettings,combat));
    }
    private void startView(){originalCamera=mc.options.getCameraType();originalGui=mc.options.hideGui;view=true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.options.hideGui=true;mc.gui.getChat().clearMessages(false);building=null;lastDraw=null;window=null;waitingMode=null;}
    private void stopView(){view=false;window=null;waitingMode=null;pass=null;mc.options.setCameraType(originalCamera);mc.options.hideGui=originalGui;}

    /** Reuses the smoke's actual disconnect/reopen, with no test-only load or packet. */
    public static void beforeSave(Host host){
        var self=Objects.requireNonNull(instance,"Eye scenarios must be planned first");
        host.serverAction("observe original Eye save context",player->{self.mastery=PowerProgression.earned(player,"sans").name();});
        self.select(host,SAVED.mode(),SAVED.side(),true);
        host.action("observe Eye before actual world save",()->{
            self.world();self.savedWorld=self.mc.level;self.savedConnection=self.mc.getConnection();self.savedServer=self.mc.getSingleplayerServer();
            self.savedEpoch=self.epoch;
            require(self.savedWorld!=null&&self.savedConnection!=null&&self.savedServer!=null&&self.savedEpoch==1,
                    "Eye save must retain the original actual connection and integrated server");
            self.startView();self.payment=Map.of();
        });
        self.capture(host,"saved_before",true,false,()->true);
        host.serverAction("retain actual saved Eye owner",player->{self.savedPlayer=player;self.savedSettings=player.getData(AppearanceProfiles.SANS_EYE);
            require(self.savedSettings.equals(SAVED.encode()),"Owner Eye settings were not stored before actual save");});
        host.action("restore camera before actual world save",self::stopView);
    }
    public static void afterRejoin(Host host){
        var self=Objects.requireNonNull(instance);
        host.serverAction("verify saved Eye owner after actual rejoin",player->{
            self.rejoinedSettings=player.getData(AppearanceProfiles.SANS_EYE);self.serverRejoined=player!=self.savedPlayer;
            require(self.serverRejoined&&self.rejoinedSettings.equals(self.savedSettings)&&self.rejoinedSettings.equals(SAVED.encode()),
                    "Actual new ServerPlayer did not retain the saved Eye attachment");
            self.appliedSettings=self.rejoinedSettings;self.combat=NativeHunterAccess.isCombatMode(player);self.mastery=PowerProgression.earned(player,"sans").name();
        });
        host.await("saved Eye decoded in the new client world",()->self.disconnected&&self.savedEpoch==1&&self.epoch==2&&self.rejoinedSession()&&self.savedWorld!=self.mc.level
                &&self.wire!=null&&self.wire.epoch()==2&&self.wire.state().steady()&&self.wire.state().side()==SAVED.side());
        host.action("observe persisted Eye without reapplying commands",()->{self.startView();self.commands=List.of();});
        self.capture(host,"saved_rejoined",true,false,()->true);
        host.action("Sans eye settings survive actual save and rejoin",()->host.check(self.serverRejoined&&self.disconnected&&self.savedEpoch==1&&self.epoch==2&&self.rejoinedSession(),
                "Sans eye settings survive actual save and rejoin"));
        self.restoreSettings(host);host.action("restore Eye reconnect viewport",self::stopView);
    }
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer player){
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    private static void rate(ServerPlayer player,int rate){
        require(rate==5||rate==20,"Invalid isolated Eye fixture tick rate");
        try{require(player.server.getCommands().getDispatcher().execute("tick rate "+rate,player.createCommandSourceStack().withPermission(4).withSuppressedOutput())>0,
                "Native Eye fixture tick rate command failed");}catch(Exception error){throw new IllegalStateException("Cannot set isolated Eye fixture rate",error);}
    }
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
}
