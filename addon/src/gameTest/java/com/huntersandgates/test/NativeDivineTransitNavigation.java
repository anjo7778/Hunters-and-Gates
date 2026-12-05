package com.huntersandgates.test;

import com.huntersandgates.society.DivineTransitGeometry;
import com.huntersandgates.society.DivineTransitGeometry.Volume;
import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;

/** Controlled entry navigation through original generated volumes, with actual native path/collision observations. */
final class NativeDivineTransitNavigation {
    private static final int MAX_VOLUMES = 128, MAX_STEPS = 1800, MAX_PATHS = 128, MAX_PATH_NODES = 512, MAX_CANDIDATES = 4;
    private final NativeSocietyDivineReachabilityGameTests.Fixture fixture;
    private final UUID instance;
    private final List<DungeonInstanceSavedData.PlacedRoom> rooms;
    private final List<DungeonInstanceSavedData.Bounds> connections;
    private final DivineTransitGeometry geometry;
    private final List<Volume> volumes;
    private final ArrayDeque<Vec3> route = new ArrayDeque<>();
    private final List<Map<String, Object>> steps = new ArrayList<>(), corridorChecks = new ArrayList<>();
    private final List<Map<String, Object>> paths = new ArrayList<>();
    private final List<Map<String, Object>> collisionObservations = new ArrayList<>();
    private final List<Map<String, Object>> readinessObservations = new ArrayList<>();
    private final List<Map<String, Object>> candidateObservations = new ArrayList<>();
    private final Map<String, Map<String, Object>> firstRefusals = new LinkedHashMap<>();
    private final int connectionCells, connectionOnlyCells;
    private final Object capturedAttempt;
    private Vec3 destination;
    private Vec3 pendingNode;
    private Vec3 selectedFeet;
    private Map<String, Object> selectedMotion = Map.of();
    private Map<String, Object> selectedReadiness = Map.of();
    private Map<String, Object> selectedSearch = Map.of();
    private List<Map<String, Object>> selectedHopCandidates = List.of();
    private List<Vec3> observedNodes = List.of();
    private Vec3 observedWaypoint;
    private Vec3 retainedTarget, retainedLookahead;
    private int pathCursor, observedPath = -1, selectedNode = -1;
    private boolean entryCompleted, observationsWritten;
    private boolean reachableConnectionOnly, corridorExclusive;
    private int collisionObservationCount, readinessObservationCount, candidateObservationCount;
    private String waiting = "none";
    private long corridorAt = -1;
    private Vec3 corridorPosition;
    private int nativePathNodes;
    private NativeDivineTransitSettlement settlement;

    NativeDivineTransitNavigation(NativeSocietyDivineReachabilityGameTests.Fixture fixture) throws ReflectiveOperationException {
        this.fixture = fixture; instance = fixture.instance.id(); rooms = fixture.instance.rooms();
        connections = fixture.instance.carvedConnections();
        geometry = new DivineTransitGeometry(rooms.stream().map(r -> volume(r.bounds())).toList(),
                connections.stream().map(NativeDivineTransitNavigation::volume).toList());
        var all = new ArrayList<>(geometry.rooms()); all.addAll(geometry.connections()); volumes = List.copyOf(all);
        fixture.helper.assertTrue(volumes.size() <= MAX_VOLUMES, "The two reviewed original templates stay within bounded navigation geometry");
        var cells = new HashSet<BlockPos>();
        for (var bounds : geometry.connections()) {
            long width = (long) bounds.maxX() - bounds.minX() + 1, height = (long) bounds.maxY() - bounds.minY() + 1;
            long depth = (long) bounds.maxZ() - bounds.minZ() + 1;
            fixture.helper.assertTrue(width <= 65_536 && height <= 65_536 / width && depth <= 65_536 / (width * height),
                    "Original connection-cell coverage stays bounded before multiplication");
            for (int x = 0; x < width; x++) for (int y = 0; y < height; y++)
                for (int z = 0; z < depth; z++) {
                    cells.add(new BlockPos(bounds.minX() + x, bounds.minY() + y, bounds.minZ() + z));
                    fixture.helper.assertTrue(cells.size() <= 65_536, "Original connection union stays bounded");
                }
        }
        connectionCells = cells.size();
        connectionOnlyCells = (int) cells.stream().filter(p -> !geometry.inRoom(p.getX() + .5, p.getY() + .5, p.getZ() + .5)).count();
        capturedAttempt = NativeDivineEntryGameTests.PROPERTY.equals(fixture.runProperty()) ? attempt() : null;
        if (NativeDivineEntryGameTests.PROPERTY.equals(fixture.runProperty()))
            fixture.helper.assertTrue(capturedAttempt != null, "Original helper admission must precede controlled entry navigation");
    }

