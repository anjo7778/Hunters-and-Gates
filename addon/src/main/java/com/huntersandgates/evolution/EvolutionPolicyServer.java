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
    public static boolean npcSystemsEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_SYSTEMS); }
    public static boolean npcTalentsEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_TALENTS); }
    public static boolean npcDivineEvolutionEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION); }
    public static boolean playerPhysicalEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.PLAYER_PHYSICAL); }
    public static boolean npcLogisticsEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_LOGISTICS); }
    public static boolean npcResearchEnabled(MinecraftServer server) { return enabled(server, EvolutionPolicy.Feature.NPC_RESEARCH); }
    public record ScoutingView(boolean healthy, boolean adopted, boolean enabled, long revision) {}
    /** Reading the survey choice never creates settings or enrolls an actor. */
    public static ScoutingView scouting(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            return new ScoutingView(false, false, false, 0);
        var saved = data(server, false);
        if (saved == null) return new ScoutingView(true, false, false, 0);
        if (!saved.healthy()) return new ScoutingView(false, false, false, 0);
        return new ScoutingView(true, saved.scoutingConfigured(), saved.policy().npcScouting(), saved.policy().revision());
    }
    public record LogisticsView(boolean healthy, boolean adopted, boolean enabled, long revision) {}
    /** Never creates settings, enrolls actors or replays professional work. */
    public static LogisticsView logistics(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            return new LogisticsView(false, false, false, 0);
        var saved = data(server, false);
        if (saved == null) return new LogisticsView(true, false, false, 0);
        if (!saved.healthy()) return new LogisticsView(false, false, false, 0);
        return new LogisticsView(true, saved.logisticsConfigured(), saved.policy().npcLogistics(), saved.policy().revision());
    }
    public static boolean npcCompleteAuthorityEnabled(MinecraftServer server) {
        return npcPartialAuthorityEnabled(server) && enabled(server, EvolutionPolicy.Feature.NPC_COMPLETE_AUTHORITY);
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
        root.then(Commands.literal("physicalstatus").executes(ctx ->
                com.huntersandgates.progression.NativePlayerPhysicalRuntime.reportStatus(ctx.getSource())));
        for (var feature : EvolutionPolicy.Feature.values()) {
            String name = switch (feature) {
                case NPC_GROWTH -> "npcs"; case MONSTER_GROWTH -> "monsters"; case FACTIONS -> "factions";
                case SUPERNATURAL_COMBAT -> "combat"; case NPC_PARTIAL_AUTHORITY -> "partial_authority";
                case NPC_COMPLETE_AUTHORITY -> "complete_authority";
                case NPC_SYSTEMS -> "npc_systems";
                case NPC_TALENTS -> "npc_talents";
                case NPC_DIVINE_EVOLUTION -> "npc_divine";
                case PLAYER_PHYSICAL -> "player_physical";
                case NPC_LOGISTICS -> "npc_logistics";
                case NPC_SCOUTING -> "npc_scouting";
                case NPC_RESEARCH -> "npc_research";
            };
            root.then(Commands.literal(name).requires(EvolutionPolicyServer::owner)
                    .then(Commands.literal("enable").executes(ctx -> change(ctx.getSource(), feature, true)))
                    .then(Commands.literal("disable").executes(ctx -> change(ctx.getSource(), feature, false))));
        }
        root.then(Commands.literal("scoutingstatus").requires(EvolutionPolicyServer::owner)
                .then(Commands.argument("hunter", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(ctx -> scoutingStatus(ctx.getSource(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "hunter")))));
        root.then(Commands.literal("researchstatus").requires(EvolutionPolicyServer::owner)
                .then(Commands.argument("hunter", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(ctx -> researchStatus(ctx.getSource(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "hunter")))));
        event.getDispatcher().register(root);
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
                + ", rare NPC Systems " + state(policy.npcSystems())
                + ", NPC discipline talents " + state(policy.npcTalents())
                + ", earned Divine NPC qualification " + state(policy.npcDivineEvolution())
                + ", player physical continuation " + state(policy.playerPhysical())
                + ", local porter learning " + (logistics(source.getServer()).adopted()
                    ? policy.npcLogistics() ? "enabled for new local deliveries" : "paused; new work is consumed without XP"
                    : "not adopted")
                + ", Gate survey learning " + (scouting(source.getServer()).adopted()
                    ? policy.npcScouting() ? "enabled for first recorded local assessments" : "paused; new surveys are consumed without XP"
                    : "not adopted")
                + ", NPC Fire field research " + state(policy.npcResearch())
                + ". Use /hunterclock offline status for the separate offline policy."), false);
        return 1;
    }
    private static String state(boolean enabled) { return enabled ? "enabled" : "disabled"; }
    private static int scoutingStatus(CommandSourceStack source, String rawId) {
        if (!owner(source)) { source.sendFailure(Component.literal("Only the world owner or server administrator can inspect survey learning.")); return 0; }
        if (!net.neoforged.fml.ModList.get().isLoaded("hunter_society")) {
            source.sendFailure(Component.literal("Hunter Society is not installed.")); return 0;
        }
        try {
            var id = java.util.UUID.fromString(rawId);
            if (!id.toString().equals(rawId)) throw new IllegalArgumentException("Use the current native Hunter UUID.");
            String message = com.huntersandgates.society.NativeSocietyGrowthBridge.gateSurveyStatus(source.getServer(), id);
            source.sendSuccess(() -> Component.literal(message), false); return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
    private static int researchStatus(CommandSourceStack source, String rawId) {
        if (!owner(source)) { source.sendFailure(Component.literal("Only the world owner or server administrator can inspect NPC research.")); return 0; }
        if (!net.neoforged.fml.ModList.get().isLoaded("hunter_society") || !net.neoforged.fml.ModList.get().isLoaded("slrdungeons")) {
            source.sendFailure(Component.literal("NPC field research requires Hunter Society and SLR Dungeons.")); return 0;
        }
        try {
            var id = java.util.UUID.fromString(rawId);
            if (!id.toString().equals(rawId)) throw new IllegalArgumentException("Use the current native Hunter UUID.");
            String message = com.huntersandgates.society.research.NativeFireResearchEvidence.status(source.getServer(), id);
            source.sendSuccess(() -> Component.literal(message), false); return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage())); return 0;
        }
    }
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
