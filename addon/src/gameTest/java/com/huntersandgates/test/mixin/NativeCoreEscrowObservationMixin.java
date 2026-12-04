package com.huntersandgates.test.mixin;

import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.test.NativeCoreCollectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the genuine NPC test enables this passive, exact original-call observer. */
@Mixin(targets="com.huntersandgates.society.commerce.NpcAegisEscrow",remap=false)
public abstract class NativeCoreEscrowObservationMixin {
    @WrapMethod(method="tick",require=1)
    private static void huntersgates$observeTick(HunterEntity hunter,Operation<Void> original){
        var call=NativeCoreCollectionObservation.begin(hunter);boolean returned=false;
        try{original.call(hunter);returned=true;}
        finally{NativeCoreCollectionObservation.end(call,returned);}
    }
    @WrapMethod(method="collectCore",require=1)
    private static boolean huntersgates$observeCollection(HunterEntity hunter,ItemEntity drop,Operation<Boolean> original){
        var scope=NativeCoreCollectionObservation.enterCollect(hunter,drop);
        try{boolean value=original.call(hunter,drop);NativeCoreCollectionObservation.result("returned",value);return value;}
        finally{NativeCoreCollectionObservation.leave(scope);}
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/huntersandgates/society/commerce/NpcArtifactUse;eligible(Lnet/solocraft/entity/HunterEntity;)Z"),require=1)
    private static boolean huntersgates$eligible(HunterEntity hunter,Operation<Boolean> original){
        boolean value=original.call(hunter);NativeCoreCollectionObservation.result("eligible",value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/equipment/UniqueAegisLedger;discovery()Ljava/util/Optional;"),require=2)
    private static Optional<UniqueAegisLedger.Discovery> huntersgates$discovery(UniqueAegisLedger ledger,
            Operation<Optional<UniqueAegisLedger.Discovery>> original){
        var value=original.call(ledger);NativeCoreCollectionObservation.discovery(value.orElse(null));return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/equipment/UniqueAegisLedger;issued()Z"),require=2)
    private static boolean huntersgates$issued(UniqueAegisLedger ledger,Operation<Boolean> original){
        boolean value=original.call(ledger);NativeCoreCollectionObservation.result("issued",value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/society/SocietyServices;state(Lnet/minecraft/server/MinecraftServer;)Lcom/huntersandgates/society/SocietyServicesState;"),require=2)
    private static SocietyServicesState huntersgates$services(MinecraftServer server,Operation<SocietyServicesState> original){
        var value=original.call(server);NativeCoreCollectionObservation.result("services_present",value!=null);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/society/SocietyServicesState;commerce()Lcom/huntersandgates/society/commerce/CommerceState;"),require=2)
    private static CommerceState huntersgates$commerce(SocietyServicesState services,Operation<CommerceState> original){
        var value=original.call(services);NativeCoreCollectionObservation.commerce(value);return value;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/presence/HunterPresenceManager;profileFor(Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Lnet/minecraft/world/entity/Entity;)Lcom/nexshey/huntersociety/data/SocietyHunterProfile;"),require=1)
    private static SocietyHunterProfile huntersgates$profile(HunterSocietySavedData data,Entity entity,Operation<SocietyHunterProfile> original){
        var value=original.call(data,entity);NativeCoreCollectionObservation.profile(value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lcom/huntersandgates/society/commerce/NpcAegisEscrow;identity(Lnet/minecraft/server/MinecraftServer;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Lcom/huntersandgates/society/commerce/CommerceState$Owner;)Z"),require=2)
    private static boolean huntersgates$identity(MinecraftServer server,HunterSocietySavedData data,CommerceState.Owner owner,Operation<Boolean> original){
        boolean value=original.call(server,data,owner);NativeCoreCollectionObservation.result("identity",value);return value;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Ljava/util/stream/Stream;toList()Ljava/util/List;",ordinal=0),require=1)
    private static List<?> huntersgates$cores(Stream<?> stream,Operation<List<?>> original){
        var value=original.call(stream);NativeCoreCollectionObservation.result("existing_authentic_cores",value.size());return value;
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"),require=1)
    private static List<Entity> huntersgates$query(ServerLevel level,Class<Entity> type,AABB bounds,Predicate<Entity> predicate,Operation<List<Entity>> original){
        var value=original.call(level,type,bounds,predicate);NativeCoreCollectionObservation.query(bounds,value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),require=4)
    private static LivingEntity huntersgates$target(HunterEntity hunter,Operation<LivingEntity> original){
        var value=original.call(hunter);NativeCoreCollectionObservation.target(value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;isAlive()Z"),require=2)
    private static boolean huntersgates$targetAlive(LivingEntity target,Operation<Boolean> original){
        boolean value=original.call(target);NativeCoreCollectionObservation.result("target_alive",value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"),require=2)
    private static double huntersgates$distance(HunterEntity hunter,Entity drop,Operation<Double> original){
        double value=original.call(hunter,drop);NativeCoreCollectionObservation.result("distance_squared",value);return value;
    }
    @WrapOperation(method={"tick","collectCore"},at=@At(value="INVOKE",target="Lnet/solocraft/entity/HunterEntity;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"),require=2)
    private static boolean huntersgates$lineOfSight(HunterEntity hunter,Entity drop,Operation<Boolean> original){
        boolean value=original.call(hunter,drop);NativeCoreCollectionObservation.result("line_of_sight",value);return value;
    }
    @WrapOperation(method="collectCore",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/item/ItemEntity;hasPickUpDelay()Z"),require=1)
    private static boolean huntersgates$pickupDelay(ItemEntity drop,Operation<Boolean> original){
        boolean value=original.call(drop);NativeCoreCollectionObservation.result("pickup_delay",value);return value;
    }
}