    private void current() {
        fixture.helper.assertTrue(instance.equals(fixture.instance.id()) && rooms.equals(fixture.instance.rooms())
                        && connections.equals(fixture.instance.carvedConnections()),
                "Controlled travel never edits or replaces original generated room/connection geometry");
    }

    boolean observeCorridorTick() throws ReflectiveOperationException {
        current();
        if (corridorAt < 0) return false;
        long now = fixture.home.getGameTime();
        if (now <= corridorAt) return true;
        var player = fixture.hunter.player.position(); var body = fixture.raidBody.position();
        fixture.helper.assertTrue(inConnection(player) && inConnection(body)
                        && (!corridorExclusive || !inRoom(player) && !inRoom(body)),
                "Both original bodies remain in a recorded corridor across an actual native tick");
        if (capturedAttempt != null) fixture.helper.assertTrue(attempt() == capturedAttempt,
                "The exact original admitted attempt survives native ServerTick.Post while both bodies occupy a carved connection");
        corridorChecks.add(Map.of("entered_tick", corridorAt, "checked_tick", now, "position", coordinates(corridorPosition),
                "player", coordinates(player), "body", coordinates(body), "same_attempt", capturedAttempt != null,
                "connection_only", corridorExclusive));
        corridorAt = -1; return false;
    }

    Vec3 next(Vec3 target) throws ReflectiveOperationException {
        current();
        if (capturedAttempt != null) fixture.helper.assertTrue(attempt() == capturedAttempt,
                "The exact original attempt remains captured before each controlled native entry step");
        var from = fixture.hunter.player.position();
        fixture.helper.assertTrue(inside(from) && inside(target), "Entry travel endpoints belong to this exact original instance footprint");
        if (reached(target)) return from;
        if (destination == null || destination.distanceToSqr(target) > 1.0e-8 || route.isEmpty()) {
            destination = target; clearObservedPath(); route.clear(); route.addAll(plan(from, target));
        }
        advanceOccupiedNodes(from);
        while (!route.isEmpty() && from.distanceToSqr(route.peek()) < 1) { route.remove(); clearObservedPath(); }
        if (route.isEmpty()) return from;
        var waypoint = route.peek();
        if (observedNodes.isEmpty() || pathCursor >= observedNodes.size()) {
            if (!observePath(from, waypoint)) return null;
        }
        // Retain the immutable native observation across actual ticks. Starting again at node zero
        // would turn ordinary body/player drift into repeated "progress" toward an already consumed node.
        advanceOccupiedNodes(from);
        if (pathCursor >= observedNodes.size()) { waiting = "native_path_exhausted_before_waypoint"; return null; }
        return chooseNode(from);
    }

    /** Query at most four consecutive actual nodes. Only measured placement consumes a chosen candidate. */
    private Vec3 chooseNode(Vec3 from) throws ReflectiveOperationException {
        int first = pathCursor;
        var candidates = new ArrayList<Map<String, Object>>();
        pendingNode = null; selectedSearch = Map.of(); selectedHopCandidates = List.of();
        for (int index = first; index < Math.min(observedNodes.size(), first + MAX_CANDIDATES); index++) {
            selectedNode = index; var point = observedNodes.get(index);
            var candidate = new LinkedHashMap<String, Object>(); candidate.put("node", index);
            candidate.put("coarse_node", coordinates(point)); candidate.put("player", coordinates(from));
            candidate.put("body", coordinates(fixture.raidBody.position()));
            Vec3 result = null;
            // An already present player may wait for a separately witnessed native helper leg.
            // Ordinary unmoving placements still do not invent a player step or consume a node.
            if (from.distanceToSqr(point) < .01 && fixture.raidBody.position().distanceToSqr(point) < .01)
                waiting = "native_node_occupied_by_player";
            else result = readyNode(from, point, candidate, first);
            boolean hop = !selectedHopCandidates.isEmpty();
            candidate.put("reason", hop ? ((Map<?, ?>) candidate.get("motion")).get("refusal") : waiting);
            // The chosen step already retains these exact observations; avoid duplicating them.
            if (result != null && !hop) { candidate.remove("motion"); candidate.remove("node_readiness"); }
            candidates.add(Map.copyOf(candidate));
            if (result != null) {
                if (hop) candidates.addAll(selectedHopCandidates);
                rememberCandidates(first, hop ? selectedNode : index, candidates);
                waiting = "none";
                return result;
            }
        }
        pendingNode = null; selectedNode = -1;
        rememberCandidates(first, -1, candidates);
        return null;
    }

    private void rememberCandidates(int first, int chosen, List<Map<String, Object>> candidates) {
        var observation = Map.<String, Object>of("tick", fixture.home.getGameTime(), "path", observedPath,
                "cursor", first, "selected", chosen, "candidates", List.copyOf(candidates));
        if (chosen >= 0) selectedSearch = observation;
        candidateObservationCount++;
        if (candidateObservations.size() == 64) candidateObservations.remove(16);
        candidateObservations.add(observation);
    }

