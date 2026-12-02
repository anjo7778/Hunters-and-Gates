package com.huntersandgates.worldgen;

import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/**
 * A failed native writer can leave changed blocks at CARVERS. Preserve that fact
 * before releasing its native claims so an orderly save cannot make the partial
 * terrain look fresh on rejoin. Only schema-3 lifecycle callers load this record;
 * it has no automatic listener, retry, clearing or repair path.
 */
public final class CityGenerationQuarantineSavedData extends SavedData {
    public static final String NAME = "huntersgates_city_generation_quarantine";
    public static final int MAX_REASON_LENGTH = 512;
    private static final int SCHEMA = 1;
    private static final Factory<CityGenerationQuarantineSavedData> FACTORY = new Factory<>(
            CityGenerationQuarantineSavedData::new, CityGenerationQuarantineSavedData::load, null);
    private final Map<String, String> failures = new TreeMap<>();
    private CompoundTag preservedInvalid;

    private CityGenerationQuarantineSavedData() {}

    /** Empty, clean state used only when a first failure needs a new checkpoint. */
    public static CityGenerationQuarantineSavedData create() { return new CityGenerationQuarantineSavedData(); }
    public boolean healthy() { return preservedInvalid == null; }
    public Map<String, String> failures() { return Map.copyOf(failures); }

    /** First reason wins for each domain; repeated failure paths neither grow nor rewrite it. */
    public void add(String domainId, String reason) {
        if (!healthy()) throw new IllegalStateException("Existing city generation quarantine must be preserved");
        if (domainId == null || !domainId.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Invalid quarantined city domain identity");
        if (failures.containsKey(domainId)) return;
        if (failures.size() >= CityGenerationDomains.MAX_DOMAINS)
            throw new IllegalStateException("City generation quarantine exceeds its bounded domain count");
        String bounded = reason == null || reason.isBlank() ? "Native city generation did not complete" : reason;
        if (bounded.length() > MAX_REASON_LENGTH) bounded = bounded.substring(0, MAX_REASON_LENGTH);
        failures.put(domainId, bounded);
        setDirty();
    }

    /** Any retained failure blocks further coordinated generation, including restored domains. */
    public void requireUsable() {
        if (!healthy()) throw new IllegalStateException("Unrecognized city generation quarantine is preserved; coordinated generation is blocked");
        if (!failures.isEmpty()) throw new IllegalStateException("A prior native city generation failure quarantined this world; coordinated generation is blocked");
    }

    /** Called on the server thread before failure futures, native claims or tickets are released. */
    public static void record(ServerLevel level, CityGenerationDomains.Domain domain, String reason) {
        CityGenerationQuarantineSavedData saved = existing(level);
        if (domain == null) throw new IllegalArgumentException("A failed city generation domain is required");
        if (saved == null) {
            saved = create();
            saved.add(domain.id(), reason);
            level.getDataStorage().set(NAME, saved);
        } else saved.add(domain.id(), reason);
    }

    /** Read-only when absent: it creates no checkpoint and marks no SavedData dirty. */
    public static void requireUsable(ServerLevel level) {
        CityGenerationQuarantineSavedData saved = existing(level);
        if (saved != null) saved.requireUsable();
    }

    private static CityGenerationQuarantineSavedData existing(ServerLevel level) {
        if (level == null || !level.getServer().isSameThread())
            throw new IllegalStateException("City generation quarantine requires the owning server thread");
        CityGenerationQuarantineSavedData saved = level.getDataStorage().get(FACTORY, NAME);
        if (saved == null) {
            var directory = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT)).resolve("data");
            if (Files.exists(directory.resolve(NAME + ".dat")) || Files.exists(directory.resolve(NAME + ".dat_old")))
                throw new IllegalStateException("Existing city generation quarantine could not be read and must not be overwritten");
        }
        return saved;
    }

    public static CityGenerationQuarantineSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            exactKeys(tag, "schema", "policy", "failures");
            if (!tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != SCHEMA
                    || !CityGenerationDomains.POLICY.equals(requiredString(tag, "policy", 128)))
                throw new IllegalArgumentException("Unknown city generation quarantine policy");
            if (!(tag.get("failures") instanceof ListTag entries) || entries.size() > CityGenerationDomains.MAX_DOMAINS
                    || !entries.isEmpty() && entries.getElementType() != Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid bounded city generation failure list");
            var saved = create();
            String previous = null;
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag entry = entries.getCompound(i);
                exactKeys(entry, "id", "reason");
                String id = requiredString(entry, "id", 64);
                String reason = requiredString(entry, "reason", MAX_REASON_LENGTH);
                if (!id.matches("[0-9a-f]{64}") || previous != null && previous.compareTo(id) >= 0 || reason.isBlank())
                    throw new IllegalArgumentException("Noncanonical city generation quarantine entry");
                saved.failures.put(id, reason);
                previous = id;
            }
            return saved;
        } catch (IllegalArgumentException | IllegalStateException malformed) {
            var saved = create();
            saved.preservedInvalid = tag.copy();
            return saved;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (preservedInvalid != null) return preservedInvalid.copy();
        tag.putInt("schema", SCHEMA);
        tag.putString("policy", CityGenerationDomains.POLICY);
        ListTag entries = new ListTag();
        failures.forEach((id, reason) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("id", id); entry.putString("reason", reason); entries.add(entry);
        });
        tag.put("failures", entries);
        return tag;
    }

    private static String requiredString(CompoundTag tag, String key, int maximum) {
        if (!tag.contains(key, Tag.TAG_STRING)) throw new IllegalArgumentException("Missing city quarantine string " + key);
        String value = tag.getString(key);
        if (value.length() > maximum) throw new IllegalArgumentException("Oversized city quarantine string " + key);
        return value;
    }
    private static void exactKeys(CompoundTag tag, String... keys) {
        if (!tag.getAllKeys().equals(Set.of(keys))) throw new IllegalArgumentException("Unknown or missing city generation quarantine fields");
    }
}
