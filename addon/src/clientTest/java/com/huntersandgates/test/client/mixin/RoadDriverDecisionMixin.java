package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RoadDriverDecisionObservation;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Opt-in test-only witness; every original operation remains once and outside observer locks. */
@Mixin(value=CityAutopilotAttachment.class,remap=false)
public abstract class RoadDriverDecisionMixin {
    @Shadow private String stopReason;
    @Unique private static final String METHOD = "provideAlternativeInputs(Lio/github/foundationgames/automobility/entity/AutomobileEntity;Lio/github/foundationgames/automobility/entity/AutomobileEntity$Input;Lnet/minecraft/world/entity/Entity;)V";

    @WrapMethod(method=METHOD,remap=false,require=1,allow=1)
    private void hg$observeOriginalDriver(AutomobileEntity vehicle,AutomobileEntity.Input input,Entity passenger,
            Operation<Void> original){
        var scope=RoadDriverDecisionObservation.begin(vehicle,input,passenger);
        boolean returned=false;
        try{original.call(vehicle,input,passenger);returned=true;}
        finally{RoadDriverDecisionObservation.end(scope,returned,returned?stopReason:null);}
    }

    @WrapOperation(method=METHOD,at=@At(value="INVOKE",
            target="Lcom/huntersandgates/transport/vehicle/CityAutopilotAttachment;intersectsSweep(Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;)Z",
            ordinal=1),remap=false,require=1,allow=1)
    private boolean hg$observeOriginalLivingSweep(AABB padded,Vec3 movement,AABB returnedBox,
            Operation<Boolean> original,@Local LivingEntity person){
        boolean result=original.call(padded,movement,returnedBox);
        RoadDriverDecisionObservation.livingSweep(person,padded,movement,returnedBox,result);
        return result;
    }

    @WrapOperation(method=METHOD,at=@At(value="FIELD",
            target="Lcom/huntersandgates/transport/vehicle/CityAutopilotAttachment;stopReason:Ljava/lang/String;",
            opcode=Opcodes.PUTFIELD,ordinal=2),remap=false,require=1,allow=1)
    private void hg$observeOriginalPedestrianReason(CityAutopilotAttachment receiver,String originalReason,
            Operation<Void> original){
        original.call(receiver,originalReason);
        RoadDriverDecisionObservation.pedestrianReasonWritten(originalReason);
    }
}