    private boolean observePath(Vec3 from, Vec3 waypoint) {
        var chunk = new ChunkPos(BlockPos.containing(waypoint));
        if (!waypoint.equals(retainedTarget)) retainedLookahead = null;
        retainedTarget = waypoint;
        fixture.releaseOldNavigationTickets(chunk.toLong()); fixture.force(chunk.x, chunk.z);
        var requested = readiness(waypoint); var prefetch = prefetchNextChunk(chunk);
        var query = new LinkedHashMap<String, Object>(); query.putAll(requested); query.put("prefetch", prefetch);
        query.put("ticket_count", fixture.tickets.size()); rememberReadiness("path_query", query);
        if (!requested.get("block_loaded").equals(true)) { waiting = "waypoint_blocks"; return false; }
        // Original PathNavigationRegion reads getChunkNow, not remote entity-ticking state.
        // Let the original API own target/reach/stuck metadata; never assign its path or cursor.
        // Actual movement below still waits for its own native node to become entity-ticking.
        var navigation = fixture.raidBody.getNavigation();
        var requestedTarget = BlockPos.containing(waypoint);
        var previousNativePath = navigation.getPath();
        var path = navigation.createPath(requestedTarget, 0);
        if (path == null) { waiting = "native_path_absent"; return false; }
        fixture.helper.assertTrue(path.getNodeCount() <= MAX_PATH_NODES, "The original local path observation stays bounded");
        if (path.getNodeCount() == 0) { waiting = "native_path_empty"; return false; }
        var nativeTarget = path.getTarget();
        // Original createPath can return the existing AI path based on separate targetPos
        // metadata. The fixture's preceding query can leave that metadata naming its own
        // waypoint while ordinary combat replaces the actual path. Observe that mismatch;
        // never follow another target or clear/replace native AI state to force a query.
        var result = Map.<String, Object>of("tick", fixture.home.getGameTime(),
                "requested_target", List.of(requestedTarget.getX(), requestedTarget.getY(), requestedTarget.getZ()),
                "returned_target", nativeTarget == null ? List.of() : List.of(nativeTarget.getX(), nativeTarget.getY(), nativeTarget.getZ()),
                "same_path_as_before_query", path == previousNativePath, "same_path_as_current_navigation", path == navigation.getPath(),
                "node_count", path.getNodeCount(), "native_next_node", path.getNextNodeIndex(), "can_reach", path.canReach());
        rememberReadiness("path_query_result", result);
        if (!requestedTarget.equals(nativeTarget)) {
            waiting = "native_path_target_mismatch"; rememberRefusal(waiting, result); return false;
        }
        var points = new ArrayList<Vec3>();
        for (int index = 0; index < path.getNodeCount(); index++) points.add(path.getEntityPosAtNode(fixture.raidBody, index));
        int next = path.getNextNodeIndex();
        fixture.helper.assertTrue(next >= 0 && next <= points.size(), "The captured original navigation cursor is inside its own path");
        if (waypoint.equals(observedWaypoint) && points.equals(observedNodes) && pathCursor >= observedNodes.size()) {
            waiting = "native_path_exhausted_before_waypoint"; return false;
        }
        fixture.helper.assertTrue(paths.size() < MAX_PATHS, "Fresh original path observations stay bounded independently of the entry deadline");
        observedNodes = List.copyOf(points); observedWaypoint = waypoint; pathCursor = next; selectedNode = -1;
        observedPath = paths.size();
        var row = new LinkedHashMap<String, Object>(); row.put("path", observedPath); row.put("tick", fixture.home.getGameTime());
        row.put("chunk_readiness", Map.copyOf(query));
        row.put("player", coordinates(from)); row.put("body", coordinates(fixture.raidBody.position()));
        row.put("target", coordinates(waypoint)); row.put("native_next_node", next); row.put("can_reach", path.canReach());
        row.put("native_target", List.of(nativeTarget.getX(), nativeTarget.getY(), nativeTarget.getZ()));
        row.put("nodes", observedNodes.stream().map(NativeDivineTransitNavigation::coordinates).toList()); paths.add(Map.copyOf(row));
        return true;
    }

    private Map<String, Object> readiness(Vec3 position) {
        var foot = BlockPos.containing(position); var chunk = new ChunkPos(foot);
        return Map.of("tick", fixture.home.getGameTime(), "chunk", List.of(chunk.x, chunk.z),
                "block_loaded", fixture.dungeon.getChunkSource().getChunkNow(chunk.x, chunk.z) != null,
                "forced", fixture.dungeon.getForcedChunks().contains(chunk.toLong()),
                "entities_loaded", fixture.dungeon.areEntitiesLoaded(chunk.toLong()),
                "position_ticking", fixture.dungeon.isPositionEntityTicking(foot));
    }

