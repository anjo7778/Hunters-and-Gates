package com.huntersandgates.society.network;

import java.util.List;

/** Deliberately public projections: no native profile NBT, potential or powers. */
public final class SocietyView {
    public static final int PAGE_SIZE = 20;
    public enum Page {
        OVERVIEW("Society"), HUNTERS("Hunters"), ACADEMY("Academies"), MARKET("Market"),
        SERVICES("Services"), ASSOCIATION("Association"), NEWS("News"), SETTINGS("Policies"),
        TOURNAMENTS("Tournaments");
        private final String label;
        Page(String label) { this.label = label; }
        public String label() { return label; }
    }
    public record Action(String verb, String label, String valueHint) {}
    public record Row(String id, String title, List<String> lines, List<Action> actions) {
        public Row { lines = List.copyOf(lines); actions = List.copyOf(actions); }
    }
    public record Snapshot(Page page, int offset, int total, long revision, long cycle, boolean healthy,
                           boolean canEdit, String status, String message, List<Row> rows) {
        public Snapshot { rows = List.copyOf(rows); }
    }
    private SocietyView() {}
}
