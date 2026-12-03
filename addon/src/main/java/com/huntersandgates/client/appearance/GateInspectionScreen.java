package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.GateInspection;
import com.huntersandgates.appearance.PowerIconCatalog;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Read-only inspector for a provider-authorized snapshot. No scans, teleport
 * actions, gate mutation, client timer, or background network requests.
 */
public final class GateInspectionScreen extends Screen {
    private GateInspection snapshot;
    private int panelWidth,panelLeft,panelTop;
    public GateInspectionScreen(GateInspection snapshot){
        super(Component.literal("Gate Inspection"));
        this.snapshot=Objects.requireNonNull(snapshot);
    }

    /** Must be invoked on the client thread with a fresh authorized provider snapshot. */
    public void updateSnapshot(GateInspection next){snapshot=Objects.requireNonNull(next);}
    public GateInspection snapshot(){return snapshot;}

    @Override protected void init(){
        panelWidth=Math.min(300,Math.max(0,width-20));
        panelLeft=(width-panelWidth)/2;
        panelTop=Math.max(6,(height-150)/2);
        int buttonWidth=Math.min(100,Math.max(40,width-20));
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose())
                .bounds((width-buttonWidth)/2,Math.min(height-23,panelTop+120),buttonWidth,20).build());
    }

    // These screens draw their own backdrop. Screen.render invokes the
    // vanilla background/blur before its widgets; do not blur our own art.
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {}

    @Override public boolean isPauseScreen(){return false;}

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
        g.fill(0,0,width,height,0xCC080B12);
        if(panelWidth<180||height<160){
            g.drawCenteredString(font,"Reduce GUI scale to inspect gate",width/2,Math.max(8,height/2-18),0xFFF0F5FF);
            super.render(g,mouseX,mouseY,partialTick);
            return;
        }
        int x=panelLeft,y=panelTop,w=panelWidth;
        g.fill(x,y,x+w,y+148,0xFF101927);
        g.renderOutline(x,y,w,148,0xFF40546B);
        g.fill(x+1,y+1,x+w-1,y+3,snapshot.appearance().rank().argb());
        SystemIcons.draw(g,PowerIconCatalog.gate(snapshot.appearance()),x+10,y+7,17,snapshot.appearance().state().markerArgb());
        g.drawString(font,"GATE INSPECTION",x+32,y+12,0xFFDCEBFF,false);
        g.fill(x+10,y+27,x+w-10,y+28,0xFF304256);
        int row=y+35;
        for(var line:snapshot.inspectionLines()){
            String text=font.plainSubstrByWidth(line.text(),w-20);
            g.drawString(font,text,x+10,row,line.argb(),false);
            row+=15;
        }
        g.drawString(font,font.plainSubstrByWidth("Reported snapshot - no local prediction",w-20),x+10,y+100,0xFFA5B6CD,false);
        super.render(g,mouseX,mouseY,partialTick);
    }
}
