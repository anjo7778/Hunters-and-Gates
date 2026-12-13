package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.AwakeningSettlementEvents;
import com.huntersandgates.city.infrastructure.AwakeningSettlementPolicy;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.client.settings.CityTerminalScreen;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.HunterClassesScreen;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.SocietyScreen;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.immersion.HunterLicenseCard;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.client.gui.screen.WaystoneSelectionScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.init.SololevelingModItems;
import net.solocraft.util.HunterEvaluationRules;
import net.solocraft.util.HunterEvaluationRules.Phase;
import net.solocraft.util.ItemStackData;
import org.slf4j.Logger;

/**
 * Actual production generation and native interaction in one disposable normal
 * survival world. Observation relocations, funding and a hunger input are
 * explicitly retained; this is component/rendered evidence, not earned survival
 * progression. The baseline never places a facility, evaluator, item or Waystone,
 * marks construction complete, activates a destination by API, or grants a class.
 * Initial awakening and registration use actual native client controls before
 * any controlled input; the later funded component is not a natural hunt.
 * After the twelve baseline frames, a separately reported navigation component
 * declares and restores its own temporary tablet and Gate entity inputs.
 */
public final class RenderedAlpha1SettlementSmoke {
    private static final Logger LOG=LogUtils.getLogger();
    private static final String EVALUATOR_SCREEN="net.solocraft.client.gui.system.HunterEvaluationScreen";
    private static final List<String> FRAMES=List.of("01-creation","02-first-spawn","03-evaluator","04-association",
            "05-shop-before","06-shop-after","07-workshop","08-crafted-equipment","09-native-waystones",
            "10-waystone-arrival","11-food-recovery","12-reopened");
    private static final List<String> REQUIRED=List.of("normal_production_world","unmodified_association_spawn",
            "native_evaluator_opened","native_evaluation_accepted","native_association_view","native_association_registered",
            "native_onboarding_retained","finite_paid_purchases","native_equipment_crafted",
            "native_block_discovery","native_menu_travel","native_food_consumed","same_world_reopened",
            "native_identity_retained","private_gold_unchanged","clean_shutdown");
    private static final long TOTAL_LIMIT=1_200_000_000_000L, STEP_LIMIT=180_000_000_000L;
    private static final int MAX_RELOCATIONS=12,MAX_CHUNK_REQUESTS=12;
    private final Minecraft mc=Minecraft.getInstance();
    private final long seed=Long.getLong("huntersgates.alpha1Seed",AwakeningSettlementPolicy.NEW_WORLD_SEED);
    private final String source=System.getProperty("huntersgates.alpha1Source","");
    private final String run=System.getProperty("huntersgates.alpha1Run","");
    private final Path output;
    private final CityFixtureWatchdog watchdog;
    private final Queue<Step> steps=new ArrayDeque<>();
    private final List<String> passed=new ArrayList<>();
    private final Map<String,Object> screenshots=new LinkedHashMap<>();
    private final Map<String,Object> observed=new ConcurrentHashMap<>();
    private final Map<String,Map<String,Object>> travelGeneration=new ConcurrentHashMap<>();
    private final Map<String,Boolean> attestations=new ConcurrentHashMap<>();
    private final List<Map<String,Object>> inputs=new CopyOnWriteArrayList<>(),transactions=new CopyOnWriteArrayList<>();
    private final Map<String,UUID> stoneIds=new ConcurrentHashMap<>();
    private final Map<String,String> stoneNames=new ConcurrentHashMap<>();
    private volatile InfrastructurePlan plan;
    private volatile List<InfrastructurePlan.Facility> hubs=List.of();
    private volatile InfrastructurePlan.Facility shop,workshop;
    private volatile Vec3 observation;
    private volatile Snapshot saved;
    private volatile Purchase purchase;
    private volatile Xp warpXp;
    private volatile Map<String,Object> onboardingBefore,onboardingEvaluated,onboardingRegistered;
    private volatile Map<String,Integer> onboardingInventory=Map.of();
    private volatile UUID evaluationId;
    private final EnumSet<Phase> evaluationPhases=EnumSet.noneOf(Phase.class);
    private volatile ServerPlayer evaluationActor;
    private volatile RuntimeException evaluationObservationFailure;
    private boolean evaluationObservationActive;
    private long evaluationObservationArmedAt;
    private final Map<Phase,Map<String,Object>> evaluationPhaseFacts=new LinkedHashMap<>();
    private final Consumer<PlayerTickEvent.Post> evaluationTickObserver=this::observeEvaluationTick;
    private final Consumer<ServerStoppingEvent> evaluationStopObserver=event->{
        var actor=evaluationActor;if(actor!=null&&event.getServer()==actor.server)stopEvaluationObservation();
    };
    private final List<Map<String,Object>> blockClientInputs=new ArrayList<>(),blockServerEvents=new ArrayList<>();
    private final Consumer<PlayerInteractEvent.RightClickBlock> blockInteractionObserver=this::observeBlockInteraction;
    private final Consumer<ServerStoppingEvent> blockInteractionStopObserver=event->stopBlockObservation();
    private boolean blockObservationActive;
    private volatile int blockObservationVersion;
    private int publishedBlockObservationVersion;
    private volatile int evaluatedClass,evaluatedRank;
    private volatile int relocations,chunkRequests;
    private volatile String travelWaitKey;
    private UUID playerId;
    private String folder="alpha1-settlements-"+run;
    private Step current;
    private long token,stepStartedAt;
    private int ticks,frames,worldFrames,lastGuiFrame=-1,diagnosticFrames,initialHudStarted=-1,nextTravelReportTick,mealTurnFrame=-1;
    private boolean finished,inTick,creating,reloading,eating,deadlineFrameSaved;
    private String captureName;
    private boolean captureGui;
    private int captureAfter;
    private double privateGold;

