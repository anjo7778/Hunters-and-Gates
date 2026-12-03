package com.huntersandgates.client.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Shared, flat dashboard primitives. Native widgets retain their own input and narration. */
final class CivicTheme {
    static final int TEXT=CivicStyle.TEXT, MUTED=CivicStyle.MUTED, BLUE=CivicStyle.ACCENT, GOLD=CivicStyle.WARNING, GREEN=CivicStyle.GOOD;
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
    static void surface(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        if(w<2||h<2)return;
        g.fill(x,y,x+w,y+h,edge);
        if(w>2&&h>2)g.fill(x+1,y+1,x+w-1,y+h-1,fill);
    }
    static void background(GuiGraphics g,int w,int h){
        g.fill(0,0,w,h,CivicStyle.BACKGROUND);
    }
    static void bezel(GuiGraphics g,int x,int y,int w,int h){
        surface(g,x,y,w,h,CivicStyle.BACKGROUND,CivicStyle.EDGE);
    }
    static void section(GuiGraphics g,Font f,String title,int x,int y,int w){
        if(w<10)return;
        g.fill(x+1,y+1,x+w-1,y+18,CivicStyle.HEADER);
        line(g,f,title,x+7,y+6,w-14,BLUE);
    }
    static void tabBar(GuiGraphics g,CivicTabs tabs){
        surface(g,tabs.left,CivicTabs.TOP-2,tabs.width,tabs.bottom()-CivicTabs.TOP+4,CivicStyle.HEADER,CivicStyle.EDGE);
    }
    static void action(GuiGraphics g,int x,int y,int w,int h,boolean active,boolean selected,boolean hover,boolean tab){
        var paint=CivicStyle.action(active,selected,hover,tab);
        surface(g,x,y,w,h,paint.surface(),paint.edge());
        if(paint.indicator()!=0&&w>4&&h>4)g.fill(x+1,y+h-3,x+w-1,y+h-1,paint.indicator());
    }
    static void appPanel(GuiGraphics g,int x,int y,int w,int h,boolean lit){
        action(g,x,y,w,h,true,false,lit,false);
    }
    static void art(GuiGraphics g,int x,int y,int w,int h,int u,int v,int sw,int sh) {
        if(w>0&&h>0) g.blit(ATLAS,x,y,w,h,u,v,sw,sh,128,64);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h,boolean selected){
        surface(g,x,y,w,h,selected?CivicStyle.SELECTED:CivicStyle.PANEL,selected?BLUE:CivicStyle.EDGE);
        if(selected&&h>4&&w>4)g.fill(x+1,y+1,x+3,y+h-1,BLUE);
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
    static void heading(GuiGraphics g,Font f,String title,int x,int y,int w,float requestedScale,int color){
        if(w<8)return;
        int scale=CivicStyle.fontScale(requestedScale);
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        try{
            // Bold glyphs are wider than their plain equivalents. Measure the
            // styled component itself, including the ellipsis, before painting.
            int limit=w/scale;
            var full=Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD);
            if(f.width(full)<=limit)g.drawString(f,full,0,0,color,false);
            else {
                String prefix=f.plainSubstrByWidth(title,limit);
                var ellipsis=Component.literal("…").withStyle(net.minecraft.ChatFormatting.BOLD);
                if(f.width(ellipsis)<=limit){
                    var label=Component.literal(prefix+"…").withStyle(net.minecraft.ChatFormatting.BOLD);
                    while(f.width(label)>limit&&!prefix.isEmpty()){
                        prefix=prefix.substring(0,prefix.offsetByCodePoints(prefix.length(),-1));
                        label=Component.literal(prefix+"…").withStyle(net.minecraft.ChatFormatting.BOLD);
                    }
                    g.drawString(f,label,0,0,color,false);
                }
            }
        }finally{g.pose().popPose();}
    }
    static void header(GuiGraphics g,Font f,int x,int y,int w,String title,String subtitle){
        surface(g,x,y,w,32,CivicStyle.HEADER,CivicStyle.EDGE);
        g.fill(x+1,y+1,x+4,y+31,BLUE);
        String badge=title.startsWith("COUNTRIES")?"CT":title.startsWith("HUNTER TABLET")?"HT":title.startsWith("HUNTER SOCIETY")?"HS":"HG";
        surface(g,x+9,y+6,22,20,CivicStyle.SELECTED,CivicStyle.EDGE);
        g.drawString(f,badge,x+9+(22-f.width(badge))/2,y+12,TEXT,false);
        var player=Minecraft.getInstance().player;
        int reserved=player!=null&&w>=650?132:0;
        heading(g,title.startsWith("HUNTERS & GATES SETTINGS")?CivicTypography.power():f,title,x+39,y+6,w-47-reserved,1f,TEXT);
        line(g,f,subtitle,x+39,y+19,w-47-reserved,MUTED);
        if(reserved>0){
            int px=x+w-reserved,py=y+4;
            surface(g,px,py,reserved-5,24,CivicStyle.SELECTED,CivicStyle.EDGE);
            var skin=player.getSkin().texture();
            g.blit(skin,px+4,py+4,16,16,8,8,8,8,64,64);
            g.blit(skin,px+4,py+4,16,16,40,8,8,8,64,64);
            line(g,f,player.getGameProfile().getName(),px+25,py+4,reserved-34,TEXT);
            line(g,f,"Local hunter",px+25,py+14,reserved-34,MUTED);
        }
    }
    static void metric(GuiGraphics g,Font f,int x,int y,int w,int h,String label,String amount,int type,int color){
        panel(g,x,y,w,h,false);
        if(w>4&&h>4)g.fill(x+1,y+h-3,x+w-1,y+h-1,CivicStyle.EDGE);
        line(g,f,label.toUpperCase(java.util.Locale.ROOT),x+7,y+6,w-14,MUTED);
        heading(g,f,amount,x+7,y+20,w-14,1f,color);
    }
    static void icon(GuiGraphics g,int type,int x,int y,int size){
        if(size<6)return;
        int id=Math.max(0,Math.min(11,type));
        detail(g,x,y,size,size,id%6*32,id/6*32,32,32);
    }
    static Builder button(Component label,Button.OnPress action){return new Builder(label,action);}
    static final class Builder {
        private final Component label;private final Button.OnPress action;
        private int x,y,w=100,h=20,icon=-1,arrow;private boolean selected,app,tab;
        Builder(Component label,Button.OnPress action){this.label=label;this.action=action;}
        Builder bounds(int x,int y,int w,int h){this.x=x;this.y=y;this.w=w;this.h=h;return this;}
        Builder icon(int icon){this.icon=icon;return this;}
        Builder selected(boolean selected){this.selected=selected;return this;}
        Builder app(){this.app=true;return this;}
        Builder tab(){this.tab=true;return this;}
        Builder arrow(boolean up){this.arrow=up?1:-1;return this;}
        CivicButton build(){return new CivicButton(label,action,x,y,w,h,icon,selected,app,tab,arrow);}
    }
    static final class CivicButton extends Button {
        boolean selected;private final int icon,arrow;private final boolean app,tab;
        CivicButton(Component label,OnPress action,int x,int y,int w,int h,int icon,boolean selected,boolean app,boolean tab,int arrow){
            super(x,y,w,h,label,action,DEFAULT_NARRATION);this.icon=icon;this.selected=selected;this.app=app;this.tab=tab;this.arrow=arrow;
        }
        @Override public void renderWidget(GuiGraphics g,int mouseX,int mouseY,float delta){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            action(g,x,y,w,h,active,selected,isHoveredOrFocused(),tab);
            Font f=CivicTypography.body();
            int color=active||selected?TEXT:MUTED;
            if(arrow!=0){
                // A 16-pixel scroll control needs a fixed glyph, while its full
                // accessible label remains available to narration and tooltips.
                int cx=x+w/2,cy=y+h/2;
                for(int row=0;row<4;row++){
                    int half=arrow>0?row:3-row;
                    int yy=arrow>0?cy-4+row:cy+row;
                    g.fill(cx-half,yy,cx+half+1,yy+1,color);
                }
                g.fill(cx,arrow>0?cy:cy-4,cx+1,arrow>0?cy+4:cy,color);
                return;
            }
            if(app&&icon>=0){
                // Keep the original widget bounds and hit target. Choose a
                // presentation that fits the available logical pixels.
                int lineHeight=f.lineHeight+1;
                int availableWidth=Math.max(1,w-10);
                var lines=f.split(getMessage(),availableWidth);
                int n=Math.min(2,lines.size());
                int textHeight=n*lineHeight;
                int iconSpace=h-textHeight-15;
                if(iconSpace>=12&&w>=34&&lines.size()<=2){
                    int size=Math.min(36,Math.min(w-18,iconSpace));
                    int ix=x+(w-size)/2,iy=y+4+(iconSpace-size)/2;
                    surface(g,ix-2,iy-2,size+4,size+4,CivicStyle.HEADER,CivicStyle.EDGE);
                    icon(g,icon,ix,iy,size);
                    int start=y+h-textHeight-5;
                    for(int i=0;i<n;i++){
                        var line=lines.get(i);
                        g.drawString(f,line,x+(w-f.width(line))/2,start+i*lineHeight,color,false);
                    }
                    return;
                }
                // Compact cards prioritize the app name over decorative art.
                if(lines.size()==2&&h>=2*lineHeight+4){
                    int start=y+(h-2*lineHeight)/2;
                    for(int i=0;i<2;i++){
                        var line=lines.get(i);
                        g.drawString(f,line,x+(w-f.width(line))/2,start+i*lineHeight,color,false);
                    }
                    return;
                }
                String label=clip(f,getMessage().getString(),availableWidth);
                g.drawString(f,label,x+(w-f.width(label))/2,y+(h-f.lineHeight)/2,color,false);
                return;
            }
            int inset=icon>=0&&w>=55?19:0;
            if(inset>0)icon(g,icon,x+5,y+(h-12)/2,12);
            String label=clip(f,getMessage().getString(),w-8-inset);
            g.drawString(f,label,x+inset+(w-inset-f.width(label))/2,y+(h-f.lineHeight)/2+1,color,false);
        }
    }
}
