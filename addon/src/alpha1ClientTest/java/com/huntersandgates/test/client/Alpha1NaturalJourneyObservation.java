package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.release.Alpha1Profile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.CartenonProgressSavedData;
import net.solocraft.util.JobChangeQuestManager;

/** Optional read-only witness in the Alpha 1 client test source set only.
 * It never starts quests, changes actors/worlds, awards resources, completes a
 * milestone, or certifies that a changed balance was earned. It records native
 * state and actual lifecycle events for an independently reviewed survival run.
 * A state observation is not proof of the causal action that produced it. */
@EventBusSubscriber(modid = "huntersgates_client_test", value = Dist.CLIENT)
public final class Alpha1NaturalJourneyObservation {
    private static final Map<String, Trace> TRACES = new LinkedHashMap<>();
    private static final int MAX_EVENTS = 4_000;
    private Alpha1NaturalJourneyObservation() {}

    private static boolean enabled() {
        return Boolean.getBoolean("huntersgates.alpha1NaturalObservation")
                || Boolean.getBoolean("huntersgates.alpha1Client");
    }

    private static boolean eligible(ServerPlayer player) {
        return enabled() && Alpha1Profile.enabled() && !player.server.isDedicatedServer();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        String key = key(player);
        var trace = TRACES.computeIfAbsent(key, ignored -> new Trace(player));
        trace.sessions++;
        trace.server = player.server;
        trace.event(player, "native_player_login", Map.of("session", trace.sessions));
        trace.sample(player, true);
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)
                || player.tickCount % 20 != 0) return;
        var trace = TRACES.get(key(player));
        if (trace != null) trace.sample(player, false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trace = TRACES.get(key(player));
        if (trace == null) return;
        trace.sample(player, true);
        trace.event(player, "native_player_logout", Map.of("session", trace.sessions));
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var trace = TRACES.get(key(player));
        if (trace == null) return;
        trace.event(player, "native_player_respawn", Map.of());
        trace.sample(player, true);
        trace.write();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var trace = TRACES.get(key(player));
            if (trace != null) {
                trace.event(player, "native_player_death", Map.of("damage_type", event.getSource().getMsgId()));
                trace.write();
            }
        } else if (event.getSource().getEntity() instanceof ServerPlayer player) {
            var trace = TRACES.get(key(player));
            if (trace != null) {
                trace.event(player, "native_attributed_entity_death", Map.of(
                        "entity", event.getEntity().getType().toShortString(), "entity_uuid", event.getEntity().getUUID().toString(),
                        "damage_type", event.getSource().getMsgId(),
                        "limit", "Death attribution alone does not prove normal damage, gate completion or earned rewards"));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void command(CommandEvent event) {
        if (!enabled()) return;
        var source = event.getParseResults().getContext().getSource();
        var server = source.getServer();
        String command = event.getParseResults().getReader().getString().strip();
        String token = command.split("\\s+", 2)[0];
        String root = token.matches("[A-Za-z0-9_.:/-]{1,96}") ? token : "<unparsed>";
        for (var trace : TRACES.values()) if (trace.server == server) {
            // Root only: do not collect names, chat text, arguments or arbitrary commands.
            if (trace.commandRoots.size() < 128) trace.commandRoots.add(root);
            else trace.commandRoots.add("<further_roots_omitted>");
            trace.append(Map.of("kind", "command_observed", "root", root,
                    "canceled", event.isCanceled(), "limit", "Observed command requires review; execution success is not inferred"));
            trace.write();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stop(ServerStoppingEvent event) {
        for (var trace : TRACES.values()) if (trace.server == event.getServer()) {
            trace.append(Map.of("kind", "native_server_stopping", "session", trace.sessions));
            trace.write();
        }
    }

    /** An automated component must disclose its supplied setup before applying it.
     * This annotates only the evidence. It does not apply or authorize that setup. */
    public static void recordFixtureInput(ServerPlayer player, String description) {
        var trace = TRACES.get(key(player));
        if (trace == null) throw new IllegalStateException("No active Alpha 1 natural-state observation for this player");
        if (description == null || description.isBlank()) throw new IllegalArgumentException("A concrete fixture input must be named");
        String bounded = description.length() > 400 ? description.substring(0, 400) : description;
        trace.fixtureInputs.add(bounded);
        trace.event(player, "declared_component_fixture_input", Map.of("description", bounded));
        trace.write();
    }

    private static String key(ServerPlayer player) {
        return player.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize() + ":" + player.getUUID();
    }

    private static Map<String, Object> state(ServerPlayer player) {
        var nativeState = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null)
                .orElseThrow(() -> new IllegalStateException("Actual SLR capability missing during the survival observation"));
        var evaluation = player.getPersistentData().getCompound("PlayerPersisted").getCompound("slr_evaluation");
        var cartenon = CartenonProgressSavedData.get(player.server.overworld());
        var attempt = JobChangeQuestManager.activeAttemptId(player);
        var result = new LinkedHashMap<String, Object>();
        result.put("game_mode", player.gameMode.getGameModeForPlayer().getName());
        result.put("native_class", NativeHunterAccess.hunterClass(player).toString());
        result.put("native_rank", nativeState.HunterRank);
        result.put("initial_evaluation_complete", evaluation.getBoolean("InitialComplete"));
        result.put("initial_rewards_applied", evaluation.getBoolean("RewardsApplied"));
        result.put("native_system", nativeState.Player);
        result.put("native_level", nativeState.Level);
        result.put("native_xp", nativeState.Xp);
        result.put("native_gold", nativeState.golds);
        result.put("native_job", nativeState.JOB);
        result.put("native_vessel", VesselRegistry.of(player).map(vessel -> vessel.id().toString()).orElse(""));
        result.put("native_dungeoning", NativeHunterAccess.isInDungeon(player));
        result.put("native_dungeon_instance", player.getPersistentData().getString("slr_dungeon_instance"));
        result.put("cartenon_resolved", cartenon.isResolved(player.getUUID()));
        result.put("cartenon_accepted", cartenon.accepted(player.getUUID()));
        result.put("job_change_unlocked", JobChangeQuestManager.isUnlocked(player));
        result.put("job_change_attempt", attempt == null ? "" : attempt.toString());
        result.put("job_change_points", JobChangeQuestManager.advancementPoints(player));
        result.put("job_change_required_points", JobChangeQuestManager.requiredPoints(player));
        result.put("job_change_selection", JobChangeQuestManager.isSelectionPending(player));
        result.put("job_change_presentation", JobChangeQuestManager.isShadowPresentation(player));
        result.put("job_change_finished", JobChangeQuestManager.isFinished(player));
        result.put("inventory_sha256", digest(player.getInventory().save(new ListTag()).toString()));
        result.put("dimension", player.level().dimension().location().toString());
        return result;
    }

    private static String digest(String text) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static final class Trace {
        private final UUID playerId;
        private final String source = System.getProperty("huntersgates.alpha1Source", "unbound");
        private final String run = System.getProperty("huntersgates.alpha1Run", "manual");
        private final String created = Instant.now().toString();
        private final Path file;
        private final long seed;
        private final boolean initiallyUnawakened;
        private final String worldFingerprint;
        private final Map<String, Object> initial;
        private final List<Map<String, Object>> events = new ArrayList<>();
        private final Set<String> fixtureInputs = new LinkedHashSet<>(), commandRoots = new LinkedHashSet<>();
        private MinecraftServer server;
        private Map<String, Object> previous;
        private int sessions, droppedEvents;
        private long lastFlushTick = Long.MIN_VALUE;
        private boolean observedNonSurvival;

        Trace(ServerPlayer player) {
            playerId = player.getUUID(); server = player.server; seed = player.server.overworld().getSeed();
            initiallyUnawakened = !NativeHunterAccess.isAwakened(player) && !NativeHunterAccess.isSystemPlayer(player);
            worldFingerprint = digest(key(player)); initial = state(player); previous = initial;
            // Unique output is outside the save; never overwrite an earlier run or native player data.
            file = Minecraft.getInstance().gameDirectory.toPath().resolve("alpha1-natural-evidence")
                    .resolve("observation-" + UUID.randomUUID() + ".json");
        }

        void sample(ServerPlayer player, boolean force) {
            var next = state(player);
            if (!"survival".equals(next.get("game_mode"))) observedNonSurvival = true;
            if (!force && next.equals(previous)) return;
            event(player, "native_state_observed", next);
            previous = next;
            long tick = player.server.overworld().getGameTime();
            // Keep the observer from rewriting a growing evidence document every
            // changed player tick. Lifecycle events still flush immediately.
            if (force || lastFlushTick == Long.MIN_VALUE || tick - lastFlushTick >= 200) {
                write(); lastFlushTick = tick;
            }
        }

        void event(ServerPlayer player, String kind, Map<String, Object> details) {
            var value = new LinkedHashMap<String, Object>();
            value.put("kind", kind); value.put("session", sessions); value.put("game_tick", player.serverLevel().getGameTime());
            value.put("dimension", player.level().dimension().location().toString());
            value.put("position", List.of(player.getX(), player.getY(), player.getZ())); value.put("details", details);
            append(value);
        }

        void append(Map<String, Object> event) {
            if (events.size() == MAX_EVENTS) { droppedEvents++; return; }
            events.add(event);
        }

        void write() {
            var report = new LinkedHashMap<String, Object>();
            report.put("schema", 1); report.put("status", "observations_only_not_accepted");
            report.put("natural_survival_accepted", false); report.put("profile", "alpha1-awakening-v1");
            report.put("source", source); report.put("run", run); report.put("created_utc", created);
            report.put("player_uuid", playerId.toString()); report.put("world_path_and_player_sha256", worldFingerprint);
            report.put("seed", seed); report.put("same_process_login_sessions", sessions);
            report.put("initially_unawakened", initiallyUnawakened); report.put("fresh_world_proven", false);
            report.put("initial_native_state", initial); report.put("last_native_state", previous);
            report.put("declared_fixture_inputs", fixtureInputs); report.put("observed_command_roots", commandRoots);
            report.put("observed_non_survival", observedNonSurvival); report.put("dropped_events", droppedEvents);
            report.put("events", events);
            report.put("acceptance_still_required", List.of(
                    "Independently inspect fresh normal Survival world and all actual inputs; final state is insufficient",
                    "Native Gate entry, normal combat, boss/drop/quest reward and permitted return with causal evidence",
                    "Association, mission/guild choice, earned purchases and crafting through their original owners",
                    "Native Cartenon offer, Temple survival and accepted original System choice",
                    "Naturally earned level 40, actual Igris attempt and advancement kills, Shadow selection and finished presentation",
                    "Original Waystone discovery, travel guards, normal death/recovery and identical native identities after a whole-process reopen",
                    "Rendered controls, physical player input, Windows delivery and measured target-platform performance"));
            report.put("limits", "Read-only observations cannot distinguish every external grant from a real reward; fixture declarations and commands are disclosures, not a complete tamper detector. No pass receipt is produced.");
            try {
                Files.createDirectories(file.getParent());
                Path pending = file.resolveSibling(file.getFileName() + ".pending");
                Files.writeString(pending, new GsonBuilder().setPrettyPrinting().create().toJson(report), StandardCharsets.UTF_8);
                try { Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException unsupported) { Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING); }
            } catch (IOException failure) {
                throw new IllegalStateException("Could not preserve the read-only Alpha 1 journey evidence", failure);
            }
        }
    }
}
