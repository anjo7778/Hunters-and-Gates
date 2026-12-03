package com.huntersandgates.test.client;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkSavedData;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;

/** Observes the production road plan through a real city's creation and save/reopen. */
public final class NativeRoadNetworkClientProbe {
    private static final RoadNetworkPlan.SiteKey FROM = new RoadNetworkPlan.SiteKey(0, 0);
    private static final RoadNetworkPlan.SiteKey TO = new RoadNetworkPlan.SiteKey(0, 1);
    private volatile Map<String, Object> evidence = Map.of();
    private RoadNetworkPlan initialPlan;
    private RoadNetworkSavedData initialCheckpoint;
    private Object initialSnapshot, initialRoute;
    private CompoundTag initialSavedTag;
    private volatile String fingerprint = "";
    private volatile int commandCount;
    private int loadCount;
    private double previousChatHeight;

    public Map<String, Object> evidence() { return evidence; }
    public String fingerprint() { return fingerprint; }
    public int commandCount() { return commandCount; }

    /** Called from the existing LOWEST level-load observer, before native spawn preparation. */
    public void loaded(ServerLevel level, boolean reopening) {
        require(level.getServer().isSameThread() && level.dimension().equals(Level.OVERWORLD),
                "Road publication must be observed on the actual Overworld's server thread");
        RoadNetworkPlan plan = RoadNetworkServer.planFor(level).orElseThrow(
                () -> new IllegalStateException("The automatic road graph was absent at level load"));
        RoadNetworkSavedData saved = RoadNetworkServer.checkpointFor(level).orElseThrow();
        var diagnostics = RoadNetworkServer.diagnosticsFor(level).orElseThrow();
        require(saved.healthy() && saved.schema() == 1 && saved.origin().toString().equals("NEW_CITY_WORLD"),
                "A fresh opted-in city world must retain its genuine road checkpoint origin");
        var snapshot = plan.snapshot();
        require(saved.snapshot().equals(snapshot)
                        && snapshot.geometryFingerprint().equals(WorldCityServer.planFor(level).orElseThrow().fingerprint())
                        && snapshot.terrainFingerprint().equals(WorldCityServer.terrainFor(level).orElseThrow().fingerprint()),
                "Road publication must bind the actual saved city geometry and frozen terrain decisions");
        var route = plan.plannedRoute(FROM, TO).orElseThrow(
                () -> new IllegalStateException("The actual admitted capital and regional city lack a planned path"));
        require(!route.edgeIds().isEmpty() && route.nodeIds().size() == route.edgeIds().size() + 1
                        && route.distanceBlocks() > 0 && plan.operationalRoute(FROM, TO).isEmpty()
                        && snapshot.edges().stream().allMatch(edge -> edge.state() == RoadNetworkPlan.CorridorState.UNSURVEYED),
                "A city-to-city topology proof requires an actual nonempty graph path");
        loadCount++;
        if (!reopening) {
            require(loadCount == 1 && !((ServerLevelData) level.getLevelData()).isInitialized()
                            && diagnostics.createdDuringLoad() && diagnostics.newCityWorld() && saved.isDirty(),
                    "The first road plan must be automatically published in the genuine new-world startup window");
            initialPlan = plan; initialCheckpoint = saved; initialSnapshot = snapshot; initialRoute = route;
            initialSavedTag = saved.save(new CompoundTag(), level.registryAccess()).copy();
            fingerprint = snapshot.fingerprint();
            put("schema", 1); put("scope", "planned_graph_only");
            put("physical_connectivity", "not_tested"); put("vehicle_driveability", "not_tested");
            put("initial", checkpoint(saved, snapshot));
            put("initial_route", route);
            put("initial_publication", Map.of("before_spawn", true, "new_city_world", true,
                    "created_during_load", true, "anchor_samples", diagnostics.anchorSamples()));
            put("from", FROM); put("to", TO);
        } else {
            require(loadCount == 2 && ((ServerLevelData) level.getLevelData()).isInitialized()
                            && !diagnostics.createdDuringLoad() && diagnostics.newCityWorld()
                            && diagnostics.anchorSamples() == 0 && !saved.isDirty(),
                    "Reopening must restore the original road checkpoint without resampling or dirtying it");
            require(plan != initialPlan && saved != initialCheckpoint
                            && initialSnapshot.equals(snapshot) && initialRoute.equals(route)
                            && initialSavedTag.equals(saved.save(new CompoundTag(), level.registryAccess())),
                    "The real reopen must load new objects with exactly the original graph, route and saved checkpoint");
            put("reopened", checkpoint(saved, snapshot)); put("reopened_route", route);
            put("reopen_publication", Map.of("before_spawn", true, "new_city_world", true,
                    "created_during_load", false, "anchor_samples", 0));
            put("new_runtime_objects", true); put("checkpoint_unchanged", true);
        }
        put("load_events", loadCount);
        put("operational_route_available", false);
    }

