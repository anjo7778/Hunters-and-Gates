package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Phone-specific navigation, including independently scrollable public and private record views. */
final class PhoneScreen extends Screen {
    private enum Tab { NEWS, INBOX, CONTACTS, RANKINGS, ALERTS }
    private record Line(FormattedCharSequence value, int color) {}
    private final PhoneNetwork.Open view;
    private Tab tab = Tab.INBOX;
    private int page, scroll;
    private Button previous, next, up, down;
    private int left, top, frameWidth, frameHeight;
    private List<Line> lines = List.of();
    PhoneScreen(PhoneNetwork.Open view) { super(Component.literal("Smartphone")); this.view = view; }
    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(290, width - 12));
        frameHeight = Math.max(1, Math.min(260, height - 12));
        left = (width - frameWidth) / 2; top = (height - frameHeight) / 2;
        int tabs = Tab.values().length, tw = Math.max(1, (frameWidth - 16 - 4 * (tabs - 1)) / tabs);
        for (var value : Tab.values()) {
            addRenderableWidget(Button.builder(Component.literal(switch (value) {
                case NEWS -> "News"; case INBOX -> "Inbox"; case CONTACTS -> "People";
                case RANKINGS -> "Ranks"; case ALERTS -> "Alerts";
            }), ignored -> { tab = value; page = 0; scroll = 0; update(); })
                    .bounds(left + 8 + value.ordinal() * (tw + 4), top + 26, tw, 20).build());
        }
        int w = Math.max(1, (frameWidth - 24) / 3), y = top + frameHeight - 27;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> { page--; scroll=0; update(); })
                .bounds(left + 8, y, w, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> { page++; scroll=0; update(); })
                .bounds(left + 12 + w, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), ignored -> onClose())
                .bounds(left + 16 + 2 * w, y, w, 20).build());
        up = addRenderableWidget(Button.builder(Component.literal("^"), ignored -> move(-1))
                .bounds(left + frameWidth - 23, top + 53, 16, 16).build());
        down = addRenderableWidget(Button.builder(Component.literal("v"), ignored -> move(1))
                .bounds(left + frameWidth - 23, top + 71, 16, 16).build());
        update();
    }
    private int count() {
        return switch (tab) {
            case NEWS -> view.feed().reports().size();
            case INBOX -> view.inbox().messages().size();
            case CONTACTS -> view.inbox().contacts().size();
            case RANKINGS -> view.publicView().ranks().size();
            case ALERTS -> view.publicView().crises().size();
        };
    }
    private int capacity() { return Math.max(1, (frameHeight - 115) / 10); }
    private void move(int amount) {
        scroll = Math.max(0, Math.min(scroll + amount, Math.max(0, lines.size() - capacity())));
        up.active = scroll > 0; down.active = scroll + capacity() < lines.size();
    }
    private void update() {
        page = Math.max(0, Math.min(page, count() - 1));
        previous.active = page > 0; next.active = page + 1 < count();
        var content = new ArrayList<Line>();
        add(content, switch (tab) {
            case NEWS -> "PUBLIC NEWS"; case INBOX -> "MESSAGE INBOX"; case CONTACTS -> "KNOWN CONTACTS";
            case RANKINGS -> "PUBLIC ACHIEVEMENTS"; case ALERTS -> "REPORTED GATE CRISES";
        }, 0xff77d9e9);
        boolean available = switch (tab) {
            case NEWS -> view.feed().available();
            case INBOX, CONTACTS -> view.inbox().available();
            case RANKINGS -> view.publicView().ranksAvailable();
            case ALERTS -> view.publicView().crisesAvailable();
        };
        if (!available) add(content, "Records unavailable. No hidden world information is inferred.", 0xffafbed0);
        else if (count() == 0) add(content, switch (tab) {
            case NEWS -> "No public reports recorded yet.";
            case INBOX -> "Recorded services, Association notices and guild updates will appear here.";
            case CONTACTS -> "Meet a registered Hunter or use their services to establish a contact.";
            case RANKINGS -> "No recorded public achievements yet.";
            case ALERTS -> "No known crisis reports. This does not mean the world is safe.";
        }, 0xffafbed0);
        else switch (tab) {
            case NEWS -> {
                var r = view.feed().reports().get(page);
                add(content, r.title(), 0xffe5f1ff);
                add(content, "Country #" + r.country() + " · society day " + r.cycle(), 0xffa8bdd5);
                add(content, r.verified() ? "VERIFIED REPORT" : "UNVERIFIED REPORT", r.verified() ? 0xff91dbb8 : 0xffffca85);
                add(content, r.detail(), 0xffd2deed);
            }
            case INBOX -> {
                var m = view.inbox().messages().get(page);
                add(content, m.sender(), 0xffe5f1ff);
                add(content, m.status() + " · society day " + m.cycle(), 0xff91dbb8);
                add(content, m.title(), 0xffd2deed);
            }
            case CONTACTS -> {
                var c = view.inbox().contacts().get(page);
                add(content, c.name(), 0xffe5f1ff);
                add(content, "Known from: " + c.service(), 0xffa8bdd5);
            }
            case RANKINGS -> {
                var r = view.publicView().ranks().get(page);
                add(content, r.scope() + " · " + r.category(), 0xffa8bdd5);
                add(content, "#" + r.place() + "  " + r.name(), 0xffe5f1ff);
                add(content, "Recorded score: " + r.score() + " · " + r.title(), 0xff91dbb8);
                add(content, r.evidence(), 0xffd2deed);
            }
            case ALERTS -> {
                var c = view.publicView().crises().get(page);
                add(content, c.name(), 0xffe5f1ff);
                add(content, c.phase() + " · " + c.region(), 0xffffca85);
                add(content, "World day " + c.day() + " · known report", 0xffa8bdd5);
                add(content, c.advisory(), 0xffd2deed);
            }
        }
        lines = List.copyOf(content); move(0);
    }
    private void add(List<Line> out, String text, int color) {
        for (var line : font.split(Component.literal(text), Math.max(1, frameWidth - 40))) out.add(new Line(line, color));
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= left && mouseX < left + frameWidth && mouseY >= top + 46 && mouseY < top + frameHeight - 52 && scrollY != 0) {
            move(scrollY > 0 ? -1 : 1); return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x88050910);
        g.fill(left, top, left + frameWidth, top + frameHeight, 0xff0b1524);
        g.fill(left + 2, top + 2, left + frameWidth - 2, top + 23, 0xff18364d);
        g.drawString(font, "H&G  /  SMARTPHONE", left + 8, top + 8, 0xffdceeff, false);
        int y = top + 54;
        for (int i = scroll; i < Math.min(lines.size(), scroll + capacity()); i++) {
            var line = lines.get(i);
            g.drawString(font, line.value(), left + 8, y, line.color(), false); y += 10;
        }
        int bottom = top + frameHeight - 54;
        if (count() > 0) g.drawString(font, (page + 1) + " / " + count(), left + 8, bottom, 0xffa8bdd5, false);
        g.drawString(font, font.plainSubstrByWidth("Service alerts " + (view.inbox().alerts() ? "ON" : "OFF") + " · Sneak + use",
                Math.max(1, frameWidth - 16)), left + 8, bottom + 12, 0xffa8bdd5, false);
    }
    @Override public boolean isPauseScreen() { return false; }
}
