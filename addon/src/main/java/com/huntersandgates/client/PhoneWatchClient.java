package com.huntersandgates.client;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.phone.PhoneItems;
import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.WatchVitals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Compact opt-in display. Drop the watch or disconnect and it disappears; stale readings expire. */
@EventBusSubscriber(modid=HuntersGates.ID,value=Dist.CLIENT)
public final class PhoneWatchClient {
    private static WatchVitals vitals=WatchVitals.off();
    private static long received;
    private PhoneWatchClient(){}
    static void receive(PhoneNetwork.WatchUpdate update){vitals=update.vitals();received=System.nanoTime();}
    static void clear(){vitals=WatchVitals.off();received=0;}
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(!vitals.enabled()||System.nanoTime()-received>3_000_000_000L||mc.player==null||mc.level==null
                ||!mc.player.isAlive()||mc.player.isSpectator()||mc.screen!=null||mc.options.hideGui)return;
        boolean carried=false;
        var inv=mc.player.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(PhoneItems.SMARTWATCH.get())){carried=true;break;}
        if(!carried)return;
        var g=event.getGuiGraphics();
        int x=8,y=8,w=116,h=vitals.mana()<0?37:49;
        if(g.guiWidth()<w+16||g.guiHeight()<h+16)return;
        g.fill(x,y,x+w,y+h,0xc80b1524);g.fill(x,y,x+2,y+h,0xff77d9e9);
        g.drawString(mc.font,"H&G / WATCH",x+7,y+4,0xffdceeff,false);
        bar(g,mc,"HP",vitals.health(),100,x+7,y+15,0xff62ca91);
        bar(g,mc,"FOOD",vitals.food(),20,x+7,y+26,0xffe2b365);
        if(vitals.mana()>=0)bar(g,mc,"MP",vitals.mana(),100,x+7,y+37,0xff75bcea);
    }
    private static void bar(GuiGraphics g,Minecraft mc,String label,int value,int maximum,int x,int y,int color){
        g.drawString(mc.font,label,x,y,0xffa8bdd5,false);
        int start=x+31,width=43;
        g.fill(start,y+2,start+width,y+7,0xff273949);
        int filled=value*width/maximum;
        if(filled>0)g.fill(start,y+2,start+filled,y+7,color);
        String amount=maximum==20?value+"/20":value+"%";
        g.drawString(mc.font,amount,x+78,y,0xffe5f1ff,false);
    }
}
