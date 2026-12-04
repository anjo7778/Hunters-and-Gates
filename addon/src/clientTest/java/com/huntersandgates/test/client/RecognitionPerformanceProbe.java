package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.recognition.BoundedRecognitionCandidates;
import com.huntersandgates.society.recognition.PublicRecognitionRules;
import com.huntersandgates.society.recognition.PublicRecognitionService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.entity.HunterEntity;

/** Development-only elapsed dispatcher measurements in the actual integrated server. */
public final class RecognitionPerformanceProbe {
    public static final List<Integer> CROWD_SIZES = List.of(16, 128);
    public static final int WARMUP_PASSES = 8;
    public static final int MEASURED_PASSES = 32;
    public static final double P95_LIMIT_MS = 50.0;
    public static final double MAX_LIMIT_MS = 250.0;
    public static final String SCOPE = "Warm-cache real integrated-server recognition dispatch; concealed canonical observers exercise full rejected pages. Fixture setup/anchoring and read-only spatial/cursor audits are excluded. Timings include host scheduling/GC effects and establish neither frame rate nor arbitrary-world capacity.";

    private final NativeRecognitionClientProbe fixture;
    private final Consumer<ServerTickEvent.Post> listener = this::serverTick;
    private volatile Session active;
    private volatile RuntimeException failure;
    private volatile Map<String, Object> receipt = Map.of();
    private boolean registered;
    private boolean started;

    private record Body(NativeRecognitionClientProbe.Observer observer, HunterEntity entity,
                        SocietyHunterProfile profile, Vec3 position) {}
    private record Cursor(long lastTick, UUID previous) {}
    private record Page(int spatialCount, int retained, List<UUID> ids) {}

    private static final class Workload {
        final int size;
        final Vec3 origin;
        final List<Body> bodies = new ArrayList<>();
        final List<Map<String, Object>> samples = new ArrayList<>();
        final Set<UUID> measuredCandidates = new HashSet<>();
        final long globalCheckpoint;
        List<UUID> orderedIds = List.of();
        long heapBefore;
        long firstTick = -1;
        long lastTick = -1;
        long lastContinuityTick = -1;
        int passes;
        int maxRetained;
        int continuityChecks;
        Workload(int size, Vec3 origin, long checkpoint) {
            this.size = size;
            this.origin = origin;
            this.globalCheckpoint = checkpoint;
        }
    }

    private static final class Session {
        final MinecraftServer server;
        final ServerLevel level;
        final UUID playerId;
        final long startedTick;
        final Map<String, Object> results = new LinkedHashMap<>();
        int caseIndex;
        Workload work;
        Session(ServerPlayer player) {
            server = player.server;
            level = player.serverLevel();
            playerId = player.getUUID();
            startedTick = server.overworld().getGameTime();
        }
    }

    public RecognitionPerformanceProbe(NativeRecognitionClientProbe fixture) {
        this.fixture = Objects.requireNonNull(fixture);
    }