    private Map<String, Object> prefetchNextChunk(ChunkPos current) {
        for (var later : route) {
            var next = new ChunkPos(BlockPos.containing(later)); if (next.equals(current)) continue;
            String status = fixture.tickets.containsKey(next.toLong()) ? "already_retained"
                    : fixture.tickets.size() < 16 ? "requested" : "ticket_bound";
            if (status.equals("requested")) fixture.force(next.x, next.z);
            if (!status.equals("ticket_bound")) retainedLookahead = later;
            var row = new LinkedHashMap<String, Object>(readiness(later));
            row.put("status", status); row.put("waypoint", coordinates(later));
            return Map.copyOf(row);
        }
        retainedLookahead = null;
        return Map.of("status", "no_later_chunk");
    }

    private void rememberReadiness(String kind, Map<String, Object> value) {
        var row = new LinkedHashMap<String, Object>(value); row.put("kind", kind);
        row.put("player", coordinates(fixture.hunter.player.position())); row.put("body", coordinates(fixture.raidBody.position()));
        readinessObservationCount++;
        if (readinessObservations.size() == 64) readinessObservations.remove(16);
        readinessObservations.add(Map.copyOf(row));
    }

    private void clearObservedPath() {
        fixture.helper.assertTrue(settlement == null, "A pending native landing cannot silently replace its immutable path");
        pendingNode = null; observedNodes = List.of(); observedWaypoint = null; pathCursor = 0; selectedNode = -1; observedPath = -1;
        selectedFeet = null; selectedMotion = Map.of(); selectedReadiness = Map.of(); selectedSearch = Map.of();
        retireTickets();
    }

    /** The existing fixture ticket owner keeps only this target and one actually admitted later route chunk. */
    Set<Long> retainedTickets() {
        var retained = new HashSet<Long>();
        for (var point : new Vec3[]{retainedTarget, retainedLookahead}) if (point != null) {
            long chunk = new ChunkPos(BlockPos.containing(point)).toLong();
            if (fixture.tickets.containsKey(chunk)) retained.add(chunk);
        }
        fixture.helper.assertTrue(retained.size() <= 2, "Controlled transit retains only its original target and one admitted lookahead");
        return Set.copyOf(retained);
    }
    void retireTickets() {
        retainedTarget = null; retainedLookahead = null;
        if (settlement != null) settlement.close();
    }

    private Map<String, Object> retainedReadiness() {
        var result = new LinkedHashMap<String, Object>();
        if (retainedTarget != null) result.put("target", readiness(retainedTarget));
        if (retainedLookahead != null) result.put("lookahead", readiness(retainedLookahead));
        return Map.copyOf(result);
    }
    private void rememberRefusal(String reason, Map<String, Object> observation) {
        String key = observedPath + ":" + reason;
        if (firstRefusals.containsKey(key) || firstRefusals.size() >= 32) return;
        var row = new LinkedHashMap<String, Object>(observation); row.put("reason", reason);
        row.put("tick", fixture.home.getGameTime()); row.put("path", observedPath); row.put("node", selectedNode);
        row.put("player", coordinates(fixture.hunter.player.position())); row.put("body", coordinates(fixture.raidBody.position()));
        firstRefusals.put(key, Map.copyOf(row));
    }

    private void advanceOccupiedNodes(Vec3 player) {
        if (pendingNode != null && selectedNode >= pathCursor && player.distanceToSqr(pendingNode) < .01
                && fixture.raidBody.position().distanceToSqr(pendingNode) < .01) {
            pathCursor = selectedNode + 1; selectedNode = -1; pendingNode = null;
        }
        while (pathCursor < observedNodes.size() && player.distanceToSqr(observedNodes.get(pathCursor)) < .01
                && fixture.raidBody.position().distanceToSqr(observedNodes.get(pathCursor)) < .01) {
            pathCursor++; selectedNode = -1; pendingNode = null;
        }
    }

