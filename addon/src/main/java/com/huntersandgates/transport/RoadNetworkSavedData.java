package com.huntersandgates.transport;

import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.transport.RoadNetworkPlan.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Frozen planning metadata, independent of the physical-city checkpoint.
 * No record in this schema authorizes block writes, travel, or a legacy retrofit.
 */
public final class RoadNetworkSavedData extends SavedData {
    public static final String NAME = "huntersgates_road_network";
    public static final int SCHEMA = 1;
    public static final String DIMENSION = "minecraft:overworld";
    public enum Origin { NEW_CITY_WORLD, EXISTING_WORLD_PLAN_ONLY }

    private final Snapshot snapshot;
    private final String nativeStreetFingerprint;
    private final Origin origin;
    private CompoundTag original;
    private boolean quarantined;
    private boolean unreadableFile;

    private RoadNetworkSavedData(Snapshot snapshot, String nativeStreetFingerprint, Origin origin) {
        this.snapshot = snapshot;
        this.nativeStreetFingerprint = nativeStreetFingerprint;
        this.origin = origin;
    }

    public static RoadNetworkSavedData create(RoadNetworkPlan plan, String nativeStreetFingerprint, Origin origin) {
        if (plan == null || origin == null || !digest(nativeStreetFingerprint))
            throw new IllegalArgumentException("Invalid road checkpoint binding");
        var saved = new RoadNetworkSavedData(plan.snapshot(), nativeStreetFingerprint, origin);
        saved.setDirty();
        return saved;
    }

    public int schema() { return SCHEMA; }
    public boolean healthy() { return !quarantined && !unreadableFile; }
    public String nativeStreetFingerprint() { return nativeStreetFingerprint; }
    public Origin origin() { return origin; }
    public Snapshot snapshot() {
        if (!healthy()) throw new IllegalStateException("Road checkpoint is preserved read-only");
        return snapshot;
    }

    /** Canonical validation uses saved anchors; it never reruns native street or terrain sampling. */
    public RoadNetworkPlan restore(List<Country> countries, CitySitePlan geometry,
                                   CityTerrainSurvey.Result terrain, String currentNativeStreetFingerprint) {
        if (!healthy() || !nativeStreetFingerprint.equals(currentNativeStreetFingerprint))
            throw new IllegalArgumentException("Saved road street policy does not match this world");
        return RoadNetworkPlan.restore(snapshot, countries, geometry, terrain);
    }

    public static RoadNetworkSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            exact(tag, "schema", "dimension", "origin", "native_streets", "policy", "seed", "geometry",
                    "terrain", "anchors", "nodes", "edges", "fingerprint");
            if (integer(tag, "schema") != SCHEMA || integer(tag, "policy") != RoadNetworkPlan.POLICY
                    || !DIMENSION.equals(string(tag, "dimension", 32)))
                throw new IllegalArgumentException("Unknown road checkpoint policy");
            var origin = Origin.valueOf(string(tag, "origin", 32));
            String nativeStreets = hash(tag, "native_streets", false);
            String geometry = hash(tag, "geometry", false);
            String terrain = hash(tag, "terrain", true);
            String fingerprint = hash(tag, "fingerprint", false);
            if (!tag.contains("seed", Tag.TAG_LONG)) throw new IllegalArgumentException("Missing road world seed");

            var anchors = new ArrayList<SiteAnchors>();
            ListTag anchorTags = compounds(tag, "anchors", RoadNetworkPlan.MAX_SITES);
            if (anchorTags.isEmpty()) throw new IllegalArgumentException("Missing road sites");
            for (int i = 0; i < anchorTags.size(); i++) {
                var entry = anchorTags.getCompound(i);
                exact(entry, "country", "city", "junction", "north", "east", "south", "west");
                var key = new SiteKey(integer(entry, "country"), integer(entry, "city"));
                anchors.add(new SiteAnchors(key, new LocalAnchors(anchor(entry, "junction"), anchor(entry, "north"),
                        anchor(entry, "east"), anchor(entry, "south"), anchor(entry, "west"))));
            }

