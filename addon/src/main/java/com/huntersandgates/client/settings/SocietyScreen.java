package com.huntersandgates.client.settings;

import com.huntersandgates.society.network.SocietyNetwork;
import com.huntersandgates.society.network.SocietyView;
import com.huntersandgates.society.network.SocietyView.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** A public Hunter network. Every operation returns an authoritative fresh view. */
public final class SocietyScreen extends Screen {
    private static final int MIN_ROW_HEIGHT = 88;
    private static final int DESCRIPTION_TOP = 18;
    private static final int ACTION_HEIGHT = 18;
    private final Screen parent;
    private Page page = Page.OVERVIEW;
    private int offset;
    private long revision;
    private long requestId;
    private long requestedAt;
    private boolean pending;
    private boolean requested;
    private Snapshot snapshot;
    private String message = "Loading Hunter society...";
    private String value = "";
    private Rows rows;
    private EditBox input;
    private Component hoveredRowTitle;

    public SocietyScreen(Screen parent) { super(Component.literal("Hunter society")); this.parent = parent; }
    public Page page() { return page; }
    public int offset() { return offset; }
    public long revision() { return revision; }
    public boolean pending() { return pending; }
    public Snapshot snapshot() { return snapshot; }
    public int rowItemHeight() { return rows == null ? MIN_ROW_HEIGHT : rows.rowItemHeight(); }

