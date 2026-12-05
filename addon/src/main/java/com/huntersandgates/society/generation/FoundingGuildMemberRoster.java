package com.huntersandgates.society.generation;

import java.io.*;
import java.util.*;

/** Persistent reserved names for non-leader founding guild vacancies, not another population. */
public record FoundingGuildMemberRoster(int version, long seed, Map<String, List<String>> members) {
    private static final int MAGIC = 0x48474d52; // HGMR
    private static final int SCHEMA = 1;
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    public FoundingGuildMemberRoster {
        if (version != SocietyGenerationPlan.VERSION || members == null
                || members.size() > OriginalSocietyCandidates.GUILD_NAME_CAPACITY) throw invalid();
        var sorted = new TreeMap<String, List<String>>();
        var used = new HashSet<String>();
        int total = 0;
        for (var entry : members.entrySet()) {
            if (!valid(entry.getKey(), 256) || entry.getValue() == null) throw invalid();
            total = Math.addExact(total, entry.getValue().size());
            if (total > FoundingIndependentRoster.MAX_SLOTS) throw invalid();
            for (String name : entry.getValue())
                if (!valid(name, 128) || !used.add(normalize(name))) throw invalid();
            sorted.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        members = Collections.unmodifiableMap(sorted);
    }

    /** Explicit native non-leader vacancy counts; do not infer whether native rosterSize includes leaders. */
    public static FoundingGuildMemberRoster plan(SocietyGenerationPlan plan, FoundingGuildManifest guilds,
            FoundingIndependentRoster independents, Map<String, Integer> slots, Collection<String> reserved) {
        Objects.requireNonNull(plan); Objects.requireNonNull(guilds); Objects.requireNonNull(independents);
        Objects.requireNonNull(slots); Objects.requireNonNull(reserved);
        if (!guilds.matches(plan) || !independents.matches(plan) || !slots.keySet().equals(guilds.names().keySet())
                || reserved.size() > OriginalSocietyCandidates.PERSON_NAME_CAPACITY) throw invalid();
        long total = 0;
        var sorted = new TreeMap<>(slots);
        for (Integer count : sorted.values()) {
            if (count == null || count < 0) throw invalid();
            total += count;
        }
        if (total + independents.names().size() + guilds.names().size() > plan.population().target()
                || total > FoundingIndependentRoster.MAX_SLOTS) throw invalid();
        var excluded = new HashSet<>(reserved);
        excluded.addAll(independents.names());
        guilds.names().values().forEach(n -> excluded.add(n.leader()));
        var allocated = FoundingIndependentRoster.plan(plan, (int) total, excluded).names();
        var result = new TreeMap<String, List<String>>();
        int offset = 0;
        for (var entry : sorted.entrySet()) {
            int end = offset + entry.getValue();
            result.put(entry.getKey(), allocated.subList(offset, end));
            offset = end;
        }
        var roster = new FoundingGuildMemberRoster(plan.version(), plan.seed(), result);
        roster.validateAgainst(plan, guilds, independents);
        return roster;
    }

    public List<String> require(String definitionId) {
        var names = members.get(definitionId);
        if (names == null) throw invalid();
        return names;
    }

    public int total() { return members.values().stream().mapToInt(List::size).sum(); }

    /** Validate on preparation/load, not per independent cursor step. */
    public void validateAgainst(SocietyGenerationPlan plan, FoundingGuildManifest guilds, FoundingIndependentRoster independents) {
        if (plan == null || guilds == null || independents == null || !guilds.matches(plan) || !independents.matches(plan)
                || version != plan.version() || seed != plan.seed() || !members.keySet().equals(guilds.names().keySet())
                || (long) total() + independents.names().size() + guilds.names().size() > plan.population().target()) throw invalid();
        var used = new HashSet<String>();
        for (var value : guilds.names().values()) if (!used.add(normalize(value.leader()))) throw invalid();
        for (String name : independents.names()) if (!used.add(normalize(name))) throw invalid();
        for (var names : members.values()) for (String name : names) if (!used.add(normalize(name))) throw invalid();
    }

    public byte[] encode() {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(MAGIC); out.writeInt(members.isEmpty() ? 2 : SCHEMA); out.writeInt(version); out.writeLong(seed);
                out.writeInt(members.size());
                for (var entry : members.entrySet()) {
                    out.writeUTF(entry.getKey()); out.writeInt(entry.getValue().size());
                    for (String name : entry.getValue()) out.writeUTF(name);
                }
            }
            if (bytes.size() > MAX_BYTES) throw invalid();
            return bytes.toByteArray();
        } catch (IOException impossible) { throw new IllegalStateException(impossible); }
    }

    public static FoundingGuildMemberRoster decode(byte[] bytes) {
        if (bytes == null || bytes.length < 24 || bytes.length > MAX_BYTES) throw invalid();
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (in.readInt() != MAGIC) throw invalid();
            int schema = in.readInt();
            if (schema != SCHEMA && schema != 2) throw invalid();
            int version = in.readInt(); long seed = in.readLong(); int count = in.readInt();
            if (count < 0 || count > OriginalSocietyCandidates.GUILD_NAME_CAPACITY
                    || (count == 0) != (schema == 2)) throw invalid();
            var result = new TreeMap<String, List<String>>();
            int total = 0;
            for (int i = 0; i < count; i++) {
                String id = in.readUTF(); int size = in.readInt();
                if (size < 0 || size > FoundingIndependentRoster.MAX_SLOTS - total) throw invalid();
                total += size;
                var names = new ArrayList<String>(size);
                for (int j = 0; j < size; j++) names.add(in.readUTF());
                if (result.putIfAbsent(id, names) != null) throw invalid();
            }
            if (in.read() != -1) throw invalid();
            var roster = new FoundingGuildMemberRoster(version, seed, result);
            if (!Arrays.equals(bytes, roster.encode())) throw invalid();
            return roster;
        } catch (IOException malformed) { throw invalid(); }
    }

    private static boolean valid(String value, int max) {
        return value != null && !value.isBlank() && value.equals(value.strip()) && value.length() <= max
                && value.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 0x00a7 || (c >= 0xd800 && c <= 0xdfff));
    }
    private static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid founding guild member roster"); }
}
