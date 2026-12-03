package com.huntersandgates.families.sans;

import net.minecraft.server.level.ServerPlayer;

/** Character preferences for newly earned automation; no permission to create an unpaid source. */
public final class SansAutomaticControls {
    private static final String KEY="huntersgates_sans_automatic";
    private SansAutomaticControls() {}
    public static int reserve(ServerPlayer player) {
        var data=player.getPersistentData().getCompound("PlayerPersisted").getCompound(KEY);
        return data.contains("reserve")?Math.max(0,Math.min(90,data.getInt("reserve"))):20;
    }
    public static boolean blasters(ServerPlayer player) {
        return player.getPersistentData().getCompound("PlayerPersisted").getCompound(KEY).getBoolean("blasters");
    }
    public static boolean configure(ServerPlayer player,Integer reserve,Boolean blasters) {
        if(!SansPassiveRules.awakened(player)||reserve!=null&&(reserve<0||reserve>90))return false;
        var persisted=player.getPersistentData().getCompound("PlayerPersisted");var data=persisted.getCompound(KEY);
        if(reserve!=null)data.putInt("reserve",reserve);if(blasters!=null)data.putBoolean("blasters",blasters);
        persisted.put(KEY,data);player.getPersistentData().put("PlayerPersisted",persisted);return true;
    }
}
