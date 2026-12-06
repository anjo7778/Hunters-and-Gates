package com.huntersandgates.test.city;

import com.google.gson.GsonBuilder;
import com.mojang.serialization.JsonOps;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import net.minecraft.world.level.chunk.ChunkGenerator;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderBinding;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.huntersandgates.cityprovider.CityMarketFrontagePolicy;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Visible native generator audition. Never shipped; deliberately not full city acceptance. */
@Mod(value="huntersgates_city_preview", dist=Dist.CLIENT)
public final class CityProviderPreview {
    private final Minecraft mc=Minecraft.getInstance();
    private final Path output=mc.gameDirectory.toPath().resolve("provider-evidence");
    private final List<Map<String,Object>> checks=new java.util.concurrent.CopyOnWriteArrayList<>(), frames=new java.util.concurrent.CopyOnWriteArrayList<>();
    private final long started=System.nanoTime();
    private final boolean architecture=net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_architecture");
    private final boolean furnishings=Boolean.getBoolean("huntersgates.cityPreviewFurnishings");
    private final boolean originalResidence=architecture&&!furnishings;
    private static final java.util.Set<String> ORIGINAL_BUILDINGS=java.util.Set.of("hg_corner_apartments_01","hg_courtyard_apartments_01","hg_terraced_row_homes_01","hg_arcade_terrace_homes_01","hg_market_lane_homes_01");
    private final String requestedBuilding=System.getProperty("huntersgates.cityPreviewSchematic","");
    private final boolean tellus=Boolean.getBoolean("huntersgates.cityPreviewTerrain");
    private final boolean civilization=Boolean.getBoolean("huntersgates.cityPreviewCivilization");
    private final boolean marketFrontageWalk=Boolean.getBoolean("huntersgates.cityPreviewMarketFrontage");
    private final String diagnosticWorld=System.getProperty("huntersgates.cityPreviewExistingWorld","");
    private int creationStage,guiFrames,creationCaptureAfter;
    private boolean creationCaptured;
    private CreateWorldScreen creationScreen;
    private int ruralStage;
    private boolean ruralCaptured;
    private java.util.function.Predicate<LotInfo> ruralMetadataPredicate;
    private List<LotInfo> ruralPhysicalCandidates=List.of();
    private boolean ruralPositionReady;
    private final long seed=Long.getLong("huntersgates.cityPreviewSeed",9L);
    private int stage, worldFrames, captureAfter;
    private int marketCloseIndex;
    private boolean marketClosePreparing;
    private CompletableFuture<Map<String,Object>> marketWalkOperation;
    private volatile Map<String,Object> marketWalkProof,marketReopenFrontage;
    private long stepStart=started;
    private long betaWarningSeen,lastCaptureReport;
    private static final int READINESS_SAMPLE_LIMIT=128,FAILURE_THREAD_SCAN_LIMIT=256,FAILURE_THREAD_LIMIT=8,FAILURE_STACK_LIMIT=16;
    private final java.util.ArrayDeque<Map<String,Object>> readinessHistory=new java.util.ArrayDeque<>();
    private long readinessSamples;
    private Map<String,Object> readinessFailureThreads;
    private String phase="native title screen", capture;
    private String lastScreen="";
    private boolean finished,inputGuardChecked;
    private CompletableFuture<?> operation;
    private BlockPos city;
    private record CityView(BlockPos center,LotInfo road){}
    private record ResidenceView(LotInfo house,List<LotInfo> roads){}
    private List<LotInfo> residentialRoads=List.of();
    private volatile Vec3 viewTarget,viewLookTarget;
    private volatile float viewYaw,viewPitch;
    private volatile int viewVersion;
    private int flightAcknowledgedVersion;
    private List<LotInfo> lots=List.of();
    private String folder;
    private CityProviderBinding initialBinding;
    private com.huntersandgates.transport.roads.RoadConstructionPlan constructionRoads;
    private Object firstServer;
    private String initialLotId;
    private Map<String,Integer> furniture=Map.of();
    private java.util.Set<Long> residenceFootprint=java.util.Set.of();
    private int residenceFloorY;
    private volatile Throwable asynchronousFailure;
    private record FurniturePoint(BlockPos position,String block,Vec3 contact){}
    private volatile List<FurniturePoint> interiorVisible=List.of();