    private Vec3 readyNode(Vec3 from, Vec3 point, Map<String, Object> candidate, int windowCursor) throws ReflectiveOperationException {
        var bodyFrom = fixture.raidBody.position();
        if (from.distanceToSqr(point) > 16 || bodyFrom.distanceToSqr(point) > 16
                || !segment(from, point) || !segment(bodyFrom, point)) {
            waiting = "native_path_outside_original_leg";
            rememberRefusal(waiting, Map.of("coarse_node", coordinates(point))); return null;
        }
        pendingNode = point; var foot = BlockPos.containing(point); var chunk = new ChunkPos(foot);
        fixture.force(chunk.x, chunk.z);
        var nodeReadiness = readiness(point); rememberReadiness("movement_node", nodeReadiness);
        candidate.put("node_readiness", nodeReadiness);
        if (!nodeReadiness.get("block_loaded").equals(true) || !nodeReadiness.get("entities_loaded").equals(true)
                || !nodeReadiness.get("position_ticking").equals(true)) {
            waiting = "native_node_chunk";
            rememberRefusal(waiting, Map.of("coarse_node", coordinates(point), "node_readiness", nodeReadiness,
                    "retained_route_chunks", retainedReadiness()));
            return null;
        }
        var motion = NativeDivineTransitMotion.inspect(fixture, point);
        candidate.put("motion", motion.observation());
        var observation = new LinkedHashMap<String, Object>(); observation.put("tick", fixture.home.getGameTime());
        observation.put("path", observedPath); observation.put("node", selectedNode);
        observation.put("floor", block(foot.below())); observation.put("feet", block(foot)); observation.put("head", block(foot.above()));
        observation.put("motion", motion.observation()); collisionObservationCount++;
        if (collisionObservations.size() == 64) collisionObservations.remove(16);
        collisionObservations.add(Map.copyOf(observation));
        if (!motion.accepted()) {
            if (NativeDivineTransitSettlement.eligible(fixture, motion, point)) {
                rememberRefusal(motion.refusal(), observation);
                if (tryObstacleHop(from, point, motion, windowCursor)) return selectedFeet;
                // This is an accepted in-flight operation, never an accepted unsupported placement.
                // Its cursor remains pending until both original movement/tick owners actually land.
                settlement = new NativeDivineTransitSettlement(fixture, this, point, motion);
                selectedFeet = motion.target(); selectedMotion = motion.observation(); selectedReadiness = nodeReadiness;
                waiting = "none"; return motion.target();
            }
            pendingNode = null; waiting = motion.refusal(); rememberRefusal(waiting, observation); return null;
        }
        var resolved = motion.feet();
        if (!segment(from, resolved) || !segment(fixture.raidBody.position(), resolved) || from.distanceToSqr(resolved) > 16.000001) {
            pendingNode = null; waiting = "native_resolved_motion_outside_original_leg";
            rememberRefusal(waiting, observation); return null;
        }
        if (!inRoom(resolved) && inConnection(resolved)) reachableConnectionOnly = true;
        selectedFeet = resolved; selectedMotion = motion.observation(); selectedReadiness = nodeReadiness;
        if (from.distanceToSqr(resolved) < .01 && fixture.raidBody.position().distanceToSqr(resolved) < .01) {
            pendingNode = null;
            waiting = "native_resolved_node_already_occupied"; return null;
        }
        if (from.distanceToSqr(resolved) < .01) {
            pendingNode = null; waiting = "native_resolved_player_position";
            rememberRefusal(waiting, observation); return null;
        }
        waiting = "none"; return resolved;
    }

