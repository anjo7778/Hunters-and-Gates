package com.huntersandgates.integration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

/** Do not replace or interrupt native action ownership merely to cast an SLR
 * family ability. A refusal is distinct from an executed ability with no target. */
public final class NativeActionCastGate {
    private NativeActionCastGate(){}
    public static String reason(ServerPlayer player){
        if(EpicFightGuardBridge.isActionLocked(player))return "Finish your current combat action before casting.";
        if(ParCoolTraversalBridge.isActionLocked(player))return "Finish your current traversal action before casting.";
        return null;
    }
    public static void refused(ServerPlayer player,String reason){
        player.displayClientMessage(Component.literal(reason).withStyle(ChatFormatting.GRAY),true);
    }
}
