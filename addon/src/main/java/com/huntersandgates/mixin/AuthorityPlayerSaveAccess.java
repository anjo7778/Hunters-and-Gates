package com.huntersandgates.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invoke the native save, including IntegratedPlayerList's original singleplayer snapshot. */
@Mixin(PlayerList.class)
public interface AuthorityPlayerSaveAccess {
    @Invoker("save") void huntersgates$saveAuthorityOwner(ServerPlayer player);
}
