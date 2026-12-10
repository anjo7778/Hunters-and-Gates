package com.huntersandgates.test.mixin;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.test.ArsenalCastObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import java.util.function.*;
import java.util.stream.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=PowerArmamentEntity.class,remap=false)
abstract class ArsenalArmamentObservationMixin {
    @Inject(method="activate",at=@At("HEAD"),require=1,allow=1)
    private static void hg$entry(LivingEntity actor,String id,PowerCatalog.Step spec,CallbackInfoReturnable<Boolean> callback){
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("armament_enter","ability",id,
                "mode",spec.text("mode","volley"),"catalogue_nodes",spec.integer("node_count",1));
    }
    @Inject(method="activate",at=@At("RETURN"),require=1)
    private static void hg$return(LivingEntity actor,String id,PowerCatalog.Step spec,CallbackInfoReturnable<Boolean> callback){
        ArsenalCastObservation.guard(actor,"armament_return",callback.getReturnValue());
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/PowerCombat;canUseStep(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;Lcom/huntersandgates/platform/PowerCatalog$Step;)Z"),require=1,allow=1)
    private static boolean hg$step(LivingEntity actor,String id,PowerCatalog.Step spec,Operation<Boolean> original){
        boolean result=original.call(actor,id,spec);ArsenalCastObservation.guard(actor,"armament_step",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerOperations;suppressed(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=1,allow=1)
    private static boolean hg$suppressed(LivingEntity actor,Operation<Boolean> original){
        boolean result=original.call(actor);ArsenalCastObservation.guard(actor,"armament_suppressed",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerEvolution;canUse(Lnet/minecraft/world/entity/LivingEntity;Lcom/huntersandgates/platform/PowerCatalog$Ability;)Z"),require=1,allow=1)
    private static boolean hg$evolution(LivingEntity actor,PowerCatalog.Ability ability,Operation<Boolean> original){
        boolean result=original.call(actor,ability);ArsenalCastObservation.guard(actor,"armament_evolution",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/formation/FormationLayout;capacity(I)I"),require=1,allow=1)
    private static int hg$capacity(int mastery,Operation<Integer> original){
        int result=original.call(mastery);ArsenalCastObservation.event("armament_capacity","effective_mastery_ordinal",mastery,"capacity",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Ljava/util/stream/IntStream;sum()I"),require=1,allow=1)
    private static int hg$nearby(IntStream stream,Operation<Integer> original){
        int result=original.call(stream);ArsenalCastObservation.event("nearby_armament_nodes","count",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Ljava/util/stream/Stream;anyMatch(Ljava/util/function/Predicate;)Z"),require=1,allow=1)
    private static boolean hg$duplicate(Stream<?> stream,Predicate<?> predicate,Operation<Boolean> original){
        boolean result=original.call(stream,predicate);ArsenalCastObservation.event("same_owner_ability_duplicate","result",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerEngine;lease(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;Lcom/huntersandgates/platform/PowerCatalog$Step;)Lcom/huntersandgates/platform/PowerEngine$StepLease;"),require=1,allow=1)
    private static PowerEngine.StepLease hg$lease(LivingEntity actor,String id,PowerCatalog.Step step,Operation<PowerEngine.StepLease> original){
        var result=original.call(actor,id,step);ArsenalCastObservation.guard(actor,"armament_lease_present",result!=null);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/platform/PowerEngine$StepLease;narrow(Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/BooleanSupplier;)Lcom/huntersandgates/platform/PowerEngine$StepLease;"),require=1,allow=1)
    private static PowerEngine.StepLease hg$narrow(PowerEngine.StepLease lease,LivingEntity actor,BooleanSupplier guard,Operation<PowerEngine.StepLease> original){
        var result=original.call(lease,actor,guard);ArsenalCastObservation.guard(actor,"armament_narrow_lease_present",result!=null);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/PowerCombat;isLoadedAndUnobstructed(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"),require=1,allow=1)
    private static boolean hg$space(ServerLevel level,Entity actor,AABB bounds,Operation<Boolean> original){
        boolean result=original.call(level,actor,bounds);
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("slot_loaded_and_unobstructed","bounds",ArsenalCastObservation.box(bounds),"result",result);
        return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/power/PowerCombat;blockedEnd(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"),require=1,allow=1)
    private static Vec3 hg$clip(ServerLevel level,Entity actor,Vec3 start,Vec3 end,Operation<Vec3> original){
        var result=original.call(level,actor,start,end);
        if(ArsenalCastObservation.active(actor))ArsenalCastObservation.event("slot_original_clip","start",ArsenalCastObservation.vector(start),"end",ArsenalCastObservation.vector(end),"actual",ArsenalCastObservation.vector(result));
        return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Ljava/util/List;isEmpty()Z"),require=1,allow=1)
    private static boolean hg$empty(java.util.List<?> slots,Operation<Boolean> original){
        boolean result=original.call(slots);ArsenalCastObservation.event("allocated_slots_empty","result",result);return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=1,allow=1)
    private static boolean hg$insert(ServerLevel level,Entity entity,Operation<Boolean> original){
        boolean result=original.call(level,entity);ArsenalCastObservation.event("controller_add_fresh_entity","entity",entity.getUUID().toString(),"result",result,"removed",entity.isRemoved());return result;
    }
    @WrapOperation(method="activate",at=@At(value="INVOKE",target="Lcom/huntersandgates/families/spirit_arsenal/PowerArmamentEntity;valid(Lnet/minecraft/world/entity/LivingEntity;)Z"),require=2,allow=2)
    private static boolean hg$valid(PowerArmamentEntity controller,LivingEntity actor,Operation<Boolean> original){
        boolean result=original.call(controller,actor);ArsenalCastObservation.guard(actor,"armament_controller_valid",result);return result;
    }
}
