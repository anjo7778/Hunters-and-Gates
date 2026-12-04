package com.huntersandgates.test.client;

import com.huntersandgates.evolution.time.*;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.tournament.TournamentService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Read-only observations of real integrated-world wait requests; excluded from the shipped addon. */
public final class NativeWaitClientProbe {
    private static final int MAX_OBSERVATIONS = ManualWaitState.MAX_TICKS + 2;
    private final Map<UUID, Run> runs = new LinkedHashMap<>();
    private volatile Throwable failure;
    private String armed;
    private Run observing;
    private long preGameTime;
    private int prePlayerTicks;
    private CalendarPosition prePosition;
    private UUID owner;

    private static final class Run {
        final String label;
        final ManualWaitState initial;
        final CalendarPosition start;
        final LivingTimeSettings settings;
        final List<Long> ticks = new ArrayList<>();
        final List<Long> sprintGenerations = new ArrayList<>();
        int playerTicks;
        int absentOwnerTerminalTicks;
        final Vec3 startPosition;
        Vec3 lastPlayerPosition;
        CalendarPosition lastPosition;
        Run(String label, ManualWaitState initial, CalendarPosition start, LivingTimeSettings settings, Vec3 playerPosition) {
            this.label = label; this.initial = initial; this.start = start; this.settings = settings;
            this.lastPosition = start;
            this.startPosition = playerPosition; this.lastPlayerPosition = playerPosition;
        }
    }

    public static boolean initializeOriginalOwners(ServerPlayer player) {
        var server = player.server;
        check(server.isSameThread() && !server.isDedicatedServer() && !server.isPublished(), "Actual private integrated server required");
        var nativeData = SocietyServices.nativeData(server);
        if (!nativeData.isWorldAgeInitialized()
                || !com.nexshey.huntersociety.guild.NpcGuildBootstrap.isComplete(server)) return false;
        SocietyServices.state(server);
        var carrier = (SocietyServicesCarrier) (Object) nativeData;
        check(carrier.hg$getQuarantinedServices() == null, "Native Society data is quarantined");
        check(CountryServer.data(server).healthy() && TournamentService.data(server).healthy(), "Native civic owners unavailable");
        return nativeData.isWorldAgeInitialized() && carrier.hg$getServices() != null && player.onGround();
    }

    public void untouched(ServerPlayer player) {
        owner = player.getUUID();
        var root = player.server.getWorldPath(LevelResource.ROOT);
        check(!LivingTimeServer.status(player.server).enabled(), "Fresh world unexpectedly adopted Living Time");
        check(ManualWaitServer.status(player.server).state() == null, "Fresh world unexpectedly has a wait receipt");
        check(!Files.exists(root.resolve("data/" + LivingTimeSavedData.NAME + ".dat"))
                && !Files.exists(root.resolve("data/" + ManualWaitSavedData.NAME + ".dat")), "Default inspection created opt-in files");
    }

    public boolean safe(ServerPlayer player) {
        rethrow();
        return (boolean) safety(player, "safe");
    }

