package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native identity maintenance cannot erase the pair owned by an active arena bout. */
@Mixin(Mob.class)
public abstract class TournamentHunterTargetMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void huntersgates$retainSanctionedTarget(LivingEntity target, CallbackInfo callback) {
        if (target == null && (Object) this instanceof HunterEntity hunter
                && TournamentService.opponents(hunter, hunter.getTarget())) callback.cancel();
    }
}
