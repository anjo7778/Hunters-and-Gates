package com.huntersandgates.history;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.util.Objects;

/** Independent extension in native Society storage. Never discard future or invalid data. */
public final class ChronicleStorage {
    public static final String TAG_KEY = "huntersgates_world_chronicle";
    public enum Status { ABSENT, CONFIGURED, QUARANTINED }

    public record Snapshot(WorldChronicle chronicle, Tag quarantined) {
        public Snapshot {
            if (chronicle != null && quarantined != null)
                throw new IllegalArgumentException("Ambiguous history state");
            if (quarantined != null) quarantined = quarantined.copy();
        }
        public static Snapshot absent() { return new Snapshot(null, null); }
        public static Snapshot configured(WorldChronicle chronicle) {
            return new Snapshot(Objects.requireNonNull(chronicle), null);
        }
        public Status status() {
            return quarantined != null ? Status.QUARANTINED :
                    chronicle == null ? Status.ABSENT : Status.CONFIGURED;
        }
        @Override public Tag quarantined() { return quarantined == null ? null : quarantined.copy(); }
    }

    private ChronicleStorage() {}

    public static Snapshot read(CompoundTag root) {
        Tag original = root.get(TAG_KEY);
        if (original == null) return Snapshot.absent();
        try {
            if (!(original instanceof ByteArrayTag bytes))
                throw new IllegalArgumentException("Unexpected history tag");
            return Snapshot.configured(ChronicleCodec.decode(bytes.getAsByteArray()));
        } catch (IllegalArgumentException invalid) {
            LogUtils.getLogger().warn("Hunters & Gates preserved unreadable world history: {}", invalid.getMessage());
            return new Snapshot(null, original);
        }
    }

    public static void write(Snapshot state, CompoundTag root) {
        Objects.requireNonNull(state);
        switch (state.status()) {
            case ABSENT -> { /* Absence is never a new-world signal. */ }
            case CONFIGURED -> root.putByteArray(TAG_KEY, ChronicleCodec.encode(state.chronicle()));
            case QUARANTINED -> root.put(TAG_KEY, state.quarantined());
        }
    }
}
