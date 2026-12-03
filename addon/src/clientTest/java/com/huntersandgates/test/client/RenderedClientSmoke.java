package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.PhoneScreen;
import com.huntersandgates.client.PowerConstructRenderer;
import com.huntersandgates.client.HistoryArchiveScreen;
import com.huntersandgates.history.HistoryArchiveView;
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
import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.platform.*;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.entity.PowerDecoyEntity;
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
    private static final int KINETIC_EFFECT_CAPTURE = -3;
    private static final int NATIVE_LOOT_CAPTURE = -4;
    private static final double GALLERY_PROJECTILE_DISTANCE = 16;
    private static final int MAX_CAPTURE_DIAGNOSTICS = 512;
    private static final int MAX_CAPTURE_DIAGNOSTIC_FRAMES = 20_000;
    private static final ResourceLocation MANTLE = ResourceLocation.fromNamespaceAndPath("huntersgates", "lightning_mantle");
    private final Minecraft mc = Minecraft.getInstance();
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final Map<String, CaptureDiagnostics> captureDiagnostics = new LinkedHashMap<>();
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
    private int frameSourceConstructAge = -1;
    private int frameSourceVisualAge = -1;
    private int frameVisibleSourceConstructAge = -1;
    private int frameNpcConstructAge;
    private float frameNpcBeamLength;
    private UUID frameNpcWaveId;
    private int frameNpcWaveAge;
    private int frameNpcWaveLifetime;
    private float frameNpcWaveRadius;
    private final Set<UUID> framePresentationActors = new HashSet<>();
    private UUID frameLootId;
    private String frameLootItem;
    private int frameLootCount;
    private double frameLootCameraDistance, frameLootPlayerDistance, frameLootCenterDot;
    private CameraType cameraBeforeLootCapture;
    private CameraType cameraBeforeArenaCapture;
    private boolean hudBeforeArenaCapture;
    private int arenaClearTick=-1,arenaClearWorldFrame=-1;
    private java.lang.reflect.Field nativeCinematicCurrent;
    private java.lang.reflect.Field nativeCinematicQueue;
    private Vec3 lootViewPosition;
    private int captureAfterFrames;
    private String captureName;
    private String nativeTabBefore;
    private int captureKind = -1;
    private int captureMinimumAge;
    private float frameGalleryBeamLength;
    private boolean captureViewApplied;
    private boolean holdNativeUse;
    private boolean holdPhaseForward;
    private String galleryInput;
    private int galleryInputStart;
    private String captureSource;
    private final Set<String> galleryCasts=new HashSet<>();
    private final Map<String,Map<String,Object>> galleryGameplay=new LinkedHashMap<>();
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
    private Husk galleryProjectileTarget;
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
    private String savedFamily;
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
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{if(mc.screen==null){
            // Normal desktop mouse movement must not steer an unattended fixture.
            mc.mouseHandler.releaseMouse();
            if(holdNativeUse)mc.options.keyUse.setDown(true);if(holdPhaseForward)mc.options.keyUp.setDown(true);if(galleryInput!=null)mc.options.keyHotbarSlots[0].setDown((tick-galleryInputStart)%8<2);
            NativeParkourProbe.input(mc);NativeCameraProbe.input(mc);LiveDefenseProbe.input(mc);
        }});
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event)->{
            FamilyRenderAudit.beginFrame(); SansFacingAudit.beginFrame();
            Phase2AppearanceProbe.frame();NativeParkourProbe.frameStart();NativeCameraProbe.frameStart();LiveDefenseProbe.frameStart();NativeHandLifecycleProbe.frameStart();Phase2RenderBudgetProbe.frameStart();
            com.huntersandgates.client.MonsterRenderAudit.beginFrame();
        });
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        NeoForge.EVENT_BUS.addListener(this::captureView);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event)->{
            // This mod exists only in the disposable test world. Society's normal
            // background population must not attack/interfere with cast fixtures.
            if(finished||playerId==null)return;
            var player=event.getServer().getPlayerList().getPlayer(playerId);if(player==null)return;
            NativeParkourProbe.serverTick(player);LiveDefenseProbe.serverTick(player);NativeHandLifecycleProbe.serverTick(player);
            player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class, player.getBoundingBox().inflate(96),
                    hunter -> !hunter.getUUID().equals(galleryOpponent) && !protectedNativeHunters.contains(hunter.getUUID())
                            && !NativeSocietyMonsterClientProbe.protectsResponder(hunter))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        });
        plan();
        report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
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
        });
        action("open Hunters and Gates creation tab", () -> clickWidget("Hunters & Gates"));
        action("open new world settings editor", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("new world settings use a local draft", () -> mc.screen instanceof PowerSettingsScreen screen && screen.isCreationDraft());
        action("choose owner initial family page", () -> clickWidget("Awakening odds"));
        action("open first awakening choices", () -> clickWidget("Random family"));
        action("choose owner initial rarity mode", () -> clickWidget("Choose rarity"));
        action("open first awakening choices again", () -> clickWidget("Choose rarity"));
        action("choose owner initial family mode", () -> clickWidget("Choose family"));
        action("open searchable starting-power picker", () -> clickWidget("Sans"));
        action("picker search preserves its native field and handles empty results", () -> {
            var search = editWidget("Search choices");
            var picker = mc.screen;
            search.setValue("NoSuchPowerFamily123");
            check(mc.screen == picker && editWidget("Search choices") == search,
                    "Search rebuilt or replaced the native field");
            check(widgets(mc.screen.children()).stream().noneMatch(widget -> widget.active && widget.visible
                    && widget.getMessage().getString().equals("Saiyan")), "Unmatched choice remains active");
            search.setValue("");
            check(editWidget("Search choices") == search, "Clearing search replaced the input field");
            clickWidget(">");
            clickWidget("<");
            check(mc.screen == picker && editWidget("Search choices") == search, "Paging rebuilt the picker");
            for (String query : List.of("S", "Sa", "Sai", "Saiy", "Saiya", "Saiyan")) {
                search.setValue(query);
                check(editWidget("Search choices") == search, "Typing lost the native input field");
            }
        });
        action("select different starting power directly", () -> clickWidget("Saiyan"));
        action("confirm direct starting-power selection", () -> check(settingsScreen().draft().playerStart().familyId().equals("saiyan"),
                "Searchable chooser did not bind the selected family"));
        action("open starting-power picker to test cancel", () -> clickWidget("Saiyan"));
        action("cancel starting-power picker", () -> clickWidget("Cancel"));
        action("cancel preserves selected starting power", () -> check(settingsScreen().draft().playerStart().familyId().equals("saiyan"),
                "Cancel changed the owner's first awakening"));
        action("reopen starting-power picker for Sans", () -> clickWidget("Saiyan"));
        action("filter starting-power choices to Sans", () -> editWidget("Search choices").setValue("Sans"));
        action("select Sans directly", () -> clickWidget("Sans"));
        action("verify owner initial Sans choice", () -> check(settingsScreen().draft().playerStart().mode() == PowerPolicy.StartMode.FAMILY
                && settingsScreen().draft().playerStart().familyId().equals("sans"), "Creation editor did not retain the selected initial family"));
        action("open creation NPC mastery page", () -> clickWidget("NPC mastery"));
        action("open world mastery choices", () -> clickWidget("Balanced"));
        action("select unrestricted draft mode", () -> clickWidget("Unrestricted"));
        action("open world mastery choices again", () -> clickWidget("Unrestricted"));
        action("select restricted draft mode", () -> clickWidget("Restricted"));
        action("apply new world power draft", () -> {
            clickWidget("Use for this world");
            createdPolicy = settingsScreen().draft();
            check(settingsScreen().resultStatus().equals("draft_applied")
                    && createdPolicy.npcMastery().mode() == PowerPolicy.MasteryMode.RESTRICTED,
                    "Native creation editor did not commit its local draft");
        });
        screenCapture("settings_creation");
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
        action("return from countries to creation power settings", () -> clickWidget("Done"));
        action("return to native world creation", () -> clickWidget("Done"));
        action("create configured disposable world", () -> {
            creating = true;
            clickWidget(Component.translatable("selectWorld.create").getString());
        });
        waitFor("singleplayer joined", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("retain client identity", () -> {
            playerId = mc.player.getUUID(); creating = false;
            mc.getWindow().setTitle("Hunters & Gates automated verification - disposable");
        });
        settingsPlan();
        countryPlan();
        waitTicks("settle native startup and tutorial before short-lived casts", 160);
        action("audit actual native key mappings", () -> Phase2AppearanceProbe.auditControls(mc));
        controlReviewPlan();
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
        serverAction("unawakened command rejects assignment", p -> {
            check(!NativeHunterAccess.isAwakened(p), "Fresh survival fixture must be unawakened");
            check(!NativeHunterAccess.isSystemPlayer(p), "Fresh survival fixture must not own the System");
            try {
                int result = p.server.getCommands().getDispatcher().execute("hunterpowers assign @s sans", p.createCommandSourceStack().withPermission(2));
                check(result == 0 && PowerProfiles.family(p).isEmpty(), "Assignment must require native awakening");
            } catch (Exception error) { throw new IllegalStateException(error); }
            prepareArena(p);
            check(HunterClassRegistry.assign(p, HunterClassRegistry.FIGHTER), "Test-only native class setup failed");
            // This disposable awakened fixture has a coherent evaluated E rank
            // before later real Association registration packets are exercised.
            vars(p).HunterRank = 1; vars(p).prevRank = 1; vars(p).rankingnum = 1;
            vars(p).ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
            vars(p).Intelligence = 100;
            vars(p).Player = false;
            vars(p).PskillPage = 1;
            vars(p).combatmode = false;
            acquireSelectedUniqueStart(p);
            refill(p);
            manaBefore = HunterMana.current(p);
        });
        waitFor("native skills synchronize before System unlock", () -> clientVars() != null
                && !clientVars().Player && !clientVars().combatmode
                && NativeHunterAccess.hasLearned(mc.player, ability("bone_barrage"))
                && ability("bone_barrage").equals(NativeHunterAccess.equipped(mc.player, 1)));
        pressSlot(1, "combat off input");
        waitTicks("observe disabled combat input", 8);
        serverAction("combat off cannot cast", p -> {
            check(constructs(p) == 0, "Native combat off spawned constructs");
            check(!cooldown(p, "bone_barrage"), "Native combat off started cooldown");
            check(HunterMana.current(p) >= manaBefore, "Native combat off spent mana: before=" + manaBefore
                    + ", current=" + HunterMana.current(p) + ", cachedMax=" + vars(p).Mana + ", nativeMax=" + HunterMana.maximum(p));
        });
        pressMapping("native combat toggle input", () -> SololevelingModKeyMappings.SKILL_CYCLE_BUTTON);
        waitFor("native combat mode synchronizes", () -> clientVars() != null && clientVars().combatmode);
        serverAwait("server sees native combat mode", p -> vars(p).combatmode);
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
                vars(p).combatmode&&vars(p).PskillPage==1&&ability("bone_barrage").equals(NativeHunterAccess.equipped(p,1))
                        &&!cooldown(p,"bone_barrage"),"Viewing native skill pages changed equipment, combat page or cooldown"));

        castWithCapture("bone_barrage", 1, PowerConstructEntity.BONE);
        serverAction("survival cast consumes native mana", p -> {
            check(HunterMana.current(p) < manaBefore, "Survival bone cast did not consume native mana");
            manaBefore = HunterMana.current(p);
        });
        pressSlot(1, "cooldown repeat input");
        waitTicks("observe cooldown rejection", 5);
        serverAction("cooldown repeat does not spend twice", p -> {
            check(cooldown(p, "bone_barrage"), "Expected native bone cooldown");
            check(HunterMana.current(p) >= manaBefore, "Cooldown-rejected cast spent mana again");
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
        waitFor("native modern vitals and second skill page actually render",()->nativeCombatDrawn(2));
        screenshot("native_combat_hud_page2",-1);
        serverAction("restore original native custom HUD preference",p->{
            vars(p).CustomHUD=originalNativeCustomHud;vars(p).syncPlayerVariables(p);
        });
        action("restore original native legacy HUD preference",()->SystemClientConfig.setLegacyOverlayEnabled(originalNativeLegacyHud));
        castWithCapture("gaster_blaster", 8, PowerConstructEntity.BLASTER);
        action("arm blaster beam capture", () -> {
            beginCapture("gaster_beam", PowerConstructEntity.BLASTER);
            captureMinimumAge = 26;
        });
        waitFor("blaster firing frame captured", () -> screenshots.containsKey("gaster_beam"));
        waitTicks("blaster charge and beam render interval", 32);
        serverAction("blaster expires normally", p -> check(constructs(p) == 0, "Blaster outlived its bounded cast"));
        planSansFacingDirections();
        pressMapping("return to first skill page", () -> SololevelingModKeyMappings.USE_SKILL);
        waitFor("first skill page synchronized", () -> clientVars() != null && clientVars().PskillPage == 1);
        serverAction("prepare shortcut", p -> { resetPosition(p); refill(p); zBefore = p.getZ(); });
        pressSlot(2, "shortcut input");
        serverAwait("shortcut moves to supported ground", p -> p.getZ() > zBefore + 1 && p.getZ() <= zBefore + 6.01);
        waitFor("shortcut reaches local client", () -> mc.player != null && mc.player.getZ() > zBefore + 1);
        screenshot("shortcut", -1);

        prepareFamily(PowerFamily.LIGHTNING);
        castWithCapture("lightning_mantle", 1, -1);
        serverAction("mantle buffs actual player attributes", p -> {
            check(p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(MANTLE), "Movement modifier missing");
            check(p.getAttribute(Attributes.ATTACK_DAMAGE).hasModifier(MANTLE), "Attack modifier missing");
        });
        serverAction("prepare arc targets", p -> { spawnTarget(p, 10); spawnAdditionalTarget(p, 2.5, 10); spawnAdditionalTarget(p, 4.5, 10); });
        pressSlot(2, "arc lightning input");
        serverAwait("arc damages native-valid target", p -> target(p).getHealth() < target(p).getMaxHealth() && cooldown(p, "arc_lightning"));
        screenshot("arc_lightning", -1);

        prepareFamily(PowerFamily.SPIRIT_ARSENAL);
        serverAction("family change clears mantle", p -> {
            check(!p.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(MANTLE), "Previous-family mantle survived");
            clearTargets(p);
        });
        castWithCapture("spirit_arsenal", 1, PowerConstructEntity.SWORD);
        serverAwait("sword formation finishes", p -> constructs(p) == 0);

        prepareFamily(PowerFamily.KINETIC);
        serverAction("prepare real shield block", p -> {
            spawnTarget(p, 3);
            p.getInventory().selected = 0;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
            p.containerMenu.broadcastChanges();
        });
        waitFor("shield equipment synchronized", () -> mc.player != null && mc.player.getMainHandItem().is(Items.SHIELD));
        action("hold native use key", () -> { holdNativeUse=true;mc.options.keyUse.setDown(true); KeyMapping.click(mc.options.keyUse.getKey()); });
        serverAwait("native shield enters blocking state", p->{check(p.getMainHandItem().is(Items.SHIELD),"Server fixture is not holding its synchronized shield");return p.isBlocking();});
        serverAction("real damage event credits guard energy", p -> {
            p.hurt(p.damageSources().mobAttack(target(p)), 12.0f);
            check(PowerCombat.kineticEnergy(p) > 0, "Actual shield block did not credit kinetic energy");
        });
        action("release native use key", () -> {holdNativeUse=false;mc.options.keyUse.setDown(false);});
        serverAwait("shield use stops", p -> !p.isUsingItem());
        serverAction("prepare kinetic release aim", p -> {
            // The verified real shield hit can knock back its participants.
            // Reset the aim fixture only after crediting the actual guard event.
            resetPosition(p);
            target(p).setPos(.5, 81, 3);
            target(p).setDeltaMovement(Vec3.ZERO);
            target(p).setHealth(target(p).getMaxHealth());
            refill(p);
        });
        waitFor("kinetic aim position synchronized", () -> mc.player != null
                && mc.player.position().distanceToSqr(new Vec3(.5, 81, .5)) < .01);
        pressSlot(1, "kinetic release input");
        serverAwait("kinetic release damages target and spends charge", p -> cooldown(p, "kinetic_release")
                && PowerCombat.kineticEnergy(p) < 1 && target(p).getHealth() < target(p).getMaxHealth());
        screenshot("kinetic_release", -1);

        planFamilyGallery();
        prepareFamily(PowerFamily.SANS);
        if (ModList.get().isLoaded("hunter_society")) {
            serverAwait("native society initialization completes", NativeSocietyClientProbe::ready);
            serverFixture("prepare registered native presentation identities", NativePresentationClientProbe::prepare);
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
            serverFixture("prepare managed native NPC combat fixture", NativeSocietyClientProbe::prepareCombat);
            action("arm native NPC blaster framebuffer capture", () -> beginCapture("npc_gaster_blaster", PowerConstructEntity.BLASTER));
            serverAction("give native NPC its hostile target", NativeSocietyClientProbe::startCombat);
            serverAwait("native NPC casts through existing combat AI", NativeSocietyClientProbe::observeCast);
            waitFor("native NPC blaster rendered screenshot", () -> screenshots.containsKey("npc_gaster_blaster"));
            serverAwait("native NPC beam damages target with native fatigue cost", NativeSocietyClientProbe::observeDamage);
            serverAction("native NPC growth saved with native profile", NativeSocietyClientProbe::beforeSave);
            serverFixture("prepare managed native Kinetic fixture", NativeKineticClientProbe::prepare);
            action("arm native NPC Kinetic wave framebuffer capture", () -> beginCapture("npc_kinetic_release", KINETIC_EFFECT_CAPTURE));
            serverAction("actual native NPC guard earns Kinetic energy", NativeKineticClientProbe::earnGuard);
            serverAwait("native NPC Kinetic AI spends charge and native fatigue", NativeKineticClientProbe::observeRelease);
            waitFor("native NPC Kinetic wave rendered screenshot", () -> screenshots.containsKey("npc_kinetic_release"));
            serverAction("native Kinetic state saved without transient charge", NativeKineticClientProbe::beforeSave);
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
            action("open exact native Hunter picker without a request",()->{
                clickWidget("Select Hunter");
                check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen,
                        "Hunter picker replaced the incident screen");
                var operations=(com.huntersandgates.client.settings.IncidentOperationsScreen)mc.screen;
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
            action("review the exact selected native Hunter without submission",()->{
                var operations=(com.huntersandgates.client.settings.IncidentOperationsScreen)mc.screen;
                int before=operations.pickerSelectedIndex();
                var request=widgets(mc.screen.children()).stream().filter(widget->widget.active&&widget.visible
                        &&java.util.Set.of("Request selected Hunter","Request Hunter").contains(widget.getMessage().getString()))
                        .findFirst().orElseThrow(()->new IllegalStateException("Missing selected Hunter review control"));
                clickWidget(request,"Review exact selected Hunter");
                check(operations.confirmingDispatch()&&!operations.pending()&&operations.pickerSelectedIndex()==before,
                        "Exact Hunter review changed selection or submitted a command");
            });
            screenCapture("society_command_hunter_picker_review");
            action("dismiss exact Hunter review without submission",()->clickWidget("Cancel request"));
            waitFor("picker can return to the same incident",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.showingHunterPicker()&&!operations.pending()&&!operations.confirmingDispatch());
            action("return from Hunter picker to live map",()->clickWidget("Map"));
            serverAction("Hunter picker leaves the native dispatch queue untouched",NativeSocietyMonsterClientProbe::pickerUnchanged);
            waitFor("native dispatch remains available after picker",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&!operations.showingHunterPicker()&&operations.dispatchAvailable()&&!operations.pending());
            action("open emergency dispatch confirmation",()->clickWidget("Request reinforcement"));
            action("verify the request is only a local confirmation",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.confirmingDispatch()&&!operations.pending(),"Opening a dispatch confirmation must not submit a request"));
            screenCapture("society_command_dispatch_review");
            action("dismiss the unsubmitted reinforcement request",()->clickWidget("Cancel request"));
            serverAction("dismissed confirmation leaves the native queue untouched",NativeSocietyMonsterClientProbe::reviewDismissed);
            waitFor("dispatch is still available after dismissal",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.dispatchAvailable()&&!operations.pending());
            action("review emergency dispatch again",()->clickWidget("Request reinforcement"));
            action("submit owner-confirmed native reinforcement request",()->clickWidget("Confirm request"));
            waitFor("owner request receives actual native status",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()
                    &&java.util.Set.of("QUEUED","DISPATCHED","NO_ADDITIONAL_TEAM").contains(operations.dispatchStatus()));
            serverAwait("native callback consumes authenticated owner request",NativeSocietyMonsterClientProbe::consumeOwnerRequest);
            waitFor("live client can refresh native dispatch receipt",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&!operations.pending());
            action("refresh current native responder positions",()->clickWidget("Refresh"));
            waitFor("live client receives native dispatch receipt",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&!operations.pending()
                    &&java.util.Set.of("DISPATCHED","NO_ADDITIONAL_TEAM").contains(operations.dispatchStatus()));
            waitFor("native responder positions visible on the live terrain map",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.received()&&operations.responderCount()>0&&operations.onMapResponderCount()>0);
            screenCapture("society_command_dispatch_receipt");
            action("read the current native response telemetry",()->clickWidget("Details"));
            action("verify live report details",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.showingDetails()&&operations.received(),"Live operations detail lost the server observation"));
            screenCapture("society_command_live_details");
            action("return to live map for withdrawal",()->clickWidget("Map"));
            waitFor("owner can recall current physical native response",()->mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.recallAvailable()&&!operations.pending());
            action("review actual native team recall",()->clickWidget("Recall team"));
            action("recall review remains local until confirmed",()->check(mc.screen instanceof com.huntersandgates.client.settings.IncidentOperationsScreen operations
                    &&operations.confirmingRecall()&&!operations.pending(),"Recall review must not submit a mutation"));
            screenCapture("society_command_recall_review");
            action("submit owner-confirmed native withdrawal request",()->clickWidget("Confirm recall"));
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
            savedFamily = p.getData(PowerProfiles.FAMILY);
            savedClass = NativeHunterAccess.hunterClass(p).toString();
            savedRank = NativeHunterAccess.rank(p);
            check(!NativeHunterAccess.isSystemPlayer(p), "Power tests must not grant System eligibility");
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
        action("save and disconnect actual singleplayer session", () -> {
            reloading = true;
            disconnectTestWorld();
        });
        waitFor("world fully disconnected", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen saved test world", () -> mc.createWorldOpenFlows().openWorld(savedWorldFolder, () -> fail(new IllegalStateException("Saved client test world did not reopen"))));
        waitFor("saved singleplayer rejoins", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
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
            check(savedFamily.equals(p.getData(PowerProfiles.FAMILY)), "Family changed after saving and reconnecting");
            check(savedClass.equals(NativeHunterAccess.hunterClass(p).toString()), "Native class changed after reconnect");
            check(savedRank.equals(NativeHunterAccess.rank(p)), "Native rank changed after reconnect");
            check(NativeHunterAccess.hasLearned(p, ability("gaster_blaster")), "Native learned skill was not saved");
            check(!NativeHunterAccess.isSystemPlayer(p), "Reconnect unexpectedly granted the native System");
            check(constructs(p) == 0, "Transient constructs restored from save");
            check(PowerCombat.kineticEnergy(p) == 0, "Transient energy restored from save");
        });
        if (ModList.get().isLoaded("hunter_society")) {
            serverAction("native NPC growth survives actual reconnect", NativeSocietyClientProbe::afterReconnect);
            serverAction("native NPC family and cooldown survive actual reconnect", NativeSocietyClientProbe::afterPowerReconnect);
            serverAction("native Kinetic family and cooldown survive actual reconnect", NativeKineticClientProbe::afterReconnect);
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
        action("render evidence complete", () -> {
            check(renderKinds.containsAll(Set.of(PowerConstructEntity.BONE, PowerConstructEntity.SWORD, PowerConstructEntity.BLASTER,
                            PowerConstructEntity.SPELL, PowerConstructEntity.SPELL_BEAM)),
                    "Missing a synchronized construct renderer in actual world frames");
            check(screenshots.size() >= 8, "Missing client frame evidence");
        });
        action("clean singleplayer shutdown", this::disconnectTestWorld);
    }

    private void acquireSelectedUniqueStart(ServerPlayer player) {
        check(!player.hasData(PowerProfiles.FAMILY), "First awakening already has a power attachment");
        var before = PowerPolicyServer.snapshot(player);
        check(before.policy().equals(savedPolicy), "Unique acquisition fixture must begin with the exact UI policy");
        var rules = new LinkedHashMap<>(before.policy().families());
        var sans = rules.get("sans");
        rules.put("sans", new PowerPolicy.FamilyRule(PowerPolicy.Availability.UNIQUE, sans.rarity(),
                sans.playerWeight(), sans.npcWeight(), sans.npcOptIn(), true, sans.npcMastery()));
        var unique = new PowerPolicy(rules, before.policy().playerPools(), before.policy().npcPools(),
                before.policy().npcMastery(), before.policy().playerStart());
        check(PowerPolicyServer.update(player.server, before.revision(), unique).status().equals("applied"),
                "Unable to prepare the authoritative unique reservation");
        check(PowerProfiles.ensureAwakening(player) && PowerProfiles.family(player).orElseThrow() == PowerFamily.SANS,
                "The world owner's selected initial family was not granted by normal awakening");
        check(PowerPolicyServer.snapshot(player).holders().getOrDefault("sans", 0) == 1,
                "Normal owner awakening did not commit exactly one unique holder");
        settingsEvidence.put("selected_start_applied", true);
        settingsEvidence.put("unique_owner_claim", true);
        var competitor = PowerHolder.player(new UUID(0L, 4719231L));
        check(!competitor.id().equals(player.getUUID())
                && PowerPolicyServer.tryReplace(player.server, competitor, "sans").isPresent()
                && PowerPolicyServer.snapshot(player).holders().getOrDefault("sans", 0) == 1,
                "A competing player acquired the owner's worldwide unique family");
        check(PowerPolicyServer.acquireInitial(player.server, PowerHolder.player(player.getUUID())).orElseThrow().equals("sans")
                && !PowerProfiles.ensureAwakening(player) && PowerProfiles.family(player).orElseThrow() == PowerFamily.SANS,
                "Existing owner lost or rerolled a committed unique power");
        settingsEvidence.put("unique_competitor_rejected", true);
        check(PowerPolicyServer.update(player.server, PowerPolicyServer.revision(player.server), savedPolicy).status().equals("applied")
                && PowerPolicyServer.snapshot(player).policy().equals(savedPolicy),
                "Unique acquisition fixture did not restore the exact saved UI policy");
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
        serverAction("prepare isolated limiter neutral gear and retain original loadout",NativeTournamentClientProbe::prepareClientLease);
        serverAwait("independent limiter fixture waits for prior native combat effects to expire",NativeTournamentClientProbe::leaseEffectsSettled);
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
        waitFor("native tournament limiter clear reaches the real client", () -> mc.player != null
                && !com.huntersandgates.tournament.TournamentSuppression.limited(mc.player)
                && Math.abs(HunterMana.maximum(mc.player) - NativeTournamentClientProbe.uncappedMana()) < .001
                && Math.abs(net.solocraft.util.TemporaryStatBonusManager.effectiveIntelligence(mc.player)
                    - NativeTournamentClientProbe.uncappedIntelligence()) < .001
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

    /** Observe position acknowledgement and native cinematics; never cancel the native cinematic owner. */
    private void waitForPersonalAcademyPosition(boolean returning) {
        int[] stable={-1,-1};
        waitFor(returning?"client observes settled return from academy":"client observes settled arrival at registered academy",()->{
            Vec3 destination=returning?NativePlayerAcademyClientProbe.returnPosition():NativePlayerAcademyClientProbe.position();
            boolean arrived=mc.player!=null&&mc.level!=null&&destination!=null&&mc.player.isAlive()&&mc.screen==null
                    &&mc.player.position().distanceToSqr(destination)<=.25&&mc.player.onGround()&&nativeCinematicState().clear();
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
        waitFor(label + " shared settings loaded", () -> mc.screen instanceof PowerSettingsScreen screen && !screen.pending());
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
        serverAction("creation power draft reaches the real server", p -> {
            var snapshot = PowerPolicyServer.snapshot(p);
            check(snapshot.policy().equals(createdPolicy) && snapshot.canEdit() && !snapshot.legacyUniqueBlocked(),
                    "The exact creation draft was not initialized in its new world");
            settingsEvidence.put("creation_handoff", true);
            settingsEvidence.put("owner_authorized", true);
            settingsEvidence.put("creation_mastery_mode", snapshot.policy().npcMastery().mode().name());
            settingsEvidence.put("creation_start_family", snapshot.policy().playerStart().familyId());
        });
        action("open native pause menu for world settings", () -> mc.setScreen(new PauseScreen(true)));
        action("open world settings through pause entry", () -> clickWidget(PowerSettingsClient.ENTRY_LABEL));
        waitFor("world settings receive server snapshot", () -> mc.screen instanceof PowerSettingsScreen screen
                && !screen.pending() && screen.resultStatus().equals("loaded") && screen.revision() >= 0);
        screenCapture("settings_availability");
        action("family search filters live settings without changing the policy", () -> {
            var screen = settingsScreen();
            var original = screen.draft();
            int all = screen.visibleFamilyCount();
            check(all > 0, "The redesigned catalogue has no visible family rows");
            var search = editWidget("Find family or category");
            search.setValue("no_such_power_family_abcdef");
            check(screen.visibleFamilyCount() == 0 && screen.selectedFamily().isEmpty(), "Empty search retained a stale inspector selection");
            search.setValue("Sans");
            check(screen.visibleFamilyCount() == 1 && screen.selectedFamily().equals("sans"), "Search did not bind the Sans inspector");
            search.setValue("");
            check(screen.visibleFamilyCount() == all && screen.draft().equals(original), "Search altered the draft or failed to restore the catalogue");
        });
        action("family category filter narrows the catalogue and preserves the draft", () -> {
            var screen = settingsScreen();
            var original = screen.draft();
            int all = screen.visibleFamilyCount();
            clickWidget("All categories");
            clickWidget("Elemental");
            check(mc.screen == screen && screen.visibleFamilyCount() > 0 && screen.visibleFamilyCount() < all,
                    "Direct category selection failed to narrow the catalogue");
            clickWidget("NPC mastery");
            clickWidget("Power availability");
            check(screen.visibleFamilyCount() == all && screen.draft().equals(original), "Changing categories or pages mutated the settings draft");
        });
        action("planned power settings remain locked", () -> {
            var catalog = PowerCatalog.get();
            var planned = catalog.families().values().stream().filter(family -> !family.enabled()).toList();
            if (!planned.isEmpty()) {
                editWidget("Find family or category").setValue(planned.getFirst().name());
                var ruleList = mc.screen.children().stream().filter(AbstractSelectionList.class::isInstance).findFirst().orElseThrow();
                var controls = widgets(((ContainerEventHandler) ruleList).children()).stream().filter(Button.class::isInstance).toList();
                check(!controls.isEmpty() && controls.stream().noneMatch(control -> control.active),
                        "A planned family must not expose active gameplay controls");
            } else {
                check(!catalog.families().isEmpty() && catalog.families().values().stream().allMatch(family ->
                                catalog.abilities().values().stream().anyMatch(ability -> ability.family().equals(family.id()))),
                        "Every implemented catalog family must have its real kit");
            }
            settingsEvidence.put("planned_locked", true);
            settingsEvidence.put("catalog_family_count", catalog.families().size());
            settingsEvidence.put("planned_family_count", planned.size());
            settingsEvidence.put("planned_rows_checked", planned.isEmpty() ? 0 : 1);
            editWidget("Find family or category").setValue("");
        });
        action("edit availability only in the local draft", () -> {
            clickWidget("Player exclusive");
            clickWidget("Disabled");
            check(settingsScreen().draft().family("sans").availability() == PowerPolicy.Availability.DISABLED,
                    "Availability control did not change the local draft");
        });
        serverAction("unapplied settings never change the server", p -> check(PowerPolicyServer.snapshot(p).policy().equals(createdPolicy),
                "Local availability edits mutated the running server before Apply"));
        action("reload discards an unapplied availability edit", () -> clickWidget("Reload current"));
        waitFor("availability reload restores the server value", () -> !settingsScreen().pending()
                && settingsScreen().draft().family("sans").availability() == PowerPolicy.Availability.PLAYER_EXCLUSIVE);
        action("open awakening settings page", () -> clickWidget("Awakening odds"));
        action("open individual family weight controls", () -> clickWidget("Rarity pools"));
        action("edit a family awakening weight", () -> {
            editWidget("Find family or category").setValue("Lightning");
            editWidget("Lightning player weight").setValue("5");
            settingsDraft = settingsScreen().draft();
            settingsBaseRevision = settingsScreen().revision();
            check(settingsDraft.family("lightning").playerWeight() == 5, "Weight field did not update its draft");
        });
        screenCapture("settings_awakening");
        serverAction("prepare concurrent authoritative settings revision", p -> {
            var current = PowerPolicyServer.snapshot(p);
            var pools = new java.util.EnumMap<PowerPolicy.Rarity, Integer>(PowerPolicy.Rarity.class);
            pools.putAll(current.policy().npcPools());
            pools.put(PowerPolicy.Rarity.COMMON, pools.get(PowerPolicy.Rarity.COMMON) + 1);
            var changed = new PowerPolicy(current.policy().families(), current.policy().playerPools(), pools,
                    current.policy().npcMastery(), current.policy().playerStart());
            var result = PowerPolicyServer.update(p.server, current.revision(), changed);
            check(result.status().equals("applied"), "Concurrent fixture update was rejected");
            settingsConflictRevision = result.snapshot().revision();
        });
        action("submit stale editor revision through actual payload", () -> clickWidget("Apply changes"));
        waitFor("stale settings response preserves the unsaved draft", () -> {
            var screen = settingsScreen();
            if (screen.pending() || !screen.resultStatus().equals("conflict")) return false;
            check(screen.revision() == settingsBaseRevision && screen.draft().equals(settingsDraft),
                    "Conflict response overwrote the user's draft or silently advanced its base revision");
            settingsEvidence.put("stale_rejected", true);
            settingsEvidence.put("draft_preserved", true);
            settingsEvidence.put("base_revision", settingsBaseRevision);
            settingsEvidence.put("conflict_revision", settingsConflictRevision);
            return true;
        });
        serverAction("stale payload cannot overwrite current world settings", p -> {
            var snapshot = PowerPolicyServer.snapshot(p);
            check(snapshot.revision() == settingsConflictRevision && snapshot.policy().family("lightning").playerWeight() == 4
                    && snapshot.policy().npcPools().get(PowerPolicy.Rarity.COMMON) == createdPolicy.npcPools().get(PowerPolicy.Rarity.COMMON) + 1,
                    "A stale payload changed the server's committed policy");
        });
        screenCapture("settings_conflict");
        action("explicitly reload after settings conflict", () -> clickWidget("Reload current"));
        waitFor("explicit settings reload adopts current revision", () -> !settingsScreen().pending()
                && settingsScreen().resultStatus().equals("loaded") && settingsScreen().revision() == settingsConflictRevision
                && settingsScreen().draft().family("lightning").playerWeight() == 4);
        action("open in-game NPC mastery settings", () -> clickWidget("NPC mastery"));
        action("open live world mastery choices", () -> clickWidget("Restricted"));
        action("choose balanced NPC mastery through native control", () -> clickWidget("Balanced"));
        screenCapture("settings_mastery");
        action("switch settings to desktop GUI scale without changing the draft", () -> {
            var before = settingsScreen().draft();
            mc.options.guiScale().set(1);
            mc.resizeDisplay();
            check(settingsScreen().hasDesktopInspector() && settingsScreen().usesDenseRows()
                    && settingsScreen().draft().equals(before), "Desktop layout lost its inspector, compact rows or draft");
        });
        action("select Sans in the desktop inspector", () -> {
            editWidget("Find family or category").setValue("Sans");
            check(settingsScreen().selectedFamily().equals("sans"), "Desktop inspector is not bound to Sans");
            editWidget("Find family or category").setValue("");
        });
        screenCapture("settings_mastery_wide");
        action("restore ordinary GUI scale and preserve pending settings", () -> {
            var before = settingsScreen().draft();
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            check(settingsScreen().draft().equals(before), "GUI scaling changed the settings draft");
        });
        action("owner applies world settings through actual payload", () -> clickWidget("Apply changes"));
        waitFor("owner settings apply is acknowledged", () -> !settingsScreen().pending()
                && settingsScreen().resultStatus().equals("applied")
                && settingsScreen().draft().npcMastery().mode() == PowerPolicy.MasteryMode.BALANCED);
        serverAction("owner payload commits the displayed world settings", p -> {
            var snapshot = PowerPolicyServer.snapshot(p);
            check(snapshot.canEdit() && snapshot.policy().npcMastery().mode() == PowerPolicy.MasteryMode.BALANCED
                    && snapshot.policy().npcPools().get(PowerPolicy.Rarity.COMMON) == createdPolicy.npcPools().get(PowerPolicy.Rarity.COMMON) + 1,
                    "The owner's editor payload did not commit its exact draft");
            savedPolicy = snapshot.policy();
            savedPolicyRevision = snapshot.revision();
            settingsEvidence.put("owner_packet_apply", true);
            settingsEvidence.put("applied_revision", snapshot.revision());
            settingsEvidence.put("applied_mastery_mode", snapshot.policy().npcMastery().mode().name());
            settingsEvidence.put("pages", List.of("AVAILABILITY", "AWAKENING", "MASTERY"));
        });
        action("return from world settings to pause menu", () -> clickWidget("Done"));
        action("resume from native pause menu", () -> clickWidget(Component.translatable("menu.returnToGame").getString()));
        waitFor("world resumed after policy editor", () -> mc.screen == null);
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
        waitFor("power settings ready for country entry", () -> mc.screen instanceof PowerSettingsScreen screen && !screen.pending());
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
        waitFor("settings ready for registered country ranking", () -> mc.screen instanceof PowerSettingsScreen screen && !screen.pending());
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
        action("open rejoined phone News tab",()->clickWidget("News"));
        screenCapture("phone_rejoined");
        if (ModList.get().isLoaded("hunter_society")) phoneHistoryPlan("rejoined");
        action("close rejoined phone",()->clickWidget("Close"));
        serverAction("restore original hand items after phone proof",PhoneClientProbe::cleanup);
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

    private void planFamilyGallery(){
        Set<String> legacy=Set.of("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");
        for(var skill:PowerCatalog.get().abilities().values()){
            if(legacy.contains(skill.id()))continue;
            String id=skill.id();
            boolean projectile=skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.PROJECTILE);
            // The projection authority has a real fast, single launched sword and barrier.
            // A 12-block target remains inside native aim/range while extending its visible
            // flight, independently of the ordinary projectile evidence contract.
            boolean projectionFormation=id.equals("weapon_projection_authority");
            serverAction("gallery setup "+id,p->{
                PowerCombat.clear(p);clearConstructs(p);clearTargets(p);
                p.serverLevel().getEntitiesOfClass(PowerDecoyEntity.class,p.getBoundingBox().inflate(96)).forEach(PowerDecoyEntity::discard);
                p.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,p.getBoundingBox().inflate(96)).forEach(PowerEffectEntity::discard);
                if(galleryOpponent!=null){var old=p.serverLevel().getEntity(galleryOpponent);if(old!=null)old.discard();galleryOpponent=null;}
                resetPosition(p);p.removeAllEffects();p.clearFire();p.setTicksFrozen(0);p.setHealth(p.getMaxHealth()*.5f);
                galleryBaseScale=p.getAttributeValue(Attributes.SCALE);
                vars(p).Player=skill.tier().equals("authority");vars(p).Level=vars(p).Player?100:1;vars(p).prevLevel=vars(p).Level;
                vars(p).PskillPage=1;vars(p).combatmode=true;
                PowerProfiles.assignForTest(p,PowerFamily.fromId(skill.family()).orElseThrow());
                PowerProfiles.ensureAwakening(p);
                check(NativeHunterAccess.equip(p,ability(id),1),"Cannot equip native gallery skill: "+id);
                AbilityCooldowns.clear(p,"huntersgates",id);
                var tool=new ItemStack(Items.IRON_SWORD);tool.setDamageValue(100);p.setItemInHand(InteractionHand.MAIN_HAND,tool);p.containerMenu.broadcastChanges();
                if(skill.steps().stream().anyMatch(s->s.integer("cleanse",0)>0))p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON,200));
                if(projectile)validateProjectileGalleryDistance(skill);
                // A nearby single-hit projectile can disappear before two client
                // ticks and a rendered frame overlap. Give its real trajectory
                // more room; never change the production speed or lifetime.
                if(projectionFormation){
                    var formation=skill.steps().stream().filter(s->s.type()==PowerCatalog.Operator.FORMATION).findFirst().orElseThrow();
                    double speed=formation.number("speed",1.25);
                    check(speed>0&&formation.integer("lifetime",70)>formation.integer("charge_ticks",16)+Math.ceil(12/speed)+2,
                            "Projection fixture target exceeds original formation lifetime");
                }
                spawnTarget(p,projectile?p.getZ()+GALLERY_PROJECTILE_DISTANCE:projectionFormation?p.getZ()+12:5);
                target(p).setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                galleryProjectileTarget=projectile?target(p):null;
                galleryTargetHealth=projectile?galleryProjectileTarget.getHealth():0;
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY)){
                    clearTargets(p);
                    var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                    var opponent=(net.solocraft.entity.HunterEntity)type.create(p.serverLevel());opponent.setNoAi(true);opponent.setNoGravity(true);opponent.setPos(.5,81,7);
                    opponent.getPersistentData().putString("huntersgates_family_v1","fire");NpcPowerProfiles.ensure(opponent);p.serverLevel().addFreshEntity(opponent);galleryOpponent=opponent.getUUID();
                    if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay")))check(PowerEngine.execute(p,PowerCatalog.get().abilities().get(skill.family()+"_1")),"Cannot prepare captured echo");
                }
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.KINETIC_RELEASE)){
                    check(PowerEngine.execute(p, PowerCatalog.get().abilities().get("kinetic_brace")),
                            "Cannot prepare the catalog Kinetic brace for real mitigation");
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
            action("gallery arm "+id,()->{
                mc.gui.clear();mc.gui.getChat().clearMessages(false);mc.gui.setOverlayMessage(Component.empty(),false);FamilyRenderAudit.reset(id);
                int kind=skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.PROJECTILE)?(skill.family().equals("sans")?PowerConstructEntity.BONE:PowerConstructEntity.SPELL)
                        :skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION)?PowerConstructEntity.SWORD
                        :skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM)?(skill.family().equals("sans")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM):-1;
                beginCapture("family_"+id,kind);captureSource=id;captureAfterFrames=worldFrames+(kind<0?3:0);
                if(kind==PowerConstructEntity.SPELL||kind==PowerConstructEntity.BONE)captureMinimumAge=2;
            });
            action("gallery native input "+id,()->{galleryInput=id;galleryInputStart=tick;mc.options.keyHotbarSlots[0].setDown(true);});
            serverAwait("gallery native cast "+id,p->{
                if(!cooldown(p,id))return false;
                var evidence=new LinkedHashMap<String,Object>();evidence.put("mana_before",galleryMana);evidence.put("mana_after",HunterMana.current(p));evidence.put("action_locked",com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(p));evidence.put("evolution_eligible",PowerEvolution.canUse(p,skill));evidence.put("runtime_states",PowerRuntime.activeCount(p));evidence.put("operation_states",PowerOperations.activeCount(p));
                evidence.put("base_scale",galleryBaseScale);evidence.put("source_fx",p.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,p.getBoundingBox().inflate(96),e->e.sourceAbility().equals(id)).size());galleryGameplay.put(id,evidence);
                if(projectile){
                    evidence.put("projectile_target_uuid",galleryProjectileTarget.getUUID().toString());
                    evidence.put("projectile_target_distance",GALLERY_PROJECTILE_DISTANCE);
                    evidence.put("target_health_before",galleryTargetHealth);
                    evidence.put("target_health_after",galleryProjectileTarget.getHealth());
                }
                check(HunterMana.current(p)<galleryMana,"Native gallery cast had no gameplay effect: "+id+" "+evidence);
                if(projectionFormation){
                    evidence.put("formation_target_distance",p.distanceTo(target(p)));
                    evidence.put("formation_native_constructs",p.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,p.getBoundingBox().inflate(96),
                            e->e.kind()==PowerConstructEntity.SWORD&&e.sourceAbility().equals(id)&&e.ownedBy(p)).stream()
                            .map(e->Map.of("visual_age",e.visualAge(),"position",List.of(e.getX(),e.getY(),e.getZ()),"flying",e.flying())).toList());
                }
                galleryCasts.add(id);return true;
            });
            action("gallery native input released "+id,()->{galleryInput=null;mc.options.keyHotbarSlots[0].setDown(false);});
            waitFor("gallery real render "+id,()->screenshots.containsKey("family_"+id)&&FamilyRenderAudit.saw(id));
            if(projectile)serverAwait("gallery real projectile damages target "+id,p->{
                check(galleryProjectileTarget!=null&&galleryProjectileTarget.getUUID().equals(targetId),
                        "Real projectile target was replaced before damage proof: "+id);
                float health=galleryProjectileTarget.getHealth();
                check(Float.isFinite(health)&&Float.isFinite(galleryTargetHealth)&&galleryTargetHealth>0,
                        "Invalid projectile target health: "+id);
                var evidence=galleryGameplay.get(id);
                check(evidence!=null,"Native projectile cast evidence is absent: "+id);
                evidence.put("target_health_after",health);
                if(health>=galleryTargetHealth)return false;
                evidence.put("target_damaged",true);
                return true;
            });
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM)){
                action("gallery beam arm "+id,()->check(screenshots.containsKey("firing_"+id)||("firing_"+id).equals(captureName),"Firing capture was not armed after the first gallery frame: "+id));
                waitFor("gallery beam firing "+id,()->screenshots.containsKey("firing_"+id));
            }
            if(id.equals("intangibility_1")){
                serverAction("phase wall fixture",p->{for(int x=-1;x<=1;x++)for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,2),Blocks.STONE.defaultBlockState());});
                action("phase forward native input down",()->{holdPhaseForward=true;mc.options.keyUp.setDown(true);});
                waitTicks("phase real movement through wall",25);
                action("phase forward native input up",()->{holdPhaseForward=false;mc.options.keyUp.setDown(false);});
                serverAction("phase native movement crosses solid wall",p->check(p.getZ()>3.3&&PowerOperations.phasing(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Native movement did not phase through the test wall: z="+p.getZ()));
                screenshot("phase_wall_passage",-1);
                waitTicks("phase lease expires after native movement",65);
                serverAction("phase restores native collision and gravity",p->{check(!p.noPhysics&&!p.isNoGravity()&&!PowerOperations.phasing(p)&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"Phase leaked collision, gravity or game mode");for(int x=-1;x<=1;x++)for(int y=81;y<=83;y++)p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,2),Blocks.AIR.defaultBlockState());});
                waitFor("phase client collision restores",()->mc.player!=null&&!mc.player.noPhysics&&!mc.player.isNoGravity());
            }
        }
        serverAction("restore native test progression after Authority gallery",p->{
            PowerCombat.clear(p);clearConstructs(p);clearTargets(p);p.removeAllEffects();p.setHealth(p.getMaxHealth());p.noPhysics=false;
            galleryProjectileTarget=null;
            if(galleryOpponent!=null){var old=p.serverLevel().getEntity(galleryOpponent);if(old!=null)old.discard();galleryOpponent=null;}
            vars(p).Player=false;vars(p).Level=1;vars(p).prevLevel=1;vars(p).syncPlayerVariables(p);
        });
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

    private void prepareFamily(PowerFamily family) {
        serverAction("prepare " + family.id() + " fixture", p -> {
            clearConstructs(p);
            clearTargets(p);
            resetPosition(p);
            PowerProfiles.assignForTest(p, family);
            vars(p).PskillPage = 1;
            vars(p).combatmode = true;
            refill(p);
            for (var ability : PowerAbilities.forFamily(family)) AbilityCooldowns.clear(p, "huntersgates", ability.id());
        });
        waitFor(family.id() + " native skills synchronized", () -> clientVars() != null && clientVars().combatmode
                && clientVars().PskillPage == 1 && PowerAbilities.forFamily(family).stream()
                        .filter(a->!com.huntersandgates.platform.PowerCatalog.get().abilities().get(a.id()).tier().equals("authority"))
                        .allMatch(a -> NativeHunterAccess.hasLearned(mc.player, a.name())));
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

    private void controlReviewPlan(){
        action("open settings for native control review",()->ControlReviewProbe.begin(mc));
        waitFor("control review settings receive native world snapshot",()->mc.screen instanceof PowerSettingsScreen screen
                &&!screen.pending()&&screen.resultStatus().equals("loaded"));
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
                &&(page==1?"huntersgates:bone_barrage".equals(NativeCombatPresentation.drawnBadges().get("1"))
                        :"huntersgates:gaster_blaster".equals(NativeCombatPresentation.drawnBadges().get("16")))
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
    private void screenshot(String name, int kind) {
        action("request " + name + " screenshot", () -> beginCapture(name, kind));
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }
    private void beginCapture(String name, int kind) {
        if (kind == NATIVE_LOOT_CAPTURE) {
            cameraBeforeLootCapture = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        } else if(!name.equals("tournament_arena"))mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        captureSource=null;
        captureName = name;
        if(name.equals("tournament_arena"))arenaClearTick=arenaClearWorldFrame=-1;
        captureKind = kind;
        captureMinimumAge = isNpcBeamCapture(name) ? 0
                : kind == PowerConstructEntity.SWORD ? 6 : kind >= 0 ? 4 : 0;
        captureAfterFrames = kind == -2 ? renderedFrames + 2
                : worldFrames + (kind < 0 && kind != KINETIC_EFFECT_CAPTURE ? 4 : 0);
        captureViewApplied = false;
        frameSourceConstructAge=frameSourceVisualAge=frameVisibleSourceConstructAge=-1;
        check(captureDiagnostics.containsKey(name)||captureDiagnostics.size()<MAX_CAPTURE_DIAGNOSTICS,
                "Bounded capture diagnostic limit exceeded: "+name);
        captureDiagnostics.put(name,new CaptureDiagnostics(kind));
    }

    private void captureView(ViewportEvent.ComputeCameraAngles event) {
        if (finished || captureName == null
                || captureKind < 0 && captureSource == null && captureKind != KINETIC_EFFECT_CAPTURE && captureKind != NATIVE_LOOT_CAPTURE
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

    private void disconnectTestWorld() {
        // Match vanilla PauseScreen: close the actual transport first.
        // Minecraft.disconnect alone waits for a server that was never notified.
        if (mc.level != null) mc.level.disconnect();
        mc.disconnect(new TitleScreen());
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
    private Husk target(ServerPlayer p) {
        return (Husk) p.serverLevel().getEntity(targetId);
    }
    private static void clearTargets(ServerPlayer p) {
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
                    finished = true;
                    report("passed", null);
                    LOG.info("HUNTERS_GATES_CLIENT_SMOKE_PASSED: {} checks, {} screenshots", passed.size(), screenshots.size());
                    mc.stop();
                    return;
                }
                LOG.info("Client verification: {}", current.name());
                stepStart = System.nanoTime();
                // Retain progress even if a synchronous upstream operation stalls.
                report("running", null);
                current.begin().run();
            }
            if (current.done().getAsBoolean()) {
                passed.add(current.name());
                current = null;
                if (mc.screen != null) lastGuiStepFrame = renderedFrames;
            } else if (System.nanoTime() - stepStart > 120_000_000_000L) {
                throw new IllegalStateException("Timed out: " + current.name() + "; screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName()));
            }
        } catch (Throwable error) {
            fail(error);
        } finally {
            inTick = false;
        }
    }

    private void worldRendered(RenderLevelStageEvent event) {
        if (finished || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null || mc.player == null) return;
        worldFrames++;
        MonsterClientProbe.frame(event.getFrustum());
        SanctuaryClientProbe.frame(event.getFrustum());
        long now=System.nanoTime();
        if(previousFrame!=0&&frameIntervals.size()<20000)frameIntervals.add((now-previousFrame)/1e6);
        previousFrame=now;
        frameKinds = 0;
        frameConstructAge = 0;
        frameSourceConstructAge=frameSourceVisualAge=frameVisibleSourceConstructAge=-1;
        frameGalleryBeamLength = 0;
        frameNpcConstructAge = 0;
        frameNpcBeamLength = 0;
        frameNpcWaveId = null;
        frameNpcWaveAge = frameNpcWaveLifetime = 0;
        frameNpcWaveRadius = 0;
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
            if (entity instanceof PowerConstructEntity construct && event.getFrustum().isVisible(construct.getBoundingBoxForCulling().inflate(1))) {
                if(directionalCapture(captureName)&&!construct.getUUID().equals(directionalSkull))continue;
                // Correlate the native NPC capture with the exact construct
                // observed on the server, not any player cast in the same scene.
                if (isNpcBeamCapture(captureName) && !construct.getUUID().equals(npcBeamId(captureName))) continue;
                if (isNpcBeamCapture(captureName)) {
                    frameNpcConstructAge = construct.visualAge();
                    frameNpcBeamLength = construct.beamLength();
                }
                check(mc.getEntityRenderDispatcher().getRenderer(construct) instanceof PowerConstructRenderer,
                        "Synchronized construct is missing its production renderer");
                renderKinds.add(construct.kind());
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
            } else if (entity instanceof PowerEffectEntity effect && "npc_kinetic_release".equals(captureName)
                    && effect.getUUID().equals(NativeKineticClientProbe.observedEffectId())
                    && effect.style() == PowerEffectEntity.WAVE && event.getFrustum().isVisible(effect.getBoundingBoxForCulling())) {
                check(mc.getEntityRenderDispatcher().getRenderer(effect) instanceof PowerEffectRenderer,
                        "Synchronized Kinetic wave is missing its production renderer");
                frameNpcWaveId = effect.getUUID();
                frameNpcWaveAge = effect.age();
                frameNpcWaveLifetime = effect.lifetime();
                frameNpcWaveRadius = effect.radius();
            }
        }
    }

    private void frameRendered(RenderFrameEvent.Post event) {
        renderedFrames++;
        if(!finished){try{NativeParkourProbe.frame(mc,output);NativeCameraProbe.frame(mc,output);LiveDefenseProbe.frame(mc,output);NativeHandLifecycleProbe.frame(mc,output);Phase2RenderBudgetProbe.frame(mc,output);}catch(RuntimeException ex){fail(ex);return;}}
        boolean guiCapture = captureKind == -2;
        if (finished || captureName == null) return;
        boolean nativeVaultCapture=guiCapture&&SanctuaryClientProbe.vaultCaptureReady(captureName);
        var diagnostic=captureDiagnostics.get(captureName);
        if(diagnostic!=null)diagnostic.observe(captureSource,captureMinimumAge,frameConstructAge,
                frameSourceConstructAge,frameSourceVisualAge,frameVisibleSourceConstructAge,
                captureSource!=null&&FamilyRenderAudit.inFrame(captureSource));
        // Keep the capture armed while a late native announcement plays. The
        // bounded step timeout and the final actual-frame assertions still apply.
        if("tournament_arena".equals(captureName)&&!arenaCaptureReady()){
            captureRejected(nativeCinematicState().clear()?CaptureBlocker.WORLD_SETTLING:CaptureBlocker.NATIVE_ANNOUNCEMENT);
            return;
        }
        if (guiCapture) {
            if (!(mc.screen instanceof PowerSettingsScreen || mc.screen instanceof CountryScreen || mc.screen instanceof SocietyScreen
                    || mc.screen instanceof HunterTabletScreen || mc.screen instanceof HistoryArchiveScreen || mc.screen instanceof PhoneScreen
                    || phoneScreen("PhoneFinanceScreen") || phoneScreen("PhoneTransactionScreen") || nativeVaultCapture
                    || mc.screen instanceof com.huntersandgates.client.PhoneMapScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.SocietyActionScreen
                    || mc.screen instanceof com.huntersandgates.client.settings.SocietyDetailScreen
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
                    || mc.screen instanceof com.huntersandgates.client.settings.NewsArticleScreen || isNativeHubScreen())) {captureRejected(CaptureBlocker.GUI_SCREEN);return;}
            if(renderedFrames<captureAfterFrames){captureRejected(CaptureBlocker.GUI_SETTLING);return;}
        } else {
            if(mc.level==null){captureRejected(CaptureBlocker.WORLD_ABSENT);return;}
            if(mc.screen!=null){captureRejected(CaptureBlocker.SCREEN_OPEN);return;}
            if(worldFrames<captureAfterFrames){captureRejected(CaptureBlocker.WORLD_SETTLING);return;}
        }
        if (captureKind >= 0 && (frameKinds & (1 << captureKind)) == 0) {captureRejected(CaptureBlocker.KIND_NOT_VISIBLE);return;}
        if (captureKind >= 0 && !captureViewApplied) {captureRejected(CaptureBlocker.CAMERA_NOT_APPLIED);return;}
        if(captureSource!=null&&!FamilyRenderAudit.inFrame(captureSource)){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
        if(captureSource!=null){
            var skill=PowerCatalog.get().abilities().get(captureSource);
            if(captureKind==PowerConstructEntity.SPELL&&!FamilyRenderAudit.inFrame(captureSource,skill.family(),"projectile")){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
            if(captureKind==PowerConstructEntity.SPELL_BEAM&&!FamilyRenderAudit.inFrame(captureSource,skill.family(),"beam_charging")&&!FamilyRenderAudit.inFrame(captureSource,skill.family(),"beam_firing")){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
            if(captureName.startsWith("firing_")&&(frameGalleryBeamLength<=0||!FamilyRenderAudit.inFrame(captureSource,skill.family(),skill.family().equals("sans")?"legacy_construct_2":"beam_firing"))){captureRejected(CaptureBlocker.SOURCE_NOT_DRAWN);return;}
        }
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.TRANSFORMATION&&s.parameters().containsKey("scale")).anyMatch(s->Math.abs(mc.player.getAttributeValue(Attributes.SCALE)-galleryBaseScale*s.number("scale",1))>.01)){captureRejected(CaptureBlocker.TRANSFORMATION_NOT_SYNCED);return;}
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.SUMMON).anyMatch(s->!galleryNativeModels.getOrDefault(captureSource,Set.of()).contains(s.text("entity","")))){captureRejected(CaptureBlocker.SUMMON_NOT_VISIBLE);return;}
        if (captureName.startsWith("monster_") && !MonsterClientProbe.frameReady()) {captureRejected(CaptureBlocker.MONSTER_NOT_READY);return;}
        if (captureMinimumAge > frameConstructAge) {captureRejected(CaptureBlocker.CONSTRUCT_TOO_YOUNG);return;}
        if(directionalCapture(captureName)){
            if(directionalSkull==null||SansFacingAudit.current(directionalSkull).isEmpty()){captureRejected(CaptureBlocker.DIRECTIONAL_POSE_NOT_READY);return;}
            if(directionalTarget?frameConstructAge<24||frameGalleryBeamLength<=0:frameConstructAge>=24){captureRejected(CaptureBlocker.DIRECTIONAL_PHASE_NOT_READY);return;}
        }
        if (isNpcBeamCapture(captureName)
                && (frameNpcConstructAge < npcBeamChargeTicks() || frameNpcBeamLength <= 0)) {captureRejected(CaptureBlocker.NPC_BEAM_NOT_FIRING);return;}
        if (captureKind == KINETIC_EFFECT_CAPTURE && (!captureViewApplied || frameNpcWaveId == null
                || frameNpcWaveAge < 2 || frameNpcWaveAge >= Math.min(9, frameNpcWaveLifetime))) {captureRejected(CaptureBlocker.NPC_WAVE_NOT_READY);return;}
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
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                // A deliberately limited dashboard palette is not a blank frame.
                // Use spatial contrast for our opaque, flat screens; preserve
                // the existing >32-color guard for every world and donor capture.
                boolean flatDashboard=guiCapture&&!isNativeHubScreen()&&!nativeVaultCapture;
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
                image.writeToFile(output.resolve(name + ".png"));
                check(image.getWidth()>=640&&image.getHeight()>=360&&
                        (flatDashboard?colors.size()>=5&&contrastCells>=6&&activeRows>=2&&activeColumns>=2:colors.size()>32),
                        "Framebuffer is too small or blank: "+name+" colors="+colors.size()+" contrastCells="+contrastCells
                                +" rows="+activeRows+" columns="+activeColumns);
                Map<String, Object> capture = new LinkedHashMap<>();
                capture.put("filename", name + ".png");
                capture.put("width", image.getWidth());
                capture.put("height", image.getHeight());
                capture.put("sampled_colors", colors.size());
                if(flatDashboard){
                    capture.put("dashboard_contrast_cells",contrastCells);
                    capture.put("dashboard_contrast_rows",activeRows);
                    capture.put("dashboard_contrast_columns",activeColumns);
                }
                if (mc.player != null) capture.put("client_actor_scale", mc.player.getAttributeValue(Attributes.SCALE));
                capture.put("world_frame", worldFrames);
                capture.put("construct_kind", captureKind);
                capture.put("construct_age", isNpcBeamCapture(name) ? frameNpcConstructAge : frameConstructAge);
                if(name.startsWith("sanctuary_"))capture.put("sanctuary",SanctuaryClientProbe.captureProof(name));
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
                    capture.put("render_component",PowerCatalog.get().abilities().get(captureSource).family().equals("sans")?"legacy_construct_2":"beam_firing");
                }
                capture.put("viewpoint", guiCapture ? "native game screen" : captureKind == NATIVE_LOOT_CAPTURE
                        ? "test-only close first-person item view; reward unchanged"
                        : captureKind >= 0 || captureKind == KINETIC_EFFECT_CAPTURE || captureSource != null
                        ? "test-only oblique viewport; player aim unchanged" : "normal third-person");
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
                if (captureKind == KINETIC_EFFECT_CAPTURE) {
                    capture.put("actor", "managed_native_npc");
                    capture.put("effect_uuid", frameNpcWaveId.toString());
                    capture.put("effect_style", PowerEffectEntity.WAVE);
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
                    if (mc.screen instanceof PowerSettingsScreen screen) {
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
                screenshots.put(name, Map.copyOf(capture));
            }
            if(diagnostic!=null)diagnostic.captured=true;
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
            captureSource = null;
            restoreLootCamera();
        } catch (Throwable error) { fail(error); }
    }

    private void restoreLootCamera() {
        if (cameraBeforeLootCapture != null) {
            mc.options.setCameraType(cameraBeforeLootCapture);
            cameraBeforeLootCapture = null;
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
        DIRECTIONAL_POSE_NOT_READY,DIRECTIONAL_PHASE_NOT_READY,MONSTER_NOT_READY
    }

    /** Fixed counters only: no unbounded per-frame or per-entity diagnostic log. */
    private static final class CaptureDiagnostics {
        private final int kind;
        private final Map<CaptureBlocker,Integer> firstRejections=new LinkedHashMap<>();
        private String source;
        private CaptureBlocker lastRejection;
        private int frames,sourceDrawFrames,sourceVisibleFrames,minimumAge;
        private int maxConstructAge=-1,maxSourceClientAge=-1,maxSourceServerAge=-1,maxVisibleSourceClientAge=-1;
        private boolean recordingFrame,saturated,captured;
        private CaptureDiagnostics(int kind){this.kind=kind;}
        private void observe(String source,int minimumAge,int constructAge,int sourceClientAge,
                             int sourceServerAge,int visibleSourceAge,boolean sourceDrawn){
            recordingFrame=frames<MAX_CAPTURE_DIAGNOSTIC_FRAMES;
            if(!recordingFrame){saturated=true;return;}
            frames++;
            this.source=source;this.minimumAge=minimumAge;
            maxConstructAge=Math.max(maxConstructAge,constructAge);
            maxSourceClientAge=Math.max(maxSourceClientAge,sourceClientAge);
            maxSourceServerAge=Math.max(maxSourceServerAge,sourceServerAge);
            maxVisibleSourceClientAge=Math.max(maxVisibleSourceClientAge,visibleSourceAge);
            if(sourceDrawn)sourceDrawFrames++;
            if(visibleSourceAge>=0)sourceVisibleFrames++;
        }
        private void reject(CaptureBlocker blocker){
            if(!recordingFrame)return;
            firstRejections.merge(blocker,1,Integer::sum);lastRejection=blocker;
        }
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

    private void fail(Throwable error) {
        if (finished) return;
        finished = true;
        try {
            Files.createDirectories(output);
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(output.resolve("failure-frame.png"));
            }
        } catch (Throwable captureError) { LOG.warn("Cannot retain failed client framebuffer", captureError); }
        restoreLootCamera();
        restoreArenaCamera();
        NativeParkourProbe.cleanup(mc);NativeCameraProbe.cleanup(mc);LiveDefenseProbe.cleanupKeys();NativeHandLifecycleProbe.cleanup(mc);AppearancePanelProbe.cleanup(mc);ControlReviewProbe.cleanup(mc);
        galleryInput=null;holdNativeUse=false;holdPhaseForward=false;mc.options.keyHotbarSlots[0].setDown(false);mc.options.keyUse.setDown(false);mc.options.keyUp.setDown(false);
        LOG.error("HUNTERS_GATES_CLIENT_SMOKE_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        mc.stop();
    }

    private void report(String status, String error) {
        try {
            Files.createDirectories(output);
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("schema", 1);
            evidence.put("status", status);
            evidence.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            evidence.put("catalog_sha256",PowerCatalog.fingerprint());
            evidence.put("recorded_at", Instant.now().toString());
            evidence.put("input", "synthetic native-widget clicks/edits and KeyMapping transitions through native SLR mixin and local network connection");
            evidence.put("fixture", "isolated flat survival world; native class setup is test-only; Authority gallery temporarily sets native System/level 100 on this disposable player and restores both before reconnect");
            evidence.put("human_visual_acceptance", "not_claimed");
            evidence.put("physical_keyboard_and_epic_fight_guard", "not_claimed");
            evidence.put("world_frames", worldFrames);
            evidence.put("camera_type",mc.options.getCameraType().name());
            if(mc.player!=null)evidence.put("player_aim",List.of(mc.player.getYRot(),mc.player.getXRot()));
            if(!frameIntervals.isEmpty()){
                var samples=frameIntervals.stream().sorted().toList();
                evidence.put("frame_intervals_ms",Map.of("samples",samples.size(),"mean",samples.stream().mapToDouble(Double::doubleValue).average().orElse(0),"p95",samples.get((int)((samples.size()-1)*.95)),"p99",samples.get((int)((samples.size()-1)*.99)),"max",samples.getLast(),"scope","30 FPS capped integrated-client smoke including setup/reconnect; diagnostic, not steady-state FPS"));
            }
            evidence.put("compatibility_mods",Map.of("epicfight",net.neoforged.fml.ModList.get().isLoaded("epicfight"),"wom",net.neoforged.fml.ModList.get().isLoaded("wom")));
            evidence.put("observed_render_types", renderKinds.stream().sorted().toList());
            evidence.put("family_render_audit",FamilyRenderAudit.snapshot());
            evidence.put("family_native_casts",galleryCasts.stream().sorted().toList());
            evidence.put("family_gameplay",galleryGameplay);
            evidence.put("family_native_models",galleryNativeModels);
            evidence.put("phase2_appearance", Phase2AppearanceProbe.evidence());
            evidence.put("phase2_parkour",NativeParkourProbe.evidence());
            evidence.put("phase2_camera",NativeCameraProbe.evidence());
            evidence.put("phase2_live_defense",LiveDefenseProbe.evidence());
            evidence.put("phase2_hand_lifecycle",NativeHandLifecycleProbe.evidence());
            evidence.put("phase2_controls",ControlReviewProbe.evidence());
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
            evidence.put("phone",PhoneClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("monster_response",NativeSocietyMonsterClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) {
                evidence.put("society_services", NativeSocietyServicesClientProbe.evidence());
                evidence.put("world_history", NativeHistoryClientProbe.evidence());
                evidence.put("player_academy",NativePlayerAcademyClientProbe.evidence());
                evidence.put("guild_administration",NativeGuildAdministrationClientProbe.evidence());
            }
            if (ModList.get().isLoaded("hunter_society")) evidence.put("tournaments", NativeTournamentClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("tournament_npc_enrollment",NativeTournamentEnrollmentClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) evidence.put("gate_access", NativeGateRightsClientProbe.evidence());
            if (ModList.get().isLoaded("hunter_society")) {
                evidence.put("npc_combat", NativeSocietyClientProbe.combatEvidence());
                evidence.put("npc_kinetic", NativeKineticClientProbe.evidence());
                evidence.put("npc_squad", NativeSquadClientProbe.evidence());
                evidence.put("native_presentation", NativePresentationClientProbe.evidence());
            }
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
