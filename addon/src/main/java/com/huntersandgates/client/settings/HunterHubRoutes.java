package com.huntersandgates.client.settings;

import com.nexshey.huntersociety.network.HunterSocietyNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Continue through the actual authorized native Hub; the server still chooses the allowed view. */
public final class HunterHubRoutes {
    public enum Page {
        OPERATIONS("raids"), CAREER("career"), PROFILE("profile"),
        MY_GUILD("my_guild"), GUILD_DIRECTORY("directory"), GUILD_RAIDS("guild_raids"), RANKINGS("ranking");
        private final String tab;
        Page(String tab) { this.tab = tab; }
    }

    private HunterHubRoutes() {}

    public static boolean bound(Screen hub) {
        var mc = Minecraft.getInstance();
        return hub != null && mc.screen == hub && NativeTabletShell.attached(hub)
                && mc.getConnection() != null && mc.player != null && mc.level != null;
    }

    public static boolean open(Screen hub, Page page) {
        if (!bound(hub) || page == null) return false;
        // Use the native request, including its device/session/role checks and returned tab.
        // No local tab, selection or account state is edited to make a route appear available.
        HunterSocietyNetwork.request(page.tab, 1, "");
        return true;
    }

    static boolean respondToGuildInvite(Screen hub, boolean accept) {
        if (!bound(hub)) return false;
        HunterSocietyNetwork.action(accept ? "ACCEPT_GUILD_INVITE" : "DECLINE_GUILD_INVITE",
                "", 0L, "", "overview", 1, "");
        return true;
    }
}
