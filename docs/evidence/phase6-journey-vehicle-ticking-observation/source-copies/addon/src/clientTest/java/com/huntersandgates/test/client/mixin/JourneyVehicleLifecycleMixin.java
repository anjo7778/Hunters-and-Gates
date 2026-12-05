package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyVehicleTickingObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;

/** Original manager methods, not direct callback acknowledgements; owner is the original ServerLevel.tick receiver. */
@Mixin(value=PersistentEntitySectionManager.class,remap=false)
public abstract class JourneyVehicleLifecycleMixin {
    @WrapMethod(method="startTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V",
            remap=false,require=1,allow=1)
    private void hg$originalTickingStart(EntityAccess entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.lifecycle(this,entity,true);
        boolean returned=false;
        try{original.call(entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity instanceof Entity body?body:null,null);}
    }

    @WrapMethod(method="stopTicking(Lnet/minecraft/world/level/entity/EntityAccess;)V",
            remap=false,require=1,allow=1)
    private void hg$originalTickingEnd(EntityAccess entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.lifecycle(this,entity,false);
        boolean returned=false;
        try{original.call(entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity instanceof Entity body?body:null,null);}
    }
}
