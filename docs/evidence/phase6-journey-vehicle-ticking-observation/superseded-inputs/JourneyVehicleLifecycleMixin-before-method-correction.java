package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyVehicleTickingObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.LevelCallback;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Original erased callback calls; owner is the actual manager receiver captured from ServerLevel.tick. */
@Mixin(value=PersistentEntitySectionManager.class,remap=false)
public abstract class JourneyVehicleLifecycleMixin {
    @WrapOperation(method="startTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/entity/LevelCallback;onTickingStart(Lnet/minecraft/world/level/entity/EntityAccess;)V"),
            remap=false,require=1,allow=1)
    private void hg$originalTickingStart(LevelCallback<?> callback,EntityAccess entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.lifecycle(this,entity,true);
        boolean returned=false;
        try{original.call(callback,entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity instanceof Entity body?body:null,null);}
    }

    @WrapOperation(method="stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/entity/LevelCallback;onTickingEnd(Lnet/minecraft/world/level/entity/EntityAccess;)V"),
            remap=false,require=1,allow=1)
    private void hg$originalTickingEnd(LevelCallback<?> callback,EntityAccess entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.lifecycle(this,entity,false);
        boolean returned=false;
        try{original.call(callback,entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity instanceof Entity body?body:null,null);}
    }
}
