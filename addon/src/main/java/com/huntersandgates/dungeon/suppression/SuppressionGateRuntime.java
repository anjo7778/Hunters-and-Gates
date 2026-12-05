package com.huntersandgates.dungeon.suppression;

import com.huntersandgates.mixin.SuppressionInstanceReadAccess;
import com.huntersandgates.power.PowerCombat;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.layout.DungeonLayoutTopology;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.procedures.DungeonDimensionPlayerLeavesDimensionProcedure;
import net.solocraft.util.FireMageSpellManager;
import net.solocraft.util.StormMageSpellManager;

/** Exact current native room owns the rule. No actor marker, duplicate instance or elapsed work. */
public final class SuppressionGateRuntime {
    private static final Set<String> ORIGINAL_D_CHOICES = Set.of("blood_catacombs", "frozen_valley", "harpy_nest",
            "kobold_fortress", "lost_jungle", "serpent_temple");
    public record Occupancy(DungeonInstanceSavedData.Instance instance, boolean malformedRoom) {}
    private SuppressionGateRuntime() {}
    public static boolean isAshglass(ResourceLocation id) { return SuppressionGateProfile.DUNGEON.equals(id); }
    public static boolean isAshglass(Entity gate) {
        return gate instanceof DatapackGateEntity original && DatapackDungeonGateHandler.binding(original)
                .filter(SuppressionGateRuntime::isAshglass).isPresent();
    }

    /** Native seeding has already selected an ordinary location/rank. The earlier annex selection retains priority. */
    public static ResourceLocation select(ServerLevel level, BlockPos spot, ResourceLocation original, String rank) {
        if (level == null || spot == null || original == null || !level.dimension().equals(Level.OVERWORLD)
                || !"D".equals(rank) || !"slrdungeons".equals(original.getNamespace())
                || !ORIGINAL_D_CHOICES.contains(original.getPath()) || !SuppressionGateSettings.status(level.getServer()).enabled()) return original;
        long hash = spot.asLong() ^ level.getSeed() ^ 0x415348474c415353L;
        hash = (hash ^ hash >>> 30) * 0xbf58476d1ce4e5b9L;
        hash = (hash ^ hash >>> 27) * 0x94d049bb133111ebL;
        // Authored tuning: one of 32 otherwise admitted locations; no reroll on retry/reload.
        return Long.remainderUnsigned(hash ^ hash >>> 31, 32) == 0 && SuppressionGateProfile.blocker(level).isEmpty()
                ? SuppressionGateProfile.DUNGEON : original;
    }

