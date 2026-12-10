package com.huntersandgates.test.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterAppearanceResolver;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.presence.HunterSkinLibrary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.SecretaryEntity;
import net.solocraft.init.SololevelingModEntities;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.event.types.render.AnimatedArmorTextureEvent;
import yesman.epicfight.api.client.event.types.render.PrepareModelEvent;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Disposable physical NPC route, never a production controller. A test-only
 * MOVE goal holds the route against random wandering; PathNavigation and normal
 * Mob ticks perform every step. No fixture calls an animation or moves an actor
 * after its initial spawn. The actual renderer and native pose are observed.
 */
public final class NativeNpcLocomotionClientProbe {
    public enum Stage {
        HUNTER_IDLE("npc_hunter_idle", false, false),
        HUNTER_WALK("npc_hunter_walk", true, false),
        HUNTER_RUN("npc_hunter_run", true, true),
        HUNTER_STOP("npc_hunter_stopped", false, false),
        UNMANAGED_HUNTER_WALK("npc_unmanaged_hunter_walk", true, false),
        SECRETARY_IDLE("npc_secretary_idle", false, false);

        final String capture;
        final boolean moving;
        final boolean sprint;
        Stage(String capture, boolean moving, boolean sprint) {
            this.capture = capture; this.moving = moving; this.sprint = sprint;
        }
        public String captureName() { return capture; }
        boolean secretary() { return this == SECRETARY_IDLE; }
        boolean unmanaged() { return this == UNMANAGED_HUNTER_WALK; }
        LivingMotions motion() { return moving ? (sprint ? LivingMotions.RUN : LivingMotions.WALK) : LivingMotions.IDLE; }
        String animation() {
            return (moving ? (sprint ? Animations.BIPED_RUN : Animations.BIPED_WALK) : Animations.BIPED_IDLE)
                    .registryName().toString();
        }
    }

    private static final String PATCH = "com.huntersandgates.integration.epic.NativeHumanLocomotionPatch";
    private static final String RENDERER = "com.huntersandgates.client.epic.NativeHumanLocomotionRenderer";
    private static volatile UUID hunterId, unmanagedId, secretaryId;
    private static volatile String nativeSkin, expectedHunterTexture;
    private static volatile Map<String, Object> serverEvidence = Map.of();
    private static final Map<String, Object> clientEvidence = new LinkedHashMap<>();
    private static final Map<String, Object> screenshots = new LinkedHashMap<>();
    // Server-thread-only actors and snapshots.
    private static SocietyHunterProfile profile;
    private static HunterEntity hunter;
    private static HunterEntity unmanaged;
    private static SecretaryEntity secretary;
    private static RouteGoal route, unmanagedRoute;
    private static List<WrappedGoal> hunterGoals, unmanagedGoals, secretaryGoals;
    private static Object hunterNavigation, unmanagedNavigation, secretaryNavigation;
    private static double originalSpeed, unmanagedSpeed;
    private static float originalHealth;
    private static long originalXp, originalPower, originalSkillUses;
    private static long preparedTick, stageTick;
    private static Vec3 stageServerStart, routeDestination;
    private static Stage serverStage;
    private static boolean pathAccepted;
    private static double baseX, baseY, baseZ;
    private static final Map<String, Object> serverStages = new LinkedHashMap<>();
    // Client-thread-only completed-render observations.
    private static Stage clientStage;
    private static PrepareModelEvent prepared;
    private static Sample sample;
    private static boolean stageCaptured;
    private static int frame;
    private static int armorEvents;
    private static int frameOverlayDraws;

    private NativeNpcLocomotionClientProbe() {}

    public static void install() {
        EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(event -> {
            if (clientStage != null && currentId().equals(event.getEntityPatch().getOriginal().getUUID())) prepared = event;
        }, "huntersgates:npc_locomotion_client_probe");
        EpicFightClientEventHooks.Render.ANIMATED_ARMOR_TEXTURE.registerEvent(event -> {
            if (clientStage != null && !clientStage.secretary() && hunterId.equals(event.getLivingEntity().getUUID())
                    && event.getEquipmentSlot() == EquipmentSlot.CHEST && event.getItemStack().is(Items.IRON_CHESTPLATE))
                armorEvents++;
        }, "huntersgates:npc_locomotion_armor_probe");
    }

