package com.huntersandgates.society.mixin;

import com.huntersandgates.currency.WorldCredits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A pre-feature permit may have spent private Gold. Its unresolved refund is never guessed into Credits. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class GatePermitCreditsMixin {
    @Inject(method = "beginRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;"
            + "Lnet/solocraft/guild/GuildData;Ljava/util/List;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;J)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$doNotReplaceRefund(ServerPlayer player, Entity gate, GuildData guild,
            List<GuildHunter> helpers, String partyType, GuildSavedData guilds, long cost, CallbackInfo callback) {
        if (huntersgates$pendingRefund(player)) callback.cancel();
    }
    @Inject(method = "beginIndependentRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;"
            + "Ljava/util/List;Lnet/solocraft/guild/GuildSavedData;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$doNotEraseRefund(ServerPlayer player, Entity gate, List<SocietyHunterProfile> helpers,
            GuildSavedData guilds, CallbackInfo callback) {
        if (huntersgates$pendingRefund(player)) callback.cancel();
    }
    @Unique private static boolean huntersgates$pendingRefund(ServerPlayer player) {
        if (player == null || !WorldCredits.usesCredits(player)) return false;
        var tag = player.getPersistentData();
        if (!tag.getBoolean("hs_active_gate_permit_refund_pending") || tag.getLong("hs_active_gate_permit_cost") <= 0) return false;
        player.displayClientMessage(Component.literal(WorldCredits.UNIT.equals(tag.getString(WorldCredits.PERMIT_UNIT_TAG))
                ? "Settle your existing Credits permit refund before starting another entry. The pending payment is preserved."
                : "This legacy permit refund needs explicit currency migration. Its recorded payment is preserved."), true);
        return true;
    }
    @WrapOperation(method = "beginRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;"
            + "Lnet/solocraft/guild/GuildData;Ljava/util/List;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;J)V",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/market/PlayerGuildFunds;spend(Lnet/minecraft/server/level/ServerPlayer;J)Z"), require = 1)
    private static boolean huntersgates$recordPermitUnit(ServerPlayer player, long amount, Operation<Boolean> original) {
        boolean paid = original.call(player, amount);
        if (paid && amount > 0 && WorldCredits.usesCredits(player))
            player.getPersistentData().putString(WorldCredits.PERMIT_UNIT_TAG, WorldCredits.UNIT);
        return paid;
    }
    @Inject(method = "settlePendingSoloPermit(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/nbt/CompoundTag;Z)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$preserveLegacyRefund(ServerPlayer player, CompoundTag tag, boolean committed,
            CallbackInfoReturnable<Boolean> callback) {
        if (WorldCredits.usesCredits(player) && !committed && tag != null && tag.getBoolean("hs_active_gate_permit_refund_pending")
                && tag.getLong("hs_active_gate_permit_cost") > 0
                && !WorldCredits.UNIT.equals(tag.getString(WorldCredits.PERMIT_UNIT_TAG))) callback.setReturnValue(false);
    }
    @Inject(method = "finalizePendingSoloPermit(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("RETURN"), require = 1)
    private static void huntersgates$clearSettledMarker(CompoundTag tag, CallbackInfo callback) {
        // Legacy permits do not have our marker; this hook is otherwise inert in native mode.
        if (tag != null && WorldCredits.UNIT.equals(tag.getString(WorldCredits.PERMIT_UNIT_TAG))
                && !tag.getBoolean("hs_active_gate_permit_refund_pending")) tag.remove(WorldCredits.PERMIT_UNIT_TAG);
    }
}
