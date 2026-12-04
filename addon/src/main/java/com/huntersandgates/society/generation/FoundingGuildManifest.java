package com.huntersandgates.society.generation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Immutable founding definition names. Repair never allocates a new name. */
public record FoundingGuildManifest(int generationVersion, long seed,
                                    Map<String, FoundingGuildNames.Names> names) {
    private static final int MAGIC = 0x4847474d; // HGGM
    private static final int SCHEMA = 1;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    public FoundingGuildManifest {
        if (generationVersion != SocietyGenerationPlan.VERSION || names == null
                || names.size() > OriginalSocietyCandidates.GUILD_NAME_CAPACITY) throw invalid();
        var sorted = new TreeMap<String, FoundingGuildNames.Names>();
        var guildNames = new HashSet<String>();
        var leaderNames = new HashSet<String>();
        names.forEach((id, value) -> {
            if (!valid(id, 256) || value == null || !valid(value.guild(), 128) || !valid(value.leader(), 128)
                    || !guildNames.add(normalized(value.guild())) || !leaderNames.add(normalized(value.leader())))
                throw invalid();
            sorted.put(id, value);
        });
        names = Collections.unmodifiableMap(sorted);
    }

    public static FoundingGuildManifest from(SocietyGenerationPlan plan, Map<String, FoundingGuildNames.Names> names) {
        Objects.requireNonNull(plan);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL) throw invalid();
        return new FoundingGuildManifest(plan.version(), plan.seed(), names);
    }

    public boolean matches(SocietyGenerationPlan plan) {
        return plan != null && plan.mode() == SocietyGenerationPlan.Mode.ORIGINAL
                && plan.version() == generationVersion && plan.seed() == seed;
    }

    /** An unknown definition is not permission to regenerate or use a canonical name. */
    public FoundingGuildNames.Names require(String definitionId) {
        var value = names.get(definitionId);
        if (value == null) throw new IllegalArgumentException("Unknown founding guild definition: " + definitionId);
        return value;
    }

    public byte[] encode() {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(MAGIC); out.writeInt(names.isEmpty() ? 2 : SCHEMA); out.writeInt(generationVersion); out.writeLong(seed);
                out.writeInt(names.size());
                for (var entry : names.entrySet()) {
                    out.writeUTF(entry.getKey()); out.writeUTF(entry.getValue().guild()); out.writeUTF(entry.getValue().leader());
                }
            }
            byte[] encoded = bytes.toByteArray();
            if (encoded.length > MAX_BYTES) throw invalid();
            return encoded;
        } catch (IOException impossible) { throw new IllegalStateException("Cannot encode founding guild names", impossible); }
    }

    public static FoundingGuildManifest decode(byte[] encoded) {
        if (encoded == null || encoded.length < 24 || encoded.length > MAX_BYTES) throw invalid();
        try (var input = new DataInputStream(new ByteArrayInputStream(encoded))) {
            if (input.readInt() != MAGIC) throw invalid();
            int schema = input.readInt();
            if (schema != SCHEMA && schema != 2) throw invalid();
            int version = input.readInt(); long seed = input.readLong(); int count = input.readInt();
            if (count < 0 || count > OriginalSocietyCandidates.GUILD_NAME_CAPACITY
                    || (count == 0) != (schema == 2)) throw invalid();
            var names = new TreeMap<String, FoundingGuildNames.Names>();
            for (int i = 0; i < count; i++) {
                String id = input.readUTF();
                if (names.putIfAbsent(id, new FoundingGuildNames.Names(input.readUTF(), input.readUTF())) != null)
                    throw invalid();
            }
            if (input.read() != -1) throw invalid();
            var manifest = new FoundingGuildManifest(version, seed, names);
            if (!Arrays.equals(encoded, manifest.encode())) throw invalid();
            return manifest;
        } catch (IOException malformed) { throw invalid(); }
    }

    private static boolean valid(String value, int max) {
        return value != null && !value.isBlank() && value.equals(value.strip()) && value.length() <= max
                && value.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 0x00a7
                    || (c >= 0xd800 && c <= 0xdfff));
    }
    private static String normalized(String value) { return value.toLowerCase(Locale.ROOT); }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid founding guild manifest"); }
}
