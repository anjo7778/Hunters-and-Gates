package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.client.PowerConstructRenderer;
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
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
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
    private int captureAfterFrames;
    private String captureName;
    private int captureKind = -1;
    private int captureMinimumAge;
    private boolean captureViewApplied;
    private boolean holdNativeUse;
    private boolean holdPhaseForward;
    private String galleryInput;
    private int galleryInputStart;
    private String captureSource;
    private final Set<String> galleryCasts=new HashSet<>();
    private final Map<String,Object> galleryGameplay=new LinkedHashMap<>();
    private final Map<String,Set<String>> galleryNativeModels=new LinkedHashMap<>();
    private double galleryMana;
    private double galleryBaseScale=1;
    private UUID galleryOpponent;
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
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{if(mc.screen==null){
            // Normal desktop mouse movement must not steer an unattended fixture.
            mc.mouseHandler.releaseMouse();
            if(holdNativeUse)mc.options.keyUse.setDown(true);if(holdPhaseForward)mc.options.keyUp.setDown(true);if(galleryInput!=null)mc.options.keyHotbarSlots[0].setDown((tick-galleryInputStart)%8<2);
        }});
        NeoForge.EVENT_BUS.addListener(this::worldRendered);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre event)->FamilyRenderAudit.beginFrame());
        NeoForge.EVENT_BUS.addListener(this::frameRendered);
        NeoForge.EVENT_BUS.addListener(this::captureView);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre event)->{
            // This mod exists only in the disposable test world. Society's normal
            // background population must not attack/interfere with cast fixtures.
            if(finished||playerId==null)return;
            var player=event.getServer().getPlayerList().getPlayer(playerId);if(player==null)return;
            player.serverLevel().getEntitiesOfClass(net.solocraft.entity.HunterEntity.class,player.getBoundingBox().inflate(96),h->!h.getUUID().equals(galleryOpponent)).forEach(net.minecraft.world.entity.Entity::discard);
        });
        plan();
        report("running", null);
    }

    private void plan() {
        waitFor("title screen ready", () -> mc.screen instanceof TitleScreen && mc.getOverlay() == null);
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
        action("retain client identity", () -> {playerId = mc.player.getUUID();mc.getWindow().setTitle("Hunters & Gates automated verification - disposable");});
        waitTicks("settle native startup and tutorial before short-lived casts",160);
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
        castWithCapture("gaster_blaster", 8, PowerConstructEntity.BLASTER);
        action("arm blaster beam capture", () -> {
            beginCapture("gaster_beam", PowerConstructEntity.BLASTER);
            captureMinimumAge = 26;
        });
        waitFor("blaster firing frame captured", () -> screenshots.containsKey("gaster_beam"));
        waitTicks("blaster charge and beam render interval", 32);
        serverAction("blaster expires normally", p -> check(constructs(p) == 0, "Blaster outlived its bounded cast"));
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
            check(savedClass.equals(NativeHunterAccess.hunterClass(p).toString()), "Native class changed after reconnect");
            check(savedRank.equals(NativeHunterAccess.rank(p)), "Native rank changed after reconnect");
            check(NativeHunterAccess.hasLearned(p, ability("gaster_blaster")), "Native learned skill was not saved");
            check(!NativeHunterAccess.isSystemPlayer(p), "Reconnect unexpectedly granted the native System");
            check(constructs(p) == 0, "Transient constructs restored from save");
            check(PowerCombat.kineticEnergy(p) == 0, "Transient energy restored from save");
        });
        waitFor("saved native skills synchronize again", () -> NativeHunterAccess.hasLearned(mc.player, ability("gaster_blaster")));
        screenshot("reconnected", -1);
        action("render evidence complete", () -> {
            check(renderKinds.containsAll(Set.of(PowerConstructEntity.BONE, PowerConstructEntity.SWORD, PowerConstructEntity.BLASTER)),
                    "Missing a synchronized construct renderer in actual world frames");
            check(screenshots.size() >= 8, "Missing client frame evidence");
        });
        action("clean singleplayer shutdown", this::disconnectTestWorld);
    }

    private void planFamilyGallery(){
        Set<String> legacy=Set.of("bone_barrage","shortcut","gaster_blaster","lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");
        for(var skill:PowerCatalog.get().abilities().values()){
            if(legacy.contains(skill.id()))continue;
            String id=skill.id();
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
                spawnTarget(p,5);target(p).setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY)){
                    clearTargets(p);
                    var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("sololeveling:hunter"));
                    var opponent=(net.solocraft.entity.HunterEntity)type.create(p.serverLevel());opponent.setNoAi(true);opponent.setNoGravity(true);opponent.setPos(.5,81,7);
                    opponent.getPersistentData().putString("huntersgates_family_v1","fire");NpcPowerProfiles.ensure(opponent);p.serverLevel().addFreshEntity(opponent);galleryOpponent=opponent.getUUID();
                    if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay")))check(PowerEngine.execute(p,PowerCatalog.get().abilities().get(skill.family()+"_1")),"Cannot prepare captured echo");
                }
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.KINETIC_RELEASE)){
                    PowerRuntime.activate(p,"gallery_brace",new PowerCatalog.Step(PowerCatalog.Operator.BARRIER,Map.of("capacity",new com.google.gson.JsonPrimitive(4),"mode",new com.google.gson.JsonPrimitive("kinetic_guard"))));
                    p.invulnerableTime=0;p.hurt(p.damageSources().mobAttack(target(p)),8);check(PowerCombat.kineticEnergy(p)>0,"Gallery kinetic charge must come from real mitigation");resetPosition(p);
                }
                refill(p);
                galleryMana=HunterMana.current(p);
            });
            waitFor("gallery native sync "+id,()->mc.player!=null&&clientVars()!=null&&clientVars().combatmode&&clientVars().PskillPage==1&&ability(id).equals(NativeHunterAccess.equipped(mc.player,1))&&NativeHunterAccess.hasLearned(mc.player,ability(id)));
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
                check(HunterMana.current(p)<galleryMana,"Native gallery cast had no gameplay effect: "+id+" "+evidence);
                galleryCasts.add(id);return true;
            });
            action("gallery native input released "+id,()->{galleryInput=null;mc.options.keyHotbarSlots[0].setDown(false);});
            waitFor("gallery real render "+id,()->screenshots.containsKey("family_"+id)&&FamilyRenderAudit.saw(id));
            if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.BEAM)){
                action("gallery beam arm "+id,()->{beginCapture("firing_"+id,skill.family().equals("sans")?PowerConstructEntity.BLASTER:PowerConstructEntity.SPELL_BEAM);captureSource=id;captureMinimumAge=skill.steps().stream().filter(s->s.type()==PowerCatalog.Operator.BEAM).findFirst().orElseThrow().integer("charge_ticks",16);});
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
            if(galleryOpponent!=null){var old=p.serverLevel().getEntity(galleryOpponent);if(old!=null)old.discard();galleryOpponent=null;}
            vars(p).Player=false;vars(p).Level=1;vars(p).prevLevel=1;vars(p).syncPlayerVariables(p);
        });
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
    private void screenshot(String name, int kind) {
        action("request " + name + " screenshot", () -> beginCapture(name, kind));
        waitFor(name + " screenshot saved", () -> screenshots.containsKey(name));
    }
    private void beginCapture(String name, int kind) {
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        captureSource=null;
        captureName = name;
        captureKind = kind;
        captureMinimumAge = kind == PowerConstructEntity.SWORD ? 6 : kind >= 0 ? 4 : 0;
        captureAfterFrames = worldFrames + (kind < 0 ? 4 : 0);
        captureViewApplied = false;
    }

    private void captureView(ViewportEvent.ComputeCameraAngles event) {
        if (finished || captureName == null || captureKind < 0&&captureSource==null || mc.level == null || mc.player == null) return;
        // NeoForge fires this event BEFORE Camera.setup applies its third-person
        // offset. Changing only the render angles naturally orbits that camera;
        // the real camera/input entity and player aim remain unchanged. Never
        // call Camera.setup here: it would recursively fire this same event.
        event.setYaw(mc.player.getYRot()-40.6f);
        event.setPitch(net.minecraft.util.Mth.clamp(mc.player.getXRot()+13,-70,70));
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
            if (System.nanoTime() - totalStart > 1_200_000_000_000L) throw new IllegalStateException("Rendered all-family verification exceeded twenty minutes");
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
        frameKinds = 0;
        frameConstructAge = 0;
        for (var entity : mc.level.entitiesForRendering()) {
            if(captureSource!=null&&event.getFrustum().isVisible(entity.getBoundingBox())){
                var skill=PowerCatalog.get().abilities().get(captureSource);
                String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                if(skill.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.SUMMON&&s.text("entity","").equals(type)))galleryNativeModels.computeIfAbsent(captureSource,k->new HashSet<>()).add(type);
            }
            if (entity instanceof PowerConstructEntity construct && event.getFrustum().isVisible(construct.getBoundingBox().inflate(1))) {
                check(mc.getEntityRenderDispatcher().getRenderer(construct) instanceof PowerConstructRenderer,
                        "Synchronized construct is missing its production renderer");
                renderKinds.add(construct.kind());
                frameKinds |= 1 << construct.kind();
                if (construct.kind() == captureKind) frameConstructAge = Math.max(frameConstructAge, construct.tickCount);
                if(construct.kind()==PowerConstructEntity.BLASTER&&construct.beamLength()>0){
                    beamGeometry.put("length",construct.beamLength());beamGeometry.put("direction",List.of(construct.visualDirection().x,construct.visualDirection().y,construct.visualDirection().z));
                    beamGeometry.put("yaw",construct.getYRot());beamGeometry.put("pitch",construct.getXRot());
                }
            }
        }
    }

    private void frameRendered(RenderFrameEvent.Post event) {
        if (finished || captureName == null || mc.level == null || mc.screen != null || worldFrames < captureAfterFrames) return;
        if (captureKind >= 0 && (frameKinds & (1 << captureKind)) == 0) return;
        if (captureKind >= 0 && !captureViewApplied) return;
        if(captureSource!=null&&!FamilyRenderAudit.inFrame(captureSource))return;
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.TRANSFORMATION&&s.parameters().containsKey("scale")).anyMatch(s->Math.abs(mc.player.getAttributeValue(Attributes.SCALE)-galleryBaseScale*s.number("scale",1))>.01))return;
        if(captureSource!=null&&PowerCatalog.get().abilities().get(captureSource).steps().stream().filter(s->s.type()==PowerCatalog.Operator.SUMMON).anyMatch(s->!galleryNativeModels.getOrDefault(captureSource,Set.of()).contains(s.text("entity",""))))return;
        if (captureMinimumAge > frameConstructAge) return;
        try {
            Files.createDirectories(output);
            String name = captureName;
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Set<Integer> colors = new HashSet<>();
                for (int y = 0; y < image.getHeight(); y += 11) for (int x = 0; x < image.getWidth(); x += 11) colors.add(image.getPixelRGBA(x, y));
                check(image.getWidth() >= 640 && image.getHeight() >= 360 && colors.size() > 32, "Framebuffer is too small or blank");
                image.writeToFile(output.resolve(name + ".png"));
                screenshots.put(name, Map.of("filename", name + ".png", "width", image.getWidth(), "height", image.getHeight(),
                        "sampled_colors", colors.size(), "world_frame", worldFrames, "construct_kind", captureKind,
                        "construct_age", frameConstructAge, "client_actor_scale",mc.player.getAttributeValue(Attributes.SCALE),"viewpoint", captureKind >= 0||captureSource!=null ? "test-only oblique viewport; player aim unchanged" : "normal third-person",
                        "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(output.resolve(name + ".png"))))));
            }
            captureName = null;
        } catch (Throwable error) { fail(error); }
    }

    private void fail(Throwable error) {
        if (finished) return;
        finished = true;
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
            evidence.put("input", "synthetic KeyMapping transitions through native SLR mixin and local network connection");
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
            evidence.put("checks", passed);
            evidence.put("screenshots", screenshots);
            evidence.put("observed_beam_geometry",beamGeometry);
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
