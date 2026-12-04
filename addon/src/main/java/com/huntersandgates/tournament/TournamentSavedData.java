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
    private AnnualTournamentSchedule annual = AnnualTournamentSchedule.disabled();
    private CompoundTag quarantined;
    private boolean unreadableFile;
    public TournamentSavedData(TournamentState state) { this.state = state; setDirty(); }
    public TournamentState state() {
        if (!healthy()) throw new IllegalStateException("Saved tournament data is preserved read-only");
        return Objects.requireNonNull(state);
    }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public AnnualTournamentSchedule annualSchedule() {
        if (!healthy()) throw new IllegalStateException("Saved tournament data is preserved read-only");
        return annual;
    }
    void configureAnnual(AnnualTournamentSchedule next) {
        if (!healthy()) throw new IllegalStateException("Saved tournament data is preserved read-only");
        if (!annual.equals(Objects.requireNonNull(next))) { annual = next; setDirty(); }
    }
    /**
     * Trusted server scheduler seam. The service checks the real loaded venue,
     * nearby players, geography and active clock before calling. The proposal
     * and calendar watermark are kept in the SAME native tournament save.
     * This opens registration only and never produces entrants or prizes.
     */
    public TournamentState.Event proposeAnnual(java.util.UUID epoch, long day, long worldSeed,
            TournamentState.ArenaSite site, int country, long nativeCycle, long drawSeed) {
        if (!healthy() || !state.enabled() || state.revision() == Long.MAX_VALUE) return null;
        long year = annual.dueYear(epoch, day);
        if (year == 0 || site == null || !site.equals(state.arenaSite(site.id()))) return null;
        var id = AnnualTournamentSchedule.eventId(worldSeed, year);
        var next = annual.offered(epoch, day, year);
        if (state.wasIssued(id)) { configureAnnual(next); return null; }
        var rules = new TournamentState.Rules(TournamentState.Kind.INTERNATIONAL,
                TournamentState.Division.OPEN_SUPPRESSED, TournamentState.Format.INDIVIDUAL,
                com.huntersandgates.platform.HumanPotential.Rank.B, country, 8, 2400, 400);
        var event = state.create(id, "Annual Association Cup - Year " + year,
                rules, site.arena(), nativeCycle, drawSeed, 0);
        if (event != null) configureAnnual(next);
        return event;
    }
    public static TournamentSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            int schema = root.getInt("schema");
            if (!root.contains("schema", Tag.TAG_INT) || (schema != 1 && schema != 2) || !root.contains("state_json", Tag.TAG_BYTE_ARRAY)
                    || !root.getAllKeys().equals(schema == 1 ? java.util.Set.of("schema", "state_json") : java.util.Set.of("schema", "state_json", "annual")))
                throw new IllegalArgumentException("Unknown tournament schema");
            byte[] bytes = root.getByteArray("state_json"); if (bytes.length > TournamentCodec.MAX_BYTES) throw new IllegalArgumentException("Oversized tournament checkpoint");
            String json = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            var data = new TournamentSavedData(TournamentCodec.read(json));
            if (schema == 2) {
                if (!root.contains("annual", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing annual schedule");
                var a = root.getCompound("annual");
                if (!a.getAllKeys().equals(java.util.Set.of("epoch","first_year","last_offered_year"))
                        || !a.contains("epoch",Tag.TAG_STRING) || !a.contains("first_year",Tag.TAG_LONG)
                        || !a.contains("last_offered_year",Tag.TAG_LONG)) throw new IllegalArgumentException("Invalid annual schedule fields");
                String epoch = a.getString("epoch");
                var identity = epoch.isEmpty() ? null : java.util.UUID.fromString(epoch);
                if (identity != null && !identity.toString().equals(epoch)) throw new IllegalArgumentException("Noncanonical annual epoch");
                data.annual = new AnnualTournamentSchedule(identity,a.getLong("first_year"),a.getLong("last_offered_year"));
            }
            data.setDirty(false); return data;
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
        boolean legacy = annual.equals(AnnualTournamentSchedule.disabled());
        var result = new CompoundTag();
        result.putInt("schema", legacy ? 1 : 2); result.putByteArray("state_json", bytes);
        if (!legacy) {
            var a = new CompoundTag();
            a.putString("epoch", annual.epoch() == null ? "" : annual.epoch().toString());
            a.putLong("first_year",annual.firstYear()); a.putLong("last_offered_year",annual.lastOfferedYear());
            result.put("annual",a);
        }
        return result;
    }
}