    /** Owner authority and enablement must already have been established by the real client flow. */
    public void begin(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        require(!started && active == null, "Recognition timing must run once in this disposable client fixture");
        require(CountryServer.canEdit(player), "Recognition timing requires the actual integrated-world owner");
        require(SocietyServices.state(player.server) != null
                        && SocietyServices.state(player.server).life().publicRecognitionEnabled(),
                "The real owner must enable recognition before measurement");
        started = true;
        Session session = new Session(player);
        active = session;
        try {
            prepareCase(player, session);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Post.class, listener);
            registered = true;
            publish(session, "running", null);
        } catch (RuntimeException | AssertionError error) {
            fail(player, session, error);
            throw failure;
        }
    }

    /** The driver polls completion; only the server event listener executes measured scans. */
    public boolean poll(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        if (failure != null) throw failure;
        require(started, "Recognition timing has not begun");
        Session session = active;
        if (session != null) require(session.server == player.server && session.playerId.equals(player.getUUID()),
                "Recognition timing owner/server changed before completion");
        return session == null && "pass".equals(receipt.get("status"));
    }

    public boolean active() { return active != null; }
    public Map<String, Object> evidence() { return receipt; }

    public void cleanup(ServerPlayer player) {
        CountryServer.requireThread(player.server);
        Session session = active;
        if (session != null) {
            fail(player, session, new IllegalStateException("Recognition timing was interrupted before both cases completed"));
        }
        unregister();
    }

    private void serverTick(ServerTickEvent.Post event) {
        Session session = active;
        if (session == null || event.getServer() != session.server) return;
        ServerPlayer player = session.server.getPlayerList().getPlayer(session.playerId);
        if (player == null) {
            failure = new IllegalStateException("Measured recognition owner disconnected");
            publish(session, "fail", failure.getMessage());
            unregister();
            return;
        }
        try {
            long now = session.server.overworld().getGameTime();
            require(now >= session.startedTick && now - session.startedTick <= 6_000,
                    "Recognition measurement exceeded its bounded natural-tick window");
            auditContinuity(player, session, now);
            if (now % PublicRecognitionService.SCAN_INTERVAL_TICKS != 0) return;
            var state = SocietyServices.state(session.server);
            require(state != null && state.life().publicRecognitionEnabled(), "Recognition policy changed during timing");
            long checkpoint = state.life().lastPublicRecognitionTick();
            // Honor an existing checkpoint by waiting for natural time; never reset it for a sample.
            if (checkpoint >= 0 && (now < checkpoint
                    || now - checkpoint < LifeState.GLOBAL_RECOGNITION_COOLDOWN_TICKS)) return;
            sample(player, session, now);
        } catch (RuntimeException | AssertionError error) {
            fail(player, session, error);
        }
    }

    /** Check the same entity objects on every server tick, including ticks between measured scans. */
    private static void auditContinuity(ServerPlayer player, Session session, long now) {
        Workload work = session.work;
        require(player.serverLevel() == session.level && (work.lastContinuityTick < 0
                        || now == work.lastContinuityTick + 1),
                "Continuity observations must cover consecutive natural server ticks in one level");
        for (Body body : work.bodies) {
            require(session.level.getEntity(body.observer().entityId()) == body.entity()
                            && body.entity().isAlive() && !body.entity().isRemoved(),
                    "The real crowd must remain loaded between recognition passes");
        }
        work.lastContinuityTick = now;
        work.continuityChecks++;
    }

    private void prepareCase(ServerPlayer player, Session session) {
        int size = CROWD_SIZES.get(session.caseIndex);
        var state = SocietyServices.state(session.server);
        require(state != null, "Recognition society data must remain readable");
        Workload work = new Workload(size, player.position(), state.life().lastPublicRecognitionTick());
        session.work = work;
        List<Vec3> positions = positions(work.origin, size);
        for (int index = 0; index < size; index++) {
            var observer = fixture.spawnObserver(player, "Recognition timing " + size + " #" + (index + 1),
                    positions.get(index), true);
            var entity = player.serverLevel().getEntity(observer.entityId());
            var profile = SocietyServices.nativeData(session.server).getHunterProfile(observer.profileId());
            require(entity instanceof HunterEntity && profile != null, "Timing fixture must own a real native body and profile");
            work.bodies.add(new Body(observer, (HunterEntity) entity, profile, positions.get(index)));
        }
        work.orderedIds = work.bodies.stream().map(body -> body.observer().entityId()).sorted().toList();
        require(new HashSet<>(work.orderedIds).size() == size, "Timing fixture identities must be distinct");
        auditBodies(player, session, work);
        work.heapBefore = usedMemory();
    }

    private void sample(ServerPlayer player, Session session, long now) {
        Workload work = session.work;
        require(player.serverLevel() == session.level && player.distanceToSqr(work.origin) < 0.0001,
                "Timing requires the same stationary integrated owner and level");
        require(session.server.getPlayerList().getPlayers().size() == 1
                        && session.server.getPlayerList().getPlayer(session.playerId) == player,
                "Timing must use the real single-player login list");
        require(player.isAlive() && !player.isRemoved() && !player.isSpectator() && !player.isInvisible()
                        && !player.isSleeping() && player.hurtTime == 0
                        && !(player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < 100)
                        && !(player.getLastHurtMob() != null && player.tickCount - player.getLastHurtMobTimestamp() < 100),
                "Timing owner must satisfy actual recognition availability");
        var state = SocietyServices.state(session.server);
        require(state != null && state.civic().publicProfile(session.playerId).flatMap(PublicRecognitionRules::reason).isPresent(),
                "Timing owner needs an actual qualifying disclosed achievement");
        auditBodies(player, session, work);
        Cursor before = cursor(session.server, player);
        require(before.lastTick() < now, "The production dispatcher already consumed this boundary before the timing listener");
        Page page = auditPage(player, work, before.previous());
        require(state.life().lastPublicRecognitionTick() == work.globalCheckpoint,
                "A greeting changed the global checkpoint before a timing pass");
        var data = SocietyServices.nativeData(session.server);

        long startedNanos = System.nanoTime();
        PublicRecognitionService.advance(session.server, data, state);
        long elapsedNanos = System.nanoTime() - startedNanos;

        Cursor after = cursor(session.server, player);
        require(elapsedNanos >= 0 && after.lastTick() == now
                        && page.ids().getLast().equals(after.previous()),
                "The measured production dispatcher must consume exactly the expected circular page");
        require(state.life().lastPublicRecognitionTick() == work.globalCheckpoint && recognitionMemories(work) == 0,
                "Concealed timing observers must not create a greeting checkpoint or recognition memory");
        require(work.lastTick < 0 || now - work.lastTick == PublicRecognitionService.SCAN_INTERVAL_TICKS,
                "Measured recognition passes must remain on consecutive natural scan boundaries");
        if (work.firstTick < 0) work.firstTick = now;
        work.lastTick = now;
        work.maxRetained = Math.max(work.maxRetained, page.retained());
        if (work.passes >= WARMUP_PASSES) {
            var observation = new LinkedHashMap<String, Object>();
            observation.put("game_tick", now);
            observation.put("elapsed_ns", elapsedNanos);
            observation.put("cursor_before", before.previous() == null ? "" : before.previous().toString());
            observation.put("cursor_after", after.previous().toString());
            observation.put("spatial_candidates", page.spatialCount());
            observation.put("selector_retained", page.retained());
            work.samples.add(Map.copyOf(observation));
            work.measuredCandidates.addAll(page.ids());
        }
        work.passes++;
        if (work.passes == WARMUP_PASSES + MEASURED_PASSES) finishCase(player, session, work);
    }

    /** Fixture preparation and these audits are deliberately outside the dispatcher timer. */
    private static void auditBodies(ServerPlayer player, Session session, Workload work) {
        var data = SocietyServices.nativeData(session.server);
        var state = SocietyServices.state(session.server);
        require(state != null, "Timing services must remain readable");
        for (Body owned : work.bodies) {
            HunterEntity body = owned.entity();
            SocietyHunterProfile profile = owned.profile();
            require(player.serverLevel().getEntity(owned.observer().entityId()) == body
                            && data.getHunterProfile(owned.observer().profileId()) == profile
                            && body.isAlive() && !body.isRemoved()
                            && profile.presenceEntityId != null && profile.presenceEntityId.equals(body.getUUID())
                            && HunterPresenceManager.profileFor(data, body) == profile
                            && HunterPresenceManager.isSocietyCombatant(body),
                    "Every timed Hunter must remain the same loaded canonical native body");
            // Keep the owned benchmark layout fixed; no body is replaced between passes.
            body.setPos(owned.position());
            body.setDeltaMovement(Vec3.ZERO);
            require(body.isNoAi() && body.isNoGravity() && !body.isInvisible() && !body.isSleeping()
                            && body.getTarget() == null && body.hurtTime == 0
                            && profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested
                            && profile.injuryDaysRemaining == 0
                            && (profile.operationalState == null || profile.operationalState == HunterOperationalState.IDLE)
                            && body.hasLineOfSight(player) && player.hasLineOfSight(body),
                    "Timing observers must reach the disclosure gate without an earlier physical/availability rejection");
            var registration = state.civic().registration(profile.hunterId);
            require(registration != null && registration.concealed()
                            && state.civic().publicProfile(profile.hunterId).isEmpty()
                            && state.life().person(profile.hunterId) != null,
                    "The full-page timing rejection must come from real concealed civic records");
        }
        require(recognitionMemories(work) == 0, "Timing fixtures must have no recognition memories");
    }

    private static Page auditPage(ServerPlayer player, Workload work, UUID previous) {
        var selector = new BoundedRecognitionCandidates<HunterEntity>(previous, PublicRecognitionService.MAX_CANDIDATES);
        Set<UUID> visited = new HashSet<>();
        int[] counts = new int[2];
        player.serverLevel().getEntities().get(EntityTypeTest.forClass(HunterEntity.class),
                player.getBoundingBox().inflate(PublicRecognitionService.RECOGNITION_DISTANCE), body -> {
                    counts[0]++;
                    require(visited.add(body.getUUID()), "Spatial timing audit found a duplicate native body");
                    selector.offer(body.getUUID(), body);
                    counts[1] = Math.max(counts[1], selector.size());
                    return AbortableIterationConsumer.Continuation.CONTINUE;
                });
        require(counts[0] == work.size && visited.equals(Set.copyOf(work.orderedIds)),
                "The timed spatial volume must contain exactly the fixed benchmark crowd, excluding the primary witness");
        Comparator<UUID> order = (first, second) -> {
            if (previous != null) {
                boolean firstAfter = first.compareTo(previous) > 0;
                boolean secondAfter = second.compareTo(previous) > 0;
                if (firstAfter != secondAfter) return firstAfter ? -1 : 1;
            }
            return first.compareTo(second);
        };
        List<UUID> expected = work.orderedIds.stream().sorted(order).limit(PublicRecognitionService.MAX_CANDIDATES).toList();
        List<UUID> actual = selector.candidates().stream().map(BoundedRecognitionCandidates.Candidate::id).toList();
        require(counts[1] == PublicRecognitionService.MAX_CANDIDATES && actual.equals(expected),
                "The production selector must retain the expected bounded circular page");
        return new Page(counts[0], counts[1], expected);
    }

    private void finishCase(ServerPlayer player, Session session, Workload work) {
        require(work.samples.size() == MEASURED_PASSES && work.measuredCandidates.equals(Set.copyOf(work.orderedIds)),
                "Every continuous crowd identity must receive a measured turn");
        require(work.continuityChecks >= (WARMUP_PASSES + MEASURED_PASSES - 1)
                        * PublicRecognitionService.SCAN_INTERVAL_TICKS + 1,
                "Crowd continuity must be observed throughout all warm-up and measured passes");
        List<Double> times = work.samples.stream().map(sample -> ((Number) sample.get("elapsed_ns")).doubleValue() / 1_000_000.0).toList();
        Map<String, Object> statistics = stats(times);
        boolean limitsPassed = ((Number) statistics.get("p95")).doubleValue() <= P95_LIMIT_MS
                && ((Number) statistics.get("max")).doubleValue() <= MAX_LIMIT_MS;
        var result = new LinkedHashMap<String, Object>();
        result.put("crowd_size", work.size);
        result.put("warmup_passes", work.passes - work.samples.size());
        result.put("measured_passes", work.samples.size());
        result.put("cursor_pages_verified", work.passes);
        result.put("selector_max_retained", work.maxRetained);
        result.put("measured_unique_candidates", work.measuredCandidates.size());
        result.put("measured_full_rotations", work.samples.size() * PublicRecognitionService.MAX_CANDIDATES / work.size);
        result.put("fixture_entity_ids", work.orderedIds.stream().map(UUID::toString).toList());
        result.put("samples", List.copyOf(work.samples));
        result.put("dispatcher_ms", statistics);
        result.put("first_game_tick", work.firstTick);
        result.put("last_game_tick", work.lastTick);
        result.put("global_checkpoint", work.globalCheckpoint);
        result.put("zero_recognition_memories", true);
        result.put("global_cooldown_unchanged", true);
        result.put("canonical_bodies_continuous", true);
        result.put("continuous_tick_observations", work.continuityChecks);
        result.put("minimum_live_fixture_bodies", work.size);
        result.put("setup_and_audit_excluded", true);
        result.put("heap_before_bytes", work.heapBefore);
        result.put("heap_after_bytes", usedMemory());
        result.put("timing_limits_passed", limitsPassed);
        removeBodies(player, work);
        result.put("remaining_fixture_bodies", 0);
        session.results.put(Integer.toString(work.size), Map.copyOf(result));
        publish(session, limitsPassed ? "running" : "fail", null);
        require(limitsPassed, "Recognition dispatcher exceeded scoped timing limits for crowd " + work.size
                + ": p95=" + statistics.get("p95") + " ms, max=" + statistics.get("max") + " ms");
        if (++session.caseIndex < CROWD_SIZES.size()) {
            prepareCase(player, session);
        } else {
            active = null;
            unregister();
            publish(session, "pass", null);
        }
    }

    private void removeBodies(ServerPlayer player, Workload work) {
        RuntimeException problem = null;
        for (Body body : List.copyOf(work.bodies)) {
            try {
                fixture.removeObserver(player, body.observer());
                require(player.serverLevel().getEntity(body.observer().entityId()) == null
                                && SocietyServices.nativeData(player.server).getHunterProfile(body.observer().profileId()) == null,
                        "Timing cleanup must remove its actual native body and profile");
                work.bodies.remove(body);
            } catch (RuntimeException error) {
                if (problem == null) problem = error; else problem.addSuppressed(error);
            }
        }
        if (problem != null) throw problem;
    }

    private void fail(ServerPlayer player, Session session, Throwable error) {
        RuntimeException wrapped = error instanceof RuntimeException runtime ? runtime
                : new IllegalStateException("Recognition performance assertion failed", error);
        try { if (session.work != null) removeBodies(player, session.work); }
        catch (RuntimeException cleanup) { wrapped.addSuppressed(cleanup); }
        failure = wrapped;
        active = null;
        unregister();
        publish(session, "fail", wrapped.getMessage());
    }

    private void unregister() {
        if (registered) {
            NeoForge.EVENT_BUS.unregister(listener);
            registered = false;
        }
    }

    private void publish(Session session, String status, String error) {
        var result = new LinkedHashMap<String, Object>();
        result.put("schema", 1);
        result.put("status", status);
        result.put("scope", SCOPE);
        result.put("scan_interval_ticks", PublicRecognitionService.SCAN_INTERVAL_TICKS);
        result.put("limits_ms", Map.of("p95", P95_LIMIT_MS, "max", MAX_LIMIT_MS));
        result.put("attempt_counter_instrumented", false);
        result.put("clock_mutated", false);
        result.put("cursor_mutated_by_probe", false);
        result.put("cases", Map.copyOf(session.results));
        if (error != null) result.put("error", error);
        receipt = Map.copyOf(result);
    }

    /** Read-only observation: production owns every cursor change, including the initial one. */
    private static Cursor cursor(MinecraftServer server, ServerPlayer player) {
        try {
            Field cursorsField = PublicRecognitionService.class.getDeclaredField("CURSORS");
            cursorsField.setAccessible(true);
            Object dispatcher = ((Map<?, ?>) cursorsField.get(null)).get(server);
            if (dispatcher == null) return new Cursor(-1, null);
            long lastTick = (long) field(dispatcher, "lastTick");
            Object observer = ((Map<?, ?>) field(dispatcher, "observers")).get(player.getUUID());
            UUID previous = observer == null || !field(observer, "dimension").equals(player.level().dimension())
                    ? null : (UUID) field(observer, "previousAttempted");
            return new Cursor(lastTick, previous);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Read-only recognition cursor observation no longer matches production", error);
        }
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private static long recognitionMemories(Workload work) {
        long count = 0;
        for (Body body : work.bodies) {
            var person = SocietyServices.state(body.entity().getServer()).life().person(body.observer().profileId());
            require(person != null, "Every measured observer needs its actual existing biography");
            count += person.memories().stream().filter(memory -> memory.kind().equals("PUBLIC_RECOGNITION")).count();
        }
        return count;
    }

    private static List<Vec3> positions(Vec3 origin, int count) {
        List<Vec3> result = new ArrayList<>();
        for (int z = -8; z <= 8 && result.size() < count; z++) for (int x = -8; x <= 8 && result.size() < count; x++) {
            double dx = x * .8;
            double dz = z * .8;
            double distance = dx * dx + dz * dz;
            if (distance >= 4 && distance <= 40) result.add(origin.add(dx, 0, dz));
        }
        require(result.size() == count, "Fixed native crowd layout is too small");
        return List.copyOf(result);
    }

    private static Map<String, Object> stats(List<Double> values) {
        List<Double> ordered = values.stream().sorted().toList();
        require(!ordered.isEmpty(), "No actual dispatcher timing samples were collected");
        return Map.of("samples", ordered.size(), "mean", ordered.stream().mapToDouble(Double::doubleValue).average().orElseThrow(),
                "p50", percentile(ordered, .50), "p95", percentile(ordered, .95),
                "p99", percentile(ordered, .99), "max", ordered.getLast());
    }

    private static double percentile(List<Double> ordered, double quantile) {
        return ordered.get(Math.max(0, (int) Math.ceil(ordered.size() * quantile) - 1));
    }

    private static long usedMemory() { return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory(); }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
}