    /** Preserve a real raised node as transit geometry, but prefer an existing whole-footprint landing within the same four-node window. */
    private boolean tryObstacleHop(Vec3 from, Vec3 intermediate,
                                   NativeDivineTransitMotion.Result raised, int windowCursor) throws ReflectiveOperationException {
        int intermediateNode = selectedNode;
        if (raised.target().y <= from.y + 1.0e-7 || raised.target().y <= fixture.raidBody.getY() + 1.0e-7
                || NativeDivineTransitMotion.fullFootprint(NativeDivineTransitMotion.position(fixture.hunter.player, raised.target()))
                && NativeDivineTransitMotion.fullFootprint(NativeDivineTransitMotion.position(fixture.raidBody, raised.target()))) return false;
        var probes = new ArrayList<Map<String, Object>>();
        for (int index = intermediateNode + 1; index < Math.min(observedNodes.size(), windowCursor + MAX_CANDIDATES); index++) {
            var point = observedNodes.get(index); var bodyFrom = fixture.raidBody.position();
            var candidate = new LinkedHashMap<String, Object>(); candidate.put("node", index); candidate.put("coarse_node", coordinates(point));
            candidate.put("player", coordinates(from)); candidate.put("body", coordinates(bodyFrom));
            if (from.distanceToSqr(point) > 16 || bodyFrom.distanceToSqr(point) > 16 || !segment(from, point)
                    || !segment(bodyFrom, point)) {
                candidate.put("reason", "native_path_outside_original_leg"); probes.add(Map.copyOf(candidate)); continue;
            }
            if (!segment(intermediate, point)) break;
            var foot = BlockPos.containing(point); var chunk = new ChunkPos(foot); fixture.force(chunk.x, chunk.z);
            var nodeReadiness = readiness(point); rememberReadiness("movement_node", nodeReadiness);
            candidate.put("node_readiness", nodeReadiness);
            if (!nodeReadiness.get("block_loaded").equals(true) || !nodeReadiness.get("entities_loaded").equals(true)
                    || !nodeReadiness.get("position_ticking").equals(true)) {
                candidate.put("reason", "native_node_chunk"); probes.add(Map.copyOf(candidate)); continue;
            }
            var motion = NativeDivineTransitMotion.inspect(fixture, point); candidate.put("motion", motion.observation());
            var observation = new LinkedHashMap<String, Object>(); observation.put("tick", fixture.home.getGameTime());
            observation.put("path", observedPath); observation.put("node", index);
            observation.put("floor", block(foot.below())); observation.put("feet", block(foot)); observation.put("head", block(foot.above()));
            observation.put("motion", motion.observation()); collisionObservationCount++;
            if (collisionObservations.size() == 64) collisionObservations.remove(16);
            collisionObservations.add(Map.copyOf(observation));
            // An already successful native placement is not silently rejected as an obstacle-hop precursor.
            if (motion.accepted()) break;
            candidate.put("reason", motion.refusal());
            var facts = NativeDivineTransitSettlement.hopPlan(fixture, raised, motion);
            if (!facts.isEmpty() && segment(intermediate, motion.target()) && segment(from, motion.target())
                    && segment(bodyFrom, motion.target())) {
                var hop = new LinkedHashMap<String, Object>(facts);
                hop.put("path", observedPath); hop.put("window_cursor", windowCursor); hop.put("max_candidates", MAX_CANDIDATES);
                hop.put("intermediate_node", intermediateNode); hop.put("landing_node", index);
                candidate.put("reason", "none"); candidate.remove("motion"); candidate.remove("node_readiness");
                probes.add(Map.copyOf(candidate)); selectedHopCandidates = List.copyOf(probes);
                selectedNode = index; pendingNode = point; selectedFeet = motion.target();
                selectedMotion = motion.observation(); selectedReadiness = nodeReadiness;
                settlement = new NativeDivineTransitSettlement(fixture, this, point, motion, Map.copyOf(hop));
                return true;
            }
            probes.add(Map.copyOf(candidate));
        }
        // A failed read-only lookahead leaves the original admitted ascent and all actual state intact.
        selectedNode = intermediateNode; return false;
    }

    boolean reached(Vec3 target) { return fixture.hunter.player.position().distanceToSqr(target) < 1; }
    String status() { return "instance=" + instance + ", routeRemaining=" + route.size() + ", next=" + route.peek()
            + ", nativePathNodes=" + nativePathNodes + ", steps=" + steps.size() + ", corridorChecks=" + corridorChecks.size()
            + ", waiting=" + waiting + ", pending=" + pendingNode + ", path=" + observedPath + ", cursor=" + pathCursor + "/" + observedNodes.size()
            + ", settlement=" + (settlement == null ? "none" : settlement.status())
            + ", player=" + fixture.hunter.player.position() + ", actor=" + fixture.raidBody.position(); }

    /** Each operation is ordinary-tick bounded. No native node is consumed while either body remains in flight. */
    boolean advanceSettlement() throws ReflectiveOperationException {
        if (settlement == null) return false;
        current();
        if (capturedAttempt != null) fixture.helper.assertTrue(attempt() == capturedAttempt,
                "Actual in-flight movement retains the same original admitted attempt");
        if (!settlement.advance()) { waiting = settlement.status(); return true; }
        var finished = settlement; selectedMotion = finished.snapshot(); settlement = null;
        selectedReadiness = readiness(selectedFeet); waiting = "none";
        moved(finished.start(), fixture.hunter.player.position());
        return true;
    }

