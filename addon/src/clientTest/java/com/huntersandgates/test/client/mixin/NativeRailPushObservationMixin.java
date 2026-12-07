package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeRailObserverTrace;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** Test-only, unarmed except for the original rail passenger during boarding. */
@Mixin(Entity.class)
public abstract class NativeRailPushObservationMixin {
    @WrapMethod(method = "push(Lnet/minecraft/world/entity/Entity;)V", require = 1)
    private void hg$observeOriginalPush(Entity other, Operation<Void> original) {
        var observation = NativeRailObserverTrace.beforePush((Entity) (Object) this, other);
        try { original.call(other); }
        finally { NativeRailObserverTrace.afterPush(observation); }
    }
}
