package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Read-only display projections. No concealed identity, coordinates of undiscovered gates or hidden stats. */
public final class PhonePublic {
    public static final int MAX_RANKS = 54, MAX_TRENDS = 2, MAX_CRISISES = 20, MAX_LABEL = 80, MAX_DETAIL = 160;
    public record RankSource(UUID id, String category, String name, long score, String title, String evidence) {}
    public record Rank(String scope, String category, int place, String name, long score, String title, String evidence) {
        public Rank {
            text(scope, MAX_LABEL); text(category, MAX_LABEL); text(name, MAX_LABEL);
            text(title, MAX_LABEL); text(evidence, MAX_DETAIL);
            if (place < 1 || place > 3 || score < 1) throw new IllegalArgumentException("Invalid public standing");
        }
    }
    public record CrisisSource(UUID id, String name, String phase, String region, long day, String advisory) {}
    public record TrendStatus(String scope, boolean available, String notice, String windows) {
        public TrendStatus {
            text(scope, MAX_LABEL); text(notice, MAX_DETAIL); text(windows, MAX_DETAIL);
        }
    }
    public record Crisis(String name, String phase, String region, long day, String advisory) {
        public Crisis {
            text(name, MAX_LABEL); text(phase, MAX_LABEL); text(region, MAX_LABEL); text(advisory, MAX_DETAIL);
            if (day < 0) throw new IllegalArgumentException("Invalid public crisis day");
        }
    }
    public record Snapshot(boolean ranksAvailable, boolean crisesAvailable, List<Rank> ranks, List<Crisis> crises, List<TrendStatus> rising) {
        public Snapshot(boolean ranksAvailable, boolean crisesAvailable, List<Rank> ranks, List<Crisis> crises) {
            this(ranksAvailable, crisesAvailable, ranks, crises, List.of());
        }
        public Snapshot {
            ranks = List.copyOf(ranks); crises = List.copyOf(crises); rising = List.copyOf(rising);
            if (ranks.size() > MAX_RANKS || crises.size() > MAX_CRISISES || rising.size() > MAX_TRENDS
                    || (!ranksAvailable && (!ranks.isEmpty() || !rising.isEmpty())) || (!crisesAvailable && !crises.isEmpty()))
                throw new IllegalArgumentException("Invalid public phone snapshot");
        }
    }
    private PhonePublic() {}
    public static Snapshot unavailable() { return new Snapshot(false, false, List.of(), List.of()); }
    private static void text(String s, int max) {
        Objects.requireNonNull(s);
        if (s.length() > max) throw new IllegalArgumentException("Oversized public phone text");
    }

    /** Input is the already-authorized civic leaderboard projection, not raw NPC data. */
    static List<Rank> ranks(String scope, List<RankSource> records) {
        var sorted = records.stream().filter(r -> r != null && r.id() != null && r.category() != null
                        && r.name() != null && !r.name().isBlank() && r.score() > 0)
                .sorted(Comparator.comparing(RankSource::category)
                        .thenComparing(Comparator.comparingLong(RankSource::score).reversed())
                        .thenComparing(RankSource::name).thenComparing(RankSource::id)).toList();
        var out = new ArrayList<Rank>();
        var seen = new HashSet<UUID>();
        String category = null;
        int count = 0, place = 0;
        long score = -1;
        for (var r : sorted) {
            if (!r.category().equals(category)) {
                category = r.category(); count = 0; place = 0; score = -1; seen.clear();
            }
            if (count >= 3 || !seen.add(r.id())) continue;
            count++;
            if (r.score() != score) { place = count; score = r.score(); }
            out.add(new Rank(clean(scope, MAX_LABEL), clean(category.replace('_', ' '), MAX_LABEL), place,
                    clean(r.name(), MAX_LABEL), r.score(), clean(r.title(), MAX_LABEL), clean(r.evidence(), MAX_DETAIL)));
            if (out.size() >= MAX_RANKS / 2) break;
        }
        return List.copyOf(out);
    }

    /** Accept only the existing reported-crisis projection. No raw monster ledger access here. */
    static List<Crisis> crises(List<CrisisSource> records) {
        var seen = new HashSet<UUID>();
        return records.stream().filter(r -> r != null && r.id() != null && r.day() >= 0)
                .sorted(Comparator.comparingLong(CrisisSource::day).reversed().thenComparing(CrisisSource::id))
                .filter(r -> seen.add(r.id())).limit(MAX_CRISISES)
                .map(r -> new Crisis(clean(r.name(), MAX_LABEL), clean(r.phase().replace('_', ' '), MAX_LABEL),
                        clean(r.region(), MAX_LABEL), r.day(), clean(r.advisory(), MAX_DETAIL))).toList();
    }
    private static String clean(String value, int max) { return PhoneInbox.clean(value, max); }
}
