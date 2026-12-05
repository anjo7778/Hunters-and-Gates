package com.huntersandgates.dungeon.suppression;

import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Optional new file; unknown data stays verbatim and cannot authorize entry. */
public final class SuppressionGateSavedData extends SavedData {
    public static final String NAME = "huntersgates_suppression_gates";
    private SuppressionGatePolicy policy;
    private final CompoundTag raw;
    private final boolean unreadable;
    private SuppressionGateSavedData(SuppressionGatePolicy policy, CompoundTag raw, boolean unreadable) {
        this.policy = policy; this.raw = raw; this.unreadable = unreadable;
    }
    public static SuppressionGateSavedData adopt(long seed) {
        var value = new SuppressionGateSavedData(SuppressionGatePolicy.adopt(seed), null, false);
        value.setDirty(); return value;
    }
    public static SuppressionGateSavedData unreadable() { return new SuppressionGateSavedData(null, null, true); }
    public boolean healthy(long seed) { return policy != null && raw == null && !unreadable && policy.worldSeed() == seed; }
    public SuppressionGatePolicy policy() {
        if (policy == null || raw != null || unreadable) throw new IllegalStateException("Suppression policy is read-only");
        return policy;
    }
    public void change(SuppressionGatePolicy expected, boolean enabled) {
        if (expected == null || expected != policy || !healthy(expected.worldSeed()))
            throw new IllegalStateException("Suppression policy changed or is unavailable");
        var next = expected.withEnabled(enabled);
        if (next != expected) { policy = next; setDirty(); }
    }
    public static SuppressionGateSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        if (root.getAllKeys().equals(Set.of("schema", "world_seed", "revision", "enabled"))
                && root.contains("schema", Tag.TAG_INT) && root.getInt("schema") == 1
                && root.contains("world_seed", Tag.TAG_LONG) && root.contains("revision", Tag.TAG_LONG)
                && root.getLong("revision") >= 1 && root.contains("enabled", Tag.TAG_BYTE)
                && (root.getByte("enabled") == 0 || root.getByte("enabled") == 1))
            return new SuppressionGateSavedData(new SuppressionGatePolicy(root.getLong("world_seed"),
                    root.getLong("revision"), root.getBoolean("enabled")), null, false);
        return new SuppressionGateSavedData(null, root.copy(), false);
    }
    @Override public CompoundTag save(CompoundTag ignored, HolderLookup.Provider registries) {
        if (unreadable) throw new IllegalStateException("Cannot replace an unreadable suppression policy file");
        if (raw != null) return raw.copy();
        var root = new CompoundTag(); root.putInt("schema", 1); root.putLong("world_seed", policy.worldSeed());
        root.putLong("revision", policy.revision()); root.putBoolean("enabled", policy.enabled()); return root;
    }
}