    public String blocker(ServerPlayer player) { return (String) safety(player, "message"); }
    private static Object safety(ServerPlayer player, String field) {
        try {
            Class<?> type = Class.forName("com.huntersandgates.evolution.time.NativeWaitSafety");
            Class<?> baseline = Class.forName("com.huntersandgates.evolution.time.NativeWaitSafety$Baseline");
            var inspect = type.getDeclaredMethod("inspect", ServerPlayer.class, baseline); inspect.setAccessible(true);
            Object result = inspect.invoke(null, player, null);
            var read = result.getClass().getDeclaredMethod(field); read.setAccessible(true); return read.invoke(result);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot observe original native admission", error); }
    }

    public void arm(ServerPlayer player, String label) {
        rethrow();
        check(armed == null && observing == null, "Previous wait observation remains active");
        check(safe(player), blocker(player));
        owner = player.getUUID(); armed = label;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void before(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || owner == null) return;
        try {
            var server = level.getServer();
            var state = ManualWaitServer.status(server).state();
            observing = null;
            if (state == null || !state.running()) return;
            check(state.owner().equals(owner), "Unexpected wait owner");
            var clock = LivingTimeServer.status(server);
            check(clock.healthy() && clock.enabled() && !clock.paused(), "Native wait lost its clock");
            Run run = runs.get(state.id());
            if (run == null) {
                check(armed != null && state.reachedTicks() == 0 && state.startedGameTime() == level.getGameTime(),
                        "Did not observe the original zero-progress native request");
                var initialPlayer = server.getPlayerList().getPlayer(owner);
                check(initialPlayer != null, "Original request started without its connected owner");
                run = new Run(armed, state, clock.position(), clock.settings(), initialPlayer.position());
                runs.put(state.id(), run); armed = null;
            }
            var player = server.getPlayerList().getPlayer(owner);
            check(player != null || run.label.equals("shutdown"), "Actual connected owner absent while observing a wait");
            preGameTime = level.getGameTime(); prePlayerTicks = player == null ? -1 : player.tickCount; prePosition = clock.position(); observing = run;
            check(server.tickRateManager().tickrate() == 20 && !server.tickRateManager().isFrozen(), "Native tick rate changed");
            var control = (NativeSprintControl) server.tickRateManager();
            long generation = control.hg$sprintGeneration();
            if (run.sprintGenerations.isEmpty() || run.sprintGenerations.getLast() != generation) run.sprintGenerations.add(generation);
        } catch (Throwable error) { failure = error; }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || observing == null) return;
        try {
            Run run = observing;
            var state = ManualWaitServer.status(level.getServer()).state();
            var clock = LivingTimeServer.status(level.getServer());
            var player = level.getServer().getPlayerList().getPlayer(owner);
            check(state != null && state.id().equals(run.initial.id()), "Original wait identity changed during native tick");
            check(level.getGameTime() == preGameTime + 1 && state.lastGameTime() == level.getGameTime(), "Native elapsed tick was skipped or duplicated");
            check(clock.position().equals(prePosition.advance(1, run.settings)), "Living Time did not observe exactly one native tick");
            check(clock.position().equals(run.start.advance(state.reachedTicks(), run.settings)), "Calendar diverged from original wait receipt");
            check(level.getDayTime() == clock.position().nativeDayTime()
                    && Float.floatToIntBits(level.getDayTimeFraction()) == Float.floatToIntBits(clock.position().nativeFraction()), "Original solar metadata diverged");
            boolean playerTick = player != null && player.tickCount == prePlayerTicks + 1;
            check(playerTick || run.label.equals("shutdown") && player == null && !state.running(),
                    "Native player did not execute its ordinary tick");
            check(run.ticks.size() < MAX_OBSERVATIONS, "Wait observation capacity exceeded");
            run.ticks.add(level.getGameTime()); run.lastPosition = clock.position();
            if (playerTick) { run.playerTicks++; run.lastPlayerPosition = player.position(); }
            else { run.absentOwnerTerminalTicks++; check(run.absentOwnerTerminalTicks == 1, "Multiple absent-owner world ticks"); }
            check(run.ticks.size() == state.reachedTicks(), "Receipt does not conserve actual observed native ticks");
        } catch (Throwable error) { failure = error; }
        finally { observing = null; }
    }

    public boolean running(ServerPlayer player, String label) {
        rethrow(); var state = ManualWaitServer.status(player.server).state();
        return state != null && state.running() && runs.containsKey(state.id()) && runs.get(state.id()).label.equals(label)
                && state.reachedTicks() >= 20;
    }

    public boolean ended(ServerPlayer player, String label) {
        rethrow(); var state = ManualWaitServer.status(player.server).state();
        return state != null && !state.running() && runs.containsKey(state.id()) && runs.get(state.id()).label.equals(label)
                && !player.server.tickRateManager().isSprinting();
    }

