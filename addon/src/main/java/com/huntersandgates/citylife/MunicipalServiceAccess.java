package com.huntersandgates.citylife;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import net.minecraft.server.MinecraftServer;

/** Admission for equipment and treatment under the explicit full-services
 * policy. Property access and hand-operated emergency repair keep their own
 * contracts. This class never grants capacity or forces native chunks. */
public final class MunicipalServiceAccess {
    private MunicipalServiceAccess(){}
    public static String unavailable(MinecraftServer server,String facility,boolean power,boolean water){
        var f=InfrastructureServer.facility(server.overworld(),facility).orElse(null);
        if(f==null||!f.municipalServices())return "";
        if(power){
            var reading=MunicipalPowerService.reading(server,facility);
            if(!reading.available())return "Electrical service unavailable: "+reading.status().message();
        }
        if(water){
            var reading=MunicipalWaterService.reading(server,facility);
            if(!reading.available())return "Water service unavailable: "+reading.status().message();
        }
        return "";
    }
    public static boolean available(MinecraftServer server,String facility,boolean power,boolean water){
        return unavailable(server,facility,power,water).isEmpty();
    }
}
