package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.huntersandgates.society.NativeDivineEvolutionStorage;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.NativePowerStorage;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import net.solocraft.entity.HunterEntity;

/** Development-only immutable observations; never calls capture, live, bind, payment or damage. */
public final class NativeDivineEntryObservation {
    private static final int MAX_ROWS = 48, MAX_HIT_ROWS = 8;
    private static NativeSocietyDivineReachabilityGameTests.Fixture current;
    private static int rows, hits;
    private static final java.util.Set<java.util.UUID> paidHits = new java.util.HashSet<>();

    static void begin(NativeSocietyDivineReachabilityGameTests.Fixture fixture) {
        if (!Boolean.getBoolean(NativeDivineEntryGameTests.PROPERTY)) return;
        current = fixture; rows = 0; hits = 0; paidHits.clear();
    }
    static void end(NativeSocietyDivineReachabilityGameTests.Fixture fixture) { if (current == fixture) { current = null; paidHits.clear(); } }
    static boolean observedPayment(java.util.UUID payment) { return paidHits.contains(payment); }

    public static void entry(ServerPlayer player, String phase) {
        var f = current;
        if (f == null || player != f.hunter.player) return;
        emit(phase, f.raidBody, null, null, null, null);
    }
    public static void captured(ServerPlayer player, HunterEntity body, Object actualResult) {
        var f = current;
        if (f == null || player != f.hunter.player) return;
        emit("capture_return", body, null, null, null, actualResult);
    }
    public static void retiring(Object attempt) {
        if (current == null) return;
        try {
            var party = field(attempt, "party");
            if (field(party, "player") != current.hunter.player) return;
            emit("retire_head", (LivingEntity) field(party, "body"), null, null, attempt, party);
        } catch (ReflectiveOperationException failure) { error("retire_head", failure); }
    }
    public static void hit(LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease, String phase) {
        var f = current;
        if (f == null || actor != f.raidBody) return;
        if (target == f.boss && phase.equals("hit_head") && lease != null && lease.nativeCastIdentity() != null && paidHits.size() < 8)
            paidHits.add(lease.nativeCastIdentity());
        if (hits >= MAX_HIT_ROWS) return;
        hits++; emit(phase, actor, target, lease, null, null);
    }
    static void fixture(String phase) {
        var f = current; if (f != null) emit(phase, f.raidBody, f.boss, null, null, null);
    }

