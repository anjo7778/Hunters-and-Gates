package com.huntersandgates.test.client;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.client.PowerConstructRenderer;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.monster.MonsterTerrain;
import com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime;
import com.huntersandgates.monster.intelligence.model.IntelligenceSettings;
import com.huntersandgates.monster.intelligence.model.Observation;
import com.huntersandgates.monster.intelligence.model.TacticalContext.Action;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.CaveSpiderRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.HunterMana;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;

/** One paid native attack against an ordinary, freely moving creature in a disposable test arena. */
public final class NativeIntelligenceClientProbe {
    public static final String SCREENSHOT = "intelligence_combat";
    private static final String ABILITY = "gaster_blaster";
    private static final Vec3 ORIGIN = new Vec3(128.5, 81, 128.5);
    // Preload all seven chunks across the +/-48 survey before transferring
    // the player. The outermost chunks need to be accessible, the arena
    // itself entity-ticking. Aborted probes expire without renewal.
    private static final int ARENA_RADIUS = 5;
    private static volatile boolean clientFloor;
    private static long transferredAt = -1;
    private static final TicketType<UUID> ENCOUNTER = TicketType.create(
            "huntersgates_intelligence_probe", UUID::compareTo, 200);
    private static final ChunkPos CENTER = new ChunkPos(BlockPos.containing(ORIGIN));
    private static long retainedAt;
    private static final int OBSERVATION_TICKS = 45;
    private static final int PRESET_FRAME_SAMPLES = 20;
    private static volatile UUID observerId, constructId;
    // Keep only the original test instance for identity/removal diagnostics.
    // Lookup by UUID alone cannot distinguish removal from a replacement.
    private static CaveSpider originalObserver;
    private static volatile Vec3 start, side;
    private static volatile boolean active, screenshotCaptured;
    private static volatile String failure;
    private static volatile Map<String, Object> serverEvidence = Map.of();
    private static final Map<String, Object> clientEvidence = new LinkedHashMap<>();
    private static final List<Map<String, Object>> decisions = new ArrayList<>();
    private static String previousNativeClass,previousNativeJob;
    private static Vec3 previousPosition;
    private static float previousYaw, previousPitch, previousHealth;
    private static boolean previousNoGravity;
    private static double previousMana, previousMp;
    private static Tag previousManaRefresh;
    private static long preparedAt, spawnedAt, castAt = -1, lastSample = -1, nativeFacingSince = -1;
    private static long pendingAt = -1, dodgeAt = -1, firstObservedAt = -1;
    private static UUID cueOpponentId;
    private static int reactionTicks;
    private static double speedBefore, damageBefore, maxHealthBefore, lateral;
    private static float healthBefore;
    private static volatile boolean outcomeChecked;
    private static String lastDecision = "";
    private static long sampledDecisionTick = -1;
    private static final List<Map<String,Object>> cueDecisionSamples = new ArrayList<>();
    // Client-only state, reset at the real RenderFrameEvent.Pre boundary.
    private static boolean bodyDrawn, currentFrameReady;
    private static String bodyRenderer;
    private static int bodyFrames, firingFrames;
    private static double clientLateral;
    private static Map<String, Object> currentFrame = Map.of();
    private static final List<Long> combatFrameIntervals = new ArrayList<>();
    private static long lastCombatFrame;
    private static IntelligenceSettings originalSettings;
    private static volatile IntelligenceSettings presetSettings;
    private static volatile boolean sweeping;
    private static volatile String presetKey, completedPreset;
    private static long sweepStarted;
    private static String clientPreset;
    private static long lastPresetFrame;
    private static final List<Long> presetFrameIntervals = new ArrayList<>();
    private static final Map<String, Object> presetFrames = new LinkedHashMap<>();
    private static final Map<String, Object> presetChecks = new LinkedHashMap<>();

    private NativeIntelligenceClientProbe() {}

    /** Read-only report scope; all original native deadlines and gates remain owners. */
    static boolean combatObservationActive(){
        return active&&!sweeping&&(!outcomeChecked||!screenshotCaptured);
    }

    public static void installRenderAudit() {
        if (ModList.get().isLoaded("epicfight")) EpicRenderAudit.install();
    }

    public static void prepare(ServerPlayer player) {
        require(player.server.isSameThread() && !active && observerId == null,
                "The intelligence probe requires one fresh server-owned fixture");
        require(!player.isCreative() && !player.isSpectator() && !HunterMana.isFree(player),
                "The intelligence proof requires a real paid survival caster");
        require(MonsterIntelligenceRuntime.data(player.serverLevel()).enabled(),
                "The world's actual intelligence configuration must already be enabled");
        originalSettings = MonsterIntelligenceRuntime.settings(player.serverLevel());
        previousNativeClass=com.huntersandgates.integration.NativeHunterAccess.hunterClass(player).toString();
        previousNativeJob=com.huntersandgates.classes.HunterAdvancements.definition(player).orElseThrow().id();
        require(previousNativeJob.equals("judgment")&&!player.hasData(PowerProfiles.FAMILY),
                "Existing full-client fixture owns the actual native Soul Warden job/claim before this separately paid cognition scene");
        previousPosition = player.position(); previousYaw = player.getYRot(); previousPitch = player.getXRot();
        previousNoGravity = player.isNoGravity(); previousHealth = player.getHealth();
        var vars = variables(player);
        previousMana = vars.Mana; previousMp = vars.MP;
        Tag refresh = player.getPersistentData().get("cd_mana_refresh");
        previousManaRefresh = refresh == null ? null : refresh.copy();
        PowerProfiles.ensureAwakening(player);
        AbilityCooldowns.clear(player, "huntersgates", ABILITY);
        player.setNoGravity(true);
        player.setHealth(player.getMaxHealth());
        clientFloor = false;
        transferredAt = -1;
        player.serverLevel().getChunkSource().addRegionTicket(ENCOUNTER, CENTER, ARENA_RADIUS, player.getUUID());
        retainedAt = now(player);
        vars.Mana = HunterMana.maximum(player); vars.MP = vars.Mana;
        CooldownManager.set(player, "mana_refresh", 12000);
        vars.syncPlayerVariables(player);
        preparedAt = now(player); active = true;
        nativeFacingSince = -1;
        sampledDecisionTick=-1;cueDecisionSamples.clear();
        var record = new LinkedHashMap<String, Object>();
        record.put("ability", ABILITY); record.put("caster_uuid", player.getUUID().toString());
        record.put("observer_type", "minecraft:cave_spider");
        record.put("fixture", "isolated 37 by 37 stone arena; native AI and gravity; test-only 100 HP survival pool; original movement and attack attributes");
        record.put("fixture_max_health", 100); record.put("ordinary_ai", true);
        record.put("fixture_mana_before", previousMp);
        record.put("native_tick_owner", true); record.put("world_settings_unchanged", true);
        record.put("screenshot", SCREENSHOT);
        serverEvidence = Map.copyOf(record);
    }

