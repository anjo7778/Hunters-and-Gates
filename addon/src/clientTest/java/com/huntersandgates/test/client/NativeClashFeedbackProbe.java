package com.huntersandgates.test.client;

import com.huntersandgates.appearance.CombatFeedbackNetwork;
import com.huntersandgates.appearance.CombatFeedbackSettings;
import com.huntersandgates.client.appearance.ClientCombatFeedback;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CooldownManager;

/** Disposable controlled actors; every clash and presentation comes from its actual production owner. */
public final class NativeClashFeedbackProbe implements AutoCloseable {
    private static volatile NativeClashFeedbackProbe active;
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private final Map<String, Object> completed = new LinkedHashMap<>();
    private volatile ServerRound serverRound;
    private ClientRound clientRound;
    private long frame;
    private ViewportEvent.ComputeCameraAngles nativeCameraEvent, beforeCameraEvent;
    private RenderGuiEvent.Post nativeGuiEvent;
    private CameraBefore cameraBefore;
    private NativeImage frameBefore;
    private int beforeGuiBorder;
    private long beforeFrame;
    private PowerConstructEntity observedProjectile;
    private volatile boolean closed;

    private record CameraBefore(float yaw, float pitch, float roll, float playerYaw, float playerPitch,
                                Vec3 playerPosition, long frame) {}
    private record Pixels(long frame, long elapsed, int border, NativeImage before, NativeImage after,
                          String screen, boolean paused, boolean alive) {}
    private record Source(UUID event, UUID first, UUID second, Map<String, Object> payment) {}
    private static final class ServerRound {
        final String name;
        final ServerPlayer player;
        final HunterEntity hunter;
        final SocietyHunterProfile profile;
        final boolean lethal;
        volatile Source source;
        volatile Map<String, Object> result;
        volatile boolean aggression, playerDamaged, playerDied;
        volatile Map<String, Object> aggressionObservation = Map.of();
        volatile Map<String, Object> castObservation = Map.of();
        volatile Map<String, Object> retreatObservation = Map.of(), lifecycleObservation = Map.of();
        volatile List<Map<String, Object>> playerDamage = List.of();
        long retreatEnabledTick = -1;
        int retreatEnabledBodyTick = -1;
        int attackEvents, canceledAttackEvents, incomingEvents, canceledIncomingEvents, damageEvents;
        long lastNativeAttackTick = -1;
        float lastIncomingDamage, lastAppliedDamage;
        volatile long residualDamageTick = -1;
        PowerConstructEntity first, second;
        float firstImpact, secondImpact;
        long castTick;
        ServerRound(String name, ServerPlayer player, HunterEntity hunter, SocietyHunterProfile profile, boolean lethal) {
            this.name = name; this.player = player; this.hunter = hunter; this.profile = profile; this.lethal = lethal;
        }
    }
    private static final class ClientRound {
        final String name;
        final CombatFeedbackSettings settings;
        final String interruption;
        final List<Map<String, Object>> cameras = new ArrayList<>();
        final List<Pixels> pixels = new ArrayList<>();
        CombatFeedbackNetwork.Impact packet;
        Vec3 eye;
        long receivedAt, cancelledAt;
        int packets, frames;
        boolean visibleCamera, settledCamera, cancelledCamera;
        ClientRound(String name, CombatFeedbackSettings settings, String interruption) {
            this.name = name; this.settings = settings; this.interruption = interruption;
        }
    }

