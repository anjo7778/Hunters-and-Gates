package com.huntersandgates.evolution;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Per-world opt-in, separate from pack delivery and the calendar's own saved settings. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class EvolutionPolicyServer {
    private static final Map<MinecraftServer, EvolutionPolicyData> ACTIVE = new WeakHashMap<>();
    private EvolutionPolicyServer() {}

    private static EvolutionPolicyData data(MinecraftServer server, boolean create) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Evolution settings require the owning server thread");
        if (ACTIVE.containsKey(server) && (ACTIVE.get(server) != null || !create)) return ACTIVE.get(server);
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<>(EvolutionPolicyData::new, EvolutionPolicyData::load, null);
        var result = storage.get(factory, EvolutionPolicyData.NAME);
        if (result == null) {
            var path = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(EvolutionPolicyData.NAME + ".dat");
            if (!Files.notExists(path)) {
                result = EvolutionPolicyData.unreadable();
                LogUtils.getLogger().error("Hunters & Gates left unreadable evolution settings untouched.");
            } else if (create) {
                result = new EvolutionPolicyData();
                storage.set(EvolutionPolicyData.NAME, result);
            }
        }
        ACTIVE.put(server, result); return result;
    }

    public static boolean enabled(MinecraftServer server, EvolutionPolicy.Feature feature) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return false;
        var saved = data(server, false);
        return saved != null && saved.healthy() && saved.policy().enabled(feature);
    }
    public static boolean npcGrowthEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_GROWTH); }
    public static boolean monsterGrowthEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.MONSTER_GROWTH); }
    public static boolean factionsEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.FACTIONS); }
    public static boolean supernaturalEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.SUPERNATURAL_COMBAT); }
    public static boolean npcPartialAuthorityEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_PARTIAL_AUTHORITY); }
    public static boolean npcCompleteAuthorityEnabled(MinecraftServer server) {
        return npcPartialAuthorityEnabled(server) && enabled(server, EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY);
    }

    public static boolean npcDivineEnabled(MinecraftServer server) {
        return enabled(server, EvolutionPolicy.Feature.NPC_DIVINE_PROGRESSION);
    }

    public static boolean owner(CommandSourceStack source) {
        if (source.getEntity() instanceof ServerPlayer player)
            return CountryServer.canEdit(player) || source.getServer().isDedicatedServer() && source.hasPermission(2);
        return source.hasPermission(2);
    }

    public record View(boolean healthy, EvolutionPolicy policy) {}
    public static View snapshot(MinecraftServer server) {
        var saved = data(server, false);
        return new View(saved == null || saved.healthy(), saved == null || !saved.healthy()
                ? EvolutionPolicy.disabled() : saved.policy());
    }
    public static View edit(CommandSourceStack source, long expectedRevision,
                            EvolutionPolicy.Feature feature, boolean enabled) {
        if (!owner(source)) throw new IllegalStateException("Only the world owner or server administrator can change evolution settings");
        if (expectedRevision < 0) throw new IllegalArgumentException("Invalid expected revision");
        var saved = data(source.getServer(), true);
        saved.change(expectedRevision, feature, enabled);
        return snapshot(source.getServer());
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("hunterevolution").executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        for (var feature : EvolutionPolicy.Feature.values()) {
            String name = switch (feature) {
                case NPC_GROWTH -> "npcs"; case MONSTER_GROWTH -> "monsters"; case FACTIONS -> "factions";
                case SUPERNATURAL_COMBAT -> "combat"; case NPC_PARTIAL_AUTHORITY -> "partial_authority";
                case NPC_COMPLETE_AUTHORITY -> "complete_authority";
                case NPC_DIVINE_PROGRESSION -> "divine";
            };
            root.then(Commands.literal(name).requires(EvolutionPolicyServer::owner)
                    .then(Commands.literal("enable").executes(ctx -> change(ctx.getSource(), feature, true)))
                    .then(Commands.literal("disable").executes(ctx -> change(ctx.getSource(), feature, false))));
        }
        root.then(Commands.literal("divine_progress").requires(EvolutionPolicyServer::owner)
                .then(Commands.argument("hunter", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(ctx -> divineStatus(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx,"hunter")))));
        event.getDispatcher().register(root);
    }
    private static int divineStatus(CommandSourceStack source, String identity) {
        try {
            var hunter = java.util.UUID.fromString(identity);
            if (!hunter.toString().equals(identity)) throw new IllegalArgumentException("Use a canonical Hunter UUID");
            var server = source.getServer();
            var ledger = com.huntersandgates.equipment.ExceptionalCrystalLedger.get(server);
            if (!ledger.healthy()) throw new IllegalStateException("Exceptional discovery records need recovery.");
            var earned = ledger.divineProgress(hunter);
            source.sendSuccess(() -> Component.literal("Recorded NPC divine milestones: " + earned.stage()
                    + " | distinct eligible victories " + earned.victories()
                    + " | post-Ascension victories " + earned.postAscensionVictories()
                    + " | future earning " + state(npcDivineEnabled(server))
                    + " | native rank and combat permissions unchanged."), false);
            return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
    private static int status(CommandSourceStack source) {
        View view = snapshot(source.getServer());
        if (!view.healthy()) {
            source.sendFailure(Component.literal("Evolution settings need recovery; the saved record has been preserved.")); return 0;
        }
        var policy = view.policy();
        source.sendSuccess(() -> Component.literal("Evolution: NPC growth " + state(policy.npcGrowth())
                + ", monster growth " + state(policy.monsterGrowth()) + ", factions " + state(policy.factions())
                + ", supernatural combat " + state(policy.supernaturalCombat())
                + ", NPC Partial Authority " + state(policy.npcPartialAuthority())
                + ", NPC Complete Authority " + state(policy.npcPartialAuthority() && policy.npcCompleteAuthority())
                + ", NPC divine milestones " + state(policy.npcDivineProgression())
                + ". Offline progression is disabled."), false);
        return 1;
    }
    private static String state(boolean enabled) { return enabled ? "enabled" : "disabled"; }
    private static int change(CommandSourceStack source, EvolutionPolicy.Feature feature, boolean enabled) {
        try {
            var before = snapshot(source.getServer());
            if (!before.healthy()) return status(source);
            edit(source, before.policy().revision(), feature, enabled);
            return status(source);
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ACTIVE.remove(event.getServer()); }
}
