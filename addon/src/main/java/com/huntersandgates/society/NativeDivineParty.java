package com.huntersandgates.society;

import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;

/** Two reviewed native templates. This witness does not widen the independent Aegis/Authority drop allowlist. */
final class NativeDivineParty {
    static final int MAX_ROSTER = 64;
    final HunterEntity body;
    final ServerPlayer player;
    final ServerLevel level;
    final NativeDivineActors.Current owner;
    final UUID gateId, partyId, instanceId, castSession;
    final NativeDivineEvolutionState.Template template;
    final long admittedAt, instanceSeed;
    final String partyType;
    final Set<UUID> members;
    final Set<UUID> helpers;
    final Map<UUID, UUID> helperBodies;
    final Map<UUID, HunterEntity> bodies;
    final Map<UUID, SocietyHunterProfile> profiles;
    final Map<UUID, ServerPlayer> playerSessions;
    private final List<DungeonInstanceSavedData.PlacedRoom> rooms;
    private final List<DungeonInstanceSavedData.Bounds> connections;
    private final DivineTransitGeometry geometry;
    private DatapackGateEntity gate;

    private NativeDivineParty(HunterEntity body, ServerPlayer player, NativeDivineActors.Current owner,
                              DatapackGateEntity gate, DungeonInstanceSavedData.Instance instance,
                              NativeDivineEvolutionState.Template template, Set<UUID> members,
                              Set<UUID> helpers, Map<UUID, UUID> helperBodies, Map<UUID, HunterEntity> bodies,
                              Map<UUID, SocietyHunterProfile> profiles) {
        this.body = body; this.player = player; this.owner = owner; this.gate = gate;
        level = player.serverLevel(); gateId = gate.getUUID(); instanceId = instance.id(); instanceSeed = instance.seed();
        partyId = player.getPersistentData().getUUID("hs_active_gate_party_id");
        castSession = PowerCombat.castSession(body); this.template = template;
        admittedAt = level.getGameTime(); partyType = GateEntryManager.occupiedPartyType(gate); this.members = members;
        this.helpers = helpers; this.helperBodies = helperBodies; this.bodies = bodies; this.profiles = profiles;
        rooms = instance.rooms(); connections = instance.carvedConnections();
        geometry = new DivineTransitGeometry(rooms.stream().map(room -> volume(room.bounds())).toList(),
                connections.stream().map(NativeDivineParty::volume).toList());
        var sessions = new HashMap<UUID, ServerPlayer>();
        for (var id : members) {
            var current = player.server.getPlayerList().getPlayer(id); if (current != null) sessions.put(id, current);
        }
        playerSessions = Map.copyOf(sessions);
    }

