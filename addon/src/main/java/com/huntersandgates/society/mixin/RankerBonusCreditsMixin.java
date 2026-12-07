package com.huntersandgates.society.mixin;

import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A full or unavailable Credits account must not consume a native signing-bonus offer. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.ranker.RankerCareerManager", remap = false)
public abstract class RankerBonusCreditsMixin {
    @Inject(method = "acceptOffer(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/guild/PlayerGuildMembership;acceptInvitation("
                    + "Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildData;Lnet/minecraft/server/MinecraftServer;)"
                    + "Lcom/nexshey/huntersociety/guild/PlayerGuildMembership$ActionResult;"), cancellable = true, require = 1)
    private static void huntersgates$preserveOffer(ServerPlayer player, String selector, CallbackInfoReturnable<String> callback,
            @Share("huntersgates_ranker_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player)) return;
        var profile = HunterSocietySavedData.get(player.server.overworld()).getPlayerProfile(player.getUUID());
        var offer = profile == null ? null : profile.findRankerOffer(selector);
        if (offer == null || offer.id == null || !CreditsLedger.validAmount(offer.signingBonus)) {
            callback.setReturnValue("The signing-bonus amount cannot be settled in Credits; the offer is preserved."); return;
        }
        if (offer.signingBonus == 0) return;
        var receipt = new CreditsLedger.Receipt("ranker_bonus:" + offer.id, player.getUUID(), offer.signingBonus, "Native ranker signing bonus", false);
        if (!WorldCredits.canReceiveNativePayout(player, receipt)) {
            callback.setReturnValue("Your Credits account cannot receive this signing bonus yet. The offer remains available."); return;
        }
        payout.set(receipt);
    }
    @WrapOperation(method = "acceptOffer(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/market/PlayerGuildFunds;add(Lnet/minecraft/server/level/ServerPlayer;J)Z"), require = 1)
    private static boolean huntersgates$retainUnexpectedFailure(ServerPlayer player, long amount, Operation<Boolean> original,
            @Share("huntersgates_ranker_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player) || amount == 0) return original.call(player, amount);
        var receipt = payout.get();
        if (receipt == null || receipt.amount() != amount) throw new IllegalStateException("Unprepared native ranker Credits payout");
        return WorldCredits.receiveNativePayout(player, receipt);
    }
    @Inject(method = "acceptOffer(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("RETURN"), cancellable = true, require = 1)
    private static void huntersgates$reportPendingBonus(ServerPlayer player, String selector, CallbackInfoReturnable<String> callback,
            @Share("huntersgates_ranker_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player)) return;
        var prepared = payout.get();
        if (prepared == null) return;
        var receipt = WorldCredits.data(player.server).ledger().receipt(prepared.id());
        if (receipt != null && !receipt.paid()) callback.setReturnValue(
                "Guild recruitment completed. Your signing bonus is retained as a pending Credits payment until your account can receive it.");
    }
}