    public static void prepare(ServerPlayer player) {
        require(player.server.isSameThread() && hunterId == null && NativeSocietyClientProbe.ready(player),
                "NPC locomotion fixture requires initialized native Society on the actual server thread");
        var level = player.serverLevel();
        baseX = Math.floor(player.getX()); baseY = Math.floor(player.getY()) + 2; baseZ = Math.floor(player.getZ());
        for (int x = -12; x <= 16; x++) for (int z = -14; z <= 16; z++) {
            level.setBlock(new BlockPos((int) baseX + x, (int) baseY - 1, (int) baseZ + z),
                    (z == 5 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState(), 3);
            for (int y = 0; y < 4; y++) level.setBlock(new BlockPos((int) baseX + x, (int) baseY + y, (int) baseZ + z),
                    Blocks.AIR.defaultBlockState(), 3);
        }
        level.setDayTime(6_000);
        // Native Society deliberately unloads managed presence when only
        // spectators are nearby. A normal Creative observer remains eligible
        // while its ordinary flying ability holds the disposable camera steady.
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(baseX, baseY + .4, baseZ);
        player.setDeltaMovement(Vec3.ZERO);
        var data = HunterSocietySavedData.get(player.server.overworld());
        profile = new SocietyHunterProfile(UUID.randomUUID(), null, "Locomotion Hunter", "E", "Fighter");
        profile.level = 1; profile.potential = 50; profile.awakeningPower = 100; profile.powerCeiling = 200;
        profile.weaponLoadoutAssigned = true; profile.mainWeaponId = "minecraft:iron_sword"; profile.offWeaponId = "";
        HunterProgressionRules.recalculatePower(profile);
        HunterAppearanceResolver.ensureAppearance(profile);
        data.putHunterProfile(profile);
        require(!player.isSpectator() && HunterPresenceManager.canMaterialize(profile),
                "The actual observer and native profile must remain eligible for ordinary Society presence");
        nativeSkin = HunterAppearanceResolver.skinKey(profile);
        require(HunterSkinLibrary.isPackSkin(profile.appearanceSkinId), "Fixture must use a real packaged Hunter skin");
        expectedHunterTexture = HunterAppearanceResolver.textureLocation(nativeSkin).toString();
        hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
        unmanaged = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
        secretary = (SecretaryEntity) SololevelingModEntities.SECRETARY.get().create(level);
        require(hunter != null && unmanaged != null && secretary != null, "The native Hunter and Secretary factories must exist");
        hunter.setPos(baseX - 4, baseY, baseZ + 6);
        hunter.setYRot(140); hunter.setYHeadRot(140); hunter.setPersistenceRequired();
        hunter.setNoAi(false);
        profile.presenceAnchored = true; profile.presenceEntityId = hunter.getUUID();
        profile.presenceX = hunter.getX(); profile.presenceY = hunter.getY(); profile.presenceZ = hunter.getZ();
        profile.presenceLastSeenTick = level.getGameTime();
        HunterPresenceManager.syncIdentity(profile, hunter, level.getGameTime());
        hunterGoals = new ArrayList<>(hunter.goalSelector.getAvailableGoals());
        hunterNavigation = hunter.getNavigation();
        unmanaged.setPos(baseX - 4, baseY, baseZ - 6); unmanaged.setNoAi(false); unmanaged.setPersistenceRequired();
        unmanaged.setCustomName(Component.literal("Native layered Hunter")); unmanaged.setCustomNameVisible(true);
        unmanagedGoals = new ArrayList<>(unmanaged.goalSelector.getAvailableGoals());
        unmanagedNavigation = unmanaged.getNavigation();
        secretary.setPos(baseX + 3, baseY, baseZ + 10);
        secretary.setYRot(180); secretary.setYHeadRot(180);
        secretary.setCustomName(Component.literal("Association Secretary")); secretary.setCustomNameVisible(true);
        require(secretary.isNoAi(), "Secretary's native stationary role must remain unchanged");
        secretaryGoals = new ArrayList<>(secretary.goalSelector.getAvailableGoals());
        secretaryNavigation = secretary.getNavigation();
        hunterId = hunter.getUUID(); unmanagedId = unmanaged.getUUID(); secretaryId = secretary.getUUID();
        require(level.addFreshEntity(hunter) && level.addFreshEntity(unmanaged) && level.addFreshEntity(secretary), "All real native bodies must join the world");
        // Native presence otherwise sheaths idle Hunters. Open the real native
        // readiness state once, then let its equipment ticks retain the sword.
        // This state disappears with the disposable body/profile at cleanup.
        HunterEquipmentManager.setRaidReady(hunter, profile);
        // Choose one visible original native variant after native join setup.
        unmanaged.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
        unmanaged.getEntityData().set(HunterEntity.DATA_TopIn, 1);
        unmanaged.getEntityData().set(HunterEntity.DATA_TopOut, 1);
        unmanaged.getEntityData().set(HunterEntity.DATA_Bottom, 1);
        unmanaged.getEntityData().set(HunterEntity.DATA_Foot, 1);
        unmanaged.getEntityData().set(HunterEntity.DATA_Hair, 1);
        unmanaged.getEntityData().set(HunterEntity.DATA_Eyes, 1);
        require(nativeGoalsPreserved(), "Installing the production patches changed native goals or navigation");
        route = new RouteGoal(); hunter.goalSelector.addGoal(0, route);
        unmanagedRoute = new RouteGoal(); unmanaged.goalSelector.addGoal(0, unmanagedRoute);
        preparedTick = level.getGameTime();
        data.setDirty();
        updateServer(Map.of("hunter_uuid", hunterId.toString(), "unmanaged_hunter_uuid", unmanagedId.toString(), "secretary_uuid", secretaryId.toString(),
                "profile_uuid", profile.hunterId.toString(), "skin_key", nativeSkin,
                "original_hunter_texture", expectedHunterTexture,
                "route_fixture", "Test-only MOVE/LOOK goal retains native goals; each stage requests one native PathNavigation route and sets sprint once; ordinary Mob ticks produce movement without repeated path, sprint, animation, or actor-position writes",
                "equipment_fixture", "Native HunterEquipmentManager.setRaidReady called once after join; native equipment ticks retain the configured sword; chestplate added once before walking; disposable bodies and profile removed after the sequence",
                "secretary_fixture", "Original NoAI role retained; actual idle rendering only",
                "observer", "Creative observer with native flying ability in disposable flat test world; counts as a nearby player under ordinary Society presence rules"));
    }

    public static boolean settled(ServerPlayer player) {
        requireActors(player);
        if (player.serverLevel().getGameTime() - preparedTick < 24 || !hunter.onGround() || !unmanaged.onGround()) return false;
        requirePatch(hunter); requirePatch(unmanaged); requirePatch(secretary);
        require(nativeGoalsPreserved(), "Native goals or navigation changed after normal entity ticks");
        originalSpeed = hunter.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        unmanagedSpeed = unmanaged.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        originalHealth = hunter.getHealth(); originalXp = profile.xp; originalPower = profile.power;
        originalSkillUses = profile.combatSkillsUsed;
        updateServer(Map.of("server_patch", requirePatch(hunter).getClass().getName(),
                "original_movement_speed", originalSpeed, "native_goals_preserved", true,
                "hunter_native_goal_count", hunterGoals.size(), "secretary_native_goal_count", secretaryGoals.size(),
                "navigation_class", hunter.getNavigation().getClass().getName()));
        return true;
    }

    public static void beginServer(ServerPlayer player, Stage stage) {
        requireActors(player);
        serverStage = stage; stageTick = player.serverLevel().getGameTime();
        Mob actor = stage.secretary() ? secretary : stage.unmanaged() ? unmanaged : hunter;
        if (stage.unmanaged()) player.teleportTo(baseX, baseY + .4, baseZ - 12);
        else if (stage.secretary()) player.teleportTo(baseX + 3, baseY + .4, baseZ + 4);
        stageServerStart = actor.position();
        pathAccepted = false; routeDestination = null;
        if (stage == Stage.HUNTER_WALK) hunter.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        if (stage.moving) {
            actor.setSprinting(stage.sprint);
            routeDestination = new Vec3(stage.sprint ? baseX - 10 : baseX + 12, baseY, baseZ + (stage.unmanaged() ? -6 : 6));
            pathAccepted = actor.getNavigation().moveTo(routeDestination.x, routeDestination.y, routeDestination.z,
                    stage.sprint ? 1.2 : .65);
            require(pathAccepted, "Native pathfinder rejected the unobstructed disposable route");
        } else {
            hunter.getNavigation().stop(); hunter.setSprinting(false);
        }
    }

    public static boolean serverReady(ServerPlayer player) {
        requireActors(player);
        require(serverStage != null, "No native movement stage is active");
        Mob actor = serverStage.secretary() ? secretary : serverStage.unmanaged() ? unmanaged : hunter;
        require(nativeGoalsPreserved(), "Production animation integration replaced native movement ownership");
        require(hunter.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == originalSpeed,
                "Presentation changed the original movement-speed attribute");
        require(unmanaged.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == unmanagedSpeed,
                "Presentation changed the unmanaged Hunter movement-speed attribute");
        require(hunter.getHealth() == originalHealth && profile.xp == originalXp && profile.power == originalPower
                        && profile.combatSkillsUsed == originalSkillUses, "Locomotion presentation altered combat/progression state");
        require(hunter.getMainHandItem().is(Items.IRON_SWORD), "Native held weapon was lost during animation");
        require(unmanaged.getMainHandItem().is(Items.WOODEN_SWORD)
                        && unmanaged.getEntityData().get(HunterEntity.DATA_TopOut) == 1
                        && unmanaged.getEntityData().get(HunterEntity.DATA_Bottom) == 1
                        && unmanaged.getEntityData().get(HunterEntity.DATA_Hair) == 1,
                "Ordinary Hunter lost its original visible native clothing/face variants");
        require(!HunterPresenceManager.isSocietyCombatant(unmanaged), "The ordinary Hunter fixture acquired a Society identity");
        if (serverStage.moving) return horizontal(actor.position(), stageServerStart) > .75
                && actor.isSprinting() == serverStage.sprint;
        return player.serverLevel().getGameTime() - stageTick >= 8 && actor.getDeltaMovement().horizontalDistanceSqr() < .0001;
    }

    public static void finishServer(ServerPlayer player) {
        require(serverReady(player), "Native movement outcome was not ready when captured");
        Mob actor = serverStage.secretary() ? secretary : serverStage.unmanaged() ? unmanaged : hunter;
        var record = new LinkedHashMap<String, Object>();
        record.put("entity_uuid", actor.getUUID().toString()); record.put("native_tick_count", player.serverLevel().getGameTime() - stageTick);
        record.put("server_start", point(stageServerStart)); record.put("server_end", point(actor.position()));
        record.put("server_displacement", horizontal(actor.position(), stageServerStart));
        record.put("path_accepted", pathAccepted); record.put("sprinting", actor.isSprinting());
        record.put("no_ai", actor.isNoAi()); record.put("native_goals_preserved", nativeGoalsPreserved());
        record.put("base_speed_preserved", hunter.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() == originalSpeed);
        if (routeDestination != null) record.put("route_destination", point(routeDestination));
        serverStages.put(serverStage.name(), Map.copyOf(record));
        updateServer(Map.of("stages", Map.copyOf(serverStages)));
        hunter.getNavigation().stop(); hunter.setSprinting(false);
        unmanaged.getNavigation().stop(); unmanaged.setSprinting(false);
    }

    public static void serverTick(ServerPlayer player) {
        if (hunterId == null) return;
        // Test-world cleanup follows the same bounded isolation as the full client suite.
        player.serverLevel().getEntitiesOfClass(HunterEntity.class, player.getBoundingBox().inflate(48),
                body -> !body.getUUID().equals(hunterId) && !body.getUUID().equals(unmanagedId)).forEach(Entity::discard);
    }

    public static boolean clientReady() {
        Mob first = clientActor(hunterId), second = clientActor(secretaryId), third = clientActor(unmanagedId);
        if (!(first instanceof HunterEntity hunterBody) || !(second instanceof SecretaryEntity) || !(third instanceof HunterEntity)) return false;
        requirePatch(first); requirePatch(second); requirePatch(third);
        return nativeSkin.equals(HunterAppearanceResolver.syncedSkinKey(hunterBody))
                && first.getMainHandItem().is(Items.IRON_SWORD);
    }

    public static void beginClient(Stage stage) {
        require(clientReady(), "Native NPC identities/skin/equipment have not synchronized");
        clientStage = stage; stageCaptured = false; prepared = null; armorEvents = 0;
        sample = new Sample(clientActor(currentId()).position());
        var mc = Minecraft.getInstance();
        mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = true;
        mc.mouseHandler.releaseMouse();
        aimCamera();
    }

    public static void beginFrame() { prepared = null; frameOverlayDraws = 0; frame++; }

    /** Called by a test-only wrapper after the original production overlay draw returned. */
    public static void completedOverlayDraw(Mob actor, ResourceLocation texture, RenderType type,
            SkinnedMesh mesh, Armature armature, OpenMatrix4f[] matrices) {
        if (clientStage == null || !clientStage.unmanaged() || sample == null || !actor.getUUID().equals(unmanagedId)) return;
        require(armature == requirePatch(actor).getArmature() && mesh == Meshes.BIPED.get()
                        && matrices != null && matrices.length >= armature.getJointNumber(),
                "Native clothing overlay did not draw the real actor's posed Epic Fight mesh");
        require(type.toString().contains(texture.toString()), "Passed overlay RenderType does not contain its actual native texture");
        sample.overlayDraws++; frameOverlayDraws++;
        if (sample.overlayTextures.size() < 32) sample.overlayTextures.add(texture.toString());
        long signature = 0xcbf29ce484222325L;
        for (int index = 0; index < Math.min(32, matrices.length); index++) {
            OpenMatrix4f m = matrices[index];
            require(m != null, "Native overlay transform array contains an absent joint");
            float[] values = {m.m00,m.m01,m.m02,m.m03,m.m10,m.m11,m.m12,m.m13,
                    m.m20,m.m21,m.m22,m.m23,m.m30,m.m31,m.m32,m.m33};
            for (float value : values) {
                require(Float.isFinite(value), "Native overlay transform is not finite");
                signature = (signature ^ Float.floatToIntBits((float) round(value))) * 0x100000001b3L;
            }
        }
        if (sample.overlayPoses.size() < 128) sample.overlayPoses.add(signature);
    }

    public static void aimCamera() {
        var mc = Minecraft.getInstance();
        if (clientStage == null || mc.player == null || mc.screen != null) return;
        Mob actor = clientActor(currentId()); if (actor == null) return;
        Vec3 delta = actor.position().add(0, actor.getBbHeight() * .53, 0).subtract(mc.player.getEyePosition());
        float yaw = (float) (Mth.atan2(-delta.x, delta.z) * 180 / Math.PI);
        float pitch = (float) (-Mth.atan2(delta.y, delta.horizontalDistance()) * 180 / Math.PI);
        mc.player.setYRot(yaw); mc.player.yRotO = yaw;
        mc.player.setXRot(pitch); mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw); mc.player.setYBodyRot(yaw);
    }

