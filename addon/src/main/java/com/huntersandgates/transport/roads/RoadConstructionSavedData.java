package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Exact bounded construction metadata; malformed and future data remains preserved verbatim. */
public final class RoadConstructionSavedData extends SavedData {
    public static final String NAME = "huntersgates_road_construction";
    public static final int SCHEMA = 1;
    public static final int MAX_COMPLETED_CHUNKS = 1_048_576;
    private final RoadConstructionPlan.Snapshot snapshot;
    private final RoadFurniturePlan.Snapshot furniture;
    private final CompoundTag original;
    private final TreeSet<Long> completed;
    private RoadConstructionSavedData(RoadConstructionPlan.Snapshot snapshot, RoadFurniturePlan.Snapshot furniture, CompoundTag original, TreeSet<Long> completed) {
        this.snapshot = snapshot; this.furniture = furniture; this.original = original == null ? null : original.copy(); this.completed = completed;
    }
    public static RoadConstructionSavedData create(RoadConstructionPlan plan) {
        return create(plan, null);
    }
    public static RoadConstructionSavedData create(RoadConstructionPlan plan, RoadFurniturePlan furniture) {
        if (furniture != null && !furniture.snapshot().road().equals(plan.fingerprint())) throw new IllegalArgumentException("Furniture belongs to another road plan");
        var data = new RoadConstructionSavedData(plan.snapshot(), furniture == null ? null : furniture.snapshot(), null, new TreeSet<>()); data.setDirty(); return data;
    }
    public static RoadConstructionSavedData unreadableFile() { return new RoadConstructionSavedData(null, null, null, new TreeSet<>()); }
    public boolean healthy() { return snapshot != null; }
    public RoadConstructionPlan.Snapshot snapshot() { if (!healthy()) throw new IllegalStateException("Construction checkpoint is quarantined"); return snapshot; }
    public Optional<RoadFurniturePlan.Snapshot> furniture() { return Optional.ofNullable(furniture); }
    public boolean completed(int x, int z) { return healthy() && completed.contains(ChunkPos.asLong(x, z)); }
    public int completedChunks() { return completed.size(); }
    public void markComplete(int x, int z, RoadConstructionPlan plan) {
        if (!healthy() || !snapshot.fingerprint().equals(plan.fingerprint()) || !plan.reservesChunk(x, z))
            throw new IllegalArgumentException("Completion does not belong to this road checkpoint");
        long key = ChunkPos.asLong(x, z);
        if (!completed.contains(key) && completed.size() >= MAX_COMPLETED_CHUNKS) throw new IllegalStateException("Road completion budget exceeded");
        if (completed.add(key)) setDirty();
    }
    public RoadConstructionPlan restore(RoadNetworkPlan graph, CitySitePlan geometry, CityTerrainSurvey.Result terrain,
                                        List<RoadConstructionPlan.AccessSpur> access, List<RoadConstructionPlan.LocalStreet> streets) {
        var plan = RoadConstructionPlan.restore(snapshot(), graph, geometry, terrain, access, streets);
        for (long key : completed) if (!plan.reservesChunk(ChunkPos.getX(key), ChunkPos.getZ(key)))
            throw new IllegalArgumentException("Saved completion lies outside road construction");
        return plan;
    }

