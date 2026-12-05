package com.huntersandgates.test.mixin;

import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.test.NativeDivineEntryCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Reads an already acquired native Frame session; returns the original audience map without replacement. */
@Mixin(targets = "com.huntersandgates.power.NativeCastCommits$Frame", remap = false)
public abstract class NativeDivineHallCastObservationMixin {
    @Shadow @Final private LivingEntity actor;
    @Shadow @Final private UUID session;
    @Shadow @Final private PowerHolder holder;
    @Shadow @Final private Object nativeOwner;
    @Shadow @Final private NativeCastCommits.PaymentKind payment;

    @WrapOperation(method = "<init>", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lcom/huntersandgates/power/NativeCastCommits;WATCHES:Ljava/util/Map;"), require = 1, allow = 1)
    private Map<?, ?> hg$observeExistingSessionBeforeAudience(Operation<Map<?, ?>> original) {
        NativeDivineEntryCombat.beforeFrameAudience(actor, session, holder, nativeOwner, payment);
        return original.call();
    }
}
