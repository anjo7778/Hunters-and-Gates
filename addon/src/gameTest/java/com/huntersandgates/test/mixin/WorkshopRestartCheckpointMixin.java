package com.huntersandgates.test.mixin;

import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.test.WorkshopRestartProbe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe successful real barriers only; all fault injection is in the test mod. */
@Pseudo
@Mixin(targets = "com.huntersandgates.society.commerce.WorkshopSaveCheckpoint", remap = false)
public abstract class WorkshopRestartCheckpointMixin {
    @Unique private static final ThreadLocal<Long> hg$societyStart = ThreadLocal.withInitial(() -> 0L);
    @Unique private static final ThreadLocal<Long> hg$machineStart = ThreadLocal.withInitial(() -> 0L);
    @Inject(method = "society", at = @At("HEAD"))
    private static void hg$societyBegin(ServerLevel level, CommerceState state, CallbackInfoReturnable<Boolean> cir) {
        hg$societyStart.set(WorkshopRestartProbe.started());
    }
    @Inject(method = "society", at = @At("RETURN"))
    private static void hg$societyEnd(ServerLevel level, CommerceState state, CallbackInfoReturnable<Boolean> cir) {
        WorkshopRestartProbe.returned("society", level, cir.getReturnValueZ(), hg$societyStart.get());
    }
    @Inject(method = "machines", at = @At("HEAD"))
    private static void hg$machinesBegin(ServerLevel level, BlockEntity[] controllers, CallbackInfoReturnable<Boolean> cir) {
        hg$machineStart.set(WorkshopRestartProbe.started());
    }
    @Inject(method = "machines", at = @At("RETURN"))
    private static void hg$machinesEnd(ServerLevel level, BlockEntity[] controllers, CallbackInfoReturnable<Boolean> cir) {
        WorkshopRestartProbe.returned("machines", level, cir.getReturnValueZ(), hg$machineStart.get());
    }
}
