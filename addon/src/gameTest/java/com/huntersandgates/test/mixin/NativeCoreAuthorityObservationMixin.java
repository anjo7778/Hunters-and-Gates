package com.huntersandgates.test.mixin;

import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.test.NativeCoreCollectionObservation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Records actual authority returns; it never calls an authority check twice. */
@Mixin(targets="com.huntersandgates.equipment.NativeAegisDiscovery",remap=false)
public abstract class NativeCoreAuthorityObservationMixin {
    @WrapMethod(method="npcParty",require=1)
    private static NativeAegisDiscovery.NpcParty huntersgates$party(HunterEntity body,UUID instance,
            Operation<NativeAegisDiscovery.NpcParty> original){
        var value=original.call(body,instance);NativeCoreCollectionObservation.party("party",value);return value;
    }
    @WrapMethod(method="sessionParty",require=1)
    private static NativeAegisDiscovery.NpcParty huntersgates$session(HunterEntity body,UUID instance,
            Operation<NativeAegisDiscovery.NpcParty> original){
        var value=original.call(body,instance);NativeCoreCollectionObservation.party("session_party",value);return value;
    }
    @WrapMethod(method="npcCoreOwner",require=1)
    private static UUID huntersgates$owner(HunterEntity body,ItemEntity drop,Operation<UUID> original){
        var scope=NativeCoreCollectionObservation.enterOwner(body,drop);
        try{var value=original.call(body,drop);NativeCoreCollectionObservation.owner(value);return value;}
        finally{NativeCoreCollectionObservation.leave(scope);}
    }
    @WrapOperation(method={"npcCoreOwner","sessionParty"},at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;getEntity(Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"),require=2)
    private static Entity huntersgates$loaded(ServerLevel level,UUID id,Operation<Entity> original){
        var value=original.call(level,id);NativeCoreCollectionObservation.loaded(id,value);return value;
    }
}
