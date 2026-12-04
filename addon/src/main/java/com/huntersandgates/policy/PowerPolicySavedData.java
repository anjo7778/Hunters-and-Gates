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
    static final int SCHEMA = 2;
    private PowerPolicy policy;
    private final PowerOwnership ownership = new PowerOwnership();
    private AuthorityLedger authority = new AuthorityLedger();
    private long revision;
    private boolean legacyUniqueBlocked;
    private CompoundTag quarantined;
    private boolean unreadableFile;

    public PowerPolicySavedData(PowerPolicy policy, boolean legacyUniqueBlocked) {
        this.policy = policy;
        this.legacyUniqueBlocked = legacyUniqueBlocked;
        setDirty();
    }

    public PowerPolicy policy() { return policy; }
    public long revision() { return revision; }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean legacyUniqueBlocked() { return legacyUniqueBlocked; }
    PowerOwnership ownership() { return ownership; }
    AuthorityLedger authority() { return authority; }
    boolean authorityTransaction(java.util.function.Predicate<AuthorityLedger> transaction) {
        writable();
        // Keep the previous durable journal intact if a transaction throws or declines.
        var candidate = AuthorityLedger.decode(authority.fragmentRows(), authority.questRows());
        if (!transaction.test(candidate)) return false;
        authority = candidate; changed(); return true;
    }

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
            int schema = saved.getInt("schema");
            if (schema != 1 && schema != SCHEMA) throw new IllegalArgumentException("Unknown world policy schema");
            if (schema == 1 && (saved.contains("authority_fragments") || saved.contains("authority_quests")))
                throw new IllegalArgumentException("Authority journal has inconsistent world schema");
            require(saved, "revision", Tag.TAG_LONG);
            require(saved, "legacy_unique_blocked", Tag.TAG_BYTE);
            require(saved, "policy_json", Tag.TAG_STRING);
            require(saved, "holdings", Tag.TAG_LIST);
            if (saved.getLong("revision") < 0 || (saved.getByte("legacy_unique_blocked") != 0
                    && saved.getByte("legacy_unique_blocked") != 1)) throw new IllegalArgumentException("Invalid policy metadata");
            var result = new PowerPolicySavedData(PowerPolicyCodec.read(saved.getString("policy_json")), saved.getBoolean("legacy_unique_blocked"));
            result.revision = saved.getLong("revision");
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
                var families = (ListTag) entry.get("families");
                if (families.isEmpty() || families.size() > PowerOwnership.MAX_FAMILIES_PER_HOLDER
                        || families.getElementType() != Tag.TAG_STRING) throw new IllegalArgumentException("Invalid holder families");
                for (Tag family : families) {
                    if (!result.ownership.observe(holder, family.getAsString())) throw new IllegalArgumentException("Duplicate saved family");
                }
            }
            if (schema >= 2) {
                require(saved, "authority_fragments", Tag.TAG_LIST);
                require(saved, "authority_quests", Tag.TAG_LIST);
                result.authority = AuthorityLedger.decode(rows(saved, "authority_fragments"), rows(saved, "authority_quests"));
            }
            result.setDirty(false);
            // Reconcile while the original tag is available to the quarantine path.
            // A saturated revision or catalog overflow must preserve that original tag.
            result.reconcileCatalog();
            if (schema == 1) result.setDirty();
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
        saved.putInt("schema", SCHEMA);
        saved.putLong("revision", revision);
        saved.putBoolean("legacy_unique_blocked", legacyUniqueBlocked);
        saved.putString("policy_json", PowerPolicyCodec.write(policy));
        var holders = new ListTag();
        ownership.snapshot().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey(java.util.Comparator.comparing(PowerHolder::key))).forEach(entry -> {
            var value = new CompoundTag(); value.putString("holder", entry.getKey().key());
            var families = new ListTag();
            entry.getValue().stream().sorted().forEach(family -> families.add(StringTag.valueOf(family)));
            value.put("families", families); holders.add(value);
        });
        saved.put("holdings", holders);
        saved.put("authority_fragments", strings(authority.fragmentRows()));
        saved.put("authority_quests", strings(authority.questRows()));
        return saved;
    }

    private static ListTag strings(java.util.List<String> values) {
        var list = new ListTag(); values.forEach(value -> list.add(StringTag.valueOf(value))); return list;
    }
    private static java.util.List<String> rows(CompoundTag tag, String name) {
        var list = (ListTag) tag.get(name);
        if (list.size() > AuthorityLedger.MAX_RECORDS || !list.isEmpty() && list.getElementType() != Tag.TAG_STRING)
            throw new IllegalArgumentException("Invalid Authority journal list");
        return list.stream().map(Tag::getAsString).toList();
    }

    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid world power field: " + key);
    }
}
