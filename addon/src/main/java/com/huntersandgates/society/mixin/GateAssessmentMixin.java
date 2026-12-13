package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAssessmentService;
import com.huntersandgates.society.gate.ContextualSolo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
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
    // SLHS 1.0.11 handleAction has three SoloAssessment reads. Only
    // the second belongs to "solo". Never modify start_player_party,
    // solo_permit, buildSnapshot, player ratings or the assessment record.
    @ModifyExpressionValue(method="handleAction",at=@At(value="FIELD",ordinal=1,
            target="Lcom/nexshey/huntersociety/gate/GateEntryManager$SoloAssessment;allowed:Z"),
            require=1,allow=1,remap=false)
    private static boolean hg$requestedSolo(boolean nativeAllowed,ServerPlayer p,String key,String action,
            @Local(index=4) Entity originalGate) {
        return nativeAllowed||ContextualSolo.consider(p,key,action,originalGate);
    }

    @Inject(method = "buildSnapshot", at = @At("RETURN"))
    private static void hg$publicAssessment(ServerPlayer player, Entity gate, String feedback, CallbackInfoReturnable<CompoundTag> callback) {
        GateAssessmentService.project(player, gate, callback.getReturnValue());
    }
    @Inject(method = "confirmActiveEntry", at = @At("RETURN"))
    private static void hg$fieldConfirmation(ServerPlayer player, Entity gate, GuildSavedData guilds, long now, CallbackInfo callback) {
        GateAssessmentService.confirmedEntry(player, gate);
    }
}
