package com.huntersandgates.society.generation;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import java.util.Set;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Founding metadata shares native save ownership without quarantining other service domains. */
public final class SocietyGenerationStorage {
    public static final String TAG_KEY = "huntersgates_society_generation";
    private static final int MANIFEST_SCHEMA = 1;
    public enum Status { ABSENT, CONFIGURED, QUARANTINED }

    public record Snapshot(SocietyGenerationSettings settings, FoundingGuildManifest guilds, Tag quarantined) {
        public Snapshot {
            if (quarantined != null && (settings != null || guilds != null)
                    || guilds != null && (settings == null || !guilds.matches(settings.plan())))
                throw new IllegalArgumentException("Inconsistent society founding metadata");
            if (quarantined != null) quarantined = quarantined.copy();
        }
        public static Snapshot absent() { return new Snapshot(null, null, null); }
        public static Snapshot configured(SocietyGenerationSettings settings) {
            return configured(settings, null);
        }
        public static Snapshot configured(SocietyGenerationSettings settings, FoundingGuildManifest guilds) {
            return new Snapshot(Objects.requireNonNull(settings), guilds, null);
        }
        public Status status() {
            return quarantined != null ? Status.QUARANTINED : settings == null ? Status.ABSENT : Status.CONFIGURED;
        }
        @Override public Tag quarantined() { return quarantined == null ? null : quarantined.copy(); }
    }

    private SocietyGenerationStorage() {}

    /** Missing metadata is ambiguous: it never proves that a world is new. */
    public static Snapshot read(CompoundTag nativeRoot) {
        Tag original = nativeRoot.get(TAG_KEY);
        if (original == null) return Snapshot.absent();
        try {
            // Preserve the original 25-byte settings-only format.
            if (original instanceof ByteArrayTag bytes)
                return Snapshot.configured(SocietyGenerationSettings.decode(bytes.getAsByteArray()));
            if (!(original instanceof CompoundTag tag) || !tag.getAllKeys().equals(Set.of("schema", "settings", "guilds"))
                    || !tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != MANIFEST_SCHEMA
                    || !tag.contains("settings", Tag.TAG_BYTE_ARRAY) || !tag.contains("guilds", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unsupported society founding envelope");
            return Snapshot.configured(SocietyGenerationSettings.decode(tag.getByteArray("settings")),
                    FoundingGuildManifest.decode(tag.getByteArray("guilds")));
        } catch (IllegalArgumentException invalid) {
            LogUtils.getLogger().warn("Hunters & Gates preserved unreadable society generation metadata: {}", invalid.getMessage());
            return new Snapshot(null, null, original);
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
            tag.putInt("schema", MANIFEST_SCHEMA);
            tag.putByteArray("settings", snapshot.settings().encode());
            tag.putByteArray("guilds", snapshot.guilds().encode());
            nativeRoot.put(TAG_KEY, tag);
        }
    }
}
