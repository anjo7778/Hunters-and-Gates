package com.huntersandgates.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invoke the original single-player save owner; never rewrite or restore NBT. */
@Mixin(PlayerList.class)
public interface RangedPlayerSaveAccess {
    @Invoker("save") void huntersgates$saveRangedActor(ServerPlayer player);
}
