package com.huntersandgates.society.mixin;

import com.huntersandgates.currency.CreditsLedger;
import com.huntersandgates.currency.WorldCredits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.PlayerGuildMembership;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve the actual treasury before the native disband path destroys its owner. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.guild.PlayerGuildMembership", remap = false)
public abstract class GuildDisbandCreditsMixin {
    @Inject(method = "disbandGuild(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/MinecraftServer;)"
            + "Lcom/nexshey/huntersociety/guild/PlayerGuildMembership$ActionResult;",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/guild/GuildSavedData;deleteGuild(Ljava/util/UUID;)Z"),
            cancellable = true, require = 1)
    private static void huntersgates$preserveTreasury(ServerPlayer player, MinecraftServer server,
            CallbackInfoReturnable<PlayerGuildMembership.ActionResult> callback,
            @Share("huntersgates_disband_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player)) return;
        var guild = PlayerGuildMembership.currentGuild(player, GuildSavedData.get(server.overworld()));
        var account = guild == null ? null : HunterSocietySavedData.get(server.overworld()).getGuildEconomyAccount(guild.id);
        long amount = account == null ? 0 : Math.max(0, account.treasury);
        if (amount == 0) return;
        if (!CreditsLedger.validAmount(amount) || guild == null) {
            callback.setReturnValue(PlayerGuildMembership.ActionResult.fail("The guild treasury cannot be paid in Credits; the guild and its funds are preserved.")); return;
        }
        var receipt = new CreditsLedger.Receipt("guild_disband:" + guild.id, player.getUUID(), amount, "Disbanded guild treasury", false);
        if (!WorldCredits.canReceiveNativePayout(player, receipt)) {
            callback.setReturnValue(PlayerGuildMembership.ActionResult.fail("Your Credits account cannot receive this treasury yet. The guild and its funds are preserved.")); return;
        }
        payout.set(receipt);
    }
    @WrapOperation(method = "disbandGuild(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/MinecraftServer;)"
            + "Lcom/nexshey/huntersociety/guild/PlayerGuildMembership$ActionResult;",
            at = @At(value = "INVOKE", target = "Lcom/nexshey/huntersociety/market/PlayerGuildFunds;add(Lnet/minecraft/server/level/ServerPlayer;J)Z"), require = 1)
    private static boolean huntersgates$retainUnexpectedFailure(ServerPlayer player, long amount, Operation<Boolean> original,
            @Share("huntersgates_disband_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player) || amount == 0) return original.call(player, amount);
        var receipt = payout.get();
        if (receipt == null || receipt.amount() != amount) throw new IllegalStateException("Unprepared native guild Credits payout");
        return WorldCredits.receiveNativePayout(player, receipt);
    }
    @Inject(method = "disbandGuild(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/MinecraftServer;)"
            + "Lcom/nexshey/huntersociety/guild/PlayerGuildMembership$ActionResult;", at = @At("RETURN"), cancellable = true, require = 1)
    private static void huntersgates$reportPendingTreasury(ServerPlayer player, MinecraftServer server,
            CallbackInfoReturnable<PlayerGuildMembership.ActionResult> callback,
            @Share("huntersgates_disband_payout") LocalRef<CreditsLedger.Receipt> payout) {
        if (!WorldCredits.usesCredits(player)) return;
        var prepared = payout.get();
        if (prepared == null || !callback.getReturnValue().success()) return;
        var receipt = WorldCredits.data(server).ledger().receipt(prepared.id());
        if (receipt != null && !receipt.paid()) callback.setReturnValue(PlayerGuildMembership.ActionResult.ok(
                "Guild disbanded. Its treasury is retained as a pending Credits payment until your account can receive it."));
    }
}
