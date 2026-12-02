package com.huntersandgates.worldgen;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Compact reference facts, bound to one world, source policy and native configuration. */
public final class CityStructureOracleSavedData extends SavedData {
    public static final String NAME = "huntersgates_city_structure_oracle";
    private static final int SCHEMA = 1;
    private static final long MAX_TOTAL_FACTS = (long) CityGenerationDomains.MAX_DOMAINS * CityGenerationDomains.MAX_PREPARED;

    public record Context(long seed, String dimension, String geometry, String configuration) {
        public Context {
            if (dimension == null || dimension.length() > 128 || !dimension.matches("[a-z0-9_.-]+:[a-z0-9/._-]+")
                    || !CityStructureReferenceFacts.isDigest(geometry) || !CityStructureReferenceFacts.isDigest(configuration))
                throw new IllegalArgumentException("Invalid structure oracle world identity");
        }
    }

    public record Entry(String id, String domainFingerprint, Map<Long, Integer> facts, String factsFingerprint) {
        public Entry {
            if (!CityStructureReferenceFacts.isDigest(id) || !CityStructureReferenceFacts.isDigest(domainFingerprint)
                    || !CityStructureReferenceFacts.isDigest(factsFingerprint) || facts == null || facts.isEmpty()
                    || facts.size() > CityGenerationDomains.MAX_PREPARED)
                throw new IllegalArgumentException("Invalid structure oracle domain");
            facts = Map.copyOf(facts);
            for (var value : facts.entrySet()) {
                if (Math.abs((long) CityStructureReferenceFacts.x(value.getKey())) > 2_000_000
                        || Math.abs((long) CityStructureReferenceFacts.z(value.getKey())) > 2_000_000)
                    throw new IllegalArgumentException("Structure oracle coordinate is outside its bound");
                CityStructureReferenceFacts.validateFlags(value.getValue());
            }
        }
        public static Entry create(Context context, String id, String domainFingerprint, Map<Long, Integer> facts) {
            return new Entry(id, domainFingerprint, facts,
                    CityStructureReferenceFacts.factsFingerprint(domainFingerprint, context.configuration(), facts));
        }
        public boolean validFor(Context context) {
            return factsFingerprint.equals(CityStructureReferenceFacts.factsFingerprint(domainFingerprint, context.configuration(), facts));
        }
    }

    private final Context context;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private CompoundTag quarantined;
    private boolean unreadableFile;

    private CityStructureOracleSavedData(Context context) { this.context = context; }

    public static CityStructureOracleSavedData create(Context context) {
        var saved = new CityStructureOracleSavedData(context);
        saved.setDirty();
        return saved;
    }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean matches(Context expected) { return healthy() && context.equals(expected); }
    public Context context() { return context; }
    public Map<String, Entry> entries() { return Map.copyOf(entries); }

    /** An existing decision is immutable, including across rejoin or a partially saved generation batch. */
    public void add(Entry entry) {
        if (!healthy() || !entry.validFor(context)) throw new IllegalStateException("Cannot update invalid structure oracle data");
        Entry prior = entries.get(entry.id());
        if (prior != null) {
            if (!prior.equals(entry)) throw new IllegalStateException("Prepared structures disagree with the preserved city oracle");
            return;
        }
        if (entries.size() >= CityGenerationDomains.MAX_DOMAINS) throw new IllegalStateException("Too many prepared city domains");
        entries.put(entry.id(), entry);
        setDirty();
    }

