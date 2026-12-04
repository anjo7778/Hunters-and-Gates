package com.huntersandgates.integration;

import com.huntersandgates.HuntersGates;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.PlayerEntryGenerationGuard;

/**
 * Retains native preparation while its original five-tick generation task is
 * queued. The native biome observer otherwise clears dungeoning every tenth
 * tick while the accepted entrant is still waiting in the Overworld.
 *
 * This is a transient witness of the actual native scheduler invocation, not
 * entry authority. It never sets a capability, token, tag or generation flag.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class NativeGatePreparation {
    private static final int MAX_ENTRANTS = 64;
    private static final int MAX_PENDING = 256;
    private static final long MAX_TICKS = 20;
    private static final Map<ServerPlayer, Pending> PENDING = new IdentityHashMap<>();

    private record Pending(ServerPlayer player, ServerLevel source, DatapackGateEntity gate,
                           ResourceLocation dungeon, ProceduralDungeonRank rank,
                           SololevelingModVariables.PlayerVariables variables,
                           long token, long started) {}

    /** Called only at the pinned native queueServerWork invocation. The returned
     * cleanup is tied to these exact requests and cannot remove a newer entry. */
    public static Runnable scheduled(DatapackGateEntity gate, ResourceLocation dungeon,
                                     ProceduralDungeonRank rank, List<ServerPlayer> entrants,
                                     Map<UUID, Long> tokens, int delay) {
        if (gate == null || !(gate.level() instanceof ServerLevel source)
                || !source.getServer().isSameThread() || delay != 5
                || entrants.isEmpty() || entrants.size() > MAX_ENTRANTS
                || tokens.size() != entrants.size()) return () -> {};
        prune(source.getServer());
        if (!pendingGate(source, gate, dungeon, rank)) return () -> {};
        long now = source.getGameTime();
        List<Pending> captured = new ArrayList<>();
        for (ServerPlayer player : entrants) {
            if (player == null) continue;
            Long token = tokens.get(player.getUUID());
            var variables = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                    .orElse(null);
            if (token == null || variables == null || !variables.dungeoning) continue;
            Pending pending = new Pending(player, source, gate, dungeon, rank, variables, token, now);
            if (!valid(pending) || PENDING.size() >= MAX_PENDING && !PENDING.containsKey(player)) continue;
            PENDING.put(player, pending);
            captured.add(pending);
        }
        return () -> captured.forEach(pending -> PENDING.remove(pending.player(), pending));
    }

    /** Only prevents an unrelated biome refresh from clearing the original
     * prepared state. Missing, copied, cancelled and expired requests fail closed. */
    public static boolean retainsPreparedState(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()) return false;
        Pending pending = PENDING.get(player);
        if (pending == null) return false;
        if (valid(pending)) return true;
        PENDING.remove(player, pending);
        return false;
    }

    private static boolean pendingGate(ServerLevel source, DatapackGateEntity gate,
                                       ResourceLocation dungeon, ProceduralDungeonRank rank) {
        return !gate.isRemoved() && gate.level() == source && source.getEntity(gate.getUUID()) == gate
                && gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                && !DatapackDungeonGateHandler.isGenerated(gate)
                && DatapackDungeonGateHandler.binding(gate).filter(dungeon::equals).isPresent()
                && DatapackDungeonGateHandler.rank(gate).filter(rank::equals).isPresent();
    }

    private static boolean valid(Pending pending) {
        var player = pending.player();
        var source = pending.source();
        long now = source.getGameTime();
        if (now < pending.started() || now - pending.started() > MAX_TICKS
                || player.serverLevel() != source || player.isRemoved()
                || !PlayerEntryGenerationGuard.isCurrent(player, pending.token())
                || !pendingGate(source, pending.gate(), pending.dungeon(), pending.rank())) return false;
        var tag = player.getPersistentData();
        return tag.getBoolean("slr_procedural_dungeon")
                && pending.gate().getStringUUID().equals(tag.getString("dungeon_tag"))
                && tag.getString("slr_dungeon_instance").isBlank()
                && player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                    .filter(value -> value == pending.variables() && value.dungeoning).isPresent();
    }

    private static void prune(MinecraftServer server) {
        PENDING.entrySet().removeIf(entry -> entry.getValue().source().getServer() == server && !valid(entry.getValue()));
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { prune(event.getServer()); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { PENDING.remove(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { PENDING.remove(event.getEntity()); }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) { PENDING.remove(event.getOriginal()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        PENDING.entrySet().removeIf(entry -> entry.getValue().source().getServer() == event.getServer());
    }

    private NativeGatePreparation() {}
}
