package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.ClientReceiptClock;
import com.huntersandgates.navigation.GateNavigation;
import com.huntersandgates.navigation.GateNavigationNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Short-lived presentation of the player's server-owned Gate registration. */
@EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT)
public final class GateNavigationClient {
    private static final int MAX_RECEIPT_AGE = 80;
    private static final ClientReceiptClock CLOCK = new ClientReceiptClock();
    private static ClientLevel level;
    private static ClientPacketListener connection;
    private static ClientReceiptClock.Receipt received;
    private static GateNavigation.View view = GateNavigation.View.empty(true);
    private static String viewerDimension = "";
    private static long revision;

    private GateNavigationClient() {}

    @EventBusSubscriber(modid = HuntersGates.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}
        @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> GateNavigationNetwork.setClientReceiver(GateNavigationClient::receive));
        }
    }

    private static void reset() {
        CLOCK.reset();
        received = null;
        view = GateNavigation.View.empty(true);
        viewerDimension = "";
    }

    private static void synchronizeWorld() {
        var mc = Minecraft.getInstance();
        if (level != mc.level || connection != mc.getConnection()) {
            level = mc.level;
            connection = mc.getConnection();
            reset();
        }
    }

    private static void receive(GateNavigationNetwork.Update update) {
        synchronizeWorld();
        var mc = Minecraft.getInstance();
        if (level == null || connection == null || mc.player == null
                || !level.dimension().location().toString().equals(update.viewerDimension())) return;
        view = update.view();
        viewerDimension = update.viewerDimension();
        received = CLOCK.received();
        revision = revision == Long.MAX_VALUE ? 1 : revision + 1;
    }

    @SubscribeEvent public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        level = null;
        connection = null;
        reset();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        synchronizeWorld();
        if (level != null && !Minecraft.getInstance().isPaused()) CLOCK.advance();
    }

    public static boolean hasFreshView() {
        synchronizeWorld();
        return level != null && connection != null && Minecraft.getInstance().player != null
                && viewerDimension.equals(level.dimension().location().toString())
                && CLOCK.fresh(received, MAX_RECEIPT_AGE);
    }

    public static GateNavigation.View current() {
        return hasFreshView() ? view : GateNavigation.View.empty(view.enabled());
    }

    public static long revision() { return revision; }

    /** The only client request changes a preference, never the Gate target. */
    public static boolean setEnabled(boolean enabled) {
        if (!hasFreshView()) return false;
        PacketDistributor.sendToServer(new GateNavigationNetwork.SetEnabled(enabled));
        return true;
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.isAlive() || mc.player.isSpectator()
                || mc.screen != null || mc.options.hideGui || !hasFreshView()) return;
        var current = current();
        if (!GateNavigation.canGuide(current, mc.level.dimension().location().toString())) return;
        var guidance = GateNavigation.guidance(current.target(), mc.player.getX(), mc.player.getY(),
                mc.player.getZ(), mc.player.getYRot());
        var g = event.getGuiGraphics();
        // Native class passives stack below the left-hand vitals at z=210.
        // The widest pinned quest panel ends at x=238; keep an eight-pixel gap.
        // Stay below the boss-bar band and above the bottom combat controls.
        int w = Math.min(184, g.guiWidth() - 254), h = 48;
        if (w < 136 || g.guiHeight() < 240) return;
        int x = g.guiWidth() - w - 8, y = g.guiHeight() / 3 + 8;
        boolean lastKnown = current.status() == GateNavigation.Status.LAST_KNOWN;
        int accent = lastKnown ? 0xffe2b365 : 0xff77d9e9;
        g.fill(x, y, x + w, y + h, 0xc80b1524);
        g.fill(x, y, x + 2, y + h, accent);
        text(g, mc, lastKnown ? "GATE / LAST KNOWN" : "REGISTERED GATE", x + 7, y + 5, w - 14, accent);
        arrow(g, x + 20, y + 31, guidance.relativeYaw(), accent);
        text(g, mc, guidance.cardinal() + " · " + guidance.blocks() + " blocks",
                x + 40, y + 20, w - 47, 0xffe5f1ff);
        String direction = guidance.blocks() == 0 ? "At the entrance"
                : Math.abs(guidance.relativeYaw()) > 150 ? "Behind you"
                : guidance.relativeYaw() < -18 ? "Turn left"
                : guidance.relativeYaw() > 18 ? "Turn right" : "Ahead";
        if (Math.abs((long) guidance.elevation()) > 3)
            direction = Math.abs((long) guidance.elevation()) + " blocks "
                    + (guidance.elevation() > 0 ? "above" : "below");
        text(g, mc, direction, x + 40, y + 33, w - 47, 0xffa8bdd5);
    }

    private static void text(GuiGraphics g, Minecraft mc, String text, int x, int y, int width, int color) {
        g.drawString(mc.font, mc.font.plainSubstrByWidth(text, Math.max(1, width)), x, y, color, false);
    }

    /** Relative heading: forward is up; positive native yaw turns right. */
    private static void arrow(GuiGraphics g, int x, int y, double heading, int color) {
        double angle = Math.toRadians(heading), dx = Math.sin(angle), dy = -Math.cos(angle);
        int tipX = x + (int) Math.round(dx * 10), tipY = y + (int) Math.round(dy * 10);
        line(g, x - (int) Math.round(dx * 7), y - (int) Math.round(dy * 7), tipX, tipY, color);
        line(g, tipX, tipY, tipX - (int) Math.round(dx * 5 - dy * 4),
                tipY - (int) Math.round(dy * 5 + dx * 4), color);
        line(g, tipX, tipY, tipX - (int) Math.round(dx * 5 + dy * 4),
                tipY - (int) Math.round(dy * 5 - dx * 4), color);
    }

    private static void line(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        for (int i = 0; i <= steps; i++) {
            int x = steps == 0 ? x1 : x1 + (int) Math.round((x2 - x1) * i / (double) steps);
            int y = steps == 0 ? y1 : y1 + (int) Math.round((y2 - y1) * i / (double) steps);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
