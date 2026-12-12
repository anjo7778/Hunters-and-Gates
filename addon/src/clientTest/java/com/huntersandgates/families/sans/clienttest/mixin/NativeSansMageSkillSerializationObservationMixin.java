package com.huntersandgates.families.sans.clienttest.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only: read the original common cleanup HEAD/RETURN. Never call,
 * cancel, redirect, schedule or change a native skill/resource/argument. */
@Mixin(value=net.solocraft.util.MageSpellProgression.class,remap=false)
public abstract class NativeSansMageSkillSerializationObservationMixin {
    private static void observe(Entity e,boolean before){
        if(Boolean.getBoolean("huntersgates.sansRangedClient")&&e instanceof ServerPlayer p){
            com.huntersandgates.test.client.SansRangedClientProof.observeOriginalClassSerializer(p,before,"removeInvalidMageSkills");
            com.huntersandgates.test.client.SansLevitationClientProof.observeOriginalClassSerializer(p,before,"removeInvalidMageSkills");
        }
    }
    @Inject(method="removeInvalidMageSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgatesTest$before(Entity e,CallbackInfo ci){observe(e,true);}
    @Inject(method="removeInvalidMageSkills(Lnet/minecraft/world/entity/Entity;)V",at=@At("RETURN"),remap=false,require=1)
    private static void huntersgatesTest$after(Entity e,CallbackInfo ci){observe(e,false);}
}
