package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NpcNativeSpawnProvenanceObservation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Each pinned native onExecute has exactly one original insertion call. */
@Pseudo
@Mixin(targets={
        "fr.saruki.slrdungeons.combat.ability.common.SummonAbility",
        "fr.saruki.slrdungeons.combat.ability.common.RallyAbility"
},remap=false)
abstract class NpcNativeAbilitySpawnObservationMixin {
    @WrapOperation(
            method="onExecute(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/entity/LivingEntity;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z",remap=false),
            require=1,expect=1,allow=1,remap=false)
    private boolean huntersgates$observeOriginalNativeInsertion(ServerLevel level,Entity child,Operation<Boolean> original,
            @Local(argsOnly=true,ordinal=0) DungeonMobEntity caster) throws Throwable {
        var attempt=NpcNativeSpawnProvenanceObservation.begin(((Object)this).getClass().getName(),level,caster,child);
        try{
            boolean inserted=original.call(level,child);
            NpcNativeSpawnProvenanceObservation.returned(attempt,inserted);
            return inserted;
        }catch(Throwable originalFailure){
            NpcNativeSpawnProvenanceObservation.threw(attempt,originalFailure);
            throw originalFailure;
        }
    }
}