    public static CityStructureOracleSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            exactKeys(tag, "schema", "source", "seed", "dimension", "geometry", "configuration", "domains");
            if (requiredInt(tag, "schema") != SCHEMA || !CityStructureReferenceFacts.SOURCE.equals(requiredString(tag, "source", 128))
                    || !tag.contains("seed", Tag.TAG_LONG)) throw new IllegalArgumentException("Unknown structure oracle policy");
            Context context = new Context(tag.getLong("seed"), requiredString(tag, "dimension", 128),
                    requiredString(tag, "geometry", 64), requiredString(tag, "configuration", 64));
            var saved = new CityStructureOracleSavedData(context);
            if (!(tag.get("domains") instanceof ListTag domains) || domains.size() > CityGenerationDomains.MAX_DOMAINS
                    || !domains.isEmpty() && domains.getElementType() != Tag.TAG_COMPOUND)
                throw new IllegalArgumentException("Invalid bounded oracle domain list");
            long total = 0;
            String previousId = null;
            for (int i = 0; i < domains.size(); i++) {
                CompoundTag domain = domains.getCompound(i);
                exactKeys(domain, "id", "domain", "fingerprint", "chunks", "flags");
                String id = requiredString(domain, "id", 64);
                if (previousId != null && previousId.compareTo(id) >= 0)
                    throw new IllegalArgumentException("Oracle domains are duplicated or unordered");
                previousId = id;
                if (!domain.contains("chunks", Tag.TAG_LONG_ARRAY) || !domain.contains("flags", Tag.TAG_BYTE_ARRAY))
                    throw new IllegalArgumentException("Missing compact structure facts");
                long[] chunks = domain.getLongArray("chunks");
                byte[] flags = domain.getByteArray("flags");
                if (chunks.length == 0 || chunks.length != flags.length || chunks.length > CityGenerationDomains.MAX_PREPARED)
                    throw new IllegalArgumentException("Invalid bounded structure fact arrays");
                total += chunks.length;
                if (total > MAX_TOTAL_FACTS) throw new IllegalArgumentException("Structure oracle exceeds its world bound");
                Map<Long, Integer> facts = new HashMap<>();
                for (int n = 0; n < chunks.length; n++) {
                    if (n > 0 && CityStructureReferenceFacts.compareKeys(chunks[n - 1], chunks[n]) >= 0)
                        throw new IllegalArgumentException("Structure coordinates are duplicated or unordered");
                    CityStructureReferenceFacts.validateFlags(flags[n]);
                    facts.put(chunks[n], (int) flags[n]);
                }
                Entry entry = new Entry(id, requiredString(domain, "domain", 64), facts,
                        requiredString(domain, "fingerprint", 64));
                if (!entry.validFor(context)) throw new IllegalArgumentException("Structure fact fingerprint mismatch");
                saved.entries.put(id, entry);
            }
            return saved;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            var saved = new CityStructureOracleSavedData(null);
            saved.quarantined = tag.copy();
            return saved;
        }
    }

    public static CityStructureOracleSavedData unreadableFile() {
        var saved = new CityStructureOracleSavedData(null);
        saved.unreadableFile = true;
        return saved;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite an unreadable city structure oracle");
        tag.putInt("schema", SCHEMA); tag.putString("source", CityStructureReferenceFacts.SOURCE);
        tag.putLong("seed", context.seed()); tag.putString("dimension", context.dimension());
        tag.putString("geometry", context.geometry()); tag.putString("configuration", context.configuration());
        ListTag domains = new ListTag();
        entries.values().stream().sorted(java.util.Comparator.comparing(Entry::id)).forEach(entry -> {
            CompoundTag domain = new CompoundTag();
            domain.putString("id", entry.id()); domain.putString("domain", entry.domainFingerprint());
            domain.putString("fingerprint", entry.factsFingerprint());
            long[] chunks = entry.facts().keySet().stream().sorted(CityStructureReferenceFacts::compareKeys)
                    .mapToLong(Long::longValue).toArray();
            byte[] flags = new byte[chunks.length];
            for (int i = 0; i < chunks.length; i++) flags[i] = entry.facts().get(chunks[i]).byteValue();
            domain.putLongArray("chunks", chunks); domain.putByteArray("flags", flags); domains.add(domain);
        });
        tag.put("domains", domains);
        return tag;
    }

    private static int requiredInt(CompoundTag tag, String name) {
        if (!tag.contains(name, Tag.TAG_INT)) throw new IllegalArgumentException("Missing integer " + name);
        return tag.getInt(name);
    }
    private static String requiredString(CompoundTag tag, String name, int maximum) {
        if (!tag.contains(name, Tag.TAG_STRING)) throw new IllegalArgumentException("Missing string " + name);
        String value = tag.getString(name);
        if (value.length() > maximum) throw new IllegalArgumentException("Oversized string " + name);
        return value;
    }
    private static void exactKeys(CompoundTag tag, String... names) {
        if (!tag.getAllKeys().equals(Set.of(names))) throw new IllegalArgumentException("Unknown or missing oracle fields");
    }
}