            var nodes = new ArrayList<Node>();
            ListTag nodeTags = compounds(tag, "nodes", RoadNetworkPlan.MAX_NODES);
            if (nodeTags.isEmpty()) throw new IllegalArgumentException("Missing road nodes");
            for (int i = 0; i < nodeTags.size(); i++) {
                var entry = nodeTags.getCompound(i);
                exact(entry, "id", "kind", "country", "city", "x", "z", "admission", "native_candidate");
                nodes.add(new Node(identifier(entry, "id"), NodeKind.valueOf(string(entry, "kind", 32)),
                        integer(entry, "country"), integer(entry, "city"), point(entry),
                        Admission.valueOf(string(entry, "admission", 32)), bool(entry, "native_candidate")));
            }

            var edges = new ArrayList<Edge>();
            ListTag edgeTags = compounds(tag, "edges", RoadNetworkPlan.MAX_EDGES);
            for (int i = 0; i < edgeTags.size(); i++) {
                var entry = edgeTags.getCompound(i);
                exact(entry, "id", "kind", "from", "to", "waypoints", "alternative", "state");
                ListTag pointTags = compounds(entry, "waypoints", RoadNetworkPlan.MAX_WAYPOINTS);
                var points = new ArrayList<Point>();
                for (int p = 0; p < pointTags.size(); p++) {
                    var item = pointTags.getCompound(p);
                    exact(item, "x", "z");
                    points.add(point(item));
                }
                edges.add(new Edge(identifier(entry, "id"), EdgeKind.valueOf(string(entry, "kind", 32)),
                        identifier(entry, "from"), identifier(entry, "to"), points,
                        bool(entry, "alternative"), CorridorState.valueOf(string(entry, "state", 32))));
            }
            var snapshot = new Snapshot(RoadNetworkPlan.POLICY, tag.getLong("seed"), geometry, terrain,
                    anchors, nodes, edges, fingerprint);
            if (!fingerprint.equals(RoadNetworkPlan.fingerprint(snapshot)))
                throw new IllegalArgumentException("Road checkpoint fingerprint mismatch");
            RoadNetworkPlan.validateSnapshotStructure(snapshot);
            var value = new RoadNetworkSavedData(snapshot, nativeStreets, origin);
            value.original = tag.copy();
            return value;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            var value = new RoadNetworkSavedData(null, "", Origin.EXISTING_WORLD_PLAN_ONLY);
            value.original = tag.copy();
            value.quarantined = true;
            return value;
        }
    }

    public static RoadNetworkSavedData unreadableFile() {
        var value = new RoadNetworkSavedData(null, "", Origin.EXISTING_WORLD_PLAN_ONLY);
        value.unreadableFile = true;
        return value;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite an unreadable road checkpoint");
        // A failed world-binding check must preserve the original record too.
        // This immutable schema has no edits requiring a rewrite after loading.
        if (original != null) return original.copy();
        tag.putInt("schema", SCHEMA);
        tag.putString("dimension", DIMENSION);
        tag.putString("origin", origin.name());
        tag.putString("native_streets", nativeStreetFingerprint);
        tag.putInt("policy", snapshot.policy());
        tag.putLong("seed", snapshot.seed());
        tag.putString("geometry", snapshot.geometryFingerprint());
        tag.putString("terrain", snapshot.terrainFingerprint());
        tag.putString("fingerprint", snapshot.fingerprint());
        var anchors = new ListTag();
        for (var site : snapshot.anchors()) {
            var entry = new CompoundTag();
            entry.putInt("country", site.site().countryId());
            entry.putInt("city", site.site().cityId());
            entry.put("junction", anchorTag(site.anchors().junction()));
            entry.put("north", anchorTag(site.anchors().north()));
            entry.put("east", anchorTag(site.anchors().east()));
            entry.put("south", anchorTag(site.anchors().south()));
            entry.put("west", anchorTag(site.anchors().west()));
            anchors.add(entry);
        }
        tag.put("anchors", anchors);
        var nodes = new ListTag();
        for (var node : snapshot.nodes()) {
            var entry = pointTag(node.point());
            entry.putString("id", node.id());
            entry.putString("kind", node.kind().name());
            entry.putInt("country", node.countryId());
            entry.putInt("city", node.cityId());
            entry.putString("admission", node.admission().name());
            entry.putBoolean("native_candidate", node.nativeStreetCandidate());
            nodes.add(entry);
        }
        tag.put("nodes", nodes);
        var edges = new ListTag();
        for (var edge : snapshot.edges()) {
            var entry = new CompoundTag();
            entry.putString("id", edge.id());
            entry.putString("kind", edge.kind().name());
            entry.putString("from", edge.from());
            entry.putString("to", edge.to());
            entry.putBoolean("alternative", edge.alternative());
            entry.putString("state", edge.state().name());
            var points = new ListTag();
            for (var point : edge.waypoints()) points.add(pointTag(point));
            entry.put("waypoints", points);
            edges.add(entry);
        }
        tag.put("edges", edges);
        return tag;
    }

    private static Anchor anchor(CompoundTag parent, String name) {
        if (!(parent.get(name) instanceof CompoundTag tag)) throw new IllegalArgumentException("Missing road anchor");
        exact(tag, "x", "z", "native_candidate");
        return new Anchor(point(tag), bool(tag, "native_candidate"));
    }
    private static CompoundTag anchorTag(Anchor anchor) {
        var tag = pointTag(anchor.point());
        tag.putBoolean("native_candidate", anchor.nativeStreetCandidate());
        return tag;
    }
    private static Point point(CompoundTag tag) { return new Point(integer(tag, "x"), integer(tag, "z")); }
    private static CompoundTag pointTag(Point point) {
        var tag = new CompoundTag(); tag.putInt("x", point.x()); tag.putInt("z", point.z()); return tag;
    }
    private static int integer(CompoundTag tag, String name) {
        if (!tag.contains(name, Tag.TAG_INT)) throw new IllegalArgumentException("Missing road integer " + name);
        return tag.getInt(name);
    }
    private static boolean bool(CompoundTag tag, String name) {
        if (!tag.contains(name, Tag.TAG_BYTE) || tag.getByte(name) < 0 || tag.getByte(name) > 1)
            throw new IllegalArgumentException("Invalid road flag " + name);
        return tag.getBoolean(name);
    }
    private static String string(CompoundTag tag, String name, int maximum) {
        if (!tag.contains(name, Tag.TAG_STRING)) throw new IllegalArgumentException("Missing road string " + name);
        String value = tag.getString(name);
        if (value.length() > maximum) throw new IllegalArgumentException("Oversized road string " + name);
        return value;
    }
    private static String identifier(CompoundTag tag, String name) {
        String value = string(tag, name, RoadNetworkPlan.MAX_ID_LENGTH);
        if (value.isEmpty() || !value.matches("[a-zA-Z0-9_:/.-]+"))
            throw new IllegalArgumentException("Invalid road identifier " + name);
        return value;
    }
    private static boolean digest(String value) { return value != null && value.matches("[0-9a-f]{64}"); }
    private static String hash(CompoundTag tag, String name, boolean emptyAllowed) {
        String value = string(tag, name, 64);
        if (!(emptyAllowed && value.isEmpty()) && !digest(value))
            throw new IllegalArgumentException("Invalid road identity " + name);
        return value;
    }
    private static void exact(CompoundTag tag, String... names) {
        if (!tag.getAllKeys().equals(Set.of(names))) throw new IllegalArgumentException("Unknown or missing road fields");
    }
    private static ListTag compounds(CompoundTag tag, String name, int maximum) {
        if (!(tag.get(name) instanceof ListTag list) || list.size() > maximum
                || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid bounded road list " + name);
        return list;
    }
}