    public void beforeSave(ServerPlayer player) {
        require(loadCount == 1 && player.server.getPlayerList().getPlayer(player.getUUID()) == player,
                "Road commands require the real connected player in the first city session");
        var level = player.serverLevel();
        require(RoadNetworkServer.planFor(level).orElseThrow() == initialPlan
                        && initialSnapshot.equals(initialPlan.snapshot()),
                "No command or test fixture may replace the road graph published before spawn");
        command(player, "status");
        command(player, "route 0 0 0 1");
        require(initialSavedTag.equals(initialCheckpoint.save(new CompoundTag(), level.registryAccess())),
                "Read-only road status and route commands changed the saved plan");
        put("command_permission_level", 0); put("command_count", commandCount);
        put("commands", List.of("hunterroads status", "hunterroads route 0 0 0 1"));
        put("command_results", List.of(1, 1)); put("read_only_commands", true);
    }

    public void afterReconnect(ServerPlayer player) {
        require(loadCount == 2 && player.server.getPlayerList().getPlayer(player.getUUID()) == player,
                "The road probe must reconnect the real player after its second observed world load");
        var plan = RoadNetworkServer.planFor(player.serverLevel()).orElseThrow();
        require(initialSnapshot.equals(plan.snapshot())
                        && initialRoute.equals(plan.plannedRoute(FROM, TO).orElseThrow())
                        && evidence.containsKey("reopened"),
                "The restored pre-spawn plan and exact route must remain available after the client rejoins");
        put("save_rejoin_verified", true);
    }

    public void prepareClientStatus() {
        Minecraft client = Minecraft.getInstance();
        previousChatHeight = client.options.chatHeightUnfocused().get();
        client.options.chatHeightUnfocused().set(1d);
        client.gui.getChat().clearMessages(false);
        client.gui.getChat().rescaleChat();
    }

    public void restoreClientStatus() {
        Minecraft client = Minecraft.getInstance();
        client.options.chatHeightUnfocused().set(previousChatHeight);
        client.gui.getChat().rescaleChat();
    }

    /** Observe actual command feedback delivered to the connected client, without inserting messages. */
    public boolean clientStatusVisible() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || fingerprint.isEmpty() || commandCount != 2) return false;
        try {
            Field field = ChatComponent.class.getDeclaredField("allMessages");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<GuiMessage> messages = (List<GuiMessage>) field.get(client.gui.getChat());
            List<String> text = messages.stream().limit(16).map(message -> message.content().getString()).toList();
            boolean status = text.stream().anyMatch(line -> line.startsWith("Road plan " + fingerprint.substring(0, 12) + ": "));
            boolean route = text.stream().anyMatch(line -> line.startsWith("Planned route 0:0 -> 0:1: "));
            boolean pending = text.contains("Connections are planned. Road construction and vehicle travel are pending.")
                    && text.contains("Terrain surveys, road construction and vehicle travel are pending.");
            if (!status || !route || !pending) return false;
            put("status_feedback_received", true); put("route_feedback_received", true);
            put("pending_construction_feedback_received", true);
            put("received_feedback", text.stream().filter(line -> line.startsWith("Road plan ")
                    || line.startsWith("Planned route ") || line.equals("Connections are planned. Road construction and vehicle travel are pending.")
                    || line.equals("Terrain surveys, road construction and vehicle travel are pending.")).toList());
            return true;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot observe the connected client's actual road command feedback", error);
        }
    }

    private static Map<String, Object> checkpoint(RoadNetworkSavedData saved, Object snapshot) {
        return Map.of("schema", saved.schema(), "origin", saved.origin().toString(),
                "native_street_fingerprint", saved.nativeStreetFingerprint(), "graph", snapshot);
    }

    private void command(ServerPlayer player, String arguments) {
        var source = player.createCommandSourceStack().withPermission(0);
        require(source.getEntity() == player && !source.hasPermission(1),
                "Road inspection must work for the actual player at permission level zero");
        var inventory = player.getInventory().save(new ListTag()).copy();
        var position = player.position(); var dimension = player.level().dimension();
        try {
            int result = player.server.getCommands().getDispatcher().execute("hunterroads " + arguments, source);
            require(result == 1, "The production road command failed: /hunterroads " + arguments);
        } catch (CommandSyntaxException error) {
            throw new IllegalStateException("The actual Brigadier command rejected /hunterroads " + arguments, error);
        }
        require(position.equals(player.position()) && dimension.equals(player.level().dimension())
                        && inventory.equals(player.getInventory().save(new ListTag())),
                "Road inspection must not move the player or change their inventory");
        commandCount++;
    }

    private synchronized void put(String key, Object value) {
        Map<String, Object> updated = new LinkedHashMap<>(evidence);
        updated.put(key, value); evidence = Map.copyOf(updated);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
