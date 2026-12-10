package com.huntersandgates.client.settings;

import com.huntersandgates.client.controls.ControlPlan;
import com.huntersandgates.client.controls.NativeControlReview;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot.Row;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot.Section;
import com.huntersandgates.integration.IntegrationDiagnosticsNetwork;
import com.huntersandgates.integration.IntegrationHealthReport.Level;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Paged native operator observations. Opening, filtering and paging never apply changes. */
public final class IntegrationDiagnosticScreen extends Screen {
    private final Screen parent;
    private final ClientPacketListener connection;
    private IntegrationDiagnosticSnapshot snapshot;
    private List<Row> controls = List.of();
    private List<Row> filteredRows = List.of();
    private final List<Line> lines = new ArrayList<>();
    private record Line(FormattedCharSequence text, int color, boolean ink) {}
    private ReadingLayout reading;
    private int section = -1, page, x, y, w, h;
    private boolean issuesOnly, pending, refreshControls = true;
    private long request, requestedAt;
    private String notice = "Snapshot received. Refresh for current observations.";

    IntegrationDiagnosticScreen(Screen parent, IntegrationDiagnosticSnapshot snapshot) {
        super(Component.literal("System diagnostics"));
        this.parent = parent; this.snapshot = snapshot; this.connection = Minecraft.getInstance().getConnection();
    }
    public IntegrationDiagnosticSnapshot snapshot() { return snapshot; }
    public boolean pending() { return pending; }
    public int page() { return page; }
    public int pages() { return reading == null ? 1 : reading.pages; }
    public int observedRows() { return snapshot.rows().size() + controls.size(); }
    public String sectionName() { return section < 0 ? "ALL" : Section.values()[section].name(); }
    public boolean issuesOnly() { return issuesOnly; }
    public long requestId() { return request; }
    public List<Row> filteredRows() { return filteredRows; }
    public List<Integer> bodyBounds() { return List.of(x + 10, y + 100, w - 20, reading == null ? 0 : reading.footer - 100); }
    public int visibleTextLines() { return reading == null ? 0 : reading.end - reading.first; }
    public int textPitch() { return reading == null ? 0 : reading.pitch; }
    public List<Integer> visibleLineColors() {
        return reading == null ? List.of() : lines.subList(reading.first, reading.end).stream().map(line -> line.ink() ? line.color() : 0).toList();
    }
    public boolean fits() { return reading != null && reading.footer + 20 <= h && x >= 0 && y >= 0 && x + w <= width && y + h <= height; }
    boolean sameConnection() { return connection != null && Minecraft.getInstance().getConnection() == connection && Minecraft.getInstance().player != null; }

