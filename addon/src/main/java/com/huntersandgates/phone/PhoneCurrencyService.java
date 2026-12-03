package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** Optional exact-version, read-only LC 1.21.1 API adapter. No compile-time
 * external types or calls to payment, withdrawal, mint, or deposit methods.
 * LC may include configured player money holders; this is not an ATM balance. */
public final class PhoneCurrencyService {
    private static final String MOD="lightmanscurrency";
    private static final String API="io.github.lightman314.lightmanscurrency.api.money.";
    private PhoneCurrencyService(){}
    public static PhoneCurrency.View snapshot(ServerPlayer player){
        CountryServer.requireThread(player.server);
        var container=ModList.get().getModContainerById(MOD);
        if(container.isEmpty())return PhoneCurrency.unavailable(PhoneCurrency.Status.NOT_INSTALLED);
        if(!PhoneCurrency.CANDIDATE_VERSION.equals(container.get().getModInfo().getVersion().toString()))
            return PhoneCurrency.unavailable(PhoneCurrency.Status.UNSUPPORTED_VERSION);
        if(!player.isAlive()||player.isRemoved()||player.isSpectator())
            return PhoneCurrency.unavailable(PhoneCurrency.Status.UNAVAILABLE);
        try{
            // Exact upstream LC-1.21.1 public API at 4d9579a57.
            // Resolve declarations from public interfaces, not runtime implementation classes.
            var loader=PhoneCurrencyService.class.getClassLoader();
            Class<?> api=Class.forName(API+"MoneyAPI",true,loader);
            Class<?> viewer=Class.forName(API+"value.holder.IMoneyViewer",true,loader);
            Class<?> view=Class.forName(API+"value.MoneyView",true,loader);
            Class<?> value=Class.forName(API+"value.MoneyValue",true,loader);
            Object instance=api.getMethod("getApi").invoke(null);
            Object holder=api.getMethod("GetPlayersMoneyHandler",Player.class).invoke(instance,player);
            Object money=viewer.getMethod("getStoredMoney").invoke(holder);
            Object raw=view.getMethod("allValues").invoke(money);
            if(!(raw instanceof List<?> list))return PhoneCurrency.unavailable(PhoneCurrency.Status.UNAVAILABLE);
            // Never add different currencies together, even if their core
            // units happen to use the same denomination.
            var id=value.getMethod("getUniqueName");var amount=value.getMethod("getCoreValue");
            var result=new ArrayList<PhoneCurrency.Holding>();
            var names=new HashSet<String>();
            boolean partial=list.size()>64;
            for(var entry:list.stream().limit(64).toList()){
                if(!value.isInstance(entry)){partial=true;continue;}
                Object key=id.invoke(entry),number=amount.invoke(entry);
                if(!(key instanceof String type)||!(number instanceof Long units)
                        ||type.isBlank()||type.length()>PhoneCurrency.MAX_TYPE||!type.equals(PhoneInbox.clean(type,PhoneCurrency.MAX_TYPE))
                        ||units<1||!names.add(type)){partial=true;continue;}
                result.add(new PhoneCurrency.Holding(type,units));
            }
            result.sort(Comparator.comparing(PhoneCurrency.Holding::type));
            partial|=result.size()>PhoneCurrency.MAX_HOLDINGS;
            return new PhoneCurrency.View(PhoneCurrency.Status.READ_ONLY,
                    result.stream().limit(PhoneCurrency.MAX_HOLDINGS).toList(),partial);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException incompatible){
            // Failure is explicitly unavailable, never a fabricated zero balance.
            return PhoneCurrency.unavailable(PhoneCurrency.Status.UNAVAILABLE);
        }
    }
}
