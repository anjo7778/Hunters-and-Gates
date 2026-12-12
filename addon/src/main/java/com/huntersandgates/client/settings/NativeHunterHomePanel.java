package com.huntersandgates.client.settings;

import com.huntersandgates.client.GateNavigationClient;
import com.huntersandgates.currency.client.CurrencyClientLabels;
import com.huntersandgates.navigation.GateNavigation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;

/** A task-focused body for the native member/independent Home; native navigation and owners stay in place. */
public final class NativeHunterHomePanel {
    private enum Action { OPERATIONS, WORLD, CAREER, PROFILE, GUILD, GUILD_RAIDS, ACCEPT_INVITE, DECLINE_INVITE }
    private record Bounds(int x, int y, int width, int height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }
    private record Control(Bounds bounds, String label, Action action, boolean primary) {}
    private record Layout(Bounds task, Bounds profile, Bounds guild) {}

    private NativeHunterHomePanel() {}

    public static boolean supports(Screen hub, CompoundTag snapshot, int width, int height) {
        return HunterHubRoutes.bound(hub) && snapshot != null && snapshot.contains("player", 10)
                && snapshot.contains("view", 10) && !snapshot.getBoolean("closeHub")
                && "TABLET".equals(snapshot.getString("accessMode"))
                && "RANKER".equals(snapshot.getString("hubMode")) && width >= 330 && height >= 276;
    }

    private static Layout layout(int x, int y, int width, int bottom) {
        int gap = 10, leftWidth = (width - gap) / 2, lowerY = y + 126;
        return new Layout(new Bounds(x, y, width, 116),
                new Bounds(x, lowerY, leftWidth, bottom - lowerY),
                new Bounds(x + leftWidth + gap, lowerY, width - leftWidth - gap, bottom - lowerY));
    }

    private static HunterJourneySummary.Summary summary() {
        return HunterJourneySummary.of(GateNavigationClient.hasFreshView(), GateNavigationClient.current());
    }

    private static List<Control> controls(Layout layout, CompoundTag snapshot) {
        var result = new ArrayList<Control>();
        var task = layout.task();
        int width = (task.width() - 36) / 3, y = task.y() + 86;
        Action primary = switch (summary().continuation()) {
            case OPERATIONS -> Action.OPERATIONS;
            case WORLD -> Action.WORLD;
            case CAREER -> Action.CAREER;
        };
        Action secondary = primary == Action.OPERATIONS ? Action.CAREER : Action.OPERATIONS;
        Action third = primary == Action.WORLD ? Action.CAREER : Action.WORLD;
        Action[] actions = {primary, secondary, third};
        for (int i = 0; i < actions.length; i++) {
            Action action = actions[i];
            String label = switch (action) {
                case OPERATIONS -> "Operations / Raids";
                case CAREER -> "Career record";
                default -> "Return to world";
            };
            result.add(new Control(new Bounds(task.x() + 10 + i * (width + 8), y, width, 20), label, action, i == 0));
        }
        var profile = layout.profile();
        result.add(new Control(new Bounds(profile.x() + 10, profile.y() + profile.height() - 30,
                profile.width() - 20, 20), "Hunter Profile", Action.PROFILE, false));
        var guild = layout.guild();
        var player = snapshot.getCompound("player");
        boolean affiliated = player.getBoolean("affiliated");
        if (!affiliated && snapshot.getCompound("view").getBoolean("pendingGuildInvite")) {
            int half = (guild.width() - 26) / 2;
            result.add(new Control(new Bounds(guild.x() + 10, guild.y() + 61, half, 20), "Accept", Action.ACCEPT_INVITE, false));
            result.add(new Control(new Bounds(guild.x() + 16 + half, guild.y() + 61, half, 20), "Decline", Action.DECLINE_INVITE, false));
        }
        result.add(new Control(new Bounds(guild.x() + 10, guild.y() + guild.height() - 55,
                guild.width() - 20, 20), affiliated ? "My Guild" : "Guild Directory", Action.GUILD, false));
        result.add(new Control(new Bounds(guild.x() + 10, guild.y() + guild.height() - 30,
                guild.width() - 20, 20), affiliated ? "Guild Raids" : "Rankings", Action.GUILD_RAIDS, false));
        return List.copyOf(result);
    }

