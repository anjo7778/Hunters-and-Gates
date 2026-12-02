package com.huntersandgates.test.client;

import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.lost.BuildingInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Disposable-fixture evidence from actual CARVERS and completed native chunks.
 * No chunk requests, tickets, planner calls, random draws or block writes occur.
 * All retained chunk/world references are released by stop(); rejoin proofs retain
 * only bounded integer planes and registry identities from initial construction.
 */
public final class CityPhysicalAudit {
    private static final int MAX_PROTECTED = 2048, MAX_OBSERVED = 4096, MAX_ERRORS = 16, MAX_FAILURE_EXAMPLES = 32;
    private static volatile CityPhysicalAudit active;
    private ServerLevel level;
    private final Set<Long> protectedChunks, observedChunks;
    private final Set<String> domainIds;
    private final int minimumBuildY, maximumBuildY;
    private final Map<Long, Cell> cells = new HashMap<>();
    private final Map<Long, Selection> selections = new HashMap<>();
    private final List<String> errors = new ArrayList<>();
    private final Map<String, Object> reopened = new LinkedHashMap<>();
    private Map<Long, Planes> retainedPlanes = Map.of();
    private volatile Map<String, Object> published;
    private Map<String, Object> finalEvidence = Map.of();
    private int errorsCount, duplicates, completions, observedFulls, originalCaptures, nativeSelections;
    private boolean finished, stopped;

    private CityPhysicalAudit(ServerLevel level, Set<Long> protectedChunks, Set<Long> observedChunks, Set<String> domainIds) {
        this.level = level; this.protectedChunks = Set.copyOf(protectedChunks);
        this.observedChunks = Set.copyOf(observedChunks); this.domainIds = Set.copyOf(domainIds);
        this.minimumBuildY = level.getMinBuildHeight(); this.maximumBuildY = level.getMaxBuildHeight();
        publish();
    }

    /** Includes complete merged domains when a selected site shares one with another site. */
    public static Set<Long> protectedChunksForSites(ServerLevel level, List<CitySitePlan.Site> sites) {
        Set<Long> result = new HashSet<>();
        for (var domain : WorldCityServer.coordinatedDomainsFor(level).orElseThrow())
            if (domain.protectedChunks().stream().anyMatch(coordinate -> sites.stream().anyMatch(site -> site.containsChunk(coordinate.x(), coordinate.z()))))
                domain.protectedChunks().forEach(coordinate -> result.add(coordinate.key()));
        return Set.copyOf(result);
    }

