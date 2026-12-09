package com.huntersandgates.society.mixin;

import com.huntersandgates.citylife.HunterCityTravel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.nexshey.huntersociety.presence.HunterPresenceManager",remap=false)
public abstract class CityHunterPresenceMixin {
    @Inject(method="spawnAtAnchor",at=@At("HEAD"),cancellable=true)
    private static void hg$oneTransitView(ServerLevel level,SocietyHunterProfile profile,long now,CallbackInfoReturnable<HunterEntity> callback){
        if(com.huntersandgates.society.NativeSocietyMonarchAccess.soloHeld(profile)||!HunterCityTravel.allowNativeSpawn(level,profile))callback.setReturnValue(null);
    }
    @ModifyExpressionValue(method="spawnAtAnchor",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"))
    private static Entity hg$preserveViewIdentity(Entity created,@Local(argsOnly=true) ServerLevel level,@Local(argsOnly=true) SocietyHunterProfile profile){
        HunterCityTravel.createdNativeView(level,profile,created);return created;
    }
}
