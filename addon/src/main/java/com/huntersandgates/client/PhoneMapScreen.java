package com.huntersandgates.client;

import com.huntersandgates.phone.PhoneMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** North-up schematic of saved city sites; never presents a planned city or direct bearing as a completed road. */
final class PhoneMapScreen extends Screen {
    private final Screen parent;
    private final PhoneMap.View view;
    private final PhoneMap.Extent extent;
    private int selected, left, top, frameWidth, frameHeight;
    private Button previous, next;
    PhoneMapScreen(Screen parent, PhoneMap.View view, int selected) {
        super(Component.literal("City map")); this.parent = parent; this.view = view;
        this.extent = PhoneMap.extent(view.sites());
        this.selected = Math.max(0, Math.min(selected, view.sites().size() - 1));
    }
    @Override protected void init() {
        frameWidth = Math.max(1, Math.min(420, width - 12)); frameHeight = Math.max(1, Math.min(300, height - 12));
        left = (width-frameWidth)/2; top = (height-frameHeight)/2;
        int w = Math.max(1,(frameWidth-24)/3), y = top+frameHeight-27;
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), ignored -> { selected--; update(); })
                .bounds(left+8,y,w,20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), ignored -> { selected++; update(); })
                .bounds(left+12+w,y,w,20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), ignored -> onClose())
                .bounds(left+16+2*w,y,w,20).build());
        update();
    }
    private void update() {
        selected = Math.max(0, Math.min(selected, view.sites().size()-1));
        previous.active = selected > 0; next.active = selected+1 < view.sites().size();
    }
    private void line(GuiGraphics g, String text, int x, int y, int max, int color) {
        g.drawString(font, font.plainSubstrByWidth(text, Math.max(1,max)), x,y,color,false);
    }
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0,0,width,height,0x88050910);
        g.fill(left,top,left+frameWidth,top+frameHeight,0xff0b1524);
        g.fill(left+2,top+2,left+frameWidth-2,top+23,0xff18364d);
        line(g,"H&G / REGIONAL MAP",left+8,top+8,frameWidth-16,0xffdceeff);
        if (view.sites().isEmpty()) return;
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
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
