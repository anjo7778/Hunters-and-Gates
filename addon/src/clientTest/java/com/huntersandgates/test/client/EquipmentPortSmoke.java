package com.huntersandgates.test.client;

import net.neoforged.fml.ModList;

/** The first current-main port acceptance uses an ordinary shader-free test runtime. */
final class EquipmentPortSmoke {
    private EquipmentPortSmoke(){}
    static boolean requested(){return Boolean.getBoolean("huntersgates.equipmentPortSmoke");}
    static boolean visibleWorldPass(){
        return requested()&&!ModList.get().isLoaded("iris")&&!ModList.get().isLoaded("sodium")
                &&!ModList.get().isLoaded("oculus");
    }
    static void verifyEnvironment(){
        if(!visibleWorldPass()||!ModList.get().isLoaded("epicfight")||!ModList.get().isLoaded("wom")
                ||!ModList.get().isLoaded("hunter_society"))
            throw new IllegalStateException("Expected ordinary full-pack current-main equipment port runtime");
    }
}
