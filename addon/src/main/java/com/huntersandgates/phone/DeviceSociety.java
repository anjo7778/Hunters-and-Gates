package com.huntersandgates.phone;

import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Optional native Society link; called only after the mod is loaded. */
final class DeviceSociety {
    private DeviceSociety(){}
    static String scan(ServerPlayer viewer,LivingEntity target){
        var services=SocietyServices.state(viewer.server);
        if(services==null)return "Hunter scanner · Registration service unavailable.";
        UUID id;
        if(target instanceof ServerPlayer player)id=player.getUUID();
        else if(target instanceof HunterEntity hunter&&HunterPresenceManager.isSocietyCombatant(hunter)){
            var profile=HunterPresenceManager.profileFor(SocietyServices.nativeData(viewer.server),hunter);
            if(profile==null)return "Hunter scanner · No readable public registration.";
            id=profile.hunterId;
        }else return "Hunter scanner · No readable public registration.";
        var r=services.civic().registration(id);
        if(r==null)return "Hunter scanner · No readable public registration.";
        return DeviceReadings.disclosedRegistration(r.name(),r.rank(),r.status().name(),r.concealed())
                .map(record->"Hunter scanner · "+PhoneInbox.clean(record.name(),64)+" · Registered "+record.rank()
                        +" ("+record.status()+") · actual strength unmeasured")
                .orElse("Hunter scanner · No readable public registration.");
    }
}
