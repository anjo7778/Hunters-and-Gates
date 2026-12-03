package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneMap;
import com.huntersandgates.client.settings.CivicTypography;
import com.huntersandgates.client.settings.PhoneCivicTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** North-up schematic of saved city sites; never presents a planned city or direct bearing as a completed road. */
public final class PhoneMapScreen extends Screen {
    private final Screen parent;
    private final PhoneMap.View view;
    private final PhoneMap.Extent extent;
    private int selected, left, top, frameWidth, frameHeight;
    private Button previous, next;
    private boolean ready;
    PhoneMapScreen(Screen parent, PhoneMap.View view, int selected) {
        super(Component.literal("City map")); this.parent = parent; this.view = view;
        this.extent = PhoneMap.extent(view.sites());
        this.selected = Math.max(0, Math.min(selected, view.sites().size() - 1));
    }
    @Override protected void init() {
        font=CivicTypography.body();
        frameWidth=Math.max(0,Math.min(520,width-12));frameHeight=Math.max(0,Math.min(340,height-12));
        left=(width-frameWidth)/2;top=(height-frameHeight)/2;
        ready=frameWidth>=160&&frameHeight>=144;
        if(!ready){
            if(frameWidth>=40&&frameHeight>=32)addRenderableWidget(PhoneCivicTheme.button("Back",ignored->onClose(),left+8,top+frameHeight-25,frameWidth-16,18,false));
            return;
        }
        int w=(frameWidth-24)/3,y=top+frameHeight-25;
        previous=addRenderableWidget(PhoneCivicTheme.button("Previous",ignored->{selected--;update();},left+8,y,w,18,false));
        next=addRenderableWidget(PhoneCivicTheme.button("Next",ignored->{selected++;update();},left+12+w,y,w,18,false));
        addRenderableWidget(PhoneCivicTheme.button("Back",ignored->onClose(),left+16+2*w,y,w,18,false));
        update();
    }
    private void update() {
        selected = Math.max(0, Math.min(selected, view.sites().size()-1));
        previous.active = selected > 0; next.active = selected+1 < view.sites().size();
    }
    private void line(GuiGraphics g, String text, int x, int y, int max, int color) {
        PhoneCivicTheme.text(g,font,text,x,y,max,color);
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        PhoneCivicTheme.background(g,width,height);
        PhoneCivicTheme.panel(g,left,top,frameWidth,frameHeight);
        PhoneCivicTheme.section(g,font,"H&G / REGIONAL MAP",left,top,frameWidth);
        if(!ready){
            if(frameHeight>=54)line(g,"Increase window size or lower GUI scale.",left+8,top+25,frameWidth-16,0xffb0c0d0);
            return;
        }
        if(view.sites().isEmpty()){line(g,"No saved regional sites.",left+8,top+28,frameWidth-16,0xffb0c0d0);return;}
        int mx=left+8,my=top+28,mw=Math.max(1,frameWidth-16),mh=Math.max(1,frameHeight-112);
        g.fill(mx,my,mx+mw,my+mh,0xff102434);
        // Fixed grid is schematic; scale preserves aspect ratio and north is negative Z.
        for(int i=1;i<4;i++){
            int gx=mx+mw*i/4,gy=my+mh*i/4;
            g.fill(gx,my,gx+1,my+mh,0xff213949); g.fill(mx,gy,mx+mw,gy+1,0xff213949);
        }
        for(var site:view.sites()){
            var p=extent.project(site.x(),site.z(),mw,mh);
            int px=mx+(int)Math.round(p.x()),py=my+(int)Math.round(p.y());
            int r=site.capital()?2:1;
            g.fill(Math.max(mx,px-r),Math.max(my,py-r),Math.min(mx+mw,px+r+1),Math.min(my+mh,py+r+1),
                    site.capital()?0xffe2b365:0xff76acbc);
        }
        var target=view.sites().get(selected);
        var pin=extent.project(target.x(),target.z(),mw,mh);
        int tx=mx+(int)Math.round(pin.x()),tz=my+(int)Math.round(pin.y());
        g.fill(Math.max(mx,tx-3),Math.max(my,tz-3),Math.min(mx+mw,tx+4),Math.min(my+mh,tz+4),0xfff4db83);
        boolean overworld=minecraft!=null&&minecraft.player!=null&&minecraft.level!=null
                &&minecraft.level.dimension().equals(Level.OVERWORLD);
        String guidance="Overworld guidance unavailable in this dimension.";
        if(overworld){
            var player=minecraft.player;
            var p=extent.project(player.getX(),player.getZ(),mw,mh);
            int px=mx+(int)Math.round(p.x()),py=my+(int)Math.round(p.y());
            if(px>=mx&&px<mx+mw&&py>=my&&py<my+mh)
                g.fill(Math.max(mx,px-2),Math.max(my,py-2),Math.min(mx+mw,px+3),Math.min(my+mh,py+3),0xff72ec9d);
            var direction=PhoneMap.guidance(player.getX(),player.getZ(),target);
            guidance=direction.blocks()+" blocks · "+direction.direction()+" (straight line)";
        }
        line(g,"N ↑   Gold: selected / capital   Green: you",mx+3,my+3,mw-6,0xffdceeff);
        int y=my+mh+5;
        line(g,target.name()+" · "+target.countryName(),mx,y,mw,0xffe5f1ff);
        line(g,"X "+target.x()+" / Z "+target.z()+" · "+(selected+1)+"/"+view.sites().size(),mx,y+11,mw,0xffa8bdd5);
        line(g,guidance,mx,y+22,mw,0xff91dbb8);
        line(g,"Saved site map only — no road or travel-time claim.",mx,y+33,mw,0xffffca85);
    }
    public boolean civicLayoutReady(){return ready;}
    public int siteCount(){return view.sites().size();}
    public int selectedSite(){return view.sites().isEmpty()?-1:selected;}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
