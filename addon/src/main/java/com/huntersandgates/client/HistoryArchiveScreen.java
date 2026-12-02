package com.huntersandgates.client;

import com.huntersandgates.history.HistoryArchiveNetwork;
import com.huntersandgates.history.HistoryArchiveView;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.huntersandgates.history.HistoryArchiveView.*;

/** Responsive anonymous, read-only timeline; the server owns every page and its public projection. */
public final class HistoryArchiveScreen extends Screen {
    private static final int ROW_HEIGHT = 29;
    private static final int INK = 0xffe7f1ff, MUTED = 0xffa4b7cc, CYAN = 0xff79d6e8;
    private View view;
    private final Screen parent;
    private UUID pending;
    private int waitingTicks, scroll;
    private String notice = "";
    private int left, top, frameWidth, frameHeight;
    private Button filter, refresh, previous, next, up, down;

    HistoryArchiveScreen(View view) {
        this(view, null);
    }

    HistoryArchiveScreen(View view, Screen parent) {
        super(Component.literal("World History"));
        this.view = view;
        this.parent = parent;
    }

    public View snapshot() { return view; }
    public boolean pending() { return pending != null; }
    public Screen parentScreen() { return parent; }

    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(426, width - 12));
        frameHeight = Math.max(1, Math.min(300, height - 12));
        left = (width - frameWidth) / 2;
        top = (height - frameHeight) / 2;
        int half = Math.max(1, (frameWidth - 20) / 2);
        filter = addRenderableWidget(Button.builder(Component.literal(view.filter().label()), ignored -> {
            var options = Filter.values();
            request(new Query(options[(view.filter().ordinal() + 1) % options.length], 0, view.ceiling()));
        }).bounds(left + 8, top + 34, half, 20).build());
        refresh = addRenderableWidget(Button.builder(Component.literal("Refresh"), ignored ->
                request(new Query(view.filter(), 0, -1)))
                .bounds(left + 12 + half, top + 34, half, 20).build());

        int buttonWidth = Math.max(1, (frameWidth - 24) / 3);
        int bottom = top + frameHeight - 26;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored ->
                request(new Query(view.filter(), view.page() - 1, view.ceiling())))
                .bounds(left + 8, bottom, buttonWidth, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored ->
                request(new Query(view.filter(), view.page() + 1, view.ceiling())))
                .bounds(left + 12 + buttonWidth, bottom, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), ignored -> onClose())
                .bounds(left + 16 + buttonWidth * 2, bottom, buttonWidth, 20).build());

        up = addRenderableWidget(Button.builder(Component.literal("^"), ignored -> move(-1))
                .bounds(left + frameWidth - 24, top + 62, 16, 18).build());
        down = addRenderableWidget(Button.builder(Component.literal("v"), ignored -> move(1))
                .bounds(left + frameWidth - 24, top + 84, 16, 18).build());
        update();
    }

    private int capacity() {
        return Math.max(1, (frameHeight - 108) / ROW_HEIGHT);
    }

    private void move(int by) {
        scroll = Math.clamp(scroll + by, 0, Math.max(0, view.rows().size() - capacity()));
        up.active = scroll > 0;
        down.active = scroll + capacity() < view.rows().size();
    }

    private void update() {
        if (filter == null) return;
        boolean idle = pending == null;
        boolean ready = view.status() == Status.READY;
        filter.active = idle && ready;
        filter.setMessage(Component.literal(view.filter().label() + " >"));
        refresh.active = idle;
        previous.active = idle && ready && view.page() > 0;
        next.active = idle && ready && view.page() + 1 < view.pages();
        move(0);
    }

    private void request(Query query) {
        if (pending != null || minecraft == null || minecraft.getConnection() == null) return;
        pending = UUID.randomUUID();
        waitingTicks = 0;
        notice = "Loading public records...";
        update();
        PacketDistributor.sendToServer(new HistoryArchiveNetwork.Request(pending, query));
    }

    void replace(View replacement) {
        view = replacement;
        pending = null;
        scroll = 0;
        notice = "";
        update();
    }

    void receive(HistoryArchiveNetwork.Reply reply) {
        if (reply.open() || pending == null || !pending.equals(reply.requestId())) return;
        pending = null;
        view = reply.view();
        scroll = 0;
        notice = "";
        update();
    }

    @Override public void tick() {
        super.tick();
        if (pending != null && ++waitingTicks >= 100) {
            pending = null;
            notice = "Request not answered. Refresh to retry.";
            update();
        }
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= left && mouseX < left + frameWidth && mouseY >= top + 58 &&
                mouseY < top + frameHeight - 46 && scrollY != 0) {
            move(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void text(GuiGraphics g, String value, int x, int y, int maxWidth, int color) {
        g.drawString(font, font.plainSubstrByWidth(value, Math.max(1, maxWidth)), x, y, color, false);
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x99050910);
        g.fill(left, top, left + frameWidth, top + frameHeight, 0xff0b1524);
        g.fill(left + 2, top + 2, left + frameWidth - 2, top + 29, 0xff18364d);
        g.fill(left + 2, top + 2, left + 4, top + 29, CYAN);
        text(g, "HUNTER ASSOCIATION  /  WORLD HISTORY", left + 8, top + 7, frameWidth - 16, INK);
        text(g, "Public chronology - anonymous archive", left + 8, top + 18, frameWidth - 16, MUTED);

        int contentLeft = left + 8, contentRight = left + frameWidth - 30;
        int contentTop = top + 60, contentBottom = top + frameHeight - 44;
        if (contentBottom > contentTop && contentRight > contentLeft) {
            g.enableScissor(contentLeft, contentTop, contentRight, contentBottom);
            if (view.status() != Status.READY || view.rows().isEmpty()) {
                String message = switch (view.status()) {
                    case NOT_CONFIGURED -> "World history has not been enabled.";
                    case UNAVAILABLE -> "Public history is unavailable.";
                    case BUSY -> "Archive is busy. Refresh to retry.";
                    case READY -> "No public records in this category.";
                };
                text(g, message, contentLeft + 4, contentTop + 6, contentRight - contentLeft - 8, MUTED);
            }
            for (int i = scroll; i < Math.min(view.rows().size(), scroll + capacity()); i++) {
                Row row = view.rows().get(i);
                int y = contentTop + (i - scroll) * ROW_HEIGHT;
                g.fill(contentLeft, y, contentRight, y + ROW_HEIGHT - 2, 0xff122238);
                int color = switch (row.provenance()) {
                    case RECORDED -> CYAN;
                    case OBSERVED -> 0xff91dbb8;
                    case BACKSTORY -> 0xffa8b5dc;
                    case UNVERIFIED -> 0xffffc77a;
                };
                g.fill(contentLeft, y, contentLeft + 2, y + ROW_HEIGHT - 2, color);
                text(g, row.title(), contentLeft + 6, y + 4, contentRight - contentLeft - 12, INK);
                String provenance = row.provenance().name().toLowerCase(Locale.ROOT);
                text(g, "Cycle " + row.cycle() + " / " + row.country() + " / " + provenance,
                        contentLeft + 6, y + 15, contentRight - contentLeft - 12, color);
            }
            g.disableScissor();
        }
        String summary = view.status() == Status.READY ? "Page " + (view.page() + 1) + " / " + view.pages() +
                "   |   " + view.total() + " public records" : "Public archive";
        text(g, summary, left + 8, top + frameHeight - 43, frameWidth - 16, MUTED);
        String footer = !notice.isEmpty() ? notice : view.incomplete() ? "Warning: retained history may be incomplete." :
                "Observed dates record disclosure, not exact event time.";
        text(g, footer, left + 8, top + frameHeight - 34, frameWidth - 16, view.incomplete() ? 0xffffc77a : MUTED);
    }

    @Override public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }
}
