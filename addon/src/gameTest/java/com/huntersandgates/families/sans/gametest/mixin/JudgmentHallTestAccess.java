package com.huntersandgates.families.sans.gametest.mixin;

import com.huntersandgates.families.sans.JudgmentHall;
import com.huntersandgates.families.sans.JudgmentColossus;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Development-only access; this class and its mixin configuration are excluded from production. */
@Mixin(value = JudgmentHall.class, remap = false)
public interface JudgmentHallTestAccess {
    @Accessor("ACTIVE") static java.util.Map<net.minecraft.server.MinecraftServer,Object> sessions(){throw new AssertionError();}
    @Invoker("enter") static String enter(net.minecraft.server.level.ServerPlayer player,com.huntersandgates.families.sans.JudgmentTrialProgress.Trial trial) { throw new AssertionError(); }
    @Invoker("leave") static String leave(net.minecraft.server.level.ServerPlayer player,boolean abandon) { throw new AssertionError(); }
    @Invoker("status") static String status(net.minecraft.server.level.ServerPlayer player) { throw new AssertionError(); }
    @Invoker("build") static void build(ServerLevel level, int room) { throw new AssertionError(); }
    @Invoker("liveBoss") static boolean liveBoss(JudgmentColossus boss) { throw new AssertionError(); }
}
