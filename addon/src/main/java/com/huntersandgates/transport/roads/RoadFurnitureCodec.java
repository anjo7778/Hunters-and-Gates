package com.huntersandgates.transport.roads;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** Strict native NBT for the frozen street furniture inside the road checkpoint. */
final class RoadFurnitureCodec {
    private RoadFurnitureCodec() {}
    static CompoundTag write(RoadFurniturePlan.Snapshot snapshot) {
        var root = new CompoundTag(); root.putInt("policy", snapshot.policy()); root.putString("road", snapshot.road());
        root.putString("infrastructure", snapshot.infrastructure()); root.putString("fingerprint", snapshot.fingerprint());
        var labels = new ListTag(); new TreeMap<>(snapshot.labels()).forEach((key, label) -> {
            var entry = new CompoundTag(); entry.putString("key", key); entry.putString("label", label); labels.add(entry);
        }); root.put("labels", labels);
        var signals = new ListTag();
        for (var signal : snapshot.signals()) {
            var entry = new CompoundTag(); entry.putInt("x", signal.junction().x()); entry.putInt("z", signal.junction().z()); entry.putInt("ground", signal.groundY());
            var heads = new ListTag(); for (var head : signal.heads()) {
                var h = new CompoundTag(); h.putInt("x", head.point().x()); h.putInt("z", head.point().z()); h.putInt("ground", head.groundY()); h.putString("approach", head.approach().getName()); heads.add(h);
            } entry.put("heads", heads); signals.add(entry);
        } root.put("signals", signals);
        var signs = new ListTag(); for (var sign : snapshot.signs()) {
            var entry = new CompoundTag(); entry.putString("id", sign.id()); entry.putInt("x", sign.point().x()); entry.putInt("z", sign.point().z());
            entry.putInt("y", sign.y()); entry.putString("facing", sign.facing().getName()); var lines = new ListTag();
            sign.lines().forEach(line -> lines.add(StringTag.valueOf(line))); entry.put("lines", lines); signs.add(entry);
        } root.put("signs", signs); return root;
    }
    static RoadFurniturePlan.Snapshot read(CompoundTag root) {
        keys(root, "policy", "road", "infrastructure", "fingerprint", "labels", "signals", "signs");
        Map<String, String> labels = new TreeMap<>();
        for (Tag tag : list(root, "labels", 320, Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag; keys(entry, "key", "label");
            if (labels.putIfAbsent(string(entry, "key", 32), string(entry, "label", 48)) != null) throw new IllegalArgumentException("Duplicate frozen road label");
        }
        var signals = new ArrayList<RoadFurniturePlan.Signal>();
        for (Tag tag : list(root, "signals", RoadFurniturePlan.MAX_SIGNALS, Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag; keys(entry, "x", "z", "ground", "heads"); var heads = new ArrayList<RoadFurniturePlan.Head>();
            for (Tag item : list(entry, "heads", 4, Tag.TAG_COMPOUND)) {
                var h = (CompoundTag) item; keys(h, "x", "z", "ground", "approach");
                heads.add(new RoadFurniturePlan.Head(new Point(integer(h, "x"), integer(h, "z")), integer(h, "ground"), direction(h, "approach")));
            }
            signals.add(new RoadFurniturePlan.Signal(new Point(integer(entry, "x"), integer(entry, "z")), integer(entry, "ground"), heads));
        }
        var signs = new ArrayList<RoadFurniturePlan.Sign>();
        for (Tag tag : list(root, "signs", RoadFurniturePlan.MAX_SIGNS, Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag; keys(entry, "id", "x", "z", "y", "facing", "lines");
            List<String> lines = new ArrayList<>(); for (Tag line : list(entry, "lines", 4, Tag.TAG_STRING)) lines.add(line.getAsString());
            signs.add(new RoadFurniturePlan.Sign(string(entry, "id", 160), new Point(integer(entry, "x"), integer(entry, "z")), integer(entry, "y"), direction(entry, "facing"), lines));
        }
        var snapshot = new RoadFurniturePlan.Snapshot(integer(root, "policy"), string(root, "road", 64), string(root, "infrastructure", 64),
                labels, signals, signs, string(root, "fingerprint", 64));
        if (!RoadFurniturePlan.fingerprint(snapshot).equals(snapshot.fingerprint())) throw new IllegalArgumentException("Road furniture checksum changed");
        return snapshot;
    }
    private static void keys(CompoundTag tag, String... keys) { if (!tag.getAllKeys().equals(Set.of(keys))) throw new IllegalArgumentException("Unexpected road furniture fields"); }
    private static int integer(CompoundTag tag, String key) { if (!tag.contains(key, Tag.TAG_INT)) throw new IllegalArgumentException("Expected road furniture integer"); return tag.getInt(key); }
    private static String string(CompoundTag tag, String key, int limit) {
        if (!tag.contains(key, Tag.TAG_STRING)) throw new IllegalArgumentException("Expected road furniture text"); String value = tag.getString(key);
        if (value.isEmpty() || value.length() > limit) throw new IllegalArgumentException("Invalid road furniture text"); return value;
    }
    private static Direction direction(CompoundTag tag, String key) {
        Direction direction = Direction.byName(string(tag, key, 8));
        if (direction == null || !direction.getAxis().isHorizontal()) throw new IllegalArgumentException("Invalid road furniture direction"); return direction;
    }
    private static ListTag list(CompoundTag tag, String key, int max, int type) {
        if (!tag.contains(key, Tag.TAG_LIST)) throw new IllegalArgumentException("Expected road furniture list"); ListTag list = (ListTag) tag.get(key);
        if (list.size() > max || !list.isEmpty() && list.getElementType() != type) throw new IllegalArgumentException("Invalid road furniture list"); return list;
    }
}
