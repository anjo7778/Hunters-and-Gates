package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.currency.WorldCredits;
import java.util.OptionalLong;
import net.minecraft.server.level.ServerPlayer;

/** Principal retains its existing owner and player-save representation; it is never an accepted spending balance. */
final class PhoneSavingsAccount {
    private PhoneSavingsAccount(){}
    static OptionalLong read(ServerPlayer player){
        return PhoneSavings.read(player.getUUID(),player.hasData(PhoneProfiles.SAVINGS)?player.getData(PhoneProfiles.SAVINGS):null);
    }
    static boolean move(ServerPlayer player,boolean deposit,long amount){
        CountryServer.requireThread(player.server);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||amount<=0||!WorldCredits.available(player))return false;
        var saved=read(player);if(saved.isEmpty())return false;
        long principal=saved.getAsLong(),wallet=WorldCredits.balance(player);
        long limit=deposit?PhoneSavings.depositLimit(wallet,principal):PhoneSavings.withdrawLimit(wallet,principal);
        if(amount>limit)return false;
        String next=PhoneSavings.encode(player.getUUID(),deposit?principal+amount:principal-amount);
        // Only the saved public currency authority moves funds. Preflight the entire reserved account before mutation.
        if(!(deposit?WorldCredits.spend(player,amount):WorldCredits.add(player,amount)))return false;
        player.setData(PhoneProfiles.SAVINGS,next);
        return true;
    }
}
