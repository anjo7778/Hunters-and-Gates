package com.huntersandgates.test.client;

import java.util.Map;
import net.neoforged.fml.ModList;

/** Isolated current-main equipment acceptance, never the all-family gameplay run. */
final class EquipmentPortSmoke {
    private static final ShaderSmokeEnvironment ENV=new ShaderSmokeEnvironment();
    private static final String MODE=System.getProperty("huntersgates.shaderSmokeMode","baseline");
    private EquipmentPortSmoke(){}
    static boolean requested(){return Boolean.getBoolean("huntersgates.equipmentPortSmoke");}
    static boolean visibleWorldPass(){
        if(!requested())return false;
        if(MODE.equals("baseline"))return !ModList.get().isLoaded("iris")&&!ModList.get().isLoaded("sodium")&&!ModList.get().isLoaded("oculus");
        return ShaderSmokeEnvironment.visibleWorldPass();
    }
    static void verifyEnvironment(String stage){
        if(!requested()||!ModList.get().isLoaded("epicfight")||!ModList.get().isLoaded("wom")
                ||!ModList.get().isLoaded("hunter_society"))
            throw new IllegalStateException("Expected full-pack current-main equipment runtime");
        ENV.sample(stage);
    }
    static void sampleFrame(String name){if(requested()&&!MODE.equals("baseline"))ENV.sampleFrame(name);}
    static Map<String,Object> environment(){return ENV.environment();}
    static Map<String,Map<String,Object>> checkpoints(){return ENV.checkpoints();}
}
