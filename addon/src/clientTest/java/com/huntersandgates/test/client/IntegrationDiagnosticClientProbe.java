package com.huntersandgates.test.client;

import com.huntersandgates.client.controls.ControlPlan;
import com.huntersandgates.client.controls.NativeControlReview;
import com.huntersandgates.client.settings.IntegrationDiagnosticClient;
import com.huntersandgates.client.settings.IntegrationDiagnosticScreen;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot;
import com.huntersandgates.integration.IntegrationDiagnosticsNetwork;
import com.huntersandgates.integration.IntegrationHealthReport;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.player.Player;

/** Actual command/payload/widgets/framebuffer and connection lifecycle. No world mutations. */
public final class IntegrationDiagnosticClientProbe {
    private static final Map<String, Object> evidence = new LinkedHashMap<>();
    private static ControlPlan.Snapshot original;
    private static List<String> savedKeys;
    private static Screen parent;
    private static int oldScale;
    private static boolean active;
    private static Player firstPlayer;
    private static ClientPacketListener firstConnection;
    private static IntegrationDiagnosticSnapshot beforeRefresh;
    private IntegrationDiagnosticClientProbe() {}
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalStateException(message); }
    private static IntegrationDiagnosticScreen screen(Minecraft mc) {
        if (!(mc.screen instanceof IntegrationDiagnosticScreen screen)) throw new IllegalStateException("Native diagnostics screen absent");
        return screen;
    }
    private static List<String> savedKeys(Minecraft mc) {
        try { return Files.readAllLines(mc.gameDirectory.toPath().resolve("options.txt")).stream().filter(line -> line.startsWith("key_")).sorted().toList(); }
        catch (Exception failure) { throw new IllegalStateException("Cannot observe native saved bindings", failure); }
    }
    private static void unchanged(Minecraft mc) {
        require(original.equals(NativeControlReview.snapshot(mc)) && savedKeys.equals(savedKeys(mc)),
                "Read-only diagnostics changed an actual native or saved key mapping");
    }
    private static void click(Minecraft mc, String label) {
        var current = mc.screen;
        var button = current.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(item -> item.getMessage().getString().equals(label)).findFirst().orElseThrow();
        require(button.active && button.visible, "Native diagnostic control is disabled: " + label);
        require(current.mouseClicked(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, 0),
                "Native diagnostic mouse event was not handled: " + label);
        if (mc.screen != null) mc.screen.mouseReleased(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, 0);
    }
    public static void begin(Minecraft mc) {
        require(original == null && mc.player != null && mc.getConnection() != null, "Diagnostic probe requires its first actual connection");
        original = NativeControlReview.snapshot(mc); savedKeys = savedKeys(mc);
        parent = mc.screen; oldScale = mc.options.guiScale().get(); active = true;
        firstPlayer = mc.player; firstConnection = mc.getConnection();
        mc.getConnection().sendCommand("hgintegration ui");
    }
    public static boolean ready(Minecraft mc) {
        return mc.screen instanceof IntegrationDiagnosticScreen screen && !screen.pending()
                && screen.snapshot().rows().size() >= 20;
    }
    public static void opened(Minecraft mc) {
        var screen = screen(mc); unchanged(mc);
        require(screen.fits() && !screen.isPauseScreen(), "Native diagnostic reader must fit without pausing simulation");
        evidence.put("command_opened", true); evidence.put("non_pausing", true);
        evidence.put("first_tick", screen.snapshot().gameTime()); evidence.put("mapping_count", original.bindings().size());
    }
    public static void scale(Minecraft mc, int scale) {
        require(scale == 1 || scale == 2, "Unsupported diagnostic capture scale");
        mc.options.guiScale().set(scale); mc.resizeDisplay();
        require(screen(mc).fits(), "Diagnostic reader must fit the actual resized viewport"); unchanged(mc);
    }
    public static void page(Minecraft mc, boolean next) {
        var screen = screen(mc); int before = screen.page(); click(mc, next ? "Next" : "Previous");
        require(screen.page() == before + (next ? 1 : -1), "Native diagnostic pager did not change one page");
        evidence.put(next ? "next_page" : "previous_page", true); unchanged(mc);
    }
    public static void section(Minecraft mc, String name) {
        var screen = screen(mc);
        for (int i = 0; i <= IntegrationDiagnosticSnapshot.Section.values().length && !screen.sectionName().equals(name); i++) {
            var label = screen.sectionName().equals("ALL") ? "All sections" : IntegrationDiagnosticSnapshot.Section.valueOf(screen.sectionName()).label();
            click(mc, label);
        }
        require(screen.sectionName().equals(name) && screen.page() == 0, "Native section selector did not reach its exact view");
        require(name.equals("ALL") || screen.filteredRows().stream().allMatch(row -> row.section().name().equals(name)),
                "Native diagnostic section includes unrelated rows");
        unchanged(mc);
    }
    public static void issues(Minecraft mc, boolean enabled) {
        var screen = screen(mc); if (screen.issuesOnly() != enabled) click(mc, enabled ? "All observations" : "Issues only");
        require(screen.issuesOnly() == enabled, "Native diagnostic issue selector did not change");
        if (enabled) require(!screen.filteredRows().isEmpty() && screen.filteredRows().stream().allMatch(row ->
                        row.level() != IntegrationHealthReport.Level.READY && row.level() != IntegrationHealthReport.Level.INACTIVE),
                "Issue filtering included an inactive or ready row, or lacked actual unobserved/blocked rows");
        evidence.put("issue_filter", true); unchanged(mc);
    }
    private static void dispatchNegativeControl(IntegrationDiagnosticsNetwork.Received received) {
        try {
            var method = IntegrationDiagnosticClient.class.getDeclaredMethod("receive", IntegrationDiagnosticsNetwork.Received.class);
            method.setAccessible(true); method.invoke(null, received);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException("Cannot exercise the actual client rejection handler", failure); }
    }
    public static void refresh(Minecraft mc) {
        var screen = screen(mc); beforeRefresh = screen.snapshot(); click(mc, "Refresh");
        require(screen.pending() && screen.requestId() > 0, "Actual refresh did not issue a correlated read payload");
        long wrong = screen.requestId() == 1 ? 2 : screen.requestId() - 1;
        dispatchNegativeControl(new IntegrationDiagnosticsNetwork.Received(mc.player,
                new IntegrationDiagnosticsNetwork.Reply(false, wrong, IntegrationDiagnosticSnapshot.denied())));
        require(screen.pending() && screen.snapshot() == beforeRefresh, "Wrong refresh identity replaced the retained native snapshot");
        evidence.put("wrong_request_handler_rejected", true);
    }
    public static boolean refreshed(Minecraft mc) {
        return ready(mc) && screen(mc).snapshot() != beforeRefresh;
    }
    public static void recordRefresh(Minecraft mc) {
        var screen = screen(mc);
        require(!screen.pending() && screen.snapshot() != beforeRefresh && screen.snapshot().gameTime() >= beforeRefresh.gameTime(),
                "Current production reply did not replace the requested observation");
        evidence.put("payload_refreshed", true); evidence.put("refresh_tick", screen.snapshot().gameTime());
        evidence.put("refresh_request", screen.requestId()); unchanged(mc);
    }
    public static void nativeEditor(Minecraft mc) {
        var screen = screen(mc); click(mc, "Key Binds…");
        require(mc.screen instanceof KeyBindsScreen, "Diagnostics did not open the native Key Binds editor");
        mc.screen.onClose(); require(mc.screen == screen, "Native Key Binds did not return to the same diagnostics screen");
        unchanged(mc); evidence.put("native_editor_returned", true);
    }
    public static Map<String, Object> frame(Minecraft mc) {
        var screen = screen(mc); unchanged(mc);
        require(screen.fits() && !screen.pending() && screen.visibleTextLines() > 1, "Incomplete native diagnostic framebuffer state");
        for (var child : screen.children()) if (child instanceof Button button)
            require(button.getX() >= 0 && button.getY() >= 0 && button.getWidth() > 0
                            && button.getX() + button.getWidth() <= screen.width && button.getY() + button.getHeight() <= screen.height,
                    "A native diagnostic control lies outside the actual viewport");
        var row = new LinkedHashMap<String, Object>();
        row.put("screen", "huntersgates_integration_diagnostics"); row.put("gui_width", screen.width); row.put("gui_height", screen.height);
        row.put("gui_scale", mc.options.guiScale().get()); row.put("page", screen.page()); row.put("pages", screen.pages());
        row.put("section", screen.sectionName()); row.put("issues_only", screen.issuesOnly()); row.put("pending", screen.pending());
        row.put("observed_rows", screen.observedRows()); row.put("filtered_rows", screen.filteredRows().size()); row.put("fits", screen.fits());
        row.put("snapshot_tick", screen.snapshot().gameTime()); row.put("body_bounds", screen.bodyBounds());
        row.put("visible_text_lines", screen.visibleTextLines()); row.put("text_pitch", screen.textPitch()); row.put("line_colors", screen.visibleLineColors());
        return Map.copyOf(row);
    }
    public static void finish(Minecraft mc) { unchanged(mc); cleanup(mc); evidence.put("bindings_unchanged", true); evidence.put("first_view_restored", true); }
    public static void rejoin(Minecraft mc) {
        require(mc.player != null && mc.player != firstPlayer && mc.getConnection() != null && mc.getConnection() != firstConnection,
                "Diagnostic rejoin requires the actual new native player and connection");
        parent = mc.screen; oldScale = mc.options.guiScale().get(); active = true;
        dispatchNegativeControl(new IntegrationDiagnosticsNetwork.Received(firstPlayer,
                new IntegrationDiagnosticsNetwork.Reply(true, 0, IntegrationDiagnosticSnapshot.denied())));
        require(mc.screen == parent, "A prior connection's reply opened a reader in the new session");
        evidence.put("old_connection_handler_rejected", true); evidence.put("actual_rejoin", true);
        mc.getConnection().sendCommand("hgintegration ui");
    }
    public static void finishRejoin(Minecraft mc) {
        var screen = screen(mc); unchanged(mc);
        require(screen.snapshot().gameTime() >= ((Number) evidence.get("refresh_tick")).longValue(), "Rejoined diagnostics moved behind its saved world clock");
        evidence.put("rejoin_tick", screen.snapshot().gameTime()); evidence.put("rejoined_command_opened", true);
        cleanup(mc); evidence.put("rejoined_view_restored", true);
    }
    public static void cleanup(Minecraft mc) {
        if (!active) return;
        mc.options.guiScale().set(oldScale); mc.setScreen(parent); mc.resizeDisplay(); active = false;
    }
    public static Map<String, Object> evidence() { return Map.copyOf(evidence); }
}
