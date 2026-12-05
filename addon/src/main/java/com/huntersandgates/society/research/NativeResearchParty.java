package com.huntersandgates.society.research;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.EntityDepartureCleanup;
import com.huntersandgates.society.NativeSocietyPowerBridge;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;

/** Transient original admission witness, captured only at the final native helper-spawn return. */
final class NativeResearchParty {
    private static final int MAX_ROSTER = 64;
    private static final String PRACTICE = "huntersgates:adaptive_practice_v1";
    final HunterEntity body;
    final ServerPlayer player;
    final Object connection;
    final ServerLevel level;
    final HunterSocietySavedData owner;
    final SocietyHunterProfile profile;
    final DungeonInstanceSavedData instances;
    final DungeonInstanceSavedData.Instance instance;
    final UUID partyId, gateId;
    final long admittedTick;
    private final Map<UUID, UUID> helperIds;
    private final Map<UUID, HunterEntity> helpers;
    private final Map<UUID, SocietyHunterProfile> profiles;
    private final Map<UUID, ServerPlayer> players;
    private final Map<UUID, Object> connections;
    private final Set<UUID> members;
    private final List<DungeonInstanceSavedData.PlacedRoom> rooms;
    private final List<DungeonInstanceSavedData.Bounds> passages;
    private final String type;
    private DatapackGateEntity gate;
    private boolean retired;

    private NativeResearchParty(ServerPlayer player, HunterEntity body, HunterSocietySavedData owner,
            SocietyHunterProfile profile, DungeonInstanceSavedData instances, DungeonInstanceSavedData.Instance instance,
            DatapackGateEntity gate, Map<UUID, UUID> helperIds, Map<UUID, HunterEntity> helpers,
            Map<UUID, SocietyHunterProfile> profiles, Set<UUID> members, Map<UUID, ServerPlayer> players) {
        this.player = player; this.connection = player.connection; this.body = body; this.level = player.serverLevel();
        this.owner = owner; this.profile = profile; this.instances = instances; this.instance = instance; this.gate = gate;
        this.gateId = gate.getUUID(); this.partyId = player.getPersistentData().getUUID("hs_active_gate_party_id");
        this.helperIds = helperIds; this.helpers = helpers; this.profiles = profiles; this.members = members; this.players = players;
        var sessions = new HashMap<UUID, Object>(); players.forEach((id, value) -> sessions.put(id, value.connection));
        connections = Map.copyOf(sessions); rooms = List.copyOf(instance.rooms());
        passages = List.copyOf(instance.carvedConnections());
        type = GateEntryManager.occupiedPartyType(gate); admittedTick = level.getGameTime();
    }

    /** No power/session is initialized here; original helper construction may precede its first native power tick. */
    static Map<HunterEntity, NativeResearchParty> capture(ServerPlayer player) {
        if (!survival(player) || !player.server.isSameThread()
                || player.server.getPlayerList().getPlayer(player.getUUID()) != player) return Map.of();
        var level = player.serverLevel(); var active = player.getPersistentData();
        UUID instanceId = uuidString(active, "slr_dungeon_instance");
        if (instanceId == null || !trueFlag(active, "hs_active_gate_entered") || !active.hasUUID("hs_active_gate")
                || !active.hasUUID("hs_active_gate_party_id")) return Map.of();
        var instances = DungeonInstanceSavedData.get(player.server);
        var instance = instances.getInstance(instanceId).orElse(null);
        if (instance == null || instance.completed() || !instance.dimension().equals(level.dimension())
                || instance.rooms().isEmpty() || instance.rooms().size() > 256 || instance.dungeonId().toString().equals(PRACTICE)
                || !instance.participants().contains(player.getUUID())
                || !(player.server.overworld().getEntity(active.getUUID("hs_active_gate")) instanceof DatapackGateEntity gate)) return Map.of();
        var memberIds = ids(gate.getPersistentData(), "hs_raid_party_members");
        var helperIds = bodyIds(active); var declared = ids(active, "hs_active_gate_helpers");
        if (memberIds.isEmpty() || helperIds.isEmpty() || !declared.equals(helperIds.keySet())) return Map.of();
        var owner = HunterSocietySavedData.get(player.server.overworld());
        var helpers = new HashMap<UUID, HunterEntity>(); var profiles = new HashMap<UUID, SocietyHunterProfile>();
        for (var entry : helperIds.entrySet()) {
            if (!(level.getEntity(entry.getValue()) instanceof HunterEntity body)) return Map.of();
            var profile = owner.getHunterProfile(entry.getKey());
            if (profile == null || HunterPresenceManager.profileFor(owner, body) != profile) return Map.of();
            helpers.put(entry.getKey(), body); profiles.put(entry.getKey(), profile);
        }
        var players = new HashMap<UUID, ServerPlayer>();
        for (UUID id : memberIds) {
            if (helperIds.containsKey(id)) continue;
            var member = player.server.getPlayerList().getPlayer(id);
            if (!survival(member) || member.level() != level) return Map.of();
            players.put(id, member);
        }
        var all = new HashSet<>(helperIds.keySet()); all.addAll(players.keySet());
        if (!all.equals(memberIds) || !players.containsKey(player.getUUID())) return Map.of();
        var result = new HashMap<HunterEntity, NativeResearchParty>();
        for (var entry : helpers.entrySet()) {
            var candidate = new NativeResearchParty(player, entry.getValue(), owner, profiles.get(entry.getKey()), instances, instance,
                    gate, helperIds, Map.copyOf(helpers), Map.copyOf(profiles), memberIds, Map.copyOf(players));
            if (candidate.live()) result.put(entry.getValue(), candidate);
        }
        return Map.copyOf(result);
    }