    public CityProviderPreview() {
        if(!Boolean.getBoolean("huntersgates.cityProviderPreview"))
            throw new IllegalStateException("The generator audition requires its isolated launch profile");
        if(furnishings&&(!architecture||!net.neoforged.fml.ModList.get().isLoaded("mcwfurnitures")||!requestedBuilding.isEmpty()))throw new IllegalStateException("Native furniture preview requires its explicit original binary profile and native house selection");
        if(!requestedBuilding.isEmpty()&&(!architecture||!ORIGINAL_BUILDINGS.contains(requestedBuilding)))throw new IllegalStateException("Requested original building is not in the native preview library");
        if(civilization&&!tellus)throw new IllegalStateException("Native infrastructure preview requires its exact Tellus construction profile");
        if(marketFrontageWalk&&(!originalResidence||tellus||civilization||!"hg_market_lane_homes_01".equals(requestedBuilding)))
            throw new IllegalStateException("Three-shop walking requires the exact original market in the normal vanilla preview");
        if(!diagnosticWorld.isEmpty()&&(!civilization||!diagnosticWorld.matches("[A-Za-z0-9_-]{1,80}")))throw new IllegalStateException("Invalid isolated diagnostic world");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::render);
        NeoForge.EVENT_BUS.addListener(this::renderGui);
        report("RUNNING",null);
    }
    private boolean joined(){return mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null;}
    private void phase(String name){
        checks.add(Map.of("step",phase,"elapsed_ms",(System.nanoTime()-stepStart)/1_000_000));
        phase=name;stepStart=System.nanoTime();report("RUNNING",null);
        LogUtils.getLogger().info("HG CITY PREVIEW [{}] {}",stage,name);
    }
    private void next(String name){stage++;phase(name);}
    private void tick(ClientTickEvent.Post event){
        if(finished)return;
        try {
            if(Boolean.getBoolean("huntersgates.cityPreviewOffscreen")&&!inputGuardChecked){
                if(!((Object)mc.mouseHandler instanceof OffscreenInputGuard))throw new IllegalStateException("Required isolated pointer guard is absent");
                inputGuardChecked=true;checks.add(Map.of("step","verified isolated local pointer guard"));
            }
            String screenClass=mc.screen==null?"none":mc.screen.getClass().getName();
            if(!lastScreen.equals(screenClass)){lastScreen=screenClass;LogUtils.getLogger().info("HG CITY PREVIEW screen {}",screenClass);}
            if(viewTarget!=null&&mc.player!=null&&flightAcknowledgedVersion!=viewVersion
                    &&mc.player.position().distanceToSqr(viewTarget)<(civilization?4:.25)&&!mc.player.onGround()){
                // A grounded LocalPlayer can cancel flight while its first aerial
                // position is arriving. Acknowledge the ordinary Creative flight
                // packet only after native collision reports it airborne.
                prepareClientFlight();flightAcknowledgedVersion=viewVersion;
                checks.add(Map.of("step","acknowledged native airborne Creative view","view",viewVersion));
                {
                    final int version=viewVersion;final Vec3 target=viewTarget;
                    final float yaw=viewYaw,pitch=viewPitch;
                    // One canonical reposition after flight acknowledgement; no
                    // repeated body pinning, gravity flag or wider capture tolerance.
                    onServer(()->{
                        if(viewVersion!=version)return;
                        var p=player();
                        if(!p.gameMode.isCreative()||!p.getAbilities().mayfly)
                            throw new IllegalStateException("Native aerial camera lost its Creative flight permission");
                        p.getAbilities().flying=true;p.onUpdateAbilities();
                        p.connection.teleport(target.x,target.y,target.z,yaw,pitch);
                        checks.add(Map.of("step","reconciled native airborne view once","view",version));
                    }).whenComplete((ignored,error)->{if(error!=null)asynchronousFailure=error;});
                }
            }
            if(asynchronousFailure!=null)throw new IllegalStateException("Native server observation failed",asynchronousFailure);
            long totalLimit=civilization?1_800_000_000_000L:900_000_000_000L;
            // This profile performs the real whole-country survey during first startup.
            // Camera steps and all pre-existing profiles retain their original bounds.
            long stepLimit=civilization&&stage==2?600_000_000_000L:240_000_000_000L;
            if(System.nanoTime()-started>totalLimit||System.nanoTime()-stepStart>stepLimit)
                throw new IllegalStateException("Preview deadline: "+phase);
            if(screenClass.equals("org.mtr.screen.BetaWarningScreen")){
                // Same pinned MTR acknowledgement as the existing full modern client fixture.
                // Its ordinary Escape handler only permits closing after the displayed 20 seconds.
                if(betaWarningSeen==0)betaWarningSeen=System.nanoTime();
                if(System.nanoTime()-betaWarningSeen>=21_000_000_000L){
                    var warning=mc.screen;warning.keyPressed(256,0,0);
                    if(mc.screen!=warning)checks.add(Map.of("step","acknowledged native MTR beta warning after its required display"));
                }
                return;
            }
            if(capture!=null&&System.nanoTime()-lastCaptureReport>2_000_000_000L){
                lastCaptureReport=System.nanoTime();report("RUNNING",null,civilization);
            }
            if(dismissKnownTutorial())return;
            if(mc.screen instanceof ConfirmScreen screen &&
                    (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||
                     screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                click(Component.translatable("gui.yes").getString());return;
            }
            if((stage>=12||!diagnosticWorld.isEmpty())&&mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen){
                click(Component.translatable("selectWorld.backupJoinSkipButton").getString());return;
            }
            if(stage==0&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
                if(!diagnosticWorld.isEmpty()){
                    folder=diagnosticWorld;
                    mc.createWorldOpenFlows().openWorld(folder,()->{asynchronousFailure=new IllegalStateException("Original owned diagnostic world could not reopen");});
                    stage=2;phase("native diagnostic saved-world reopen");return;
                }
                mc.getWindow().setTitle("HG CityWorld furnished-city TEST - separate disposable world");
                CreateWorldScreen.openFresh(mc,new TitleScreen());next("select native finite-city preset");
            }else if(stage==1&&civilization&&advanceCreation()){
                return;
            }else if(stage==1&&mc.screen instanceof CreateWorldScreen screen){
                var state=screen.getUiState();
                state.setName((tellus?"HG-Tellus-CityWorld-Preview-":"HG-CityWorld-Preview-")+seed);folder=state.getTargetFolder();
                state.setSeed(Long.toString(seed));state.setAllowCommands(true);
                state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                var key=ResourceKey.create(net.minecraft.core.registries.Registries.WORLD_PRESET,
                        tellus?ResourceLocation.fromNamespaceAndPath("huntersgates","modern_city_terrain_trial"):
                                ResourceLocation.fromNamespaceAndPath("huntersgates_city_preview","furnished"));
                state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(key)).findFirst().orElseThrow());
                click(Component.translatable("selectWorld.create").getString());next("native city world generation");
            }else if(stage==2&&joined()){
                var level=mc.getSingleplayerServer().overworld();
                if(!CityWorldAPI.isCityWorld(level))throw new IllegalStateException("Wrong actual chunk generator");
                initialBinding=CityProviderServer.bindingFor(level).orElseThrow(()->new IllegalStateException("Native generator has no saved provider binding"));
                if(!initialBinding.provider().equals("huntersgates:cityworld"))throw new IllegalStateException("Wrong selected provider");
                operation=onServer(()->{if(tellus)validateGeographicOrigin(level,true);if(furnishings)observeFurnitureBinary(level);}).thenApplyAsync(ignored->{
                    BlockPos from=tellus?level.getSharedSpawnPos():BlockPos.ZERO,center;
                    if(requestedBuilding.isEmpty())center=CityWorldAPI.nearestCity(level,from,4096,120_000L).orElseThrow();
                    else{
                        // A named architecture audition starts at the actual requested native lot.
                        // Use the existing initial discovery envelope; never force its placement,
                        // substitute another building, or enlarge the later residence search.
                        var selected=CityWorldAPI.findLots(level,from,lot->requestedBuilding.equals(lot.schematicName()),4096,1,120_000L);
                        if(selected.isEmpty())throw new IllegalStateException("No requested original building within the native discovery envelope: "+requestedBuilding);
                        var nativeLot=selected.getFirst();center=nativeLot.chunk().getMiddleBlockPosition(nativeLot.streetLevel());
                        checks.add(Map.of("step","focused original native architecture origin","requested",requestedBuilding,"actual",nativeLot.schematicName(),"native_type",nativeLot.lotClass(),"center",List.of(center.getX(),center.getY(),center.getZ()),"search_origin",List.of(from.getX(),from.getY(),from.getZ()),"max_blocks",4096,"budget_ms",120000));
                    }
                    var roads=CityWorldAPI.findLots(level,center,this::previewRoad,256,1,30_000L);
                    if(roads.isEmpty())throw new IllegalStateException("No native downtown road for a clear camera at "+center+"; unfiltered native road observations="
                            +CityWorldAPI.findLots(level,center,LotInfo::isRoad,256,4,30_000L));
                    checks.add(Map.of("step","observed native downtown road selection","center",center.toShortString(),"road",roads.getFirst().toString(),"nature_percent",roads.getFirst().naturePercent(),"authoritative_construction_road",civilization));
                    return new CityView(center,roads.getFirst());
                });
                next("bounded off-thread native city search");
            }else if(stage==3&&operation.isDone()){
                prepareClientFlight();
                var view=(CityView)operation.join();city=view.center();
                operation=onServer(()->positionDowntown(view.road()));next("native downtown chunks and framebuffer");
            }else if(stage==4&&operation.isDone()&&joined()&&worldFrames>100){
                operation.join();arm("downtown");next("capture downtown");
            }else if(stage==5&&capture==null){
                var level=mc.getSingleplayerServer().overworld();
                operation=CompletableFuture.supplyAsync(()->{
                    var homes=CityWorldAPI.findLots(level,city,lot->furnishings?"HouseLot".equals(lot.lotClass()):originalResidence?lot.schematicName()!=null&&ORIGINAL_BUILDINGS.contains(lot.schematicName())&&(requestedBuilding.isEmpty()||requestedBuilding.equals(lot.schematicName())):lot.lotClass().contains("House")||lot.lotClass().contains("Apartment")||"Apartments".equals(lot.interior()),768,1,90_000L);
                    if(homes.isEmpty()){
                        if(civilization)checks.add(ConstructionSpaceDiagnostics.observe(level,city));
                        throw new IllegalStateException("No actual residence within the bounded preview area");
                    }
                    var house=homes.getFirst();var roads=CityWorldAPI.findLots(level,house.chunk().getMiddleBlockPosition(house.streetLevel()),this::residentialRoad,128,8,30_000L);
                    if(roads.isEmpty())throw new IllegalStateException("No native residential road for a clear street view");
                    return new ResidenceView(house,List.copyOf(roads));
                });
                next("find actual residential interior plan");
            }else if(stage==6&&operation.isDone()){
                prepareClientFlight();
                var residence=(ResidenceView)operation.join();lots=List.of(residence.house());residentialRoads=residence.roads();
                operation=onServer(()->positionAtResidence(lots.getFirst()));
                next("native residence and furniture blocks");
            }else if(stage==7&&operation.isDone()&&joined()){
                operation.join();arm("residential-interior");next("capture actual furnished residence");
            }else if(stage==8&&capture==null){
                prepareClientFlight();
                operation=onServer(()->positionResidentialStreet(true));next("residential street view");
            }else if(stage==9&&operation.isDone()&&joined()){
                operation.join();arm("residential-street");next("capture street");
            }else if(stage==10&&marketClosePreparing&&operation.isDone()&&joined()){
                operation.join();arm(marketFrameName(marketCloseIndex));marketCloseIndex++;marketClosePreparing=false;
                phase("capture actual individual shop front "+marketCloseIndex);
            }else if(stage==10&&capture==null&&!marketClosePreparing){
                if(isMarketResidence()&&marketCloseIndex<3){
                    prepareClientFlight();final int index=marketCloseIndex;operation=onServer(()->positionMarketShop(index));marketClosePreparing=true;
                    phase("prepare actual individual shop front "+(index+1));return;
                }
                if(marketFrontageWalk&&marketWalkOperation==null){
                    marketWalkOperation=new CompletableFuture<>();
                    operation=onServer(()->{
                        var level=player().serverLevel();
                        var doors=nativeMarketStorefronts(level).stream().map(front->new CityMarketFrontageWalk.Door(front.block(),front.door(),front.facing())).toList();
                        var nativeWalk=CityMarketFrontageWalk.begin(level,residenceFootprint,doors);
                        nativeWalk.whenComplete((proof,error)->{if(error==null)marketWalkOperation.complete(proof);else marketWalkOperation.completeExceptionally(error);});
                        marketWalkOperation.whenComplete((proof,error)->{if(marketWalkOperation.isCancelled())nativeWalk.cancel(false);});
                    });
                    phase("native visitors walk from roads into all three actual shops");return;
                }
                if(marketFrontageWalk&&marketWalkProof==null){
                    if(!operation.isDone())return;
                    operation.join();
                    if(!marketWalkOperation.isDone())return;
                    marketWalkProof=marketWalkOperation.join();
                }
                if(tellus&&!ruralCaptured){advanceRuralPreview();return;}
                operation=onServer(()->{
                    var lot=lots.getFirst();var level=player().serverLevel();
                    if(CityWorldAPI.lotAtIfPlanned(level,lot.chunk().getMiddleBlockPosition(lot.streetLevel())).isEmpty())
                        throw new IllegalStateException("Generated lot lost its native plan");
                    initialLotId=CityGenerationProviders.forWorld(level).orElseThrow().peekLot(level,lot.chunk()).orElseThrow().id();
                });next("final native metadata consistency");
            }else if(stage==11&&operation.isDone()){
                operation.join();firstServer=mc.getSingleplayerServer();
                mc.level.disconnect();mc.disconnect(new TitleScreen());next("save and stop actual native server");
            }else if(stage==12&&mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null){
                mc.createWorldOpenFlows().openWorld(folder,()->{asynchronousFailure=new IllegalStateException("Actual saved preview could not reopen");});
                next("rejoin exact saved city world");
            }else if(stage==13&&joined()){
                if(firstServer==mc.getSingleplayerServer())throw new IllegalStateException("Rejoin did not create a fresh native server");
                var level=mc.getSingleplayerServer().overworld();
                operation=CityGenerationProviders.forWorld(level).orElseThrow().planLot(level,lots.getFirst().chunk());
                next("rebuild exact native lot metadata off thread after reopen");
            }else if(stage==14&&operation.isDone()){
                @SuppressWarnings("unchecked") var restored=(java.util.Optional<com.huntersandgates.worldgen.provider.CityGenerationProvider.Lot>)operation.join();
                if(restored.isEmpty()||!restored.orElseThrow().id().equals(initialLotId))throw new IllegalStateException("Saved native lot identity changed after reopen");
                prepareClientFlight();
                operation=onServer(()->{
                    var level=player().serverLevel();
                    initialBinding.requireSame(CityProviderServer.bindingFor(level).orElseThrow());
                    if(tellus)validateGeographicOrigin(level,false);
                    var file=level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(CityProviderServer.CHECKPOINT+".dat");
                    if(!Files.isRegularFile(file))throw new IllegalStateException("Provider checkpoint was not saved on disk");
                    var nativeLot=CityGenerationProviders.forWorld(level).orElseThrow().peekLot(level,lots.getFirst().chunk());
                    if(nativeLot.isEmpty())throw new IllegalStateException("Rejoined generated lot lost planned metadata");
                    positionAtResidence(lots.getFirst());
                    if(marketFrontageWalk){
                        marketReopenFrontage=CityMarketFrontageWalk.observeFrontage(level,residenceFootprint);
                        if(!marketReopenFrontage.equals(marketWalkProof.get("frontage")))
                            throw new IllegalStateException("Actual market footprint or native frontage changed across fresh-server reopen");
                    }
                    checks.add(Map.of("step","same-provider real disk-save and fresh native server rejoin","binding",initialBinding.toString(),"lot",nativeLot.orElseThrow().id(),"checkpoint",file.getFileName().toString()));
                });next("verify actual reopened provider and furniture");
            }else if(stage==15&&operation.isDone()){
                operation.join();operation=onServer(()->positionResidentialStreet(false));next("park saved development preview on an actual clear street");
            }else if(stage==16&&operation.isDone()&&atViewTarget()){
                operation.join();finished=true;report(diagnosticWorld.isEmpty()?"PREVIEW_COMPLETE":"DIAGNOSTIC_COMPLETE",null);
                mc.getWindow().setTitle("HG furnished-city PREVIEW complete - visual review, not full acceptance");
                if(!Boolean.getBoolean("huntersgates.cityPreviewKeepOpen"))mc.stop();
            }
        }catch(Throwable error){
            finished=true;
            if(civilization){
                try{readinessFailureThreads=observeFailureThreads();}
                catch(Throwable ignored){
                    // Leave the null-snapshot omission for the final report. Even attaching
                    // a suppressed exception could fail here and obscure the original error.
                }
            }
            if(marketWalkOperation!=null&&!marketWalkOperation.isDone())marketWalkOperation.cancel(false);
            try(NativeImage failure=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                Files.createDirectories(output);failure.writeToFile(output.resolve("failure.png"));
            }catch(Exception captureFailure){error.addSuppressed(captureFailure);}
            report("FAILED",error);LogUtils.getLogger().error("HG city preview failed",error);
            if(!Boolean.getBoolean("huntersgates.cityPreviewKeepOpen"))mc.stop();
        }
    }
    private boolean advanceCreation(){
        if(creationStage==0&&mc.screen instanceof CreateWorldScreen screen){
            creationScreen=screen;var state=screen.getUiState();
            state.setName("HG-Native-Civilization-Preview-"+seed);folder=state.getTargetFolder();
            state.setSeed(Long.toString(seed));state.setAllowCommands(true);
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            var key=ResourceKey.create(net.minecraft.core.registries.Registries.WORLD_PRESET,ResourceLocation.fromNamespaceAndPath("huntersgates","modern_civilization"));
            state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(key)).findFirst().orElseThrow());
            CountryClient.openCreation(screen,screen);creationStage=1;
            phase("real native country creation controls");return true;
        }
        if(mc.screen instanceof CountryScreen screen){
            if(!screen.isCreationDraft()||!screen.physicalCitiesAvailable()||!screen.physicalCitiesDraft()||screen.physicalCitiesEditable())
                throw new IllegalStateException("Selected native generator must supply physical cities without a Lost Cities toggle");
            if(creationStage==1){
                var count=widgets(screen.children()).stream().filter(w->w instanceof EditBox&&w.getMessage().getString().equals("Countries")).map(w->(EditBox)w).findFirst().orElseThrow();
                count.setValue("4");
                if(screen.configDraft().countryCount()!=4)throw new IllegalStateException("Real native country responder did not update the draft");
                click("Use for this world");
                if(!screen.resultStatus().equals("draft_applied"))throw new IllegalStateException("Country creation Apply did not commit");
                checks.add(Map.of("step","applied actual native creation controls","preset","huntersgates:modern_civilization","countries",4,"physical_cities",true,"city_toggle_editable",false));
                creationCaptureAfter=guiFrames+3;creationStage=2;return true;
            }
            if(creationStage==2&&creationCaptured){click("Done");creationStage=3;return true;}
            return true;
        }
        if(creationStage==3&&mc.screen==creationScreen){
            click(Component.translatable("selectWorld.create").getString());next("native city world generation");return true;
        }
        return true;
    }
    private void renderGui(RenderFrameEvent.Post event){
        guiFrames++;
        if(!civilization||finished||creationCaptured||creationStage!=2||guiFrames<creationCaptureAfter||!(mc.screen instanceof CountryScreen))return;
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            Files.createDirectories(output);var path=output.resolve("creation-settings.png");image.writeToFile(path);
            var colors=new java.util.HashSet<Integer>();for(int y=0;y<image.getHeight();y+=13)for(int x=0;x<image.getWidth();x+=13)colors.add(image.getPixelRGBA(x,y));
            if(colors.size()<40)throw new IllegalStateException("Native creation framebuffer lacks detail");
            frames.add(Map.of("name","creation-settings","file",path.getFileName().toString(),"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))),"colors",colors.size(),"frame",guiFrames));
            creationCaptured=true;report("RUNNING",null);
        }catch(Throwable error){asynchronousFailure=error;}
    }
    private void validateGeographicOrigin(ServerLevel level,boolean record){
        var encoded=ChunkGenerator.CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                level.getChunkSource().getGenerator()).getOrThrow().getAsJsonObject();
        String codec=civilization?"cityworld:hg_civilization":"cityworld:hg_terrain";
        if(!encoded.get("type").getAsString().equals(codec)
                ||!encoded.getAsJsonObject("terrain_delegate").get("type").getAsString().equals("tellus:earth"))
            throw new IllegalStateException("The combined preview must retain its actual native Tellus terrain codec");
        var provider=CityGenerationProviders.forWorld(level).orElseThrow();
        var origin=provider.countryOrigin(level).orElseThrow();var spawn=level.getSharedSpawnPos();
        var config=CountryServer.data(level.getServer()).state().config();
        if(spawn.getX()!=origin.x()||spawn.getZ()!=origin.z()||config.originX()!=origin.x()||config.originZ()!=origin.z()
                ||!provider.version().contains(civilization?"hg.civilization.2":"hg.terrain.1"))
            throw new IllegalStateException("Geographic spawn, saved country origin and terrain provider must agree");
        if(civilization){
            constructionRoads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElseThrow();
            if(config.countryCount()!=4||config.countrySize()!=4096||config.regionalCities()!=3
                    ||diagnosticWorld.isEmpty()&&config.settlementLayout()!=com.huntersandgates.country.CountryConfig.SettlementLayout.CITIES
                    ||!encoded.get("external_cities").getAsBoolean()||!encoded.get("external_construction").getAsBoolean()
                    ||com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).isEmpty())
                throw new IllegalStateException("Actual selected country draft and physical infrastructure did not reach the native server");
            if(record)checks.add(Map.of("step","native creation handoff reached saved authoritative owners","countries",config.countryCount(),"size",config.countrySize(),"regional_cities",config.regionalCities(),"infrastructure",true,"settlement_layout",config.settlementLayout().name(),"capital_radius",config.cityRadius(true),"regional_radius",config.cityRadius(false)));
        }
        if(record)checks.add(Map.of("step","validated native geographic city origin","codec",codec,"terrain_delegate","tellus:earth",
                "origin",List.of(origin.x(),origin.z()),"spawn",List.of(spawn.getX(),spawn.getY(),spawn.getZ()),"provider_version",provider.version()));
    }
    private boolean previewRoad(LotInfo lot){
        // Native naturePercent describes a whole 160x160 platmap. A small
        // country-aligned site can share that map with wilderness; its actual
        // HG road reservation and later real asphalt columns decide this view.
        return lot.isRoad()&&(civilization?constructionRoads!=null&&constructionRoads.reservesChunk(lot.chunk().x,lot.chunk().z):lot.naturePercent()<.6);
    }
    private boolean residentialRoad(LotInfo lot){
        // A residence's real road can share its platmap with wilderness. Downtown
        // density is not a residential view condition; actual asphalt, clearance,
        // distance and first facade contact still decide whether the view exists.
        return lot.isRoad()&&(!civilization||constructionRoads!=null&&constructionRoads.reservesChunk(lot.chunk().x,lot.chunk().z));
    }
    /** Optional transport-bearing types load only in the admitted full construction diagnostic. */
    private static final class ConstructionSpaceDiagnostics {
        private static boolean wilderness(ServerLevel level,net.minecraft.world.level.ChunkPos chunk){
            if(!(level.getChunkSource().getGenerator() instanceof me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator generator))return false;
            if(generator.getContext(level).citySites.influencing(chunk.x,chunk.z)!=null)return false;
            var roads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElseThrow();
            var facilities=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).orElseThrow();
            var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow();
            return !roads.reservesChunk(chunk.x,chunk.z)&&!facilities.reservesChunk(chunk.x,chunk.z)&&!rail.reservesChunk(chunk.x,chunk.z);
        }
        private static com.yucareux.tellus.worldgen.EarthChunkGenerator terrain(ServerLevel level){
            var city=(me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator)level.getChunkSource().getGenerator();
            // The shared preview also compiles against stock CityWorld, where this optional
            // public API is absent. Resolve only its public method on the admitted custom
            // generator; never construct another terrain generator or read private state.
            if(!net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion().toString().equals("7.3.1+hg.civilization.2"))
                throw new IllegalStateException("Native countryside requires the exact full-construction provider");
            try{
                Object value=city.getClass().getMethod("terrainDelegate").invoke(city);
                if(value instanceof java.util.Optional<?> delegate&&delegate.orElse(null) instanceof com.yucareux.tellus.worldgen.EarthChunkGenerator terrain)return terrain;
                throw new IllegalStateException("The actual native Tellus terrain delegate is absent");
            }catch(ReflectiveOperationException failure){throw new IllegalStateException("The admitted provider's public terrain API is unavailable",failure);}
        }
        private static List<Integer> coverSamples(ServerLevel level,net.minecraft.world.level.ChunkPos chunk){
            var terrain=terrain(level);var values=new ArrayList<Integer>();
            for(int[] offset:new int[][]{{8,8},{3,3},{12,3},{3,12}})
                values.add(terrain.sampleVisualCoverClass(chunk.getMinBlockX()+offset[0],chunk.getMinBlockZ()+offset[1]));
            return List.copyOf(values);
        }
        private static boolean soilCover(int cover){
            // Native0.8.4 WorldCover codes: tree/shrub/grass/crop/moss. This is
            // a narrow preview preference, never a substitute terrain classifier.
            return cover==10||cover==20||cover==30||cover==40||cover==100;
        }
        private static java.util.function.Predicate<LotInfo> ruralPredicate(ServerLevel level){
            // Capture the actual original generator on the server thread; use
            // its public cover query rather than its synthetic stone/water base column.
            var terrain=terrain(level);
            return lot->{
                if(!wilderness(level,lot.chunk()))return false;
                int natural=0;var chunk=lot.chunk();
                for(int[] offset:new int[][]{{8,8},{3,3},{12,3},{3,12}}){
                    int cover=terrain.sampleVisualCoverClass(chunk.getMinBlockX()+offset[0],chunk.getMinBlockZ()+offset[1]);
                    if(soilCover(cover))natural++;else if(offset[0]==8&&offset[1]==8)return false;
                }
                return natural>=3;
            };
        }
        private static Map<String,Object> observe(ServerLevel level,BlockPos center){
            var geometry=com.huntersandgates.worldgen.WorldCityServer.planFor(level).orElseThrow();
            var site=geometry.sites().stream().min(java.util.Comparator.comparingDouble(s->Math.hypot(s.centerX()-center.getX(),s.centerZ()-center.getZ()))).orElseThrow();
            var roads=com.huntersandgates.transport.roads.RoadConstructionServer.planFor(level).orElseThrow();
            var facilities=com.huntersandgates.city.infrastructure.InfrastructureServer.planFor(level).orElseThrow();
            var rail=com.huntersandgates.transport.service.RailInfrastructureServer.planFor(level).orElseThrow();
            var counts=new java.util.TreeMap<String,Integer>();var nativeLots=new java.util.TreeMap<String,Integer>();
            for(int z=Math.floorDiv(site.centerZ()-site.radius(),16);z<=Math.floorDiv(site.centerZ()+site.radius(),16);z++)
                for(int x=Math.floorDiv(site.centerX()-site.radius(),16);x<=Math.floorDiv(site.centerX()+site.radius(),16);x++){
                    counts.merge("bbox_chunks",1,Integer::sum);
                    boolean r=roads.reservesChunk(x,z),f=facilities.reservesChunk(x,z),t=rail.reservesChunk(x,z);
                    if(r)counts.merge("roads_reserved",1,Integer::sum);if(f)counts.merge("facility_reserved",1,Integer::sum);if(t)counts.merge("transport_reserved",1,Integer::sum);
                    if(!r&&!f&&!t)counts.merge("unreserved",1,Integer::sum);
                    var lot=CityWorldAPI.lotAt(level,new BlockPos(x*16+8,center.getY(),z*16+8));
                    nativeLots.merge(lot.map(v->v.lotClass()+" | "+v.interior()).orElse("unavailable native metadata"),1,Integer::sum);
                }
            return Map.of("step","native residence planning diagnostics","site",site.toString(),"bounding_box_only",true,"physical_housing_claim",false,"counts",counts,"native_lots",nativeLots);
        }
    }
    private static boolean naturalSoil(net.minecraft.world.level.block.state.BlockState state){
        return state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(net.minecraft.tags.BlockTags.SAND)
                ||state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)||state.is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK);
    }
    private void beginRuralSearch(ServerLevel level){
        var predicate=ruralMetadataPredicate;
        operation=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(level,level.getSharedSpawnPos(),
                lot->!lot.isRoad()&&lot.naturePercent()>.95&&(predicate==null||predicate.test(lot)),1536,6,60_000L));
        ruralStage=1;
    }
    private void advanceRuralPreview(){
        if(ruralStage==0){
            if(civilization){operation=onServer(()->ruralMetadataPredicate=ConstructionSpaceDiagnostics.ruralPredicate(player().serverLevel()));ruralStage=10;}
            else beginRuralSearch(player().serverLevel());
            phase("find actual native rural terrain");return;
        }
        if(!operation.isDone())return;
        if(ruralStage==10){operation.join();beginRuralSearch(player().serverLevel());return;}
        if(ruralStage==1){
            @SuppressWarnings("unchecked") var candidates=(List<LotInfo>)operation.join();
            if(candidates.isEmpty())throw new IllegalStateException("No actual unreserved native soil landscape within the original bounded search");
            ruralPhysicalCandidates=candidates;
            prepareClientFlight();operation=onServer(()->positionAtRural(candidates));
            ruralStage=2;phase("native geographic rural chunks");return;
        }
        operation.join();
        if(!ruralPositionReady){
            // Observe ordinary native refinement on subsequent real server ticks.
            // Keep the original phase deadline; do not call the terrain updater or reset its clock.
            operation=onServer(()->positionAtRural(ruralPhysicalCandidates));return;
        }
        arm("rural-terrain");ruralCaptured=true;phase("capture native geographic landscape");
    }
    private void positionAtRural(List<LotInfo> candidates){
        var level=player().serverLevel();
        for(var lot:candidates){
            var chunk=lot.chunk();
            if(civilization&&!ConstructionSpaceDiagnostics.wilderness(level,chunk))throw new IllegalStateException("Rural sample entered an existing city/infrastructure reservation");
            level.getChunk(chunk.x,chunk.z);
            int supported=0,natural=0;var samples=new ArrayList<Map<String,Object>>();
            for(int dz:new int[]{2,6,10,14})for(int dx:new int[]{2,6,10,14}){
                int x=chunk.getMinBlockX()+dx,z=chunk.getMinBlockZ()+dz;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
                var at=new BlockPos(x,y-1,z);var block=level.getBlockState(at);
                boolean dry=!block.isAir()&&block.getFluidState().isEmpty()&&level.getFluidState(at.above()).isEmpty();
                boolean soil=dry&&naturalSoil(block);
                if(dry)supported++;if(soil)natural++;
                samples.add(Map.of("x",x,"y",y,"z",z,"block",BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString(),"dry_support",dry,"natural_support",soil));
            }
            if(supported<8||civilization&&natural<8)continue;
            int x=chunk.getMinBlockX()+8,z=chunk.getMinBlockZ()+8;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            checks.add(Map.of("step","observed native geographic ground","chunk",List.of(chunk.x,chunk.z),"supported_columns",supported,"natural_columns",natural,"samples",samples,"outside_city_and_infrastructure",civilization,"native_cover_samples",civilization?ConstructionSpaceDiagnostics.coverSamples(level,chunk):List.of()));
            setView(new Vec3(x+.5,Math.min(y+35,level.getMaxBuildHeight()-8),z+.5),new Vec3(x+48.5,y+8,z+48.5));
            ruralPositionReady=true;return;
        }
        if(!civilization)throw new IllegalStateException("Native rural candidates have no observed dry geographic support");
    }
    private boolean dismissKnownTutorial(){
        String name=mc.screen==null?"":mc.screen.getClass().getName();
        boolean society=name.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        boolean system=name.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
        if(!society&&!system)return false;
        // Existing pinned full-client fixture: session-only native LATER, never disable prompts.
        var screen=mc.screen;int width=Math.min(society?560:590,screen.width-36),height=Math.min(society?300:318,screen.height-36);
        int left=(screen.width-width)/2,top=(screen.height-height)/2,bw=(width-44-16)/3;
        if(!screen.mouseClicked(left+14+bw+8+bw/2.0,top+height-29,0)||mc.screen==screen)
            throw new IllegalStateException("Pinned tutorial Later handler failed: "+name);
        checks.add(Map.of("step","postponed known native tutorial in disposable session","screen",name));
        return true;
    }
    private ServerPlayer player(){
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }
    private CompletableFuture<Void> onServer(Runnable task){
        return CompletableFuture.runAsync(task,mc.getSingleplayerServer());
    }
    private static java.util.Map<String,Integer> observeRoomRolePools(ServerLevel level){
        var result=new java.util.TreeMap<String,Integer>();
        if(!net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_furniture_rooms"))return result;
        for(String role:java.util.List.of("living_table","accent_table")){
            var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_furniture_rooms","furniture/"+role));
            int count=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(tag).map(values->(int)values.stream().count()).orElse(0);
            result.put(role,count);
        }
        return result;
    }
    private static String observeRoomRoleAdapter(){
        return net.neoforged.fml.ModList.get().getModContainerById("huntersgates_city_furniture_rooms")
                .map(mod->mod.getModInfo().getVersion().toString()).orElse("");
    }
    private static String observePaletteHash(ServerLevel level)throws Exception{
        var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates_city_architecture","furniture-palette.json");
        var selected=level.getServer().getResourceManager().getResource(id);
        if(selected.isEmpty())return "";
        try(var input=selected.orElseThrow().open()){
            byte[] bytes=input.readNBytes(16_385);
            if(bytes.length>16_384)throw new IllegalStateException("Native furniture palette observation exceeds its bound");
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        }
    }
    private void observeFurnitureBinary(ServerLevel level){
        try{
            var info=net.neoforged.fml.ModList.get().getModContainerById("mcwfurnitures").orElseThrow().getModInfo();
            var file=info.getOwningFile().getFile().getFilePath();
            var binary=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
            var pools=new java.util.TreeMap<String,Integer>();
            BuiltInRegistries.BLOCK.getTags().forEach(pair->{var id=pair.getFirst().location();if(id.getNamespace().equals("cityworld")&&id.getPath().startsWith("furniture/"))pools.put(id.toString(),(int)pair.getSecond().stream().filter(v->BuiltInRegistries.BLOCK.getKey(v.value()).getNamespace().equals("mcwfurnitures")||(net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_furniture_rooms")&&id.getPath().equals("furniture/lamp"))).count());});
            pools.values().removeIf(n->n==0);
            checks.add(Map.of("step","observed pinned native furniture preview profile","version",info.getVersion().toString(),"binary_sha256",binary,"pools",pools,"configuration",initialBinding.configurationHash(),"furniture_palette",System.getProperty("huntersgates.cityFurnishingsPalette","original"),"palette_resource_sha256",observePaletteHash(level),"room_role_pools",observeRoomRolePools(level),"room_role_adapter",observeRoomRoleAdapter()));
        }catch(Exception error){throw new IllegalStateException("Cannot observe actual native furniture profile",error);}
    }
    private void positionAtResidence(LotInfo lot){
        var level=player().serverLevel();int x=lot.chunk().getMinBlockX(),z=lot.chunk().getMinBlockZ(),y=streetLevel(lot);
        int minX=originalResidence?x-16:x,maxX=originalResidence?x+32:x+16,minZ=originalResidence?z-16:z,maxZ=originalResidence?z+32:z+16;
        var footprint=new java.util.HashSet<Long>();
        int minimumSurface=level.getMaxBuildHeight(),maximumSurface=level.getMinBuildHeight();
        for(int cz=minZ>>4;cz<=(maxZ-1)>>4;cz++)for(int cx=minX>>4;cx<=(maxX-1)>>4;cx++){
            if(originalResidence&&!CityWorldAPI.lotAtIfPlanned(level,new BlockPos(cx*16+8,y,cz*16+8)).map(value->lot.schematicName().equals(value.schematicName())).orElse(false))continue;
            var chunk=level.getChunk(cx,cz,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);
            if(chunk.getPersistedStatus()!=net.minecraft.world.level.chunk.status.ChunkStatus.FULL)throw new IllegalStateException("Native residence footprint is not FULL");
            footprint.add(net.minecraft.world.level.ChunkPos.asLong(cx,cz));
            for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++){
                int surface=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,dx,dz)+1;
                minimumSurface=Math.min(minimumSurface,surface);maximumSurface=Math.max(maximumSurface,surface);
            }
        }
        if(footprint.isEmpty())throw new IllegalStateException("No actual original residence footprint");
        residenceFootprint=java.util.Set.copyOf(footprint);residenceFloorY=minimumSurface;
        int scanMin=Math.max(level.getMinBuildHeight(),Math.min(y+1,minimumSurface));
        int scanMax=Math.min(level.getMaxBuildHeight()-2,Math.max(y+17,maximumSurface));
        if(furniture.isEmpty())checks.add(Map.of("step","observed native residence bounds","schematic",lot.schematicName()==null?"":lot.schematicName(),"nominal_street_y",y,"minimum_surface_y",minimumSurface,"maximum_surface_y",maximumSurface,"scan_min_y",scanMin,"scan_max_y",scanMax,"full_footprint_chunks",footprint.size(),"footprint_columns",footprint.size()*256,"footprint_chunks",footprint.stream().sorted().map(key->{var at=new net.minecraft.world.level.ChunkPos(key);return List.of(at.x,at.z);}).toList()));
        var counts=new LinkedHashMap<String,Integer>();var furnishingPositions=new ArrayList<BlockPos>();var eyes=new ArrayList<BlockPos>();BlockPos eye=null;
        // Observe the original FULL footprint through its actual native heights.
        // Native terrain may lift its rooms above the nominal road street level.
        // No furnishing, carving, or block injection by this fixture.
        for(int yy=scanMin;yy<=scanMax;yy++)for(int zz=minZ;zz<maxZ;zz++)for(int xx=minX;xx<maxX;xx++){
            if(!footprint.contains(net.minecraft.world.level.ChunkPos.asLong(xx>>4,zz>>4)))continue;
            var pos=new BlockPos(xx,yy,zz);var state=level.getBlockState(pos);
            String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            if(furnishings?id.startsWith("mcwfurnitures:"):id.contains("bed")||id.contains("chest")||id.contains("barrel")||id.contains("furnace")||id.contains("crafting_table")||id.contains("bookshelf"))
                {counts.merge(id,1,Integer::sum);furnishingPositions.add(pos.immutable());}
            // Compact native rooms may need a view beside an existing wall. Use
            // the real player's collision box rather than an arbitrary three-block
            // inset. The footprint, per-floor candidate cap, LOS, distances,
            // 25-degree view and three-visible-type acceptance remain unchanged.
            int inset=furnishings?1:3;
            if(xx>=minX+inset&&xx<=maxX-inset-1&&zz>=minZ+inset&&zz<=maxZ-inset-1&&state.isAir()&&level.getBlockState(pos.above()).isAir()
                    &&level.getBlockState(pos.below()).isSolidRender(level,pos.below())
                    &&(!furnishings||level.noCollision(player(),player().getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(player().position())))))eyes.add(pos.immutable());
        }
        eyes.sort(java.util.Comparator.<BlockPos>comparingInt(at->roomClearance(level,at)).reversed());
        if(!eyes.isEmpty())eye=eyes.getFirst();
        if(counts.isEmpty()||eye==null)throw new IllegalStateException("Residence has no observed furniture/safe room: "+lot+" "+counts);
        boolean firstObservation=furniture.isEmpty();
        if(firstObservation)furniture=Map.copyOf(counts);
        else if(!furniture.equals(counts))throw new IllegalStateException("Actual residence furniture changed across save/rejoin");
        Vec3 chosen=Vec3.atBottomCenterOf(eye),look=null;BlockPos selectedFurniture=null;double best=-1;
        List<FurniturePoint> chosenVisible=List.of();
        var choices=new ArrayList<BlockPos>();
        for(int floor=scanMin;floor<=scanMax;floor++){
            final int floorY=floor;
            choices.addAll(eyes.stream().filter(at->at.getY()==floorY).limit(furnishings?128:4).toList());
        }
        for(var at:choices)for(var furnitureAt:furnishingPositions)for(var actualContact:furnishings?furnitureContacts(level,furnitureAt):List.of(Vec3.atCenterOf(furnitureAt))){
            var foot=Vec3.atBottomCenterOf(at);var from=foot.add(0,player().getEyeHeight(),0);var target=actualContact;double distance=from.distanceTo(target);
            if(distance<2||distance>7||target.subtract(from).horizontalDistance()<2)continue;
            if(furnishings&&(at.getY()!=furnitureAt.getY()||target.subtract(from).horizontalDistance()<3||Math.abs(target.y-from.y)>target.subtract(from).horizontalDistance()*Math.tan(Math.toRadians(25))))continue;
            var hit=level.clip(new ClipContext(from,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player()));
            if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(furnitureAt))continue;
            String furnishing=BuiltInRegistries.BLOCK.getKey(level.getBlockState(furnitureAt).getBlock()).toString();
            var visible=new ArrayList<FurniturePoint>();
            if(furnishings){
                Vec3 direction=target.subtract(from).normalize();
                for(var point:furnishingPositions){
                    if(point.getY()!=at.getY())continue;
                    for(var contact:furnitureContacts(level,point)){
                    Vec3 delta=contact.subtract(from);
                    if(delta.lengthSqr()<4||delta.lengthSqr()>49||delta.normalize().dot(direction)<Math.cos(Math.toRadians(25)))continue;
                    var seen=level.clip(new ClipContext(from,contact,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player()));
                    if(seen.getType()==HitResult.Type.BLOCK&&seen.getBlockPos().equals(point)) {visible.add(new FurniturePoint(point.immutable(),BuiltInRegistries.BLOCK.getKey(level.getBlockState(point).getBlock()).toString(),contact));break;}
                    }
                }
                if(visible.stream().map(FurniturePoint::block).distinct().count()<3)continue;
            }
            double score=furnishings?visible.stream().map(FurniturePoint::block).distinct().count()*10000+visible.size()*100+roomClearance(level,at)-Math.abs(target.y-from.y):roomClearance(level,at)+Math.min(distance,4)*2+(furnishing.endsWith("_bed")?24:furnishing.contains("bookshelf")?8:0);
            if(score>best){best=score;chosen=foot;look=target;selectedFurniture=furnitureAt;chosenVisible=List.copyOf(visible);}
        }
        if(furnishings&&look==null&&Boolean.getBoolean("huntersgates.cityPreviewFurnitureDiagnostics"))diagnoseFurnitureView(level,eyes,choices,furnishingPositions);
        if(furnishings&&(counts.size()<3||look==null))throw new IllegalStateException("Native furniture preview requires three types in a level view: candidates="+choices.size()+" furniture="+counts+" collision_boxes="+furnishingPositions.stream().map(at->Map.of("position",at.toShortString(),"block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString(),"boxes",furnitureContacts(level,at).size())).toList());
        if(look==null)look=chosen.add(3,player().getEyeHeight(),3);
        if(furnishings){
            interiorVisible=chosenVisible;
            var target=selectedFurniture;
            checks.add(Map.of("step",firstObservation?"observed native furniture interior":"observed reopened native furniture interior","native_type",lot.lotClass(),"chunk",List.of(lot.chunk().x,lot.chunk().z),"blocks",counts,"camera_foot",List.of(chosen.x,chosen.y,chosen.z),"visible_furniture",List.of(target.getX(),target.getY(),target.getZ()),"visible_block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(target).getBlock()).toString(),"visible_items",chosenVisible.stream().map(value->Map.of("position",List.of(value.position().getX(),value.position().getY(),value.position().getZ()),"block",value.block(),"contact",List.of(value.contact().x,value.contact().y,value.contact().z))).toList()));
        }
        if(firstObservation)checks.add(Map.of("step","observed original residence furniture","blocks",furniture,"lot",lot.toString(),"eye",BlockPos.containing(chosen).toShortString()));
        if(firstObservation&&originalResidence){
            if(!ORIGINAL_BUILDINGS.contains(lot.schematicName())||furniture.getOrDefault("minecraft:light_blue_bed",0)<12)
                throw new IllegalStateException("The architecture preview requires the actual original furnished building");
            checks.add(Map.of("step","observed original HG architecture","schematic",lot.schematicName(),"blocks",furniture,"provider",initialBinding.version(),"configuration",initialBinding.configurationHash(),"frontage_policy",CityMarketFrontagePolicy.POLICY));
        }
        setView(chosen,look);
    }
    private int streetLevel(LotInfo lot){
        if(!civilization)return lot.streetLevel();
        var level=player().serverLevel();
        return CityGenerationProviders.forWorld(level).orElseThrow().peekLot(level,lot.chunk()).orElseThrow().streetLevel();
    }
    private int roomClearance(ServerLevel level,BlockPos at){
        int score=0;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}})
            for(int n=1;n<=4;n++){var next=at.offset(d[0]*n,0,d[1]*n);if(!level.getBlockState(next).isAir()||!level.getBlockState(next.above()).isAir())break;score++;}
        return score;
    }
    private List<Vec3> clearRoadPositions(LotInfo road){
        var level=player().serverLevel();var chunk=road.chunk();level.getChunk(chunk.x,chunk.z);
        var result=new ArrayList<Vec3>();
        for(int z=chunk.getMinBlockZ()+1;z<chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX()+1;x<chunk.getMaxBlockX();x++){
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);var foot=new BlockPos(x,y,z);
            if(BuiltInRegistries.BLOCK.getKey(level.getBlockState(foot.below()).getBlock()).toString().equals("roads:asphalt")
                    &&level.getBlockState(foot).isAir()&&level.getBlockState(foot.above()).isAir()){
                var candidate=new Vec3(x+.5,y,z+.5);
                var body=player().getBoundingBox().move(candidate.subtract(player().position()));
                // Keep native collision and moving bodies. Select a genuinely clear
                // camera instead of relying on two air-block centers or pinning it.
                if(level.noCollision(player(),body)
                        &&level.getEntities(player(),body.inflate(.75)).isEmpty())result.add(candidate);
            }
        }
        return result;
    }
    private static int loadedRoof(ServerLevel level,int x,int z){
        var chunk=level.getChunk(Math.floorDiv(x,16),Math.floorDiv(z,16));
        if(chunk.getPersistedStatus()!=net.minecraft.world.level.chunk.status.ChunkStatus.FULL)
            throw new IllegalStateException("Skyline roof sample must come from an actual FULL chunk");
        int height=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
        if(height<=level.getMinBuildHeight()||height>=level.getMaxBuildHeight())
            throw new IllegalStateException("Observed skyline roof sample has no bounded actual support");
        return height;
    }
    private void positionDowntown(LotInfo road){
        var ground=clearRoadPositions(road).stream().min(java.util.Comparator.comparingDouble(at->at.distanceToSqr(Vec3.atCenterOf(road.chunk().getMiddleBlockPosition(road.streetLevel()))))).orElseThrow(()->new IllegalStateException("No real clear Roads column for downtown"));
        if(civilization){
            var level=player().serverLevel();
            int skylineRoof=level.getMinBuildHeight();
            for(int dz=-32;dz<=32;dz+=16)for(int dx=-32;dx<=32;dx+=16)
                skylineRoof=Math.max(skylineRoof,loadedRoof(level,city.getX()+dx,city.getZ()+dz));
            double y=Math.max(ground.y+24,(ground.y+skylineRoof)/2.0+4);
            for(int offset:new int[]{96,80})for(int[] side:new int[][]{{-1,-1},{1,-1},{-1,1},{1,1}}){
                double x=ground.x+side[0]*offset,z=ground.z+side[1]*offset;
                int roof=loadedRoof(level,net.minecraft.util.Mth.floor(x),net.minecraft.util.Mth.floor(z));
                if(y<roof+16||y-ground.y>96||y>level.getMaxBuildHeight()-8)continue;
                double distance=Math.hypot(city.getX()+.5-x,city.getZ()+.5-z),eye=y+player().getEyeHeight();
                if(distance<64||distance>144)continue;
                double lower=Math.atan2(ground.y-eye,distance),upper=Math.atan2(skylineRoof-eye,distance);
                if(upper-lower>Math.toRadians(64))continue;
                double target=eye+Math.tan((lower+upper)/2)*distance;
                var observed=new LinkedHashMap<String,Object>();observed.put("step","observed native skyline camera clearance");
                observed.put("policy","oblique_roof_street_fit_v1");observed.put("pavement_y",ground.y);observed.put("camera_column_roof_y",roof);
                observed.put("max_observed_city_roof_y",skylineRoof);observed.put("roof_columns",25);observed.put("all_roof_columns_full",true);
                observed.put("camera_y",y);observed.put("camera_eye_y",eye);observed.put("look_y",target);observed.put("center_distance",distance);
                checks.add(observed);setView(new Vec3(x,y,z),new Vec3(city.getX()+.5,target,city.getZ()+.5));return;
            }
            throw new IllegalStateException("No real FULL-chunk oblique camera fits both measured rooftops and original pavement within native view");
        }
        double y=Math.min(player().serverLevel().getMaxBuildHeight()-8,ground.y+60);
        var target=new Vec3(city.getX()+.5,ground.y+18,city.getZ()+.5);
        if(Math.abs(target.x-ground.x)+Math.abs(target.z-ground.z)<64)target=ground.add(64,18,64);
        setView(new Vec3(ground.x,y,ground.z),target);
    }
    private record Storefront(String block,java.util.Set<BlockPos> blocks,BlockPos target,BlockPos door,net.minecraft.core.Direction facing){}
    private List<Storefront> nativeMarketStorefronts(ServerLevel level){
        var groups=new java.util.TreeMap<String,java.util.Set<BlockPos>>();
        for(String id:List.of("minecraft:green_terracotta","minecraft:blue_terracotta","minecraft:red_terracotta"))groups.put(id,new java.util.HashSet<>());
        var doors=new ArrayList<BlockPos>();
        for(long cell:residenceFootprint){
            var chunk=new net.minecraft.world.level.ChunkPos(cell);
            if(level.getChunk(chunk.x,chunk.z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,false)==null)throw new IllegalStateException("Storefront observation requires the actual FULL residence footprint");
            for(int y=residenceFloorY;y<=residenceFloorY+5;y++)for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                var at=new BlockPos(x,y,z);var state=level.getBlockState(at);String id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                if(groups.containsKey(id))groups.get(id).add(at);
                if(state.is(net.minecraft.world.level.block.Blocks.BIRCH_DOOR)&&state.getValue(net.minecraft.world.level.block.DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER)doors.add(at);
            }
        }
        var result=new ArrayList<Storefront>();var chosenDoors=new java.util.HashSet<BlockPos>();var facings=new java.util.HashSet<net.minecraft.core.Direction>();
        for(var entry:groups.entrySet()){
            var blocks=entry.getValue();if(blocks.isEmpty()||blocks.size()>128)throw new IllegalStateException("The actual primary market awning is absent or unbounded: "+entry.getKey());
            var mean=new Vec3(blocks.stream().mapToDouble(BlockPos::getX).average().orElseThrow()+.5,blocks.stream().mapToDouble(BlockPos::getY).average().orElseThrow()+.5,blocks.stream().mapToDouble(BlockPos::getZ).average().orElseThrow()+.5);
            var target=blocks.stream().min(java.util.Comparator.comparingDouble(at->Vec3.atCenterOf(at).distanceToSqr(mean))).orElseThrow();
            var door=doors.stream().filter(at->at.distSqr(target)<=25).min(java.util.Comparator.comparingDouble(at->at.distSqr(target))).orElseThrow(()->new IllegalStateException("Native awning has no actual ground-floor shop door: "+entry.getKey()));
            if(!chosenDoors.add(door))throw new IllegalStateException("Separate actual storefronts require separate native doors");
            var facing=level.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.FACING);facings.add(facing);
            result.add(new Storefront(entry.getKey(),java.util.Set.copyOf(blocks),target.immutable(),door.immutable(),facing));
        }
        if(facings.size()!=1)throw new IllegalStateException("The actual three primary shop doors do not share a frontage");
        return List.copyOf(result);
    }
    private boolean isMarketResidence(){return architecture&&!lots.isEmpty()&&"hg_market_lane_homes_01".equals(lots.getFirst().schematicName());}
    private static String marketFrameName(int index){return "market-shop-"+List.of("blue","green","red").get(index);}
    private void positionMarketShop(int index){
        var level=player().serverLevel();var fronts=nativeMarketStorefronts(level);var front=fronts.get(index);
        var shape=level.getBlockState(front.door()).getCollisionShape(level,front.door());
        if(shape.isEmpty())throw new IllegalStateException("Native shop door has no observable real collision surface");
        var doorBox=shape.bounds().move(front.door());var doorContact=doorBox.getCenter();var awningContact=Vec3.atCenterOf(front.target());
        var out=Vec3.atLowerCornerOf(front.facing().getNormal());Vec3 chosen=null,look=null;BlockPos awningHit=null,doorHit=null;String support=null;double best=Double.MAX_VALUE;int candidates=0;
        for(long cell:residenceFootprint){var chunk=new net.minecraft.world.level.ChunkPos(cell);
            for(int y=residenceFloorY-1;y<=residenceFloorY+1;y++)for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                var at=new BlockPos(x,y,z);String floor=BuiltInRegistries.BLOCK.getKey(level.getBlockState(at.below()).getBlock()).toString();
                if(!java.util.Set.of("minecraft:smooth_stone","minecraft:polished_andesite").contains(floor)||!level.getBlockState(at).isAir()||!level.getBlockState(at.above()).isAir()||!level.canSeeSky(at.above())||!level.getFluidState(at).isEmpty())continue;
                if(!CityWorldAPI.lotAtIfPlanned(level,at).map(value->lots.getFirst().schematicName().equals(value.schematicName())).orElse(false))continue;
                var foot=Vec3.atBottomCenterOf(at);var exterior=foot.subtract(Vec3.atCenterOf(front.door())).multiply(1,0,1);double distance=exterior.length(),alignment=exterior.normalize().dot(out);
                if(distance<2.5||distance>8||alignment<Math.cos(Math.toRadians(45)))continue;
                var body=player().getBoundingBox().move(foot.subtract(player().position()));
                if(!level.noCollision(player(),body)||!level.getEntities(player(),body.inflate(.75)).isEmpty())continue;
                candidates++;var eye=foot.add(0,player().getEyeHeight(),0);var towardAwning=awningContact.subtract(eye).normalize();var towardDoor=doorContact.subtract(eye).normalize();var direction=towardAwning.add(towardDoor).normalize();
                if(towardAwning.dot(direction)<Math.cos(Math.toRadians(40))||towardDoor.dot(direction)<Math.cos(Math.toRadians(40)))continue;
                var hitA=level.clip(new ClipContext(eye,awningContact,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player()));var hitD=level.clip(new ClipContext(eye,doorContact,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player()));
                if(hitA.getType()!=HitResult.Type.BLOCK||!front.blocks().contains(hitA.getBlockPos())||hitD.getType()!=HitResult.Type.BLOCK||!hitD.getBlockPos().equals(front.door()))continue;
                double score=Math.abs(distance-4)+8*(1-alignment);
                if(score<best){best=score;chosen=foot;look=eye.add(direction.scale(4));awningHit=hitA.getBlockPos().immutable();doorHit=hitD.getBlockPos().immutable();support=floor;}
            }
        }
        if(chosen==null)throw new IllegalStateException("No actual clear paved-forecourt close view of native shop "+front.block()+"; candidates="+candidates);
        var row=new LinkedHashMap<String,Object>();row.put("step","observed native individual storefront");row.put("policy","native_three_close_fronts_v3");row.put("frame_name",marketFrameName(index));row.put("schematic",lots.getFirst().schematicName());row.put("block",front.block());
        row.put("native_hit_block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(awningHit).getBlock()).toString());row.put("native_hit",List.of(awningHit.getX(),awningHit.getY(),awningHit.getZ()));row.put("awning_contact",List.of(awningContact.x,awningContact.y,awningContact.z));row.put("awning_block_count",front.blocks().size());row.put("awning_target_block",List.of(front.target().getX(),front.target().getY(),front.target().getZ()));row.put("native_door_box",List.of(doorBox.minX,doorBox.minY,doorBox.minZ,doorBox.maxX,doorBox.maxY,doorBox.maxZ));
        row.put("door",List.of(front.door().getX(),front.door().getY(),front.door().getZ()));row.put("native_door_hit",List.of(doorHit.getX(),doorHit.getY(),doorHit.getZ()));row.put("native_door_block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(doorHit).getBlock()).toString());row.put("door_contact",List.of(doorContact.x,doorContact.y,doorContact.z));row.put("facing",front.facing().toString());
        row.put("camera_foot",List.of(chosen.x,chosen.y,chosen.z));row.put("look",List.of(look.x,look.y,look.z));row.put("native_support",support);row.put("native_sky_visible",true);row.put("native_body_collision_free",true);row.put("camera_surface","actual_original_paved_forecourt");checks.add(row);setView(chosen,look);
    }
    private record RejectedStreetRay(LotInfo road,Vec3 foot,Vec3 target,BlockPos contact,String block,String reason){}
    private static final class StreetViewDiagnostics {
        private static final int PER_ROAD_LIMIT=16,TOTAL_LIMIT=128;
        private final List<RejectedStreetRay> samples=new ArrayList<>();
        private final Map<Long,Integer> perRoad=new LinkedHashMap<>();
        private final Map<String,Integer> reasons=new LinkedHashMap<>();
        private int rejected;
        private String collectionFault="";
        private void reject(LotInfo road,Vec3 foot,Vec3 target,BlockPos contact,String block,String reason){
            // Retain only already observed ray facts. Optional diagnostics cannot
            // change a decision, query another chunk, or mask the original failure.
            if(!collectionFault.isEmpty())return;
            try{
                rejected++;reasons.merge(reason,1,Integer::sum);
                if(samples.size()>=TOTAL_LIMIT)return;
                long key=road.chunk().toLong();int count=perRoad.getOrDefault(key,0);
                if(count>=PER_ROAD_LIMIT)return;
                samples.add(new RejectedStreetRay(road,foot,target,contact==null?null:contact.immutable(),block,reason));
                perRoad.put(key,count+1);
            }catch(RuntimeException|LinkageError error){collectionFault=error.getClass().getName();}
        }
    }
    private String residentialStreetRejection(ServerLevel level,LotInfo house,BlockPos contact){
        // Preserve the original predicates and their short-circuit order.
        if(architecture){
            if(!residenceFootprint.contains(net.minecraft.world.level.ChunkPos.asLong(contact.getX()>>4,contact.getZ()>>4)))return "outside_residence_footprint";
            if(contact.getY()<residenceFloorY)return "below_residence_floor";
            if(originalResidence&&!CityWorldAPI.lotAtIfPlanned(level,contact).map(value->house.schematicName().equals(value.schematicName())).orElse(false))return "schematic_mismatch_or_unplanned";
            if(level.getBlockState(contact).is(net.minecraft.tags.BlockTags.LEAVES))return "leaves";
            if(level.getBlockState(contact).is(net.minecraft.tags.BlockTags.LOGS))return "logs";
        }else if(contact.getX()<house.chunk().getMinBlockX()-2||contact.getX()>house.chunk().getMaxBlockX()+2
                ||contact.getZ()<house.chunk().getMinBlockZ()-2||contact.getZ()>house.chunk().getMaxBlockZ()+2)return "outside_native_lot_bounds";
        return null;
    }
    private Map<String,Object> plannedResidentialLot(ServerLevel level,ChunkPos chunk){
        var row=new LinkedHashMap<String,Object>();row.put("chunk",List.of(chunk.x,chunk.z));
        try{
            var planned=CityWorldAPI.lotAtIfPlanned(level,chunk.getMiddleBlockPosition(64));
            row.put("metadata_state",planned.isPresent()?"planned":"unavailable_or_unplanned");
            if(planned.isPresent()){
                var lot=planned.orElseThrow();row.put("native_lot",lot.toString());row.put("native_road",lot.isRoad());
                row.put("lot_style",lot.lotStyle().name());row.put("lot_class",lot.lotClass());row.put("nature_percent",lot.naturePercent());
                row.put("downtown_eligible",previewRoad(lot));row.put("residential_eligible",residentialRoad(lot));
            }
        }catch(RuntimeException|LinkageError error){row.put("metadata_state","unavailable");row.put("metadata_fault",error.getClass().getName());}
        return row;
    }
    /** Already-planned metadata only; no chunk loads, new plans or claim of physical street access. */
    private Map<String,Object> observeResidentialRoadSelection(ServerLevel level,LotInfo house,boolean captureObservation){
        var row=new LinkedHashMap<String,Object>();row.put("step","observed native residential road selection");
        row.put("scope","PLANNED_METADATA_ONLY_NOT_PHYSICAL_ACCESS");row.put("capture_observation",captureObservation);
        row.put("house",house.toString());row.put("search_max_blocks",128);row.put("search_limit",8);row.put("search_budget_ms",30_000);
        var selected=new ArrayList<Map<String,Object>>();var perimeter=new ArrayList<Map<String,Object>>();
        row.put("selected_roads",selected);row.put("perimeter_edges",perimeter);row.put("collection_complete",false);
        try{
            if(residentialRoads.size()>8||residenceFootprint.isEmpty()||residenceFootprint.size()>9)
                throw new IllegalStateException("Residential metadata exceeds the existing observation bounds");
            for(var road:residentialRoads){
                var observed=plannedResidentialLot(level,road.chunk());observed.put("discovery_snapshot",road.toString());selected.add(observed);
            }
            if(!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator nativeGenerator))
                throw new IllegalStateException("Native residential context is unavailable");
            var context=nativeGenerator.getContext(level);
            BlockFace[] sides={BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST};
            int[][] offsets={{0,-1},{0,1},{1,0},{-1,0}};
            for(long key:residenceFootprint.stream().sorted().toList()){
                var chunk=new ChunkPos(key);var map=context.peekPlatMap(chunk.x,chunk.z);
                var nativeLot=map==null?null:map.getLot(chunk.x-map.originX,chunk.z-map.originZ);
                for(int side=0;side<4;side++){
                    var adjacent=new ChunkPos(chunk.x+offsets[side][0],chunk.z+offsets[side][1]);
                    if(residenceFootprint.contains(adjacent.toLong()))continue;
                    var edge=plannedResidentialLot(level,adjacent);perimeter.add(edge);
                    edge.put("footprint_chunk",List.of(chunk.x,chunk.z));edge.put("side",sides[side].name());
                    var adjacentMap=context.peekPlatMap(adjacent.x,adjacent.z);
                    var adjacentLot=adjacentMap==null?null:adjacentMap.getLot(adjacent.x-adjacentMap.originX,adjacent.z-adjacentMap.originZ);
                    edge.put("native_road_lot_state",adjacentLot==null?"unavailable_or_unplanned":adjacentLot instanceof RoadLot?"road_lot":"other_lot");
                    edge.put("platmap_relation",map==null||adjacentMap==null?"unavailable_or_unplanned":adjacentMap==map?"same":"different");
                    edge.put("opening_state",nativeLot==null?"unavailable_or_unplanned":"not_clipboard");
                    if(nativeLot instanceof ClipboardLot clip){
                        var mask=clip.roadOpening(context,sides[side]);var columns=new ArrayList<Integer>();
                        if(mask!=null){
                            if(mask.length!=16)throw new IllegalStateException("Unexpected native road opening width");
                            for(int column=0;column<mask.length;column++)if(mask[column])columns.add(column);
                        }
                        edge.put("opening_state",columns.isEmpty()?"no_opening":"observed");edge.put("native_opening_columns",columns);
                    }
                }
            }
            row.put("collection_complete",selected.stream().noneMatch(value->value.containsKey("metadata_fault"))&&perimeter.stream().noneMatch(value->value.containsKey("metadata_fault")));
        }catch(RuntimeException|LinkageError error){row.put("collection_fault",error.getClass().getName()+": "+error.getMessage());}
        return row;
    }
    private void diagnoseResidentialStreet(ServerLevel level,LotInfo house,int candidates,Map<String,Integer> firstHits,StreetViewDiagnostics diagnostic,boolean captureObservation,Map<String,Object> roadSelection){
        try{
            var rows=new ArrayList<Map<String,Object>>();
            for(var sample:diagnostic.samples){
                var row=new LinkedHashMap<String,Object>();
                row.put("road_chunk",List.of(sample.road().chunk().x,sample.road().chunk().z));
                row.put("camera_foot",List.of(sample.foot().x,sample.foot().y,sample.foot().z));
                row.put("target",List.of(sample.target().x,sample.target().y,sample.target().z));
                row.put("rejection",sample.reason());row.put("hit_block",sample.block());
                row.put("hit_position",sample.contact()==null?List.of():List.of(sample.contact().getX(),sample.contact().getY(),sample.contact().getZ()));
                row.put("hit_native_lot_state","no_block_contact");row.put("hit_native_schematic","");
                if(sample.contact()!=null){
                    try{
                        // This nonblocking metadata query never plans or loads chunks.
                        // It is performed only after the original search has failed.
                        var lot=CityWorldAPI.lotAtIfPlanned(level,sample.contact());
                        row.put("hit_native_lot_state",lot.isPresent()?"planned":"unplanned");
                        row.put("hit_native_schematic",lot.map(LotInfo::schematicName).orElse(""));
                        row.put("hit_native_lot_class",lot.map(LotInfo::lotClass).orElse(""));
                    }catch(RuntimeException|LinkageError error){row.put("hit_native_lot_state","unavailable");row.put("metadata_fault",error.getClass().getName());}
                }
                rows.add(row);
            }
            var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("scope","READ_ONLY_FAILED_RESIDENTIAL_VIEW_NO_ACCEPTANCE");
            facts.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));facts.put("seed",seed);facts.put("world",folder);
            facts.put("provider_version",initialBinding==null?"":initialBinding.version());facts.put("configuration",initialBinding==null?"":initialBinding.configurationHash());
            facts.put("terrain_mode",tellus?"tellus":"vanilla");facts.put("architecture_mode",furnishings?"native_furnishings_1":architecture?"original_3":"legacy");facts.put("civilization_mode",civilization?"native_construction_2":"none");
            facts.put("requested_architecture_building",requestedBuilding);facts.put("capture_observation",captureObservation);facts.put("house",house.toString());
            facts.put("road_selection",roadSelection);
            facts.put("residence_floor_y",residenceFloorY);facts.put("eye_height",player().getEyeHeight());
            facts.put("footprint_chunks",residenceFootprint.stream().sorted().map(key->{var chunk=new net.minecraft.world.level.ChunkPos(key);return List.of(chunk.x,chunk.z);}).toList());
            facts.put("candidates",candidates);facts.put("first_hits",firstHits);facts.put("rejection_counts",diagnostic.reasons);
            facts.put("recorded_rejection_count",diagnostic.rejected);facts.put("retained_ray_count",rows.size());facts.put("omitted_ray_count",Math.max(0,diagnostic.rejected-rows.size()));
            facts.put("samples_per_road_limit",StreetViewDiagnostics.PER_ROAD_LIMIT);facts.put("total_sample_limit",StreetViewDiagnostics.TOTAL_LIMIT);
            facts.put("sampling","first_rejected_rays_per_road_chunk_in_original_search_order");
            facts.put("collection_complete",diagnostic.collectionFault.isEmpty());facts.put("collection_fault",diagnostic.collectionFault);facts.put("rays",rows);
            byte[] data=new GsonBuilder().create().toJson(facts).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if(data.length>262_144)throw new IllegalStateException("Read-only native street diagnostic exceeds its byte bound");
            Files.createDirectories(output);Files.write(output.resolve("native-residential-view-diagnostic.json"),data);
        }catch(Exception|LinkageError error){LogUtils.getLogger().warn("Cannot retain optional failed native residential view diagnostic",error);}
    }
    private void positionResidentialStreet(boolean captureObservation){
        var house=lots.getFirst();var level=player().serverLevel();
        if(!captureObservation&&isMarketResidence()){
            if(residenceFootprint.isEmpty()||residenceFootprint.size()>9)throw new IllegalStateException("Reopened parking requires the bounded original footprint");
            for(long cell:residenceFootprint){var at=new net.minecraft.world.level.ChunkPos(cell);level.getChunk(at.x,at.z,net.minecraft.world.level.chunk.status.ChunkStatus.FULL,true);}
            checks.add(Map.of("step","restored original residence chunks before saved parking","actual_chunk_count",residenceFootprint.size()));
        }
        var roadSelection=observeResidentialRoadSelection(level,house,captureObservation);checks.add(roadSelection);
        Vec3 chosen=null,look=null;BlockPos observedHit=null;double best=Double.MAX_VALUE;int candidates=0;
        int[] targetOffsets=architecture?new int[]{0,-4,4}:new int[]{0};
        var firstHits=new java.util.TreeMap<String,Integer>();
        var diagnostic=new StreetViewDiagnostics();
        for(var road:residentialRoads)for(var foot:clearRoadPositions(road)){
            double centerX=house.chunk().getMinBlockX()+8,centerZ=house.chunk().getMinBlockZ()+8;
            double distance=Math.hypot(foot.x-centerX,foot.z-centerZ);if(distance<(civilization?20:8)||distance>60)continue;
            candidates++;
            // Native vanilla terrain can put the real road above lot.streetLevel.
            // Read the actual pavement height and aim at the original facade above
            // it, rather than tracing into the road or a foreground lamp.
            for(int rise:new int[]{3,6,10})for(int offsetX:targetOffsets)for(int offsetZ:targetOffsets){
                var target=new Vec3(centerX+offsetX,architecture?Math.max(residenceFloorY+rise,foot.y+rise):Math.max(streetLevel(house)+4,foot.y+rise),centerZ+offsetZ);
                var hit=level.clip(new ClipContext(foot.add(0,player().getEyeHeight(),0),target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player()));
                if(hit.getType()!=HitResult.Type.BLOCK){firstHits.merge("miss",1,Integer::sum);diagnostic.reject(road,foot,target,null,"miss","no_block_hit");continue;}
                var contact=hit.getBlockPos();
                String hitBlock=BuiltInRegistries.BLOCK.getKey(level.getBlockState(contact).getBlock()).toString();
                firstHits.merge(hitBlock,1,Integer::sum);
                String rejection=residentialStreetRejection(level,house,contact);
                if(rejection!=null){diagnostic.reject(road,foot,target,contact,hitBlock,rejection);continue;}
                double score=(civilization?Math.abs(distance-32):distance)+rise*.15+(Math.abs(offsetX)+Math.abs(offsetZ))*.02;
                if(score<best){best=score;chosen=foot;look=target;observedHit=contact.immutable();}
            }
        }
        if(chosen==null){
            diagnoseResidentialStreet(level,house,candidates,firstHits,diagnostic,captureObservation,roadSelection);
            throw new IllegalStateException("No actual residential road view clear of unrelated foreground blocks; candidates="+candidates+", first_hits="+firstHits+", lot="+house);
        }
        if(architecture)checks.add(Map.of("step",captureObservation?"observed native residential facade":"observed reopened native residence parking","schematic",house.schematicName()==null?"":house.schematicName(),"native_hit",List.of(observedHit.getX(),observedHit.getY(),observedHit.getZ()),"hit_block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(observedHit).getBlock()).toString(),"camera_foot",List.of(chosen.x,chosen.y,chosen.z),"look",List.of(look.x,look.y,look.z)));
        setView(chosen,look);
    }
    private void prepareClientFlight(){
        if(mc.player==null||!mc.player.isCreative()||!mc.player.getAbilities().mayfly)
            throw new IllegalStateException("The native camera must retain its ordinary Creative flight permission");
        // Set the same local ability and send the same packet as ordinary
        // Creative flight before requesting the server-side camera pose.
        mc.player.getAbilities().flying=true;mc.player.onUpdateAbilities();
    }
    private void setView(Vec3 foot,Vec3 look){
        var p=player();if(!p.gameMode.isCreative())throw new IllegalStateException("The native preview must retain its selected Creative mode");
        var delta=look.subtract(foot.add(0,p.getEyeHeight(),0));float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
        p.getAbilities().flying=true;p.onUpdateAbilities();p.connection.teleport(foot.x,foot.y,foot.z,yaw,pitch);
        viewTarget=foot;viewLookTarget=look;viewYaw=yaw;viewPitch=pitch;viewVersion++;
    }
    private boolean atViewTarget(){return !(mc.player==null||viewTarget==null||mc.player.position().distanceToSqr(viewTarget)>.25||Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()-viewYaw))>2||Math.abs(mc.player.getXRot()-viewPitch)>2);}
    private java.util.Set<net.minecraft.world.level.ChunkPos> requiredViewChunks(){
        var required=new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        if(mc.level==null||viewTarget==null||viewLookTarget==null)return required;
        int x=net.minecraft.util.Mth.floor(viewTarget.x)>>4,z=net.minecraft.util.Mth.floor(viewTarget.z)>>4;
        if(civilization){
            // Match the actual native visible view, rather than accepting the old
            // seven-by-seven metadata audition while its surrounding city is absent.
            int distance=mc.options.getEffectiveRenderDistance();
            var nativeView=net.minecraft.server.level.ChunkTrackingView.of(new net.minecraft.world.level.ChunkPos(x,z),distance);
            nativeView.forEach(at->{if(nativeView.isInViewDistance(at.x,at.z))required.add(at);});
        }else{
            for(int dz=-3;dz<=3;dz++)for(int dx=-3;dx<=3;dx++)required.add(new net.minecraft.world.level.ChunkPos(x+dx,z+dz));
        }
        x=net.minecraft.util.Mth.floor(viewLookTarget.x)>>4;z=net.minecraft.util.Mth.floor(viewLookTarget.z)>>4;
        for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)required.add(new net.minecraft.world.level.ChunkPos(x+dx,z+dz));
        return required;
    }
    private boolean viewChunksReady(){
        var required=requiredViewChunks();
        return !required.isEmpty()&&required.stream().allMatch(at->mc.level.getChunkSource().hasChunk(at.x,at.z));
    }
    private List<List<Integer>> missingViewChunks(){
        return requiredViewChunks().stream().filter(at->!mc.level.getChunkSource().hasChunk(at.x,at.z)).map(at->List.of(at.x,at.z)).toList();
    }
    private Map<String,Object> viewCoverage(){
        var required=requiredViewChunks();
        long loaded=required.stream().filter(at->mc.level.getChunkSource().hasChunk(at.x,at.z)).count();
        return Map.of("native_view_distance",mc.options.getEffectiveRenderDistance(),"required_view_chunk_count",required.size(),"loaded_view_chunk_count",loaded);
    }
    /** Read-only geometry, only for a failed disposable view; never adds accepted camera candidates. */
    private void diagnoseFurnitureView(ServerLevel level,List<BlockPos> eyes,List<BlockPos> choices,List<BlockPos> furnishing){
        try{
            var floors=furnishing.stream().map(BlockPos::getY).collect(java.util.stream.Collectors.toSet());
            var blocks=new ArrayList<Map<String,Object>>();
            for(long key:residenceFootprint){var chunk=new net.minecraft.world.level.ChunkPos(key);
                for(int y:floors)for(int yy=y;yy<=y+2;yy++)for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                    var at=new BlockPos(x,yy,z);final int bx=x,by=yy,bz=z;var state=level.getBlockState(at);
                    var boxes=state.getCollisionShape(level,at,net.minecraft.world.phys.shapes.CollisionContext.of(player())).toAabbs();
                    if(boxes.isEmpty())continue;
                    if(boxes.size()>64||blocks.size()>=8192)throw new IllegalStateException("Read-only native view diagnostic exceeds its geometry bound");
                    blocks.add(Map.of("position",List.of(x,yy,z),"block",BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),"boxes",boxes.stream().map(b->List.of(b.minX+bx,b.minY+by,b.minZ+bz,b.maxX+bx,b.maxY+by,b.maxZ+bz)).toList()));
                }
            }
            var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("scope","READ_ONLY_FAILED_VIEW_GEOMETRY_NO_ACCEPTANCE");facts.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));
            facts.put("eye_height",player().getEyeHeight());facts.put("eyes",eyes.stream().map(a->List.of(a.getX()+.5,(double)a.getY(),a.getZ()+.5)).toList());facts.put("choices",choices.stream().map(a->List.of(a.getX()+.5,(double)a.getY(),a.getZ()+.5)).toList());
            facts.put("furniture",furnishing.stream().map(a->Map.of("position",List.of(a.getX(),a.getY(),a.getZ()),"block",BuiltInRegistries.BLOCK.getKey(level.getBlockState(a).getBlock()).toString(),"contacts",furnitureContacts(level,a).stream().map(v->List.of(v.x,v.y,v.z)).toList())).toList());facts.put("collision_blocks",blocks);
            byte[] data=new GsonBuilder().create().toJson(facts).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if(data.length>4_194_304)throw new IllegalStateException("Read-only native view diagnostic exceeds its byte bound");
            Files.createDirectories(output);Files.write(output.resolve("native-furniture-view-diagnostic.json"),data);
        }catch(Exception error){checks.add(Map.of("step","failed bounded read-only furniture view diagnostic","error",error.toString()));}
    }

    private List<Vec3> furnitureContacts(Level level,BlockPos position){
        return level.getBlockState(position).getCollisionShape(level,position).toAabbs().stream().limit(32)
            .map(box->box.getCenter().add(position.getX(),position.getY(),position.getZ())).toList();
    }
    private Map<String,Object> observeActualFurnitureFrame(){
        var camera=mc.gameRenderer.getMainCamera();Vec3 from=camera.getPosition();
        Vec3 direction=Vec3.directionFromRotation(camera.getXRot(),camera.getYRot());
        if(mc.options.fov().get()<60||Math.abs(camera.getXRot())>25)throw new IllegalStateException("Native furniture view must retain a wide, level view");
        var visible=new ArrayList<Map<String,Object>>();
        for(var point:interiorVisible){
            var id=BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(point.position()).getBlock()).toString();
            if(!id.equals(point.block()))throw new IllegalStateException("Native client furniture block differs from the actual server plan: "+point.position()+" expected "+point.block()+" actual "+id);
            var delta=point.contact().subtract(from);
            var hit=mc.level.clip(new ClipContext(from,point.contact(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            if(delta.normalize().dot(direction)<Math.cos(Math.toRadians(25))||hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(point.position()))throw new IllegalStateException("Native rendered camera cannot actually see its planned furnishing");
            visible.add(Map.of("position",List.of(point.position().getX(),point.position().getY(),point.position().getZ()),"block",id,"contact",List.of(point.contact().x,point.contact().y,point.contact().z)));
        }
        if(visible.stream().map(value->value.get("block")).distinct().count()<3)throw new IllegalStateException("Fewer than three distinct actual native furnishings in the camera view");
        return Map.of("native_furniture_views",visible,"native_camera_yaw",camera.getYRot(),"native_camera_pitch",camera.getXRot(),"native_fov",mc.options.fov().get());
    }
    private void arm(String name){capture=name;captureAfter=worldFrames+60;}
    private void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        worldFrames++;
        if(finished||capture==null||mc.screen!=null||mc.level==null)return;
        if(!atViewTarget()||!viewChunksReady()){captureAfter=worldFrames+60;return;}
        if(worldFrames<captureAfter)return;
        final boolean renderCompleteAtCapture=mc.levelRenderer.hasRenderedAllSections();
        if(civilization&&!renderCompleteAtCapture)return;
        final int sectionsAtCapture=mc.levelRenderer.countRenderedSections();
        final Map<String,Object> coverageAtCapture=viewCoverage();
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            Files.createDirectories(output);var name=capture;var path=output.resolve(name+".png");image.writeToFile(path);
            var colors=new java.util.HashSet<Integer>();for(int y=0;y<image.getHeight();y+=13)for(int x=0;x<image.getWidth();x+=13)colors.add(image.getPixelRGBA(x,y));
            if(colors.size()<40)throw new IllegalStateException("Framebuffer lacks scene detail: "+name);
            var observation=new LinkedHashMap<String,Object>(Map.of("name",name,"file",path.getFileName().toString(),"sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))),"colors",colors.size(),"frame",worldFrames,"player_position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()),"camera_position",List.of(mc.gameRenderer.getMainCamera().getPosition().x,mc.gameRenderer.getMainCamera().getPosition().y,mc.gameRenderer.getMainCamera().getPosition().z),"yaw",mc.player.getYRot(),"pitch",mc.player.getXRot()));
            // The screenshot is the just-rendered AFTER_LEVEL frame. Background
            // workers can queue the NEXT rebuild during GPU readback; retain the
            // exact readiness sample that admitted this frame, and expose both.
            if(furnishings&&name.equals("residential-interior"))observation.putAll(observeActualFurnitureFrame());
            observation.put("readiness_sample","after_level_before_framebuffer_readback");
            observation.put("native_render_complete",renderCompleteAtCapture);
            observation.put("native_render_complete_after_readback",mc.levelRenderer.hasRenderedAllSections());
            observation.put("rendered_sections",sectionsAtCapture);observation.putAll(coverageAtCapture);frames.add(observation);
            capture=null;report("RUNNING",null);
        }catch(Throwable error){asynchronousFailure=error;}
    }
    private List<AbstractWidget> widgets(List<? extends GuiEventListener> roots){
        var result=new ArrayList<AbstractWidget>();for(var root:roots){if(root instanceof AbstractWidget widget)result.add(widget);if(root instanceof ContainerEventHandler container)result.addAll(widgets(container.children()));}return result;
    }
    private void click(String label){
        var widget=widgets(mc.screen.children()).stream().filter(w->w.active&&w.visible&&w.getMessage().getString().equals(label)).findFirst().orElseThrow(()->new IllegalStateException("Missing native widget: "+label));
        double x=widget.getX()+widget.getWidth()/2.0,y=widget.getY()+widget.getHeight()/2.0;
        if(!mc.screen.mouseClicked(x,y,0))throw new IllegalStateException("Rejected native widget: "+label);mc.screen.mouseReleased(x,y,0);
    }
    /** Copies only values already collected by the original capture report; no native queries. */
    private void retainReadinessSample(Map<String,Object> report){
        var sample=new LinkedHashMap<String,Object>();var missing=new ArrayList<String>();
        for(String key:List.of("updated_utc","elapsed_ms","phase","world_frames","capture_after",
                "native_view_chunks_ready","native_view_distance","required_view_chunk_count","loaded_view_chunk_count",
                "native_render_complete","native_section_statistics","client_at_requested_view",
                "requested_view_native_collision_free","screen_class","actual_player_position","requested_player_position",
                "actual_yaw","actual_pitch","requested_yaw","requested_pitch","java_heap")){
            Object value=report.get(key);if(value==null)missing.add(key);else sample.put(key,value);
        }
        sample.put("missing_fields",List.copyOf(missing));
        sample.put("sample_number",++readinessSamples);
        if(readinessHistory.size()==READINESS_SAMPLE_LIMIT)readinessHistory.removeFirst();
        readinessHistory.addLast(Map.copyOf(sample));
    }
    private Map<String,Object> readinessHistoryReport(){
        var result=new LinkedHashMap<String,Object>();result.put("schema",1);
        result.put("scope","OBSERVATION_ONLY_NOT_CAPTURE_ACCEPTANCE");
        result.put("cadence","existing capture report only; at least two seconds between attempts, with no interpolation across gaps");
        result.put("sample_limit",READINESS_SAMPLE_LIMIT);result.put("samples_seen",readinessSamples);
        result.put("samples_retained",readinessHistory.size());result.put("dropped_oldest_samples",readinessSamples-readinessHistory.size());
        if(!readinessHistory.isEmpty()){
            result.put("first_retained_elapsed_ms",readinessHistory.getFirst().get("elapsed_ms"));
            result.put("last_retained_elapsed_ms",readinessHistory.getLast().get("elapsed_ms"));
            result.put("first_retained_utc",readinessHistory.getFirst().get("updated_utc"));
            result.put("last_retained_utc",readinessHistory.getLast().get("updated_utc"));
        }
        result.put("samples",List.copyOf(readinessHistory));return result;
    }
    /** Standard JVM observation once after failure, before preview cleanup; never a world/renderer operation. */
    private static Map<String,Object> observeFailureThreads(){
        var result=new LinkedHashMap<String,Object>();result.put("schema",1);
        result.put("scope","FAILURE_ONLY_NAME_SELECTED_THREADS_NOT_CAUSAL_ATTRIBUTION");
        result.put("selection","calling thread, then Worker-Main-* among the first sorted native thread IDs");
        result.put("scan_limit",FAILURE_THREAD_SCAN_LIMIT);result.put("selected_thread_limit",FAILURE_THREAD_LIMIT);
        result.put("stack_frame_limit",FAILURE_STACK_LIMIT);result.put("text_character_limit",400);
        var rows=new ArrayList<Map<String,Object>>();result.put("threads",rows);
        try{
            var bean=java.lang.management.ManagementFactory.getThreadMXBean();long[] all=bean.getAllThreadIds();
            java.util.Arrays.sort(all);long[] scan=java.util.Arrays.copyOf(all,Math.min(all.length,FAILURE_THREAD_SCAN_LIMIT));
            result.put("threads_discovered",all.length);result.put("thread_ids_scanned",scan.length);
            result.put("thread_ids_omitted",all.length-scan.length);
            // Depth zero obtains names/states without gathering stacks for every scanned thread.
            var names=bean.getThreadInfo(scan,0);var selected=new ArrayList<Long>();
            selected.add(Thread.currentThread().threadId());int vanishedAtScan=0,nonmatching=0,matchingOmitted=0;
            for(var info:names){
                if(info==null){vanishedAtScan++;continue;}
                if(info.getThreadId()==selected.getFirst())continue;
                if(!info.getThreadName().startsWith("Worker-Main-")){nonmatching++;continue;}
                if(selected.size()==FAILURE_THREAD_LIMIT){matchingOmitted++;continue;}
                selected.add(info.getThreadId());
            }
            result.put("vanished_during_scan",vanishedAtScan);result.put("nonmatching_threads_skipped",nonmatching);
            result.put("matching_threads_omitted",matchingOmitted);result.put("selected_threads",selected.size());
            // One extra frame makes truncation explicit without collecting unbounded stacks.
            var details=bean.getThreadInfo(selected.stream().mapToLong(Long::longValue).toArray(),FAILURE_STACK_LIMIT+1);
            int vanishedAtStack=0,truncatedStacks=0,truncatedTexts=0;
            for(var info:details){
                if(info==null){vanishedAtStack++;continue;}
                var row=new LinkedHashMap<String,Object>();row.put("thread_id",info.getThreadId());
                String name=info.getThreadName();if(name.length()>400)truncatedTexts++;
                row.put("name",name.substring(0,Math.min(400,name.length())));row.put("state",info.getThreadState().name());
                row.put("in_native",info.isInNative());row.put("suspended",info.isSuspended());
                var trace=info.getStackTrace();boolean truncated=trace.length>FAILURE_STACK_LIMIT;if(truncated)truncatedStacks++;
                row.put("stack_truncated",truncated);var stack=new ArrayList<String>();
                for(int i=0;i<Math.min(trace.length,FAILURE_STACK_LIMIT);i++){
                    String frame=trace[i].toString();if(frame.length()>400)truncatedTexts++;
                    stack.add(frame.substring(0,Math.min(400,frame.length())));
                }
                row.put("stack",List.copyOf(stack));rows.add(Map.copyOf(row));
            }
            result.put("vanished_before_stack",vanishedAtStack);result.put("truncated_stacks",truncatedStacks);
            result.put("truncated_text_fields",truncatedTexts);result.put("status","OBSERVED");
        }catch(RuntimeException|LinkageError unavailable){
            result.put("status","UNAVAILABLE_OR_PARTIAL");String reason=unavailable.toString();
            result.put("omission",reason.substring(0,Math.min(400,reason.length())));
        }
        result.put("threads",List.copyOf(rows));return result;
    }
    private void report(String status,Throwable error){report(status,error,false);}
    private synchronized void report(String status,Throwable error,boolean retainReadiness){
        try{Files.createDirectories(output);var data=new LinkedHashMap<String,Object>();
            data.put("schema",2);data.put("status",status);data.put("execution",Boolean.getBoolean("huntersgates.cityPreviewOffscreen")?"local isolated off-screen desktop":"ordinary native preview");data.put("scope","GENERATOR AND PROVIDER SAVE/REJOIN PREVIEW ONLY; no full Tellus/country/transport/growth acceptance");
            data.put("requested_architecture_building",requestedBuilding);data.put("market_front_mode",isMarketResidence()?"native_three_close_fronts_v3":"none");data.put("terrain_mode",tellus?"tellus":"vanilla");data.put("architecture_mode",furnishings?"native_furnishings_1":architecture?"original_3":"legacy");data.put("source",System.getProperty("huntersgates.cityPreviewSource","local"));data.put("seed",seed);data.put("world",folder);data.put("phase",phase);data.put("elapsed_ms",(System.nanoTime()-started)/1_000_000);
            data.put("civilization_mode",civilization?"native_construction_2":"none");
            data.put("market_frontage_policy",architecture?CityMarketFrontagePolicy.POLICY:"none");
            data.put("market_frontage_walk_mode",marketFrontageWalk?"native_three_shop_walks_v1":"none");
            if(initialBinding!=null)data.put("provider_binding",Map.of("provider",initialBinding.provider(),"version",initialBinding.version(),"configuration",initialBinding.configurationHash()));
            if(marketWalkProof!=null)data.put("market_frontage_walk",marketWalkProof);
            if(marketReopenFrontage!=null)data.put("market_frontage_reopen",marketReopenFrontage);
            if("FAILED".equals(status)){
                Throwable cause=error;
                for(int depth=0;cause!=null&&depth<16;depth++,cause=cause.getCause()){
                    if(cause instanceof CityMarketFrontageWalk.FailedWalk failedWalk){data.put("market_frontage_walk_failure",failedWalk.diagnostics());break;}
                }
            }
            data.put("diagnostic_reopen",!diagnosticWorld.isEmpty());
            data.put("native_view_chunks_ready",viewChunksReady());data.put("world_frames",worldFrames);data.put("capture_after",captureAfter);
            var runtime=Runtime.getRuntime();data.put("java_heap",Map.of("used_bytes",runtime.totalMemory()-runtime.freeMemory(),"committed_bytes",runtime.totalMemory(),"maximum_bytes",runtime.maxMemory()));
            if(mc.level!=null){data.putAll(viewCoverage());data.put("missing_view_chunks",missingViewChunks());data.put("native_render_complete",mc.levelRenderer.hasRenderedAllSections());data.put("native_section_statistics",mc.levelRenderer.getSectionStatistics());}
            if(civilization&&mc.getSingleplayerServer()!=null)data.put("native_generation",com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.diagnostics(mc.getSingleplayerServer().overworld()));

            if(mc.player!=null){data.put("actual_yaw",mc.player.getYRot());data.put("actual_pitch",mc.player.getXRot());data.put("creative_flight",mc.player.getAbilities().flying);data.put("native_on_ground",mc.player.onGround());}
            if(viewTarget!=null){
                data.put("requested_yaw",viewYaw);data.put("requested_pitch",viewPitch);data.put("client_at_requested_view",atViewTarget());
                if(mc.player!=null&&mc.level!=null){
                    var requestedBody=mc.player.getBoundingBox().move(viewTarget.subtract(mc.player.position()));
                    data.put("requested_view_native_collision_free",mc.level.noCollision(mc.player,requestedBody));
                    data.put("nearby_view_bodies",mc.level.getEntities(mc.player,requestedBody.inflate(1.5)).stream().limit(16)
                            .map(entity->Map.of("type",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),"position",List.of(entity.getX(),entity.getY(),entity.getZ()))).toList());
                }
            }
            data.put("screen_class",mc.screen==null?"none":mc.screen.getClass().getName());data.put("screen_title",mc.screen==null?"":mc.screen.getTitle().getString());if(mc.player!=null)data.put("actual_player_position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()));if(viewTarget!=null)data.put("requested_player_position",List.of(viewTarget.x,viewTarget.y,viewTarget.z));data.put("updated_utc",Instant.now().toString());data.put("checks",List.copyOf(checks));data.put("frames",List.copyOf(frames));if(error!=null)data.put("error",error.toString());
            if(civilization){
                if(retainReadiness)retainReadinessSample(data);
                data.put("render_readiness_history",readinessHistoryReport());
                if("FAILED".equals(status))data.put("render_failure_threads",readinessFailureThreads==null
                        ?Map.of("schema",1,"status","UNAVAILABLE","omission","failure-time introspection did not produce a snapshot; original exception retained")
                        :readinessFailureThreads);
            }
            Files.writeString(output.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception failed){LogUtils.getLogger().error("Cannot record city preview evidence",failed);}
    }
}
