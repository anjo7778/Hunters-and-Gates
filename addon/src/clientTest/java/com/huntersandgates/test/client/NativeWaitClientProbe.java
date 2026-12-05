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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Read-only observations of real integrated-world wait requests; excluded from the shipped addon. */
public final class NativeWaitClientProbe {
    private static final int MAX_OBSERVATIONS = ManualWaitState.MAX_TICKS + 2;
    private final Map<UUID, Run> runs = new LinkedHashMap<>();
    private volatile Throwable failure;
    private String armed;
    private Path armedOutput;
    private Run observing;
    private long preGameTime;
    private int prePlayerTicks;
    private int completedPlayerTicks;
    private ServerPlayer completedPlayer;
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
        final Map<String, Object> initialActor;
        Map<String, Object> lastActor;
        Map<String, Object> initialActorFile;
        int nativeSleepingTicks;
        float observedHealthIncrease;
        Run(String label, ManualWaitState initial, CalendarPosition start, LivingTimeSettings settings, ServerPlayer player) {
            this.label = label; this.initial = initial; this.start = start; this.settings = settings;
            this.lastPosition = start;
            this.startPosition = player.position(); this.lastPlayerPosition = player.position();
            this.initialActor = actor(player); this.lastActor = initialActor;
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
    public void armActivity(ServerPlayer player, String label, Path output) {
        arm(player, label); armedOutput = output.resolve(label);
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
                run = new Run(armed, state, clock.position(), clock.settings(), initialPlayer);
                if (state.activity().kind() != ManualWaitActivity.Kind.WAIT) {
                    check(armedOutput != null, "Native activity evidence directory absent");
                    run.initialActorFile = savePlayer(initialPlayer, armedOutput, "initial_player.dat");
                }
                runs.put(state.id(), run); armed = null;
                armedOutput = null;
            }
            var player = server.getPlayerList().getPlayer(owner);
            check(player != null || shutdown(run.label), "Actual connected owner absent while observing a wait");
            preGameTime = level.getGameTime(); prePlayerTicks = player == null ? -1 : player.tickCount; prePosition = clock.position(); observing = run;
            completedPlayerTicks = 0; completedPlayer = null;
            check(server.tickRateManager().tickrate() == 20 && !server.tickRateManager().isFrozen(), "Native tick rate changed");
            var control = (NativeSprintControl) server.tickRateManager();
            long generation = control.hg$sprintGeneration();
            if (run.sprintGenerations.isEmpty() || run.sprintGenerations.getLast() != generation) run.sprintGenerations.add(generation);
        } catch (Throwable error) { failure = error; }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void playerTick(PlayerTickEvent.Post event) {
        if (observing == null || !(event.getEntity() instanceof ServerPlayer player) || !player.getUUID().equals(owner)) return;
        try {
            check(player.server.getPlayerList().getPlayer(owner) == player
                    && player.server.overworld().getGameTime() == preGameTime + 1, "Original player callback has another owner or native tick");
            completedPlayer = player;
            check(++completedPlayerTicks == 1, "Original full player tick was executed more than once");
        } catch (Throwable error) { failure = error; }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void after(ServerTickEvent.Post event) {
        var level = event.getServer().overworld();
        if (level == null || observing == null) return;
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
            boolean playerTick = completedPlayerTicks == 1 && completedPlayer != null && completedPlayer.tickCount == prePlayerTicks + 1;
            check(playerTick || shutdown(run.label) && player == null && completedPlayerTicks == 0 && !state.running(),
                    "Native player did not execute its ordinary tick");
            check(run.ticks.size() < MAX_OBSERVATIONS, "Wait observation capacity exceeded");
            run.ticks.add(level.getGameTime()); run.lastPosition = clock.position();
            if (playerTick) {
                run.playerTicks++; run.lastPlayerPosition = completedPlayer.position();
                float priorHealth = ((Number) run.lastActor.get("health")).floatValue();
                if (completedPlayer.getHealth() > priorHealth) run.observedHealthIncrease += completedPlayer.getHealth() - priorHealth;
                if (completedPlayer.isSleeping()) run.nativeSleepingTicks++;
                run.lastActor = actor(completedPlayer);
            }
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
        if (state.activity().kind() != ManualWaitActivity.Kind.WAIT) {
            value.put("activity", state.activity().kind().name()); value.put("bed", state.activity().bedPosition());
            value.put("health_target", state.activity().healthTarget()); value.put("native_food_healing", state.activity().nativeFoodHealing());
            value.put("initial_actor", run.initialActor); value.put("terminal_actor", run.lastActor);
            value.put("native_sleeping_ticks", run.nativeSleepingTicks); value.put("observed_health_increase", run.observedHealthIncrease);
            value.put("initial_actor_file", run.initialActorFile);
            value.put("saved_actor", actor(player));
            value.put("terminal_actor_file", savePlayer(player, output.resolve(label), "terminal_player.dat"));
        }
        return Map.copyOf(value);
    }

    /** Failure-only terminal reads and original saves, before the unchanged acceptance checks throw. */
    public void retainUnexpectedTerminal(ServerPlayer player,String label,ManualWaitState.Status expected,
                                         ManualWaitState.Reason reason,Path output) {
        check(player.server.isSameThread()&&label.matches("[a-z_]{1,48}"),"Bounded server-thread terminal observation required");
        var value=new LinkedHashMap<String,Object>();
        value.put("schema",1);value.put("status","unexpected_terminal_observation_only");
        value.put("label",label);value.put("expected_status",expected.name());value.put("expected_reason",reason.name());
        value.put("production_safety_callback_observed",false);
        value.put("scope","Current loaded entities at the later terminal read; no inference that this is the earlier production scan");
        var receipt=ManualWaitServer.status(player.server).state();
        value.put("actual_receipt",receipt==null?null:receipt.toString());
        try{value.put("current_safety_message",blocker(player));}
        catch(Exception error){value.put("current_safety_read_error",error.toString());}
        value.put("game_time",player.server.overworld().getGameTime());
        value.put("player",entityObservation(player));
        var targets=new ArrayList<Map<String,Object>>();int observed=0,active=0;boolean capacity=false;
        audit:for(var level:player.server.getAllLevels())for(var entity:level.getAllEntities()){
            if(observed==16_384){capacity=true;break audit;}observed++;
            if(entity instanceof net.minecraft.world.entity.Mob mob&&mob.isAlive()){
                var target=mob.getTarget();if(target==null)continue;active++;
                if(targets.size()<64)targets.add(Map.of("mob",entityObservation(mob),"target",entityObservation(target),
                        "target_is_still_current",mob.getTarget()==target));
            }
        }
        value.put("loaded_entities_inspected",observed);value.put("loaded_entity_capacity_reached",capacity);
        value.put("active_target_count",active);value.put("target_records_truncated",active>targets.size());
        value.put("targeted_mobs",targets);
        try{
            if(receipt!=null&&!receipt.running())value.put("actual_native_evidence",collect(player,label,receipt.status(),output));
        }catch(Exception error){value.put("native_evidence_read_error",error.toString());}
        try{
            Files.createDirectories(output);
            Files.writeString(output.resolve("unexpected-"+label+"-terminal.json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(value)+"\n",
                    java.nio.file.StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE);
        }catch(Exception error){throw new IllegalStateException("Cannot retain unexpected native terminal originals",error);}
    }

    private static Map<String,Object> entityObservation(net.minecraft.world.entity.Entity entity){
        var value=new LinkedHashMap<String,Object>();var point=entity.position();
        value.put("uuid",entity.getStringUUID());value.put("type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        value.put("class",entity.getClass().getName());value.put("dimension",entity.level().dimension().location().toString());
        value.put("position",List.of(point.x,point.y,point.z));value.put("entity_tick",entity.tickCount);
        value.put("alive",entity.isAlive());value.put("removed",entity.isRemoved());
        value.put("original_current_entity",entity.level() instanceof ServerLevel level&&level.getEntity(entity.getUUID())==entity);
        return value;
    }

    private static boolean shutdown(String label) { return label.equals("shutdown") || label.equals("rest_shutdown"); }
    private static Map<String, Object> actor(ServerPlayer player) {
        var food = player.getFoodData();
        return Map.of("health", player.getHealth(), "maximum_health", player.getMaxHealth(), "food", food.getFoodLevel(),
                "saturation", food.getSaturationLevel(), "exhaustion", food.getExhaustionLevel(),
                "sleeping", player.isSleeping(), "sleep_counter", player.getSleepTimer(),
                "bed", player.getSleepingPos().map(net.minecraft.core.BlockPos::asLong).orElse(0L),
                "game_time", player.serverLevel().getGameTime());
    }
    private static Map<String, Object> savePlayer(ServerPlayer player, Path output, String name) {
        try {
            player.server.getPlayerList().saveAll(); IOUtilities.waitUntilIOWorkerComplete();
            var file = player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getUUID() + ".dat");
            var nativeTag = NbtIo.readCompressed(file, NbtAccounter.create(8_388_608));
            check(Float.compare(nativeTag.getFloat("Health"), player.getHealth()) == 0
                    && nativeTag.getInt("foodLevel") == player.getFoodData().getFoodLevel()
                    && Float.compare(nativeTag.getFloat("foodSaturationLevel"), player.getFoodData().getSaturationLevel()) == 0
                    && Float.compare(nativeTag.getFloat("foodExhaustionLevel"), player.getFoodData().getExhaustionLevel()) == 0,
                    "Original player save differs from actual native health/food");
            Files.createDirectories(output); byte[] bytes = Files.readAllBytes(file); Files.write(output.resolve(name), bytes);
            return Map.of("filename", name, "sha256", HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), "bytes", bytes.length);
        } catch (Exception error) { throw new IllegalStateException("Cannot retain original native actor save", error); }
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
