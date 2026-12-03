package com.huntersandgates.story.campaign;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import static com.huntersandgates.story.campaign.CampaignState.*;

/** Pure transitions. Story choices change only this private journal, never native gameplay state. */
public final class CampaignRules {
    public enum Choice { ACCEPT, DEFER, REOPEN, CAUTIOUS, BOLD }

    /** Trusted server observations only. Never construct these from a client completion request. */
    public record Observation(Milestone milestone, String sourceId, long worldDay, Provenance provenance) {
        public Observation { new Receipt(milestone, sourceId, worldDay, provenance); }
    }

    private CampaignRules() {}

    /** Unknown history uses a neutral introduction. A confirmed era is bound once, never selected here. */
    public static CampaignState start(CampaignState before, String authoritativeEraId, long day) {
        Objects.requireNonNull(before); checkDay(day);
        if (authoritativeEraId == null || (!authoritativeEraId.isEmpty() && !knownEra(authoritativeEraId)))
            throw new IllegalArgumentException("Unknown authoritative starting era");
        if (before.started()) {
            var bound = bindEra(before, authoritativeEraId, day);
            return setEnabled(bound, true, day);
        }
        return new CampaignState(SCHEMA, true, true, authoritativeEraId, 1, Offer.LOCKED,
                Approach.UNDECIDED, List.of(), List.of(new JournalEntry(1, JournalKind.STARTED, day)));
    }

    public static CampaignState bindEra(CampaignState before, String authoritativeEraId, long day) {
        Objects.requireNonNull(before); checkDay(day);
        if (authoritativeEraId == null || (!authoritativeEraId.isEmpty() && !knownEra(authoritativeEraId)))
            throw new IllegalArgumentException("Unknown authoritative starting era");
        if (!before.started() || !before.eraId().isEmpty() || authoritativeEraId.isEmpty()) return before;
        return update(before, before.enabled(), authoritativeEraId, before.offer(), before.approach(),
                before.receipts(), JournalKind.ERA_BOUND, day);
    }

    public static CampaignState setEnabled(CampaignState before, boolean enabled, long day) {
        Objects.requireNonNull(before); checkDay(day);
        if (!before.started() || before.enabled() == enabled) return before;
        return update(before, enabled, before.eraId(), before.offer(), before.approach(), before.receipts(),
                enabled ? JournalKind.RESUMED : JournalKind.PAUSED, day);
    }

    public static CampaignState choose(CampaignState before, Choice choice, long day) {
        Objects.requireNonNull(before); Objects.requireNonNull(choice); checkDay(day);
        if (!before.started() || !before.enabled() || before.offer() == Offer.RESOLVED) return before;
        return switch (choice) {
            case ACCEPT -> before.offer() == Offer.AVAILABLE
                    ? update(before, true, before.eraId(), Offer.ACCEPTED, before.approach(), before.receipts(), JournalKind.LEAD_ACCEPTED, day)
                    : before;
            case DEFER -> before.offer() == Offer.AVAILABLE || before.offer() == Offer.ACCEPTED
                    ? update(before, true, before.eraId(), Offer.DEFERRED, before.approach(), before.receipts(), JournalKind.LEAD_DEFERRED, day)
                    : before;
            case REOPEN -> before.offer() == Offer.DEFERRED
                    ? update(before, true, before.eraId(), Offer.AVAILABLE, before.approach(), before.receipts(), JournalKind.LEAD_REOPENED, day)
                    : before;
            case CAUTIOUS, BOLD -> before.offer() == Offer.ACCEPTED && before.approach() == Approach.UNDECIDED
                    ? update(before, true, before.eraId(), before.offer(),
                        choice == Choice.CAUTIOUS ? Approach.CAUTIOUS : Approach.BOLD, before.receipts(),
                        choice == Choice.CAUTIOUS ? JournalKind.CAUTIOUS_APPROACH : JournalKind.BOLD_APPROACH, day)
                    : before;
        };
    }

    public static CampaignState observe(CampaignState before, Observation observation) {
        Objects.requireNonNull(before); Objects.requireNonNull(observation);
        if (!before.started() || !before.enabled() || before.has(observation.milestone())) return before;
        var receipts = new ArrayList<>(before.receipts());
        receipts.add(new Receipt(observation.milestone(), observation.sourceId(), observation.worldDay(), observation.provenance()));
        Offer offer = before.offer();
        if (observation.milestone() == Milestone.NATIVE_SYSTEM_OBSERVED
                || observation.milestone() == Milestone.NATIVE_SYSTEM_DECLINED) offer = Offer.RESOLVED;
        else if (offer == Offer.LOCKED && (observation.milestone() == Milestone.AWAKENED
                || observation.milestone() == Milestone.CARTENON_GATE_DISCOVERED)) offer = Offer.AVAILABLE;
        return update(before, before.enabled(), before.eraId(), offer, before.approach(), receipts,
                JournalKind.valueOf(observation.milestone().name()), observation.worldDay());
    }

    private static CampaignState update(CampaignState before, boolean enabled, String era, Offer offer,
                                        Approach approach, List<Receipt> receipts, JournalKind kind, long day) {
        if (before.revision() == Long.MAX_VALUE) throw new IllegalStateException("Campaign revision exhausted");
        long next = before.revision() + 1;
        var journal = new ArrayList<>(before.journal());
        journal.add(new JournalEntry(next, kind, day));
        if (journal.size() > MAX_JOURNAL) journal.removeFirst();
        return new CampaignState(SCHEMA, true, enabled, era, next, offer, approach, receipts, journal);
    }

    private static void checkDay(long day) {
        if (day < 0) throw new IllegalArgumentException("Negative world day");
    }
}
