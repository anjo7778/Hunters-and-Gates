package com.huntersandgates.monarch.god.mixin;

import com.huntersandgates.monarch.god.NativeGodCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned slrdungeons 0.34.1 combat compatibility only. MonarchIdentity,
 * incoming player damage, Divine Blade and altar ownership are untouched. */
@Pseudo
@Mixin(targets="fr.saruki.slrdungeons.progress.GodDominion",remap=false)
abstract class NativeGodDominionMixin {
    @WrapOperation(method="refuses",at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/progress/MonarchIdentity;complete(Lnet/minecraft/server/level/ServerPlayer;)Z",remap=false),
            require=1,allow=1,remap=false)
    private static boolean huntersgates$admitEarnedOriginalHit(ServerPlayer owner,Operation<Boolean> original,
            DungeonMobEntity target,DamageSource source) {
        return original.call(owner)||source.getEntity()==owner&&NativeGodCombat.permitsWard(target,source);
    }

    @Inject(method="factor(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/damagesource/DamageSource;FZZZ)F",
            at=@At(value="INVOKE",target="Lfr/saruki/slrdungeons/progress/GodDominion;refusalKey(Lfr/saruki/slrdungeons/entity/mob/DungeonMobEntity;Lnet/minecraft/world/damagesource/DamageSource;ZZZ)Lfr/saruki/slrdungeons/progress/GodDominion$DivineKey;",remap=false),
            cancellable=true,require=1,allow=1,remap=false)
    private static void huntersgates$preserveOriginalWardResistance(DungeonMobEntity target,DamageSource source,float damage,
            boolean inDungeon,boolean nativeComplete,boolean altarOpen,CallbackInfoReturnable<Float> result,
            @Local(index=8) float warded) {
        // Pinned factor local 8 is the amount after exactly one native
        // wardAfterArmour multiplication, before its percentage-floor switch.
        if(!nativeComplete&&!altarOpen&&!GodDominion.wieldsDivineBlade(source)
                &&NativeGodCombat.preserveNativeWard(target,source,damage,warded))result.setReturnValue(warded);
    }
}
