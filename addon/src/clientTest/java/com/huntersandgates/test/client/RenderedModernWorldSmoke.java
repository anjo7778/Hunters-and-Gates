package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.city.ui.CityTerminalAccess;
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
    private static final boolean TAXI_DIAGNOSTIC=Boolean.getBoolean("huntersgates.modernTaxiDiagnostic");
    private static final CountryConfig COUNTRIES=new CountryConfig(Integer.getInteger("huntersgates.modernCountries",2),
            Integer.getInteger("huntersgates.modernCountrySize",1024),Integer.getInteger("huntersgates.modernRegionals",1));
    private static final long TOTAL_LIMIT=TAXI_DIAGNOSTIC?1_800_000_000_000L:FERRY_ONLY||!System.getProperty("huntersgates.modernOrder","").isEmpty()?2_700_000_000_000L:4_500_000_000_000L,STEP_LIMIT=240_000_000_000L;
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
    private final Map<String,Long> lampSettlingSince=new HashMap<>();
    private volatile Map<String,Object> lampObservation=Map.of();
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
    private RenderedModernRoadJourneys roadJourneys;
    private RenderedModernTransitJourneys transitJourneys;
    private RenderedPrivateAircraftJourneys privateAircraftJourneys;
    private RenderedMunicipalCommissioning municipalCommissioning;

    public RenderedModernWorldSmoke(){
        if(!Boolean.getBoolean("huntersgates.modernSmoke"))throw new IllegalStateException("Select the isolated modern client profile");
        ModernRuntimeCostProbe.arm();
        watchdog=new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.MODERN,output,started,TOTAL_LIMIT,STEP_LIMIT);
        ModernRuntimeCostProbe.observeTicks(watchdog);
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
    @net.neoforged.bus.api.SubscribeEvent
    public void orderChunkUnloaded(net.neoforged.neoforge.event.level.ChunkEvent.Unload event){
        if(orderProbe!=null&&event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)orderProbe.observeUnload(level,event.getChunk().getPos());
    }
    @net.neoforged.bus.api.SubscribeEvent
    public void orderLevelTicked(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event){
        if(orderProbe!=null&&event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)orderProbe.observeNativePostTick(level);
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
                watchdog.flightContext(name,safe);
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
        transitJourneys=new RenderedModernTransitJourneys(journeyHarness,roadJourneys,!FERRY_ONLY&&orderProbe==null);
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
            // Native municipal mining honors this ordinary world permission.
            // Declare it in the fresh creation draft, before any source exists;
            // commissioning never toggles a rule to bypass a denied extraction.
            s.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(orderProbe==null&&!FERRY_ONLY,null);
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

        if(TAXI_DIAGNOSTIC)check(orderProbe==null&&!FERRY_ONLY,"Taxi diagnostic cannot combine fixture modes");
        if(orderProbe!=null){planOrder();return;}
        if(FERRY_ONLY){planFerry();return;}

        municipalCommissioning=new RenderedMunicipalCommissioning(watchdog::active,this::exploreChunk,observerProtection);
        serverAction("resolve original generated municipal source, supplier and residents",p->{
            var facilities=municipalCommissioning.resolve(p,infrastructure,selected.get(FacilityKind.SUPERMARKET),selected.get(FacilityKind.HOSPITAL));
            exploration.clear();var chunks=new LinkedHashSet<ChunkPos>();
            for(var facility:facilities){var box=facility.footprint();
                for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
                    for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new ChunkPos(x,z));}
            exploration.addAll(chunks);
        });
        serverAwait("explore original municipal reservations through ordinary FULL requests",this::explore);
        // This exact disposable observer has no combat role in commissioning.
        // Reuse the existing transport-only Mob filter; all NPCs, vehicle/fall/
        // world damage and actual customer service actions remain unprotected.
        serverAction("isolate the passive municipal observer from mob attacks",p->observerProtection.begin(p,ModernObserverProtection.Phase.MUNICIPAL_INITIAL));
        serverAwait("observe original municipal employment",municipalCommissioning::workforceReady);
        serverAction("retain one complete cold observation of the original native municipal owners",p->{
            // Normal FULL requests for these two original reservations run in
            // the same server action as the immutable cold snapshot. A prior
            // completed reservation is not proof its inventory stayed loaded.
            var chunks=new LinkedHashSet<ChunkPos>();for(var facility:municipalCommissioning.nativeOwners()){
                var box=facility.footprint();for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
                    for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new ChunkPos(x,z));}
            for(var chunk:chunks)exploreChunk(p,chunk);
            check(municipalCommissioning.prepared(p),"Original municipal owners were not ready for a cold observation");
        });
        serverAction("observe original engineers beginning generated municipal work",p->municipalCommissioning.begin(p,"initial generated startup"));
        capture("municipal_initial",false,()->joined()&&mc.level.hasChunkAt(mc.player.blockPosition())
                &&mc.levelRenderer.isSectionCompiled(mc.player.blockPosition())&&mc.levelRenderer.countRenderedSections()>0);
        // Each fixed milestone requires original physical work under the same
        // per-step watchdog. Concurrent consumers need not leave all tanks full,
        // and no observed progress renews an existing step's deadline.
        for(String milestone:List.of("finite_extraction","refill_carry","filled_cistern","plant_custody","native_burn")){
            // Native maintenance records demand in the current Society cycle;
            // its original reconstruction owner admits it only in a later one.
            // Observe that schedule separately, preserving every physical
            // milestone's fixed wall deadline and the suite's total deadline.
            if(milestone.equals("refill_carry"))awaitOriginalRefillSchedule();
            serverAwait("observe original municipal "+milestone,p->municipalCommissioning.milestone(p,milestone));
        }
        serverAwait("observe native generation and live allocations for the original paid services",p->municipalCommissioning.supplied(p,"initial generated startup"));
        serverAction("remove passive commissioning isolation before physical customer actions",observerProtection::end);

        for(FacilityKind kind:List.of(FacilityKind.RAIL_STATION,FacilityKind.BUS_TERMINAL,FacilityKind.AIRPORT,
                FacilityKind.PENTHOUSE,FacilityKind.TRAINING_CENTER,FacilityKind.HOSPITAL,FacilityKind.SUPERMARKET,FacilityKind.PARKING)){
            serverAction("select naturally planned "+kind,player->select(player,kind));
            serverAwait("explore reserved chunks for "+kind,this::explore);
            if(kind!=FacilityKind.PENTHOUSE)serverAwait("verify actual completed "+kind,player->verifyFacility(player,kind));
            serverAction("position observer for "+kind,player->observe(player,kind));
            waitFor(kind+" client scene synchronized",this::viewReady);waitTicks(kind+" rendered scene settles",40);
            if(kind==FacilityKind.PENTHOUSE)serverAwait("verify authored residential lamps at the actual showcase view",player->verifyFacility(player,kind));
            capture(kind.name().toLowerCase(Locale.ROOT),false);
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

        serverAction("isolate only passive municipal observation before grocery",p->observerProtection.begin(p,ModernObserverProtection.Phase.MUNICIPAL_BEFORE_GROCERY));
        serverAction("return the observer to current original municipal work before retail",p->municipalCommissioning.begin(p,"before grocery"));
        serverAwait("observe current native municipal supply before the grocery purchase",p->municipalCommissioning.supplied(p,"before grocery"));
        serverAction("remove observer isolation before the real grocery counter",observerProtection::end);
        openTerminal(FacilityKind.SUPERMARKET);
        action("open actual shop services",()->click("Services"));waitFor("shop offers received",()->section(CityTerminalNetwork.Section.SERVICES));
        // Retain the real native menu while its disposable observer temporarily
        // leaves access range. Only ordinary Refresh buttons send requests.
        class CounterRecovery {
            CityTerminalScreen screen;
            volatile Vec3 standing,remote;
            volatile float yaw,pitch;
            volatile long wallet;
            volatile int bread,restoredRows;
            volatile Map<?,?> stock;
            volatile String rejection;
        }
        var counterRecovery=new CounterRecovery();
        action("retain the actual shop screen before access changes",()->counterRecovery.screen=(CityTerminalScreen)mc.screen);
        serverAction("record customer state and move the disposable observer beyond counter access",p->{
            var shop=selected.get(FacilityKind.SUPERMARKET);
            check(!p.isPassenger()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&CityTerminalAccess.permitted(p,shop.id()),
                    "Counter recovery must start at the original admitted survival customer");
            counterRecovery.standing=p.position();counterRecovery.remote=p.position().add(0,48,0);
            counterRecovery.yaw=p.getYRot();counterRecovery.pitch=p.getXRot();
            counterRecovery.wallet=PlayerGuildFunds.balance(p);counterRecovery.bread=p.getInventory().countItem(Items.BREAD);
            counterRecovery.stock=CityLifeService.state(p.server).business(shop.id()).stock();
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(p.serverLevel(),counterRecovery.remote.x,counterRecovery.remote.y,counterRecovery.remote.z,counterRecovery.yaw,counterRecovery.pitch);
            check(!CityTerminalAccess.permitted(p,shop.id()),"The disposable observer must actually lose counter admission");
        });
        waitFor("retained shop screen follows the native observer relocation",()->mc.player!=null&&mc.screen==counterRecovery.screen
                &&mc.player.isSpectator()&&mc.player.position().distanceToSqr(counterRecovery.remote)<.25);
        action("refresh the real shop menu after losing counter access",()->click("Refresh"));
        waitFor("native refresh receives the matching generic unavailable page",()->{
            if(mc.screen!=counterRecovery.screen)return false;
            var page=counterRecovery.screen.snapshot();
            return page.facility().equals(selected.get(FacilityKind.SUPERMARKET).id())&&page.section()==CityTerminalNetwork.Section.SERVICES
                    &&page.rows().isEmpty()&&page.total()==0&&page.address().isBlank()&&page.gold()==0
                    &&page.message().startsWith("This counter is no longer available");
        });
        action("retain the actual counter rejection message",()->counterRecovery.rejection=counterRecovery.screen.snapshot().message());
        capture("shop_access_unavailable",true);
        serverAction("verify rejected refresh preserved the customer and return to the original counter",p->{
            check(PlayerGuildFunds.balance(p)==counterRecovery.wallet&&p.getInventory().countItem(Items.BREAD)==counterRecovery.bread,
                    "The unavailable menu must not debit the customer or deliver groceries");
            var at=counterRecovery.standing;
            p.setGameMode(GameType.SURVIVAL);p.teleportTo(p.serverLevel(),at.x,at.y,at.z,counterRecovery.yaw,counterRecovery.pitch);
            check(CityTerminalAccess.permitted(p,selected.get(FacilityKind.SUPERMARKET).id()),
                    "Returning to the original physical counter must restore ordinary admission");
        });
        waitFor("retained shop screen follows the native return to the counter",()->mc.player!=null&&mc.screen==counterRecovery.screen
                &&!mc.player.isSpectator()&&mc.player.position().distanceToSqr(counterRecovery.standing)<.25);
        action("refresh the real shop menu after returning to the counter",()->click("Refresh"));
        waitFor("native refresh restores the original shop service page",()->{
            if(mc.screen!=counterRecovery.screen)return false;
            var page=counterRecovery.screen.snapshot();
            return page.facility().equals(selected.get(FacilityKind.SUPERMARKET).id())&&page.section()==CityTerminalNetwork.Section.SERVICES
                    &&!page.address().isBlank()&&!page.rows().isEmpty()&&page.message().isBlank()&&page.gold()==counterRecovery.wallet;
        });
        action("retain the actual refreshed service row count",()->counterRecovery.restoredRows=counterRecovery.screen.snapshot().rows().size());
        serverAction("verify native counter recovery did not replay a customer transaction",p->{
            var shop=selected.get(FacilityKind.SUPERMARKET);
            check(PlayerGuildFunds.balance(p)==counterRecovery.wallet&&p.getInventory().countItem(Items.BREAD)==counterRecovery.bread,
                    "An explicit native refresh must preserve this customer's wallet and grocery inventory");
            Map<String,Object> recovery=new LinkedHashMap<>();
            recovery.put("facility",shop.id());recovery.put("interaction","native Refresh buttons and registered packet handlers");
            recovery.put("rejection_message",counterRecovery.rejection);recovery.put("rejected_rows",0);recovery.put("restored_rows",counterRecovery.restoredRows);
            recovery.put("gold_before",counterRecovery.wallet);recovery.put("gold_after",PlayerGuildFunds.balance(p));
            recovery.put("bread_before",counterRecovery.bread);recovery.put("bread_after",p.getInventory().countItem(Items.BREAD));
            recovery.put("stock_before",counterRecovery.stock);recovery.put("stock_after",CityLifeService.state(p.server).business(shop.id()).stock());
            recovery.put("stock_scope","Observed diagnostics; autonomous shop activity continues on native clocks.");
            recovery.put("relocation_scope","Disposable observer above the same counter, then back to its original survival standing pose.");
            Map<String,Object> updated=new LinkedHashMap<>(serviceEvidence);updated.put("terminal_recovery",Map.copyOf(recovery));serviceEvidence=Map.copyOf(updated);
        });
        serverAction("record original customer inventory and wallet",p->{walletBefore=PlayerGuildFunds.balance(p);breadBefore=p.getInventory().countItem(Items.BREAD);municipalCommissioning.beforeService(p,"grocery");});
        action("buy one actual grocery item",()->clickAction("shop_buy"));
        waitFor("goods purchase reply received",()->!terminalMessage().isBlank());
        serverAction("verify real goods and debit",p->{check(PlayerGuildFunds.balance(p)<walletBefore,"Shop did not debit native gold");check(p.getInventory().countItem(Items.BREAD)>breadBefore,"Shop did not deliver its advertised bread");municipalCommissioning.afterService(p,"grocery");});
        capture("shop_purchase",true);action("close shop terminal",()->click("Close"));

        serverAction("isolate only passive municipal observation before medical",p->observerProtection.begin(p,ModernObserverProtection.Phase.MUNICIPAL_BEFORE_MEDICAL));
        serverAction("observe original municipal work before patient treatment",p->municipalCommissioning.begin(p,"before medical"));
        serverAwait("observe current native municipal supply before medical treatment",p->municipalCommissioning.supplied(p,"before medical"));
        serverAction("remove observer isolation before the real medical counter",observerProtection::end);
        openTerminal(FacilityKind.HOSPITAL);
        serverAction("give disposable patient a bounded injury",p->p.setHealth(Math.max(1,p.getMaxHealth()-8)));
        action("open medical services",()->click("Services"));waitFor("medical services received",()->section(CityTerminalNetwork.Section.SERVICES));
        serverAction("record native treatment balance",p->{walletBefore=PlayerGuildFunds.balance(p);municipalCommissioning.beforeService(p,"medical");});
        action("request actual funded recovery",()->clickAction("medical_care"));
        waitFor("medical reply received",()->!terminalMessage().isBlank());
        serverAction("verify physical healing and payment",p->{check(p.getHealth()==p.getMaxHealth()&&PlayerGuildFunds.balance(p)==walletBefore-40,"Medical care did not apply its exact funded treatment");municipalCommissioning.afterService(p,"medical");});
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
        if(TAXI_DIAGNOSTIC){planTaxiDiagnostic();return;}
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
        // Complete the same independent aircraft work between whole passenger
        // journeys while the native fleets continue their original schedules.
        // No active ticket, boarding window or piloted flight is interrupted.
        transitJourneys.appendOutboundTrain();
        privateAircraftJourneys.appendHangarJourneyAndGallery();
        transitJourneys.appendReturnTrain();
        privateAircraftJourneys.appendHelicopterJourneyAndGallery();
        transitJourneys.appendMetroAndFlight();
        privateAircraftJourneys.appendPlaneJourneyAndGallery();
        privateAircraftJourneys.appendCheckpoint();
        transitJourneys.appendCharterJourney();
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
        serverAction("position observer at the saved property's actual view",p->observe(p,FacilityKind.PENTHOUSE));
        waitFor("saved property client scene synchronized",this::viewReady);waitTicks("saved property rendered scene settles",40);
        serverAwait("compare actual property blocks after reopen",p->verifyFacility(p,FacilityKind.PENTHOUSE));
        openTerminal(FacilityKind.PENTHOUSE);capture("reopened_property",true);action("close reopened terminal",()->click("Close"));
        action("finish with normal world shutdown",()->{if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("final native shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
    }

    /** Explicit partial diagnostic, never the complete travel acceptance gate. */
    private void planTaxiDiagnostic(){
        roadJourneys.appendTaxiDiagnostic();
        action("finish taxi diagnostic with normal world shutdown",()->{if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());});
        waitFor("diagnostic native shutdown completed",()->mc.getSingleplayerServer()==null&&mc.level==null);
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
        boolean[] released={false};
        serverAwait("finish actual modern construction order evidence",p->{
            if(!released[0]){orderEvidence=orderProbe.finish(p);released[0]=true;return false;}
            orderEvidence=orderProbe.afterNativeUnload(p);
            if(!orderProbe.readyForFinalSave())return false;
            p.server.saveEverything(false,true,true);return true;
        });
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
        exploreChunk(p,next);return exploration.isEmpty();
    }
    private void exploreChunk(ServerPlayer player,ChunkPos chunk){
        check(++chunkRequests<=2048,"Explicit exploration exceeded the fixed fixture budget");player.serverLevel().getChunk(chunk.x,chunk.z);
    }
    private boolean verifyFacility(ServerPlayer p,FacilityKind kind){
        var f=selected.get(kind);var level=p.serverLevel();if(!InfrastructureServer.isReady(level,f.id()))return false;
        check(level.getBlockState(f.terminal()).is(Blocks.LECTERN),"Generated exterior terminal missing at "+f.id()+" "+f.terminal());
        check(level.getBlockState(f.entrance()).getCollisionShape(level,f.entrance()).isEmpty()&&level.getBlockState(f.entrance().above()).getCollisionShape(level,f.entrance().above()).isEmpty(),"Actual entrance is obstructed");
        check(!level.getBlockState(f.entrance().below()).getCollisionShape(level,f.entrance().below()).isEmpty(),"Actual entrance has no foundation");
        var lamps=MunicipalPlantFixtures.residentialLamps(f);Map<String,Object> light=Map.of();
        if(!lamps.isEmpty()){light=observeResidentialLamps(p,f,lamps);if(light==null)return false;}
        Set<BlockPos> authoredLamps=new HashSet<>(lamps);
        Map<String,Integer> palette=new TreeMap<>();var pos=new BlockPos.MutableBlockPos();var b=f.footprint();
        MessageDigest hash,canonical;try{hash=MessageDigest.getInstance("SHA-256");canonical=MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        Map<net.minecraft.world.level.block.state.BlockState,byte[]> encoded=new HashMap<>();int blocks=0;
        byte[] header=(f.id()+"|"+b+"|"+f.minimumY()+"|"+f.maximumY()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);hash.update(header);canonical.update(header);
        for(int y=f.minimumY();y<=f.maximumY();y++)for(int z=b.minZ();z<=b.maxZ();z++)for(int x=b.minX();x<=b.maxX();x++){
            pos.set(x,y,z);var state=level.getBlockState(pos);if(!state.isAir())palette.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),1,Integer::sum);
            hash.update(encoded.computeIfAbsent(state,value->(value.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            // Only this exact versioned fixture cell may have a live LIT bit.
            // The raw hash remains intact; every other cell/property is exact.
            var compared=authoredLamps.contains(pos)&&state.is(Blocks.REDSTONE_LAMP)
                    ?state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT,false):state;
            canonical.update(encoded.computeIfAbsent(compared,value->(value.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8)));blocks++;
        }
        check(palette.size()>=4,"Generated facility lacks its physical palette");
        if(kind==FacilityKind.PENTHOUSE)check(palette.containsKey("minecraft:light_blue_bed")&&palette.containsKey("minecraft:barrel")&&palette.containsKey("minecraft:furnace"),"Residence is not furnished with working native blocks");
        if(kind==FacilityKind.TRAINING_CENTER)check(palette.containsKey("minecraft:reinforced_deepslate")&&palette.containsKey("minecraft:lodestone"),"Training facility lacks containment or installed equipment");
        String digest=HexFormat.of().formatHex(hash.digest()),structural=HexFormat.of().formatHex(canonical.digest());var previous=facilityScans.get(f.id());
        if(previous instanceof Map<?,?> scan)check((lamps.isEmpty()?digest:structural).equals(scan.get(lamps.isEmpty()?"sha256":"canonical_sha256")),"Saved facility blocks changed on actual reopen: "+f.id());
        var scan=new LinkedHashMap<String,Object>(Map.of("kind",kind.name(),"entrance",List.of(f.entrance().getX(),f.entrance().getY(),f.entrance().getZ()),"bounds",List.of(b.minX(),f.minimumY(),b.minZ(),b.maxX(),f.maximumY(),b.maxZ()),"block_count",blocks,"sha256",digest,"chunks",b.chunks(),"palette",palette,"complete",true,"entrance_clear",true));
        if(!lamps.isEmpty()){
            var history=new ArrayList<Object>();if(previous instanceof Map<?,?> old)history.addAll((List<?>)old.get("lamp_state_history"));
            check(history.size()<2,"Original residential observation bound exceeded");
            history.add(Map.of("stage",savedGameTime>0?"reopened":"showcase","raw_sha256",digest,"canonical_sha256",structural,"lamps",light));
            scan.put("canonical_sha256",structural);scan.put("normalization","exact_authored_v5_residential_lit_only");scan.put("lamp_state_history",List.copyOf(history));
        }
        facilityScans.put(f.id(),Map.copyOf(scan));facilityEvidence=Map.copyOf(facilityScans);return true;
    }
    private Map<String,Object> observeResidentialLamps(ServerPlayer player,InfrastructurePlan.Facility facility,List<BlockPos> lamps){
        var level=player.serverLevel();String key=facility.id()+":"+(savedGameTime>0?"reopened":"showcase");long now=level.getGameTime();
        long since=lampSettlingSince.computeIfAbsent(key,ignored->now);if(now-since<40)return null;
        var power=com.huntersandgates.citylife.MunicipalPowerService.reading(player.server,facility.id());var values=new ArrayList<Map<String,Object>>();boolean matches=true;
        for(var pos:lamps){
            if(!level.hasChunkAt(pos))return null;for(var direction:Direction.values())if(!level.hasChunkAt(pos.relative(direction)))return null;
            var state=level.getBlockState(pos);check(state.is(Blocks.REDSTONE_LAMP),"An authored operating residential lamp was replaced at "+pos);
            boolean signal=level.hasNeighborSignal(pos),lit=state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
            matches&=lit==(power.available()||signal);values.add(Map.of("position",List.of(pos.getX(),pos.getY(),pos.getZ()),"block","minecraft:redstone_lamp","lit",lit,"native_signal",signal));
        }
        lampObservation=Map.of("facility",facility.id(),"policy",facility.templateId(),"game_tick",now,"settling_since",since,"power",power.status().name(),"power_available",power.available(),"matches_live_supply",matches,"cells",List.copyOf(values),
                "observer",Map.of("uuid",player.getUUID().toString(),"spectator",player.isSpectator(),"position",List.of(player.getX(),player.getY(),player.getZ())));
        return matches?lampObservation:null;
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
    private void awaitOriginalRefillSchedule(){
        String name="observe original pending refill eligibility on native Society schedule";
        class Poll implements BooleanSupplier{
            CompletableFuture<RenderedMunicipalCommissioning.RefillSchedule> pending;
            public boolean getAsBoolean(){
                if(pending==null){var server=mc.getSingleplayerServer();check(server!=null,"Integrated server absent: "+name);
                    pending=server.submit(()->{var player=server.getPlayerList().getPlayer(playerId);check(player!=null,"Actual customer absent");
                        return municipalCommissioning.refillSchedule(player);});return false;}
                if(!pending.isDone())return false;
                var reading=pending.join();pending=null;
                check(step!=null&&step.nativeClock&&step.name.equals(name),"Stale original refill schedule observation");
                return watchdog.nativeProgress(stepToken,Math.multiplyExact(reading.entryTick(),50),Math.multiplyExact(reading.deadlineTick(),50),
                        Math.multiplyExact(reading.gameTick(),50),reading.observedAtNanos())&&reading.eligible();
            }
        }
        steps.add(new Step(name,()->{},new Poll(),true));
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
        if(!finished&&watchdog.active()&&transitJourneys!=null){
            try{transitJourneys.tickBoardingAfterRender();}catch(Throwable error){fail(error);}
        }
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
            if(transitJourneys!=null)transitJourneys.tickUnpaidReentry();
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
        if(step==null){if(!watchdog.finish())return false;finished=true;report(TAXI_DIAGNOSTIC?"diagnostic_passed":"passed",null);LOG.info(TAXI_DIAGNOSTIC?"HG_TAXI_DIAGNOSTIC_COMPLETE: {} checks, {} screenshots":"HUNTERS_GATES_MODERN_SMOKE_PASSED: {} checks, {} screenshots",passed.size(),screenshots.size());mc.stop();return false;}
        LOG.info("Modern verification: {}",step.name);stepToken=step.nativeClock?watchdog.beginNativeStep(step.name,System.nanoTime()):watchdog.beginStep(step.name,System.nanoTime());if(stepToken<0)return false;
        stepNeedsStart=true;report("running",null);return true;
    }
    private boolean dismissTutorial(){
        String name=mc.screen==null?"":mc.screen.getClass().getName();boolean society=name.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen"),system=name.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");if(!society&&!system)return false;
        var s=mc.screen;int w=Math.min(society?560:590,s.width-36),h=Math.min(society?300:318,s.height-36),left=(s.width-w)/2,top=(s.height-h)/2,bw=(w-60)/3;
        check(s.mouseClicked(left+14+bw+8+bw/2.0,top+h-29,0)&&mc.screen!=s,"Native tutorial Later handler failed");return true;
    }
    private void fail(Throwable error){observerProtection.abandon();if(transitJourneys!=null)transitJourneys.abandonEndpointExploration();if(finished||!watchdog.finish())return;finished=true;LOG.error("HUNTERS_GATES_MODERN_SMOKE_FAILED at {}",step==null?"startup":step.name,error);report("failed",error.toString());mc.stop();}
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
        evidence.put("fixture",TAXI_DIAGNOSTIC?(Boolean.getBoolean("huntersgates.modernTaxiBusPreparation")?"modern_taxi_after_bus_diagnostic":"modern_taxi_diagnostic"):FERRY_ONLY?"coastal_ferry":orderProbe==null?"modern_complete":"modern_generation_order");
        evidence.put("fixture_total_limit_millis",TOTAL_LIMIT/1_000_000);evidence.put("memory",List.copyOf(memorySamples));
        evidence.put("flight_slowdown_observation",watchdog.flightSummary());
        if(!captureDiagnostic.isEmpty())evidence.put("capture_diagnostic",captureDiagnostic);
        evidence.put("runtime_cost",ModernRuntimeCostProbe.snapshot());
        if(!nativeWaitEvidence.isEmpty())evidence.put("native_waits",Map.copyOf(nativeWaitEvidence));
        if(!nativeJourneyObservations.isEmpty())evidence.put("native_journey_observations",Map.copyOf(nativeJourneyObservations));
        if(!observerProtection.snapshot().isEmpty())evidence.put("observer_protection",observerProtection.snapshot());
        // This has its own owner: property, rail and checkpoint service-map
        // replacements cannot erase original commissioning or failed startup.
        if(municipalCommissioning!=null)evidence.put("municipal_commissioning",municipalCommissioning.snapshot());
        if(!lampObservation.isEmpty())evidence.put("municipal_lamp_observation",lampObservation);
        evidence.put("scope",TAXI_DIAGNOSTIC?"DIAGNOSTIC ONLY: one actual native paid taxi journey; not complete transport, reload or Phase4 acceptance.":orderProbe==null?"Actual native world creation, automatically generated assets, native terminal interactions and same-world save/rejoin. Customer funding, observer relocation and exploration requests are disposable fixture actions.":"One independent fresh modern world with a frozen cold manifest, explicit ordered FULL requests, retained full-height block-ID scans and normal save/shutdown. Cross-world equality is checked independently.");
        if(orderProbe!=null)evidence.put("generation_order",orderEvidence);
        evidence.put("world",worldEvidence);evidence.put("facilities",facilityEvidence);evidence.put("services",serviceEvidence);evidence.put("reload",reloadEvidence);evidence.put("journeys",Map.copyOf(journeyEvidence));evidence.put("explicit_chunk_requests",chunkRequests);evidence.put("checks",List.copyOf(passed));evidence.put("screenshots",Map.copyOf(screenshots));
        Files.createDirectories(output);watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(evidence));
    }catch(Exception failure){LOG.error("Could not publish modern acceptance evidence",failure);}}
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    private record Step(String name,Runnable start,BooleanSupplier done,boolean nativeClock){
        Step(String name,Runnable start,BooleanSupplier done){this(name,start,done,false);}
    }
}
