package com.huntersandgates.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.solocraft.util.ShadowExchangeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exact pinned native waypoint owner. The Sans adapter supplies payment and source revalidation. */
@Mixin(value=ShadowExchangeManager.class,remap=false)
public interface SansShadowExchangeAccess {
    @Invoker("canUseExchange") static boolean authorized(ServerPlayer owner){throw new AssertionError();}
    @Invoker("isRestrictedDimension") static boolean restricted(ServerPlayer owner){throw new AssertionError();}
    @Invoker("anchor") static CompoundTag anchor(Player owner,int slot){throw new AssertionError();}
    @Invoker("targetLevel") static ServerLevel target(ServerPlayer owner,CompoundTag anchor){throw new AssertionError();}
    @Invoker("findSafeStandPos") static BlockPos landing(ServerLevel level,BlockPos anchor){throw new AssertionError();}
    @Invoker("completeExchange") static void complete(ServerPlayer owner,int slot,String identity){throw new AssertionError();}
}
