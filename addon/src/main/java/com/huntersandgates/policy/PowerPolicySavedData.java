package com.huntersandgates.policy;

import com.huntersandgates.platform.PowerCatalog;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** One overworld policy and ownership index for all dimensions and offline characters. */
public final class PowerPolicySavedData extends SavedData {
    public static final String NAME = "huntersgates_world_powers";
    static final int SCHEMA = 1;
    private PowerPolicy policy;
    private int sharedProgressionVersion;
    private int sansRangedVersion;
    private CompoundTag originalFields;
    private final java.util.Map<PowerHolder,CompoundTag> originalHolderFields = new java.util.HashMap<>();
    private final PowerOwnership ownership = new PowerOwnership();
    private long revision;
    private boolean legacyUniqueBlocked;
    private CompoundTag quarantined;
    private boolean unreadableFile;

    public PowerPolicySavedData(PowerPolicy policy, boolean legacyUniqueBlocked) {
        this.policy = policy;
        this.legacyUniqueBlocked = legacyUniqueBlocked;
        setDirty();
    }

    // Only called by the creation factory. Loaded saves never opt in implicitly.
    void newJudgmentWorld() {
        sharedProgressionVersion = 1;
        sansRangedVersion = 1;
        setDirty();
    }
    java.util.UUID judgmentReceipt(PowerHolder holder) {
        var row = originalHolderFields.get(holder);
        return row != null && row.hasUUID("judgment_initial") ? row.getUUID("judgment_initial") : null;
    }
    void recordJudgment(PowerHolder holder, java.util.UUID receipt) {
        writable();
        if (holder.npc() || !ownership.families(holder).contains("sans") || judgmentReceipt(holder) != null)
            throw new IllegalStateException("Invalid initial Judgment receipt");
        originalHolderFields.computeIfAbsent(holder, key -> new CompoundTag()).putUUID("judgment_initial", receipt);
        changed();
    }
    CompoundTag judgmentHistory(PowerHolder holder) {
        var row = originalHolderFields.get(holder);
        return row == null ? new CompoundTag() : row.getCompound("judgment_history").copy();
    }
    void witness(PowerHolder holder, UUIDKey key) {
        var row = originalHolderFields.get(holder);
        if (row == null || !healthy() || !key.receipt().equals(judgmentReceipt(holder))) return;
        var history = row.getCompound("judgment_history");
        var entries = history.getCompound(key.kind());
        int limit = com.huntersandgates.families.sans.ranged.JudgmentDevelopment.historyLimit(key.kind());
        if (entries.size() >= limit || entries.contains(key.source().toString())) return;
        entries.putUUID(key.source().toString(),key.receipt());
        history.put(key.kind(),entries);
        row.put("judgment_history",history);
        setDirty();
    }
    record UUIDKey(java.util.UUID receipt,String kind,java.util.UUID source) {}
    public PowerPolicy policy() { return policy; }
    public int sharedProgressionVersion() { return sharedProgressionVersion; }
    /** Metadata only; every actor still needs completed native custody/migration. */
    public int sansRangedVersion() { return sansRangedVersion; }
    public long revision() { return revision; }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean legacyUniqueBlocked() { return legacyUniqueBlocked; }
    PowerOwnership ownership() { return ownership; }

    void changePolicy(PowerPolicy next) {
        writable();
        policy = next;
        changed();
    }
    void reconcileCatalog() {
        if (!healthy()) return;
        var merged = policy.withCatalogDefaults(PowerCatalog.get());
        if (!merged.equals(policy)) changePolicy(merged);
    }
    boolean observe(PowerHolder holder, String family) {
        if (ownership.families(holder).contains(family)) return false;
        writable();
        if (!ownership.observe(holder, family)) return false;
        changed(); return true;
    }
    boolean replace(PowerHolder holder, String family) {
        if (ownership.soleFamily(holder).filter(family::equals).isPresent()) return false;
        writable();
        if (!ownership.replace(holder, family)) return false;
        changed(); return true;
    }
    boolean transfer(PowerHolder entity, PowerHolder hunter, String family) {
        writable();
        if (!ownership.transfer(entity, hunter, family)) return false;
        changed(); return true;
    }
    boolean markIncompleteOwnership() {
        if (legacyUniqueBlocked) return false;
        // A saturated revision is already read-only; it cannot permit another acquisition.
        if (!healthy() || revision == Long.MAX_VALUE) return false;
        legacyUniqueBlocked = true; changed(); return true;
    }
    private void writable() {
        if (!healthy()) throw new IllegalStateException("Saved world power policy is quarantined");
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("World policy revision is exhausted");
    }
    private void changed() { revision++; setDirty(); }

