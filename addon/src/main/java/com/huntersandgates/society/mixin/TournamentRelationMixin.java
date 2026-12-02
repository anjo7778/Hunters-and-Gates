package com.huntersandgates.society.mixin;

import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.combat.HunterCombatRelationManager.DamageDecision;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.combat.HunterCombatRelationManager", remap = false)
public abstract class TournamentRelationMixin {
    @Inject(method = "handlePlayerDamageAttempt", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$consented(ServerPlayer player, HunterEntity hunter, DamageSource source, float amount, CallbackInfoReturnable<DamageDecision> callback) {
        if (TournamentService.opponents(player, hunter)) callback.setReturnValue(DamageDecision.ALLOW);
    }
    @Inject(method = "isGameplayAlly", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$activeRival(ServerPlayer player, HunterEntity hunter, CallbackInfoReturnable<Boolean> callback) {
        if (TournamentService.opponents(player, hunter)) callback.setReturnValue(false);
    }
    @Inject(method = "recordAuthorizedDamage", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$noAssault(ServerPlayer player, HunterEntity hunter, float damage, boolean summon, CallbackInfo callback) {
        if (TournamentService.opponents(player, hunter)) callback.cancel();
    }
}
