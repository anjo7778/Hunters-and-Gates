package com.huntersandgates.society.generation;

import java.io.*;
import java.util.*;
import static com.huntersandgates.society.generation.SocietyGenerationPlan.Domain;

/** Names for explicitly budgeted native founding vacancies; never another population ledger. */
public record FoundingIndependentRoster(int version, long seed, List<String> names) {
    private static final int MAGIC = 0x48474952; // HGIR
    private static final int SCHEMA = 1;
    public static final int MAX_SLOTS = 16_384;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    public FoundingIndependentRoster {
        if (version != SocietyGenerationPlan.VERSION || names == null || names.size() > MAX_SLOTS)
            throw invalid();
        var used = new HashSet<String>();
        for (String name : names) {
            if (name == null || name.isBlank() || name.length() > 128 || !name.equals(name.strip())
                    || name.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x00a7
                    || (c >= 0xd800 && c <= 0xdfff)) || !used.add(normalize(name))) throw invalid();
        }
        names = List.copyOf(names);
    }

    public static FoundingIndependentRoster plan(SocietyGenerationPlan plan, int slots, Collection<String> reserved) {
        Objects.requireNonNull(plan); Objects.requireNonNull(reserved);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL || slots < 0 || slots > MAX_SLOTS
                || slots > plan.population().target() || reserved.size() > OriginalSocietyCandidates.PERSON_NAME_CAPACITY)
            throw invalid();
        var used = new HashSet<String>();
        for (String name : reserved) if (name != null && !name.isBlank()) used.add(normalize(name));
        var names = new ArrayList<String>(slots);
        for (int n = 0; n < OriginalSocietyCandidates.PERSON_NAME_CAPACITY && names.size() < slots; n++) {
            String name = OriginalSocietyCandidates.person(plan, Domain.HUNTER, 0, n).name();
            if (used.add(normalize(name))) names.add(name);
        }
        if (names.size() != slots) throw new IllegalStateException("Founding name namespace exhausted");
        return new FoundingIndependentRoster(plan.version(), plan.seed(), names);
    }

    public boolean matches(SocietyGenerationPlan plan) {
        return plan != null && plan.mode() == SocietyGenerationPlan.Mode.ORIGINAL && plan.version() == version
                && plan.seed() == seed && names.size() <= plan.population().target();
    }

    public OriginalEliteCandidates.Rank eliteRank(SocietyGenerationPlan plan, int slot) {
        if (!matches(plan) || slot < 0 || slot >= names.size()) throw invalid();
        return OriginalEliteCandidates.rankForBucket(plan.draw(Domain.HUNTER, 0, slot, "founding_elite_rank", 1_000_000));
    }

    public record Progress(FoundingIndependentRoster roster, int cursor) {
        public Progress {
            Objects.requireNonNull(roster);
            if (cursor < 0 || cursor > roster.names().size()) throw invalid();
        }
        public int remaining() { return roster.names().size() - cursor; }
        public String nextName() {
            if (remaining() == 0) throw new IllegalStateException("No reserved founding vacancies remain");
            return roster.names().get(cursor);
        }
        public Progress commit(int expected) {
            if (expected != cursor || remaining() == 0) throw new IllegalStateException("Stale founding vacancy");
            return new Progress(roster, cursor + 1);
        }
    }

    public byte[] encode() {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(MAGIC); out.writeInt(SCHEMA); out.writeInt(version); out.writeLong(seed);
                out.writeInt(names.size());
                for (String name : names) out.writeUTF(name);
            }
            if (bytes.size() > MAX_BYTES) throw invalid();
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException(impossible); }
    }

    public static FoundingIndependentRoster decode(byte[] bytes) {
        if (bytes == null || bytes.length < 24 || bytes.length > MAX_BYTES) throw invalid();
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC || in.readInt() != SCHEMA) throw invalid();
            int version = in.readInt(); long seed = in.readLong(); int count = in.readInt();
            if (count < 0 || count > MAX_SLOTS) throw invalid();
            var names = new ArrayList<String>(count);
            for (int i = 0; i < count; i++) names.add(in.readUTF());
            if (in.read() != -1) throw invalid();
            var roster = new FoundingIndependentRoster(version, seed, names);
            if (!Arrays.equals(bytes, roster.encode())) throw invalid();
            return roster;
        } catch (IOException malformed) { throw invalid(); }
    }

    private static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid founding independent roster"); }
}
