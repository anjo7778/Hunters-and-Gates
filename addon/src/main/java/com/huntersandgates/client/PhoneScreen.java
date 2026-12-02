package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.PhoneBank;
import com.huntersandgates.phone.PhoneMarket;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Phone-specific navigation, including independently scrollable public and private record views. */
public final class PhoneScreen extends Screen {
    private enum Tab { NEWS, INBOX, CONTACTS, RANKINGS, ALERTS, BANK, MARKET, MAP }
    private record Line(FormattedCharSequence value, int color) {}
    private final PhoneNetwork.Open view;
    private PhoneBank.View bank;
    private PhoneMarket.View market;
    private boolean marketPending;
    private boolean collecting;
    private Tab tab = Tab.INBOX;
    private int page, scroll;
    private Button previous, next, up, down, collect, marketAction, mapOpen, historyOpen;
    private int left, top, frameWidth, frameHeight;
    private List<Line> lines = List.of();
    PhoneScreen(PhoneNetwork.Open view) { super(Component.literal("Smartphone")); this.view = view; this.bank = view.bank(); this.market = view.market(); }
    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(290, width - 12));
        frameHeight = Math.max(1, Math.min(260, height - 12));
        left = (width - frameWidth) / 2; top = (height - frameHeight) / 2;
        int columns = 4, tw = Math.max(1, (frameWidth - 16 - 4 * (columns - 1)) / columns);
        for (var value : Tab.values()) {
            addRenderableWidget(Button.builder(Component.literal(switch (value) {
                case NEWS -> "News"; case INBOX -> "Inbox"; case CONTACTS -> "People";
                case RANKINGS -> "Ranks"; case ALERTS -> "Alerts"; case BANK -> "Bank"; case MARKET -> "Market"; case MAP -> "Map";
            }), ignored -> { tab = value; page = 0; scroll = 0; update(); })
                    .bounds(left + 8 + (value.ordinal() % columns) * (tw + 4), top + 26 + (value.ordinal() / columns) * 22, tw, 20).build());
        }
        int w = Math.max(1, (frameWidth - 24) / 3), y = top + frameHeight - 27;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> { page--; scroll=0; update(); })
                .bounds(left + 8, y, w, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> { page++; scroll=0; update(); })
                .bounds(left + 12 + w, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), ignored -> onClose())
                .bounds(left + 16 + 2 * w, y, w, 20).build());
        up = addRenderableWidget(Button.builder(Component.literal("^"), ignored -> move(-1))
                .bounds(left + frameWidth - 23, top + 75, 16, 16).build());
        down = addRenderableWidget(Button.builder(Component.literal("v"), ignored -> move(1))
                .bounds(left + frameWidth - 23, top + 93, 16, 16).build());
        collect = addRenderableWidget(Button.builder(Component.literal("Collect proceeds"), ignored -> collect())
                .bounds(left + frameWidth - 107, top + frameHeight - 51, 99, 20).build());
        marketAction = addRenderableWidget(Button.builder(Component.literal("Auction action"), ignored -> actMarket())
                .bounds(left + frameWidth - 128, top + frameHeight - 51, 120, 20).build());
        mapOpen = addRenderableWidget(Button.builder(Component.literal("Open map"), ignored -> {
            if (!marketPending && !collecting && !view.map().sites().isEmpty())
                minecraft.setScreen(new PhoneMapScreen(this, view.map(), page));
        }).bounds(left + frameWidth - 107, top + frameHeight - 51, 99, 20).build());
        historyOpen = addRenderableWidget(Button.builder(Component.literal("World History"), ignored -> {
            if (tab == Tab.NEWS && !marketPending && !collecting)
                HistoryArchiveClient.openFrom(this);
        }).bounds(left + frameWidth - 107, top + frameHeight - 51, 99, 20).build());
        update();
    }
    private void actMarket() {
        if (marketPending || collecting || market.token() == null || tab != Tab.MARKET || count() == 0) return;
        var action = market.rows().get(page).action();
        if (action == PhoneMarket.Action.NONE) return;
        marketPending = true; update();
        PacketDistributor.sendToServer(new PhoneNetwork.MarketRequest(market.token(), page, action));
    }
    void receiveMarket(PhoneNetwork.MarketReply reply) {
        if (!marketPending || market.token() == null || !market.token().equals(reply.token())) return;
        marketPending = false; market = reply.market(); bank = reply.bank(); scroll = 0; update();
    }
    private void collect() {
        if (collecting || marketPending || bank.token() == null || tab != Tab.BANK) return;
        collecting = true;
        update();
        PacketDistributor.sendToServer(new PhoneNetwork.Collect(bank.token()));
    }
    void receiveBank(PhoneNetwork.BankReply reply) {
        if (!collecting || bank.token() == null || !bank.token().equals(reply.token())) return;
        collecting = false; bank = reply.bank(); scroll = 0; update();
    }
    private int count() {
        return switch (tab) {
            case NEWS -> view.feed().reports().size();
            case INBOX -> view.inbox().messages().size();
            case CONTACTS -> view.inbox().contacts().size();
            case RANKINGS -> view.publicView().ranks().size();
            case ALERTS -> view.publicView().crises().size();
            case BANK -> bank.available() ? 1 : 0;
            case MARKET -> market.rows().size();
            case MAP -> view.map().sites().size();
        };
    }
    private int capacity() { return Math.max(1, (frameHeight - 137) / 10); }
    private void move(int amount) {
        scroll = Math.max(0, Math.min(scroll + amount, Math.max(0, lines.size() - capacity())));
        up.active = scroll > 0; down.active = scroll + capacity() < lines.size();
    }
    private void update() {
        page = Math.max(0, Math.min(page, count() - 1));
        previous.active = page > 0; next.active = page + 1 < count();
        collect.visible = tab == Tab.BANK; collect.active = collect.visible && !collecting && !marketPending && bank.token() != null;
        historyOpen.visible = tab == Tab.NEWS;
        historyOpen.active = historyOpen.visible && !collecting && !marketPending;
        mapOpen.visible = tab == Tab.MAP;
        mapOpen.active = mapOpen.visible && count() > 0 && !collecting && !marketPending;
        marketAction.visible = tab == Tab.MARKET;
        var offered = marketAction.visible && count() > 0 ? market.rows().get(page).action() : PhoneMarket.Action.NONE;
        marketAction.setMessage(Component.literal(switch (offered) {
            case BID_MINIMUM -> "Bid minimum"; case CANCEL -> "Cancel auction"; case CLAIM -> "Claim item"; case NONE -> "No action";
        }));
        marketAction.active = marketAction.visible && !marketPending && !collecting && market.token() != null && offered != PhoneMarket.Action.NONE;
        var content = new ArrayList<Line>();
        add(content, switch (tab) {
            case NEWS -> "PUBLIC NEWS"; case INBOX -> "MESSAGE INBOX"; case CONTACTS -> "KNOWN CONTACTS";
            case RANKINGS -> "PUBLIC ACHIEVEMENTS"; case ALERTS -> "REPORTED GATE CRISES"; case BANK -> "NATIVE WALLET"; case MARKET -> "HUNTER AUCTIONS"; case MAP -> "REGIONAL DIRECTORY";
        }, 0xff77d9e9);
        boolean available = switch (tab) {
            case NEWS -> view.feed().available();
            case INBOX, CONTACTS -> view.inbox().available();
            case RANKINGS -> view.publicView().ranksAvailable();
            case ALERTS -> view.publicView().crisesAvailable();
            case BANK -> bank.available();
            case MARKET -> market.available();
            case MAP -> view.map().available();
        };
        if (!available) add(content, tab == Tab.BANK ? bank.message() : tab == Tab.MARKET ? market.message() : "Records unavailable. No hidden world information is inferred.", 0xffafbed0);
        else if (count() == 0) add(content, switch (tab) {
            case NEWS -> "No public reports recorded yet.";
            case INBOX -> "Recorded services, Association notices and guild updates will appear here.";
            case CONTACTS -> "Meet a registered Hunter or use their services to establish a contact.";
            case RANKINGS -> "No recorded public achievements yet.";
            case ALERTS -> "No known crisis reports. This does not mean the world is safe.";
            case BANK -> "No available wallet records.";
            case MARKET -> market.message() + " No displayable listings.";
            case MAP -> "No saved regional sites.";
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
            case BANK -> {
                add(content, "Available: " + bank.wallet() + " gold", 0xff91dbb8);
                add(content, "Pending proceeds: " + bank.pending() + " gold (" + bank.count() + ")", 0xffffca85);
                add(content, collecting ? "Collecting through native economy..." : bank.message(), 0xffafbed0);
                for (var payment : bank.payments()) add(content, payment.amount() + " gold · " + payment.reason(), 0xffd2deed);
                if (bank.count() > bank.payments().size())
                    add(content, "Showing " + bank.payments().size() + " of " + bank.count() + " payable records.", 0xffafbed0);
            }
            case MARKET -> {
                var r = market.rows().get(page);
                add(content, r.title() + " ×" + r.quantity(), 0xffe5f1ff);
                add(content, r.item(), 0xffa8bdd5);
                add(content, r.status() + (r.owned() ? " · Your item" : r.leading() ? " · Leading bidder" : ""), 0xff77d9e9);
                if (r.maxDamage() > 0) add(content, "Durability " + (r.maxDamage() - r.damage()) + "/" + r.maxDamage(), 0xffa8bdd5);
                add(content, "Reserve " + r.reserve() + " · funded bid " + r.bid() + " gold", 0xffd2deed);
                if (r.nextBid() > 0) add(content, "Next bid " + r.nextBid() + " · debit " + r.debit() + " gold", 0xffffca85);
                add(content, "Ends society day " + r.endsCycle(), 0xffa8bdd5);
                add(content, marketPending ? "Requesting native settlement..." : market.message(), 0xffafbed0);
                if (market.total() > market.rows().size())
                    add(content, "Showing " + market.rows().size() + " of " + market.total() + " records.", 0xffafbed0);
            }
            case MAP -> {
                var site = view.map().sites().get(page);
                add(content, site.name() + (site.capital() ? " · Capital" : ""), 0xffe5f1ff);
                add(content, site.countryName(), 0xff77d9e9);
                add(content, "Overworld X " + site.x() + " · Z " + site.z(), 0xffa8bdd5);
                add(content, "Saved city site; physical development is not confirmed.", 0xffd2deed);
                add(content, "Open map for live straight-line direction. Roads and tickets require modern transport integration.", 0xffafbed0);
            }
        }
        lines = List.copyOf(content); move(0);
    }
    private void add(List<Line> out, String text, int color) {
        for (var line : font.split(Component.literal(text), Math.max(1, frameWidth - 40))) out.add(new Line(line, color));
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= left && mouseX < left + frameWidth && mouseY >= top + 68 && mouseY < top + frameHeight - 52 && scrollY != 0) {
            move(scrollY > 0 ? -1 : 1); return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x88050910);
        g.fill(left, top, left + frameWidth, top + frameHeight, 0xff0b1524);
        g.fill(left + 2, top + 2, left + frameWidth - 2, top + 23, 0xff18364d);
        g.drawString(font, "H&G  /  SMARTPHONE", left + 8, top + 8, 0xffdceeff, false);
        int y = top + 76;
        for (int i = scroll; i < Math.min(lines.size(), scroll + capacity()); i++) {
            var line = lines.get(i);
            g.drawString(font, line.value(), left + 8, y, line.color(), false); y += 10;
        }
        int bottom = top + frameHeight - 54;
        if (tab == Tab.BANK) {
            g.drawString(font, "Native gold", left + 8, bottom + 6, 0xffa8bdd5, false);
        } else if (tab == Tab.MARKET || tab == Tab.MAP || tab == Tab.NEWS) {
            if (count() > 0) g.drawString(font, (page + 1) + " / " + count(), left + 8, bottom + 6, 0xffa8bdd5, false);
        } else {
            if (count() > 0) g.drawString(font, (page + 1) + " / " + count(), left + 8, bottom, 0xffa8bdd5, false);
            g.drawString(font, font.plainSubstrByWidth("Service alerts " + (view.inbox().alerts() ? "ON" : "OFF") + " · Sneak + use",
                    Math.max(1, frameWidth - 16)), left + 8, bottom + 12, 0xffa8bdd5, false);
        }
    }
    /** Read-only view of the server-supplied records, also used by the client acceptance harness. */
    public PhoneNetwork.Open initialSnapshot() { return view; }
    public String activeTab() { return tab.name(); }
    @Override public boolean isPauseScreen() { return false; }
}
