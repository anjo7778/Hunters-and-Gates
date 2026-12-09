package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.JudgmentColossus;
import com.huntersandgates.families.sans.JudgmentHall;
import com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Actual-session access only in the disposable client test mod. */
@Mixin(value=JudgmentHall.class,remap=false)
public interface JudgmentHallClientTestAccess {
    @Invoker("enter") static String enter(ServerPlayer player,Trial trial){throw new AssertionError();}
    @Invoker("leave") static String leave(ServerPlayer player,boolean abandon){throw new AssertionError();}
    @Invoker("liveBoss") static boolean liveBoss(JudgmentColossus boss){throw new AssertionError();}
}
