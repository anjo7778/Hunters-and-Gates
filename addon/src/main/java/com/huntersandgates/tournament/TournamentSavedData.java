package com.huntersandgates.tournament;

import com.mojang.logging.LogUtils;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Malformed and future data stays read-only and is preserved byte-for-byte inside its NBT envelope. */
public final class TournamentSavedData extends SavedData {
    public static final String NAME = "huntersgates_tournaments";
    private final TournamentState state;
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public TournamentSavedData(TournamentState state) { this.state = state; setDirty(); }
    public TournamentState state() {
        if (!healthy()) throw new IllegalStateException("Saved tournament data is preserved read-only");
        return Objects.requireNonNull(state);
    }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public static TournamentSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            if (!root.contains("schema", Tag.TAG_INT) || root.getInt("schema") != 1 || !root.contains("state_json", Tag.TAG_BYTE_ARRAY)
                    || !root.getAllKeys().equals(java.util.Set.of("schema", "state_json"))) throw new IllegalArgumentException("Unknown tournament schema");
            byte[] bytes = root.getByteArray("state_json"); if (bytes.length > TournamentCodec.MAX_BYTES) throw new IllegalArgumentException("Oversized tournament checkpoint");
            String json = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            var data = new TournamentSavedData(TournamentCodec.read(json)); data.setDirty(false); return data;
        } catch (Exception invalid) {
            var data = new TournamentSavedData(null); data.quarantined = root.copy(); data.setDirty(false);
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable tournament data: {}", invalid.getMessage()); return data;
        }
    }
    public static TournamentSavedData unreadableFile() {
        var data = new TournamentSavedData(null); data.unreadableFile = true; data.setDirty(false); return data;
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite unreadable tournament file");
        byte[] bytes = TournamentCodec.write(state).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > TournamentCodec.MAX_BYTES) throw new IllegalStateException("Tournament checkpoint exceeds byte limit");
        root.putInt("schema", 1); root.putByteArray("state_json", bytes); return root;
    }
}
