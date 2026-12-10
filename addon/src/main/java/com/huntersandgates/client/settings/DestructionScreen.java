package com.huntersandgates.client.settings;

import com.huntersandgates.destruction.DestructionNetwork;
import com.huntersandgates.destruction.DestructionPolicy;
import com.huntersandgates.destruction.DestructionPolicy.Mode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Native, scrollable world settings. Drafts change the world only through the explicit Apply action. */
public final class DestructionScreen extends Screen {
    private final Screen parent;
    private final Consumer<DestructionPolicy> creationCommit;
    private DestructionPolicy baseline, draft;
    private long revision = -1, requestId, requestStarted;
    private boolean requested, pending, pendingApply, canEdit, healthy, conflict;
    private int damaged, conflicts, left, panelWidth, listTop, listBottom;
    private String message;
    private SettingsList list;
    private Button apply, reload;
    private static final long[] DELAYS = {0, 6000, 12000, 24000, 48000, 72000, 168000};

    private DestructionScreen(Screen parent, DestructionPolicy initial, Consumer<DestructionPolicy> creationCommit) {
        super(Component.literal("Destruction & reconstruction"));
        this.parent = parent; this.creationCommit = creationCommit; baseline = draft = initial;
        canEdit = healthy = creationCommit != null;
        message = creationCommit == null ? "Loading destruction settings..." : "Choose how battles affect this new world.";
    }
    public static DestructionScreen forWorld(Screen parent) { return new DestructionScreen(parent, null, null); }
    public static DestructionScreen forCreation(Screen parent, DestructionPolicy initial, Consumer<DestructionPolicy> commit) {
        return new DestructionScreen(parent, initial, commit);
    }
    public DestructionPolicy draft() { return draft; }
    public long revision() { return revision; }
    public boolean pending() { return pending; }
    public boolean isCreationDraft() { return creationCommit != null; }
    public boolean hasConflict() { return conflict; }