    @Override protected void init() {
        int contentWidth = Math.min(720, width - 24), left = (width - contentWidth) / 2;
        int tabWidth = (contentWidth - 12) / 4;
        for (Page choice : Page.values()) {
            var button = addRenderableWidget(Button.builder(Component.literal(choice.label()), ignored -> {
                page = choice; offset = 0; snapshot = null; rebuildWidgets(); SocietyClient.request(this, "read", "", "");
            }).bounds(left + (choice.ordinal() % 4) * (tabWidth + 4), 32 + (choice.ordinal() / 4) * 23, tabWidth, 20).build());
            button.active = choice != page && !pending;
        }
        int textWidth = Math.max(1, contentWidth - 18 - 14);
        var entries = new ArrayList<SocietyEntry>();
        if (snapshot != null) for (Row row : snapshot.rows()) entries.add(new SocietyEntry(row, textWidth));
        int descriptionLines = entries.stream().mapToInt(entry -> entry.description.size()).max().orElse(0);
        int itemHeight = Math.max(MIN_ROW_HEIGHT,
                DESCRIPTION_TOP + Math.max(5, descriptionLines) * (font.lineHeight + 1) + 4 + ACTION_HEIGHT + 4);
        rows = addRenderableWidget(new Rows(contentWidth, Math.max(28, height - 164), 84, itemHeight));
        rows.setX(left);
        entries.forEach(rows::add);
        input = new EditBox(font, left, height - 72, Math.max(100, contentWidth - 194), 20, Component.literal("Amount or selection"));
        input.setMaxLength(128); input.setHint(Component.literal("Amount / choice for the selected action"));
        input.setValue(value); input.setResponder(text -> value = text); addRenderableWidget(input);
        if (page == Page.MARKET) {
            var auction = addRenderableWidget(Button.builder(Component.literal("Auction held item"), ignored -> SocietyClient.request(this, "auction_open", "", value))
                    .bounds(left + contentWidth - 188, height - 72, 126, 20).build());
            auction.setTooltip(Tooltip.create(Component.literal("Enter a starting price. The item in your main hand goes into escrow.")));
            auction.active = !pending && snapshot != null && snapshot.healthy();
        } else {
            var help = addRenderableWidget(Button.builder(Component.literal("Native Society Hub"), ignored -> {
                if (minecraft != null && minecraft.player != null && net.neoforged.fml.ModList.get().isLoaded("hunter_society")) {
                    com.nexshey.huntersociety.client.HunterSocietyClient.openHub();
                }
            }).bounds(left + contentWidth - 188, height - 72, 126, 20).build());
            help.setTooltip(Tooltip.create(Component.literal("Open the installed Hunter Society's guild, raid and native market controls.")));
        }
        var filter = addRenderableWidget(Button.builder(Component.literal("Filter"), ignored -> {
            offset = 0; SocietyClient.request(this, "filter", "", value);
        }).bounds(left + contentWidth - 58, height - 72, 58, 20).build());
        filter.setTooltip(Tooltip.create(Component.literal("Filter this page by the input text. Leave the input empty to show all records.")));
        filter.active = !pending && snapshot != null && snapshot.healthy();
        int w = (contentWidth - 12) / 4;
        var previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> changeOffset(-SocietyView.PAGE_SIZE))
                .bounds(left, height - 25, w, 20).build());
        previous.active = !pending && offset > 0;
        var next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> changeOffset(SocietyView.PAGE_SIZE))
                .bounds(left + w + 4, height - 25, w, 20).build());
        next.active = !pending && snapshot != null && offset + SocietyView.PAGE_SIZE < snapshot.total();
        var refresh = addRenderableWidget(Button.builder(Component.literal("Refresh"), ignored -> SocietyClient.request(this, "read", "", ""))
                .bounds(left + 2 * (w + 4), height - 25, w, 20).build());
        refresh.active = !pending;
        addRenderableWidget(Button.builder(Component.literal("Done"), ignored -> onClose()).bounds(left + 3 * (w + 4), height - 25, w, 20).build());
        if (!requested) { requested = true; SocietyClient.request(this, "read", "", ""); }
    }

    private void changeOffset(int delta) {
        offset = Math.max(0, offset + delta); SocietyClient.request(this, "read", "", "");
    }
    void waiting(long id) {
        requestId = id; requestedAt = System.nanoTime(); pending = true; message = "Waiting for society records...";
        if (minecraft != null) rebuildWidgets();
    }
    void receive(SocietyNetwork.Reply reply) {
        if (!pending || reply.requestId() != requestId) return;
        pending = false; snapshot = reply.snapshot(); page = snapshot.page(); offset = snapshot.offset();
        revision = snapshot.revision(); message = snapshot.message(); rebuildWidgets();
    }
    @Override public void tick() {
        super.tick();
        if (pending && System.nanoTime() - requestedAt > 10_000_000_000L) {
            pending = false; message = "No response yet. Refresh to reload the current records."; rebuildWidgets();
        }
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hoveredRowTitle = null;
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 12, 0xffe4efff);
        graphics.drawString(font, font.plainSubstrByWidth(message, width - 24), 12, height - 45,
                snapshot != null && !snapshot.healthy() ? 0xffff9999 : 0xffb7d1e8, false);
        if (snapshot != null) graphics.drawString(font, "Items " + (snapshot.total() == 0 ? 0 : offset + 1) + "–"
                + Math.min(snapshot.total(), offset + SocietyView.PAGE_SIZE) + " of " + snapshot.total()
                + " · society day " + snapshot.cycle(), 12, height - 35, 0xff849bb4, false);
        if (mouseY >= height - 46 && mouseY <= height - 35 && font.width(message) > width - 24)
            graphics.renderTooltip(font, font.split(Component.literal(message), Math.max(120, width - 40)), mouseX, mouseY);
        if (hoveredRowTitle != null)
            graphics.renderTooltip(font, font.split(hoveredRowTitle, Math.max(120, width - 40)), mouseX, mouseY);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { if (minecraft != null) minecraft.setScreen(parent); }

    private final class Rows extends ContainerObjectSelectionList<SocietyEntry> {
        private final int contentWidth;
        Rows(int contentWidth, int height, int top, int itemHeight) {
            super(SocietyScreen.this.minecraft, contentWidth, height, top, itemHeight);
            this.contentWidth = contentWidth;
        }
        void add(SocietyEntry entry) { addEntry(entry); }
        int rowItemHeight() { return itemHeight; }
        @Override public int getRowWidth() { return contentWidth - 18; }
        @Override protected int getScrollbarPosition() { return getX() + contentWidth - 6; }
    }
    private final class SocietyEntry extends ContainerObjectSelectionList.Entry<SocietyEntry> {
        private final Row row;
        private final List<FormattedCharSequence> description;
        private final List<Button> actions = new ArrayList<>();
        SocietyEntry(Row row, int textWidth) {
            this.row = row;
            var wrapped = new ArrayList<FormattedCharSequence>();
            for (String line : row.lines()) wrapped.addAll(font.split(Component.literal(line), textWidth));
            description = List.copyOf(wrapped);
            for (Action action : row.actions()) {
                Button button = Button.builder(Component.literal(action.label()), ignored -> SocietyClient.request(SocietyScreen.this, action.verb(), row.id(), value))
                        .bounds(0, 0, 104, ACTION_HEIGHT).build();
                if (!action.valueHint().isBlank()) button.setTooltip(Tooltip.create(Component.literal(action.valueHint())));
                button.active = !pending; actions.add(button);
            }
        }
        @Override public void render(GuiGraphics graphics, int index, int y, int x, int rowWidth, int rowHeight,
                                     int mouseX, int mouseY, boolean hovered, float partialTick) {
            graphics.fill(x, y, x + rowWidth, y + rowHeight, hovered ? 0xb5243549 : 0x9d132235);
            graphics.drawString(font, font.plainSubstrByWidth(row.title(), rowWidth - 14), x + 7, y + 5, 0xffe3efff, false);
            if (hovered && mouseY >= y + 5 && mouseY < y + 5 + font.lineHeight && font.width(row.title()) > rowWidth - 14)
                hoveredRowTitle = Component.literal(row.title());
            int lineY = y + DESCRIPTION_TOP;
            for (FormattedCharSequence line : description) {
                graphics.drawString(font, line, x + 7, lineY, 0xffa9c1da, false);
                lineY += font.lineHeight + 1;
            }
            int buttonWidth = Math.min(120, (rowWidth - 12 - 4 * Math.max(0, actions.size() - 1)) / Math.max(1, actions.size()));
            for (int i = 0; i < actions.size(); i++) {
                // AbstractSelectionList passes itemHeight - 4 as rowHeight; keep its
                // inter-row gap and anchor every action below the complete description.
                var action = actions.get(i); action.setX(x + 6 + i * (buttonWidth + 4));
                action.setY(y + rowHeight - ACTION_HEIGHT); action.setWidth(buttonWidth);
                action.render(graphics, mouseX, mouseY, partialTick);
            }
        }
        @Override public List<? extends GuiEventListener> children() { return actions; }
        @Override public List<? extends NarratableEntry> narratables() { return actions; }
    }
}