    static NativeDivineParty capture(ServerPlayer player, HunterEntity body) {
        if (!survival(player) || body == null || body.level() != player.level()
                || !player.server.isSameThread() || !NativeDivineEvolutionState.DIMENSION.equals(player.level().dimension().location().toString())
                || player.level().getGameTime() != player.server.overworld().getGameTime()) return null;
        var owner = NativeDivineActors.current(body);
        if (owner == null || owner.profile().operationalState != HunterOperationalState.RAIDING) return null;
        var active = player.getPersistentData();
        if (!active.getBoolean("hs_active_gate_entered") || !active.hasUUID("hs_active_gate")
                || !active.hasUUID("hs_active_gate_party_id")) return null;
        final UUID instanceId;
        try { instanceId = UUID.fromString(active.getString("slr_dungeon_instance")); }
        catch (IllegalArgumentException invalid) { return null; }
        var instance = DungeonInstanceSavedData.get(player.server).getInstance(instanceId).orElse(null);
        if (instance == null || instance.completed() || !instance.dimension().equals(player.level().dimension())) return null;
        NativeDivineEvolutionState.Template template = null;
        for (var candidate : NativeDivineEvolutionState.Template.values())
            if (candidate.dungeon().equals(instance.dungeonId().toString())) template = candidate;
        if (template == null || !(player.server.overworld().getEntity(active.getUUID("hs_active_gate")) instanceof DatapackGateEntity gate)) return null;
        var members = members(gate); if (members.isEmpty()) return null;
        var helpers = ids(active.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND));
        var helperBodies = bodyIds(active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND));
        if (helpers.isEmpty() || helperBodies.isEmpty() || !helpers.equals(helperBodies.keySet())) return null;
        var bodies = new HashMap<UUID, HunterEntity>();
        var profiles = new HashMap<UUID, SocietyHunterProfile>();
        for (var entry : helperBodies.entrySet()) {
            if (!(player.serverLevel().getEntity(entry.getValue()) instanceof HunterEntity helper)) return null;
            var profile = owner.data().getHunterProfile(entry.getKey());
            if (profile == null || HunterPresenceManager.profileFor(owner.data(), helper) != profile) return null;
            bodies.put(entry.getValue(), helper); profiles.put(entry.getKey(), profile);
        }
        try {
            var witness = new NativeDivineParty(body, player, owner, gate, instance, template, members,
                    helpers, helperBodies, Map.copyOf(bodies), Map.copyOf(profiles));
            return witness.valid(false) && witness.inRooms() ? witness : null;
        } catch (IllegalArgumentException malformedGeometry) { return null; }
    }

    boolean valid(boolean terminal) {
        var server = level.getServer();
        if (!server.isSameThread() || !survival(player) || server.getPlayerList().getPlayer(player.getUUID()) != player
                || player.level() != level || body.level() != level || !PowerCombat.isCurrentSession(body, castSession)
                || level.getGameTime() != server.overworld().getGameTime()) return false;
        var current = NativeDivineActors.current(body);
        if (current == null || current.data() != owner.data() || current.profile() != owner.profile()
                || !current.authority().equals(owner.authority())
                || current.profile().operationalState != HunterOperationalState.RAIDING) return false;
        var active = player.getPersistentData(); var tags = body.getPersistentData();
        if (!tags.getBoolean("hs_raid_helper") || !tags.hasUUID("hs_party_owner")
                || !player.getUUID().equals(tags.getUUID("hs_party_owner"))
                || !active.getBoolean("hs_active_gate_entered") || !active.hasUUID("hs_active_gate")
                || !gateId.equals(active.getUUID("hs_active_gate")) || !active.hasUUID("hs_active_gate_party_id")
                || !partyId.equals(active.getUUID("hs_active_gate_party_id"))
                || !instanceId.toString().equals(active.getString("slr_dungeon_instance"))) return false;
        if (!one(active.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND), "id", owner.profile().hunterId)) return false;
        var rows = active.getList("hs_active_gate_npcs", Tag.TAG_COMPOUND);
        if (!one(rows, "id", body.getUUID()) || !one(rows, "profile", owner.profile().hunterId)) return false;
        if (!helpers.equals(ids(active.getList("hs_active_gate_helpers", Tag.TAG_COMPOUND)))
                || !helperBodies.equals(bodyIds(rows))
                || !rosterCurrent()
                || playerSessions.values().stream().anyMatch(p -> !survival(p) || p.level() != level
                    || server.getPlayerList().getPlayer(p.getUUID()) != p)) return false;
        var currentMembers = new HashSet<>(helpers); currentMembers.addAll(playerSessions.keySet());
        if (!currentMembers.equals(members)) return false;
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            if (row.hasUUID("id") && row.getUUID("id").equals(body.getUUID())
                    && (row.getBoolean("dead") || !row.hasUUID("profile") || !owner.profile().hunterId.equals(row.getUUID("profile")))) return false;
        }
        var instance = instance();
        if (instance == null || !terminal && instance.completed() || instance.seed() != instanceSeed
                || !template.dungeon().equals(instance.dungeonId().toString()) || !instance.dimension().equals(level.dimension())
                || !instance.participants().contains(player.getUUID())
                || !rooms.equals(instance.rooms()) || !connections.equals(instance.carvedConnections())
                || !geometry.contains(body.blockPosition().getX(), body.blockPosition().getY(), body.blockPosition().getZ())
                || !geometry.contains(player.blockPosition().getX(), player.blockPosition().getY(), player.blockPosition().getZ())) return false;
        var loaded = server.overworld().getEntity(gateId);
        if (loaded != null) {
            if (!(loaded instanceof DatapackGateEntity currentGate) || currentGate.isRemoved()
                    || currentGate != gate && (!gate.isRemoved()
                        || gate.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK)) return false;
            // Native chunk reloading may materialize a new object. A copied UUID after
            // discard or replacement of a still-live object cannot inherit admission.
            gate = currentGate;
        } else if (gate.isRemoved() && gate.getRemovalReason() != Entity.RemovalReason.UNLOADED_TO_CHUNK) return false;
        var gateTags = gate.getPersistentData();
        return DatapackDungeonGateHandler.isGenerated(gate) && GateEntryManager.isOccupied(gate)
                && DatapackDungeonGateHandler.binding(gate).map(id -> id.toString().equals(template.dungeon())).orElse(false)
                && gateTags.hasUUID("hs_raid_party_id") && partyId.equals(gateTags.getUUID("hs_raid_party_id"))
                && instanceId.toString().equals(gateTags.getString("slr_datapack_gate_instance"))
                && Set.of("PUBLIC_PARTY", "GUILD_PARTY", "PLAYER_PARTY", "NPC_GUILD", "INDEPENDENT_RAID", "GUILD_DEPLOYMENT").contains(partyType)
                && partyType.equals(GateEntryManager.occupiedPartyType(gate)) && members.equals(members(gate))
                && members.contains(owner.profile().hunterId) && members.contains(player.getUUID());
    }

    private boolean rosterCurrent() {
        for (var entry : helperBodies.entrySet()) {
            var profile = profiles.get(entry.getKey()); var helper = bodies.get(entry.getValue());
            if (profile == null || helper == null || !helper.isAlive() || helper.isRemoved() || helper.level() != level
                    || level.getEntity(helper.getUUID()) != helper || owner.data().getHunterProfile(entry.getKey()) != profile
                    || HunterPresenceManager.profileFor(owner.data(), helper) != profile
                    || profile.status == HunterLifeStatus.DEAD || profile.operationalState != HunterOperationalState.RAIDING
                    || owner.data().getPlayerProfile(entry.getKey()) != null
                    || level.getServer().getPlayerList().getPlayer(entry.getKey()) != null) return false;
            var tags = helper.getPersistentData();
            if (!tags.getBoolean("hs_raid_helper") || tags.getBoolean("hs_gate_staging_helper")
                    || !tags.hasUUID("hs_party_owner") || !player.getUUID().equals(tags.getUUID("hs_party_owner"))) return false;
        }
        return true;
    }

    DungeonInstanceSavedData.Instance instance() { return DungeonInstanceSavedData.get(level).getInstance(instanceId).orElse(null); }
    /** Admission and paid outcomes stay in actual rooms; the corridor domain only preserves a live journey. */
    boolean inRooms() {
        return geometry.inRoom(body.blockPosition().getX(), body.blockPosition().getY(), body.blockPosition().getZ())
                && geometry.inRoom(player.blockPosition().getX(), player.blockPosition().getY(), player.blockPosition().getZ());
    }
    private static DivineTransitGeometry.Volume volume(DungeonInstanceSavedData.Bounds bounds) {
        return new DivineTransitGeometry.Volume(bounds.min().getX(), bounds.min().getY(), bounds.min().getZ(),
                bounds.max().getX(), bounds.max().getY(), bounds.max().getZ());
    }
    private static boolean survival(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isRemoved() && !player.isCreative() && !player.isSpectator();
    }
    private static boolean one(ListTag rows, String key, UUID id) {
        if (rows.isEmpty() || rows.size() > MAX_ROSTER) return false;
        int matches = 0;
        for (int i = 0; i < rows.size(); i++) if (rows.getCompound(i).hasUUID(key) && id.equals(rows.getCompound(i).getUUID(key))) matches++;
        return matches == 1;
    }
    private static Set<UUID> members(DatapackGateEntity gate) {
        return ids(gate.getPersistentData().getList("hs_raid_party_members", Tag.TAG_COMPOUND));
    }
    private static Set<UUID> ids(ListTag rows) {
        if (rows.isEmpty() || rows.size() > MAX_ROSTER) return Set.of();
        var ids = new HashSet<UUID>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i); if (!row.hasUUID("id") || !ids.add(row.getUUID("id"))) return Set.of();
        }
        return Set.copyOf(ids);
    }
    private static Map<UUID, UUID> bodyIds(ListTag rows) {
        if (rows.isEmpty() || rows.size() > MAX_ROSTER) return Map.of();
        var ids = new HashMap<UUID, UUID>(); var bodies = new HashSet<UUID>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            if (!row.hasUUID("id") || !row.hasUUID("profile") || row.getBoolean("dead")
                    || !bodies.add(row.getUUID("id")) || ids.putIfAbsent(row.getUUID("profile"), row.getUUID("id")) != null) return Map.of();
        }
        return Map.copyOf(ids);
    }
}
