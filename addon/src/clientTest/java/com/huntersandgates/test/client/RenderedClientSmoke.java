package com.huntersandgates.test.client;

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
import com.huntersandgates.client.appearance.AppearanceScreen;
import com.huntersandgates.client.PowerConstructRenderer;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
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
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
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
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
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
@Mod(value = "huntersgates_client_test", dist = Dist.CLIENT)
public final class RenderedClientSmoke {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "hunters-gates-client-smoke";
    private static final ResourceLocation MANTLE = ResourceLocation.fromNamespaceAndPath("huntersgates", "lightning_mantle");
    private final Minecraft mc = Minecraft.getInstance();
    private final CityResourceSmoke cityPacks=new CityResourceSmoke(mc);
    private final EquipmentResourceSmoke equipmentPilot=new EquipmentResourceSmoke(mc);
    private final NativeEpicTrailSmoke epicTrails=new NativeEpicTrailSmoke(mc);
    private final NativeWomTrailSmoke womTrails=new NativeWomTrailSmoke(mc);
    private final AnimatedArmorSmoke animatedArmor=new AnimatedArmorSmoke(mc);
    private int nextTrailAttack;
    private final ShaderSmokeEnvironment shaderEnvironment=new ShaderSmokeEnvironment();
    private final VeilLightingProbe veilProbe=new VeilLightingProbe();
    private UUID lightingSource;
    private Vec3 lightingDeparture,lightingArrival;
    private UUID lightingShortcutSource;
    private UUID nativeRedGateSource,nativePortalVariantSource;
    private final Map<String,Map<String,Object>> nativePortalReceipts=new LinkedHashMap<>();
    private Map<String,Object> nativeSlsIcons=Map.of();
    private Map<String,Object> nativeSlsWindowEvidence=Map.of();
    private final NativeSlsWindowSmoke nativeSlsWindow=new NativeSlsWindowSmoke(mc);
    private final Map<String,Integer> iconCellEvidence=new LinkedHashMap<>();
    private final Map<String,Integer> societyFrameEvidence=new LinkedHashMap<>();
    private final Queue<Step> steps = new ArrayDeque<>();
    private final List<String> passed = new ArrayList<>();
    private final Map<String, Object> screenshots = new LinkedHashMap<>();
    private final Set<Integer> renderKinds = new HashSet<>();
    private final Path output;
    private Step current;
    private long stepStart;
    private long totalStart = System.nanoTime();
    private int tick;
    private int worldFrames;
    private long previousFrame;
    private final List<Double> frameIntervals=new ArrayList<>();
    private final Map<String,Object> beamGeometry=new LinkedHashMap<>();
    private int frameKinds;
    private int frameConstructAge;
    private boolean frameCrimsonBlaster,frameCrimsonBone,frameFiringBlaster;
    private boolean observedCrimsonEyeCue;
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
    private int captureKind = -1;
    private int captureMinimumAge;
    private boolean captureViewApplied;
    private boolean inTick;
    private boolean finished;
    private boolean reloading;
    private UUID playerId;
    private UUID targetId;
    private double manaBefore;
    private double zBefore;
    private String savedFamily;
    private String savedClass;
    private String savedRank;