    NativeClashFeedbackProbe() {
        check(Boolean.getBoolean("huntersgates.clashFeedbackClient") && active == null, "Explicit isolated clash fixture required");
        active = this; NeoForge.EVENT_BUS.register(this);
    }
    public static Path preferenceFile() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/huntersgates-combat-feedback.txt");
    }
    void rethrow() {
        Throwable error = failure.get();
        if (error != null) throw new IllegalStateException("Actual clash/render observation failed", error);
    }
    Map<String, Object> evidence() { return Map.copyOf(completed); }
    Map<String, Object> observation() {
        var r = clientRound; var s = serverRound;
        var facts = new LinkedHashMap<String, Object>();
        facts.put("round", r == null ? "none" : r.name); facts.put("packets", r == null ? 0 : r.packets);
        facts.put("camera_samples", r == null ? 0 : r.cameras.size()); facts.put("captured_frame_pairs", r == null ? 0 : r.pixels.size());
        facts.put("source_committed", s != null && s.source != null); facts.put("native_clash_observed", s != null && s.result != null);
        facts.put("native_aggression", s == null ? Map.of() : s.aggressionObservation);
        facts.put("native_cast", s == null ? Map.of() : s.castObservation);
        if (s != null && s.lethal) {
            facts.put("native_retreat_prerequisite", s.retreatObservation);
            facts.put("native_player_damage", s.playerDamage); facts.put("native_death_observation", s.lifecycleObservation);
        }
        return Map.copyOf(facts);
    }

    void prepareWorld(ServerPlayer player) {
        check(player.server.isSameThread() && NativeSocietyClientProbe.ready(player), "Original native Society bootstrap must finish");
        check(HunterClassRegistry.assign(player, HunterClassRegistry.FIGHTER), "Native fixture awakening failed");
        var vars = vars(player);
        vars.HunterRank = 1; vars.prevRank = 1; vars.rankingnum = 1;
        vars.ranking = net.solocraft.util.HunterEvaluationRules.rankName(1);
        vars.Player = false; vars.PskillPage = 1; vars.combatmode = false; vars.Intelligence = 100;
        PowerProfiles.assignForTest(player, PowerFamily.fromId("fire").orElseThrow());
        PowerProfiles.ensureAwakening(player);
        player.setGameMode(GameType.SURVIVAL); player.getAbilities().instabuild = false; player.getAbilities().invulnerable = false;
        player.onUpdateAbilities();
        for (int x = -5; x <= 5; x++) for (int z = -4; z <= 14; z++) {
            player.serverLevel().setBlockAndUpdate(new BlockPos(x, 80, z), ((x + z) % 3 == 0 ? Blocks.SMOOTH_STONE : Blocks.STONE_BRICKS).defaultBlockState());
            for (int y = 81; y <= 85; y++) player.serverLevel().setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        var policy = EvolutionPolicyServer.snapshot(player.server).policy();
        EvolutionPolicyServer.edit(player.server.createCommandSourceStack(), policy.revision(), EvolutionPolicy.Feature.SUPERNATURAL_COMBAT, true);
        check(EvolutionPolicyServer.supernaturalEnabled(player.server), "Original paid-clash option did not enable");
        player.connection.teleport(.5, 81, .5, 0, 0); refill(player, false);
        check(player.connection.hasChannel(CombatFeedbackNetwork.Impact.TYPE.id()), "Actual connection did not negotiate the optional impact channel");
    }

    void prepareRound(ServerPlayer player, String name, boolean lethal) {
        check(player.server.isSameThread() && serverRound == null, "Only one actual native encounter may run");
        PowerCombat.clear(player); AbilityCooldowns.clear(player, "huntersgates", "fire_1");
        player.removeAllEffects(); player.clearFire(); player.setHealth(player.getMaxHealth()); refill(player, lethal);
        var data = HunterSocietySavedData.get(player.server.overworld());
        var profile = new SocietyHunterProfile(UUID.randomUUID(), null, "HG CLASH CLIENT TEST - " + name, "E", "Mage");
        profile.createdCycle = data.getSimulationCycle(); profile.level = 1; profile.potential = 50;
        profile.awakeningPower = lethal ? 10_000 : 100; profile.powerCeiling = lethal ? 20_000 : 200;
        profile.bravery = 65; profile.discipline = 50; profile.markIndependent();
        HunterProgressionRules.recalculatePower(profile); data.putHunterProfile(profile); NativeSocietyGrowthBridge.enroll(profile);
        var hunter = (HunterEntity) SololevelingModEntities.HUNTER.get().create(player.serverLevel());
        check(hunter != null, "Actual native Hunter factory missing");
        hunter.setPos(.5, 81, 8.5); hunter.setNoAi(true); hunter.setNoGravity(false); hunter.setPersistenceRequired();
        profile.presenceAnchored = true; profile.presenceAmbient = false; profile.presenceEntityId = hunter.getUUID();
        profile.presenceX = hunter.getX(); profile.presenceY = hunter.getY(); profile.presenceZ = hunter.getZ();
        profile.presenceLastSeenTick = player.serverLevel().getGameTime(); profile.presenceExpiresTick = 0;
        HunterPresenceManager.syncIdentity(profile, hunter, player.serverLevel().getGameTime());
        hunter.getPersistentData().putString("huntersgates_family_v1", "ice");
        // Disclosed fixture endowment before entry and either paid cast. The native
        // spell consumer reads this original stat, not the Society awakening power.
        if (lethal) hunter.getPersistentData().putDouble("int", 24);
        hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, Long.MAX_VALUE);
        check(player.serverLevel().addFreshEntity(hunter), "Original managed body could not join"); NativePowerStorage.ensure(hunter);
        check(NativePowerStorage.state(hunter).orElseThrow().familyId().equals("ice"), "Controlled native actor lacks its original Ice owner");
        data.setDirty(); serverRound = new ServerRound(name, player, hunter, profile, lethal);
        player.connection.teleport(.5, 81, 6.5, 0, 0); player.setDeltaMovement(Vec3.ZERO);
    }
    UUID hunterId() { var r = serverRound; return r == null ? null : r.hunter.getUUID(); }
    boolean aggression(ServerPlayer player) {
        var r = round(player);
        boolean hostile = HunterThreatRules.isHostile(r.hunter, player);
        var facts = new LinkedHashMap<String, Object>();
        facts.put("round", r.name); facts.put("game_time", player.serverLevel().getGameTime());
        facts.put("attack_events", r.attackEvents); facts.put("canceled_attack_events", r.canceledAttackEvents);
        facts.put("last_native_attack_tick", r.lastNativeAttackTick);
        facts.put("incoming_events", r.incomingEvents); facts.put("canceled_incoming_events", r.canceledIncomingEvents);
        facts.put("damage_events", r.damageEvents); facts.put("last_incoming_damage", r.lastIncomingDamage);
        facts.put("last_applied_damage", r.lastAppliedDamage); facts.put("positive_damage_observed", r.aggression);
        facts.put("native_hostility", hostile); facts.put("hunter_health", r.hunter.getHealth());
        facts.put("hunter_max_health", r.hunter.getMaxHealth()); facts.put("hunter_absorption", r.hunter.getAbsorptionAmount());
        facts.put("hunter_alive", r.hunter.isAlive()); facts.put("hunter_removed", r.hunter.isRemoved());
        facts.put("hunter_no_ai", r.hunter.isNoAi()); facts.put("hunter_invulnerable", r.hunter.isInvulnerable());
        facts.put("native_managed_presence", HunterPresenceManager.isManagedPresence(r.hunter));
        facts.put("native_current_profile", HunterPresenceManager.profileFor(HunterSocietySavedData.get(player.server.overworld()), r.hunter) == r.profile);
        facts.put("player_position", List.of(player.getX(), player.getY(), player.getZ()));
        facts.put("hunter_position", List.of(r.hunter.getX(), r.hunter.getY(), r.hunter.getZ()));
        facts.put("native_interaction_range", player.entityInteractionRange());
        facts.put("awaiting_native_teleport_ack", awaitingTeleport(player));
        facts.put("native_can_interact", player.canInteractWithEntity(r.hunter, 0));
        facts.put("native_line_of_sight", player.hasLineOfSight(r.hunter));
        facts.put("player_attack_strength", player.getAttackStrengthScale(0));
        facts.put("player_attack_attribute", player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
        facts.put("native_aggressor", r.hunter.getPersistentData().getString("hs_last_aggressor"));
        r.aggressionObservation = Map.copyOf(facts);
        return r.aggression && r.hunter.isAlive() && !r.hunter.isRemoved()
                && r.hunter.getHealth() < r.hunter.getMaxHealth() && hostile
                && player.serverLevel().getEntity(r.hunter.getUUID()) == r.hunter
                && HunterPresenceManager.profileFor(HunterSocietySavedData.get(player.server.overworld()), r.hunter) == r.profile;
    }
    long lastNativeAttackTick(ServerPlayer player) { return round(player).lastNativeAttackTick; }
    boolean readyForAggression(ServerPlayer player) {
        var r = round(player); aggression(player); // Retain the actual native readiness inputs, including on failure.
        return !awaitingTeleport(player) && player.onGround() && r.hunter.isAlive() && !r.hunter.isRemoved()
                && player.position().distanceToSqr(new Vec3(.5, 81, 6.5)) < .04
                && player.canInteractWithEntity(r.hunter, 0) && player.hasLineOfSight(r.hunter)
                && player.getAttackStrengthScale(0) >= .99F
                && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > 0;
    }
    private static boolean awaitingTeleport(ServerPlayer player) {
        try {
            var field = net.minecraft.server.network.ServerGamePacketListenerImpl.class.getDeclaredField("awaitingPositionFromClient");
            field.setAccessible(true); return field.get(player.connection) != null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot inspect the pinned native teleport acknowledgement", error);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void nativeAttackAttempt(AttackEntityEvent event) {
        var r = serverRound;
        if (r == null || event.getEntity() != r.player || event.getTarget() != r.hunter || r.source != null) return;
        r.attackEvents++; if (event.isCanceled()) r.canceledAttackEvents++;
        r.lastNativeAttackTick = r.player.serverLevel().getGameTime();
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void nativeIncomingAttempt(LivingIncomingDamageEvent event) {
        var r = serverRound;
        if (r != null && r.lethal && event.getEntity() == r.player)
            observePlayerDamage(r, "incoming", event.getSource(), event.getAmount(), event.isCanceled());
        if (r == null || event.getEntity() != r.hunter || event.getSource().getEntity() != r.player || r.source != null) return;
        r.incomingEvents++; r.lastIncomingDamage = event.getAmount();
        if (event.isCanceled()) r.canceledIncomingEvents++;
    }
    void lineup(ServerPlayer player) {
        var r = round(player); check(aggression(player), "Original uncancelled native player attack must establish actual hostility");
        player.connection.teleport(.5, 81, r.lethal ? 3.5 : .5, 0, 0); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
        if (r.lethal) player.setHealth(1); // Disclosed vulnerable-health prerequisite, before either paid cast.
        r.hunter.setYRot(180); r.hunter.setYHeadRot(180); r.hunter.setXRot(0); r.hunter.setTarget(player);
    }
    boolean castDuringNativeRetreat(ServerPlayer player) {
        var r = round(player);
        check(r.lethal && r.source == null && clientRound != null, "Only the armed final source pair uses the native retreat prerequisite");
        long now = player.serverLevel().getGameTime();
        r.retreatObservation = nativePosture(r);
        check(player.isAlive() && player.getHealth() == 1 && r.hunter.isAlive(), "The disclosed living actors and HP1 must survive preparation");
        if (r.retreatEnabledTick < 0) {
            check(r.hunter.isNoAi() && !awaitingTeleport(player), "Original launch acknowledgement must precede native AI preparation");
            r.retreatEnabledTick = now; r.retreatEnabledBodyTick = r.hunter.tickCount;
            r.hunter.setNoAi(false); // Normal native AI must itself select the observed intent.
            return false;
        }
        check(now - r.retreatEnabledTick <= 12, "Actual native movement did not establish the bounded retreat prerequisite");
        if (!nativeRetreatReady(r)) return false;
        r.retreatObservation = nativePosture(r);
        // The observation and the single paid pair share this server invocation; no
        // client scheduling gap can turn a stale retreat observation into admission.
        cast(player);
        return true;
    }
    private static boolean nativeRetreatReady(ServerRound r) {
        long now = r.player.serverLevel().getGameTime(); var tag = r.hunter.getPersistentData();
        return r.retreatEnabledTick >= 0 && r.retreatEnabledBodyTick >= 0
                && now > r.retreatEnabledTick && r.hunter.tickCount > r.retreatEnabledBodyTick && !r.hunter.isNoAi()
                && r.hunter.getTarget() == r.player && tag.getString("hs_move_target").equals(r.player.getUUID().toString())
                && tag.getString("hs_move_intent").equals("RETREAT") && tag.getLong("hs_move_intent_until") > now
                && r.hunter.distanceTo(r.player) >= 3 && r.hunter.distanceTo(r.player) < 7
                && r.hunter.hasLineOfSight(r.player) && !awaitingTeleport(r.player);
    }
    void arm(String name, CombatFeedbackSettings expected, String interruption) {
        check(clientRound == null && ClientCombatFeedback.settings().equals(expected), "Actual local preference must match the selected case");
        check(Minecraft.getInstance().screen == null, "Real gameplay camera must be active when arming capture");
        clientRound = new ClientRound(name, expected, interruption);
    }
    void cast(ServerPlayer player) {
        var r = round(player); check(r.source == null && clientRound != null && clientRound.name.equals(r.name), "One original paid source pair per armed capture");
        if (r.lethal) check(nativeRetreatReady(r), "Actual original RETREAT after native ticks must precede the final paid pair");
        r.hunter.setNoAi(false);
        long now = player.serverLevel().getGameTime();
        r.hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_GLOBAL_READY, 0);
        r.hunter.getPersistentData().putLong(HunterCombatAIManager.TAG_LAST_DECISION, now);
        check(NativeHunterAccess.isValidTarget(player, r.hunter) && NativeHunterAccess.isValidTarget(r.hunter, player), "Both original native hostility gates must admit the actual opponents");
        check(HunterPresenceManager.profileFor(HunterSocietySavedData.get(player.server.overworld()), r.hunter) == r.profile
                && r.hunter.getUUID().equals(r.profile.presenceEntityId), "Original profile and current native presence must agree");
        double mana = HunterMana.current(player);
        int fatigue = r.hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
        long skills = r.profile.combatSkillsUsed;
        float healthAtCastEntry = player.getHealth();
        double nativeIntelligence = r.hunter.getPersistentData().getDouble("int");
        r.castObservation = Map.of("stage", "before_native_paid_casts", "game_tick", now,
                "npc_native_intelligence_fixture", nativeIntelligence,
                "player_intelligence_fixture", vars(player).Intelligence,
                "player_health_at_cast_entry", healthAtCastEntry);
        var playerReceipts = new ArrayList<NativeCastCommits.Receipt>(); var hunterReceipts = new ArrayList<NativeCastCommits.Receipt>();
        try (var first = NativeCastCommits.observe(player, 40, playerReceipts::add).orElseThrow();
             var second = NativeCastCommits.observe(r.hunter, 40, hunterReceipts::add).orElseThrow()) {
            HunterAbilityRegistry.cast(player, PowerAbilities.byId("fire_1").name());
            check(PowerEngine.castNpc(r.hunter, PowerCatalog.get().abilities().get("ice_1")), "Original managed Ice cast was not admitted");
        }
        check(playerReceipts.size() == 1 && hunterReceipts.size() == 1, "Both actual native invocations must commit exactly once");
        var paidA = playerReceipts.getFirst(); var paidB = hunterReceipts.getFirst();
        int finalFatigue = r.hunter.getPersistentData().getInt(HunterCombatAIManager.TAG_FATIGUE);
        check(paidA.paymentKind() == NativeCastCommits.PaymentKind.PLAYER_MANA && paidA.paidAmount() > 0
                && Math.abs(mana - HunterMana.current(player) - paidA.paidAmount()) < .000001, "Exact original player mana debit absent");
        check(paidB.paymentKind() == NativeCastCommits.PaymentKind.MANAGED_FATIGUE && paidB.paidAmount() > 0
                && finalFatigue - fatigue == paidB.paidAmount() && r.profile.combatFatigue == finalFatigue
                && r.profile.combatSkillsUsed == skills + 1, "Exact original managed fatigue/counter commit absent");
        r.first = only(player); r.second = only(r.hunter);
        check(NativeCastCommits.paidLease(player, lease(r.first)) && NativeCastCommits.paidLease(r.hunter, lease(r.second)), "Actual projectile roots lack their own original paid proof");
        r.firstImpact = r.first.remainingImpact(); r.secondImpact = r.second.remainingImpact(); r.castTick = now;
        var payment = new LinkedHashMap<String, Object>();
        payment.put("player_receipt", receipt(paidA)); payment.put("hunter_receipt", receipt(paidB));
        payment.put("profile_uuid", r.profile.hunterId.toString()); payment.put("player_uuid", player.getUUID().toString());
        payment.put("hunter_uuid", r.hunter.getUUID().toString()); payment.put("canonical_current_presence", true);
        payment.put("mana_before", mana); payment.put("mana_after", HunterMana.current(player));
        payment.put("fatigue_before", fatigue); payment.put("fatigue_after", finalFatigue);
        payment.put("skills_before", skills); payment.put("skills_after", r.profile.combatSkillsUsed);
        payment.put("first_impact_before", r.firstImpact); payment.put("second_impact_before", r.secondImpact);
        payment.put("player_health_before", player.getHealth()); payment.put("native_aggression_damage_observed", r.aggression);
        payment.put("player_health_at_cast_entry", healthAtCastEntry);
        payment.put("player_intelligence_fixture", vars(player).Intelligence); payment.put("npc_awakening_power_fixture", r.profile.awakeningPower);
        payment.put("npc_native_intelligence_fixture", nativeIntelligence);
        payment.put("native_ai_enabled", !r.hunter.isNoAi()); payment.put("game_tick", now);
        r.castObservation = Map.copyOf(payment);
        System.out.println("HG_CLASH_NATIVE_CAST_PREREQUISITE round=" + r.name + " tick=" + now
                + " npcInt=" + nativeIntelligence + " playerInt=" + vars(player).Intelligence
                + " firstImpact=" + r.firstImpact + " secondImpact=" + r.secondImpact
                + " healthAtEntry=" + healthAtCastEntry + " healthAfterCasts=" + player.getHealth());
        if (r.lethal) check(r.secondImpact > r.firstImpact && player.getHealth() == 1, "Actual Ice residue must independently qualify for the controlled native death case");
        UUID a = r.first.getUUID(), b = r.second.getUUID(); String pair = a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
        UUID event = UUID.nameUUIDFromBytes(("huntersgates:clash-feedback-v1:" + pair).getBytes(StandardCharsets.UTF_8));
        r.source = new Source(event, a, b, Map.copyOf(payment));
    }
    @SubscribeEvent public void damaged(LivingDamageEvent.Post event) {
        var r = serverRound; if (r == null) return;
        if (r.lethal && event.getEntity() == r.player)
            observePlayerDamage(r, "applied", event.getSource(), event.getNewDamage(), false);
        if (event.getEntity() == r.hunter && event.getSource().getEntity() == r.player && r.source == null) {
            r.damageEvents++; r.lastAppliedDamage = event.getNewDamage();
            if (event.getNewDamage() > 0) r.aggression = true;
        }
        if (event.getNewDamage() <= 0) return;
        if (event.getEntity() == r.player && event.getSource().getEntity() == r.hunter && r.source != null
                && observedProjectile == r.second && r.second.clashCount() == 1 && r.second.remainingImpact() > 0) {
            r.playerDamaged = true; r.residualDamageTick = r.player.serverLevel().getGameTime();
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void nativePlayerDeath(LivingDeathEvent event) {
        var r = serverRound;
        if (r != null && r.lethal && event.getEntity() == r.player)
            observePlayerDamage(r, "death", event.getSource(), 0, event.isCanceled());
    }
    private void observePlayerDamage(ServerRound r, String phase, net.minecraft.world.damagesource.DamageSource source,
                                     float amount, boolean canceled) {
        var facts = new LinkedHashMap<String, Object>();
        facts.put("phase", phase); facts.put("game_tick", r.player.serverLevel().getGameTime());
        facts.put("damage_type", source.typeHolder().unwrapKey().map(key -> key.location().toString()).orElse("unregistered"));
        facts.put("message_id", source.getMsgId()); facts.put("amount", amount); facts.put("canceled", canceled);
        facts.put("causing", bodyFacts(source.getEntity())); facts.put("direct", bodyFacts(source.getDirectEntity()));
        facts.put("posture", nativePosture(r)); facts.put("projectiles", projectileFacts(r));
        facts.put("native_callers", StackWalker.getInstance().walk(frames -> frames.limit(64)
                .filter(frame -> frame.getClassName().startsWith("com.nexshey.huntersociety.")
                        || frame.getClassName().startsWith("net.solocraft.")
                        || frame.getClassName().startsWith("com.huntersandgates.entity.")
                        || frame.getClassName().equals("com.huntersandgates.integration.NativeHunterAccess")
                        || frame.getClassName().startsWith("net.minecraft.world.entity."))
                .limit(12).map(frame -> frame.getClassName() + "#" + frame.getMethodName()).toList()));
        Map<String, Object> observation = Map.copyOf(facts);
        boolean retained = r.playerDamage.size() < 12;
        if (retained) {
            var history = new ArrayList<>(r.playerDamage); history.add(observation); r.playerDamage = List.copyOf(history);
        }
        if (phase.equals("death")) r.lifecycleObservation = observation;
        if (retained || phase.equals("death")) System.out.println("HG_CLASH_NATIVE_PLAYER_DAMAGE round=" + r.name + " " + observation);
    }
    private static Map<String, Object> nativePosture(ServerRound r) {
        var tag = r.hunter.getPersistentData(); var facts = new LinkedHashMap<String, Object>();
        facts.put("game_tick", r.player.serverLevel().getGameTime()); facts.put("ai_enabled_tick", r.retreatEnabledTick);
        facts.put("hunter_tick_count", r.hunter.tickCount); facts.put("ai_enabled_body_tick", r.retreatEnabledBodyTick);
        facts.put("player", bodyFacts(r.player)); facts.put("hunter", bodyFacts(r.hunter));
        facts.put("distance", r.hunter.distanceTo(r.player)); facts.put("hunter_no_ai", r.hunter.isNoAi());
        facts.put("native_target", r.hunter.getTarget() == null ? "none" : r.hunter.getTarget().getUUID().toString());
        facts.put("movement_target", tag.getString("hs_move_target")); facts.put("intent", tag.getString("hs_move_intent"));
        facts.put("intent_until", tag.getLong("hs_move_intent_until"));
        facts.put("next_backline_attack", tag.getLong("hs_move_next_backline_attack"));
        facts.put("last_backline_attack", tag.getLong("hs_move_last_backline_attack"));
        facts.put("global_ready", tag.getLong(HunterCombatAIManager.TAG_GLOBAL_READY));
        facts.put("last_decision", tag.getLong(HunterCombatAIManager.TAG_LAST_DECISION));
        facts.put("awaiting_native_teleport_ack", awaitingTeleport(r.player));
        facts.put("native_line_of_sight", r.hunter.hasLineOfSight(r.player));
        facts.put("native_hostility", HunterThreatRules.isHostile(r.hunter, r.player));
        facts.put("source_committed", r.source != null);
        return Map.copyOf(facts);
    }
    private static Map<String, Object> bodyFacts(net.minecraft.world.entity.Entity body) {
        if (body == null) return Map.of("uuid", "none");
        var facts = new LinkedHashMap<String, Object>(); facts.put("uuid", body.getUUID().toString());
        facts.put("class", body.getClass().getName()); facts.put("position", List.of(body.getX(), body.getY(), body.getZ()));
        facts.put("removed", body.isRemoved()); facts.put("alive", body.isAlive());
        if (body instanceof LivingEntity living) facts.put("health", living.getHealth());
        return Map.copyOf(facts);
    }
    private Map<String, Object> projectileFacts(ServerRound r) {
        return Map.of("first", projectileFacts(r.first), "second", projectileFacts(r.second),
                "observed_flight", projectileFacts(observedProjectile));
    }
    private static Map<String, Object> projectileFacts(PowerConstructEntity source) {
        if (source == null) return Map.of("uuid", "none");
        return Map.of("body", bodyFacts(source), "clashes", source.clashCount(), "remaining_impact", source.remainingImpact(),
                "tick_count", source.tickCount, "velocity", List.of(source.getDeltaMovement().x, source.getDeltaMovement().y, source.getDeltaMovement().z));
    }
    public static void flightBefore(PowerConstructEntity source, net.minecraft.server.level.ServerLevel level, LivingEntity actor) {
        guarded(p -> {
            if (p.serverRound == null || p.serverRound.source == null) return;
            check(level.getServer().isSameThread() && p.observedProjectile == null, "Observe only the current original native projectile flight");
            p.observedProjectile = source;
        });
    }
    public static void flightAfter(PowerConstructEntity source) { guarded(p -> {
        if (p.observedProjectile == source) p.observedProjectile = null;
    }); }
    @SubscribeEvent public void serverTick(ServerTickEvent.Post event) {
        var r = serverRound; if (r == null || r.source == null || r.player.server != event.getServer()) return;
        guarded(p -> {
            if (r.result == null && (r.first.clashCount() > 0 || r.second.clashCount() > 0)) {
                float spent = Math.min(r.firstImpact, r.secondImpact);
                check(r.first.clashCount() == 1 && r.second.clashCount() == 1
                        && Math.abs(r.first.remainingImpact() - (r.firstImpact - spent)) < .00001
                        && Math.abs(r.second.remainingImpact() - (r.secondImpact - spent)) < .00001, "Real original pair did not conserve and commit each impact exactly once");
                r.result = Map.of("first_clashes", r.first.clashCount(), "second_clashes", r.second.clashCount(),
                        "first_impact_after", r.first.remainingImpact(), "second_impact_after", r.second.remainingImpact(),
                        "clash_game_tick", r.player.serverLevel().getGameTime(), "dimension", r.player.level().dimension().location().toString());
            }
            check(r.result != null || r.player.serverLevel().getGameTime() - r.castTick <= 40, "Original paid projectiles did not actually clash within their normal flight");
            if (r.lethal && r.player.isDeadOrDying()) {
                if (!r.playerDamaged) System.out.println("HG_CLASH_NATIVE_DEATH_REJECTED posture=" + nativePosture(r)
                        + " projectiles=" + projectileFacts(r) + " observedDamage=" + r.playerDamage);
                check(r.playerDamaged, "Lifecycle death control must come from the actual hostile native residual projectile"); r.playerDied = true;
            }
        });
    }
    boolean sourceObserved() { var r = serverRound; return r != null && r.result != null; }
    boolean firstEffect() { var c = clientRound; return c != null && c.visibleCamera; }
    boolean nativeDeath() { var r = serverRound; return r != null && r.playerDied; }
    void cancelNow() { check(clientRound != null && clientRound.receivedAt != 0, "Cancel only an actually received native event"); clientRound.cancelledAt = System.nanoTime(); }
    boolean observed() {
        rethrow(); var c = clientRound;
        return c != null && c.packets == 1 && sourceObserved() && c.frames >= 4 && c.settledCamera
                && System.nanoTime() - c.receivedAt >= 800_000_000L
                && (c.interruption.equals("none") || c.cancelledCamera);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public void renderStart(RenderFrameEvent.Pre event) { frame++; }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void nativeCamera(ViewportEvent.ComputeCameraAngles event) { nativeCameraEvent = event; }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public void nativeGui(RenderGuiEvent.Post event) { nativeGuiEvent = event; }
    public static void packetBefore(CombatFeedbackNetwork.Impact payload) { guarded(p -> p.receiving(payload)); }
    public static void packetAfter(CombatFeedbackNetwork.Impact payload) { guarded(p -> {
        if (p.clientRound != null && p.clientRound.packet == payload) p.clientRound.receivedAt = System.nanoTime();
    }); }
    private void receiving(CombatFeedbackNetwork.Impact payload) {
        var c = clientRound; var r = serverRound; var mc = Minecraft.getInstance();
        check(c != null && r != null && r.source != null && mc.isSameThread() && mc.level != null && mc.getConnection() != null,
                "Actual payload must belong to the armed connected native encounter");
        check(c.packets++ == 0 && payload.event().equals(r.source.event())
                && payload.dimension().equals(mc.level.dimension().location()), "Unexpected, duplicate or foreign actual feedback payload");
        c.packet = payload; c.eye = mc.gameRenderer.getMainCamera().getPosition();
        check(c.eye.distanceTo(new Vec3(payload.x(), payload.y(), payload.z())) < 32, "Actual received collision exceeds native range");
    }
    public static void cameraBefore(ViewportEvent.ComputeCameraAngles event) { guarded(p -> {
        if (p.clientRound == null || p.clientRound.receivedAt == 0) return;
        var player = Minecraft.getInstance().player; if (player == null) return;
        check(event == p.nativeCameraEvent, "Production camera callback must originate in the actual native render event");
        p.beforeCameraEvent = event; p.cameraBefore = new CameraBefore(event.getYaw(), event.getPitch(), event.getRoll(),
                player.getYRot(), player.getXRot(), player.position(), p.frame);
    }); }
    public static void cameraAfter(ViewportEvent.ComputeCameraAngles event) { guarded(p -> p.cameraReturned(event)); }
    private void cameraReturned(ViewportEvent.ComputeCameraAngles event) {
        var c = clientRound; var mc = Minecraft.getInstance(); var before = cameraBefore;
        if (c == null || before == null || event != beforeCameraEvent || mc.player == null) return;
        beforeCameraEvent = null; cameraBefore = null;
        double yaw = event.getYaw() - before.yaw(), pitch = event.getPitch() - before.pitch(), roll = event.getRoll() - before.roll();
        check(mc.player.getYRot() == before.playerYaw() && mc.player.getXRot() == before.playerPitch()
                && mc.player.position().equals(before.playerPosition()), "Production camera feedback wrote actual player look or position");
        check(Math.abs(yaw) <= 1.5001 && Math.abs(pitch) <= .8001 && Math.abs(roll) <= 1.2001, "Actual native camera delta exceeds summed accessibility bounds");
        long elapsed = System.nanoTime() - c.receivedAt;
        boolean moving = Math.abs(yaw) + Math.abs(pitch) + Math.abs(roll) > .00001;
        if (c.settings.shakePercent() == 0) check(!moving, "Disabled camera effect changed the actual camera event");
        if (c.cancelledAt != 0) {
            check(!moving, "Menu/pause/death did not cancel an actual pending camera effect");
            c.cancelledCamera = true;
        }
        if (elapsed >= 550_000_000L) { check(!moving, "Actual camera motion survived its finite wall-time envelope"); c.settledCamera = true; }
        c.visibleCamera |= moving;
        if (c.cameras.size() < 64) c.cameras.add(Map.of("frame", before.frame(), "elapsed_nanos", elapsed,
                "before", List.of(before.yaw(), before.pitch(), before.roll()), "delta", List.of(yaw, pitch, roll),
                "player_look_unchanged", true, "player_position_unchanged", true,
                "screen", mc.screen == null ? "none" : mc.screen.getClass().getName(), "paused", mc.isPaused(), "alive", mc.player.isAlive()));
    }
    public static void frameBefore(RenderGuiEvent.Post event) { guarded(p -> {
        var c = p.clientRound; if (c == null || c.receivedAt == 0) return;
        check(event == p.nativeGuiEvent, "Production perimeter callback must originate in the actual native GUI render event");
        c.frames++; if (c.pixels.size() >= 4) return;
        check(p.frameBefore == null, "Only one bounded framebuffer observation may be pending");
        var graphics = event.getGuiGraphics(); graphics.flush();
        p.beforeGuiBorder = Math.max(1, Math.min(6, Math.min(graphics.guiWidth(), graphics.guiHeight()) / 60));
        p.beforeFrame = p.frame; p.frameBefore = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget());
    }); }
    public static void frameAfter(RenderGuiEvent.Post event) { guarded(p -> {
        var c = p.clientRound; if (c == null || p.frameBefore == null) return;
        long completedDrawAt = System.nanoTime();
        var mc = Minecraft.getInstance(); event.getGuiGraphics().flush();
        NativeImage after = Screenshot.takeScreenshot(mc.getMainRenderTarget()); NativeImage before = p.frameBefore; p.frameBefore = null;
        c.pixels.add(new Pixels(p.beforeFrame, completedDrawAt - c.receivedAt, p.beforeGuiBorder, before, after,
                mc.screen == null ? "none" : mc.screen.getClass().getName(), mc.isPaused(), mc.player != null && mc.player.isAlive()));
    }); }

    void collect(Path output) {
        rethrow(); var c = clientRound; var r = serverRound;
        check(observed() && r != null && r.source != null && r.result != null, "Source-bound actual render evidence is incomplete");
        check(c.settings.shakePercent() == 0 || c.visibleCamera, "Enabled camera setting never produced an actual native camera delta");
        if (r.lethal) check(r.playerDied, "The actual residual projectile must complete the native death lifecycle control");
        try {
            Files.createDirectories(output); var frames = new ArrayList<Map<String, Object>>(); int changedFrames = 0;
            for (int index = 0; index < c.pixels.size(); index++) {
                var pair = c.pixels.get(index); int changed = 0, insideChanged = 0;
                int width = pair.before().getWidth(), height = pair.before().getHeight();
                check(width >= 640 && height >= 360 && pair.after().getWidth() == width && pair.after().getHeight() == height, "Actual framebuffer geometry changed during one production draw");
                int border = pair.border() * (int) Minecraft.getInstance().getWindow().getGuiScale();
                for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                    if (pair.before().getPixelRGBA(x, y) != pair.after().getPixelRGBA(x, y)) {
                        changed++; if (x >= border && x < width - border && y >= border && y < height - border) insideChanged++;
                    }
                }
                check(insideChanged == 0, "Production impact draw changed pixels outside its narrow perimeter");
                if (changed > 0) changedFrames++;
                if (c.settings.impactPercent() == 0) check(changed == 0, "Disabled impact setting changed actual framebuffer pixels");
                String prefix = c.name + "_frame_" + index;
                Path beforeFile = output.resolve(prefix + "_before.png"), afterFile = output.resolve(prefix + "_after.png");
                pair.before().writeToFile(beforeFile); pair.after().writeToFile(afterFile);
                frames.add(Map.of("frame", pair.frame(), "elapsed_nanos", pair.elapsed(), "width", width, "height", height,
                        "border_pixels", border, "changed_pixels", changed, "interior_changed_pixels", insideChanged,
                        "before", file(beforeFile), "after", file(afterFile), "screen", pair.screen()));
            }
            check(changedFrames <= 2, "One actual packet drew more than two perimeter frames");
            check(c.settings.impactPercent() == 0 || changedFrames > 0, "Enabled impact setting never reached an actual framebuffer");
            var packet = c.packet; var result = new LinkedHashMap<String, Object>();
            result.put("settings", Map.of("shake", c.settings.shakePercent(), "impact", c.settings.impactPercent()));
            result.put("source", r.source.payment()); result.put("native_outcome", r.result);
            result.put("projectile_uuids", List.of(r.source.first().toString(), r.source.second().toString()));
            result.put("packet", Map.of("event", packet.event().toString(), "dimension", packet.dimension().toString(),
                    "position", List.of(packet.x(), packet.y(), packet.z()), "strength", packet.strength(), "count", c.packets,
                    "camera_eye", List.of(c.eye.x, c.eye.y, c.eye.z)));
            result.put("camera_samples", List.copyOf(c.cameras)); result.put("framebuffer_pairs", List.copyOf(frames));
            result.put("positive_frame_count", changedFrames); result.put("normal_expiry_observed", c.settledCamera);
            result.put("interruption", c.interruption); result.put("interruption_zero_observed", c.cancelledCamera);
            result.put("real_residual_damage_observed", r.playerDamaged); result.put("real_native_player_death", r.playerDied);
            result.put("residual_projectile_uuid", r.playerDamaged ? r.second.getUUID().toString() : "none");
            result.put("residual_damage_game_tick", r.residualDamageTick);
            if (r.lethal) {
                result.put("native_retreat_prerequisite", r.retreatObservation); result.put("native_player_damage", r.playerDamage);
                result.put("native_death_observation", r.lifecycleObservation);
            }
            completed.put(c.name, Map.copyOf(result));
        } catch (Exception error) { throw new IllegalStateException("Cannot retain native framebuffer proof", error); }
        finally { closePixels(c); clientRound = null; }
    }
    void cleanRound(ServerPlayer player) {
        var r = round(player); PowerCombat.clear(player); PowerCombat.clear(r.hunter); r.hunter.discard();
        var data = HunterSocietySavedData.get(player.server.overworld()); data.allHunterProfiles().remove(r.profile); data.setDirty(); serverRound = null;
    }
    private static Map<String, Object> receipt(NativeCastCommits.Receipt receipt) {
        return Map.of("event", receipt.eventId().toString(), "actor", receipt.actorId().toString(), "session", receipt.castSession().toString(),
                "ability", receipt.abilityId(), "payment_kind", receipt.paymentKind().name(), "paid_amount", receipt.paidAmount(),
                "game_tick", receipt.tick(), "borrowed", receipt.borrowed(), "catalogue_fingerprint", receipt.catalogueFingerprint());
    }
    private static Map<String, Object> file(Path path) throws Exception {
        return Map.of("filename", path.getFileName().toString(), "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))));
    }
    private ServerRound round(ServerPlayer player) {
        var r = serverRound; check(r != null && r.player == player && player.server.isSameThread(), "Operation must use the same original server-thread actor"); return r;
    }
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer player) {
        return player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElseThrow();
    }
    private static void refill(ServerPlayer player, boolean lethal) {
        var vars = vars(player); vars.Intelligence = lethal ? 1 : 100;
        vars.Mana = HunterMana.maximum(player); vars.MP = vars.Mana; CooldownManager.set(player, "mana_refresh", 12000); vars.syncPlayerVariables(player);
        check(HunterMana.current(player) > 0 && !HunterMana.isFree(player), "Controlled native player must pay real mana");
    }
    private static PowerConstructEntity only(LivingEntity actor) {
        var sources = actor.level().getEntitiesOfClass(PowerConstructEntity.class, actor.getBoundingBox().inflate(24), body -> body.ownedBy(actor) && !body.isRemoved());
        check(sources.size() == 1, "Exactly one original catalog projectile required for each actor, got " + sources.size()); return sources.getFirst();
    }
    private static PowerEngine.StepLease lease(PowerConstructEntity source) {
        try { var field = PowerConstructEntity.class.getDeclaredField("lease"); field.setAccessible(true); return (PowerEngine.StepLease) field.get(source); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Pinned source observation seam changed", error); }
    }
    private static void guarded(Consumer<NativeClashFeedbackProbe> action) {
        var probe = active; if (probe == null || probe.closed) return;
        try { action.accept(probe); } catch (Throwable error) { probe.failure.compareAndSet(null, error); }
    }
    private static void closePixels(ClientRound round) {
        if (round == null) return;
        for (var pair : round.pixels) { pair.before().close(); pair.after().close(); } round.pixels.clear();
    }
    @Override public void close() {
        closed = true; if (active == this) active = null; NeoForge.EVENT_BUS.unregister(this);
        closePixels(clientRound); if (frameBefore != null) { frameBefore.close(); frameBefore = null; }
    }
    private static void check(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
}