    void retire() { retired = true; }

    boolean live() {
        // The immutable original admission is not a paid experiment. Every live
        // experiment independently latches an observed mismatch; a fresh paid
        // experiment can use the restored exact original admission later.
        return !retired && current();
    }

    private boolean current() {
        if (!level.getServer().isSameThread() || level.getGameTime() < admittedTick
                || !survival(player) || player.level() != level || player.connection != connection
                || player.server.getPlayerList().getPlayer(player.getUUID()) != player
                || HunterSocietySavedData.get(player.server.overworld()) != owner
                || DungeonInstanceSavedData.get(player.server) != instances
                || instances.getInstance(instance.id()).orElse(null) != instance || instance.completed()
                || !rooms.equals(instance.rooms()) || !passages.equals(instance.carvedConnections())
                || !instance.dimension().equals(level.dimension())
                || !instance.participants().containsAll(players.keySet()) || !inInstance(player) || !inInstance(body)) return false;
        var active = player.getPersistentData();
        if (!trueFlag(active, "hs_active_gate_entered") || !active.hasUUID("hs_active_gate")
                || !gateId.equals(active.getUUID("hs_active_gate")) || !active.hasUUID("hs_active_gate_party_id")
                || !partyId.equals(active.getUUID("hs_active_gate_party_id"))
                || !instance.id().equals(uuidString(active, "slr_dungeon_instance"))
                || !helperIds.equals(bodyIds(active)) || !helperIds.keySet().equals(ids(active, "hs_active_gate_helpers"))) return false;
        for (var entry : players.entrySet()) {
            var value = entry.getValue();
            if (!survival(value) || value.level() != level || value.connection != connections.get(entry.getKey())
                    || player.server.getPlayerList().getPlayer(entry.getKey()) != value) return false;
        }
        for (var entry : helpers.entrySet()) {
            var value = entry.getValue(); var original = profiles.get(entry.getKey()); var tags = value.getPersistentData();
            if (!value.isAlive() || value.isRemoved() || value.level() != level || value.isNoAi()
                    || level.getEntity(value.getUUID()) != value || EntityDepartureCleanup.pending(value)
                    || owner.getHunterProfile(entry.getKey()) != original || HunterPresenceManager.profileFor(owner, value) != original
                    || original.status != HunterLifeStatus.ACTIVE || original.retirementRequested
                    || original.operationalState != HunterOperationalState.RAIDING
                    || owner.getPlayerProfile(entry.getKey()) != null || player.server.getPlayerList().getPlayer(entry.getKey()) != null
                    || !trueFlag(tags, "hs_raid_helper") || tags.getBoolean("hs_gate_staging_helper")
                    || !tags.hasUUID("hs_party_owner") || !player.getUUID().equals(tags.getUUID("hs_party_owner"))) return false;
        }
        Entity currentGate = player.server.overworld().getEntity(gateId);
        if (currentGate != null) {
            if (!(currentGate instanceof DatapackGateEntity replacement) || replacement.isRemoved()
                    || replacement != gate && (!gate.isRemoved() || gate.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK)) return false;
            gate = replacement;
        } else if (gate.isRemoved() && gate.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) return false;
        var tags = gate.getPersistentData();
        return DatapackDungeonGateHandler.isGenerated(gate) && GateEntryManager.isOccupied(gate)
                && DatapackDungeonGateHandler.binding(gate).filter(instance.dungeonId()::equals).isPresent()
                && tags.hasUUID("hs_raid_party_id") && partyId.equals(tags.getUUID("hs_raid_party_id"))
                && instance.id().equals(uuidString(tags, "slr_datapack_gate_instance"))
                && Set.of("PUBLIC_PARTY", "GUILD_PARTY", "PLAYER_PARTY", "NPC_GUILD", "INDEPENDENT_RAID", "GUILD_DEPLOYMENT").contains(type)
                && type.equals(GateEntryManager.occupiedPartyType(gate)) && members.equals(ids(tags, "hs_raid_party_members"));
    }

