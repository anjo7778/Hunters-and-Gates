package com.huntersandgates.integration;

import java.util.List;
import java.util.Objects;

/** Bounded immutable observations. This is never a service-admission receipt. */
public record IntegrationDiagnosticSnapshot(long gameTime, String summary, List<Row> rows) {
    public static final int MAX_ROWS = 160, MAX_CODE = 96, MAX_DETAIL = 1024, MAX_SUMMARY = 256;
    public enum Section {
        HEALTH("Health"), TRANSPORT("Transport"), SAVES("Saved state"),
        CLOCK("Clocks"), PERFORMANCE("Performance"), MODS("Providers"), CONTROLS("Controls");
        private final String label;
        Section(String label) { this.label = label; }
        public String label() { return label; }
    }
    public record Row(Section section, String code, IntegrationHealthReport.Level level, String detail) {
        public Row {
            Objects.requireNonNull(section); Objects.requireNonNull(level);
            code = bounded(code, MAX_CODE); detail = bounded(detail, MAX_DETAIL);
        }
    }
    public IntegrationDiagnosticSnapshot {
        summary = bounded(summary, MAX_SUMMARY);
        rows = List.copyOf(rows);
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("Too many diagnostic observations");
    }
    private static String bounded(String value, int maximum) {
        Objects.requireNonNull(value);
        if (value.isBlank() || value.length() > maximum || value.indexOf('\0') >= 0)
            throw new IllegalArgumentException("Invalid diagnostic text");
        return value;
    }
    public static IntegrationDiagnosticSnapshot denied() {
        return new IntegrationDiagnosticSnapshot(0, "Operator permission is required to inspect this world.", List.of());
    }
}
