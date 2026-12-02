package com.huntersandgates.society.generation;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Separate extension in the same native save; corrupt founding metadata never disables existing services. */
public final class SocietyGenerationStorage {
    public static final String TAG_KEY = "huntersgates_society_generation";
    public enum Status { ABSENT, CONFIGURED, QUARANTINED }

    public record Snapshot(SocietyGenerationSettings settings, Tag quarantined) {
        public Snapshot {
            if (settings != null && quarantined != null)
                throw new IllegalArgumentException("Generation data cannot be both configured and quarantined");
            if (quarantined != null) quarantined = quarantined.copy();
        }
        public static Snapshot absent() { return new Snapshot(null, null); }
        public static Snapshot configured(SocietyGenerationSettings settings) {
            return new Snapshot(java.util.Objects.requireNonNull(settings), null);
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
            if (!(original instanceof ByteArrayTag bytes))
                throw new IllegalArgumentException("Unexpected generation tag type");
            return Snapshot.configured(SocietyGenerationSettings.decode(bytes.getAsByteArray()));
        } catch (IllegalArgumentException invalid) {
            LogUtils.getLogger().warn("Hunters & Gates preserved unreadable society generation metadata: {}", invalid.getMessage());
            return new Snapshot(null, original);
        }
    }

    public static void write(Snapshot snapshot, CompoundTag nativeRoot) {
        if (snapshot == null || snapshot.status() == Status.ABSENT) return;
        if (snapshot.status() == Status.QUARANTINED) {
            nativeRoot.put(TAG_KEY, snapshot.quarantined());
        } else {
            nativeRoot.putByteArray(TAG_KEY, snapshot.settings().encode());
        }
    }
}
