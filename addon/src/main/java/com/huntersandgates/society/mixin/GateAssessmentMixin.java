package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAssessmentService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class GateAssessmentMixin {
    @Inject(method = "buildSnapshot", at = @At("RETURN"))
    private static void hg$publicAssessment(ServerPlayer player, Entity gate, String feedback, CallbackInfoReturnable<CompoundTag> callback) {
        GateAssessmentService.project(player, gate, callback.getReturnValue());
    }
    @Inject(method = "confirmActiveEntry", at = @At("RETURN"))
    private static void hg$fieldConfirmation(ServerPlayer player, Entity gate, GuildSavedData guilds, long now, CallbackInfo callback) {
        GateAssessmentService.confirmedEntry(player, gate);
    }
}