    public RenderedAlpha1SettlementSmoke() {
        check(Boolean.getBoolean("huntersgates.alpha1Client"),"Explicit isolated Alpha client property required");
        check(source.matches("[0-9a-f]{40}"),"An exact source commit is required");
        check(seed==AwakeningSettlementPolicy.NEW_WORLD_SEED,"The rendered release fixture requires its production world seed");
        check(UUID.fromString(run).toString().equals(run),"A canonical isolated run id is required");
        Path root=mc.gameDirectory.toPath().toAbsolutePath().normalize();
        check(root.getFileName().toString().equals(run)&&root.getParent().getFileName().toString().equals("alpha1-client"),
                "The fixture must use its unique Alpha client directory");
        try {
            Path marker=root.resolve("alpha1-client.marker");
            check(Files.isRegularFile(marker)&&!Files.isSymbolicLink(marker)&&Files.readString(marker).trim().equals(run),
                    "The disposable directory marker does not match this run");
        } catch(java.io.IOException failure) {throw new IllegalStateException("Cannot verify disposable marker",failure);}
        output=root.resolve("alpha1-client-evidence");
        check(!Files.exists(output.resolve("result.json")),"An earlier result cannot be reused");
        watchdog=new CityFixtureWatchdog(CityFixtureWatchdog.Fixture.ALPHA1,output,System.nanoTime(),TOTAL_LIMIT,STEP_LIMIT);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::frame);
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event)->{
            if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)worldFrames++;
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{
            // Native held-use retries run before ClientTick.Post. Release the consumed
            // meal before that input pass can interact with the framed Waystone.
            if(!finished&&watchdog.active()&&eating&&mc.player!=null&&!mc.player.getMainHandItem().is(Items.BREAD)){
                mc.options.keyUse.setDown(false);eating=false;
            }
            if(mc.screen==null)mc.mouseHandler.releaseMouse();
        });
        schedule();report("running",null);
    }

    private void schedule() {
        waitFor("title ready",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
        action("verify actual native animation resources and cache",()->{
            try { observed.put("native_animation_cache",Alpha1AnimationCacheObservation.observe(mc.getResourceManager())); }
            catch (java.io.IOException error) { throw new IllegalStateException("Cannot observe original native animation resources",error); }
        });
        action("open normal survival creation",()->{
            check(Alpha1Profile.enabled(),"The production Alpha profile is required");
            mc.options.pauseOnLostFocus=false;mc.options.guiScale().set(2);mc.options.renderDistance().set(8);
            mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=false;
            CreateWorldScreen.openFresh(mc,new TitleScreen());
        });
        waitFor("creation ready",()->mc.screen instanceof CreateWorldScreen);
        action("verify safe native seed default",()->check(((CreateWorldScreen)mc.screen).getUiState().getSettings().options().seed()==AwakeningSettlementPolicy.NEW_WORLD_SEED,
                "An untouched Alpha creation screen must default to its supported world seed"));
        action("select actual normal world and survival",()->{
            var state=((CreateWorldScreen)mc.screen).getUiState();state.setName(folder);folder=state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(false);state.setSeed(Long.toString(seed));state.setGenerateStructures(true);state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream().filter(t->t.preset()!=null&&t.preset().is(WorldPresets.NORMAL)).findFirst().orElseThrow());
            check(Files.notExists(mc.getLevelSource().getLevelPath(folder)),"World creation must be fresh");
        });
        action("exercise recoverable unsupported seed choice",()->{
            ((CreateWorldScreen)mc.screen).getUiState().setSeed("3");click(Component.translatable("selectWorld.create").getString());
        });
        waitFor("native setup correction screen ready",()->mc.screen instanceof ConfirmScreen s&&s.getTitle().getString().equals("Alpha 1 world setup"));
        action("apply supported setup before any save creation",()->{
            check(Files.notExists(mc.getLevelSource().getLevelPath(folder)),"Unsupported setup must be stopped before world files exist");click("Use Alpha 1 setup");
        });
        waitFor("corrected native creation screen restored",()->mc.screen instanceof CreateWorldScreen s&&s.getUiState().getSettings().options().seed()==seed);
        action("open release settings tab",()->click("Hunters & Gates"));
        action("verify ordinary Credits selected",()->{
            String label=ModList.get().isLoaded("lightmanscurrency")?"Money: Credits (bank)":"Money: Credits";
            check(widget(label)!=null,"The native new-world control must retain its installed Credits authority: "+label);
        });
        action("open release settings",()->click(PowerSettingsClient.ENTRY_LABEL));
        waitFor("release settings ready",()->mc.screen instanceof HunterClassesScreen s&&s.isCreationDraft());
        action("open settlement settings",()->click(CountryClient.ENTRY_LABEL));
        waitFor("settlement settings ready",()->mc.screen instanceof CountryScreen s&&s.isCreationDraft());
        action("verify implicit compact settlement choice",()->{
            var screen=(CountryScreen)mc.screen;
            check(screen.configDraft().equals(AwakeningSettlementPolicy.newWorldConfig())&&screen.physicalCitiesDraft(),
                    "Alpha new-world settings must select its compact settlements");
            check(widget("Physical cities: Off")==null&&widget("Physical cities: On")==null,
                    "Alpha creation must not offer the deferred vehicle-dependent city profile");
        });
        capture("01-creation",true);
        action("close settlement settings",()->click("Done"));
        action("close release settings",()->click("Done"));
        action("create native survival world",()->{creating=true;click(Component.translatable("selectWorld.create").getString());});
        waitFor("native world joined",this::joined);
        action("retain player identity",()->{playerId=mc.player.getUUID();Alpha1WaystoneObservation.install(source,run,playerId);creating=false;});
        serverAction("attest production world and untouched first spawn",this::beginWorld);
        serverAwait("first real Association and native hub ready",p->ready(p,hubs.getFirst())&&rememberHub(p,hubs.getFirst()));
        waitFor("first spawn synchronized",this::observationReady);
        waitFor("native startup announcements expired",this::initialAnnouncementsExpired);
        capture("02-first-spawn",false);
        walkTo("walk through the real Association doorway",()->hubs.getFirst().entrance().relative(hubs.getFirst().facing().getOpposite(),2));
        serverAction("arm native evaluation phase observation",this::armEvaluationObservation);
        action("interact with genuine evaluator",()->interact(AwakeningSettlementPolicy.evaluatorPosition(hubs.getFirst())));
        waitFor("native evaluator screen opened",()->mc.screen!=null&&mc.screen.getClass().getName().equals(EVALUATOR_SCREEN));
        serverAction("observe native evaluation session without grants",p->{
            var session=evaluation(p).getCompound("Session");
            check(session.hasUUID("Id"),"Native evaluator did not create its authoritative session");
            evaluationPhase(p);
            attest("native_evaluator_opened");
        });
        serverAwait("native evaluation contact phase ready",p->evaluationPhase(p)==Phase.CONTACT);
        waitFor("hold the native evaluator contact chamber",()->{
            if(mc.screen==null||!mc.screen.getClass().getName().equals(EVALUATOR_SCREEN))return false;
            var point=evaluationContactPoint();return mc.screen.mouseClicked(point[0],point[1],0);
        });
        serverAwait("native evaluation reaches its original decision",p->{
            var phase=evaluationPhase(p);assertNoOnboardingProgression(p);
            if(phase!=Phase.DECISION)return false;
            var session=evaluation(p).getCompound("Session");evaluatedClass=session.getInt("Class");evaluatedRank=session.getInt("Rank");
            check(evaluationPhases.containsAll(EnumSet.of(Phase.BOOT,Phase.CONTACT,Phase.SCAN,Phase.CLASS_REVEAL,Phase.RANK_REVEAL,Phase.DECISION)),
                    "The actual evaluator must traverse its original initial phases and timers");
            check(!evaluation(p).getBoolean("InitialComplete")&&!evaluation(p).getBoolean("RewardsApplied")
                    &&variables(p).Classes==0&&variables(p).HunterRank==0,"Unaccepted native evaluation must not commit class, rank or rewards");
            return true;
        });
        action("release completed native evaluator contact",()->{var point=evaluationContactPoint();mc.screen.mouseReleased(point[0],point[1],0);});
        waitFor("native accept-result button ready",()->widget("ACCEPT RESULT")!=null&&widget("ACCEPT RESULT").active);
        action("accept the original native evaluation result",()->click("ACCEPT RESULT"));
        serverAwait("native evaluation committed one original result",p->{
            if(evaluationPhase(p)!=Phase.COMPLETE)return false;
            verifyEvaluationIdentity(p);assertNoOnboardingProgression(p);
            check(snapshot(p).inventory().equals(expectedOnboardingInventory(false)),"Native evaluation must issue only its original unopened starter pack and bound Hunter ID");
            onboardingEvaluated=onboardingState(p);
            observed.put("evaluation",Map.of("session",evaluationId.toString(),"phase",Phase.COMPLETE.ordinal(),
                    "station",position(AwakeningSettlementPolicy.evaluatorPosition(hubs.getFirst())),
                    "acceptance","native contact hold and accepted original result","observed_phases",evaluationPhases.stream().map(Enum::name).toList()));
            attest("native_evaluation_accepted");return true;
        });
        capture("03-evaluator",true);
        waitFor("native close-record button ready",()->widget("CLOSE RECORD")!=null&&widget("CLOSE RECORD").active);
        action("close accepted native evaluation record",()->click("CLOSE RECORD"));
        serverAwait("native evaluation session retired",p->{
            if(evaluation(p).contains("Session"))return false;
            verifyEvaluationIdentity(p);assertNoOnboardingProgression(p);return true;
        });
        waitFor("evaluation screen closed",this::joined);
        walkTo("walk back to the public forecourt",()->hubs.getFirst().entrance());
        action("open actual Association lectern",()->interact(hubs.getFirst().terminal()));
        terminalReady("Association lectern ready",()->hubs.getFirst());
        action("open existing Association view",()->click("Association"));
        waitFor("native scoped Society view ready",()->mc.screen instanceof SocietyScreen s&&!s.pending()&&s.snapshot()!=null&&s.snapshot().healthy());
        action("verify physical Association scope",()->{
            var s=(SocietyScreen)mc.screen;check(s.facility().equals(hubs.getFirst().id()),"Association lost its physical owner scope");
            attest("native_association_view");
        });
        waitFor("native Association register control ready",()->societyActionReady("register","Register"));
        action("register through the actual Association control",()->click("Register"));
        serverAwait("native Association registration committed",p->{
            var registration=SocietyServices.state(p.server).civic().registration(p.getUUID());
            if(registration==null||registration.status()!=CivicState.LicenseStatus.ACTIVE)return false;
            check(registration.player()&&registration.rank().equals(HunterEvaluationRules.rankName(evaluatedRank)),
                    "Association registration must preserve the original evaluated native rank");
            assertNoOnboardingProgression(p);verifyEvaluationIdentity(p);return true;
        });
        waitFor("native Association license control ready",()->societyActionReady("license_card","Collect license"));
        action("collect the actual Association license",()->click("Collect license"));
        serverAwait("native Association license delivered once",p->{
            if(boundLicenseCount(p)==0)return false;
            check(boundLicenseCount(p)==1&&snapshot(p).inventory().equals(expectedOnboardingInventory(true)),
                    "The Association must deliver exactly one original bound license without supplying other items");
            assertNoOnboardingProgression(p);verifyEvaluationIdentity(p);
            check(inputs.isEmpty()&&relocations==0&&chunkRequests==0,"Ordinary generated onboarding must precede every fixture grant or relocation");
            onboardingRegistered=onboardingState(p);
            observed.put("onboarding",Map.of("player",p.getUUID().toString(),"before",onboardingBefore,
                    "after_evaluation",onboardingEvaluated,"after_registration",onboardingRegistered,
                    "method","native evaluator mouse hold and buttons; generated Association row controls",
                    "fixture_inputs_before",0,"relocations_before",0,"explicit_chunk_requests_before",0,"session_retired",!evaluation(p).contains("Session")));
            attest("native_association_registered");return true;
        });
        waitFor("registered Association response ready",()->mc.screen instanceof SocietyScreen s&&!s.pending()&&s.snapshot()!=null&&s.snapshot().healthy());
        capture("04-association",true);
        action("close Society view",()->mc.screen.onClose());
        action("close Association terminal",()->{if(mc.screen!=null)mc.screen.onClose();});
        serverAction("record explicit public test funding",p->{
            Alpha1NaturalJourneyObservation.recordFixtureInput(p,"Rendered component setup: add 1000 public test Credits; this money is not earned progression.");
            long before=WorldCredits.balance(p);check(Long.valueOf(before).equals(onboardingRegistered.get("public_credits")),"The first controlled funding must retain the original onboarding balance");
            check(WorldCredits.usesCredits(p)&&WorldCredits.add(p,1000),"Explicit Credits fixture funding failed");
            inputs.add(Map.of("kind","test_public_funding","amount",1000,"before",before,"after",WorldCredits.balance(p),"earned",false));
            verifyPrivateGold(p);
        });
        visit("shop",()->shop);
        action("open real shop terminal",()->interact(shop.terminal()));terminalReady("shop terminal ready",()->shop);
        action("open shop services",()->click("Services"));
        waitFor("shop services ready",()->terminalSection(CityTerminalNetwork.Section.SERVICES));
        capture("05-shop-before",true);
        buy("bread",Items.BREAD,()->shop);
        capture("06-shop-after",true);
        action("close shop",()->mc.screen.onClose());
        visit("workshop",()->workshop);
        action("open real workshop terminal",()->interact(workshop.terminal()));terminalReady("workshop terminal ready",()->workshop);
        action("open finite workshop materials",()->click("Services"));
        waitFor("workshop materials ready",()->terminalSection(CityTerminalNetwork.Section.SERVICES));
        capture("07-workshop",true);
        buy("iron_ingot",Items.IRON_INGOT,()->workshop);buy("iron_ingot",Items.IRON_INGOT,()->workshop);buy("stick",Items.STICK,()->workshop);
        serverAction("attest four native paid purchases",p->{check(transactions.size()==4,"Four complete paid transactions required");attest("finite_paid_purchases");});
        action("close workshop terminal",()->mc.screen.onClose());
        serverAction("observe actual workshop crafting table",p->{
            var table=craftingTable();check(p.serverLevel().getBlockState(table).is(Blocks.CRAFTING_TABLE),"Generated workshop lacks its real crafting table");
            relocate(p,table.north(),Direction.SOUTH.toYRot(),"native crafting interaction");
        });
        waitFor("crafting observer synchronized",()->clientBlockReady(craftingTable(),"minecraft:crafting_table"));
        action("open native crafting table",()->interact(craftingTable()));
        waitFor("actual crafting menu ready",()->mc.screen instanceof CraftingScreen&&mc.player.containerMenu instanceof CraftingMenu);
        action("place paid ingredients through native slots",()->{
            ingredient(Items.IRON_INGOT,2);ingredient(Items.IRON_INGOT,5);ingredient(Items.STICK,8);
        });
        waitFor("native iron sword recipe available",()->mc.player.containerMenu.getSlot(0).getItem().is(Items.IRON_SWORD));
        action("take native crafted equipment",()->slotClick(0,0,ClickType.QUICK_MOVE));
        serverAwait("native crafting consumed paid materials",p->{
            if(count(p,Items.IRON_SWORD)!=1)return false;
            check(count(p,Items.IRON_INGOT)==0&&count(p,Items.STICK)==0,"Crafted equipment did not consume its paid materials");
            observed.put("equipment",Map.of("item","minecraft:iron_sword","count",1,"source","native 3x3 recipe from purchased finite materials",
                    "native_hunter_drop_progression","not_claimed"));attest("native_equipment_crafted");return true;
        });
        action("close native workbench",()->mc.player.closeContainer());
        waitFor("workbench closed",this::joined);
        action("hold actual crafted equipment",()->select(Items.IRON_SWORD));
        capture("08-crafted-equipment",false);
        visit("first Association discovery",()->hubs.getFirst());
        discover(0);
        visit("second Association discovery",()->hubs.getLast());
        serverAwait("second native hub actually placed",p->rememberHub(p,hubs.getLast()));
        discover(1);
        serverAction("record native zero-cost travel baseline",p->{
            warpXp=Xp.of(p);observed.put("native_warp_cost_policy",Map.of("configuration","production Alpha disables Waystone costs","native_xp_before",warpXp.asMap(),"fixture_xp_grant",0));
            check(hubs.stream().allMatch(f->WaystonesAPI.isWaystoneActivated(p,nativeStone(p,f))),"Both actual block discoveries must be present");
            attest("native_block_discovery");
        });
        waitTicks("native combat and action window clear",220);
        action("open native discovered Waystone menu",()->interact(AwakeningSettlementEvents.hubPosition(hubs.getLast())));
        waitFor("native destination menu ready",()->mc.screen instanceof WaystoneSelectionScreen);
        action("verify actual destination buttons",()->check(widget(stoneNames.get(hubs.getFirst().id()))!=null,"Native menu omitted the previously discovered first hub"));
        capture("09-native-waystones",true);
        action("select discovered first Association",()->click(stoneNames.get(hubs.getFirst().id())));
        serverAwait("native Waystone teleport reached first Association",p->arrived(p,hubs.getFirst(),"first_warp"));
        waitFor("native arrival synchronized",this::observationReady);
        waitFor("view actual first arrival destination",()->arrivalViewReady(hubs.getFirst()));
        capture("10-waystone-arrival",false);
        serverAction("record explicit hunger input",p->{
            check(count(p,Items.BREAD)==1,"The purchased meal must survive native travel");
            Alpha1NaturalJourneyObservation.recordFixtureInput(p,"Rendered component setup: set native hunger to 8 and saturation to zero before actual purchased bread consumption.");
            inputs.add(Map.of("kind","test_hunger_input","before",p.getFoodData().getFoodLevel(),"after",8,"saturation_after",0,"natural_depletion",false));
            p.getFoodData().setFoodLevel(8);p.getFoodData().setSaturation(0);
        });
        waitFor("actual hunger synchronized",()->joined()&&mc.player.getFoodData().getFoodLevel()==8);
        waitFor("native meal use faces clear air",this::mealViewReady);
        action("eat the purchased meal through native item use",()->{
            check(mealViewReady(),"Native meal use lost its unobstructed interaction ray");
            select(Items.BREAD);eating=true;mc.options.keyUse.setDown(true);mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND);
        });
        serverAwait("native food consumption restored hunger",p->{
            if(count(p,Items.BREAD)!=0)return false;
            check(p.getFoodData().getFoodLevel()>8,"Native bread consumption did not restore hunger");
            observed.put("food",Map.of("item","minecraft:bread","paid_quantity",1,"remaining",0,"hunger_after",p.getFoodData().getFoodLevel(),
                    "saturation_after",p.getFoodData().getSaturationLevel(),"input_hunger",8));attest("native_food_consumed");return true;
        });
        action("release native use control",()->mc.options.keyUse.setDown(false));
        capture("11-food-recovery",false);
        serverAction("checkpoint existing owners before native save",p->{
            verifyPrivateGold(p);saved=snapshot(p);observed.put("before_save",saved.asMap());
            check(stoneIds.size()==2&&WaystonesAPI.getActivatedWaystones(p).stream().map(Waystone::getWaystoneUid).toList().containsAll(stoneIds.values()),
                    "Both actual discoveries must be retained before save");
        });
        action("save and close exact native world",()->{reloading=true;disconnect();});
        waitFor("server fully closed before reopen",this::closed);
        action("reopen exact saved native world",()->mc.createWorldOpenFlows().openWorld(folder,()->fail(new IllegalStateException("Native reopen was cancelled"))));
        waitFor("saved native world joined",this::joined);
        serverAction("attest same world and retained authorities",this::reopened);
        waitFor("reopened observer synchronized",()->clientBlockReady(AwakeningSettlementEvents.hubPosition(hubs.getFirst()),"waystones:waystone"));
        action("open retained first Waystone",()->interact(AwakeningSettlementEvents.hubPosition(hubs.getFirst())));
        waitFor("retained native menu ready",()->mc.screen instanceof WaystoneSelectionScreen);
        action("select retained second Association",()->click(stoneNames.get(hubs.getLast().id())));
        serverAwait("native reopen travel reached original second hub",p->arrived(p,hubs.getLast(),"reopened_warp"));
        waitFor("reopened native destination synchronized",this::observationReady);
        serverAction("verify original second native blocks and binding",p->{nativeStone(p,hubs.getLast());attest("native_identity_retained");});
        waitFor("view actual reopened destination",()->arrivalViewReady(hubs.getLast()));
        capture("12-reopened",false);
        action("check exact rendered inventory",()->check(screenshots.keySet().equals(new java.util.LinkedHashSet<>(FRAMES)),"Required rendered frames differ"));
        // A separate declared component follows the original baseline, without
        // changing its twelve frames, inputs, assertions or existing deadlines.
        Alpha1GateNavigationClientProbe.schedule(new Alpha1GateNavigationClientProbe.Host(){
            public void action(String name,Runnable action){RenderedAlpha1SettlementSmoke.this.action(name,action);}
            public void waitFor(String name,BooleanSupplier done){RenderedAlpha1SettlementSmoke.this.waitFor(name,done);}
            public void serverAction(String name,Consumer<ServerPlayer> action){RenderedAlpha1SettlementSmoke.this.serverAction(name,action);}
            public void serverAwait(String name,Function<ServerPlayer,Boolean> done){RenderedAlpha1SettlementSmoke.this.serverAwait(name,done);}
            public void disconnect(){RenderedAlpha1SettlementSmoke.this.disconnect();}
            public boolean closed(){return RenderedAlpha1SettlementSmoke.this.closed();}
            public void reopen(){mc.createWorldOpenFlows().openWorld(folder,()->fail(new IllegalStateException("Navigation reopen was cancelled")));}
            public boolean joined(){return RenderedAlpha1SettlementSmoke.this.joined();}
        },output.resolveSibling("alpha1-navigation-evidence"),source,run,this::fail);
        action("clean native shutdown",this::disconnect);
        waitFor("native server closed cleanly",this::closed);
        action("attest terminal result",()->{attest("clean_shutdown");check(REQUIRED.stream().allMatch(k->Boolean.TRUE.equals(attestations.get(k))),"A required native observation is absent");});
    }

    private void beginWorld(ServerPlayer player) {
        var level=player.serverLevel();
        check(Alpha1Profile.enabled()&&ModernWorldServer.enabled(level)&&level.dimension()==Level.OVERWORLD&&level.getSeed()==seed
                &&level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator,"Production normal Alpha Overworld required");
        check(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!player.getAbilities().instabuild&&!player.hasPermissions(2),
                "Fresh player must use ordinary survival with commands disabled");
        check(CountryServer.data(player.server).state().config().equals(AwakeningSettlementPolicy.newWorldConfig()),"Unexpected compact world geometry");
        plan=InfrastructureServer.planFor(level).orElseThrow();AwakeningSettlementPolicy.validate(plan);
        hubs=plan.facilities().stream().filter(f->f.kind()==FacilityKind.ASSOCIATION).sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        check(hubs.size()==2&&plan.facilities().size()==24,"Expected two complete limited reservations");
        check(WorldCityServer.terrainFor(level).orElseThrow().admittedSiteCount()==2,"Both actual noise-terrain sites must be admitted");
        var first=hubs.getFirst();shop=plan.bySite(first.site()).stream().filter(f->f.kind()==FacilityKind.SHOP).findFirst().orElseThrow();
        workshop=plan.bySite(first.site()).stream().filter(f->f.kind()==FacilityKind.WORKSHOP).findFirst().orElseThrow();
        check(player.blockPosition().distSqr(first.entrance())<=4&&level.getSharedSpawnPos().equals(first.entrance()),
                "Native first player spawn did not reach its admitted Association");
        var expectedCurrency=com.huntersandgates.currency.NewWorldCurrencyHandoff.Choice.CREDITS.authority(ModList.get().isLoaded("lightmanscurrency"));
        check(WorldCredits.usesCredits(player)&&WorldCredits.available(player)
                &&WorldCredits.data(player.server).ledger().backend()==expectedCurrency,
                "Public Credits must retain the selected available authority independently from private System Gold");
        privateGold=variables(player).golds;observation=player.position();
        observed.put("world",Map.of("seed",seed,"preset","minecraft:normal","country_count",1,"country_size",AwakeningSettlementPolicy.COUNTRY_SIZE,"regional_sites",1,
                "plan_fingerprint",plan.fingerprint(),"planned_facilities",plan.facilities().size(),"spawn",position(player.blockPosition()),"commands",false));
        observed.put("original_private_gold",privateGold);attest("normal_production_world");attest("unmodified_association_spawn");
        var state=variables(player);
        check(!NativeHunterAccess.isAwakened(player)&&!state.Player&&state.Classes==0&&state.HunterRank==0&&state.JOB==0
                &&!evaluation(player).getBoolean("InitialComplete")&&!evaluation(player).getBoolean("RewardsApplied")
                &&count(player,SololevelingModItems.HUNTER_ID.get())==0&&boundLicenseCount(player)==0,
                "The generated onboarding route must start with an unevaluated ordinary survival player");
        onboardingInventory=snapshot(player).inventory();onboardingBefore=onboardingState(player);
        check(Boolean.FALSE.equals(onboardingBefore.get("registered")),"A fresh player must register through the actual Association control");
    }

    private static net.minecraft.nbt.CompoundTag evaluation(ServerPlayer player) {
        return player.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
    }
    /** Observe after the native NORMAL-priority owner, independently of rendered
     * client polling. The first real session is bound once; no phase or timer is
     * supplied, advanced or inferred by this observer. */
    private synchronized void armEvaluationObservation(ServerPlayer player) {
        check(player.server.isSameThread()&&player.getUUID().equals(playerId)&&evaluationActor==null
                &&evaluationId==null&&evaluationPhases.isEmpty()&&!evaluation(player).contains("Session"),
                "The original evaluator observer must be armed before its native session exists");
        evaluationActor=player;evaluationObservationArmedAt=player.serverLevel().getGameTime();evaluationObservationActive=true;
        try {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,PlayerTickEvent.Post.class,evaluationTickObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,ServerStoppingEvent.class,evaluationStopObserver);
        } catch(RuntimeException failure) {stopEvaluationObservation();throw failure;}
    }
    private synchronized void observeEvaluationTick(PlayerTickEvent.Post event) {
        if(!evaluationObservationActive||event.getEntity()!=evaluationActor)return;
        if(!watchdog.active()){stopEvaluationObservation();return;}
        try {
            if(evaluationId==null&&!evaluation(evaluationActor).contains("Session"))return;
            evaluationPhase(evaluationActor);
        } catch(RuntimeException failure) {evaluationObservationFailure=failure;stopEvaluationObservation();}
    }
    private synchronized void stopEvaluationObservation() {
        if(!evaluationObservationActive)return;evaluationObservationActive=false;
        NeoForge.EVENT_BUS.unregister(evaluationTickObserver);NeoForge.EVENT_BUS.unregister(evaluationStopObserver);
    }
    private synchronized Phase evaluationPhase(ServerPlayer player) {
        if(evaluationObservationFailure!=null)throw evaluationObservationFailure;
        check(player==evaluationActor&&player.server.isSameThread()&&evaluation(player).contains("Session",Tag.TAG_COMPOUND),
                "Only the original server player owns the observed native evaluator session");
        var session=evaluation(player).getCompound("Session");
        check(session.hasUUID("Id")&&session.contains("Mode",Tag.TAG_INT)
                &&session.getInt("Mode")==HunterEvaluationRules.Mode.INITIAL.ordinal()
                &&session.contains("Phase",Tag.TAG_INT)&&session.getInt("Phase")>=0&&session.getInt("Phase")<Phase.values().length
                &&session.contains("PhaseStarted",Tag.TAG_LONG)&&session.contains("PhaseDuration",Tag.TAG_INT)&&session.contains("Deadline",Tag.TAG_LONG),
                "Original initial evaluator phase and timer fields are required");
        if(evaluationId==null){check(evaluationObservationActive,"The original evaluator observer is not armed");evaluationId=session.getUUID("Id");}
        check(session.hasUUID("Id")&&session.getUUID("Id").equals(evaluationId)
                &&session.getInt("Mode")==HunterEvaluationRules.Mode.INITIAL.ordinal(),"Original initial evaluator session changed");
        var phase=Phase.fromId(session.getInt("Phase"));
        if(evaluationObservationActive&&evaluationPhases.add(phase)){
            evaluationPhaseFacts.put(phase,Map.of("phase",phase.name(),"world_tick",player.serverLevel().getGameTime(),
                    "player_ticks",player.tickCount,"phase_started",session.getLong("PhaseStarted"),
                    "phase_duration",session.getInt("PhaseDuration"),"deadline",session.getLong("Deadline")));
            observed.put("evaluation_phase_observation",Map.of("scope","original_native_phase_observations_only",
                    "actor",player.getStringUUID(),"session",evaluationId.toString(),"mode",HunterEvaluationRules.Mode.INITIAL.name(),
                    "armed_at",evaluationObservationArmedAt,"first_observed_phases",List.copyOf(evaluationPhaseFacts.values())));
        }
        if(phase==Phase.COMPLETE)stopEvaluationObservation();return phase;
    }
    private double[] evaluationContactPoint() {
        check(mc.screen!=null&&mc.screen.getClass().getName().equals(EVALUATOR_SCREEN),"Original evaluator screen required for contact");
        var transform=net.solocraft.client.gui.ResponsiveGuiScale.fit(mc.screen.width,mc.screen.height,346,326);
        // SLR 1.3.3 uses a 340x320 panel, with chamber y=panelY+62..198.
        return new double[]{transform.screenX((mc.screen.width-340)/2+170),transform.screenY((mc.screen.height-320)/2+130)};
    }
    private boolean societyActionReady(String verb,String label) {
        if(!(mc.screen instanceof SocietyScreen screen)||screen.pending()||screen.snapshot()==null||!screen.snapshot().healthy()
                ||!screen.facility().equals(hubs.getFirst().id()))return false;
        return screen.snapshot().rows().stream().anyMatch(row->row.id().equals("license")
                &&row.actions().stream().anyMatch(a->a.verb().equals(verb)&&a.label().equals(label)))
                &&widget(label)!=null&&widget(label).active&&widget(label).getX()>0&&widget(label).getY()>0;
    }
    private Map<String,Object> onboardingState(ServerPlayer player) {
        var state=variables(player);var registration=SocietyServices.state(player.server).civic().registration(player.getUUID());
        boolean registered=registration!=null&&registration.status()==CivicState.LicenseStatus.ACTIVE;
        var result=new LinkedHashMap<String,Object>();
        result.put("native_class",(int)state.Classes);result.put("native_rank",(int)state.HunterRank);
        result.put("level",state.Level);result.put("xp",state.Xp);result.put("private_gold",state.golds);
        result.put("public_credits",WorldCredits.balance(player));result.put("native_xp",Xp.of(player).asMap());
        result.put("system",state.Player);result.put("job",state.JOB);
        result.put("initial_complete",evaluation(player).getBoolean("InitialComplete"));result.put("rewards_applied",evaluation(player).getBoolean("RewardsApplied"));
        result.put("hunter_id_count",count(player,SololevelingModItems.HUNTER_ID.get()));result.put("hunter_id_holder",nativeIdHolder(player));
        result.put("license_count",boundLicenseCount(player));result.put("license_holder",boundLicenseCount(player)==0?"":player.getUUID().toString());
        result.put("registered",registered);result.put("registered_rank",registered?registration.rank():"");
        result.put("inventory",snapshot(player).inventory());return Map.copyOf(result);
    }
    private void assertNoOnboardingProgression(ServerPlayer player) {
        var state=onboardingState(player);
        for(String key:List.of("level","xp","private_gold","public_credits","native_xp"))
            check(state.get(key).equals(onboardingBefore.get(key)),"Native onboarding changed unearned "+key);
        check(Boolean.FALSE.equals(state.get("system"))&&variables(player).JOB==0
                &&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!player.hasPermissions(2),
                "Native evaluation/registration must not grant System, a job or administrative access");
    }
    private static int boundLicenseCount(ServerPlayer player) {
        return player.getInventory().items.stream().filter(stack->player.getUUID().equals(HunterLicenseCard.holder(stack)))
                .mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
    }
    private static String nativeIdHolder(ServerPlayer player) {
        var card=player.getInventory().items.stream().filter(stack->stack.is(SololevelingModItems.HUNTER_ID.get())).findFirst();
        if(card.isEmpty())return "";
        var data=ItemStackData.copy(card.get());return data.hasUUID("EvaluationOwner")?data.getUUID("EvaluationOwner").toString():"";
    }
    private void verifyEvaluationIdentity(ServerPlayer player) {
        var state=variables(player);
        check(evaluatedClass>=1&&evaluatedClass<=6&&evaluatedRank>=1&&evaluatedRank<=6
                &&state.Classes==evaluatedClass&&state.HunterRank==evaluatedRank&&NativeHunterAccess.isAwakened(player)
                &&HunterClassAccess.role(player).isPresent()&&evaluation(player).getBoolean("InitialComplete")
                &&evaluation(player).getBoolean("RewardsApplied")&&count(player,SololevelingModItems.HUNTER_ID.get())==1
                &&player.getUUID().toString().equals(nativeIdHolder(player)),"Original accepted class, rank and single bound native Hunter ID must be retained");
    }
    private Map<String,Integer> expectedOnboardingInventory(boolean license) {
        var expected=new TreeMap<>(onboardingInventory);expected.merge(BuiltInRegistries.ITEM.getKey(SololevelingModItems.HUNTER_ID.get()).toString(),1,Integer::sum);
        Item pack=switch(evaluatedClass){case 2->SololevelingModItems.MAGE_STARTERPACK.get();case 3->SololevelingModItems.FIGHTER_STARTERPACK.get();
            case 4->SololevelingModItems.TANKER_STARTERPACK.get();case 5->SololevelingModItems.HEALER_STARTERPACK.get();
            case 6->SololevelingModItems.RANGER_STARTERPACK.get();default->null;};
        if(pack!=null)expected.merge(BuiltInRegistries.ITEM.getKey(pack).toString(),1,Integer::sum);
        if(license)expected.merge(BuiltInRegistries.ITEM.getKey(com.huntersandgates.immersion.ImmersionItems.HUNTER_LICENSE.get()).toString(),1,Integer::sum);
        return Map.copyOf(expected);
    }

    private boolean ready(ServerPlayer player,InfrastructurePlan.Facility facility) {
        if(!InfrastructureServer.isReady(player.serverLevel(),facility.id()))return false;
        var level=player.serverLevel();
        check(level.hasChunkAt(facility.terminal())&&level.getBlockState(facility.terminal()).is(Blocks.LECTERN),"A loaded service needs its real generated counter");
        if(facility.kind()==FacilityKind.ASSOCIATION)check(level.getBlockState(AwakeningSettlementPolicy.evaluatorPosition(facility))
                .is(net.solocraft.init.SololevelingModBlocks.HUNTER_RANK_EVALUATOR.get()),"Association has no native evaluator");
        observed.put("facility_"+facility.id(),Map.of("kind",facility.kind().name(),"terminal",position(facility.terminal()),
                "entrance",position(facility.entrance()),"construction_complete",true,"native_counter",true));return true;
    }

    private boolean rememberHub(ServerPlayer player,InfrastructurePlan.Facility facility) {
        var id=InfrastructureServer.checkpointFor(player.serverLevel()).orElseThrow().waystone(facility.id());if(id.isEmpty())return false;
        UUID previous=stoneIds.putIfAbsent(facility.id(),id.get());check(previous==null||previous.equals(id.get()),"Native hub identity was replaced");
        var nativeStone=nativeStone(player,facility);stoneNames.put(facility.id(),nativeStone.getEffectiveName().getString());return true;
    }

    private Waystone nativeStone(ServerPlayer player,InfrastructurePlan.Facility facility) {
        UUID bound=InfrastructureServer.checkpointFor(player.serverLevel()).orElseThrow().waystone(facility.id()).orElseThrow();
        check(bound.equals(stoneIds.get(facility.id())),"Saved hub binding differs from its original native identity");
        var stone=WaystonesAPI.getWaystone(player.server,bound).orElseThrow();
        var level=player.serverLevel();var base=AwakeningSettlementEvents.hubPosition(facility);var anchor=stone.getPos();
        var lower=level.getBlockState(base);var upper=level.getBlockState(base.above());
        var lowerStone=WaystonesAPI.getWaystoneAt(level,base).orElseThrow(()->new IllegalStateException("Native lower Waystone block entity is absent"));
        var upperStone=WaystonesAPI.getWaystoneAt(level,base.above()).orElseThrow(()->new IllegalStateException("Native upper Waystone block entity is absent"));
        UUID owner=AwakeningSettlementEvents.hubOwner(plan,facility);
        String lowerBlock=BuiltInRegistries.BLOCK.getKey(lower.getBlock()).toString(),upperBlock=BuiltInRegistries.BLOCK.getKey(upper.getBlock()).toString();
        observed.put("native_hub_"+facility.id(),Map.ofEntries(
                Map.entry("native_id",stone.getWaystoneUid().toString()),Map.entry("lower_native_id",lowerStone.getWaystoneUid().toString()),Map.entry("upper_native_id",upperStone.getWaystoneUid().toString()),
                Map.entry("owner",String.valueOf(stone.getOwnerUid())),Map.entry("lower_owner",String.valueOf(lowerStone.getOwnerUid())),Map.entry("upper_owner",String.valueOf(upperStone.getOwnerUid())),Map.entry("expected_owner",owner.toString()),
                Map.entry("dimension",stone.getDimension().location().toString()),Map.entry("base",position(base)),Map.entry("anchor",position(anchor)),
                Map.entry("lower_block",lowerBlock),Map.entry("upper_block",upperBlock),
                Map.entry("lower_half",lower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)?lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF).getSerializedName():"absent"),
                Map.entry("upper_half",upper.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)?upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF).getSerializedName():"absent")));
        check(stone.isValid()&&!stone.isTransient()&&WaystoneTypes.WAYSTONE.equals(stone.getWaystoneType())&&Level.OVERWORLD.equals(stone.getDimension()),
                "Native hub is not an ordinary registered Overworld Waystone");
        check(bound.equals(stone.getWaystoneUid())&&lowerStone.isValid()&&upperStone.isValid()
                &&bound.equals(lowerStone.getWaystoneUid())&&bound.equals(upperStone.getWaystoneUid()),"Native block halves and registry UUID disagree");
        check(lowerBlock.equals("waystones:waystone")&&lowerBlock.equals(upperBlock)
                &&lower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)&&upper.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                &&lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.LOWER
                &&upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.UPPER,"Native hub lost its exact two physical halves");
        // Native Waystones 21.1.48 sets the shared row's position from each half's onLoad.
        // Retain that representation and verify its actual pair without rewriting coordinates.
        check(anchor.equals(base)||anchor.equals(base.above()),"Native hub registry anchor left its admitted physical pair");
        check(owner.equals(stone.getOwnerUid())&&owner.equals(lowerStone.getOwnerUid())&&owner.equals(upperStone.getOwnerUid()),
                "Native hub owner differs from its original admitted facility");
        return stone;
    }

    private void visit(String label,java.util.function.Supplier<InfrastructurePlan.Facility> facility) {
        // Prepare the single counted request before waiting for the matching client
        // column. The workshop is seven chunks east and four north of the shop.
        // Keep both checks inside the same step, with no extra observation move.
        class Landing implements BooleanSupplier {
            CompletableFuture<Boolean> prepared;
            int nextReport;
            @Override public boolean getAsBoolean() {
                var destination=facility.get();
                if(destination.kind()!=FacilityKind.WORKSHOP)return true;
                if(!joined())return false;
                if(prepared==null){
                    var server=mc.getSingleplayerServer();
                    prepared=server.submit(()->{
                        var player=server.getPlayerList().getPlayer(playerId);
                        check(player!=null&&player.isAlive(),"No live observer for workshop preparation");
                        var feet=destination.entrance();
                        requestColumn(player,feet);
                        var level=player.serverLevel();
                        LOG.info("Workshop server landing at {} floor={} feet={} head={} ready={} view={}",
                                feet,level.getBlockState(feet.below()),level.getBlockState(feet),
                                level.getBlockState(feet.above()),InfrastructureServer.isReady(level,destination.id()),
                                server.getPlayerList().getViewDistance());
                        return true;
                    });
                    return false;
                }
                if(!prepared.isDone()||!prepared.join())return false;
                if(observedLanding(destination))return true;
                if(ticks>=nextReport){
                    nextReport=ticks+200;
                    var feet=destination.entrance();
                    boolean loaded=mc.level.hasChunkAt(feet);
                    LOG.info("Workshop client landing at {} from {} loaded={} floor={} feet={} head={}",
                            feet,mc.player.blockPosition(),loaded,loaded?mc.level.getBlockState(feet.below()):null,
                            loaded?mc.level.getBlockState(feet):null,loaded?mc.level.getBlockState(feet.above()):null);
                }
                return false;
            }
        }
        serverAwait("relocate observation to "+label,new Landing(),p->{
            var destination=facility.get();
            if(destination.kind()==FacilityKind.WORKSHOP){
                if(!p.serverLevel().hasChunkAt(destination.entrance())
                        ||!InfrastructureServer.isReady(p.serverLevel(),destination.id()))return false;
                relocatePrepared(p,destination.entrance(),destination.facing().getOpposite().toYRot(),label);
            }else relocate(p,destination.entrance(),destination.facing().getOpposite().toYRot(),label);
            return true;
        });
        serverAwait(label+" genuine service ready",p->ready(p,facility.get()));
        waitFor(label+" client synchronized",()->clientBlockReady(facility.get().terminal(),"minecraft:lectern"));
    }
    // The seed-9 workshop entrance is already within the shop's render radius.
    // A synchronous server chunk request alone cannot establish client footing.
    // Wait inside the existing relocation deadline. Distant hubs must still
    // stream normally from their own observation positions.
    private boolean observedLanding(InfrastructurePlan.Facility destination) {
        if(destination.kind()!=FacilityKind.WORKSHOP)return true;
        var feet=destination.entrance();
        if(!joined()||!mc.level.hasChunkAt(feet))return false;
        var floor=feet.below();
        return mc.level.getBlockState(floor).isFaceSturdy(mc.level,floor,Direction.UP)
                &&mc.level.getBlockState(feet).getCollisionShape(mc.level,feet).isEmpty()
                &&mc.level.getBlockState(feet.above()).getCollisionShape(mc.level,feet.above()).isEmpty()
                &&mc.level.getFluidState(feet).isEmpty()&&mc.level.getFluidState(feet.above()).isEmpty();
    }
    private void walkTo(String label,java.util.function.Supplier<BlockPos> target) {
        class Walk implements BooleanSupplier {
            Vec3 goal;
            @Override public boolean getAsBoolean() {
                if(!joined()){mc.options.keyUp.setDown(false);return false;}
                if(goal==null){goal=Vec3.atBottomCenterOf(target.get());check(mc.player.position().distanceToSqr(goal)<=64,"Native walking target is not local");}
                double dx=goal.x-mc.player.getX(),dz=goal.z-mc.player.getZ();
                if(dx*dx+dz*dz<=.04&&Math.abs(goal.y-mc.player.getY())<1){mc.options.keyUp.setDown(false);return true;}
                mc.player.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90));mc.player.setXRot(0);mc.options.keyUp.setDown(true);return false;
            }
        }
        waitFor(label,new Walk());
        serverAwait(label+" authoritative position",p->{if(p.position().distanceToSqr(Vec3.atBottomCenterOf(target.get()))>1)return false;observation=p.position();return true;});
    }
    private void requestColumn(ServerPlayer player,BlockPos at) {
        check(chunkRequests==relocations&&++chunkRequests<=MAX_CHUNK_REQUESTS,"Duplicate observation request");
        player.serverLevel().getChunkAt(at);
    }
    private void relocate(ServerPlayer player,BlockPos at,float yaw,String reason) {
        requestColumn(player,at);
        relocatePrepared(player,at,yaw,reason);
    }
    private void relocatePrepared(ServerPlayer player,BlockPos at,float yaw,String reason) {
        Alpha1NaturalJourneyObservation.recordFixtureInput(player,"Rendered component observation relocation to "+at.toShortString()+" for "+reason+"; natural exploration is not claimed.");
        check(++relocations<=MAX_RELOCATIONS&&chunkRequests==relocations,"Bounded observation budget exceeded");
        var level=player.serverLevel();
        check(level.hasChunkAt(at),"Prepared observation column unloaded at "+at);
        check(level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)
                &&level.getBlockState(at).getCollisionShape(level,at).isEmpty()&&level.getBlockState(at.above()).getCollisionShape(level,at.above()).isEmpty()
                &&level.getFluidState(at).isEmpty()&&level.getFluidState(at.above()).isEmpty(),"No genuine safe observation floor at "+at);
        inputs.add(Map.of("kind","test_observation_relocation","reason",reason,"from",position(player.blockPosition()),"to",position(at),"natural_exploration",false));
        player.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()+.5,yaw,12);player.fallDistance=0;observation=player.position();
    }
    private void discover(int index) {
        waitFor("native hub "+index+" client block synchronized",()->clientBlockReady(AwakeningSettlementEvents.hubPosition(hubs.get(index)),"waystones:waystone"));
        action("discover native hub "+index+" by block interaction",()->interact(AwakeningSettlementEvents.hubPosition(hubs.get(index))));
        serverAwait("native hub "+index+" activation recorded",p->{
            var stone=nativeStone(p,hubs.get(index));if(!WaystonesAPI.isWaystoneActivated(p,stone))return false;
            observed.put("discovery_"+index,Map.of("facility",hubs.get(index).id(),"native_id",stone.getWaystoneUid().toString(),
                    "method","native client useItemOn block interaction","api_activation",false));return true;
        });
    }
    private boolean arrived(ServerPlayer player,InfrastructurePlan.Facility destination,String key) {
        travelWaitKey=key;
        observeTravelGeneration(player,destination,key);
        Alpha1WaystoneObservation.requireNoTerminalRefusal(player,
                stoneIds.get((key.equals("first_warp")?hubs.getLast():hubs.getFirst()).id()),stoneIds.get(destination.id()));
        if(player.serverLevel().dimension()!=Level.OVERWORLD||player.position().distanceToSqr(Vec3.atBottomCenterOf(AwakeningSettlementEvents.hubPosition(destination)))>16)return false;
        // A native destination can initially be one block above its safe floor.
        // Observe the actual settled arrival; do not freeze the camera witness
        // at the provider's transient airborne position or move the player.
        var floor=player.blockPosition().below();
        if(!player.onGround()||!player.serverLevel().getBlockState(floor).isFaceSturdy(player.serverLevel(),floor,Direction.UP))return false;
        check(warpXp!=null&&warpXp.equals(Xp.of(player)),"Production Alpha Waystone travel charged or changed native experience");
        nativeStone(player,destination);observation=player.position();
        observed.put(key,Map.of("native_id",stoneIds.get(destination.id()).toString(),"position",position(player.blockPosition()),"experience_level",player.experienceLevel,
                "experience_unchanged",true,"method","native discovered Waystone menu"));attest("native_menu_travel");travelWaitKey=null;return true;
    }

    /** Diagnose an actual native wait without admitting chunks or changing either generation owner. */
    private void observeTravelGeneration(ServerPlayer player,InfrastructurePlan.Facility destination,String key) {
        check(key.equals("first_warp")||key.equals("reopened_warp"),"Unknown bounded native travel observation");
        var level=player.serverLevel();long now=level.getGameTime();var previous=travelGeneration.get(key);
        if(previous!=null&&now-((Number)previous.get("server_game_time")).longValue()<20)return;
        BlockPos target=AwakeningSettlementEvents.hubPosition(destination);
        var columns=new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        columns.add(new net.minecraft.world.level.ChunkPos(target));
        for(var direction:Direction.Plane.HORIZONTAL)columns.add(new net.minecraft.world.level.ChunkPos(target.relative(direction)));
        var loaded=columns.stream().map(pos->Map.of("x",pos.x,"z",pos.z,
                "native_full_loaded",level.getChunkSource().getChunkNow(pos.x,pos.z)!=null)).toList();
        travelGeneration.put(key,Map.of("server_game_time",now,"player_position",position(player.blockPosition()),
                "dimension",level.dimension().location().toString(),"destination",position(target),
                "destination_loaded",level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4)!=null,
                "destination_ticket_present",level.hasChunkAt(target),"expected_destination_columns",loaded,
                "city_generation",CityGenerationCoordinator.diagnostics(level),"modern_features",ModernFeatureCoordinator.diagnostics(level)));
    }
    private Map<String,Object> travelDiagnostics() {
        return Map.of("status","diagnostic_only","provider",Alpha1WaystoneObservation.snapshot(),"generation",Map.copyOf(travelGeneration));
    }

    private void buy(String good,Item item,java.util.function.Supplier<InfrastructurePlan.Facility> facility) {
        serverAwait("finite "+good+" offer ready",p->CityLifeService.shopOffers(p.server,facility.get().id()).stream().anyMatch(o->o.id().equals(good)&&o.available()>0));
        serverAction("record "+good+" transaction before click",p->{
            var offer=CityLifeService.shopOffers(p.server,facility.get().id()).stream().filter(o->o.id().equals(good)).findFirst().orElseThrow();
            purchase=new Purchase(facility.get().id(),good,offer.price(),offer.available(),WorldCredits.balance(p),count(p,item));
        });
        terminalAction("click native "+good+" purchase","shop_buy",good);
        serverAwait("native "+good+" purchase settled",p->{
            if(count(p,item)==purchase.inventory())return false;
            var offer=CityLifeService.shopOffers(p.server,purchase.facility()).stream().filter(o->o.id().equals(good)).findFirst().orElseThrow();
            check(count(p,item)==purchase.inventory()+1&&WorldCredits.balance(p)==purchase.wallet()-purchase.price()
                    &&offer.available()==purchase.stock()-1,"Finite purchase changed the wrong inventory, stock or wallet amount");
            verifyPrivateGold(p);transactions.add(Map.of("facility",purchase.facility(),"item",BuiltInRegistries.ITEM.getKey(item).toString(),"quantity",1,
                    "price",purchase.price(),"stock_before",purchase.stock(),"stock_after",offer.available(),"wallet_before",purchase.wallet(),"wallet_after",WorldCredits.balance(p)));
            return true;
        });
        waitFor("purchase response visible",()->terminalSection(CityTerminalNetwork.Section.SERVICES)&&widget("Refresh")!=null&&widget("Refresh").active);
    }

    private void terminalAction(String name,String verb,String target) {
        class Click implements BooleanSupplier {
            int last=-20,pages;
            @Override public boolean getAsBoolean() {
                if(ticks-last<8||!(mc.screen instanceof CityTerminalScreen screen)||widget("Refresh")==null||!widget("Refresh").active)return false;
                int height=Math.min(600,screen.height-20),top=(screen.height-height)/2;
                int visible=Math.min(screen.snapshot().rows().size(),Math.max(1,(height-144)/76));
                int rowHeight=Math.max(72,(height-144)/Math.max(1,visible));
                for(int row=0;row<visible;row++)for(var action:screen.snapshot().rows().get(row).actions())if(action.verb().equals(verb)&&action.target().equals(target)) {
                    int y=top+94+row*rowHeight+rowHeight-24;
                    var button=widgets(screen.children()).stream().filter(w->w.visible&&w.active&&w.getY()==y&&w.getMessage().getString().equals(action.label())).findFirst().orElseThrow();
                    click(button);return true;
                }
                check(++pages<=16,"Advertised action not present in bounded native service pages: "+target);
                click("Next");last=ticks;return false;
            }
        }
        waitFor(name,new Click());
    }
    private void terminalReady(String name,java.util.function.Supplier<InfrastructurePlan.Facility> facility) {
        waitFor(name,()->mc.screen instanceof CityTerminalScreen s&&s.snapshot().facility().equals(facility.get().id()));
    }
    private boolean terminalSection(CityTerminalNetwork.Section section) {
        return mc.screen instanceof CityTerminalScreen s&&s.snapshot().section()==section;
    }

    private BlockPos craftingTable(){return new BlockPos(workshop.footprint().minX()+9,workshop.groundY()+1,workshop.footprint().maxZ()-4);}
    private void ingredient(Item item,int target) {
        var menu=mc.player.containerMenu;int from=-1;
        for(int index=10;index<menu.slots.size();index++)if(menu.getSlot(index).getItem().is(item)){from=index;break;}
        check(from>=0&&menu.getCarried().isEmpty(),"Paid crafting ingredient absent");
        slotClick(from,0,ClickType.PICKUP);slotClick(target,1,ClickType.PICKUP);
        if(!menu.getCarried().isEmpty())slotClick(from,0,ClickType.PICKUP);
    }
    private void slotClick(int slot,int button,ClickType type) {
        mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId,slot,button,type,mc.player);
    }
    private void select(Item item) {
        check(joined(),"Native item selection requires the actual world");int index=-1;
        for(int i=0;i<36;i++)if(mc.player.getInventory().getItem(i).is(item)){index=i;break;}
        check(index>=0,"Native owned item missing: "+BuiltInRegistries.ITEM.getKey(item));
        if(index<9)mc.player.getInventory().selected=index;
        else {slotClick(index,0,ClickType.SWAP);mc.player.getInventory().selected=0;}
    }
    private void interact(BlockPos at) {
        check(joined()&&mc.gameMode!=null,"Native interaction requires the actual world");
        Vec3 eye=mc.player.getEyePosition();
        // The native evaluator's outline reaches outside its owning block. A
        // ray ending in that external part may never visit the owning voxel.
        // Aim only at genuine outline portions inside the owner and let the
        // actual world ray choose whether any of them is visibly reachable.
        var cell=new AABB(0,0,0,1,1,1);
        var points=mc.level.getBlockState(at).getShape(mc.level,at).toAabbs().stream()
                .filter(b->b.intersects(cell)).map(b->b.intersect(cell).getCenter().add(at.getX(),at.getY(),at.getZ()))
                .distinct().sorted(Comparator.comparingDouble(eye::distanceToSqr)).toList();
        check(!points.isEmpty(),"Native interaction block has no physical outline in its owning voxel: "+at+", state="+mc.level.getBlockState(at));
        BlockHitResult hit=null;Vec3 point=null;var refused=new ArrayList<String>();
        for(var candidate:points) {
            if(eye.distanceToSqr(candidate)>4.5*4.5)continue;
            var traced=mc.level.clip(new ClipContext(eye,candidate,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
            if(traced.getType()==HitResult.Type.BLOCK&&traced.getBlockPos().equals(at)) {
                hit=traced;point=candidate;break;
            }
            if(refused.size()<8)refused.add(traced.getType()+" at "+traced.getBlockPos());
        }
        check(hit!=null,"No unobstructed native interaction ray within ordinary survival reach: target="+at+", eye="+eye+", observed="+refused);
        check(eye.distanceToSqr(hit.getLocation())<=4.5*4.5,"Actual native interaction hit exceeds ordinary survival reach");
        LOG.info("Alpha 1 native block interaction: target={}, eye={}, aim={}, hit={}, rejected={}",at,eye,point,hit.getLocation(),refused);
        Vec3 aim=point.subtract(eye);mc.player.setYRot((float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.sqrt(aim.x*aim.x+aim.z*aim.z))));
        armBlockObservation();
        var result=mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);
        observeClientBlockInput(at,eye,hit,result);
        check(result.consumesAction()||result==net.minecraft.world.InteractionResult.PASS,"Native client rejected block interaction");
    }

    /** Bounded original-input diagnostics only. Neither event is canceled or
     * retried here; a missing server event remains distinct from a refusal. */
    private synchronized void armBlockObservation() {
        if(blockObservationActive)return;blockObservationActive=true;
        try {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,PlayerInteractEvent.RightClickBlock.class,blockInteractionObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,ServerStoppingEvent.class,blockInteractionStopObserver);
        } catch(RuntimeException failure) {stopBlockObservation();throw failure;}
    }
    private synchronized void stopBlockObservation() {
        if(!blockObservationActive)return;blockObservationActive=false;
        NeoForge.EVENT_BUS.unregister(blockInteractionObserver);NeoForge.EVENT_BUS.unregister(blockInteractionStopObserver);
    }
    private synchronized void observeClientBlockInput(BlockPos at,Vec3 eye,BlockHitResult hit,net.minecraft.world.InteractionResult result) {
        if(blockClientInputs.size()>=32)return;
        blockClientInputs.add(Map.of("ordinal",blockClientInputs.size()+1,"client_tick",ticks,"block",position(at),
                "eye",List.of(eye.x,eye.y,eye.z),"hit",List.of(hit.getLocation().x,hit.getLocation().y,hit.getLocation().z),
                "face",hit.getDirection().name(),"native_result",result.name()));
        observed.put("native_block_client_inputs",List.copyOf(blockClientInputs));
        blockObservationVersion++;
    }
    private synchronized void observeBlockInteraction(PlayerInteractEvent.RightClickBlock event) {
        if(!blockObservationActive)return;
        if(!watchdog.active()){stopBlockObservation();return;}
        if(!(event.getEntity() instanceof ServerPlayer player)||!player.getUUID().equals(playerId)||!player.server.isSameThread()
                ||blockServerEvents.size()>=32)return;
        var at=event.getPos();var row=new LinkedHashMap<String,Object>();
        row.put("ordinal",blockServerEvents.size()+1);row.put("native_tick",player.server.getTickCount());
        row.put("dimension",player.level().dimension().location().toString());row.put("block",position(at));
        row.put("player_position",List.of(player.getX(),player.getY(),player.getZ()));
        row.put("hand",event.getHand().name());row.put("canceled_at_observer",event.isCanceled());
        row.put("cancellation_result_at_observer",event.getCancellationResult().name());
        row.put("use_block_at_observer",event.getUseBlock().name());row.put("use_item_at_observer",event.getUseItem().name());
        boolean loaded=player.serverLevel().getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)!=null;
        row.put("chunk_already_loaded",loaded);
        if(loaded)row.put("native_block",BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(at).getBlock()).toString());
        var originalPlan=plan;
        row.put("original_plan_facility",originalPlan==null?"unobserved":originalPlan.at(at.getX(),at.getY(),at.getZ()).map(InfrastructurePlan.Facility::id).orElse("outside"));
        blockServerEvents.add(Map.copyOf(row));observed.put("native_block_server_events",List.copyOf(blockServerEvents));
        blockObservationVersion++;
    }

    private void reopened(ServerPlayer player) {
        check(player.getUUID().equals(playerId)&&player.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().equals(folder),
                "Reopen did not restore the same world and player");
        var current=InfrastructureServer.planFor(player.serverLevel()).orElseThrow();check(current.fingerprint().equals(plan.fingerprint()),"Settlement geometry changed on reopen");
        var after=snapshot(player);check(after.wallet()==saved.wallet()&&after.inventory().equals(saved.inventory())&&after.nativeStacks().equals(saved.nativeStacks())&&after.food()==saved.food()
                &&Float.compare(after.saturation(),saved.saturation())==0&&after.xpLevel()==saved.xpLevel()
                &&after.xpTotal()==saved.xpTotal()&&Float.compare(after.xpProgress(),saved.xpProgress())==0,
                "Wallet, native item components, food or XP state did not survive native save/reopen");
        for(var hub:hubs){
            UUID stored=InfrastructureServer.checkpointFor(player.serverLevel()).orElseThrow().waystone(hub.id()).orElseThrow();
            var stone=WaystonesAPI.getWaystone(player.server,stored).orElseThrow();
            check(stored.equals(stoneIds.get(hub.id()))&&AwakeningSettlementEvents.hubOwner(plan,hub).equals(stone.getOwnerUid())
                    &&WaystonesAPI.isWaystoneActivated(player,stone),"Original native identity or discovered access changed on reopen");
        }
        nativeStone(player,hubs.getFirst());verifyPrivateGold(player);observation=player.position();observed.put("after_reopen",after.asMap());
        observed.put("reopen_native_item_components_equal",true);
        verifyEvaluationIdentity(player);var reopenedOnboarding=onboardingState(player);
        for(String key:List.of("native_class","native_rank","level","xp","system","job","initial_complete","rewards_applied",
                "hunter_id_count","hunter_id_holder","license_count","license_holder","registered","registered_rank"))
            check(reopenedOnboarding.get(key).equals(onboardingRegistered.get(key)),"Native onboarding identity changed on reopen: "+key);
        check(!evaluation(player).contains("Session"),"Accepted evaluator session returned after same-world reopen");
        observed.put("reopen_onboarding_identity_equal",true);attest("native_onboarding_retained");
        warpXp=Xp.of(player);
        attest("same_world_reopened");
    }
    private Snapshot snapshot(ServerPlayer player) {
        Map<String,Integer> inventory=new TreeMap<>();
        var nativeStacks=new ArrayList<net.minecraft.nbt.Tag>();
        for(int i=0;i<player.getInventory().getContainerSize();i++){
            var stack=player.getInventory().getItem(i);if(!stack.isEmpty())inventory.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),Integer::sum);
            nativeStacks.add(stack.isEmpty()?new net.minecraft.nbt.CompoundTag():stack.save(player.registryAccess()).copy());
        }
        return new Snapshot(WorldCredits.balance(player),Map.copyOf(inventory),List.copyOf(nativeStacks),player.getFoodData().getFoodLevel(),player.getFoodData().getSaturationLevel(),
                player.experienceLevel,player.totalExperience,player.experienceProgress);
    }
    private void verifyPrivateGold(ServerPlayer player) {check(Double.compare(variables(player).golds,privateGold)==0,"Public services changed private System Gold");attest("private_gold_unchanged");}
    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
    }
    private static int count(ServerPlayer player,Item item) {int count=0;for(int i=0;i<player.getInventory().getContainerSize();i++)if(player.getInventory().getItem(i).is(item))count+=player.getInventory().getItem(i).getCount();return count;}
    private static List<Integer> position(BlockPos p){return List.of(p.getX(),p.getY(),p.getZ());}
    private void attest(String key){attestations.put(key,true);}
    private boolean joined(){return mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null;}
    private boolean closed(){return mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null;}
    private boolean observationReady(){return joined()&&observation!=null&&mc.player.position().distanceToSqr(observation)<1&&mc.level.hasChunkAt(mc.player.blockPosition());}
    /** Camera observation only: retain the actual native arrival and wait for its real meshes.
     * HUD colors alone cannot establish that the destination was visibly rendered. */
    private boolean arrivalViewReady(InfrastructurePlan.Facility destination) {
        var base=AwakeningSettlementEvents.hubPosition(destination);
        if(!clientBlockReady(base,"waystones:waystone")||!clientBlockReady(base.above(),"waystones:waystone"))return false;
        Vec3 aim=Vec3.atCenterOf(base.above()).subtract(mc.player.getEyePosition());
        mc.player.setYRot((float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.sqrt(aim.x*aim.x+aim.z*aim.z))));
        return mc.levelRenderer.isSectionCompiled(base)&&mc.levelRenderer.isSectionCompiled(mc.player.blockPosition().below())
                &&mc.levelRenderer.countRenderedSections()>0;
    }
    /** Keep held native item use from reopening the Waystone after the bread is consumed.
     * The arrival image retains its original view; only the later meal camera turns. */
    private boolean mealViewReady() {
        if(!observationReady())return false;
        if(mealTurnFrame<0){
            Vec3 away=mc.player.position().subtract(Vec3.atCenterOf(AwakeningSettlementEvents.hubPosition(hubs.getFirst())));
            check(away.horizontalDistanceSqr()>0,"Native meal observation cannot face away from an overlapping hub");
            mc.player.setYRot((float)(Math.toDegrees(Math.atan2(away.z,away.x))-90));mc.player.setXRot(0);
            mealTurnFrame=worldFrames;return false;
        }
        if(worldFrames<=mealTurnFrame)return false;
        check(Double.compare(mc.player.blockInteractionRange(),4.5)==0,"Native survival interaction range changed before meal use");
        // Refresh the actual owner of held-key targeting after a later world frame.
        // A stale block hit or an entity interaction must never satisfy this input setup.
        mc.gameRenderer.pick(1.0F);
        return mc.hitResult!=null&&mc.hitResult.getType()==HitResult.Type.MISS;
    }
    private boolean initialAnnouncementsExpired() {
        if(!observationReady())return false;
        if(initialHudStarted<0)initialHudStarted=mc.gui.getGuiTicks();
        var hud=NativeHudObservation.read(mc);
        int elapsed=hud.guiTick()-initialHudStarted;
        if(elapsed<240||hud.titleTicks()!=0||hud.overlayTicks()!=0||hud.queuedChat()!=0
                ||hud.chatMessages()>0&&hud.youngestChatAge()<200)return false;
        check(!mc.options.hideGui,"Native startup UI must remain visible while its announcements expire");
        observed.put("initial_hud_settled",Map.of("gui_tick_started",initialHudStarted,"gui_tick_observed",hud.guiTick(),
                "waited_gui_ticks",elapsed,"title_ticks_remaining",hud.titleTicks(),"overlay_ticks_remaining",hud.overlayTicks(),
                "youngest_chat_age_ticks",hud.youngestChatAge(),"retained_chat_messages",hud.chatMessages(),
                "queued_chat_messages",hud.queuedChat(),"native_ui_cleared",false,"hide_gui",mc.options.hideGui));
        return true;
    }
    private boolean clientBlockReady(BlockPos at,String id){return observationReady()&&mc.level.hasChunkAt(at)
            &&BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(at).getBlock()).toString().equals(id);}
    private void disconnect(){mc.options.keyUse.setDown(false);mc.options.keyUp.setDown(false);if(mc.level!=null)mc.level.disconnect();mc.disconnect(new TitleScreen());}

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result=new ArrayList<AbstractWidget>();for(var child:children){if(child instanceof AbstractWidget w)result.add(w);if(child instanceof ContainerEventHandler c)result.addAll(widgets(c.children()));}return result;
    }
    private AbstractWidget widget(String label){return mc.screen==null?null:widgets(mc.screen.children()).stream().filter(w->w.visible&&w.getMessage().getString().equals(label)).findFirst().orElse(null);}
    private void click(String label){var widget=widget(label);check(widget!=null&&widget.active,"Missing active native button: "+label);click(widget);}
    private void click(AbstractWidget widget){
        var screen=mc.screen;check(screen!=null&&widget.visible&&widget.active&&widget.getX()>=0&&widget.getY()>=0
                &&widget.getRight()<=screen.width&&widget.getBottom()<=screen.height,"Native button is not visible");
        double x=widget.getX()+widget.getWidth()/2.0,y=widget.getY()+widget.getHeight()/2.0;
        if(screen.getClass().getName().equals(EVALUATOR_SCREEN)){
            var transform=net.solocraft.client.gui.ResponsiveGuiScale.fit(screen.width,screen.height,346,326);
            x=transform.screenX(x);y=transform.screenY(y);
        }
        check(screen.mouseClicked(x,y,0),"Native screen rejected its real widget");screen.mouseReleased(x,y,0);
        if(widget instanceof TabButton tab)check(tab.isSelected(),"Native tab did not select");
    }
    private void action(String name,Runnable action){steps.add(new Step(name,action,()->true));}
    private void waitFor(String name,BooleanSupplier done){steps.add(new Step(name,()->{},done));}
    private void waitTicks(String name,int count){int[] until={0};steps.add(new Step(name,()->until[0]=ticks+count,()->ticks>=until[0]));}
    private void serverAction(String name,Consumer<ServerPlayer> action){serverAwait(name,p->{action.accept(p);return true;});}
    private void serverAwait(String name,Function<ServerPlayer,Boolean> condition){
        serverAwait(name,()->true,condition);
    }
    private void serverAwait(String name,BooleanSupplier beforeSubmit,Function<ServerPlayer,Boolean> condition){
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            @Override public boolean getAsBoolean(){
                if(pending==null&&!beforeSubmit.getAsBoolean())return false;
                if(pending==null){var server=mc.getSingleplayerServer();check(server!=null,"Native server absent: "+name);
                    pending=server.submit(()->{var player=server.getPlayerList().getPlayer(playerId);check(player!=null&&player.isAlive(),"Actual live player absent: "+name);return condition.apply(player);});return false;}
                if(!pending.isDone())return false;boolean result=pending.join();pending=null;return result;
            }
        }
        waitFor(name,new Poll());
    }
    private void capture(String name,boolean gui){
        action("request "+name,()->{captureName=name;captureGui=gui;captureAfter=(gui?frames:worldFrames)+(gui?4:24);});
        waitFor("saved "+name,()->screenshots.containsKey(name));
    }
    private void frame(RenderFrameEvent.Post event){
        frames++;if(finished||!watchdog.active())return;
        if(current!=null&&!deadlineFrameSaved&&System.nanoTime()-stepStartedAt>=STEP_LIMIT-10_000_000_000L){
            deadlineFrameSaved=true;diagnosticFrame("stalled-step",null);
        }
        if(captureName==null)return;
        if(captureGui?(frames<captureAfter||mc.screen==null):(worldFrames<captureAfter||!observationReady()))return;
        if(captureName.equals("02-first-spawn")&&!initialAnnouncementsExpired())return;
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            check(image.getWidth()==1280&&image.getHeight()==720,"Exact 1280x720 rendered framebuffer required");
            var colors=new HashSet<Integer>();for(int y=0;y<image.getHeight();y+=11)for(int x=0;x<image.getWidth();x+=11)colors.add(image.getPixelRGBA(x,y));
            Files.createDirectories(output);Path file=output.resolve(captureName+".png");image.writeToFile(file);
            check(colors.size()>32,"Actual framebuffer lacks rendered detail");
            if(captureName.equals("10-waystone-arrival")||captureName.equals("12-reopened")){
                var worldColors=new HashSet<Integer>();
                for(int y=187;y<560;y+=11)for(int x=480;x<1120;x+=11)worldColors.add(image.getPixelRGBA(x,y));
                check(worldColors.size()>32,"Arrival framebuffer lacks visible world detail outside its HUD");
            }
            var frame=new LinkedHashMap<String,Object>();frame.put("filename",file.getFileName().toString());frame.put("width",image.getWidth());frame.put("height",image.getHeight());
            frame.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            frame.put("sampled_colors",colors.size());frame.put("world_frame",worldFrames);frame.put("render_frame",frames);
            frame.put("screen",mc.screen==null?"native_world":mc.screen.getClass().getName());
            if(mc.player!=null)frame.put("actual_player_position",position(mc.player.blockPosition()));
            screenshots.put(captureName,Map.copyOf(frame));captureName=null;
        }catch(Throwable error){fail(error);}
    }
    private void tick(ClientTickEvent.Post event){
        if(finished||!watchdog.active()||inTick)return;inTick=true;
        try{
            ticks++;
            if(blockObservationVersion!=publishedBlockObservationVersion)report("running",null);
            if(evaluationObservationFailure!=null)throw evaluationObservationFailure;
            if(creating&&mc.screen instanceof ConfirmScreen s&&(s.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||s.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))){
                click(Component.translatable("gui.yes").getString());return;
            }
            if(dismissTutorial())return;
            if(reloading&&mc.screen instanceof BackupConfirmScreen){click(Component.translatable("selectWorld.backupJoinSkipButton").getString());return;}
            if(current==null){
                if(mc.screen!=null&&frames==lastGuiFrame)return;current=steps.poll();
                if(current==null){if(!watchdog.finish())return;stopBlockObservation();finished=true;report("passed",null);LOG.info("HUNTERS_GATES_ALPHA1_CLIENT_PASSED: {} checks, {} frames",passed.size(),screenshots.size());mc.stop();return;}
                stepStartedAt=System.nanoTime();token=watchdog.beginStep(current.name(),stepStartedAt);if(token<0)return;LOG.info("Alpha 1 rendered verification: {}",current.name());report("running",null);current.begin().run();
            }
            if(current.done().getAsBoolean()){if(!watchdog.completeStep(token))return;passed.add(current.name());current=null;if(mc.screen!=null)lastGuiFrame=frames;}
            if(current!=null&&travelWaitKey!=null&&ticks>=nextTravelReportTick){nextTravelReportTick=ticks+20;report("running",null);}
        }catch(Throwable failure){fail(failure);}finally{inTick=false;}
    }
    private boolean dismissTutorial(){
        String type=mc.screen==null?"":mc.screen.getClass().getName();boolean society=type.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
        if(!society&&!type.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen"))return false;
        var screen=mc.screen;int width=Math.min(society?560:590,screen.width-36),height=Math.min(society?300:318,screen.height-36);
        int left=(screen.width-width)/2,top=(screen.height-height)/2,button=(width-44-16)/3;
        check(screen.mouseClicked(left+14+button+8+button/2.0,top+height-42+13,0)&&mc.screen!=screen,"Native tutorial LATER control did not close");
        passed.add("postponed known native tutorial "+type);return true;
    }
    private void fail(Throwable error){
        stopEvaluationObservation();
        stopBlockObservation();
        if(finished||!watchdog.finish())return;finished=true;mc.options.keyUse.setDown(false);mc.options.keyUp.setDown(false);
        diagnosticFrame("failure",error);
        LOG.error("HUNTERS_GATES_ALPHA1_CLIENT_FAILED at {}",current==null?"startup":current.name(),error);report("failed",error.toString());mc.stop();
    }
    /** Raw diagnostic only; never counted among the twelve required success frames. */
    private void diagnosticFrame(String reason,Throwable error){
        if(diagnosticFrames>=2||!mc.isSameThread())return;
        int sequence=++diagnosticFrames;
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            Path directory=output.resolve("diagnostics");Files.createDirectories(directory);
            String name=String.format(java.util.Locale.ROOT,"%02d-%s",sequence,reason);Path file=directory.resolve(name+".png");image.writeToFile(file);
            var detail=new LinkedHashMap<String,Object>();detail.put("kind","alpha1_rendered_failure_diagnostic_v1");detail.put("status","diagnostic_only");
            detail.put("source_commit",source);detail.put("run_id",run);detail.put("reason",reason);detail.put("step",current==null?"startup":current.name());
            detail.put("recorded_at",Instant.now().toString());detail.put("filename",file.getFileName().toString());detail.put("width",image.getWidth());detail.put("height",image.getHeight());
            detail.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            detail.put("render_frame",frames);detail.put("world_frame",worldFrames);detail.put("screen",mc.screen==null?"native_world":mc.screen.getClass().getName());
            if(mc.player!=null)detail.put("actual_player_position",position(mc.player.blockPosition()));if(error!=null)detail.put("error",error.toString());
            detail.put("native_block_client_inputs",observed.getOrDefault("native_block_client_inputs",List.of()));
            detail.put("native_block_server_events",observed.getOrDefault("native_block_server_events",List.of()));
            if(playerId!=null)detail.put("native_travel_diagnostics",travelDiagnostics());
            Files.writeString(directory.resolve(name+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(detail));
        }catch(Throwable diagnosticFailure){LOG.warn("Cannot retain native Alpha failure framebuffer",diagnosticFailure);}
    }
    private void report(String status,String error){
        try{
            int blockVersion=blockObservationVersion;
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("kind","alpha1_rendered_settlement_components_v1");report.put("status",status);
            report.put("source_commit",source);report.put("run_id",run);report.put("recorded_at",Instant.now().toString());report.put("world_folder",folder);
            report.put("natural_progression","not_claimed");report.put("human_visual_acceptance","pending");
            report.put("scope","production normal world, ordinary native evaluation and Association registration before setup, controlled finite payments/crafting/food, native discovered Waystone menus, save/reopen; no natural hunting or human-input acceptance");
            var observations=new TreeMap<>(observed);if(playerId!=null)observations.put("native_travel_diagnostics",travelDiagnostics());
            report.put("fixture_inputs",List.copyOf(inputs));report.put("observations",observations);report.put("transactions",List.copyOf(transactions));
            report.put("required_attestations",REQUIRED);report.put("attestations",new TreeMap<>(attestations));report.put("required_frames",FRAMES);report.put("screenshots",Map.copyOf(screenshots));
            report.put("checks",List.copyOf(passed));report.put("relocations",relocations);report.put("relocation_limit",MAX_RELOCATIONS);
            report.put("explicit_chunk_requests",chunkRequests);report.put("explicit_chunk_limit",MAX_CHUNK_REQUESTS);
            report.put("native_waystone_ids",stoneIds.entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,e->e.getValue().toString())));
            var versions=new TreeMap<String,String>();for(String id:List.of("huntersgates","sololeveling","hunter_society","waystones","balm","lostcities"))versions.put(id,ModList.get().getModContainerById(id).map(c->c.getModInfo().getVersion().toString()).orElse("absent"));report.put("versions",versions);
            if(current!=null)report.put("current_step",current.name());if(error!=null)report.put("error",error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(report));
            publishedBlockObservationVersion=blockVersion;
        }catch(Exception failure){LOG.error("Cannot write Alpha rendered evidence",failure);}
    }
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    /** Pinned 1.21.1 HUD timers and retained chat are observed without writing native UI state. */
    private record NativeHudObservation(int guiTick,int titleTicks,int overlayTicks,int youngestChatAge,int chatMessages,long queuedChat) {
        private static final java.lang.reflect.Field TITLE=field(Gui.class,"titleTime"),OVERLAY=field(Gui.class,"overlayMessageTime"),
                MESSAGES=field(ChatComponent.class,"allMessages");
        private static java.lang.reflect.Field field(Class<?> owner,String name) {
            try {var field=owner.getDeclaredField(name);check(field.trySetAccessible(),"Cannot observe pinned native HUD field: "+name);return field;}
            catch(ReflectiveOperationException error){throw new IllegalStateException("Pinned native HUD field is absent: "+name,error);}
        }
        private static NativeHudObservation read(Minecraft minecraft) {
            try {
                int tick=minecraft.gui.getGuiTicks(),youngest=Integer.MAX_VALUE;
                Object stored=MESSAGES.get(minecraft.gui.getChat());
                check(stored instanceof List<?>,"Pinned native chat history has changed");
                var messages=(List<?>)stored;
                for(Object entry:messages){check(entry instanceof GuiMessage,"Pinned native chat entry has changed");youngest=Math.min(youngest,tick-((GuiMessage)entry).addedTime());}
                return new NativeHudObservation(tick,TITLE.getInt(minecraft.gui),OVERLAY.getInt(minecraft.gui),
                        messages.isEmpty()?-1:youngest,messages.size(),minecraft.getChatListener().queueSize());
            }catch(IllegalAccessException error){throw new IllegalStateException("Cannot observe native announcement expiry",error);}
        }
    }
    private record Step(String name,Runnable begin,BooleanSupplier done){}
    private record Purchase(String facility,String good,long price,int stock,long wallet,int inventory){}
    private record Xp(int level,int total,float progress) {
        static Xp of(ServerPlayer player){return new Xp(player.experienceLevel,player.totalExperience,player.experienceProgress);}
        Map<String,Object> asMap(){return Map.of("level",level,"total",total,"progress",progress);}
    }
    private record Snapshot(long wallet,Map<String,Integer> inventory,List<net.minecraft.nbt.Tag> nativeStacks,int food,float saturation,int xpLevel,int xpTotal,float xpProgress){
        Map<String,Object> asMap(){return Map.of("public_credits",wallet,"inventory",inventory,"food",food,"saturation",saturation,
                "experience_level",xpLevel,"experience_total",xpTotal,"experience_progress",xpProgress);}
    }
}
