package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyVehicleTickingObservation;
import com.huntersandgates.test.client.RoadDriverDecisionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Named development runtime only; the descriptor-pattern selector is intentionally non-remappable. */
@Mixin(value=ServerLevel.class,remap=false)
public abstract class JourneyVehicleTickMixin {
    // Captured source types, exactly one non-array Entity argument, void return; no synthetic name/order guess.
    @Unique private static final String hg$vehicleEligibility = "desc=/^(?=\\([^)]*Lnet\\/minecraft\\/world\\/TickRateManager;)(?=\\([^)]*Lnet\\/minecraft\\/util\\/profiling\\/ProfilerFiller;)(?!\\([^)]*Lnet\\/minecraft\\/world\\/entity\\/Entity;[^)]*Lnet\\/minecraft\\/world\\/entity\\/Entity;)\\([^)]*(?<!\\[)Lnet\\/minecraft\\/world\\/entity\\/Entity;[^)]*\\)V$/";

    @WrapMethod(method="tick(Ljava/util/function/BooleanSupplier;)V",remap=false,require=1,allow=1)
    private void hg$originalWorldOwner(BooleanSupplier time,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.beginWorld((ServerLevel)(Object)this);
        boolean returned=false;
        try{original.call(time);returned=true;}
        finally{JourneyVehicleTickingObservation.endWorld(scope,returned);}
    }

    @WrapOperation(method="tick(Ljava/util/function/BooleanSupplier;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/level/entity/PersistentEntitySectionManager;tick()V"),
            remap=false,require=1,allow=1)
    private void hg$originalManagerReceiver(PersistentEntitySectionManager<?> manager,Operation<Void> original){
        JourneyVehicleTickingObservation.managerReceiver((ServerLevel)(Object)this,manager);
        original.call(manager);
    }

    @WrapOperation(method=hg$vehicleEligibility,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;isRemoved()Z"),
            remap=false,require=3,allow=3)
    private static boolean hg$originalSubjectRemoved(Entity receiver,Operation<Boolean> original,
            @Local(argsOnly=true) Entity loopEntity){
        var scope=JourneyVehicleTickingObservation.removed(receiver,loopEntity);
        boolean returned=false,value=false;
        try{value=original.call(receiver);returned=true;return value;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,returned?value:null,receiver,null);}
    }

    @WrapOperation(method=hg$vehicleEligibility,
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;shouldDiscardEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            remap=false,require=1,allow=1)
    private static boolean hg$originalDiscardPolicy(ServerLevel level,Entity entity,Operation<Boolean> original){
        var scope=JourneyVehicleTickingObservation.discard(level,entity);
        boolean returned=false,value=false;
        try{value=original.call(level,entity);returned=true;return value;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,returned?value:null,entity,null);}
    }

    @WrapOperation(method=hg$vehicleEligibility,
            at=@At(value="INVOKE",target="Lnet/minecraft/world/TickRateManager;isEntityFrozen(Lnet/minecraft/world/entity/Entity;)Z"),
            remap=false,require=1,allow=1)
    private static boolean hg$originalFrozen(TickRateManager manager,Entity entity,Operation<Boolean> original){
        var scope=JourneyVehicleTickingObservation.nativeCall(entity,5,false,0);
        boolean returned=false,value=false;
        try{value=original.call(manager,entity);returned=true;return value;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,returned?value:null,entity,null);}
    }

    @WrapOperation(method=hg$vehicleEligibility,
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/DistanceManager;inEntityTickingRange(J)Z"),
            remap=false,require=1,allow=1)
    private static boolean hg$originalEntityRange(DistanceManager manager,long chunkKey,Operation<Boolean> original,
            @Local(argsOnly=true) Entity loopEntity){
        var scope=JourneyVehicleTickingObservation.nativeCall(loopEntity,6,true,chunkKey);
        boolean returned=false,value=false;
        try{value=original.call(manager,chunkKey);returned=true;return value;}
        finally{
            JourneyVehicleTickingObservation.finish(scope,returned,returned?value:null,loopEntity,null);
            RoadDriverDecisionObservation.range(loopEntity,chunkKey,returned,value);
        }
    }

    @WrapMethod(method="tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V",remap=false,require=1,allow=1)
    private void hg$originalNonPassengerMethod(Entity entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.tick((ServerLevel)(Object)this,entity);
        boolean returned=false;
        try{original.call(entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity,null);}
    }

    @WrapOperation(method="tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;tick()V"),
            remap=false,require=1,allow=1)
    private void hg$originalEntityTick(Entity entity,Operation<Void> original){
        var scope=JourneyVehicleTickingObservation.nativeCall(entity,8,false,0);
        boolean returned=false;
        try{original.call(entity);returned=true;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,entity,null);}
    }
}
