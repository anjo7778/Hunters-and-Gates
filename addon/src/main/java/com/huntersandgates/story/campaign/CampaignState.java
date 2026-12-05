package com.huntersandgates.story.campaign;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Private narrative memory. Native mods remain the only owners of progression and encounters. */
public record CampaignState(int schema, boolean started, boolean enabled, String eraId,
                            long revision, Offer offer, Approach approach,
                            List<Receipt> receipts, List<JournalEntry> journal) {
    public static final int SCHEMA = 1;
    public static final int MAX_JOURNAL = 32;
    public static final int MAX_SOURCE = 160;

    /** These identifiers match the persisted Society/WorldChronicle contract. */
    public enum StartingEra { FIRST_AWAKENING, DEVELOPING, ESTABLISHED, VETERAN }
    public enum Offer { LOCKED, AVAILABLE, ACCEPTED, DEFERRED, RESOLVED }
    public enum Approach { UNDECIDED, CAUTIOUS, BOLD }
    public enum Provenance { LIVE_OBSERVATION, NATIVE_SNAPSHOT }
    public enum Milestone {
        AWAKENED, ORDINARY_GATE_ENTERED, ORDINARY_GATE_CLEARED,
        CARTENON_GATE_DISCOVERED, CARTENON_TEMPLE_ENTERED,
        NATIVE_SYSTEM_OBSERVED, NATIVE_SYSTEM_DECLINED,
        RETURN_TEMPLE_ENTERED, RETURN_TEMPLE_CLEARED
    }
    public enum JournalKind {
        STARTED, ERA_BOUND, RESUMED, PAUSED,
        LEAD_ACCEPTED, LEAD_DEFERRED, LEAD_REOPENED, CAUTIOUS_APPROACH, BOLD_APPROACH,
        AWAKENED, ORDINARY_GATE_ENTERED, ORDINARY_GATE_CLEARED,
        CARTENON_GATE_DISCOVERED, CARTENON_TEMPLE_ENTERED,
        NATIVE_SYSTEM_OBSERVED, NATIVE_SYSTEM_DECLINED,
        RETURN_TEMPLE_ENTERED, RETURN_TEMPLE_CLEARED
    }

    public record Receipt(Milestone milestone, String sourceId, long worldDay, Provenance provenance) {
        public Receipt {
            Objects.requireNonNull(milestone); Objects.requireNonNull(provenance);
            if (sourceId == null || sourceId.isBlank() || sourceId.length() > MAX_SOURCE
                    || !sourceId.matches("[A-Za-z0-9_:/.-]+") || worldDay < 0)
                throw new IllegalArgumentException("Invalid campaign evidence");
            if (provenance == Provenance.NATIVE_SNAPSHOT
                    && (milestone == Milestone.ORDINARY_GATE_ENTERED || milestone == Milestone.ORDINARY_GATE_CLEARED))
                throw new IllegalArgumentException("Raid outcomes require an actual observation");
        }
    }

    public record JournalEntry(long sequence, JournalKind kind, long worldDay) {
        public JournalEntry {
            Objects.requireNonNull(kind);
            if (sequence < 1 || worldDay < 0) throw new IllegalArgumentException("Invalid journal entry");
        }
    }

    public CampaignState {
        Objects.requireNonNull(eraId); Objects.requireNonNull(offer); Objects.requireNonNull(approach);
        receipts = List.copyOf(receipts); journal = List.copyOf(journal);
        if (schema != SCHEMA || revision < 0 || receipts.size() > Milestone.values().length
                || journal.size() > MAX_JOURNAL || (!eraId.isEmpty() && !knownEra(eraId))
                || receipts.stream().map(Receipt::milestone).distinct().count() != receipts.size())
            throw new IllegalArgumentException("Invalid campaign state");
        long previous = 0;
        for (var entry : journal) {
            if (entry.sequence() <= previous || entry.sequence() > revision)
                throw new IllegalArgumentException("Invalid journal ordering");
            previous = entry.sequence();
        }
        if (!started && (enabled || !eraId.isEmpty() || revision != 0 || offer != Offer.LOCKED
                || approach != Approach.UNDECIDED || !receipts.isEmpty() || !journal.isEmpty()))
            throw new IllegalArgumentException("Unstarted campaign contains history");
        if (started && (revision == 0 || journal.isEmpty()))
            throw new IllegalArgumentException("Started campaign lacks its journal");
        boolean nativeResolved = receipts.stream().anyMatch(r -> r.milestone() == Milestone.NATIVE_SYSTEM_OBSERVED
                || r.milestone() == Milestone.NATIVE_SYSTEM_DECLINED);
        if (nativeResolved != (offer == Offer.RESOLVED))
            throw new IllegalArgumentException("Invitation does not match native resolution");
    }

    public static CampaignState empty() {
        return new CampaignState(SCHEMA, false, false, "", 0, Offer.LOCKED,
                Approach.UNDECIDED, List.of(), List.of());
    }

    public boolean has(Milestone milestone) {
        return receipts.stream().anyMatch(r -> r.milestone() == milestone);
    }

    public Optional<Receipt> receipt(Milestone milestone) {
        return receipts.stream().filter(r -> r.milestone() == milestone).findFirst();
    }

    public Optional<StartingEra> startingEra() {
        return eraId.isEmpty() ? Optional.empty() : Optional.of(StartingEra.valueOf(eraId));
    }

    public static boolean knownEra(String id) {
        if (id == null) return false;
        try { StartingEra.valueOf(id); return true; }
        catch (IllegalArgumentException invalid) { return false; }
    }
}