    void moved(Vec3 from, Vec3 to) {
        boolean helperOnlySettlement = "native_movement_then_tick_settlement".equals(selectedMotion.get("movement_scope"))
                && Boolean.TRUE.equals(selectedMotion.get("complete"))
                && ((Map<?, ?>) selectedMotion.get("body_modes")).get("player").equals("level");
        if (from.distanceToSqr(to) < 1.0e-12 && !helperOnlySettlement) {
            // The original movement owner can observe an already occupied point. Consume it only
            // when both actual bodies match, even if it was pending; record no fictitious movement.
            advanceOccupiedNodes(to); return;
        }
        fixture.helper.assertTrue(steps.size() < MAX_STEPS && segment(from, to) && from.distanceToSqr(to) <= 16.000001
                        && fixture.raidBody.position().distanceToSqr(to) < 1.0e-8 && selectedNode >= pathCursor
                        && selectedNode >= 0 && selectedFeet != null && selectedFeet.distanceToSqr(to) < 1.0e-8
                        && !selectedSearch.isEmpty(),
                "Each measured entry step retains both exact native bodies inside original rooms/connections");
        var foot = BlockPos.containing(to);
        var row = new LinkedHashMap<String, Object>(); row.put("tick", fixture.home.getGameTime());
        row.put("from", coordinates(from)); row.put("to", coordinates(to));
        row.put("floor", block(foot.below())); row.put("feet", block(foot)); row.put("head", block(foot.above()));
        row.put("native_path_selected", true); row.put("native_collision_clear", true); row.put("native_supported", true);
        row.put("native_sturdy_floor", selectedMotion.containsKey("initial_collision")
                ? ((Map<?, ?>) selectedMotion.get("initial_collision")).get("original_sturdy_floor") : selectedMotion.get("original_sturdy_floor"));
        row.put("coarse_node", coordinates(observedNodes.get(selectedNode))); row.put("motion", selectedMotion);
        row.put("node_readiness", selectedReadiness);
        row.put("candidate_search", selectedSearch);
        row.put("retained_route_chunks", retainedReadiness()); row.put("ticket_count", fixture.tickets.size());
        row.put("path", observedPath); row.put("node", selectedNode);
        steps.add(Map.copyOf(row));
        // A helper-only settlement honestly records unchanged player from/to and the separate
        // original helper physics. Otherwise this remains an actual two-body controlled step.
        pathCursor = selectedNode + 1; selectedNode = -1; pendingNode = null; nativePathNodes++;
        if (inConnection(to) && corridorAt < 0 && (corridorChecks.isEmpty()
                || !inRoom(to) && corridorChecks.stream().noneMatch(c -> c.get("connection_only").equals(true)))) {
            corridorAt = fixture.home.getGameTime(); corridorPosition = to; corridorExclusive = !inRoom(to);
        }
    }

    void complete() {
        fixture.helper.assertTrue(settlement == null && !steps.isEmpty() && nativePathNodes == steps.size() && !corridorChecks.isEmpty(),
                "Entry acceptance requires actual walkable corridor transit and a following native lifetime check");
        fixture.helper.assertTrue(!reachableConnectionOnly || corridorChecks.stream().anyMatch(c -> c.get("connection_only").equals(true)),
                "A physically reached connection-only point needs its own actual later native lifetime check");
        entryCompleted = true;
        retireTickets();
    }
    Map<String, Object> evidence() {
        complete();
        return snapshot();
    }

    private Map<String, Object> snapshot() {
        var value = new LinkedHashMap<String, Object>(); value.put("schema", 13); value.put("instance", instance.toString());
        value.put("player", fixture.hunter.player.getStringUUID());
        value.put("body", fixture.raidBody.getStringUUID()); value.put("rooms", rooms.stream().map(r -> Map.of("room", r.roomId(),
                "structure", r.structureId().toString(), "bounds", bounds(volume(r.bounds())))).toList());
        value.put("connections", geometry.connections().stream().map(NativeDivineTransitNavigation::bounds).toList());
        value.put("steps", List.copyOf(steps)); value.put("corridor_checks", List.copyOf(corridorChecks));
        value.put("native_path_steps", nativePathNodes); value.put("paths", List.copyOf(paths));
        value.put("connection_cells", connectionCells); value.put("connection_only_cells", connectionOnlyCells);
        value.put("reachable_connection_only", reachableConnectionOnly);
        value.put("native_connection_only_proved", corridorChecks.stream().anyMatch(c -> c.get("connection_only").equals(true)));
        return Map.copyOf(value);
    }

    /** Retain failed observations before ordinary fixture cleanup, without asserting success or invoking live/capture. */
    void writeObservations(Path evidenceFile) {
        if (observationsWritten) return;
        observationsWritten = true;
        var name = evidenceFile.getFileName().toString();
        var output = evidenceFile.resolveSibling(name.substring(0, name.length() - 5) + "-transit-" + instance + ".json");
        var row = new LinkedHashMap<String, Object>(); row.put("schema", 1); row.put("status", "observations_only");
        row.put("component_evidence", name); row.put("instance", instance.toString());
        row.put("entry_completed", entryCompleted); row.put("tick", fixture.home.getGameTime()); row.put("stage", fixture.stage);
        row.put("player", coordinates(fixture.hunter.player.position())); row.put("body", coordinates(fixture.raidBody.position()));
        row.put("path", observedPath); row.put("cursor", pathCursor); row.put("selected_node", selectedNode);
        row.put("collision_observation_count", collisionObservationCount); row.put("collision_observations", List.copyOf(collisionObservations));
        row.put("readiness_observation_count", readinessObservationCount); row.put("readiness_observations", List.copyOf(readinessObservations));
        row.put("candidate_observation_count", candidateObservationCount); row.put("candidate_observations", List.copyOf(candidateObservations));
        row.put("first_refusals", List.copyOf(firstRefusals.values()));
        row.put("pending_settlement", settlement == null ? Map.of() : settlement.snapshot());
        row.put("pending_native_movement", settlement == null ? Map.of() : settlement.nativeMovementObservations());
        row.put("status_detail", status()); row.put("remaining_waypoints", route.stream().map(NativeDivineTransitNavigation::coordinates).toList());
        row.put("native_transit", snapshot());
        var json = new GsonBuilder().setPrettyPrinting().create().toJson(row) + "\n";
        try {
            Files.writeString(output, json);
            LogUtils.getLogger().info("HG_DIVINE_TRANSIT_OBSERVATIONS file={} instance={} entryCompleted={} paths={} steps={} corridorChecks={}",
                    output, instance, entryCompleted, paths.size(), steps.size(), corridorChecks.size());
        } catch (IOException failure) {
            LogUtils.getLogger().error("Cannot retain bounded Divine transit observations at {}", output, failure);
            LogUtils.getLogger().error("HG_DIVINE_TRANSIT_OBSERVATIONS_FALLBACK {}", json);
        }
    }

