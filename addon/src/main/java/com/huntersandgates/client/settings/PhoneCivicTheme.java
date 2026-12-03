package com.huntersandgates.client.settings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Narrow client-side bridge: phones reuse the existing civic artwork, palette and native controls. */
public final class PhoneCivicTheme {
    private PhoneCivicTheme(){}
    public static void background(GuiGraphics g,int width,int height){CivicTheme.background(g,width,height);}
    public static void panel(GuiGraphics g,int x,int y,int w,int h){CivicTheme.panel(g,x,y,w,h,false);}
    public static void section(GuiGraphics g,Font f,String text,int x,int y,int w){CivicTheme.section(g,f,text,x,y,w);}
    public static void reading(GuiGraphics g,int x,int y,int w,int h){CivicTheme.surface(g,x,y,w,h,CivicStyle.HEADER,CivicStyle.EDGE);}
    public static void text(GuiGraphics g,Font f,String text,int x,int y,int w,int color){CivicTheme.line(g,f,text,x,y,w,color);}
    public static Button button(String label,Button.OnPress action,int x,int y,int w,int h,boolean tab){
        var builder=CivicTheme.button(Component.literal(label),action).bounds(x,y,w,h);
        if(tab)builder.tab();
        return builder.build();
    }
    public static void selected(Button button,boolean selected){
        if(button instanceof CivicTheme.CivicButton civic)civic.selected=selected;
    }
    public static Button scrollButton(boolean up,Button.OnPress action,int x,int y){
        return CivicTheme.button(Component.literal(up?"Scroll up":"Scroll down"),action).bounds(x,y,16,16).arrow(up).build();
    }
    public static boolean selected(Button button){
        return button instanceof CivicTheme.CivicButton civic&&civic.selected;
    }
}