    @Override protected void init() {
        font = CivicTypography.body(); w = Math.min(860, Math.max(0, width - 16)); h = Math.max(0, height - 16);
        x = (width - w) / 2; y = (height - h) / 2; reading = null; lines.clear(); filteredRows = List.of();
        if (refreshControls) { inspectControls(); refreshControls = false; }
        int pitch = Math.max(11, font.lineHeight + 2);
        if (w < 220 || h < 184 || !ReadingLayout.canFit(h, 100, pitch)) {
            if (w >= 40 && h >= 30) button("Done", x + 8, y + h - 26, w - 16, this::onClose, true, "Close diagnostics");
            return;
        }
        int third = (w - 24) / 3;
        button(section < 0 ? "All sections" : Section.values()[section].label(), x + 8, y + 56, third, () -> {
            section = section + 1 == Section.values().length ? -1 : section + 1; page = 0; rebuildWidgets();
        }, true, "Cycle health, transport, saved state, clocks, performance, providers and local controls");
        button(issuesOnly ? "Issues only" : "All observations", x + 12 + third, y + 56, third, () -> {
            issuesOnly = !issuesOnly; page = 0; rebuildWidgets();
        }, true, "Show blocked, warning and unobserved rows");
        button("Key Binds…", x + w - third - 8, y + 56, third, () -> {
            refreshControls = true; minecraft.setScreen(new KeyBindsScreen(this, minecraft.options));
        }, true, "Open Minecraft's native editor; the diagnostic view does not change bindings");
        var rows = new ArrayList<>(snapshot.rows()); rows.addAll(controls);
        filteredRows = rows.stream().filter(row -> section < 0 || row.section() == Section.values()[section])
                .filter(row -> !issuesOnly || row.level() != Level.READY && row.level() != Level.INACTIVE).toList();
        for (var row : filteredRows) {
            append("[" + row.level().name().replace('_', ' ') + "] " + row.section().label() + " / "
                    + row.code().replace('_', ' '), color(row.level()));
            append(row.detail(), CivicTheme.MUTED);
            append(" ", CivicTheme.MUTED);
        }
        if (lines.isEmpty()) append("No observations match this view.", CivicTheme.MUTED);
        reading = new ReadingLayout(h, 100, pitch, lines.size(), page); page = reading.page;
        int fourth = (w - 28) / 4, footer = y + h - 26;
        button("Previous", x + 8, footer, fourth, () -> { page--; rebuildWidgets(); }, page > 0, "Previous page");
        button("Refresh", x + 12 + fourth, footer, fourth, () -> IntegrationDiagnosticClient.refresh(this),
                !pending && sameConnection(), "Request a new server snapshot and inspect current local bindings");
        button("Next", x + 16 + 2 * fourth, footer, fourth, () -> { page++; rebuildWidgets(); }, page + 1 < reading.pages, "Next page");
        button("Done", x + w - fourth - 8, footer, fourth, this::onClose, true, "Close diagnostics");
    }
    private Button button(String label, int left, int top, int width, Runnable action, boolean enabled, String hint) {
        var button = addRenderableWidget(CivicTheme.button(Component.literal(label), ignored -> action.run())
                .bounds(left, top, width, 18).build());
        button.active = enabled; button.setTooltip(Tooltip.create(Component.literal(hint))); return button;
    }
    private void append(String text, int color) {
        for (var line : font.split(Component.literal(text), w - 20)) lines.add(new Line(line, color, !text.isBlank()));
    }
    private static int color(Level level) {
        return switch (level) {
            case BLOCKED -> 0xffed9c9c; case WARNING -> 0xffe8c780;
            case UNOBSERVED -> 0xffa9c6de; case INACTIVE -> 0xffa7acb4; case READY -> 0xffa8d9b2;
        };
    }
    private void inspectControls() {
        var found = new ArrayList<Row>();
        try {
            var mc = Minecraft.getInstance();
            if (mc.options.keyMappings.length > 2048)
                throw new IllegalArgumentException("Native mapping inventory exceeds the observation bound");
            var nativeBindings = NativeControlReview.snapshot(mc);
            var conflicts = ControlPlan.inspect(nativeBindings, 64);
            found.add(new Row(Section.CONTROLS, "LOCAL_BINDINGS", conflicts.pairs().isEmpty() ? Level.READY : Level.WARNING,
                    nativeBindings.bindings().size() + " native mappings inspected; "
                            + (conflicts.truncated() ? "at least " : "") + conflicts.pairs().size()
                            + " overlapping action pairs. Intentional shared actions retain the existing control policy."));
            int index = 0;
            for (var conflict : conflicts.pairs()) {
                String detail = conflict.first().label() + " (" + NativeControlReview.display(conflict.first().chord())
                        + ") overlaps " + conflict.second().label() + " (" + NativeControlReview.display(conflict.second().chord()) + ").";
                if (detail.length() > IntegrationDiagnosticSnapshot.MAX_DETAIL)
                    detail = detail.substring(0, IntegrationDiagnosticSnapshot.MAX_DETAIL - 1) + "…";
                found.add(new Row(Section.CONTROLS, "INPUT_OVERLAP_" + ++index, Level.WARNING, detail));
            }
        } catch (RuntimeException unavailable) {
            found.add(new Row(Section.CONTROLS, "LOCAL_BINDINGS", Level.UNOBSERVED,
                    "Native mappings could not be inspected safely. Use Key Binds to review their current values."));
        }
        controls = List.copyOf(found);
    }
    void waiting(long request) {
        this.request = request; requestedAt = System.nanoTime(); pending = true;
        notice = "Refreshing server observations…"; rebuildWidgets();
    }
    void receive(IntegrationDiagnosticsNetwork.Reply reply) {
        if (!sameConnection() || !pending || reply.opening() || reply.requestId() != request) return;
        snapshot = reply.snapshot(); pending = false; refreshControls = true;
        notice = "Snapshot received. Live access and travel can change."; rebuildWidgets();
    }
    @Override public void tick() {
        if (pending && System.nanoTime() - requestedAt > 15_000_000_000L) {
            pending = false; notice = "No response yet. The previous snapshot is retained; refresh to retry."; rebuildWidgets();
        }
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        CivicTheme.background(g, width, height); CivicTheme.panel(g, x, y, w, h, false);
        CivicTheme.section(g, font, "WORLD / OBSERVATIONS", x, y, w);
        CivicTheme.heading(g, font, title.getString(), x + 8, y + 20, w - 16, 1f, CivicTheme.TEXT);
        if (reading == null) {
            if (w >= 60 && h >= 70) CivicTheme.line(g, font, "Increase window size or lower GUI scale.", x + 8, y + 46, w - 16, CivicTheme.MUTED);
            return;
        }
        CivicTheme.line(g, font, snapshot.summary(), x + 8, y + 39, w - 16, CivicTheme.TEXT);
        CivicTheme.line(g, font, notice + " Tick " + snapshot.gameTime() + " · " + (page + 1) + "/" + reading.pages,
                x + 8, y + 82, w - 16, CivicTheme.MUTED);
        for (int i = reading.first; i < reading.end; i++) {
            var line = lines.get(i); g.drawString(font, line.text(), x + 10, y + reading.y(i), line.color(), false);
        }
    }
}