    /** Build before transfer. Never recover a fallen caster by teleporting a second time. */
    public static boolean awaitSettled(ServerPlayer player) {
        require(active && now(player) - preparedAt <= 180, "The actual loaded intelligence arena did not settle");
        var level = player.serverLevel();
        require(player.isAlive() && failure == null, "The original caster must survive arena setup");
        BlockPos center = BlockPos.containing(ORIGIN);
        if (transferredAt < 0) {
            if (!MonsterTerrain.loadedArea(level, center, 48)) return false;
            var destination = player.getBoundingBox().move(ORIGIN.subtract(player.position()));
            require(level.getEntitiesOfClass(Mob.class, destination.inflate(24)).isEmpty(),
                    "The combat evidence arena must contain no unrelated native mobs");
            for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
                level.setBlockAndUpdate(center.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(center.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            require(level.getBlockState(center.below()).is(Blocks.STONE)
                    && level.noCollision(player, destination), "The arena must support the original caster before transfer");
            player.connection.teleport(ORIGIN.x, ORIGIN.y, ORIGIN.z, 0, 0);
            player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
            transferredAt = now(player);
            var transfer = new LinkedHashMap<>(serverEvidence);
            transfer.put("arena_transfer", Map.of("loaded_after_ticks", transferredAt - preparedAt,
                    "tick", transferredAt, "position", point(player.position())));
            serverEvidence = Map.copyOf(transfer);
            return false;
        }
        if (observerId == null) {
            if (!clientFloor || now(player) - transferredAt < 3) return false;
            require(player.position().distanceToSqr(ORIGIN) < .25 && level.getBlockState(center.below()).is(Blocks.STONE),
                    "The client and server must agree on the supported caster position");
            require(level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24)).isEmpty(),
                    "The transferred arena must still contain no unrelated native mobs");
            CaveSpider observer = EntityType.CAVE_SPIDER.create(level);
            require(observer != null, "The native cave spider is registered");
            observer.setPos(ORIGIN.add(0, 0, 10));
            observer.setYRot(180); observer.setYHeadRot(180); observer.setYBodyRot(180);
            observer.setPersistenceRequired();
            observer.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            observer.setHealth(100);
            speedBefore = observer.getAttributeValue(Attributes.MOVEMENT_SPEED);
            damageBefore = observer.getAttributeValue(Attributes.ATTACK_DAMAGE);
            maxHealthBefore = observer.getMaxHealth(); healthBefore = observer.getHealth();
            require(!observer.isNoAi() && !observer.isNoGravity() && level.addFreshEntity(observer),
                    "The evidence creature must join with its ordinary native movement owner");
            observer.setTarget(player);
            originalObserver = observer;
            observerId = observer.getUUID(); spawnedAt = now(player);
            var record = new LinkedHashMap<>(serverEvidence);
            record.put("observer_uuid", observerId.toString());
            record.put("arena_ticket_chunk", CENTER.toString());
            record.put("client_floor_confirmed", clientFloor);
            record.put("arena_settle_ticks", spawnedAt - transferredAt);
            record.put("movement_speed_before", speedBefore); record.put("attack_damage_before", damageBefore);
            record.put("max_health_before", maxHealthBefore); record.put("health_before", healthBefore);
            serverEvidence = Map.copyOf(record);
            return false;
        }
        return now(player) - spawnedAt >= 5 && observer(player).onGround();
    }

