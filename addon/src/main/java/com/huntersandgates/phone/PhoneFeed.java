package com.huntersandgates.phone;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Bounded, read-only projection of the existing public report feed. No subject IDs or private profile fields. */
public final class PhoneFeed {
    public static final int MAX_REPORTS = 20;
    public static final int MAX_TITLE = 128, MAX_DETAIL = 160;
    public record Source(UUID event, String topic, String name, String detail, int country,
                         long cycle, boolean anonymous, boolean verified) {}
    public record Report(String title, String detail, int country, long cycle, boolean verified) {
        public Report {
            Objects.requireNonNull(title); Objects.requireNonNull(detail);
            if (title.length() > MAX_TITLE || detail.length() > MAX_DETAIL
                    || country < 0 || country > 31 || cycle < 0) throw new IllegalArgumentException("Invalid phone report");
        }
    }
    public record Snapshot(boolean available, List<Report> reports) {
        public Snapshot {
            reports = List.copyOf(reports);
            if (reports.size() > MAX_REPORTS || (!available && !reports.isEmpty()))
                throw new IllegalArgumentException("Invalid phone feed");
        }
    }
    private PhoneFeed() {}
    public static Snapshot unavailable() { return new Snapshot(false, List.of()); }

    /** Source order is the Society report ledger's insertion order. Newest records first. */
    public static Snapshot project(List<Source> sources) {
        var reports = new ArrayList<Report>();
        var seen = new HashSet<UUID>();
        for (int i = sources.size() - 1; i >= 0 && reports.size() < MAX_REPORTS; i--) {
            Source s = sources.get(i);
            if (s == null || s.event() == null || s.country() < 0 || s.country() > 31
                    || s.cycle() < 0 || !seen.add(s.event())) continue;
            String subject = s.anonymous() ? "Undisclosed identity" : clean(s.name(), 80);
            // Even an incorrectly populated anonymous public record cannot expose its name or free-form detail here.
            String detail = s.anonymous() ? "Identity and identifying details withheld." : clean(s.detail(), MAX_DETAIL);
            reports.add(new Report(clean(clean(s.topic(), 40) + " · " + subject, MAX_TITLE),
                    detail, s.country(), s.cycle(), s.verified()));
        }
        return new Snapshot(true, reports);
    }
    private static String clean(String value, int limit) {
        if (value == null) return "";
        String safe = value.replaceAll("[\\p{Cntrl}\\u00a7]", " ").strip();
        if (safe.length() <= limit) return safe;
        int end = limit;
        if (Character.isHighSurrogate(safe.charAt(end - 1))) end--;
        return safe.substring(0, end);
    }
}
