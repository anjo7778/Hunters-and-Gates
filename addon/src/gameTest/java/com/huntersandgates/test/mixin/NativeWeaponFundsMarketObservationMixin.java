package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeWeaponFundsEvents;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passive native method boundaries; no field write, redirect or cancellation. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.market.HunterMarketManager", remap = false)
public abstract class NativeWeaponFundsMarketObservationMixin {
    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V", at = @At("HEAD"), remap = false, require = 1)
    private static void huntersgates$observeNativeMarketBegin(MinecraftServer server, long cycle, CallbackInfo callback) {
        NativeWeaponFundsEvents.nativeMarketDaily(server, cycle, true);
        com.huntersandgates.test.NativeMarketIncomeObservation.observe(server,cycle,true);
    }

    @Inject(method="runDaily(Lnet/minecraft/server/MinecraftServer;J)V",at=@At(value="INVOKE",target="Lcom/nexshey/huntersociety/market/HunterMarketManager;simulateNpcPurchases(Lnet/minecraft/server/MinecraftServer;Lnet/solocraft/guild/GuildSavedData;Lcom/nexshey/huntersociety/data/HunterSocietySavedData;Lcom/nexshey/huntersociety/data/HunterMarketWorldState;J)V"),remap=false,require=1)
    private static void huntersgates$observeActualIncomeBeforePurchases(MinecraftServer server,long cycle,CallbackInfo callback){
        com.huntersandgates.test.NativeMarketIncomeObservation.purchasesBegin();
    }
    @Inject(method="creditNpcSeller",at=@At("HEAD"),remap=false,require=1)
    private static void huntersgates$observeOriginalSeller(@org.spongepowered.asm.mixin.injection.Coerce Object listing,long amount,
            @org.spongepowered.asm.mixin.injection.Coerce Object society,@org.spongepowered.asm.mixin.injection.Coerce Object guilds,CallbackInfo callback){
        com.huntersandgates.test.NativeMarketIncomeObservation.seller(listing,amount);
    }

    @Inject(method = "runDaily(Lnet/minecraft/server/MinecraftServer;J)V", at = @At("RETURN"), remap = false, require = 1)
    private static void huntersgates$observeNativeMarketEnd(MinecraftServer server, long cycle, CallbackInfo callback) {
        NativeWeaponFundsEvents.nativeMarketDaily(server, cycle, false);
        com.huntersandgates.test.NativeMarketIncomeObservation.observe(server,cycle,false);
    }
}