    /** Loaded canonical original SavedData only; neither inspection nor a cast creates a missing native owner. */
    public static DungeonInstanceSavedData originalOwner(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return null;
        return server.overworld().getDataStorage().get(SuppressionInstanceReadAccess.hg$originalFactory(), "sololeveling_dungeon_instances");
    }
    private static boolean canonical(Entity actor) {
        if (actor == null || actor.isRemoved() || !(actor.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread() || level.getEntity(actor.getUUID()) != actor) return false;
        return !(actor instanceof ServerPlayer player) || level.getServer().getPlayerList().getPlayer(player.getUUID()) == player;
    }
    public static SuppressionGateRule.Room room(DungeonInstanceSavedData.Instance instance) {
        if (instance == null || !isAshglass(instance.dungeonId()) || instance.rooms().size() != 1) return null;
        var placed = instance.rooms().getFirst();
        if (!SuppressionGateProfile.STRUCTURE.equals(placed.structureId()) || placed.rotation() != Rotation.NONE) return null;
        var bounds = placed.bounds();
        if (bounds == null) return null; // Exact public bounds are validated by the finite authored Room below.
        var result = new SuppressionGateRule.Room(bounds.min().getX(), bounds.min().getY(), bounds.min().getZ(),
                bounds.max().getX(), bounds.max().getY(), bounds.max().getZ());
        return result.valid() ? result : null;
    }
    private static boolean participant(ServerPlayer player, DungeonInstanceSavedData.Instance instance) {
        return instance.participants().contains(player.getUUID())
                && instance.id().toString().equals(player.getPersistentData().getString("slr_dungeon_instance"));
    }
    private static boolean boundedOriginalStart(ServerPlayer player, DungeonInstanceSavedData.Instance instance) {
        // Malformed room metadata cannot release an authenticated current participant.
        // The separate original entry position bounds this fallback; a copied actor tag alone has no authority.
        var start = instance.playerStart().orElse(null);
        if (start == null || !participant(player, instance)) return false;
        int x = start.getX() - 10, y = start.getY() - 1, z = start.getZ() - 3;
        return new SuppressionGateRule.Room(x, y, z, x + SuppressionGateRule.SIZE_X - 1,
                y + SuppressionGateRule.SIZE_Y - 1, z + SuppressionGateRule.SIZE_Z - 1)
                .contains(player.getX(), player.getY(), player.getZ());
    }
    public static Occupancy occupancy(Entity actor) {
        if (!canonical(actor) || !SuppressionGateProfile.DIMENSION.equals(actor.level().dimension().location())) return null;
        var level = (ServerLevel) actor.level(); var owner = originalOwner(level.getServer());
        if (owner == null || owner.size() > 256) return null;
        for (var instance : owner.listInstances()) {
            if (!isAshglass(instance.dungeonId()) || !instance.dimension().equals(level.dimension())) continue;
            var room = room(instance);
            if (room != null && room.contains(actor.getX(), actor.getY(), actor.getZ())) return new Occupancy(instance, false);
            if (room == null && actor instanceof ServerPlayer player && boundedOriginalStart(player, instance))
                return new Occupancy(instance, true);
        }
        return null;
    }
    public static boolean allowsFamily(Entity actor, String family) {
        return !SuppressionGateRule.blockedFamily(family) || occupancy(actor) == null;
    }
    public static boolean allowsAbility(Entity actor, String abilityId) {
        var original = PowerCombat.operationAbility(abilityId);
        return original == null || allowsFamily(actor, original.family());
    }
    public static boolean allowsNativeSkill(Entity actor, String skill) {
        return skill == null || !(FireMageSpellManager.isFireSkill(skill) || StormMageSpellManager.isStormSkill(skill))
                || occupancy(actor) == null;
    }
    public static void refused(Entity actor) {
        if (actor instanceof ServerPlayer player) player.displayClientMessage(Component.literal(
                "Ashglass suppression: Fire and Storm casts are unavailable inside this native room. /huntergates rules"), true);
    }

    public static String beforeNativeEntry(ServerPlayer player, Entity entity) {
        if (!isAshglass(entity)) return "";
        if (!canonical(player) || !canonical(entity) || player.getServer() != entity.getServer())
            return "The original current player or Gate is unavailable.";
        var gate = (DatapackGateEntity) entity; var level = (ServerLevel) gate.level();
        if (DatapackDungeonGateHandler.isGenerated(gate)) {
            UUID id = parse(gate.getPersistentData().getString("slr_datapack_gate_instance"));
            var owner = originalOwner(level.getServer());
            var instance = owner == null || id == null ? null : owner.getInstance(id).orElse(null);
            return instance != null && isAshglass(instance.dungeonId()) && room(instance) != null
                    && SuppressionGateProfile.DIMENSION.equals(instance.dimension().location()) ? ""
                    : "The existing Ashglass instance is unavailable; its original record is not replaced.";
        }
        var policy = SuppressionGateSettings.status(level.getServer());
        if (!policy.enabled()) return policy.message();
        if (DatapackDungeonGateHandler.rank(gate).filter(rank -> rank == ProceduralDungeonRank.D).isEmpty())
            return "Ashglass v1 requires the original D-rank Gate.";
        return SuppressionGateProfile.blocker(level);
    }
    public static String generationBlocker(ServerLevel level, ResourceLocation dungeon, Integer forced, DungeonLayoutTopology topology) {
        if (!isAshglass(dungeon)) return "";
        if (level == null || !level.getServer().isSameThread() || !SuppressionGateProfile.DIMENSION.equals(level.dimension().location()))
            return "Ashglass needs the original D-rank dungeon dimension.";
        var policy = SuppressionGateSettings.status(level.getServer());
        if (!policy.enabled()) return policy.message();
        if (topology != null || forced != null && forced != SuppressionGateRule.LEVEL)
            return "Ashglass v1 retains its authored original room and fixed native level.";
        return SuppressionGateProfile.blocker(level);
    }
    public static void arrived(ServerPlayer player, DungeonInstanceSavedData.Instance instance) {
        var current = occupancy(player);
        if (current != null && current.instance() == instance && participant(player, instance))
            player.sendSystemMessage(Component.literal(SuppressionGateRule.DESCRIPTION + " /huntergates escape uses the original emergency return."));
    }
    public static boolean escape(ServerPlayer player) {
        var current = occupancy(player);
        return current != null && participant(player, current.instance())
                && DungeonDimensionPlayerLeavesDimensionProcedure.emergencyExit(player);
    }
    private static UUID parse(String encoded) {
        if (encoded == null || encoded.length() != 36) return null;
        try { var id = UUID.fromString(encoded); return id.toString().equals(encoded) ? id : null; }
        catch (IllegalArgumentException malformed) { return null; }
    }
}
