package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneNetwork;
import com.huntersandgates.phone.PhonePreferences;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Owner-only preferences editor; every change is explicit and confirmed by the server. */
final class PhonePreferencesScreen extends Screen {
    private final PhoneScreen parent;
    private PhonePreferences.View view;
    private boolean master,pending;
    private int mask,left,top,frameWidth,frameHeight,step;
    private Button masterButton,services,messages,gates,share,apply,back;
    private boolean compact;
    PhonePreferencesScreen(PhoneScreen parent,PhonePreferences.View view){
        super(Component.literal("Phone preferences"));this.parent=parent;this.view=view;adopt();
    }
    private void adopt(){master=view.settings().master();mask=view.settings().mask();}
    @Override protected void init(){
        frameWidth=Math.max(1,Math.min(310,width-12));frameHeight=Math.max(1,Math.min(230,height-8));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        step=frameHeight<190?20:23;compact=frameWidth<180||frameHeight<152;
        int bw=Math.max(1,(frameWidth-24)/2),bottom=top+frameHeight-24;
        back=addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose())
                .bounds(left+12+bw,bottom,bw,20).build());
        if(compact)return;
        masterButton=addRenderableWidget(Button.builder(Component.literal("Alerts"),b->{master=!master;update();})
                .bounds(left+8,top+22,frameWidth-16,step-2).build());
        services=choice("Service / guild updates",PhonePreferences.SERVICES,1);
        messages=choice("Private messages",PhonePreferences.MESSAGES,2);
        gates=choice("Public gate crises",PhonePreferences.GATES,3);
        share=choice("Share coarse mana reading",PhonePreferences.SHARE_MANA,4);
        apply=addRenderableWidget(Button.builder(Component.literal("Apply"),b->apply()).bounds(left+8,bottom,bw,20).build());
        update();
    }
    private Button choice(String label,int bit,int index){
        return addRenderableWidget(Button.builder(Component.literal(label),b->{mask^=bit;update();})
                .bounds(left+8,top+22+index*step,frameWidth-16,step-2).build());
    }
    private String flag(int bit){return (mask&bit)!=0?"ON":"OFF";}
    private void update(){
        if(compact)return;
        boolean editable=view.available()&&view.token()!=null&&!pending;
        masterButton.setMessage(Component.literal("Master alerts · "+(master?"ON":"OFF")));
        services.setMessage(Component.literal("Service / guild updates · "+flag(PhonePreferences.SERVICES)));
        messages.setMessage(Component.literal("Private messages · "+flag(PhonePreferences.MESSAGES)));
        gates.setMessage(Component.literal("Public gate crises · "+flag(PhonePreferences.GATES)));
        share.setMessage(Component.literal("Share coarse mana reading · "+flag(PhonePreferences.SHARE_MANA)));
        masterButton.active=services.active=messages.active=gates.active=share.active=editable;
        apply.active=editable&&(master!=view.settings().master()||mask!=view.settings().mask());
        back.active=!pending;
    }
    private void apply(){
        if(compact||!apply.active)return;
        pending=true;update();PacketDistributor.sendToServer(new PhoneNetwork.PreferencesRequest(view.token(),master,mask));
    }
    void receive(PhoneNetwork.PreferencesReply reply){
        if(!pending||view.token()==null||!view.token().equals(reply.token()))return;
        pending=false;view=reply.preferences();adopt();parent.preferencesUpdated(view);update();
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){
        g.fill(0,0,width,height,0x88050910);g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.drawString(font,"PHONE / PREFERENCES",left+8,top+6,0xffdceeff,false);
        if(compact){g.drawString(font,font.plainSubstrByWidth("Lower GUI scale for preferences.",Math.max(1,frameWidth-16)),left+8,top+23,0xffffca85,false);return;}
        int yy=top+24+5*step;
        for(var line:font.split(Component.literal(pending?"Saving...":view.message()),Math.max(1,frameWidth-16))){
            if(yy+9>top+frameHeight-28)break;
            g.drawString(font,line,left+8,yy,0xffa8bdd5,false);yy+=10;
        }
    }
    @Override public void onClose(){if(!pending)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
