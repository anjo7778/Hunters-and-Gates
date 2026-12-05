package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.JourneyVehicleTickingObservation;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** First original lookup is the saved registration; the separate blocking-vehicle lookup stays untouched. */
@Mixin(value=RoadTrafficServer.class,remap=false)
public abstract class JourneyVehicleRoadLookupMixin {
    @WrapOperation(method="diagnostics(Lnet/minecraft/server/level/ServerLevel;Ljava/util/UUID;)Ljava/util/Map;",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;",ordinal=0),
            remap=false,require=1,allow=1)
    private static Entity hg$originalRegisteredLookup(ServerLevel level,UUID entityId,Operation<Entity> original,
            @Local(argsOnly=true) UUID vehicleId){
        var scope=JourneyVehicleTickingObservation.lookup(level,vehicleId,entityId);
        boolean returned=false;Entity value=null;
        try{value=original.call(level,entityId);returned=true;return value;}
        finally{JourneyVehicleTickingObservation.finish(scope,returned,null,null,value);}
    }
}
