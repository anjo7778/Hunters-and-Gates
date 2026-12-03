package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.history.CityChronicleSource;
import com.huntersandgates.history.CivicChronicleSource;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.history.WorldChronicle;
import com.huntersandgates.transport.service.TransportState;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.client.settings.*;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.MtrNativeAdapter;
import com.huntersandgates.transport.service.MtrJourneyServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.network.SololevelingModVariables;
import org.slf4j.Logger;

/**
 * Full optional-runtime acceptance world. Geometry is produced only by the
 * ordinary new-world path. The fixture can explore chunks, fund its disposable
 * customer and move an observer; it never pastes a road, building, platform or
 * native service registration. Native widgets and the real block-use packet
 * exercise the same terminal boundary as a player.
 */
public final class RenderedModernWorldSmoke {
    private static final Logger LOG=LogUtils.getLogger();
    private static final String WORLD="hunters-gates-modern-smoke";
    private static final boolean FERRY_ONLY=Boolean.getBoolean("huntersgates.modernFerrySmoke");
    private static final boolean HISTORY_REPAIR_ONLY=Boolean.getBoolean("huntersgates.generatedHistoryRepairSmoke");
    private static final boolean HISTORY_MEMORIAL_ONLY=Boolean.getBoolean("huntersgates.generatedHistoryMemorialSmoke");
    private static final CountryConfig COUNTRIES=new CountryConfig(Integer.getInteger("huntersgates.modernCountries",2),
            Integer.getInteger("huntersgates.modernCountrySize",1024),Integer.getInteger("huntersgates.modernRegionals",1));
    private static final long TOTAL_LIMIT=2_700_000_000_000L,STEP_LIMIT=240_000_000_000L;
    private final long seed=Long.parseLong(System.getProperty("huntersgates.modernSeed","24"));
    private final String generationOrder=System.getProperty("huntersgates.modernOrder","");
    private final ModernGenerationOrderProbe orderProbe=generationOrder.isEmpty()?null:new ModernGenerationOrderProbe(generationOrder,seed);
    private volatile Throwable generationFailure;
    private volatile Map<String,Object> orderEvidence=Map.of();
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output=mc.gameDirectory.toPath().resolve("modern-evidence");
    private final long started=System.nanoTime();
    private final CityFixtureWatchdog watchdog;
    private final ModernObserverProtection observerProtection;
    private final Queue<Step> steps=new ArrayDeque<>();
    private final List<String> passed=new ArrayList<>();
    private final Map<String,Object> screenshots=new LinkedHashMap<>();
    private Map<String,Object> captureDiagnostic=Map.of();
    private final Map<String,Object> journeyEvidence=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Object> ticketTransactions=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Object> nativeWaitEvidence=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Object> nativeJourneyObservations=new java.util.concurrent.ConcurrentHashMap<>();
    private final List<Map<String,Object>> memorySamples=new ArrayList<>();
    private long memorySampleAt;
    private volatile Map<String,Object> worldEvidence=Map.of(),facilityEvidence=Map.of(),serviceEvidence=Map.of(),reloadEvidence=Map.of();
    private final Map<String,Object> facilityScans=new LinkedHashMap<>();
    private final Map<String,String> identities=new TreeMap<>();
    private final Map<FacilityKind,InfrastructurePlan.Facility> selected=new EnumMap<>(FacilityKind.class);
    private final Queue<ChunkPos> exploration=new ArrayDeque<>();
    private Step step;
    private long stepToken;
    private int tick,frames,worldFrames,lastGuiFrame=-1,chunkRequests,captureAfter;
    private boolean activeTick,finished,creating,reloading,captureGui,stepNeedsStart;
    private String folder=WORLD,captureName;
    private BooleanSupplier captureReady;
    private boolean captureFacility;
    private UUID playerId;
    private InfrastructurePlan infrastructure;
    private InfrastructurePlan.Facility observed;
    private volatile Vec3 viewpoint;
    private long walletBefore,walletSaved,betaWarningSeen;
    private long savedGameTime,savedNativeClock;
    private Set<Long> savedFleet=Set.of();
    private int breadBefore;
    private String purchased;
    private BlockPos memorialFire,memorialBase;
    private UUID memorialIncident,memorialRoot,memorialClosure,memorialReceipt;
    private Set<UUID> priorMemorialIncidents=Set.of(),priorMemorialTrips=Set.of();
    private Map<String,Object> evacuationEvidence=Map.of();
    private BlockPos historyRepairPoint;
    private net.minecraft.world.level.block.state.BlockState historyRepairOriginal;
    private UUID historyRepairJob,historyRepairStarted,historyRepairFinal;
    private long historyRepairCycle;
    private static final int REPAIR_DAY_TICKS=24000, REPAIR_CHECKPOINT_TICKS=1200, REPAIR_LEAD_TICKS=600;
    private long repairDayCycle,repairDayLastTick,repairDayEntryTick,repairDamageTick;
    private final List<Long> repairDaySamples=new ArrayList<>();
    private RenderedModernRoadJourneys roadJourneys;
    private RenderedModernTransitJourneys transitJourneys;
    private RenderedPrivateAircraftJourneys privateAircraftJourneys;