    private static void emit(String phase, LivingEntity actor, LivingEntity target, PowerEngine.StepLease lease,
                             Object suppliedAttempt, Object capturedParty) {
        var f = current;
        if (f == null || rows >= MAX_ROWS || !f.server.isSameThread()) return;
        int sequence = rows++;
        try {
            var out = new LinkedHashMap<String, Object>();
            out.put("sequence", sequence); out.put("phase", phase);
            out.put("home_tick", f.home.getGameTime()); out.put("dungeon_tick", f.dungeon.getGameTime());
            out.put("player_tick", f.hunter.player.level().getGameTime()); out.put("stage", f.stage);
            out.put("policy_enabled", EvolutionPolicyServer.npcDivineEvolutionEnabled(f.server));
            out.put("policy_revision", EvolutionPolicyServer.snapshot(f.server).policy().revision());
            out.put("power_policy_revision", PowerPolicyServer.revision(f.server));
            out.put("player", entity(f.hunter.player));
            out.put("registered_player", f.server.getPlayerList().getPlayer(f.hunter.player.getUUID()) == f.hunter.player);
            var active = f.hunter.player.getPersistentData();
            out.put("entered", active.getBoolean("hs_active_gate_entered"));
            out.put("active_gate", uuid(active, "hs_active_gate")); out.put("active_party", uuid(active, "hs_active_gate_party_id"));
            out.put("active_instance", active.getString("slr_dungeon_instance"));
            out.put("captured_party_present", capturedParty != null);
            var gate = f.gate;
            if (gate != null) {
                out.put("gate", entity(gate)); out.put("gate_loaded_same", f.home.getEntity(gate.getUUID()) == gate);
                out.put("gate_generated", DatapackDungeonGateHandler.isGenerated(gate));
                out.put("gate_occupied", GateEntryManager.isOccupied(gate));
                out.put("gate_party", uuid(gate.getPersistentData(), "hs_raid_party_id"));
                out.put("gate_type", GateEntryManager.occupiedPartyType(gate));
                out.put("gate_instance", gate.getPersistentData().getString("slr_datapack_gate_instance"));
                out.put("gate_members", idRows(gate.getPersistentData().getList("hs_raid_party_members", Tag.TAG_COMPOUND), "id"));
            }
            out.put("helper_ids", idRows(active.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND), "id"));
            var roster = new ArrayList<Map<String, Object>>();
            var bodyRows = active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(64, bodyRows.size()); i++) {
                var row = bodyRows.getCompound(i); var item = new LinkedHashMap<String, Object>();
                item.put("body", uuid(row, "id")); item.put("profile", uuid(row, "profile")); item.put("dead", row.getBoolean("dead"));
                var body = row.hasUUID("id") ? f.dungeon.getEntity(row.getUUID("id")) : null;
                item.put("entity", entity(body));
                var profile = row.hasUUID("profile") ? f.civic.data.getHunterProfile(row.getUUID("profile")) : null;
                item.put("profile_present", profile != null);
                if (profile != null) {
                    item.put("operation", profile.operationalState.name()); item.put("status", profile.status.name());
                    item.put("injury", profile.injuryDaysRemaining); item.put("retired", profile.retirementRequested);
                    item.put("canonical_body_profile", body instanceof HunterEntity hunter
                            && HunterPresenceManager.profileFor(f.civic.data, hunter) == profile);
                }
                if (body != null) {
                    item.put("raid_helper", body.getPersistentData().getBoolean("hs_raid_helper"));
                    item.put("staging", body.getPersistentData().getBoolean("hs_gate_staging_helper"));
                    item.put("owner", uuid(body.getPersistentData(), "hs_party_owner"));
                }
                roster.add(item);
            }
            out.put("roster", roster); out.put("actor", entity(actor)); out.put("target", entity(target));
            if (actor instanceof HunterEntity hunter) {
                out.put("native_eligible", NativeSocietyPowerBridge.eligible(hunter));
                out.put("powers_eligible", NativePowerStorage.eligible(hunter));
                out.put("family", NativePowerStorage.state(hunter).map(p -> p.familyId()).orElse("absent"));
                out.put("authority_stage", String.valueOf(NativeNpcAuthorityBridge.activeStage(hunter, "divine_energy")));
                var profile = HunterPresenceManager.profileFor(f.civic.data, hunter);
                out.put("divine_quarantine", profile != null && NativeDivineEvolutionStorage.quarantined(profile));
            }
            if (target != null) {
                out.put("target_runtime", target.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG));
                out.put("target_instance", target.getPersistentData().getString(DungeonMobLevelAdapter.INSTANCE_TAG));
                out.put("target_encounter", target.getPersistentData().getString(DungeonMobLevelAdapter.ENCOUNTER_TAG));
                out.put("target_marker", target.getPersistentData().getString(DungeonMobLevelAdapter.MARKER_TAG));
            }
            if (lease != null) {
                out.put("lease_ability", lease.abilityId()); out.put("lease_paid_identity", String.valueOf(lease.nativeCastIdentity()));
                out.put("lease_operator", lease.step().type().name());
            }
            var attempt = suppliedAttempt != null ? suppliedAttempt : attempt(actor);
            out.put("attempt_present", attempt != null);
            if (attempt != null) {
                out.put("retired", field(attempt, "retired")); out.put("boss_same", field(attempt, "boss") == f.boss);
                out.put("bound_boss", entity((Entity) field(attempt, "boss")));
                out.put("admission_present", field(attempt, "admission") != null);
                out.put("paid_count", ((Map<?, ?>) field(attempt, "paid")).size());
                out.put("damage_count", ((List<?>) field(attempt, "damage")).size());
                out.put("captured_policy_revision", field(attempt, "evolutionRevision"));
                out.put("captured_power_revision", field(attempt, "policyRevision"));
                out.put("captured_scope_current", PowerPolicyServer.currentScope(f.server,
                        (PowerPolicyServer.Scope) field(attempt, "policyScope")));
                out.put("fingerprint_same", PowerCatalog.fingerprint().equals(field(attempt, "fingerprint")));
                var party = field(attempt, "party"); out.put("admitted_at", field(party, "admittedAt"));
                out.put("captured_body_same", field(party, "body") == actor);
            }
            try {
                var id = UUID.fromString(active.getString("slr_dungeon_instance"));
                var instance = DungeonInstanceSavedData.get(f.server).getInstance(id).orElse(null);
                out.put("instance_present", instance != null);
                if (instance != null) {
                    out.put("instance_completed", instance.completed()); out.put("instance_dimension", instance.dimension().location().toString());
                    out.put("instance_dungeon", instance.dungeonId().toString());
                    out.put("participant", instance.participants().contains(f.hunter.player.getUUID()));
                    out.put("player_rooms", instance.rooms().stream().filter(r -> r.bounds().contains(f.hunter.player.blockPosition())).count());
                    out.put("actor_rooms", actor == null ? -1 : instance.rooms().stream().filter(r -> r.bounds().contains(actor.blockPosition())).count());
                    out.put("player_connections", instance.carvedConnections().stream().filter(b -> b.contains(f.hunter.player.blockPosition())).count());
                    out.put("actor_connections", actor == null ? -1 : instance.carvedConnections().stream().filter(b -> b.contains(actor.blockPosition())).count());
                    if (f.nativeTransit != null) out.put("native_transit", f.nativeTransit.status());
                }
            } catch (IllegalArgumentException absent) { out.put("instance_uuid_valid", false); }
            if (phase.equals("capture_return") || phase.equals("retire_head") || phase.equals("entry_head"))
                out.put("callsite", StackWalker.getInstance().walk(s -> s.limit(12).map(Object::toString).toList()));
            LogUtils.getLogger().info("HG_DIVINE_ENTRY_OBSERVATION {}", new GsonBuilder().create().toJson(out));
        } catch (ReflectiveOperationException | RuntimeException failure) { error(phase, failure); }
    }

    private static Object attempt(LivingEntity actor) throws ReflectiveOperationException {
        if (actor == null) return null;
        var method = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class);
        method.setAccessible(true); return method.invoke(null, actor);
    }
    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
    }
    private static Map<String, Object> entity(Entity value) {
        if (value == null) return Map.of("present", false);
        var out = new LinkedHashMap<String, Object>(); out.put("present", true); out.put("id", value.getStringUUID());
        out.put("alive", value.isAlive()); out.put("removed", String.valueOf(value.getRemovalReason()));
        out.put("dimension", value.level().dimension().location().toString());
        out.put("position", List.of(value.getX(), value.getY(), value.getZ())); out.put("identity", System.identityHashCode(value));
        if (value instanceof HunterEntity hunter) out.put("no_ai", hunter.isNoAi());
        if (value instanceof LivingEntity living) out.put("health", living.getHealth()); return out;
    }
    private static String uuid(net.minecraft.nbt.CompoundTag tag, String key) { return tag.hasUUID(key) ? tag.getUUID(key).toString() : "absent"; }
    private static List<String> idRows(net.minecraft.nbt.ListTag rows, String key) {
        var out = new ArrayList<String>(); for (int i = 0; i < Math.min(64, rows.size()); i++) out.add(uuid(rows.getCompound(i), key)); return out;
    }
    private static void error(String phase, Exception failure) {
        LogUtils.getLogger().error("HG_DIVINE_ENTRY_OBSERVATION_ERROR phase={} type={} message={}", phase, failure.getClass().getName(), failure.getMessage());
    }
    private NativeDivineEntryObservation() {}
}
