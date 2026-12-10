package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.AwakeningSettlementEvents;
import com.huntersandgates.city.infrastructure.AwakeningSettlementPolicy;
import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.ui.CityTerminalNetwork;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.client.settings.CityTerminalScreen;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.HunterClassesScreen;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.SocietyScreen;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import com.huntersandgates.release.Alpha1Profile;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.network.SololevelingModVariables;
import org.slf4j.Logger;

/**
 * Actual production generation and native interaction in one disposable normal
 * survival world. Observation relocations, funding and a hunger input are
 * explicitly retained; this is component/rendered evidence, not earned survival
 * progression. The fixture never places a facility, evaluator, item or Waystone,
 * marks construction complete, activates a destination by API, or grants a class.
 */
public final class RenderedAlpha1SettlementSmoke {
    private static final Logger LOG=LogUtils.getLogger();
    private static final String EVALUATOR_SCREEN="net.solocraft.client.gui.system.HunterEvaluationScreen";
    private static final List<String> FRAMES=List.of("01-creation","02-first-spawn","03-evaluator","04-association",
            "05-shop-before","06-shop-after","07-workshop","08-crafted-equipment","09-native-waystones",
            "10-waystone-arrival","11-food-recovery","12-reopened");
    private static final List<String> REQUIRED=List.of("normal_production_world","unmodified_association_spawn",
            "native_evaluator_opened","native_association_view","finite_paid_purchases","native_equipment_crafted",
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
    private volatile int relocations,chunkRequests;
    private UUID playerId;
    private String folder="alpha1-settlements-"+run;
    private Step current;
    private long token,stepStartedAt;
    private int ticks,frames,worldFrames,lastGuiFrame=-1,diagnosticFrames;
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
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{if(mc.screen==null)mc.mouseHandler.releaseMouse();});
        schedule();report("running",null);
    }

    private void schedule() {
        waitFor("title ready",()->mc.screen instanceof TitleScreen&&mc.getOverlay()==null);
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
        action("retain player identity",()->{playerId=mc.player.getUUID();creating=false;});
        serverAction("attest production world and untouched first spawn",this::beginWorld);
        serverAwait("first real Association and native hub ready",p->ready(p,hubs.getFirst())&&rememberHub(p,hubs.getFirst()));
        waitFor("first spawn synchronized",this::observationReady);
        capture("02-first-spawn",false);
        walkTo("walk through the real Association doorway",()->hubs.getFirst().entrance().relative(hubs.getFirst().facing().getOpposite(),2));
        action("interact with genuine evaluator",()->interact(AwakeningSettlementPolicy.evaluatorPosition(hubs.getFirst())));
        waitFor("native evaluator screen opened",()->mc.screen!=null&&mc.screen.getClass().getName().equals(EVALUATOR_SCREEN));
        serverAction("observe native evaluation session without grants",p->{
            var session=p.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation").getCompound("Session");
            check(session.hasUUID("Id"),"Native evaluator did not create its authoritative session");
            observed.put("evaluation",Map.of("session",session.getUUID("Id").toString(),"phase",session.getInt("Phase"),
                    "station",position(AwakeningSettlementPolicy.evaluatorPosition(hubs.getFirst())),"acceptance","covered separately by native evaluation journey"));
            attest("native_evaluator_opened");
        });
        capture("03-evaluator",true);
        action("close native evaluator",()->mc.screen.onClose());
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
        capture("04-association",true);
        action("close Society view",()->mc.screen.onClose());
        action("close Association terminal",()->{if(mc.screen!=null)mc.screen.onClose();});
        serverAction("record explicit public test funding",p->{
            Alpha1NaturalJourneyObservation.recordFixtureInput(p,"Rendered component setup: add 1000 public test Credits; this money is not earned progression.");
            long before=WorldCredits.balance(p);check(WorldCredits.usesCredits(p)&&WorldCredits.add(p,1000),"Explicit Credits fixture funding failed");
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
        waitFor("crafting observer synchronized",this::observationReady);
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
        capture("10-waystone-arrival",false);
        serverAction("record explicit hunger input",p->{
            check(count(p,Items.BREAD)==1,"The purchased meal must survive native travel");
            Alpha1NaturalJourneyObservation.recordFixtureInput(p,"Rendered component setup: set native hunger to 8 and saturation to zero before actual purchased bread consumption.");
            inputs.add(Map.of("kind","test_hunger_input","before",p.getFoodData().getFoodLevel(),"after",8,"saturation_after",0,"natural_depletion",false));
            p.getFoodData().setFoodLevel(8);p.getFoodData().setSaturation(0);
        });
        waitFor("actual hunger synchronized",()->joined()&&mc.player.getFoodData().getFoodLevel()==8);
        action("eat the purchased meal through native item use",()->{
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
        waitFor("reopened observer synchronized",this::observationReady);
        action("open retained first Waystone",()->interact(AwakeningSettlementEvents.hubPosition(hubs.getFirst())));
        waitFor("retained native menu ready",()->mc.screen instanceof WaystoneSelectionScreen);
        action("select retained second Association",()->click(stoneNames.get(hubs.getLast().id())));
        serverAwait("native reopen travel reached original second hub",p->arrived(p,hubs.getLast(),"reopened_warp"));
        waitFor("reopened native destination synchronized",this::observationReady);
        serverAction("verify original second native blocks and binding",p->{nativeStone(p,hubs.getLast());attest("native_identity_retained");});
        capture("12-reopened",false);
        action("check exact rendered inventory",()->check(screenshots.keySet().equals(new java.util.LinkedHashSet<>(FRAMES)),"Required rendered frames differ"));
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
        serverAction("relocate observation to "+label,p->relocate(p,facility.get().entrance(),facility.get().facing().getOpposite().toYRot(),label));
        serverAwait(label+" genuine service ready",p->ready(p,facility.get()));
        waitFor(label+" client synchronized",this::observationReady);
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
    private void relocate(ServerPlayer player,BlockPos at,float yaw,String reason) {
        Alpha1NaturalJourneyObservation.recordFixtureInput(player,"Rendered component observation relocation to "+at.toShortString()+" for "+reason+"; natural exploration is not claimed.");
        check(++relocations<=MAX_RELOCATIONS&&++chunkRequests<=MAX_CHUNK_REQUESTS,"Bounded observation budget exceeded");
        var level=player.serverLevel();level.getChunkAt(at);
        check(level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)
                &&level.getBlockState(at).getCollisionShape(level,at).isEmpty()&&level.getBlockState(at.above()).getCollisionShape(level,at.above()).isEmpty()
                &&level.getFluidState(at).isEmpty()&&level.getFluidState(at.above()).isEmpty(),"No genuine safe observation floor at "+at);
        inputs.add(Map.of("kind","test_observation_relocation","reason",reason,"from",position(player.blockPosition()),"to",position(at),"natural_exploration",false));
        player.teleportTo(level,at.getX()+.5,at.getY(),at.getZ()+.5,yaw,12);player.fallDistance=0;observation=player.position();
    }
    private void discover(int index) {
        action("discover native hub "+index+" by block interaction",()->interact(AwakeningSettlementEvents.hubPosition(hubs.get(index))));
        serverAwait("native hub "+index+" activation recorded",p->{
            var stone=nativeStone(p,hubs.get(index));if(!WaystonesAPI.isWaystoneActivated(p,stone))return false;
            observed.put("discovery_"+index,Map.of("facility",hubs.get(index).id(),"native_id",stone.getWaystoneUid().toString(),
                    "method","native client useItemOn block interaction","api_activation",false));return true;
        });
    }
    private boolean arrived(ServerPlayer player,InfrastructurePlan.Facility destination,String key) {
        if(player.serverLevel().dimension()!=Level.OVERWORLD||player.position().distanceToSqr(Vec3.atBottomCenterOf(AwakeningSettlementEvents.hubPosition(destination)))>16)return false;
        check(warpXp!=null&&warpXp.equals(Xp.of(player)),"Production Alpha Waystone travel charged or changed native experience");
        nativeStone(player,destination);observation=player.position();
        observed.put(key,Map.of("native_id",stoneIds.get(destination.id()).toString(),"position",position(player.blockPosition()),"experience_level",player.experienceLevel,
                "experience_unchanged",true,"method","native discovered Waystone menu"));attest("native_menu_travel");return true;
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
        Vec3 point=mc.level.getBlockState(at).getShape(mc.level,at).toAabbs().stream().map(b->b.getCenter().add(at.getX(),at.getY(),at.getZ()))
                .min(Comparator.comparingDouble(eye::distanceToSqr)).orElseThrow(()->new IllegalStateException("Native interaction block has no physical outline"));
        check(eye.distanceToSqr(point)<=4.5*4.5,"Native interaction target must be within ordinary survival reach");
        BlockHitResult hit=mc.level.clip(new ClipContext(eye,point,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,mc.player));
        check(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at),"An actual world block obstructs the native interaction ray");
        Vec3 aim=point.subtract(eye);mc.player.setYRot((float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.sqrt(aim.x*aim.x+aim.z*aim.z))));
        var result=mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction()||result==net.minecraft.world.InteractionResult.PASS,"Native client rejected block interaction");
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
        check(screen.mouseClicked(x,y,0),"Native screen rejected its real widget");screen.mouseReleased(x,y,0);
        if(widget instanceof TabButton tab)check(tab.isSelected(),"Native tab did not select");
    }
    private void action(String name,Runnable action){steps.add(new Step(name,action,()->true));}
    private void waitFor(String name,BooleanSupplier done){steps.add(new Step(name,()->{},done));}
    private void waitTicks(String name,int count){int[] until={0};steps.add(new Step(name,()->until[0]=ticks+count,()->ticks>=until[0]));}
    private void serverAction(String name,Consumer<ServerPlayer> action){serverAwait(name,p->{action.accept(p);return true;});}
    private void serverAwait(String name,Function<ServerPlayer,Boolean> condition){
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            @Override public boolean getAsBoolean(){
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
        try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            check(image.getWidth()==1280&&image.getHeight()==720,"Exact 1280x720 rendered framebuffer required");
            var colors=new HashSet<Integer>();for(int y=0;y<image.getHeight();y+=11)for(int x=0;x<image.getWidth();x+=11)colors.add(image.getPixelRGBA(x,y));
            Files.createDirectories(output);Path file=output.resolve(captureName+".png");image.writeToFile(file);
            check(colors.size()>32,"Actual framebuffer lacks rendered detail");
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
            if(eating&&mc.player!=null&&!mc.player.getMainHandItem().is(Items.BREAD)){mc.options.keyUse.setDown(false);eating=false;}
            if(creating&&mc.screen instanceof ConfirmScreen s&&(s.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))||s.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))){
                click(Component.translatable("gui.yes").getString());return;
            }
            if(dismissTutorial())return;
            if(reloading&&mc.screen instanceof BackupConfirmScreen){click(Component.translatable("selectWorld.backupJoinSkipButton").getString());return;}
            if(current==null){
                if(mc.screen!=null&&frames==lastGuiFrame)return;current=steps.poll();
                if(current==null){if(!watchdog.finish())return;finished=true;report("passed",null);LOG.info("HUNTERS_GATES_ALPHA1_CLIENT_PASSED: {} checks, {} frames",passed.size(),screenshots.size());mc.stop();return;}
                stepStartedAt=System.nanoTime();token=watchdog.beginStep(current.name(),stepStartedAt);if(token<0)return;LOG.info("Alpha 1 rendered verification: {}",current.name());report("running",null);current.begin().run();
            }
            if(current.done().getAsBoolean()){if(!watchdog.completeStep(token))return;passed.add(current.name());current=null;if(mc.screen!=null)lastGuiFrame=frames;}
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
            Files.writeString(directory.resolve(name+".json"),new GsonBuilder().setPrettyPrinting().create().toJson(detail));
        }catch(Throwable diagnosticFailure){LOG.warn("Cannot retain native Alpha failure framebuffer",diagnosticFailure);}
    }
    private void report(String status,String error){
        try{
            var report=new LinkedHashMap<String,Object>();report.put("schema",1);report.put("kind","alpha1_rendered_settlement_components_v1");report.put("status",status);
            report.put("source_commit",source);report.put("run_id",run);report.put("recorded_at",Instant.now().toString());report.put("world_folder",folder);
            report.put("natural_progression","not_claimed");report.put("human_visual_acceptance","pending");
            report.put("scope","production normal world, real generated services, native evaluator screen, Society view, finite payments, native crafting/food, native discovered Waystone menus, save/reopen");
            report.put("fixture_inputs",List.copyOf(inputs));report.put("observations",new TreeMap<>(observed));report.put("transactions",List.copyOf(transactions));
            report.put("required_attestations",REQUIRED);report.put("attestations",new TreeMap<>(attestations));report.put("required_frames",FRAMES);report.put("screenshots",Map.copyOf(screenshots));
            report.put("checks",List.copyOf(passed));report.put("relocations",relocations);report.put("relocation_limit",MAX_RELOCATIONS);
            report.put("explicit_chunk_requests",chunkRequests);report.put("explicit_chunk_limit",MAX_CHUNK_REQUESTS);
            report.put("native_waystone_ids",stoneIds.entrySet().stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,e->e.getValue().toString())));
            var versions=new TreeMap<String,String>();for(String id:List.of("huntersgates","sololeveling","hunter_society","waystones","balm","lostcities"))versions.put(id,ModList.get().getModContainerById(id).map(c->c.getModInfo().getVersion().toString()).orElse("absent"));report.put("versions",versions);
            if(current!=null)report.put("current_step",current.name());if(error!=null)report.put("error",error);
            watchdog.publishReport(new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(report));
        }catch(Exception failure){LOG.error("Cannot write Alpha rendered evidence",failure);}
    }
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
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
