package com.huntersandgates.test.mixin;

import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.test.NpcCoreCollectionObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.AABB;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="com.huntersandgates.society.commerce.NpcAegisEscrow",remap=false)
abstract class NpcCoreEscrowObservationMixin {
    @Inject(method="tick",at=@At("HEAD"),require=1,allow=1)
    private static void huntersgates$begin(HunterEntity hunter,CallbackInfo callback){NpcCoreCollectionObservation.begin(hunter);}
    @Inject(method="tick",at=@At("RETURN"),require=1)
    private static void huntersgates$end(HunterEntity hunter,CallbackInfo callback){NpcCoreCollectionObservation.end(hunter);}
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/huntersandgates/society/commerce/NpcArtifactUse;eligible(Lnet/solocraft/entity/HunterEntity;)Z"),require=1,allow=1)
    private static boolean huntersgates$eligible(HunterEntity hunter,Operation<Boolean> original){
        boolean result=original.call(hunter);NpcCoreCollectionObservation.value("eligible",result);return result;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/society/commerce/NpcAegisEscrow;identity(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Lcom/huntersandgates/society/commerce/CommerceState$Owner;)Z"),require=2,allow=2)
    private static boolean huntersgates$identity(MinecraftServer server,HunterSocietySavedData data,CommerceState.Owner owner,Operation<Boolean> original){
        boolean result=original.call(server,data,owner);NpcCoreCollectionObservation.value("identity",result);return result;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/presence/HunterPresenceManager;profileFor(Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Lnet/minecraft/world/entity/Entity;)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"),require=1,allow=1)
    private static SocietyHunterProfile huntersgates$profile(HunterSocietySavedData data,Entity entity,Operation<SocietyHunterProfile> original){
        var result=original.call(data,entity);NpcCoreCollectionObservation.profile(result);return result;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1,allow=1)
    private static List<ItemEntity> huntersgates$drops(ServerLevel level,Class<ItemEntity> type,AABB bounds,Predicate<? super ItemEntity> predicate,Operation<List<ItemEntity>> original){
        var result=original.call(level,type,bounds,predicate);NpcCoreCollectionObservation.value("admitted_drop_count",result.size());return result;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),require=2,allow=2)
    private static LivingEntity huntersgates$target(HunterEntity hunter,Operation<LivingEntity> original){
        var result=original.call(hunter);NpcCoreCollectionObservation.target(result);return result;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"),require=2,allow=2)
    private static boolean huntersgates$sight(HunterEntity hunter,Entity target,Operation<Boolean> original){
        boolean result=original.call(hunter,target);NpcCoreCollectionObservation.value("hasLineOfSight",result);return result;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"),require=2,allow=2)
    private static double huntersgates$distance(HunterEntity hunter,Entity target,Operation<Double> original){
        double result=original.call(hunter,target);NpcCoreCollectionObservation.value("distance_squared",result);return result;
    }
    @WrapOperation(method="collectCore",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/item/ItemEntity;hasPickUpDelay()Z"),require=1,allow=1)
    private static boolean huntersgates$delay(ItemEntity drop,Operation<Boolean> original){
        boolean result=original.call(drop);NpcCoreCollectionObservation.value("hasPickUpDelay",result);return result;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/huntersandgates/society/commerce/NpcAegisEscrow;collectCore(Lnet/solocraft/entity/HunterEntity;Lnet/minecraft/world/entity/item/ItemEntity;)Z"),require=1,allow=1)
    private static boolean huntersgates$collect(HunterEntity hunter,ItemEntity drop,Operation<Boolean> original){
        NpcCoreCollectionObservation.beforeCollection(hunter,drop);
        boolean result=original.call(hunter,drop);NpcCoreCollectionObservation.value("collectCore",result);
        NpcCoreCollectionObservation.afterCollection(hunter,drop,result);return result;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"),require=1,allow=1)
    private static boolean huntersgates$navigate(PathNavigation navigation,Entity drop,double speed,Operation<Boolean> original){
        boolean result=original.call(navigation,drop,speed);NpcCoreCollectionObservation.value("navigation.moveTo",result);return result;
    }
}
