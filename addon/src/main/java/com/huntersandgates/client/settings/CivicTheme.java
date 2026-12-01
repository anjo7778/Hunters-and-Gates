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
    private CivicTheme() {}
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
        art(g,x+w-artWidth-3,y+3,artWidth,26,0,0,128,24);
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
        if(type==0||type==8||type==10){art(g,x,y,size,size,24,24,24,32);return;}
        if(type==9){art(g,x,y,size,size,48,24,32,24);return;}
        int c=BLUE,d=0xff407ca1;
        int s=Math.max(1,size/12);int u=x+(size-s*12)/2,v=y+(size-s*12)/2;
        String[] rows=switch(type){
            case 1->new String[]{"000111000000","001111100000","001111100000","000111000100","000000001110","011111001110","111111100100","111111100000","111111101110","111111101110","000000001110","000000000000"};
            case 2->new String[]{"000001000000","000111110000","011111111110","111111111111","000000000000","001100001100","001100001100","001100001100","001100001100","001100001100","111111111111","000000000000"};
            case 3->new String[]{"000000000000","110000000000","011111111110","011111111110","001111111100","001111111100","000111111000","001111111100","000000000000","001100011000","001100011000","000000000000"};
            case 4->new String[]{"000111111000","000100001000","011111111110","010000000010","010111110010","010000000010","010111110010","010000000010","010111110010","010000000010","011111111110","000000000000"};
            case 5->new String[]{"000011000000","000011000000","011111111110","000011000000","001111110000","011011011000","110011001100","111011011100","011011011000","000011000000","001111110000","000000000000"};
            case 6->new String[]{"011111111110","010000000010","010111110010","010000000010","010101010010","010101010010","010101010010","010000000010","010111110010","010000000010","011111111110","000000000000"};
            case 7->new String[]{"001111111100","001000000100","001011110100","001000000100","001011110100","001000000100","001011110100","001000000100","001011110100","001000000100","001111111100","000000000000"};
            default->new String[]{"000011110000","001111111100","011000000110","110011110011","110110011011","110110011011","110110011011","110011110011","011000000110","001111111100","000011110000","000000000000"};
        };
        for(int a=0;a<12;a++)for(int b=0;b<12;b++)if(rows[a].charAt(b)=='1')g.fill(u+b*s,v+a*s,u+(b+1)*s,v+(a+1)*s,a<4?c:d);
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
            panel(g,x,y,w,h,lit);
            if(!active&&!selected)g.fill(x+3,y+3,x+w-3,y+h-3,0x66000000);
            Font f=Minecraft.getInstance().font;
            int color=active||selected?TEXT:MUTED;
            if(app&&h>=36&&icon>=0){
                int size=Math.min(Math.min(40,w-16),h-25);
                icon(g,icon,x+(w-size)/2,y+6,size);
                var lines=f.split(getMessage(),Math.max(1,w-10));
                int n=Math.min(2,lines.size());
                int start=y+h-5-n*10;
                for(int i=0;i<n;i++)g.drawString(f,lines.get(i),x+(w-f.width(lines.get(i)))/2,start+i*10,color,false);
                return;
            }
            int inset=icon>=0&&w>=55?19:0;
            if(inset>0)icon(g,icon,x+5,y+(h-12)/2,12);
            String label=clip(f,getMessage().getString(),w-8-inset);
            g.drawString(f,label,x+inset+(w-inset-f.width(label))/2,y+(h-f.lineHeight)/2+1,color,false);
        }
    }
}
