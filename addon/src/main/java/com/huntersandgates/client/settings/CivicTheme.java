package com.huntersandgates.client.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Original mockup art and one native-widget theme. No global texture overrides. */
final class CivicTheme {
    static final int TEXT=0xffe6f3ff, MUTED=0xffa0b9d0, BLUE=0xff86d8ff, GOLD=0xffe8c47a, GREEN=0xff91deb6;
    static final ResourceLocation ATLAS=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/gui/civic_theme.png");
    static final ResourceLocation DETAIL=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/gui/civic_detail.png");
    static final ResourceLocation PANORAMA=ResourceLocation.fromNamespaceAndPath("huntersgates","textures/gui/civic_panorama.png");
    private CivicTheme() {}
    static void detail(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh){
        if(w>0&&h>0)g.blit(DETAIL,x,y,w,h,u,v,sw,sh,192,96);
    }
    static void panorama(GuiGraphics g,int x,int y,int w,int h){
        if(w<=0||h<=0)return;
        // Preserve the proportions of the original higher-resolution artwork.
        double ratio=w/(double)h;
        int sw=ratio>=4d?256:Math.max(1,(int)Math.round(64*ratio));
        int sh=ratio>=4d?Math.max(1,(int)Math.round(256/ratio)):64;
        g.blit(PANORAMA,x,y,w,h,(256-sw)/2,(64-sh)/2,sw,sh,256,64);
    }
    static void bezel(GuiGraphics g,int x,int y,int w,int h){
        if(w<60||h<60)return;
        g.fillGradient(x,y,x+w,y+h,0xffb1b7c7,0xff454a58);
        g.fill(x+3,y+3,x+w-3,y+h-3,0xff172339);
        g.fill(x+5,y+5,x+w-5,y+h-5,0xff5e7188);
        g.fill(x+7,y+7,x+w-7,y+h-7,0xff0b1525);
        g.fill(x+9,y+9,x+w-9,y+10,0xff5dc9ff);
        g.fill(x+9,y+h-10,x+w-9,y+h-9,0xff246f9f);
        for(int i=0;i<4;i++){
            g.pose().pushPose();
            g.pose().translate(i%2==0?x:x+w,i<2?y:y+h,0);
            g.pose().scale(i%2==0?1:-1,i<2?1:-1,1);
            detail(g,0,0,25,25,128,64,32,32);
            g.pose().popPose();
        }
        int sensor=Math.min(58,w/6);
        g.fillGradient(x+(w-sensor)/2,y+2,x+(w+sensor)/2,y+7,0xff526172,0xff07121f);
        g.fill(x+w/2-2,y+3,x+w/2+2,y+5,0xff75caff);
    }
    static void appPanel(GuiGraphics g,int x,int y,int w,int h,boolean lit){
        if(w<22||h<25){panel(g,x,y,w,h,lit);return;}
        int edge=lit?0xffb5f1ff:0xff5ca8d1;
        int glow=lit?0xff178ed4:0xff244b69;
        g.fill(x+5,y,x+w-5,y+h,glow);g.fill(x,y+5,x+w,y+h-5,glow);
        g.fill(x+3,y+2,x+w-3,y+h-2,edge);g.fill(x+2,y+3,x+w-2,y+h-3,edge);
        g.fill(x+5,y+2,x+w-5,y+h-2,0xff122438);g.fill(x+2,y+5,x+w-2,y+h-5,0xff122438);
        g.fillGradient(x+5,y+5,x+w-5,y+h-5,lit?0xff204f76:0xff16344e,0xff091725);
        g.fill(x+8,y+3,x+w-8,y+4,lit?0xffdcfaff:0xff7bcce9);
        g.fill(x+8,y+h-4,x+w-8,y+h-3,0xff318ac1);
    }
    static void art(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh) {
        if(w>0&&h>0) g.blit(ATLAS,x,y,w,h,u,v,sw,sh,128,64);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h,boolean selected) {
        if(w<5||h<5)return;
        int edge=selected?0xff65caff:0xff536f8a;
        g.fill(x+2,y,x+w-2,y+h,edge);
        g.fill(x,y+2,x+w,y+h-2,edge);
        g.fill(x+2,y+1,x+w-2,y+h-1,0xff09141f);
        g.fill(x+1,y+2,x+w-1,y+h-2,0xff09141f);
        g.fillGradient(x+3,y+3,x+w-3,y+h-3,selected?0xff234e70:0xff14293c,selected?0xff0a223a:0xff091521);
        g.fill(x+4,y+2,x+w-4,y+3,selected?0xffa9eaff:0xff8ca4ba);
        if(h>22){g.fill(x+4,y+h-3,x+w-4,y+h-2,selected?0xff287dad:0xff29465b);}
        if(w>42&&h>26){g.fill(x+4,y+4,x+17,y+5,edge);g.fill(x+4,y+5,x+5,y+13,edge);g.fill(x+w-17,y+h-5,x+w-4,y+h-4,edge);g.fill(x+w-5,y+h-13,x+w-4,y+h-5,edge);}
    }
    static String clip(Font font,String s,int w){
        if(s==null||w<5)return "";
        return font.width(s)<=w?s:font.plainSubstrByWidth(s,Math.max(0,w-font.width("…")))+"…";
    }
    static void line(GuiGraphics g,Font f,String s,int x,int y,int w,int color){g.drawString(f,clip(f,s,w),x,y,color,false);}
    static void wrap(GuiGraphics g,Font f,String s,int x,int y,int w,int max,int color){
        if(w<5||max<1)return;var lines=f.split(Component.literal(s),w);
        for(int i=0;i<Math.min(max,lines.size());i++)g.drawString(f,lines.get(i),x,y+i*(f.lineHeight+1),color,false);
    }
    static void heading(GuiGraphics g,Font f,String title,int x,int y,int w,float scale,int color){
        if(w<8||scale<=0)return;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(f,clip(f,title,(int)(w/scale)),0,0,color,false);
        g.pose().popPose();
    }
    static void header(GuiGraphics g,Font f,int x,int y,int w,String title,String subtitle){
        panel(g,x,y,w,32,false);
        int artWidth=Math.min(232,w/3);
        panorama(g,x+w-artWidth-3,y+3,artWidth,26);
        g.fillGradient(x+w-artWidth-3,y+3,x+w-artWidth+16,y+29,0xff11283c,0xff091521);
        art(g,x+6,y+4,18,24,0,24,24,32);
        heading(g,f,title,x+29,y+5,w-artWidth-37,w>=624?1.5f:1f,TEXT);
        line(g,f,subtitle,x+29,y+20,w-artWidth-37,MUTED);
    }
    static void metric(GuiGraphics g,Font f,int x,int y,int w,int h,String label,String amount,int type,int color){
        panel(g,x,y,w,h,false);
        int inset=w>=100?25:7;
        if(inset>7)icon(g,type,x+6,y+7,15);
        line(g,f,label,x+inset,y+6,w-inset-6,MUTED);
        heading(g,f,amount,x+7,y+20,w-14,w>=104?1.6f:1.2f,color);
    }
    static void icon(GuiGraphics g,int type,int x,int y,int size){
        if(size<6)return;
        int id=Math.max(0,Math.min(11,type));
        detail(g,x,y,size,size,id%6*32,id/6*32,32,32);
    }
    static Builder button(Component label,Button.OnPress action){return new Builder(label,action);}
    static final class Builder {
        private final Component label;private final Button.OnPress action;
        private int x,y,w=100,h=20,icon=-1;private boolean selected,app;
        Builder(Component label,Button.OnPress action){this.label=label;this.action=action;}
        Builder bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        Builder icon(int icon){this.icon=icon;return this;}
        Builder selected(boolean selected){this.selected=selected;return this;}
        Builder app(){this.app=true;return this;}
        CivicButton build(){return new CivicButton(label,action,x,y,w,h,icon,selected,app);}
    }
    static final class CivicButton extends Button {
        boolean selected;private final int icon;private final boolean app;
        CivicButton(Component label,OnPress action,int x,int y,int w,int h,int icon,boolean selected,boolean app){
            super(x,y,w,h,label,action,DEFAULT_NARRATION);this.icon=icon;this.selected=selected;this.app=app;
        }
        @Override public void renderWidget(GuiGraphics g,int mouseX,int mouseY,float delta){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean lit=selected||active&&isHoveredOrFocused();
            if(app)appPanel(g,x,y,w,h,lit);else panel(g,x,y,w,h,lit);
            if(!active&&!selected)g.fill(x+3,y+3,x+w-3,y+h-3,0x66000000);
            Font f=Minecraft.getInstance().font;
            int color=active||selected?TEXT:MUTED;
            if(app&&h>=36&&icon>=0){
                float scale=h>=80?1.25f:1f;
                var lines=f.split(getMessage(),Math.max(1,(int)((w-12)/scale)));
                int n=Math.min(2,lines.size()), lineHeight=(int)Math.ceil((f.lineHeight+1)*scale);
                int start=y+h-8-n*lineHeight;
                int size=Math.max(6,Math.min(Math.min(60,w-20),start-y-11));
                icon(g,icon,x+(w-size)/2,y+5+Math.max(0,(start-y-10-size)/2),size);
                for(int i=0;i<n;i++){
                    var line=lines.get(i);g.pose().pushPose();
                    g.pose().translate(x+(w-f.width(line)*scale)/2f,start+i*lineHeight,0);
                    g.pose().scale(scale,scale,1);g.drawString(f,line,0,0,color,false);g.pose().popPose();
                }
                return;
            }
            int inset=icon>=0&&w>=55?19:0;
            if(inset>0)icon(g,icon,x+5,y+(h-12)/2,12);
            String label=clip(f,getMessage().getString(),w-8-inset);
            g.drawString(f,label,x+inset+(w-inset-f.width(label))/2,y+(h-f.lineHeight)/2+1,color,false);
        }
    }
}
