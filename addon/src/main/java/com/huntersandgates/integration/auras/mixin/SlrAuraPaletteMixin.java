package com.huntersandgates.integration.auras.mixin;

import com.huntersandgates.integration.auras.MonarchAuraBridge;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Change only automatic color selection; the original native toggle and forced-color settings still run. */
@Pseudo
@Mixin(targets = "net.slraura.client.aura.SlrVesselLookup", remap = false)
public abstract class SlrAuraPaletteMixin {
    @Inject(method = "palette(Lnet/minecraft/world/entity/Entity;)Lnet/slraura/client/aura/AuraPalette;",
            at = @At("RETURN"), cancellable = true, require = 1, remap = false)
    private static void hg$monarchPalette(Entity actor, CallbackInfoReturnable<Object> result) {
        Object original = result.getReturnValue();
        Object selected = MonarchAuraBridge.overridePalette(actor, original);
        if (selected != original) result.setReturnValue(selected);
    }
}