    public static RoadConstructionSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag original = tag.copy();
        try {
            keys(tag, "schema", "policy", "dimension", "graph", "geometry", "terrain", "survey_policy", "survey_cell_size", "access", "streets", "samples", "city_grades", "vertices", "spans", "fingerprint", "completed", "furniture");
            if (integer(tag, "schema") != SCHEMA || integer(tag, "policy") != RoadConstructionPlan.POLICY
                    || !string(tag, "dimension", 64).equals("minecraft:overworld")) throw new IllegalArgumentException("Unknown road construction schema");
            List<RoadConstructionPlan.AccessSpur> access = new ArrayList<>();
            for (Tag item : list(tag, "access", RoadConstructionPlan.MAX_ACCESS)) {
                CompoundTag value = (CompoundTag) item; keys(value, "id", "country", "city", "ground", "points");
                int[] points = integers(value, "points", RoadConstructionPlan.MAX_PATH_POINTS * 2, 2);
                var path = new ArrayList<Point>(); for (int i = 0; i < points.length; i += 2) path.add(new Point(points[i], points[i + 1]));
                if (path.isEmpty()) throw new IllegalArgumentException("Empty road access");
                access.add(new RoadConstructionPlan.AccessSpur(string(value, "id", 128), new SiteKey(integer(value, "country"), integer(value, "city")),
                        path.getLast(), integer(value, "ground"), path));
            }
            var streets = new ArrayList<RoadConstructionPlan.LocalStreet>();
            int[] a = integers(tag, "streets", RoadConstructionPlan.MAX_RAW_SEGMENTS * 6, 6);
            for (int i = 0; i < a.length; i += 6) streets.add(new RoadConstructionPlan.LocalStreet(new SiteKey(a[i], a[i + 1]), new Point(a[i + 2], a[i + 3]), new Point(a[i + 4], a[i + 5])));
            var samples = new ArrayList<RoadConstructionPlan.SurveyPoint>();
            a = integers(tag, "samples", RoadConstructionPlan.MAX_TERRAIN_SAMPLES * 4, 4);
            for (int i = 0; i < a.length; i += 4) samples.add(new RoadConstructionPlan.SurveyPoint(new Point(a[i], a[i + 1]), a[i + 2], a[i + 3]));
            var grades = new ArrayList<RoadConstructionPlan.CityGrade>();
            a = integers(tag, "city_grades", 288 * 3, 3);
            for (int i = 0; i < a.length; i += 3) grades.add(new RoadConstructionPlan.CityGrade(new SiteKey(a[i], a[i + 1]), a[i + 2]));
            var vertices = new ArrayList<RoadConstructionPlan.Vertex>();
            a = integers(tag, "vertices", RoadConstructionPlan.MAX_POINTS * 3, 3);
            for (int i = 0; i < a.length; i += 3) vertices.add(new RoadConstructionPlan.Vertex(new Point(a[i], a[i + 1]), a[i + 2]));
            var spans = new ArrayList<RoadConstructionPlan.Span>();
            a = integers(tag, "spans", RoadConstructionPlan.MAX_SEGMENTS * 2, 2);
            for (int i = 0; i < a.length; i += 2) spans.add(new RoadConstructionPlan.Span(a[i], a[i + 1]));
            var snapshot = new RoadConstructionPlan.Snapshot(integer(tag, "policy"), string(tag, "graph", 64), string(tag, "geometry", 64),
                    string(tag, "terrain", 64), new RoadConstructionPlan.SurveyPolicy(string(tag, "survey_policy", 64), integer(tag, "survey_cell_size")),
                    access, streets, samples, grades, vertices, spans, string(tag, "fingerprint", 64));
            RoadConstructionPlan.validate(snapshot);
            if (!tag.contains("furniture", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing frozen road furniture");
            var furniture = tag.getCompound("furniture").isEmpty() ? null : RoadFurnitureCodec.read(tag.getCompound("furniture"));
            if (furniture != null && !furniture.road().equals(snapshot.fingerprint())) throw new IllegalArgumentException("Road furniture changed its physical plan");
            if (!tag.contains("completed", Tag.TAG_LONG_ARRAY)) throw new IllegalArgumentException("Missing road completion array");
            long[] complete = tag.getLongArray("completed");
            if (complete.length > MAX_COMPLETED_CHUNKS) throw new IllegalArgumentException("Oversized road completion ledger");
            var completed = new TreeSet<Long>(); long previous = Long.MIN_VALUE;
            for (int i = 0; i < complete.length; i++) {
                long key = complete[i];
                if (i > 0 && key <= previous || Math.abs((long) ChunkPos.getX(key)) > 125_001 || Math.abs((long) ChunkPos.getZ(key)) > 125_001)
                    throw new IllegalArgumentException("Noncanonical road completion coordinate");
                completed.add(key); previous = key;
            }
            return new RoadConstructionSavedData(snapshot, furniture, original, completed);
        } catch (IllegalArgumentException | IndexOutOfBoundsException invalid) {
            return new RoadConstructionSavedData(null, null, original, new TreeSet<>());
        }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (!healthy()) {
            if (original == null) throw new IllegalStateException("An unreadable road file cannot be replaced");
            return original.copy();
        }
        tag.putInt("schema", SCHEMA); tag.putInt("policy", snapshot.policy()); tag.putString("dimension", "minecraft:overworld");
        tag.putString("graph", snapshot.graph()); tag.putString("geometry", snapshot.geometry()); tag.putString("terrain", snapshot.terrain());
        tag.putString("survey_policy", snapshot.surveyPolicy().interpolation()); tag.putInt("survey_cell_size", snapshot.surveyPolicy().cellSize());
        tag.put("furniture", furniture == null ? new CompoundTag() : RoadFurnitureCodec.write(furniture));
        tag.putString("fingerprint", snapshot.fingerprint()); ListTag access = new ListTag();
        for (var spur : snapshot.access()) {
            var item = new CompoundTag(); item.putString("id", spur.id()); item.putInt("country", spur.city().countryId()); item.putInt("city", spur.city().cityId());
            item.putInt("ground", spur.groundY()); int[] points = new int[spur.waypoints().size() * 2]; int n = 0;
            for (Point point : spur.waypoints()) { points[n++] = point.x(); points[n++] = point.z(); }
            item.putIntArray("points", points); access.add(item);
        }
        tag.put("access", access); int[] values = new int[snapshot.streets().size() * 6]; int n = 0;
        for (var street : snapshot.streets()) { values[n++] = street.city().countryId(); values[n++] = street.city().cityId(); values[n++] = street.first().x(); values[n++] = street.first().z(); values[n++] = street.second().x(); values[n++] = street.second().z(); }
        tag.putIntArray("streets", values); values = new int[snapshot.samples().size() * 4]; n = 0;
        for (var sample : snapshot.samples()) { values[n++] = sample.point().x(); values[n++] = sample.point().z(); values[n++] = sample.oceanFloor(); values[n++] = sample.surface(); }
        tag.putIntArray("samples", values); values = new int[snapshot.cityGrades().size() * 3]; n = 0;
        for (var grade : snapshot.cityGrades()) { values[n++] = grade.city().countryId(); values[n++] = grade.city().cityId(); values[n++] = grade.groundY(); }
        tag.putIntArray("city_grades", values); values = new int[snapshot.vertices().size() * 3]; n = 0;
        for (var vertex : snapshot.vertices()) { values[n++] = vertex.point().x(); values[n++] = vertex.point().z(); values[n++] = vertex.halfY(); }
        tag.putIntArray("vertices", values); values = new int[snapshot.spans().size() * 2]; n = 0;
        for (var span : snapshot.spans()) { values[n++] = span.from(); values[n++] = span.to(); }
        tag.putIntArray("spans", values); tag.putLongArray("completed", completed.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
    private static void keys(CompoundTag tag, String... keys) {
        if (!tag.getAllKeys().equals(Set.of(keys))) throw new IllegalArgumentException("Unexpected road checkpoint fields");
    }
    private static int integer(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Expected integer " + key); return tag.getInt(key);
    }
    private static String string(CompoundTag tag, String key, int max) {
        if (!tag.contains(key, Tag.TAG_STRING)) throw new IllegalArgumentException("Expected string " + key);
        String value = tag.getString(key); if (value.isEmpty() || value.length() > max) throw new IllegalArgumentException("Invalid string " + key); return value;
    }
    private static int[] integers(CompoundTag tag, String key, int max, int stride) {
        if (!tag.contains(key, Tag.TAG_INT_ARRAY)) throw new IllegalArgumentException("Expected integer array " + key);
        int[] values = tag.getIntArray(key); if (values.length > max || values.length % stride != 0) throw new IllegalArgumentException("Invalid array " + key); return values;
    }
    private static ListTag list(CompoundTag tag, String key, int max) {
        if (!tag.contains(key, Tag.TAG_LIST)) throw new IllegalArgumentException("Expected list " + key);
        ListTag values = (ListTag) tag.get(key);
        if (values.size() > max || !values.isEmpty() && values.getElementType() != Tag.TAG_COMPOUND) throw new IllegalArgumentException("Invalid list " + key);
        return values;
    }
}