    public static PowerPolicySavedData load(CompoundTag saved, HolderLookup.Provider registries) {
        try {
            require(saved, "schema", Tag.TAG_INT);
            int ranged = com.huntersandgates.families.sans.ranged.RangedWorldVersion.read(saved);
            require(saved, "revision", Tag.TAG_LONG);
            require(saved, "legacy_unique_blocked", Tag.TAG_BYTE);
            require(saved, "policy_json", Tag.TAG_STRING);
            require(saved, "holdings", Tag.TAG_LIST);
            if (saved.getLong("revision") < 0 || (saved.getByte("legacy_unique_blocked") != 0
                    && saved.getByte("legacy_unique_blocked") != 1)) throw new IllegalArgumentException("Invalid policy metadata");
            var result = new PowerPolicySavedData(PowerPolicyCodec.read(saved.getString("policy_json")), saved.getBoolean("legacy_unique_blocked"));
            result.revision = saved.getLong("revision");
            result.sansRangedVersion = ranged;
            result.originalFields = saved.copy();
            result.sharedProgressionVersion = com.huntersandgates.progression.SharedProgressionAdoption.version(saved);
            var entries = (ListTag) saved.get("holdings");
            if (entries.size() > PowerOwnership.MAX_HOLDERS || (!entries.isEmpty() && entries.getElementType() != Tag.TAG_COMPOUND)) {
                throw new IllegalArgumentException("Invalid ownership list");
            }
            var holders = new HashSet<PowerHolder>();
            for (Tag raw : entries) {
                var entry = (CompoundTag) raw;
                require(entry, "holder", Tag.TAG_STRING); require(entry, "families", Tag.TAG_LIST);
                var holder = PowerHolder.parse(entry.getString("holder"));
                if (!holders.add(holder)) throw new IllegalArgumentException("Duplicate power holder");
                result.originalHolderFields.put(holder,entry.copy());
                var families = (ListTag) entry.get("families");
                if (families.isEmpty() || families.size() > PowerOwnership.MAX_FAMILIES_PER_HOLDER
                        || families.getElementType() != Tag.TAG_STRING) throw new IllegalArgumentException("Invalid holder families");
                for (Tag family : families) {
                    if (!result.ownership.observe(holder, family.getAsString())) throw new IllegalArgumentException("Duplicate saved family");
                }
            }
            result.setDirty(false);
            // Reconcile while the original tag is available to the quarantine path.
            // A saturated revision or catalog overflow must preserve that original tag.
            result.reconcileCatalog();
            return result;
        } catch (RuntimeException invalid) {
            var result = new PowerPolicySavedData(PowerPolicy.defaults(), true);
            result.quarantined = saved.copy();
            result.setDirty(false);
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable world power data and disabled policy changes/acquisition: {}", invalid.getMessage());
            return result;
        }
    }

    static PowerPolicySavedData unreadableFile() {
        var result = new PowerPolicySavedData(PowerPolicy.defaults(), true);
        result.unreadableFile = true;
        result.setDirty(false);
        return result;
    }

    @Override public CompoundTag save(CompoundTag saved, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Do not overwrite an unreadable policy file");
        // Preserve unrelated typed extension fields rather than reconstructing
        // a lossy subset of the original world record. Known owned fields
        // below are written from their current validated owners.
        if (originalFields != null) saved.merge(originalFields.copy());
        saved.putInt("schema", sansRangedVersion > 0
                ? com.huntersandgates.families.sans.ranged.RangedWorldVersion.RANGED_POLICY_SCHEMA : SCHEMA);
        if (sansRangedVersion > 0) saved.putInt(
                com.huntersandgates.families.sans.ranged.RangedWorldVersion.KEY, sansRangedVersion);
        if (sharedProgressionVersion > 0) saved.putInt(com.huntersandgates.progression.SharedProgressionWorldPolicy.SAVED_VERSION, sharedProgressionVersion);
        saved.putLong("revision", revision);
        saved.putBoolean("legacy_unique_blocked", legacyUniqueBlocked);
        saved.putString("policy_json", PowerPolicyCodec.write(policy));
        var holders = new ListTag();
        ownership.snapshot().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey(java.util.Comparator.comparing(PowerHolder::key))).forEach(entry -> {
            var original = originalHolderFields.get(entry.getKey());
            var value = original == null ? new CompoundTag() : original.copy();
            value.putString("holder", entry.getKey().key());
            var families = new ListTag();
            entry.getValue().stream().sorted().forEach(family -> families.add(StringTag.valueOf(family)));
            value.put("families", families); holders.add(value);
        });
        saved.put("holdings", holders);
        return saved;
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid world power field: " + key);
    }
}
