package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.entity.HunterEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.presence.HunterPresenceManager", remap = false)
public abstract class HunterLifePresenceMixin {
    @Inject(method = "syncIdentity(Lcom/nexshey/huntersociety/data/SocietyHunterProfile;Lnet/solocraft/entity/HunterEntity;J)V",
            at = @At("RETURN"), require = 1)
    private static void hg$restoreNativeCompanion(SocietyHunterProfile profile, HunterEntity hunter, long now, CallbackInfo ci) {
        HunterLifeBridge.restorePresence(profile, hunter);
    }
    @Inject(method = "discardManaged(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/entity/HunterEntity;)V",
            at = @At("HEAD"), require = 1)
    private static void hg$archiveNativeCompanion(ServerLevel level, HunterEntity hunter, CallbackInfo ci) {
        HunterLifeBridge.archivePresence(hunter);
    }
    @WrapOperation(method = "spawnAtAnchor(Lnet/minecraft/server/level/ServerLevel;Lcom/nexshey/huntersociety/data/SocietyHunterProfile;J)Lnet/solocraft/entity/HunterEntity;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            require = 1, allow = 1)
    private static boolean hg$keepNativeRescueIdentity(ServerLevel level, Entity entity, Operation<Boolean> original) {
        if (!(entity instanceof HunterEntity hunter)) return original.call(level, entity);
        var admission = HunterLifeBridge.preparePresenceJoin(hunter);
        if (admission == null) return false;
        boolean joined = original.call(level, entity);
        return joined && HunterLifeBridge.presenceJoined(hunter, admission);
    }
}
