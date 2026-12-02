package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneFeed;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Public report reader. No private System page, fabricated apps, or client-side service transactions. */
final class PhoneScreen extends Screen {
    private final PhoneFeed.Snapshot feed;
    private int page;
    private Button previous, next;
    private int left, top, frameWidth, frameHeight;
    PhoneScreen(PhoneFeed.Snapshot feed) {
        super(Component.literal("Smartphone")); this.feed = feed;
    }
    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(250, width - 12));
        frameHeight = Math.max(1, Math.min(242, height - 12));
        left = (width - frameWidth) / 2; top = (height - frameHeight) / 2;
        int w = Math.max(1, (frameWidth - 24) / 3);
        int y = top + frameHeight - 27;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> { page--; update(); })
                .bounds(left + 8, y, w, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> { page++; update(); })
                .bounds(left + 12 + w, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), ignored -> onClose())
                .bounds(left + 16 + 2 * w, y, w, 20).build());
        update();
    }
    private void update() {
        page = Math.max(0, Math.min(page, feed.reports().size() - 1));
        previous.active = page > 0;
        next.active = page + 1 < feed.reports().size();
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x88050910);
        g.fill(left, top, left + frameWidth, top + frameHeight, 0xff0b1524);
        g.fill(left + 2, top + 2, left + frameWidth - 2, top + 23, 0xff18364d);
        g.drawString(font, "H&G  /  SMARTPHONE", left + 8, top + 8, 0xffdceeff, false);
        g.drawString(font, "PUBLIC NEWS", left + 8, top + 30, 0xff77d9e9, false);
        int y = top + 44;
        int bottom = top + frameHeight - 44;
        int max = Math.max(1, frameWidth - 16);
        if (!feed.available()) {
            wrap(g, "Public records unavailable. Close and reopen the phone to retry.", y, bottom, max, 0xffafbed0);
        } else if (feed.reports().isEmpty()) {
            wrap(g, "No public reports have been recorded yet.", y, bottom, max, 0xffafbed0);
        } else {
            var r = feed.reports().get(page);
            y = wrap(g, r.title(), y, bottom, max, 0xffe5f1ff) + 4;
            y = wrap(g, "Country #" + r.country() + " · society day " + r.cycle(), y, bottom, max, 0xffa8bdd5);
            y = wrap(g, r.verified() ? "VERIFIED REPORT" : "UNVERIFIED REPORT", y, bottom, max,
                    r.verified() ? 0xff91dbb8 : 0xffffca85) + 5;
            wrap(g, r.detail(), y, bottom, max, 0xffd2deed);
            g.drawString(font, (page + 1) + " / " + feed.reports().size() + " reports", left + 8, bottom + 3, 0xffa8bdd5, false);
        }
    }
    private int wrap(GuiGraphics g, String text, int y, int bottom, int max, int color) {
        for (var line : font.split(Component.literal(text), max)) {
            if (y + 9 > bottom) break;
            g.drawString(font, line, left + 8, y, color, false);
            y += 10;
        }
        return y;
    }
    @Override public boolean isPauseScreen() { return false; }
}