    public static void render(GuiGraphics graphics, CompoundTag snapshot, int x, int y, int width, int bottom,
                              int mouseX, int mouseY) {
        var layout = layout(x, y, width, bottom);
        var font = CivicTypography.body();
        var task = layout.task();
        panel(graphics, task, "CURRENT ASSIGNMENT");
        var summary = summary();
        CivicTheme.line(graphics, font, summary.title(), x + 10, y + 24, width - 20, CivicTheme.BLUE);
        CivicTheme.wrap(graphics, font, summary.detail(), x + 10, y + 40, width - 20, 2, CivicTheme.TEXT);
        CivicTheme.line(graphics, font, destination(), x + 10, y + 68, width - 20, CivicTheme.MUTED);

        var profile = layout.profile();
        panel(graphics, profile, "HUNTER PROFILE");
        var player = snapshot.getCompound("player");
        int left = profile.x() + 10, top = profile.y() + 27, contentWidth = profile.width() - 20;
        CivicTheme.line(graphics, font, player.getString("name"), left, top, contentWidth, CivicTheme.TEXT);
        String rank = player.getString("hunterRank");
        if (rank.isBlank()) rank = "Unmeasured";
        CivicTheme.line(graphics, font, "Rank " + rank + "  ·  Level " + player.getInt("hunterLevel"), left, top + 17,
                contentWidth, CivicTheme.TEXT);
        // This is the existing Hub's PlayerGuildFunds snapshot (already routed through WorldCredits).
        CivicTheme.line(graphics, font, "Available " + CurrencyClientLabels.unit() + ": "
                + snapshot.getLong("playerGold") + " " + CurrencyClientLabels.shortUnit(), left, top + 34,
                contentWidth, CivicTheme.TEXT);
        CivicTheme.wrap(graphics, font, "Career record opens your recorded progression. Entry options are checked at the Gate.",
                left, top + 54, contentWidth, 2, CivicTheme.MUTED);

        var guild = layout.guild();
        boolean affiliated = player.getBoolean("affiliated");
        panel(graphics, guild, affiliated ? "GUILD MEMBERSHIP" : "GUILD NETWORK");
        left = guild.x() + 10; top = guild.y() + 27; contentWidth = guild.width() - 20;
        var view = snapshot.getCompound("view");
        if (affiliated) {
            CivicTheme.line(graphics, font, player.getString("guildName"), left, top, contentWidth, CivicTheme.TEXT);
            CivicTheme.line(graphics, font, "Role: " + player.getString("role").replace('_', ' '), left, top + 17,
                    contentWidth, CivicTheme.TEXT);
            CivicTheme.line(graphics, font, "Members: " + player.getInt("guildHunters") + "  ·  World rank #"
                    + player.getInt("guildRank"), left, top + 34, contentWidth, CivicTheme.MUTED);
            CivicTheme.line(graphics, font, "Guild Lv." + player.getInt("guildLevel") + "  ·  "
                    + player.getInt("guildClears") + " clears", left, top + 51, contentWidth, CivicTheme.MUTED);
        } else if (view.getBoolean("pendingGuildInvite")) {
            CivicTheme.line(graphics, font, "Guild invitation", left, top, contentWidth, CivicTheme.BLUE);
            CivicTheme.line(graphics, font, view.getString("pendingGuildInviteName"), left, top + 14,
                    contentWidth, CivicTheme.TEXT);
        } else {
            CivicTheme.line(graphics, font, "Independent Hunter", left, top, contentWidth, CivicTheme.TEXT);
            CivicTheme.wrap(graphics, font, "Review the guild directory or continue with independent Operations.",
                    left, top + 18, contentWidth, 3, CivicTheme.MUTED);
        }
        for (var control : controls(layout, snapshot)) {
            var bounds = control.bounds();
            CivicTheme.action(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), true,
                    control.primary(), bounds.contains(mouseX, mouseY), false);
            String label = CivicTheme.clip(font, control.label(), bounds.width() - 8);
            graphics.drawString(font, label, bounds.x() + (bounds.width() - font.width(label)) / 2,
                    bounds.y() + (bounds.height() - font.lineHeight) / 2, CivicTheme.TEXT, false);
        }
    }

    private static void panel(GuiGraphics graphics, Bounds bounds, String title) {
        CivicTheme.panel(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), false);
        CivicTheme.section(graphics, CivicTypography.body(), title, bounds.x(), bounds.y(), bounds.width());
    }

    private static String destination() {
        if (!GateNavigationClient.hasFreshView()) return "Waiting for the current server assignment.";
        var view = GateNavigationClient.current();
        var target = view.target();
        var mc = Minecraft.getInstance();
        if (target == null || mc.player == null || mc.level == null) return "Use Operations / Raids to review available Gates.";
        if (view.status() != GateNavigation.Status.REGISTERED && view.status() != GateNavigation.Status.LAST_KNOWN)
            return "Compass directions resume with your next registered Gate.";
        String dimension = mc.level.dimension().location().toString();
        if (!target.dimension().equals(dimension)) return "Entrance in " + HunterJourneySummary.dimensionName(target.dimension())
                + " · return there to follow it.";
        var guidance = GateNavigation.guidance(target, mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot());
        return guidance.blocks() + " blocks · " + guidance.cardinal() + " · X " + target.x() + "  Y " + target.y()
                + "  Z " + target.z() + " · Compass " + (view.enabled() ? "on" : "hidden");
    }

    public static boolean click(Screen hub, CompoundTag snapshot, int x, int y, int width, int bottom,
                                double mouseX, double mouseY) {
        for (var control : controls(layout(x, y, width, bottom), snapshot)) {
            if (!control.bounds().contains(mouseX, mouseY)) continue;
            boolean affiliated = snapshot.getCompound("player").getBoolean("affiliated");
            return switch (control.action()) {
                case WORLD -> { hub.onClose(); yield true; }
                case OPERATIONS -> HunterHubRoutes.open(hub, HunterHubRoutes.Page.OPERATIONS);
                case CAREER -> HunterHubRoutes.open(hub, HunterHubRoutes.Page.CAREER);
                case PROFILE -> HunterHubRoutes.open(hub, HunterHubRoutes.Page.PROFILE);
                case GUILD -> HunterHubRoutes.open(hub, affiliated ? HunterHubRoutes.Page.MY_GUILD : HunterHubRoutes.Page.GUILD_DIRECTORY);
                case GUILD_RAIDS -> HunterHubRoutes.open(hub, affiliated ? HunterHubRoutes.Page.GUILD_RAIDS : HunterHubRoutes.Page.RANKINGS);
                case ACCEPT_INVITE -> HunterHubRoutes.respondToGuildInvite(hub, true);
                case DECLINE_INVITE -> HunterHubRoutes.respondToGuildInvite(hub, false);
            };
        }
        return false;
    }
}
