package com.huntersandgates.families.sans;

import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/** Saved permission only: arming a reaction never grants its level, mastery, skill, resource or cooldown. */
public final class SansReactionPreferences {
    public static final Set<String> OPTIONS = Set.of("survival","counter","reversal","spatial");
    private static final String KEY="huntersgates_sans_reactions";
    private SansReactionPreferences() {}
    public static boolean enabled(ServerPlayer player,String option) {
        return player!=null&&OPTIONS.contains(option)&&player.getPersistentData().getCompound("PlayerPersisted").getCompound(KEY).getBoolean(option);
    }
    public static boolean set(ServerPlayer player,String option,boolean enabled) {
        if(player==null||!OPTIONS.contains(option)||!SansPassiveRules.awakened(player))return false;
        var persisted=player.getPersistentData().getCompound("PlayerPersisted");
        var preferences=persisted.getCompound(KEY);preferences.putBoolean(option,enabled);persisted.put(KEY,preferences);
        player.getPersistentData().put("PlayerPersisted",persisted);return true;
    }
}
