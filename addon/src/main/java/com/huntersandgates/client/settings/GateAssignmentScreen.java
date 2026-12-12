package com.huntersandgates.client.settings;

import com.huntersandgates.client.GateNavigationClient;
import com.huntersandgates.navigation.GateNavigation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Current registered destination; all Gate selection stays in the original authorized Hub. */
public final class GateAssignmentScreen extends Screen {
    private final Screen parent;
    private final Runnable openHunterHub;
    private final Runnable openOperations;
    private final Runnable openCareer;
    private final ClientPacketListener connection;
    private final ClientLevel level;
    private CivicTheme.CivicButton compass;
    private int x, y, w, h, footer, actionRow, scroll, visibleLines, totalLines;
    private Boolean requestedEnabled;
    private long requestedRevision;
    private int pendingTicks;
    private String notice = "";
    private record Line(FormattedCharSequence text, int color) {}

    public GateAssignmentScreen(Screen parent, Runnable openHunterHub, Runnable openOperations, Runnable openCareer) {
        super(Component.literal("My assignment"));
        this.parent = parent;
        this.openHunterHub = openHunterHub;
        this.openOperations = openOperations;
        this.openCareer = openCareer;
        this.connection = Minecraft.getInstance().getConnection();
        this.level = Minecraft.getInstance().level;
    }

    private boolean sameConnection() {
        var mc = Minecraft.getInstance();
        return connection != null && connection == mc.getConnection() && mc.player != null
                && level != null && level == mc.level;
    }

    @Override protected void init() {
        font = CivicTypography.body();
        w = Math.max(0, Math.min(720, width - 20));
        h = Math.max(0, height - 20);
        x = (width - w) / 2;
        y = (height - h) / 2;
        footer = y + h - 28;
        actionRow = footer - 26;
        compass = null;
        if (w < 220 || h < 136) {
            if (w >= 60 && h >= 50) button("Back", x + 8, footer, w - 16, this::onClose, "Return to the tablet");
            return;
        }
        int buttonWidth = (w - 32) / 3;
        button(w < 380 ? "Operations" : "Operations / Raids", x + 8, actionRow, buttonWidth,
                () -> openThroughParent(openOperations), "Open the authorized Operations page to review Gate registration and team options.");
        button(w < 330 ? "Career" : "Career record", x + 16 + buttonWidth, actionRow, buttonWidth,
                () -> openThroughParent(openCareer), "Review your recorded career progression in the Hunter Hub.");
        button(w < 380 ? "Resume" : "Return to world", x + 24 + buttonWidth * 2, actionRow, buttonWidth,
                this::returnToWorld, "Close the tablet. At the entrance, interact with the Gate to check current entry requirements.");
        compass = button("Compass", x + 8, footer, buttonWidth, this::toggleCompass,
                "Show or hide directions to your registered Gate. This choice is remembered.");
        button(w < 380 ? "Hunter Hub" : "Open Hunter Hub", x + 16 + buttonWidth, footer, buttonWidth,
                this::openHub, "Open the original authorized Hunter Hub.");
        button("Back", x + 24 + buttonWidth * 2, footer, buttonWidth, this::onClose, "Return to the tablet");
        updateCompass();
    }

    private CivicTheme.CivicButton button(String label, int left, int top, int width, Runnable action, String hint) {
        var button = addRenderableWidget(CivicTheme.button(Component.literal(label), ignored -> action.run())
                .bounds(left, top, width, 20).build());
        button.setTooltip(Tooltip.create(Component.literal(hint)));
        return button;
    }

    private void updateCompass() {
        if (compass == null) return;
        var view = GateNavigationClient.current();
        compass.setMessage(Component.literal(requestedEnabled != null ? "Saving..."
                : view.enabled() ? "Hide compass" : "Show compass"));
        compass.active = sameConnection() && GateNavigationClient.hasFreshView() && requestedEnabled == null;
    }

    private void toggleCompass() {
        if (!sameConnection() || requestedEnabled != null || !GateNavigationClient.hasFreshView()) return;
        boolean desired = !GateNavigationClient.current().enabled();
        requestedRevision = GateNavigationClient.revision();
        if (GateNavigationClient.setEnabled(desired)) {
            requestedEnabled = desired;
            pendingTicks = 0;
            notice = "Waiting for compass confirmation...";
            updateCompass();
        }
    }

    private void openHub() {
        openThroughParent(openHunterHub);
    }

    private void openThroughParent(Runnable action) {
        if (!sameConnection() || minecraft.screen != this) return;
        // The existing guarded opener requires its original tablet parent to be current.
        minecraft.setScreen(parent);
        if (minecraft.screen == parent) action.run();
    }

    private void returnToWorld() {
        if (sameConnection() && minecraft.screen == this) minecraft.setScreen(null);
    }

