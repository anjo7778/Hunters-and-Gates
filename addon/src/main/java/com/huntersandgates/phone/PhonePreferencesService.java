package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** This service modifies only the authenticated player's saved preferences, not native authority. */
public final class PhonePreferencesService {
    private record Lease(UUID owner,UUID token,long tick,PhonePreferences.Settings settings){}
    private static final WeakHashMap<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private PhonePreferencesService(){}
    static Optional<PhonePreferences.Settings> read(ServerPlayer actor){
        var history=PhoneProfiles.read(actor);
        int mask=actor.hasData(PhoneProfiles.PREFERENCES)?actor.getData(PhoneProfiles.PREFERENCES):PhonePreferences.DEFAULT_MASK;
        if(history.isEmpty()||!PhonePreferences.valid(mask))return Optional.empty();
        return Optional.of(new PhonePreferences.Settings(history.get().alerts(),mask));
    }
    static boolean sharesMana(ServerPlayer actor){return read(actor).map(PhonePreferences.Settings::sharesMana).orElse(false);}
    private static boolean held(ServerPlayer actor){
        return actor.isAlive()&&!actor.isRemoved()&&!actor.isSpectator()
                &&(SmartphoneItem.ownedBy(actor.getMainHandItem(),actor)||SmartphoneItem.ownedBy(actor.getOffhandItem(),actor));
    }
    public static PhonePreferences.View open(ServerPlayer actor){
        CountryServer.requireThread(actor.server);LEASES.remove(actor);
        if(!held(actor))return PhonePreferences.unavailable("Hold your own smartphone.");
        return snapshot(actor,"Notification choices affect popups only. Mana disclosure is independent.");
    }
    private static PhonePreferences.View snapshot(ServerPlayer actor,String message){
        var current=read(actor);
        if(current.isEmpty())return PhonePreferences.unavailable("Saved preferences unreadable; preserved without resetting.");
        UUID token=UUID.randomUUID();
        LEASES.put(actor,new Lease(actor.getUUID(),token,actor.server.overworld().getGameTime(),current.get()));
        return new PhonePreferences.View(true,current.get(),token,message);
    }
    public static PhoneNetwork.PreferencesReply apply(ServerPlayer actor,PhoneNetwork.PreferencesRequest request){
        CountryServer.requireThread(actor.server);
        var lease=LEASES.get(actor);
        if(lease==null||!lease.token().equals(request.token()))return denied(request,"Preference quote expired or already used.");
        LEASES.remove(actor);
        if(!held(actor)||!PhonePreferences.valid(request.mask()))return denied(request,"Hold your own smartphone and reopen settings.");
        var current=read(actor);
        if(current.isEmpty()||!PhonePreferences.sameLease(lease.owner(),actor.getUUID(),lease.token(),request.token(),lease.tick(),
                actor.server.overworld().getGameTime(),lease.settings(),current.get()))
            return denied(request,"Saved preferences changed or are unreadable. Reopen the phone.");
        var history=PhoneProfiles.read(actor).orElseThrow();
        PhoneProfiles.save(actor,history.withAlerts(request.master()));
        actor.setData(PhoneProfiles.PREFERENCES,request.mask());
        return new PhoneNetwork.PreferencesReply(request.token(),snapshot(actor,"Saved. Messages and world records are retained when notifications are disabled."));
    }
    private static PhoneNetwork.PreferencesReply denied(PhoneNetwork.PreferencesRequest request,String message){
        return new PhoneNetwork.PreferencesReply(request.token(),PhonePreferences.unavailable(message));
    }
}