    record Target(LivingEntity body, String encounterId, DungeonInstanceSavedData.EncounterState encounter,
                  DungeonInstanceSavedData.EncounterMarker marker, DungeonInstanceSavedData.PlacedRoom room) {}

    Target target(LivingEntity target) {
        if (!live() || !inRoom(body) || target == null || target == body || target.level() != level
                || !target.isAlive() || target.isRemoved() || level.getEntity(target.getUUID()) != target
                || !NativeSocietyPowerBridge.eligible(body) || !NativeHunterAccess.isValidTarget(body, target)) return null;
        var tag = target.getPersistentData();
        if (!trueFlag(tag, DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                || !instance.id().equals(uuidString(tag, DungeonMobLevelAdapter.INSTANCE_TAG))
                || !tag.contains(DungeonMobLevelAdapter.ENCOUNTER_TAG, Tag.TAG_STRING)
                || !tag.contains(DungeonMobLevelAdapter.MARKER_TAG, Tag.TAG_STRING)
                || tag.contains("huntersgates_summoner") || tag.getBoolean("huntersgates_mastery_farm")
                || tag.getBoolean("huntersgates:training_simulation")) return null;
        String name = tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG), markerId = tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
        if (!name.matches("[a-zA-Z0-9_.:/-]{1,128}") || markerId.isEmpty() || markerId.length() > 160) return null;
        var encounter = instance.encounter(name).orElse(null);
        if (encounter == null || !encounter.activated() || encounter.completed() || !encounter.trackedMobs().contains(target.getUUID())) return null;
        var markers = encounter.markers().stream().filter(marker -> marker.id().equals(markerId)).toList();
        if (markers.size() != 1) return null;
        var marker = markers.getFirst();
        var candidates = rooms.stream().filter(room -> room.bounds().contains(marker.position())
                && room.bounds().contains(target.blockPosition()) && room.bounds().contains(body.blockPosition())).toList();
        return candidates.size() == 1 ? new Target(target, name, encounter, marker, candidates.getFirst()) : null;
    }

    boolean current(Target expected) {
        if (expected == null) return false;
        var actual = target(expected.body());
        return actual != null && actual.encounter() == expected.encounter() && actual.marker().equals(expected.marker())
                && actual.room().equals(expected.room()) && actual.encounterId().equals(expected.encounterId());
    }

    private boolean inRoom(Entity actor) { return actor.level() == level && rooms.stream().anyMatch(room -> room.bounds().contains(actor.blockPosition())); }
    private boolean inInstance(Entity actor) {
        return actor.level() == level && (inRoom(actor) || passages.stream().anyMatch(bounds -> bounds.contains(actor.blockPosition())));
    }
    private static boolean survival(ServerPlayer player) { return player != null && player.isAlive() && !player.isRemoved() && !player.isCreative() && !player.isSpectator(); }
    private static boolean trueFlag(CompoundTag tag, String key) { return tag.contains(key, Tag.TAG_BYTE) && tag.getByte(key) == 1; }
    private static UUID uuidString(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_STRING)) return null;
        try { String value = tag.getString(key); UUID id = UUID.fromString(value); return id.toString().equals(value) ? id : null; }
        catch (IllegalArgumentException invalid) { return null; }
    }
    private static ListTag rows(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_LIST)) return null;
        var rows = (ListTag) tag.get(key);
        return rows.isEmpty() || rows.size() > MAX_ROSTER || rows.getElementType() != Tag.TAG_COMPOUND ? null : rows;
    }
    private static Set<UUID> ids(CompoundTag tag, String key) {
        var rows = rows(tag, key); if (rows == null) return Set.of();
        var result = new HashSet<UUID>();
        for (int i = 0; i < rows.size(); i++) { var row = rows.getCompound(i); if (!row.hasUUID("id") || !result.add(row.getUUID("id"))) return Set.of(); }
        return Set.copyOf(result);
    }
    private static Map<UUID, UUID> bodyIds(CompoundTag tag) {
        var rows = rows(tag, "hs_active_gate_npcs"); if (rows == null) return Map.of();
        var result = new HashMap<UUID, UUID>(); var bodies = new HashSet<UUID>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("id") || !row.hasUUID("profile") || row.contains("dead") && (!row.contains("dead", Tag.TAG_BYTE) || row.getByte("dead") != 0)
                    || !bodies.add(row.getUUID("id")) || result.putIfAbsent(row.getUUID("profile"), row.getUUID("id")) != null) return Map.of();
        }
        return Map.copyOf(result);
    }
}
