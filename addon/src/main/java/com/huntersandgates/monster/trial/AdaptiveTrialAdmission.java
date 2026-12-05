package com.huntersandgates.monster.trial;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Immutable evidence attached to the original native dungeon Instance. */
public record AdaptiveTrialAdmission(UUID instance, UUID gate, long seed, long createdGameTime,
        int effectiveLevel, String profileSha256, List<Member> members) {
    public static final String KEY = "huntersgates_adaptive_trial";
    public static final String DUNGEON = "huntersgates:adaptive_practice_v1";
    public static final String DIMENSION = "sololeveling:dungeon_dimension_d";
    public static final int VERSION = 1, MAX_PARTICIPANTS = 4, MIN_LEVEL = 1, MAX_LEVEL = 1_000;
    private static final Set<String> KEYS = Set.of("version", "dungeon", "dimension", "instance", "gate",
            "seed", "created_game_time", "effective_level", "profile_sha256", "members");
    private static final Set<String> MEMBER_KEYS = Set.of("player", "native_level");

    public record Member(UUID player, double nativeLevel) {
        public Member {
            if (player == null || !Double.isFinite(nativeLevel) || nativeLevel < 0
                    || Double.doubleToRawLongBits(nativeLevel) == Double.doubleToRawLongBits(-0.0D))
                throw new IllegalArgumentException("Invalid native participant identity or level");
        }
    }

    public AdaptiveTrialAdmission {
        if (instance == null || gate == null || instance.equals(gate) || createdGameTime < 0)
            throw new IllegalArgumentException("Invalid native trial identity or creation time");
        requireDigest(profileSha256);
        members = requireMembers(members);
        if (effectiveLevel != expectedNativeLevel(members))
            throw new IllegalArgumentException("Frozen level differs from the admitted native inputs");
    }

    static void requireDigest(String digest) {
        if (digest == null || digest.length() != 64 || !digest.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("Invalid immutable trial fingerprint");
    }

    /** Canonical order makes different callers' native party queries comparable. */
    public static List<Member> sortedMembers(List<Member> values) {
        if (values == null || values.isEmpty() || values.size() > MAX_PARTICIPANTS)
            throw new IllegalArgumentException("A trial requires one to four native participants");
        if (values.stream().anyMatch(java.util.Objects::isNull))
            throw new IllegalArgumentException("A native participant is missing");
        return requireMembers(values.stream().sorted(Comparator.comparing(member -> member.player().toString())).toList());
    }

    static List<Member> requireMembers(List<Member> values) {
        if (values == null || values.isEmpty() || values.size() > MAX_PARTICIPANTS)
            throw new IllegalArgumentException("A trial requires one to four native participants");
        var result = List.copyOf(values);
        var identities = new HashSet<UUID>(); String previous = null;
        for (var member : result) {
            if (member == null || !identities.add(member.player()))
                throw new IllegalArgumentException("Duplicate or missing native participant");
            String key = member.player().toString();
            if (previous != null && previous.compareTo(key) >= 0)
                throw new IllegalArgumentException("Frozen native roster is not canonical");
            previous = key;
        }
        return result;
    }

    /** Integrity check only; the original generator remains the level owner. */
    public static int expectedNativeLevel(List<Member> values) {
        var members = requireMembers(values);
        double highest = members.stream().mapToDouble(Member::nativeLevel).max().orElseThrow();
        return (int) Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, Math.round(highest)));
    }

    public boolean matchesNative(UUID actualInstance, String dungeon, String dimension, long actualSeed,
            long actualCreatedGameTime, int actualEffectiveLevel) {
        return instance.equals(actualInstance) && DUNGEON.equals(dungeon) && DIMENSION.equals(dimension)
                && seed == actualSeed && createdGameTime == actualCreatedGameTime && effectiveLevel == actualEffectiveLevel;
    }

    public boolean admits(UUID player) { return player != null && members.stream().anyMatch(member -> member.player().equals(player)); }

    public CompoundTag encode() {
        var tag = new CompoundTag();
        tag.putInt("version", VERSION); tag.putString("dungeon", DUNGEON); tag.putString("dimension", DIMENSION);
        tag.putUUID("instance", instance); tag.putUUID("gate", gate); tag.putLong("seed", seed);
        tag.putLong("created_game_time", createdGameTime); tag.putInt("effective_level", effectiveLevel);
        tag.putString("profile_sha256", profileSha256);
        var roster = new ListTag();
        for (var member : members) {
            var item = new CompoundTag(); item.putUUID("player", member.player());
            item.putDouble("native_level", member.nativeLevel()); roster.add(item);
        }
        tag.put("members", roster); return tag;
    }

    /** Bounded interpretation only. The native carrier retains raw tags on failure. */
    public static AdaptiveTrialAdmission decode(Tag raw) {
        if (!(raw instanceof CompoundTag tag)) throw new IllegalArgumentException("Trial record is not a compound");
        exactKeys(tag, KEYS, "trial record");
        requireType(tag, "version", Tag.TAG_INT);
        if (tag.getInt("version") != VERSION) throw new IllegalArgumentException("Unsupported trial record version");
        requireType(tag, "dungeon", Tag.TAG_STRING); requireType(tag, "dimension", Tag.TAG_STRING);
        if (!DUNGEON.equals(tag.getString("dungeon")) || !DIMENSION.equals(tag.getString("dimension")))
            throw new IllegalArgumentException("Frozen record belongs to another native trial");
        requireType(tag, "instance", Tag.TAG_INT_ARRAY); requireType(tag, "gate", Tag.TAG_INT_ARRAY);
        if (!tag.hasUUID("instance") || !tag.hasUUID("gate")) throw new IllegalArgumentException("Invalid native UUID encoding");
        requireType(tag, "seed", Tag.TAG_LONG); requireType(tag, "created_game_time", Tag.TAG_LONG);
        requireType(tag, "effective_level", Tag.TAG_INT); requireType(tag, "profile_sha256", Tag.TAG_STRING);
        requireType(tag, "members", Tag.TAG_LIST);
        var list = (ListTag) tag.get("members");
        if (list.getElementType() != Tag.TAG_COMPOUND || list.isEmpty() || list.size() > MAX_PARTICIPANTS)
            throw new IllegalArgumentException("Invalid bounded native roster");
        var members = new java.util.ArrayList<Member>(list.size());
        for (int index = 0; index < list.size(); index++) {
            var item = list.getCompound(index); exactKeys(item, MEMBER_KEYS, "native participant");
            requireType(item, "player", Tag.TAG_INT_ARRAY); requireType(item, "native_level", Tag.TAG_DOUBLE);
            if (!item.hasUUID("player")) throw new IllegalArgumentException("Invalid native participant UUID");
            members.add(new Member(item.getUUID("player"), item.getDouble("native_level")));
        }
        return new AdaptiveTrialAdmission(tag.getUUID("instance"), tag.getUUID("gate"), tag.getLong("seed"),
                tag.getLong("created_game_time"), tag.getInt("effective_level"), tag.getString("profile_sha256"), members);
    }

    private static void exactKeys(CompoundTag tag, Set<String> expected, String label) {
        if (tag.size() != expected.size() || !tag.getAllKeys().equals(expected))
            throw new IllegalArgumentException("Unexpected fields in " + label);
    }
    private static void requireType(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid type for " + key);
    }
}