    @Override protected void init() {
        font = CivicTypography.body(); panelWidth = Math.min(820, Math.max(160, width - 16)); left = (width - panelWidth) / 2;
        listTop = 60; listBottom = Math.max(listTop + 36, height - 60);
        list = addRenderableWidget(new SettingsList(panelWidth - 12, listBottom - listTop, listTop)); list.setX(left + 6);
        populate();
        int footerWidth = Math.min(570, width - 24), buttonWidth = (footerWidth - 8) / 3, x = (width - footerWidth) / 2;
        apply = addRenderableWidget(CivicTheme.button(Component.literal(isCreationDraft() ? "Use for this world" : "Apply changes"),
                ignored -> applyDraft()).bounds(x, height - 25, buttonWidth, 20).build());
        reload = addRenderableWidget(CivicTheme.button(Component.literal(isCreationDraft() ? "Revert changes" : "Reload current"), ignored -> {
            if (isCreationDraft()) { draft = baseline; message = "Unapplied changes reverted."; rebuildKeepingScroll(); }
            else DestructionClient.read(this);
        }).bounds(x + buttonWidth + 4, height - 25, buttonWidth, 20).build());
        addRenderableWidget(CivicTheme.button(Component.literal("Done"), ignored -> onClose())
                .bounds(x + 2 * (buttonWidth + 4), height - 25, buttonWidth, 20).build());
        updateButtons();
        if (!isCreationDraft() && !requested) { requested = true; DestructionClient.read(this); }
    }
    private void populate() {
        if (draft == null) return;
        list.row(new SettingRow("Battle damage", modeDescription(draft.mode()))
                .button("Mode: " + modeName(draft.mode()), () -> change(p -> p.withMode(Mode.values()[(p.mode().ordinal() + 1) % Mode.values().length]))));
        list.row(new SettingRow("Who can damage the environment", "Choose which supported attacks can affect nearby blocks.")
                .button("Player: " + on(draft.players()), () -> change(p -> p.withSources(!p.players(), p.npcs(), p.monsters())))
                .button("Hunters: " + on(draft.npcs()), () -> change(p -> p.withSources(p.players(), !p.npcs(), p.monsters())))
                .button("Monsters: " + on(draft.monsters()), () -> change(p -> p.withSources(p.players(), p.npcs(), !p.monsters()))));
        list.row(new SettingRow("Player property", "Choose whether registered player property can be damaged by supported attacks.")
                .button(draft.playerProperty() ? "Property: Vulnerable" : "Property: Protected", () -> change(p -> p.withPlayerProperty(!p.playerProperty()))));
        list.row(new SettingRow("Public rebuilding", "Allow eligible city services to rebuild damaged public areas when safe and funded.")
                .button("Automatic public repairs: " + on(draft.automaticPublicRepairs()), () -> change(p -> p.withAutomaticPublicRepairs(!p.automaticPublicRepairs()))));
        list.row(new SettingRow("Repair delay", "Repairs also require a safe area and available funds. Time passes while the world runs.")
                .button("Wait: " + delayLabel(draft.repairDelayTicks()), () -> change(p -> p.withRepairDelay(nextDelay(p.repairDelayTicks())))));
    }
    private static String on(boolean enabled) { return enabled ? "On" : "Off"; }
    private static String modeName(Mode mode) {
        return switch (mode) { case OFF -> "Disabled"; case VISUAL -> "Visual only"; case LIMITED -> "Limited";
            case REALISTIC -> "Realistic"; case UNRESTRICTED -> "Unrestricted"; };
    }
    private static String modeDescription(Mode mode) {
        return switch (mode) {
            case OFF -> "Supported attacks leave the environment unchanged. Existing damage and repair jobs are kept.";
            case VISUAL -> "Show impact effects while keeping blocks intact.";
            case LIMITED -> "Smaller breaches and reduced collateral damage.";
            case REALISTIC -> "Physical damage follows the attack, material strength and available structural support.";
            case UNRESTRICTED -> "Maximum configured destruction. Protected blocks and performance limits still apply.";
        };
    }
    private static String delayLabel(long ticks) {
        if (ticks == 0) return "No extra delay";
        if (ticks == 6000) return "¼ world day";
        if (ticks == 12000) return "½ world day";
        if (ticks % 24000 == 0) return ticks / 24000 + (ticks == 24000 ? " world day" : " world days");
        return String.format(java.util.Locale.ROOT, "%.2f world days", ticks / 24000.0);
    }
    private static long nextDelay(long current) {
        for (long delay : DELAYS) if (delay > current) return delay;
        return DELAYS[0];
    }
    private boolean editable() { return healthy && canEdit && !pending && draft != null; }
    private void change(UnaryOperator<DestructionPolicy> edit) {
        if (!editable()) return;
        draft = edit.apply(draft); message = "Unapplied changes. Use " + (isCreationDraft() ? "Use for this world" : "Apply changes") + " to save them.";
        rebuildKeepingScroll();
    }
    private void rebuildKeepingScroll() {
        double scroll = list == null ? 0 : list.getScrollAmount(); rebuildWidgets();
        if (list != null) list.setScrollAmount(scroll);
    }
    private void updateButtons() {
        if (apply != null) apply.active = editable() && !conflict && !draft.equals(baseline);
        if (reload != null) reload.active = !pending && (!isCreationDraft() || draft != null && !draft.equals(baseline));
        if (list != null) for (SettingRow row : list.children()) for (AbstractWidget widget : row.widgets) widget.active = editable();
    }
    private void applyDraft() {
        if (!editable() || conflict) return;
        if (isCreationDraft()) {
            creationCommit.accept(draft); baseline = draft; message = "These destruction settings will be used for this new world."; updateButtons();
        } else DestructionClient.apply(this, revision, draft);
    }
    void waiting(long request, String notice, boolean applying) {
        requestId = request; requestStarted = System.nanoTime(); pending = true; pendingApply = applying; message = notice; updateButtons();
    }
    void receive(DestructionNetwork.Reply reply) {
        if (isCreationDraft() || !pending || requestId != reply.requestId()) return;
        var state = reply.snapshot(); pending = false; canEdit = state.canEdit(); healthy = state.healthy();
        damaged = state.pending(); conflicts = state.conflicts(); message = state.notice();
        if (pendingApply && (!healthy || !canEdit || !state.policy().equals(draft))) {
            conflict = true;
            if (message.isBlank()) message = "Settings changed. Your draft is kept; reload current settings before applying.";
        } else {
            revision = state.revision(); baseline = draft = state.policy(); conflict = false;
            if (message.isBlank()) message = pendingApply ? "Destruction settings applied." : "Destruction settings loaded.";
        }
        pendingApply = false; rebuildKeepingScroll();
    }
    @Override public void tick() {
        super.tick();
        if (pending && System.nanoTime() - requestStarted > 15_000_000_000L) {
            pending = false; pendingApply = false; conflict = true;
            message = "No response yet. Reload current settings before retrying.";
        }
        updateButtons();
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        CivicTheme.background(g, width, height);
        String subtitle = isCreationDraft() ? "New world setup" : pending ? "Loading current world rules"
                : canEdit ? "World administration" : "View current world rules";
        if (draft != null && !draft.equals(baseline)) subtitle += "  ·  Unapplied changes";
        CivicTheme.header(g, font, left, 3, panelWidth, "DESTRUCTION & RECONSTRUCTION", subtitle);
        CivicTheme.line(g, font, isCreationDraft() ? "Choose the consequences of battles and dungeon breaks."
                        : "Damage awaiting repair: " + damaged + "  ·  Later changes kept: " + conflicts,
                left + 8, 44, panelWidth - 16, CivicTheme.MUTED);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CivicTheme.wrap(g, font, message == null ? "" : message, left + 8, height - 55, panelWidth - 16, 2,
                conflict || !healthy && !isCreationDraft() ? CivicTheme.GOLD : CivicTheme.MUTED);
    }
    private final class SettingsList extends ContainerObjectSelectionList<SettingRow> {
        SettingsList(int width, int height, int top) { super(Minecraft.getInstance(), width, height, top, 76); centerListVertically = false; }
        @Override protected void renderListBackground(GuiGraphics g) { g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), CivicStyle.BACKGROUND); }
        @Override protected void renderListSeparators(GuiGraphics g) {
            g.fill(getX(), getY(), getX() + getWidth(), getY() + 1, CivicStyle.EDGE);
            g.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), CivicStyle.EDGE);
        }
        @Override public int getRowWidth() { return getWidth() - 12; }
        @Override protected int getScrollbarPosition() { return getX() + getWidth() - 6; }
        void row(SettingRow row) { addEntry(row); }
    }
    private final class SettingRow extends ContainerObjectSelectionList.Entry<SettingRow> {
        private final String title, detail;
        private final List<AbstractWidget> widgets = new ArrayList<>();
        SettingRow(String title, String detail) { this.title = title; this.detail = detail; }
        SettingRow button(String label, Runnable action) {
            Button button = CivicTheme.button(Component.literal(label), ignored -> action.run()).bounds(0, 0, 100, 20).build();
            button.setTooltip(Tooltip.create(Component.literal(detail))); button.active = editable(); widgets.add(button); return this;
        }
        @Override public void render(GuiGraphics g, int index, int top, int left, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            CivicTheme.panel(g, left, top, rowWidth, rowHeight, false);
            CivicTheme.line(g, font, title, left + 7, top + 6, rowWidth - 14, CivicTheme.TEXT);
            int available = rowWidth - 14, count = widgets.size(), span = (available - (count - 1) * 4) / count;
            for (int i = 0; i < count; i++) {
                AbstractWidget widget = widgets.get(i); widget.setX(left + 7 + i * (span + 4)); widget.setY(top + 21); widget.setWidth(span);
                widget.render(g, mouseX, mouseY, partialTick);
            }
            CivicTheme.wrap(g, font, detail, left + 7, top + 46, rowWidth - 14, 2, CivicTheme.MUTED);
        }
        @Override public List<? extends GuiEventListener> children() { return widgets; }
        @Override public List<? extends NarratableEntry> narratables() { return widgets; }
    }
}
