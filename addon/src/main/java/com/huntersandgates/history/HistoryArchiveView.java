package com.huntersandgates.history;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Bounded public-only display contract; no source UUIDs, actor IDs or private text. */
public final class HistoryArchiveView {
    public static final int MAX_RECORDS = WorldChronicle.MAX_EVENTS, PAGE_SIZE = 8, MAX_LABEL = 80;
    public static final int MAX_PAGE = (MAX_RECORDS - 1) / PAGE_SIZE;
    public enum Group { HUNTERS, SOCIETY, DIPLOMACY, CRISES, CONTEXT }
    public enum Provenance { RECORDED, OBSERVED, BACKSTORY, UNVERIFIED }
    public enum Filter {
        ALL("All records"), HUNTERS("Hunters"), SOCIETY("Society"), DIPLOMACY("Diplomacy"),
        CRISES("Crises"), CONTEXT("Earlier eras"), RUMORS("Unverified");
        private final String label;
        Filter(String label) { this.label = label; }
        public String label() { return label; }
        boolean accepts(Row row) {
            return switch (this) {
                case ALL -> true;
                case RUMORS -> row.provenance() == Provenance.UNVERIFIED;
                default -> name().equals(row.group().name());
            };
        }
    }
    public enum Status { READY, NOT_CONFIGURED, UNAVAILABLE, BUSY }
    public record Row(long cycle, Group group, Provenance provenance, String country, String title) {
        public Row {
            Objects.requireNonNull(group);
            Objects.requireNonNull(provenance);
            if (cycle < 0 && provenance != Provenance.BACKSTORY)
                throw new IllegalArgumentException("Negative live history cycle");
            country = label(country);
            title = label(title);
        }
    }
    /** -1 ceiling refreshes the public snapshot; nonnegative ceilings freeze its append prefix. */
    public record Query(Filter filter, int page, int ceiling) {
        public Query {
            Objects.requireNonNull(filter);
            if (page < 0 || page > MAX_PAGE || ceiling < -1 || ceiling > MAX_RECORDS)
                throw new IllegalArgumentException("Invalid public archive query");
        }
        public static Query initial() { return new Query(Filter.ALL, 0, -1); }
    }
    public record View(Status status, Filter filter, int page, int total, int ceiling,
                       boolean incomplete, List<Row> rows) {
        public View {
            Objects.requireNonNull(status);
            Objects.requireNonNull(filter);
            rows = List.copyOf(rows);
            if (page < 0 || page > MAX_PAGE || total < 0 || total > MAX_RECORDS ||
                    ceiling < total || ceiling > MAX_RECORDS ||
                    page > Math.max(0, (total - 1) / PAGE_SIZE) ||
                    rows.size() != Math.min(PAGE_SIZE, Math.max(0, total - page * PAGE_SIZE)) ||
                    rows.stream().anyMatch(row -> !filter.accepts(row)) ||
                    (status != Status.READY && (total != 0 || ceiling != 0)))
                throw new IllegalArgumentException("Invalid public archive page");
        }
        public int pages() { return Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE); }
    }
    private HistoryArchiveView() {}

    public static View unavailable(Status status, Filter filter) {
        if (status == Status.READY) throw new IllegalArgumentException("Ready archive requires data");
        return new View(status, filter, 0, 0, 0, false, List.of());
    }

    /** Input must already be public, in append order. Freeze before filtering and sorting. */
    public static View select(List<Row> publicRows, Query query, boolean incomplete) {
        Objects.requireNonNull(publicRows);
        Objects.requireNonNull(query);
        if (publicRows.size() > MAX_RECORDS) throw new IllegalArgumentException("Oversized public archive");
        int ceiling = query.ceiling() < 0 ? publicRows.size() : Math.min(query.ceiling(), publicRows.size());
        var matching = new ArrayList<Row>();
        for (int i = ceiling - 1; i >= 0; i--) {
            Row row = Objects.requireNonNull(publicRows.get(i));
            if (query.filter().accepts(row)) matching.add(row);
        }
        // Stable sort preserves newest append first for equal cycles.
        matching.sort(Comparator.comparingLong(Row::cycle).reversed());
        int total = matching.size();
        int page = Math.min(query.page(), Math.max(0, (total - 1) / PAGE_SIZE));
        int start = page * PAGE_SIZE;
        return new View(Status.READY, query.filter(), page, total, ceiling, incomplete,
                matching.subList(start, Math.min(total, start + PAGE_SIZE)));
    }

    private static String label(String value) {
        if (value == null || value.isBlank() || value.length() > MAX_LABEL ||
                value.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x00a7))
            throw new IllegalArgumentException("Invalid public archive label");
        return value;
    }
}
