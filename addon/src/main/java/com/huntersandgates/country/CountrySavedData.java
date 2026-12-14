package com.huntersandgates.country;

import com.mojang.logging.LogUtils;
import com.huntersandgates.worldgen.provider.CityGenerationProvider.Origin;
import java.util.Optional;
import java.util.function.Supplier;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** All regional outcomes and their work cursor share one saved-data transaction. */
public final class CountrySavedData extends SavedData {
    public static final String NAME = "huntersgates_countries";
    private final CountryState state;
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public CountrySavedData(CountryState state) { this.state = state; setDirty(); }
    public CountryState state() {
        if (!healthy()) throw new IllegalStateException("Saved country data is preserved read-only");
        return state;
    }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public static CountrySavedData load(CompoundTag root, HolderLookup.Provider registries) {
        return decode(root, state -> {});
    }

    /** Bind the decoded record to this Overworld before publishing it or permitting edits. */
    static CountrySavedData loadForWorld(CompoundTag root, HolderLookup.Provider registries, long seed,
                                         Supplier<Optional<Origin>> terrain) {
        return decode(root, state -> {
            if (state.seed() != seed) throw new IllegalArgumentException("Country and Overworld seeds disagree");
            if (state.countries().getFirst().geography() == null) return;
            Origin expected = terrain.get().orElseThrow(() -> new IllegalArgumentException("Missing geographic provider"));
            if (state.config().originX() != expected.x() || state.config().originZ() != expected.z())
                throw new IllegalArgumentException("Saved country and provider origins disagree");
        });
    }

    private static CountrySavedData decode(CompoundTag root, java.util.function.Consumer<CountryState> validate) {
        try {
            if (root.size() != 2 || !root.contains("schema", Tag.TAG_INT) || (root.getInt("schema") != 1&&root.getInt("schema") != 2)
                    || !root.contains("state_json", Tag.TAG_BYTE_ARRAY)) throw new IllegalArgumentException("Unknown country schema");
            byte[] bytes = root.getByteArray("state_json");
            if (bytes.length > CountryCodec.MAX_BYTES) throw new IllegalArgumentException("Oversized country checkpoint");
            String json = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
            CountrySavedData data = new CountrySavedData(CountryCodec.read(json));
            if((root.getInt("schema")==2)!=data.state.config().settlementLayout().modern())throw new IllegalArgumentException("Country schema and explicit settlement layout disagree");
            validate.accept(data.state);
            data.setDirty(false); return data;
        } catch (Exception invalid) {
            CountrySavedData data = new CountrySavedData(null); data.quarantined = root.copy(); data.setDirty(false);
            LogUtils.getLogger().error("Hunters & Gates preserved unreadable country data: {}", invalid.getMessage());
            return data;
        }
    }
    public static CountrySavedData unreadableFile() {
        CountrySavedData data = new CountrySavedData(null); data.unreadableFile = true; data.setDirty(false); return data;
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite unreadable country file");
        byte[] bytes = CountryCodec.write(state).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > CountryCodec.MAX_BYTES) throw new IllegalStateException("Country checkpoint exceeds byte limit");
        root.putInt("schema", state.config().settlementLayout().modern()?2:1); root.putByteArray("state_json", bytes); return root;
    }
}
