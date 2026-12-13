package com.huntersandgates.test.client;
import com.huntersandgates.families.spirit_arsenal.client.PowerArmamentRenderer;
import com.huntersandgates.families.fire.client.PowerFieldRenderer;

import com.google.gson.GsonBuilder;
import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.appearance.GateAppearance;
import com.huntersandgates.appearance.EquipmentAppearance;
import com.huntersandgates.appearance.EquipmentUvMesh;
import com.huntersandgates.appearance.WeaponSweepMesh;
import com.huntersandgates.client.appearance.EquipmentMaterialLayers;
import com.huntersandgates.client.appearance.EquipmentTooltips;
import com.huntersandgates.client.appearance.EquipmentVisualRenderer;
import com.huntersandgates.client.appearance.EquipmentPreviewScreen;
import com.huntersandgates.appearance.GateInspection;
import com.huntersandgates.client.appearance.GateLabelRenderer;
import com.huntersandgates.client.appearance.GateInspectionScreen;
import com.huntersandgates.client.appearance.GateVisualRenderer;
import com.huntersandgates.appearance.EffectMesh;
import com.huntersandgates.appearance.TrailMesh;
import com.huntersandgates.appearance.PowerEffectStyle;
import com.huntersandgates.client.appearance.AnimatedPowerEffects;
import com.huntersandgates.appearance.SansEffectTexture;
import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.appearance.VisualQualityStore;
import com.huntersandgates.client.appearance.ClientVisualSettings;
import com.huntersandgates.client.appearance.ClientEyeCues;
import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.client.appearance.WorldPowerEffects;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import com.huntersandgates.client.appearance.PowerAppearanceScreen;
import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.client.PowerConstructRenderer;
import com.huntersandgates.client.HistoryArchiveScreen;
import com.huntersandgates.history.HistoryArchiveView;
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.*;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.client.PowerEffectRenderer;
import com.huntersandgates.client.settings.PowerSettingsClient;
import com.huntersandgates.client.settings.PowerSettingsScreen;
import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.PhoneProfiles;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.huntersandgates.client.settings.CountryClient;
import com.huntersandgates.client.settings.CountryScreen;
import com.huntersandgates.client.settings.SocietyScreen;
import com.huntersandgates.client.settings.HunterTabletScreen;
import com.huntersandgates.client.settings.NativeTabletShell;
import net.neoforged.neoforge.client.event.ScreenEvent;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicy;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import com.huntersandgates.client.settings.NativeCombatPresentation;
import net.solocraft.client.gui.EquippedAbilitiesScreen;
import net.solocraft.util.SystemClientConfig;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.init.SololevelingModKeyMappings;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;
import org.slf4j.Logger;

/**
 * Real rendered singleplayer client with synthetic KeyMapping transitions.
 * Fixture setup is test-only; casts go through SLR's actual hotbar mixin and
 * client-to-server network handler. This is not a physical-keyboard playtest.
 */
public final class RenderedClientSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "hunters-gates-client-smoke";
    private static final String EMERGENCY_QUEST_RULE = "slrEmergencyQuests";
    private static final int NATIVE_TANK_EFFECT_CAPTURE = -3;
    private static final int NATIVE_LOOT_CAPTURE = -4;
    private static final double GALLERY_PROJECTILE_DISTANCE = 16;
    private static final int MAX_CAPTURE_DIAGNOSTICS = 1024;
    private static final int MAX_CAPTURE_DIAGNOSTIC_FRAMES = 20_000;
    private static final int SHORT_BEAM_FRAME_CAP = 60;
    private static final long SHORT_BEAM_OBSERVATION_NS = 30_000_000_000L;
    private static final Set<String> LEGACY_GALLERY=Set.of("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");
    private static final ResourceLocation MANTLE = ResourceLocation.fromNamespaceAndPath("huntersgates", "lightning_mantle");
    private final Minecraft mc = Minecraft.getInstance();
    private final Map<String,Object> hunterClassEvidence=new java.util.concurrent.ConcurrentHashMap<>();
    private final CityResourceSmoke cityPacks=new CityResourceSmoke(mc);
    private final ShaderSmokeEnvironment shaderEnvironment=new ShaderSmokeEnvironment();
    private Map<String,Object> nativeSlsIcons=Map.of();
    private Map<String,Object> nativeSlsWindowEvidence=Map.of();
    private final SlrAuraClientProbe auraTrial=new SlrAuraClientProbe(mc);
    private Map<String,Map<String,String>> slrAddonCompletion=Map.of();
    private final NativeSlsWindowSmoke nativeSlsWindow=new NativeSlsWindowSmoke(mc);
    private final SlrSystemRoutingProbe systemRouting=new SlrSystemRoutingProbe(mc);
    private final MonarchAuraClientProbe monarchAura=new MonarchAuraClientProbe(mc);
    private final HunterLifeContactsClientProbe hunterLifeContacts=new HunterLifeContactsClientProbe(mc);
    private final Map<String,Integer> iconCellEvidence=new LinkedHashMap<>();
    private final Map<String,Integer> societyFrameEvidence=new LinkedHashMap<>();
    private Map<String,Object> operationsClickDiagnostic=Map.of();
    private final Queue<Step> steps = new ArrayDeque<>();
    private final Set<String> focusedGallery=focusedGallerySelection();
    private Boolean hudBeforeFocusedGallery;
    private CameraType cameraBeforeFocusedGallery;
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final List<Consumer<RenderLevelStageEvent>> familyFrameObservers=new ArrayList<>();
    private final Map<String,Set<String>> familyProbeChecks=new LinkedHashMap<>();
    private record ArmedFamilyFrame(String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details,boolean casterView){
        ArmedFamilyFrame(String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details){this(source,ready,details,false);}
    }
    private final Map<String,ArmedFamilyFrame> armedFamilyFrames=new LinkedHashMap<>();
    private final NativeNpcCasterClientProbe npcCasterProbe=new NativeNpcCasterClientProbe();
    private final Map<String, CaptureDiagnostics> captureDiagnostics = new LinkedHashMap<>();
    private final Map<String, ShortBeamObservation> shortBeamObservations = new LinkedHashMap<>();
    private volatile ShortBeamObservation activeShortBeamObservation;
    private boolean shortBeamProgressReportDeferred;
    private final Set<Integer> renderKinds = new HashSet<>();
    private final Path output;
    private Step current;
    private long stepStart;
    private long totalStart = System.nanoTime();
    private int tick;
    private int worldFrames;
    private int renderedFrames;
    private int lastGuiStepFrame = -1;
    private long previousFrame;
    private final List<Double> frameIntervals=new ArrayList<>();
    private final Map<String,Object> beamGeometry=new LinkedHashMap<>();
    private int frameKinds;
    private int frameConstructAge;
    private int frameFormationNodes,frameFormationFiring,frameFormationBones;
    private int frameFieldCells,frameFieldActive;private float frameFieldHeight;
    private int frameArmamentBlades,frameArmamentFlying,frameArmamentGuards;private UUID frameArmamentId;
    private int frameSourceConstructAge = -1;
    private int frameSourceVisualAge = -1;
    private int frameVisibleSourceConstructAge = -1;
    private int frameNpcConstructAge;
    private float frameNpcBeamLength;
    private UUID frameNpcWaveId;
    private int frameNpcWaveAge;
    private int frameNpcWaveLifetime;
    private float frameNpcWaveRadius;
    private boolean frameCrimsonBlaster,frameCrimsonBone,frameFiringBlaster;
    private boolean observedCrimsonEyeCue;
    private final Set<UUID> framePresentationActors = new HashSet<>();
    private UUID frameLootId;
    private String frameLootItem;
    private int frameLootCount;
    private double frameLootCameraDistance, frameLootPlayerDistance, frameLootCenterDot;
    private CameraType cameraBeforeLootCapture;
    private CameraType cameraBeforeArenaCapture;
    private CameraType cameraBeforeEffectGallery;
    private boolean hudBeforeEffectGallery;
    private net.minecraft.world.entity.Entity cameraEntityBeforeEffectGallery;
    private net.minecraft.world.entity.Entity effectGalleryObserver;
    private VisualQuality qualityBeforeEffectGallery;
    private CameraType cameraBeforeEquipmentGallery;
    private boolean hudBeforeEquipmentGallery;
    private VisualQuality qualityBeforeEquipmentGallery;
    private Map<String,Object> equipmentGalleryEvidence=Map.of();
    private volatile net.minecraft.server.level.ServerLevel effectGalleryLevel;
    private volatile Map<BlockPos,net.minecraft.world.level.block.state.BlockState> effectGalleryOriginalBlocks=Map.of();
    private volatile Map<BlockPos,net.minecraft.world.level.block.state.BlockState> effectGalleryPlacedBlocks=Map.of();
    private volatile Map<String,Object> effectGalleryEvidence=Map.of();
    private boolean hudBeforeArenaCapture;
    private int arenaClearTick=-1,arenaClearWorldFrame=-1;
    private java.lang.reflect.Field nativeCinematicCurrent;
    private java.lang.reflect.Field nativeCinematicQueue;
    private Vec3 lootViewPosition;
    private int captureAfterFrames;
    private String captureName;
    private VisualQuality galleryQuality;
    private int gateGallery=-1;
    private GateVisualRenderer.Counts stableGateCounts,otherGateCounts;
    private int stabilizationQuads;
    private int gateLabelLines;
    private int equipmentGallery=-1;
    private EquipmentVisualRenderer.Counts fireEquipment,shadowEquipment,socketEquipment;
    private EquipmentMaterialLayers.Counts materialPlate,unenchantedPlate;
    private int sweepQuads;
    private double animationGalleryProgress=-1;
    private int animationGalleryQuads;
    private int soulEchoGalleryQuads;
    private WorldPowerEffects.Counts galleryCounts;
    private final GalleryColorProbe galleryColorProbe=new GalleryColorProbe();
    private final Map<String,Map<String,Integer>> galleryColorEvidence=new LinkedHashMap<>();
    private String nativeTabBefore;
    private int captureKind = -1;
    private int captureMinimumAge;
    private float frameGalleryBeamLength;
    private boolean captureViewApplied;
    private boolean holdNativeUse;
    private boolean holdPhaseForward;
    private boolean phaseObservationActive;
    private int phaseObservationSamples;
    private String galleryInput;
    private int galleryInputStart;
    private String captureSource;
    private net.minecraft.client.gui.screens.Screen familyCaptureScreen;
    private java.util.function.Supplier<Map<String,Object>> familyScreenDetails;
    private BooleanSupplier familyScreenReady;
    private String familyCaptureAbility;
    private final Set<String> galleryCasts=new HashSet<>();
    private final Map<String,Object> galleryGameplay=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryClassAdmission=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryRetiredClassDenied=new LinkedHashMap<>();
    private static final Set<String> ORDINARY_SANS_UNAVAILABLE_MONARCH=Set.of(
            "monarch_judgment_domain","monarch_judgment_manifestation");
    // One server/latest-client snapshot per family; bounded inventories, no unbounded poll history.
    private final Map<String,Object> familySkillSyncDiagnostics=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String,Map<String,Object>> galleryNativeDenied=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryQualificationFixtures=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryLineageFixtures=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryMaterialFixtures=new LinkedHashMap<>();
    private final Map<String,Map<String,Object>> galleryRouteFixtures=new LinkedHashMap<>();
    private volatile com.huntersandgates.test.monarch.MonarchQualificationFixture.Scope galleryMonarchQualification;
    private volatile com.huntersandgates.test.monarch.MonarchLineageFixture.Scope galleryLineageQualification;
    private volatile com.huntersandgates.test.monarch.MonarchMaterialFixture.Scope galleryMaterialFixture;
    private volatile com.huntersandgates.test.monarch.MonarchRouteFixture.Scope galleryRouteFixture;
    private final Map<String,Set<String>> galleryNativeModels=new LinkedHashMap<>();
    private double galleryMana;
    private double galleryBaseScale=1;
    private UUID galleryOpponent;
    private volatile UUID directionalSkull;
    private int directionalScenario;
    private float directionalYaw,directionalPitch;
    private double directionalMana;
    private boolean directionalTarget;
    // Retain only the current real target so a lethal hit remains observable
    // even if its normal death removal precedes the next fixture poll.
    private net.minecraft.world.entity.LivingEntity galleryProjectileTarget;
    private float galleryTargetHealth;
    // Accessed only by the owning integrated server thread. Keep only the exact
    // native actors created by our explicit fixtures out of background cleanup.
    private final Set<UUID> protectedNativeHunters = new HashSet<>();
    private boolean inTick;
    private boolean finished;
    private boolean reloading;
    private boolean creating;
    private UUID playerId;
    private UUID targetId;
    private UUID phase6SlimeId;
    private double manaBefore;
    private double zBefore;
    private String savedFamily,savedNativeJob;
    private boolean savedSystem;
    private String savedClass;
    private String savedRank;
    private String savedWorldFolder = WORLD;
    private PowerPolicy createdPolicy;
    private PowerPolicy settingsDraft;
    private PowerPolicy savedPolicy;
    private long settingsBaseRevision;
    private long settingsConflictRevision;
    private long savedPolicyRevision;
    private final Map<String, Object> settingsEvidence = new LinkedHashMap<>();
    private volatile Map<String, Object> nativeEmergencyQuestFixture = Map.of();
    private CountryConfig createdCountries;
    private int editedCountry;
    private int originalNationality;
    private long countryBaseRevision;
    private long countryConflictRevision;
    private long savedCountryRevision;
    private Vec3 migrationPosition;
    private boolean originalNativeCustomHud,originalNativeLegacyHud;
    private CountryServer.CitizenView savedCitizenship;
    private List<Object> savedCountryGeometry;
    private final Map<String, Object> countryEvidence = new LinkedHashMap<>();

    public RenderedClientSmoke() {
        if (!Boolean.getBoolean("huntersgates.clientSmoke")) {
            throw new IllegalStateException("The client test mod may only run in its isolated Gradle test profile.");
        }
        output = mc.gameDirectory.toPath().resolve("client-evidence");
        NativeIntelligenceClientProbe.installRenderAudit();
        npcCasterProbe.install();
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{if(mc.screen==null){
            // Normal desktop mouse movement must not steer an unattended fixture.
            mc.mouseHandler.releaseMouse();
            if(holdNativeUse)mc.options.keyUse.setDown(true);if(holdPhaseForward)mc.options.keyUp.setDown(true);if(galleryInput!=null)mc.options.keyHotbarSlots[0].setDown((tick-galleryInputStart)%8<2);
            NativeParkourProbe.input(mc);NativeCameraProbe.input(mc);LiveDefenseProbe.input(mc);
        }});
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener(NativeIntelligenceClientProbe::rendered);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event)->{
            FamilyRenderAudit.beginFrame(); SansFacingAudit.beginFrame();
            SlrSystemRoutingProbe.beginFrame();
            MonarchAuraClientProbe.beginFrame();
            Phase2AppearanceProbe.frame();NativeParkourProbe.frameStart();NativeCameraProbe.frameStart();LiveDefenseProbe.frameStart();NativeHandLifecycleProbe.frameStart();Phase2RenderBudgetProbe.frameStart();
            com.huntersandgates.client.MonsterRenderAudit.beginFrame();
            NativeIntelligenceClientProbe.beginFrame();npcCasterProbe.beginFrame();
        });
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        NeoForge.EVENT_BUS.addListener(this::captureView);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent event)->{
            if(armedFamilyFrames.values().stream().anyMatch(ArmedFamilyFrame::casterView)){event.setDistance(4);return;}
            if(FormationPerformanceProbe.active()){event.setDistance(14);return;}
            if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().anyMatch(s->s.integer("node_count",0)>0))
                event.setDistance(PowerSustain.autonomous(PowerCatalog.get().abilities().get(captureSource))?6:14);
        });
        NeoForge.EVENT_BUS.addListener(NativeIntelligenceClientProbe::performanceView);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event)->{
            // This mod exists only in the disposable test world. Society's normal
            // background population must not attack/interfere with cast fixtures.
            if(finished||playerId==null)return;
            var player=event.getServer().getPlayerList().getPlayer(playerId);if(player==null)return;
            NativeParkourProbe.serverTick(player);LiveDefenseProbe.serverTick(player);NativeHandLifecycleProbe.serverTick(player);
            com.huntersandgates.families.sans.clienttest.ColossusMenuClientProbe.observeServerTick(player);
            NativeIntelligenceClientProbe.serverTick(player);
            player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,player.getBoundingBox().inflate(96),
                    hunter -> !hunter.getUUID().equals(galleryOpponent) && !protectedNativeHunters.contains(hunter.getUUID())
                            && !NativeSocietyMonsterClientProbe.protectsResponder(hunter)
                            && !(ModList.get().isLoaded("hunter_society")
                                    && (NativeSocietyClientProbe.isFixturePresence(hunter)||NativeTankGuardClientProbe.isFixturePresence(hunter))))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event)->{
            var observation=activeShortBeamObservation;
            if(finished||observation==null)return;
            var player=event.getServer().getPlayerList().getPlayer(observation.owner);
            if(player!=null)observation.observe("server",player.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,
                    player.getBoundingBox().inflate(96),formation->formation.ownedBy(player)
                            &&formation.sourceAbility().equals(observation.source)),player.serverLevel().getGameTime(),false);
        });
        plan();
        report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("verify actual renderer environment at title",()->shaderEnvironment.sample("title"));
        if (!System.getProperty("huntersgates.slrAddonRuntimeProof","").isEmpty())
            action("verify selected SLR trial runtime at title",()->com.huntersandgates.test.SlrAddonRuntimeProof.verify("client-title"));
        action("open native creation screen for isolated flat world", () -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30);
            mc.options.enableVsync().set(false);
            mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            CreateWorldScreen.openFresh(mc, new TitleScreen());
        });
        waitFor("native creation screen ready", () -> mc.screen instanceof CreateWorldScreen);
        action("prepare disposable flat creation settings", () -> {
            var screen = (CreateWorldScreen) mc.screen;
            var state = screen.getUiState();
            state.setName(WORLD);
            savedWorldFolder = state.getTargetFolder();
            state.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            state.setDifficulty(Difficulty.NORMAL);
            state.setAllowCommands(true);
            state.setSeed("4781901");
            state.setGenerateStructures(false);
            state.setBonusChest(false);
            state.setWorldType(state.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.FLAT)).findFirst().orElseThrow());
            state.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            state.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            configureNativeEmergencyQuestFixture(state.getGameRules());
        });
        if(!SlrSystemRoutingProbe.requested()&&!MonarchAuraClientProbe.requested()){
            action("open native class creation tab",()->clickWidget("Hunters & Gates"));
            action("open read-only creation class browser",()->clickWidget(PowerSettingsClient.ENTRY_LABEL));
            waitFor("native creation class browser ready",()->mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen s&&s.isCreationDraft());
            action("creation class browser keeps every widget on screen",this::verifyClassBrowserBounds);
            screenCapture("class_creation");
            action("open native class advancement creation controls",()->clickWidget("Class advancements"));
            waitFor("class advancement creation draft is editable",()->classAdvancementsScreen().readyForEditing());
            action("save rare class advancement creation rules through native controls",()->{
                editWidget("NPC candidates per million").setValue("1001");clickWidget("Use for this world");
                check(classAdvancementsScreen().resultStatus().equals("draft_applied"),"Native class advancement creation controls did not apply");
                createdPolicy=classAdvancementsScreen().draft();clickWidget("Done");
            });
            if(!Boolean.getBoolean("huntersgates.hunterClassesOnly")){
        action("open country creation draft from world settings", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor("country creation uses native draft controls", () -> mc.screen instanceof CountryScreen screen && screen.isCreationDraft());
        action("edit country creation geometry through native fields", () -> {
            editWidget("Countries").setValue("7");
            editWidget("Country size in blocks").setValue("2048");
            editWidget("Regional city sites per country").setValue("2");
        });
        action("commit country creation draft", () -> {
            clickWidget("Use for this world");
            createdCountries = countryScreen().configDraft();
            check(countryScreen().resultStatus().equals("draft_applied")
                    && createdCountries.equals(new CountryConfig(7, 2048, 2)), "Country geometry draft was not committed");
        });
        screenCapture("countries_creation");
                action("return from countries to native class browser",()->clickWidget("Done"));
            }
            action("return to native creation without assigning a class",()->clickWidget("Done"));
        }
        action("create configured disposable world", () -> {
            creating = true;
            clickWidget(Component.translatable("selectWorld.create").getString());
        });
        waitFor("singleplayer joined", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("verify actual renderer environment after join",()->shaderEnvironment.sample("joined"));
        action("retain client identity", () -> {playerId = mc.player.getUUID();creating=false;mc.getWindow().setTitle("Hunters & Gates automated verification - disposable");});
        serverAction("native emergency quest rule is isolated before gameplay", p -> observeNativeEmergencyQuestFixture(p,"joined"));
        waitTicks("settle native startup and tutorial before short-lived casts",160);
        if (SlrSystemRoutingProbe.requested()) {
            systemRoutingPlan();
            return;
        }
        if (MonarchAuraClientProbe.requested()) {
            monarchAuraPlan();
            return;
        }
        if(Boolean.getBoolean("huntersgates.hunterClassesOnly")){
            hunterClassesPlan();return;
        }
        settingsPlan();
        if(!focusedGallery.isEmpty()){
            planNativeAwakening();
            planFamilyGallery();
            if(focusedGallery.contains(com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.SOURCE))
                com.huntersandgates.families.sans.clienttest.SansCastClientProbe.planEyeAcceptance(
                        familyProbeHost(PowerCatalog.get().abilities().get(com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.SOURCE)));
            action("clean focused-gallery singleplayer shutdown",this::disconnectTestWorld);
            return;
        }
        countryPlan();
        action("audit actual native key mappings", () -> Phase2AppearanceProbe.auditControls(mc));
        controlReviewPlan();
        integrationDiagnosticsPlan();
        action("import classic 64px fixture", () -> Phase2AppearanceProbe.install(mc, output, 64, false));
        waitTicks("render 64px appearance", 30);
        action("capture classic 64px appearance", () -> Phase2AppearanceProbe.capture(mc, output, "phase2_64_classic"));
        action("import slim 1024px fixture", () -> Phase2AppearanceProbe.install(mc, output, 1024, true));
        serverAction("equip native appearance test armor and weapon", Phase2AppearanceProbe::equip);
        waitTicks("render 1024px armor and held items", 30);
        action("capture slim 1024px third person", () -> Phase2AppearanceProbe.capture(mc, output, "phase2_1024_slim_third"));
        action("switch native first-person camera", () -> Phase2AppearanceProbe.camera(mc, true));
        waitTicks("render first-person held items", 30);
        action("capture slim 1024px first person", () -> Phase2AppearanceProbe.capture(mc, output, "phase2_1024_slim_first"));
        action("import slim 8192px fixture", () -> Phase2AppearanceProbe.install(mc, output, 8192, true));
        waitTicks("render 8192px appearance", 30);
        action("capture slim 8192px third person", () -> Phase2AppearanceProbe.capture(mc, output, "phase2_8192_slim_third"));
        action("reject malformed replacement without losing selection", () -> Phase2AppearanceProbe.rejectMalformed(mc, output));
        serverAction("restore original equipment", Phase2AppearanceProbe::restore);
        serverAction("prepare flat disposable appearance movement arena",this::prepareArena);
        serverAction("equip unarmored contour fixture and native sword", p -> Phase2AppearanceProbe.equipContour(p,false));
        action("import selected shaped Studio appearance project through native screen", () -> Phase2AppearanceProbe.installProject(mc,output));
        waitFor("native weighted torso and jacket geometry submitted",Phase2AppearanceProbe::shapedTorso);
        waitTicks("render shaped body using native skeleton",30);
        action("capture shaped third-person body",() -> Phase2AppearanceProbe.captureShape(mc,output,"phase2_shaped_third"));
        action("show the actual front of the shaped avatar",()->{Phase2AppearanceProbe.view(mc,CameraType.THIRD_PERSON_FRONT);Phase2AppearanceProbe.beginShape();});
        waitTicks("render the shaped avatar from the front",30);
        action("capture front shaped avatar",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_shaped_front"));
        action("disable only body contour for front comparison",()->Phase2AppearanceProbe.contour(mc,false));
        waitTicks("render native flat silhouette from identical camera",30);
        action("capture flat native comparison",()->{check(Phase2AppearanceProbe.shapeOff(),"Disabled contour still drew");Phase2AppearanceProbe.capture(mc,output,"phase2_flat_front");});
        action("restore the saved contour and ordinary exploration mode",()->{
            Phase2AppearanceProbe.contour(mc,true);Phase2AppearanceProbe.explorationMode(mc);Phase2AppearanceProbe.beginShape();
        });
        waitFor("shaped renderer remains active in ordinary exploration",Phase2AppearanceProbe::shapedTorso);
        action("hold native walk mapping with shaped avatar",()->Phase2AppearanceProbe.beginWalk(mc));
        waitFor("actual walking and weighted mesh draws",()->Phase2AppearanceProbe.walked(mc));
        action("release walk mapping and record real displacement",()->Phase2AppearanceProbe.endWalk(mc));
        waitFor("player grounded before jump",()->mc.player.onGround());
        action("hold native jump mapping",()->Phase2AppearanceProbe.beginJump(mc));
        waitFor("actual upward movement with shaped mesh",()->Phase2AppearanceProbe.jumped(mc));
        action("release jump mapping",()->Phase2AppearanceProbe.endJump(mc));
        waitFor("normal landing",()->mc.player.onGround());
        serverAction("return to native appearance arena origin",RenderedClientSmoke::resetPosition);
        action("restore Epic Fight combat mode",()->Phase2AppearanceProbe.nativeMode(mc));
        serverAction("equip the actual WoM Agony weapon",p->Phase2AppearanceProbe.equipNativeWeapon(p,"agony"));
        waitFor("Agony native weapon and attack state synchronized",()->Phase2AppearanceProbe.nativeWeaponReady(mc,"agony"));
        action("request native Agony combo through real client skill API",()->Phase2AppearanceProbe.castCombo(mc,"agony"));
        serverAwait("Agony mapped animation executed on actual server",Phase2AppearanceProbe::serverCombo);
        waitFor("Agony mapped animation rendered with shaped torso",()->Phase2AppearanceProbe.clientCombo(mc));
        action("capture native Agony attack pose",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_agony"));
        for(int chainStep=1;chainStep<4;chainStep++){
            final int step=chainStep+1;
            waitFor("Agony client ready for native chain "+step,()->Phase2AppearanceProbe.nextComboReady(mc,"agony"));
            serverAwait("Agony server ready for native chain "+step,Phase2AppearanceProbe::nextComboReadyServer);
            action("request native Agony chain "+step,()->Phase2AppearanceProbe.nextCombo(mc,"agony"));
            serverAwait("Agony native chain "+step+" actual server animation",Phase2AppearanceProbe::serverCombo);
            waitFor("Agony native chain "+step+" rendered native weighted mesh",()->Phase2AppearanceProbe.clientCombo(mc));
        }
        action("capture native Agony final chain",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_agony_chain"));
        waitFor("recover from native Agony combo",()->Phase2AppearanceProbe.recovered(mc));
        action("audit native Agony innate slot and cost mapping",()->Phase2AppearanceProbe.recordInnateMapping(mc,"agony"));
        serverAction("prepare one native Agony innate charge in survival fixture",p->Phase2AppearanceProbe.prepareInnate(p,"agony"));
        waitFor("native Agony charge and grounded skill state synchronized",()->Phase2AppearanceProbe.innateReady(mc,"agony"));
        action("request native Agony innate activation",()->Phase2AppearanceProbe.castInnate(mc,"agony"));
        serverAwait("Agony native innate animation and resource payment",p->Phase2AppearanceProbe.serverInnate(p,"agony"));
        waitFor("Agony matching innate animation and shaped mesh",()->Phase2AppearanceProbe.clientInnate(mc,"agony"));
        action("capture native Agony innate frame",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_agony_innate"));
        waitFor("recover from native Agony innate",()->Phase2AppearanceProbe.recovered(mc)&&mc.player.onGround());
        serverAction("return to native arena after Agony innate",RenderedClientSmoke::resetPosition);
        serverAction("equip actual WoM Moonless",p->Phase2AppearanceProbe.equipNativeWeapon(p,"moonless"));
        waitFor("Moonless native weapon and attack state synchronized",()->Phase2AppearanceProbe.nativeWeaponReady(mc,"moonless"));
        action("request native Moonless combo through real client skill API",()->Phase2AppearanceProbe.castCombo(mc,"moonless"));
        serverAwait("Moonless mapped animation executed on actual server",Phase2AppearanceProbe::serverCombo);
        waitFor("Moonless mapped animation rendered with shaped torso",()->Phase2AppearanceProbe.clientCombo(mc));
        action("capture native Moonless attack pose",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_moonless"));
        for(int chainStep=1;chainStep<3;chainStep++){
            final int step=chainStep+1;
            waitFor("Moonless client ready for native chain "+step,()->Phase2AppearanceProbe.nextComboReady(mc,"moonless"));
            serverAwait("Moonless server ready for native chain "+step,Phase2AppearanceProbe::nextComboReadyServer);
            action("request native Moonless chain "+step,()->Phase2AppearanceProbe.nextCombo(mc,"moonless"));
            serverAwait("Moonless native chain "+step+" actual server animation",Phase2AppearanceProbe::serverCombo);
            waitFor("Moonless native chain "+step+" rendered native weighted mesh",()->Phase2AppearanceProbe.clientCombo(mc));
        }
        action("capture native Moonless final chain",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_moonless_chain"));
        waitFor("recover from native Moonless combo",()->Phase2AppearanceProbe.recovered(mc));
        action("audit native Moonless innate slot and cost mapping",()->Phase2AppearanceProbe.recordInnateMapping(mc,"moonless"));
        serverAction("prepare one native Moonless innate charge in survival fixture",p->Phase2AppearanceProbe.prepareInnate(p,"moonless"));
        waitFor("native Moonless charge and grounded skill state synchronized",()->Phase2AppearanceProbe.innateReady(mc,"moonless"));
        action("request native Moonless innate activation",()->Phase2AppearanceProbe.castInnate(mc,"moonless"));
        serverAwait("Moonless native innate animation and resource payment",p->Phase2AppearanceProbe.serverInnate(p,"moonless"));
        waitFor("Moonless matching innate animation and shaped mesh",()->Phase2AppearanceProbe.clientInnate(mc,"moonless"));
        action("capture native Moonless innate frame",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_moonless_innate"));
        waitFor("recover from native Moonless innate",()->Phase2AppearanceProbe.recovered(mc)&&mc.player.onGround());
        serverAction("return to native arena after Moonless innate",RenderedClientSmoke::resetPosition);
        serverAction("restore unarmored sword and shield for camera proof",p->{
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(net.minecraft.world.item.Items.SHIELD));
            resetPosition(p);
        });
        parkourPlan();
        cameraPlan();
        liveDefensePlan();
        handLifecyclePlan();
        action("switch shaped avatar to first-person",()->{Phase2AppearanceProbe.camera(mc,true);Phase2AppearanceProbe.beginShape();});
        waitFor("native first-person weighted arms submitted",Phase2AppearanceProbe::shapedFirst);
        waitTicks("render shaped first-person arms",30);
        action("capture shaped first person",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_shaped_first"));
        serverAction("restore previous contour equipment",Phase2AppearanceProbe::restore);
        serverAction("equip armor for contour fallback",p->Phase2AppearanceProbe.equipContour(p,true));
        waitTicks("allow armor equipment synchronization",20);
        action("audit armored native geometry",()->{Phase2AppearanceProbe.camera(mc,false);Phase2AppearanceProbe.beginShape();});
        waitFor("native armor preserves original covered silhouette",Phase2AppearanceProbe::armorFallback);
        waitTicks("render armor fallback",30);
        action("capture armored shape fallback",()->Phase2AppearanceProbe.captureShape(mc,output,"phase2_shaped_armor"));
        renderBudgetPlan();
        serverAction("restore original armor and held equipment",Phase2AppearanceProbe::restore);
        action("restore account skin and initial camera", () -> Phase2AppearanceProbe.reset(mc));
        planNativeAwakening();
        pressSlot(1, "combat off input");
        waitTicks("observe disabled combat input", 8);
        serverAction("combat off cannot cast", p -> {
            check(constructs(p) == 0, "Native combat off spawned constructs");
            check(!cooldown(p,"reinforcement_1")&&PowerRuntime.activeCount(p)==0,"Native combat off started a class buff or cooldown");
            check(HunterMana.current(p) >= manaBefore, "Native combat off spent mana: before=" + manaBefore
                    + ", current=" + HunterMana.current(p) + ", cachedMax=" + vars(p).Mana + ", nativeMax=" + HunterMana.maximum(p));
        });
        pressMapping("native combat toggle input", () -> SololevelingModKeyMappings.SKILL_CYCLE_BUTTON);
        waitFor("native combat mode synchronizes", () -> clientVars() != null && clientVars().combatmode);
        serverAwait("server sees native combat mode", p -> vars(p).combatmode);
        if (SlrAuraClientProbe.requested()) {
            serverAction("record original native progression before aura input", auraTrial::snapshot);
            action("prepare third-person native aura control", auraTrial::prepare);
            pressMapping("activate aura through native SLR key", auraTrial::mapping);
            waitFor("actual Auras client recognizes active aura", auraTrial::visible);
            action("record active native aura palette", auraTrial::observeOn);
            screenshot("slr_auras_on", -1);
            pressMapping("deactivate aura through native SLR key", auraTrial::mapping);
            waitFor("actual Auras client recognizes inactive aura", () -> !auraTrial.visible());
            action("record inactive native aura", auraTrial::observeOff);
            screenshot("slr_auras_off", -1);
            action("restore original camera after comparable aura captures", auraTrial::restoreCamera);
            serverAction("aura input preserves native vessel and progression", auraTrial::verifyUnchanged);
        }
        serverAction("enable real modern HUD in disposable native fixture",p->{
            originalNativeCustomHud=vars(p).CustomHUD;vars(p).CustomHUD=true;vars(p).syncPlayerVariables(p);
        });
        action("retain native legacy HUD preference",()->{
            originalNativeLegacyHud=SystemClientConfig.isLegacyOverlayEnabled();
            SystemClientConfig.setLegacyOverlayEnabled(false);
        });
        waitFor("native modern vitals and first skill page actually render",()->clientVars()!=null
                &&clientVars().CustomHUD&&nativeCombatDrawn(1));
        screenshot("native_combat_hud_page1",-1);
        action("desktop scale for native equipped skill screen",()->{mc.options.guiScale().set(1);mc.resizeDisplay();});
        pressMapping("open real native equipped abilities",()->SololevelingModKeyMappings.OPEN_PANEL);
        waitFor("actual native equipped abilities menu and scoped font",()->mc.screen instanceof EquippedAbilitiesScreen
                &&NativeCombatPresentation.usesCivicFont(mc.screen));
        waitTicks("native equipped menu opening animation",20);
        action("select native menu first page",()->{
            if(widgets(mc.screen.children()).stream().anyMatch(w->w.active&&w.visible&&w.getMessage().getString().equals("Page 1")))
                clickWidget("Page 1");
            check(nativeSkillMenuPage(1),"First native equipped skill page did not open");
        });
        screenCapture("native_equipped_slots_page1");
        action("switch actual native equipped menu to second page",()->clickWidget("Page 2"));
        action("native equipped menu retains second page and font",()->check(nativeSkillMenuPage(2)
                &&NativeCombatPresentation.usesCivicFont(mc.screen),"Native skill menu page or typography lost"));
        screenCapture("native_equipped_slots_page2");
        action("return to first native equipped menu page",()->clickWidget("Page 1"));
        action("close native equipped menu without editing slots",()->clickWidget("Close"));
        waitFor("native equipped menu closes through original lifecycle",()->mc.screen==null);
        action("restore ordinary HUD scale",()->{mc.options.guiScale().set(2);mc.resizeDisplay();});
        serverAction("opening native skill pages preserves actual equipment and combat mode",p->check(
                vars(p).combatmode&&vars(p).PskillPage==1&&ability("reinforcement_1").equals(NativeHunterAccess.equipped(p,1))
                        &&ability("super_strength_2").equals(NativeHunterAccess.equipped(p,16))&&!NativeHunterAccess.isSystemPlayer(p)
                        &&!cooldown(p,"reinforcement_1"),"Viewing native skill pages changed native class equipment, System eligibility, combat page or cooldown"));
        pressMapping("ordinary class native HUD page toggle",()->SololevelingModKeyMappings.USE_SKILL);
        waitFor("ordinary second class skill page synchronized",()->clientVars()!=null&&clientVars().PskillPage==2);
        waitFor("native modern vitals and second skill page actually render",()->nativeCombatDrawn(2));
        screenshot("native_combat_hud_page2",-1);
        pressMapping("return ordinary class HUD to first page",()->SololevelingModKeyMappings.USE_SKILL);
        waitFor("ordinary first class page restored",()->clientVars()!=null&&clientVars().PskillPage==1);
        serverAction("restore original native custom HUD preference",p->{
            vars(p).CustomHUD=originalNativeCustomHud;vars(p).syncPlayerVariables(p);
        });
        action("restore original native legacy HUD preference",()->SystemClientConfig.setLegacyOverlayEnabled(originalNativeLegacyHud));

        serverAction("restore ordinary native class before original System window fixture",p->closeMonarchQualification());
        waitFor("ordinary native class synchronizes original locked System",()->clientVars()!=null&&!clientVars().Player);
        action("native System remains locked before fixture grant",()->check(!nativeSlsWindow.allowed(),"Ordinary class gameplay changed native System access"));
        prepareClassTechniqueGroup(PowerFamily.SANS);
        serverAction("prepare temporary native System window fixture",p->{
            check(NativeHunterAccess.isSystemPlayer(p)&&com.huntersandgates.classes.HunterAdvancements.definition(p)
                    .filter(job->job.id().equals("judgment")).isPresent(),"Original System artwork fixture requires its actual earned native class job and claim");
            check(NativeHunterAccess.hasLearned(p,ability("bone_barrage")),"Sans skills missing before window test");
            check(NativeHunterAccess.equip(p,ability("bone_barrage"),1),"Cannot equip fixture Bone Barrage");
            check(NativeHunterAccess.equip(p,ability("shortcut"),2),"Cannot equip fixture Shortcut");
            check(NativeHunterAccess.equip(p,ability("gaster_blaster"),3),"Cannot equip fixture Gaster Blaster");
            vars(p).PskillPage=1;
            vars(p).syncPlayerVariables(p);
        });
        waitFor("temporary native System access and slots synchronized",()->clientVars()!=null&&clientVars().Player
                &&ability("bone_barrage").equals(NativeHunterAccess.equipped(mc.player,1))
                &&ability("shortcut").equals(NativeHunterAccess.equipped(mc.player,2))
                &&ability("gaster_blaster").equals(NativeHunterAccess.equipped(mc.player,3))
                &&nativeSlsWindow.allowed());
        action("open actual native equipped skills window",nativeSlsWindow::open);
        waitFor("native equipped skills window draws three original icons",nativeSlsWindow::ready);
        screenshot("native_sls_skills", -1);
        action("close actual native equipped skills window",nativeSlsWindow::close);
        waitFor("native equipped skills window closed",nativeSlsWindow::closed);
        serverAction("restore original native System access",p->{closeMonarchQualification();check(!NativeHunterAccess.isSystemPlayer(p),"Owned System fixture restores its exact original locked state");vars(p).syncPlayerVariables(p);});
        waitFor("original native System access restored",()->clientVars()!=null&&!clientVars().Player&&!nativeSlsWindow.allowed());

        prepareClassTechniqueGroup(PowerFamily.SANS);
        action("request actual appearance editor through client command",
                () -> mc.player.connection.sendCommand("hunterappearance edit"));
        waitFor("appearance editor opens via owner payload", () -> mc.screen instanceof PowerAppearanceScreen);
        action("select Crimson through appearance editor widget", () -> pressAppearanceButton("Crimson"));
        action("submit appearance draft through Apply widget", () -> pressAppearanceButton("Apply"));
        serverAwait("appearance editor saves Crimson via owner payload",
                p -> AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")));
        waitFor("appearance editor receives authoritative save acknowledgment",
                () -> mc.screen instanceof PowerAppearanceScreen && appearanceButton("Revert").active
                        && !appearanceButton("Apply").active);
        screenshot("appearance_studio", -1);
        action("close appearance editor", () -> pressAppearanceButton("Close"));
        waitFor("appearance editor returns to gameplay", () -> mc.screen == null);

        castWithCapture("bone_barrage", 1, PowerConstructEntity.BONE);
        serverAction("survival cast consumes native mana", p -> {
            check(HunterMana.current(p) < manaBefore, "Survival bone cast did not consume native mana");
            recordGalleryClassAdmission(p,PowerCatalog.get().abilities().get("bone_barrage"));
            manaBefore = HunterMana.current(p);
        });
        // A slow framebuffer capture can exceed the legal 60-tick cooldown.
        // Use the actual native hotbar handler twice in one server task for
        // an independent negative fixture. The first cast above still uses
        // actual client input and a rendered frame.
        serverAction("cooldown repeat does not spend twice", p -> {
            clearConstructs(p);
            AbilityCooldowns.clear(p, "huntersgates", "bone_barrage");
            refill(p);
            double before=HunterMana.current(p);
            net.solocraft.network.UseSkillMessage.pressAction(p,10,0);
            check(cooldown(p,"bone_barrage")&&constructs(p)>0&&HunterMana.current(p)<before,
                    "Native hotbar fixture did not start the first paid cast");
            double afterFirst=HunterMana.current(p);
            int firstCount=constructs(p);
            net.solocraft.network.UseSkillMessage.pressAction(p,10,0);
            check(cooldown(p,"bone_barrage")&&constructs(p)==firstCount
                            &&Math.abs(HunterMana.current(p)-afterFirst)<.0001,
                    "Same-tick cooldown-rejected cast spent mana or created constructs");
        });
        serverAction("prepare zero mana check", p -> {
            clearConstructs(p);
            AbilityCooldowns.clear(p, "huntersgates", "bone_barrage");
            vars(p).MP = 0;
            vars(p).syncPlayerVariables(p);
        });
        waitFor("zero mana synchronizes", () -> mc.player != null && NativeHunterAccess.mana(mc.player) < 1);
        pressSlot(1, "insufficient mana input");
        waitTicks("observe insufficient mana rejection", 5);
        serverAction("insufficient mana cannot create a cast", p -> {
            check(constructs(p) == 0, "Zero-mana input spawned a construct");
            check(!cooldown(p, "bone_barrage"), "Zero-mana rejection unexpectedly started cooldown");
            refill(p);
            check(NativeHunterAccess.equip(p, ability("gaster_blaster"), 16), "Equip page-two blaster");
        });
        waitFor("page two slot synchronizes", () -> ability("gaster_blaster").equals(NativeHunterAccess.equipped(mc.player, 16)));
        pressMapping("native skill page toggle", () -> SololevelingModKeyMappings.USE_SKILL);
        waitFor("second skill page synchronized", () -> clientVars() != null && clientVars().PskillPage == 2);
        waitFor("earned Soul Warden second-page beam slot synchronizes",()->ability("gaster_blaster").equals(NativeHunterAccess.equipped(mc.player,16)));
        // This legacy fixture tests a finite pulse. Progressive now correctly
        // stays lit at the separately seeded Transcendent stage.
        action("select cast-only Eye for transient fixture",()->mc.getConnection().sendCommand("hunterappearance eye mode cast_only"));
        serverAwait("cast-only Eye saved for transient fixture",p->AppearanceProfiles.eyeSettings(p).mode()==com.huntersandgates.appearance.SansEyeSettings.Mode.CAST_ONLY);
        waitFor("cast-only Eye decoded for transient fixture",com.huntersandgates.families.sans.clienttest.SansEyeClientProbe::legacyPulseOnlyReady);
        // Software OpenGL can miss a seven-tick beam while reading a prior
        // screenshot. Slow only the disposable shader fixture's simulation
        // clock; do not change the ability's actual tick durations or cooldowns.
        if(shaderEnvironment.usesActiveShaders())
            serverAction("slow isolated shader fixture for transient captures",p->fixtureTickRate(p,5));
        castWithCapture("gaster_blaster", 8, PowerConstructEntity.BLASTER);
        serverAction("observe actual earned native beam admission",p->recordGalleryClassAdmission(p,PowerCatalog.get().abilities().get("gaster_blaster")));
        action("actual blaster eye cue selected from synchronized owner",()->check(observedCrimsonEyeCue,
                "The real client cast did not resolve the player's Crimson eye cue"));
        action("actual player head layer submits Crimson eye vertices",()->check(NativeEyeLayerSmoke.crimsonBlasterSubmitted(),
                "No actual native player-head layer eye vertex submission was observed"));
        // A second real native cast is armed before input, independently of
        // the first screenshot's readback delay. Require a synchronized firing
        // construct in the actual capture frame, not an estimated local age.
        serverAwait("first blaster expires normally",p->constructs(p)==0);
        waitFor("first blaster eye cue expires",()->ClientEyeCues.current(mc.player)==null);
        serverAction("prepare independent blaster firing capture",p->{
            AbilityCooldowns.clear(p,"huntersgates","gaster_blaster");
            refill(p);
        });
        castWithCapture("gaster_blaster",8,PowerConstructEntity.BLASTER,"gaster_beam");
        serverAwait("blaster expires normally",p->constructs(p)==0);
        waitFor("expired cast removes player eye cue",()->ClientEyeCues.current(mc.player)==null);
        planSansFacingDirections();
        pressMapping("return to first skill page", () -> SololevelingModKeyMappings.USE_SKILL);
        waitFor("first skill page synchronized", () -> clientVars() != null && clientVars().PskillPage == 1);
        serverAction("prepare shortcut", p -> { resetPosition(p); refill(p); zBefore = p.getZ(); });
        pressSlot(2, "shortcut input");
        serverAwait("shortcut moves to supported ground", p -> p.getZ() > zBefore + 1 && p.getZ() <= zBefore + 6.01);
        waitFor("shortcut reaches local client", () -> mc.player != null && mc.player.getZ() > zBefore + 1);
        waitFor("actual Shortcut receives Crimson endpoint appearance", () -> {
            for(var entity:mc.level.entitiesForRendering()){
                if(entity instanceof PowerEffectEntity fx&&fx.style()==PowerEffectEntity.SHORTCUT
                        &&fx.colorArgb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.SHORTCUT)
                        &&fx.auraArgb()==SansAppearance.preset("crimson").opaqueArgb(SansAppearance.Channel.AURA)
                        &&fx.soulArgb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.SOUL)
                        &&fx.eyeArgb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.EYE)
                        &&fx.visualOwner().filter(mc.player.getUUID()::equals).isPresent()
                        &&fx.end().length()>1&&fx.end().length()<=6.01)return true;
            }
            return false;
        });
        serverAction("observe actual earned native Shortcut admission",p->recordGalleryClassAdmission(p,PowerCatalog.get().abilities().get("shortcut")));
        screenshot("shortcut", -1);
        if(shaderEnvironment.usesActiveShaders())
            serverAction("restore normal isolated simulation rate",p->fixtureTickRate(p,20));

        final double[] fighterBase={0,0};
        final java.util.List<UUID> fighterTargets=new ArrayList<>();
        prepareClassTechniqueGroup(PowerFamily.fromId("super_strength").orElseThrow());
        serverAction("record ordinary Fighter attribute baseline",p->{fighterBase[0]=p.getAttributeValue(Attributes.ATTACK_DAMAGE);fighterBase[1]=p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);});
        castWithCapture("super_strength_2",2,-1,"class_fighter_overpower");
        serverAction("Fighter reinforcement changes actual combat attributes",p->check(p.getAttributeValue(Attributes.ATTACK_DAMAGE)>fighterBase[0]
                &&p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)>fighterBase[1],"Actual paid Fighter buff did not change both authored attributes"));
        serverAction("prepare actual close-range Fighter targets",p->{spawnTarget(p,3);fighterTargets.add(targetId);
            fighterTargets.add(spawnAdditionalTarget(p,1.5,3).getUUID());fighterTargets.add(spawnAdditionalTarget(p,2.5,3).getUUID());});
        pressSlot(1,"Fighter cone input");
        serverAwait("Fighter strike damages all three actual native-valid targets",p->cooldown(p,"super_strength_1")
                &&fighterTargets.stream().allMatch(id->p.serverLevel().getEntity(id) instanceof Husk h&&h.getHealth()<h.getMaxHealth()));
        screenshot("class_fighter_strike",-1);

        serverAction("ordinary Fighter source cleanup restores original combat attributes",p->{
            // Native class/equipment/combat owners may update their own stats
            // after the earlier pre-cast sample. Isolate our exact modifier
            // against the CURRENT native baseline, without changing live
            // attributes, widening equality or assuming those owners froze.
            var source=ResourceLocation.fromNamespaceAndPath("huntersgates","super_strength_2");
            var attack=p.getAttribute(Attributes.ATTACK_DAMAGE);
            var knockback=p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            check(attack.getModifier(source)!=null&&knockback.getModifier(source)!=null,
                    "The genuinely paid Fighter source is still active before explicit cleanup");
            var expectedAttack=new net.minecraft.world.entity.ai.attributes.AttributeInstance(Attributes.ATTACK_DAMAGE,ignored->{});
            var expectedKnockback=new net.minecraft.world.entity.ai.attributes.AttributeInstance(Attributes.KNOCKBACK_RESISTANCE,ignored->{});
            expectedAttack.replaceFrom(attack);expectedKnockback.replaceFrom(knockback);
            expectedAttack.removeModifier(source);expectedKnockback.removeModifier(source);
            PowerCombat.clear(p);
            check(attack.getModifier(source)==null&&knockback.getModifier(source)==null
                            &&attack.getBaseValue()==expectedAttack.getBaseValue()&&knockback.getBaseValue()==expectedKnockback.getBaseValue()
                            &&new java.util.HashSet<>(attack.getModifiers()).equals(new java.util.HashSet<>(expectedAttack.getModifiers()))
                            &&new java.util.HashSet<>(knockback.getModifiers()).equals(new java.util.HashSet<>(expectedKnockback.getModifiers()))
                            &&attack.getValue()==expectedAttack.getValue()&&knockback.getValue()==expectedKnockback.getValue(),
                    "Closing the ordinary Fighter source restores its exact current native baseline and preserves every unrelated modifier: attack="+attack.getValue()+" expected="+expectedAttack.getValue()+" knockback="+knockback.getValue()+" expected="+expectedKnockback.getValue());clearTargets(p);
        });
        prepareClassTechniqueGroup(PowerFamily.SPIRIT_ARSENAL);
        castWithCapture("spirit_arsenal",1,PowerConstructEntity.SWORD);
        serverAction("observe actual earned native Creation admission",p->recordGalleryClassAdmission(p,PowerCatalog.get().abilities().get("spirit_arsenal")));
        serverAwait("sword formation finishes",p->constructs(p)==0);

        prepareClassTechniqueGroup(PowerFamily.fromId("barriers").orElseThrow());
        serverAction("prepare real shield block",p->{
            spawnTarget(p,3);p.getInventory().selected=0;p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHIELD));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));p.containerMenu.broadcastChanges();
        });
        waitFor("shield equipment synchronized",()->mc.player!=null&&mc.player.getMainHandItem().is(Items.SHIELD));
        action("hold native use key",()->{holdNativeUse=true;mc.options.keyUse.setDown(true);KeyMapping.click(mc.options.keyUse.getKey());});
        serverAwait("native shield enters blocking state",p->{check(p.getMainHandItem().is(Items.SHIELD),"Server fixture is not holding its synchronized shield");return p.isBlocking();});
        serverAction("actual native Tank shield preserves health without retired charge",p->{
            float health=p.getHealth();p.hurt(p.damageSources().mobAttack(target(p)),12.0f);
            check(p.getHealth()==health&&PowerCombat.kineticEnergy(p)==0&&!p.hasData(PowerProfiles.FAMILY),
                    "The real native shield blocks damage without reviving an independent Kinetic charge");
        });
        action("release native use key",()->{holdNativeUse=false;mc.options.keyUse.setDown(false);});
        serverAwait("shield use stops",p->!p.isUsingItem());
        serverAction("prepare native Tank strike aim",p->{resetPosition(p);target(p).setPos(.5,81,3);target(p).setDeltaMovement(Vec3.ZERO);target(p).setHealth(target(p).getMaxHealth());refill(p);});
        waitFor("Tank aim position synchronized",()->mc.player!=null&&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.01);
        pressSlot(2,"Tank Bulwark input");
        serverAwait("native Tank Bulwark damages target and pays its own cooldown",p->cooldown(p,"barriers_2")&&target(p).getHealth()<target(p).getMaxHealth());
        screenshot("class_tank_bulwark",-1);
        serverAction("retired Kinetic release cannot follow a legitimate native shield",p->{
            var name=ability("kinetic_release");NativeHunterAccess.learn(p,name);
            var state=vars(p).serializeNBT(p.registryAccess()).copy();float health=target(p).getHealth();int effects=PowerRuntime.activeCount(p);
            net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name);
            check(vars(p).serializeNBT(p.registryAccess()).equals(state)&&target(p).getHealth()==health&&PowerRuntime.activeCount(p)==effects
                    &&PowerCombat.kineticEnergy(p)==0&&!cooldown(p,"kinetic_release"),"A stale retired entry bypassed native Tank authority or spent resources");
            NativeHunterAccess.forget(p,name);settingsEvidence.put("retired_guard_rejected",true);
        });

        planFamilyGallery();
        com.huntersandgates.families.sans.clienttest.SansCastClientProbe.planEyeAcceptance(
                familyProbeHost(PowerCatalog.get().abilities().get(com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.SOURCE)));
        planFormationPerformance();
        prepareClassTechniqueGroup(PowerFamily.SANS);
        if (ModList.get().isLoaded("hunter_society")) {
            serverAwait("native society initialization completes", NativeSocietyClientProbe::ready);
            serverFixture("prepare registered native presentation identities", NativePresentationClientProbe::prepare);
            serverAwait("original native presentation policy adoption completes", NativePresentationClientProbe::serverReady);
            waitFor("extended registered nameplates and native skins synchronize", NativePresentationClientProbe::clientReady);
            action("observe synchronized public native nameplates", NativePresentationClientProbe::observeClientNames);
            screenshot("native_registered_nameplates", -1);
            serverAction("open actual native tablet for public roster", NativePresentationClientProbe::openTablet);
            waitFor("actual native tablet opens redesigned home", () -> mc.screen instanceof HunterTabletScreen tablet && tablet.hasFramedAppGrid());
            waitFor("tablet receives authenticated home records", () -> mc.screen instanceof HunterTabletScreen tablet && tablet.hasLiveHomeRecords());
            action("refresh tablet home through native control", () -> clickWidget("Refresh home"));
            waitFor("tablet refresh receives authenticated home records", () -> mc.screen instanceof HunterTabletScreen tablet && tablet.hasLiveHomeRecords());
            action("compact tablet shows authenticated national identity", () -> check(mc.screen instanceof HunterTabletScreen tablet&&tablet.hasCompactIdentityStrip(),"Compact identity strip absent"));
            screenCapture("hunter_tablet_home");
            action("resize tablet to wide layout", () -> {
                mc.options.guiScale().set(1); mc.resizeDisplay();
                check(mc.screen instanceof HunterTabletScreen tablet && tablet.hasDesktopApps() && tablet.hasFramedAppGrid(), "Tablet desktop framed app grid did not open");
            });
            screenCapture("hunter_tablet_home_wide");
            action("restore ordinary tablet GUI scale", () -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
            action("open tournaments from actual Hunter Tablet app", () -> clickWidget("Tournaments"));
            waitFor("tablet tournament page receives authoritative records", () -> societyReady(SocietyView.Page.TOURNAMENTS)
                    && !societyScreen().snapshot().rows().isEmpty());
            screenCapture("society_tournaments_tablet");
            action("return from tournaments to tablet home", () -> mc.screen.onClose());
            waitFor("tournament navigation preserves tablet home", () -> mc.screen instanceof HunterTabletScreen tablet
                    && tablet.hasFramedAppGrid() && tablet.hasLiveHomeRecords());
            action("open authorized native guild roster through tablet app", () -> clickWidget("Guild roster"));
            waitFor("actual native tablet viewer opens", this::isNativeHubScreen);
            waitFor("native guild roster receives four registered ranks", NativePresentationClientProbe::rosterReady);
            action("observe registered ranks in native roster", NativePresentationClientProbe::observeRoster);
            action("native tablet opens original dashboard without extra transform", () -> {
                check(NativeTabletShell.attached(mc.screen)&&!NativeTabletShell.framed(mc.screen),"Native dashboard was wrapped by default");
                check(NativeTabletShell.themedSurfaceCount(mc.screen)==0&&NativeTabletShell.themedLabelCount(mc.screen)==0,"Original dashboard was recolored");
            });
            screenCapture("native_registered_roster_original_default");
            action("optional native frame remains accessible", () -> {
                var hub=mc.screen;
                var event=new ScreenEvent.KeyPressed.Pre(hub,org.lwjgl.glfw.GLFW.GLFW_KEY_F,0,org.lwjgl.glfw.GLFW.GLFW_MOD_ALT);
                NeoForge.EVENT_BUS.post(event);
                check(event.isCanceled()&&mc.screen==hub&&NativeTabletShell.framed(hub),"Optional frame replaced native screen or failed to open");
            });
            waitFor("native tablet shell renders the actual roster", () -> NativeTabletShell.hasRenderedFrame(mc.screen));
            screenCapture("native_registered_roster");
            action("native tablet full-size control retains the original screen", () -> {
                var hub=mc.screen;
                var v=NativeTabletShell.viewport(hub);
                clickNativeFrame(v.fullX()+v.homeWidth()/2d,v.homeY()+8);
                check(mc.screen==hub&&NativeTabletShell.attached(hub)&&!NativeTabletShell.framed(hub),
                        "Full-size fallback replaced the original native Hub");
            });
            screenCapture("native_registered_roster_full_size");
            action("restore framed native tablet using its keyboard shortcut", () -> {
                var event=new ScreenEvent.KeyPressed.Pre(mc.screen,org.lwjgl.glfw.GLFW.GLFW_KEY_F,0,org.lwjgl.glfw.GLFW.GLFW_MOD_ALT);
                NeoForge.EVENT_BUS.post(event);
                check(event.isCanceled()&&NativeTabletShell.framed(mc.screen),"Native frame shortcut was not handled");
            });
            action("resize actual native roster to desktop tablet frame", () -> {
                mc.options.guiScale().set(1);mc.resizeDisplay();
                check(isNativeHubScreen()&&NativeTabletShell.framed(mc.screen),"Desktop native Hub lost its frame");
            });
            waitFor("desktop framed roster keeps authenticated records", NativePresentationClientProbe::rosterReady);
            screenCapture("native_registered_roster_wide");
            action("restore ordinary native roster GUI scale", () -> {mc.options.guiScale().set(2);mc.resizeDisplay();});
            waitFor("compact framed roster keeps authenticated records", NativePresentationClientProbe::rosterReady);
            action("click native Home tab through transformed pointer coordinates", () -> {
                // Pinned SLHS 1.0.11's 480x270 fixture: Home label at native x28,y33.
                var hub=mc.screen;var v=NativeTabletShell.viewport(hub);
                check(v.width()==480&&v.height()==270,"Native fixture viewport changed; update the real Home target");
                clickNativeFrame(v.actualX(28),v.actualY(33));
                check(mc.screen==hub,"Native tab click unexpectedly replaced the screen");
            });
            waitFor("native tab click receives a different authorized view", NativePresentationClientProbe::otherTabReady);
            screenCapture("native_tab_home");
            // These are the visible main-tab centers of the pinned native
            // 480x270 roster UI. Exercise the real pointer event path, not
            // synthetic records or direct requests for guessed tab IDs.
            record MainTab(String name,int x){}
            for(var tab:List.of(new MainTab("operations",88),new MainTab("emergency",130),
                    new MainTab("market",167),new MainTab("rankings",200))){
                action("open native "+tab.name()+" through framed main tab", () -> {
                    var hub=mc.screen;var v=NativeTabletShell.viewport(hub);
                    check(v.width()==480&&v.height()==270,"Pinned native main-tab viewport changed");
                    nativeTabBefore=NativePresentationClientProbe.currentNativeTab();
                    clickNativeFrame(v.actualX(tab.x()),v.actualY(33));
                    check(mc.screen==hub,"Native main tab replaced the authenticated screen");
                });
                waitFor("native "+tab.name()+" receives its authorized view",
                        () -> NativePresentationClientProbe.differentTabReady(nativeTabBefore));
                screenCapture("native_tab_"+tab.name());
            }
            action("return native page to tablet home through frame control", () -> {
                var v=NativeTabletShell.viewport(mc.screen);
                clickNativeFrame(v.homeX()+v.homeWidth()/2d,v.homeY()+8);
                check(mc.screen instanceof HunterTabletScreen,"Native frame Home did not return to the tablet");
            });
            waitFor("tablet home reloads authenticated records after native view", () -> mc.screen instanceof HunterTabletScreen tablet&&tablet.hasLiveHomeRecords());
            action("reopen native roster from returned tablet home", () -> clickWidget("Guild roster"));
            waitFor("returned tablet still opens the authorized native roster", NativePresentationClientProbe::rosterReady);
            action("close actual native tablet viewer", () -> mc.screen.onClose());
            waitFor("native tablet closes to the world", () -> mc.screen == null);
            serverAction("restore fixture item after native tablet", NativePresentationClientProbe::closeTablet);
            serverAwait("national rankings observe registered native identities", NativePresentationClientProbe::observeCountryRankings);
            registeredCountryPlan();
            serverAction("release finished player class fixture before the unique native NPC advancement",p->closeMonarchQualification());
            serverFixture("prepare managed native NPC combat fixture", NativeSocietyClientProbe::prepareCombat);
            action("arm actual native hunter caster motion",()->{
                npcCasterProbe.arm(NativeSocietyClientProbe.casterEntityId());
                armedFamilyFrames.put("probe_gaster_blaster_native_hunter_cast",new ArmedFamilyFrame(
                        "gaster_blaster",npcCasterProbe::gestureReady,npcCasterProbe::details));
            });
            action("arm native NPC blaster framebuffer capture", () -> beginCapture("npc_gaster_blaster", PowerConstructEntity.BLASTER));
            waitFor("exact native Hunter is tracked and drawn by its installed renderer",npcCasterProbe::clientReady);
            serverAction("give native NPC its hostile target", NativeSocietyClientProbe::startCombat);
            serverAwait("native NPC casts through existing combat AI", NativeSocietyClientProbe::observeCast);
            waitFor("native NPC blaster rendered screenshot", () -> screenshots.containsKey("npc_gaster_blaster"));
            waitFor("actual native NPC caster gesture screenshot",()->screenshots.containsKey("probe_gaster_blaster_native_hunter_cast"));
            serverAwait("native NPC beam damages target with native fatigue cost", NativeSocietyClientProbe::observeDamage);
            serverFixture("release completed native NPC advancement and prepare ordinary Mage persistence",NativeSocietyClientProbe::retireRareAndPrepareClassPersistence);
            action("arm actual native Mage class projectile",()->beginCapture("npc_class_mage",PowerConstructEntity.SPELL));
            serverAction("give ordinary native Mage its hostile target",NativeSocietyClientProbe::startCombat);
            serverAwait("ordinary native Mage casts through its existing combat AI",NativeSocietyClientProbe::observeCast);
            waitFor("ordinary native Mage class projectile screenshot",()->screenshots.containsKey("npc_class_mage"));
            serverAwait("ordinary native Mage paid projectile damages actual target",NativeSocietyClientProbe::observeDamage);
            serverAction("native NPC growth saved with native profile",NativeSocietyClientProbe::beforeSave);
            prepareClassTechniqueGroup(PowerFamily.SANS);
            serverFixture("prepare managed native Tank class fixture", NativeTankGuardClientProbe::prepare);
            action("arm native NPC Tank Bulwark framebuffer capture", () -> beginCapture("npc_tank_bulwark", NATIVE_TANK_EFFECT_CAPTURE));
            serverAction("actual native NPC Tank guard cannot create retired charge", NativeTankGuardClientProbe::earnGuard);
            serverAwait("native NPC Tank AI pays once for actual class Bulwark", NativeTankGuardClientProbe::observeBulwark);
            waitFor("native NPC Tank Bulwark rendered screenshot", () -> screenshots.containsKey("npc_tank_bulwark"));
            serverAction("native Tank class state saved without retired charge", NativeTankGuardClientProbe::beforeSave);
            serverAction("release player native job before unique Healer advancement scene",p->closeMonarchQualification());
            serverFixture("prepare mixed native squad encounter", NativeSquadClientProbe::prepare);
            serverAction("start mixed native squad encounter", NativeSquadClientProbe::start);
            serverAwait("native squad heals ally before custom offense", NativeSquadClientProbe::observeHeal);
            waitFor("native squad healing synchronizes to client", () -> clientEntity(NativeSquadClientProbe.allyEntityId())
                    instanceof net.minecraft.world.entity.LivingEntity ally && ally.getHealth() >= NativeSquadClientProbe.healedAllyHealth());
            screenshot("npc_squad_heal", -1);
            action("arm native squad blaster framebuffer capture", () -> beginCapture("npc_squad_beam", PowerConstructEntity.BLASTER));
            serverAwait("native squad custom offense waits for native heal cooldown", NativeSquadClientProbe::observeCast);
            waitFor("native squad blaster rendered screenshot", () -> screenshots.containsKey("npc_squad_beam"));
            serverAwait("native squad defeats adopted hostile with attributed beam", NativeSquadClientProbe::observeDefeat);
            screenshot("npc_squad_defeat", -1);
            // The pinned Goblin King keeps its corpse for 80 native ticks. The
            // ordinary 120-second serverAwait budget covers that full animation.
            serverAwait("native squad corpse clears naturally before loot capture", NativeSquadClientProbe::observeLootReady);
            waitFor("native squad corpse removal synchronizes before loot capture", () ->
                    clientEntity(NativeSquadClientProbe.targetEntityId()) == null
                            && clientEntity(NativeSquadClientProbe.observedLootId()) instanceof net.minecraft.world.entity.item.ItemEntity);
            serverAction("view actual native enemy loot after squad defeat", p -> {
                var loot = p.serverLevel().getEntity(NativeSquadClientProbe.observedLootId());
                check(loot instanceof net.minecraft.world.entity.item.ItemEntity, "The native enemy drop must remain a real item entity");
                // Move only the observer, keeping beyond the player's pickup box.
                lootViewPosition = new Vec3(loot.getX(), 81, loot.getZ() - 2.25);
                p.connection.teleport(lootViewPosition.x, lootViewPosition.y, lootViewPosition.z, 0, 0);
                p.setDeltaMovement(Vec3.ZERO);
            });
            waitFor("native loot viewpoint synchronizes", () -> mc.player != null && lootViewPosition != null
                    && mc.player.position().distanceToSqr(lootViewPosition) < .01);
            screenshot("npc_squad_loot", NATIVE_LOOT_CAPTURE);
            serverAction("finish mixed native squad encounter", NativeSquadClientProbe::finish);
            // Leave the ordinary player restored by the prior Job scope in
            // place for Association assessment, enrollment and withdrawal.
        }
        if (ModList.get().isLoaded("hunter_society")) {societyPlan();phonePlan();}
        action("prepare actual Green Slime render camera", () -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        serverAction("spawn licensed Green Slime for rendered mesh proof", p -> {
            clearTargets(p);
            clearConstructs(p);
            resetPosition(p);
            var slime=com.huntersandgates.bestiary.MonsterEntities.GREEN_SLIME.get().create(p.serverLevel());
            check(slime!=null,"Cannot create slime render fixture");
            slime.setPos(.5,81,5);
            slime.setYRot(180);
            slime.setNoAi(true);
            slime.setNoGravity(true);
            slime.setPersistenceRequired();
            check(p.serverLevel().addFreshEntity(slime),"Cannot spawn actual slime");
            phase6SlimeId=slime.getUUID();
        });
        waitFor("original skinned slime renderer emits actual idle mesh", () ->
            clientEntity(phase6SlimeId) instanceof com.huntersandgates.bestiary.GreenSlimeEntity
            && com.huntersandgates.client.GreenSlimeRigRenderer.observed(phase6SlimeId,
                com.huntersandgates.bestiary.SlimeRig.Clip.IDLE));
        screenshot("phase6_green_slime_original_mesh",-1);
        serverAction("remove isolated Green Slime render fixture", p -> {
            var slime=p.serverLevel().getEntity(phase6SlimeId);
            if(slime!=null)slime.discard();
        });
        serverAction("native authored ore gallery placement and finite extraction", NativeGateDepositClientProbe::run);
        serverAction("actual SLR generators allocate exact D-S ore budgets without refill", NativeOreTrialClientProbe::run);
        serverAction("actual Curios equipped artifact activation and shared cooldown",CuriosArtifactClientProbe::run);
        sanctuaryPlan();
        serverAction("actual upper-rank Expansion gate binding and native layout survey", NativeExpansionLayoutClientProbe::run);
        // Real admission goes first: the direct upper-generation fixture
        // can retire native site reservations and generation guards, so never
        // run it before an asynchronous gate's actual admission callback.
        for(String rank:List.of("SS","NATIONAL","GOD")){
            serverAction("upper native "+rank+" begin gate entry",p->NativeExpansionOutcropClientProbe.begin(p,rank));
            serverAwait("upper native "+rank+" native Society prompt",NativeExpansionOutcropClientProbe::awaitPrompt);
            serverAwait("upper native "+rank+" native Solo confirmation",NativeExpansionOutcropClientProbe::awaitConfirmation);
            serverAwait("upper native "+rank+" automatic outcrops and survival extraction",NativeExpansionOutcropClientProbe::awaitAndMine);
            serverAwait("upper native "+rank+" Society raid cleanup",NativeExpansionOutcropClientProbe::awaitRaidCleanup);
        }
        serverAction("native upper generation and explicit finite outcrop allocator replay", NativeUpperGeneratedOreProbe::run);
        com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.beforeSave(
                familyProbeHost(PowerCatalog.get().abilities().get(com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.SOURCE)));
        for (var species : com.huntersandgates.monster.MonsterSocietyState.Species.values()) {
            serverAction("prepare monster species gallery " + species.name(),p -> MonsterClientProbe.prepareSpecies(p,species));
            waitFor("monster species synchronized " + species.name(),MonsterClientProbe::clientReady);
            waitFor("monster species rendered " + species.name(),MonsterClientProbe::frameReady);
            screenshot("monster_" + species.name().toLowerCase(java.util.Locale.ROOT),-1);
        }
        action("all monster species and living cores rendered",MonsterClientProbe::observeGallery);
        serverAction("prepare exceptional monster renderer",MonsterClientProbe::prepareExceptional);
        waitFor("exceptional monster synchronized",MonsterClientProbe::clientReady);
        waitFor("exceptional monster rendered",MonsterClientProbe::frameReady);
        screenshot("monster_exceptional",-1);
        action("exceptional monster native model rendered",MonsterClientProbe::observeExceptionalGallery);
        serverAction("remove monster gallery bodies",MonsterClientProbe::cleanupGallery);
        serverAction("prepare native monster intelligence combat",NativeIntelligenceClientProbe::prepare);
        serverAwait("native intelligence combat arena and ordinary creature settle",NativeIntelligenceClientProbe::awaitSettled);
        waitFor("native intelligence creature synchronizes with its ordinary renderer",NativeIntelligenceClientProbe::clientReady);
        action("arm actual native intelligence firing frame",() -> beginCapture(NativeIntelligenceClientProbe.SCREENSHOT,PowerConstructEntity.BLASTER));
        serverAwait("cast one paid blaster at the ordinary native creature",NativeIntelligenceClientProbe::castWhenReady);
        serverAwait("ordinary native ticks complete delayed movement and actual beam outcome",NativeIntelligenceClientProbe::awaitOutcome);
        waitFor("native intelligence firing screenshot saved",() -> screenshots.containsKey(NativeIntelligenceClientProbe.SCREENSHOT));
        serverAction("begin separate native intelligence frame sweep",NativeIntelligenceClientProbe::beginSweep);
        for (var sophistication : com.huntersandgates.monster.intelligence.model.IntelligenceSettings.Sophistication.values()) {
            for (var retention : com.huntersandgates.monster.intelligence.model.IntelligenceSettings.Retention.values()) {
                String preset = sophistication.name()+"/"+retention.name();
                serverAction("apply native intelligence frame preset "+preset,p -> NativeIntelligenceClientProbe.beginPreset(p,sophistication,retention));
                waitFor("twenty actual native creature frame intervals "+preset,NativeIntelligenceClientProbe::presetFrameReady);
                serverAction("verify native creature and budget for timed preset "+preset,NativeIntelligenceClientProbe::completePreset);
            }
        }
        serverAction("restore original intelligence settings after timed frame sweep",NativeIntelligenceClientProbe::endSweep);
        serverAction("clean up native intelligence combat fixture",NativeIntelligenceClientProbe::cleanup);
        if (ModList.get().isLoaded("hunter_society")) {
            serverAction("ordinary world history remains absent", NativeHistoryClientProbe::absent);
            serverAction("owner enables history through the real command", NativeHistoryClientProbe::enable);
            serverAction("publish disposable history UI reports through native civic ledger", NativeHistoryClientProbe::publish);
            serverAwait("native history archives publications and excludes private records", NativeHistoryClientProbe::ready);
            serverAction("native gate escape supplies public Association report",NativeSocietyMonsterClientProbe::prepare);
            serverAwait("real native scheduler owns the reported breach",NativeSocietyMonsterClientProbe::awaitSchedulerResponse);
            openSocietyPlan("monster response"); societyPage(SocietyView.Page.ASSOCIATION);
            action("show actual native monster response card",() -> scrollSocietyRow(NativeSocietyMonsterClientProbe.rowId()));
            waitTicks("render public monster response card",3);
            screenCapture("society_monster_response");
            action("native monster response card rendered",NativeSocietyMonsterClientProbe::shown);
            action("open actual reported incident",()->clickSocietyRowAction(NativeSocietyMonsterClientProbe.rowId(),"Incident details"));
            screenCapture("society_incident_summary");
            action("open witnessed region map",()->clickWidget("Witness map"));
            action("verify incident map is open",()->check(mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen detail
                    &&detail.showingMap()&&detail.displays(NativeSocietyMonsterClientProbe.rowId()),"Wrong incident map"));
            screenCapture("society_incident_map");
            action("return to authorized Association page",()->mc.screen.onClose());
            action("scroll actual crisis into view for command center",()->scrollSocietyRow(NativeSocietyMonsterClientProbe.rowId()));
            waitTicks("render public incident command control",3);
            action("open command center on actual reported breach",()->clickSocietyRowAction(NativeSocietyMonsterClientProbe.rowId(),"Command center"));
            action("verify regional command selection",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen command
                    &&command.showingRegionalMap()&&command.incidentCount()>=1
                    &&command.selectedId().equals(NativeSocietyMonsterClientProbe.rowId()),"Command center lost the native reported incident"));
            screenCapture("society_command_regional");
            action("open live operations for the actual reported incident",()->clickWidget("Live operations"));
            waitFor("actual loaded incident terrain received",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.displays(NativeSocietyMonsterClientProbe.rowId())&&operations.received()&&operations.sampleCount()>0);
            action("live terrain reads never confirm a dispatch",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&!operations.confirmingDispatch(),"Opening live terrain must not confirm an emergency request"));
            screenCapture("society_command_live_terrain");
            waitFor("owner can request reinforcement on the observed native incident",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.dispatchAvailable()&&!operations.pending());
            serverAction("prepare positive native Hunter candidate projection",NativeSocietyMonsterClientProbe::preparePickerCandidates);
            waitFor("real eligible candidates reach the live client",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.dispatchAvailable()&&!operations.pending()&&operations.currentEligibleCandidateCount()>=2);
            operationsClick("open exact native Hunter picker without a request",Set.of("Select Hunter"),
                    operations->operations.dispatchAvailable()&&operations.currentEligibleCandidateCount()>=2,
                    (operations,selectedBefore)->{
                check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen,
                        "Hunter picker replaced the incident screen");
                check(operations.showingHunterPicker()&&!operations.confirmingDispatch()&&!operations.pending(),
                        "Opening the Hunter picker must be a read-only local action");
                check(operations.pickerCandidateCount()>=2&&operations.pickerCandidateCount()<=12&&operations.pickerHasSelection(),
                        "Positive picker must receive the actual native candidate list and initial exact identity");
                var requestButton=widgets(mc.screen.children()).stream().filter(widget->widget.visible
                        &&java.util.Set.of("Request selected Hunter","Request Hunter").contains(widget.getMessage().getString()))
                        .findFirst().orElseThrow(()->new IllegalStateException("Missing targeted Hunter request control"));
                check(requestButton.active==operations.pickerCanRequest(),
                        "Targeted request control contradicts the live candidate selection");
                int visible=operations.pickerVisibleRows();
                check(visible>=2&&visible<=8&&visible<=operations.pickerCandidateCount(),"Positive Hunter roster page is invalid");
                {
                    int index=operations.pickerFirstIndex()+visible-1;
                    String prefix="#"+(index+1)+" ";
                    var row=widgets(mc.screen.children()).stream().filter(widget->widget.active&&widget.visible
                            &&widget.getMessage().getString().startsWith(prefix)).findFirst()
                            .orElseThrow(()->new IllegalStateException("Missing visible Hunter roster row"));
                    clickWidget(row,"Select exact Hunter roster row");
                    check(operations.pickerSelectedIndex()==index&&!operations.confirmingDispatch()&&!operations.pending(),
                            "Direct row selection changed the wrong Hunter or submitted a command");
                }
            });
            screenCapture("society_command_hunter_picker");
            waitFor("exact selected Hunter remains available for review",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.showingHunterPicker()&&operations.pickerCanRequest()&&!operations.pending());
            operationsClick("review the exact selected native Hunter without submission",Set.of("Request selected Hunter","Request Hunter"),
                    operations->operations.showingHunterPicker()&&operations.pickerCanRequest()&&!operations.confirmingDispatch(),
                    (operations,selectedBefore)->{
                check(operations.confirmingDispatch()&&!operations.pending()&&operations.pickerSelectedIndex()==selectedBefore,
                        "Exact Hunter review changed selection or submitted a command");
            });
            screenCapture("society_command_hunter_picker_review");
            operationsClick("dismiss exact Hunter review without submission","Cancel request",
                    operations->operations.showingHunterPicker()&&operations.confirmingDispatch()&&!operations.confirmingRecall());
            waitFor("picker can return to the same incident",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.showingHunterPicker()&&!operations.pending()&&!operations.confirmingDispatch());
            operationsClick("return from Hunter picker to live map","Map",
                    operations->operations.showingHunterPicker()&&!operations.confirmingDispatch());
            serverAction("Hunter picker leaves the native dispatch queue untouched",NativeSocietyMonsterClientProbe::pickerUnchanged);
            waitFor("native dispatch remains available after picker",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&!operations.showingHunterPicker()&&operations.dispatchAvailable()&&!operations.pending());
            operationsClick("open emergency dispatch confirmation","Request reinforcement",
                    operations->!operations.showingHunterPicker()&&operations.dispatchAvailable()&&!operations.confirmingDispatch());
            action("verify the request is only a local confirmation",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.confirmingDispatch()&&!operations.pending(),"Opening a dispatch confirmation must not submit a request"));
            screenCapture("society_command_dispatch_review");
            operationsClick("dismiss the unsubmitted reinforcement request","Cancel request",
                    operations->!operations.showingHunterPicker()&&operations.confirmingDispatch()&&!operations.confirmingRecall());
            serverAction("dismissed confirmation leaves the native queue untouched",NativeSocietyMonsterClientProbe::reviewDismissed);
            waitFor("dispatch is still available after dismissal",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.dispatchAvailable()&&!operations.pending());
            operationsClick("review emergency dispatch again","Request reinforcement",
                    operations->!operations.showingHunterPicker()&&operations.dispatchAvailable()&&!operations.confirmingDispatch());
            operationsClick("submit owner-confirmed native reinforcement request","Confirm request",
                    operations->!operations.showingHunterPicker()&&operations.dispatchAvailable()
                            &&operations.confirmingDispatch()&&!operations.confirmingRecall());
            waitFor("owner request receives actual native status",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()
                    &&java.util.Set.of("QUEUED","DISPATCHED","NO_ADDITIONAL_TEAM").contains(operations.dispatchStatus()));
            serverAwait("native callback consumes authenticated owner request",NativeSocietyMonsterClientProbe::consumeOwnerRequest);
            waitFor("live client can refresh native dispatch receipt",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&!operations.pending());
            operationsClick("refresh current native responder positions","Refresh",operations->!operations.confirmingDispatch());
            waitFor("live client receives native dispatch receipt",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()
                    &&java.util.Set.of("DISPATCHED","NO_ADDITIONAL_TEAM").contains(operations.dispatchStatus()));
            waitFor("native responder positions visible on the live terrain map",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&operations.responderCount()>0&&operations.onMapResponderCount()>0);
            screenCapture("society_command_dispatch_receipt");
            operationsClick("read the current native response telemetry","Details",
                    operations->operations.received()&&!operations.showingDetails()&&!operations.confirmingDispatch());
            action("verify live report details",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.showingDetails()&&operations.received(),"Live operations detail lost the server observation"));
            screenCapture("society_command_live_details");
            operationsClick("return to live map for withdrawal","Map",
                    operations->operations.showingDetails()&&!operations.confirmingDispatch());
            waitFor("owner can recall current physical native response",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.recallAvailable()&&!operations.pending());
            operationsClick("review actual native team recall","Recall team",
                    operations->operations.recallAvailable()&&!operations.confirmingDispatch());
            action("recall review remains local until confirmed",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.confirmingRecall()&&!operations.pending(),"Recall review must not submit a mutation"));
            screenCapture("society_command_recall_review");
            operationsClick("submit owner-confirmed native withdrawal request","Confirm recall",
                    operations->operations.recallAvailable()&&operations.confirmingRecall());
            waitFor("client receives authenticated withdrawal command status",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()
                    &&java.util.Set.of("QUEUED","WITHDRAWN","NO_WITHDRAWAL").contains(operations.dispatchStatus()));
            serverAwait("native callback consumes owner recall and holds actual identities",NativeSocietyMonsterClientProbe::consumeOwnerRecall);
            waitFor("client receives actual native withdrawal receipt",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()&&operations.dispatchStatus().equals("WITHDRAWN")&&operations.withdrawnCount()>0);
            screenCapture("society_command_recall_receipt");
            action("return to the same incident command view",()->mc.screen.onClose());
            action("verify retained regional command selection",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen command
                    &&command.selectedId().equals(NativeSocietyMonsterClientProbe.rowId()),"Live view changed the selected incident"));
            action("inspect the selected breach witness locations",()->clickWidget("Witness map"));
            action("verify witnessed command view",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen command
                    &&command.showingWitnessMap()&&command.selectedId().equals(NativeSocietyMonsterClientProbe.rowId()),
                    "Command center did not retain the selected reported incident"));
            screenCapture("society_command_witnesses");
            action("read exact command report",()->clickWidget("Report"));
            screenCapture("society_command_report");
            action("return from read-only command center",()->mc.screen.onClose());
            action("verify retained Association response",()->check(societyReady(SocietyView.Page.ASSOCIATION),"Command view changed the directory request"));
            action("close monster response page",() -> mc.setScreen(null));
            serverAwait("actual native incident offers eligible scout objective", NativeHistoryClientProbe::scoutReady);
            serverAction("accept exact native incident reconnaissance", NativeHistoryClientProbe::acceptScout);
            serverAction("survey the real living escaped monster", NativeHistoryClientProbe::surveyScout);
            serverAwait("actual native incident offers eligible defense objective",NativeHistoryClientProbe::defenseReady);
            serverAction("accept defense through the real command",NativeHistoryClientProbe::acceptDefense);
            serverAction("defeat the original escapee with player attributed damage",NativeHistoryClientProbe::defeatDefense);
            serverAwait("native casualty and private defense receipt are committed once",NativeHistoryClientProbe::defenseRecorded);
            serverAction("confirmed defeat closes disposable response fixture",NativeSocietyMonsterClientProbe::cleanup);
            serverAwait("actual native response settles before ending fixture protection",NativeSocietyMonsterClientProbe::responseSceneSettled);
            serverAwait("resolved response actors leave the independent survivor test area",NativeSocietyMonsterClientProbe::responseSceneIsolated);
            historyArchivePlan();
        }
        serverAction("prepare production monster owner command and persistence fixture",MonsterClientProbe::preparePersistence);
        if (ModList.get().isLoaded("hunter_society"))
            serverAction("owner gate commands prepare persisted entry permissions", NativeGateRightsClientProbe::beforeSave);
        serverAction("save native progress before reconnect", p -> {
            clearTargets(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            savedFamily=p.hasData(PowerProfiles.FAMILY)?p.getData(PowerProfiles.FAMILY):null;
            savedNativeJob=com.huntersandgates.classes.HunterAdvancements.definition(p).orElseThrow().id();
            savedSystem=NativeHunterAccess.isSystemPlayer(p);
            savedClass = NativeHunterAccess.hunterClass(p).toString();
            savedRank = NativeHunterAccess.rank(p);
            check(savedSystem&&savedNativeJob.equals("judgment")&&galleryMonarchQualification!=null&&savedFamily==null,
                    "Later rare gameplay uses its actual scoped native job/claim, never an independent family or implicit ordinary-class System unlock");
            var policy = PowerPolicyServer.snapshot(p);
            check(savedPolicy.equals(policy.policy()), "Power gameplay changed the configured world rules");
            savedPolicyRevision = policy.revision();
            settingsEvidence.put("saved_revision", savedPolicyRevision);
            var countries = CountryServer.snapshot(p);
            savedCountryRevision = countries.revision();
            savedCitizenship = countries.player();
            savedCountryGeometry = countryGeometry(countries);
            countryEvidence.put("saved_revision", savedCountryRevision);
            if (ModList.get().isLoaded("hunter_society")) {
                NativeSocietyServicesClientProbe.beforeSave(p);
                NativePlayerAcademyClientProbe.beforeSave(p);
                NativeGuildAdministrationClientProbe.beforeSave(p);
            }
        });
        if (ModList.get().isLoaded("hunter_society"))
            serverAction("save actual native tournament enrollment before disconnect",NativeTournamentEnrollmentClientProbe::beforeSave);
        serverAction("refill independent reconnect combat after limiter proof", p -> {
            if (ModList.get().isLoaded("hunter_society")) NativeTournamentClientProbe.reconnectCombatReady(p);
            refill(p);
        });
        castWithCapture("gaster_blaster", 3, PowerConstructEntity.BLASTER, "reconnect_gaster_fixture");
        serverAction("monster survivor injury saved before actual disconnect",MonsterClientProbe::beforeSave);
        action("persist selected appearance before actual disconnect", () -> {
            Phase2AppearanceProbe.installProject(mc, output);
            Phase2AppearanceProbe.beforeDisconnect();
        });
        phoneBeforeSave();
        serverAction("stage actual earned native job and archive save before world disconnect",this::detachClassQualificationForRejoin);
        action("save and disconnect actual singleplayer session", () -> {
            reloading = true;
            disconnectTestWorld();
        });
        waitFor("world fully disconnected", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen saved test world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder, () -> fail(new IllegalStateException("Saved client test world did not reopen"))));
        waitFor("saved singleplayer rejoins", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("request diagnostics through actual rejoined connection", () -> IntegrationDiagnosticClientProbe.rejoin(mc));
        waitFor("rejoined diagnostics receive current owner observations", () -> IntegrationDiagnosticClientProbe.ready(mc));
        action("show rejoined diagnostics at ordinary GUI scale", () -> IntegrationDiagnosticClientProbe.scale(mc, 2));
        screenCapture("integration_diagnostics_rejoined");
        action("restore rejoined diagnostics view without edits", () -> IntegrationDiagnosticClientProbe.finishRejoin(mc));
        serverAction("native emergency quest rule survives actual rejoin", p -> observeNativeEmergencyQuestFixture(p,"rejoined"));
        waitFor("saved selected appearance reloaded", () -> Phase2AppearanceProbe.rejoined(mc));
        serverAction("equip rejoined unarmored contour fixture",p->Phase2AppearanceProbe.equipContour(p,false));
        waitTicks("allow rejoined equipment to synchronize",20);
        action("restore native renderer mode after rejoin",()->{Phase2AppearanceProbe.nativeMode(mc);Phase2AppearanceProbe.beginShape();});
        waitFor("rejoined native weighted body geometry submitted",Phase2AppearanceProbe::shapedTorso);
        waitTicks("render rejoined selected appearance", 30);
        action("capture rejoined appearance and restore account skin", () -> {
            Phase2AppearanceProbe.captureShape(mc, output, "phase2_rejoined");
            Phase2AppearanceProbe.reset(mc);
        });
        serverAction("restore equipment after saved contour proof",Phase2AppearanceProbe::restore);
        phoneAfterReconnect();
        serverAction("family and native progress survive actual reconnect", p -> {
            check(p.hasData(PowerProfiles.FAMILY)==(savedFamily!=null)&&(savedFamily==null||savedFamily.equals(p.getData(PowerProfiles.FAMILY))),
                    "Exact legacy family attachment presence and contents changed after saving and reconnecting");
            check(com.huntersandgates.classes.HunterAdvancements.definition(p).filter(job->job.id().equals(savedNativeJob)).isPresent(),
                    "Actual earned native job and unique world claim changed after saving and reconnecting");
            check(AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")), "Saved cosmetic profile changed after reconnect");
            check(savedClass.equals(NativeHunterAccess.hunterClass(p).toString()), "Native class changed after reconnect");
            check(savedRank.equals(NativeHunterAccess.rank(p)), "Native rank changed after reconnect");
            check(NativeHunterAccess.hasLearned(p, ability("gaster_blaster")), "Native learned skill was not saved");
            check(NativeHunterAccess.isSystemPlayer(p)==savedSystem,"Actual native System state changed across saved-world reconnect");
            hunterClassEvidence.put("saved_native_job",savedNativeJob);hunterClassEvidence.put("saved_system_player",savedSystem);
            hunterClassEvidence.put("saved_native_class",savedClass);hunterClassEvidence.put("no_family_assignment",savedFamily==null);
            hunterClassEvidence.put("saved_player_uuid",p.getUUID().toString());
            hunterClassEvidence.put("saved_native_vessel",com.huntersandgates.classes.HunterAdvancements.definition(p).orElseThrow().nativeVesselId());
            hunterClassEvidence.put("native_job_and_claim_saved",true);
            check(constructs(p) == 0, "Transient constructs restored from save");
            check(PowerCombat.kineticEnergy(p) == 0, "Transient energy restored from save");
        });
        if (ModList.get().isLoaded("hunter_society")) {
            serverAction("native NPC growth survives actual reconnect", NativeSocietyClientProbe::afterReconnect);
            serverAction("native NPC family and cooldown survive actual reconnect", NativeSocietyClientProbe::afterPowerReconnect);
            serverAction("native Tank class and cooldown survive actual reconnect", NativeTankGuardClientProbe::afterReconnect);
            serverAction("native tournament enrollment survives actual reconnect",NativeTournamentEnrollmentClientProbe::afterReconnect);
            serverAction("native guild administration survives actual reconnect",NativeGuildAdministrationClientProbe::afterReconnect);
            serverAction("registered native rank and skin survive actual reconnect", NativePresentationClientProbe::afterReconnect);
            serverAction("society services survive actual reconnect", NativeSocietyServicesClientProbe::afterReconnect);
            serverAction("earned personal academy certificates survive actual reconnect",NativePlayerAcademyClientProbe::afterReconnect);
            serverAwait("gate access survives actual reconnect", NativeGateRightsClientProbe::afterReconnect);
        }
        serverAction("monster survivor identity and injury survive actual reconnect",MonsterClientProbe::afterReconnect);
        serverAction("world power settings survive actual reconnect", p -> {
            var snapshot = PowerPolicyServer.snapshot(p);
            check(savedPolicy.equals(snapshot.policy()) && snapshot.revision() >= savedPolicyRevision,
                    "World settings or their revision changed across actual save/rejoin");
            settingsEvidence.put("reconnected_revision", snapshot.revision());
            settingsEvidence.put("save_rejoin_verified", true);
        });
        serverAction("appearance palette survives actual reconnect", p -> {
            check(AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")), "Crimson did not survive actual save/reconnect");
        });
        com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.afterRejoin(
                familyProbeHost(PowerCatalog.get().abilities().get(com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.SOURCE)));
        serverAction("countries and player residence survive actual reconnect", p -> {
            var snapshot = CountryServer.snapshot(p);
            check(snapshot.healthy() && snapshot.config().equals(createdCountries)
                    && snapshot.revision() == savedCountryRevision && snapshot.player().equals(savedCitizenship)
                    && countryGeometry(snapshot).equals(savedCountryGeometry), "Country geometry or player registration changed across save/rejoin");
            var country = snapshot.countries().stream().filter(value -> value.id() == editedCountry).findFirst().orElseThrow();
            check(country.name().equals("Smoke Republic") && country.cities().getFirst().name().equals("Smoke Capital")
                    && country.border() == CountryModel.BorderPolicy.ALLIES && !country.migrationAllowed()
                    && !country.internationalAid(), "Saved country names or laws changed after rejoin");
            countryEvidence.put("reconnected_revision", snapshot.revision());
            countryEvidence.put("save_rejoin_verified", true);
        });
        if (ModList.get().isLoaded("hunter_society")) {
            action("prepare actual gate command feedback capture", NativeGateRightsClientProbe::prepareClientStatus);
            serverAction("show restored gate status through real command", NativeGateRightsClientProbe::showStatus);
            waitFor("connected client receives restored gate status", NativeGateRightsClientProbe::clientStatusVisible);
            screenshot("gate_access_status", -1);
            action("restore client chat size after gate capture", NativeGateRightsClientProbe::restoreClientStatus);
            serverAction("clean gate command fixture without changing native ownership", NativeGateRightsClientProbe::cleanup);
        }
        if (ModList.get().isLoaded("hunter_society")) {
            societyReconnectPlan();
            serverAction("history publications and private objective survive actual world reopen", NativeHistoryClientProbe::rejoined);
            serverAction("open retained archive after rejoin through real command", NativeHistoryClientProbe::open);
            waitFor("rejoined client receives retained public archive", () -> mc.screen instanceof HistoryArchiveScreen archive &&
                    !archive.pending() && archive.snapshot().status() == HistoryArchiveView.Status.READY &&
                    archive.snapshot().total() >= NativeHistoryClientProbe.publicFloor());
            screenCapture("history_archive_rejoined");
            action("close rejoined archive", () -> clickWidget("Close"));
        }
        waitFor("saved native skills synchronize again", () -> NativeHunterAccess.hasLearned(mc.player, ability("gaster_blaster")));
        action("verify actual renderer environment after reconnect",()->shaderEnvironment.sample("reconnected"));
        if (!System.getProperty("huntersgates.slrAddonRuntimeProof","").isEmpty())
            action("verify selected SLR trial runtime after reconnect",()->com.huntersandgates.test.SlrAddonRuntimeProof.verify("client-reconnected"));
        screenshot("reconnected", -1);
        sanctuaryRejoinPlan();
        serverAction("enter generated native ore-trial fixture in survival", NativeOreTrialLiveProbe::begin);
        serverAwait("native trigger independently spawns two slimes before boss", NativeOreTrialLiveProbe::awaitSlimes);
        serverAction("real survival-player ore break and native first-wave deaths", NativeOreTrialLiveProbe::mineAndDefeatSlimes);
        serverAwait("native delayed Orc wave and terminal completion", NativeOreTrialLiveProbe::awaitBoss);
        serverAwait("native return portal and finite mined deposit", NativeOreTrialLiveProbe::finishWhenPortalReady);
        for(String rank:List.of("C","B","A","S")){
            serverAction("ranked live "+rank+" begin", p -> NativeOreTrialLiveProbe.beginRank(p,rank));
            serverAwait("ranked live "+rank+" native normal wave", NativeOreTrialLiveProbe::awaitNormals);
            serverAction("ranked live "+rank+" survival mining and normal deaths", NativeOreTrialLiveProbe::mineAndDefeatNormals);
            serverAwait("ranked live "+rank+" native terminal boss", NativeOreTrialLiveProbe::awaitBoss);
            serverAwait("ranked live "+rank+" completion and return portal", NativeOreTrialLiveProbe::finishWhenPortalReady);
        }
        // The retained dda87f8b Auras frame has rain and an unidentified cyan
        // foreground particle over eleven otherwise-warm trail sample points.
        // Observe this cosmetic fixture behind a test-owned wall/canopy, away
        // from the real actor. Do not clear particles, effects or native Aura
        // state, and do not change weather clocks or the original pixel gate.
        serverAction("prepare neutral gallery backdrop",this::prepareEffectGalleryBackdrop);
        action("select fixed first person gallery viewpoint",this::prepareEffectGalleryObserver);
        waitFor("neutral gallery backdrop synchronized",()->mc.level.getBlockState(new BlockPos(0,83,-1)).is(Blocks.GRAY_CONCRETE)
                &&effectGalleryPlacedBlocks.entrySet().stream().allMatch(entry->mc.level.getBlockState(entry.getKey()).equals(entry.getValue()))
                &&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.04
                &&mc.options.getCameraType()==CameraType.FIRST_PERSON&&mc.options.hideGui
                &&mc.getCameraEntity()==effectGalleryObserver
                &&mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(new Vec3(.5,mc.player.getEyeY(),-7.5))<.04
                &&galleryBasis().forward().z>.99);
        waitTicks("neutral cosmetic observer and native lighting settle",10);
        screenshot("fx_color_reference",-1);
        action("select local Low visual quality", () -> {
            check(ClientVisualSettings.set(VisualQuality.LOW), "Could not save Low quality");
            check(VisualQualityStore.load(mc.gameDirectory.toPath().resolve("config/huntersgates-visual-quality.txt")) == VisualQuality.LOW,
                    "Local FX quality did not persist");
            galleryQuality = ClientVisualSettings.quality();
        });
        screenshot("fx_gallery_low", -1);
        action("select local Cinematic visual quality", () -> {
            check(ClientVisualSettings.set(VisualQuality.CINEMATIC), "Could not save Cinematic quality");
            galleryQuality = ClientVisualSettings.quality();
        });
        screenshot("fx_gallery_cinematic", -1);
        action("sample early cosmetic animation", () -> animationGalleryProgress=.24);
        screenshot("fx_animation_early", -1);
        action("sample late cosmetic animation", () -> animationGalleryProgress=.72);
        screenshot("fx_animation_late", -1);
        action("animated gallery has different frame samples", () -> {
            var early=(Map<?,?>)screenshots.get("fx_animation_early");
            var late=(Map<?,?>)screenshots.get("fx_animation_late");
            check(!early.get("sha256").equals(late.get("sha256")), "Animation samples are identical");
        });
        if(ShaderSmokeEnvironment.toggleRequested())planShaderToggle();
        action("restore local visual quality and clear gallery", () -> {
            galleryQuality = null;
            animationGalleryProgress=-1;
            check(ClientVisualSettings.set(qualityBeforeEffectGallery), "Could not restore original local visual quality");
        });
        action("start stable gate gallery", () -> gateGallery=0);
        screenshot("gate_gallery_stable", -1);
        action("switch to break warning at Low quality", () -> gateGallery=1);
        screenshot("gate_gallery_break", -1);
        action("sample stable Omega gate on Low", () -> gateGallery=2);
        screenshot("gate_gallery_omega_low", -1);
        action("sample Omega break on Cinematic", () -> gateGallery=3);
        screenshot("gate_gallery_omega_break", -1);
        action("sample explicit gate stabilization overlay", () -> gateGallery=4);
        screenshot("gate_gallery_omega_stabilizing", -1);
        action("enable test-only gate labels", () -> gateGallery=5);
        screenshot("gate_gallery_labels", -1);
        action("clear isolated gate gallery", () -> {
            restoreEffectGalleryClient();
        });
        serverAction("restore exact cosmetic gallery blocks",p->restoreEffectGalleryBlocks());
        waitFor("restored cosmetic gallery blocks synchronize",()->effectGalleryOriginalBlocks.entrySet().stream()
                .allMatch(entry->mc.level.getBlockState(entry.getKey()).equals(entry.getValue())));
        action("open read-only gate inspection fixture", () -> mc.setScreen(new GateInspectionScreen(
                GateInspection.reported(GateAppearance.of("OMEGA","RED","UNSTABLE"),2380))));
        waitFor("gate inspector exposes exact reported snapshot", () -> mc.screen instanceof GateInspectionScreen screen
                &&screen.snapshot().rankText().equals("Omega (\u03A9)")
                &&screen.snapshot().countdownText().equals("01:59")
                &&screen.snapshot().appearance().state()==GateAppearance.State.UNSTABLE);
        screenshot("gate_inspection", -1);
        action("update inspector from explicit provider snapshot", () -> {
            var screen=(GateInspectionScreen)mc.screen;
            screen.updateSnapshot(GateInspection.unreported(GateAppearance.of("OMEGA","RED","BREAK")));
            check(screen.snapshot().countdownText().equals("Not applicable"),"Breaking gate must not show stale timer");
        });
        screenshot("gate_inspection_break", -1);
        action("close read-only inspector", () -> mc.screen.onClose());
        waitFor("gate inspector returns to gameplay", () -> mc.screen==null);
        action("start Low equipment effect gallery", this::prepareEquipmentGallery);
        screenshot("equipment_gallery_low", -1);
        action("switch equipment effect gallery to Cinematic", () -> equipmentGallery=1);
        screenshot("equipment_gallery_cinematic", -1);
        action("sample model UV layers and weapon sweep", () -> equipmentGallery=2);
        screenshot("equipment_uv_sweep", -1);
        action("clear equipment effect gallery", this::restoreEquipmentGallery);
        action("open native equipment preview", () -> mc.setScreen(new EquipmentPreviewScreen()));
        waitFor("equipment gallery displays fire sample", () -> mc.screen instanceof EquipmentPreviewScreen s
                &&s.sample().appearance().element()==EquipmentAppearance.Element.FIRE);
        screenshot("equipment_preview_fire", -1);
        action("select same-rarity shadow sample", () -> {
            var s=(EquipmentPreviewScreen)mc.screen;
            var button=s.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(b->b.getMessage().getString().equals("Next")).findFirst().orElseThrow();
            check(s.mouseClicked(button.getX()+button.getWidth()/2.0,button.getY()+button.getHeight()/2.0,0),
                    "Equipment preview next did not respond");
            check(s.sample().appearance().rarity()==EquipmentAppearance.Rarity.LEGENDARY
                    &&s.sample().appearance().element()==EquipmentAppearance.Element.SHADOW,
                    "Rarity and element are not independent in preview");
            var lines=EquipmentTooltips.lines(s.sample().appearance());
            check(lines.size()==3&&lines.getFirst().getString().equals("Rarity: Legendary")
                    &&lines.getLast().getString().equals("Element: Shadow")
                    &&lines.getFirst().getStyle().getColor().getValue()==0xFFD278,
                    "Provider tooltip must preserve rarity and element text/color");
            check(EquipmentTooltips.lines(EquipmentAppearance.of(null,null,null,null)).isEmpty(),
                    "Unknown item must not receive invented rarity tooltip");
        });
        screenshot("equipment_preview_shadow", -1);
        action("close equipment preview", () -> mc.screen.onClose());
        waitFor("equipment preview returns to gameplay", () -> mc.screen==null);
        serverAction("prepare actual city block fixture", p -> {
            clearTargets(p);
            var level=p.serverLevel();
            // Remove the test-only gallery wall before provider/road fixtures.
            for(int x=-10;x<=10;x++)for(int y=81;y<=91;y++)
                level.setBlockAndUpdate(new BlockPos(x,y,7),Blocks.AIR.defaultBlockState());
            for(int x=-6;x<=6;x++)for(int z=2;z<=9;z++)
                level.setBlockAndUpdate(new BlockPos(x,80,z),
                        (Math.abs(x)>=5?Blocks.LIGHT_GRAY_CONCRETE:Blocks.BLACK_CONCRETE).defaultBlockState());
            for(int z=2;z<=7;z++){
                level.setBlockAndUpdate(new BlockPos(-3,80,z),Blocks.WHITE_GLAZED_TERRACOTTA.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
                level.setBlockAndUpdate(new BlockPos(0,80,z),Blocks.YELLOW_GLAZED_TERRACOTTA.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
            }
            for(int x=-4;x<=4;x++){
                level.setBlockAndUpdate(new BlockPos(x,80,8),Blocks.LIGHT_GRAY_GLAZED_TERRACOTTA.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST));
                for(int y=81;y<=84;y++)
                    level.setBlockAndUpdate(new BlockPos(x,y,10),
                            (y==84?Blocks.CYAN_CONCRETE:Math.abs(x)%3==0?Blocks.GRAY_CONCRETE:
                                    y==81?Blocks.WHITE_CONCRETE:Blocks.GLASS).defaultBlockState());
            }
            level.setBlockAndUpdate(new BlockPos(4,80,4),Blocks.ORANGE_GLAZED_TERRACOTTA.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.WEST));
            // Small office/showroom behind the facade. These are real vanilla
            // blocks in the disposable world, never distributed structures.
            for(int x=-5;x<=5;x++)for(int z=11;z<=19;z++){
                level.setBlockAndUpdate(new BlockPos(x,80,z),
                        (Math.abs(x)<=2?Blocks.POLISHED_ANDESITE:Blocks.POLISHED_DIORITE).defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x,85,z),
                        ((x==-2||x==2)&&(z==14||z==17)?Blocks.SEA_LANTERN:
                                (x+z)%2==0?Blocks.QUARTZ_BLOCK:Blocks.SMOOTH_QUARTZ).defaultBlockState());
            }
            for(int y=81;y<=84;y++)for(int z=11;z<=19;z++){
                level.setBlockAndUpdate(new BlockPos(-5,y,z),
                        (y==82||y==83?Blocks.GRAY_STAINED_GLASS:Blocks.QUARTZ_BLOCK).defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(5,y,z),
                        (y==82||y==83?Blocks.GRAY_STAINED_GLASS:Blocks.QUARTZ_BLOCK).defaultBlockState());
            }
            for(int x=-4;x<=4;x++)for(int y=81;y<=84;y++)
                level.setBlockAndUpdate(new BlockPos(x,y,19),
                        (y==84?Blocks.GREEN_CONCRETE:Blocks.LIGHT_BLUE_CONCRETE).defaultBlockState());
            for(int x=-3;x<=-1;x++){
                level.setBlockAndUpdate(new BlockPos(x,81,17),Blocks.IRON_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(new BlockPos(x,82,17),Blocks.POLISHED_DIORITE_SLAB.defaultBlockState());
            }
            for(int x=1;x<=3;x++)for(int z=15;z<=17;z++)
                level.setBlockAndUpdate(new BlockPos(x,81,z),Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
            // Sign lettering uses the standard vanilla sign entity and text.
            BlockPos sign=new BlockPos(0,83,18);
            level.setBlockAndUpdate(sign,Blocks.OAK_WALL_SIGN.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH));
            if(level.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity plaque){
                var message=plaque.getFrontText().setMessage(0,Component.literal("HUNTER HQ"))
                        .setMessage(1,Component.literal("RECEPTION")).setHasGlowingText(true);
                plaque.setText(message,true);
                plaque.setChanged();
                var state=level.getBlockState(sign);
                level.sendBlockUpdated(sign,state,state,3);
            }else throw new IllegalStateException("Missing vanilla sign fixture");
            // Six theme alcoves, entirely in the disposable fixture. Existing
            // native blocks keep their original geometry, light and behavior.
            var palettes=List.of(
                    List.of(Blocks.TUFF,Blocks.CALCITE,Blocks.DRIPSTONE_BLOCK,Blocks.DEEPSLATE_TILES),
                    List.of(Blocks.STONE_BRICKS,Blocks.CRACKED_STONE_BRICKS,Blocks.MOSSY_STONE_BRICKS,Blocks.CHISELED_STONE_BRICKS),
                    List.of(Blocks.PRISMARINE_BRICKS,Blocks.DARK_PRISMARINE,Blocks.CHISELED_SANDSTONE,Blocks.CUT_SANDSTONE),
                    List.of(Blocks.PACKED_ICE,Blocks.BLUE_ICE,Blocks.SNOW_BLOCK,Blocks.LIGHT_BLUE_TERRACOTTA),
                    List.of(Blocks.NETHER_BRICKS,Blocks.RED_NETHER_BRICKS,Blocks.POLISHED_BLACKSTONE_BRICKS,Blocks.GILDED_BLACKSTONE),
                    List.of(Blocks.OBSIDIAN,Blocks.CRYING_OBSIDIAN,Blocks.AMETHYST_BLOCK,Blocks.PURPLE_TERRACOTTA),
                    List.of(Blocks.SMOOTH_BASALT,Blocks.BLACKSTONE,Blocks.RED_TERRACOTTA,Blocks.ORANGE_TERRACOTTA),
                    List.of(Blocks.MOSS_BLOCK,Blocks.ROOTED_DIRT,Blocks.MUD_BRICKS,Blocks.STRIPPED_DARK_OAK_LOG),
                    List.of(Blocks.END_STONE_BRICKS,Blocks.PURPUR_BLOCK,Blocks.GOLD_BLOCK,Blocks.CHISELED_QUARTZ_BLOCK),
                    List.of(Blocks.SOUL_SOIL,Blocks.SOUL_SAND,Blocks.WARPED_WART_BLOCK,Blocks.NETHER_WART_BLOCK));
            for(int theme=0;theme<palettes.size();theme++){
                var blocks=palettes.get(theme);
                int cx=theme<6?-15+theme*6:-9+(theme-6)*6;
                int zStart=theme<6?26:36;
                int zEnd=zStart+7;
                for(int x=cx-2;x<=cx+2;x++){
                    for(int z=zStart;z<=zEnd;z++){
                        level.setBlockAndUpdate(new BlockPos(x,80,z),blocks.get(3).defaultBlockState());
                        level.setBlockAndUpdate(new BlockPos(x,85,z),blocks.get(0).defaultBlockState());
                    }
                    for(int y=81;y<=84;y++)
                        level.setBlockAndUpdate(new BlockPos(x,y,zEnd),blocks.get((x==cx?3:y==83?2:0)).defaultBlockState());
                }
                for(int z=zStart;z<=zEnd;z++)for(int y=81;y<=84;y++){
                    level.setBlockAndUpdate(new BlockPos(cx-2,y,z),blocks.get(y==82?1:0).defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(cx+2,y,z),blocks.get(y==82?1:0).defaultBlockState());
                }
                level.setBlockAndUpdate(new BlockPos(cx,85,zStart+4),Blocks.SEA_LANTERN.defaultBlockState());
            }
            p.connection.teleport(.5,81,.5,0,14);
            p.setDeltaMovement(Vec3.ZERO);
        });
        action("choose city fixture viewpoint", () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        waitFor("city fixture blocks synchronized", () ->
                mc.level.getBlockState(new BlockPos(0,80,3)).is(Blocks.YELLOW_GLAZED_TERRACOTTA)
                &&mc.level.getBlockState(new BlockPos(1,82,10)).is(Blocks.GLASS)
                &&Math.abs(mc.player.getZ()-.5)<.2);
        screenshot("city_vanilla", -1);
        action("open original native SLR artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen()));
        waitFor("six original SLR textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==6);
        screenshot("slr_art_original",-1);
        action("close original native SLR artwork fixture",()->mc.screen.onClose());
        waitFor("original artwork fixture closed",()->mc.screen==null);
        action("open original Forgeworks material fixture",()->mc.setScreen(new SlrArtSmokeScreen(true)));
        waitFor("four original Forgeworks textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==4);
        screenshot("forgeworks_art_original",-1);
        action("close original Forgeworks material fixture",()->mc.screen.onClose());
        waitFor("original Forgeworks fixture closed",()->mc.screen==null);
        action("open original Epic Fight artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.EPIC_FIGHT)));
        waitFor("five original Epic Fight textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==5);
        screenshot("epicfight_art_original",-1);
        action("close original Epic Fight artwork fixture",()->mc.screen.onClose());
        waitFor("original Epic Fight artwork fixture closed",()->mc.screen==null);
        action("open original Weapons of Miracles artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.WOM)));
        waitFor("five original Weapons of Miracles textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==5);
        screenshot("wom_art_original",-1);
        action("close original Weapons of Miracles artwork fixture",()->mc.screen.onClose());
        waitFor("original Weapons of Miracles artwork fixture closed",()->mc.screen==null);
        action("open original Hunter Society computer fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.SOCIETY)));
        waitFor("six original computer textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==6);
        screenshot("society_art_original",-1);
        action("close original Hunter Society computer fixture",()->mc.screen.onClose());
        waitFor("original computer fixture closed",()->mc.screen==null);
        serverAction("move to office interior baseline",p->p.connection.teleport(.5,81,12.5,0,0));
        waitFor("office interior synchronized",()->Math.abs(mc.player.getZ()-12.5)<.2
                &&mc.level.getBlockState(new BlockPos(-2,81,17)).is(Blocks.IRON_BLOCK)
                &&mc.level.getBlockState(new BlockPos(2,85,14)).is(Blocks.SEA_LANTERN)
                &&mc.level.getBlockEntity(new BlockPos(0,83,18)) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign
                &&sign.getFrontText().getMessage(0,false).getString().equals("HUNTER HQ"));
        screenshot("city_interior_vanilla", -1);
        serverAction("move to Omega environment baseline",p->p.connection.teleport(15.5,81,27.5,0,0));
        waitFor("Omega environment fixture synchronized",()->Math.abs(mc.player.getZ()-27.5)<.2
                &&Math.abs(mc.player.getX()-15.5)<.2
                &&mc.level.getBlockState(new BlockPos(13,82,30)).is(Blocks.CRYING_OBSIDIAN)
                &&mc.level.getBlockState(new BlockPos(15,83,33)).is(Blocks.PURPLE_TERRACOTTA));
        screenshot("dungeon_omega_vanilla", -1);
        serverAction("return to street viewpoint",p->p.connection.teleport(.5,81,.5,0,14));
        waitFor("street viewpoint restored",()->Math.abs(mc.player.getZ()-.5)<.2);
        action("enable generated city ZIPs through native resource repository",cityPacks::enable);
        waitFor("city resource reload completed",cityPacks::reloadComplete);
        action("verify loaded city textures and all sixteen road facings",cityPacks::verifyEnabled);
        action("verify actual renderer environment after resource activation",()->shaderEnvironment.sample("packs-active"));
        screenshot("city_packs_active", -1);
        action("open optional replacement SLR artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen()));
        waitFor("six replacement SLR textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==6);
        screenshot("slr_art_active",-1);
        action("close replacement SLR artwork fixture",()->mc.screen.onClose());
        waitFor("replacement artwork fixture closed",()->mc.screen==null);
        action("open replacement Forgeworks material fixture",()->mc.setScreen(new SlrArtSmokeScreen(true)));
        waitFor("four replacement Forgeworks textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==4);
        screenshot("forgeworks_art_active",-1);
        action("close replacement Forgeworks material fixture",()->mc.screen.onClose());
        waitFor("replacement Forgeworks fixture closed",()->mc.screen==null);
        action("open replacement Epic Fight artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.EPIC_FIGHT)));
        waitFor("five replacement Epic Fight textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==5);
        screenshot("epicfight_art_active",-1);
        action("close replacement Epic Fight artwork fixture",()->mc.screen.onClose());
        waitFor("replacement Epic Fight artwork fixture closed",()->mc.screen==null);
        action("open replacement Weapons of Miracles artwork fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.WOM)));
        waitFor("five replacement Weapons of Miracles textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==5);
        screenshot("wom_art_active",-1);
        action("close replacement Weapons of Miracles artwork fixture",()->mc.screen.onClose());
        waitFor("replacement Weapons of Miracles artwork fixture closed",()->mc.screen==null);
        action("open replacement Hunter Society computer fixture",()->mc.setScreen(new SlrArtSmokeScreen(SlrArtSmokeScreen.Gallery.SOCIETY)));
        waitFor("six replacement computer textures drawn",()->mc.screen instanceof SlrArtSmokeScreen screen&&screen.drawn()==6);
        screenshot("society_art_active",-1);
        action("close replacement Hunter Society computer fixture",()->mc.screen.onClose());
        waitFor("replacement computer fixture closed",()->mc.screen==null);
        serverAction("move to active office interior",p->p.connection.teleport(.5,81,12.5,0,0));
        waitFor("active office viewpoint synchronized",()->Math.abs(mc.player.getZ()-12.5)<.2);
        screenshot("city_interior_active", -1);
        serverAction("move to active demon environment",p->p.connection.teleport(9.5,81,27.5,0,0));
        waitFor("demon environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-27.5)<.2
                &&Math.abs(mc.player.getX()-9.5)<.2);
        screenshot("dungeon_demon_active", -1);
        serverAction("move to active Omega environment",p->p.connection.teleport(15.5,81,27.5,0,0));
        waitFor("Omega environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-27.5)<.2
                &&Math.abs(mc.player.getX()-15.5)<.2);
        screenshot("dungeon_omega_active", -1);
        serverAction("move to volcanic environment",p->p.connection.teleport(-8.5,81,37.5,0,0));
        waitFor("volcanic environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-37.5)<.2
                &&Math.abs(mc.player.getX()-(-8.5))<.2
                &&mc.level.getBlockState(new BlockPos(-11,82,40)).is(Blocks.BLACKSTONE)
                &&mc.level.getBlockState(new BlockPos(-9,83,43)).is(Blocks.ORANGE_TERRACOTTA));
        screenshot("dungeon_volcanic_active", -1);
        serverAction("move to forest environment",p->p.connection.teleport(-2.5,81,37.5,0,0));
        waitFor("forest environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-37.5)<.2
                &&Math.abs(mc.player.getX()-(-2.5))<.2
                &&mc.level.getBlockState(new BlockPos(-5,82,40)).is(Blocks.ROOTED_DIRT)
                &&mc.level.getBlockState(new BlockPos(-3,83,43)).is(Blocks.STRIPPED_DARK_OAK_LOG));
        screenshot("dungeon_forest_active", -1);
        serverAction("move to celestial environment",p->p.connection.teleport(3.5,81,37.5,0,0));
        waitFor("celestial environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-37.5)<.2
                &&Math.abs(mc.player.getX()-(3.5))<.2
                &&mc.level.getBlockState(new BlockPos(1,82,40)).is(Blocks.PURPUR_BLOCK)
                &&mc.level.getBlockState(new BlockPos(3,83,43)).is(Blocks.CHISELED_QUARTZ_BLOCK));
        screenshot("dungeon_celestial_active", -1);
        serverAction("move to corrupted environment",p->p.connection.teleport(9.5,81,37.5,0,0));
        waitFor("corrupted environment viewpoint synchronized",()->Math.abs(mc.player.getZ()-37.5)<.2
                &&Math.abs(mc.player.getX()-(9.5))<.2
                &&mc.level.getBlockState(new BlockPos(7,82,40)).is(Blocks.SOUL_SAND)
                &&mc.level.getBlockState(new BlockPos(9,83,43)).is(Blocks.NETHER_WART_BLOCK));
        screenshot("dungeon_corrupted_active", -1);
        serverAction("return to street before resource restore",p->p.connection.teleport(.5,81,.5,0,14));
        waitFor("street viewpoint ready for restore",()->Math.abs(mc.player.getZ()-.5)<.2);
        action("disable city packs and restore original selection",cityPacks::disable);
        waitFor("original resource reload completed",cityPacks::reloadComplete);
        action("verify all prior resources restored",cityPacks::verifyRestored);
        action("verify actual renderer environment after resource restoration",()->shaderEnvironment.sample("packs-restored"));
        screenshot("city_packs_restored", -1);
        action("verify actual SLS resolver and native fallback",()->nativeSlsIcons=NativeSlsIconSmoke.verify());
        action("open isolated System icon atlas fixture", () -> mc.setScreen(new SystemIconSmokeScreen()));
        waitFor("all original System icon cells rendered",()->mc.screen instanceof SystemIconSmokeScreen screen&&screen.count()==25);
        screenshot("system_icon_atlas", -1);
        action("open standalone skill texture fixture",()->mc.setScreen(new SystemIconSmokeScreen(true)));
        waitFor("all standalone skill textures rendered",()->mc.screen instanceof SystemIconSmokeScreen screen&&screen.count()==7);
        screenshot("system_skill_textures", -1);
        action("close isolated System icon atlas fixture",()->mc.screen.onClose());
        waitFor("System icon fixture returns to gameplay",()->mc.screen==null);
        action("verify actual renderer environment at completion",()->shaderEnvironment.sample("completed"));
        action("render evidence complete", () -> {
            check(renderKinds.containsAll(Set.of(PowerConstructEntity.BONE, PowerConstructEntity.SWORD, PowerConstructEntity.BLASTER,
                            PowerConstructEntity.SPELL, PowerConstructEntity.SPELL_BEAM)),
                    "Missing a synchronized construct renderer in actual world frames");
            check(screenshots.size() >= 8, "Missing client frame evidence");
        });
        if (!System.getProperty("huntersgates.slrAddonRuntimeProof","").isEmpty())
            action("verify exact SLR trial runtime at completion", () ->
                    slrAddonCompletion=com.huntersandgates.test.SlrAddonRuntimeProof.verify("client-completed"));
        // This exact whole-capability fixture cleanup belongs AFTER every real
        // gameplay, economy, quest and saved-world observation in the disposable world.
        serverAction("restore completed disposable native job scope after all gameplay and saved-world checks",p->{
            closeMonarchQualification();check(!NativeHunterAccess.isSystemPlayer(p),"Final disposable fixture cleanup restores its original native System state");hunterClassEvidence.put("original_native_state_restored",true);
        });
        action("clean singleplayer shutdown", this::disconnectTestWorld);
    }

    /** Explicit focused class component. Ordinary full acceptance is never selected by this flag. */
    private void hunterClassesPlan(){
        final net.minecraft.nbt.CompoundTag[] original={null,null,null};
        final boolean[] hadArchive={false};
        final Map<String,Map<String,Object>> roles=new LinkedHashMap<>();
        final Map<java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<net.minecraft.nbt.CompoundTag>>,net.minecraft.nbt.CompoundTag> opaqueBefore=new LinkedHashMap<>();
        final Map<java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<net.minecraft.nbt.CompoundTag>>,net.minecraft.nbt.CompoundTag> opaqueSaved=new LinkedHashMap<>();
        serverAction("snapshot original native class component state",p->{
            var vars=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            original[0]=vars.serializeNBT(p.registryAccess()).copy();
            hadArchive[0]=p.hasData(PowerProfiles.CLASS_SKILL_ARCHIVE);
            if(hadArchive[0])original[1]=p.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).copy();
            // Explicit unknown saved data must keep its exact numeric-list and
            // array types through actual stop/reopen, not just entity load.
            for(var type:java.util.List.of(PowerProfiles.PROGRESSION,PowerProfiles.MONARCH_ROUTES,PowerProfiles.CLASS_ADVANCEMENTS)){
                opaqueBefore.put(type,p.hasData(type)?p.getData(type).copy():null);
                var future=new net.minecraft.nbt.CompoundTag();future.putInt("schema",77);
                var numeric=new net.minecraft.nbt.ListTag();numeric.add(net.minecraft.nbt.IntTag.valueOf(2));numeric.add(net.minecraft.nbt.IntTag.valueOf(7));
                future.put("future_numeric_list",numeric);future.putLongArray("future_array",new long[]{3,5,8});
                p.setData(type,future.copy());opaqueSaved.put(type,future.copy());
            }
            hunterClassEvidence.put("original_class",NativeHunterAccess.hunterClass(p).toString());
            hunterClassEvidence.put("original_player",p.getUUID().toString());
            check(PowerPolicyServer.policy(p.server).monarchs().mode()==com.huntersandgates.monarch.MonarchRules.Mode.LIVING_WORLD
                            &&PowerPolicyServer.policy(p.server).monarchs().candidateChancePerMillion()==1001,
                    "The actual native world creation handoff did not preserve the class advancement draft");
            hunterClassEvidence.put("advancement_creation_rules_applied",true);
        });
        for(var role:com.huntersandgates.classes.HunterRole.values()){
            serverAction("prepare actual native class "+role,p->{
                check(HunterClassRegistry.assign(p,HunterClassRegistry.byId(ResourceLocation.parse(role.nativeId())).orElseThrow()),"Native class fixture assignment failed");
                PowerProfiles.ensureAwakening(p);
                p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow().MP=HunterMana.maximum(p);
                roles.put(role.name(),Map.of("native_class",NativeHunterAccess.hunterClass(p).toString(),
                        "no_independent_family",!p.hasData(PowerProfiles.FAMILY),"rank",NativeHunterAccess.rank(p)));
                hunterClassEvidence.put("roles",Map.copyOf(roles));
            });
            waitFor("native class synchronizes "+role,()->mc.player!=null&&NativeHunterAccess.hunterClass(mc.player).toString().equals(role.nativeId()));
            action("open actual pause menu for class "+role,()->mc.pauseGame(false));
            waitFor("native pause menu ready for class "+role,()->mc.screen instanceof PauseScreen);
            action("open class browser through native pause button "+role,()->clickWidget(PowerSettingsClient.ENTRY_LABEL));
            waitFor("native class browser ready "+role,()->mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
            action("view current native class "+role,()->{clickWidget("View "+role.displayName());verifyClassBrowserBounds();});
            screenCapture("class_"+role.name().toLowerCase(java.util.Locale.ROOT));
            action("preview a different class without assigning it "+role,()->{
                var next=com.huntersandgates.classes.HunterRole.values()[(role.ordinal()+1)%com.huntersandgates.classes.HunterRole.values().length];
                clickWidget("View "+next.displayName());
            });
            serverAction("class preview preserves actual native class "+role,p->{
                check(NativeHunterAccess.hunterClass(p).toString().equals(role.nativeId()),"Browsing a class assigned or rerolled the native class");
                var proof=new LinkedHashMap<String,Object>(roles.get(role.name()));
                proof.put("preview_preserved_native_class",true);roles.put(role.name(),Map.copyOf(proof));
                hunterClassEvidence.put("roles",Map.copyOf(roles));
            });
            if(role==com.huntersandgates.classes.HunterRole.FIGHTER){
                action("open actual world class advancement rules",()->clickWidget("Class advancements"));
                waitFor("class rules loaded through the native owner protocol",()->mc.screen instanceof com.huntersandgates.client.settings.ClassAdvancementsScreen s&&s.readyForEditing());
                classSettingsConcurrencyPlan(hunterClassEvidence);
                action("return from class advancement settings",()->{hunterClassEvidence.put("advancement_world_rules_applied",true);clickWidget("Done");});
            }
            action("close class browser and native pause menu "+role,()->{clickWidget("Done");check(mc.screen instanceof PauseScreen,"Class browser lost its native parent");mc.screen.onClose();});
        }
        serverAction("retain native class and archive before actual save",p->{
            original[2]=p.getData(PowerProfiles.CLASS_SKILL_ARCHIVE).copy();
            hunterClassEvidence.put("saved_class",NativeHunterAccess.hunterClass(p).toString());
        });
        action("save and disconnect actual class component world",()->{reloading=true;disconnectTestWorld();});
        waitFor("class component world fully disconnects",()->mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null);
        action("reopen the same saved native class world",()->mc.createWorldOpenFlows().openWorld(savedWorldFolder,
                ()->fail(new IllegalStateException("Saved class component world did not reopen"))));
        waitFor("same native class world rejoins",()->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null);
        serverAction("native saved class and migration archive survive reopen",p->{
            check(p.getUUID().toString().equals(hunterClassEvidence.get("original_player")),"Saved class world changed its real player identity");
            check(NativeHunterAccess.hunterClass(p).toString().equals(hunterClassEvidence.get("saved_class")),"Actual native class did not survive reload");
            check(original[2].equals(p.getData(PowerProfiles.CLASS_SKILL_ARCHIVE)),"Actual saved migration archive changed on reload; expected="+original[2]+"; actual="+p.getData(PowerProfiles.CLASS_SKILL_ARCHIVE));
            for(var entry:opaqueSaved.entrySet())check(entry.getValue().equals(p.getData(entry.getKey())),
                    "Actual saved unknown progression/job archive changed on reload: expected="+entry.getValue()+"; actual="+p.getData(entry.getKey()));
            hunterClassEvidence.put("all_saved_class_archives_preserved",true);
            hunterClassEvidence.put("same_world_rejoined",true);
        });
        waitFor("reloaded healer class synchronizes",()->NativeHunterAccess.hunterClass(mc.player).toString().equals(com.huntersandgates.classes.HunterRole.HEALER.nativeId()));
        action("open rejoined native class browser",()->PowerSettingsClient.openWorld(new PauseScreen(true)));
        waitFor("rejoined native class browser ready",()->mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        action("verify rejoined class browser bounds",this::verifyClassBrowserBounds);
        screenCapture("class_after_rejoin");
        action("close rejoined class browser",()->mc.setScreen(null));
        serverAction("restore original native class fixture state",p->{
            var vars=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
            vars.deserializeNBT(p.registryAccess(),original[0].copy());vars.syncPlayerVariables(p);
            if(hadArchive[0])p.setData(PowerProfiles.CLASS_SKILL_ARCHIVE,original[1].copy());else p.removeData(PowerProfiles.CLASS_SKILL_ARCHIVE);
            for(var entry:opaqueBefore.entrySet()){
                if(entry.getValue()==null)p.removeData(entry.getKey());else p.setData(entry.getKey(),entry.getValue().copy());
            }
            check(vars.serializeNBT(p.registryAccess()).equals(original[0]),"Original native class variables were not restored exactly");
            hunterClassEvidence.put("original_native_state_restored",true);
        });
        action("clean focused class component shutdown",this::disconnectTestWorld);
    }

    private com.huntersandgates.client.settings.ClassAdvancementsScreen classAdvancementsScreen(){
        check(mc.screen instanceof com.huntersandgates.client.settings.ClassAdvancementsScreen,"Expected actual class advancement owner controls");
        return (com.huntersandgates.client.settings.ClassAdvancementsScreen)mc.screen;
    }

    /** Actual packet conflict, local draft, reload and resize checks. No direct UI reply injection. */
    private void classSettingsConcurrencyPlan(Map<String,Object> evidence){
        final long[] revisions={-1,-1};
        final PowerPolicy[] unsaved={null};
        action("edit native class advancement local draft",()->{
            for(var widget:widgets(mc.screen.children()))if(widget.visible)
                check(widget.getX()>=0&&widget.getY()>=0&&widget.getX()+widget.getWidth()<=mc.screen.width
                                &&widget.getY()+widget.getHeight()<=mc.screen.height,"Class advancement widget leaves the native viewport");
            editWidget("NPC candidates per million").setValue("1002");
            unsaved[0]=classAdvancementsScreen().draft();revisions[0]=classAdvancementsScreen().revision();
            evidence.put("base_revision",revisions[0]);
        });
        serverAction("unapplied class advancement draft preserves server rules",p->check(PowerPolicyServer.policy(p.server).monarchs().candidateChancePerMillion()==1001,
                "Local class rules changed the server before Apply"));
        action("native class advancement draft survives desktop and normal resize",()->{
            int scale=mc.options.guiScale().get();
            for(int next:new int[]{1,2,scale}){
                mc.options.guiScale().set(next);mc.resizeDisplay();
                check(classAdvancementsScreen().draft().equals(unsaved[0])&&editWidget("NPC candidates per million").getValue().equals("1002"),
                        "Native GUI resize lost the unsaved class advancement draft");
            }
            evidence.put("advancement_resize_preserved",true);
        });
        if(!Boolean.getBoolean("huntersgates.hunterClassesOnly")){
            screenCapture("class_advancement_draft");
            action("show actual unsaved class controls at desktop scale",()->{mc.options.guiScale().set(1);mc.resizeDisplay();});
            screenCapture("class_advancement_draft_wide");
            action("restore ordinary class control scale",()->{mc.options.guiScale().set(2);mc.resizeDisplay();});
        }
        serverAction("prepare real concurrent class advancement revision",p->{
            var snapshot=PowerPolicyServer.snapshot(p);
            var changed=snapshot.policy().withMonarchs(snapshot.policy().monarchs().withCandidateChance(1003));
            var reply=PowerPolicyServer.update(p.server,snapshot.revision(),changed);
            check(reply.status().equals("applied"),"Concurrent class rule update failed");revisions[1]=reply.snapshot().revision();evidence.put("conflict_revision",revisions[1]);
        });
        action("submit stale class advancement draft through actual owner packet",()->clickWidget("Apply"));
        waitFor("class advancement conflict keeps the unsaved draft and base revision",()->{
            var screen=classAdvancementsScreen();
            if(!screen.readyForEditing()||!screen.resultStatus().equals("conflict"))return false;
            check(screen.draft().equals(unsaved[0])&&screen.revision()==revisions[0]
                            &&editWidget("NPC candidates per million").getValue().equals("1002"),
                    "Conflict discarded the class advancement draft or silently advanced its base");
            check(widgets(screen.children()).stream().anyMatch(w->w.getMessage().getString().equals("Apply")&&!w.active),
                    "Conflicting class rules remain submittable before explicit reload");
            evidence.put("advancement_stale_rejected",true);evidence.put("advancement_draft_preserved",true);return true;
        });
        if(!Boolean.getBoolean("huntersgates.hunterClassesOnly"))screenCapture("class_advancement_conflict");
        serverAction("stale class advancement payload preserves concurrent server rules",p->{
            var snapshot=PowerPolicyServer.snapshot(p);
            check(snapshot.revision()==revisions[1]&&snapshot.policy().monarchs().candidateChancePerMillion()==1003,
                    "Stale class advancement packet overwrote current world rules");
        });
        action("explicitly reload current class advancement rules",()->clickWidget("Reload"));
        waitFor("class advancement reload adopts current server revision",()->classAdvancementsScreen().readyForEditing()
                &&classAdvancementsScreen().resultStatus().equals("loaded")&&classAdvancementsScreen().revision()==revisions[1]
                &&classAdvancementsScreen().draft().monarchs().candidateChancePerMillion()==1003
                &&editWidget("NPC candidates per million").getValue().equals("1003"));
        action("apply reviewed class rules through native owner control",()->{editWidget("NPC candidates per million").setValue("1002");clickWidget("Apply");});
        serverAwait("actual owner commits reviewed class advancement rules",p->PowerPolicyServer.policy(p.server).monarchs().candidateChancePerMillion()==1002);
        waitFor("class advancement owner receives applied reply",()->classAdvancementsScreen().readyForEditing()
                &&classAdvancementsScreen().resultStatus().equals("applied")&&classAdvancementsScreen().draft().monarchs().candidateChancePerMillion()==1002);
        action("retain actual class rule reload observation",()->evidence.put("advancement_explicit_reload",true));
        if(!Boolean.getBoolean("huntersgates.hunterClassesOnly"))screenCapture("class_advancement_applied");
    }

    private void verifyClassBrowserBounds(){
        check(mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen,"Expected actual native class browser");
        for(var widget:widgets(mc.screen.children()))if(widget.visible){
            check(widget.getX()>=0&&widget.getY()>=0&&widget.getX()+widget.getWidth()<=mc.screen.width
                    &&widget.getY()+widget.getHeight()<=mc.screen.height,"Class browser widget leaves the actual viewport");
            check(!Set.of("Awakening odds","Power availability","Choose family","Random family").contains(widget.getMessage().getString()),
                    "Retired independent power selection remains exposed");
        }
    }

    private void systemRoutingPlan() {
        serverAction("snapshot original native System routing state", systemRouting::snapshot);
        action("prepare exact native System key and windows", systemRouting::prepareClient);
        action("ordinary hunter screen event retains its native owner", systemRouting::ordinaryEvent);
        pressMapping("ordinary hunter opens native panel", systemRouting::key);
        waitFor("ordinary hunter native panel arrives", () -> mc.screen != null);
        action("ordinary native key retains SLR abilities and System denial", systemRouting::ordinaryKeyObserved);
        waitFor("ordinary native panel closes", () -> mc.screen == null);
        serverAction("prepare test-only native System eligibility", systemRouting::grantSystemFixture);
        waitFor("native System fixture synchronizes", () -> systemRouting.access(true));
        systemStatusKeyPlan("before_architect");
        serverAction("native status input preserves unrelated progression", systemRouting::unchanged);
        serverAction("grant test-only Architect authority through native owner", systemRouting::grantAuthorityFixture);
        waitFor("actual Dungeon authority payload synchronizes", systemRouting::clientAuthority);
        waitFor("native awakening cinematic completes without skipping", systemRouting::cinematicFinished);
        systemStatusKeyPlan("after_architect");
        action("explicit Dungeon Expansion screen keeps its own route", systemRouting::unrelatedScreen);
        systemStatusKeyPlan("reopened");
        serverAction("retain native saved System fixture and identity", systemRouting::beforeSave);
        action("save and disconnect actual System routing world", () -> { reloading=true; disconnectTestWorld(); });
        waitFor("System routing world fully disconnects", () -> mc.player==null && mc.level==null && mc.getSingleplayerServer()==null);
        action("reopen saved System routing world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder,
                () -> fail(new IllegalStateException("Saved System routing world did not reopen"))));
        waitFor("saved System routing world rejoins", () -> mc.player!=null && mc.level!=null && mc.getSingleplayerServer()!=null && mc.screen==null);
        serverAction("actual reload preserves native System authority and identity", systemRouting::afterRejoin);
        waitFor("saved native System state resynchronizes", () -> systemRouting.access(true) && systemRouting.clientAuthority());
        systemStatusKeyPlan("after_rejoin");
        serverAction("restore original native System and authority fixture state", systemRouting::restore);
        waitFor("original native access and authority denial synchronize", () -> systemRouting.access(false) && !systemRouting.clientAuthority());
        action("restored ordinary hunter event remains native", systemRouting::ordinaryEvent);
        action("clean native System routing shutdown", this::disconnectTestWorld);
    }

    private void systemStatusKeyPlan(String stage) {
        action("prepare actual status key " + stage, systemRouting::beginKey);
        pressMapping("native status key " + stage, systemRouting::key);
        waitFor("native status window renders exactly once " + stage, systemRouting::ready);
        action("retain actual native System route " + stage, () -> systemRouting.observe(stage));
        screenshot("slr_system_" + stage, -1);
        action("close native System window " + stage, systemRouting::close);
        waitFor("native System closes with gameplay focus " + stage, () -> systemRouting.closed() && mc.screen==null);
    }

    private void monarchAuraPlan() {
        serverAction("prepare ordinary native hunter for Monarch aura fixture", monarchAura::prepareBaseline);
        waitTicks("ordinary native Monarch aura fixture settles", 25);
        serverAction("snapshot original native Monarch aura state", monarchAura::snapshot);
        action("prepare exact native Monarch aura controls", monarchAura::prepareClient);
        serverAction("prepare disclosed native " + monarchAura.monarchName() + " eligibility", monarchAura::prepareEligibility);
        serverAction("claim " + monarchAura.monarchName() + " through native Job Change owner", monarchAura::claimNative);
        waitFor("actual " + monarchAura.monarchName() + " identity synchronizes", monarchAura::clientClaimReady);
        waitTicks("native Monarch claim settles before aura input", 25);
        serverAction("retain settled native Monarch claim before aura input", monarchAura::settleClaimed);
        pressMapping("activate native Monarch aura", monarchAura::mapping);
        waitFor("native Monarch aura activates", monarchAura::visible);
        monarchAuraStage("auto_before");
        action("force native red flames and white smoke", () -> monarchAura.selectConfig("RED", "WHITE"));
        monarchAuraStage("manual_red");
        action("restore native AUTO flames and matched smoke", monarchAura::selectAutomaticConfig);
        monarchAuraStage("auto_restored");
        serverAction("native Monarch aura preserves claimed progression", monarchAura::verifyAuraUnchanged);
        pressMapping("deactivate native Monarch aura before save", monarchAura::mapping);
        waitFor("native Monarch aura deactivates before save", () -> !monarchAura.visible());
        serverAwait("native Monarch aura server clears before save", monarchAura::serverInactive);
        serverAction("retain actual native Monarch claim before save", monarchAura::beforeSave);
        action("save and disconnect actual Monarch aura world", () -> { reloading=true; disconnectTestWorld(); });
        waitFor("Monarch aura world fully disconnects", () -> mc.player==null && mc.level==null && mc.getSingleplayerServer()==null);
        action("reopen saved Monarch aura world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder,
                () -> fail(new IllegalStateException("Saved Monarch aura world did not reopen"))));
        waitFor("saved Monarch aura world rejoins", () -> mc.player!=null && mc.level!=null && mc.getSingleplayerServer()!=null && mc.screen==null);
        action("verify exact Monarch aura runtime after actual rejoin", () -> {
            com.huntersandgates.test.SlrAddonRuntimeProof.verify("client-reconnected");
            shaderEnvironment.sample("reconnected");
        });
        serverAction("actual reload preserves native Monarch claim and identity", monarchAura::afterRejoin);
        waitFor("saved native Monarch claim resynchronizes", monarchAura::clientClaimReady);
        pressMapping("reactivate saved native Monarch aura", monarchAura::mapping);
        waitFor("saved native Monarch aura activates", monarchAura::visible);
        monarchAuraStage("auto_rejoined");
        pressMapping("deactivate native Monarch aura after rejoin", monarchAura::mapping);
        waitFor("saved native Monarch aura deactivates", () -> !monarchAura.visible());
        serverAwait("native Monarch aura server clears after rejoin", monarchAura::serverInactive);
        serverAction("restore original native Monarch eligibility and claim state", monarchAura::restore);
        waitFor("ordinary native Monarch fallback resynchronizes", monarchAura::clientRestored);
        action("restore original native Aura configuration and camera", monarchAura::restoreClient);
        action("verify exact Monarch aura runtime at completion", () -> {
            slrAddonCompletion=com.huntersandgates.test.SlrAddonRuntimeProof.verify("client-completed");
            shaderEnvironment.sample("completed");
        });
        action("clean native Monarch aura shutdown", this::disconnectTestWorld);
    }

    private void monarchAuraStage(String stage) {
        action("prepare native Monarch aura stage " + stage, () -> monarchAura.prepareStage(stage));
        serverAwait("native Monarch aura server palette " + stage, p -> monarchAura.serverPalette(p, stage));
        waitFor("native Monarch aura stage ready " + stage, () -> monarchAura.stageReady(stage));
        action("record native Monarch aura stage " + stage, () -> monarchAura.observe(stage));
        screenshot("slr_monarch_" + stage, -1);
    }

    private static Set<String> focusedGallerySelection(){
        String requested=System.getProperty("huntersgates.clientSmokeGallery");
        if(requested==null)return Set.of();
        var selected=new java.util.LinkedHashSet<String>();
        for(String part:requested.split(",",-1)){
            String id=part.trim();
            if(id.isEmpty()||!PowerCatalog.get().abilities().containsKey(id)||LEGACY_GALLERY.contains(id))
                throw new IllegalArgumentException("Focused gallery requires exact nonlegacy ability IDs; invalid selector: "+id);
            if(!selected.add(id))throw new IllegalArgumentException("Duplicate focused gallery ability: "+id);
        }
        return java.util.Collections.unmodifiableSet(selected);
    }

    /** The same actual awakening, native class and paid survival fixture serves
     * the complete plan and optional focused gallery diagnosis. */
    private void planNativeAwakening(){
        serverAction("retired assignment command cannot awaken a hunter",p->{
            check(!NativeHunterAccess.isAwakened(p)&&!NativeHunterAccess.isSystemPlayer(p),"Fresh survival fixture must be unawakened without System access");
            try{
                int result=p.server.getCommands().getDispatcher().execute("hunterpowers assign @s sans",p.createCommandSourceStack().withPermission(2));
                check(result==0,"Retired family assignment command was accepted");
            }catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){
                // Removed family subcommands must be rejected by the actual dispatcher.
            }
            check(!NativeHunterAccess.isAwakened(p)&&!p.hasData(PowerProfiles.FAMILY),"A retired command assigned a class or family");
            prepareArena(p);
            check(HunterClassRegistry.assign(p,HunterClassRegistry.FIGHTER),"Test-only native class setup failed");
            vars(p).HunterRank=1;vars(p).prevRank=1;vars(p).rankingnum=1;
            vars(p).ranking=net.solocraft.util.HunterEvaluationRules.rankName(1);
            vars(p).Intelligence=100;vars(p).Player=false;vars(p).PskillPage=1;vars(p).combatmode=false;
            var policy=PowerPolicyServer.snapshot(p).policy();
            PowerProfiles.ensureAwakening(p);
            check(!p.hasData(PowerProfiles.FAMILY)&&PowerPolicyServer.snapshot(p).policy().equals(policy),
                    "Native class reconciliation must not acquire a family or rewrite the owner's world rules");
            check(NativeHunterAccess.equip(p,ability("reinforcement_1"),1),"Ordinary Fighter technique uses a real native slot");
            check(NativeHunterAccess.equip(p,ability("super_strength_2"),16),"Ordinary Fighter fills an actual second-page native slot");
            refill(p);manaBefore=HunterMana.current(p);
            settingsEvidence.put("native_class_primary",true);settingsEvidence.put("no_family_assignment",true);
        });
        waitFor("ordinary Fighter skill synchronizes without System unlock",()->clientVars()!=null&&!clientVars().Player
                &&!clientVars().combatmode&&NativeHunterAccess.hasLearned(mc.player,ability("reinforcement_1"))
                &&ability("reinforcement_1").equals(NativeHunterAccess.equipped(mc.player,1)));
        planRetiredClassTechniques();
    }

    private static com.huntersandgates.monarch.MonarchRoster.Definition galleryClassJob(PowerCatalog.Ability ability){
        if(com.huntersandgates.classes.HunterRole.forSkill(ability.id()).isPresent())return null;
        return com.huntersandgates.monarch.MonarchRoster.definitions().stream()
                .filter(job->com.huntersandgates.classes.HunterAdvancements.supports(job,ability)).findFirst().orElse(null);
    }

    /** All retained retired IDs must fail the actual registry and engine with stale learned data. */
    private void planRetiredClassTechniques(){
        for(var skill:PowerCatalog.get().abilities().values()){
            if(com.huntersandgates.classes.HunterRole.forSkill(skill.id()).isPresent()||galleryClassJob(skill)!=null)continue;
            serverAction("actual retired class technique rejection "+skill.id(),p->{
                check(com.huntersandgates.classes.HunterAdvancements.definition(p).isEmpty(),"Retired rejection fixture must carry no unrelated job authority");
                var name=ability(skill.id());NativeHunterAccess.learn(p,name);
                var before=vars(p).serializeNBT(p.registryAccess()).copy();
                var position=p.position();float health=p.getHealth();double mana=HunterMana.current(p);
                int cooldown=AbilityCooldowns.remainingTicks(p,"huntersgates",skill.id());
                int constructs=PowerCombat.activeConstructs(p),states=PowerRuntime.activeCount(p);
                check(!PowerCombat.canUseAbility(p,skill.id()),"Current native class cannot admit a retired registered definition");
                net.solocraft.api.skill.HunterAbilityRegistry.cast(p,name);
                check(!com.huntersandgates.platform.PowerEngine.execute(p,skill),"Direct execution cannot bypass class retirement");
                check(vars(p).serializeNBT(p.registryAccess()).equals(before)&&HunterMana.current(p)==mana
                                &&AbilityCooldowns.remainingTicks(p,"huntersgates",skill.id())==cooldown
                                &&p.position().equals(position)&&p.getHealth()==health
                                &&PowerCombat.activeConstructs(p)==constructs&&PowerRuntime.activeCount(p)==states,
                        "Actual retired rejection preserves native resources, cooldowns, class/progress, health, position and effects: "+skill.id());
                galleryRetiredClassDenied.put(skill.id(),Map.of("native_class",NativeHunterAccess.hunterClass(p).toString(),"native_job","",
                        "registered_runtime_denied",true,"resource_unchanged",true,"cooldown_unchanged",true,"native_state_unchanged",true,"no_effects",true));
                NativeHunterAccess.forget(p,name);
            });
        }
    }

    private void prepareGalleryClassAdmission(ServerPlayer player,PowerCatalog.Ability skill){
        var role=com.huntersandgates.classes.HunterRole.forSkill(skill.id());
        if(role.isPresent()){
            check(HunterClassRegistry.assign(player,HunterClassRegistry.byId(ResourceLocation.parse(role.get().nativeId())).orElseThrow()),
                    "Actual native registry assigns the explicit disposable gallery class");
        }else{
            var job=galleryClassJob(skill);check(job!=null,"Retired techniques cannot supply a successful class gallery frame");
            galleryMonarchQualification=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(player,job.id());
            // Explicit advanced research isolates paid mechanics AFTER genuine native
            // job/claim selection. This fixture is not an earning playthrough.
            if(job.supportedFamilies().contains(skill.family()))grantFixtureMastery(player,skill.family());
            else check(job.id().equals("shadow")&&skill.id().equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID),
                    "Only the genuine native Shadow route can keep its legacy Sans identifier without creating unrelated research");
        }
        PowerProfiles.ensureAwakening(player);
        check(!player.hasData(PowerProfiles.FAMILY),"Class gallery preparation creates no independent family assignment");
    }

    private void recordGalleryClassAdmission(ServerPlayer player,PowerCatalog.Ability skill){
        check(PowerCombat.canUseAbility(player,skill.id()),"Rendered gameplay retains its actual native class/job authority");
        var role=com.huntersandgates.classes.HunterClassAccess.role(player).orElseThrow();
        var job=com.huntersandgates.classes.HunterAdvancements.definition(player);
        galleryClassAdmission.put(skill.id(),Map.of("kind",com.huntersandgates.classes.HunterRole.forSkill(skill.id()).isPresent()?"ordinary_class":"guarded_native_job",
                "native_class",role.nativeId(),"native_job",job.map(com.huntersandgates.monarch.MonarchRoster.Definition::id).orElse(""),
                "native_vessel",job.map(com.huntersandgates.monarch.MonarchRoster.Definition::nativeVesselId).orElse(""),
                "native_claim_confirmed",job.isPresent(),"owner_uuid",player.getUUID().toString(),"progression_playthrough",false));
    }

    private void planFormationPerformance(){
        action("begin warm-cache formation performance",()->mc.options.framerateLimit().set(120));
        for(String id:FormationPerformanceProbe.CASES.keySet()){
            serverAction("performance native begin "+id,p->FormationPerformanceProbe.begin(p,id));
            serverAwait("performance real frames and ticks "+id,FormationPerformanceProbe::poll);
        }
        action("restore smoke frame cap after performance",()->mc.options.framerateLimit().set(30));
        serverAwait("benchmark restores ordinary server gravity and grounding",p->!p.isNoGravity()&&!p.noPhysics&&p.onGround());
        waitFor("benchmark restores ordinary client gravity and grounding",()->mc.player!=null&&!mc.player.isNoGravity()
                &&!mc.player.noPhysics&&mc.player.onGround());
    }
    private void planFamilyGallery(){
        if(!focusedGallery.isEmpty())action("hide ordinary GUI for focused Monarch world captures",()->{
            hudBeforeFocusedGallery=mc.options.hideGui;cameraBeforeFocusedGallery=mc.options.getCameraType();
            mc.options.hideGui=true;mc.getToasts().clear();
        });
        for(var skill:PowerCatalog.get().abilities().values()){
            if(LEGACY_GALLERY.contains(skill.id())||!focusedGallery.isEmpty()&&!focusedGallery.contains(skill.id()))continue;
            if(com.huntersandgates.classes.HunterRole.forSkill(skill.id()).isEmpty()&&galleryClassJob(skill)==null)continue;
            if(com.huntersandgates.monarch.MonarchTechniques.npcOnly(skill.id())){
                planNpcMonarchGallery(skill);continue;
            }
            String id=skill.id();
            boolean projectile=skill.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.PROJECTILE);
            boolean projectionFormation=id.equals("weapon_projection_authority");
            if(com.huntersandgates.families.sans.SansRoadmapRules.requiresTrueAuthority(id)
                    ||com.huntersandgates.families.sans.SansRoadmapRules.requiresGodQualification(id)
                    ||id.equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID)
                    ||com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(id).isPresent()){
                planNativeQualificationDenied(skill);continue;
            }
            var familyProbe=com.huntersandgates.test.client.extensions.FamilyClientProbes.find(skill);
            boolean deferredProbe=familyProbe.map(probe->probe.runAfterOriginalGameplay(skill)).orElse(false);
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.EXTENSION)&&familyProbe.isEmpty())
                throw new IllegalStateException("Family EXTENSION requires a client acceptance probe: "+id);
            action("gallery clear family frame observers "+id,()->familyFrameObservers.clear());
            serverAction("gallery setup "+id,p->{
                closeMonarchQualification();
                PowerCombat.clear(p);clearConstructs(p);clearTargets(p);
                p.serverLevel().getEntitiesOfClass(PowerDecoyEntity.class,p.getBoundingBox().inflate(96)).forEach(PowerDecoyEntity::discard);
                p.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,p.getBoundingBox().inflate(96)).forEach(PowerEffectEntity::discard);
                if(galleryOpponent!=null){var old=p.serverLevel().getEntity(galleryOpponent);if(old!=null)old.discard();galleryOpponent=null;}
                resetPosition(p);p.removeAllEffects();p.clearFire();p.setTicksFrozen(0);p.setHealth(p.getMaxHealth()*.5f);
                galleryBaseScale=p.getAttributeValue(Attributes.SCALE);
                vars(p).Player=skill.tier().equals("authority");vars(p).Level=PowerEvolution.minimumLevel(skill);vars(p).prevLevel=vars(p).Level;
                vars(p).PskillPage=1;vars(p).combatmode=true;
                prepareGalleryClassAdmission(p,skill);
                if(com.huntersandgates.test.monarch.MonarchQualificationFixture.supports(id)){
                    check(galleryMonarchQualification!=null,"The original signature fixture must already own its actual class job");
                    galleryQualificationFixtures.put(id,galleryMonarchQualification.evidence());
                    // This explicit rendered effect scenario supplies learned specializations;
                    // baseline matrices and the separate real earning cases remain unearned.
                    galleryLineageQualification=com.huntersandgates.test.monarch.MonarchLineageFixture.prepareAdvanced(p,id);
                    var lineage=galleryLineageQualification.evidence();
                    if(lineage.get("certificate_ids") instanceof List<?> ids&&!ids.isEmpty())galleryLineageFixtures.put(id,lineage);
                }
                if(com.huntersandgates.families.sans.clienttest.SansClientQualificationFixture.supports(id))
                    galleryQualificationFixtures.put(id,com.huntersandgates.families.sans.clienttest.SansClientQualificationFixture.prepare(p,id));
                PowerProfiles.ensureAwakening(p);
                check(NativeHunterAccess.equip(p,ability(id),1),"Cannot equip native gallery skill: "+id);
                AbilityCooldowns.clear(p,"huntersgates",id);
                var tool=new ItemStack(Items.IRON_SWORD);tool.setDamageValue(100);p.setItemInHand(InteractionHand.MAIN_HAND,tool);p.containerMenu.broadcastChanges();
                galleryMaterialFixture=com.huntersandgates.test.monarch.MonarchMaterialFixture.prepare(p,p,id);
                galleryRouteFixture=com.huntersandgates.test.monarch.MonarchRouteFixture.prepare(p,id);
                galleryRouteFixture.beforeCast();
                if(skill.steps().stream().anyMatch(s->s.integer("cleanse",0)>0))p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON,200));
                if(projectile)validateProjectileGalleryDistance(skill);
                if(projectionFormation){
                    var formation=skill.steps().stream().filter(step->step.type()==PowerCatalog.Operator.FORMATION).findFirst().orElseThrow();
                    double speed=formation.number("speed",1.25);
                    check(speed>0&&formation.integer("lifetime",70)>formation.integer("charge_ticks",16)+Math.ceil(12/speed)+2,
                            "Projection fixture target exceeds original formation lifetime");
                }
                if(id.equals(com.huntersandgates.monarch.MonarchTechniques.PLAGUE_DOMAIN)){
                    var susceptible=EntityType.PILLAGER.create(p.serverLevel());check(susceptible!=null,"The Plague gallery needs a genuine non-undead hostile");
                    susceptible.setPos(.5,81,5);susceptible.setNoAi(true);susceptible.setNoGravity(true);susceptible.setPersistenceRequired();
                    susceptible.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);susceptible.setHealth(500);
                    check(p.serverLevel().addFreshEntity(susceptible),"The actual poison-susceptible hostile joins");targetId=susceptible.getUUID();
                }else spawnTarget(p,id.equals("sans_gaster_colossus")?15:projectile?p.getZ()+GALLERY_PROJECTILE_DISTANCE:projectionFormation?p.getZ()+12:5);
                galleryProjectileTarget=projectile?target(p):null;galleryTargetHealth=projectile?galleryProjectileTarget.getHealth():0;
                target(p).setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&s.text("mode","").equals("parry")))target(p).setPos(.5,81,12);
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("arsenal_recall"))){
                    refill(p);AbilityCooldowns.clear(p,"huntersgates","arsenal_citadel");
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(p,ability("arsenal_citadel"));
                }
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FIELD_ACTION&&s.text("mode","").equals("warmth_transfer"))){
                    refill(p);AbilityCooldowns.clear(p,"huntersgates","fire_crown_of_embers");
                    net.solocraft.api.skill.HunterAbilityRegistry.cast(p,ability("fire_crown_of_embers"));
                }
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY)){
                    clearTargets(p);
                    var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                    var opponent=(net.solocraft.entity.HunterEntity)type.create(p.serverLevel());opponent.setNoAi(true);opponent.setNoGravity(true);opponent.setPos(.5,81,7);
                    opponent.getEntityData().set(net.solocraft.entity.HunterEntity.DATA_HunterClass,"Mage");NpcPowerProfiles.ensure(opponent);p.serverLevel().addFreshEntity(opponent);galleryOpponent=opponent.getUUID();
                    if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay")))check(PowerEngine.execute(p,PowerCatalog.get().abilities().get(skill.family()+"_1")),"Cannot prepare captured echo");
                }
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.KINETIC_RELEASE)){
                    check(PowerEngine.execute(p,PowerCatalog.get().abilities().get("kinetic_brace")),"Prepare actual catalog Kinetic guard for real mitigation");
                    p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(target(p)),8);check(PowerCombat.kineticEnergy(p)>0,"Gallery kinetic charge must come from real mitigation");resetPosition(p);
                }
                refill(p);
                galleryMana=HunterMana.current(p);
            });
            waitFor("gallery native sync "+id,()->mc.player!=null&&clientVars()!=null&&clientVars().combatmode&&clientVars().PskillPage==1&&ability(id).equals(NativeHunterAccess.equipped(mc.player,1))&&NativeHunterAccess.hasLearned(mc.player,ability(id)));
            if(projectionFormation)waitFor("projection fixture origin and native aim synchronized",()->mc.player!=null
                    &&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.04
                    &&Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()))<.2&&Math.abs(mc.player.getXRot())<.2);
            serverAwait("gallery native action ready "+id,p->!com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(p)&&PowerEvolution.canUse(p,skill));
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FIELD_ACTION&&s.text("mode","").equals("warmth_transfer")))
                serverAwait("gallery actual owned warm zone charged "+id,p->p.serverLevel().getEntitiesOfClass(PowerFieldEntity.class,p.getBoundingBox().inflate(32),f->f.ownedBy(p)).stream().anyMatch(f->f.cells().stream().anyMatch(c->c.age()>=0&&c.role()==PowerFieldEntity.EMBER)));
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("arsenal_recall")))
                serverAwait("gallery actual owned blades ready for recall "+id,p->p.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,p.getBoundingBox().inflate(64),f->f.ownedBy(p)).stream().anyMatch(f->f.visualAge()>=f.chargeTicks()));
            familyProbe.ifPresent(probe->probe.beforeCast(familyProbeHost(skill),skill));
            int kind=skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BONE_FIELD)?PowerConstructEntity.BONE
                    :skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.PROJECTILE)?(skill.family().equals("sans")?PowerConstructEntity.BONE:PowerConstructEntity.SPELL)
                    :skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&!Set.of("armament","arsenal_recall").contains(s.text("behavior","")))?PowerConstructEntity.SWORD
                    :skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM)?(skill.family().equals("sans")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM):-1;
            action("gallery arm "+id,()->{
                mc.gui.clear();mc.gui.getChat().clearMessages(false);mc.gui.setOverlayMessage(Component.empty(),false);FamilyRenderAudit.reset(id);
                beginShortBeamObservation(skill);
                beginCapture("family_"+id,kind);captureSource=id;captureAfterFrames=worldFrames+(kind<0?3:0);
                if(kind==PowerConstructEntity.SPELL||kind==PowerConstructEntity.BONE)captureMinimumAge=2;
            });
            // Keep the original three actual world frames of viewport settling,
            // but finish them before input so a genuine short cue is not discarded.
            if(kind<0)waitFor("gallery viewport settled before native input "+id,()->
                    ("family_"+id).equals(captureName)&&id.equals(captureSource)
                            &&mc.screen==null&&mc.getOverlay()==null
                            &&worldFrames>=captureAfterFrames);
            familyProbe.ifPresent(probe->probe.beforeNativeInput(familyProbeHost(skill),skill));
            action("gallery native input "+id,()->{
                if(id.equals("intangibility_1"))phaseObservationActive=true;
                galleryInput=id;galleryInputStart=tick;mc.options.keyHotbarSlots[0].setDown(true);
            });
            serverAwait("gallery native cast "+id,p->{
                if(!cooldown(p,id))return false;
                if(galleryMaterialFixture!=null&&galleryMaterialFixture.supplied()){
                    galleryMaterialFixture.verifySpent();galleryMaterialFixtures.put(id,galleryMaterialFixture.evidence());
                }
                if(galleryRouteFixture!=null&&galleryRouteFixture.active()){
                    galleryRouteFixture.verifyPlaced();galleryRouteFixtures.put(id,galleryRouteFixture.evidence());
                }
                var evidence=new LinkedHashMap<String,Object>();evidence.put("mana_before",galleryMana);evidence.put("mana_after",HunterMana.current(p));evidence.put("action_locked",com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(p));evidence.put("evolution_eligible",PowerEvolution.canUse(p,skill));evidence.put("runtime_states",PowerRuntime.activeCount(p));evidence.put("operation_states",PowerOperations.activeCount(p));
                evidence.put("base_scale",galleryBaseScale);evidence.put("source_fx",p.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,p.getBoundingBox().inflate(96),e->e.sourceAbility().equals(id)).size());
                if(PowerSustain.autonomous(skill)){
                    var controls=com.huntersandgates.progression.PowerPreferences.controls(p,skill.family()).orElseThrow();
                    var threats=PowerTargets.hostiles(p,controls.range(),16);double strongest=threats.stream().mapToDouble(net.minecraft.world.entity.LivingEntity::getMaxHealth).max().orElse(0);
                    var plan=com.huntersandgates.formation.JudgmentAllocation.plan(controls,threats.size(),strongest,false);
                    evidence.put("autonomy",Map.of("threats",threats.size(),"strongest_health",strongest,"maximum_constructs",controls.maximumConstructs(),
                            "reserve_percent",controls.reservePercent(),"expected_nodes",plan.size(),"expected_firing",plan.stream().filter(r->r==com.huntersandgates.formation.JudgmentAllocation.Role.BLASTER).count(),
                            "expected_bones",plan.stream().filter(r->r==com.huntersandgates.formation.JudgmentAllocation.Role.BONE).count()));
                }
                var armament=skill.steps().stream().filter(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")).findFirst();
                if(armament.isPresent()){
                    int expected=armament.get().integer("node_count",1);
                    if(armament.get().text("mode","").equals("dominion"))expected=Math.min(expected,com.huntersandgates.progression.PowerPreferences.controls(p,skill.family()).orElseThrow().maximumConstructs());
                    evidence.put("expected_armament_blades",expected);
                }
                if(skill.steps().stream().anyMatch(s->s.text("behavior","").equals("arsenal_recall"))){
                    var recalled=p.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,p.getBoundingBox().inflate(64),f->f.ownedBy(p)&&f.recalls()==1);
                    check(recalled.size()==1,"Recall must rearrange one actual owned allocation");evidence.put("recalled_controller_uuid",recalled.getFirst().getUUID().toString());
                    evidence.put("recalled_blades",recalled.getFirst().nodeCount());
                }
                if(projectile){
                    evidence.put("projectile_target_uuid",galleryProjectileTarget.getUUID().toString());
                    evidence.put("projectile_target_distance",GALLERY_PROJECTILE_DISTANCE);
                    evidence.put("target_health_before",galleryTargetHealth);evidence.put("target_health_after",galleryProjectileTarget.getHealth());
                }
                if(projectionFormation){
                    evidence.put("formation_target_distance",p.distanceTo(target(p)));
                    evidence.put("formation_native_constructs",p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,p.getBoundingBox().inflate(96),
                            e->e.kind()==PowerConstructEntity.SWORD&&e.sourceAbility().equals(id)&&e.ownedBy(p)).stream()
                            .map(e->Map.of("visual_age",e.visualAge(),"position",List.of(e.getX(),e.getY(),e.getZ()),"flying",e.flying())).toList());
                }
                galleryGameplay.put(id,evidence);
                check(HunterMana.current(p)<galleryMana,"Native gallery cast had no gameplay effect: "+id+" "+evidence);
                galleryCasts.add(id);return true;
            });
            action("gallery native input released "+id,()->{galleryInput=null;mc.options.keyHotbarSlots[0].setDown(false);});
            if(id.equals(com.huntersandgates.monarch.MonarchTechniques.PLAGUE_DOMAIN))
                serverAwait("gallery real susceptible Plague infection "+id,p->{
                    var hostile=target(p);if(!hostile.hasEffect(net.minecraft.world.effect.MobEffects.POISON)||hostile.getHealth()>=hostile.getMaxHealth())return false;
                    var receipt=new LinkedHashMap<String,Object>();((Map<?,?>)galleryGameplay.get(id)).forEach((key,value)->receipt.put(key.toString(),value));
                    receipt.put("poison_susceptible_target","minecraft:pillager");receipt.put("actual_poison_infection",true);
                    receipt.put("target_health_before",hostile.getMaxHealth());receipt.put("target_health_after",hostile.getHealth());galleryGameplay.put(id,receipt);return true;
                });
            if(id.equals(com.huntersandgates.monarch.MonarchTechniques.CREATION_WORKSHOP))
                serverAwait("gallery real finite workshop repair "+id,p->{
                    var item=p.getMainHandItem();if(!item.is(Items.IRON_SWORD)||item.getDamageValue()>=100)return false;
                    var receipt=new LinkedHashMap<String,Object>();((Map<?,?>)galleryGameplay.get(id)).forEach((key,value)->receipt.put(key.toString(),value));
                    receipt.put("original_worn_item_repaired",true);receipt.put("item_damage_before",100);
                    receipt.put("item_damage_after",item.getDamageValue());galleryGameplay.put(id,receipt);return true;
                });
            if(!deferredProbe)familyProbe.ifPresent(probe->probe.plan(familyProbeHost(skill),skill));
            waitFor("gallery real render "+id,()->screenshots.containsKey("family_"+id)&&FamilyRenderAudit.saw(id));
            serverAction("gallery actual native class admission "+id,p->recordGalleryClassAdmission(p,skill));
            if(projectile)serverAwait("gallery real projectile damages target "+id,p->{
                check(galleryProjectileTarget!=null&&galleryProjectileTarget.getUUID().equals(targetId),"Actual projectile target replaced before damage proof: "+id);
                float health=galleryProjectileTarget.getHealth();
                check(Float.isFinite(health)&&Float.isFinite(galleryTargetHealth)&&galleryTargetHealth>0,"Invalid actual projectile health: "+id);
                var prior=galleryGameplay.get(id);check(prior instanceof Map<?,?>,"Native projectile receipt absent: "+id);
                var evidence=new LinkedHashMap<String,Object>();((Map<?,?>)prior).forEach((key,value)->evidence.put(key.toString(),value));
                evidence.put("target_health_after",health);galleryGameplay.put(id,evidence);
                if(health>=galleryTargetHealth)return false;evidence.put("target_damaged",true);return true;
            });
            if(familyProbe.isPresent()&&!deferredProbe)action("family probe assertions observed "+id,()->check(
                    !familyProbeChecks.getOrDefault(id,Set.of()).isEmpty(),"Family client probe supplied no actual assertions: "+id));
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FIELD)){
                action("gallery active field arm "+id,()->{beginCapture("active_"+id,-1);captureSource=id;});
                waitFor("gallery actual active field "+id,()->screenshots.containsKey("active_"+id));
            }
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&!Set.of("guard","parry","escort","citadel").contains(s.text("mode","")))){
                action("gallery weapon flight arm "+id,()->{beginCapture("flight_"+id,-1);captureSource=id;});
                waitFor("gallery actual weapon flight "+id,()->screenshots.containsKey("flight_"+id));
            }
            if(skill.steps().stream().anyMatch(s->Set.of("shield","counter","absolute_judgment").contains(s.text("behavior",""))
                    ||s.type()==PowerCatalog.Operator.FIELD&&s.text("mode","").equals("firebreak")
                    ||s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&Set.of("guard","parry","escort","citadel","dominion").contains(s.text("mode","")))){
                serverAwait("gallery defensive charge ready "+id,p->p.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,p.getBoundingBox().inflate(32),f->f.ownedBy(p)&&f.sourceAbility().equals(id))
                        .stream().anyMatch(f->f.visualAge()>=f.chargeTicks())||p.serverLevel().getEntitiesOfClass(PowerFieldEntity.class,p.getBoundingBox().inflate(32),f->f.ownedBy(p)&&f.sourceAbility().equals(id)).stream().anyMatch(f->f.cells().stream().anyMatch(c->c.age()>=0))
                        ||p.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,p.getBoundingBox().inflate(64),f->f.ownedBy(p)&&f.sourceAbility().equals(id)).stream().anyMatch(f->f.visualAge()>=f.chargeTicks()));
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&s.text("mode","").equals("parry")))
                    action("gallery counter flight arm "+id,()->{beginCapture("flight_"+id,-1);captureSource=id;captureAfterFrames=worldFrames;});
                serverAction("gallery real hostile defensive projectile "+id,p->{
                    var incoming=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,p.serverLevel());incoming.setOwner(target(p));incoming.setNoGravity(true);
                    var direction=target(p).getEyePosition().subtract(p.getEyePosition()).normalize();incoming.setPos(p.getEyePosition().add(direction.scale(3)));incoming.setDeltaMovement(direction.scale(-1));
                    check(p.serverLevel().addFreshEntity(incoming),"Cannot create the real defensive projectile: "+id);
                });
                serverAwait("gallery actual defensive interception "+id,p->{
                    var formation=p.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,p.getBoundingBox().inflate(32),f->f.ownedBy(p)&&f.sourceAbility().equals(id)).stream().findFirst().orElse(null);
                    var field=p.serverLevel().getEntitiesOfClass(PowerFieldEntity.class,p.getBoundingBox().inflate(32),f->f.ownedBy(p)&&f.sourceAbility().equals(id)).stream().findFirst().orElse(null);
                    var armament=p.serverLevel().getEntitiesOfClass(PowerArmamentEntity.class,p.getBoundingBox().inflate(64),f->f.ownedBy(p)&&f.sourceAbility().equals(id)).stream().findFirst().orElse(null);
                    int interceptions=formation!=null?formation.interceptions():field!=null?field.interceptions():armament!=null?armament.interceptions():0;
                    if(interceptions<1)return false;
                    var prior=galleryGameplay.get(id);check(prior instanceof Map<?,?>,"Missing native defensive cast receipt");
                    var receipt=new LinkedHashMap<String,Object>();((Map<?,?>)prior).forEach((key,value)->receipt.put(key.toString(),value));
                    receipt.put("real_hostile_interceptions",interceptions);galleryGameplay.put(id,receipt);return true;
                });
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&s.text("mode","").equals("parry")))
                    waitFor("gallery real counter blade flight "+id,()->screenshots.containsKey("flight_"+id));
            }
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM)){
                action("gallery beam arm "+id,()->check(screenshots.containsKey("firing_"+id)||("firing_"+id).equals(captureName),"Firing capture must already be armed from its first actual gallery frame: "+id));
                waitFor("gallery beam firing "+id,()->screenshots.containsKey("firing_"+id));
            }
            if(id.equals("intangibility_1")){
                serverAction("phase wall fixture",p->{for(int x=-1;x<=1;x++)for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,2),Blocks.STONE.defaultBlockState());});
                action("phase forward native input down",()->{holdPhaseForward=true;mc.options.keyUp.setDown(true);});
                waitTicks("phase real movement through wall",25);
                action("phase forward native input up",()->{holdPhaseForward=false;mc.options.keyUp.setDown(false);});
                serverAction("phase native movement crosses solid wall",p->{
                    LOG.info("HG_PASSIVE_PHASE_SERVER tick={} pos={} active={} noPhysics={} noGravity={} mode={}",
                            p.serverLevel().getGameTime(),p.position(),PowerOperations.phasing(p),p.noPhysics,p.isNoGravity(),p.gameMode.getGameModeForPlayer());
                    check(p.getZ()>3.3&&PowerOperations.phasing(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Native movement did not phase through the test wall: z="+p.getZ());
                });
                screenshot("phase_wall_passage",-1);
                waitTicks("phase lease expires after native movement",65);
                serverAction("phase restores native collision and gravity",p->{check(!p.noPhysics&&!p.isNoGravity()&&!PowerOperations.phasing(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Phase leaked collision, gravity or game mode");for(int x=-1;x<=1;x++)for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,2),Blocks.AIR.defaultBlockState());});
                waitFor("phase client collision restores",()->{
                    boolean restored=mc.player!=null&&!mc.player.noPhysics&&!mc.player.isNoGravity();
                    if(restored)phaseObservationActive=false;
                    return restored;
                });
            }
            if(deferredProbe){
                if(id.equals("sans_gaster_constellation"))
                    serverAction("release finished gallery owner's native claim before the independent remote caster",p->closeMonarchQualification());
                familyProbe.orElseThrow().plan(familyProbeHost(skill),skill);
                action("family probe assertions observed "+id,()->check(
                        !familyProbeChecks.getOrDefault(id,Set.of()).isEmpty(),"Family client probe supplied no actual assertions: "+id));
            }
            serverAction("restore original native class advancement gallery fixture "+id,p->closeMonarchQualification());
        }
        serverAction("restore native test progression after Authority gallery",p->{
            closeMonarchQualification();
            PowerCombat.clear(p);clearConstructs(p);clearTargets(p);p.removeAllEffects();p.setHealth(p.getMaxHealth());p.noPhysics=false;
            if(galleryOpponent!=null){var old=p.serverLevel().getEntity(galleryOpponent);if(old!=null)old.discard();galleryOpponent=null;}
            galleryProjectileTarget=null;
            vars(p).Player=false;vars(p).Level=1;vars(p).prevLevel=1;vars(p).syncPlayerVariables(p);
        });
        action("clear final family frame observers",()->familyFrameObservers.clear());
        if(!focusedGallery.isEmpty())action("restore original GUI and camera after focused Monarch captures",this::restoreFocusedGalleryPresentation);
    }

    private void restoreFocusedGalleryPresentation(){
        if(hudBeforeFocusedGallery!=null){mc.options.hideGui=hudBeforeFocusedGallery;hudBeforeFocusedGallery=null;}
        if(cameraBeforeFocusedGallery!=null){mc.options.setCameraType(cameraBeforeFocusedGallery);cameraBeforeFocusedGallery=null;}
    }

    private void closeMonarchQualification(){
        var lineage=galleryLineageQualification;
        var scope=galleryMonarchQualification;
        var materials=galleryMaterialFixture;
        var routes=galleryRouteFixture;
        galleryLineageQualification=null;galleryMonarchQualification=null;galleryMaterialFixture=null;galleryRouteFixture=null;
        try{if(routes!=null)routes.close();}finally{try{if(materials!=null)materials.close();}finally{try{if(lineage!=null)lineage.close();}finally{if(scope!=null)scope.close();}}}
    }

    /** The Shadow adapters use actual saved native NPCs and a separate actor-scoped receipt. */
    private void planNpcMonarchGallery(PowerCatalog.Ability skill){
        String id=skill.id();
        action("require optional native NPC Monarch renderer "+id,()->check(ModList.get().isLoaded("hunter_society"),
                "NPC-only Shadow rendering requires the actual optional Society integration"));
        serverAwait("native society ready for NPC Monarch "+id,NativeSocietyClientProbe::ready);
        action("clear family frame observers for NPC Monarch "+id,()->familyFrameObservers.clear());
        serverAction("NPC Monarch gallery setup "+id,p->{
            closeMonarchQualification();PowerCombat.clear(p);clearConstructs(p);clearTargets(p);resetPosition(p);
            protectedNativeHunters.add(NativeSocietyMonarchClientProbe.prepare(p,skill));
        });
        waitFor("NPC Monarch actor synchronized "+id,()->clientEntity(NativeSocietyMonarchClientProbe.actorId()) instanceof net.solocraft.entity.HunterEntity);
        action("NPC Monarch gallery arm "+id,()->{
            mc.gui.clear();mc.gui.getChat().clearMessages(false);mc.gui.setOverlayMessage(Component.empty(),false);
            FamilyRenderAudit.reset(id);beginCapture("npc_family_"+id,-1);captureSource=id;captureAfterFrames=worldFrames+3;
        });
        serverAction("NPC Monarch paid native cast "+id,NativeSocietyMonarchClientProbe::cast);
        serverAwait("NPC Monarch actual gameplay outcome "+id,NativeSocietyMonarchClientProbe::observeOutcome);
        waitFor("NPC Monarch actual actor render "+id,()->screenshots.containsKey("npc_family_"+id)&&FamilyRenderAudit.saw(id));
        serverAction("NPC Monarch fixture cleanup "+id,p->{
            var actor=NativeSocietyMonarchClientProbe.actorId();
            try{NativeSocietyMonarchClientProbe.cleanup(p);}finally{protectedNativeHunters.remove(actor);}
        });
    }

    private void planNativeQualificationDenied(PowerCatalog.Ability skill){
        String id=skill.id();boolean route=id.equals(com.huntersandgates.families.sans.SansDimensionalRoutes.ID);
        boolean adoptedOnly=com.huntersandgates.families.sans.ranged.RangedUtilityRules.mode(id).isPresent();
        String reason=adoptedOnly?"native adopted ranged utility unavailable in legacy fixture":route?"native discovered route unavailable in fixture"
                :com.huntersandgates.families.sans.SansRoadmapRules.requiresGodQualification(id)?"native God qualification unavailable":"native true Authority qualification unavailable";
        var host=familyProbeHost(skill);String capture="probe_"+id+"_native_gate";
        host.action("clear prior family observers before native gate "+id,()->familyFrameObservers.clear());
        host.serverAction("verify actual unavailable native qualification "+id,p->{
            PowerCombat.clear(p);clearConstructs(p);clearTargets(p);resetPosition(p);
            vars(p).Player=true;vars(p).Level=100;vars(p).prevLevel=100;
            closeMonarchQualification();prepareGalleryClassAdmission(p,skill);
            NativeHunterAccess.learn(p,ability(id));AbilityCooldowns.clear(p,"huntersgates",id);refill(p);
            if(adoptedOnly){
                host.check(PowerPolicyServer.healthy(p.server)&&PowerPolicyServer.sansRangedVersion(p.server)==0,
                        "The legacy full gallery retains its actual healthy unadopted world");
                host.check(!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(p,skill)
                                &&!PowerEvolution.canUse(p,skill),
                        "Retained utility names and a legacy native Job cannot enable adopted-only learning or casts");
            }
            boolean qualified=adoptedOnly?com.huntersandgates.families.sans.ranged.RangedUtilityPlanning.available(p,skill)
                    :route?com.huntersandgates.families.sans.SansDimensionalRoutes.nativeAuthorized(p)
                    :com.huntersandgates.families.sans.SansRoadmapRules.requiresGodQualification(id)?com.huntersandgates.families.sans.SansQualification.godQualified(p)
                    :com.huntersandgates.families.sans.SansQualification.trueAuthority(p);
            host.check(!qualified,"Pinned native prerequisite is unavailable for this actual gallery owner: "+id);
            double mana=HunterMana.current(p),level=vars(p).Level;var job=net.solocraft.api.vessel.VesselRegistry.of(p);String rank=NativeHunterAccess.rank(p);
            var nativeState=vars(p).serializeNBT(p.registryAccess());int constructs=PowerCombat.activeConstructs(p);
            var commits=new ArrayList<com.huntersandgates.power.NativeCastCommits.Receipt>();
            host.check(net.solocraft.api.skill.HunterAbilityRegistry.byName(ability(id)).isPresent(),"The actual native registry retains this root: "+id);
            try(var watch=com.huntersandgates.power.NativeCastCommits.observe(p,20,()->true,commits::add).orElseThrow()){
                net.solocraft.api.skill.HunterAbilityRegistry.cast(p,ability(id));
            }
            host.check(commits.isEmpty(),"Unavailable native qualification cannot commit a cast: "+id);
            host.check(HunterMana.current(p)==mana&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",id),"Unavailable native qualification spends no mana and starts no cooldown: "+id);
            host.check(vars(p).Level==level&&net.solocraft.api.vessel.VesselRegistry.of(p).equals(job)&&NativeHunterAccess.rank(p).equals(rank)
                    &&NativeHunterAccess.hasLearned(p,ability(id)),"Denied root preserves the native level, job, rank and retained learned skill: "+id);
            host.check(nativeState.equals(vars(p).serializeNBT(p.registryAccess()))&&PowerCombat.activeConstructs(p)==constructs,
                    "Unavailable native root preserves every original native variable and owned effect: "+id);
            var denial=new LinkedHashMap<String,Object>();
            denial.putAll(Map.of("reason",reason,"native_dispatch_recognized",true,"committed_casts",commits.size(),"mana_before",mana,
                    "mana_after",HunterMana.current(p),"cooldown_started",false,"native_qualification_available",false,"screen_capture",capture,"native_state_preserved",true));
            if(adoptedOnly){denial.put("world_sans_ranged_version",PowerPolicyServer.sansRangedVersion(p.server));
                denial.put("automatic_learning_available",false);denial.put("no_effects",true);}
            galleryNativeDenied.put(id,denial);
        });
        host.action("display actual native qualification reason "+id,()->mc.setScreen(new NativeQualificationSmokeScreen(id,skill.name(),reason)));
        host.captureScreen(capture,id,()->mc.screen instanceof NativeQualificationSmokeScreen screen&&screen.ability.equals(id)&&screen.frames()>1,
                ()->{var screen=(NativeQualificationSmokeScreen)mc.screen;return Map.of("ability",id,"reason",reason,"committed_casts",0,
                        "native_qualification_available",false,"drawn_frames",screen.frames());});
        host.action("close native qualification receipt "+id,()->mc.setScreen(null));
    }

    private com.huntersandgates.test.client.extensions.FamilyClientProbe.Host familyProbeHost(PowerCatalog.Ability skill){
        return new com.huntersandgates.test.client.extensions.FamilyClientProbe.Host(){
            @Override public void action(String name,Runnable task){RenderedClientSmoke.this.action(name,task);}
            @Override public void serverAction(String name,Consumer<ServerPlayer> task){RenderedClientSmoke.this.serverAction(name,task);}
            @Override public void serverAwait(String name,java.util.function.Predicate<ServerPlayer> condition){RenderedClientSmoke.this.serverAwait(name,condition::test);}
            @Override public void await(String name,BooleanSupplier condition){waitFor(name,condition);}
            @Override public void capture(String name,String source,int kind,int minimumAge){
                if(!source.equals(skill.id())||!name.startsWith("probe_"+skill.id()+"_")||minimumAge<0||minimumAge>1200)
                    throw new IllegalArgumentException("Family probe captures must be scoped to their own ability");
                action("family probe capture "+name,()->{beginCapture(name,kind);captureSource=source;captureMinimumAge=minimumAge;captureAfterFrames=worldFrames+1;});
                waitFor("family probe frame saved "+name,()->screenshots.containsKey(name));
            }
            @Override public void awaitCapture(String name){
                if(!name.equals("family_"+skill.id())&&!name.equals("firing_"+skill.id())&&!name.startsWith("probe_"+skill.id()+"_"))
                    throw new IllegalArgumentException("Family capture prerequisite must belong to its own ability");
                waitFor("family prerequisite frame saved "+name,()->screenshots.containsKey(name));
            }
            @Override public void captureScreen(String name,String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details){
                if(!source.equals(skill.id())||!name.startsWith("probe_"+skill.id()+"_"))
                    throw new IllegalArgumentException("Family screen capture must belong to its own ability");
                waitFor("prior capture finished before "+name,()->captureName==null);
                action("family screen capture "+name,()->{
                    check(mc.screen!=null,"Family screen is absent: "+name);beginCapture(name,-2);
                    familyCaptureScreen=mc.screen;familyScreenDetails=java.util.Objects.requireNonNull(details);
                    familyScreenReady=java.util.Objects.requireNonNull(ready);
                    familyCaptureAbility=source;
                });
                waitFor("family screen frame saved "+name,()->screenshots.containsKey(name));
            }
            @Override public void observeFrames(Consumer<RenderLevelStageEvent> observer){action("install family frame observation",()->familyFrameObservers.add(observer));}
            @Override public void armFrameCapture(String name,String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details){
                arm(name,source,ready,details,false);
            }
            @Override public void armCasterFrameCapture(String name,String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details){
                arm(name,source,ready,details,true);
            }
            private void arm(String name,String source,BooleanSupplier ready,java.util.function.Supplier<Map<String,Object>> details,boolean casterView){
                if(!source.equals(skill.id())||!name.startsWith("probe_"+skill.id()+"_"))throw new IllegalArgumentException("Short frame capture must belong to its family ability");
                action("arm actual short family phase "+name,()->{check(armedFamilyFrames.size()<4,"Too many simultaneous family frame captures");armedFamilyFrames.put(name,new ArmedFamilyFrame(source,ready,details,casterView));});
            }
            @Override public void check(boolean condition,String message){
                RenderedClientSmoke.this.check(condition,message);
                var checks=familyProbeChecks.computeIfAbsent(skill.id(),key->new java.util.LinkedHashSet<>());
                if(checks.size()<32)checks.add(message.length()>256?message.substring(0,256):message);
            }
        };
    }

    private long phoneWalletBefore;
    private ItemStack phoneHeldBefore=ItemStack.EMPTY;
    private boolean phoneScreen(String simple){
        return mc.screen!=null&&mc.screen.getClass().getName().equals("com.huntersandgates.client."+simple);
    }
    private void phonePlan(){
        serverAction("equip real smartphone in disposable native fixture",p->{
            phoneWalletBefore=PlayerGuildFunds.balance(p);
            check(phoneWalletBefore>=100&&!p.hasData(PhoneProfiles.SAVINGS),"Phone fixture requires native funds and no prior savings");
            phoneHeldBefore=p.getMainHandItem().copy();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PhoneItems.SMARTPHONE.get()));
            p.containerMenu.broadcastChanges();
        });
        waitFor("actual smartphone inventory synchronizes",()->mc.player!=null&&mc.player.getMainHandItem().is(PhoneItems.SMARTPHONE.get()));
        action("open actual smartphone through native held-item packet",()->mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND));
        waitFor("authenticated smartphone screen opens",()->mc.screen instanceof PhoneScreen);
        action("select native bank phone application",()->clickWidget("Bank"));
        waitFor("phone bank page selected",()->mc.screen instanceof PhoneScreen phone&&phone.activePage().equals("BANK"));
        screenCapture("phone_bank");
        action("open payments on phone",()->clickWidget("Payments"));
        waitFor("native payment review choices loaded",()->phoneScreen("PhoneFinanceScreen"));
        action("review real savings deposit",()->clickWidget("Review"));
        waitFor("phone deposit confirmation rendered",()->phoneScreen("PhoneTransactionScreen")
                &&widgets(mc.screen.children()).stream().anyMatch(w->w.visible&&w.active&&w.getMessage().getString().equals("Confirm")));
        screenCapture("phone_payment_confirm");
        action("confirm real native savings deposit",()->clickWidget("Confirm"));
        serverAwait("phone deposit debits original native wallet",p->PlayerGuildFunds.balance(p)==phoneWalletBefore-100
                &&p.hasData(PhoneProfiles.SAVINGS)&&p.getData(PhoneProfiles.SAVINGS).equals("1:"+p.getUUID()+":100"));
        waitFor("phone deposit reply received",()->phoneScreen("PhoneFinanceScreen")
                &&widgets(mc.screen.children()).stream().anyMatch(w->w.visible&&w.active&&w.getMessage().getString().equals("Back")));
        screenCapture("phone_payment_result");
        action("return from payments",()->clickWidget("Back"));
        action("close phone to refresh native quotes",()->clickWidget("Close"));
        waitTicks("native phone use cooldown expires",45);
        action("reopen native phone for withdrawal",()->mc.gameMode.useItem(mc.player,InteractionHand.MAIN_HAND));
        waitFor("reopened owned smartphone",()->mc.screen instanceof PhoneScreen);
        action("open bank again",()->clickWidget("Bank"));
        action("open refreshed payments",()->clickWidget("Payments"));
        waitFor("refreshed savings choices",()->phoneScreen("PhoneFinanceScreen"));
        action("select withdrawal choice",()->clickWidget("Next"));
        action("review native withdrawal",()->clickWidget("Review"));
        waitFor("withdrawal confirmation ready",()->phoneScreen("PhoneTransactionScreen")
                &&widgets(mc.screen.children()).stream().anyMatch(w->w.visible&&w.active&&w.getMessage().getString().equals("Confirm")));
        action("confirm native savings withdrawal",()->clickWidget("Confirm"));
        serverAwait("phone withdrawal restores exactly the original native wallet",p->PlayerGuildFunds.balance(p)==phoneWalletBefore
                &&p.getData(PhoneProfiles.SAVINGS).equals("1:"+p.getUUID()+":0"));
        waitFor("phone withdrawal reply received",()->phoneScreen("PhoneFinanceScreen")
                &&widgets(mc.screen.children()).stream().anyMatch(w->w.visible&&w.active&&w.getMessage().getString().equals("Back")));
        action("back to the phone after withdrawal",()->clickWidget("Back"));
        action("open marketplace on smartphone",()->clickWidget("Market"));
        screenCapture("phone_market");
        action("close the actual phone after verification",()->clickWidget("Close"));
        serverAction("restore held item and verify no money created",p->{
            check(PlayerGuildFunds.balance(p)==phoneWalletBefore,"Phone acceptance fixture changed native wealth");
            p.setItemInHand(InteractionHand.MAIN_HAND,phoneHeldBefore.copy());
            p.containerMenu.broadcastChanges();
        });
    }

    private void societyPlan() {
        serverAction("prepare funded society UI fixture", NativeSocietyServicesClientProbe::prepare);
        openSocietyPlan("initial");
        action("verify the custom native fonts are available", () -> {
            for(String id:List.of("inter","rajdhani","orbitron"))
                check(com.huntersandgates.client.settings.CivicTypography.loaded(id),"Missing native typography provider "+id);
        });
        screenCapture("society_overview");
        action("resize Society to desktop layout", () -> {
            mc.options.guiScale().set(1); mc.resizeDisplay();
            check(societyScreen().hasDesktopSidebar() && societyScreen().hasDashboardMetrics(),
                    "Society desktop layout or public metrics missing");
        });
        screenCapture("society_overview_wide");
        action("restore ordinary Society scale", () -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
        action("scroll actual public overview record into view",()->scrollSocietyRow("society"));
        waitTicks("render public dashboard control",3);
        action("open dedicated dashboard from actual overview record",()->clickSocietyRowAction("society","Open dashboard"));
        action("verify real public core records",()->check(mc.screen instanceof com.huntersandgates.client.settings.SocietyOverviewScreen dashboard
                &&dashboard.hasCoreRecords()&&dashboard.displays("society")&&!dashboard.showingNotices(),"Dashboard did not show the received public summaries"));
        screenCapture("society_dashboard");
        action("read included processing notices",()->clickWidget("Notices"));
        action("verify actual processing record",()->check(mc.screen instanceof com.huntersandgates.client.settings.SocietyOverviewScreen dashboard
                &&dashboard.showingNotices()&&dashboard.displays("work")&&dashboard.noticeCount()>=1,"Processing notices are missing the public work record"));
        screenCapture("society_dashboard_notices");
        action("return without sending a dashboard action",()->mc.screen.onClose());
        action("verify retained public overview response",()->check(societyReady(SocietyView.Page.OVERVIEW),"Read-only dashboard changed the directory request"));
        for (var page : List.of(SocietyView.Page.HUNTERS, SocietyView.Page.ACADEMY)) {
            if(page==SocietyView.Page.ACADEMY)serverAction("prepare actual local academy NPCs",NativeSocietyServicesClientProbe::prepareAcademy);
            societyPage(page); screenCapture("society_" + page.name().toLowerCase(java.util.Locale.ROOT));
            if(page==SocietyView.Page.HUNTERS){
                action("filter exact public native dossier",()->{
                    editWidget("Search society records").setValue(NativePresentationClientProbe.dossierName());
                    clickWidget("Filter");
                });
                waitFor("exact public native dossier arrives",()->societyReady(SocietyView.Page.HUNTERS)
                        &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativePresentationClientProbe.dossierProfileId())));
                action("scroll exact public native dossier into view",()->scrollSocietyRow(NativePresentationClientProbe.dossierProfileId()));
                waitTicks("render exact public dossier control",3);
                action("open public Hunter dossier",()->{
                    var row=societyScreen().snapshot().rows().stream().filter(r->r.id().equals(NativePresentationClientProbe.dossierProfileId())).findFirst().orElseThrow();
                    check(row.card() instanceof SocietyView.Dossier dossier && dossier.registered()
                                    && dossier.presenceEntityId()!=null,
                            "The exact public portrait fixture must have a disclosed Association license and tracked native presence");
                    clickSocietyRowAction(row.id(),"Open dossier");
                });
                waitFor("actual tracked native portrait renders in public dossier",()->mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen detail
                        &&detail.displays(NativePresentationClientProbe.dossierProfileId())&&detail.portraitAvailable());
                action("public dossier preserves native profile model and skin",()->{
                    var detail=(com.huntersandgates.client.settings.SocietyDetailScreen)mc.screen;
                    NativePresentationClientProbe.observeDossierPortrait(detail.portraitProfileId(),detail.portraitEntityId(),detail.portraitSkinKey());
                });
                screenCapture("society_hunter_dossier");
                action("return from read-only dossier",()->clickWidget("Back to directory"));
                serverAction("save registered native presentation identities", NativePresentationClientProbe::beforeSave);
            }else{
                societySection(com.huntersandgates.society.network.SocietyDirectory.Section.INSTITUTIONS);
                action("search exact academy fixture",()->{
                    editWidget("Search society records").setValue(NativeSocietyServicesClientProbe.academyName());
                    clickWidget("Filter");
                });
                waitFor("academy search returns authorized native record",()->societyReady(SocietyView.Page.ACADEMY)
                        &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativeSocietyServicesClientProbe.academyRecord())));
                action("scroll actual academy into view",()->scrollSocietyRow(NativeSocietyServicesClientProbe.academyRecord()));
                waitTicks("render academy record controls",3);
                action("open actual academy",()->clickSocietyRowAction(NativeSocietyServicesClientProbe.academyRecord(),"Open academy"));
                screenCapture("society_academy_details");
                action("open published instructor directory",()->clickWidget("Instructors"));
                screenCapture("society_academy_instructors");
                action("select exact native instructor",()->{
                    String label="Assign "+NativeSocietyServicesClientProbe.ACADEMY_TEACHER;
                    for(int attempt=0;attempt<32;attempt++){
                        if(widgets(mc.screen.children()).stream().anyMatch(w->w.active&&w.visible&&w.getMessage().getString().equals(label))){
                            clickWidget(label);return;
                        }
                        clickWidget("More");
                    }
                    throw new IllegalStateException("Actual instructor not found in academy pages");
                });
                action("choose exact native student in academy form",()->editWidget("Amount or selection").setValue(NativeSocietyServicesClientProbe.ACADEMY_PUPIL));
                action("submit owner-authorized mentor assignment",()->clickWidget("Confirm action"));
                societyApplied("academy mentorship");
                serverAction("academy packet assigns real NPC mentor without free lesson",NativeSocietyServicesClientProbe::academyAssigned);
            }
        }
        societyPage(SocietyView.Page.ASSOCIATION);
        action("register awakened Hunter through Association widget", () -> clickSocietyRowAction("license","Register"));
        societyApplied("registration");
        serverAction("Association packet registers actual native player", NativeSocietyServicesClientProbe::registered);
        screenCapture("society_association");
        societyPage(SocietyView.Page.ACADEMY);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.PLAYER_TRAINING);
        action("scroll to personal academy qualification",()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.PlayerAcademy).findFirst().orElseThrow();
            scrollSocietyRow(row.id());
        });
        waitTicks("render personal academy record control",3);
        action("open actual personal academy qualification",()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.PlayerAcademy).findFirst().orElseThrow();
            clickSocietyRowAction(row.id(),"Open courses");
            check(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy
                    &&academy.ready()&&!academy.enrolled()&&academy.certificateCount()==0&&academy.progress()==0
                    &&academy.required()==1&&!academy.canExam(),"A fresh personal academy record must not invent exam credit");
        });
        screenCapture("society_player_course");
        action("open personal certificate history",()->clickWidget("Certificates"));
        action("verify no unearned certificates",()->check(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy
                &&academy.showingCertificates()&&academy.certificateCount()==0,"Personal academy history invented an award"));
        screenCapture("society_player_certificates");
        action("return from personal academy without submitting",()->clickWidget("Back"));
        serverAction("personal course reader leaves enrollment and certificates unchanged",p->{
            var record=com.huntersandgates.society.SocietyServices.state(p.server).life().playerAcademy(p.getUUID());
            check(record.revision()==0&&record.enrollment()==null&&record.certificates().isEmpty(),
                    "Read-only player academy navigation mutated saved progression");
        });
        personalAcademyPlan();
        guildAdministrationPlan();
        serverAction("prepare disposable tournament UI arena pad", NativeTournamentClientProbe::prepare);
        serverAwait("prior native combat effects expire before tournament entry", NativeTournamentClientProbe::priorCombatEffectsExpired);
        societyPage(SocietyView.Page.TOURNAMENTS);
        action("scroll to tournament organizer controls", () -> scrollSocietyRow("tournament_setup"));
        waitTicks("render arena construction button", 3);
        action("open dedicated arena form", () -> clickSocietyRowAction("tournament_setup", "Build arena"));
        action("name tournament arena through native edit box", () -> editWidget("Amount or selection").setValue("Client Circuit"));
        action("build tournament arena through authenticated widget", () -> clickWidget("Confirm action"));
        societyApplied("arena construction");
        serverAction("tournament arena packet creates actual organizer record", NativeTournamentClientProbe::arenaBuilt);
        action("close tournament panel to view actual arena", () -> mc.setScreen(null));
        waitFor("native cinematic releases the original player before arena observation", () ->
                mc.player != null && mc.screen == null && nativeCinematicState().clear() && mc.getCameraEntity() == mc.player);
        serverAction("prepare original supported arena observation platform", NativeTournamentClientProbe::prepareArenaView);
        waitFor("all nine original observation support blocks reach the client before transfer", () ->
                arenaObservationSupportReady() && nativeCinematicState().clear() && mc.getCameraEntity() == mc.player);
        serverAction("view packet-built arena from supported observation platform", NativeTournamentClientProbe::viewArena);
        waitFor("physical tournament arena geometry reaches the client", this::arenaGeometryReady);
        waitFor("use unobstructed first-person arena camera", this::prepareArenaCamera);
        waitTicks("settle actual arena world frame", 8);
        waitFor("native rank ascension finishes before arena capture", this::arenaCaptureReady);
        screenshot("tournament_arena", -1);
        waitFor("restore ordinary camera after arena inspection", () -> {
            if(!nativeCinematicState().clear())return false;
            restoreArenaCamera();return true;
        });
        serverAction("return from temporary arena observation platform", NativeTournamentClientProbe::returnFromArenaView);
        // Server execution is not an acknowledgement that the client has
        // consumed the position update or completed native cinematics.
        // Opening a menu in that interval can cause it to be closed.
        waitForArenaReturn();
        openSocietyPlan("after arena inspection");
        societyPage(SocietyView.Page.TOURNAMENTS);
        action("scroll to constructed tournament arena", () -> scrollSocietyRow(NativeTournamentClientProbe.arenaId().toString()));
        waitTicks("render tournament event creation button", 3);
        action("open dedicated tournament form", () -> clickSocietyRowAction(NativeTournamentClientProbe.arenaId().toString(), "Create event"));
        action("choose training event rules through native edit box", () -> editWidget("Amount or selection").setValue("training open E"));
        action("create training tournament through authenticated widget", () -> clickWidget("Confirm action"));
        societyApplied("event creation");
        serverAction("tournament creation packet opens actual training bracket", NativeTournamentClientProbe::created);
        action("scroll to open tournament entry", () -> scrollSocietyRow(NativeTournamentClientProbe.eventId().toString()));
        waitTicks("render tournament entry button", 3);
        action("enter tournament through authenticated widget", () -> clickSocietyRowAction(NativeTournamentClientProbe.eventId().toString(), "Enter"));
        societyApplied("tournament entry");
        serverAction("tournament entry packet enrolls actual player without new gold", NativeTournamentClientProbe::entered);
        nativeTournamentEnrollmentPlan();
        action("inspect entered tournament record", () -> scrollSocietyRow(NativeTournamentClientProbe.eventId().toString()));
        waitTicks("render enrolled tournament record", 3);
        screenCapture("society_tournaments");
        action("open actual entrant list for tournament",()->{
            tournamentEnrollmentReceipt=societyScreen().snapshot();
            clickSocietyRowAction(NativeTournamentClientProbe.eventId().toString(),"Open bracket");
        });
        action("unstarted event does not fabricate bracket results",()->check(mc.screen instanceof com.huntersandgates.client.settings.TournamentBracketScreen view
                &&!view.showingBracket()&&view.displays(NativeTournamentClientProbe.eventId().toString()),"Enrollment should show real entrants, not an invented draw"));
        action("verify actual native tournament enrollment receipt",()->{
            NativeTournamentEnrollmentClientProbe.receivedReceipt(tournamentEnrollmentReceipt);
            check(mc.screen instanceof com.huntersandgates.client.settings.TournamentBracketScreen view
                    &&view.displays(NativeTournamentEnrollmentClientProbe.eventId())&&!view.showingBracket(),
                    "The selected NPC receipt must display the same actual undrawn event");
        });
        screenCapture("society_tournament_npc_receipt");
        screenCapture("society_tournament_entrants");
        action("return to actual tournament directory",()->clickWidget("Back to directory"));
        action("resize tournaments to desktop layout", () -> {
            mc.options.guiScale().set(1); mc.resizeDisplay();
            check(societyScreen().hasDesktopSidebar(), "Tournament desktop record inspector did not open");
        });
        screenCapture("society_tournaments_wide");
        action("restore ordinary tournament GUI scale", () -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
        action("scroll to enrolled tournament withdrawal", () -> scrollSocietyRow(NativeTournamentClientProbe.eventId().toString()));
        waitTicks("render tournament withdrawal button", 3);
        action("withdraw tournament through authenticated widget", () -> {
            var row=societyScreen().snapshot().rows().stream().filter(r -> r.id().equals(NativeTournamentClientProbe.eventId().toString())).findFirst().orElseThrow();
            String label=row.actions().stream().filter(a -> a.verb().equals("tournament_withdraw")).findFirst().orElseThrow().label();
            clickSocietyRowAction(row.id(), label);
        });
        societyApplied("tournament withdrawal");
        serverAction("tournament withdrawal releases entry without minting prizes", NativeTournamentClientProbe::withdrawn);
        serverAction("player tournament withdrawal preserves the native NPC entry",NativeTournamentEnrollmentClientProbe::playerWithdrawn);
        // Only the following combat scenes need the level-100 System Job.
        // Its setup must precede the separate limiter baseline and spend.
        prepareClassTechniqueGroup(PowerFamily.SANS);
        serverAction("prepare isolated limiter neutral gear and retain original loadout",NativeTournamentClientProbe::prepareClientLease);
        serverAwait("independent limiter fixture waits for prior native combat effects to expire",NativeTournamentClientProbe::leaseEffectsSettled);
        serverAction("measure original neutral server stats after passive effects settle",NativeTournamentClientProbe::measureNeutral);
        waitFor("uncapped neutral tournament stats agree before the lease", this::neutralTournamentStats);
        serverAction("issue isolated E limiter through real server network", NativeTournamentClientProbe::beginClientLease);
        waitFor("native tournament limiter reaches the real client", () -> mc.player != null && clientVars() != null
                && com.huntersandgates.tournament.TournamentSuppression.cap(mc.player) == com.huntersandgates.platform.HumanPotential.Rank.E
                && NativeTournamentClientProbe.clientLease().equals(com.huntersandgates.tournament.TournamentSuppression.matchId(mc.player))
                && HunterMana.maximum(mc.player) <= 1000
                && net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player) <= 5
                && HunterMana.current(mc.player) == NativeTournamentClientProbe.spentMana()
                && mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) <= .12001);
        waitTicks("native client recalculates the limited HUD denominator", 25);
        action("native client APIs and HUD remain limited after refresh", () -> {
            check(com.huntersandgates.tournament.TournamentSuppression.limited(mc.player), "The real client lease disappeared before its server clear");
            NativeTournamentClientProbe.clientLeaseApplied(HunterMana.maximum(mc.player),
                    net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player), clientVars().Mana,
                    HunterMana.current(mc.player), mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED));
        });
        serverAction("end isolated limiter without restoring spent native mana", NativeTournamentClientProbe::endClientLease);
        waitFor("native tournament limiter clear reaches the real client", () -> neutralTournamentStats()
                && mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > .12);
        waitTicks("native client recalculates the restored HUD denominator", 25);
        action("native client clear restores maxima without a mana refill", () ->
                NativeTournamentClientProbe.clientLeaseCleared(HunterMana.maximum(mc.player),
                        net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player), clientVars().Mana,
                        HunterMana.current(mc.player), mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED)));
        serverAction("restore isolated client limiter fixture equipment and regeneration", NativeTournamentClientProbe::finishClientLeaseProbe);
        serverAction("prepare actual published archive fixture",NativeSocietyServicesClientProbe::prepareArchive);
        societyPage(SocietyView.Page.NEWS); screenCapture("society_news");
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.REPORTS);
        action("find original archive wording",()->{
            editWidget("Search society records").setValue(NativeSocietyServicesClientProbe.ARCHIVE_TEXT);clickWidget("Filter");
        });
        waitFor("original archived report received",()->societyReady(SocietyView.Page.NEWS)
                &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativeSocietyServicesClientProbe.archiveRecord())));
        action("verify article is the original unverified publication",()->{
            var record=societyScreen().snapshot().rows().stream().filter(r->r.id().equals(NativeSocietyServicesClientProbe.archiveRecord())).findFirst().orElseThrow();
            check(record.card() instanceof SocietyView.NewsArticle article&&!article.verified()
                    &&article.body().equals(NativeSocietyServicesClientProbe.ARCHIVE_TEXT),"Article changed the published wording or verification");
            scrollSocietyRow(record.id());
        });
        waitTicks("render actual news article button",3);
        action("read recorded article",()->clickSocietyRowAction(NativeSocietyServicesClientProbe.archiveRecord(),"Read article"));
        screenCapture("society_news_article");
        action("return to historical archive",()->clickWidget("Back to directory"));
        societyPage(SocietyView.Page.MARKET);
        action("open dedicated auction form", () -> clickWidget("Auction held item"));
        action("enter auction reserve through native edit box", () -> editWidget("Amount or selection").setValue("1000000000"));
        action("resize an unsubmitted auction review to desktop scale",()->{
            var review=mc.screen;
            mc.options.guiScale().set(1);mc.resizeDisplay();
            check(mc.screen==review&&editWidget("Amount or selection").getValue().equals("1000000000"),
                    "Resizing an action review lost its exact unsubmitted amount");
        });
        action("restore ordinary auction review scale",()->{
            var review=mc.screen;
            mc.options.guiScale().set(2);mc.resizeDisplay();
            check(mc.screen==review&&editWidget("Amount or selection").getValue().equals("1000000000"),
                    "Restoring review scale changed the exact unsubmitted amount");
        });
        action("auction held item through real client packet", () -> clickWidget("Confirm action"));
        societyApplied("auction");
        serverAction("auction packet preserves original item in escrow", NativeSocietyServicesClientProbe::auctionOpened);
        serverAction("prepare distinct marked comparison item",NativeSocietyServicesClientProbe::prepareComparisonItem);
        action("open second actual auction form",()->clickWidget("Auction held item"));
        action("enter second exact auction reserve",()->editWidget("Amount or selection").setValue(
                Long.toString(NativeSocietyServicesClientProbe.COMPARISON_RESERVE)));
        action("auction comparison item through real client packet",()->clickWidget("Confirm action"));
        societyApplied("comparison auction");
        serverAction("two exact items remain in native escrow",NativeSocietyServicesClientProbe::comparisonEscrowed);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.AUCTIONS);
        action("filter to both actual native comparison lots",()->{
            editWidget("Search society records").setValue("Society escrow");clickWidget("Filter");
        });
        waitFor("both authorized comparison previews received",()->societyReady(SocietyView.Page.MARKET)
                &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativeSocietyServicesClientProbe.auctionId().toString()))
                &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativeSocietyServicesClientProbe.comparisonAuctionId().toString())));
        action("market renders the exact escrow item type and condition", () -> {
            var row=societyScreen().snapshot().rows().stream().filter(r->r.id().equals(NativeSocietyServicesClientProbe.auctionId().toString())).findFirst().orElseThrow();
            check(row.card() instanceof SocietyView.ItemPreview preview
                    &&preview.itemId().equals("minecraft:diamond_sword")&&preview.count()==1&&preview.damage()==87&&preview.maxDamage()>87,
                    "The actual auction icon and durability were not received");
        });
        screenCapture("society_market");
        action("scroll exact escrow preview into view",()->scrollSocietyRow(NativeSocietyServicesClientProbe.auctionId().toString()));
        waitTicks("render actual item inspection control",3);
        action("inspect exact native auction",()->clickSocietyRowAction(NativeSocietyServicesClientProbe.auctionId().toString(),"Inspect item"));
        action("verify inspector received exact native auction condition and reserve",()->check(
                mc.screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen inspect
                &&inspect.itemType().equals("minecraft:diamond_sword")&&inspect.damage()==87
                &&inspect.reserve()==1000000000L&&!inspect.showingComparison()
                &&inspect.metadata().available()&&!inspect.metadata().enchantments().isEmpty(),
                "Inspection changed the native preview or lost the visible enchantment"));
        screenCapture("society_market_inspect");
        action("open read-only comparison mode",()->clickWidget("Compare"));
        action("verify comparison mode",()->check(mc.screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen inspect
                &&inspect.showingComparison()&&inspect.displays(NativeSocietyServicesClientProbe.auctionId().toString())
                &&inspect.comparisonCount()==1
                &&inspect.comparisonLotId().equals(NativeSocietyServicesClientProbe.comparisonAuctionId().toString())
                &&inspect.comparisonItemType().equals("minecraft:diamond_sword")&&inspect.comparisonDamage()==31
                &&inspect.comparisonReserve()==NativeSocietyServicesClientProbe.COMPARISON_RESERVE,
                "Comparison must show the distinct second actual auction with its own condition and reserve"));
        screenCapture("society_market_compare");
        action("resize exact comparison to desktop scale",()->{
            var screen=mc.screen;mc.options.guiScale().set(1);mc.resizeDisplay();
            check(mc.screen==screen&&screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen inspect
                    &&inspect.showingComparison()&&inspect.showingSideBySide()
                    &&inspect.comparisonLotId().equals(NativeSocietyServicesClientProbe.comparisonAuctionId().toString()),
                    "Desktop resize lost the exact two-item comparison");
        });
        screenCapture("society_market_compare_wide");
        action("restore ordinary comparison scale",()->{mc.options.guiScale().set(2);mc.resizeDisplay();});
        action("return without bidding or claiming",()->mc.screen.onClose());
        action("verify retained market response",()->check(societyReady(SocietyView.Page.MARKET),"Inspection changed the directory request"));
        serverAction("market inspection preserves escrow and native wallet",NativeSocietyServicesClientProbe::auctionOpened);
        serverAction("market comparison preserves both exact lots and native wallet",NativeSocietyServicesClientProbe::comparisonReadOnly);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.ALL);
        action("scroll to distinct comparison auction",()->scrollSocietyRow(NativeSocietyServicesClientProbe.comparisonAuctionId().toString()));
        waitTicks("render comparison auction cancellation",3);
        action("cancel comparison auction through real widget",()->clickSocietyRowAction(NativeSocietyServicesClientProbe.comparisonAuctionId().toString(),"Cancel auction"));
        societyApplied("comparison auction cancellation");
        action("scroll to exact comparison warehouse lot",()->scrollSocietyRow(NativeSocietyServicesClientProbe.comparisonAuctionId().toString()));
        waitTicks("render comparison item claim",3);
        action("collect comparison item through real widget",()->clickSocietyRowAction(NativeSocietyServicesClientProbe.comparisonAuctionId().toString(),"Collect item"));
        societyApplied("comparison item claim");
        serverAction("comparison item returns once without disturbing original escrow",NativeSocietyServicesClientProbe::comparisonReturned);
        societyPage(SocietyView.Page.SERVICES);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.INSURANCE);
        action("insurance directory contains only the native insurance record", () ->
            check(societyScreen().snapshot().total()==1&&societyScreen().snapshot().rows().getFirst().id().equals("insurance"),
                "Insurance subsection did not filter native records"));
        action("review insurance before payment", () -> clickSocietyRowAction("insurance","Review coverage"));
        societyApplied("insurance quote");
        serverAction("reviewing service quote leaves native gold untouched", NativeSocietyServicesClientProbe::quoteReviewed);
        screenCapture("society_quote");
        action("verify server-issued quote card", () -> {
            var row=societyScreen().snapshot().rows().stream().filter(r->r.actions().stream().anyMatch(a->a.verb().equals("accept_offer"))).findFirst().orElseThrow();
            check(row.card() instanceof SocietyView.QuotePreview quote&&quote.gold()==350&&quote.days()==7&&quote.subject()==null&&quote.offhand()==null,
                    "Insurance must have its exact cost and duration, without unrelated held items");
        });
        action("scroll to actual service quote details",()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.QuotePreview).findFirst().orElseThrow();
            scrollSocietyRow(row.id());
        });
        waitTicks("render service quote details control",3);
        action("open actual native quote detail record",()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.QuotePreview).findFirst().orElseThrow();
            clickSocietyRowAction(row.id(),"Service details");
            check(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen details
                    &&details.ready()&&details.recordKind().equals("QUOTE")&&details.quoteGold()==350
                    &&details.quoteDays()==7&&!details.showingActions(),"Exact received quote details must be read-only");
        });
        screenCapture("society_service_quote_details");
        action("show actual quote actions",()->clickWidget("Actions"));
        action("verify service quote actions remain local",()->check(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen details
                &&details.showingActions()&&details.offeredActions()==2,"Quote reader lost its authenticated actions"));
        screenCapture("society_service_quote_actions");
        action("return from native quote reader",()->clickWidget("Back"));
        serverAction("native quote reader does not charge wallet",NativeSocietyServicesClientProbe::quoteReviewed);
        action("open dedicated insurance contract review", () -> {
            var row=societyScreen().snapshot().rows().stream().filter(r->r.actions().stream().anyMatch(a->a.verb().equals("accept_offer"))).findFirst().orElseThrow();
            clickSocietyRowAction(row.id(),"Accept service");
        });
        serverAction("contract review still leaves native gold untouched", NativeSocietyServicesClientProbe::quoteReviewed);
        screenCapture("society_contract_review");
        action("resize an unsubmitted insurance review",()->{
            var review=mc.screen;
            mc.options.guiScale().set(1);mc.resizeDisplay();
            check(mc.screen==review,"Resizing the contract review changed its target screen");
        });
        serverAction("resized contract review still leaves native gold untouched",NativeSocietyServicesClientProbe::quoteReviewed);
        action("restore ordinary insurance review scale",()->{
            var review=mc.screen;
            mc.options.guiScale().set(2);mc.resizeDisplay();
            check(mc.screen==review,"Restoring scale changed the contract review");
        });
        action("cancel review without submitting",()->clickWidget("Cancel"));
        action("reopen exact insurance quote",()->clickWidget("Accept service"));
        serverAction("cancelled and reopened review still leaves gold untouched",NativeSocietyServicesClientProbe::quoteReviewed);
        action("accept displayed insurance fee through client widget", () -> clickWidget("Confirm action"));
        societyApplied("insurance purchase");
        serverAction("accepted service pays exactly one native premium", NativeSocietyServicesClientProbe::insurancePaid);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.CONTRACTS);
        action("scroll to purchased native service contract", () -> scrollSocietyRow(NativeSocietyServicesClientProbe.contractId().toString()));
        waitTicks("render purchased service row", 3);
        screenCapture("society_services");
        action("open actual purchased native contract details",()->{
            clickSocietyRowAction(NativeSocietyServicesClientProbe.contractId().toString(),"Service details");
            check(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen details
                    &&details.ready()&&details.recordKind().equals("CONTRACT")
                    &&details.contractStatus().equals("ACTIVE")&&details.contractEnds()>=details.snapshotDay()
                    &&details.contractRetainer()>=0,"Owner contract detail lost its actual terms");
        });
        screenCapture("society_service_contract_details");
        action("review native contract actions",()->clickWidget("Actions"));
        action("verify actual contract offers cancellation",()->check(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen details
                &&details.showingActions()&&details.offeredActions()==1,"Contract did not preserve its authenticated cancellation action"));
        screenCapture("society_service_contract_actions");
        action("review contract cancellation without submission",()->{
            clickWidget("Cancel contract");
            check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen,
                    "Contract reader must open an explicit confirmation, not send cancellation");
        });
        action("dismiss contract cancellation review",()->clickWidget("Cancel"));
        serverAction("native contract detail and dismissed review conserve wallet and terms",NativeSocietyServicesClientProbe::contractReadOnly);
        societyPage(SocietyView.Page.SETTINGS);
        action("scroll to native career policy", () -> scrollSocietyRow("life"));
        action("owner changes career policy through native widget", () -> clickWidget("Toggle careers"));
        societyApplied("owner policy");
        serverAction("society owner packet changes actual policy", NativeSocietyServicesClientProbe::careersChanged);
        screenCapture("society_settings");
        serverAction("concurrent society policy edit advances server revision", NativeSocietyServicesClientProbe::concurrentPolicyChange);
        action("keep career choice visible for stale policy check", () -> scrollSocietyRow("life"));
        action("send stale society policy choice", () -> clickWidget("Toggle careers"));
        waitFor("stale society choice receives conflict", () -> societyReady(SocietyView.Page.SETTINGS)
                && societyScreen().snapshot().status().equals("conflict"));
        serverAction("stale society packet preserves current policy", NativeSocietyServicesClientProbe::staleRejected);
        screenCapture("society_conflict");
        action("close society UI after verification", () -> mc.setScreen(null));
    }

    private void historyArchivePlan() {
        var first = new HistoryArchiveView.View[1];
        openSocietyPlan("world history");
        societyPage(SocietyView.Page.NEWS);
        action("show World History action in News", () -> scrollSocietyRow("world-history"));
        waitTicks("settle visible archive entry", 3);
        action("open public history through authenticated News widget", () -> clickSocietyRowAction("world-history","Open archive"));
        waitFor("connected client receives populated public archive", () -> mc.screen instanceof HistoryArchiveScreen archive &&
                !archive.pending() && archive.snapshot().status() == HistoryArchiveView.Status.READY &&
                archive.snapshot().total() >= NativeHistoryClientProbe.publicFloor() &&
                archive.snapshot().page() == 0 && archive.snapshot().rows().size() == 8);
        action("freeze first archive page ceiling", () -> first[0] = ((HistoryArchiveScreen)mc.screen).snapshot());
        screenCapture("history_archive_first");
        waitTicks("respect archive request budget", 20);
        action("request next public archive page", () -> clickWidget("Next"));
        waitFor("second page retains frozen public prefix", () -> mc.screen instanceof HistoryArchiveScreen archive &&
                !archive.pending() && archive.snapshot().page() == 1 &&
                archive.snapshot().total() == first[0].total() && archive.snapshot().ceiling() == first[0].ceiling());
        screenCapture("history_archive_second");
        waitTicks("respect archive filter request budget", 20);
        action("choose Hunter history filter", () -> clickWidget("All records >"));
        waitFor("filtered page uses same public prefix", () -> mc.screen instanceof HistoryArchiveScreen archive &&
                !archive.pending() && archive.snapshot().filter() == HistoryArchiveView.Filter.HUNTERS &&
                archive.snapshot().page() == 0 && archive.snapshot().ceiling() == first[0].ceiling() &&
                archive.snapshot().total() >= 18 && archive.snapshot().rows().stream().allMatch(
                        row -> row.group() == HistoryArchiveView.Group.HUNTERS));
        screenCapture("history_archive_hunters");
        action("close archive to its calling News page", () -> clickWidget("Close"));
        waitFor("calling News page receives its acknowledged action reply", () -> societyReady(SocietyView.Page.NEWS)
                && societyScreen().snapshot().status().equals("applied"));
        action("return to world after history verification", () -> mc.setScreen(null));
    }

    private void personalAcademyPlan() {
        action("close empty academy before travelling to registered region",()->mc.setScreen(null));
        serverAction("prepare actual local personal academy examiner",NativePlayerAcademyClientProbe::prepare);
        waitForPersonalAcademyPosition(false);
        openSocietyPlan("personal academy enrollment");
        societyPage(SocietyView.Page.ACADEMY);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.PLAYER_TRAINING);
        for(var course:com.huntersandgates.society.life.PlayerAcademyProgress.Course.values()) {
            int index=course.ordinal(),number=index+1;
            openPersonalAcademyRecord("eligible course "+number,index,0,course.clears(),false,false);
            action("review actual personal academy enrollment "+number,()->{
                clickWidget("Enroll course");
                check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen
                        &&mc.screen.getTitle().getString().equals("Enroll course"),"Enrollment must open its real review");
            });
            action("confirm personal academy enrollment "+number,()->clickWidget("Confirm action"));
            societyApplied("personal academy enrollment "+number);
            serverAction("personal academy enrollment uses current native checkpoint "+number,p->NativePlayerAcademyClientProbe.enrolled(p,index));
            openPersonalAcademyRecord("enrolled course "+number,index,0,course.clears(),true,false);
            screenCapture("society_player_enrolled_"+number);
            if(index==0){
                compactInterfaceRecord("academy",true);
                screenCapture("society_player_enrolled_compact");
                restoreInterfaceRecordSize("academy");
            }
            action("return from enrolled course "+number,()->clickWidget("Back"));
            serverAction("record actual new native clears for academy course "+number,p->NativePlayerAcademyClientProbe.recordClears(p,index));
            societyPage(SocietyView.Page.ACADEMY);
            openPersonalAcademyRecord("exam ready course "+number,index,course.clears(),course.clears(),true,true);
            screenCapture("society_player_exam_ready_"+number);
            if(index==0) {
                action("review first earned academy examination without submitting",()->{
                    clickWidget("Take examination");
                    check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen
                            &&mc.screen.getTitle().getString().equals("Take examination"),"Examination must open its real review");
                });
                action("cancel first earned academy examination review",()->clickWidget("Cancel"));
                serverAction("cancelled academy review awards nothing",NativePlayerAcademyClientProbe::cancelledReview);
                openPersonalAcademyRecord("exam ready after cancelled review",index,course.clears(),course.clears(),true,true);
            }
            action("review earned personal academy examination "+number,()->{
                clickWidget("Take examination");
                check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen
                        &&mc.screen.getTitle().getString().equals("Take examination"),"Examination must open its real review");
            });
            action("confirm earned personal academy examination "+number,()->clickWidget("Confirm action"));
            societyApplied("personal academy examination "+number);
            serverAction("personal academy exam records one certificate without native rewards "+number,p->NativePlayerAcademyClientProbe.examined(p,index));
            int required=number==1?3:number==2?5:0;
            openPersonalAcademyRecord("earned course "+number,number,0,required,false,false);
            action("read earned certificate history "+number,()->clickWidget("Certificates"));
            action("verify earned certificate history "+number,()->check(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy
                    &&academy.showingCertificates()&&academy.certificateCount()==number,"The real examination must publish its earned certificate"));
            screenCapture("society_player_earned_"+number);
            action("return from earned certificate history "+number,()->clickWidget("Back"));
        }
        action("close academy before returning from local examination",()->mc.setScreen(null));
        serverAction("restore academy travel without rewriting citizenship",NativePlayerAcademyClientProbe::restorePosition);
        waitForPersonalAcademyPosition(true);
        openSocietyPlan("after personal academy examination");
    }

    private void openPersonalAcademyRecord(String label,int certificates,int progress,int required,boolean enrolled,boolean canExam) {
        action("scroll actual personal academy record "+label,()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.PlayerAcademy).findFirst().orElseThrow();
            scrollSocietyRow(row.id());
        });
        waitTicks("render personal academy controls "+label,3);
        action("open actual personal academy record "+label,()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.card() instanceof SocietyView.PlayerAcademy).findFirst().orElseThrow();
            clickSocietyRowAction(row.id(),"Open courses");
            check(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy
                    &&academy.ready()&&academy.certificateCount()==certificates&&academy.progress()==progress
                    &&academy.required()==required&&academy.enrolled()==enrolled&&academy.canExam()==canExam
                    &&!academy.showingCertificates(),"Personal academy must display its exact current server record: "+label);
        });
    }

    private Map<String,Object> academyPositionDiagnostic=Map.of();

    /** Observe position acknowledgement and native cinematics; never cancel the native cinematic owner. */
    private void waitForPersonalAcademyPosition(boolean returning) {
        int[] stable={-1,-1};
        waitFor(returning?"client observes settled return from academy":"client observes settled arrival at registered academy",()->{
            Vec3 destination=returning?NativePlayerAcademyClientProbe.returnPosition():NativePlayerAcademyClientProbe.position();
            var cinematic=nativeCinematicState();
            boolean arrived=mc.player!=null&&mc.level!=null&&destination!=null&&mc.player.isAlive()&&mc.screen==null
                    &&mc.player.position().distanceToSqr(destination)<=.25&&mc.player.onGround()&&cinematic.clear();
            var diagnostic=new LinkedHashMap<String,Object>();
            diagnostic.put("returning",returning);diagnostic.put("arrived",arrived);diagnostic.put("tick",tick);
            diagnostic.put("cinematic_active",cinematic.active());diagnostic.put("cinematics_queued",cinematic.queued());
            diagnostic.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());
            if(destination!=null)diagnostic.put("destination",List.of(destination.x,destination.y,destination.z));
            if(mc.player!=null){
                diagnostic.put("position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()));
                diagnostic.put("on_ground",mc.player.onGround());diagnostic.put("no_gravity",mc.player.isNoGravity());
                diagnostic.put("no_physics",mc.player.noPhysics);diagnostic.put("alive",mc.player.isAlive());
                if(destination!=null)diagnostic.put("distance_squared",mc.player.position().distanceToSqr(destination));
            }
            academyPositionDiagnostic=Map.copyOf(diagnostic);
            if(!arrived){stable[0]=stable[1]=-1;return false;}
            if(stable[0]<0){stable[0]=tick;stable[1]=worldFrames;}
            return tick-stable[0]>=10&&worldFrames-stable[1]>=4;
        });
    }

    private void compactInterfaceRecord(String name,boolean academy){
        action("fit "+name+" to a compact viewport without changing global GUI scale",()->{
            int scale=mc.options.guiScale().get();
            mc.screen.resize(mc,320,180);
            check(mc.options.guiScale().get()==scale&&mc.screen.width==320&&mc.screen.height==180
                    &&(academy?mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen a&&a.ready()
                    :mc.screen instanceof com.huntersandgates.client.settings.GuildAdministrationScreen g&&g.ready()),
                    "Compact record must retain its controls and readable content without a global scale change");
            for(var widget:widgets(mc.screen.children()))if(widget.visible)
                check(widget.getX()>=0&&widget.getY()>=0&&widget.getRight()<=320&&widget.getBottom()<=180,
                        "Compact record control is outside its logical viewport: "+widget.getMessage().getString());
        });
    }
    private void restoreInterfaceRecordSize(String name){
        action("restore ordinary "+name+" viewport",()->mc.screen.resize(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight()));
    }

    private SocietyScreen tournamentEnrollmentDirectory;
    private SocietyView.Snapshot tournamentEnrollmentReceipt;
    private void nativeTournamentEnrollmentPlan() {
        serverFixture("prepare actual willing native tournament candidate",NativeTournamentEnrollmentClientProbe::prepare);
        serverAwait("native tournament candidate remains loaded and eligible",NativeTournamentEnrollmentClientProbe::ready);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.ORGANIZER);
        action("filter exact native tournament candidate",()->{
            editWidget("Search society records").setValue(NativeTournamentEnrollmentClientProbe.hunterName());clickWidget("Filter");
        });
        waitFor("exact native tournament candidate snapshot arrives",()->societyReady(SocietyView.Page.TOURNAMENTS)
                &&societyScreen().snapshot().status().equals("loaded")
                &&societyScreen().snapshot().rows().stream().anyMatch(row->row.id().equals(NativeTournamentEnrollmentClientProbe.target())));
        action("verify disclosed native tournament candidate snapshot",()->{
            tournamentEnrollmentDirectory=societyScreen();
            NativeTournamentEnrollmentClientProbe.receivedCandidate(tournamentEnrollmentDirectory.snapshot());
            scrollSocietyRow(NativeTournamentEnrollmentClientProbe.target());
        });
        waitTicks("render native tournament candidate control",3);
        screenCapture("society_tournament_npc_candidates");
        action("review selected native tournament entry",this::reviewNativeTournamentEntry);
        serverAction("native tournament entry review conserves state",NativeTournamentEnrollmentClientProbe::reviewed);
        screenCapture("society_tournament_npc_review");
        action("cancel selected native tournament entry",()->clickWidget("Cancel"));
        serverAction("cancelled native tournament entry conserves state",NativeTournamentEnrollmentClientProbe::cancelled);
        action("reopen selected native tournament entry",this::reviewNativeTournamentEntry);
        action("confirm selected native tournament entry",()->clickWidget("Confirm action"));
        societyApplied("native NPC tournament entry");
        serverAction("native tournament entry packet enrolls exact Hunter",NativeTournamentEnrollmentClientProbe::applied);
        action("clear native tournament candidate filter after enrollment",()->{editWidget("Search society records").setValue("");clickWidget("Filter");});
        waitFor("unfiltered tournament snapshot after native enrollment arrives",()->societyReady(SocietyView.Page.TOURNAMENTS)
                &&societyScreen().snapshot().status().equals("loaded"));
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.EVENTS);
    }
    private void reviewNativeTournamentEntry() {
        clickSocietyRowAction(NativeTournamentEnrollmentClientProbe.target(),NativeTournamentEnrollmentClientProbe.LABEL);
        check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen review
                        &&review.reviews(tournamentEnrollmentDirectory,NativeTournamentEnrollmentClientProbe.target(),NativeTournamentEnrollmentClientProbe.LABEL)
                        &&!tournamentEnrollmentDirectory.pending()
                        &&widgets(mc.screen.children()).stream().noneMatch(EditBox.class::isInstance),
                "Native NPC entry must review the exact received choice without submitting or requiring an identifier input");
    }
    private boolean nativeTournamentCandidateVisible() {
        var list=societyList();
        var entry=(GuiEventListener)((List<?>)list.children()).get(societyRowIndex(NativeTournamentEnrollmentClientProbe.target()));
        return widgets(List.of(entry)).stream().anyMatch(widget->widget.active&&widget.visible
                &&widget.getMessage().getString().equals(NativeTournamentEnrollmentClientProbe.LABEL)
                &&widget.getX()>=list.getX()&&widget.getRight()<=list.getRight()
                &&widget.getY()>=list.getY()&&widget.getBottom()<=list.getBottom());
    }

    private SocietyScreen guildAdministrationDirectory;

    private void openGuildAdministration(boolean afterGrade) {
        societyPage(SocietyView.Page.OVERVIEW);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.GUILDS);
        action("filter exact native administration guild",()->{
            editWidget("Search society records").setValue(NativeGuildAdministrationClientProbe.GUILD_NAME);
            clickWidget("Filter");
        });
        waitFor("exact native administration guild snapshot arrives",()->societyReady(SocietyView.Page.OVERVIEW)
                &&societyScreen().snapshot().rows().stream().anyMatch(r->r.id().equals(NativeGuildAdministrationClientProbe.guildId())));
        action("verify received native guild administration record",()->{
            var row=societyScreen().snapshot().rows().stream().filter(r->r.id().equals(NativeGuildAdministrationClientProbe.guildId())).findFirst().orElseThrow();
            NativeGuildAdministrationClientProbe.received(row,afterGrade);
            guildAdministrationDirectory=societyScreen();
            scrollSocietyRow(row.id());
        });
        waitTicks("render exact native guild administration opener",3);
        action("open exact native guild management",()->clickSocietyRowAction(NativeGuildAdministrationClientProbe.guildId(),"Open guild"));
        action("open native owner administration",()->{
            clickWidget("Administration");
            check(mc.screen instanceof com.huntersandgates.client.settings.GuildAdministrationScreen screen
                    &&screen.ready()&&screen.displays(NativeGuildAdministrationClientProbe.guildId())
                    &&screen.treasury()==NativeGuildAdministrationClientProbe.treasury()
                    &&screen.nativeRoster()==NativeGuildAdministrationClientProbe.roster()&&!screen.isPauseScreen(),
                    "Administration must render the actual non-pausing owner snapshot");
        });
    }
    private void guildAdministrationTab(String label,String expected) {
        action("select guild administration "+expected,()->{
            clickWidget(label);
            check(mc.screen instanceof com.huntersandgates.client.settings.GuildAdministrationScreen screen
                    &&screen.ready()&&screen.displays(NativeGuildAdministrationClientProbe.guildId())
                    &&screen.activeTab().equals(expected),"Guild administration opened a different tab or native guild");
        });
    }
    private void leaveGuildAdministration() {
        action("return from guild administration to management",()->clickWidget("Back"));
        action("return from guild management to directory",()->clickWidget("Back to directory"));
    }
    private void guildAdministrationPlan() {
        serverAction("prepare actual native guild administration fixture",NativeGuildAdministrationClientProbe::prepare);
        openGuildAdministration(false);
        screenCapture("society_guild_finances");
        guildAdministrationTab("Logistics","LOGISTICS");
        screenCapture("society_guild_logistics");
        guildAdministrationTab("Diplomacy","DIPLOMACY");
        screenCapture("society_guild_diplomacy");
        guildAdministrationTab("Personnel","PERSONNEL");
        screenCapture("society_guild_personnel");
        compactInterfaceRecord("guild personnel",false);
        screenCapture("society_guild_personnel_compact");
        restoreInterfaceRecordSize("guild personnel");
        action("review exact native guild officer assignment",()->{
            clickWidget("Officer");
            check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen review
                    &&review.reviews(guildAdministrationDirectory,NativeGuildAdministrationClientProbe.guildId()+"/"+NativeGuildAdministrationClientProbe.memberId(),"Assign officer")
                    &&!guildAdministrationDirectory.pending(),"Guild grade review must target the exact disclosed member without submitting");
        });
        serverAction("guild grade review conserves native state",NativeGuildAdministrationClientProbe::reviewed);
        screenCapture("society_guild_grade_review");
        action("dismiss native guild officer assignment",()->clickWidget("Cancel"));
        serverAction("cancelled guild grade review conserves native state",NativeGuildAdministrationClientProbe::cancelled);
        openGuildAdministration(false);
        guildAdministrationTab("Personnel","PERSONNEL");
        action("reopen exact native guild officer assignment",()->{
            clickWidget("Officer");
            check(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen review
                    &&review.reviews(guildAdministrationDirectory,NativeGuildAdministrationClientProbe.guildId()+"/"+NativeGuildAdministrationClientProbe.memberId(),"Assign officer")
                    &&!guildAdministrationDirectory.pending(),"Confirmed grade must use the actual unchanged member review");
        });
        action("confirm native guild officer assignment",()->clickWidget("Confirm action"));
        societyApplied("native guild officer assignment");
        serverAction("guild officer packet changes only administrative grade",NativeGuildAdministrationClientProbe::applied);
        openGuildAdministration(true);
        guildAdministrationTab("Personnel","PERSONNEL");
        screenCapture("society_guild_grade_receipt");
        leaveGuildAdministration();
        serverAction("restore original player membership after guild administration",NativeGuildAdministrationClientProbe::restoreMembership);
    }
    private void guildAdministrationReconnectPlan() {
        serverAction("reopen persisted native guild owner account",NativeGuildAdministrationClientProbe::reopen);
        openGuildAdministration(true);
        guildAdministrationTab("Personnel","PERSONNEL");
        screenCapture("society_guild_rejoined");
        leaveGuildAdministration();
        serverAction("restore original membership after rejoined guild read",NativeGuildAdministrationClientProbe::restoreMembership);
    }

    private void societyReconnectPlan() {
        openSocietyPlan("reconnected");
        societyPage(SocietyView.Page.MARKET);
        action("scroll to saved auction after reconnect", () -> scrollSocietyRow(NativeSocietyServicesClientProbe.auctionId().toString()));
        waitTicks("render saved auction action row", 3);
        action("cancel saved unbid auction through client widget", () -> clickSocietyRowAction(NativeSocietyServicesClientProbe.auctionId().toString(), "Cancel auction"));
        societyApplied("saved auction cancellation");
        action("scroll to returned warehouse lot", () -> scrollSocietyRow(NativeSocietyServicesClientProbe.auctionId().toString()));
        waitTicks("render claim action row", 3);
        action("claim original saved item through client widget", () -> clickSocietyRowAction(NativeSocietyServicesClientProbe.auctionId().toString(), "Collect item"));
        societyApplied("saved item claim");
        serverAction("claim after reconnect returns only original item", NativeSocietyServicesClientProbe::auctionReturned);
        screenCapture("society_rejoined_claim");
        societyPage(SocietyView.Page.ACADEMY);
        societySection(com.huntersandgates.society.network.SocietyDirectory.Section.PLAYER_TRAINING);
        openPersonalAcademyRecord("rejoined earned history",3,0,0,false,false);
        action("read saved earned academy certificates",()->clickWidget("Certificates"));
        action("verify three earned academy certificates after rejoin",()->check(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy
                &&academy.showingCertificates()&&academy.certificateCount()==3&&!academy.enrolled()&&academy.required()==0,
                "Actual saved certificate history must retain all three earned qualifications"));
        screenCapture("society_player_certificates_rejoined");
        action("return from saved certificate history",()->clickWidget("Back"));
        guildAdministrationReconnectPlan();
        action("return to world after society rejoin check", () -> mc.setScreen(null));
    }

    private void openSocietyPlan(String label) {
        action("open pause settings for " + label + " society", () -> mc.setScreen(new PauseScreen(true)));
        action("open shared settings for " + label + " society", () -> {
            check(mc.screen instanceof PauseScreen, "Native pause menu closed or changed before opening Society: " + label
                    + "; screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName()));
            clickWidget(PowerSettingsClient.ENTRY_LABEL);
        });
        waitFor(label + " native class browser loaded", () -> mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        action("open society through shared native settings", () -> clickWidget("Hunter society"));
        waitFor(label + " society receives public server snapshot", () -> societyReady(SocietyView.Page.OVERVIEW)
                && societyScreen().snapshot().canEdit());
    }
    private void societyPage(SocietyView.Page page) {
        action("open society " + page.label() + " page", () -> clickWidget(societyScreen().page()==page?"Refresh":page.label()));
        waitFor("society " + page.label() + " snapshot arrives", () -> societyReady(page));
    }
    private void societySection(com.huntersandgates.society.network.SocietyDirectory.Section section) {
        action("select society section "+section.label(), () -> {
            if(societyScreen().section()==section){clickWidget("Refresh");return;}
            String compact="Section: "+societyScreen().section().label();
            if(widgets(mc.screen.children()).stream().anyMatch(w->w.active&&w.visible&&w.getMessage().getString().equals(compact)))clickWidget(compact);
            clickWidget(section.label());
        });
        waitFor("authoritative section "+section.label()+" arrives", () ->
            mc.screen instanceof SocietyScreen screen&&!screen.pending()&&screen.section()==section
                    &&screen.snapshot()!=null&&screen.snapshot().healthy()&&screen.snapshot().status().equals("loaded"));
    }
    private void societyApplied(String action) {
        waitFor("society " + action + " accepted", () -> {
            if (!(mc.screen instanceof SocietyScreen screen) || screen.pending() || screen.snapshot() == null) return false;
            var snapshot = screen.snapshot();
            if (Set.of("denied", "invalid", "conflict", "unavailable").contains(snapshot.status()))
                throw new IllegalStateException("Society " + action + " " + snapshot.status() + ": " + snapshot.message());
            return snapshot.status().equals("applied");
        });
    }

    /** Wait for the real return position and uninterrupted, cinematic-free world frames. */
    private void waitForArenaReturn() {
        int[] stable = {-1, -1};
        waitFor("client observes settled return to arena before reopening Society", () -> {
            var center = NativeTournamentClientProbe.pad();
            boolean arrived = mc.player != null && mc.level != null && center != null
                    && mc.player.isAlive() && mc.screen == null
                    && mc.player.position().distanceToSqr(Vec3.atBottomCenterOf(center)) <= .25
                    && mc.player.onGround() && nativeCinematicState().clear();
            if (!arrived) {
                stable[0] = stable[1] = -1;
                return false;
            }
            if (stable[0] < 0) {
                stable[0] = tick;
                stable[1] = worldFrames;
            }
            return tick - stable[0] >= 10 && worldFrames - stable[1] >= 4;
        });
    }

    /** Late native packets may start an announcement after a clear tick; observe a stable actual world view. */
    private boolean arenaCaptureReady() {
        boolean ready=mc.screen==null&&arenaGeometryReady()&&prepareArenaCamera();
        if(!ready){arenaClearTick=arenaClearWorldFrame=-1;return false;}
        if(arenaClearTick<0){arenaClearTick=tick;arenaClearWorldFrame=worldFrames;}
        return tick-arenaClearTick>=10&&worldFrames-arenaClearWorldFrame>=4;
    }

    /** A native cinematic restores camera type and player angles; reapply this test view only after it releases them. */
    private boolean prepareArenaCamera() {
        if(mc.player==null||NativeTournamentClientProbe.pad()==null||!nativeCinematicState().clear())return false;
        if(cameraBeforeArenaCapture==null){
            cameraBeforeArenaCapture=mc.options.getCameraType();hudBeforeArenaCapture=mc.options.hideGui;
        }
        var aim=Vec3.atBottomCenterOf(NativeTournamentClientProbe.pad()).subtract(mc.player.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-aim.x,aim.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(aim.y,Math.sqrt(aim.x*aim.x+aim.z*aim.z)));
        if(mc.options.getCameraType()!=CameraType.FIRST_PERSON||!mc.options.hideGui
                ||Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()-yaw))>.01f
                ||Math.abs(mc.player.getXRot()-pitch)>.01f){
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
            mc.player.setYRot(yaw);mc.player.yRotO=yaw;
            mc.player.setXRot(pitch);mc.player.xRotO=pitch;
            arenaClearTick=arenaClearWorldFrame=-1;return false;
        }
        return true;
    }

    private boolean arenaObservationSupportReady() {
        var platform = NativeTournamentClientProbe.observationPlatform();
        if (mc.level == null || platform == null) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (!mc.level.getBlockState(platform.offset(x, 0, z)).is(Blocks.SMOOTH_STONE)) return false;
        return true;
    }

    private boolean arenaGeometryReady() {
        if (mc.level == null || mc.player == null || NativeTournamentClientProbe.pad() == null
                || NativeTournamentClientProbe.observation() == null
                || mc.player.position().distanceToSqr(NativeTournamentClientProbe.observation()) > .01) return false;
        var center = NativeTournamentClientProbe.pad();
        return mc.level.getBlockState(center.offset(-8, -1, 0)).is(Blocks.QUARTZ_BLOCK)
                && mc.level.getBlockState(center.offset(0, -1, 11)).is(Blocks.RED_CONCRETE)
                && mc.level.getBlockState(center.offset(11, 0, 2)).is(Blocks.STONE_BRICK_STAIRS)
                && mc.level.getBlockState(center.offset(13, 3, 13)).is(Blocks.SEA_LANTERN);
    }

    private record NativeCinematicState(boolean active, int queued) {
        boolean clear() { return !active && queued == 0; }
    }

    /** Observe the pinned native cinematic owner; never cancel or empty its queue. */
    private NativeCinematicState nativeCinematicState() {
        check(ModList.get().isLoaded("slrdungeons"), "The full-pack arena capture needs its native cinematic owner");
        try {
            if (nativeCinematicCurrent == null) {
                Class<?> owner = Class.forName("fr.saruki.slrdungeons.client.cinematic.ClientCinematics");
                nativeCinematicCurrent = owner.getDeclaredField("current");
                nativeCinematicQueue = owner.getDeclaredField("QUEUE");
                nativeCinematicCurrent.setAccessible(true); nativeCinematicQueue.setAccessible(true);
            }
            Object queue = nativeCinematicQueue.get(null);
            check(queue instanceof java.util.Collection<?>, "The pinned native cinematic queue has changed shape");
            return new NativeCinematicState(nativeCinematicCurrent.get(null) != null,
                    ((java.util.Collection<?>) queue).size());
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot observe the pinned native announcement state for arena capture", failure);
        }
    }

    private void restoreArenaCamera() {
        if (cameraBeforeArenaCapture != null) {
            mc.options.setCameraType(cameraBeforeArenaCapture); mc.options.hideGui = hudBeforeArenaCapture;
            cameraBeforeArenaCapture = null;
        }
    }
    private boolean societyReady(SocietyView.Page page) {
        return mc.screen instanceof SocietyScreen screen && screen.page() == page && !screen.pending()
                && screen.snapshot() != null && screen.snapshot().healthy();
    }
    private SocietyScreen societyScreen() {
        check(mc.screen instanceof SocietyScreen, "The native Hunter society screen is not open");
        return (SocietyScreen) mc.screen;
    }
    private AbstractSelectionList<?> societyList() {
        return widgets(societyScreen().children()).stream().filter(AbstractSelectionList.class::isInstance)
                .map(widget -> (AbstractSelectionList<?>) widget).findFirst().orElseThrow();
    }
    private int societyRowIndex(String id) {
        var rows = societyScreen().snapshot().rows();
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).id().equals(id)) return i;
        throw new IllegalStateException("Society row is absent from the current page: " + id);
    }
    private void scrollSocietyRow(String id) {
        societyList().setScrollAmount(societyRowIndex(id) * societyScreen().rowItemHeight());
    }
    private void clickSocietyRowAction(String id, String label) {
        var origin=societyScreen();
        var list=societyList();
        GuiEventListener entry=(GuiEventListener)((List<?>)list.children()).get(societyRowIndex(id));
        var widget=widgets(List.of(entry)).stream().filter(w->w.active&&w.visible&&w.getMessage().getString().equals(label)).findFirst().orElseThrow();
        check(widget.getX()>=list.getX()&&widget.getRight()<=list.getRight()
                &&widget.getY()>=list.getY()&&widget.getBottom()<=list.getBottom(),
                "Society action is clipped by its list: "+label+" widget="+widget.getX()+","+widget.getY()
                        +".."+widget.getRight()+","+widget.getBottom()+" list="+list.getX()+","+list.getY()
                        +".."+list.getRight()+","+list.getBottom());
        clickWidget(widget,label);
        if(mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen review)
            check(review.reviews(origin,id,label)&&!origin.pending(),"Review opened the wrong action or submitted prematurely: "+label);
        else if(mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen command)
            check(command.openedFrom(id)&&command.snapshotDay()==origin.snapshot().cycle()&&!origin.pending(),
                    "Command center opened a different snapshot or submitted a request");
        else if(mc.screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen inspection)
            check(inspection.displays(id)&&inspection.snapshotDay()==origin.snapshot().cycle()&&!origin.pending(),
                    "Inspection changed the selected snapshot or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy)
            check(academy.displays(id)&&academy.snapshotDay()==origin.snapshot().cycle()&&!origin.pending(),
                    "Personal academy changed the exact selected snapshot");
        else if(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen service)
            check(service.displays(id)&&service.snapshotDay()==origin.snapshot().cycle()&&!origin.pending(),
                    "Service details changed the selected snapshot or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.SocietyOverviewScreen dashboard)
            check(dashboard.displays(id)&&dashboard.snapshotDay()==origin.snapshot().cycle()&&!origin.pending(),"Dashboard changed the selected snapshot or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen detail)
            check(detail.displays(id)&&!origin.pending(),"Read-only details changed the wrong record or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.TournamentBracketScreen bracket)
            check(bracket.displays(id)&&!origin.pending(),"Bracket opened wrong event or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.GuildManagementScreen guild)
            check(guild.displays(id)&&!origin.pending(),"Guild details opened wrong organization or submitted an action");
        else if(mc.screen instanceof com.huntersandgates.client.settings.AcademyScreen academy)
            check(academy.displays(id)&&!origin.pending(),"Academy opened wrong record or submitted a request");
        else if(mc.screen instanceof com.huntersandgates.client.settings.NewsArticleScreen article)
            check(article.displays(id)&&!origin.pending(),"Article opened wrong publication or submitted a request");
        else check(mc.screen==origin&&origin.pending(),"Visible Society action did not initiate a server request: "+label);
    }

    private void settingsPlan() {
        serverAction("creation class draft reaches the real server",p->{
            var snapshot=PowerPolicyServer.snapshot(p);
            check(snapshot.policy().equals(createdPolicy)&&snapshot.canEdit()&&!snapshot.legacyUniqueBlocked(),
                    "The exact class advancement creation draft did not initialize its new world");
            check(!NativeHunterAccess.isAwakened(p)&&!p.hasData(PowerProfiles.FAMILY),
                    "Browsing the creation classes assigned an awakening or independent family");
            settingsEvidence.put("creation_handoff",true);settingsEvidence.put("owner_authorized",true);
        });
        action("open native pause menu for class settings",()->mc.pauseGame(false));
        waitFor("native pause menu ready for class settings",()->mc.screen instanceof PauseScreen);
        action("open class settings through actual pause entry",()->clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("live native class browser ready",()->mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        for(var role:com.huntersandgates.classes.HunterRole.values()){
            action("browse class without acquiring it "+role,()->{clickWidget("View "+role.displayName());verifyClassBrowserBounds();});
            screenCapture("settings_class_"+role.name().toLowerCase(java.util.Locale.ROOT));
            serverAction("class card keeps the unawakened native owner "+role,p->check(!NativeHunterAccess.isAwakened(p)
                    &&!p.hasData(PowerProfiles.FAMILY),"Class preview changed native awakening or granted a power family"));
        }
        action("open real class advancement owner controls",()->clickWidget("Class advancements"));
        waitFor("class advancement owner snapshot loads",()->classAdvancementsScreen().readyForEditing());
        classSettingsConcurrencyPlan(settingsEvidence);
        serverAction("retain exact committed class world rules",p->{
            var snapshot=PowerPolicyServer.snapshot(p);savedPolicy=snapshot.policy();savedPolicyRevision=snapshot.revision();
            settingsEvidence.put("owner_packet_apply",true);settingsEvidence.put("applied_revision",savedPolicyRevision);
            settingsEvidence.put("character_system","native_hunter_classes_v1");
        });
        action("return from advancement rules to class browser",()->clickWidget("Done"));
        action("return from class browser to native pause",()->clickWidget("Done"));
        action("resume native gameplay after class settings",()->mc.screen.onClose());
        waitFor("world resumed after class settings",()->mc.screen==null);
    }

    private void countryPlan() {
        serverAction("creation country draft reaches the real server", p -> {
            var snapshot = CountryServer.snapshot(p);
            check(snapshot.healthy() && snapshot.canEdit() && snapshot.config().equals(createdCountries)
                    && snapshot.countries().size() == 7 && snapshot.countries().stream().allMatch(country -> country.cities().size() == 3),
                    "Country creation draft did not initialize its new world");
            originalNationality = snapshot.player().nationality();
            savedCountryGeometry = countryGeometry(snapshot);
            countryEvidence.put("creation_handoff", true);
            countryEvidence.put("owner_authorized", true);
            countryEvidence.put("country_count", createdCountries.countryCount());
            countryEvidence.put("country_size", createdCountries.countrySize());
            countryEvidence.put("regional_cities", createdCountries.regionalCities());
        });
        action("open pause menu for country records", () -> mc.setScreen(new PauseScreen(true)));
        action("open world settings for country records", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("native class browser ready for country entry", () -> mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        action("open country records through native settings entry", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor("country records receive authenticated snapshot", () -> mc.screen instanceof CountryScreen screen
                && !screen.pending() && screen.resultStatus().equals("loaded") && screen.snapshot().healthy());
        screenCapture("countries_overview");
        action("resize Countries to desktop layout", () -> {
            mc.options.guiScale().set(1); mc.resizeDisplay();
            check(countryScreen().hasDesktopDirectory() && countryScreen().hasNationalDashboard(),
                    "Country desktop directory or national dashboard missing");
            var search=editWidget("Search countries");
            search.setValue("no-country-matches-this-search");
            search.setValue("");
            check(countryScreen().pageIndex()==0, "Directory search changed country page");
        });
        screenCapture("countries_overview_wide");
        action("restore ordinary country scale", () -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
        action("page national overview through native control", () -> clickRightmostWidget(">"));
        action("verify paged overview retains authoritative countries", () -> {
            check(countryScreen().pageIndex() == 1 && countryScreen().snapshot().countries().size() == 7,
                    "Country overview pagination did not use its second page");
            countryEvidence.put("overview_paged", true);
        });
        action("select another country through native selector", () -> clickWidget(">"));
        action("open country planned city sites", () -> clickWidget("City sites"));
        serverAction("retain player registration before residence request", p -> {
            migrationPosition = p.position();
            check(CountryServer.snapshot(p).player().nationality() == originalNationality, "Nationality changed before migration");
        });
        action("request own residence through native city control", () -> {
            editedCountry = countryScreen().selectedCountryId();
            check(editedCountry != countryScreen().snapshot().player().residence(), "Migration must select another country");
            clickWidget("Request residence");
        });
        waitFor("own residence payload is acknowledged", () -> !countryScreen().pending()
                && countryScreen().resultStatus().equals("applied") && countryScreen().snapshot().player().residence() == editedCountry);
        serverAction("residence changes without teleport or nationality change", p -> {
            var snapshot = CountryServer.snapshot(p);
            check(snapshot.player().residence() == editedCountry && snapshot.player().city() == 0
                    && snapshot.player().nationality() == originalNationality && p.position().distanceToSqr(migrationPosition) < 1.0e-9,
                    "Administrative migration teleported the player or changed nationality");
            countryEvidence.put("own_migration_packet", true);
            countryEvidence.put("nationality_preserved", true);
            countryEvidence.put("no_migration_teleport", true);
            countryEvidence.put("nationality", originalNationality);
            countryEvidence.put("residence", editedCountry);
        });
        screenCapture("countries_cities");
        action("open national registered rankings", () -> clickWidget("Rankings"));
        screenCapture("countries_rankings");
        action("open international relations", () -> clickWidget("Relations"));
        action("change international relation through actual payload", () -> clickWidget("Neutral"));
        waitFor("international relation payload is acknowledged", () -> !countryScreen().pending()
                && countryScreen().resultStatus().equals("applied") && countryScreen().snapshot().relations().stream()
                .anyMatch(relation -> (relation.first() == editedCountry || relation.second() == editedCountry)
                        && relation.relation() == CountryModel.Relation.COOPERATIVE));
        screenCapture("countries_relations");
        action("open country owner names and laws", () -> clickWidget("Names & laws"));
        action("edit local country and capital names", () -> {
            editWidget("Country name").setValue("Smoke Republic");
            editWidget("Capital name").setValue("Smoke Capital");
            countryBaseRevision = countryScreen().snapshot().revision();
        });
        serverAction("unapplied country names never change world records", p -> {
            var snapshot = CountryServer.snapshot(p);
            check(!snapshot.countries().get(editedCountry).name().equals("Smoke Republic"), "Local country name changed server before Apply");
            int other = snapshot.countries().stream().filter(country -> country.id() != editedCountry).findFirst().orElseThrow().id();
            var result = CountryServer.diplomacy(p, snapshot.revision(), editedCountry, other, CountryModel.Relation.CLOSED);
            check(result.status().equals("applied") && result.snapshot().revision() > countryBaseRevision,
                    "Concurrent country policy revision was not prepared");
            countryConflictRevision = result.snapshot().revision();
        });
        action("submit stale country draft through actual payload", () -> clickWidget("Apply country changes"));
        waitFor("stale country response preserves local name draft", () -> {
            var screen = countryScreen();
            if (screen.pending() || !screen.resultStatus().equals("conflict")) return false;
            var name = widgets(screen.children()).stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                    .filter(field -> field.getMessage().getString().equals("Country name")).findFirst().orElseThrow();
            check(screen.snapshot().revision() == countryBaseRevision && name.getValue().equals("Smoke Republic"),
                    "Stale country response replaced the draft or its revision");
            countryEvidence.put("stale_rejected", true);
            countryEvidence.put("draft_preserved", true);
            countryEvidence.put("base_revision", countryBaseRevision);
            countryEvidence.put("conflict_revision", countryConflictRevision);
            return true;
        });
        screenCapture("countries_conflict");
        action("reload country records after revision conflict", () -> clickWidget("Reload current"));
        waitFor("country reload adopts current revision", () -> !countryScreen().pending()
                && countryScreen().resultStatus().equals("loaded") && countryScreen().snapshot().revision() == countryConflictRevision);
        action("edit country names on current revision", () -> {
            editWidget("Country name").setValue("Smoke Republic");
            editWidget("Capital name").setValue("Smoke Capital");
        });
        action("scroll country laws into the native viewport", () -> mc.screen.children().stream()
                .filter(AbstractSelectionList.class::isInstance).map(AbstractSelectionList.class::cast)
                .findFirst().orElseThrow().setScrollAmount(60));
        action("edit country border law", () -> clickWidget("Borders: Open"));
        action("edit country migration law", () -> clickWidget("Migration: On"));
        action("edit country international aid law", () -> clickWidget("Aid: On"));
        action("apply country names and laws through actual payload", () -> clickWidget("Apply country changes"));
        waitFor("country owner policy payload is acknowledged", () -> !countryScreen().pending()
                && countryScreen().resultStatus().equals("applied"));
        serverAction("country owner payload commits names laws and fixed geometry", p -> {
            var snapshot = CountryServer.snapshot(p);
            var country = snapshot.countries().stream().filter(value -> value.id() == editedCountry).findFirst().orElseThrow();
            check(country.name().equals("Smoke Republic") && country.cities().getFirst().name().equals("Smoke Capital")
                    && country.border() == CountryModel.BorderPolicy.ALLIES && !country.migrationAllowed()
                    && !country.internationalAid() && countryGeometry(snapshot).equals(savedCountryGeometry),
                    "Country owner edit changed the wrong records or regenerated geometry");
            countryEvidence.put("owner_packet_apply", true);
            countryEvidence.put("diplomacy_packet_apply", true);
            countryEvidence.put("geometry_preserved", true);
            countryEvidence.put("applied_revision", snapshot.revision());
            countryEvidence.put("pages", List.of("OVERVIEW", "CITIES", "RANKINGS", "RELATIONS", "POLICY"));
        });
        screenCapture("countries_policy");
        action("return from countries to world power settings", () -> clickWidget("Done"));
        action("return from country settings to native pause menu", () -> clickWidget("Done"));
        action("resume world after country administration", () -> clickWidget(Component.translatable("menu.returnToGame").getString()));
        waitFor("world resumed after country editor", () -> mc.screen == null);
    }

    private void registeredCountryPlan() {
        action("open pause menu for registered national ranking", () -> mc.setScreen(new PauseScreen(true)));
        action("open settings for registered national ranking", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("native class browser ready for registered country ranking", () -> mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        action("open countries for registered national ranking", () -> clickWidget(CountryClient.ENTRY_LABEL));
        waitFor("country ranking snapshot arrives", () -> mc.screen instanceof CountryScreen screen && !screen.pending()
                && screen.snapshot() != null && screen.snapshot().healthy());
        for (int attempt = 0; attempt < 7; attempt++) {
            action("select registered native country " + (attempt + 1), () -> {
                if (countryScreen().selectedCountryId() != NativePresentationClientProbe.countryId()) clickWidget(">");
            });
        }
        action("open populated national registered ranks", () -> {
            check(countryScreen().selectedCountryId() == NativePresentationClientProbe.countryId(), "Native registration country was not selected");
            clickWidget("Rankings");
        });
        action("page to registered X country row", () -> { if (registeredCountryRow() >= 6) clickRightmostWidget(">"); });
        action("scroll registered X country row into view", () -> {
            int row = registeredCountryRow();
            check(row >= 0, "The country screen lost the registered X fixture row");
            int offset = row % 6 + (countryScreen().pageIndex() == 0 ? 1 : 0);
            mc.screen.children().stream().filter(AbstractSelectionList.class::isInstance).map(AbstractSelectionList.class::cast)
                    .findFirst().orElseThrow().setScrollAmount(offset * 60);
        });
        screenCapture("countries_registered_rankings");
        action("return from national ranking to power settings", () -> clickWidget("Done"));
        action("return from national ranking settings to pause", () -> clickWidget("Done"));
        action("resume world after registered national ranking", () -> clickWidget(Component.translatable("menu.returnToGame").getString()));
        waitFor("world resumes after registered national ranking", () -> mc.screen == null);
    }

    private int registeredCountryRow() {
        var country = countryScreen().snapshot().countries().stream()
                .filter(value -> value.id() == countryScreen().selectedCountryId()).findFirst().orElseThrow();
        for (int i = 0; i < country.rankings().size(); i++) {
            var row = country.rankings().get(i);
            if (row.name().equals("Public X") && row.rank().equals("X")) return i;
        }
        return -1;
    }

    private static List<Object> countryGeometry(CountryServer.Snapshot snapshot) {
        return snapshot.countries().stream().map(country -> (Object) List.of(country.id(), country.minX(), country.minZ(),
                country.maxX(), country.maxZ(), country.cities().stream().map(city -> List.of(city.id(), city.x(), city.z(), city.radius(), city.capital())).toList())).toList();
    }

    private CountryScreen countryScreen() {
        check(mc.screen instanceof CountryScreen, "The native country screen is not open");
        return (CountryScreen) mc.screen;
    }

    private net.minecraft.world.entity.Entity clientEntity(UUID id) {
        if (mc.level == null || id == null) return null;
        for (var entity : mc.level.entitiesForRendering()) if (entity.getUUID().equals(id)) return entity;
        return null;
    }

    private PowerSettingsScreen settingsScreen() {
        check(mc.screen instanceof PowerSettingsScreen, "The native settings screen is not open");
        return (PowerSettingsScreen) mc.screen;
    }

    private static List<AbstractWidget> widgets(List<? extends GuiEventListener> children) {
        var result = new ArrayList<AbstractWidget>();
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget widget) result.add(widget);
            if (child instanceof ContainerEventHandler container) result.addAll(widgets(container.children()));
        }
        return result;
    }

    private void phoneBeforeSave() {
        serverAction("prepare blank smartphone on real connected owner",PhoneClientProbe::prepare);
        serverAwait("native phone cooldown permits initial use",PhoneClientProbe::ready);
        serverAction("registered smartphone main-hand use sends native payload",p->PhoneClientProbe.use(p,InteractionHand.MAIN_HAND));
        waitFor("phone opens from actual server payload",()->mc.screen instanceof PhoneScreen);
        action("phone reads native wallet and public map",()->PhoneClientProbe.observe((PhoneScreen)mc.screen));
        action("phone uses scoped civic font and native tab controls",()->check(mc.screen instanceof PhoneScreen phone
                &&phone.civicLayoutReady()&&phone.selectedTabHighlighted()
                &&com.huntersandgates.client.settings.CivicTypography.loaded("inter"),
                "Phone did not load its scoped civic typography or selected tab"));
        action("open actual phone Inbox tab",()->clickWidget("Inbox"));screenCapture("phone_inbox");
        action("open actual phone People tab",()->clickWidget("People"));screenCapture("phone_contacts");
        if(HunterLifeContactsClientProbe.requested()) hunterLifeContactsPlan("first",InteractionHand.MAIN_HAND);
        action("open actual phone Ranks tab",()->clickWidget("Ranks"));screenCapture("phone_rankings");
        action("open actual phone Alerts tab",()->clickWidget("Alerts"));screenCapture("phone_alerts");
        action("open actual phone Homes tab",()->clickWidget("Homes"));screenCapture("phone_estate");
        action("open actual phone Identity tab",()->clickWidget("ID"));screenCapture("phone_identity");
        action("open actual phone Safety tab",()->clickWidget("Safety"));screenCapture("phone_safety");
        action("open actual phone Travel tab",()->clickWidget("Travel"));screenCapture("phone_travel");
        action("open actual phone News tab",()->clickWidget("News"));
        screenCapture("phone_news");
        if (ModList.get().isLoaded("hunter_society")) phoneHistoryPlan("first");
        action("open actual phone Bank tab",()->clickWidget("Bank"));
        screenCapture("phone_owned_bank");
        action("open actual phone Market tab",()->clickWidget("Market"));
        screenCapture("phone_owned_market");
        action("resize actual phone to desktop civic layout",()->{
            var screen=mc.screen;mc.options.guiScale().set(1);mc.resizeDisplay();
            check(mc.screen==screen&&screen instanceof PhoneScreen phone&&phone.civicDesktopLayout()
                    &&phone.activeTab().equals("MARKET")&&phone.selectedTabHighlighted(),"Desktop phone lost selected app");
        });
        screenCapture("phone_market_wide");
        action("restore ordinary phone layout",()->{mc.options.guiScale().set(2);mc.resizeDisplay();});
        action("open actual phone Map tab",()->clickWidget("Map"));
        screenCapture("phone_map");
        action("open actual saved regional site map",()->clickWidget("Open map"));
        action("verify regional site map uses the actual saved sites",()->check(
                mc.screen instanceof com.huntersandgates.client.PhoneMapScreen map&&map.civicLayoutReady()
                &&map.siteCount()>0&&map.selectedSite()==0&&!map.isPauseScreen(),"Actual regional map did not open"));
        screenCapture("phone_regional_map");
        action("return from site map to the same phone app",()->clickWidget("Back"));
        action("phone map return preserves selected tab",()->check(mc.screen instanceof PhoneScreen phone
                &&phone.activeTab().equals("MAP")&&phone.selectedTabHighlighted(),"Regional map lost its parent tab"));
        action("resize actual phone to automatic GUI scale",()->{
            mc.options.guiScale().set(0);mc.resizeDisplay();
            check(mc.screen instanceof PhoneScreen phone&&phone.activeTab().equals("MAP")&&phone.civicLayoutReady()
                    &&phone.selectedTabHighlighted()&&!phone.civicDesktopLayout(),"Phone scale change lost the selected tab or layout");
        });
        screenCapture("phone_map_auto");
        action("restore ordinary phone scale and close",()->{
            mc.options.guiScale().set(2);mc.resizeDisplay();clickWidget("Close");
        });
        serverAwait("native phone cooldown expires without bypass",PhoneClientProbe::ready);
        serverAction("real item use rejects foreign and malformed phone owners",PhoneClientProbe::invalidOwners);
        action("denied phone use never opens a screen",()->check(mc.screen==null,"A denied device opened a screen"));
    }

    private void phoneHistoryPlan(String stage) {
        var parent = new PhoneScreen[1];
        action("open World History from actual phone " + stage, () -> {
            check(mc.screen instanceof PhoneScreen phone && phone.activeTab().equals("NEWS"),
                    "History must open from the original phone News tab");
            parent[0] = (PhoneScreen)mc.screen;
            clickWidget("World History");
        });
        waitFor("phone receives authoritative archive " + stage,
                () -> mc.screen instanceof HistoryArchiveScreen archive &&
                        !archive.pending() && archive.parentScreen() == parent[0] &&
                        archive.snapshot().status() == HistoryArchiveView.Status.READY &&
                        archive.snapshot().filter() == HistoryArchiveView.Filter.ALL &&
                        archive.snapshot().page() == 0 && archive.snapshot().rows().size() == 8 &&
                        archive.snapshot().total() >= NativeHistoryClientProbe.publicFloor());
        screenCapture("history_archive_phone_" + stage);
        action("close archive to original phone " + stage, () -> {
            clickWidget("Close");
            check(mc.screen == parent[0] && parent[0].activeTab().equals("NEWS"),
                    "Closing history must restore the same authenticated phone and News tab");
        });
    }

    private void phoneAfterReconnect() {
        serverAction("original bound phone survives actual reconnect",PhoneClientProbe::rejoined);
        serverAwait("native phone cooldown permits off-hand use",PhoneClientProbe::ready);
        serverAction("registered smartphone off-hand use sends native payload",p->PhoneClientProbe.use(p,InteractionHand.OFF_HAND));
        waitFor("rejoined phone opens from actual server payload",()->mc.screen instanceof PhoneScreen);
        action("rejoined phone reads the authoritative records",()->PhoneClientProbe.observe((PhoneScreen)mc.screen));
        if(HunterLifeContactsClientProbe.requested()) {
            action("open rejoined phone People tab",()->clickWidget("People"));
            hunterLifeContactsPlan("rejoined",InteractionHand.OFF_HAND);
        }
        action("open rejoined phone News tab",()->clickWidget("News"));
        screenCapture("phone_rejoined");
        if (ModList.get().isLoaded("hunter_society")) phoneHistoryPlan("rejoined");
        action("close rejoined phone",()->clickWidget("Close"));
        serverAction("restore original hand items after phone proof",PhoneClientProbe::cleanup);
    }

    private void hunterLifeContactsPlan(String stage,InteractionHand hand) {
        serverAction("snapshot real HunterLife phone owner "+stage,p->hunterLifeContacts.snapshot(stage,hand,p));
        action("open native HunterLife contacts from actual HG action "+stage,()->{
            hunterLifeContacts.beforeClick();clickWidget("Hunter contacts");hunterLifeContacts.clicked();
        });
        waitFor("actual HunterLife response reaches native lock "+stage,hunterLifeContacts::lockReady);
        action("observe original native HunterLife response and lock "+stage,hunterLifeContacts::observeLock);
        screenCapture("hunterlife_phone_lock_"+stage);
        action("unlock actual HunterLife phone through its native widget "+stage,()->{
            clickWidget(hunterLifeContacts.unlockLabel());hunterLifeContacts.unlocked();
        });
        waitFor("native HunterLife home permits contacts input "+stage,hunterLifeContacts::homeInputReady);
        action("select actual HunterLife contacts navigation "+stage,hunterLifeContacts::clickContacts);
        screenCapture("hunterlife_phone_contacts_"+stage);
        serverAction("native contacts leave owner book hands and progression unchanged "+stage,hunterLifeContacts::verifyServer);
        action("close actual native HunterLife contacts "+stage,hunterLifeContacts::closeNative);
        serverAwait("original HG handset cooldown permits return "+stage,PhoneClientProbe::ready);
        serverAction("normal registered handset use returns from HunterLife "+stage,p->PhoneClientProbe.use(p,hand));
        waitFor("HG handset reopens through its real native payload "+stage,()->mc.screen instanceof PhoneScreen);
        action("verify native contacts round trip "+stage,hunterLifeContacts::reopened);
        action("returned HG handset reads original native records "+stage,()->PhoneClientProbe.observe((PhoneScreen)mc.screen));
    }

    private void operationsClick(String name,String message,
            java.util.function.Predicate<com.huntersandgates.client.settings.IncidentOperationsScreen> ready){
        operationsClick(name,Set.of(message),ready,(screen,selectedBefore)->{});
    }

    private void operationsClick(String name,Set<String> messages,
            java.util.function.Predicate<com.huntersandgates.client.settings.IncidentOperationsScreen> ready,
            java.util.function.BiConsumer<com.huntersandgates.client.settings.IncidentOperationsScreen,Integer> afterClick){
        waitFor(name,()->{
            operationsClickDiagnostic=operationsClickState(name,messages,false);
            if(!(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations)
                    ||!operations.displays(NativeSocietyMonsterClientProbe.rowId())||operations.pending()||!ready.test(operations))return false;
            var widget=widgets(operations.children()).stream().filter(candidate->candidate.active&&candidate.visible
                    &&messages.contains(candidate.getMessage().getString())).findFirst().orElse(null);
            if(widget==null)return false;
            int selectedBefore=operations.pickerSelectedIndex();
            // A periodic read can rebuild controls between separate GUI steps.
            // Observe and click in this same client callback; once clicked, this
            // step completes without retrying any submitted native mutation.
            clickWidget(widget,widget.getMessage().getString());
            operationsClickDiagnostic=operationsClickState(name,messages,true);
            afterClick.accept(operations,selectedBefore);
            return true;
        });
    }

    private Map<String,Object> operationsClickState(String name,Set<String> messages,boolean clicked){
        Map<String,Object> state=new LinkedHashMap<>();
        state.put("step",name);state.put("expected_widgets",messages.stream().sorted().toList());
        state.put("clicked",clicked);state.put("render_frame",renderedFrames);
        state.put("screen",mc.screen==null?"none":mc.screen.getClass().getName());
        if(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations){
            state.put("same_incident",operations.displays(NativeSocietyMonsterClientProbe.rowId()));
            state.put("pending",operations.pending());state.put("received",operations.received());
            state.put("dispatch_status",operations.dispatchStatus());state.put("dispatch_available",operations.dispatchAvailable());
            state.put("recall_available",operations.recallAvailable());state.put("confirming_dispatch",operations.confirmingDispatch());
            state.put("confirming_recall",operations.confirmingRecall());state.put("hunter_picker",operations.showingHunterPicker());
            state.put("selected_index",operations.pickerSelectedIndex());state.put("sampled_tick",operations.sampledTick());
            state.put("widgets",widgets(operations.children()).stream().limit(24).map(widget->{
                String label=widget.getMessage().getString();
                return Map.<String,Object>of("label",label.substring(0,Math.min(100,label.length())),
                        "active",widget.active,"visible",widget.visible);
            }).toList());
        }
        return Map.copyOf(state);
    }

    /** Native wheel input reveals an existing settings control; its later click still routes through the screen. */
    private boolean revealSettingsWidget(String message) {
        var screen = settingsScreen();
        var list = settingsRuleList();
        var widget = widgets(list.children()).stream()
                .filter(candidate -> candidate.active && candidate.visible && candidate.getMessage().getString().equals(message))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing native settings control: " + message));
        if (widget.getX() >= list.getX() && widget.getRight() <= list.getRight()
                && widget.getY() >= list.getY() && widget.getBottom() <= list.getBottom()) return true;
        double before = list.getScrollAmount();
        // Unrendered offscreen rows initially have zero coordinates. Start by scrolling down;
        // each poll follows an actual frame, so row placement and native clipping remain authoritative.
        screen.mouseScrolled(list.getX() + list.getWidth() / 2.0, list.getY() + list.getHeight() / 2.0, 0, -1);
        check(list.getScrollAmount() != before, "Native list could not reveal settings control: " + message);
        return false;
    }

    private AbstractSelectionList<?> settingsRuleList() {
        return settingsScreen().children().stream().filter(AbstractSelectionList.class::isInstance)
                .map(child -> (AbstractSelectionList<?>) child).findFirst().orElseThrow();
    }

    private void clickWidget(String message) {
        var widget = widgets(mc.screen.children()).stream()
                .filter(candidate -> candidate.active && candidate.visible && candidate.getMessage().getString().equals(message))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing active native widget: " + message));
        clickWidget(widget, message);
    }

    private void clickRightmostWidget(String message) {
        var widget = widgets(mc.screen.children()).stream()
                .filter(candidate -> candidate.active && candidate.visible && candidate.getMessage().getString().equals(message))
                .max(java.util.Comparator.comparingInt(AbstractWidget::getX)).orElseThrow();
        clickWidget(widget, message);
    }

    private void clickWidget(AbstractWidget widget, String message) {
        var screen = mc.screen;
        double x = widget.getX() + widget.getWidth() / 2.0;
        double y = widget.getY() + widget.getHeight() / 2.0;
        check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= screen.width
                && widget.getBottom() <= screen.height, "Native widget has no visible layout: " + message);
        // Route through the same screen/container hierarchy as a mouse click.
        // TabNavigationBar selects its tab when parent focus changes; a direct
        // TabButton.mouseClicked call accepts the click without selecting it.
        check(screen.mouseClicked(x, y, 0), "Native screen rejected its widget click: " + message);
        screen.mouseReleased(x, y, 0);
        if (widget instanceof TabButton tab) check(tab.isSelected(), "Native tab did not become selected: " + message);
    }

    private EditBox editWidget(String message) {
        return widgets(mc.screen.children()).stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .filter(field -> field.active && field.getMessage().getString().equals(message)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing active native edit box: " + message));
    }

    private void clickNativeFrame(double x,double y){
        var screen=mc.screen;
        var press=new ScreenEvent.MouseButtonPressed.Pre(screen,x,y,0);
        NeoForge.EVENT_BUS.post(press);
        check(press.isCanceled(),"Native tablet framed pointer event was not handled");
        if(mc.screen==screen&&NativeTabletShell.framed(screen)){
            var release=new ScreenEvent.MouseButtonReleased.Pre(screen,x,y,0);
            NeoForge.EVENT_BUS.post(release);
            check(release.isCanceled(),"Native tablet framed release event was not handled");
        }
    }

    private void screenCapture(String name) {
        action("capture " + name + " native settings screen", () -> beginCapture(name, -2));
        waitFor(name + " native screen captured", () -> screenshots.containsKey(name));
    }

    /** Additional, explicitly opt-in round trip before the city fixtures are built. */
    private void planShaderToggle(){
        // A stable gallery already proven to submit the expected core/glow
        // geometry. The exact same view/quality is retained across all three frames.
        final net.minecraft.client.multiplayer.ClientLevel[] originalLevel={null};
        final UUID[] originalPlayer={null};
        final java.util.concurrent.atomic.AtomicReference<List<String>> originalPacks=
                new java.util.concurrent.atomic.AtomicReference<>();
        final int[] startFrame={0};
        action("snapshot shader toggle fixture state",()->{
            check(mc.level!=null&&mc.player!=null&&mc.screen==null,"No active test world");
            check(galleryQuality==VisualQuality.CINEMATIC&&ClientVisualSettings.quality()==galleryQuality,
                    "Unexpected toggle fixture quality");
            check(ClientEyeCues.current(mc.player)==null,"Stale eye cue before toggle");
            originalLevel[0]=mc.level;
            originalPlayer[0]=mc.player.getUUID();
            originalPacks.set(List.copyOf(mc.getResourcePackRepository().getSelectedIds()));
            startFrame[0]=worldFrames;
            animationGalleryProgress=-1;
        });
        Runnable unchanged=()->{
            check(mc.level==originalLevel[0]&&mc.player!=null&&mc.player.getUUID().equals(originalPlayer[0]),
                    "Shader toggle replaced the active world or player");
            check(List.copyOf(mc.getResourcePackRepository().getSelectedIds()).equals(originalPacks.get()),
                    "Shader toggle changed selected resource packs or order");
            check(ClientVisualSettings.quality()==VisualQuality.CINEMATIC&&galleryQuality==VisualQuality.CINEMATIC,
                    "Shader toggle changed local effect quality");
            check(ClientEyeCues.current(mc.player)==null,"Shader toggle resurrected an expired eye cue");
            check(worldFrames>startFrame[0],"No actual world frames rendered");
        };
        screenshot("fx_gallery_shader_before_toggle",-1);
        action("disable shaders through native Iris API",()->shaderEnvironment.applyToggle(false));
        screenshot("fx_gallery_shader_disabled",-1);
        action("verify disabled shader retains world pack order quality and expired effects",unchanged);
        action("restore shaders through native Iris API",()->shaderEnvironment.applyToggle(true));
        screenshot("fx_gallery_shader_restored",-1);
        action("verify restored shader retains world pack order quality and expired effects",unchanged);
    }

    /** Vanilla tick-rate command, restricted to this disposable integrated server. */
    private static void fixtureTickRate(ServerPlayer p,int rate){
        check(rate==5||rate==20,"Invalid disposable fixture tick rate");
        try{
            int result=p.server.getCommands().getDispatcher().execute("tick rate "+rate,
                    p.createCommandSourceStack().withPermission(4).withSuppressedOutput());
            check(result>0,"Native tick-rate command failed");
        }catch(Exception error){throw new IllegalStateException("Cannot set disposable fixture tick rate",error);}
    }

    private static void validateProjectileGalleryDistance(PowerCatalog.Ability skill) {
        for(var step:skill.steps()){
            if(step.type()!=PowerCatalog.Operator.PROJECTILE)continue;
            boolean bone=skill.family().equals("sans")||step.text("visual","").equals("sans_bone");
            double speed=step.number("speed",bone?1.1:1.25);
            int lifetime=step.integer("lifetime",70);
            int count=step.integer("count",1);
            double spread=step.number("spread",0);
            // PowerConstructEntity advances PROJECTILE by speed each server tick
            // and removes it after lifetime. Its range field controls beams only;
            // still honor a future declared projectile range conservatively.
            double range=step.number("range",speed*lifetime);
            check(Double.isFinite(speed)&&speed>0&&lifetime>0
                            &&speed*lifetime>=GALLERY_PROJECTILE_DISTANCE
                            &&Double.isFinite(range)&&range>=GALLERY_PROJECTILE_DISTANCE
                            &&count>0&&(count%2==1||spread==0),
                    "Projectile gallery cannot safely use its 16-block real target for "+skill.id()
                            +": speed="+speed+", lifetime="+lifetime+", range="+range
                            +", count="+count+", spread="+spread);
        }
    }

    private void prepareClassTechniqueGroup(PowerFamily family) {
        // Server publishes only observed native learned state, never a skill grant
        // or a client-side guess. The ordinary family coverage remains mandatory.
        var expectedNativeSkills = new java.util.concurrent.atomic.AtomicReference<Map<String,Boolean>>(Map.of());
        var expectedServer = new java.util.concurrent.atomic.AtomicReference<Map<String,Object>>(Map.of());
        var lastDifference = new java.util.concurrent.atomic.AtomicReference<List<String>>();
        int[] diagnosticChanges = {0};
        serverAction("prepare " + family.id() + " fixture", p -> {
            clearConstructs(p);
            clearTargets(p);
            resetPosition(p);
            closeMonarchQualification();PowerCombat.clear(p);
            vars(p).Player=false;vars(p).Level=1;vars(p).prevLevel=1;
            var ordinary=PowerAbilities.forFamily(family).stream().map(a->com.huntersandgates.classes.HunterRole.forSkill(a.id()))
                    .flatMap(java.util.Optional::stream).findFirst();
            if(ordinary.isPresent()){
                check(HunterClassRegistry.assign(p,HunterClassRegistry.byId(ResourceLocation.parse(ordinary.get().nativeId())).orElseThrow()),
                        "Actual native class owns the disposable technique group");
            }else{
                var job=com.huntersandgates.monarch.MonarchRoster.definitions().stream().filter(d->d.supportedFamilies().contains(family.id())).findFirst().orElseThrow(
                        ()->new AssertionError("Retired technique groups cannot prepare a positive gameplay fixture: "+family.id()));
                galleryMonarchQualification=com.huntersandgates.test.monarch.MonarchQualificationFixture.prepareJob(p,job.id());
                grantFixtureMastery(p,family.id());
            }
            PowerProfiles.ensureAwakening(p);
            check(!p.hasData(PowerProfiles.FAMILY),"Native class/job preparation cannot acquire another family");
            int slot=1;
            for(var ability:PowerAbilities.forFamily(family))if(PowerEvolution.canUse(p,PowerCatalog.get().abilities().get(ability.id()))&&slot<=16)
                check(NativeHunterAccess.equip(p,ability.name(),slot++),"Cannot equip the selected fixture family's native slots");
            if(family==PowerFamily.SANS){
                check(NativeHunterAccess.equip(p,ability("bone_barrage"),1)&&NativeHunterAccess.equip(p,ability("shortcut"),2)
                        &&NativeHunterAccess.equip(p,ability("gaster_blaster"),16),"Actual earned Soul Warden uses the original real native input slots");
            }
            vars(p).PskillPage = 1;
            vars(p).combatmode = true;
            refill(p);manaBefore=HunterMana.current(p);
            for (var ability : PowerAbilities.forFamily(family)) AbilityCooldowns.clear(p, "huntersgates", ability.id());
            var learned = new LinkedHashMap<String,Boolean>();
            var protectedMissing = new ArrayList<String>();
            var requiredMissing = new ArrayList<String>();
            var inventory = new ArrayList<Map<String,Object>>();
            var roots=PowerAbilities.forFamily(family).stream()
                    .filter(a->!PowerCatalog.get().abilities().get(a.id()).tier().equals("authority")).toList();
            for (var definition : roots) {
                var ability = PowerCatalog.get().abilities().get(definition.id());
                boolean present = NativeHunterAccess.hasLearned(p, definition.name());
                boolean eligible = PowerEvolution.canUse(p, ability);
                // Only authenticated identity-gated signatures denied by the native
                // owner may be absent; every ordinary and eligible root is required.
                boolean protectedMonarch = !eligible;
                if (!present) {
                    if (protectedMonarch) protectedMissing.add(definition.id());
                    else requiredMissing.add(definition.id());
                }
                learned.put(definition.name(), present);
                if(inventory.size()<128)inventory.add(Map.of("id",definition.id(),
                        "name",definition.name().substring(0,Math.min(256,definition.name().length())),
                        "required_learned",!protectedMonarch,"learned",present,"eligible",eligible));
            }
            var server=Map.<String,Object>of("inventory",List.copyOf(inventory),"inventory_truncated",roots.size()>128,
                    "missing_required",requiredMissing.stream().limit(128).toList(),"missing_required_count",requiredMissing.size(),
                    "system_player",NativeHunterAccess.isSystemPlayer(p),"native_level",NativeHunterAccess.level(p),
                    "monarch_identity",com.huntersandgates.monarch.MonarchNativeAccess.identity(p).orElse("none"),
                    "combat_mode",vars(p).combatmode,"skill_page",vars(p).PskillPage);
            expectedServer.set(server);
            familySkillSyncDiagnostics.put(family.id(),Map.of("server",server));
            check(!p.hasData(PowerProfiles.FAMILY)&&(!NativeHunterAccess.isSystemPlayer(p)
                    ||com.huntersandgates.classes.HunterAdvancements.definition(p).isPresent()),
                    "Any rare gameplay System authority comes only from the actual scoped native job fixture");
            LOG.info("HG_FAMILY_SKILL_SYNC_SERVER family={} observed={} denied_monarch_unlearned={} required_unlearned={}",
                    family.id(), learned.size(), protectedMissing, requiredMissing);
            check(!learned.isEmpty() && requiredMissing.isEmpty(),
                    "Required ordinary or eligible Monarch native skills are not learned on the actual server: " + requiredMissing);
            expectedNativeSkills.set(Map.copyOf(learned));
        });
        waitFor(family.id() + " native skills synchronized", () -> {
            var expected = expectedNativeSkills.get();
            if (mc.player == null || clientVars() == null || expected.isEmpty()) return false;
            var differences = new ArrayList<String>();
            if (!clientVars().combatmode) differences.add("combatmode");
            if (clientVars().PskillPage != 1) differences.add("PskillPage=" + clientVars().PskillPage);
            for (var entry : expected.entrySet()) {
                if (NativeHunterAccess.hasLearned(mc.player, entry.getKey()) != entry.getValue())
                    differences.add(entry.getKey() + " expected_learned=" + entry.getValue());
            }
            differences.sort(String::compareTo);
            var inventory=expected.entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(128)
                    .map(entry->Map.<String,Object>of("name",entry.getKey().substring(0,Math.min(256,entry.getKey().length())),
                            "expected_learned",entry.getValue(),"learned",NativeHunterAccess.hasLearned(mc.player,entry.getKey()))).toList();
            var client=Map.<String,Object>of("capability_present",true,"combat_mode",clientVars().combatmode,
                    "skill_page",clientVars().PskillPage,"inventory",inventory,"inventory_truncated",expected.size()>128,
                    "mismatches",differences.stream().limit(128).map(v->v.substring(0,Math.min(256,v.length()))).toList(),
                    "mismatch_count",differences.size());
            familySkillSyncDiagnostics.put(family.id(),Map.of("server",expectedServer.get(),"client",client));
            if (diagnosticChanges[0] < 8 && !differences.equals(lastDifference.get())) {
                diagnosticChanges[0]++;
                lastDifference.set(List.copyOf(differences));
                LOG.info("HG_FAMILY_SKILL_SYNC_CLIENT family={} remaining={}", family.id(), differences);
            }
            return differences.isEmpty();
        });
    }

    private void planSansFacingDirections(){
        float[][] cases={{0,0},{90,0},{180,0},{-90,0},{45,-35},{-135,35}};
        for(int i=0;i<cases.length;i++){
            final int index=i;final float yaw=cases[i][0],pitch=cases[i][1];final boolean rear=i==2;
            String name="gaster_aim_"+i;
            serverAction("independent native directional fixture setup "+name,p->{
                PowerCombat.clear(p);clearConstructs(p);clearTargets(p);directionalSkull=null;
                p.connection.teleport(.5,81,.5,yaw,pitch);p.yBodyRot=0;p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
                // Independent paid casts, not resource/cooldown mutation during a cast.
                refill(p);AbilityCooldowns.clear(p,"huntersgates","gaster_blaster");directionalMana=HunterMana.current(p);
                if(rear){
                    spawnTarget(p,-8);var hostile=target(p);hostile.setPos(.5,p.getEyeY()-hostile.getEyeHeight(),-8);
                    check(NativeHunterAccess.isValidTarget(p,hostile)&&PowerTargets.aimed(p,24)==hostile,"Rear scenario must use an actual native-valid hostile behind retained body heading");
                }else check(PowerTargets.aimed(p,24)==null,"Directional scenario has no native hostile target");
            });
            waitFor("directional view and grounded position synchronize "+name,()->mc.player!=null
                    &&Math.abs(mc.player.getY()-81)<.05&&Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot()-yaw))<.1&&Math.abs(mc.player.getXRot()-pitch)<.1);
            waitFor("preceding directional skull retires "+name,()->{
                for(var entity:mc.level.entitiesForRendering())if(entity instanceof PowerConstructEntity c&&c.kind()==PowerConstructEntity.BLASTER)return false;return true;
            });
            action("arm actual directional framebuffer "+name,()->{
                mc.gui.clear();mc.gui.getChat().clearMessages(false);mc.gui.setOverlayMessage(Component.empty(),false);
                directionalScenario=index;directionalYaw=yaw;directionalPitch=pitch;directionalTarget=rear;
                beginCapture(name,PowerConstructEntity.BLASTER);captureSource="gaster_blaster";captureMinimumAge=rear?24:4;
            });
            pressSlot(8,"directional native hotbar input "+name);
            serverAwait("paid native directional cast "+name,p->{
                if(!cooldown(p,"gaster_blaster"))return false;
                var skulls=p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,p.getBoundingBox().inflate(48),c->c.kind()==PowerConstructEntity.BLASTER&&c.ownedBy(p)&&c.sourceAbility().equals("gaster_blaster"));
                check(skulls.size()==1&&HunterMana.current(p)<directionalMana,"One genuine native directional cast spends mana and starts cooldown");
                directionalSkull=skulls.getFirst().getUUID();return true;
            });
            waitFor("actual source-pose directional frame saved "+name,()->screenshots.containsKey(name));
            action("directional frame has exact source UUID and observed pose "+name,()->{
                var frame=(Map<?,?>)screenshots.get(name);var aim=(Map<?,?>)frame.get("sans_aim");var draw=(Map<?,?>)aim.get("draw");
                check(directionalSkull.toString().equals(draw.get("entity_uuid"))&&draw.get("muzzle_dot") instanceof Number dot&&dot.doubleValue()>.9999,
                        "Actual renderer muzzle must follow synchronized source ray in the captured frame");
                check(rear?((Number)frame.get("construct_age")).intValue()>=24&&((Number)aim.get("beam_length")).doubleValue()>0
                        :((Number)frame.get("construct_age")).intValue()<24,"Rear case captures firing and the five unopposed cases capture charge");
            });
        }
        serverAction("restore ordinary native view after directional cases",p->{PowerCombat.clear(p);clearConstructs(p);clearTargets(p);resetPosition(p);});
        waitFor("normal native view synchronizes after directional cases",()->mc.player!=null&&Math.abs(mc.player.getYRot())<.1&&Math.abs(mc.player.getXRot())<.1);
    }

    private static boolean directionalCapture(String name){return name!=null&&name.startsWith("gaster_aim_");}

    private void castWithCapture(String id, int visibleSlot, int kind) {
        castWithCapture(id, visibleSlot, kind, id);
    }

    private void grantFixtureMastery(ServerPlayer player,String family){
        var portfolio=com.huntersandgates.progression.PowerProgression.get(player).orElseThrow();
        var progress=portfolio.families().get(family);
        var next=portfolio.progress(family,progress.preserveLegacy(com.huntersandgates.policy.PowerMastery.TRANSCENDENT,progress.legacyAbilities()));
        if(!next.equals(portfolio))check(com.huntersandgates.progression.PowerProgression.updatePlayer(player,portfolio.revision(),next),"Cannot seed earned test mastery independently of native rank/level");
    }

    private void castWithCapture(String id, int visibleSlot, int kind, String captureId) {
        action("clear completed fixture announcements before " + id, () -> {
            // Keep the real HUD and anything emitted by the upcoming cast.
            // Prior fixture titles/chat are already retained in the client log.
            mc.gui.clear();
            mc.gui.getChat().clearMessages(false);
            mc.gui.setOverlayMessage(Component.empty(), false);
        });
        if (kind >= 0) action("arm " + captureId + " framebuffer capture", () -> beginCapture(captureId, kind));
        pressSlot(visibleSlot, id + " hotbar input");
        serverAwait(id + " reaches native server cast", p -> cooldown(p, id));
        if (kind < 0) action("arm " + captureId + " framebuffer capture", () -> beginCapture(captureId, kind));
        waitFor(captureId + " rendered screenshot", () -> screenshots.containsKey(captureId));
    }

    private void integrationDiagnosticsPlan() {
        action("request diagnostics through actual native command", () -> IntegrationDiagnosticClientProbe.begin(mc));
        waitFor("diagnostics receive authenticated owner observations", () -> IntegrationDiagnosticClientProbe.ready(mc));
        action("check native diagnostics are read only and non pausing", () -> IntegrationDiagnosticClientProbe.opened(mc));
        action("show diagnostics at desktop GUI scale", () -> IntegrationDiagnosticClientProbe.scale(mc, 1));
        screenCapture("integration_diagnostics_wide");
        action("show diagnostics at ordinary GUI scale", () -> IntegrationDiagnosticClientProbe.scale(mc, 2));
        screenCapture("integration_diagnostics_compact");
        action("page actual native diagnostic rows", () -> IntegrationDiagnosticClientProbe.page(mc, true));
        screenCapture("integration_diagnostics_page2");
        action("return to first native diagnostic page", () -> IntegrationDiagnosticClientProbe.page(mc, false));
        action("select native transport diagnostics", () -> IntegrationDiagnosticClientProbe.section(mc, "TRANSPORT"));
        screenCapture("integration_diagnostics_transport");
        action("select native saved state observations", () -> IntegrationDiagnosticClientProbe.section(mc, "SAVES"));
        screenCapture("integration_diagnostics_saves");
        action("select actual native key conflicts", () -> IntegrationDiagnosticClientProbe.section(mc, "CONTROLS"));
        screenCapture("integration_diagnostics_controls");
        action("filter actual diagnostic issues", () -> {
            IntegrationDiagnosticClientProbe.section(mc, "ALL"); IntegrationDiagnosticClientProbe.issues(mc, true);
        });
        screenCapture("integration_diagnostics_issues");
        action("refresh diagnostics through production correlated payload", () -> {
            IntegrationDiagnosticClientProbe.issues(mc, false); IntegrationDiagnosticClientProbe.refresh(mc);
        });
        waitFor("current diagnostic reply replaces retained snapshot", () -> IntegrationDiagnosticClientProbe.refreshed(mc));
        action("verify real refresh and rejected stale handler identity", () -> IntegrationDiagnosticClientProbe.recordRefresh(mc));
        screenCapture("integration_diagnostics_refreshed");
        action("open native key editor from diagnostics without edits", () -> IntegrationDiagnosticClientProbe.nativeEditor(mc));
        action("restore diagnostic viewport and original bindings", () -> IntegrationDiagnosticClientProbe.finish(mc));
    }

    private void controlReviewPlan(){
        action("open settings for native control review",()->ControlReviewProbe.begin(mc));
        waitFor("native class browser ready for control review",()->mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen);
        action("enter control review through native settings button",()->ControlReviewProbe.enter(mc));
        action("keep native control editors usable with duplicate mod bindings",()->ControlReviewProbe.duplicateInventory(mc));
        action("show control review at desktop GUI scale",()->ControlReviewProbe.scale(mc,1));
        waitTicks("render desktop control suggestions",3);
        action("capture desktop control suggestions",()->ControlReviewProbe.capture(mc,output,"wide"));
        action("show control review at ordinary GUI scale",()->ControlReviewProbe.scale(mc,2));
        waitTicks("render compact control suggestions",3);
        action("capture compact control suggestions",()->ControlReviewProbe.capture(mc,output,"compact"));
        action("page native control suggestions",()->ControlReviewProbe.nextPage(mc));
        waitTicks("render second control suggestion page",3);
        action("capture second control suggestion page",()->ControlReviewProbe.capture(mc,output,"compact_page2"));
        action("return to first control suggestion page",()->ControlReviewProbe.previousPage(mc));
        action("reject stale control proposal without replacing personal edit",()->ControlReviewProbe.rejectStale(mc));
        action("apply reviewed native controls and verify saved options",()->ControlReviewProbe.apply(mc));
        action("undo reviewed controls while retaining later personal edit",()->ControlReviewProbe.undoWithPersonalEdit(mc));
        action("open native Key Binds and Appearance from control review",()->ControlReviewProbe.nativeLinks(mc));
        action("open appearance panel through the actual controls link",()->AppearancePanelProbe.open(mc));
        waitTicks("render appearance panel text after native background",3);
        action("capture original appearance panel framebuffer",()->AppearancePanelProbe.capture(mc,output));
        action("return from appearance panel to actual controls",()->AppearancePanelProbe.close(mc));
        action("restore all original disposable controls and GUI scale",()->ControlReviewProbe.finish(mc));
    }

    private void renderBudgetPlan(){
        serverAction("remove armor for detailed native skin fixture",Phase2RenderBudgetProbe::equipUnarmored);
        waitFor("unarmored native client synchronized for render budget",()->Phase2RenderBudgetProbe.unarmored(mc));
        action("import bounded detailed synthetic skin into actual renderer",()->Phase2RenderBudgetProbe.installDetailed(mc,output));
        waitFor("native body retained without repeating over-budget wall preparation",Phase2RenderBudgetProbe::cachedFallback);
        action("hide outer layers with body contour disabled",()->Phase2RenderBudgetProbe.hideFlatLayers(mc));
        waitFor("ordinary native exploration respects independent layer visibility",Phase2RenderBudgetProbe::layersHidden);
        action("restore selected project after detailed skin fixture",()->Phase2RenderBudgetProbe.restoreProject(mc,output));
        waitFor("ordinary connected skin edges recover after fallback",Phase2RenderBudgetProbe::recovered);
        serverAction("restore saved armor after render-budget proof",Phase2RenderBudgetProbe::restoreEquipment);
    }

    private void parkourPlan(){
        action("configure disposable unused native crawl key",()->NativeParkourProbe.setup(mc));
        serverAction("build flat native fast-run track",NativeParkourProbe::prepareRun);
        waitFor("native fast-run track synchronized",()->NativeParkourProbe.atRunStart(mc));
        action("hold forward, sprint and actual ParCool fast-run mapping",()->{
            Phase2AppearanceProbe.view(mc,CameraType.THIRD_PERSON_BACK);NativeParkourProbe.run(mc);
        });
        waitFor("native fast-run state, Epic ParCool animation and actual framebuffer",()->NativeParkourProbe.runReady(mc));
        action("retain fast-run evidence without stopping",()->NativeParkourProbe.finishRun(mc));
        action("press the rebound crawl key during native fast run",()->NativeParkourProbe.slide(mc));
        waitFor("native slide state on both sides and bridge-animation framebuffer",NativeParkourProbe::slideReady);
        action("release all slide inputs",()->NativeParkourProbe.finishSlide(mc));
        waitFor("native slide recovery",()->NativeParkourProbe.recovered(mc));
        serverAction("build one-block-high, one-block-wide tunnel",NativeParkourProbe::prepareTunnel);
        waitFor("physical low tunnel synchronized",()->NativeParkourProbe.atTunnelStart(mc));
        action("enter ordinary exploration mode",()->Phase2AppearanceProbe.explorationMode(mc));
        waitTicks("allow normal movement mode transition",10);
        action("use remapped crawl key to enter low tunnel",()->NativeParkourProbe.tunnel(mc));
        waitFor("actual native crawl enters collision-limited tunnel",()->NativeParkourProbe.inTunnel(mc));
        action("release crawl input under one-block roof",()->NativeParkourProbe.releaseUnderRoof(mc));
        waitFor("native crawl continues under roof, then recovers outside on both sides",()->NativeParkourProbe.tunnelReady(mc));
        action("release movement and retain crawl evidence",()->NativeParkourProbe.finishTunnel(mc));
        waitFor("ordinary walking recovery after tunnel",()->NativeParkourProbe.recovered(mc));
        serverAction("build ordinary ascending stair course",NativeParkourProbe::prepareStairs);
        waitFor("native stairs start synchronized",()->NativeParkourProbe.atStairsStart(mc));
        action("walk up stairs using native movement only",()->NativeParkourProbe.stairs(mc));
        waitFor("stair ascent on client and server with shaped mesh",()->NativeParkourProbe.stairsReady(mc));
        action("retain stair evidence and release native walk",()->NativeParkourProbe.finishStairs(mc));
        serverAction("build one-block solid vault obstacle",NativeParkourProbe::prepareVault);
        waitFor("solid vault obstacle synchronized",()->NativeParkourProbe.atVaultStart(mc));
        action("enter native battle mode and approach obstacle at fast run",()->Phase2AppearanceProbe.nativeMode(mc));
        waitTicks("native battle movement settles",10);
        action("approach actual obstacle with native fast-run inputs",()->NativeParkourProbe.vault(mc));
        waitFor("native vault action and bridge animation cross the physical obstacle",()->NativeParkourProbe.vaultReady(mc));
        action("release native vault inputs",()->NativeParkourProbe.finishVault(mc));
        waitFor("native landing and combat recovery after vault",()->NativeParkourProbe.recovered(mc));
        action("restore original crawl key in disposable client",()->NativeParkourProbe.cleanup(mc));
        serverAction("remove temporary course geometry and restore native equipment position",p->{
            NativeParkourProbe.restoreCourse(p);resetPosition(p);
        });
        action("restore native combat mode after traversal",()->Phase2AppearanceProbe.nativeMode(mc));
        waitFor("normal native combat readiness after parkour",()->Phase2AppearanceProbe.recovered(mc));
    }

    private void cameraPlan(){
        serverAction("prepare disposable actual camera obstruction course",NativeCameraProbe::prepare);
        waitFor("camera course start synchronized",()->NativeCameraProbe.ready(mc));
        action("show unobstructed native third person",()->Phase2AppearanceProbe.camera(mc,false));
        waitTicks("settle unobstructed camera",30);
        action("request actual unobstructed camera framebuffer",()->NativeCameraProbe.request("camera_open"));
        waitFor("native open camera frame",()->NativeCameraProbe.captured("camera_open"));
        serverAction("build solid wall behind player camera",p->NativeCameraProbe.wall(p,true));
        waitFor("camera wall block synchronized",()->NativeCameraProbe.wallSynced(mc,true));
        waitTicks("allow native camera to respond to physical wall",30);
        action("request obstructed native third-person camera frame",()->NativeCameraProbe.request("camera_wall"));
        waitFor("native camera moved inward without entering wall",()->NativeCameraProbe.captured("camera_wall"));
        serverAction("remove temporary wall",p->NativeCameraProbe.wall(p,false));
        waitFor("camera wall removed",()->NativeCameraProbe.wallSynced(mc,false));
        action("switch to first-person and turn using native player input method",()->{
            Phase2AppearanceProbe.camera(mc,true);NativeCameraProbe.turnAndWalk(mc);NativeCameraProbe.request("camera_first");
        });
        serverAwait("native turn synchronized to actual server",NativeCameraProbe::serverTurn);
        waitFor("first-person walking with actual weighted arms and camera position",()->NativeCameraProbe.captured("camera_first"));
        action("release camera course movement",()->NativeCameraProbe.cleanup(mc));
        serverAction("restore native test origin",RenderedClientSmoke::resetPosition);
    }

    private void liveDefensePlan(){
        action("temporarily rebind native guard and dodge to unused keys",()->LiveDefenseProbe.setupKeys(mc));
        serverAction("prepare logged-in native Guard and Roll slots",LiveDefenseProbe::prepare);
        waitFor("native Guard, Roll, sword and empty offhand synchronized",()->LiveDefenseProbe.ready(mc,false));
        action("hold native guard through remapped KeyMapping",()->{
            Phase2AppearanceProbe.view(mc,CameraType.THIRD_PERSON_FRONT);LiveDefenseProbe.begin(mc,"GUARD");
        });
        waitFor("actual logged-in frontal hit blocked with paid stamina and native frame",LiveDefenseProbe::done);
        action("release native guard key",()->LiveDefenseProbe.end(mc));
        waitFor("native client released guard and recovered",()->LiveDefenseProbe.released(mc));
        serverAwait("native server released guard and recovered",LiveDefenseProbe::releasedServer);
        serverAction("equip actual native Parrying skill",LiveDefenseProbe::parry);
        waitFor("native parry slot synchronized",()->LiveDefenseProbe.ready(mc,true));
        waitTicks("native parry re-arm interval",40);
        action("hold native parry key in first person",()->{
            Phase2AppearanceProbe.view(mc,CameraType.FIRST_PERSON);LiveDefenseProbe.begin(mc,"PARRY");
        });
        waitFor("actual logged-in timed parry, paid stamina and native first-person arms",LiveDefenseProbe::done);
        action("release native parry",()->LiveDefenseProbe.end(mc));
        waitFor("native client released parry and recovered",()->LiveDefenseProbe.released(mc));
        serverAwait("native server released parry and recovered",LiveDefenseProbe::releasedServer);
        serverAction("restore native normal guard for rear damage",LiveDefenseProbe::normalGuard);
        waitFor("normal guard slot restored",()->LiveDefenseProbe.ready(mc,false));
        action("hold guard and test actual rear damage",()->{
            Phase2AppearanceProbe.view(mc,CameraType.THIRD_PERSON_FRONT);LiveDefenseProbe.begin(mc,"REAR");
        });
        waitFor("actual rear hit reached logged-in server and client health",LiveDefenseProbe::done);
        action("release after rear damage",()->LiveDefenseProbe.end(mc));
        waitFor("client recovered from rear damage",()->LiveDefenseProbe.released(mc));
        serverAwait("server recovered from rear damage",LiveDefenseProbe::releasedServer);
        serverAction("prepare native Roll resource fixture",p->{resetPosition(p);LiveDefenseProbe.prepareRoll(p);});
        waitFor("native player grounded with Roll equipped",()->LiveDefenseProbe.ready(mc,false));
        action("press actual remapped native dodge KeyMapping",()->LiveDefenseProbe.begin(mc,"DODGE"));
        waitFor("native Roll animation, stamina cost and rendered mesh",LiveDefenseProbe::done);
        action("release native dodge mapping",()->LiveDefenseProbe.end(mc));
        waitFor("client ordinary combat recovered after Roll",()->LiveDefenseProbe.released(mc));
        serverAwait("server ordinary combat recovered after Roll",LiveDefenseProbe::releasedServer);
        action("restore original native key mappings",LiveDefenseProbe::cleanupKeys);
        serverAction("restore disposable native skills and equipment",p->{LiveDefenseProbe.restore(p);resetPosition(p);});
    }

    private void handLifecyclePlan(){
        action("rebind actual vanilla offhand swap to an unused disposable key",()->NativeHandLifecycleProbe.setupKey(mc));
        serverAction("prepare native one-handed sword fixture",p->{resetPosition(p);NativeHandLifecycleProbe.prepare(p);});
        waitFor("native mainhand sword synchronized",()->NativeHandLifecycleProbe.clientOwner(mc,false));
        serverAwait("actual server owns the mainhand weapon",p->NativeHandLifecycleProbe.serverOwner(p,false));
        action("click actual native offhand swap mapping",()->NativeHandLifecycleProbe.swap(mc));
        serverAwait("server switches sword to the offhand exactly once",p->NativeHandLifecycleProbe.serverOwner(p,true));
        waitFor("client native offhand sword ownership synchronized",()->NativeHandLifecycleProbe.clientOwner(mc,true));
        action("request actual native mirrored offhand attack",()->{
            Phase2AppearanceProbe.view(mc,CameraType.FIRST_PERSON);NativeHandLifecycleProbe.begin(mc,"OFFHAND");
        });
        waitFor("native offhand attack and shaped first-person frame",NativeHandLifecycleProbe::done);
        action("finish offhand attack evidence",NativeHandLifecycleProbe::end);
        waitFor("native client recovers after offhand attack",()->Phase2AppearanceProbe.recovered(mc));
        serverAwait("native server recovers after offhand attack",NativeHandLifecycleProbe::recoveredServer);
        action("swap native sword back to mainhand",()->NativeHandLifecycleProbe.swap(mc));
        serverAwait("server restores mainhand without duplication",p->NativeHandLifecycleProbe.serverOwner(p,false));
        waitFor("native mainhand ownership restored on actual client",()->NativeHandLifecycleProbe.clientOwner(mc,false));
        action("request a native attack and arm real incoming stun damage",()->{
            Phase2AppearanceProbe.view(mc,CameraType.THIRD_PERSON_FRONT);NativeHandLifecycleProbe.begin(mc,"INTERRUPT");
        });
        waitFor("actual damage interrupts attack and renders native hurt animation",NativeHandLifecycleProbe::done);
        action("retain interrupted attack evidence",NativeHandLifecycleProbe::end);
        waitFor("native client recovers from interrupted attack",()->Phase2AppearanceProbe.recovered(mc));
        serverAwait("native server recovers from interrupted attack",NativeHandLifecycleProbe::recoveredServer);
        action("request ordinary attack after native interruption",()->NativeHandLifecycleProbe.begin(mc,"RECOVERY"));
        waitFor("ordinary native attack and shaped mesh return after interruption",NativeHandLifecycleProbe::done);
        action("retain recovered attack evidence",NativeHandLifecycleProbe::end);
        waitFor("native client fully recovered from fixture",()->Phase2AppearanceProbe.recovered(mc));
        serverAwait("native server fully recovered from fixture",NativeHandLifecycleProbe::recoveredServer);
        action("restore original offhand swap control",()->NativeHandLifecycleProbe.cleanup(mc));
        serverAction("restore disposable gear health and position",p->{NativeHandLifecycleProbe.restore(p);resetPosition(p);});
    }

    private void sanctuaryPlan(){
        serverAwait("prepare disposable native sanctuary eligibility",SanctuaryClientProbe::prepare);
        action("request sanctuary entry through actual client command",SanctuaryClientProbe::enterClient);
        serverAwait("native sanctuary owner checkpoint and residence verified",SanctuaryClientProbe::entered);
        waitFor("native sanctuary residence reaches rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_residence",-1);
        serverAction("prepare one original worn native vault custody fixture",SanctuaryClientProbe::prepareVault);
        action("open actual sanctuary vault through client command",()->SanctuaryClientProbe.openVaultClient(false));
        waitFor("native vault menu and original inventory stack reach client",()->SanctuaryClientProbe.vaultMenuReady(false));
        action("deposit original through actual client native inventory click",()->SanctuaryClientProbe.transferVaultClient(false));
        serverAwait("native vault debits inventory and persists the exact original",SanctuaryClientProbe::depositedVault);
        waitFor("deposited native vault slot reaches rendered client",SanctuaryClientProbe::frameReady);
        screenCapture("sanctuary_vault_deposit");
        action("close deposited native vault through client",SanctuaryClientProbe::closeVaultClient);
        serverAwait("native deposited vault menu closes",SanctuaryClientProbe::vaultClosed);
        serverAction("open actual private sanctuary trophy gallery",SanctuaryClientProbe::gallery);
        waitFor("native sanctuary trophy displays reach rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_gallery",-1);
        serverAction("native sanctuary laboratory preserves held materials",SanctuaryClientProbe::laboratory);
        serverAwait("start actual sanctuary target practice",p->SanctuaryClientProbe.beginCombat(p,false));
        waitFor("native sanctuary target reaches rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_target",-1);
        action("attack sanctuary target through actual client melee packet",SanctuaryClientProbe::attackClient);
        serverAwait("native sanctuary observes real client melee hit",SanctuaryClientProbe::observedClientAttack);
        serverAwait("start actual sanctuary native AI sparring",p->SanctuaryClientProbe.beginCombat(p,true));
        waitFor("native sanctuary sparring opponent reaches rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_sparring",-1);
        serverAwait("native sanctuary AI moves and lands nonlethal melee",SanctuaryClientProbe::observedNativeSpar);
        serverAction("native sanctuary returns owner and cleans temporary bodies",SanctuaryClientProbe::returnHome);
        waitFor("native sanctuary return reaches connected client",SanctuaryClientProbe::returnedClient);
        action("restore native client combat mode after sanctuary",SanctuaryClientProbe::restoreClient);
    }
    private void sanctuaryRejoinPlan(){
        serverAwait("private sanctuary ownership survives actual save rejoin",SanctuaryClientProbe::prepareRejoin);
        action("request saved sanctuary through actual client command",SanctuaryClientProbe::enterClient);
        serverAwait("native sanctuary reentry retains exact owner plot",SanctuaryClientProbe::entered);
        waitFor("saved sanctuary residence reaches rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_rejoined",-1);
        serverAwait("start live passive sanctuary lease before inside disconnect",p->SanctuaryClientProbe.beginCombat(p,false));
        serverAction("retain exact inside sanctuary checkpoint before actual disconnect",SanctuaryClientProbe::beforeInsideDisconnect);
        serverAction("stage actual native job and archives before inside-sanctuary world reopen",this::detachClassQualificationForRejoin);
        action("save and disconnect while inside the owned sanctuary",()->{reloading=true;disconnectTestWorld();});
        waitFor("inside sanctuary world fully disconnected",()->mc.player==null&&mc.level==null&&mc.getSingleplayerServer()==null);
        action("actual sanctuary logout retires its exact live practice body",SanctuaryClientProbe::disconnected);
        action("reopen actual world saved inside sanctuary",()->mc.createWorldOpenFlows().openWorld(savedWorldFolder,
            ()->fail(new IllegalStateException("Saved inside-sanctuary world did not reopen"))));
        waitFor("saved inside sanctuary client reconnects",()->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null&&mc.screen==null);
        serverAwait("actual inside sanctuary rejoin restores owner checkpoint without simulation",SanctuaryClientProbe::insideRejoined);
        waitFor("inside sanctuary saved geometry reaches rendered client",SanctuaryClientProbe::frameReady);
        screenshot("sanctuary_inside_rejoined",-1);
        action("open retained native vault after both actual world reopens",()->SanctuaryClientProbe.openVaultClient(true));
        waitFor("retained original native vault slot reaches client",()->SanctuaryClientProbe.vaultMenuReady(true));
        serverAction("new native menu retains the exact stored original",SanctuaryClientProbe::rejoinedVault);
        waitFor("retained original vault reaches rendered client",SanctuaryClientProbe::frameReady);
        screenCapture("sanctuary_vault_rejoined");
        action("withdraw original through actual client native inventory click",()->SanctuaryClientProbe.transferVaultClient(true));
        serverAwait("native vault withdrawal returns one unchanged original",SanctuaryClientProbe::withdrawnVault);
        action("close withdrawn native vault through client",SanctuaryClientProbe::closeVaultClient);
        serverAwait("native withdrawn vault menu closes",SanctuaryClientProbe::vaultClosed);
        serverAction("retire only the verified disposable vault original",SanctuaryClientProbe::removeVaultFixture);
        serverAction("saved sanctuary returns without a resumed simulation",SanctuaryClientProbe::returnHome);
        waitFor("saved sanctuary return reaches connected client",SanctuaryClientProbe::returnedClient);
        action("restore native client combat mode after sanctuary rejoin",SanctuaryClientProbe::restoreClient);
    }

    private boolean nativeCombatDrawn(int page){
        var vars=clientVars();
        return mc.player!=null&&mc.screen==null&&vars!=null&&vars.combatmode
                &&NativeCombatPresentation.lastPage()==page&&NativeCombatPresentation.skillFrames()==1
                &&NativeCombatPresentation.vitalBars()==2&&NativeCombatPresentation.customHudFontUsed()
                &&(page==1?"huntersgates:reinforcement_1".equals(NativeCombatPresentation.drawnBadges().get("1"))
                        :"huntersgates:super_strength_2".equals(NativeCombatPresentation.drawnBadges().get("16")))
                &&Float.isFinite(NativeCombatPresentation.mana())&&Float.isFinite(NativeCombatPresentation.maxMana())
                &&NativeCombatPresentation.maxMana()>0&&NativeCombatPresentation.mana()>=0
                &&NativeCombatPresentation.mana()==(float)Math.max(0d,vars.MP)
                &&NativeCombatPresentation.maxMana()==(float)Math.max(1d,vars.Mana)
                &&NativeCombatPresentation.health()==mc.player.getHealth()
                &&NativeCombatPresentation.maxHealth()==Math.max(1f,mc.player.getMaxHealth());
    }
    private boolean nativeSkillMenuPage(int page){
        return mc.screen instanceof EquippedAbilitiesScreen&&widgets(mc.screen.children()).stream().anyMatch(w->
                w.active&&w.visible&&w.getMessage().getString().equals(page==1?"Page 2":"Page 1"));
    }
    private void pressSlot(int slot, String name) { pressMapping(name, () -> mc.options.keyHotbarSlots[slot - 1]); }
    private void pressMapping(String name, java.util.function.Supplier<KeyMapping> mapping) {
        action(name + " down", () -> mapping.get().setDown(true));
        action(name + " up", () -> mapping.get().setDown(false));
    }
    private Button appearanceButton(String label) {
        check(mc.screen instanceof PowerAppearanceScreen, "Appearance editor is not open");
        return mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing appearance button " + label));
    }

    private void pressAppearanceButton(String label) {
        Button button = appearanceButton(label);
        check(button.active && mc.screen.mouseClicked(button.getX()+button.getWidth()/2.0,
                        button.getY()+button.getHeight()/2.0, 0),
                "Could not click appearance button " + label);
        // Match the mouse release normally following a real press.
        if (mc.screen instanceof PowerAppearanceScreen screen) {
            screen.mouseReleased(button.getX()+button.getWidth()/2.0, button.getY()+button.getHeight()/2.0, 0);
        }
    }

    private void screenshot(String name, int kind) {
        action("request " + name + " screenshot", () -> beginCapture(name, kind));
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }
    private void beginCapture(String name, int kind) {
        if(hudBeforeFocusedGallery!=null&&kind!=-2)mc.getToasts().clear();
        if (kind == NATIVE_LOOT_CAPTURE) {
            cameraBeforeLootCapture = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        } else if(name.startsWith("fx_")||name.startsWith("gate_gallery_")
                ||name.startsWith("equipment_gallery_")||name.equals("equipment_uv_sweep")){
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
        } else if(!focusedGallery.isEmpty()&&name.startsWith("npc_family_monarch_"))mc.options.setCameraType(CameraType.FIRST_PERSON);
        else if(!name.equals("tournament_arena"))mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        captureSource=null;
        familyCaptureScreen=null;familyScreenDetails=null;familyScreenReady=null;familyCaptureAbility=null;
        captureName = name;
        if(name.equals("tournament_arena"))arenaClearTick=arenaClearWorldFrame=-1;
        captureKind = kind;
        captureMinimumAge = isNpcBeamCapture(name) ? 0
                : kind == PowerConstructEntity.SWORD ? 6 : kind >= 0 ? 4 : 0;
        captureAfterFrames = kind == -2 ? renderedFrames + 2
                : worldFrames + (kind < 0 && kind != NATIVE_TANK_EFFECT_CAPTURE ? 4 : 0);
        captureViewApplied = false;
        frameSourceConstructAge=frameSourceVisualAge=frameVisibleSourceConstructAge=-1;
        check(captureDiagnostics.containsKey(name)||captureDiagnostics.size()<MAX_CAPTURE_DIAGNOSTICS,
                "Bounded capture diagnostic limit exceeded: "+name);
        captureDiagnostics.put(name,new CaptureDiagnostics(kind));
    }

    private void captureView(ViewportEvent.ComputeCameraAngles event) {
        if(!finished&&mc.level!=null&&mc.player!=null&&armedFamilyFrames.values().stream().anyMatch(ArmedFamilyFrame::casterView)){
            event.setYaw(mc.player.getYRot()-40.6f);event.setPitch(13);event.setRoll(0);return;
        }
        if(!finished&&FormationPerformanceProbe.active()&&mc.level!=null&&mc.player!=null){
            event.setYaw(mc.player.getYRot()-40.6f);event.setPitch(13);event.setRoll(0);return;
        }
        if (finished || captureName == null
                || captureKind < 0 && captureSource == null && captureKind != NATIVE_TANK_EFFECT_CAPTURE && captureKind != NATIVE_LOOT_CAPTURE
                || mc.level == null || mc.player == null) return;
        if (captureKind == NATIVE_LOOT_CAPTURE) {
            var item = clientEntity(NativeSquadClientProbe.observedLootId());
            if (!(item instanceof net.minecraft.world.entity.item.ItemEntity)
                    || clientEntity(NativeSquadClientProbe.targetEntityId()) != null) return;
            Vec3 direction = item.position().add(0, .2, 0).subtract(mc.player.getEyePosition());
            event.setYaw((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
            event.setPitch((float) -Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z))));
            event.setRoll(0);
            captureViewApplied = true;
            return;
        }
        if(!focusedGallery.isEmpty()&&captureSource!=null&&com.huntersandgates.monarch.MonarchTechniques.npcOnly(captureSource)){
            var actor=clientEntity(NativeSocietyMonarchClientProbe.actorId());if(actor==null)return;
            Vec3 direction=actor.position().add(0,actor.getBbHeight()*.55,0).subtract(mc.player.getEyePosition());
            event.setYaw((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)));
            event.setPitch((float)-Math.toDegrees(Math.atan2(direction.y,Math.hypot(direction.x,direction.z))));
            event.setRoll(0);captureViewApplied=true;return;
        }
        if (NativeIntelligenceClientProbe.SCREENSHOT.equals(captureName)) {
            event.setYaw(mc.player.getYRot()-14f);
            event.setPitch(net.minecraft.util.Mth.clamp(mc.player.getXRot()+8,-70,70));
            event.setRoll(0); captureViewApplied=true;
            return;
        }
        // NeoForge fires this event BEFORE Camera.setup applies its third-person
        // offset. Changing only the render angles naturally orbits that camera;
        // the real camera/input entity and player aim remain unchanged. Never
        // call Camera.setup here: it would recursively fire this same event.
        boolean projectileGallery=captureSource!=null&&(captureKind==PowerConstructEntity.SPELL||captureKind==PowerConstructEntity.BONE);
        event.setYaw(mc.player.getYRot()-(projectileGallery?12f:40.6f));
        event.setPitch(net.minecraft.util.Mth.clamp(mc.player.getXRot()+(projectileGallery?6:13),-70,70));
        event.setRoll(0);
        captureViewApplied = true;
    }

    private void detachClassQualificationForRejoin(ServerPlayer player){
        var scope=galleryMonarchQualification;
        check(scope!=null&&!scope.detached(),"Actual full-world class gameplay must retain its owned native job fixture before save");
        scope.detachForRejoin(player);
    }

    private void disconnectTestWorld() {
        restoreFocusedGalleryPresentation();
        // Match vanilla PauseScreen: close the actual transport first.
        // Minecraft.disconnect alone waits for a server that was never notified.
        if (mc.level != null) mc.level.disconnect();
        mc.disconnect(new TitleScreen());
    }

    private void configureNativeEmergencyQuestFixture(GameRules rules) {
        check(mc.level == null && mc.getSingleplayerServer() == null,
                "Native emergency fixture rule must be configured before the disposable world starts");
        boolean loaded = ModList.get().isLoaded("slrdungeons");
        var values = new LinkedHashMap<String,Object>();
        values.put("mod_loaded", loaded);
        values.put("rule", EMERGENCY_QUEST_RULE);
        values.put("scope", "fresh disposable client-test world only; native defaults and production quests are unchanged");
        if (loaded) {
            // Dungeon Expansion's timed EVENT spawns do not use doMobSpawning.
            // Its native rule excludes random quests before they can start;
            // never cancel an active quest or suppress its native failure cost.
            var rule = nativeEmergencyQuestRule(rules);
            values.put("creation_before", rule.get());
            rule.set(false, null);
            check(!rule.get(), "Native emergency quest rule did not accept the creation setting");
            values.put("creation_value", rule.get());
            values.put("configured_before_world_creation", true);
        }
        nativeEmergencyQuestFixture = Map.copyOf(values);
    }
    private void observeNativeEmergencyQuestFixture(ServerPlayer player, String phase) {
        check(player.server.isSameThread(), "Native fixture rule readback requires the server thread");
        var values = new LinkedHashMap<>(nativeEmergencyQuestFixture);
        check(Boolean.valueOf(ModList.get().isLoaded("slrdungeons")).equals(values.get("mod_loaded")),
                "Native emergency quest provider changed during the disposable world lifecycle");
        if (ModList.get().isLoaded("slrdungeons")) {
            var level = player.serverLevel();
            boolean enabled = nativeEmergencyQuestRule(level.getGameRules()).get();
            check(!enabled, "Native emergency quest rule must remain disabled in the disposable world: " + phase);
            values.put(phase, Map.of("value", enabled, "game_time", level.getGameTime(),
                    "dimension", level.dimension().location().toString()));
        } else values.put(phase, Map.of("mod_loaded", false));
        nativeEmergencyQuestFixture = Map.copyOf(values);
    }
    private static GameRules.BooleanValue nativeEmergencyQuestRule(GameRules rules) {
        var matches = new ArrayList<GameRules.Key<GameRules.BooleanValue>>();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key,
                                               GameRules.Type<GameRules.BooleanValue> type) {
                if (EMERGENCY_QUEST_RULE.equals(key.getId())) matches.add(key);
            }
        });
        check(matches.size() == 1, "Pinned native Boolean gamerule is absent or has changed: " + EMERGENCY_QUEST_RULE);
        var value = rules.getRule(matches.getFirst());
        check(value != null, "Native emergency quest rule is missing from the actual world rules");
        return value;
    }

    private void prepareArena(ServerPlayer p) {
        var level = p.serverLevel();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server);
        for (int x = -20; x <= 20; x++) for (int z = -15; z <= 45; z++) {
            level.setBlockAndUpdate(new BlockPos(x, 80, z), (x % 5 == 0 || z % 5 == 0 ? Blocks.SMOOTH_STONE : Blocks.STONE_BRICKS).defaultBlockState());
        }
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().instabuild = false;
        p.getAbilities().invulnerable = false;
        resetPosition(p);
    }
    private static void resetPosition(ServerPlayer p) {
        p.connection.teleport(.5, 81, .5, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
    }
    private static void refill(ServerPlayer p) {
        // Native regeneration clamps MP to its once-per-second cached capacity.
        // Synchronize that test-fixture cache after changing Intelligence, and
        // pause native regeneration so it cannot mask an accidental second spend.
        vars(p).Mana = HunterMana.maximum(p);
        vars(p).MP = vars(p).Mana;
        CooldownManager.set(p, "mana_refresh", 12000);
        vars(p).syncPlayerVariables(p);
        check(HunterMana.current(p) > 0 && !HunterMana.isFree(p), "Fixture must pay actual native mana");
    }
    private static String ability(String id) { return PowerAbilities.byId(id).name(); }
    private static boolean cooldown(ServerPlayer p, String id) { return AbilityCooldowns.isOnCooldown(p, "huntersgates", id); }
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer p) {
        return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }
    private boolean neutralTournamentStats() {
        return mc.player != null && !com.huntersandgates.tournament.TournamentSuppression.limited(mc.player)
                && Math.abs(HunterMana.maximum(mc.player) - NativeTournamentClientProbe.uncappedMana()) < .001
                && Math.abs(net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player)
                    - NativeTournamentClientProbe.uncappedIntelligence()) < .001;
    }

    private SololevelingModVariables.PlayerVariables clientVars() {
        return mc.player == null ? null : mc.player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
    }
    private static int constructs(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class, p.getBoundingBox().inflate(96)).size();
    }
    private static void clearConstructs(ServerPlayer p) {
        p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class, p.getBoundingBox().inflate(96)).forEach(PowerConstructEntity::discard);
    }
    private void spawnTarget(ServerPlayer p, double z) { targetId = spawnAdditionalTarget(p, .5, z).getUUID(); }
    private static Husk spawnAdditionalTarget(ServerPlayer p, double x, double z) {
        Husk target = EntityType.HUSK.create(p.serverLevel());
        check(target != null, "Cannot create native-valid target");
        target.setPos(x, 81, z);
        target.setNoAi(true);
        target.setNoGravity(true);
        target.setPersistenceRequired();
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        p.serverLevel().addFreshEntity(target);
        return target;
    }
    private net.minecraft.world.entity.LivingEntity target(ServerPlayer p) {
        return (net.minecraft.world.entity.LivingEntity) p.serverLevel().getEntity(targetId);
    }
    private void clearTargets(ServerPlayer p) {
        if(targetId!=null){var exact=p.serverLevel().getEntity(targetId);if(exact!=null)exact.discard();}
        p.serverLevel().getEntitiesOfClass(Husk.class, p.getBoundingBox().inflate(96)).forEach(Husk::discard);
    }

    private void action(String name, Runnable action) { steps.add(new Step(name, action, () -> true)); }
    private void waitFor(String name, BooleanSupplier condition) { steps.add(new Step(name, () -> {}, condition)); }
    private void waitTicks(String name, int count) {
        int[] until = new int[1];
        steps.add(new Step(name, () -> until[0] = tick + count, () -> tick >= until[0]));
    }
    private void serverAction(String name, Consumer<ServerPlayer> action) {
        serverAwait(name, p -> { action.accept(p); return true; });
    }
    private void serverFixture(String name, Consumer<ServerPlayer> action) {
        serverAction(name, player -> {
            var before = new HashSet<UUID>();
            for (var hunter : player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,
                    player.getBoundingBox().inflate(96))) before.add(hunter.getUUID());
            action.accept(player);
            for (var hunter : player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,
                    player.getBoundingBox().inflate(96))) if (!before.contains(hunter.getUUID())) protectedNativeHunters.add(hunter.getUUID());
        });
    }
    private void serverAwait(String name, Function<ServerPlayer, Boolean> condition) {
        class Poll implements BooleanSupplier {
            CompletableFuture<Boolean> pending;
            @Override public boolean getAsBoolean() {
                if (pending == null) {
                    var server = mc.getSingleplayerServer();
                    check(server != null, "Integrated server absent: " + name);
                    pending = server.submit(() -> {
                        var player = server.getPlayerList().getPlayer(playerId);
                        check(player != null, "Server player absent: " + name);
                        var scope=galleryMonarchQualification;
                        if(scope!=null&&scope.detached()){
                            scope.resumeAfterRejoin(player);
                            hunterClassEvidence.put("native_job_rejoin_fixture",Map.of("qualification",scope.evidence(),"actual_world_rejoins",scope.actualWorldRejoins()));
                            hunterClassEvidence.put("all_saved_class_archives_preserved",true);
                        }
                        return condition.apply(player);
                    });
                    return false;
                }
                if (!pending.isDone()) return false;
                boolean result = pending.join();
                pending = null;
                return result;
            }
        }
        steps.add(new Step(name, () -> {}, new Poll()));
    }

    private void tick(ClientTickEvent.Post event) {
        if (finished || inTick) return;
        inTick = true;
        try {
            tick++;
            if(holdPhaseForward&&mc.player!=null&&phaseObservationSamples++<32)
                LOG.info("HG_PASSIVE_PHASE_CLIENT tick={} pos={} active={} noPhysics={} noGravity={} forward={} input={} screen={}",
                        tick,mc.player.position(),PowerOperations.phasing(mc.player),mc.player.noPhysics,mc.player.isNoGravity(),
                        mc.options.keyUp.isDown(),mc.player.input.forwardImpulse,mc.screen==null?"none":mc.screen.getClass().getSimpleName());
            expireShortBeamObservation();
            if(shortBeamProgressReportDeferred&&activeShortBeamObservation==null
                    &&armedFamilyFrames.values().stream().noneMatch(ArmedFamilyFrame::casterView)){
                shortBeamProgressReportDeferred=false;
                report("running",null);
            }
            observeShortBeamClient("client_sync");
            if (System.nanoTime() - totalStart > 1_200_000_000_000L) throw new IllegalStateException("Rendered all-family verification exceeded twenty minutes");
            if (creating && mc.screen instanceof ConfirmScreen screen
                    && (screen.getTitle().equals(Component.translatable("selectWorld.warning.experimental.title"))
                    || screen.getTitle().equals(Component.translatable("selectWorld.warning.deprecated.title")))) {
                clickWidget(Component.translatable("gui.yes").getString());
                passed.add("confirmed native creation warning for disposable world");
                return;
            }
            String screenClass=mc.screen==null?"":mc.screen.getClass().getName();
            boolean societyTutorial=screenClass.equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen");
            boolean systemTutorial=screenClass.equals("com.nexs.sls.client.SLSTutorialWelcomeScreen");
            if (societyTutorial||systemTutorial) {
                // Both pinned welcome screens draw their own LATER buttons.
                // Use the exact session-only handler; never disable real prompts.
                var screen = mc.screen;
                int width = Math.min(societyTutorial?560:590, screen.width - 36);
                int height = Math.min(societyTutorial?300:318, screen.height - 36);
                int left = (screen.width - width) / 2;
                int top = (screen.height - height) / 2;
                int buttonWidth = (width - 44 - 16) / 3;
                double x = left + 14 + buttonWidth + 8 + buttonWidth / 2.0;
                double y = top + height - 42 + 13;
                check(screen.mouseClicked(x, y, 0) && mc.screen != screen,
                        "Pinned native tutorial LATER handler did not close its welcome screen: "+screenClass);
                passed.add("postponed known "+(societyTutorial?"Hunter Society":"System")+" tutorial in disposable session");
                LOG.info("Client verification: postponed known {} tutorial through its LATER handler",societyTutorial?"Hunter Society":"System");
                return;
            }
            if (reloading && mc.screen instanceof BackupConfirmScreen screen) {
                // Only our just-saved disposable test world can reach this branch.
                // Mods mark dimensions experimental; choose the explicit skip-backup button.
                screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                        .filter(button -> button.getMessage().equals(Component.translatable("selectWorld.backupJoinSkipButton")))
                        .findFirst().orElseThrow().onPress();
                return;
            }
            if (current == null) {
                // A frame places row widgets after page changes, filtering or
                // network replies. Catch-up client ticks can share a frame.
                if (mc.screen != null && renderedFrames == lastGuiStepFrame) return;
                current = steps.poll();
                if (current == null) {
                    restoreShortBeamObservation("suite_complete");
                    check(effectGalleryLevel==null&&effectGalleryObserver==null,"Cosmetic observer fixture was not restored");
                    check(cameraBeforeEquipmentGallery==null&&equipmentGallery<0,"Equipment gallery fixture was not restored");
                    finished = true;
                    report(focusedGallery.isEmpty()&&!SlrSystemRoutingProbe.requested()&&!MonarchAuraClientProbe.requested()?"passed":"focused_passed", null);
                    if(MonarchAuraClientProbe.requested())LOG.info("HUNTERS_GATES_MONARCH_AURA_PASSED: {} checks, {} screenshots; complete client acceptance not run", passed.size(), screenshots.size());
                    else if(SlrSystemRoutingProbe.requested())LOG.info("HUNTERS_GATES_SYSTEM_ROUTING_PASSED: {} checks, {} screenshots; complete client acceptance not run", passed.size(), screenshots.size());
                    else if(focusedGallery.isEmpty())LOG.info("HUNTERS_GATES_CLIENT_SMOKE_PASSED: {} checks, {} screenshots", passed.size(), screenshots.size());
                    else LOG.info("HUNTERS_GATES_CLIENT_GALLERY_PASSED: selected={}, {} checks, {} screenshots; complete client acceptance not run", focusedGallery, passed.size(), screenshots.size());
                    mc.stop();
                    return;
                }
                LOG.info("Client verification: {}", current.name());
                stepStart = System.nanoTime();
                // The ordinary step log above still retains progress. During the existing
                // bounded short-beam or armed native caster capture, defer the large running
                // JSON snapshot so serialization/IO does not consume the actual finite cue.
                // Flush after restoration; terminal reports always take the original path.
                var shortBeam=activeShortBeamObservation;
                if(shortBeam!=null||armedFamilyFrames.values().stream().anyMatch(ArmedFamilyFrame::casterView)){
                    shortBeamProgressReportDeferred=true;
                    if(shortBeam!=null)shortBeam.deferProgressReport();
                }else report("running", null);
                current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                passed.add(current.name());
                current = null;
                if (mc.screen != null) lastGuiStepFrame = renderedFrames;
            } else if (System.nanoTime() - stepStart > 120_000_000_000L) {
                String values = "";
                if (mc.player != null && (current.name().equals("uncapped neutral tournament stats agree before the lease")
                        || current.name().equals("native tournament limiter clear reaches the real client"))) {
                    values = " limited=" + com.huntersandgates.tournament.TournamentSuppression.limited(mc.player)
                            + " maximum=" + HunterMana.maximum(mc.player) + " expected=" + NativeTournamentClientProbe.uncappedMana()
                            + " intelligence=" + net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player)
                            + " expected=" + NativeTournamentClientProbe.uncappedIntelligence()
                            + " speed=" + mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
                }
                throw new IllegalStateException("Timed out: " + current.name() + "; screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName()) + values);
            }
        } catch (Throwable error) {
            fail(error);
        } finally {
            inTick = false;
        }
    }

    private void worldRendered(RenderLevelStageEvent event) {
        if (finished || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null || mc.player == null) return;
        for(var observer:List.copyOf(familyFrameObservers))observer.accept(event);
        worldFrames++;
        observeShortBeamClient("rendered");
        FormationPerformanceProbe.rendered(event);
        MonsterClientProbe.frame(event.getFrustum());
        SanctuaryClientProbe.frame(event.getFrustum());
        if(ModList.get().isLoaded("hunter_society"))NativeSocietyMonarchClientProbe.frame(event.getFrustum());
        NativeIntelligenceClientProbe.frame(event.getFrustum());npcCasterProbe.rendered(event);
        long now=System.nanoTime();
        if(previousFrame!=0&&frameIntervals.size()<20000)frameIntervals.add((now-previousFrame)/1e6);
        previousFrame=now;
        if (galleryQuality != null) {
            try { renderEffectGallery(event); }
            catch (Throwable error) { fail(error); return; }
        }
        if(gateGallery>=0){
            try {renderGateGallery(event);}
            catch(Throwable error){fail(error);return;}
        }
        if(equipmentGallery>=0){
            try{renderEquipmentGallery(event);}catch(Throwable error){fail(error);return;}
        }
        var eyeCue=ClientEyeCues.current(mc.player);
        if(eyeCue!=null&&eyeCue.kind()==SansEyePulse.Kind.BLASTER
                &&eyeCue.argb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.EYE))
            observedCrimsonEyeCue=true;
        frameKinds = 0;
        frameConstructAge = 0;
        frameFormationNodes=frameFormationFiring=frameFormationBones=0;
        frameFieldCells=frameFieldActive=0;frameFieldHeight=0;
        frameArmamentBlades=frameArmamentFlying=frameArmamentGuards=0;frameArmamentId=null;
        frameSourceConstructAge=frameSourceVisualAge=frameVisibleSourceConstructAge=-1;
        frameGalleryBeamLength = 0;
        frameNpcConstructAge = 0;
        frameNpcBeamLength = 0;
        frameNpcWaveId = null;
        frameNpcWaveAge = frameNpcWaveLifetime = 0;
        frameNpcWaveRadius = 0;
        frameCrimsonBlaster=false;frameCrimsonBone=false;frameFiringBlaster=false;
        framePresentationActors.clear();
        frameLootId = null; frameLootItem = null; frameLootCount = 0;
        frameLootCameraDistance = frameLootPlayerDistance = frameLootCenterDot = 0;
        for (var entity : mc.level.entitiesForRendering()) {
            if(captureName!=null&&captureSource!=null&&entity instanceof PowerConstructEntity source
                    &&source.kind()==captureKind&&captureSource.equals(source.sourceAbility())){
                frameSourceConstructAge=Math.max(frameSourceConstructAge,source.tickCount);
                frameSourceVisualAge=Math.max(frameSourceVisualAge,source.visualAge());
                if(event.getFrustum().isVisible(source.getBoundingBox().inflate(1)))
                    frameVisibleSourceConstructAge=Math.max(frameVisibleSourceConstructAge,source.tickCount);
            }
            if ("native_registered_nameplates".equals(captureName)
                    && NativePresentationClientProbe.actorIds().contains(entity.getUUID())
                    && event.getFrustum().isVisible(entity.getBoundingBox().inflate(1))) framePresentationActors.add(entity.getUUID());
            if (captureKind == NATIVE_LOOT_CAPTURE && entity instanceof net.minecraft.world.entity.item.ItemEntity loot
                    && loot.getUUID().equals(NativeSquadClientProbe.observedLootId())
                    && event.getFrustum().isVisible(loot.getBoundingBoxForCulling())) {
                frameLootId = loot.getUUID();
                frameLootItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(loot.getItem().getItem()).toString();
                frameLootCount = loot.getItem().getCount();
                Vec3 direction = loot.position().add(0, .2, 0).subtract(event.getCamera().getPosition());
                var look = event.getCamera().getLookVector();
                frameLootCameraDistance = direction.length();
                frameLootPlayerDistance = mc.player.distanceTo(loot);
                frameLootCenterDot = direction.normalize().dot(new Vec3(look.x(), look.y(), look.z()));
            }
            if(captureSource!=null&&event.getFrustum().isVisible(entity.getBoundingBox())){
                var skill=PowerCatalog.get().abilities().get(captureSource);
                String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.SUMMON&&s.text("entity","").equals(type)))galleryNativeModels.computeIfAbsent(captureSource,k->new HashSet<>()).add(type);
            }
            if(entity instanceof PowerArmamentEntity armament&&captureSource!=null
                    &&(armament.sourceAbility().equals(captureSource)||captureSource.equals("arsenal_recall")&&armament.visualOwner().orElse(new UUID(0,0)).equals(mc.player.getUUID()))
                    &&event.getFrustum().isVisible(armament.getBoundingBoxForCulling())){
                check(mc.getEntityRenderDispatcher().getRenderer(armament)instanceof com.huntersandgates.families.spirit_arsenal.client.PowerArmamentRenderer,"Armament is missing its production renderer");
                frameArmamentId=armament.getUUID();frameArmamentBlades=(int)armament.blades().stream().filter(b->b.role()!=PowerArmamentEntity.SPENT).count();
                frameArmamentFlying=(int)armament.blades().stream().filter(b->b.role()==PowerArmamentEntity.FLYING).count();
                frameArmamentGuards=(int)armament.blades().stream().filter(b->b.role()==PowerArmamentEntity.GUARD).count();
            }
            if(entity instanceof PowerFieldEntity field&&field.sourceAbility().equals(captureSource)&&event.getFrustum().isVisible(field.getBoundingBoxForCulling())){
                check(mc.getEntityRenderDispatcher().getRenderer(field)instanceof com.huntersandgates.families.fire.client.PowerFieldRenderer,"Field is missing its production renderer");
                frameFieldCells=(int)field.cells().stream().filter(c->c.role()!=PowerFieldEntity.SPENT).count();
                frameFieldActive=(int)field.cells().stream().filter(c->c.role()!=PowerFieldEntity.SPENT&&c.role()!=3&&c.age()>=0).count();
                frameFieldHeight=(float)field.cells().stream().mapToDouble(PowerFieldEntity.Cell::height).max().orElse(0);
            }
            if(entity instanceof com.huntersandgates.entity.PowerFormationEntity formation
                    &&formation.sourceAbility().equals(captureSource)&&event.getFrustum().isVisible(formation.getBoundingBoxForCulling())){
                check(mc.getEntityRenderDispatcher().getRenderer(formation) instanceof com.huntersandgates.client.PowerFormationRenderer,
                        "Synchronized formation is missing its production renderer");
                frameFormationNodes=(int)formation.visualNodes().stream().filter(com.huntersandgates.entity.PowerFormationEntity.Node::enabled).count();
                frameFormationBones=(int)formation.visualNodes().stream().filter(n->n.enabled()&&n.kind()==PowerConstructEntity.BONE).count();
                frameFormationFiring=formation.firingNodes();frameKinds|=1<<formation.visualKind();renderKinds.add(formation.visualKind());
                frameGalleryBeamLength=Math.max(frameGalleryBeamLength,(float)formation.visualNodes().stream().filter(n->n.enabled()&&n.length()>0).mapToDouble(com.huntersandgates.entity.PowerFormationEntity.Node::length).max().orElse(0));
                frameConstructAge=formation.visualNodes().stream().mapToInt(com.huntersandgates.entity.PowerFormationEntity.Node::age).max().orElse(0);
            }
            if (entity instanceof PowerConstructEntity construct && event.getFrustum().isVisible(construct.getBoundingBoxForCulling().inflate(1))) {
                if(directionalCapture(captureName)&&!construct.getUUID().equals(directionalSkull))continue;
                // Correlate the native NPC capture with the exact construct
                // observed on the server, not any player cast in the same scene.
                if (isNpcBeamCapture(captureName) && !construct.getUUID().equals(npcBeamId(captureName))) continue;
                boolean nativeMage="npc_class_mage".equals(captureName);
                if(nativeMage&&(!construct.getUUID().equals(NativeSocietyClientProbe.observedConstructId())
                        ||construct.kind()!=PowerConstructEntity.SPELL||!construct.sourceAbility().equals("fire_1")))continue;
                if (isNpcBeamCapture(captureName)||nativeMage) {
                    frameNpcConstructAge = construct.visualAge();
                    frameNpcBeamLength = construct.beamLength();
                }
                check(mc.getEntityRenderDispatcher().getRenderer(construct) instanceof PowerConstructRenderer,
                        "Synchronized construct is missing its production renderer");
                renderKinds.add(construct.kind());
                if(construct.visualAppearance().equals(SansAppearance.preset("crimson"))){
                    if(construct.kind()==PowerConstructEntity.BLASTER){
                        frameCrimsonBlaster=true;
                        if(construct.beamLength()>0)frameFiringBlaster=true;
                    }
                    if(construct.kind()==PowerConstructEntity.BONE)frameCrimsonBone=true;
                }
                frameKinds |= 1 << construct.kind();
                if (construct.kind() == captureKind && (captureSource==null||captureSource.equals(construct.sourceAbility()))) {
                    // Projectile evidence retains its two actual client ticks. Beam
                    // charging uses the server age that drives the firing geometry.
                    boolean beamCapture=captureSource!=null&&(captureKind==PowerConstructEntity.BLASTER||captureKind==PowerConstructEntity.SPELL_BEAM);
                    if (!beamCapture) frameConstructAge = Math.max(frameConstructAge, construct.tickCount);
                    else if (!captureName.startsWith("firing_") || construct.beamLength()>0) {
                        frameConstructAge=Math.max(frameConstructAge,construct.visualAge());
                        frameGalleryBeamLength=Math.max(frameGalleryBeamLength,construct.beamLength());
                    }
                }
                if(construct.kind()==PowerConstructEntity.BLASTER&&construct.beamLength()>0){
                    beamGeometry.put("length",construct.beamLength());beamGeometry.put("direction",List.of(construct.visualDirection().x,construct.visualDirection().y,construct.visualDirection().z));
                    beamGeometry.put("yaw",construct.getYRot());beamGeometry.put("pitch",construct.getXRot());
                }
            } else if (entity instanceof PowerEffectEntity effect && "npc_tank_bulwark".equals(captureName)
                    && effect.getUUID().equals(NativeTankGuardClientProbe.observedEffectId())
                    && effect.style()==PowerEffectEntity.DOME&&event.getFrustum().isVisible(effect.getBoundingBoxForCulling())) {
                check(mc.getEntityRenderDispatcher().getRenderer(effect) instanceof PowerEffectRenderer,
                        "Actual native Tank Bulwark is missing its production renderer");
                frameNpcWaveId = effect.getUUID();
                frameNpcWaveAge = effect.age();
                frameNpcWaveLifetime = effect.lifetime();
                frameNpcWaveRadius = effect.radius();
            }
        }
    }

    /**
     * Gallery vertices are camera-relative, not player-eye relative. Epic Fight
     * and shader renderers can change the camera independently of player yaw.
     * Use the actual camera basis for every fixture; do not rotate player aim.
     */
    private record GalleryBasis(Vec3 forward,Vec3 right,Vec3 up){}
    private GalleryBasis galleryBasis(){
        var camera=mc.gameRenderer.getMainCamera();
        var look=camera.getLookVector();
        var upVector=camera.getUpVector();
        Vec3 forward=new Vec3(look.x(),look.y(),look.z()).normalize();
        Vec3 up=new Vec3(upVector.x(),upVector.y(),upVector.z()).normalize();
        Vec3 right=forward.cross(up).normalize();
        check(forward.lengthSqr()>.9&&right.lengthSqr()>.9&&up.lengthSqr()>.9,
                "Invalid actual camera basis");
        return new GalleryBasis(forward,right,up);
    }

    /** Test-only fixture: exercises production geometry in a real 3D framebuffer, never a cast. */
    private void renderEffectGallery(RenderLevelStageEvent event) {
        var basis=galleryBasis();
        Vec3 forward=basis.forward(),right=basis.right(),up=basis.up();
        Vec3 center = forward.scale(3.3);
        Vec3 startRed = center.add(right.scale(-1.1)).add(up.scale(.4));
        Vec3 endRed = center.add(right.scale(1.1)).add(up.scale(.4)).add(forward.scale(.2));
        Vec3 startBlue = center.add(right.scale(-1.1)).subtract(up.scale(.35));
        Vec3 endBlue = center.add(right.scale(1.1)).subtract(up.scale(.35)).add(forward.scale(.2));
        var red = SansAppearance.preset("crimson").withColor(SansAppearance.Channel.BEAM_CORE,0xFF303D);
        var blue = SansAppearance.CLASSIC.withColor(SansAppearance.Channel.BEAM_CORE,0x3BDAFF);
        try (var storage = new ByteBufferBuilder(8192)) {
            var buffers = MultiBufferSource.immediate(storage);
            var pose = event.getPoseStack();
            var first=WorldPowerEffects.sansBeam(pose,buffers,startRed,endRed,Vec3.ZERO,.23,red,galleryQuality,LightTexture.FULL_BRIGHT);
            var second=WorldPowerEffects.sansBeam(pose,buffers,startBlue,endBlue,Vec3.ZERO,.23,blue,galleryQuality,LightTexture.FULL_BRIGHT);
            galleryCounts=first.plus(second);
            WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.CHARGE.location(),startRed,right,up,
                    .18,.18,red.glowArgb(SansAppearance.Channel.CHARGE),true,LightTexture.FULL_BRIGHT);
            if(galleryQuality.auraPlanes()>0)
                WorldPowerEffects.billboard(pose,buffers,SansEffectTexture.AURA.location(),startBlue,right,up,
                        .45,.45,0xA0203559,false,LightTexture.FULL_BRIGHT);
            if(animationGalleryProgress>=0) {
                // Additional test-only fixture at different normalized animation times.
                var kinetic=PowerEffectStyle.KINETIC;
                var steel=PowerEffectStyle.SPIRIT_ARSENAL;
                double progress=animationGalleryProgress;
                Vec3 ring=center.add(right.scale(.8)).add(up.scale(.85));
                Vec3 charge=center.subtract(right.scale(.85)).add(up.scale(.85));
                animationGalleryQuads=AnimatedPowerEffects.charge(pose,buffers,charge,right,up,
                        .48,progress,1,PowerEffectStyle.LIGHTNING,galleryQuality);
                animationGalleryQuads+=AnimatedPowerEffects.impact(pose,buffers,ring,right,up,
                        .65,progress,1,kinetic,galleryQuality);
                var samples=new ArrayList<TrailMesh.Sample>();
                for(int i=0;i<=12;i++) {
                    // Keep the native ribbon between the beam cores, above the
                    // floor horizon; its actual normal still receives native lighting.
                    Vec3 pos=center.add(right.scale(-.95+i*.15)).subtract(up.scale(Math.sin(i*.4+progress*2)*.15));
                    samples.add(new TrailMesh.Sample(new EffectMesh.Point(pos.x,pos.y,pos.z),12-i,i>0));
                }
                animationGalleryQuads+=WorldPowerEffects.trail(pose,buffers,SansEffectTexture.BEAM_PROFILE.location(),
                        samples,Vec3.ZERO,.09,24,steel.trailArgb(),galleryQuality);
                soulEchoGalleryQuads=AnimatedPowerEffects.soulEcho(pose,buffers,
                        center.subtract(right.scale(1.35)),Vec3.ZERO,.60,progress,
                        red.glowArgb(SansAppearance.Channel.SOUL),red.opaqueArgb(SansAppearance.Channel.AURA),
                        galleryQuality,LightTexture.FULL_BRIGHT);
                soulEchoGalleryQuads+=AnimatedPowerEffects.soulEcho(pose,buffers,
                        center.add(right.scale(1.35)),Vec3.ZERO,.60,progress,
                        blue.glowArgb(SansAppearance.Channel.SOUL),blue.opaqueArgb(SansAppearance.Channel.AURA),
                        galleryQuality,LightTexture.FULL_BRIGHT);
            }
            buffers.endBatch();
        }
    }

    /** Test-only world-space gate fixture; no actual gates or gameplay state are created. */
    private void renderGateGallery(RenderLevelStageEvent event){
        var basis=galleryBasis();
        Vec3 forward=basis.forward(),right=basis.right(),up=basis.up();
        Vec3 center=forward.scale(4.0);
        var quality=gateGallery==0||gateGallery==4?VisualQuality.HIGH:
                gateGallery==3?VisualQuality.CINEMATIC:VisualQuality.LOW;
        var normal=GateAppearance.of("B","STANDARD","STABLE");
        boolean omega=gateGallery>=2;
        var other=omega?GateAppearance.of("OMEGA","RED",gateGallery==3?"BREAK":gateGallery==5?"UNSTABLE":"STABLE"):
                GateAppearance.of("S","RED",gateGallery==0?"STABLE":"BREAK");
        try(var storage=new ByteBufferBuilder(8192)){
            var buffers=MultiBufferSource.immediate(storage);
            stableGateCounts=GateVisualRenderer.render(event.getPoseStack(),buffers,
                    center.subtract(right.scale(.83)),right,up,.68,1.03,worldFrames,normal,quality,LightTexture.FULL_BRIGHT);
            otherGateCounts=GateVisualRenderer.render(event.getPoseStack(),buffers,
                    center.add(right.scale(.83)),right,up,.68,1.03,worldFrames,other,quality,LightTexture.FULL_BRIGHT);
            stabilizationQuads=gateGallery==4?GateVisualRenderer.stabilization(event.getPoseStack(),buffers,
                    center.add(right.scale(.83)),right,up,.68,1.03,.55,other,LightTexture.FULL_BRIGHT):0;
            gateLabelLines=0;
            if(gateGallery==5){
                // Anchor beyond the existing warning glyphs, in the same local camera space.
                var rotation=mc.gameRenderer.getMainCamera().rotation();
                gateLabelLines+=GateLabelRenderer.render(event.getPoseStack(),buffers,mc.font,
                        center.subtract(right.scale(.83)).add(up.scale(1.60)),rotation,16,
                        GateInspection.unreported(normal));
                gateLabelLines+=GateLabelRenderer.render(event.getPoseStack(),buffers,mc.font,
                        center.add(right.scale(.83)).add(up.scale(1.60)),rotation,16,
                        GateInspection.reported(other,2380));
                check(GateLabelRenderer.render(event.getPoseStack(),buffers,mc.font,center,rotation,625,
                        GateInspection.unreported(other))==0,"Far gate label not culled");
            }
            buffers.endBatch();
        }
    }

    /** Isolated display of explicit local ornament masks; not equipped item gameplay. */
    private void renderEquipmentGallery(RenderLevelStageEvent event){
        var basis=galleryBasis();
        Vec3 forward=basis.forward(),right=basis.right(),up=basis.up();
        Vec3 center=forward.scale(3.3);
        if(equipmentGallery==2){renderEquipmentUvSweep(event,forward,right,up,center);return;}
        var quality=equipmentGallery==0?VisualQuality.LOW:VisualQuality.CINEMATIC;
        var fire=EquipmentAppearance.of("weapon","legendary","steel","fire");
        var shadow=EquipmentAppearance.of("weapon","legendary","obsidian","shadow");
        var socket=EquipmentAppearance.of("armor","epic","crystal","frost");
        try(var storage=new ByteBufferBuilder(16384)){
            var buffers=MultiBufferSource.immediate(storage);
            var pose=event.getPoseStack();
            // The existing CC0 mesh runs along local Z. Rotate Z upward,
            // with the explicit decorative mask placed just in front of the mesh.
            for(int i=0;i<2;i++){
                Vec3 origin=center.add(right.scale(i==0?-.65:.65));
                pose.pushPose();
                try{
                    pose.translate(origin.x,origin.y,origin.z);
                    pose.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)up.x,(float)up.y,(float)up.z));
                    com.huntersandgates.client.PowerMeshRenderer.render(0,pose,buffers);
                }finally{pose.popPose();}
                var count=EquipmentVisualRenderer.render(pose,buffers,origin.subtract(forward.scale(.13)),
                        right,up,.14,.66,worldFrames,i==0?fire:shadow,quality,LightTexture.FULL_BRIGHT);
                if(i==0)fireEquipment=count;else shadowEquipment=count;
            }
            socketEquipment=EquipmentVisualRenderer.render(pose,buffers,center.subtract(up.scale(.88)),right,up,
                    .20,.20,worldFrames,socket,quality,LightTexture.FULL_BRIGHT);
            buffers.endBatch();
        }
    }

    /** Original UV-bound sample armor panel plus explicit weapon pose history. */
    private void renderEquipmentUvSweep(RenderLevelStageEvent event,Vec3 forward,Vec3 right,Vec3 up,Vec3 center){
        var mesh=EquipmentUvMesh.plateSample();
        var frost=EquipmentAppearance.of("armor","epic","obsidian","frost");
        var steel=EquipmentAppearance.of("armor","common","steel","none");
        try(var storage=new ByteBufferBuilder(8192)){
            var buffers=MultiBufferSource.immediate(storage);
            var pose=event.getPoseStack();
            for(int i=0;i<2;i++){
                Vec3 origin=center.add(right.scale(i==0?-.65:.65)).add(up.scale(.35));
                pose.pushPose();
                try{
                    pose.translate(origin.x,origin.y,origin.z);
                    pose.mulPose(new org.joml.Quaternionf().rotationTo(0,0,1,(float)forward.x,(float)forward.y,(float)forward.z));
                    var count=EquipmentMaterialLayers.render(pose,buffers,mesh,
                            EquipmentMaterialLayers.PLATE_MATERIAL,EquipmentMaterialLayers.PLATE_EMISSION,
                            i==0?frost:steel,worldFrames,LightTexture.FULL_BRIGHT);
                    if(i==0)materialPlate=count;else unenchantedPlate=count;
                }finally{pose.popPose();}
            }
            var history=new ArrayList<WeaponSweepMesh.Sample>();
            Vec3 grip=center.subtract(up.scale(.84));
            for(int i=0;i<=10;i++){
                double angle=-.28+i*.30;
                Vec3 tip=grip.add(right.scale(.94*Math.cos(angle))).add(up.scale(.40*Math.sin(angle)));
                history.add(new WeaponSweepMesh.Sample(new EffectMesh.Point(grip.x,grip.y,grip.z),
                        new EffectMesh.Point(tip.x,tip.y,tip.z),10-i,i>0));
            }
            sweepQuads=WorldPowerEffects.weaponSweep(pose,buffers,history,20,
                    EquipmentAppearance.of("weapon","legendary","steel","fire"),VisualQuality.CINEMATIC);
            buffers.endBatch();
        }
    }

    private void frameRendered(RenderFrameEvent.Post event) {
        renderedFrames++;
        if(!finished){try{NativeParkourProbe.frame(mc,output);NativeCameraProbe.frame(mc,output);LiveDefenseProbe.frame(mc,output);NativeHandLifecycleProbe.frame(mc,output);Phase2RenderBudgetProbe.frame(mc,output);}catch(RuntimeException ex){fail(ex);return;}}
        try{captureArmedFamilyFrames();}catch(Throwable error){fail(error);return;}
        boolean guiCapture=captureKind==-2;
        if(finished||captureName==null)return;
        boolean nativeVaultCapture=guiCapture&&SanctuaryClientProbe.vaultCaptureReady(captureName);
        boolean hunterLifePhoneCapture=guiCapture&&hunterLifeContacts.captureReady(captureName);
        var diagnostic=captureDiagnostics.get(captureName);
        if(diagnostic!=null)diagnostic.observe(captureSource,captureMinimumAge,frameConstructAge,
                frameSourceConstructAge,frameSourceVisualAge,frameVisibleSourceConstructAge,
                captureSource!=null&&FamilyRenderAudit.inFrame(captureSource));
        // A short native caster cue needs multiple actual world frames before
        // any competing readback/PNG encoding can consume its remaining life.
        // The armed capture above removes itself only after proving that motion.
        if(captureSource!=null&&armedFamilyFrames.values().stream()
                .anyMatch(request->request.casterView()&&request.source().equals(captureSource))){
            captureRejected(CaptureBlocker.FAMILY_CONDITION);return;
        }
        try {
        if(mc.getOverlay()!=null)return;
        boolean appearanceCapture=captureName.equals("appearance_studio");
        boolean inspectionCapture=captureName.equals("gate_inspection")||captureName.equals("gate_inspection_break");
        boolean equipmentCapture=captureName.startsWith("equipment_preview_");
        if(familyScreenReady!=null&&!familyScreenReady.getAsBoolean()){captureRejected(CaptureBlocker.FAMILY_CONDITION);return;}
        // Keep the capture armed while a late native announcement plays. The
        // bounded step timeout and the final actual-frame assertions still apply.
        if("tournament_arena".equals(captureName)&&!arenaCaptureReady()){
            captureRejected(nativeCinematicState().clear()?CaptureBlocker.WORLD_SETTLING:CaptureBlocker.NATIVE_ANNOUNCEMENT);
            return;
        }
        if (guiCapture) {
            if (!(familyScreenDetails!=null&&mc.screen==familyCaptureScreen || hunterLifePhoneCapture
                    || mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.ClassAdvancementsScreen
                    || mc.screen instanceof PowerSettingsScreen || mc.screen instanceof CountryScreen || mc.screen instanceof SocietyScreen
                    || mc.screen instanceof HunterTabletScreen || mc.screen instanceof HistoryArchiveScreen || mc.screen instanceof PhoneScreen
                    || phoneScreen("PhoneFinanceScreen") || phoneScreen("PhoneTransactionScreen") || nativeVaultCapture
                    || mc.screen instanceof com.huntersandgates.client.PhoneMapScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.IntegrationDiagnosticScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.SocietyOverviewScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen
                    || mc.screen instanceof EquippedAbilitiesScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.GuildAdministrationScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.TournamentBracketScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.GuildManagementScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.AcademyScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.NewsArticleScreen || isNativeHubScreen())){
                captureRejected(CaptureBlocker.GUI_SCREEN);return;
            }
            if(renderedFrames<captureAfterFrames){captureRejected(CaptureBlocker.GUI_SETTLING);return;}
        }else{
            if(mc.level==null){captureRejected(CaptureBlocker.WORLD_ABSENT);return;}
            boolean correctScreen=appearanceCapture ? mc.screen instanceof PowerAppearanceScreen :
                    inspectionCapture ? mc.screen instanceof GateInspectionScreen :
                    equipmentCapture ? mc.screen instanceof EquipmentPreviewScreen :
                    (captureName.equals("system_icon_atlas")||captureName.equals("system_skill_textures")) ? mc.screen instanceof SystemIconSmokeScreen :
                    captureName.equals("native_sls_skills") ? nativeSlsWindow.ready() :
                    captureName.startsWith("slr_system_") ? systemRouting.captureReady() :
                    captureName.startsWith("slr_monarch_") ? monarchAura.stageReady(captureName.substring("slr_monarch_".length())) :
                    (captureName.startsWith("slr_art_")||captureName.startsWith("forgeworks_art_")||captureName.startsWith("epicfight_art_")
                            ||captureName.startsWith("wom_art_")||captureName.startsWith("society_art_")) ? mc.screen instanceof SlrArtSmokeScreen : mc.screen==null;
            if(!correctScreen){captureRejected(CaptureBlocker.SCREEN_OPEN);return;}
            if(worldFrames<captureAfterFrames){captureRejected(CaptureBlocker.WORLD_SETTLING);return;}
        }
        if(captureKind>=0&&(frameKinds&(1<<captureKind))==0){captureRejected(CaptureBlocker.KIND_NOT_VISIBLE);return;}
        if(captureKind>=0&&!captureViewApplied){captureRejected(CaptureBlocker.CAMERA_NOT_APPLIED);return;}
        if(captureSource!=null&&!FamilyRenderAudit.inFrame(captureSource)){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
        if(captureSource!=null){
            var skill=PowerCatalog.get().abilities().get(captureSource);
            if(captureKind==PowerConstructEntity.SPELL&&!FamilyRenderAudit.inFrame(captureSource,skill.family(),"projectile")){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
            if(captureName.startsWith("firing_")&&(frameGalleryBeamLength<=0
                    ||frameFormationNodes==0&&!FamilyRenderAudit.inFrame(captureSource,skill.family(),skill.family().equals("sans")?"legacy_construct_2":"beam_firing"))){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
        }
        if(captureSource!=null&&captureKind==PowerConstructEntity.SPELL_BEAM&&captureName.startsWith("family_")
                &&PowerCatalog.get().abilities().get(captureSource).steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM&&s.integer("node_count",0)==0)
                &&!FamilyRenderAudit.inFrame(captureSource,"beam_firing"))return;
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream()
                .anyMatch(s->s.type()==PowerCatalog.Operator.CONTROL&&Set.of("blue_soul","soul_slam","gravity_reverse","soul_lock","karma").contains(s.text("mode","")))
                &&!FamilyRenderAudit.inFrame(captureSource,"mechanical_soul_state"))return;
        if(captureSource!=null){
            var formation=PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->Set.of(PowerCatalog.Operator.BEAM,PowerCatalog.Operator.BONE_FIELD,PowerCatalog.Operator.FORMATION).contains(s.type())&&!s.text("behavior","").equals("armament")&&s.integer("node_count",0)>0).findFirst();
            if(formation.isPresent()){
                if(formation.get().text("behavior","").equals("absolute_judgment")){
                    var receipt=galleryGameplay.get(captureSource);
                    if(!(receipt instanceof Map<?,?> details)||!(details.get("autonomy")instanceof Map<?,?> autonomy))return;
                    if(frameFormationNodes!=((Number)autonomy.get("expected_nodes")).intValue()
                            ||frameFormationBones!=((Number)autonomy.get("expected_bones")).intValue()
                            ||captureName.startsWith("firing_")&&frameFormationFiring!=((Number)autonomy.get("expected_firing")).intValue())return;
                }else{
                    if(frameFormationNodes!=formation.get().integer("node_count",0)){captureRejected(CaptureBlocker.FORMATION_NODE_COUNT);return;}
                    if(captureName.startsWith("firing_")&&frameFormationFiring!=frameFormationNodes){captureRejected(CaptureBlocker.FORMATION_FIRING_COUNT);return;}
                }
            }
        }
        if(captureSource!=null){
            var field=PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.FIELD).findFirst();
            if(field.isPresent()&&(frameFieldCells!=field.get().integer("node_count",0)||Math.abs(frameFieldHeight-field.get().number("height",3))>.001
                    ||captureName.startsWith("active_")&&(frameFieldActive<1||!FamilyRenderAudit.inFrame(captureSource,"active_field_cells_"+frameFieldActive))))return;
        }
        if(captureSource!=null){
            var armament=PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")).findFirst();
            if(armament.isPresent()){
                var receipt=galleryGameplay.get(captureSource);
                if(!(receipt instanceof Map<?,?> details)||!(details.get("expected_armament_blades")instanceof Number expected))return;
                if(captureName.startsWith("family_")&&frameArmamentBlades!=expected.intValue())return;
                if(captureName.startsWith("flight_")&&(frameArmamentFlying<1||!FamilyRenderAudit.inFrame(captureSource,"armament_flying_"+frameArmamentFlying)))return;
            }
            if(captureSource.equals("arsenal_recall")&&(frameArmamentId==null||frameArmamentBlades<1))return;
        }
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.SUMMON&&!s.text("model","").isBlank())
                .anyMatch(s->!FamilyRenderAudit.inFrame(captureSource,"licensed_creature_"+s.text("model",""))))return;
        boolean npcMonarchCapture=captureSource!=null&&com.huntersandgates.monarch.MonarchTechniques.npcOnly(captureSource);
        if(npcMonarchCapture&&!NativeSocietyMonarchClientProbe.frameReady(captureSource)){captureRejected(CaptureBlocker.FAMILY_CONDITION);return;}
        if(npcMonarchCapture&&!focusedGallery.isEmpty()&&(!captureViewApplied
                ||mc.options.getCameraType()!=CameraType.FIRST_PERSON
                ||!(NativeSocietyMonarchClientProbe.frameEvidence().get("native_actor_center_dot") instanceof Number dot)||dot.doubleValue()<.98)){
            captureRejected(CaptureBlocker.CAMERA_NOT_APPLIED);return;
        }
        if(captureSource!=null&&!npcMonarchCapture&&mc.player==null){captureRejected(CaptureBlocker.WORLD_ABSENT);return;}
        double capturedActorScale=npcMonarchCapture?((Number)NativeSocietyMonarchClientProbe.frameEvidence().get("client_actor_scale")).doubleValue():mc.player==null?Double.NaN:mc.player.getAttributeValue(Attributes.SCALE);
        double capturedBaseScale=npcMonarchCapture?NativeSocietyMonarchClientProbe.baseScale():galleryBaseScale;
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.TRANSFORMATION&&s.parameters().containsKey("scale")).anyMatch(s->Math.abs(capturedActorScale-capturedBaseScale*s.number("scale",1))>.01)){captureRejected(CaptureBlocker.TRANSFORMATION_NOT_SYNCED);return;}
        String monarchForm=captureSource==null?"":PowerCatalog.get().abilities().get(captureSource).steps().stream()
                .filter(s->s.type()==PowerCatalog.Operator.TRANSFORMATION&&s.text("mode","").startsWith("monarch_"))
                .map(s->s.text("mode","")).findFirst().orElse("");
        if(!monarchForm.isEmpty()&&!FamilyRenderAudit.inFrame(captureSource,PowerCatalog.get().abilities().get(captureSource).family(),"form_"+monarchForm)){
            captureRejected(CaptureBlocker.FAMILY_CONDITION);return;
        }
        if(!npcMonarchCapture&&captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.SUMMON).anyMatch(s->!galleryNativeModels.getOrDefault(captureSource,Set.of()).contains(s.text("entity","")))){captureRejected(CaptureBlocker.SUMMON_NOT_VISIBLE);return;}
        if (captureName.startsWith("monster_") && !MonsterClientProbe.frameReady()) {captureRejected(CaptureBlocker.MONSTER_NOT_READY);return;}
        if (NativeIntelligenceClientProbe.SCREENSHOT.equals(captureName) && !NativeIntelligenceClientProbe.frameReady()) {captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
        if (captureMinimumAge > frameConstructAge) {captureRejected(CaptureBlocker.CONSTRUCT_TOO_YOUNG);return;}
        if(directionalCapture(captureName)){
            if(directionalSkull==null||SansFacingAudit.current(directionalSkull).isEmpty()){captureRejected(CaptureBlocker.DIRECTIONAL_POSE_NOT_READY);return;}
            if(directionalTarget?frameConstructAge<24||frameGalleryBeamLength<=0:frameConstructAge>=24){captureRejected(CaptureBlocker.DIRECTIONAL_PHASE_NOT_READY);return;}
        }
        if (isNpcBeamCapture(captureName)
                && (frameNpcConstructAge < npcBeamChargeTicks() || frameNpcBeamLength <= 0)) {captureRejected(CaptureBlocker.NPC_BEAM_NOT_FIRING);return;}
        if("npc_class_mage".equals(captureName)&&frameNpcConstructAge<4){captureRejected(CaptureBlocker.KIND_NOT_VISIBLE);return;}
        if (captureKind == NATIVE_TANK_EFFECT_CAPTURE && (!captureViewApplied || frameNpcWaveId == null
                || frameNpcWaveAge < 2 || frameNpcWaveAge >= Math.min(9, frameNpcWaveLifetime))) {captureRejected(CaptureBlocker.NPC_WAVE_NOT_READY);return;}
        if (captureName.equals("gaster_blaster")&&(!observedCrimsonEyeCue||!NativeEyeLayerSmoke.crimsonBlasterSubmitted()))return;
        if (captureName.equals("gaster_beam")&&!frameFiringBlaster)return;
        if ("native_registered_nameplates".equals(captureName)
                && (framePresentationActors.size() != 4 || !NativePresentationClientProbe.clientReady())) {captureRejected(CaptureBlocker.NAMEPLATES_NOT_READY);return;}
        if (captureKind == NATIVE_LOOT_CAPTURE && (!captureViewApplied || frameLootId == null
                || !frameLootItem.equals(NativeSquadClientProbe.observedLootItem())
                || frameLootCount != NativeSquadClientProbe.observedLootCount()
                || clientEntity(NativeSquadClientProbe.targetEntityId()) != null
                || mc.options.getCameraType() != CameraType.FIRST_PERSON
                || frameLootPlayerDistance < 1.8 || frameLootPlayerDistance > 2.7
                || frameLootCameraDistance > 3.5 || frameLootCenterDot < .995)) {captureRejected(CaptureBlocker.NATIVE_LOOT_NOT_READY);return;}
        try {
            Files.createDirectories(output);
            String name = captureName;
            shaderEnvironment.sampleFrame(name);
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                // A deliberately limited dashboard palette is not a blank frame.
                // Use spatial contrast for our opaque, flat screens; preserve
                // the existing >32-color guard for every world and donor capture.
                boolean flatDashboard=guiCapture&&!isNativeHubScreen()&&!nativeVaultCapture&&!hunterLifePhoneCapture;
                Set<Integer> colors = new HashSet<>();
                int stride=flatDashboard?2:11;
                int[] minimum=new int[48],maximum=new int[48];
                java.util.Arrays.fill(minimum,255);
                for (int y=0;y<image.getHeight();y+=stride) for(int x=0;x<image.getWidth();x+=stride){
                    int pixel=image.getPixelRGBA(x,y);
                    colors.add(pixel&0xffffff);
                    if(flatDashboard){
                        int luma=(299*(pixel&255)+587*((pixel>>>8)&255)+114*((pixel>>>16)&255))/1000;
                        int cell=Math.min(5,y*6/image.getHeight())*8+Math.min(7,x*8/image.getWidth());
                        minimum[cell]=Math.min(minimum[cell],luma);
                        maximum[cell]=Math.max(maximum[cell],luma);
                    }
                }
                int contrastCells=0,contrastRows=0,contrastColumns=0;
                for(int i=0;i<48;i++)if(maximum[i]-minimum[i]>=48){
                    contrastCells++;contrastRows|=1<<(i/8);contrastColumns|=1<<(i%8);
                }
                int activeRows=Integer.bitCount(contrastRows),activeColumns=Integer.bitCount(contrastColumns);
                // Retain the actual failed framebuffer for debugging instead of
                // losing the only visual evidence when the assertion fails.
                boolean iconFrame=name.equals("system_icon_atlas")||name.equals("system_skill_textures");
                boolean societyFrame=name.startsWith("society_art_");
                if(iconFrame||societyFrame){
                    // Flat-color art deliberately has a small palette. Its own
                    // spatial foreground/background checks below are stricter
                    // than unrelated scene-wide color diversity.
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    LOG.info("Icon fixture dimensions {}x{} sampled colors {}",image.getWidth(),image.getHeight(),colors.size());
                }
                boolean framebufferReady=image.getWidth()>=640&&image.getHeight()>=360
                        &&((iconFrame||societyFrame)?colors.size()>=3:flatDashboard?colors.size()>=5&&contrastCells>=6&&activeRows>=2&&activeColumns>=2:colors.size()>32);
                if(!framebufferReady){
                    LOG.error("Rejected framebuffer {}: dimensions={}x{}, sampledColors={}, sampleStride={}, flatDashboard={}, contrastCells={}, activeRows={}, activeColumns={}, rowMask={}, columnMask={}, gui={}x{}, screen={}",
                            name,image.getWidth(),image.getHeight(),colors.size(),stride,flatDashboard,contrastCells,activeRows,activeColumns,
                            contrastRows,contrastColumns,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight(),
                            mc.screen==null?"none":mc.screen.getClass().getName());
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                }
                check(framebufferReady,"Framebuffer is too small or blank");
                if(name.equals("bone_barrage")||name.equals("gaster_blaster")||name.equals("gaster_beam")){
                    check(name.equals("bone_barrage")?frameCrimsonBone:frameCrimsonBlaster,
                            "Actual cast did not synchronize the saved Crimson palette");
                    if(name.equals("gaster_beam")){
                        int redPixels=0;
                        for(int y=image.getHeight()/8;y<image.getHeight()*7/8;y+=2)
                            for(int x=image.getWidth()/8;x<image.getWidth()*7/8;x+=2){
                                int rgba=image.getPixelRGBA(x,y);
                                int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                                if(r>140&&r>g+40&&r>b+40)redPixels++;
                            }
                        check(redPixels>12,"Rendered Crimson blaster lacks red beam pixels: "+redPixels);
                        LOG.info("Actual Crimson blaster firing frame: {} red pixels",redPixels);
                        passed.add("actual Crimson beam framebuffer contains red pixels");
                    }
                    passed.add("actual "+name+" synchronized Crimson palette");
                }
                if(name.equals("fx_color_reference"))galleryColorProbe.reference(image);
                if (name.startsWith("fx_gallery_")) {
                    // Keep the exact failed framebuffer, not only a stack trace.
                    // This is especially important for shader tone mapping and
                    // late-stage buffer compatibility investigations.
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    check(galleryCounts != null && galleryCounts.core()==4
                                    && galleryCounts.total()==2*galleryQuality.beamQuads(),
                            "Shared renderer did not submit the mandatory cores and expected quality layers");
                    int redPixels=0,cyanPixels=0;
                    int[] redByBand=new int[3],cyanByBand=new int[3];
                    for(int y=image.getHeight()/5;y<image.getHeight()*4/5;y+=2)
                        for(int x=image.getWidth()/5;x<image.getWidth()*4/5;x+=2) {
                            int rgba=image.getPixelRGBA(x,y);
                            int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                            int band=Math.min(2,3*y/image.getHeight());
                            if(r>160 && r>g+55 && r>b+55){redPixels++;redByBand[band]++;}
                            if(b>140 && g>110 && r+45<b && r+45<g){cyanPixels++;cyanByBand[band]++;}
                        }
                    LOG.info("Effect gallery {}: {} quads, red pixels {} bands {}, cyan pixels {} bands {}, camera {}",
                            galleryQuality,galleryCounts.total(),redPixels,java.util.Arrays.toString(redByBand),
                            cyanPixels,java.util.Arrays.toString(cyanByBand),galleryBasis());
                    boolean nativeShaderGallery=shaderEnvironment.usesActiveShaders()
                            &&!name.equals("fx_gallery_shader_disabled");
                    if(nativeShaderGallery){
                        // Require a new localized chromatic response relative to
                        // the same neutral scene; tone mapping can turn a bright
                        // crimson core pink. Never accept unrelated HUD or sky pixels.
                        var measured=galleryColorProbe.measure(image);
                        galleryColorEvidence.put(name,measured);
                        check(measured.get("upper_red")>20&&measured.get("lower_cyan")>20,
                                "Missing localized red/cyan shader effect pixels: "+measured);
                    }else{
                        check(redPixels>20&&cyanPixels>20,
                                "Effect gallery missing red/cyan pixels: red="+redPixels+" cyan="+cyanPixels);
                    }
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                }
                if(name.startsWith("fx_animation_")) {
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    check(animationGalleryProgress>=0 && animationGalleryQuads==17,
                            "Animated renderer did not submit expected charge, ring and trail geometry: "+animationGalleryQuads);
                    check(soulEchoGalleryQuads==4,"Expected two independent tinted soul echoes and optional aura layers: "+soulEchoGalleryQuads);
                    int goldPixels=0;
                    for(int y=image.getHeight()/6;y<image.getHeight()*5/6;y+=2)
                        for(int x=image.getWidth()/6;x<image.getWidth()*5/6;x+=2) {
                            int rgba=image.getPixelRGBA(x,y);
                            int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                            if(r>150&&g>75&&r>b+45&&g>b+20)goldPixels++;
                        }
                    check(goldPixels>8,"Missing warm impact/trail pixels in animated fixture: "+goldPixels);
                    LOG.info("Animated gallery progress {} submitted {} quads and {} warm pixels",
                            animationGalleryProgress,animationGalleryQuads,goldPixels);
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                }
                if(name.equals("gate_gallery_stable")||name.equals("gate_gallery_break")){
                    boolean breaking=name.equals("gate_gallery_break");
                    check(stableGateCounts!=null&&otherGateCounts!=null
                                    &&stableGateCounts.surface()==1&&otherGateCounts.surface()==1
                                    &&stableGateCounts.rim()==1&&otherGateCounts.rim()==1
                                    &&stableGateCounts.rank()==4&&otherGateCounts.rank()==6
                                    &&stableGateCounts.warnings()==0&&otherGateCounts.warnings()==(breaking?2:0)
                                    &&otherGateCounts.extra()==(breaking?0:2),
                            "Gate renderer lost mandatory rank or warning geometry");
                    int red=0,blue=0;
                    for(int y=image.getHeight()/8;y<image.getHeight()*7/8;y+=2)
                        for(int x=image.getWidth()/8;x<image.getWidth()*7/8;x+=2){
                            int rgba=image.getPixelRGBA(x,y);
                            int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                            if(r>100&&r>g+35&&r>b+20)red++;
                            if(b>100&&b>r+40&&b>g+15)blue++;
                        }
                    check(red>25&&blue>25,"Gate gallery missing visible red/blue surfaces: "+red+"/"+blue);
                    LOG.info("Gate gallery {}: standard {}, red {}, red pixels {}, blue pixels {}",
                            breaking?"break":"stable",stableGateCounts,otherGateCounts,red,blue);
                    passed.add(breaking?"Low quality retains dungeon break markers":"stable Red Gate has no break warning");
                }
                if(name.startsWith("gate_gallery_omega_")){
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    boolean breaking=name.equals("gate_gallery_omega_break");
                    boolean stabilizing=name.equals("gate_gallery_omega_stabilizing");
                    check(otherGateCounts!=null&&otherGateCounts.surface()==2&&otherGateCounts.rim()==1
                                    &&otherGateCounts.rank()==1&&otherGateCounts.warnings()==(breaking?2:0)
                                    &&otherGateCounts.extra()==(breaking?10:stabilizing?6:0)
                                    &&stabilizationQuads==(stabilizing?1:0),
                            "Omega lost mandatory emblem, type ring, warning or expected optional detail: "+otherGateCounts);
                    int violet=0;
                    for(int y=image.getHeight()/8;y<image.getHeight()*7/8;y+=2)
                        for(int x=image.getWidth()/8;x<image.getWidth()*7/8;x+=2){
                            int rgba=image.getPixelRGBA(x,y);
                            int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                            if(r>130&&b>150&&r>g+24&&b>g+36)violet++;
                        }
                    check(violet>12,"Omega renderer missing luminous violet pixels: "+violet);
                    LOG.info("Omega gate {}: {} / violet pixels {} / stabilization {}",name,otherGateCounts,violet,stabilizationQuads);
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                    passed.add(breaking?"Omega break retains warnings":stabilizing?"Explicit stabilization overlay renders":"Omega emblem retained at Low quality");
                }
                if(name.equals("gate_gallery_labels")){
                    check(gateLabelLines==4&&otherGateCounts.warnings()==1&&otherGateCounts.rank()==1,
                            "Gate labels missing or obscuring mandatory warning geometry");
                    passed.add("near gate labels render and far labels are culled");
                }
                if(inspectionCapture){
                    var snapshot=((GateInspectionScreen)mc.screen).snapshot();
                    check(snapshot.appearance().rank()==GateAppearance.Rank.OMEGA,
                            "Inspector lost Omega rank");
                    if(name.equals("gate_inspection_break"))
                        check(snapshot.appearance().state()==GateAppearance.State.BREAK
                                &&snapshot.countdownText().equals("Not applicable"),"Inspector retained stale break countdown");
                    else check(snapshot.countdownText().equals("01:59"),"Inspector locally changed reported countdown");
                }
                if(name.startsWith("equipment_gallery_")){
                    int optional=name.endsWith("low")?0:3;
                    check(fireEquipment!=null&&shadowEquipment!=null&&socketEquipment!=null
                                    &&fireEquipment.core()==1&&shadowEquipment.core()==1&&socketEquipment.core()==1
                                    &&fireEquipment.extra()==optional&&shadowEquipment.extra()==optional&&socketEquipment.extra()==optional,
                            "Equipment core or optional geometry budget is wrong");
                    int warm=0,violet=0;
                    for(int y=image.getHeight()/8;y<image.getHeight()*7/8;y+=2)
                        for(int x=image.getWidth()/8;x<image.getWidth()*7/8;x+=2){
                            int rgba=image.getPixelRGBA(x,y),r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                            if(r>145&&r>g+40&&g>b+15)warm++;
                            if(b>130&&r>g+25&&b>g+35)violet++;
                        }
                    check(warm>8&&violet>8,"Missing equipment fire/shadow effect pixels: "+warm+"/"+violet);
                    passed.add(optional==0?"Low equipment ornament cores retained":"Cinematic equipment budget verified");
                }
                if(name.equals("equipment_uv_sweep")){
                    check(materialPlate!=null&&materialPlate.material()==3&&materialPlate.emission()==3
                                    &&unenchantedPlate.material()==3&&unenchantedPlate.emission()==0&&sweepQuads==10,
                            "UV layers or blade sweep fixture failed its geometry contract");
                    passed.add("UV material and emission layers remain independent");
                    passed.add("weapon sweep uses sampled base and tip");
                }
                if(equipmentCapture){
                    var a=((EquipmentPreviewScreen)mc.screen).sample().appearance();
                    check(a.rarity()==EquipmentAppearance.Rarity.LEGENDARY&&a.element()==
                            (name.endsWith("fire")?EquipmentAppearance.Element.FIRE:EquipmentAppearance.Element.SHADOW),
                            "Equipment preview sample mismatch");
                }
                if(name.equals("system_icon_atlas")||name.equals("system_skill_textures")){
                    var screen=(SystemIconSmokeScreen)mc.screen;
                    int expected=name.equals("system_icon_atlas")?25:7;
                    check(screen.count()==expected,"Not all original icon cells submitted");
                    double sx=(double)image.getWidth()/screen.width,sy=(double)image.getHeight()/screen.height;
                    int cells=0;
                    for(var sample:screen.samples()){
                        int white=0,dark=0,total=0;
                        for(int y=(int)(sample.y()*sy);y<(int)((sample.y()+sample.size())*sy);y+=2)
                            for(int x=(int)(sample.x()*sx);x<(int)((sample.x()+sample.size())*sx);x+=2){
                                int rgba=image.getPixelRGBA(x,y);
                                int r=rgba&255,g=rgba>>8&255,b=rgba>>16&255;
                                if(r>210&&g>210&&b>210)white++;
                                if(r<90&&g<90&&b<90)dark++;
                                total++;
                            }
                        if(white>=8&&dark>=8&&white<total*.8&&dark<total)cells++;
                        LOG.info("Icon fixture cell {}/{}: bright {}, dark {}, samples {}",cells,expected,white,dark,total);
                    }
                    if(cells!=expected){
                        // Preserve bounded diagnostic evidence without certifying the failed frame.
                        image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                        LOG.error("Icon fixture framebuffer {}x{}, GUI {}x{}, scale {}/{}; visible cells {}",
                                image.getWidth(),image.getHeight(),screen.width,screen.height,sx,sy,cells);
                    }
                    check(cells==expected,"Original icon framebuffer missing cells: "+cells+"/"+expected);
                    iconCellEvidence.put(name,cells);
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                    passed.add(expected==25?"all 25 icon cells contain visible artwork":"all seven standalone skill textures contain visible artwork");
                }
                if(societyFrame){
                    var gallery=(SlrArtSmokeScreen)mc.screen;
                    double sx=(double)image.getWidth()/gallery.width,sy=(double)image.getHeight()/gallery.height;
                    int matched=0;
                    for(var region:gallery.drawnRegions()){
                        int hits=0;
                        for(var probe:region.probes()){
                            int px=(int)((region.x()+probe.u()*region.w())*sx);
                            int py=(int)((region.y()+probe.v()*region.h())*sy);
                            if(px<0||py<0||px>=image.getWidth()||py>=image.getHeight())continue;
                            int actual=image.getPixelRGBA(px,py),expected=probe.rgb();
                            int delta=Math.max(Math.abs((actual&255)-(expected&255)),
                                    Math.max(Math.abs((actual>>8&255)-(expected>>8&255)),
                                            Math.abs((actual>>16&255)-(expected>>16&255))));
                            int background=Math.max(Math.abs((actual&255)-160),
                                    Math.max(Math.abs((actual>>8&255)-170),Math.abs((actual>>16&255)-184)));
                            if(delta<=24&&background>=20)hits++;
                        }
                        if(hits>=3)matched++;
                        LOG.info("Computer texture fixture: {} matched opaque texel probes out of {}",hits,region.probes().size());
                    }
                    check(gallery.drawnRegions().size()==6&&matched==6,"Missing actual computer texture pixels: "+matched+"/6");
                    societyFrameEvidence.put(name,matched);
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                }
                if(name.equals("native_sls_skills"))nativeSlsWindowEvidence=nativeSlsWindow.captureEvidence();
                image.writeToFile(output.resolve(name + ".png"));
                check(image.getWidth()>=640&&image.getHeight()>=360&&
                        ((iconFrame||societyFrame)?colors.size()>=3:flatDashboard?colors.size()>=5&&contrastCells>=6&&activeRows>=2&&activeColumns>=2:colors.size()>32),
                        "Framebuffer is too small or blank: "+name+" colors="+colors.size()+" contrastCells="+contrastCells
                                +" rows="+activeRows+" columns="+activeColumns);
                Map<String, Object> capture = new LinkedHashMap<>();
                capture.put("filename", name + ".png");
                if(name.startsWith("slr_system_"))capture.put("native_system_routing",
                        systemRouting.captureEvidence(name.substring("slr_system_".length())));
                if(name.startsWith("slr_monarch_"))capture.put("native_monarch_aura",
                        monarchAura.captureEvidence(name.substring("slr_monarch_".length())));
                capture.put("soul_state_marker",captureSource!=null&&FamilyRenderAudit.inFrame(captureSource,"mechanical_soul_state"));
                if(captureSource!=null)capture.put("licensed_creatures",PowerCatalog.get().abilities().get(captureSource).steps().stream()
                        .filter(s->s.type()==PowerCatalog.Operator.SUMMON&&!s.text("model","").isBlank()&&FamilyRenderAudit.inFrame(captureSource,"licensed_creature_"+s.text("model","")))
                        .map(s->s.text("model","")).distinct().toList());
                capture.put("width", image.getWidth());
                capture.put("height", image.getHeight());
                capture.put("sampled_colors", colors.size());
                if(flatDashboard){
                    capture.put("dashboard_contrast_cells",contrastCells);
                    capture.put("dashboard_contrast_rows",activeRows);
                    capture.put("dashboard_contrast_columns",activeColumns);
                }
                capture.put("world_frame", worldFrames);
                capture.put("render_frame", renderedFrames);
                capture.put("gui_hidden",mc.options.hideGui);
                if(!focusedGallery.isEmpty())capture.put("focused_camera_type",mc.options.getCameraType().name());
                if(!monarchForm.isEmpty()){
                    capture.put("monarch_form_mode",monarchForm);capture.put("monarch_form_in_frame",true);
                }
                if(npcMonarchCapture&&!focusedGallery.isEmpty())capture.put("camera_focus_uuid",NativeSocietyMonarchClientProbe.actorId().toString());
                capture.put("construct_kind", captureKind);
                capture.put("construct_age", isNpcBeamCapture(name) ? frameNpcConstructAge : frameConstructAge);
                if(name.startsWith("sanctuary_"))capture.put("sanctuary",SanctuaryClientProbe.captureProof(name));
                capture.put("client_actor_scale",mc.player==null?1:mc.player.getAttributeValue(Attributes.SCALE));
                if(captureSource!=null&&com.huntersandgates.monarch.MonarchTechniques.npcOnly(captureSource))
                    capture.putAll(NativeSocietyMonarchClientProbe.frameEvidence());
                if(frameFormationNodes>0){capture.put("formation_nodes",frameFormationNodes);capture.put("formation_firing_nodes",frameFormationFiring);capture.put("formation_bone_nodes",frameFormationBones);}
                if(frameFieldCells>0){capture.put("field_cells",frameFieldCells);capture.put("active_field_cells",frameFieldActive);capture.put("field_height",frameFieldHeight);}
                if(frameArmamentId!=null){capture.put("armament_controller_uuid",frameArmamentId.toString());capture.put("armament_blades",frameArmamentBlades);capture.put("armament_flying",frameArmamentFlying);capture.put("armament_guards",frameArmamentGuards);}
                if(name.startsWith("native_combat_hud_page")){
                    int page=name.endsWith("1")?1:2;
                    check(nativeCombatDrawn(page),"Native resource or skill page proof does not match captured frame");
                    capture.put("native_skill_page",page);capture.put("native_skill_strips",NativeCombatPresentation.skillFrames());
                    capture.put("native_vital_bars",NativeCombatPresentation.vitalBars());
                    capture.put("native_scoped_font",NativeCombatPresentation.customHudFontUsed());
                    capture.put("native_hud_values",Map.of("hp",NativeCombatPresentation.health(),"max_hp",NativeCombatPresentation.maxHealth(),
                            "mp",NativeCombatPresentation.mana(),"max_mp",NativeCombatPresentation.maxMana()));
                    capture.put("native_state_matches",true);
                    capture.put("native_skill_badges",NativeCombatPresentation.drawnBadges());
                }
                if(directionalCapture(name)){
                    var draw=SansFacingAudit.current(directionalSkull);
                    check(draw.get("muzzle_dot") instanceof Number dot&&dot.doubleValue()>.9999,"Actual captured typed renderer pose is misaligned: "+draw);
                    var ray=(List<?>)draw.get("ray");var actual=new Vec3(((Number)ray.get(0)).doubleValue(),((Number)ray.get(1)).doubleValue(),((Number)ray.get(2)).doubleValue());
                    check(actual.dot(Vec3.directionFromRotation(directionalPitch,directionalYaw))>.9999,"Native cast ray must retain actual player view aim");
                    capture.put("sans_aim",Map.of("scenario",directionalScenario,"yaw",directionalYaw,"pitch",directionalPitch,
                            "target_present",directionalTarget,"skull_uuid",directionalSkull.toString(),"beam_length",frameGalleryBeamLength,
                            "ground_y",mc.player.getY(),"draw",draw));
                }
                if(captureSource!=null&&name.startsWith("firing_")){
                    capture.put("source_ability",captureSource);
                    capture.put("beam_length",frameGalleryBeamLength);
                    capture.put("render_component",frameFormationNodes>0?"formation_firing":PowerCatalog.get().abilities().get(captureSource).family().equals("sans")?"legacy_construct_2":"beam_firing");
                }
                capture.put("viewpoint", captureKind==NATIVE_LOOT_CAPTURE?"test-only close first-person item view; reward unchanged":guiCapture ? "native world settings screen" : appearanceCapture ? "native appearance screen" : inspectionCapture ? "read-only gate inspection fixture" : equipmentCapture ? "equipment sample gallery" : captureKind >= 0 || captureSource!=null || captureKind == NATIVE_TANK_EFFECT_CAPTURE
                        ? "test-only oblique viewport; player aim unchanged" : "normal third-person");
                if(name.startsWith("fx_")||name.startsWith("gate_gallery_")
                        ||name.startsWith("equipment_gallery_")||name.equals("equipment_uv_sweep"))
                    capture.put("viewpoint","test-only "+mc.options.getCameraType().name()+" viewport; actual production world render");
                if(effectGalleryObserver!=null&&(name.startsWith("fx_")||name.startsWith("gate_gallery_"))){
                    var position=mc.gameRenderer.getMainCamera().getPosition();
                    capture.put("viewpoint","test-only independent first-person cosmetic observer; actual production world render; actor state unchanged");
                    capture.put("cosmetic_observer_position",List.of(position.x,position.y,position.z));
                    capture.put("physical_rain_shelter",true);
                }
                if (name.equals("tournament_arena")) {
                    var announcements = nativeCinematicState();
                    var camera=mc.gameRenderer.getMainCamera();
                    var look=camera.getLookVector();
                    double venueDot=Vec3.atBottomCenterOf(NativeTournamentClientProbe.pad()).subtract(camera.getPosition())
                            .normalize().dot(new Vec3(look.x(),look.y(),look.z()));
                    check(arenaGeometryReady() && mc.options.getCameraType() == CameraType.FIRST_PERSON && mc.options.hideGui,
                            "Physical arena capture lost its synchronized geometry or unobstructed camera");
                    check(announcements.clear(), "A native announcement obscures the physical arena capture");
                    check(venueDot>.995,"Physical arena capture must actually face the packet-built venue");
                    capture.put("viewpoint", "supported first-person observation platform outside the actual packet-built arena");
                    capture.put("arena_uuid", NativeTournamentClientProbe.arenaId().toString());
                    capture.put("camera_type", CameraType.FIRST_PERSON.name());
                    capture.put("world_geometry_verified", true);
                    capture.put("venue_center_dot",venueDot);
                    capture.put("announcements_clear", true);
                    capture.put("native_announcement_state", Map.of("active", announcements.active(), "queued", announcements.queued(),
                            "clear_ticks",tick-arenaClearTick,"clear_world_frames",worldFrames-arenaClearWorldFrame));
                }
                capture.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(output.resolve(name + ".png")))));
                if (isNpcBeamCapture(name)) {
                    capture.put("actor", "managed_native_npc");
                    capture.put("construct_uuid", npcBeamId(name).toString());
                    capture.put("charge_ticks", npcBeamChargeTicks());
                    capture.put("beam_length", frameNpcBeamLength);
                }
                if(name.equals("npc_class_mage")){
                    capture.put("actor","managed_native_class_npc");capture.put("native_class","sololeveling:combat_mage");
                    capture.put("caster_entity_uuid",NativeSocietyClientProbe.casterEntityId().toString());
                    capture.put("construct_uuid",NativeSocietyClientProbe.observedConstructId().toString());
                    capture.put("source_ability","fire_1");capture.put("construct_age",frameNpcConstructAge);
                }
                if (captureKind == NATIVE_TANK_EFFECT_CAPTURE) {
                    capture.put("actor", "managed_native_npc");
                    capture.put("effect_uuid", frameNpcWaveId.toString());
                    capture.put("effect_style",PowerEffectEntity.DOME);
                    capture.put("effect_age", frameNpcWaveAge);
                    capture.put("effect_lifetime", frameNpcWaveLifetime);
                    capture.put("effect_radius", frameNpcWaveRadius);
                }
                if (name.equals("npc_squad_heal") || name.equals("npc_squad_defeat")) {
                    capture.put("actor", "managed_native_squad");
                    capture.put("caster_entity_uuid", NativeSquadClientProbe.healerEntityId().toString());
                    capture.put("ally_entity_uuid", NativeSquadClientProbe.allyEntityId().toString());
                    capture.put("target_entity_uuid", NativeSquadClientProbe.targetEntityId().toString());
                    if (name.equals("npc_squad_heal") && clientEntity(NativeSquadClientProbe.allyEntityId())
                            instanceof net.minecraft.world.entity.LivingEntity ally) capture.put("ally_health", ally.getHealth());
                }
                if (captureKind == NATIVE_LOOT_CAPTURE) {
                    capture.put("actor", "native_enemy_loot");
                    capture.put("item_entity_uuid", frameLootId.toString());
                    capture.put("item_id", frameLootItem); capture.put("item_count", frameLootCount);
                    capture.put("client_corpse_absent", true);
                    capture.put("camera_type", mc.options.getCameraType().name());
                    capture.put("item_camera_distance", frameLootCameraDistance);
                    capture.put("item_player_distance", frameLootPlayerDistance);
                    capture.put("item_center_dot", frameLootCenterDot);
                }
                if (name.equals("native_registered_nameplates")) {
                    capture.put("actor", "managed_native_npcs");
                    capture.put("entity_ids", NativePresentationClientProbe.actorIds().stream().map(UUID::toString).toList());
                    capture.put("visible_actor_count", framePresentationActors.size());
                    capture.put("registered_ranks", NativePresentationClientProbe.registeredRanks());
                }
                if (name.equals("gate_access_status")) {
                    check(NativeGateRightsClientProbe.clientStatusVisible(), "Restored gate status is no longer present in connected-client chat");
                    capture.put("actor", "native_gate_command_status");
                    capture.put("gate_uuid", NativeGateRightsClientProbe.gateId().toString());
                    capture.put("status_feedback_received", true);
                    capture.put("client_gate_synced", true);
                }
                if (guiCapture) {
                    if(familyScreenDetails!=null){
                        check(mc.screen==familyCaptureScreen,"Family screen changed during its framebuffer capture");
                        var details=familyScreenDetails.get();check(details!=null&&details.size()<=16,"Unbounded family screen evidence");
                        capture.put("screen_class",mc.screen.getClass().getName());
                        capture.put("source_ability",familyCaptureAbility);
                        capture.put("family_screen",Map.copyOf(details));
                        capture.put("viewpoint","actual production family management screen");
                    } else if (mc.screen instanceof com.huntersandgates.client.settings.IntegrationDiagnosticScreen) {
                        capture.putAll(IntegrationDiagnosticClientProbe.frame(mc));
                    } else if (hunterLifePhoneCapture) {
                        capture.putAll(hunterLifeContacts.frame(name,renderedFrames,worldFrames));
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.HunterClassesScreen screen){
                        verifyClassBrowserBounds();
                        capture.put("screen","hunter_classes");capture.put("selected_role",screen.selectedRole().name());
                        capture.put("creation_draft",screen.isCreationDraft());capture.put("widgets_in_bounds",true);
                        capture.put("native_class",mc.player==null?"creation":NativeHunterAccess.hunterClass(mc.player).toString());
                        capture.put("gui_width",screen.width);capture.put("gui_height",screen.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.ClassAdvancementsScreen screen){
                        for(var widget:widgets(screen.children()))if(widget.visible)check(widget.getX()>=0&&widget.getY()>=0
                                &&widget.getX()+widget.getWidth()<=screen.width&&widget.getY()+widget.getHeight()<=screen.height,
                                "Actual class advancement capture leaves a widget outside the native viewport");
                        capture.put("screen","class_advancements");capture.put("widgets_in_bounds",true);
                        capture.put("creation_draft",mc.level==null);
                        capture.put("apply_enabled",widgets(screen.children()).stream().anyMatch(w->w.visible&&w.active&&w.getMessage().getString().equals("Apply")));
                        capture.put("result_status",screen.resultStatus());capture.put("base_revision",screen.revision());
                        capture.put("candidate_chance",screen.draft().monarchs().candidateChancePerMillion());
                        capture.put("monarch_mode",screen.draft().monarchs().mode().name());
                        capture.put("gui_width",screen.width);capture.put("gui_height",screen.height);capture.put("gui_scale",mc.options.guiScale().get());
                    } else if (mc.screen instanceof PowerSettingsScreen screen) {
                        capture.put("screen", "huntersgates_settings");
                        capture.put("page", screen.page().name());
                        capture.put("creation", screen.isCreationDraft());
                        capture.put("result_status", screen.resultStatus());
                        capture.put("gui_width", screen.width);
                        capture.put("gui_height", screen.height);
                        capture.put("desktop_inspector", screen.hasDesktopInspector());
                        capture.put("dense_rows", screen.usesDenseRows());
                    } else if (mc.screen instanceof CountryScreen screen) {
                        capture.put("screen", "huntersgates_countries");
                        capture.put("page", screen.isCreationDraft() ? "CREATION" : screen.page().name());
                        capture.put("page_index", screen.pageIndex());
                        capture.put("creation", screen.isCreationDraft());
                        capture.put("result_status", screen.resultStatus());
                        capture.put("desktop_directory", screen.hasDesktopDirectory());
                        capture.put("national_dashboard", screen.hasNationalDashboard());
                        capture.put("gui_width", screen.width);
                        capture.put("gui_height", screen.height);
                        if (name.equals("countries_registered_rankings")) {
                            capture.put("country_id", screen.selectedCountryId());
                            capture.put("displayed_registered_rank", "X");
                        }
                    } else if (mc.screen instanceof SocietyScreen screen) {
                        capture.put("screen", "huntersgates_society");
                        capture.put("page", screen.page().name());
                        capture.put("result_status", screen.snapshot().status());
                        capture.put("owner_authorized", screen.snapshot().canEdit());
                        capture.put("rows", screen.snapshot().rows().size());
                        capture.put("desktop_sidebar", screen.hasDesktopSidebar());
                        capture.put("dashboard_metrics", screen.hasDashboardMetrics());
                        capture.put("gui_width", screen.width);
                        capture.put("gui_height", screen.height);
                        if(name.equals("society_tournament_npc_candidates")){
                            check(screen.section()==com.huntersandgates.society.network.SocietyDirectory.Section.ORGANIZER
                                            &&!screen.pending()&&nativeTournamentCandidateVisible(),
                                    "Native NPC candidate capture must show the exact visible owner control");
                            NativeTournamentEnrollmentClientProbe.receivedCandidate(screen.snapshot());
                            capture.putAll(NativeTournamentEnrollmentClientProbe.candidateFrame());
                            capture.put("section",screen.section().name());capture.put("candidate_visible",true);
                        }
                    } else if (mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen review) {
                        capture.put("screen","huntersgates_society_review");
                        capture.put("action",review.getTitle().getString());
                        capture.put("gui_width",review.width);capture.put("gui_height",review.height);
                        if(name.equals("society_tournament_npc_review")){
                            boolean exact=review.reviews(tournamentEnrollmentDirectory,NativeTournamentEnrollmentClientProbe.target(),NativeTournamentEnrollmentClientProbe.LABEL);
                            boolean input=widgets(review.children()).stream().anyMatch(EditBox.class::isInstance);
                            check(exact&&!input&&!tournamentEnrollmentDirectory.pending(),"NPC review capture must retain the unchanged selected owner action without an input box");
                            capture.putAll(NativeTournamentEnrollmentClientProbe.candidateFrame());
                            capture.put("section",tournamentEnrollmentDirectory.section().name());
                            capture.put("review_matches",exact);capture.put("input_present",input);
                        }
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.PlayerAcademyScreen academy){
                        capture.put("screen","huntersgates_player_academy");capture.put("ready",academy.ready());
                        capture.put("certificates",academy.showingCertificates());capture.put("certificate_count",academy.certificateCount());
                        capture.put("enrolled",academy.enrolled());capture.put("progress",academy.progress());
                        capture.put("required",academy.required());capture.put("can_exam",academy.canExam());
                        capture.put("snapshot_day",academy.snapshotDay());
                        capture.put("non_pausing",!academy.isPauseScreen());
                        capture.put("gui_width",academy.width);capture.put("gui_height",academy.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.ServiceRecordScreen service){
                        capture.put("screen","huntersgates_service_record");capture.put("record_id",service.recordId());
                        capture.put("record_kind",service.recordKind());capture.put("snapshot_day",service.snapshotDay());
                        capture.put("actions",service.showingActions());capture.put("offered_actions",service.offeredActions());
                        capture.put("ready",service.ready());capture.put("contract_status",service.contractStatus());
                        capture.put("contract_ends",service.contractEnds());capture.put("contract_retainer",service.contractRetainer());
                        capture.put("quote_gold",service.quoteGold());capture.put("quote_days",service.quoteDays());
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.MarketInspectionScreen inspection){
                        capture.put("screen","huntersgates_market_inspection");
                        capture.put("comparison",inspection.showingComparison());capture.put("comparison_count",inspection.comparisonCount());
                        capture.put("item_type",inspection.itemType());capture.put("damage",inspection.damage());capture.put("reserve",inspection.reserve());
                        capture.put("selected_lot",inspection.selectedLotId());capture.put("comparison_lot",inspection.comparisonLotId());
                        capture.put("comparison_type",inspection.comparisonItemType());capture.put("comparison_damage",inspection.comparisonDamage());
                        capture.put("comparison_reserve",inspection.comparisonReserve());capture.put("side_by_side",inspection.showingSideBySide());
                        capture.put("gui_width",inspection.width);capture.put("gui_height",inspection.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.SocietyOverviewScreen dashboard){
                        capture.put("screen","huntersgates_society_dashboard");
                        capture.put("notices",dashboard.showingNotices());capture.put("core_records",dashboard.hasCoreRecords());
                        capture.put("society_day",dashboard.snapshotDay());capture.put("notice_count",dashboard.noticeCount());
                        capture.put("gui_width",dashboard.width);capture.put("gui_height",dashboard.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations){
                        capture.put("screen","huntersgates_incident_live_operations");
                        capture.put("details",operations.showingDetails());capture.put("terrain_samples",operations.sampleCount());
                        capture.put("physical_responders",operations.responderCount());capture.put("on_map_responders",operations.onMapResponderCount());
                        capture.put("dispatch_status",operations.dispatchStatus());
                        capture.put("assigned_hunters",operations.assignedCount());capture.put("sampled_tick",operations.sampledTick());
                        capture.put("confirming_dispatch",operations.confirmingDispatch());capture.put("confirming_recall",operations.confirmingRecall());
                        capture.put("hunter_picker",operations.showingHunterPicker());
                        capture.put("command_feedback",operations.commandFeedbackState());
                        capture.put("picker_candidates",operations.pickerCandidateCount());
                        capture.put("picker_visible_rows",operations.pickerVisibleRows());
                        capture.put("picker_first_index",operations.pickerFirstIndex());
                        capture.put("picker_selected_index",operations.pickerSelectedIndex());
                        capture.put("picker_page",operations.pickerPageIndex());
                        capture.put("picker_pages",operations.pickerPageCount());
                        capture.put("picker_selected",operations.pickerHasSelection());
                        capture.put("picker_request_available",operations.pickerCanRequest());
                        capture.put("withdrawn_hunters",operations.withdrawnCount());
                        capture.put("gui_width",operations.width);capture.put("gui_height",operations.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.IncidentCommandScreen command){
                        capture.put("screen","huntersgates_incident_command");
                        capture.put("regional_map",command.showingRegionalMap());capture.put("witness_map",command.showingWitnessMap());
                        capture.put("report",command.showingReport());capture.put("incident_count",command.incidentCount());
                        capture.put("witnessed_markers",command.witnessedMarkerCount());capture.put("society_day",command.snapshotDay());
                        capture.put("gui_width",command.width);capture.put("gui_height",command.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen detail){
                        capture.put("screen","huntersgates_society_details");
                        capture.put("detail",detail.getTitle().getString());capture.put("witness_map",detail.showingMap());
                        capture.put("native_portrait",detail.portraitAvailable());capture.put("portrait_profile",detail.portraitProfileId());
                        capture.put("portrait_entity",detail.portraitEntityId());capture.put("portrait_skin",detail.portraitSkinKey());
                        capture.put("gui_width",detail.width);capture.put("gui_height",detail.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.TournamentBracketScreen bracket){
                        capture.put("screen","huntersgates_tournament_bracket");capture.put("drawn_bracket",bracket.showingBracket());
                        capture.put("gui_width",bracket.width);capture.put("gui_height",bracket.height);
                        if(name.equals("society_tournament_npc_receipt")){
                            check(bracket.displays(NativeTournamentEnrollmentClientProbe.eventId())&&!bracket.showingBracket(),
                                    "Native NPC receipt must retain the actual selected undrawn event");
                            capture.putAll(NativeTournamentEnrollmentClientProbe.receiptFrame());
                        }
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.GuildAdministrationScreen guild){
                        capture.put("screen","huntersgates_guild_administration");capture.put("guild_id",guild.guildId());
                        capture.put("tab",guild.activeTab());capture.put("ready",guild.ready());
                        capture.put("treasury",guild.treasury());capture.put("native_roster",guild.nativeRoster());
                        capture.put("member_target",guild.selectedMemberTarget());capture.put("member_grade",guild.selectedMemberGrade());
                        capture.put("non_pausing",!guild.isPauseScreen());
                        capture.put("gui_width",guild.width);capture.put("gui_height",guild.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.GuildManagementScreen guild){
                        capture.put("screen","huntersgates_guild_management");
                        capture.put("gui_width",guild.width);capture.put("gui_height",guild.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.AcademyScreen academy){
                        capture.put("screen","huntersgates_academy");capture.put("instructors",academy.showingInstructors());
                        capture.put("gui_width",academy.width);capture.put("gui_height",academy.height);
                    } else if(mc.screen instanceof com.huntersandgates.client.settings.NewsArticleScreen article){
                        capture.put("screen","huntersgates_news_article");
                        capture.put("gui_width",article.width);capture.put("gui_height",article.height);
                    } else if (mc.screen instanceof HistoryArchiveScreen archive) {
                        var view = archive.snapshot();
                        capture.put("screen", "huntersgates_history");
                        capture.put("page", view.page());
                        capture.put("filter", view.filter().name());
                        capture.put("status", view.status().name());
                        capture.put("total", view.total());
                        capture.put("ceiling", view.ceiling());
                        capture.put("rows", view.rows().size());
                        capture.put("gui_width", archive.width);
                        capture.put("gui_height", archive.height);
                    } else if (mc.screen instanceof PhoneScreen phone) {
                        capture.put("screen", "huntersgates_phone");
                        capture.put("page", phone.activeTab());
                        capture.put("gui_width",phone.width);capture.put("gui_height",phone.height);
                        capture.put("gui_scale",mc.options.guiScale().get());
                        capture.put("non_pausing",!phone.isPauseScreen());
                        capture.put("civic_ready",phone.civicLayoutReady());capture.put("desktop_phone",phone.civicDesktopLayout());
                        capture.put("selected_tab_highlight",phone.selectedTabHighlighted());capture.put("visible_line_capacity",phone.visibleLineCapacity());
                        capture.put("civic_font_loaded",com.huntersandgates.client.settings.CivicTypography.loaded("inter"));
                    } else if(mc.screen instanceof com.huntersandgates.client.PhoneMapScreen map){
                        capture.put("screen","huntersgates_phone_regional_map");capture.put("site_count",map.siteCount());
                        capture.put("selected_site",map.selectedSite());capture.put("civic_ready",map.civicLayoutReady());
                        capture.put("civic_font_loaded",com.huntersandgates.client.settings.CivicTypography.loaded("inter"));
                        capture.put("non_pausing",!map.isPauseScreen());capture.put("gui_scale",mc.options.guiScale().get());
                        capture.put("gui_width",map.width);capture.put("gui_height",map.height);
                    } else if(phoneScreen("PhoneFinanceScreen")||phoneScreen("PhoneTransactionScreen")){
                        capture.put("screen","huntersgates_phone");
                        capture.put("page",phoneScreen("PhoneFinanceScreen")?"PAYMENTS":"CONFIRM");
                        capture.put("gui_width",mc.screen.width);capture.put("gui_height",mc.screen.height);
                    } else if (mc.screen instanceof HunterTabletScreen tablet) {
                        capture.put("screen", "huntersgates_tablet");
                        capture.put("page", "HOME");
                        capture.put("desktop_apps", tablet.hasDesktopApps());
                        capture.put("framed_app_grid", tablet.hasFramedAppGrid());
                        capture.put("home_records_loaded", tablet.hasLiveHomeRecords());
                        capture.put("compact_identity_strip", tablet.hasCompactIdentityStrip());
                        capture.put("public_report_count", tablet.publicReportCount());
                        capture.put("gui_width", tablet.width);
                        capture.put("gui_height", tablet.height);
                    } else if(nativeVaultCapture){
                        check(SanctuaryClientProbe.vaultCaptureReady(name),"Native vault capture lost its exact synchronized screen and original");
                        capture.put("screen","huntersgates_sanctuary_vault");
                        capture.put("gui_width",mc.screen.width);capture.put("gui_height",mc.screen.height);
                    } else if(mc.screen instanceof EquippedAbilitiesScreen){
                        check(name.startsWith("native_equipped_slots_page"),"Unexpected native equipped menu capture");
                        int page=name.endsWith("1")?1:2;
                        check(nativeSkillMenuPage(page)&&NativeCombatPresentation.usesCivicFont(mc.screen),"Native equipped page or scoped font missing");
                        capture.put("screen","sololeveling_equipped_abilities");capture.put("native_skill_page",page);
                        capture.put("native_scoped_font",true);capture.put("native_menu_instance",true);
                        capture.put("gui_width",mc.screen.width);capture.put("gui_height",mc.screen.height);
                    } else {
                        check(isNativeHubScreen(),"Unsupported native screen cannot supply Hunter Society evidence");
                        capture.put("screen", "hunter_society_hub");
                        capture.put("page", NativePresentationClientProbe.currentNativeTab());
                        capture.put("registered_ranks", NativePresentationClientProbe.registeredRanks());
                        capture.put("native_frame_drawn", NativeTabletShell.hasRenderedFrame(mc.screen));
                        capture.put("native_theme_surfaces", NativeTabletShell.themedSurfaceCount(mc.screen));
                        capture.put("native_theme_labels", NativeTabletShell.themedLabelCount(mc.screen));
                        capture.put("native_frame_scale", NativeTabletShell.framed(mc.screen)?NativeTabletShell.viewport(mc.screen).scale():1d);
                        capture.put("gui_width", mc.screen.width);
                        capture.put("gui_height", mc.screen.height);
                    }
                }
                if (NativeIntelligenceClientProbe.SCREENSHOT.equals(name))
                    capture.put("native_intelligence",NativeIntelligenceClientProbe.captureEvidence());
                screenshots.put(name, Map.copyOf(capture));
            }
            if(diagnostic!=null)diagnostic.captured=true;
            var shortBeam=activeShortBeamObservation;
            if(shortBeam!=null&&name.equals("firing_"+shortBeam.source))
                restoreShortBeamObservation("original_firing_capture_saved");
            // Arm the second frame immediately rather than spending several game ticks
            // advancing the scripted steps while a short beam is already firing.
            if(captureSource!=null&&name.equals("family_"+captureSource)){
                String source=captureSource;
                var skill=PowerCatalog.get().abilities().get(source);
                var beam=skill.steps().stream().filter(s->s.type()==PowerCatalog.Operator.BEAM).findFirst();
                if(beam.isPresent()){
                    beginCapture("firing_"+source,skill.family().equals("sans")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM);
                    captureSource=source;captureMinimumAge=beam.get().integer("charge_ticks",16);
                    return;
                }
            }
            captureName = null;
            familyCaptureScreen=null;familyScreenDetails=null;familyScreenReady=null;familyCaptureAbility=null;
            captureSource = null;
            restoreLootCamera();
        } catch (Throwable error) { fail(error); }
        } finally { if(diagnostic!=null)diagnostic.frameEnded(); }
    }

    private void restoreLootCamera() {
        if (cameraBeforeLootCapture != null) {
            mc.options.setCameraType(cameraBeforeLootCapture);
            cameraBeforeLootCapture = null;
        }
    }

    private synchronized void effectGalleryEvidence(String key,Object value){
        var copy=new LinkedHashMap<>(effectGalleryEvidence);copy.put(key,value);effectGalleryEvidence=Map.copyOf(copy);
    }

    private void prepareEquipmentGallery(){
        check(cameraBeforeEquipmentGallery==null&&equipmentGallery<0&&mc.options.getCameraType()!=null,
                "Equipment gallery must retain its own live camera snapshot");
        // The earlier cosmetic observer has already restored and released its
        // snapshot. Equipment owns a separate snapshot for its later captures.
        cameraBeforeEquipmentGallery=mc.options.getCameraType();hudBeforeEquipmentGallery=mc.options.hideGui;
        qualityBeforeEquipmentGallery=ClientVisualSettings.quality();
        equipmentGalleryEvidence=Map.of("original_camera_type",cameraBeforeEquipmentGallery.name(),
                "original_hide_gui",hudBeforeEquipmentGallery,"original_quality",qualityBeforeEquipmentGallery.name(),
                "scope","independent equipment gallery camera, HUD and visual-quality restoration");
        equipmentGallery=0;
    }

    private void restoreEquipmentGallery(){
        equipmentGallery=-1;
        if(cameraBeforeEquipmentGallery==null)return;
        mc.options.setCameraType(cameraBeforeEquipmentGallery);mc.options.hideGui=hudBeforeEquipmentGallery;
        check(ClientVisualSettings.set(qualityBeforeEquipmentGallery),"Could not restore original equipment gallery quality");
        check(mc.options.getCameraType()==cameraBeforeEquipmentGallery&&mc.options.hideGui==hudBeforeEquipmentGallery
                &&ClientVisualSettings.quality()==qualityBeforeEquipmentGallery,"Equipment gallery state did not restore exactly");
        var restored=new LinkedHashMap<>(equipmentGalleryEvidence);
        restored.put("client_state_restored",true);restored.put("restored_camera_type",mc.options.getCameraType().name());
        restored.put("restored_hide_gui",mc.options.hideGui);restored.put("restored_quality",ClientVisualSettings.quality().name());
        equipmentGalleryEvidence=Map.copyOf(restored);
        cameraBeforeEquipmentGallery=null;qualityBeforeEquipmentGallery=null;
    }

    /** A physical, reversible shelter for cosmetic samples, not a weather/effect override. */
    private void prepareEffectGalleryBackdrop(ServerPlayer player){
        check(player.server.isSameThread()&&WORLD.equals(player.server.getWorldData().getLevelName())
                &&effectGalleryLevel==null,"Cosmetic shelter belongs only to the disposable test world");
        resetPosition(player);
        var level=player.serverLevel();
        var placed=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        // Keep the original gray wall 6.5 blocks ahead of the observer. Glass
        // stops native precipitation while retaining skylight and live weather.
        for(int x=-10;x<=10;x++)for(int y=81;y<=91;y++)
            placed.put(new BlockPos(x,y,-1),Blocks.GRAY_CONCRETE.defaultBlockState());
        for(int x=-10;x<=10;x++)for(int z=-15;z<=-1;z++)
            placed.put(new BlockPos(x,91,z),Blocks.GLASS.defaultBlockState());
        var original=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(var pos:placed.keySet()){
            check(level.hasChunkAt(pos)&&level.getBlockEntity(pos)==null,
                    "Cosmetic shelter must not replace an unloaded block or block entity: "+pos);
            original.put(pos,level.getBlockState(pos));
        }
        for(int x=-3;x<=3;x++)for(int y=81;y<=86;y++)for(int z=-9;z<=-2;z++)
            check(level.getBlockState(new BlockPos(x,y,z)).isAir(),"Cosmetic observer volume is not empty");
        effectGalleryOriginalBlocks=Map.copyOf(original);effectGalleryPlacedBlocks=Map.copyOf(placed);
        effectGalleryLevel=level;
        effectGalleryEvidence("scope","reversible cosmetic-only camera and physical shelter experiment; qualification pending");
        effectGalleryEvidence("historical_cyan_particle_owner","unknown in retained dda87f8b artifact; no native Aura, particle or status state cleared");
        effectGalleryEvidence("weather_or_native_effect_state_modified",false);
        effectGalleryEvidence("blocks_snapshotted",original.size());
        effectGalleryEvidence("game_time_before",level.getGameTime());
        effectGalleryEvidence("raining_before",level.isRaining());
        for(var entry:placed.entrySet())level.setBlockAndUpdate(entry.getKey(),entry.getValue());
        effectGalleryEvidence("shelter_prepared",true);
    }

    /** Read-only attribution aids; missing private diagnostics never alter particle rendering. */
    private Map<String,Object> cosmeticActorObservation(){
        var result=new LinkedHashMap<String,Object>();
        result.put("owner_uuid",mc.player.getUUID().toString());
        result.put("active_effects",mc.player.getActiveEffects().stream().limit(32).map(effect->Map.of(
                "effect",net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value()).toString(),
                "remaining_native_ticks",effect.getDuration(),"amplifier",effect.getAmplifier())).toList());
        if(SlrAuraClientProbe.requested())result.put("native_aura_visible",auraTrial.visible());
        try{
            var field=net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles");field.setAccessible(true);
            Object raw=field.get(mc.particleEngine);
            if(raw instanceof Map<?,?> buckets){
                var nearby=new LinkedHashMap<String,Integer>();var auraOwners=new HashSet<String>();
                int visited=0,unlisted=0;boolean truncated=false;
                outer:for(Object value:buckets.values())if(value instanceof Iterable<?> particles)for(Object object:particles){
                    if(visited++>=4096){truncated=true;break outer;}
                    if(!(object instanceof net.minecraft.client.particle.Particle particle)
                            ||particle.getBoundingBox().getCenter().distanceToSqr(mc.player.getEyePosition())>16)continue;
                    String type=particle.getClass().getName();
                    if(nearby.containsKey(type)||nearby.size()<24)nearby.merge(type,1,Integer::sum);else unlisted++;
                    if(type.equals("net.slraura.client.particle.BlueSmokeParticle")&&auraOwners.size()<8){
                        var owner=particle.getClass().getDeclaredField("followId");owner.setAccessible(true);
                        auraOwners.add(String.valueOf(owner.get(particle)));
                    }
                }
                result.put("near_actor_particle_classes",Map.copyOf(nearby));
                result.put("observed_native_aura_follow_owners",auraOwners.stream().sorted().toList());
                result.put("particle_scan_truncated",truncated);result.put("unlisted_particle_types_count",unlisted);
            }
        }catch(ReflectiveOperationException|RuntimeException unavailable){
            result.put("particle_attribution_unavailable",unavailable.toString());
        }
        return Map.copyOf(result);
    }

    private void prepareEffectGalleryObserver(){
        check(mc.player!=null&&mc.level!=null&&effectGalleryObserver==null,"Cosmetic observer fixture is not ready");
        effectGalleryEvidence("actor_before",cosmeticActorObservation());
        cameraBeforeEffectGallery=mc.options.getCameraType();hudBeforeEffectGallery=mc.options.hideGui;
        cameraEntityBeforeEffectGallery=mc.getCameraEntity();qualityBeforeEffectGallery=ClientVisualSettings.quality();
        check(cameraEntityBeforeEffectGallery!=null,"Cosmetic fixture must retain its actual previous camera entity");
        // This marker is never added to a level or ticked. Only the cosmetic
        // viewpoint changes; the real player's native effects/physics continue.
        var observer=EntityType.ARMOR_STAND.create(mc.level);
        check(observer!=null,"Cannot create the unregistered cosmetic camera marker");
        observer.moveTo(.5,mc.player.getEyeY()-observer.getEyeHeight(),-7.5,0,0);
        effectGalleryObserver=observer;mc.setCameraEntity(observer);
        mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
        mc.gui.getChat().clearMessages(false);
        effectGalleryEvidence("observer_kind","unregistered unticked client camera marker, eight blocks behind the real actor");
        effectGalleryEvidence("original_camera_uuid",cameraEntityBeforeEffectGallery.getUUID().toString());
        effectGalleryEvidence("original_camera_type",cameraBeforeEffectGallery.name());
        effectGalleryEvidence("original_hide_gui",hudBeforeEffectGallery);
        effectGalleryEvidence("original_quality",qualityBeforeEffectGallery.name());
    }

    private void restoreEffectGalleryClient(){
        galleryQuality=null;animationGalleryProgress=-1;gateGallery=-1;
        if(cameraBeforeEffectGallery==null)return;
        mc.setCameraEntity(cameraEntityBeforeEffectGallery);
        mc.options.setCameraType(cameraBeforeEffectGallery);mc.options.hideGui=hudBeforeEffectGallery;
        check(ClientVisualSettings.set(qualityBeforeEffectGallery),"Could not restore original cosmetic fixture quality");
        check(mc.getCameraEntity()==cameraEntityBeforeEffectGallery
                &&mc.options.getCameraType()==cameraBeforeEffectGallery&&mc.options.hideGui==hudBeforeEffectGallery
                &&ClientVisualSettings.quality()==qualityBeforeEffectGallery,"Cosmetic client state did not restore exactly");
        effectGalleryObserver=null;cameraBeforeEffectGallery=null;cameraEntityBeforeEffectGallery=null;qualityBeforeEffectGallery=null;
        effectGalleryEvidence("client_state_restored",true);
        if(mc.player!=null)effectGalleryEvidence("actor_after",cosmeticActorObservation());
    }

    private void restoreEffectGalleryBlocks(){
        var level=effectGalleryLevel;if(level==null)return;
        check(level.getServer().isSameThread(),"Cosmetic blocks must restore on their owning server thread");
        for(var entry:effectGalleryOriginalBlocks.entrySet()){
            var current=level.getBlockState(entry.getKey());
            check(current.equals(entry.getValue())||current.equals(effectGalleryPlacedBlocks.get(entry.getKey())),
                    "Cosmetic shelter restoration would overwrite another owner's block: "+entry.getKey());
        }
        for(var entry:effectGalleryOriginalBlocks.entrySet())level.setBlockAndUpdate(entry.getKey(),entry.getValue());
        check(effectGalleryOriginalBlocks.entrySet().stream().allMatch(entry->level.getBlockState(entry.getKey()).equals(entry.getValue())),
                "Cosmetic shelter did not restore every original block");
        effectGalleryEvidence("blocks_restored",true);effectGalleryEvidence("game_time_after",level.getGameTime());
        effectGalleryEvidence("raining_after",level.isRaining());effectGalleryLevel=null;
    }

    private void cleanupEffectGalleryAfterFailure(Throwable primary){
        try{restoreEffectGalleryClient();}catch(Throwable error){primary.addSuppressed(error);}
        var server=mc.getSingleplayerServer();
        if(server==null||effectGalleryLevel==null)return;
        try{server.submit(this::restoreEffectGalleryBlocks).get(5,java.util.concurrent.TimeUnit.SECONDS);}
        catch(Throwable error){primary.addSuppressed(error);effectGalleryEvidence("restoration_error",error.toString());}
    }

    private void captureArmedFamilyFrames()throws Exception{
        if(finished||mc.level==null||mc.player==null||mc.screen!=null||mc.getOverlay()!=null)return;
        for(var entry:List.copyOf(armedFamilyFrames.entrySet())){
            var request=entry.getValue();if(!request.ready().getAsBoolean())continue;
            Files.createDirectories(output);String name=entry.getKey();
            try(NativeImage image=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
                var colors=new HashSet<Integer>();for(int y=0;y<image.getHeight();y+=11)for(int x=0;x<image.getWidth();x+=11)colors.add(image.getPixelRGBA(x,y));
                check(image.getWidth()>=640&&image.getHeight()>=360&&colors.size()>32,"Short production phase framebuffer is blank or too small");
                image.writeToFile(output.resolve(name+".png"));var capture=new LinkedHashMap<String,Object>();
                capture.put("filename",name+".png");capture.put("width",image.getWidth());capture.put("height",image.getHeight());capture.put("sampled_colors",colors.size());
                capture.put("world_frame",worldFrames);capture.put("source_ability",request.source());capture.put("construct_kind",-1);capture.put("construct_age",0);
                capture.put("viewpoint","test-only "+mc.options.getCameraType().name()+" viewport; actual production world render");
                capture.put("close_caster_view",request.casterView());
                capture.put("sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(output.resolve(name+".png")))));
                var details=request.details().get();check(details!=null&&details.size()<=16,"Unbounded short-phase metadata");capture.put("family_phase",Map.copyOf(details));
                screenshots.put(name,Map.copyOf(capture));armedFamilyFrames.remove(name);
            }
        }
    }

    private void captureRejected(CaptureBlocker blocker) {
        var diagnostic=captureDiagnostics.get(captureName);
        if(diagnostic!=null)diagnostic.reject(blocker);
    }

    private enum CaptureBlocker {
        GUI_SCREEN,GUI_SETTLING,WORLD_ABSENT,SCREEN_OPEN,WORLD_SETTLING,NATIVE_ANNOUNCEMENT,
        KIND_NOT_VISIBLE,CAMERA_NOT_APPLIED,SOURCE_NOT_DRAWN,
        TRANSFORMATION_NOT_SYNCED,SUMMON_NOT_VISIBLE,CONSTRUCT_TOO_YOUNG,
        NPC_BEAM_NOT_FIRING,NPC_WAVE_NOT_READY,NAMEPLATES_NOT_READY,NATIVE_LOOT_NOT_READY,
        DIRECTIONAL_POSE_NOT_READY,DIRECTIONAL_PHASE_NOT_READY,MONSTER_NOT_READY,FAMILY_CONDITION,
        FORMATION_NODE_COUNT,FORMATION_FIRING_COUNT
    }

    private void beginShortBeamObservation(PowerCatalog.Ability skill){
        var beam=skill.steps().stream().filter(step->step.type()==PowerCatalog.Operator.BEAM
                &&step.text("mode","").equals("sequential")&&step.integer("node_count",0)>1).findFirst();
        if(beam.isEmpty())return;
        int nodes=beam.get().integer("node_count",0);
        int overlap=beam.get().integer("duration_ticks",20)-(nodes-1)*beam.get().integer("firing_gap",2);
        if(overlap<=0||overlap>4)return;
        check(activeShortBeamObservation==null&&shortBeamObservations.size()<8
                &&!shortBeamObservations.containsKey(skill.id()),"Short beam observation must be bounded and non-overlapping");
        var observation=new ShortBeamObservation(skill.id(),skill.family(),mc.player.getUUID(),nodes,overlap,
                mc.options.framerateLimit().get());
        shortBeamObservations.put(skill.id(),observation);activeShortBeamObservation=observation;
        // Scheduling experiment only: the original native phase, simulation,
        // renderer and same-frame node/pixel acceptance predicates stay intact.
        mc.options.framerateLimit().set(SHORT_BEAM_FRAME_CAP);
        observation.appliedCap=mc.options.framerateLimit().get();
        check(observation.appliedCap==SHORT_BEAM_FRAME_CAP,"Short beam frame-cap experiment did not apply");
    }

    private void expireShortBeamObservation(){
        var observation=activeShortBeamObservation;
        if(observation!=null&&System.nanoTime()-observation.started>=SHORT_BEAM_OBSERVATION_NS)
            restoreShortBeamObservation("bounded_observation_deadline; original capture remains required");
    }

    private void observeShortBeamClient(String layer){
        var observation=activeShortBeamObservation;
        if(observation==null||mc.level==null)return;
        var formations=new ArrayList<PowerFormationEntity>();
        for(var entity:mc.level.entitiesForRendering())if(entity instanceof PowerFormationEntity formation
                &&!formation.isRemoved()&&formation.sourceAbility().equals(observation.source)){
            formations.add(formation);if(formations.size()==4)break;
        }
        observation.observe(layer,formations,mc.level.getGameTime(),layer.equals("rendered"));
    }

    private void restoreShortBeamObservation(String reason){
        var observation=activeShortBeamObservation;if(observation==null)return;
        activeShortBeamObservation=null;
        try{mc.options.framerateLimit().set(observation.originalCap);}
        finally{observation.close(reason,mc.options.framerateLimit().get());}
        check(mc.options.framerateLimit().get()==observation.originalCap,"Short beam experiment did not restore its actual original frame cap");
    }

    /** Per-source, per-instance snapshots; no fabricated/cached frame can satisfy acceptance. */
    private static final class ShortBeamObservation {
        private static final int MAX_OBSERVATIONS=4096,MAX_PHASES=96;
        private final String source,family;
        private final UUID owner;
        private final int nodes,overlap,originalCap;
        private final long started=System.nanoTime();
        private final Map<String,PhaseSamples> layers=new LinkedHashMap<>();
        private int appliedCap,restoredCap,deferredProgressReports;
        private long stopped;
        private String stopReason="active";
        private ShortBeamObservation(String source,String family,UUID owner,int nodes,int overlap,int originalCap){
            this.source=source;this.family=family;this.owner=owner;this.nodes=nodes;this.overlap=overlap;this.originalCap=originalCap;
            for(String layer:List.of("server","client_sync","rendered"))layers.put(layer,new PhaseSamples());
        }
        private synchronized void observe(String layer,List<PowerFormationEntity> entities,long gameTime,boolean actualRender){
            if(stopped!=0||System.nanoTime()-started>=SHORT_BEAM_OBSERVATION_NS)return;
            var samples=layers.get(layer);if(samples.observations>=MAX_OBSERVATIONS){samples.saturated=true;return;}
            samples.observations++;samples.maximumMatchingInstances=Math.max(samples.maximumMatchingInstances,entities.size());
            if(entities.isEmpty()){samples.absent++;return;}
            // Multiple instances must not be merged into a fictitious 8/8 frame.
            if(entities.size()!=1||entities.getFirst().visualOwner().filter(owner::equals).isEmpty()){
                samples.ambiguous++;return;
            }
            var formation=entities.getFirst();var nativeNodes=formation.visualNodes();
            var ages=nativeNodes.stream().limit(PowerFormationEntity.MAX_NODES).map(PowerFormationEntity.Node::age).toList();
            int enabled=(int)nativeNodes.stream().filter(PowerFormationEntity.Node::enabled).count();
            int firing=formation.firingNodes();
            boolean drawn=actualRender&&FamilyRenderAudit.inFrame(source,family,"formation_nodes_"+enabled)
                    &&firing>0&&FamilyRenderAudit.inFrame(source,family,"formation_firing_"+firing);
            samples.maximumEnabled=Math.max(samples.maximumEnabled,enabled);samples.maximumFiring=Math.max(samples.maximumFiring,firing);
            if(enabled==nodes&&firing==nodes&&(!actualRender||drawn))samples.allFiring++;
            String id=formation.getUUID().toString();if(samples.instances.size()<4)samples.instances.add(id);
            String signature=id+":"+ages+":"+enabled+":"+firing+":"+drawn;
            if(signature.equals(samples.lastSignature))return;samples.lastSignature=signature;
            if(samples.phases.size()>=MAX_PHASES){samples.saturated=true;return;}
            samples.phases.add(Map.of("formation_uuid",id,"level_game_time",gameTime,
                    "elapsed_ms",(System.nanoTime()-started)/1_000_000L,"entity_tick",formation.tickCount,
                    "node_ages",ages,"enabled_nodes",enabled,"firing_nodes",firing,"actual_source_drawn",drawn));
        }
        private synchronized void deferProgressReport(){deferredProgressReports++;}
        private synchronized void close(String reason,int cap){stopped=System.nanoTime();stopReason=reason;restoredCap=cap;}
        private synchronized Map<String,Object> snapshot(){
            var result=new LinkedHashMap<String,Object>();
            result.put("scope","bounded 60 FPS and running-report deferral scheduling experiment; no cure or acceptance inferred from diagnostics");
            result.put("source_ability",source);result.put("owner_uuid",owner.toString());
            result.put("required_simultaneous_nodes",nodes);result.put("native_overlap_ticks",overlap);
            result.put("original_frame_cap",originalCap);result.put("applied_frame_cap",appliedCap);
            result.put("deadline_ms",SHORT_BEAM_OBSERVATION_NS/1_000_000L);
            result.put("stopped",stopped!=0);result.put("stop_reason",stopReason);
            result.put("elapsed_ms",((stopped==0?System.nanoTime():stopped)-started)/1_000_000L);
            result.put("restored_frame_cap",restoredCap);result.put("original_cap_restored",stopped!=0&&restoredCap==originalCap);
            result.put("native_clock_phase_physics_modified",false);
            result.put("deferred_running_progress_reports",deferredProgressReports);
            result.put("client_sampling","native synchronized state sampled after client ticks and actual entity rendering; not a packet-interception claim");
            var rows=new LinkedHashMap<String,Object>();layers.forEach((name,samples)->rows.put(name,samples.snapshot()));
            result.put("layers",rows);return result;
        }
        private static final class PhaseSamples {
            private int observations,absent,ambiguous,maximumMatchingInstances,maximumEnabled,maximumFiring,allFiring;
            private boolean saturated;
            private String lastSignature="";
            private final Set<String> instances=new HashSet<>();
            private final List<Map<String,Object>> phases=new ArrayList<>();
            private Map<String,Object> snapshot(){
                var result=new LinkedHashMap<String,Object>();result.put("observations",observations);
                result.put("absent_observations",absent);result.put("ambiguous_observations",ambiguous);
                result.put("maximum_matching_instances",maximumMatchingInstances);
                result.put("maximum_enabled_nodes",maximumEnabled);result.put("maximum_firing_nodes",maximumFiring);
                result.put("all_nodes_firing_observations",allFiring);result.put("formation_uuids",instances.stream().sorted().toList());
                result.put("bounded_phase_snapshots",List.copyOf(phases));result.put("saturated",saturated);
                return result;
            }
        }
    }

    /** Fixed counters only: no unbounded per-frame or per-entity diagnostic log. */
    private static final class CaptureDiagnostics {
        private final int kind;
        private final Map<CaptureBlocker,Integer> firstRejections=new LinkedHashMap<>();
        private String source;
        private CaptureBlocker lastRejection;
        private int frames,sourceDrawFrames,sourceVisibleFrames,minimumAge;
        private int maxConstructAge=-1,maxSourceClientAge=-1,maxSourceServerAge=-1,maxVisibleSourceClientAge=-1;
        private boolean recordingFrame,saturated,captured,rejectionRecorded;
        private CaptureDiagnostics(int kind){this.kind=kind;}
        private void observe(String source,int minimumAge,int constructAge,int sourceClientAge,
                             int sourceServerAge,int visibleSourceAge,boolean sourceDrawn){
            recordingFrame=frames<MAX_CAPTURE_DIAGNOSTIC_FRAMES;
            if(!recordingFrame){saturated=true;return;}
            frames++;rejectionRecorded=false;
            this.source=source;this.minimumAge=minimumAge;
            maxConstructAge=Math.max(maxConstructAge,constructAge);
            maxSourceClientAge=Math.max(maxSourceClientAge,sourceClientAge);
            maxSourceServerAge=Math.max(maxSourceServerAge,sourceServerAge);
            maxVisibleSourceClientAge=Math.max(maxVisibleSourceClientAge,visibleSourceAge);
            if(sourceDrawn)sourceDrawFrames++;
            if(visibleSourceAge>=0)sourceVisibleFrames++;
        }
        private void reject(CaptureBlocker blocker){
            if(!recordingFrame||rejectionRecorded)return;
            firstRejections.merge(blocker,1,Integer::sum);lastRejection=blocker;rejectionRecorded=true;
        }
        private void frameEnded(){if(recordingFrame&&!captured&&!rejectionRecorded)reject(CaptureBlocker.FAMILY_CONDITION);}
        private Map<String,Object> snapshot(){
            var data=new LinkedHashMap<String,Object>();
            data.put("construct_kind",kind);data.put("source_ability",source);
            data.put("frames_considered",frames);data.put("frame_limit",MAX_CAPTURE_DIAGNOSTIC_FRAMES);
            data.put("saturated",saturated);data.put("captured",captured);
            data.put("first_rejection_counts",Map.copyOf(firstRejections));data.put("last_rejection",lastRejection);
            data.put("minimum_construct_age",minimumAge);data.put("max_construct_age",maxConstructAge);
            data.put("max_source_client_age",maxSourceClientAge);data.put("max_source_server_age",maxSourceServerAge);
            data.put("max_visible_source_client_age",maxVisibleSourceClientAge);
            data.put("source_draw_frames",sourceDrawFrames);data.put("source_visible_frames",sourceVisibleFrames);
            return data;
        }
    }

    private static int npcBeamChargeTicks() {
        return com.huntersandgates.platform.PowerCatalog.get().abilities().get("gaster_blaster")
                .steps().getFirst().integer("charge_ticks", 24);
    }

    private static boolean isNpcBeamCapture(String name) {
        return "npc_gaster_blaster".equals(name) || "npc_squad_beam".equals(name);
    }

    private static UUID npcBeamId(String name) {
        return "npc_squad_beam".equals(name) ? NativeSquadClientProbe.observedConstructId() : NativeSocietyClientProbe.observedConstructId();
    }

    private boolean isNativeHubScreen() {
        return mc.screen != null && mc.screen.getClass().getName().equals("com.nexshey.huntersociety.client.HunterSocietyHubScreen");
    }

    /** Preserve every cleanup failure while still releasing every chat-owned fixture. */
    private static void runFixtureCleanup(Runnable... actions){
        Throwable failure=null;
        for(var action:actions)try{action.run();}catch(Throwable error){if(failure==null)failure=error;else failure.addSuppressed(error);}
        if(failure instanceof Error error)throw error;
        if(failure instanceof RuntimeException error)throw error;
        if(failure!=null)throw new IllegalStateException("Native fixture cleanup failed",failure);
    }

    private void fail(Throwable error) {
        if (finished) return;
        finished = true;
        try {
            Files.createDirectories(output);
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(output.resolve("failure-frame.png"));
            }
        } catch (Throwable captureError) { LOG.warn("Cannot retain failed client framebuffer", captureError); }
        try{restoreShortBeamObservation("failure");}catch(Throwable cleanupError){error.addSuppressed(cleanupError);}
        try{restoreEquipmentGallery();}catch(Throwable cleanupError){error.addSuppressed(cleanupError);}
        cleanupEffectGalleryAfterFailure(error);
        restoreLootCamera();
        restoreArenaCamera();
        restoreFocusedGalleryPresentation();
        auraTrial.restoreCamera();
        if(MonarchAuraClientProbe.requested())monarchAura.failureCleanup(error);
        NativeParkourProbe.cleanup(mc);NativeCameraProbe.cleanup(mc);LiveDefenseProbe.cleanupKeys();NativeHandLifecycleProbe.cleanup(mc);AppearancePanelProbe.cleanup(mc);ControlReviewProbe.cleanup(mc);
        IntegrationDiagnosticClientProbe.cleanup(mc);
        galleryInput=null;holdNativeUse=false;holdPhaseForward=false;mc.options.keyHotbarSlots[0].setDown(false);mc.options.keyUse.setDown(false);mc.options.keyUp.setDown(false);
        try{
            var server=mc.getSingleplayerServer();
            if(server!=null){
                Runnable cleanup=()->{
                    NativeTournamentClientProbe.closeArenaObservation();
                    var player=server.getPlayerList().getPlayer(playerId);
                    runFixtureCleanup(
                        NativeNpcJobPolicyFixture::failureCleanup,
                        com.huntersandgates.families.sans.clienttest.SansEyeClientProbe::failureCleanup,
                        ()->{if(player!=null)com.huntersandgates.families.sans.clienttest.SansRemoteCueClientProbe.failureCleanup(player);},
                        FormationPerformanceProbe::failureCleanup,
                        ()->{try{closeMonarchQualification();}finally{
                            if(player!=null&&ModList.get().isLoaded("hunter_society")&&NativeSocietyMonarchClientProbe.actorId()!=null){
                                var actor=NativeSocietyMonarchClientProbe.actorId();
                                try{NativeSocietyMonarchClientProbe.cleanup(player);}finally{protectedNativeHunters.remove(actor);}
                            }
                        }});
                };
                if(server.isSameThread())cleanup.run();
                else server.submit(cleanup).get(5,java.util.concurrent.TimeUnit.SECONDS);
            }
        }catch(Throwable cleanupError){error.addSuppressed(cleanupError);LOG.warn("Cannot restore failed Monarch gallery fixture",cleanupError);}
        LOG.error("HUNTERS_GATES_CLIENT_SMOKE_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        mc.stop();
    }

    private void report(String status, String error) {
        // Full progress serialization must not consume the original native
        // combo continuation, phase lease or intelligence cue. Keep every
        // per-step log, input, physical outcome and capture gate. The next normal
        // snapshot retains all checks after each original observation completes;
        // terminal success/failure always takes the complete original path.
        if(status.equals("running")&&(Phase2AppearanceProbe.comboObservationActive()
                ||phaseObservationActive||NativeIntelligenceClientProbe.combatObservationActive()))return;
        try {
            Files.createDirectories(output);
            Map<String, Object> evidence = new LinkedHashMap<>();
            boolean fullClassScope=!Boolean.getBoolean("huntersgates.hunterClassesOnly")&&!MonarchAuraClientProbe.requested()
                    &&!SlrSystemRoutingProbe.requested()&&focusedGallery.isEmpty();
            evidence.put("schema",fullClassScope?2:1);
            evidence.put("status", status);
            evidence.put("native_hunter_classes",Map.copyOf(hunterClassEvidence));
            evidence.put("verification_scope",Boolean.getBoolean("huntersgates.hunterClassesOnly")?"focused_hunter_classes":MonarchAuraClientProbe.requested()?"focused_monarch_aura":SlrSystemRoutingProbe.requested()?"focused_system_routing":focusedGallery.isEmpty()?"full":"focused_gallery");
            if(SlrSystemRoutingProbe.requested())evidence.put("native_system_routing",systemRouting.evidence());
            if(MonarchAuraClientProbe.requested())evidence.put("native_monarch_aura",monarchAura.evidence());
            evidence.put("gallery_selection",focusedGallery.stream().sorted().toList());
            evidence.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            evidence.put("catalog_sha256",PowerCatalog.fingerprint());
            evidence.put("recorded_at", Instant.now().toString());
            evidence.put("input", "synthetic native-widget clicks/edits and KeyMapping transitions through native SLR mixin and local network connection");
            evidence.put("fixture", Boolean.getBoolean("huntersgates.hunterClassesOnly")
                    ? "focused native class browser, test-only native class assignments, actual save/rejoin and exact native-variable restoration; not full client acceptance or earned awakening"
                    : MonarchAuraClientProbe.requested()
                    ? monarchAura.fixtureScope() + "; isolated Aura render/save-rejoin and restoration; not full client acceptance"
                    : SlrSystemRoutingProbe.requested()
                    ? "isolated native System key/event/render/save-rejoin routing; test-only System eligibility and native Architect authority grant restored afterward; not an earned-unlock playthrough or full client acceptance"
                    : focusedGallery.isEmpty()
                    ? "isolated flat survival world; native class setup is test-only; Authority gallery temporarily sets native System/level 100 on this disposable player and restores both before reconnect; the final native window fixture also restores its test-only System flag"
                    : "isolated flat survival world; exact selected gallery only, with the ordinary test-only native class and earned-state qualification fixtures; no complete client, reconnect or progression-playthrough acceptance claimed");
            evidence.put("human_visual_acceptance", "not_claimed");
            evidence.put("rendered_frames",renderedFrames);
            evidence.put("physical_keyboard_and_epic_fight_guard", "not_claimed");
            evidence.put("world_frames", worldFrames);
            evidence.put("family_probe_checks",familyProbeChecks);
            evidence.put("camera_type",mc.options.getCameraType().name());
            if(mc.player!=null)evidence.put("player_aim",List.of(mc.player.getYRot(),mc.player.getXRot()));
            if(!frameIntervals.isEmpty()){
                var samples=frameIntervals.stream().sorted().toList();
                evidence.put("frame_intervals_ms",Map.of("samples",samples.size(),"mean",samples.stream().mapToDouble(Double::doubleValue).average().orElse(0),"p95",samples.get((int)((samples.size()-1)*.95)),"p99",samples.get((int)((samples.size()-1)*.99)),"max",samples.getLast(),"scope","Nominal 30 FPS integrated-client smoke, bounded 60 FPS short-beam experiment and existing 120 FPS formation benchmark, including setup/reconnect; diagnostic, not steady-state FPS"));
            }
            var shortBeamReport=new LinkedHashMap<String,Object>();
            shortBeamObservations.forEach((source,observation)->shortBeamReport.put(source,observation.snapshot()));
            evidence.put("short_beam_observation_experiments",shortBeamReport);
            evidence.put("cosmetic_gallery_fixture",effectGalleryEvidence);
            evidence.put("equipment_gallery_fixture",equipmentGalleryEvidence);
            // Running/failure receipts must not manufacture a completion
            // witness or repeatedly hash the archive at every client step.
            if (!System.getProperty("huntersgates.slrAddonRuntimeProof","").isEmpty())
                evidence.put("slr_addon_runtime",slrAddonCompletion);
            evidence.put("shader_environment",shaderEnvironment.environment());
            evidence.put("shader_checkpoints",shaderEnvironment.checkpoints());
            evidence.put("shader_gallery_color_evidence",galleryColorEvidence);
            evidence.put("shader_toggle_checkpoints",shaderEnvironment.toggleCheckpoints());
            evidence.put("compatibility_mods",Map.of("epicfight",net.neoforged.fml.ModList.get().isLoaded("epicfight"),"wom",net.neoforged.fml.ModList.get().isLoaded("wom")));
            // Keep the two independent eye-render gates in the failure receipt.
            // A timed-out screenshot alone cannot distinguish absent cue data
            // from an alternate renderer that never invokes the eye layer.
            evidence.put("eye_render_diagnostic",Map.of(
                    "crimson_blaster_cue_observed",observedCrimsonEyeCue,
                    "crimson_blaster_vertices_submitted",NativeEyeLayerSmoke.crimsonBlasterSubmitted(),
                    "camera",mc.options.getCameraType().name(),
                    "capture_kind",captureKind,"capture_minimum_age",captureMinimumAge,
                    "frame_construct_age",frameConstructAge,
                    "capture_view_applied",captureViewApplied,
                    "local_player_present",mc.player!=null,
                    "local_eye_visibility_allowed",com.huntersandgates.client.appearance.SansPlayerEyeLayer.canRender(mc.player)));
            evidence.put("eye_acceptance_diagnostic",com.huntersandgates.families.sans.clienttest.SansEyeClientProbe.diagnostic());
            evidence.put("sans_remote_cue_diagnostic",com.huntersandgates.families.sans.clienttest.SansRemoteCueClientProbe.diagnostic());
            evidence.put("sans_osteoforge_cycle_diagnostic",com.huntersandgates.families.sans.clienttest.OsteoforgeCycleClientProbe.diagnostic());
            evidence.put("field_render_diagnostic",Map.of("source",captureSource==null?"":captureSource,
                    "cells",frameFieldCells,"active",frameFieldActive,"height",frameFieldHeight));
            evidence.put("observed_render_types", renderKinds.stream().sorted().toList());
            evidence.put("family_render_audit",FamilyRenderAudit.snapshot());
            evidence.put("character_system","native_hunter_classes_v1");
            evidence.put("class_admission",galleryClassAdmission);
            evidence.put("retired_class_denied",galleryRetiredClassDenied);
            evidence.put("family_native_casts",galleryCasts.stream().sorted().toList());
            evidence.put("family_gameplay",galleryGameplay);
            evidence.put("family_skill_synchronization",familySkillSyncDiagnostics);
            evidence.put("family_native_qualification_denied",galleryNativeDenied);
            evidence.put("family_qualification_fixtures",galleryQualificationFixtures);
            evidence.put("family_lineage_fixtures",galleryLineageFixtures);
            evidence.put("family_material_fixtures",galleryMaterialFixtures);
            evidence.put("family_route_fixtures",galleryRouteFixtures);
            var npcCapabilities=new LinkedHashMap<String,Map<String,String>>();
            for(var ability:PowerCatalog.get().abilities().values())if(com.huntersandgates.monarch.MonarchTechniques.npcOnly(ability.id()))
                npcCapabilities.put(ability.id(),Map.of("actor_scope","npc_only","native_player_owner","sololeveling:ashborn"));
            evidence.put("npc_only_capabilities",npcCapabilities);
            evidence.put("family_npc_native_casts",ModList.get().isLoaded("hunter_society")?NativeSocietyMonarchClientProbe.casts().stream().sorted().toList():List.of());
            evidence.put("family_npc_gameplay",ModList.get().isLoaded("hunter_society")?NativeSocietyMonarchClientProbe.gameplay():Map.of());
            evidence.put("native_class_npc",ModList.get().isLoaded("hunter_society")?NativeSocietyClientProbe.classCombatEvidence():Map.of());
            evidence.put("family_npc_qualification_fixtures",ModList.get().isLoaded("hunter_society")?NativeSocietyMonarchClientProbe.qualifications():Map.of());
            evidence.put("family_native_models",galleryNativeModels);
            evidence.put("formation_performance",FormationPerformanceProbe.evidence());
            evidence.put("phase2_appearance", Phase2AppearanceProbe.evidence());
            evidence.put("phase2_parkour",NativeParkourProbe.evidence());
            evidence.put("phase2_camera",NativeCameraProbe.evidence());
            evidence.put("phase2_live_defense",LiveDefenseProbe.evidence());
            evidence.put("phase2_hand_lifecycle",NativeHandLifecycleProbe.evidence());
            evidence.put("phase2_controls",ControlReviewProbe.evidence());
            evidence.put("integration_diagnostics", IntegrationDiagnosticClientProbe.evidence());
            evidence.put("phase2_appearance_panel",AppearancePanelProbe.evidence());
            evidence.put("phase2_render_budget",Phase2RenderBudgetProbe.evidence());
            evidence.put("checks", passed);
            evidence.put("screenshots", screenshots);
            if (mc.screen instanceof SocietyScreen society && society.snapshot() != null)
                evidence.put("last_society_response", Map.of("status", society.snapshot().status(), "message", society.snapshot().message()));
            var captureDiagnosticReport=new LinkedHashMap<String,Object>();
            captureDiagnostics.forEach((name,diagnostic)->captureDiagnosticReport.put(name,diagnostic.snapshot()));
            evidence.put("capture_diagnostics",captureDiagnosticReport);
            evidence.put("observed_beam_geometry",beamGeometry);
            evidence.put("world_settings", settingsEvidence);
            evidence.put("native_emergency_quest_fixture", nativeEmergencyQuestFixture);
            evidence.put("countries", countryEvidence);
            evidence.put("phase6_gate_deposit", NativeGateDepositClientProbe.evidence());
            evidence.put("phase6_native_ore_trial", NativeOreTrialClientProbe.evidence());
            evidence.put("phase6_live_ore_trial", NativeOreTrialLiveProbe.evidence());
            evidence.put("phase6_ranked_live_trials", NativeOreTrialLiveProbe.rankedEvidence());
            evidence.put("phase6_expansion_layouts", NativeExpansionLayoutClientProbe.evidence());
            evidence.put("phase6_upper_outcrops", NativeExpansionOutcropClientProbe.evidence());
            evidence.put("phase6_upper_generated_ores", NativeUpperGeneratedOreProbe.evidence());
            evidence.put("phase6_curios_artifacts",CuriosArtifactClientProbe.evidence());
            evidence.put("phase6_sanctuary",SanctuaryClientProbe.evidence());
            evidence.put("monster_society",MonsterClientProbe.evidence());
            evidence.put("monster_intelligence",NativeIntelligenceClientProbe.evidence());
            evidence.put("phone",PhoneClientProbe.evidence());
            if(HunterLifeContactsClientProbe.requested()) evidence.put("hunterlife_contacts_ui",hunterLifeContacts.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("monster_response",NativeSocietyMonsterClientProbe.evidence());
            evidence.put("incident_operations_click_diagnostic",operationsClickDiagnostic);
            if (ModList.get().isLoaded("hunter_society")) {
                evidence.put("society_services", NativeSocietyServicesClientProbe.evidence());
                evidence.put("world_history", NativeHistoryClientProbe.evidence());
                evidence.put("player_academy",NativePlayerAcademyClientProbe.evidence());
                evidence.put("academy_position_diagnostic",academyPositionDiagnostic);
                evidence.put("guild_administration",NativeGuildAdministrationClientProbe.evidence());
            }
            if (ModList.get().isLoaded("hunter_society")) evidence.put("tournaments", NativeTournamentClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("tournament_npc_enrollment",NativeTournamentEnrollmentClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("gate_access", NativeGateRightsClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) {
                evidence.put("npc_combat", NativeSocietyClientProbe.combatEvidence());
                if(npcCasterProbe.armed())evidence.put("npc_caster_gesture_diagnostic",npcCasterProbe.evidence());
                evidence.put("native_tank_guard",NativeTankGuardClientProbe.evidence());
                evidence.put("npc_squad", NativeSquadClientProbe.evidence());
                evidence.put("native_presentation", NativePresentationClientProbe.evidence());
            }
            evidence.put("city_resource_packs",cityPacks.evidence());
            evidence.put("native_sls_icons",nativeSlsIcons);
            evidence.put("native_sls_window",nativeSlsWindowEvidence);
            if(SlrAuraClientProbe.requested()) evidence.put("slr_aura_key_state", auraTrial.evidence());
            evidence.put("icon_visible_cells",iconCellEvidence);
            evidence.put("society_visible_textures",societyFrameEvidence);
            if (current != null) evidence.put("current_step", current.name());
            if (error != null) evidence.put("error", error);
            Files.writeString(output.resolve("result.json"), new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
        } catch (Exception writeError) { LOG.error("Cannot write rendered-client evidence", writeError); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
    private record Step(String name, Runnable begin, BooleanSupplier done) {}
}