    public static void rendered(RenderLevelStageEvent event) {
        if (clientStage == null || sample == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Mob actor = clientActor(currentId());
        if (actor == null || prepared == null || prepared.isCanceled() || !event.getFrustum().isVisible(actor.getBoundingBox())) return;
        var patch = requirePatch(actor);
        require(prepared.getEntityPatch() == patch && prepared.getRenderer().getClass().getName().equals(RENDERER),
                "Frame did not draw the exact live NPC through the production Epic Fight renderer");
        require(prepared.getMesh().getMaxJointCount() > 4 && patch.getArmature().getJointNumber() > 4,
                "Actual NPC draw did not use a joint-weighted native mesh");
        String animation = patch.getClientAnimator().getPlayerFor(null).getRealAnimation().registryName().toString();
        sample.lastAnimation = animation; sample.lastMotion = patch.getCurrentLivingMotion().toString();
        if (!clientStage.animation().equals(animation) || !clientStage.motion().equals(patch.getCurrentLivingMotion())) return;
        var pose = patch.getClientAnimator().getPose(prepared.getPartialTicks());
        var joints = new TreeMap<String, List<Double>>();
        pose.getJointTransformData().forEach((name, transform) -> {
            if (name.startsWith("Thigh") || name.startsWith("Leg") || name.startsWith("Knee")) {
                var q = transform.rotation();
                joints.put(name, List.of(round(q.x), round(q.y), round(q.z), round(q.w)));
            }
        });
        require(joints.size() >= 2, "The actual native pose has no articulated leg joints");
        sample.jointNames.addAll(joints.keySet());
        if (sample.poses.size() < 128) sample.poses.add(joints.toString());
        sample.frames++; sample.lastDrawFrame = frame;
        sample.clientDisplacement = Math.max(sample.clientDisplacement, horizontal(actor.position(), sample.start));
        sample.renderer = prepared.getRenderer().getClass().getName();
        sample.mesh = prepared.getMesh().getClass().getName();
        sample.texture = texture(actor);
        if (!clientStage.secretary() && !clientStage.unmanaged()) {
            require(nativeSkin.equals(HunterAppearanceResolver.syncedSkinKey((HunterEntity) actor)), "Rendered Hunter lost its original synchronized skin");
            require(expectedHunterTexture.equals(sample.texture), "The real original renderer no longer resolves the Hunter's original texture");
            require(actor.getMainHandItem().is(Items.IRON_SWORD), "Rendered Hunter lost its synchronized weapon");
        }
        if (clientStage.unmanaged()) {
            var body = (HunterEntity) actor;
            require(body.getEntityData().get(HunterEntity.DATA_TopIn) == 1
                            && body.getEntityData().get(HunterEntity.DATA_TopOut) == 1
                            && body.getEntityData().get(HunterEntity.DATA_Bottom) == 1
                            && body.getEntityData().get(HunterEntity.DATA_Foot) == 1
                            && body.getEntityData().get(HunterEntity.DATA_Hair) == 1
                            && body.getEntityData().get(HunterEntity.DATA_Eyes) == 1,
                    "The real ordinary Hunter's visible native variants did not synchronize");
        }
        sample.mainHand = BuiltInRegistries.ITEM.getKey(actor.getMainHandItem().getItem()).toString();
        sample.chest = BuiltInRegistries.ITEM.getKey(actor.getItemBySlot(EquipmentSlot.CHEST).getItem()).toString();
        sample.cameraDistance = actor.getBoundingBox().getCenter().distanceTo(event.getCamera().getPosition());
    }

    public static boolean captureReady() {
        if (clientStage == null || sample == null || sample.frames < 8 || sample.lastDrawFrame != frame) return false;
        if (clientStage.moving && (sample.clientDisplacement < .4 || sample.poses.size() < 3)) return false;
        if (clientStage.unmanaged()) return frameOverlayDraws > 0 && sample.overlayDraws >= 8
                && sample.overlayTextures.size() >= 3 && sample.overlayPoses.size() >= 3;
        if (clientStage == Stage.HUNTER_WALK || clientStage == Stage.HUNTER_RUN || clientStage == Stage.HUNTER_STOP)
            return sample.chest.equals("minecraft:iron_chestplate") && armorEvents > 0;
        return true;
    }

    /** Called only after the completed world framebuffer for this exact stage. */
    public static void capture(Path output) {
        require(captureReady() && !stageCaptured, "Capture lacks a current real native draw and movement/pose evidence");
        try {
            Files.createDirectories(output);
            Path file = output.resolve(clientStage.capture + ".png");
            try (NativeImage image = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) { image.writeToFile(file); }
            var record = sample.record();
            record.put("entity_uuid", currentId().toString()); record.put("stage", clientStage.name());
            record.put("expected_animation", clientStage.animation()); record.put("expected_motion", clientStage.motion().name());
            record.put("completed_draw_frame", frame); record.put("animated_armor_events", armorEvents);
            record.put("file", file.getFileName().toString());
            record.put("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
            record.put("width", Minecraft.getInstance().getMainRenderTarget().width);
            record.put("height", Minecraft.getInstance().getMainRenderTarget().height);
            record.put("capture_kind", "actual native framebuffer; no preview renderer or synthetic pose");
            if (clientStage.unmanaged()) record.put("native_variant_indices", Map.of("top_in", 1, "top_out", 1,
                    "bottom", 1, "foot", 1, "hair", 1, "eyes", 1));
            screenshots.put(clientStage.capture, Map.copyOf(record));
            clientEvidence.put("stages", Map.copyOf(screenshots));
            stageCaptured = true;
        } catch (Exception error) { throw new IllegalStateException("Native NPC framebuffer capture failed", error); }
    }

    public static boolean captured(Stage stage) { return screenshots.containsKey(stage.capture); }
    public static void stopClientStage() { clientStage = null; prepared = null; }

    public static void cleanup(ServerPlayer player) {
        requireActors(player);
        require(serverStages.size() == Stage.values().length && nativeGoalsPreserved(), "Incomplete locomotion sequence or changed native AI");
        require(hunter.getMainHandItem().is(Items.IRON_SWORD) && hunter.getItemBySlot(EquipmentSlot.CHEST).is(Items.IRON_CHESTPLATE),
                "Native equipment did not survive the complete movement sequence");
        UUID identity = profile.hunterId;
        profile.status = HunterLifeStatus.RETIRED; profile.presenceAnchored = false; profile.presenceEntityId = null;
        hunter.discard(); unmanaged.discard(); secretary.discard();
        var data = HunterSocietySavedData.get(player.server.overworld()); data.allHunterProfiles().remove(profile); data.setDirty();
        require(player.serverLevel().getEntity(hunterId) == null || hunter.isRemoved(), "Hunter fixture remained active after cleanup");
        require(player.serverLevel().getEntity(secretaryId) == null || secretary.isRemoved(), "Secretary fixture remained active after cleanup");
        require(player.serverLevel().getEntity(unmanagedId) == null || unmanaged.isRemoved(), "Ordinary Hunter fixture remained active after cleanup");
        require(data.getHunterProfile(identity) == null, "Disposable native profile remained after cleanup");
        updateServer(Map.of("cleanup_complete", true, "equipment_preserved", true, "stats_preserved", true));
    }

    public static Map<String, Object> evidence() {
        var result = new LinkedHashMap<String, Object>(); result.put("server", serverEvidence);
        result.put("client", Map.copyOf(clientEvidence)); result.put("screenshots", Map.copyOf(screenshots));
        if (clientStage != null && sample != null) {
            result.put("active_stage", clientStage.name()); result.put("active_observation", sample.record());
            result.put("active_armor_events", armorEvents);
        }
        return result;
    }

    private static void requireActors(ServerPlayer player) {
        require(player.server.isSameThread(), "Native locomotion actor checks require the actual server thread");
        boolean eligible = !player.isSpectator() && profile != null && HunterPresenceManager.canMaterialize(profile);
        boolean attached = hunter != null && unmanaged != null && secretary != null
                && hunter.isAlive() && unmanaged.isAlive() && secretary.isAlive()
                && player.serverLevel().getEntity(hunterId) == hunter
                && player.serverLevel().getEntity(unmanagedId) == unmanaged
                && player.serverLevel().getEntity(secretaryId) == secretary;
        if (!eligible || !attached) throw new IllegalStateException(
                "The original native locomotion actors disappeared, were replaced or lost native presence eligibility"
                        + "; tick=" + player.serverLevel().getGameTime()
                        + "; observerSpectator=" + player.isSpectator()
                        + "; difficulty=" + player.serverLevel().getDifficulty()
                        + "; profile=" + (profile == null ? "absent" : "[id=" + profile.hunterId
                            + ", status=" + profile.status + ", operation=" + profile.operationalState
                            + ", materializable=" + HunterPresenceManager.canMaterialize(profile)
                            + ", anchored=" + profile.presenceAnchored + ", entity=" + profile.presenceEntityId + "]")
                        + "; " + actorState(player, "managed", hunter, hunterId)
                        + "; " + actorState(player, "ordinary", unmanaged, unmanagedId)
                        + "; " + actorState(player, "secretary", secretary, secretaryId));
    }
    private static String actorState(ServerPlayer player, String label, Mob actor, UUID expectedId) {
        Entity resolved = expectedId == null ? null : player.serverLevel().getEntity(expectedId);
        return label + "[expected=" + expectedId + ", sameBody=" + (actor != null && resolved == actor)
                + ", resolved=" + (resolved == null ? "absent" : resolved.getType() + "#" + resolved.getUUID())
                + (actor == null ? ", original=absent" : ", alive=" + actor.isAlive() + ", removed=" + actor.isRemoved()
                    + ", removal=" + actor.getRemovalReason() + ", health=" + actor.getHealth()
                    + ", position=" + actor.position() + ", level=" + actor.level().dimension().location()) + "]";
    }
    private static boolean nativeGoalsPreserved() {
        return hunter.getNavigation() == hunterNavigation && secretary.getNavigation() == secretaryNavigation
                && unmanaged.getNavigation() == unmanagedNavigation
                && hunter.goalSelector.getAvailableGoals().containsAll(hunterGoals)
                && secretary.goalSelector.getAvailableGoals().containsAll(secretaryGoals)
                && unmanaged.goalSelector.getAvailableGoals().containsAll(unmanagedGoals)
                && hunter.goalSelector.getAvailableGoals().stream().allMatch(g -> hunterGoals.contains(g) || g.getGoal() == route)
                && unmanaged.goalSelector.getAvailableGoals().stream().allMatch(g -> unmanagedGoals.contains(g) || g.getGoal() == unmanagedRoute)
                && secretary.goalSelector.getAvailableGoals().size() == secretaryGoals.size();
    }
    private static LivingEntityPatch<?> requirePatch(Mob actor) {
        var patch = EpicFightCapabilities.getEntityPatch(actor, LivingEntityPatch.class);
        require(patch != null && patch.getClass().getName().equals(PATCH), "Missing production native humanoid locomotion patch on " + actor.getType());
        return patch;
    }
    private static Mob clientActor(UUID id) {
        var level = Minecraft.getInstance().level;
        if (level != null && id != null) for (var entity : level.entitiesForRendering())
            if (entity.getUUID().equals(id) && entity instanceof Mob mob) return mob;
        return null;
    }
    private static UUID currentId() { return clientStage.secretary() ? secretaryId : clientStage.unmanaged() ? unmanagedId : hunterId; }
    private static String texture(Mob mob) { return Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob).getTextureLocation(mob).toString(); }
    private static double horizontal(Vec3 first, Vec3 second) { return first.subtract(second).horizontalDistance(); }
    private static List<Double> point(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private static double round(float value) { require(Float.isFinite(value), "Non-finite native joint pose"); return Math.rint(value * 100_000.0) / 100_000.0; }
    private static void updateServer(Map<String, Object> values) { var result = new LinkedHashMap<>(serverEvidence); result.putAll(values); serverEvidence = Map.copyOf(result); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }

    private static final class RouteGoal extends Goal {
        RouteGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return true; }
        @Override public boolean canContinueToUse() { return true; }
        @Override public boolean isInterruptable() { return false; }
    }

    private static final class Sample {
        final Vec3 start;
        final Set<String> poses = new LinkedHashSet<>(), jointNames = new LinkedHashSet<>();
        final Set<String> overlayTextures = new LinkedHashSet<>();
        final Set<Long> overlayPoses = new LinkedHashSet<>();
        int overlayDraws;
        int frames, lastDrawFrame = -1;
        String lastAnimation = "", lastMotion = "", renderer = "", mesh = "", texture = "", mainHand = "", chest = "";
        double clientDisplacement, cameraDistance;
        Sample(Vec3 start) { this.start = start; }
        Map<String, Object> record() {
            var result = new LinkedHashMap<String, Object>();
            result.put("completed_native_draws", frames); result.put("distinct_leg_poses", poses.size());
            result.put("leg_joints", List.copyOf(jointNames)); result.put("client_start", point(start));
            result.put("client_displacement", clientDisplacement); result.put("animation", lastAnimation); result.put("motion", lastMotion);
            result.put("renderer", renderer); result.put("mesh", mesh); result.put("original_renderer_texture", texture);
            result.put("main_hand", mainHand); result.put("chest", chest); result.put("camera_distance", cameraDistance);
            result.put("completed_overlay_draws", overlayDraws);
            result.put("overlay_textures", List.copyOf(overlayTextures));
            result.put("overlay_distinct_pose_matrices", overlayPoses.size());
            return result;
        }
    }
}