    boolean segment(Vec3 from, Vec3 to) { return geometry.containsSegment(from.x, from.y, from.z, to.x, to.y, to.z); }
    private boolean inside(Vec3 point) { return geometry.contains(point.x, point.y, point.z); }
    private boolean inRoom(Vec3 point) { return geometry.inRoom(point.x, point.y, point.z); }
    private boolean inConnection(Vec3 point) { return geometry.connections().stream().anyMatch(b -> b.contains(point.x, point.y, point.z)); }

    private List<Vec3> plan(Vec3 from, Vec3 target) {
        int[] previous = new int[volumes.size()]; Arrays.fill(previous, -2);
        var queue = new ArrayDeque<Integer>();
        for (int i = 0; i < volumes.size(); i++) if (volumes.get(i).contains(from.x, from.y, from.z)) { previous[i] = -1; queue.add(i); }
        int found = -1;
        while (!queue.isEmpty()) {
            int index = queue.remove();
            if (volumes.get(index).contains(target.x, target.y, target.z)) { found = index; break; }
            for (int next = 0; next < volumes.size(); next++) {
                if (previous[next] != -2 || index < rooms.size() && next < rooms.size()
                        || portal(volumes.get(index), volumes.get(next), from.y) == null) continue;
                previous[next] = index; queue.add(next);
            }
        }
        fixture.helper.assertTrue(found >= 0, "The original persisted room/connection graph must connect this disclosed entry route");
        var indices = new ArrayList<Integer>(); for (int at = found; at >= 0; at = previous[at]) indices.add(at);
        Collections.reverse(indices); var points = new ArrayList<Vec3>();
        for (int i = 0; i < indices.size(); i++) {
            int index = indices.get(i); var volume = volumes.get(index);
            if (index >= rooms.size()) {
                var middle = new Vec3(((double) volume.minX() + volume.maxX() + 1) / 2,
                        Math.max(volume.minY(), Math.min(from.y, volume.maxY())),
                        ((double) volume.minZ() + volume.maxZ() + 1) / 2);
                if (!inRoom(middle)) points.add(middle);
            }
            if (i + 1 < indices.size()) points.add(portal(volume, volumes.get(indices.get(i + 1)), from.y));
        }
        points.add(target); return points;
    }

    private static Vec3 portal(Volume a, Volume b, double preferredY) {
        double x0 = Math.max(a.minX(), b.minX()), x1 = Math.min((double) a.maxX() + 1, (double) b.maxX() + 1);
        double y0 = Math.max(a.minY(), b.minY()), y1 = Math.min((double) a.maxY() + 1, (double) b.maxY() + 1);
        double z0 = Math.max(a.minZ(), b.minZ()), z1 = Math.min((double) a.maxZ() + 1, (double) b.maxZ() + 1);
        if (x0 > x1 || y0 >= y1 || z0 > z1 || x0 == x1 && z0 == z1) return null;
        return new Vec3((x0 + x1) / 2, Math.max(y0, Math.min(preferredY, y1 - 1)), (z0 + z1) / 2);
    }
    private Object attempt() throws ReflectiveOperationException {
        var method = NativeDivineEvolutionRuntime.class.getDeclaredMethod("forBody", LivingEntity.class); method.setAccessible(true);
        return method.invoke(null, fixture.raidBody);
    }
    private String block(BlockPos pos) { return BuiltInRegistries.BLOCK.getKey(fixture.dungeon.getBlockState(pos).getBlock()).toString(); }
    private static List<Double> coordinates(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private static List<Integer> bounds(Volume v) { return List.of(v.minX(), v.minY(), v.minZ(), v.maxX(), v.maxY(), v.maxZ()); }
    private static Volume volume(DungeonInstanceSavedData.Bounds b) {
        return new Volume(b.min().getX(), b.min().getY(), b.min().getZ(), b.max().getX(), b.max().getY(), b.max().getZ());
    }
}
