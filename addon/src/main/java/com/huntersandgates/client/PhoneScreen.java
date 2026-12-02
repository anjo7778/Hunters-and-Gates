package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Phone-specific navigation. Public news and owner-only service communications stay separate. */
final class PhoneScreen extends Screen {
    private enum Tab { NEWS, INBOX, CONTACTS }
    private final PhoneNetwork.Open view;
    private Tab tab = Tab.INBOX;
    private int page;
    private Button previous, next;
    private int left, top, frameWidth, frameHeight;
    PhoneScreen(PhoneNetwork.Open view) { super(Component.literal("Smartphone")); this.view = view; }
    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(250, width - 12));
        frameHeight = Math.max(1, Math.min(260, height - 12));
        left = (width - frameWidth) / 2; top = (height - frameHeight) / 2;
        int w = Math.max(1, (frameWidth - 24) / 3);
        for (var value : Tab.values()) {
            addRenderableWidget(Button.builder(Component.literal(switch (value) {
                case NEWS -> "News"; case INBOX -> "Inbox"; case CONTACTS -> "Contacts";
            }), ignored -> { tab = value; page = 0; update(); })
                    .bounds(left + 8 + value.ordinal() * (w + 4), top + 26, w, 20).build());
        }
        int y = top + frameHeight - 27;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> { page--; update(); })
                .bounds(left + 8, y, w, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> { page++; update(); })
                .bounds(left + 12 + w, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), ignored -> onClose())
                .bounds(left + 16 + 2 * w, y, w, 20).build());
        update();
    }
    private int count() {
        return switch (tab) {
            case NEWS -> view.feed().reports().size();
            case INBOX -> view.inbox().messages().size();
            case CONTACTS -> view.inbox().contacts().size();
        };
    }
    private void update() {
        page = Math.max(0, Math.min(page, count() - 1));
        previous.active = page > 0; next.active = page + 1 < count();
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x88050910);
        g.fill(left, top, left + frameWidth, top + frameHeight, 0xff0b1524);
        g.fill(left + 2, top + 2, left + frameWidth - 2, top + 23, 0xff18364d);
        g.drawString(font, "H&G  /  SMARTPHONE", left + 8, top + 8, 0xffdceeff, false);
        int y = top + 54, bottom = top + frameHeight - 56, max = Math.max(1, frameWidth - 16);
        y = wrap(g, switch (tab) {
            case NEWS -> "PUBLIC NEWS"; case INBOX -> "MESSAGE INBOX"; case CONTACTS -> "KNOWN CONTACTS";
        }, y, bottom, max, 0xff77d9e9) + 5;
        boolean available = tab == Tab.NEWS ? view.feed().available() : view.inbox().available();
        if (!available) wrap(g, "Records unavailable. Saved history is retained.", y, bottom, max, 0xffafbed0);
        else if (count() == 0) wrap(g, switch (tab) {
            case NEWS -> "No public reports recorded yet.";
            case INBOX -> "Your recorded services, Association notices and guild updates will appear here.";
            case CONTACTS -> "Meet a registered Hunter or use their services to establish a contact.";
        }, y, bottom, max, 0xffafbed0);
        else switch (tab) {
            case NEWS -> {
                var r = view.feed().reports().get(page);
                y = wrap(g, r.title(), y, bottom, max, 0xffe5f1ff) + 4;
                y = wrap(g, "Country #" + r.country() + " · day " + r.cycle(), y, bottom, max, 0xffa8bdd5);
                y = wrap(g, r.verified() ? "VERIFIED REPORT" : "UNVERIFIED REPORT", y, bottom, max,
                        r.verified() ? 0xff91dbb8 : 0xffffca85) + 5;
                wrap(g, r.detail(), y, bottom, max, 0xffd2deed);
            }
            case INBOX -> {
                var m = view.inbox().messages().get(page);
                y = wrap(g, m.sender(), y, bottom, max, 0xffe5f1ff) + 4;
                y = wrap(g, m.status() + " · day " + m.cycle(), y, bottom, max, 0xff91dbb8) + 5;
                wrap(g, m.title(), y, bottom, max, 0xffd2deed);
            }
            case CONTACTS -> {
                var c = view.inbox().contacts().get(page);
                y = wrap(g, c.name(), y, bottom, max, 0xffe5f1ff) + 4;
                wrap(g, "Known from: " + c.service(), y, bottom, max, 0xffa8bdd5);
            }
        }
        if (count() > 0) g.drawString(font, (page + 1) + " / " + count(), left + 8, bottom + 1, 0xffa8bdd5, false);
        wrap(g, "Alerts " + (view.inbox().alerts() ? "ON" : "OFF") + " · Sneak + use to toggle",
                bottom + 13, top + frameHeight - 28, max, 0xffa8bdd5);
    }
    private int wrap(GuiGraphics g, String text, int y, int bottom, int max, int color) {
        for (var line : font.split(Component.literal(text), max)) {
            if (y + 9 > bottom) break;
            g.drawString(font, line, left + 8, y, color, false); y += 10;
        }
        return y;
    }
    @Override public boolean isPauseScreen() { return false; }
}