    @Override public void tick() {
        super.tick();
        if (!sameConnection()) {
            minecraft.setScreen(null);
            return;
        }
        if (requestedEnabled != null) {
            if (GateNavigationClient.hasFreshView() && GateNavigationClient.revision() != requestedRevision
                    && GateNavigationClient.current().enabled() == requestedEnabled) {
                notice = requestedEnabled ? "Compass enabled." : "Compass hidden.";
                requestedEnabled = null;
            } else if (++pendingTicks >= 100) {
                requestedEnabled = null;
                notice = "No confirmation yet. Check the compass setting before trying again.";
            }
        }
        updateCompass();
    }

    private List<Line> content() {
        var lines = new ArrayList<Line>();
        if (!GateNavigationClient.hasFreshView()) {
            append(lines, "Waiting for assignment update", CivicTheme.BLUE);
            append(lines, "Your current Gate registration will appear here when the connection updates.", CivicTheme.MUTED);
            return lines;
        }
        var view = GateNavigationClient.current();
        var summary = HunterJourneySummary.of(true, view);
        append(lines, summary.title(), CivicTheme.BLUE);
        append(lines, summary.detail(), CivicTheme.TEXT);
        var target = view.target();
        if (target != null) {
            append(lines, " ", CivicTheme.TEXT);
            append(lines, "Destination: " + HunterJourneySummary.dimensionName(target.dimension()), CivicTheme.TEXT);
            append(lines, "Entrance: X " + target.x() + "  Y " + target.y() + "  Z " + target.z(), CivicTheme.TEXT);
            String currentDimension = minecraft.level.dimension().location().toString();
            if (target.dimension().equals(currentDimension)
                    && (view.status() == GateNavigation.Status.REGISTERED || view.status() == GateNavigation.Status.LAST_KNOWN)) {
                var player = minecraft.player;
                var guide = GateNavigation.guidance(target, player.getX(), player.getY(), player.getZ(), player.getYRot());
                append(lines, guide.blocks() + " blocks away · " + guide.cardinal(), CivicTheme.GREEN);
            } else if (!target.dimension().equals(currentDimension)
                    && (view.status() == GateNavigation.Status.REGISTERED || view.status() == GateNavigation.Status.LAST_KNOWN)) {
                append(lines, "Return to " + HunterJourneySummary.dimensionName(target.dimension()) + " to follow this entrance.", CivicTheme.GOLD);
            }
        }
        if (view.status() == GateNavigation.Status.REGISTERED || view.status() == GateNavigation.Status.LAST_KNOWN) {
            append(lines, " ", CivicTheme.TEXT);
            append(lines, "Entry readiness", CivicTheme.BLUE);
            append(lines, "Return to the world and interact with the entrance. The Gate checks your current eligibility, team and entry terms; follow any reason it gives when entry is unavailable.", CivicTheme.TEXT);
        }
        append(lines, " ", CivicTheme.TEXT);
        append(lines, "Compass: " + (view.enabled() ? "On" : "Hidden")
                + ". Directions appear while travelling toward a registered Gate in the same dimension.", CivicTheme.MUTED);
        append(lines, "Operations / Raids opens Gate registration and team options. Career record opens your recorded progression.", CivicTheme.MUTED);
        append(lines, "Leaving the world cancels Gate registration and team reservations. Your compass choice is remembered.", CivicTheme.MUTED);
        return lines;
    }

    private void append(List<Line> lines, String text, int color) {
        for (var line : font.split(Component.literal(text), Math.max(1, w - 24))) lines.add(new Line(line, color));
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        CivicTheme.background(g, width, height);
        CivicTheme.panel(g, x, y, w, h, false);
        CivicTheme.header(g, font, x, y, w, "MY ASSIGNMENT", "Hunter Tablet / Gate registration");
        if (w < 220 || h < 136) {
            CivicTheme.line(g, font, "Increase window size or lower GUI scale.", x + 8, y + 44, w - 16, CivicTheme.MUTED);
            return;
        }
        var lines = content();
        int top = y + 45, pitch = font.lineHeight + 3;
        visibleLines = Math.max(1, (actionRow - top - 20) / pitch);
        totalLines = lines.size();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, totalLines - visibleLines)));
        int end = Math.min(totalLines, scroll + visibleLines);
        for (int i = scroll; i < end; i++) {
            var line = lines.get(i);
            g.drawString(font, line.text(), x + 12, top + (i - scroll) * pitch, line.color(), false);
        }
        String footerHint = totalLines > visibleLines
                ? (scroll + 1) + "–" + end + " of " + totalLines + " · Scroll for more" : notice;
        CivicTheme.line(g, font, footerHint, x + 12, actionRow - 13, w - 24, CivicTheme.MUTED);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseX >= x && mouseX <= x + w && mouseY >= y + 37 && mouseY < actionRow) {
            scroll = Math.max(0, Math.min(Math.max(0, totalLines - visibleLines), scroll - (int) Math.signum(vertical) * 2));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(sameConnection() ? parent : null); }
}
