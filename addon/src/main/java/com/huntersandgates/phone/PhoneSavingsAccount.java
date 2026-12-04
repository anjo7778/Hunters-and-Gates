package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.util.OptionalLong;
import net.minecraft.server.level.ServerPlayer;

/** Principal is stored on the same player save as the native wallet; it is never an accepted spending balance. */
final class PhoneSavingsAccount {
    private PhoneSavingsAccount(){}
    static OptionalLong read(ServerPlayer player){
        return PhoneSavings.read(player.getUUID(),player.hasData(PhoneProfiles.SAVINGS)?player.getData(PhoneProfiles.SAVINGS):null);
    }
    static boolean move(ServerPlayer player,boolean deposit,long amount){
        CountryServer.requireThread(player.server);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator()||amount<=0)return false;
        var saved=read(player);if(saved.isEmpty())return false;
        long principal=saved.getAsLong(),wallet=PlayerGuildFunds.balance(player);
        long limit=deposit?PhoneSavings.depositLimit(wallet,principal):PhoneSavings.withdrawLimit(wallet,principal);
        if(amount>limit)return false;
        String next=PhoneSavings.encode(player.getUUID(),deposit?principal+amount:principal-amount);
        // Only the existing native wallet API moves gold. Preflight the entire reserved account before mutation.
        if(!(deposit?PlayerGuildFunds.spend(player,amount):PlayerGuildFunds.add(player,amount)))return false;
        player.setData(PhoneProfiles.SAVINGS,next);
        return true;
    }
}