    /** Recheck moving native geometry in the same server turn as the one paid cast. */
    public static boolean castWhenReady(ServerPlayer player) {
        require(active && castAt < 0, "The real intelligence attack may be cast only once");
        require(now(player) - preparedAt <= 180, "The actual loaded intelligence arena did not settle");
        require(player.isAlive() && failure == null, "The original caster must survive until the paid cast");
        var observer = observer(player);
        if (!observer.onGround() || !MonsterIntelligenceRuntime.canSee(observer, player)) {
            var waiting = new LinkedHashMap<>(serverEvidence);
            waiting.put("waiting_for_ground_or_sight", Map.of("tick", now(player),
                    "observer", point(observer.position()), "ground", observer.onGround(),
                    "caster", point(player.position()), "alive", player.isAlive()));
            serverEvidence = Map.copyOf(waiting);
            nativeFacingSince = -1;
            return false;
        }
        var look = observer.getLookControl();
        double facing = Vec3.directionFromRotation(observer.getXRot(), observer.getYHeadRot())
                .dot(player.getEyePosition().subtract(observer.getEyePosition()).normalize());
        boolean tracking = look.isLookingAtTarget()
                && new Vec3(look.getWantedX(), look.getWantedY(), look.getWantedZ())
                        .distanceToSqr(player.getEyePosition()) < .01;
        boolean pursuit = ModList.get().isLoaded("epicfight") ? EpicReadiness.pursuing(observer)
                : observer.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning()
                        && goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal);
        boolean engaged = observer.getTarget() == player && facing > .98 && tracking && pursuit
                && !observer.swinging && observer.hurtTime == 0 && !observer.isUsingItem()
                && (!ModList.get().isLoaded("epicfight") || EpicReadiness.uncommitted(observer));
        long tick = now(player);
        // Record real visual alignment before the separate native chase owner
        // starts, while retaining its current pursuit gate for the actual cast.
        boolean visuallyFacing = observer.getTarget() == player && facing > .98;
        if (!visuallyFacing) nativeFacingSince = -1;
        else if (nativeFacingSince < 0) nativeFacingSince = tick;
        long decisionTick = MonsterIntelligenceRuntime.lastDecisionTick(observer);
        boolean observedWhileFacing = nativeFacingSince >= 0 && tick > nativeFacingSince
                && decisionTick >= nativeFacingSince && MonsterIntelligenceRuntime.lastDecision(observer)
                        .filter(chosen -> chosen.action() == Action.CONTINUE_NATIVE
                                && player.getUUID().equals(chosen.targetId())
                                && chosen.reason().equals("native_attack_opportunity")).isPresent();
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("native_cast_readiness", Map.of("game_tick", tick, "facing_since", nativeFacingSince,
                "decision_tick", decisionTick, "engaged", engaged, "observed_while_facing", observedWhileFacing,
                "tracking", tracking, "pursuit", pursuit, "facing", facing, "distance", observer.distanceTo(player)));
        serverEvidence = Map.copyOf(record);
        // Spawn orientation can briefly see the caster while an ordinary random
        // look or ambient movement goal still owns the body. Admit the one paid
        // warning only after genuine native pursuit and a fresh observation.
        // The original setup/attack deadlines, geometry and AI owners remain.
        if (!engaged || !observedWhileFacing) return false;
        cast(player);
        return true;
    }

    /** Exactly one normal native registry cast, after the screenshot is armed. */
    public static void cast(ServerPlayer player) {
        require(active && castAt < 0, "The real intelligence attack may be cast only once");
        CaveSpider observer = observer(player);
        require(!observer.isNoAi() && observer.onGround() && MonsterIntelligenceRuntime.canSee(observer, player),
                "The native creature must actually see its opponent from physical ground support");
        Vec3 aim = aimFromNativeBeamMuzzle(player, observer.getBoundingBox().getCenter());
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(aim.y, Math.hypot(aim.x, aim.z)));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
        player.setYHeadRot(yaw);
        double manaBefore = HunterMana.current(player);
        int cost = HunterMana.cost(player, PowerAbilities.byId(ABILITY).cost());
        require(!HunterMana.isFree(player) && cost > 0 && !AbilityCooldowns.isOnCooldown(player, "huntersgates", ABILITY),
                "The real cast must be eligible and require native mana");
        HunterAbilityRegistry.cast(player, PowerAbilities.byId(ABILITY).name());
        var beams = player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,
                player.getBoundingBox().inflate(8), beam -> beam.ownedBy(player)
                        && beam.kind() == PowerConstructEntity.BLASTER && beam.sourceAbility().equals(ABILITY));
        double manaAfter = HunterMana.current(player);
        require(beams.size() == 1 && manaAfter < manaBefore
                        && Math.abs(manaBefore - manaAfter - cost) < .0001
                        && AbilityCooldowns.isOnCooldown(player, "huntersgates", ABILITY),
                "The native registry must create exactly one blaster and pay exactly one quoted mana cost and cooldown");
        var beam = beams.getFirst();
        start = observer.position();
        side = new Vec3(-beam.visualDirection().z, 0, beam.visualDirection().x).normalize();
        constructId = beam.getUUID(); castAt = now(player);
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("construct_uuid", constructId.toString()); record.put("cast_game_tick", castAt);
        record.put("mana_before", manaBefore); record.put("mana_after", manaAfter); record.put("mana_cost", cost);
        record.put("native_cooldown", true); record.put("can_see_caster_at_cast", true);
        record.put("start_position", point(start)); record.put("beam_direction", point(beam.visualDirection()));
        record.put("construct_position_at_cast",point(beam.position()));
        record.put("construct_center_at_cast",point(beam.getBoundingBox().getCenter()));
        record.put("can_see_construct_at_cast",MonsterIntelligenceRuntime.canSee(observer,beam));
        record.put("observer_eye_at_cast",point(observer.getEyePosition()));
        record.put("observer_head_yaw_at_cast",observer.getYHeadRot());record.put("observer_pitch_at_cast",observer.getXRot());
        record.put("native_charge_ticks",beam.chargeTicks());
        record.put("native_decision_interval",originalSettings.decisionIntervalTicks());
        record.put("native_decision_tick_at_cast",MonsterIntelligenceRuntime.lastDecisionTick(observer));
        serverEvidence = Map.copyOf(record);
    }

    /** Read-only sampling. No tick, decision, navigation, velocity, damage or gaze is injected. */
    public static void serverTick(ServerPlayer player) {
        if (active && castAt < 0 && failure == null && !player.isAlive()) {
            var lost = new LinkedHashMap<>(serverEvidence);
            lost.put("precast_death", Map.of("tick", now(player), "position", point(player.position()),
                    "last_damage", String.valueOf(player.getLastDamageSource()), "client_floor", clientFloor,
                    "observer_spawned", observerId != null, "transferred_at", transferredAt));
            serverEvidence = Map.copyOf(lost);
            failure = "Original survival caster died before the paid attack";
        }
        if (active && failure == null && originalObserver != null && !originalObserver.isRemoved()
                && originalObserver.level() == player.serverLevel() && now(player) - retainedAt >= 80
                && now(player) - preparedAt <= 1200) {
            player.serverLevel().getChunkSource().addRegionTicket(ENCOUNTER, CENTER, ARENA_RADIUS, player.getUUID());
            retainedAt = now(player);
        }
        if (!active || castAt < 0 || outcomeChecked || failure != null || lastSample == now(player)) return;
        lastSample = now(player);
        try {
            CaveSpider observer = observer(player);
            var decision = MonsterIntelligenceRuntime.lastDecision(observer);
            if (decision.isPresent()) {
                var chosen = decision.orElseThrow();
                long decidedAt = MonsterIntelligenceRuntime.lastDecisionTick(observer);
                require(decidedAt >= 0 && decidedAt <= lastSample, "The observed native decision must have its actual server timestamp");
                if(decidedAt>=castAt&&decidedAt!=sampledDecisionTick&&cueDecisionSamples.size()<8){
                    sampledDecisionTick=decidedAt;
                    var sample=new LinkedHashMap<String,Object>();
                    sample.put("sample_tick",lastSample);sample.put("decision_tick",decidedAt);
                    sample.put("action",chosen.action().name());sample.put("reason",chosen.reason());
                    sample.put("observer_position",point(observer.position()));sample.put("observer_head_yaw",observer.getYHeadRot());
                    sample.put("observer_pitch",observer.getXRot());sample.put("on_ground",observer.onGround());
                    sample.put("can_see_caster",MonsterIntelligenceRuntime.canSee(observer,player));
                    sample.put("native_movement",MonsterIntelligenceRuntime.movementDiagnostics(observer));
                    var visual=player.serverLevel().getEntity(constructId);
                    sample.put("construct_loaded",visual!=null);
                    if(visual!=null){sample.put("construct_position",point(visual.position()));
                        sample.put("can_see_construct",MonsterIntelligenceRuntime.canSee(observer,visual));}
                    var mind=MonsterIntelligenceRuntime.mind(observer);
                    sample.put("observed_original_cue_facts",mind.isEmpty()?0:mind.orElseThrow()
                        .observationsForSharing(lastSample,originalSettings).stream().filter(f->f.cue().equals(ABILITY)&&f.observedTick()>=castAt).count());
                    cueDecisionSamples.add(Map.copyOf(sample));
                }
                String key = chosen.action() + "/" + chosen.reason() + "/" + chosen.targetId();
                if (!key.equals(lastDecision) && decisions.size() < 16) {
                    decisions.add(Map.of("game_tick", decidedAt, "sample_game_tick", lastSample,
                            "action", chosen.action().name(), "reason", chosen.reason(),
                            "target_uuid", chosen.targetId() == null ? "" : chosen.targetId().toString()));
                    lastDecision = key;
                }
                if (chosen.reason().equals("reaction_pending") && pendingAt < 0) pendingAt = decidedAt;
                if (chosen.action() == Action.DODGE && dodgeAt < 0) {
                    var brain = MonsterIntelligenceRuntime.mind(observer).orElseThrow(() ->
                            new IllegalStateException("The native dodge lost its admitted creature mind"));
                    // A visible construct is a legitimate known hazard even when
                    // its caster is not identifiable at the observation tick.
                    // Read the actual recorded fact; never give the creature an
                    // otherwise unseen caster identity just to satisfy the probe.
                    var fact = brain.observationsForSharing(lastSample, MonsterIntelligenceRuntime.settings(player.serverLevel()))
                            .stream().filter(seen -> seen.sourceId().equals(observerId) && seen.cue().equals(ABILITY)
                                    && seen.sense() == Observation.Sense.VISUAL && seen.outcome() == Observation.Outcome.SEEN
                                    && seen.observedTick() >= castAt && seen.observedTick() <= decidedAt
                                    && (player.getUUID().equals(seen.opponentId()) || constructId.equals(seen.opponentId())))
                            .min(Comparator.comparingLong(Observation::observedTick)).orElseThrow(() ->
                                    new IllegalStateException("The native dodge has no actual visual fact for this paid caster or exact blaster"));
                    dodgeAt = decidedAt; firstObservedAt = fact.observedTick(); reactionTicks = chosen.reactionTicks();
                    cueOpponentId = fact.opponentId();
                    require(dodgeAt - firstObservedAt >= reactionTicks,
                            "A native reaction cannot predate its observed cue and finite reaction delay");
                }
            }
            if (dodgeAt >= 0) lateral = Math.max(lateral, Math.abs(observer.position().subtract(start).dot(side)));
            require(!observer.isNoAi() && !observer.isNoGravity() && attributesUnchanged(observer),
                    "The combat proof must retain ordinary AI, gravity and its original native attributes");
        } catch (RuntimeException error) {
            failure = error.getMessage() == null ? error.toString() : error.getMessage();
            var record = new LinkedHashMap<>(serverEvidence);
            Entity body = player.serverLevel().getEntity(observerId);
            record.put("failure_game_tick", lastSample);
            if (body instanceof CaveSpider observer) {
                record.put("failure_position", point(observer.position()));
                record.put("failure_alive", observer.isAlive());
                record.put("failure_can_see_caster", MonsterIntelligenceRuntime.canSee(observer, player));
                record.put("failure_movement", MonsterIntelligenceRuntime.movementDiagnostics(observer));
            }
            serverEvidence = Map.copyOf(record);
        } finally {
            var record = new LinkedHashMap<>(serverEvidence);
            record.put("decision_history", List.copyOf(decisions));
            record.put("native_cue_decision_samples",List.copyOf(cueDecisionSamples));
            serverEvidence = Map.copyOf(record);
        }
    }

    public static boolean awaitOutcome(ServerPlayer player) {
        serverTick(player);
        require(failure == null, "Native intelligence encounter failed: " + failure);
        if (castAt < 0 || now(player) - castAt < OBSERVATION_TICKS) return false;
        CaveSpider observer = observer(player);
        if(!(pendingAt>=0&&dodgeAt>=0&&lateral>.25)){
            var failed=new LinkedHashMap<String,Object>(serverEvidence);
            failed.put("failure_observation_tick",now(player));
            failed.put("failure_latest_native_decision_tick",MonsterIntelligenceRuntime.lastDecisionTick(observer));
            failed.put("failure_native_budget",MonsterIntelligenceRuntime.diagnostics(player.serverLevel()));
            failed.put("failure_native_movement",MonsterIntelligenceRuntime.movementDiagnostics(observer));
            failed.put("failure_observer_position",point(observer.position()));
            failed.put("failure_observer_head_yaw",observer.getYHeadRot());failed.put("failure_observer_pitch",observer.getXRot());
            failed.put("failure_on_ground",observer.onGround());failed.put("failure_swinging",observer.swinging);
            failed.put("failure_native_hurt_ticks",observer.hurtTime);failed.put("failure_using_item",observer.isUsingItem());
            failed.put("failure_can_see_caster",MonsterIntelligenceRuntime.canSee(observer,player));
            var actualMind=MonsterIntelligenceRuntime.mind(observer);
            failed.put("failure_original_cue_facts",actualMind.isEmpty()?List.of():actualMind.orElseThrow()
                .observationsForSharing(now(player),originalSettings).stream()
                .filter(f->f.cue().equals(ABILITY)&&f.observedTick()>=castAt).limit(8)
                .map(f->Map.of("event",f.eventId().toString(),"opponent",String.valueOf(f.opponentId()),
                    "sense",f.sense().name(),"outcome",f.outcome().name(),"tick",f.observedTick())).toList());
            serverEvidence=Map.copyOf(failed);
        }
        require(pendingAt >= 0 && dodgeAt >= 0 && lateral > .25,
                "Ordinary native ticks did not produce delayed dodge intent and physical sideways movement: "
                        + decisions + "; lateral=" + lateral);
        var brain = MonsterIntelligenceRuntime.mind(observer).orElseThrow(() ->
                new IllegalStateException("The fired-beam outcome lost its admitted creature mind"));
        var settings = MonsterIntelligenceRuntime.settings(player.serverLevel());
        // The final impact can identify a caster that was not visible at the
        // warning. These are the only two authentic source identities in this
        // isolated single-cast encounter; never merge unrelated opponents.
        var facts = List.of(player.getUUID(), constructId).stream()
                .flatMap(id -> brain.knowledge(id, ABILITY, now(player), settings).stream()).toList();
        int exposures = facts.stream().mapToInt(fact -> fact.exposures()).sum();
        int dodges = facts.stream().mapToInt(fact -> fact.dodges()).sum();
        int failedCounters = facts.stream().mapToInt(fact -> fact.failedCounters()).sum();
        int hits = facts.stream().mapToInt(fact -> fact.hits()).sum();
        require(dodges + failedCounters == 1 && exposures >= 2
                        && facts.stream().allMatch(fact -> fact.sourceId().equals(observerId)
                                && fact.firstObservedTick() >= castAt && fact.directExposures() == fact.exposures()),
                "Only the actual fired beam may record one directly witnessed successful or failed evasion: " + facts);
        require(attributesUnchanged(observer), "Intelligence changed native combat attributes");
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("reaction_pending", true); record.put("reaction_pending_tick", pendingAt);
        record.put("observed_game_tick", firstObservedAt); record.put("dodge_game_tick", dodgeAt);
        record.put("reaction_ticks", reactionTicks); record.put("measured_reaction_ticks", dodgeAt - firstObservedAt);
        record.put("maximum_lateral_displacement", lateral); record.put("end_position", point(observer.position()));
        record.put("decision_history", List.copyOf(decisions)); record.put("cue_exposures", exposures);
        record.put("cue_opponent_uuid", cueOpponentId.toString());
        record.put("caster_identified_from_cue", cueOpponentId.equals(player.getUUID()));
        record.put("outcome_opponent_uuids", facts.stream().filter(fact -> fact.dodges() + fact.failedCounters() > 0)
                .map(fact -> fact.opponentId().toString()).toList());
        record.put("dodges", dodges); record.put("failed_counters", failedCounters);
        record.put("observed_hits", hits); record.put("outcome", dodges == 1 ? "evaded" : "failed_evasion");
        record.put("health_after", observer.getHealth()); record.put("movement_speed_after", observer.getAttributeValue(Attributes.MOVEMENT_SPEED));
        record.put("attack_damage_after", observer.getAttributeValue(Attributes.ATTACK_DAMAGE));
        record.put("max_health_after", observer.getMaxHealth()); record.put("native_attributes_unchanged", true);
        record.put("observation_ticks", now(player) - castAt); record.put("outcome_verified", true);
        serverEvidence = Map.copyOf(record); outcomeChecked = true;
        return true;
    }

    public static boolean clientReady() {
        var mc = Minecraft.getInstance();
        Entity entity = clientEntity(observerId);
        return entity instanceof CaveSpider spider && spider.isAlive() && !spider.isNoAi()
                && mc.getEntityRenderDispatcher().getRenderer(spider) instanceof CaveSpiderRenderer;
    }

    public static void beginFrame() {
        if (active && !clientFloor && observerId == null) {
            var mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && mc.player.isAlive()
                    && mc.player.position().distanceToSqr(ORIGIN) < .25
                    && mc.level.getBlockState(BlockPos.containing(ORIGIN).below()).is(Blocks.STONE))
                clientFloor = true;
        }
        bodyDrawn = false; currentFrameReady = false; bodyRenderer = null;
        if (ModList.get().isLoaded("epicfight")) EpicRenderAudit.beginFrame();
    }

    /** NeoForge posts this only after the native living renderer actually ran. */
    public static void rendered(RenderLivingEvent.Post<?, ?> event) {
        if (active && event.getEntity().getUUID().equals(observerId)
                && event.getRenderer() instanceof CaveSpiderRenderer) {
            bodyDrawn = true; bodyRenderer = "CaveSpiderRenderer";
        }
    }

    public static void frame(Frustum frustum) {
        if (!active || start == null || side == null) return;
        if (ModList.get().isLoaded("epicfight") && EpicRenderAudit.completedDraw()) {
            bodyDrawn = true; bodyRenderer = "PSpiderRenderer";
        }
        long timestamp = System.nanoTime();
        if (!sweeping && !outcomeChecked) {
            if (lastCombatFrame != 0 && combatFrameIntervals.size() < 256)
                combatFrameIntervals.add(timestamp - lastCombatFrame);
            lastCombatFrame = timestamp;
        }
        if (!bodyDrawn) { lastPresetFrame = 0; return; }
        Entity entity = clientEntity(observerId);
        if (!(entity instanceof CaveSpider observer) || !frustum.isVisible(observer.getBoundingBoxForCulling())) return;
        if (sweeping) samplePresetFrame(observer, timestamp);
        bodyFrames++;
        double moved = Math.abs(observer.position().subtract(start).dot(side));
        clientLateral = Math.max(clientLateral, moved);
        Entity attack = clientEntity(constructId);
        if (!(attack instanceof PowerConstructEntity beam) || beam.kind() != PowerConstructEntity.BLASTER
                || !beam.sourceAbility().equals(ABILITY) || beam.beamLength() <= 0
                || !frustum.isVisible(beam.getBoundingBoxForCulling())
                || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(beam) instanceof PowerConstructRenderer)
                || !FamilyRenderAudit.inFrame(ABILITY, "sans", "legacy_construct_2") || moved <= .25) return;
        firingFrames++;
        currentFrame = Map.of("observer_uuid", observerId.toString(), "construct_uuid", constructId.toString(),
                "observer_renderer", bodyRenderer, "construct_renderer", "PowerConstructRenderer",
                "observer_position", point(observer.position()), "lateral_displacement", moved,
                "beam_length", beam.beamLength(), "construct_visual_age", beam.visualAge(),
                "native_body_drawn", true, "firing_construct_drawn", true);
        currentFrameReady = true;
    }

    public static boolean frameReady() { return currentFrameReady; }

    /** Called only after the real framebuffer has passed the capture checks. */
    public static Map<String, Object> captureEvidence() {
        require(currentFrameReady && !currentFrame.isEmpty(), "The intelligence screenshot lacks its exact rendered combat frame");
        clientEvidence.put("captured_frame", currentFrame);
        clientEvidence.put("body_render_frames", bodyFrames); clientEvidence.put("firing_render_frames", firingFrames);
        clientEvidence.put("maximum_client_lateral_displacement", clientLateral);
        clientEvidence.put("screenshot_captured", true); screenshotCaptured = true;
        return currentFrame;
    }

    /** The performance phase starts only after the finite real combat and its firing capture. */
    public static void beginSweep(ServerPlayer player) {
        require(outcomeChecked && screenshotCaptured && !sweeping
                        && MonsterIntelligenceRuntime.settings(player.serverLevel()).equals(originalSettings),
                "Paid combat must finish under the original settings before the separate preset frame sweep");
        require(attributesUnchanged(observer(player)), "The frame sweep must retain the surviving native creature");
        sweepStarted = now(player); sweeping = true;
        // This moves only the camera's player after combat. The native cave
        // spider keeps its AI, ground, speed, health, target and movement owner.
        player.connection.teleport(ORIGIN.x, ORIGIN.y + 5, ORIGIN.z, 0, 40);
        player.setDeltaMovement(Vec3.ZERO);
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("world_settings_unchanged", false);
        record.put("frame_timing_scope", "Total rendered frame interval, 30 FPS capped integrated smoke hardware; one live ordinary-AI cave spider; not isolated intelligence CPU time or a many-mob client benchmark");
        serverEvidence = Map.copyOf(record);
    }

    public static void beginPreset(ServerPlayer player, IntelligenceSettings.Sophistication sophistication,
            IntelligenceSettings.Retention retention) {
        require(sweeping && now(player) - sweepStarted < 1600, "The bounded native frame sweep expired");
        require(presetKey == null || presetChecks.containsKey(presetKey), "The previous native frame preset was not verified");
        var next = originalSettings.withSophistication(sophistication).withRetention(retention);
        MonsterIntelligenceRuntime.data(player.serverLevel()).settings(next);
        require(!observer(player).isNoAi() && attributesUnchanged(observer(player)),
                "A frame preset cannot disable or strengthen the actual creature");
        presetSettings = next; completedPreset = null;
        presetKey = sophistication.name() + "/" + retention.name();
    }

    private static void samplePresetFrame(CaveSpider observer, long timestamp) {
        String key = presetKey;
        if (key == null || key.equals(completedPreset)) return;
        if (!key.equals(clientPreset)) {
            clientPreset = key; presetFrameIntervals.clear(); lastPresetFrame = timestamp;
            return;
        }
        require(observer.isAlive() && !observer.isNoAi(), "Each timed native frame must render a living ordinary-AI creature");
        if (lastPresetFrame != 0 && presetFrameIntervals.size() < PRESET_FRAME_SAMPLES)
            presetFrameIntervals.add(timestamp - lastPresetFrame);
        lastPresetFrame = timestamp;
        if (presetFrameIntervals.size() == PRESET_FRAME_SAMPLES) {
            require(presetFrames.size() < 16 && !presetFrames.containsKey(key), "The client frame sweep exceeded its sixteen bounded presets");
            var row = new LinkedHashMap<>(intervals(presetFrameIntervals));
            row.put("sophistication", presetSettings.sophistication().name());
            row.put("retention", presetSettings.retention().name());
            row.put("observer_uuid", observerId.toString()); row.put("native_body_drawn", true);
            row.put("observer_renderer", bodyRenderer);
            presetFrames.put(key, Map.copyOf(row));
            completedPreset = key;
        }
    }

    public static boolean presetFrameReady() { return presetKey != null && presetKey.equals(completedPreset); }

    public static void completePreset(ServerPlayer player) {
        require(presetFrameReady() && MonsterIntelligenceRuntime.settings(player.serverLevel()).equals(presetSettings),
                "The rendered timing samples must correspond to the actually applied native preset");
        CaveSpider observer = observer(player);
        require(!observer.isNoAi() && !observer.isNoGravity() && attributesUnchanged(observer),
                "Each timed native preset must preserve the same ordinary creature and its attributes");
        var diagnostics = MonsterIntelligenceRuntime.diagnostics(player.serverLevel());
        presetChecks.put(presetKey, Map.of("ordinary_ai", true, "native_attributes_unchanged", true,
                "observer_alive", true, "observer_uuid", observerId.toString(), "game_tick", now(player),
                "active_minds", diagnostics.active(), "stored_minds", diagnostics.stored(),
                "last_decisions", diagnostics.lastDecisions(), "decision_budget", presetSettings.decisionsPerTick()));
        require(diagnostics.lastDecisions() <= presetSettings.decisionsPerTick(), "The timed native preset exceeded its configured decision budget");
    }

    public static void endSweep(ServerPlayer player) {
        require(sweeping && presetChecks.size() == 16 && presetFrameReady(), "All sixteen actual native frame presets must finish");
        MonsterIntelligenceRuntime.data(player.serverLevel()).settings(originalSettings);
        require(MonsterIntelligenceRuntime.settings(player.serverLevel()).equals(originalSettings),
                "The client frame sweep must restore the complete original world intelligence settings");
        presetKey = null; sweeping = false;
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("preset_native_checks", Map.copyOf(presetChecks));
        record.put("frame_sweep_game_ticks", now(player) - sweepStarted);
        record.put("frame_sweep_settings_restored", true); record.put("world_settings_unchanged", true);
        serverEvidence = Map.copyOf(record);
    }

    /** Camera angles alone follow the already rendered body during the separate frame sweep. */
    public static void performanceView(ViewportEvent.ComputeCameraAngles event) {
        if (!sweeping) return;
        var mc = Minecraft.getInstance();
        Entity observer = clientEntity(observerId);
        if (mc.player == null || observer == null) return;
        Vec3 direction = observer.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
        event.setYaw((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(direction.y, Math.hypot(direction.x, direction.z))));
        event.setRoll(0);
    }

    public static void cleanup(ServerPlayer player) {
        require(outcomeChecked && screenshotCaptured && !sweeping
                        && Boolean.TRUE.equals(serverEvidence.get("frame_sweep_settings_restored")),
                "Actual native combat, its rendered frame and the restored preset sweep must finish before cleanup");
        CaveSpider observer = observer(player);
        player.serverLevel().getChunkSource().removeRegionTicket(ENCOUNTER, CENTER, ARENA_RADIUS, player.getUUID());
        observer.discard(); originalObserver = null; PowerCombat.clear(player);
        require(com.huntersandgates.integration.NativeHunterAccess.hunterClass(player).toString().equals(previousNativeClass)
                &&com.huntersandgates.classes.HunterAdvancements.definition(player).filter(job->job.id().equals(previousNativeJob)).isPresent()
                &&!player.hasData(PowerProfiles.FAMILY),"Cognition scene preserves its exact pre-existing native class, job and claim without family reassignment");
        player.setNoGravity(previousNoGravity);
        player.setHealth(Math.min(previousHealth, player.getMaxHealth()));
        player.connection.teleport(previousPosition.x, previousPosition.y, previousPosition.z, previousYaw, previousPitch);
        player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        // This disposable encounter supplied its own test funding. Its paid
        // cast is already verified; restore the previous fixture's resource
        // state so later no-refill and reconnect proofs retain their meaning.
        var vars = variables(player);
        vars.Mana = previousMana; vars.MP = previousMp;
        if (previousManaRefresh == null) player.getPersistentData().remove("cd_mana_refresh");
        else player.getPersistentData().put("cd_mana_refresh", previousManaRefresh.copy());
        vars.syncPlayerVariables(player);
        active = false;
        var record = new LinkedHashMap<>(serverEvidence);
        record.put("fixture_mana_after", HunterMana.current(player));
        record.put("fixture_mana_restored", vars.Mana == previousMana && vars.MP == previousMp
                && HunterMana.current(player) == previousMp);
        record.put("fixture_regeneration_restored", java.util.Objects.equals(previousManaRefresh,
                player.getPersistentData().get("cd_mana_refresh")));
        require(Boolean.TRUE.equals(record.get("fixture_mana_restored"))
                        && Boolean.TRUE.equals(record.get("fixture_regeneration_restored")),
                "The intelligence encounter must restore its prior native mana and regeneration fixture");
        record.put("cleanup_complete", observer.isRemoved()
                && player.serverLevel().getEntity(constructId) == null);
        require(Boolean.TRUE.equals(record.get("cleanup_complete")), "The temporary encounter retained its native body or attack");
        serverEvidence = Map.copyOf(record);
    }

    public static Map<String, Object> evidence() {
        var record = new LinkedHashMap<>(serverEvidence);
        record.putAll(clientEvidence);
        if (!combatFrameIntervals.isEmpty()) record.put("combat_frame_intervals_ns", intervals(combatFrameIntervals));
        if (!presetFrames.isEmpty()) record.put("preset_frame_intervals_ns", Map.copyOf(presetFrames));
        if (failure != null) record.put("failure", failure);
        return Map.copyOf(record);
    }

    private static Map<String, Object> intervals(List<Long> samples) {
        var ordered = samples.stream().sorted().toList();
        require(!ordered.isEmpty() && ordered.getFirst() > 0, "Rendered frame intervals must be actual positive clock measurements");
        return Map.of("samples", ordered.size(), "mean_ns", ordered.stream().mapToLong(Long::longValue).average().orElseThrow(),
                "p95_ns", ordered.get(Math.min(ordered.size() - 1, (int) Math.ceil(ordered.size() * .95) - 1)),
                "max_ns", ordered.getLast());
    }

    /** Test input only: aim the existing native offset muzzle at the real body. */
    private static Vec3 aimFromNativeBeamMuzzle(ServerPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition(), aim = target.subtract(eye).normalize();
        for (int iteration = 0; iteration < 6; iteration++) {
            Vec3 side = new Vec3(-aim.z, 0, aim.x).normalize().scale(.7);
            Vec3 muzzle = eye.add(side).add(0, .35, 0);
            if (PowerCombat.blockedEnd(player.serverLevel(), player, eye, muzzle).distanceToSqr(muzzle) > .001)
                muzzle = eye;
            aim = target.subtract(muzzle).normalize();
        }
        return aim;
    }

    private static final class EpicReadiness {
        private static boolean pursuing(CaveSpider observer) {
            return observer.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.isRunning()
                    && goal.getGoal() instanceof yesman.epicfight.world.entity.ai.goal.TargetChasingGoal);
        }
        private static boolean uncommitted(CaveSpider observer) {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(observer,
                    yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch.class);
            if (patch == null || patch.isStunned()) return false;
            var state = patch.getEntityState();
            return !state.attacking() && !state.inaction() && !state.hurt() && !state.knockDown();
        }
    }

    /** Optional pinned public hook; no renderer is replaced or manually invoked. */
    private static final class EpicRenderAudit {
        private static yesman.epicfight.api.client.event.types.render.PrepareModelEvent prepared;
        private static void install() {
            yesman.epicfight.api.client.event.EpicFightClientEventHooks.Render.PREPARE_MODEL_TO_RENDER.registerEvent(
                    event -> {
                        if (active && event.getEntityPatch().getOriginal().getUUID().equals(observerId)
                                && event.getRenderer() instanceof yesman.epicfight.client.renderer.patched.entity.PSpiderRenderer)
                            prepared = event;
                    }, "huntersgates:intelligence_client_probe");
        }
        private static void beginFrame() { prepared = null; }
        private static boolean completedDraw() {
            // The pinned renderer posts only after selecting a non-null body
            // RenderType, then calls SkinnedMesh.draw unless the final event is
            // canceled. AFTER_ENTITIES reads that settled result after rendering.
            return prepared != null && !prepared.isCanceled();
        }
    }

    private static boolean attributesUnchanged(CaveSpider observer) {
        return observer.getAttributeValue(Attributes.MOVEMENT_SPEED) == speedBefore
                && observer.getAttributeValue(Attributes.ATTACK_DAMAGE) == damageBefore
                && observer.getMaxHealth() == maxHealthBefore;
    }
    private static CaveSpider observer(ServerPlayer player) {
        Entity entity = observerId == null ? null : player.serverLevel().getEntity(observerId);
        if (!(entity instanceof CaveSpider) || entity != originalObserver || !entity.isAlive() || entity.isRemoved()) {
            var original = originalObserver;
            var record = new LinkedHashMap<>(serverEvidence);
            var lost = new LinkedHashMap<String,Object>();
            lost.put("tick", now(player)); lost.put("spawned_at", spawnedAt);
            lost.put("cast_at", castAt); lost.put("lookup_present", entity != null);
            lost.put("same_instance", entity != null && entity == original);
            lost.put("caster_position", point(player.position()));
            lost.put("caster_alive", player.isAlive());
            lost.put("arena_retained_at", retainedAt);
            lost.put("caster_world", player.level().dimension().location().toString());
            if (original != null) {
                lost.put("observer_world", original.level().dimension().location().toString());
                lost.put("body_ticks", original.tickCount);
                lost.put("last_position", point(original.position()));
                lost.put("alive", original.isAlive()); lost.put("health", original.getHealth());
                lost.put("removed", original.isRemoved());
                lost.put("removal_reason", String.valueOf(original.getRemovalReason()));
                var damage = original.getLastDamageSource();
                if (damage != null) lost.put("last_damage", damage.getMsgId());
            }
            record.put("original_body_loss", Map.copyOf(lost));
            serverEvidence = Map.copyOf(record);
            throw new IllegalStateException("The actual native intelligence observer disappeared or died: " + lost);
        }
        return (CaveSpider) entity;
    }
    private static Entity clientEntity(UUID id) {
        var level = Minecraft.getInstance().level;
        if (id != null && level != null) for (Entity entity : level.entitiesForRendering())
            if (entity.getUUID().equals(id)) return entity;
        return null;
    }
    private static SololevelingModVariables.PlayerVariables variables(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }
    private static long now(ServerPlayer player) { return player.server.overworld().getGameTime(); }
    private static List<Double> point(Vec3 point) { return List.of(point.x, point.y, point.z); }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