    public RenderedModernWorldSmoke(){
        if(!Boolean.getBoolean("huntersgates.modernSmoke"))throw new IllegalStateException("Select the isolated modern client profile");
        ModernRuntimeCostProbe.arm();
        watchdog=new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.MODERN,output,started,TOTAL_LIMIT,STEP_LIMIT);
        observerProtection=new ModernObserverProtection(watchdog::active);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::rendered);
        NeoForge.EVENT_BUS.addListener(this::frame);
        if(orderProbe!=null)NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e)->{if(mc.screen==null)mc.mouseHandler.releaseMouse();});
        plan();report("running",null);
    }

    @net.neoforged.bus.api.SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public void orderWorldLoaded(net.neoforged.neoforge.event.level.LevelEvent.Load event){
        if(orderProbe==null||!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                ||!level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD))return;
        try{orderProbe.bind(level);}catch(Throwable error){generationFailure=error;}
    }
    @net.neoforged.bus.api.SubscribeEvent
    public void orderChunkLoaded(net.neoforged.neoforge.event.level.ChunkEvent.Load event){
        if(orderProbe!=null&&event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)orderProbe.observe(level,event.getChunk().getPos());
    }

    private void plan(){
        var journeyHarness=new RenderedModernRoadJourneys.Harness(){
            public Minecraft mc(){return mc;}
            public void action(String name,Runnable action){RenderedModernWorldSmoke.this.action(name,action);}
            public void waitFor(String name,BooleanSupplier condition){RenderedModernWorldSmoke.this.waitFor(name,condition);}
            public void nativeWaitFor(String name,BooleanSupplier condition){steps.add(new Step(name,()->{},condition,true));}
            public boolean nativeWaitProgress(String name,long entry,long limit,long current,long observedAt){
                check(step!=null&&step.nativeClock&&step.name.equals(name),"Native progress belongs to a different fixture step");
                return watchdog.nativeProgress(stepToken,entry,limit,current,observedAt);
            }
            public void nativeWaitEvidence(String name,Map<String,Object> values){if(values.isEmpty())nativeWaitEvidence.remove(name);else nativeWaitEvidence.put(name,Map.copyOf(values));}
            public void nativeJourneyEvidence(String name,Map<String,Object> values){
                Map<String,Object> safe;
                try{new GsonBuilder().serializeNulls().create().toJson(values);safe=Map.copyOf(values);}
                catch(RuntimeException invalid){safe=Map.of("observation_error","Native diagnostic is not finite JSON data","error_class",invalid.getClass().getName());}
                synchronized(nativeJourneyObservations){
                    check(nativeJourneyObservations.containsKey(name)||nativeJourneyObservations.size()<32,"Native journey diagnostic receipt bound exceeded");
                    nativeJourneyObservations.put(name,safe);
                }
            }
            public void serverAction(String name,Consumer<ServerPlayer> action){RenderedModernWorldSmoke.this.serverAction(name,action);}
            public void serverAwait(String name,Function<ServerPlayer,Boolean> condition){RenderedModernWorldSmoke.this.serverAwait(name,condition);}
            public void waitTicks(String name,int ticks){RenderedModernWorldSmoke.this.waitTicks(name,ticks);}
            public void capture(String name,boolean gui,BooleanSupplier ready){RenderedModernWorldSmoke.this.capture(name,gui,ready);}
            public void click(String label){RenderedModernWorldSmoke.this.click(label);}
            public void clickAction(String verb){RenderedModernWorldSmoke.this.clickAction(verb);}
            public void receipt(String name,Map<String,Object> values){RenderedModernWorldSmoke.this.receipt(name,values);}
            public void ticketTransaction(String name,Map<String,Object> values){
                check(ticketTransactions.putIfAbsent(name,Map.copyOf(values))==null,"Duplicate ticket transaction evidence: "+name);
            }
        };
        roadJourneys=new RenderedModernRoadJourneys(journeyHarness);
        transitJourneys=new RenderedModernTransitJourneys(journeyHarness,roadJourneys);
        privateAircraftJourneys=new RenderedPrivateAircraftJourneys(journeyHarness,roadJourneys);
        waitFor("title screen ready",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("open ordinary new-world screen with exact native runtimes",()->{
            check(ModernWorldServer.available(),"Pinned modern-world dependencies are unavailable");
            mc.options.pauseOnLostFocus=false;mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.FIRST_PERSON);CreateWorldScreen.openFresh(mc,new TitleScreen());
        });
        waitFor("native world settings ready",()->mc.screen instanceof CreateWorldScreen);
        action("choose reproducible normal terrain and disposable observation rules",()->{
            var s=((CreateWorldScreen)mc.screen).getUiState();s.setName(orderProbe==null?WORLD:WORLD+"-order-"+seed+"-"+generationOrder);folder=s.getTargetFolder();
            check(!Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(folder)),"Modern fixture cannot reuse an existing world");
            s.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);s.setDifficulty(Difficulty.NORMAL);s.setAllowCommands(true);
            s.setSeed(Long.toString(seed));s.setGenerateStructures(true);s.setBonusChest(false);
            s.setWorldType(s.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            s.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,null);
            s.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false,null);
            s.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,null);
            s.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,null);
            s.getGameRules().getRule(GameRules.RULE_RANDOMTICKING).set(0,null);
        });
        action("open Hunters and Gates creation tab",()->click("Hunters & Gates"));
        action("open creation settings",()->click(PowerSettingsClient.ENTRY_LABEL));
        waitFor("creation settings ready",()->mc.screen instanceof PowerSettingsScreen s&&s.isCreationDraft());
        action("open country editor",()->click(CountryClient.ENTRY_LABEL));
        waitFor("country editor ready",()->mc.screen instanceof CountryScreen s&&s.isCreationDraft());
        action("choose the declared countries with capitals and regional cities",()->{
            check(country().physicalCitiesAvailable()&&!country().physicalCitiesDraft(),"Fresh physical-city choice must be available and default off");
            field("Countries").setValue(Integer.toString(COUNTRIES.countryCount()));field("Country size in blocks").setValue(Integer.toString(COUNTRIES.countrySize()));field("Regional city sites per country").setValue(Integer.toString(COUNTRIES.regionalCities()));
            countryList().setScrollAmount(180);
        });
        action("enable the actual physical city creation option",()->click("Physical cities: Off"));
        action("apply the native creation draft",()->{
            click("Use for this world");check(country().configDraft().equals(COUNTRIES)&&country().physicalCitiesDraft()&&country().resultStatus().equals("draft_applied"),"Creation draft did not apply");
        });
        capture("creation",true,this::appliedCreationReady);
        action("return from country editor",()->click("Done"));action("return to native world creation",()->click("Done"));
        action("create the real modern world",()->{creating=true;click(Component.translatable("selectWorld.create").getString());});
        waitFor("fresh world joined",this::joined);
        action("retain the actual customer identity",()->{playerId=mc.player.getUUID();creating=false;});
        serverAction("verify the automatic full-world activation",this::beginWorld);

        if(orderProbe!=null){planOrder();return;}
        if(FERRY_ONLY){planFerry();return;}
        if(HISTORY_REPAIR_ONLY){planGeneratedHistoryRepair();return;}
        if(HISTORY_MEMORIAL_ONLY){planGeneratedHistoryMemorial();return;}

        for(FacilityKind kind:List.of(FacilityKind.RAIL_STATION,FacilityKind.BUS_TERMINAL,FacilityKind.AIRPORT,
                FacilityKind.PENTHOUSE,FacilityKind.TRAINING_CENTER,FacilityKind.HOSPITAL,FacilityKind.SUPERMARKET,FacilityKind.PARKING)){
            serverAction("select naturally planned "+kind,player->select(player,kind));
            serverAwait("explore reserved chunks for "+kind,this::explore);
            serverAwait("verify actual completed "+kind,player->verifyFacility(player,kind));
            serverAction("position observer for "+kind,player->observe(player,kind));
            waitFor(kind+" client scene synchronized",this::viewReady);waitTicks(kind+" rendered scene settles",40);capture(kind.name().toLowerCase(Locale.ROOT),false);
        }
        openTerminal(FacilityKind.PENTHOUSE);
        action("open native property page",()->click("Property"));
        waitFor("property page received",()->section(CityTerminalNetwork.Section.PROPERTY));
        capture("property_offer",true);
        serverAction("record the native wallet before purchase",p->walletBefore=PlayerGuildFunds.balance(p));
        action("buy the generated furnished penthouse",()->clickAction("buy_property"));
        waitFor("purchase reply received",()->terminalMessage().toLowerCase(Locale.ROOT).contains("purchased"));
        serverAction("verify deed and exact shared-wallet debit",p->{
            var f=selected.get(FacilityKind.PENTHOUSE);var property=CityLifeService.state(p.server).property(f.id());
            check(property.mayManage(p.getUUID())&&PlayerGuildFunds.balance(p)==walletBefore-property.price(),"Property UI did not atomically transfer its deed and native gold");
            purchased=f.id();serviceEvidence=Map.of("purchased_property",purchased,"price",property.price(),"gold_after_purchase",PlayerGuildFunds.balance(p));
        });
        capture("property_owned",true);action("close property terminal",()->click("Close"));

        openTerminal(FacilityKind.SUPERMARKET);
        action("open actual shop services",()->click("Services"));waitFor("shop offers received",()->section(CityTerminalNetwork.Section.SERVICES));
        serverAction("record original customer inventory and wallet",p->{walletBefore=PlayerGuildFunds.balance(p);breadBefore=p.getInventory().countItem(Items.BREAD);});
        action("buy one actual grocery item",()->clickAction("shop_buy"));
        waitFor("goods purchase reply received",()->!terminalMessage().isBlank());
        serverAction("verify real goods and debit",p->{check(PlayerGuildFunds.balance(p)<walletBefore,"Shop did not debit native gold");check(p.getInventory().countItem(Items.BREAD)>breadBefore,"Shop did not deliver its advertised bread");});
        capture("shop_purchase",true);action("close shop terminal",()->click("Close"));

        openTerminal(FacilityKind.HOSPITAL);
        serverAction("give disposable patient a bounded injury",p->p.setHealth(Math.max(1,p.getMaxHealth()-8)));
        action("open medical services",()->click("Services"));waitFor("medical services received",()->section(CityTerminalNetwork.Section.SERVICES));
        serverAction("record native treatment balance",p->walletBefore=PlayerGuildFunds.balance(p));
        action("request actual funded recovery",()->clickAction("medical_care"));
        waitFor("medical reply received",()->!terminalMessage().isBlank());
        serverAction("verify physical healing and payment",p->check(p.getHealth()==p.getMaxHealth()&&PlayerGuildFunds.balance(p)==walletBefore-40,"Medical care did not apply its exact funded treatment"));
        capture("hospital_treatment",true);action("close medical terminal",()->click("Close"));

        openTerminal(FacilityKind.TRAINING_CENTER);
        action("open native training menu",()->click("Training"));waitFor("training menu received",()->section(CityTerminalNetwork.Section.TRAINING));
        capture("training_systems",true);
        action("start the real bounded training session",()->clickAction("train"));
        serverAwait("native session is active",TrainingService::active);
        action("leave training menu",()->click("Close"));waitTicks("physical training runs",60);
        serverAction("stop training through its production cleanup",p->check(TrainingService.stop(p,false,"Disposable rendered acceptance stop").ok(),"Training stop failed"));

        action("begin observed journey cost window",()->ModernRuntimeCostProbe.window(ModernRuntimeCostProbe.Window.JOURNEYS));
        serverAction("protect the disposable noncombat journey observer from mob attacks",observerProtection::begin);
        roadJourneys.appendJourneysAndGallery();
        serverAction("require complete generated native rail connections",p->check(RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow().omissions().isEmpty(),"Native rail geometry was omitted: "+RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow().omissions()));
        serverAwait("automatic native rail registration and depot paths ready",p->{
            String status=RailInfrastructureServer.status(p.serverLevel());
            if(status.contains("suspended")||status.contains("failed")||status.contains("could not")||status.contains("timed out"))throw new IllegalStateException(status);
            return RailInfrastructureServer.nativeReady(p.serverLevel());
        });
        serverAction("record actual native rail operations",p->{
            var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();
            check(!simulator.stations.isEmpty()&&!simulator.platforms.isEmpty()&&!simulator.routes.isEmpty()&&!simulator.depots.isEmpty()&&!simulator.sidings.isEmpty(),"Native rail registry is incomplete");
            Map<String,Object> updated=new LinkedHashMap<>(serviceEvidence);updated.put("native_stations",simulator.stations.size());updated.put("native_platforms",simulator.platforms.size());updated.put("native_routes",simulator.routes.size());updated.put("native_depots",simulator.depots.size());updated.put("native_sidings",simulator.sidings.size());serviceEvidence=Map.copyOf(updated);
        });
        transitJourneys.appendJourneys();
        privateAircraftJourneys.appendJourneysAndGallery();
        serverAction("remove the disposable observer guard before the real checkpoint",observerProtection::end);
        serverAction("checkpoint the original wallet deed and native fleet",p->{
            walletSaved=PlayerGuildFunds.balance(p);savedGameTime=p.serverLevel().getGameTime();
            var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();savedNativeClock=simulator.getCurrentMillis();
            savedFleet=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow()).keySet();
            check(!savedFleet.isEmpty(),"The generated operational network has no native fleet");
            Map<String,Object> updated=new LinkedHashMap<>(serviceEvidence);updated.put("gold_saved",walletSaved);updated.put("game_time_saved",savedGameTime);updated.put("native_clock_saved",savedNativeClock);updated.put("native_fleet_saved",savedFleet.stream().sorted().map(String::valueOf).toList());serviceEvidence=Map.copyOf(updated);
            p.server.saveEverything(false,true,true);
        });
        action("save and close the real integrated world",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("integrated server shut down normally",()->mc.level==null&&mc.player==null&&mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        waitTicks("closed-world interval",80);
        action("reopen the same saved world",()->{ModernRuntimeCostProbe.window(ModernRuntimeCostProbe.Window.REOPEN);reloading=true;mc.createWorldOpenFlows().openWorld(folder,()->{throw new IllegalStateException("Native saved world open failed");});});
        waitFor("saved modern world rejoined",this::joined);
        action("retain rejoined customer",()->{playerId=mc.player.getUUID();reloading=false;});
        serverAwait("saved native operations restored without fleet regeneration",p->RailInfrastructureServer.nativeReady(p.serverLevel()));
        serverAction("verify original customer state without observer protection after reopen",observerProtection::verifyReopened);
        serverAction("verify frozen identities, wallet and deed after actual reload",p->{
            check(ModernWorldServer.enabled(p.serverLevel()),"Saved full-world policy did not restore");
            check(currentIdentities(p).equals(identities),"A frozen physical plan changed on reload");
            check(PlayerGuildFunds.balance(p)==walletSaved&&CityLifeService.state(p.server).property(purchased).mayManage(p.getUUID()),"Wallet or purchased deed changed on reload");
            check(WorldCityServer.terrainDiagnosticsFor(p.serverLevel()).isEmpty(),"Reload resampled city terrain");
            infrastructure=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();
            var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();var fleet=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow()).keySet();
            check(fleet.equals(savedFleet),"Reopening regenerated or duplicated a managed native fleet");
            long gameDelta=p.serverLevel().getGameTime()-savedGameTime,nativeDelta=simulator.getCurrentMillis()-savedNativeClock;
            check(gameDelta>=0&&nativeDelta>=0&&Math.abs(nativeDelta-50*gameDelta)<=500,"Reopened native transport caught up with wall time instead of game ticks: "+gameDelta+" ticks / "+nativeDelta+" ms");
            reloadEvidence=Map.of("identities",currentIdentities(p),"wallet",PlayerGuildFunds.balance(p),"deed_preserved",true,"city_terrain_resampled",false,
                    "native_fleet",fleet.stream().sorted().map(String::valueOf).toList(),"game_tick_delta",gameDelta,"native_millis_delta",nativeDelta);
        });
        roadJourneys.appendReloadVerification();
        transitJourneys.appendReloadVerification();
        privateAircraftJourneys.appendReloadVerification();
        serverAction("select the saved furnished property for an exact block comparison",p->select(p,FacilityKind.PENTHOUSE));
        serverAwait("explore the saved property through ordinary chunk requests",this::explore);
        serverAwait("compare actual property blocks after reopen",p->verifyFacility(p,FacilityKind.PENTHOUSE));
        openTerminal(FacilityKind.PENTHOUSE);capture("reopened_property",true);action("close reopened terminal",()->click("Close"));
        action("finish with normal world shutdown",()->{if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("final native shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
    }

    /** Actual generated workshop, real explosion event, normal city scheduler and same-world reopen.
     * The only destructive stimulus is the explicit disposable Minecraft explosion. No job or
     * chronicle event is inserted, no repair helper is invoked, and the native clock is not changed. */
    private void planGeneratedHistoryRepair(){
        serverAwait("native society initialization ready for owner history opt-in",p->
                com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(p.server)
                        &&SocietyServices.nativeData(p.server).isWorldAgeInitialized());
        serverAction("enable history through the actual owner command",p->{
            NativeHistoryClientProbe.absent(p);NativeHistoryClientProbe.enable(p);
        });
        serverAction("select the naturally generated workshop",p->select(p,FacilityKind.WORKSHOP));
        serverAwait("explore only the reserved workshop chunks",this::explore);
        serverAwait("verify actual completed workshop",p->verifyFacility(p,FacilityKind.WORKSHOP));
        serverAwait("wait for native public property and repair provider registration",p->{
            var state=CityLifeService.state(p.server);
            if(state==null)return false;
            var facility=selected.get(FacilityKind.WORKSHOP);
            var property=state.property(facility.id());
            return property!=null&&property.owner().kind()==com.huntersandgates.citylife.CityLifeState.OwnerKind.PUBLIC
                    &&property.renter()==null&&state.business(facility.id())!=null&&state.publicBalance(facility.countryId())>128;
        });
        serverAction("identify untouched original workshop wall and place observer",p->{
            var f=selected.get(FacilityKind.WORKSHOP);var b=f.footprint();var level=p.serverLevel();
            historyRepairPoint=new BlockPos(b.minX()+8,f.groundY()+2,b.minZ()+2);
            historyRepairOriginal=level.getBlockState(historyRepairPoint);
            check(level.hasChunkAt(historyRepairPoint)&&historyRepairOriginal.is(Blocks.LIGHT_BLUE_STAINED_GLASS)
                    &&historyRepairOriginal.equals(ModernFacilityTemplates.block(f,historyRepairPoint.getX(),historyRepairPoint.getY(),historyRepairPoint.getZ())),
                    "The original generated workshop glass is not present");
            observe(p,FacilityKind.WORKSHOP);
        });
        waitFor("original workshop scene synchronized",this::viewReady);
        // The native Society cycle is a whole 24,000-game-tick day. Align
        // the destructive stimulus with the next real day, not a forced cycle.
        // Each checkpoint keeps the original watchdog and the entire fixture
        // keeps its original total/process/job limits.
        serverAwait("freeze natural next society repair boundary",p->{
            var data=SocietyServices.nativeData(p.server);
            long last=data.getLastSimulationTick(),now=p.serverLevel().getGameTime();
            check(com.nexshey.huntersociety.simulation.HunterSocietySimulation.SIMULATION_INTERVAL_TICKS==REPAIR_DAY_TICKS,
                    "Pinned native society interval changed");
            if(last<0||now>=last+REPAIR_DAY_TICKS-REPAIR_LEAD_TICKS)return false;
            check(now>=last,"Native society clock went backwards");
            repairDayCycle=data.getSimulationCycle();repairDayLastTick=last;repairDayEntryTick=now;
            repairDaySamples.clear();serviceEvidence=Map.of("repair_clock",repairClockEvidence());
            return true;
        });
        for(int offset=REPAIR_CHECKPOINT_TICKS;offset<REPAIR_DAY_TICKS-REPAIR_LEAD_TICKS;offset+=REPAIR_CHECKPOINT_TICKS){
            final int milestone=offset;
            serverAwait("observe natural repair day checkpoint "+milestone,p->observeRepairClock(p,milestone));
        }
        serverAwait("observe natural repair day checkpoint 23400",p->observeRepairClock(p,REPAIR_DAY_TICKS-REPAIR_LEAD_TICKS));
        capture("history_repair_before",false,()->historyRepairClientBlock(false));
        serverAction("native explosion records real destroyed original block",p->{
            var level=p.serverLevel();var state=CityLifeService.state(p.server);
            var facility=selected.get(FacilityKind.WORKSHOP);
            var prior=state.repairs().stream().map(j->j.id()).collect(java.util.stream.Collectors.toSet());
            historyRepairCycle=CityLifeService.cycle(p.server);repairDamageTick=level.getGameTime();
            check(historyRepairCycle==repairDayCycle&&SocietyServices.nativeData(p.server).getLastSimulationTick()==repairDayLastTick
                    &&repairDamageTick>=repairDayLastTick+REPAIR_DAY_TICKS-REPAIR_LEAD_TICKS
                    &&repairDamageTick<repairDayLastTick+REPAIR_DAY_TICKS
                    &&level.hasChunkAt(historyRepairPoint)&&level.getBlockState(historyRepairPoint).equals(historyRepairOriginal),
                    "Damage must precede the frozen natural next cycle and destroy the actual original block");
            level.explode(null,historyRepairPoint.getX()+.5,historyRepairPoint.getY()+.5,historyRepairPoint.getZ()+.5,
                    4,net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
            check(level.getBlockState(historyRepairPoint).isAir(),"Native explosion did not actually remove the selected original block");
            var position=new com.huntersandgates.citylife.CityLifeState.Position(historyRepairPoint.getX(),historyRepairPoint.getY(),historyRepairPoint.getZ());
            var job=state.repairs().stream().filter(j->!prior.contains(j.id())&&j.facility().equals(facility.id())
                    &&j.blocks().stream().anyMatch(b->b.position().equals(position)&&b.block().equals("minecraft:light_blue_stained_glass")))
                    .findFirst().orElseThrow(()->new IllegalStateException("The native explosion did not retain the exact damaged block"));
            check(job.observedCycle()==historyRepairCycle&&job.restored()==0,"Unexpected native repair creation cycle or progress");
            historyRepairJob=job.id();
            historyRepairStarted=com.huntersandgates.history.CityChronicleSource.identity(job.id(),com.huntersandgates.history.WorldChronicle.Kind.CITY_REPAIR_STARTED);
            var history=com.huntersandgates.history.NativeChronicleRuntime.configured(p.server).orElseThrow();
            check(history.archivedEvent(historyRepairStarted).isEmpty(),"A threatened or destroyed block alone cannot be historical repair");
            var damage=new LinkedHashMap<String,Object>();
            damage.put("repair_job",job.id().toString());damage.put("facility",facility.id());
            damage.put("country",facility.countryId());damage.put("city",facility.cityId());damage.put("player",p.getUUID().toString());
            damage.put("position",List.of(position.x(),position.y(),position.z()));damage.put("original",historyRepairOriginal.toString());
            damage.put("damaged","minecraft:air");damage.put("observed_cycle",historyRepairCycle);damage.put("original_blocks",job.blocks().size());
            damage.put("repair_clock",repairClockEvidence());damage.put("damage_game_tick",repairDamageTick);
            serviceEvidence=Map.copyOf(damage);
        });
        capture("history_repair_damaged",false,()->historyRepairClientBlock(true));
        serverAwait("observe autonomous city reconstruction and causal archive",p->{
            var state=CityLifeService.state(p.server);
            var job=state.repairs().stream().filter(j->j.id().equals(historyRepairJob)).findFirst().orElse(null);
            check(job!=null,"Native repair job expired without verified completion");
            var level=p.serverLevel();var data=SocietyServices.nativeData(p.server);
            var progress=new LinkedHashMap<String,Object>();
            progress.put("game_tick",level.getGameTime());progress.put("cycle",data.getSimulationCycle());
            progress.put("last_simulation_tick",data.getLastSimulationTick());progress.put("cursor",job.cursor());progress.put("restored",job.restored());
            progress.put("target_loaded",level.hasChunkAt(historyRepairPoint));
            if(level.hasChunkAt(historyRepairPoint))progress.put("target_state",level.getBlockState(historyRepairPoint).toString());
            progress.put("public_balance",state.publicBalance(selected.get(FacilityKind.WORKSHOP).countryId()));
            if(!job.complete()){
                var pending=job.blocks().get(job.cursor()).position();var pos=new BlockPos(pending.x(),pending.y(),pending.z());
                progress.put("pending_position",List.of(pending.x(),pending.y(),pending.z()));progress.put("pending_loaded",level.hasChunkAt(pos));
                if(level.hasChunkAt(pos)){
                    progress.put("pending_state",level.getBlockState(pos).toString());
                    progress.put("pending_occupants",level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(pos),
                            entity->entity instanceof net.minecraft.world.entity.LivingEntity||entity.canBeCollidedWith()).size());
                }
            }
            var live=new LinkedHashMap<>(serviceEvidence);live.put("repair_progress",Map.copyOf(progress));serviceEvidence=Map.copyOf(live);
            if(!job.complete()||!level.hasChunkAt(historyRepairPoint)||!level.getBlockState(historyRepairPoint).equals(historyRepairOriginal))return false;
            check(data.getSimulationCycle()>repairDayCycle&&data.getLastSimulationTick()>=repairDayLastTick+REPAIR_DAY_TICKS
                    &&data.getLastSimulationTick()<=level.getGameTime(),"Native repair did not cross its frozen natural day");
            check(job.restored()>0&&job.restored()<=job.blocks().size(),"No paid original-block restoration was observed");
            var history=com.huntersandgates.history.NativeChronicleRuntime.configured(p.server).orElseThrow();
            var kind=job.restored()==job.blocks().size()?com.huntersandgates.history.WorldChronicle.Kind.CITY_REPAIR_COMPLETED:
                    com.huntersandgates.history.WorldChronicle.Kind.CITY_REPAIR_PARTIAL;
            historyRepairFinal=com.huntersandgates.history.CityChronicleSource.identity(job.id(),kind);
            var start=history.archivedEvent(historyRepairStarted).orElse(null);
            var end=history.archivedEvent(historyRepairFinal).orElse(null);
            if(start==null||end==null)return false;
            var region=com.huntersandgates.history.CivicChronicleSource.countryRegion(history.seed(),selected.get(FacilityKind.WORKSHOP).countryId());
            check(start.cycle()>historyRepairCycle&&end.cycle()>=start.cycle()&&start.region().equals(region)&&end.region().equals(region)
                    &&start.kind()==com.huntersandgates.history.WorldChronicle.Kind.CITY_REPAIR_STARTED&&end.kind()==kind
                    &&start.origin()==com.huntersandgates.history.WorldChronicle.Origin.COMMITTED
                    &&end.origin()==com.huntersandgates.history.WorldChronicle.Origin.COMMITTED
                    &&start.visibility()==com.huntersandgates.history.WorldChronicle.Visibility.PUBLIC
                    &&end.visibility()==com.huntersandgates.history.WorldChronicle.Visibility.PUBLIC
                    &&start.subjects().isEmpty()&&end.subjects().isEmpty()&&start.causes().isEmpty()
                    &&end.causes().equals(List.of(start.id())), "Invalid archived native repair provenance");
            var details=new LinkedHashMap<>(serviceEvidence);details.put("restored",job.restored());details.put("cursor",job.cursor());
            details.put("restored_block",p.serverLevel().getBlockState(historyRepairPoint).toString());
            details.put("region",region.toString());details.put("history_seed",Long.toString(history.seed()));details.put("started_id",start.id().toString());details.put("started_cycle",start.cycle());
            details.put("final_id",end.id().toString());details.put("final_cycle",end.cycle());details.put("final_kind",end.kind().name());
            details.put("final_cause",start.id().toString());
            details.put("repair_finish_cycle",data.getSimulationCycle());details.put("repair_finish_tick",level.getGameTime());
            details.put("repair_finish_last_simulation_tick",data.getLastSimulationTick());
            serviceEvidence=Map.copyOf(details);return true;
        });
        capture("history_repair_restored",false,()->historyRepairClientBlock(false));
        serverAction("save generated workshop and original archived receipts",p->p.server.saveEverything(false,true,true));
        action("close generated history world normally",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("generated history integrated server stopped",()->mc.level==null&&mc.player==null&&mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        waitTicks("generated history closed-world interval",80);
        action("reopen same generated history world",()->{reloading=true;mc.createWorldOpenFlows().openWorld(folder,()->{throw new IllegalStateException("Generated history reopen failed");});});
        waitFor("generated history world rejoined",this::joined);
        action("retain rejoined history customer",()->{check(playerId.equals(mc.player.getUUID()),"Original world customer changed");reloading=false;});
        serverAction("reselect saved workshop with unchanged world identity",p->{
            check(currentIdentities(p).equals(identities),"Saved physical world plans changed");
            infrastructure=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();select(p,FacilityKind.WORKSHOP);
        });
        serverAwait("explore saved workshop through normal chunk requests",this::explore);
        serverAwait("verify actual repaired block and causal receipts after reopen",p->{
            if(!InfrastructureServer.isReady(p.serverLevel(),selected.get(FacilityKind.WORKSHOP).id()))return false;
            var history=com.huntersandgates.history.NativeChronicleRuntime.configured(p.server).orElse(null);
            if(history==null)return false;
            var start=history.archivedEvent(historyRepairStarted).orElseThrow();var end=history.archivedEvent(historyRepairFinal).orElseThrow();
            check(p.serverLevel().getBlockState(historyRepairPoint).equals(historyRepairOriginal)
                    &&start.cycle()==((Number)serviceEvidence.get("started_cycle")).longValue()
                    &&end.cycle()==((Number)serviceEvidence.get("final_cycle")).longValue()
                    &&end.kind().name().equals(serviceEvidence.get("final_kind"))&&end.causes().equals(List.of(start.id())),
                    "Reopened native world lost the original repair or causal record");
            reloadEvidence=Map.of("identities",currentIdentities(p),"repair_job",historyRepairJob.toString(),
                    "started_id",start.id().toString(),"final_id",end.id().toString(),"restored_block",historyRepairOriginal.toString(),
                    "player",p.getUUID().toString());observe(p,FacilityKind.WORKSHOP);return true;
        });
        waitFor("reopened workshop scene synchronized",this::viewReady);
        capture("history_repair_reopened",false,()->historyRepairClientBlock(false));
        action("finish generated history world with normal shutdown",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("generated history final native shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
    }

    private Map<String,Object> repairClockEvidence(){
        return Map.of("interval",REPAIR_DAY_TICKS,"initial_cycle",repairDayCycle,
                "last_simulation_tick",repairDayLastTick,"entry_tick",repairDayEntryTick,
                "boundary_tick",repairDayLastTick+REPAIR_DAY_TICKS,"checkpoints",List.copyOf(repairDaySamples));
    }

    private boolean observeRepairClock(ServerPlayer p,int offset){
        var data=SocietyServices.nativeData(p.server);long now=p.serverLevel().getGameTime();
        check(data.getSimulationCycle()==repairDayCycle&&data.getLastSimulationTick()==repairDayLastTick
                &&now>=repairDayEntryTick&&now<repairDayLastTick+REPAIR_DAY_TICKS,
                "Frozen native repair boundary changed or passed before damage");
        if(now<repairDayLastTick+offset)return false;
        check(repairDaySamples.isEmpty()||now>=repairDaySamples.getLast(),"Native repair clock moved backwards");
        repairDaySamples.add(now);serviceEvidence=Map.of("repair_clock",repairClockEvidence());return true;
    }

    private boolean historyRepairClientBlock(boolean damaged){
        return viewReady()&&mc.level.hasChunkAt(historyRepairPoint)&&(damaged?mc.level.getBlockState(historyRepairPoint).isAir():
                mc.level.getBlockState(historyRepairPoint).equals(historyRepairOriginal));
    }

    /** Actual generated households, native fire tick and evacuation scheduler, automatic park memorial.
     * The fixture controls only the fire stimulus and observer, never jobs, civilians, closure or history. */
    private void planGeneratedHistoryMemorial(){
        serverAwait("native society initialized for generated memorial",p->
                com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(p.server)
                        &&SocietyServices.nativeData(p.server).isWorldAgeInitialized());
        serverAction("enable history through real memorial owner command",p->{
            NativeHistoryClientProbe.absent(p);NativeHistoryClientProbe.enable(p);
            var park=selected.get(FacilityKind.PARK);
            selected.put(FacilityKind.PARK,infrastructure.facilities().stream().filter(f->f.kind()==FacilityKind.PARK
                    &&f.countryId()==park.countryId()&&f.cityId()==park.cityId())
                    .min(Comparator.comparing(InfrastructurePlan.Facility::id)).orElseThrow());
        });
        for(FacilityKind kind:List.of(FacilityKind.APARTMENT,FacilityKind.SCHOOL,FacilityKind.GOVERNMENT,
                FacilityKind.HOTEL,FacilityKind.HOSPITAL,FacilityKind.CLINIC,FacilityKind.FIRE_STATION,FacilityKind.PARK)){
            serverAction("select generated memorial service "+kind,p->select(p,kind));
            serverAwait("explore generated memorial service "+kind,this::explore);
            serverAwait("wait for registered generated service "+kind,p->{
                var facility=selected.get(kind);var state=CityLifeService.state(p.server);
                return InfrastructureServer.isReady(p.serverLevel(),facility.id())&&state!=null&&state.property(facility.id())!=null;
            });
        }
        serverAwait("require generated living civilians and staffed fire service",p->{
            var state=CityLifeService.state(p.server);var park=selected.get(FacilityKind.PARK);
            var fire=state.business(selected.get(FacilityKind.FIRE_STATION).id());
            return state.civilians().stream().anyMatch(c->c.country()==park.countryId()&&c.city()==park.cityId()&&c.health()>0)
                    &&fire!=null&&!fire.employees().isEmpty();
        });
        serverAwait("verify actual generated park before incident",p->verifyFacility(p,FacilityKind.PARK));
        serverAction("position native observer at the original generated park corner",p->{
            var park=selected.get(FacilityKind.PARK);var b=park.footprint();
            memorialBase=new BlockPos(b.minX()+7,park.groundY()+1,b.minZ()+7);
            memorialFire=new BlockPos(b.minX()+16,park.groundY()+1,b.minZ()+16);
            positionMemorialObserver(p);
        });
        waitFor("original generated park observer synchronized",this::viewReady);
        serverAwait("observe empty original park memorial corner",p->{
            var park=selected.get(FacilityKind.PARK);var level=p.serverLevel();
            // A completed construction receipt does not guarantee its chunks
            // remain loaded after explicit exploration. Observe the original
            // corner only once the real nearby client has loaded both cells.
            boolean baseLoaded=level.hasChunkAt(memorialBase),fireLoaded=level.hasChunkAt(memorialFire);
            var preflight=new LinkedHashMap<String,Object>();
            preflight.put("base_loaded",baseLoaded);preflight.put("fire_loaded",fireLoaded);
            preflight.put("base_position",List.of(memorialBase.getX(),memorialBase.getY(),memorialBase.getZ()));
            preflight.put("fire_position",List.of(memorialFire.getX(),memorialFire.getY(),memorialFire.getZ()));
            serviceEvidence=Map.of("geometry_preflight",Map.copyOf(preflight));
            if(!baseLoaded||!fireLoaded)return false;
            var base=level.getBlockState(memorialBase);var sign=level.getBlockState(memorialBase.above());
            var ground=level.getBlockState(memorialBase.below());
            var template=ModernFacilityTemplates.block(park,memorialBase.getX(),memorialBase.getY()-1,memorialBase.getZ());
            var fire=level.getBlockState(memorialFire);var fireGround=level.getBlockState(memorialFire.below());
            preflight.put("base_state",base.toString());preflight.put("sign_state",sign.toString());
            preflight.put("ground_state",ground.toString());preflight.put("template_ground",String.valueOf(template));
            preflight.put("fire_state",fire.toString());preflight.put("fire_ground",fireGround.toString());
            serviceEvidence=Map.of("geometry_preflight",Map.copyOf(preflight));
            check(base.isAir()&&sign.isAir()&&ground.equals(template)&&fire.isAir()&&fireGround.is(Blocks.SMOOTH_STONE),
                    "Original generated park geometry differs: "+preflight);
            memorialReceipt=CityChronicleSource.identity(park.identity(),WorldChronicle.Kind.CITY_MEMORIAL_INSTALLED);
            check(NativeChronicleRuntime.configured(p.server).orElseThrow().archivedEvent(memorialReceipt).isEmpty(),"Unexpected prior memorial");
            return true;
        });
        capture("history_memorial_before",false,()->memorialClientReady(false));
        serverAction("place actual fire stimulus and schedule native fire tick",p->{
            var level=p.serverLevel();var state=CityLifeService.state(p.server);
            priorMemorialIncidents=state.incidents().stream().map(i->i.id()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            priorMemorialTrips=SocietyServices.state(p.server).transport().trips().stream().map(t->t.id()).collect(java.util.stream.Collectors.toUnmodifiableSet());
            check(level.setBlock(memorialFire,Blocks.FIRE.defaultBlockState(),3)&&level.getBlockState(memorialFire).is(Blocks.FIRE),"Native fire was not placed");
            level.scheduleTick(memorialFire,Blocks.FIRE,1);
            var park=selected.get(FacilityKind.PARK);
            var e=new LinkedHashMap<>(serviceEvidence);
            e.put("park",park.id());e.put("park_identity",park.identity().toString());e.put("country",park.countryId());e.put("city",park.cityId());
            e.put("fire_position",List.of(memorialFire.getX(),memorialFire.getY(),memorialFire.getZ()));
            e.put("memorial_position",List.of(memorialBase.getX(),memorialBase.getY(),memorialBase.getZ()));
            e.put("stimulus_cycle",CityLifeService.cycle(p.server));e.put("actual_fire_placed",true);
            e.put("stimulus_game_tick",level.getGameTime());e.put("player",p.getUUID().toString());
            serviceEvidence=Map.copyOf(e);
        });
        serverAwait("observe native incident and archived fire root",p->{
            var state=CityLifeService.state(p.server);var park=selected.get(FacilityKind.PARK);
            var incident=state.incidents().stream().filter(i->!priorMemorialIncidents.contains(i.id())
                    &&i.kind()==CityLifeState.IncidentKind.FIRE&&i.source().equals("native-fire:"+memorialFire.asLong())
                    &&i.country()==park.countryId()&&i.city()==park.cityId()).findFirst().orElse(null);
            if(incident==null)return false;
            memorialIncident=incident.id();memorialRoot=CityChronicleSource.rootId(incident.id(),CityChronicleSource.IncidentType.FIRE);
            memorialClosure=CityChronicleSource.closureId(incident.id());
            var history=NativeChronicleRuntime.configured(p.server).orElseThrow();
            var root=history.archivedEvent(memorialRoot).orElse(null);if(root==null)return false;
            check(root.kind()==WorldChronicle.Kind.CITY_FIRE_REPORTED&&root.causes().isEmpty()
                    &&root.origin()==WorldChronicle.Origin.COMMITTED&&root.visibility()==WorldChronicle.Visibility.PUBLIC
                    &&root.subjects().isEmpty(),"Invalid archived fire root");
            var details=new LinkedHashMap<>(serviceEvidence);details.put("incident",incident.id().toString());
            details.put("root_id",root.id().toString());details.put("root_cycle",root.cycle());details.put("region",root.region().toString());
            details.put("history_seed",Long.toString(history.seed()));serviceEvidence=Map.copyOf(details);return true;
        });
        serverAwait("observe autonomous emergency ticket and living civilian safe arrival",p->{
            var state=CityLifeService.state(p.server);var incident=state.incident(memorialIncident);
            check(incident!=null,"Native incident disappeared");
            if(incident.affected().isEmpty()||incident.hospital().isEmpty()||incident.shelter().isEmpty())return false;
            for(var trip:SocietyServices.state(p.server).transport().trips()){
                if(priorMemorialTrips.contains(trip.id())||trip.actor().kind()!=TransportState.ActorKind.CIVILIAN
                        ||!incident.affected().contains(trip.actor().id())||trip.purpose()!=TransportState.Purpose.EMERGENCY
                        ||trip.status()!=TransportState.Status.ARRIVED||trip.origin().equals(trip.destination())
                        ||!(trip.destination().equals(incident.hospital())||trip.destination().equals(incident.shelter())))continue;
                var person=state.civilian(trip.actor().id());
                if(person==null||person.health()<=0||person.trip()!=null||!person.location().equals(trip.destination()))continue;
                long observedTick=p.serverLevel().getGameTime();
                check(trip.paid()==0&&trip.completedCycle()>=trip.createdCycle()
                        &&trip.createdCycle()>=((Number)serviceEvidence.get("stimulus_game_tick")).longValue()/20
                        &&trip.completedCycle()<=observedTick/20,"Invalid emergency journey accounting or native clock");
                var e=new LinkedHashMap<String,Object>();e.put("trip",trip.id().toString());e.put("civilian",person.id().toString());
                e.put("origin",trip.origin());e.put("destination",trip.destination());e.put("health",person.health());e.put("paid",trip.paid());
                e.put("created_cycle",trip.createdCycle());e.put("completed_cycle",trip.completedCycle());e.put("routes",trip.routes());
                e.put("observed_game_tick",observedTick);e.put("actor_kind",trip.actor().kind().name());
                e.put("purpose",trip.purpose().name());e.put("status",trip.status().name());
                e.put("affected_count",incident.affected().size());e.put("hospital",incident.hospital());e.put("shelter",incident.shelter());
                evacuationEvidence=Map.copyOf(e);return true;
            }
            return false;
        });
        serverAwait("observe native incident closure and automatic installed memorial",p->{
            var incident=CityLifeService.state(p.server).incident(memorialIncident);
            if(incident==null||incident.status()!=CityLifeState.IncidentStatus.CLOSED||!incident.nativeResolved()
                    ||p.serverLevel().getBlockState(memorialFire).is(Blocks.FIRE)||!memorialServerReady(p,false))return false;
            var history=NativeChronicleRuntime.configured(p.server).orElseThrow();
            var closure=history.archivedEvent(memorialClosure).orElseThrow();var receipt=history.archivedEvent(memorialReceipt).orElseThrow();
            var e=new LinkedHashMap<>(serviceEvidence);e.put("evacuation",evacuationEvidence);
            e.put("closure_id",closure.id().toString());e.put("closure_cycle",closure.cycle());e.put("closure_cause",closure.causes().getFirst().toString());
            e.put("memorial_id",receipt.id().toString());e.put("memorial_cycle",receipt.cycle());e.put("memorial_cause",receipt.causes().getFirst().toString());
            e.put("native_incident_closed",true);e.put("fire_absent",true);e.put("waxed_both_faces",true);
            e.put("inscription",memorialLines(closure.cycle()));serviceEvidence=Map.copyOf(e);positionMemorialObserver(p);return true;
        });
        capture("history_memorial_installed",false,()->memorialClientReady(true));
        serverAction("save native evacuation closure and original memorial",p->p.server.saveEverything(false,true,true));
        action("close generated memorial world normally",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("generated memorial integrated server stopped",()->mc.level==null&&mc.player==null&&mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        waitTicks("generated memorial closed-world interval",80);
        action("reopen same generated memorial world",()->{reloading=true;mc.createWorldOpenFlows().openWorld(folder,()->{throw new IllegalStateException("Generated memorial reopen failed");});});
        waitFor("generated memorial world rejoined",this::joined);
        action("retain original memorial observer",()->{check(playerId.equals(mc.player.getUUID()),"Observer changed");reloading=false;});
        serverAction("reselect original generated park and world identities",p->{
            check(currentIdentities(p).equals(identities),"Saved physical world plans changed");
            infrastructure=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();select(p,FacilityKind.PARK);
        });
        serverAwait("explore saved park through normal chunk requests",this::explore);
        serverAwait("verify same memorial closure and evacuation after actual reopen",p->{
            if(!InfrastructureServer.isReady(p.serverLevel(),selected.get(FacilityKind.PARK).id())||!memorialServerReady(p,true))return false;
            var incident=CityLifeService.state(p.server).incident(memorialIncident);
            var trip=SocietyServices.state(p.server).transport().trip(UUID.fromString((String)evacuationEvidence.get("trip")));
            check(incident!=null&&incident.nativeResolved()&&incident.status()==CityLifeState.IncidentStatus.CLOSED
                    &&trip!=null&&trip.status()==TransportState.Status.ARRIVED&&trip.actor().kind()==TransportState.ActorKind.CIVILIAN
                    &&trip.purpose()==TransportState.Purpose.EMERGENCY&&trip.actor().id().toString().equals(evacuationEvidence.get("civilian"))
                    &&trip.origin().equals(evacuationEvidence.get("origin"))&&trip.destination().equals(evacuationEvidence.get("destination"))
                    &&trip.routes().equals(evacuationEvidence.get("routes"))&&trip.paid()==((Number)evacuationEvidence.get("paid")).longValue()
                    &&trip.createdCycle()==((Number)evacuationEvidence.get("created_cycle")).longValue()
                    &&trip.completedCycle()==((Number)evacuationEvidence.get("completed_cycle")).longValue(),
                    "Reopened native incident or evacuation differs");
            var persistedTicket=new LinkedHashMap<String,Object>();
            persistedTicket.put("trip",trip.id().toString());persistedTicket.put("civilian",trip.actor().id().toString());
            persistedTicket.put("actor_kind",trip.actor().kind().name());persistedTicket.put("purpose",trip.purpose().name());
            persistedTicket.put("status",trip.status().name());persistedTicket.put("origin",trip.origin());
            persistedTicket.put("destination",trip.destination());persistedTicket.put("routes",trip.routes());
            persistedTicket.put("paid",trip.paid());persistedTicket.put("created_cycle",trip.createdCycle());
            persistedTicket.put("completed_cycle",trip.completedCycle());
            reloadEvidence=Map.of("identities",currentIdentities(p),"incident",memorialIncident.toString(),"trip",trip.id().toString(),
                    "root_id",memorialRoot.toString(),"closure_id",memorialClosure.toString(),"memorial_id",memorialReceipt.toString(),
                    "waxed_both_faces",true,"player",p.getUUID().toString(),"evacuation",Map.copyOf(persistedTicket));
            positionMemorialObserver(p);return true;
        });
        capture("history_memorial_reopened",false,()->memorialClientReady(true));
        action("finish generated memorial world normally",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("generated memorial final native shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
    }

    private static List<String> memorialLines(long cycle){return List.of("City remembrance","City fire","Response closed","Cycle "+cycle);}

    private void positionMemorialObserver(ServerPlayer p){
        observed=selected.get(FacilityKind.PARK);
        viewpoint=new Vec3(memorialBase.getX()+.5,memorialBase.getY()+.05,memorialBase.getZ()+3.1);
        p.setGameMode(GameType.SPECTATOR);p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,180,5);
    }

    private boolean memorialServerReady(ServerPlayer p,boolean reopened){
        var history=NativeChronicleRuntime.configured(p.server).orElse(null);if(history==null)return false;
        var root=history.archivedEvent(memorialRoot).orElse(null);var closure=history.archivedEvent(memorialClosure).orElse(null);
        var receipt=history.archivedEvent(memorialReceipt).orElse(null);if(root==null||closure==null||receipt==null)return false;
        var region=CivicChronicleSource.countryRegion(history.seed(),selected.get(FacilityKind.PARK).countryId());
        check(root.kind()==WorldChronicle.Kind.CITY_FIRE_REPORTED&&closure.kind()==WorldChronicle.Kind.CITY_CLOSED_OBSERVED
                &&receipt.kind()==WorldChronicle.Kind.CITY_MEMORIAL_INSTALLED&&root.cycle()<=closure.cycle()&&closure.cycle()<=receipt.cycle()
                &&root.causes().isEmpty()&&closure.causes().equals(List.of(root.id()))&&receipt.causes().equals(List.of(closure.id())),"Invalid memorial causality");
        for(var e:List.of(root,closure,receipt))check(e.region().equals(region)&&e.origin()==WorldChronicle.Origin.COMMITTED
                &&e.visibility()==WorldChronicle.Visibility.PUBLIC&&e.subjects().isEmpty(),"Invalid public memorial provenance");
        var level=p.serverLevel();if(!level.hasChunkAt(memorialBase))return false;
        check(level.getBlockState(memorialBase).is(Blocks.POLISHED_DEEPSLATE)&&level.getBlockState(memorialBase.above()).is(Blocks.OAK_SIGN)
                &&level.getBlockEntity(memorialBase.above()) instanceof SignBlockEntity,"Archived memorial lacks original physical plaque");
        var sign=(SignBlockEntity)level.getBlockEntity(memorialBase.above());
        check(sign.isWaxed()&&sign.getPersistentData().hasUUID("huntersgates:history_memorial")
                &&sign.getPersistentData().getUUID("huntersgates:history_memorial").equals(closure.id()),"Invalid original plaque marker");
        var lines=memorialLines(closure.cycle());
        for(int i=0;i<lines.size();i++)check(sign.getFrontText().getMessage(i,false).getString().equals(lines.get(i))
                &&sign.getBackText().getMessage(i,false).getString().equals(lines.get(i)),"Invalid original plaque text");
        if(reopened)check(root.cycle()==((Number)serviceEvidence.get("root_cycle")).longValue()
                &&closure.cycle()==((Number)serviceEvidence.get("closure_cycle")).longValue()
                &&receipt.cycle()==((Number)serviceEvidence.get("memorial_cycle")).longValue(),"Historical receipt changed on reopen");
        return true;
    }

    private boolean memorialClientReady(boolean expected){
        if(!viewReady()||!mc.level.hasChunkAt(memorialBase))return false;
        if(!expected)return mc.level.getBlockState(memorialBase).isAir()&&mc.level.getBlockState(memorialBase.above()).isAir();
        if(!mc.level.getBlockState(memorialBase).is(Blocks.POLISHED_DEEPSLATE)
                ||!(mc.level.getBlockEntity(memorialBase.above()) instanceof SignBlockEntity sign))return false;
        var lines=memorialLines(((Number)serviceEvidence.get("closure_cycle")).longValue());
        for(int i=0;i<lines.size();i++)if(!sign.getFrontText().getMessage(i,false).getString().equals(lines.get(i)))return false;
        return true;
    }

    /** Separate natural-coast gate: genuine paid outbound/return rides and the same saved native fleet. */
    private void planFerry(){
        serverAction("require naturally admitted connected ferry ports",p->{
            var rail=RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow();
            check(!infrastructure.coasts().isEmpty()&&rail.links().stream().anyMatch(l->rail.stop(l.from()).orElseThrow().track().getTransportMode()==org.mtr.core.data.TransportMode.BOAT),
                    "The selected normal-terrain world has no automatically admitted navigable ferry connection");
        });
        serverAwait("automatic native ferry registration and depot paths ready",p->RailInfrastructureServer.nativeReady(p.serverLevel()));
        action("begin observed ferry journey cost window",()->ModernRuntimeCostProbe.window(ModernRuntimeCostProbe.Window.JOURNEYS));
        serverAction("protect the disposable noncombat ferry observer from mob attacks",observerProtection::begin);
        transitJourneys.appendFerryJourneys();
        serverAction("remove the disposable ferry observer guard before the real checkpoint",observerProtection::end);
        serverAction("checkpoint the original ferry wallet and native fleet",p->{
            walletSaved=PlayerGuildFunds.balance(p);savedGameTime=p.serverLevel().getGameTime();
            var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();savedNativeClock=simulator.getCurrentMillis();
            savedFleet=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow()).keySet();
            check(!savedFleet.isEmpty(),"Generated ferries have no native fleet to save");
            serviceEvidence=Map.of("gold_saved",walletSaved,"game_time_saved",savedGameTime,"native_clock_saved",savedNativeClock,
                    "native_fleet_saved",savedFleet.stream().sorted().map(String::valueOf).toList());
            p.server.saveEverything(false,true,true);
        });
        action("save and close the real integrated ferry world",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("integrated ferry server shut down normally",()->mc.level==null&&mc.player==null&&mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        waitTicks("closed ferry world interval",80);
        action("reopen the same saved ferry world",()->{ModernRuntimeCostProbe.window(ModernRuntimeCostProbe.Window.REOPEN);reloading=true;mc.createWorldOpenFlows().openWorld(folder,()->{throw new IllegalStateException("Native ferry world reopen failed");});});
        waitFor("saved ferry world rejoined",this::joined);
        action("retain rejoined ferry customer",()->{playerId=mc.player.getUUID();reloading=false;});
        serverAwait("saved ferry operations restored without fleet regeneration",p->RailInfrastructureServer.nativeReady(p.serverLevel()));
        serverAction("verify original ferry customer state without observer protection after reopen",observerProtection::verifyReopened);
        serverAction("verify frozen ferry plans wallet and fleet after actual reload",p->{
            check(ModernWorldServer.enabled(p.serverLevel())&&currentIdentities(p).equals(identities),"Saved ferry geography changed");
            check(PlayerGuildFunds.balance(p)==walletSaved,"The exact ferry wallet changed after reopen");
            check(WorldCityServer.terrainDiagnosticsFor(p.serverLevel()).isEmpty(),"Ferry reload resampled native terrain");
            var simulator=MtrNativeAdapter.simulator(p.serverLevel()).orElseThrow();
            var fleet=MtrJourneyServer.fleet(simulator,RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow()).keySet();
            check(fleet.equals(savedFleet),"Ferry reopen duplicated or replaced native fleet identities");
            long gameDelta=p.serverLevel().getGameTime()-savedGameTime,nativeDelta=simulator.getCurrentMillis()-savedNativeClock;
            check(gameDelta>=0&&nativeDelta>=0&&Math.abs(nativeDelta-50*gameDelta)<=500,"Ferry simulation advanced while its world was closed");
            reloadEvidence=Map.of("identities",currentIdentities(p),"wallet",PlayerGuildFunds.balance(p),"city_terrain_resampled",false,
                    "native_fleet",fleet.stream().sorted().map(String::valueOf).toList(),"game_tick_delta",gameDelta,"native_millis_delta",nativeDelta);
        });
        transitJourneys.appendReloadVerification();
        action("finish ferry proof with normal world shutdown",()->{if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("final native ferry shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
    }

    private void planOrder(){
        serverAction("verify cold modern generation targets",orderProbe::begin);
        for(int i=0;i<(ModernGenerationOrderProbe.MAX_CHUNKS+7)/8;i++)serverAction("ordered modern generation group "+(i+1),orderProbe::generateBatch);
        for(int i=0;i<(ModernGenerationOrderProbe.MAX_CHUNKS+7)/8;i++)serverAction("full-height modern scan group "+(i+1),orderProbe::scanBatch);
        serverAction("finish actual modern construction order evidence",p->{orderEvidence=orderProbe.finish(p);p.server.saveEverything(false,true,true);});
        action("save and close the generation-order world",()->{mc.options.hideGui=false;if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("generation-order server stopped normally",()->mc.level==null&&mc.player==null&&mc.getSingleplayerServer()==null&&mc.screen instanceof TitleScreen);
        action("verify generation-order saved world and released plans",()->orderEvidence=orderProbe.stopped());
    }

    private Map<String,String> currentIdentities(ServerPlayer p){return Map.of(
            "cities",WorldCityServer.planFor(p.serverLevel()).orElseThrow().fingerprint(),
            "roads",RoadNetworkServer.planFor(p.serverLevel()).orElseThrow().fingerprint(),
            "facilities",InfrastructureServer.planFor(p.serverLevel()).orElseThrow().fingerprint(),
            "construction",RoadConstructionServer.planFor(p.serverLevel()).orElseThrow().fingerprint(),
            "rail",RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow().fingerprint());}
    private void beginWorld(ServerPlayer p){
        check(ModernWorldServer.enabled(p.serverLevel()),"Ordinary creation did not activate the complete modern policy");
        infrastructure=InfrastructureServer.planFor(p.serverLevel()).orElseThrow();identities.putAll(currentIdentities(p));
        var cities=WorldCityServer.planFor(p.serverLevel()).orElseThrow();var terrain=WorldCityServer.terrainFor(p.serverLevel()).orElseThrow();
        var admitted=cities.sites().stream().filter(s->terrain.admitted(s.countryId(),s.cityId())).toList();
        if(!FERRY_ONLY)check(admitted.stream().map(s->s.countryId()).distinct().count()==2,"This acceptance world requires naturally admitted cities in both countries");
        int showcase=admitted.stream().filter(s->s.capital()).mapToInt(s->s.countryId()).min().orElse(FERRY_ONLY?-1:Integer.MIN_VALUE);
        check(showcase!=Integer.MIN_VALUE,"This acceptance world requires a naturally admitted capital");
        if(!FERRY_ONLY)check(cities.sites().stream().anyMatch(s->!s.capital()&&terrain.admitted(s.countryId(),s.cityId())),"This acceptance world requires a naturally admitted regional city");
        check(infrastructure.omissions().stream().allMatch(o->o.kind()==FacilityKind.PORT&&Set.of("no_coastal_water","no_safe_access").contains(o.reason())
                ||o.kind()==FacilityKind.ISLAND_ESTATE&&o.reason().equals("no_coastal_water")),"Required facility placement was omitted: "+infrastructure.omissions());
        var rail=RailInfrastructureServer.planFor(p.serverLevel()).orElseThrow();
        for(FacilityKind kind:FacilityKind.values())infrastructure.facilities().stream().filter(f->f.kind()==kind&&f.countryId()==showcase&&f.cityId()==0).findFirst().ifPresent(f->selected.put(kind,f));
        p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow().golds=1_000_000;
        p.setGameMode(GameType.SPECTATOR);
        worldEvidence=Map.of("seed",seed,"countries",COUNTRIES.countryCount(),"country_size",COUNTRIES.countrySize(),"regional_sites_per_country",COUNTRIES.regionalCities(),
                "identities",Map.copyOf(identities),"facilities",infrastructure.facilities().size(),"coastal_sites",infrastructure.coasts().size(),
                "road_vertices",RoadConstructionServer.planFor(p.serverLevel()).orElseThrow().vertices().size(),"native_rail_segments",rail.tracks().size(),
                "coastal_exclusions",infrastructure.omissions().stream().map(o->Map.of("country",o.site().countryId(),"city",o.site().cityId(),"kind",o.kind().name(),"reason",o.reason())).toList());
        var details=new LinkedHashMap<>(worldEvidence);details.put("rail_omissions",rail.omissions());details.put("showcase_country",showcase);
        details.put("admitted_sites",admitted.stream().map(s->Map.of("country",s.countryId(),"city",s.cityId(),"capital",s.capital())).toList());worldEvidence=Map.copyOf(details);
    }
    private void select(ServerPlayer p,FacilityKind kind){
        observed=Optional.ofNullable(selected.get(kind)).orElseThrow(()->new IllegalStateException("No capital facility: "+kind));exploration.clear();var b=observed.footprint();
        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)exploration.add(new ChunkPos(x,z));
    }
    private boolean explore(ServerPlayer p){
        ChunkPos next=exploration.poll();if(next==null)return true;
        check(++chunkRequests<=2048,"Explicit exploration exceeded the fixed fixture budget");p.serverLevel().getChunk(next.x,next.z);return exploration.isEmpty();
    }
    private boolean verifyFacility(ServerPlayer p,FacilityKind kind){
        var f=selected.get(kind);var level=p.serverLevel();if(!InfrastructureServer.isReady(level,f.id()))return false;
        check(level.getBlockState(f.terminal()).is(Blocks.LECTERN),"Generated exterior terminal missing at "+f.id()+" "+f.terminal());
        check(level.getBlockState(f.entrance()).getCollisionShape(level,f.entrance()).isEmpty()&&level.getBlockState(f.entrance().above()).getCollisionShape(level,f.entrance().above()).isEmpty(),"Actual entrance is obstructed");
        check(!level.getBlockState(f.entrance().below()).getCollisionShape(level,f.entrance().below()).isEmpty(),"Actual entrance has no foundation");
        Map<String,Integer> palette=new TreeMap<>();var pos=new BlockPos.MutableBlockPos();var b=f.footprint();
        MessageDigest hash;try{hash=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        Map<net.minecraft.world.level.block.state.BlockState,byte[]> encoded=new HashMap<>();int blocks=0;
        hash.update((f.id()+"|"+b+"|"+f.minimumY()+"|"+f.maximumY()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
        for(int y=f.minimumY();y<=f.maximumY();y++)for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
            pos.set(x,y,z);var state=level.getBlockState(pos);if(!state.isAir())palette.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),1,Integer::sum);
            hash.update(encoded.computeIfAbsent(state,value->(value.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8)));blocks++;
        }
        check(palette.size()>=4,"Generated facility lacks its physical palette");
        if(kind==FacilityKind.PENTHOUSE)check(palette.containsKey("minecraft:light_blue_bed")&&palette.containsKey("minecraft:barrel")&&palette.containsKey("minecraft:furnace"),"Residence is not furnished with working native blocks");
        if(kind==FacilityKind.TRAINING_CENTER)check(palette.containsKey("minecraft:reinforced_deepslate")&&palette.containsKey("minecraft:lodestone"),"Training facility lacks containment or installed equipment");
        String digest=HexFormat.of().formatHex(hash.digest());var previous=facilityScans.get(f.id());
        if(previous instanceof Map<?,?> scan)check(digest.equals(scan.get("sha256")),"Saved facility blocks changed on actual reopen: "+f.id());
        facilityScans.put(f.id(),Map.of("kind",kind.name(),"entrance",List.of(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),"bounds",List.of(b.minX(),f.minimumY(),b.minZ(),b.maxX(),f.maximumY(),b.maxZ()),"block_count",blocks,"sha256",digest,"chunks",b.chunks(),"palette",palette,"complete",true,"entrance_clear",true));facilityEvidence=Map.copyOf(facilityScans);return true;
    }
    private void observe(ServerPlayer p,FacilityKind kind){
        observed=selected.get(kind);var b=observed.footprint();double cx=(b.minX()+b.maxX())/2.0,cz=(b.minZ()+b.maxZ())/2.0;
        viewpoint=new Vec3(cx,observed.groundY()+Math.max(24,observed.kind().floors()*5+12),b.minZ()-26);
        p.setGameMode(GameType.SPECTATOR);p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,0,28);
    }
    private void openTerminal(FacilityKind kind){
        action("select the physical "+kind+" counter",()->observed=selected.get(kind));
        roadJourneys.openTerminal(()->selected.get(kind),kind.name());
    }
    private boolean viewReady(){return joined()&&viewpoint!=null&&mc.player.position().distanceToSqr(viewpoint)<4&&mc.level.hasChunkAt(observed.entrance());}
    private boolean section(CityTerminalNetwork.Section wanted){return mc.screen instanceof CityTerminalScreen s&&s.snapshot().section()==wanted;}
    private String terminalMessage(){return mc.screen instanceof CityTerminalScreen s?s.snapshot().message():"";}
    private void clickAction(String verb){
        var s=(CityTerminalScreen)mc.screen;var action=s.snapshot().rows().stream().flatMap(r->r.actions().stream()).filter(a->a.verb().equals(verb)).findFirst().orElseThrow(()->new IllegalStateException("Missing actual terminal action "+verb));click(action.label());
    }
    private CountryScreen country(){return (CountryScreen)mc.screen;}
    private AbstractSelectionList<?> countryList(){return country().children().stream().filter(AbstractSelectionList.class::isInstance).map(AbstractSelectionList.class::cast).findFirst().orElseThrow();}
    private EditBox field(String label){return widgets(country().children()).stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).filter(w->w.active&&w.getMessage().getString().equals(label)).findFirst().orElseThrow();}
    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children){List<AbstractWidget> all=new ArrayList<>();for(var child:children){if(child instanceof AbstractWidget w)all.add(w);if(child instanceof ContainerEventHandler c)all.addAll(widgets(c.children()));}return all;}
    private void click(String label){
        var screen=mc.screen;check(screen!=null,"No native screen for "+label);var widget=widgets(screen.children()).stream().filter(w->w.active&&w.visible&&w.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new IllegalStateException("Missing active visible widget "+label));
        check(widget.getX()>=0&&widget.getY()>=0&&widget.getRight()<=screen.width&&widget.getBottom()<=screen.height,"Widget is outside screen: "+label);
        double x=widget.getX()+widget.getWidth()/2.0,y=widget.getY()+widget.getHeight()/2.0;check(screen.mouseClicked(x,y,0),"Native click was rejected: "+label);screen.mouseReleased(x,y,0);
    }
    private boolean joined(){return mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null;}
    private void action(String name,Runnable start){steps.add(new Step(name,start,()->true));}
    private void waitFor(String name,BooleanSupplier done){steps.add(new Step(name,()->{},done));}
    private void waitTicks(String name,int amount){int[] end={0};steps.add(new Step(name,()->end[0]=tick+amount,()->tick>=end[0]));}
    private void serverAction(String name,Consumer<ServerPlayer> action){serverAwait(name,p->{action.accept(p);return true;});}
    private void serverAwait(String name,Function<ServerPlayer,Boolean> condition){
        class Poll implements BooleanSupplier{CompletableFuture<Boolean> pending;
            public boolean getAsBoolean(){if(pending==null){var server=mc.getSingleplayerServer();check(server!=null,"Integrated server absent: "+name);pending=server.submit(()->{var player=server.getPlayerList().getPlayer(playerId);check(player!=null,"Actual customer absent");return condition.apply(player);});return false;}
                if(!pending.isDone())return false;boolean done=pending.join();pending=null;return done;}}
        steps.add(new Step(name,()->{},new Poll()));
    }
    private void capture(String name,boolean gui){capture(name,gui,gui?()->mc.screen!=null:this::viewReady,true);}
    private void capture(String name,boolean gui,BooleanSupplier ready){capture(name,gui,ready,false);}
    private void capture(String name,boolean gui,BooleanSupplier ready,boolean facility){
        action("request "+name+" screenshot",()->{captureName=name;captureGui=gui;captureReady=ready;captureFacility=facility;captureAfter=(gui?frames:worldFrames)+(gui?3:20);mc.options.hideGui=!gui;});
        waitFor(name+" screenshot captured",()->screenshots.containsKey(name));
    }
    private void receipt(String name,Map<String,Object> values){
        check(journeyEvidence.putIfAbsent(name,Map.copyOf(values))==null,"Duplicate journey evidence receipt: "+name);
    }
    private boolean appliedCreationReady(){
        return mc.level==null&&worldFrames==0&&mc.screen instanceof CountryScreen s&&s.isCreationDraft()
                &&s.physicalCitiesDraft()&&s.resultStatus().equals("draft_applied")&&s.configDraft().equals(COUNTRIES);
    }
    private void rendered(RenderLevelStageEvent e){if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)worldFrames++;}
    private void frame(RenderFrameEvent.Post e){
        frames++;if(finished||!watchdog.active()||captureName==null||(captureGui?frames:worldFrames)<captureAfter)return;
        if(captureReady==null||!captureReady.getAsBoolean()||captureGui&&mc.screen==null)return;
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            Set<Integer> colors=new HashSet<>();for(int y=0;y<image.getHeight();y+=11)for(int x=0;x<image.getWidth();x+=11)colors.add(image.getPixelRGBA(x,y));
            Files.createDirectories(output);String name=captureName;Path file=output.resolve(name+".png");
            // Keep the original failing framebuffer; rejection must not discard its evidence.
            image.writeToFile(file);
            Map<String,Object> record=new LinkedHashMap<>();record.put("filename",file.getFileName().toString());record.put("width",image.getWidth());record.put("height",image.getHeight());record.put("sampled_colors",colors.size());record.put("world_frame",worldFrames);record.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            record.put("view",captureGui?mc.screen.getClass().getSimpleName():captureFacility?"unmodified generated facility":"native gameplay");if(captureFacility&&observed!=null)record.put("facility",observed.id());if(mc.screen instanceof CityTerminalScreen s){record.put("section",s.snapshot().section().name());record.put("message",s.snapshot().message());record.put("gold",s.snapshot().gold());}
            if(name.equals("creation")&&mc.screen instanceof CountryScreen s){
                record.put("screen","huntersgates_countries");record.put("page","CREATION");
                record.put("creation",s.isCreationDraft());record.put("physical_cities",s.physicalCitiesDraft());record.put("result_status",s.resultStatus());
                record.put("dashboard_contrast",CityFramebufferDetail.hasDashboardDetail(image));
            }
            captureDiagnostic=Map.copyOf(record);
            LOG.info("Modern framebuffer {}: {}x{}, sampled colors={}",name,image.getWidth(),image.getHeight(),colors.size());
            boolean creation=name.equals("creation");
            check(!creation||captureGui&&appliedCreationReady(),"Creation capture is not the actual applied native country draft");
            // The actual opaque creation dashboard uses a deliberately small palette.
            // Generated scenes, terminals and native journeys keep their rich-scene guard.
            check(image.getWidth()>=960&&image.getHeight()>=540
                            &&(creation?CityFramebufferDetail.hasDashboardDetail(image):colors.size()>32),
                    "Framebuffer lacks the expected real rendered detail: "+name+", "+image.getWidth()+"x"+image.getHeight()+", sampled colors="+colors.size());
            screenshots.put(name,Map.copyOf(record));captureName=null;captureDiagnostic=Map.of();
        }catch(Throwable error){fail(error);}
    }
    private void tick(ClientTickEvent.Post e){
        if(finished||!watchdog.active()||activeTick)return;activeTick=true;
        try{
            tick++;
            if(generationFailure!=null)throw new IllegalStateException("Modern generation-order load failed",generationFailure);
            if(System.nanoTime()-memorySampleAt>=15_000_000_000L){sampleMemory();report("running",null);}
            if(mc.screen!=null&&mc.screen.getClass().getName().equals("org.mtr.screen.BetaWarningScreen")){
                // The exact pinned client requires twenty seconds of visible warning
                // before its ordinary Escape handler accepts acknowledgement.
                if(betaWarningSeen==0){betaWarningSeen=System.nanoTime();LOG.info("Modern verification: displaying native MTR beta warning");}
                if(System.nanoTime()-betaWarningSeen>=21_000_000_000L){var warning=mc.screen;warning.keyPressed(256,0,0);if(mc.screen!=warning)passed.add("acknowledged the visible native MTR beta warning through Escape");}
                return;
            }
            if(creating&&mc.screen instanceof ConfirmScreen s&&(s.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||s.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))){click(Component.translatable("gui.yes").getString());return;}
            if(dismissTutorial())return;
            if(reloading&&mc.screen instanceof BackupConfirmScreen s){s.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton"))).findFirst().orElseThrow().onPress();return;}
            if(step==null&&!armNextStep())return;
            if(stepNeedsStart){if(mc.screen!=null&&frames==lastGuiFrame)return;stepNeedsStart=false;step.start.run();}
            if(step.done.getAsBoolean()){
                if(!watchdog.completeStep(stepToken))return;passed.add(step.name);step=null;if(mc.screen!=null)lastGuiFrame=frames;
                // Arm the next deadline before yielding to rendering or world
                // startup. A stalled frame between steps must not escape the
                // per-step limit and run until the much longer suite deadline.
                armNextStep();
            }
        }catch(Throwable error){fail(error);}finally{activeTick=false;}
    }
    private boolean armNextStep(){
        step=steps.poll();
        if(step==null){if(!watchdog.finish())return false;finished=true;report("passed",null);LOG.info("HUNTERS_GATES_MODERN_SMOKE_PASSED: {} checks, {} screenshots",passed.size(),screenshots.size());mc.stop();return false;}
        LOG.info("Modern verification: {}",step.name);stepToken=step.nativeClock?watchdog.beginNativeStep(step.name,System.nanoTime()):watchdog.beginStep(step.name,System.nanoTime());if(stepToken<0)return false;
        stepNeedsStart=true;report("running",null);return true;
    }
    private boolean dismissTutorial(){
        String name=mc.screen==null?"":mc.screen.getClass().getName();boolean society=name.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen"),system=name.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");if(!society&&!system)return false;
        var s=mc.screen;int w=Math.min(society?560:590,s.width-36),h=Math.min(society?300:318,s.height-36),left=(s.width-w)/2,top=(s.height-h)/2,bw=(w-60)/3;
        check(s.mouseClicked(left+14+bw+8+bw/2.0,top+h-29,0)&&mc.screen!=s,"Native tutorial Later handler failed");return true;
    }
    private void fail(Throwable error){observerProtection.abandon();if(finished||!watchdog.finish())return;finished=true;LOG.error("HUNTERS_GATES_MODERN_SMOKE_FAILED at {}",step==null?"startup":step.name,error);report("failed",error.toString());mc.stop();}
    private void sampleMemory(){
        memorySampleAt=System.nanoTime();var heap=java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long collections=0,collectionMillis=0;
        for(var gc:java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()){
            collections+=Math.max(0,gc.getCollectionCount());collectionMillis+=Math.max(0,gc.getCollectionTime());
        }
        if(memorySamples.size()==180)memorySamples.removeFirst();
        memorySamples.add(Map.of("elapsed_seconds",(memorySampleAt-started)/1_000_000_000L,
                "heap_used_bytes",heap.getUsed(),"heap_committed_bytes",heap.getCommitted(),"heap_max_bytes",heap.getMax(),
                "gc_collections",collections,"gc_millis",collectionMillis,"step",step==null?"startup":step.name));
    }
    private void report(String status,String error){try{
        Map<String,Object> evidence=new LinkedHashMap<>();evidence.put("schema",1);evidence.put("status",status);evidence.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));evidence.put("recorded_at",Instant.now().toString());evidence.put("current_step",step==null?"startup":step.name);evidence.put("error",error);
        evidence.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());
        if(mc.screen instanceof CityTerminalScreen terminal)evidence.put("terminal_snapshot",terminal.snapshot());
        if(!ticketTransactions.isEmpty())evidence.put("ticket_transactions",Map.copyOf(ticketTransactions));
        evidence.put("fixture",FERRY_ONLY?"coastal_ferry":HISTORY_REPAIR_ONLY?"generated_history_repair":HISTORY_MEMORIAL_ONLY?"generated_history_memorial":orderProbe==null?"modern_complete":"modern_generation_order");
        evidence.put("memory",List.copyOf(memorySamples));
        if(!captureDiagnostic.isEmpty())evidence.put("capture_diagnostic",captureDiagnostic);
        evidence.put("runtime_cost",ModernRuntimeCostProbe.snapshot());
        if(!nativeWaitEvidence.isEmpty())evidence.put("native_waits",Map.copyOf(nativeWaitEvidence));
        if(!nativeJourneyObservations.isEmpty())evidence.put("native_journey_observations",Map.copyOf(nativeJourneyObservations));
        if(!observerProtection.snapshot().isEmpty())evidence.put("observer_protection",observerProtection.snapshot());
        evidence.put("scope",HISTORY_MEMORIAL_ONLY?"Generated park and population, controlled native fire, autonomous emergency arrival and closure, automatic memorial and same-world reopen. No artificial incident, trip, closure or plaque insertion.":HISTORY_REPAIR_ONLY?"Generated workshop, controlled native explosion, autonomous normal scheduler, causal archive and actual save/reopen. No job insertion, direct repair helper or native clock override.":orderProbe==null?"Actual native world creation, automatically generated assets, native terminal interactions and same-world save/rejoin. Customer funding, observer relocation and exploration requests are disposable fixture actions.":"One independent fresh modern world with a frozen cold manifest, explicit ordered FULL requests, retained full-height block-ID scans and normal save/shutdown. Cross-world equality is checked independently.");
        if(orderProbe!=null)evidence.put("generation_order",orderEvidence);
        evidence.put("world",worldEvidence);evidence.put("facilities",facilityEvidence);evidence.put("services",serviceEvidence);evidence.put("reload",reloadEvidence);evidence.put("journeys",Map.copyOf(journeyEvidence));evidence.put("explicit_chunk_requests",chunkRequests);evidence.put("checks",List.copyOf(passed));evidence.put("screenshots",Map.copyOf(screenshots));
        Files.createDirectories(output);watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(evidence));
    }catch(Exception failure){LOG.error("Could not publish modern acceptance evidence",failure);}}
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private record Step(String name,Runnable start,BooleanSupplier done,boolean nativeClock){
        Step(String name,Runnable start,BooleanSupplier done){this(name,start,done,false);}
    }
}