    public static synchronized CityPhysicalAudit bind(ServerLevel level, Set<Long> protectedChunks) {
        if (!Boolean.getBoolean("huntersgates.cityAudit") && !Boolean.getBoolean("huntersgates.citySmoke"))
            throw new IllegalStateException("Physical city capture requires an explicitly enabled disposable client fixture");
        if (active != null || protectedChunks.isEmpty() || protectedChunks.size() > MAX_PROTECTED)
            throw new IllegalStateException("Physical city capture requires one bounded fresh footprint");
        Set<Long> expected = new HashSet<>(), observed = new HashSet<>();
        Set<String> domains = new HashSet<>();
        for (var domain : WorldCityServer.coordinatedDomainsFor(level).orElseThrow()) {
            if (domain.protectedChunks().stream().noneMatch(coordinate -> protectedChunks.contains(coordinate.key()))) continue;
            domains.add(domain.id());
            domain.protectedChunks().forEach(coordinate -> expected.add(coordinate.key()));
        }
        if (!expected.equals(protectedChunks)) throw new IllegalArgumentException("Physical capture must cover every protected chunk of each selected domain");
        for (long key : protectedChunks) {
            ChunkPos position = new ChunkPos(key);
            for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) observed.add(ChunkPos.asLong(position.x + x, position.z + z));
        }
        if (observed.size() > MAX_OBSERVED) throw new IllegalArgumentException("Physical city capture exceeds its bounded exterior rim");
        return active = new CityPhysicalAudit(level, protectedChunks, observed, domains);
    }

    /** The mixin invokes this after original-anchor preparation, before the first native FEATURES operation. */
    public static void prepared(ServerLevel level, CityGenerationDomains.Domain domain, Map<Long, ChunkAccess> prepared) {
        CityPhysicalAudit recorder = active;
        if (recorder == null) return;
        try { recorder.capturePrepared(level, domain, prepared); } catch (Throwable error) { recorder.error(error); }
    }
    private synchronized void capturePrepared(ServerLevel owner, CityGenerationDomains.Domain domain, Map<Long, ChunkAccess> prepared) {
        if (stopped || level != owner || !domainIds.contains(domain.id())) return;
        for (long key : observedChunks) {
            ChunkAccess chunk = prepared.get(key);
            if (chunk == null) continue;
            if (chunk.getPos().toLong() != key || chunk.getPersistedStatus() != ChunkStatus.CARVERS)
                throw new IllegalStateException("Physical baseline did not observe the exact original CARVERS chunk");
            if (cells.containsKey(key)) { duplicates++; continue; }
            cells.put(key, new Cell(chunk, surfaces(chunk)));
            originalCaptures++;
        }
        publish();
    }

    /** Called with the exact original native metadata result; no second planner/getter query. */
    public static void nativeSelection(ChunkCoord coordinate, IDimensionInfo provider, BuildingInfo info) {
        CityPhysicalAudit recorder = active;
        if (recorder == null) return;
        try { recorder.captureSelection(coordinate, provider, info); } catch (Throwable error) { recorder.error(error); }
    }
    private synchronized void captureSelection(ChunkCoord coordinate, IDimensionInfo provider, BuildingInfo info) {
        long key = ChunkPos.asLong(coordinate.chunkX(), coordinate.chunkZ());
        if (stopped || level == null || !protectedChunks.contains(key) || provider.getWorld() == null || provider.getWorld().getLevel() != level) return;
        if (info == null || info.provider != provider || !info.coord.equals(coordinate))
            throw new IllegalStateException("Physical capture received a foreign native construction identity");
        Selection selected = new Selection(info.isCity, info.hasBuilding, info.hasDirectStructureAvoidance(), info.profile.getName());
        if (selections.putIfAbsent(key, selected) != null) duplicates++; else nativeSelections++;
        publish();
    }

    /** Called after original native generation, support fill and driver commit all succeeded. */
    public static void completed(CityFoundations.Scope scope, CityFoundations.Result result) {
        CityPhysicalAudit recorder = active;
        if (recorder == null) return;
        try { recorder.captureCompleted(scope, result); } catch (Throwable error) { recorder.error(error); }
    }
    private synchronized void captureCompleted(CityFoundations.Scope scope, CityFoundations.Result result) {
        long key = scope.chunk().getPos().toLong();
        if (stopped || level != scope.level() || !protectedChunks.contains(key)) return;
        Cell cell = cells.get(key);
        if (cell == null || result == null) throw new IllegalStateException("Physical construction has no original prepared capture or foundation result");
        if (cell.planes != null) { duplicates++; return; }
        int[] floors = result.floors(), anchors = result.anchors();
        String[] anchorBlocks = new String[256];
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = z * 16 + x;
            if (anchors[index] != CityFoundations.NO_FLOOR)
                anchorBlocks[index] = id(scope.chunk().getBlockState(position.set(scope.chunk().getPos().getMinBlockX() + x,
                        anchors[index], scope.chunk().getPos().getMinBlockZ() + z)));
        }
        cell.chunk = scope.chunk();
        cell.planes = new Planes(result.kind(), result.groundY(), floors, anchors, anchorBlocks, result.supportedColumns(),
                result.filledBlocks(), result.replacedFluidBlocks(), result.minimumSupportY(), result.maximumFillDepth());
        completions++;
        publish();
    }

    /** Reuse a chunk returned by an already-authorized fixture FULL request; this method requests nothing. */
    public synchronized void observeFull(ChunkAccess chunk) {
        if (stopped || !observedChunks.contains(chunk.getPos().toLong())) return;
        if (!chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL)) throw new IllegalArgumentException("Physical FULL observation is not FULL");
        Cell cell = cells.get(chunk.getPos().toLong());
        if (cell == null) throw new IllegalStateException("Physical FULL observation preceded original CARVERS capture");
        cell.chunk = chunk; observedFulls++; publish();
    }

    /** Scan only after all selected canonical writer batches completed, including later natural/structure writes. */
    public synchronized void finish() {
        try { finishCaptured(); }
        catch (RuntimeException | Error failure) {
            Map<String, Object> failed = new LinkedHashMap<>(finalEvidence);
            failed.put("status", "failed"); failed.put("failure", failure.getClass().getName() + ": " + failure.getMessage());
            finalEvidence = immutable(failed); publish(); throw failure;
        }
    }

    private void finishCaptured() {
        if (stopped || finished || level == null || !level.getServer().isSameThread())
            throw new IllegalStateException("Physical final scan requires its live server thread exactly once");
        Map<String, Object> coordinator = CityGenerationCoordinator.diagnostics(level);
        Set<String> completed = new HashSet<>();
        Object rows = coordinator.get("domains");
        if (rows instanceof List<?> domains) for (Object item : domains)
            if (item instanceof Map<?, ?> domain && "complete".equals(domain.get("phase"))) completed.add(String.valueOf(domain.get("id")));
        if (!completed.containsAll(domainIds)) throw new IllegalStateException("Physical final scan ran before every selected native writer batch completed");
        if (!cells.keySet().equals(observedChunks) || !selections.keySet().equals(protectedChunks)
                || completions != protectedChunks.size() || errorsCount != 0 || duplicates != 0)
            throw new IllegalStateException("Physical native capture is missing, repeated or incomplete");
        Map<String, Object> chunks = new LinkedHashMap<>();
        Map<Long, Planes> plain = new HashMap<>();
        Map<Long, Surface> finalSurfaces = new HashMap<>();
        List<Map<String, Object>> failures = new ArrayList<>();
        long supportColumns = 0, supportBlocks = 0, failedColumns = 0;
        int buildings = 0, streets = 0, excluded = 0, originalWetColumns = 0, finalWetColumns = 0;
        for (long key : sortedKeys(observedChunks)) {
            Cell cell = cells.get(key);
            if (!cell.chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES))
                throw new IllegalStateException("Physical final scan encountered a chunk whose native FEATURES never finished");
            Surface surface = surfaces(cell.chunk); finalSurfaces.put(key, surface);
            Map<String, Object> row = new LinkedHashMap<>();
            ChunkPos position = cell.chunk.getPos(); row.put("chunk_x", position.x); row.put("chunk_z", position.z);
            row.put("protected_city_chunk", protectedChunks.contains(key));
            row.put("terrain", surfaceChanges(cell.original, surface));
            originalWetColumns += wet(cell.original); finalWetColumns += wet(surface);
            if (protectedChunks.contains(key)) {
                Selection selected = selections.get(key); Planes planes = cell.planes; plain.put(key, planes);
                if (selected.city && (!LostCitiesIntegration.PROFILE.equals(selected.profile) || selected.directAvoidance
                        || !(selected.building ? "building" : "street").equals(planes.kind) || planes.supported == 0))
                    throw new IllegalStateException("Native city construction and captured foundation ownership disagree at " + position);
                if (!selected.city && (!"not_constructed".equals(planes.kind) || planes.supported != 0))
                    throw new IllegalStateException("A native excluded structure chunk acquired city foundation support");
                if (!selected.city) excluded++; else if (selected.building) buildings++; else streets++;
                Inspection inspected = inspect(cell.chunk, planes, failures);
                supportColumns += inspected.columns; supportBlocks += inspected.blocks; failedColumns += inspected.failures;
                row.put("native_city", selected.city); row.put("native_building", selected.building);
                row.put("direct_structure_avoidance", selected.directAvoidance);
                row.put("foundation", foundationEvidence(planes, inspected));
            }
            chunks.put(coordinate(key), immutable(row));
        }
        retainedPlanes = Map.copyOf(plain);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", failedColumns == 0 ? "passed" : "failed");
        result.put("all_selected_writer_batches_complete", true);
        result.put("original_anchor_source", "dry full sturdy positions captured in actual CARVERS chunks before every FEATURES operation");
        result.put("support_columns_checked", supportColumns); result.put("support_blocks_checked", supportBlocks);
        result.put("failed_support_columns", failedColumns); result.put("failure_examples", List.copyOf(failures));
        result.put("building_chunks", buildings); result.put("street_chunks", streets); result.put("native_excluded_chunks", excluded);
        result.put("original_surface_wet_columns", originalWetColumns); result.put("final_surface_wet_columns", finalWetColumns);
        result.put("edge_metrics", edges(plain, finalSurfaces)); result.put("chunks", immutable(chunks));
        result.put("surface_metric", "highest dry full sturdy block excluding leaves/logs; water above it; full native columns before FEATURES and after all selected writers, not sampled generator heights");
        result.put("scope", "every column of complete selected protected footprints and their one-chunk writer rim; original floor/anchor planes survive in plain metadata; no extra chunk/FULL requests or tickets");
        finalEvidence = immutable(result); finished = true; publish();
        if (failedColumns != 0) throw new IllegalStateException("Final native city blocks contain " + failedColumns + " broken floor/anchor support columns");
    }

    /** Repeat the exact support proof on an existing same-world rejoin FULL result, without retaining the reopened world. */
    public synchronized Map<String, Object> verifyReopened(ChunkAccess chunk) {
        if (!finished || !chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL))
            throw new IllegalStateException("Reopened physical proof requires the initial completed scan and an existing FULL result");
        Planes planes = retainedPlanes.get(chunk.getPos().toLong());
        if (planes == null) return Map.of("in_scope", false);
        List<Map<String, Object>> failures = new ArrayList<>();
        Inspection inspected = inspect(chunk, planes, failures);
        Map<String, Object> result = Map.of("in_scope", true, "support_columns_checked", inspected.columns,
                "support_blocks_checked", inspected.blocks, "failed_support_columns", inspected.failures,
                "failure_examples", List.copyOf(failures), "passed", inspected.failures == 0);
        reopened.put(coordinate(chunk.getPos().toLong()), result); publish();
        if (inspected.failures != 0) throw new IllegalStateException("Reopened native city support differs from its original floor/anchor proof at " + chunk.getPos());
        return result;
    }

    public Map<String, Object> evidence() { return published; }
    public void stop() {
        synchronized (CityPhysicalAudit.class) { if (active == this) active = null; }
        synchronized (this) { stopped = true; cells.clear(); selections.clear(); level = null; publish(); }
    }

    private Inspection inspect(ChunkAccess chunk, Planes planes, List<Map<String, Object>> examples) {
        int columns = 0, blocks = 0, failures = 0, clearTwo = 0, clearThree = 0, wetClearance = 0;
        int minimum = Integer.MAX_VALUE, maximum = Integer.MIN_VALUE, maximumLocalStep = 0, steepPairs = 0;
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = z * 16 + x, floor = planes.floors[index], anchor = planes.anchors[index];
            if (floor == CityFoundations.NO_FLOOR) {
                if (anchor != CityFoundations.NO_FLOOR) throw new IllegalStateException("A foundation anchor has no native bearing floor");
                continue;
            }
            columns++; minimum = Math.min(minimum, floor); maximum = Math.max(maximum, floor);
            int blockX = chunk.getPos().getMinBlockX() + x, blockZ = chunk.getPos().getMinBlockZ() + z;
            try {
                blocks += CitySupportColumnProof.verify(chunk.getMinBuildHeight(), chunk.getMaxBuildHeight(), floor, anchor,
                        planes.anchorBlocks[index], new CitySupportColumnProof.Column() {
                            private BlockState state(int y) { return chunk.getBlockState(position.set(blockX, y, blockZ)); }
                            @Override public boolean bearingFloor(int y) { return CityFoundations.loadBearingFloor(state(y), chunk, position); }
                            @Override public boolean dryFullSupport(int y) { return CityFoundations.dryAnchor(state(y), chunk, position); }
                            @Override public String blockId(int y) { return id(state(y)); }
                        });
            } catch (IllegalStateException failure) {
                failures++;
                if (examples.size() < MAX_FAILURE_EXAMPLES) examples.add(Map.of("x", blockX, "z", blockZ,
                        "floor_y", floor, "original_anchor_y", anchor, "reason", failure.getMessage()));
            }
            boolean clear = true, dry = true;
            for (int dy = 1; dy <= 3; dy++) {
                if (floor + dy >= chunk.getMaxBuildHeight()) { clear = false; dry = false; }
                else {
                    BlockState state = chunk.getBlockState(position.set(blockX, floor + dy, blockZ));
                    dry &= state.getFluidState().isEmpty(); clear &= state.getCollisionShape(chunk, position).isEmpty() && dry;
                }
                if (dy == 2 && clear) clearTwo++;
            }
            if (clear) clearThree++;
            if (!dry) wetClearance++;
            for (int neighbor : new int[]{x < 15 ? index + 1 : -1, z < 15 ? index + 16 : -1})
                if (neighbor >= 0 && planes.floors[neighbor] != CityFoundations.NO_FLOOR) {
                    int step = Math.abs(floor - planes.floors[neighbor]); maximumLocalStep = Math.max(maximumLocalStep, step);
                    if (step > 1) steepPairs++;
                }
        }
        if (columns != planes.supported) throw new IllegalStateException("Captured native support count differs from its actual floor planes");
        return new Inspection(columns, blocks, failures, clearTwo, clearThree, wetClearance,
                columns == 0 ? CityFoundations.NO_FLOOR : minimum, columns == 0 ? CityFoundations.NO_FLOOR : maximum, maximumLocalStep, steepPairs);
    }

    private static Map<String, Object> foundationEvidence(Planes planes, Inspection inspected) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("kind", planes.kind); row.put("ground_y", planes.ground);
        row.put("native_floor_y_by_zx", Arrays.stream(planes.floors).boxed().toList());
        row.put("original_anchor_y_by_zx", Arrays.stream(planes.anchors).boxed().toList());
        row.put("anchor_blocks_at_native_completion_by_zx", Collections.unmodifiableList(Arrays.asList(planes.anchorBlocks.clone())));
        row.put("supported_columns", planes.supported); row.put("new_foundation_blocks", planes.filled);
        row.put("replaced_fluid_blocks", planes.fluids); row.put("minimum_original_anchor_y", planes.minimum);
        row.put("maximum_anchor_gap_depth", planes.depth); row.put("final_support_blocks_checked", inspected.blocks);
        row.put("failed_support_columns", inspected.failures); row.put("actual_floor_min_y", inspected.minimum);
        row.put("actual_floor_max_y", inspected.maximum); row.put("two_block_clear_columns", inspected.clearTwo);
        row.put("three_block_clear_columns", inspected.clearThree); row.put("wet_clearance_columns", inspected.wet);
        row.put("maximum_adjacent_floor_step", inspected.maximumStep); row.put("adjacent_floor_steps_over_one", inspected.steepPairs);
        return immutable(row);
    }

    private static Surface surfaces(ChunkAccess chunk) {
        int[] solid = new int[256], fluid = new int[256]; Arrays.fill(solid, CityFoundations.NO_FLOOR); Arrays.fill(fluid, CityFoundations.NO_FLOOR);
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = z * 16 + x;
            for (int y = chunk.getMaxBuildHeight() - 1; y >= chunk.getMinBuildHeight(); y--) {
                BlockState state = chunk.getBlockState(position.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z));
                if (fluid[index] == CityFoundations.NO_FLOOR && !state.getFluidState().isEmpty()) fluid[index] = y;
                if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && CityFoundations.dryAnchor(state, chunk, position)) { solid[index] = y; break; }
            }
        }
        return new Surface(solid, fluid);
    }
    private static int wet(Surface surface) {
        int count = 0; for (int i = 0; i < 256; i++) if (surface.fluid[i] > surface.solid[i]) count++; return count;
    }
    private static Map<String, Object> surfaceChanges(Surface original, Surface actual) {
        int cut = 0, fill = 0, largestCut = 0, largestFill = 0, missing = 0;
        for (int i = 0; i < 256; i++) {
            if (original.solid[i] == CityFoundations.NO_FLOOR || actual.solid[i] == CityFoundations.NO_FLOOR) { missing++; continue; }
            int difference = actual.solid[i] - original.solid[i];
            if (difference < 0) { cut++; largestCut = Math.max(largestCut, -difference); }
            if (difference > 0) { fill++; largestFill = Math.max(largestFill, difference); }
        }
        return Map.of("original_surface_y_by_zx", Arrays.stream(original.solid).boxed().toList(),
                "final_surface_y_by_zx", Arrays.stream(actual.solid).boxed().toList(),
                "original_wet_columns", wet(original), "final_wet_columns", wet(actual), "cut_columns", cut,
                "raised_columns", fill, "maximum_cut", largestCut, "maximum_raise", largestFill, "missing_solid_surface_columns", missing);
    }

    private Map<String, Object> edges(Map<Long, Planes> planes, Map<Long, Surface> surface) {
        int boundaries = 0, maximum = 0, wet = 0, streetPairs = 0, steepStreetPairs = 0, maximumStreetStep = 0;
        for (long key : protectedChunks) {
            ChunkPos chunk = new ChunkPos(key); Planes own = planes.get(key);
            for (int side = 0; side < 4; side++) for (int offset = 0; offset < 16; offset++) {
                int x = side == 0 ? 0 : side == 1 ? 15 : offset;
                int z = side == 2 ? 0 : side == 3 ? 15 : offset;
                int dx = side == 0 ? -1 : side == 1 ? 1 : 0, dz = side == 2 ? -1 : side == 3 ? 1 : 0;
                long neighborKey = ChunkPos.asLong(chunk.x + dx, chunk.z + dz);
                int otherX = Math.floorMod(x + dx, 16), otherZ = Math.floorMod(z + dz, 16), floor = own.floors[z * 16 + x];
                if (floor == CityFoundations.NO_FLOOR) continue;
                if (!protectedChunks.contains(neighborKey)) {
                    Surface outside = surface.get(neighborKey); int index = otherZ * 16 + otherX;
                    if (outside == null || outside.solid[index] == CityFoundations.NO_FLOOR) continue;
                    boundaries++; maximum = Math.max(maximum, Math.abs(floor - outside.solid[index]));
                    if (outside.fluid[index] >= floor) wet++;
                } else if ((side == 1 || side == 3) && "street".equals(own.kind)) {
                    Planes other = planes.get(neighborKey); int neighborFloor = other.floors[otherZ * 16 + otherX];
                    if (!"street".equals(other.kind) || neighborFloor == CityFoundations.NO_FLOOR) continue;
                    streetPairs++; int difference = Math.abs(floor - neighborFloor); maximumStreetStep = Math.max(maximumStreetStep, difference);
                    if (difference > 1) steepStreetPairs++;
                }
            }
        }
        return Map.of("city_boundary_columns", boundaries, "maximum_city_floor_to_exterior_surface_step", maximum,
                "exterior_fluid_at_or_above_city_floor_columns", wet, "street_chunk_join_pairs", streetPairs,
                "maximum_street_chunk_join_step", maximumStreetStep, "street_chunk_join_steps_over_one", steepStreetPairs,
                "acceptance", "reported actual grade/water/clearance metrics; parks, stairs and native structures do not share a universal flatness threshold");
    }

    private synchronized void error(Throwable error) {
        errorsCount++;
        if (errors.size() < MAX_ERRORS) {
            String message = error.getClass().getName() + ": " + String.valueOf(error.getMessage());
            errors.add(message.substring(0, Math.min(512, message.length())));
        }
        publish();
    }
    private void publish() {
        Map<String, Object> data = new LinkedHashMap<>(finalEvidence);
        data.put("schema", 1); data.putIfAbsent("status", "capturing"); data.put("protected_chunks", protectedChunks.size());
        data.put("minimum_build_y", minimumBuildY); data.put("maximum_build_y_exclusive", maximumBuildY);
        data.put("selected_domain_ids", domainIds.stream().sorted().toList());
        data.put("observed_city_and_rim_chunks", observedChunks.size()); data.put("captured_original_chunks", originalCaptures);
        data.put("captured_native_selections", nativeSelections);
        data.put("completed_native_foundations", completions); data.put("observed_existing_full_results", observedFulls);
        data.put("additional_chunk_requests", 0); data.put("additional_tickets", 0);
        data.put("duplicates", duplicates); data.put("error_count", errorsCount); data.put("errors", List.copyOf(errors));
        data.put("stopped", stopped); data.put("reopened_chunks", immutable(reopened));
        published = immutable(data);
    }
    private static String id(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(); }
    private static String coordinate(long key) { ChunkPos position = new ChunkPos(key); return position.x + "," + position.z; }
    private static List<Long> sortedKeys(Set<Long> keys) {
        return keys.stream().sorted(Comparator.comparingInt((Long key) -> new ChunkPos(key).z).thenComparingInt(key -> new ChunkPos(key).x)).toList();
    }
    private static Map<String, Object> immutable(Map<String, Object> value) { return Collections.unmodifiableMap(new LinkedHashMap<>(value)); }
    private static final class Cell {
        ChunkAccess chunk; final Surface original; Planes planes;
        Cell(ChunkAccess chunk, Surface original) { this.chunk = chunk; this.original = original; }
    }
    private record Surface(int[] solid, int[] fluid) {}
    private record Selection(boolean city, boolean building, boolean directAvoidance, String profile) {}
    private record Planes(String kind, int ground, int[] floors, int[] anchors, String[] anchorBlocks,
                          int supported, int filled, int fluids, int minimum, int depth) {}
    private record Inspection(int columns, int blocks, int failures, int clearTwo, int clearThree, int wet,
                              int minimum, int maximum, int maximumStep, int steepPairs) {}
}
