package com.huntersandgates.society.generation;

import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Founding metadata shares native save ownership without quarantining other service domains. */
public final class SocietyGenerationStorage {
    public static final String TAG_KEY = "huntersgates_society_generation";
    private static final int MANIFEST_SCHEMA = 1;
    private static final int INDEPENDENT_SCHEMA = 2;
    private static final int GUILD_MEMBER_SCHEMA = 3;
    public enum Status { ABSENT, CONFIGURED, QUARANTINED }

    public record Snapshot(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                           FoundingIndependentRoster.Progress independents, FoundingGuildMemberRoster guildMembers, Tag quarantined) {
        public Snapshot {
            if (quarantined != null && (settings != null || guilds != null || independents != null || guildMembers != null)
                    || guilds != null && (settings == null || !guilds.matches(settings.plan()))
                    || independents != null && (guilds == null || !independents.roster().matches(settings.plan()))
                    || guildMembers != null && (independents == null || guildMembers.version() != settings.plan().version()
                        || guildMembers.seed() != settings.plan().seed())
                    || guilds != null && guilds.names().isEmpty() && (settings.eraPolicy() == null
                        || settings.eraPolicy().guildPresencePercent() != 0)
                    || guildMembers != null && guildMembers.members().isEmpty() && (settings.eraPolicy() == null
                        || settings.eraPolicy().guildPresencePercent() != 0))
                throw new IllegalArgumentException("Inconsistent society founding metadata");
            if (quarantined != null) quarantined = quarantined.copy();
        }
        public static Snapshot absent() { return new Snapshot(null, null, null, null, null); }
        public static Snapshot configured(SocietyGenerationSettings settings) {
            return configured(settings, null);
        }
        public static Snapshot configured(SocietyGenerationSettings settings, FoundingGuildManifest guilds) {
            return configured(settings, guilds, null);
        }
        public static Snapshot configured(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                                          FoundingIndependentRoster.Progress independents) {
            return configured(settings, guilds, independents, null);
        }
        public static Snapshot configured(SocietyGenerationSettings settings, FoundingGuildManifest guilds,
                FoundingIndependentRoster.Progress independents, FoundingGuildMemberRoster guildMembers) {
            return new Snapshot(Objects.requireNonNull(settings), guilds, independents, guildMembers, null);
        }
        public Status status() {
            return quarantined != null ? Status.QUARANTINED : settings == null ? Status.ABSENT : Status.CONFIGURED;
        }
        /** Frozen new-world policy only; an older configured record intentionally returns empty. */
        public java.util.Optional<EraFoundingPolicy> eraPolicy() {
            return settings == null ? java.util.Optional.empty() : java.util.Optional.ofNullable(settings.eraPolicy());
        }
        @Override public Tag quarantined() { return quarantined == null ? null : quarantined.copy(); }
    }

    private SocietyGenerationStorage() {}

    /** Validate the combined name reservation once on initialization or load, not for every cursor step. */
    public static void validateNames(FoundingGuildManifest guilds, FoundingIndependentRoster roster) {
        var leaders = new HashSet<String>();
        guilds.names().values().forEach(names -> leaders.add(names.leader().toLowerCase(Locale.ROOT)));
        if (roster.names().stream().anyMatch(name -> leaders.contains(name.toLowerCase(Locale.ROOT))))
            throw new IllegalArgumentException("Founding independent name collides with guild leader");
    }

    /** Missing metadata is ambiguous: it never proves that a world is new. */
    public static Snapshot read(CompoundTag nativeRoot) {
        Tag original = nativeRoot.get(TAG_KEY);
        if (original == null) return Snapshot.absent();
        try {
            if (original instanceof ByteArrayTag bytes)
                return Snapshot.configured(SocietyGenerationSettings.decode(bytes.getAsByteArray()));
            if (!(original instanceof CompoundTag tag) || !tag.contains("schema", Tag.TAG_INT)
                    || !tag.contains("settings", Tag.TAG_BYTE_ARRAY) || !tag.contains("guilds", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unsupported society founding envelope");
            int schema = tag.getInt("schema");
            var settings = SocietyGenerationSettings.decode(tag.getByteArray("settings"));
            var guilds = FoundingGuildManifest.decode(tag.getByteArray("guilds"));
            if (schema == MANIFEST_SCHEMA && tag.getAllKeys().equals(Set.of("schema", "settings", "guilds")))
                return Snapshot.configured(settings, guilds);
            boolean withMembers = schema == GUILD_MEMBER_SCHEMA;
            if (!(schema == INDEPENDENT_SCHEMA || withMembers)
                    || !tag.getAllKeys().equals(withMembers
                        ? Set.of("schema", "settings", "guilds", "independents", "cursor", "guild_members")
                        : Set.of("schema", "settings", "guilds", "independents", "cursor"))
                    || !tag.contains("independents", Tag.TAG_BYTE_ARRAY) || !tag.contains("cursor", Tag.TAG_INT)
                    || withMembers && !tag.contains("guild_members", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unsupported society founding envelope");
            var roster = FoundingIndependentRoster.decode(tag.getByteArray("independents"));
            validateNames(guilds, roster);
            FoundingGuildMemberRoster members = withMembers
                    ? FoundingGuildMemberRoster.decode(tag.getByteArray("guild_members")) : null;
            if (members != null) members.validateAgainst(settings.plan(), guilds, roster);
            return Snapshot.configured(settings, guilds, new FoundingIndependentRoster.Progress(roster, tag.getInt("cursor")), members);
        } catch (IllegalArgumentException invalid) {
            LogUtils.getLogger().warn("Hunters & Gates preserved unreadable society generation metadata: {}", invalid.getMessage());
            return new Snapshot(null, null, null, null, original);
        }
    }

    public static void write(Snapshot snapshot, CompoundTag nativeRoot) {
        if (snapshot == null || snapshot.status() == Status.ABSENT) return;
        if (snapshot.status() == Status.QUARANTINED) {
            nativeRoot.put(TAG_KEY, snapshot.quarantined());
        } else if (snapshot.guilds() == null) {
            nativeRoot.putByteArray(TAG_KEY, snapshot.settings().encode());
        } else {
            var tag = new CompoundTag();
            tag.putInt("schema", snapshot.guildMembers() != null ? GUILD_MEMBER_SCHEMA
                    : snapshot.independents() == null ? MANIFEST_SCHEMA : INDEPENDENT_SCHEMA);
            tag.putByteArray("settings", snapshot.settings().encode());
            tag.putByteArray("guilds", snapshot.guilds().encode());
            if (snapshot.independents() != null) {
                tag.putByteArray("independents", snapshot.independents().roster().encode());
                tag.putInt("cursor", snapshot.independents().cursor());
            }
            if (snapshot.guildMembers() != null) tag.putByteArray("guild_members", snapshot.guildMembers().encode());
            nativeRoot.put(TAG_KEY, tag);
        }
    }
}