    public RenderedClientSmoke() {
        if (!Boolean.getBoolean("huntersgates.clientSmoke")) {
            throw new IllegalStateException("The client test mod may only run in its isolated Gradle test profile.");
        }
        output = mc.gameDirectory.toPath().resolve("client-evidence");
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        NeoForge.EVENT_BUS.addListener(this::captureView);
        NeoForge.EVENT_BUS.addListener(equipmentPilot::observed);
        NeoForge.EVENT_BUS.addListener(NativeEpicTrailSmoke::startFrame);
        NeoForge.EVENT_BUS.addListener(NativeWomTrailSmoke::startFrame);
        plan();
        report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
        action("verify actual renderer environment at title",()->{
            if(VeilLightingProbe.requested())veilProbe.verifyEnvironment();
            else shaderEnvironment.sample("title");
        });
        action("create isolated flat survival world", () -> {
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4);
            mc.options.simulationDistance().set(5);
            mc.options.framerateLimit().set(30);
            mc.options.enableVsync().set(false);
            mc.options.guiScale().set(2);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            var settings = new LevelSettings("Hunters and Gates client verification", GameType.SURVIVAL,
                    false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(4781901L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), new TitleScreen());
        });
        waitFor("singleplayer joined", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        action("verify actual renderer environment after join",()->{
            if(VeilLightingProbe.requested())veilProbe.verifyEnvironment();
            else shaderEnvironment.sample("joined");
        });
        action("retain client identity", () -> playerId = mc.player.getUUID());
        if(ShaderSmokeEnvironment.equipmentRequested()){
            planEquipmentShaderOnly();
            return;
        }
        if(!VeilLightingProbe.requested()){
            action("optional lighting is safely disabled without Veil",()->{
                check(!net.neoforged.fml.ModList.get().isLoaded("veil"),
                        "The ordinary integrated candidate must not install Veil");
                check(!com.huntersandgates.client.appearance.ClientPowerLights.isEnabled(),"Optional lights enabled by default");
                String status=com.huntersandgates.client.appearance.ClientPowerLights.set(true);
                check(status.contains("not installed")
                        &&!com.huntersandgates.client.appearance.ClientPowerLights.isEnabled()
                        &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0,
                        "Missing optional backend did not fail closed");
            });
            action("local eye anchor persists and resets without changing default placement",()->{
                var anchor=new com.huntersandgates.appearance.EyeAnchor(.25,.56,.8);
                check(com.huntersandgates.client.appearance.ClientEyePlacement.set(anchor),"Cannot save local eye anchor");
                check(com.huntersandgates.client.appearance.ClientEyePlacement.forPlayer(mc.player).equals(anchor),
                        "Local renderer does not receive the saved anchor");
                var stored=mc.gameDirectory.toPath().resolve("config/huntersgates-eye-placement.txt");
                check(com.huntersandgates.appearance.EyeAnchorStore.load(stored).equals(anchor)
                        &&com.huntersandgates.client.appearance.ClientEyePlacement.forPlayer(null)
                        .equals(com.huntersandgates.appearance.EyeAnchor.DEFAULT),"Eye placement did not retain default fallback");
                check(com.huntersandgates.client.appearance.ClientEyePlacement.set(com.huntersandgates.appearance.EyeAnchor.DEFAULT),
                        "Cannot restore standard eye anchor before actual blaster capture");
            });
        }
        serverAction("unawakened command rejects assignment", p -> {
            check(!NativeHunterAccess.isAwakened(p), "Fresh survival fixture must be unawakened");
            check(!NativeHunterAccess.isSystemPlayer(p), "Fresh survival fixture must not own the System");
            try {
                int result = p.server.getCommands().getDispatcher().execute("hunterpowers assign @s sans", p.createCommandSourceStack().withPermission(2));
                check(result == 0 && PowerProfiles.family(p).isEmpty(), "Assignment must require native awakening");
            } catch (Exception error) { throw new IllegalStateException(error); }
            prepareArena(p);
            check(HunterClassRegistry.assign(p, HunterClassRegistry.FIGHTER), "Test-only native class setup failed");
            vars(p).Intelligence = 100;
            vars(p).Player = false;
            vars(p).PskillPage = 1;
            vars(p).combatmode = false;
            PowerProfiles.assignForTest(p, PowerFamily.SANS);
            refill(p);
            manaBefore = HunterMana.current(p);
        });
        waitFor("native skills synchronize before System unlock", () -> clientVars() != null
                && !clientVars().Player && !clientVars().combatmode
                && NativeHunterAccess.hasLearned(mc.player, ability("bone_barrage"))
                && ability("bone_barrage").equals(NativeHunterAccess.equipped(mc.player, 1)));
        if(VeilLightingProbe.requested()){planVeilLighting();return;}
        action("request actual appearance editor through client command",
                () -> mc.player.connection.sendCommand("hunterappearance edit"));
        waitFor("appearance editor opens via owner payload", () -> mc.screen instanceof AppearanceScreen);
        action("select Crimson through appearance editor widget", () -> pressAppearanceButton("Crimson"));
        action("submit appearance draft through Apply widget", () -> pressAppearanceButton("Apply"));
        serverAwait("appearance editor saves Crimson via owner payload",
                p -> AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")));
        waitFor("appearance editor receives authoritative save acknowledgment",
                () -> mc.screen instanceof AppearanceScreen && appearanceButton("Revert").active
                        && !appearanceButton("Apply").active);
        screenshot("appearance_studio", -1);
        action("close appearance editor", () -> pressAppearanceButton("Close"));
        waitFor("appearance editor returns to gameplay", () -> mc.screen == null);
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

        castWithCapture("bone_barrage", 1, PowerConstructEntity.BONE);
        serverAction("survival cast consumes native mana", p -> {
            check(HunterMana.current(p) < manaBefore, "Survival bone cast did not consume native mana");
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
        // Software OpenGL can miss a seven-tick beam while reading a prior
        // screenshot. Slow only the disposable shader fixture's simulation
        // clock; do not change the ability's actual tick durations or cooldowns.
        if(shaderEnvironment.usesActiveShaders())
            serverAction("slow isolated shader fixture for transient captures",p->fixtureTickRate(p,5));
        castWithCapture("gaster_blaster", 8, PowerConstructEntity.BLASTER);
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
        screenshot("shortcut", -1);
        if(shaderEnvironment.usesActiveShaders())
            serverAction("restore normal isolated simulation rate",p->fixtureTickRate(p,20));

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
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
            p.getInventory().selected = 0;
            p.containerMenu.broadcastChanges();
        });
        waitFor("shield equipment synchronized", () -> mc.player != null && mc.player.getMainHandItem().is(Items.SHIELD));
        action("hold native use key", () -> { mc.options.keyUse.setDown(true); KeyMapping.click(mc.options.keyUse.getKey()); });
        serverAwait("native shield enters blocking state", ServerPlayer::isBlocking);
        serverAction("real damage event credits guard energy", p -> {
            p.hurt(p.damageSources().mobAttack(target(p)), 12.0f);
            check(PowerCombat.kineticEnergy(p) > 0, "Actual shield block did not credit kinetic energy");
        });
        action("release native use key", () -> mc.options.keyUse.setDown(false));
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

        prepareFamily(PowerFamily.SANS);
        serverAction("save native progress before reconnect", p -> {
            clearTargets(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            savedFamily = p.getData(PowerProfiles.FAMILY);
            savedClass = NativeHunterAccess.hunterClass(p).toString();
            savedRank = NativeHunterAccess.rank(p);
            check(!NativeHunterAccess.isSystemPlayer(p), "Power tests must not grant System eligibility");
        });
        castWithCapture("gaster_blaster", 3, PowerConstructEntity.BLASTER, "reconnect_gaster_fixture");
        action("save and disconnect actual singleplayer session", () -> {
            reloading = true;
            disconnectTestWorld();
        });
        waitFor("world fully disconnected", () -> mc.player == null && mc.level == null && mc.getSingleplayerServer() == null);
        action("reopen saved test world", () -> mc.createWorldOpenFlows().openWorld(WORLD, () -> fail(new IllegalStateException("Saved client test world did not reopen"))));
        waitFor("saved singleplayer rejoins", () -> mc.player != null && mc.level != null && mc.getSingleplayerServer() != null && mc.screen == null);
        serverAction("family and native progress survive actual reconnect", p -> {
            check(savedFamily.equals(p.getData(PowerProfiles.FAMILY)), "Family changed after saving and reconnecting");
            check(AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")), "Saved cosmetic profile changed after reconnect");
            check(savedClass.equals(NativeHunterAccess.hunterClass(p).toString()), "Native class changed after reconnect");
            check(savedRank.equals(NativeHunterAccess.rank(p)), "Native rank changed after reconnect");
            check(NativeHunterAccess.hasLearned(p, ability("gaster_blaster")), "Native learned skill was not saved");
            check(!NativeHunterAccess.isSystemPlayer(p), "Reconnect unexpectedly granted the native System");
            check(constructs(p) == 0, "Transient constructs restored from save");
            check(PowerCombat.kineticEnergy(p) == 0, "Transient energy restored from save");
        });
        serverAction("appearance palette survives actual reconnect", p -> {
            check(AppearanceProfiles.saved(p).equals(SansAppearance.preset("crimson")), "Crimson did not survive actual save/reconnect");
        });
        waitFor("saved native skills synchronize again", () -> NativeHunterAccess.hasLearned(mc.player, ability("gaster_blaster")));
        action("verify actual renderer environment after reconnect",()->shaderEnvironment.sample("reconnected"));
        screenshot("reconnected", -1);
        // Shader-free rendering already had a verified gallery viewpoint.
        // Do not change its background/exposure to solve a shader-only issue.
        if(shaderEnvironment.usesActiveShaders()){
            // Isolated neutral backdrop; neither player body nor sky/HUD may
            // substitute for the actual upper red and lower cyan effect pixels.
            serverAction("prepare neutral gallery backdrop",p->{
                resetPosition(p);
                for(int x=-10;x<=10;x++)for(int y=81;y<=91;y++)
                    p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,7),Blocks.GRAY_CONCRETE.defaultBlockState());
            });
            action("select fixed first person gallery viewpoint",()->{
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui=true;
                mc.gui.getChat().clearMessages(false);
            });
            waitFor("neutral gallery backdrop synchronized",()->mc.level.getBlockState(new BlockPos(0,83,7)).is(Blocks.GRAY_CONCRETE)
                    &&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.04
                    &&galleryBasis().forward().z>.99);
        }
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
            check(ClientVisualSettings.set(VisualQuality.BALANCED), "Could not restore Balanced quality");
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
        action("clear isolated gate gallery", () -> {gateGallery=-1;mc.options.hideGui=false;});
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
        action("open actual optional native gate entry screen with disclosed rank",()->{
            check(com.huntersandgates.client.appearance.NativeGateScreenBridge.isSupported(),
                    "Actual native gate screen JAR did not match reviewed bytes");
            // Test-only payload, not a new gate or a claim about an actual
            // provider-generated server rank. The real screen constructor,
            // optional mixin and render event must all execute.
            var payload=new net.minecraft.nbt.CompoundTag();
            payload.putString("gateRankLabel","S");
            payload.putString("gateName","Native gate presentation fixture");
            payload.putString("gateId",java.util.UUID.randomUUID().toString());
            payload.putInt("gateRank",6);
            payload.putString("status","BREAK"); // unreviewed metadata must be ignored
            try{
                Class<?> type=Class.forName(com.huntersandgates.client.appearance.NativeGateScreenBridge.NATIVE_SCREEN);
                var screen=(net.minecraft.client.gui.screens.Screen)type.getConstructor(net.minecraft.nbt.CompoundTag.class)
                        .newInstance(payload);
                mc.setScreen(screen);
            }catch(ReflectiveOperationException error){throw new IllegalStateException("Native gate screen constructor fixture failed",error);}
        });
        waitFor("actual gate screen exposes only its reported rank",()->{
            var snapshot=com.huntersandgates.client.appearance.NativeGateScreenBridge.snapshot(mc.screen).orElse(null);
            return snapshot!=null&&snapshot.appearance().rank()==GateAppearance.Rank.S
                    &&snapshot.appearance().kind()==GateAppearance.Kind.UNKNOWN
                    &&snapshot.appearance().state()==GateAppearance.State.UNKNOWN
                    &&snapshot.reportedBreakTicks().isEmpty();
        });
        screenshot("native_gate_rank_badge",-1);
        action("close native gate display without entry",()->mc.setScreen(null));
        waitFor("native gate display closes without action",()->mc.screen==null);
        planNativeRedGateWorld();
        action("start Low equipment effect gallery", () -> equipmentGallery=0);
        screenshot("equipment_gallery_low", -1);
        action("switch equipment effect gallery to Cinematic", () -> equipmentGallery=1);
        screenshot("equipment_gallery_cinematic", -1);
        action("sample model UV layers and weapon sweep", () -> equipmentGallery=2);
        screenshot("equipment_uv_sweep", -1);
        action("clear equipment effect gallery", () -> equipmentGallery=-1);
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
        action("native advanced tooltips disclose only actual equipment rarity",()->{
            var weapon=new ItemStack(Items.DIAMOND_SWORD);
            weapon.set(net.minecraft.core.component.DataComponents.RARITY,net.minecraft.world.item.Rarity.EPIC);
            var before=weapon.copy();
            var actual=com.huntersandgates.appearance.NativeEquipmentAppearance.snapshot(weapon);
            check(actual.kind()==EquipmentAppearance.Kind.WEAPON&&actual.rarity()==EquipmentAppearance.Rarity.EPIC
                    &&actual.material()==EquipmentAppearance.Material.UNKNOWN
                    &&actual.element()==EquipmentAppearance.Element.UNKNOWN&&!actual.hasElementalEffect(),
                    "Native equipment provider guessed material, element or rank");
            var advanced=weapon.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY,mc.player,
                    net.minecraft.world.item.TooltipFlag.Default.ADVANCED);
            var normal=weapon.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY,mc.player,
                    net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            check(advanced.stream().filter(line->line.getString().equals("Native rarity: Epic")).count()==1
                    &&normal.stream().noneMatch(line->line.getString().startsWith("Native rarity: ")),
                    "Actual native tooltip event did not respect the advanced-only boundary");
            check(ItemStack.isSameItemSameComponents(before,weapon)&&before.getCount()==weapon.getCount(),
                    "Read-only tooltip integration mutated the source item");
            var armor=com.huntersandgates.appearance.NativeEquipmentAppearance.snapshot(new ItemStack(Items.IRON_CHESTPLATE));
            check(armor.kind()==EquipmentAppearance.Kind.ARMOR&&!armor.hasElementalEffect(),"Native armor not conservatively classified");
            var nonEquipment=new ItemStack(Items.APPLE);
            nonEquipment.set(net.minecraft.core.component.DataComponents.RARITY,net.minecraft.world.item.Rarity.EPIC);
            check(nonEquipment.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY,mc.player,
                    net.minecraft.world.item.TooltipFlag.Default.ADVANCED).stream()
                    .noneMatch(line->line.getString().startsWith("Native rarity: ")),
                    "Non-equipment received a fabricated equipment tooltip");
            check(weapon.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.EMPTY,null,
                    net.minecraft.world.item.TooltipFlag.Default.ADVANCED).stream()
                    .noneMatch(line->line.getString().startsWith("Native rarity: ")),
                    "Tooltip search indexing exposed client-only decoration");
        });
        serverAction("prepare actual city block fixture", p -> {
            clearTargets(p);
            var level=p.serverLevel();
            // Remove the test-only gallery wall before provider/road fixtures.
            if(shaderEnvironment.usesActiveShaders())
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
        if(!shaderEnvironment.usesActiveShaders()&&!VeilLightingProbe.requested())planEquipmentPilot();
        action("verify actual SLS resolver and native fallback",()->nativeSlsIcons=NativeSlsIconSmoke.verify());
        action("open isolated System icon atlas fixture", () -> mc.setScreen(new SystemIconSmokeScreen()));
        waitFor("all original System icon cells rendered",()->mc.screen instanceof SystemIconSmokeScreen screen&&screen.count()==25);
        screenshot("system_icon_atlas", -1);
        action("open standalone skill texture fixture",()->mc.setScreen(new SystemIconSmokeScreen(true)));
        waitFor("all standalone skill textures rendered",()->mc.screen instanceof SystemIconSmokeScreen screen&&screen.count()==7);
        screenshot("system_skill_textures", -1);
        action("close isolated System icon atlas fixture",()->mc.screen.onClose());
        waitFor("System icon fixture returns to gameplay",()->mc.screen==null);
        action("native System remains locked before fixture grant",()->check(!nativeSlsWindow.allowed(),"Power work changed native System access"));
        serverAction("prepare temporary native System window fixture",p->{
            check(!NativeHunterAccess.isSystemPlayer(p),"Fixture unexpectedly already has native System access");
            check(NativeHunterAccess.hasLearned(p,ability("bone_barrage")),"Sans skills missing before window test");
            check(NativeHunterAccess.equip(p,ability("bone_barrage"),1),"Cannot equip fixture Bone Barrage");
            check(NativeHunterAccess.equip(p,ability("shortcut"),2),"Cannot equip fixture Shortcut");
            check(NativeHunterAccess.equip(p,ability("gaster_blaster"),3),"Cannot equip fixture Gaster Blaster");
            vars(p).PskillPage=1;
            vars(p).Player=true; // Disposable window fixture ONLY; restored before shutdown.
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
        serverAction("restore original native System access",p->{vars(p).Player=false;vars(p).syncPlayerVariables(p);});
        waitFor("original native System access restored",()->clientVars()!=null&&!clientVars().Player&&!nativeSlsWindow.allowed());
        action("verify actual renderer environment at completion",()->shaderEnvironment.sample("completed"));
        action("render evidence complete", () -> {
            check(renderKinds.containsAll(Set.of(PowerConstructEntity.BONE, PowerConstructEntity.SWORD, PowerConstructEntity.BLASTER)),
                    "Missing a synchronized construct renderer in actual world frames");
            check(screenshots.size() >= 8, "Missing client frame evidence");
        });
        action("clean singleplayer shutdown", this::disconnectTestWorld);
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
        final java.util.concurrent.atomic.AtomicReference<ToggleHunterState> originalHunter=
                new java.util.concurrent.atomic.AtomicReference<>();
        serverAction("snapshot authoritative hunter state before shader toggle",p->{
            var state=toggleHunterState(p);
            check(state.appearance().equals(SansAppearance.preset("crimson").encode())
                    &&!state.system(),"Unexpected original hunter fixture state");
            originalHunter.set(state);
        });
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
        serverAction("disabled shader retains authoritative hunter state",p->
                check(toggleHunterState(p).equals(originalHunter.get()),"Disabling shaders changed saved hunter state"));
        action("restore shaders through native Iris API",()->shaderEnvironment.applyToggle(true));
        screenshot("fx_gallery_shader_restored",-1);
        action("verify restored shader retains world pack order quality and expired effects",unchanged);
        serverAction("restored shader retains authoritative hunter state",p->
                check(toggleHunterState(p).equals(originalHunter.get()),"Restoring shaders changed saved hunter state"));
    }

    /** Exclude transient mana/timers, which can advance normally during a renderer reload. */
    private record ToggleHunterState(String family,String hunterClass,String rank,
                                     String appearance,boolean system,List<String> slots,
                                     List<String> learned){}
    private static ToggleHunterState toggleHunterState(ServerPlayer player){
        var slots=new ArrayList<String>(16);
        for(int i=1;i<=16;i++)slots.add(NativeHunterAccess.equipped(player,i));
        var learned=PowerAbilities.all().stream().filter(a->NativeHunterAccess.hasLearned(player,a.name()))
                .map(a->a.id()).sorted().toList();
        return new ToggleHunterState(player.getData(PowerProfiles.FAMILY),
                NativeHunterAccess.hunterClass(player).toString(),NativeHunterAccess.rank(player),
                AppearanceProfiles.saved(player).encode(),NativeHunterAccess.isSystemPlayer(player),
                List.copyOf(slots),learned);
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

    /** Independent Veil-only test, not a replacement for full native regression. */
    private void planVeilLighting(){
        action("prepare fixed lighting viewpoint",()->{
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui=true;
            check(ClientVisualSettings.set(VisualQuality.BALANCED),"Cannot set isolated lighting budget");
            com.huntersandgates.client.appearance.ClientPowerLights.set(false);
        });
        serverAction("build disposable unlit stone chamber",p->{
            var world=p.serverLevel();
            world.setDayTime(18000);
            for(int x=-6;x<=6;x++)for(int y=80;y<=87;y++)for(int z=-3;z<=6;z++){
                boolean wall=x==-6||x==6||y==80||y==87||z==-3||z==6;
                world.setBlockAndUpdate(new BlockPos(x,y,z),(wall?Blocks.SMOOTH_STONE:Blocks.AIR).defaultBlockState());
            }
            resetPosition(p);
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
        });
        waitFor("unlit stone chamber synchronized",veilProbe::roomReady);
        serverAction("freeze disposable world and create genuine synchronized light source",p->{
            try{
                int result=p.server.getCommands().getDispatcher().execute("tick freeze",
                        p.createCommandSourceStack().withPermission(4).withSuppressedOutput());
                check(result>0,"Could not freeze disposable lighting fixture");
            }catch(Exception error){throw new IllegalStateException(error);}
            var construct=PowerConstructEntity.create(p,PowerConstructEntity.BLASTER,
                    new Vec3(2.6,82.2,4.8),new Vec3(0,0,1),0,0);
            check(p.serverLevel().addFreshEntity(construct),"Could not add actual synchronized test construct");
            lightingSource=construct.getUUID();
        });
        waitFor("actual Crimson charging construct synchronized",()->{
            for(var entity:mc.level.entitiesForRendering())
                if(entity instanceof PowerConstructEntity construct&&construct.getUUID().equals(lightingSource)
                        &&construct.visualAppearance().equals(SansAppearance.preset("crimson"))
                        &&construct.visualAge()<construct.visualChargeTicks())return true;
            return false;
        });
        screenshot("veil_light_off",-1);
        action("enable reviewed Veil backend",()->{
            String message=com.huntersandgates.client.appearance.ClientPowerLights.set(true);
            check(com.huntersandgates.client.appearance.ClientPowerLights.isEnabled(),message);
        });
        waitFor("actual native point light handle allocated",()->
                com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==1);
        screenshot("veil_light_on",-1);
        action("disable and release native light",()->
                com.huntersandgates.client.appearance.ClientPowerLights.set(false));
        waitFor("native owned light handle released",()->
                com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        screenshot("veil_light_restored",-1);
        action("verify colored stone surface and unchanged Minecraft block light",veilProbe::verifyComparison);
        action("reenable native light for source removal test",()->{
            check(com.huntersandgates.client.appearance.ClientPowerLights.set(true).startsWith("Experimental Veil"),"Cannot restore light backend");
        });
        waitFor("native light reallocated",()->com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==1);
        serverAction("remove synchronized construct in disposable world",p->{
            var source=p.serverLevel().getEntity(lightingSource);
            check(source instanceof PowerConstructEntity,"Lighting construct missing before removal");
            source.discard();
        });
        waitFor("source removal releases native handle",()->
                com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        // The first real stone-light comparison passed independently. Stress
        // the actual native renderer using frozen cosmetic sources, not extra
        // casts or changed gameplay capacity/cooldown rules.
        planVeilBudget();
        planVeilLivePaths();
        action("finish lighting test without active handles",()->{
            com.huntersandgates.client.appearance.ClientPowerLights.set(false);
            mc.options.hideGui=false;
        });
        serverAction("unfreeze disposable lighting world",p->{
            try{p.server.getCommands().getDispatcher().execute("tick unfreeze",
                    p.createCommandSourceStack().withPermission(4).withSuppressedOutput());}
            catch(Exception error){throw new IllegalStateException(error);}
        });
        action("clean singleplayer shutdown",this::disconnectTestWorld);
    }

    private void planVeilBudget(){
        serverAction("spawn 26 independent frozen red and blue light sources",p->{
            for(int i=0;i<26;i++){
                var palette=i%2==0?SansAppearance.preset("crimson"):
                        SansAppearance.CLASSIC.withColor(SansAppearance.Channel.CHARGE,0x355DFF);
                AppearanceProfiles.change(p,old->palette);
                var construct=PowerConstructEntity.create(p,PowerConstructEntity.BLASTER,
                        VeilLightingProbe.budgetPosition(i),new Vec3(0,0,1),0,i);
                check(p.serverLevel().addFreshEntity(construct),"Could not add disposable lighting source "+i);
            }
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
        });
        waitFor("all 26 distinct palette snapshots synchronize",()->veilProbe.budgetSourcesReady(mc.level));
        var qualities=new VisualQuality[]{VisualQuality.BALANCED,VisualQuality.HIGH,VisualQuality.CINEMATIC,
                VisualQuality.BALANCED,VisualQuality.LOW,VisualQuality.HIGH};
        for(int sequence=0;sequence<qualities.length;sequence++){
            var quality=qualities[sequence];
            String stage="budget-"+sequence+"-"+quality.id();
            int expected=com.huntersandgates.appearance.PowerLightBudget.limit(quality);
            action("select "+stage,()->check(ClientVisualSettings.set(quality),"Cannot save fixture quality"));
            waitFor("allocate "+expected+" native handles for "+stage,()->
                    com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==expected);
            action("inspect actual renderer registry for "+stage,()->veilProbe.recordBudget(stage,expected));
        }
        serverAction("remove all 26 disposable sources",RenderedClientSmoke::clearConstructs);
        waitFor("all budget handles released on source removal",()->
                com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        action("inspect native registry after all sources removed",()->veilProbe.recordBudget("removed",0));
        action("restore disposable Balanced lighting preference",()->
                check(ClientVisualSettings.set(VisualQuality.BALANCED),"Cannot restore local quality"));
    }

    /**
     * Advance the disposable frozen world by an exact number of native ticks.
     * No tracked render fields are assigned artificially; real construct ticks
     * calculate the firing interval and collision-clipped beam endpoint.
     */
    private static void stepLightingWorld(ServerPlayer p,int ticks){
        if(ticks<1||ticks>80)throw new IllegalArgumentException("Invalid isolated lighting tick step");
        try{
            int result=p.server.getCommands().getDispatcher().execute("tick step "+ticks,
                    p.createCommandSourceStack().withPermission(4).withSuppressedOutput());
            check(result>0,"Could not advance the disposable frozen lighting world");
        }catch(Exception error){throw new IllegalStateException(error);}
    }

    private PowerConstructEntity currentLightConstruct(){
        if(mc.level==null||lightingSource==null)return null;
        for(var entity:mc.level.entitiesForRendering())
            if(entity instanceof PowerConstructEntity construct&&entity.getUUID().equals(lightingSource))return construct;
        return null;
    }

    private PowerEffectEntity currentLightShortcut(){
        if(mc.level==null||lightingShortcutSource==null)return null;
        for(var entity:mc.level.entitiesForRendering())
            if(entity instanceof PowerEffectEntity effect&&effect.getUUID().equals(lightingShortcutSource))return effect;
        return null;
    }

    private Map<String,Object> shortcutLightingDiagnostic(){
        var info=new LinkedHashMap<String,Object>();
        info.put("source",lightingShortcutSource==null?"unassigned":lightingShortcutSource.toString());
        info.put("expected_departure",String.valueOf(lightingDeparture));
        info.put("expected_arrival",String.valueOf(lightingArrival));
        info.put("client_player",mc.player==null?"absent":mc.player.position().toString());
        var observed=new ArrayList<Map<String,Object>>();
        if(mc.level!=null)for(var entity:mc.level.entitiesForRendering()){
            if(!(entity instanceof PowerEffectEntity fx))continue;
            observed.add(Map.of("source",fx.getUUID().toString(),"style",fx.style(),
                    "age",fx.age(),"lifetime",fx.lifetime(),"soul_argb",fx.soulArgb(),
                    "position",fx.position().toString(),"endpoint",fx.position().add(fx.end()).toString(),
                    "owner_matches",fx.visualOwner().filter(playerId::equals).isPresent()));
            if(observed.size()>=16)break;
        }
        info.put("client_effects",observed);
        return info;
    }

    private void planVeilLivePaths(){
        serverAction("spawn frozen source for real collision-clipped beam",p->{
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
            var construct=PowerConstructEntity.create(p,PowerConstructEntity.BLASTER,
                    new Vec3(2.6,82.2,-1.5),new Vec3(0,0,1),0,0);
            check(p.serverLevel().addFreshEntity(construct),"Cannot add beam fixture source");
            lightingSource=construct.getUUID();
            // A later owner palette edit must not change a previously
            // synchronized construct's actual beam illumination.
            AppearanceProfiles.change(p,old->SansAppearance.CLASSIC);
        });
        waitFor("beam fixture has immutable Crimson charge",()->{
            var construct=currentLightConstruct();
            return construct!=null&&construct.visualAppearance().equals(SansAppearance.preset("crimson"))
                    &&construct.visualAge()==0
                    &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==1;
        });
        action("inspect native charge point before firing",()->veilProbe.recordPath("beam-charge",
                List.of(new VeilLightingProbe.ExpectedPoint(new Vec3(2.6,82.2,-1.5),0xFF4555,4f,.585f))));
        serverAction("advance real blaster into firing interval",p->stepLightingWorld(p,26));
        serverAwait("native server beam stops at chamber wall",p->{
            var source=p.serverLevel().getEntity(lightingSource);
            return source instanceof PowerConstructEntity construct&&construct.visualAge()==26
                    &&Math.abs(construct.beamLength()-7.5)<.02;
        });
        waitFor("two native firing lights replace charge",()->{
            var construct=currentLightConstruct();
            return construct!=null&&construct.visualAge()==26&&Math.abs(construct.beamLength()-7.5)<.02
                    &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==2;
        });
        action("inspect two actual clipped Crimson firing lights",()->{
            var source=currentLightConstruct();
            check(source!=null&&source.visualAppearance().equals(SansAppearance.preset("crimson")),
                    "Immutable firing palette changed");
            veilProbe.recordPath("beam-firing",List.of(
                    new VeilLightingProbe.ExpectedPoint(new Vec3(2.6,82.2,.375),0xFF152E,5f,.99f),
                    new VeilLightingProbe.ExpectedPoint(new Vec3(2.6,82.2,4.125),0xFF152E,5f,.99f)));
        });
        serverAction("advance past natural blaster expiry",p->stepLightingWorld(p,8));
        waitFor("natural beam expiry releases all path lights",()->
                currentLightConstruct()==null&&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        action("inspect renderer after natural beam expiry",()->veilProbe.recordPath("beam-expired",List.of()));

        // Separate the setup teleport from the actual ability. In a frozen
        // integrated world, do not combine two position corrections in one
        // server task or require the tracker to publish a new entity at age 0.
        serverAction("reset Shortcut fixture position and palette",p->{
            resetPosition(p);
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
        });
        waitFor("Shortcut departure position synchronized",()->mc.player!=null
                &&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.04);
        serverAction("perform validated native Shortcut in the chamber",p->{
            lightingDeparture=p.position().add(0,1,0);
            var destination=PowerCombat.shortcutDestination(p);
            check(destination!=null,"No supported native Shortcut destination");
            check(PowerCombat.shortcut(p),"Native supported Shortcut fixture failed");
            lightingArrival=destination.add(0,1,0);
            double distance=lightingDeparture.distanceTo(lightingArrival);
            check(distance>1&&distance<=6&&lightingArrival.z<6
                    &&p.position().add(0,1,0).distanceToSqr(lightingArrival)<.001,
                    "Shortcut did not stop at supported chamber destination");
            var effects=p.serverLevel().getEntitiesOfClass(PowerEffectEntity.class,p.getBoundingBox().inflate(16),
                    fx->fx.style()==PowerEffectEntity.SHORTCUT&&fx.ownedBy(p));
            check(effects.size()==1,"Native Shortcut did not spawn exactly one authoritative endpoint effect");
            var effect=effects.getFirst();
            check(effect.position().distanceToSqr(lightingDeparture)<.001
                    &&effect.position().add(effect.end()).distanceToSqr(lightingArrival)<.001
                    &&effect.soulArgb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.SOUL)
                    &&effect.visualOwner().filter(p.getUUID()::equals).isPresent(),
                    "Server Shortcut effect disagrees with validated geometry or original palette");
            lightingShortcutSource=effect.getUUID();
            AppearanceProfiles.change(p,old->SansAppearance.CLASSIC);
        });
        serverAction("advance native tracker by one actual Shortcut tick",p->stepLightingWorld(p,1));
        serverAwait("authoritative Shortcut reaches first simulation tick",p->{
            var fx=p.serverLevel().getEntity(lightingShortcutSource);
            return fx instanceof PowerEffectEntity effect&&effect.age()==1;
        });
        waitFor("Shortcut arrival position synchronized",()->mc.player!=null
                &&mc.player.position().add(0,1,0).distanceToSqr(lightingArrival)<.04);
        waitFor("actual Shortcut entity reaches client",()->currentLightShortcut()!=null);
        action("actual Shortcut endpoints and immutable soul color synchronize",()->{
            var fx=currentLightShortcut();
            check(fx!=null&&fx.age()==1&&fx.style()==PowerEffectEntity.SHORTCUT
                    &&fx.visualOwner().filter(playerId::equals).isPresent()
                    &&fx.position().distanceToSqr(lightingDeparture)<.001
                    &&fx.position().add(fx.end()).distanceToSqr(lightingArrival)<.001
                    &&fx.soulArgb()==SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.SOUL),
                    "Native client Shortcut synchronization disagrees: "+shortcutLightingDiagnostic());
        });
        serverAction("advance real Shortcut to peak soul fade",p->stepLightingWorld(p,7));
        waitFor("two actual native Shortcut light handles",()->{
            var fx=currentLightShortcut();
            return fx!=null&&fx.age()==8&&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==2;
        });
        action("inspect both native Shortcut endpoint lights",()->{
            float intensity=((SansAppearance.preset("crimson").glowArgb(SansAppearance.Channel.SOUL)>>>24)&255)/255f;
            veilProbe.recordPath("shortcut-active",List.of(
                    new VeilLightingProbe.ExpectedPoint(lightingDeparture,0xFD284D,3.5f,intensity),
                    new VeilLightingProbe.ExpectedPoint(lightingArrival,0xFD284D,3.5f,intensity)));
        });
        serverAction("advance past natural Shortcut expiry",p->stepLightingWorld(p,9));
        waitFor("natural Shortcut expiry releases endpoint lights",()->
                currentLightShortcut()==null&&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        action("inspect renderer after natural Shortcut expiry",()->veilProbe.recordPath("shortcut-expired",List.of()));

        serverAction("spawn genuine moving bone with Crimson glow",p->{
            resetPosition(p);
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
            var construct=PowerConstructEntity.create(p,PowerConstructEntity.BONE,
                    new Vec3(-2.5,82.2,-1.5),new Vec3(0,0,1),0,0);
            check(p.serverLevel().addFreshEntity(construct),"Cannot add moving bone fixture");
            lightingSource=construct.getUUID();
        });
        waitFor("bone source synchronized before movement",()->currentLightConstruct()!=null
                &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==1);
        action("inspect original native bone light",()->veilProbe.recordPath("bone-start",
                List.of(new VeilLightingProbe.ExpectedPoint(new Vec3(-2.5,82.2,-1.5),0xFF354A,2.5f,.36f))));
        serverAction("advance real bone flight",p->stepLightingWorld(p,2));
        waitFor("moving bone reaches its second simulation tick",()->{
            var bone=currentLightConstruct();
            return bone!=null&&bone.visualAge()==2&&bone.getZ()>0
                    &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==1;
        });
        action("inspect native light follows moved bone",()->veilProbe.recordPath("bone-moved",
                List.of(new VeilLightingProbe.ExpectedPoint(currentLightConstruct().position(),0xFF354A,2.5f,.36f))));
        serverAction("advance bone into chamber wall",p->stepLightingWorld(p,12));
        waitFor("natural bone collision releases light",()->currentLightConstruct()==null
                &&com.huntersandgates.client.appearance.ClientPowerLights.validHandleCount()==0);
        action("inspect renderer after natural bone removal",()->veilProbe.recordPath("bone-expired",List.of()));
        serverAction("spawn black non-emissive bone snapshot",p->{
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson").withColor(SansAppearance.Channel.BONE_GLOW,0));
            var construct=PowerConstructEntity.create(p,PowerConstructEntity.BONE,
                    new Vec3(-2.5,82.2,-1.5),new Vec3(0,0,1),0,0);
            check(p.serverLevel().addFreshEntity(construct),"Cannot add black-glow fixture");
            lightingSource=construct.getUUID();
            AppearanceProfiles.change(p,old->SansAppearance.preset("crimson"));
        });
        waitFor("black bone snapshot is actually synchronized",()->{
            var bone=currentLightConstruct();
            return bone!=null&&bone.visualAppearance().rgb(SansAppearance.Channel.BONE_GLOW)==0;
        });
        waitTicks("allow native light reconciliation for black source",4);
        action("black glow allocates no native point light",()->veilProbe.recordPath("black-bone",List.of()));
        serverAction("remove final black fixture source",RenderedClientSmoke::clearConstructs);
    }

    /** Real native entity/renderer fixture; never activates a gate or finalizes a natural spawn. */
    /** Dedicated equipment matrix. The ordinary full regression plan is untouched. */
    private void planEquipmentShaderOnly(){
        serverAction("prepare isolated equipment shader arena",this::prepareArena);
        waitFor("equipment shader arena synchronized",()->mc.player!=null&&mc.level!=null
                &&mc.player.position().distanceToSqr(new Vec3(.5,81,.5))<.04
                &&mc.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.SMOOTH_STONE));
        action("verify equipment test starts with explicit pinned renderer state",()->shaderEnvironment.sample("equipment-ready"));
        planEquipmentPilot();
        action("verify actual renderer environment at completion",()->shaderEnvironment.sample("completed"));
        action("complete dedicated equipment shader regression",()->{
            check(equipmentPilot.evidence().get("combined_optout_restored")==Boolean.TRUE
                    &&epicTrails.evidence().get("native_skins_restored")==Boolean.TRUE
                    &&animatedArmor.evidence().get("original_armor_restored")==Boolean.TRUE
                    &&animatedArmor.evidence().get("optout_disabled")==Boolean.TRUE
                    &&womTrails.evidence().get("native_skins_restored")==Boolean.TRUE,
                    "Dedicated gear smoke requires exact native restoration");
        });
        action("clean singleplayer shutdown",this::disconnectTestWorld);
    }

    private void planEpicTrails(){
        serverAction("equip actual native crimson sword and complete netherite armor on local hunter",p->{epicTrails.equip(p);animatedArmor.equip(p);});
        waitFor("native sword and armor synchronized",()->epicTrails.equipped()&&animatedArmor.equipped());
        action("arm actual Epic Fight attack animation observer",epicTrails::arm);
        waitFor("night synchronized for animated armor",()->mc.level!=null&&mc.level.getDayTime()%24000>=17990);
        waitTicks("settle local animated armor at night",40);
        waitFor("actual local skinned armor layers submit four glow masks",animatedArmor::active);
        action("record actual native Epic Fight idle armor pose",animatedArmor::recordIdle);
        screenshot("epic_armor_idle_high",-1);
        action("select Low while Epic Fight armor is visible",animatedArmor::low);
        waitFor("Low preserves actual skinned armor but suppresses optional masks",animatedArmor::absent);
        action("record animated armor Low quality refusal",animatedArmor::recordLow);
        screenshot("epic_armor_idle_low",-1);
        action("restore High skinned armor glow",animatedArmor::high);
        waitFor("actual Epic Fight skinned glow resumes",animatedArmor::active);
        waitTicks("ensure idle native sword is not drawing custom trails",10);
        action("idle native trail remains absent",()->check(epicTrails.quiet(),"Idle weapon drew native trail"));
        action("request native animated crimson trail screenshot",()->{
            beginCapture("epic_trail_crimson",-1);nextTrailAttack=tick;
        });
        waitFor("capture actual Epic Fight animated trail vertex submission",()->{
            if(screenshots.containsKey("epic_trail_crimson"))return true;
            if(tick>=nextTrailAttack){epicTrails.attack();nextTrailAttack=tick+35;}
            return false;
        });
        waitTicks("let actual attack trail finish naturally",60);
        action("native attack particle stops submitting after completion",()->check(epicTrails.quiet(),"Trail did not expire"));
        planWomTrails();
        serverAction("restore original held weapon and fixture position; retain armor for opt-out",p->{epicTrails.restoreHand(p);resetPosition(p);});
        action("disable all three combined effect packs while retaining base art",epicTrails::disable);
        waitFor("native combined effects opt-out reload",epicTrails::reloadComplete);
        action("verify original native skins and resource selection restored",epicTrails::verifyRestored);
        action("verify both equipment glow packs restored",equipmentPilot::verifyCombinedRestored);
        waitFor("pack opt-out preserves actual animated armor but suppresses optional masks",animatedArmor::absent);
        action("record actual animated armor resource opt-out",animatedArmor::recordOptOut);
        screenshot("epic_armor_optout",-1);
        action("restore prior Epic Fight mode and camera",epicTrails::finish);
        serverAction("restore original four armor stacks and daytime",animatedArmor::restore);
        waitFor("original armor synchronized",animatedArmor::restored);
        waitFor("original daylight synchronized",()->mc.level!=null&&mc.level.getDayTime()%24000<6100);
        waitTicks("settle restored native daylight",40);
        action("restore fixed equipped fixture view after actual native attack",()->{
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
        });
        waitFor("equipped fixture viewpoint restored",equipmentPilot::visible);
        waitFor("combined opt-out stops native armor glow",equipmentPilot::glowAbsent);
        action("record combined opt-out and restore prior visual quality",equipmentPilot::recordCombinedRestored);
    }

    private void planWomTrails(){
        action("enable exact WoM generic and signature trail candidates",womTrails::enable);
        waitFor("WoM native item skin reload completed",womTrails::reloadComplete);
        action("verify seven actual WoM renderers and all native skin fields",womTrails::verifyActive);
        waitFor("actual local animated armor remains active with all six packs",animatedArmor::active);
        serverAction("save both original held stacks for WoM attack fixture",womTrails::saveHands);
        action("prepare actual native Epic Fight player for WoM attacks",womTrails::begin);
        for(String m:NativeWomTrailSmoke.ATTACKS){
            serverAction("equip actual native WoM "+m,p->womTrails.equip(p,m));
            waitFor("actual WoM "+m+" equipment synchronized",()->womTrails.equipped(m));
            action("resolve native "+m+" combo animation and trail",()->womTrails.arm(m));
            waitTicks("confirm no idle "+m+" native trail",10);
            action("require idle "+m+" trail absent",()->check(womTrails.quiet(),"Idle native WoM weapon drew trail"));
            String capture="wom_trail_attack_"+m;
            action("request actual native "+m+" attack screenshot",()->{beginCapture(capture,-1);nextTrailAttack=tick;});
            waitFor("capture actual native "+m+" moving trail vertices",()->{
                if(screenshots.containsKey(capture))return true;
                if(tick>=nextTrailAttack){womTrails.attack();nextTrailAttack=tick+80;}
                return false;
            });
            waitTicks("let native "+m+" trail expire normally",100);
            action("require natural "+m+" trail expiry",womTrails::disarm);
        }
        action("restore original camera and combat mode",womTrails::finish);
        serverAction("restore original both hand stacks and fixture position",p->{womTrails.restoreHands(p);resetPosition(p);});
        action("remove both optional WoM trail packs",womTrails::disable);
        waitFor("WoM original native skin reload",womTrails::reloadComplete);
        action("verify all seven original native WoM skins and resources restored",womTrails::verifyRestored);
        waitFor("animated armor remains active after WoM pack opt-out",animatedArmor::active);
    }

    private void planEquipmentPilot(){
        action("select fixed native equipment pilot viewpoint",()->{
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.hideGui=true;
        });
        serverAction("spawn three actually equipped native armor stands",equipmentPilot::spawn);
        waitFor("all native equipment fixtures synchronized",equipmentPilot::visible);
        action("clear initial armor stand render observation",equipmentPilot::resetRenderObservation);
        waitFor("all equipped stands rendered before pilot",equipmentPilot::renderedAll);
        action("record native baseline armor renderers",()->equipmentPilot.recordRendered("baseline_renderers"));
        screenshot("equipment_pilot_before",-1);
        action("enable independent equipment pilot ZIP",equipmentPilot::enable);
        waitFor("equipment pilot native resource reload",equipmentPilot::reloadComplete);
        action("verify all equipment resources and baked sprites",equipmentPilot::verifyActive);
        waitFor("all equipped stands rendered with pilot",equipmentPilot::renderedAll);
        action("record actual pilot armor renderers",()->equipmentPilot.recordRendered("active_renderers"));
        screenshot("equipment_pilot_active",-1);
        serverAction("darken equipped native fixture without changing armor",equipmentPilot::darken);
        waitFor("night synchronized at equipment fixture",()->mc.level!=null&&mc.level.getDayTime()%24000>=17990);
        waitTicks("allow native night lighting to settle",40);
        screenshot("equipment_glow_dark_base",-1);
        action("enable independent opt-in glow mask pack",equipmentPilot::beginGlow);
        waitFor("native glow resource reload completed",equipmentPilot::reloadComplete);
        action("verify six mask hashes and unchanged base layers",equipmentPilot::verifyGlowResources);
        waitFor("actual native armor glow overlays in low block light",equipmentPilot::glowRendered);
        action("record six native fullbright armor mask bindings",equipmentPilot::recordGlow);
        screenshot("equipment_glow_dark_active",-1);
        action("select Low optional equipment quality",equipmentPilot::setGlowLow);
        waitFor("Low quality stops native glow",equipmentPilot::glowAbsent);
        action("record Low quality glow refusal",equipmentPilot::recordGlowLow);
        screenshot("equipment_glow_dark_low",-1);
        action("remove glow pack but retain base armor art",equipmentPilot::removeGlow);
        waitFor("native glow opt-out reload completed",equipmentPilot::reloadComplete);
        action("verify base pack retained and all glow masks absent",equipmentPilot::verifyGlowRemoved);
        waitFor("native overlay absent after opt-out at High",equipmentPilot::glowAbsent);
        action("record opt-out and restore original visual quality",equipmentPilot::recordGlowRemoved);
        screenshot("equipment_glow_dark_restored",-1);
        action("require brighter engraved pixels and reversible native glow",()->equipmentPilot.compareGlowFrames(output));
        serverAction("restore equipment fixture daytime",equipmentPilot::restoreDay);
        waitFor("equipment fixture daytime synchronized",()->mc.level!=null&&mc.level.getDayTime()%24000<6100);
        waitTicks("allow native daylight to settle",40);
        serverAction("darken native weapon fixture",equipmentPilot::darkenWeaponFixture);
        waitFor("native weapon fixture night synchronized",()->mc.level!=null&&mc.level.getDayTime()%24000>=17990);
        waitTicks("settle weapon fixture night light",40);
        screenshot("weapon_glow_dark_base",-1);
        action("enable independent native sword glow pack",equipmentPilot::beginWeaponGlow);
        waitFor("weapon glow native reload completed",equipmentPilot::reloadComplete);
        action("verify native baked ordinary and fullbright sword layers",equipmentPilot::verifyWeaponGlow);
        waitFor("equipped stands render with native sword layer models",equipmentPilot::renderedAll);
        action("record native held weapon glow fixtures",()->equipmentPilot.recordRendered("weapon_glow_renderers"));
        screenshot("weapon_glow_dark_active",-1);
        action("disable sword glow without changing base art",equipmentPilot::removeWeaponGlow);
        waitFor("native sword glow opt-out reload completed",equipmentPilot::reloadComplete);
        action("verify native weapon models and original transforms restored",equipmentPilot::verifyWeaponRestored);
        waitFor("equipped stands rendered after sword opt-out",equipmentPilot::renderedAll);
        screenshot("weapon_glow_dark_restored",-1);
        action("require brighter reversible native weapon pixels",()->equipmentPilot.compareWeaponFrames(output));
        // Independently tested effects must also work when all three
        // effect packs share a real native reload with the base art.
        action("prepare High quality for combined native gear effects",equipmentPilot::prepareCombinedQuality);
        action("enable combined armor glow, sword glow and Epic Fight trail packs",epicTrails::enableCombined);
        waitFor("combined equipment resource reload completed",epicTrails::reloadComplete);
        action("verify combined native equipment sources and baked model layers",equipmentPilot::verifyCombinedResources);
        action("verify all three native trail renderer skins while both glow packs active",epicTrails::verifyActive);
        waitFor("combined actual worn fullbright armor and equipped sword renderers",()->equipmentPilot.glowRendered()&&equipmentPilot.renderedAll());
        action("record simultaneous native equipment rendering",equipmentPilot::recordCombined);
        screenshot("equipment_all_effects_active",-1);
        serverAction("restore weapon fixture daylight",equipmentPilot::restoreWeaponDay);
        waitFor("weapon fixture daylight synchronized",()->mc.level!=null&&mc.level.getDayTime()%24000<6100);
        waitTicks("settle restored native daylight",40);
        planEpicTrails();
        action("restore exact prior equipment pack selection",equipmentPilot::disable);
        waitFor("native equipment resource restoration",equipmentPilot::reloadComplete);
        action("verify original equipment textures restored",equipmentPilot::verifyRestored);
        waitFor("all equipped stands rendered after restoration",equipmentPilot::renderedAll);
        action("record restored native armor renderers",()->equipmentPilot.recordRendered("restored_renderers"));
        screenshot("equipment_pilot_restored",-1);
        action("require localized equipped artwork difference and restoration",()->equipmentPilot.compareFrames(output));
        serverAction("discard only equipment fixture stands",equipmentPilot::discard);
        waitFor("equipment fixture entities removed",equipmentPilot::removed);
        action("restore ordinary fixture camera and HUD",()->{
            mc.options.hideGui=false;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
    }

    private void planNativeRedGateWorld(){
        action("prepare native red gate world viewpoint",()->{
            check(com.huntersandgates.client.appearance.NativeGateWorldDecorations.isSupported(),
                    "Exact native gate renderer pins not present");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.hideGui=true;
            check(ClientVisualSettings.set(VisualQuality.LOW),"Cannot set Low gate fixture quality");
        });
        serverAction("prepare frozen native gate visual fixture",p->{
            resetPosition(p);
            var world=p.serverLevel();
            // The active-shader color gallery placed a near backdrop at z=7.
            // Temporarily remove it: the actual portal is at z=14.5, so
            // retaining that wall would correctly fail the production LOS check.
            if(shaderEnvironment.usesActiveShaders())
                for(int x=-10;x<=10;x++)for(int y=81;y<=91;y++)
                    world.setBlockAndUpdate(new BlockPos(x,y,7),Blocks.AIR.defaultBlockState());
            // Temporary neutral background, outside the native portal model.
            for(int x=-8;x<=8;x++)for(int y=81;y<=94;y++)
                world.setBlockAndUpdate(new BlockPos(x,y,20),Blocks.GRAY_CONCRETE.defaultBlockState());
            try{
                int result=p.server.getCommands().getDispatcher().execute("tick freeze",
                        p.createCommandSourceStack().withPermission(4).withSuppressedOutput());
                check(result>0,"Could not freeze isolated native portal fixture");
            }catch(Exception error){throw new IllegalStateException(error);}
            var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                    ResourceLocation.fromNamespaceAndPath("sololeveling","red_gate"));
            check(type!=null,"Missing native Red Gate registry entry");
            var entity=type.create(world);
            check(entity instanceof net.solocraft.entity.RedGateEntity,"Native gate registry identity differs");
            // The native model is several times larger than its hitbox.
            // Frame the entire portal rather than crop it at close range.
            entity.setPos(.5,81,14.5);
            p.connection.teleport(.5,81,.5,0,-11);
            entity.setYRot(180);
            entity.setNoGravity(true);
            check(world.addFreshEntity(entity),"Could not synchronize actual native gate fixture");
            nativeRedGateSource=entity.getUUID();
        });
        waitFor("native red gate and fixture viewpoint synchronized",()->{
            if(mc.player==null||mc.player.position().distanceToSqr(new Vec3(.5,81,.5))>.04
                    ||Math.abs(mc.player.getXRot()+11)>1)return false;
            for(var entity:mc.level.entitiesForRendering())
                if(entity.getUUID().equals(nativeRedGateSource)&&entity.getClass().getName().equals(
                        com.huntersandgates.appearance.NativeGateWorldPolicy.ENTITY))return true;
            return false;
        });
        waitFor("native portal approach is clear on the client",()->{
            if(mc.player==null||mc.level==null)return false;
            if(!mc.level.getBlockState(new BlockPos(0,82,7)).isAir())return false;
            for(var entity:mc.level.entitiesForRendering())
                if(entity.getUUID().equals(nativeRedGateSource))return mc.player.hasLineOfSight(entity);
            return false;
        });
        waitFor("actual native red gate renderer observed at Low",()->
                com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativeRedGateSource)
                        .equals(new com.huntersandgates.client.appearance.NativeGateWorldDecorations.Receipt(1,0)));
        screenshot("native_red_gate_low",-1);
        action("enable High native red gate decorative halo",()->
                check(ClientVisualSettings.set(VisualQuality.HIGH),"Cannot set High gate fixture quality"));
        waitFor("actual native red gate renders five added quads",()->
                com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativeRedGateSource)
                        .equals(new com.huntersandgates.client.appearance.NativeGateWorldDecorations.Receipt(1,5)));
        screenshot("native_red_gate_high",-1);
        action("native red gate quality frames differ",()->{
            var low=(Map<?,?>)screenshots.get("native_red_gate_low");
            var high=(Map<?,?>)screenshots.get("native_red_gate_high");
            check(!low.get("sha256").equals(high.get("sha256")),"Native gate decoration frames are identical");
        });
        serverAction("hide native gate through synchronized entity visibility",p->{
            var gate=p.serverLevel().getEntity(nativeRedGateSource);
            check(gate!=null,"Missing gate for visibility test");
            gate.setInvisible(true);
        });
        waitFor("invisible native gate contributes no decoration",()->{
            for(var entity:mc.level.entitiesForRendering()){
                if(!entity.getUUID().equals(nativeRedGateSource))continue;
                return entity.isInvisible()&&com.huntersandgates.client.appearance.NativeGateWorldDecorations
                        .lastReceipt(nativeRedGateSource).quads()==0;
            }
            return false;
        });
        serverAction("restore native gate visibility and occlude its actual center",p->{
            var gate=p.serverLevel().getEntity(nativeRedGateSource);
            check(gate!=null,"Missing gate for occlusion test");
            gate.setInvisible(false);
            for(int x=-6;x<=6;x++)for(int y=81;y<=90;y++)
                p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,7),Blocks.GRAY_CONCRETE.defaultBlockState());
        });
        waitFor("opaque wall prevents native portal decoration",()->mc.level.getBlockState(new BlockPos(0,82,7))
                .is(Blocks.GRAY_CONCRETE)&&com.huntersandgates.client.appearance.NativeGateWorldDecorations
                .lastReceipt(nativeRedGateSource).quads()==0);
        serverAction("remove temporary portal occlusion wall",p->{
            for(int x=-6;x<=6;x++)for(int y=81;y<=90;y++)
                p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,7),Blocks.AIR.defaultBlockState());
        });
        waitFor("visible native portal decoration resumes after occlusion",()->
                com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativeRedGateSource).quads()==5);
        serverAction("remove real native gate before unfreezing fixture",p->{
            var gate=p.serverLevel().getEntity(nativeRedGateSource);
            check(gate instanceof net.solocraft.entity.RedGateEntity,"Native gate fixture lost source");
            gate.discard();
        });
        waitFor("removed native gate no longer submits decoration",()->
                mc.level!=null&&java.util.stream.StreamSupport.stream(mc.level.entitiesForRendering().spliterator(),false)
                        .noneMatch(e->e.getUUID().equals(nativeRedGateSource))
                &&com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativeRedGateSource).quads()==0);
        planNativePortalVariant("native_portal1",com.huntersandgates.appearance.NativeGateWorldPolicy.ORDINARY,
                List.of("portal_1","portal1"));
        planNativePortalVariant("native_datapack_gate",com.huntersandgates.appearance.NativeGateWorldPolicy.DATAPACK,
                List.of("datapack_gate","datapackgate"));
        serverAction("restore ordinary world after native gate fixture",p->{
            for(int x=-8;x<=8;x++)for(int y=81;y<=94;y++)
                p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,20),Blocks.AIR.defaultBlockState());
            // Restore the original shader-gallery backdrop for subsequent
            // equipment captures; the city fixture still removes it later.
            if(shaderEnvironment.usesActiveShaders())
                for(int x=-10;x<=10;x++)for(int y=81;y<=91;y++)
                    p.serverLevel().setBlockAndUpdate(new BlockPos(x,y,7),Blocks.GRAY_CONCRETE.defaultBlockState());
            resetPosition(p);
            try{p.server.getCommands().getDispatcher().execute("tick unfreeze",
                    p.createCommandSourceStack().withPermission(4).withSuppressedOutput());}
            catch(Exception error){throw new IllegalStateException(error);}
        });
        action("restore prior ordinary visual quality and camera",()->{
            check(ClientVisualSettings.set(VisualQuality.BALANCED),"Cannot restore quality");
            mc.options.hideGui=false;
            mc.options.setCameraType(shaderEnvironment.usesActiveShaders()?CameraType.FIRST_PERSON:CameraType.THIRD_PERSON_BACK);
        });
    }

    /**
     * Use the exact known native entity classes and the actual registered
     * entity type, not a substitute model or fabricated provider rank.
     */
    private void planNativePortalVariant(String name,String entityClass,List<String> candidates){
        action("set Low for "+name,()->check(ClientVisualSettings.set(VisualQuality.LOW),"Cannot set Low quality"));
        serverAction("spawn actual "+name+" renderer fixture",p->{
            var world=p.serverLevel();
            net.minecraft.world.entity.Entity gate=null;
            for(String id:candidates){
                var key=ResourceLocation.fromNamespaceAndPath("sololeveling",id);
                if(!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(key))continue;
                var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(key);
                var candidate=type.create(world);
                if(candidate!=null&&candidate.getClass().getName().equals(entityClass)){gate=candidate;break;}
            }
            check(gate!=null,"No exact registered entity for "+entityClass+"; portal candidates "+candidates);
            gate.setPos(.5,81,14.5);gate.setYRot(180);gate.setNoGravity(true);
            check(world.addFreshEntity(gate),"Cannot synchronize "+name);
            nativePortalVariantSource=gate.getUUID();
        });
        waitFor(name+" actual Low renderer",()->
                com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativePortalVariantSource)
                        .equals(new com.huntersandgates.client.appearance.NativeGateWorldDecorations.Receipt(1,0)));
        screenshot(name+"_low",-1);
        action("set High for "+name,()->check(ClientVisualSettings.set(VisualQuality.HIGH),"Cannot set High quality"));
        waitFor(name+" actual High decoration",()->
                com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativePortalVariantSource)
                        .equals(new com.huntersandgates.client.appearance.NativeGateWorldDecorations.Receipt(1,5)));
        screenshot(name+"_high",-1);
        serverAction("discard actual "+name+" before simulation resumes",p->{
            var gate=p.serverLevel().getEntity(nativePortalVariantSource);
            check(gate!=null&&gate.getClass().getName().equals(entityClass),"Wrong native portal fixture");
            gate.discard();
        });
        waitFor(name+" removed without lingering decoration",()->{
            for(var entity:mc.level.entitiesForRendering())if(entity.getUUID().equals(nativePortalVariantSource))return false;
            return com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(nativePortalVariantSource).quads()==0;
        });
    }

    /** Compare actual pixels in a fixed outer region against the same gate at Low. */
    private void recordNativePortalFrame(String name,NativeImage image,UUID source)throws java.io.IOException{
        int expected=name.endsWith("_high")?5:0;
        var receipt=com.huntersandgates.client.appearance.NativeGateWorldDecorations.lastReceipt(source);
        check(receipt.observed()==1&&receipt.quads()==expected,"Native portal renderer budget differs: "+receipt);
        var pass=com.huntersandgates.client.appearance.NativeGateWorldDecorations.passDiagnostic();
        check(((Number)pass.get("entity_stages")).intValue()>=1
                &&((Number)pass.get("accepted")).intValue()>=1
                &&!Boolean.TRUE.equals(pass.get("collecting"))
                &&java.util.Set.of("ordinary","iris-world").contains(pass.get("pass")),
                "Native portal evidence did not come from a completed visible world pass: "+pass);
        if(expected==0)return;
        var geometry=com.huntersandgates.client.appearance.NativeGateWorldDecorations.geometryReceipt(source).orElseThrow();
        double scale=com.huntersandgates.appearance.NativePortalFit.HALO_SCALE;
        check(geometry.vertices()>=4&&geometry.modelHalfWidth()>.3&&geometry.modelHalfHeight()>.4
                &&Math.abs(geometry.halfWidth()/geometry.modelHalfWidth()-scale)<.001
                &&Math.abs(geometry.halfHeight()/geometry.modelHalfHeight()-scale)<.001,
                "Native portal rim did not follow the actual model: "+geometry);
        check(com.huntersandgates.appearance.NativeGateWorldPolicy.reviewedPair(geometry.entityClass(),geometry.rendererClass()),
                "Native portal receipt used an unreviewed renderer pair");
        int color=geometry.tint();
        int[] channels={color>>16&255,color>>8&255,color&255};
        int strongest=0,weakest=0;
        for(int i=1;i<3;i++){if(channels[i]>channels[strongest])strongest=i;if(channels[i]<channels[weakest])weakest=i;}
        if(name.equals("native_red_gate_high")){
            check(channels[2]>channels[0]+30&&channels[1]>channels[0]+15
                    &&geometry.modelHalfWidth()>1.5&&geometry.modelHalfHeight()>1.5,
                    "Known blue native portal received inconsistent tint or geometry: "+geometry);
        }
        String baseline=name.substring(0,name.length()-5)+"_low";
        int changed=0;
        try(var stream=Files.newInputStream(output.resolve(baseline+".png"));var low=NativeImage.read(stream)){
            check(low.getWidth()==image.getWidth()&&low.getHeight()==image.getHeight(),"Portal view dimensions changed");
            int width=image.getWidth(),height=image.getHeight();
            for(int y=height/6;y<height*5/6;y+=2)for(int x=width/4;x<width*3/4;x+=2){
                // Exclude center of the native swirl and bottom HUD.
                double dx=(x-width*.5)/height,dy=(y-height*.51)/height;
                if(dx*dx+dy*dy<.0144)continue;
                int current=image.getPixelRGBA(x,y),old=low.getPixelRGBA(x,y);
                int[] now={current&255,current>>8&255,current>>16&255};
                int[] before={old&255,old>>8&255,old>>16&255};
                int difference=Math.max(Math.abs(now[0]-before[0]),Math.max(Math.abs(now[1]-before[1]),Math.abs(now[2]-before[2])));
                if(difference>=12&&(channels[strongest]-channels[weakest]<20||
                        now[strongest]>=now[weakest]+12))changed++;
            }
        }
        check(changed>50,"Native portal overlay lacks independently changed outer pixels: "+name+" "+changed);
        nativePortalReceipts.put(name,Map.of("entity",geometry.entityClass(),"renderer",geometry.rendererClass(),
                "vertices",geometry.vertices(),"model_half_width",geometry.modelHalfWidth(),
                "model_half_height",geometry.modelHalfHeight(),"halo_scale",scale,
                "texture",geometry.texture(),"tint",Integer.toUnsignedLong(color),
                "changed_outer_pixels",changed,"alignment",geometry.alignment()));
        LOG.info("Actual native portal model, texture and changed outer pixels: {} {} pass {}",geometry,changed,pass);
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
                        .allMatch(a -> NativeHunterAccess.hasLearned(mc.player, a.name())));
    }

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

    private void pressSlot(int slot, String name) { pressMapping(name, () -> mc.options.keyHotbarSlots[slot - 1]); }
    private void pressMapping(String name, java.util.function.Supplier<KeyMapping> mapping) {
        action(name + " down", () -> mapping.get().setDown(true));
        action(name + " up", () -> mapping.get().setDown(false));
    }
    private Button appearanceButton(String label) {
        check(mc.screen instanceof AppearanceScreen, "Appearance editor is not open");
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
        if (mc.screen instanceof AppearanceScreen screen) {
            screen.mouseReleased(button.getX()+button.getWidth()/2.0, button.getY()+button.getHeight()/2.0, 0);
        }
    }

    private void screenshot(String name, int kind) {
        action("request " + name + " screenshot", () -> beginCapture(name, kind));
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }
    private void beginCapture(String name, int kind) {
        captureName = name;
        captureKind = kind;
        captureMinimumAge = kind == PowerConstructEntity.SWORD ? 6 : kind >= 0 ? 4 : 0;
        captureAfterFrames = worldFrames + (kind < 0 ? 4 : 0);
        captureViewApplied = false;
    }

    private void captureView(ViewportEvent.ComputeCameraAngles event) {
        if (finished || captureName == null || captureKind < 0 || mc.level == null || mc.player == null) return;
        // NeoForge fires this event BEFORE Camera.setup applies its third-person
        // offset. Changing only the render angles naturally orbits that camera;
        // the real camera/input entity and player aim remain unchanged. Never
        // call Camera.setup here: it would recursively fire this same event.
        event.setYaw(-40.6f);
        event.setPitch(13.0f);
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
            if (System.nanoTime() - totalStart > 600_000_000_000L) throw new IllegalStateException("Rendered client verification exceeded ten minutes");
            if (mc.screen != null && mc.screen.getClass().getName()
                    .equals("com.nexshey.huntersociety.client.HunterSocietyTutorialWelcomeScreen")) {
                // Pinned SLHS 1.0.11 draws its own buttons rather than Button
                // widgets. Invoke its exact LATER click handler, which postpones
                // only this disposable session and resumes the integrated server.
                var screen = mc.screen;
                int width = Math.min(560, screen.width - 36);
                int height = Math.min(300, screen.height - 36);
                int left = (screen.width - width) / 2;
                int top = (screen.height - height) / 2;
                int buttonWidth = (width - 44 - 16) / 3;
                double x = left + 14 + buttonWidth + 8 + buttonWidth / 2.0;
                double y = top + height - 42 + 13;
                check(screen.mouseClicked(x, y, 0) && mc.screen != screen,
                        "Pinned Hunter Society tutorial LATER handler did not close its welcome screen");
                passed.add("postponed known Hunter Society tutorial in disposable session");
                LOG.info("Client verification: postponed known Hunter Society tutorial through its LATER handler");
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
        frameCrimsonBlaster=false;frameCrimsonBone=false;frameFiringBlaster=false;
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof PowerConstructEntity construct && event.getFrustum().isVisible(construct.getBoundingBox().inflate(1))) {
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
                if (construct.kind() == captureKind) frameConstructAge = Math.max(frameConstructAge, construct.tickCount);
                if(construct.kind()==PowerConstructEntity.BLASTER&&construct.beamLength()>0){
                    beamGeometry.put("length",construct.beamLength());beamGeometry.put("direction",List.of(construct.visualDirection().x,construct.visualDirection().y,construct.visualDirection().z));
                    beamGeometry.put("yaw",construct.getYRot());beamGeometry.put("pitch",construct.getXRot());
                }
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
                    Vec3 pos=center.add(right.scale(-.95+i*.15)).subtract(up.scale(.9+Math.sin(i*.4+progress*2)*.15));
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
        if (finished || captureName == null || mc.level == null || mc.getOverlay()!=null || worldFrames < captureAfterFrames) return;
        if(captureName.equals("epic_trail_crimson")&&(!NativeEpicTrailSmoke.visibleFrame()||!animatedArmor.attackReady()))return;
        if(captureName.equals("epic_trail_crimson")){epicTrails.recordFrame();animatedArmor.recordAttack();}
        if(captureName.equals("epic_armor_idle_high")&&!animatedArmor.active())return;
        if((captureName.equals("epic_armor_idle_low")||captureName.equals("epic_armor_optout"))&&!animatedArmor.absent())return;

        if(captureName.startsWith("wom_trail_attack_")&&(!NativeWomTrailSmoke.visibleFrame()||!animatedArmor.active()))return;
        if(captureName.startsWith("wom_trail_attack_"))womTrails.recordFrame(captureName);
        boolean appearanceCapture = captureName.equals("appearance_studio");
        boolean inspectionCapture=captureName.equals("gate_inspection")||captureName.equals("gate_inspection_break");
        boolean equipmentCapture=captureName.startsWith("equipment_preview_");
        boolean nativeGateCapture=captureName.equals("native_gate_rank_badge");
        if(nativeGateCapture ? com.huntersandgates.client.appearance.NativeGateScreenBridge.snapshot(mc.screen).isEmpty() :
                appearanceCapture ? !(mc.screen instanceof AppearanceScreen) :
                inspectionCapture ? !(mc.screen instanceof GateInspectionScreen) :
                equipmentCapture ? !(mc.screen instanceof EquipmentPreviewScreen) :
                (captureName.equals("system_icon_atlas")||captureName.equals("system_skill_textures")) ? !(mc.screen instanceof SystemIconSmokeScreen) :
                captureName.equals("native_sls_skills") ? !nativeSlsWindow.ready() :
                (captureName.startsWith("slr_art_")||captureName.startsWith("forgeworks_art_")||captureName.startsWith("epicfight_art_")||captureName.startsWith("wom_art_")||captureName.startsWith("society_art_")) ? !(mc.screen instanceof SlrArtSmokeScreen) : mc.screen!=null)return;
        if (captureKind >= 0 && (frameKinds & (1 << captureKind)) == 0) return;
        if (captureKind >= 0 && !captureViewApplied) return;
        if (captureMinimumAge > frameConstructAge) return;
        if (captureName.equals("gaster_blaster")&&(!observedCrimsonEyeCue||!NativeEyeLayerSmoke.crimsonBlasterSubmitted()))return;
        if (captureName.equals("gaster_beam")&&!frameFiringBlaster)return;
        try {
            Files.createDirectories(output);
            String name = captureName;
            shaderEnvironment.sampleFrame(name);
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Set<Integer> colors = new HashSet<>();
                for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
                boolean iconFrame=name.equals("system_icon_atlas")||name.equals("system_skill_textures");
                boolean societyFrame=name.startsWith("society_art_");
                if(iconFrame||societyFrame){
                    // Flat-color art deliberately has a small palette. Its own
                    // spatial foreground/background checks below are stricter
                    // than unrelated scene-wide color diversity.
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    LOG.info("Icon fixture dimensions {}x{} sampled colors {}",image.getWidth(),image.getHeight(),colors.size());
                }
                boolean lightingFrame=VeilLightingProbe.requested()&&name.startsWith("veil_light_");
                if(lightingFrame){
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    veilProbe.sample(name,image);
                }
                check(image.getWidth()>=640&&image.getHeight()>=360
                        &&(lightingFrame||((iconFrame||societyFrame)?colors.size()>=3:colors.size()>32)),"Framebuffer is too small or blank");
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
                if(name.equals("native_red_gate_low")||name.equals("native_red_gate_high")
                        ||name.startsWith("native_portal1_")||name.startsWith("native_datapack_gate_")){
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    recordNativePortalFrame(name,image,name.startsWith("native_red_gate_")?
                            nativeRedGateSource:nativePortalVariantSource);
                    passed.add("native "+name+" actual renderer and quality budget verified");
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
                }
                if(nativeGateCapture){
                    image.writeToFile(output.resolve("diagnostic-"+name+".png"));
                    var snapshot=com.huntersandgates.client.appearance.NativeGateScreenBridge.snapshot(mc.screen).orElseThrow();
                    check(snapshot.appearance().rank()==GateAppearance.Rank.S
                            &&snapshot.appearance().state()==GateAppearance.State.UNKNOWN
                            &&snapshot.appearance().kind()==GateAppearance.Kind.UNKNOWN
                            &&snapshot.reportedBreakTicks().isEmpty(),"Native disclosed gate rank was not preserved");
                    check(com.huntersandgates.client.appearance.NativeGateScreenBridge.fits(mc.screen),
                            "Native rank badge fixture has insufficient GUI space");
                    double sx=image.getWidth()/(double)mc.screen.width,sy=image.getHeight()/(double)mc.screen.height;
                    int matched=0,total=0;
                    // The solid independent rank accent has a known location.
                    // Native rank text elsewhere cannot satisfy this check.
                    for(int y=(int)(8*sy);y<(int)(30*sy);y++)
                        for(int x=(int)(8*sx);x<(int)(11*sx);x++){
                            int pixel=image.getPixelRGBA(x,y);
                            int r=pixel&255,g=pixel>>8&255,b=pixel>>16&255;
                            total++;
                            if(Math.abs(r-255)<=10&&Math.abs(g-218)<=10&&Math.abs(b-120)<=10)matched++;
                        }
                    check(total>30&&matched>=total*.8,
                            "Native gate rank accent did not render in its own region: "+matched+"/"+total);
                    passed.add("actual native gate rank accent is visible in framebuffer");
                    Files.deleteIfExists(output.resolve("diagnostic-"+name+".png"));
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
                screenshots.put(name, Map.of("filename", name + ".png", "width", image.getWidth(), "height", image.getHeight(),
                        "sampled_colors", colors.size(), "world_frame", worldFrames, "construct_kind", captureKind,
                        "construct_age", frameConstructAge, "viewpoint", appearanceCapture ? "native appearance screen" : inspectionCapture ? "read-only gate inspection fixture" : equipmentCapture ? "equipment sample gallery" : captureKind >= 0 ? "test-only oblique viewport; player aim unchanged" : "normal third-person",
                        "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(output.resolve(name + ".png"))))));
            }
            captureName = null;
        } catch (Throwable error) { fail(error); }
    }

    private void fail(Throwable error) {
        if (finished) return;
        finished = true;
        LOG.error("HUNTERS_GATES_CLIENT_SMOKE_FAILED at {}", current == null ? "startup" : current.name(), error);
        report("failed", error.toString());
        mc.stop();
    }

    private void report(String status, String error) {
        try {
            Files.createDirectories(output);
            Map<String, Object> evidence = new LinkedHashMap<>();
            evidence.put("schema", 1);
            if(ShaderSmokeEnvironment.equipmentRequested())evidence.put("verification_scope","equipment-shader-only");
            evidence.put("status", status);
            evidence.put("source_commit", System.getenv().getOrDefault("GITHUB_SHA", "local"));
            evidence.put("recorded_at", Instant.now().toString());
            evidence.put("input", ShaderSmokeEnvironment.equipmentRequested()?"native equipped item and animation fixture, no synthetic particle":"synthetic KeyMapping transitions through native SLR mixin and local network connection");
            evidence.put("fixture", ShaderSmokeEnvironment.equipmentRequested()?"isolated equipped armor stands and actual native Epic Fight attack; no power or System access claims":"isolated flat survival world; native class setup is test-only; power tests never grant System access; final native window fixture temporarily grants/restores its test-only flag");
            evidence.put("human_visual_acceptance", "not_claimed");
            evidence.put("physical_keyboard_and_epic_fight_guard", "not_claimed");
            evidence.put("world_frames", worldFrames);
            if(!frameIntervals.isEmpty()){
                var samples=frameIntervals.stream().sorted().toList();
                evidence.put("frame_intervals_ms",Map.of("samples",samples.size(),"mean",samples.stream().mapToDouble(Double::doubleValue).average().orElse(0),"p95",samples.get((int)((samples.size()-1)*.95)),"p99",samples.get((int)((samples.size()-1)*.99)),"max",samples.getLast(),"scope","30 FPS capped integrated-client smoke including setup/reconnect; diagnostic, not steady-state FPS"));
            }
            if(VeilLightingProbe.requested()){
                evidence.put("veil_environment",veilProbe.environment());
                evidence.put("veil_wall_samples",veilProbe.samples());
                evidence.put("veil_budget_receipts",veilProbe.budgetReceipts());
                evidence.put("veil_path_receipts",veilProbe.pathReceipts());
                evidence.put("veil_shortcut_diagnostic",shortcutLightingDiagnostic());
            }else evidence.put("shader_environment",shaderEnvironment.environment());
            evidence.put("native_portal_receipts",nativePortalReceipts);
            evidence.put("native_portal_pass_diagnostic",
                    com.huntersandgates.client.appearance.NativeGateWorldDecorations.passDiagnostic());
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
            evidence.put("observed_render_types", renderKinds.stream().sorted().toList());
            evidence.put("checks", passed);
            evidence.put("screenshots", screenshots);
            evidence.put("observed_beam_geometry",beamGeometry);
            evidence.put("city_resource_packs",cityPacks.evidence());
            evidence.put("equipment_pilot",equipmentPilot.evidence());
            evidence.put("epic_trail_pilot",epicTrails.evidence());
            evidence.put("epic_animated_armor",animatedArmor.evidence());
            evidence.put("wom_trail_pilot",womTrails.evidence());
            evidence.put("native_sls_icons",nativeSlsIcons);
            evidence.put("native_sls_window",nativeSlsWindowEvidence);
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
