package com.huntersandgates.monarch.input.client;

import com.huntersandgates.monarch.input.MonarchControlProfile;
import com.huntersandgates.monarch.input.MonarchInputArbiter.Action;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Profile choices only. Each edit uses the original server session/revision;
 * closing this screen never casts the selected skill or changes native slots. */
final class MonarchSettingsScreen extends Screen {
    private final UUID session;
    private long revision=-1;
    private boolean guide;
    MonarchSettingsScreen(UUID session){super(Component.literal("Monarch controls"));this.session=session;}
    @Override protected void init(){
        clearWidgets();var saved=MonarchInputClient.sharedSettings(session).orElse(null);if(saved==null){onClose();return;}
        revision=saved.revision();int w=Math.min(400,Math.max(160,width-24)),left=(width-w)/2;
        int top=Math.max(28,(height-206)/2);
        for(var field:guide?new MonarchControlProfile.Field[0]:MonarchControlProfile.Field.values()){
            var label=Component.literal(field.title+": "+saved.option(field).label());
            addRenderableWidget(Button.builder(label,button->{
                var current=MonarchInputClient.sharedSettings(session).orElse(null);if(current==null)return;
                int next=(current.selected(field)+1)%current.profile().choices(field).size();
                if(MonarchInputClient.edit(session,field.ordinal(),next))button.active=false;
            }).bounds(left,top+field.ordinal()*23,w,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal(guide?"Saved choices":"Input guide"),button->{guide=!guide;init();}).bounds(width/2-105,height-25,100,20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"),button->onClose()).bounds(width/2+5,height-25,100,20).build());
    }
    @Override public void tick(){
        var saved=MonarchInputClient.sharedSettings(session).orElse(null);
        if(saved==null){onClose();return;}
        if(saved.revision()!=revision)init();
    }
    @Override public void render(GuiGraphics graphics,int mouseX,int mouseY,float partialTick){
        super.render(graphics,mouseX,mouseY,partialTick);
        var saved=MonarchInputClient.sharedSettings(session).orElse(null);if(saved==null)return;
        var profile=saved.profile();int top=Math.max(28,(height-206)/2);
        graphics.drawCenteredString(font,profile.name()+" controls",width/2,top-18,0xffffff);
        if(!guide){
            graphics.drawCenteredString(font,"Unlock skills before using them. Choices save without casting.",width/2,top+143,0xb8c8dd);
            return;
        }
        int w=Math.min(400,Math.max(160,width-24)),left=(width-w)/2,y=top;
        var lines=new java.util.ArrayList<String>();
        lines.add("Hold 1: repeat the selected primary when ready. Press 4: use the selected deployment.");
        lines.add("Hold 2 / 3 / 7 / 8 / 10 / 11: choose a skill; release saves without casting. Tap 7 / 8 / 10 / 11: use that choice.");
        for(var action:new Action[]{Action.RECALL,Action.FOCUS,Action.MOBILITY,Action.EMERGENCY})lines.add(action.position+": "+profile.fixedDescription(action)+".");
        lines.add("Movement skills use their usual aiming or selection screen. Hold 5: dismiss, where available.");
        lines.add("Skills require their usual unlocks, mana and cooldowns. R and Epic Fight controls stay unchanged. Rebind these keys in Minecraft Controls.");
        for(String text:lines){
            for(var line:font.split(Component.literal(text),w)){graphics.drawString(font,line,left,y,0xdddddd,false);y+=10;}
            y+=3;
        }
    }
    @Override public boolean isPauseScreen(){return false;}
}
