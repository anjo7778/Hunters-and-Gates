package com.huntersandgates.client.settings;

import com.huntersandgates.HuntersGates;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Decorate the native tablet's already-authorized world entry, never intercept its packets. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class HunterTabletClient {
    private static final String NATIVE_HUB="com.nexshey.huntersociety.client.HunterSocietyHubScreen";
    private HunterTabletClient(){}
    @SubscribeEvent
    public static void openTablet(ScreenEvent.Opening event){
        var mc=Minecraft.getInstance();
        var next=event.getNewScreen();
        if(mc.player==null||mc.level==null||mc.screen!=null||next==null
                ||!next.getClass().getName().equals(NATIVE_HUB))return;
        event.setNewScreen(new HunterTabletScreen(next));
    }
}
