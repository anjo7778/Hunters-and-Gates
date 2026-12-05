package com.huntersandgates.history;

import com.huntersandgates.equipment.UniqueAegisHistory;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Read retained original-ledger receipts. No custody mutation or cross-file acknowledgment. */
public final class ArtifactChronicleSource {
    public static final int MAX_BUDGET = 4;
    public record Progress(int next, int examined, int accepted, int blocked, boolean changed,
                           UniqueAegisHistory.GapKind reason, UUID firstSource, long firstCycle) {}
    private ArtifactChronicleSource() {}

    public static WorldChronicle.Event project(UniqueAegisHistory.State state, UniqueAegisHistory.Receipt receipt) {
        var observed = receipt.observation();
        if (!receipt.event().equals(UniqueAegisHistory.eventId(state.adoption(), receipt.sequence(), observed)))
            throw new IllegalArgumentException("Artifact receipt identity differs");
        var subjects = new ArrayList<UUID>(); subjects.add(observed.identity()); subjects.add(observed.from().id());
        if (!observed.to().equals(observed.from())) subjects.add(observed.to().id());
        subjects.addAll(observed.originals());
        var kind = switch (observed.kind()) {
            case CORE_RECOVERED -> WorldChronicle.Kind.ARTIFACT_CORE_RECOVERED;
            case RESTORED -> WorldChronicle.Kind.ARTIFACT_RESTORED;
            case PLAYER_HANDOFF -> WorldChronicle.Kind.ARTIFACT_PLAYER_HANDOFF;
            case ESCROW_DEPOSITED -> WorldChronicle.Kind.ARTIFACT_ESCROW_DEPOSITED;
            case ESCROW_WITHDRAWN -> WorldChronicle.Kind.ARTIFACT_ESCROW_WITHDRAWN;
            case AUCTION_SETTLED -> WorldChronicle.Kind.ARTIFACT_AUCTION_SETTLED;
            case ESTATE_SETTLED -> WorldChronicle.Kind.ARTIFACT_ESTATE_SETTLED;
        };
        return new WorldChronicle.Event(receipt.event(), observed.cycle(), CivicChronicleSource.countryRegion(state.seed(), observed.country()),
                kind, WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PRIVATE, subjects, List.of());
    }

    /** Every examined row advances, including duplicates and blocked rows; retry wraps without pruning. */
    public static Progress advance(WorldChronicle archive, UniqueAegisHistory.State source, long currentCycle,
                                   long currentTick, int cursor, int budget) {
        var rows = source.receipts();
        if (cursor < 0 || cursor > rows.size() || budget < 1 || budget > MAX_BUDGET)
            throw new IllegalArgumentException("Invalid artifact import bound");
        if (rows.isEmpty()) return new Progress(0, 0, 0, 0, false, null, null, -1);
        int next = cursor % rows.size(), examined = 0, accepted = 0, blocked = 0;
        boolean changed = false; UniqueAegisHistory.GapKind reason = null; UUID first = null; long firstCycle = -1;
        for (int count = 0; count < Math.min(budget, rows.size()); count++) {
            var row = rows.get(next); next = (next + 1) % rows.size(); examined++;
            UniqueAegisHistory.GapKind failure = null;
            if (archive.seed() != source.seed() || archive.startCycle() != source.historyStart()
                    || row.observation().cycle() < source.adoptedCycle() || row.observation().tick() < source.adoptedTick()
                    || row.observation().cycle() > currentCycle || row.observation().tick() > currentTick)
                failure = UniqueAegisHistory.GapKind.ARCHIVE_CONFLICT;
            else {
                var event = project(source, row);
                if (!archive.containsRegion(event.region())) failure = UniqueAegisHistory.GapKind.ARCHIVE_CONFLICT;
                else {
                    int beforePending = archive.pendingCount(), beforeArchived = archive.archivedCount();
                    var offer = archive.capture(event);
                    if (offer == WorldChronicle.Offer.FULL) failure = UniqueAegisHistory.GapKind.ARCHIVE_UNAVAILABLE;
                    else if (offer == WorldChronicle.Offer.CONFLICT) failure = UniqueAegisHistory.GapKind.ARCHIVE_CONFLICT;
                    else accepted++;
                    changed |= beforePending != archive.pendingCount() || beforeArchived != archive.archivedCount();
                }
            }
            if (failure != null) {
                blocked++;
                if (reason == null) { reason = failure; first = row.event(); firstCycle = row.observation().cycle(); }
            }
        }
        return new Progress(next, examined, accepted, blocked, changed, reason, first, firstCycle);
    }
}
