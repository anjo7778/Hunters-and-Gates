package com.huntersandgates.monarch;

import com.huntersandgates.policy.PowerPolicyServer;
import net.minecraft.server.MinecraftServer;

/** Read the existing overworld power-policy owner; there is no second settings save. */
public final class MonarchWorldSettings {
    private MonarchWorldSettings() {}
    public static MonarchRules rules(MinecraftServer server) { return PowerPolicyServer.policy(server).monarchs(); }
    public static MonarchRules.Mode mode(MinecraftServer server) { return rules(server).mode(); }
    public static boolean active(MinecraftServer server) { return PowerPolicyServer.healthy(server) && rules(server).active(); }
    public static boolean exceptionalAwakenings(MinecraftServer server) { return active(server) && rules(server).exceptionalAwakenings(); }
}