    public Map<String, Object> collect(ServerPlayer player, String label, ManualWaitState.Status expected, Path output) {
        rethrow(); var state = ManualWaitServer.status(player.server).state();
        check(state != null && state.status() == expected && runs.containsKey(state.id()), "Unexpected native wait terminal: " + state);
        Run run = runs.get(state.id());
        check(run.label.equals(label), "Wrong native wait evidence label");
        check(state.reachedTicks() == run.ticks.size() && !player.server.tickRateManager().isSprinting(), "Native wait leaked a sprint or lost ticks");
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("label", label); value.put("id", state.id().toString()); value.put("owner", state.owner().toString());
        value.put("epoch", state.calendarEpoch().toString()); value.put("settings_revision", state.settingsRevision());
        value.put("started_game_time", state.startedGameTime()); value.put("requested_ticks", state.requestedTicks());
        value.put("reached_ticks", state.reachedTicks()); value.put("status", state.status().name()); value.put("reason", state.reason().name());
        value.put("native_ticks", List.copyOf(run.ticks)); value.put("ordinary_player_ticks", run.playerTicks);
        value.put("absent_owner_terminal_ticks", run.absentOwnerTerminalTicks);
        value.put("start_player_position", List.of(run.startPosition.x, run.startPosition.y, run.startPosition.z));
        value.put("last_player_position", List.of(run.lastPlayerPosition.x, run.lastPlayerPosition.y, run.lastPlayerPosition.z));
        value.put("sprint_generations", List.copyOf(run.sprintGenerations)); value.put("native_tick_rate", player.server.tickRateManager().tickrate());
        value.put("start_position", position(run.start)); value.put("last_position", position(run.lastPosition));
        value.put("original_files", saveAndCopy(player, output.resolve(label)));
        return Map.copyOf(value);
    }

    public static Map<String, Object> saveAndCopy(ServerPlayer player, Path output) {
        try {
            player.server.getPlayerList().saveAll();
            check(player.server.saveAllChunks(false, true, true), "Original native save did not complete");
            IOUtilities.waitUntilIOWorkerComplete();
            var root = player.server.getWorldPath(LevelResource.ROOT);
            var state = ManualWaitServer.status(player.server).state();
            var actualWait = NbtIo.readCompressed(root.resolve("data/" + ManualWaitSavedData.NAME + ".dat"), NbtAccounter.create(1_048_576));
            check(state.equals(ManualWaitSavedData.load(actualWait.getCompound("data"), player.registryAccess()).state()), "Original disk receipt differs from live owner");
            var actualClock = NbtIo.readCompressed(root.resolve("data/" + LivingTimeSavedData.NAME + ".dat"), NbtAccounter.create(1_048_576));
            var stored = LivingTimeSavedData.load(actualClock.getCompound("data"), player.registryAccess()).state();
            check(stored.position().equals(LivingTimeServer.status(player.server).position()) && stored.lastGameTime() == player.serverLevel().getGameTime(),
                    "Original disk calendar differs from actual native world");
            Files.createDirectories(output);
            var evidence = new LinkedHashMap<String, Object>();
            for (String name : List.of("level.dat", "data/" + ManualWaitSavedData.NAME + ".dat", "data/" + LivingTimeSavedData.NAME + ".dat")) {
                byte[] bytes = Files.readAllBytes(root.resolve(name)); String filename = Path.of(name).getFileName().toString();
                Files.write(output.resolve(filename), bytes);
                evidence.put(filename, Map.of("sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), "bytes", bytes.length));
            }
            return Map.copyOf(evidence);
        } catch (Exception error) { throw new IllegalStateException("Cannot retain original native wait files", error); }
    }

    public static Map<String, Object> position(CalendarPosition point) {
        return Map.of("solar_day", point.solarDay(), "phase", point.phase().name(), "numerator", point.numerator().toString(),
                "denominator", point.denominator().toString(), "native_day_time", point.nativeDayTime());
    }
    public void rethrow() { if (failure != null) throw new IllegalStateException("Actual native wait observation failed", failure); }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
