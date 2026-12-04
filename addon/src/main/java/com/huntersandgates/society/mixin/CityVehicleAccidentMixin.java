package com.huntersandgates.society.mixin;

import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native collision-state transition plus real pre-collision motion; normal steering/braking is not an accident. */
@Pseudo
@Mixin(targets = "io.github.foundationgames.automobility.entity.AutomobileEntity", remap = false)
public abstract class CityVehicleAccidentMixin {
    @Shadow private int hadVehicleCollision;
    @Shadow public abstract net.minecraft.world.phys.Vec3 getMeasuredMovement();
    @Unique private int hg$previousCollision;
    @Unique private double hg$preCollisionSpeed;
    @Inject(method = "receiveVehicleCollisions", at = @At("HEAD"))
    private void hg$beforeActualCollision(CallbackInfo callback) {
        Entity self = (Entity) (Object) this;
        hg$previousCollision = hadVehicleCollision;
        hg$preCollisionSpeed = self.tickCount > 2 ? getMeasuredMovement().horizontalDistance() : 0;
    }
    @Inject(method = "receiveVehicleCollisions", at = @At("RETURN"))
    private void hg$afterActualCollision(CallbackInfo callback) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide && hg$previousCollision <= 1 && hadVehicleCollision == 12
                && ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.citylife.CityTrafficAccidents.observed(self, hg$preCollisionSpeed);
    }
}
